package works.magrathea.git.web.experience.adapter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit.Evidence;
import works.magrathea.git.git.repository.application.ReadRepositoryTagAudit.Page;
import works.magrathea.git.git.repository.application.RepositoryTagAudit.Outcome;
import works.magrathea.git.git.repository.application.RepositoryTagMutations;

public final class RepositoryTagAuditRestHandler {
    static final String TEMPLATE = RepositoryRefRestHandler.TAGS_TEMPLATE + "/audit";
    public static final String ROUTE = TEMPLATE.formatted("{repositoryId}");
    public static final String GOVERNED_ROUTE = RepositoryTagMutationRestHandler.GOVERNED_ROUTE + "/audit";
    private final ReadRepositoryTagAudit audit;
    private final String path;

    public RepositoryTagAuditRestHandler(ReadRepositoryTagAudit audit) { this(audit, false); }

    public RepositoryTagAuditRestHandler(ReadRepositoryTagAudit audit, boolean governed) {
        this.audit = audit;
        this.path = governed ? GOVERNED_ROUTE : ROUTE;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().GET(path, request -> RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> audit.read(principal, RepositoryBrowsingRestHandler.repositoryId(request), before(request)))
                .flatMap(page -> ServerResponse.ok().contentType(MediaType.APPLICATION_JSON)
                        .cacheControl(CacheControl.noStore()).bodyValue(representation(page)))
                .onErrorResume(RepositoryTagAuditRestHandler::failure)).build();
    }

    private static Optional<UUID> before(ServerRequest request) {
        var parameters = request.queryParams();
        if (parameters.isEmpty()) return Optional.empty();
        var values = parameters.get("before");
        if (parameters.size() != 1 || values == null || values.size() != 1) {
            throw new IllegalArgumentException("Tag audit accepts one before cursor");
        }
        String raw = values.getFirst();
        UUID id = UUID.fromString(raw);
        if (!id.toString().equals(raw)) throw new IllegalArgumentException("Tag audit cursor must be a canonical UUID");
        return Optional.of(id);
    }

    private static Map<String, Object> representation(Page page) {
        var body = new LinkedHashMap<String, Object>();
        body.put("repositoryId", page.repositoryId());
        page.before().ifPresent(before -> body.put("before", before));
        page.nextBefore().ifPresent(next -> body.put("nextBefore", next));
        body.put("entries", page.entries().stream().map(RepositoryTagAuditRestHandler::entry).toList());
        return body;
    }

    private static Map<String, Object> entry(Evidence evidence) {
        var attempt = evidence.attempt();
        var row = new LinkedHashMap<String, Object>();
        row.put("id", attempt.id());
        row.put("principalId", attempt.principalId());
        row.put("operation", attempt.operation());
        row.put("ref", attempt.exactRef());
        row.put("expectedObjectId", attempt.expectedObjectId());
        row.put("replacementObjectId", attempt.replacementObjectId());
        row.put("requestedAt", attempt.requestedAt().toString());
        row.put("status", "PENDING");
        evidence.observation().ifPresent(observation -> {
            boolean applied = observation.outcome() == Outcome.APPLIED;
            row.put("status", applied ? "APPLIED" : "REJECTED");
            row.put("finishedAt", observation.observedAt().toString());
            if (!applied) row.put("rejection", observation.outcome());
        });
        return row;
    }

    private static Mono<ServerResponse> failure(Throwable failure) {
        if (failure instanceof RepositoryTagMutations.NotFound || failure instanceof RepositoryTagMutations.Denied
                || failure instanceof ReadRepositoryTagAudit.CursorUnavailable) {
            return problem(HttpStatus.NOT_FOUND, "resource-not-found", "Tag audit evidence is unavailable.");
        }
        return switch (failure) {
            case RepositoryTagMutations.StorageUnavailable unavailable ->
                    problem(HttpStatus.SERVICE_UNAVAILABLE, "storage-unavailable", "Tag audit storage is temporarily unavailable.");
            case IllegalArgumentException invalid ->
                    problem(HttpStatus.BAD_REQUEST, "invalid-audit-cursor", "Choose a valid tag audit cursor.");
            default -> RepositoryBrowsingRestHandler.problemResponse(failure);
        };
    }

    private static Mono<ServerResponse> problem(HttpStatus status, String type, String title) {
        return ServerResponse.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .cacheControl(CacheControl.noStore())
                .bodyValue(Map.of("type", "urn:magrathea-git:problem:" + type, "title", title, "status", status.value()));
    }
}
