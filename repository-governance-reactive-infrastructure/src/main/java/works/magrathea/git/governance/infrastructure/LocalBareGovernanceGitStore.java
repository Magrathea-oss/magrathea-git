package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.repository.application.AppendCompatibleUpgradeBindingPort;
import works.magrathea.git.governance.repository.application.CreateInitialRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.GovernanceAuthorityIntegrityFailure;
import works.magrathea.git.governance.repository.application.GovernanceAuthoritySnapshot;
import works.magrathea.git.governance.repository.application.LoadGovernanceAuthorityForProjectionRebuildPort;
import works.magrathea.git.governance.repository.application.ProfileCustomizationSource;
import works.magrathea.git.governance.repository.application.PublishImmutableProfileVersionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.RequireNoLegacyGovernanceBindingPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolveProfileCustomizationSourcePort;
import works.magrathea.git.governance.repository.application.ProfilePreviewPort;
import works.magrathea.git.governance.repository.application.ProfilePreviewPort.ProfilePreview;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.governance.repository.application.ConformanceReportPort;
import works.magrathea.git.governance.repository.application.ConformanceReportPort.ConformanceReport;
import works.magrathea.git.governance.repository.application.ConformanceReportPort.Violation;
import works.magrathea.git.governance.repository.application.PolicyHistoryPort;
import works.magrathea.git.governance.repository.application.PolicyHistoryPort.PolicyHistory;
import works.magrathea.git.governance.repository.application.SemanticDiffPort;
import works.magrathea.git.governance.repository.application.SemanticDiffPort.UpgradeDiff;
import works.magrathea.git.governance.repository.application.VerifiedGovernanceAuthority;
import works.magrathea.git.governance.repository.application.VerifyRepositoryGovernanceAuthorityPort;

/**
 * Private local bare-Git adapter for governance profile and binding revisions.
 * Blocking filesystem and JGit work is isolated on a dedicated bounded scheduler.
 */
