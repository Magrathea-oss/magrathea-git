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
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.CreateGovernedRepositoryCommand;
import works.magrathea.git.governance.application.CreateGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.ExactRepositoryBinding;
import works.magrathea.git.governance.application.ExecuteRawReceivePackCommandSetCommand;
import works.magrathea.git.governance.application.ExecuteRawReceivePackCommandSetUseCase;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryCommand;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.InstalledGovernanceProfileAuthority.ExactInstalledProfile;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RawReceivePackCommandSetReceipt;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRawReceivePackMutationAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.SqliteBootstrapProvenanceStore;
import works.magrathea.git.governance.infrastructure.SqliteRawReceivePackDenialAuditStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RawReceivePackDenialAudit;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;

/** Acceptance glue for the raw receive-pack policy execution boundary in REQ-GOV-012. */
public final class ProtectedMainRawReceivePackSteps {

    private static final String MAIN_REF = "refs/heads/main";
    private static final String ACTOR = "mallory";
    private static final String PRINCIPAL = "ssh-key:mallory";

    private Path database;
    private String jdbcUrl;
    private SqliteNamespaceCatalogAdapter catalogSqlite;
    private SqliteBootstrapProvenanceStore bootstrapProvenance;
    private SqliteRawReceivePackDenialAuditStore denialAudits;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareHostedRepositoryBootstrapAdapter hostedBootstrap;
    private LocalBareHostedRawReceivePackMutationAdapter hostedMutation;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private NamespaceCatalogService namespaceCatalog;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private ExecuteRawReceivePackCommandSetUseCase useCase;
    private String repositoryId;
    private String mainObjectId;
    private String proposedObjectId;
    private RawReceivePackRefCommand proposedCommand;
    private Map<String, String> initialRefs;
    private RawReceivePackCommandSetReceipt receipt;

    @Before("@REQ-GOV-012")
    public void prepareRealGovernanceGitSqliteAndHostedJGit() throws IOException {
        Path scenario = Path.of("target", "req-gov-012", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-012-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        catalogSqlite = new SqliteNamespaceCatalogAdapter(jdbcUrl, 1, 16);
        catalogSqlite.initialize().block();
        bootstrapProvenance = new SqliteBootstrapProvenanceStore(jdbcUrl, 1, 16);
        bootstrapProvenance.initialize().block();
        denialAudits = new SqliteRawReceivePackDenialAuditStore(jdbcUrl, 1, 16);
        denialAudits.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        Path hostedRoot = scenario.resolve("hosted");
        hostedBootstrap = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
        hostedMutation = new LocalBareHostedRawReceivePackMutationAdapter(hostedRoot);
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
        namespaceCatalog = new NamespaceCatalogService(catalogSqlite, catalogSqlite);
    }

    @After("@REQ-GOV-012")
    public void closeRealStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedMutation != null) hostedMutation.close();
        if (hostedBootstrap != null) hostedBootstrap.close();
        if (governanceGit != null) governanceGit.close();
        if (denialAudits != null) denialAudits.close();
        if (bootstrapProvenance != null) bootstrapProvenance.close();
        if (catalogSqlite != null) catalogSqlite.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("repository {string} is active under {string}")
    public void repositoryIsActiveUnderExactProfile(String canonicalPath, String family) {
        requireEqual("engineering/platform/road-runner", canonicalPath, "canonical repository path");
        NamespacePath groupPath = path("engineering/platform");
        namespaceCatalog.createHierarchy(groupPath).block();

        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(candidate -> candidate.family().equals(family)).single().block();
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", family, bundled.version(), bundled.yaml())).block();
        var creation = new CreateGovernedRepositoryUseCase(
                (principal, group, repository) -> Mono.just("alice".equals(principal)),
                namespaceCatalog,
                (selectedFamily, version) -> governanceGit.resolve(selectedFamily, version)
                        .map(installed -> new ExactInstalledProfile(
                                installed.family(), installed.version(), installed.semanticHash())),
                exact -> governanceGit.create(toStoredBinding(exact))
                        .map(ProtectedMainRawReceivePackSteps::toExactBinding))
                .create(new CreateGovernedRepositoryCommand(
                        "alice", groupPath, "road-runner", family,
                        profile.version(), profile.semanticHash())).block();
        requireEqual(canonicalPath, creation.canonicalPath(), "stable canonical path resolution");
        repositoryId = creation.repositoryId().toString();
        binding = governanceGit.resolve(repositoryId).block();
        requireEqual(repositoryId, binding.repositoryId(), "stable repository identity");
        requireEqual(profile.semanticHash(), binding.semanticHash(), "active profile hash");
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        requireEqual(profile.semanticHash(), policy.snapshot().semanticHash(), "immutable compiled profile hash");

        hostedBootstrap.refs(repositoryId).block();
        useCase = new ExecuteRawReceivePackCommandSetUseCase(
                governanceGit, governanceGit, denialAudits, hostedMutation);
    }

