package works.magrathea.git.web.experience.adapter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.Reviewers;

public final class ReviewersHttp {
    public static final String ROUTE = PullRequestRestHandler.PULL_REQUEST_ROUTE + "/reviewers";
    static final String REL = "urn:magrathea-git:rel:reviewers";
    private final Reviewers application;

    ReviewersHttp(Reviewers application) { this.application = application; }

    Mono<Boolean> available(ReviewEvidence.Scope operator) { return application.available(operator); }

    Mono<ServerResponse> read(ServerRequest request) {
        return ReviewEvidenceHttp.scope(request).flatMap(scope -> {
            var params = request.queryParams();
            if (params.values().stream().anyMatch(values -> values.size() != 1)) throw invalid();
            if (params.containsKey("subject") && Set.of("subject", "issuer").containsAll(params.keySet())) {
                return application.find(scope, params.getFirst("subject"), params.getFirst("issuer")).map(matches -> {
                    var body = identity(scope);
                    body.put("matches", matches.reviewers());
                    body.put("canNarrowByIssuer", matches.canNarrowByIssuer());
                    return body;
                });
            }
            if (!Set.of("after").containsAll(params.keySet())) throw invalid();
            UUID after = params.containsKey("after") ? id(params.getFirst("after")) : null;
            return application.page(scope, after).map(page -> {
                var body = identity(scope);
                body.put("reviewers", page.reviewers());
                if (page.next() != null) body.put("next", page.next());
                return body;
            });
        }).flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    Mono<ServerResponse> change(ServerRequest request) {
        return ReviewEvidenceHttp.scope(request).flatMap(scope -> {
            if (!request.queryParams().isEmpty()) throw invalid();
            return request.bodyToMono(JsonNode.class).switchIfEmpty(Mono.error(invalid())).flatMap(body -> {
                if (!body.isObject() || body.size() != 2 || !body.path("principal").isString() || !body.path("assigned").isBoolean()) throw invalid();
                var principal = id(body.get("principal").asString());
                return application.set(scope, principal, body.get("assigned").asBoolean()).map(assigned -> {
                    var receipt = identity(scope);
                    receipt.put("principal", principal);
                    receipt.put("assigned", assigned);
                    return receipt;
                });
            });
        }).flatMap(PullRequestRestHandler::ok).onErrorResume(PullRequestRestHandler::problemResponse);
    }

    private static UUID id(String value) {
        UUID result = UUID.fromString(value);
        if (!result.toString().equals(value)) throw invalid();
        return result;
    }

    private static IllegalArgumentException invalid() { return new IllegalArgumentException("Invalid reviewer request"); }

    private static Map<String, Object> identity(ReviewEvidence.Scope scope) {
        var body = new LinkedHashMap<String, Object>();
        body.put("repositoryId", scope.repository());
        body.put("pullRequestId", scope.review());
        return body;
    }
}
