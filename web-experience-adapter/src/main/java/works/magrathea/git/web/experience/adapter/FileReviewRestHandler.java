package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.RelatedFileReviews;

/** HTTP representation of the open-review query for one pinned file. */
public final class FileReviewRestHandler {
    static final String RELATION = "urn:magrathea-git:rel:file-pull-requests";
    public static final String ROUTE = "/api/repositories/{repositoryId}/file-pull-requests";
    private static final String RESOURCE = "/api/repositories/%s/file-pull-requests";
    private final URI origin;
    private final RelatedFileReviews reviews;

    public FileReviewRestHandler(URI origin, RelatedFileReviews reviews) {
        this.origin = origin;
        this.reviews = reviews;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().GET(ROUTE, this::list).build();
    }

    private Mono<ServerResponse> list(ServerRequest request) {
        return PullRequestRestHandler.principalId(request).flatMap(actor -> {
            if (!Set.of("commitId", "path", "targetRef", "after").containsAll(request.queryParams().keySet())) {
                throw new IllegalArgumentException("Unexpected file review query parameter");
            }
            var scope = new RelatedFileReviews.Scope(PullRequestRestHandler.repositoryId(request),
                    PullRequestRestHandler.reviewParameter(request, "commitId"),
                    PullRequestRestHandler.reviewParameter(request, "path"),
                    PullRequestRestHandler.reviewParameter(request, "targetRef"));
            return reviews.list(actor, scope, PullRequestRestHandler.after(request));
        }).map(this::representation).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private Map<String, Object> representation(RelatedFileReviews.Result result) {
        var scope = result.scope();
        var links = new LinkedHashMap<String, Object>();
        links.put("self", Map.of("href", href(scope, result.after())));
        result.next().ifPresent(next -> links.put("next", Map.of("href", href(scope, Optional.of(next)))));
        var page = new LinkedHashMap<String, Object>();
        page.put("limit", RelatedFileReviews.WINDOW_LIMIT);
        page.put("scanned", result.scanned());
        page.put("partial", result.partial());
        result.after().ifPresent(after -> page.put("after", after));
        var entries = result.entries().stream().map(entry -> Map.of("pullRequestId", entry.id(), "title", entry.title(),
                "_links", Map.of("self", Map.of("href", UriComponentsBuilder.fromUri(origin)
                        .replacePath("/api/repositories/" + scope.repository() + "/pull-requests")
                        .pathSegment("{review}").encode().buildAndExpand(entry.id()).toUriString())))).toList();
        return Map.of("repositoryId", scope.repository().toString(), "commitId", scope.commit(), "path", scope.path(),
                "targetRef", scope.targetRef(), "pullRequests", entries, "page", page, "_links", links);
    }

    static String template(URI origin, UUID repository, String commit, String path) {
        return fileResource(origin, repository).encode().buildAndExpand(commit, path).toUriString() + "{&targetRef,after}";
    }

    private String href(RelatedFileReviews.Scope scope, Optional<String> after) {
        var uri = fileResource(origin, scope.repository()).queryParam("targetRef", "{target}");
        return after.map(cursor -> uri.queryParam("after", "{after}").encode()
                .buildAndExpand(scope.commit(), scope.path(), scope.targetRef(), cursor).toUriString())
                .orElseGet(() -> uri.encode().buildAndExpand(scope.commit(), scope.path(), scope.targetRef()).toUriString());
    }

    private static UriComponentsBuilder fileResource(URI origin, UUID repository) {
        return UriComponentsBuilder.fromUri(origin.resolve(RESOURCE.formatted(repository)))
                .queryParam("commitId", "{commit}").queryParam("path", "{path}");
    }
}
