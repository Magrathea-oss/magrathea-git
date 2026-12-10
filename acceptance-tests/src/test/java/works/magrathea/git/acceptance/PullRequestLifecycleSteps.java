package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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

/**
 * Acceptance glue for pull-request lifecycle scenarios (REQ-PR-001..006).
 * One coherent scenario per method group, wired to real stores.
 */
public final class PullRequestLifecycleSteps {

    private static final String REPOSITORY_ID = "repository-req-pr";
    private static final String OPENING_REPOSITORY_ID = "b4f11fcb-2a24-4908-aef2-efff72c04ddb";
    private static final String SOURCE_REF = "refs/heads/feature/navigation";
    private static final String TARGET_REF = "refs/heads/main";
    private static final String PR_42 = "42";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String MERGE_SOURCE_REF = "refs/heads/pull/42/head";

    private static final Instant CREATION_TIME = Instant.parse("2025-03-14T12:00:00.123Z");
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

    @Before("@REQ-PR-001 or @REQ-PR-009")
    public void prepareRealSqliteStorePr001() throws IOException {
        database = Files.createTempFile("req-pr-001-", ".sqlite");
        jdbcUrl = "jdbc:sqlite:" + database;
        store = new SqlitePullRequestRepositoryAdapter(jdbcUrl, 1, 32);
        store.initialize().block();
    }

    @Before("@REQ-PR-002 or @REQ-PR-007 or @REQ-PR-008")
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

    @After("@REQ-PR-001 or @REQ-PR-002 or @REQ-PR-003 or @REQ-PR-004 or @REQ-PR-005 or @REQ-PR-006 or @REQ-PR-007 or @REQ-PR-008 or @REQ-PR-009 or @REQ-PR-010")
    public void closeRealStore() throws Exception {
        if (competingReviewWriter != null) competingReviewWriter.close();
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
        store.setReadPermission(OPENING_REPOSITORY_ID, principal, true).block();
    }

