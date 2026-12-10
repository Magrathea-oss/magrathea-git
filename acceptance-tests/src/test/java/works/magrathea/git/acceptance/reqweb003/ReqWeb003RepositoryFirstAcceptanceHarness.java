package works.magrathea.git.acceptance.reqweb003;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ReactorHttpHandlerAdapter;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.EntityExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebHandler;
import org.springframework.web.server.adapter.HttpWebHandlerAdapter;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge;
import works.magrathea.git.bootstrap.ReqWeb020SecurityBridge.RuntimeSurface;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.bootstrap.CatalogReviewRepositoryContext;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.GroupRow;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceGroupRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;
import works.magrathea.git.web.experience.adapter.NamespaceCatalogRestHandler;
import works.magrathea.git.web.experience.adapter.PullRequestRestHandler;
import works.magrathea.git.web.experience.adapter.RepositoryBrowsingRestHandler;

/**
 * Real browser/application/infrastructure acceptance boundary for REQ-WEB-003.
 *
 * <p>The browser executes the actual separately built visual-preview entry from
 * {@code dist-visual-preview}. Its same-origin, read-only API requests carry no
 * credential. A test-only server-side proxy mutates each admitted exchange with
 * the labelled process-memory bearer and delegates to the production LOCAL
 * security chain, real REST handlers, real SQLite stores, and real JGit storage.
 * It never intercepts Fetch or fabricates an API request or response.</p>
 *
 * <p>The normal packaged production index, bundle, and stylesheet remain loaded
 * separately for strict, byte-stable, unpatched comparison; preview output is
 * never copied into the production classpath or static package.</p>
 *
 * <p>Persistence classification: namespace and pull-request data are current-
 * state SQLite repositories; Git objects and refs belong to hosted JGit storage.
 * This harness does not introduce an event store, projection, or production
 * in-memory state.</p>
 */
