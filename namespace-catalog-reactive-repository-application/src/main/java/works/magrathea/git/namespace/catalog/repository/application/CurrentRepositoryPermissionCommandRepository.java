package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;

/** Persists current positive permissions scoped directly to one stable repository identity. */
@FunctionalInterface
public interface CurrentRepositoryPermissionCommandRepository {

    Mono<Void> saveCurrentRepositoryPermissionGrant(CurrentRepositoryPermissionGrantRow grant);
}
