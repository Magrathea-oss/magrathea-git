package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.application.CurrentGroupPermissionGrantMigration;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteCurrentGroupPermissionGrantMigration;

/** OS-local entry point for converting existing Group grants before runtime starts. */
final class CatalogGroupGrantMigrationCommand {
    private CatalogGroupGrantMigrationCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path directory;
        try {
            if (args.length != 4 || !"--data-dir".equals(args[2])) throw new IllegalArgumentException();
            directory = Path.of(args[3]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: catalog migrate-group-grants --data-dir ABSOLUTE_PATH");
            return 2;
        }

        try {
            CurrentGroupPermissionGrantMigration.Outcome outcome;
            try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
                var catalog = lock.dataDirectory().resolve(OwnerOnlyProvisioningDataLayout.CATALOG_DATABASE_FILENAME);
                LocalReviewAccessCommand.verifyDatabase(catalog, true);
                try (var adapter = new SqliteCurrentGroupPermissionGrantMigration(catalog)) {
                    CurrentGroupPermissionGrantMigration migration = adapter;
                    // The stopped-service caller holds the installation lock until the writer terminates.
                    outcome = migration.migrate().toFuture().join();
                }
            }
            output.println(JsonMapper.builder().build().writeValueAsString(Map.of("status", outcome.name())));
            return 0;
        } catch (IOException | RuntimeException unavailable) {
            error.println("Group grant migration unavailable. Stop the service and check the owner-only catalog and its exact Group mappings.");
            return 4;
        }
    }
}
