package works.magrathea.git.governance.infrastructure;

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
import works.magrathea.git.governance.repository.application.CompleteFeatureFinishPort;
import works.magrathea.git.governance.repository.application.FeatureFinishAudit;
import works.magrathea.git.governance.repository.application.FeatureFinishState;
import works.magrathea.git.governance.repository.application.LoadCurrentFeatureFinishStatePort;
import works.magrathea.git.governance.repository.application.ResolveCurrentFeatureFinishAuthorizationPort;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/**
 * Durable SQLite adapter for feature origin, governing-review preconditions, current authorization,
 * lifecycle completion, and exact accepted-mutation audit. JDBC runs on a bounded scheduler.
 */
public final class SqliteFeatureFinishStore implements
        LoadCurrentFeatureFinishStatePort,
        ResolveCurrentFeatureFinishAuthorizationPort,
        CompleteFeatureFinishPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteFeatureFinishStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "governance-lifecycle-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS feature_lifecycle (
                            repository_id TEXT NOT NULL,
                            governing_pull_request_id TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            source_tip TEXT NOT NULL,
                            recorded_origin_ref TEXT NOT NULL,
                            recorded_origin_tip TEXT NOT NULL,
                            target_ref TEXT NOT NULL,
                            target_tip TEXT NOT NULL,
                            merge_strategy TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'FINISHED')),
                            PRIMARY KEY(repository_id, source_ref)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS feature_finish_approval (
                            repository_id TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            reviewer_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, source_ref, reviewer_id),
                            FOREIGN KEY(repository_id, source_ref)
                                REFERENCES feature_lifecycle(repository_id, source_ref)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS feature_finish_check (
                            repository_id TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            check_name TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('SUCCESS', 'FAILURE', 'PENDING')),
                            PRIMARY KEY(repository_id, source_ref, check_name),
                            FOREIGN KEY(repository_id, source_ref)
                                REFERENCES feature_lifecycle(repository_id, source_ref)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS feature_finish_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS feature_finish_audit (
                            audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            governing_pull_request_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            source_tip TEXT NOT NULL,
                            recorded_origin_ref TEXT NOT NULL,
                            recorded_origin_tip TEXT NOT NULL,
                            target_ref TEXT NOT NULL,
                            old_target_object_id TEXT NOT NULL,
                            new_target_object_id TEXT NOT NULL,
                            current_approvals INTEGER NOT NULL,
                            merge_strategy TEXT NOT NULL,
                            source_disposition TEXT NOT NULL
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS feature_finish_audit_check (
                            audit_id INTEGER NOT NULL,
                            check_name TEXT NOT NULL,
                            PRIMARY KEY(audit_id, check_name),
                            FOREIGN KEY(audit_id) REFERENCES feature_finish_audit(audit_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS feature_finish_audit_parent (
                            audit_id INTEGER NOT NULL,
                            parent_position INTEGER NOT NULL,
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(audit_id, parent_position),
                            FOREIGN KEY(audit_id) REFERENCES feature_finish_audit(audit_id)
                        )
                        """);
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for durable feature-start and governing pull-request facts. */
    public Mono<Void> createActiveFeature(
            String repositoryId,
            String governingPullRequestId,
            String sourceRef,
            String sourceTip,
            String recordedOriginRef,
            String recordedOriginTip,
            String targetRef,
            String targetTip,
            MergeStrategy strategy) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO feature_lifecycle(
                        repository_id, governing_pull_request_id, source_ref, source_tip,
                        recorded_origin_ref, recorded_origin_tip, target_ref, target_tip,
                        merge_strategy, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE')
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, governingPullRequestId);
                statement.setString(3, sourceRef);
                statement.setString(4, sourceTip);
                statement.setString(5, recordedOriginRef);
                statement.setString(6, recordedOriginTip);
                statement.setString(7, targetRef);
                statement.setString(8, targetTip);
                statement.setString(9, strategy.name());
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for a current governing-review approval. */
    public Mono<Void> recordApproval(String repositoryId, String sourceRef, String reviewerId) {
        return executeUpdate("""
                INSERT INTO feature_finish_approval(repository_id, source_ref, reviewer_id)
                VALUES (?, ?, ?)
                """, repositoryId, sourceRef, reviewerId);
    }

    /** Acceptance/setup boundary for a current successful lifecycle precondition. */
    public Mono<Void> recordSuccessfulCheck(String repositoryId, String sourceRef, String checkName) {
        return executeUpdate("""
                INSERT INTO feature_finish_check(repository_id, source_ref, check_name, status)
                VALUES (?, ?, ?, 'SUCCESS')
                """, repositoryId, sourceRef, checkName);
    }

    /** Acceptance/setup boundary for current typed-lifecycle permission. */
    public Mono<Void> setFinishPermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO feature_finish_permission(repository_id, principal_id, allowed)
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
    public Mono<FeatureFinishState> load(String repositoryId, String sourceRef) {
        return blocking(() -> loadSynchronously(repositoryId, sourceRef));
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM feature_finish_permission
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
    public Mono<Void> complete(FeatureFinishAudit audit) {
        return blocking(() -> {
            completeSynchronously(audit);
            return null;
        }).then();
    }

    /** Acceptance-visible durable accepted-transition audits ordered by insertion. */
    public Mono<List<FeatureFinishAudit>> findAudits(String repositoryId, String sourceRef) {
        return blocking(() -> {
            List<FeatureFinishAudit> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM feature_finish_audit
                    WHERE repository_id = ? AND source_ref = ? ORDER BY audit_id
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, sourceRef);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        long auditId = result.getLong("audit_id");
                        audits.add(new FeatureFinishAudit(
                                result.getString("repository_id"),
                                result.getString("governing_pull_request_id"),
                                result.getString("principal_id"), result.getString("operation"),
                                result.getLong("binding_revision"), result.getString("profile_family"),
                                result.getString("profile_version"), result.getString("semantic_hash"),
                                result.getString("source_ref"), result.getString("source_tip"),
                                result.getString("recorded_origin_ref"),
                                result.getString("recorded_origin_tip"), result.getString("target_ref"),
                                result.getString("old_target_object_id"),
                                result.getString("new_target_object_id"),
                                result.getInt("current_approvals"), loadChecks(connection, auditId),
                                MergeStrategy.valueOf(result.getString("merge_strategy")),
                                SourceDisposition.valueOf(result.getString("source_disposition")),
                                loadParents(connection, auditId)));
                    }
                }
            }
            return List.copyOf(audits);
        });
    }

    private FeatureFinishState loadSynchronously(String repositoryId, String sourceRef)
            throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM feature_lifecycle WHERE repository_id = ? AND source_ref = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, sourceRef);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        connection.commit();
                        return null;
                    }
                    FeatureFinishState state = new FeatureFinishState(
                            result.getString("repository_id"),
                            result.getString("governing_pull_request_id"), result.getString("source_ref"),
                            result.getString("source_tip"), result.getString("recorded_origin_ref"),
                            result.getString("recorded_origin_tip"), result.getString("target_ref"),
                            result.getString("target_tip"),
                            countApprovals(connection, repositoryId, sourceRef),
                            successfulChecks(connection, repositoryId, sourceRef),
                            MergeStrategy.valueOf(result.getString("merge_strategy")),
                            FeatureFinishState.Status.valueOf(result.getString("status")));
                    connection.commit();
                    return state;
                }
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private void completeSynchronously(FeatureFinishAudit audit) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement update = connection.prepareStatement("""
                        UPDATE feature_lifecycle SET status = 'FINISHED', target_tip = ?
                        WHERE repository_id = ? AND source_ref = ? AND status = 'ACTIVE'
                          AND source_tip = ? AND target_tip = ?
                        """)) {
                    update.setString(1, audit.newTargetObjectId());
                    update.setString(2, audit.repositoryId());
                    update.setString(3, audit.sourceRef());
                    update.setString(4, audit.sourceTip());
                    update.setString(5, audit.oldTargetObjectId());
                    if (update.executeUpdate() != 1) {
                        throw new SQLException("Current feature lifecycle changed before durable completion");
                    }
                }
                long auditId = insertAudit(connection, audit);
                insertChecks(connection, auditId, audit.successfulChecks());
                insertParents(connection, auditId, audit.resultParentObjectIds());
                connection.commit();
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static long insertAudit(Connection connection, FeatureFinishAudit audit)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO feature_finish_audit(
                    repository_id, governing_pull_request_id, principal_id, operation,
                    binding_revision, profile_family, profile_version, semantic_hash,
                    source_ref, source_tip, recorded_origin_ref, recorded_origin_tip,
                    target_ref, old_target_object_id, new_target_object_id, current_approvals,
                    merge_strategy, source_disposition)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, audit.repositoryId());
            statement.setString(2, audit.governingPullRequestId());
            statement.setString(3, audit.principalId());
            statement.setString(4, audit.operation());
            statement.setLong(5, audit.bindingRevision());
            statement.setString(6, audit.profileFamily());
            statement.setString(7, audit.profileVersion());
            statement.setString(8, audit.semanticHash());
            statement.setString(9, audit.sourceRef());
            statement.setString(10, audit.sourceTip());
            statement.setString(11, audit.recordedOriginRef());
            statement.setString(12, audit.recordedOriginTip());
            statement.setString(13, audit.targetRef());
            statement.setString(14, audit.oldTargetObjectId());
            statement.setString(15, audit.newTargetObjectId());
            statement.setInt(16, audit.currentApprovals());
            statement.setString(17, audit.strategy().name());
            statement.setString(18, audit.sourceDisposition().name());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Feature-finish audit was not inserted");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Feature-finish audit ID is unavailable");
                return keys.getLong(1);
            }
        }
    }

    private static int countApprovals(
            Connection connection, String repositoryId, String sourceRef) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*) FROM feature_finish_approval
                WHERE repository_id = ? AND source_ref = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, sourceRef);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private static List<String> successfulChecks(
            Connection connection, String repositoryId, String sourceRef) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM feature_finish_check
                WHERE repository_id = ? AND source_ref = ? AND status = 'SUCCESS'
                ORDER BY check_name
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, sourceRef);
            try (ResultSet result = statement.executeQuery()) {
                List<String> checks = new ArrayList<>();
                while (result.next()) checks.add(result.getString(1));
                return List.copyOf(checks);
            }
        }
    }

    private static void insertChecks(Connection connection, long auditId, List<String> checks)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO feature_finish_audit_check(audit_id, check_name) VALUES (?, ?)
                """)) {
            for (String check : checks) {
                statement.setLong(1, auditId);
                statement.setString(2, check);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertParents(Connection connection, long auditId, List<String> parents)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO feature_finish_audit_parent(audit_id, parent_position, object_id)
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

    private static List<String> loadChecks(Connection connection, long auditId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM feature_finish_audit_check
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
                SELECT object_id FROM feature_finish_audit_parent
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
