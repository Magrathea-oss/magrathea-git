package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.AnnotatedTarget;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BornDefaultRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RepositoryRefSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TagRef;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase.DiscoverRefsByIdQuery;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase.RepositoryRefDiscoveryResult;

/**
 * Thin WebFlux adapter for stable-ID repository reference discovery ({@code REQ-WEB-030}).
 *
 * <p>The route follows {@code extract -> delegate -> response}. It extracts one authenticated
 * principal, UUID, and two exact positive query windows, delegates once to
 * {@link StableRepositoryRefDiscoveryUseCase}, and maps the immutable application result to HAL.
 * The use case coordinates the catalog-detail context ACL, its separate fresh stable-ID ACL, and
 * UUID-only hosted Git. This adapter contains no Git, authorization, persistence, or
 * reference-selection policy.</p>
 *
 * <p>One {@link Mono} emits one bounded combined response. Production chains do not call
 * {@code block}, {@code subscribe}, or collect an unbounded publisher.</p>
 */
public final class RepositoryRefRestHandler {

    public static final String REFS_ROUTE = "/api/repositories/{repositoryId}/refs";

    static final String REFS_TEMPLATE = "/api/repositories/%s/refs";
    static final String TREE_TEMPLATE = "/api/repositories/%s/tree";
    static final String COMMITS_TEMPLATE = "/api/repositories/%s/commits";
    static final String DETAIL_TEMPLATE = "/api/repositories/%s";

    private static final Pattern EXACT_POSITIVE_INTEGER = Pattern.compile("[1-9][0-9]*");
    private static final MediaType HAL_JSON = MediaType.parseMediaType("application/hal+json");
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final StableRepositoryRefDiscoveryUseCase discovery;
    private final Supplier<UUID> problemInstanceIds;

    public RepositoryRefRestHandler(
            URI publicOrigin,
            StableRepositoryRefDiscoveryUseCase discovery) {
        this(publicOrigin, discovery, UUID::randomUUID);
    }

