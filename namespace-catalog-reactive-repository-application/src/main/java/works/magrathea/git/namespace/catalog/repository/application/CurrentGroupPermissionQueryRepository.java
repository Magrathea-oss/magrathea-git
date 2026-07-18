package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

/** Queries the deepest current positive permission grant at a group or one of its ancestors. */
@FunctionalInterface
public interface CurrentGroupPermissionQueryRepository {

    Mono<NamespacePath> findCurrentGroupPermissionScope(
            String principalId,
            NamespacePath targetGroupPath,
            RepositoryPermission permission);
}
