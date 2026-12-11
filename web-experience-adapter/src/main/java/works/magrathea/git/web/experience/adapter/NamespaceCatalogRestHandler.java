package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.GroupCatalogSiblingConflictException;
import works.magrathea.git.namespace.catalog.application.GroupPage;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationPort.Result;
import works.magrathea.git.namespace.catalog.application.RepositoryPage;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationIntegrityException.Reason;
import works.magrathea.git.web.experience.application.ReadRepositoryWebDetail;

/**
 * Thin WebFlux RouterFunction adapter for the namespace-catalog group REST API.
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: each handler
 * extracts the principal identity and request value, delegates group/read
 * behavior to {@link GroupCatalogService} and READY Repository creation to
 * {@link OnlineVanillaRepositoryReadyCreationPort}, then maps the outcome to a
 * reactive {@link ServerResponse} through configured codecs. ACL resolution,
 * authorization enforcement, process coordination, and multi-query orchestration
 * live in the application layer; the adapter performs no authorization policy,
 * orchestration, persistence, or domain rules.</p>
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

    // Repository REST link templates (URI patterns): %s is a stable GroupId for
    // the listing template or a stable repository identity for the fetch one.
    static final String REPOSITORY_LISTING_TEMPLATE = "/api/groups/%s/repositories";
    static final String REPOSITORY_FETCH_TEMPLATE = "/api/repositories/%s";

    // Repository code-view navigation link templates (URI patterns): %s is the
    // stable repository identity. These affordances are advertised on the
    // repository detail (page) representation and point to routes owned by
    // {@link RepositoryBrowsingRestHandler} (REQ-WEB-001).
    static final String REPOSITORY_CODE_TREE_TEMPLATE = "/api/repositories/%s/tree";
    static final String REPOSITORY_COMMITS_TEMPLATE = "/api/repositories/%s/commits";
    static final String REPOSITORY_PULL_REQUESTS_TEMPLATE =
            "/api/repositories/%s/pull-requests";
    static final String REPOSITORY_REFS_TEMPLATE = "/api/repositories/%s/refs";

    // RouterFunction path templates registered in routes(): these carry a real
    // {groupId} path variable so inbound requests with a stable UUID reach the
    // handlers. They are intentionally distinct from the %s link templates above.
    static final String GROUP_FETCH_ROUTE = "/api/groups/{groupId}";
    static final String SUBGROUP_LISTING_ROUTE = "/api/groups/{groupId}/groups";
    static final String REPOSITORY_LISTING_ROUTE =
            "/api/groups/{groupId}/repositories";
    public static final String REPOSITORY_FETCH_ROUTE = "/api/repositories/{repositoryId}";

    static final String SELF_REL = "self";
    static final String CREATE_ROOT_GROUP_REL =
            "urn:magrathea-git:rel:create-root-group";
    static final String CHILD_GROUPS_NAVIGATION_REL =
            "urn:magrathea-git:rel:child-groups-navigation";
    static final String CREATE_REPOSITORY_REL =
            "urn:magrathea-git:rel:create-repository";
    static final String REPOSITORIES_NAVIGATION_REL =
            "urn:magrathea-git:rel:repositories-navigation";
    static final String CODE_TREE_REL =
            "urn:magrathea-git:rel:code-tree";
    static final String COMMITS_REL =
            "urn:magrathea-git:rel:commits";
    static final String PULL_REQUESTS_REL =
            "urn:magrathea-git:rel:pull-requests";

    static final String CAPABILITY_CREATE_ROOT_GROUP = "CREATE_ROOT_GROUP";
    static final String CAPABILITY_CREATE_SUBGROUP = "CREATE_SUBGROUP";
    static final String CAPABILITY_LIST_GROUPS = "LIST_GROUPS";
    static final String CAPABILITY_READ_GROUP = "READ_GROUP";
    static final String CAPABILITY_CREATE_REPOSITORY = "CREATE_REPOSITORY";
    static final String CAPABILITY_LIST_REPOSITORIES = "LIST_REPOSITORIES";
    static final String CAPABILITY_READ_REPOSITORY = "READ_REPOSITORY";

    // Bounded repository-name transport shape (REQ-API-003): at most 100 chars,
    // starting with an alphanumeric and using only [A-Za-z0-9._-]. This is
    // transport-shape validation only; it performs no I/O or policy work.
    static final int MAX_REPOSITORY_NAME_LENGTH = 100;
    private static final java.util.regex.Pattern REPOSITORY_NAME_GRAMMAR =
            java.util.regex.Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,99}");

    static final int DEFAULT_PAGE_LIMIT = 50;

    private static final MediaType HAL_JSON =
            MediaType.parseMediaType("application/hal+json");
    private static final MediaType APPLICATION_JSON = MediaType.APPLICATION_JSON;
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final GroupCatalogService service;
    private final ReadRepositoryWebDetail repositoryDetails;
    private final OnlineVanillaRepositoryReadyCreationPort readyCreation;
    private final int pageLimit;
    private final Supplier<UUID> problemInstanceIds;
    private final Function<String, Optional<URI>> sshCloneLink;

    /** Read-only compatibility constructor; Repository creation fails closed. */
    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service) {
        this(publicOrigin, service, unavailableReadyCreation(),
                DEFAULT_PAGE_LIMIT, UUID::randomUUID);
    }

    public NamespaceCatalogRestHandler(URI publicOrigin, GroupCatalogService service,
            ReadRepositoryWebDetail repositoryDetails) {
        this(publicOrigin, service, unavailableReadyCreation(), DEFAULT_PAGE_LIMIT, UUID::randomUUID,
                canonicalPath -> Optional.empty(), repositoryDetails);
    }

    /** Production constructor with the authoritative READY-creation application boundary. */
    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service,
            OnlineVanillaRepositoryReadyCreationPort readyCreation) {
        this(publicOrigin, service, readyCreation,
                DEFAULT_PAGE_LIMIT, UUID::randomUUID);
    }

    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service,
            int pageLimit) {
        this(publicOrigin, service, unavailableReadyCreation(),
                pageLimit, UUID::randomUUID);
    }

    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service,
            OnlineVanillaRepositoryReadyCreationPort readyCreation,
            int pageLimit) {
        this(publicOrigin, service, readyCreation, pageLimit, UUID::randomUUID);
    }

    /**
     * Creates a read-only handler with an injectable RFC 9457 instance source.
     *
     * <p>The explicit READY-creation overload must be used by every create-capable
     * runtime. This compatibility overload fails closed for Repository POSTs.</p>
     */
    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service,
            int pageLimit,
            Supplier<UUID> problemInstanceIds) {
        this(publicOrigin, service, unavailableReadyCreation(),
                pageLimit, problemInstanceIds);
    }

    /**
     * Creates the handler with authoritative creation and an injectable RFC 9457
     * instance source. Production uses fresh opaque random problem identifiers.
     */
    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service,
            OnlineVanillaRepositoryReadyCreationPort readyCreation,
            int pageLimit,
            Supplier<UUID> problemInstanceIds) {
        this(publicOrigin, service, readyCreation, pageLimit, problemInstanceIds,
                canonicalPath -> Optional.empty());
    }

    /** Maps an already authorized canonical route to the running transport's advertised URI. */
    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service,
            OnlineVanillaRepositoryReadyCreationPort readyCreation,
            int pageLimit,
            Supplier<UUID> problemInstanceIds,
            Function<String, Optional<URI>> sshCloneLink) {
        this(publicOrigin, service, readyCreation, pageLimit, problemInstanceIds, sshCloneLink,
                new ReadRepositoryWebDetail(service, (principal, repository) -> Mono.empty()));
    }

    public NamespaceCatalogRestHandler(
            URI publicOrigin,
            GroupCatalogService service,
            OnlineVanillaRepositoryReadyCreationPort readyCreation,
            int pageLimit,
            Supplier<UUID> problemInstanceIds,
            Function<String, Optional<URI>> sshCloneLink,
            ReadRepositoryWebDetail repositoryDetails) {
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.service = Objects.requireNonNull(service, "service");
        this.repositoryDetails = Objects.requireNonNull(repositoryDetails, "repositoryDetails");
        this.readyCreation = Objects.requireNonNull(readyCreation, "readyCreation");
        this.problemInstanceIds = Objects.requireNonNull(
                problemInstanceIds, "problemInstanceIds");
        this.sshCloneLink = Objects.requireNonNull(sshCloneLink, "sshCloneLink");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException(
                    "An absolute public origin URI is required");
        }
        if (pageLimit <= 0) {
            throw new IllegalArgumentException("pageLimit must be positive");
        }
        this.pageLimit = pageLimit;
    }

    private static OnlineVanillaRepositoryReadyCreationPort unavailableReadyCreation() {
        return command -> Mono.error(new IllegalStateException(
                "READY Repository creation is not configured for this read-only handler"));
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(ROOT_LISTING_PATH, this::listRootGroups)
                .GET(GROUP_FETCH_ROUTE, this::fetchGroup)
                .GET(SUBGROUP_LISTING_ROUTE, this::listSubgroups)
                .POST(ROOT_LISTING_PATH, this::createRootGroup)
                .POST(SUBGROUP_LISTING_ROUTE, this::createSubgroup)
                .GET(REPOSITORY_LISTING_ROUTE, this::listRepositories)
                .POST(REPOSITORY_LISTING_ROUTE, this::createRepository)
                .GET(REPOSITORY_FETCH_ROUTE, this::fetchRepository)
                .build();
    }

    private Mono<ServerResponse> listRootGroups(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> service.listRootGroups(principalId)
                        .map(result -> pageRepresentation(
                                ROOT_LISTING_PATH, result.page(),
                                result.capabilities(), true, false)))
                .flatMap(body -> ServerResponse.ok()
                        .contentType(HAL_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Mono<ServerResponse> fetchGroup(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> service.findGroupDetail(
                        principalId, groupId(request))
                        .map(detail -> groupRepresentation(
                                detail.group().id(), detail.group(),
                                detail.capabilities(), detail.children(),
                                detail.repositories())))
                .flatMap(body -> ServerResponse.ok()
                        .contentType(APPLICATION_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Mono<ServerResponse> listSubgroups(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> {
                    GroupId parentId = groupId(request);
                    return service.listSubgroups(principalId, parentId)
                            .map(result -> pageRepresentation(
                                    String.format(SUBGROUP_LISTING_TEMPLATE,
                                            parentId.value().toString()),
                                    result.page(), result.capabilities(),
                                    false, true));
                })
                .flatMap(body -> ServerResponse.ok()
                        .contentType(HAL_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Mono<ServerResponse> createRootGroup(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> request.bodyToMono(CreateRootGroupRequest.class)
                        .flatMap(payload -> service.createRootGroup(
                                principalId, GroupSlug.of(payload.slug()))
                                .map(result -> groupRepresentation(
                                        result.group().id(), result.group(),
                                        result.capabilities()))))
                .flatMap(body -> ServerResponse.status(HttpStatus.CREATED)
                        .contentType(APPLICATION_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Mono<ServerResponse> createSubgroup(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> request.bodyToMono(CreateSubgroupRequest.class)
                        .flatMap(payload -> service.createSubgroup(
                                principalId, groupId(request),
                                GroupSlug.of(payload.slug()))
                                .map(result -> groupRepresentation(
                                        result.group().id(), result.group(),
                                        result.capabilities()))))
                .flatMap(body -> ServerResponse.status(HttpStatus.CREATED)
                        .contentType(APPLICATION_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Mono<ServerResponse> listRepositories(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> {
                    GroupId parentId = groupId(request);
                    var params = request.queryParams().get("after");
                    if (params != null && params.size() != 1) {
                        throw new IllegalArgumentException("Expected one repository page cursor");
                    }
                    var after = params == null ? Optional.<String>empty() : Optional.of(params.getFirst());
                    return service.listRepositories(principalId, parentId, after)
                            .map(result -> repositoryPageRepresentation(
                                    parentId, result.page(), result.capabilities(), after));
                })
                .flatMap(body -> ServerResponse.ok()
                        .contentType(HAL_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Mono<ServerResponse> createRepository(ServerRequest request) {
        return principalUuid(request)
                .flatMap(principalId -> {
                    GroupId parentId = stableGroupId(request);
                    UUID idempotencyKey = idempotencyKey(request);
                    return request.bodyToMono(CreateRepositoryRequest.class)
                            .map(payload -> new OnlineVanillaRepositoryCreationCommand(
                                    idempotencyKey,
                                    principalId,
                                    parentId,
                                    new RepositoryName(
                                            validateRepositoryName(payload.name()))));
                })
                .flatMap(readyCreation::createReady)
                .flatMap(result -> {
                    String location = String.format(
                            REPOSITORY_FETCH_TEMPLATE,
                            result.repositoryId().value().toString());
                    return ServerResponse.created(URI.create(location))
                            .contentType(APPLICATION_JSON)
                            .bodyValue(readyRepositoryRepresentation(result, location));
                })
                .onErrorResume(this::problemResponse);
    }

    private Mono<ServerResponse> fetchRepository(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> repositoryDetails.read(principalId, repositoryId(request)))
                .map(this::repositoryDetailRepresentation)
                .flatMap(body -> ServerResponse.ok()
                        .contentType(APPLICATION_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private ReadyRepositoryResponse readyRepositoryRepresentation(
            Result result, String relativeLocation) {
        String self = publicOrigin.resolve(relativeLocation).toASCIIString();
        return new ReadyRepositoryResponse(
                result.repositoryId().value().toString(),
                result.parentGroupId().value().toString(),
                result.repositoryName().value(),
                result.repositoryKind().name(),
                result.repositoryState().name(),
                result.canonicalRoute(),
                new ReadyLinks(new ReadySelfLink(self, false)));
    }

    /**
     * Bounded one-level repository listing representation with authorization-
     * filtered HATEOAS links for page navigation and a {@code create-repository}
     * mutation affordance only when the principal may create repositories.
     */
    private Map<String, Object> repositoryPageRepresentation(
            GroupId parentGroupId,
            RepositoryPage page,
            Set<String> capabilities,
            Optional<String> after) {
        String listing = REPOSITORY_LISTING_TEMPLATE.formatted(parentGroupId.value());
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(URI.create(after.map(token -> listing + "?after=" + token).orElse(listing)));
        if (after.isPresent()) {
            hal = hal.link("first", URI.create(listing));
        }
        if (page.nextCursor().isPresent()) {
            hal = hal.link("next", URI.create(listing + "?after=" + page.nextCursor().orElseThrow()));
        }
        if (capabilities.contains(CAPABILITY_CREATE_REPOSITORY)) {
            hal = hal.urnLink("create-repository", URI.create(listing));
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
        result.put("repositories", page.repositories().stream()
                .map(repo -> repositorySummary(repo.repositoryId(), repo.name(),
                        repo.canonicalPath(), parentGroupId, capabilities))
                .toList());
        return Map.copyOf(result);
    }

    /**
     * Repository representation (created or fetched by stable identity) with
     * authorization-filtered HATEOAS {@code _links}. The {@code repositories-
     * navigation} and {@code create-repository} affordances are only advertised
     * when the principal may read/list/create repositories; omitting a link
     * never acts as the enforcement boundary.
     */
    private Map<String, Object> repositoryDetailRepresentation(
            ReadRepositoryWebDetail.Detail projection) {
        var detail = projection.repository();
        Set<String> capabilities = detail.capabilities();
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(URI.create(String.format(REPOSITORY_FETCH_TEMPLATE,
                        detail.repositoryId().toString())));
        if (detail.parentGroupId() != null
                && (capabilities.contains(CAPABILITY_READ_REPOSITORY)
                        || capabilities.contains(CAPABILITY_LIST_REPOSITORIES))) {
            hal = hal.urnLink("repositories-navigation",
                    URI.create(String.format(REPOSITORY_LISTING_TEMPLATE,
                            detail.parentGroupId().value().toString())));
        }
        if (detail.parentGroupId() != null
                && capabilities.contains(CAPABILITY_CREATE_REPOSITORY)) {
            hal = hal.urnLink("create-repository",
                    URI.create(String.format(REPOSITORY_LISTING_TEMPLATE,
                            detail.parentGroupId().value().toString())));
        }
        // The application projection supplies Code Review navigation separately from Git reads.
        if (capabilities.contains(CAPABILITY_READ_REPOSITORY)) {
            String repositoryId = detail.repositoryId().toString();
            hal = hal.urnLink("code-tree",
                    URI.create(String.format(REPOSITORY_CODE_TREE_TEMPLATE, repositoryId)))
                    .urnLink("commits",
                            URI.create(String.format(REPOSITORY_COMMITS_TEMPLATE, repositoryId)))
                    .urnLink("repository-web-shell", URI.create("/"))
                    .urnPathTemplateLink("pull-request-detail",
                            URI.create(REPOSITORY_PULL_REQUESTS_TEMPLATE.formatted(repositoryId)), "pullRequestId");
            if (projection.reviewNavigationAvailable()) {
                var reviews = REPOSITORY_PULL_REQUESTS_TEMPLATE.formatted(repositoryId);
                hal = hal.urnLink("pull-requests", URI.create(reviews))
                        .urnLink("closed-pull-requests", URI.create(reviews + "?state=closed"))
                        .urnLink("merged-pull-requests", URI.create(reviews + "?state=merged"))
                        .urnTemplateLink("search-pull-requests", URI.create(reviews), "state", "q", "cursor")
                        .urnTemplateLink("review-activity",
                                URI.create(PullRequestRestHandler.REVIEW_ACTIVITY_TEMPLATE.formatted(repositoryId)), "before");
            }
            if (projection.reviewNavigationTemporarilyUnavailable()) {
                hal = hal.urnLink("recover-pull-requests",
                        URI.create(REPOSITORY_PULL_REQUESTS_TEMPLATE.formatted(repositoryId)))
                        .urnTemplateLink("recover-search-pull-requests",
                                URI.create(REPOSITORY_PULL_REQUESTS_TEMPLATE.formatted(repositoryId)),
                                "state", "q", "cursor");
            }
            hal = hal.urnTemplateLink("file",
                    URI.create(String.format(RepositoryBrowsingRestHandler.FILE_TEMPLATE, repositoryId)),
                    "commitId", "path");
            hal = hal.urnTemplateLink("submodule",
                    URI.create(RepositoryBrowsingRestHandler.SUBMODULE_TEMPLATE.formatted(repositoryId)), "commitId", "path");
            hal = hal.urnTemplateLink("symlink",
                    URI.create(RepositoryBrowsingRestHandler.SYMLINK_TEMPLATE.formatted(repositoryId)), "commitId", "path");
            hal = hal.urnLink("statistics", URI.create("/api/repositories/" + repositoryId + "/statistics"));
            hal = hal.urnLink("languages", URI.create("/api/repositories/" + repositoryId + "/languages"));
            hal = hal.urnTemplateLink("commit-lookup",
                    URI.create(RepositoryBrowsingRestHandler.COMMIT_LOOKUP_TEMPLATE.formatted(repositoryId)), "prefix");
            hal = hal.urnTemplateLink("commit-authors",
                    URI.create(RepositoryCommitAuthorsRestHandler.TEMPLATE.formatted(repositoryId)), "commitId");
            hal = hal.urnTemplateLink("push-activity",
                    URI.create(RepositoryPushActivityRestHandler.TEMPLATE.formatted(repositoryId)), "before");
            hal = hal.urnTemplateLink(
                    "repository-refs",
                    URI.create(String.format(REPOSITORY_REFS_TEMPLATE, repositoryId)),
                    "branchLimit",
                    "tagLimit");
            hal = hal.urnTemplateLink("repository-branches",
                    URI.create(String.format(RepositoryRefRestHandler.BRANCHES_TEMPLATE, repositoryId)),
                    "branchLimit", "q", "activity", "cursor", "activityAsOf", "integration");
            hal = hal.urnTemplateLink("repository-tags",
                    URI.create(String.format(RepositoryRefRestHandler.TAGS_TEMPLATE, repositoryId)),
                    "tagLimit", "q", "cursor", "order", "mergedInto", "pointsAt");
            hal = hal.urnTemplateLink("branch-feed", URI.create(String.format("/api/repositories/%s/branch-feed", repositoryId)), "ref");
            hal = hal.urnTemplateLink("file-search", URI.create("/api/repositories/" + repositoryId + "/file-search"),
                    "commitId", "q", "path", "page");
            hal = hal.urnTemplateLink("code-search", URI.create("/api/repositories/" + repositoryId + "/code-search"),
                    "commitId", "q", "path", "match");
            hal = hal.urnTemplateLink("commit-search", URI.create(String.format("/api/repositories/%s/commit-search", repositoryId)),
                    "commitId", "author", "message", "since", "until", "traversal", "cursor", "path", "changedText",
                    "patchPattern", "changedObject", "commitType", "excludeCommit", "pathHistory", "ancestryPath");
            hal = hal.urnTemplateLink("blame", URI.create(String.format("/api/repositories/%s/blame", repositoryId)),
                    "commitId", "path", "start", "mode", "movement", "whitespace", "traversal");
            hal = hal.urnTemplateLink("file-raw", URI.create("/api/repositories/" + repositoryId + "/file-raw"),
                    "commitId", "path");
            hal = hal.urnTemplateLink("source-archive",
                    URI.create("/api/repositories/" + repositoryId + "/source-archive"), "commitId", "path");
            hal = hal.urnTemplateLink("source-archive-tar-gz",
                    URI.create("/api/repositories/" + repositoryId + "/source-archive-tar-gz"), "commitId", "path");
            hal = hal.urnTemplateLink("file-download", URI.create("/api/repositories/" + repositoryId + "/file-download"),
                    "commitId", "path");
            hal = hal.urnTemplateLink("file-history",
                    URI.create(String.format("/api/repositories/%s/file-history", repositoryId)),
                    "commitId", "path", "since", "until", "cursor", "traversal");
            hal = hal.urnTemplateLink("compare",
                    URI.create(String.format("/api/repositories/%s/compare", repositoryId)),
                    "base", "head", "method", "commitPage", "filePage", "copies", "path", "whitespace", "context",
                    "commitSide", "ancestor", "patchEquivalence", "renames");
            hal = hal.urnTemplateLink("commit-detail",
                    URI.create(String.format("/api/repositories/%s/commit", repositoryId)),
                    "commitId", "parentId", "whitespace", "filePage", "fileFilter", "copies", "context");
            Optional<URI> cloneUri = sshCloneLink.apply(detail.canonicalPath());
            if (cloneUri.isPresent()) {
                hal = hal.urnLink("clone-ssh", cloneUri.orElseThrow());
            }
        }
        Map<String, Object> built = hal.build();
        @SuppressWarnings("unchecked")
        Map<String, Object> links = (Map<String, Object>) built.get("_links");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", detail.repositoryId().toString());
        result.put("name", detail.name());
        result.put("canonicalPath", detail.canonicalPath());
        if (capabilities.contains(CAPABILITY_READ_REPOSITORY) && projection.reviewNavigationDenied()) {
            result.put("reviewCollectionAccess", "denied");
        }
        detail.createdAt().ifPresent(instant -> result.put("createdAt", instant.toString()));
        if (detail.parentGroupId() != null) {
            result.put("parentGroupId", detail.parentGroupId().value().toString());
        }
        result.put("_links", links);
        return Map.copyOf(result);
    }

    /**
     * One-level repository summary with authorization-filtered {@code _links}
     * used inside a bounded listing; never nests children or a descendant tree.
     *
     * <p>The repository-detail {@code self} link is emitted only when the current
     * principal has {@code READ_REPOSITORY} for the repository's owning group; a
     * principal granted only {@code LIST_REPOSITORIES} (without {@code READ_REPOSITORY})
     * sees a listing that omits each item's detail link so the page never
     * advertises a detail resource that principal cannot access (REQ-WEB-028).
     * Omitting a link never acts as the enforcement boundary.</p>
     */
    private Map<String, Object> repositorySummary(
            UUID repositoryId, String name, String canonicalPath,
            GroupId parentGroupId, Set<String> capabilities) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", repositoryId.toString());
        result.put("name", name);
        result.put("canonicalPath", canonicalPath);
        Map<String, Object> links = new LinkedHashMap<>();
        if (capabilities.contains(CAPABILITY_READ_REPOSITORY)) {
            links.put(SELF_REL, Map.of(
                    "href", publicOrigin.resolve(String.format(
                            REPOSITORY_FETCH_TEMPLATE, repositoryId.toString())).toASCIIString(),
                    "templated", false));
            links.put(REPOSITORIES_NAVIGATION_REL, Map.of(
                    "href", publicOrigin.resolve(String.format(
                            REPOSITORY_LISTING_TEMPLATE,
                            parentGroupId.value().toString())).toASCIIString(),
                    "templated", false));
        }
        result.put("_links", Map.copyOf(links));
        return Map.copyOf(result);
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

    private static Mono<UUID> principalUuid(ServerRequest request) {
        return principalId(request).map(name -> {
            try {
                UUID principalId = UUID.fromString(name);
                if (!principalId.toString().equals(name)) {
                    throw new IllegalArgumentException("Non-canonical principal UUID");
                }
                return principalId;
            } catch (IllegalArgumentException failure) {
                throw new GroupCatalogAuthorizationDeniedException(
                        "authenticated principal is not a canonical UUID");
            }
        });
    }

    private static GroupId groupId(ServerRequest request) {
        String value = request.pathVariable("groupId");
        try {
            return GroupId.of(java.util.UUID.fromString(value));
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException("group is absent or not readable");
        }
    }

    private static GroupId stableGroupId(ServerRequest request) {
        String value = request.pathVariable("groupId");
        try {
            UUID parsed = UUID.fromString(value);
            if (!parsed.toString().equals(value)) {
                throw new IllegalArgumentException("Non-canonical GroupId");
            }
            return GroupId.of(parsed);
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException("group is absent or not readable");
        }
    }

    private static UUID idempotencyKey(ServerRequest request) {
        java.util.List<String> values =
                request.headers().header("Idempotency-Key");
        if (values.size() != 1) {
            throw new InvalidIdempotencyKeyShapeException();
        }
        String value = values.getFirst();
        UUID parsed;
        try {
            parsed = UUID.fromString(value);
        } catch (IllegalArgumentException failure) {
            throw new InvalidIdempotencyKeyShapeException();
        }
        if (!parsed.toString().equals(value)) {
            throw new InvalidIdempotencyKeyShapeException();
        }
        return parsed;
    }

    /**
     * Resolves the stable repository identity from the {@code {repositoryId}}
     * path variable BEFORE any authorization decision (REQ-NS-003). A malformed
     * UUID collapses to the concealed {@link ResourceNotFoundException} 404.
     */
    private static UUID repositoryId(ServerRequest request) {
        String value = request.pathVariable("repositoryId");
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException("repository is absent or not readable");
        }
    }

    /**
     * Transport-shape validation for the repository name (REQ-API-003): bounded
     * Jakarta shape only, no I/O or policy work. An invalid shape maps to the
     * {@code invalid-request-shape} 400 via {@code IllegalArgumentException}.
     */
    private static String validateRepositoryName(String name) {
        if (name == null || name.isEmpty()
                || name.length() > MAX_REPOSITORY_NAME_LENGTH
                || !REPOSITORY_NAME_GRAMMAR.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "repository name does not match the bounded transport shape");
        }
        return name;
    }

    /**
     * Safe adapter-only marker for an invalid Idempotency-Key transport shape.
     * It intentionally retains no supplied value, diagnostic message, cause, or
     * stack trace because those facts are not part of the public problem contract.
     */
    private static final class InvalidIdempotencyKeyShapeException
            extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private InvalidIdempotencyKeyShapeException() {
            super(null, null, false, false);
        }
    }

    private Mono<ServerResponse> problemResponse(Throwable error) {
        if (error instanceof ResourceNotFoundException
                || error instanceof GroupCatalogResourceNotFoundException) {
            return problem(HttpStatus.NOT_FOUND,
                    "urn:magrathea-git:problem:resource-not-found",
                    "Resource Not Found",
                    "The requested resource does not exist or is not readable.");
        }
        if (error instanceof OnlineVanillaRepositoryCreationIntegrityException integrity
                && integrity.reason() == Reason.REQUEST_FINGERPRINT_CONFLICT) {
            return problem(HttpStatus.CONFLICT,
                    "urn:magrathea-git:problem:idempotency-conflict",
                    "Idempotency Conflict",
                    "The idempotency key was already used for a different request.");
        }
        if (error instanceof GroupCatalogSiblingConflictException
                || error instanceof OnlineVanillaRepositoryCreationIntegrityException integrity
                        && integrity.reason() == Reason.SIBLING_CONFLICT) {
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
        if (error instanceof InvalidIdempotencyKeyShapeException) {
            return problem(HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request does not match the expected repository-creation schema.");
        }
        if (error instanceof IllegalArgumentException) {
            return problem(HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request body does not match the expected schema.");
        }
        return internalError(error);
    }

    /**
     * Maps an unexpected failure to the same sanitized internal problem and
     * writes the correlated operator-facing record ({@link
     * InternalFailureRecord}); the response carries no internals.
     */
    private Mono<ServerResponse> internalError(Throwable error) {
        Map<String, Object> body = new ProblemBuilder(problemInstanceIds)
                .type("urn:magrathea-git:problem:internal-error")
                .title("Internal Error")
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .detail("The request could not be completed.")
                .build();
        InternalFailureRecord.record(body, error);
        return ServerResponse.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(APPLICATION_PROBLEM_JSON)
                .bodyValue(body);
    }

    private Mono<ServerResponse> problem(
            HttpStatus status,
            String type,
            String title,
            String detail) {
        Map<String, Object> body = new ProblemBuilder(problemInstanceIds)
                .type(type)
                .title(title)
                .status(status.value())
                .detail(detail)
                .build();
        return ServerResponse.status(status)
                .contentType(APPLICATION_PROBLEM_JSON)
                .bodyValue(body);
    }

    /** Exact ordered successful READY-creation response protocol. */
    private record ReadyRepositoryResponse(
            String repositoryId,
            String parentGroupId,
            String name,
            String repositoryKind,
            String repositoryState,
            String canonicalPath,
            ReadyLinks _links) {

        private ReadyRepositoryResponse {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(parentGroupId, "parentGroupId");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(repositoryKind, "repositoryKind");
            Objects.requireNonNull(repositoryState, "repositoryState");
            Objects.requireNonNull(canonicalPath, "canonicalPath");
            Objects.requireNonNull(_links, "_links");
        }
    }

    private record ReadyLinks(ReadySelfLink self) {
        private ReadyLinks {
            Objects.requireNonNull(self, "self");
        }
    }

    private record ReadySelfLink(String href, boolean templated) {
        private ReadySelfLink {
            Objects.requireNonNull(href, "href");
        }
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

    /** Inbound transport shape for {@code POST /api/groups/{groupId}/repositories}; never used for policy. */
    public record CreateRepositoryRequest(String name) {
        public CreateRepositoryRequest {
            Objects.requireNonNull(name, "name");
        }
    }
}
