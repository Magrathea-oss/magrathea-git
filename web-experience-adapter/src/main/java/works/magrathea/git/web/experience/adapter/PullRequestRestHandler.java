package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.ListOpenPullRequestsPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.PullRequestState;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryCatalogDetail;

/**
 * Thin WebFlux RouterFunction adapter for the repository pull-request REST
 * surface ({@code REQ-WEB-002}): {@code GET .../pull-requests} lists the open
 * pull requests of a repository and {@code GET .../pull-requests/{pullRequestId}}
 * opens one pull request detail while preserving repository context.
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: each handler
 * extracts the principal identity and the stable repository identity from the
 * path, delegates to {@link GroupCatalogService} to resolve the canonical
 * repository route (which itself re-checks the current {@code READ_REPOSITORY}
 * capability), then delegates to the code-review read/view authorization ports
 * and the repository ports ({@link ListOpenPullRequestsPort},
 * {@link LoadPullRequestPort}). The adapter performs no authorization policy,
 * orchestration, persistence, or domain rules.</p>
 *
 * <p>The stable repository identity is resolved from the {@code {repositoryId}}
 * path variable BEFORE any authorization decision (REQ-NS-003): a malformed UUID
 * collapses to the concealed 404. Reads are re-authorized at execution time by
 * the code-review authorization ports before any pull-request data is loaded,
 * and race detection is delegated to the SQLite adapter's bounded scheduler.</p>
 *
 * <p>Reactive cardinality is preserved: one listing/detail request emits one
 * bounded result ({@code Mono}); no {@code block}, {@code subscribe}, or
 * unbounded collection occurs in production chains; blocking JDBC work runs
 * behind its dedicated bounded scheduler in the infrastructure adapter.</p>
 */
public final class PullRequestRestHandler {

    public static final String PULL_REQUESTS_ROUTE =
            "/api/repositories/{repositoryId}/pull-requests";
    public static final String PULL_REQUEST_ROUTE =
            "/api/repositories/{repositoryId}/pull-requests/{pullRequestId}";

    // HATEOAS link templates (URI patterns, not RouterFunction patterns):
    // %s is replaced with the stable repository identity / PR id when advertising.
    static final String PULL_REQUESTS_TEMPLATE = "/api/repositories/%s/pull-requests";
    static final String PULL_REQUEST_TEMPLATE = "/api/repositories/%s/pull-requests/%s";
    static final String CODE_TREE_TEMPLATE = "/api/repositories/%s/tree";

    static final String SELF_REL = "self";
    static final String CODE_TREE_REL = "urn:magrathea-git:rel:code-tree";
    static final String PULL_REQUESTS_REL = "urn:magrathea-git:rel:pull-requests";

    private static final MediaType APPLICATION_JSON = MediaType.APPLICATION_JSON;
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final GroupCatalogService catalog;
    private final ListOpenPullRequestsPort listOpen;
    private final LoadPullRequestPort load;
    private final ResolvePrincipalReadPermissionPort readPermission;
    private final ResolvePrincipalViewPullRequestPort viewPermission;

    public PullRequestRestHandler(
            URI publicOrigin,
            GroupCatalogService catalog,
            ListOpenPullRequestsPort listOpen,
            LoadPullRequestPort load,
            ResolvePrincipalReadPermissionPort readPermission,
            ResolvePrincipalViewPullRequestPort viewPermission) {
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.listOpen = Objects.requireNonNull(listOpen, "listOpen");
        this.load = Objects.requireNonNull(load, "load");
        this.readPermission = Objects.requireNonNull(readPermission, "readPermission");
        this.viewPermission = Objects.requireNonNull(viewPermission, "viewPermission");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException(
                    "An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(PULL_REQUESTS_ROUTE, this::listOpenPullRequests)
                .GET(PULL_REQUEST_ROUTE, this::openPullRequest)
                .build();
    }

    private Mono<ServerResponse> listOpenPullRequests(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> canonicalDetail(principalId, request)
                        .flatMap(detail -> readPermission
                                .mayRead(detail.repositoryId().toString(), principalId)
                                .flatMap(mayRead -> {
                                    if (!mayRead) {
                                        return Mono.error(new PullRequestAccessDeniedException(
                                                "principal may not read this repository's pull requests"));
                                    }
                                    return listOpen.listOpen(detail.repositoryId().toString())
                                            .map(ids -> listRepresentation(detail, ids));
                                }))
                        .flatMap(body -> ServerResponse.ok()
                                .contentType(APPLICATION_JSON)
                                .bodyValue(body)))
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> openPullRequest(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> canonicalDetail(principalId, request)
                        .flatMap(detail -> {
                            String repositoryId = detail.repositoryId().toString();
                            String pullRequestId = pullRequestId(request);
                            return viewPermission
                                    .mayView(repositoryId, pullRequestId, principalId)
                                    .flatMap(mayView -> {
                                        if (!mayView) {
                                            return Mono.error(new PullRequestAccessDeniedException(
                                                    "principal may not view this pull request"));
                                        }
                                        return load.load(repositoryId, pullRequestId)
                                                .switchIfEmpty(Mono.error(
                                                        new ResourceNotFoundException(
                                                                "pull request is absent or not readable")))
                                                .map(state -> detailRepresentation(detail, state));
                                    });
                        })
                        .flatMap(body -> ServerResponse.ok()
                                .contentType(APPLICATION_JSON)
                                .bodyValue(body)))
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    /**
     * Resolves the canonical repository detail by delegating to the catalog
     * application service. The stable repository identity is extracted from the
     * path BEFORE authorization; the catalog detail resolution re-checks the
     * current {@code READ_REPOSITORY} capability, and the code-review ports
     * re-authorize the current read/view permissions before PR data is loaded.
     */
    private Mono<RepositoryCatalogDetail> canonicalDetail(
            String principalId, ServerRequest request) {
        return catalog.findRepositoryDetail(principalId, repositoryId(request));
    }

    private Map<String, Object> listRepresentation(
            RepositoryCatalogDetail detail, List<String> openIds) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", detail.repositoryId().toString());
        result.put("canonicalPath", detail.canonicalPath());
        result.put("pullRequests", List.copyOf(openIds));
        result.put("_links", pullRequestLinks(detail.repositoryId(), null));
        return Map.copyOf(result);
    }

