package works.magrathea.git.namespace.catalog.application;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/** Application orchestration for repository placement required by {@code @REQ-NS-001}. */
public final class NamespaceCatalogService
        implements GroupHierarchyCommands, RepositoryCommands, GroupRepositoryQueries {

    private final NamespaceCatalogCommandRepository commands;
    private final NamespaceCatalogQueryRepository queries;

    public NamespaceCatalogService(
            NamespaceCatalogCommandRepository commands,
            NamespaceCatalogQueryRepository queries) {
        this.commands = commands;
        this.queries = queries;
    }

    @Override
    public Mono<Void> createHierarchy(NamespacePath groupPath) {
        List<String> segments = groupPath.segments();
        return Flux.range(1, segments.size())
                .concatMap(length -> {
                    NamespacePath path = prefix(segments, length);
                    NamespacePath parent = length == 1 ? null : prefix(segments, length - 1);
                    return commands.createGroup(new GroupRow(path, parent));
                })
                .then();
    }

    @Override
    public Mono<RepositoryCreationResult> createForAuthorizedCollaborator(CreateRepositoryCommand command) {
        RepositoryRow repository = repositoryFor(command);
        return commands.createRepository(repository)
                .map(NamespaceCatalogService::creationResult);
    }

    /**
     * Creates catalog metadata in the same canonical namespace path as REQ-NS-001 while keeping the
     * repository non-writable before a separate authoritative governance binding is attempted.
     */
    public Mono<GovernedRepositoryMetadataRow> createGovernedRepositoryPending(
            CreateRepositoryCommand command,
            String lifetimeGovernanceFamily,
            String writeState) {
        RepositoryRow repository = repositoryFor(command);
        var metadata = new GovernedRepositoryMetadataRow(
                repository.repositoryId(),
                repository.canonicalPath().canonicalPath(),
                lifetimeGovernanceFamily,
                writeState);
        return commands.createGovernedRepositoryPending(repository, metadata);
    }

    public Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath) {
        return queries.findGovernanceByCanonicalPath(canonicalPath);
    }

    @Override
    public Flux<RepositoryListItem> listRepositories(NamespacePath groupPath) {
        return queries.findRepositoriesIn(groupPath)
                .map(row -> new RepositoryListItem(
                        row.repositoryId(), row.name(), row.canonicalPath().canonicalPath()));
    }

    private static RepositoryRow repositoryFor(CreateRepositoryCommand command) {
        List<String> repositorySegments = new ArrayList<>(command.groupPath().segments());
        repositorySegments.add(command.repositoryName());
        return new RepositoryRow(
                UUID.randomUUID(),
                command.groupPath(),
                command.repositoryName(),
                new NamespacePath(List.copyOf(repositorySegments)));
    }

    private static RepositoryCreationResult creationResult(RepositoryRow created) {
        return new RepositoryCreationResult(
                created.repositoryId(), created.canonicalPath().canonicalPath());
    }

    private static NamespacePath prefix(List<String> segments, int length) {
        return new NamespacePath(List.copyOf(segments.subList(0, length)));
    }
}
