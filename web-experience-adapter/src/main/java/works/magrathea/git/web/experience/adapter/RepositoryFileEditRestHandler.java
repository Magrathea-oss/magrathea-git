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
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.DefaultDestination;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Destination;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.ExistingDestination;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.InitialFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.MoveFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.CopyFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.NewDestination;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Operation;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Selection;

public final class RepositoryFileEditRestHandler {
    public static final String ROUTE = "/api/repositories/{repositoryId}/file-edit";
    public static final String INITIALIZE_ROUTE = "/api/repositories/{repositoryId}/first-file";
    static final String INITIALIZE_TEMPLATE = "/api/repositories/%s/first-file";
    public static final String CREATE_ROUTE = "/api/repositories/{repositoryId}/file-create";
    public static final String DELETE_ROUTE = "/api/repositories/{repositoryId}/file-delete";
    public static final String MOVE_ROUTE = "/api/repositories/{repositoryId}/file-move";
    public static final String COPY_ROUTE = "/api/repositories/{repositoryId}/file-copy";
    public static final String GOVERNED_EDIT_ROUTE = ROUTE + "/governed";
    public static final String GOVERNED_CREATE_ROUTE = CREATE_ROUTE + "/governed";
    public static final String GOVERNED_MOVE_ROUTE = MOVE_ROUTE + "/governed";
    public static final String GOVERNED_COPY_ROUTE = COPY_ROUTE + "/governed";
    public static final String GOVERNED_DELETE_ROUTE = DELETE_ROUTE + "/governed";
    static final String CREATE_TEMPLATE = "/api/repositories/%s/file-create";
    static final String MOVE_TEMPLATE = "/api/repositories/%s/file-move";
    static final String MOVE_RELATION = "urn:magrathea-git:rel:move-file";
    static final String COPY_TEMPLATE = "/api/repositories/%s/file-copy";
    static final String COPY_RELATION = "urn:magrathea-git:rel:copy-file";
    static final String DELETE_TEMPLATE = "/api/repositories/%s/file-delete";
    static final String CREATE_RELATION = "urn:magrathea-git:rel:create-file";
    static final String DELETE_RELATION = "urn:magrathea-git:rel:delete-file";
    static final String TEMPLATE = "/api/repositories/%s/file-edit";
    static final String RELATION = "urn:magrathea-git:rel:edit-file";
    private static final Set<String> INITIAL_FIELDS = Set.of("branch", "path", "content", "message");
    private static final Set<String> DELETE_FIELDS = Set.of("branch", "commitId", "path", "message");
    private static final Set<String> PATH_CHANGE_FIELDS = Set.of("branch", "commitId", "path", "targetPath", "message");
    private static final Set<String> WRITE_FIELDS = Set.of("branch", "commitId", "path", "content", "message");
    private final RepositoryFileEdit fileEdit;

    public RepositoryFileEditRestHandler(RepositoryFileEdit fileEdit) {
        this.fileEdit = fileEdit;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .PUT(ROUTE, request -> change(request, Mode.VANILLA, Operation.EDIT))
                .POST(INITIALIZE_ROUTE, this::initialize)
                .POST(CREATE_ROUTE, request -> change(request, Mode.VANILLA, Operation.CREATE))
                .POST(MOVE_ROUTE, request -> move(request, Mode.VANILLA))
                .POST(COPY_ROUTE, request -> copy(request, Mode.VANILLA))
                .DELETE(DELETE_ROUTE, request -> change(request, Mode.VANILLA, Operation.DELETE))
                .PUT(GOVERNED_EDIT_ROUTE, request -> change(request, Mode.GOVERNED, Operation.EDIT))
                .POST(GOVERNED_CREATE_ROUTE, request -> change(request, Mode.GOVERNED, Operation.CREATE))
                .POST(GOVERNED_MOVE_ROUTE, request -> move(request, Mode.GOVERNED))
                .POST(GOVERNED_COPY_ROUTE, request -> copy(request, Mode.GOVERNED))
                .DELETE(GOVERNED_DELETE_ROUTE, request -> change(request, Mode.GOVERNED, Operation.DELETE))
                .build();
    }

