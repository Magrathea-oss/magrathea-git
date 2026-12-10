package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteSiblingReservationRelease;
import works.magrathea.git.namespace.catalog.repository.application.SiblingReservationInspection.Key;
import works.magrathea.git.namespace.catalog.repository.application.SiblingReservationRelease;

/** Stopped-service OS-local entry point for releasing a selected compatibility key. */
final class CatalogReservationReleaseCommand {
    private CatalogReservationReleaseCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path directory;
        Key key;
        try {
            if (args.length != 8 || !"--data-dir".equals(args[2]) || !"--parent-scope".equals(args[4])
                    || !"--sibling-slug".equals(args[6])) throw new IllegalArgumentException();
            directory = Path.of(args[3]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory)) throw new IllegalArgumentException();
            key = new Key(exactArgument(args[5]), exactArgument(args[7]));
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: catalog release-sibling-reservation --data-dir ABSOLUTE_PATH --parent-scope SCOPE --sibling-slug SLUG");
            return 2;
        }

        try {
            SiblingReservationRelease.Outcome outcome;
            try (var lock = OwnerOnlyInstallationLock.acquire(directory)) {
                Path catalog = lock.dataDirectory().resolve(OwnerOnlyProvisioningDataLayout.CATALOG_DATABASE_FILENAME);
                LocalReviewAccessCommand.verifyDatabase(catalog, true);
                try (var adapter = new SqliteSiblingReservationRelease(catalog)) {
                    SiblingReservationRelease release = adapter;
                    // The stopped-service command owns the installation lock through the terminal result.
                    outcome = release.release(key).toFuture().join();
                }
            }
            output.println(JsonMapper.builder().build().writeValueAsString(Map.of("status", outcome.name())));
            return outcome == SiblingReservationRelease.Outcome.CLAIMED ? 3 : 0;
        } catch (IOException | RuntimeException unavailable) {
            error.println("Catalog release unavailable. Stop the service and check the owner-only catalog.");
            return 4;
        }
    }

    private static String exactArgument(String value) {
        if (value.isBlank() || value.codePoints().anyMatch(Character::isISOControl)) throw new IllegalArgumentException();
        return value;
    }
}
