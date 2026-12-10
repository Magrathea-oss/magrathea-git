package works.magrathea.git.web.experience.adapter;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Set;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.BodyExtractors;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.InvalidSelection;
import works.magrathea.git.git.repository.application.RepositoryBranchCreation.Mode;
import works.magrathea.git.git.repository.application.RepositoryFileEdit;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.Placement;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.UploadTooLarge;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.UploadEntry;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.UploadedFile;
import works.magrathea.git.git.repository.application.RepositoryFileEdit.UploadedFiles;

public final class RepositoryFileUploadRestHandler {
    public static final String UPLOAD_ROUTE = "/api/repositories/{repositoryId}/file-upload";
    public static final String BATCH_UPLOAD_ROUTE = "/api/repositories/{repositoryId}/files-upload";
    public static final String REPLACE_ROUTE = "/api/repositories/{repositoryId}/file-replace";
    public static final String INITIAL_ROUTE = "/api/repositories/{repositoryId}/first-file-upload";
    public static final String GOVERNED_UPLOAD_ROUTE = UPLOAD_ROUTE + "/governed";
    public static final String GOVERNED_BATCH_UPLOAD_ROUTE = BATCH_UPLOAD_ROUTE + "/governed";
    public static final String GOVERNED_REPLACE_ROUTE = REPLACE_ROUTE + "/governed";
    static final String UPLOAD_TEMPLATE = "/api/repositories/%s/file-upload";
    static final String BATCH_UPLOAD_TEMPLATE = "/api/repositories/%s/files-upload";
    static final String REPLACE_TEMPLATE = "/api/repositories/%s/file-replace";
    static final String INITIAL_TEMPLATE = "/api/repositories/%s/first-file-upload";
    static final String UPLOAD_REL = "urn:magrathea-git:rel:upload-file";
    static final String BATCH_UPLOAD_REL = "urn:magrathea-git:rel:upload-files";
    static final String REPLACE_REL = "urn:magrathea-git:rel:replace-file";
    private static final int MAX_BASE64_LENGTH = 4 * ((RepositoryFileEdit.MAX_UPLOAD_BYTES + 2) / 3);
    private static final int MAX_BODY_BYTES = MAX_BASE64_LENGTH + 32 * 1024;
    private static final int MAX_BATCH_BODY_BYTES = MAX_BASE64_LENGTH + 160 * 1024;
    private static final Set<String> INITIAL = Set.of("branch", "path", "message", "contentBase64");
    private static final Set<String> EXISTING = Set.of("branch", "commitId", "path", "message", "contentBase64");
    private static final Set<String> BATCH_TEXT_FIELDS = Set.of("branch", "commitId", "directory", "message");
    private static final JsonMapper JSON = JsonMapper.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private final RepositoryFileEdit files;

    public RepositoryFileUploadRestHandler(RepositoryFileEdit files) {
        this.files = files;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route()
                .POST(UPLOAD_ROUTE, request -> change(request, Mode.VANILLA, Placement.NEW))
                .POST(BATCH_UPLOAD_ROUTE, request -> uploadFiles(request, Mode.VANILLA))
                .PUT(REPLACE_ROUTE, request -> change(request, Mode.VANILLA, Placement.REPLACE))
                .POST(INITIAL_ROUTE, this::initialize)
                .POST(GOVERNED_UPLOAD_ROUTE, request -> change(request, Mode.GOVERNED, Placement.NEW))
                .POST(GOVERNED_BATCH_UPLOAD_ROUTE, request -> uploadFiles(request, Mode.GOVERNED))
                .PUT(GOVERNED_REPLACE_ROUTE, request -> change(request, Mode.GOVERNED, Placement.REPLACE))
                .build();
    }

