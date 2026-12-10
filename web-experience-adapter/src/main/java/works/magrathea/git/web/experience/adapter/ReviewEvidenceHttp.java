package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.ReviewMergeAssessment;

/** Translates review-evidence query coordinates and an explicitly selected approval pair. */
final class ReviewEvidenceHttp {
    static final String REL = "urn:magrathea-git:rel:review-evidence";
    static final String CHECKS_REL = "urn:magrathea-git:rel:review-checks";
    private final URI origin;
    private final ReviewEvidence evidence;

    ReviewEvidenceHttp(URI origin, ReviewEvidence evidence) { this.origin = origin; this.evidence = evidence; }

    String href(UUID repository, String review, ReviewEvidence.Cursor after) {
        return pageHref(repository, review, after, ReviewEvidence.Selection.ALL);
    }

    String checksHref(UUID repository, String review) {
        return pageHref(repository, review, null, ReviewEvidence.Selection.CHECKS);
    }

    private String pageHref(UUID repository, String review, ReviewEvidence.Cursor after, ReviewEvidence.Selection selection) {
        var uri = UriComponentsBuilder.fromUri(origin.resolve(PullRequestRestHandler.PULL_REQUESTS_TEMPLATE.formatted(repository)))
                .pathSegment("{review}", selection == ReviewEvidence.Selection.CHECKS ? "checks" : "evidence");
        if (after == null) return uri.encode().buildAndExpand(review).toUriString();
        return uri.queryParam("afterKind", "{kind}").queryParam("afterName", "{name}").encode()
                .buildAndExpand(review, after.kind().name(), after.name()).toUriString();
    }

    static Mono<ReviewEvidence.Scope> scope(ServerRequest request) {
        return PullRequestRestHandler.principalId(request).map(actor -> {
            var repository = PullRequestRestHandler.repositoryId(request);
            if (!repository.toString().equals(request.pathVariable("repositoryId"))) {
                throw new PullRequestReadService.NotFound();
            }
            return new ReviewEvidence.Scope(repository, PullRequestRestHandler.pullRequestId(request), actor);
        });
    }

    Mono<ServerResponse> read(ServerRequest request) {
        return read(request, ReviewEvidence.Selection.ALL);
    }

    Mono<ServerResponse> checks(ServerRequest request) {
        return read(request, ReviewEvidence.Selection.CHECKS);
    }

    private Mono<ServerResponse> read(ServerRequest request, ReviewEvidence.Selection selection) {
        return scope(request).flatMap(scope -> evidence.read(scope, cursor(request), selection)).map(page -> page(page, selection))
                .flatMap(PullRequestRestHandler::ok)
                .onErrorResume(ReviewEvidence.CheckCursorUnavailable.class, failure -> PullRequestRestHandler.problem(
                        HttpStatus.UNPROCESSABLE_ENTITY, "urn:magrathea-git:problem:review-check-page-unavailable",
                        "Check page unavailable", "The selected check page is no longer available."))
                .onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static ReviewEvidence.Cursor cursor(ServerRequest request) {
        var params = request.queryParams();
        if (params.isEmpty()) return null;
        if (params.size()!=2 || !params.containsKey("afterKind") || !params.containsKey("afterName")
                || params.get("afterKind").size()!=1 || params.get("afterName").size()!=1 || params.getFirst("afterKind")==null) {
            throw new IllegalArgumentException("Invalid evidence cursor");
        }
        return new ReviewEvidence.Cursor(ReviewEvidence.Kind.valueOf(params.getFirst("afterKind")), params.getFirst("afterName"));
    }

    Mono<ServerResponse> approve(ServerRequest request) { return approve(request, evidence::approve); }

    static Mono<ServerResponse> approve(ServerRequest request,
            BiFunction<ReviewEvidence.Scope, ReviewEvidence.Revision, Mono<ReviewEvidence.Approval>> submit) {
        return scope(request).flatMap(scope -> {
            if (!request.queryParams().isEmpty()) throw new IllegalArgumentException("Unexpected approval parameters");
            return request.bodyToMono(JsonNode.class).switchIfEmpty(Mono.error(new IllegalArgumentException("Missing revision")))
                    .flatMap(body -> {
                        if (!body.isObject() || body.size()!=2 || !body.path("source").isString() || !body.path("target").isString()) {
                            throw new IllegalArgumentException("Expected an observed source and target");
                        }
                        return submit.apply(scope, new ReviewEvidence.Revision(body.path("source").asText(),body.path("target").asText()));
                    });
        }).map(approval -> {
            var result = identity(approval.scope());
            result.put("revision",approval.revision());
            result.put("reviewer",approval.scope().actor());
            return result;
        }).flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static Map<String,Object> identity(ReviewEvidence.Scope scope) {
        var result = new LinkedHashMap<String,Object>();
        result.put("repositoryId", scope.repository().toString());
        result.put("pullRequestId", scope.review());
        return result;
    }

    private Map<String,Object> page(ReviewEvidence.Page page, ReviewEvidence.Selection selection) {
        var scope = page.scope();
        var result = identity(scope);
        result.put("current", page.current());
        result.put("reportableRequiredChecks", page.reportableRequiredChecks());
        result.put("items", page.items());
        result.put("requirements", page.requirements());
        if (page.after()!=null) result.put("after", page.after());
        var links = new LinkedHashMap<String,Object>();
        links.put("self", Map.of("href", pageHref(scope.repository(),scope.review(),page.after(),selection)));
        if (selection == ReviewEvidence.Selection.ALL) {
            result.put("viewerApprovedCurrentRevision", page.viewerApprovedCurrentRevision());
            var previousApproval = page.previousApproval();
            if (previousApproval != null) result.put("previousApproval", previousApproval);
            if (page.mergeAssessment() != null) result.put("mergeAssessment", mergeAssessment(page.mergeAssessment()));
            if (page.pending() != null) result.put("pendingMerge", page.pending());
            if (page.offersMerge() || page.pending() != null) links.put("urn:magrathea-git:rel:merge-pull-request", Map.of("href",
                    UriComponentsBuilder.fromUri(origin.resolve(PullRequestRestHandler.PULL_REQUESTS_TEMPLATE.formatted(scope.repository())))
                            .pathSegment("{review}", "merge").encode().buildAndExpand(scope.review()).toUriString()));
            if (page.mayApprove()) links.put("urn:magrathea-git:rel:approve-revision",
                    Map.of("href", href(scope.repository(),scope.review(),null)+"/approval"));
        }
        if (page.hasMore()) {
            var last = page.items().getLast();
            links.put("next", Map.of("href",pageHref(scope.repository(),scope.review(),new ReviewEvidence.Cursor(last.kind(),last.name()),selection)));
        }
        result.put("_links",links);
        return result;
    }

    private static Map<String, Object> mergeAssessment(ReviewMergeAssessment assessment) {
        var result = new LinkedHashMap<String, Object>();
        result.put("actorMayMerge", assessment.actorMayMerge());
        result.put("strategies", assessment.strategies());
        result.put("git", assessment.git());
        if (assessment.git() == ReviewMergeAssessment.Git.CONFLICT) {
            result.put("conflictPaths", assessment.feasibility().conflictPaths());
            result.put("conflictsTruncated", assessment.feasibility().conflictsTruncated());
        }
        return result;
    }
}
