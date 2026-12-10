package works.magrathea.git.web.experience.adapter;

import java.util.Map;
import java.util.Set;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation;
import works.magrathea.git.git.repository.application.RepositoryDefaultBranch;
import works.magrathea.git.git.repository.application.RepositoryDefaultBranch.Selection;

public final class RepositoryDefaultBranchRestHandler {
    public static final String ROUTE = "/api/repositories/{repositoryId}/settings/default-branch";
    static final String TEMPLATE = "/api/repositories/%s/settings/default-branch";
    private static final Set<String> FIELDS = Set.of("currentRef", "currentObjectId", "targetRef", "targetObjectId");
    private final RepositoryDefaultBranch defaultBranch;

    public RepositoryDefaultBranchRestHandler(RepositoryDefaultBranch defaultBranch) {
        this.defaultBranch = defaultBranch;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().PUT(ROUTE, this::change).build();
    }

    private Mono<ServerResponse> change(ServerRequest request) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> request.bodyToMono(JsonNode.class)
                        .switchIfEmpty(Mono.error(new RepositoryBranchCreation.InvalidSelection()))
                        .flatMap(body -> {
                            if (!request.queryParams().isEmpty() || !body.isObject() || body.size() != FIELDS.size()
                                    || !body.path("currentRef").isTextual() || !body.path("targetRef").isTextual()
                                    || !objectIdField(body.path("currentObjectId")) || !objectIdField(body.path("targetObjectId"))) {
                                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
                            }
                            return defaultBranch.change(principal, RepositoryBrowsingRestHandler.repositoryId(request),
                                    new Selection(body.path("currentRef").asText(), body.path("currentObjectId").asText(null),
                                            body.path("targetRef").asText(), body.path("targetObjectId").asText(null)));
                        }))
                .flatMap(receipt -> ServerResponse.ok().contentType(MediaType.APPLICATION_JSON)
                        .cacheControl(CacheControl.noStore()).bodyValue(receipt))
                .onErrorResume(RepositoryDefaultBranchRestHandler::failure);
    }

    private static boolean objectIdField(JsonNode field) {
        return field.isTextual() || field.isNull();
    }

    private static Mono<ServerResponse> failure(Throwable failure) {
        return switch (failure) {
            case RepositoryBranchCreation.InvalidSelection invalid -> badSelection();
            case ServerWebInputException malformed -> badSelection();
            case RepositoryBranchCreation.NotFound missing ->
                    problem(HttpStatus.NOT_FOUND, "resource-not-found", "The repository is unavailable.");
            case RepositoryBranchCreation.Denied denied ->
                    problem(HttpStatus.FORBIDDEN, "forbidden", "Current repository access does not permit changing the default branch.");
            case RepositoryBranchCreation.Conflict stale ->
                    problem(HttpStatus.CONFLICT, "default-branch-conflict", "The branch selection changed or Git could not reserve it.");
            case RepositoryBranchCreation.StorageUnavailable unavailable ->
                    problem(HttpStatus.SERVICE_UNAVAILABLE, "storage-unavailable", "Check the current default branch before retrying.");
            default -> RepositoryBrowsingRestHandler.problemResponse(failure);
        };
    }

    private static Mono<ServerResponse> badSelection() {
        return problem(HttpStatus.BAD_REQUEST, "invalid-branch-selection", "Choose a different exact local branch.");
    }

    private static Mono<ServerResponse> problem(HttpStatus status, String type, String title) {
        return ServerResponse.status(status).cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyValue(Map.of("type", "urn:magrathea-git:problem:" + type, "title", title, "status", status.value()));
    }
}
