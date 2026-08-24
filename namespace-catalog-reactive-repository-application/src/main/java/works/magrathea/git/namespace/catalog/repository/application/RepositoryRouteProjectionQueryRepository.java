package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Flux;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/** Query port for bounded authoritative-plus-legacy Repository route projections. */
public interface RepositoryRouteProjectionQueryRepository {

    /**
     * Projects at most {@code limit} immediate repositories under one stable parent GroupId.
     *
     * <p>The implementation validates authoritative/legacy overlap in one coherent read snapshot,
     * derives current routes from stable parent state, and emits only after that snapshot commits.</p>
     *
     * @param parentGroupId stable parent identity
     * @param limit positive maximum number of emitted projections
     * @return zero to {@code limit} immutable projections
     */
    Flux<RepositoryRouteProjection> findByParent(GroupId parentGroupId, int limit);
}
