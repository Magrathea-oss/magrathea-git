package works.magrathea.git.web.experience.adapter;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import works.magrathea.git.code.review.application.PullRequestReadService;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import works.magrathea.git.code.review.application.ConfirmReviewMerge;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeCommand;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeUseCase;
import works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Open-development transport for an explicitly confirmed protected merge. */
public final class ConfirmReviewMergeHttp {
    public static final String ROUTE = PullRequestRestHandler.PULL_REQUEST_ROUTE + "/merge";
    private final ConfirmReviewMerge merges;

    public ConfirmReviewMergeHttp(ConfirmReviewMerge merges) { this.merges = merges; }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().POST(ROUTE, this::confirm).build();
    }

    private Mono<ServerResponse> confirm(ServerRequest request) {
        return PullRequestRestHandler.principalId(request).flatMap(actor -> request.bodyToMono(JsonNode.class)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Missing merge submission")))
                .map(body -> command(request, body, actor)).flatMap(merges::execute))
                .flatMap(receipt -> ServerResponse.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON).bodyValue(receipt))
                .onErrorResume(ConfirmReviewMerge.Unavailable.class, e -> PullRequestRestHandler.problemResponse(new PullRequestReadService.NotFound()))
                .onErrorResume(ConfirmReviewMerge.Denied.class, e -> PullRequestRestHandler.problemResponse(new PullRequestReadService.Denied()))
                .onErrorResume(ConfirmReviewMerge.AuthorityUnavailable.class, e -> PullRequestRestHandler.problem(HttpStatus.SERVICE_UNAVAILABLE,
                        "urn:magrathea-git:problem:merge-unavailable", "Merge unavailable", "The required authority is temporarily unavailable."))
                .onErrorResume(ExecuteValidatedPullRequestMergePort.Rejected.class, e -> PullRequestRestHandler.problem(HttpStatus.CONFLICT,
                        "urn:magrathea-git:problem:merge-changed", "Merge unavailable", "Refresh the review and inspect its current requirements."))
                .onErrorResume(ExecutePullRequestMergeUseCase.PublicationEvidenceUnavailable.class, e -> PullRequestRestHandler.problem(HttpStatus.SERVICE_UNAVAILABLE,
                        "urn:magrathea-git:problem:merge-recovery", "Merge recovery required", "The original Git publication could not be confirmed."))
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static ExecutePullRequestMergeCommand command(ServerRequest request, JsonNode body, String actor) {
        if (!request.queryParams().isEmpty() || !body.isObject() || body.size()!=5
                || !body.path("bindingRevision").isIntegralNumber() || !body.path("bindingRevision").canConvertToLong()
                || !body.path("source").isString() || !body.path("target").isString()
                || !body.path("semanticHash").isString() || !body.path("strategy").isString()) {
            throw new IllegalArgumentException("Invalid merge submission");
        }
        return new ExecutePullRequestMergeCommand(PullRequestRestHandler.repositoryId(request).toString(),
                PullRequestRestHandler.pullRequestId(request), actor, body.path("bindingRevision").asLong(),
                body.path("semanticHash").asString(), body.path("source").asString(), body.path("target").asString(),
                MergeStrategy.valueOf(body.path("strategy").asString()));
    }
}
