package works.magrathea.git.governance.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.PersistReceivePackPermissionDenialAuditPort;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.ReceivePackDenialOutcome;
import works.magrathea.git.governance.repository.application.ReceivePackPermissionDenialAudit;

/** Bounded-scheduler SQLite adapter for sanitized receive-pack permission denials. */
public final class SqliteReceivePackPermissionDenialAuditStore
        implements PersistReceivePackPermissionDenialAuditPort, AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteReceivePackPermissionDenialAuditStore(
            String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "governance-permission-denial-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS receive_pack_permission_denial_audit (
                            audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
                            outcome TEXT NOT NULL CHECK (outcome = 'DENIED_PERMISSION'),
                            repository_id TEXT NOT NULL,
                            actor_id TEXT NOT NULL,
                            principal_id TEXT NOT NULL,
                            invocation_kind TEXT NOT NULL
                                CHECK (invocation_kind = 'RAW_RECEIVE_PACK')
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS receive_pack_permission_denial_command (
                            audit_id INTEGER NOT NULL REFERENCES
                                receive_pack_permission_denial_audit(audit_id),
                            command_index INTEGER NOT NULL,
                            ref_name TEXT NOT NULL,
                            old_object_id TEXT NOT NULL,
                            new_object_id TEXT NOT NULL,
                            PRIMARY KEY (audit_id, command_index)
                        )
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Void> recordDeniedPermission(ReceivePackPermissionDenialAudit audit) {
        Objects.requireNonNull(audit, "audit");
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    long auditId = insertHeader(connection, audit);
                    insertCommands(connection, auditId, audit.commands());
                    connection.commit();
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
            return null;
        }).then();
    }

    /** Acceptance-visible durable records ordered by insertion. */
    public Mono<List<ReceivePackPermissionDenialAudit>> findByRepository(String repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            List<ReceivePackPermissionDenialAudit> audits = new ArrayList<>();
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT audit_id, outcome, repository_id, actor_id, principal_id, invocation_kind
                    FROM receive_pack_permission_denial_audit
                    WHERE repository_id = ?
                    ORDER BY audit_id
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        audits.add(new ReceivePackPermissionDenialAudit(
                                ReceivePackDenialOutcome.valueOf(result.getString("outcome")),
                                result.getString("repository_id"),
                                result.getString("actor_id"),
                                result.getString("principal_id"),
                                RawReceivePackInvocationKind.valueOf(
                                        result.getString("invocation_kind")),
                                loadCommands(connection, result.getLong("audit_id"))));
                    }
                }
            }
            return List.copyOf(audits);
        });
    }

    private static long insertHeader(
            Connection connection, ReceivePackPermissionDenialAudit audit) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO receive_pack_permission_denial_audit(
                    outcome, repository_id, actor_id, principal_id, invocation_kind)
                VALUES (?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, audit.outcome().name());
            statement.setString(2, audit.repositoryId());
            statement.setString(3, audit.actorId());
            statement.setString(4, audit.principalId());
            statement.setString(5, audit.invocationKind().name());
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Permission-denial audit header was not persisted");
            }
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Permission-denial audit identifier is unavailable");
                }
                return keys.getLong(1);
            }
        }
    }

    private static void insertCommands(
            Connection connection,
            long auditId,
            List<RawReceivePackRefCommand> commands) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO receive_pack_permission_denial_command(
                    audit_id, command_index, ref_name, old_object_id, new_object_id)
                VALUES (?, ?, ?, ?, ?)
                """)) {
            for (int index = 0; index < commands.size(); index++) {
                RawReceivePackRefCommand command = commands.get(index);
                statement.setLong(1, auditId);
                statement.setInt(2, index);
                statement.setString(3, command.refName());
                statement.setString(4, command.oldObjectId());
                statement.setString(5, command.newObjectId());
                statement.addBatch();
            }
            if (statement.executeBatch().length != commands.size()) {
                throw new SQLException("Permission-denial command audit was incomplete");
            }
        }
    }

    private static List<RawReceivePackRefCommand> loadCommands(
            Connection connection, long auditId) throws SQLException {
        List<RawReceivePackRefCommand> commands = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT ref_name, old_object_id, new_object_id
                FROM receive_pack_permission_denial_command
                WHERE audit_id = ?
                ORDER BY command_index
                """)) {
            statement.setLong(1, auditId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    commands.add(new RawReceivePackRefCommand(
                            result.getString("ref_name"),
                            result.getString("old_object_id"),
                            result.getString("new_object_id")));
                }
            }
        }
        return List.copyOf(commands);
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            return connection;
        } catch (SQLException failure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private static void rollbackPreservingOriginalFailure(
            Connection connection, SQLException originalFailure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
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
