package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.ConfirmProfileUpgradeCommand;
import works.magrathea.git.governance.application.ConfirmProfileUpgradeUseCase;
import works.magrathea.git.governance.application.ConfirmedProfileUpgrade;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RebuildGovernanceProjectionsUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedCompatibleUpgradeConformanceAdapter;
import works.magrathea.git.governance.infrastructure.LocalFilesystemGovernanceProjectionStore;
import works.magrathea.git.governance.infrastructure.SqliteRequestProfileBindingStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeAuditRecord;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeConformanceRequest;
import works.magrathea.git.governance.repository.application.GovernanceAuthoritySnapshot;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.SemanticDiffAcknowledgement;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeConformanceEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RequiredRef;

public final class CompatibleProfileUpgradeSteps {

    private Path root;
    private String jdbcUrl;
    private SqliteNamespaceCatalogAdapter catalog;
    private SqliteRequestProfileBindingStore sqlite;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareHostedCompatibleUpgradeConformanceAdapter conformance;
    private LocalFilesystemGovernanceProjectionStore projections;
    private PublishProfileVersionUseCase publication;
    private ConfirmProfileUpgradeUseCase confirmation;
    private String repositoryId;
    private String canonicalPath;
    private String lifetimeFamily;
    private String actorId;
    private PublishedProfileVersion currentProfile;
    private PublishedProfileVersion candidateProfile;
    private ConfirmedProfileUpgrade result;
    private List<RepositoryProfileBinding> originalBindings;
    private int commitCountBeforeUpgrade;
    private int commitCountAfterUpgrade;
    private int completedAuditCount;
    private boolean staleConfirmationRejected;

