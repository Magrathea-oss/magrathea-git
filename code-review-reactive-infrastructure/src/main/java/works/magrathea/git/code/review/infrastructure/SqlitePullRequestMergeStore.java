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
import works.magrathea.git.code.review.repository.application.CompletePullRequestMergePort;
import works.magrathea.git.code.review.repository.application.LoadCurrentPullRequestMergeStatePort;
import works.magrathea.git.code.review.repository.application.PullRequestMergeAudit;
import works.magrathea.git.code.review.repository.application.PullRequestMergeState;
import works.magrathea.git.code.review.repository.application.ResolveCurrentPullRequestMergeAuthorizationPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/**
 * Durable SQLite adapter for current pull-request merge facts, merge permissions, completion, and audit.
 * Blocking JDBC work is isolated on a bounded scheduler.
 */
public final class SqlitePullRequestMergeStore implements
        LoadCurrentPullRequestMergeStatePort,
        ResolveCurrentPullRequestMergeAuthorizationPort,
        CompletePullRequestMergePort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqlitePullRequestMergeStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "code-review-sqlite");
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
                            merge_strategy TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('OPEN', 'MERGED')),
                            PRIMARY KEY(repository_id, pull_request_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_approval (
                            repository_id TEXT NOT NULL,
                            pull_request_id TEXT NOT NULL,
                            reviewer_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, pull_request_id, reviewer_id),
                            FOREIGN KEY(repository_id, pull_request_id)
                                REFERENCES pull_request(repository_id, pull_request_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_check (
                            repository_id TEXT NOT NULL,
                            pull_request_id TEXT NOT NULL,
                            check_name TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('SUCCESS', 'FAILURE', 'PENDING')),
                            PRIMARY KEY(repository_id, pull_request_id, check_name),
                            FOREIGN KEY(repository_id, pull_request_id)
                                REFERENCES pull_request(repository_id, pull_request_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_audit (
                            audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            pull_request_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            target_ref TEXT NOT NULL,
                            source_tip TEXT NOT NULL,
                            old_target_object_id TEXT NOT NULL,
                            new_target_object_id TEXT NOT NULL,
                            current_approvals INTEGER NOT NULL,
                            merge_strategy TEXT NOT NULL
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_audit_check (
                            audit_id INTEGER NOT NULL,
                            check_name TEXT NOT NULL,
                            PRIMARY KEY(audit_id, check_name),
                            FOREIGN KEY(audit_id) REFERENCES pull_request_merge_audit(audit_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS pull_request_merge_audit_parent (
                            audit_id INTEGER NOT NULL,
                            parent_position INTEGER NOT NULL,
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(audit_id, parent_position),
                            FOREIGN KEY(audit_id) REFERENCES pull_request_merge_audit(audit_id)
                        )
                        """);
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for persisting an actual open pull request. */
    public Mono<Void> createOpenPullRequest(
            String repositoryId,
            String pullRequestId,
            String sourceRef,
            String targetRef,
            String sourceTip,
            String targetTip,
            MergeStrategy strategy) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO pull_request(
                        repository_id, pull_request_id, source_ref, target_ref,
                        source_tip, target_tip, merge_strategy, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, 'OPEN')
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                statement.setString(3, sourceRef);
                statement.setString(4, targetRef);
                statement.setString(5, sourceTip);
                statement.setString(6, targetTip);
                statement.setString(7, strategy.name());
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for a current persisted approval. */
    public Mono<Void> recordApproval(String repositoryId, String pullRequestId, String reviewerId) {
        return executeUpdate("""
                INSERT INTO pull_request_approval(repository_id, pull_request_id, reviewer_id)
                VALUES (?, ?, ?)
                """, repositoryId, pullRequestId, reviewerId);
    }

    /** Acceptance/setup boundary for a current successful required check. */
    public Mono<Void> recordSuccessfulCheck(String repositoryId, String pullRequestId, String checkName) {
        return executeUpdate("""
                INSERT INTO pull_request_check(repository_id, pull_request_id, check_name, status)
                VALUES (?, ?, ?, 'SUCCESS')
                """, repositoryId, pullRequestId, checkName);
    }

    /** Acceptance/setup boundary for current repository merge permission. */
    public Mono<Void> setMergePermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO pull_request_merge_permission(repository_id, principal_id, allowed)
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
    public Mono<PullRequestMergeState> load(String repositoryId, String pullRequestId) {
        return blocking(() -> loadSynchronously(repositoryId, pullRequestId));
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM pull_request_merge_permission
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

    @Override
    public Mono<Void> complete(PullRequestMergeAudit audit) {
        return blocking(() -> {
            completeSynchronously(audit);
            return null;
        }).then();
    }

    /** Acceptance-visible durable audits ordered by insertion. */
    public Mono<List<PullRequestMergeAudit>> findAudits(String repositoryId, String pullRequestId) {
        return blocking(() -> {
            List<PullRequestMergeAudit> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM pull_request_merge_audit
                    WHERE repository_id = ? AND pull_request_id = ? ORDER BY audit_id
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        long auditId = result.getLong("audit_id");
                        audits.add(new PullRequestMergeAudit(
                                result.getString("repository_id"), result.getString("pull_request_id"),
                                result.getString("principal_id"), result.getLong("binding_revision"),
                                result.getString("profile_family"), result.getString("profile_version"),
                                result.getString("semantic_hash"), result.getString("source_ref"),
                                result.getString("target_ref"), result.getString("source_tip"),
                                result.getString("old_target_object_id"),
                                result.getString("new_target_object_id"),
                                result.getInt("current_approvals"), loadChecks(connection, auditId),
                                MergeStrategy.valueOf(result.getString("merge_strategy")),
                                loadParents(connection, auditId)));
                    }
                }
            }
            return List.copyOf(audits);
        });
    }

    private PullRequestMergeState loadSynchronously(String repositoryId, String pullRequestId)
            throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM pull_request WHERE repository_id = ? AND pull_request_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, pullRequestId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        connection.commit();
                        return null;
                    }
                    int approvals = countApprovals(connection, repositoryId, pullRequestId);
                    List<String> checks = successfulChecks(connection, repositoryId, pullRequestId);
                    PullRequestMergeState state = new PullRequestMergeState(
                            result.getString("repository_id"), result.getString("pull_request_id"),
                            result.getString("source_ref"), result.getString("target_ref"),
                            result.getString("source_tip"), result.getString("target_tip"), approvals, checks,
                            MergeStrategy.valueOf(result.getString("merge_strategy")),
                            PullRequestMergeState.Status.valueOf(result.getString("status")));
                    connection.commit();
                    return state;
                }
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private void completeSynchronously(PullRequestMergeAudit audit) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement update = connection.prepareStatement("""
                        UPDATE pull_request SET status = 'MERGED', target_tip = ?
                        WHERE repository_id = ? AND pull_request_id = ? AND status = 'OPEN'
                          AND source_tip = ? AND target_tip = ?
                        """)) {
                    update.setString(1, audit.newTargetObjectId());
                    update.setString(2, audit.repositoryId());
                    update.setString(3, audit.pullRequestId());
                    update.setString(4, audit.sourceTip());
                    update.setString(5, audit.oldTargetObjectId());
                    if (update.executeUpdate() != 1) {
                        throw new SQLException("Current pull request changed before durable completion");
                    }
                }
                long auditId = insertAudit(connection, audit);
                insertAuditChecks(connection, auditId, audit.successfulChecks());
                insertAuditParents(connection, auditId, audit.resultParentObjectIds());
                connection.commit();
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static long insertAudit(Connection connection, PullRequestMergeAudit audit) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO pull_request_merge_audit(
                    repository_id, pull_request_id, principal_id, binding_revision,
                    profile_family, profile_version, semantic_hash, source_ref, target_ref,
                    source_tip, old_target_object_id, new_target_object_id,
                    current_approvals, merge_strategy)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, audit.repositoryId());
            statement.setString(2, audit.pullRequestId());
            statement.setString(3, audit.principalId());
            statement.setLong(4, audit.bindingRevision());
            statement.setString(5, audit.profileFamily());
            statement.setString(6, audit.profileVersion());
            statement.setString(7, audit.semanticHash());
            statement.setString(8, audit.sourceRef());
            statement.setString(9, audit.targetRef());
            statement.setString(10, audit.sourceTip());
            statement.setString(11, audit.oldTargetObjectId());
            statement.setString(12, audit.newTargetObjectId());
            statement.setInt(13, audit.currentApprovals());
            statement.setString(14, audit.strategy().name());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Pull-request merge audit was not inserted");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Pull-request merge audit ID is unavailable");
                }
                return keys.getLong(1);
            }
        }
    }

    private static void insertAuditChecks(Connection connection, long auditId, List<String> checks)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO pull_request_merge_audit_check(audit_id, check_name) VALUES (?, ?)
                """)) {
            for (String check : checks) {
                statement.setLong(1, auditId);
                statement.setString(2, check);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertAuditParents(Connection connection, long auditId, List<String> parents)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO pull_request_merge_audit_parent(audit_id, parent_position, object_id)
                VALUES (?, ?, ?)
                """)) {
            for (int index = 0; index < parents.size(); index++) {
                statement.setLong(1, auditId);
                statement.setInt(2, index);
                statement.setString(3, parents.get(index));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static int countApprovals(Connection connection, String repositoryId, String pullRequestId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*) FROM pull_request_approval
                WHERE repository_id = ? AND pull_request_id = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, pullRequestId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private static List<String> successfulChecks(
            Connection connection, String repositoryId, String pullRequestId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM pull_request_check
                WHERE repository_id = ? AND pull_request_id = ? AND status = 'SUCCESS'
                ORDER BY check_name
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, pullRequestId);
            try (ResultSet result = statement.executeQuery()) {
                List<String> checks = new ArrayList<>();
                while (result.next()) {
                    checks.add(result.getString(1));
                }
                return List.copyOf(checks);
            }
        }
    }

    private static List<String> loadChecks(Connection connection, long auditId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM pull_request_merge_audit_check
                WHERE audit_id = ? ORDER BY check_name
                """)) {
            statement.setLong(1, auditId);
            try (ResultSet result = statement.executeQuery()) {
                List<String> checks = new ArrayList<>();
                while (result.next()) checks.add(result.getString(1));
                return List.copyOf(checks);
            }
        }
    }

    private static List<String> loadParents(Connection connection, long auditId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT object_id FROM pull_request_merge_audit_parent
                WHERE audit_id = ? ORDER BY parent_position
                """)) {
            statement.setLong(1, auditId);
            try (ResultSet result = statement.executeQuery()) {
                List<String> parents = new ArrayList<>();
                while (result.next()) parents.add(result.getString(1));
                return List.copyOf(parents);
            }
        }
    }

    private Mono<Void> executeUpdate(String sql, String first, String second, String third) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, first);
                statement.setString(2, second);
                statement.setString(3, third);
                statement.executeUpdate();
            }
            return null;
        }).then();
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
