package works.magrathea.git.web.experience.adapter;

import org.springframework.web.server.ServerWebInputException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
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
import org.springframework.web.util.UriComponentsBuilder;
import works.magrathea.git.code.review.application.ReviewActivity;
import works.magrathea.git.code.review.application.ClosePullRequestCommand;
import works.magrathea.git.code.review.application.ClosePullRequestUseCase;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewConversationPort;
import works.magrathea.git.code.review.application.OpenPullRequestCommand;
import works.magrathea.git.code.review.application.OpenPullRequestUseCase;
import works.magrathea.git.code.review.application.SubmitReviewComment;
import works.magrathea.git.code.review.application.ReviewFiles;
import works.magrathea.git.code.review.application.ReviewCommits;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.Reviewers;
import works.magrathea.git.code.review.application.ReviewThreads;
import tools.jackson.databind.JsonNode;

/** HTTP representation of the current Code Review listing and detail queries. */
public final class PullRequestRestHandler {

    public static final String PULL_REQUESTS_ROUTE =
            "/api/repositories/{repositoryId}/pull-requests";
    public static final String REVIEW_ACTIVITY_TEMPLATE = "/api/repositories/%s/review-activity";
    public static final String REVIEW_ACTIVITY_ROUTE = REVIEW_ACTIVITY_TEMPLATE.formatted("{repositoryId}");
    public static final String BRANCH_PULL_REQUESTS_ROUTE =
            "/api/repositories/{repositoryId}/branch-pull-requests";
    public static final String COMMIT_PULL_REQUESTS_ROUTE =
            "/api/repositories/{repositoryId}/commit-pull-requests";
    public static final String PULL_REQUEST_ROUTE =
            "/api/repositories/{repositoryId}/pull-requests/{pullRequestId}";

    public static final String CLOSE_ROUTE = PULL_REQUEST_ROUTE + "/close";
    public static final String CONVERSATION_ROUTE = PULL_REQUEST_ROUTE + "/conversation";
    public static final String FILES_ROUTE = PULL_REQUEST_ROUTE + "/files";
    public static final String RECORDED_PATCH_ROUTE = FILES_ROUTE + "/patch";
    public static final String RECORDED_PATCH_SUMMARY_ROUTE = FILES_ROUTE + "/patch-summary";
    public static final String FILE_LOCATION_ROUTE = FILES_ROUTE + "/at/{comment}";
    public static final String CURRENT_FILE_LOCATION_ROUTE = FILE_LOCATION_ROUTE + "/current";
    public static final String COMMITS_ROUTE = PULL_REQUEST_ROUTE + "/commits";
    public static final String EVIDENCE_ROUTE = PULL_REQUEST_ROUTE + "/evidence";
    public static final String CHECKS_ROUTE = PULL_REQUEST_ROUTE + "/checks";
    public static final String APPROVAL_ROUTE = EVIDENCE_ROUTE + "/approval";
    public static final String THREAD_ROUTE = PULL_REQUEST_ROUTE + "/threads/{root}";
    static final String CONVERSATION_REL = "urn:magrathea-git:rel:conversation";
    static final String RECORDED_PATCH_REL = "urn:magrathea-git:rel:recorded-review-patch";
    static final String RECORDED_PATCH_SUMMARY_REL = "urn:magrathea-git:rel:recorded-review-patch-summary";
    static final String FILE_LOCATION_REL = "urn:magrathea-git:rel:review-file-location";
    static final String CURRENT_FILE_LOCATION_REL = "urn:magrathea-git:rel:current-review-file-location";

    // HATEOAS link templates (URI patterns, not RouterFunction patterns):
    // %s is replaced with the stable repository identity / PR id when advertising.
    static final String PULL_REQUESTS_TEMPLATE = "/api/repositories/%s/pull-requests";
    static final String BRANCH_PULL_REQUESTS_TEMPLATE = "/api/repositories/%s/branch-pull-requests";
    private static final String COMMIT_PULL_REQUESTS_TEMPLATE = "/api/repositories/%s/commit-pull-requests";
    static final String COMMIT_PULL_REQUESTS_REL = "urn:magrathea-git:rel:commit-pull-requests";
    static final String PULL_REQUEST_TEMPLATE = "/api/repositories/%s/pull-requests/%s";
    static final String CODE_TREE_TEMPLATE = "/api/repositories/%s/tree";

    static final String SELF_REL = "self";
    static final String CODE_TREE_REL = "urn:magrathea-git:rel:code-tree";
    static final String PULL_REQUESTS_REL = "urn:magrathea-git:rel:pull-requests";

    private static final MediaType APPLICATION_JSON = MediaType.APPLICATION_JSON;
    private static final MediaType APPLICATION_PROBLEM_JSON =
            MediaType.APPLICATION_PROBLEM_JSON;

    private final URI publicOrigin;
    private final PullRequestReadService reviews;

