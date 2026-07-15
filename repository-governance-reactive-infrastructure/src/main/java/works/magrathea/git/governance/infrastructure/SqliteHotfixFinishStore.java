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
import works.magrathea.git.governance.repository.application.BeginHotfixFinishPort;
import works.magrathea.git.governance.repository.application.CompleteHotfixFinishPort;
import works.magrathea.git.governance.repository.application.HotfixFinishCompletion;
import works.magrathea.git.governance.repository.application.HotfixFinishIntent;
import works.magrathea.git.governance.repository.application.HotfixFinishState;
import works.magrathea.git.governance.repository.application.LoadCurrentHotfixFinishStatePort;
import works.magrathea.git.governance.repository.application.LoadHotfixFinishCompletionPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentHotfixFinishAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveStableHotfixRepositoryIdentityPort;

/** Durable SQLite hotfix lifecycle and intent/completion journal on a bounded scheduler. */
public final class SqliteHotfixFinishStore implements
        ResolveStableHotfixRepositoryIdentityPort,
        LoadCurrentHotfixFinishStatePort,
        ResolveCurrentHotfixFinishAuthorizationPort,
        LoadHotfixFinishCompletionPort,
        BeginHotfixFinishPort,
        CompleteHotfixFinishPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteHotfixFinishStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "governance-hotfix-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_repository_identity (
                            repository_locator TEXT PRIMARY KEY,
                            repository_id TEXT NOT NULL UNIQUE)
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_lifecycle (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            source_object_id TEXT NOT NULL,
                            origin_ref TEXT NOT NULL,
                            origin_object_id TEXT NOT NULL,
                            lifecycle_snapshot_id TEXT NOT NULL,
                            declared_active_release_ref TEXT,
                            expected_active_release_object_id TEXT,
                            status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'FINISHED')),
                            PRIMARY KEY(repository_id, instance))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_active_release (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            ref_name TEXT NOT NULL,
                            PRIMARY KEY(repository_id, instance, ref_name),
                            FOREIGN KEY(repository_id, instance)
                                REFERENCES hotfix_lifecycle(repository_id, instance))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_finish_approval (
                            repository_id TEXT NOT NULL, instance TEXT NOT NULL, reviewer_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, instance, reviewer_id))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_finish_check (
                            repository_id TEXT NOT NULL, instance TEXT NOT NULL, check_name TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('SUCCESS', 'FAILURE', 'PENDING')),
                            PRIMARY KEY(repository_id, instance, check_name))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_finish_permission (
                            repository_id TEXT NOT NULL, principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_finish_journal (
                            repository_id TEXT NOT NULL, idempotency_key TEXT NOT NULL,
                            operation_fingerprint TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('INTENT', 'COMPLETED')),
                            principal_id TEXT NOT NULL, instance TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL, profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL, semantic_hash TEXT NOT NULL,
                            lifecycle_snapshot_id TEXT NOT NULL,
                            source_ref TEXT NOT NULL, source_object_id TEXT NOT NULL,
                            origin_ref TEXT NOT NULL, origin_object_id TEXT NOT NULL,
                            approvals INTEGER NOT NULL, selected_reintegration_ref TEXT NOT NULL,
                            main_old_object_id TEXT NOT NULL, reintegration_old_object_id TEXT NOT NULL,
                            tag_ref TEXT NOT NULL, main_new_object_id TEXT,
                            reintegration_new_object_id TEXT, tag_object_id TEXT,
                            tag_target_object_id TEXT, source_deleted INTEGER,
                            atomic_ref_update INTEGER, same_profile INTEGER,
                            git_execution_count INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY(repository_id, idempotency_key))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_finish_intent_check (
                            repository_id TEXT NOT NULL, idempotency_key TEXT NOT NULL,
                            check_name TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, check_name))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_finish_parent (
                            repository_id TEXT NOT NULL, idempotency_key TEXT NOT NULL,
                            integration TEXT NOT NULL CHECK (integration IN ('MAIN', 'REINTEGRATION')),
                            parent_position INTEGER NOT NULL, object_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, integration, parent_position))
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS hotfix_finish_explanation (
                            repository_id TEXT NOT NULL, idempotency_key TEXT NOT NULL, fact TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, fact))
                        """);
            }
            return null;
        }).then();
    }

    public Mono<Void> registerRepositoryIdentity(String locator, String repositoryId) {
        return update("INSERT INTO hotfix_repository_identity(repository_locator, repository_id) VALUES (?, ?)",
                locator, repositoryId);
    }

    public Mono<Void> createActiveHotfix(
            String repositoryId, String instance, String sourceRef, String sourceObjectId,
            String originRef, String originObjectId, String snapshotId,
            Optional<String> declaredActiveReleaseRef, List<String> activeReleaseRefs,
            Optional<String> expectedActiveReleaseObjectId) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try (PreparedStatement lifecycle = connection.prepareStatement("""
                        INSERT INTO hotfix_lifecycle(
                            repository_id, instance, source_ref, source_object_id,
                            origin_ref, origin_object_id, lifecycle_snapshot_id,
                            declared_active_release_ref, expected_active_release_object_id, status)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE')
                        """)) {
                    lifecycle.setString(1, repositoryId); lifecycle.setString(2, instance);
                    lifecycle.setString(3, sourceRef); lifecycle.setString(4, sourceObjectId);
                    lifecycle.setString(5, originRef); lifecycle.setString(6, originObjectId);
                    lifecycle.setString(7, snapshotId);
                    lifecycle.setString(8, declaredActiveReleaseRef.orElse(null));
                    lifecycle.setString(9, expectedActiveReleaseObjectId.orElse(null));
                    lifecycle.executeUpdate();
                    insertActiveRefs(connection, repositoryId, instance, activeReleaseRefs);
                    connection.commit();
                } catch (SQLException | RuntimeException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
            return null;
        }).then();
    }

    public Mono<Void> recordApproval(String repositoryId, String instance, String reviewer) {
        return update("INSERT INTO hotfix_finish_approval(repository_id, instance, reviewer_id) VALUES (?, ?, ?)",
                repositoryId, instance, reviewer);
    }

    public Mono<Void> recordSuccessfulCheck(String repositoryId, String instance, String check) {
        return update("INSERT INTO hotfix_finish_check(repository_id, instance, check_name, status) VALUES (?, ?, ?, 'SUCCESS')",
                repositoryId, instance, check);
    }

    public Mono<Void> setFinishPermission(String repositoryId, String principal, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO hotfix_finish_permission(repository_id, principal_id, allowed)
                    VALUES (?, ?, ?)
                    ON CONFLICT(repository_id, principal_id) DO UPDATE SET allowed = excluded.allowed
                    """)) {
                statement.setString(1, repositoryId); statement.setString(2, principal);
                statement.setInt(3, allowed ? 1 : 0); statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<String> resolveStableId(String locator) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(
                    "SELECT repository_id FROM hotfix_repository_identity WHERE repository_locator = ?")) {
                statement.setString(1, locator);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? result.getString(1) : null;
                }
            }
        });
    }

    @Override
    public Mono<HotfixFinishState> load(String repositoryId, String instance) {
        return blocking(() -> loadState(repositoryId, instance));
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(
                    "SELECT allowed FROM hotfix_finish_permission WHERE repository_id = ? AND principal_id = ?")) {
                statement.setString(1, repositoryId); statement.setString(2, principalId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt(1) == 1;
                }
            }
        });
    }

    @Override
    public Mono<HotfixFinishCompletion> find(
            String repositoryId, String idempotencyKey, String operationFingerprint) {
        return blocking(() -> {
            try (Connection connection = open()) {
                Journal journal = loadJournal(connection, repositoryId, idempotencyKey);
                if (journal == null) return null;
                requireSameFingerprint(journal, operationFingerprint);
                if (!journal.completed()) throw recoveryRequired();
                return loadCompletion(connection, journal);
            }
        });
    }

    @Override
    public Mono<BeginHotfixFinishPort.Result> begin(HotfixFinishIntent intent) {
        return blocking(() -> beginSynchronously(intent));
    }

    @Override
    public Mono<Void> complete(HotfixFinishIntent intent, HotfixFinishCompletion completion) {
        return blocking(() -> {
            completeSynchronously(intent, completion);
            return null;
        }).then();
    }

    public Mono<String> journalStatus(String repositoryId, String key) {
        return blocking(() -> {
            try (Connection connection = open()) {
                Journal journal = loadJournal(connection, repositoryId, key);
                return journal == null ? null : journal.status();
            }
        });
    }

    public Mono<Integer> gitExecutionCount(String repositoryId, String key) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(
                    "SELECT git_execution_count FROM hotfix_finish_journal WHERE repository_id = ? AND idempotency_key = ?")) {
                statement.setString(1, repositoryId); statement.setString(2, key);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? result.getInt(1) : 0;
                }
            }
        });
    }

    private HotfixFinishState loadState(String repositoryId, String instance) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT * FROM hotfix_lifecycle WHERE repository_id = ? AND instance = ?")) {
                statement.setString(1, repositoryId); statement.setString(2, instance);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) { connection.commit(); return null; }
                    HotfixFinishState state = new HotfixFinishState(
                            result.getString("repository_id"), result.getString("instance"),
                            result.getString("source_ref"), result.getString("source_object_id"),
                            result.getString("origin_ref"), result.getString("origin_object_id"),
                            result.getString("lifecycle_snapshot_id"),
                            Optional.ofNullable(result.getString("declared_active_release_ref")),
                            activeRefs(connection, repositoryId, instance),
                            Optional.ofNullable(result.getString("expected_active_release_object_id")),
                            countApprovals(connection, repositoryId, instance),
                            successfulChecks(connection, repositoryId, instance),
                            HotfixFinishState.Status.valueOf(result.getString("status")));
                    connection.commit();
                    return state;
                }
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private BeginHotfixFinishPort.Result beginSynchronously(HotfixFinishIntent intent) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                Journal existing = loadJournal(connection, intent.repositoryId(), intent.idempotencyKey());
                if (existing != null) {
                    requireSameFingerprint(existing, intent.operationFingerprint());
                    if (!existing.completed()) throw recoveryRequired();
                    HotfixFinishCompletion completion = loadCompletion(connection, existing);
                    connection.commit();
                    return new BeginHotfixFinishPort.Replay(completion);
                }
                insertIntent(connection, intent);
                insertChecks(connection, intent);
                connection.commit();
                return new BeginHotfixFinishPort.Started(intent);
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private void completeSynchronously(HotfixFinishIntent intent, HotfixFinishCompletion completion)
            throws SQLException {
        if (!intent.repositoryId().equals(completion.repositoryId())
                || !intent.idempotencyKey().equals(completion.idempotencyKey())
                || !intent.operationFingerprint().equals(completion.operationFingerprint())) {
            throw new IllegalArgumentException("GOV-HOTFIX-COMPLETION-INTENT-MISMATCH");
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lifecycle = connection.prepareStatement("""
                        UPDATE hotfix_lifecycle SET status = 'FINISHED'
                        WHERE repository_id = ? AND instance = ? AND status = 'ACTIVE'
                          AND source_ref = ? AND source_object_id = ?
                        """)) {
                    lifecycle.setString(1, intent.repositoryId()); lifecycle.setString(2, intent.instance());
                    lifecycle.setString(3, intent.sourceRef()); lifecycle.setString(4, intent.expectedSourceObjectId());
                    if (lifecycle.executeUpdate() != 1) throw new SQLException("Hotfix lifecycle changed before completion");
                }
                try (PreparedStatement journal = connection.prepareStatement("""
                        UPDATE hotfix_finish_journal SET status = 'COMPLETED',
                            main_new_object_id = ?, reintegration_new_object_id = ?,
                            tag_object_id = ?, tag_target_object_id = ?, source_deleted = ?,
                            atomic_ref_update = ?, same_profile = ?, git_execution_count = 1
                        WHERE repository_id = ? AND idempotency_key = ?
                          AND operation_fingerprint = ? AND status = 'INTENT'
                        """)) {
                    journal.setString(1, completion.mainNewObjectId());
                    journal.setString(2, completion.reintegrationNewObjectId());
                    journal.setString(3, completion.tagObjectId());
                    journal.setString(4, completion.tagTargetObjectId());
                    journal.setInt(5, completion.sourceDeleted() ? 1 : 0);
                    journal.setInt(6, completion.atomicRefUpdate() ? 1 : 0);
                    journal.setInt(7, completion.conformsToSameCompiledProfile() ? 1 : 0);
                    journal.setString(8, intent.repositoryId()); journal.setString(9, intent.idempotencyKey());
                    journal.setString(10, intent.operationFingerprint());
                    if (journal.executeUpdate() != 1) throw new SQLException("Hotfix intent unavailable for completion");
                }
                insertParents(connection, completion);
                insertExplanation(connection, completion);
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static void insertIntent(Connection connection, HotfixFinishIntent intent) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO hotfix_finish_journal(
                    repository_id, idempotency_key, operation_fingerprint, status,
                    principal_id, instance, binding_revision, profile_family, profile_version,
                    semantic_hash, lifecycle_snapshot_id, source_ref, source_object_id,
                    origin_ref, origin_object_id, approvals, selected_reintegration_ref,
                    main_old_object_id, reintegration_old_object_id, tag_ref)
                VALUES (?, ?, ?, 'INTENT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, intent.repositoryId()); statement.setString(2, intent.idempotencyKey());
            statement.setString(3, intent.operationFingerprint()); statement.setString(4, intent.principalId());
            statement.setString(5, intent.instance()); statement.setLong(6, intent.bindingRevision());
            statement.setString(7, intent.profileFamily()); statement.setString(8, intent.profileVersion());
            statement.setString(9, intent.semanticHash()); statement.setString(10, intent.lifecycleSnapshotId());
            statement.setString(11, intent.sourceRef()); statement.setString(12, intent.expectedSourceObjectId());
            statement.setString(13, intent.recordedOriginRef()); statement.setString(14, intent.recordedOriginObjectId());
            statement.setInt(15, intent.approvals()); statement.setString(16, intent.selectedReintegrationRef());
            statement.setString(17, intent.expectedMainObjectId());
            statement.setString(18, intent.expectedReintegrationObjectId()); statement.setString(19, intent.tagRef());
            if (statement.executeUpdate() != 1) throw new SQLException("Hotfix intent was not persisted");
        }
    }

    private static void insertChecks(Connection connection, HotfixFinishIntent intent) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO hotfix_finish_intent_check(repository_id, idempotency_key, check_name) VALUES (?, ?, ?)")) {
            for (String check : intent.successfulChecks()) {
                statement.setString(1, intent.repositoryId()); statement.setString(2, intent.idempotencyKey());
                statement.setString(3, check); statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertParents(Connection connection, HotfixFinishCompletion completion) throws SQLException {
        insertParentSet(connection, completion, "MAIN", completion.mainParents());
        insertParentSet(connection, completion, "REINTEGRATION", completion.reintegrationParents());
    }

    private static void insertParentSet(
            Connection connection, HotfixFinishCompletion completion, String integration,
            List<String> parents) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO hotfix_finish_parent(repository_id, idempotency_key, integration, parent_position, object_id) VALUES (?, ?, ?, ?, ?)")) {
            for (int index = 0; index < parents.size(); index++) {
                statement.setString(1, completion.repositoryId()); statement.setString(2, completion.idempotencyKey());
                statement.setString(3, integration); statement.setInt(4, index);
                statement.setString(5, parents.get(index)); statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertExplanation(Connection connection, HotfixFinishCompletion completion)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO hotfix_finish_explanation(repository_id, idempotency_key, fact) VALUES (?, ?, ?)")) {
            for (String fact : completion.explanationFacts()) {
                statement.setString(1, completion.repositoryId()); statement.setString(2, completion.idempotencyKey());
                statement.setString(3, fact); statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static HotfixFinishCompletion loadCompletion(Connection connection, Journal journal)
            throws SQLException {
        return new HotfixFinishCompletion(
                journal.repositoryId(), journal.idempotencyKey(), journal.operationFingerprint(),
                journal.sourceRef(), journal.sourceObjectId(), journal.mainOldObjectId(),
                required(journal.mainNewObjectId(), "mainNewObjectId"), loadParents(connection, journal, "MAIN"),
                journal.reintegrationRef(), journal.reintegrationOldObjectId(),
                required(journal.reintegrationNewObjectId(), "reintegrationNewObjectId"),
                loadParents(connection, journal, "REINTEGRATION"), journal.tagRef(),
                required(journal.tagObjectId(), "tagObjectId"),
                required(journal.tagTargetObjectId(), "tagTargetObjectId"),
                journal.sourceDeleted(), journal.atomicRefUpdate(), journal.sameProfile(),
                loadExplanation(connection, journal));
    }

    private static Journal loadJournal(Connection connection, String repositoryId, String key)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM hotfix_finish_journal WHERE repository_id = ? AND idempotency_key = ?")) {
            statement.setString(1, repositoryId); statement.setString(2, key);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new Journal(
                        result.getString("repository_id"), result.getString("idempotency_key"),
                        result.getString("operation_fingerprint"), result.getString("status"),
                        result.getString("source_ref"), result.getString("source_object_id"),
                        result.getString("main_old_object_id"), result.getString("main_new_object_id"),
                        result.getString("selected_reintegration_ref"),
                        result.getString("reintegration_old_object_id"),
                        result.getString("reintegration_new_object_id"), result.getString("tag_ref"),
                        result.getString("tag_object_id"), result.getString("tag_target_object_id"),
                        result.getInt("source_deleted") == 1, result.getInt("atomic_ref_update") == 1,
                        result.getInt("same_profile") == 1);
            }
        }
    }

    private static List<String> loadParents(Connection connection, Journal journal, String integration)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT object_id FROM hotfix_finish_parent
                WHERE repository_id = ? AND idempotency_key = ? AND integration = ?
                ORDER BY parent_position
                """)) {
            statement.setString(1, journal.repositoryId()); statement.setString(2, journal.idempotencyKey());
            statement.setString(3, integration);
            try (ResultSet result = statement.executeQuery()) {
                List<String> values = new ArrayList<>();
                while (result.next()) values.add(result.getString(1));
                return List.copyOf(values);
            }
        }
    }

    private static List<String> loadExplanation(Connection connection, Journal journal) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT fact FROM hotfix_finish_explanation
                WHERE repository_id = ? AND idempotency_key = ? ORDER BY fact
                """)) {
            statement.setString(1, journal.repositoryId()); statement.setString(2, journal.idempotencyKey());
            try (ResultSet result = statement.executeQuery()) {
                List<String> values = new ArrayList<>();
                while (result.next()) values.add(result.getString(1));
                return List.copyOf(values);
            }
        }
    }

    private static void insertActiveRefs(
            Connection connection, String repositoryId, String instance, List<String> refs) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO hotfix_active_release(repository_id, instance, ref_name) VALUES (?, ?, ?)")) {
            for (String ref : refs) {
                statement.setString(1, repositoryId); statement.setString(2, instance);
                statement.setString(3, ref); statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static List<String> activeRefs(Connection connection, String repositoryId, String instance)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT ref_name FROM hotfix_active_release WHERE repository_id = ? AND instance = ? ORDER BY ref_name")) {
            statement.setString(1, repositoryId); statement.setString(2, instance);
            try (ResultSet result = statement.executeQuery()) {
                List<String> values = new ArrayList<>();
                while (result.next()) values.add(result.getString(1));
                return List.copyOf(values);
            }
        }
    }

    private static int countApprovals(Connection connection, String repositoryId, String instance)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM hotfix_finish_approval WHERE repository_id = ? AND instance = ?")) {
            statement.setString(1, repositoryId); statement.setString(2, instance);
            try (ResultSet result = statement.executeQuery()) { result.next(); return result.getInt(1); }
        }
    }

    private static List<String> successfulChecks(Connection connection, String repositoryId, String instance)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT check_name FROM hotfix_finish_check
                WHERE repository_id = ? AND instance = ? AND status = 'SUCCESS' ORDER BY check_name
                """)) {
            statement.setString(1, repositoryId); statement.setString(2, instance);
            try (ResultSet result = statement.executeQuery()) {
                List<String> values = new ArrayList<>();
                while (result.next()) values.add(result.getString(1));
                return List.copyOf(values);
            }
        }
    }

    private static void requireSameFingerprint(Journal journal, String fingerprint) {
        if (!journal.operationFingerprint().equals(fingerprint)) {
            throw new IllegalStateException("IDEMPOTENCY_FINGERPRINT_MISMATCH");
        }
    }

    private static IllegalStateException recoveryRequired() {
        return new IllegalStateException("RECOVERY_REQUIRED");
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalStateException("Hotfix completion lacks " + name);
        return value;
    }

    private Mono<Void> update(String sql, String first, String second) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, first); statement.setString(2, second); statement.executeUpdate();
            }
            return null;
        }).then();
    }

    private Mono<Void> update(String sql, String first, String second, String third) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, first); statement.setString(2, second);
                statement.setString(3, third); statement.executeUpdate();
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
    public void close() { scheduler.dispose(); }

    private record Journal(
            String repositoryId, String idempotencyKey, String operationFingerprint,
            String status, String sourceRef, String sourceObjectId,
            String mainOldObjectId, String mainNewObjectId,
            String reintegrationRef, String reintegrationOldObjectId,
            String reintegrationNewObjectId, String tagRef, String tagObjectId,
            String tagTargetObjectId, boolean sourceDeleted,
            boolean atomicRefUpdate, boolean sameProfile) {
        boolean completed() { return "COMPLETED".equals(status); }
    }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
