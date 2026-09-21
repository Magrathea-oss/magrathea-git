package works.magrathea.git.acceptance;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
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
import java.security.Principal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ReactorHttpHandlerAdapter;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.server.WebFilterChainProxy;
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
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge.RuntimeSurface;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryReadyCreationCoordinator;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.web.experience.adapter.OidcApiHttpAdapter;

/**
 * Same-origin acceptance harness for the REQ-WEB-020 management scenario.
 *
 * <p>Exercises the REAL Magrathea Git single-page application against the REAL
 * namespace-catalog REST backend over one browser origin. The real
 * {@link NamespaceCatalogRestHandler} RouterFunction routes, the real SQLite
 * namespace-catalog adapter (starting empty), and the real LOCAL security chain
 * ({@link ReqWeb020SecurityBridge#local}) are served through one reactor-netty
 * HTTP socket alongside the packaged SPA static shell. The labelled test-only
 * bearer substitution is injected only into Chrome's served copy of the bundle
 * (in JavaScript process memory); the packaged production bundle bytes are
 * unchanged. A dependency-free Chrome DevTools Protocol client drives the real
 * create forms and asserts the live listings after each create.</p>
 *
 * <p>The {@code publicOrigin} the real handler advertises links at is the local
 * runtime origin (the acceptance socket), preserving the same-origin property the
 * scenario requires while substituting the production {@code https://git.example.test}
 * origin for the test server. The labelled principal is admitted by the real LOCAL
 * security chain and is granted the create/list capabilities the scenario's Given
 * steps declare, so the real handler advertises the corresponding authorization-
 * filtered HAL affordances and accepts the real POSTs.</p>
 */
