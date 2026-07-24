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
import works.magrathea.git.governance.repository.application.BeginTagSigningPort;
import works.magrathea.git.governance.repository.application.CompleteTagSigningPort;
import works.magrathea.git.governance.repository.application.LoadCurrentTagSigningStatePort;
import works.magrathea.git.governance.repository.application.LoadTagSigningCompletionPort;
import works.magrathea.git.governance.repository.application.ResolveTagSigningAuthorizationPort;
import works.magrathea.git.governance.repository.application.TagSigningCompletion;
import works.magrathea.git.governance.repository.application.TagSigningIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagDecisionEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;

/**
 * Durable SQLite adapter for tag signing lifecycle state, current authorization,
 * lifecycle journal (intent/completion), and fingerprint conflict detection.
 * JDBC runs on a bounded scheduler with WAL journal mode.
 */
public final class SqliteTagSigningStore implements
        LoadCurrentTagSigningStatePort,
        ResolveTagSigningAuthorizationPort,
        BeginTagSigningPort,
        CompleteTagSigningPort,
        LoadTagSigningCompletionPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteTagSigningStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-tag-signing-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tag_signing_state (
                            repository_id TEXT NOT NULL PRIMARY KEY,
                            tag_signing_mode TEXT NOT NULL
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tag_signing_permission (
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY(repository_id, principal_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tag_signing_intent (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            chosen_tag_mode TEXT NOT NULL,
                            provider_available INTEGER NOT NULL,
                            provider_id TEXT NOT NULL,
                            provider_version TEXT NOT NULL,
                            immutable_trust_input TEXT NOT NULL,
                            trust_versions TEXT NOT NULL,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')),
                            PRIMARY KEY(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tag_signing_completion (
                            repository_id TEXT NOT NULL,
                            idempotency_key TEXT NOT NULL,
                            request_fingerprint TEXT NOT NULL,
                            decision TEXT NOT NULL,
                            explanation_facts TEXT NOT NULL,
                            decision_evidence_provider_id TEXT,
                            decision_evidence_provider_version TEXT,
                            decision_evidence_immutable_trust_input TEXT,
                            decision_evidence_trust_versions TEXT,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now')),
                            PRIMARY KEY(repository_id, idempotency_key),
                            FOREIGN KEY(repository_id, idempotency_key)
                                REFERENCES tag_signing_intent(repository_id, idempotency_key)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS tag_signing_journal (
                            journal_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            chosen_tag_mode TEXT NOT NULL,
                            decision TEXT NOT NULL,
                            provider_available INTEGER NOT NULL,
                            provider_id TEXT NOT NULL,
                            provider_version TEXT NOT NULL,
                            immutable_trust_input TEXT NOT NULL,
                            trust_versions TEXT NOT NULL,
                            created_at INTEGER NOT NULL DEFAULT (strftime('%s','now'))
                        )
                        """);
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for durable tag signing state facts. */
    public Mono<Void> createTagSigningState(
            String repositoryId,
            TagSigningMode tagSigningMode) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT OR REPLACE INTO tag_signing_state(repository_id, tag_signing_mode)
                    VALUES (?, ?)
                    """)) {
                statement.setString(1, repositoryId);
                statement.setString(2, tagSigningMode.name());
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    /** Acceptance/setup boundary for current tag signing permission. */
    public Mono<Void> setTagSigningPermission(
            String repositoryId, String principalId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO tag_signing_permission(repository_id, principal_id, allowed)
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
    public Mono<LoadCurrentTagSigningStatePort.Snapshot> load(String repositoryId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM tag_signing_state WHERE repository_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) return null;
                    String modeStr = result.getString("tag_signing_mode");
                    TagSigningMode mode;
                    try {
                        mode = TagSigningMode.valueOf(modeStr);
                    } catch (IllegalArgumentException e) {
                        throw new IllegalStateException(
                                "Unrecognized tag signing mode in database: " + modeStr);
                    }
                    return new LoadCurrentTagSigningStatePort.Snapshot(
                            result.getString("repository_id"), mode);
                }
            }
        });
    }

    @Override
    public Mono<Boolean> isAuthorized(String repositoryId, String principalId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM tag_signing_permission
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
    public Mono<BeginTagSigningPort.Result> begin(TagSigningIntent intent) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    // Check for existing intent with same key
                    try (PreparedStatement check = connection.prepareStatement("""
                            SELECT request_fingerprint FROM tag_signing_intent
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
                                TagSigningCompletion completion = loadCompletionSynchronously(
                                        connection, intent.repositoryId(), intent.idempotencyKey());
                                if (completion == null) {
                                    throw new IllegalStateException(
                                            "Existing intent without completion — RECOVERY_REQUIRED");
                                }
                                connection.commit();
                                return new BeginTagSigningPort.Replay(completion);
                            }
                        }
                    }
                    // Insert new intent
                    try (PreparedStatement insert = connection.prepareStatement("""
                            INSERT INTO tag_signing_intent(
                                repository_id, idempotency_key, request_fingerprint, principal_id,
                                binding_revision, profile_family, profile_version, semantic_hash,
                                chosen_tag_mode, provider_available, provider_id,
                                provider_version, immutable_trust_input, trust_versions)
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
                        insert.setString(9, intent.chosenTagMode().name());
                        insert.setInt(10, intent.providerAvailable() ? 1 : 0);
                        insert.setString(11, intent.providerId());
                        insert.setString(12, intent.providerVersion());
                        insert.setString(13, intent.immutableTrustInput());
                        insert.setString(14, String.join(",", intent.trustVersions()));
                        insert.executeUpdate();
                    }
                    connection.commit();
                    return new BeginTagSigningPort.Started(intent);
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
        });
    }

    @Override
    public Mono<Void> complete(TagSigningIntent intent, TagSigningCompletion completion) {
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement insert = connection.prepareStatement("""
                            INSERT INTO tag_signing_completion(
                                repository_id, idempotency_key, request_fingerprint,
                                decision, explanation_facts,
                                decision_evidence_provider_id, decision_evidence_provider_version,
                                decision_evidence_immutable_trust_input,
                                decision_evidence_trust_versions)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)) {
                        insert.setString(1, completion.repositoryId());
                        insert.setString(2, completion.idempotencyKey());
                        insert.setString(3, completion.requestFingerprint());
                        insert.setString(4, completion.decision().name());
                        insert.setString(5, String.join("|", completion.explanationFacts()));
                        Optional<TagDecisionEvidence> evidence = completion.decisionEvidence();
                        if (evidence.isPresent()) {
                            TagDecisionEvidence ev = evidence.get();
                            insert.setString(6, ev.providerId());
                            insert.setString(7, ev.providerVersion());
                            insert.setString(8, ev.immutableTrustInput());
                            insert.setString(9, String.join(",", ev.trustVersions()));
                        } else {
                            insert.setString(6, null);
                            insert.setString(7, null);
                            insert.setString(8, null);
                            insert.setString(9, null);
                        }
                        insert.executeUpdate();
                    }
                    // Journal entry
                    try (PreparedStatement journal = connection.prepareStatement("""
                            INSERT INTO tag_signing_journal(
                                repository_id, principal_id, binding_revision,
                                profile_family, profile_version, semantic_hash,
                                chosen_tag_mode, decision, provider_available,
                                provider_id, provider_version,
                                immutable_trust_input, trust_versions)
                            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """)) {
                        journal.setString(1, completion.repositoryId());
                        journal.setString(2, intent.principalId());
                        journal.setLong(3, intent.bindingRevision());
                        journal.setString(4, intent.profileFamily());
                        journal.setString(5, intent.profileVersion());
                        journal.setString(6, intent.semanticHash());
                        journal.setString(7, intent.chosenTagMode().name());
                        journal.setString(8, completion.decision().name());
                        journal.setInt(9, intent.providerAvailable() ? 1 : 0);
                        journal.setString(10, intent.providerId());
                        journal.setString(11, intent.providerVersion());
                        journal.setString(12, intent.immutableTrustInput());
                        journal.setString(13, String.join(",", intent.trustVersions()));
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
    public Mono<TagSigningCompletion> find(String repositoryId, String idempotencyKey,
            String requestFingerprint) {
        return blocking(() -> {
            try (Connection connection = open()) {
                // Verify fingerprint matches
                try (PreparedStatement check = connection.prepareStatement("""
                        SELECT request_fingerprint FROM tag_signing_intent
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
                    SELECT * FROM tag_signing_journal
                    WHERE repository_id = ? ORDER BY journal_id
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        entries.add(new JournalEntry(
                                result.getLong("journal_id"),
                                result.getString("repository_id"),
                                result.getString("principal_id"),
                                result.getLong("binding_revision"),
                                result.getString("profile_family"),
                                result.getString("profile_version"),
                                result.getString("semantic_hash"),
                                TagSigningMode.valueOf(result.getString("chosen_tag_mode")),
                                Decision.valueOf(result.getString("decision")),
                                result.getInt("provider_available") == 1,
                                result.getString("provider_id"),
                                result.getString("provider_version"),
                                result.getString("immutable_trust_input"),
                                List.of(result.getString("trust_versions").split(","))));
                    }
                }
            }
            return List.copyOf(entries);
        });
    }

    private TagSigningCompletion loadCompletionSynchronously(
            Connection connection, String repositoryId, String idempotencyKey) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT * FROM tag_signing_completion
                WHERE repository_id = ? AND idempotency_key = ?
                """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, idempotencyKey);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                Decision decision = Decision.valueOf(result.getString("decision"));
                String factsStr = result.getString("explanation_facts");
                List<String> facts = factsStr.isEmpty()
                        ? List.of()
                        : List.of(factsStr.split("\\|"));
                String evidenceProviderId = result.getString("decision_evidence_provider_id");
                String evidenceProviderVersion = result.getString("decision_evidence_provider_version");
                String evidenceTrustInput = result.getString("decision_evidence_immutable_trust_input");
                String evidenceTrustVersions = result.getString("decision_evidence_trust_versions");
                Optional<TagDecisionEvidence> evidence = evidenceProviderId != null
                        ? Optional.of(new TagDecisionEvidence(
                                evidenceProviderId,
                                evidenceProviderVersion,
                                evidenceTrustInput,
                                List.of(evidenceTrustVersions.split(","))))
                        : Optional.empty();
                return new TagSigningCompletion(
                        result.getString("repository_id"),
                        result.getString("idempotency_key"),
                        result.getString("request_fingerprint"),
                        decision, facts, evidence);
            }
        }
    }

    public record JournalEntry(
            long journalId,
            String repositoryId,
            String principalId,
            long bindingRevision,
            String profileFamily,
            String profileVersion,
            String semanticHash,
            TagSigningMode chosenTagMode,
            Decision decision,
            boolean providerAvailable,
            String providerId,
            String providerVersion,
            String immutableTrustInput,
            List<String> trustVersions) { }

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
