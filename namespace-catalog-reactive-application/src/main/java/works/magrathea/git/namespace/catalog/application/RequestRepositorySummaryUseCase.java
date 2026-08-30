package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/**
 * Resolves a canonical namespace route before evaluating current read permission against stable
 * Repository and Group identities for {@code @REQ-NS-002} and {@code @REQ-NS-003}.
 */
public final class RequestRepositorySummaryUseCase {

    private static final RepositoryPermission REQUIRED_PERMISSION =
            RepositoryPermission.REPOSITORY_READ;

    private final NamespaceCatalogQueryRepository queries;
    private final NamespaceGroupCatalogQueryRepository groups;

    public RequestRepositorySummaryUseCase(
            NamespaceCatalogQueryRepository queries,
            NamespaceGroupCatalogQueryRepository groups) {
        this.queries = Objects.requireNonNull(queries, "queries");
        this.groups = Objects.requireNonNull(groups, "groups");
    }

    public Mono<RepositorySummaryRequestResult> request(
            String principalId,
            NamespacePath canonicalNamespacePath) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(canonicalNamespacePath, "canonicalNamespacePath");
        return queries.findRepositoryByCanonicalPath(canonicalNamespacePath)
                .flatMap(repository -> authorizeResolvedRepository(principalId, repository));
    }

    private Mono<RepositorySummaryRequestResult> authorizeResolvedRepository(
            String principalId,
            RepositoryRow repository) {
        return queries.findCurrentPermissionGroup(
                        principalId,
                        repository.repositoryId(),
                        REQUIRED_PERMISSION)
                .flatMap(groups::findGroupById)
                .<RepositorySummaryRequestResult>map(grantedGroup ->
                        new RepositorySummaryAvailable(
                                new RepositorySummary(
                                        repository.repositoryId(),
                                        repository.name(),
                                        repository.canonicalPath().canonicalPath()),
                                RepositoryAuthorizationDecision.allowed(
                                        principalId,
                                        repository.repositoryId(),
                                        REQUIRED_PERMISSION,
                                        grantedGroup.route().canonicalPath())))
                .switchIfEmpty(Mono.fromSupplier(() -> new RepositorySummaryDenied(
                        RepositoryAuthorizationDecision.denied(
                                principalId,
                                repository.repositoryId(),
                                REQUIRED_PERMISSION))));
    }
}
