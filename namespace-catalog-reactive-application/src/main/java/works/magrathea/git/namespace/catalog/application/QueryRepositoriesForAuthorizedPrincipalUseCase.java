package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;

/** Authorized, side-effect-free repository query responsibility for {@code REQ-CQRS-001}. */
public final class QueryRepositoriesForAuthorizedPrincipalUseCase {

    private final AuthorizeRepositoryQueryPort authorization;
    private final NamespaceCatalogQueryRepository queries;

    public QueryRepositoriesForAuthorizedPrincipalUseCase(
            AuthorizeRepositoryQueryPort authorization,
            NamespaceCatalogQueryRepository queries) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.queries = Objects.requireNonNull(queries, "queries");
    }

    /** Reads the canonical authority once; it performs no mutation, polling, retry, or caching. */
    public Mono<RepositoryQueryResult> execute(AuthorizedRepositoryQuery query) {
        Objects.requireNonNull(query, "query");
        return Mono.defer(() -> {
            if (!authorization.mayQuery(query.principalId(), query.groupPath())) {
                return Mono.error(new SecurityException("Repository query is not authorized"));
            }

            return queries.findRepositoriesIn(query.groupPath())
                    .map(row -> new RepositoryListItem(
                            row.repositoryId(), row.name(), row.canonicalPath().canonicalPath()))
                    .collectList()
                    .map(repositories -> new RepositoryQueryResult(
                            repositories, projectionLagStatus(query.precedingCommit(), repositories)));
        });
    }

    private static ProjectionLagStatus projectionLagStatus(
            CommittedRepositoryCreation commit,
            List<RepositoryListItem> repositories) {
        boolean visible = repositories.stream().anyMatch(repository ->
                repository.repositoryId().equals(commit.repositoryId())
                        && repository.canonicalPath().equals(commit.canonicalPath()));
        return visible
                ? ProjectionLagStatus.NO_PROJECTION_LAG
                : ProjectionLagStatus.COMMITTED_REPOSITORY_NOT_VISIBLE;
    }
}
