package works.magrathea.git.web.experience.adapter;

import static org.springframework.web.reactive.function.server.RequestPredicates.GET;

import java.security.Principal;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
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

    private final String openShell;

    public OidcApiHttpAdapter() {
        this(false);
    }

    /** Builds an immutable shell at startup; the marker carries no identity or credential. */
    public OidcApiHttpAdapter(boolean openAccess) {
        try {
            openShell = openAccess
                    ? new ClassPathResource(CLASSPATH_ROOT + "index.html")
                            .getContentAsString(java.nio.charset.StandardCharsets.UTF_8)
                            .replace("</head>", "<meta name=\"magrathea-web-access\" content=\"open\" /></head>")
                    : null;
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException("Packaged web shell is unavailable", failure);
        }
    }

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions
                .route(GET(SHELL_PATH).or(GET(INDEX_PATH)).or(GET("/app/index.html")), this::serveShell)
                .and(RouterFunctions.resources(
                        ASSETS_PATH, new ClassPathResource(CLASSPATH_ROOT)));
    }

    /** Only the externally authenticated posture publishes this admission representation. */
    public RouterFunction<ServerResponse> authenticatedRoot() {
        return RouterFunctions.route(GET("/api"), request -> request.principal()
                .map(Principal::getName)
                .flatMap(principal -> ServerResponse.ok().cacheControl(CacheControl.noStore())
                        .contentType(MediaType.parseMediaType("application/hal+json"))
                        .bodyValue(Map.of("principal", principal, "_links",
                                Map.of("self", Map.of("href", "/api", "templated", false))))));
    }

    private Mono<ServerResponse> serveShell(ServerRequest request) {
        if (openShell != null) {
            return ServerResponse.ok().contentType(MediaType.TEXT_HTML)
                    .header("Cache-Control", "no-store").bodyValue(openShell);
        }
        return ServerResponse.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(BodyInserters.fromResource(
                        new ClassPathResource(CLASSPATH_ROOT + "index.html")));
    }
}