    private final Optional<SubmitReviewComment> submit;
    private final Optional<OpenPullRequestUseCase> opening;
    private final Optional<ReviewFiles> files;
    private final Optional<ReviewCommitsHttp> commits;
    private final Optional<ReviewThreadHttp> threads;
    private final Optional<ReviewEvidenceHttp> evidence;
    private final Optional<ReviewersHttp> reviewers;
    private final Optional<ClosePullRequestUseCase> closing;

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews) {
        this(publicOrigin, reviews, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit) {
        this(publicOrigin, reviews, submit, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit,
            Optional<OpenPullRequestUseCase> opening) {
        this(publicOrigin, reviews, submit, opening, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit,
            Optional<OpenPullRequestUseCase> opening, Optional<ReviewFiles> files) {
        this(publicOrigin, reviews, submit, opening, files, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit,
            Optional<OpenPullRequestUseCase> opening, Optional<ReviewFiles> files, Optional<ReviewThreads> threads) {
        this(publicOrigin, reviews, submit, opening, files, threads, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit,
            Optional<OpenPullRequestUseCase> opening, Optional<ReviewFiles> files, Optional<ReviewThreads> threads,
            Optional<ReviewEvidence> evidence) {
        this(publicOrigin, reviews, submit, opening, files, threads, evidence, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit,
            Optional<OpenPullRequestUseCase> opening, Optional<ReviewFiles> files, Optional<ReviewThreads> threads,
            Optional<ReviewEvidence> evidence, Optional<Reviewers> reviewers) {
        this(publicOrigin, reviews, submit, opening, files, threads, evidence, reviewers, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit,
            Optional<OpenPullRequestUseCase> opening, Optional<ReviewFiles> files, Optional<ReviewThreads> threads,
            Optional<ReviewEvidence> evidence, Optional<Reviewers> reviewers, Optional<ClosePullRequestUseCase> closing) {
        this(publicOrigin, reviews, submit, opening, files, threads, evidence, reviewers, closing, Optional.empty());
    }

    public PullRequestRestHandler(URI publicOrigin, PullRequestReadService reviews, Optional<SubmitReviewComment> submit,
            Optional<OpenPullRequestUseCase> opening, Optional<ReviewFiles> files, Optional<ReviewThreads> threads,
            Optional<ReviewEvidence> evidence, Optional<Reviewers> reviewers, Optional<ClosePullRequestUseCase> closing,
            Optional<ReviewCommits> commits) {
        this.reviewers = reviewers.map(ReviewersHttp::new);
        this.closing = Objects.requireNonNull(closing);
        this.evidence = evidence.map(app -> new ReviewEvidenceHttp(publicOrigin, app));
        this.threads = threads.map(application -> new ReviewThreadHttp(publicOrigin, application));
        this.files = Objects.requireNonNull(files);
        this.commits = commits.map(application -> new ReviewCommitsHttp(publicOrigin, application));
        this.opening = Objects.requireNonNull(opening);
        this.submit = Objects.requireNonNull(submit);
        this.publicOrigin = Objects.requireNonNull(publicOrigin);
        this.reviews = Objects.requireNonNull(reviews);
        if (!publicOrigin.isAbsolute() || publicOrigin.getHost() == null) {
            throw new IllegalArgumentException(
                    "An absolute public origin URI is required");
        }
    }

    public RouterFunction<ServerResponse> routes() {
        var routes = RouterFunctions.route()
                .GET(PULL_REQUESTS_ROUTE, this::listPullRequests)
                .GET(REVIEW_ACTIVITY_ROUTE, this::reviewActivity)
                .GET(BRANCH_PULL_REQUESTS_ROUTE, this::listBranchPullRequests)
                .GET(COMMIT_PULL_REQUESTS_ROUTE, this::listCommitPullRequests)
                .GET(PULL_REQUEST_ROUTE, this::openPullRequest)
                .GET(CONVERSATION_ROUTE, this::readConversation);
        files.ifPresent(reader -> routes.GET(FILES_ROUTE, request -> principalId(request)
                .flatMap(actor -> {
                    var parameters = request.queryParams();
                    if (!java.util.Set.of("filePage", "after").containsAll(parameters.keySet())) {
                        throw new IllegalArgumentException("Unexpected recorded file query parameter");
                    }
                    var filePage = parameters.containsKey("filePage")
                            ? ReviewFiles.FilePage.parse(reviewParameter(request, "filePage")) : ReviewFiles.FilePage.FIRST;
                    return reader.read(repositoryId(request), pullRequestId(request), actor, filePage,
                            after(request).map(PullRequestRestHandler::commentCursor).orElse(0L));
                })
                .map(this::filesRepresentation).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse))
                .GET(RECORDED_PATCH_ROUTE, request -> downloadRecordedPatch(request, reader))
                .GET(RECORDED_PATCH_SUMMARY_ROUTE, request -> readRecordedPatchSummary(request, reader))
                .GET(FILE_LOCATION_ROUTE, request -> principalId(request)
                        .flatMap(actor -> reader.locate(fileLocationScope(request, actor)))
                        .map(located -> filesRepresentation(
                                new ReviewFiles.Page(located.reviewId(), located.diff(), 0, List.of(), false), located.selectedComment()))
                        .flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse))
                .GET(CURRENT_FILE_LOCATION_ROUTE, request -> principalId(request)
                        .flatMap(actor -> reader.locateCurrent(fileLocationScope(request, actor)))
                        .map(this::currentFileLocation)
                        .flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse)));
        commits.ifPresent(handler -> routes.GET(COMMITS_ROUTE, handler::read));
        submit.ifPresent(command -> routes.POST(CONVERSATION_ROUTE, request -> postComment(request, command)));
        opening.ifPresent(command -> routes.POST(PULL_REQUESTS_ROUTE, request -> createReview(request, command)));
        closing.ifPresent(command -> routes.PUT(CLOSE_ROUTE, request -> closeReview(request, command)));
        threads.ifPresent(handler -> routes.GET(THREAD_ROUTE, handler::read).POST(THREAD_ROUTE, handler::change));
        evidence.ifPresent(handler -> routes.GET(EVIDENCE_ROUTE, handler::read).GET(CHECKS_ROUTE, handler::checks)
                .PUT(APPROVAL_ROUTE, handler::approve));
        reviewers.ifPresent(handler -> routes.GET(ReviewersHttp.ROUTE, handler::read).POST(ReviewersHttp.ROUTE, handler::change));
        return routes.build();
    }

    private Mono<ServerResponse> listPullRequests(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            var parameters = request.queryParams();
            var id = repositoryId(request);
            if (parameters.containsKey("q")) {
                if (!java.util.Set.of("state", "q", "cursor").containsAll(parameters.keySet())) {
                    throw new IllegalArgumentException("Unexpected review search parameter");
                }
                return reviews.searchTitles(principal, id, reviewParameter(request, "state"),
                        reviewParameter(request, "q"), optionalCursor(request, "cursor")).map(this::titleListRepresentation);
            }
            if (!parameters.containsKey("state") && !parameters.containsKey("cursor")) {
                return reviews.list(principal, id, after(request)).map(this::listRepresentation);
            }
            if (!java.util.Set.of("state", "cursor").containsAll(parameters.keySet())) {
                throw new IllegalArgumentException("Unexpected terminal collection parameter");
            }
            var cursor = optionalCursor(request, "cursor");
            return switch (reviewParameter(request, "state")) {
                case "closed" -> reviews.listClosed(principal, id, cursor).map(this::terminalListRepresentation);
                case "merged" -> reviews.listMerged(principal, id, cursor).map(this::terminalListRepresentation);
                default -> throw new IllegalArgumentException("Expected a terminal review collection");
            };
        }).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> reviewActivity(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            var parameters = request.queryParams();
            if (!java.util.Set.of("before").containsAll(parameters.keySet())) {
                throw new IllegalArgumentException("Unexpected review activity query parameter");
            }
            var before = parameters.isEmpty() ? Optional.<ReviewActivity.Key>empty()
                    : Optional.of(ReviewActivity.Key.parse(reviewParameter(request, "before")));
            return reviews.activity(principal, repositoryId(request), before);
        }).map(PullRequestRestHandler::activityRepresentation).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static Map<String, Object> activityRepresentation(ReviewActivity.Page page) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("repositoryId", page.repositoryId());
        result.put("status", page.status().name());
        page.before().ifPresent(key -> result.put("before", key.token()));
        page.nextBefore().ifPresent(key -> result.put("nextBefore", key.token()));
        result.put("entries", page.entries().stream().map(entry -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", entry.key().token());
            item.put("kind", entry.key().kind().name());
            item.put("pullRequestId", entry.pullRequestId());
            item.put("title", entry.title());
            item.put("occurredAt", entry.occurredAt().toString());
            entry.conversationAfter().ifPresent(id -> item.put("conversationAfter", Long.toString(id)));
            return item;
        }).toList());
        return result;
    }

    private Mono<ServerResponse> listBranchPullRequests(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            if (!java.util.Set.of("sourceRef", "sourceTip", "after").containsAll(request.queryParams().keySet())) {
                throw new IllegalArgumentException("Unexpected branch review query parameter");
            }
            return reviews.listAtBranch(principal, repositoryId(request), reviewParameter(request, "sourceRef"),
                    reviewParameter(request, "sourceTip"), after(request));
        }).map(this::branchListRepresentation).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> listCommitPullRequests(ServerRequest request) {
        return principalId(request).flatMap(principal -> {
            if (!java.util.Set.of("commitId", "after").containsAll(request.queryParams().keySet())) {
                throw new IllegalArgumentException("Unexpected commit review query parameter");
            }
            return reviews.listAtCommit(principal, repositoryId(request), reviewParameter(request, "commitId"), after(request));
        }).map(this::commitListRepresentation).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    static String reviewParameter(ServerRequest request, String name) {
        var values = request.queryParams().get(name);
        if (values == null || values.size() != 1) throw new IllegalArgumentException("Missing or repeated review selection");
        return values.getFirst();
    }

    private Mono<ServerResponse> openPullRequest(ServerRequest request) {
        return principalId(request).flatMap(principal -> reviews.detail(principal, repositoryId(request), pullRequestId(request))
                .flatMap(detail -> {
                    var operator = new ReviewEvidence.Scope(detail.repository().repositoryId(), detail.pullRequestId(), principal);
                    var manageReviewers = reviewers.filter(handler -> detail.acceptsComments())
                            .map(handler -> handler.available(operator)).orElseGet(() -> Mono.just(false));
                    var canClose = closing.map(command -> command.available(new ClosePullRequestCommand(
                            operator.repository().toString(), operator.review(), principal))).orElseGet(() -> Mono.just(false));
                    return Mono.zip(manageReviewers, canClose, (manage, close) -> detailRepresentation(detail, manage, close));
                })).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> closeReview(ServerRequest request, ClosePullRequestUseCase command) {
        return principalId(request).flatMap(principal -> command.execute(new ClosePullRequestCommand(
                        repositoryId(request).toString(), pullRequestId(request), principal)))
                .flatMap(receipt -> ok(Map.of("repositoryId", receipt.repositoryId(), "pullRequestId", receipt.pullRequestId(),
                        "targetRef", receipt.targetRef(), "status", receipt.status())))
                .onErrorResume(ClosePullRequestUseCase.Conflict.class, failure -> problem(HttpStatus.CONFLICT,
                        "urn:magrathea-git:problem:review-close-conflict", "Close unavailable",
                        "The review is merged or a merge is pending. Refresh the review before taking further action."))
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> readConversation(ServerRequest request) {
        return principalId(request).flatMap(principal -> reviews.conversation(principal, repositoryId(request),
                        pullRequestId(request), after(request).map(PullRequestRestHandler::commentCursor).orElse(0L)))
                .map(this::conversationRepresentation).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> downloadRecordedPatch(ServerRequest request, ReviewFiles reader) {
        return principalId(request).flatMap(actor -> {
            if (!request.queryParams().isEmpty()) throw new IllegalArgumentException("Expected only a recorded review identity");
            String id = pullRequestId(request);
            String filename = id.matches("[A-Za-z0-9_-]{1,100}") ? "review-" + id + ".diff" : "recorded-review.diff";
            return reader.downloadPatch(repositoryId(request), id, actor)
                    .flatMap(patch -> AttachmentHttp.gitPatch(filename, patch.getBytes(StandardCharsets.UTF_8)));
        }).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> readRecordedPatchSummary(ServerRequest request, ReviewFiles reader) {
        return principalId(request).flatMap(actor -> {
            if (!request.queryParams().isEmpty()) throw new IllegalArgumentException("Expected only a recorded review identity");
            return reader.patchSummary(repositoryId(request), pullRequestId(request), actor);
        }).flatMap(summary -> ok(Map.of(
                "repositoryId", summary.repositoryId(), "pullRequestId", summary.reviewId(), "target", summary.target(),
                "base", summary.base(), "head", summary.head(), "additions", summary.totals().additions(),
                "deletions", summary.totals().deletions())))
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Mono<ServerResponse> createReview(ServerRequest request, OpenPullRequestUseCase opening) {
        return principalId(request).flatMap(principal -> {
            var key = submissionKey(request);
            var repository = repositoryId(request);
            if (!repository.toString().equals(request.pathVariable("repositoryId"))) throw new IllegalArgumentException("Invalid repository ID");
            return request.bodyToMono(JsonNode.class).switchIfEmpty(Mono.error(new IllegalArgumentException("Missing body")))
                    .flatMap(json -> {
                        var description = json.path("description");
                        if (!json.isObject() || json.size() != (description.isMissingNode() ? 3 : 4)
                                || !json.path("sourceRef").isString() || !json.path("targetRef").isString()
                                || !json.path("title").isString() || (!description.isMissingNode() && !description.isString())) {
                            throw new IllegalArgumentException("Expected two local branches, a title and optional description");
                        }
                        return opening.execute(new OpenPullRequestCommand(repository.toString(), principal,
                                json.path("sourceRef").asText(), json.path("targetRef").asText(), json.path("title").asText(),
                                description.asText("")), key);
                    });
        }).flatMap(receipt -> {
            Map<String, Object> result = new LinkedHashMap<>(Map.of("repositoryId", receipt.repositoryId(),
                    "pullRequestId", receipt.pullRequestId(), "sourceRef", receipt.sourceRef(), "targetRef", receipt.targetRef(),
                    "status", receipt.status(), "createdAt", receipt.createdAt().toString()));
            if (!receipt.description().isEmpty()) result.put("description", receipt.description());
            return ok(result);
        }).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    static UUID submissionKey(ServerRequest request) {
        var keys = request.headers().header("Idempotency-Key");
        if (keys.size() != 1 || !request.queryParams().isEmpty()) throw new IllegalArgumentException("Invalid submission");
        var key = UUID.fromString(keys.getFirst());
        if (!key.toString().equals(keys.getFirst())) throw new IllegalArgumentException("Invalid submission key");
        return key;
    }

    private Mono<ServerResponse> postComment(ServerRequest request, SubmitReviewComment submit) {
        return principalId(request).flatMap(principal -> {
            var key = submissionKey(request);
            return request.bodyToMono(JsonNode.class)
                    .switchIfEmpty(Mono.error(new IllegalArgumentException("Missing body")))
                    .flatMap(json -> {
                        boolean anchored = json.has("anchor") && files.isPresent();
                        boolean paged = anchored && json.has("filePage");
                        if (!json.isObject() || json.size() != (paged ? 3 : anchored ? 2 : 1) || !json.path("body").isString()) {
                            throw new IllegalArgumentException("Expected a comment body");
                        }
                        var command = new SubmitReviewComment.Command(repositoryId(request), pullRequestId(request), principal, key,
                                json.path("body").asText());
                        return submit.submit(anchored ? command.onLine(readAnchor(json.path("anchor")),
                                paged ? readReviewFilePage(json.get("filePage")) : ReviewFiles.FilePage.FIRST) : command);
                    });
        }).map(receipt -> {
            var result = commentRepresentation(receipt.repositoryId(), receipt.reviewId(), receipt.comment());
            result.put("repositoryId", receipt.repositoryId().toString());
            result.put("pullRequestId", receipt.reviewId());
            if (receipt.previousId() > 0) result.put("after", Long.toString(receipt.previousId()));
            return result;
        }).flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static ReviewFiles.FilePage readReviewFilePage(JsonNode node) {
        if (!node.isIntegralNumber() || !node.canConvertToInt()) throw new IllegalArgumentException("Expected a review file page number");
        return new ReviewFiles.FilePage(node.asInt());
    }

    private static ReviewFiles.Position readAnchor(JsonNode node) {
        if (!node.isObject() || node.size() != 6 || !node.path("target").isString() || !node.path("base").isString()
                || !node.path("head").isString() || !node.path("path").isString() || !node.path("side").isString()
                || !node.path("line").isIntegralNumber() || !node.path("line").canConvertToInt()) {
            throw new IllegalArgumentException("Expected a review line coordinate");
        }
        return new ReviewFiles.Position(node.path("target").asText(), node.path("base").asText(), node.path("head").asText(),
                node.path("path").asText(), node.path("side").asText(), node.path("line").asInt());
    }

    private Map<String, Object> commentRepresentation(UUID repository, String review, ReviewConversationPort.Comment comment) {
        var result = commentFields(comment);
        var links = new LinkedHashMap<String, Object>();
        Long root = comment.threadRootId();
        if (comment.position() != null) root = comment.id();
        if (root != null && threads.isPresent()) {
            if (comment.discussionStatus() != null) result.put("discussionStatus", comment.discussionStatus());
            links.put(ReviewThreadHttp.REL, Map.of("href", ReviewThreadHttp.href(publicOrigin, repository, review, root, 0)));
        }
        if (comment.position() != null && files.isPresent()) {
            links.put(FILE_LOCATION_REL, Map.of("href", reviewFileLocationHref(repository, review, comment.id())));
        }
        if (!links.isEmpty()) result.put("_links", links);
        return result;
    }

    static Map<String, Object> commentFields(ReviewConversationPort.Comment comment) {
        var result = new LinkedHashMap<String, Object>();
        result.put("id", Long.toString(comment.id()));
        result.put("authorId", comment.authorId());
        result.put("body", comment.body());
        result.put("createdAt", comment.createdAt().toString());
        if (comment.threadRootId() != null) result.put("threadRootId", Long.toString(comment.threadRootId()));
        var position = comment.position();
        if (position != null) result.put("anchor", position);
        return result;
    }

    private Map<String, Object> filesRepresentation(ReviewFiles.Page page) {
        return filesRepresentation(page, null);
    }

    private Map<String, Object> filesRepresentation(ReviewFiles.Page page, ReviewConversationPort.Comment selected) {
        var diff = page.diff();
        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", diff.repositoryId());
        result.put("pullRequestId", page.reviewId());
        result.put("target", diff.target());
        result.put("base", diff.base());
        result.put("head", diff.head());
        result.put("graphStatus", diff.graphStatus());
        result.put("truncated", diff.truncated());
        int filePage = diff.filePage().number();
        result.put("filePage", filePage);
        result.put("files", diff.files().stream().map(file -> recordedFileRepresentation(diff, file)).toList());
        result.put("comments", page.comments().stream().map(comment -> commentRepresentation(diff.repositoryId(), page.reviewId(), comment)).toList());
        if (selected != null) result.put("selectedComment", commentRepresentation(diff.repositoryId(), page.reviewId(), selected));
        if (page.after() > 0) result.put("after", Long.toString(page.after()));
        var links = new LinkedHashMap<String, Object>();
        links.put(SELF_REL, Map.of("href", selected == null ? reviewFilesHref(diff.repositoryId(), page.reviewId(), filePage, page.after())
                : reviewFileLocationHref(diff.repositoryId(), page.reviewId(), selected.id())));
        if (diff.base() != null && !diff.files().isEmpty()) {
            var patch = reviewChildUri(diff.repositoryId(), "files").pathSegment("patch");
            links.put(RECORDED_PATCH_REL, Map.of("href", patch.encode().buildAndExpand(page.reviewId()).toUriString()));
            var summary = reviewChildUri(diff.repositoryId(), "files").pathSegment("patch-summary");
            links.put(RECORDED_PATCH_SUMMARY_REL, Map.of("href", summary.encode().buildAndExpand(page.reviewId()).toUriString()));
        }
        if (selected != null) {
            links.put(CURRENT_FILE_LOCATION_REL, Map.of("href",
                    currentFileLocationHref(diff.repositoryId(), page.reviewId(), selected.id())));
        }
        if (page.hasMore()) links.put("next", Map.of("href", reviewFilesHref(diff.repositoryId(), page.reviewId(),
                filePage, page.comments().getLast().id())));
        if (diff.hasNextFiles()) links.put("next-files", Map.of("href",
                reviewFilesHref(diff.repositoryId(), page.reviewId(), filePage + 1, 0)));
        if (filePage > 1) links.put("previous-files", Map.of("href",
                reviewFilesHref(diff.repositoryId(), page.reviewId(), filePage - 1, 0)));
        result.put("_links", links);
        return result;
    }

    private Map<String, Object> recordedFileRepresentation(ReviewFiles.Diff diff, ReviewFiles.File file) {
        var result = new LinkedHashMap<String, Object>();
        result.put("path", file.path());
        result.put("change", file.change());
        result.put("status", file.status());
        result.put("lines", file.lines());
        if (file.before() != null && !file.before().path().equals(file.path())) result.put("oldPath", file.before().path());
        if (file.before() != null) result.put("before", recordedVersion(diff.repositoryId(), diff.base(), file.before()));
        if (file.after() != null) result.put("after", recordedVersion(diff.repositoryId(), diff.head(), file.after()));
        return result;
    }

    private Map<String, Object> recordedVersion(UUID repository, String commit, ReviewFiles.FileVersion version) {
        var kind = switch (version.kind()) {
            case FILE -> RepositoryEntryLinks.Kind.FILE;
            case SYMLINK -> RepositoryEntryLinks.Kind.SYMLINK;
            case SUBMODULE -> RepositoryEntryLinks.Kind.SUBMODULE;
        };
        return RepositoryEntryLinks.version(publicOrigin, kind, repository, commit, version.path());
    }

    private static ReviewThreads.Scope fileLocationScope(ServerRequest request, String actor) {
        if (!request.queryParams().isEmpty()) throw new IllegalArgumentException("Unexpected recorded location query");
        return new ReviewThreads.Scope(repositoryId(request), pullRequestId(request),
                commentCursor(request.pathVariable("comment")), actor);
    }

    private Map<String, Object> currentFileLocation(ReviewFiles.CurrentLocation location) {
        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", location.repositoryId());
        result.put("pullRequestId", location.reviewId());
        result.put("commentId", Long.toString(location.commentId()));
        var assessment = location.assessment();
        result.put("status", assessment.status().name());
        if (assessment.position() != null) {
            result.put("position", assessment.position());
            result.put("filePage", assessment.filePage().number());
            result.put("pathMatch", assessment.pathMatch().name());
        }
        result.put("_links", Map.of(SELF_REL, Map.of("href",
                currentFileLocationHref(location.repositoryId(), location.reviewId(), location.commentId()))));
        return result;
    }

    static long commentCursor(String value) {
        if (!value.matches("[1-9][0-9]{0,18}")) throw new IllegalArgumentException("Invalid comment cursor");
        return Long.parseLong(value);
    }

    private String conversationHref(UUID id, String reviewId, long after) {
        return reviewChildHref(id, reviewId, "conversation", after);
    }

    private String reviewChildHref(UUID id, String reviewId, String child, long after) {
        var uri = reviewChildUri(id, child);
        if (after > 0) uri.queryParam("after", after);
        return uri.encode().buildAndExpand(reviewId).toUriString();
    }

    private String reviewFilesHref(UUID id, String reviewId, int filePage, long after) {
        var uri = reviewChildUri(id, "files");
        if (filePage > 1) uri.queryParam("filePage", filePage);
        if (after > 0) uri.queryParam("after", after);
        return uri.encode().buildAndExpand(reviewId).toUriString();
    }

    private String reviewFileLocationHref(UUID id, String reviewId, long comment) {
        return reviewChildUri(id, "files").pathSegment("at", Long.toString(comment)).encode().buildAndExpand(reviewId).toUriString();
    }

    private String currentFileLocationHref(UUID id, String reviewId, long comment) {
        return reviewFileLocationHref(id, reviewId, comment) + "/current";
    }

    private UriComponentsBuilder reviewChildUri(UUID id, String child) {
        return UriComponentsBuilder.fromUri(publicOrigin.resolve(PULL_REQUESTS_TEMPLATE.formatted(id)))
                .pathSegment("{review}", child);
    }

    private Map<String, Object> conversationRepresentation(ReviewConversationPort.Page page) {
        var links = new LinkedHashMap<String, Object>();
        links.put(SELF_REL, Map.of("href", conversationHref(page.repositoryId(), page.reviewId(), page.after())));
        if (page.hasMore()) {
            long next = page.comments().getLast().id();
            links.put("next", Map.of("href", conversationHref(page.repositoryId(), page.reviewId(), next)));
        }
        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", page.repositoryId().toString());
        result.put("pullRequestId", page.reviewId());
        if (page.after() > 0) result.put("after", Long.toString(page.after()));
        result.put("comments", page.comments().stream().map(comment -> commentRepresentation(page.repositoryId(), page.reviewId(), comment)).toList());
        result.put("_links", links);
        return result;
    }

    static Mono<ServerResponse> ok(Map<String, Object> body) {
        return ServerResponse.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .contentType(APPLICATION_JSON).bodyValue(body);
    }

    static Optional<String> after(ServerRequest request) {
        return optionalCursor(request, "after");
    }

    private static Optional<String> optionalCursor(ServerRequest request, String name) {
        var values = request.queryParams().get(name);
        if (values == null) return Optional.empty();
        if (values.size() != 1 || values.getFirst() == null || values.getFirst().isBlank()) {
            throw new IllegalArgumentException("Expected one review cursor");
        }
        return Optional.of(values.getFirst());
    }

    private String pageHref(UUID id, Optional<String> after) {
        var base = publicOrigin.resolve(PULL_REQUESTS_TEMPLATE.formatted(id));
        return after.map(cursor -> UriComponentsBuilder.fromUri(base).queryParam("after", "{cursor}")
                .encode().buildAndExpand(cursor).toUriString()).orElseGet(base::toASCIIString);
    }

    private Map<String, Object> listRepresentation(PullRequestReadService.Listing page) {
        var id = page.repository().repositoryId();
        var links = new LinkedHashMap<>(pullRequestLinks(id, null));
        links.put(SELF_REL, Map.of("href", pageHref(id, page.after()), "templated", false));
        if (opening.isPresent()) links.put("urn:magrathea-git:rel:open-pull-request", Map.of("href", pageHref(id, Optional.empty())));
        page.nextAfter().ifPresent(cursor -> links.put("next", Map.of(
                "href", pageHref(id, Optional.of(cursor)), "templated", false)));
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("truncated", page.nextAfter().isPresent());
        metadata.put("limit", PullRequestReadService.PAGE_SIZE);
        page.after().ifPresent(cursor -> metadata.put("after", cursor));
        return Map.of("repositoryId", id.toString(), "canonicalPath", page.repository().canonicalPath(),
                "pullRequests", page.ids(), "page", metadata, "_links", links);
    }

    private Map<String, Object> terminalListRepresentation(PullRequestReadService.ClosedListing page) {
        var id = page.repository().repositoryId();
        var links = new LinkedHashMap<String, Object>();
        links.put(SELF_REL, Map.of("href", terminalPageHref(id, page.state(), page.after())));
        page.nextAfter().ifPresent(cursor -> links.put("next", Map.of("href", terminalPageHref(id, page.state(), Optional.of(cursor)))));
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("limit", PullRequestReadService.PAGE_SIZE);
        metadata.put("truncated", page.nextAfter().isPresent());
        page.after().ifPresent(cursor -> metadata.put("after", cursor));
        var rows = page.entries().stream()
                .map(entry -> reviewRow(id, entry.pullRequestId(), entry.title(), entry.status())).toList();
        return Map.of("repositoryId", id.toString(), "canonicalPath", page.repository().canonicalPath(),
                "state", page.state(), "pullRequests", rows, "page", metadata, "_links", links);
    }

    private Map<String, Object> titleListRepresentation(PullRequestReadService.TitleListing page) {
        var id = page.repository().repositoryId();
        var links = new LinkedHashMap<String, Object>();
        links.put(SELF_REL, Map.of("href", reviewSearchHref(id, page.state(), page.title(), page.after())));
        if ("open".equals(page.state()) && opening.isPresent()) {
            links.put("urn:magrathea-git:rel:open-pull-request", Map.of("href", pageHref(id, Optional.empty())));
        }
        page.nextAfter().ifPresent(cursor -> links.put("next",
                Map.of("href", reviewSearchHref(id, page.state(), page.title(), Optional.of(cursor)))));
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("limit", PullRequestReadService.PAGE_SIZE);
        metadata.put("truncated", page.nextAfter().isPresent());
        page.after().ifPresent(cursor -> metadata.put("after", cursor));
        var rows = page.matches().stream()
                .map(match -> reviewRow(id, match.pullRequestId(), match.title(), match.status())).toList();
        return Map.of("repositoryId", id.toString(), "canonicalPath", page.repository().canonicalPath(),
                "state", page.state(), "q", page.title(), "pullRequests", rows, "page", metadata, "_links", links);
    }

    private Map<String, Object> reviewRow(UUID id, String review, String title, String status) {
        return Map.of("pullRequestId", review, "title", title, "status", status,
                "_links", Map.of(SELF_REL, pullRequestLinks(id, review).get(SELF_REL)));
    }

    private String reviewSearchHref(UUID id, String state, String title, Optional<String> after) {
        var uri = UriComponentsBuilder.fromUri(publicOrigin.resolve(PULL_REQUESTS_TEMPLATE.formatted(id)))
                .queryParam("state", "{state}").queryParam("q", "{title}");
        return after.map(cursor -> uri.queryParam("cursor", "{cursor}").encode().buildAndExpand(state, title, cursor).toUriString())
                .orElseGet(() -> uri.encode().buildAndExpand(state, title).toUriString());
    }

    private String terminalPageHref(UUID id, String state, Optional<String> after) {
        var uri = UriComponentsBuilder.fromUri(publicOrigin.resolve(PULL_REQUESTS_TEMPLATE.formatted(id)))
                .queryParam("state", state);
        return after.map(cursor -> uri.queryParam("cursor", "{cursor}").encode().buildAndExpand(cursor).toUriString())
                .orElseGet(() -> uri.build().toUriString());
    }

    private Map<String, Object> branchListRepresentation(PullRequestReadService.BranchListing page) {
        var id = page.repository().repositoryId();
        var links = new LinkedHashMap<String, Object>();
        links.put(SELF_REL, Map.of("href", branchPageHref(id, page.sourceRef(), page.sourceTip(), page.after())));
        page.nextAfter().ifPresent(cursor -> links.put("next",
                Map.of("href", branchPageHref(id, page.sourceRef(), page.sourceTip(), Optional.of(cursor)))));
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("limit", PullRequestReadService.PAGE_SIZE);
        page.after().ifPresent(cursor -> metadata.put("after", cursor));
        var rows = page.entries().stream().map(review -> Map.of(
                "pullRequestId", review.pullRequestId(), "title", review.title(),
                "_links", Map.of(SELF_REL, pullRequestLinks(id, review.pullRequestId()).get(SELF_REL)))).toList();
        return Map.of("repositoryId", id.toString(), "canonicalPath", page.repository().canonicalPath(),
                "sourceRef", page.sourceRef(), "sourceTip", page.sourceTip(), "pullRequests", rows,
                "page", metadata, "_links", links);
    }

    private String branchPageHref(UUID id, String sourceRef, String sourceTip, Optional<String> after) {
        var uri = UriComponentsBuilder.fromUri(publicOrigin.resolve(BRANCH_PULL_REQUESTS_TEMPLATE.formatted(id)))
                .queryParam("sourceRef", "{ref}").queryParam("sourceTip", "{tip}");
        return after.map(cursor -> uri.queryParam("after", "{cursor}").encode()
                        .buildAndExpand(sourceRef, sourceTip, cursor).toUriString())
                .orElseGet(() -> uri.encode().buildAndExpand(sourceRef, sourceTip).toUriString());
    }

    private Map<String, Object> commitListRepresentation(PullRequestReadService.CommitListing page) {
        var id = page.repository().repositoryId();
        var links = new LinkedHashMap<String, Object>();
        links.put(SELF_REL, Map.of("href", commitReviewHref(publicOrigin, id, page.commitId(), page.after())));
        page.nextAfter().ifPresent(cursor -> links.put("next",
                Map.of("href", commitReviewHref(publicOrigin, id, page.commitId(), Optional.of(cursor)))));
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("limit", PullRequestReadService.PAGE_SIZE);
        page.after().ifPresent(cursor -> metadata.put("after", cursor));
        var rows = page.entries().stream().map(review -> Map.of(
                "pullRequestId", review.pullRequestId(), "title", review.title(), "status", review.status(),
                "associations", review.associations().stream().map(role -> role.toLowerCase(java.util.Locale.ROOT)
                        .replace('_', '-')).toList(),
                "_links", Map.of(SELF_REL, pullRequestLinks(id, review.pullRequestId()).get(SELF_REL)))).toList();
        return Map.of("repositoryId", id.toString(), "canonicalPath", page.repository().canonicalPath(),
                "commitId", page.commitId(), "pullRequests", rows, "page", metadata, "_links", links);
    }

    static String commitReviewHref(URI origin, UUID id, String commitId, Optional<String> after) {
        var uri = UriComponentsBuilder.fromUri(origin.resolve(COMMIT_PULL_REQUESTS_TEMPLATE.formatted(id)))
                .queryParam("commitId", "{commit}");
        return after.map(cursor -> uri.queryParam("after", "{cursor}").encode().buildAndExpand(commitId, cursor).toUriString())
                .orElseGet(() -> uri.encode().buildAndExpand(commitId).toUriString());
    }

    private Map<String, Object> detailRepresentation(
            PullRequestReadService.Detail state, boolean manageReviewers, boolean canClose) {
        var detail = state.repository();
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
        if (!state.description().isEmpty()) result.put("description", state.description());
        var links = new LinkedHashMap<>(pullRequestLinks(detail.repositoryId(), state.pullRequestId()));
        if (canClose) links.put("urn:magrathea-git:rel:close-pull-request", Map.of("href",
                reviewChildHref(detail.repositoryId(), state.pullRequestId(), "close", 0)));
        if (manageReviewers) links.put(ReviewersHttp.REL, Map.of("href",
                reviewChildHref(detail.repositoryId(), state.pullRequestId(), "reviewers", 0)));
        evidence.ifPresent(handler -> {
            links.put(ReviewEvidenceHttp.REL, Map.of("href", handler.href(detail.repositoryId(), state.pullRequestId(), null)));
            links.put(ReviewEvidenceHttp.CHECKS_REL, Map.of("href", handler.checksHref(detail.repositoryId(), state.pullRequestId())));
        });
        if (files.isPresent() && state.hasRecordedCommits()) {
            String href = reviewChildHref(detail.repositoryId(), state.pullRequestId(), "files", 0);
            links.put("urn:magrathea-git:rel:review-files", Map.of("href", href));
            links.put(FILE_LOCATION_REL, Map.of("href", href + "/at/{comment}", "templated", true));
        }
        if (state.hasRecordedCommits()) commits.ifPresent(handler -> links.put(ReviewCommitsHttp.REL,
                Map.of("href", handler.href(detail.repositoryId(), state.pullRequestId(), 1))));
        if (submit.isPresent() && state.acceptsComments()) {
            links.put("urn:magrathea-git:rel:add-comment", Map.of("href", conversationHref(detail.repositoryId(), state.pullRequestId(), 0)));
        }
        result.put("_links", links);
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
                    "href", UriComponentsBuilder.fromUri(publicOrigin.resolve(PULL_REQUESTS_TEMPLATE.formatted(id)))
                            .pathSegment("{review}").encode().buildAndExpand(pullRequestId).toUriString(),
                    "templated", false));
            links.put(CONVERSATION_REL, Map.of("href", conversationHref(repositoryId, pullRequestId, 0)));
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

    static Mono<String> principalId(ServerRequest request) {
        return request.principal()
                .map(Principal::getName)
                .switchIfEmpty(Mono.error(new PullRequestReadService.Denied()));
    }

    static UUID repositoryId(ServerRequest request) {
        String value = request.pathVariable("repositoryId");
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException failure) {
            throw new ResourceNotFoundException(
                    "repository is absent or not readable");
        }
    }

    static String pullRequestId(ServerRequest request) {
        String value = request.pathVariable("pullRequestId");
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "a pull request id is required");
        }
        return value;
    }

    static Mono<ServerResponse> problemResponse(Throwable error) {
        if (error instanceof ResourceNotFoundException || error instanceof PullRequestReadService.NotFound) {
            return problem(HttpStatus.NOT_FOUND,
                    "urn:magrathea-git:problem:resource-not-found",
                    "Resource Not Found",
                    "The requested resource does not exist or is not readable.");
        }
        if (error instanceof PullRequestReadService.Denied || error instanceof SubmitReviewComment.Denied || error instanceof OpenPullRequestUseCase.Denied) {
            return problem(HttpStatus.FORBIDDEN,
                    "urn:magrathea-git:problem:forbidden",
                    "Forbidden",
                    "The principal may not read that repository pull-request resource.");
        }
        if (error instanceof PullRequestReadService.CollectionUnavailable) {
            return problem(HttpStatus.SERVICE_UNAVAILABLE,
                    "urn:magrathea-git:problem:review-collection-unavailable",
                    "Pull requests temporarily unavailable",
                    "The pull request page could not be read. Try again shortly.");
        }
        if (error instanceof PullRequestReadService.ReviewReadUnavailable || error instanceof ReviewCommits.StorageUnavailable) {
            return problem(HttpStatus.SERVICE_UNAVAILABLE,
                    "urn:magrathea-git:problem:review-read-unavailable",
                    "Pull request temporarily unavailable",
                    "The selected pull request resource could not be read. Try again shortly.");
        }
        if (error instanceof ReviewFiles.InvalidLine || error instanceof ReviewFiles.Unavailable) {
            return problem(HttpStatus.UNPROCESSABLE_ENTITY, "urn:magrathea-git:problem:review-line-unavailable",
                    "Review line unavailable", "The requested change is unavailable in the recorded comparison.");
        }
        if (error instanceof ReviewFiles.WindowUnavailable) {
            return problem(HttpStatus.UNPROCESSABLE_ENTITY, "urn:magrathea-git:problem:review-file-window-unavailable",
                    "Review file page unavailable", "The recorded comparison has no file window at this position.");
        }
        if (error instanceof ReviewFiles.PatchUnavailable) {
            return problem(HttpStatus.UNPROCESSABLE_ENTITY, "urn:magrathea-git:problem:recorded-review-patch-unavailable",
                    "Recorded diff unavailable", "A complete patch could not be produced for the recorded comparison.");
        }
        if (error instanceof ReviewFiles.StorageUnavailable) {
            return problem(HttpStatus.SERVICE_UNAVAILABLE, "urn:magrathea-git:problem:review-storage-unavailable",
                    "Review files unavailable", "The recorded comparison could not be read.");
        }
        if (error instanceof ReviewEvidence.Changed || error instanceof ReviewEvidence.Closed) {
            return problem(HttpStatus.CONFLICT, "urn:magrathea-git:problem:review-revision-changed", "Review changed",
                    "An open review and the current observed commits are required.");
        }
        if (error instanceof ReviewThreads.Conflict) {
            return problem(HttpStatus.CONFLICT, "urn:magrathea-git:problem:discussion-changed", "Discussion changed",
                    "Read the current discussion before applying this operation.");
        }
        if (error instanceof SubmitReviewComment.ReviewNotOpen) {
            return problem(HttpStatus.CONFLICT, "urn:magrathea-git:problem:review-not-open", "Review closed",
                    "The review no longer accepts comments.");
        }
        if (error instanceof OpenPullRequestUseCase.UnavailableBranch) {
            return problem(HttpStatus.UNPROCESSABLE_ENTITY, "urn:magrathea-git:problem:branch-unavailable",
                    "Branch unavailable", "Both selected local branches must point to available commits.");
        }
        if (error instanceof SubmitReviewComment.KeyConflict || error instanceof OpenPullRequestUseCase.Conflict) {
            return problem(HttpStatus.CONFLICT, "urn:magrathea-git:problem:submission-key-conflict", "Submission conflict",
                    "This key has already been used for a different submission.");
        }
        if (error instanceof ServerWebInputException || error instanceof IllegalArgumentException) {
            return problem(HttpStatus.BAD_REQUEST,
                    "urn:magrathea-git:problem:invalid-request-shape",
                    "Invalid Request Shape",
                    "The request does not match the expected pull-request schema.");
        }
        return internalError(error);
    }

    static Mono<ServerResponse> problem(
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
