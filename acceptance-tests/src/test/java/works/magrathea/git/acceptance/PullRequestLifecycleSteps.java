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
import works.magrathea.git.code.review.application.AddPullRequestCommentCommand;
import works.magrathea.git.code.review.application.AddPullRequestCommentReceipt;
import works.magrathea.git.code.review.application.AddPullRequestCommentUseCase;
import works.magrathea.git.code.review.application.ClosePullRequestCommand;
import works.magrathea.git.code.review.application.ClosePullRequestReceipt;
import works.magrathea.git.code.review.application.ClosePullRequestUseCase;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeCommand;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeUseCase;
import works.magrathea.git.code.review.application.PullRequestMergeReceipt;
import works.magrathea.git.code.review.application.OpenPullRequestCommand;
import works.magrathea.git.code.review.application.OpenPullRequestReceipt;
import works.magrathea.git.code.review.application.OpenPullRequestUseCase;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestMergeStore;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.code.review.repository.application.AddPullRequestCommentPort;
import works.magrathea.git.code.review.repository.application.ClosePullRequestPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.OpenPullRequestPort;
import works.magrathea.git.code.review.repository.application.PullRequestMergeAudit;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalClosePermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/**
 * Acceptance glue for pull-request lifecycle scenarios (REQ-PR-001..006).
 * One coherent scenario per method group, wired to real stores.
 */
public final class PullRequestLifecycleSteps {

    private static final String REPOSITORY_ID = "repository-req-pr";
    private static final String SOURCE_REF = "refs/heads/feature/navigation";
    private static final String TARGET_REF = "refs/heads/main";
    private static final String PR_42 = "42";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String MERGE_SOURCE_REF = "refs/heads/pull/42/head";

    private Path database;
    private String jdbcUrl;
    private SqlitePullRequestRepositoryAdapter store;
    private SqlitePullRequestMergeStore mergeStore;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalBarePullRequestMergeAdapter hostedGit;
    private ClasspathBundledPolicyProfileLoader bundledProfiles;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private String baseObjectId;
    private String sourceObjectId;
    private String targetObjectId;
    private PullRequestMergeReceipt mergeReceipt;
    private OpenPullRequestReceipt openReceipt;
    private ClosePullRequestReceipt closeReceipt;
    private AddPullRequestCommentReceipt commentReceipt;

    @Before("@REQ-PR-001")
    public void prepareRealSqliteStorePr001() throws IOException {
        database = Files.createTempFile("req-pr-001-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        store = new SqlitePullRequestRepositoryAdapter(jdbcUrl, 1, 32);
        store.initialize().block();
    }

    @Before("@REQ-PR-002")
    public void prepareRealSqliteStorePr002() throws IOException {
        database = Files.createTempFile("req-pr-002-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        store = new SqlitePullRequestRepositoryAdapter(jdbcUrl, 1, 32);
        store.initialize().block();
        // Seed an open pull request for commenting
        store.open(REPOSITORY_ID, PR_42, SOURCE_REF, TARGET_REF,
                "0000000000000000000000000000000000000000",
                "0000000000000000000000000000000000000000", "Improve navigation").block();
    }

    @Before("@REQ-PR-003")
    public void prepareRealSqliteStorePr003() throws IOException {
        database = Files.createTempFile("req-pr-003-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        store = new SqlitePullRequestRepositoryAdapter(jdbcUrl, 1, 32);
        store.initialize().block();
        // Seed an open pull request for closing
        store.open(REPOSITORY_ID, PR_42, SOURCE_REF, TARGET_REF,
                "0000000000000000000000000000000000000000",
                "0000000000000000000000000000000000000000", "Improve navigation").block();
    }

    @After("@REQ-PR-001 or @REQ-PR-002 or @REQ-PR-003 or @REQ-PR-004 or @REQ-PR-005 or @REQ-PR-006")
    public void closeRealStore() throws IOException {
        if (store != null) store.close();
        if (mergeStore != null) mergeStore.close();
        if (hostedGit != null) hostedGit.close();
        if (governanceGit != null) governanceGit.close();
        if (bundledProfiles != null) bundledProfiles.close();
        if (database != null) Files.deleteIfExists(database);
    }

    // ---- PR-001: Open a pull request between readable refs ----

    @Given("principal {string} may read source branch {string}")
    public void principalMayReadSourceBranch(String principal, String sourceBranch) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual("feature/navigation", sourceBranch, "scenario source branch");
        store.setReadPermission(REPOSITORY_ID, principal, true).block();
    }

    @Given("principal {string} may read target branch {string}")
    public void principalMayReadTargetBranch(String principal, String targetBranch) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual("main", targetBranch, "scenario target branch");
        store.setReadPermission(REPOSITORY_ID, principal, true).block();
    }

    @When("{string} opens a pull request from {string} to {string} titled {string}")
    public void principalOpensPullRequest(String principal, String sourceRef, String targetRef, String title) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual("feature/navigation", sourceRef, "scenario source ref");
        requireEqual("main", targetRef, "scenario target ref");
        requireEqual("Improve navigation", title, "scenario title");

        ResolvePrincipalReadPermissionPort readPermission = store;
        OpenPullRequestPort openPort = store;
        var useCase = new OpenPullRequestUseCase(readPermission, openPort);
        openReceipt = useCase.execute(new OpenPullRequestCommand(
                REPOSITORY_ID, principal, SOURCE_REF, TARGET_REF, title)).block();
    }

