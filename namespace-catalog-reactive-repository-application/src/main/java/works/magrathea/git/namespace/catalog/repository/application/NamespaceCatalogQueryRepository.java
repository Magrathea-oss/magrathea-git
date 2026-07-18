package works.magrathea.git.namespace.catalog.repository.application;

import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public interface NamespaceCatalogQueryRepository {
    Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath);

    Mono<RepositoryRow> findRepositoryByCanonicalPath(NamespacePath canonicalPath);

    Mono<NamespacePath> findCurrentPermissionScope(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission);

    Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath);
}
