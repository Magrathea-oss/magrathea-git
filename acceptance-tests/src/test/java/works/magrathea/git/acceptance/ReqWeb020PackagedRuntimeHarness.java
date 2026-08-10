package works.magrathea.git.acceptance;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ReactorHttpHandlerAdapter;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.WebHandler;
import org.springframework.web.server.adapter.HttpWebHandlerAdapter;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge.RuntimeSurface;
import works.magrathea.git.web.experience.adapter.OidcApiHttpAdapter;

/**
 * Fixture-bound packaged-runtime acceptance harness for REQ-WEB-020.
 *
 * <p>The production classpath adapter and the exact LOCAL/OIDC security-chain
 * methods are exercised through real WebFlux routing. A controlled HAL fixture
 * is composed behind the protected API boundary for browser presentation
 * checks. Chrome receives the current packaged JavaScript bundle with exactly
 * one clearly labelled test-only replacement of its module-local null bearer;
 * production resources on disk and in the adapter response remain unchanged.</p>
 */
final class ReqWeb020PackagedRuntimeHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String EXPECTED_PUBLIC_ORIGIN = "https://git.example.test";
    private static final String TEST_BEARER = "TEST_ONLY_FIXTURE_BOUND_REQ_WEB_020";
    private static final String AUTHORIZATION = "Bearer " + TEST_BEARER;
    private static final String HAL = "application/hal+json";
    private static final String REPOSITORIES_REL =
            "urn:magrathea-git:rel:repositories-navigation";
    private static final String GROUP_HREF =
            "/api/groups/engineering?follow=advertised";
    private static final String REPOSITORIES_HREF =
            "/api/groups/engineering/repositories?view=advertised";
    private static final Pattern SCRIPT_PATH = Pattern.compile(
            "src=\"(/app/assets/[^\"]+\\.js)\"");
    private static final Pattern STYLE_PATH = Pattern.compile(
            "href=\"(/app/assets/[^\"]+\\.css)\"");

    private final AtomicReference<FixtureState> fixtureState =
            new AtomicReference<>(FixtureState.LIVE);
    private final List<FixtureRequest> fixtureRequests =
            new CopyOnWriteArrayList<>();
    private final Map<String, Boolean> evidence = new LinkedHashMap<>();

    private RuntimeSurface localSurface;
    private RuntimeSurface oidcSurface;
    private WebTestClient localClient;
    private WebTestClient oidcClient;
    private DisposableServer server;
    private HttpWebHandlerAdapter socketAdapter;
    private URI runtimeOrigin;
    private CdpBrowser browser;
    private byte[] packagedIndex;
    private byte[] packagedBundle;
    private String scriptPath;
    private String stylePath;
    private Map<String, Object> liveSnapshot;
    private Map<String, Object> desktopSnapshot;
    private Map<String, Object> mobileSnapshot;
    private Map<String, Object> vanillaSnapshot;
    private int securityProbeCount;
    private boolean reloadLostBearer;
    private boolean closeLostBearer;

    void start(String declaredOrigin) {
        requireEquals(EXPECTED_PUBLIC_ORIGIN, declaredOrigin,
                "The declared packaged public origin changed");
        packagedIndex = readClasspath("graphical-web/index.html");
        String shell = new String(packagedIndex, StandardCharsets.UTF_8);
        scriptPath = extractPath(SCRIPT_PATH, shell, "hashed JavaScript bundle");
        stylePath = extractPath(STYLE_PATH, shell, "hashed stylesheet");
        packagedBundle = readClasspath("graphical-web" + scriptPath.substring(4));

        ReactiveAuthenticationManager fixtureAuthentication = authentication -> {
            Object credentials = authentication.getCredentials();
            if (!TEST_BEARER.equals(credentials)) {
                return Mono.error(new BadCredentialsException(
                        "Fixture bearer did not match the labelled acceptance credential"));
            }
            return Mono.just(UsernamePasswordAuthenticationToken.authenticated(
                    "fixture-bound-principal",
                    null,
                    List.of(new SimpleGrantedAuthority(
                            ReqWeb020SecurityBridge.oidcBoundPrincipalAuthority()))));
        };

        localSurface = ReqWeb020SecurityBridge.local(fixtureAuthentication);
        oidcSurface = ReqWeb020SecurityBridge.oidc(fixtureAuthentication);
        RouterFunction<ServerResponse> fixtureRoutes = fixtureRoutes();
        WebHandler localHandler = securedHandler(
                localSurface.routes().and(fixtureRoutes), localSurface);
        WebHandler oidcHandler = securedHandler(
                oidcSurface.routes().and(fixtureRoutes), oidcSurface);
        localClient = WebTestClient.bindToWebHandler(localHandler)
                .configureClient().responseTimeout(Duration.ofSeconds(10)).build();
        oidcClient = WebTestClient.bindToWebHandler(oidcHandler)
                .configureClient().responseTimeout(Duration.ofSeconds(10)).build();

        probeProductionSurface("LOCAL", localClient, localSurface);
        probeProductionSurface("OIDC", oidcClient, oidcSurface);
        startLiveSocket(localHandler);
        probeLiveSocket();
        fixtureRequests.clear();
        evidence.put("packagedStaticAndSecurity", true);
    }

    void assertRootFixtureContains(String group) {
        requireEquals("engineering", group,
                "The controlled current root-group fixture changed");
        Map<String, Object> root = rootPage(false);
        List<Map<String, Object>> groups = listOfMaps(root.get("groups"));
        require(groups.size() == 1, "The fixture root page is not bounded to one current group");
        requireEquals(group, groups.getFirst().get("route"),
                "The fixture root page does not contain the requested live group");
        evidence.put("currentRootFixture", true);
    }

    void assertGroupFixtureContains(String group, String child, String repository) {
        requireEquals("engineering", group, "The controlled group fixture changed");
        requireEquals("platform", child, "The controlled immediate child changed");
        requireEquals("road-runner", repository,
                "The controlled repository summary changed");
        Map<String, Object> detail = engineeringGroup(false);
        List<Map<String, Object>> children = listOfMaps(detail.get("children"));
        require(children.stream().anyMatch(value -> child.equals(value.get("slug"))),
                "The current group fixture lacks its immediate child");
        List<Map<String, Object>> repositories =
                listOfMaps(repositoryPage(false).get("repositories"));
        require(repositories.stream().anyMatch(value -> repository.equals(value.get("name"))),
                "The current repository fixture lacks its summary");
        evidence.put("currentGroupFixture", true);
    }

    void assertRepositoryKind(String canonicalPath, String kind) {
        requireEquals("engineering/road-runner", canonicalPath,
                "The controlled canonical repository path changed");
        Map<String, Object> repository = listOfMaps(
                repositoryPage(false).get("repositories")).getFirst();
        requireEquals(canonicalPath, repository.get("canonicalPath"),
                "The current repository summary has another canonical path");
        requireEquals(kind, repository.get("kind"),
                "The current repository summary has another kind");
        evidence.put("vanillaFixture", true);
    }

    void openCatalogAndFollowEngineering() {
        require(runtimeOrigin != null, "The fixture-bound live socket was not started");
        browser = CdpBrowser.launch(sha256(packagedBundle));
        browser.setBearerInjection(true);
        browser.setViewport(1440, 900, false);
        browser.navigate(runtimeOrigin + "/", "engineering");
        browser.clickEntity("engineering");
        browser.waitForText("road-runner");
        browser.waitForText("platform");
        liveSnapshot = browser.snapshot();
        evidence.put("realChromeCurrentBundle", true);
    }

    void assertOriginalShellHierarchy() {
        requireSnapshot();
        require(number(liveSnapshot, "headers") == 1,
                "The current shell does not expose one global header");
        require(number(liveSnapshot, "mains") == 1,
                "The current shell does not expose one main landmark");
        require(stringList(liveSnapshot, "navLabels").containsAll(
                        List.of("Global navigation", "Context breadcrumbs")),
                "Global navigation and contextual breadcrumbs are not separated");
        require(string(liveSnapshot, "globalNavigationText").contains("Catalog"),
                "The implemented global catalog destination is absent");
        require(string(liveSnapshot, "breadcrumbsText").contains("engineering"),
                "The current group context is absent from breadcrumbs");
        requireEquals("engineering", string(liveSnapshot, "h1"),
                "The current group hierarchy lacks a clear page heading");
        require(string(liveSnapshot, "bodyText").contains("Immediate child groups")
                        && string(liveSnapshot, "bodyText").contains("Repositories"),
                "The group and repository hierarchy is not visibly separated");
        evidence.put("shellHierarchy", true);
    }

    void assertDeliberateVisualSystem() {
        requireSnapshot();
        Map<String, Object> visual = map(liveSnapshot.get("visual"));
        require(!"none".equals(visual.get("bodyBackgroundImage")),
                "The current packaged shell has no deliberate page background system");
        require(!"none".equals(visual.get("pageHeadingShadow"))
                        && !"none".equals(visual.get("catalogSectionShadow")),
                "The current workspace has no layered depth treatment");
        require(!"0px".equals(visual.get("pageHeadingRadius"))
                        && !"0px".equals(visual.get("catalogSectionRadius")),
                "The current workspace has no shaped surface treatment");
        require(doubleValue(visual.get("pageTitleSize")) >= 32.0,
                "The current page title does not establish typographic hierarchy");
        require(!Objects.equals(visual.get("groupMarkerColor"),
                        visual.get("repositoryMarkerColor")),
                "Group and repository roles are not color differentiated");
        Map<String, Object> hoverBefore = browser.firstEntityHoverStyle();
        browser.hoverFirstEntity();
        Map<String, Object> hoverAfter = browser.firstEntityHoverStyle();
        require(!Objects.equals(hoverBefore.get("boxShadow"), hoverAfter.get("boxShadow"))
                        || !Objects.equals(hoverBefore.get("transform"), hoverAfter.get("transform"))
                        || !Objects.equals(hoverBefore.get("borderColor"), hoverAfter.get("borderColor")),
                "The current linked entity exposes no deliberate hover state");
        evidence.put("visualSystem", true);
    }

    void assertCurrentHalTruthWithoutFallback() {
        requireSnapshot();
        String body = string(liveSnapshot, "bodyText");
        require(body.contains("engineering") && body.contains("platform")
                        && body.contains("engineering/road-runner"),
                "Chrome did not render the current controlled HAL values");
        String bundle = new String(packagedBundle, StandardCharsets.UTF_8);
        require(!bundle.contains("engineering") && !bundle.contains("road-runner"),
                "A controlled live entity leaked into the packaged production bundle");
        require(fixtureRequests.stream().allMatch(FixtureRequest::authorizationValid),
                "A current HAL fixture request did not carry the memory bearer");
        evidence.put("liveHalTruth", true);
    }

    void assertOneLevelAdvertisedNavigation() {
        List<String> requests = fixtureRequests.stream()
                .map(FixtureRequest::pathAndQuery)
                .toList();
        require(requests.contains("/api/groups"),
                "The current root HAL page was not requested");
        require(requests.contains(GROUP_HREF),
                "The advertised group href was not followed exactly");
        require(requests.contains(REPOSITORIES_HREF),
                "The advertised repository relation, including its query, was not followed exactly");
        require(requests.stream().noneMatch(path -> path.contains("children/children")
                        || path.contains("recursive") || path.contains("tree")),
                "The browser requested a recursive namespace tree");
        Map<String, Object> detail = engineeringGroup(false);
        require(listOfMaps(detail.get("children")).stream().noneMatch(
                        child -> child.containsKey("children")
                                || child.containsKey("repositories")),
                "The immediate-child fixture embeds a descendant tree");
        evidence.put("oneLevelHalNavigation", true);
    }

    void assertTruthfulStates(List<Map<String, String>> expectedStates) {
        requireEquals(Set.of("loading", "empty", "unavailable/offline", "truncated"),
                expectedStates.stream().map(row -> row.get("state")).collect(
                        java.util.stream.Collectors.toUnmodifiableSet()),
                "The scenario state matrix changed");

        fixtureState.set(FixtureState.LOADING);
        browser.reload();
        browser.waitForText("Updating Groups");
        Map<String, Object> loading = browser.snapshot();
        requireEquals("Groups", string(loading, "h1"),
                "Loading discarded the retained namespace context");
        require(number(loading, "progressIndicators") > 0,
                "Loading has no explicit progress indication");
        browser.waitForText("engineering");

        fixtureState.set(FixtureState.EMPTY);
        browser.reload();
        browser.waitForText("No live groups");
        require(string(browser.snapshot(), "bodyText").contains(
                        "current root collection contains no live groups"),
                "The empty state does not explain current live truth");

        fixtureState.set(FixtureState.OFFLINE);
        browser.reload();
        browser.waitForText("Live catalog unavailable");
        Map<String, Object> offline = browser.snapshot();
        String offlineText = string(offline, "bodyText");
        require(offlineText.contains("No sample catalog is shown")
                        && !offlineText.contains("engineering")
                        && number(offline, "retryButtons") == 1,
                "The offline state is blank, non-retryable, or silently shows sample data");

        fixtureState.set(FixtureState.TRUNCATED);
        browser.reload();
        browser.waitForText("Bounded page truncated");
        require(string(browser.snapshot(), "bodyText").contains(
                        "Additional live groups remain beyond this bounded page"),
                "The bounded page does not disclose truncation");

        fixtureState.set(FixtureState.LIVE);
        browser.reload();
        browser.waitForText("engineering");
        evidence.put("truthfulStateMatrix", true);
    }

    void assertPlannedCapabilities() {
        Map<String, Object> snapshot = browser.snapshot();
        require(number(snapshot, "plannedCount") == 8,
                "The compact Planned capability list does not contain the approved eight items");
        require(number(snapshot, "plannedEnabledControls") == 0,
                "A Planned capability has a working interactive control");
        require(booleanValue(snapshot.get("searchDisabled")),
                "Planned global search is interactive");
        List<String> plannedLabels = stringList(snapshot, "plannedLabels");
        require(plannedLabels.stream().allMatch(label -> label.endsWith("Planned")
                        && !label.matches(".*\\b\\d+\\b.*")),
                "A Planned capability lacks its label or fabricates a count: "
                        + plannedLabels);
        evidence.put("plannedCapabilities", true);
    }

    void assertAccessibility() {
        browser.focusFirstEntity();
        Map<String, Object> focus = browser.focusStyle();
        require(!"none".equals(focus.get("outlineStyle"))
                        || !"none".equals(focus.get("boxShadow")),
                "Keyboard focus has no visible treatment");
        browser.pressEnter();
        browser.waitForText("road-runner");
        Map<String, Object> snapshot = browser.snapshot();
        require(number(snapshot, "headers") == 1 && number(snapshot, "mains") == 1,
                "Semantic banner/main landmarks are absent");
        require(number(snapshot, "groupLinkCards") >= 1
                        && number(snapshot, "repositoryLinkCards") >= 1,
                "Current group and repository HAL navigation are not exposed with link semantics");
        require(number(snapshot, "buttonCount") == 0,
                "The live group view misuses buttons for navigation");
        require(doubleValue(snapshot.get("minimumContrast")) >= 4.5,
                "Sampled current text contrast is below 4.5:1");
        require(number(snapshot, "headingOrderViolations") == 0,
                "The current heading hierarchy skips a level");
        evidence.put("accessibility", true);
    }

    void assertDesktopAndMobileLayouts() {
        browser.setViewport(1440, 900, false);
        desktopSnapshot = browser.snapshot();
        assertUnobscuredLayout(desktopSnapshot, "desktop");
        require(string(desktopSnapshot, "bodyText").contains("road-runner"),
                "Desktop layout lost current repository content");

        browser.setViewport(390, 844, true);
        browser.reload();
        browser.waitForText("engineering");
        browser.clickEntity("engineering");
        browser.waitForText("road-runner");
        mobileSnapshot = browser.snapshot();
        assertUnobscuredLayout(mobileSnapshot, "mobile");
        String mobileText = string(mobileSnapshot, "bodyText");
        require(mobileText.contains("engineering") && mobileText.contains("road-runner")
                        && mobileText.contains("Planned capabilities"),
                "Mobile layout lost context, useful live content, or truthful capability state");
        evidence.put("responsiveLayouts", true);
    }

    void assertOriginalAssetProvenance() {
        byte[] provenanceBytes = readClasspath(
                "graphical-web/magrathea-orbit.provenance.json");
        Map<String, Object> provenance = jsonMap(provenanceBytes);
        byte[] svg = readClasspath("graphical-web/magrathea-orbit.svg");
        requireEquals(sha256(svg), provenance.get("sha256"),
                "The packaged orbit does not match its reviewable provenance hash");
        requireEquals("Original Magrathea artwork created for REQ-WEB-020",
                provenance.get("origin"), "The asset is not declared original Magrathea work");
        require(provenance.get("thirdPartySource") == null,
                "The original asset unexpectedly declares a third-party source");
        String searchable = (new String(packagedIndex, StandardCharsets.UTF_8)
                + new String(packagedBundle, StandardCharsets.UTF_8)
                + string(browser.snapshot(), "bodyText")).toLowerCase(Locale.ROOT);
        for (String vendor : List.of("github", "gitlab", "octocat", "tanuki")) {
            require(!searchable.contains(vendor),
                    "The current packaged/browser surface contains vendor branding: " + vendor);
        }
        require(browser.resourceUrls().stream().allMatch(
                        url -> !url.startsWith("http")
                                || URI.create(url).getScheme().equals(runtimeOrigin.getScheme())
                                && URI.create(url).getAuthority().equals(runtimeOrigin.getAuthority())),
                "Chrome loaded a cross-origin presentation resource");
        evidence.put("assetProvenance", true);
    }

    void assertMemoryOnlyAuthorizationBearer() {
        require(browser.injectedResponseCount() > 0
                        && browser.injectionCount() == browser.injectedResponseCount(),
                "The labelled module-local bearer injection was not exactly one replacement per served bundle");
        requireEquals(sha256(packagedBundle), browser.lastOriginalBundleSha256(),
                "Chrome injection did not begin from the current packaged bundle bytes");
        require(!new String(packagedBundle, StandardCharsets.UTF_8).contains(TEST_BEARER),
                "The test-only bearer is embedded in the packaged production bundle");
        require(fixtureRequests.stream().allMatch(FixtureRequest::authorizationValid),
                "A protected same-origin fixture request lacked the memory bearer header");
        List<BrowserRequest> staticRequests = browser.requests().stream()
                .filter(request -> request.path().startsWith("/app/")
                        || "/".equals(request.path()))
                .toList();
        require(!staticRequests.isEmpty()
                        && staticRequests.stream().noneMatch(
                                BrowserRequest::authorizationPresent),
                "The browser did not exercise static requests or sent them a bearer");
        List<BrowserRequest> apiRequests = browser.requests().stream()
                .filter(request -> request.path().startsWith("/api/"))
                .toList();
        require(!apiRequests.isEmpty()
                        && apiRequests.stream().allMatch(
                                BrowserRequest::authorizationPresent),
                "The browser did not exercise protected API requests or omitted their bearer header");
        evidence.put("memoryBearer", true);
    }

    void assertNoCredentialPersistence() {
        Map<String, Object> storage = browser.storageSnapshot();
        require(list(storage.get("localStorageKeys")).isEmpty()
                        && list(storage.get("sessionStorageKeys")).isEmpty()
                        && list(storage.get("indexedDatabases")).isEmpty()
                        && list(storage.get("cacheKeys")).isEmpty()
                        && list(storage.get("serviceWorkers")).isEmpty()
                        && string(storage, "cookie").isEmpty(),
                "The browser persisted credential-adjacent state");
        require(browser.requests().stream().noneMatch(request ->
                        request.url().contains(TEST_BEARER)
                                || request.url().contains("access_token=")),
                "A bearer appeared in a browser URL");
        require(!browser.setCookieObserved(),
                "The packaged runtime or fixture created a cookie");
        require(securityProbeCount >= 2,
                "Query, cookie, form, Basic, session, and deny-all probes did not run in both modes");
        evidence.put("noCredentialPersistence", true);
    }

    void assertReloadAndCloseLoseBearer() {
        int beforeReload = fixtureRequests.size();
        browser.setBearerInjection(false);
        browser.reload();
        browser.waitForText("Live catalog unavailable");
        require(fixtureRequests.size() == beforeReload,
                "Reload without module-local injection still made a protected API request");
        require(!browser.lastBundleResponseInjected(),
                "Reload did not execute the exact packaged null-bearer bundle");
        reloadLostBearer = true;

        browser.close();
        browser = CdpBrowser.launch(sha256(packagedBundle));
        browser.setBearerInjection(false);
        browser.setViewport(1440, 900, false);
        int beforeCloseProbe = fixtureRequests.size();
        browser.navigate(runtimeOrigin + "/", "Live catalog unavailable");
        require(fixtureRequests.size() == beforeCloseProbe,
                "A fresh browser process retained the prior memory bearer");
        closeLostBearer = true;
        evidence.put("reloadAndCloseLoss", true);
    }

    void assertNoLoginOrAlternateAuthentication() {
        Map<String, Object> snapshot = browser.snapshot();
        require(number(snapshot, "loginControls") == 0,
                "The packaged preview contains an embedded login interface");
        require(number(snapshot, "formCount") == 0,
                "The packaged preview contains an alternative authentication form");
        require(number(snapshot, "passwordInputs") == 0,
                "The packaged preview contains a password input");
        require(booleanValue(evidence.get("packagedStaticAndSecurity")),
                "The production security carrier and deny-all probes did not pass");
        evidence.put("noAlternateAuthentication", true);
    }

    void assertVanillaAffordancesSuppressed() {
        browser.setBearerInjection(true);
        browser.setViewport(1440, 900, false);
        fixtureState.set(FixtureState.LIVE);
        browser.reload();
        browser.waitForText("engineering");
        browser.clickEntity("engineering");
        browser.waitForText("road-runner");
        browser.clickEntity("engineering/road-runner");
        browser.waitForText("This repository kind exposes only its currently advertised, supported navigation.");
        vanillaSnapshot = browser.snapshot();
        String text = string(vanillaSnapshot, "bodyText").toLowerCase(Locale.ROOT);
        require(text.contains("vanilla"), "The current repository kind is not visible");
        require(number(vanillaSnapshot, "forbiddenVanillaLinks") == 0,
                "A VANILLA repository exposes Governance, Policy, or pull-request links");
        require(!text.matches(".*\\b(governance|policy|pull requests?)\\b.*"),
                "A VANILLA repository renders forbidden governance text");
        evidence.put("vanillaSuppression", true);
    }

    @Override
    public void close() throws Exception {
        Exception failure = null;
        try {
            writeCurrentRunEvidence();
        } catch (Exception reportFailure) {
            failure = reportFailure;
        }
        try {
            if (browser != null) {
                browser.close();
            }
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        try {
            if (server != null) {
                server.disposeNow(Duration.ofSeconds(5));
            }
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private RouterFunction<ServerResponse> fixtureRoutes() {
        return RouterFunctions.route()
                .GET("/api/groups", this::rootGroups)
                .GET("/api/groups/engineering", this::engineering)
                .GET("/api/groups/engineering/repositories", this::repositories)
                .GET("/api/groups/platform", request -> {
                    record(request);
                    return hal(Map.of(
                            "slug", "platform",
                            "route", "engineering/platform",
                            "children", List.of(),
                            "_links", Map.of("self", Map.of(
                                    "href", "/api/groups/platform?follow=advertised"))));
                })
                .build();
    }

    private Mono<ServerResponse> rootGroups(ServerRequest request) {
        record(request);
        FixtureState state = fixtureState.get();
        return switch (state) {
            case LOADING -> Mono.delay(Duration.ofMillis(1800)).then(hal(rootPage(false)));
            case EMPTY -> hal(Map.of(
                    "groups", List.of(),
                    "page", page(0, true, false),
                    "_links", Map.of("self", Map.of("href", "/api/groups"))));
            case OFFLINE -> ServerResponse.status(503)
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .bodyValue(Map.of(
                            "type", "urn:magrathea-git:problem:fixture-unavailable",
                            "title", "Fixture service unavailable",
                            "status", 503));
            case TRUNCATED -> hal(rootPage(true));
            case LIVE -> hal(rootPage(false));
        };
    }

    private Mono<ServerResponse> engineering(ServerRequest request) {
        record(request);
        return hal(engineeringGroup(fixtureState.get() == FixtureState.TRUNCATED));
    }

    private Mono<ServerResponse> repositories(ServerRequest request) {
        record(request);
        return hal(repositoryPage(fixtureState.get() == FixtureState.TRUNCATED));
    }

    private void record(ServerRequest request) {
        String authorization = request.headers().firstHeader(HttpHeaders.AUTHORIZATION);
        String query = request.uri().getRawQuery();
        String pathAndQuery = request.path()
                + (query == null || query.isBlank() ? "" : "?" + query);
        fixtureRequests.add(new FixtureRequest(
                request.method(), pathAndQuery, authorization != null,
                AUTHORIZATION.equals(authorization)));
    }

    private static Mono<ServerResponse> hal(Object body) {
        return ServerResponse.ok()
                .contentType(MediaType.parseMediaType(HAL))
                .bodyValue(body);
    }

    private static Map<String, Object> rootPage(boolean truncated) {
        return Map.of(
                "groups", List.of(Map.of(
                        "slug", "engineering",
                        "route", "engineering",
                        "_links", Map.of("self", Map.of("href", GROUP_HREF)))),
                "page", page(1, !truncated, truncated),
                "_links", Map.of("self", Map.of("href", "/api/groups")));
    }

    private static Map<String, Object> engineeringGroup(boolean truncated) {
        return Map.of(
                "slug", "engineering",
                "route", "engineering",
                "children", List.of(Map.of(
                        "slug", "platform",
                        "route", "engineering/platform",
                        "_links", Map.of("self", Map.of(
                                "href", "/api/groups/platform?follow=advertised")))),
                "page", page(1, !truncated, truncated),
                "_links", Map.of(
                        "self", Map.of("href", GROUP_HREF),
                        REPOSITORIES_REL, Map.of("href", REPOSITORIES_HREF)));
    }

    private static Map<String, Object> repositoryPage(boolean truncated) {
        return Map.of(
                "repositories", List.of(Map.of(
                        "name", "road-runner",
                        "canonicalPath", "engineering/road-runner",
                        "kind", "VANILLA",
                        "_links", Map.of(
                                "self", Map.of("href",
                                        "/api/repositories/road-runner?follow=advertised"),
                                "governance", Map.of("href",
                                        "/api/repositories/road-runner/governance"),
                                "policy", Map.of("href",
                                        "/api/repositories/road-runner/policy"),
                                "pull-requests", Map.of("href",
                                        "/api/repositories/road-runner/pull-requests")))),
                "page", page(1, !truncated, truncated),
                "_links", Map.of("self", Map.of("href", REPOSITORIES_HREF)));
    }

    private static Map<String, Object> page(
            int limit, boolean complete, boolean truncated) {
        return Map.of("limit", limit, "complete", complete, "truncated", truncated);
    }

    private static WebHandler securedHandler(
            RouterFunction<ServerResponse> routes, RuntimeSurface surface) {
        WebHandler routed = RouterFunctions.toWebHandler(routes);
        WebFilterChainProxy security = new WebFilterChainProxy(surface.security());
        return exchange -> security.filter(exchange, routed::handle);
    }

    private void probeProductionSurface(
            String mode, WebTestClient client, RuntimeSurface surface) {
        require(surface.adapter().getClass() == OidcApiHttpAdapter.class,
                mode + " did not wire the shared packaged-web adapter");

        Exchange root = exchange(client.get().uri("/").exchange()
                .expectBody().returnResult());
        root.requireStatus(200);
        root.requireCompatibleMediaType(MediaType.TEXT_HTML);
        require(java.util.Arrays.equals(packagedIndex, root.body()),
                mode + " root did not stream the exact packaged index resource");

        Exchange index = exchange(client.get().uri("/index.html").exchange()
                .expectBody().returnResult());
        index.requireStatus(200);
        index.requireCompatibleMediaType(MediaType.TEXT_HTML);
        require(java.util.Arrays.equals(packagedIndex, index.body()),
                mode + " index alias did not stream the exact packaged resource");

        assertPackagedAsset(client, scriptPath, "graphical-web" + scriptPath.substring(4),
                Set.of("text/javascript", "application/javascript"), mode);
        assertPackagedAsset(client, stylePath, "graphical-web" + stylePath.substring(4),
                Set.of("text/css"), mode);
        assertPackagedAsset(client, "/app/magrathea-orbit.svg",
                "graphical-web/magrathea-orbit.svg", Set.of("image/svg+xml"), mode);
        assertPackagedAsset(client, "/app/magrathea-orbit.provenance.json",
                "graphical-web/magrathea-orbit.provenance.json",
                Set.of("application/json"), mode);

        client.get().uri("/api/groups").exchange().expectStatus().isUnauthorized();
        EntityExchangeResult<byte[]> admitted = client.get().uri("/api/groups")
                .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                .exchange().expectStatus().isOk().expectBody().returnResult();
        require(compatible(admitted.getResponseHeaders().getContentType(),
                        MediaType.parseMediaType(HAL)),
                mode + " protected fixture did not preserve HAL media type");

        client.get().uri("/api/groups?access_token=" + TEST_BEARER)
                .exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/groups")
                .header(HttpHeaders.COOKIE, "access_token=" + TEST_BEARER)
                .exchange().expectStatus().isUnauthorized();
        client.post().uri("/api/groups")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .bodyValue("access_token=" + TEST_BEARER)
                .exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/groups")
                .header(HttpHeaders.AUTHORIZATION, "Basic dGVzdDp0ZXN0")
                .exchange().expectStatus().isUnauthorized();
        client.get().uri("/__req_web_020_denied__")
                .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                .exchange().expectStatus().isForbidden();
        client.post().uri("/")
                .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                .exchange().expectStatus().isForbidden();
        EntityExchangeResult<byte[]> cors = client.method(HttpMethod.OPTIONS).uri("/")
                .header(HttpHeaders.ORIGIN, "https://cross-origin.invalid")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange().expectBody().returnResult();
        require(cors.getResponseHeaders().getAccessControlAllowOrigin() == null,
                mode + " unexpectedly enabled CORS");
        require(cors.getResponseHeaders().get(HttpHeaders.SET_COOKIE) == null,
                mode + " security probes created a session cookie");
        securityProbeCount++;
    }

    private void assertPackagedAsset(
            WebTestClient client,
            String path,
            String classpath,
            Set<String> expectedMediaTypes,
            String mode) {
        Exchange response = exchange(client.get().uri(path).exchange()
                .expectBody().returnResult());
        response.requireStatus(200);
        String actualType = response.mediaType() == null
                ? null : response.mediaType().getType() + "/" + response.mediaType().getSubtype();
        require(expectedMediaTypes.contains(actualType),
                mode + " served " + path + " as " + response.mediaType());
        require(java.util.Arrays.equals(readClasspath(classpath), response.body()),
                mode + " did not serve exact packaged bytes for " + path);
    }

    private void startLiveSocket(WebHandler handler) {
        socketAdapter = new HttpWebHandlerAdapter(handler);
        socketAdapter.afterPropertiesSet();
        server = HttpServer.create()
                .host("127.0.0.1")
                .port(0)
                .handle(new ReactorHttpHandlerAdapter(socketAdapter))
                .bindNow(Duration.ofSeconds(10));
        runtimeOrigin = URI.create("http://127.0.0.1:" + server.port());
    }

    private void probeLiveSocket() {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).build();
        try {
            HttpResponse<byte[]> shell = http.send(
                    HttpRequest.newBuilder(runtimeOrigin.resolve("/")).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            require(shell.statusCode() == 200
                            && java.util.Arrays.equals(packagedIndex, shell.body()),
                    "The live WebFlux socket did not stream the packaged shell");
            HttpResponse<byte[]> anonymousApi = http.send(
                    HttpRequest.newBuilder(runtimeOrigin.resolve("/api/groups"))
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            require(anonymousApi.statusCode() == 401,
                    "The live WebFlux socket exposed the API anonymously");
        } catch (IOException failure) {
            throw new IllegalStateException("The live packaged runtime probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The live packaged runtime probe was interrupted", failure);
        }
    }

    private void assertUnobscuredLayout(Map<String, Object> snapshot, String viewport) {
        require(!booleanValue(snapshot.get("horizontalOverflow")),
                viewport + " layout has horizontal overflow");
        require(number(snapshot, "overlapCount") == 0,
                viewport + " layout has overlapping visible controls");
        require(number(snapshot, "clippedControlCount") == 0,
                viewport + " layout has horizontally clipped controls");
        require(number(snapshot, "visibleControls") > 0,
                viewport + " layout has no usable controls");
    }

    private void requireSnapshot() {
        require(liveSnapshot != null,
                "The current packaged bundle was not observed in Chrome");
    }

    private void writeCurrentRunEvidence() {
        Path root = repositoryRoot();
        Path output = root.resolve("acceptance-tests/target/req-web-020/current-run.json");
        try {
            Files.createDirectories(output.getParent());
            Map<String, Object> report = new LinkedHashMap<>();
            report.put("schema", "req-web-020-packaged-runtime-evidence-v1");
            report.put("requirement", "REQ-WEB-020");
            report.put("baselineId", "BL-REQWEB020-FORGE-TEMPLATE-v1");
            report.put("baselineReceiptSha256",
                    "f067499fe6342be3a9d05d6596aad6df1bcf570f55afe0c2fe54b9f692166d61");
            report.put("generatedAt", Instant.now().toString());
            report.put("status", "implemented-not-e2e-validated");
            report.put("fixtureBoundary", "controlled same-origin HAL plus labelled test-only memory bearer");
            report.put("packagedIndexSha256",
                    packagedIndex == null ? "unavailable" : sha256(packagedIndex));
            report.put("packagedBundleSha256",
                    packagedBundle == null ? "unavailable" : sha256(packagedBundle));
            report.put("scriptPath", scriptPath == null ? "unavailable" : scriptPath);
            report.put("stylePath", stylePath == null ? "unavailable" : stylePath);
            report.put("browser", browser == null ? "unavailable" : browser.product());
            report.put("browserMode", "headless=new via Chrome DevTools Protocol");
            report.put("localAndOidcSecurityProbeCount", securityProbeCount);
            report.put("fixtureRequestCount", fixtureRequests.size());
            report.put("authorizedFixtureRequestCount", fixtureRequests.stream()
                    .filter(FixtureRequest::authorizationValid).count());
            report.put("reloadLostBearer", reloadLostBearer);
            report.put("closeLostBearer", closeLostBearer);
            report.put("checks", Map.copyOf(evidence));
            report.put("limitations", List.of(
                    "HAL responses and principal admission are controlled fixture behavior.",
                    "The test-only bearer replacement is applied only to Chrome's served copy; packaged bytes remain unchanged.",
                    "Real token issuance, real backend authorization, deployment TLS, and assistive-technology sessions are not E2E validated."));
            Files.writeString(output,
                    JSON.writerWithDefaultPrettyPrinter().writeValueAsString(report) + "\n",
                    StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new IllegalStateException("Current-run acceptance evidence could not be written", failure);
        }
    }

    private static Path repositoryRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        if (Files.isRegularFile(current.resolve("pom.xml"))
                && Files.isDirectory(current.resolve("acceptance-tests"))) {
            return current;
        }
        Path parent = current.getParent();
        if (parent != null && Files.isRegularFile(parent.resolve("pom.xml"))
                && Files.isDirectory(parent.resolve("acceptance-tests"))) {
            return parent;
        }
        throw new IllegalStateException("Repository root is unavailable");
    }

    private static byte[] readClasspath(String path) {
        ClassPathResource resource = new ClassPathResource(path);
        try (InputStream input = resource.getInputStream()) {
            return input.readAllBytes();
        } catch (IOException failure) {
            throw new IllegalStateException("Packaged classpath resource is unavailable: " + path,
                    failure);
        }
    }

    private static String extractPath(
            Pattern pattern, String shell, String description) {
        Matcher matcher = pattern.matcher(shell);
        require(matcher.find(), "Packaged index lacks its " + description);
        String result = matcher.group(1);
        require(!matcher.find(), "Packaged index contains multiple " + description + " references");
        return result;
    }

    private static Map<String, Object> jsonMap(byte[] bytes) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> value = JSON.readValue(bytes, Map.class);
            return value;
        } catch (Exception failure) {
            throw new IllegalStateException("Packaged JSON resource is invalid", failure);
        }
    }

    private static Exchange exchange(EntityExchangeResult<byte[]> result) {
        return new Exchange(
                result.getStatus().value(),
                result.getResponseHeaders().getContentType(),
                Objects.requireNonNullElseGet(result.getResponseBody(), () -> new byte[0]));
    }

    private static boolean compatible(MediaType actual, MediaType expected) {
        return actual != null && (actual.isCompatibleWith(expected)
                || expected.isCompatibleWith(actual));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        if (!(value instanceof Map<?, ?>)) {
            throw new AssertionError("Expected a map but observed " + value);
        }
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object value) {
        if (!(value instanceof List<?>)) {
            throw new AssertionError("Expected a list but observed " + value);
        }
        return (List<Object>) value;
    }

    private static List<Map<String, Object>> listOfMaps(Object value) {
        return list(value).stream().map(ReqWeb020PackagedRuntimeHarness::map).toList();
    }

    private static List<String> stringList(Map<String, Object> value, String key) {
        return list(value.get(key)).stream().map(String::valueOf).toList();
    }

    private static String string(Map<String, Object> value, String key) {
        Object actual = value.get(key);
        return actual == null ? "" : String.valueOf(actual);
    }

    private static long number(Map<String, Object> value, String key) {
        Object actual = value.get(key);
        if (!(actual instanceof Number number)) {
            throw new AssertionError("Expected numeric " + key + " but observed " + actual);
        }
        return number.longValue();
    }

    private static double doubleValue(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        String text = String.valueOf(value).replace("px", "");
        return Double.parseDouble(text);
    }

    private static boolean booleanValue(Object value) {
        return Boolean.TRUE.equals(value);
    }

    private static String sha256(byte[] value) {
        try {
            return java.util.HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }

    private static Exception preserve(Exception original, Exception additional) {
        if (original == null) {
            return additional;
        }
        original.addSuppressed(additional);
        return original;
    }

    private enum FixtureState {
        LIVE,
        LOADING,
        EMPTY,
        OFFLINE,
        TRUNCATED
    }

    private record FixtureRequest(
            HttpMethod method,
            String pathAndQuery,
            boolean authorizationPresent,
            boolean authorizationValid) {
    }

    private record Exchange(int status, MediaType mediaType, byte[] body) {
        void requireStatus(int expected) {
            require(status == expected,
                    "Expected HTTP " + expected + " but observed " + status);
        }

        void requireCompatibleMediaType(MediaType expected) {
            require(compatible(mediaType, expected),
                    "Expected media type compatible with " + expected
                            + " but observed " + mediaType);
        }
    }

    private record BrowserRequest(
            String url,
            String path,
            String method,
            boolean authorizationPresent) {
    }

    /** Dependency-free Chrome DevTools Protocol client used only by acceptance. */
    private static final class CdpBrowser implements WebSocket.Listener, AutoCloseable {

        private static final String TOKEN_MARKER =
                "var e=null;function t(){return e}";
        private static final String TOKEN_REPLACEMENT =
                "var e=\"" + TEST_BEARER + "\";function t(){return e}";
        private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(15);
        private static final String SNAPSHOT_EXPRESSION = """
                (async () => {
                  await document.fonts.ready;
                  const visible = (element) => {
                    const style = getComputedStyle(element);
                    const box = element.getBoundingClientRect();
                    return style.display !== 'none' && style.visibility !== 'hidden'
                      && Number(style.opacity) > 0 && box.width > 0 && box.height > 0;
                  };
                  const controls = [...document.querySelectorAll(
                    'a[href],button,input,select,textarea,[tabindex]')].filter(visible);
                  const boxes = controls.map((element) => {
                    const box = element.getBoundingClientRect();
                    return { element, x: box.x, y: box.y, right: box.right,
                      bottom: box.bottom, width: box.width, height: box.height };
                  });
                  let overlaps = 0;
                  for (let left = 0; left < boxes.length; left += 1) {
                    for (let right = left + 1; right < boxes.length; right += 1) {
                      const a = boxes[left]; const b = boxes[right];
                      if (a.bottom <= 0 || a.y >= innerHeight || b.bottom <= 0 || b.y >= innerHeight) continue;
                      const width = Math.max(0, Math.min(a.right, b.right) - Math.max(a.x, b.x));
                      const height = Math.max(0, Math.min(a.bottom, b.bottom) - Math.max(a.y, b.y));
                      if (width * height > 4) overlaps += 1;
                    }
                  }
                  const clipped = boxes.filter((box) => box.x < -0.5 || box.right > innerWidth + 0.5).length;
                  const parseColor = (value) => {
                    const match = value.match(/rgba?\\(([^)]+)\\)/);
                    if (!match) return null;
                    const parts = match[1].split(/[ ,/]+/).filter(Boolean).map(Number);
                    return { r: parts[0], g: parts[1], b: parts[2], a: parts[3] ?? 1 };
                  };
                  const composite = (front, back) => {
                    const alpha = front.a + back.a * (1 - front.a);
                    return { r: (front.r * front.a + back.r * back.a * (1 - front.a)) / alpha,
                      g: (front.g * front.a + back.g * back.a * (1 - front.a)) / alpha,
                      b: (front.b * front.a + back.b * back.a * (1 - front.a)) / alpha, a: alpha };
                  };
                  const background = (element) => {
                    const layers = []; let current = element;
                    while (current) {
                      const color = parseColor(getComputedStyle(current).backgroundColor);
                      if (color && color.a > 0) layers.push(color);
                      current = current.parentElement;
                    }
                    let result = { r: 255, g: 255, b: 255, a: 1 };
                    for (const layer of layers.reverse()) result = composite(layer, result);
                    return result;
                  };
                  const luminance = (color) => {
                    const channel = (value) => { const n = value / 255;
                      return n <= .04045 ? n / 12.92 : ((n + .055) / 1.055) ** 2.4; };
                    return .2126 * channel(color.r) + .7152 * channel(color.g) + .0722 * channel(color.b);
                  };
                  const contrast = (element) => {
                    const back = background(element);
                    const front = composite(parseColor(getComputedStyle(element).color), back);
                    const a = luminance(front); const b = luminance(back);
                    return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
                  };
                  const contrastElements = [
                    '.brand-copy strong', '.page-heading h1', '.page-description',
                    '.entity-title--link', '.planned-token', '.capability-copy'
                  ].map((selector) => document.querySelector(selector)).filter((element) => element && visible(element));
                  const ratios = contrastElements.map(contrast);
                  const headings = [...document.querySelectorAll('h1,h2,h3,h4,h5,h6')]
                    .filter(visible).map((element) => Number(element.tagName.slice(1)));
                  let headingViolations = 0;
                  for (let index = 1; index < headings.length; index += 1) {
                    if (headings[index] > headings[index - 1] + 1) headingViolations += 1;
                  }
                  const bodyText = document.body.innerText.replace(/\\s+/g, ' ').trim();
                  const planned = [...document.querySelectorAll('.capability-item')];
                  const view = document.querySelector('.view-region');
                  const pageHeading = document.querySelector('.page-heading');
                  const catalogSection = document.querySelector('.catalog-section');
                  const groupMarker = document.querySelector('.entity-marker--group');
                  const repositoryMarker = document.querySelector('.entity-marker--repository');
                  return {
                    url: location.href,
                    bodyText,
                    h1: document.querySelector('h1')?.innerText ?? '',
                    headers: document.querySelectorAll('header').length,
                    mains: document.querySelectorAll('main').length,
                    navLabels: [...document.querySelectorAll('nav')].map((node) => node.getAttribute('aria-label')),
                    globalNavigationText: document.querySelector('.global-navigation')?.innerText ?? '',
                    breadcrumbsText: document.querySelector('.breadcrumbs')?.innerText.replace(/\\s+/g, ' ').trim() ?? '',
                    progressIndicators: document.querySelectorAll('.loading-status[role="status"]').length,
                    retryButtons: [...document.querySelectorAll('button')].filter((node) => /retry/i.test(node.innerText)).length,
                    plannedCount: planned.length,
                    plannedLabels: planned.map((node) => node.textContent.replace(/\\s+/g, ' ').trim()),
                    plannedEnabledControls: planned.flatMap((node) => [...node.querySelectorAll('a[href],button:not(:disabled),input:not(:disabled)')]).length,
                    searchDisabled: document.querySelector('#global-search')?.disabled === true,
                    linkCards: document.querySelectorAll('.entity-card[href]').length,
                    groupLinkCards: document.querySelectorAll('.entity-card--group[href]').length,
                    repositoryLinkCards: document.querySelectorAll('.entity-card--repository[href]').length,
                    buttonCount: document.querySelectorAll('.view-region button').length,
                    headingOrderViolations: headingViolations,
                    minimumContrast: ratios.length ? Math.min(...ratios) : 0,
                    horizontalOverflow: document.documentElement.scrollWidth > innerWidth || document.body.scrollWidth > innerWidth,
                    overlapCount: overlaps,
                    clippedControlCount: clipped,
                    visibleControls: controls.length,
                    loginControls: document.querySelectorAll('input[type="password"],form[action*="login" i],[href*="login" i],[href*="sign-in" i]').length,
                    formCount: document.querySelectorAll('form').length,
                    passwordInputs: document.querySelectorAll('input[type="password"]').length,
                    forbiddenVanillaLinks: [...document.querySelectorAll('a[href]')].filter((node) => /(?:governance|policy|pull-requests?)/i.test(node.getAttribute('href') ?? '')).length,
                    resourceUrls: performance.getEntriesByType('resource').map((entry) => entry.name),
                    visual: {
                      bodyBackgroundImage: getComputedStyle(document.body).backgroundImage,
                      pageHeadingShadow: pageHeading ? getComputedStyle(pageHeading).boxShadow : 'none',
                      catalogSectionShadow: catalogSection ? getComputedStyle(catalogSection).boxShadow : 'none',
                      pageHeadingRadius: pageHeading ? getComputedStyle(pageHeading).borderRadius : '0px',
                      catalogSectionRadius: catalogSection ? getComputedStyle(catalogSection).borderRadius : '0px',
                      pageTitleSize: Number.parseFloat(getComputedStyle(document.querySelector('.page-heading h1')).fontSize),
                      groupMarkerColor: groupMarker ? getComputedStyle(groupMarker).color + getComputedStyle(groupMarker).backgroundColor : '',
                      repositoryMarkerColor: repositoryMarker ? getComputedStyle(repositoryMarker).color + getComputedStyle(repositoryMarker).backgroundColor : ''
                    }
                  };
                })()
                """;

        private final HttpClient http = HttpClient.newHttpClient();
        private final Process process;
        private final Path profile;
        private final int debuggingPort;
        private final String targetId;
        private final String product;
        private final String expectedBundleSha256;
        private final AtomicLong ids = new AtomicLong();
        private final Map<Long, CompletableFuture<Map<String, Object>>> pending =
                new ConcurrentHashMap<>();
        private final List<BrowserRequest> requests = new CopyOnWriteArrayList<>();
        private final List<String> resourceUrls = new CopyOnWriteArrayList<>();
        private final List<String> failures = new CopyOnWriteArrayList<>();
        private final ExecutorService events = Executors.newVirtualThreadPerTaskExecutor();
        private final StringBuilder fragmentedText = new StringBuilder();
        private volatile WebSocket socket;
        private volatile boolean injectBearer;
        private volatile boolean setCookieObserved;
        private volatile boolean lastBundleResponseInjected;
        private volatile int injectedResponseCount;
        private volatile int exactResponseCount;
        private volatile int injectionCount;
        private volatile String lastOriginalBundleSha256;

        private CdpBrowser(
                Process process,
                Path profile,
                int debuggingPort,
                String targetId,
                String product,
                String expectedBundleSha256) {
            this.process = process;
            this.profile = profile;
            this.debuggingPort = debuggingPort;
            this.targetId = targetId;
            this.product = product;
            this.expectedBundleSha256 = expectedBundleSha256;
        }

        static CdpBrowser launch(String expectedBundleSha256) {
            Path profile = null;
            Process process = null;
            try {
                profile = Files.createTempDirectory("req-web-020-chrome-");
                String chrome = Files.isExecutable(Path.of("/usr/bin/google-chrome-stable"))
                        ? "/usr/bin/google-chrome-stable"
                        : System.getenv("CHROME_BIN");
                require(chrome != null && Files.isExecutable(Path.of(chrome)),
                        "Google Chrome is unavailable for REQ-WEB-020");
                process = new ProcessBuilder(
                        chrome,
                        "--headless=new",
                        "--no-sandbox",
                        "--disable-dev-shm-usage",
                        "--disable-background-networking",
                        "--disable-component-update",
                        "--disable-default-apps",
                        "--disable-domain-reliability",
                        "--disable-features=Translate,OptimizationHints,MediaRouter",
                        "--disable-sync",
                        "--metrics-recording-only",
                        "--no-first-run",
                        "--no-default-browser-check",
                        "--force-color-profile=srgb",
                        "--remote-debugging-port=0",
                        "--user-data-dir=" + profile,
                        "about:blank")
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .start();
                int port = waitForDebuggingPort(profile, process);
                HttpClient http = HttpClient.newHttpClient();
                Map<String, Object> version = getJson(http,
                        URI.create("http://127.0.0.1:" + port + "/json/version"), "GET");
                String blank = URLEncoder.encode("about:blank", StandardCharsets.UTF_8);
                Map<String, Object> target = getJson(http,
                        URI.create("http://127.0.0.1:" + port + "/json/new?" + blank), "PUT");
                CdpBrowser browser = new CdpBrowser(
                        process,
                        profile,
                        port,
                        String.valueOf(target.get("id")),
                        String.valueOf(version.get("Browser")),
                        expectedBundleSha256);
                browser.socket = http.newWebSocketBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .buildAsync(URI.create(String.valueOf(target.get("webSocketDebuggerUrl"))),
                                browser)
                        .get(10, TimeUnit.SECONDS);
                browser.enable();
                return browser;
            } catch (Exception failure) {
                if (process != null) {
                    process.destroyForcibly();
                }
                deleteRecursively(profile);
                throw new IllegalStateException("Chrome could not start for REQ-WEB-020", failure);
            }
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(
                WebSocket webSocket, CharSequence data, boolean last) {
            String complete = null;
            synchronized (fragmentedText) {
                fragmentedText.append(data);
                if (last) {
                    complete = fragmentedText.toString();
                    fragmentedText.setLength(0);
                }
            }
            if (complete != null) {
                handleMessage(complete);
            }
            webSocket.request(1);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            failures.add("CDP WebSocket error: " + error.getClass().getSimpleName());
            pending.values().forEach(future -> future.completeExceptionally(error));
        }

        void setBearerInjection(boolean enabled) {
            injectBearer = enabled;
        }

        void setViewport(int width, int height, boolean mobile) {
            command("Emulation.setDeviceMetricsOverride", Map.of(
                    "width", width,
                    "height", height,
                    "deviceScaleFactor", 1,
                    "mobile", mobile,
                    "screenWidth", width,
                    "screenHeight", height));
        }

        void navigate(String url, String readyText) {
            command("Page.navigate", Map.of("url", url));
            waitFor(() -> Boolean.TRUE.equals(evaluate("document.readyState === 'complete'")),
                    "document readiness");
            waitForText(readyText);
        }

        void reload() {
            command("Page.reload", Map.of("ignoreCache", true));
            waitFor(() -> Boolean.TRUE.equals(evaluate("document.readyState === 'complete'")),
                    "document reload");
        }

        void waitForText(String text) {
            String quoted;
            try {
                quoted = JSON.writeValueAsString(text);
            } catch (Exception failure) {
                throw new IllegalStateException("Browser text could not be quoted", failure);
            }
            waitFor(() -> Boolean.TRUE.equals(evaluate(
                    "document.body?.innerText.includes(" + quoted + ")")),
                    "text " + text);
        }

        void clickEntity(String label) {
            String quoted;
            try {
                quoted = JSON.writeValueAsString(label);
            } catch (Exception failure) {
                throw new IllegalStateException("Entity label could not be quoted", failure);
            }
            Object clicked = evaluate("""
                    (() => {
                      const label = %s;
                      const target = [...document.querySelectorAll('.entity-title--link')]
                        .find((element) => element.textContent.trim() === label);
                      if (!target) return false;
                      target.closest('.entity-card')?.click();
                      return true;
                    })()
                    """.formatted(quoted));
            require(Boolean.TRUE.equals(clicked), "Chrome could not activate entity " + label);
        }

        Map<String, Object> snapshot() {
            assertHealthy();
            return map(evaluate(SNAPSHOT_EXPRESSION));
        }

        Map<String, Object> storageSnapshot() {
            return map(evaluate("""
                    (async () => ({
                      localStorageKeys: Object.keys(localStorage),
                      sessionStorageKeys: Object.keys(sessionStorage),
                      indexedDatabases: indexedDB.databases ? await indexedDB.databases() : [],
                      cacheKeys: 'caches' in window ? await caches.keys() : [],
                      serviceWorkers: navigator.serviceWorker
                        ? await navigator.serviceWorker.getRegistrations().then((items) => items.map((item) => item.scope))
                        : [],
                      cookie: document.cookie
                    }))()
                    """));
        }

        void focusFirstEntity() {
            require(Boolean.TRUE.equals(evaluate("""
                    (() => {
                      const target = document.querySelector('.entity-card--linked');
                      if (!target) return false;
                      target.focus();
                      return document.activeElement === target;
                    })()
                    """)), "Chrome could not focus the first live entity link");
        }

        Map<String, Object> focusStyle() {
            return map(evaluate("""
                    (() => {
                      const style = getComputedStyle(document.activeElement);
                      return { outlineStyle: style.outlineStyle, boxShadow: style.boxShadow };
                    })()
                    """));
        }

        void pressEnter() {
            command("Input.dispatchKeyEvent", Map.of(
                    "type", "rawKeyDown", "key", "Enter", "code", "Enter",
                    "windowsVirtualKeyCode", 13));
            command("Input.dispatchKeyEvent", Map.of(
                    "type", "keyUp", "key", "Enter", "code", "Enter",
                    "windowsVirtualKeyCode", 13));
        }

        Map<String, Object> firstEntityHoverStyle() {
            return map(evaluate("""
                    (() => {
                      const target = document.querySelector('.entity-card--linked');
                      const style = getComputedStyle(target);
                      const box = target.getBoundingClientRect();
                      return { boxShadow: style.boxShadow, transform: style.transform,
                        borderColor: style.borderColor, x: box.x + box.width / 2,
                        y: box.y + box.height / 2 };
                    })()
                    """));
        }

        void hoverFirstEntity() {
            Map<String, Object> style = firstEntityHoverStyle();
            command("Input.dispatchMouseEvent", Map.of(
                    "type", "mouseMoved",
                    "x", doubleValue(style.get("x")),
                    "y", doubleValue(style.get("y"))));
            sleep(250);
        }

        String product() {
            return product;
        }

        List<BrowserRequest> requests() {
            return List.copyOf(requests);
        }

        List<String> resourceUrls() {
            return List.copyOf(resourceUrls);
        }

        boolean setCookieObserved() {
            return setCookieObserved;
        }

        boolean lastBundleResponseInjected() {
            return lastBundleResponseInjected;
        }

        int injectedResponseCount() {
            return injectedResponseCount;
        }

        int injectionCount() {
            return injectionCount;
        }

        String lastOriginalBundleSha256() {
            return lastOriginalBundleSha256;
        }

        @Override
        public void close() {
            try {
                if (socket != null) {
                    socket.abort();
                }
            } finally {
                events.shutdownNow();
                process.destroy();
                try {
                    if (!process.waitFor(5, TimeUnit.SECONDS)) {
                        process.destroyForcibly();
                        process.waitFor(5, TimeUnit.SECONDS);
                    }
                } catch (InterruptedException failure) {
                    Thread.currentThread().interrupt();
                    process.destroyForcibly();
                }
                deleteRecursively(profile);
            }
        }

        private void enable() {
            command("Page.enable", Map.of());
            command("Runtime.enable", Map.of());
            command("Network.enable", Map.of());
            command("Network.setCacheDisabled", Map.of("cacheDisabled", true));
            command("Fetch.enable", Map.of("patterns", List.of(Map.of(
                    "urlPattern", "*/app/assets/*.js",
                    "resourceType", "Script",
                    "requestStage", "Response"))));
        }

        private void handleMessage(String raw) {
            try {
                Map<String, Object> message = jsonMap(raw.getBytes(StandardCharsets.UTF_8));
                Object idValue = message.get("id");
                if (idValue instanceof Number number) {
                    CompletableFuture<Map<String, Object>> future =
                            pending.remove(number.longValue());
                    if (future != null) {
                        future.complete(message);
                    }
                    return;
                }
                String method = String.valueOf(message.get("method"));
                Map<String, Object> params = message.get("params") instanceof Map<?, ?>
                        ? map(message.get("params")) : Map.of();
                switch (method) {
                    case "Fetch.requestPaused" -> events.submit(
                            () -> handlePausedResponse(params));
                    case "Network.requestWillBeSent" -> recordRequest(params);
                    case "Network.responseReceived" -> recordResponse(params);
                    case "Runtime.exceptionThrown" -> failures.add(
                            "Chrome runtime exception");
                    default -> {
                    }
                }
            } catch (Exception failure) {
                failures.add("CDP message failure: " + failure.getClass().getSimpleName());
            }
        }

        private void handlePausedResponse(Map<String, Object> params) {
            String requestId = String.valueOf(params.get("requestId"));
            try {
                Map<String, Object> request = map(params.get("request"));
                String url = String.valueOf(request.get("url"));
                Number status = (Number) params.get("responseStatusCode");
                Map<String, Object> bodyResult = command(
                        "Fetch.getResponseBody", Map.of("requestId", requestId));
                String encodedBody = String.valueOf(bodyResult.get("body"));
                boolean base64Encoded = Boolean.TRUE.equals(bodyResult.get("base64Encoded"));
                byte[] original = base64Encoded
                        ? Base64.getDecoder().decode(encodedBody)
                        : encodedBody.getBytes(StandardCharsets.UTF_8);
                lastOriginalBundleSha256 = sha256(original);
                requireEquals(expectedBundleSha256, lastOriginalBundleSha256,
                        "Chrome intercepted another JavaScript bundle than the packaged resource");

                byte[] served = original;
                int replacements = 0;
                if (injectBearer) {
                    String source = new String(original, StandardCharsets.UTF_8);
                    int first = source.indexOf(TOKEN_MARKER);
                    int last = source.lastIndexOf(TOKEN_MARKER);
                    require(first >= 0 && first == last,
                            "The current bundle lacks exactly one module-local bearer marker");
                    served = source.replace(TOKEN_MARKER, TOKEN_REPLACEMENT)
                            .getBytes(StandardCharsets.UTF_8);
                    replacements = 1;
                    injectedResponseCount++;
                    injectionCount++;
                    lastBundleResponseInjected = true;
                } else {
                    exactResponseCount++;
                    lastBundleResponseInjected = false;
                }

                List<Map<String, Object>> headers = new ArrayList<>();
                for (Object rawHeader : list(params.get("responseHeaders"))) {
                    Map<String, Object> header = map(rawHeader);
                    String name = String.valueOf(header.get("name"));
                    if (!name.equalsIgnoreCase(HttpHeaders.CONTENT_LENGTH)
                            && !name.equalsIgnoreCase(HttpHeaders.CONTENT_ENCODING)
                            && !name.equalsIgnoreCase(HttpHeaders.TRANSFER_ENCODING)) {
                        headers.add(Map.of("name", name,
                                "value", String.valueOf(header.get("value"))));
                    }
                }
                headers.add(Map.of("name", HttpHeaders.CONTENT_LENGTH,
                        "value", String.valueOf(served.length)));
                command("Fetch.fulfillRequest", Map.of(
                        "requestId", requestId,
                        "responseCode", status == null ? 200 : status.intValue(),
                        "responseHeaders", headers,
                        "body", Base64.getEncoder().encodeToString(served)));
                require(replacements == 0 || replacements == 1,
                        "Unexpected bearer replacement count");
                resourceUrls.add(url);
            } catch (Exception failure) {
                failures.add("Bundle interception failed: " + failure.getMessage());
                try {
                    command("Fetch.failRequest", Map.of(
                            "requestId", requestId,
                            "errorReason", "Failed"));
                } catch (Exception ignored) {
                    // The original interception failure is the acceptance finding.
                }
            }
        }

        private void recordRequest(Map<String, Object> params) {
            Map<String, Object> request = map(params.get("request"));
            String url = String.valueOf(request.get("url"));
            URI uri;
            try {
                uri = URI.create(url);
            } catch (IllegalArgumentException ignored) {
                return;
            }
            Map<String, Object> headers = request.get("headers") instanceof Map<?, ?>
                    ? map(request.get("headers")) : Map.of();
            boolean authorization = headers.keySet().stream()
                    .anyMatch(name -> name.equalsIgnoreCase(HttpHeaders.AUTHORIZATION));
            requests.add(new BrowserRequest(
                    url,
                    uri.getPath() == null ? "" : uri.getPath(),
                    String.valueOf(request.get("method")),
                    authorization));
            if ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) {
                resourceUrls.add(url);
            }
        }

        private void recordResponse(Map<String, Object> params) {
            Map<String, Object> response = map(params.get("response"));
            Map<String, Object> headers = response.get("headers") instanceof Map<?, ?>
                    ? map(response.get("headers")) : Map.of();
            if (headers.keySet().stream().anyMatch(
                    name -> name.equalsIgnoreCase(HttpHeaders.SET_COOKIE))) {
                setCookieObserved = true;
            }
        }

        private Map<String, Object> command(
                String method, Map<String, Object> params) {
            assertHealthy();
            long id = ids.incrementAndGet();
            CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
            pending.put(id, future);
            try {
                String payload = JSON.writeValueAsString(Map.of(
                        "id", id, "method", method, "params", params));
                socket.sendText(payload, true).join();
                Map<String, Object> response = future.get(
                        COMMAND_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
                if (response.containsKey("error")) {
                    throw new IllegalStateException(
                            "CDP " + method + " failed: " + response.get("error"));
                }
                return response.get("result") instanceof Map<?, ?>
                        ? map(response.get("result")) : Map.of();
            } catch (TimeoutException failure) {
                throw new IllegalStateException("CDP command timed out: " + method, failure);
            } catch (Exception failure) {
                if (failure instanceof IllegalStateException state) {
                    throw state;
                }
                throw new IllegalStateException("CDP command failed: " + method, failure);
            } finally {
                pending.remove(id);
            }
        }

        private Object evaluate(String expression) {
            Map<String, Object> result = command("Runtime.evaluate", Map.of(
                    "expression", expression,
                    "awaitPromise", true,
                    "returnByValue", true,
                    "userGesture", true));
            if (result.containsKey("exceptionDetails")) {
                throw new IllegalStateException(
                        "Chrome evaluation failed: " + result.get("exceptionDetails"));
            }
            Map<String, Object> remote = map(result.get("result"));
            return remote.get("value");
        }

        private void waitFor(java.util.function.BooleanSupplier condition, String description) {
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            Throwable lastFailure = null;
            while (System.nanoTime() < deadline) {
                try {
                    if (condition.getAsBoolean()) {
                        assertHealthy();
                        return;
                    }
                } catch (RuntimeException failure) {
                    lastFailure = failure;
                }
                sleep(75);
            }
            throw new IllegalStateException(
                    "Chrome timed out waiting for " + description, lastFailure);
        }

        private void assertHealthy() {
            if (!failures.isEmpty()) {
                throw new IllegalStateException("Chrome acceptance failure: " + failures.getFirst());
            }
            require(process.isAlive(), "Chrome exited before acceptance completed");
        }

        private static int waitForDebuggingPort(Path profile, Process process) {
            Path active = profile.resolve("DevToolsActivePort");
            long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
            while (System.nanoTime() < deadline) {
                if (!process.isAlive()) {
                    throw new IllegalStateException("Chrome exited before exposing DevTools");
                }
                try {
                    if (Files.isRegularFile(active)) {
                        return Integer.parseInt(Files.readAllLines(active).getFirst().trim());
                    }
                } catch (IOException | NumberFormatException ignored) {
                    // Chrome may still be writing the active-port file.
                }
                sleep(50);
            }
            throw new IllegalStateException("Chrome DevTools port did not become available");
        }

        private static Map<String, Object> getJson(
                HttpClient client, URI uri, String method) throws Exception {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .method(method, HttpRequest.BodyPublishers.noBody()).build();
            HttpResponse<byte[]> response = client.send(
                    request, HttpResponse.BodyHandlers.ofByteArray());
            require(response.statusCode() >= 200 && response.statusCode() < 300,
                    "Chrome DevTools HTTP returned " + response.statusCode());
            return jsonMap(response.body());
        }

        private static void sleep(long millis) {
            try {
                Thread.sleep(millis);
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Chrome acceptance was interrupted", failure);
            }
        }

        private static void deleteRecursively(Path root) {
            if (root == null || Files.notExists(root)) {
                return;
            }
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted((left, right) -> right.compareTo(left)).toList()) {
                    Files.deleteIfExists(path);
                }
            } catch (IOException ignored) {
                // Test-only browser profiles contain no retained acceptance evidence.
            }
        }
    }
}
