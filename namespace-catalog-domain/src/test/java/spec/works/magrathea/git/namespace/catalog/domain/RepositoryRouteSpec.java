package spec.works.magrathea.git.namespace.catalog.domain;

import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryRoute;

public class RepositoryRouteSpec extends RepositoryRouteSpecSupport {
    public void it_derives_the_canonical_repository_route_from_the_parent_group_route_and_the_repository_name() {
        GroupSlug rootSlug = GroupSlug.of("engineering");
        GroupRoute parentRoute = GroupRoute.forRootSlug(rootSlug);
        RepositoryName name = new RepositoryName("gentle-bay");

        beConstructedThrough("forRepositoryName", parentRoute, name);

        shouldHaveType(RepositoryRoute.class);
        canonicalPath().shouldReturn("engineering/gentle-bay");
    }
}