    private Map<String, Object> detailRepresentation(
            RepositoryCatalogDetail detail, PullRequestState state) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", detail.repositoryId().toString());
        result.put("canonicalPath", detail.canonicalPath());
        result.put("pullRequestId", state.pullRequestId());
        result.put("sourceRef", state.sourceRef());
        result.put("targetRef", state.targetRef());
        result.put("sourceTip", state.sourceTip());
        result.put("targetTip", state.targetTip());
        result.put("status", state.status());
        result.put("title", state.title());
        result.put("_links", pullRequestLinks(detail.repositoryId(), state.pullRequestId()));
        return Map.copyOf(result);
    }

    /**
     * Authorization-filtered pull-request navigation affordances:
     * {@code self} (the current PR resource), {@code pull-requests} (back to the
     * open-PR listing) and {@code code-tree} (return to the repository code
     * section). The {@code code-tree} relation preserves the REQ-WEB-002
     * breadcrumb/tab context so the principal can return to repository code.
     */
    private Map<String, Object> pullRequestLinks(UUID repositoryId, String pullRequestId) {
        String id = repositoryId.toString();
        Map<String, Object> links = new LinkedHashMap<>();
        if (pullRequestId == null) {
            links.put(SELF_REL, Map.of(
                    "href", publicOrigin.resolve(
                            String.format(PULL_REQUESTS_TEMPLATE, id)).toASCIIString(),
                    "templated", false));
        } else {
            links.put(SELF_REL, Map.of(
                    "href", publicOrigin.resolve(
                            String.format(PULL_REQUEST_TEMPLATE, id, pullRequestId)).toASCIIString(),
                    "templated", false));
            links.put(PULL_REQUESTS_REL, Map.of(
                    "href", publicOrigin.resolve(
                            String.format(PULL_REQUESTS_TEMPLATE, id)).toASCIIString(),
                    "templated", false));
        }
        links.put(CODE_TREE_REL, Map.of(
                "href", publicOrigin.resolve(
                        String.format(CODE_TREE_TEMPLATE, id)).toASCIIString(),
                "templated", false));
        return Map.copyOf(links);
    }

    private static Mono<String> principalId(ServerRequest request) {
        return request.principal()
                .map(Principal::getName)
                .switchIfEmpty(Mono.error(new GroupCatalogAuthorizationDeniedException(
                        "authentication is required")));
    }

    private static UUID repositoryId(ServerRequest request) {
        String value = request.pathVariable("repositoryId");
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException(
                    "repository is absent or not readable");
        }
    }

    private static String pullRequestId(ServerRequest request) {
        String value = request.pathVariable("pullRequestId");
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "a pull request id is required");
        }
        return value;
    }

    private static Mono<ServerResponse> problemResponse(Throwable error) {
        if (isResourceNotFound(error)) {
            return problem(HttpStatus.NOT_FOUND,
                    "urn:magrathea-git:problem:resource-not-found",
                    "Resource Not Found",
                    "The requested resource does not exist or is not readable.");
        }
        if (isForbidden(error)) {
            return problem(HttpStatus.FORBIDDEN,
                    "urn:magrathea-git:problem:forbidden",
                    "Forbidden",
                    "The principal may not read that repository pull-request resource.");
        }
        if (error instanceof IllegalArgumentException) {
            return problem(HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request does not match the expected pull-request schema.");
        }
        return internalError(error);
    }

    private static boolean isResourceNotFound(Throwable error) {
        if (error instanceof ResourceNotFoundException
                || error instanceof GroupCatalogResourceNotFoundException) {
            return true;
        }
        return false;
    }

    private static boolean isForbidden(Throwable error) {
        if (error instanceof GroupCatalogAuthorizationDeniedException
                || error instanceof PullRequestAccessDeniedException) {
            return true;
        }
        return false;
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

    /**
     * Maps an unexpected failure to the same sanitized internal problem and
     * writes the correlated operator-facing record ({@link
     * InternalFailureRecord}); the response carries no internals.
     */
    private static Mono<ServerResponse> internalError(Throwable error) {
        Map<String, Object> body = new ProblemBuilder()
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
}
