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
import works.magrathea.git.governance.repository.application.CompatibleUpgradeAuditCompletion;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeAuditIntent;
import works.magrathea.git.governance.repository.application.CompatibleUpgradeAuditRecord;
import works.magrathea.git.governance.repository.application.PersistCompatibleUpgradeAuditPort;
import works.magrathea.git.governance.repository.application.PersistRequestProfileBindingDenialAuditPort;
import works.magrathea.git.governance.repository.application.ReauthorizeConfirmProfileUpgradePort;
import works.magrathea.git.governance.repository.application.ReauthorizeRequestProfileBindingPort;
import works.magrathea.git.governance.repository.application.RequestBindingRepositoryMetadata;
import works.magrathea.git.governance.repository.application.RequestProfileBindingDenialAudit;
import works.magrathea.git.governance.repository.application.ResolveRequestBindingRepositoryMetadataPort;
import works.magrathea.git.governance.repository.application.ResolveSemanticDiffAcknowledgementPort;
import works.magrathea.git.governance.repository.application.SemanticDiffAcknowledgement;

/**
 * Durable SQLite metadata, execution authorization, and denial-audit adapter for binding requests.
 * Blocking JDBC work is isolated on a dedicated bounded scheduler.
 */
public final class SqliteRequestProfileBindingStore
        implements ResolveRequestBindingRepositoryMetadataPort,
        ReauthorizeRequestProfileBindingPort,
        ReauthorizeConfirmProfileUpgradePort,
        ResolveSemanticDiffAcknowledgementPort,
        PersistCompatibleUpgradeAuditPort,
        PersistRequestProfileBindingDenialAuditPort,
        AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteRequestProfileBindingStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "request-profile-binding-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS request_profile_binding_authorization (
                            actor_id TEXT NOT NULL,
                            repository_id TEXT NOT NULL REFERENCES catalog_repository(repository_id),
                            allowed INTEGER NOT NULL CHECK (allowed IN (0, 1)),
                            PRIMARY KEY (actor_id, repository_id)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS request_profile_binding_denial_audit (
                            audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            canonical_path TEXT NOT NULL,
                            actor_id TEXT NOT NULL,
                            lifetime_family TEXT NOT NULL,
                            active_binding_revision INTEGER NOT NULL,
                            active_family TEXT NOT NULL,
                            active_version TEXT NOT NULL,
                            active_semantic_hash TEXT NOT NULL,
                            candidate_family TEXT NOT NULL,
                            candidate_version TEXT NOT NULL,
                            candidate_semantic_hash TEXT NOT NULL,
                            decision_code TEXT NOT NULL,
                            explanation TEXT NOT NULL
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS compatible_upgrade_acknowledgement (
                            actor_id TEXT NOT NULL,
                            repository_id TEXT NOT NULL REFERENCES catalog_repository(repository_id),
                            expected_binding_revision INTEGER NOT NULL,
                            current_semantic_hash TEXT NOT NULL,
                            candidate_semantic_hash TEXT NOT NULL,
                            PRIMARY KEY (actor_id, repository_id, expected_binding_revision,
                                current_semantic_hash, candidate_semantic_hash)
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS compatible_upgrade_audit (
                            audit_id TEXT PRIMARY KEY,
                            repository_id TEXT NOT NULL REFERENCES catalog_repository(repository_id),
                            canonical_path TEXT NOT NULL,
                            actor_id TEXT NOT NULL,
                            expected_binding_revision INTEGER NOT NULL,
                            current_semantic_hash TEXT NOT NULL,
                            candidate_family TEXT NOT NULL,
                            candidate_version TEXT NOT NULL,
                            candidate_semantic_hash TEXT NOT NULL,
                            status TEXT NOT NULL CHECK (status IN ('INTENT', 'COMPLETED')),
                            resulting_revision INTEGER,
                            resulting_family TEXT,
                            resulting_version TEXT,
                            resulting_semantic_hash TEXT,
                            decision_code TEXT
                        )
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<RequestBindingRepositoryMetadata> resolveRequestBindingMetadata(
            String canonicalPath) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT r.repository_id, r.canonical_path, g.lifetime_governance_family
                    FROM catalog_repository r
                    JOIN repository_governance_metadata g ON g.repository_id = r.repository_id
                    WHERE r.canonical_path = ?
                    """)) {
                statement.setString(1, canonicalPath);
                try (ResultSet result = statement.executeQuery()) {
                    if (!result.next()) {
                        return null;
                    }
                    return new RequestBindingRepositoryMetadata(
                            result.getString("repository_id"),
                            result.getString("canonical_path"),
                            result.getString("lifetime_governance_family"));
                }
            }
        });
    }

    @Override
    public Mono<Boolean> mayRequestProfileBinding(String actorId, String repositoryId) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT allowed FROM request_profile_binding_authorization
                    WHERE actor_id = ? AND repository_id = ?
                    """)) {
                statement.setString(1, actorId);
                statement.setString(2, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() && result.getInt("allowed") == 1;
                }
            }
        });
    }

    @Override
    public Mono<Boolean> mayConfirmProfileUpgrade(String actorId, String repositoryId) {
        return mayRequestProfileBinding(actorId, repositoryId);
    }

    @Override
    public Mono<SemanticDiffAcknowledgement> resolveSemanticDiffAcknowledgement(
            String actorId,
            String repositoryId,
            long expectedBindingRevision,
            String currentSemanticHash,
            String candidateSemanticHash) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT actor_id, repository_id, expected_binding_revision,
                           current_semantic_hash, candidate_semantic_hash
                    FROM compatible_upgrade_acknowledgement
                    WHERE actor_id = ? AND repository_id = ? AND expected_binding_revision = ?
                      AND current_semantic_hash = ? AND candidate_semantic_hash = ?
                    """)) {
                statement.setString(1, actorId);
                statement.setString(2, repositoryId);
                statement.setLong(3, expectedBindingRevision);
                statement.setString(4, currentSemanticHash);
                statement.setString(5, candidateSemanticHash);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? new SemanticDiffAcknowledgement(
                            result.getString("actor_id"),
                            result.getString("repository_id"),
                            result.getLong("expected_binding_revision"),
                            result.getString("current_semantic_hash"),
                            result.getString("candidate_semantic_hash")) : null;
                }
            }
        });
    }

    @Override
    public Mono<Void> beginCompatibleUpgrade(CompatibleUpgradeAuditIntent intent) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO compatible_upgrade_audit(
                        audit_id, repository_id, canonical_path, actor_id,
                        expected_binding_revision, current_semantic_hash,
                        candidate_family, candidate_version, candidate_semantic_hash, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'INTENT')
                    """)) {
                statement.setString(1, intent.auditId());
                statement.setString(2, intent.repositoryId());
                statement.setString(3, intent.canonicalPath());
                statement.setString(4, intent.actorId());
                statement.setLong(5, intent.expectedBindingRevision());
                statement.setString(6, intent.currentSemanticHash());
                statement.setString(7, intent.candidateFamily());
                statement.setString(8, intent.candidateVersion());
                statement.setString(9, intent.candidateSemanticHash());
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Compatible-upgrade audit intent was not persisted");
                }
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> completeCompatibleUpgrade(CompatibleUpgradeAuditCompletion completion) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    UPDATE compatible_upgrade_audit
                    SET status = 'COMPLETED', resulting_revision = ?, resulting_family = ?,
                        resulting_version = ?, resulting_semantic_hash = ?, decision_code = ?
                    WHERE audit_id = ? AND repository_id = ? AND status = 'INTENT'
                    """)) {
                statement.setLong(1, completion.binding().revision());
                statement.setString(2, completion.binding().family());
                statement.setString(3, completion.binding().version());
                statement.setString(4, completion.binding().semanticHash());
                statement.setString(5, completion.decisionCode());
                statement.setString(6, completion.auditId());
                statement.setString(7, completion.binding().repositoryId());
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Compatible-upgrade audit completion was not persisted");
                }
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> persistRequestProfileBindingDenial(RequestProfileBindingDenialAudit denial) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO request_profile_binding_denial_audit(
                        repository_id, canonical_path, actor_id, lifetime_family,
                        active_binding_revision, active_family, active_version, active_semantic_hash,
                        candidate_family, candidate_version, candidate_semantic_hash,
                        decision_code, explanation)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """)) {
                bindDenial(statement, denial);
                if (statement.executeUpdate() != 1) {
                    throw new SQLException("Profile binding denial audit was not persisted");
                }
            }
            return null;
        }).then();
    }

    /** Acceptance-visible authority setup through the same durable SQLite store. */
    public Mono<Void> grantRequester(String actorId, String repositoryId) {
        return setAuthorization(actorId, repositoryId, true);
    }

    /** Acceptance-visible revocation used to prove execution-time authorization semantics. */
    public Mono<Void> revokeRequester(String actorId, String repositoryId) {
        return setAuthorization(actorId, repositoryId, false);
    }

    /** Acceptance-visible setup through the same durable acknowledgement authority. */
    public Mono<Void> acknowledgeSemanticDiff(SemanticDiffAcknowledgement acknowledgement) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO compatible_upgrade_acknowledgement(
                        actor_id, repository_id, expected_binding_revision,
                        current_semantic_hash, candidate_semantic_hash)
                    VALUES (?, ?, ?, ?, ?)
                    """)) {
                statement.setString(1, acknowledgement.actorId());
                statement.setString(2, acknowledgement.repositoryId());
                statement.setLong(3, acknowledgement.expectedBindingRevision());
                statement.setString(4, acknowledgement.currentSemanticHash());
                statement.setString(5, acknowledgement.candidateSemanticHash());
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    /** Acceptance-visible durable upgrade audits ordered by insertion. */
    public Mono<List<CompatibleUpgradeAuditRecord>> findCompatibleUpgradeAudits(String repositoryId) {
        return blocking(() -> {
            List<CompatibleUpgradeAuditRecord> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM compatible_upgrade_audit
                    WHERE repository_id = ? ORDER BY rowid
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        CompatibleUpgradeAuditIntent intent = new CompatibleUpgradeAuditIntent(
                                result.getString("audit_id"),
                                result.getString("repository_id"),
                                result.getString("canonical_path"),
                                result.getString("actor_id"),
                                result.getLong("expected_binding_revision"),
                                result.getString("current_semantic_hash"),
                                result.getString("candidate_family"),
                                result.getString("candidate_version"),
                                result.getString("candidate_semantic_hash"));
                        long revision = result.getLong("resulting_revision");
                        audits.add(new CompatibleUpgradeAuditRecord(
                                intent,
                                result.getString("status"),
                                result.wasNull() ? null : revision,
                                result.getString("resulting_family"),
                                result.getString("resulting_version"),
                                result.getString("resulting_semantic_hash"),
                                result.getString("decision_code")));
                    }
                }
            }
            return List.copyOf(audits);
        });
    }

    /** Acceptance-visible durable denial evidence ordered by insertion. */
    public Mono<List<RequestProfileBindingDenialAudit>> findDenials(String repositoryId) {
        return blocking(() -> {
            List<RequestProfileBindingDenialAudit> denials = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM request_profile_binding_denial_audit
                    WHERE repository_id = ? ORDER BY audit_id
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        denials.add(decodeDenial(result));
                    }
                }
            }
            return List.copyOf(denials);
        });
    }

    private Mono<Void> setAuthorization(String actorId, String repositoryId, boolean allowed) {
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO request_profile_binding_authorization(actor_id, repository_id, allowed)
                    VALUES (?, ?, ?)
                    ON CONFLICT(actor_id, repository_id) DO UPDATE SET allowed = excluded.allowed
                    """)) {
                statement.setString(1, actorId);
                statement.setString(2, repositoryId);
                statement.setInt(3, allowed ? 1 : 0);
                statement.executeUpdate();
            }
            return null;
        }).then();
    }

    private static void bindDenial(
            PreparedStatement statement,
            RequestProfileBindingDenialAudit denial) throws SQLException {
        statement.setString(1, denial.repositoryId());
        statement.setString(2, denial.canonicalPath());
        statement.setString(3, denial.actorId());
        statement.setString(4, denial.lifetimeFamily());
        statement.setLong(5, denial.activeBindingRevision());
        statement.setString(6, denial.activeFamily());
        statement.setString(7, denial.activeVersion());
        statement.setString(8, denial.activeSemanticHash());
        statement.setString(9, denial.candidateFamily());
        statement.setString(10, denial.candidateVersion());
        statement.setString(11, denial.candidateSemanticHash());
        statement.setString(12, denial.decisionCode());
        statement.setString(13, denial.explanation());
    }

    private static RequestProfileBindingDenialAudit decodeDenial(ResultSet result)
            throws SQLException {
        return new RequestProfileBindingDenialAudit(
                result.getString("repository_id"),
                result.getString("canonical_path"),
                result.getString("actor_id"),
                result.getString("lifetime_family"),
                result.getLong("active_binding_revision"),
                result.getString("active_family"),
                result.getString("active_version"),
                result.getString("active_semantic_hash"),
                result.getString("candidate_family"),
                result.getString("candidate_version"),
                result.getString("candidate_semantic_hash"),
                result.getString("decision_code"),
                result.getString("explanation"));
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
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
    private interface SqlCallable<T> {
        T call() throws SQLException;
    }
}
