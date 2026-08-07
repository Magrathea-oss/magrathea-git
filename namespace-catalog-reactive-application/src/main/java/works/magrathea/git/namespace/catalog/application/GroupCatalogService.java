package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;

/**
 * Application orchestration for the namespace group catalog REST slice.
 *
 * <p>Command handlers invoke verified domain behavior and persist resulting state
 * through the narrow current-state repository port. Query handlers project rows
 * into domain {@link Group} values. This class contains no domain decisions,
 * wire-format logic, persistence, or authorization policy.</p>
 */
public final class GroupCatalogService
        implements GroupCatalogCommands, GroupCatalogQueries {

    private final NamespaceGroupCatalogCommandRepository commands;
    private final NamespaceGroupCatalogQueryRepository queries;

    public GroupCatalogService(
            NamespaceGroupCatalogCommandRepository commands,
            NamespaceGroupCatalogQueryRepository queries) {
        this.commands = commands;
        this.queries = queries;
    }

    @Override
    public Mono<Group> createRootGroup(GroupSlug slug) {
        GroupId id = GroupId.of(UUID.randomUUID());
        Group admitted = Group.admitRoot(id, slug);
        NamespaceGroupRow row = toRow(admitted);
        return commands.createRootGroup(row).map(GroupCatalogService::toGroup);
    }

    @Override
    public Mono<Group> createSubgroup(GroupId parentId, GroupSlug slug) {
        Objects.requireNonNull(parentId, "parentId");
        Objects.requireNonNull(slug, "slug");
        // Resolve the stable parent first so the subgroup's immutable parent
        // scope and derived ancestor route come from verified current state.
        // When the parent is absent the command emits empty and nothing is
        // created, reserved, or routed.
        return queries.findGroupById(parentId)
                .flatMap(parent -> {
                    GroupId id = GroupId.of(UUID.randomUUID());
                    SubgroupScope scope = SubgroupScope.of(parentId);
                    Group admitted = Group.admitSubgroup(
                            id, slug, scope, parent.route().segments());
                    NamespaceGroupRow row = toRow(admitted);
                    return commands.createSubgroup(row)
                            .map(GroupCatalogService::toGroup);
                });
    }

    @Override
    public Mono<Group> findGroupById(GroupId id) {
        return queries.findGroupById(id).map(GroupCatalogService::toGroup);
    }

    @Override
    public Mono<GroupPage> listRootGroups(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("page limit must be positive");
        }
        return queries.findRootGroups(limit)
                .map(page -> new GroupPage(
                        page.groups().stream()
                                .map(GroupCatalogService::toGroup)
                                .toList(),
                        page.limit(),
                        page.hasMore()));
    }

    @Override
    public Mono<GroupPage> listSubgroups(GroupId parentId, int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("page limit must be positive");
        }
        return queries.findSubgroups(parentId, limit)
                .map(page -> new GroupPage(
                        page.groups().stream()
                                .map(GroupCatalogService::toGroup)
                                .toList(),
                        page.limit(),
                        page.hasMore()));
    }

    @Override
    public Mono<RepositoryPage> listRepositories(GroupId groupId, int limit) {
        Objects.requireNonNull(groupId, "groupId");
        if (limit <= 0) {
            throw new IllegalArgumentException("page limit must be positive");
        }
        return queries.findGroupById(groupId)
                .flatMap(group -> {
                    NamespacePath groupPath =
                            new NamespacePath(group.route().segments());
                    return queries.findRepositoriesIn(groupPath)
                            .take(limit + 1)
                            .map(row -> new RepositoryListItem(
                                    row.repositoryId(),
                                    row.name(),
                                    row.canonicalPath().canonicalPath()))
                            .collectList()
                            .map(items -> {
                                boolean hasMore = items.size() > limit;
                                List<RepositoryListItem> bounded = hasMore
                                        ? List.copyOf(items.subList(0, limit))
                                        : items;
                                return new RepositoryPage(
                                        bounded, limit, hasMore);
                            });
                });
    }

    private static NamespaceGroupRow toRow(Group group) {
        return new NamespaceGroupRow(
                group.id(), group.slug(), group.scope(), group.route());
    }

    /**
     * Reconstructs a domain {@link Group} from current-state row.
     *
     * <p>Root rows are reconstructed through the verified {@code admitRoot} factory.
     * Subgroup rows are reconstructed through the verified {@code admitSubgroup}
     * factory: the immutable parent scope is carried by the row and the ancestor
     * slugs are derived from the canonical route minus the subgroup's own slug.
     * This keeps domain construction inside verified domain behavior, never in
     * application code.</p>
     */
    private static Group toGroup(NamespaceGroupRow row) {
        if (row.scope() instanceof InstallationRootScope) {
            return Group.admitRoot(row.id(), row.slug());
        }
        SubgroupScope scope = (SubgroupScope) row.scope();
        List<String> segments = row.route().segments();
        List<String> ancestorSlugs = segments.subList(0, segments.size() - 1);
        return Group.admitSubgroup(row.id(), row.slug(), scope, ancestorSlugs);
    }
}
