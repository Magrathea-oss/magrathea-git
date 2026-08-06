package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.UUID;

import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;

public class GroupSpec extends GroupSpecSupport {

    public void it_admits_a_root_group_with_stable_identity_scope_and_canonical_route() {
        GroupId id = GroupId.of(UUID.fromString("e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"));
        GroupSlug slug = GroupSlug.of("engineering");

        beConstructedThrough("admitRoot", id, slug);

        shouldHaveType(Group.class);
        id().shouldEqual(id);
        slug().shouldEqual(slug);
        scope().shouldEqual(InstallationRootScope.INSTANCE);
        route().shouldEqual(GroupRoute.forRootSlug(slug));
    }
}
