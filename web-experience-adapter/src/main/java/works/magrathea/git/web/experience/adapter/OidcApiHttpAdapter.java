package works.magrathea.git.web.experience.adapter;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import static org.springframework.web.reactive.function.server.RequestPredicates.GET;

/**
 * Same-origin serving of the graphical-web single-page application
 * (REQ-WEB-020). The SPA is served from the SAME browser origin as the
 * HAL/RFC 9457 API, so the browser never crosses an origin boundary.
 *
 * <p>Build contract: the {@code graphical-web-frontend} Vite build output
 * (index.html + /app/** assets) is placed under
 * {@code web-experience-adapter/src/main/resources/static-graphical-web/}.
 */
public final class OidcApiHttpAdapter {

  /** Base path of the REST API protected by OIDC. */
  public static final String API_PATH = "/api/**";


    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions
            .resources("/app/**", new ClassPathResource("static-graphical-web/"))
            .and(RouterFunctions.route(GET("/"), req ->
                ServerResponse.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .bodyValue(indexHtml())))
            .and(RouterFunctions.route(GET("/index.html"), req ->
                ServerResponse.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .bodyValue(indexHtml())));
    }

    private static String indexHtml() {
        // Vanilla SPA shell. The real assets are under /app/** (same origin).
        return """
            <!doctype html>
            <html lang="en">
              <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Groups</title>
                <link rel="stylesheet" href="/app/style.css">
              </head>
              <body>
                <div id="app">
                  <header id="sign-in-region"></header>
                  <nav id="breadcrumbs"></nav>
                  <main id="view-region"></main>
                </div>
                <script type="module" src="/app/main.js"></script>
              </body>
            </html>
            """;
    }
}
