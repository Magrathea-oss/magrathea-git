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
import works.magrathea.git.governance.repository.application.BeginReleaseFinishPort;
import works.magrathea.git.governance.repository.application.CompleteReleaseFinishPort;
import works.magrathea.git.governance.repository.application.LoadCurrentReleaseFinishStatePort;
import works.magrathea.git.governance.repository.application.LoadReleaseFinishCompletionPort;
import works.magrathea.git.governance.repository.application.ReleaseFinishCompletion;
import works.magrathea.git.governance.repository.application.ReleaseFinishIntent;
import works.magrathea.git.governance.repository.application.ReleaseFinishState;
import works.magrathea.git.governance.repository.application.ResolveCurrentReleaseFinishAuthorizationPort;

/** Durable SQLite release facts and intent/completion journal on a bounded scheduler. */
public final class SqliteReleaseFinishStore implements
        LoadCurrentReleaseFinishStatePort,
        ResolveCurrentReleaseFinishAuthorizationPort,
        LoadReleaseFinishCompletionPort,
        BeginReleaseFinishPort,
        CompleteReleaseFinishPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteReleaseFinishStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-release-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_lifecycle (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            recorded_source_object_id TEXT NOT NULL,
                            recorded_origin_ref TEXT NOT NULL,
                            recorded_origin_object_id TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'FINISHED')),
                            PRIMARY KEY(repository_id, instance)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_finish_approval (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            reviewer_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, instance, reviewer_id),
                            FOREIGN KEY(repository_id, instance)
                                REFERENCES release_lifecycle(repository_id, instance)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_finish_check (
                            repository_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            check_name TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('SUCCESS', 'FAILURE', 'PENDING')),
                            PRIMARY KEY(repository_id, instance, check_name),
                            FOREIGN KEY(repository_id, instance)
                                REFERENCES release_lifecycle(repository_id, instance)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_finish_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_finish_journal (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('INTENT', 'COMPLETED')),
                            principal_id TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            source_object_id TEXT NOT NULL,
                            origin_ref TEXT NOT NULL,
                            origin_object_id TEXT NOT NULL,
                            approvals INTEGER NOT NULL,
                            main_old_object_id TEXT NOT NULL,
                            develop_old_object_id TEXT NOT NULL,
                            tag_ref TEXT NOT NULL,
                            main_new_object_id TEXT,
                            develop_new_object_id TEXT,
                            tag_object_id TEXT,
                            tag_target_object_id TEXT,
                            source_deleted INTEGER,
                            atomic_ref_update INTEGER,
                            same_profile INTEGER,
                            git_execution_count INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_finish_intent_check (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            check_name TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, check_name),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES release_finish_journal(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_finish_parent (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            integration TEXT NOT NULL CHECK (integration IN ('MAIN', 'DEVELOP')),
                            parent_position INTEGER NOT NULL,
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, integration, parent_position),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES release_finish_journal(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS release_finish_explanation (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            fact TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, fact),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES release_finish_journal(repository_id, idempotency_key)
                        )
                        """);
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for durable release origin and expected source facts. */
    public Mono<Void> createActiveRelease(
            String repositoryId,
            String instance,
            String sourceRef,
            String recordedSourceObjectId,
            String recordedOriginRef,
            String recordedOriginObjectId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO release_lifecycle(
                        repository_id, instance, source_ref, recorded_source_object_id,
                        recorded_origin_ref, recorded_origin_object_id, status)
                    VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE')
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, instance);
                statement.setString(3, sourceRef);
                statement.setString(4, recordedSourceObjectId);
                statement.setString(5, recordedOriginRef);
                statement.setString(6, recordedOriginObjectId);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    public Mono<Void> recordApproval(String repositoryId, String instance, String reviewerId) {
        return executeUpdate("""
                INSERT INTO release_finish_approval(repository_id, instance, reviewer_id)
                VALUES (?, ?, ?)
                """, repositoryId, instance, reviewerId);
    }

    public Mono<Void> recordSuccessfulCheck(String repositoryId, String instance, String checkName) {
        return executeUpdate("""
                INSERT INTO release_finish_check(repository_id, instance, check_name, status)
                VALUES (?, ?, ?, 'SUCCESS')
                """, repositoryId, instance, checkName);
    }

    public Mono<Void> setFinishPermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO release_finish_permission(repository_id, principal_id, allowed)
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
    public Mono<ReleaseFinishState> load(String repositoryId, String instance) {
        return blocking(() -> loadState(repositoryId, instance));
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM release_finish_permission
                    WHERE repository_id = ? AND principal_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, principalId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt(1) == 1;
                }
            }
        });
    }

    @Override
    public Mono<ReleaseFinishCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint) {
        return blocking(() -> {
            try (Connection connection = open()) {
                Journal journal = loadJournal(connection, repositoryId, idempotencyKey);
                if (journal == null) return null;
                requireSameFingerprint(journal, requestFingerprint);
                return journal.completed() ? loadCompletion(connection, journal) : null;
            }
        });
    }

    @Override
    public Mono<BeginReleaseFinishPort.Result> begin(ReleaseFinishIntent intent) {
        return blocking(() -> beginSynchronously(intent));
    }

    @Override
    public Mono<Void> complete(ReleaseFinishIntent intent, ReleaseFinishCompletion completion) {
        return blocking(() -> {
            completeSynchronously(intent, completion);
            return null;
        }).then();
    }

    /** Acceptance-visible durable journal status. */
    public Mono<String> journalStatus(String repositoryId, String idempotencyKey) {
        return blocking(() -> {
            try (Connection connection = open()) {
                Journal journal = loadJournal(connection, repositoryId, idempotencyKey);
                return journal == null ? null : journal.status();
            }
        });
    }

    /** Acceptance-visible durable count proving one completed Git execution. */
    public Mono<Integer> gitExecutionCount(String repositoryId, String idempotencyKey) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT git_execution_count FROM release_finish_journal
                    WHERE repository_id = ? AND idempotency_key = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, idempotencyKey);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? result.getInt(1) : 0;
                }
            }
        });
    }

    private ReleaseFinishState loadState(String repositoryId, String instance) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM release_lifecycle WHERE repository_id = ? AND instance = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, instance);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        connection.commit();
                        return null;
                    }
                    ReleaseFinishState state = new ReleaseFinishState(
                            result.getString("repository_id"), result.getString("instance"),
                            result.getString("source_ref"),
                            result.getString("recorded_source_object_id"),
                            result.getString("recorded_origin_ref"),
                            result.getString("recorded_origin_object_id"),
                            countApprovals(connection, repositoryId, instance),
                            successfulChecks(connection, repositoryId, instance),
                            ReleaseFinishState.Status.valueOf(result.getString("status")));
                    connection.commit();
                    return state;
                }
            } catch (SQLException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private BeginReleaseFinishPort.Result beginSynchronously(ReleaseFinishIntent intent)
            throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                Journal existing = loadJournal(connection, intent.repositoryId(), intent.idempotencyKey());
                if (existing != null) {
                    requireSameFingerprint(existing, intent.requestFingerprint());
                    if (existing.completed()) {
                        ReleaseFinishCompletion completion = loadCompletion(connection, existing);
                        connection.commit();
                        return new BeginReleaseFinishPort.Replay(completion);
                    }
                    throw new IllegalStateException(
                            "Same release idempotency request already has an open durable intent");
                }
                insertIntent(connection, intent);
                insertIntentChecks(connection, intent);
                connection.commit();
                return new BeginReleaseFinishPort.Started(intent);
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private void completeSynchronously(
            ReleaseFinishIntent intent, ReleaseFinishCompletion completion) throws SQLException {
        if (!intent.repositoryId().equals(completion.repositoryId())
                || !intent.idempotencyKey().equals(completion.idempotencyKey())
                || !intent.requestFingerprint().equals(completion.requestFingerprint())) {
            throw new IllegalArgumentException("Release completion does not match durable intent");
        }
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lifecycle = connection.prepareStatement("""
                        UPDATE release_lifecycle SET status = 'FINISHED'
                        WHERE repository_id = ? AND instance = ? AND status = 'ACTIVE'
                          AND source_ref = ? AND recorded_source_object_id = ?
                        """)) {
                    lifecycle.setString(1, intent.repositoryId());
                    lifecycle.setString(2, intent.instance());
                    lifecycle.setString(3, intent.sourceRef());
                    lifecycle.setString(4, intent.expectedSourceObjectId());
                    if (lifecycle.executeUpdate() != 1) {
                        throw new SQLException("Release facts changed before durable completion");
                    }
                }
                try (PreparedStatement journal = connection.prepareStatement("""
                        UPDATE release_finish_journal SET
                            status = 'COMPLETED', main_new_object_id = ?, develop_new_object_id = ?,
                            tag_object_id = ?, tag_target_object_id = ?, source_deleted = ?,
                            atomic_ref_update = ?, same_profile = ?, git_execution_count = 1
                        WHERE repository_id = ? AND idempotency_key = ?
                          AND request_fingerprint = ? AND status = 'INTENT'
                        """)) {
                    journal.setString(1, completion.mainNewObjectId());
                    journal.setString(2, completion.developNewObjectId());
                    journal.setString(3, completion.tagObjectId());
                    journal.setString(4, completion.tagTargetObjectId());
                    journal.setInt(5, completion.sourceDeleted() ? 1 : 0);
                    journal.setInt(6, completion.atomicRefUpdate() ? 1 : 0);
                    journal.setInt(7, completion.conformsToSameCompiledProfile() ? 1 : 0);
                    journal.setString(8, intent.repositoryId());
                    journal.setString(9, intent.idempotencyKey());
                    journal.setString(10, intent.requestFingerprint());
                    if (journal.executeUpdate() != 1) {
                        throw new SQLException("Durable release intent is unavailable for completion");
                    }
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

    private static void insertIntent(Connection connection, ReleaseFinishIntent intent)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO release_finish_journal(
                    repository_id, idempotency_key, request_fingerprint, status, principal_id,
                    instance, binding_revision, profile_family, profile_version, semantic_hash,
                    source_ref, source_object_id, origin_ref, origin_object_id, approvals,
                    main_old_object_id, develop_old_object_id, tag_ref)
                VALUES (?, ?, ?, 'INTENT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, intent.repositoryId());
            statement.setString(2, intent.idempotencyKey());
            statement.setString(3, intent.requestFingerprint());
            statement.setString(4, intent.principalId());
            statement.setString(5, intent.instance());
            statement.setLong(6, intent.bindingRevision());
            statement.setString(7, intent.profileFamily());
            statement.setString(8, intent.profileVersion());
            statement.setString(9, intent.semanticHash());
            statement.setString(10, intent.sourceRef());
            statement.setString(11, intent.expectedSourceObjectId());
            statement.setString(12, intent.recordedOriginRef());
            statement.setString(13, intent.recordedOriginObjectId());
            statement.setInt(14, intent.approvals());
            statement.setString(15, intent.expectedMainObjectId());
            statement.setString(16, intent.expectedDevelopObjectId());
            statement.setString(17, intent.tagRef());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Release intent was not persisted");
            }
        }
    }

    private static void insertIntentChecks(Connection connection, ReleaseFinishIntent intent)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO release_finish_intent_check(
                    repository_id, idempotency_key, check_name) VALUES (?, ?, ?)
                """)) {
            for (String check : intent.successfulChecks()) {
                statement.setString(1, intent.repositoryId());
                statement.setString(2, intent.idempotencyKey());
                statement.setString(3, check);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertParents(Connection connection, ReleaseFinishCompletion completion)
            throws SQLException {
        insertParentSet(connection, completion, "MAIN", completion.mainParents());
        insertParentSet(connection, completion, "DEVELOP", completion.developParents());
    }

    private static void insertParentSet(
            Connection connection,
            ReleaseFinishCompletion completion,
            String integration,
            List<String> parents) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO release_finish_parent(
                    repository_id, idempotency_key, integration, parent_position, object_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            for (int index = 0; index < parents.size(); index++) {
                statement.setString(1, completion.repositoryId());
                statement.setString(2, completion.idempotencyKey());
                statement.setString(3, integration);
                statement.setInt(4, index);
                statement.setString(5, parents.get(index));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertExplanation(
            Connection connection, ReleaseFinishCompletion completion) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO release_finish_explanation(repository_id, idempotency_key, fact)
                VALUES (?, ?, ?)
                """)) {
            for (String fact : completion.explanationFacts()) {
                statement.setString(1, completion.repositoryId());
                statement.setString(2, completion.idempotencyKey());
                statement.setString(3, fact);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static ReleaseFinishCompletion loadCompletion(Connection connection, Journal journal)
            throws SQLException {
        return new ReleaseFinishCompletion(
                journal.repositoryId(), journal.idempotencyKey(), journal.requestFingerprint(),
                journal.sourceRef(), journal.sourceObjectId(), journal.mainOldObjectId(),
                required(journal.mainNewObjectId(), "mainNewObjectId"),
                loadParents(connection, journal, "MAIN"), journal.developOldObjectId(),
                required(journal.developNewObjectId(), "developNewObjectId"),
                loadParents(connection, journal, "DEVELOP"), journal.tagRef(),
                required(journal.tagObjectId(), "tagObjectId"),
                required(journal.tagTargetObjectId(), "tagTargetObjectId"),
                journal.sourceDeleted(), journal.atomicRefUpdate(), journal.sameProfile(),
                loadExplanation(connection, journal));
    }

    private static Journal loadJournal(
            Connection connection, String repositoryId, String idempotencyKey) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM release_finish_journal
                WHERE repository_id = ? AND idempotency_key = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, idempotencyKey);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new Journal(
                        result.getString("repository_id"), result.getString("idempotency_key"),
                        result.getString("request_fingerprint"), result.getString("status"),
                        result.getString("source_ref"), result.getString("source_object_id"),
                        result.getString("main_old_object_id"),
                        result.getString("main_new_object_id"),
                        result.getString("develop_old_object_id"),
                        result.getString("develop_new_object_id"), result.getString("tag_ref"),
                        result.getString("tag_object_id"), result.getString("tag_target_object_id"),
                        result.getInt("source_deleted") == 1,
                        result.getInt("atomic_ref_update") == 1,
                        result.getInt("same_profile") == 1);
            }
        }
    }

    private static List<String> loadParents(
            Connection connection, Journal journal, String integration) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT object_id FROM release_finish_parent
                WHERE repository_id = ? AND idempotency_key = ? AND integration = ?
                ORDER BY parent_position
                """)) {
            statement.setString(1, journal.repositoryId());
            statement.setString(2, journal.idempotencyKey());
            statement.setString(3, integration);
            try (ResultSet result = statement.executeQuery()) {
                List<String> parents = new ArrayList<>();
                while (result.next()) parents.add(result.getString(1));
                return List.copyOf(parents);
            }
        }
    }

    private static List<String> loadExplanation(Connection connection, Journal journal)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT fact FROM release_finish_explanation
                WHERE repository_id = ? AND idempotency_key = ? ORDER BY fact
                """)) {
            statement.setString(1, journal.repositoryId());
            statement.setString(2, journal.idempotencyKey());
            try (ResultSet result = statement.executeQuery()) {
                List<String> facts = new ArrayList<>();
                while (result.next()) facts.add(result.getString(1));
                return List.copyOf(facts);
            }
        }
    }

    private static int countApprovals(Connection connection, String repositoryId, String instance)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT COUNT(*) FROM release_finish_approval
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
                SELECT check_name FROM release_finish_check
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

    private static void requireSameFingerprint(Journal journal, String requestFingerprint) {
        if (!journal.requestFingerprint().equals(requestFingerprint)) {
            throw new IllegalStateException("Release idempotency key conflicts with different facts");
        }
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Durable release completion lacks " + name);
        }
        return value;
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

    private record Journal(
            String repositoryId,
            String idempotencyKey,
            String requestFingerprint,
            String status,
            String sourceRef,
            String sourceObjectId,
            String mainOldObjectId,
            String mainNewObjectId,
            String developOldObjectId,
            String developNewObjectId,
            String tagRef,
            String tagObjectId,
            String tagTargetObjectId,
            boolean sourceDeleted,
            boolean atomicRefUpdate,
            boolean sameProfile) {
        boolean completed() { return "COMPLETED".equals(status); }
    }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
