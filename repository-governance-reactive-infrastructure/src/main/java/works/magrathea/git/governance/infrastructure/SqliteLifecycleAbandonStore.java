package works.magrathea.git.governance.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.LifecycleAbandonCompletion;
import works.magrathea.git.governance.repository.application.LifecycleAbandonIntent;
import works.magrathea.git.governance.repository.application.LifecycleAbandonJournalPort;
import works.magrathea.git.governance.repository.application.LifecycleAbandonSnapshot;
import works.magrathea.git.governance.repository.application.ResolveCurrentLifecycleAbandonAuthorizationPort;

/** SQLite durable abandonment intent, completion, transition, audit, and restart store. */
public final class SqliteLifecycleAbandonStore implements
        LifecycleAbandonJournalPort,
        ResolveCurrentLifecycleAbandonAuthorizationPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteLifecycleAbandonStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-lifecycle-abandon-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_abandon_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id, operation)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_abandon_journal (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('INTENT', 'COMPLETED')),
                            principal_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            lifecycle_snapshot_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            source_object_id TEXT NOT NULL,
                            expected_id_cas INTEGER,
                            verified INTEGER,
                            source_object_readable INTEGER,
                            lifecycle_state TEXT,
                            audit_event TEXT,
                            cross_store_atomic INTEGER,
                            git_execution_count INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_abandon_transition (
                            repository_id TEXT NOT NULL,
                            lifecycle_snapshot_id TEXT NOT NULL,
                            start_operation TEXT NOT NULL,
                            instance TEXT NOT NULL,
                            lifecycle_ref TEXT NOT NULL,
                            from_state TEXT NOT NULL CHECK (from_state = 'ACTIVE'),
                            to_state TEXT NOT NULL CHECK (to_state = 'ABANDONED'),
                            origin_ref TEXT NOT NULL,
                            source_object_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            PRIMARY KEY(repository_id, lifecycle_snapshot_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_abandon_audit (
                            repository_id TEXT NOT NULL,
                            lifecycle_snapshot_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            event_kind TEXT NOT NULL CHECK (event_kind = 'ABANDONED'),
                            principal_id TEXT NOT NULL,
                            operation TEXT NOT NULL,
                            source_ref TEXT NOT NULL,
                            source_object_id TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_abandon_ref_evidence (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            stage TEXT NOT NULL CHECK (stage IN ('BEFORE', 'AFTER')),
                            ref_name TEXT NOT NULL,
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, stage, ref_name)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_abandon_object_evidence (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            stage TEXT NOT NULL CHECK (stage IN ('BEFORE', 'AFTER')),
                            object_id TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, stage, object_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS lifecycle_abandon_explanation (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            fact_name TEXT NOT NULL,
                            fact_value TEXT NOT NULL,
                            PRIMARY KEY(repository_id, idempotency_key, fact_name)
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
                    INSERT INTO lifecycle_abandon_permission(repository_id, principal_id, operation, allowed)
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
                    SELECT allowed FROM lifecycle_abandon_permission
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
    public Mono<LifecycleAbandonCompletion> find(
            String repositoryId, String idempotencyKey, String requestFingerprint) {
        return blocking(() -> {
            try (Connection connection = open()) {
                Journal row = loadJournal(connection, repositoryId, idempotencyKey);
                if (row == null) return null;
                requireFingerprint(row, requestFingerprint);
                if (!row.completed()) {
                    throw new IllegalStateException(
                            "RECOVERY_REQUIRED: lifecycle abandonment intent is open");
                }
                return loadCompletion(connection, row);
            }
        });
    }

    @Override
    public Mono<LifecycleAbandonSnapshot> loadSnapshot(String repositoryId, String instance) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM lifecycle_start_snapshot
                    WHERE repository_id = ? AND instance = ?
                    ORDER BY operation
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, instance);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) return null;
                    LifecycleAbandonSnapshot active = activeSnapshot(result);
                    if (result.next()) {
                        throw new IllegalStateException(
                                "Lifecycle instance is ambiguous across active record classes");
                    }
                    LifecycleAbandonSnapshot transitioned = loadTransition(
                            connection, repositoryId, active.snapshotId());
                    return transitioned == null ? active : transitioned;
                }
            }
        });
    }

    @Override
    public Mono<BeginResult> begin(LifecycleAbandonIntent intent) {
        return blocking(() -> beginSynchronously(intent));
    }

    @Override
    public Mono<Void> complete(
            LifecycleAbandonIntent intent,
            LifecycleAbandonSnapshot abandonedSnapshot,
            LifecycleAbandonCompletion completion) {
        return blocking(() -> {
            completeSynchronously(intent, abandonedSnapshot, completion);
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
                    SELECT git_execution_count FROM lifecycle_abandon_journal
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

    public Mono<Set<String>> auditEvents(String repositoryId, String lifecycleSnapshotId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT event_kind FROM lifecycle_abandon_audit
                    WHERE repository_id = ? AND lifecycle_snapshot_id = ?
                    ORDER BY event_kind
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, lifecycleSnapshotId);
                try (ResultSet result = statement.executeQuery()) {
                    Set<String> events = new HashSet<>();
                    while (result.next()) events.add(result.getString(1));
                    return Set.copyOf(events);
                }
            }
        });
    }

    private BeginResult beginSynchronously(LifecycleAbandonIntent intent) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                Journal existing = loadJournal(
                        connection, intent.repositoryId(), intent.idempotencyKey());
                if (existing != null) {
                    requireFingerprint(existing, intent.requestFingerprint());
                    if (!existing.completed()) {
                        throw new IllegalStateException(
                                "RECOVERY_REQUIRED: lifecycle abandonment intent is open");
                    }
                    LifecycleAbandonCompletion completion = loadCompletion(connection, existing);
                    connection.commit();
                    return new Replay(completion);
                }
                try (PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO lifecycle_abandon_journal(
                            repository_id, idempotency_key, request_fingerprint, status, principal_id,
                            operation, instance, lifecycle_snapshot_id, binding_revision,
                            profile_family, profile_version, semantic_hash, source_ref, source_object_id)
                        VALUES (?, ?, ?, 'INTENT', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)) {
                    statement.setString(1, intent.repositoryId());
                    statement.setString(2, intent.idempotencyKey());
                    statement.setString(3, intent.requestFingerprint());
                    statement.setString(4, intent.principalId());
                    statement.setString(5, intent.operation());
                    statement.setString(6, intent.instance());
                    statement.setString(7, intent.lifecycleSnapshotId());
                    statement.setLong(8, intent.bindingRevision());
                    statement.setString(9, intent.profileFamily());
                    statement.setString(10, intent.profileVersion());
                    statement.setString(11, intent.semanticHash());
                    statement.setString(12, intent.sourceRef());
                    statement.setString(13, intent.expectedSourceObjectId());
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("Lifecycle abandonment intent was not persisted");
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
            LifecycleAbandonIntent intent,
            LifecycleAbandonSnapshot snapshot,
            LifecycleAbandonCompletion completion) throws SQLException {
        requireCompletionMatches(intent, snapshot, completion);
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try {
                insertTransition(connection, intent, snapshot);
                insertAudit(connection, intent, completion);
                insertRefEvidence(connection, completion, "BEFORE", completion.refsBefore());
                insertRefEvidence(connection, completion, "AFTER", completion.refsAfter());
                insertObjectEvidence(connection, completion, "BEFORE", completion.objectsBefore());
                insertObjectEvidence(connection, completion, "AFTER", completion.objectsAfter());
                insertExplanation(connection, completion);
                try (PreparedStatement statement = connection.prepareStatement("""
                        UPDATE lifecycle_abandon_journal SET
                            status = 'COMPLETED', expected_id_cas = ?, verified = ?,
                            source_object_readable = ?, lifecycle_state = ?, audit_event = ?,
                            cross_store_atomic = ?, git_execution_count = 1
                        WHERE repository_id = ? AND idempotency_key = ?
                          AND request_fingerprint = ? AND status = 'INTENT'
                        """)) {
                    statement.setInt(1, completion.expectedIdCas() ? 1 : 0);
                    statement.setInt(2, completion.verified() ? 1 : 0);
                    statement.setInt(3, completion.sourceObjectReadable() ? 1 : 0);
                    statement.setString(4, completion.lifecycleState());
                    statement.setString(5, completion.auditEvent());
                    statement.setInt(6, completion.crossStoreAtomic() ? 1 : 0);
                    statement.setString(7, intent.repositoryId());
                    statement.setString(8, intent.idempotencyKey());
                    statement.setString(9, intent.requestFingerprint());
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Durable lifecycle abandonment intent is unavailable for completion");
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        }
    }

    private static void insertTransition(
            Connection connection,
            LifecycleAbandonIntent intent,
            LifecycleAbandonSnapshot snapshot) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO lifecycle_abandon_transition(
                    repository_id, lifecycle_snapshot_id, start_operation, instance, lifecycle_ref,
                    from_state, to_state, origin_ref, source_object_id, idempotency_key)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', 'ABANDONED', ?, ?, ?)
                """)) {
            statement.setString(1, snapshot.repositoryId());
            statement.setString(2, snapshot.snapshotId());
            statement.setString(3, snapshot.startOperation());
            statement.setString(4, snapshot.instance());
            statement.setString(5, snapshot.lifecycleRef());
            statement.setString(6, snapshot.originRef());
            statement.setString(7, snapshot.recordedSourceObjectId());
            statement.setString(8, intent.idempotencyKey());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("ABANDONED lifecycle transition was not persisted");
            }
        }
    }

    private static void insertAudit(
            Connection connection,
            LifecycleAbandonIntent intent,
            LifecycleAbandonCompletion completion) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO lifecycle_abandon_audit(
                    repository_id, lifecycle_snapshot_id, idempotency_key, event_kind,
                    principal_id, operation, source_ref, source_object_id, request_fingerprint)
                VALUES (?, ?, ?, 'ABANDONED', ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, intent.repositoryId());
            statement.setString(2, intent.lifecycleSnapshotId());
            statement.setString(3, intent.idempotencyKey());
            statement.setString(4, intent.principalId());
            statement.setString(5, intent.operation());
            statement.setString(6, intent.sourceRef());
            statement.setString(7, intent.expectedSourceObjectId());
            statement.setString(8, completion.requestFingerprint());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("ABANDONED audit event was not persisted");
            }
        }
    }

    private static void requireCompletionMatches(
            LifecycleAbandonIntent intent,
            LifecycleAbandonSnapshot snapshot,
            LifecycleAbandonCompletion completion) {
        boolean exact = intent.repositoryId().equals(completion.repositoryId())
                && intent.idempotencyKey().equals(completion.idempotencyKey())
                && intent.requestFingerprint().equals(completion.requestFingerprint())
                && intent.lifecycleSnapshotId().equals(completion.lifecycleSnapshotId())
                && intent.sourceRef().equals(completion.sourceRef())
                && intent.expectedSourceObjectId().equals(completion.sourceObjectId())
                && intent.repositoryId().equals(snapshot.repositoryId())
                && intent.lifecycleSnapshotId().equals(snapshot.snapshotId())
                && intent.instance().equals(snapshot.instance())
                && intent.sourceRef().equals(snapshot.lifecycleRef())
                && intent.expectedSourceObjectId().equals(snapshot.recordedSourceObjectId())
                && "ABANDONED".equals(snapshot.state())
                && "ABANDONED".equals(completion.lifecycleState())
                && "ABANDONED".equals(completion.auditEvent())
                && completion.expectedIdCas() && completion.verified()
                && completion.sourceObjectReadable() && !completion.crossStoreAtomic();
        if (!exact) {
            throw new IllegalArgumentException(
                    "Lifecycle abandonment completion does not match durable intent");
        }
    }

    private static LifecycleAbandonSnapshot activeSnapshot(ResultSet result) throws SQLException {
        String repositoryId = result.getString("repository_id");
        String operation = result.getString("operation");
        String instance = result.getString("instance");
        String lifecycleRef = result.getString("lifecycle_ref");
        String originRef = result.getString("origin_ref");
        String sourceObjectId = result.getString("origin_object_id");
        return new LifecycleAbandonSnapshot(
                repositoryId,
                snapshotId(repositoryId, operation, instance, lifecycleRef, sourceObjectId),
                operation,
                instance,
                lifecycleRef,
                result.getString("state"),
                originRef,
                sourceObjectId);
    }

    private static LifecycleAbandonSnapshot loadTransition(
            Connection connection, String repositoryId, String snapshotId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM lifecycle_abandon_transition
                WHERE repository_id = ? AND lifecycle_snapshot_id = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, snapshotId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? new LifecycleAbandonSnapshot(
                        result.getString("repository_id"), result.getString("lifecycle_snapshot_id"),
                        result.getString("start_operation"), result.getString("instance"),
                        result.getString("lifecycle_ref"), result.getString("to_state"),
                        result.getString("origin_ref"), result.getString("source_object_id")) : null;
            }
        }
    }

    private static String snapshotId(
            String repositoryId,
            String operation,
            String instance,
            String lifecycleRef,
            String sourceObjectId) {
        String canonical = String.join("\u0000", repositoryId, operation, instance, lifecycleRef, sourceObjectId);
        try {
            return "sha256:" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static Journal loadJournal(
            Connection connection, String repositoryId, String idempotencyKey) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM lifecycle_abandon_journal
                WHERE repository_id = ? AND idempotency_key = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, idempotencyKey);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new Journal(
                        result.getString("repository_id"), result.getString("idempotency_key"),
                        result.getString("request_fingerprint"), result.getString("status"),
                        result.getString("lifecycle_snapshot_id"), result.getString("source_ref"),
                        result.getString("source_object_id"), result.getInt("expected_id_cas") == 1,
                        result.getInt("verified") == 1,
                        result.getInt("source_object_readable") == 1,
                        result.getString("lifecycle_state"), result.getString("audit_event"),
                        result.getInt("cross_store_atomic") == 1);
            }
        }
    }

    private static LifecycleAbandonCompletion loadCompletion(
            Connection connection, Journal row) throws SQLException {
        return new LifecycleAbandonCompletion(
                row.repositoryId(), row.idempotencyKey(), row.requestFingerprint(),
                row.lifecycleSnapshotId(), row.sourceRef(), row.sourceObjectId(),
                loadRefs(connection, row, "BEFORE"), loadRefs(connection, row, "AFTER"),
                loadObjects(connection, row, "BEFORE"), loadObjects(connection, row, "AFTER"),
                row.expectedIdCas(), row.verified(), row.sourceObjectReadable(),
                required(row.lifecycleState()), required(row.auditEvent()),
                loadExplanation(connection, row), row.crossStoreAtomic());
    }

    private static void insertRefEvidence(
            Connection connection,
            LifecycleAbandonCompletion completion,
            String stage,
            Map<String, String> refs) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO lifecycle_abandon_ref_evidence(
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
            LifecycleAbandonCompletion completion,
            String stage,
            Set<String> objects) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO lifecycle_abandon_object_evidence(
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

    private static void insertExplanation(
            Connection connection, LifecycleAbandonCompletion completion) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO lifecycle_abandon_explanation(
                    repository_id, idempotency_key, fact_name, fact_value)
                VALUES (?, ?, ?, ?)
                """)) {
            for (Map.Entry<String, String> fact : completion.explanation().entrySet()) {
                statement.setString(1, completion.repositoryId());
                statement.setString(2, completion.idempotencyKey());
                statement.setString(3, fact.getKey());
                statement.setString(4, fact.getValue());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static Map<String, String> loadRefs(
            Connection connection, Journal row, String stage) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT ref_name, object_id FROM lifecycle_abandon_ref_evidence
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
                SELECT object_id FROM lifecycle_abandon_object_evidence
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

    private static Map<String, String> loadExplanation(
            Connection connection, Journal row) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT fact_name, fact_value FROM lifecycle_abandon_explanation
                WHERE repository_id = ? AND idempotency_key = ? ORDER BY fact_name
                """)) {
            statement.setString(1, row.repositoryId());
            statement.setString(2, row.idempotencyKey());
            try (ResultSet result = statement.executeQuery()) {
                Map<String, String> facts = new HashMap<>();
                while (result.next()) facts.put(result.getString(1), result.getString(2));
                return Map.copyOf(facts);
            }
        }
    }

    private static void requireFingerprint(Journal row, String fingerprint) {
        if (!row.requestFingerprint().equals(fingerprint)) {
            throw new IllegalStateException(
                    "Lifecycle abandonment idempotency key conflicts with fingerprint");
        }
    }

    private static String required(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Completed lifecycle abandonment evidence is incomplete");
        }
        return value;
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("PRAGMA foreign_keys = ON");
            statement.executeUpdate("PRAGMA busy_timeout = 5000");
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
            String lifecycleSnapshotId,
            String sourceRef,
            String sourceObjectId,
            boolean expectedIdCas,
            boolean verified,
            boolean sourceObjectReadable,
            String lifecycleState,
            String auditEvent,
            boolean crossStoreAtomic) {
        boolean completed() { return "COMPLETED".equals(status); }
    }

    @FunctionalInterface
    private interface SqlCallable<T> { T call() throws SQLException; }
}
