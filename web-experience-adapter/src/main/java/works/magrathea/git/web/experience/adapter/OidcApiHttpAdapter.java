package works.magrathea.git.web.experience.adapter;

import java.net.URI;
import java.security.Principal;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/** Thin authenticated API-root adapter for OIDC resource-server mode. */
public final class OidcApiHttpAdapter {

    public static final String API_PATH = "/api";
    private static final MediaType HAL_JSON = MediaType.parseMediaType("application/hal+json");

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions.route().GET(API_PATH, this::apiRoot).build();
    }

    private Mono<ServerResponse> apiRoot(ServerRequest request) {
        return request.principal()
                .map(Principal::getName)
                .flatMap(principal -> ServerResponse.ok()
                        .contentType(HAL_JSON)
                        .bodyValue(Map.of(
                                "principal", principal,
                                "_links", Map.of(
                                        "self", Map.of("href", URI.create(API_PATH).toString())))));
    }
}