    @Before("@REQ-GOV-007")
    public void prepareRealAuthorities() throws IOException {
        root = Path.of("target", "req-gov-007", UUID.randomUUID().toString());
        Files.createDirectories(root);
        jdbcUrl = "jdbc:sqlite:" + root.resolve("application.sqlite");
        catalog = new SqliteNamespaceCatalogAdapter(jdbcUrl, 2, 64);
        catalog.initialize().block();
        sqlite = new SqliteRequestProfileBindingStore(jdbcUrl, 2, 64);
        sqlite.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(root.resolve("governance.git"));
        publication = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit);
    }

    @After("@REQ-GOV-007")
    public void closeRealAuthorities() {
        if (projections != null) {
            projections.close();
        }
        if (conformance != null) {
            conformance.close();
        }
        if (governanceGit != null) {
            governanceGit.close();
        }
        if (sqlite != null) {
            sqlite.close();
        }
        if (catalog != null) {
            catalog.close();
        }
    }

    @Given("repository {string} is bound to {string} version {string} at binding revision {string} with its runtime-compiled current semantic hash")
    public void repositoryIsBoundAtRevisionWithRuntimeCompiledHash(
            String repository,
            String family,
            String version,
            String revisionText) throws IOException {
        canonicalPath = repository;
        lifetimeFamily = family;
        long revision = Long.parseLong(revisionText);
        requireEqual(7L, revision, "scenario history revision");
        UUID repositoryUuid = UUID.randomUUID();
        repositoryId = repositoryUuid.toString();
        createCatalogRepository(repositoryUuid, repository, family);

        String currentYaml = policyYaml(
                family, version, null, null, List.of(), "deny", "legacy");
        currentProfile = publication.publish(new PublishProfileVersionCommand(
                "governance-publisher", family, version, currentYaml)).block();
        requireEqual(currentYaml, currentProfile.sourceYaml(), "public current YAML retained");
        require(currentProfile.semanticHash().startsWith("sha256:"),
                "current semantic hash compiled at runtime");
        requireEqual(currentProfile.semanticHash(),
                CompiledPolicyPersistenceFields.decode(currentProfile.normalizedSemanticFields())
                        .snapshot().semanticHash(),
                "runtime-compiled current semantic hash reproduces from public fields");

        RepositoryProfileBinding binding = governanceGit.create(new RepositoryProfileBinding(
                repositoryId, 1, family, version, currentProfile.semanticHash())).block();
        for (long nextRevision = 2; nextRevision <= revision; nextRevision++) {
            binding = governanceGit.appendCompatibleUpgrade(
                    repositoryId,
                    nextRevision - 1,
                    currentProfile.semanticHash(),
                    new RepositoryProfileBinding(
                            repositoryId, nextRevision, family, version, currentProfile.semanticHash()))
                    .block();
        }
        requireEqual(revision, binding.revision(), "real Governance Git binding history");
        originalBindings = bindingHistory();
        requireEqual((int) revision, originalBindings.size(), "initial immutable binding history");

        createHostedRepositoryWithMainAndDevelop(root.resolve("hosted.git"));
        conformance = new LocalBareHostedCompatibleUpgradeConformanceAdapter(
                repositoryId, root.resolve("hosted.git"));
    }

    @Given("candidate public YAML for {string} version {string} compiles at runtime to the candidate semantic hash and declares one direct compatible-upgrade edge from exact version {string} and the runtime-compiled current semantic hash")
    public void candidatePublicYamlCompilesWithExactDirectEdge(
            String family,
            String version,
            String sourceVersion) {
        requireEqual(lifetimeFamily, family, "candidate lifetime family");
        String candidateYaml = policyYaml(
                family,
                version,
                sourceVersion,
                currentProfile.semanticHash(),
                List.of("refs/heads/main", "refs/heads/develop"),
                "allow",
                "main");
        candidateProfile = publication.publish(new PublishProfileVersionCommand(
                "governance-publisher", family, version, candidateYaml)).block();
        requireEqual(candidateYaml, candidateProfile.sourceYaml(), "candidate public YAML retained");
        require(candidateProfile.semanticHash().startsWith("sha256:"),
                "candidate semantic hash compiled at runtime");
        require(!candidateProfile.semanticHash().equals(currentProfile.semanticHash()),
                "changed public YAML compiles to a distinct candidate hash");
        requireEqual(1, candidateProfile.compatibleUpgradeDeclarations().size(),
                "public compiler retained one direct declaration");
        var declaration = candidateProfile.compatibleUpgradeDeclarations().getFirst();
        requireEqual(sourceVersion, declaration.sourceVersion(), "direct edge exact source version");
        requireEqual(currentProfile.semanticHash(), declaration.sourceSemanticHash(),
                "direct edge runtime-compiled current hash");

        assertUnsafeCompatibleUpgradeYamlIsRejected(version);
        restartGovernanceGit();
        PublishedProfileVersion reloaded = governanceGit.resolve(family, version).block();
        requireEqual(candidateProfile.semanticHash(), reloaded.semanticHash(),
                "immutable publication reload semantic hash");
        requireEqual(candidateProfile.compatibleUpgradeDeclarations(),
                reloaded.compatibleUpgradeDeclarations(), "immutable publication reload declaration");
        requireEqual(candidateProfile.semanticHash(),
                CompiledPolicyPersistenceFields.decode(reloaded.normalizedSemanticFields())
                        .snapshot().semanticHash(),
                "persistence-field semantic hash");
        candidateProfile = reloaded;
    }

    @Given("that direct edge requires current real refs {string} and {string}")
    public void directEdgeRequiresCurrentRealRefs(String firstRef, String secondRef) {
        List<RequiredRef> expectedRefs = List.of(new RequiredRef(firstRef), new RequiredRef(secondRef))
                .stream()
                .sorted()
                .toList();
        requireEqual(expectedRefs,
                candidateProfile.compatibleUpgradeDeclarations().getFirst().requiredRefs(),
                "exact required refs compiled from the direct edge");
    }

    @Given("{string} remains authorized at execution time and her semantic-diff acknowledgement is bound to the repository, revision {string}, the runtime-compiled current semantic hash, and the runtime-compiled candidate semantic hash")
    public void actorRemainsAuthorizedWithExactAcknowledgement(String actor, String revisionText) {
        actorId = actor;
        long revision = Long.parseLong(revisionText);
        sqlite.grantRequester(actorId, repositoryId).block();
        SemanticDiffAcknowledgement acknowledgement = new SemanticDiffAcknowledgement(
                actorId,
                repositoryId,
                revision,
                currentProfile.semanticHash(),
                candidateProfile.semanticHash());
        sqlite.acknowledgeSemanticDiff(acknowledgement).block();
        requireEqual(acknowledgement, sqlite.resolveSemanticDiffAcknowledgement(
                        actorId,
                        repositoryId,
                        revision,
                        currentProfile.semanticHash(),
                        candidateProfile.semanticHash())
                .block(), "actor-bound exact semantic-diff acknowledgement");
        wireConfirmation();
    }

    @Given("conformance evidence bound to revision {string} and both runtime-compiled semantic hashes observes current real refs {string} and {string} and reports candidate conformance")
    public void realJgitConformanceEvidenceIsExactlyBound(
            String revisionText,
            String firstRef,
            String secondRef) {
        long revision = Long.parseLong(revisionText);
        List<RequiredRef> requiredRefs = List.of(new RequiredRef(firstRef), new RequiredRef(secondRef))
                .stream()
                .sorted()
                .toList();
        CompatibleUpgradeConformanceEvidence evidence = conformance
                .inspectCompatibleUpgradeConformance(new CompatibleUpgradeConformanceRequest(
                        repositoryId,
                        revision,
                        currentProfile.semanticHash(),
                        candidateProfile.semanticHash(),
                        requiredRefs))
                .block();
        requireEqual(revision, evidence.expectedBindingRevision(), "conformance revision binding");
        requireEqual(currentProfile.semanticHash(), evidence.currentSemanticHash(),
                "conformance current-hash binding");
        requireEqual(candidateProfile.semanticHash(), evidence.candidateSemanticHash(),
                "conformance candidate-hash binding");
        requireEqual(requiredRefs, evidence.observedRequiredRefs(),
                "real JGit observes all exact required refs");
        commitCountBeforeUpgrade = governanceGit.commitCount().block();
    }

    @When("{string} confirms the upgrade with expected binding revision {string}, the runtime-compiled current semantic hash, and the runtime-compiled candidate semantic hash")
    public void actorConfirmsExactRuntimeCompiledUpgrade(String actor, String expectedRevision) {
        requireEqual(actorId, actor, "confirming actor");
        result = confirmation.confirm(command(Long.parseLong(expectedRevision))).block();
    }

    @Then("exact binding revision {string} pins {string} version {string} and the runtime-compiled candidate semantic hash")
    public void exactBindingPinsRuntimeCompiledCandidate(
            String revisionText,
            String family,
            String version) {
        long revision = Long.parseLong(revisionText);
        RepositoryProfileBinding binding = result.binding();
        requireEqual(revision, binding.revision(), "new exact revision");
        requireEqual(family, binding.family(), "candidate family");
        requireEqual(version, binding.version(), "candidate version");
        requireEqual(candidateProfile.semanticHash(), binding.semanticHash(),
                "runtime-compiled candidate hash");
        requireEqual(binding, governanceGit.resolve(repositoryId).block(),
                "current Governance Git binding");
        commitCountAfterUpgrade = governanceGit.commitCount().block();
        requireEqual(commitCountBeforeUpgrade + 1, commitCountAfterUpgrade,
                "one immutable Governance Git append");

        projections = new LocalFilesystemGovernanceProjectionStore(root.resolve("projections"));
        new RebuildGovernanceProjectionsUseCase(governanceGit, projections).rebuild().block();
        PublishedProfileVersion projected = projections
                .resolveProjectedProfile(candidateProfile.family(), candidateProfile.version()).block();
        requireEqual(candidateProfile.semanticHash(), projected.semanticHash(),
                "projection rebuild semantic hash");
        requireEqual(candidateProfile.compatibleUpgradeDeclarations(),
                projected.compatibleUpgradeDeclarations(), "projection rebuild declaration");
        requireEqual(binding, projections.resolveProjectedBinding(repositoryId).block(),
                "projection rebuild current binding");
    }

    @Then("binding revisions {string} through {string} remain immutable and retained")
    public void priorBindingRevisionsRemainImmutableAndRetained(
            String firstRevisionText,
            String lastRevisionText) {
        int firstRevision = Integer.parseInt(firstRevisionText);
        int lastRevision = Integer.parseInt(lastRevisionText);
        requireEqual(1, firstRevision, "first retained revision");
        List<RepositoryProfileBinding> history = bindingHistory();
        requireEqual(lastRevision + 1, history.size(), "retained history plus new revision");
        requireEqual(originalBindings, history.subList(0, lastRevision),
                "revisions 1 through 7 remain byte-for-byte immutable");
        for (int index = 0; index < history.size(); index++) {
            requireEqual((long) index + 1, history.get(index).revision(),
                    "contiguous retained binding revision");
        }
    }

    @Then("no binding follows a moving {string} version")
    public void noBindingFollowsMovingAlias(String alias) {
        requireEqual("latest", alias, "forbidden moving alias");
        GovernanceAuthoritySnapshot authority = governanceGit.loadForProjectionRebuild().block();
        require(authority.bindings().stream().noneMatch(binding -> binding.version().equalsIgnoreCase(alias)),
                "no moving alias binding");
    }

    @Then("a durable completed upgrade audit records actor {string}, expected revision {string}, both runtime-compiled semantic hashes, resulting revision {string}, and decision {string}")
    public void completedUpgradeAuditIsDurableAndExact(
            String actor,
            String expectedRevisionText,
            String resultingRevisionText,
            String decisionCode) {
        long expectedRevision = Long.parseLong(expectedRevisionText);
        long resultingRevision = Long.parseLong(resultingRevisionText);
        requireEqual(actorId, actor, "audit scenario actor");
        requireEqual(decisionCode, result.decisionCode(), "use-case decision code");
        restartSqlite();
        require(sqlite.resolveSemanticDiffAcknowledgement(
                        actorId,
                        repositoryId,
                        expectedRevision,
                        currentProfile.semanticHash(),
                        candidateProfile.semanticHash())
                .blockOptional().isPresent(), "semantic acknowledgement survives SQLite restart");
        List<CompatibleUpgradeAuditRecord> audits = sqlite.findCompatibleUpgradeAudits(repositoryId).block();
        completedAuditCount = (int) audits.stream()
                .filter(audit -> audit.status().equals("COMPLETED"))
                .count();
        requireEqual(1, audits.size(), "durable upgrade audit count");
        requireEqual(1, completedAuditCount, "durable completed audit count");
        CompatibleUpgradeAuditRecord audit = audits.getFirst();
        requireEqual("COMPLETED", audit.status(), "durable audit status");
        requireEqual(result.auditId(), audit.intent().auditId(), "audit identity");
        requireEqual(actor, audit.intent().actorId(), "audit actor");
        requireEqual(expectedRevision, audit.intent().expectedBindingRevision(),
                "audit expected revision");
        requireEqual(currentProfile.semanticHash(), audit.intent().currentSemanticHash(),
                "audit current hash");
        requireEqual(candidateProfile.semanticHash(), audit.intent().candidateSemanticHash(),
                "audit candidate hash");
        requireEqual(resultingRevision, audit.resultingRevision(), "audit resulting revision");
        requireEqual(candidateProfile.family(), audit.resultingFamily(), "audit resulting family");
        requireEqual(candidateProfile.version(), audit.resultingVersion(), "audit resulting version");
        requireEqual(candidateProfile.semanticHash(), audit.resultingSemanticHash(),
                "audit resulting actual hash");
        requireEqual(decisionCode, audit.decisionCode(), "domain audit decision");
    }

    @When("{string} repeats that confirmation with stale expected binding revision {string}, the prior runtime-compiled current semantic hash, and the same runtime-compiled candidate semantic hash")
    public void actorRepeatsStaleExactConfirmation(String actor, String staleRevisionText) {
        requireEqual(actorId, actor, "repeating actor");
        try {
            confirmation.confirm(command(Long.parseLong(staleRevisionText))).block();
        } catch (RuntimeException expected) {
            staleConfirmationRejected = true;
            return;
        }
        throw new AssertionError("Expected stale logical compare-and-swap confirmation to fail");
    }

    @Then("logical compare-and-swap rejects the stale confirmation without creating binding revision {string}")
    public void logicalCompareAndSwapRejectsWithoutRevision(String forbiddenRevisionText) {
        long forbiddenRevision = Long.parseLong(forbiddenRevisionText);
        require(staleConfirmationRejected, "stale confirmation rejected");
        requireEqual(commitCountAfterUpgrade, governanceGit.commitCount().block(),
                "stale confirmation creates no Governance Git commit");
        require(bindingHistory().stream().noneMatch(binding -> binding.revision() == forbiddenRevision),
                "forbidden binding revision was not created");
    }

    @Then("binding revision {string} remains current")
    public void bindingRevisionRemainsCurrent(String revisionText) {
        RepositoryProfileBinding current = governanceGit.resolve(repositoryId).block();
        requireEqual(Long.parseLong(revisionText), current.revision(), "current binding revision");
        requireEqual(result.binding(), current, "stale confirmation leaves exact binding current");
    }

    @Then("no additional completed upgrade audit is recorded")
    public void noAdditionalCompletedUpgradeAuditIsRecorded() {
        restartSqlite();
        List<CompatibleUpgradeAuditRecord> audits = sqlite.findCompatibleUpgradeAudits(repositoryId).block();
        long completed = audits.stream().filter(audit -> audit.status().equals("COMPLETED")).count();
        requireEqual(completedAuditCount, (int) completed, "no additional completed upgrade audit");
        requireEqual(completedAuditCount, audits.size(), "stale attempt creates no audit record");
    }

    private List<RepositoryProfileBinding> bindingHistory() {
        GovernanceAuthoritySnapshot authority = governanceGit.loadForProjectionRebuild().block();
        return authority.bindings().stream()
                .filter(binding -> binding.repositoryId().equals(repositoryId))
                .sorted((left, right) -> Long.compare(left.revision(), right.revision()))
                .toList();
    }

    private ConfirmProfileUpgradeCommand command(long expectedRevision) {
        return new ConfirmProfileUpgradeCommand(
                actorId,
                canonicalPath,
                candidateProfile.family(),
                candidateProfile.version(),
                expectedRevision,
                currentProfile.semanticHash(),
                candidateProfile.semanticHash(),
                PublishedProfileVersion.CURRENT_STORAGE_SCHEMA,
                PublishedProfileVersion.CURRENT_COMPILER_VERSION);
    }

    private void wireConfirmation() {
        confirmation = new ConfirmProfileUpgradeUseCase(
                sqlite,
                governanceGit,
                governanceGit,
                sqlite,
                sqlite,
                conformance,
                sqlite,
                governanceGit);
    }

    private void restartGovernanceGit() {
        governanceGit.close();
        governanceGit = new LocalBareGovernanceGitStore(root.resolve("governance.git"));
        publication = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit);
    }

    private void restartSqlite() {
        sqlite.close();
        sqlite = new SqliteRequestProfileBindingStore(jdbcUrl, 2, 64);
        sqlite.initialize().block();
        wireConfirmation();
    }

    private void createCatalogRepository(UUID id, String repository, String family) {
        List<String> segments = List.of(repository.split("/"));
        List<String> groups = segments.subList(0, segments.size() - 1);
        List<String> current = new ArrayList<>();
        for (String segment : groups) {
            NamespacePath parent = current.isEmpty() ? null : new NamespacePath(List.copyOf(current));
            current.add(segment);
            catalog.createGroup(new GroupRow(new NamespacePath(List.copyOf(current)), parent)).block();
        }
        NamespacePath groupPath = new NamespacePath(List.copyOf(groups));
        catalog.createGovernedRepositoryPending(
                new RepositoryRow(
                        id,
                        groupPath,
                        segments.getLast(),
                        new NamespacePath(segments)),
                new GovernedRepositoryMetadataRow(
                        id,
                        repository,
                        family,
                        "GOVERNANCE_WRITABLE"))
                .block();
    }

    private void assertUnsafeCompatibleUpgradeYamlIsRejected(String candidateVersion) {
        StrictPolicyYamlValidator validator = new StrictPolicyYamlValidator();
        List<String> unsafe = List.of(
                policyYaml(lifetimeFamily, candidateVersion, "latest", currentProfile.semanticHash(),
                        List.of("refs/heads/main"), "allow", "main"),
                policyYaml(lifetimeFamily, candidateVersion, ">=1.0.0", currentProfile.semanticHash(),
                        List.of("refs/heads/main"), "allow", "main"),
                policyYaml(lifetimeFamily, candidateVersion, "1.0.0", currentProfile.semanticHash(),
                        List.of("refs/heads/*"), "allow", "main"),
                policyYaml(lifetimeFamily, candidateVersion, "1.0.0", currentProfile.semanticHash(),
                        List.of("main"), "allow", "main"),
                policyYaml(lifetimeFamily, candidateVersion, "1.0.0", currentProfile.semanticHash(),
                        List.of("refs/heads/main"), "allow", "main")
                        .replace("sourceVersion:", "unknownUpgradeField: forbidden\n        sourceVersion:"),
                policyYaml(lifetimeFamily, candidateVersion, "1.0.0", currentProfile.semanticHash(),
                        List.of("refs/heads/main"), "allow", "main")
                        .replace("sourceVersion: 1.0.0", "sourceVersion: &source 1.0.0")
                        .replace("sourceSemanticHash:", "alias: *source\n        sourceSemanticHash:"));
        for (String yaml : unsafe) {
            require(validator.validate(yaml).block()
                            instanceof works.magrathea.git.governance.application.PolicyYamlValidation.Rejected,
                    "unsafe compatible-upgrade YAML rejected");
        }
    }

    private static String policyYaml(
            String family,
            String version,
            String sourceVersion,
            String sourceHash,
            List<String> requiredRefs,
            String effect,
            String branch) {
        String upgrades = sourceVersion == null ? "" : """
                  compatibleUpgrades:
                    - sourceVersion: %s
                      sourceSemanticHash: %s
                      requiredRefs:
                %s
                """.formatted(sourceVersion, sourceHash, requiredRefs.stream()
                        .map(ref -> "        - " + ref)
                        .reduce("", (left, line) -> left + line + "\n"));
        return """
                apiVersion: magrathea.repository-governance.policy/v1
                kind: RepositoryPolicy
                metadata:
                  name: compatible-upgrade
                  family: %s
                  version: %s
                policy:
                %s  rules:
                    - effect: %s
                      matcher:
                        branch: %s
                        path: refs/heads
                """.formatted(family, version, upgrades, effect, branch);
    }

    private static void createHostedRepositoryWithMainAndDevelop(Path gitDirectory) throws IOException {
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build()) {
            repository.create(true);
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                ObjectId tree = DirCache.newInCore().writeTree(inserter);
                CommitBuilder commit = new CommitBuilder();
                commit.setTreeId(tree);
                PersonIdent author = new PersonIdent("Acceptance", "acceptance@localhost");
                commit.setAuthor(author);
                commit.setCommitter(author);
                commit.setMessage("Seed exact main and develop refs");
                ObjectId commitId = inserter.insert(commit);
                inserter.flush();
                updateRef(repository, "refs/heads/main", commitId);
                updateRef(repository, "refs/heads/develop", commitId);
            }
        }
    }

    private static void updateRef(Repository repository, String name, ObjectId objectId)
            throws IOException {
        RefUpdate update = repository.updateRef(name);
        update.setExpectedOldObjectId(ObjectId.zeroId());
        update.setNewObjectId(objectId);
        RefUpdate.Result result = update.update();
        require(result == RefUpdate.Result.NEW, "created exact hosted ref " + name);
    }

    private static void expectFailure(Runnable operation, String description) {
        try {
            operation.run();
        } catch (RuntimeException expected) {
            return;
        }
        throw new AssertionError("Expected failure of " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError(description);
        }
    }
}
