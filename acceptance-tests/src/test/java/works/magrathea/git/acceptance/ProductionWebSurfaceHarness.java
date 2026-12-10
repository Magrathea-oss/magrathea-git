package works.magrathea.git.acceptance;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.util.ClassUtils;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.function.server.support.RouterFunctionMapping;
import org.springframework.web.reactive.result.method.annotation.RequestMappingHandlerMapping;
import works.magrathea.git.identity.access.application.ExchangeLocalCredentialUseCase;
import works.magrathea.git.identity.access.application.InitializeLocalAdministratorUseCase;
import works.magrathea.git.identity.access.application.LocalAdministratorInitializationService;

/** Actual production WebFlux surface used by endpoint-absence acceptance evidence. */
final class ProductionWebSurfaceHarness {

    private static final URI PUBLIC_ORIGIN = URI.create("https://git.example.test");
    private static final List<RouteProbe> ONLINE_ADMINISTRATION_CANDIDATES = List.of(
            post("/local-admin/init"),
            post("/api/local-admin/init"),
            post("/local-admin/initialize"),
            post("/api/local-admin/initialize"),
            post("/local-admin/bootstrap"),
            post("/api/local-admin/bootstrap"),
            post("/bootstrap"),
            post("/api/bootstrap"),
            post("/register"),
            post("/api/register"),
            post("/self-register"),
            post("/api/self-register"),
            post("/self-registration"),
            post("/api/self-registration"),
            post("/local-admin/recover"),
            post("/api/local-admin/recover"),
            post("/local-admin/recovery"),
            post("/api/local-admin/recovery"));
    private static final List<String> ONLINE_INITIALIZATION_BEAN_MARKERS = List.of(
            "localadministratorinitializ",
            "localadmininitializ",
            "localadminbootstrap",
            "localadministratorbootstrap",
            "selfregistr",
            "onlineadministratorrecover",
            "localadministratorrecover",
            "localadminrecover");

    void assertNoOnlineAdministratorSurface(Path dataDirectory) {
        try (URLClassLoader bootstrapLoader = new URLClassLoader(
                new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader())) {
            Class<?> applicationType = bootstrapLoader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            SpringApplication application = new SpringApplication(applicationType);
            application.setResourceLoader(new DefaultResourceLoader(bootstrapLoader));
            application.setRegisterShutdownHook(false);
            configureLocalProduction(application, dataDirectory);
            try (ConfigurableApplicationContext context = application.run()) {
                Integer port = context.getEnvironment().getProperty("local.server.port", Integer.class);
                assertNotNull(port, "The LOCAL production runtime did not publish its HTTP port");
                assertNotNull(
                        context.getBean(ExchangeLocalCredentialUseCase.class),
                        "The actual LOCAL credential-exchange application path was not assembled");
                assertEquals(
                        1,
                        context.getBeansOfType(SecurityWebFilterChain.class).size(),
                        "The actual LOCAL production security chain was not assembled exactly once");

                assertInitializationServiceIsOfflineOnly(context);
                assertCandidateMappingsAreAbsent(context);
                assertLiveCandidateProbesCannotInvokeBehavior(port);
            }
        } catch (ReflectiveOperationException | IOException failure) {
            throw new IllegalStateException("The production WebFlux surface is unavailable", failure);
        }
    }

    private static void assertInitializationServiceIsOfflineOnly(
            ConfigurableApplicationContext context) {
        assertTrue(
                context.getBeansOfType(InitializeLocalAdministratorUseCase.class).isEmpty(),
                "InitializeLocalAdministratorUseCase was wired into the online Spring context");
        assertTrue(
                context.getBeansOfType(LocalAdministratorInitializationService.class).isEmpty(),
                "LocalAdministratorInitializationService was wired into the online Spring context");

        for (String beanName : context.getBeanDefinitionNames()) {
            Class<?> beanType = context.getBeanFactory().getType(beanName, false);
            if (beanType == null) {
                continue;
            }
            Class<?> userType = ClassUtils.getUserClass(beanType);
            if (!userType.getPackageName().startsWith("works.magrathea.git")) {
                continue;
            }
            String identity = normalize(beanName + " " + userType.getName());
            assertTrue(
                    ONLINE_INITIALIZATION_BEAN_MARKERS.stream()
                            .noneMatch(identity::contains),
                    "An equivalent online initialization bean/handler was assembled: "
                            + beanName
                            + " ("
                            + userType.getName()
                            + ")");
        }
    }

    private static void assertCandidateMappingsAreAbsent(
            ConfigurableApplicationContext context) {
        List<RouterFunctionMapping> functionalMappings = List.copyOf(
                context.getBeansOfType(RouterFunctionMapping.class).values());
        List<RequestMappingHandlerMapping> annotatedMappings = List.copyOf(
                context.getBeansOfType(RequestMappingHandlerMapping.class).values());
        assertFalse(functionalMappings.isEmpty(), "No production functional route mapping was assembled");
        assertFalse(annotatedMappings.isEmpty(), "No production annotated mapping infrastructure was assembled");

        RouteProbe knownProductionRoute = new RouteProbe(HttpMethod.GET, "/api", null);
        assertTrue(
                maps(functionalMappings, knownProductionRoute),
                "The mapping probe could not resolve the known production discovery route");

        for (RouteProbe candidate : ONLINE_ADMINISTRATION_CANDIDATES) {
            assertFalse(
                    maps(functionalMappings, candidate),
                    "A functional production mapping exposes " + candidate.description());
            assertFalse(
                    maps(annotatedMappings, candidate),
                    "An annotated production mapping exposes " + candidate.description());
        }
    }

