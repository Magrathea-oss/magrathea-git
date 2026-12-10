package works.magrathea.git.web.experience.adapter;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
import works.magrathea.git.git.repository.application.RepositoryTagMutations;

public final class RepositoryTagMutationRestHandler {
    public static final String ROUTE = RepositoryRefRestHandler.TAGS_ROUTE;

    public static final String GOVERNED_ROUTE = ROUTE + "/governed";

    private final RepositoryTagMutations tags;
    private final String path;

    public RepositoryTagMutationRestHandler(RepositoryTagMutations tags) { this(tags, false); }

    public RepositoryTagMutationRestHandler(RepositoryTagMutations tags, boolean governed) {
        this.tags = tags;
        this.path = governed ? GOVERNED_ROUTE : ROUTE;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().POST(path, this::create).DELETE(path, this::delete).build();
    }

    private Mono<ServerResponse> create(ServerRequest request) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> request.bodyToMono(JsonNode.class)
                        .switchIfEmpty(Mono.error(new RepositoryTagMutations.InvalidSelection()))
                        .flatMap(body -> request.queryParams().isEmpty()
                                ? createTag(principal, RepositoryBrowsingRestHandler.repositoryId(request), body)
                                : Mono.error(new RepositoryTagMutations.InvalidSelection())))
                .flatMap(receipt -> ServerResponse.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                        .contentType(MediaType.APPLICATION_JSON).bodyValue(receipt))
                .onErrorResume(failure -> problem(failure, false));
    }

    private Mono<Map<String, Object>> createTag(String principal, UUID repository, JsonNode body) {
        if (!body.isObject() || !body.path("name").isTextual() || !body.path("commitId").isTextual()) {
            return Mono.error(new RepositoryTagMutations.InvalidSelection());
        }
        String name = body.path("name").asText();
        String commit = body.path("commitId").asText();
        if (body.size() == 2) {
            return tags.createLightweight(principal, repository, name, commit).map(receipt -> Map.of(
                    "repositoryId", receipt.repositoryId(), "ref", receipt.ref(), "commitId", receipt.commitId()));
        }
        if (body.size() == 3 && body.path("message").isTextual()) {
            return tags.createAnnotated(principal, repository, name, commit, body.path("message").asText()).map(receipt -> Map.of(
                    "repositoryId", receipt.repositoryId(), "ref", receipt.ref(), "commitId", receipt.commitId(),
                    "tagObjectId", receipt.tagObjectId()));
        }
        return Mono.error(new RepositoryTagMutations.InvalidSelection());
    }

    private Mono<ServerResponse> delete(ServerRequest request) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> {
                    var parameters = request.queryParams();
                    if (!parameters.keySet().equals(Set.of("ref", "expectedObjectId"))
                            || parameters.get("ref").size() != 1 || parameters.get("expectedObjectId").size() != 1) {
                        return Mono.error(new RepositoryTagMutations.InvalidSelection());
                    }
                    return tags.delete(principal, RepositoryBrowsingRestHandler.repositoryId(request),
                            parameters.getFirst("ref"), parameters.getFirst("expectedObjectId"));
                })
                .flatMap(receipt -> ServerResponse.ok().cacheControl(CacheControl.noStore())
                        .contentType(MediaType.APPLICATION_JSON).bodyValue(Map.of(
                                "repositoryId", receipt.repositoryId(), "ref", receipt.ref(), "deletedObjectId", receipt.deletedObjectId())))
                .onErrorResume(failure -> problem(failure, true));
    }

    private static Mono<ServerResponse> problem(Throwable failure, boolean deleting) {
        return switch (failure) {
            case RepositoryTagMutations.InvalidSelection invalid ->
                    problem(HttpStatus.BAD_REQUEST, "invalid-tag-selection", deleting ? "Select an exact tag ref and its direct object ID."
                            : "Choose a valid Git tag name and a full commit ID.");
            case RepositoryTagMutations.InvalidAnnotation invalid ->
                    problem(HttpStatus.BAD_REQUEST, "invalid-annotation",
                            "Enter a Git annotation of up to " + RepositoryTagMutations.MAX_ANNOTATION_BYTES
                                    + " UTF-8 bytes without a signature.");
            case RepositoryTagMutations.NotFound missing ->
                    problem(HttpStatus.NOT_FOUND, "resource-not-found", "The repository is unavailable.");
            case RepositoryTagMutations.Denied denied ->
                    problem(HttpStatus.FORBIDDEN, "forbidden", deleting ? "Current repository access does not permit tag deletion."
                            : "Current repository access does not permit tag creation.");
            case RepositoryTagMutations.Conflict conflict ->
                    problem(HttpStatus.CONFLICT, "tag-conflict", deleting ? "The tag changed or is already absent."
                            : "The ref name is already in use or changed during creation.");
            case RepositoryTagMutations.CommitUnavailable unavailable ->
                    problem(HttpStatus.UNPROCESSABLE_ENTITY, "tag-target-unavailable", "The selected object is not an available commit.");
            case RepositoryTagMutations.StorageUnavailable unavailable ->
                    problem(HttpStatus.SERVICE_UNAVAILABLE, "storage-unavailable", "Check Tags before retrying the command.");
            case ServerWebInputException invalid ->
                    problem(HttpStatus.BAD_REQUEST, "invalid-tag-selection", deleting ? "Select an exact tag ref and its direct object ID."
                            : "Choose a valid Git tag name and a full commit ID.");
            default -> RepositoryBrowsingRestHandler.problemResponse(failure);
        };
    }

    private static Mono<ServerResponse> problem(HttpStatus status, String type, String title) {
        return ServerResponse.status(status).cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyValue(Map.of("type", "urn:magrathea-git:problem:" + type, "title", title, "status", status.value()));
    }
}