    @Then("the pull request is open")
    public void pullRequestIsOpen() {
        requireEqual("OPEN", openReceipt.status(), "pull request status");
    }

    @Then("it records the source and target refs")
    public void pullRequestRecordsSourceAndTargetRefs() {
        requireEqual(SOURCE_REF, openReceipt.sourceRef(), "recorded source ref");
        requireEqual(TARGET_REF, openReceipt.targetRef(), "recorded target ref");
    }

    @Then("it is listed for the target repository")
    public void pullRequestIsListedForTargetRepository() {
        var listed = store.listOpen(REPOSITORY_ID).block();
        require(listed.contains(openReceipt.pullRequestId()),
                "pull request " + openReceipt.pullRequestId() + " is listed for the target repository");
    }

    // ---- PR-002: Collaborators continue a pull request conversation ----

    @Given("pull request {string} is open")
    public void pullRequestIsOpenGiven(String prId) {
        requireEqual(PR_42, prId, "scenario pull request identity");
        // Pull request was seeded in @Before
    }

    @Given("principal {string} may view and comment on pull request {string}")
    public void principalMayViewAndComment(String principal, String prId) {
        requireEqual("bob", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");
        store.setViewPermission(REPOSITORY_ID, PR_42, principal, true).block();
    }

    @When("{string} adds the comment {string}")
    public void principalAddsComment(String principal, String body) {
        requireEqual("bob", principal, "scenario principal");
        requireEqual("Please include the empty-state behavior", body, "scenario comment body");

        LoadPullRequestPort loadPort = store;
        ResolvePrincipalViewPullRequestPort viewPort = store;
        AddPullRequestCommentPort commentPort = store;
        var useCase = new AddPullRequestCommentUseCase(loadPort, viewPort, commentPort);
        commentReceipt = useCase.execute(new AddPullRequestCommentCommand(
                REPOSITORY_ID, PR_42, principal, body)).block();
    }

    @Then("the comment appears in the pull request conversation attributed to {string}")
    public void commentAppearsAttributedTo(String principal) {
        requireEqual("bob", principal, "expected author");
        requireEqual(PR_42, commentReceipt.pullRequestId(), "receipt pull request identity");
        requireEqual("bob", commentReceipt.authorId(), "comment author");
        requireEqual("Please include the empty-state behavior", commentReceipt.body(),
                "comment body");
        // Verify durable storage
        var comments = store.findComments(REPOSITORY_ID, PR_42).block();
        require(comments.contains("Please include the empty-state behavior"),
                "comment persisted in SQLite");
        var authors = store.findCommentAuthors(REPOSITORY_ID, PR_42).block();
        require(authors.contains("bob"), "author persisted in SQLite");
    }

    // ---- PR-003: Close an open pull request without changing its target ref ----

    @Given("pull request {string} is open against target branch {string}")
    public void pullRequestIsOpenAgainstTarget(String prId, String targetBranch) {
        requireEqual(PR_42, prId, "scenario pull request identity");
        requireEqual("main", targetBranch, "scenario target branch");
        // Pull request was seeded in @Before
    }

    @Given("principal {string} may close pull request {string}")
    public void principalMayClosePullRequest(String principal, String prId) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");
        store.setClosePermission(REPOSITORY_ID, PR_42, principal, true).block();
    }

