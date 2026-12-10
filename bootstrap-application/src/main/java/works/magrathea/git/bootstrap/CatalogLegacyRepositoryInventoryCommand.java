package works.magrathea.git.bootstrap;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.namespace.catalog.application.InventoryLegacyRepositories;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;

/** Operator entry point for one read-only page of the legacy catalog. */
final class CatalogLegacyRepositoryInventoryCommand {
    private CatalogLegacyRepositoryInventoryCommand() {}

    static int execute(String[] args, PrintStream output, PrintStream error) {
        Request request;
        try {
            request = parse(args);
        } catch (IllegalArgumentException invalid) {
            error.println("Usage: catalog inventory-legacy-repositories --data-dir ABSOLUTE_PATH --limit 1..20 [--after-repository-id UUID]");
            return 2;
        }

        try {
            var result = StoppedLegacyRepositoryEvidence.withAuthorities(request.directory(), (catalog, authority) ->
                    new InventoryLegacyRepositories(catalog, authority).execute(request.after(), request.limit()));
            var entries = result.entries().stream().map(entry -> new Entry(entry.repositoryId().value().toString(),
                    entry.kind().map(RepositoryKind::name).orElse(null), entry.status().name())).toList();
            String next = result.nextAfterRepositoryId().map(id -> id.value().toString()).orElse(null);
            output.println(JsonMapper.builder().build().writeValueAsString(new Page(entries, next)));
            return 0;
        } catch (IOException | RuntimeException unavailable) {
            error.println("Historical repository inventory unavailable. Stop the service and check the owner-only catalog, hosted storage and policy evidence.");
            return 4;
        }
    }

    private static Request parse(String[] args) {
        if ((args.length != 6 && args.length != 8) || !"--data-dir".equals(args[2]) || !"--limit".equals(args[4])) {
            throw new IllegalArgumentException();
        }
        var directory = Path.of(args[3]);
        int limit = Integer.parseInt(args[5]);
        if (!directory.isAbsolute() || !directory.normalize().equals(directory)
                || limit < 1 || limit > InventoryLegacyRepositories.MAX_PAGE_SIZE) throw new IllegalArgumentException();
        if (args.length == 6) return new Request(directory, limit, Optional.empty());
        if (!"--after-repository-id".equals(args[6])) throw new IllegalArgumentException();
        var id = UUID.fromString(args[7]);
        if (!id.toString().equals(args[7])) throw new IllegalArgumentException();
        return new Request(directory, limit, Optional.of(new RepositoryId(id)));
    }

    private record Request(Path directory, int limit, Optional<RepositoryId> after) {}
    private record Entry(String repositoryId, String kind, String status) {}
    private record Page(List<Entry> entries, String nextAfterRepositoryId) {}
}
