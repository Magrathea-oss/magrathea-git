package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.GroupCatalogCommands;
import works.magrathea.git.namespace.catalog.application.GroupCatalogQueries;
import works.magrathea.git.namespace.catalog.application.GroupCatalogSiblingConflictException;
import works.magrathea.git.namespace.catalog.application.GroupPage;
import works.magrathea.git.namespace.catalog.application.RepositoryPage;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;

/**
 * Thin WebFlux RouterFunction adapter for the namespace-catalog group REST API.
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: each handler
 * extracts the principal identity and request value, delegates to the application
 * use case and the typed {@link GroupCatalogAuthorizationPort} ACL, then maps the
 * outcome to a reactive {@link ServerResponse} through configured codecs. The
 * adapter contains no domain rules, orchestration, persistence, or authorization
 * policy.</p>
 *
 * <p>Reactive cardinality is preserved: one group fetch emits one result
 * ({@code Mono}); one group-navigation request emits one bounded page. No
 * {@code block}, {@code subscribe}, or unbounded collection occurs in production
 * chains; blocking repository/projection work runs behind its dedicated bounded
 * scheduler in the infrastructure adapter.</p>
 *
 * <p>HATEOAS {@code _links} are authorization-filtered affordances: a mutation
 * link is only advertised when the current principal may presently attempt it,
 * and following it repeats authentication, resolution, and execution-time
 * authorization. Omitting a link never acts as the enforcement boundary.</p>
 */
public final class NamespaceCatalogRestHandler {

    public static final String ROOT_LISTING_PATH = "/api/groups";
    // HATEOAS link templates (URI patterns, not RouterFunction patterns):
    // each %s is replaced with a stable GroupId when advertising an affordance.
    static final String GROUP_FETCH_TEMPLATE = "/api/groups/%s";
    static final String SUBGROUP_LISTING_TEMPLATE = "/api/groups/%s/groups";

    // RouterFunction path templates registered in routes(): these carry a real
    // {groupId} path variable so inbound requests with a stable UUID reach the
    // handlers. They are intentionally distinct from the %s link templates above.
    static final String GROUP_FETCH_ROUTE = "/api/groups/{groupId}";
    static final String SUBGROUP_LISTING_ROUTE = "/api/groups/{groupId}/groups";

    static final String SELF_REL = "self";
    static final String CREATE_ROOT_GROUP_REL =
            "urn:magrathea-git:rel:create-root-group";
    static final String CHILD_GROUPS_NAVIGATION_REL =
            "urn:magrathea-git:rel:child-groups-navigation";

    static final String CAPABILITY_CREATE_ROOT_GROUP = "CREATE_ROOT_GROUP";
    static final String CAPABILITY_CREATE_SUBGROUP = "CREATE_SUBGROUP";
    static final String CAPABILITY_LIST_GROUPS = "LIST_GROUPS";
    static final String CAPABILITY_READ_GROUP = "READ_GROUP";

    static final int DEFAULT_PAGE_LIMIT = 50;

