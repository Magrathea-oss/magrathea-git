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
import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.FinishFeatureCommand;
import works.magrathea.git.governance.application.FinishFeatureReceipt;
import works.magrathea.git.governance.application.FinishFeatureUseCase;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareFeatureFinishAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.SqliteFeatureFinishStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.FeatureFinishAudit;
import works.magrathea.git.governance.repository.application.FeatureFinishState;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/** Acceptance glue for the real typed Git Flow finish-feature transition in REQ-GOV-014. */
public final class GitFlowFeatureFinishSteps {

    private static final String REPOSITORY_ID = "repository-req-gov-014";
    private static final String FAMILY = "magrathea:git-flow";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String DEVELOP_REF = "refs/heads/develop";
    private static final String FEATURE_REF = "refs/heads/feature/navigation";

    private Path database;
    private String jdbcUrl;
    private SqliteFeatureFinishStore lifecycle;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBareFeatureFinishAdapter hostedGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private CompiledPolicy compiledPolicy;
    private String mainTip;
    private String developTip;
    private String featureTip;
    private FinishFeatureReceipt receipt;

    @Before("@REQ-GOV-014")
    public void prepareRealSqliteGovernanceGitAndHostedJGit() throws IOException {
        Path scenario = Path.of("target", "req-gov-014", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-014-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        lifecycle = new SqliteFeatureFinishStore(jdbcUrl, 1, 32);
        lifecycle.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBareFeatureFinishAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
    }

    @After("@REQ-GOV-014")
    public void closeRealStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedGit != null) hostedGit.close();
        if (governanceGit != null) governanceGit.close();
        if (lifecycle != null) lifecycle.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("an active Git Flow repository has production ref {string} and development ref {string}")
    public void activeGitFlowRepositoryHasProductionAndDevelopmentRefs(
            String productionRef, String developmentRef) {
        requireEqual("main", productionRef, "scenario production ref");
        requireEqual("develop", developmentRef, "scenario development ref");

        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(candidate -> candidate.family().equals(FAMILY)).single().block();
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, bundled.version(), bundled.yaml())).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(), profile.semanticHash())).block();
        compiledPolicy = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, profile.version()).block().normalizedSemanticFields());
        requireEqual(profile.semanticHash(), compiledPolicy.snapshot().semanticHash(),
                "persisted Git Flow compiled profile hash");
        requireEqual(List.of(MAIN_REF, DEVELOP_REF).stream().sorted().toList(),
                compiledPolicy.snapshot().bootstrapDeclaration().orElseThrow().exactRefs(),
                "retained coupled bootstrap declaration");

        mainTip = hostedGit.createCommit(REPOSITORY_ID, List.of(), "production seed").block();
        developTip = hostedGit.createCommit(REPOSITORY_ID, List.of(mainTip), "development tip").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, MAIN_REF, Optional.empty(), mainTip).block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, DEVELOP_REF, Optional.empty(), developTip).block();
    }

    @Given("feature ref {string} was started from the profile-permitted development tip")
    public void featureWasStartedFromPermittedDevelopmentTip(String featureRef) {
        requireEqual("feature/navigation", featureRef, "scenario feature ref");
        featureTip = hostedGit.createCommit(
                REPOSITORY_ID, List.of(developTip), "feature navigation").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, FEATURE_REF, Optional.empty(), featureTip).block();
        lifecycle.createActiveFeature(
                REPOSITORY_ID, "77", FEATURE_REF, featureTip, DEVELOP_REF, developTip,
                DEVELOP_REF, developTip, MergeStrategy.MERGE_COMMIT).block();
        require(hostedGit.isAncestor(REPOSITORY_ID, developTip, featureTip).block(),
                "real recorded-origin ancestry");
    }

    @Given("its governing pull request currently satisfies the profile's declared gates")
    public void governingPullRequestSatisfiesDeclaredGates() {
        var declaration = compiledPolicy.snapshot().lifecycleTransitionDeclarations().getFirst();
        requireEqual(2, declaration.minimumApprovals(), "declared lifecycle approval gate");
        requireEqual(List.of("build", "security"), declaration.requiredChecks(),
                "declared lifecycle check gates");
        lifecycle.recordApproval(REPOSITORY_ID, FEATURE_REF, "alice").block();
        lifecycle.recordApproval(REPOSITORY_ID, FEATURE_REF, "carol").block();
        lifecycle.recordSuccessfulCheck(REPOSITORY_ID, FEATURE_REF, "build").block();
        lifecycle.recordSuccessfulCheck(REPOSITORY_ID, FEATURE_REF, "security").block();
        lifecycle.setFinishPermission(REPOSITORY_ID, "bob", true).block();
    }

    @When("an authorized actor finishes the feature through the typed lifecycle command")
    public void authorizedActorFinishesThroughTypedLifecycleCommand() {
        var useCase = new FinishFeatureUseCase(
                governanceGit, governanceGit, lifecycle, lifecycle, hostedGit, lifecycle);
        receipt = useCase.execute(new FinishFeatureCommand(
                REPOSITORY_ID, FEATURE_REF, "bob", binding.revision(), binding.semanticHash(),
                featureTip, developTip, MergeStrategy.MERGE_COMMIT)).block();
    }

    @Then("only the profile-declared transition may integrate the feature into {string}")
    public void onlyDeclaredTransitionIntegratesFeature(String branch) {
        requireEqual("develop", branch, "scenario integration target");
        requireEqual(1, compiledPolicy.snapshot().lifecycleTransitionDeclarations().size(),
                "single bounded Git Flow lifecycle declaration");
        var declaration = compiledPolicy.snapshot().lifecycleTransitionDeclarations().getFirst();
        requireEqual("finish-feature", declaration.operation().name(), "declared operation");
        requireEqual("refs/heads/feature/", declaration.sourceClass().refPrefix(),
                "declared feature source class");
        requireEqual(DEVELOP_REF, declaration.permittedOriginRef(), "declared origin ref");
        requireEqual(DEVELOP_REF, declaration.targetRef(), "declared target ref");
        requireEqual(MergeStrategy.MERGE_COMMIT, receipt.strategy(), "declared merge strategy");
        requireEqual(SourceDisposition.KEEP, receipt.sourceDisposition(), "declared source disposition");
        requireEqual(List.of(developTip, featureTip), receipt.parentObjectIds(),
                "target-first/source-second merge topology");
    }

    @Then("the complete ref change uses current expected object IDs")
    public void completeRefChangeUsesCurrentExpectedObjectIds() {
        requireEqual(developTip, receipt.oldTargetObjectId(), "exact expected develop object ID");
        requireEqual(receipt.newTargetObjectId(), hostedGit.ref(REPOSITORY_ID, DEVELOP_REF).block(),
                "develop CAS result");
        requireEqual(featureTip, hostedGit.ref(REPOSITORY_ID, FEATURE_REF).block(),
                "KEEP feature ref object ID");
        requireEqual(mainTip, hostedGit.ref(REPOSITORY_ID, MAIN_REF).block(),
                "unchanged production ref object ID");
        requireEqual(receipt.parentObjectIds(), hostedGit.parentObjectIds(
                REPOSITORY_ID, receipt.newTargetObjectId()).block(), "persisted merge parents");
    }

    @Then("the resulting repository conforms to the same compiled profile")
    public void resultingRepositoryConformsToSameCompiledProfile() {
        if (GitFlowHotfixFinishSteps.verifyActiveHotfixConformance()) return;
        if (GitFlowReleaseFinishSteps.verifyActiveReleaseConformance()) return;
        require(receipt.sourceRetained(), "receipt KEEP source result");
        require(receipt.conformsToSameCompiledProfile(), "receipt same-profile conformance");
        require(hostedGit.isAncestor(
                REPOSITORY_ID, featureTip, receipt.newTargetObjectId()).block(),
                "feature tip ancestry in result");
        require(hostedGit.isAncestor(
                REPOSITORY_ID, developTip, receipt.newTargetObjectId()).block(),
                "expected develop ancestry in result");
        var currentBinding = governanceGit.resolve(REPOSITORY_ID).block();
        requireEqual(binding, currentBinding, "unchanged authoritative binding");
        var rebuilt = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, profile.version()).block().normalizedSemanticFields());
        requireEqual(profile.semanticHash(), rebuilt.snapshot().semanticHash(),
                "same rebuilt compiled profile hash");

        lifecycle.close();
        lifecycle = new SqliteFeatureFinishStore(jdbcUrl, 1, 32);
        lifecycle.initialize().block();
        FeatureFinishState state = lifecycle.load(REPOSITORY_ID, FEATURE_REF).block();
        requireEqual(FeatureFinishState.Status.FINISHED, state.status(),
                "durable finished lifecycle status after SQLite reopen");
        List<FeatureFinishAudit> audits = lifecycle.findAudits(REPOSITORY_ID, FEATURE_REF).block();
        requireEqual(1, audits.size(), "durable lifecycle audit count after SQLite reopen");
        FeatureFinishAudit audit = audits.getFirst();
        requireEqual("77", audit.governingPullRequestId(), "audit governing pull request");
        requireEqual("bob", audit.principalId(), "audit current actor");
        requireEqual("finish-feature", audit.operation(), "audit typed operation");
        requireEqual(binding.revision(), audit.bindingRevision(), "audit binding revision");
        requireEqual(binding.semanticHash(), audit.semanticHash(), "audit semantic hash");
        requireEqual(FEATURE_REF, audit.sourceRef(), "audit source ref");
        requireEqual(featureTip, audit.sourceTip(), "audit exact source tip");
        requireEqual(DEVELOP_REF, audit.recordedOriginRef(), "audit origin ref");
        requireEqual(developTip, audit.recordedOriginTip(), "audit exact origin tip");
        requireEqual(DEVELOP_REF, audit.targetRef(), "audit target ref");
        requireEqual(developTip, audit.oldTargetObjectId(), "audit exact old target");
        requireEqual(receipt.newTargetObjectId(), audit.newTargetObjectId(),
                "audit exact new target");
        requireEqual(2, audit.currentApprovals(), "audit current approvals");
        requireEqual(List.of("build", "security"), audit.successfulChecks(),
                "audit current successful checks");
        requireEqual(MergeStrategy.MERGE_COMMIT, audit.strategy(), "audit strategy");
        requireEqual(SourceDisposition.KEEP, audit.sourceDisposition(), "audit source disposition");
        requireEqual(List.of(developTip, featureTip), audit.resultParentObjectIds(),
                "audit exact result topology");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