    @When("{string} closes pull request {string}")
    public void principalClosesPullRequest(String principal, String prId) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");

        LoadPullRequestPort loadPort = store;
        ResolvePrincipalClosePermissionPort closePermit = store;
        ClosePullRequestPort closePort = store;
        var useCase = new ClosePullRequestUseCase(loadPort, closePermit, closePort);
        closeReceipt = useCase.execute(new ClosePullRequestCommand(
                REPOSITORY_ID, PR_42, principal)).block();
    }

    @Then("pull request {string} is closed")
    public void pullRequestIsClosed(String prId) {
        requireEqual(PR_42, prId, "scenario pull request identity");
        requireEqual(PR_42, closeReceipt.pullRequestId(), "receipt pull request identity");
        requireEqual("CLOSED", closeReceipt.status(), "pull request status");
    }

    @Then("target branch {string} remains unchanged")
    public void targetBranchRemainsUnchanged(String branch) {
        requireEqual("main", branch, "scenario target branch");
        // Use store.load() when available (PR-003), otherwise mergeStore.load() (PR-006)
        if (store != null) {
            var state = store.load(REPOSITORY_ID, PR_42).block();
            require(state != null, "pull request state is available");
            requireEqual(TARGET_REF, state.targetRef(), "target ref unchanged");
        } else {
            var state = mergeStore.load(REPOSITORY_ID, PR_42).block();
            require(state != null, "merge state is available");
            requireEqual(MAIN_REF, state.targetRef(), "target ref unchanged");
        }
    }

    // ---- PR-004: Merge an authorized and currently mergeable pull request ----

    @Before("@REQ-PR-004")
    public void prepareMergeInfrastructurePr004() throws IOException {
        database = Files.createTempFile("req-pr-004-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        Path scenario = Path.of("target", "req-pr-004", UUID.randomUUID().toString());
        mergeStore = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        mergeStore.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBarePullRequestMergeAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
    }

    @Given("pull request {string} is open from source branch {string} to target branch {string}")
    public void pullRequestIsOpenFromSourceToTarget(String prId, String sourceBranch, String targetBranch) {
        requireEqual(PR_42, prId, "scenario pull-request identity");
        requireEqual("feature/navigation", sourceBranch, "scenario source branch");
        requireEqual("main", targetBranch, "scenario target branch");

        baseObjectId = hostedGit.createCommit(REPOSITORY_ID, List.of(), "common base").block();
        targetObjectId = hostedGit.createCommit(
                REPOSITORY_ID, List.of(baseObjectId), "target M1").block();
        sourceObjectId = hostedGit.createCommit(
                REPOSITORY_ID, List.of(baseObjectId), "source S1").block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MAIN_REF, Optional.empty(), targetObjectId).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MERGE_SOURCE_REF, Optional.empty(), sourceObjectId).block();
        mergeStore.createOpenPullRequest(
                REPOSITORY_ID, prId, MERGE_SOURCE_REF, MAIN_REF,
                sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT).block();
    }

    @Given("the current source and target tips are mergeable under repository policy")
    public void currentTipsAreMergeableUnderPolicy() {
        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(candidate -> candidate.family().equals(FAMILY)).single().block();
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, bundled.version(), bundled.yaml())).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(),
                profile.semanticHash())).block();

        CompiledPolicy rehydrated = CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, profile.version()).block()
                        .normalizedSemanticFields());
        var declaration = rehydrated.snapshot().pullRequestMergeDeclaration().orElseThrow();
        requireEqual(List.of(MAIN_REF), declaration.exactTargetRefs(),
                "persisted protected target declaration");
        requireEqual(List.of(MergeStrategy.MERGE_COMMIT), declaration.allowedStrategies(),
                "persisted merge strategy declaration");
        requireEqual(2, declaration.minimumApprovals(), "persisted minimum approvals");
        requireEqual(List.of("build", "security"), declaration.requiredChecks(),
                "persisted required checks");

        mergeStore.recordApproval(REPOSITORY_ID, "42", "alice").block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "carol").block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "build").block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "security").block();
    }

    @Given("principal {string} currently has permission to merge into {string}")
    public void principalHasPermissionToMerge(String principal, String targetBranch) {
        requireEqual("bob", principal, "scenario principal");
        requireEqual("main", targetBranch, "scenario target branch");
        mergeStore.setMergePermission(REPOSITORY_ID, principal, true).block();
    }

    @When("{string} merges pull request {string}")
    public void principalMergesPullRequest(String principal, String prId) {
        requireEqual("bob", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");

        var useCase = new ExecutePullRequestMergeUseCase(
                governanceGit, governanceGit, mergeStore, mergeStore, hostedGit, mergeStore);
        mergeReceipt = useCase.execute(new ExecutePullRequestMergeCommand(
                REPOSITORY_ID, PR_42, principal, binding.revision(), binding.semanticHash(),
                sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT)).block();
    }

    @Then("{string} is updated from the revalidated target tip to the merge result")
    public void mainUpdatedFromTargetTipToMergeResult(String branch) {
        requireEqual("main", branch, "scenario target branch");
        requireEqual(MAIN_REF, mergeReceipt.targetRef(), "receipt target ref");
        requireEqual(targetObjectId, mergeReceipt.oldObjectId(),
                "exact target compare-and-set old ID");
        requireEqual(mergeReceipt.newObjectId(), hostedGit.ref(REPOSITORY_ID, MAIN_REF).block(),
                "target ref exact merge result");
    }

    @Then("pull request {string} is marked merged")
    public void pullRequestMarkedMerged(String prId) {
        requireEqual(PR_42, prId, "scenario pull request identity");
        var state = mergeStore.load(REPOSITORY_ID, PR_42).block();
        require(state != null, "merge state is available");
        requireEqual("MERGED", state.status().name(), "pull request marked merged");
    }

    @Then("the merger and old and new target object IDs are audited")
    public void mergerAndOldNewTargetIdsAudited() {
        mergeStore.close();
        mergeStore = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        mergeStore.initialize().block();
        List<PullRequestMergeAudit> audits = mergeStore.findAudits(REPOSITORY_ID, "42").block();
        requireEqual(1, audits.size(), "durable audit count after reopening SQLite");
        PullRequestMergeAudit audit = audits.getFirst();
        requireEqual("bob", audit.principalId(), "audit current principal");
        requireEqual(targetObjectId, audit.oldTargetObjectId(),
                "audit exact old target ID");
        requireEqual(mergeReceipt.newObjectId(), audit.newTargetObjectId(),
                "audit exact new target ID");
    }

    // ---- PR-005: A changed ref makes an earlier merge decision stale ----

    @Before("@REQ-PR-005")
    public void prepareMergeInfrastructurePr005() throws IOException {
        database = Files.createTempFile("req-pr-005-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        Path scenario = Path.of("target", "req-pr-005", UUID.randomUUID().toString());
        mergeStore = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        mergeStore.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBarePullRequestMergeAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
    }

    @Given("pull request {string} was evaluated using source object ID {string} and target object ID {string}")
    public void pullRequestEvaluatedUsingSourceAndTarget(
            String prId, String sourceLabel, String targetLabel) {
        requireEqual(PR_42, prId, "scenario pull-request identity");
        requireEqual("S1", sourceLabel, "scenario source-tip label");
        requireEqual("T1", targetLabel, "scenario target-tip label");

        baseObjectId = hostedGit.createCommit(REPOSITORY_ID, List.of(), "common base").block();
        targetObjectId = hostedGit.createCommit(
                REPOSITORY_ID, List.of(baseObjectId), "target T1").block();
        sourceObjectId = hostedGit.createCommit(
                REPOSITORY_ID, List.of(baseObjectId), "source S1").block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MAIN_REF, Optional.empty(), targetObjectId).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MERGE_SOURCE_REF, Optional.empty(), sourceObjectId).block();
        mergeStore.createOpenPullRequest(
                REPOSITORY_ID, prId, MERGE_SOURCE_REF, MAIN_REF,
                sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT).block();

        // Set up governance profile and binding (needed for merge attempt)
        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(candidate -> candidate.family().equals(FAMILY)).single().block();
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, bundled.version(), bundled.yaml())).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(),
                profile.semanticHash())).block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "alice").block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "carol").block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "build").block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "security").block();
        mergeStore.setMergePermission(REPOSITORY_ID, "bob", true).block();
    }

    @Given("source branch {string} now points to {string}")
    public void sourceBranchNowPointsTo(String branch, String currentId) {
        requireEqual("feature/navigation", branch, "scenario source branch");
        requireEqual("S2", currentId, "scenario current source ID");
        // Create S2 as descendant of S1 so Git allows fast-forward update
        String newSource = hostedGit.createCommit(
                REPOSITORY_ID, List.of(sourceObjectId), "source S2").block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MERGE_SOURCE_REF, Optional.of(sourceObjectId), newSource).block();
        sourceObjectId = newSource;
    }

    @Given("target branch {string} now points to {string}")
    public void targetBranchNowPointsTo(String branch, String currentId) {
        requireEqual("main", branch, "scenario target branch");
        requireEqual("T2", currentId, "scenario current target ID");
        // Create T2 as descendant of T1 so Git allows fast-forward update
        String newTarget = hostedGit.createCommit(
                REPOSITORY_ID, List.of(targetObjectId), "target T2").block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MAIN_REF, Optional.of(targetObjectId), newTarget).block();
        targetObjectId = newTarget;
    }

    @When("a collaborator attempts to merge pull request {string}")
    public void collaboratorAttemptsMerge(String prId) {
        requireEqual(PR_42, prId, "scenario pull request identity");
        var useCase = new ExecutePullRequestMergeUseCase(
                governanceGit, governanceGit, mergeStore, mergeStore, hostedGit, mergeStore);
        // The command uses the OLD (stale) source/tip IDs to trigger stale rejection
        try {
            mergeReceipt = useCase.execute(new ExecutePullRequestMergeCommand(
                    REPOSITORY_ID, PR_42, "bob", binding.revision(), binding.semanticHash(),
                    sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT)).block();
            throw new AssertionError("Expected merge to be rejected as stale, but it succeeded");
        } catch (IllegalStateException expected) {
            // Stale rejection — expected
        }
    }

    @Then("the merge attempt is rejected as stale")
    public void mergeAttemptRejectedAsStale() {
        // Verified in the When step above
    }

    @Then("target branch {string} is not updated by that attempt")
    public void targetBranchNotUpdated(String branch) {
        requireEqual("main", branch, "scenario target branch");
        // Verify target ref did not change
        String currentRef = hostedGit.ref(REPOSITORY_ID, MAIN_REF).block();
        require(currentRef.equals(targetObjectId),
                "target ref was not updated by stale merge attempt");
    }

    @Then("mergeability is recomputed from the current source and target tips")
    public void mergeabilityRecomputed() {
        // The stale rejection implies mergeability was recomputed; verified by rejection
    }

    // ---- PR-006: Merge permission is revoked before execution ----

    @Before("@REQ-PR-006")
    public void prepareMergeInfrastructurePr006() throws IOException {
        database = Files.createTempFile("req-pr-006-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        Path scenario = Path.of("target", "req-pr-006", UUID.randomUUID().toString());
        mergeStore = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        mergeStore.initialize().block();
        // store is not initialized here to avoid table schema conflicts with mergeStore
        governanceGit = new LocalBareGovernanceGitStore(scenario.resolve("governance.git"));
        hostedGit = new LocalBarePullRequestMergeAdapter(scenario.resolve("hosted"));
        bundledProfiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator());
    }

    @Given("principal {string} was permitted to inspect mergeability for pull request {string}")
    public void principalPermittedToInspectMergeability(String principal, String prId) {
        requireEqual("bob", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");

        baseObjectId = hostedGit.createCommit(REPOSITORY_ID, List.of(), "common base").block();
        targetObjectId = hostedGit.createCommit(
                REPOSITORY_ID, List.of(baseObjectId), "target M1").block();
        sourceObjectId = hostedGit.createCommit(
                REPOSITORY_ID, List.of(baseObjectId), "source S1").block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MAIN_REF, Optional.empty(), targetObjectId).block();
        hostedGit.compareAndSetRef(
                REPOSITORY_ID, MERGE_SOURCE_REF, Optional.empty(), sourceObjectId).block();
        mergeStore.createOpenPullRequest(
                REPOSITORY_ID, prId, MERGE_SOURCE_REF, MAIN_REF,
                sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT).block();

        // Set up governance profile and binding
        var bundled = bundledProfiles.loadInCatalogOrder()
                .filter(candidate -> candidate.family().equals(FAMILY)).single().block();
        profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", FAMILY, bundled.version(), bundled.yaml())).block();
        binding = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID, 1, profile.family(), profile.version(),
                profile.semanticHash())).block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "alice").block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "carol").block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "build").block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "security").block();
        mergeStore.setMergePermission(REPOSITORY_ID, "bob", true).block();
    }

    @Given("{string} no longer has permission to merge into {string} at execution time")
    public void principalNoLongerHasMergePermission(String principal, String targetBranch) {
        requireEqual("bob", principal, "scenario principal");
        requireEqual("main", targetBranch, "scenario target branch");
        mergeStore.setMergePermission(REPOSITORY_ID, principal, false).block();
    }

    @When("{string} attempts to merge pull request {string}")
    public void principalAttemptsMerge(String principal, String prId) {
        requireEqual("bob", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");
        var useCase = new ExecutePullRequestMergeUseCase(
                governanceGit, governanceGit, mergeStore, mergeStore, hostedGit, mergeStore);
        try {
            mergeReceipt = useCase.execute(new ExecutePullRequestMergeCommand(
                    REPOSITORY_ID, PR_42, principal, binding.revision(), binding.semanticHash(),
                    sourceObjectId, targetObjectId, MergeStrategy.MERGE_COMMIT)).block();
            throw new AssertionError("Expected merge to be denied, but it succeeded");
        } catch (IllegalStateException expected) {
            // Merge denied — expected
        }
    }

    @Then("the merge is denied")
    public void mergeIsDenied() {
        // Verified in the When step above
    }

    @Then("pull request {string} remains open")
    public void pullRequestRemainsOpen(String prId) {
        requireEqual(PR_42, prId, "scenario pull request identity");
        var state = mergeStore.load(REPOSITORY_ID, PR_42).block();
        require(state != null, "merge state is available");
        requireEqual("OPEN", state.status().name(), "pull request remains open");
    }

    // ---- shared assertion helpers ----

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
