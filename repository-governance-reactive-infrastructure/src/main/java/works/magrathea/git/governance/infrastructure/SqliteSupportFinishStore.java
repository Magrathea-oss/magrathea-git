package works.magrathea.git.governance.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.BeginSupportFinishPort;
import works.magrathea.git.governance.repository.application.CompleteSupportFinishPort;
import works.magrathea.git.governance.repository.application.LoadCurrentSupportFinishStatePort;
import works.magrathea.git.governance.repository.application.LoadSupportFinishCompletionPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentSupportFinishAuthorizationPort;
import works.magrathea.git.governance.repository.application.SupportFinishAudit;
import works.magrathea.git.governance.repository.application.SupportFinishCompletion;
import works.magrathea.git.governance.repository.application.SupportFinishIntent;
import works.magrathea.git.governance.repository.application.SupportFinishState;

/**
 * Durable SQLite adapter for support lifecycle state, current authorization, lifecycle journal
 * (intent/completion), and exact accepted-mutation audit. JDBC runs on a bounded scheduler.
 */
public final class SqliteSupportFinishStore implements
        LoadCurrentSupportFinishStatePort,
        ResolveCurrentSupportFinishAuthorizationPort,
        BeginSupportFinishPort,
        CompleteSupportFinishPort,
        LoadSupportFinishCompletionPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteSupportFinishStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "governance-support-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_lifecycle (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            support_ref TEXT NOT NULL,
                            support_tip TEXT NOT NULL,
                            recorded_origin_ref TEXT NOT NULL,
                            recorded_origin_object_id TEXT NOT NULL,
                            maintenance_ref TEXT NOT NULL,
                            maintenance_tip TEXT NOT NULL,
                            recorded_tag_ref TEXT NOT NULL,
                            recorded_tag_object_id TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('ACTIVE')),
                            PRIMARY KEY(repository_id, instance)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_finish_approval (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            reviewer_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, instance, reviewer_id),
                            FOREIGN KEY(repository_id, instance)
                                REFERENCES support_lifecycle(repository_id, instance)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_finish_check (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            check_name TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('SUCCESS', 'FAILURE', 'PENDING')),
                            PRIMARY KEY(repository_id, instance, check_name),
                            FOREIGN KEY(repository_id, instance)
                                REFERENCES support_lifecycle(repository_id, instance)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_finish_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_finish_intent (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            support_ref TEXT NOT NULL,
                            expected_support_tip TEXT NOT NULL,
                            maintenance_ref TEXT NOT NULL,
                            expected_maintenance_tip TEXT NOT NULL,
                            recorded_origin_ref TEXT NOT NULL,
                            recorded_origin_object_id TEXT NOT NULL,
                            expected_tag_ref TEXT NOT NULL,
                            approvals INTEGER NOT NULL,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')),
                            PRIMARY KEY(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_finish_completion (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            support_ref TEXT NOT NULL,
                            support_old_object_id TEXT NOT NULL,
                            support_new_object_id TEXT NOT NULL,
                            tag_ref TEXT NOT NULL,
                            tag_object_id TEXT NOT NULL,
                            tag_target_object_id TEXT NOT NULL,
                            maintenance_ref TEXT NOT NULL,
                            maintenance_deletion_object_id TEXT NOT NULL,
                            source_deleted INTEGER NOT NULL,
                            atomic_ref_update INTEGER NOT NULL,
                            conforms_to_same_profile INTEGER NOT NULL,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')),
                            PRIMARY KEY(repository_id, idempotency_key),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES support_finish_intent(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_finish_audit (
                            audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            support_ref TEXT NOT NULL,
                            support_tip TEXT NOT NULL,
                            maintenance_ref TEXT NOT NULL,
                            maintenance_tip TEXT NOT NULL,
                            recorded_origin_ref TEXT NOT NULL,
                            recorded_origin_object_id TEXT NOT NULL,
                            support_result_object_id TEXT NOT NULL,
                            tag_ref TEXT NOT NULL,
                            tag_object_id TEXT NOT NULL,
                            tag_target_object_id TEXT NOT NULL,
                            maintenance_deletion_object_id TEXT NOT NULL,
                            current_approvals INTEGER NOT NULL
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS support_finish_audit_check (
                            audit_id INTEGER NOT NULL,
                            check_name TEXT NOT NULL,
                            PRIMARY KEY(audit_id, check_name),
                            FOREIGN KEY(audit_id) REFERENCES support_finish_audit(audit_id)
                        )
                        """);
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for durable support lifecycle facts. */
    public Mono<Void> createActiveSupportLifecycle(
            String repositoryId,
            String instance,
            String supportRef,
            String supportTip,
            String recordedOriginRef,
            String recordedOriginObjectId,
            String maintenanceRef,
            String maintenanceTip,
            String recordedTagRef,
            String recordedTagObjectId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO support_lifecycle(
                        repository_id, instance, support_ref, support_tip,
                        recorded_origin_ref, recorded_origin_object_id,
                        maintenance_ref, maintenance_tip,
                        recorded_tag_ref, recorded_tag_object_id, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE')
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, instance);
                statement.setString(3, supportRef);
                statement.setString(4, supportTip);
                statement.setString(5, recordedOriginRef);
                statement.setString(6, recordedOriginObjectId);
                statement.setString(7, maintenanceRef);
                statement.setString(8, maintenanceTip);
                statement.setString(9, recordedTagRef);
                statement.setString(10, recordedTagObjectId);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for a current governing-review approval. */
    public Mono<Void> recordApproval(String repositoryId, String instance, String reviewerId) {
        return executeUpdate("""
                INSERT INTO support_finish_approval(repository_id, instance, reviewer_id)
                VALUES (?, ?, ?)
                """, repositoryId, instance, reviewerId);
    }

    /** Acceptance/setup boundary for a current successful lifecycle precondition. */
    public Mono<Void> recordSuccessfulCheck(String repositoryId, String instance, String checkName) {
        return executeUpdate("""
                INSERT INTO support_finish_check(repository_id, instance, check_name, status)
                VALUES (?, ?, ?, 'SUCCESS')
                """, repositoryId, instance, checkName);
    }

    /** Acceptance/setup boundary for current typed-lifecycle permission. */
    public Mono<Void> setFinishPermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO support_finish_permission(repository_id, principal_id, allowed)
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
    public Mono<SupportFinishState> load(String repositoryId, String instance) {
        return blocking(() -> loadSynchronously(repositoryId, instance));
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM support_finish_permission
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
    public Mono<BeginSupportFinishPort.Result> begin(SupportFinishIntent intent) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    // Check for existing intent with same key
                    try (PreparedStatement check = connection.prepareStatement("""
                            SELECT request_fingerprint FROM support_finish_intent
                            WHERE repository_id = ? AND idempotency_key = ?
                            """)) {
                        check.setString(1, intent.repositoryId());
                        check.setString(2, intent.idempotencyKey());
                        try (ResultSet existing = check.executeQuery()) {
                            if (existing.next()) {
                                String existingFingerprint = existing.getString("request_fingerprint");
                                if (!existingFingerprint.equals(intent.requestFingerprint())) {
                                    throw new IllegalStateException(
                                            "Fingerprint conflict — same key with different facts: RECOVERY_REQUIRED");
                                }
                                // Replay — load existing completion
                                SupportFinishCompletion completion = loadCompletionSynchronously(
                                        connection, intent.repositoryId(), intent.idempotencyKey());
                                if (completion == null) {
                                    throw new IllegalStateException(
                                            "Existing intent without completion — RECOVERY_REQUIRED");
                                }
                                connection.commit();
                                return new BeginSupportFinishPort.Replay(completion);
                            }
                        }
                    }
                    // Insert new intent
                    try (PreparedStatement insert = connection.prepareStatement("""
                            INSERT INTO support_finish_intent(
                                repository_id, idempotency_key, request_fingerprint, principal_id,
                                instance, binding_revision, profile_family, profile_version,
                                semantic_hash, support_ref, expected_support_tip, maintenance_ref,
                                expected_maintenance_tip, recorded_origin_ref,
                                recorded_origin_object_id, expected_tag_ref, approvals)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)) {
                        insert.setString(1, intent.repositoryId());
                        insert.setString(2, intent.idempotencyKey());
                        insert.setString(3, intent.requestFingerprint());
                        insert.setString(4, intent.principalId());
                        insert.setString(5, intent.instance());
                        insert.setLong(6, intent.bindingRevision());
                        insert.setString(7, intent.profileFamily());
                        insert.setString(8, intent.profileVersion());
                        insert.setString(9, intent.semanticHash());
                        insert.setString(10, intent.supportRef());
                        insert.setString(11, intent.expectedSupportTip());
                        insert.setString(12, intent.maintenanceRef());
                        insert.setString(13, intent.expectedMaintenanceTip());
                        insert.setString(14, intent.recordedOriginRef());
                        insert.setString(15, intent.recordedOriginObjectId());
                        insert.setString(16, intent.expectedTagRef());
                        insert.setInt(17, intent.approvals());
                        insert.executeUpdate();
                    }
                    connection.commit();
                    return new BeginSupportFinishPort.Started(intent);
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<Void> complete(SupportFinishIntent intent, SupportFinishCompletion completion) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement insert = connection.prepareStatement("""
                            INSERT INTO support_finish_completion(
                                repository_id, idempotency_key, request_fingerprint,
                                support_ref, support_old_object_id, support_new_object_id,
                                tag_ref, tag_object_id, tag_target_object_id,
                                maintenance_ref, maintenance_deletion_object_id,
                                source_deleted, atomic_ref_update, conforms_to_same_profile)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)) {
                        insert.setString(1, completion.repositoryId());
                        insert.setString(2, completion.idempotencyKey());
                        insert.setString(3, completion.requestFingerprint());
                        insert.setString(4, completion.supportRef());
                        insert.setString(5, completion.supportOldObjectId());
                        insert.setString(6, completion.supportNewObjectId());
                        insert.setString(7, completion.tagRef());
                        insert.setString(8, completion.tagObjectId());
                        insert.setString(9, completion.tagTargetObjectId());
                        insert.setString(10, completion.maintenanceRef());
                        insert.setString(11, completion.maintenanceDeletionObjectId());
                        insert.setInt(12, completion.sourceDeleted() ? 1 : 0);
                        insert.setInt(13, completion.atomicRefUpdate() ? 1 : 0);
                        insert.setInt(14, completion.conformsToSameCompiledProfile() ? 1 : 0);
                        insert.executeUpdate();
                    }
                    connection.commit();
                    return null;
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        }).then();
    }

    @Override
    public Mono<SupportFinishCompletion> find(String repositoryId, String idempotencyKey,
            String requestFingerprint) {
        return blocking(() -> {
            try (Connection connection = open()) {
                // Verify fingerprint matches
                try (PreparedStatement check = connection.prepareStatement("""
                        SELECT request_fingerprint FROM support_finish_intent
                        WHERE repository_id = ? AND idempotency_key = ?
                        """)) {
                    check.setString(1, repositoryId);
                    check.setString(2, idempotencyKey);
                    try (ResultSet existing = check.executeQuery()) {
                        if (!existing.next()) return null;
                        String existingFingerprint = existing.getString("request_fingerprint");
                        if (!existingFingerprint.equals(requestFingerprint)) {
                            return null; // fingerprint mismatch → not a replay
                        }
                    }
                }
                return loadCompletionSynchronously(connection, repositoryId, idempotencyKey);
            }
        });
    }

    /** Acceptance-visible durable accepted-transition audits ordered by insertion. */
    public Mono<List<SupportFinishAudit>> findAudits(String repositoryId, String instance) {
        return blocking(() -> {
            List<SupportFinishAudit> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM support_finish_audit
                    WHERE repository_id = ? AND instance = ? ORDER BY audit_id
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, instance);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        long auditId = result.getLong("audit_id");
                        audits.add(new SupportFinishAudit(
                                result.getString("repository_id"),
                                result.getString("instance"),
                                result.getString("principal_id"),
                                result.getString("operation"),
                                result.getLong("binding_revision"),
                                result.getString("profile_family"),
                                result.getString("profile_version"),
                                result.getString("semantic_hash"),
                                result.getString("support_ref"),
                                result.getString("support_tip"),
                                result.getString("maintenance_ref"),
                                result.getString("maintenance_tip"),
                                result.getString("recorded_origin_ref"),
                                result.getString("recorded_origin_object_id"),
                                result.getString("support_result_object_id"),
                                result.getString("tag_ref"),
                                result.getString("tag_object_id"),
                                result.getString("tag_target_object_id"),
                                result.getString("maintenance_deletion_object_id"),
                                result.getInt("current_approvals"),
                                loadChecks(connection, auditId)));
                    }
                }
            }
            return List.copyOf(audits);
        });
    }

    private SupportFinishState loadSynchronously(String repositoryId, String instance)
            throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM support_lifecycle WHERE repository_id = ? AND instance = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, instance);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        connection.commit();
                        return null;
                    }
                    SupportFinishState state = new SupportFinishState(
                            result.getString("repository_id"),
                            result.getString("instance"),
                            result.getString("support_ref"),
                            result.getString("support_tip"),
                            result.getString("recorded_origin_ref"),
                            result.getString("recorded_origin_object_id"),
                            result.getString("maintenance_ref"),
                            result.getString("maintenance_tip"),
                            result.getString("recorded_tag_ref"),
                            result.getString("recorded_tag_object_id"),
                            countApprovals(connection, repositoryId, instance),
                            successfulChecks(connection, repositoryId, instance),
                            SupportFinishState.Status.valueOf(result.getString("status")),
                            Optional.empty());
                    connection.commit();
                    return state;
                }
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private SupportFinishCompletion loadCompletionSynchronously(
            Connection connection, String repositoryId, String idempotencyKey) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM support_finish_completion
                WHERE repository_id = ? AND idempotency_key = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, idempotencyKey);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new SupportFinishCompletion(
                        result.getString("repository_id"),
                        result.getString("idempotency_key"),
                        result.getString("request_fingerprint"),
                        result.getString("support_ref"),
                        result.getString("support_old_object_id"),
                        result.getString("support_new_object_id"),
                        List.of(), // supportParents loaded separately
                        result.getString("tag_ref"),
                        result.getString("tag_object_id"),
                        result.getString("tag_target_object_id"),
                        result.getString("maintenance_ref"),
                        result.getString("maintenance_deletion_object_id"),
                        result.getInt("source_deleted") == 1,
                        result.getInt("atomic_ref_update") == 1,
                        result.getInt("conforms_to_same_profile") == 1,
                        List.of());
            }
        }
    }

    public Mono<Void> completeAudit(SupportFinishAudit audit) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    long auditId = insertAudit(connection, audit);
                    insertChecks(connection, auditId, audit.successfulChecks());
                    connection.commit();
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
            return null;
        }).then();
    }

    private static long insertAudit(Connection connection, SupportFinishAudit audit)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO support_finish_audit(
                    repository_id, instance, principal_id, operation,
                    binding_revision, profile_family, profile_version, semantic_hash,
                    support_ref, support_tip, maintenance_ref, maintenance_tip,
                    recorded_origin_ref, recorded_origin_object_id,
                    support_result_object_id, tag_ref, tag_object_id,
                    tag_target_object_id, maintenance_deletion_object_id, current_approvals)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, audit.repositoryId());
            statement.setString(2, audit.instance());
            statement.setString(3, audit.principalId());
            statement.setString(4, audit.operation());
            statement.setLong(5, audit.bindingRevision());
            statement.setString(6, audit.profileFamily());
            statement.setString(7, audit.profileVersion());
            statement.setString(8, audit.semanticHash());
            statement.setString(9, audit.supportRef());
            statement.setString(10, audit.supportTip());
            statement.setString(11, audit.maintenanceRef());
            statement.setString(12, audit.maintenanceTip());
            statement.setString(13, audit.recordedOriginRef());
            statement.setString(14, audit.recordedOriginObjectId());
            statement.setString(15, audit.supportResultObjectId());
            statement.setString(16, audit.tagRef());
            statement.setString(17, audit.tagObjectId());
            statement.setString(18, audit.tagTargetObjectId());
            statement.setString(19, audit.maintenanceDeletionObjectId());
            statement.setInt(20, audit.currentApprovals());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Support-finish audit was not inserted");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Support-finish audit ID is unavailable");
                return keys.getLong(1);
            }
        }
    }

    private static int countApprovals(
            Connection connection, String repositoryId, String instance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*) FROM support_finish_approval
                WHERE repository_id = ? AND instance = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, instance);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getInt(1);
            }
        }
    }

    private static List<String> successfulChecks(
            Connection connection, String repositoryId, String instance) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM support_finish_check
                WHERE repository_id = ? AND instance = ? AND status = 'SUCCESS'
                ORDER BY check_name
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, instance);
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
                INSERT INTO support_finish_audit_check(audit_id, check_name) VALUES (?, ?)
                """)) {
            for (String check : checks) {
                statement.setLong(1, auditId);
                statement.setString(2, check);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static List<String> loadChecks(Connection connection, long auditId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM support_finish_audit_check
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
            statement.executeUpdate("PRAGMA journal_mode = WAL");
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
