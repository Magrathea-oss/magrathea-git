package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Flux;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;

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
    default Flux<RepositoryRouteProjection> findByParent(GroupId parentGroupId, int limit) {
        return findByParent(parentGroupId, Optional.empty(), limit);
    }

    /** Projects the ordered window strictly after the given name and stable identity. */
    Flux<RepositoryRouteProjection> findByParent(GroupId parentGroupId, Optional<After> after, int limit);

    /** Position in the current one-group projection, ordered by repository name and ID. */
    record After(RepositoryName name, RepositoryId repositoryId) {
        public After {
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(repositoryId, "repositoryId");
        }
    }
}
