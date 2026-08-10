# Handoff: same-origin static serving for the graphical-web SPA

**Owner:** story-driven (web-experience-adapter / bootstrap-application lanes).
**Requester:** frontend-scaffolder — REQ-WEB-020 scaffold requires the packaged
jar to serve the SPA from the same origin as the namespace REST API. The
frontend lane cannot write into `web-experience-adapter/` or
`bootstrap-application/`; this spec makes the Java wiring mechanical.

## 1. New adapter class

`web-experience-adapter/src/main/java/works/magrathea/git/web/experience/adapter/GraphicalWebStaticRoutes.java`
(package `works.magrathea.git.web.experience.adapter`, mirroring
`RestApiRootHandler` style):

```java
public final class GraphicalWebStaticRoutes {
    static final String GRAPHICAL_WEB_CLASSPATH = "graphical-web/";
    static final String SHELL_PATH = "/";
    static final String ASSETS_PATH = "/app/**";

    public RouterFunction<ServerResponse> routes() {
        return RouterFunctions
                .route(RequestPredicates.GET(SHELL_PATH)
                        .or(RequestPredicates.GET("/index.html")), this::serveShell)
                .and(RouterFunctions.resources(ASSETS_PATH,
                        new ClassPathResource(GRAPHICAL_WEB_CLASSPATH)));
    }

    private Mono<ServerResponse> serveShell(ServerRequest request) {
        return ServerResponse.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(BodyInserters.fromResource(
                        new ClassPathResource(GRAPHICAL_WEB_CLASSPATH + "index.html")));
    }
}
```

Imports: `org.springframework.core.io.ClassPathResource`,
`org.springframework.http.MediaType`,
`org.springframework.web.reactive.function.BodyInserters`,
`org.springframework.web.reactive.function.server.{RequestPredicates, RouterFunction, RouterFunctions, ServerRequest, ServerResponse}`,
`reactor.core.publisher.Mono`.

## 2. Generated classpath resources

`web-experience-adapter/target/classes/graphical-web/` contains the generated
SPA shell (`index.html`), hashed assets, and original favicon. From the
repository root, run:

```bash
npm --prefix graphical-web-frontend run build
npm --prefix graphical-web-frontend run package:static
```

`package:static` replaces that generated directory with the already-built
`dist/` contents. It never writes frontend artifacts into
`web-experience-adapter/src/main/resources`; a normal Maven `clean` removes the
staged output. This manual copy does not itself wire the Maven lifecycle or
prove packaged-JAR contents.

## 3. Bootstrap bean wiring

In `bootstrap-application/.../LocalAuthenticationConfiguration.java`, mirror the
existing `restApiRootRoutes` / `namespaceCatalogRestRoutes` pattern:

```java
@Bean
GraphicalWebStaticRoutes graphicalWebStaticRoutes() {
    return new GraphicalWebStaticRoutes();
}

@Bean
RouterFunction<ServerResponse> graphicalWebStaticRoutesRoute(
        GraphicalWebStaticRoutes routes) {
    return routes.routes();
}
```

Spring Boot combines every `RouterFunction<ServerResponse>` bean into the
handler chain, so no manual `.and()` is required.

## 4. Security: permit anonymous static paths

In `statelessLocalCredentialExchangeSecurity`, BEFORE `.anyExchange().denyAll()`,
add:

```java
// Graphical-web SPA shell and assets are public; API routes stay protected.
.pathMatchers(HttpMethod.GET, "/", "/index.html", "/app/**")
.permitAll()
```

This is required: the current `.anyExchange().denyAll()` would otherwise block
the anonymous SPA shell and assets.

## 5. Java-side acceptance target

After the story-driven lane wires and packages this contract, `GET /` must
return the SPA shell (200, `text/html`) without credentials; `GET /app/**` must
serve the generated assets; and all protected API routes must still require
the configured authentication mechanism. The frontend staging command alone
is not evidence for this packaged behavior.
