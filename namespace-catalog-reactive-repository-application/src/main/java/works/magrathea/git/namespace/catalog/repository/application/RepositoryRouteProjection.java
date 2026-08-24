package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;

/**
 * Immutable bounded-read projection of one repository route.
 *
 * <p>The stable identities and exact admitted name remain distinct from the current parent route
 * and its derived canonical repository route. Neither route is write or authorization identity.</p>
 */
public record RepositoryRouteProjection(
        RepositoryId repositoryId,
        GroupId parentGroupId,
        RepositoryName repositoryName,
        String parentRoute,
        String canonicalRoute) {

    public RepositoryRouteProjection {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(parentGroupId, "parentGroupId");
        Objects.requireNonNull(repositoryName, "repositoryName");
        Objects.requireNonNull(parentRoute, "parentRoute");
        Objects.requireNonNull(canonicalRoute, "canonicalRoute");
    }
}
