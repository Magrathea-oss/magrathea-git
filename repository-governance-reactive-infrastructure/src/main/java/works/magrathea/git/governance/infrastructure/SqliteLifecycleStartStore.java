package works.magrathea.git.governance.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.LifecycleStartCompletion;
import works.magrathea.git.governance.repository.application.LifecycleStartIntent;
import works.magrathea.git.governance.repository.application.LifecycleStartJournalPort;
import works.magrathea.git.governance.repository.application.LifecycleStartSnapshot;
import works.magrathea.git.governance.repository.application.ResolveCurrentLifecycleStartAuthorizationPort;

/** SQLite lifecycle-start authority, intent journal, completion, and immutable snapshot store. */
public final class SqliteLifecycleStartStore implements
        LifecycleStartJournalPort,
        ResolveCurrentLifecycleStartAuthorizationPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteLifecycleStartStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-lifecycle-start-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_start_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id, operation)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_start_journal (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('INTENT', 'COMPLETED')),
                            principal_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            origin_ref TEXT NOT NULL,
                            origin_object_id TEXT NOT NULL,
                            destination_ref TEXT NOT NULL,
                            destination_object_id TEXT,
                            expected_zero_cas INTEGER,
                            verified INTEGER,
                            cross_store_atomic INTEGER,
                            git_execution_count INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_start_snapshot (
                            repository_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            lifecycle_ref TEXT NOT NULL,
                            state TEXT NOT NULL CHECK (state = 'ACTIVE'),
                            origin_ref TEXT NOT NULL,
                            origin_object_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, operation, instance)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_start_ref_evidence (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            stage TEXT NOT NULL CHECK (stage IN ('BEFORE', 'AFTER')),
                            ref_name TEXT NOT NULL,
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, stage, ref_name),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES lifecycle_start_journal(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_start_object_evidence (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            stage TEXT NOT NULL CHECK (stage IN ('BEFORE', 'AFTER')),
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, stage, object_id),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES lifecycle_start_journal(repository_id, idempotency_key)
                        )
                        """);
            }
            return null;
        }).then();
    }

    public Mono<Void> setPermission(
            String repositoryId, String principalId, String operation, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO lifecycle_start_permission(repository_id, principal_id, operation, allowed)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT(repository_id, principal_id, operation)
                    DO UPDATE SET allowed = excluded.allowed
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, principalId);
                statement.setString(3, operation);
                statement.setInt(4, allowed ? 1 : 0);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId, String operation) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM lifecycle_start_permission
                    WHERE repository_id = ? AND principal_id = ? AND operation = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, principalId);
                statement.setString(3, operation);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt(1) == 1;
                }
            }
        });
    }

    @Override
    public Mono<LifecycleStartCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint) {
        return blocking(() -> {
            try (Connection connection = open()) {
                Journal row = loadJournal(connection, repositoryId, idempotencyKey);
                if (row == null) return null;
                requireFingerprint(row, requestFingerprint);
                if (!row.completed()) {
                    throw new IllegalStateException("RECOVERY_REQUIRED: lifecycle start intent is open");
                }
                return loadCompletion(connection, row);
            }
        });
    }

    @Override
    public Mono<LifecycleStartSnapshot> loadSnapshot(
            String repositoryId, String operation, String instance) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM lifecycle_start_snapshot
                    WHERE repository_id = ? AND operation = ? AND instance = ?
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, operation);
                statement.setString(3, instance);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? new LifecycleStartSnapshot(
                            result.getString("repository_id"), result.getString("operation"),
                            result.getString("instance"), result.getString("lifecycle_ref"),
                            result.getString("state"), result.getString("origin_ref"),
                            result.getString("origin_object_id")) : null;
                }
            }
        });
    }

    @Override
    public Mono<BeginResult> begin(LifecycleStartIntent intent) {
        return blocking(() -> beginSynchronously(intent));
    }

    @Override
    public Mono<Void> complete(
            LifecycleStartIntent intent,
            LifecycleStartSnapshot snapshot,
            LifecycleStartCompletion completion) {
        return blocking(() -> {
            completeSynchronously(intent, snapshot, completion);
            return null;
        }).then();
    }

    public Mono<String> journalStatus(String repositoryId, String idempotencyKey) {
        return blocking(() -> {
            try (Connection connection = open()) {
                Journal row = loadJournal(connection, repositoryId, idempotencyKey);
                return row == null ? null : row.status();
            }
        });
    }

    public Mono<Integer> gitExecutionCount(String repositoryId, String idempotencyKey) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT git_execution_count FROM lifecycle_start_journal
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

    private BeginResult beginSynchronously(LifecycleStartIntent intent) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                Journal existing = loadJournal(connection, intent.repositoryId(), intent.idempotencyKey());
                if (existing != null) {
                    requireFingerprint(existing, intent.requestFingerprint());
                    if (!existing.completed()) {
                        throw new IllegalStateException("RECOVERY_REQUIRED: lifecycle start intent is open");
                    }
                    LifecycleStartCompletion completion = loadCompletion(connection, existing);
                    connection.commit();
                    return new Replay(completion);
                }
                try (PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO lifecycle_start_journal(
                            repository_id, idempotency_key, request_fingerprint, status, principal_id,
                            operation, instance, binding_revision, profile_family, profile_version,
                            semantic_hash, origin_ref, origin_object_id, destination_ref)
                        VALUES (?, ?, ?, 'INTENT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)) {
                    statement.setString(1, intent.repositoryId());
                    statement.setString(2, intent.idempotencyKey());
                    statement.setString(3, intent.requestFingerprint());
                    statement.setString(4, intent.principalId());
                    statement.setString(5, intent.operation());
                    statement.setString(6, intent.instance());
                    statement.setLong(7, intent.bindingRevision());
                    statement.setString(8, intent.profileFamily());
                    statement.setString(9, intent.profileVersion());
                    statement.setString(10, intent.semanticHash());
                    statement.setString(11, intent.originRef());
                    statement.setString(12, intent.expectedOriginObjectId());
                    statement.setString(13, intent.destinationRef());
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("Lifecycle start intent was not persisted");
                    }
                }
                connection.commit();
                return new Started(intent);
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private void completeSynchronously(
            LifecycleStartIntent intent,
            LifecycleStartSnapshot snapshot,
            LifecycleStartCompletion completion) throws SQLException {
        requireCompletionMatches(intent, snapshot, completion);
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO lifecycle_start_snapshot(
                            repository_id, operation, instance, lifecycle_ref, state,
                            origin_ref, origin_object_id)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """)) {
                    statement.setString(1, snapshot.repositoryId());
                    statement.setString(2, snapshot.operation());
                    statement.setString(3, snapshot.instance());
                    statement.setString(4, snapshot.lifecycleRef());
                    statement.setString(5, snapshot.state());
                    statement.setString(6, snapshot.originRef());
                    statement.setString(7, snapshot.originObjectId());
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("Lifecycle ACTIVE snapshot was not persisted");
                    }
                }
                insertRefEvidence(connection, completion, "BEFORE", completion.refsBefore());
                insertRefEvidence(connection, completion, "AFTER", completion.refsAfter());
                insertObjectEvidence(connection, completion, "BEFORE", completion.objectsBefore());
                insertObjectEvidence(connection, completion, "AFTER", completion.objectsAfter());
                try (PreparedStatement statement = connection.prepareStatement("""
                        UPDATE lifecycle_start_journal SET
                            status = 'COMPLETED', destination_object_id = ?, expected_zero_cas = ?,
                            verified = ?, cross_store_atomic = ?, git_execution_count = 1
                        WHERE repository_id = ? AND idempotency_key = ?
                          AND request_fingerprint = ? AND status = 'INTENT'
                        """)) {
                    statement.setString(1, completion.destinationObjectId());
                    statement.setInt(2, completion.expectedZeroCas() ? 1 : 0);
                    statement.setInt(3, completion.verified() ? 1 : 0);
                    statement.setInt(4, completion.crossStoreAtomic() ? 1 : 0);
                    statement.setString(5, intent.repositoryId());
                    statement.setString(6, intent.idempotencyKey());
                    statement.setString(7, intent.requestFingerprint());
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("Durable lifecycle start intent is unavailable for completion");
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static void requireCompletionMatches(
            LifecycleStartIntent intent,
            LifecycleStartSnapshot snapshot,
            LifecycleStartCompletion completion) {
        boolean exact = intent.repositoryId().equals(completion.repositoryId())
                && intent.idempotencyKey().equals(completion.idempotencyKey())
                && intent.requestFingerprint().equals(completion.requestFingerprint())
                && intent.originRef().equals(completion.originRef())
                && intent.expectedOriginObjectId().equals(completion.originObjectId())
                && intent.destinationRef().equals(completion.destinationRef())
                && intent.repositoryId().equals(snapshot.repositoryId())
                && intent.operation().equals(snapshot.operation())
                && intent.instance().equals(snapshot.instance())
                && intent.destinationRef().equals(snapshot.lifecycleRef())
                && "ACTIVE".equals(snapshot.state())
                && intent.originRef().equals(snapshot.originRef())
                && intent.expectedOriginObjectId().equals(snapshot.originObjectId())
                && completion.expectedZeroCas() && completion.verified()
                && !completion.crossStoreAtomic();
        if (!exact) throw new IllegalArgumentException("Lifecycle completion does not match intent");
    }

    private static void insertRefEvidence(
            Connection connection,
            LifecycleStartCompletion completion,
            String stage,
            Map<String, String> refs) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO lifecycle_start_ref_evidence(
                    repository_id, idempotency_key, stage, ref_name, object_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            for (Map.Entry<String, String> ref : refs.entrySet()) {
                statement.setString(1, completion.repositoryId());
                statement.setString(2, completion.idempotencyKey());
                statement.setString(3, stage);
                statement.setString(4, ref.getKey());
                statement.setString(5, ref.getValue());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static void insertObjectEvidence(
            Connection connection,
            LifecycleStartCompletion completion,
            String stage,
            Set<String> objects) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO lifecycle_start_object_evidence(
                    repository_id, idempotency_key, stage, object_id)
                VALUES (?, ?, ?, ?)
                """)) {
            for (String object : objects) {
                statement.setString(1, completion.repositoryId());
                statement.setString(2, completion.idempotencyKey());
                statement.setString(3, stage);
                statement.setString(4, object);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static Journal loadJournal(
            Connection connection, String repositoryId, String idempotencyKey) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM lifecycle_start_journal
                WHERE repository_id = ? AND idempotency_key = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, idempotencyKey);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new Journal(
                        result.getString("repository_id"), result.getString("idempotency_key"),
                        result.getString("request_fingerprint"), result.getString("status"),
                        result.getString("origin_ref"), result.getString("origin_object_id"),
                        result.getString("destination_ref"), result.getString("destination_object_id"),
                        result.getInt("expected_zero_cas") == 1,
                        result.getInt("verified") == 1,
                        result.getInt("cross_store_atomic") == 1);
            }
        }
    }

    private static LifecycleStartCompletion loadCompletion(
            Connection connection, Journal row) throws SQLException {
        return new LifecycleStartCompletion(
                row.repositoryId(), row.idempotencyKey(), row.requestFingerprint(), row.originRef(),
                row.originObjectId(), row.destinationRef(), required(row.destinationObjectId()),
                loadRefs(connection, row, "BEFORE"), loadRefs(connection, row, "AFTER"),
                loadObjects(connection, row, "BEFORE"), loadObjects(connection, row, "AFTER"),
                row.expectedZeroCas(), row.verified(), row.crossStoreAtomic());
    }

    private static Map<String, String> loadRefs(
            Connection connection, Journal row, String stage) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT ref_name, object_id FROM lifecycle_start_ref_evidence
                WHERE repository_id = ? AND idempotency_key = ? AND stage = ? ORDER BY ref_name
                """)) {
            statement.setString(1, row.repositoryId());
            statement.setString(2, row.idempotencyKey());
            statement.setString(3, stage);
            try (ResultSet result = statement.executeQuery()) {
                Map<String, String> refs = new HashMap<>();
                while (result.next()) refs.put(result.getString(1), result.getString(2));
                return Map.copyOf(refs);
            }
        }
    }

    private static Set<String> loadObjects(
            Connection connection, Journal row, String stage) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT object_id FROM lifecycle_start_object_evidence
                WHERE repository_id = ? AND idempotency_key = ? AND stage = ? ORDER BY object_id
                """)) {
            statement.setString(1, row.repositoryId());
            statement.setString(2, row.idempotencyKey());
            statement.setString(3, stage);
            try (ResultSet result = statement.executeQuery()) {
                Set<String> objects = new HashSet<>();
                while (result.next()) objects.add(result.getString(1));
                return Set.copyOf(objects);
            }
        }
    }

    private static void requireFingerprint(Journal row, String fingerprint) {
        if (!row.requestFingerprint().equals(fingerprint)) {
            throw new IllegalStateException("Lifecycle start idempotency key conflicts with fingerprint");
        }
    }

    private static String required(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Completed lifecycle start lacks destination object ID");
        }
        return value;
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
            String originRef,
            String originObjectId,
            String destinationRef,
            String destinationObjectId,
            boolean expectedZeroCas,
            boolean verified,
            boolean crossStoreAtomic) {
        boolean completed() { return "COMPLETED".equals(status); }
    }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
