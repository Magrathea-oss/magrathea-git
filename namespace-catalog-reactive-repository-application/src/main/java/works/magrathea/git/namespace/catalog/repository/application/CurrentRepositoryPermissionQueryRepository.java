package works.magrathea.git.namespace.catalog.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/** Resolves one current direct repository permission without consulting governance state. */
@FunctionalInterface
public interface CurrentRepositoryPermissionQueryRepository {

    Mono<CurrentRepositoryPermissionGrantRow> findCurrentRepositoryPermission(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission);
}
