package works.magrathea.git.web.experience.adapter;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import works.magrathea.git.git.repository.application.RepositoryPushActivity.Page;
import works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases;

public final class RepositoryPushActivityRestHandler {
    public static final String TEMPLATE = "/api/repositories/%s/activity";
    public static final String ROUTE = TEMPLATE.formatted("{repositoryId}");
    private final StableRepositoryBrowsingUseCases browsing;

    public RepositoryPushActivityRestHandler(StableRepositoryBrowsingUseCases browsing) {
        this.browsing = browsing;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().GET(ROUTE, request ->
                RepositoryBrowsingRestHandler.principalId(request)
                        .flatMap(principal -> browsing.pushActivity(principal, RepositoryBrowsingRestHandler.repositoryId(request), before(request)))
                        .flatMap(content -> ServerResponse.ok().cacheControl(CacheControl.noStore())
                                .contentType(MediaType.APPLICATION_JSON).bodyValue(representation(content.snapshot())))
                        .onErrorResume(RepositoryBrowsingRestHandler::problemResponse)).build();
    }

    private static Optional<UUID> before(ServerRequest request) {
        var parameters = request.queryParams();
        if (parameters.isEmpty()) return Optional.empty();
        var values = parameters.get("before");
        if (parameters.size() != 1 || values == null || values.size() != 1) {
            throw new IllegalArgumentException("Activity accepts one before cursor");
        }
        String raw = values.getFirst();
        UUID id = UUID.fromString(raw);
        if (!id.toString().equals(raw)) throw new IllegalArgumentException("Activity cursor must be a canonical UUID");
        return Optional.of(id);
    }

    private static Map<String, Object> representation(Page page) {
        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", page.repositoryId());
        result.put("status", page.status());
        page.before().ifPresent(before -> result.put("before", before));
        page.nextBefore().ifPresent(next -> result.put("nextBefore", next));
        result.put("entries", page.entries().stream().map(push -> Map.of(
                "id", push.id(), "ref", push.ref(), "kind", push.kind(), "oldObjectId", push.oldObjectId(),
                "newObjectId", push.newObjectId(), "recordedAt", push.recordedAt().toString())).toList());
        return result;
    }
}
