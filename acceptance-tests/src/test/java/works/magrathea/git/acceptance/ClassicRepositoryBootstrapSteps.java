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
import reactor.core.publisher.Mono;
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
import works.magrathea.git.governance.repository.application.HostedRepositoryBootstrapPort;
import works.magrathea.git.governance.repository.application.HostedRepositoryBootstrapPort.Capabilities;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CandidateBootstrapRefSnapshot;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;

public final class ClassicRepositoryBootstrapSteps {

    private Path database;
    private SqliteNamespaceCatalogAdapter catalogSqlite;
    private SqliteBootstrapProvenanceStore provenanceStore;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareHostedRepositoryBootstrapAdapter hostedGit;
    private HostedRepositoryBootstrapPort bootstrapStorage;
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
    private Map<String, String> beforeRefs;
    private boolean snapshotConformanceVerified;
    private RuntimeException initializationFailure;
    private AtomicityUnsupportedBootstrapStorage unsupportedStorage;

    @Before("@REQ-GOV-008 or @REQ-GOV-009 or @REQ-GOV-010 or @REQ-GOV-011")
    public void prepareRealStores() throws IOException {
        Path scenario = Path.of("target", "repository-bootstrap", UUID.randomUUID().toString());
        database = Files.createTempFile("repository-bootstrap-", ".sqlite");
        catalogSqlite = new SqliteNamespaceCatalogAdapter("jdbc:sqlite:" + database, 1, 16);
        catalogSqlite.initialize().block();
        provenanceStore = new SqliteBootstrapProvenanceStore("jdbc:sqlite:" + database, 1, 16);
        provenanceStore.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBareHostedRepositoryBootstrapAdapter(scenario.resolve("hosted"));
        bootstrapStorage = hostedGit;
        projections = new LocalFilesystemGovernanceProjectionStore(scenario.resolve("projections"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        namespaceCatalog = new NamespaceCatalogService(catalogSqlite, catalogSqlite);
        namespaceCatalog.createHierarchy(path("engineering/platform")).block();
    }

    @After("@REQ-GOV-008 or @REQ-GOV-009 or @REQ-GOV-010 or @REQ-GOV-011")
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

    @Given("the selected profile declares production ref {string} and development ref {string}")
    public void profileDeclaresGitFlowBootstrapRefs(String production, String development) {
        requireEqual("main", production, "production branch");
        requireEqual("develop", development, "development branch");
        BootstrapDeclaration declaration = compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow();
        requireEqual(List.of("refs/heads/develop", "refs/heads/main"), declaration.exactRefs(),
                "canonical coupled bootstrap refs");
        requireEqual("INITIALIZE", declaration.operation().name(), "Git Flow bootstrap operation");
        requireEqual("REQUIRED", declaration.atomicity().name(), "Git Flow bootstrap atomicity");
        requireEqual(profile.semanticHash(), compiledPolicy.snapshot().semanticHash(),
                "public compiled policy hash");
    }

    @Given("both refs are unborn with exact seed object ID {string}")
    public void gitFlowRefsAreUnbornWithRealSeed(String seedLabel) {
        requireEqual("S1", seedLabel, "scenario seed label");
        beforeRefs = hostedGit.refs(repositoryId).block();
        requireEqual(Map.of(), beforeRefs, "complete before-ref snapshot");
        seedCommitId = hostedGit.createSeedCommit(repositoryId).block();
        require(Boolean.TRUE.equals(hostedGit.isCommit(repositoryId, seedCommitId).block()),
                "S1 is a real exact JGit commit object");
        requireEqual(beforeRefs, hostedGit.refs(repositoryId).block(),
                "seed insertion does not create refs");
        require(hostedGit.capabilities(repositoryId).block().atomicRefTransactions(),
                "configured reftable atomic ref capability");
    }

    @When("an authorized actor initializes the Git Flow repository")
    public void initializeGitFlowRepository() {
        requireEqual("GOVERNANCE_BOOTSTRAP_PENDING", provenanceStore.writeState(repositoryId).block(),
                "write state immediately before Git Flow initialization");
        var initialization = command(repositoryId, seedCommitId, "git-flow-bootstrap-1");
        var useCase = bootstrapUseCase();
        receipt = useCase.initialize(initialization).block();
        replayReceipt = useCase.initialize(initialization).block();
    }

    @Then("{string} and {string} are created as one atomic conformant ref transaction at {string}")
    public void verifyAtomicGitFlowRefCreation(String production, String development, String seedLabel) {
        requireEqual("main", production, "created production branch");
        requireEqual("develop", development, "created development branch");
        requireEqual("S1", seedLabel, "created seed label");
        completeRefs = hostedGit.refs(repositoryId).block();
        Map<String, String> expected = Map.of(
                "refs/heads/main", seedCommitId,
                "refs/heads/develop", seedCommitId);
        requireEqual(Map.of(), beforeRefs, "complete expected-zero before snapshot");
        requireEqual(expected, completeRefs, "complete atomic after snapshot");
        requireEqual(expected, receipt.resultingRefs(), "verified application receipt refs");
        require(replayReceipt.idempotentReplay(), "same-key Git Flow replay is durable");
        requireEqual(receipt.resultingRefs(), replayReceipt.resultingRefs(), "same-key replay refs");
        BootstrapDeclaration declaration = compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow();
        var candidate = declaration.candidate(seedCommitId, true);
        require(candidate.refs().values().stream()
                        .allMatch(transition -> transition.expectedObjectId().isEmpty()
                                && transition.resultingObjectId().equals(seedCommitId)),
                "expected-zero CAS for both declared refs");
        require(compiledPolicy.checkBootstrap(candidate).conforms(),
                "complete atomic Git Flow candidate conformance");
        snapshotConformanceVerified = true;
    }

    @Then("no conflicting lifecycle ref is present")
    public void noConflictingLifecycleRefIsPresent() {
        requireEqual(compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow().exactRefs(),
                completeRefs.keySet().stream().sorted().toList(), "only declared lifecycle refs");
    }

    @Then("the repository becomes writable only after the complete resulting snapshot is verified")
    public void gitFlowWritableOnlyAfterCompleteVerification() {
        require(snapshotConformanceVerified, "complete snapshot verification precedes writability");
        BootstrapProvenance stored = provenanceStore.find(repositoryId, "git-flow-bootstrap-1").block();
        verifyExactSuccessfulProvenance(stored);
        requireEqual(completeRefs, stored.resultingRefs(), "Git Flow provenance complete refs");
        require(receipt.writable(), "Git Flow receipt is writable after verification");
        requireEqual("GOVERNANCE_WRITABLE", provenanceStore.writeState(repositoryId).block(),
                "Git Flow durable post-verification write state");
    }

    @Given("a profile requires coupled creation of production and development refs")
    public void profileRequiresCoupledRefCreation() {
        createPendingRepositoryWithExactBinding("magrathea:git-flow");
        profileDeclaresGitFlowBootstrapRefs("main", "develop");
        beforeRefs = hostedGit.refs(repositoryId).block();
        requireEqual(Map.of(), beforeRefs, "unsupported-storage complete before-ref snapshot");
        seedCommitId = hostedGit.createSeedCommit(repositoryId).block();
        require(Boolean.TRUE.equals(hostedGit.isCommit(repositoryId, seedCommitId).block()),
                "unsupported-storage scenario still uses a real JGit seed commit");
    }

    @Given("the Git storage cannot guarantee the required atomic ref transaction")
    public void storageReportsAtomicityUnsupported() {
        unsupportedStorage = new AtomicityUnsupportedBootstrapStorage(hostedGit);
        bootstrapStorage = unsupportedStorage;
    }

    @When("initialization is attempted")
    public void attemptUnsupportedInitialization() {
        try {
            bootstrapUseCase().initialize(command(
                    repositoryId, seedCommitId, "git-flow-atomicity-unsupported-1")).block();
            throw new AssertionError("Atomicity-unsupported initialization must fail closed");
        } catch (RuntimeException expected) {
            initializationFailure = expected;
        }
    }

    @Then("no partial profile topology is accepted")
    public void noPartialTopologyIsAccepted() {
        require(initializationFailure != null
                        && initializationFailure.getMessage().contains("required atomic ref transaction"),
                "explicit atomicity capability rejection");
        require(!unsupportedStorage.initializeInvoked(),
                "capability preflight rejects before hosted ref initialization");
        requireEqual(beforeRefs, hostedGit.refs(repositoryId).block(),
                "no refs changed after capability rejection");
        BootstrapProvenance failed = provenanceStore.find(
                repositoryId, "git-flow-atomicity-unsupported-1").block();
        requireEqual(BootstrapProvenance.Outcome.FAILED_CLOSED, failed.outcome(),
                "durable failed-closed atomicity outcome");
        requireEqual(Map.of(), failed.resultingRefs(), "failed provenance contains no partial refs");
    }

    @Then("the repository remains non-writable under its selected profile")
    public void unsupportedRepositoryRemainsNonWritable() {
        requireEqual("GOVERNANCE_BOOTSTRAP_PENDING", provenanceStore.writeState(repositoryId).block(),
                "atomicity-unsupported repository write state");
        requireEqual(beforeRefs, hostedGit.refs(repositoryId).block(),
                "non-writable repository retains complete before snapshot");
    }

    @Then("the platform does not fall back to classic or policy-disabled behavior")
    public void noClassicOrPolicyDisabledFallback() {
        RepositoryProfileBinding current = governanceGit.resolve(repositoryId).block();
        requireEqual("magrathea:git-flow", current.family(), "selected profile family remains Git Flow");
        requireEqual(binding.revision(), current.revision(), "selected binding revision remains exact");
        requireEqual(profile.semanticHash(), current.semanticHash(), "selected semantic hash remains exact");
        requireEqual(List.of("refs/heads/develop", "refs/heads/main"),
                compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow().exactRefs(),
                "coupled policy declaration remains active");
        require(receipt == null, "no fallback initialization receipt");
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
                (principal, groupPath, repositoryName) ->
                        Mono.just("alice".equals(principal)),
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
                governanceGit, governanceGit, bootstrapStorage, provenanceStore);
    }

    private void verifyExactSuccessfulProvenance(BootstrapProvenance stored) {
        requireEqual(repositoryId, stored.repositoryId(), "provenance repository");
        requireEqual("alice", stored.actorId(), "provenance actor");
        requireEqual(binding.revision(), stored.bindingRevision(), "provenance binding revision");
        requireEqual(binding.family(), stored.profileFamily(), "provenance profile family");
        requireEqual(binding.version(), stored.profileVersion(), "provenance profile version");
        requireEqual(profile.semanticHash(), stored.semanticHash(), "provenance semantic hash");
        requireEqual(seedCommitId, stored.seedCommitId(), "provenance seed");
        requireEqual(BootstrapProvenance.Outcome.VERIFIED_WRITABLE, stored.outcome(),
                "provenance outcome");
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

    private static final class AtomicityUnsupportedBootstrapStorage
            implements HostedRepositoryBootstrapPort {
        private final HostedRepositoryBootstrapPort delegate;
        private boolean initializeInvoked;

        private AtomicityUnsupportedBootstrapStorage(HostedRepositoryBootstrapPort delegate) {
            this.delegate = delegate;
        }

        @Override
        public reactor.core.publisher.Mono<Capabilities> capabilities(String repositoryId) {
            return delegate.capabilities(repositoryId)
                    .map(actual -> {
                        require(actual.atomicRefTransactions(),
                                "decorated real JGit store is genuinely atomic");
                        return new Capabilities(false);
                    });
        }

        @Override
        public reactor.core.publisher.Mono<CandidateBootstrapRefSnapshot> initialize(
                String repositoryId,
                BootstrapDeclaration declaration,
                String exactSeedCommitId) {
            initializeInvoked = true;
            return reactor.core.publisher.Mono.error(new AssertionError(
                    "Capability preflight must prevent hosted initialization"));
        }

        private boolean initializeInvoked() {
            return initializeInvoked;
        }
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
