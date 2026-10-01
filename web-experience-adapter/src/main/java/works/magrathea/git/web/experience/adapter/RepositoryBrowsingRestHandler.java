package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.util.LinkedHashMap;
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
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.BrowseHistoryQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.BrowseTreeQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases.OpenFileQuery;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryCatalogDetail;

/**
 * Thin WebFlux RouterFunction adapter for the repository code-view REST surface
 * ({@code REQ-WEB-001}).
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: each handler
 * extracts the principal identity and the stable repository identity from the
 * path, delegates to the {@link GroupCatalogService} to resolve the canonical
 * repository route, then delegates to {@link RepositoryBrowsingUseCases}, which
 * authorizes every read against the current {@code REPOSITORY_READ} permission
 * before invoking UUID-only hosted Git. The adapter performs no authorization
 * policy, orchestration, persistence, or domain rules.</p>
 *
 * <p>The stable repository identity is resolved from the {@code {repositoryId}}
 * path variable BEFORE any authorization decision (REQ-NS-003): a malformed UUID
 * collapses to the concealed 404. Reads are re-authorized at execution time by
 * {@link RepositoryBrowsingUseCases}, and race detection is delegated to the
 * hosted Git reader's ref-read proof.</p>
 *
 * <p>Reactive cardinality is preserved: one tree/file/history request emits one
 * bounded result ({@code Mono}); no {@code block}, {@code subscribe}, or
 * unbounded collection occurs in production chains; blocking JGit work runs
 * behind its dedicated bounded scheduler in the infrastructure adapter.</p>
 */
public final class RepositoryBrowsingRestHandler {

    public static final String TREE_ROUTE = "/api/repositories/{repositoryId}/tree";
    public static final String FILE_ROUTE = "/api/repositories/{repositoryId}/file";
    public static final String COMMITS_ROUTE = "/api/repositories/{repositoryId}/commits";

    // HATEOAS link templates (URI patterns, not RouterFunction patterns):
    // %s is replaced with the stable repository identity when advertising a link.
    static final String TREE_TEMPLATE = "/api/repositories/%s/tree";
    static final String FILE_TEMPLATE = "/api/repositories/%s/file";
    static final String COMMITS_TEMPLATE = "/api/repositories/%s/commits";

    static final String SELF_REL = "self";
    static final String CODE_TREE_REL = "urn:magrathea-git:rel:code-tree";
    static final String COMMITS_REL = "urn:magrathea-git:rel:commits";

    static final String DEFAULT_BRANCH_REF = "refs/heads/main";

    private static final MediaType APPLICATION_JSON = MediaType.APPLICATION_JSON;
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final GroupCatalogService catalog;
    private final RepositoryBrowsingUseCases browsing;

