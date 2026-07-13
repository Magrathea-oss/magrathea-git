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
import works.magrathea.git.governance.repository.application.PersistRawReceivePackDenialAuditPort;
import works.magrathea.git.governance.repository.application.RawReceivePackDenialAudit;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;

/** Durable transactional SQLite adapter for command-level raw receive-pack denial evidence. */
public final class SqliteRawReceivePackDenialAuditStore
        implements PersistRawReceivePackDenialAuditPort, AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteRawReceivePackDenialAuditStore(String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = jdbcUrl;
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-receive-pack-audit-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS raw_receive_pack_denial_audit (
                            audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            repository_id TEXT NOT NULL,
                            actor_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            invocation_kind TEXT NOT NULL CHECK (invocation_kind = 'RAW_RECEIVE_PACK'),
                            profile_family TEXT NOT NULL,
                            profile_version TEXT NOT NULL,
                            semantic_hash TEXT NOT NULL,
                            binding_revision INTEGER NOT NULL,
                            ref_name TEXT NOT NULL,
                            old_object_id TEXT NOT NULL,
                            new_object_id TEXT NOT NULL,
                            decision TEXT NOT NULL CHECK (decision IN ('ALLOW', 'DENY')),
                            diagnostic_code TEXT NOT NULL,
                            diagnostic_message TEXT NOT NULL
                        )
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> recordDeniedCommandSet(List<RawReceivePackDenialAudit> values) {
        List<RawReceivePackDenialAudit> audits = List.copyOf(values);
        if (audits.isEmpty() || audits.stream().noneMatch(value -> value.decision() == Decision.DENY)) {
            return Mono.error(new IllegalArgumentException(
                    "A denied command set audit must contain at least one denial"));
        }
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try (PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO raw_receive_pack_denial_audit(
                            repository_id, actor_id, principal_id, invocation_kind,
                            profile_family, profile_version, semantic_hash, binding_revision,
                            ref_name, old_object_id, new_object_id, decision,
                            diagnostic_code, diagnostic_message)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)) {
                    for (RawReceivePackDenialAudit audit : audits) {
                        bind(statement, audit);
                        statement.addBatch();
                    }
                    int[] changes = statement.executeBatch();
                    if (changes.length != audits.size()) {
                        throw new SQLException("Incomplete receive-pack denial audit batch");
                    }
                    connection.commit();
                } catch (SQLException failure) {
                    connection.rollback();
                    throw failure;
                }
            }
            return null;
        }).then();
    }

    /** Acceptance-visible durable records ordered by insertion. */
    public Mono<List<RawReceivePackDenialAudit>> findByRepository(String repositoryId) {
        return blocking(() -> {
            List<RawReceivePackDenialAudit> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT * FROM raw_receive_pack_denial_audit
                    WHERE repository_id = ? ORDER BY audit_id
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) audits.add(decode(result));
                }
            }
            return List.copyOf(audits);
        });
    }

    private static void bind(PreparedStatement statement, RawReceivePackDenialAudit value)
            throws SQLException {
        statement.setString(1, value.repositoryId());
        statement.setString(2, value.actorId());
        statement.setString(3, value.principalId());
        statement.setString(4, value.invocationKind().name());
        statement.setString(5, value.profileFamily());
        statement.setString(6, value.profileVersion());
        statement.setString(7, value.semanticHash());
        statement.setLong(8, value.bindingRevision());
        statement.setString(9, value.refName());
        statement.setString(10, value.oldObjectId());
        statement.setString(11, value.newObjectId());
        statement.setString(12, value.decision().name());
        statement.setString(13, value.diagnosticCode());
        statement.setString(14, value.diagnosticMessage());
    }

    private static RawReceivePackDenialAudit decode(ResultSet result) throws SQLException {
        return new RawReceivePackDenialAudit(
                result.getString("repository_id"), result.getString("actor_id"),
                result.getString("principal_id"),
                RawReceivePackInvocationKind.valueOf(result.getString("invocation_kind")),
                result.getString("profile_family"), result.getString("profile_version"),
                result.getString("semantic_hash"), result.getLong("binding_revision"),
                result.getString("ref_name"), result.getString("old_object_id"),
                result.getString("new_object_id"), Decision.valueOf(result.getString("decision")),
                result.getString("diagnostic_code"), result.getString("diagnostic_message"));
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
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