    /** Deterministic problem-instance seam for response-level acceptance fixtures. */
    public RepositoryRefRestHandler(
            URI publicOrigin,
            StableRepositoryRefDiscoveryUseCase discovery,
            Supplier<UUID> problemInstanceIds) {
        this.publicOrigin = Objects.requireNonNull(publicOrigin, "publicOrigin");
        this.discovery = Objects.requireNonNull(discovery, "discovery");
        this.problemInstanceIds = Objects.requireNonNull(
                problemInstanceIds, "problemInstanceIds");
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException("An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .GET(REFS_ROUTE, this::discoverRefs)
                .build();
    }

    private Mono<ServerResponse> discoverRefs(ServerRequest request) {
        return principalId(request)
                .flatMap(principalId -> {
                    UUID repositoryId = repositoryId(request);
                    int branchLimit = requiredPositiveInteger(request, "branchLimit");
                    int tagLimit = requiredPositiveInteger(request, "tagLimit");
                    return discovery.discover(new DiscoverRefsByIdQuery(
                                    principalId,
                                    repositoryId,
                                    branchLimit,
                                    tagLimit))
                            .map(result -> representation(
                                    result, branchLimit, tagLimit));
                })
                .flatMap(body -> ServerResponse.ok()
                        .contentType(HAL_JSON)
                        .bodyValue(body))
                .onErrorResume(this::problemResponse);
    }

    private Map<String, Object> representation(
            RepositoryRefDiscoveryResult discoveryResult,
            int branchLimit,
            int tagLimit) {
        RepositoryRefSnapshot snapshot = discoveryResult.snapshot();
        UUID repositoryId = snapshot.repositoryId();
        String id = repositoryId.toString();
        HalRepresentation hal = HalRepresentation.atOrigin(publicOrigin)
                .self(concreteRefsUri(id, branchLimit, tagLimit))
                .urnLink("code-tree", URI.create(String.format(TREE_TEMPLATE, id)))
                .urnLink("commits", URI.create(String.format(COMMITS_TEMPLATE, id)))
                .urnLink("repository-detail", URI.create(String.format(DETAIL_TEMPLATE, id)));
        Map<String, Object> built = hal.build();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", id);
        result.put("canonicalPath", discoveryResult.canonicalPath());
        result.put("defaultBranch", defaultBranch(snapshot));
        result.put("branches", branchPage(snapshot));
        result.put("tags", tagPage(snapshot));
        result.put("_links", built.get("_links"));
        return Map.copyOf(result);
    }

    private URI concreteRefsUri(String repositoryId, int branchLimit, int tagLimit) {
        return UriComponentsBuilder.fromPath(String.format(REFS_TEMPLATE, repositoryId))
                .queryParam("branchLimit", branchLimit)
                .queryParam("tagLimit", tagLimit)
                .build()
                .toUri();
    }

    private static Map<String, Object> defaultBranch(RepositoryRefSnapshot snapshot) {
        String exactRef = snapshot.symbolicDefaultRef().exactRef();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fullRefName", exactRef);
        result.put("shortName", shortBranchName(exactRef));
        if (snapshot.symbolicDefaultRef() instanceof BornDefaultRef born) {
            result.put("fullCommitOid", born.targetObjectId());
        }
        return Map.copyOf(result);
    }

    private static Map<String, Object> branchPage(RepositoryRefSnapshot snapshot) {
        List<Map<String, Object>> items = snapshot.branches().items().stream()
                .map(branch -> branchRepresentation(
                        branch,
                        snapshot.symbolicDefaultRef().exactRef()))
                .toList();
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("limit", snapshot.branches().configuredLimit());
        page.put("hasMore", snapshot.branches().hasMore());
        page.put("items", items);
        return Map.copyOf(page);
    }

    private static Map<String, Object> branchRepresentation(
            LocalBranchRef branch, String defaultRef) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fullRefName", branch.exactRef());
        result.put("shortName", branch.shortName());
        result.put("fullCommitOid", branch.targetObjectId());
        result.put("default", branch.exactRef().equals(defaultRef));
        return Map.copyOf(result);
    }

    private static Map<String, Object> tagPage(RepositoryRefSnapshot snapshot) {
        List<Map<String, Object>> items = snapshot.tags().items().stream()
                .map(RepositoryRefRestHandler::tagRepresentation)
                .toList();
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("limit", snapshot.tags().configuredLimit());
        page.put("hasMore", snapshot.tags().hasMore());
        page.put("items", items);
        return Map.copyOf(page);
    }

