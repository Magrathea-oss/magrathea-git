package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import works.magrathea.git.code.review.application.ReviewThreads;

final class ReviewThreadHttp {
    static final String REL = "urn:magrathea-git:rel:review-thread";
    static final String UPDATE = "urn:magrathea-git:rel:update-thread";
    private final URI origin;
    private final ReviewThreads threads;

    ReviewThreadHttp(URI origin, ReviewThreads threads) {
        this.origin = origin;
        this.threads = threads;
    }

    static String href(URI origin, UUID repository, String review, long root, long after) {
        var uri = UriComponentsBuilder.fromUri(origin.resolve(PullRequestRestHandler.PULL_REQUESTS_TEMPLATE.formatted(repository)))
                .pathSegment("{review}", "threads", Long.toString(root));
        if (after > 0) uri.queryParam("after", after);
        return uri.encode().buildAndExpand(review).toUriString();
    }

    private Mono<ReviewThreads.Scope> scope(ServerRequest request) {
        return PullRequestRestHandler.principalId(request).map(actor -> new ReviewThreads.Scope(
                PullRequestRestHandler.repositoryId(request), PullRequestRestHandler.pullRequestId(request),
                PullRequestRestHandler.commentCursor(request.pathVariable("root")), actor));
    }

    Mono<ServerResponse> read(ServerRequest request) {
        return scope(request).flatMap(scope -> threads.read(scope, PullRequestRestHandler.after(request)
                        .map(PullRequestRestHandler::commentCursor).orElse(0L)))
                .map(this::page).flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    Mono<ServerResponse> change(ServerRequest request) {
        return scope(request).flatMap(scope -> {
            var key = PullRequestRestHandler.submissionKey(request);
            return request.bodyToMono(JsonNode.class).switchIfEmpty(Mono.error(new IllegalArgumentException("Missing command")))
                    .map(ReviewThreadHttp::parse).flatMap(command -> threads.change(scope, key, command));
        }).map(ReviewThreadHttp::receipt).flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static ReviewThreads.Command parse(JsonNode json) {
        if (!json.isObject() || !json.path("operation").isString() || !json.path("expectedVersion").isString()) {
            throw new IllegalArgumentException("Expected discussion operation and version");
        }
        var operation = ReviewThreads.Operation.valueOf(json.path("operation").asText());
        boolean reply = operation == ReviewThreads.Operation.REPLY;
        if (json.size() != (reply ? 3 : 2) || (reply && !json.path("body").isString())) {
            throw new IllegalArgumentException("Invalid discussion operation fields");
        }
        String version = json.path("expectedVersion").asText();
        long expected = version.equals("0") ? 0 : PullRequestRestHandler.commentCursor(version);
        return new ReviewThreads.Command(operation, expected, reply ? json.path("body").asText() : null);
    }

    private static Map<String,Object> representation(ReviewThreads.Scope scope, String status, long version) {
        var result = new LinkedHashMap<String,Object>();
        result.put("repositoryId", scope.repository().toString());
        result.put("pullRequestId", scope.review());
        result.put("rootId", Long.toString(scope.root()));
        result.put("status", status);
        result.put("version", Long.toString(version));
        return result;
    }

    private Map<String,Object> page(ReviewThreads.Page page) {
        var scope = page.scope();
        var result = representation(scope, page.status(), page.version());
        var links = new LinkedHashMap<String,Object>();
        links.put("self", link(scope, page.after()));
        if (page.writable()) links.put(UPDATE, link(scope, 0));
        if (page.hasMore()) links.put("next", link(scope, page.comments().getLast().id()));
        if (page.after() != 0) result.put("after", Long.toString(page.after()));
        result.put("opening", PullRequestRestHandler.commentFields(page.opening()));
        result.put("comments", page.comments().stream().map(PullRequestRestHandler::commentFields).toList());
        result.put("_links", links);
        return result;
    }

    private Map<String,String> link(ReviewThreads.Scope scope, long after) {
        return Map.of("href", href(origin, scope.repository(), scope.review(), scope.root(), after));
    }

    private static Map<String,Object> receipt(ReviewThreads.Result receipt) {
        var result = representation(receipt.scope(), receipt.status(), receipt.version());
        var command = receipt.command();
        result.put("operation", command.operation().name());
        result.put("expectedVersion", Long.toString(command.expectedVersion()));
        if (receipt.replyId() != null) {
            result.put("replyId", Long.toString(receipt.replyId()));
            result.put("body", command.body());
        }
        if (receipt.previousReply() > 0) result.put("after", Long.toString(receipt.previousReply()));
        return result;
    }
}
