package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewCommits;

record ReviewCommitsHttp(URI origin, ReviewCommits commits) {
    static final String REL = "urn:magrathea-git:rel:review-commits";

    Mono<ServerResponse> read(ServerRequest request) {
        return PullRequestRestHandler.principalId(request).flatMap(actor -> {
            var repository = PullRequestRestHandler.repositoryId(request);
            if (!repository.toString().equals(request.pathVariable("repositoryId"))) throw new PullRequestReadService.NotFound();
            return commits.read(repository, PullRequestRestHandler.pullRequestId(request), actor, position(request));
        }).map(this::representation).flatMap(PullRequestRestHandler::ok)
                .onErrorResume(ReviewCommits.WindowUnavailable.class, error -> PullRequestRestHandler.problem(
                        HttpStatus.UNPROCESSABLE_ENTITY, "urn:magrathea-git:problem:review-commit-window-unavailable",
                        "Review commit page unavailable", "The recorded comparison has no commit window at this position."))
                .onErrorResume(ReviewCommits.RecordedObjectsUnavailable.class, error -> PullRequestRestHandler.problem(
                        HttpStatus.UNPROCESSABLE_ENTITY, "urn:magrathea-git:problem:recorded-review-commits-unavailable",
                        "Recorded commits unavailable", "The exact revision could not be read."))
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static ReviewCommits.Position position(ServerRequest request) {
        var parameters = request.queryParams();
        if (parameters.isEmpty()) return ReviewCommits.Position.FIRST;
        var value = parameters.get("commitPage");
        if (parameters.size() != 1 || value == null || value.size() != 1) throw new IllegalArgumentException("Invalid review commit query");
        return ReviewCommits.Position.parse(value.getFirst());
    }

    String href(UUID repository, String review, int page) {
        var uri = UriComponentsBuilder.fromUri(origin.resolve(PullRequestRestHandler.PULL_REQUESTS_TEMPLATE.formatted(repository)))
                .pathSegment("{review}", "commits");
        if (page > 1) uri.queryParam("commitPage", page);
        return uri.encode().buildAndExpand(review).toUriString();
    }

    private Map<String, Object> representation(ReviewCommits.Page page) {
        var window = page.window();
        var repository = window.repository();
        var review = page.reviewId();
        int number = window.position().number();
        var links = new LinkedHashMap<String, Object>();
        links.put("self", Map.of("href", href(repository, review, number)));
        if (number > 1) links.put("prev", Map.of("href", href(repository, review, number - 1)));
        if (window.hasNext()) links.put("next", Map.of("href", href(repository, review, number + 1)));

        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", repository.toString());
        result.put("pullRequestId", review);
        result.put("target", window.target());
        result.put("head", window.head());
        result.put("commitPage", number);
        window.total().ifPresent(total -> result.put("total", total));
        result.put("commits", window.commits());
        result.put("_links", links);
        return result;
    }
}
