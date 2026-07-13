package works.magrathea.git.governance.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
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
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.repository.application.AppendCompatibleUpgradeBindingPort;
import works.magrathea.git.governance.repository.application.CreateInitialRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.GovernanceAuthoritySnapshot;
import works.magrathea.git.governance.repository.application.LoadGovernanceAuthorityForProjectionRebuildPort;
import works.magrathea.git.governance.repository.application.ProfileCustomizationSource;
import works.magrathea.git.governance.repository.application.PublishImmutableProfileVersionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolveProfileCustomizationSourcePort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;

/**
 * Private local bare-Git adapter for governance profile and binding revisions.
 * Blocking filesystem and JGit work is isolated on a dedicated bounded scheduler.
 */
public final class LocalBareGovernanceGitStore implements
        PublishImmutableProfileVersionPort,
        ResolvePublishedProfileVersionPort,
        ResolveProfileCustomizationSourcePort,
        CreateInitialRepositoryProfileBindingPort,
        ResolveCurrentRepositoryProfileBindingPort,
        AppendCompatibleUpgradeBindingPort,
        LoadGovernanceAuthorityForProjectionRebuildPort,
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

            RefUpdate update = repository.updateRef(REF);
            update.setExpectedOldObjectId(expectedHead == null ? ObjectId.zeroId() : expectedHead);
            update.setNewObjectId(commitId);
            update.setRefLogMessage(message, false);
            RefUpdate.Result result = update.update();
            if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD) {
                throw new IllegalStateException("Governance Git compare-and-set failed: " + result);
            }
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

    private record StoredEntry(FileMode mode, ObjectId objectId) {
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
