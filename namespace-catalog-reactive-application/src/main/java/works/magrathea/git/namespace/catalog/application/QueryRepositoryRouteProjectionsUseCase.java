package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import reactor.core.publisher.Flux;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjection;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjectionQueryRepository;

/** Bounded stable-parent route-projection query for REQ-SQLITE-007. */
public final class QueryRepositoryRouteProjectionsUseCase {

    private final RepositoryRouteProjectionQueryRepository projections;

    public QueryRepositoryRouteProjectionsUseCase(
            RepositoryRouteProjectionQueryRepository projections) {
        this.projections = Objects.requireNonNull(projections, "projections");
    }

    /**
     * @param parentGroupId stable parent Group identity
     * @param limit positive maximum number of emitted projections
     * @return bounded zero-to-many route projections
     */
    public Flux<RepositoryRouteProjection> execute(GroupId parentGroupId, int limit) {
        Objects.requireNonNull(parentGroupId, "parentGroupId");
        if (limit <= 0) {
            throw new IllegalArgumentException("projection limit must be positive");
        }
        return projections.findByParent(parentGroupId, limit);
    }
}
