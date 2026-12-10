package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.application.LegacyGroupMigration;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteLegacyGroupMigration;

/** Stopped-service command for admitting an existing path-keyed Group hierarchy. */
final class CatalogLegacyGroupMigrationCommand {
    private CatalogLegacyGroupMigrationCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path directory;
        try {
            if (args.length != 4 || !"--data-dir".equals(args[2])) throw new IllegalArgumentException();
            directory = Path.of(args[3]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: catalog migrate-legacy-groups --data-dir ABSOLUTE_PATH");
            return 2;
        }

        try {
            LegacyGroupMigration.Result result;
            try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
                var catalog = lock.dataDirectory().resolve(OwnerOnlyProvisioningDataLayout.CATALOG_DATABASE_FILENAME);
                LocalReviewAccessCommand.verifyDatabase(catalog, true);
                try (var adapter = new SqliteLegacyGroupMigration(catalog)) {
                    LegacyGroupMigration migration = adapter;
                    // The stopped-service caller holds the lock through completion of the catalog transaction.
                    result = migration.migrate().toFuture().join();
                }
            }
            output.println(JsonMapper.builder().build().writeValueAsString(result));
            return 0;
        } catch (IOException | RuntimeException unavailable) {
            error.println("Legacy Group migration unavailable. Stop the service and check the owner-only catalog for invalid Group, grant or sibling claims.");
            return 4;
        }
    }
}
