package works.magrathea.git.namespace.catalog.infrastructure;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.repository.application.PendingOnlineVanillaRepositoryReconciliationPort;

/**
 * Bounded SQLite query adapter for one {@code REQ-REPO-008/010} cycle candidate.
 *
 * <p>The source is the existing VANILLA creation WAL/idempotency/exact-result store. Every query is
 * read-only, key-only, cold, and deterministic; this adapter is not a scheduler, event store,
 * outbox, projection worker, audit store, or in-memory recovery queue.</p>
 */
public final class SqlitePendingOnlineVanillaRepositoryReconciliationAdapter
        implements PendingOnlineVanillaRepositoryReconciliationPort, AutoCloseable {

    private static final int BUSY_TIMEOUT_MILLISECONDS = 5_000;

    static final String PENDING_CANDIDATE_SQL = """
            SELECT idempotency_key
            FROM vanilla_repository_creation_wal
                 INDEXED BY vanilla_repository_creation_reconciliation
            WHERE contract_version = 1
              AND repository_kind = 'VANILLA'
              AND status = 'INTENT'
              AND result_repository_state = 'RECOVERY_REQUIRED'
              AND revision = 1
              AND blocked_reason IS NULL
            ORDER BY repository_id ASC, idempotency_key ASC
            LIMIT 1
            """;

    private final String jdbcUrl;
    private final Scheduler blockingScheduler;

    public SqlitePendingOnlineVanillaRepositoryReconciliationAdapter(
            String jdbcUrl, int threadCap, int queueCap) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        if (threadCap < 1 || queueCap < 1) {
            throw new IllegalArgumentException("SQLite scheduler bounds must be positive");
        }
        this.blockingScheduler = Schedulers.newBoundedElastic(
                threadCap,
                queueCap,
                "pending-online-vanilla-reconciliation-sqlite");
    }

    @Override
    public Mono<Candidate> findNextCandidate() {
        return Mono.fromCallable(this::queryNextCandidate)
                .subscribeOn(blockingScheduler);
    }

    private Candidate queryNextCandidate() throws SQLException {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement(
                        PENDING_CANDIDATE_SQL);
                ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
                return null;
            }
            Candidate candidate = new Candidate(canonicalUuid(result.getString(1)));
            if (result.next()) {
                throw new SQLException("Bounded reconciliation query returned more than one row");
            }
            return candidate;
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA busy_timeout = " + BUSY_TIMEOUT_MILLISECONDS);
            }
            return connection;
        } catch (SQLException | RuntimeException failure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private static UUID canonicalUuid(String raw) {
        UUID parsed = UUID.fromString(raw);
        if (!parsed.toString().equals(raw)) {
            throw new IllegalArgumentException("Non-canonical reconciliation key");
        }
        return parsed;
    }

    @Override
    public void close() {
        blockingScheduler.dispose();
    }
}