    private static boolean maps(
            List<? extends HandlerMapping> mappings, RouteProbe probe) {
        return mappings.stream().anyMatch(mapping -> mapping
                .getHandler(exchangeFor(probe))
                .blockOptional(Duration.ofSeconds(5))
                .isPresent());
    }

    private static MockServerWebExchange exchangeFor(RouteProbe probe) {
        URI uri = URI.create("http://127.0.0.1" + probe.path());
        MockServerHttpRequest.BaseBuilder<?> request =
                MockServerHttpRequest.method(probe.method(), uri);
        if (probe.body() != null) {
            request.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        }
        return MockServerWebExchange.from(request.build());
    }

    private static void assertLiveCandidateProbesCannotInvokeBehavior(int port) {
        HttpResponse<String> discovery = liveExchange(
                port, new RouteProbe(HttpMethod.GET, "/api", null));
        assertEquals(200, discovery.statusCode(), "The actual production discovery route was not live");

        HttpResponse<String> unmappedControl = liveExchange(
                port, post("/__req_auth_001_unmapped_control__"));
        assertDeniedBeforeHandling(unmappedControl, "the deliberately unmapped control");

        for (RouteProbe candidate : ONLINE_ADMINISTRATION_CANDIDATES) {
            HttpResponse<String> response = liveExchange(port, candidate);
            assertDeniedBeforeHandling(response, candidate.description());
            assertEquals(
                    unmappedControl.statusCode(),
                    response.statusCode(),
                    "A candidate surface did not have the same deny-all outcome as an unmapped route");
        }
    }

    private static HttpResponse<String> liveExchange(int port, RouteProbe probe) {
        URI uri = URI.create("http://127.0.0.1:" + port + probe.path());
        HttpRequest.BodyPublisher publisher = probe.body() == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(probe.body(), StandardCharsets.UTF_8);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .method(probe.method().name(), publisher);
        if (probe.body() != null) {
            request.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        }
        try {
            return HttpClient.newHttpClient().send(
                    request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            throw new IllegalStateException("A live production route probe failed for " + probe.description(), failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "A live production route probe was interrupted for " + probe.description(), failure);
        }
    }

    private static void assertDeniedBeforeHandling(
            HttpResponse<String> response, String surface) {
        assertEquals(401, response.statusCode(), "The production security boundary admitted " + surface);
        assertEquals(
                "Bearer",
                response.headers().firstValue(HttpHeaders.WWW_AUTHENTICATE).orElse(null),
                "The denied production surface lacked a bearer challenge for " + surface);
        assertEquals("", response.body(), "The denied production surface returned a handler body for " + surface);
        assertTrue(
                response.headers().firstValue(HttpHeaders.LOCATION).isEmpty(),
                "The denied production surface redirected to another online flow for " + surface);
    }

    private static void configureLocalProduction(
            SpringApplication application, Path dataDirectory) {
        application.setDefaultProperties(Map.ofEntries(
                Map.entry("server.address", "127.0.0.1"),
                Map.entry("server.port", "0"),
                Map.entry("spring.main.banner-mode", "off"),
                Map.entry("logging.level.root", "OFF"),
                Map.entry("magrathea.local-authentication.enabled", "true"),
                Map.entry("magrathea.local-authentication.mode", "LOCAL"),
                Map.entry(
                        "magrathea.local-authentication.public-origin",
                        PUBLIC_ORIGIN.toASCIIString()),
                Map.entry(
                        "magrathea.local-authentication.data-directory",
                        dataDirectory.toString()),
                Map.entry(
                        "magrathea.local-authentication.installation-id",
                        "8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1"),
                Map.entry("magrathea.local-authentication.sqlite.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.sqlite.queue-cap", "16"),
                Map.entry(
                        "magrathea.local-authentication.credential-verification.thread-cap",
                        "1"),
                Map.entry(
                        "magrathea.local-authentication.credential-verification.queue-cap",
                        "16"),
                Map.entry("magrathea.local-authentication.signing.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.signing.queue-cap", "8")));
    }

    private static RouteProbe post(String path) {
        return new RouteProbe(HttpMethod.POST, path, "{}");
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static URL bootstrapClassesUrl() throws java.net.MalformedURLException {
        Path root = Path.of("").toAbsolutePath().normalize();
        if (!Files.isDirectory(root.resolve("bootstrap-application"))) {
            root = root.getParent();
        }
        return root.resolve("bootstrap-application/target/classes").toUri().toURL();
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    private static void assertNotNull(Object value, String message) {
        assertTrue(value != null, message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }

    private record RouteProbe(HttpMethod method, String path, String body) {
        String description() {
            return method + " " + path;
        }
    }
}
