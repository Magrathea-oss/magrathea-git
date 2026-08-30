package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/**
 * Identity and Access query port for current positive Group grants keyed only by stable
 * {@link GroupId}.
 *
 * <p>Both queries preserve natural zero-or-one cardinality. Namespace routes are resolved by the
 * Namespace Catalog boundary before this port is invoked.</p>
 */
public interface CurrentGroupPermissionQueryRepository {

    Mono<CurrentGroupPermissionGrantRow> findCurrentGroupPermission(
            String principalId,
            GroupId groupId,
            RepositoryPermission permission);

    Mono<GroupId> findNearestCurrentGroupPermission(
            String principalId,
            GroupId targetGroupId,
            RepositoryPermission permission);
}
