package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteSiblingReservationInspection;
import works.magrathea.git.namespace.catalog.repository.application.SiblingReservationInspection;

/** OS-local adapter for read-only Namespace Catalog inspection before runtime startup. */
final class CatalogInspectionCommand {
    private CatalogInspectionCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path directory;
        try {
            if (args.length != 4 || !"inspect-sibling-reservations".equals(args[1]) || !"--data-dir".equals(args[2])) {
                throw new IllegalArgumentException();
            }
            directory = Path.of(args[3]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory)) throw new IllegalArgumentException();
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: catalog inspect-sibling-reservations --data-dir ABSOLUTE_PATH");
            return 2;
        }

        try {
            SiblingReservationInspection.Report report;
            try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
                var catalog = lock.dataDirectory().resolve(OwnerOnlyProvisioningDataLayout.CATALOG_DATABASE_FILENAME);
                LocalReviewAccessCommand.verifyDatabase(catalog, true);
                try (var adapter = new SqliteSiblingReservationInspection(catalog)) {
                    SiblingReservationInspection inspection = adapter;
                    // This stopped-service entry point owns the caller and the lock through the terminal result.
                    report = inspection.inspect().toFuture().join();
                }
            }
            output.println(JsonMapper.builder().build().writeValueAsString(report));
            return 0;
        } catch (IOException | RuntimeException unavailable) {
            error.println("Catalog inspection unavailable. Stop the service and check the owner-only installation.");
            return 4;
        }
    }
}
