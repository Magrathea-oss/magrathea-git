package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.namespace.catalog.application.AdmitVerifiedLegacyRepository;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;

/** Operator entry point for one explicitly selected historical repository. */
final class CatalogLegacyRepositoryAdmissionCommand {
    private CatalogLegacyRepositoryAdmissionCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Path directory;
        RepositoryId repositoryId;
        try {
            if (args.length != 6 || !"--data-dir".equals(args[2]) || !"--repository-id".equals(args[4])) {
                throw new IllegalArgumentException();
            }
            directory = Path.of(args[3]);
            var id = UUID.fromString(args[5]);
            if (!directory.isAbsolute() || !directory.normalize().equals(directory) || !id.toString().equals(args[5])) {
                throw new IllegalArgumentException();
            }
            repositoryId = new RepositoryId(id);
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: catalog admit-legacy-repository --data-dir ABSOLUTE_PATH --repository-id UUID");
            return 2;
        }

        try {
            var result = StoppedLegacyRepositoryEvidence.withAuthorities(directory,
                    (catalog, authority) -> new AdmitVerifiedLegacyRepository(catalog, authority).execute(repositoryId));
            output.println(JsonMapper.builder().build().writeValueAsString(Map.of(
                    "repositoryId", result.repositoryId().value().toString(),
                    "kind", result.kind().name(), "effect", result.effect().name())));
            return 0;
        } catch (IOException | RuntimeException unavailable) {
            error.println("Historical repository admission unavailable. Stop the service and check the owner-only catalog, hosted storage and policy evidence.");
            return 4;
        }
    }
}
