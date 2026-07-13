package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.CreateGovernedRepositoryCommand;
import works.magrathea.git.governance.application.CreateGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.ExactRepositoryBinding;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryCommand;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.InstalledGovernanceProfileAuthority.ExactInstalledProfile;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RebuildGovernanceProjectionsUseCase;
import works.magrathea.git.governance.application.RepositoryBootstrapReceipt;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.LocalFilesystemGovernanceProjectionStore;
import works.magrathea.git.governance.infrastructure.SqliteBootstrapProvenanceStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.BootstrapProvenance;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;

public final class ClassicRepositoryBootstrapSteps {

    private Path database;
    private SqliteNamespaceCatalogAdapter catalogSqlite;
    private SqliteBootstrapProvenanceStore provenanceStore;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareHostedRepositoryBootstrapAdapter hostedGit;
    private LocalFilesystemGovernanceProjectionStore projections;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private NamespaceCatalogService namespaceCatalog;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private CompiledPolicy compiledPolicy;
    private String repositoryId;
    private String seedCommitId;
    private RepositoryBootstrapReceipt receipt;
    private RepositoryBootstrapReceipt replayReceipt;
    private Map<String, String> completeRefs;
    private boolean snapshotConformanceVerified;

    @Before("@REQ-GOV-008 or @REQ-GOV-009")
    public void prepareRealStores() throws IOException {
        Path scenario = Path.of("target", "repository-bootstrap", UUID.randomUUID().toString());
        database = Files.createTempFile("repository-bootstrap-", ".sqlite");
        catalogSqlite = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        catalogSqlite.initialize().block();
        provenanceStore = new SqliteBootstrapProvenanceStore("jdbc:sqlite:" + database, 1, 16);
        provenanceStore.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBareHostedRepositoryBootstrapAdapter(scenario.resolve("hosted"));
        projections = new LocalFilesystemGovernanceProjectionStore(scenario.resolve("projections"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        namespaceCatalog = new NamespaceCatalogService(catalogSqlite, catalogSqlite);
        namespaceCatalog.createHierarchy(path("engineering/platform")).block();
    }

    @After("@REQ-GOV-008 or @REQ-GOV-009")
    public void closeRealStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (projections != null) projections.close();
        if (hostedGit != null) hostedGit.close();
        if (governanceGit != null) governanceGit.close();
        if (provenanceStore != null) provenanceStore.close();
        if (catalogSqlite != null) catalogSqlite.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("a new repository is non-writable and bound to an exact {string} version and hash")
    public void createPendingRepositoryWithExactBinding(String family) {
        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(candidate -> candidate.family().equals(family)).single().block();
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", family, bundled.version(), bundled.yaml())).block();
        compiledPolicy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        var declaration = compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow(
                () -> new AssertionError("Bundled YAML must compile a typed bootstrap declaration"));
        requireEqual(List.of("refs/heads/main"), declaration.exactRefs(), "bootstrap refs");
        requireEqual("INITIALIZE", declaration.operation().name(), "bootstrap operation");
        requireEqual("REQUIRED", declaration.atomicity().name(), "bootstrap atomicity");

        var creation = createPending("road-runner", family);
        repositoryId = creation.repositoryId().toString();
        binding = governanceGit.resolve(repositoryId).block();
        requireEqual(profile.semanticHash(), binding.semanticHash(), "exact binding hash");
        requireEqual("GOVERNANCE_BOOTSTRAP_PENDING", provenanceStore.writeState(repositoryId).block(),
                "pre-bootstrap write state");

        new RebuildGovernanceProjectionsUseCase(governanceGit, projections).rebuild().block();
        var rebuilt = projections.resolveProjectedProfile(family, profile.version()).block();
        var rebuiltPolicy = CompiledPolicyPersistenceFields.decode(rebuilt.normalizedSemanticFields());
        requireEqual(compiledPolicy.snapshot().semanticHash(), rebuiltPolicy.snapshot().semanticHash(),
                "rebuild semantic hash");
        requireEqual(compiledPolicy.snapshot().bootstrapDeclaration(),
                rebuiltPolicy.snapshot().bootstrapDeclaration(), "rebuild bootstrap declaration");
    }

    @Given("its refs are in the expected uninitialized state")
    public void refsAreUninitialized() {
        requireEqual(Map.of(), hostedGit.refs(repositoryId).block(), "initial complete ref snapshot");
    }

    @When("an authorized actor invokes the profile's typed initialization with an exact seed commit and idempotency key")
    public void invokeTypedInitialization() {
        seedCommitId = hostedGit.createSeedCommit(repositoryId).block();
        require(Boolean.TRUE.equals(hostedGit.isCommit(repositoryId, seedCommitId).block()),
                "exact seed is a real commit");
        var command = command(repositoryId, seedCommitId, "classic-bootstrap-1");
        var useCase = bootstrapUseCase();
        receipt = useCase.initialize(command).block();
        replayReceipt = useCase.initialize(command).block();
        require(replayReceipt.idempotentReplay(), "same-key retry returns durable result");
        requireEqual(receipt.resultingRefs(), replayReceipt.resultingRefs(), "same-key retry refs");
    }

    @Given("branch {string} is unborn")
    public void branchIsUnborn(String branch) {
        requireEqual("main", branch, "scenario branch");
        requireEqual(Map.of(), hostedGit.refs(repositoryId).block(), "unborn hosted refs");
    }

    @When("an authorized actor initializes protected main at exact seed object ID {string}")
    public void initializeProtectedMain(String seedLabel) {
        requireEqual("S1", seedLabel, "scenario seed label");
        seedCommitId = hostedGit.createSeedCommit(repositoryId).block();
        require(Boolean.TRUE.equals(hostedGit.isCommit(repositoryId, seedCommitId).block()),
                "S1 is a real exact commit object");
        var useCase = bootstrapUseCase();
        var initialization = command(repositoryId, seedCommitId, "protected-main-bootstrap-1");
        receipt = useCase.initialize(initialization).block();
        replayReceipt = useCase.initialize(initialization).block();

        String laterSeed = hostedGit.createSeedCommit(repositoryId).block();
        try {
            useCase.initialize(command(repositoryId, laterSeed, "protected-main-bootstrap-2")).block();
            throw new AssertionError("A later initialization must fail");
        } catch (RuntimeException expected) {
            requireEqual(Map.of("refs/heads/main", seedCommitId), hostedGit.refs(repositoryId).block(),
                    "later initialization cannot move main");
        }
    }

    @Then("the one-time server operation creates {string} from expected zero to {string}")
    public void verifyOneTimeExpectedZeroCreation(String branch, String seedLabel) {
        requireEqual("main", branch, "created branch");
        requireEqual("S1", seedLabel, "created seed label");
        requireEqual(Map.of("refs/heads/main", seedCommitId), receipt.resultingRefs(),
                "expected-zero creation result");
        require(replayReceipt.idempotentReplay(), "same-key replay is safe");
        requireEqual(receipt.resultingRefs(), replayReceipt.resultingRefs(), "replayed result");
    }

    @Then("the resulting snapshot and bootstrap provenance are verified before writability")
    public void verifyProtectedSnapshotProvenanceAndWritability() {
        completeRefs = hostedGit.refs(repositoryId).block();
        var candidate = compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow()
                .candidate(seedCommitId, true);
        require(compiledPolicy.checkBootstrap(candidate).conforms(),
                "compiled bootstrap declaration accepts the complete result");
        BootstrapProvenance stored = provenanceStore.find(
                repositoryId, "protected-main-bootstrap-1").block();
        requireEqual(BootstrapProvenance.Outcome.VERIFIED_WRITABLE, stored.outcome(),
                "verified bootstrap provenance");
        requireEqual(completeRefs, stored.resultingRefs(), "verified provenance refs");
        require(receipt.writable(), "verified receipt is writable");
        requireEqual("GOVERNANCE_WRITABLE", provenanceStore.writeState(repositoryId).block(),
                "writability after verification");
        snapshotConformanceVerified = true;
    }

    @Then("later changes to {string} remain subject to the profile's ordinary pull-request rule")
    public void ordinaryProtectedMainMutationRemainsDenied(String branch) {
        require(snapshotConformanceVerified, "bootstrap verification completed");
        requireEqual(Decision.DENY,
                compiledPolicy.evaluate(new InputFacts(branch, java.util.Optional.empty())).decision(),
                "same active compiled policy denies ordinary main mutation");
        requireEqual(Map.of("refs/heads/main", seedCommitId), hostedGit.refs(repositoryId).block(),
                "ordinary evaluation does not move main");
    }

    @Then("the complete candidate ref snapshot is checked against the selected classic profile")
    public void verifyCompleteCandidateSnapshot() {
        completeRefs = hostedGit.refs(repositoryId).block();
        requireEqual(Map.of("refs/heads/main", seedCommitId), completeRefs,
                "complete resulting hosted ref snapshot");
        var candidate = compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow()
                .candidate(seedCommitId, true);
        require(compiledPolicy.checkBootstrap(candidate).conforms(), "compiled bootstrap conformance");
        requireEqual(Decision.ALLOW,
                compiledPolicy.evaluate(new InputFacts("main", java.util.Optional.empty())).decision(),
                "ordinary classic main rule");
        snapshotConformanceVerified = true;
    }

    @Then("bootstrap provenance records the repository, actor, binding, seed, created refs, and outcome")
    public void verifyDurableProvenance() {
        BootstrapProvenance stored = provenanceStore.find(repositoryId, "classic-bootstrap-1").block();
        requireEqual(repositoryId, stored.repositoryId(), "provenance repository");
        requireEqual("alice", stored.actorId(), "provenance actor");
        requireEqual(binding.revision(), stored.bindingRevision(), "provenance binding revision");
        requireEqual(profile.semanticHash(), stored.semanticHash(), "provenance semantic hash");
        requireEqual(seedCommitId, stored.seedCommitId(), "provenance seed");
        requireEqual(completeRefs, stored.resultingRefs(), "provenance refs");
        requireEqual(BootstrapProvenance.Outcome.VERIFIED_WRITABLE, stored.outcome(),
                "provenance outcome");
    }

    @Then("the repository becomes writable only after the resulting snapshot is verified")
    public void writableOnlyAfterVerificationAndFailuresRemainClosed() {
        require(snapshotConformanceVerified, "snapshot verification precedes acceptance");
        require(receipt.writable(), "bootstrap receipt is writable");
        requireEqual("GOVERNANCE_WRITABLE", provenanceStore.writeState(repositoryId).block(),
                "durable post-verification write state");

        var failedCreation = createPending("failed-bootstrap", profile.family());
        String failedRepositoryId = failedCreation.repositoryId().toString();
        RepositoryProfileBinding failedBinding = governanceGit.resolve(failedRepositoryId).block();
        try {
            bootstrapUseCase().initialize(new InitializeGovernedRepositoryCommand(
                    failedRepositoryId, "alice", failedBinding.revision(), failedBinding.family(),
                    failedBinding.version(), failedBinding.semanticHash(),
                    "0000000000000000000000000000000000000000", "failed-bootstrap-1")).block();
            throw new AssertionError("Missing seed commit must fail closed");
        } catch (RuntimeException expected) {
            requireEqual("GOVERNANCE_BOOTSTRAP_PENDING",
                    provenanceStore.writeState(failedRepositoryId).block(), "failed bootstrap write state");
            requireEqual(BootstrapProvenance.Outcome.FAILED_CLOSED,
                    provenanceStore.find(failedRepositoryId, "failed-bootstrap-1").block().outcome(),
                    "failed bootstrap durable outcome");
            requireEqual(Map.of(), hostedGit.refs(failedRepositoryId).block(),
                    "failed bootstrap refs");
        }
    }

    private works.magrathea.git.governance.application.GovernedRepositoryCreation createPending(
            String name, String family) {
        var creation = new CreateGovernedRepositoryUseCase(
                (principal, groupPath, repositoryName) -> "alice".equals(principal),
                namespaceCatalog,
                (selectedFamily, version) -> governanceGit.resolve(selectedFamily, version)
                        .map(installed -> new ExactInstalledProfile(
                                installed.family(), installed.version(), installed.semanticHash())),
                exact -> governanceGit.create(toStoredBinding(exact)).map(ClassicRepositoryBootstrapSteps::toExactBinding))
                .create(new CreateGovernedRepositoryCommand(
                        "alice", path("engineering/platform"), name, family,
                        profile.version(), profile.semanticHash())).block();
        return creation;
    }

    private InitializeGovernedRepositoryUseCase bootstrapUseCase() {
        return new InitializeGovernedRepositoryUseCase(
                (actor, repository) -> "alice".equals(actor),
                governanceGit, governanceGit, hostedGit, provenanceStore);
    }

    private InitializeGovernedRepositoryCommand command(String id, String seed, String key) {
        return new InitializeGovernedRepositoryCommand(
                id, "alice", binding.revision(), binding.family(), binding.version(),
                binding.semanticHash(), seed, key);
    }

    private static RepositoryProfileBinding toStoredBinding(ExactRepositoryBinding value) {
        return new RepositoryProfileBinding(value.repositoryId(), value.revision(), value.family(),
                value.version(), value.semanticHash());
    }

    private static ExactRepositoryBinding toExactBinding(RepositoryProfileBinding value) {
        return new ExactRepositoryBinding(value.repositoryId(), value.revision(), value.family(),
                value.version(), value.semanticHash());
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
