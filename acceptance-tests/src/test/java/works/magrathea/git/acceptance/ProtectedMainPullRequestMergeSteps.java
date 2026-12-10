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
import works.magrathea.git.code.review.application.ExecutePullRequestMergeCommand;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeUseCase;
import works.magrathea.git.code.review.application.PullRequestMergeReceipt;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestMergeStore;
import works.magrathea.git.code.review.repository.application.PullRequestMergeAudit;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Acceptance glue for the typed protected-main pull-request merge in REQ-GOV-013. */
public final class ProtectedMainPullRequestMergeSteps {

    private static final String REPOSITORY_ID = "repository-req-gov-013";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String SOURCE_REF = "refs/heads/pull/42/head";

    private Path database;
    private String jdbcUrl;
    private SqlitePullRequestMergeStore codeReview;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBarePullRequestMergeAdapter hostedGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private String baseObjectId;
    private String sourceObjectId;
    private String targetObjectId;
    private PullRequestMergeReceipt receipt;

    @Before("@REQ-GOV-013")
    public void prepareRealSqliteGovernanceGitAndHostedJGit() throws IOException {
        Path scenario = Path.of("target", "req-gov-013", UUID.randomUUID().toString());
        database = Files.createTempFile("req-gov-013-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        codeReview = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        codeReview.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBarePullRequestMergeAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
    }

    @After("@REQ-GOV-013")
    public void closeRealStores() throws IOException {
        if (bundledProfiles != null) bundledProfiles.close();
        if (hostedGit != null) hostedGit.close();
        if (governanceGit != null) governanceGit.close();
        if (codeReview != null) codeReview.close();
        if (database != null) Files.deleteIfExists(database);
    }

    @Given("open pull request {string} targets {string} from source tip {string} to expected target tip {string}")
    public void openPullRequestTargetsMain(
            String pullRequestId, String branch, String sourceLabel, String targetLabel) {
        requireEqual("42", pullRequestId, "scenario pull-request identity");
        requireEqual("main", branch, "scenario target branch");
        requireEqual("S1", sourceLabel, "scenario source-tip label");
        requireEqual("M1", targetLabel, "scenario target-tip label");

        baseObjectId = hostedGit.createCommitWithFiles(
                REPOSITORY_ID, List.of(), "common base",
                Map.of("shared.txt", "common base\n")).block();
        targetObjectId = hostedGit.createCommitWithFiles(
                REPOSITORY_ID, List.of(baseObjectId), "target M1",
                Map.of(
                        "shared.txt", "common base\n",
                        "target-only.txt", "target change\n")).block();
        sourceObjectId = hostedGit.createCommitWithFiles(
                REPOSITORY_ID, List.of(baseObjectId), "source S1",
                Map.of(
                        "shared.txt", "common base\n",
                        "source-only.txt", "source change\n")).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MAIN_REF, Optional.empty(), targetObjectId).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, SOURCE_REF, Optional.empty(), sourceObjectId).block();
        codeReview.createOpenPullRequest(
                REPOSITORY_ID, pullRequestId, SOURCE_REF, MAIN_REF,
                sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT).block();
        requireEqual(targetObjectId, hostedGit.ref(REPOSITORY_ID, MAIN_REF).block(),
                "real expected target tip before execution");
        requireEqual(sourceObjectId, hostedGit.ref(REPOSITORY_ID, SOURCE_REF).block(),
                "real source tip before execution");
    }

    @Given("its current approvals and checks satisfy the exact active {string} profile")
    public void currentApprovalsAndChecksSatisfyExactProfile(String family) {
        requireEqual(FAMILY, family, "scenario profile family");
        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(candidate -> candidate.family().equals(family)).single().block();
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", family, bundled.version(), bundled.yaml())).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(), profile.semanticHash())).block();

        CompiledPolicy rehydrated = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(family, profile.version()).block().normalizedSemanticFields());
        requireEqual(profile.semanticHash(), rehydrated.snapshot().semanticHash(),
                "governance-Git persisted compiled profile hash");
        var declaration = rehydrated.snapshot().pullRequestMergeDeclaration().orElseThrow();
        requireEqual(List.of(MAIN_REF), declaration.exactTargetRefs(),
                "persisted protected target declaration");
        requireEqual(List.of(MergeStrategy.MERGE_COMMIT), declaration.allowedStrategies(),
                "persisted merge strategy declaration");
        requireEqual(2, declaration.minimumApprovals(), "persisted minimum approvals");
        requireEqual(List.of("build", "security"), declaration.requiredChecks(),
                "persisted required checks");
        requireEqual(2, governanceGit.commitCount().block(),
                "real governance Git publication and binding commits");

        codeReview.recordApproval(REPOSITORY_ID, "42", "alice", sourceObjectId, targetObjectId).block();
        codeReview.recordApproval(REPOSITORY_ID, "42", "carol", sourceObjectId, targetObjectId).block();
        codeReview.recordSuccessfulCheck(REPOSITORY_ID, "42", "build", sourceObjectId).block();
        codeReview.recordSuccessfulCheck(REPOSITORY_ID, "42", "security", sourceObjectId).block();
    }

    @Given("principal {string} is currently authorized to merge it")
    public void principalIsCurrentlyAuthorized(String principal) {
        requireEqual("bob", principal, "scenario principal");
        codeReview.setMergePermission(REPOSITORY_ID, principal, true).block();
    }

    @When("{string} executes the typed pull-request merge command with the accepted binding revision and hash")
    public void principalExecutesTypedMerge(String principal) {
        var useCase = new ExecutePullRequestMergeUseCase(
                governanceGit, governanceGit, codeReview, codeReview, hostedGit, codeReview);
        receipt = useCase.execute(new ExecutePullRequestMergeCommand(
                REPOSITORY_ID, "42", principal, binding.revision(), binding.semanticHash(),
                sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT)).block();
    }

    @Then("current authorization, approvals, checks, source tip {string}, target tip {string}, merge strategy, and result topology are revalidated")
    public void currentFactsAndResultTopologyAreRevalidated(String sourceLabel, String targetLabel) {
        requireEqual("S1", sourceLabel, "scenario source label");
        requireEqual("M1", targetLabel, "scenario target label");
        requireEqual(REPOSITORY_ID, receipt.repositoryId(), "receipt repository identity");
        requireEqual("42", receipt.pullRequestId(), "receipt pull-request identity");
        requireEqual(binding.revision(), receipt.bindingRevision(), "current binding revision");
        requireEqual(binding.semanticHash(), receipt.semanticHash(), "current binding hash");
        requireEqual(MergeStrategy.MERGE_COMMIT, receipt.strategy(), "current merge strategy");
        requireEqual(List.of(targetObjectId, sourceObjectId), receipt.parentObjectIds(),
                "validated receipt parent topology");
        requireEqual(receipt.parentObjectIds(), hostedGit.parentObjectIds(
                REPOSITORY_ID, receipt.newObjectId()).block(), "real persisted merge topology");

        String resultTree = hostedGit.treeObjectId(REPOSITORY_ID, receipt.newObjectId()).block();
        require(!resultTree.equals(hostedGit.treeObjectId(
                        REPOSITORY_ID, sourceObjectId).block()),
                "merge-result tree is not the wholesale source-tip tree");
        require(!resultTree.equals(hostedGit.treeObjectId(
                        REPOSITORY_ID, targetObjectId).block()),
                "merge-result tree is not the wholesale target-tip tree");
        requireEqual(Optional.of("common base\n"), hostedGit.readTextFile(
                        REPOSITORY_ID, receipt.newObjectId(), "shared.txt").block(),
                "merge result preserves common-base content");
        requireEqual(Optional.of("target change\n"), hostedGit.readTextFile(
                        REPOSITORY_ID, receipt.newObjectId(), "target-only.txt").block(),
                "merge result preserves target-only content");
        requireEqual(Optional.of("source change\n"), hostedGit.readTextFile(
                        REPOSITORY_ID, receipt.newObjectId(), "source-only.txt").block(),
                "merge result preserves source-only content");
    }

    @Then("{string} changes only by compare-and-set from {string} to the validated merge result")
    public void mainChangesOnlyByCompareAndSet(String branch, String targetLabel) {
        requireEqual("main", branch, "scenario target branch");
        requireEqual("M1", targetLabel, "scenario expected old label");
        requireEqual(MAIN_REF, receipt.targetRef(), "receipt target ref");
        requireEqual(targetObjectId, receipt.oldObjectId(), "exact target compare-and-set old ID");
        requireEqual(receipt.newObjectId(), hostedGit.ref(REPOSITORY_ID, MAIN_REF).block(),
                "target ref exact merge result");
        requireEqual(sourceObjectId, hostedGit.ref(REPOSITORY_ID, SOURCE_REF).block(),
                "source ref remains exact source tip");
        require(!receipt.newObjectId().equals(targetObjectId)
                        && !receipt.newObjectId().equals(sourceObjectId),
                "new real merge commit object ID");
    }

    @Then("the operation and exact old and new object IDs are audited")
    public void exactOperationIsDurablyAudited() {
        codeReview.close();
        codeReview = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        codeReview.initialize().block();
        List<PullRequestMergeAudit> audits = codeReview.findAudits(REPOSITORY_ID, "42").block();
        requireEqual(1, audits.size(), "durable audit count after reopening SQLite");
        PullRequestMergeAudit audit = audits.getFirst();
        requireEqual("bob", audit.principalId(), "audit current principal");
        requireEqual(binding.revision(), audit.bindingRevision(), "audit binding revision");
        requireEqual(binding.family(), audit.profileFamily(), "audit profile family");
        requireEqual(binding.version(), audit.profileVersion(), "audit profile version");
        requireEqual(binding.semanticHash(), audit.semanticHash(), "audit semantic hash");
        requireEqual(SOURCE_REF, audit.sourceRef(), "audit source ref");
        requireEqual(MAIN_REF, audit.targetRef(), "audit target ref");
        requireEqual(sourceObjectId, audit.sourceTip(), "audit exact source ID");
        requireEqual(targetObjectId, audit.oldTargetObjectId(), "audit exact old target ID");
        requireEqual(receipt.newObjectId(), audit.newTargetObjectId(), "audit exact new target ID");
        requireEqual(2, audit.currentApprovals(), "audit current approval count");
        requireEqual(List.of("build", "security"), audit.successfulChecks(),
                "audit current successful checks");
        requireEqual(MergeStrategy.MERGE_COMMIT, audit.strategy(), "audit merge strategy");
        requireEqual(List.of(targetObjectId, sourceObjectId), audit.resultParentObjectIds(),
                "audit exact result topology");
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
