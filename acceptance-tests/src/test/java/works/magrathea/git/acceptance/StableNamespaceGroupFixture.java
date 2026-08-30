package works.magrathea.git.acceptance;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;

/** Fixed stable Group identities shared by production-backed acceptance fixtures. */
public final class StableNamespaceGroupFixture {

    private static final Map<String, GroupId> IDS = Map.of(
            "engineering",
            groupId("e1b2c3d4-5f6a-7b8c-9d0e-f1a2b3c4d5e6"),
            "engineering/platform",
            groupId("a1b2c3d4-5e6f-7a8b-9c0d-1e2f3a4b5c6d"),
            "engineering/platform/security",
            groupId("7d1e2f3a-4b5c-6d7e-8f9a-0b1c2d3e4f5a"));

    private StableNamespaceGroupFixture() {
    }

    public static GroupId ensure(
            SqliteNamespaceCatalogAdapter adapter, NamespacePath target) {
        List<String> prefix = new java.util.ArrayList<>();
        GroupId parentId = null;
        for (String segment : target.segments()) {
            prefix.add(segment);
            String route = String.join("/", prefix);
            GroupId expectedId = IDS.get(route);
            if (expectedId == null) {
                throw new AssertionError(
                        "No explicit stable GroupId is approved for fixture route " + route);
            }
            NamespacePath path = new NamespacePath(List.copyOf(prefix));
            NamespaceGroupRow existing = adapter.findGroupByCanonicalPath(path).block();
            if (existing == null) {
                Group group = parentId == null
                        ? Group.admitRoot(expectedId, GroupSlug.of(segment))
                        : Group.admitSubgroup(
                                expectedId,
                                GroupSlug.of(segment),
                                SubgroupScope.of(parentId),
                                prefix.subList(0, prefix.size() - 1));
                NamespaceGroupRow row = new NamespaceGroupRow(
                        group.id(), group.slug(), group.scope(), group.route());
                existing = parentId == null
                        ? adapter.createRootGroup(row).block()
                        : adapter.createSubgroup(row).block();
            }
            if (existing == null || !expectedId.equals(existing.id())) {
                throw new AssertionError(
                        "Stable Group fixture identity differs for " + route);
            }
            parentId = expectedId;
        }
        if (parentId == null) {
            throw new AssertionError("Stable Group fixture route is empty");
        }
        return parentId;
    }

    private static GroupId groupId(String value) {
        return GroupId.of(UUID.fromString(value));
    }
}
