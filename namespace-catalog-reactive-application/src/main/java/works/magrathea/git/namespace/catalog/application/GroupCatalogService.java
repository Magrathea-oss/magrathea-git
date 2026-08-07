package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import java.util.Objects;
import java.util.Set;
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
 * into domain {@link Group} values. The authorized REST orchestration methods
 * resolve the typed {@link GroupCatalogAuthorizationPort} ACL, enforce
 * capabilities before any projection or command, and aggregate multi-query
 * outcomes ({@code Mono.zip}); the thin adapter performs no authorization policy
 * or orchestration. This class contains no domain decisions, wire-format logic,
 * or persistence.</p>
 */
public final class GroupCatalogService
        implements GroupCatalogCommands, GroupCatalogQueries {

    public static final int DEFAULT_PAGE_LIMIT = 50;

    private static final String CAPABILITY_CREATE_ROOT_GROUP =
            "CREATE_ROOT_GROUP";
    private static final String CAPABILITY_CREATE_SUBGROUP =
            "CREATE_SUBGROUP";
    private static final String CAPABILITY_READ_GROUP =
            "READ_GROUP";

    private final NamespaceGroupCatalogCommandRepository commands;
    private final NamespaceGroupCatalogQueryRepository queries;
    private final GroupCatalogAuthorizationPort authorizationPort;
    private final int pageLimit;

    public GroupCatalogService(
            NamespaceGroupCatalogCommandRepository commands,
            NamespaceGroupCatalogQueryRepository queries,
            GroupCatalogAuthorizationPort authorizationPort) {
        this(commands, queries, authorizationPort, DEFAULT_PAGE_LIMIT);
    }

    public GroupCatalogService(
            NamespaceGroupCatalogCommandRepository commands,
            NamespaceGroupCatalogQueryRepository queries,
            GroupCatalogAuthorizationPort authorizationPort,
            int pageLimit) {
        this.commands = Objects.requireNonNull(commands, "commands");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.authorizationPort = Objects.requireNonNull(
                authorizationPort, "authorizationPort");
        if (pageLimit <= 0) {
            throw new IllegalArgumentException("pageLimit must be positive");
        }
        this.pageLimit = pageLimit;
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
                    // The storage adapter applies LIMIT limit+1 at the SQL query
                    // level (findRepositoriesIn(groupPath, limit)), so collecting
                    // the Flux never materializes more than limit+1 rows.
                    return queries.findRepositoriesIn(groupPath, limit)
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

    // ---------------------------------------------------------------------
    // Authorized REST orchestration (application layer owns ACL resolution,
    // authorization enforcement, and multi-query aggregation; the thin adapter
    // delegates here and maps responses only).
    // ---------------------------------------------------------------------

    /**
     * Authorized bounded root-group listing.
     *
     * <p>Resolves the current principal's capabilities, then lists the bounded
     * one-level page. Every authenticated principal is granted {@code LIST_GROUPS}
     * (see the local ACL), so listing is open to any authenticated principal; the
     * capability set is still returned for authorization-filtered HATEOAS links.</p>
     */
    public Mono<GroupCatalogPageResult> listRootGroups(String principalId) {
        Objects.requireNonNull(principalId, "principalId");
        return authorizationPort.resolveCurrentPrincipalCapabilities(
                principalId, null)
                .flatMap(caps -> listRootGroups(pageLimit)
                        .map(page -> new GroupCatalogPageResult(page, caps)));
    }

    /**
     * Authorized bounded immediate-subgroup listing for a stable parent.
     */
    public Mono<GroupCatalogPageResult> listSubgroups(
            String principalId, GroupId parentId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(parentId, "parentId");
        return authorizationPort.resolveCurrentPrincipalCapabilities(
                principalId, parentId)
                .flatMap(caps -> listSubgroups(parentId, pageLimit)
                        .map(page -> new GroupCatalogPageResult(page, caps)));
    }

    /**
     * Authorized group fetch with bounded one-level children and repositories.
     *
     * <p>Resolves capabilities against the stable {@link GroupId} at execution
     * time, enforces {@code READ_GROUP}, then aggregates the group, its immediate
     * child page, and its immediate repository page through {@code Mono.zip}.
     * Absent and unreadable groups collapse to the same
     * {@link GroupCatalogResourceNotFoundException} so the concealed RFC 9457
     * 404 (REQ-WEB-017) is indistinguishable.</p>
     */
    public Mono<GroupCatalogDetail> findGroupDetail(
            String principalId, GroupId groupId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupId, "groupId");
        return authorizationPort.resolveCurrentPrincipalCapabilities(
                principalId, groupId)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_READ_GROUP)) {
                        return Mono.error(new GroupCatalogResourceNotFoundException(
                                "group is absent or not readable"));
                    }
                    Mono<Group> group = findGroupById(groupId)
                            .switchIfEmpty(Mono.error(
                                    new GroupCatalogResourceNotFoundException(
                                            "group is absent or not readable")));
                    Mono<GroupPage> children =
                            listSubgroups(groupId, pageLimit);
                    Mono<RepositoryPage> repositories =
                            listRepositories(groupId, pageLimit);
                    return Mono.zip(group, children, repositories)
                            .map(tuple -> new GroupCatalogDetail(
                                    tuple.getT1(), tuple.getT2(),
                                    tuple.getT3(), caps));
                });
    }

    /**
     * Authorized root-group creation.
     *
     * <p>Enforces {@code CREATE_ROOT_GROUP} against the installation-root scope
     * before any group, reservation, or route is created.</p>
     */
    public Mono<GroupCatalogCreationResult> createRootGroup(
            String principalId, GroupSlug slug) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(slug, "slug");
        return authorizationPort.resolveCurrentPrincipalCapabilities(
                principalId, null)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_CREATE_ROOT_GROUP)) {
                        return Mono.error(new GroupCatalogAuthorizationDeniedException(
                                "principal may not create root groups"));
                    }
                    return createRootGroup(slug)
                            .map(group -> new GroupCatalogCreationResult(
                                    group, caps));
                });
    }

    /**
     * Authorized subgroup creation under a stable parent.
     *
     * <p>Enforces {@code CREATE_SUBGROUP} against the stable parent {@link GroupId}
     * before any subgroup, reservation, or route is created. An absent parent
     * collapses to the concealed {@link GroupCatalogResourceNotFoundException}.</p>
     */
    public Mono<GroupCatalogCreationResult> createSubgroup(
            String principalId, GroupId parentId, GroupSlug slug) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(parentId, "parentId");
        Objects.requireNonNull(slug, "slug");
        return authorizationPort.resolveCurrentPrincipalCapabilities(
                principalId, parentId)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_CREATE_SUBGROUP)) {
                        return Mono.error(new GroupCatalogAuthorizationDeniedException(
                                "principal may not create subgroups"));
                    }
                    return createSubgroup(parentId, slug)
                            .switchIfEmpty(Mono.error(
                                    new GroupCatalogResourceNotFoundException(
                                            "parent group is absent or not readable")))
                            .map(group -> new GroupCatalogCreationResult(
                                    group, caps));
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