    private static final MediaType HAL_JSON =
            MediaType.parseMediaType("application/hal+json");
    private static final MediaType APPLICATION_JSON = MediaType.APPLICATION_JSON;
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final GroupCatalogCommands commands;
    private final GroupCatalogQueries queries;
    private final GroupCatalogAuthorizationPort authorizationPort;
    private final int pageLimit;

    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogCommands commands,
            GroupCatalogQueries queries,
            GroupCatalogAuthorizationPort authorizationPort) {
        this(publicOrigin, commands, queries, authorizationPort, DEFAULT_PAGE_LIMIT);
    }

    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogCommands commands,
            GroupCatalogQueries queries,
            GroupCatalogAuthorizationPort authorizationPort,
            int pageLimit) {
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.commands = Objects.requireNonNull(commands, "commands");
        this.queries = Objects.requireNonNull(queries, "queries");
        this.authorizationPort = Objects.requireNonNull(
                authorizationPort, "authorizationPort");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException(
                    "An absolute public origin URI is required");
        }
        if (pageLimit <= 0) {
            throw new IllegalArgumentException("pageLimit must be positive");
        }
        this.pageLimit = pageLimit;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(ROOT_LISTING_PATH, this::listRootGroups)
                .GET(GROUP_FETCH_ROUTE, this::fetchGroup)
                .GET(SUBGROUP_LISTING_ROUTE, this::listSubgroups)
                .POST(ROOT_LISTING_PATH, this::createRootGroup)
                .POST(SUBGROUP_LISTING_ROUTE, this::createSubgroup)
                .build();
    }

    private Mono<ServerResponse> listRootGroups(ServerRequest request) {
        return principalId(request)
                .flatMap(this::buildRootGroupListing)
                .flatMap(body -> ServerResponse.ok()
                        .contentType(HAL_JSON)
                        .bodyValue(body))
                .onErrorResume(NamespaceCatalogRestHandler::problemResponse);
    }

    private Mono<ServerResponse> fetchGroup(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> buildGroupRepresentation(
                        principalId, groupId(request)))
                .flatMap(body -> ServerResponse.ok()
                        .contentType(APPLICATION_JSON)
                        .bodyValue(body))
                .onErrorResume(NamespaceCatalogRestHandler::problemResponse);
    }

    private Mono<ServerResponse> listSubgroups(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> buildSubgroupListing(
                        principalId, groupId(request)))
                .flatMap(body -> ServerResponse.ok()
                        .contentType(HAL_JSON)
                        .bodyValue(body))
                .onErrorResume(NamespaceCatalogRestHandler::problemResponse);
    }

    private Mono<ServerResponse> createRootGroup(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> request.bodyToMono(CreateRootGroupRequest.class)
                        .flatMap(payload -> buildCreateRootGroup(
                                principalId, GroupSlug.of(payload.slug()))))
                .flatMap(body -> ServerResponse.status(HttpStatus.CREATED)
                        .contentType(APPLICATION_JSON)
                        .bodyValue(body))
                .onErrorResume(NamespaceCatalogRestHandler::problemResponse);
    }

    private Mono<ServerResponse> createSubgroup(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> request.bodyToMono(CreateSubgroupRequest.class)
                        .flatMap(payload -> buildCreateSubgroup(
                                principalId, groupId(request), GroupSlug.of(payload.slug()))))
                .flatMap(body -> ServerResponse.status(HttpStatus.CREATED)
                        .contentType(APPLICATION_JSON)
                        .bodyValue(body))
                .onErrorResume(NamespaceCatalogRestHandler::problemResponse);
    }

    /**
     * Builds the bounded root-group listing representation for the given principal.
     *
     * @param principalId the authenticated principal identifier
     * @return a {@code Mono} emitting the HAL page representation
     */
    public Mono<Map<String, Object>> buildRootGroupListing(String principalId) {
        Objects.requireNonNull(principalId, "principalId");
        return authorizationPort.resolveCurrentPrincipalCapabilities(principalId, null)
                .flatMap(caps -> queries.listRootGroups(pageLimit)
                        .map(page -> pageRepresentation(
                                ROOT_LISTING_PATH, page, caps, true, false)));
    }

    /**
     * Builds the group representation for the given principal and stable {@link GroupId}.
     *
     * <p>Route-to-identity resolution is already complete before this call: the
     * request carries a stable {@link GroupId}, and authorization is delegated
     * against that identity at execution time before any projection is built.
     * Absent and unreadable groups collapse to the same {@link ResourceNotFoundException}
     * so the concealed RFC 9457 404 is indistinguishable.</p>
     *
     * @param principalId the authenticated principal identifier
     * @param groupId     the stable group identity
     * @return the group payload, or a concealed 404 error for absent/unreadable groups
     */
    public Mono<Map<String, Object>> buildGroupRepresentation(
            String principalId, GroupId groupId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(groupId, "groupId");
        return authorizationPort.resolveCurrentPrincipalCapabilities(principalId, groupId)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_READ_GROUP)) {
                        return Mono.error(new ResourceNotFoundException(
                                "group is absent or not readable"));
                    }
                    Mono<Group> group = queries.findGroupById(groupId)
                            .switchIfEmpty(Mono.error(new ResourceNotFoundException(
                                    "group is absent or not readable")));
                    // Bounded one-level page of immediate child groups and
                    // immediate repositories of this group. Neither ever
                    // projects a recursive descendant tree.
                    Mono<GroupPage> children = queries.listSubgroups(groupId, pageLimit);
                    Mono<RepositoryPage> repositories =
                            queries.listRepositories(groupId, pageLimit);
                    return Mono.zip(group, children, repositories)
                            .map(tuple -> groupRepresentation(
                                    groupId, tuple.getT1(), caps,
                                    tuple.getT2(), tuple.getT3()));
                });
    }

    /**
     * Builds the immediate-subgroup listing page for the given principal and parent.
     *
     * @param principalId the authenticated principal identifier
     * @param parentId    the stable parent {@link GroupId}
     * @return the bounded one-level HAL page representation
     */
    public Mono<Map<String, Object>> buildSubgroupListing(
            String principalId, GroupId parentId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(parentId, "parentId");
        return authorizationPort.resolveCurrentPrincipalCapabilities(principalId, parentId)
                .flatMap(caps -> queries.listSubgroups(parentId, pageLimit)
                        .map(page -> pageRepresentation(
                                String.format(SUBGROUP_LISTING_TEMPLATE,
                                        parentId.value().toString()),
                                page, caps, false, true)));
    }

    /**
     * Builds the created root-group representation for the given principal.
     *
     * @param principalId the authenticated principal identifier
     * @param slug        the admitted root slug, validated by the domain grammar
     * @return the created group payload, or a 403 denial when the principal lacks
     *         root-group creation authorization
     */
    public Mono<Map<String, Object>> buildCreateRootGroup(
            String principalId, GroupSlug slug) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(slug, "slug");
        return authorizationPort.resolveCurrentPrincipalCapabilities(principalId, null)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_CREATE_ROOT_GROUP)) {
                        return Mono.error(new GroupCatalogAuthorizationDeniedException(
                                "principal may not create root groups"));
                    }
                    return commands.createRootGroup(slug)
                            .map(group -> groupRepresentation(
                                    group.id(), group, caps));
                });
    }

    /**
     * Builds the created subgroup representation for the given principal.
     *
     * <p>Authorization is resolved against the stable parent {@link GroupId} at
     * execution time before any subgroup, reservation, or route is created. An
     * absent parent collapses to the concealed 404; an unauthorized principal is
     * denied with a 403 before anything is created.</p>
     *
     * @param principalId the authenticated principal identifier
     * @param parentId    the stable parent {@link GroupId}
     * @param slug        the admitted subgroup slug, validated by the domain grammar
     * @return the created subgroup payload, or a denial/404 error
     */
    public Mono<Map<String, Object>> buildCreateSubgroup(
            String principalId, GroupId parentId, GroupSlug slug) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(parentId, "parentId");
        Objects.requireNonNull(slug, "slug");
        return authorizationPort.resolveCurrentPrincipalCapabilities(principalId, parentId)
                .flatMap(caps -> {
                    if (!caps.contains(CAPABILITY_CREATE_SUBGROUP)) {
                        return Mono.error(new GroupCatalogAuthorizationDeniedException(
                                "principal may not create subgroups"));
                    }
                    return commands.createSubgroup(parentId, slug)
                            .switchIfEmpty(Mono.error(new ResourceNotFoundException(
                                    "parent group is absent or not readable")))
                            .map(group -> groupRepresentation(
                                    group.id(), group, caps));
                });
    }

    private Map<String, Object> pageRepresentation(
            String path,
            GroupPage page,
            Set<String> capabilities,
            boolean advertiseCreateRootGroup,
            boolean advertiseCreateSubgroup) {
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(URI.create(path));
        if (advertiseCreateRootGroup
                && capabilities.contains(CAPABILITY_CREATE_ROOT_GROUP)) {
            hal = hal.urnLink("create-root-group", URI.create(ROOT_LISTING_PATH));
        }
        if (advertiseCreateSubgroup
                && capabilities.contains(CAPABILITY_CREATE_SUBGROUP)) {
            hal = hal.urnLink("create-subgroup", URI.create(path));
        }
        Map<String, Object> built = hal.build();
        @SuppressWarnings("unchecked")
        Map<String, Object> links = (Map<String, Object>) built.get("_links");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("_links", links);
        result.put("page", Map.of(
                "limit", page.limit(),
                "complete", page.complete(),
                "truncated", page.truncated()));
        result.put("groups", page.groups().stream()
                .map(group -> groupSummary(group.id(), group, capabilities))
                .toList());
        return Map.copyOf(result);
    }

    /**
     * Group representation for a freshly created group (no immediate children or
     * repositories yet): delegates to the bounded one-level form with empty pages.
     */
    private Map<String, Object> groupRepresentation(
            GroupId groupId, Group group, Set<String> capabilities) {
        return groupRepresentation(
                groupId, group, capabilities,
                new GroupPage(java.util.List.of(), pageLimit, false),
                new RepositoryPage(java.util.List.of(), pageLimit, false));
    }

    private Map<String, Object> groupRepresentation(
            GroupId groupId, Group group, Set<String> capabilities,
            GroupPage children, RepositoryPage repositories) {
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(URI.create(String.format(GROUP_FETCH_TEMPLATE,
                        groupId.value().toString())));
        if (capabilities.contains(CAPABILITY_READ_GROUP)
                || capabilities.contains(CAPABILITY_LIST_GROUPS)) {
            hal = hal.urnLink("child-groups-navigation",
                    URI.create(String.format(SUBGROUP_LISTING_TEMPLATE,
                            groupId.value().toString())));
        }
        if (capabilities.contains(CAPABILITY_CREATE_SUBGROUP)) {
            hal = hal.urnLink("create-subgroup",
                    URI.create(String.format(SUBGROUP_LISTING_TEMPLATE,
                            groupId.value().toString())));
        }
        Map<String, Object> built = hal.build();
        @SuppressWarnings("unchecked")
        Map<String, Object> links = (Map<String, Object>) built.get("_links");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("groupId", groupId.value().toString());
        result.put("slug", group.slug().value());
        result.put("scope",
                group.scope() instanceof InstallationRootScope
                        ? "installation-root"
                        : "subgroup");
        if (group.scope() instanceof SubgroupScope subgroupScope) {
            result.put("parentGroupId", subgroupScope.parentId().value().toString());
        }
        result.put("route", group.route().canonicalPath());
        // Bounded one-level immediate children and repositories (never a
        // recursive descendant tree), authorization-filtered affordances.
        result.put("children", children.groups().stream()
                .map(child -> childSummary(child.id(), child, capabilities))
                .toList());
        result.put("repositories", repositories.repositories().stream()
                .map(repo -> Map.of(
                        "repositoryId", repo.repositoryId().toString(),
                        "name", repo.name(),
                        "canonicalPath", repo.canonicalPath()))
                .toList());
        result.put("_links", links);
        return Map.copyOf(result);
    }

    /**
     * One-level summary of an immediate child {@link Group} with
     * authorization-filtered {@code _links}. Never nests deeper descendants.
     */
    private Map<String, Object> childSummary(
            GroupId groupId, Group group, Set<String> capabilities) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("groupId", groupId.value().toString());
        result.put("slug", group.slug().value());
        if (group.scope() instanceof SubgroupScope subgroupScope) {
            result.put("parentGroupId", subgroupScope.parentId().value().toString());
        }
        result.put("route", group.route().canonicalPath());
        Map<String, Object> links = new LinkedHashMap<>();
        links.put(SELF_REL, Map.of(
                "href", publicOrigin.resolve(String.format(
                        GROUP_FETCH_TEMPLATE, groupId.value().toString())).toASCIIString(),
                "templated", false));
        if (capabilities.contains(CAPABILITY_READ_GROUP)
                || capabilities.contains(CAPABILITY_LIST_GROUPS)) {
            links.put(CHILD_GROUPS_NAVIGATION_REL, Map.of(
                    "href", publicOrigin.resolve(String.format(
                            SUBGROUP_LISTING_TEMPLATE, groupId.value().toString())).toASCIIString(),
                    "templated", false));
        }
        result.put("_links", Map.copyOf(links));
        return Map.copyOf(result);
    }

    private Map<String, Object> groupSummary(
            GroupId groupId, Group group, Set<String> capabilities) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("groupId", groupId.value().toString());
        result.put("slug", group.slug().value());
        if (group.scope() instanceof SubgroupScope subgroupScope) {
            result.put("parentGroupId", subgroupScope.parentId().value().toString());
        }
        result.put("route", group.route().canonicalPath());
        result.put("_links", Map.of(
                "self", Map.of(
                        "href", publicOrigin.resolve(String.format(
                                GROUP_FETCH_TEMPLATE,
                                groupId.value().toString())).toASCIIString(),
                        "templated", false),
                CHILD_GROUPS_NAVIGATION_REL, Map.of(
                        "href", publicOrigin.resolve(String.format(
                                SUBGROUP_LISTING_TEMPLATE,
                                groupId.value().toString())).toASCIIString(),
                        "templated", false)));
        return Map.copyOf(result);
    }

    private static Mono<String> principalId(ServerRequest request) {
        return request.principal()
                .map(Principal::getName)
                .switchIfEmpty(Mono.error(new GroupCatalogAuthorizationDeniedException(
                        "authentication is required")));
    }

    private static GroupId groupId(ServerRequest request) {
        String value = request.pathVariable("groupId");
        try {
            return GroupId.of(java.util.UUID.fromString(value));
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException("group is absent or not readable");
        }
    }

    private static Mono<ServerResponse> problemResponse(Throwable error) {
        if (error instanceof ResourceNotFoundException) {
            return problem(HttpStatus.NOT_FOUND,
                    "urn:magrathea-git:problem:resource-not-found",
                    "Resource Not Found",
                    "The requested resource does not exist or is not readable.");
        }
        if (error instanceof GroupCatalogSiblingConflictException) {
            return problem(HttpStatus.CONFLICT,
                    "urn:magrathea-git:problem:sibling-conflict",
                    "Sibling Conflict",
                    "A sibling already reserves that slug under the same parent scope.");
        }
        if (error instanceof GroupCatalogAuthorizationDeniedException) {
            return problem(HttpStatus.FORBIDDEN,
                    "urn:magrathea-git:problem:forbidden",
                    "Forbidden",
                    "The principal may not perform that namespace-catalog action.");
        }
        if (error instanceof IllegalArgumentException) {
            return problem(HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request body does not match the expected schema.");
        }
        return problem(HttpStatus.INTERNAL_SERVER_ERROR,
                "urn:magrathea-git:problem:internal-error",
                "Internal Error",
                "The request could not be completed.");
    }

    private static Mono<ServerResponse> problem(
            HttpStatus status,
            String type,
            String title,
            String detail) {
        Map<String, Object> body = new ProblemBuilder()
                .type(type)
                .title(title)
                .status(status.value())
                .detail(detail)
                .build();
        return ServerResponse.status(status)
                .contentType(APPLICATION_PROBLEM_JSON)
                .bodyValue(body);
    }

    /** Inbound transport shape for {@code POST /api/groups}; never used for policy. */
    public record CreateRootGroupRequest(String slug) {
        public CreateRootGroupRequest {
            Objects.requireNonNull(slug, "slug");
        }
    }

    /** Inbound transport shape for {@code POST /api/groups/{groupId}/groups}; never used for policy. */
    public record CreateSubgroupRequest(String slug) {
        public CreateSubgroupRequest {
            Objects.requireNonNull(slug, "slug");
        }
    }
}
