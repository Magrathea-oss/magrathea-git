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
import works.magrathea.git.governance.repository.application.BeginDisposableRebuildPort;
import works.magrathea.git.governance.repository.application.CompleteDisposableRebuildPort;
import works.magrathea.git.governance.repository.application.DisposableRebuildCompletion;
import works.magrathea.git.governance.repository.application.DisposableRebuildIntent;
import works.magrathea.git.governance.repository.application.LoadCurrentDisposableStatePort;
import works.magrathea.git.governance.repository.application.LoadDisposableRebuildCompletionPort;
import works.magrathea.git.governance.repository.application.ResolveDisposableRebuildAuthorizationPort;

/**
 * Durable SQLite adapter for disposable ref lifecycle state, current authorization,
 * lifecycle journal (intent/completion), and fingerprint conflict detection.
 * JDBC runs on a bounded scheduler with WAL journal mode.
 */
public final class SqliteDisposableRebuildStore implements
        LoadCurrentDisposableStatePort,
        ResolveDisposableRebuildAuthorizationPort,
        BeginDisposableRebuildPort,
        CompleteDisposableRebuildPort,
        LoadDisposableRebuildCompletionPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteDisposableRebuildStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(threadCap, queueCap, "governance-disposable-rebuild-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS disposable_lifecycle (
                            repository_id TEXT NOT NULL PRIMARY KEY,
                            disposable_ref TEXT NOT NULL,
                            disposable_tip TEXT NOT NULL,
                            base_ref TEXT NOT NULL,
                            base_tip TEXT NOT NULL,
                            review_evidence TEXT NOT NULL
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS disposable_rebuild_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS disposable_rebuild_intent (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            disposable_ref TEXT NOT NULL,
                            expected_disposable_object_id TEXT NOT NULL,
                            exact_base_ref TEXT NOT NULL,
                            expected_base_object_id TEXT NOT NULL,
                            replacement_tip TEXT NOT NULL,
                            review_evidence TEXT NOT NULL,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')),
                            PRIMARY KEY(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS disposable_rebuild_completion (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            disposable_ref TEXT NOT NULL,
                            old_object_id TEXT NOT NULL,
                            new_object_id TEXT NOT NULL,
                            base_ref TEXT NOT NULL,
                            replacement_tip TEXT NOT NULL,
                            atomic_ref_update INTEGER NOT NULL,
                            conforms_to_same_profile INTEGER NOT NULL,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')),
                            PRIMARY KEY(repository_id, idempotency_key),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES disposable_rebuild_intent(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS disposable_rebuild_journal (
                            journal_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            disposable_ref TEXT NOT NULL,
                            old_object_id TEXT NOT NULL,
                            new_object_id TEXT NOT NULL,
                            base_ref TEXT NOT NULL,
                            replacement_tip TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            atomic_ref_update INTEGER NOT NULL,
                            conforms_to_same_profile INTEGER NOT NULL,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now'))
                        )
                        """);
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for durable disposable lifecycle facts. */
    public Mono<Void> createDisposableLifecycle(
            String repositoryId,
            String disposableRef,
            String disposableTip,
            String baseRef,
            String baseTip,
            String reviewEvidence) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO disposable_lifecycle(
                        repository_id, disposable_ref, disposable_tip,
                        base_ref, base_tip, review_evidence)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, disposableRef);
                statement.setString(3, disposableTip);
                statement.setString(4, baseRef);
                statement.setString(5, baseTip);
                statement.setString(6, reviewEvidence);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for current rebuild permission. */
    public Mono<Void> setRebuildPermission(String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO disposable_rebuild_permission(repository_id, principal_id, allowed)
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
    public Mono<LoadCurrentDisposableStatePort.Snapshot> load(String repositoryId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM disposable_lifecycle WHERE repository_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) return null;
                    return new LoadCurrentDisposableStatePort.Snapshot(
                            result.getString("repository_id"),
                            result.getString("disposable_ref"),
                            result.getString("disposable_tip"),
                            result.getString("base_ref"),
                            result.getString("base_tip"),
                            result.getString("review_evidence"));
                }
            }
        });
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM disposable_rebuild_permission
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
    public Mono<BeginDisposableRebuildPort.Result> begin(DisposableRebuildIntent intent) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    // Check for existing intent with same key
                    try (PreparedStatement check = connection.prepareStatement("""
                            SELECT request_fingerprint FROM disposable_rebuild_intent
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
                                DisposableRebuildCompletion completion = loadCompletionSynchronously(
                                        connection, intent.repositoryId(), intent.idempotencyKey());
                                if (completion == null) {
                                    throw new IllegalStateException(
                                            "Existing intent without completion — RECOVERY_REQUIRED");
                                }
                                connection.commit();
                                return new BeginDisposableRebuildPort.Replay(completion);
                            }
                        }
                    }
                    // Insert new intent
                    try (PreparedStatement insert = connection.prepareStatement("""
                            INSERT INTO disposable_rebuild_intent(
                                repository_id, idempotency_key, request_fingerprint, principal_id,
                                binding_revision, profile_family, profile_version, semantic_hash,
                                disposable_ref, expected_disposable_object_id, exact_base_ref,
                                expected_base_object_id, replacement_tip, review_evidence)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)) {
                        insert.setString(1, intent.repositoryId());
                        insert.setString(2, intent.idempotencyKey());
                        insert.setString(3, intent.requestFingerprint());
                        insert.setString(4, intent.principalId());
                        insert.setLong(5, intent.bindingRevision());
                        insert.setString(6, intent.profileFamily());
                        insert.setString(7, intent.profileVersion());
                        insert.setString(8, intent.semanticHash());
                        insert.setString(9, intent.disposableRef());
                        insert.setString(10, intent.expectedDisposableObjectId());
                        insert.setString(11, intent.exactBaseRef());
                        insert.setString(12, intent.expectedBaseObjectId());
                        insert.setString(13, intent.replacementTip());
                        insert.setString(14, intent.reviewEvidence());
                        insert.executeUpdate();
                    }
                    connection.commit();
                    return new BeginDisposableRebuildPort.Started(intent);
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<Void> complete(DisposableRebuildIntent intent, DisposableRebuildCompletion completion) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement insert = connection.prepareStatement("""
                            INSERT INTO disposable_rebuild_completion(
                                repository_id, idempotency_key, request_fingerprint,
                                disposable_ref, old_object_id, new_object_id,
                                base_ref, replacement_tip,
                                atomic_ref_update, conforms_to_same_profile)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)) {
                        insert.setString(1, completion.repositoryId());
                        insert.setString(2, completion.idempotencyKey());
                        insert.setString(3, completion.requestFingerprint());
                        insert.setString(4, completion.disposableRef());
                        insert.setString(5, completion.oldObjectId());
                        insert.setString(6, completion.newObjectId());
                        insert.setString(7, completion.baseRef());
                        insert.setString(8, completion.replacementTip());
                        insert.setInt(9, completion.atomicRefUpdate() ? 1 : 0);
                        insert.setInt(10, completion.conformsToSameCompiledProfile() ? 1 : 0);
                        insert.executeUpdate();
                    }
                    // Journal entry
                    try (PreparedStatement journal = connection.prepareStatement("""
                            INSERT INTO disposable_rebuild_journal(
                                repository_id, disposable_ref, old_object_id, new_object_id,
                                base_ref, replacement_tip, principal_id, binding_revision,
                                profile_family, profile_version, semantic_hash,
                                atomic_ref_update, conforms_to_same_profile)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)) {
                        journal.setString(1, completion.repositoryId());
                        journal.setString(2, completion.disposableRef());
                        journal.setString(3, completion.oldObjectId());
                        journal.setString(4, completion.newObjectId());
                        journal.setString(5, completion.baseRef());
                        journal.setString(6, completion.replacementTip());
                        journal.setString(7, intent.principalId());
                        journal.setLong(8, intent.bindingRevision());
                        journal.setString(9, intent.profileFamily());
                        journal.setString(10, intent.profileVersion());
                        journal.setString(11, intent.semanticHash());
                        journal.setInt(12, completion.atomicRefUpdate() ? 1 : 0);
                        journal.setInt(13, completion.conformsToSameCompiledProfile() ? 1 : 0);
                        journal.executeUpdate();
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
    public Mono<DisposableRebuildCompletion> find(String repositoryId, String idempotencyKey,
            String requestFingerprint) {
        return blocking(() -> {
            try (Connection connection = open()) {
                // Verify fingerprint matches
                try (PreparedStatement check = connection.prepareStatement("""
                        SELECT request_fingerprint FROM disposable_rebuild_intent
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

    /** Acceptance-visible lifecycle journal entries ordered by insertion. */
    public Mono<List<JournalEntry>> findJournalEntries(String repositoryId) {
        return blocking(() -> {
            List<JournalEntry> entries = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM disposable_rebuild_journal
                    WHERE repository_id = ? ORDER BY journal_id
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        entries.add(new JournalEntry(
                                result.getLong("journal_id"),
                                result.getString("repository_id"),
                                result.getString("disposable_ref"),
                                result.getString("old_object_id"),
                                result.getString("new_object_id"),
                                result.getString("base_ref"),
                                result.getString("replacement_tip"),
                                result.getString("principal_id"),
                                result.getLong("binding_revision"),
                                result.getString("profile_family"),
                                result.getString("profile_version"),
                                result.getString("semantic_hash"),
                                result.getInt("atomic_ref_update") == 1,
                                result.getInt("conforms_to_same_profile") == 1));
                    }
                }
            }
            return List.copyOf(entries);
        });
    }

    private DisposableRebuildCompletion loadCompletionSynchronously(
            Connection connection, String repositoryId, String idempotencyKey) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM disposable_rebuild_completion
                WHERE repository_id = ? AND idempotency_key = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, idempotencyKey);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new DisposableRebuildCompletion(
                        result.getString("repository_id"),
                        result.getString("idempotency_key"),
                        result.getString("request_fingerprint"),
                        result.getString("disposable_ref"),
                        result.getString("old_object_id"),
                        result.getString("new_object_id"),
                        result.getString("base_ref"),
                        result.getString("replacement_tip"),
                        result.getInt("atomic_ref_update") == 1,
                        result.getInt("conforms_to_same_profile") == 1,
                        List.of());
            }
        }
    }

    public record JournalEntry(
            long journalId,
            String repositoryId,
            String disposableRef,
            String oldObjectId,
            String newObjectId,
            String baseRef,
            String replacementTip,
            String principalId,
            long bindingRevision,
            String profileFamily,
            String profileVersion,
            String semanticHash,
            boolean atomicRefUpdate,
            boolean conformsToSameCompiledProfile) { }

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
