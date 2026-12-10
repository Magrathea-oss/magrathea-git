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
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mode;
import works.magrathea.git.git.repository.application.RepositoryBranchDeletion;
import works.magrathea.git.git.repository.application.RepositoryBranchDeletion.Selection;

public final class RepositoryBranchCreationRestHandler {
    public static final String ROUTE = RepositoryRefRestHandler.BRANCHES_ROUTE;
    static final String GOVERNED_SUFFIX = "/governed";
    public static final String GOVERNED_ROUTE = ROUTE + GOVERNED_SUFFIX;
    private final RepositoryBranchCreation creation;

    private static final Set<String> DELETE_PARAMETERS = Set.of("ref", "expectedObjectId", "defaultRef", "expectedDefaultObjectId");
    private final RepositoryBranchDeletion deletion;

    public RepositoryBranchCreationRestHandler(RepositoryBranchCreation creation, RepositoryBranchDeletion deletion) {
        this.creation = creation;
        this.deletion = deletion;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .POST(ROUTE, request -> create(request, Mode.VANILLA))
                .DELETE(ROUTE, request -> delete(request, Mode.VANILLA))
                .POST(GOVERNED_ROUTE, request -> create(request, Mode.GOVERNED))
                .DELETE(GOVERNED_ROUTE, request -> delete(request, Mode.GOVERNED))
                .build();
    }

    private Mono<ServerResponse> create(ServerRequest request, Mode mode) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> request.bodyToMono(JsonNode.class)
                        .switchIfEmpty(Mono.error(new RepositoryBranchCreation.InvalidSelection()))
                        .flatMap(body -> {
                            if (!request.queryParams().isEmpty() || !body.isObject() || body.size() != 2
                                    || !body.path("name").isTextual() || !body.path("startPoint").isTextual()) {
                                return Mono.error(new RepositoryBranchCreation.InvalidSelection());
                            }
                            return creation.create(principal, RepositoryBrowsingRestHandler.repositoryId(request), mode,
                                    body.path("name").asText(), body.path("startPoint").asText());
                        }))
                .flatMap(receipt -> ServerResponse.status(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                        .cacheControl(CacheControl.noStore()).bodyValue(receipt))
                .onErrorResume(failure -> failure(failure, false));
    }

    private Mono<ServerResponse> delete(ServerRequest request, Mode mode) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> {
                    var query = request.queryParams();
                    if (!query.keySet().equals(DELETE_PARAMETERS) || query.values().stream().anyMatch(values -> values.size() != 1)) {
                        return Mono.error(new RepositoryBranchCreation.InvalidSelection());
                    }
                    return deletion.delete(principal, RepositoryBrowsingRestHandler.repositoryId(request), mode,
                            new Selection(query.getFirst("ref"), query.getFirst("expectedObjectId"),
                                    query.getFirst("defaultRef"), query.getFirst("expectedDefaultObjectId")));
                })
                .flatMap(receipt -> ServerResponse.ok().contentType(MediaType.APPLICATION_JSON)
                        .cacheControl(CacheControl.noStore()).bodyValue(receipt))
                .onErrorResume(failure -> failure(failure, true));
    }

    private static Mono<ServerResponse> failure(Throwable failure, boolean deleting) {
        if (failure instanceof RepositoryBranchCreation.InvalidSelection || failure instanceof ServerWebInputException) {
            return problem(HttpStatus.BAD_REQUEST, "invalid-branch-selection", deleting ? "Choose an exact branch and the confirmed default." : "Choose a Git branch name and an exact start point.");
        }
        return switch (failure) {
            case RepositoryBranchCreation.NotFound missing ->
                    problem(HttpStatus.NOT_FOUND, "resource-not-found", "The repository is unavailable.");
            case RepositoryBranchCreation.Denied denied ->
                    problem(HttpStatus.FORBIDDEN, "forbidden", deleting ? "Current repository access does not permit branch deletion." : "Current repository access does not permit branch creation.");
            case RepositoryBranchCreation.Conflict conflict ->
                    problem(HttpStatus.CONFLICT, "branch-conflict", deleting ? "The branch or its default changed, or Git could not reserve the refs."
                            : "The ref name is already in use or changed during creation.");
            case RepositoryBranchCreation.StartUnavailable unavailable ->
                    problem(HttpStatus.UNPROCESSABLE_ENTITY, "branch-start-unavailable", "The start point could not resolve to a commit.");
            case RepositoryBranchDeletion.NotIntegrated unproven ->
                    problem(HttpStatus.UNPROCESSABLE_ENTITY, "branch-integration-unproven", "Git could not prove integration into the current default.");
            case RepositoryBranchCreation.StorageUnavailable unavailable ->
                    problem(HttpStatus.SERVICE_UNAVAILABLE, "storage-unavailable", "Check Branches before retrying the command.");
            default -> RepositoryBrowsingRestHandler.problemResponse(failure);
        };
    }

    private static Mono<ServerResponse> problem(HttpStatus status, String type, String title) {
        return ServerResponse.status(status).cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyValue(Map.of("type", "urn:magrathea-git:problem:" + type, "title", title, "status", status.value()));
    }
}
