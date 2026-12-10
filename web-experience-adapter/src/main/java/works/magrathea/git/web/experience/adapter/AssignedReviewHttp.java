package works.magrathea.git.web.experience.adapter;

import java.util.Map;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import works.magrathea.git.code.review.application.AssignedPullRequestReview;

/** OIDC presentation of the assigned, current review and its authenticated approval action. */
public final class AssignedReviewHttp {
    public static final String ROUTE = PullRequestRestHandler.PULL_REQUEST_ROUTE + "/review-request";
    private final AssignedPullRequestReview reviews;

    public AssignedReviewHttp(AssignedPullRequestReview reviews) { this.reviews = reviews; }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().GET(ROUTE, request -> ReviewEvidenceHttp.scope(request).flatMap(scope -> {
            if (!request.queryParams().isEmpty()) throw new IllegalArgumentException("Unexpected review parameters");
            String approval = UriComponentsBuilder.fromPath(PullRequestRestHandler.APPROVAL_ROUTE)
                    .encode().buildAndExpand(scope.repository(), scope.review()).toUriString();
            return reviews.inspect(scope).flatMap(item -> PullRequestRestHandler.ok(Map.of(
                    "repositoryId",scope.repository(),"pullRequestId",scope.review(),"title",item.title(),
                    "sourceRef",item.sourceRef(),"targetRef",item.targetRef(),"current",item.current(),"diff",item.diff(),
                    "_links",Map.of("self", Map.of("href", request.uri().getRawPath()),
                            "urn:magrathea-git:rel:approve-revision",Map.of("href",approval)))));
        }).onErrorResume(PullRequestRestHandler::problemResponse))
                .PUT(PullRequestRestHandler.APPROVAL_ROUTE, request -> ReviewEvidenceHttp.approve(request, reviews::approve))
                .build();
    }
}
