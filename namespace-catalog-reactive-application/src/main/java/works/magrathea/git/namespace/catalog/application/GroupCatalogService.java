package works.magrathea.git.namespace.catalog.application;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogCommandRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupCatalogQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjectionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRouteProjectionQueryRepository.After;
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
    private static final String CAPABILITY_CREATE_REPOSITORY =
            "CREATE_REPOSITORY";
    private static final String CAPABILITY_LIST_REPOSITORIES =
            "LIST_REPOSITORIES";
    private static final String CAPABILITY_READ_REPOSITORY =
            "READ_REPOSITORY";

    private final NamespaceGroupCatalogCommandRepository commands;
    private final NamespaceGroupCatalogQueryRepository queries;
    private final GroupCatalogAuthorizationPort authorizationPort;
    private final NamespaceCatalogCommandRepository repositoryCommands;
    private final QueryRepositoryRouteProjectionsUseCase repositoryRouteProjections;
    private final RepositoryIdentityResolutionPort repositoryIdentityResolution;
    private final CurrentRepositoryReadAuthorizationPort repositoryReadAuthorization;
    private final RepositoryDetailProjectionPort repositoryDetailProjection;
    private final int pageLimit;

    public GroupCatalogService(
            NamespaceGroupCatalogCommandRepository commands,
            NamespaceGroupCatalogQueryRepository queries,
            GroupCatalogAuthorizationPort authorizationPort,
            NamespaceCatalogCommandRepository repositoryCommands,
            NamespaceCatalogQueryRepository repositoryQueries) {
        this(commands, queries, authorizationPort, DEFAULT_PAGE_LIMIT,
                repositoryCommands, repositoryQueries,
                requirePort(repositoryQueries, RepositoryIdentityResolutionPort.class),
                requirePort(repositoryQueries, CurrentRepositoryReadAuthorizationPort.class),
                requirePort(repositoryQueries, RepositoryDetailProjectionPort.class));
    }

    public GroupCatalogService(
            NamespaceGroupCatalogCommandRepository commands,
            NamespaceGroupCatalogQueryRepository queries,
            GroupCatalogAuthorizationPort authorizationPort,
            int pageLimit,
            NamespaceCatalogCommandRepository repositoryCommands,
            NamespaceCatalogQueryRepository repositoryQueries) {
        this(commands, queries, authorizationPort, pageLimit,
                repositoryCommands, repositoryQueries,
                requirePort(repositoryQueries, RepositoryIdentityResolutionPort.class),
                requirePort(repositoryQueries, CurrentRepositoryReadAuthorizationPort.class),
                requirePort(repositoryQueries, RepositoryDetailProjectionPort.class));
    }

    public GroupCatalogService(
            NamespaceGroupCatalogCommandRepository commands,
            NamespaceGroupCatalogQueryRepository queries,
            GroupCatalogAuthorizationPort authorizationPort,
            NamespaceCatalogCommandRepository repositoryCommands,
            NamespaceCatalogQueryRepository repositoryQueries,
            RepositoryIdentityResolutionPort repositoryIdentityResolution,
            CurrentRepositoryReadAuthorizationPort repositoryReadAuthorization,
            RepositoryDetailProjectionPort repositoryDetailProjection) {
        this(commands, queries, authorizationPort, DEFAULT_PAGE_LIMIT,
                repositoryCommands, repositoryQueries,
                repositoryIdentityResolution, repositoryReadAuthorization,
                repositoryDetailProjection);
    }

    public GroupCatalogService(
            NamespaceGroupCatalogCommandRepository commands,
            NamespaceGroupCatalogQueryRepository queries,
            GroupCatalogAuthorizationPort authorizationPort,
            int pageLimit,
            NamespaceCatalogCommandRepository repositoryCommands,
            NamespaceCatalogQueryRepository repositoryQueries,
            RepositoryIdentityResolutionPort repositoryIdentityResolution,
            CurrentRepositoryReadAuthorizationPort repositoryReadAuthorization,
            RepositoryDetailProjectionPort repositoryDetailProjection) {
        this.commands = Objects.requireNonNull(commands, "commands");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.authorizationPort = Objects.requireNonNull(
                authorizationPort, "authorizationPort");
        this.repositoryCommands = Objects.requireNonNull(
                repositoryCommands, "repositoryCommands");
        Objects.requireNonNull(repositoryQueries, "repositoryQueries");
        this.repositoryRouteProjections = new QueryRepositoryRouteProjectionsUseCase(
                requirePort(
                        repositoryQueries,
                        RepositoryRouteProjectionQueryRepository.class));
        this.repositoryIdentityResolution = Objects.requireNonNull(
                repositoryIdentityResolution, "repositoryIdentityResolution");
        this.repositoryReadAuthorization = Objects.requireNonNull(
                repositoryReadAuthorization, "repositoryReadAuthorization");
        this.repositoryDetailProjection = Objects.requireNonNull(
                repositoryDetailProjection, "repositoryDetailProjection");
        if (pageLimit <= 0) {
            throw new IllegalArgumentException("pageLimit must be positive");
        }
        this.pageLimit = pageLimit;
    }

    @Override
    public Mono<Group> createRootGroup(GroupSlug slug) {
        return admitRootGroup(null, slug);
    }

    /**
     * Admits one root group row. When a creator principal is present, the
     * command persists the group, its sibling reservation, and the creator's
     * current {@code REPOSITORY_CREATE} grant in one transaction (ADR-0018).
     */
    private Mono<Group> admitRootGroup(String creatorPrincipalId, GroupSlug slug) {
        GroupId id = GroupId.of(UUID.randomUUID());
        Group admitted = Group.admitRoot(id, slug);
        NamespaceGroupRow row = toRow(admitted);
        return (creatorPrincipalId == null
                ? commands.createRootGroup(row)
                : commands.createRootGroup(row, creatorPrincipalId))
                .map(GroupCatalogService::toGroup);
    }

    @Override
    public Mono<Group> createSubgroup(GroupId parentId, GroupSlug slug) {
        return admitSubgroup(null, parentId, slug);
    }

    /**
     * Admits one subgroup row under a verified stable parent, carrying the
     * creator's current {@code REPOSITORY_CREATE} grant in the same transaction
     * when a creator principal is present (ADR-0018).
     */
    private Mono<Group> admitSubgroup(String creatorPrincipalId, GroupId parentId,
            GroupSlug slug) {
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
                    return creatorPrincipalId == null
                            ? commands.createSubgroup(row)
                                    .map(GroupCatalogService::toGroup)
                            : commands.createSubgroup(row, creatorPrincipalId)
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
        return listRepositoryWindow(groupId, Optional.empty(), limit);
    }

    private Mono<RepositoryPage> listRepositoryWindow(GroupId groupId, Optional<After> after, int limit) {
        Objects.requireNonNull(groupId, "groupId");
        if (limit <= 0) {
            throw new IllegalArgumentException("page limit must be positive");
        }
        return queries.findGroupById(groupId)
                .flatMap(ignored -> repositoryRouteProjections
                        .execute(groupId, after, Math.addExact(limit, 1))
                        .map(projection -> new RepositoryListItem(
                                projection.repositoryId().value(),
                                projection.repositoryName().value(),
                                projection.canonicalRoute()))
                        .collectList()
                        .map(items -> {
                            boolean hasMore = items.size() > limit;
                            List<RepositoryListItem> bounded = hasMore
                                    ? List.copyOf(items.subList(0, limit))
                                    : items;
                            Optional<String> next = hasMore
                                    ? Optional.of(continuationAfter(groupId, bounded.getLast()))
                                    : Optional.empty();
                            return new RepositoryPage(bounded, limit, hasMore, next);
                        }));
    }

    private static String continuationAfter(GroupId parent, RepositoryListItem last) {
        return RepositoryPageCursor.encode(parent, new After(
                new RepositoryName(last.name()), new RepositoryId(last.repositoryId())));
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
                    return admitRootGroup(principalId, slug)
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
                    return admitSubgroup(principalId, parentId, slug)
                            .switchIfEmpty(Mono.error(
                                    new GroupCatalogResourceNotFoundException(
                                            "parent group is absent or not readable")))
                            .map(group -> new GroupCatalogCreationResult(
                                    group, caps));
                });
    }

    /**
     * Authorized bounded repository listing for one group (one level, never a
     * descendant tree).
     *
     * <p>Enforces {@code LIST_REPOSITORIES} against the stable {@link GroupId}
     * at execution time. An absent group collapses to the concealed
     * {@link GroupCatalogResourceNotFoundException} so the safe RFC 9457 404 is
     * indistinguishable from an unreadable one.</p>
     */
    public Mono<RepositoryCatalogPageResult> listRepositories(
            String principalId, GroupId groupId) {
        return listRepositories(principalId, groupId, Optional.empty());
    }

    public Mono<RepositoryCatalogPageResult> listRepositories(
            String principalId, GroupId groupId, Optional<String> cursor) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupId, "groupId");
        Objects.requireNonNull(cursor, "cursor");
        return authorizationPort.resolveCurrentPrincipalCapabilities(
                principalId, groupId)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_LIST_REPOSITORIES)) {
                        return Mono.error(new GroupCatalogResourceNotFoundException(
                                "repositories are absent or not readable"));
                    }
                    var after = cursor.map(token -> RepositoryPageCursor.decode(groupId, token));
                    return listRepositoryWindow(groupId, after, pageLimit)
                            .switchIfEmpty(Mono.error(
                                    new GroupCatalogResourceNotFoundException(
                                            "group is absent or not readable")))
                            .map(page -> new RepositoryCatalogPageResult(
                                    page, caps));
                });
    }

    /**
     * Authorized repository creation under a stable parent group.
     *
     * <p>Enforces {@code CREATE_REPOSITORY} against the stable parent
     * {@link GroupId} at execution time, resolves the parent group, derives the
     * canonical path from the immutable ancestor slugs plus the admitted name,
     * and persists through the narrow repository command port. A duplicate slug
     * in the shared sibling namespace fails with a typed sibling-conflict that
     * the REST surface maps to HTTP 409. An absent parent collapses to the
     * concealed {@link GroupCatalogResourceNotFoundException}.</p>
     *
     * @deprecated Residual legacy compatibility debt. The production Repository
     *     POST route delegates to {@link OnlineVanillaRepositoryReadyCreationPort}
     *     and never invokes this route-keyed {@code RepositoryRow} path.
     */
    @Deprecated(forRemoval = false)
    public Mono<RepositoryCatalogDetail> createRepository(
            String principalId, GroupId parentGroupId, String repositoryName) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(parentGroupId, "parentGroupId");
        Objects.requireNonNull(repositoryName, "repositoryName");
        return authorizationPort.resolveCurrentPrincipalCapabilities(
                principalId, parentGroupId)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_CREATE_REPOSITORY)) {
                        return Mono.error(new GroupCatalogAuthorizationDeniedException(
                                "principal may not create repositories"));
                    }
                    return queries.findGroupById(parentGroupId)
                            .switchIfEmpty(Mono.error(
                                    new GroupCatalogResourceNotFoundException(
                                            "parent group is absent or not readable")))
                            .flatMap(parent -> {
                                NamespacePath groupPath =
                                        new NamespacePath(parent.route().segments());
                                List<String> canonicalSegments =
                                        new ArrayList<>(groupPath.segments());
                                canonicalSegments.add(repositoryName);
                                NamespacePath canonicalPath =
                                        new NamespacePath(List.copyOf(canonicalSegments));
                                RepositoryRow row = new RepositoryRow(
                                        UUID.randomUUID(), groupPath, repositoryName,
                                        canonicalPath);
                                // catalog_repository.group_path references
                                // namespace_group(path); a group admitted through
                                // the REST group aggregate may not yet carry that
                                // legacy row, so ensure it before persisting.
                                return ensureGroupRows(groupPath)
                                        .then(repositoryCommands.createRepository(row))
                                        .map(repo -> new RepositoryCatalogDetail(
                                                repo.repositoryId(), repo.name(),
                                                repo.canonicalPath().canonicalPath(),
                                                parentGroupId, caps));
                            });
                });
    }

    /**
     * Authorized repository fetch by stable identity.
     *
     * <p>The flow is deliberately ordered as identity resolution, current RepositoryId ACL,
     * then post-allow detail and parent-navigation projection. The ACL receives only principal
     * plus stable RepositoryId. Denied and absent outcomes collapse to the same concealed 404
     * before parent resolution, route derivation, detail projection, navigation projection, or
     * Git work. Grant provenance remains inside the ACL result and is never inspected or exposed
     * by this orchestrator.</p>
     */
    public Mono<RepositoryCatalogDetail> findRepositoryDetail(
            String principalId, UUID repositoryId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        return repositoryIdentityResolution.resolveRepositoryId(repositoryId)
                .switchIfEmpty(repositoryNotFound())
                .flatMap(resolvedId -> repositoryReadAuthorization
                        .authorizeRepositoryRead(principalId, resolvedId)
                        .flatMap(decision -> {
                            if (decision instanceof RepositoryReadDecision.Denied) {
                                return repositoryNotFound();
                            }
                            return repositoryDetailProjection
                                    .projectRepositoryDetail(resolvedId)
                                    .switchIfEmpty(repositoryNotFound())
                                    .flatMap(projection -> authorizationPort
                                            .resolveCurrentPrincipalCapabilities(
                                                    principalId,
                                                    projection.parentGroupId())
                                            .map(parentCapabilities -> {
                                                Set<String> projectedCapabilities =
                                                        new LinkedHashSet<>(parentCapabilities);
                                                // This affordance fact is projected only after the
                                                // RepositoryId ACL allowed the request. It is never
                                                // fed back into authorization.
                                                projectedCapabilities.add(
                                                        CAPABILITY_READ_REPOSITORY);
                                                return new RepositoryCatalogDetail(
                                                        projection.repositoryId().value(),
                                                        projection.repositoryName().value(),
                                                        projection.canonicalPath(),
                                                        projection.parentGroupId(),
                                                        Set.copyOf(projectedCapabilities),
                                                        projection.createdAt(), projection.repositoryKind());
                                            }));
                        }));
    }

    private static <T> Mono<T> repositoryNotFound() {
        return Mono.error(new GroupCatalogResourceNotFoundException(
                "repository is absent or not readable"));
    }

    private static <T> T requirePort(Object candidate, Class<T> portType) {
        if (!portType.isInstance(candidate)) {
            throw new IllegalArgumentException(
                    "Repository query adapter must also implement " + portType.getSimpleName());
        }
        return portType.cast(candidate);
    }

    /**
     * Ensures the legacy {@code namespace_group(path)} rows exist for the given
     * canonical group path so {@code catalog_repository.group_path} satisfies
     * its foreign key. Each row is an idempotent {@code INSERT OR IGNORE}; this
     * is application orchestration, never a domain decision or adapter policy.
     */
    private Mono<Void> ensureGroupRows(NamespacePath groupPath) {
        List<String> segments = groupPath.segments();
        List<GroupRow> rows = new ArrayList<>();
        List<String> prefix = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            prefix.add(segments.get(i));
            NamespacePath path = new NamespacePath(List.copyOf(prefix));
            NamespacePath parent = i == 0
                    ? null
                    : new NamespacePath(List.copyOf(prefix.subList(0, i)));
            rows.add(new GroupRow(path, parent));
        }
        return Flux.fromIterable(rows)
                .concatMap(repositoryCommands::createGroup)
                .then();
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