    public RepositoryBrowsingRestHandler(
            URI publicOrigin,
            GroupCatalogService catalog,
            RepositoryBrowsingUseCases browsing) {
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.browsing = Objects.requireNonNull(browsing, "browsing");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException(
                    "An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(TREE_ROUTE, this::browseTree)
                .GET(FILE_ROUTE, this::openFile)
                .GET(COMMITS_ROUTE, this::browseCommits)
                .build();
    }

    private Mono<ServerResponse> browseTree(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> canonicalRoute(principalId, request)
                        .flatMap(route -> browsing.browseTree(new BrowseTreeQuery(
                                principalId, route, treePath(request)))
                                .map(snapshot -> treeRepresentation(route, snapshot)))
                        .flatMap(body -> ServerResponse.ok()
                                .contentType(APPLICATION_JSON)
                                .bodyValue(body)))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private Mono<ServerResponse> openFile(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> canonicalRoute(principalId, request)
                        .flatMap(route -> browsing.openFile(new OpenFileQuery(
                                principalId, route, capturedCommitId(request),
                                filePath(request)))
                                .map(snapshot -> fileRepresentation(route, snapshot)))
                        .flatMap(body -> ServerResponse.ok()
                                .contentType(APPLICATION_JSON)
                                .bodyValue(body)))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    private Mono<ServerResponse> browseCommits(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> canonicalRoute(principalId, request)
                        .flatMap(route -> browsing.browseHistory(new BrowseHistoryQuery(
                                principalId, route, exactRef(request)))
                                .map(snapshot -> historyRepresentation(route, snapshot)))
                        .flatMap(body -> ServerResponse.ok()
                                .contentType(APPLICATION_JSON)
                                .bodyValue(body)))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse);
    }

    /**
     * Resolves the canonical repository route by delegating to the catalog
     * application service. The stable repository identity is extracted from the
     * path BEFORE authorization; the catalog detail resolution itself re-checks
     * the current {@code READ_REPOSITORY} capability, and the browsing use case
     * re-authorizes the current {@code REPOSITORY_READ} permission before hosted
     * Git is accessed.
     */
    private Mono<String> canonicalRoute(String principalId, ServerRequest request) {
        return catalog.findRepositoryDetail(principalId, repositoryId(request))
                .map(RepositoryCatalogDetail::canonicalPath);
    }

    private Map<String, Object> treeRepresentation(
            String canonicalPath, TreeSnapshot snapshot) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", snapshot.repositoryId().toString());
        result.put("canonicalPath", canonicalPath);
        result.put("ref", snapshot.exactRef());
        result.put("commitId", snapshot.commitId());
        result.put("treePath", snapshot.treePath());
        result.put("entries", snapshot.entries().stream()
                .map(entry -> Map.of(
                        "path", entry.path(),
                        "objectId", entry.objectId(),
                        "mode", entry.modeBits(),
                        "kind", entry.kind().name()))
                .toList());
        result.put("page", Map.of(
                "limit", snapshot.configuredLimit(),
                "complete", snapshot.completeness() == Completeness.COMPLETE,
                "truncated", snapshot.completeness() == Completeness.TRUNCATED));
        result.put("_links", codeLinks(snapshot.repositoryId(), TREE_TEMPLATE));
        return Map.copyOf(result);
    }

    private Map<String, Object> fileRepresentation(
            String canonicalPath, FileSnapshot snapshot) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", snapshot.repositoryId().toString());
        result.put("canonicalPath", canonicalPath);
        result.put("commitId", snapshot.commitId());
        result.put("path", snapshot.path());
        result.put("content", java.util.Base64.getEncoder()
                .encodeToString(snapshot.bytes()));
        result.put("_links", codeLinks(snapshot.repositoryId(), FILE_TEMPLATE));
        return Map.copyOf(result);
    }

    private Map<String, Object> historyRepresentation(
            String canonicalPath, HistorySnapshot snapshot) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", snapshot.repositoryId().toString());
        result.put("canonicalPath", canonicalPath);
        result.put("ref", snapshot.exactRef());
        result.put("capturedTip", snapshot.capturedTip());
        result.put("commits", snapshot.commits().stream()
                .map(commit -> Map.of(
                        "objectId", commit.objectId(),
                        "parents", commit.parentIds()))
                .toList());
        result.put("page", Map.of(
                "limit", snapshot.configuredLimit(),
                "complete", snapshot.completeness() == Completeness.COMPLETE,
                "truncated", snapshot.completeness() == Completeness.TRUNCATED));
        result.put("_links", codeLinks(snapshot.repositoryId(), COMMITS_TEMPLATE));
        return Map.copyOf(result);
    }

    /**
     * Authorization-filtered code-view navigation affordances for the repository
     * code surface: {@code self} (the current code resource) plus the
     * {@code code-tree} and {@code commits} relations. Advertised links point to
     * routes this handler owns; omitting a link never acts as the enforcement
     * boundary.
     */
    private Map<String, Object> codeLinks(UUID repositoryId, String selfTemplate) {
        String id = repositoryId.toString();
        Map<String, Object> links = new LinkedHashMap<>();
        links.put(SELF_REL, Map.of(
                "href", publicOrigin.resolve(String.format(selfTemplate, id)).toASCIIString(),
                "templated", false));
        links.put(CODE_TREE_REL, Map.of(
                "href", publicOrigin.resolve(String.format(TREE_TEMPLATE, id)).toASCIIString(),
                "templated", false));
        links.put(COMMITS_REL, Map.of(
                "href", publicOrigin.resolve(String.format(COMMITS_TEMPLATE, id)).toASCIIString(),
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

    private static String treePath(ServerRequest request) {
        return request.queryParam("path").orElse("");
    }

    private static String capturedCommitId(ServerRequest request) {
        String commitId = request.queryParam("commitId").orElse(null);
        if (commitId == null || commitId.isBlank()) {
            throw new IllegalArgumentException(
                    "a captured commit id is required to open a file");
        }
        return commitId;
    }

    private static String filePath(ServerRequest request) {
        String path = request.queryParam("path").orElse(null);
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException(
                    "a file path is required to open a file");
        }
        return path;
    }

    private static String exactRef(ServerRequest request) {
        return request.queryParam("ref").orElse(DEFAULT_BRANCH_REF);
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
                    "The principal may not read that repository resource.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.BLOB_TOO_LARGE)) {
            return problem(HttpStatus.PAYLOAD_TOO_LARGE,
                    "urn:magrathea-git:problem:resource-too-large",
                    "Resource Too Large",
                    "The requested file exceeds the configured blob bound.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REF_STATE_CHANGED)) {
            return problem(HttpStatus.CONFLICT,
                    "urn:magrathea-git:problem:concurrent-change",
                    "Concurrent Change",
                    "The repository ref state changed while the read was captured.");
        }
        if (isReason(error, RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE)) {
            return problem(HttpStatus.SERVICE_UNAVAILABLE,
                    "urn:magrathea-git:problem:storage-unavailable",
                    "Storage Unavailable",
                    "The repository storage is temporarily unavailable.");
        }
        if (error instanceof IllegalArgumentException) {
            return problem(HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request does not match the expected repository code-view schema.");
        }
        return internalError(error);
    }

    private static boolean isResourceNotFound(Throwable error) {
        if (error instanceof ResourceNotFoundException
                || error instanceof GroupCatalogResourceNotFoundException) {
            return true;
        }
        if (error instanceof RepositoryBrowsingException browsing) {
            return switch (browsing.reason()) {
                case INVALID_HEAD, INVALID_REF, INVALID_PATH,
                        MISSING_OBJECT, NOT_A_TREE, NOT_A_BLOB -> true;
                default -> false;
            };
        }
        return false;
    }

    private static boolean isForbidden(Throwable error) {
        if (error instanceof GroupCatalogAuthorizationDeniedException) {
            return true;
        }
        return isReason(error, RepositoryBrowsingException.Reason.ACCESS_DENIED);
    }

    private static boolean isReason(
            Throwable error, RepositoryBrowsingException.Reason reason) {
        return error instanceof RepositoryBrowsingException browsing
                && browsing.reason() == reason;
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
