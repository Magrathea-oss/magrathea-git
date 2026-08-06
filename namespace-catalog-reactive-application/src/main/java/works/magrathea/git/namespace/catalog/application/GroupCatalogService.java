package works.magrathea.git.namespace.catalog.application;

import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;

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

    private static NamespaceGroupRow toRow(Group group) {
        return new NamespaceGroupRow(
                group.id(), group.slug(), group.scope(), group.route());
    }

    /**
     * Reconstructs a domain {@link Group} from current-state row.
     *
     * <p>Root rows are reconstructed through the verified {@code admitRoot} factory.
     * A subgroup row cannot yet be reconstructed: the domain admits only root
     * groups until a {@code admitSubgroup} factory is added by the domain owner
     * (spec-driven). This guard keeps subgroup behavior out of application code.</p>
     */
    private static Group toGroup(NamespaceGroupRow row) {
        if (row.scope() instanceof InstallationRootScope) {
            return Group.admitRoot(row.id(), row.slug());
        }
        throw new IllegalStateException(
                "Subgroup rows require a domain admitSubgroup factory");
    }
}