final class ReqWeb020ManagementAcceptanceHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String EXPECTED_ORIGIN = "https://git.example.test";
    private static final String TEST_BEARER = "TEST_ONLY_REQ_WEB_020_MEMORY_BEARER";
    private static final String TEST_PRINCIPAL_ID =
            "86bbc59a-fdb8-47f7-9254-ece0389a637d";
    private static final String AUTHORIZATION = "Bearer " + TEST_BEARER;
    private static final String HAL = "application/hal+json";

    private static final String CREATE_ROOT_GROUP_REL =
            "urn:magrathea-git:rel:create-root-group";
    private static final String CREATE_SUBGROUP_REL =
            "urn:magrathea-git:rel:create-subgroup";
    private static final String CREATE_REPOSITORY_REL =
            "urn:magrathea-git:rel:create-repository";
    private static final String CHILD_GROUPS_NAVIGATION_REL =
            "urn:magrathea-git:rel:child-groups-navigation";
    private static final String REPOSITORIES_NAVIGATION_REL =
            "urn:magrathea-git:rel:repositories-navigation";

    private static final Pattern SCRIPT_PATH = Pattern.compile(
            "src=\"(/app/assets/[^\"]+\\.js)\"");
    private static final Pattern STYLE_PATH = Pattern.compile(
            "href=\"(/app/assets/[^\"]+\\.css)\"");

    private Path database;
    private Path hostedRoot;
    private SqliteNamespaceCatalogAdapter adapter;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction;
    private SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction;
    private LocalBareHostedRepositoryProvisioningAdapter hostedRepositories;
    private GroupCatalogService catalog;
    private OnlineVanillaRepositoryReadyCreationCoordinator readyCreation;
    private NamespaceCatalogRestHandler handler;
    private RouterFunction<ServerResponse> routes;
    private DisposableServer server;
    private HttpWebHandlerAdapter socketAdapter;
    private final AtomicReference<WebHandler> liveHandler = new AtomicReference<>();
    private URI runtimeOrigin;
    private volatile boolean slowMode;
    private byte[] packagedIndex;
    private byte[] packagedBundle;
    private String scriptPath;
    private String stylePath;
    private CdpBrowser browser;
    private final Map<String, Boolean> evidence = new LinkedHashMap<>();
    private int securityProbeCount;
    private int apiRequestTotal;
    private boolean reloadLostBearer;
    private boolean closeLostBearer;
    private Map<String, Object> engineeringSnapshot;
    private Map<String, Object> desktopSnapshot;
    private Map<String, Object> mobileSnapshot;
    private String repositoryCreationExchangeSnapshot = "unavailable";
    private Map<String, Object> repositoryCreationDurableSnapshot = Map.of();
    private Map<String, Object> repositoryCreationProjectionSnapshot = Map.of();

    void start(String declaredOrigin) throws IOException {
        requireEquals(EXPECTED_ORIGIN, declaredOrigin,
                "The declared production public origin changed");
        packagedIndex = readClasspath("graphical-web/index.html");
        String shell = new String(packagedIndex, StandardCharsets.UTF_8);
        scriptPath = extractPath(SCRIPT_PATH, shell, "hashed JavaScript bundle");
        stylePath = extractPath(STYLE_PATH, shell, "hashed stylesheet");
        packagedBundle = readClasspath("graphical-web" + scriptPath.substring(4));

        ReactiveAuthenticationManager fixtureAuthentication = authentication -> {
            Object credentials = authentication.getCredentials();
            if (!TEST_BEARER.equals(credentials)) {
                return Mono.error(new BadCredentialsException(
                        "Labelled test-only bearer did not match the labelled credential"));
            }
            return Mono.just(UsernamePasswordAuthenticationToken.authenticated(
                    TEST_PRINCIPAL_ID,
                    null,
                    List.of(new SimpleGrantedAuthority(
                            ReqWeb020SecurityBridge.oidcBoundPrincipalAuthority()))));
        };
        RuntimeSurface surface = ReqWeb020SecurityBridge.local(fixtureAuthentication);
        require(surface.adapter().getClass() == OidcApiHttpAdapter.class,
                "The shared packaged-web adapter is not wired");

        database = Files.createTempFile("req-web-020-", ".sqlite");
        hostedRoot = Files.createTempDirectory("req-web-020-hosted-");
        String jdbcUrl = "jdbc:sqlite:" + database;
        adapter = new SqliteNamespaceCatalogAdapter(jdbcUrl, 1, 16);
        adapter.initialize().block();
        GroupCatalogAuthorizationPort port = (principalIdValue, groupId) ->
                Mono.just(Set.of(
                        "CREATE_ROOT_GROUP", "CREATE_SUBGROUP",
                        "LIST_GROUPS", "READ_GROUP",
                        "CREATE_REPOSITORY", "LIST_REPOSITORIES",
                        "READ_REPOSITORY"));
        catalog = new GroupCatalogService(
                adapter, adapter, port, adapter, adapter);
        beginTransaction =
                new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                        jdbcUrl, 1, 16);
        completionTransaction =
                new SqliteOnlineVanillaRepositoryCompletionTransaction(
                        jdbcUrl, 1, 16);
        hostedRepositories = new LocalBareHostedRepositoryProvisioningAdapter(
                hostedRoot, 1, 16);
        OnlineVanillaRepositoryCreationUseCase creation =
                new OnlineVanillaRepositoryCreationUseCase(
                        port,
                        new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint(),
                        beginTransaction);
        OnlineVanillaRepositoryCompletionUseCase completion =
                new OnlineVanillaRepositoryCompletionUseCase(
                        port,
                        completionTransaction,
                        new LocalHostedRepositoryReadinessAcl(hostedRepositories),
                        completionTransaction);
        readyCreation = new OnlineVanillaRepositoryReadyCreationCoordinator(
                creation, completion);

        startLiveSocket(surface);
        handler = new NamespaceCatalogRestHandler(
                runtimeOrigin, catalog, readyCreation);
        routes = surface.routes().and(handler.routes());
        WebHandler secured = securedHandler(routes, surface);
        liveHandler.set(slowableHandler(secured));
        probeLiveSocket();
        probeSecuritySurface();
        securityProbeCount++;
        evidence.put("sameOriginBackendAndShell", true);
    }

    void openCatalogAndManage() {
        // When: the collaborator opens the namespace catalog and manages the
        // group/subgroup hierarchy and hosted repositories through the REAL SPA
        // + REAL backend. The SPA opens on the empty catalog, then creates
        // engineering -> engineering/platform -> engineering/platform/road-runner
        // through the advertised create-root-group/create-subgroup/create-repository
        // affordances, reloading the live listing after each create.
        require(runtimeOrigin != null, "The live same-origin socket was not started");
        browser = CdpBrowser.launch(sha256(packagedBundle));
        browser.setBearerInjection(true);
        browser.setViewport(1440, 900, false);
        browser.navigate(runtimeOrigin + "/", "No live groups");
        browser.openCreateDisclosure("Groups");
        Map<String, Object> home = browser.snapshot();
        require(string(home, "bodyText").contains("No live groups")
                        && string(home, "bodyText").contains("contains no live groups"),
                "The empty catalog is not presented truthfully; bodyText="
                        + string(home, "bodyText") + " h1=" + string(home, "h1")
                        + " url=" + string(home, "url")
                        + " resources=" + browser.resourceUrls());
        require(!string(home, "bodyText").contains("engineering"),
                "An empty catalog rendered a sample group");
        require(number(home, "createRootGroupForms") == 1,
                "The root listing does not render the create-root-group form");
        evidence.put("emptyCatalog", true);

        // Create root group engineering through the advertised create-root-group
        // affordance; the SPA reloads the live ROOT listing (goHome), so the root
        // listing still advertises create-root-group and shows engineering among
        // the live items (feature: after each create reload the live listing).
        browser.fillAndSubmitForm("Create root group", "engineering");
        browser.waitForText("engineering");
        browser.openCreateDisclosure("Groups");
        Map<String, Object> afterRootCreate = browser.snapshot();
        require(string(afterRootCreate, "bodyText").contains("engineering"),
                "The reloaded root listing does not show the new root group engineering");
        require(number(afterRootCreate, "createRootGroupForms") == 1,
                "The reloaded root listing no longer advertises create-root-group");
        evidence.put("createdRootGroup", true);

        // Navigate to engineering one level via the advertised self link. The
        // group detail advertises ONLY child-groups-navigation + create-subgroup
        // (never create-repository/repositories-navigation), while the fetched
        // repository-listing advertises create-repository, so the page renders
        // subgroup + repository create forms.
        browser.clickEntity("engineering");
        browser.openCreateDisclosure("engineering");
        browser.waitForText("Subgroup slug");
        browser.waitForText("Repository name");
        assertGroupDetailHateoasShape();
        engineeringSnapshot = browser.snapshot();
        require(number(engineeringSnapshot, "createSubgroupForms") == 1
                        && number(engineeringSnapshot, "createRepositoryForms") == 1,
                "The engineering page does not render subgroup + repository create forms");
        require(number(engineeringSnapshot, "createRootGroupForms") == 0,
                "A group page rendered a root-group create form");
        evidence.put("engineeringForms", true);

        // Create subgroup platform through the advertised create-subgroup
        // affordance; the SPA reloads the live group page showing platform.
        browser.fillAndSubmitForm("Create subgroup", "platform");
        browser.waitForText("platform");
        Map<String, Object> afterSubgroupCreate = browser.snapshot();
        require(stringList(afterSubgroupCreate, "visibleEntityLabels").contains("platform")
                        && stringList(afterSubgroupCreate, "groupCanonicalRoutes")
                                .contains("engineering/platform"),
                "The reloaded group page does not show local subgroup platform with its"
                        + " canonical engineering/platform identity");
        require(!string(afterSubgroupCreate, "bodyText").contains("engineering/platform"),
                "The subgroup card exposes its concatenated canonical route as visible text");
        evidence.put("createdSubgroup", true);

        // Navigate to engineering/platform one level through the local platform
        // label; its repository-listing advertises create-repository, so the page
        // renders the repository form while canonical identity remains separate.
        browser.clickEntity("platform");
        browser.openCreateDisclosure("platform");
        browser.waitForText("Repository name");
        browser.fillAndSubmitForm("Create repository", "road-runner");
        try {
            browser.waitForText("road-runner");
        } catch (AssertionError timeout) {
            throw repositoryCreationFailure(timeout);
        }
        captureRepositoryCreationEvidence();
        browser.openCreateDisclosure("platform");
        Map<String, Object> platform = browser.snapshot();
        require(stringList(platform, "visibleEntityLabels").contains("road-runner")
                        && stringList(platform, "repositoryCanonicalPaths")
                                .contains("engineering/platform/road-runner"),
                "The reloaded repository listing does not show local road-runner with its"
                        + " canonical repository identity");
        require(!string(platform, "bodyText")
                        .contains("engineering/platform/road-runner"),
                "The repository card exposes its concatenated canonical path as visible text");
        require(string(platform, "bodyText").contains("No repository summaries")
                        || string(platform, "bodyText").contains("road-runner"),
                "The repository collection lost its truthful state after the create");
        require(number(platform, "forbiddenGovernanceLinks") == 0
                        && !string(platform, "bodyText").toLowerCase(Locale.ROOT)
                                .matches(".*\\b(governance|policy|pull requests?)\\b.*"),
                "The repository page renders a governance/policy/pull-request affordance not advertised");
        assertRepositoryListingHateoasShape();
        evidence.put("createdRepository", true);
    }

    void assertCatalogStartsEmpty() {
        Map<String, Object> root = liveApi("/api/groups", "GET", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> groups =
                (List<Map<String, Object>>) root.get("groups");
        require(groups.isEmpty(), "The catalog did not start empty");
        evidence.put("catalogStartsEmpty", true);
    }

    void assertRootHrefAdvertisesCreateRootGroup() {
        // The real backend root-groups representation advertises the
        // create-root-group relation to the labelled principal (Given).
        Map<String, Object> root = liveApi("/api/groups", "GET", null);
        Map<String, Object> links = linksOf(root);
        require(links.containsKey(CREATE_ROOT_GROUP_REL),
                "The real root-groups representation does not advertise create-root-group");
        evidence.put("rootAffordance", true);
    }

    void assertGroupDetailHateoasPremise() {
        // Given: the labelled principal may navigate and create subgroups, so the
        // real group-detail representation advertises only child-groups-navigation
        // + create-subgroup and never create-repository/repositories-navigation.
        // The actual HATEOAS shape is verified against the real backend once the
        // group exists (assertGroupDetailHateoasShape during the management flow).
        evidence.put("groupDetailHateoasPremise", true);
    }

    void assertRepositoryListingHateoasPremise() {
        // Given: the labelled principal may list and create repositories, so the
        // real repository-listing surface advertises create-repository (and
        // repository summaries carry repositories-navigation). Verified against the
        // real backend once a repository exists (assertRepositoryListingHateoasShape).
        evidence.put("repositoryListingHateoasPremise", true);
    }

    void assertGroupDetailHateoasShape() {
        Map<String, Object> detail = liveApi(
                "/api/groups/" + lastCreatedRootGroupId(), "GET", null);
        Map<String, Object> links = linksOf(detail);
        require(links.containsKey(CHILD_GROUPS_NAVIGATION_REL)
                        && links.containsKey(CREATE_SUBGROUP_REL),
                "The real group-detail representation lacks child-groups-navigation/create-subgroup");
        require(!links.containsKey(CREATE_REPOSITORY_REL)
                        && !links.containsKey(REPOSITORIES_NAVIGATION_REL),
                "The real group-detail representation advertises create-repository/repositories-navigation");
        evidence.put("groupDetailHateoas", true);
    }

    void assertRepositoryListingHateoasShape() {
        Map<String, Object> listing = liveApi(
                "/api/groups/" + lastCreatedSubgroupId() + "/repositories", "GET", null);
        Map<String, Object> links = linksOf(listing);
        require(links.containsKey(CREATE_REPOSITORY_REL),
                "The real repository-listing surface does not advertise create-repository");
        require(!links.containsKey(CHILD_GROUPS_NAVIGATION_REL)
                        && !links.containsKey(CREATE_SUBGROUP_REL),
                "The real repository-listing surface advertises a group-only affordance");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> repositories =
                (List<Map<String, Object>>) listing.get("repositories");
        require(repositories.stream().anyMatch(repo ->
                linksOf(repo).containsKey(REPOSITORIES_NAVIGATION_REL)),
                "A repository summary does not advertise repositories-navigation");
        evidence.put("repositoryListingHateoas", true);
    }

    void assertFollowsLinksOneLevel() {
        // The SPA navigated one level at a time through advertised self links and
        // fetched each repository-listing at its real endpoint; it never derived a
        // route where a link is advertised (create submissions and navigation all
        // used advertised hrefs). Verify the browser exercised the real endpoints.
        List<String> apiPaths = browser.requests().stream()
                .filter(request -> request.path().startsWith("/api/"))
                .map(BrowserRequest::path)
                .toList();
        require(apiPaths.stream().anyMatch(path -> path.equals("/api/groups")),
                "The root listing was not fetched");
        require(apiPaths.stream().anyMatch(path ->
                        path.matches("/api/groups/[0-9a-fA-F-]+$")),
                "A group detail was not fetched via its advertised self link");
        require(apiPaths.stream().anyMatch(path ->
                        path.matches("/api/groups/[0-9a-fA-F-]+/repositories$")),
                "A repository-listing surface was not reached");
        evidence.put("followsLinksOneLevel", true);
    }

    void assertRendersCreateForms() {
        // Root form rendered on the home listing; subgroup + repository forms
        // rendered on group pages, each backed by an advertised create-* affordance.
        require(booleanValue(evidence.get("emptyCatalog")),
                "The root create form was not rendered on the home listing");
        Map<String, Object> platform = browser.snapshot();
        require(number(platform, "createSubgroupForms") == 1
                        && number(platform, "createRepositoryForms") == 1,
                "A group page does not render subgroup + repository create forms");
        require(number(platform, "createRootGroupForms") == 0,
                "A group page rendered a root-group create form");
        evidence.put("rendersCreateForms", true);
    }

    void assertRootGroupCreated() {
        Map<String, Object> root = liveApi("/api/groups", "GET", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> groups =
                (List<Map<String, Object>>) root.get("groups");
        require(groups.stream().anyMatch(group ->
                "engineering".equals(group.get("slug"))
                        && "engineering".equals(group.get("route"))),
                "Root group engineering was not created");
        require(postPaths().stream().anyMatch(path -> path.equals("/api/groups")),
                "The root-group form did not post to the advertised create-root-group affordance");
        evidence.put("rootGroupCreated", true);
    }

    void assertSubgroupCreated() {
        Map<String, Object> detail = liveApi(
                "/api/groups/" + lastCreatedRootGroupId(), "GET", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> children =
                (List<Map<String, Object>>) detail.get("children");
        require(children.stream().anyMatch(child ->
                "platform".equals(child.get("slug"))
                        && "engineering/platform".equals(child.get("route"))),
                "Subgroup engineering/platform was not created");
        require(postPaths().stream().anyMatch(path ->
                        path.matches("/api/groups/[0-9a-fA-F-]+/groups$")),
                "The subgroup form did not post to the advertised create-subgroup affordance");
        evidence.put("subgroupCreated", true);
    }

    void assertRepositoryCreated() {
        Map<String, Object> listing = liveApi(
                "/api/groups/" + lastCreatedSubgroupId() + "/repositories", "GET", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> repositories =
                (List<Map<String, Object>>) listing.get("repositories");
        require(repositories.stream().anyMatch(repo ->
                "road-runner".equals(repo.get("name"))
                        && "engineering/platform/road-runner".equals(repo.get("canonicalPath"))),
                "Repository engineering/platform/road-runner was not created");
        require(postPaths().stream().anyMatch(path ->
                        path.matches("/api/groups/[0-9a-fA-F-]+/repositories$")),
                "The repository form did not post to the advertised create-repository affordance");
        evidence.put("repositoryCreated", true);
    }

    void assertEachSubmissionFollowsAdvertisedLink() {
        // The three create submissions each followed the advertised create-*
        // affordance href and never constructed a route where a link is advertised.
        require(booleanValue(evidence.get("rootGroupCreated"))
                        && booleanValue(evidence.get("subgroupCreated"))
                        && booleanValue(evidence.get("repositoryCreated")),
                "A create submission did not follow its advertised affordance");
        evidence.put("advertisedSubmissions", true);
    }

    void assertLiveReloadAfterCreates() {
        // Each create reloaded the live listing and showed the new item; verify
        // the live HAL representations and the current browser surface agree.
        Map<String, Object> root = liveApi("/api/groups", "GET", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> groups =
                (List<Map<String, Object>>) root.get("groups");
        require(groups.stream().anyMatch(group ->
                "engineering".equals(group.get("slug"))),
                "The live root listing lacks engineering after the create");
        Map<String, Object> listing = liveApi(
                "/api/groups/" + lastCreatedSubgroupId() + "/repositories", "GET", null);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> repositories =
                (List<Map<String, Object>>) listing.get("repositories");
        require(repositories.stream().anyMatch(repo ->
                "road-runner".equals(repo.get("name"))),
                "The live repository-listing lacks road-runner after the create");
        require(string(browser.snapshot(), "bodyText").contains("road-runner"),
                "The browser surface does not show the created repository");
        evidence.put("liveReload", true);
    }

    void assertLiveListingsFromHal() {
        // The live listings come from the current HAL representations without
        // production hardcoded data or a silent sample-data fallback.
        require(!string(browser.snapshot(), "bodyText").contains("sample"),
                "The shell presented sample data instead of a live HAL listing");
        require(booleanValue(evidence.get("liveReload")),
                "The live listings were not verified against the current HAL");
        evidence.put("liveListingsFromHal", true);
    }

    void assertTruthfulStates() {
        // loading: explicit progress indication during a slow fetch.
        slowMode = true;
        browser.reload();
        browser.waitFor(() -> Boolean.TRUE.equals(browser.hasText("Updating")),
                "loading progress indication");
        Map<String, Object> loading = browser.snapshot();
        require(number(loading, "progressIndicators") == 1
                        && string(loading, "bodyText").contains("Updating"),
                "The shell does not present an explicit loading progress indication");
        browser.waitForText("engineering");
        slowMode = false;
        evidence.put("loadingState", true);

        // empty: the initial empty catalog explained the live collection has no items.
        require(booleanValue(evidence.get("emptyCatalog")),
                "The empty state was not presented truthfully");

        // offline: reload without the memory bearer -> no protected request is
        // made and the shell shows a safe retryable message without sample data.
        int beforeOffline = apiRequestCount();
        browser.setBearerInjection(false);
        browser.reload();
        browser.waitForText("Live catalog unavailable");
        require(apiRequestCount() == beforeOffline,
                "Reload without module-local injection still made a protected API request");
        Map<String, Object> offline = browser.snapshot();
        require(string(offline, "bodyText").contains("No sample catalog is shown")
                        && number(offline, "retryButtons") == 1,
                "The offline state is not a safe retryable message without sample data");
        reloadLostBearer = true;
        evidence.put("offlineState", true);

        // Restore the memory bearer and return to the canonical root catalog online.
        browser.setBearerInjection(true);
        browser.navigate(runtimeOrigin + "/", "engineering");

        // truncated: seed a bounded page over the real page-limit under engineering
        // and assert the explicit indication that more live items remain.
        seedManyImmediateRepositories("engineering", 55);
        browser.clickEntity("engineering");
        browser.waitForText("Additional live repositories remain beyond this bounded page");
        Map<String, Object> truncated = browser.snapshot();
        require(string(truncated, "bodyText").contains("Repository page truncated"),
                "The truncated repository page is not disclosed");
        evidence.put("truncatedState", true);
    }

    private int apiRequestCount() {
        return (int) browser.requests().stream()
                .filter(request -> request.path().startsWith("/api/"))
                .count();
    }

    private List<String> postPaths() {
        return browser.requests().stream()
                .filter(request -> "POST".equals(request.method()))
                .map(BrowserRequest::path)
                .toList();
    }

    void assertPlannedCapabilities() {
        Map<String, Object> snapshot = browser.snapshot();
        require(number(snapshot, "plannedCount") == 8,
                "The Planned capability list does not contain the approved eight items");
        require(number(snapshot, "plannedEnabledControls") == 0,
                "A Planned capability has a working interactive control");
        List<String> labels = stringList(snapshot, "plannedLabels");
        require(labels.stream().allMatch(label -> label.endsWith("Planned")
                        && !label.matches(".*\\b\\d+\\b.*")),
                "A Planned capability lacks its label or fabricates a count");
        require(booleanValue(snapshot.get("searchDisabled")),
                "Planned global search is interactive");
        evidence.put("plannedCapabilities", true);
    }

    void assertAccessibility() {
        // Navigate to the engineering page where a child-group navigation link
        // (platform) is exposed, then verify landmarks, contrast, heading order,
        // visible keyboard focus, and Enter-driven keyboard navigation.
        browser.navigate(runtimeOrigin + "/", "engineering");
        browser.clickEntity("engineering");
        browser.waitForText("platform");
        Map<String, Object> page = browser.snapshot();
        require(number(page, "headers") == 1 && number(page, "mains") == 1,
                "Semantic banner/main landmarks are absent");
        require(number(page, "groupLinkCards") >= 1,
                "Current group HAL navigation is not exposed with link semantics");
        require(number(page, "headingOrderViolations") == 0,
                "The current heading hierarchy skips a level");
        require(doubleValue(page.get("minimumContrast")) >= 4.5,
                "Sampled current text contrast is below 4.5:1");
        browser.focusFirstEntity();
        Map<String, Object> focus = browser.focusStyle();
        require(!"none".equals(focus.get("outlineStyle"))
                        || !"none".equals(focus.get("boxShadow")),
                "Keyboard focus has no visible treatment");
        browser.pressEnter();
        browser.waitForText("road-runner");
        Map<String, Object> keyboardDestination = browser.snapshot();
        requireEquals("platform", keyboardDestination.get("h1"),
                "keyboard destination local group heading");
        requireEquals("engineering/platform",
                keyboardDestination.get("headingCanonicalGroupRoute"),
                "keyboard destination canonical group identity");
        requireEquals(List.of("Groups", "engineering", "platform"),
                stringList(keyboardDestination, "breadcrumbLabels"),
                "keyboard destination local breadcrumbs");
        evidence.put("accessibility", true);
    }

    void assertDesktopAndMobileLayouts() {
        browser.setViewport(1440, 900, false);
        desktopSnapshot = browser.snapshot();
        assertUnobscuredLayout(desktopSnapshot, "desktop");
        require(string(desktopSnapshot, "bodyText").contains("road-runner")
                        && "platform".equals(desktopSnapshot.get("h1"))
                        && "engineering/platform".equals(
                                desktopSnapshot.get("headingCanonicalGroupRoute")),
                "Desktop layout lost local labels, canonical identity, or repository content");

        browser.setViewport(390, 844, true);
        browser.navigate(runtimeOrigin + "/", "engineering");
        browser.clickEntity("engineering");
        browser.waitForText("platform");
        browser.clickEntity("platform");
        browser.waitForText("road-runner");
        mobileSnapshot = browser.snapshot();
        assertUnobscuredLayout(mobileSnapshot, "mobile");
        String mobileText = string(mobileSnapshot, "bodyText");
        require(mobileText.contains("engineering") && mobileText.contains("road-runner")
                        && mobileText.contains("Planned capabilities")
                        && "platform".equals(mobileSnapshot.get("h1"))
                        && "engineering/platform".equals(
                                mobileSnapshot.get("headingCanonicalGroupRoute"))
                        && stringList(mobileSnapshot, "breadcrumbLabels")
                                .equals(List.of("Groups", "engineering", "platform")),
                "Mobile layout lost local context, canonical identity, useful live content,"
                        + " or truthful capability state");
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
        require(browser.resourceUrls().stream().allMatch(url ->
                        !url.startsWith("http")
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
        List<BrowserRequest> staticRequests = browser.requests().stream()
                .filter(request -> request.path().startsWith("/app/")
                        || "/".equals(request.path()))
                .toList();
        require(!staticRequests.isEmpty()
                        && staticRequests.stream().noneMatch(BrowserRequest::authorizationPresent),
                "The browser did not exercise static requests or sent them a bearer");
        List<BrowserRequest> apiRequests = browser.requests().stream()
                .filter(request -> request.path().startsWith("/api/"))
                .toList();
        require(!apiRequests.isEmpty()
                        && apiRequests.stream().allMatch(BrowserRequest::authorizationPresent),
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
                "The live runtime created a cookie");
        require(securityProbeCount >= 1,
                "The security probes did not run");
        evidence.put("noCredentialPersistence", true);
    }

    void assertReloadAndCloseLoseBearer() {
        // offline reload without injection already proved reload loses the
        // memory bearer; verify a fresh browser process also loses it. Before
        // replacing the browser, accumulate its API traffic so the evidence
        // reflects the actual fresh run rather than only the final offline process.
        apiRequestTotal += apiRequestCount();
        browser.close();
        browser = CdpBrowser.launch(sha256(packagedBundle));
        browser.setBearerInjection(false);
        browser.setViewport(1440, 900, false);
        browser.navigate(runtimeOrigin + "/", "Live catalog unavailable");
        Map<String, Object> fresh = browser.snapshot();
        require(!string(fresh, "bodyText").contains("engineering")
                        && !string(fresh, "bodyText").contains("road-runner")
                        && string(fresh, "bodyText").contains("Live catalog unavailable"),
                "A fresh browser process retained the prior memory bearer");
        closeLostBearer = true;
        evidence.put("reloadAndCloseLoss", true);
    }

    void assertNoLoginOrAlternateAuthentication() {
        Map<String, Object> snapshot = browser.snapshot();
        require(number(snapshot, "loginControls") == 0,
                "The shell contains an embedded login interface");
        require(number(snapshot, "passwordInputs") == 0,
                "The shell contains a password input");
        require(number(snapshot, "formCount") == 0,
                "The shell contains an alternative authentication form");
        require(!string(snapshot, "bodyText").contains("Sign in")
                        && !string(snapshot, "bodyText").contains("Sign-in")
                        && !string(snapshot, "bodyText").contains("password"),
                "The shell advertises a login mechanism");
        evidence.put("noAlternateAuthentication", true);
    }

    void assertGovernanceSuppression() {
        Map<String, Object> snapshot = browser.snapshot();
        require(number(snapshot, "forbiddenGovernanceLinks") == 0,
                "The shell renders a governance/policy/pull-request link not advertised by the HAL");
        String text = string(snapshot, "bodyText").toLowerCase(Locale.ROOT);
        require(!text.matches(".*\\b(governance|policy|pull requests?)\\b.*"),
                "The shell renders governance/policy/pull-request text not backed by an advertised HAL relation");
        evidence.put("governanceSuppression", true);
    }

    void writeCurrentRunEvidence() {
        Path root = repositoryRoot();
        Path output = root.resolve("acceptance-tests/target/req-web-020/management-run.json");
        try {
            Files.createDirectories(output.getParent());
            Map<String, Object> report = new LinkedHashMap<>();
            report.put("schema", "req-web-020-management-evidence-v1");
            report.put("requirement", "REQ-WEB-020");
            report.put("baselineId", "BL-REQWEB020-SPA-UI-v1");
            report.put("baselineSha256",
                    "ed516c79b0c79494eac058014484bb4de3bdb625375d2713e941fd47e42fc848");
            report.put("generatedAt", Instant.now().toString());
            report.put("status", "implemented-not-e2e-validated");
            report.put("realBackend", "NamespaceCatalogRestHandler RouterFunction + SQLite adapter");
            report.put("sameOrigin", true);
            report.put("runtimeOrigin", runtimeOrigin == null ? "unavailable" : runtimeOrigin.toString());
            report.put("publicOriginSubstitution",
                    "production https://git.example.test substituted by the local runtime origin for same-origin browser navigation");
            report.put("packagedIndexSha256",
                    packagedIndex == null ? "unavailable" : sha256(packagedIndex));
            report.put("packagedBundleSha256",
                    packagedBundle == null ? "unavailable" : sha256(packagedBundle));
            report.put("browser", browser == null ? "unavailable" : browser.product());
            report.put("securityProbeCount", securityProbeCount);
            report.put("repositoryCreationExchange",
                    repositoryCreationExchangeSnapshot);
            report.put("repositoryCreationDurableState",
                    repositoryCreationDurableSnapshot);
            report.put("repositoryCreationProjection",
                    repositoryCreationProjectionSnapshot);
            report.put("apiRequestCount", browser == null ? 0
                    : apiRequestTotal + apiRequestCount());
            report.put("reloadLostBearer", reloadLostBearer);
            report.put("closeLostBearer", closeLostBearer);
            report.put("checks", Map.copyOf(evidence));
            report.put("limitations", List.of(
                    "The labelled test-only bearer substitutes the local principal admission; real token issuance is not E2E validated.",
                    "The real handler advertises links at the local runtime origin (same-origin) rather than the production public origin.",
                    "Deployment TLS and assistive-technology sessions are not E2E validated."));
            Files.writeString(output,
                    JSON.writerWithDefaultPrettyPrinter().writeValueAsString(report) + "\n",
                    StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new IllegalStateException("Management acceptance evidence could not be written", failure);
        }
    }

    private void captureRepositoryCreationEvidence() {
        repositoryCreationExchangeSnapshot =
                browser.repositoryCreationDiagnostics();
        repositoryCreationDurableSnapshot = Map.copyOf(durableCreationState());
        Map<String, Object> projection = new LinkedHashMap<>();
        Map<String, Object> listing = liveApi(
                "/api/groups/" + lastCreatedSubgroupId() + "/repositories",
                "GET", null);
        Map<String, Object> detail = liveApi(
                "/api/groups/" + lastCreatedSubgroupId(), "GET", null);
        projection.put("repositoryListing", listing.get("repositories"));
        projection.put("groupDetailRepositories", detail.get("repositories"));
        repositoryCreationProjectionSnapshot = Map.copyOf(projection);
    }

    private AssertionError repositoryCreationFailure(AssertionError timeout) {
        Map<String, Object> projection = new LinkedHashMap<>();
        Map<String, Object> listing = liveApi(
                "/api/groups/" + lastCreatedSubgroupId() + "/repositories",
                "GET", null);
        Map<String, Object> detail = liveApi(
                "/api/groups/" + lastCreatedSubgroupId(), "GET", null);
        projection.put("repositoryListing", listing.get("repositories"));
        projection.put("groupDetailRepositories", detail.get("repositories"));
        return new AssertionError(
                "Repository create did not become visible; browserExchange="
                        + browser.repositoryCreationDiagnostics()
                        + "; durableState=" + durableCreationState()
                        + "; subsequentProjection=" + projection,
                timeout);
    }

    private Map<String, Object> durableCreationState() {
        Map<String, Object> state = new LinkedHashMap<>();
        try (Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + database)) {
            for (String table : List.of(
                    "namespace_repository_catalog",
                    "namespace_stable_sibling_reservation",
                    "current_repository_permission_grant",
                    "vanilla_repository_creation_wal",
                    "catalog_repository",
                    "namespace_sibling_reservation",
                    "vanilla_repository_provisioning")) {
                state.put(table, tableCount(connection, table));
            }
        } catch (SQLException failure) {
            state.put("sqliteDiagnosticFailure", failure.getMessage());
        }
        try (var paths = Files.list(hostedRoot)) {
            state.put("hostedJgitEntries", paths.count());
        } catch (IOException failure) {
            state.put("hostedJgitDiagnosticFailure", failure.getMessage());
        }
        return state;
    }

    private static Object tableCount(Connection connection, String table)
            throws SQLException {
        try (var tableQuery = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM sqlite_master
                WHERE type = 'table' AND name = ?
                """)) {
            tableQuery.setString(1, table);
            try (ResultSet result = tableQuery.executeQuery()) {
                if (!result.next() || result.getLong(1) == 0L) {
                    return "absent";
                }
            }
        }
        try (var countQuery = connection.createStatement();
                ResultSet result = countQuery.executeQuery(
                        "SELECT COUNT(*) FROM " + table)) {
            return result.next() ? result.getLong(1) : 0L;
        }
    }

    /** The stable root-group id created by the SPA create (engineering). */
    private String lastCreatedRootGroupId() {
        return adapter.findRootGroups(Integer.MAX_VALUE)
                .block().groups().stream()
                .map(row -> row.id().value().toString())
                .findFirst().orElseThrow(() ->
                        new AssertionError("Root group engineering was not created"));
    }

    /** The stable subgroup id created by the SPA create (engineering/platform). */
    private String lastCreatedSubgroupId() {
        NamespaceGroupRow platform = adapter.findGroupByCanonicalPath(
                        new NamespacePath(List.of("engineering", "platform")))
                .block();
        if (platform == null) {
            throw new AssertionError("Subgroup engineering/platform was not created");
        }
        return platform.id().value().toString();
    }

    private Map<String, Object> liveApi(String path, String method, Object body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(
                            runtimeOrigin.resolve(path))
                    .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                    .timeout(Duration.ofSeconds(10));
            if ("POST".equals(method) && body != null) {
                builder.method("POST", HttpRequest.BodyPublishers.ofString(
                        JSON.writeValueAsString(body)))
                        .header(HttpHeaders.CONTENT_TYPE, "application/json");
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(builder.build(), HttpResponse.BodyHandlers.ofString());
            require(response.statusCode() == 200 || response.statusCode() == 201,
                    "Live API " + method + " " + path + " returned " + response.statusCode());
            return jsonMap(response.body().getBytes(StandardCharsets.UTF_8));
        } catch (IOException failure) {
            throw new IllegalStateException("Live API probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Live API probe interrupted", failure);
        }
    }

    private void seedManyImmediateRepositories(String canonicalGroupPath, int count) {
        NamespacePath groupPath = new NamespacePath(List.of(canonicalGroupPath.split("/")));
        List<String> segments = groupPath.segments();
        List<String> prefix = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            prefix.add(segments.get(i));
            NamespacePath path = new NamespacePath(List.copyOf(prefix));
            NamespacePath parent = i == 0
                    ? null
                    : new NamespacePath(List.copyOf(prefix.subList(0, i)));
            adapter.createGroup(new GroupRow(path, parent)).block();
        }
        for (int i = 0; i < count; i++) {
            String name = "bulk-repo-" + i;
            List<String> repoSegments = new ArrayList<>(groupPath.segments());
            repoSegments.add(name);
            adapter.createRepository(new RepositoryRow(
                    UUID.randomUUID(), groupPath, name,
                    new NamespacePath(List.copyOf(repoSegments)))).block();
        }
    }

    private WebHandler securedHandler(
            RouterFunction<ServerResponse> routes, RuntimeSurface surface) {
        WebHandler routed = RouterFunctions.toWebHandler(routes);
        WebFilterChainProxy security = new WebFilterChainProxy(surface.security());
        return exchange -> security.filter(exchange, routed::handle);
    }

    /**
     * Test-only wrapper that delays protected API GETs while {@code slowMode} is
     * enabled so the SPA's explicit loading progress indication is observable.
     * The real handler logic is unchanged; only the test server introduces the delay.
     */
    private WebHandler slowableHandler(WebHandler secured) {
        return exchange -> {
            if (slowMode
                    && exchange.getRequest().getMethod() == HttpMethod.GET
                    && exchange.getRequest().getPath().value().startsWith("/api/")) {
                return Mono.delay(Duration.ofMillis(800)).then(secured.handle(exchange));
            }
            return secured.handle(exchange);
        };
    }

    private void startLiveSocket(RuntimeSurface surface) {
        socketAdapter = new HttpWebHandlerAdapter(exchange ->
                Mono.defer(() -> liveHandler.get().handle(exchange)));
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
                    "The live socket did not stream the packaged shell");
            HttpResponse<byte[]> anonymousApi = http.send(
                    HttpRequest.newBuilder(runtimeOrigin.resolve("/api/groups"))
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            require(anonymousApi.statusCode() == 401,
                    "The live socket exposed the API anonymously");
        } catch (IOException failure) {
            throw new IllegalStateException("The live runtime probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The live runtime probe was interrupted", failure);
        }
    }

    private void probeSecuritySurface() {
        require(liveStatus("/api/groups", null) == 401,
                "The live socket exposed /api/groups anonymously");
        require(liveStatus("/api/groups", AUTHORIZATION) == 200,
                "The live socket rejected the labelled bearer");
        require(liveStatus("/api/groups?access_token=" + TEST_BEARER, null) == 401,
                "A query-carried bearer was accepted");
        require(liveStatus("/api/groups",
                "Cookie=" + "access_token=" + TEST_BEARER) == 401,
                "A cookie-carried bearer was accepted");
        require(liveStatus("/__req_web_020_denied__", AUTHORIZATION) == 403,
                "The deny-all probe did not deny");
    }

    private int liveStatus(String path, String authorization) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(
                            runtimeOrigin.resolve(path))
                    .timeout(Duration.ofSeconds(10));
            if (authorization != null) {
                builder.header(HttpHeaders.AUTHORIZATION, authorization);
            }
            HttpResponse<Void> response = HttpClient.newHttpClient()
                    .send(builder.GET().build(), HttpResponse.BodyHandlers.discarding());
            return response.statusCode();
        } catch (IOException failure) {
            throw new IllegalStateException("Security probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Security probe interrupted", failure);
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
            throw new IllegalStateException("JSON resource is invalid", failure);
        }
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

    private static Map<String, Object> linksOf(Map<String, Object> representation) {
        Object linksObj = representation.get("_links");
        if (linksObj == null) {
            throw new AssertionError("Representation missing '_links'");
        }
        return map(linksObj);
    }

    private record BrowserRequest(
            String requestId,
            String url,
            String path,
            String method,
            Map<String, String> headers,
            String body) {

        private boolean authorizationPresent() {
            return headers.keySet().stream().anyMatch(
                    name -> name.equalsIgnoreCase(HttpHeaders.AUTHORIZATION));
        }
    }

    private static final class BrowserResponse {
        private final int status;
        private final String mediaType;
        private final Map<String, String> headers;
        private volatile String body = "<pending>";

        private BrowserResponse(
                int status, String mediaType, Map<String, String> headers) {
            this.status = status;
            this.mediaType = mediaType;
            this.headers = headers;
        }

        private Map<String, Object> diagnostic() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("status", status);
            value.put("mediaType", mediaType);
            value.put("headers", headers);
            value.put("body", body);
            return value;
        }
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
        for (AutoCloseable closeable : new AutoCloseable[] {
                completionTransaction,
                beginTransaction,
                hostedRepositories,
                adapter}) {
            if (closeable == null) {
                continue;
            }
            try {
                closeable.close();
            } catch (Exception closeFailure) {
                failure = preserve(failure, closeFailure);
            }
        }
        try {
            if (database != null) {
                Files.deleteIfExists(database);
            }
            if (hostedRoot != null && Files.exists(hostedRoot)) {
                try (var paths = Files.walk(hostedRoot)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                        Files.deleteIfExists(path);
                    }
                }
            }
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private static Exception preserve(Exception original, Exception additional) {
        if (original == null) {
            return additional;
        }
        original.addSuppressed(additional);
        return original;
    }

    /**
     * Dependency-free Chrome DevTools Protocol client used only by acceptance.
     * The labelled test-only bearer substitution is applied only to Chrome's
     * served copy of the bundle (in JavaScript process memory); production
     * packaged bundle bytes are unchanged.
     */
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
                  const createForms = [...document.querySelectorAll('form.create-form')]
                    .map((form) => ({
                      label: form.getAttribute('aria-label'),
                      affordance: form.getAttribute('data-create-affordance')
                    }));
                  return {
                    url: location.href,
                    bodyText,
                    h1: document.querySelector('h1')?.innerText ?? '',
                    headers: document.querySelectorAll('header').length,
                    mains: document.querySelectorAll('main').length,
                    navLabels: [...document.querySelectorAll('nav')].map((node) => node.getAttribute('aria-label')),
                    breadcrumbsText: document.querySelector('.breadcrumbs')?.innerText.replace(/\\s+/g, ' ').trim() ?? '',
                    breadcrumbLabels: [...document.querySelectorAll(
                      '.breadcrumb-list .crumb')].map((node) => node.textContent.trim()),
                    headingCanonicalGroupRoute: document.querySelector('.page-heading')
                      ?.getAttribute('data-group-route') ?? '',
                    headingGroupId: document.querySelector('.page-heading')
                      ?.getAttribute('data-group-id') ?? '',
                    visibleEntityLabels: [...document.querySelectorAll('.entity-title')]
                      .map((node) => node.textContent.trim()),
                    groupCanonicalRoutes: [...document.querySelectorAll(
                      '.entity-card--group')].map((node) =>
                        node.getAttribute('data-group-route') ?? ''),
                    repositoryCanonicalPaths: [...document.querySelectorAll(
                      '.entity-card--repository')].map((node) =>
                        node.getAttribute('data-repository-path') ?? ''),
                    progressIndicators: document.querySelectorAll('.loading-status[role="status"]').length,
                    retryButtons: [...document.querySelectorAll('button')].filter((node) => /retry/i.test(node.innerText)).length,
                    plannedCount: planned.length,
                    plannedLabels: planned.map((node) => node.textContent.replace(/\\s+/g, ' ').trim()),
                    plannedEnabledControls: planned.flatMap((node) => [...node.querySelectorAll('a[href],button:not(:disabled),input:not(:disabled)')]).length,
                    searchDisabled: document.querySelector('#global-search') == null
                      || document.querySelector('#global-search').disabled === true,
                    createForms,
                    createRootGroupForms: createForms.filter((form) => form.label === 'Create root group').length,
                    createSubgroupForms: createForms.filter((form) => form.label === 'Create subgroup').length,
                    createRepositoryForms: createForms.filter((form) => form.label === 'Create repository').length,
                    createFormCount: createForms.length,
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
                    forbiddenGovernanceLinks: [...document.querySelectorAll('a[href]')].filter((node) => /(?:governance|policy|pull-requests?)/i.test(node.getAttribute('href') ?? '')).length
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
        private final List<String> failures = new CopyOnWriteArrayList<>();
        private final List<BrowserRequest> requests = new CopyOnWriteArrayList<>();
        private final Map<String, BrowserResponse> responses =
                new ConcurrentHashMap<>();
        private final List<String> resourceUrls = new CopyOnWriteArrayList<>();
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
                profile = Files.createTempDirectory("req-web-020-mgmt-chrome-");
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
            if (readyText != null && readyText.length() > 0) {
                waitForText(readyText);
            }
        }

        void reload() {
            command("Page.reload", Map.of("ignoreCache", true));
            waitFor(() -> Boolean.TRUE.equals(evaluate("document.readyState === 'complete'")),
                    "document reload");
        }

        void waitForText(String text) {
            require(waitFor(() -> Boolean.TRUE.equals(hasText(text)), "text " + text),
                    "Timed out waiting for text " + text + " at " + evaluate("location.href"));
        }

        boolean hasText(String text) {
            String quoted;
            try {
                quoted = JSON.writeValueAsString(text);
            } catch (Exception failure) {
                throw new IllegalStateException("Browser text could not be quoted", failure);
            }
            return Boolean.TRUE.equals(evaluate(
                    "document.body?.innerText.includes(" + quoted + ")"));
        }

        boolean waitFor(java.util.function.Supplier<Boolean> condition, String description) {
            long deadline = System.nanoTime()
                    + COMMAND_TIMEOUT.toNanos() * 3;
            while (true) {
                if (Boolean.TRUE.equals(condition.get())) {
                    return true;
                }
                if (System.nanoTime() > deadline) {
                    return false;
                }
                sleep(50);
            }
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

        /**
         * Activates the current collection's secondary create disclosure before
         * the harness inspects or submits one of its forms.
         */
        void openCreateDisclosure(String expectedHeading) {
            String headingQuoted;
            try {
                headingQuoted = JSON.writeValueAsString(expectedHeading);
            } catch (Exception failure) {
                throw new IllegalStateException(
                        "Create-disclosure heading could not be quoted", failure);
            }
            boolean disclosureReady = waitFor(() -> Boolean.TRUE.equals(evaluate("""
                    (() => document.querySelector('.page-heading h1')?.textContent.trim() === %s
                      && Boolean(document.querySelector(
                        'details.contextual-actions--create')))()
                    """.formatted(headingQuoted))),
                    "secondary create disclosure for " + expectedHeading);
            if (!disclosureReady) {
                Object pageState = evaluate("""
                        (() => ({
                          heading: document.querySelector('.page-heading h1')
                            ?.textContent.trim() ?? '',
                          details: [...document.querySelectorAll('details')]
                            .map((node) => node.className),
                          forms: [...document.querySelectorAll('form.create-form')]
                            .map((node) => node.getAttribute('aria-label')),
                          body: document.body.innerText.replace(/\\s+/g, ' ')
                            .trim().slice(0, 500)
                        }))()
                        """);
                throw new AssertionError(
                        "Chrome could not find the secondary create disclosure for "
                                + expectedHeading + "; page=" + pageState);
            }
            Object opened = evaluate("""
                    (() => {
                      const disclosure = document.querySelector(
                        'details.contextual-actions--create');
                      if (!disclosure) return false;
                      if (!disclosure.open) {
                        disclosure.querySelector(':scope > summary')?.click();
                      }
                      return disclosure.open === true;
                    })()
                    """);
            require(Boolean.TRUE.equals(opened),
                    "Chrome could not activate the secondary create disclosure");
        }

        /** Fills the create-form input and submits the form backed by the given heading label. */
        void fillAndSubmitForm(String formLabel, String value) {
            String labelQuoted;
            String valueQuoted;
            try {
                labelQuoted = JSON.writeValueAsString(formLabel);
                valueQuoted = JSON.writeValueAsString(value);
            } catch (Exception failure) {
                throw new IllegalStateException("Form text could not be quoted", failure);
            }
            Object submitted = evaluate("""
                    (() => {
                      const form = [...document.querySelectorAll('form.create-form')]
                        .find((element) => element.getAttribute('aria-label') === %s);
                      if (!form) return false;
                      const input = form.querySelector('input.create-input');
                      if (!input) return false;
                      input.value = %s;
                      input.dispatchEvent(new Event('input', { bubbles: true }));
                      form.requestSubmit();
                      return true;
                    })()
                    """.formatted(labelQuoted, valueQuoted));
            require(Boolean.TRUE.equals(submitted),
                    "Chrome could not submit the create form " + formLabel);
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
            for (int tab = 0; tab < 64; tab++) {
                if (Boolean.TRUE.equals(evaluate("""
                        document.activeElement?.matches('.entity-card--linked') === true
                        """))) {
                    return;
                }
                command("Input.dispatchKeyEvent", Map.of(
                        "type", "rawKeyDown", "key", "Tab", "code", "Tab",
                        "windowsVirtualKeyCode", 9));
                command("Input.dispatchKeyEvent", Map.of(
                        "type", "keyUp", "key", "Tab", "code", "Tab",
                        "windowsVirtualKeyCode", 9));
                sleep(20);
            }
            throw new AssertionError("Chrome keyboard Tab order did not reach a live entity link");
        }

        void focusEntity(String label) {
            String quoted;
            try {
                quoted = JSON.writeValueAsString(label);
            } catch (Exception failure) {
                throw new IllegalStateException("Entity label could not be quoted", failure);
            }
            require(Boolean.TRUE.equals(evaluate("""
                    (() => {
                      const label = %s;
                      const target = [...document.querySelectorAll('.entity-card--linked')]
                        .find((element) => element.textContent.trim().includes(label));
                      if (!target) return false;
                      target.focus();
                      return document.activeElement === target;
                    })()
                    """.formatted(quoted))), "Chrome could not focus entity " + label);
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
                    case "Network.loadingFinished" -> events.submit(
                            () -> recordResponseBody(params));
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
            Map<String, String> headers = stringHeaders(request.get("headers"));
            requests.add(new BrowserRequest(
                    String.valueOf(params.get("requestId")),
                    url,
                    uri.getPath() == null ? "" : uri.getPath(),
                    String.valueOf(request.get("method")),
                    headers,
                    request.get("postData") == null
                            ? "" : String.valueOf(request.get("postData"))));
            if ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) {
                resourceUrls.add(url);
            }
        }

        private void recordResponse(Map<String, Object> params) {
            Map<String, Object> response = map(params.get("response"));
            Map<String, String> headers = stringHeaders(response.get("headers"));
            if (headers.keySet().stream().anyMatch(
                    name -> name.equalsIgnoreCase(HttpHeaders.SET_COOKIE))) {
                setCookieObserved = true;
            }
            Number status = response.get("status") instanceof Number number
                    ? number : Integer.valueOf(0);
            responses.put(String.valueOf(params.get("requestId")),
                    new BrowserResponse(
                            status.intValue(),
                            String.valueOf(response.getOrDefault("mimeType", "")),
                            headers));
        }

        private void recordResponseBody(Map<String, Object> params) {
            String requestId = String.valueOf(params.get("requestId"));
            BrowserResponse response = responses.get(requestId);
            BrowserRequest request = requests.stream()
                    .filter(candidate -> candidate.requestId().equals(requestId))
                    .findFirst().orElse(null);
            if (response == null || request == null
                    || !request.path().startsWith("/api/")) {
                return;
            }
            try {
                Map<String, Object> bodyResult = command(
                        "Network.getResponseBody", Map.of("requestId", requestId));
                String body = String.valueOf(bodyResult.getOrDefault("body", ""));
                response.body = Boolean.TRUE.equals(bodyResult.get("base64Encoded"))
                        ? new String(Base64.getDecoder().decode(body), StandardCharsets.UTF_8)
                        : body;
            } catch (Exception failure) {
                response.body = "<unavailable: " + failure.getMessage() + ">";
            }
        }

        private String repositoryCreationDiagnostics() {
            List<BrowserRequest> repositoryPosts = requests.stream()
                    .filter(request -> "POST".equals(request.method()))
                    .filter(request -> request.path().matches(
                            "/api/groups/[0-9a-fA-F-]+/repositories"))
                    .toList();
            repositoryPosts.forEach(request -> {
                BrowserResponse response = responses.get(request.requestId());
                if (response != null && "<pending>".equals(response.body)) {
                    recordResponseBody(Map.of("requestId", request.requestId()));
                }
            });
            List<Map<String, Object>> diagnostics = repositoryPosts.stream()
                    .map(request -> {
                        Map<String, Object> value = new LinkedHashMap<>();
                        value.put("method", request.method());
                        value.put("url", request.url());
                        value.put("headers", request.headers());
                        value.put("body", request.body());
                        BrowserResponse response = responses.get(request.requestId());
                        value.put("response", response == null
                                ? "absent" : response.diagnostic());
                        return value;
                    })
                    .toList();
            return diagnostics.isEmpty() ? "absent" : diagnostics.toString();
        }

        private static Map<String, String> stringHeaders(Object rawHeaders) {
            if (!(rawHeaders instanceof Map<?, ?>)) {
                return Map.of();
            }
            Map<String, String> result = new LinkedHashMap<>();
            map(rawHeaders).forEach(
                    (name, value) -> result.put(name, String.valueOf(value)));
            return Map.copyOf(result);
        }

        private void assertHealthy() {
            if (!failures.isEmpty()) {
                throw new IllegalStateException(
                        "Chrome reported acceptance failures: " + failures);
            }
        }

        private Map<String, Object> command(String method, Map<String, Object> params) {
            long id = ids.incrementAndGet();
            CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
            pending.put(id, future);
            try {
                Map<String, Object> message = new LinkedHashMap<>();
                message.put("id", id);
                message.put("method", method);
                message.put("params", params);
                socket.sendText(JSON.writeValueAsString(message), true);
                Map<String, Object> result = future.get(COMMAND_TIMEOUT.toSeconds(),
                        TimeUnit.SECONDS);
                if (result.containsKey("error")) {
                    throw new IllegalStateException(
                            "CDP " + method + " failed: " + result.get("error"));
                }
                return map(result.getOrDefault("result", Map.of()));
            } catch (TimeoutException failure) {
                throw new IllegalStateException("CDP " + method + " timed out", failure);
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("CDP " + method + " interrupted", failure);
            } catch (java.util.concurrent.ExecutionException failure) {
                throw new IllegalStateException("CDP " + method + " failed", failure.getCause());
            } catch (Exception failure) {
                throw new IllegalStateException("CDP " + method + " failed", failure);
            }
        }

        private Object evaluate(String expression) {
            Map<String, Object> result = command("Runtime.evaluate", Map.of(
                    "expression", expression,
                    "awaitPromise", true,
                    "returnByValue", true));
            Object exception = result.get("exceptionDetails");
            if (exception != null) {
                throw new IllegalStateException(
                        "Browser evaluation raised an exception: " + exception);
            }
            return map(result.get("result")).get("value");
        }

        private static Map<String, Object> getJson(
                HttpClient http, URI uri, String method) {
            try {
                HttpRequest request = "PUT".equals(method)
                        ? HttpRequest.newBuilder(uri).PUT(
                                HttpRequest.BodyPublishers.noBody()).build()
                        : HttpRequest.newBuilder(uri).GET().build();
                HttpResponse<String> response = http.send(request,
                        HttpResponse.BodyHandlers.ofString());
                return jsonMap(response.body().getBytes(StandardCharsets.UTF_8));
            } catch (IOException failure) {
                throw new IllegalStateException("CDP endpoint probe failed", failure);
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("CDP endpoint probe interrupted", failure);
            }
        }

        private static int waitForDebuggingPort(Path profile, Process process) {
            long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
            while (System.nanoTime() < deadline) {
                Path file = profile.resolve("DevToolsActivePort");
                if (Files.isRegularFile(file)) {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        if (!lines.isEmpty()) {
                            return Integer.parseInt(lines.get(0).trim());
                        }
                    } catch (Exception ignored) {
                        // Retry until the port file is stable.
                    }
                }
                if (!process.isAlive()) {
                    throw new IllegalStateException("Chrome exited before its debugging port");
                }
                sleep(100);
            }
            throw new IllegalStateException("Chrome debugging port was unavailable");
        }

        private static void sleep(long millis) {
            try {
                Thread.sleep(millis);
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
            }
        }

        private static void deleteRecursively(Path root) {
            if (root == null || !Files.exists(root)) {
                return;
            }
            // Chrome renames or removes cache entries while this walk is in progress, so the
            // directory walker can surface an unchecked NoSuchFileException mid-iteration.
            // A second best-effort pass covers entries the aborted walk skipped.
            for (int attempt = 0; attempt < 2; attempt++) {
                try (var paths = Files.walk(root)) {
                    paths.sorted(Comparator.reverseOrder())
                            .forEach(path -> {
                                try {
                                    Files.deleteIfExists(path);
                                } catch (IOException | UncheckedIOException ignored) {
                                    // Best-effort profile cleanup.
                                }
                            });
                    return;
                } catch (IOException | UncheckedIOException ignored) {
                    // Best-effort profile cleanup.
                }
            }
        }
    }

}