    private Mono<ServerResponse> initialize(ServerRequest request) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> command(request, INITIAL_FIELDS, false)
                        .flatMap(body -> fileEdit.initialize(principal, RepositoryBrowsingRestHandler.repositoryId(request),
                                new InitialFile(body.path("branch").asText(), body.path("path").asText(),
                                        body.path("content").asText(), body.path("message").asText()))))
                .flatMap(RepositoryFileEditRestHandler::created)
                .onErrorResume(RepositoryFileEditRestHandler::failure);
    }

    private Mono<ServerResponse> change(ServerRequest request, Mode mode, Operation operation) {
        var fields = operation == Operation.DELETE ? DELETE_FIELDS : WRITE_FIELDS;
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> command(request, fields, true)
                        .flatMap(body -> fileEdit.change(principal, RepositoryBrowsingRestHandler.repositoryId(request), mode, operation,
                                new Selection(body.path("branch").asText(), body.path("commitId").asText(),
                                        body.path("path").asText(),
                                        operation == Operation.DELETE ? null : body.path("content").asText(),
                                        body.path("message").asText()), destination(body))))
                .flatMap(RepositoryFileEditRestHandler::created)
                .onErrorResume(RepositoryFileEditRestHandler::failure);
    }

    private Mono<ServerResponse> move(ServerRequest request, Mode mode) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> command(request, PATH_CHANGE_FIELDS, true)
                        .flatMap(body -> fileEdit.move(principal, RepositoryBrowsingRestHandler.repositoryId(request), mode,
                                new MoveFile(body.path("branch").asText(), body.path("commitId").asText(),
                                        body.path("path").asText(), body.path("targetPath").asText(),
                                        body.path("message").asText()), destination(body))))
                .flatMap(RepositoryFileEditRestHandler::created)
                .onErrorResume(RepositoryFileEditRestHandler::failure);
    }

    private Mono<ServerResponse> copy(ServerRequest request, Mode mode) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> command(request, PATH_CHANGE_FIELDS, true)
                        .flatMap(body -> fileEdit.copy(principal, RepositoryBrowsingRestHandler.repositoryId(request), mode,
                                new CopyFile(body.path("branch").asText(), body.path("commitId").asText(),
                                        body.path("path").asText(), body.path("targetPath").asText(),
                                        body.path("message").asText()), destination(body))))
                .flatMap(RepositoryFileEditRestHandler::created)
                .onErrorResume(RepositoryFileEditRestHandler::failure);
    }

    private static Mono<JsonNode> command(ServerRequest request, Set<String> fields, boolean branchChoices) {
        return request.bodyToMono(JsonNode.class)
                .filter(body -> request.queryParams().isEmpty() && matches(body, fields, branchChoices))
                .switchIfEmpty(Mono.error(new RepositoryBranchCreation.InvalidSelection()));
    }

    static boolean matches(JsonNode body, Set<String> fields, boolean branchChoices) {
        if (!body.isObject() || fields.stream().anyMatch(field -> !body.path(field).isTextual())) return false;
        return body.size() == fields.size() || (branchChoices && hasOptionalDestination(body, fields.size()));
    }

    static boolean hasOptionalDestination(JsonNode body, int requiredFields) {
        return body.size() == requiredFields + 1
                && (body.path("targetBranch").isTextual() || body.path("newBranch").isTextual());
    }

    static Destination destination(JsonNode body) {
        if (body.has("targetBranch")) return new ExistingDestination(body.path("targetBranch").asText());
        if (body.has("newBranch")) return new NewDestination(body.path("newBranch").asText());
        return DefaultDestination.INSTANCE;
    }

    static Mono<ServerResponse> created(Object receipt) {
        return ServerResponse.status(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                .cacheControl(CacheControl.noStore()).bodyValue(receipt);
    }

    static Mono<ServerResponse> failure(Throwable failure) {
        return switch (failure) {
            case RepositoryBranchCreation.InvalidSelection ignored -> badSelection();
            case ServerWebInputException ignored -> badSelection();
            case RepositoryBranchCreation.NotFound ignored ->
                    problem(HttpStatus.NOT_FOUND, "resource-not-found", "The repository is unavailable.");
            case RepositoryBranchCreation.Denied ignored ->
                    problem(HttpStatus.FORBIDDEN, "forbidden", "Current repository access does not permit this file change.");
            case RepositoryBranchCreation.Conflict ignored ->
                    problem(HttpStatus.CONFLICT, "file-edit-conflict", "The default branch changed.");
            case RepositoryFileEdit.BranchChanged ignored ->
                    problem(HttpStatus.CONFLICT, "file-branch-changed", "The selected branch changed.");
            case RepositoryFileEdit.BranchOccupied ignored ->
                    problem(HttpStatus.CONFLICT, "file-branch-occupied", "The new branch name is already in use.");
            case RepositoryFileEdit.PathOccupied ignored ->
                    problem(HttpStatus.CONFLICT, "file-path-occupied", "A file or directory already occupies the selected path.");
            case RepositoryFileEdit.NoChanges ignored ->
                    problem(HttpStatus.CONFLICT, "file-edit-no-changes", "The file content has not changed.");
            case RepositoryFileEdit.Uneditable ignored ->
                    problem(HttpStatus.UNPROCESSABLE_ENTITY, "uneditable-file", "The selected path cannot be changed in the browser.");
            case RepositoryBranchCreation.StorageUnavailable ignored ->
                    problem(HttpStatus.SERVICE_UNAVAILABLE, "storage-unavailable", "Check the current branch before retrying.");
            default -> RepositoryBrowsingRestHandler.problemResponse(failure);
        };
    }

    private static Mono<ServerResponse> badSelection() {
        return problem(HttpStatus.BAD_REQUEST, "invalid-file-edit", "Provide a valid path, an exact branch selection, and a commit message.");
    }

    static Mono<ServerResponse> problem(HttpStatus status, String type, String title) {
        return ServerResponse.status(status).cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyValue(Map.of("type", "urn:magrathea-git:problem:" + type, "title", title, "status", status.value()));
    }
}
