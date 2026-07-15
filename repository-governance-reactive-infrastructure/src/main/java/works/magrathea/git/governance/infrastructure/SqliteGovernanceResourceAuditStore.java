package works.magrathea.git.governance.infrastructure;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.AuditPort;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.AuditRecord;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Context;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Outcome;

/** Durable SQLite resource-result audit containing only bounded canonical evidence. */
public final class SqliteGovernanceResourceAuditStore implements AuditPort, AutoCloseable {

    private static final String CREATE_TABLE = """
            CREATE TABLE IF NOT EXISTS governance_resource_audit (
                sequence INTEGER PRIMARY KEY AUTOINCREMENT,
                limit_set_id TEXT NOT NULL,
                limit_set_hash TEXT NOT NULL,
                bound_id TEXT NOT NULL,
                configured_limit INTEGER NOT NULL,
                observed_counter INTEGER,
                context TEXT NOT NULL,
                result TEXT NOT NULL
            )
            """;
    private static final String INSERT = """
            INSERT INTO governance_resource_audit (
                limit_set_id, limit_set_hash, bound_id, configured_limit,
                observed_counter, context, result)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String SELECT_ALL = """
            SELECT limit_set_id, limit_set_hash, bound_id, configured_limit,
                   observed_counter, context, result
              FROM governance_resource_audit
             ORDER BY sequence
            """;

    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteGovernanceResourceAuditStore(Path database) {
        Objects.requireNonNull(database, "database");
        try {
            Path parent = database.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot prepare governance audit directory", exception);
        }
        jdbcUrl = "jdbc:sqlite:" + database.toAbsolutePath();
        scheduler = Schedulers.newBoundedElastic(1, 64, "governance-resource-audit");
        initialize();
    }

    @Override
    public Mono<Void> append(AuditRecord record) {
        Objects.requireNonNull(record, "record");
        return blocking(() -> {
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                    PreparedStatement statement = connection.prepareStatement(INSERT)) {
                statement.setString(1, record.limitSetId());
                statement.setString(2, record.limitSetHash());
                statement.setString(3, record.boundId());
                statement.setLong(4, record.configuredLimit());
                if (record.observedCounter().isPresent()) {
                    statement.setLong(5, record.observedCounter().getAsLong());
                } else {
                    statement.setNull(5, Types.BIGINT);
                }
                statement.setString(6, record.context().name());
                statement.setString(7, record.result().name());
                statement.executeUpdate();
                return true;
            }
        }).then();
    }

    @Override
    public Mono<List<AuditRecord>> loadAll() {
        return blocking(() -> {
            List<AuditRecord> records = new ArrayList<>();
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                    PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
                    ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    long observed = rows.getLong("observed_counter");
                    OptionalLong safeObserved = rows.wasNull()
                            ? OptionalLong.empty()
                            : OptionalLong.of(observed);
                    records.add(new AuditRecord(
                            rows.getString("limit_set_id"),
                            rows.getString("limit_set_hash"),
                            rows.getString("bound_id"),
                            rows.getLong("configured_limit"),
                            safeObserved,
                            Context.valueOf(rows.getString("context")),
                            Outcome.valueOf(rows.getString("result"))));
                }
            }
            return List.copyOf(records);
        });
    }

    private void initialize() {
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
                PreparedStatement statement = connection.prepareStatement(CREATE_TABLE)) {
            statement.execute();
        } catch (Exception exception) {
            throw new IllegalStateException("Cannot initialize governance resource audit", exception);
        }
    }

    private <T> Mono<T> blocking(CheckedSupplier<T> supplier) {
        return Mono.fromCallable(supplier::get).subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
