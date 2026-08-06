package spec.works.magrathea.git.namespace.catalog.domain;

import java.util.List;
import java.util.UUID;

import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;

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

    public void it_admits_a_subgroup_with_parent_scope_and_derived_ancestor_route() {
        GroupId id = GroupId.of(UUID.fromString("a1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"));
        GroupId parentId = GroupId.of(UUID.fromString("b2c3d4e5-6f7a-8b9c-0d1e-f2a3b4c5d6e7"));
        GroupSlug slug = GroupSlug.of("platform");
        SubgroupScope parentScope = SubgroupScope.of(parentId);
        List<String> ancestorSlugs = List.of("engineering");

        beConstructedThrough("admitSubgroup", id, slug, parentScope, ancestorSlugs);

        shouldHaveType(Group.class);
        id().shouldEqual(id);
        slug().shouldEqual(slug);
        scope().shouldEqual(parentScope);
        route().shouldEqual(GroupRoute.forSubgroupSlug(ancestorSlugs, slug));
        shouldEqual(GroupRoute.forSubgroupSlug(ancestorSlugs, slug).canonicalPath(), "engineering/platform");
    }
}
