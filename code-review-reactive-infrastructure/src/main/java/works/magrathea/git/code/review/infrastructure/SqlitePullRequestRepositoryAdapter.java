package works.magrathea.git.code.review.infrastructure;

import java.util.function.Supplier;
import works.magrathea.git.code.review.application.ReviewActivity;
import works.magrathea.git.code.review.application.EnableLocalReviewAccess;
import works.magrathea.git.code.review.application.ReviewFiles;
import works.magrathea.git.code.review.application.ReviewCommits;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.Reviewers;
import works.magrathea.git.code.review.application.ReviewRequirements;
import works.magrathea.git.code.review.application.ReadReviewRequirements;
import works.magrathea.git.code.review.application.ReviewThreads;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.domain.ReviewLineAnchor;
import works.magrathea.git.code.review.application.OpenPullRequestCommand;
import works.magrathea.git.code.review.application.OpenPullRequestUseCase;
import works.magrathea.git.code.review.domain.PullRequestDescription;
import works.magrathea.git.code.review.application.ReviewRepositoryContextPort;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import works.magrathea.git.code.review.application.AssignedPullRequestReview;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestId;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.code.review.application.ReviewConversationPort;
import works.magrathea.git.code.review.application.SubmitReviewComment;
import works.magrathea.git.code.review.repository.application.AddPullRequestCommentPort;
import works.magrathea.git.code.review.repository.application.ClosePullRequestPort;
import works.magrathea.git.code.review.repository.application.ListOpenPullRequestsPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.OpenPullRequestPort;
import works.magrathea.git.code.review.repository.application.OpenPullRequestPagePort;
import works.magrathea.git.code.review.repository.application.ClosedPullRequestPagePort;
import works.magrathea.git.code.review.repository.application.ReviewCollection;
import works.magrathea.git.code.review.repository.application.ReviewTitlePagePort;
import works.magrathea.git.code.review.application.ReviewActivityPagePort;
import works.magrathea.git.code.review.repository.application.BranchReviewPagePort;
import works.magrathea.git.code.review.repository.application.CommitReviewPagePort;
import works.magrathea.git.code.review.repository.application.FileReviewCandidates;
import works.magrathea.git.code.review.repository.application.PullRequestState;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalClosePermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;
import works.magrathea.git.code.review.repository.application.ReviewStoreBusy;

/**
 * Durable SQLite adapter for pull-request lifecycle operations.
 * Blocking JDBC work is isolated on a bounded scheduler.
 */
