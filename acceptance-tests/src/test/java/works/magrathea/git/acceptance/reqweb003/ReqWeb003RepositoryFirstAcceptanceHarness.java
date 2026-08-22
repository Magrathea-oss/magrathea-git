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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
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
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ReactorHttpHandlerAdapter;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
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
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.code.review.repository.application.ListOpenPullRequestsPort;
import works.magrathea.git.code.review.repository.application.LoadPullRequestPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalReadPermissionPort;
import works.magrathea.git.code.review.repository.application.ResolvePrincipalViewPullRequestPort;
import works.magrathea.git.git.repository.application.RepositoryBrowsingUseCases;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Allowed;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Decision;
import works.magrathea.git.git.repository.application.RepositoryReadAuthorizationPort.Denied;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;
import works.magrathea.git.namespace.catalog.application.RepositoryAuthorizationOutcome;
import works.magrathea.git.namespace.catalog.application.RepositorySummaryAvailable;
import works.magrathea.git.namespace.catalog.application.RequestRepositorySummaryUseCase;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.domain.SubgroupScope;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.GroupPermissionGrantRow;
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
 * <p>The packaged SPA, the production LOCAL security chain, real REST handlers,
 * a real SQLite namespace catalog and pull-request store, and a real JGit bare
 * repository share one reactor-netty origin. The only substitution is the same
 * labelled process-memory bearer fixture already admitted by REQ-WEB-020. It is
 * inserted into an in-memory served copy of the current packaged bundle; no API
 * request or response is intercepted, stubbed, or fabricated.</p>
 *
 * <p>Persistence classification: namespace and pull-request data are current-
 * state SQLite repositories; Git objects and refs belong to hosted JGit storage.
 * This harness does not introduce an event store, projection, or production
 * in-memory state.</p>
 */
