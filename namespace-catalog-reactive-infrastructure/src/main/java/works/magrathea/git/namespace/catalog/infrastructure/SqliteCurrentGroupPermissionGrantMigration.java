package works.magrathea.git.namespace.catalog.infrastructure;

import java.nio.file.Path;
import java.sql.DriverManager;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.namespace.catalog.application.CurrentGroupPermissionGrantMigration;

/** Runs the admitted Group-grant rebuild without initializing any other catalog schema. */
public final class SqliteCurrentGroupPermissionGrantMigration implements CurrentGroupPermissionGrantMigration, AutoCloseable {
    private final String jdbcUrl;
    private final Scheduler worker = Schedulers.newBoundedElastic(1, 4, "group-grant-migration");

    public SqliteCurrentGroupPermissionGrantMigration(Path database) {
        jdbcUrl = "jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=rw";
    }

    @Override
    public Mono<Outcome> migrate() {
        return Mono.fromCallable(() -> {
            try (var connection = DriverManager.getConnection(jdbcUrl); var sql = connection.createStatement()) {
                sql.execute("PRAGMA busy_timeout = 1000");
                sql.execute("PRAGMA foreign_keys = ON");
                return SqliteCurrentGroupPermissionGrantSchema.migrateExisting(connection);
            }
        }).subscribeOn(worker);
    }

    @Override
    public void close() {
        worker.dispose();
    }
}