public final class SqlitePullRequestRepositoryAdapter implements
        OpenPullRequestPort,
        ResolvePrincipalReadPermissionPort,
        ListOpenPullRequestsPort,
        OpenPullRequestPagePort,
        ClosedPullRequestPagePort,
        ReviewTitlePagePort,
        ReviewActivityPagePort,
        BranchReviewPagePort,
        CommitReviewPagePort,
        FileReviewCandidates,
        ReviewConversationPort,
        ClosePullRequestPort,
        ResolvePrincipalClosePermissionPort,
        AddPullRequestCommentPort,
        ResolvePrincipalViewPullRequestPort,
        LoadPullRequestPort,
        AutoCloseable {

    private static final int SQLITE_BUSY = 5;
    private static final int SQLITE_LOCKED = 6;
    private final String jdbcUrl;
    private final Scheduler scheduler;
    private boolean schemaReady;

    public SqlitePullRequestRepositoryAdapter(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "code-review-pr-lifecycle");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open()) { return null; }
        }).then();
    }

    private synchronized void ensureSchema(Statement statement) throws SQLException {
        if (schemaReady) return;
        statement.execute("BEGIN IMMEDIATE");
        try {
            SqlitePullRequestSchema.review(statement);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_read_permission (
                        repository_id TEXT NOT NULL,
                        principal_id TEXT NOT NULL,
                        allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                        PRIMARY KEY(repository_id, principal_id)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_close_permission (
                        repository_id TEXT NOT NULL,
                        pull_request_id TEXT NOT NULL,
                        principal_id TEXT NOT NULL,
                        allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                        PRIMARY KEY(repository_id, pull_request_id, principal_id),
                        FOREIGN KEY(repository_id, pull_request_id)
                            REFERENCES pull_request(repository_id, pull_request_id)
                    )
                    """);
            SqlitePullRequestSchema.individualAccess(statement);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_comment (
                        repository_id TEXT NOT NULL,
                        pull_request_id TEXT NOT NULL,
                        comment_id INTEGER PRIMARY KEY AUTOINCREMENT,
                        author_id TEXT NOT NULL,
                        body TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(repository_id, pull_request_id)
                            REFERENCES pull_request(repository_id, pull_request_id)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS pull_request_open_page
                    ON pull_request(repository_id, status, created_at, pull_request_id)
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS pull_request_closed_page
                    ON pull_request(repository_id, created_at, pull_request_id) WHERE status IN ('CLOSED', 'MERGED')
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS pull_request_open_branch_page
                    ON pull_request(repository_id, source_ref, source_tip, created_at, pull_request_id) WHERE status='OPEN'
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS pull_request_commit_page
                    ON pull_request(repository_id, source_tip, created_at, pull_request_id)
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS pull_request_open_target_page
                    ON pull_request(repository_id, target_ref, created_at, pull_request_id) WHERE status='OPEN'
                    """);
            statement.executeUpdate("""
                    CREATE INDEX IF NOT EXISTS pull_request_comment_page
                    ON pull_request_comment(repository_id, pull_request_id, comment_id)
                    """);
            SqliteReviewActivity.indexes(statement);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_comment_submission (
                        repository_id TEXT NOT NULL, pull_request_id TEXT NOT NULL, author_id TEXT NOT NULL,
                        submission_key TEXT NOT NULL, comment_id INTEGER NOT NULL UNIQUE REFERENCES pull_request_comment(comment_id),
                        previous_id INTEGER NOT NULL,
                        PRIMARY KEY(repository_id, pull_request_id, author_id, submission_key)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_open_submission (
                        repository_id TEXT NOT NULL, principal_id TEXT NOT NULL, submission_key TEXT NOT NULL,
                        pull_request_id TEXT NOT NULL,
                        PRIMARY KEY(repository_id, principal_id, submission_key),
                        UNIQUE(repository_id, pull_request_id),
                        FOREIGN KEY(repository_id,pull_request_id) REFERENCES pull_request(repository_id,pull_request_id)
                    )
                    """);
            SqliteInlineReviewComments.schema(statement);
            SqliteReviewThreads.schema(statement);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS pull_request_reviewer_assignment (
                        repository_id TEXT NOT NULL, pull_request_id TEXT NOT NULL, principal_id TEXT NOT NULL,
                        PRIMARY KEY(repository_id,pull_request_id,principal_id),
                        FOREIGN KEY(repository_id,pull_request_id) REFERENCES pull_request(repository_id,pull_request_id))
                    """);
            SqliteReviewEvidence.schema(statement.getConnection());
            statement.execute("COMMIT");
            schemaReady = true;
        } catch (SQLException failure) {
            try { statement.execute("ROLLBACK"); }
            catch (SQLException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
    }

    // ---- Read permission ----

    /** Acceptance/setup boundary for recording read permission. */
    public Mono<Void> setReadPermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> writeReadPermission(repositoryId, principalId, allowed)).then();
    }

    /** Called inside the catalog admission on its bounded worker. */
    public EnableLocalReviewAccess.Result enableReviewAccess(UUID repositoryId, UUID principalId) throws SQLException {
        return writeReadPermission(repositoryId.toString(), principalId.toString(), true)
                ? EnableLocalReviewAccess.Result.ENABLED : EnableLocalReviewAccess.Result.ALREADY_ENABLED;
    }

    private boolean writeReadPermission(String repositoryId, String principalId, boolean allowed) throws SQLException {
        try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO pull_request_read_permission(repository_id, principal_id, allowed)
                VALUES (?, ?, ?)
                ON CONFLICT(repository_id, principal_id) DO UPDATE SET allowed = excluded.allowed
                WHERE pull_request_read_permission.allowed <> excluded.allowed
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, principalId);
            statement.setInt(3, allowed ? 1 : 0);
            return statement.executeUpdate() == 1;
        }
    }

    @Override
    public Mono<Boolean> mayRead(String repositoryId, String principalId) {
        return readWithContentionMapping(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM pull_request_read_permission
                    WHERE repository_id = ? AND principal_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, principalId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt("allowed") == 1;
                }
            }
        });
    }

    // ---- Open ----

    @Override
    public Mono<Void> open(PullRequest review) {
        if (review.status() != PullRequestStatus.OPEN) return Mono.error(new IllegalArgumentException("Expected an open review"));
        return blocking(() -> {
            try (var connection = open()) { insertOpenReview(connection, review); }
            return null;
        }).then();
    }

    private static void insertOpenReview(Connection connection, PullRequest review) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,description,status,created_at)
                VALUES(?,?,?,?,?,?,?,?,'OPEN',?)
                """)) {
            statement.setString(1, review.repositoryId());
            statement.setString(2, review.id().toString());
            statement.setString(3, review.sourceRef());
            statement.setString(4, review.targetRef());
            statement.setString(5, review.sourceTip());
            statement.setString(6, review.targetTip());
            statement.setString(7, review.title());
            statement.setString(8, review.description().value());
            statement.setLong(9, review.createdAt().toEpochMilli());
            statement.executeUpdate();
        }
    }

    /** Synchronous operation executed within the reserved Namespace Catalog grant on its bounded scheduler. */
    public PullRequest openUnderAdmission(OpenPullRequestCommand command, UUID key, Supplier<PullRequest> create) throws SQLException {
        try (var connection = open(); var tx = connection.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            try (var grant = connection.prepareStatement("""
                    SELECT 1 FROM pull_request_read_permission WHERE repository_id=? AND principal_id=? AND allowed=1
                    """)) {
                grant.setString(1, command.repositoryId());
                grant.setString(2, command.principalId());
                try (var row = grant.executeQuery()) { if (!row.next()) throw new OpenPullRequestUseCase.Denied(); }
            }
            var review = previousOpening(connection, command, key);
            if (review == null) {
                review = create.get();
                insertOpenReview(connection, review);
                try (var grant = connection.prepareStatement("""
                        INSERT INTO pull_request_view_permission(repository_id,pull_request_id,principal_id,allowed) VALUES(?,?,?,1)
                        """)) {
                    grant.setString(1, command.repositoryId());
                    grant.setString(2, review.id().toString());
                    grant.setString(3, command.principalId());
                    grant.executeUpdate();
                }
                SqliteReviewClosing.grantOpener(connection, command.repositoryId(), review.id().toString(), command.principalId());
                try (var record = connection.prepareStatement("""
                        INSERT INTO pull_request_open_submission(repository_id,principal_id,submission_key,pull_request_id) VALUES(?,?,?,?)
                        """)) {
                    record.setString(1, command.repositoryId());
                    record.setString(2, command.principalId());
                    record.setString(3, key.toString());
                    record.setString(4, review.id().toString());
                    record.executeUpdate();
                }
            }
            tx.execute("COMMIT");
            return review;
        }
    }

    private static PullRequest previousOpening(Connection connection, OpenPullRequestCommand command, UUID key) throws SQLException {
        try (var select = connection.prepareStatement("""
                SELECT pr.*,v.allowed FROM pull_request_open_submission s
                JOIN pull_request pr USING(repository_id,pull_request_id)
                LEFT JOIN pull_request_view_permission v USING(repository_id,pull_request_id,principal_id)
                WHERE s.repository_id=? AND s.principal_id=? AND s.submission_key=?
                """)) {
            select.setString(1, command.repositoryId());
            select.setString(2, command.principalId());
            select.setString(3, key.toString());
            try (var row = select.executeQuery()) {
                if (!row.next()) return null;
                if (!row.getBoolean("allowed")) throw new OpenPullRequestUseCase.Denied();
                if (!command.sourceRef().equals(row.getString("source_ref")) || !command.targetRef().equals(row.getString("target_ref"))
                        || !command.title().equals(row.getString("title"))
                        || !command.description().value().equals(row.getString("description"))) throw new OpenPullRequestUseCase.Conflict();
                return PullRequest.restore(PullRequestId.fromStored(row.getString("pull_request_id")), command.repositoryId(),
                        command.sourceRef(), command.targetRef(), row.getString("source_tip"), row.getString("target_tip"),
                        PullRequestStatus.OPEN, command.title(), command.description(), Instant.ofEpochMilli(row.getLong("created_at")));
            }
        }
    }

    // ---- Load ----

    @Override
    public Mono<PullRequestState> load(String repositoryId, String pullRequestId) {
        return readWithContentionMapping(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM pull_request
                    WHERE repository_id = ? AND pull_request_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new PullRequestState(
                            result.getString("repository_id"),
                            result.getString("pull_request_id"),
                            result.getString("source_ref"),
                            result.getString("target_ref"),
                            result.getString("source_tip"),
                            result.getString("target_tip"),
                            result.getString("status"),
                            result.getString("title"), result.getString("description"));
                }
            }
        });
    }

    // ---- List open ----

    @Override
    public Mono<List<String>> listOpen(String repositoryId) {
        return blocking(() -> {
            List<String> ids = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT pull_request_id FROM pull_request
                    WHERE repository_id = ? AND status = 'OPEN'
                    ORDER BY created_at
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        ids.add(result.getString("pull_request_id"));
                    }
                }
            }
            return List.copyOf(ids);
        });
    }

    @Override
    public Mono<OpenPullRequestPagePort.Page> listPage(UUID repositoryId, Optional<String> after, int limit) {
        if (limit < 1 || limit > MAX_PAGE_SIZE) throw new IllegalArgumentException("Invalid page size");
        return readWithContentionMapping(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                String id = repositoryId.toString();
                Long createdAt = null;
                if (after.isPresent()) {
                    try (var anchor = connection.prepareStatement("""
                            SELECT created_at FROM pull_request WHERE repository_id=? AND pull_request_id=?
                            """)) {
                        anchor.setString(1, id);
                        anchor.setString(2, after.orElseThrow());
                        try (var row = anchor.executeQuery()) {
                            if (!row.next()) return null;
                            createdAt = row.getLong(1);
                        }
                    }
                }
                String seek = after.isPresent() ? " AND (created_at, pull_request_id) > (?, ?)" : "";
                try (var query = connection.prepareStatement("""
                        SELECT pull_request_id FROM pull_request WHERE repository_id=? AND status='OPEN'
                        """ + seek + " ORDER BY created_at, pull_request_id LIMIT ?")) {
                    int index = 1;
                    query.setString(index++, id);
                    if (after.isPresent()) {
                        query.setLong(index++, createdAt);
                        query.setString(index++, after.orElseThrow());
                    }
                    query.setInt(index, limit + 1);
                    var ids = new ArrayList<String>();
                    try (var rows = query.executeQuery()) {
                        while (rows.next()) {
                            if (ids.size() == limit) return new OpenPullRequestPagePort.Page(repositoryId, ids, true);
                            ids.add(rows.getString(1));
                        }
                    }
                    return new OpenPullRequestPagePort.Page(repositoryId, ids, false);
                }
            }
        });
    }

    private static final String VIEWABLE_BRANCH_SCOPE = """
            FROM pull_request AS pr JOIN pull_request_view_permission AS view
                 ON view.repository_id = pr.repository_id AND view.pull_request_id = pr.pull_request_id
            WHERE view.principal_id = ? AND view.allowed = 1 AND pr.repository_id = ?
              AND pr.source_ref = ? AND pr.source_tip = ?
            """;

    @Override
    public Mono<ClosedPullRequestPagePort.Page> listClosedPage(UUID repositoryId, String principalId,
            Optional<String> after, int limit) {
        return listTerminalPage(repositoryId, principalId, ReviewCollection.CLOSED, after, limit);
    }

    @Override
    public Mono<ClosedPullRequestPagePort.Page> listMergedPage(UUID repositoryId, String principalId,
            Optional<String> after, int limit) {
        return listTerminalPage(repositoryId, principalId, ReviewCollection.MERGED, after, limit);
    }

    private Mono<ClosedPullRequestPagePort.Page> listTerminalPage(UUID repositoryId, String principalId,
            ReviewCollection collection, Optional<String> after, int limit) {
        if (limit < 1 || limit > MAX_PAGE_SIZE) throw new IllegalArgumentException("Invalid page size");
        return readWithContentionMapping(() -> {
            try (Connection db = open()) {
                return SqliteViewableReviewPages.terminal(db, repositoryId, principalId, collection, after, limit);
            }
        });
    }

    @Override
    public Mono<ReviewTitlePagePort.Page> searchTitles(UUID repositoryId, String principalId,
            ReviewTitlePagePort.Criteria criteria, Optional<String> after, int limit) {
        if (limit < 1 || limit > MAX_PAGE_SIZE) throw new IllegalArgumentException("Invalid page size");
        return readWithContentionMapping(() -> {
            try (var db = open()) {
                return SqliteViewableReviewPages.search(db, repositoryId, principalId, criteria, after, limit);
            }
        });
    }

    @Override
    public Mono<ReviewActivity.Page> page(UUID repositoryId, String principalId, Optional<ReviewActivity.Key> before) {
        return readWithContentionMapping(() -> {
            try (var db = open()) {
                return SqliteReviewActivity.read(db, repositoryId, principalId, before);
            }
        });
    }

    @Override
    public Mono<BranchReviewPagePort.Page> listBranchPage(UUID repositoryId, String principal,
            BranchReviewPagePort.Source source, Optional<String> after, int limit) {
        if (limit < 1 || limit > MAX_PAGE_SIZE) throw new IllegalArgumentException("Invalid page size");
        return readWithContentionMapping(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                Long createdAt = null;
                if (after.isPresent()) {
                    try (var anchor = connection.prepareStatement(
                            "SELECT pr.created_at " + VIEWABLE_BRANCH_SCOPE + " AND pr.pull_request_id = ?")) {
                        int index = bindBranchScope(anchor, repositoryId, principal, source);
                        anchor.setString(index, after.orElseThrow());
                        try (var row = anchor.executeQuery()) {
                            if (!row.next()) return null;
                            createdAt = row.getLong(1);
                        }
                    }
                }
                String seek = after.isPresent() ? " AND (pr.created_at, pr.pull_request_id) > (?, ?)" : "";
                try (var query = connection.prepareStatement("SELECT pr.pull_request_id, pr.title "
                        + VIEWABLE_BRANCH_SCOPE + " AND pr.status = 'OPEN'" + seek
                        + " ORDER BY pr.created_at, pr.pull_request_id LIMIT ?")) {
                    int index = bindBranchScope(query, repositoryId, principal, source);
                    if (createdAt != null) {
                        query.setLong(index++, createdAt);
                        query.setString(index++, after.orElseThrow());
                    }
                    query.setInt(index, limit + 1);
                    var reviews = new ArrayList<BranchReviewPagePort.Entry>();
                    try (var rows = query.executeQuery()) {
                        while (rows.next()) {
                            if (reviews.size() == limit) {
                                return new BranchReviewPagePort.Page(repositoryId, source, after, reviews, true);
                            }
                            reviews.add(new BranchReviewPagePort.Entry(rows.getString(1), rows.getString(2)));
                        }
                    }
                    return new BranchReviewPagePort.Page(repositoryId, source, after, reviews, false);
                }
            }
        });
    }

    private static int bindBranchScope(PreparedStatement query, UUID id, String principal,
            BranchReviewPagePort.Source source) throws SQLException {
        query.setString(1, principal);
        query.setString(2, id.toString());
        query.setString(3, source.ref());
        query.setString(4, source.tip());
        return 5;
    }

    @Override
    public Mono<CommitReviewPagePort.Page> listCommitPage(UUID repositoryId, String principal,
            String commitId, Optional<String> after, int limit) {
        if (limit < 1 || limit > MAX_PAGE_SIZE) throw new IllegalArgumentException("Invalid page size");
        return readWithContentionMapping(() -> {
            try (Connection db = open()) {
                return SqliteCommitReviewPages.read(db, repositoryId, principal, commitId, after, limit);
            }
        });
    }

    // ---- Close ----

    @Override
    public Mono<PullRequest> close(String repositoryId, String pullRequestId, String principalId) {
        return blocking(() -> closeUnderAdmission(repositoryId, pullRequestId, principalId));
    }

    /** Executes within the catalog admission boundary when composed for development web. */
    public PullRequest closeUnderAdmission(String repositoryId, String pullRequestId, String principalId) throws SQLException {
        try (var connection = open()) {
            return SqliteReviewClosing.close(connection, repositoryId, pullRequestId, principalId);
        } catch (SQLException failure) {
            if (isBusyOrLocked(failure)) throw new ReviewStoreBusy(failure);
            throw failure;
        }
    }

    /** Acceptance/setup boundary for recording close permission. */
    public Mono<Void> setClosePermission(String repositoryId, String pullRequestId,
                                          String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO pull_request_close_permission(
                        repository_id, pull_request_id, principal_id, allowed)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT(repository_id, pull_request_id, principal_id)
                        DO UPDATE SET allowed = excluded.allowed
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                statement.setString(3, principalId);
                statement.setInt(4, allowed ? 1 : 0);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Boolean> mayClose(String repositoryId, String pullRequestId, String principalId) {
        return readWithContentionMapping(() -> {
            try (var connection = open()) {
                return SqliteReviewClosing.available(connection, repositoryId, pullRequestId, principalId);
            }
        });
    }

    @Override
    public Mono<ReviewConversationPort.Page> readConversation(UUID repositoryId, String reviewId, long after) {
        return readWithContentionMapping(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                String repository = repositoryId.toString();
                try (var scope = connection.prepareStatement("""
                        SELECT 1 FROM pull_request WHERE repository_id=? AND pull_request_id=?
                        AND (?=0 OR EXISTS (SELECT 1 FROM pull_request_comment
                            WHERE repository_id=pull_request.repository_id AND pull_request_id=pull_request.pull_request_id
                            AND comment_id=?))
                        """)) {
                    scope.setString(1, repository);
                    scope.setString(2, reviewId);
                    scope.setLong(3, after);
                    scope.setLong(4, after);
                    try (var found = scope.executeQuery()) {
                        if (!found.next()) return null;
                    }
                }
                try (var query = connection.prepareStatement("""
                        SELECT c.comment_id,c.author_id,c.body,c.created_at,a.target,a.base,a.head,a.path,a.side,a.line,r.root_id,
                               CASE WHEN a.comment_id IS NULL AND r.root_id IS NULL THEN NULL
                                    WHEN p.resolved=1 THEN 'RESOLVED' ELSE 'OPEN' END AS thread_status
                        FROM pull_request_comment c LEFT JOIN pull_request_line_anchor a USING(comment_id,repository_id,pull_request_id)
                        LEFT JOIN review_thread_reply r USING(comment_id)
                        LEFT JOIN review_thread_progress p ON p.root_id=coalesce(a.comment_id,r.root_id)
                        WHERE c.repository_id=? AND c.pull_request_id=? AND c.comment_id>?
                        ORDER BY c.comment_id LIMIT ?
                        """)) {
                    query.setString(1, repository);
                    query.setString(2, reviewId);
                    query.setLong(3, after);
                    query.setInt(4, ReviewConversationPort.PAGE_SIZE + 1);
                    var comments = new ArrayList<ReviewConversationPort.Comment>();
                    try (var rows = query.executeQuery()) {
                        while (comments.size() < ReviewConversationPort.PAGE_SIZE && rows.next()) {
                            long root = rows.getLong("root_id");
                            comments.add(SqliteInlineReviewComments.comment(rows, rows.wasNull() ? null : root, rows.getString("thread_status")));
                        }
                        return new ReviewConversationPort.Page(repositoryId, reviewId, after, comments,
                                comments.size() == ReviewConversationPort.PAGE_SIZE && rows.next());
                    }
                }
            }
        });
    }

    // ---- Comment ----

    @Override
    public Mono<Void> addComment(String repositoryId, String pullRequestId,
                                  String authorId, String body) {
        return blocking(() -> append(repositoryId, pullRequestId, authorId, body, null, null, ReviewFiles.FilePage.FIRST, null)).then();
    }

    /** Called inside the bounded Namespace Catalog reservation, which stays held through this commit. */
    public SubmitReviewComment.Receipt submitUnderAdmission(SubmitReviewComment.Command command) throws SQLException {
        return submitUnderAdmission(command, null);
    }

    public ReadReviewRequirements.Snapshot evidenceUnderAdmission(ReviewEvidence.Scope scope, ReviewEvidence.Cursor after,
            ReviewEvidence.CurrentBranches git, ReviewRequirements.Policy policy, ReviewRepositoryContextPort.PolicyMode mode,
            ReviewEvidence.Selection selection) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            var review = evidenceReview(connection, scope);
            var current = git.forReview(review);
            var requirements = SqliteReviewEvidence.requirements(connection, scope, review, current, policy);
            boolean writable = ReviewEvidence.writable(review, hasRepositoryReviewAccess(connection, scope));
            var page = SqliteReviewEvidence.page(connection, scope, current, writable, after, requirements, selection);
            if (selection == ReviewEvidence.Selection.CHECKS) return new ReadReviewRequirements.Snapshot(page, false);
            boolean mayMerge = SqliteReviewEvidence.mayMerge(connection, scope.repository().toString(), scope.actor());
            if (mayMerge && review.status() == PullRequestStatus.OPEN && mode == ReviewRepositoryContextPort.PolicyMode.GOVERNED) {
                page = page.withPendingMerge(SqliteMergePublication.pendingFor(connection, scope.repository().toString(), scope.review(), scope.actor()));
            }
            return new ReadReviewRequirements.Snapshot(page, mayMerge);
        } catch (SQLException error) {
            if (isBusyOrLocked(error)) throw new ReviewStoreBusy(error);
            throw error;
        }
    }

    public ReviewEvidence.Approval approveUnderAdmission(ReviewEvidence.Scope scope, ReviewEvidence.Revision observed,
            ReviewEvidence.CurrentBranches git) throws SQLException {
        recordEvidence(scope, git, (db, current) -> {
            ReviewEvidence.requireApproval(observed, current);
            SqliteReviewEvidence.approve(db, scope.repository().toString(), scope.review(), scope.actor(), observed.asReviewed());
        });
        return new ReviewEvidence.Approval(scope, observed);
    }

    public void reportUnderAdmission(ReviewEvidence.Scope scope, ReviewEvidence.CheckReport report,
            ReviewEvidence.CurrentBranches git) throws SQLException {
        recordEvidence(scope, git, (db, current) -> {
            ReviewEvidence.requireCheck(report, current);
            SqliteReviewEvidence.report(db, scope.repository().toString(), scope.review(), scope.actor(), report);
        });
    }

    @FunctionalInterface
    private interface EvidenceWrite {
        void record(Connection connection, ReviewEvidence.Revision current) throws SQLException;
    }

    private void recordEvidence(ReviewEvidence.Scope scope, ReviewEvidence.CurrentBranches git, EvidenceWrite write) throws SQLException {
        try (var connection = open(); var tx = connection.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            var review = evidenceReview(connection, scope);
            ReviewEvidence.requireWritable(review, hasRepositoryReviewAccess(connection, scope));
            write.record(connection, git.forReview(review));
            tx.execute("COMMIT");
        }
    }

    private static PullRequest evidenceReview(Connection db, ReviewEvidence.Scope scope) throws SQLException {
        try {
            return reviewForComment(db, scope.repository().toString(), scope.review(), scope.actor());
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        }
    }

    private static boolean hasRepositoryReviewAccess(Connection db, ReviewEvidence.Scope scope) throws SQLException {
        return hasRepositoryReviewAccess(db, scope.repository(), scope.actor());
    }

    private static boolean hasRepositoryReviewAccess(Connection db, UUID repository, String actor) throws SQLException {
        try (var query = db.prepareStatement("SELECT 1 FROM pull_request_read_permission WHERE repository_id=? AND principal_id=? AND allowed=1")) {
            query.setString(1, repository.toString());
            query.setString(2, actor);
            try (var row = query.executeQuery()) { return row.next(); }
        }
    }

    @Override
    public FileReviewCandidates.Window readFileCandidates(UUID repository, String actor, String targetRef,
            Optional<String> after, int limit) throws SQLException {
        if (limit < 1 || limit > MAX_PAGE_SIZE) throw new IllegalArgumentException("Invalid file review window size");
        try (var db = open()) {
            db.setAutoCommit(false);
            if (!hasRepositoryReviewAccess(db, repository, actor)) throw new PullRequestReadService.Denied();
            return SqliteFileReviewCandidates.read(db, repository, actor, targetRef, after, limit);
        } catch (SQLException unavailable) {
            if (isBusyOrLocked(unavailable)) throw new ReviewStoreBusy(unavailable);
            throw unavailable;
        }
    }

    public ReviewThreads.Page readThreadUnderAdmission(ReviewThreads.Scope scope, long after) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            var review = reviewForComment(connection, scope.repository().toString(), scope.review(), scope.actor());
            return SqliteReviewThreads.page(connection, scope, review, after);
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        } catch (SQLException error) {
            if (isBusyOrLocked(error)) throw new ReviewStoreBusy(error);
            throw error;
        }
    }

    public ReviewThreads.Result changeThreadUnderAdmission(ReviewThreads.Scope scope, UUID key, ReviewThreads.Command command)
            throws SQLException {
        try (var connection = open(); var transaction = connection.createStatement()) {
            transaction.execute("BEGIN IMMEDIATE");
            var review = reviewForComment(connection, scope.repository().toString(), scope.review(), scope.actor());
            var result = SqliteReviewThreads.change(connection, scope, review, key, command);
            transaction.execute("COMMIT");
            return result;
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        }
    }

    public ReviewFiles.Page readFilesUnderAdmission(UUID repository, String id, String actor, ReviewFiles.FilePage filePage,
            long after, ReviewFiles.Source source) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            var review = reviewForComment(connection, repository.toString(), id, actor);
            return SqliteInlineReviewComments.page(connection, review, source.forReview(review, filePage), after);
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        }
    }

    public ReviewFiles.RecordedPatch readPatchUnderAdmission(UUID repository, String id, String actor, ReviewFiles.Source source) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            return source.patchForReview(reviewForComment(connection, repository.toString(), id, actor));
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        } catch (SQLException error) {
            if (isBusyOrLocked(error)) throw new ReviewStoreBusy(error);
            throw error;
        }
    }

    public ReviewFiles.Located locateCommentUnderAdmission(ReviewThreads.Scope scope, ReviewFiles.Source source) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            var review = reviewForComment(connection, scope.repository().toString(), scope.review(), scope.actor());
            var comment = locateOpening(connection, scope);
            return new ReviewFiles.Located(scope.review(), source.forComment(review, comment), comment);
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        } catch (SQLException error) {
            if (isBusyOrLocked(error)) throw new ReviewStoreBusy(error);
            throw error;
        }
    }

    public ReviewFiles.CurrentLocation locateCurrentCommentUnderAdmission(ReviewThreads.Scope scope, ReviewFiles.Source source,
            ReviewEvidence.CurrentBranches branches) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            var review = reviewForComment(connection, scope.repository().toString(), scope.review(), scope.actor());
            return source.currentForComment(scope, review, locateOpening(connection, scope), branches);
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        } catch (SQLException error) {
            if (isBusyOrLocked(error)) throw new ReviewStoreBusy(error);
            throw error;
        }
    }

    private static ReviewConversationPort.Comment locateOpening(Connection connection, ReviewThreads.Scope scope) throws SQLException {
        try {
            return SqliteReviewThreads.openingAt(connection, scope);
        } catch (PullRequestReadService.NotFound missing) {
            throw new ReviewFiles.InvalidLine();
        }
    }

    public ReviewCommits.Page readCommitsUnderAdmission(UUID repository, String id, String actor,
            ReviewCommits.Position position, ReviewCommits.Source source) throws SQLException {
        try (var connection = open()) {
            connection.setAutoCommit(false);
            var review = reviewForComment(connection, repository.toString(), id, actor);
            return source.forReview(review, position);
        } catch (AddPullRequestCommentPort.Denied denied) {
            throw new PullRequestReadService.Denied();
        } catch (SQLException error) {
            if (isBusyOrLocked(error)) throw new ReviewStoreBusy(error);
            throw error;
        }
    }

    public SubmitReviewComment.Receipt submitUnderAdmission(SubmitReviewComment.Command command, ReviewFiles.Source source) throws SQLException {
        try {
            var stored = append(command.repositoryId().toString(), command.reviewId(), command.principalId(),
                    command.body(), command.key(), command.anchor(), command.filePage(), source);
            return new SubmitReviewComment.Receipt(command.repositoryId(), command.reviewId(), stored.comment(), stored.previousId());
        } catch (AddPullRequestCommentPort.Denied denial) {
            throw new SubmitReviewComment.Denied();
        } catch (AddPullRequestCommentPort.ReviewNotOpen closed) {
            throw new SubmitReviewComment.ReviewNotOpen();
        }
    }

    private record StoredComment(ReviewConversationPort.Comment comment, long previousId) {}

    private StoredComment append(String repository, String reviewId, String author, String body, UUID key,
            ReviewLineAnchor anchor, ReviewFiles.FilePage filePage, ReviewFiles.Source source) throws SQLException {
        try (Connection connection = open(); var transaction = connection.createStatement()) {
            transaction.execute("BEGIN IMMEDIATE");
            var review = reviewForComment(connection, repository, reviewId, author);
            var result = key == null ? null : findSubmission(connection, review, author, key);
            if (result == null) {
                if (!review.acceptsComments()) throw new AddPullRequestCommentPort.ReviewNotOpen();
                if (anchor != null) {
                    if (source == null) throw new ReviewFiles.Unavailable();
                    source.forReview(review, filePage).requireLine(anchor);
                }
                long previous = key == null ? 0 : previousComment(connection, repository, reviewId);
                long time = System.currentTimeMillis();
                try (var insert = connection.prepareStatement("""
                        INSERT INTO pull_request_comment(repository_id,pull_request_id,author_id,body,created_at)
                        VALUES(?,?,?,?,?) RETURNING comment_id
                        """)) {
                    insert.setString(1, repository);
                    insert.setString(2, reviewId);
                    insert.setString(3, author);
                    insert.setString(4, body);
                    insert.setLong(5, time);
                    try (var row = insert.executeQuery()) {
                        if (!row.next()) throw new SQLException("Missing inserted comment");
                        result = new StoredComment(new ReviewConversationPort.Comment(row.getLong(1), author, body,
                                Instant.ofEpochMilli(time), anchor), previous);
                    }
                }
                if (anchor != null) SqliteInlineReviewComments.save(connection, review, result.comment().id(), anchor);
                if (key != null) recordSubmission(connection, review, key, result);
            } else if (!result.comment().body().equals(body) || !java.util.Objects.equals(result.comment().anchor(), anchor)) {
                throw new SubmitReviewComment.KeyConflict();
            }
            transaction.execute("COMMIT");
            return result;
        }
    }

    private static long previousComment(Connection connection, String repo, String reviewId) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT coalesce(max(comment_id),0) FROM pull_request_comment WHERE repository_id=? AND pull_request_id=?
                """)) {
            query.setString(1, repo);
            query.setString(2, reviewId);
            try (var row = query.executeQuery()) { row.next(); return row.getLong(1); }
        }
    }

    private static StoredComment findSubmission(Connection connection, PullRequest review, String author, UUID key)
            throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT c.comment_id,c.author_id,c.body,c.created_at,s.previous_id,a.target,a.base,a.head,a.path,a.side,a.line
                FROM pull_request_comment_submission s
                JOIN pull_request_comment c USING(comment_id, repository_id, pull_request_id, author_id)
                LEFT JOIN pull_request_line_anchor a USING(comment_id,repository_id,pull_request_id)
                WHERE s.repository_id=? AND s.pull_request_id=? AND s.author_id=? AND s.submission_key=?
                """)) {
            query.setString(1, review.repositoryId());
            query.setString(2, review.id().toString());
            query.setString(3, author);
            query.setString(4, key.toString());
            try (var row = query.executeQuery()) {
                if (!row.next()) return null;
                return new StoredComment(SqliteInlineReviewComments.comment(row), row.getLong("previous_id"));
            }
        }
    }

    private static void recordSubmission(Connection connection, PullRequest review, UUID key, StoredComment stored)
            throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO pull_request_comment_submission
                (repository_id,pull_request_id,author_id,submission_key,comment_id,previous_id) VALUES(?,?,?,?,?,?)
                """)) {
            insert.setString(1, review.repositoryId());
            insert.setString(2, review.id().toString());
            insert.setString(3, stored.comment().authorId());
            insert.setString(4, key.toString());
            insert.setLong(5, stored.comment().id());
            insert.setLong(6, stored.previousId());
            insert.executeUpdate();
        }
    }

    private static PullRequest reviewForComment(Connection connection, String repository, String review, String actor)
            throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT pr.* FROM pull_request pr JOIN pull_request_view_permission grant_row
                USING(repository_id,pull_request_id)
                WHERE pr.repository_id=? AND pr.pull_request_id=? AND grant_row.principal_id=? AND grant_row.allowed=1
                """)) {
            query.setString(1, repository);
            query.setString(2, review);
            query.setString(3, actor);
            try (var row = query.executeQuery()) {
                if (!row.next()) throw new AddPullRequestCommentPort.Denied();
                return restoreReview(row);
            }
        }
    }

    static PullRequest restoreReview(ResultSet row) throws SQLException {
        return PullRequest.restore(PullRequestId.fromStored(row.getString("pull_request_id")),
                row.getString("repository_id"), row.getString("source_ref"), row.getString("target_ref"),
                row.getString("source_tip"), row.getString("target_tip"), PullRequestStatus.valueOf(row.getString("status")),
                row.getString("title"), new PullRequestDescription(row.getString("description")),
                Instant.ofEpochMilli(row.getLong("created_at")));
    }

    public boolean assignReviewerUnderAdmission(UUID owner, ReviewEvidence.Scope scope) throws SQLException {
        try (var db = open(); var tx = db.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            requireAssignmentManager(db, new ReviewEvidence.Scope(scope.repository(), scope.review(), owner.toString()));
            boolean changed = setAssignment(db, scope, true);
            tx.execute("COMMIT");
            return changed;
        }
    }

    private static void requireAssignmentManager(Connection db, ReviewEvidence.Scope operator) throws SQLException {
        ReviewEvidence.requireWritable(evidenceReview(db, operator), hasRepositoryReviewAccess(db, operator));
    }

    private static boolean setAssignment(Connection db, ReviewEvidence.Scope scope, boolean assigned) throws SQLException {
        String sql = assigned ? """
                INSERT INTO pull_request_reviewer_assignment(repository_id,pull_request_id,principal_id) VALUES(?,?,?)
                ON CONFLICT(repository_id,pull_request_id,principal_id) DO NOTHING
                """ : "DELETE FROM pull_request_reviewer_assignment WHERE repository_id=? AND pull_request_id=? AND principal_id=?";
        try (var statement = db.prepareStatement(sql)) {
            bindReviewer(statement, scope);
            return statement.executeUpdate() == 1;
        }
    }

    public Mono<Boolean> unassignReviewer(ReviewEvidence.Scope scope) {
        return blocking(() -> {
            try (var db = open()) { return setAssignment(db, scope, false); }
        });
    }

    public <T> T whileManagingReviewers(ReviewEvidence.Scope operator, Reviewers.ReadAccess readers, Reviewers.Work<T> work) throws Exception {
        try (var db = open(); var tx = db.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            requireAssignmentManager(db, operator);
            var assignments = new Reviewers.Assignments() {
                @Override public List<UUID> after(UUID cursor, int limit) throws SQLException {
                    try (var query = db.prepareStatement("""
                            SELECT principal_id FROM pull_request_reviewer_assignment
                            WHERE repository_id=? AND pull_request_id=? AND principal_id>?
                            ORDER BY principal_id LIMIT ?
                            """)) {
                        query.setString(1, operator.repository().toString());
                        query.setString(2, operator.review());
                        query.setString(3, cursor == null ? "" : cursor.toString());
                        query.setInt(4, limit);
                        try (var rows = query.executeQuery()) {
                            var ids = new ArrayList<UUID>();
                            while (rows.next()) ids.add(UUID.fromString(rows.getString(1)));
                            return List.copyOf(ids);
                        }
                    }
                }
                @Override public boolean contains(UUID principal) throws SQLException {
                    try (var query = db.prepareStatement("""
                            SELECT 1 FROM pull_request_reviewer_assignment
                            WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                            """)) {
                        bindReviewer(query, new ReviewEvidence.Scope(operator.repository(), operator.review(), principal.toString()));
                        try (var rows = query.executeQuery()) { return rows.next(); }
                    }
                }
                @Override public void set(UUID principal, boolean assigned) throws SQLException {
                    setAssignment(db, new ReviewEvidence.Scope(operator.repository(), operator.review(), principal.toString()), assigned);
                }
            };
            T value = work.apply(assignments, readers);
            tx.execute("COMMIT");
            return value;
        } catch (SQLException error) {
            if (isBusyOrLocked(error)) throw new ReviewStoreBusy(error);
            throw error;
        }
    }

    /** The catalog reservation surrounds this transaction and the exact assigned review is checked before Git access. */
    public <T> T whileAssigned(ReviewEvidence.Scope scope, AssignedPullRequestReview.Work<T> work) throws Exception {
        try (var db = open(); var tx = db.createStatement()) {
            tx.execute("BEGIN IMMEDIATE");
            PullRequest review;
            try (var query = db.prepareStatement("""
                    SELECT pr.* FROM pull_request pr JOIN pull_request_reviewer_assignment a USING(repository_id,pull_request_id)
                    WHERE pr.repository_id=? AND pr.pull_request_id=? AND a.principal_id=?
                    """)) {
                bindReviewer(query, scope);
                try (var rows = query.executeQuery()) {
                    if (!rows.next()) throw new PullRequestReadService.Denied();
                    review = restoreReview(rows);
                }
            }
            T result = work.apply(review, revision -> SqliteReviewEvidence.approve(db, scope.repository().toString(),
                    scope.review(), scope.actor(), revision));
            tx.execute("COMMIT");
            return result;
        }
    }

    private static void bindReviewer(PreparedStatement statement, ReviewEvidence.Scope scope) throws SQLException {
        statement.setString(1, scope.repository().toString());
        statement.setString(2, scope.review());
        statement.setString(3, scope.actor());
    }

    /** Acceptance-visible comments for a pull request. */
    public Mono<List<String>> findComments(String repositoryId, String pullRequestId) {
        return blocking(() -> {
            List<String> comments = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT body FROM pull_request_comment
                    WHERE repository_id = ? AND pull_request_id = ?
                    ORDER BY comment_id
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        comments.add(result.getString("body"));
                    }
                }
            }
            return List.copyOf(comments);
        });
    }

    /** Acceptance-visible comment author for a pull request. */
    public Mono<List<String>> findCommentAuthors(String repositoryId, String pullRequestId) {
        return blocking(() -> {
            List<String> authors = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT author_id FROM pull_request_comment
                    WHERE repository_id = ? AND pull_request_id = ?
                    ORDER BY comment_id
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        authors.add(result.getString("author_id"));
                    }
                }
            }
            return List.copyOf(authors);
        });
    }

    // ---- View permission ----

    /** Acceptance/setup boundary for recording view permission. */
    public Mono<Void> setViewPermission(String repositoryId, String pullRequestId,
                                          String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO pull_request_view_permission(
                        repository_id, pull_request_id, principal_id, allowed)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT(repository_id, pull_request_id, principal_id)
                        DO UPDATE SET allowed = excluded.allowed
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                statement.setString(3, principalId);
                statement.setInt(4, allowed ? 1 : 0);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Boolean> mayView(String repositoryId, String pullRequestId, String principalId) {
        return readWithContentionMapping(() -> {
            try (Connection connection = open()) {
                return individualView(connection, repositoryId, pullRequestId, principalId);
            }
        });
    }

    static boolean individualView(Connection connection, String repositoryId, String pullRequestId, String principalId)
            throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT allowed FROM pull_request_view_permission
                WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, pullRequestId);
            statement.setString(3, principalId);
            try (var result = statement.executeQuery()) {
                return result.next() && result.getBoolean(1);
            }
        }
    }

    /** Acceptance-visible durable pull request count. */
    public Mono<Integer> count() {
        return blocking(() -> {
            try (Connection connection = open();
                 Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM pull_request")) {
                result.next();
                return result.getInt(1);
            }
        });
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            ensureSchema(statement);
        } catch (SQLException failure) {
            try { connection.close(); } catch (SQLException close) { failure.addSuppressed(close); }
            throw failure;
        }
        return connection;
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(scheduler);
    }

    private <T> Mono<T> readWithContentionMapping(SqlCallable<T> work) {
        return blocking(work).onErrorMap(SqlitePullRequestRepositoryAdapter::isBusyOrLocked, ReviewStoreBusy::new);
    }

    private static boolean isBusyOrLocked(Throwable error) {
        if (!(error instanceof SQLException failure)) return false;
        for (SQLException current = failure; current != null; current = current.getNextException()) {
            int primaryCode = current.getErrorCode() & 0xff;
            if (primaryCode == SQLITE_BUSY || primaryCode == SQLITE_LOCKED) return true;
        }
        return false;
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