    @Given("{string} is unborn")
    public void mainIsUnborn(String branch) {
        requireEqual("main", branch, "scenario branch");
        initialRefs = hostedMutation.refs(repositoryId).block();
        requireEqual(Map.of(), initialRefs, "unborn complete ref snapshot");
        mainObjectId = RawReceivePackRefCommand.ZERO_OBJECT_ID;
    }

    @Given("{string} is at object ID {string}")
    public void mainIsAtRealObject(String branch, String label) {
        requireEqual("main", branch, "scenario branch");
        requireEqual("M1", label, "initial object label");
        mainObjectId = hostedBootstrap.createSeedCommit(repositoryId).block();
        new InitializeGovernedRepositoryUseCase(
                (actor, repository) -> "alice".equals(actor),
                governanceGit, governanceGit, hostedBootstrap, bootstrapProvenance)
                .initialize(new InitializeGovernedRepositoryCommand(
                        repositoryId, "alice", binding.revision(), binding.family(), binding.version(),
                        binding.semanticHash(), mainObjectId, "req-gov-012-initial-main"))
                .block();
        initialRefs = hostedMutation.refs(repositoryId).block();
        requireEqual(Map.of(MAIN_REF, mainObjectId), initialRefs, "real initial main ref");
    }

    @When("any actor proposes creation of {string} through raw receive-pack")
    public void proposeCreation(String branch) {
        requireMain(branch);
        proposedObjectId = hostedMutation.storeCommit(
                repositoryId, Optional.empty(), "raw protected-main creation").block();
        submit(mainObjectId, proposedObjectId);
    }

    @When("any actor proposes a fast-forward update of {string} through raw receive-pack")
    public void proposeFastForward(String branch) {
        requireMain(branch);
        proposedObjectId = hostedMutation.storeCommit(
                repositoryId, Optional.of(mainObjectId), "raw protected-main fast-forward").block();
        require(Boolean.TRUE.equals(hostedMutation.isAncestor(
                repositoryId, mainObjectId, proposedObjectId).block()), "real fast-forward graph");
        submit(mainObjectId, proposedObjectId);
    }

    @When("any actor proposes a non-fast-forward or force update of {string} through raw receive-pack")
    public void proposeNonFastForward(String branch) {
        requireMain(branch);
        proposedObjectId = hostedMutation.storeCommit(
                repositoryId, Optional.empty(), "raw protected-main force update").block();
        require(!Boolean.TRUE.equals(hostedMutation.isAncestor(
                repositoryId, mainObjectId, proposedObjectId).block()), "real divergent graph");
        submit(mainObjectId, proposedObjectId);
    }

    @When("any actor proposes deletion of {string} through raw receive-pack")
    public void proposeDeletion(String branch) {
        requireMain(branch);
        proposedObjectId = RawReceivePackRefCommand.ZERO_OBJECT_ID;
        submit(mainObjectId, proposedObjectId);
    }

