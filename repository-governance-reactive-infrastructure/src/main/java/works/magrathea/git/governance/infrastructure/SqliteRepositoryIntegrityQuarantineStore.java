package works.magrathea.git.governance.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.repository.application.RepositoryIntegrityQuarantineEvidence;
import works.magrathea.git.governance.repository.application.RepositoryIntegrityQuarantinePort;

/** Dedicated SQLite integrity fence; it is deliberately separate from Namespace Catalog state. */
public final class SqliteRepositoryIntegrityQuarantineStore
        implements RepositoryIntegrityQuarantinePort, AutoCloseable {

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteRepositoryIntegrityQuarantineStore(
            String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "repository-integrity-quarantine-sqlite");
    }

    public Mono<Void> initialize() {
        return blocking(() -> {
            try (Connection connection = open(); Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS repository_integrity_quarantine (
                            repository_id TEXT PRIMARY KEY,
                            state TEXT NOT NULL CHECK (state = 'QUARANTINED')
                        )
                        """);
                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS repository_integrity_quarantine_evidence (
                            repository_id TEXT PRIMARY KEY REFERENCES
                                repository_integrity_quarantine(repository_id),
                            attempt_id TEXT NOT NULL UNIQUE,
                            operator_code TEXT NOT NULL,
                            verification_stage TEXT NOT NULL,
                            pinned_authority_commit TEXT NOT NULL,
                            occurred_at TEXT NOT NULL
                        )
                        """);
            }
            return null;
        }).then();
    }

    @Override
    public Mono<Boolean> isQuarantined(String repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return blocking(() -> {
            try (Connection connection = open(); PreparedStatement statement = connection.prepareStatement("""
                    SELECT 1 FROM repository_integrity_quarantine
                    WHERE repository_id = ? AND state = 'QUARANTINED'
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    return result.next();
                }
            }
        });
    }

    @Override
    public Mono<Void> activate(RepositoryIntegrityQuarantineEvidence evidence) {
        Objects.requireNonNull(evidence, "evidence");
        return blocking(() -> {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement fence = connection.prepareStatement("""
                            INSERT OR IGNORE INTO repository_integrity_quarantine(repository_id, state)
                            VALUES (?, 'QUARANTINED')
                            """)) {
                        fence.setString(1, evidence.repositoryId());
                        fence.executeUpdate();
                    }
                    try (PreparedStatement operatorEvidence = connection.prepareStatement("""
                            INSERT OR IGNORE INTO repository_integrity_quarantine_evidence(
                                repository_id, attempt_id, operator_code, verification_stage,
                                pinned_authority_commit, occurred_at)
                            VALUES (?, ?, ?, ?, ?, ?)
                            """)) {
                        operatorEvidence.setString(1, evidence.repositoryId());
                        operatorEvidence.setString(2, evidence.attemptId());
                        operatorEvidence.setString(3, evidence.operatorCode());
                        operatorEvidence.setString(4, evidence.verificationStage());
                        operatorEvidence.setString(5, evidence.pinnedAuthorityCommit());
                        operatorEvidence.setString(6, evidence.occurredAt().toString());
                        operatorEvidence.executeUpdate();
                    }
                    connection.commit();
                } catch (SQLException failure) {
                    rollbackPreservingOriginalFailure(connection, failure);
                    throw failure;
                }
            }
            return null;
        }).then();
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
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