public final class LocalBareGovernanceGitStore implements
        PublishImmutableProfileVersionPort,
        ProfilePreviewPort,
        SemanticDiffPort,
        ConformanceReportPort,
        PolicyHistoryPort,
        ResolvePublishedProfileVersionPort,
        ResolveProfileCustomizationSourcePort,
        CreateInitialRepositoryProfileBindingPort,
        ResolveCurrentRepositoryProfileBindingPort,
        AppendCompatibleUpgradeBindingPort,
        LoadGovernanceAuthorityForProjectionRebuildPort,
        VerifyRepositoryGovernanceAuthorityPort,
        RequireNoLegacyGovernanceBindingPort,
        AutoCloseable {

    private static final String REF = "refs/heads/governance";
    private static final PersonIdent COMMITTER =
            new PersonIdent("Governance Store", "governance@localhost");

    private final Path gitDirectory;
    private final Scheduler scheduler;

    public LocalBareGovernanceGitStore(Path gitDirectory) {
        this.gitDirectory = gitDirectory;
        this.scheduler = Schedulers.newBoundedElastic(4, 128, "governance-git");
    }

    @Override
    public Mono<PublishedProfileVersion> publish(
            String authorizedPublisherId,
            PublishedProfileVersion profile) {
        return blocking(() -> publishSynchronously(authorizedPublisherId, profile));
    }

    @Override
    public Mono<PublishedProfileVersion> resolve(String family, String version) {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                return loadProfile(repository, family, version);
            }
        });
    }

    @Override
    public Mono<ProfilePreview> preview(String family, String version) {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                PublishedProfileVersion profile = loadProfile(repository, family, version);
                String introducingRevision = findIntroducingRevision(
                        repository, family, version);
                // Decode compiled policy from normalized semantic fields
                CompiledPolicy compiled = CompiledPolicyPersistenceFields.decode(
                        profile.normalizedSemanticFields());
                String provenance = profile.sourceYaml().lines()
                        .filter(line -> line.startsWith("# publisher: "))
                        .findFirst()
                        .map(line -> line.substring("# publisher: ".length()).trim())
                        .orElse("catalog-installer");
                provenance = provenance + " (introduced at " + introducingRevision + ")";

                // Extract refs from bootstrap declaration — use effectively final holders
                var refsBuilder = new java.util.LinkedHashMap<String, String>();
                var topologyHolder = new String[1];
                topologyHolder[0] = "standard";
                var bootstrapOpt = compiled.snapshot().bootstrapDeclaration();
                if (bootstrapOpt.isPresent()) {
                    var bootstrap = bootstrapOpt.orElseThrow();
                    for (String ref : bootstrap.exactRefs()) {
                        if (ref.equals("refs/heads/main")) {
                            refsBuilder.put("production", ref);
                        } else if (ref.startsWith("refs/heads/")) {
                            refsBuilder.put("development", ref);
                        } else {
                            refsBuilder.put("production", ref);
                        }
                    }
                    topologyHolder[0] = bootstrap.operation().name()
                            .toLowerCase(java.util.Locale.ROOT);
                } else {
                    refsBuilder.put("production", "refs/heads/main");
                    refsBuilder.put("development", "refs/heads/develop");
                    topologyHolder[0] = "simple";
                }

                // Build bootstrap requirements from declaration
                List<String> bootstrapRequirements = bootstrapOpt
                        .map(bootstrap -> bootstrap.exactRefs().stream()
                                .map(ref -> "Required ref: " + ref)
                                .toList())
                        .orElse(List.of("No bootstrap declaration"));

                // Family permanence explanation
                String familyPermanence = "The profile family '" + profile.family()
                        + "' is permanent for this repository in R1. "
                        + "Once bound during creation, the family cannot be changed. "
                        + "Upgrades must remain within the same family.";

                return new ProfilePreview(
                        Map.copyOf(refsBuilder),
                        topologyHolder[0],
                        provenance,
                        profile.storageSchema(),
                        profile.compilerVersion(),
                        profile.semanticHash(),
                        List.copyOf(bootstrapRequirements),
                        familyPermanence);
            }
        });
    }

    @Override
    public Mono<UpgradeDiff> diff(
            String repositoryId,
            String currentFamily,
            String currentVersion,
            String currentSemanticHash,
            String candidateFamily,
            String candidateVersion,
            String candidateSemanticHash) {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                PublishedProfileVersion currentProfile = loadProfile(
                        repository, currentFamily, currentVersion);
                PublishedProfileVersion candidateProfile = loadProfile(
                        repository, candidateFamily, candidateVersion);

                CompiledPolicy currentPolicy = CompiledPolicyPersistenceFields.decode(
                        currentProfile.normalizedSemanticFields());
                CompiledPolicy candidatePolicy = CompiledPolicyPersistenceFields.decode(
                        candidateProfile.normalizedSemanticFields());

                // Compare rules (protections)
                var currentRules = currentPolicy.snapshot().canonicalRules();
                var candidateRules = candidatePolicy.snapshot().canonicalRules();
                List<String> changedProtections = new ArrayList<>();
                for (var rule : candidateRules) {
                    boolean found = currentRules.stream().anyMatch(
                            r -> r.matcher().branch().equals(rule.matcher().branch())
                                    && r.matcher().path().equals(rule.matcher().path())
                                    && r.effect() == rule.effect());
                    if (!found) {
                        changedProtections.add(
                                rule.effect().name().toLowerCase(java.util.Locale.ROOT)
                                        + " on " + rule.matcher().branch()
                                        + rule.matcher().path().map(p -> "/" + p).orElse(""));
                    }
                }

                // Compare merge/lifecycle declarations (preconditions)
                List<String> changedPreconditions = new ArrayList<>();
                var currentMerge = currentPolicy.snapshot().pullRequestMergeDeclaration();
                var candidateMerge = candidatePolicy.snapshot().pullRequestMergeDeclaration();
                if (currentMerge.isEmpty() && candidateMerge.isPresent()) {
                    changedPreconditions.add("Pull-request merge precondition added");
                } else if (currentMerge.isPresent() && candidateMerge.isEmpty()) {
                    changedPreconditions.add("Pull-request merge precondition removed");
                }

                // Compare lifecycle transitions
                List<String> lifecycleEffects = new ArrayList<>();
                var currentTransitions = currentPolicy.snapshot().lifecycleTransitionDeclarations();
                var candidateTransitions = candidatePolicy.snapshot().lifecycleTransitionDeclarations();
                for (var candidate : candidateTransitions) {
                    boolean found = currentTransitions.stream().anyMatch(
                            t -> t.operation().name().equals(candidate.operation().name()));
                    if (!found) {
                        lifecycleEffects.add("New lifecycle transition: "
                                + candidate.operation().name());
                    }
                }
                for (var current : currentTransitions) {
                    boolean found = candidateTransitions.stream().anyMatch(
                            t -> t.operation().name().equals(current.operation().name()));
                    if (!found) {
                        lifecycleEffects.add("Removed lifecycle transition: "
                                + current.operation().name());
                    }
                }

                String impact = changedProtections.isEmpty() && changedPreconditions.isEmpty()
                        && lifecycleEffects.isEmpty()
                        ? "No material semantic changes detected"
                        : "Upgrade introduces " + changedProtections.size()
                                + " protection changes, " + changedPreconditions.size()
                                + " precondition changes, and " + lifecycleEffects.size()
                                + " lifecycle effects";

                return new UpgradeDiff(
                        currentVersion,
                        currentSemanticHash,
                        candidateVersion,
                        candidateSemanticHash,
                        List.copyOf(changedProtections),
                        List.copyOf(changedPreconditions),
                        List.copyOf(lifecycleEffects),
                        impact);
            }
        });
    }

    @Override
    public Mono<ConformanceReport> evaluate(String repositoryId, String bindingOrCandidateHash) {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                // Load the current binding for the repository
                RepositoryProfileBinding binding = loadCurrentBinding(repository, repositoryId);
                PublishedProfileVersion profile = loadProfile(
                        repository, binding.family(), binding.version());
                String snapshot = "snapshot-" + repositoryId + "-" + binding.revision();
                List<Violation> violations = new ArrayList<>();
                // Check if the candidate hash matches the binding hash
                if (!binding.semanticHash().equals(bindingOrCandidateHash)) {
                    violations.add(new Violation(
                            "GOV-CONFORMANCE-001",
                            "Candidate hash does not match current binding hash",
                            "Update the binding to match the candidate profile version"));
                }
                // Check bootstrap conformance
                CompiledPolicy compiled = CompiledPolicyPersistenceFields.decode(
                        profile.normalizedSemanticFields());
                compiled.snapshot().bootstrapDeclaration().ifPresent(bootstrap -> {
                    if (bootstrap.exactRefs().isEmpty()) {
                        violations.add(new Violation(
                                "GOV-CONFORMANCE-002",
                                "Bootstrap declaration has no required refs",
                                "Add at least one required ref to the bootstrap declaration"));
                    }
                });
                return new ConformanceReport(
                        bindingOrCandidateHash,
                        snapshot,
                        List.copyOf(violations),
                        false,
                        "");
            }
        });
    }

    @Override
    public Mono<PolicyHistory> history(String repositoryId) {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                List<PolicyHistoryPort.BindingEntry> bindingEntries = new ArrayList<>();
                List<PolicyHistoryPort.PolicyDecision> policyDecisions = new ArrayList<>();
                String prefix = "bindings/" + safe(repositoryId) + "/revisions/";
                Map<String, StoredEntry> entries = readEntries(repository, repository.resolve(REF));
                for (String path : entries.keySet().stream().sorted().toList()) {
                    if (!path.startsWith(prefix) || !path.endsWith("/manifest")) {
                        continue;
                    }
                    String encoded = readRequired(repository, path);
                    RepositoryProfileBinding binding = decodeBinding(encoded);
                    bindingEntries.add(new PolicyHistoryPort.BindingEntry(
                            binding.family(),
                            binding.version(),
                            binding.semanticHash(),
                            binding.revision(),
                            "governance-store",
                            "Repository governance binding",
                            binding.revision() == 1 ? "CREATED" : "UPGRADED"));
                }
                return new PolicyHistory(
                        List.copyOf(bindingEntries),
                        List.copyOf(policyDecisions));
            }
        });
    }

    @Override
    public Mono<ProfileCustomizationSource> resolveCustomizationSource(
            String family,
            String version) {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                PublishedProfileVersion profile = loadProfile(repository, family, version);
                return new ProfileCustomizationSource(
                        profile, findIntroducingRevision(repository, family, version));
            }
        });
    }

    @Override
    public Mono<RepositoryProfileBinding> create(RepositoryProfileBinding binding) {
        return blocking(() -> createBindingSynchronously(binding));
    }

    @Override
    public Mono<RepositoryProfileBinding> resolve(String repositoryId) {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                return loadCurrentBinding(repository, repositoryId);
            }
        });
    }

    @Override
    public Mono<RepositoryProfileBinding> appendCompatibleUpgrade(
            String repositoryId,
            long expectedCurrentRevision,
            String expectedCurrentSemanticHash,
            RepositoryProfileBinding nextBinding) {
        return blocking(() -> appendCompatibleUpgradeSynchronously(
                repositoryId, expectedCurrentRevision, expectedCurrentSemanticHash, nextBinding));
    }

    @Override
    public Mono<VerifiedGovernanceAuthority> verify(String repositoryId) {
        return blocking(() -> verifySynchronously(repositoryId));
    }

    @Override
    public Mono<Void> requireUnbound(String repositoryId) {
        return blocking(() -> {
            if (Files.notExists(gitDirectory, LinkOption.NOFOLLOW_LINKS)) return true;
            try (Repository repository = openExistingRepository()) {
                ObjectId head = repository.resolve(REF);
                if (head == null) throw new IllegalStateException("Private binding authority cannot be inspected");
                Map<String, StoredEntry> entries = readEntries(repository, head);
                for (String path : entries.keySet()) {
                    if (!path.startsWith("bindings/")) continue;
                    String pinned = head.name();
                    String manifest = readPinned(repository, entries, path, pinned, "LEGACY_KIND_VERIFICATION");
                    var fields = decodeCanonical(manifest, pinned, "LEGACY_KIND_VERIFICATION");
                    var binding = decodeBinding(manifest);
                    String id = binding.repositoryId();
                    if (!fields.keySet().equals(Set.of("repositoryId", "revision", "family", "version", "semanticHash"))
                            || !UUID.fromString(id).toString().equals(id)
                            || !path.equals(bindingRevisionPath(id, binding.revision())) || id.equals(repositoryId)) {
                        throw new IllegalStateException("Private binding authority contradicts the historical claim or is invalid");
                    }
                }
            }
            return true;
        }).then();
    }

    @Override
    public Mono<GovernanceAuthoritySnapshot> loadForProjectionRebuild() {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                ObjectId head = repository.resolve(REF);
                Map<String, StoredEntry> entries = readEntries(repository, head);
                List<PublishedProfileVersion> profiles = new ArrayList<>();
                List<RepositoryProfileBinding> bindings = new ArrayList<>();
                for (String path : entries.keySet().stream().sorted().toList()) {
                    if (path.startsWith("profiles/") && path.endsWith("/manifest")) {
                        Map<String, String> manifest = decode(readRequired(repository, path));
                        String family = manifest.get("family");
                        String version = manifest.get("version");
                        if (!path.equals(profileManifestPath(family, version))) {
                            throw new IllegalStateException("Authoritative profile path identity mismatch");
                        }
                        profiles.add(loadProfile(repository, family, version));
                    } else if (path.startsWith("bindings/") && path.endsWith("/manifest")) {
                        RepositoryProfileBinding binding = decodeBinding(readRequired(repository, path));
                        if (!path.equals(bindingRevisionPath(
                                binding.repositoryId(), binding.revision()))) {
                            throw new IllegalStateException("Authoritative binding path identity mismatch");
                        }
                        bindings.add(binding);
                    }
                }
                return new GovernanceAuthoritySnapshot(profiles, bindings);
            }
        });
    }

    /** Called inside an admitted bounded storage operation. Private authority writers take the same OS lock. */
    public <T> T whileCurrentBinding(RepositoryProfileBinding expected, Callable<T> effect) throws Exception {
        return withAuthorityLock(() -> {
            if (!expected.equals(verifySynchronously(expected.repositoryId()).binding())) throw new BindingUnavailable();
            return effect.call();
        });
    }

    /** Reserves both the binding and the verified immutable profile while the admitted worker publishes. */
    public <T> T whileCurrentProfile(VerifiedGovernanceAuthority expected, Callable<T> effect) throws Exception {
        return withAuthorityLock(() -> {
            var current = verifySynchronously(expected.binding().repositoryId());
            if (!expected.binding().equals(current.binding()) || !expected.profile().equals(current.profile())) {
                throw new BindingUnavailable();
            }
            return effect.call();
        });
    }

    public static final class BindingUnavailable extends IllegalStateException {
        public BindingUnavailable() { super("Governance binding changed or is being written"); }
    }

    // A second channel in the same JVM must not close a descriptor for a file already locked by this process.
    private static final Set<Path> ACTIVE_AUTHORITY_LOCKS = ConcurrentHashMap.newKeySet();

    @FunctionalInterface
    private interface LockedOperation<T, E extends Exception> { T run() throws E; }

    private <T, E extends Exception> T withAuthorityLock(LockedOperation<T, E> operation) throws IOException, E {
        Path lockPath = gitDirectory.toRealPath().resolve("magrathea-binding.guard");
        if (!ACTIVE_AUTHORITY_LOCKS.add(lockPath)) throw new BindingUnavailable();
        try (var file = FileChannel.open(lockPath, Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE, LinkOption.NOFOLLOW_LINKS),
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
                var lock = file.tryLock()) {
            if (lock == null) throw new BindingUnavailable();
            return operation.run();
        } finally {
            ACTIVE_AUTHORITY_LOCKS.remove(lockPath);
        }
    }

    private VerifiedGovernanceAuthority verifySynchronously(String repositoryId) {
        String pinned = null;
        try (Repository repository = openExistingRepository()) {
            ObjectId head = repository.resolve(REF);
            if (head == null) {
                throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT,
                        "AUTHORITY_HEAD_READ", null);
            }
            pinned = head.name();
            Map<String, StoredEntry> entries = readEntries(repository, head);
            String bindingPrefix = "bindings/" + safe(repositoryId) + "/";
            List<BindingEntry> candidates = new ArrayList<>();
            for (String path : entries.keySet().stream().sorted().toList()) {
                if (!path.startsWith("bindings/") || !path.endsWith("/manifest")) {
                    continue;
                }
                String encoded = readPinned(repository, entries, path, pinned, "BINDING_RECORD_READ");
                Map<String, String> values;
                RepositoryProfileBinding binding;
                try {
                    values = decodeCanonical(encoded, pinned, "BINDING_RECORD_READ");
                    if (!values.keySet().equals(Set.of(
                            "repositoryId", "revision", "family", "version", "semanticHash"))) {
                        throw new IllegalStateException("Non-canonical binding fields");
                    }
                    binding = decodeBinding(encoded);
                } catch (RuntimeException invalid) {
                    if (path.startsWith(bindingPrefix)) {
                        throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT,
                                "BINDING_RECORD_READ", pinned);
                    }
                    continue;
                }
                if (binding.repositoryId().equals(repositoryId)) {
                    candidates.add(new BindingEntry(path, binding));
                }
            }
            if (candidates.isEmpty()) {
                throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT,
                        "BINDING_HEAD_SELECTION", pinned);
            }
            long greatest = candidates.stream()
                    .mapToLong(entry -> entry.binding().revision()).max().orElseThrow();
            long greatestCount = candidates.stream()
                    .filter(entry -> entry.binding().revision() == greatest).count();
            if (greatestCount != 1) {
                throw integrity(GovernanceAuthorityIntegrityFailure.BINDING_HEAD_AMBIGUOUS,
                        "BINDING_HEAD_SELECTION", pinned);
            }
            Map<Long, BindingEntry> byRevision = new HashMap<>();
            for (BindingEntry candidate : candidates) {
                if (!candidate.path().equals(bindingRevisionPath(
                                repositoryId, candidate.binding().revision()))
                        || byRevision.put(candidate.binding().revision(), candidate) != null) {
                    throw integrity(GovernanceAuthorityIntegrityFailure.BINDING_HEAD_AMBIGUOUS,
                            "BINDING_HEAD_SELECTION", pinned);
                }
            }
            for (long revision = 1; revision <= greatest; revision++) {
                if (!byRevision.containsKey(revision)) {
                    throw integrity(GovernanceAuthorityIntegrityFailure.BINDING_HEAD_AMBIGUOUS,
                            "BINDING_HEAD_SELECTION", pinned);
                }
            }
            RepositoryProfileBinding binding = byRevision.get(greatest).binding();
            String sourcePath = profileSourcePath(binding.family(), binding.version());
            String manifestPath = profileManifestPath(binding.family(), binding.version());
            String source = readPinned(
                    repository, entries, sourcePath, pinned, "PROFILE_SOURCE_READ");
            String encodedManifest = readPinned(
                    repository, entries, manifestPath, pinned, "PROFILE_MANIFEST_READ");
            Map<String, String> manifest = decodeCanonical(
                    encodedManifest, pinned, "PROFILE_MANIFEST_READ");
            Set<String> requiredManifestFields = Set.of(
                    "family", "version", "semanticHash", "publisher",
                    "storageSchema", "compilerVersion");
            if (!manifest.keySet().containsAll(requiredManifestFields)
                    || manifest.get("publisher").isBlank()) {
                throw integrity(GovernanceAuthorityIntegrityFailure.SEMANTIC_HASH_MISMATCH,
                        "PROFILE_SEMANTIC_VERIFICATION", pinned);
            }
            if (!binding.family().equals(manifest.get("family"))
                    || !binding.version().equals(manifest.get("version"))
                    || !manifestPath.equals(profileManifestPath(
                            manifest.get("family"), manifest.get("version")))) {
                throw integrity(GovernanceAuthorityIntegrityFailure.SEMANTIC_HASH_MISMATCH,
                        "PROFILE_SEMANTIC_VERIFICATION", pinned);
            }
            if (!PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(
                            manifest.get("storageSchema"))
                    || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(
                            manifest.get("compilerVersion"))) {
                throw integrity(GovernanceAuthorityIntegrityFailure.STORAGE_FORMAT_UNSUPPORTED,
                        "PROFILE_STORAGE_COMPATIBILITY", pinned);
            }
            Map<String, String> normalized = new HashMap<>();
            for (Map.Entry<String, String> value : manifest.entrySet()) {
                if (value.getKey().startsWith("semanticField.")) {
                    normalized.put(value.getKey().substring("semanticField.".length()),
                            value.getValue());
                } else if (!List.of("family", "version", "semanticHash", "publisher",
                                "storageSchema", "compilerVersion").contains(value.getKey())) {
                    throw integrity(GovernanceAuthorityIntegrityFailure.SEMANTIC_HASH_MISMATCH,
                            "PROFILE_SEMANTIC_VERIFICATION", pinned);
                }
            }
            String recomputed;
            try {
                recomputed = CompiledPolicyPersistenceFields.decode(normalized)
                        .snapshot().semanticHash();
            } catch (RuntimeException invalid) {
                throw integrity(GovernanceAuthorityIntegrityFailure.SEMANTIC_HASH_MISMATCH,
                        "PROFILE_SEMANTIC_VERIFICATION", pinned);
            }
            String persistedHash = manifest.get("semanticHash");
            if (!recomputed.equals(persistedHash)
                    || !binding.semanticHash().equals(persistedHash)) {
                throw integrity(GovernanceAuthorityIntegrityFailure.SEMANTIC_HASH_MISMATCH,
                        "PROFILE_SEMANTIC_VERIFICATION", pinned);
            }
            PublishedProfileVersion profile = new PublishedProfileVersion(
                    manifest.get("family"), manifest.get("version"), persistedHash, source,
                    manifest.get("storageSchema"), manifest.get("compilerVersion"), normalized,
                    CompiledPolicyPersistenceFields.decode(normalized)
                            .snapshot().compatibleUpgradeDeclarations());
            return new VerifiedGovernanceAuthority(pinned, binding, profile);
        } catch (GovernanceAuthorityIntegrityFailure failure) {
            throw failure;
        } catch (IOException | RuntimeException failure) {
            throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT,
                    "AUTHORITY_HEAD_READ", pinned);
        }
    }

    private static String readPinned(
            Repository repository,
            Map<String, StoredEntry> entries,
            String path,
            String pinned,
            String stage) {
        StoredEntry entry = entries.get(path);
        if (entry == null) {
            throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT, stage, pinned);
        }
        try {
            return new String(repository.open(entry.objectId()).getBytes(), StandardCharsets.UTF_8);
        } catch (MissingObjectException missing) {
            throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT, stage, pinned);
        } catch (IOException unreadable) {
            throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT, stage, pinned);
        }
    }

    private static Map<String, String> decodeCanonical(
            String encoded, String pinned, String stage) {
        try {
            Map<String, String> values = decode(encoded);
            if (!encode(values).equals(encoded)) {
                throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT, stage, pinned);
            }
            return values;
        } catch (GovernanceAuthorityIntegrityFailure failure) {
            throw failure;
        } catch (RuntimeException invalid) {
            throw integrity(GovernanceAuthorityIntegrityFailure.MISSING_OBJECT, stage, pinned);
        }
    }

    private static GovernanceAuthorityIntegrityFailure integrity(
            String code, String stage, String pinned) {
        return new GovernanceAuthorityIntegrityFailure(code, stage, pinned);
    }

    /** Acceptance-visible history depth without exposing the governance Git repository as a hosted entity. */
    public Mono<Integer> commitCount() {
        return blocking(() -> {
            try (Repository repository = openRepository()) {
                ObjectId head = repository.resolve(REF);
                if (head == null) {
                    return 0;
                }
                int count = 0;
                try (RevWalk walk = new RevWalk(repository)) {
                    walk.markStart(walk.parseCommit(head));
                    for (RevCommit ignored : walk) {
                        count++;
                    }
                }
                return count;
            }
        });
    }

    private PublishedProfileVersion publishSynchronously(
            String authorizedPublisherId,
            PublishedProfileVersion profile) throws IOException {
        try (Repository repository = openRepository()) {
            String sourcePath = profileSourcePath(profile.family(), profile.version());
            String manifestPath = profileManifestPath(profile.family(), profile.version());
            if (exists(repository, sourcePath) || exists(repository, manifestPath)) {
                throw new IllegalStateException("Immutable profile version already exists");
            }
            Map<String, byte[]> additions = Map.of(
                    sourcePath, profile.sourceYaml().getBytes(StandardCharsets.UTF_8),
                    manifestPath, encodeProfile(profile, authorizedPublisherId).getBytes(StandardCharsets.UTF_8));
            commit(repository, additions, "Publish governance profile "
                    + profile.family() + " " + profile.version());
            return profile;
        }
    }

    private RepositoryProfileBinding createBindingSynchronously(
            RepositoryProfileBinding binding) throws IOException {
        if (binding.revision() != 1) {
            throw new IllegalArgumentException("Initial binding revision must be one");
        }
        try (Repository repository = openRepository()) {
            String path = bindingRevisionPath(binding.repositoryId(), binding.revision());
            if (exists(repository, path)) {
                throw new IllegalStateException("Repository binding already exists");
            }
            PublishedProfileVersion profile = loadProfile(repository, binding.family(), binding.version());
            if (!profile.semanticHash().equals(binding.semanticHash())) {
                throw new IllegalArgumentException("Binding hash does not match the published profile");
            }
            commit(repository, Map.of(path, encodeBinding(binding).getBytes(StandardCharsets.UTF_8)),
                    "Bind repository governance " + binding.repositoryId());
            return binding;
        }
    }

    private RepositoryProfileBinding appendCompatibleUpgradeSynchronously(
            String repositoryId,
            long expectedCurrentRevision,
            String expectedCurrentSemanticHash,
            RepositoryProfileBinding nextBinding) throws IOException {
        try (Repository repository = openRepository()) {
            RepositoryProfileBinding current = loadCurrentBinding(repository, repositoryId);
            if (current.revision() != expectedCurrentRevision
                    || !current.semanticHash().equals(expectedCurrentSemanticHash)) {
                throw new IllegalStateException("Compatible-upgrade binding compare-and-set failed");
            }
            if (!nextBinding.repositoryId().equals(repositoryId)
                    || nextBinding.revision() != Math.addExact(expectedCurrentRevision, 1)
                    || !nextBinding.family().equals(current.family())) {
                throw new IllegalArgumentException("Invalid compatible-upgrade binding append");
            }
            PublishedProfileVersion candidate = loadProfile(
                    repository, nextBinding.family(), nextBinding.version());
            if (!candidate.semanticHash().equals(nextBinding.semanticHash())) {
                throw new IllegalArgumentException("Upgrade binding hash does not match published candidate");
            }
            String path = bindingRevisionPath(repositoryId, nextBinding.revision());
            if (exists(repository, path)) {
                throw new IllegalStateException("Compatible-upgrade binding revision already exists");
            }
            commit(repository, Map.of(path, encodeBinding(nextBinding).getBytes(StandardCharsets.UTF_8)),
                    "Upgrade repository governance " + repositoryId + " to revision "
                            + nextBinding.revision());
            return nextBinding;
        }
    }

    private RepositoryProfileBinding loadCurrentBinding(
            Repository repository, String repositoryId) throws IOException {
        String prefix = "bindings/" + safe(repositoryId) + "/revisions/";
        RepositoryProfileBinding current = null;
        for (String path : readEntries(repository, repository.resolve(REF)).keySet()) {
            if (!path.startsWith(prefix) || !path.endsWith("/manifest")) {
                continue;
            }
            RepositoryProfileBinding candidate = decodeBinding(readRequired(repository, path));
            if (!candidate.repositoryId().equals(repositoryId)) {
                throw new IllegalStateException("Authoritative binding path identity mismatch");
            }
            if (current == null || candidate.revision() > current.revision()) {
                current = candidate;
            }
        }
        if (current == null) {
            throw new NoSuchElementException("Governance record not found");
        }
        return current;
    }

    private void commit(Repository repository, Map<String, byte[]> additions, String message)
            throws IOException {
        ObjectId expectedHead = repository.resolve(REF);
        Map<String, StoredEntry> entries = readEntries(repository, expectedHead);
        try (ObjectInserter inserter = repository.newObjectInserter()) {
            for (Map.Entry<String, byte[]> addition : additions.entrySet()) {
                ObjectId blob = inserter.insert(Constants.OBJ_BLOB, addition.getValue());
                entries.put(addition.getKey(), new StoredEntry(FileMode.REGULAR_FILE, blob));
            }
            ObjectId tree = writeTree(entries, inserter);
            CommitBuilder commit = new CommitBuilder();
            commit.setTreeId(tree);
            if (expectedHead != null) {
                commit.setParentId(expectedHead);
            }
            commit.setAuthor(COMMITTER);
            commit.setCommitter(COMMITTER);
            commit.setMessage(message);
            ObjectId commitId = inserter.insert(commit);
            inserter.flush();

            withAuthorityLock(() -> {
                RefUpdate update = repository.updateRef(REF);
                update.setExpectedOldObjectId(expectedHead == null ? ObjectId.zeroId() : expectedHead);
                update.setNewObjectId(commitId);
                update.setRefLogMessage(message, false);
                RefUpdate.Result result = update.update();
                if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD) {
                    throw new IllegalStateException("Governance Git compare-and-set failed: " + result);
                }
                return null;
            });
        }
    }

    private Map<String, StoredEntry> readEntries(Repository repository, ObjectId head) throws IOException {
        Map<String, StoredEntry> entries = new HashMap<>();
        if (head == null) {
            return entries;
        }
        try (RevWalk walk = new RevWalk(repository);
                TreeWalk tree = new TreeWalk(repository)) {
            tree.addTree(walk.parseCommit(head).getTree());
            tree.setRecursive(true);
            while (tree.next()) {
                entries.put(tree.getPathString(),
                        new StoredEntry(tree.getFileMode(0), tree.getObjectId(0)));
            }
        }
        return entries;
    }

    private ObjectId writeTree(Map<String, StoredEntry> entries, ObjectInserter inserter)
            throws IOException {
        DirCache cache = DirCache.newInCore();
        DirCacheBuilder builder = cache.builder();
        List<Map.Entry<String, StoredEntry>> sorted = new ArrayList<>(entries.entrySet());
        sorted.sort(Comparator.comparing(Map.Entry::getKey));
        for (Map.Entry<String, StoredEntry> stored : sorted) {
            DirCacheEntry entry = new DirCacheEntry(stored.getKey());
            entry.setFileMode(stored.getValue().mode());
            entry.setObjectId(stored.getValue().objectId());
            builder.add(entry);
        }
        builder.finish();
        return cache.writeTree(inserter);
    }

    private PublishedProfileVersion loadProfile(Repository repository, String family, String version)
            throws IOException {
        String source = readRequired(repository, profileSourcePath(family, version));
        Map<String, String> manifest = decode(readRequired(
                repository, profileManifestPath(family, version)));
        Map<String, String> normalizedFields = new HashMap<>();
        manifest.forEach((key, value) -> {
            if (key.startsWith("semanticField.")) {
                normalizedFields.put(key.substring("semanticField.".length()), value);
            }
        });
        return new PublishedProfileVersion(
                manifest.get("family"),
                manifest.get("version"),
                manifest.get("semanticHash"),
                source,
                manifest.get("storageSchema"),
                manifest.get("compilerVersion"),
                normalizedFields,
                CompiledPolicyPersistenceFields.decode(normalizedFields)
                        .snapshot().compatibleUpgradeDeclarations());
    }

    private String findIntroducingRevision(
            Repository repository,
            String family,
            String version) throws IOException {
        ObjectId head = repository.resolve(REF);
        if (head == null) {
            throw new NoSuchElementException("Governance record not found");
        }
        String sourcePath = profileSourcePath(family, version);
        String introducingRevision = null;
        try (RevWalk walk = new RevWalk(repository)) {
            RevCommit current = walk.parseCommit(head);
            while (existsAtRevision(repository, current, sourcePath)) {
                introducingRevision = current.name();
                if (current.getParentCount() == 0) {
                    break;
                }
                current = walk.parseCommit(current.getParent(0));
            }
        }
        if (introducingRevision == null) {
            throw new NoSuchElementException("Governance record not found");
        }
        return introducingRevision;
    }

    private boolean exists(Repository repository, String path) throws IOException {
        ObjectId head = repository.resolve(REF);
        if (head == null) {
            return false;
        }
        try (RevWalk walk = new RevWalk(repository)) {
            return existsAtRevision(repository, walk.parseCommit(head), path);
        }
    }

    private boolean existsAtRevision(
            Repository repository,
            RevCommit revision,
            String path) throws IOException {
        try (TreeWalk tree = TreeWalk.forPath(repository, path, revision.getTree())) {
            return tree != null;
        }
    }

    private String readRequired(Repository repository, String path) throws IOException {
        ObjectId head = repository.resolve(REF);
        if (head == null) {
            throw new NoSuchElementException("Governance record not found");
        }
        try (RevWalk walk = new RevWalk(repository);
                TreeWalk tree = TreeWalk.forPath(repository, path, walk.parseCommit(head).getTree())) {
            if (tree == null) {
                throw new NoSuchElementException("Governance record not found");
            }
            return new String(repository.open(tree.getObjectId(0)).getBytes(), StandardCharsets.UTF_8);
        }
    }

    private Repository openExistingRepository() throws IOException {
        if (!Files.isDirectory(gitDirectory)
                || !Files.isRegularFile(gitDirectory.resolve("config"))) {
            throw new IOException("Governance Git authority is unavailable");
        }
        Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
        if (!repository.isBare() || !repository.getObjectDatabase().exists()) {
            repository.close();
            throw new IOException("Governance Git authority is unavailable");
        }
        return repository;
    }

    private Repository openRepository() throws IOException {
        Files.createDirectories(gitDirectory.getParent());
        Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
        if (!repository.getObjectDatabase().exists()) {
            repository.create(true);
        }
        return repository;
    }

    private <T> Mono<T> blocking(CheckedSupplier<T> supplier) {
        return Mono.fromCallable(supplier::get).subscribeOn(scheduler);
    }

    private static String profileSourcePath(String family, String version) {
        return "profiles/" + safe(family) + "/" + safe(version) + "/profile.yaml";
    }

    private static String profileManifestPath(String family, String version) {
        return "profiles/" + safe(family) + "/" + safe(version) + "/manifest";
    }

    private static String bindingRevisionPath(String repositoryId, long revision) {
        return "bindings/" + safe(repositoryId) + "/revisions/" + revision + "/manifest";
    }

    private static String safe(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String encodeProfile(PublishedProfileVersion profile, String publisher) {
        Map<String, String> values = new HashMap<>();
        values.put("family", profile.family());
        values.put("version", profile.version());
        values.put("semanticHash", profile.semanticHash());
        values.put("publisher", publisher);
        values.put("storageSchema", profile.storageSchema());
        values.put("compilerVersion", profile.compilerVersion());
        profile.normalizedSemanticFields().forEach(
                (key, value) -> values.put("semanticField." + key, value));
        return encode(values);
    }

    private static String encodeBinding(RepositoryProfileBinding binding) {
        return encode(Map.of(
                "repositoryId", binding.repositoryId(),
                "revision", Long.toString(binding.revision()),
                "family", binding.family(),
                "version", binding.version(),
                "semanticHash", binding.semanticHash()));
    }

    private static RepositoryProfileBinding decodeBinding(String content) {
        Map<String, String> values = decode(content);
        return new RepositoryProfileBinding(
                values.get("repositoryId"),
                Long.parseLong(values.get("revision")),
                values.get("family"),
                values.get("version"),
                values.get("semanticHash"));
    }

    private static String encode(Map<String, String> values) {
        return values.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + safe(entry.getValue()))
                .reduce("", (left, line) -> left + line + "\n");
    }

    private static Map<String, String> decode(String content) {
        Map<String, String> values = new HashMap<>();
        content.lines().filter(line -> !line.isBlank()).forEach(line -> {
            int separator = line.indexOf('=');
            String key = line.substring(0, separator);
            String value = new String(Base64.getUrlDecoder().decode(line.substring(separator + 1)),
                    StandardCharsets.UTF_8);
            values.put(key, value);
        });
        return values;
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private record BindingEntry(
            String path,
            RepositoryProfileBinding binding) {
    }

    private record StoredEntry(FileMode mode, ObjectId objectId) {
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