    private Mono<ServerResponse> initialize(ServerRequest request) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> command(request, INITIAL, false).flatMap(body -> files.initializeUpload(principal,
                        RepositoryBrowsingRestHandler.repositoryId(request), uploadedFile(body))))
                .flatMap(RepositoryFileEditRestHandler::created)
                .onErrorResume(RepositoryFileUploadRestHandler::failure);
    }

    private Mono<ServerResponse> change(ServerRequest request, Mode mode, Placement placement) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> command(request, EXISTING, true).flatMap(body -> files.upload(principal,
                        RepositoryBrowsingRestHandler.repositoryId(request), mode, placement, body.path("commitId").asText(),
                        uploadedFile(body), RepositoryFileEditRestHandler.destination(body))))
                .flatMap(RepositoryFileEditRestHandler::created)
                .onErrorResume(RepositoryFileUploadRestHandler::failure);
    }

    private static Mono<JsonNode> command(ServerRequest request, Set<String> fields, boolean branchChoices) {
        return readCommand(request, MAX_BODY_BYTES)
                .filter(body -> RepositoryFileEditRestHandler.matches(body, fields, branchChoices))
                .switchIfEmpty(Mono.error(new InvalidSelection()));
    }

    private Mono<ServerResponse> uploadFiles(ServerRequest request, Mode mode) {
        return RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> readCommand(request, MAX_BATCH_BODY_BYTES)
                        .filter(RepositoryFileUploadRestHandler::matchesBatch)
                        .switchIfEmpty(Mono.error(new InvalidSelection()))
                        .flatMap(body -> files.uploadFiles(principal, RepositoryBrowsingRestHandler.repositoryId(request),
                                mode, uploadedFiles(body), RepositoryFileEditRestHandler.destination(body))))
                .flatMap(RepositoryFileEditRestHandler::created)
                .onErrorResume(failure -> failure(failure, "The upload exceeds the 1 MiB combined file limit."));
    }

    private static boolean matchesBatch(JsonNode body) {
        int required = BATCH_TEXT_FIELDS.size() + 1;
        return body.isObject() && BATCH_TEXT_FIELDS.stream().allMatch(field -> body.path(field).isTextual())
                && body.path("files").isArray()
                && (body.size() == required || RepositoryFileEditRestHandler.hasOptionalDestination(body, required));
    }

    private static Mono<JsonNode> readCommand(ServerRequest request, int maxBytes) {
        if (!request.queryParams().isEmpty() || request.headers().contentType()
                .filter(MediaType.APPLICATION_JSON::isCompatibleWith).isEmpty()) return Mono.error(new InvalidSelection());
        if (request.headers().contentLength().orElse(0) > maxBytes) return Mono.error(new UploadTooLarge());
        return DataBufferUtils.join(request.body(BodyExtractors.toDataBuffers()), maxBytes)
                .map(RepositoryFileUploadRestHandler::read);
    }

    private static JsonNode read(DataBuffer buffer) {
        try {
            byte[] bytes = new byte[buffer.readableByteCount()];
            buffer.read(bytes);
            JsonNode body = JSON.readTree(bytes);
            if (body == null) throw new InvalidSelection();
            return body;
        } catch (JacksonException failure) {
            throw new InvalidSelection();
        } finally {
            DataBufferUtils.release(buffer);
        }
    }

    private static UploadedFile uploadedFile(JsonNode body) {
        return new UploadedFile(body.path("branch").asText(), body.path("path").asText(),
                decode(body.path("contentBase64").asText()), body.path("message").asText());
    }

    private static UploadedFiles uploadedFiles(JsonNode body) {
        var files = body.path("files");
        if (files.size() < 2 || files.size() > RepositoryFileEdit.MAX_BATCH_FILES) throw new InvalidSelection();
        var entries = new ArrayList<UploadEntry>(files.size());
        for (var file : files) {
            if (!RepositoryFileEditRestHandler.matches(file, Set.of("path", "contentBase64"), false)) throw new InvalidSelection();
            entries.add(new UploadEntry(file.path("path").asText(), decode(file.path("contentBase64").asText())));
        }
        return new UploadedFiles(body.path("branch").asText(), body.path("commitId").asText(), body.path("directory").asText(),
                entries, body.path("message").asText());
    }

    private static byte[] decode(String encoded) {
        if (encoded.length() > MAX_BASE64_LENGTH) throw new UploadTooLarge();
        try {
            return Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException invalid) {
            throw new InvalidSelection();
        }
    }

    private static Mono<ServerResponse> failure(Throwable failure) {
        return failure(failure, "The upload exceeds the 1 MiB file limit.");
    }

    private static Mono<ServerResponse> failure(Throwable failure, String limitMessage) {
        if (failure instanceof UploadTooLarge || failure instanceof DataBufferLimitException) {
            return RepositoryFileEditRestHandler.problem(HttpStatus.PAYLOAD_TOO_LARGE, "file-upload-too-large",
                    limitMessage);
        }
        return RepositoryFileEditRestHandler.failure(failure);
    }
}