    private static Map<String, Object> tagRepresentation(TagRef tag) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fullRefName", tag.exactRef());
        result.put("shortName", tag.shortName());
        result.put("form", tag.target() instanceof AnnotatedTarget
                ? "annotated"
                : "lightweight");
        result.put("fullDirectOid", tag.target().directObjectId());
        result.put("fullPeeledOid", tag.target().peeledTargetObjectId());
        result.put("peeledType", tag.target().peeledTargetKind()
                .name()
                .toLowerCase(Locale.ROOT));
        return Map.copyOf(result);
    }

    private static Mono<String> principalId(ServerRequest request) {
        return request.principal()
                .map(Principal::getName)
                .filter(principal -> !principal.isBlank())
                .switchIfEmpty(Mono.error(new AuthenticationRequiredException()));
    }

    private static UUID repositoryId(ServerRequest request) {
        try {
            return UUID.fromString(request.pathVariable("repositoryId"));
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException("repository is absent or not readable");
        }
    }

    private static int requiredPositiveInteger(ServerRequest request, String name) {
        List<String> values = request.queryParams().get(name);
        if (values == null || values.size() != 1
                || !EXACT_POSITIVE_INTEGER.matcher(values.getFirst()).matches()) {
            throw new IllegalArgumentException(
                    name + " must be exactly one positive decimal integer");
        }
        try {
            return Integer.parseInt(values.getFirst());
        } catch (NumberFormatException failure) {
            throw new IllegalArgumentException(
                    name + " exceeds the supported positive integer range", failure);
        }
    }

    private Mono<ServerResponse> problemResponse(Throwable error) {
        if (error instanceof AuthenticationRequiredException) {
            return problem(
                    HttpStatus.UNAUTHORIZED,
                    "urn:magrathea-git:problem:authentication-failed",
                    "Unauthorized",
                    "Authentication is required.",
                    true);
        }
        if (isConcealedDenial(error)) {
            return problem(
                    HttpStatus.NOT_FOUND,
                    "urn:magrathea-git:problem:resource-not-found",
                    "Resource Not Found",
                    "The requested resource does not exist or is not readable.",
                    false);
        }
        if (error instanceof IllegalArgumentException) {
            return problem(
                    HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request does not match the reference-discovery schema.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REQUEST_LIMIT_EXCEEDED)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:reference-window-limit-exceeded",
                    "Reference Window Limit Exceeded",
                    "A requested reference window exceeds its configured bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REF_LIMIT_EXCEEDED)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:repository-ref-limit-exceeded",
                    "Repository Ref Limit Exceeded",
                    "The repository exceeds its admitted reference bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.TAG_PEEL_DEPTH_EXCEEDED)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:tag-peel-depth-exceeded",
                    "Tag Peel Depth Exceeded",
                    "An annotated tag exceeds its admitted peel-depth bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.TAG_OBJECT_TOO_LARGE)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:tag-object-too-large",
                    "Tag Object Too Large",
                    "An annotated tag object exceeds its admitted size bound.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.REF_STATE_CHANGED)) {
            return problem(
                    HttpStatus.CONFLICT,
                    "urn:magrathea-git:problem:concurrent-change",
                    "Concurrent Change",
                    "Repository reference state changed during discovery.",
                    false);
        }
        if (isReason(error, RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE)) {
            return problem(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "urn:magrathea-git:problem:storage-unavailable",
                    "Storage Unavailable",
                    "Repository storage is temporarily unavailable.",
                    false);
        }
        if (isInvalidHostedRefState(error)) {
            return problem(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "urn:magrathea-git:problem:invalid-repository-ref-state",
                    "Invalid Repository Ref State",
                    "Repository reference state cannot be represented safely.",
                    false);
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
                .cacheControl(CacheControl.noStore())
                .bodyValue(body);
    }

    private static boolean isConcealedDenial(Throwable error) {
        return error instanceof ResourceNotFoundException
                || isReason(error, RepositoryBrowsingException.Reason.ACCESS_DENIED);
    }

    private static boolean isInvalidHostedRefState(Throwable error) {
        return isReason(error, RepositoryBrowsingException.Reason.INVALID_HEAD)
                || isReason(error, RepositoryBrowsingException.Reason.INVALID_REF)
                || isReason(error, RepositoryBrowsingException.Reason.MISSING_OBJECT);
    }

    private static boolean isReason(
            Throwable error, RepositoryBrowsingException.Reason reason) {
        return error instanceof RepositoryBrowsingException browsing
                && browsing.reason() == reason;
    }

    private Mono<ServerResponse> problem(
            HttpStatus status,
            String type,
            String title,
            String detail,
            boolean authenticate) {
        Map<String, Object> body = new ProblemBuilder(problemInstanceIds)
                .type(type)
                .title(title)
                .status(status.value())
                .detail(detail)
                .build();
        ServerResponse.BodyBuilder response = ServerResponse.status(status)
                .contentType(APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore());
        if (authenticate) {
            response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.bodyValue(body);
    }

    private static String shortBranchName(String exactRef) {
        String prefix = "refs/heads/";
        if (!exactRef.startsWith(prefix) || exactRef.length() == prefix.length()) {
            throw new IllegalStateException("Symbolic default is not a local branch");
        }
        return exactRef.substring(prefix.length());
    }

    private static final class AuthenticationRequiredException extends RuntimeException {
        private AuthenticationRequiredException() {
            super("authentication is required");
        }
    }
}