final class ReqWeb003RepositoryFirstAcceptanceHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String BASELINE_ID = "BL-REQWEB-FORGE-UX-V3-APPROVAL-v1";
    private static final String V8_GEOMETRY_GHERKIN_COMMIT =
            "acbcdde113d6a2db10769b26d950e3a0ef177fb9";
    private static final int V8_DESKTOP_WORKSPACE_WIDTH = 1080;
    private static final int V8_DESKTOP_PRIMARY_WIDTH = 808;
    private static final int V8_DESKTOP_GAP_WIDTH = 28;
    private static final int V8_DESKTOP_SIDEBAR_WIDTH = 244;
    private static final int V8_GO_TO_FILE_WIDTH = 199;
    private static final int V8_DESKTOP_ROUNDING_TOLERANCE = 1;
    private static final String PRINCIPAL = "alice";
    private static final String GROUP_PATH = "engineering/platform";
    private static final String REPOSITORY_NAME = "road-runner";
    private static final String CANONICAL_PATH = GROUP_PATH + "/" + REPOSITORY_NAME;
    private static final String PULL_REQUEST_ID = "42";
    private static final String MAIN_REF = "refs/heads/main";
    private static final String FEATURE_REF = "refs/heads/feature/repository-first";
    private static final String README_PATH = "README.md";
    private static final String README_CONTENT = """
            # Road Runner

            Road Runner is the repository-first Magrathea Git example project.
            """;
    private static final String PROJECT_FILE_PATH = "pom.xml";
    private static final String PROJECT_FILE_CONTENT = """
            <project>
              <modelVersion>4.0.0</modelVersion>
              <groupId>engineering.platform</groupId>
              <artifactId>road-runner</artifactId>
              <version>1.0.0</version>
            </project>
            """;
    private static final String TEST_BEARER = "TEST_ONLY_REQ_WEB_003_MEMORY_BEARER";
    private static final String AUTHORIZATION = "Bearer " + TEST_BEARER;
    private static final String INTERNAL_PROXY_PREFIX = "/__req-web-003-internal-proxy/";
    private static final Pattern SCRIPT_PATH = Pattern.compile(
            "src=\"(/app/assets/[^\"]+\\.js)\"");
    private static final Pattern STYLE_PATH = Pattern.compile(
            "href=\"(/app/assets/[^\"]+\\.css)\"");

    private final AtomicReference<WebHandler> liveHandler = new AtomicReference<>();
    private final List<ProxyInvocation> proxyInvocations = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> keyboardFocusEvidence = new ArrayList<>();

    private Path scenarioRoot;
    private Path hostedRoot;
    private Path visualPreviewRoot;
    private SqliteNamespaceCatalogAdapter catalogStore;
    private GroupCatalogService catalog;
    private LocalBareHostedRepositoryProvisioningAdapter provisioning;
    private LocalBareHostedRepositoryReadAdapter hostedReads;
    private SqlitePullRequestRepositoryAdapter pullRequestStore;
    private DisposableServer server;
    private HttpWebHandlerAdapter socketAdapter;
    private WebHandler protectedBackendHandler;
    private WebTestClient protectedBackendClient;
    private URI runtimeOrigin;
    private ReqWeb003CdpBrowser browser;
    private Map<String, PreviewAsset> visualPreviewAssets = Map.of();
    private byte[] packagedIndex;
    private byte[] packagedBundle;
    private byte[] packagedStyle;
    private byte[] previewIndex;
    private byte[] previewBundle;
    private byte[] previewStyle;
    private String productionScriptPath;
    private String productionStylePath;
    private String previewScriptPath;
    private String previewStylePath;
    private String packagedBundleSha256;
    private int browserProxyStartIndex;
    private boolean backendCredentialBoundaryVerified;
    private boolean runtimeProxyProbeVerified;
    private boolean browserProxyBoundaryVerified;
    private GroupId engineeringGroupId;
    private GroupId platformGroupId;
    private UUID repositoryId;
    private String baseCommitId;
    private String mainCommitId;
    private String featureCommitId;
    private Map<String, Object> rootGroupSnapshot;
    private Map<String, Object> engineeringGroupSnapshot;
    private Map<String, Object> groupSnapshot;
    private Map<String, Object> desktopRepositorySnapshot;
    private Map<String, Object> rootGroupsTruth;
    private Map<String, Object> engineeringGroupTruth;
    private Map<String, Object> platformGroupTruth;
    private Map<String, Object> treeTruth;
    private Map<String, Object> commitsTruth;
    private Map<String, Object> readmeTruth;
    private Map<String, Object> repositoryTruth;
    private Map<String, Object> pullRequestsTruth;
    private Map<String, Object> pullRequestDetailTruth;
    private Map<String, Object> staleDisclosureEvidence;
    private Map<String, Object> iconManifest;
    private List<String> initialHashTrace = List.of();
    private int initialHistoryLength;
    private int finalHistoryLength;
    private String repositoryCardHash;
    private ReqWeb003CdpBrowser.PointerActivation initialRepositoryPointer;
    private final List<ReqWeb003CdpBrowser.PointerActivation> localLabelPointerEvidence =
            new ArrayList<>();
    private final List<JourneyEvidence> journeyEvidence = new ArrayList<>();
    private final List<RestorationEvidence> restorationEvidence = new ArrayList<>();
    private final Map<String, Map<String, Object>> layoutEvidence = new LinkedHashMap<>();
    private Map<String, Object> codeJourneySnapshot;
    private Map<String, Object> commitsJourneySnapshot;
    private Map<String, Object> pullRequestsJourneySnapshot;
    private Map<String, Object> pullRequestDetailJourneySnapshot;
    private Map<String, Object> narrowSnapshot;
    private ReqWeb003V8BrowserAssertions v8Assertions;
    private boolean staleResponseVerified;

    void seedViewableGroup(String principal, String canonicalGroupPath) {
        requireEquals(PRINCIPAL, principal, "scenario principal");
        requireEquals(GROUP_PATH, canonicalGroupPath, "scenario group path");
        startIfNecessary();
        seedGroup(canonicalGroupPath);
    }

    void seedRepositoryBelongingToGroup(String repositoryName, String canonicalGroupPath) {
        requireEquals(REPOSITORY_NAME, repositoryName, "scenario repository name");
        requireEquals(GROUP_PATH, canonicalGroupPath, "scenario repository group");
        startIfNecessary();
        if (platformGroupId == null) {
            seedGroup(canonicalGroupPath);
        }
        seedRepository();
    }

    void assertDeployedServiceFacts(String pullRequestId, String principal) {
        requireEquals(PULL_REQUEST_ID, pullRequestId, "scenario pull request");
        requireEquals(PRINCIPAL, principal, "pull-request principal");
        require(repositoryId != null && mainCommitId != null && featureCommitId != null,
                "The real hosted repository was not seeded");
        require(pullRequestStore.count().block() == 1,
                "The real SQLite pull-request store does not contain PR 42");
    }

    void assertProjectDescriptionAndReadmeSeeded(String repositoryName) {
        requireEquals(REPOSITORY_NAME, repositoryName, "description repository");
        Map<String, Object> file = apiJson("/api/repositories/" + repositoryId
                + "/file?commitId=" + mainCommitId + "&path=" + README_PATH);
        String decoded = new String(Base64.getDecoder().decode(
                String.valueOf(file.get("content"))), StandardCharsets.UTF_8);
        requireEquals(README_CONTENT, decoded,
                "The seeded README/project description changed");
    }

    void openGroupPageInBrowser(String principal, String canonicalGroupPath) {
        requireEquals(PRINCIPAL, principal, "browser principal");
        requireEquals(GROUP_PATH, canonicalGroupPath, "browser group path");
        require(runtimeOrigin != null, "The real same-origin runtime is unavailable");
        browserProxyStartIndex = proxyInvocations.size();
        browser = ReqWeb003CdpBrowser.launch();
        browser.setViewport(1440, 900, false);
        browser.navigate(runtimeOrigin + "/app/index.html");
        browser.waitForText("engineering");
        clickEntity("engineering");
        browser.waitForText(GROUP_PATH);
        clickEntity(GROUP_PATH);
        browser.waitForText(CANONICAL_PATH);
        groupSnapshot = browser.evaluateMap(groupSnapshotExpression());
    }

    void assertRepositoriesArePrimaryRoute() {
        require(booleanValue(groupSnapshot.get("repositoryVisible")),
                "The real road-runner repository is not a visible linked listing item");
        require(booleanValue(groupSnapshot.get("listingBeforeCreate")),
                "Repository creation precedes the repository listing");
        require(number(groupSnapshot, "repositoryCards") >= 1,
                "The group page has no real repository route into collaboration");
        require(string(groupSnapshot, "repositoryHref").contains(
                        "/api/repositories/" + repositoryId),
                "The repository card does not follow its real advertised self href");
    }

    void assertRepositoryCreationIsSecondary(String plannedLabel) {
        requireEquals("Planned", plannedLabel, "planned label");
        require(booleanValue(groupSnapshot.get("createDisclosurePresent")),
                "The available repository create action lacks its contextual disclosure");
        require(!booleanValue(groupSnapshot.get("createDisclosureOpen")),
                "Repository creation is visually dominant instead of initially collapsed");
        requireEquals("Create in this collection", groupSnapshot.get("createSummary"),
                "The repository create disclosure is not context-labelled");
        requireEquals("secondary", groupSnapshot.get("createSubmitPriority"),
                "The available repository create submit action is not secondary");
        require(number(groupSnapshot, "visibleClosedCreateControls") == 0,
                "Closed secondary creation exposes interactive form controls");
        require(number(groupSnapshot, "plannedItems") > 0
                        && number(groupSnapshot, "enabledPlannedControls") == 0,
                "Unavailable capabilities are not visibly Planned and non-interactive");
    }

    void followRepositoryAtViewport(
            String principal, String repositoryName, int width, int height) {
        requireEquals(PRINCIPAL, principal, "repository browser principal");
        requireEquals(REPOSITORY_NAME, repositoryName, "repository browser name");
        require(width == 1440 && height == 900,
                "REQ-WEB-003 desktop viewport must remain 1440x900");
        browser.setViewport(width, height, false);
        clickEntity(CANONICAL_PATH);
        browser.waitForExpression(
                "document.querySelectorAll('.file-browser-item').length >= 2"
                        + " && Boolean(document.querySelector('.latest-commit-summary'))"
                        + " && Boolean(document.querySelector('.repository-readme-content'))",
                "real repository code overview");
        desktopRepositorySnapshot = browser.evaluateMap(repositorySnapshotExpression());
        treeTruth = apiJson("/api/repositories/" + repositoryId + "/tree");
        commitsTruth = apiJson("/api/repositories/" + repositoryId + "/commits");
        readmeTruth = apiJson("/api/repositories/" + repositoryId
                + "/file?commitId=" + mainCommitId + "&path=" + README_PATH);
        codeJourneySnapshot = browser.evaluateMap(repositoryJourneyExpression());
    }

    void assertCompactCanonicalRepositoryHeader(String expectedPath) {
        requireEquals(CANONICAL_PATH, expectedPath, "expected canonical path");
        requireEquals(expectedPath, desktopRepositorySnapshot.get("headerTitle"),
                "repository header canonical path");
        require(booleanValue(desktopRepositorySnapshot.get("headerCompact")),
                "The repository header exceeds compact relative geometry/type bounds");
        require(!booleanValue(desktopRepositorySnapshot.get("headerArtworkVisible")),
                "The compact repository header retains dashboard artwork");
    }

    void assertPrimaryRepositoryNavigation() {
        requireEquals(List.of("Code", "Commits", "Pull requests"),
                stringList(desktopRepositorySnapshot.get("tabLabels")),
                "primary repository section labels");
        require(booleanValue(desktopRepositorySnapshot.get("navDirectlyBelowHeader")),
                "Primary repository navigation is not directly below the compact header");
        requireEquals("Code", desktopRepositorySnapshot.get("activeSection"),
                "default repository section");
    }

    void assertActualTreeAndLatestCommitAboveFold(String repositoryName) {
        requireEquals(REPOSITORY_NAME, repositoryName, "above-fold repository");
        requireEquals(MAIN_REF, treeTruth.get("ref"), "real tree ref");
        requireEquals(mainCommitId, treeTruth.get("commitId"), "real tree commit");
        requireEquals(MAIN_REF, commitsTruth.get("ref"), "real commits ref");
        requireEquals(mainCommitId, commitsTruth.get("capturedTip"),
                "real captured commit tip");
        requireEquals(MAIN_REF, desktopRepositorySnapshot.get("refIdentity"),
                "rendered repository ref identity");
        requireEquals(mainCommitId, desktopRepositorySnapshot.get("latestCommitId"),
                "rendered latest commit identity");
        require(booleanValue(desktopRepositorySnapshot.get("refAboveFold"))
                        && booleanValue(desktopRepositorySnapshot.get("latestAboveFold"))
                        && booleanValue(desktopRepositorySnapshot.get("realFileAboveFold")),
                "The real ref, latest commit, and a real file row are not all above the 1440x900 fold");
        List<String> backendEntries = mapList(treeTruth.get("entries")).stream()
                .map(entry -> String.valueOf(entry.get("path"))).toList();
        require(stringList(desktopRepositorySnapshot.get("fileNames"))
                        .containsAll(backendEntries),
                "The rendered file tree does not contain every real root entry");
    }

    void assertRepositoryContentComesFromDeployedService() {
        List<ReqWeb003CdpBrowser.BrowserRequest> repositoryRequests = browser.requests().stream()
                .filter(request -> request.pathAndQuery().startsWith(
                        "/api/repositories/" + repositoryId))
                .toList();
        require(repositoryRequests.stream().anyMatch(request ->
                        request.pathAndQuery().endsWith("/tree?lastChanges=include")),
                "Chrome did not request the real repository tree route");
        require(repositoryRequests.stream().anyMatch(request ->
                        request.pathAndQuery().endsWith("/commits")),
                "Chrome did not request the real repository commits route");
        require(repositoryRequests.stream().anyMatch(request ->
                        request.pathAndQuery().contains("/file?")
                                && request.pathAndQuery().contains("path=README.md")),
                "Chrome did not request the real README file route");
        assertCredentialFreeProxyCoverage(
                repositoryRequests, "repository content browser requests");
        String sectionText = string(desktopRepositorySnapshot, "repositoryText");
        for (String fabricated : List.of(
                "No code tree", "Repository unavailable", "sample data", "placeholder")) {
            require(!sectionText.toLowerCase(Locale.ROOT)
                            .contains(fabricated.toLowerCase(Locale.ROOT)),
                    "Repository content contains fabricated/unavailable text: " + fabricated);
        }
    }

    void assertContextualActionsAndNoAdvertisedNavigationCard() {
        require(number(desktopRepositorySnapshot, "genericNavigationCards") == 0,
                "A generic Advertised navigation card competes with repository content");
        require(number(desktopRepositorySnapshot, "contextualToolbars") == 1,
                "Repository actions are not colocated with the Code content they affect");
        require(number(desktopRepositorySnapshot, "uncontextualRelationControls") == 0,
                "An advertised repository action is detached from tabs, breadcrumbs, or content");
    }

    void assertProjectDescriptionAndReadmeFollowFileList() {
        require(booleanValue(desktopRepositorySnapshot.get("readmeAfterFileList")),
                "The project description/README does not follow the real file list");
        requireEquals(README_PATH, desktopRepositorySnapshot.get("readmeSource"),
                "rendered README source");
        requireEquals(README_CONTENT.strip(),
                String.valueOf(desktopRepositorySnapshot.get("readmeText")).strip(),
                "rendered project description");
        String decoded = new String(Base64.getDecoder().decode(
                String.valueOf(readmeTruth.get("content"))), StandardCharsets.UTF_8);
        requireEquals(README_CONTENT, decoded,
                "The browser project description is not grounded in the real README response");
        requireEquals(mainCommitId, readmeTruth.get("commitId"),
                "README response commit identity");
    }

    void moveFromCodeThroughCommitAndPullRequest(
            String principal, String pullRequestId) {
        requireEquals(PRINCIPAL, principal, "journey principal");
        requireEquals(PULL_REQUEST_ID, pullRequestId, "journey pull request");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const link = document.querySelector('.latest-commit-summary');
                  if (!link) return false;
                  link.click();
                  return true;
                })()
                """)), "The real latest-commit action is unavailable");
        browser.waitForExpression(
                "document.querySelector('.repository-tab--active')?.textContent.trim() === 'Commits'"
                        + " && document.querySelectorAll('.commit-item').length >= 1",
                "commit destination");
        commitsJourneySnapshot = browser.evaluateMap(repositoryJourneyExpression());
        clickRepositoryTab("Pull requests");
        browser.waitForExpression(
                "document.querySelector('.repository-tab--active')?.textContent.trim()"
                        + " === 'Pull requests'"
                        + " && Boolean(document.querySelector("
                        + "'.pull-request-entry[data-pull-request-id=\"42\"]'))",
                "pull-request 42 listing");
        pullRequestsJourneySnapshot = browser.evaluateMap(repositoryJourneyExpression());
        clickPullRequest(PULL_REQUEST_ID);
        browser.waitForExpression(
                "document.querySelector('.pull-request-detail-heading')?.textContent.trim()"
                        + " === 'PR 42'"
                        + " && document.querySelector('.pull-request-status')?.textContent"
                        + ".includes('OPEN')",
                "pull-request 42 detail");
        pullRequestDetailJourneySnapshot = browser.evaluateMap(
                repositoryJourneyExpression());
    }

    void assertRepositoryContextAtEveryDestination() {
        requireRepositoryContext(codeJourneySnapshot, "Code");
        requireRepositoryContext(commitsJourneySnapshot, "Commits");
        require(stringList(commitsJourneySnapshot.get("commitIds")).stream()
                        .anyMatch(id -> mainCommitId.startsWith(id)),
                "The commit destination is not grounded in the current JGit tip");
        requireRepositoryContext(pullRequestsJourneySnapshot, "Pull requests");
        require(stringList(pullRequestsJourneySnapshot.get("pullRequestIds"))
                        .contains(PULL_REQUEST_ID),
                "The pull-request destination does not list real PR 42");
        requireRepositoryContext(pullRequestDetailJourneySnapshot, "Pull requests");
        require(string(pullRequestDetailJourneySnapshot, "pullRequestDetail")
                        .contains(CANONICAL_PATH)
                        && string(pullRequestDetailJourneySnapshot, "pullRequestDetail")
                                .contains("PR 42")
                        && string(pullRequestDetailJourneySnapshot, "pullRequestStatus")
                                .contains("OPEN"),
                "Pull-request 42 detail lost repository identity or status");
    }

    void returnToCodeWithoutLosingContext(String principal) {
        requireEquals(PRINCIPAL, principal, "return-to-code principal");
        clickRepositoryTab("Code");
        browser.waitForExpression(
                "document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'"
                        + " && document.querySelectorAll('.file-browser-item').length >= 2",
                "return to real Code content");
        Map<String, Object> returned = browser.evaluateMap(repositoryJourneyExpression());
        requireRepositoryContext(returned, "Code");
        require(stringList(returned.get("fileNames")).contains(README_PATH),
                "Returning to Code lost the real README file row");
    }

    void followJourneyWithKeyboardAtNarrowViewport(String principal) {
        requireEquals(PRINCIPAL, principal, "keyboard principal");
        browser.setViewport(390, 844, true);
        browser.navigate(runtimeOrigin + "/app/index.html");
        browser.waitForText("engineering");
        browser.pressTab();

        focusEntityAndEnter("engineering");
        browser.waitForText(GROUP_PATH);
        focusEntityAndEnter(GROUP_PATH);
        browser.waitForText(CANONICAL_PATH);
        focusEntityAndEnter(CANONICAL_PATH);
        browser.waitForExpression(
                "document.querySelectorAll('.file-browser-item').length >= 2"
                        + " && Boolean(document.querySelector('.repository-readme-content'))",
                "narrow repository Code overview");

        focusRepositoryTabAndEnter("Commits");
        browser.waitForExpression(
                "document.querySelector('.repository-tab--active')?.textContent.trim() === 'Commits'"
                        + " && document.querySelectorAll('.commit-item').length >= 1",
                "keyboard Commits destination");
        focusRepositoryTabAndEnter("Pull requests");
        browser.waitForExpression(
                "Boolean(document.querySelector("
                        + "'.pull-request-entry[data-pull-request-id=\"42\"]'))",
                "keyboard pull-request listing");
        focusPullRequestAndEnter(PULL_REQUEST_ID);
        browser.waitForText("Status: OPEN");
        focusRepositoryTabAndEnter("Code");
        browser.waitForExpression(
                "document.querySelector('.repository-tab--active')?.textContent.trim() === 'Code'"
                        + " && document.querySelectorAll('.file-browser-item').length >= 2",
                "keyboard return to Code");
        narrowSnapshot = browser.evaluateMap(narrowSnapshotExpression());
    }

    void assertKeyboardOperableWithVisibleFocus() {
        require(keyboardFocusEvidence.size() == 7,
                "The complete narrow journey did not exercise seven keyboard actions");
        for (Map<String, Object> focus : keyboardFocusEvidence) {
            boolean visual = !"none".equals(focus.get("outlineStyle"))
                    && doubleValue(focus.get("outlineWidth")) >= 2.0
                    || !"none".equals(focus.get("boxShadow"));
            require(booleanValue(focus.get("active"))
                            && booleanValue(focus.get("focusVisible"))
                            && visual,
                    "A keyboard action lacks active :focus-visible treatment: " + focus);
        }
    }

    void assertNarrowLayoutPreservesRepositoryContext() {
        requireEquals(390L, number(narrowSnapshot, "viewportWidth"),
                "narrow viewport width");
        requireEquals(CANONICAL_PATH, narrowSnapshot.get("canonicalPath"),
                "narrow canonical repository path");
        requireEquals("Code", narrowSnapshot.get("activeSection"),
                "narrow current section");
        require(booleanValue(narrowSnapshot.get("headerVisible"))
                        && booleanValue(narrowSnapshot.get("navigationVisible"))
                        && booleanValue(narrowSnapshot.get("toolbarVisible"))
                        && booleanValue(narrowSnapshot.get("contentVisible")),
                "Narrow layout hides repository header, navigation, actions, or content");
        require(!booleanValue(narrowSnapshot.get("horizontalOverflow")),
                "Narrow repository layout has horizontal overflow");
        require(number(narrowSnapshot, "overlapCount") == 0,
                "Narrow repository controls overlap");
        require(number(narrowSnapshot, "clippedControlCount") == 0,
                "Narrow repository controls are horizontally clipped");
    }

    void assertUnavailableCapabilitiesTruthful(String plannedLabel) {
        requireEquals("Planned", plannedLabel, "unavailable capability label");
        require(number(narrowSnapshot, "plannedItems") == 8,
                "The truthful unavailable capability inventory changed");
        require(number(narrowSnapshot, "enabledPlannedControls") == 0,
                "An unavailable capability exposes an enabled control");
        require(stringList(narrowSnapshot.get("plannedLabels")).stream()
                        .allMatch(label -> label.endsWith("Planned")),
                "An unavailable capability is neither absent nor visibly Planned");
    }

    void assertOriginalMagratheaPresentation() {
        Map<String, Object> presentation = browser.evaluateMap("""
                (() => ({
                  brand: document.querySelector('.brand')?.textContent
                    .replace(/\\s+/g, ' ').trim() ?? '',
                  brandLabel: document.querySelector('.brand')?.getAttribute('aria-label') ?? '',
                  appHeader: Boolean(document.querySelector('.app-header')),
                  appMain: Boolean(document.querySelector('.app-main[aria-label="Forge workspace"]')),
                  contextBar: Boolean(document.querySelector('.context-bar')),
                  repositoryPage: Boolean(document.querySelector('.repository-page')),
                  html: document.documentElement.outerHTML
                }))()
                """);
        require(string(presentation, "brand").contains("Magrathea")
                        && string(presentation, "brand").contains("Git forge")
                        && "Magrathea Git home".equals(presentation.get("brandLabel")),
                "The original Magrathea Git product identity is absent");
        require(booleanValue(presentation.get("appHeader"))
                        && booleanValue(presentation.get("appMain"))
                        && booleanValue(presentation.get("contextBar"))
                        && booleanValue(presentation.get("repositoryPage")),
                "The original Magrathea shell/template components are not retained");
        require(new String(packagedIndex, StandardCharsets.UTF_8)
                        .contains("Magrathea Git live namespace catalog"),
                "The packaged Magrathea copy changed unexpectedly");
    }

    void assertNoVendorMarks() {
        String searchable = (new String(packagedIndex, StandardCharsets.UTF_8)
                + new String(packagedBundle, StandardCharsets.UTF_8)
                + new String(packagedStyle, StandardCharsets.UTF_8)
                + String.valueOf(browser.evaluate("document.documentElement.outerHTML")))
                .toLowerCase(Locale.ROOT);
        for (String vendor : List.of(
                "github", "gitlab", "octocat", "invertocat", "tanuki")) {
            require(!searchable.contains(vendor),
                    "Magrathea-owned presentation contains a vendor mark/name: " + vendor);
        }
    }

    void assertNoVendorAffiliationClaim() {
        String rendered = String.valueOf(browser.evaluate(
                "document.body.innerText.toLowerCase()"));
        for (String claim : List.of(
                "affiliated with", "endorsed by", "sponsored by", "official partner")) {
            require(!rendered.contains(claim),
                    "The experience claims or implies vendor affiliation: " + claim);
        }
    }

    void assertAssetProvenance() {
        byte[] svg = readClasspath("graphical-web/magrathea-orbit.svg");
        Map<String, Object> provenance = jsonMap(
                readClasspath("graphical-web/magrathea-orbit.provenance.json"));
        requireEquals(sha256(svg), provenance.get("sha256"),
                "The packaged original asset does not match its provenance hash");
        require(String.valueOf(provenance.get("origin"))
                        .startsWith("Original Magrathea artwork"),
                "The packaged presentation asset is not declared original Magrathea work");
        require(provenance.get("thirdPartySource") == null,
                "The original Magrathea asset unexpectedly has a third-party source");
        @SuppressWarnings("unchecked")
        List<String> imageSources = (List<String>) browser.evaluate("""
                [...document.images].map((image) => image.getAttribute('src'))
                """);
        require(imageSources.equals(List.of("/app/magrathea-orbit.svg")),
                "The product loaded an unreviewed presentation image: " + imageSources);
        require(browser.resourceUrls().stream().allMatch(this::isSameOriginResource),
                "Chrome loaded a cross-origin presentation resource");
    }

    void assertAuthorizationFilteredRepositoryBoundaries() {
        require(repositoryId != null && platformGroupId != null,
                "The canonical nested SQLite catalog was not seeded");
        require(catalogStore != null && pullRequestStore != null,
                "The real SQLite catalog and pull-request stores are unavailable");
        require(hostedReads != null && provisioning != null,
                "The real JGit hosted-repository adapters are unavailable");
        require(Files.isRegularFile(
                        provisioning.repositoryDirectory(repositoryId).resolve("config")),
                "The seeded hosted repository is not a physical bare JGit repository");
        require(backendStatus("/api/repositories/" + repositoryId, null) == 401,
                "The protected backend repository detail is not bearer-strict");
        require(backendStatus("/api/repositories/" + repositoryId, AUTHORIZATION) == 200,
                "The protected backend rejected the labelled proxy credential");
        require(backendStatus("/api/repositories/" + repositoryId + "/tree", null) == 401,
                "The protected JGit tree response is not authorization-filtered");
        require(backendStatus(
                        "/api/repositories/" + repositoryId + "/pull-requests", null) == 401,
                "The protected SQLite pull-request response is not authorization-filtered");
        backendCredentialBoundaryVerified = true;
    }

    void assertCompleteBoundedRepositoryFacts(
            String refName, String documentPath, String pullRequestId) {
        requireEquals("main", refName, "scenario ref");
        requireEquals(README_PATH, documentPath, "scenario project document");
        requireEquals(PULL_REQUEST_ID, pullRequestId, "scenario pull request");

        repositoryTruth = apiJson("/api/repositories/" + repositoryId);
        treeTruth = apiJson("/api/repositories/" + repositoryId + "/tree");
        commitsTruth = apiJson("/api/repositories/" + repositoryId + "/commits");
        readmeTruth = apiJson("/api/repositories/" + repositoryId
                + "/file?commitId=" + mainCommitId + "&path=" + README_PATH);
        pullRequestsTruth = apiJson("/api/repositories/" + repositoryId + "/pull-requests");
        pullRequestDetailTruth = apiJson("/api/repositories/" + repositoryId
                + "/pull-requests/" + PULL_REQUEST_ID);

        requireEquals(repositoryId.toString(), repositoryTruth.get("repositoryId"),
                "repository detail identity");
        requireEquals(CANONICAL_PATH, repositoryTruth.get("canonicalPath"),
                "repository detail canonical path");
        requireEquals(MAIN_REF, treeTruth.get("ref"), "complete root-tree ref");
        requireEquals(mainCommitId, treeTruth.get("commitId"),
                "complete root-tree commit");
        requireEquals("", treeTruth.get("treePath"), "complete root-tree path");
        List<Map<String, Object>> entries = mapList(treeTruth.get("entries"));
        requireEquals(List.of(README_PATH, PROJECT_FILE_PATH, "src"),
                entries.stream().map(entry -> String.valueOf(entry.get("path"))).toList(),
                "exact complete root-tree entries");
        Map<String, Object> treePage = map(treeTruth.get("page"));
        require(booleanValue(treePage.get("complete"))
                        && !booleanValue(treePage.get("truncated"))
                        && number(treePage, "limit") >= entries.size(),
                "The root tree is not explicitly complete and bounded");

        requireEquals(MAIN_REF, commitsTruth.get("ref"), "bounded history ref");
        requireEquals(mainCommitId, commitsTruth.get("capturedTip"),
                "bounded history captured tip");
        List<Map<String, Object>> commits = mapList(commitsTruth.get("commits"));
        require(commits.size() == 2,
                "The complete bounded main history must contain exactly two commits");
        requireEquals(List.of(mainCommitId, baseCommitId),
                commits.stream().map(commit -> String.valueOf(commit.get("objectId"))).toList(),
                "bounded history commit order");
        requireEquals(List.of(baseCommitId), stringList(commits.get(0).get("parents")),
                "main commit parent");
        require(stringList(commits.get(1).get("parents")).isEmpty(),
                "base commit must be a root commit");
        Map<String, Object> historyPage = map(commitsTruth.get("page"));
        require(booleanValue(historyPage.get("complete"))
                        && !booleanValue(historyPage.get("truncated"))
                        && number(historyPage, "limit") >= commits.size(),
                "The commit history is not explicitly complete and bounded");

        requireEquals(repositoryId.toString(), readmeTruth.get("repositoryId"),
                "README repository identity");
        requireEquals(mainCommitId, readmeTruth.get("commitId"),
                "README exact commit");
        requireEquals(README_PATH, readmeTruth.get("path"), "README exact path");
        requireEquals(README_CONTENT, new String(Base64.getDecoder().decode(
                        String.valueOf(readmeTruth.get("content"))), StandardCharsets.UTF_8),
                "README exact bytes");

        requireEquals(List.of(PULL_REQUEST_ID),
                stringList(pullRequestsTruth.get("pullRequests")),
                "complete current open pull-request collection");
        require(pullRequestStore.count().block() == 1,
                "The SQLite pull-request store must contain exactly PR 42");
        requireEquals(PULL_REQUEST_ID, pullRequestDetailTruth.get("pullRequestId"),
                "pull-request detail identity");
        requireEquals("OPEN", pullRequestDetailTruth.get("status"),
                "pull-request detail status");
        requireEquals(FEATURE_REF, pullRequestDetailTruth.get("sourceRef"),
                "pull-request source ref");
        requireEquals(MAIN_REF, pullRequestDetailTruth.get("targetRef"),
                "pull-request target ref");
        requireEquals(featureCommitId, pullRequestDetailTruth.get("sourceTip"),
                "pull-request source tip");
        requireEquals(mainCommitId, pullRequestDetailTruth.get("targetTip"),
                "pull-request target tip");
        require(Boolean.TRUE.equals(((ResolvePrincipalReadPermissionPort) pullRequestStore)
                        .mayRead(repositoryId.toString(), PRINCIPAL).block()),
                "The current SQLite pull-request read permission is absent");
        require(Boolean.TRUE.equals(((ResolvePrincipalViewPullRequestPort) pullRequestStore)
                        .mayView(repositoryId.toString(), PULL_REQUEST_ID, PRINCIPAL).block()),
                "The current SQLite PR 42 view permission is absent");

        Path gitDirectory = provisioning.repositoryDirectory(repositoryId);
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile()).setBare().build()) {
            requireEquals(mainCommitId, repository.resolve(MAIN_REF).name(),
                    "physical main ref");
            requireEquals(featureCommitId, repository.resolve(FEATURE_REF).name(),
                    "physical feature ref");
        } catch (IOException failure) {
            throw new AssertionError("The physical JGit refs could not be verified", failure);
        }
    }

    void assertNoRepositoryFactSubstitution() {
        assertProductionBundleStrictAndUnpatched();
        String productionBundle = new String(packagedBundle, StandardCharsets.UTF_8);
        String visualPreviewBundle = new String(previewBundle, StandardCharsets.UTF_8);
        require(!productionScriptPath.equals(previewScriptPath)
                        && !java.util.Arrays.equals(packagedBundle, previewBundle),
                "The browser is not exercising a separately built visual-preview entry");
        require(!productionBundle.contains(TEST_BEARER)
                        && !visualPreviewBundle.contains(TEST_BEARER),
                "A frontend bundle contains the labelled server-side credential");
        for (String repositoryFact : List.of(
                repositoryId.toString(), mainCommitId, featureCommitId,
                README_CONTENT.strip(), CANONICAL_PATH)) {
            require(!productionBundle.contains(repositoryFact)
                            && !visualPreviewBundle.contains(repositoryFact),
                    "A frontend bundle embeds a seeded repository fact: " + repositoryFact);
        }
        require(catalogStore.getClass() == SqliteNamespaceCatalogAdapter.class,
                "The namespace facts do not use the real SQLite adapter");
        require(pullRequestStore.getClass() == SqlitePullRequestRepositoryAdapter.class,
                "The pull-request facts do not use the real SQLite adapter");
        require(hostedReads.getClass() == LocalBareHostedRepositoryReadAdapter.class,
                "The repository facts do not use the real JGit read adapter");
    }

    void followRepositoryFromCanonicalNamespace(
            String principal,
            String repositoryName,
            String canonicalNamespace,
            int width,
            int height) {
        requireEquals(PRINCIPAL, principal, "browser principal");
        requireEquals(REPOSITORY_NAME, repositoryName, "browser repository");
        requireEquals(GROUP_PATH, canonicalNamespace, "canonical namespace");
        require(width == 1440 && height == 900,
                "The initial approved viewport must be exactly 1440x900");
        require(engineeringGroupId != null && platformGroupId != null,
                "The canonical group identities were not seeded");

        rootGroupsTruth = apiJson("/api/groups");
        engineeringGroupTruth = apiJson(
                "/api/groups/" + engineeringGroupId.value());
        platformGroupTruth = apiJson(
                "/api/groups/" + platformGroupId.value());

        browserProxyStartIndex = proxyInvocations.size();
        browser = ReqWeb003CdpBrowser.launch();
        browser.setViewport(width, height, false);
        browser.navigate(appUrl(rootGroupsHash()));
        waitForRootGroup();
        require(Boolean.TRUE.equals(browser.evaluate(
                        "globalThis.fetch.toString().includes('[native code]')"
                                + " && navigator.serviceWorker?.controller == null")),
                "The packaged browser boundary replaced Fetch or installed a service worker");
        rootGroupSnapshot = browser.evaluateMap(localLabelSnapshotExpression());
        localLabelPointerEvidence.clear();

        ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
        localLabelPointerEvidence.add(browser.physicalClick(
                groupEntityExpression(
                        engineeringGroupId, "engineering", "engineering"),
                "follow group engineering"));
        waitForCanonicalGroup(
                engineeringGroupId,
                "engineering",
                "engineering",
                groupEntityExpression(platformGroupId, GROUP_PATH, "platform"));
        assertCleanActionCheck("engineering group destination", checkpoint);
        engineeringGroupSnapshot = browser.evaluateMap(localLabelSnapshotExpression());

        checkpoint = browser.markObservations();
        localLabelPointerEvidence.add(browser.physicalClick(
                groupEntityExpression(platformGroupId, GROUP_PATH, "platform"),
                "follow group platform"));
        waitForGroupRepository();
        assertCleanActionCheck("platform group destination", checkpoint);
        groupSnapshot = browser.evaluateMap(localLabelSnapshotExpression());

        repositoryCardHash = String.valueOf(browser.evaluate(
                "(" + repositoryEntityExpression() + ")?.getAttribute('href') ?? ''"));
        requireEquals(codeHash(), repositoryCardHash,
                "canonical repository-card destination");
        initialHistoryLength = ((Number) browser.evaluate("history.length")).intValue();
        String initialHash = String.valueOf(browser.evaluate("location.hash"));
        checkpoint = browser.markObservations();
        initialRepositoryPointer = browser.physicalClick(
                repositoryEntityExpression(), "follow repository road-runner");
        waitForDestination(Destination.CODE);
        assertCleanActionCheck("initial repository destination", checkpoint);
        finalHistoryLength = ((Number) browser.evaluate("history.length")).intValue();
        initialHashTrace = List.of(
                initialHash, String.valueOf(browser.evaluate("location.hash")));
        desktopRepositorySnapshot = browser.evaluateMap(v3RepositorySnapshotExpression());
    }

    void assertDefaultCodeWorkspace(String expectedCanonicalPath) {
        requireEquals(CANONICAL_PATH, expectedCanonicalPath, "canonical repository path");
        requireEquals(codeHash(), browser.evaluate("location.hash"),
                "default Code canonical hash");
        requireEquals(CANONICAL_PATH, desktopRepositorySnapshot.get("canonicalPath"),
                "default Code repository identity");
        requireEquals(repositoryId.toString(), desktopRepositorySnapshot.get("repositoryId"),
                "default Code RepositoryId identity");
        requireEquals(REPOSITORY_NAME, desktopRepositorySnapshot.get("localRepositoryName"),
                "default Code local repository heading");
        requireEquals("Code", desktopRepositorySnapshot.get("activeSection"),
                "default selected repository section");
        require(number(desktopRepositorySnapshot, "rootEntryCount") == 3,
                "The default Code workspace lacks the complete three-entry root tree");
        require(!booleanValue(desktopRepositorySnapshot.get("overviewPresent")),
                "A fabricated repository overview precedes the Code workspace");
    }

    void assertSingleSemanticCodeDestination() {
        requireEquals(List.of(groupHash(), codeHash()), initialHashTrace,
                "repository-to-Code observed hashes");
        require(finalHistoryLength == initialHistoryLength + 1,
                "Repository entry did not create exactly one Code history destination");
        requireEquals(codeHash(), repositoryCardHash,
                "repository link and Code deep link");
        requireEquals("SPAN", desktopRepositorySnapshot.get("activeCodeTag"),
                "selected Code surface semantic element");
        requireEquals("page", desktopRepositorySnapshot.get("activeCodeCurrent"),
                "selected Code surface state");
        require(initialHashTrace.stream().noneMatch(hash ->
                        hash.contains("overview") || hash.matches(".*/repositories/[^/]+$")),
                "The repository journey entered a separate overview destination");
    }

    void assertV8ContentFirstComposition(List<Map<String, String>> rows) {
        v8().assertContentFirstComposition(rows);
    }

    void assertNoDashboardHeroRunwayOrFullWidthToolbar() {
        v8().assertNoDashboardHeroRunwayOrFullWidthToolbar();
    }

    void assertV8ToolbarFormsInOrder(List<Map<String, String>> rows) {
        v8().assertToolbarFormsInOrder(rows);
    }

    void assertV8ToolbarFormsAreNumberFreeInertAndReasoned() {
        v8().assertToolbarFormsAreNumberFreeInertAndReasoned();
    }

    void assertV8ToolbarFormsHaveNoInteractionSemantics() {
        v8().assertToolbarFormsHaveNoInteractionSemantics();
    }

    void assertV8FinalCodeSilhouette(
            int expectedWidth,
            int expectedHeight,
            String expectedBackground,
            String expectedLabel) {
        v8().assertFinalCodeSilhouette(
                expectedWidth, expectedHeight, expectedBackground, expectedLabel);
    }

    void assertV8FinalCodeDisclosure(String expectedDisclosure) {
        v8().assertFinalCodeDisclosure(expectedDisclosure);
    }

    void assertRefreshCompletelyAbsent() {
        v8().assertRefreshAbsent(registeredIconAssets());
    }

    void assertV8DesktopGeometry(
            int referenceWidth,
            int referenceHeight,
            int desktopWidth,
            int desktopHeight,
            List<Map<String, String>> rows) {
        v8().assertDesktopGeometry(
                referenceWidth,
                referenceHeight,
                desktopWidth,
                desktopHeight,
                rows);
    }

    void captureV9CommonAxisSurfaceGeometry(
            int axisWidth, List<Map<String, String>> rows) {
        v8().captureCommonAxisSurfaceGeometry(axisWidth, rows);
    }

    void assertV9CommonAxisFormula(int axisWidth, int rightEdgeSpan) {
        v8().assertCommonAxisFormula(axisWidth, rightEdgeSpan);
    }

    void assertV9CommonAxisCoordinates(List<Map<String, String>> rows) {
        v8().assertExpectedCommonAxisCoordinates(rows);
    }

    void assertV9OuterSurfaceEdgesWithinOnePixel() {
        v8().assertOuterSurfacesWithinCommonAxis();
    }

    void assertV9NoSurfaceExtendsBeyondCommonAxis() {
        v8().assertNoSurfaceExtendsBeyondCommonAxis();
    }

    void assertV9BoundingRectangleCoverage(
            int expectedPrimaryWidth,
            int expectedGap,
            int expectedSidebarWidth) {
        v8().assertBoundingRectangleCoverage(
                expectedPrimaryWidth, expectedGap, expectedSidebarWidth);
    }

    void assertV9MobileSharedGutters(int width, int height) {
        v8().assertMobileSharedGutters(width, height);
    }

    void assertV9ResponsiveBoundaryAtPhysicalViewports(
            String overflowRegion,
            String overflowLabel,
            List<Map<String, String>> rows) {
        v8().assertResponsiveBoundaryAtPhysicalViewports(
                overflowRegion, overflowLabel, rows);
    }

    void assertV8DesktopRoundingWithinOnePixel() {
        v8().assertDesktopRoundingWithinOnePixel(
                V8_GEOMETRY_GHERKIN_COMMIT,
                V8_DESKTOP_WORKSPACE_WIDTH,
                V8_DESKTOP_PRIMARY_WIDTH,
                V8_DESKTOP_GAP_WIDTH,
                V8_DESKTOP_SIDEBAR_WIDTH,
                V8_GO_TO_FILE_WIDTH,
                V8_DESKTOP_ROUNDING_TOLERANCE);
    }

    void assertAvailableRepositoryValuesUseAuthorizedResponsesAndRelations() {
        Map<String, Object> rendered = browser.evaluateMap("""
                (() => {
                  const identity = document.querySelector('.repository-identity');
                  const currentRef = document.querySelector(
                    '[data-widget-id="current-ref"],'
                    + '[data-control-id="revision-selector"]');
                  const commit = document.querySelector(
                    '.commit-row,[data-widget-id="latest-commit"],'
                    + '[data-control-id="captured-commit-summary"]');
                  const link = (id) => document.querySelector(
                    `[data-widget-id="${id}"],[data-control-id="${id}"]`)
                    ?.getAttribute('data-hal-href') ?? '';
                  return {
                    repositoryId: identity?.getAttribute('data-repository-id') ?? '',
                    canonicalPath: identity?.getAttribute('data-repository-path') ?? '',
                    selectedRef: currentRef?.getAttribute('data-repository-ref')
                      ?? currentRef?.querySelector('[data-fact-key="local-ref"]')
                        ?.getAttribute('data-fact-value') ?? '',
                    commit: commit?.getAttribute('data-latest-commit')
                      ?? commit?.querySelector('[data-fact-key="commit"]')
                        ?.getAttribute('data-fact-value') ?? '',
                    entries: [...document.querySelectorAll('[data-entry-name]')]
                      .map((node) => node.getAttribute('data-entry-name')),
                    codeHref: link('code-navigation'),
                    commitsHref: link('commits-navigation'),
                    pullRequestsHref: link('pull-requests-navigation')
                  };
                })()
                """);
        requireEquals(repositoryId.toString(), rendered.get("repositoryId"),
                "available repository identity");
        requireEquals(CANONICAL_PATH, rendered.get("canonicalPath"),
                "available canonical repository path");
        String selectedRef = String.valueOf(rendered.get("selectedRef"));
        require(MAIN_REF.equals(selectedRef) || "main".equals(selectedRef),
                "The visible selected ref does not come from the current authorized response;"
                        + " observed=" + selectedRef);
        requireEquals(mainCommitId, rendered.get("commit"),
                "available current commit identity");
        requireEquals(
                mapList(treeTruth.get("entries")).stream()
                        .map(entry -> String.valueOf(entry.get("path"))).toList(),
                stringList(rendered.get("entries")),
                "available current root entries");
        requireEquals(link(repositoryTruth, "urn:magrathea-git:rel:code-tree"),
                rendered.get("codeHref"), "available Code advertised relation");
        requireEquals(link(repositoryTruth, "urn:magrathea-git:rel:commits"),
                rendered.get("commitsHref"), "available Commits advertised relation");
        requireEquals(link(repositoryTruth, "urn:magrathea-git:rel:pull-requests"),
                rendered.get("pullRequestsHref"),
                "available Pull requests advertised relation");
        List<ReqWeb003CdpBrowser.BrowserRequest> liveDataRequests = browser.requests().stream()
                .filter(request -> request.pathAndQuery().startsWith(
                        "/api/repositories/" + repositoryId))
                .toList();
        require(liveDataRequests.stream().anyMatch(request ->
                        request.pathAndQuery().equals(
                                "/api/repositories/" + repositoryId)),
                "The browser did not obtain the current authorized repository response");
        assertCredentialFreeProxyCoverage(
                liveDataRequests, "available repository live-data browser requests");
    }

    void assertDisplayedNumbersUseCompleteCurrentResponses() {
        require(booleanValue(map(treeTruth.get("page")).get("complete"))
                        && !booleanValue(map(treeTruth.get("page")).get("truncated"))
                        && booleanValue(map(commitsTruth.get("page")).get("complete"))
                        && !booleanValue(map(commitsTruth.get("page")).get("truncated"))
                        && pullRequestStore.count().block() == 1,
                "A displayed V8 repository number lacks a complete current source");
        Map<String, Object> facts = browser.evaluateMap("""
                (() => {
                  const commitCount = document.querySelector(
                    '[data-fact-key="commit-count"]');
                  const pullRequest = document.querySelector(
                    '[data-fact-key="pull-request-number"],'
                    + '[data-pull-request-id="42"]');
                  return {
                    commitCount: commitCount?.getAttribute('data-fact-value')
                      ?? commitCount?.textContent.match(/\\d+/u)?.[0] ?? '',
                    pullRequest: pullRequest?.getAttribute('data-fact-value')
                      ?? pullRequest?.getAttribute('data-pull-request-id') ?? '',
                    commitScope: commitCount?.closest('[data-response-scope]')
                      ?.getAttribute('data-response-scope')
                      ?? commitCount?.getAttribute('data-response-scope') ?? ''
                  };
                })()
                """);
        requireEquals("2", facts.get("commitCount"),
                "complete bounded commit count");
        requireEquals(PULL_REQUEST_ID, facts.get("pullRequest"),
                "complete current pull-request fact");
        require(!String.valueOf(facts.get("commitScope")).isBlank(),
                "The displayed commit count does not disclose its bounded response scope");
        v8().assertPlannedSurfacesContainNoNumbers();
    }

    void assertIntegratedRowsUseCurrentRepositoryData() {
        Map<String, Object> rows = browser.evaluateMap("""
                (() => {
                  const commit = document.querySelector(
                    '.commit-row,[data-control-id="captured-commit-summary"],'
                    + '[data-widget-id="captured-commit-summary"]');
                  const fileNodes = [...document.querySelectorAll('[data-entry-name]')];
                  const fileRows = fileNodes.map((node) =>
                    node.closest('.file-row,tr,li') ?? node);
                  return {
                    commit: commit?.getAttribute('data-latest-commit')
                      ?? commit?.querySelector('[data-fact-key="commit"]')
                        ?.getAttribute('data-fact-value')
                      ?? commit?.querySelector('code')?.textContent.trim() ?? '',
                    entries: fileNodes.map((node) =>
                      node.getAttribute('data-entry-name')),
                    unsupportedMetadata: fileRows.reduce((count, row) => count
                      + row.querySelectorAll(
                        '.file-actor,.file-author,.file-message,.file-timestamp,'
                        + '[data-file-actor],[data-file-message],[data-file-timestamp]')
                        .length, 0),
                    commitInsideFrame: Boolean(commit?.closest('.code-browser')),
                    rowsInsideFrame: fileRows.every((row) =>
                      Boolean(row.closest('.code-browser')))
                  };
                })()
                """);
        requireEquals(mainCommitId, rows.get("commit"),
                "integrated current commit row");
        requireEquals(
                mapList(treeTruth.get("entries")).stream()
                        .map(entry -> String.valueOf(entry.get("path"))).toList(),
                stringList(rows.get("entries")),
                "integrated current file rows");
        require(number(rows, "unsupportedMetadata") == 0
                        && booleanValue(rows.get("commitInsideFrame"))
                        && booleanValue(rows.get("rowsInsideFrame")),
                "The integrated live rows are outside the file frame or fabricate per-file"
                        + " actors/messages/timestamps; observed=" + rows);
    }

    void assertV8UnboxedSidebar(List<Map<String, String>> rows) {
        v8().assertUnboxedSidebar(
                rows,
                CANONICAL_PATH,
                MAIN_REF,
                "Road Runner is the repository-first Magrathea Git example project.");
    }

    void assertV8SidebarDisclosuresAreInert(String plannedLabel) {
        v8().assertSidebarDisclosuresAreInert(plannedLabel);
    }

    void assertStaleResponseCannotReplaceNewerDestination() {
        navigateFresh(Destination.CODE, 1440, 900);
        ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
        browser.physicalClick(
                "document.querySelector('[data-widget-id=\"commits-navigation\"],"
                        + "[data-control-id=\"commits-navigation\"]')",
                "start older Commits destination");
        browser.physicalClick(
                "document.querySelector('[data-widget-id=\"pull-requests-navigation\"],"
                        + "[data-control-id=\"pull-requests-navigation\"]')",
                "select newer Pull requests destination");
        waitForDestination(Destination.PULL_REQUESTS);
        browser.evaluate("new Promise((resolve) => setTimeout(() => resolve(true), 250))");
        Map<String, Object> settled = browser.evaluateMap(destinationContextExpression());
        requireEquals(pullRequestsHash(), settled.get("hash"),
                "newer canonical destination after competing responses");
        require(destinationMatchesContext(Destination.PULL_REQUESTS, settled)
                        && number(settled, "commitCount") == 0,
                "An older response replaced the newer Pull requests destination; observed="
                        + settled);
        assertCleanActionCheck("stale-response rejection", checkpoint);
        staleResponseVerified = true;
    }

    void assertAvailableAndPlannedStatesAreTextual() {
        v8().assertAvailableAndPlannedStatesAreTextual();
    }

    void assertV8MobileComposition(int width, int height, String overflowLabel) {
        v8().assertMobileComposition(width, height, overflowLabel);
    }

    void assertV8MobileHasNoOverlapClippingOrHiddenContext() {
        v8().assertMobileHasNoOverlapClippingOrHiddenContext();
    }

    void assertProductionAndPreviewBuildSeparation(String previewScriptName) {
        assertProductionBundleStrictAndUnpatched();
        require(visualPreviewRoot != null
                        && Files.isRegularFile(visualPreviewRoot.resolve("index.html"))
                        && !productionScriptPath.equals(previewScriptPath)
                        && java.util.Arrays.equals(previewIndex, liveBytes("/app/index.html"))
                        && java.util.Arrays.equals(previewBundle, liveBytes(previewScriptPath))
                        && java.util.Arrays.equals(previewStyle, liveBytes(previewStylePath)),
                "The browser origin is not serving the separately built visual-preview assets");
        v8().assertProductionAndPreviewBuildSeparation(previewScriptName);
    }

    void assertBrowserCarriesNoCredential() {
        v8().assertBrowserCarriesNoCredential();
        List<ReqWeb003CdpBrowser.BrowserRequest> apiRequests = browser.requests().stream()
                .filter(request -> isApiPath(URI.create(request.url()).getRawPath()))
                .toList();
        assertCredentialFreeProxyCoverage(apiRequests, "all browser API requests");
        require(backendCredentialBoundaryVerified && runtimeProxyProbeVerified,
                "The protected backend 401/200 boundary or preview proxy probe is absent");
        browserProxyBoundaryVerified = true;
    }

    void assertNoCredentialMaterialInBrowserOrPackagedAssets() {
        String previewStatic = new String(previewIndex, StandardCharsets.UTF_8)
                + new String(previewBundle, StandardCharsets.UTF_8)
                + new String(previewStyle, StandardCharsets.UTF_8);
        require(!previewStatic.contains(TEST_BEARER)
                        && !new String(liveBytes("/app/index.html"), StandardCharsets.UTF_8)
                                .contains(TEST_BEARER)
                        && !new String(liveBytes(previewScriptPath), StandardCharsets.UTF_8)
                                .contains(TEST_BEARER)
                        && !new String(liveBytes(previewStylePath), StandardCharsets.UTF_8)
                                .contains(TEST_BEARER),
                "The visual-preview HTML, JavaScript, or CSS exposes the proxy credential");
        require(browserProxyInvocations().stream().allMatch(invocation ->
                        !invocation.browserAuthorizationPresent()
                                && !invocation.browserCookiePresent()
                                && invocation.labelledBearerAdded()),
                "Browser-facing proxy evidence contains credential-bearing inbound traffic");
        v8().assertNoCredentialMaterialInBrowserOrPackagedAssets();
    }

    void assertOnlyAuthorizedOriginalOrSemanticAssets() {
        iconManifest = servedJson("/app/assets/forge-icons-v3/icon-provenance.json");
        v8().assertAuthorizedAssetRoles(registeredIconAssets());
    }

    void assertCompleteV8AssetProvenance() {
        if (iconManifest == null) {
            iconManifest = servedJson("/app/assets/forge-icons-v3/icon-provenance.json");
        }
        assertCompleteAssetProvenanceAndAuthorization();
        assertMissingSpdxRemainsNeedsReview();
    }

    void assertDeployedProvenanceReferencesExposeNoPrivatePaths() {
        new ReqWeb003DeployedProvenanceAssertions(repositoryRoot())
                .assertFreshlyRebuiltOutputsExposeNoPrivatePaths();
    }

    void assertNoReferenceRasterCopiedDataOrVendorSurface() {
        v8().assertNoReferenceRasterCopiedDataOrVendorSurface(
                repositoryId.toString(), mainCommitId, CANONICAL_PATH);
        assertVendorFreeProductChromeAndIcons();
    }

    void assertV8CompletionEvidenceBoundary() {
        v8().assertInternalV8EvidenceComplete();
        require(journeyEvidence.size() == 28
                        && restorationEvidence.size() == 32
                        && layoutEvidence.keySet().equals(Set.of("1440x900", "390x844"))
                        && staleResponseVerified
                        && iconManifest != null
                        && backendCredentialBoundaryVerified
                        && runtimeProxyProbeVerified
                        && browserProxyBoundaryVerified,
                "V8 status promotion lacks current browser, real-data, restoration, stale-response,"
                        + " responsive, asset, or credential-boundary evidence");
    }

    void assertCanonicalUuidHashesAndHalLinksRemainAuthoritative() {
        require(rootGroupsTruth != null && engineeringGroupTruth != null
                        && platformGroupTruth != null && repositoryTruth != null,
                "Canonical HAL identity evidence is incomplete");
        Map<String, Object> engineeringTruth = itemBy(
                mapList(rootGroupsTruth.get("groups")),
                "groupId",
                engineeringGroupId.value().toString(),
                "root engineering HAL representation");
        Map<String, Object> platformTruth = itemBy(
                mapList(engineeringGroupTruth.get("children")),
                "groupId",
                platformGroupId.value().toString(),
                "engineering/platform HAL representation");
        Map<String, Object> engineeringCard = visibleCard(
                rootGroupSnapshot, "group", "engineering");
        Map<String, Object> platformCard = visibleCard(
                engineeringGroupSnapshot, "group", "platform");
        Map<String, Object> repositoryCard = visibleCard(
                groupSnapshot, "repository", REPOSITORY_NAME);

        requireEquals(rootGroupsHash(), rootGroupSnapshot.get("hash"),
                "root group canonical hash");
        requireEquals(engineeringGroupHash(), engineeringGroupSnapshot.get("hash"),
                "engineering GroupId hash");
        requireEquals(groupHash(), groupSnapshot.get("hash"),
                "platform GroupId hash");
        requireEquals(codeHash(), desktopRepositorySnapshot.get("hash"),
                "repository RepositoryId hash");

        requireEquals(engineeringGroupId.value().toString(),
                engineeringCard.get("groupId"), "engineering card GroupId");
        requireEquals("engineering", engineeringCard.get("groupRoute"),
                "engineering card canonical route");
        requireEquals(engineeringGroupHash(), engineeringCard.get("href"),
                "engineering card UUID hash");
        requireEquals(link(engineeringTruth, "self"), engineeringCard.get("halHref"),
                "engineering card HAL self link");

        requireEquals(platformGroupId.value().toString(),
                platformCard.get("groupId"), "platform card GroupId");
        requireEquals(GROUP_PATH, platformCard.get("groupRoute"),
                "platform card canonical route");
        requireEquals(groupHash(), platformCard.get("href"),
                "platform card UUID hash");
        requireEquals(link(platformTruth, "self"), platformCard.get("halHref"),
                "platform card HAL self link");

        requireEquals(repositoryId.toString(), repositoryCard.get("repositoryId"),
                "repository card RepositoryId");
        requireEquals(CANONICAL_PATH, repositoryCard.get("repositoryPath"),
                "repository card canonical route");
        requireEquals(codeHash(), repositoryCard.get("href"),
                "repository card UUID hash");
        requireEquals(link(repositoryTruth, "self"), repositoryCard.get("halHref"),
                "repository card HAL self link");
        requireEquals(repositoryId.toString(), desktopRepositorySnapshot.get("repositoryId"),
                "repository identity diagnostic RepositoryId");
        requireEquals(CANONICAL_PATH, desktopRepositorySnapshot.get("canonicalPath"),
                "repository identity diagnostic canonical path");
        requireEquals("engineering", engineeringTruth.get("route"),
                "engineering HAL canonical route");
        requireEquals(GROUP_PATH, platformGroupTruth.get("route"),
                "platform HAL canonical route");
        requireEquals(CANONICAL_PATH, repositoryTruth.get("canonicalPath"),
                "repository HAL canonical route");

        List<ReqWeb003CdpBrowser.BrowserRequest> identityRequests = browser.requests().stream()
                .filter(request -> request.pathAndQuery().startsWith("/api/groups")
                        || request.pathAndQuery().startsWith("/api/repositories"))
                .toList();
        assertCredentialFreeProxyCoverage(
                identityRequests, "canonical GroupId and RepositoryId browser requests");
        require(localLabelPointerEvidence.size() == 2
                        && localLabelPointerEvidence.stream().allMatch(pointer ->
                                pointer.trusted() && pointer.hitTarget()
                                        && !pointer.visibleText().isBlank()),
                "The local group identity path was not exercised by trusted physical input");
    }

    void assertVisibleBreadcrumbUsesLocalLabels(
            String expectedBreadcrumb, String forbiddenBreadcrumb) {
        List<String> expected = List.of(expectedBreadcrumb.split(" / ", -1));
        List<String> observed = mapList(desktopRepositorySnapshot.get("breadcrumbs")).stream()
                .map(crumb -> String.valueOf(crumb.get("visibleLabel")))
                .toList();
        assertLocalLabelSequence(observed, expected, "repository breadcrumb");
        require(!String.join(" / ", observed).equals(forbiddenBreadcrumb),
                "The visible breadcrumb repeated ancestor-prefixed canonical labels");
    }

    void assertGroupCardsAndHeadingsUseLocalSlugs(List<Map<String, String>> rows) {
        Map<String, String> expected = new LinkedHashMap<>();
        for (Map<String, String> row : rows) {
            String canonical = row.get("canonical group");
            String visible = row.get("visible local slug");
            require(canonical != null && visible != null,
                    "A local group-label row is incomplete");
            require(expected.put(canonical, visible) == null,
                    "A canonical group appears more than once: " + canonical);
        }
        requireEquals(Map.of(
                        "engineering", "engineering",
                        GROUP_PATH, "platform"),
                expected,
                "approved canonical-to-local group labels");

        Map<String, Object> engineeringCard = visibleCard(
                rootGroupSnapshot, "group", expected.get("engineering"));
        Map<String, Object> engineeringHeading = heading(engineeringGroupSnapshot);
        Map<String, Object> platformCard = visibleCard(
                engineeringGroupSnapshot, "group", expected.get(GROUP_PATH));
        Map<String, Object> platformHeading = heading(groupSnapshot);
        requireEquals("engineering", engineeringCard.get("groupRoute"),
                "engineering card canonical context");
        requireEquals("engineering", engineeringHeading.get("canonicalPath"),
                "engineering heading canonical context");
        requireEquals(GROUP_PATH, platformCard.get("groupRoute"),
                "platform card canonical context");
        requireEquals(GROUP_PATH, platformHeading.get("canonicalPath"),
                "platform heading canonical context");
        for (Map<String, Object> label : List.of(
                engineeringCard, engineeringHeading, platformCard, platformHeading)) {
            String visible = String.valueOf(label.get("visibleLabel"));
            require(!visible.contains("/")
                            && !visible.equals(GROUP_PATH),
                    "A visible group card/heading repeats an ancestor prefix: " + visible);
        }
    }

    void assertRepositoryCardsAndHeadingsUseLocalName(
            String repositoryName, String owningNamespace) {
        requireEquals(REPOSITORY_NAME, repositoryName, "local repository name");
        requireEquals(GROUP_PATH, owningNamespace, "owning namespace");
        Map<String, Object> repositoryCard = visibleCard(
                groupSnapshot, "repository", repositoryName);
        requireEquals(CANONICAL_PATH, repositoryCard.get("repositoryPath"),
                "repository-card canonical context");
        requireEquals(repositoryName, desktopRepositorySnapshot.get("localRepositoryName"),
                "repository local heading");
        requireEquals(CANONICAL_PATH, desktopRepositorySnapshot.get("canonicalPath"),
                "repository-heading canonical context");

        List<Map<String, Object>> breadcrumbs =
                mapList(desktopRepositorySnapshot.get("breadcrumbs"));
        List<String> labels = breadcrumbs.stream()
                .map(crumb -> String.valueOf(crumb.get("visibleLabel")))
                .toList();
        assertLocalLabelSequence(
                labels,
                List.of("Groups", "engineering", "platform", repositoryName),
                "repository owning-namespace context");
        requireEquals("A", breadcrumbs.get(1).get("tag"),
                "engineering namespace breadcrumb role");
        requireEquals(engineeringGroupHash(), breadcrumbs.get(1).get("href"),
                "engineering namespace breadcrumb UUID hash");
        requireEquals(link(itemBy(
                        mapList(rootGroupsTruth.get("groups")),
                        "groupId",
                        engineeringGroupId.value().toString(),
                        "engineering namespace breadcrumb truth"), "self"),
                breadcrumbs.get(1).get("halHref"),
                "engineering namespace breadcrumb HAL identity");
        requireEquals("A", breadcrumbs.get(2).get("tag"),
                "platform namespace breadcrumb role");
        requireEquals(groupHash(), breadcrumbs.get(2).get("href"),
                "platform namespace breadcrumb UUID hash");
        requireEquals(link(platformGroupTruth, "self"), breadcrumbs.get(2).get("halHref"),
                "platform namespace breadcrumb HAL identity");
        requireEquals("SPAN", breadcrumbs.get(3).get("tag"),
                "current repository breadcrumb semantics");
    }

    void assertAccessibleNamesDisambiguateLocalLabels() {
        requireAccessibleName(
                visibleCard(rootGroupSnapshot, "group", "engineering"),
                "engineering",
                List.of("Group"),
                "engineering card");
        requireAccessibleName(
                heading(engineeringGroupSnapshot),
                "engineering",
                List.of("Group"),
                "engineering heading");
        requireAccessibleName(
                visibleCard(engineeringGroupSnapshot, "group", "platform"),
                "platform",
                List.of("Group", "engineering"),
                "platform card");
        requireAccessibleName(
                heading(groupSnapshot),
                "platform",
                List.of("Group", "engineering"),
                "platform heading");
        requireAccessibleName(
                visibleCard(groupSnapshot, "repository", REPOSITORY_NAME),
                REPOSITORY_NAME,
                List.of("Repository", "engineering", "platform"),
                "repository card");
        requireAccessibleName(
                Map.of(
                        "visibleLabel", desktopRepositorySnapshot.get("localRepositoryName"),
                        "accessibleName", desktopRepositorySnapshot.get(
                                "repositoryAccessibleName")),
                REPOSITORY_NAME,
                List.of("Repository", "engineering", "platform"),
                "repository heading");
    }

    void assertV3Hierarchy(List<Map<String, String>> hierarchy) {
        requireEquals(List.of(
                        "product context",
                        "repository context",
                        "primary navigation",
                        "primary work",
                        "supporting status"),
                hierarchy.stream().map(row -> row.get("level")).toList(),
                "V3 hierarchy levels");
        require(hierarchy.stream().allMatch(row -> row.get("content") != null
                        && !row.get("content").isBlank()),
                "A V3 hierarchy row lacks its documented content");
        Map<String, Object> observed = browser.evaluateMap("""
                (() => {
                  const product = document.querySelector('.app-header');
                  const collection = document.querySelector(
                    '[data-widget-id="repository-collection-action"]');
                  const repository = document.querySelector('.repository-identity');
                  const snapshot = repository?.querySelector('.snapshot-identity');
                  const navigation = document.querySelector(
                    'nav[aria-label="Repository sections"]');
                  const primary = document.querySelector('.primary-work');
                  const supporting = document.querySelector('.repository-sidebar');
                  const runway = supporting?.querySelector('.repository-runway');
                  const ordered = (left, right) => Boolean(left && right
                    && (left.compareDocumentPosition(right)
                      & Node.DOCUMENT_POSITION_FOLLOWING));
                  return {
                    productVisible: Boolean(product && product.getBoundingClientRect().height > 0),
                    collectionVisible: Boolean(collection),
                    repositoryVisible: Boolean(repository),
                    snapshotVisible: Boolean(snapshot),
                    navigationVisible: Boolean(navigation),
                    primaryVisible: Boolean(primary),
                    supportingVisible: Boolean(supporting),
                    runwayVisible: Boolean(runway),
                    repositoryBeforeNavigation: ordered(repository, navigation),
                    navigationBeforePrimary: ordered(navigation, primary),
                    primaryBeforeSupporting: ordered(primary, supporting)
                  };
                })()
                """);
        for (String key : List.of(
                "productVisible", "collectionVisible", "repositoryVisible",
                "snapshotVisible", "navigationVisible", "primaryVisible",
                "supportingVisible", "runwayVisible", "repositoryBeforeNavigation",
                "navigationBeforePrimary", "primaryBeforeSupporting")) {
            require(booleanValue(observed.get(key)),
                    "The V3 hierarchy condition is absent: " + key);
        }
    }

    void assertExactWidgetClassification(List<Map<String, String>> rows) {
        Map<String, String> expectedStatusById = new LinkedHashMap<>();
        for (Map<String, String> row : rows) {
            String status = row.get("status");
            int declaredCount = Integer.parseInt(row.get("count"));
            List<String> labels = List.of(row.get("widgets").split("; "));
            require(labels.size() == declaredCount,
                    "Widget table count does not match its labels for " + status);
            for (String label : labels) {
                String previous = expectedStatusById.put(widgetId(label), status);
                require(previous == null, "Widget appears in multiple statuses: " + label);
            }
        }
        requireEquals(19, expectedStatusById.size(), "approved widget inventory size");

        List<Map<String, Object>> observed = mapList(browser.evaluate("""
                [...document.querySelectorAll('[data-widget-id]')].map((node) => ({
                  id: node.getAttribute('data-widget-id'),
                  status: node.getAttribute('data-widget-status'),
                  dataStatus: node.getAttribute('data-widget-data-status'),
                  tag: node.tagName,
                  text: node.textContent.replace(/\s+/g, ' ').trim()
                }))
                """));
        require(observed.size() == 19,
                "The rendered workspace does not contain exactly 19 widget roots");
        Map<String, String> observedStatusById = new LinkedHashMap<>();
        for (Map<String, Object> widget : observed) {
            String previous = observedStatusById.put(
                    String.valueOf(widget.get("id")), String.valueOf(widget.get("status")));
            require(previous == null,
                    "A widget root is rendered more than once: " + widget.get("id"));
        }
        requireEquals(expectedStatusById, observedStatusById,
                "exact live/derived-live/planned widget classification");
        requireEquals(Map.of("live", 8L, "derived-live", 4L, "planned", 7L),
                observed.stream().collect(java.util.stream.Collectors.groupingBy(
                        widget -> String.valueOf(widget.get("status")),
                        java.util.stream.Collectors.counting())),
                "rendered widget classification counts");
    }

    void assertLiveWidgetsUseAuthorizedResponsesAndRelations() {
        Map<String, Object> rendered = browser.evaluateMap(v3RepositorySnapshotExpression());
        requireEquals(CANONICAL_PATH, rendered.get("canonicalPath"),
                "repository identity widget");
        requireEquals(MAIN_REF, rendered.get("currentRef"), "current-ref widget");
        requireEquals(mainCommitId, rendered.get("latestCommit"),
                "latest-commit widget");
        requireEquals(List.of(README_PATH, PROJECT_FILE_PATH, "src"),
                stringList(rendered.get("fileNames")), "file-workbench widget");
        requireEquals(README_PATH, rendered.get("projectDocumentPath"),
                "project-document widget source");
        requireEquals(README_CONTENT.strip(),
                String.valueOf(rendered.get("projectDocumentText")).strip(),
                "project-document widget bytes");
        require(String.valueOf(rendered.get("aboutText")).contains(
                        "Road Runner is the repository-first Magrathea Git example project."),
                "About is not derived from the exact project document");
        requireEquals(link(repositoryTruth, "urn:magrathea-git:rel:repositories-navigation"),
                rendered.get("collectionHalHref"), "repository collection relation");
        requireEquals(link(repositoryTruth, "self"),
                rendered.get("refreshHalHref"), "repository refresh relation");
        requireEquals(link(repositoryTruth, "urn:magrathea-git:rel:code-tree"),
                rendered.get("codeHalHref"), "Code advertised relation");
        requireEquals(link(repositoryTruth, "urn:magrathea-git:rel:commits"),
                rendered.get("commitsHalHref"), "Commits advertised relation");
        requireEquals(link(repositoryTruth, "urn:magrathea-git:rel:pull-requests"),
                rendered.get("pullRequestsHalHref"), "Pull requests advertised relation");

        List<ReqWeb003CdpBrowser.BrowserRequest> protectedRequests = browser.requests().stream()
                .filter(request -> request.pathAndQuery().startsWith("/api/repositories/"))
                .toList();
        assertCredentialFreeProxyCoverage(
                protectedRequests, "live repository widget browser requests");
    }

    void assertDerivedValuesUseCompleteBoundaries() {
        Map<String, Object> metrics = browser.evaluateMap(derivedMetricsExpression());
        requireEquals(3L, number(metrics, "codeValue"), "Code root count");
        requireEquals(2L, number(metrics, "commitsValue"), "bounded commit count");
        requireEquals(1L, number(metrics, "pullRequestsValue"),
                "current open pull-request count");
        require(String.valueOf(metrics.get("codeText")).contains("root · complete"),
                "Code count does not disclose its complete root boundary");
        require(String.valueOf(metrics.get("commitsText")).contains(
                        "complete bounded history"),
                "Commit count does not disclose its complete bounded-history boundary");
        require(String.valueOf(metrics.get("pullRequestsText")).contains(
                        "current collection"),
                "Pull-request count does not disclose its current-collection boundary");
        require(booleanValue(map(treeTruth.get("page")).get("complete"))
                        && booleanValue(map(commitsTruth.get("page")).get("complete"))
                        && pullRequestStore.count().block() == 1,
                "A derived value lacks a complete real source");
    }

    void assertRepositoryPulseBoundaries() {
        Map<String, Object> metrics = browser.evaluateMap(derivedMetricsExpression());
        Map<String, Object> pulseValues = map(metrics.get("pulseValues"));
        require(number(pulseValues, "commits") == 2
                        && number(pulseValues, "open-pull-requests") == 1
                        && number(pulseValues, "root-entries") == 3,
                "repository pulse values; observed=" + pulseValues);
        Map<String, Object> boundaries = map(metrics.get("pulseBoundaries"));
        require(String.valueOf(boundaries.get("commits")).contains(
                        "complete bounded history")
                        && String.valueOf(boundaries.get("open-pull-requests")).contains(
                                "current collection")
                        && String.valueOf(boundaries.get("root-entries")).contains(
                                "complete root level"),
                "Repository pulse overclaims wider repository totals");
        require(!String.valueOf(metrics.get("pulseText")).toLowerCase(Locale.ROOT)
                        .contains("total"),
                "Repository pulse labels a bounded value as a repository total");
    }

    void assertUnavailableResponseClearsStaleValues() {
        pullRequestStore.setReadPermission(repositoryId.toString(), PRINCIPAL, false).block();
        try {
            ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
            browser.physicalClick(
                    "document.querySelector('[data-widget-id=\"refresh-repository-action\"]')",
                    "refresh repository after permission revocation");
            browser.waitForExpression(
                    "document.querySelector('[data-widget-id=\"pull-requests-navigation\"]')"
                            + "?.getAttribute('data-widget-data-status') === 'unavailable'"
                            + " && document.querySelector('[data-metric-id=\"open-pull-requests\"]')"
                            + "?.getAttribute('data-metric-status') === 'unavailable'",
                    "pull-request unavailable disclosure without stale values");
            staleDisclosureEvidence = browser.evaluateMap("""
                    (() => {
                      const tab = document.querySelector(
                        '[data-widget-id="pull-requests-navigation"]');
                      const metric = document.querySelector(
                        '[data-metric-id="open-pull-requests"]');
                      return {
                        tabText: tab?.textContent.replace(/\s+/g, ' ').trim() ?? '',
                        metricText: metric?.textContent.replace(/\s+/g, ' ').trim() ?? '',
                        tabValuePresent: Boolean(tab?.querySelector(
                          '.repository-tab-metric-value')),
                        metricValuePresent: Boolean(metric?.querySelector(
                          '.pulse-metric__value')),
                        openReviewLinePresent: Boolean(document.querySelector('.open-pr-line'))
                      };
                    })()
                    """);
            require(!booleanValue(staleDisclosureEvidence.get("tabValuePresent"))
                            && !booleanValue(staleDisclosureEvidence.get("metricValuePresent"))
                            && !booleanValue(staleDisclosureEvidence.get("openReviewLinePresent")),
                    "A forbidden pull-request response retained stale value 1");
            require(String.valueOf(staleDisclosureEvidence.get("tabText"))
                            .toLowerCase(Locale.ROOT).contains("unavailable")
                            && String.valueOf(staleDisclosureEvidence.get("metricText"))
                                    .toLowerCase(Locale.ROOT).contains("unavailable"),
                    "The stale value was cleared without a visible disclosed state");
            assertExpectedForbiddenCheck(
                    "permission-revoked pull-request refresh", checkpoint);
        } finally {
            pullRequestStore.setReadPermission(repositoryId.toString(), PRINCIPAL, true).block();
        }

        ReqWeb003CdpBrowser.ObservationCheckpoint restore = browser.markObservations();
        browser.physicalClick(
                "document.querySelector('[data-widget-id=\"refresh-repository-action\"]')",
                "restore current pull-request permission");
        browser.waitForExpression(
                "document.querySelector('[data-widget-id=\"pull-requests-navigation\"]')"
                        + "?.querySelector('.repository-tab-metric-value')?.textContent.trim()"
                        + " === '1'",
                "restored current pull-request collection");
        assertCleanActionCheck("restored pull-request permission", restore);
    }

    void assertExternalPlannedWidgetsAreGeneric() {
        Map<String, Object> external = browser.evaluateMap("""
                (() => {
                  const checks = document.querySelector(
                    '[data-widget-id="planned-external-checks"]');
                  const artifacts = document.querySelector(
                    '[data-widget-id="planned-external-artifacts"]');
                  const normalize = (node) => node?.textContent
                    .replace(/\s+/g, ' ').trim() ?? '';
                  return { checks: normalize(checks), artifacts: normalize(artifacts) };
                })()
                """);
        require(String.valueOf(external.get("checks")).contains("External checks")
                        && String.valueOf(external.get("checks")).contains("check-provider"),
                "External checks do not represent an external check provider");
        require(String.valueOf(external.get("artifacts")).contains("External artifacts")
                        && String.valueOf(external.get("artifacts")).contains(
                                "artifact repository"),
                "External artifacts do not represent an external artifact repository");
        String rendered = (external.get("checks") + " " + external.get("artifacts"))
                .toLowerCase(Locale.ROOT);
        require(!rendered.contains("jenkins") && !rendered.contains("nexus"),
                "A planned external integration displays a vendor mark/name");
    }

    void assertPlannedWidgetsAreInertAndReasoned(String plannedLabel) {
        requireEquals("Planned", plannedLabel, "planned label");
        List<Map<String, Object>> planned = mapList(browser.evaluate("""
                [...document.querySelectorAll(
                  '[data-widget-status="planned"].repository-planned-widget')]
                  .map((node) => ({
                    id: node.getAttribute('data-widget-id'),
                    tag: node.tagName,
                    text: node.textContent.replace(/\s+/g, ' ').trim(),
                    label: node.querySelector('.planned-item__label')
                      ?.textContent.trim() ?? '',
                    reason: node.querySelector('.planned-item__reason')
                      ?.textContent.trim() ?? '',
                    badge: node.querySelector('.planned-badge')
                      ?.textContent.trim() ?? '',
                    nestedInteractive: node.querySelectorAll(
                      'a[href],button,input,select,textarea,[role="button"],'
                      + '[tabindex]:not([tabindex="-1"])').length,
                    inlineHandler: node.hasAttribute('onclick') || node.onclick != null,
                    dataInteraction: node.getAttribute('data-interaction') ?? '',
                    hasNumber: /[0-9]/u.test(node.textContent),
                    hasFakeSurface: /(?:https?:[/][/]|git@|git clone|result:|identity:)/iu
                      .test(node.textContent)
                  }))
                """));
        require(planned.size() == 7, "The planned forge runway must contain exactly seven widgets");
        String hash = String.valueOf(browser.evaluate("location.hash"));
        for (int index = 0; index < planned.size(); index++) {
            Map<String, Object> widget = planned.get(index);
            requireEquals("DIV", widget.get("tag"),
                    "planned widget semantic element " + widget.get("id"));
            requireEquals(plannedLabel, widget.get("badge"),
                    "planned widget visible state " + widget.get("id"));
            require(!String.valueOf(widget.get("label")).isBlank()
                            && String.valueOf(widget.get("reason")).toLowerCase(Locale.ROOT)
                                    .contains("no ")
                            && String.valueOf(widget.get("reason")).toLowerCase(Locale.ROOT)
                                    .contains("relation"),
                    "A planned widget lacks its visible label or missing-relation reason: "
                            + widget);
            require(number(widget, "nestedInteractive") == 0
                            && !booleanValue(widget.get("inlineHandler"))
                            && "none".equals(widget.get("dataInteraction"))
                            && !booleanValue(widget.get("hasNumber"))
                            && !booleanValue(widget.get("hasFakeSurface")),
                    "A planned widget is interactive, numbered, or fabricated: " + widget);
            String expression = "document.querySelectorAll("
                    + "'[data-widget-status=\"planned\"].repository-planned-widget')["
                    + index + "]";
            require(browser.directEventListenerCount(expression) == 0,
                    "A planned widget has a direct event handler: " + widget.get("id"));
            ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
            browser.physicalClick(expression, "inspect planned " + widget.get("label"));
            requireEquals(hash, browser.evaluate("location.hash"),
                    "planned widget inert hash " + widget.get("id"));
            assertCleanActionCheck("planned widget " + widget.get("id"), checkpoint);
        }
    }

    void assertPlannedWidgetsRemainGapDisclosure(String plannedLabel) {
        requireEquals("Planned", plannedLabel, "planned gap-disclosure label");
        Map<String, Object> evidence = browser.evaluateMap("""
                (() => {
                  const statuses = ['live', 'derived-live', 'planned'];
                  return {
                    counts: Object.fromEntries(statuses.map((status) => [
                      status,
                      document.querySelectorAll(
                        `[data-widget-id][data-widget-status="${status}"]`).length
                    ])),
                    planned: [...document.querySelectorAll(
                      '[data-widget-status="planned"].repository-planned-widget')]
                      .map((node) => ({
                        id: node.getAttribute('data-widget-id'),
                        status: node.getAttribute('data-widget-status'),
                        dataStatus: node.getAttribute('data-widget-data-status'),
                        badge: node.querySelector('.planned-badge')
                          ?.textContent.trim() ?? '',
                        reason: node.querySelector('.planned-item__reason')
                          ?.textContent.replace(/\s+/g, ' ').trim() ?? '',
                        interactive: node.querySelectorAll(
                          'a[href],button,input,select,textarea,[role="button"],'
                          + '[tabindex]:not([tabindex="-1"])').length,
                        hasHalHref: Boolean(node.querySelector('[data-hal-href]'))
                          || node.hasAttribute('data-hal-href'),
                        hasNumber: /[0-9]/u.test(node.textContent)
                      }))
                  };
                })()
                """);
        Map<String, Object> counts = map(evidence.get("counts"));
        require(number(counts, "live") == 8
                        && number(counts, "derived-live") == 4
                        && number(counts, "planned") == 7,
                "Gap disclosure changed the approved 8/4/7 widget classification");
        List<Map<String, Object>> planned = mapList(evidence.get("planned"));
        requireEquals(Set.of(
                        "planned-clone-access",
                        "planned-branches-tags",
                        "planned-contributors-membership",
                        "planned-releases",
                        "planned-external-checks",
                        "planned-external-artifacts",
                        "planned-governance-settings"),
                planned.stream().map(widget -> String.valueOf(widget.get("id")))
                        .collect(java.util.stream.Collectors.toSet()),
                "seven planned gap-disclosure widgets");
        for (Map<String, Object> widget : planned) {
            requireEquals("planned", widget.get("status"),
                    "planned widget classification " + widget.get("id"));
            requireEquals("planned", widget.get("dataStatus"),
                    "planned widget data state " + widget.get("id"));
            requireEquals(plannedLabel, widget.get("badge"),
                    "planned widget visible disclosure " + widget.get("id"));
            String reason = String.valueOf(widget.get("reason")).toLowerCase(Locale.ROOT);
            require(reason.startsWith("no ") && reason.contains("relation")
                            && number(widget, "interactive") == 0
                            && !booleanValue(widget.get("hasHalHref"))
                            && !booleanValue(widget.get("hasNumber")),
                    "A planned gap disclosure fabricates capability evidence: " + widget);
        }
        Map<String, Object> repositoryLinks = map(repositoryTruth.get("_links"));
        for (String plannedRelationTerm : List.of(
                "clone", "branch", "tag", "contributor", "membership", "release",
                "check", "artifact", "governance", "settings")) {
            require(repositoryLinks.keySet().stream().noneMatch(relation ->
                            relation.toLowerCase(Locale.ROOT).contains(plannedRelationTerm)),
                    "A planned capability unexpectedly has an advertised backend relation: "
                            + plannedRelationTerm);
        }
    }

    void completeJourneyWithPhysicalPointerAndKeyboard(
            int desktopWidth,
            int desktopHeight,
            int narrowWidth,
            int narrowHeight,
            String principal,
            List<Map<String, String>> rows) {
        requireEquals(PRINCIPAL, principal, "journey principal");
        require(desktopWidth == 1440 && desktopHeight == 900
                        && narrowWidth == 390 && narrowHeight == 844,
                "The approved journey viewports changed");
        require(rows.size() == 7, "The approved journey must contain exactly seven actions");
        require(new LinkedHashSet<>(rows.stream()
                        .map(row -> row.get("journey action")).toList()).size() == 7,
                "The journey table contains a duplicate action");
        journeyEvidence.clear();
        layoutEvidence.clear();

        for (int[] viewport : List.of(
                new int[] {desktopWidth, desktopHeight},
                new int[] {narrowWidth, narrowHeight})) {
            int width = viewport[0];
            int height = viewport[1];
            for (String input : List.of("pointer", "keyboard")) {
                for (Map<String, String> row : rows) {
                    String action = row.get("journey action");
                    String expectedDescription = row.get("expected destination");
                    require(action != null && expectedDescription != null,
                            "A journey row is missing its action or destination");
                    ActionPlan plan = actionPlan(action);
                    require(expectedDescriptionMatches(plan.destination(), expectedDescription),
                            "Journey destination prose no longer matches " + action);
                    navigateFresh(plan.source(), width, height);
                    String startHash = String.valueOf(browser.evaluate("location.hash"));
                    ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint =
                            browser.markObservations();
                    ReqWeb003CdpBrowser.PointerActivation pointer = null;
                    ReqWeb003CdpBrowser.KeyboardActivation keyboard = null;
                    boolean inertSelectedCode = false;
                    if ("pointer".equals(input)) {
                        pointer = browser.physicalClick(plan.targetExpression(), action);
                    } else if (plan.inertSelectedCode()) {
                        Map<String, Object> inert = browser.evaluateMap("""
                                (() => {
                                  const node = document.querySelector(
                                    '[data-widget-id="code-navigation"]');
                                  return {
                                    tag: node?.tagName ?? '',
                                    ariaCurrent: node?.getAttribute('aria-current') ?? '',
                                    tabIndex: node?.tabIndex ?? 0,
                                    interactive: Boolean(node?.matches(
                                      'a[href],button,[role="button"],[tabindex]:not([tabindex="-1"])'))
                                  };
                                })()
                                """);
                        requireEquals("SPAN", inert.get("tag"),
                                "selected Code semantic element");
                        requireEquals("page", inert.get("ariaCurrent"),
                                "selected Code current state");
                        require(number(inert, "tabIndex") < 0
                                        && !booleanValue(inert.get("interactive")),
                                "The selected Code tab fabricates an interactive action");
                        browser.pressTab();
                        requireEquals(startHash, browser.evaluate("location.hash"),
                                "keyboard inspection of selected Code");
                        inertSelectedCode = true;
                    } else {
                        keyboard = browser.keyboardActivate(plan.targetExpression(), action);
                    }
                    waitForDestination(plan.destination());
                    ReqWeb003CdpBrowser.ActionObservations observations =
                            assertCleanActionCheck(input + " " + action, checkpoint);
                    String endHash = String.valueOf(browser.evaluate("location.hash"));
                    requireEquals(hashFor(plan.destination()), endHash,
                            "canonical destination for " + input + " " + action);
                    Map<String, Object> context = browser.evaluateMap(
                            destinationContextExpression());
                    journeyEvidence.add(new JourneyEvidence(
                            action,
                            expectedDescription,
                            input,
                            width,
                            height,
                            startHash,
                            endHash,
                            plan.destination(),
                            pointer,
                            keyboard,
                            inertSelectedCode,
                            observations,
                            context,
                            true));
                }
            }
            navigateFresh(Destination.CODE, width, height);
            layoutEvidence.put(width + "x" + height,
                    browser.evaluateMap(layoutSnapshotExpression()));
        }
    }

    void assertJourneyPointerHitTesting() {
        List<JourneyEvidence> pointer = journeyEvidence.stream()
                .filter(evidence -> "pointer".equals(evidence.input())).toList();
        require(pointer.size() == 14,
                "Every journey action was not exercised by pointer at both viewports");
        require(pointer.stream().allMatch(evidence -> evidence.pointer() != null
                        && evidence.pointer().trusted()
                        && evidence.pointer().hitTarget()
                        && !evidence.pointer().visibleText().isBlank()),
                "A journey pointer activation was untrusted, intercepted, or unlabelled");
        require(initialRepositoryPointer != null
                        && initialRepositoryPointer.trusted()
                        && initialRepositoryPointer.hitTarget(),
                "The initial repository entry was not a trusted hit-tested pointer action");
    }

    void assertSelectedCodeTabSemantics() {
        List<JourneyEvidence> codeInspections = journeyEvidence.stream()
                .filter(evidence -> evidence.action().startsWith(
                        "inspect the selected Code navigation tab"))
                .toList();
        require(codeInspections.size() == 4,
                "Selected Code was not inspected by both inputs at both viewports");
        require(codeInspections.stream().allMatch(evidence ->
                        evidence.startHash().equals(codeHash())
                                && evidence.endHash().equals(codeHash())
                                && ("pointer".equals(evidence.input())
                                        || evidence.inertSelectedCode())),
                "Selected Code changed its canonical location or fabricated an action");
    }

    void assertActiveJourneyDestinationsChangeDeepLink() {
        for (JourneyEvidence evidence : journeyEvidence) {
            if (evidence.action().startsWith("inspect the selected Code navigation tab")) {
                continue;
            }
            require(!evidence.startHash().equals(evidence.endHash()),
                    "Active destination did not change its deep link: " + evidence.action());
            requireEquals(hashFor(evidence.destination()), evidence.endHash(),
                    "active destination canonical hash");
            requireEquals(CANONICAL_PATH, evidence.context().get("canonicalPath"),
                    "active destination repository identity");
            require(!String.valueOf(evidence.context().get("visibleContext")).isBlank(),
                    "Active destination lacks destination-specific visible context");
        }
    }

    void assertDestinationReadinessBeforeChecks() {
        require(journeyEvidence.size() == 28,
                "The complete two-input, two-viewport journey was not executed");
        require(journeyEvidence.stream().allMatch(JourneyEvidence::destinationReady),
                "An action check ran before destination-specific content was ready");
        for (JourneyEvidence evidence : journeyEvidence) {
            require(destinationMatchesContext(evidence.destination(), evidence.context()),
                    "Destination content did not settle before its check: " + evidence);
        }
    }

    void assertJourneyNetworkAndConsoleChecks() {
        for (JourneyEvidence evidence : journeyEvidence) {
            require(evidence.observations().responses().stream()
                            .noneMatch(response -> response.status() >= 400),
                    "Journey action received a 4xx/5xx response: " + evidence);
            require(evidence.observations().networkFailures().isEmpty(),
                    "Journey action had a failed request: " + evidence);
            require(evidence.observations().consoleErrors().isEmpty(),
                    "Journey action had a related console error: " + evidence);
        }
    }

    void assertJourneyAgreesWithRealResponses() {
        for (JourneyEvidence evidence : journeyEvidence) {
            Map<String, Object> context = evidence.context();
            requireEquals(CANONICAL_PATH, context.get("canonicalPath"),
                    "journey repository identity");
            assertDestinationRevision(evidence.destination(), context, "journey");
            require(destinationMatchesContext(evidence.destination(), context),
                    "journey visible context");
        }
        requireEquals(List.of(README_PATH, PROJECT_FILE_PATH, "src"),
                mapList(treeTruth.get("entries")).stream()
                        .map(entry -> String.valueOf(entry.get("path"))).toList(),
                "journey Code response");
        requireEquals(List.of(mainCommitId, baseCommitId),
                mapList(commitsTruth.get("commits")).stream()
                        .map(commit -> String.valueOf(commit.get("objectId"))).toList(),
                "journey commit response");
        requireEquals(List.of(PULL_REQUEST_ID),
                stringList(pullRequestsTruth.get("pullRequests")),
                "journey pull-request collection response");
        requireEquals("OPEN", pullRequestDetailTruth.get("status"),
                "journey pull-request detail response");
    }

    void assertPullRequestsUsableAtBothViewports(
            String pullRequestId, String expectedCanonicalPath) {
        requireEquals(PULL_REQUEST_ID, pullRequestId, "journey pull request");
        requireEquals(CANONICAL_PATH, expectedCanonicalPath,
                "journey canonical repository path");
        for (int width : List.of(1440, 390)) {
            for (String input : List.of("pointer", "keyboard")) {
                require(journeyEvidence.stream().anyMatch(evidence ->
                                evidence.width() == width
                                        && input.equals(evidence.input())
                                        && evidence.destination() == Destination.PULL_REQUESTS
                                        && CANONICAL_PATH.equals(
                                                evidence.context().get("canonicalPath"))),
                        "Pull-request collection was not usable at " + width + " via " + input);
                require(journeyEvidence.stream().anyMatch(evidence ->
                                evidence.width() == width
                                        && input.equals(evidence.input())
                                        && evidence.destination() == Destination.PULL_REQUEST_DETAIL
                                        && PULL_REQUEST_ID.equals(
                                                evidence.context().get("selectedDetail"))
                                        && CANONICAL_PATH.equals(
                                                evidence.context().get("canonicalPath"))),
                        "PR 42 detail was not usable at " + width + " via " + input);
            }
        }
    }

    void exerciseBackForwardReloadAndDirectOpen(String principal) {
        requireEquals(PRINCIPAL, principal, "history principal");
        restorationEvidence.clear();
        for (int[] viewport : List.of(
                new int[] {1440, 900}, new int[] {390, 844})) {
            int width = viewport[0];
            int height = viewport[1];
            navigateFresh(Destination.CODE, width, height);
            performPointerHistoryAction(
                    "history commits at " + width,
                    "document.querySelector('[data-widget-id=\"commits-navigation\"]')",
                    Destination.COMMITS);
            performPointerHistoryAction(
                    "history pull requests at " + width,
                    "document.querySelector('[data-widget-id=\"pull-requests-navigation\"]')",
                    Destination.PULL_REQUESTS);
            performPointerHistoryAction(
                    "history pull request 42 at " + width,
                    "document.querySelector('[data-pull-request-id=\"42\"]')",
                    Destination.PULL_REQUEST_DETAIL);

            for (Destination destination : List.of(
                    Destination.PULL_REQUESTS, Destination.COMMITS, Destination.CODE)) {
                performRestoration("Back", width, height, destination, browser::back);
            }
            for (Destination destination : List.of(
                    Destination.COMMITS,
                    Destination.PULL_REQUESTS,
                    Destination.PULL_REQUEST_DETAIL)) {
                performRestoration("Forward", width, height, destination, browser::forward);
            }

            for (Destination destination : List.of(
                    Destination.CODE,
                    Destination.COMMITS,
                    Destination.PULL_REQUESTS,
                    Destination.FILE,
                    Destination.PULL_REQUEST_DETAIL)) {
                ReqWeb003CdpBrowser.ObservationCheckpoint direct =
                        browser.markObservations();
                navigateFresh(destination, width, height);
                ReqWeb003CdpBrowser.ActionObservations directObservations =
                        assertCleanActionCheck(
                                "direct open " + destination + " at " + width, direct);
                restorationEvidence.add(new RestorationEvidence(
                        "Direct open",
                        width,
                        height,
                        destination,
                        browser.evaluateMap(destinationContextExpression()),
                        directObservations));

                ReqWeb003CdpBrowser.ObservationCheckpoint reload =
                        browser.markObservations();
                browser.reload();
                waitForDestination(destination);
                ReqWeb003CdpBrowser.ActionObservations reloadObservations =
                        assertCleanActionCheck(
                                "reload " + destination + " at " + width, reload);
                restorationEvidence.add(new RestorationEvidence(
                        "Reload",
                        width,
                        height,
                        destination,
                        browser.evaluateMap(destinationContextExpression()),
                        reloadObservations));
            }
        }
    }

    void assertRestoredDestinationContent() {
        require(restorationEvidence.size() == 32,
                "Two-viewport Back/Forward/reload/direct-open evidence is incomplete");
        for (int width : List.of(1440, 390)) {
            for (Destination destination : List.of(
                    Destination.CODE,
                    Destination.COMMITS,
                    Destination.PULL_REQUESTS,
                    Destination.FILE,
                    Destination.PULL_REQUEST_DETAIL)) {
                require(restorationEvidence.stream().anyMatch(evidence ->
                                evidence.width() == width
                                        && "Direct open".equals(evidence.operation())
                                        && evidence.destination() == destination
                                        && destinationMatchesContext(
                                                destination, evidence.context())),
                        "Direct open did not restore " + destination + " at " + width);
                require(restorationEvidence.stream().anyMatch(evidence ->
                                evidence.width() == width
                                        && "Reload".equals(evidence.operation())
                                        && evidence.destination() == destination
                                        && destinationMatchesContext(
                                                destination, evidence.context())),
                        "Reload did not restore " + destination + " at " + width);
            }
        }
        require(restorationEvidence.stream().filter(evidence ->
                        "Back".equals(evidence.operation())).count() == 6,
                "Two-viewport browser Back evidence is incomplete");
        require(restorationEvidence.stream().filter(evidence ->
                        "Forward".equals(evidence.operation())).count() == 6,
                "Two-viewport browser Forward evidence is incomplete");
    }

    void assertRestoredRepositoryContext() {
        for (RestorationEvidence evidence : restorationEvidence) {
            requireEquals(hashFor(evidence.destination()),
                    evidence.context().get("hash"),
                    evidence.operation() + " canonical hash");
            requireEquals(CANONICAL_PATH, evidence.context().get("canonicalPath"),
                    evidence.operation() + " repository identity");
            assertDestinationRevision(evidence.destination(), evidence.context(), evidence.operation());
            require(destinationMatchesContext(evidence.destination(), evidence.context()),
                    evidence.operation() + " selected section/detail");
            require(evidence.observations().responses().stream()
                            .noneMatch(response -> response.status() >= 400)
                            && evidence.observations().networkFailures().isEmpty()
                            && evidence.observations().consoleErrors().isEmpty(),
                    evidence.operation() + " produced a network or console failure");
        }
    }

    void assertRestorationKeepsCanonicalIdentityAndLocalLabels() {
        requireEquals(Set.of("1440x900", "390x844"),
                restorationEvidence.stream()
                        .map(evidence -> evidence.width() + "x" + evidence.height())
                        .collect(java.util.stream.Collectors.toSet()),
                "local-label restoration viewports");
        Map<String, Object> engineeringTruth = itemBy(
                mapList(rootGroupsTruth.get("groups")),
                "groupId",
                engineeringGroupId.value().toString(),
                "restored engineering HAL identity");
        for (RestorationEvidence evidence : restorationEvidence) {
            Map<String, Object> context = evidence.context();
            assertLocalLabelSequence(
                    stringList(context.get("breadcrumbLabels")),
                    List.of("Groups", "engineering", "platform", REPOSITORY_NAME),
                    evidence.operation() + " breadcrumb at " + evidence.width());
            requireEquals(REPOSITORY_NAME, context.get("localRepositoryName"),
                    evidence.operation() + " local repository heading");
            requireEquals(repositoryId.toString(), context.get("repositoryId"),
                    evidence.operation() + " RepositoryId diagnostic identity");
            requireEquals(CANONICAL_PATH, context.get("canonicalPath"),
                    evidence.operation() + " canonical repository context");
            requireEquals(link(repositoryTruth, "self"),
                    context.get("repositorySelfHalHref"),
                    evidence.operation() + " repository HAL self identity");
            requireEquals(List.of(
                            rootGroupsHash(), engineeringGroupHash(), groupHash(), ""),
                    stringList(context.get("breadcrumbHrefs")),
                    evidence.operation() + " breadcrumb UUID hashes");
            requireEquals(List.of(
                            "/api/groups",
                            link(engineeringTruth, "self"),
                            link(platformGroupTruth, "self"),
                            ""),
                    stringList(context.get("breadcrumbHalHrefs")),
                    evidence.operation() + " breadcrumb HAL identities");
        }
    }

    void assertEveryActionIsVisiblyAndAccessiblyNamed() {
        navigateFresh(Destination.CODE, 1440, 900);
        List<Map<String, Object>> actions = mapList(browser.evaluate("""
                [...document.querySelectorAll('a[href],button')]
                  .filter((node) => {
                    const style = getComputedStyle(node);
                    const box = node.getBoundingClientRect();
                    return style.display !== 'none' && style.visibility !== 'hidden'
                      && box.width > 0 && box.height > 0;
                  })
                  .map((node) => {
                    const text = node.textContent.replace(/\s+/g, ' ').trim();
                    return {
                      tag: node.tagName,
                      role: node.getAttribute('role')
                        ?? (node.tagName === 'A' ? 'link' : 'button'),
                      visibleText: text,
                      accessibleName: node.getAttribute('aria-label') ?? text,
                      state: node.getAttribute('aria-current')
                        ?? node.getAttribute('aria-pressed')
                        ?? node.getAttribute('aria-expanded')
                        ?? '' ,
                      iconOnly: node.querySelector('img') != null && text === ''
                    };
                  })
                """));
        require(!actions.isEmpty(), "The workspace exposes no semantic actions");
        for (Map<String, Object> action : actions) {
            require(!String.valueOf(action.get("visibleText")).isBlank()
                            && !String.valueOf(action.get("accessibleName")).isBlank()
                            && Set.of("link", "button").contains(
                                    String.valueOf(action.get("role")))
                            && !booleanValue(action.get("iconOnly")),
                    "An action is icon-only or lacks an accessible role/name: " + action);
        }
        require(journeyEvidence.stream().filter(evidence -> evidence.keyboard() != null)
                        .allMatch(evidence -> !evidence.keyboard().visibleText().isBlank()
                                && !evidence.keyboard().accessibleName().isBlank()
                                && Set.of("link", "button").contains(
                                        evidence.keyboard().role())),
                "A keyboard journey action lacks visible and accessible naming");
    }

    void assertStatesAreNotIconOrColorOnly() {
        Map<String, Object> states = browser.evaluateMap("""
                (() => {
                  const text = (selector) => document.querySelector(selector)
                    ?.textContent.replace(/\s+/g, ' ').trim() ?? '';
                  return {
                    selectionText: text('[data-widget-id="code-navigation"]'),
                    selectionState: document.querySelector(
                      '[data-widget-id="code-navigation"]')
                      ?.getAttribute('aria-current') ?? '',
                    liveText: text('[data-widget-id="current-ref"]'),
                    derivedText: text('[data-widget-id="commits-navigation"]'),
                    plannedText: text('[data-widget-id="planned-releases"]'),
                    decorativeIcons: [...document.querySelectorAll('img[data-icon-id]')]
                      .every((image) => image.getAttribute('alt') === ''
                        && image.getAttribute('aria-hidden') === 'true')
                  };
                })()
                """);
        require(String.valueOf(states.get("selectionText")).contains("Code")
                        && "page".equals(states.get("selectionState")),
                "Selection is communicated only by icon or color");
        require(String.valueOf(states.get("liveText")).contains("Current ref")
                        && String.valueOf(states.get("derivedText")).contains(
                                "complete bounded history")
                        && String.valueOf(states.get("plannedText")).contains("Planned")
                        && booleanValue(states.get("decorativeIcons")),
                "Live, derived-live, or planned state is icon/color-only");
        require(staleDisclosureEvidence != null
                        && String.valueOf(staleDisclosureEvidence.get("tabText"))
                                .toLowerCase(Locale.ROOT).contains("unavailable"),
                "Failure state is icon/color-only or was not captured");
    }

    void assertKeyboardFocusAndContrast(
            double requiredTextRatio,
            int textDenominator,
            int requiredIndicatorRatio,
            int indicatorDenominator) {
        require(requiredTextRatio == 4.5 && textDenominator == 1
                        && requiredIndicatorRatio == 3 && indicatorDenominator == 1,
                "The approved contrast thresholds changed");
        List<ReqWeb003CdpBrowser.KeyboardActivation> keyboard = journeyEvidence.stream()
                .map(JourneyEvidence::keyboard)
                .filter(Objects::nonNull)
                .toList();
        require(keyboard.size() == 12,
                "The six active keyboard paths were not exercised at both viewports");
        for (ReqWeb003CdpBrowser.KeyboardActivation activation : keyboard) {
            require(activation.focusVisible()
                            && (!"none".equals(activation.outlineStyle())
                                    && cssPixels(activation.outlineWidth()) >= 2
                                || !"none".equals(activation.boxShadow())),
                    "A keyboard action lacks a visible focus indicator: " + activation);
        }

        for (int[] viewport : List.of(new int[] {1440, 900}, new int[] {390, 844})) {
            navigateFresh(Destination.CODE, viewport[0], viewport[1]);
            Map<String, Object> contrast = browser.evaluateMap(contrastExpression());
            require(doubleValue(contrast.get("minimumTextContrast")) >= requiredTextRatio,
                    "Text contrast below 4.5:1 at " + viewport[0] + "x" + viewport[1]
                            + ": " + contrast.get("minimumTextSample"));
            require(doubleValue(contrast.get("focusIndicatorContrast"))
                            >= requiredIndicatorRatio,
                    "Focus indicator contrast below 3:1");
            require(doubleValue(contrast.get("activeIndicatorContrast"))
                            >= requiredIndicatorRatio,
                    "Selected-state indicator contrast below 3:1");
        }
    }

    void assertNarrowJourneyTargets(int requiredWidth, int requiredHeight) {
        require(requiredWidth == 44 && requiredHeight == 44,
                "The approved narrow target bound changed");
        List<JourneyEvidence> narrowPointers = journeyEvidence.stream()
                .filter(evidence -> evidence.width() == 390
                        && "pointer".equals(evidence.input())).toList();
        require(narrowPointers.size() == 7,
                "All seven narrow journey targets were not measured");
        for (JourneyEvidence evidence : narrowPointers) {
            require(evidence.pointer().width() >= requiredWidth
                            && evidence.pointer().height() >= requiredHeight,
                    "Narrow target is smaller than 44x44 CSS pixels: " + evidence);
        }
    }

    void assertResponsiveHierarchyAndSourceOrder() {
        requireEquals(Set.of("1440x900", "390x844"), layoutEvidence.keySet(),
                "responsive layout evidence viewports");
        List<String> expectedFiles = mapList(treeTruth.get("entries")).stream()
                .map(entry -> String.valueOf(entry.get("path"))).toList();
        for (Map.Entry<String, Map<String, Object>> evidence : layoutEvidence.entrySet()) {
            Map<String, Object> layout = evidence.getValue();
            require(!booleanValue(layout.get("horizontalOverflow"))
                            && number(layout, "clippedTargets") == 0
                            && number(layout, "overlappingTargets") == 0,
                    "Layout overflows, clips, or overlaps at " + evidence.getKey()
                            + ": " + layout);
            requireEquals(CANONICAL_PATH, layout.get("canonicalPath"),
                    evidence.getKey() + " canonical path");
            requireEquals(repositoryId.toString(), layout.get("repositoryId"),
                    evidence.getKey() + " RepositoryId context");
            requireEquals(REPOSITORY_NAME, layout.get("localRepositoryName"),
                    evidence.getKey() + " local repository heading");
            assertLocalLabelSequence(
                    stringList(layout.get("breadcrumbLabels")),
                    List.of("Groups", "engineering", "platform", REPOSITORY_NAME),
                    evidence.getKey() + " visible canonical context");
            requireEquals(MAIN_REF, layout.get("selectedRef"),
                    evidence.getKey() + " selected ref");
            requireEquals("Code", layout.get("activeSection"),
                    evidence.getKey() + " current section");
            requireEquals(expectedFiles, stringList(layout.get("fileNames")),
                    evidence.getKey() + " backend source order");
            require(booleanValue(layout.get("hierarchyOrder"))
                            && booleanValue(layout.get("labelsVisible"))
                            && booleanValue(layout.get("activeTargetVisible")),
                    "Hierarchy/source order or visible context is lost at " + evidence.getKey());
        }
    }

    void assertViewportsKeepLocalLabels() {
        requireEquals(Set.of("1440x900", "390x844"), layoutEvidence.keySet(),
                "local-label layout evidence viewports");
        for (Map.Entry<String, Map<String, Object>> entry : layoutEvidence.entrySet()) {
            Map<String, Object> layout = entry.getValue();
            assertLocalLabelSequence(
                    stringList(layout.get("breadcrumbLabels")),
                    List.of("Groups", "engineering", "platform", REPOSITORY_NAME),
                    entry.getKey() + " visible breadcrumb");
            requireEquals(REPOSITORY_NAME, layout.get("localRepositoryName"),
                    entry.getKey() + " local repository heading");
            requireEquals(CANONICAL_PATH, layout.get("canonicalPath"),
                    entry.getKey() + " separate canonical identity context");
        }
        for (JourneyEvidence evidence : journeyEvidence) {
            assertLocalLabelSequence(
                    stringList(evidence.context().get("breadcrumbLabels")),
                    List.of("Groups", "engineering", "platform", REPOSITORY_NAME),
                    evidence.width() + "px " + evidence.action());
            requireEquals(REPOSITORY_NAME,
                    evidence.context().get("localRepositoryName"),
                    evidence.width() + "px local repository heading");
        }
    }

    void assertIconsRemainLegibleAtRegisteredSizesAndZoom() {
        navigateFresh(Destination.CODE, 1440, 900);
        browser.waitForExpression(
                "[...document.querySelectorAll('img[data-icon-id]')]"
                        + ".every((image) => image.complete && image.naturalWidth > 0"
                        + " && image.naturalHeight > 0)",
                "all locally served icons");
        List<Map<String, Object>> registeredAssets = registeredIconAssets();
        Map<String, List<Integer>> registeredSizesByIcon =
                registeredIntendedIconSizes(registeredAssets);
        String legibilityExpression = iconLegibilityExpression(registeredSizesByIcon);
        long registeredIconCount = registeredAssets.size();
        Map<String, Object> normal = browser.evaluateMap(legibilityExpression);
        require(iconLegibilityEvidenceIsValid(normal, registeredIconCount),
                "An icon is not a loaded nonzero SVG, is clipped, differs from its positive"
                        + " integer declared dimensions by more than one CSS pixel, or uses a"
                        + " size not authorized for its icon ID: " + normal);
        browser.setPageScaleFactor(2.0);
        browser.waitForExpression("visualViewport.scale >= 1.9", "200 percent browser zoom");
        Map<String, Object> zoomed = browser.evaluateMap(legibilityExpression);
        require(iconLegibilityEvidenceIsValid(zoomed, registeredIconCount),
                "An icon became unloaded, clipped, dimensionally inaccurate, or unauthorized"
                        + " when zoomed: " + zoomed);
        browser.setPageScaleFactor(1.0);
    }

    void assertExactLocalIconInventory() {
        iconManifest = servedJson(
                "/app/assets/forge-icons-v3/icon-provenance.json");
        List<Map<String, Object>> assets = mapList(iconManifest.get("assets"));
        require(assets.size() == 17,
                "The served icon provenance inventory must contain exactly 17 assets");
        long semantic = assets.stream().filter(asset ->
                        String.valueOf(asset.get("semanticId")).startsWith("semantic-"))
                .count();
        long custom = assets.stream().filter(asset ->
                        String.valueOf(asset.get("semanticId")).startsWith("forge-"))
                .count();
        require(semantic == 5 && custom == 12,
                "The served inventory is not five Semantic Icons plus twelve forge icons");
        Set<String> manifestIds = assets.stream()
                .map(asset -> String.valueOf(asset.get("semanticId")))
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        @SuppressWarnings("unchecked")
        List<String> renderedIds = (List<String>) browser.evaluate("""
                [...new Set([...document.querySelectorAll('img[data-icon-id]')]
                  .map((image) => image.getAttribute('data-icon-id')))]
                """);
        requireEquals(manifestIds, new LinkedHashSet<>(renderedIds),
                "rendered icon IDs versus served registry");

        for (Map<String, Object> asset : assets) {
            String id = String.valueOf(asset.get("semanticId"));
            String localPath = String.valueOf(asset.get("localPath"));
            byte[] bytes = liveBytes("/app/assets/forge-icons-v3/" + localPath);
            requireEquals(asset.get("localSha256"), sha256(bytes),
                    "served local icon hash " + id);
            requireEquals(asset.get("sourceSha256"), sha256(bytes),
                    "served source icon hash " + id);
            String svg = new String(bytes, StandardCharsets.UTF_8);
            require(svg.contains("<svg") && svg.contains("viewBox")
                            && !Pattern.compile(
                                    "<(?:script|image|foreignObject)\\b|"
                                            + "(?:href|src)\\s*=\\s*[\"']"
                                            + "(?:https?:|//|data:)",
                                    Pattern.CASE_INSENSITIVE).matcher(svg).find(),
                    "An icon is not a self-contained local SVG: " + id);
        }
        require(browser.resourceUrls().stream().allMatch(this::isSameOriginResource),
                "Chrome loaded an external icon or presentation resource");
    }

    void assertCompleteAssetProvenanceAndAuthorization() {
        require(iconManifest != null, "The served provenance registry was not loaded");
        Map<String, Object> authorization = map(iconManifest.get("productionAuthorization"));
        requireEquals(BASELINE_ID, authorization.get("receiptId"),
                "icon owner-authorization receipt");
        requireEquals("authorized", authorization.get("status"),
                "icon production authorization status");
        requireEquals("Magrathea production use", authorization.get("scope"),
                "icon authorization scope");
        require(!booleanValue(authorization.get("thirdPartyTrademarkAssetsAdmitted")),
                "The registry admits a third-party trademark asset");
        for (Map<String, Object> asset : mapList(iconManifest.get("assets"))) {
            String id = String.valueOf(asset.get("semanticId"));
            for (String field : List.of(
                    "source", "author", "exactSourcePath", "localPath",
                    "sourceSha256", "localSha256", "modifications", "licenseStatus")) {
                require(asset.get(field) instanceof String value && !value.isBlank(),
                        "Provenance field " + field + " is absent for " + id);
            }
            require(asset.get("intendedUiRoles") instanceof List<?> roles
                            && !roles.isEmpty()
                            && roles.stream().allMatch(role ->
                                    String.valueOf(role).matches(".*\\b\\d+px\\b.*")),
                    "Registered intended icon roles/sizes are absent for " + id);
            if (id.startsWith("semantic-")) {
                requireEquals(asset.get("sourceSha256"), asset.get("localSha256"),
                        "byte-identical Semantic Icon " + id);
                requireEquals("copied", asset.get("assetStatus"),
                        "Semantic Icon copied status " + id);
                require(String.valueOf(asset.get("source")).contains("Semantic Icons")
                                && "Semantic Icons project".equals(asset.get("author")),
                        "Generic Semantic Icon source/author " + id);
            } else {
                requireEquals("custom", asset.get("assetStatus"),
                        "original Magrathea custom icon status " + id);
                require(String.valueOf(asset.get("source")).contains("Original Magrathea")
                                && String.valueOf(asset.get("author")).contains("Magrathea"),
                        "Original Magrathea custom icon source/author " + id);
            }
        }
    }

    void assertMissingSpdxRemainsNeedsReview() {
        Map<String, Object> authorization = map(iconManifest.get("productionAuthorization"));
        requireEquals("needs-review",
                authorization.get("exactPublicPackageSpdxIdentifier"),
                "missing public-package SPDX status");
        for (Map<String, Object> asset : mapList(iconManifest.get("assets"))) {
            String license = String.valueOf(asset.get("licenseStatus"));
            require(license.contains("authorized for Magrathea production use")
                            && license.contains("needs-review")
                            && !license.matches("(?i).*\\b(?:MIT|Apache-2\\.0|GPL-[0-9.]+)\\b.*"),
                    "The registry invents or omits public license status for "
                            + asset.get("semanticId"));
        }
    }

    void assertOriginalMagratheaIdentityAndTokens(
            String canvas, String accent, String night) {
        Map<String, Object> identity = browser.evaluateMap("""
                (() => {
                  const root = getComputedStyle(document.documentElement);
                  return {
                    canvas: root.getPropertyValue('--canvas').trim(),
                    accent: root.getPropertyValue('--accent').trim(),
                    night: root.getPropertyValue('--night').trim(),
                    brand: document.querySelector('.brand')?.textContent.trim() ?? '',
                    brandName: document.querySelector('.brand')
                      ?.getAttribute('aria-label') ?? '',
                    title: document.title,
                    theme: document.querySelector('meta[name="theme-color"]')
                      ?.getAttribute('content') ?? ''
                  };
                })()
                """);
        requireEquals(canvas.toLowerCase(Locale.ROOT), identity.get("canvas"),
                "Magrathea canvas token");
        requireEquals(accent.toLowerCase(Locale.ROOT), identity.get("accent"),
                "Magrathea accent token");
        requireEquals(night.toLowerCase(Locale.ROOT), identity.get("night"),
                "Magrathea night token");
        requireEquals(night.toLowerCase(Locale.ROOT), identity.get("theme"),
                "Magrathea browser theme token");
        require(String.valueOf(identity.get("brand")).contains("Magrathea")
                        && String.valueOf(identity.get("brandName")).contains("Magrathea Git")
                        && String.valueOf(identity.get("title")).contains("Magrathea Git"),
                "The original Magrathea Git identity is absent");
    }

    void assertOriginalForgeCompositionWithoutVendorTradeDress() {
        Map<String, Object> composition = browser.evaluateMap("""
                (() => ({
                  appHeader: Boolean(document.querySelector('.app-header.global-bar')),
                  appMain: Boolean(document.querySelector(
                    '.app-main[aria-label="Forge workspace"]')),
                  contextBar: Boolean(document.querySelector('.context-bar')),
                  repositoryIdentity: Boolean(document.querySelector(
                    '.repository-identity')),
                  workspaceLayout: Boolean(document.querySelector('.workspace-layout')),
                  customClasses: [...document.querySelectorAll('[class]')]
                    .flatMap((node) => [...node.classList])
                    .every((name) => !/(?:github|gitlab|octocat|invertocat|tanuki)/iu
                      .test(name))
                }))()
                """);
        require(composition.values().stream().allMatch(ReqWeb003RepositoryFirstAcceptanceHarness::booleanValue),
                "The original Magrathea composition is absent or uses vendor class markers");
    }

    void assertVendorFreeProductChromeAndIcons() {
        String rendered = String.valueOf(browser.evaluate(
                "document.documentElement.outerHTML.toLowerCase()"));
        String packaged = (new String(packagedIndex, StandardCharsets.UTF_8)
                + new String(packagedStyle, StandardCharsets.UTF_8)
                + new String(packagedBundle, StandardCharsets.UTF_8))
                .toLowerCase(Locale.ROOT);
        for (String vendor : List.of(
                "github", "gitlab", "octocat", "invertocat", "tanuki")) {
            require(!rendered.contains(vendor) && !packaged.contains(vendor),
                    "Magrathea-owned product chrome contains a vendor mark/name: " + vendor);
        }
        require(!rendered.contains("jenkins") && !rendered.contains("nexus"),
                "A planned external provider name is displayed in product chrome");
        for (Map<String, Object> asset : mapList(iconManifest.get("assets"))) {
            String svg = new String(liveBytes(
                    "/app/assets/forge-icons-v3/" + asset.get("localPath")),
                    StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
            for (String vendor : List.of(
                    "github", "gitlab", "octocat", "invertocat", "tanuki",
                    "jenkins", "nexus")) {
                require(!svg.contains(vendor),
                        "A Magrathea icon contains a vendor mark/name: " + vendor);
            }
        }
        for (String claim : List.of(
                "affiliated with", "endorsed by", "sponsored by", "official partner")) {
            require(!rendered.contains(claim),
                    "The product implies vendor affiliation, endorsement, or sponsorship");
        }
    }

    String baselineId() {
        return BASELINE_ID;
    }

    String browserProduct() {
        return browser == null ? "unavailable" : browser.product();
    }

    @Override
    public void close() throws Exception {
        Exception failure = null;
        try {
            if (browser != null) browser.close();
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        try {
            if (server != null) server.disposeNow(Duration.ofSeconds(5));
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        try {
            if (hostedReads != null) hostedReads.close();
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        try {
            if (provisioning != null) provisioning.close();
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        try {
            if (catalogStore != null) catalogStore.close();
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        try {
            if (pullRequestStore != null) pullRequestStore.close();
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        try {
            deleteRecursively(scenarioRoot);
        } catch (Exception closeFailure) {
            failure = preserve(failure, closeFailure);
        }
        if (failure != null) {
            throw failure;
        }
    }

    private enum Destination {
        GROUP,
        CODE,
        COMMITS,
        PULL_REQUESTS,
        FILE,
        PULL_REQUEST_DETAIL
    }

    private record ActionPlan(
            Destination source,
            Destination destination,
            String targetExpression,
            boolean inertSelectedCode) {
    }

    private record JourneyEvidence(
            String action,
            String expectedDescription,
            String input,
            int width,
            int height,
            String startHash,
            String endHash,
            Destination destination,
            ReqWeb003CdpBrowser.PointerActivation pointer,
            ReqWeb003CdpBrowser.KeyboardActivation keyboard,
            boolean inertSelectedCode,
            ReqWeb003CdpBrowser.ActionObservations observations,
            Map<String, Object> context,
            boolean destinationReady) {
    }

    private record RestorationEvidence(
            String operation,
            int width,
            int height,
            Destination destination,
            Map<String, Object> context,
            ReqWeb003CdpBrowser.ActionObservations observations) {
    }

    private record ProxyInvocation(
            String pathAndQuery,
            String method,
            boolean browserAuthorizationPresent,
            boolean browserCookiePresent,
            boolean labelledBearerAdded) {
    }

    private record PreviewAsset(MediaType contentType, byte[] content) {
        private PreviewAsset {
            content = content.clone();
        }
    }

    private record VisualPreview(
            Path root,
            Map<String, PreviewAsset> assets,
            byte[] index,
            byte[] bundle,
            byte[] style,
            String scriptPath,
            String stylePath) {
        private VisualPreview {
            index = index.clone();
            bundle = bundle.clone();
            style = style.clone();
        }
    }

    private record BackendResponse(int status, byte[] body) {
        private BackendResponse {
            body = body.clone();
        }
    }

    private ActionPlan actionPlan(String action) {
        return switch (action) {
            case "follow repository \"road-runner\"" -> new ActionPlan(
                    Destination.GROUP,
                    Destination.CODE,
                    repositoryEntityExpression(),
                    false);
            case "inspect the selected Code navigation tab" -> new ActionPlan(
                    Destination.CODE,
                    Destination.CODE,
                    "document.querySelector('[data-widget-id=\"code-navigation\"]')",
                    true);
            case "follow Commits" -> new ActionPlan(
                    Destination.CODE,
                    Destination.COMMITS,
                    "document.querySelector('[data-widget-id=\"commits-navigation\"]')",
                    false);
            case "follow Pull requests" -> new ActionPlan(
                    Destination.CODE,
                    Destination.PULL_REQUESTS,
                    "document.querySelector('[data-widget-id=\"pull-requests-navigation\"]')",
                    false);
            case "open \"README.md\"" -> new ActionPlan(
                    Destination.CODE,
                    Destination.FILE,
                    "document.querySelector('[data-entry-name=\"README.md\"]')?.closest('a')",
                    false);
            case "open pull request \"42\"" -> new ActionPlan(
                    Destination.PULL_REQUESTS,
                    Destination.PULL_REQUEST_DETAIL,
                    "document.querySelector('[data-pull-request-id=\"42\"]')",
                    false);
            case "follow Code from another repository destination" -> new ActionPlan(
                    Destination.PULL_REQUEST_DETAIL,
                    Destination.CODE,
                    "document.querySelector('[data-widget-id=\"code-navigation\"]')",
                    false);
            default -> throw new AssertionError("Unapproved journey action: " + action);
        };
    }

    private static boolean expectedDescriptionMatches(
            Destination destination, String description) {
        String normalized = description.toLowerCase(Locale.ROOT);
        return switch (destination) {
            case CODE -> normalized.contains("code workspace");
            case COMMITS -> normalized.contains("commit-history");
            case PULL_REQUESTS -> normalized.contains("pull-request collection");
            case FILE -> normalized.contains("exact-file");
            case PULL_REQUEST_DETAIL -> normalized.contains("pull-request detail");
            case GROUP -> false;
        };
    }

    private String rootGroupsHash() {
        return "#/groups";
    }

    private String engineeringGroupHash() {
        return "#/groups/" + engineeringGroupId.value();
    }

    private String groupHash() {
        return "#/groups/" + platformGroupId.value();
    }

    private String codeHash() {
        return "#/repositories/" + repositoryId + "/code";
    }

    private String commitsHash() {
        return "#/repositories/" + repositoryId + "/commits";
    }

    private String pullRequestsHash() {
        return "#/repositories/" + repositoryId + "/pull-requests";
    }

    private String fileHash() {
        return "#/repositories/" + repositoryId + "/blob/"
                + mainCommitId + "/" + README_PATH;
    }

    private String pullRequestDetailHash() {
        return pullRequestsHash() + "/" + PULL_REQUEST_ID;
    }

    private String hashFor(Destination destination) {
        return switch (destination) {
            case GROUP -> groupHash();
            case CODE -> codeHash();
            case COMMITS -> commitsHash();
            case PULL_REQUESTS -> pullRequestsHash();
            case FILE -> fileHash();
            case PULL_REQUEST_DETAIL -> pullRequestDetailHash();
        };
    }

    private String appUrl(String hash) {
        return runtimeOrigin + "/app/index.html" + hash;
    }

    private String groupEntityExpression(
            GroupId groupId, String canonicalPath, String localLabel) {
        return "[...document.querySelectorAll('a.entity-card--group')]"
                + ".find((node) => node.getAttribute('data-group-id') === "
                + jsonString(groupId.value().toString())
                + " && node.getAttribute('data-group-route') === "
                + jsonString(canonicalPath)
                + " && node.querySelector('.entity-title')?.textContent.trim() === "
                + jsonString(localLabel) + ")";
    }

    private String repositoryEntityExpression() {
        return "[...document.querySelectorAll('a.entity-card--repository')]"
                + ".find((node) => node.getAttribute('data-repository-id') === "
                + jsonString(repositoryId.toString())
                + " && node.getAttribute('data-repository-path') === "
                + jsonString(CANONICAL_PATH)
                + " && node.querySelector('.entity-title')?.textContent.trim() === "
                + jsonString(REPOSITORY_NAME) + ")";
    }

    private void navigateFresh(Destination destination, int width, int height) {
        browser.setViewport(width, height, width <= 390);
        browser.navigate("about:blank");
        browser.navigate(appUrl(hashFor(destination)));
        waitForDestination(destination);
    }

    private void waitForRootGroup() {
        browser.waitForExpression(
                "location.hash === " + jsonString(rootGroupsHash())
                        + " && document.querySelector('.view-stack--root h1')"
                        + "?.textContent.trim() === 'Groups' && Boolean("
                        + groupEntityExpression(
                                engineeringGroupId, "engineering", "engineering") + ")",
                "root group local-label listing");
    }

    private void waitForCanonicalGroup(
            GroupId groupId,
            String canonicalPath,
            String localLabel,
            String requiredEntityExpression) {
        browser.waitForExpression(
                "location.hash === "
                        + jsonString("#/groups/" + groupId.value())
                        + " && document.querySelector('.view-stack--group .page-heading')"
                        + "?.getAttribute('data-group-id') === "
                        + jsonString(groupId.value().toString())
                        + " && document.querySelector('.view-stack--group .page-heading')"
                        + "?.getAttribute('data-group-route') === "
                        + jsonString(canonicalPath)
                        + " && document.querySelector('.view-stack--group h1')"
                        + "?.textContent.trim() === " + jsonString(localLabel)
                        + " && Boolean(" + requiredEntityExpression + ")",
                canonicalPath + " local-label group listing");
    }

    private void waitForGroupRepository() {
        waitForCanonicalGroup(
                platformGroupId,
                GROUP_PATH,
                "platform",
                repositoryEntityExpression());
    }

    private void waitForDestination(Destination destination) {
        if (destination == Destination.GROUP) {
            waitForGroupRepository();
            return;
        }
        String common = "location.hash === " + jsonString(hashFor(destination))
                + " && document.querySelector('.repository-identity')"
                + "?.getAttribute('data-repository-id') === "
                + jsonString(repositoryId.toString())
                + " && document.querySelector('.repository-identity')"
                + "?.getAttribute('data-repository-path') === "
                + jsonString(CANONICAL_PATH)
                + " && document.querySelector('.repository-identity h1')"
                + "?.textContent.trim() === " + jsonString(REPOSITORY_NAME)
                + (destination == Destination.FILE
                    ? " && document.querySelector('[data-selected-file-commit]')?.dataset.selectedFileCommit === "
                        + jsonString(mainCommitId)
                    : " && document.querySelector('[data-widget-id=\"current-ref\"]')"
                        + "?.getAttribute('data-repository-ref') === " + jsonString(MAIN_REF));
        String specific = switch (destination) {
            case CODE -> "document.querySelector('[data-widget-id=\"code-navigation\"]')"
                    + "?.getAttribute('aria-current') === 'page'"
                    + " && document.querySelectorAll("
                    + "'[data-widget-id=\"file-workbench\"] tbody tr').length === 3"
                    + " && document.querySelector('[data-widget-id=\"project-document\"]')"
                    + "?.getAttribute('data-widget-data-status') === 'live'";
            case COMMITS -> "document.querySelector('[data-widget-id=\"commits-navigation\"]')"
                    + "?.getAttribute('aria-current') === 'page'"
                    + " && document.querySelectorAll('.commit-item').length === 2";
            case PULL_REQUESTS -> "document.querySelector("
                    + "'[data-widget-id=\"pull-requests-navigation\"]')"
                    + "?.getAttribute('aria-current') === 'page'"
                    + " && document.querySelectorAll('[data-pull-request-id]').length === 1"
                    + " && Boolean(document.querySelector('[data-pull-request-id=\"42\"]'))";
            case FILE -> "document.querySelector('a[data-widget-id=\"code-navigation\"]')"
                    + "?.getAttribute('aria-current') === 'location'"
                    + " && document.querySelector('.file-blob-heading')"
                    + "?.textContent.trim() === 'README.md'"
                    + " && document.querySelector('.file-blob')?.textContent.includes("
                    + jsonString("Road Runner is the repository-first") + ")";
            case PULL_REQUEST_DETAIL -> "document.querySelector("
                    + "'a[data-widget-id=\"pull-requests-navigation\"]')"
                    + "?.getAttribute('aria-current') === 'location'"
                    + " && document.querySelector('.pull-request-detail-heading')"
                    + "?.textContent.trim() === 'PR 42'"
                    + " && document.querySelector('.pull-request-status')"
                    + "?.textContent.includes('OPEN')";
            case GROUP -> throw new IllegalStateException("GROUP handled above");
        };
        browser.waitForExpression(common + " && " + specific,
                destination + " destination-specific content");
        browser.waitForExpression(
                "[...document.querySelectorAll('img[data-icon-id]')]"
                        + ".every((image) => image.complete && image.naturalWidth > 0)",
                destination + " local icon resources");
    }

    private ReqWeb003CdpBrowser.ActionObservations assertCleanActionCheck(
            String action,
            ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint) {
        ReqWeb003CdpBrowser.ActionObservations observations =
                browser.observationsSince(checkpoint);
        require(observations.responses().stream()
                        .noneMatch(response -> response.status() >= 400),
                action + " received a 4xx/5xx response: " + observations.responses());
        require(observations.networkFailures().isEmpty(),
                action + " had a failed request: " + observations.networkFailures());
        require(observations.consoleErrors().isEmpty(),
                action + " had a console error: " + observations.consoleErrors());
        return observations;
    }

    private void assertExpectedForbiddenCheck(
            String action,
            ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint) {
        browser.evaluate("new Promise((resolve) => setTimeout(() => resolve(true), 100))");
        ReqWeb003CdpBrowser.ActionObservations observations =
                browser.observationsSince(checkpoint);
        List<ReqWeb003CdpBrowser.BrowserResponse> failures = observations.responses().stream()
                .filter(response -> response.status() >= 400).toList();
        require(failures.size() == 1
                        && failures.get(0).status() == 403
                        && failures.get(0).pathAndQuery().equals(
                                "/api/repositories/" + repositoryId + "/pull-requests"),
                action + " did not produce exactly its real expected 403: failures=" + failures
                        + ", responses=" + observations.responses()
                        + ", requests=" + observations.requests());
        boolean onlyExpectedBrowserLog = observations.consoleErrors().stream()
                .allMatch(error -> "log".equals(error.kind())
                        && (error.message().contains("403")
                                || error.message().toLowerCase(Locale.ROOT)
                                        .contains("forbidden")));
        require(observations.networkFailures().isEmpty() && onlyExpectedBrowserLog,
                action + " produced an unrelated network/console failure: network="
                        + observations.networkFailures() + ", console="
                        + observations.consoleErrors());
    }

    private void performPointerHistoryAction(
            String label, String targetExpression, Destination destination) {
        ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
        browser.physicalClick(targetExpression, label);
        waitForDestination(destination);
        assertCleanActionCheck(label, checkpoint);
    }

    private void performRestoration(
            String operation,
            int width,
            int height,
            Destination destination,
            Runnable navigation) {
        ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint = browser.markObservations();
        navigation.run();
        waitForDestination(destination);
        ReqWeb003CdpBrowser.ActionObservations observations =
                assertCleanActionCheck(
                        operation + " " + destination + " at " + width, checkpoint);
        restorationEvidence.add(new RestorationEvidence(
                operation,
                width,
                height,
                destination,
                browser.evaluateMap(destinationContextExpression()),
                observations));
    }

    private void assertDestinationRevision(Destination destination, Map<String, Object> context, String label) {
        if (destination == Destination.FILE) {
            requireEquals(mainCommitId, context.get("selectedFileCommit"), label + " selected file commit");
            requireEquals("", context.get("selectedRef"), label + " file view current ref");
        } else {
            requireEquals(MAIN_REF, context.get("selectedRef"), label + " selected ref");
        }
    }

    private static boolean destinationMatchesContext(
            Destination destination, Map<String, Object> context) {
        String section = String.valueOf(context.get("activeSection"));
        return switch (destination) {
            case CODE -> "Code".equals(section)
                    && number(context, "rootEntryCount") == 3
                    && String.valueOf(context.get("selectedDetail")).isBlank()
                    && String.valueOf(context.get("filePath")).isBlank();
            case COMMITS -> "Commits".equals(section)
                    && number(context, "commitCount") == 2;
            case PULL_REQUESTS -> "Pull requests".equals(section)
                    && number(context, "pullRequestCount") == 1
                    && String.valueOf(context.get("selectedDetail")).isBlank();
            case FILE -> "Code".equals(section)
                    && README_PATH.equals(context.get("filePath"))
                    && String.valueOf(context.get("fileText")).contains(
                            "Road Runner is the repository-first");
            case PULL_REQUEST_DETAIL -> "Pull requests".equals(section)
                    && PULL_REQUEST_ID.equals(context.get("selectedDetail"))
                    && String.valueOf(context.get("pullRequestStatus")).contains("OPEN");
            case GROUP -> false;
        };
    }

    private static String widgetId(String label) {
        return switch (label) {
            case "Repository identity" -> "repository-identity";
            case "Current ref" -> "current-ref";
            case "Latest commit" -> "latest-commit";
            case "File workbench" -> "file-workbench";
            case "Project document" -> "project-document";
            case "About" -> "about-summary";
            case "Repository collection" -> "repository-collection-action";
            case "Refresh repository" -> "refresh-repository-action";
            case "Code navigation" -> "code-navigation";
            case "Commits navigation" -> "commits-navigation";
            case "Pull requests navigation" -> "pull-requests-navigation";
            case "Repository pulse" -> "repository-pulse";
            case "Clone/access" -> "planned-clone-access";
            case "Branches/tags" -> "planned-branches-tags";
            case "Contributors/membership" -> "planned-contributors-membership";
            case "Releases" -> "planned-releases";
            case "External checks" -> "planned-external-checks";
            case "External artifacts" -> "planned-external-artifacts";
            case "Governance/settings" -> "planned-governance-settings";
            default -> throw new AssertionError("Unknown approved widget label: " + label);
        };
    }

    private static String link(Map<String, Object> representation, String relation) {
        Map<String, Object> links = map(representation.get("_links"));
        Object value = links.get(relation);
        if (value instanceof List<?> candidates) {
            require(!candidates.isEmpty(), "Advertised relation has no link: " + relation);
            value = candidates.get(0);
        }
        return String.valueOf(map(value).get("href"));
    }

    private static Map<String, Object> itemBy(
            List<Map<String, Object>> items,
            String key,
            Object expected,
            String description) {
        return items.stream()
                .filter(item -> Objects.equals(expected, item.get(key)))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Missing " + description + "; expected " + key + "=" + expected));
    }

    private static Map<String, Object> visibleCard(
            Map<String, Object> snapshot, String kind, String visibleLabel) {
        if (snapshot == null) {
            throw new AssertionError(
                    "Missing browser snapshot for " + kind + " card " + visibleLabel);
        }
        return mapList(snapshot.get("cards")).stream()
                .filter(card -> kind.equals(card.get("kind"))
                        && visibleLabel.equals(card.get("visibleLabel")))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "Missing visible local " + kind + " card " + visibleLabel
                                + "; cards=" + snapshot.get("cards")));
    }

    private static Map<String, Object> heading(Map<String, Object> snapshot) {
        if (snapshot == null) {
            throw new AssertionError("Missing browser snapshot for group heading");
        }
        return map(snapshot.get("heading"));
    }

    private static void assertLocalLabelSequence(
            List<String> observed, List<String> expected, String description) {
        requireEquals(expected, observed, description + " local-label sequence");
        for (int index = 0; index < observed.size(); index++) {
            String label = observed.get(index);
            require(!label.contains("/"),
                    description + " contains a concatenated canonical label: " + label);
            if (index > 1) {
                String ancestorPrefix = String.join("/", observed.subList(1, index + 1));
                require(!label.equals(ancestorPrefix)
                                && !label.startsWith(observed.get(index - 1) + "/"),
                        description + " repeats an ancestor prefix: " + label);
            }
        }
    }

    private static void requireAccessibleName(
            Map<String, Object> identity,
            String expectedVisibleLabel,
            List<String> accessibleContext,
            String description) {
        requireEquals(expectedVisibleLabel, identity.get("visibleLabel"),
                description + " visible local label");
        String accessibleName = String.valueOf(identity.get("accessibleName"));
        require(!accessibleName.isBlank(), description + " accessible name is blank");
        String normalized = accessibleName.toLowerCase(Locale.ROOT);
        require(normalized.contains(expectedVisibleLabel.toLowerCase(Locale.ROOT))
                        && accessibleContext.stream().allMatch(context ->
                                normalized.contains(context.toLowerCase(Locale.ROOT))),
                description + " accessible name lacks local label/context: "
                        + accessibleName);
    }

    private static String localLabelSnapshotExpression() {
        return """
                (() => {
                  const heading = document.querySelector(
                    '.view-stack--group .page-heading');
                  const crumbs = [...document.querySelectorAll('.breadcrumb-list .crumb')];
                  const cards = [...document.querySelectorAll(
                    '.entity-card--group,.entity-card--repository')];
                  return {
                    hash: location.hash,
                    heading: {
                      visibleLabel: heading?.querySelector('h1')
                        ?.textContent.trim() ?? '',
                      accessibleName: heading?.querySelector('h1')
                        ?.getAttribute('aria-label') ?? '',
                      identityId: heading?.getAttribute('data-group-id') ?? '',
                      canonicalPath: heading?.getAttribute('data-group-route') ?? ''
                    },
                    breadcrumbs: crumbs.map((node) => ({
                      visibleLabel: node.textContent.trim(),
                      tag: node.tagName,
                      href: node.getAttribute('href') ?? '',
                      halHref: node.getAttribute('data-hal-href') ?? '',
                      current: node.getAttribute('aria-current') ?? ''
                    })),
                    cards: cards.map((node) => ({
                      kind: node.classList.contains('entity-card--group')
                        ? 'group' : 'repository',
                      tag: node.tagName,
                      visibleLabel: node.querySelector('.entity-title')
                        ?.textContent.trim() ?? '',
                      accessibleName: node.getAttribute('aria-label') ?? '',
                      href: node.getAttribute('href') ?? '',
                      halHref: node.getAttribute('data-hal-href') ?? '',
                      groupId: node.getAttribute('data-group-id') ?? '',
                      groupRoute: node.getAttribute('data-group-route') ?? '',
                      repositoryId: node.getAttribute('data-repository-id') ?? '',
                      repositoryPath: node.getAttribute('data-repository-path') ?? ''
                    }))
                  };
                })()
                """;
    }

    private String destinationContextExpression() {
        return """
                (() => {
                  const identity = document.querySelector('.repository-identity');
                  const crumbs = [...document.querySelectorAll('.breadcrumb-list .crumb')];
                  return {
                    viewportWidth: innerWidth,
                    viewportHeight: innerHeight,
                    hash: location.hash,
                    repositoryId: identity?.getAttribute('data-repository-id') ?? '',
                    canonicalPath: identity?.getAttribute('data-repository-path') ?? '',
                    localRepositoryName: identity?.querySelector('h1')
                      ?.textContent.trim() ?? '',
                    repositoryAccessibleName: identity?.querySelector('h1')
                      ?.getAttribute('aria-label') ?? '',
                    breadcrumbLabels: crumbs.map((node) => node.textContent.trim()),
                    breadcrumbHrefs: crumbs.map((node) =>
                      node.getAttribute('href') ?? ''),
                    breadcrumbHalHrefs: crumbs.map((node) =>
                      node.getAttribute('data-hal-href') ?? ''),
                    repositorySelfHalHref: identity?.getAttribute('data-hal-href')
                    ?? document.querySelector('[data-widget-id="refresh-repository-action"]')
                      ?.getAttribute('data-hal-href') ?? '',
                    selectedRef: document.querySelector('[data-widget-id="current-ref"]')
                      ?.getAttribute('data-repository-ref') ?? '',
                    selectedFileCommit: document.querySelector('[data-selected-file-commit]')
                      ?.dataset.selectedFileCommit ?? '',
                    activeSection: document.querySelector('.repository-tab:is([aria-current="page"],[aria-current="location"])')
                      ?.querySelector('.repository-tab-label')?.textContent.trim() ?? '',
                    selectedDetail: (document.querySelector(
                      '.pull-request-detail-heading')?.textContent ?? '')
                      .replace(/^PR\s+/u, '').trim(),
                    pullRequestStatus: document.querySelector('.pull-request-status')
                      ?.textContent.replace(/\s+/g, ' ').trim() ?? '',
                    filePath: document.querySelector('.file-blob-heading')
                      ?.textContent.trim() ?? '',
                    fileText: document.querySelector('.file-blob')?.textContent ?? '',
                    rootEntryCount: document.querySelectorAll(
                      '[data-widget-id="file-workbench"] tbody tr').length,
                    commitCount: document.querySelectorAll('.commit-item').length,
                    pullRequestCount: document.querySelectorAll(
                      '[data-pull-request-id]').length,
                    visibleContext: document.querySelector('.primary-work')
                      ?.textContent.replace(/\s+/g, ' ').trim() ?? ''
                  };
                })()
                """;
    }

    private static String v3RepositorySnapshotExpression() {
        return """
                (() => {
                  const widget = (id) => document.querySelector(
                    `[data-widget-id="${id}"]`);
                  const identity = document.querySelector('.repository-identity');
                  const crumbs = [...document.querySelectorAll('.breadcrumb-list .crumb')];
                  return {
                    hash: location.hash,
                    repositoryId: identity?.getAttribute('data-repository-id') ?? '',
                    canonicalPath: identity?.getAttribute('data-repository-path') ?? '',
                    localRepositoryName: identity?.querySelector('h1')
                      ?.textContent.trim() ?? '',
                    repositoryAccessibleName: identity?.querySelector('h1')
                      ?.getAttribute('aria-label') ?? '',
                    breadcrumbs: crumbs.map((node) => ({
                      visibleLabel: node.textContent.trim(),
                      tag: node.tagName,
                      href: node.getAttribute('href') ?? '',
                      halHref: node.getAttribute('data-hal-href') ?? '',
                      current: node.getAttribute('aria-current') ?? ''
                    })),
                    activeSection: document.querySelector(
                      '.repository-tab[aria-current="page"] .repository-tab-label')
                      ?.textContent.trim() ?? '',
                    rootEntryCount: document.querySelectorAll(
                      '[data-widget-id="file-workbench"] tbody tr').length,
                    overviewPresent: Boolean(document.querySelector(
                      '.repository-overview,[data-destination="repository-overview"]'))
                      || [...document.querySelectorAll('h1,h2')]
                        .some((node) => node.textContent.trim() === 'Repository overview'),
                    activeCodeTag: widget('code-navigation')?.tagName ?? '',
                    activeCodeCurrent: widget('code-navigation')
                      ?.getAttribute('aria-current') ?? '',
                    currentRef: widget('current-ref')
                      ?.getAttribute('data-repository-ref') ?? '',
                    latestCommit: widget('latest-commit')
                      ?.getAttribute('data-latest-commit') ?? '',
                    fileNames: [...document.querySelectorAll('[data-entry-name]')]
                      .map((node) => node.getAttribute('data-entry-name')),
                    projectDocumentPath: widget('project-document')
                      ?.getAttribute('data-readme') ?? '',
                    projectDocumentText: widget('project-document')
                      ?.querySelector('.project-document__content')?.textContent ?? '',
                    aboutText: widget('about-summary')
                      ?.textContent.replace(/\s+/g, ' ').trim() ?? '',
                    collectionHalHref: widget('repository-collection-action')
                      ?.getAttribute('data-hal-href') ?? '',
                    refreshHalHref: widget('refresh-repository-action')
                      ?.getAttribute('data-hal-href') ?? '',
                    codeHalHref: widget('code-navigation')
                      ?.getAttribute('data-hal-href') ?? '',
                    commitsHalHref: widget('commits-navigation')
                      ?.getAttribute('data-hal-href') ?? '',
                    pullRequestsHalHref: widget('pull-requests-navigation')
                      ?.getAttribute('data-hal-href') ?? ''
                  };
                })()
                """;
    }

    private static String derivedMetricsExpression() {
        return """
                (() => {
                  const widget = (id) => document.querySelector(
                    `[data-widget-id="${id}"]`);
                  const value = (id) => Number(widget(id)?.querySelector(
                    '.repository-tab-metric-value')?.textContent.trim());
                  const text = (node) => node?.textContent
                    .replace(/\s+/g, ' ').trim() ?? '';
                  const pulse = [...document.querySelectorAll('[data-metric-id]')];
                  return {
                    codeValue: value('code-navigation'),
                    commitsValue: value('commits-navigation'),
                    pullRequestsValue: value('pull-requests-navigation'),
                    codeText: text(widget('code-navigation')),
                    commitsText: text(widget('commits-navigation')),
                    pullRequestsText: text(widget('pull-requests-navigation')),
                    pulseValues: Object.fromEntries(pulse.map((metric) => [
                      metric.getAttribute('data-metric-id'),
                      Number(metric.querySelector('.pulse-metric__value')
                        ?.textContent.trim())
                    ])),
                    pulseBoundaries: Object.fromEntries(pulse.map((metric) => [
                      metric.getAttribute('data-metric-id'),
                      text(metric.querySelector('.pulse-metric__boundary'))
                    ])),
                    pulseText: text(widget('repository-pulse'))
                  };
                })()
                """;
    }

    private static String layoutSnapshotExpression() {
        return """
                (() => {
                  const visible = (node) => {
                    if (!node) return false;
                    const style = getComputedStyle(node);
                    const box = node.getBoundingClientRect();
                    return style.display !== 'none' && style.visibility !== 'hidden'
                      && Number(style.opacity) > 0 && box.width > 0 && box.height > 0;
                  };
                  const controls = [...document.querySelectorAll(
                    'a[href],button,summary,[data-widget-id="code-navigation"]')]
                    .filter(visible);
                  const boxes = controls.map((node) => {
                    const box = node.getBoundingClientRect();
                    return { node, left: box.left, right: box.right,
                      top: box.top, bottom: box.bottom };
                  });
                  let overlaps = 0;
                  for (let left = 0; left < boxes.length; left += 1) {
                    for (let right = left + 1; right < boxes.length; right += 1) {
                      const a = boxes[left]; const b = boxes[right];
                      if (a.node.contains(b.node) || b.node.contains(a.node)) continue;
                      const width = Math.max(0,
                        Math.min(a.right, b.right) - Math.max(a.left, b.left));
                      const height = Math.max(0,
                        Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top));
                      if (width * height > 4) overlaps += 1;
                    }
                  }
                  const header = document.querySelector('.repository-identity');
                  const navigation = document.querySelector(
                    'nav[aria-label="Repository sections"]');
                  const primary = document.querySelector('.primary-work');
                  const supporting = document.querySelector('.repository-sidebar');
                  const ordered = (a, b) => Boolean(a && b
                    && (a.compareDocumentPosition(b)
                      & Node.DOCUMENT_POSITION_FOLLOWING));
                  const active = document.querySelector(
                    '[data-widget-id="code-navigation"]');
                  return {
                    viewportWidth: innerWidth,
                    viewportHeight: innerHeight,
                    horizontalOverflow: document.documentElement.scrollWidth > innerWidth
                      || document.body.scrollWidth > innerWidth,
                    clippedTargets: boxes.filter((box) =>
                      box.left < -0.5 || box.right > innerWidth + 0.5).length,
                    overlappingTargets: overlaps,
                    repositoryId: header?.getAttribute('data-repository-id') ?? '',
                    canonicalPath: header?.getAttribute('data-repository-path') ?? '',
                    localRepositoryName: header?.querySelector('h1')
                      ?.textContent.trim() ?? '',
                    breadcrumbLabels: [...document.querySelectorAll(
                      '.breadcrumb-list .crumb')].map((node) => node.textContent.trim()),
                    selectedRef: document.querySelector('[data-widget-id="current-ref"]')
                      ?.getAttribute('data-repository-ref') ?? '',
                    activeSection: active?.querySelector('.repository-tab-label')
                      ?.textContent.trim() ?? '',
                    fileNames: [...document.querySelectorAll('[data-entry-name]')]
                      .map((node) => node.getAttribute('data-entry-name')),
                    hierarchyOrder: ordered(header, navigation)
                      && ordered(navigation, primary) && ordered(primary, supporting),
                    labelsVisible: controls.every((node) =>
                      node.textContent.replace(/\s+/g, ' ').trim() !== ''),
                    activeTargetVisible: visible(active)
                      && active.getAttribute('aria-current') === 'page'
                  };
                })()
                """;
    }

    private static String contrastExpression() {
        return """
                (() => {
                  const parse = (value) => {
                    const hex = value.trim().match(/^#([0-9a-f]{6})$/iu);
                    if (hex) return [0, 2, 4].map((offset) =>
                      Number.parseInt(hex[1].slice(offset, offset + 2), 16));
                    const rgb = value.match(/rgba?[(]([^)]+)[)]/iu);
                    if (!rgb) return null;
                    return rgb[1].split(/[ ,/]+/u).filter(Boolean)
                      .slice(0, 3).map(Number);
                  };
                  const luminance = (rgb) => {
                    const channels = rgb.map((component) => {
                      const value = component / 255;
                      return value <= 0.04045 ? value / 12.92
                        : ((value + 0.055) / 1.055) ** 2.4;
                    });
                    return 0.2126 * channels[0] + 0.7152 * channels[1]
                      + 0.0722 * channels[2];
                  };
                  const ratio = (left, right) => {
                    const a = luminance(left); const b = luminance(right);
                    return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
                  };
                  const background = (node) => {
                    for (let current = node; current; current = current.parentElement) {
                      const value = getComputedStyle(current).backgroundColor;
                      if (!value.endsWith(', 0)') && value !== 'rgba(0, 0, 0, 0)') {
                        const parsed = parse(value);
                        if (parsed) return parsed;
                      }
                    }
                    return parse(getComputedStyle(document.body).backgroundColor);
                  };
                  const walker = document.createTreeWalker(
                    document.body, NodeFilter.SHOW_TEXT);
                  const samples = [];
                  for (let node = walker.nextNode(); node; node = walker.nextNode()) {
                    const text = node.textContent.replace(/\s+/g, ' ').trim();
                    const parent = node.parentElement;
                    if (!text || !parent || parent.closest('[aria-hidden="true"]')
                      || parent.closest('.visually-hidden')
                      || ['SCRIPT', 'STYLE'].includes(parent.tagName)) continue;
                    const style = getComputedStyle(parent);
                    const range = document.createRange(); range.selectNodeContents(node);
                    const box = range.getBoundingClientRect();
                    if (style.display === 'none' || style.visibility === 'hidden'
                      || Number(style.opacity) === 0 || box.width === 0 || box.height === 0) continue;
                    const foreground = parse(style.color);
                    const surface = background(parent);
                    if (foreground && surface) samples.push({
                      ratio: ratio(foreground, surface),
                      text: text.slice(0, 100),
                      tag: parent.tagName,
                      className: parent.className
                    });
                  }
                  samples.sort((a, b) => a.ratio - b.ratio);
                  const root = getComputedStyle(document.documentElement);
                  return {
                    minimumTextContrast: samples[0]?.ratio ?? 21,
                    minimumTextSample: samples[0] ?? null,
                    focusIndicatorContrast: ratio(
                      parse(root.getPropertyValue('--night')),
                      parse(root.getPropertyValue('--canvas'))),
                    activeIndicatorContrast: ratio(
                      parse(root.getPropertyValue('--accent')),
                      parse(root.getPropertyValue('--surface-accent')))
                  };
                })()
                """;
    }

    private static boolean iconLegibilityEvidenceIsValid(
            Map<String, Object> evidence, long registeredIconCount) {
        return number(evidence, "uniqueIcons") == registeredIconCount
                && number(evidence, "missingRegisteredIcons") == 0
                && number(evidence, "unknownIconIds") == 0
                && number(evidence, "unloadedOrNonSvgIcons") == 0
                && number(evidence, "invalidDeclaredSizes") == 0
                && number(evidence, "renderedSizeMismatches") == 0
                && number(evidence, "unauthorizedDeclaredSizes") == 0
                && number(evidence, "clippedIcons") == 0;
    }

    private static String iconLegibilityExpression(
            Map<String, List<Integer>> registeredSizesByIcon) {
        return """
                (() => {
                  const registeredSizesByIcon = %s;
                  const icons = [...document.querySelectorAll('img[data-icon-id]')];
                  const unique = new Set(icons.map((icon) =>
                    icon.getAttribute('data-icon-id')));
                  const declaration = (icon) => {
                    const widthAttribute = icon.getAttribute('width');
                    const heightAttribute = icon.getAttribute('height');
                    return {
                      widthAttribute,
                      heightAttribute,
                      width: Number(widthAttribute),
                      height: Number(heightAttribute),
                      valid: /^[1-9]\\d*$/u.test(widthAttribute ?? '')
                        && /^[1-9]\\d*$/u.test(heightAttribute ?? '')
                    };
                  };
                  const loadedNonzeroSvg = (icon) => {
                    const box = icon.getBoundingClientRect();
                    let svgSource = false;
                    try {
                      const source = new URL(
                        icon.currentSrc || icon.getAttribute('src') || '',
                        document.baseURI);
                      svgSource = source.pathname.toLowerCase().endsWith('.svg');
                    } catch (_invalidSource) {
                      svgSource = false;
                    }
                    return icon.complete && icon.naturalWidth > 0
                      && icon.naturalHeight > 0 && box.width > 0 && box.height > 0
                      && svgSource;
                  };
                  const clipped = (icon) => {
                    const box = icon.getBoundingClientRect();
                    const parent = icon.parentElement?.getBoundingClientRect();
                    return box.width <= 0 || box.height <= 0 || !parent
                      || box.left < parent.left - 0.5 || box.right > parent.right + 0.5
                      || box.top < parent.top - 0.5 || box.bottom > parent.bottom + 0.5;
                  };
                  const knownIcon = (id) => Object.prototype.hasOwnProperty.call(
                    registeredSizesByIcon, id);
                  return {
                    uniqueIcons: unique.size,
                    missingRegisteredIcons: Object.keys(registeredSizesByIcon)
                      .filter((id) => !unique.has(id)).length,
                    unknownIconIds: [...unique].filter((id) => !knownIcon(id)).length,
                    unloadedOrNonSvgIcons: icons.filter((icon) =>
                      !loadedNonzeroSvg(icon)).length,
                    invalidDeclaredSizes: icons.filter((icon) => {
                      const size = declaration(icon);
                      return !size.valid || !Number.isInteger(size.width)
                        || !Number.isInteger(size.height)
                        || size.width <= 0 || size.height <= 0;
                    }).length,
                    renderedSizeMismatches: icons.filter((icon) => {
                      const size = declaration(icon);
                      if (!size.valid || !Number.isInteger(size.width)
                        || !Number.isInteger(size.height)
                        || size.width <= 0 || size.height <= 0) return false;
                      const box = icon.getBoundingClientRect();
                      return Math.abs(box.width - size.width) > 1
                        || Math.abs(box.height - size.height) > 1;
                    }).length,
                    unauthorizedDeclaredSizes: icons.filter((icon) => {
                      const id = icon.getAttribute('data-icon-id');
                      const size = declaration(icon);
                      if (!knownIcon(id) || !size.valid
                        || !Number.isInteger(size.width)
                        || !Number.isInteger(size.height)
                        || size.width <= 0 || size.height <= 0) return false;
                      const authorized = registeredSizesByIcon[id];
                      return authorized.length > 0
                        && (size.width !== size.height
                          || !authorized.includes(size.width));
                    }).length,
                    clippedIcons: icons.filter(clipped).length,
                    zoom: visualViewport?.scale ?? 1
                  };
                })()
                """.formatted(jsonValue(registeredSizesByIcon));
    }

    private Map<String, Object> servedJson(String path) {
        return jsonMap(liveBytes(path));
    }

    private byte[] liveBytes(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder(runtimeOrigin.resolve(path))
                    .timeout(Duration.ofSeconds(10)).GET().build();
            HttpResponse<byte[]> response = HttpClient.newHttpClient().send(
                    request, HttpResponse.BodyHandlers.ofByteArray());
            require(response.statusCode() == 200,
                    "Served resource " + path + " returned " + response.statusCode());
            return response.body();
        } catch (IOException failure) {
            throw new IllegalStateException("Served resource probe failed for " + path, failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Served resource probe interrupted for " + path, failure);
        }
    }

    private static double cssPixels(String value) {
        return Double.parseDouble(value.replace("px", "").trim());
    }

    private void startIfNecessary() {
        if (runtimeOrigin != null) return;
        try {
            start();
        } catch (IOException failure) {
            throw new IllegalStateException("REQ-WEB-003 acceptance runtime could not start", failure);
        }
    }

    private void start() throws IOException {
        packagedIndex = readClasspath("graphical-web/index.html");
        String productionIndex = new String(packagedIndex, StandardCharsets.UTF_8);
        productionScriptPath = extractPath(
                SCRIPT_PATH, productionIndex, "production hashed JavaScript bundle");
        productionStylePath = extractPath(
                STYLE_PATH, productionIndex, "production hashed stylesheet");
        packagedBundle = readClasspath(
                "graphical-web" + productionScriptPath.substring(4));
        packagedStyle = readClasspath(
                "graphical-web" + productionStylePath.substring(4));
        packagedBundleSha256 = sha256(packagedBundle);

        VisualPreview visualPreview = loadVisualPreview();
        visualPreviewRoot = visualPreview.root();
        visualPreviewAssets = visualPreview.assets();
        previewIndex = visualPreview.index();
        previewBundle = visualPreview.bundle();
        previewStyle = visualPreview.style();
        previewScriptPath = visualPreview.scriptPath();
        previewStylePath = visualPreview.stylePath();
        assertProductionBundleStrictAndUnpatched();

        ReactiveAuthenticationManager fixtureAuthentication = authentication -> {
            if (!TEST_BEARER.equals(authentication.getCredentials())) {
                return Mono.error(new BadCredentialsException(
                        "Labelled REQ-WEB-003 proxy credential did not match"));
            }
            return Mono.just(UsernamePasswordAuthenticationToken.authenticated(
                    PRINCIPAL,
                    null,
                    List.of(new SimpleGrantedAuthority(
                            ReqWeb020SecurityBridge.oidcBoundPrincipalAuthority()))));
        };
        RuntimeSurface surface = ReqWeb020SecurityBridge.local(fixtureAuthentication);

        scenarioRoot = Path.of("target", "req-web-003", UUID.randomUUID().toString());
        Files.createDirectories(scenarioRoot);
        hostedRoot = scenarioRoot.resolve("hosted");
        catalogStore = new SqliteNamespaceCatalogAdapter(
                "jdbc:sqlite:" + scenarioRoot.resolve("catalog.sqlite"), 1, 32);
        catalogStore.initialize().block();
        GroupCatalogAuthorizationPort authorization = (principalId, groupId) ->
                Mono.just(Set.of(
                        "CREATE_ROOT_GROUP", "CREATE_SUBGROUP", "CREATE_REPOSITORY",
                        "LIST_GROUPS", "READ_GROUP",
                        "LIST_REPOSITORIES", "READ_REPOSITORY"));
        catalog = new GroupCatalogService(
                catalogStore, catalogStore, authorization, catalogStore, catalogStore);
        provisioning = new LocalBareHostedRepositoryProvisioningAdapter(hostedRoot, 1, 32);
        hostedReads = new LocalBareHostedRepositoryReadAdapter(hostedRoot, 2, 32);
        pullRequestStore = new SqlitePullRequestRepositoryAdapter(
                "jdbc:sqlite:" + scenarioRoot.resolve("pull-requests.sqlite"), 1, 32);
        pullRequestStore.initialize().block();

        startLiveSocket();
        var browsing = new works.magrathea.git.git.repository.application.StableRepositoryBrowsingUseCases(
                new works.magrathea.git.bootstrap.GroupCatalogRepositoryRefDiscoveryContextAcl(catalog),
                new works.magrathea.git.bootstrap.CurrentRepositoryRefDiscoveryAuthorizationAcl(catalogStore),
                hostedReads, new RepositoryBrowsingUseCases.Limits(32, 16, 16_384));
        var reviews = new PullRequestReadService(new CatalogReviewRepositoryContext(catalog),
                pullRequestStore, pullRequestStore, pullRequestStore, pullRequestStore,
                pullRequestStore, pullRequestStore, pullRequestStore, pullRequestStore, pullRequestStore);
        NamespaceCatalogRestHandler catalogHandler = new NamespaceCatalogRestHandler(runtimeOrigin, catalog,
                new works.magrathea.git.web.experience.application.ReadRepositoryWebDetail(catalog,
                        reviews::mayNavigateForAdmittedRepository));
        RepositoryBrowsingRestHandler repositoryHandler =
                new RepositoryBrowsingRestHandler(runtimeOrigin, browsing);
        PullRequestRestHandler pullRequestHandler = new PullRequestRestHandler(runtimeOrigin, reviews);
        var refHandler = new works.magrathea.git.web.experience.adapter.RepositoryRefRestHandler(
                runtimeOrigin, new works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryUseCase(
                        new works.magrathea.git.bootstrap.GroupCatalogRepositoryRefDiscoveryContextAcl(catalog),
                        new works.magrathea.git.bootstrap.CurrentRepositoryRefDiscoveryAuthorizationAcl(catalogStore),
                        hostedReads, (principal, id, namespace, refs) -> reactor.core.publisher.Mono.just(
                                new works.magrathea.git.git.repository.application.RefProtectionPort.RefPolicy(id, namespace,
                                        works.magrathea.git.git.repository.application.RefProtectionPort.Status.NO_PROFILE, Map.of()))));
        RouterFunction<ServerResponse> protectedRoutes = surface.routes()
                .and(catalogHandler.routes())
                .and(repositoryHandler.routes())
                .and(refHandler.routes())
                .and(new works.magrathea.git.web.experience.adapter.RepositoryLanguagesRestHandler(
                        new works.magrathea.git.analytics.application.RepositoryLanguageAnalytics(
                                browsing, reactor.core.scheduler.Schedulers.parallel(), java.time.Clock.systemUTC())).routes())
                .and(pullRequestHandler.routes());
        protectedBackendHandler = securedHandler(protectedRoutes, surface);
        protectedBackendClient = WebTestClient.bindToWebHandler(protectedBackendHandler)
                .configureClient()
                .responseTimeout(Duration.ofSeconds(10))
                .build();
        WebHandler previewAssetHandler = RouterFunctions.toWebHandler(
                visualPreviewRoutes());
        liveHandler.set(previewGateway(previewAssetHandler, protectedBackendHandler));
        probeLiveRuntime();
    }

    private void seedGroup(String canonicalGroupPath) {
        NamespacePath groupPath = path(canonicalGroupPath);
        List<String> segments = groupPath.segments();
        List<String> prefix = new ArrayList<>();
        GroupId parentGroupId = null;
        for (int index = 0; index < segments.size(); index++) {
            prefix.add(segments.get(index));
            NamespacePath current = new NamespacePath(List.copyOf(prefix));
            NamespacePath parent = index == 0
                    ? null
                    : new NamespacePath(List.copyOf(prefix.subList(0, index)));
            catalogStore.createGroup(new GroupRow(current, parent)).block();
            NamespaceGroupRow existing = catalogStore
                    .findGroupByCanonicalPath(current).block();
            if (existing == null) {
                GroupId id = GroupId.of(UUID.randomUUID());
                Group admitted;
                if (index == 0) {
                    admitted = Group.admitRoot(id, GroupSlug.of(segments.get(index)));
                    catalogStore.createRootGroup(new NamespaceGroupRow(
                            admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                            .block();
                } else {
                    admitted = Group.admitSubgroup(
                            id,
                            GroupSlug.of(segments.get(index)),
                            SubgroupScope.of(parentGroupId),
                            segments.subList(0, index));
                    catalogStore.createSubgroup(new NamespaceGroupRow(
                            admitted.id(), admitted.slug(), admitted.scope(), admitted.route()))
                            .block();
                }
                parentGroupId = id;
            } else {
                parentGroupId = existing.id();
            }
            if (index == 0) {
                engineeringGroupId = parentGroupId;
            }
        }
        platformGroupId = parentGroupId;
    }

    private void seedRepository() {
        repositoryId = UUID.randomUUID();
        NamespacePath group = path(GROUP_PATH);
        List<String> segments = new ArrayList<>(group.segments());
        segments.add(REPOSITORY_NAME);
        catalogStore.createRepository(new RepositoryRow(
                repositoryId,
                group,
                REPOSITORY_NAME,
                new NamespacePath(List.copyOf(segments))))
                .block();
        catalogStore.saveCurrentGroupPermissionGrant(
                        new CurrentGroupPermissionGrantRow(
                                PRINCIPAL,
                                platformGroupId,
                                RepositoryPermission.REPOSITORY_READ))
                .block();
        provisioning.provision(repositoryId).block();
        seedGitRepository();
        pullRequestStore.open(
                        repositoryId.toString(),
                        PULL_REQUEST_ID,
                        FEATURE_REF,
                        MAIN_REF,
                        featureCommitId,
                        mainCommitId,
                        "Preserve repository context")
                .block();
        pullRequestStore.setReadPermission(
                repositoryId.toString(), PRINCIPAL, true).block();
        pullRequestStore.setViewPermission(
                repositoryId.toString(), PULL_REQUEST_ID, PRINCIPAL, true).block();
    }

    private void seedGitRepository() {
        Path gitDirectory = provisioning.repositoryDirectory(repositoryId);
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile()).setBare().build();
                ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId readmeBlob = inserter.insert(
                    Constants.OBJ_BLOB, README_CONTENT.getBytes(StandardCharsets.UTF_8));
            ObjectId projectBlob = inserter.insert(
                    Constants.OBJ_BLOB, PROJECT_FILE_CONTENT.getBytes(StandardCharsets.UTF_8));
            ObjectId sourceBlob = inserter.insert(
                    Constants.OBJ_BLOB,
                    "package road.runner;\n\npublic final class Main { }\n"
                            .getBytes(StandardCharsets.UTF_8));
            TreeFormatter root = new TreeFormatter();
            root.append(README_PATH, FileMode.REGULAR_FILE, readmeBlob);
            root.append(PROJECT_FILE_PATH, FileMode.REGULAR_FILE, projectBlob);
            root.append("src", FileMode.TREE, insertSourceTree(inserter, sourceBlob));
            ObjectId treeId = inserter.insert(root);

            PersonIdent baseIdentity = new PersonIdent(
                    "Magrathea Collaborator",
                    "alice@magrathea.test",
                    Instant.ofEpochSecond(60),
                    ZoneOffset.UTC);
            CommitBuilder base = new CommitBuilder();
            base.setTreeId(treeId);
            base.setAuthor(baseIdentity);
            base.setCommitter(baseIdentity);
            base.setMessage("Seed repository project");
            ObjectId baseId = inserter.insert(base);

            PersonIdent mainIdentity = new PersonIdent(
                    "Magrathea Collaborator",
                    "alice@magrathea.test",
                    Instant.ofEpochSecond(120),
                    ZoneOffset.UTC);
            CommitBuilder main = new CommitBuilder();
            main.setTreeId(treeId);
            main.setParentId(baseId);
            main.setAuthor(mainIdentity);
            main.setCommitter(mainIdentity);
            main.setMessage("Complete bounded main history");
            ObjectId mainId = inserter.insert(main);

            PersonIdent featureIdentity = new PersonIdent(
                    "Magrathea Collaborator",
                    "alice@magrathea.test",
                    Instant.ofEpochSecond(180),
                    ZoneOffset.UTC);
            CommitBuilder feature = new CommitBuilder();
            feature.setTreeId(treeId);
            feature.setParentId(mainId);
            feature.setAuthor(featureIdentity);
            feature.setCommitter(featureIdentity);
            feature.setMessage("Preserve repository context");
            ObjectId featureId = inserter.insert(feature);
            inserter.flush();
            updateRef(repository, MAIN_REF, mainId);
            updateRef(repository, FEATURE_REF, featureId);
            baseCommitId = baseId.name();
            mainCommitId = mainId.name();
            featureCommitId = featureId.name();
        } catch (IOException failure) {
            throw new AssertionError("Cannot seed the real road-runner JGit repository", failure);
        }
    }

    private static ObjectId insertSourceTree(
            ObjectInserter inserter, ObjectId sourceBlob) throws IOException {
        TreeFormatter source = new TreeFormatter();
        source.append("Main.java", FileMode.REGULAR_FILE, sourceBlob);
        return inserter.insert(source);
    }

    private static void updateRef(
            Repository repository, String refName, ObjectId objectId) throws IOException {
        RefUpdate update = repository.updateRef(refName);
        update.disableRefLog();
        update.setNewObjectId(objectId);
        RefUpdate.Result result = update.update();
        require(Set.of(
                        RefUpdate.Result.NEW,
                        RefUpdate.Result.FAST_FORWARD,
                        RefUpdate.Result.FORCED,
                        RefUpdate.Result.NO_CHANGE).contains(result),
                "JGit could not seed " + refName + ": " + result);
    }

    private void startLiveSocket() {
        socketAdapter = new HttpWebHandlerAdapter(exchange ->
                Mono.defer(() -> {
                    WebHandler handler = liveHandler.get();
                    if (handler == null) {
                        return Mono.error(new IllegalStateException(
                                "REQ-WEB-003 live handler is not initialized"));
                    }
                    return handler.handle(exchange);
                }));
        socketAdapter.afterPropertiesSet();
        server = HttpServer.create()
                .host("127.0.0.1")
                .port(0)
                .handle(new ReactorHttpHandlerAdapter(socketAdapter))
                .bindNow(Duration.ofSeconds(10));
        runtimeOrigin = URI.create("http://127.0.0.1:" + server.port());
    }

    private RouterFunction<ServerResponse> visualPreviewRoutes() {
        RouterFunctions.Builder routes = RouterFunctions.route();
        for (Map.Entry<String, PreviewAsset> entry : visualPreviewAssets.entrySet()) {
            String route = entry.getKey();
            PreviewAsset asset = entry.getValue();
            routes.GET(route, request -> ServerResponse.ok()
                    .contentType(asset.contentType())
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .bodyValue(asset.content()));
        }
        return routes.build();
    }

    private WebHandler previewGateway(
            WebHandler previewAssets, WebHandler protectedBackend) {
        return exchange -> Mono.defer(() -> {
            String path = exchange.getRequest().getURI().getRawPath();
            if (path.startsWith(INTERNAL_PROXY_PREFIX)) {
                return reject(exchange, HttpStatus.NOT_FOUND);
            }
            if (isApiPath(path)) {
                return forwardPreviewApi(exchange, protectedBackend);
            }
            return previewAssets.handle(exchange);
        });
    }

    private Mono<Void> forwardPreviewApi(
            ServerWebExchange exchange, WebHandler protectedBackend) {
        HttpHeaders inbound = exchange.getRequest().getHeaders();
        boolean authorizationPresent = inbound.getFirst(HttpHeaders.AUTHORIZATION) != null;
        boolean cookiePresent = inbound.getFirst(HttpHeaders.COOKIE) != null
                || !exchange.getRequest().getCookies().isEmpty();
        boolean readOnly = HttpMethod.GET.equals(exchange.getRequest().getMethod());
        boolean admitted = readOnly && !authorizationPresent && !cookiePresent;
        proxyInvocations.add(new ProxyInvocation(
                pathAndQuery(exchange.getRequest().getURI()),
                String.valueOf(exchange.getRequest().getMethod()),
                authorizationPresent,
                cookiePresent,
                admitted));
        if (authorizationPresent || cookiePresent) {
            return reject(exchange, HttpStatus.BAD_REQUEST);
        }
        if (!readOnly) {
            return reject(exchange, HttpStatus.METHOD_NOT_ALLOWED);
        }

        ServerHttpRequest authenticatedBackendRequest = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(HttpHeaders.AUTHORIZATION);
                    headers.remove(HttpHeaders.COOKIE);
                    headers.set(HttpHeaders.AUTHORIZATION, AUTHORIZATION);
                })
                .build();
        ServerWebExchange authenticatedBackendExchange = exchange.mutate()
                .request(authenticatedBackendRequest)
                .build();
        return protectedBackend.handle(authenticatedBackendExchange);
    }

    private static Mono<Void> reject(
            ServerWebExchange exchange, HttpStatus status) {
        exchange.getResponse().setStatusCode(status);
        return exchange.getResponse().setComplete();
    }

    private static WebHandler securedHandler(
            RouterFunction<ServerResponse> routes, RuntimeSurface surface) {
        WebHandler routed = RouterFunctions.toWebHandler(routes);
        WebFilterChainProxy security = new WebFilterChainProxy(surface.security());
        return exchange -> security.filter(exchange, routed::handle);
    }

    private void probeLiveRuntime() {
        HttpResponse<byte[]> index = browserFacingGet("/app/index.html");
        HttpResponse<byte[]> bundle = browserFacingGet(previewScriptPath);
        HttpResponse<byte[]> style = browserFacingGet(previewStylePath);
        require(index.statusCode() == 200
                        && bundle.statusCode() == 200
                        && style.statusCode() == 200
                        && java.util.Arrays.equals(previewIndex, index.body())
                        && java.util.Arrays.equals(previewBundle, bundle.body())
                        && java.util.Arrays.equals(previewStyle, style.body()),
                "The live browser origin did not serve the actual visual-preview assets");
        assertProductionBundleStrictAndUnpatched();

        require(backendStatus("/api/groups", null) == 401,
                "The protected backend is anonymously accessible");
        require(backendStatus("/api/groups", AUTHORIZATION) == 200,
                "The protected backend rejected the labelled proxy credential");
        backendCredentialBoundaryVerified = true;

        HttpResponse<byte[]> proxied = browserFacingGet("/api/groups");
        require(proxied.statusCode() == 200
                        && proxied.headers().allValues(HttpHeaders.SET_COOKIE).isEmpty()
                        && proxied.headers().map().values().stream()
                                .flatMap(List::stream)
                                .noneMatch(value -> value.contains(TEST_BEARER))
                        && !new String(proxied.body(), StandardCharsets.UTF_8)
                                .contains(TEST_BEARER),
                "The credential-free browser-facing proxy did not return a clean backend response");
        require(browserFacingGet(INTERNAL_PROXY_PREFIX + "api/groups").statusCode() == 404,
                "An internal proxy path is externally reachable");
        ProxyInvocation probe = proxyInvocations.getLast();
        require("/api/groups".equals(probe.pathAndQuery())
                        && !probe.browserAuthorizationPresent()
                        && !probe.browserCookiePresent()
                        && probe.labelledBearerAdded(),
                "The runtime probe did not cross the credential-free proxy boundary");
        runtimeProxyProbeVerified = true;
    }

    private HttpResponse<byte[]> browserFacingGet(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder(runtimeOrigin.resolve(path))
                    .header(HttpHeaders.ACCEPT, "application/hal+json, application/json, */*")
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            return HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build()
                    .send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException failure) {
            throw new IllegalStateException("Browser-facing runtime probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Browser-facing runtime probe interrupted", failure);
        }
    }

    private int backendStatus(String path, String authorization) {
        return backendGet(path, authorization).status();
    }

    private BackendResponse backendGet(String path, String authorization) {
        EntityExchangeResult<byte[]> result = authorization == null
                ? protectedBackendClient.get()
                        .uri(path)
                        .header(HttpHeaders.ACCEPT, "application/hal+json, application/json")
                        .exchange()
                        .expectBody()
                        .returnResult()
                : protectedBackendClient.get()
                        .uri(path)
                        .header(HttpHeaders.AUTHORIZATION, authorization)
                        .header(HttpHeaders.ACCEPT, "application/hal+json, application/json")
                        .exchange()
                        .expectBody()
                        .returnResult();
        byte[] body = result.getResponseBody() == null
                ? new byte[0]
                : result.getResponseBody();
        require(result.getResponseHeaders().headerSet().stream()
                        .flatMap(entry -> entry.getValue().stream())
                        .noneMatch(value -> value.contains(TEST_BEARER))
                        && !new String(body, StandardCharsets.UTF_8).contains(TEST_BEARER),
                "The protected backend response exposed the labelled proxy credential");
        return new BackendResponse(result.getStatus().value(), body);
    }

    private Map<String, Object> apiJson(String path) {
        BackendResponse response = backendGet(path, AUTHORIZATION);
        require(response.status() == 200,
                "Protected backend GET " + path + " returned " + response.status());
        return jsonMap(response.body());
    }

    private void clickEntity(String label) {
        String quoted = jsonString(label);
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const label = %s;
                  const title = [...document.querySelectorAll('.entity-title--link')]
                    .find((node) => node.textContent.trim() === label);
                  const link = title?.closest('.entity-card--linked');
                  if (!link) return false;
                  link.click();
                  return true;
                })()
                """.formatted(quoted))), "Chrome could not activate entity " + label);
    }

    private void clickRepositoryTab(String label) {
        String quoted = jsonString(label);
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const label = %s;
                  const tab = [...document.querySelectorAll('.repository-tab')]
                    .find((node) => node.textContent.trim() === label);
                  if (!tab || tab.matches('.repository-tab--inert')) return false;
                  tab.click();
                  return true;
                })()
                """.formatted(quoted))), "Chrome could not activate repository tab " + label);
    }

    private void clickPullRequest(String pullRequestId) {
        String quoted = jsonString(pullRequestId);
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const id = %s;
                  const target = document.querySelector(
                    '.pull-request-entry[data-pull-request-id="' + id + '"]');
                  if (!target) return false;
                  target.click();
                  return true;
                })()
                """.formatted(quoted))),
                "Chrome could not activate pull request " + pullRequestId);
    }

    private void focusEntityAndEnter(String label) {
        String quoted = jsonString(label);
        recordFocusedAction(browser.evaluateMap("""
                (() => {
                  const label = %s;
                  const title = [...document.querySelectorAll('.entity-title--link')]
                    .find((node) => node.textContent.trim() === label);
                  const target = title?.closest('.entity-card--linked');
                  return focusEvidence(target, 'entity ' + label);
                  function focusEvidence(node, action) {
                    if (!node) return { action, active: false, focusVisible: false,
                      outlineStyle: 'none', outlineWidth: '0px', boxShadow: 'none' };
                    node.focus();
                    const style = getComputedStyle(node);
                    return { action, active: document.activeElement === node,
                      focusVisible: node.matches(':focus-visible'),
                      outlineStyle: style.outlineStyle,
                      outlineWidth: style.outlineWidth,
                      boxShadow: style.boxShadow };
                  }
                })()
                """.formatted(quoted)));
        browser.pressEnter();
    }

    private void focusRepositoryTabAndEnter(String label) {
        String quoted = jsonString(label);
        recordFocusedAction(browser.evaluateMap("""
                (() => {
                  const label = %s;
                  const target = [...document.querySelectorAll('.repository-tab')]
                    .find((node) => node.textContent.trim() === label
                      && !node.matches('.repository-tab--inert'));
                  if (!target) return { action: 'tab ' + label, active: false,
                    focusVisible: false, outlineStyle: 'none', outlineWidth: '0px',
                    boxShadow: 'none' };
                  target.focus();
                  const style = getComputedStyle(target);
                  return { action: 'tab ' + label,
                    active: document.activeElement === target,
                    focusVisible: target.matches(':focus-visible'),
                    outlineStyle: style.outlineStyle,
                    outlineWidth: style.outlineWidth,
                    boxShadow: style.boxShadow };
                })()
                """.formatted(quoted)));
        browser.pressEnter();
    }

    private void focusPullRequestAndEnter(String pullRequestId) {
        String quoted = jsonString(pullRequestId);
        recordFocusedAction(browser.evaluateMap("""
                (() => {
                  const id = %s;
                  const target = document.querySelector(
                    '.pull-request-entry[data-pull-request-id="' + id + '"]');
                  if (!target) return { action: 'pull request ' + id, active: false,
                    focusVisible: false, outlineStyle: 'none', outlineWidth: '0px',
                    boxShadow: 'none' };
                  target.focus();
                  const style = getComputedStyle(target);
                  return { action: 'pull request ' + id,
                    active: document.activeElement === target,
                    focusVisible: target.matches(':focus-visible'),
                    outlineStyle: style.outlineStyle,
                    outlineWidth: style.outlineWidth,
                    boxShadow: style.boxShadow };
                })()
                """.formatted(quoted)));
        browser.pressSpace();
    }

    private void recordFocusedAction(Map<String, Object> focus) {
        keyboardFocusEvidence.add(Map.copyOf(focus));
    }

    private void requireRepositoryContext(
            Map<String, Object> snapshot, String expectedSection) {
        requireEquals(CANONICAL_PATH, snapshot.get("canonicalPath"),
                expectedSection + " canonical path");
        requireEquals(expectedSection, snapshot.get("activeSection"),
                expectedSection + " active section");
        requireEquals(List.of("Code", "Commits", "Pull requests"),
                stringList(snapshot.get("tabLabels")),
                expectedSection + " repository navigation");
    }

    private boolean isSameOriginResource(String url) {
        URI resource = URI.create(url);
        return !Set.of("http", "https").contains(resource.getScheme())
                || Objects.equals(runtimeOrigin.getScheme(), resource.getScheme())
                        && Objects.equals(runtimeOrigin.getAuthority(), resource.getAuthority());
    }

    private ReqWeb003V8BrowserAssertions v8() {
        require(browser != null, "The V8 browser boundary is unavailable");
        if (v8Assertions == null) {
            v8Assertions = new ReqWeb003V8BrowserAssertions(
                    browser, packagedIndex, packagedBundle, packagedStyle);
        }
        return v8Assertions;
    }

    private List<Map<String, Object>> registeredIconAssets() {
        if (iconManifest == null) {
            iconManifest = servedJson("/app/assets/forge-icons-v3/icon-provenance.json");
        }
        return mapList(iconManifest.get("assets"));
    }

    private static Map<String, List<Integer>> registeredIntendedIconSizes(
            List<Map<String, Object>> assets) {
        Pattern intendedSize = Pattern.compile("\\b([1-9]\\d*)px\\b");
        Map<String, List<Integer>> sizesByIcon = new LinkedHashMap<>();
        for (Map<String, Object> asset : assets) {
            String id = String.valueOf(asset.get("semanticId"));
            require(!sizesByIcon.containsKey(id),
                    "The served icon registry repeats icon ID " + id);
            Set<Integer> sizes = new LinkedHashSet<>();
            if (asset.get("intendedUiRoles") instanceof List<?> roles) {
                for (Object role : roles) {
                    Matcher matcher = intendedSize.matcher(String.valueOf(role));
                    while (matcher.find()) {
                        sizes.add(Integer.parseInt(matcher.group(1)));
                    }
                }
            }
            sizesByIcon.put(id, List.copyOf(sizes));
        }
        return Map.copyOf(sizesByIcon);
    }

    private static String groupSnapshotExpression() {
        return """
                (() => {
                  const visible = (node) => {
                    if (!node) return false;
                    const style = getComputedStyle(node);
                    const box = node.getBoundingClientRect();
                    return style.display !== 'none' && style.visibility !== 'hidden'
                      && Number(style.opacity) > 0 && box.width > 0 && box.height > 0;
                  };
                  const listing = document.querySelector(
                    '.view-stack--group .catalog-section--repositories');
                  const create = document.querySelector(
                    '.view-stack--group > .catalog-section--create');
                  const disclosure = create?.querySelector(
                    'details.contextual-actions--create') ?? null;
                  const repository = [...document.querySelectorAll(
                    '.entity-card--repository.entity-card--linked')]
                    .find((node) => node.textContent.includes(
                      'engineering/platform/road-runner'));
                  const submit = disclosure?.querySelector('button[type="submit"]');
                  const planned = [...document.querySelectorAll('.capability-item')];
                  return {
                    repositoryVisible: visible(repository),
                    repositoryCards: document.querySelectorAll(
                      '.entity-card--repository.entity-card--linked').length,
                    repositoryHref: repository?.getAttribute('href') ?? '',
                    listingBeforeCreate: Boolean(listing && (!create
                      || (listing.compareDocumentPosition(create)
                        & Node.DOCUMENT_POSITION_FOLLOWING))),
                    createDisclosurePresent: Boolean(disclosure),
                    createDisclosureOpen: disclosure?.open === true,
                    createSummary: disclosure?.querySelector(':scope > summary')
                      ?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
                    createSubmitPriority: submit?.getAttribute(
                      'data-action-priority') ?? '',
                    visibleClosedCreateControls: disclosure?.open === true ? -1
                      : [...(disclosure?.querySelectorAll(
                        'input,button,select,textarea') ?? [])].filter(visible).length,
                    plannedItems: planned.length,
                    enabledPlannedControls: planned.flatMap((node) => [
                      ...node.querySelectorAll(
                        'a[href],button:not(:disabled),input:not(:disabled)')]).length
                  };
                })()
                """;
    }

    private static String repositorySnapshotExpression() {
        return """
                (() => {
                  const rect = (node) => node == null ? null : (() => {
                    const box = node.getBoundingClientRect();
                    return { top: box.top, right: box.right, bottom: box.bottom,
                      left: box.left, width: box.width, height: box.height };
                  })();
                  const visible = (node) => {
                    const box = rect(node);
                    if (!node || !box) return false;
                    const style = getComputedStyle(node);
                    return style.display !== 'none' && style.visibility !== 'hidden'
                      && Number(style.opacity) > 0 && box.width > 0 && box.height > 0;
                  };
                  const aboveFold = (node) => {
                    const box = rect(node);
                    return visible(node) && box.top >= 0 && box.bottom <= innerHeight;
                  };
                  const header = document.querySelector(
                    '.view-stack--repository > .repository-header');
                  const title = header?.querySelector('h1') ?? null;
                  const repositoryPage = document.querySelector(
                    '.view-stack--repository > .repository-page');
                  const nav = repositoryPage?.querySelector(
                    ':scope > nav[aria-label="Repository sections"]') ?? null;
                  const section = repositoryPage?.querySelector(
                    ':scope > .repository-section--code') ?? null;
                  const headerBox = rect(header);
                  const navBox = rect(nav);
                  const sectionBox = rect(section);
                  const titleSize = Number.parseFloat(
                    title ? getComputedStyle(title).fontSize : '0');
                  const bodySize = Number.parseFloat(getComputedStyle(document.body).fontSize);
                  const ref = section?.querySelector('.repository-ref') ?? null;
                  const latest = section?.querySelector('.latest-commit-summary') ?? null;
                  const fileRows = [...(section?.querySelectorAll(
                    '.file-browser-item') ?? [])];
                  const fileNames = fileRows.map((row) => row.querySelector(
                    '.file-browser-entry')?.textContent.trim() ?? '');
                  const firstRealFile = fileRows.find((row) => fileNames[
                    fileRows.indexOf(row)] !== '');
                  const fileList = section?.querySelector('.file-browser-list') ?? null;
                  const readme = section?.querySelector('.project-readme') ?? null;
                  const generic = [...document.querySelectorAll('h2,h3')]
                    .filter((node) => visible(node)
                      && node.textContent.trim() === 'Advertised navigation');
                  const uncontextual = [...document.querySelectorAll(
                    '[data-hal-relation]')]
                    .filter(visible)
                    .filter((node) => !node.closest(
                      '.repository-tab-nav,.repository-section,.breadcrumbs'));
                  const gap = headerBox && navBox ? navBox.top - headerBox.bottom : null;
                  return {
                    viewportWidth: innerWidth,
                    viewportHeight: innerHeight,
                    headerTitle: title?.textContent.trim() ?? '',
                    headerCompact: Boolean(headerBox
                      && headerBox.height / innerHeight <= 0.18
                      && titleSize / bodySize <= 2.5),
                    headerArtworkVisible: visible(header?.querySelector(
                      '.page-heading-artwork')),
                    tabLabels: [...document.querySelectorAll('.repository-tab')]
                      .map((node) => node.textContent.replace(/\\s+/g, ' ').trim()),
                    activeSection: document.querySelector('.repository-tab--active')
                      ?.textContent.trim() ?? '',
                    navDirectlyBelowHeader: Boolean(header && repositoryPage && nav
                      && header.nextElementSibling === repositoryPage
                      && repositoryPage.firstElementChild === nav
                      && gap >= 0 && gap <= innerHeight * 0.08
                      && navBox.bottom <= sectionBox.top),
                    refIdentity: ref?.getAttribute('data-repository-ref') ?? '',
                    refAboveFold: aboveFold(ref),
                    latestCommitId: latest?.getAttribute('data-latest-commit') ?? '',
                    latestAboveFold: aboveFold(latest),
                    fileNames,
                    realFileAboveFold: aboveFold(firstRealFile),
                    contextualToolbars: section?.querySelectorAll(
                      ':scope > .repository-context-toolbar').length ?? 0,
                    genericNavigationCards: generic.length,
                    uncontextualRelationControls: uncontextual.length,
                    readmeAfterFileList: Boolean(fileList && readme
                      && (fileList.compareDocumentPosition(readme)
                        & Node.DOCUMENT_POSITION_FOLLOWING)),
                    readmeSource: readme?.getAttribute('data-readme') ?? '',
                    readmeText: readme?.querySelector('.repository-readme-content')
                      ?.textContent ?? '',
                    repositoryText: repositoryPage?.innerText
                      .replace(/\\s+/g, ' ').trim() ?? ''
                  };
                })()
                """;
    }

    private static String repositoryJourneyExpression() {
        return """
                (() => ({
                  canonicalPath: document.querySelector('.repository-header h1')
                    ?.textContent.trim() ?? '',
                  activeSection: document.querySelector('.repository-tab--active')
                    ?.textContent.trim() ?? '',
                  tabLabels: [...document.querySelectorAll('.repository-tab')]
                    .map((node) => node.textContent.replace(/\\s+/g, ' ').trim()),
                  commitIds: [...document.querySelectorAll('.commit-object-id')]
                    .map((node) => node.textContent.trim()),
                  pullRequestIds: [...document.querySelectorAll(
                    '.pull-request-entry[data-pull-request-id]')]
                    .map((node) => node.getAttribute('data-pull-request-id')),
                  pullRequestDetail: document.querySelector('.pull-request-context')
                    ?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
                  pullRequestStatus: document.querySelector('.pull-request-status')
                    ?.textContent.replace(/\\s+/g, ' ').trim() ?? '',
                  fileNames: [...document.querySelectorAll('.file-browser-entry')]
                    .map((node) => node.textContent.trim())
                }))()
                """;
    }

    private static String narrowSnapshotExpression() {
        return """
                (() => {
                  const visible = (node) => {
                    if (!node) return false;
                    const style = getComputedStyle(node);
                    const box = node.getBoundingClientRect();
                    return style.display !== 'none' && style.visibility !== 'hidden'
                      && Number(style.opacity) > 0 && box.width > 0 && box.height > 0;
                  };
                  const controls = [...document.querySelectorAll(
                    'a[href],button:not(:disabled),input:not(:disabled),select:not(:disabled),'
                    + 'textarea:not(:disabled),summary,[tabindex]:not([tabindex="-1"])')]
                    .filter(visible);
                  const boxes = controls.map((element) => {
                    const box = element.getBoundingClientRect();
                    return { element, x: box.x, y: box.y, right: box.right,
                      bottom: box.bottom, width: box.width, height: box.height };
                  });
                  let overlaps = 0;
                  for (let left = 0; left < boxes.length; left += 1) {
                    for (let right = left + 1; right < boxes.length; right += 1) {
                      const a = boxes[left]; const b = boxes[right];
                      if (a.bottom <= 0 || a.y >= innerHeight
                        || b.bottom <= 0 || b.y >= innerHeight) continue;
                      const width = Math.max(0,
                        Math.min(a.right, b.right) - Math.max(a.x, b.x));
                      const height = Math.max(0,
                        Math.min(a.bottom, b.bottom) - Math.max(a.y, b.y));
                      if (width * height > 4) overlaps += 1;
                    }
                  }
                  const clipped = boxes.filter((box) =>
                    box.x < -0.5 || box.right > innerWidth + 0.5).length;
                  const planned = [...document.querySelectorAll('.capability-item')];
                  return {
                    viewportWidth: innerWidth,
                    canonicalPath: document.querySelector('.repository-header h1')
                      ?.textContent.trim() ?? '',
                    activeSection: document.querySelector('.repository-tab--active')
                      ?.textContent.trim() ?? '',
                    headerVisible: visible(document.querySelector('.repository-header')),
                    navigationVisible: visible(document.querySelector(
                      'nav[aria-label="Repository sections"]')),
                    toolbarVisible: visible(document.querySelector(
                      '.repository-section--code .repository-context-toolbar')),
                    contentVisible: visible(document.querySelector(
                      '.repository-section--code .file-browser-list')),
                    horizontalOverflow: document.documentElement.scrollWidth > innerWidth
                      || document.body.scrollWidth > innerWidth,
                    overlapCount: overlaps,
                    clippedControlCount: clipped,
                    plannedItems: planned.length,
                    plannedLabels: planned.map((node) => node.textContent
                      .replace(/\\s+/g, ' ').trim()),
                    enabledPlannedControls: planned.flatMap((node) => [
                      ...node.querySelectorAll(
                        'a[href],button:not(:disabled),input:not(:disabled)')]).length
                  };
                })()
                """;
    }

    private static NamespacePath path(String canonicalPath) {
        return new NamespacePath(List.copyOf(List.of(canonicalPath.split("/"))));
    }

    private VisualPreview loadVisualPreview() throws IOException {
        Path frontendRoot = repositoryRoot().resolve("graphical-web-frontend");
        Path outputRoot = frontendRoot.resolve("dist-visual-preview").normalize();
        Path indexFile = outputRoot.resolve("index.html");
        generateVisualPreview(frontendRoot);

        String index = Files.readString(indexFile, StandardCharsets.UTF_8);
        String script = extractPath(
                SCRIPT_PATH, index, "visual-preview hashed JavaScript bundle");
        String style = extractPath(
                STYLE_PATH, index, "visual-preview hashed stylesheet");
        Path scriptFile = previewFile(outputRoot, script);
        Path styleFile = previewFile(outputRoot, style);
        if (!Files.isRegularFile(scriptFile) || !Files.isRegularFile(styleFile)) {
            generateVisualPreview(frontendRoot);
            index = Files.readString(indexFile, StandardCharsets.UTF_8);
            script = extractPath(
                    SCRIPT_PATH, index, "visual-preview hashed JavaScript bundle");
            style = extractPath(
                    STYLE_PATH, index, "visual-preview hashed stylesheet");
            scriptFile = previewFile(outputRoot, script);
            styleFile = previewFile(outputRoot, style);
        }
        require(Files.isRegularFile(scriptFile) && Files.isRegularFile(styleFile),
                "The deterministic visual-preview build lacks its entry assets");

        Map<String, PreviewAsset> assets = new LinkedHashMap<>();
        List<Path> files;
        try (var walked = Files.walk(outputRoot)) {
            files = walked.filter(Files::isRegularFile).sorted().toList();
        }
        for (Path file : files) {
            String relative = outputRoot.relativize(file).toString().replace('\\', '/');
            assets.put("/app/" + relative, new PreviewAsset(
                    mediaType(relative), Files.readAllBytes(file)));
        }
        require(assets.containsKey("/app/index.html")
                        && assets.containsKey(script)
                        && assets.containsKey(style),
                "The visual-preview route inventory is incomplete");
        return new VisualPreview(
                outputRoot,
                Map.copyOf(assets),
                Files.readAllBytes(indexFile),
                Files.readAllBytes(scriptFile),
                Files.readAllBytes(styleFile),
                script,
                style);
    }

    private static void generateVisualPreview(Path frontendRoot) throws IOException {
        Path output = Files.createTempFile("req-web-003-visual-preview-", ".log");
        Process process = null;
        try {
            process = new ProcessBuilder("npm", "run", "build:visual-preview")
                    .directory(frontendRoot.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(output.toFile())
                    .start();
            if (!process.waitFor(2, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new IllegalStateException(
                        "The deterministic visual-preview build exceeded two minutes");
            }
            if (process.exitValue() != 0) {
                String log = Files.readString(output, StandardCharsets.UTF_8)
                        .replace(repositoryRoot().toString(), ".")
                        .replace(TEST_BEARER, "[redacted]");
                int start = Math.max(0, log.length() - 4_000);
                throw new IllegalStateException(
                        "The deterministic visual-preview build failed:\n" + log.substring(start));
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            if (process != null) {
                process.destroyForcibly();
            }
            throw new IllegalStateException(
                    "The deterministic visual-preview build was interrupted", failure);
        } finally {
            Files.deleteIfExists(output);
        }
    }

    private static Path repositoryRoot() {
        Path current = Path.of("").toAbsolutePath().normalize();
        while (current != null) {
            if (Files.isRegularFile(current.resolve("graphical-web-frontend/package.json"))) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException("Cannot locate the repository root for preview setup");
    }

    private static Path previewFile(Path outputRoot, String publicPath) {
        require(publicPath.startsWith("/app/"),
                "A visual-preview asset is outside the /app origin boundary");
        Path file = outputRoot.resolve(publicPath.substring(5)).normalize();
        require(file.startsWith(outputRoot),
                "A visual-preview asset escapes its generated output directory");
        return file;
    }

    private static MediaType mediaType(String path) {
        if (path.endsWith(".html")) return MediaType.TEXT_HTML;
        if (path.endsWith(".js")) return MediaType.valueOf("text/javascript");
        if (path.endsWith(".css")) return MediaType.valueOf("text/css");
        if (path.endsWith(".json")) return MediaType.APPLICATION_JSON;
        if (path.endsWith(".svg")) return MediaType.valueOf("image/svg+xml");
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private void assertProductionBundleStrictAndUnpatched() {
        String production = new String(packagedBundle, StandardCharsets.UTF_8);
        String productionIndex = new String(packagedIndex, StandardCharsets.UTF_8);
        require(production.contains("a non-blank bearer token is required")
                        && !production.contains(TEST_BEARER)
                        && !productionIndex.contains("preview-main")
                        && packagedBundleSha256.equals(sha256(packagedBundle))
                        && java.util.Arrays.equals(
                                packagedIndex, readClasspath("graphical-web/index.html"))
                        && java.util.Arrays.equals(
                                packagedBundle,
                                readClasspath("graphical-web"
                                        + productionScriptPath.substring(4))),
                "The normal packaged production frontend is not bearer-strict and unpatched");
    }

    private void assertCredentialFreeProxyCoverage(
            List<ReqWeb003CdpBrowser.BrowserRequest> requests, String description) {
        require(!requests.isEmpty(), "No " + description + " were observed");
        require(requests.stream().noneMatch(
                        ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "A " + description + " request carried browser Authorization");
        List<ProxyInvocation> proxied = browserProxyInvocations();
        require(!proxied.isEmpty()
                        && proxied.stream().allMatch(invocation ->
                                "GET".equals(invocation.method())
                                        && !invocation.browserAuthorizationPresent()
                                        && !invocation.browserCookiePresent()
                                        && invocation.labelledBearerAdded()),
                "The browser-facing preview proxy admitted credentials or non-read-only traffic");
        for (ReqWeb003CdpBrowser.BrowserRequest request : requests) {
            require(proxied.stream().anyMatch(invocation ->
                            invocation.pathAndQuery().equals(request.pathAndQuery())),
                    "A browser API request did not cross the server-side preview proxy: "
                            + request.pathAndQuery());
        }
    }

    private List<ProxyInvocation> browserProxyInvocations() {
        int start = Math.min(Math.max(browserProxyStartIndex, 0), proxyInvocations.size());
        return List.copyOf(proxyInvocations.subList(start, proxyInvocations.size()));
    }

    private static boolean isApiPath(String path) {
        return "/api".equals(path) || path.startsWith("/api/");
    }

    private static String pathAndQuery(URI uri) {
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
    }

    private static byte[] readClasspath(String path) {
        ClassPathResource resource = new ClassPathResource(path);
        try (InputStream input = resource.getInputStream()) {
            return input.readAllBytes();
        } catch (IOException failure) {
            throw new IllegalStateException(
                    "Packaged classpath resource is unavailable: " + path, failure);
        }
    }

    private static String extractPath(
            Pattern pattern, String index, String description) {
        Matcher matcher = pattern.matcher(index);
        require(matcher.find(), "Index lacks its " + description);
        String result = matcher.group(1);
        require(!matcher.find(), "Index has multiple " + description + " references");
        return result;
    }

    private static String jsonString(String value) {
        return jsonValue(value);
    }

    private static String jsonValue(Object value) {
        try {
            return JSON.writeValueAsString(value);
        } catch (Exception failure) {
            throw new IllegalStateException("Browser value could not be quoted", failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> jsonMap(byte[] value) {
        try {
            return JSON.readValue(value, Map.class);
        } catch (Exception failure) {
            throw new IllegalStateException("JSON response/resource is invalid", failure);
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
    private static List<Map<String, Object>> mapList(Object value) {
        if (!(value instanceof List<?>)) {
            throw new AssertionError("Expected a list of maps but observed " + value);
        }
        return (List<Map<String, Object>>) value;
    }

    private static List<String> stringList(Object value) {
        if (!(value instanceof List<?> list)) {
            throw new AssertionError("Expected a list but observed " + value);
        }
        return list.stream().map(String::valueOf).toList();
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

    private static void deleteRecursively(Path root) {
        if (root == null || !Files.exists(root)) return;
        try (var paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException failure) {
                    throw new IllegalStateException("Could not delete " + path, failure);
                }
            });
        } catch (IOException failure) {
            throw new IllegalStateException("Could not clean scenario root " + root, failure);
        }
    }

    private static Exception preserve(Exception original, Exception additional) {
        if (original == null) return additional;
        original.addSuppressed(additional);
        return original;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void requireEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }
}
