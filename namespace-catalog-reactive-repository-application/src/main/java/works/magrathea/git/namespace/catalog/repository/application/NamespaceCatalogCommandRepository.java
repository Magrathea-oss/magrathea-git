package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;

public interface NamespaceCatalogCommandRepository {
    Mono<Void> createGroup(GroupRow group);

    Mono<RepositoryRow> createRepository(RepositoryRow repository);

    Mono<Void> saveCurrentGroupPermissionGrant(GroupPermissionGrantRow grant);

    Mono<GovernedRepositoryMetadataRow> createGovernedRepositoryPending(
            RepositoryRow repository,
            GovernedRepositoryMetadataRow governanceMetadata);
}
