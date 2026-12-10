package works.magrathea.git.web.experience.adapter;

import java.util.Set;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import works.magrathea.git.analytics.application.RepositoryCommitAuthorAnalytics;

public final class RepositoryCommitAuthorsRestHandler {
    public static final String TEMPLATE = "/api/repositories/%s/commit-authors";
    public static final String ROUTE = TEMPLATE.formatted("{repositoryId}");
    private final RepositoryCommitAuthorAnalytics analytics;

    public RepositoryCommitAuthorsRestHandler(RepositoryCommitAuthorAnalytics analytics) {
        this.analytics = analytics;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().GET(ROUTE, request ->
                RepositoryBrowsingRestHandler.principalId(request)
                        .flatMap(principal -> {
                            if (!request.queryParams().keySet().equals(Set.of("commitId"))) {
                                throw new IllegalArgumentException("Git author reports require one captured commit ID");
                            }
                            return analytics.measure(principal, RepositoryBrowsingRestHandler.repositoryId(request),
                                    RepositoryBrowsingRestHandler.capturedCommitId(request));
                        })
                        .flatMap(report -> ServerResponse.ok().cacheControl(CacheControl.noStore())
                                .contentType(MediaType.APPLICATION_JSON).bodyValue(report))
                        .onErrorResume(RepositoryBrowsingRestHandler::problemResponse)).build();
    }
}
