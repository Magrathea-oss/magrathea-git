package works.magrathea.git.code.review.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.code.review.repository.application.AddPullRequestCommentPort;
import works.magrathea.git.code.review.repository.application.ClosePullRequestPort;
import works.magrathea.git.code.review.repository.application.ListOpenPullRequestsPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.OpenPullRequestPort;
import works.magrathea.git.code.review.repository.application.PullRequestState;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalClosePermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;

/**
 * Durable SQLite adapter for pull-request lifecycle operations.
 * Blocking JDBC work is isolated on a bounded scheduler.
 */
public final class SqlitePullRequestRepositoryAdapter implements
        OpenPullRequestPort,
        ResolvePrincipalReadPermissionPort,
        ListOpenPullRequestsPort,
        ClosePullRequestPort,
        ResolvePrincipalClosePermissionPort,
        AddPullRequestCommentPort,
        ResolvePrincipalViewPullRequestPort,
        LoadPullRequestPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqlitePullRequestRepositoryAdapter(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "code-review-pr-lifecycle");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("PRAGMA foreign_keys = ON");
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request (
                            repository_id TEXT NOT NULL,
                            pull_request_id TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            target_ref TEXT NOT NULL,
                            source_tip TEXT NOT NULL,
                            target_tip TEXT NOT NULL,
                            title TEXT NOT NULL DEFAULT '',
                            status TEXT NOT NULL CHECK (status IN ('OPEN', 'CLOSED', 'MERGED')),
                            created_at INTEGER NOT NULL,
                            PRIMARY KEY(repository_id, pull_request_id)
                        )
                        """);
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
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_view_permission (
                            repository_id TEXT NOT NULL,
                            pull_request_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, pull_request_id, principal_id),
                            FOREIGN KEY(repository_id, pull_request_id)
                                REFERENCES pull_request(repository_id, pull_request_id)
                        )
                        """);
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
            }
            return null;
        }).then();
    }

    // ---- Read permission ----

    /** Acceptance/setup boundary for recording read permission. */
    public Mono<Void> setReadPermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO pull_request_read_permission(repository_id, principal_id, allowed)
                    VALUES (?, ?, ?)
                    ON CONFLICT(repository_id, principal_id) DO UPDATE SET allowed = excluded.allowed
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, principalId);
                statement.setInt(3, allowed ? 1 : 0);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Boolean> mayRead(String repositoryId, String principalId) {
        return blocking(() -> {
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
    public Mono<Void> open(String repositoryId, String pullRequestId,
                            String sourceRef, String targetRef,
                            String sourceTip, String targetTip, String title) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO pull_request(
                        repository_id, pull_request_id, source_ref, target_ref,
                        source_tip, target_tip, title, status, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'OPEN', ?)
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                statement.setString(3, sourceRef);
                statement.setString(4, targetRef);
                statement.setString(5, sourceTip);
                statement.setString(6, targetTip);
                statement.setString(7, title);
                statement.setLong(8, System.currentTimeMillis());
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    // ---- Load ----

    @Override
    public Mono<PullRequestState> load(String repositoryId, String pullRequestId) {
        return blocking(() -> {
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
                            result.getString("title"));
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

    // ---- Close ----

    @Override
    public Mono<Void> close(String repositoryId, String pullRequestId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    UPDATE pull_request SET status = 'CLOSED'
                    WHERE repository_id = ? AND pull_request_id = ? AND status = 'OPEN'
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Pull request was not open or unavailable");
                }
            }
            return null;
        }).then();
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
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM pull_request_close_permission
                    WHERE repository_id = ? AND pull_request_id = ? AND principal_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                statement.setString(3, principalId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt("allowed") == 1;
                }
            }
        });
    }

    // ---- Comment ----

    @Override
    public Mono<Void> addComment(String repositoryId, String pullRequestId,
                                  String authorId, String body) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO pull_request_comment(
                        repository_id, pull_request_id, author_id, body, created_at)
                    VALUES (?, ?, ?, ?, ?)
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                statement.setString(3, authorId);
                statement.setString(4, body);
                statement.setLong(5, System.currentTimeMillis());
                statement.executeUpdate();
            }
            return null;
        }).then();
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
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM pull_request_view_permission
                    WHERE repository_id = ? AND pull_request_id = ? AND principal_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                statement.setString(3, principalId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt("allowed") == 1;
                }
            }
        });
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
        }
        return connection;
    }

    private <T> Mono<T> blocking(SqlCallable<T> work) {
        return Mono.fromCallable(work::call).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
