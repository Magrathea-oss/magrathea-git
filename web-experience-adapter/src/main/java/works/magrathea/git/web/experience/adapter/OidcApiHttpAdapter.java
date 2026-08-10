package works.magrathea.git.web.experience.adapter;

import static org.springframework.web.reactive.function.server.RequestPredicates.GET;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;

/**
 * Same-origin serving of the graphical-web single-page application
 * (REQ-WEB-020). The SPA is served from the SAME browser origin as the
 * HAL/RFC 9457 API, so the browser never crosses an origin boundary.
 *
 * <p>Build contract: Maven packages the Vite output below
 * {@code classpath:/graphical-web/}. The shell is streamed from that immutable
 * classpath resource and its generated {@code /app/**} references resolve
 * through the resource route below.
 */
public final class OidcApiHttpAdapter {

    /** Base path of the authenticated REST API. */
    public static final String API_PATH = "/api/**";

    /** Public packaged SPA shell path. */
    public static final String SHELL_PATH = "/";

    /** Public packaged SPA shell alias. */
    public static final String INDEX_PATH = "/index.html";

    /** Public packaged Vite assets. */
    public static final String ASSETS_PATH = "/app/**";

    private static final String CLASSPATH_ROOT = "graphical-web/";

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions
                .route(GET(SHELL_PATH).or(GET(INDEX_PATH)), this::serveShell)
                .and(RouterFunctions.resources(
                        ASSETS_PATH, new ClassPathResource(CLASSPATH_ROOT)));
    }

    private Mono<ServerResponse> serveShell(ServerRequest request) {
        return ServerResponse.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(BodyInserters.fromResource(
                        new ClassPathResource(CLASSPATH_ROOT + "index.html")));
    }
}