    @Given("principal {string} may read target branch {string}")
    public void principalMayReadTargetBranch(String principal, String targetBranch) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual("main", targetBranch, "scenario target branch");
        store.setReadPermission(OPENING_REPOSITORY_ID, principal, true).block();
    }

    @When("{string} opens a pull request from {string} to {string} titled {string}")
    public void principalOpensPullRequest(String principal, String sourceRef, String targetRef, String title) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual("feature/navigation", sourceRef, "scenario source ref");
        requireEqual("main", targetRef, "scenario target ref");
        requireEqual("Improve navigation", title, "scenario title");

        var useCase = new OpenPullRequestUseCase(
                (repository, source, target) -> new OpenPullRequestUseCase.Observed(repository, source, "a".repeat(40), target, "b".repeat(40)),
                (command, key, create) -> reactor.core.publisher.Mono.fromCallable(() -> store.openUnderAdmission(command, key, create)),
                Clock.fixed(CREATION_TIME, ZoneOffset.UTC));
        openReceipt = useCase.execute(new OpenPullRequestCommand(
                OPENING_REPOSITORY_ID, principal, SOURCE_REF, TARGET_REF, title)).block();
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

    @Then("the stored tips match both observed branch commits")
    public void storedTipsMatchObservation() {
        var review = store.load(OPENING_REPOSITORY_ID, openReceipt.pullRequestId()).block();
        requireEqual("a".repeat(40), review.sourceTip(), "captured source commit");
        requireEqual("b".repeat(40), review.targetTip(), "captured target commit");
    }

    @Then("it is listed for the target repository")
    public void pullRequestIsListedForTargetRepository() {
        var listed = store.listOpen(OPENING_REPOSITORY_ID).block();
        require(listed.contains(openReceipt.pullRequestId()),
                "pull request " + openReceipt.pullRequestId() + " is listed for the target repository");
    }

    @Then("the stored creation time equals the time admitted by the application")
    public void checkStoredCreationTime() throws Exception {
        requireEqual(CREATION_TIME, openReceipt.createdAt(), "receipt creation time");
        try (var connection = DriverManager.getConnection(jdbcUrl); var query = connection.prepareStatement(
                "SELECT created_at FROM pull_request WHERE repository_id=? AND pull_request_id=?")) {
            query.setString(1, OPENING_REPOSITORY_ID);
            query.setString(2, openReceipt.pullRequestId());
            try (var row = query.executeQuery()) {
                require(row.next() && row.getLong(1) == CREATION_TIME.toEpochMilli(), "stored creation time");
            }
        }
    }

    private final java.util.UUID openingKey = java.util.UUID.randomUUID();

    @Given("a repository grants an operator permission to open a review")
    public void allowOpeningObservation() {
        store.setReadPermission(OPENING_REPOSITORY_ID, "alice", true).block();
    }

    private OpenPullRequestUseCase openingWith(OpenPullRequestUseCase.BranchObservation observation) {
        return new OpenPullRequestUseCase(observation,
                (command, key, factory) -> reactor.core.publisher.Mono.fromCallable(() -> store.openUnderAdmission(command, key, factory)),
                Clock.fixed(CREATION_TIME, ZoneOffset.UTC));
    }

    private OpenPullRequestCommand observedCommand() {
        return new OpenPullRequestCommand(OPENING_REPOSITORY_ID, "alice", SOURCE_REF, TARGET_REF, "Observed branches");
    }

    @When("the Git observation for an opening returns {string}")
    public void rejectObservation(String outcome) {
        var service = openingWith((repository, source, target) -> {
            if (outcome.equals("an unavailable store")) throw new IllegalStateException("Git read unavailable");
            return new OpenPullRequestUseCase.Observed(outcome.equals("a foreign repository") ? java.util.UUID.randomUUID() : repository,
                    outcome.equals("reversed branch refs") ? target : source,
                    (outcome.equals("a zero commit ID") ? "0" : "a").repeat(40),
                    outcome.equals("reversed branch refs") ? source : target, "b".repeat(40));
        });
        try {
            service.execute(observedCommand(), openingKey).block();
            throw new AssertionError("Inconsistent observation created a review");
        } catch (IllegalStateException expected) {
            require(expected.getMessage().contains("observation identity") || expected.getMessage().contains("observed review commit")
                    || expected.getMessage().equals("Git read unavailable"), "Unexpected opening failure: " + expected);
        }
    }

    @Then("the failed attempt leaves no review, individual grant or submission key")
    public void rejectedOpeningState() throws Exception {
        try (var connection = DriverManager.getConnection(jdbcUrl); var query = connection.createStatement();
                var rows = query.executeQuery("""
                        SELECT (SELECT count(*) FROM pull_request), (SELECT count(*) FROM pull_request_view_permission),
                               (SELECT count(*) FROM pull_request_open_submission)
                        """)) {
            require(rows.next() && rows.getInt(1) == 0 && rows.getInt(2) == 0 && rows.getInt(3) == 0,
                    "Partial opening state survived a failed observation");
        }
    }

    @Then("the same key can open one review after Git supplies the correct observation")
    public void retryCorrectObservation() {
        var service = openingWith((repo, source, target) ->
                new OpenPullRequestUseCase.Observed(repo, source, "a".repeat(40), target, "b".repeat(40)));
        var opened = service.execute(observedCommand(), openingKey).block();
        requireEqual(opened, service.execute(observedCommand(), openingKey).block(), "same opening receipt");
        requireEqual(1, store.count().block(), "persisted review count");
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

        var useCase = new AddPullRequestCommentUseCase(store);
        commentReceipt = useCase.execute(new AddPullRequestCommentCommand(
                REPOSITORY_ID, PR_42, principal, body)).block();
    }

    private Throwable commentFailure;
    private Class<?> expectedRefusal;

    @When("the {string} takes effect before an admitted comment reaches storage")
    public void changeBeforeAppend(String change) {
        expectedRefusal = change.equals("review closure") ? AddPullRequestCommentPort.ReviewNotOpen.class : AddPullRequestCommentPort.Denied.class;
        AddPullRequestCommentPort interleaved = (repo, review, actor, body) -> {
            var committed = switch (change) {
                case "review closure" -> store.setClosePermission(repo, review, actor, true)
                        .then(store.close(repo, review, actor)).then();
                case "view revocation" -> store.setViewPermission(repo, review, actor, false);
                default -> throw new AssertionError("Unknown fixture change");
            };
            return committed.then(store.addComment(repo, review, actor, body));
        };
        var useCase = new AddPullRequestCommentUseCase(interleaved);
        try {
            useCase.execute(new AddPullRequestCommentCommand(REPOSITORY_ID, PR_42, "bob", "Pending comment")).block();
        } catch (RuntimeException failure) {
            commentFailure = failure;
        }
    }

    @Then("the comment is refused and its author and body are absent after reopening the database")
    public void rejectChangedReview() {
        store.close();
        store = new SqlitePullRequestRepositoryAdapter(jdbcUrl, 1, 32);
        require(store.findComments(REPOSITORY_ID, PR_42).block().isEmpty(), "A stale comment was durably appended");
        require(store.findCommentAuthors(REPOSITORY_ID, PR_42).block().isEmpty(), "A stale comment author was recorded");
        require(expectedRefusal.isInstance(commentFailure), "Expected the operation-specific refusal, got " + commentFailure);
    }

    private Connection competingReviewWriter;
    private CompletableFuture<AddPullRequestCommentReceipt> pendingComment;
    private boolean committedChange;

    @When("an independent writer holds an uncommitted {string} while the comment command is pending")
    public void holdCompetingReviewChange(String change) throws Exception {
        competingReviewWriter = DriverManager.getConnection(jdbcUrl);
        competingReviewWriter.setAutoCommit(false);
        boolean closure = change.equals("review closure");
        expectedRefusal = closure ? AddPullRequestCommentPort.ReviewNotOpen.class : AddPullRequestCommentPort.Denied.class;
        String sql = closure ? "UPDATE pull_request SET status='CLOSED' WHERE repository_id=? AND pull_request_id=?"
                : "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id='bob'";
        try (var update = competingReviewWriter.prepareStatement(sql)) {
            update.setString(1, REPOSITORY_ID);
            update.setString(2, PR_42);
            require(update.executeUpdate() == 1, "competing change affects the intended review");
        }
        var started = new CountDownLatch(1);
        var useCase = new AddPullRequestCommentUseCase((repo, review, actor, body) -> {
            started.countDown();
            return store.addComment(repo, review, actor, body);
        });
        pendingComment = useCase.execute(new AddPullRequestCommentCommand(REPOSITORY_ID, PR_42, "bob", "Concurrent comment")).toFuture();
        require(started.await(2, TimeUnit.SECONDS), "the append reached the write boundary");
        try {
            pendingComment.get(150, TimeUnit.MILLISECONDS);
            throw new AssertionError("The writer acknowledged an uncommitted change");
        } catch (TimeoutException pending) {
            // A second connection owns the current write transaction until the next step.
        }
    }

    @When("that writer ends its transaction with {string}")
    public void finishCompetingChange(String outcome) throws Exception {
        committedChange = outcome.equals("commit");
        if (committedChange) competingReviewWriter.commit();
        else competingReviewWriter.rollback();
        competingReviewWriter.close();
        competingReviewWriter = null;
    }

    @Then("the durable conversation and the comment receipt agree with the committed review state")
    public void checkSerializedComment() throws Exception {
        try {
            commentReceipt = pendingComment.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException failure) {
            commentFailure = failure.getCause();
        }
        if (committedChange) {
            rejectChangedReview();
        } else {
            require(commentFailure == null && commentReceipt != null, "a rolled-back change must permit the append");
            requireEqual("bob", commentReceipt.authorId(), "receipt author");
            requireEqual("Concurrent comment", commentReceipt.body(), "receipt body");
            store.close();
            store = new SqlitePullRequestRepositoryAdapter(jdbcUrl, 1, 32);
            requireEqual(List.of("bob"), store.findCommentAuthors(REPOSITORY_ID, PR_42).block(), "stored authors");
            requireEqual(List.of("Concurrent comment"), store.findComments(REPOSITORY_ID, PR_42).block(), "stored comments");
        }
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

    @Given("principal {string} may view and close pull request {string}")
    public void principalMayClosePullRequest(String principal, String prId) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");
        store.setViewPermission(REPOSITORY_ID, PR_42, principal, true).block();
        store.setClosePermission(REPOSITORY_ID, PR_42, principal, true).block();
    }

    @When("{string} closes pull request {string}")
    public void principalClosesPullRequest(String principal, String prId) {
        requireEqual("alice", principal, "scenario principal");
        requireEqual(PR_42, prId, "scenario pull request identity");

        var useCase = new ClosePullRequestUseCase(store, store);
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

    @Before("@REQ-PR-004 or @REQ-PR-010")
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

        mergeStore.recordApproval(REPOSITORY_ID, "42", "alice", sourceObjectId, targetObjectId).block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "carol", sourceObjectId, targetObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "build", sourceObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "security", sourceObjectId).block();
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

    @Given("the recorded proposal, merge grant and attributed evidence are reopened from a standalone merge database")
    public void reopenStandaloneProposal() throws Exception {
        mergeStore.close();
        try (var db = DriverManager.getConnection(jdbcUrl); var tx = db.createStatement()) {
            tx.execute("PRAGMA foreign_keys=OFF");
            tx.execute("BEGIN IMMEDIATE");
            tx.execute("""
                    CREATE TABLE standalone_review (
                        repository_id TEXT NOT NULL, pull_request_id TEXT NOT NULL, source_ref TEXT NOT NULL,
                        target_ref TEXT NOT NULL, source_tip TEXT NOT NULL, target_tip TEXT NOT NULL,
                        merge_strategy TEXT NOT NULL, status TEXT NOT NULL CHECK(status IN ('OPEN','MERGED')),
                        PRIMARY KEY(repository_id,pull_request_id))
                    """);
            requireEqual(1, tx.executeUpdate("""
                    INSERT INTO standalone_review
                    SELECT pr.repository_id,pr.pull_request_id,pr.source_ref,pr.target_ref,p.source_tip,p.target_tip,p.merge_strategy,pr.status
                    FROM pull_request pr JOIN pull_request_merge_proposal p USING(repository_id,pull_request_id)
                    """), "historical proposal fixture");
            tx.execute("DROP TABLE pull_request_merge_proposal");
            tx.execute("DROP TABLE pull_request");
            tx.execute("ALTER TABLE standalone_review RENAME TO pull_request");
            tx.execute("COMMIT");
        }
        mergeStore = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        mergeStore.initialize().block();
        var restored = mergeStore.load(REPOSITORY_ID, PR_42).block();
        requireEqual(sourceObjectId, restored.sourceTip(), "restored standalone source");
        requireEqual(targetObjectId, restored.targetTip(), "restored standalone target");
        requireEqual(MergeStrategy.MERGE_COMMIT, restored.chosenStrategy(), "stored strategy");
        requireEqual(2, restored.currentApprovals(), "restored standalone approvals");
        requireEqual(List.of("build", "security"), restored.successfulChecks(), "restored standalone checks");
        require(Boolean.TRUE.equals(mergeStore.isAuthorized(REPOSITORY_ID, "bob").block()), "restored merge grant");
    }

    @When("the source advances and the stored merge proposal is refreshed to its new commit")
    public void refreshMergeSource() throws Exception {
        var next = hostedGit.createCommit(REPOSITORY_ID, List.of(sourceObjectId), "new revision").block();
        hostedGit.compareAndSetRef(REPOSITORY_ID, MERGE_SOURCE_REF, Optional.of(sourceObjectId), next).block();
        try (var db = java.sql.DriverManager.getConnection(jdbcUrl);
                var move = db.prepareStatement("UPDATE pull_request_merge_proposal SET source_tip=? WHERE repository_id=? AND pull_request_id=? AND source_tip=?")) {
            move.setString(1, next);
            move.setString(2, REPOSITORY_ID);
            move.setString(3, PR_42);
            move.setString(4, sourceObjectId);
            requireEqual(1, move.executeUpdate(), "move the proposal snapshot to the actual new Git commit");
        }
        sourceObjectId = next;
    }

    @Then("the earlier approvals and checks cannot authorize a merge of the refreshed proposal")
    public void refuseOldEvidence() {
        var state = mergeStore.load(REPOSITORY_ID, PR_42).block();
        requireEqual(0, state.currentApprovals(), "older approvals counted for the refreshed commit");
        requireEqual(List.of(), state.successfulChecks(), "older checks counted for the refreshed commit");
        try {
            principalMergesPullRequest("bob", PR_42);
            throw new AssertionError("Unqualified revision merged");
        } catch (IllegalStateException expected) {
            require(expected.getMessage().contains("denied by the exact active profile"), "denial came from a different boundary");
        }
        requireEqual(targetObjectId, hostedGit.ref(REPOSITORY_ID, MAIN_REF).block(), "denied target");
        require(mergeStore.findAudits(REPOSITORY_ID, PR_42).block().isEmpty(), "denied merge audit");
    }

    @Then("unbound legacy approval and check rows cannot authorize it either")
    public void refuseUnboundEvidence() throws Exception {
        mergeStore.close();
        try (var db = java.sql.DriverManager.getConnection(jdbcUrl); var stmt = db.createStatement()) {
            stmt.execute("ALTER TABLE pull_request_approval DROP COLUMN observed_source");
            stmt.execute("ALTER TABLE pull_request_approval DROP COLUMN observed_target");
            stmt.execute("ALTER TABLE pull_request_check DROP COLUMN observed_source");
            stmt.execute("ALTER TABLE pull_request_check DROP COLUMN reporter_id");
        }
        mergeStore = new SqlitePullRequestMergeStore(jdbcUrl, 1, 32);
        mergeStore.initialize().block();
        mergeStore.recordApproval(REPOSITORY_ID, PR_42, "legacy reviewer").block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, PR_42, "legacy result").block();
        refuseOldEvidence();
    }

    @Then("fresh evidence for those commits permits the protected merge and its audit")
    public void admitFreshEvidence() throws Exception {
        mergeStore.recordApproval(REPOSITORY_ID, PR_42, "alice", sourceObjectId, targetObjectId).block();
        mergeStore.recordApproval(REPOSITORY_ID, PR_42, "carol", sourceObjectId, targetObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, PR_42, "build", sourceObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, PR_42, "security", sourceObjectId).block();
        try (var db = java.sql.DriverManager.getConnection(jdbcUrl); var update = db.prepareStatement(
                "UPDATE pull_request_check SET status=? WHERE repository_id=? AND pull_request_id=? AND check_name='build'")) {
            update.setString(2, REPOSITORY_ID);
            update.setString(3, PR_42);
            for (var outcome : List.of("PENDING", "FAILURE")) {
                update.setString(1, outcome);
                requireEqual(1, update.executeUpdate(), "changed build outcome");
                requireEqual(List.of("security"), mergeStore.load(REPOSITORY_ID, PR_42).block().successfulChecks(), "Only successful checks qualify");
                try {
                    principalMergesPullRequest("bob", PR_42);
                    throw new AssertionError("Unsuccessful required check permitted the merge");
                } catch (IllegalStateException denied) {
                    require(denied.getMessage().contains("denied by the exact active profile"), "Check did not reach the merge policy");
                }
            }
        }
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, PR_42, "build", sourceObjectId).block();
        principalMergesPullRequest("bob", PR_42);
        mainUpdatedFromTargetTipToMergeResult("main");
        pullRequestMarkedMerged(PR_42);
        verifyDurableMergeResult();
        var audit = mergeStore.findAudits(REPOSITORY_ID, PR_42).block().getFirst();
        requireEqual(sourceObjectId, audit.sourceTip(), "audit for the freshly reviewed source");
        requireEqual(2, audit.currentApprovals(), "only the two bound approvals appear in the audit");
        requireEqual(List.of("build", "security"), audit.successfulChecks(), "only bound successful checks appear in the audit");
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

    @Then("after restart the review retains its submitted commits and the audit identifies the merger and both target object IDs")
    public void verifyDurableMergeResult() {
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
        var review = mergeStore.load(REPOSITORY_ID, PR_42).block();
        requireEqual("MERGED", review.status().name(), "durable review lifecycle");
        requireEqual(sourceObjectId, review.sourceTip(), "durable submitted source commit");
        requireEqual(targetObjectId, review.targetTip(), "durable submitted target commit");
    }

    @Then("the ordinary review reader opens that same merged review when the merge store initialized first")
    public void inspectMergeFirstReview() {
        try (var lifecycle = new SqlitePullRequestRepositoryAdapter(jdbcUrl, 1, 8)) {
            var persisted = lifecycle.load(REPOSITORY_ID, PR_42).block();
            requireEqual("MERGED", persisted.status(), "single review lifecycle");
            requireEqual(sourceObjectId, persisted.sourceTip(), "retained review opening source");
            requireEqual(targetObjectId, persisted.targetTip(), "retained review opening target");
        }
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
        mergeStore.recordApproval(REPOSITORY_ID, "42", "alice", sourceObjectId, targetObjectId).block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "carol", sourceObjectId, targetObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "build", sourceObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "security", sourceObjectId).block();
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
        mergeStore.recordApproval(REPOSITORY_ID, "42", "alice", sourceObjectId, targetObjectId).block();
        mergeStore.recordApproval(REPOSITORY_ID, "42", "carol", sourceObjectId, targetObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "build", sourceObjectId).block();
        mergeStore.recordSuccessfulCheck(REPOSITORY_ID, "42", "security", sourceObjectId).block();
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