    @Then("the command targeting {string} is rejected by the exact active profile")
    public void commandIsRejectedByExactActiveProfile(String branch) {
        requireMain(branch);
        requireEqual(Decision.DENY, receipt.commandSetDecision(), "whole command-set decision");
        requireEqual(repositoryId, receipt.repositoryId(), "receipt repository identity");
        requireEqual(binding.revision(), receipt.bindingRevision(), "exact current binding revision");
        requireEqual(binding.family(), receipt.profileFamily(), "exact profile family");
        requireEqual(binding.version(), receipt.profileVersion(), "exact profile version");
        requireEqual(binding.semanticHash(), receipt.semanticHash(), "exact immutable profile hash");
        requireEqual(1, receipt.commandDecisions().size(), "evaluated complete command count");
        var decision = receipt.commandDecisions().getFirst();
        requireEqual(proposedCommand.refName(), decision.refName(), "evaluated target ref");
        requireEqual(proposedCommand.oldObjectId(), decision.oldObjectId(), "evaluated exact old ID");
        requireEqual(proposedCommand.newObjectId(), decision.newObjectId(), "evaluated exact new ID");
        requireEqual(Decision.DENY, decision.decision(), "compiled policy decision");
        requireEqual("GOV-POLICY-002", decision.diagnosticCode(), "stable denial diagnostic");
    }

    @Then("{string} remains unborn")
    public void mainRemainsUnborn(String branch) {
        requireMain(branch);
        requireEqual(initialRefs, hostedMutation.refs(repositoryId).block(), "unchanged unborn ref snapshot");
    }

    @Then("{string} remains at object ID {string}")
    public void mainRemainsAtInitialObject(String branch, String label) {
        requireMain(branch);
        requireEqual("M1", label, "unchanged object label");
        requireEqual(initialRefs, hostedMutation.refs(repositoryId).block(), "unchanged exact main ref");
        requireEqual(mainObjectId, hostedMutation.refs(repositoryId).block().get(MAIN_REF),
                "exact initial main object ID");
    }

    @Then("the profile identity, binding revision, hash, and denial are audited")
    public void exactDenialIsDurablyAudited() {
        denialAudits.close();
        denialAudits = new SqliteRawReceivePackDenialAuditStore(jdbcUrl, 1, 16);
        denialAudits.initialize().block();
        List<RawReceivePackDenialAudit> stored = denialAudits.findByRepository(repositoryId).block();
        requireEqual(1, stored.size(), "durable denial audit count after reopening SQLite");
        RawReceivePackDenialAudit audit = stored.getFirst();
        requireEqual(repositoryId, audit.repositoryId(), "audit repository identity");
        requireEqual(ACTOR, audit.actorId(), "audit actor");
        requireEqual(PRINCIPAL, audit.principalId(), "audit principal");
        requireEqual(RawReceivePackInvocationKind.RAW_RECEIVE_PACK, audit.invocationKind(),
                "audit invocation kind");
        requireEqual(binding.family(), audit.profileFamily(), "audit profile family");
        requireEqual(binding.version(), audit.profileVersion(), "audit profile version");
        requireEqual(binding.semanticHash(), audit.semanticHash(), "audit profile hash");
        requireEqual(binding.revision(), audit.bindingRevision(), "audit binding revision");
        requireEqual(MAIN_REF, audit.refName(), "audit ref");
        requireEqual(proposedCommand.oldObjectId(), audit.oldObjectId(), "audit exact old ID");
        requireEqual(proposedCommand.newObjectId(), audit.newObjectId(), "audit exact new ID");
        requireEqual(Decision.DENY, audit.decision(), "audit decision");
        requireEqual("GOV-POLICY-002", audit.diagnosticCode(), "audit stable diagnostic code");
        requireEqual("An exact deny rule matched the input facts.", audit.diagnosticMessage(),
                "audit stable diagnostic message");
    }

    private void submit(String oldObjectId, String newObjectId) {
        proposedCommand = new RawReceivePackRefCommand(MAIN_REF, oldObjectId, newObjectId);
        requireEqual(initialRefs, hostedMutation.refs(repositoryId).block(),
                "object preparation does not mutate refs");
        receipt = useCase.execute(new ExecuteRawReceivePackCommandSetCommand(
                repositoryId, ACTOR, PRINCIPAL, RawReceivePackInvocationKind.RAW_RECEIVE_PACK,
                binding.revision(), binding.semanticHash(), List.of(proposedCommand))).block();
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

    private static void requireMain(String branch) {
        requireEqual("main", branch, "scenario branch");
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
