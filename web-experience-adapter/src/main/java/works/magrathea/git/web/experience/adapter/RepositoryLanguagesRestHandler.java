package works.magrathea.git.web.experience.adapter;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import works.magrathea.git.analytics.application.RepositoryLanguageAnalytics;

public final class RepositoryLanguagesRestHandler {
    public static final String ROUTE = "/api/repositories/{repositoryId}/languages";
    private final RepositoryLanguageAnalytics analytics;

    public RepositoryLanguagesRestHandler(RepositoryLanguageAnalytics analytics) {
        this.analytics = analytics;
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().GET(ROUTE, request -> RepositoryBrowsingRestHandler.principalId(request)
                .flatMap(principal -> analytics.measure(principal, RepositoryBrowsingRestHandler.repositoryId(request)))
                .flatMap(report -> ServerResponse.ok().cacheControl(CacheControl.noStore())
                        .contentType(MediaType.APPLICATION_JSON).bodyValue(representation(report)))
                .onErrorResume(RepositoryBrowsingRestHandler::problemResponse)).build();
    }

    private static Map<String, Object> representation(RepositoryLanguageAnalytics.Report report) {
        var result = new LinkedHashMap<String, Object>();
        result.put("repositoryId", report.repositoryId());
        result.put("branch", report.branch());
        report.commitId().ifPresent(id -> result.put("commitId", id));
        result.put("computedAt", report.computedAt().toString());
        result.put("algorithm", RepositoryLanguageAnalytics.ALGORITHM);
        result.put("status", switch (report.status()) {
            case NO_COMMITS -> "unborn";
            case MEASURED -> "complete";
            case LIMIT_REACHED -> "limit-reached";
        });
        report.distribution().ifPresent(distribution -> {
            result.put("classifiedBytes", distribution.classifiedBytes());
            result.put("languages", distribution.languages());
        });
        return result;
    }
}