final class ReqWeb003RepositoryFirstAcceptanceHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String BASELINE_ID = "BL-REQWEB-FORGE-UX-STRUCTURE-v1";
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
    private static final String TEST_BEARER = "TEST_ONLY_REQ_WEB_003_MEMORY_BEARER";
    private static final String AUTHORIZATION = "Bearer " + TEST_BEARER;
    private static final String TOKEN_MARKER = "var e=null;function t(){return e}";
    private static final String TOKEN_REPLACEMENT =
            "var e=\"" + TEST_BEARER + "\";function t(){return e}";
    private static final Pattern SCRIPT_PATH = Pattern.compile(
            "src=\"(/app/assets/[^\"]+\\.js)\"");
    private static final Pattern STYLE_PATH = Pattern.compile(
            "href=\"(/app/assets/[^\"]+\\.css)\"");

    private final AtomicReference<WebHandler> liveHandler = new AtomicReference<>();
    private final List<Map<String, Object>> keyboardFocusEvidence = new ArrayList<>();

    private Path scenarioRoot;
    private Path hostedRoot;
    private SqliteNamespaceCatalogAdapter catalogStore;
    private GroupCatalogService catalog;
    private LocalBareHostedRepositoryProvisioningAdapter provisioning;
    private LocalBareHostedRepositoryReadAdapter hostedReads;
    private SqlitePullRequestRepositoryAdapter pullRequestStore;
    private DisposableServer server;
    private HttpWebHandlerAdapter socketAdapter;
    private URI runtimeOrigin;
    private ReqWeb003CdpBrowser browser;
    private byte[] packagedIndex;
    private byte[] packagedBundle;
    private byte[] packagedStyle;
    private String scriptPath;
    private String stylePath;
    private GroupId platformGroupId;
    private UUID repositoryId;
    private String mainCommitId;
    private String featureCommitId;
    private Map<String, Object> groupSnapshot;
    private Map<String, Object> desktopRepositorySnapshot;
    private Map<String, Object> treeTruth;
    private Map<String, Object> commitsTruth;
    private Map<String, Object> readmeTruth;
    private Map<String, Object> codeJourneySnapshot;
    private Map<String, Object> commitsJourneySnapshot;
    private Map<String, Object> pullRequestsJourneySnapshot;
    private Map<String, Object> pullRequestDetailJourneySnapshot;
    private Map<String, Object> narrowSnapshot;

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
                        request.pathAndQuery().endsWith("/tree")),
                "Chrome did not request the real repository tree route");
        require(repositoryRequests.stream().anyMatch(request ->
                        request.pathAndQuery().endsWith("/commits")),
                "Chrome did not request the real repository commits route");
        require(repositoryRequests.stream().anyMatch(request ->
                        request.pathAndQuery().contains("/file?")
                                && request.pathAndQuery().contains("path=README.md")),
                "Chrome did not request the real README file route");
        require(repositoryRequests.stream().allMatch(
                        ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "A protected repository browser request omitted its bearer credential");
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
        String index = new String(packagedIndex, StandardCharsets.UTF_8);
        scriptPath = extractPath(SCRIPT_PATH, index, "hashed JavaScript bundle");
        stylePath = extractPath(STYLE_PATH, index, "hashed stylesheet");
        packagedBundle = readClasspath("graphical-web" + scriptPath.substring(4));
        packagedStyle = readClasspath("graphical-web" + stylePath.substring(4));
        String bundle = new String(packagedBundle, StandardCharsets.UTF_8);
        require(countOccurrences(bundle, TOKEN_MARKER) == 1,
                "The packaged bundle lacks exactly one module-local bearer marker");
        String testServedBundle = bundle.replace(TOKEN_MARKER, TOKEN_REPLACEMENT);

        ReactiveAuthenticationManager fixtureAuthentication = authentication -> {
            if (!TEST_BEARER.equals(authentication.getCredentials())) {
                return Mono.error(new BadCredentialsException(
                        "Labelled REQ-WEB-003 bearer did not match"));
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
        RequestRepositorySummaryUseCase summaries =
                new RequestRepositorySummaryUseCase(catalogStore);
        RepositoryReadAuthorizationPort readAuthorization =
                (principalId, canonicalRoute) -> summaries.request(
                        principalId, path(canonicalRoute))
                        .map(result -> {
                            if (result instanceof RepositorySummaryAvailable available
                                    && available.authorizationDecision().outcome()
                                    == RepositoryAuthorizationOutcome.ALLOWED) {
                                return (Decision) new Allowed(
                                        available.summary().repositoryId());
                            }
                            return (Decision) new Denied();
                        })
                        .switchIfEmpty(Mono.fromSupplier(Denied::new));
        RepositoryBrowsingUseCases browsing = new RepositoryBrowsingUseCases(
                readAuthorization,
                hostedReads,
                new RepositoryBrowsingUseCases.Limits(32, 16, 16_384));
        NamespaceCatalogRestHandler catalogHandler =
                new NamespaceCatalogRestHandler(runtimeOrigin, catalog);
        RepositoryBrowsingRestHandler repositoryHandler =
                new RepositoryBrowsingRestHandler(runtimeOrigin, catalog, browsing);
        PullRequestRestHandler pullRequestHandler = new PullRequestRestHandler(
                runtimeOrigin,
                catalog,
                (ListOpenPullRequestsPort) pullRequestStore,
                (LoadPullRequestPort) pullRequestStore,
                (ResolvePrincipalReadPermissionPort) pullRequestStore,
                (ResolvePrincipalViewPullRequestPort) pullRequestStore);
        RouterFunction<ServerResponse> testBundleRoute = RouterFunctions.route()
                .GET(scriptPath, request -> ServerResponse.ok()
                        .contentType(MediaType.valueOf("text/javascript"))
                        .bodyValue(testServedBundle))
                .build();
        RouterFunction<ServerResponse> allRoutes = testBundleRoute
                .and(surface.routes())
                .and(catalogHandler.routes())
                .and(repositoryHandler.routes())
                .and(pullRequestHandler.routes());
        liveHandler.set(securedHandler(allRoutes, surface));
        probeLiveRuntime(testServedBundle);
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
        catalogStore.saveCurrentGroupPermissionGrant(new GroupPermissionGrantRow(
                        PRINCIPAL, group, RepositoryPermission.REPOSITORY_READ))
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
            ObjectId sourceBlob = inserter.insert(
                    Constants.OBJ_BLOB,
                    "package road.runner;\n\npublic final class Main { }\n"
                            .getBytes(StandardCharsets.UTF_8));
            TreeFormatter root = new TreeFormatter();
            root.append(README_PATH, FileMode.REGULAR_FILE, readmeBlob);
            root.append("src", FileMode.TREE, insertSourceTree(inserter, sourceBlob));
            ObjectId treeId = inserter.insert(root);
            PersonIdent identity = new PersonIdent(
                    "Magrathea Collaborator",
                    "alice@magrathea.test",
                    Instant.ofEpochSecond(60),
                    ZoneOffset.UTC);
            CommitBuilder main = new CommitBuilder();
            main.setTreeId(treeId);
            main.setAuthor(identity);
            main.setCommitter(identity);
            main.setMessage("Seed repository-first project");
            ObjectId mainId = inserter.insert(main);

            CommitBuilder feature = new CommitBuilder();
            feature.setTreeId(treeId);
            feature.setParentId(mainId);
            PersonIdent featureIdentity = new PersonIdent(
                    "Magrathea Collaborator",
                    "alice@magrathea.test",
                    Instant.ofEpochSecond(120),
                    ZoneOffset.UTC);
            feature.setAuthor(featureIdentity);
            feature.setCommitter(featureIdentity);
            feature.setMessage("Preserve repository context");
            ObjectId featureId = inserter.insert(feature);
            inserter.flush();
            updateRef(repository, MAIN_REF, mainId);
            updateRef(repository, FEATURE_REF, featureId);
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

    private static WebHandler securedHandler(
            RouterFunction<ServerResponse> routes, RuntimeSurface surface) {
        WebHandler routed = RouterFunctions.toWebHandler(routes);
        WebFilterChainProxy security = new WebFilterChainProxy(surface.security());
        return exchange -> security.filter(exchange, routed::handle);
    }

    private void probeLiveRuntime(String testServedBundle) {
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).build();
        try {
            HttpResponse<byte[]> index = http.send(
                    HttpRequest.newBuilder(runtimeOrigin.resolve("/app/index.html"))
                            .GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            require(index.statusCode() == 200
                            && java.util.Arrays.equals(packagedIndex, index.body()),
                    "The live runtime did not serve the current packaged index");
            HttpResponse<String> bundle = http.send(
                    HttpRequest.newBuilder(runtimeOrigin.resolve(scriptPath)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            require(bundle.statusCode() == 200
                            && testServedBundle.equals(bundle.body())
                            && sha256(packagedBundle).equals(sha256(
                                    bundle.body().replace(TOKEN_REPLACEMENT, TOKEN_MARKER)
                                            .getBytes(StandardCharsets.UTF_8))),
                    "The labelled test bundle did not derive solely from the packaged bundle");
            require(liveStatus("/api/groups", null) == 401,
                    "The real API is anonymously accessible");
            require(liveStatus("/api/groups", AUTHORIZATION) == 200,
                    "The real API rejected the labelled test bearer");
        } catch (IOException failure) {
            throw new IllegalStateException("The REQ-WEB-003 live runtime probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "The REQ-WEB-003 live runtime probe was interrupted", failure);
        }
    }

    private int liveStatus(String path, String authorization) {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(runtimeOrigin.resolve(path));
            if (authorization != null) {
                request.header(HttpHeaders.AUTHORIZATION, authorization);
            }
            return HttpClient.newHttpClient().send(
                    request.GET().build(), HttpResponse.BodyHandlers.discarding())
                    .statusCode();
        } catch (IOException failure) {
            throw new IllegalStateException("Live status probe failed", failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Live status probe interrupted", failure);
        }
    }

    private Map<String, Object> apiJson(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder(runtimeOrigin.resolve(path))
                    .header(HttpHeaders.AUTHORIZATION, AUTHORIZATION)
                    .header(HttpHeaders.ACCEPT, "application/hal+json, application/json")
                    .timeout(Duration.ofSeconds(10))
                    .GET().build();
            HttpResponse<byte[]> response = HttpClient.newHttpClient().send(
                    request, HttpResponse.BodyHandlers.ofByteArray());
            require(response.statusCode() == 200,
                    "Real API GET " + path + " returned " + response.statusCode()
                            + " body=" + new String(response.body(), StandardCharsets.UTF_8));
            return jsonMap(response.body());
        } catch (IOException failure) {
            throw new IllegalStateException("Real API probe failed for " + path, failure);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Real API probe interrupted for " + path, failure);
        }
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
        require(matcher.find(), "Packaged index lacks its " + description);
        String result = matcher.group(1);
        require(!matcher.find(), "Packaged index has multiple " + description + " references");
        return result;
    }

    private static int countOccurrences(String value, String marker) {
        int count = 0;
        for (int index = value.indexOf(marker);
                index >= 0;
                index = value.indexOf(marker, index + marker.length())) {
            count++;
        }
        return count;
    }

    private static String jsonString(String value) {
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
