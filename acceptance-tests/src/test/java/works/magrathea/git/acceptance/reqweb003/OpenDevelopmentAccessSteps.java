package works.magrathea.git.acceptance.reqweb003;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.Security;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.apache.sshd.common.config.keys.AuthorizedKeyEntry;
import org.apache.sshd.common.config.keys.PublicKeyEntryResolver;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.bootstrap.ProductionSshGitServer;
import works.magrathea.git.bootstrap.SshGitProvisionCommand;
import works.magrathea.git.namespace.catalog.repository.application.PendingOnlineVanillaRepositoryReconciliationPort;
import works.magrathea.git.identity.access.application.InitializeLocalAdministratorCommand;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.OfflineLocalAdministratorInitializationSession;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;

/** Story BDD over production composition, SQLite, packaged assets, Chrome and OpenSSH. */
public final class OpenDevelopmentAccessSteps {
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final Duration SCHEMA_INIT_TIMEOUT = Duration.ofSeconds(30);
    private final Map<String, Object> properties = new HashMap<>();
    private Path directory;
    private Path data;
    private UUID administrator;
    private int httpPort;
    private int sshPort;
    private URI origin;
    private ConfigurableApplicationContext context;
    private ReqWeb003CdpBrowser browser;
    private RuntimeException startupFailure;
    private String subgroupId;
    private String repositoryId;
    private String expectedFailure;
    private String trustedHostFingerprint;
    private List<String> sshStartupMessages;

    @Given("an initialized single-operator installation explicitly enables and acknowledges open web access")
    public void openInstallation() throws Exception {
        initialize();
        prepareSsh();
        context = application().run();
        require(get("/api/groups").statusCode() == 200, "Anonymous catalog is unavailable");
    }

    private static final String LOCAL_FORM = "document.querySelector('form[aria-label=\"Sign in\"]')";
    private static final String LOCAL_EXCHANGE = "/_internal/local-credential-exchange";
    private static final String LOCAL_USERNAME = "development.admin";
    private static final String FIXTURE_SECRET = "test-only-open-access-secret";
    private static final String LOCAL_README = "# <b>Native Git after LOCAL sign-in</b>\n";
    private String localCommit;
    private String localCommitUrl;
    private ReqWeb003CdpBrowser.ObservationCheckpoint localAuthenticationAttempt;

    @Given("the packaged LOCAL runtime uses an initialized administrator and its accepted SSH key")
    public void localBrowserInstallation() throws Exception {
        initialize();
        prepareSsh();
        properties.put("magrathea.open-access.enabled", "false");
        properties.put("magrathea.open-access.single-operator-acknowledged", "false");
        properties.put("magrathea.local-authentication.enabled", "true");
        context = application().run();
        var discovery = get("/api");
        JsonNode links = new ObjectMapper().readTree(discovery.body()).path("_links");
        require(discovery.statusCode() == 200 && links.size() == 2
                        && links.path("urn:magrathea-git:rel:local-credential-exchange").path("href").asText()
                                .equals(origin + LOCAL_EXCHANGE),
                "Anonymous LOCAL discovery must expose only self and the credential exchange");
        require(get("/api/groups").statusCode() == 401, "The LOCAL catalog must require Authentication");
    }

    private CatalogMutationReauthorizationJourney mutationReauthorization;
    private List<List<String>> catalogAfterRevocation;

    @Given("the LOCAL administrator holds the current creation grant for a readable repository collection")
    public void prepareCatalogMutationReauthorization() throws Exception {
        localBrowserInstallation();
        mutationReauthorization = new CatalogMutationReauthorizationJourney(this, origin, data, administrator,
                context.getBean(works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter.class));
        mutationReauthorization.prepare(LOCAL_EXCHANGE, LOCAL_USERNAME, FIXTURE_SECRET);
    }

    @Given("an authenticated client retains the advertised repository creation link")
    public void retainRepositoryCreationLink() throws Exception { mutationReauthorization.retainLink(); }

    @Then("following that link without a bearer requires fresh authentication")
    public void requireCurrentRepositoryCreationAuthentication() throws Exception { mutationReauthorization.requireAuthentication(); }

    @When("the administrator loses the creation grant for that stable group")
    public void revokeAdvertisedCreationGrant() throws Exception {
        mutationReauthorization.changeGrant(false);
        catalogAfterRevocation = mixedCatalogState();
    }

    @Then("following the retained link with the valid LOCAL bearer is denied")
    public void denyRetainedRepositoryCreationLink() throws Exception { mutationReauthorization.denyRetainedLink(); }

    @Then("a client that skipped discovery receives the same safe denial")
    public void denyDirectRepositoryCreation() throws Exception { mutationReauthorization.denyDirectRequest(); }

    @Then("fresh collection and repository responses remain readable and omit the stale creation link")
    public void hideWithdrawnCreationLink() throws Exception { mutationReauthorization.checkFreshRepresentations(); }

    @Then("the rejected requests leave the catalog and native Git state unchanged")
    public void checkDeniedRepositoryCreationState() throws Exception {
        require(catalogAfterRevocation.equals(mixedCatalogState()), "The denied requests wrote catalog or WAL state");
        mutationReauthorization.checkNativeGitState();
    }

    @When("the creation grant is restored for the same immutable principal and group")
    public void restoreAdvertisedCreationGrant() throws Exception { mutationReauthorization.changeGrant(true); }

    @Then("the retained command can create exactly one ready bare Git repository")
    public void applyRetainedRepositoryCreation() throws Exception { mutationReauthorization.verifyRestoredCommand(); }

    @When("a clean browser opens the LOCAL shell")
    public void openLocalBrowser() {
        browser = ReqWeb003CdpBrowser.launch();
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/");
    }

    @Then("the advertised sign-in form protects the catalog")
    public void verifyLocalSignIn() {
        browser.waitForExpression("!!" + LOCAL_FORM, "the LOCAL credential exchange form");
        require(Boolean.TRUE.equals(browser.evaluate("(() => { const form = " + LOCAL_FORM + ";"
                        + " return form.elements.secret.type === 'password' && !!form.elements.username.labels.length"
                        + " && !!form.elements.secret.labels.length && document.documentElement.scrollWidth <= innerWidth"
                        + " && !document.querySelector('form[aria-label=\"Create root group\"], .open-access-status') })()")),
                "The sign-in form must have labeled inputs and cover the protected catalog at a mobile viewport");
        require(browser.requests().stream().noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "The clean browser started with a credential");
    }

    @When("the operator submits invalid LOCAL credentials")
    public void submitInvalidLocalCredentials() {
        localAuthenticationAttempt = browser.markObservations();
        submitLocalCredentials("incorrect-password");
    }

    @Then("the browser reports a generic denial and clears the password field")
    public void verifyLocalDenial() {
        browser.waitForText("The username or password was incorrect.");
        require(Boolean.TRUE.equals(browser.evaluate(LOCAL_FORM + ".elements.secret.value === ''"
                        + " && !document.querySelector('form[aria-label=\"Create root group\"]')")),
                "A failed sign-in must clear the password and keep the catalog protected");
        require(browser.observationsSince(localAuthenticationAttempt).responses().stream().anyMatch(response ->
                        response.pathAndQuery().equals(LOCAL_EXCHANGE) && response.status() == 401),
                "The visible denial must correspond to the real credential exchange");
    }

    @When("the operator signs in with the installed LOCAL credentials")
    public void signInToLocalCatalog() {
        submitLocalCredentials(FIXTURE_SECRET);
        browser.waitForExpression("!!document.querySelector('form[aria-label=\"Create root group\"]')",
                "the authenticated catalog");
        browser.setViewport(1440, 900, false);
    }

    private void submitLocalCredentials(String secret) {
        browser.evaluate(LOCAL_FORM + ".elements.username.value='" + LOCAL_USERNAME + "'");
        browser.evaluate(LOCAL_FORM + ".elements.secret.value='" + secret + "'");
        browser.keyboardActivate(LOCAL_FORM + ".querySelector('button[type=submit]')", "Submit LOCAL credentials");
    }

    @When("native Git pushes a commit through the signed-in repository's advertised SSH address")
    public void signInAndPushNativeCommit() throws Exception {
        creatorGrants();
        browser.waitForExpression("!!document.querySelector('.repository-clone summary')", "the signed-in Code menu");
        browser.physicalClick("document.querySelector('.repository-clone summary')", "Open Code");
        browser.waitForExpression("!!document.querySelector('.clone-url')", "the signed-in clone URL");
        String url = String.valueOf(browser.evaluate("document.querySelector('.clone-url').value"));
        require(url.equals("ssh://git@127.0.0.1:" + sshPort + "/~/development/testing/sandbox.git"),
                "Code must show the configured and authorized SSH address");
        Path checkout = directory.resolve("local-signed-in-clone");
        run(List.of("git", "clone", url, checkout.toString()), gitEnvironment());
        Files.writeString(checkout.resolve("README.md"), LOCAL_README);
        runAt(List.of("git", "add", "README.md"), gitEnvironment(), checkout);
        runAt(List.of("git", "commit", "-m", "Publish from native Git"), gitEnvironment(), checkout);
        localCommit = runAt(List.of("git", "rev-parse", "HEAD"), gitEnvironment(), checkout).strip();
        runAt(List.of("git", "push", "origin", "HEAD:refs/heads/main"), gitEnvironment(), checkout);
    }

    @Then("the signed-in browser shows the exact Git commit without storing browser credentials")
    public void verifyLocalCommit() {
        String historyRow = "[data-history-commit=\"" + localCommit + "\"] .commit-object-link";
        browser.physicalClick("document.querySelector('[data-widget-id=\"commits-navigation\"]')", "Open Commits");
        browser.waitForExpression("!!document.querySelector('" + historyRow + "')", "the exact history row");
        browser.evaluate("location.hash = '#/repositories/" + repositoryId + "/code'");
        browser.waitForExpression("!!document.querySelector('.repository-readme-content')", "the pushed README");
        require(LOCAL_README.equals(browser.evaluate("document.querySelector('.repository-readme-content').textContent"))
                        && Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-readme-content b')")),
                "Code must keep the native Git bytes as plain text");
        browser.physicalClick("document.querySelector('[data-widget-id=\"commits-navigation\"]')", "Open Commits");
        browser.waitForExpression("!!document.querySelector('" + historyRow + "')", "the refreshed exact history row");
        browser.physicalClick("document.querySelector('" + historyRow + "')", "Open the exact commit");
        verifyLocalCommitPage();
        localCommitUrl = String.valueOf(browser.evaluate("location.href"));
        verifyLocalBrowserCredentials();
    }

    private void verifyLocalCommitPage() {
        browser.waitForText("Commit " + localCommit);
        require(Boolean.TRUE.equals(browser.evaluate("location.hash.endsWith('/commits/" + localCommit + "')")),
                "The protected page must retain the exact Git commit selector");
    }

    private void verifyLocalBrowserCredentials() {
        require(Boolean.TRUE.equals(browser.evaluate("localStorage.length === 0 && sessionStorage.length === 0"
                        + " && document.cookie === '' && !('__MAGRATHEA_TEST_BEARER__' in window)")),
                "The signed-in browser must keep the bearer only in process memory");
        require(browser.requests().stream().anyMatch(request ->
                        request.pathAndQuery().equals("/api/groups") && request.authorizationPresent()),
                "The live catalog did not use the bearer issued by the credential exchange");
        require(browser.requests().stream().filter(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent)
                        .allMatch(request -> request.url().startsWith(origin + "/api/")),
                "A request shared the bearer beyond the same-origin protected API");
    }

    @When("the runtime restarts and the operator reloads the exact commit page")
    public void reloadLocalCommit() {
        context.close();
        context = application().run();
        browser.reload();
    }

    @Then("the next LOCAL sign-in restores the same protected Git commit")
    public void restoreLocalCommit() {
        verifyProtectedLocalPage();
        submitLocalCredentials(FIXTURE_SECRET);
        verifyLocalCommitPage();
        require(localCommitUrl.equals(browser.evaluate("location.href")), "Sign-in changed the protected deep link");
        verifyLocalBrowserCredentials();
    }

    @Then("signing out protects the same page again")
    public void signOutOfLocalCatalog() {
        browser.evaluate("document.querySelector('[data-local-sign-out]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        verifyProtectedLocalPage();
    }

    private void verifyProtectedLocalPage() {
        browser.waitForExpression("!!" + LOCAL_FORM, "the protected page sign-in form");
        require(localCommitUrl.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.commit-detail-heading')"
                                + " && localStorage.length === 0 && sessionStorage.length === 0 && document.cookie === ''")),
                "The clean document must retain the URL and hide the protected commit before sign-in");
    }

    @Given("an open development installation refreshes recently read language reports in the background")
    public void openInstallationWithLanguageRefresh() throws Exception {
        properties.put("magrathea.repository-analytics.refresh-delay", "PT0.25S");
        openInstallation();
    }

    @Given("the operator has the local startup log of an open development installation with a stale copy of its host public key")
    public void recordSshStartup() throws Exception {
        initialize();
        prepareSsh();
        var publicCopy = data.resolve("host-key.pub");
        var fingerprint = runAt(List.of("ssh-keygen", "-E", "sha256", "-lf", publicCopy.toString()),
                Map.of("LC_ALL", "C"), directory);
        trustedHostFingerprint = fingerprint.strip().split("\\s+")[1];
        require(trustedHostFingerprint.matches("SHA256:[A-Za-z0-9+/]{43}"),
                "The provisioned host key must have a native OpenSSH SHA256 fingerprint");
        Files.writeString(publicCopy, Files.readString(directory.resolve("client-key.pub")));
        var logger = (Logger) LoggerFactory.getLogger(ProductionSshGitServer.class);
        var records = new ListAppender<ILoggingEvent>();
        records.start();
        var app = application();
        app.addInitializers(ignored -> logger.addAppender(records));
        try {
            context = app.run();
            sshStartupMessages = records.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
        } finally {
            logger.detachAppender(records);
            records.stop();
        }
        require(get("/api/groups").statusCode() == 200, "Anonymous catalog is unavailable");
    }

    @Then("the startup log identifies the actual loaded host key at the advertised SSH endpoint")
    public void requireLoggedSshHostIdentity() throws Exception {
        var body = get("/api/repositories/" + repositoryId).body();
        var detail = tools.jackson.databind.json.JsonMapper.builder().build().readTree(body);
        var url = URI.create(detail.path("_links").path("urn:magrathea-git:rel:clone-ssh").path("href").asText());
        require(url.getHost().equals("127.0.0.1") && url.getPort() == sshPort, "Expected the running listener's advertised endpoint");
        require(sshStartupMessages.stream().filter(message -> message.contains("SSH Git host key")).toList().equals(
                        List.of("SSH Git host key for " + url.getHost() + " on port " + url.getPort()
                                + " (ssh-ed25519): " + trustedHostFingerprint)),
                "The startup log must identify the loaded public host key independently of its stale public copy");
        require(!body.contains(trustedHostFingerprint), "The trusted reference must stay in the installation startup log");
    }

    @Then("at 320 and 390 CSS pixels wide Code opens by pointer from its initial visible position and the toolbar label fits")
    public void openVisibleMobileCode() {
        for (int width : List.of(320, 390)) {
            checkMobileCodeAt(width);
        }
    }

    private void checkMobileCodeAt(int width) {
        String summary = "document.querySelector('.repository-clone summary')";
        String panel = "document.querySelector('#repository-clone-panel')";
        browser.setViewport(width, 844, true);
        browser.waitForExpression("!!" + summary, "Code advertises SSH on mobile");
        var bounds = browser.evaluateMap("""
                (() => {
                  const control = document.querySelector('.repository-clone summary');
                  const strip = document.querySelector('.planned-toolbar-scroll');
                  const label = document.querySelector('.planned-overflow-label');
                  const range = new Range();
                  range.selectNodeContents(label);
                  const text = range.getBoundingClientRect();
                  const labelFrame = label.getBoundingClientRect();
                  const box = control.getBoundingClientRect();
                  const viewport = document.documentElement.clientWidth;
                  const clip = control.closest('.planned-toolbar-scroll')?.getBoundingClientRect();
                  return {
                    left: box.left, right: box.right, width: box.width, height: box.height,
                    viewport, pageWidth: document.documentElement.scrollWidth, scrollLeft: strip.scrollLeft,
                    fullyVisible: box.width >= 44 && box.height >= 44
                      && box.left >= (clip?.left ?? 0) && box.right <= (clip?.right ?? viewport),
                    labelFits: text.width > 0 && text.right <= labelFrame.right && text.bottom <= labelFrame.bottom
                  };
                })()
                """);
        require(Boolean.TRUE.equals(bounds.get("fullyVisible"))
                        && Boolean.TRUE.equals(bounds.get("labelFits"))
                        && ((Number) bounds.get("viewport")).intValue() == width
                        && bounds.get("viewport").equals(bounds.get("pageWidth"))
                        && ((Number) bounds.get("scrollLeft")).doubleValue() == 0,
                "Mobile Code and the strip label must fit before any horizontal scrolling: " + bounds);
        browser.physicalClick(summary, "Open the visible mobile Code control");
        browser.waitForExpression("!" + panel + "?.hidden && !!" + panel + "?.querySelector('.clone-url').value",
                "The pointer opens the SSH clone options");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('.planned-toolbar-scroll').scrollLeft === 0")),
                "Opening mobile Code must leave the toolbar at its initial scroll position");
        browser.pressKey("Escape", "Escape", 27);
        browser.waitForExpression(panel + "?.hidden", "Escape closes the pointer-opened clone options");
    }

    @Then("opening Code by keyboard shows the startup fingerprint instructions on desktop and mobile")
    public void checkHostVerificationGuidance() {
        String panel = "document.querySelector('#repository-clone-panel')";
        String summary = "document.querySelector('.repository-clone summary')";
        for (int width : List.of(1440, 390)) {
            browser.setViewport(width, width == 390 ? 844 : 900, width == 390);
            browser.waitForExpression("!!" + summary, "Code advertises SSH");
            browser.keyboardActivate(summary, "Open Code with SSH verification guidance");
            browser.waitForExpression("!" + panel + "?.hidden && " + panel + "?.innerText.includes('SSH Git host key')"
                            + " && " + panel + "?.innerText.includes('SHA256')"
                            + " && " + panel + "?.innerText.includes('startup log')"
                            + " && " + panel + "?.innerText.includes('Continue only when the fingerprints match')",
                    "Code explains how to verify the SSH server against the local startup log");
            require(Boolean.TRUE.equals(browser.evaluate("""
                    (() => {
                      const panel = document.querySelector('#repository-clone-panel');
                      const guidance = [...panel.querySelectorAll('p')]
                        .find(paragraph => paragraph.textContent.includes('SSH Git host key'));
                      const bounds = guidance.getBoundingClientRect();
                      const visible = panel.getBoundingClientRect();
                      return bounds.top >= Math.max(visible.top, 0)
                        && bounds.bottom <= Math.min(visible.bottom, innerHeight);
                    })()
                    """)), "Host verification instructions must be visible when Code opens at " + width + " CSS pixels");
            require(Boolean.TRUE.equals(browser.evaluate("!document.body.innerText.includes('" + trustedHostFingerprint + "')"
                            + " && document.documentElement.scrollWidth <= innerWidth")),
                    "The clone view must keep the trust reference local and fit the viewport");
            browser.pressKey("Escape", "Escape", 27);
            browser.waitForExpression(panel + "?.hidden && document.activeElement === " + summary,
                    "Escape closes the verification guidance and returns focus to Code");
        }
    }

    @Then("a strict native Git client clones with the verified host key")
    public void cloneWithVerifiedHostKey() throws Exception { cloneRepository(); }

    private void initialize() throws Exception {
        directory = Files.createTempDirectory("magrathea-open-access-");
        data = Files.createDirectory(directory.resolve("data"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        try (var session = OfflineLocalAdministratorInitializationSession.open(data)) {
            var result = session.useCase().initialize(new InitializeLocalAdministratorCommand(
                    LOCAL_USERNAME, FIXTURE_SECRET.toCharArray())).block(TIMEOUT);
            administrator = result.principalId();
        }
        new InstallationSigningKeyStore(data).material();
        httpPort = freePort();
        sshPort = freePort();
        origin = URI.create("http://127.0.0.1:" + httpPort);
        properties.put("server.address", "127.0.0.1");
        properties.put("server.port", httpPort);
        properties.put("spring.main.banner-mode", "off");
        properties.put("magrathea.open-access.enabled", "true");
        properties.put("magrathea.open-access.single-operator-acknowledged", "true");
        properties.put("magrathea.local-authentication.enabled", "false");
        properties.put("magrathea.local-authentication.mode", "LOCAL");
        properties.put("magrathea.local-authentication.public-origin", origin.toString());
        properties.put("magrathea.local-authentication.data-directory", data.toString());
        properties.put("magrathea.local-authentication.installation-id", UUID.randomUUID().toString());
        for (String capacity : List.of("sqlite", "credential-verification", "signing")) {
            properties.put("magrathea.local-authentication." + capacity + ".thread-cap", "1");
            properties.put("magrathea.local-authentication." + capacity + ".queue-cap", "16");
        }
    }

    private SpringApplication application() {
        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setRegisterShutdownHook(false);
        application.setDefaultProperties(properties);
        return application;
    }

    @When("a clean browser opens the packaged application without a bearer through its shell entry paths")
    public void openBrowser() throws Exception {
        for (String path : List.of("/", "/index.html", "/app/index.html")) {
            var shell = get(path);
            require(shell.statusCode() == 200 && shell.body().contains("name=\"magrathea-web-access\" content=\"open\""),
                    "Packaged shell entry did not select the open transport: " + path);
            require(shell.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                    "Open shell could be cached across security postures: " + path);
        }
        browser = ReqWeb003CdpBrowser.launch();
        browser.navigate(origin + "/");
        browser.waitForExpression("!!document.querySelector('form[aria-label=\"Create root group\"]')",
                "anonymous root creation form");
    }

    @When("the operator creates a root group, subgroup, and repository through the browser")
    public void createCatalog() throws Exception {
        create("Create root group", "development");
        openEntity("development");
        create("Create subgroup", "testing");
        openEntity("testing");
        create("Create repository", "sandbox");
        openEntity("sandbox");
        browser.waitForExpression("!!document.querySelector('.repository-page') || !!document.querySelector('#repository-page-title')",
                "created repository page");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT repository_id, parent_group_id FROM namespace_repository_catalog WHERE repository_name='sandbox'")) {
            require(rows.next(), "The browser did not create a durable repository");
            repositoryId = rows.getString(1);
            subgroupId = rows.getString(2);
        }
    }

    private String pagedGroup;
    private String foreignPagedGroup;
    private String lastPagedRepository;
    private String nextRepositoryPage;

    @When("one group contains 96 immediate repositories and a separate group has one repository")
    public void prepareRepositoryCatalogWindows() throws Exception {
        pagedGroup = createPaginationGroup("synapse-linux");
        foreignPagedGroup = createPaginationGroup("another-group");
        for (int position = 95; position >= 0; position--) {
            String name = String.format("repository-%03d", position);
            var created = createPaginationRepository(pagedGroup, name);
            if (position == 95) lastPagedRepository = created.path("repositoryId").asText();
        }
        createPaginationRepository(foreignPagedGroup, "repository-foreign");
    }

    private String createPaginationGroup(String slug) throws Exception {
        var response = send("/api/groups", "{\"slug\":\"" + slug + "\"}", origin.toString());
        require(response.statusCode() == 201, "Group fixture was not created");
        return tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body()).path("groupId").asText();
    }

    private tools.jackson.databind.JsonNode createPaginationRepository(String groupId, String name) throws Exception {
        var response = send(repositoryPagePath(groupId), "{\"name\":\"" + name + "\"}", origin.toString());
        require(response.statusCode() == 201, "Repository fixture was not admitted");
        return tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
    }

    @Then("the group advertises an exact continuation that returns every remaining repository once")
    public void verifyRepositoryCatalogContinuation() throws Exception {
        var first = readRepositoryCatalogPage(repositoryPagePath(pagedGroup));
        verifyRepositoryCatalogRows(first, 0, 50);
        require(first.path("page").path("truncated").asBoolean(), "Expected a bounded first page");
        nextRepositoryPage = first.path("_links").path("next").path("href").asText();
        require(!nextRepositoryPage.isBlank(), "A truncated group catalog must advertise its continuation");
        var second = readRepositoryCatalogPage(nextRepositoryPage);
        verifyRepositoryCatalogRows(second, 50, 96);
        require(second.path("page").path("complete").asBoolean() && !second.path("_links").has("next"),
                "The final page must be complete");
        require(origin.resolve(repositoryPagePath(pagedGroup)).toString()
                        .equals(second.path("_links").path("first").path("href").asText()),
                "The continuation must advertise the first catalog page");
    }

    private tools.jackson.databind.JsonNode readRepositoryCatalogPage(String path) throws Exception {
        var response = get(path);
        require(response.statusCode() == 200, "Expected a repository catalog page");
        return tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
    }

    private static void verifyRepositoryCatalogRows(tools.jackson.databind.JsonNode body, int from, int to) {
        var rows = body.path("repositories");
        require(rows.isArray() && rows.size() == to - from, "Repository page has the wrong size");
        for (int index = from; index < to; index++) {
            var entry = rows.get(index - from);
            require(entry.path("name").asText().equals(String.format("repository-%03d", index)),
                    "Repository is missing, repeated or out of order");
        }
    }

    @Then("the continuation is rejected for a different group and when its syntax is invalid")
    public void rejectForeignRepositoryPage() throws Exception {
        String query = java.net.URI.create(nextRepositoryPage).getRawQuery();
        require(query != null && query.startsWith("after="), "Continuation did not declare its cursor");
        for (String path : List.of(repositoryPagePath(foreignPagedGroup) + "?" + query,
                repositoryPagePath(pagedGroup) + "?after=invalid", nextRepositoryPage + "&after=duplicate")) {
            var result = get(path);
            require(result.statusCode() == 400 && !result.body().contains("repository-095")
                            && !result.body().contains(lastPagedRepository),
                    "An invalid or foreign catalog cursor must fail without listing content");
        }
    }

    @Then("the no-login browser follows the continuation and restores both pages through history and reload")
    public void browseRepositoryCatalogPages() {
        browser.navigate(origin + "/#/groups/" + pagedGroup);
        waitForRepositoryCatalogWindow("repository-000", "repository-050", 50);
        browser.waitForExpression("!!document.querySelector('[data-group-repository-next]')", "next repository page");
        browser.evaluate("document.querySelector('[data-group-repository-next]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        waitForRepositoryCatalogWindow("repository-095", "repository-049", 46);
        browser.waitForExpression("location.hash.includes('/repositories/after/')", "shareable repository catalog continuation");
        browser.back();
        waitForRepositoryCatalogWindow("repository-000", "repository-050", 50);
        browser.forward();
        waitForRepositoryCatalogWindow("repository-095", "repository-049", 46);
        browser.reload();
        waitForRepositoryCatalogWindow("repository-095", "repository-049", 46);
        browser.physicalClick("document.querySelector('[data-group-repository-first]')", "First repository page");
        waitForRepositoryCatalogWindow("repository-000", "repository-050", 50);
        browser.back();
        waitForRepositoryCatalogWindow("repository-095", "repository-049", 46);
    }

    private void waitForRepositoryCatalogWindow(String present, String absent, int count) {
        browser.waitForExpression("(() => {const rows=[...document.querySelectorAll('.catalog-section--repositories .entity-title')]"
                + ".map(row=>row.textContent.trim()); return rows.length===" + count
                + " && rows.includes('" + present + "') && !rows.includes('" + absent + "');})()",
                "bounded repository catalog window containing " + present);
    }

    @Then("the reader can open the last repository from the second page")
    public void openLastPagedRepository() {
        openEntity("repository-095");
        browser.waitForExpression("location.hash==='#/repositories/" + lastPagedRepository + "/code'"
                + " && !!document.querySelector('#repository-page-title')", "last stable repository destination");
    }

    private static String repositoryPagePath(String groupId) {
        return "/api/groups/" + groupId + "/repositories";
    }

    private static final String OFFLINE_REPOSITORY_ROUTE = "development/testing/legacy";
    private static final String OFFLINE_REPOSITORY_README = "# Offline-provisioned repository\n";
    private String offlineRepositoryId;
    private String offlineCloneUrl;
    private String offlinePushedCommit;
    private String offlineRootGroupUrl;

    @Given("the stopped development installation provisions a Git repository for the local administrator")
    public void provisionOfflineRepository() throws Exception {
        initialize();
        prepareSsh();
        var output = new ByteArrayOutputStream();
        try (var transcript = new PrintStream(output, false, StandardCharsets.UTF_8)) {
            int status = provisionStoppedRepository(OFFLINE_REPOSITORY_ROUTE, transcript);
            require(status == SshGitProvisionCommand.SUCCESS,
                    "Offline provisioning failed: " + output.toString(StandardCharsets.UTF_8));
        }
        String result = output.toString(StandardCharsets.UTF_8).strip();
        String prefix = "Repository provisioned: ";
        require(result.startsWith(prefix), "Expected the original identity from the offline command");
        offlineRepositoryId = UUID.fromString(result.substring(prefix.length())).toString();
        context = application().run();
    }

    private int provisionStoppedRepository(String route, PrintStream transcript) {
        return new SshGitProvisionCommand().execute(new String[] {
                "ssh-git", "provision", "--data-dir", data.toString(),
                "--repository-path", route, "--principal", administrator.toString(),
                "--public-key-file", directory.resolve("client-key.pub").toString()
        }, InputStream.nullInputStream(), transcript, transcript);
    }

    @Then("both repositories are listed at their original stable identities")
    public void verifyMixedCatalogIdentities() throws Exception {
        var response = get("/api/groups/" + subgroupId + "/repositories");
        require(response.statusCode() == 200, "Mixed repository list unavailable: " + response.body());
        JsonNode listings = new ObjectMapper().readTree(response.body()).path("repositories");
        var identitiesByPath = new HashMap<String, String>();
        for (JsonNode entry : listings) {
            identitiesByPath.put(entry.path("canonicalPath").asText(), entry.path("repositoryId").asText());
        }
        require(listings.size() == 2 && identitiesByPath.equals(Map.of(OFFLINE_REPOSITORY_ROUTE,
                offlineRepositoryId, "development/testing/sandbox", repositoryId)),
                "Mixed repository listing changed or duplicated the provisioned identities: " + listings);
        creatorGrants();
    }

    @Then("stopped-service provisioning refuses the name owned by the online repository")
    public void verifyOfflineProvisioningConflict() throws Exception {
        context.close();
        List<List<String>> before = mixedCatalogState();
        var output = new ByteArrayOutputStream();
        try (var transcript = new PrintStream(output, false, StandardCharsets.UTF_8)) {
            int status = provisionStoppedRepository("development/testing/sandbox", transcript);
            require(status == SshGitProvisionCommand.PROVISIONING_REFUSED,
                    "Expected offline provisioning to refuse the occupied name: " + output.toString(StandardCharsets.UTF_8));
            output.reset();
            require(provisionStoppedRepository(OFFLINE_REPOSITORY_ROUTE, transcript) == SshGitProvisionCommand.SUCCESS
                            && output.toString(StandardCharsets.UTF_8).strip().equals("Repository provisioned: " + offlineRepositoryId),
                    "Stopped-service replay changed the offline repository identity");
        }
        require(before.equals(mixedCatalogState()), "Rejected offline provisioning changed namespace ownership");
        context = application().run();
    }

    @Then("same-name sibling requests leave the namespace reservations and grants intact")
    public void verifyMixedSiblingConflicts() throws Exception {
        List<List<String>> before = mixedCatalogState();
        for (String name : List.of("legacy", "sandbox")) {
            requireMixedSiblingConflict("/api/groups/" + subgroupId + "/groups", "{\"slug\":\"" + name + "\"}", before);
            requireMixedSiblingConflict("/api/groups/" + subgroupId + "/repositories", "{\"name\":\"" + name + "\"}", before);
        }
        var subgroup = get("/api/groups/" + subgroupId);
        require(subgroup.statusCode() == 200, "Could not read the subgroup's parent identity");
        String parentId = new ObjectMapper().readTree(subgroup.body()).path("parentGroupId").asText();
        requireMixedSiblingConflict("/api/groups/" + parentId + "/repositories", "{\"name\":\"testing\"}", before);
    }

    private void requireMixedSiblingConflict(String route, String body, List<List<String>> before) throws Exception {
        var response = send(route, body, origin.toString());
        require(response.statusCode() == 409 && new ObjectMapper().readTree(response.body()).path("type").asText()
                        .equals("urn:magrathea-git:problem:sibling-conflict"),
                "Expected a sibling conflict for " + route + " " + body + ": " + response.body());
        require(before.equals(mixedCatalogState()), "Rejected request changed namespace ownership at " + route);
    }

    private List<List<String>> mixedCatalogState() throws Exception {
        var snapshot = new ArrayList<List<String>>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.createStatement()) {
            var tables = new java.util.HashSet<String>();
            try (var rows = statement.executeQuery("SELECT name FROM sqlite_schema WHERE type='table'")) {
                while (rows.next()) tables.add(rows.getString(1));
            }
            for (String table : List.of("namespace_group", "namespace_group_catalog", "namespace_repository_catalog",
                    "catalog_repository", "namespace_sibling_reservation", "namespace_stable_sibling_reservation",
                    "current_group_permission_grant", "current_repository_permission_grant",
                    "vanilla_repository_provisioning", "vanilla_repository_creation_wal")) {
                if (!tables.contains(table)) {
                    snapshot.add(List.of("absent-table", table));
                    continue;
                }
                try (var rows = statement.executeQuery("SELECT * FROM " + table + " ORDER BY 1,2")) {
                    while (rows.next()) {
                        var row = new ArrayList<String>();
                        row.add(table);
                        for (int index = 1; index <= rows.getMetaData().getColumnCount(); index++) {
                            row.add(rows.getString(index));
                        }
                        snapshot.add(row);
                    }
                }
            }
        }
        return snapshot;
    }

    @When("native Git publishes a commit before the offline repository has a web namespace")
    public void pushBeforeOfflineNamespaceExists() throws Exception {
        offlineCloneUrl = "ssh://git@127.0.0.1:" + sshPort + "/~/" + OFFLINE_REPOSITORY_ROUTE + ".git";
        publishOfflineCommit();
        requireOfflineMainRef();
    }

    @Then("the missing web namespace conceals the pinned repository without changing the catalog or Git ref")
    public void verifyMissingOfflineNamespace() throws Exception {
        var before = mixedCatalogState();
        require(before.stream().noneMatch(row -> row.getFirst().equals("namespace_group_catalog")),
                "The stopped-service fixture already has a web Group");
        require(before.stream().anyMatch(row -> row.getFirst().equals("current_repository_permission_grant")
                        && row.containsAll(List.of(administrator.toString(), offlineRepositoryId, "REPOSITORY_READ"))),
                "The installed Git reader does not have its direct READ grant");
        requireOfflineRepositoryConcealed();
        setOfflineReadGrant(false);
        try {
            requireOfflineRepositoryConcealed();
        } finally {
            setOfflineReadGrant(true);
        }
        requireOfflineMainRef();
        require(before.equals(mixedCatalogState()), "Namespace reads changed catalog state");
    }

    @Then("inconsistent offline provisioning evidence still produces a sanitized catalog error")
    public void verifyMissingParentNeedsExactOfflineEvidence() throws Exception {
        setOfflineProvisioningRoute("development/testing/unrelated");
        try {
            var response = get("/api/repositories/" + offlineRepositoryId);
            var problem = new ObjectMapper().readTree(response.body());
            require(response.statusCode() == 500 && problem.path("type").asText().endsWith(":internal-error")
                            && problem.path("instance").asText().startsWith("urn:uuid:")
                            && !response.body().contains(OFFLINE_REPOSITORY_ROUTE) && !response.body().contains(offlineRepositoryId),
                    "Inconsistent provisioning evidence was hidden by the pending namespace rule");
        } finally {
            setOfflineProvisioningRoute(OFFLINE_REPOSITORY_ROUTE);
        }
    }

    private void setOfflineProvisioningRoute(String route) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement("UPDATE vanilla_repository_provisioning SET canonical_path=? WHERE repository_id=?")) {
            statement.setString(1, route);
            statement.setString(2, offlineRepositoryId);
            require(statement.executeUpdate() == 1, "The offline provisioning evidence fixture did not change");
        }
    }

    @When("the browser creates a parent route with a different case")
    public void createDifferentlyCasedOfflineNamespace() {
        browser.navigate(origin + "/");
        create("Create root group", "development");
        openEntity("development");
        offlineRootGroupUrl = String.valueOf(browser.evaluate("location.href"));
        create("Create subgroup", "Testing");
    }

    @Then("the pinned repository stays unavailable")
    public void verifyCaseDoesNotAttachOfflineRepository() throws Exception {
        requireOfflineRepositoryConcealed();
    }

    @When("the browser creates the exact missing group and the development service restarts")
    public void createExactOfflineNamespaceAndRestart() {
        browser.navigate(offlineRootGroupUrl);
        create("Create subgroup", "testing");
        context.close();
        context = application().run();
    }

    @Then("the same pinned URL opens the original repository and Git commit without login")
    public void verifyOfflineNamespaceAppears() throws Exception {
        String original = offlinePinnedUrl();
        browser.navigate(original);
        browser.waitForExpression("document.querySelector('.repository-readme-content')?.textContent === "
                + new ObjectMapper().writeValueAsString(OFFLINE_REPOSITORY_README), "the original README at the pinned Git commit");
        require(original.equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(browser.evaluate(
                "localStorage.length===0 && sessionStorage.length===0 && document.cookie===''"))
                && browser.requests().stream().filter(request -> request.pathAndQuery().startsWith("/api/"))
                        .noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "Recovery changed the link or required a browser credential");
        var detail = get("/api/repositories/" + offlineRepositoryId);
        var repository = new ObjectMapper().readTree(detail.body());
        require(detail.statusCode() == 200 && repository.path("repositoryId").asText().equals(offlineRepositoryId)
                        && repository.path("canonicalPath").asText().equals(OFFLINE_REPOSITORY_ROUTE)
                        && repository.path("_links").path("urn:magrathea-git:rel:clone-ssh").path("href").asText().equals(offlineCloneUrl),
                "The published namespace replaced the repository identity or native SSH route");
        requireOfflineMainRef();
        Path fresh = directory.resolve("offline-before-groups-fresh-clone");
        run(List.of("git", "clone", "--branch", "main", offlineCloneUrl, fresh.toString()), gitEnvironment());
        require(offlinePushedCommit.equals(runAt(List.of("git", "rev-parse", "HEAD"), gitEnvironment(), fresh).strip())
                        && OFFLINE_REPOSITORY_README.equals(Files.readString(fresh.resolve("README.md"))),
                "The web hierarchy changed the original native Git checkout");
    }

    private void requireOfflineRepositoryConcealed() throws Exception {
        String detail = "/api/repositories/" + offlineRepositoryId;
        var absent = get("/api/repositories/" + UUID.randomUUID());
        var actual = get(detail);
        var json = new ObjectMapper();
        var expected = json.readTree(absent.body());
        var problem = json.readTree(actual.body());
        require(actual.statusCode() == 404 && actual.statusCode() == absent.statusCode()
                        && List.of("type", "title", "detail").stream().allMatch(field -> problem.path(field).equals(expected.path(field)))
                        && !actual.body().contains(offlineRepositoryId) && !actual.body().contains(OFFLINE_REPOSITORY_ROUTE),
                "Expected the ordinary absent-repository response until the exact web Group exists, received " + actual.statusCode());
        var tree = get(detail + "/tree?commitId=" + offlinePushedCommit);
        require(tree.statusCode() == 403 && !tree.body().contains(offlinePushedCommit) && !tree.body().contains(OFFLINE_REPOSITORY_ROUTE),
                "The pinned Git tree was disclosed without a web context: " + tree.statusCode());
        browser.navigate(offlinePinnedUrl());
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-repository-detail-reference], .repository-clone')")),
                "The browser treated a missing namespace as an internal error or exposed a clone URL");
    }

    private String offlinePinnedUrl() {
        return origin + "/#/repositories/" + offlineRepositoryId + "/revision/" + offlinePushedCommit + "/code";
    }

    private void setOfflineReadGrant(boolean allowed) throws Exception {
        String command = allowed
                ? "INSERT INTO current_repository_permission_grant(principal_id, repository_id, permission) VALUES (?, ?, 'REPOSITORY_READ')"
                : "DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_READ'";
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement(command)) {
            statement.setString(1, administrator.toString());
            statement.setString(2, offlineRepositoryId);
            require(statement.executeUpdate() == 1, "The direct repository READ fixture did not change");
        }
    }

    private void requireOfflineMainRef() throws Exception {
        String remoteRef = runAt(List.of("git", "ls-remote", offlineCloneUrl, "refs/heads/main"),
                gitEnvironment(), directory).strip();
        require(remoteRef.equals(offlinePushedCommit + "\trefs/heads/main"), "Native Git resolved a different main ref");
    }

    @When("native Git pushes a commit through the offline repository's advertised SSH address")
    public void pushToOfflineRepository() throws Exception {
        browser.navigate(origin + "/#/groups/" + subgroupId);
        openEntity("legacy");
        var detail = get("/api/repositories/" + offlineRepositoryId);
        require(detail.statusCode() == 200, "Offline repository detail unavailable: " + detail.body());
        offlineCloneUrl = new ObjectMapper().readTree(detail.body()).path("_links")
                .path("urn:magrathea-git:rel:clone-ssh").path("href").asText();
        require(offlineCloneUrl.equals("ssh://git@127.0.0.1:" + sshPort + "/~/" + OFFLINE_REPOSITORY_ROUTE + ".git"),
                "Offline repository advertises a different SSH address: " + offlineCloneUrl);
        browser.waitForExpression("!!document.querySelector('.repository-clone summary')", "offline repository Code control");
        browser.physicalClick("document.querySelector('.repository-clone summary')", "Code");
        browser.waitForExpression("!!document.querySelector('.clone-url')", "offline repository clone URL");
        require(offlineCloneUrl.equals(browser.evaluate("document.querySelector('.clone-url').value")),
                "Code shows a different clone URL from the offline repository's detail link");
        publishOfflineCommit();
    }

    private void publishOfflineCommit() throws Exception {
        Path clone = directory.resolve("offline-clone");
        run(List.of("git", "clone", offlineCloneUrl, clone.toString()), gitEnvironment());
        Files.writeString(clone.resolve("README.md"), OFFLINE_REPOSITORY_README);
        runAt(List.of("git", "add", "README.md"), gitEnvironment(), clone);
        runAt(List.of("git", "commit", "-m", "Preserve offline repository identity"), gitEnvironment(), clone);
        offlinePushedCommit = runAt(List.of("git", "rev-parse", "HEAD"), gitEnvironment(), clone).strip();
        runAt(List.of("git", "push", "origin", "HEAD:refs/heads/main"), gitEnvironment(), clone);
    }

    @Then("the anonymous browser and a fresh native Git clone read that exact commit after restart")
    public void verifyMixedCatalogAfterRestart() throws Exception {
        context.close();
        context = application().run();
        verifyMixedCatalogIdentities();
        browser.reload();
        browser.waitForExpression("!!document.querySelector('.repository-readme-content')", "persisted README");
        require(OFFLINE_REPOSITORY_README.equals(browser.evaluate("document.querySelector('.repository-readme-content').textContent")),
                "Anonymous repository browsing returned different README bytes after restart");
        var history = get("/api/repositories/" + offlineRepositoryId + "/commits?ref=refs%2Fheads%2Fmain");
        require(history.statusCode() == 200 && new ObjectMapper().readTree(history.body())
                        .path("commits").path(0).path("objectId").asText().equals(offlinePushedCommit),
                "Anonymous history did not return the pushed commit after restart: " + history.body());
        requireOfflineMainRef();
        Path fresh = directory.resolve("offline-fresh-clone");
        run(List.of("git", "clone", "--branch", "main", offlineCloneUrl, fresh.toString()), gitEnvironment());
        require(offlinePushedCommit.equals(runAt(List.of("git", "rev-parse", "HEAD"), gitEnvironment(), fresh).strip())
                        && OFFLINE_REPOSITORY_README.equals(Files.readString(fresh.resolve("README.md"))),
                "Fresh native Git clone retrieved a different commit or README");
        require(Boolean.TRUE.equals(browser.evaluate("localStorage.length===0 && sessionStorage.length===0 && document.cookie===''"))
                        && browser.requests().stream().filter(request -> request.pathAndQuery().startsWith("/api/"))
                                .noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "Mixed catalog navigation required web credentials");
    }

    private NestedRepositoryCreationJourney nestedCreation;
    private String alternateCreationParent;

    @When("the operator creates two subgroup levels and loses the repository creation response body")
    public void loseNestedRepositoryCreationResponse() {
        alternateCreationParent = prepareNestedRepositoryCreation();
        nestedCreation.loseBody();
    }

    @When("the operator creates two subgroup levels and receives a creation receipt for the wrong parent")
    public void receiveWrongParentCreationReceipt() {
        alternateCreationParent = prepareNestedRepositoryCreation();
        nestedCreation.receiveDifferentParent(alternateCreationParent);
    }

    private String prepareNestedRepositoryCreation() {
        create("Create root group", "development");
        openEntity("development");
        create("Create subgroup", "testing");
        String otherParent = String.valueOf(browser.evaluate(
                "document.querySelector('[data-group-route=\"development/testing\"]').dataset.groupId"));
        openEntity("testing");
        create("Create subgroup", "security");
        openEntity("security");
        browser.setViewport(390, 844, true);
        nestedCreation = new NestedRepositoryCreationJourney(browser, data);
        return otherParent;
    }

    @Then("the nested repository form keeps its name and offers an exact retry")
    public void retainNestedRepositoryCreation() throws Exception { nestedCreation.verifyUnconfirmed(); }

    @Then("the pending name stays scoped to its original group")
    public void keepPendingCreationScoped() {
        nestedCreation.verifyOtherGroup(origin + "/#/groups/" + alternateCreationParent);
    }

    @When("the development service restarts and the operator reloads the nested group")
    public void restartAndReloadNestedCreation() {
        context.close();
        context = application().run();
        nestedCreation.reload();
    }

    @Then("the reloaded tab restores the unconfirmed name without sending another creation")
    public void verifyNestedCreationRestored() { nestedCreation.verifyRestored(); }

    @When("the operator submits the restored repository creation")
    public void submitRestoredNestedCreation() { nestedCreation.retry(); }

    @Then("confirmation clears the recovered attempt from the tab")
    public void clearConfirmedNestedCreation() {
        require(Boolean.TRUE.equals(browser.evaluate("sessionStorage.length===0 && localStorage.length===0 && document.cookie===''")),
                "The confirmed development creation retained browser storage");
    }

    @Then("the same creation key cannot be replayed against the other stable group")
    public void rejectReplayInDifferentGroup() throws Exception {
        String path = "/api/groups/" + alternateCreationParent + "/repositories";
        var request = HttpRequest.newBuilder(origin.resolve(path)).timeout(TIMEOUT)
                .header("Origin", origin.toString()).header("Content-Type", "application/json")
                .header("Idempotency-Key", nestedCreation.creationKey())
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"key-service\"}")).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        var json = new ObjectMapper();
        require(response.statusCode() == 409
                        && response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                        && response.headers().firstValue("Location").isEmpty()
                        && "urn:magrathea-git:problem:idempotency-conflict".equals(json.readTree(response.body()).path("type").asText()),
                "Reusing the creation key across two stable parents disclosed a result or lost the exact conflict");
        var listing = get(path);
        require(listing.statusCode() == 200 && json.readTree(listing.body()).path("repositories").isEmpty(),
                "The other stable group gained a repository after the conflicting replay");
    }

    @When("the installation restarts and the operator retries the same repository creation")
    public void retryNestedRepositoryCreation() {
        context.close();
        context = application().run();
        nestedCreation.retry();
    }

    @Then("the second submission returns the original durable result and opens the repository from its nested group")
    public void verifyRecoveredNestedCreation() throws Exception {
        repositoryId = nestedCreation.repositoryId();
        nestedCreation.verifyReplay(hostedRepository());
        openEntity("key-service");
        browser.waitForExpression("location.hash.split('/')[2] === '" + repositoryId + "'"
                        + " && !!document.querySelector('.repository-page')",
                "The repository opens by its original stable identity");
    }

    private RepositoryNamespaceRecoveryJourney namespaceRecovery;

    @When("the browser opens captured Code and the owning group read fails unexpectedly")
    public void failRepositoryOwningGroup() throws Exception {
        namespaceRecovery = new RepositoryNamespaceRecoveryJourney(browser, origin.toString(), repositoryId, subgroupId,
                hostedRepository(), data.resolve("namespace-catalog.sqlite"));
        namespaceRecovery.failOwningGroup();
    }

    @Then("the namespace failure shows a logged reference and preserves the authorized Code listing")
    public void copyRepositoryNamespaceReference() {
        namespaceRecovery.copyReference();
    }

    @When("the reader retries the owning group")
    public void retryRepositoryOwningGroup() {
        namespaceRecovery.retryOwningGroup();
    }

    @Then("the breadcrumb is restored at the same repository destination")
    public void checkRestoredNamespaceBreadcrumb() {
        namespaceRecovery.checkFullBreadcrumb();
    }

    @Then("a higher ancestor failure retries from that group and keeps the confirmed child breadcrumb")
    public void recoverRepositoryNamespaceAncestor() throws Exception {
        namespaceRecovery.recoverAncestor();
    }

    @Then("a late namespace retry leaves a newer repository destination intact")
    public void ignoreLateNamespaceRetry() throws Exception {
        namespaceRecovery.ignoreLateAncestor();
    }

    @Then("an ancestor that becomes unavailable before retry stays concealed without stale recovery actions")
    public void concealUnavailableNamespaceAncestor() throws Exception {
        namespaceRecovery.rejectUnavailableAncestor();
    }

    private static final String DETAIL_REFERENCE = "[data-repository-detail-reference]";
    private static final String DETAIL_RETRY = "[data-repository-detail-retry]";
    private static final String DETAIL_ARTIFACTS = ".repository-identity, .repository-page";
    private static final String REPOSITORY_CARD = "document.querySelector('a.entity-card--repository')";

    @Then("a repository detail failure from the catalog shows its logged reference and retries the same Code destination")
    public void recoverRepositoryFromCatalog() throws Exception {
        browser.setViewport(1440, 900, false);
        openRepositoryCatalog();
        var recovery = failRepositoryOpening("code", () -> browser.keyboardActivate(REPOSITORY_CARD, "Open the catalog repository"));
        browser.allowClipboard(origin.toString());
        Object reference = browser.evaluate("document.querySelector('" + DETAIL_REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + DETAIL_REFERENCE + " button')", "Copy the repository opening error reference");
        browser.waitForExpression("document.querySelector('" + DETAIL_REFERENCE + " .copy-status')?.textContent==='Copied'",
                "The repository reference is ready in the clipboard");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "Copy must preserve the exact repository error reference");
        recoverRepositoryOpening(recovery, ".repository-page");
        browser.waitForText("This repository is empty");
    }

    @Then("the same recovery restores a direct repository section without changing browser history")
    public void recoverDirectRepositorySection() throws Exception {
        browser.setViewport(390, 844, true);
        openRepositoryCatalog();
        var recovery = failRepositoryOpening("branches", () -> browser.evaluate("location.hash='"
                + URI.create(repositoryLocation("branches")).getRawFragment() + "'"));
        recoverRepositoryOpening(recovery, ".branch-inventory");
        browser.waitForText("No branches yet.");
    }

    @Then("revoking READ before retry conceals the repository identity and clears its failed request actions")
    public void denyRepositoryOpeningRetry() throws Exception {
        openRepositoryCatalog();
        failRepositoryOpening("code", () -> browser.keyboardActivate(REPOSITORY_CARD, "Open the repository before READ is revoked"));
        removeCurrentRepositoryReadGrant();
        browser.evaluate("""
                (() => {
                  const request = '%s';
                  const fetch = window.fetch;
                  window.fetch = async (input, options) => {
                    const url = new URL(input, location.origin);
                    if (url.pathname + url.search === request) {
                      window.fetch = fetch;
                      await new Promise(resolve => { window.releaseFixtureOpen = resolve; });
                    }
                    return fetch.call(window, input, options);
                  };
                })()
                """.formatted(repositoryDetailRequest()));
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + DETAIL_RETRY + " button')", "Retry after the catalog READ decision has changed");
        browser.waitForExpression("typeof window.releaseFixtureOpen==='function'", "The authorized retry reaches its captured request");
        try {
            requireConcealedRepository();
        } finally {
            browser.evaluate("window.releaseFixtureOpen(); delete window.releaseFixtureOpen;");
        }
        browser.waitForText("Repository unavailable");
        require(browser.observationsSince(checkpoint).responses().stream()
                .anyMatch(reply -> reply.status() == 404 && repositoryDetailRequest().equals(reply.pathAndQuery())),
                "The same repository detail must return the concealed 404 after READ revocation");
        requireConcealedRepository();
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + DETAIL_REFERENCE + ", " + DETAIL_RETRY + "')")),
                "A denied opening retained an obsolete error reference or retry action");
    }

    private void openRepositoryCatalog() {
        browser.navigate(origin + "/#/groups/" + subgroupId);
        browser.waitForExpression("!!" + REPOSITORY_CARD, "The catalog contains the authorized repository card");
    }

    private RepositoryReadRecovery failRepositoryOpening(String section, Runnable open) throws Exception {
        var recovery = new RepositoryReadRecovery(browser, hostedRepository(), ".view-stack--repository", "/repositories/" + repositoryId,
                DETAIL_ARTIFACTS, DETAIL_RETRY);
        var checkpoint = browser.markObservations();
        recovery.failInternalRead(repositoryLocation(section), open, repositoryDetailRequest(), data.resolve("namespace-catalog.sqlite"), DETAIL_REFERENCE, null);
        requireConcealedRepository();
        require(browser.observationsSince(checkpoint).requests().stream()
                .noneMatch(read -> read.pathAndQuery().startsWith(repositoryDetailRequest() + "/")),
                "The workspace opened a child read before the catalog detail was admitted");
        return recovery;
    }

    private void recoverRepositoryOpening(RepositoryReadRecovery recovery, String view) {
        recovery.recover(repositoryDetailRequest(), "document.querySelector('#repository-page-title')");
        recovery.requireClearedReference(DETAIL_REFERENCE);
        browser.waitForExpression("!!document.querySelector('" + view + "') && document.querySelector('.repository-identity')?.dataset.repositoryId==='"
                + repositoryId + "' && document.activeElement.id==='repository-page-title'", "The admitted destination and its keyboard focus are restored");
    }

    private void requireConcealedRepository() {
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + DETAIL_ARTIFACTS + "')"
                + " && !document.querySelector('#breadcrumbs')?.textContent.includes('sandbox')")),
                "The browser showed cached repository identity or actions before current authorization");
    }

    private String repositoryDetailRequest() { return "/api/repositories/" + repositoryId; }

    private String repositoryLocation(String section) { return origin + "/#/repositories/" + repositoryId + "/" + section; }

    private void create(String label, String value) {
        String form = "document.querySelector('form[aria-label=\"" + label + "\"]')";
        browser.waitForExpression("!!" + form, label);
        browser.evaluate("document.querySelector('.create-disclosure')?.setAttribute('open','');"
                + "document.querySelectorAll('details').forEach(el => el.open = true)");
        browser.evaluate(form + ".querySelector('input').value='" + value + "'");
        browser.physicalClick(form + ".querySelector('button[type=submit]')", label);
        browser.waitForText(value);
    }

    private void openEntity(String label) {
        String entity = "Array.from(document.querySelectorAll('.entity-card')).find(el => "
                + "el.querySelector('.entity-title')?.textContent.trim()==='" + label + "')";
        browser.waitForExpression("!!(" + entity + ")", "created entity " + label);
        browser.physicalClick(entity, "Open " + label);
    }

    @Then("the created groups grant repository creation to the existing administrator")
    public void creatorGrants() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement("SELECT COUNT(*) FROM current_group_permission_grant WHERE principal_id=? AND permission='REPOSITORY_CREATE'")) {
            statement.setString(1, administrator.toString());
            try (var rows = statement.executeQuery()) {
                require(rows.next() && rows.getInt(1) == 2, "Both groups must grant the actual administrator");
            }
        }
    }

    @Then("reloading the browser retains access without credentials or browser storage")
    public void reload() {
        browser.reload();
        browser.waitForText("sandbox");
        require(Boolean.TRUE.equals(browser.evaluate("localStorage.length===0 && sessionStorage.length===0 && document.cookie===''")),
                "Open access persisted browser credentials");
        var apiRequests = browser.requests().stream().filter(request -> request.pathAndQuery().startsWith("/api/")).toList();
        require(!apiRequests.isEmpty() && apiRequests.stream().noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "The browser required an injected bearer");
        require(browser.requests().stream().noneMatch(request -> request.pathAndQuery().contains("credential-exchange")),
                "The browser silently exchanged credentials");
    }

    @Then("restarting the runtime preserves the same catalog and anonymous access")
    public void restart() throws Exception {
        context.close();
        context = application().run();
        var response = get("/api/repositories/" + repositoryId);
        require(response.statusCode() == 200 && response.body().contains("development/testing/sandbox"),
                "Restart lost the browser-created repository or its read permission");
        creatorGrants();
        reload();
    }

    private void prepareSsh() throws Exception {
        Files.createDirectory(data.resolve("hosted-repositories"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        try (var catalog = new works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter(
                "jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"), 1, 8)) {
            catalog.initialize().block(SCHEMA_INIT_TIMEOUT);
        }
        prepareSshTransport();
        Security.addProvider(new BouncyCastleProvider());
        var entry = AuthorizedKeyEntry.parseAuthorizedKeyEntry(Files.readString(directory.resolve("client-key.pub")).strip());
        var key = new SshPublicKey(entry.getKeyType(), entry.resolvePublicKey(null, PublicKeyEntryResolver.FAILING).getEncoded());
        try (var keys = new SqliteSshPublicKeyRepository("jdbc:sqlite:" + data.resolve("ssh-public-keys.sqlite"), 1, 8)) {
            keys.initialize().block(SCHEMA_INIT_TIMEOUT);
            keys.registerActive(key, key.fingerprint(), administrator.toString()).block(TIMEOUT);
        }
        Files.setPosixFilePermissions(data.resolve("ssh-public-keys.sqlite"), PosixFilePermissions.fromString("rw-------"));
    }

    private void prepareSshTransport() throws Exception {
        run(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", directory.resolve("client-key").toString()), Map.of());
        run(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", data.resolve("host-key").toString()), Map.of());
        Files.setPosixFilePermissions(data.resolve("host-key.pub"), PosixFilePermissions.fromString("rw-------"));
        Files.writeString(directory.resolve("known_hosts"), "[127.0.0.1]:" + sshPort + " " + Files.readString(data.resolve("host-key.pub")));
        properties.put("magrathea.ssh-git.enabled", "true");
        properties.put("magrathea.ssh-git.data-directory", data.toString());
        properties.put("magrathea.ssh-git.bind-host", "127.0.0.1");
        properties.put("magrathea.ssh-git.bind-port", sshPort);
        properties.put("magrathea.ssh-git.advertised-host", "127.0.0.1");
        properties.put("magrathea.ssh-git.advertised-port", sshPort);
        properties.put("magrathea.ssh-git.host-key-path", data.resolve("host-key").toString());
        for (String capacity : List.of("request", "upload-pack", "receive-pack")) {
            properties.put("magrathea.ssh-git." + capacity + ".thread-cap", "1");
            properties.put("magrathea.ssh-git." + capacity + ".queue-cap", "8");
        }
    }

    private LocalKeyEnrollmentJourney localKeyEnrollment;

    @Given("an initialized stopped development installation has an OpenSSH key for enrollment")
    public void prepareOfflineLocalKeyEnrollment() throws Exception {
        initialize();
        prepareSshTransport();
        localKeyEnrollment = new LocalKeyEnrollmentJourney(this, directory, data, administrator, origin);
    }

    @When("the operator enrolls that key twice through the stopped-service command")
    public void enrollLocalSshKey() throws Exception { localKeyEnrollment.enrollTwice(); }

    @Then("both receipts identify the original local administrator and the Git catalog remains empty")
    public void verifyLocalKeyEnrollment() throws Exception {
        localKeyEnrollment.verifyKeyOnlyState();
        context = application().run();
    }

    @When("native Git publishes a commit through the browser-created repository's advertised SSH address")
    public void pushWithEnrolledKey() throws Exception { localKeyEnrollment.publish(repositoryId); }

    @Then("the browser and a fresh native clone reopen that same commit after restart")
    public void verifyEnrolledSshKeyAfterRestart() throws Exception {
        context.close();
        context = application().run();
        localKeyEnrollment.verifyRestart(browser);
    }

    @Then("current repository READ is still required and enrollment is refused while the service runs")
    public void verifyEnrolledKeyNeedsReadAndStoppedService() throws Exception {
        localKeyEnrollment.verifyRunningLock();
        removeCurrentRepositoryReadGrant();
        localKeyEnrollment.verifyReadDenied();
    }

    @Then("stopped-service enrollment refuses a revoked key and a key bound to another principal")
    public void verifyKeyEnrollmentIsNeverReboundOrReactivated() throws Exception {
        context.close();
        localKeyEnrollment.verifyRefusedBindings();
    }

    @Then("the browser-created repository is reachable by a registered SSH key in the same process")
    public void cloneRepository() throws Exception {
        run(List.of("git", "clone", "ssh://git@127.0.0.1:" + sshPort + "/~/development/testing/sandbox.git",
                directory.resolve("clone").toString()), Map.of("GIT_SSH_COMMAND",
                "ssh -F /dev/null -o BatchMode=yes -o IdentitiesOnly=yes -o StrictHostKeyChecking=yes -o UserKnownHostsFile="
                + directory.resolve("known_hosts") + " -i " + directory.resolve("client-key")));
        require(Files.isDirectory(directory.resolve("clone/.git")), "SSH did not clone the browser-created repository");
    }

    @Then("removing the current group creation grant hides the creation link and denies another anonymous repository creation")
    public void revoke() throws Exception {
        String collection = "/api/groups/" + subgroupId + "/repositories";
        String repository = "/api/repositories/" + repositoryId;
        String creation = "/_links/urn:magrathea-git:rel:create-repository";
        var json = new ObjectMapper();
        require(json.readTree(get(collection).body()).at(creation + "/href").asText().equals(origin + collection),
                "The acknowledged open profile did not advertise repository creation before revocation");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement("DELETE FROM current_group_permission_grant WHERE principal_id=? AND group_id=? AND permission='REPOSITORY_CREATE'")) {
            statement.setString(1, administrator.toString());
            statement.setString(2, subgroupId);
            require(statement.executeUpdate() == 1, "No current grant was removed");
        }
        var response = send(collection, "{\"name\":\"denied\"}", null);
        require(response.statusCode() == 403, "Administrator identity bypassed the revoked grant: " + response.body());
        for (String path : List.of(collection, repository)) {
            var fresh = get(path);
            require(fresh.statusCode() == 200 && json.readTree(fresh.body()).at(creation).isMissingNode(),
                    "Revocation affected read access or left a stale creation link");
        }
    }

    @Then("open web access exposes no credential exchange and refuses foreign-origin mutations")
    public void boundaries() throws Exception {
        require(context.getBeansOfType(works.magrathea.git.identity.access.application.ExchangeLocalCredentialUseCase.class).isEmpty(),
                "The open runtime composes a credential exchange service");
        require(send("/_internal/local-credential-exchange", "{}", null).statusCode() == 403,
                "Open posture exposes credential exchange");
        require(send("/api/groups", "{\"slug\":\"foreign\"}", "https://foreign.example").statusCode() == 403,
                "A foreign origin could mutate the anonymous installation");
        require(!get("/api/groups").body().contains("foreign"), "Rejected origin wrote catalog state");
        require(!get("/api").body().contains("credential-exchange"), "Discovery advertises absent login");
        var rebinding = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + httpPort + "/api/groups")).timeout(TIMEOUT).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        require(rebinding.statusCode() == 403, "An unconfigured Host could read the anonymous catalog");
        var crossSite = HttpRequest.newBuilder(origin.resolve("/api/groups")).timeout(TIMEOUT)
                .header("Sec-Fetch-Site", "cross-site").GET().build();
        require(HttpClient.newHttpClient().send(crossSite, HttpResponse.BodyHandlers.ofString()).statusCode() == 403,
                "Cross-site fetch metadata was admitted without an Origin header");
        var form = HttpRequest.newBuilder(origin.resolve("/api/groups")).timeout(TIMEOUT)
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("{\"slug\":\"form-created\"}")).build();
        require(HttpClient.newHttpClient().send(form, HttpResponse.BodyHandlers.ofString()).statusCode() == 403,
                "An HTML form could mutate the anonymous installation");
    }

    @Given("an initialized development installation with open configuration {string}")
    public void invalidConfiguration(String configuration) throws Exception {
        initialize();
        expectedFailure = switch (configuration) {
            case "missing enablement" -> "Security startup validation failed";
            case "missing acknowledgement" -> "requires explicit single-operator acknowledgement";
            case "simultaneous local bearer", "simultaneous oidc" -> "cannot be combined";
            case "incomplete administrator" -> "requires one initialized local administrator";
            case "non-loopback cleartext" -> "Cleartext listener must bind only to loopback";
            default -> throw new IllegalArgumentException(configuration);
        };
        switch (configuration) {
            case "missing enablement" -> properties.remove("magrathea.open-access.enabled");
            case "missing acknowledgement" -> properties.remove("magrathea.open-access.single-operator-acknowledged");
            case "simultaneous local bearer" -> properties.put("magrathea.local-authentication.enabled", "true");
            case "simultaneous oidc" -> properties.put("magrathea.oidc-authentication.enabled", "true");
            case "incomplete administrator" -> {
                try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("identity-access.sqlite"));
                        var statement = connection.createStatement()) {
                    statement.executeUpdate("DELETE FROM local_login");
                }
            }
            case "non-loopback cleartext" -> properties.put("server.address", "0.0.0.0");
            default -> throw new IllegalArgumentException(configuration);
        }
    }

    @When("the development HTTP runtime attempts to start")
    public void tryStart() {
        try { context = application().run(); } catch (RuntimeException failure) { startupFailure = failure; }
    }

    @Then("the invalid open configuration leaves the HTTP port unbound")
    public void noListener() throws Exception {
        require(startupFailure != null, "Invalid open configuration started successfully");
        StringBuilder causes = new StringBuilder();
        for (Throwable cause = startupFailure; cause != null; cause = cause.getCause()) causes.append(cause.getMessage());
        require(causes.toString().contains(expectedFailure), "Startup failed for an unrelated reason: " + causes);
        try (Socket socket = new Socket()) {
            try { socket.connect(new InetSocketAddress("127.0.0.1", httpPort), 500); }
            catch (java.io.IOException refused) { return; }
            throw new AssertionError("Invalid open configuration bound its HTTP port");
        }
    }

    HttpResponse<String> get(String path) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(origin.resolve(path)).timeout(TIMEOUT).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(String path, String json, String requestOrigin) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(path)).timeout(TIMEOUT)
                .header("Content-Type", "application/json").header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(json));
        if (requestOrigin != null) request.header("Origin", requestOrigin);
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static int freePort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        }
    }

    private void run(List<String> command, Map<String, String> environment) throws Exception {
        runAt(command, environment, directory);
    }

    String runAt(List<String> command, Map<String, String> environment, Path workingDirectory) throws Exception {
        Path log = Files.createTempFile(directory, "process-", ".log");
        var builder = new ProcessBuilder(command).directory(workingDirectory.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().putAll(environment);
        Process process = builder.start();
        try {
            require(process.waitFor(30, TimeUnit.SECONDS), "Process timed out: " + command.getFirst());
            require(process.exitValue() == 0, "Process failed: " + Files.readString(log));
        } finally { if (process.isAlive()) process.destroyForcibly(); }
        return Files.readString(log);
    }

    private String expectedBranch = "main";
    private String existingPushCommands;
    private String cloneUrl;
    private String firstPushCommands;
    private String pushedCommit;

    @When("the empty repository default branch is {string}")
    public void defaultBranch(String branch) throws Exception {
        expectedBranch = branch;
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            repository.updateRef("HEAD").link("refs/heads/" + branch);
            require(repository.exactRef("HEAD").getTarget().getName().equals("refs/heads/" + branch),
                    "Fixture did not set the symbolic default branch");
        }
        browser.reload();
        browser.waitForExpression("document.querySelector('.repository-setup')?.textContent.includes(" +
                tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString("Push your first commit to " + branch) + ")", "actual unborn branch");
    }

    @Then("Code offers the server-advertised SSH URL and copies the exact clone command")
    public void cloneControl() throws Exception {
        var json = tools.jackson.databind.json.JsonMapper.builder().build()
                .readTree(get("/api/repositories/" + repositoryId).body());
        cloneUrl = json.path("_links").path("urn:magrathea-git:rel:clone-ssh").path("href").asText();
        require(cloneUrl.equals("ssh://git@127.0.0.1:" + sshPort + "/~/development/testing/sandbox.git"),
                "Repository detail does not advertise the actual running SSH endpoint: " + cloneUrl);
        browser.waitForExpression("!!document.querySelector('[data-setup=\"new\"]')", "loaded empty-repository instructions");
        browser.waitForExpression("!!document.querySelector('.repository-clone summary')", "operational Code control");
        browser.physicalClick("document.querySelector('.repository-clone summary')", "Code");
        browser.waitForExpression("!!document.querySelector('.clone-url')", "SSH clone URL");
        require(cloneUrl.equals(browser.evaluate("document.querySelector('.clone-url').value")),
                "Code URL differs from the authorized HAL link");
        browser.screenshot(Path.of("/tmp/magrathea-first-push-code.png"));
        browser.allowClipboard(origin.toString());
        String copy = "document.querySelector('[data-copy=\"clone-command\"]')";
        browser.evaluate(copy + ".scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'})");
        browser.physicalClick(copy, "Copy clone command");
        browser.waitForText("Copied");
        require(("git clone '" + cloneUrl + "'").equals(browser.evaluate("navigator.clipboard.readText()")),
                "Copy did not write the exact usable clone command to the real clipboard");
        browser.physicalClick("document.querySelector('.repository-clone summary')", "Close Code");
    }

    @Then("the repository header identifies the actual unborn branch without inventing a commit")
    public void unbornBranchContext() {
        require(String.valueOf(browser.evaluate("document.querySelector('.repository-current-ref').textContent"))
                        .contains("refs/heads/" + expectedBranch),
                "The repository header loses Git's known unborn default branch");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-latest-commit]')")),
                "An unborn branch was assigned a captured commit");
    }

    @Then("the empty repository offers commands for the actual unborn default branch")
    public void emptyInstructions() throws Exception {
        browser.screenshot(Path.of("/tmp/magrathea-first-push-empty.png"));
        browser.waitForText("This repository is empty");
        require(String.valueOf(browser.evaluate("document.querySelector('.repository-setup').textContent")).contains(expectedBranch),
                "Setup does not identify the Git-authoritative default branch");
        firstPushCommands = String.valueOf(browser.evaluate("document.querySelector('[data-setup=\"new\"]').textContent"));
        require(firstPushCommands.contains(cloneUrl) && firstPushCommands.contains("refs/heads/"),
                "Instructions omitted the advertised URL or exact unborn ref");
        existingPushCommands = String.valueOf(browser.evaluate("document.querySelector('[data-setup=\"existing\"]').textContent"));
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-setup=\"existing\"]')")),
                "Existing local repositories have no push instructions");
    }

    @Then("native Git protocol v2 lists no refs and clones the unborn branch advertised by the server")
    public void discoverUnbornBranchOverSsh() throws Exception {
        var environment = new HashMap<>(gitEnvironment());
        environment.put("GIT_CONFIG_NOSYSTEM", "1");
        environment.put("GIT_CONFIG_GLOBAL", "/dev/null");
        require(runAt(List.of("git", "-c", "protocol.version=2", "ls-remote", "--symref", cloneUrl),
                environment, directory).isBlank(), "An empty repository listed a ref or failed Git ls-remote");
        require(runAt(List.of("git", "-c", "protocol.version=2", "ls-remote", "--heads", cloneUrl, "work-*"),
                environment, directory).isBlank(), "A filtered Git listing invented a matching ref");

        Path clone = directory.resolve("empty-v2-clone");
        runAt(List.of("git", "-c", "protocol.version=2", "-c", "init.defaultBranch=client-default", "clone", cloneUrl, clone.toString()),
                environment, directory);
        require(("refs/heads/" + expectedBranch).equals(runAt(List.of("git", "symbolic-ref", "HEAD"), environment, clone).strip()),
                "The empty clone used the local default instead of the symbolic HEAD advertised by the server");
        require(runAt(List.of("git", "rev-list", "--all"), environment, clone).isBlank(), "The empty clone contains a commit");
    }

    @Then("Code and setup commands remain usable with keyboard and at a narrow viewport")
    public void narrowOnboarding() throws Exception {
        browser.setViewport(390, 844, true);
        browser.evaluate("document.querySelector('.planned-toolbar-scroll').scrollLeft = document.querySelector('.planned-toolbar-scroll').scrollWidth");
        browser.physicalClick("document.querySelector('.repository-clone summary')", "Mobile Code");
        browser.waitForExpression("document.querySelector('.repository-clone').open", "mobile clone panel");
        require(Boolean.TRUE.equals(browser.evaluate("(() => { const box=document.querySelector('.clone-panel').getBoundingClientRect(); return box.left>=0 && box.right<=innerWidth && box.top>=0 && box.bottom<=innerHeight && document.documentElement.scrollWidth<=document.documentElement.clientWidth; })()")),
                "Mobile clone panel escapes the viewport");
        browser.screenshot(Path.of("/tmp/magrathea-first-push-mobile.png"));
        browser.evaluate("document.querySelector('.repository-clone summary').focus()");
        browser.pressKey("Escape", "Escape", 27);
        browser.waitForExpression("!document.querySelector('.repository-clone').open", "keyboard close");
        browser.pressEnter();
        browser.waitForExpression("document.querySelector('.repository-clone').open", "keyboard open");
        browser.pressKey("Escape", "Escape", 27);
        browser.physicalClick("document.querySelector('[data-copy=\"setup-new\"]')", "Copy setup commands");
        browser.waitForExpression("document.querySelector('[data-copy=\"setup-new\"]').nextElementSibling.textContent === 'Copied'", "setup clipboard completion");
        require(firstPushCommands.equals(browser.evaluate("navigator.clipboard.readText()")), "Setup copy changed executable commands");
        browser.setViewport(1440, 900, false);
    }

    Map<String, String> gitEnvironment() {
        return Map.of("GIT_SSH_COMMAND", "ssh -F /dev/null -o BatchMode=yes -o IdentitiesOnly=yes -o StrictHostKeyChecking=yes -o UserKnownHostsFile="
                + directory.resolve("known_hosts") + " -i " + directory.resolve("client-key"),
                "GIT_AUTHOR_NAME", "Development Operator", "GIT_AUTHOR_EMAIL", "operator@example.test",
                "GIT_COMMITTER_NAME", "Development Operator", "GIT_COMMITTER_EMAIL", "operator@example.test",
                "GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1");
    }

    @When("the operator executes the displayed {string} instructions with {string} using a registered SSH key")
    public void firstPush(String workflow, String localOrigin) throws Exception {
        Path local = directory.resolve("sandbox");
        if (workflow.equals("existing")) {
            pushExistingProject(local, localOrigin.equals("a tracked origin"));
        } else {
            runAt(List.of("sh", "-eu", "-c", firstPushCommands), gitEnvironment(), directory);
        }
        pushedCommit = runAt(List.of("git", "rev-parse", "HEAD"), gitEnvironment(), local).strip();
        require(pushedCommit.matches("[0-9a-f]{40}"), "Displayed commands did not create a commit");
    }

    private void pushExistingProject(Path local, boolean trackedOrigin) throws Exception {
        var environment = gitEnvironment();
        runAt(List.of("git", "init", "--initial-branch=local-work", local.toString()), environment, directory);
        Path readme = local.resolve("README.md");
        Files.writeString(readme, "# Existing project\n");
        runAt(List.of("git", "add", "README.md"), environment, local);
        runAt(List.of("git", "commit", "-m", "Existing local commit"), environment, local);

        Path originalOrigin = directory.resolve("previous-origin.git");
        Path config = local.resolve(".git/config");
        String originalTip = null;
        byte[] originalConfig = null;
        if (trackedOrigin) {
            runAt(List.of("git", "init", "--bare", "--initial-branch=local-work", originalOrigin.toString()), environment, directory);
            runAt(List.of("git", "remote", "add", "origin", originalOrigin.toString()), environment, local);
            runAt(List.of("git", "push", "--set-upstream", "origin", "local-work"), environment, local);
            originalTip = runAt(List.of("git", "rev-parse", "HEAD"), environment, local).strip();
            originalConfig = Files.readAllBytes(config);
            Files.writeString(readme, "# Existing project with a newer local commit\n");
            runAt(List.of("git", "commit", "-am", "Keep existing origin behind"), environment, local);
        }

        browser.physicalClick("document.querySelector('[data-copy=\"setup-existing\"]')", "Copy existing-project push commands");
        browser.waitForExpression("document.querySelector('[data-copy=\"setup-existing\"]').nextElementSibling.textContent === 'Copied'",
                "The existing-project commands were copied");
        String copied = String.valueOf(browser.evaluate("navigator.clipboard.readText()"));
        require(existingPushCommands.equals(copied), "The existing-project clipboard command differed from the displayed command");
        runAt(List.of("sh", "-eu", "-c", copied), environment, local);
        require("local-work".equals(runAt(List.of("git", "branch", "--show-current"), environment, local).strip()),
                "Existing repository instructions renamed the local branch");
        if (trackedOrigin) {
            require(Arrays.equals(originalConfig, Files.readAllBytes(config)), "The push modified the existing origin or upstream configuration");
            require(originalTip.equals(runAt(List.of("git", "--git-dir=" + originalOrigin, "rev-parse", "refs/heads/local-work"),
                    environment, directory).strip()), "The push advanced the original origin");
        } else {
            require(cloneUrl.equals(runAt(List.of("git", "remote", "get-url", "origin"), environment, local).strip()),
                    "The existing-project instructions did not configure origin on a project without one");
        }
        String upstream = runAt(List.of("git", "rev-parse", "--symbolic-full-name", "@{upstream}"), environment, local).strip();
        require(("refs/remotes/origin/" + (trackedOrigin ? "local-work" : expectedBranch)).equals(upstream),
                "The existing project's upstream does not match the push workflow");
    }

    @Then("reloading shows the pushed README, exact file content, and commit history")
    public void browseFirstPush() throws Exception {
        String readme = Files.readString(directory.resolve("sandbox/README.md"));
        var treeResponse = get("/api/repositories/" + repositoryId + "/tree");
        require(treeResponse.statusCode() == 200, "Pushed tree unavailable: " + treeResponse.body());
        Files.writeString(Path.of("/tmp/magrathea-first-push-tree.json"), treeResponse.body());
        Files.writeString(Path.of("/tmp/magrathea-first-push-refs.json"), get("/api/repositories/" + repositoryId + "/refs?branchLimit=1&tagLimit=1").body());
        browser.reload();
        browser.waitForExpression("document.querySelector('[data-onboarding-state]')?.getAttribute('data-onboarding-state')==='populated'", "pushed ref discovery");
        browser.screenshot(Path.of("/tmp/magrathea-first-push-populated.png"));
        browser.waitForExpression("!!document.querySelector('[data-root-entry=\"README.md\"]')", "pushed file tree");
        browser.waitForExpression("!!document.querySelector('.repository-readme-content')", "pushed README");
        require(readme.equals(browser.evaluate("document.querySelector('.repository-readme-content').textContent")),
                "README does not show the pushed bytes");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-setup')")),
                "First-push instructions survived a real commit");
        browser.physicalClick("document.querySelector('[data-root-entry=\"README.md\"] a')", "README file");
        browser.waitForExpression("!!document.querySelector('.file-blob')", "exact file content");
        require(readme.equals(browser.evaluate("document.querySelector('.file-blob').textContent")),
                "Exact file view differs from Git content");
        browser.physicalClick("document.querySelector('[data-widget-id=\"commits-navigation\"]')", "Commits");
        browser.waitForText(pushedCommit.substring(0, 12));
        browser.physicalClick("document.querySelector('.commit-object-link')", "Open exact commit");
        browser.waitForText(pushedCommit);
        require(get("/api/repositories/" + repositoryId + "/commits?ref=" + java.net.URLEncoder.encode("refs/heads/" + expectedBranch, java.nio.charset.StandardCharsets.UTF_8)).body().contains(pushedCommit),
                "Browser history does not correspond to the actual pushed commit");
        require(browser.requests().stream().filter(request -> request.pathAndQuery().startsWith("/api/"))
                .noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent), "Onboarding injected web credentials");
    }

    @Then("a fresh clone through the displayed SSH URL contains that exact commit")
    public void clonePushedCommit() throws Exception {
        run(List.of("git", "clone", cloneUrl, directory.resolve("verified-clone").toString()), gitEnvironment());
        require(pushedCommit.equals(runAt(List.of("git", "rev-parse", "HEAD"), Map.of(), directory.resolve("verified-clone")).strip()),
                "A fresh clone did not retrieve the browser-displayed commit");
        require(Files.readString(directory.resolve("sandbox/README.md"))
                .equals(Files.readString(directory.resolve("verified-clone/README.md"))), "Clone changed README content");
    }

    @Then("history rejects shorthand and revision expressions instead of resolving them")
    public void exactHistoryRefs() throws Exception {
        for (String ref : List.of("HEAD", expectedBranch, "refs/heads/" + expectedBranch + "~0", "refs/tags/release")) {
            var response = get("/api/repositories/" + repositoryId + "/commits?ref="
                    + java.net.URLEncoder.encode(ref, java.nio.charset.StandardCharsets.UTF_8));
            require(response.statusCode() == 404
                            && response.body().contains("urn:magrathea-git:problem:resource-not-found")
                            && !response.body().contains(pushedCommit),
                    "History did not conceal an invalid branch expression: " + ref + " " + response.body());
        }
    }

    @Then("repository read revocation hides the clone affordance and rejects SSH reads")
    public void revokeRepositoryRead() throws Exception {
        removeCurrentRepositoryReadGrant();
        var denied = get("/api/repositories/" + repositoryId);
        require(denied.statusCode() == 404 && !denied.body().contains(cloneUrl), "Revocation disclosed clone metadata");
        for (String suffix : List.of("/tree", "/commits", "/file?commitId=" + pushedCommit + "&path=README.md")) {
            var readDenied = get("/api/repositories/" + repositoryId + suffix);
            require(readDenied.statusCode() == 403 || readDenied.statusCode() == 404, "Revoked repository content remained readable");
            require(!readDenied.body().contains(pushedCommit), "Denied response leaked repository content");
        }
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-clone') && !document.querySelector('.repository-setup')")),
                "Revocation left stale clone controls");
        runAt(List.of("sh", "-eu", "-c", "if git ls-remote '" + cloneUrl + "'; then exit 1; fi"), gitEnvironment(), directory);
    }

    void removeCurrentRepositoryReadGrant() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement("DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_READ'")) {
            statement.setString(1, administrator.toString());
            statement.setString(2, repositoryId);
            require(statement.executeUpdate() == 1, "No repository read grant was revoked");
        }
    }

    private Path hostedRepository() {
        return hostedRepository(UUID.fromString(repositoryId));
    }

    private Path hostedRepository(UUID id) {
        return context.getBean(works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter.class)
                .repositoryDirectory(id);
    }

    @When("the repository onboarding encounters {string}")
    public void onboardingCondition(String condition) throws Exception {
        switch (condition) {
            case "disabled SSH listener" -> {
                context.close();
                properties.put("magrathea.ssh-git.enabled", "false");
                context = application().run();
            }
            case "unavailable Git storage" -> Files.move(hostedRepository(),
                    directory.resolve("temporarily-unavailable.git"));
            case "unborn HEAD with an existing ref" -> {
                Path hosted = hostedRepository();
                try (var git = org.eclipse.jgit.api.Git.init().setDirectory(directory.resolve("seed").toFile()).call()) {
                    Files.writeString(directory.resolve("seed/README.md"), "# Existing ref\n");
                    git.add().addFilepattern("README.md").call();
                    git.commit().setMessage("Existing branch").setAuthor("Operator", "operator@example.test").call();
                    runAt(List.of("git", "push", "ssh://git@127.0.0.1:" + sshPort + "/~/development/testing/sandbox.git", "HEAD:refs/heads/existing"),
                            gitEnvironment(), directory.resolve("seed"));
                }
            }
            default -> throw new IllegalArgumentException(condition);
        }
        browser.reload();
    }

    @Then("onboarding reports {string} without invented clone or empty-state facts")
    public void onboardingBoundary(String outcome) throws Exception {
        if (outcome.equals("no empty repository setup")) {
            browser.waitForExpression("document.querySelector('[data-onboarding-state]')?.getAttribute('data-onboarding-state')==='populated'",
                    "nonempty repository state");
        } else {
            browser.waitForText(outcome);
        }
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-setup]')")), "Unavailable or nonempty repository offered first-push commands");
        if (outcome.equals("Repository state unavailable")) {
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-repository-ref]')")),
                    "Unavailable Git state retained a stale default branch");
        }
        if (outcome.equals("SSH clone unavailable")) {
            require(!get("/api/repositories/" + repositoryId).body().contains("clone-ssh"), "Disabled SSH advertised a clone URI");
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.clone-url')")), "Disabled SSH invented a URL");
        }
    }

    private RepositorySnapshotObjectJourney snapshotObjects;

    @When("native Git publishes two versions of a file in a nested directory")
    public void seedSnapshotObjects() throws Exception {
        snapshotObjects = new RepositorySnapshotObjectJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("snapshot-object-seed"));
        snapshotObjects.seed();
    }

    @Then("a nonexistent path remains missing and the exact tracked file is readable")
    public void checkReadableSnapshotObjects() throws Exception { snapshotObjects.checkInitialRead(); }

    @When("the tracked blob becomes unavailable and the branch moves to the other version")
    public void loseSnapshotBlob() throws Exception { snapshotObjects.loseBlobAndAdvance(); }

    @Then("the file reports the object failure safely and keyboard retry restores the pinned file")
    public void retrySnapshotBlob() throws Exception { snapshotObjects.retryFile(); }

    @When("the tracked directory tree becomes unavailable")
    public void loseSnapshotTree() throws Exception { snapshotObjects.loseTree(); }

    @Then("the directory reports the object failure and keyboard retry restores the pinned entries")
    public void retrySnapshotTree() throws Exception { snapshotObjects.retryTree(); }

    @Then("a file retry after READ is withdrawn conceals the previously unavailable object")
    public void denySnapshotObjectRetry() throws Exception { snapshotObjects.denyRetry(); }

    @When("the tracked blob is unavailable in Raw and the branch advances")
    public void loseRawSnapshot() throws Exception { snapshotObjects.loseRaw(); }

    @Then("the Raw retry opens the original Git bytes")
    public void retryRawSnapshot() throws Exception { snapshotObjects.retryRaw(); }

    @When("a download is requested while that selected blob is unavailable")
    public void failSnapshotDownload() throws Exception { snapshotObjects.failDownload(); }

    @Then("the preflight and ranged download report the object failure without attachment data")
    public void checkSnapshotDownloadProblem() throws Exception { snapshotObjects.checkDownloadProblem(); }

    @Then("keyboard retry downloads the original Git file and its byte range is available")
    public void retrySnapshotDownload() throws Exception { snapshotObjects.retryDownload(); }

    @Then("withdrawing READ before a failed download is retried conceals the object and sends no bytes")
    public void denySnapshotDownload() throws Exception { snapshotObjects.denyDownloadRetry(); }

    @When("the archive fixture captures a required file and an excluded file before the branch advances")
    public void publishArchiveObjectFixture() throws Exception {
        snapshotObjects = new RepositorySnapshotObjectJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("snapshot-object-seed"));
        snapshotObjects.seedArchive();
        attachmentRecovery = new RepositoryAttachmentRecoveryJourney(browser, origin, repositoryId,
                snapshotObjects.capturedCommit(), hostedRepository(), directory, data.resolve("namespace-catalog.sqlite"));
    }

    @Then("native Git and both download formats retain the original export rules when an excluded object is absent")
    public void retainArchiveExclusions() throws Exception { snapshotObjects.checkExcludedArchiveObject(); }

    @When("the required blob becomes unavailable during an archive preflight")
    public void failArchiveObjectRead() throws Exception {
        attachmentRecovery.failSourceObject(snapshotObjects.archiveDirectory(), snapshotObjects.requiredArchiveObject());
    }

    @Then("ZIP and TAR.GZ offer the exact retry and download only after the required object is restored")
    public void retryArchiveObjectRead() throws Exception { attachmentRecovery.retrySourceObjects(); }

    @Then("an unavailable tree also reports the object failure before any archive is sent")
    public void checkMissingArchiveTree() throws Exception { snapshotObjects.checkMissingArchiveTree(); }

    @Then("an archive request after READ is withdrawn discloses no object state or attachment")
    public void denyArchiveObjectRead() throws Exception { snapshotObjects.denyArchives(); }

    @When("an archive fixture applies root, ancestor and local attributes to a captured directory")
    public void publishUnavailableArchiveAttributesFixture() throws Exception {
        snapshotObjects = new RepositorySnapshotObjectJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("snapshot-object-seed"));
        snapshotObjects.seedArchiveAttributeFaults();
        attachmentRecovery = new RepositoryAttachmentRecoveryJourney(browser, origin, repositoryId,
                snapshotObjects.capturedCommit(), hostedRepository(), directory, data.resolve("namespace-catalog.sqlite"));
    }

    @Then("the scoped archives match native Git and keep their exclusions after the branch advances")
    public void confirmScopedArchiveRules() throws Exception { snapshotObjects.checkScopedArchiveAttributes(); }

    @When("native Git can produce an archive with a missing applicable attributes blob")
    public void failOnUnavailableAttributes() throws Exception { snapshotObjects.failScopedArchiveAttributes(); }

    @Then("ZIP and TAR.GZ withhold the incomplete export and retry the same selection after restoration")
    public void retryWithRestoredArchiveAttributes() throws Exception {
        attachmentRecovery.retryMissingArchiveAttributes(snapshotObjects.archiveDirectory(), snapshotObjects.scopedArchiveAttributeObject());
    }

    @Then("missing attributes outside the scoped directory and its ancestors leave the scoped archives available")
    public void checkUnrelatedArchiveRules() throws Exception { snapshotObjects.checkUnrelatedArchiveAttributes(); }

    private DirectoryJourney directories;

    @When("Git records regular executable and symlink entries beneath a nested directory")
    public void prepareFileAffordances() throws Exception {
        directories = new DirectoryJourney(this, hostedRepository(), directory.resolve("directory-seed.git"), browser, origin, repositoryId);
        directories.publishFileAffordanceFixture();
    }

    @Then("the repository and directory advertise the exact regular-file read but no ordinary file link for a symlink")
    public void advertiseDirectoryFile() throws Exception { directories.checkAdvertisedFile(); }

    private SymlinkJourney symbolicLinks;
    private CodeSearchJourney codeSearch;

    @When("Git records literal text matches, a binary blob and a symbolic link at the selected commit")
    public void seedCodeSearch() throws Exception {
        codeSearch = new CodeSearchJourney(this, browser, directory, hostedRepository(), origin, repositoryId);
        codeSearch.seed();
    }

    @When("a searchable commit has individually stored Git objects and an available later branch tip")
    public void seedSearchObjectFaults() throws Exception {
        codeSearch = new CodeSearchJourney(this, browser, directory, hostedRepository(), origin, repositoryId);
        codeSearch.seedObjectFaults();
    }

    @Then("a missing subtree stops both searches and the filename retry restores the exact query after the branch advances")
    public void recoverFilenameSearchTree() throws Exception { codeSearch.recoverFileSearchTree(); }

    @Then("a missing source blob stops code search and leaves the filename search available")
    public void recoverCodeSearchBlob() throws Exception { codeSearch.recoverCodeSearchBlob(); }

    @Then("empty search results and unknown commits have distinct outcomes")
    public void checkMissingSearchSelections() throws Exception { codeSearch.checkMissingSelections(); }

    @Then("a denied retry conceals the unavailable search objects and the matching results")
    public void denySearchObjectRetry() throws Exception { codeSearch.denyObjectRetry(); }

    @Then("the matching paths and line numbers agree with native fixed-string Git search")
    public void verifyCodeSearchMatches() throws Exception { codeSearch.verifyMatches(); }

    @Then("the browser opens a matching line beyond the ordinary file preview limit after a branch update")
    public void browseCodeSearchResult() throws Exception { codeSearch.browse(); }

    @Then("code search distinguishes an exhaustive empty result from match and work limits")
    public void verifyCodeSearchLimits() throws Exception { codeSearch.verifyLimits(); }

    @Then("invalid requests and revoked READ disclose no matching lines")
    public void verifyCodeSearchAdmission() throws Exception { codeSearch.verifyAdmission(); }

    @When("the selected commit has matching text inside and outside a directory with a literal path")
    public void seedScopedCodeSearch() throws Exception {
        codeSearch = new CodeSearchJourney(this, browser, directory, hostedRepository(), origin, repositoryId);
        codeSearch.seedPathScope();
    }

    @Then("scoped code search agrees with native Git for a directory and a file and ignores unrelated work")
    public void verifyScopedCodeSearch() throws Exception { codeSearch.verifyScopedMatches(); }

    @Then("the no-login directory and file views open searches with the captured path")
    public void openScopedCodeSearch() throws Exception { codeSearch.openScopedSearch(); }

    @When("the selected branch advances beyond the captured search")
    public void advanceScopedCodeSearch() throws Exception { codeSearch.advanceScopedSearch(); }

    @Then("reload and direct navigation preserve the search scope and open the original matching line")
    public void restoreScopedCodeSearch() throws Exception { codeSearch.restoreScopedSearch(); }

    @Then("invalid or unauthorized scopes disclose no matches")
    public void verifyScopedCodeSearchAdmission() throws Exception { codeSearch.denyScopedSearch(); }

    @When("a literal Git directory contains whole words, substrings, and punctuation")
    public void seedWholeWordSearch() throws Exception {
        codeSearch = new CodeSearchJourney(this, browser, directory, hostedRepository(), origin, repositoryId);
        codeSearch.seedWholeWords();
    }

    @Then("the captured whole-word search agrees with native Git and discloses a bounded window")
    public void verifyWholeWordSearch() throws Exception { codeSearch.verifyWholeWords(); }

    @Then("the browser keeps the draft through namespace loading and restores the captured whole-word search after the branch advances")
    public void browseWholeWordSearch() throws Exception { codeSearch.browseWholeWords(); }

    @Then("invalid matching modes and revoked READ disclose no matching lines")
    public void verifyWholeWordSearchAdmission() throws Exception { codeSearch.denyWholeWords(); }

    @When("the captured tree contains matching filenames in a literal folder and unrelated paths")
    public void seedScopedFileFinder() throws Exception {
        codeSearch = new CodeSearchJourney(this, browser, directory, hostedRepository(), origin, repositoryId);
        codeSearch.seedFilenameScope();
    }

    @Then("the scoped filename finder agrees with native Git and reads only admitted tree inputs")
    public void verifyScopedFileFinder() throws Exception { codeSearch.verifyFilenameScope(); }

    @Then("the directory finder preserves the literal scope after branch movement and can search the entire captured tree")
    public void browseScopedFileFinder() throws Exception { codeSearch.browseFilenameScope(); }

    @Then("invalid or unauthorized filename scopes disclose no matches")
    public void denyScopedFileFinder() throws Exception { codeSearch.denyFilenameScope(); }

    private FileFinderPagingJourney fileFinderPaging;

    @When("a captured Git folder has three pages of exact, prefix and substring filename matches")
    public void seedFileFinderPaging() throws Exception {
        fileFinderPaging = new FileFinderPagingJourney(this, browser, directory, origin, repositoryId, hostedRepository());
        fileFinderPaging.seed();
    }

    @Then("ranked filename windows enumerate the scoped Git paths exactly once in order")
    public void verifyFileFinderPaging() throws Exception { fileFinderPaging.verify(); }

    @Then("the finder restores a later matching page after the branch moves and opens its pinned file")
    public void browseFileFinderPaging() throws Exception { fileFinderPaging.browse(); }

    @Then("invalid, exhausted or denied filename pages disclose no matching paths")
    public void denyFileFinderPaging() throws Exception { fileFinderPaging.deny(); }

    @When("Git records relative, external, dangling and cyclic symbolic links at the selected commit")
    public void prepareSymlinkBrowsing() throws Exception {
        symbolicLinks = new SymlinkJourney(this, browser, origin, repositoryId, directory.resolve("revision-seed"));
        symbolicLinks.publish();
    }

    private FileSearchTypesJourney fileSearchTypes;

    @When("Git records a file, symbolic link and submodule with matching paths")
    public void publishFileSearchTypes() throws Exception {
        fileSearchTypes = new FileSearchTypesJourney(this, browser, origin, repositoryId, directory);
        fileSearchTypes.publish();
    }

    @Then("the file search ranks the typed Git entries together and advertises the proper detail for each")
    public void verifyFileSearchTypes() throws Exception { fileSearchTypes.verify(); }

    @Then("the browser opens symbolic link and submodule search matches at the original commit after their types change")
    public void browseFileSearchTypes() throws Exception { fileSearchTypes.browse(); }

    @Then("withdrawing read access conceals the typed matches")
    public void denyFileSearchTypes() throws Exception { fileSearchTypes.deny(); }

    @Then("the directory advertises the exact symbolic link and Git determines its in-tree destination")
    public void inspectPinnedSymlink() throws Exception { symbolicLinks.verify(); }

    @Then("the browser follows the same pinned destination after the branch advances")
    public void followPinnedSymlink() throws Exception { symbolicLinks.follow(); }

    @Then("external, dangling and cyclic targets offer no destination and revoking repository read conceals the symbolic link")
    public void verifySymlinkLimits() throws Exception { symbolicLinks.verifyLimits(); }

    @Then("the browser follows the selected file link and restores it after the branch advances")
    public void followDirectoryFile() throws Exception { directories.followAdvertisedFile(); }

    @Then("a missing or mismatched file link makes that directory entry inert")
    public void verifyInvalidDirectoryFile() { directories.concealInvalidFileLink(); }

    @Then("the previously advertised file link still requires current repository READ")
    public void verifyDirectoryFileAdmission() throws Exception {
        removeCurrentRepositoryReadGrant();
        directories.verifyFileLinkDenial();
    }


    @When("a published commit contains nested directories, an empty tree and more than one window of entries")
    public void publishNestedDirectories() throws Exception {
        directories = new DirectoryJourney(this, hostedRepository(), directory.resolve("directory-seed.git"), browser, origin, repositoryId);
        directories.publish();
    }

    @When("a published merge takes its directory entries from a second parent")
    public void publishDirectoryChanges() throws Exception {
        publishNestedDirectories();
        directories.publishLastChangesFixture();
    }

    @Then("the visible last changes match native Git for the root and later directory page")
    public void verifyDirectoryChanges() throws Exception { directories.verifyLastChanges(); }

    @Then("an unsupported history path leaves the directory and its other changes available")
    public void verifyDirectoryChangeCoverage() throws Exception { directories.verifyLastChangeCoverage(); }

    @Then("the browser opens the recorded last change and restores its pinned directory page after the branch moves")
    public void browseDirectoryChanges() throws Exception { directories.openLastChange(); }

    @Then("current read denial removes the entry changes and commit links")
    public void denyDirectoryChanges() throws Exception { directories.denyLastChanges(); }

    @Then("an unexpected Code root failure shows its logged reference and retries the captured revision after the branch moves")
    public void recoverInternalCodeRoot() throws Exception { directories.recoverUnexpectedRoot(data.resolve("namespace-catalog.sqlite")); }

    @Then("a failed initial revision read in Code shows its logged reference and retries without changing the captured tree")
    public void recoverCodeRevisionDiscovery() throws Exception { directories.recoverCodeRevisionDiscovery(data.resolve("namespace-catalog.sqlite")); }

    @Then("the same keyboard recovery in a pinned directory leaves its entries intact")
    public void recoverDirectoryRevisionDiscovery() throws Exception { directories.recoverDirectoryRevisionDiscovery(data.resolve("namespace-catalog.sqlite")); }

    @Then("a Git storage outage offers a revision retry without an error reference")
    public void recoverUnavailableRevisionDiscovery() throws Exception { directories.recoverUnavailableRevisionDiscovery(); }

    @Then("a denied initial revision retry clears the reference and conceals revision choices")
    public void denyRevisionDiscovery() throws Exception { directories.denyRevisionDiscovery(data.resolve("namespace-catalog.sqlite")); }

    @Then("an unexpected directory error shows its logged reference and retry restores the original continuation")
    public void recoverInternalDirectory() throws Exception { directories.recoverUnexpectedDirectory(data.resolve("namespace-catalog.sqlite")); }

    @Then("revoking repository READ before the directory retry removes the reference and entries")
    public void denyInternalDirectory() throws Exception { directories.denyUnexpectedDirectory(data.resolve("namespace-catalog.sqlite")); }

    @Then("each directory entry links to its canonical commit and each level lists only its immediate children")
    public void openNestedDirectory() throws Exception { directories.openNested(); }

    @When("the operator opens a file from its pinned directory after the branch moves")
    public void openPinnedFileAfterBranchMoves() throws Exception { directories.openPinnedFileAfterBranchMoves(); }

    @Then("the file keeps plain section labels and Code opens the root of the selected commit by keyboard")
    public void navigateFromSelectedFile() { directories.navigateFromSelectedFile(); }

    @Then("a storage outage is reported in the selected file panel while section labels stay plain on mobile")
    public void showFileOutageInSelectedFilePanel() throws Exception { directories.showFileOutageInSelectedFilePanel(); }

    @Then("the selected file shows its confirmed commit and keeps its actions in a dedicated view")
    public void showDedicatedFile() { directories.checkDedicatedFileView(); }

    @Then("a direct mobile visit reads the file without requesting repository overview data")
    public void visitDedicatedFileOnMobile() { directories.visitDedicatedFileOnMobile(); }

    @Then("the section links load their own commit and repository context")
    public void loadFileNavigationSections() throws Exception {
        grantIndependentReviewRead();
        directories.loadFileNavigationSections();
    }

    @When("storage becomes unavailable while reopening the file")
    public void reopenFileWithUnavailableStorage() throws Exception { directories.reopenFileWithUnavailableStorage(); }

    @Then("the file clears its confirmed commit until keyboard retry reads that same version again")
    public void recoverDedicatedFileRevision() { directories.recoverDedicatedFileRevision(); }

    @Then("the selected file shows its logged reference and keyboard retry confirms the same file after the branch moves")
    public void recoverInternalFile() throws Exception { directories.recoverUnexpectedFile(data.resolve("namespace-catalog.sqlite")); }

    @Then("revoking repository READ before the file retry clears its reference and file actions")
    public void denyInternalFile() throws Exception { directories.denyUnexpectedFile(data.resolve("namespace-catalog.sqlite")); }

    @When("the branch moves after the operator opens a nested directory")
    public void moveDirectoryBranch() throws Exception { directories.advance(); }

    @Then("the directory link, parent breadcrumb, file link and browser history still open the original Git trees")
    public void restoreNestedDirectory() throws Exception { directories.navigation(); }

    @Then("changing the revision keeps the directory path and reports its absence in the new commit")
    public void changeDirectoryRevision() { directories.changeRevision(); }

    @Then("on mobile empty, truncated and unavailable directories are distinguishable at that commit")
    public void checkDirectoryBounds() throws Exception { directories.bounds(); }

    @Then("a delayed directory response cannot replace a newer location")
    public void checkLateDirectory() { directories.delayed(); }

    @Then("reopening the directory after read revocation presents no entries")
    public void denyDirectory() throws Exception {
        removeCurrentRepositoryReadGrant();
        directories.denied();
    }

    @Then("directory pages cover the selected Git tree in order without duplicated or skipped entries")
    public void pageDirectory() throws Exception { directories.pages(); }

    @Then("copied continuations reopen the original window after the branch moves")
    public void reopenDirectoryPage() throws Exception { directories.reopenPage(); }

    @Then("root directories can also be paged and cursors for another path or revision are rejected")
    public void checkRootPagesAndScopedCursors() throws Exception { directories.rootPageAndInvalidCursors(); }

    @Then("there is no directory page after revoking current repository read access")
    public void denyDirectoryPage() throws Exception {
        removeCurrentRepositoryReadGrant();
        directories.deniedPage();
    }

    @Then("a missing pinned directory explains the absence without retaining entries or archive actions")
    public void explainMissingDirectory() { directories.explainMissingDirectory(); }

    @Then("a storage failure can be retried at the same directory page without changing browser history")
    public void retryDirectoryStorage() throws Exception { directories.retryDirectoryStorage(); }

    @Then("a ref change during a file read offers a safe retry without displaying the backend detail")
    public void explainRefChange() { directories.explainRefChange(); }

    @Then("retrying after read revocation clears the retry action and shows no file content")
    public void revokedReadRetry() throws Exception {
        removeCurrentRepositoryReadGrant();
        directories.revokedReadRetry();
    }

    @Then("a failed file tree root can be recovered using the keyboard")
    public void retryFileTreeRoot() throws Exception { directories.retryFileTreeRoot(); }

    @Then("retrying an expanded folder resumes its failed continuation with the rest of the tree intact")
    public void retryFileTreeContinuation() throws Exception { directories.retryFileTreeContinuation(); }

    @Then("a denied retry removes previously visible filenames and cancels outstanding child reads")
    public void denyFileTreeRetry() throws Exception {
        directories.prepareDeniedFileTreeRetry();
        removeCurrentRepositoryReadGrant();
        directories.checkDeniedFileTreeRetry();
    }

    @Then("the file tree root shows its logged reference and recovers the same revision by keyboard")
    public void recoverInternalFileTreeRoot() throws Exception { directories.recoverUnexpectedFileTreeRoot(data.resolve("namespace-catalog.sqlite")); }

    @Then("an unexpected folder error copies its logged reference and retries only that continuation")
    public void recoverInternalFileTreeFolder() throws Exception { directories.recoverUnexpectedFileTreeContinuation(data.resolve("namespace-catalog.sqlite")); }

    @Then("a denied retry clears the tree reference and cancels a pending child read")
    public void denyInternalFileTree() throws Exception { directories.denyUnexpectedFileTreeRetry(data.resolve("namespace-catalog.sqlite")); }

    @Then("retrying a temporarily unavailable file search restores the original query and commit with keyboard focus")
    public void retryFileSearch() throws Exception { directories.retryFileSearch(); }

    @Then("a late retry cannot overwrite the result of a newer file search")
    public void supersedeFileSearchRetry() throws Exception { directories.supersedeFileSearchRetry(); }

    @Then("retrying a file search after read revocation explains the denial and discloses no filenames")
    public void denyFileSearchRetry() throws Exception {
        directories.prepareDeniedFileSearchRetry();
        removeCurrentRepositoryReadGrant();
        directories.checkDeniedFileSearchRetry();
    }

    @Then("an unexpected file search error shows its logged reference and retries the original query after the branch moves")
    public void recoverInternalFileSearch() throws Exception { directories.recoverUnexpectedFileSearch(data.resolve("namespace-catalog.sqlite")); }

    @Then("a denied file search retry clears the reference and filenames while keeping the submitted query")
    public void denyInternalFileSearch() throws Exception { directories.denyUnexpectedFileSearch(data.resolve("namespace-catalog.sqlite")); }

    @Then("Go to file searches the captured Git paths and opens a matching file with the keyboard")
    public void findSelectedFile() throws Exception { directories.findFile(); }

    @Then("a mobile reader can reopen the search after the branch changes")
    public void reopenFileFinder() throws Exception { directories.reopenFinder(); }

    @Then("the file finder excludes directory rows and distinguishes no matches from result and work limits")
    public void checkFinderLimits() throws Exception { directories.finderLimits(); }

    @Then("invalid requests and revoked permission disclose no file matches")
    public void denyFileFinder() throws Exception {
        directories.invalidFinderRequests();
        removeCurrentRepositoryReadGrant();
        directories.deniedFinder();
    }

    @Then("the file tree loads only expanded folders and supports keyboard movement between levels")
    public void expandFileTree() { directories.expandFileTree(); }

    @Then("collapsed branches discard late replies and can be expanded again")
    public void collapsePendingFileTree() throws Exception { directories.collapsePendingTree(); }

    @Then("a mobile reader can page an expanded folder after branch movement and open the original file")
    public void checkMobileFileTree() throws Exception { directories.mobileTree(); }

    @Then("reopening the file tree after revoking repository read presents no filenames")
    public void denyFileTree() throws Exception {
        removeCurrentRepositoryReadGrant();
        directories.deniedFileTree();
    }

    private FileLineJourney fileLines;

    @When("a branch advances after recording multiline text, binary and empty source fixtures")
    public void prepareSourceLines() throws Exception {
        fileLines = new FileLineJourney(directory, hostedRepository(), origin, repositoryId, browser);
        fileLines.publish();
    }

    @Then("the pinned file shows accessible line numbers and preserves blank lines and escaped source text")
    public void inspectFileLines() { fileLines.checkGutter(); }

    @Then("the operator selects a keyboard line and a range without rereading the file and copies a link to the original commit")
    public void copyLineRange() { fileLines.selectAndCopy(); }

    @Then("a mobile reader opens the copied link and follows a line range across bounded source windows")
    public void restoreLineRange() throws Exception { fileLines.mobile(); }

    @Then("invalid, binary, empty and oversized selections offer no misleading line link")
    public void refusedLineLinks() { fileLines.invalidSelections(); }

    @Then("a copied line link requires current repository permission when reopened")
    public void revokedLineLinks() throws Exception {
        removeCurrentRepositoryReadGrant();
        fileLines.checkDenied();
    }

    private MarkdownFileHeadingJourney markdownHeadings;

    @When("native Git records a nested Markdown file with repeated headings across source windows")
    public void publishMarkdownHeadings() throws Exception {
        markdownHeadings = new MarkdownFileHeadingJourney(this, browser, origin, repositoryId,
                hostedRepository(), directory.resolve("markdown-file-headings"));
        markdownHeadings.publish();
    }

    @Then("the file outline exposes its real headings as distinct commit-pinned line links")
    public void checkMarkdownOutline() throws Exception { markdownHeadings.checkOutline(); }

    @When("the branch advances and the reader opens the later heading with the keyboard")
    public void openLaterMarkdownHeading() throws Exception { markdownHeadings.advanceAndOpen(); }

    @Then("the link focuses the original Git source line across reload and direct navigation")
    public void restoreMarkdownHeading() throws Exception { markdownHeadings.restore(); }

    @Then("the outline is absent from plain text and binary files")
    public void checkMarkdownOutlineScope() throws Exception { markdownHeadings.checkNonMarkdown(); }

    @Then("a Markdown source larger than the preview limit keeps all headings accessible in bounded windows")
    public void checkDenseMarkdownOutline() throws Exception { markdownHeadings.checkBoundedOutline(); }

    @Then("the saved Markdown line link requires current repository read permission")
    public void checkMarkdownHeadingAdmission() throws Exception { markdownHeadings.deny(); }

    @Then("the repository advertises an exact-commit raw file link and returns original UTF-8 bytes")
    public void checkRawBytes() throws Exception { fileDownloads.rawRepresentation(); }

    @Then("desktop and mobile show the selected Raw text as literal markup and can open the original plain-text response")
    public void openRawBytes() throws Exception { fileDownloads.rawInBrowser(); }

    @Then("binary, invalid UTF-8, unsafe paths and ambiguous raw requests return no file bytes")
    public void rejectRawBytes() throws Exception { fileDownloads.refusedRaw(); }

    @Then("the raw link requires current read permission when reopened")
    public void revokeRawBytes() throws Exception {
        removeCurrentRepositoryReadGrant();
        fileDownloads.revokedRaw();
    }

    @Then("a logged Raw failure shows its reference and retries the exact inert text in place")
    public void recoverUnexpectedRaw() throws Exception { fileDownloads.recoverUnexpectedRaw(data.resolve("namespace-catalog.sqlite")); }

    @Then("a typed Git outage in Raw can be retried from the file action without a log reference")
    public void recoverRawOutage() throws Exception { fileDownloads.recoverRawStorageFailure(); }

    @Then("binary and oversized Raw views explain their limits without retry actions")
    public void checkRawViewLimits() { fileDownloads.checkRawViewLimits(); }

    @Then("current READ revocation before Raw retry conceals text and clears the old actions")
    public void denyRawRetry() throws Exception { fileDownloads.denyRawRetry(data.resolve("namespace-catalog.sqlite"), this); }

    private ArchiveDownloadJourney archives;

    @When("a source fixture is pinned before its branch moves to different files")
    public void prepareArchiveSource() throws Exception {
        archives = new ArchiveDownloadJourney(directory, hostedRepository(), origin, repositoryId, browser);
        archives.publish();
    }

    @When("two Git commits have different archive exclusions, substitutions and nested overrides")
    public void publishArchiveAttributes() throws Exception {
        archives = new ArchiveDownloadJourney(directory, hostedRepository(), origin, repositoryId, browser);
        archives.publishAttributes();
    }

    @Then("ZIP and TAR.GZ exports agree with native Git at the captured commit and directory")
    public void verifyArchiveAttributes() throws Exception { archives.checkAttributes(); }

    @Then("an explicitly selected directory below an excluded ancestor exports no entries")
    public void verifyExcludedArchiveDirectory() throws Exception { archives.checkExcludedDirectory(); }

    @Then("the source archive substitutes the captured commit in the marked file")
    public void verifyArchiveSubstitution() throws Exception { archives.checkArchiveSubstitution(); }

    @Then("the development browser saves the attributed ZIP and TAR.GZ from the pinned views")
    public void saveAttributedArchives() throws Exception { archives.saveAttributedArchives(); }

    @Then("reopening an attributed archive after repository READ is revoked discloses no source")
    public void revokeAttributedArchive() throws Exception {
        removeCurrentRepositoryReadGrant();
        archives.checkAttributeRevocation();
    }

    @When("a Git source revision records visible and excluded submodules whose targets are absent")
    public void publishArchiveGitlinks() throws Exception {
        archives = new ArchiveDownloadJourney(directory, hostedRepository(), origin, repositoryId, browser);
        archives.publishGitlinks();
    }

    @Then("ZIP and TAR.GZ match native Git for submodule entries at the captured commit and directory")
    public void verifyArchiveGitlinks() throws Exception { archives.checkGitlinkArchives(); }

    @Then("the pinned browser views save the exact source ZIP and TAR.GZ")
    public void saveArchiveGitlinks() throws Exception { archives.saveGitlinkArchives(); }

    @Then("range requests and validators describe the same archives containing the recorded submodule")
    public void verifyArchiveGitlinkRanges() throws Exception { archives.checkGitlinkArchiveRanges(); }

    @Then("current repository READ is required for a full download or a resumed submodule archive")
    public void revokeArchiveGitlinks() throws Exception {
        removeCurrentRepositoryReadGrant();
        archives.revokeGitlinkArchives();
    }

    private RepositoryAttachmentRecoveryJourney attachmentRecovery;

    @Then("the file download preflight shows its logged reference and can retry the exact file")
    public void recoverFileAttachment() throws Exception {
        attachmentRecovery = new RepositoryAttachmentRecoveryJourney(browser, origin, repositoryId, archives.capturedCommit(),
                hostedRepository(), directory, data.resolve("namespace-catalog.sqlite"));
        attachmentRecovery.recoverFile();
    }

    @Then("the source ZIP and directory TAR preflights recover their original format and selection")
    public void recoverArchiveAttachments() throws Exception {
        attachmentRecovery.recoverArchives();
    }

    @Then("a typed Git outage can retry a file download without a log reference")
    public void recoverAttachmentStorage() throws Exception {
        attachmentRecovery.recoverStorageFailure();
    }

    @Then("revoking repository READ before retry clears the failed download actions without transferring bytes")
    public void denyAttachmentRetry() throws Exception {
        attachmentRecovery.denyRetry(this);
    }

    @Then("the authorized repository advertises a ZIP of the selected commit and directory with exact Git paths and bytes")
    public void inspectArchiveBytes() throws Exception { archives.checkArchives(); }

    @Then("the desktop Code view and mobile directory view save the requested source ZIP")
    public void downloadSourceArchives() throws Exception { archives.saveInBrowser(); }

    @Then("invalid, unsafe and over-budget archive requests return no attachment")
    public void rejectArchiveRequests() throws Exception {
        var other = send("/api/groups/" + subgroupId + "/repositories", "{\"name\":\"foreign-archive\"}", origin.toString());
        require(other.statusCode() == 201, "Could not create a foreign repository");
        String foreignRepository = tools.jackson.databind.json.JsonMapper.builder().build()
                .readTree(other.body()).path("repositoryId").asText();
        archives.rejectInvalid(foreignRepository);
    }

    @Then("reopening an archive after read revocation discloses no source files")
    public void revokeArchiveRequest() throws Exception {
        removeCurrentRepositoryReadGrant();
        archives.checkRevocation();
    }

    @Then("the authorized repository advertises a TAR.GZ with the exact Git paths, bytes and executable flag")
    public void inspectTarArchives() throws Exception { archives.checkTarArchives(); }

    @Then("Code and the mobile directory save source TAR.GZ alongside ZIP")
    public void downloadTarArchives() throws Exception { archives.saveTarInBrowser(); }

    @Then("excluded archive entries, bad selections and excessive source trees return no TAR attachment")
    public void rejectTarRequests() throws Exception { archives.rejectInvalidTar(); }

    @Then("reopening a TAR archive still requires current read permission")
    public void revokeTarArchives() throws Exception {
        removeCurrentRepositoryReadGrant();
        archives.checkTarRevocation();
    }

    @Then("HEAD and single byte ranges describe and reconstruct the exact compressed archive in either format")
    public void resumeSourceArchives() throws Exception { archives.checkResumedArchives(); }

    @Then("the development browser uses the original attachment URL for both archive formats")
    public void useNativeArchiveDownloads() throws Exception { archives.saveNativeArchives(); }

    @Then("invalid ranges, stale validators and archive limits are distinguished")
    public void refuseArchiveRanges() throws Exception { archives.checkArchiveRangeFailures(); }

    @Then("resumed archives and header-only requests require current read permission")
    public void revokeArchiveRanges() throws Exception {
        removeCurrentRepositoryReadGrant();
        archives.revokeArchiveRanges();
    }

    @When("Git publishes annotated, lightweight, and non-commit tags for a source archive fixture")
    public void prepareTagArchives() throws Exception {
        archives = new ArchiveDownloadJourney(directory, hostedRepository(), origin, repositoryId, browser);
        archives.publishTaggedSource();
    }

    @Then("the Tags page offers both source formats beside each captured commit tag")
    public void findTagArchiveActions() { archives.openTagInventory(); }

    @When("the commit tags move after the archive controls are displayed")
    public void moveTagArchiveRefs() throws Exception { archives.moveTags(); }

    @Then("the browser saves both complete archives from the original captured commit")
    public void saveTagArchives() throws Exception { archives.saveTagArchives(); }

    @Then("a late preflight cannot start a download after the tag results change")
    public void discardLateTagArchives() throws Exception { archives.discardLateTagDownload(); }

    @Then("archive requests still require current repository READ from the Tags page")
    public void revokeTagArchives() throws Exception {
        removeCurrentRepositoryReadGrant();
        archives.rejectRevokedTagDownload();
    }

    private FileDownloadJourney fileDownloads;

    @When("a published branch moves after recording text, binary, empty and oversized files")
    public void prepareDownloadFiles() throws Exception {
        fileDownloads = new FileDownloadJourney(directory, hostedRepository(), origin, repositoryId, browser);
        fileDownloads.publish();
    }

    @Then("the repository advertises a bounded download of an exact commit and file path")
    public void downloadAffordance() throws Exception { fileDownloads.checkAdvertisement(); }

    @Then("the selected file and download action are visible and Code opens the pinned listing on desktop and mobile")
    public void selectedDownloadAndPinnedListing() { fileDownloads.checkPlacementAndListing(); }

    @Then("the desktop and mobile file actions save the selected Git bytes including a file beyond the preview limit")
    public void downloadFilesInBrowser() throws Exception { fileDownloads.saveInBrowser(); }

    @Then("attachment responses preserve filenames and reject foreign objects, ambiguous selections and unsupported files")
    public void checkDownloadContract() throws Exception {
        var other = send("/api/groups/" + subgroupId + "/repositories", "{\"name\":\"foreign-file\"}", origin.toString());
        require(other.statusCode() == 201, "Could not create foreign repository");
        fileDownloads.checkResponses(tools.jackson.databind.json.JsonMapper.builder().build()
                .readTree(other.body()).path("repositoryId").asText());
    }

    @Then("revoking repository read denies an already open file download and clears the action on reload")
    public void rejectStaleDownload() throws Exception {
        removeCurrentRepositoryReadGrant();
        fileDownloads.checkRevocation();
    }

    @Then("a client can resume the original attachment using its strong validator and reconstruct the exact Git bytes")
    public void resumePinnedAttachment() throws Exception {
        fileDownloads.checkAdvertisement();
        fileDownloads.resumeAttachment();
    }

    @Then("the development browser saves a file above 1 MiB through its native download manager")
    public void saveLargeAttachment() throws Exception { fileDownloads.saveLargeInBrowser(); }

    @Then("invalid ranges and over-budget attachments reveal no partial file bytes")
    public void rejectAttachmentRanges() throws Exception { fileDownloads.invalidRanges(); }

    @Then("a resumed request still requires current repository read permission")
    public void denyResumeAfterRevocation() throws Exception {
        removeCurrentRepositoryReadGrant();
        fileDownloads.revokedResume();
    }

    private String selectedCommit;
    private String defaultCommit;
    private String selectedBlob;
    private String annotatedTag;
    private static final String SELECTED_README = "# Selected revision\n";
    private static final String SYMBOLIC_DEFAULT = "refs/heads/topic/reader's-choice";
    private boolean smallRevisionFixture;

    @When("the selected revision fits within one tree and history page")
    public void smallRevisionFixture() { smallRevisionFixture = true; }

    @When("Git contains distinct default and selected commits with branches and typed tags")
    public void seedRevisionChoices() throws Exception {
        Path seed = directory.resolve("revision-seed");
        try (var git = org.eclipse.jgit.api.Git.init().setDirectory(seed.toFile()).setInitialBranch("main").call()) {
            Files.writeString(seed.resolve("README.md"), SELECTED_README);
            Files.createDirectory(seed.resolve("docs"));
            Files.writeString(seed.resolve("docs/guide.txt"), "Selected guide\n");
            for (int index = 0; index < (smallRevisionFixture ? 2 : 70); index++) {
                Files.writeString(seed.resolve(String.format("entry-%02d.txt", index)), "Selected entry\n");
            }
            git.add().addFilepattern(".").call();
            for (int index = 0; index < (smallRevisionFixture ? 2 : 36); index++) {
                var commit = git.commit().setAllowEmpty(true).setMessage("Selected history " + index)
                        .setAuthor("Operator", "operator@example.test").call();
                selectedCommit = commit.name();
            }
            git.branchCreate().setName("topic/reader's-choice").call();
            git.tag().setName("selected-lightweight").setAnnotated(false).call();
            annotatedTag = git.tag().setName("selected-annotated").setMessage("Selected release")
                    .setTagger(new org.eclipse.jgit.lib.PersonIdent("Operator", "operator@example.test"))
                    .call().getObjectId().name();
            selectedBlob = git.getRepository().resolve("HEAD:README.md").name();
            try (var walk = new org.eclipse.jgit.revwalk.RevWalk(git.getRepository())) {
                git.tag().setName("blob-only").setAnnotated(false)
                        .setObjectId(walk.parseAny(org.eclipse.jgit.lib.ObjectId.fromString(selectedBlob))).call();
            }
            Files.writeString(seed.resolve("README.md"), "# Current default\n");
            git.add().addFilepattern("README.md").call();
            defaultCommit = git.commit().setMessage("Default moved on")
                    .setAuthor("Operator", "operator@example.test").call().name();
        }
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build();
                var hosted = new org.eclipse.jgit.api.Git(repository)) {
            hosted.fetch().setRemote(seed.toUri().toString()).setRefSpecs(
                    new org.eclipse.jgit.transport.RefSpec("+refs/heads/*:refs/heads/*"),
                    new org.eclipse.jgit.transport.RefSpec("+refs/tags/*:refs/tags/*")).call();
        }
        var refs = revisionJson("/refs?branchLimit=64&tagLimit=64");
        require(defaultCommit.equals(refs.path("defaultBranch").path("fullCommitOid").asText()),
                "Fixture did not publish the distinct default commit");
        require(refs.path("branches").path("items").size() == 2 && refs.path("tags").path("items").size() == 3,
                "Real ref discovery did not publish branch and typed tag choices");
    }

    private static final String COMMIT_JUMP_CONTROL = "[data-commit-jump]";
    private String codeBeforeCommitJump;

    @Then("an absent hash in the empty repository reports an unavailable commit")
    public void missingHashInEmptyRepository() {
        browser.waitForExpression("!!document.querySelector('[data-primary-column][data-onboarding-state=empty]')",
                "the repository starts with an unborn default branch");
        String missing = "f".repeat(40);
        submitCommitHash(missing);
        browser.waitForExpression("!!document.querySelector('[data-read-issue=missing]')"
                + " && !document.querySelector('.repository-readme-content')"
                + " && !document.querySelector('.repository-setup')", "the unavailable commit replaces empty repository setup");
        assertJumpLocation(missing);
    }

    @When("the operator returns from the missing commit to the empty Code page")
    public void returnFromEmptyHashLookup() {
        browser.back();
        browser.waitForExpression("location.hash === '#/repositories/" + repositoryId + "/code'"
                + " && !!document.querySelector('[data-primary-column][data-onboarding-state=empty]')",
                "Back restores the empty repository page");
    }

    @Then("the mobile operator can open the unlisted commit by its full hash")
    public void openUnlistedCommitByHash() throws Exception {
        var refs = revisionJson("/refs?branchLimit=64&tagLimit=64");
        require(!refs.toString().contains(selectedCommit), "Fixture still advertises the selected commit");
        browser.setViewport(390, 844, true);
        browser.reload();
        browser.waitForExpression("document.querySelector('.repository-readme-content')?.textContent==='# Current default\\n'",
                "default Code snapshot before the hash lookup");
        codeBeforeCommitJump = String.valueOf(browser.evaluate("location.hash"));
        var checkpoint = browser.markObservations();
        submitCommitHash(selectedCommit.toUpperCase(java.util.Locale.ROOT));
        waitSelectedReadme();
        assertJumpLocation(selectedCommit);
        var traffic = browser.observationsSince(checkpoint);
        require(traffic.responses().stream().anyMatch(response -> response.status() == 200
                && response.pathAndQuery().contains("/tree?commitId=" + selectedCommit)),
                "The hash did not use the real exact tree endpoint");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= document.documentElement.clientWidth")),
                "Commit selection overflowed the mobile viewport");
    }

    @Then("reload and browser history restore that exact revision")
    public void restoreCommitHashRoute() {
        browser.reload();
        waitSelectedReadme();
        assertJumpLocation(selectedCommit);
        browser.back();
        browser.waitForExpression("location.hash===" + jsonText(codeBeforeCommitJump)
                + " && document.querySelector('.repository-readme-content')?.textContent==='# Current default\\n'",
                "Back restores the original Code page");
        browser.forward();
        waitSelectedReadme();
        assertJumpLocation(selectedCommit);
        browser.physicalClick("document.querySelector('[data-root-entry=\"docs\"] a')", "selected commit directory");
        browser.waitForText("guide.txt");
        submitCommitHash(selectedCommit);
        waitSelectedReadme();
        assertJumpLocation(selectedCommit);
    }

    @Then("malformed hashes and revision expressions leave the current revision in place")
    public void rejectMalformedHashInput() {
        for (String invalid : List.of(selectedCommit.substring(0, 3), "HEAD", selectedCommit + "^")) {
            var checkpoint = browser.markObservations();
            submitCommitHash(invalid);
            assertJumpLocation(selectedCommit);
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + COMMIT_JUMP_CONTROL
                    + " input').checkValidity()")), "The browser accepted invalid hexadecimal object input");
            require(browser.observationsSince(checkpoint).requests().stream().noneMatch(
                    request -> request.pathAndQuery().matches(".*/tree(?:\\?.*)?")),
                    "Invalid input caused a new tree read");
        }
    }

    @Then("missing and non-commit objects never fall back to the default revision")
    public void missingCommitJumpDoesNotFallback() {
        for (String denied : List.of("0".repeat(40), selectedBlob, annotatedTag)) {
            var checkpoint = browser.markObservations();
            submitCommitHash(denied);
            browser.waitForExpression("!!document.querySelector('[data-read-issue=missing]')"
                    + " && !document.querySelector('.repository-readme-content')", "unavailable selected commit");
            assertJumpLocation(denied);
            require(browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 404
                    && response.pathAndQuery().contains("/tree?commitId=" + denied)), "Expected an exact 404 for the selected object");
            require(browser.observationsSince(checkpoint).requests().stream().noneMatch(
                    request -> request.pathAndQuery().matches(".*/tree(?:\\?.*)?")
                            && !request.pathAndQuery().contains("commitId=" + denied)),
                    "The browser tried the default tree after exact selection failed");
        }
    }

    @Then("revoked repository access conceals the selected revision and its hash control")
    public void revokedCommitJump() throws Exception {
        submitCommitHash(selectedCommit);
        waitSelectedReadme();
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure("/tree?commitId=" + selectedCommit, 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-readme-content')"
                + " && !document.querySelector('" + COMMIT_JUMP_CONTROL + "')")), "The revoked repository still exposed Code or hash entry");
    }

    @Then("the commit lookup agrees with Git on a unique object prefix and refuses other object kinds")
    public void resolveUniqueCommitPrefix() throws Exception {
        var detail = revisionJson("");
        var lookup = detail.path("_links").path("urn:magrathea-git:rel:commit-lookup");
        require(lookup.path("templated").asBoolean() && lookup.path("href").asText().equals(
                        origin + repositoryDetailRequest() + "/commit-lookup{?prefix}"),
                "Authorized repository detail must advertise the abbreviated commit lookup");
        String prefix = selectedCommit.substring(0, 12);
        require(nativeHostedGit("rev-parse", "--disambiguate=" + prefix).equals(selectedCommit),
                "Git must resolve the selected unlisted commit uniquely");
        var response = get(repositoryDetailRequest() + "/commit-lookup?prefix=" + prefix.toUpperCase(java.util.Locale.ROOT));
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "Expected an uncached exact commit selection, received " + response.statusCode()
                        + " with " + response.headers().firstValue("Cache-Control").orElse("no cache policy")
                        + " and " + response.body());
        var result = tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
        require(result.path("repositoryId").asText().equals(repositoryId) && result.path("commitId").asText().equals(selectedCommit),
                "Abbreviated lookup must return the full ID from native Git");
        for (String id : List.of(selectedBlob, annotatedTag)) {
            String objectPrefix = id.substring(0, 12);
            require(nativeHostedGit("rev-parse", "--disambiguate=" + objectPrefix).equals(id),
                    "The non-commit prefix must resolve to exactly one object");
            assertRevisionFailure("/commit-lookup?prefix=" + objectPrefix, 404);
        }
        String tree = nativeHostedGit("rev-parse", selectedCommit + "^{tree}");
        assertRevisionFailure("/commit-lookup?prefix=" + tree.substring(0, 12), 404);
        String missing = "0".repeat(12);
        require(nativeHostedGit("rev-parse", "--disambiguate=" + missing).isEmpty(), "The missing prefix fixture must be absent");
        assertRevisionFailure("/commit-lookup?prefix=" + missing, 404);
        for (String malformed : List.of("abc", "HEAD", prefix + "%5E", prefix + "&prefix=" + prefix)) {
            assertRevisionFailure("/commit-lookup?prefix=" + malformed, 400);
        }
    }

    @Then("a prefix shared by a commit and a blob discloses only ambiguity")
    public void rejectCommitPrefixCollision() throws Exception {
        String prefix = selectedCommit.substring(0, 4);
        Path blob = directory.resolve("prefix-collision");
        var digest = java.security.MessageDigest.getInstance("SHA-1");
        String objectId = null;
        for (int attempt = 0; attempt < 1_000_000; attempt++) {
            String content = "Abbreviation collision fixture " + attempt;
            String header = "blob " + content.length() + "\0";
            String hex = java.util.HexFormat.of().formatHex(digest.digest((header + content)
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
            if (hex.startsWith(prefix)) {
                Files.writeString(blob, content);
                objectId = nativeHostedGit("hash-object", "-w", blob.toString());
                require(objectId.equals(hex), "Native Git must store the colliding object");
                break;
            }
        }
        require(objectId != null, "Expected a real Git object with the same four-hex prefix");
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        var matches = nativeHostedGit("rev-parse", "--disambiguate=" + prefix).lines().toList();
        require(matches.containsAll(List.of(selectedCommit, objectId)), "Native Git must report both colliding types");
        var response = get(repositoryDetailRequest() + "/commit-lookup?prefix=" + prefix);
        require(response.statusCode() == 409 && response.body().contains("ambiguous-object-prefix")
                        && !response.body().contains(selectedCommit) && !response.body().contains(objectId),
                "The ambiguous object ID must withhold all candidates");
    }

    @Then("the browser keeps the current revision on ambiguity and opens a longer prefix at the full commit ID")
    public void browseAbbreviatedCommit() {
        browser.setViewport(390, 844, true);
        browser.reload();
        browser.waitForExpression("document.querySelector('.repository-readme-content')?.textContent==='# Current default\\n'",
                "default Code stays available before abbreviated lookup");
        var checkpoint = browser.markObservations();
        submitCommitHash(selectedCommit.substring(0, 4));
        browser.waitForText("Several Git objects match. Enter a longer commit hash.");
        require(Boolean.TRUE.equals(browser.evaluate("location.hash.endsWith('/code') && !location.hash.includes('/revision/')"
                        + " && document.activeElement === document.querySelector('[data-commit-jump] input')"
                        + " && document.querySelector('.repository-readme-content')?.textContent === '# Current default\\n'")),
                "The ambiguous prefix must retain both Code and keyboard focus");
        require(browser.observationsSince(checkpoint).requests().stream().noneMatch(
                request -> request.pathAndQuery().matches(".*/tree(?:\\?.*)?")), "Ambiguity must not trigger a tree read");
        submitCommitHash(selectedCommit.substring(0, 12).toUpperCase(java.util.Locale.ROOT));
        waitSelectedReadme();
        assertJumpLocation(selectedCommit);
        browser.reload();
        waitSelectedReadme();
        assertJumpLocation(selectedCommit);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The abbreviated lookup must fit the mobile viewport");
    }

    @Then("a fresh read denial conceals abbreviated commit lookups")
    public void denyAbbreviatedCommitLookup() throws Exception {
        removeCurrentRepositoryReadGrant();
        for (String prefix : List.of(selectedCommit.substring(0, 12), selectedCommit.substring(0, 4), "0".repeat(12))) {
            var response = get(repositoryDetailRequest() + "/commit-lookup?prefix=" + prefix);
            require(response.statusCode() == 403 && !response.body().contains(selectedCommit)
                            && !response.body().contains("ambiguous-object-prefix"), "Current denial must conceal all lookup outcomes");
        }
        browser.reload();
        browser.waitForText("Repository unavailable");
    }

    private void submitCommitHash(String value) {
        String selector = "'" + COMMIT_JUMP_CONTROL + " input'";
        browser.waitForExpression("!!document.querySelector('option[value=go-to-commit], [data-open-commit-jump]')",
                "the Go to commit control");
        browser.evaluate("""
                (() => {
                  if (!document.querySelector('[data-commit-jump]').hidden) return;
                  const option = document.querySelector('option[value=go-to-commit]');
                  if (option) {
                    const select = option.closest('select');
                    select.value = option.value;
                    select.dispatchEvent(new Event('change', { bubbles: true }));
                  } else {
                    document.querySelector('[data-open-commit-jump]').click();
                  }
                })()
                """);
        browser.waitForExpression("!!document.querySelector('[data-commit-jump]:not([hidden]) input')", "the commit hash field");
        browser.evaluate("(() => { const input=document.querySelector(" + selector
                + "); input.focus(); input.value=" + jsonText(value) + "; })()");
        browser.pressKey("Enter", "Enter", 13);
    }

    private void assertJumpLocation(String commitId) {
        require(String.valueOf(browser.evaluate("location.hash")).equals("#/repositories/" + repositoryId
                + "/revision/" + commitId + "/code"), "The hash lookup did not publish the canonical revision route");
    }

    private static String jsonText(String value) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(value);
    }

    private static final String REF_SEARCH_TERM = "z-find/naïve+'choice";

    @When("matching branches and tags lie outside the initial selector windows")
    public void seedRefsBeyondInitialWindow() throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            for (String prefix : List.of("refs/heads/", "refs/tags/")) {
                for (int index = 0; index < 65; index++) {
                    updateSearchFixtureRef(repository, prefix + String.format("a-window-%02d", index),
                            defaultCommit, org.eclipse.jgit.lib.RefUpdate.Result.NEW);
                }
                updateSearchFixtureRef(repository, prefix + REF_SEARCH_TERM, selectedCommit,
                        org.eclipse.jgit.lib.RefUpdate.Result.NEW);
            }
            updateSearchFixtureRef(repository, "refs/tags/" + REF_SEARCH_TERM + "-blob", selectedBlob,
                    org.eclipse.jgit.lib.RefUpdate.Result.NEW);
        }
    }

    private static void updateSearchFixtureRef(org.eclipse.jgit.lib.Repository repository, String ref,
            String objectId, org.eclipse.jgit.lib.RefUpdate.Result expected) throws Exception {
        var update = repository.updateRef(ref);
        update.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(objectId));
        require(update.update() == expected, "Could not write ref search fixture " + ref);
    }

    @When("native Git preserves more than 1024 remote-tracking refs alongside those branches and tags")
    public void seedRemoteTrackingRefsBeyondInventoryBound() throws Exception {
        seedRefWindow("refs/remotes/source/entry-", 1100);
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            updateSearchFixtureRef(repository, "refs/remotes/source/" + REF_SEARCH_TERM,
                    defaultCommit, org.eclipse.jgit.lib.RefUpdate.Result.NEW);
            updateSearchFixtureRef(repository, "refs/stash", defaultCommit, org.eclipse.jgit.lib.RefUpdate.Result.NEW);
        }
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        var remoteRefs = runAt(List.of("git", "--git-dir=" + hostedRepository(), "for-each-ref",
                "--format=%(refname)", "refs/remotes/"), gitEnvironment(), directory).lines().toList();
        require(remoteRefs.size() == 1101 && remoteRefs.contains("refs/remotes/source/" + REF_SEARCH_TERM),
                "Native Git did not retain the over-limit remote namespace and exact matching ref");
    }

    private void seedRefWindow(String prefix, int count) throws Exception {
        var commit = org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit);
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build();
                var objects = new org.eclipse.jgit.revwalk.RevWalk(repository)) {
            var batch = repository.getRefDatabase().newBatchUpdate();
            batch.setAtomic(true).disableRefLog();
            for (int index = 0; index < count; index++) {
                batch.addCommand(new org.eclipse.jgit.transport.ReceiveCommand(
                        org.eclipse.jgit.lib.ObjectId.zeroId(), commit, prefix + String.format("%04d", index)));
            }
            batch.execute(objects, org.eclipse.jgit.lib.NullProgressMonitor.INSTANCE);
            require(batch.getCommands().stream().allMatch(command ->
                    command.getResult() == org.eclipse.jgit.transport.ReceiveCommand.Result.OK),
                    "Could not materialize the full ref search fixture");
        }
    }

    @Then("ref search filters before applying each window and preserves typed Git targets")
    public void checkBoundedRefSearch() throws Exception {
        var unfiltered = revisionJson("/refs?branchLimit=64&tagLimit=64");
        require(!unfiltered.toString().contains(REF_SEARCH_TERM) && unfiltered.path("branches").path("hasMore").asBoolean()
                && unfiltered.path("tags").path("hasMore").asBoolean(), "Fixture did not place both refs beyond the windows");

        var result = revisionJson(refSearchPath(REF_SEARCH_TERM));
        var branches = result.path("branches").path("items");
        var tags = result.path("tags").path("items");
        require(REF_SEARCH_TERM.equals(result.path("query").asText()) && branches.size() == 1 && tags.size() == 2,
                "Git ref search did not find the exact matches outside the initial window");
        require(branches.get(0).path("fullRefName").asText().equals("refs/heads/" + REF_SEARCH_TERM)
                && branches.get(0).path("fullCommitOid").asText().equals(selectedCommit)
                && tags.get(0).path("fullRefName").asText().equals("refs/tags/" + REF_SEARCH_TERM)
                && tags.get(0).path("peeledType").asText().equals("commit")
                && tags.get(0).path("fullPeeledOid").asText().equals(selectedCommit)
                && tags.get(1).path("peeledType").asText().equals("blob")
                && tags.get(1).path("fullPeeledOid").asText().equals(selectedBlob),
                "Search lost exact ref identity, commit IDs or Git tag object types");
        String query = java.net.URLEncoder.encode(REF_SEARCH_TERM, java.nio.charset.StandardCharsets.UTF_8);
        var branchInventory = revisionJson("/branches?branchLimit=64&q=" + query);
        var tagInventory = revisionJson("/tags?tagLimit=64&q=" + query);
        require(branchInventory.path("branches").path("items").size() == 1
                        && branchInventory.path("branches").path("items").get(0).path("fullCommitOid").asText().equals(selectedCommit)
                        && tagInventory.path("tags").path("items").size() == 2
                        && tagInventory.path("tags").path("items").get(0).path("fullPeeledOid").asText().equals(selectedCommit),
                "The dedicated inventories did not select the same exact branch and tags");
        var common = revisionJson("/refs?branchLimit=2&tagLimit=3&q=a-window");
        require(common.path("branches").path("items").size() == 2 && common.path("branches").path("hasMore").asBoolean()
                && common.path("tags").path("items").size() == 3 && common.path("tags").path("hasMore").asBoolean()
                && common.path("branches").path("items").get(1).path("shortName").asText().equals("a-window-01"),
                "The Git ref search skipped its independent window limits or Git ref order");
        var empty = revisionJson(refSearchPath("not-present"));
        require(empty.path("branches").path("items").isEmpty() && empty.path("tags").path("items").isEmpty()
                && !empty.path("branches").path("hasMore").asBoolean() && !empty.path("tags").path("hasMore").asBoolean(),
                "A no-match ref query did not return empty complete windows");
        for (String invalid : List.of("", "%20", "main&q=main", "a".repeat(257))) {
            assertRevisionFailure("/refs?branchLimit=64&tagLimit=64&q=" + invalid, 400);
        }
    }

    @Then("the mobile operator can find the branch and open its pinned commit by keyboard")
    public void selectDiscoveredBranch() throws Exception {
        browser.setViewport(390, 844, true);
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-ref-search] input')", "mobile ref search");
        browser.evaluate("(() => { const input = document.querySelector('[data-ref-search] input');"
                + " input.focus(); input.value = " + tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(REF_SEARCH_TERM)
                + "; })()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForExpression("document.querySelectorAll('[data-ref-search] [data-ref-result]').length === 3",
                "branch and typed tag search results");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-ref-result][data-ref-kind=tags]:disabled') != null"
                + " && document.documentElement.scrollWidth <= document.documentElement.clientWidth")),
                "A non-commit result became actionable or the mobile viewport overflowed");
        browser.evaluate("document.querySelector('[data-ref-result][data-ref-kind=branches]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        waitSelectedReadme();
    }

    @When("the discovered branch moves after selection")
    public void moveDiscoveredBranch() throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            updateSearchFixtureRef(repository, "refs/heads/" + REF_SEARCH_TERM, defaultCommit,
                    org.eclipse.jgit.lib.RefUpdate.Result.FAST_FORWARD);
        }
    }

    @Then("the selected URL still opens the captured commit")
    public void reloadDiscoveredRevision() throws Exception {
        require(defaultCommit.equals(revisionJson(refSearchPath(REF_SEARCH_TERM)).path("branches").path("items")
                .get(0).path("fullCommitOid").asText()), "Fresh ref search did not observe the moved branch");
        browser.reload();
        waitSelectedReadme();
        require(String.valueOf(browser.evaluate("location.hash")).endsWith("/revision/" + selectedCommit + "/code"),
                "Selected link did not retain the earlier immutable commit");
    }

    @Then("the selected ref namespaces still enforce their own work bound")
    public void checkSelectedRefNamespaceBound() throws Exception {
        seedRefWindow("refs/tags/work-bound-", 1025);
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        String query = java.net.URLEncoder.encode(REF_SEARCH_TERM, java.nio.charset.StandardCharsets.UTF_8);
        for (String suffix : List.of(refSearchPath(REF_SEARCH_TERM), "/tags?tagLimit=64&q=" + query)) {
            var result = get("/api/repositories/" + repositoryId + suffix);
            require(result.statusCode() == 422
                            && result.body().contains("urn:magrathea-git:problem:repository-ref-limit-exceeded")
                            && !result.body().contains(selectedCommit) && !result.body().contains(defaultCommit),
                    "Excess tags exceeded the work bound without its typed failure");
        }
        var branches = revisionJson("/branches?branchLimit=64&q=" + query).path("branches").path("items");
        require(branches.size() == 1 && branches.get(0).path("fullCommitOid").asText().equals(defaultCommit),
                "Excess tags blocked the independent bounded branch inventory");
    }

    @Then("ref search requires current repository read permission")
    public void denyRevokedRefSearch() throws Exception {
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(refSearchPath(REF_SEARCH_TERM), 404);
    }

    private static final String PAGED_REF_TERM = "a-window";
    private String refSearchContinuation;

    @Then("ref search page links continue with independent ordered windows and no repeated matches")
    public void refSearchPaging() throws Exception {
        String first = "/refs?branchLimit=64&tagLimit=63&q=" + PAGED_REF_TERM;
        var initial = revisionJson(first);
        refSearchContinuation = refPageLink(initial, "next");
        require(!initial.path("_links").has("prev"), "Initial ref search advertised an earlier page");
        var next = revisionJson(refSearchContinuation);
        require(!next.path("_links").has("next"), "Terminal ref search advertised another page");
        for (String group : List.of("branches", "tags")) {
            int window = group.equals("branches") ? 64 : 63;
            require(initial.path(group).path("hasMore").asBoolean() && !next.path(group).path("hasMore").asBoolean(),
                    "Ref search did not retain each independent bound");
            var names = new java.util.ArrayList<String>();
            initial.path(group).path("items").forEach(item -> names.add(item.path("shortName").asText()));
            require(names.size() == window, "Initial ref window has the wrong size");
            next.path(group).path("items").forEach(item -> names.add(item.path("shortName").asText()));
            require(names.equals(java.util.stream.IntStream.range(0, 65).mapToObj(i -> String.format("a-window-%02d", i)).toList()),
                    "Ref pages repeated, skipped or reordered a matching name");
            require(revisionJson(refPageLink(next, "prev")).path(group).equals(initial.path(group)),
                    "Previous link did not restore the first window");
        }
        assertRevisionFailure(refSearchContinuation.replace("q=a-window", "q=z-find"), 409);
        assertRevisionFailure(refSearchContinuation.replace("branchLimit=64", "branchLimit=63"), 409);
        assertRevisionFailure(first + "&cursor=malformed", 400);
        assertRevisionFailure(refSearchContinuation.replace("&q=a-window", ""), 400);
        assertRevisionFailure(refSearchContinuation.replace("cursor=v1-1-", "cursor=v1-1023-"), 400);
        var sibling = send("/api/groups/" + subgroupId + "/repositories", "{\"name\":\"other-ref-search\"}", origin.toString());
        require(sibling.statusCode() == 201, "Could not create the isolated second repository");
        String other = tools.jackson.databind.json.JsonMapper.builder().build().readTree(sibling.body()).path("repositoryId").asText();
        var foreign = get("/api/repositories/" + other + refSearchContinuation);
        require(foreign.statusCode() == 409 && !foreign.body().contains("a-window-64"),
                "A cursor crossed repository identities");
    }

    @Then("moving a matching branch makes the earlier continuation stale")
    public void staleRefSearchPage() throws Exception {
        moveTerminalSearchRef();
        assertRevisionFailure(refSearchContinuation, 409);
    }

    private void moveTerminalSearchRef() throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            var update = repository.updateRef("refs/heads/a-window-64");
            update.setForceUpdate(true);
            update.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(selectedCommit));
            require(update.update() == org.eclipse.jgit.lib.RefUpdate.Result.FORCED, "Could not move the last branch after page one");
        }
    }

    @Then("the mobile operator can restart, page both ways and open an exact commit from the last page")
    public void browserRefSearchPaging() throws Exception {
        browser.setViewport(390, 844, true);
        browser.reload();
        submitPagedRefTerm();
        browser.waitForExpression("!!document.querySelector('[data-ref-page=next]')", "initial ref search continuation");
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            updateSearchFixtureRef(repository, "refs/heads/a-window-65", defaultCommit,
                    org.eclipse.jgit.lib.RefUpdate.Result.NEW);
        }
        activateRefPage("next");
        browser.waitForExpression("document.querySelector('[data-ref-search] [role=status]')?.textContent.includes('References changed')"
                + " && !document.querySelector('[data-ref-result]')", "stale continuation clears earlier results");
        submitPagedRefTerm();
        activateRefPage("next");
        browser.waitForExpression("document.querySelectorAll('[data-ref-result]').length===3"
                + " && !!document.querySelector('[data-ref-page=prev]') && !document.querySelector('[data-ref-page=next]')",
                "last branch and tag windows");
        activateRefPage("prev");
        browser.waitForExpression("document.querySelectorAll('[data-ref-result]').length===128"
                + " && !document.querySelector('[data-ref-page=prev]')", "previous ref page");
        activateRefPage("next");
        browser.waitForExpression("document.querySelector('[data-ref-result][data-ref-kind=branches]')?.textContent==='a-window-64'",
                "exact branch on the terminal page");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= document.documentElement.clientWidth")),
                "Paged search overflowed a mobile viewport");
        browser.evaluate("document.querySelector('[data-ref-result][data-ref-kind=branches]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        waitSelectedReadme();
        assertJumpLocation(selectedCommit);
    }

    @Then("following a ref search continuation requires current repository read permission")
    public void denyRefSearchContinuation() throws Exception {
        String currentLink = refPageLink(revisionJson(refSearchPath(PAGED_REF_TERM)), "next");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(currentLink, 404);
    }

    private static final String REF_SEARCH_REFERENCE = "[data-ref-search-error-reference]";
    private static final String REF_SEARCH_RETRY = "[data-ref-search-retry]";
    private static final String REF_SEARCH_STATUS = "document.querySelector('[data-ref-page-status]')";
    private static final String REF_SEARCH_RESULTS = "[data-ref-result], [data-ref-page]";

    @Then("an unexpected revision search failure shows its logged reference and keyboard retry restores the exact page")
    public void recoverUnexpectedRefSearch() throws Exception {
        browser.setViewport(390, 844, true);
        browser.reload();
        browser.allowClipboard(origin.toString());
        String request = failUnexpectedRefSearch();
        Object reference = browser.evaluate("document.querySelector('" + REF_SEARCH_REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + REF_SEARCH_REFERENCE + " button')", "Copy the search error reference");
        browser.waitForExpression("document.querySelector('" + REF_SEARCH_REFERENCE + " .copy-status')?.textContent==='Copied'",
                "The browser confirms the reference was copied");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "Copy changed the reference");
        recoverRefSearchPage(request);
    }

    @Then("a Git storage outage retries the same revision search page without an error reference")
    public void recoverUnavailableRefSearch() throws Exception {
        String request = prepareRefSearchContinuation();
        refSearchRecovery().failRead((String) browser.evaluate("location.href"), () -> activateRefPage("next"), request);
        refSearchRecovery().requireClearedReference(REF_SEARCH_REFERENCE);
        recoverRefSearchPage(request);
    }

    @Then("an invalidated revision search cursor requires a new search")
    public void restartFailedRefSearch() throws Exception {
        String request = failUnexpectedRefSearch();
        moveTerminalSearchRef();
        retryFailedRefSearch(request, 409, "References changed. Submit the search again to start at page 1.");
        submitPagedRefTerm();
        activateRefPage("next");
        checkTerminalRefSearch();
    }

    @Then("revoking repository READ before revision search retry clears the reference, results and earlier revision suggestions")
    public void concealFailedRefSearch() throws Exception {
        String request = failUnexpectedRefSearch();
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('#repository-revision optgroup')")),
                "Expected initially authorized revision suggestions");
        removeCurrentRepositoryReadGrant();
        retryFailedRefSearch(request, 404, "Repository references unavailable.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('#repository-revision optgroup')")),
                "Denied search retained earlier suggestions from the same repository ref read");
    }

    private String prepareRefSearchContinuation() throws Exception {
        submitPagedRefTerm();
        browser.waitForExpression(REF_SEARCH_STATUS + "?.textContent==='Page 1' && !!document.querySelector('[data-ref-page=next]')",
                "The first filtered branch and tag page");
        return "/api/repositories/" + repositoryId + refPageLink(revisionJson(refSearchPath(PAGED_REF_TERM)), "next");
    }

    private String failUnexpectedRefSearch() throws Exception {
        String request = prepareRefSearchContinuation();
        refSearchRecovery().failInternalRead((String) browser.evaluate("location.href"), () -> activateRefPage("next"),
                request, data.resolve("namespace-catalog.sqlite"), REF_SEARCH_REFERENCE, null);
        return request;
    }

    private RepositoryReadRecovery refSearchRecovery() {
        return new RepositoryReadRecovery(browser, hostedRepository(), "[data-ref-search]", "/refs", REF_SEARCH_RESULTS, REF_SEARCH_RETRY);
    }

    private void recoverRefSearchPage(String request) {
        var recovery = refSearchRecovery();
        recovery.recover(request, "(" + REF_SEARCH_STATUS + "?.textContent==='Page 2' ? " + REF_SEARCH_STATUS + " : null)");
        recovery.requireClearedReference(REF_SEARCH_REFERENCE);
        checkTerminalRefSearch();
    }

    private void checkTerminalRefSearch() {
        browser.waitForExpression(REF_SEARCH_STATUS + "?.textContent==='Page 2'"
                + " && document.querySelector('#ref-search-term')?.value==='a-window'"
                + " && document.querySelectorAll('[data-ref-result]').length===2"
                + " && document.querySelector('[data-ref-kind=branches]')?.textContent==='a-window-64'"
                + " && document.querySelector('[data-ref-kind=tags]')?.textContent==='a-window-64 · lightweight'",
                "Only the captured branch and tag return on page two");
    }

    private void retryFailedRefSearch(String request, int status, String message) {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + REF_SEARCH_RETRY + " button')", "Retry the exact revision search");
        browser.waitForText(message);
        require(browser.observationsSince(checkpoint).responses().stream()
                .anyMatch(reply -> request.equals(reply.pathAndQuery()) && reply.status() == status), "Retry did not reach Git or current READ");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('#ref-search-term')?.value==='a-window'"
                + " && !document.querySelector('" + REF_SEARCH_RESULTS + ", " + REF_SEARCH_REFERENCE + ", " + REF_SEARCH_RETRY + "')")),
                "Terminal retry did not preserve the term and clear the old result and recovery actions");
    }

    private void submitPagedRefTerm() {
        browser.waitForExpression("!!document.querySelector('#ref-search-term')", "ref search field");
        browser.evaluate("(() => { const input=document.querySelector('#ref-search-term');"
                + " input.focus(); input.value='a-window'; })()");
        browser.pressKey("Enter", "Enter", 13);
    }

    private void activateRefPage(String direction) {
        String button = "document.querySelector('[data-ref-page=" + direction + "]')";
        browser.waitForExpression("!!" + button, "ref page " + direction);
        browser.evaluate(button + ".focus()");
        browser.pressKey("Enter", "Enter", 13);
    }

    private String refPageLink(tools.jackson.databind.JsonNode body, String relation) {
        var link = URI.create(body.path("_links").path(relation).path("href").asText());
        require(origin.getAuthority().equals(link.getAuthority()) && origin.getScheme().equals(link.getScheme())
                && ("/api/repositories/" + repositoryId + "/refs").equals(link.getPath())
                && link.getRawQuery() != null && link.getRawQuery().contains("cursor="),
                "Missing or noncanonical ref search page link for " + relation);
        return "/refs?" + link.getRawQuery();
    }

    private String branchInventoryContinuation;
    private BranchReviewJourney branchReviews;
    private BranchProtectionJourney branchProtection;
    private BranchActivityJourney branchActivity;
    private TagProtectionJourney tagProtection;
    private RefInventoryRecoveryJourney refInventoryRecovery;
    private DefaultCodeRecoveryJourney defaultCodeRecovery;
    private CommitReferencesJourney commitReferences;
    private CommitHistoryRecoveryJourney commitHistoryRecovery;
    private CommitHistoryPagingJourney commitHistoryPaging;
    private CommitReviewJourney commitReviews;

    @Then("the recorded source, integrated source and published merge commit link to the same merged pull request")
    public void showPublishedCommitReviews() throws Exception {
        commitReviews = new CommitReviewJourney(this, browser, origin, data.resolve("pull-requests.sqlite"),
                repositoryId, administrator.toString(), defaultCommit, selectedCommit);
        webMerge.checkCommitAssociations(commitReviews);
    }

    @When("the inspected commit has multiple pages of recorded reviews with independent view grants")
    public void seedCommitReviewPages() throws Exception { commitReviews.seed(); }

    @When("Code Review holds multiple pages for the inspected commit and a review of an unrelated commit")
    public void seedCommitReviewRecovery() throws Exception {
        commitReviews = new CommitReviewJourney(this, browser, origin, data.resolve("pull-requests.sqlite"),
                repositoryId, administrator.toString(), defaultCommit, selectedCommit);
        commitReviews.seed();
    }

    @Then("temporary Code Review contention offers retry for the same commit and cursor while keeping its patch visible")
    public void interruptCommitReviewPage() throws Exception { commitReviews.interruptContinuation(); }

    @Then("retry restores the exact related reviews and moves keyboard focus to the results")
    public void recoverCommitReviewPage() { commitReviews.recoverContinuation(opening.reviewId()); }

    @Then("revoking view of the cursor before retry conceals only the related review page")
    public void denyCommitReviewRetry() throws Exception { commitReviews.denyContinuation(); }

    @Then("an unexpected related review failure shows its logged reference while preserving the commit patch")
    public void showInternalCommitReviewFailure() throws Exception { commitReviews.interruptWithInternalFailure(); }

    @Then("retry clears the commit error reference and restores the exact related reviews")
    public void recoverInternalCommitReviews() { commitReviews.recoverInternalFailure(opening.reviewId()); }

    @Then("revoking cursor access before an unexpected related review retry clears its reference and rows")
    public void denyInternalCommitReviewRetry() throws Exception { commitReviews.denyInternalRetry(); }

    @Then("the commit detail pages across only the viewable matching pull requests and opens their existing details")
    public void checkCommitReviewPages() throws Exception { commitReviews.checkPages(opening.reviewId()); }

    @Then("current review and repository grants govern every commit review continuation")
    public void checkCommitReviewRevocation() throws Exception {
        commitReviews.revokeReviewGrants();
        removeCurrentRepositoryReadGrant();
        commitReviews.checkCatalogRevocation();
    }

    @When("the inspected commit has nested annotated tags and more matching tags than one display window")
    public void publishCommitReferences() throws Exception {
        commitReferences = new CommitReferencesJourney(this, browser, hostedRepository(), origin, repositoryId, defaultCommit, selectedCommit);
        commitReferences.publish();
    }

    @Then("the authorized detail displays the bounded matching branches and recursively peeled tags for the exact commit")
    public void showCommitReferences() throws Exception { commitReferences.checkInitial(); }

    @When("a matching branch and tag move to the other commit")
    public void moveCommitReferences() throws Exception { commitReferences.move(); }

    @Then("reloading the original detail updates its references and preserves the selected parent and patch")
    public void reloadCommitReferences() throws Exception { commitReferences.checkReload(); }

    @Then("a tag moving away and back during capture cannot publish stale references")
    public void rejectConcurrentCommitReferences() throws Exception { commitReferences.checkConcurrentCapture(); }

    @Then("a Git reference bound preserves commit inspection while reporting unavailable references")
    public void reportUnavailableCommitReferences() throws Exception { commitReferences.checkRefBound(); }

    @Then("revoked repository READ conceals the inspected commit and its references")
    public void concealCommitReferences() throws Exception {
        removeCurrentRepositoryReadGrant();
        commitReferences.checkDenied();
    }

    @Then("keyboard retry recovers the same filtered branch and tag continuations after a Git outage")
    public void recoverRefInventories() throws Exception {
        refInventoryRecovery = refInventoryRecoveryFixture();
        refInventoryRecovery.recoverContinuedWindows();
    }

    @When("the final inventory branch and nested tag require distinct loose Git objects")
    public void seedRequiredInventoryObjects() throws Exception {
        refInventoryRecovery = refInventoryRecoveryFixture();
        refInventoryRecovery.seedObjectFaults();
    }

    @Then("an unavailable branch tip stops the active continuation and keyboard retry restores its exact window")
    public void recoverMissingBranchInventoryObject() throws Exception { refInventoryRecovery.recoverMissingBranchTip(); }

    @Then("an unavailable tag object or peeled commit stops only the inventory windows that need it")
    public void recoverMissingTagInventoryObjects() throws Exception { refInventoryRecovery.recoverMissingTagObjects(); }

    @Then("an unavailable default target is distinguished from an absent ref without affecting an independent tag view")
    public void checkMissingDefaultInventoryObject() throws Exception { refInventoryRecovery.checkDefaultAndAbsentRefs(); }

    @Then("revoking repository READ before retry conceals the failed Git input and its ref rows")
    public void denyMissingInventoryObjects() throws Exception { refInventoryRecovery.denyObjectRetry(); }

    @When("native Git publishes two non-main defaults with separate commit and tree objects")
    public void publishCodeDefaultRecoveryFixture() throws Exception {
        defaultCodeRecovery = new DefaultCodeRecoveryJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("revision-seed"));
        defaultCodeRecovery.publish();
    }

    @Then("a recorded default with a missing tip is unavailable while an unknown commit remains missing")
    public void distinguishMissingCodeDefault() throws Exception { defaultCodeRecovery.checkMissingTip(); }

    @Then("retrying initial revisions restores Code and its latest commit at the same captured default even if HEAD moves")
    public void recoverCodeAfterDefaultDiscovery() throws Exception {
        grantIndependentReviewRead();
        defaultCodeRecovery.recoverFromRevisions();
    }

    @Then("a root tree retry preserves its already selected Git commit and leaves revision discovery alone")
    public void recoverCapturedCodeTree() throws Exception { defaultCodeRecovery.recoverCapturedTree(); }

    @Then("a denied initial revision retry conceals unavailable Git content and its retry actions")
    public void denyCodeDefaultRecovery() throws Exception { defaultCodeRecovery.denyRetry(); }

    @When("initial Code recovers its captured commit while the symbolic default changes")
    public void recoverCodeForHistoryNavigation() throws Exception {
        grantIndependentReviewRead();
        defaultCodeRecovery.recoverInitialCode();
    }

    private void grantIndependentReviewRead() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("pull-requests.sqlite"));
                var statement = connection.prepareStatement("""
                        INSERT OR REPLACE INTO pull_request_read_permission(repository_id, principal_id, allowed)
                        VALUES (?, ?, 1)
                        """)) {
            statement.setString(1, repositoryId);
            statement.setString(2, administrator.toString());
            statement.executeUpdate();
        }
    }

    @Then("the recovered Code tab keeps its current address and its Commits link opens the captured history")
    public void openRecoveredCodeHistory() throws Exception { defaultCodeRecovery.openCapturedHistory(); }

    @Then("reload and direct navigation preserve the captured history while the default address follows HEAD")
    public void verifyRecoveredHistoryAddresses() throws Exception { defaultCodeRecovery.checkHistoryAddresses(); }

    @Then("reopening the recovered history after READ revocation conceals its commits")
    public void denyRecoveredHistory() throws Exception { defaultCodeRecovery.denyCapturedHistory(); }

    @When("an unavailable tag prevents initial ref discovery and HEAD moves after the readable Code root is captured")
    public void openFallbackCodeDuringHeadMove() throws Exception { defaultCodeRecovery.moveHeadAfterFallbackRoot(); }

    @Then("Code reads matching history at the captured root commit and advertises its exact link")
    public void verifyFallbackCodeHistory() throws Exception { defaultCodeRecovery.checkFallbackCode(); }

    @Then("retrying revision discovery updates the choices while preserving the captured Code and history")
    public void recoverFallbackCodeRefs() throws Exception { defaultCodeRecovery.recoverFallbackRefs(); }

    @Then("default Commits can still read Git history while the ref discovery and root reads fail independently")
    public void verifyIndependentDefaultHistory() throws Exception { defaultCodeRecovery.checkIndependentDefaultHistory(); }

    @When("a reader opens Commits after HEAD moves and before the original Code root finishes loading")
    public void switchToCommitsWhileCodeWaits() throws Exception { defaultCodeRecovery.openCommitsWhileCodeWaits(); }

    @Then("Commit history follows the current native default and the late root starts no dependent reads")
    public void verifySupersededCodeRoot() throws Exception { defaultCodeRecovery.checkSupersededCodeRoot(); }

    @Then("returning to Code opens one fresh tree and history at the current Git commit")
    public void returnToFreshCodeAfterHistory() throws Exception { defaultCodeRecovery.returnToFreshCode(); }

    private RefInventoryRecoveryJourney refInventoryRecoveryFixture() {
        return new RefInventoryRecoveryJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("revision-seed"), defaultCommit);
    }

    @Then("a recovered inventory rejects a changed tag window and lets the operator search again")
    public void discardStaleRecoveredInventory() throws Exception {
        refInventoryRecovery.failTagContinuation();
        moveInventoryTag("a-window-64", selectedCommit);
        refInventoryRecovery.checkStaleAndRestart(selectedCommit);
    }

    @Then("revoked repository READ conceals the inventory and clears retry actions")
    public void denyRecoveredInventory() throws Exception {
        refInventoryRecovery.failTagContinuation();
        removeCurrentRepositoryReadGrant();
        refInventoryRecovery.checkDenied();
    }

    @Then("Branches and Tags show the logged reference for an unexpected continuation failure and retry the exact page by keyboard with a target of at least 44 by 44 CSS pixels on mobile")
    public void recoverUnexpectedInventories() throws Exception {
        refInventoryRecovery = refInventoryRecoveryFixture();
        refInventoryRecovery.recoverUnexpectedContinuations(data.resolve("namespace-catalog.sqlite"));
    }

    @Then("retrying an unexpected tag failure rejects a stale cursor and allows a fresh search")
    public void discardStaleUnexpectedInventory() throws Exception {
        refInventoryRecovery.failUnexpectedTagContinuation(data.resolve("namespace-catalog.sqlite"));
        moveInventoryTag("a-window-64", selectedCommit);
        refInventoryRecovery.checkStaleAndRestart(selectedCommit);
    }

    @Then("retrying an unexpected tag failure after repository READ is revoked conceals results and the error reference")
    public void denyUnexpectedInventory() throws Exception {
        refInventoryRecovery.failUnexpectedTagContinuation(data.resolve("namespace-catalog.sqlite"));
        removeCurrentRepositoryReadGrant();
        refInventoryRecovery.checkDenied();
    }

    @When("the verified governance profile admits direct push to only one captured tag name")
    public void prepareTagProtection() throws Exception {
        branchProtection.changeTagBinding(true);
        tagProtection = new TagProtectionJourney(this, browser, branchProtection, origin, data, selectedCommit, repositoryId);
    }

    @Then("the authorized tag inventory distinguishes protection for exact tags that resolve to the same commit")
    public void checkTagProtection() throws Exception { tagProtection.checkPolicy(); }

    @Then("the mobile operator can inspect the tag policy and keep the exact Code link")
    public void browseTagProtection() { tagProtection.browse(); }

    @Then("direct push permission on a governed repository does not admit the VANILLA web tag commands")
    public void rejectGovernedVanillaTagCommand() throws Exception {
        grantGovernedPush();
        tagProtection.refuseVanillaCommand();
    }

    @When("the verified governance profile withdraws the tag rule without moving Git refs")
    public void withdrawTagProtectionRule() throws Exception { branchProtection.changeTagBinding(false); }

    @Then("the same tag continuation reports the new policy")
    public void checkTagProtectionBinding() throws Exception { tagProtection.checkBindingChange(); }

    @Then("unavailable governance and revoked repository READ cannot disclose verified tag protection")
    public void denyTagProtection() throws Exception { tagProtection.checkUnavailableAndDenied(); }

    @When("hosted branch tips span the UTC three-month activity boundary")
    public void publishBranchActivity() throws Exception {
        branchActivity = new BranchActivityJourney(this, browser, origin, repositoryId, hostedRepository(), selectedCommit);
        branchActivity.publish();
    }

    @Then("the authorized branch activity inventory reports captured tip dates and exact active and stale pages")
    public void checkBranchActivity() throws Exception { branchActivity.checkActivity(); }

    @Then("the mobile operator can combine activity and branch name filters and page with the keyboard")
    public void browseBranchActivity() { branchActivity.browse(); }

    @When("an inventoried branch moves to a new tip")
    public void moveBranchActivityTip() throws Exception { branchActivity.advance(); }

    @Then("its old activity continuation conflicts and a fresh window reports the new tip")
    public void checkBranchActivityConflict() throws Exception { branchActivity.checkConflict(); }

    @Then("current repository READ is required to see branch activity")
    public void checkBranchActivityPermission() throws Exception {
        removeCurrentRepositoryReadGrant();
        branchActivity.checkDenied();
    }

    @When("a governed sibling has a verified branch policy and two branches at the same tip")
    public void prepareBranchProtection() throws Exception {
        branchProtection = new BranchProtectionJourney(this, browser, origin, data, repositoryId,
                administrator.toString(), selectedCommit);
        branchProtection.prepare(hostedRepository());
    }

    @Then("Branches reports the exact push and pull request merge rules for each requested branch")
    public void verifyBranchProtection() throws Exception { branchProtection.checkRules(); }

    @Then("the mobile operator can distinguish a protected branch from another branch at the same tip")
    public void browseBranchProtection() { branchProtection.browse(); }

    @When("the verified governance binding changes")
    public void updateBranchProtectionPolicy() throws Exception { branchProtection.changeBinding(); }

    @Then("later branch pages reflect the new binding even when Git refs are stable")
    public void verifyUpdatedBranchProtection() throws Exception { branchProtection.verifyCurrentBinding(); }

    @Then("missing or inconsistent policy authority and revoked repository READ cannot disclose verified rules")
    public void verifyBranchProtectionWithdrawal() throws Exception { branchProtection.checkUnavailableAndDenied(); }

    @When("Code Review holds open, closed and concealed reviews for several branch captures")
    public void seedBranchReviews() throws Exception {
        branchReviews = new BranchReviewJourney(this, browser, data.resolve("pull-requests.sqlite"), origin,
                repositoryId, administrator.toString(), SYMBOLIC_DEFAULT, selectedCommit, defaultCommit);
        branchReviews.seed();
    }

    @Then("the advertised branch review pages contain only current viewable matches in stable order")
    public void checkBranchReviews() throws Exception { branchReviews.checkPages(); }

    @Then("the mobile Branches view pages through those reviews and opens the selected review")
    public void openBranchReview() { branchReviews.browse(); }

    @When("Code Review contention interrupts the next pull request page on the captured branch")
    public void interruptBranchReviewPage() throws Exception { branchReviews.interruptContinuation(); }

    @Then("retry restores exactly the captured branch page and returns keyboard focus to the results")
    public void retryCapturedBranchPage() { branchReviews.recoverContinuation(); }

    @Then("withdrawing view of the cursor before retry conceals the branch review page")
    public void retryDeniedBranchPage() throws Exception { branchReviews.denyContinuation(); }

    @When("an unexpected failure interrupts the next review page of the captured branch")
    public void showInternalBranchReviewFailure() throws Exception { branchReviews.interruptWithInternalFailure(); }

    @Then("retry clears the branch error reference and restores the original review page")
    public void recoverInternalBranchReviews() { branchReviews.recoverInternalFailure(); }

    @Then("revoking cursor access before an unexpected branch review retry clears its reference and rows")
    public void denyInternalBranchReviewRetry() throws Exception { branchReviews.denyInternalRetry(); }

    @When("the source branch advances to a different commit")
    public void advanceBranchReviewSource() throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            var ref = repository.updateRef(SYMBOLIC_DEFAULT);
            ref.setExpectedOldObjectId(org.eclipse.jgit.lib.ObjectId.fromString(selectedCommit));
            ref.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit));
            require(ref.update() == org.eclipse.jgit.lib.RefUpdate.Result.FAST_FORWARD, "Could not advance the source branch");
        }
    }

    @Then("the new branch capture has its own review results")
    public void checkNewBranchReviews() throws Exception { branchReviews.checkAdvance(); }

    @Then("current catalog, collection and individual review permissions govern branch review disclosure")
    public void denyBranchReviews() throws Exception {
        branchReviews.checkReviewGrants();
        removeCurrentRepositoryReadGrant();
        branchReviews.checkRepositoryGrant();
    }

    private BranchDistanceJourney branchDistances;

    @When("Git publishes branches with different histories relative to that default")
    public void publishBranchHistories() throws Exception {
        branchDistances = new BranchDistanceJourney(this, browser, directory.resolve("revision-seed"),
                origin, repositoryId, selectedCommit);
        branchDistances.publish(hostedRepository());
    }

    @Then("the branch rows report exact Git distances and distinguish incomplete graph results")
    public void checkBranchDistances() throws Exception { branchDistances.checkDistances(); }

    @Then("the mobile Branches view shows the distances and keeps exact Compare links")
    public void browseBranchDistances() { branchDistances.browse(); }

    @Then("current repository READ is required to see branch distances")
    public void denyBranchDistances() throws Exception {
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure("/branches?branchLimit=64", 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-branch-distance]')")),
                "A denied repository retained branch distances");
    }

    @Then("the authorized branch inventory advertises ordered pages and an exact default branch without tag entries")
    public void checkBranchInventory() throws Exception {
        var detail = revisionJson("");
        String template = detail.path("_links").path("urn:magrathea-git:rel:repository-branches").path("href").asText();
        require(template.equals(origin + "/api/repositories/" + repositoryId + "/branches{?branchLimit,q,activity,cursor,activityAsOf,integration}"),
                "Missing authorized branch inventory template");
        var first = revisionJson("/branches?branchLimit=64");
        require(!first.has("tags") && SYMBOLIC_DEFAULT.equals(first.path("defaultBranch").path("fullRefName").asText())
                && selectedCommit.equals(first.path("defaultBranch").path("fullCommitOid").asText()),
                "Branch inventory published the wrong type of ref or default");
        require(first.path("branches").path("items").size() == 64
                && first.path("branches").path("items").get(0).path("shortName").asText().equals("a-window-00")
                && !java.time.Instant.parse(first.path("capturedAt").asText()).isAfter(java.time.Instant.now()),
                "Branch inventory omitted its ordered bound or capture time");
        branchInventoryContinuation = branchInventoryLink(first, "next");
        var later = revisionJson(branchInventoryContinuation);
        var rows = later.path("branches").path("items");
        require(rows.size() == 4 && rows.get(0).path("shortName").asText().equals("a-window-64")
                && rows.get(1).path("fullCommitOid").asText().equals(defaultCommit)
                && rows.get(2).path("fullRefName").asText().equals(SYMBOLIC_DEFAULT)
                && rows.get(2).path("default").asBoolean()
                && rows.get(3).path("shortName").asText().equals(REF_SEARCH_TERM),
                "Branch inventory lost exact ordered refs or default marking");
        require(revisionJson(branchInventoryLink(later, "prev")).path("branches").equals(first.path("branches")),
                "Previous link did not restore the first branches");
    }

    @When("a matching branch moves between inventory requests")
    public void moveInventoryBranch() throws Exception { moveTerminalSearchRef(); }

    @Then("the branch inventory refuses the earlier continuation")
    public void denyStaleBranchInventory() throws Exception {
        assertRevisionFailure(branchInventoryContinuation, 409);
    }

    @Then("the browser branch page supports search, paging, reload, and exact Code and Compare links")
    public void browseBranchInventory() throws Exception {
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-branches-link]')", "Branches navigation link");
        browser.physicalClick("document.querySelector('[data-branches-link]')", "Branches");
        browser.waitForExpression("location.hash.endsWith('/branches') && document.querySelectorAll('[data-branch-row]').length===64",
                "dedicated first branch page");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-current-ref')"
                + " && !document.querySelector('nav[aria-label=\"Repository sections\"]').textContent.includes('Unavailable')")),
                "The branch inventory displayed inactive Code-workbench status badges");
        browser.setViewport(390, 844, true);
        String next = "document.querySelector('[data-branch-page=next]')";
        browser.waitForExpression("!!" + next, "next branch page");
        browser.evaluate(next + ".focus()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForExpression("document.querySelectorAll('[data-branch-row]').length===4"
                + " && document.querySelector('[data-branch-default]')?.textContent==='Default'", "last branch page and actual default");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "Branch inventory overflows the mobile viewport");
        browser.reload();
        browser.waitForExpression("document.querySelectorAll('[data-branch-row]').length===64", "canonical branch page reloads the first window");
        findMainInBranchInventory();
        String expected = "#/repositories/" + repositoryId;
        require((expected + "/compare/" + selectedCommit + "/" + defaultCommit + "/direct").equals(
                    browser.evaluate("document.querySelector('[data-branch-compare]').hash"))
                && (expected + "/revision/" + defaultCommit + "/code").equals(
                    browser.evaluate("document.querySelector('[data-branch-code]').hash")),
                "Branch links used a mutable name or a hardcoded default instead of captured commits");
        browser.physicalClick("document.querySelector('[data-branch-compare]')", "Compare captured branch and default");
        browser.waitForText("Head is 1 ahead and 0 behind base.");
        browser.back();
        browser.waitForExpression("location.hash.endsWith('/branches') && !!document.querySelector('[data-branch-row]')",
                "Back restores Branches after comparing");
        findMainInBranchInventory();
        browser.physicalClick("document.querySelector('[data-branch-code]')", "Code from selected branch");
        browser.waitForExpression("location.hash.endsWith('/revision/" + defaultCommit + "/code')"
                + " && document.querySelector('.repository-readme-content')?.textContent==='# Current default\\n'",
                "exact branch Code snapshot");
        browser.back();
        browser.waitForExpression("location.hash.endsWith('/branches') && !!document.querySelector('[data-branch-row]')",
                "Back restores Branches");
    }

    private void findMainInBranchInventory() {
        browser.evaluate("(() => {const field=document.querySelector('#branch-inventory-term');field.focus();field.value='main';})()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForExpression("document.querySelectorAll('[data-branch-row]').length===1"
                + " && document.querySelector('[data-branch-row]')?.dataset.branchRow==='refs/heads/main'", "branch search");
    }

    @Then("revoking repository READ conceals the branch inventory and rejects its continuation")
    public void denyBranchInventory() throws Exception {
        String currentLink = branchInventoryLink(revisionJson("/branches?branchLimit=64"), "next");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(currentLink, 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-branch-row]')")),
                "Denied repository retained a branch row");
    }

    private String branchInventoryLink(tools.jackson.databind.JsonNode body, String relation) {
        var link = URI.create(body.path("_links").path(relation).path("href").asText());
        require(origin.getAuthority().equals(link.getAuthority()) && origin.getScheme().equals(link.getScheme())
                && ("/api/repositories/" + repositoryId + "/branches").equals(link.getPath())
                && link.getRawQuery() != null && link.getRawQuery().contains("cursor="),
                "Missing or noncanonical branch inventory page link for " + relation);
        return "/branches?" + link.getRawQuery();
    }

    private static String refSearchPath(String term) {
        return "/refs?branchLimit=64&tagLimit=64&q=" + java.net.URLEncoder.encode(
                term, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static final String UNMERGED_BRANCH_QUERY = "/branches?branchLimit=64&integration=unmerged&q=work/";
    private String integrationAnchor;
    private String pendingBranchTip;

    @Then("the integration filter reports an unborn default without classifying branches")
    public void checkUnbornIntegrationFilter() throws Exception {
        var page = revisionJson("/branches?branchLimit=2&integration=merged");
        require(page.path("integration").asText().equals("merged"), "Branches must confirm the selected Git integration filter");
        require(!page.path("defaultBranch").has("fullCommitOid") && page.path("branches").path("items").isEmpty()
                        && !page.path("_links").has("next"), "An unborn default must not produce an integration result");
    }

    @When("the default merge integrates only some of the matching branches")
    public void seedIntegrationFilter() throws Exception {
        String tree = nativeHostedGit("rev-parse", selectedCommit + "^{tree}");
        String side = nativeHostedGit("commit-tree", tree, "-p", selectedCommit, "-m", "Integrated on the second parent");
        pendingBranchTip = nativeHostedGit("commit-tree", tree, "-p", selectedCommit, "-m", "Still outside the default");
        integrationAnchor = nativeHostedGit("commit-tree", tree, "-p", defaultCommit, "-p", side, "-m", "Default integrates the side branch");
        nativeHostedGit("update-ref", "refs/heads/main", integrationAnchor, defaultCommit);
        for (int index = 0; index < 68; index++) {
            nativeHostedGit("update-ref", String.format("refs/heads/work/pending-%02d", index), pendingBranchTip);
        }
        nativeHostedGit("update-ref", "refs/heads/work/second-parent", side);
        nativeHostedGit("update-ref", "refs/heads/work/shared-history", selectedCommit);
    }

    @Then("the integration windows match native Git before paging and intersect the activity filter")
    public void verifyIntegrationWindows() throws Exception {
        String merged = "/branches?branchLimit=64&integration=merged";
        List<String> expectedMerged = nativeIntegrationFilter("--merged=");
        List<String> expectedUnmerged = nativeIntegrationFilter("--no-merged=");
        require(expectedMerged.containsAll(List.of("refs/heads/main", "refs/heads/work/second-parent", "refs/heads/work/shared-history"))
                        && expectedUnmerged.size() == 68, "The native fixture must distinguish two parents, shared history and pending work");
        var mergedPage = revisionJson(merged);
        require(mergedPage.path("defaultBranch").path("fullCommitOid").asText().equals(integrationAnchor)
                        && branchRows(mergedPage).equals(expectedMerged) && !mergedPage.path("_links").has("next"),
                "Merged branch window must match native Git, including the exact default");
        var first = revisionJson(UNMERGED_BRANCH_QUERY);
        var second = revisionJson(branchInventoryLink(first, "next"));
        require(branchRows(first).equals(expectedUnmerged.subList(0, 64))
                        && branchRows(second).equals(expectedUnmerged.subList(64, 68)) && !second.path("_links").has("next")
                        && branchRows(revisionJson(branchInventoryLink(second, "prev"))).equals(branchRows(first)),
                "Unmerged branch paging must apply to the entire captured selection");
        var active = revisionJson(UNMERGED_BRANCH_QUERY + "&activity=active");
        require(active.path("activity").asText().equals("active") && branchRows(active).equals(branchRows(first)),
                "Active and unmerged must intersect before paging");
        var stale = revisionJson(UNMERGED_BRANCH_QUERY + "&activity=stale");
        require(branchRows(stale).isEmpty() && !stale.path("_links").has("next"), "Current unmerged branches must not enter the stale window");
        assertRevisionFailure(merged + "&integration=unmerged", 400);
        assertRevisionFailure(merged.replace("merged", "arbitrary"), 400);
        assertRevisionFailure("/refs?branchLimit=64&tagLimit=64&integration=merged", 400);
    }

    @Then("a moved default, unreadable candidate or oversized history cannot publish a misleading continuation")
    public void checkIntegrationInvalidation() throws Exception {
        String next = branchInventoryLink(revisionJson(UNMERGED_BRANCH_QUERY), "next");
        assertRevisionFailure(next.replace("integration=unmerged", "integration=merged"), 409);
        nativeHostedGit("update-ref", "refs/heads/main", pendingBranchTip, integrationAnchor);
        assertRevisionFailure(next, 409);
        nativeHostedGit("update-ref", "refs/heads/main", integrationAnchor, pendingBranchTip);
        assertRevisionFailure(next, 409);
        Path object = hostedRepository().resolve("objects").resolve(pendingBranchTip.substring(0, 2)).resolve(pendingBranchTip.substring(2));
        Path parked = object.resolveSibling(object.getFileName() + ".held");
        Files.move(object, parked);
        try {
            var failure = get("/api/repositories/" + repositoryId + UNMERGED_BRANCH_QUERY);
            require(failure.statusCode() == 503 && failure.body().contains("snapshot-object-unavailable")
                            && !failure.body().contains(pendingBranchTip),
                    "An unreadable candidate must withhold the complete classification");
        } finally {
            Files.move(parked, object);
        }
        require(branchRows(revisionJson(UNMERGED_BRANCH_QUERY)).size() == 64, "The restored Git objects must recover the filter");
        checkIntegrationTraversalLimit();
    }

    private void checkIntegrationTraversalLimit() throws Exception {
        Path hosted = hostedRepository();
        Path log = directory.resolve("integration-history-import.log");
        var importer = new ProcessBuilder("git", "--git-dir", hosted.toString(), "fast-import", "--quiet", "--done")
                .redirectErrorStream(true).redirectOutput(log.toFile());
        importer.environment().putAll(gitEnvironment());
        var process = importer.start();
        try {
            try (var input = new java.io.BufferedOutputStream(process.getOutputStream())) {
                String commit = "commit refs/heads/integration-depth\ncommitter Git Fixture <git@example.test> 1700000000 +0000\n"
                        + "data 1\nx\n";
                input.write((commit + "from " + integrationAnchor + "\n\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                byte[] successor = (commit + "\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
                for (int index = 0; index < 2048; index++) input.write(successor);
                input.write("done\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            }
            require(process.waitFor(35, java.util.concurrent.TimeUnit.SECONDS) && process.exitValue() == 0,
                    "Native history import failed: " + Files.readString(log));
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
        String tip = nativeHostedGit("rev-parse", "refs/heads/integration-depth");
        require(Integer.parseInt(nativeHostedGit("rev-list", "--count", integrationAnchor + ".." + tip)) == 2049,
                "Native Git must confirm the traversal boundary fixture");
        nativeHostedGit("update-ref", "refs/heads/main", tip, integrationAnchor);
        try {
            var failure = get("/api/repositories/" + repositoryId + UNMERGED_BRANCH_QUERY);
            require(failure.statusCode() == 422 && failure.body().contains("branch-integration-limit-exceeded")
                            && !failure.body().contains(pendingBranchTip),
                    "An exhausted graph must withhold the complete classification");
        } finally {
            nativeHostedGit("update-ref", "refs/heads/main", integrationAnchor, tip);
            nativeHostedGit("update-ref", "-d", "refs/heads/integration-depth", tip);
        }
    }

    @Then("the browser restores the integration filter and retries its exact page under current read access")
    public void browseIntegrationFilter() throws Exception {
        String branches = origin + "/#/repositories/" + repositoryId + "/branches";
        browser.setViewport(390, 844, true);
        browser.navigate(branches);
        browser.waitForExpression("!!document.querySelector('[data-branch-row]')", "Read the ordinary branch inventory");
        browser.evaluate("document.querySelector('#branch-inventory-term').value='work/';"
                + "document.querySelector('[data-branch-integration-filter]').value='unmerged'");
        browser.keyboardActivate("document.querySelector('[aria-label=\"Branch inventory\"] button[type=submit]')", "Filter unmerged branches");
        browser.waitForExpression("location.hash.endsWith('/branches/unmerged')"
                + " && document.querySelector('[data-branch-row]')?.dataset.branchRow === 'refs/heads/work/pending-00'",
                "Open the exact unmerged branch filter");
        String next = branchInventoryLink(revisionJson(UNMERGED_BRANCH_QUERY), "next");
        String request = "/api/repositories/" + repositoryId + next;
        var recovery = new RepositoryReadRecovery(browser, hostedRepository(), ".branch-inventory", "/branches", "[data-branch-row]",
                "[data-ref-inventory-retry]");
        Runnable openNext = () -> browser.physicalClick("document.querySelector('[data-branch-page=next]')", "Next unmerged branch page");
        recovery.failSelectedStorageRead(branches + "/unmerged", openNext, request);
        String status = "document.querySelector('[data-branch-page-status]')";
        recovery.recover(request, "(" + status + "?.textContent === 'Page 2' ? " + status + " : null)");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-branch-row]').length === 4"
                        + " && document.querySelector('[data-branch-integration-filter]').value === 'unmerged'"
                        + " && document.documentElement.scrollWidth <= innerWidth")), "Recovery lost the unmerged page or viewport");
        browser.reload();
        browser.waitForExpression("location.hash.endsWith('/branches/unmerged')"
                + " && document.querySelector('[data-branch-integration-filter]')?.value === 'unmerged'"
                + " && !!document.querySelector('[data-branch-row]')", "Reload the same integration filter");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(next, 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-branch-row]')")), "Denied navigation retained a classified branch");
    }

    private List<String> nativeIntegrationFilter(String selector) throws Exception {
        return nativeHostedGit("for-each-ref", selector + integrationAnchor, "--sort=refname", "--format=%(refname)", "refs/heads")
                .lines().toList();
    }

    private static List<String> branchRows(tools.jackson.databind.JsonNode result) {
        return result.path("branches").path("items").valueStream().map(row -> row.path("fullRefName").asText()).toList();
    }

    private String tagContinuation;

    @Then("the authorized tag inventory starts empty")
    public void checkEmptyTagInventory() throws Exception {
        var link = revisionJson("").path("_links").path("urn:magrathea-git:rel:repository-tags");
        require(link.path("templated").asBoolean() && link.path("href").asText().equals(
                origin + "/api/repositories/" + repositoryId + "/tags{?tagLimit,q,cursor,order,mergedInto,pointsAt}"),
                "Missing authorized tag inventory template");
        var empty = revisionJson("/tags?tagLimit=64");
        require(!empty.has("branches") && !empty.has("defaultBranch") && !empty.has("mergedInto")
                && empty.path("tags").path("items").isArray()
                && empty.path("tags").path("items").isEmpty() && !empty.path("_links").has("next")
                && empty.path("page").asInt() == 1, "Unexpected empty-repository tag inventory");
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-tags-link]')", "Tags link for empty repository");
        browser.physicalClick("document.querySelector('[data-tags-link]')", "Tags");
        browser.waitForText("No tags yet.");
        browser.back();
        browser.waitForExpression("!!document.querySelector('[data-tags-link]')", "Code after empty Tags");
    }

    @Then("the tag inventory pages through exact Git tags with their typed targets and annotation metadata")
    public void checkTagInventory() throws Exception {
        var first = revisionJson("/tags?tagLimit=64");
        var firstRows = first.path("tags").path("items");
        require(firstRows.size() == 64 && firstRows.get(0).path("shortName").asText().equals("a-window-00")
                && first.path("page").asInt() == 1 && !first.path("_links").has("prev")
                && !java.time.Instant.parse(first.path("capturedAt").asText()).isAfter(java.time.Instant.now()),
                "The first tag window is out of order or missing its bounds or capture time");
        tagContinuation = tagInventoryLink(first, "next");
        var last = revisionJson(tagContinuation);
        var rows = last.path("tags").path("items");
        var names = new java.util.ArrayList<String>();
        rows.forEach(row -> names.add(row.path("shortName").asText()));
        require(names.equals(List.of("a-window-64", "blob-only", "selected-annotated",
                "selected-lightweight", REF_SEARCH_TERM, REF_SEARCH_TERM + "-blob"))
                && last.path("page").asInt() == 2 && !last.path("_links").has("next"),
                "The final tag window skipped or duplicated native refs");
        require(rows.get(1).path("fullPeeledOid").asText().equals(selectedBlob)
                && rows.get(1).path("peeledType").asText().equals("blob")
                && rows.get(3).path("fullDirectOid").asText().equals(selectedCommit)
                && rows.get(3).path("fullPeeledOid").asText().equals(selectedCommit)
                && rows.get(3).path("form").asText().equals("lightweight")
                && !rows.get(3).has("annotation"), "Lightweight tag returned a fabricated annotation or target");
        var annotated = rows.get(2);
        String gitTaggerTimestamp = runAt(List.of("git", "for-each-ref", "--format=%(taggerdate:unix)",
                "refs/tags/selected-annotated"), gitEnvironment(), directory.resolve("revision-seed")).strip();
        require(annotated.path("fullDirectOid").asText().equals(annotatedTag)
                && annotated.path("fullPeeledOid").asText().equals(selectedCommit)
                && annotated.path("peeledType").asText().equals("commit")
                && annotated.path("form").asText().equals("annotated")
                && annotated.path("annotation").path("message").asText().equals("Selected release")
                && java.time.Instant.parse(annotated.path("annotation").path("taggedAt").asText())
                        .equals(java.time.Instant.ofEpochSecond(Long.parseLong(gitTaggerTimestamp))),
                "Annotated tag did not preserve the outer Git annotation and peeled destination");
        require(revisionJson(tagInventoryLink(last, "prev")).path("tags").equals(first.path("tags")),
                "Previous page did not return the initial tag window");
        String filtered = tagInventoryLink(revisionJson("/tags?tagLimit=64&q=a-window"), "next");
        assertRevisionFailure(filtered.replace("/tags?", "/refs?branchLimit=64&"), 409);
        assertRevisionFailure(filtered.replace("q=a-window", "q=selected"), 409);
        assertRevisionFailure(filtered.replace("tagLimit=64", "tagLimit=63"), 409);
    }

    @Then("changing only branches preserves a tag continuation while moving a matching tag invalidates it")
    public void checkTagContinuationScope() throws Exception {
        moveTerminalSearchRef();
        linkHostedHead(SYMBOLIC_DEFAULT);
        require(revisionJson(tagContinuation).path("page").asInt() == 2,
                "Changes to branch refs invalidated the tag inventory");
        moveInventoryTag("a-window-64", selectedCommit);
        assertRevisionFailure(tagContinuation, 409);
    }

    @Then("the mobile Tags destination pages and searches before opening a captured commit after its tag moves")
    public void browseTagInventory() throws Exception {
        browser.setViewport(390, 844, true);
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-tags-link]')", "Tags navigation link");
        browser.physicalClick("document.querySelector('[data-tags-link]')", "Tags");
        browser.waitForExpression("location.hash.endsWith('/tags') && document.querySelectorAll('[data-tag-row]').length===64",
                "first Tags page");
        browser.evaluate("document.querySelector('[data-tag-page=next]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForExpression("document.querySelectorAll('[data-tag-row]').length===6", "last Tags page");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth"
                + " && !document.querySelector('[data-tag-row=\"refs/tags/blob-only\"] [data-tag-code]')"
                + " && !document.querySelector('.repository-current-ref')"
                + " && document.querySelector('[data-tag-row=\"refs/tags/selected-annotated\"]').textContent.includes('Selected release')")),
                "Tags overflows mobile or presents an invalid Code action or annotation");
        browser.reload();
        browser.waitForExpression("document.querySelectorAll('[data-tag-row]').length===64", "canonical Tags reload");
        browser.evaluate("(() => {const field=document.querySelector('#tag-inventory-term');field.focus();field.value='selected-annotated';})()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForExpression("document.querySelectorAll('[data-tag-row]').length===1"
                + " && !!document.querySelector('[data-tag-code]')", "tag-only name search");
        moveInventoryTag("selected-annotated", defaultCommit);
        require(("#/repositories/" + repositoryId + "/revision/" + selectedCommit + "/code").equals(
                browser.evaluate("document.querySelector('[data-tag-code]').hash")),
                "The tag Code link did not pin the captured peeled commit");
        browser.physicalClick("document.querySelector('[data-tag-code]')", "Code at the captured tag target");
        browser.waitForExpression("location.hash.endsWith('/revision/" + selectedCommit + "/code')"
                + " && document.querySelector('.repository-readme-content')?.textContent==='# Selected revision\\n'",
                "exact Code after tag moved");
        browser.back();
        browser.waitForExpression("location.hash.endsWith('/tags') && !!document.querySelector('[data-tag-row]')",
                "Back restores Tags");
    }

    @Then("revoking repository READ clears the tag inventory and rejects its continuation")
    public void denyTagInventory() throws Exception {
        String link = tagInventoryLink(revisionJson("/tags?tagLimit=64"), "next");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(link, 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-tag-row]')")),
                "Denied repository retained a tag row");
    }

    private static final String VERSION_TAG_QUERY = "/tags?tagLimit=64&order=version-desc&q=release/v";
    private static final String DATE_TAG_PREFIX = "release/date-";
    private static final String DATE_TAG_QUERY = "/tags?tagLimit=64&order=date-desc&q=" + DATE_TAG_PREFIX;
    private static final String MERGED_TAG_PREFIX = "release/merged-v";
    private static final String MERGED_TAG_QUERY = "/tags?tagLimit=64&q=" + MERGED_TAG_PREFIX + "&mergedInto=";
    private static final String TAG_HISTORY_REF = "refs/heads/tag-history";
    private List<String> datedTagNames;
    private String tagHistoryTip, tagHistoryBridge, tagHistoryAdvanced, tagOutsideHistory, tagEmptyHistory;
    private List<String> tagHistoryDateOrder;

    @When("a captured merge reaches multiple pages of lightweight and annotated tags")
    public void seedReachableTags() throws Exception {
        String tree = nativeHostedGit("rev-parse", selectedCommit + "^{tree}");
        String main = nativeDatedTagFixture("2024-01-01T00:00:00Z", "commit-tree", tree, "-p", selectedCommit, "-m", "Release main parent");
        String side = nativeDatedTagFixture("2026-01-01T00:00:00Z", "commit-tree", tree, "-p", selectedCommit, "-m", "Release side parent");
        tagHistoryBridge = nativeDatedTagFixture("2027-01-01T00:00:00Z", "commit-tree", tree, "-p", side, "-m", "Untagged bridge");
        tagHistoryTip = nativeDatedTagFixture("2028-01-01T00:00:00Z", "commit-tree", tree, "-p", main, "-p", tagHistoryBridge, "-m", "Merge release histories");
        tagOutsideHistory = nativeDatedTagFixture("2029-01-01T00:00:00Z", "commit-tree", tree, "-p", selectedCommit, "-m", "Other release line");
        tagHistoryAdvanced = nativeDatedTagFixture("2030-01-01T00:00:00Z", "commit-tree", tree, "-p", tagHistoryTip, "-p", tagOutsideHistory, "-m", "Integrate the other release line");
        tagEmptyHistory = nativeHostedGit("commit-tree", tree, "-m", "Independent untagged root");
        nativeHostedGit("update-ref", TAG_HISTORY_REF, tagHistoryTip);
        nativeHostedGit("update-ref", "refs/heads/next-tag-history", tagHistoryAdvanced);
        nativeHostedGit("update-ref", "refs/heads/empty-tag-history", tagEmptyHistory);
        for (int index = 1; index <= 69; index++) {
            nativeHostedGit("update-ref", "refs/tags/" + MERGED_TAG_PREFIX + "%02d".formatted(index), index % 2 == 0 ? main : side);
        }
        nativeDatedTagFixture("2040-01-01T00:00:00Z", "tag", "-a", "-m", "Annotation on the side history", MERGED_TAG_PREFIX + "-a", side);
        nativeDatedTagFixture("2039-01-01T00:00:00Z", "tag", "-a", "-m", "Nested tag on the side history", MERGED_TAG_PREFIX + "-nested",
                "refs/tags/" + MERGED_TAG_PREFIX + "-a");
        nativeHostedGit("update-ref", "refs/tags/" + MERGED_TAG_PREFIX + "99", tagOutsideHistory);
        nativeHostedGit("update-ref", "refs/tags/" + MERGED_TAG_PREFIX + "-tree", tree);
        tagHistoryDateOrder = nativeReachableTagNames(tagHistoryTip, "date-desc");
        require(tagHistoryDateOrder.size() == 71 && tagHistoryDateOrder.getFirst().endsWith("-a")
                        && !tagHistoryDateOrder.contains("refs/tags/" + MERGED_TAG_PREFIX + "99")
                        && nativeReachableTagNames(tagHistoryAdvanced, "date-desc").size() == 72,
                "Fixture must distinguish merge ancestry from non-commit tags and later branch movement");
    }

    @Then("the tag windows agree with Git merged selection in each supported order")
    public void verifyReachableTagWindows() throws Exception {
        for (String order : List.of("name", "version-desc", "date-desc")) {
            var expected = nativeReachableTagNames(tagHistoryTip, order);
            var first = revisionJson(MERGED_TAG_QUERY + tagHistoryTip + "&order=" + order);
            var second = revisionJson(tagInventoryLink(first, "next"));
            require(tagHistoryTip.equals(first.path("mergedInto").asText()) && tagHistoryTip.equals(second.path("mergedInto").asText())
                            && order.equals(second.path("order").asText()) && versionWindowNames(first).equals(expected.subList(0, 64))
                            && versionWindowNames(second).equals(expected.subList(64, 71)) && !second.path("_links").has("next"),
                    "Both pages must match the exact native reachable tag selection");
            require(revisionJson(tagInventoryLink(second, "prev")).path("tags").equals(first.path("tags")),
                    "Returning to the first reachable tag window changed its rows");
            var nested = first.path("tags").path("items").valueStream()
                    .filter(row -> row.path("fullRefName").asText().endsWith("-nested")).findFirst()
                    .or(() -> second.path("tags").path("items").valueStream()
                            .filter(row -> row.path("fullRefName").asText().endsWith("-nested")).findFirst()).orElseThrow();
            String ref = "refs/tags/" + MERGED_TAG_PREFIX + "-nested";
            require(nested.path("fullDirectOid").asText().equals(nativeHostedGit("rev-parse", ref))
                            && nested.path("fullPeeledOid").asText().equals(nativeHostedGit("rev-parse", ref + "^{}")),
                    "Reachability changed the nested tag's identity");
        }
        require(revisionJson(MERGED_TAG_QUERY + tagOutsideHistory).path("tags").path("items").size() == 1,
                "The independent development line should yield only its own tag");
    }

    @Then("matching ref changes, unavailable ancestry and mismatched continuations do not disclose the selected window")
    public void verifyReachableTagAdmission() throws Exception {
        String query = MERGED_TAG_QUERY + tagHistoryTip + "&order=date-desc";
        String next = tagInventoryLink(revisionJson(query), "next");
        assertRevisionFailure(next.replace(tagHistoryTip, tagHistoryAdvanced), 409);
        assertRevisionFailure(next.replace("&mergedInto=" + tagHistoryTip, ""), 409);
        assertRevisionFailure(query + "&mergedInto=" + tagHistoryAdvanced, 400);
        assertRevisionFailure(MERGED_TAG_QUERY, 400);
        assertRevisionFailure(MERGED_TAG_QUERY + "tag-history", 400);
        assertRevisionFailure(MERGED_TAG_QUERY + "7a".repeat(20), 404);
        assertRevisionFailure(MERGED_TAG_QUERY + nativeHostedGit("rev-parse", selectedCommit + "^{tree}"), 404);
        withUnavailableTagReadObject(tagHistoryBridge, () -> assertRevisionFailure(query, 503));
        require(versionWindowNames(revisionJson(next)).equals(tagHistoryDateOrder.subList(64, 71)),
                "Restored graph did not recover the exact reachable tag window");
        String original = nativeHostedGit("rev-parse", "refs/tags/" + MERGED_TAG_PREFIX + "02");
        moveInventoryTag(MERGED_TAG_PREFIX + "02", tagOutsideHistory);
        assertRevisionFailure(next, 409);
        moveInventoryTag(MERGED_TAG_PREFIX + "02", original);
    }

    @Then("the browser preserves the selected commit, identifies an empty reachable history and respects READ revocation")
    public void browseReachableTags() throws Exception {
        browser.setViewport(390, 844, true);
        String address = origin + "/#/repositories/" + repositoryId + "/tags";
        String field = "document.querySelector('#tag-inventory-mergedInto')";
        String row = "document.querySelector('[data-tag-row]')?.dataset.tagRow";
        browser.navigate(address);
        browser.waitForExpression("!!" + row + " && !!" + field, "Load Tags with the advertised reachable filter");
        browser.evaluate("document.querySelector('#tag-inventory-term').value = '" + MERGED_TAG_PREFIX + "';"
                + "document.querySelector('#tag-inventory-order').value = 'date-desc';" + field + ".value = '" + tagHistoryTip + "'");
        browser.keyboardActivate("document.querySelector('[aria-label=\"Tag inventory\"] button[type=submit]')", "Find tags merged into the captured Git commit");
        String route = "/tags/date/merged/" + tagHistoryTip;
        browser.waitForExpression("location.hash.endsWith('" + route + "') && " + row + " === '" + tagHistoryDateOrder.getFirst() + "'",
                "Load the first native reachable tag window");
        browser.keyboardActivate("document.querySelector('[data-tag-page=next]')", "Open the next reachable tag page");
        browser.waitForExpression(row + " === '" + tagHistoryDateOrder.get(64) + "'", "Match the second native reachable tag window");
        String next = tagInventoryLink(revisionJson(MERGED_TAG_QUERY + tagHistoryTip + "&order=date-desc"), "next");
        nativeHostedGit("update-ref", TAG_HISTORY_REF, tagHistoryAdvanced, tagHistoryTip);
        require(versionWindowNames(revisionJson(next)).equals(tagHistoryDateOrder.subList(64, 71)),
                "Moving a branch changed the pinned reachable tag continuation");
        browser.reload();
        browser.waitForExpression("location.hash.endsWith('" + route + "') && " + field + "?.value === '" + tagHistoryTip + "' && !!" + row,
                "Restore reachable Tags at the same commit");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-tag-row=\"refs/tags/"
                        + MERGED_TAG_PREFIX + "99\"]') && document.documentElement.scrollWidth <= innerWidth")),
                "Branch movement exposed an unmerged tag or the mobile view overflowed");
        browser.navigate(address + "/date/merged/" + tagEmptyHistory);
        browser.waitForText("No tags are reachable from this commit.");
        require(Boolean.TRUE.equals(browser.evaluate("!" + row)), "An empty reachable tag window kept unfiltered rows");
        browser.navigate(address + "/date/merged/" + tagHistoryTip);
        browser.waitForExpression("!!" + row, "Reopen the previously captured tag selection");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(next, 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + row)), "Denied visit retained reachable tags");
    }

    private static final String POINTS_AT_PREFIX = "release/exact-v";
    private static final String POINTS_AT_REF = "refs/heads/exact-tag-target";
    private static final String POINTS_AT_QUERY = "/tags?tagLimit=64&q=" + POINTS_AT_PREFIX + "&pointsAt=";
    private String exactTagCommit, exactTagSibling, exactTagTree, exactTagAnnotation;

    @When("Git records multiple pages of tags at one object and other tags at related objects")
    public void seedTagsAtExactObject() throws Exception {
        exactTagTree = nativeHostedGit("rev-parse", selectedCommit + "^{tree}");
        exactTagCommit = nativeDatedTagFixture("2025-01-01T00:00:00Z", "commit-tree", exactTagTree,
                "-p", selectedCommit, "-m", "Exact release");
        exactTagSibling = nativeDatedTagFixture("2025-01-02T00:00:00Z", "commit-tree", exactTagTree,
                "-p", exactTagCommit, "-m", "Advance release line");
        nativeHostedGit("update-ref", POINTS_AT_REF, exactTagCommit);
        for (int index = 1; index <= 67; index++) {
            nativeHostedGit("update-ref", "refs/tags/" + POINTS_AT_PREFIX + index, exactTagCommit);
        }
        nativeDatedTagFixture("2035-01-01T00:00:00Z", "tag", "-a", "-m", "Annotated release", POINTS_AT_PREFIX + "-a", exactTagCommit);
        exactTagAnnotation = nativeHostedGit("rev-parse", "refs/tags/" + POINTS_AT_PREFIX + "-a");
        nativeDatedTagFixture("2034-01-01T00:00:00Z", "tag", "-a", "-m", "Nested release", POINTS_AT_PREFIX + "-nested", exactTagAnnotation);
        nativeHostedGit("update-ref", "refs/tags/" + POINTS_AT_PREFIX + "-ancestor", selectedCommit);
        nativeHostedGit("update-ref", "refs/tags/" + POINTS_AT_PREFIX + "-descendant", exactTagSibling);
        nativeHostedGit("update-ref", "refs/tags/" + POINTS_AT_PREFIX + "-tree", exactTagTree);
        nativeHostedGit("update-ref", "refs/tags/" + POINTS_AT_PREFIX + "-blob", selectedBlob);
        require(nativeExactTagNames(exactTagCommit, "name").size() > 64
                        && nativeExactTagNames(exactTagAnnotation, "name").contains("refs/tags/" + POINTS_AT_PREFIX + "-nested"),
                "The native fixture needs multiple exact pages and a tag referencing another tag object");
    }

    @Then("each exact-object tag window agrees with native Git in the supported orders")
    public void verifyTagsAtExactObject() throws Exception {
        var detail = revisionJson("");
        String template = detail.path("_links").path("urn:magrathea-git:rel:repository-tags").path("href").asText();
        require(template.endsWith("mergedInto,pointsAt}"), "Tags does not advertise the exact-object selection");
        for (String order : List.of("name", "version-desc", "date-desc")) {
            var expected = nativeExactTagNames(exactTagCommit, order);
            var first = revisionJson(POINTS_AT_QUERY + exactTagCommit + "&order=" + order);
            var second = revisionJson(tagInventoryLink(first, "next"));
            require(exactTagCommit.equals(first.path("pointsAt").asText()) && exactTagCommit.equals(second.path("pointsAt").asText())
                            && order.equals(second.path("order").asText()) && versionWindowNames(first).equals(expected.subList(0, 64))
                            && versionWindowNames(second).equals(expected.subList(64, expected.size())) && !second.path("_links").has("next"),
                    "Exact tag windows differ from native Git --points-at");
            require(revisionJson(tagInventoryLink(second, "prev")).path("tags").equals(first.path("tags")),
                    "The exact-object page could not be restored with Previous");
        }
        for (String object : List.of(exactTagAnnotation, exactTagTree, selectedBlob, exactTagSibling)) {
            var window = revisionJson(POINTS_AT_QUERY + object);
            require(versionWindowNames(window).equals(nativeExactTagNames(object, "name")),
                    "The exact-object selection changed an annotated or non-commit target");
            for (var row : window.path("tags").path("items")) {
                String name = row.path("fullRefName").asText();
                require(nativeHostedGit("rev-parse", name).equals(row.path("fullDirectOid").asText())
                                && nativeHostedGit("rev-parse", name + "^{}").equals(row.path("fullPeeledOid").asText()),
                        "Exact-object selection changed the recorded tag identity");
            }
        }
        var combined = revisionJson(POINTS_AT_QUERY + exactTagCommit + "&mergedInto=" + exactTagSibling);
        var expected = nativeHostedGit("tag", "--list", "--sort=refname", "--points-at=" + exactTagCommit,
                "--merged=" + exactTagSibling, POINTS_AT_PREFIX + "*").lines().map(name -> "refs/tags/" + name).toList();
        var next = revisionJson(tagInventoryLink(combined, "next"));
        require(versionWindowNames(combined).equals(expected.subList(0, 64))
                        && versionWindowNames(next).equals(expected.subList(64, expected.size()))
                        && exactTagSibling.equals(next.path("mergedInto").asText())
                        && exactTagCommit.equals(next.path("pointsAt").asText()),
                "Combined reachability and exact-object selection must match native Git");
    }

    @Then("mismatched exact-object continuations and unavailable inputs cannot disclose the tag window")
    public void verifyExactTagAdmission() throws Exception {
        String query = POINTS_AT_QUERY + exactTagCommit + "&order=date-desc";
        String next = tagInventoryLink(revisionJson(query), "next");
        assertRevisionFailure(next.replace(exactTagCommit, exactTagSibling), 409);
        assertRevisionFailure(next.replace("pointsAt", "mergedInto"), 409);
        assertRevisionFailure(query + "&pointsAt=" + exactTagSibling, 400);
        assertRevisionFailure(POINTS_AT_QUERY, 400);
        assertRevisionFailure(POINTS_AT_QUERY + "HEAD", 400);
        assertRevisionFailure(POINTS_AT_QUERY + "7a".repeat(20), 404);
        withUnavailableTagReadObject(exactTagAnnotation, () -> assertRevisionFailure(query, 503));
        var expected = nativeExactTagNames(exactTagCommit, "date-desc");
        require(versionWindowNames(revisionJson(next)).equals(expected.subList(64, expected.size())),
                "Replacing the required annotation failed to recover the exact window");
        moveInventoryTag(POINTS_AT_PREFIX + "2", exactTagSibling);
        assertRevisionFailure(next, 409);
        moveInventoryTag(POINTS_AT_PREFIX + "2", exactTagCommit);
    }

    @Then("the browser pins the exact object through paging and ref movement and respects current READ")
    public void browseTagsAtExactObject() throws Exception {
        browser.setViewport(390, 844, true);
        String address = origin + "/#/repositories/" + repositoryId + "/tags";
        String field = "document.querySelector('#tag-inventory-pointsAt')";
        String firstRow = "document.querySelector('[data-tag-row]')?.dataset.tagRow";
        String submit = field + ".form.querySelector('button[type=submit]')";
        browser.navigate(address);
        browser.waitForExpression("!!" + firstRow + " && !!" + field, "Advertised exact-object filter and unfiltered tag list");
        browser.evaluate("document.querySelector('#tag-inventory-order').value = 'date-desc';" + field + ".value = '" + exactTagCommit + "'");
        browser.keyboardActivate(submit, "Find tags pointing at the captured Git object");
        String route = "/tags/date/at/" + exactTagCommit;
        var expected = nativeExactTagNames(exactTagCommit, "date-desc");
        browser.waitForExpression("location.hash.endsWith('" + route + "') && " + firstRow + " === '" + expected.getFirst() + "'",
                "Open native exact-object tags");
        browser.keyboardActivate("document.querySelector('[data-tag-page=next]')", "Open the next exact-object tag page");
        browser.waitForExpression(firstRow + " === '" + expected.get(64) + "'", "Open the native second tag page");
        nativeHostedGit("update-ref", POINTS_AT_REF, exactTagSibling, exactTagCommit);
        browser.reload();
        browser.waitForExpression("location.hash.endsWith('" + route + "') && " + field + "?.value === '" + exactTagCommit + "' && "
                + firstRow + " === '" + expected.getFirst() + "'", "Restore pinned object after branch movement");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The exact-object filter overflowed the mobile view");
        browser.navigate(address + "/at/" + nativeHostedGit("rev-parse", "refs/tags/" + POINTS_AT_PREFIX + "-nested"));
        browser.waitForExpression("!!" + firstRow, "Open the exact nested annotation as an object");
        browser.navigate(address + "/at/" + nativeHostedGit("rev-parse", exactTagSibling + "^"));
        browser.waitForExpression("!!" + firstRow, "Reopen tagged commit");
        String untagged = nativeHostedGit("commit-tree", exactTagTree, "-m", "Untagged snapshot");
        browser.navigate(address + "/at/" + untagged);
        browser.waitForText("No tags point at this object.");
        require(Boolean.TRUE.equals(browser.evaluate("!" + firstRow)), "An unmatched object displayed tag rows");
        browser.navigate(address + "/merged/" + selectedCommit + "/at/" + exactTagCommit);
        browser.waitForText("No matching tags.");
        require(Boolean.TRUE.equals(browser.evaluate("!" + firstRow)), "Combined filters displayed a tag outside the selected history");
        browser.navigate(address + "/date/at/" + exactTagCommit);
        browser.waitForExpression("!!" + firstRow, "Reopen exact tags before revoking READ");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(POINTS_AT_QUERY + exactTagCommit, 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + firstRow)), "Revoked READ retained exact-object tags");
    }

    private List<String> nativeExactTagNames(String object, String order) throws Exception {
        var arguments = new java.util.ArrayList<>(List.of("tag", "--list", "--points-at=" + object, "--sort=refname"));
        switch (order) {
            case "version-desc" -> arguments.add("--sort=-version:refname");
            case "date-desc" -> arguments.add("--sort=-creatordate");
            default -> { }
        }
        arguments.add(POINTS_AT_PREFIX + "*");
        return nativeHostedGit(arguments.toArray(String[]::new)).lines().map(name -> "refs/tags/" + name).toList();
    }

    private List<String> nativeReachableTagNames(String commit, String order) throws Exception {
        var arguments = new java.util.ArrayList<>(List.of("tag", "--list", "--merged=" + commit, "--sort=refname"));
        switch (order) {
            case "version-desc" -> arguments.add("--sort=-version:refname");
            case "date-desc" -> arguments.add("--sort=-creatordate");
            default -> { }
        }
        arguments.add(MERGED_TAG_PREFIX + "*");
        return nativeHostedGit(arguments.toArray(String[]::new)).lines().map(name -> "refs/tags/" + name).toList();
    }

    @When("dated tags of different Git object kinds span more than one inventory page")
    public void seedTagCreatorDates() throws Exception {
        String tree = nativeHostedGit("rev-parse", selectedCommit + "^{tree}");
        String oldCommit = nativeDatedTagFixture("2024-01-01T00:00:00Z", "commit-tree", tree, "-p", selectedCommit, "-m", "Older committer date");
        String newCommit = nativeDatedTagFixture("2026-01-01T00:00:00Z", "commit-tree", tree, "-p", selectedCommit, "-m", "Newer committer date");
        for (int index = 1; index <= 68; index++) {
            nativeHostedGit("update-ref", "refs/tags/" + DATE_TAG_PREFIX + "%02d".formatted(index),
                    index % 2 == 0 ? newCommit : oldCommit);
        }
        nativeDatedTagFixture("2030-06-02T10:00:00+02:00", "tag", "-a", "-m", "New annotation", DATE_TAG_PREFIX + "annotated", oldCommit);
        nativeDatedTagFixture("2020-06-02T08:00:00Z", "tag", "-a", "-m", "Old annotation", DATE_TAG_PREFIX + "old", newCommit);
        nativeDatedTagFixture("2029-06-02T08:00:00Z", "tag", "-a", "-m", "Nested annotation", DATE_TAG_PREFIX + "nested",
                "refs/tags/" + DATE_TAG_PREFIX + "annotated");
        nativeHostedGit("update-ref", "refs/tags/" + DATE_TAG_PREFIX + "tree", tree);
        datedTagNames = nativeHostedGit("for-each-ref", "--sort=refname", "--sort=-creatordate", "--format=%(refname)", "refs/tags/release")
                .lines().filter(name -> name.startsWith("refs/tags/" + DATE_TAG_PREFIX)).toList();
        require(datedTagNames.size() == 72
                        && datedTagNames.subList(0, 4).equals(List.of("annotated", "nested", "02", "04").stream()
                        .map(name -> "refs/tags/" + DATE_TAG_PREFIX + name).toList())
                        && datedTagNames.getLast().endsWith("/date-tree"),
                "Fixture must distinguish annotation, committer, tied and unavailable creator dates");
    }

    @Then("every filtered date window matches native Git order and retains both tag object IDs")
    public void checkTagCreatorDateWindows() throws Exception {
        var first = revisionJson(DATE_TAG_QUERY);
        String next = tagInventoryLink(first, "next");
        var second = revisionJson(next);
        require(first.path("order").asText().equals("date-desc") && second.path("order").asText().equals("date-desc")
                        && versionWindowNames(first).equals(datedTagNames.subList(0, 64))
                        && versionWindowNames(second).equals(datedTagNames.subList(64, 72))
                        && !second.path("_links").has("next"), "Date order must precede pagination");
        require(revisionJson(tagInventoryLink(second, "prev")).path("tags").equals(first.path("tags")),
                "Previous did not restore the exact date window");
        for (var page : List.of(first, second)) {
            for (var row : page.path("tags").path("items")) {
                String ref = row.path("fullRefName").asText();
                require(row.path("fullDirectOid").asText().equals(nativeHostedGit("rev-parse", ref))
                                && row.path("fullPeeledOid").asText().equals(nativeHostedGit("rev-parse", ref + "^{}")),
                        "Date sorting substituted a tag object or target");
            }
        }
        assertRevisionFailure(DATE_TAG_QUERY + "&order=date-desc", 400);
    }

    @Then("the date continuation detects a changed match and isolates unrelated refs")
    public void checkDateTagAdmission() throws Exception {
        String next = tagInventoryLink(revisionJson(DATE_TAG_QUERY), "next");
        assertRevisionFailure(next.replace("date-desc", "version-desc"), 409);
        nativeHostedGit("update-ref", "refs/heads/date-sort-probe", defaultCommit);
        // Keep the unrelated tag visibly present while its direct object is unavailable.
        nativeDatedTagFixture("2040-01-01T00:00:00Z", "tag", "-a", "-m", "Outside the search", "unrelated/date", defaultCommit);
        withUnavailableTagReadObject("refs/tags/unrelated/date", () -> {
            require(versionWindowNames(revisionJson(next)).equals(datedTagNames.subList(64, 72)),
                    "An unrelated unavailable ref affected the filtered date window");
        });
        withUnavailableTagReadObject("refs/tags/" + DATE_TAG_PREFIX + "old", () -> assertRevisionFailure(DATE_TAG_QUERY, 503));
        require(versionWindowNames(revisionJson(next)).equals(datedTagNames.subList(64, 72)),
                "Restoring the date input did not restore the same continuation");
        String original = nativeHostedGit("rev-parse", "refs/tags/" + DATE_TAG_PREFIX + "02");
        moveInventoryTag(DATE_TAG_PREFIX + "02", selectedCommit);
        assertRevisionFailure(next, 409);
        moveInventoryTag(DATE_TAG_PREFIX + "02", original);
    }

    @Then("the browser restores Git date order and hides the window after current READ is revoked")
    public void browseTagCreatorDates() throws Exception {
        browser.setViewport(390, 844, true);
        String tags = origin + "/#/repositories/" + repositoryId + "/tags";
        browser.navigate(tags);
        browser.waitForExpression("!!document.querySelector('[data-tag-row]')", "Open the tag inventory");
        browser.evaluate("document.querySelector('#tag-inventory-term').value = '" + DATE_TAG_PREFIX + "';"
                + "document.querySelector('#tag-inventory-order').value = 'date-desc'");
        browser.keyboardActivate("document.querySelector('[aria-label=\"Tag inventory\"] button[type=submit]')", "Sort by Git date");
        String row = "document.querySelector('[data-tag-row]')?.dataset.tagRow";
        browser.waitForExpression("location.hash.endsWith('/tags/date') && " + row + " === '" + datedTagNames.getFirst() + "'",
                "First matching tag in native date order");
        browser.keyboardActivate("document.querySelector('[data-tag-page=next]')", "Open the second date-ordered page");
        browser.waitForExpression(row + " === '" + datedTagNames.get(64) + "'"
                        + " && document.querySelector('[data-tag-page-status]')?.textContent === 'Page 2'",
                "Read the second native date window");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Date order introduced horizontal overflow");
        browser.reload();
        browser.waitForExpression("location.hash.endsWith('/tags/date') && document.querySelector('#tag-inventory-order')?.value === 'date-desc' && !!" + row,
                "Reload restored the Git date order");
        String next = tagInventoryLink(revisionJson(DATE_TAG_QUERY), "next");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(next, 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-tag-row]')")), "Denied visit retained dated tags");
    }

    private String nativeDatedTagFixture(String when, String... arguments) throws Exception {
        var environment = new java.util.HashMap<>(gitEnvironment());
        environment.put("GIT_AUTHOR_DATE", "2019-01-01T00:00:00Z");
        environment.put("GIT_COMMITTER_DATE", when);
        var command = new java.util.ArrayList<>(List.of("git", "--git-dir=" + hostedRepository()));
        command.addAll(List.of(arguments));
        return runAt(command, environment, directory.resolve("revision-seed")).strip();
    }

    @FunctionalInterface
    private interface CheckedTagRead {
        void run() throws Exception;
    }

    private void withUnavailableTagReadObject(String ref, CheckedTagRead check) throws Exception {
        String oid = nativeHostedGit("rev-parse", ref);
        Path object = hostedRepository().resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = directory.resolve("withheld-tag-" + oid);
        java.nio.file.Files.move(object, withheld);
        try {
            check.run();
        } finally {
            java.nio.file.Files.move(withheld, object);
        }
    }

    @When("version tags and prereleases span more than one inventory page")
    public void seedVersionTags() throws Exception {
        for (int version = 1; version <= 70; version++) {
            nativeHostedGit("update-ref", "refs/tags/release/v1." + version, selectedCommit);
        }
        nativeHostedGit("update-ref", "refs/tags/release/v1.70-rc.2", defaultCommit);
        nativeHostedGit("update-ref", "refs/tags/release/v1.70-rc.10", defaultCommit);
        nativeHostedGit("update-ref", "refs/tags/release/v1.09", selectedCommit);
        nativeHostedGit("config", "--add", "versionsort.suffix", "-rc");
    }

    @Then("the filtered tag windows follow native Git version order and retain exact tag targets")
    public void checkVersionTagWindows() throws Exception {
        var expected = nativeVersionTagNames();
        require(expected.size() == 73 && expected.getFirst().equals("refs/tags/release/v1.70"),
                "The native fixture must include the configured prerelease order");
        var first = revisionJson(VERSION_TAG_QUERY);
        require(first.path("order").asText().equals("version-desc"), "Tags must confirm the selected Git version order");
        var second = revisionJson(tagInventoryLink(first, "next"));
        require(versionWindowNames(first).equals(expected.subList(0, 64)) && versionWindowNames(second).equals(expected.subList(64, 73))
                        && !second.path("_links").has("next") && second.path("page").asInt() == 2,
                "The native tag order must apply to the full matching set before paging");
        require(first.path("tags").equals(revisionJson(tagInventoryLink(second, "prev")).path("tags")),
                "Previous must restore the ordered window");
        require(first.path("tags").path("items").valueStream().allMatch(row -> {
            String expectedTarget = row.path("fullRefName").asText().contains("-rc") ? defaultCommit : selectedCommit;
            return row.path("fullDirectOid").asText().equals(expectedTarget) && row.path("fullPeeledOid").asText().equals(expectedTarget);
        }), "Version sorting altered a Git tag identity");
        var byName = versionWindowNames(revisionJson("/tags?tagLimit=64&q=release/v"));
        require(byName.equals(expected.stream().sorted().limit(64).toList()), "The existing alphabetical order changed");
        assertRevisionFailure(VERSION_TAG_QUERY + "&order=version-desc", 400);
        assertRevisionFailure(VERSION_TAG_QUERY.replace("version-desc", "date"), 400);
    }

    @Then("a version continuation rejects changes to its order or matching inventory")
    public void checkVersionContinuation() throws Exception {
        var first = revisionJson(VERSION_TAG_QUERY);
        String continuation = tagInventoryLink(first, "next");
        assertRevisionFailure(continuation.replace("order=version-desc&", ""), 409);
        assertRevisionFailure(continuation.replace("tagLimit=64", "tagLimit=63"), 409);
        nativeHostedGit("update-ref", "refs/heads/version-sort-probe", defaultCommit);
        require(revisionJson(continuation).path("page").asInt() == 2, "A branch-only change invalidated tag order");
        nativeHostedGit("config", "--unset-all", "versionsort.suffix");
        require(!nativeVersionTagNames().getFirst().equals("refs/tags/release/v1.70"), "Native Git did not change the version order");
        assertRevisionFailure(continuation, 409);
        nativeHostedGit("config", "--add", "versionsort.suffix", "-rc");
        String current = tagInventoryLink(revisionJson(VERSION_TAG_QUERY), "next");
        moveInventoryTag("release/v1.2", defaultCommit);
        assertRevisionFailure(current, 409);
    }

    @Then("the browser preserves version order through paging, retry and reload under current read access")
    public void browseVersionTags() throws Exception {
        browser.setViewport(390, 844, true);
        String tags = origin + "/#/repositories/" + repositoryId + "/tags";
        browser.navigate(tags);
        browser.waitForExpression("!!document.querySelector('[data-tag-row]')", "Open the ordinary tag inventory");
        browser.evaluate("document.querySelector('#tag-inventory-term').value = 'release/v';"
                + "document.querySelector('#tag-inventory-order').value = 'version-desc'");
        browser.keyboardActivate("document.querySelector('[aria-label=\"Tag inventory\"] button[type=submit]')", "Sort matching tags by Git version");
        browser.waitForExpression("location.hash.endsWith('/tags/version')"
                + " && document.querySelector('[data-tag-row]')?.dataset.tagRow === 'refs/tags/release/v1.70'",
                "Navigate to the pinned version order");
        String next = tagInventoryLink(revisionJson(VERSION_TAG_QUERY), "next");
        String request = "/api/repositories/" + repositoryId + next;
        var recovery = new RepositoryReadRecovery(browser, hostedRepository(), ".tag-inventory", "/tags", "[data-tag-row]",
                "[data-ref-inventory-retry]");
        Runnable openNext = () -> browser.physicalClick("document.querySelector('[data-tag-page=next]')", "Next version tag page");
        recovery.failSelectedStorageRead(tags + "/version", openNext, request);
        String status = "document.querySelector('[data-tag-page-status]')";
        recovery.recover(request, "(" + status + "?.textContent === 'Page 2' ? " + status + " : null)");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-tag-row]').length === 9"
                        + " && document.querySelector('#tag-inventory-order').value === 'version-desc'"
                        + " && document.documentElement.scrollWidth <= innerWidth")),
                "Retry lost the sorted tag window, its order or mobile layout");
        browser.reload();
        browser.waitForExpression("location.hash.endsWith('/tags/version')"
                + " && document.querySelector('#tag-inventory-order')?.value === 'version-desc'"
                + " && !!document.querySelector('[data-tag-row]')", "Restore the selected sort order after reload");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(next, 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-tag-row]')")), "Denied visit retained sorted tags");
    }

    private List<String> nativeVersionTagNames() throws Exception {
        return nativeHostedGit("for-each-ref", "--sort=-version:refname", "--format=%(refname)", "refs/tags/release")
                .lines().toList();
    }

    private static List<String> versionWindowNames(tools.jackson.databind.JsonNode body) {
        return body.path("tags").path("items").valueStream().map(row -> row.path("fullRefName").asText()).toList();
    }

    private String nativeHostedGit(String... arguments) throws Exception {
        var command = new java.util.ArrayList<>(List.of("git", "--git-dir=" + hostedRepository()));
        command.addAll(List.of(arguments));
        return runAt(command, gitEnvironment(), directory.resolve("revision-seed")).strip();
    }

    private void moveInventoryTag(String name, String objectId) throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            var update = repository.updateRef("refs/tags/" + name);
            update.setForceUpdate(true);
            update.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(objectId));
            var result = update.update();
            require(result == org.eclipse.jgit.lib.RefUpdate.Result.FORCED
                    || result == org.eclipse.jgit.lib.RefUpdate.Result.FAST_FORWARD, "Could not move " + name + ": " + result);
        }
    }

    private String tagInventoryLink(tools.jackson.databind.JsonNode body, String relation) {
        var link = URI.create(body.path("_links").path(relation).path("href").asText());
        require(origin.getAuthority().equals(link.getAuthority()) && origin.getScheme().equals(link.getScheme())
                && ("/api/repositories/" + repositoryId + "/tags").equals(link.getPath())
                && link.getRawQuery() != null && link.getRawQuery().contains("cursor="),
                "Missing or noncanonical tag page link for " + relation);
        return "/tags?" + link.getRawQuery();
    }

    private String signedTagObject;
    private static final String SIGNED_TAG_ROW = "document.querySelector('[data-tag-row=\"refs/tags/signed-source\"]')";

    @When("Git publishes a signed tag and an unsigned annotation pointing to it")
    public void publishSignedTag() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path signingKey = directory.resolve("fixture-signing-key");
        Path allowedSigners = directory.resolve("fixture-allowed-signers");
        runAt(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", signingKey.toString()), Map.of(), seed);
        Files.writeString(allowedSigners, "operator@example.test " + Files.readString(directory.resolve("fixture-signing-key.pub")));
        runAt(List.of("git", "-c", "gpg.format=ssh", "-c", "user.signingkey=" + signingKey,
                "tag", "-s", "-m", "Signed source", "signed-source", selectedCommit), gitEnvironment(), seed);
        var verified = runAt(List.of("git", "-c", "gpg.format=ssh", "-c", "gpg.ssh.allowedSignersFile=" + allowedSigners,
                "verify-tag", "signed-source"), gitEnvironment(), seed);
        require(verified.contains("Good \"git\" signature"), "Native Git did not verify the isolated SSH fixture");
        runAt(List.of("git", "-c", "tag.gpgSign=false", "tag", "-a", "-m", "Unsigned outer annotation",
                "outer-source", "signed-source"), gitEnvironment(), seed);
        signedTagObject = runAt(List.of("git", "rev-parse", "refs/tags/signed-source"), Map.of(), seed).strip();
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build();
                var git = new org.eclipse.jgit.api.Git(repository)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(
                    new org.eclipse.jgit.transport.RefSpec("+refs/tags/signed-source:refs/tags/signed-source"),
                    new org.eclipse.jgit.transport.RefSpec("+refs/tags/outer-source:refs/tags/outer-source")).call();
        }
    }

    @Then("tag discovery reports signature data only for the directly signed annotation")
    public void checkTagSignatureFacts() throws Exception {
        var signed = revisionJson("/tags?tagLimit=64&q=signed-source").path("tags").path("items").get(0);
        var annotation = signed.path("annotation");
        require(signed.path("fullDirectOid").asText().equals(signedTagObject)
                && signed.path("fullPeeledOid").asText().equals(selectedCommit)
                && annotation.path("signaturePresent").asBoolean(false)
                && annotation.path("message").asText().equals("Signed source")
                && !signed.toString().contains("BEGIN SSH SIGNATURE"), "Missing direct tag signature-presence fact");
        var outer = revisionJson("/tags?tagLimit=64&q=outer-source").path("tags").path("items").get(0);
        require(outer.path("fullPeeledOid").asText().equals(selectedCommit)
                && outer.path("annotation").path("signaturePresent").isBoolean()
                && !outer.path("annotation").path("signaturePresent").asBoolean(),
                "The unsigned outer annotation inherited signature data from the inner tag");
        var light = revisionJson("/tags?tagLimit=64&q=selected-lightweight").path("tags").path("items").get(0);
        require(!light.has("annotation"), "A lightweight tag received an invented annotation");
        require(!revisionJson("/refs?branchLimit=64&tagLimit=64&q=signed-source").toString().contains("signaturePresent"),
                "The combined selector contract disclosed unrelated signature details");
    }

    @Then("mobile Tags identifies the signature as unverified beside the exact tag object")
    public void seeUnverifiedTagSignature() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/tags");
        browser.waitForExpression("!!" + SIGNED_TAG_ROW, "signed tag row in the authorized inventory");
        require(Boolean.TRUE.equals(browser.evaluate(SIGNED_TAG_ROW + ".textContent.includes('" + signedTagObject + "')"
                + " && " + SIGNED_TAG_ROW + ".querySelector('[data-tag-signature]')?.textContent==='Signature present · Unverified'"
                + " && document.querySelectorAll('[data-tag-signature]').length===1"
                + " && document.documentElement.scrollWidth<=document.documentElement.clientWidth"
                + " && document.querySelectorAll('[data-tag-archive]').length===8")),
                "Tags does not disclose unverified signature data beside the direct object at mobile width");
    }

    @When("the signed tag ref moves to its peeled commit")
    public void moveSignedTagToCommit() throws Exception { moveInventoryTag("signed-source", selectedCommit); }

    @Then("fresh Tags no longer shows signature data for that ref")
    public void checkMovedTagSignature() throws Exception {
        var moved = revisionJson("/tags?tagLimit=64&q=signed-source").path("tags").path("items").get(0);
        require(moved.path("form").asText().equals("lightweight")
                && moved.path("fullDirectOid").asText().equals(selectedCommit) && !moved.has("annotation"),
                "A direct tag update retained the old annotation");
        browser.reload();
        browser.waitForExpression(SIGNED_TAG_ROW + "?.textContent.includes('Lightweight')"
                + " && !document.querySelector('[data-tag-signature]')", "signature evidence follows the current tag object");
    }

    @Then("a revoked READ grant conceals tag signature data")
    public void denyTagSignatureFacts() throws Exception {
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure("/tags?tagLimit=64", 404);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-tag-row]')")),
                "Revoked Tags retained a row or its signature evidence");
    }

    @When("hosted Git HEAD names the selected branch while main remains present")
    public void selectSymbolicDefaultForHistory() throws Exception {
        linkHostedHead(SYMBOLIC_DEFAULT);
        require(defaultCommit.equals(revisionJson("/commits?ref=refs%2Fheads%2Fmain").path("capturedTip").asText()),
                "The fixture must keep a distinct explicit main branch");
    }

    @Then("unqualified history reports the selected branch and matches its bounded native Git history")
    public void checkSymbolicDefaultHistory() throws Exception {
        var result = revisionJson("/commits");
        require(SYMBOLIC_DEFAULT.equals(result.path("ref").asText()) && selectedCommit.equals(result.path("capturedTip").asText()),
                "History used main instead of the repository's current symbolic HEAD: " + result.path("ref").asText());
        var expected = runAt(List.of("git", "rev-list", "--max-count=32", selectedCommit), gitEnvironment(),
                directory.resolve("revision-seed")).strip().lines().toList();
        var commits = new java.util.ArrayList<String>();
        result.path("commits").forEach(row -> commits.add(row.path("objectId").asText()));
        require(expected.equals(commits) && result.path("page").path("truncated").asBoolean(),
                "Default history did not retain native Git order or its bound");
    }

    @Then("the Commits view follows that default even while the ref catalog response is unavailable")
    public void checkDefaultHistoryWithoutRefCatalog() {
        browser.navigate("about:blank");
        var checkpoint = browser.markObservations();
        browser.navigateWithStartupScript(origin + "/#/repositories/" + repositoryId + "/commits", """
                const source = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await source(...args);
                    if (response.ok && new URL(response.url).pathname.endsWith('/refs')) {
                        window.refCatalogWasUnavailable = true;
                        return new Response(null, { status: 503 });
                    }
                    return response;
                };
                """);
        browser.waitForExpression("window.refCatalogWasUnavailable===true"
                + " && !!document.querySelector('.commit-object-link')", "Commit history loads after ref catalog failure");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('.commit-object-link').href.endsWith('/" + selectedCommit + "')"))
                        && browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 200
                        && response.pathAndQuery().endsWith("/commits")),
                "The browser did not use unqualified history at the actual default commit");
    }

    @Then("moving symbolic HEAD changes unqualified history")
    public void checkMovedSymbolicHead() throws Exception {
        linkHostedHead("refs/heads/main");
        var after = revisionJson("/commits");
        require("refs/heads/main".equals(after.path("ref").asText()) && defaultCommit.equals(after.path("capturedTip").asText()),
                "Unqualified history did not read the new symbolic default");
    }

    @When("Git HEAD is detached at the selected commit")
    public void detachHeadAtSelectedCommit() throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            var detach = repository.updateRef("HEAD", true);
            detach.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(selectedCommit));
            detach.forceUpdate();
            var head = repository.exactRef("HEAD");
            require(head != null && !head.isSymbolic() && selectedCommit.equals(head.getObjectId().name()),
                    "Fixture did not detach Git HEAD");
        }
    }

    @Then("unqualified tree and history match that exact commit and the ref inventory identifies a detached HEAD")
    public void checkDetachedHeadReads() throws Exception {
        var tree = revisionJson("/tree");
        var pinnedTree = revisionJson("/tree?commitId=" + selectedCommit);
        require(!tree.has("ref") && selectedCommit.equals(tree.path("commitId").asText())
                        && tree.path("entries").equals(pinnedTree.path("entries")),
                "The detached root tree claimed a branch or differed from the exact commit");
        var history = revisionJson("/commits");
        var pinnedHistory = revisionJson("/commits?commitId=" + selectedCommit);
        require(!history.has("ref") && selectedCommit.equals(history.path("capturedTip").asText())
                        && history.path("commits").equals(pinnedHistory.path("commits")),
                "Detached history claimed a branch or differed from the exact commit");
        var refs = revisionJson("/refs?branchLimit=64&tagLimit=64");
        require(!refs.has("defaultBranch") && selectedCommit.equals(refs.path("detachedHead").path("fullCommitOid").asText())
                        && refs.path("branches").path("items").size() >= 2 && !refs.path("tags").path("items").isEmpty(),
                "The detached HEAD inventory did not retain its commit and branch and tag choices");
        refs.path("branches").path("items").forEach(branch ->
                require(!branch.path("default").asBoolean(true), "Detached HEAD appointed a default branch"));
    }

    @Then("the Code view opens without login and follows a file at that captured commit")
    public void openDetachedCodeAndFile() throws Exception {
        browser.navigate("about:blank");
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/code");
        browser.waitForText("Development · No login");
        browser.waitForExpression("!!document.querySelector('[data-browse-root-tree]')"
                + " && !!document.querySelector('[data-latest-commit=\"" + selectedCommit + "\"]')",
                "Code root and latest commit at the detached HEAD");
        browser.waitForExpression("document.querySelector('.revision-selector')?.textContent.includes('"
                + selectedCommit.substring(0, 12) + "')", "Detached commit in the revision selector");
        linkHostedHead("refs/heads/main");
        browser.physicalClick("document.querySelector('[data-browse-root-tree]')", "Detached root directory");
        browser.waitForExpression("location.hash.endsWith('/tree/" + selectedCommit + "')"
                + " && !!document.querySelector('[data-root-entry=\"README.md\"] a')", "Detached root directory at an exact commit");
        browser.physicalClick("document.querySelector('[data-root-entry=\"README.md\"] a')", "Detached README file");
        browser.waitForExpression("location.hash.endsWith('/blob/" + selectedCommit + "/README.md')"
                + " && document.querySelector('.file-blob')?.textContent==='# Selected revision\\n'", "Detached file at an exact commit");
    }

    @Then("an unborn HEAD leaves explicit commit and branch history available")
    public void checkUnbornHeadHistory() throws Exception {
        linkHostedHead("refs/heads/unborn-history-fixture");
        assertRevisionFailure("/commits", 404);
        var pinned = revisionJson("/commits?commitId=" + selectedCommit);
        require(!pinned.has("ref") && selectedCommit.equals(pinned.path("capturedTip").asText())
                && defaultCommit.equals(revisionJson("/commits?ref=refs%2Fheads%2Fmain").path("capturedTip").asText()),
                "An invalid default prevented explicit commit or branch history");
    }

    @Then("reading the detached HEAD requires current repository permission")
    public void checkRevokedDetachedHead() throws Exception {
        detachHeadAtSelectedCommit();
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure("/commits", 403);
        assertRevisionFailure("/tree", 403);
        assertRevisionFailure("/refs?branchLimit=64&tagLimit=64", 404);
    }

    private void linkHostedHead(String ref) throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            repository.updateRef("HEAD").link(ref);
            var head = repository.exactRef("HEAD");
            require(head != null && head.isSymbolic() && ref.equals(head.getTarget().getName()),
                    "Fixture could not set symbolic HEAD to " + ref);
        }
    }

    @Then("exact-commit tree history and file reads agree with the selected Git objects and their bounds")
    public void exactRevisionContent() throws Exception {
        var tree = revisionJson("/tree?commitId=" + selectedCommit);
        require(selectedCommit.equals(tree.path("commitId").asText()), "Tree silently followed HEAD instead of the selected commit");
        require(!tree.has("ref"), "An exact-commit tree claimed a mutable ref");
        require(tree.path("entries").size() == 64 && tree.path("page").path("truncated").asBoolean()
                        && !tree.path("page").path("complete").asBoolean(), "Selected tree lost its explicit bound");
        var nested = revisionJson("/tree?commitId=" + selectedCommit + "&path=docs");
        require(selectedCommit.equals(nested.path("commitId").asText())
                        && nested.path("entries").size() == 1
                        && nested.path("entries").get(0).path("path").asText().equals("docs/guide.txt"),
                "Nested tree did not preserve the selected commit and Git path");
        var history = revisionJson("/commits?commitId=" + selectedCommit);
        require(selectedCommit.equals(history.path("capturedTip").asText()) && !history.has("ref"),
                "History did not preserve exact selection independently of a ref");
        require(history.path("commits").size() == 32 && history.path("page").path("truncated").asBoolean(),
                "Selected history lost its bound");
        require(selectedCommit.equals(history.path("commits").get(0).path("objectId").asText())
                        && !history.toString().contains(defaultCommit), "History mixed in the current default commit");
        var file = revisionJson("/file?commitId=" + selectedCommit + "&path=README.md");
        require(selectedCommit.equals(file.path("commitId").asText())
                        && SELECTED_README.equals(new String(java.util.Base64.getDecoder().decode(file.path("content").asText()),
                        java.nio.charset.StandardCharsets.UTF_8)), "Selected README bytes changed");
        require(defaultCommit.equals(revisionJson("/tree").path("commitId").asText()),
                "Exact selection changed the default HEAD read");
    }

    @When("the original selected branch and tags move or disappear")
    public void moveSelectedRefs() throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            var branch = repository.updateRef("refs/heads/topic/reader's-choice");
            branch.setForceUpdate(true);
            branch.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit));
            var changed = branch.update();
            require(changed == org.eclipse.jgit.lib.RefUpdate.Result.FORCED
                    || changed == org.eclipse.jgit.lib.RefUpdate.Result.FAST_FORWARD, "Fixture did not move selected branch");
            for (String name : List.of("selected-lightweight", "selected-annotated")) {
                var tag = repository.updateRef("refs/tags/" + name);
                tag.setForceUpdate(true);
                require(tag.delete() == org.eclipse.jgit.lib.RefUpdate.Result.FORCED, "Fixture did not remove selected tag");
            }
        }
    }

    @Then("invalid ambiguous missing and non-commit selections fail without falling back to HEAD")
    public void rejectInvalidRevisionSelection() throws Exception {
        for (String oid : List.of("HEAD", "main", "refs/heads/main", selectedCommit + "~0",
                selectedCommit.substring(0, 12), selectedCommit.toUpperCase(java.util.Locale.ROOT),
                "0000000000000000000000000000000000000000", selectedBlob, annotatedTag)) {
            for (String route : List.of("/tree", "/commits", "/file")) {
                String query = "?commitId=" + java.net.URLEncoder.encode(oid, java.nio.charset.StandardCharsets.UTF_8);
                if (route.equals("/file")) query += "&path=README.md";
                assertRevisionFailure(route + query, 404);
            }
        }
        for (String route : List.of("/tree", "/commits", "/file")) {
            String path = route.equals("/file") ? "&path=README.md" : "";
            assertRevisionFailure(route + "?commitId=" + selectedCommit + "&commitId=" + defaultCommit + path, 400);
            assertRevisionFailure(route + "?commitId=" + selectedCommit + "&ref=refs/heads/main" + path, 400);
            assertRevisionFailure(route + "?commitId=" + path, 400);
        }
        assertRevisionFailure("/tree?commitId=" + selectedCommit + "&path=../README.md", 404);
        assertRevisionFailure("/tree?commitId=" + selectedCommit + "&path=README.md", 404);
    }

    @Then("exact-commit reads cannot cross repository identities or survive current read revocation")
    public void denySelectedRevision() throws Exception {
        var created = send("/api/groups/" + subgroupId + "/repositories", "{\"name\":\"other-revision\"}", origin.toString());
        require(created.statusCode() == 201, "Could not create the isolated second repository: " + created.body());
        String other = tools.jackson.databind.json.JsonMapper.builder().build().readTree(created.body()).path("repositoryId").asText();
        require(!other.isBlank(), "Second repository has no stable identity");
        for (String suffix : List.of("/tree?commitId=" + selectedCommit, "/commits?commitId=" + selectedCommit,
                "/file?commitId=" + selectedCommit + "&path=README.md")) {
            var cross = get("/api/repositories/" + other + suffix);
            require(cross.statusCode() == 404 && !cross.body().contains(selectedCommit),
                    "An object from another repository crossed the stable identity boundary");
        }
        if (fileHistory != null) fileHistory.verifyForeign(other);
        if (fileBlame != null) fileBlame.verifyForeign(other);
        if (commitSearch != null) commitSearch.verifyForeign(other);
        if (checkingComparison) {
            var cross = get("/api/repositories/" + other + comparisonQuery(sideCommit, defaultCommit, "direct"));
            require(cross.statusCode() == 404 && !cross.body().contains(defaultCommit), "Comparison crossed repository identity");
        }
        if (inspectedMerge != null) {
            var cross = get("/api/repositories/" + other + "/commit?commitId=" + inspectedMerge);
            require(cross.statusCode() == 404 && !cross.body().contains(inspectedMerge)
                    && !cross.body().contains(MERGE_TITLE), "Commit detail crossed repository identity");
        }
        removeCurrentRepositoryReadGrant();
        for (String suffix : List.of("/tree?commitId=" + selectedCommit, "/commits?commitId=" + selectedCommit,
                "/file?commitId=" + selectedCommit + "&path=README.md")) {
            assertRevisionFailure(suffix, 403);
        }
    }

    tools.jackson.databind.JsonNode revisionJson(String suffix) throws Exception {
        var response = get("/api/repositories/" + repositoryId + suffix);
        require(response.statusCode() == 200, "Revision read failed: " + suffix + " HTTP " + response.statusCode() + " " + response.body());
        var body = tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
        require(repositoryId.equals(body.path("repositoryId").asText()), "Revision response changed repository identity");
        return body;
    }

    void assertRevisionFailure(String suffix, int status) throws Exception {
        var response = get("/api/repositories/" + repositoryId + suffix);
        require(response.statusCode() == status && response.headers().firstValue("Content-Type").orElse("").contains("application/problem+json")
                        && !response.body().contains(selectedCommit) && !response.body().contains(defaultCommit)
                        && !response.body().contains(SELECTED_README),
                "Invalid or denied selection published content: " + suffix + " " + response.statusCode() + " " + response.body());
    }

    @Then("the accessible revision selector lists bounded branches and typed tags without enabling non-commit tags")
    public void revisionSelector() throws Exception {
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build()) {
            for (String prefix : List.of("refs/heads/", "refs/tags/")) {
                for (int index = 0; index < 65; index++) {
                    var update = repository.updateRef(prefix + String.format("z-window-%02d", index));
                    update.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit));
                    require(update.update() == org.eclipse.jgit.lib.RefUpdate.Result.NEW, "Could not populate bounded ref fixture");
                }
            }
        }
        browser.reload();
        browser.waitForExpression("!!document.querySelector('select[aria-label=\"Select revision\"]')", "operational revision selector");
        browser.waitForExpression("document.querySelectorAll('select[aria-label=\"Select revision\"] optgroup option').length===128", "bounded ref options");
        browser.waitForExpression("document.querySelector('.repository-readme-content')?.textContent==='# Current default\\n' && !document.querySelector('.repository-page [data-widget-data-status=\"loading\"]')", "settled revision content before keyboard interaction");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('option[value=\"refs/tags/blob-only\"]').disabled")),
                "A blob tag was offered as a code revision");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('.revision-selector').textContent.includes('First 64 branches') && document.querySelector('.revision-selector').textContent.includes('first 64 tags')")),
                "Truncated reference windows were presented as complete");
        browser.setViewport(390, 844, true);
        browser.evaluate("document.querySelector('select[aria-label=\"Select revision\"]').focus()");
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement.matches('select[aria-label=\"Select revision\"]') && document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "Revision selection is not keyboard focusable or breaks the narrow viewport");
        browser.screenshot(Path.of("/tmp/magrathea-revision-selector-mobile.png"));
        browser.setViewport(1440, 900, false);
    }

    @When("the operator selects an alternate branch and each commit tag")
    public void selectRevisions() throws Exception {
        for (String ref : List.of("refs/heads/topic/reader's-choice", "refs/tags/selected-lightweight", "refs/tags/selected-annotated")) {
            String value = tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(ref);
            browser.evaluate("(() => { const select=document.querySelector('select[aria-label=\"Select revision\"]'); select.value=" + value
                    + "; select.dispatchEvent(new Event('change',{bubbles:true})); })()");
            waitSelectedReadme();
            require(String.valueOf(browser.evaluate("location.hash")).equals("#/repositories/" + repositoryId + "/revision/" + selectedCommit + "/code"),
                    "Selection did not publish a canonical pinned commit link");
        }
    }

    private void waitSelectedReadme() {
        browser.waitForExpression("document.querySelector('.repository-readme-content')?.textContent==='# Selected revision\\n'", "selected README");
        browser.waitForExpression("location.hash.includes('" + selectedCommit + "')", "selected commit location");
    }

    @Then("Code README directory file and history navigation preserve the selected commit")
    public void navigateSelectedRevision() throws Exception {
        browser.physicalClick("document.querySelector('[data-root-entry=\"docs\"] a')", "Selected directory");
        browser.waitForText("guide.txt");
        require(browser.requests().stream().anyMatch(request -> request.pathAndQuery().contains("commitId=" + selectedCommit)
                        && request.pathAndQuery().contains("path=docs")), "Directory navigation lost the selected commit");
        browser.physicalClick("document.querySelector('nav[aria-label=\"Directory path\"] a')", "Selected Code");
        waitSelectedReadme();
        browser.physicalClick("document.querySelector('[data-root-entry=\"README.md\"] a')", "Selected README file");
        browser.waitForExpression("document.querySelector('.file-blob')?.textContent==='# Selected revision\\n'", "selected file bytes");
        browser.reload();
        browser.waitForExpression("document.querySelector('.file-blob')?.textContent==='# Selected revision\\n'", "restored selected file");
        browser.physicalClick("document.querySelector('[data-widget-id=\"commits-navigation\"]')", "Selected history");
        browser.waitForExpression("location.hash.endsWith('/revision/" + selectedCommit + "/commits')", "pinned history link");
        browser.waitForText(selectedCommit.substring(0, 12));
        require(!String.valueOf(browser.evaluate("document.querySelector('.repository-page').textContent")).contains(defaultCommit.substring(0, 12)),
                "Selected history displayed the current default commit");
        browser.reload();
        browser.waitForText(selectedCommit.substring(0, 12));
        browser.physicalClick("document.querySelector('[data-widget-id=\"code-navigation\"]')", "Pinned Code return");
        waitSelectedReadme();
        browser.screenshot(Path.of("/tmp/magrathea-revision-selected.png"));
    }

    @Then("reloading and browser history restore the pinned revision without claiming a moved ref")
    public void restoreSelectedRevision() throws Exception {
        browser.reload();
        waitSelectedReadme();
        require(!String.valueOf(browser.evaluate("document.querySelector('.repository-current-ref').textContent")).contains("topic/reader's-choice"),
                "Pinned snapshot claimed the moved branch");
        browser.evaluate("history.back()");
        browser.waitForExpression("location.hash.endsWith('/revision/" + selectedCommit + "/commits')", "history back");
        browser.waitForText(selectedCommit.substring(0, 12));
        browser.evaluate("history.forward()");
        waitSelectedReadme();
    }

    @Then("unavailable or revoked revision reads clear stale content and controls")
    public void unavailableSelectedRevision() throws Exception {
        Path hosted = hostedRepository();
        Path unavailable = directory.resolve("revision-unavailable.git");
        Files.move(hosted, unavailable);
        browser.reload();
        browser.waitForText("Repository state unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-readme-content') && !document.querySelector('select[aria-label=\"Select revision\"]') && !document.querySelector('.file-blob')")),
                "Unavailable selected content retained stale bytes or choices");
        Files.move(unavailable, hosted);
        browser.reload();
        waitSelectedReadme();
        denySelectedRevision();
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-readme-content') && !document.querySelector('select[aria-label=\"Select revision\"]')")),
                "Revocation retained selected bytes or choices");
    }

    private String inspectedMerge;
    private String sideCommit;
    private String rootCommit;
    private static final String MERGE_TITLE = "Review <actual> changes";

    private CommitWhitespaceJourney commitWhitespace;
    private CommitFilePageJourney commitFilePages;
    private CommitContainmentJourney commitContainment;
    private CommitTagContainmentJourney commitTagContainment;
    private CommitContainmentPagingJourney commitContainmentPaging;
    private CombinedMergeDiffJourney combinedMergeDiff;

    @When("native Git records whitespace and substantive changes in an exact merge")
    public void seedCommitWhitespace() throws Exception {
        commitWhitespace = new CommitWhitespaceJourney(this, browser, directory.resolve("commit-whitespace"),
                hostedRepository(), origin, repositoryId);
        commitWhitespace.seed();
    }

    @Then("the filtered parent comparisons match native Git and the attachment reconstructs the exact tree")
    public void checkCommitWhitespace() throws Exception { commitWhitespace.verify(); }

    @Then("the browser keeps the whitespace view across parent selection, branch movement and reload")
    public void browseCommitWhitespace() throws Exception { commitWhitespace.browse(); }

    @Then("invalid options and revoked READ cannot disclose the filtered comparison or exact diff")
    public void denyCommitWhitespace() throws Exception { commitWhitespace.deny(); }

    @When("native Git records a commit with three file windows and a rename across them")
    public void seedCommitFilePages() throws Exception {
        commitFilePages = new CommitFilePageJourney(this, browser, directory.resolve("commit-file-pages"),
                hostedRepository(), origin, repositoryId);
        commitFilePages.seed();
    }

    @Then("every changed-file window matches the exact native Git comparison in forward and reverse navigation")
    public void checkCommitFilePages() throws Exception { commitFilePages.verify(); }

    @Then("the browser preserves the file page and whitespace choice after the default branch advances")
    public void browseCommitFilePages() throws Exception { commitFilePages.browse(); }

    @Then("unavailable, invalid and denied file pages expose no changed paths")
    public void denyCommitFilePages() throws Exception { commitFilePages.deny(); }

    @Then("the file filter selects the native Git paths and rename pairs before paging")
    public void checkCommitFileFilter() throws Exception { commitFilePages.verifyFilter(); }

    @Then("the browser finds a later file and restores the filter and page after the default branch moves")
    public void browseCommitFileFilter() throws Exception { commitFilePages.browseFilter(); }

    @Then("invalid and denied file filters expose no changed paths")
    public void denyCommitFileFilter() throws Exception { commitFilePages.denyFilter(); }

    @Then("every admitted page offers the exact complete attachment that Git can apply and reverse")
    public void checkCommitPageAttachment() throws Exception { commitFilePages.verifyAttachment(); }

    @Then("the browser saves the complete diff from a later filtered page after the default branch advances")
    public void browseCommitPageAttachment() throws Exception { commitFilePages.browseAttachment(); }

    @Then("exhausted attachment limits and revoked READ withhold the complete download")
    public void denyCommitPageAttachment() throws Exception { commitFilePages.denyAttachment(); }

    @When("a later file window contains text changes with separate default Git hunks")
    public void seedCommitContext() throws Exception {
        commitFilePages = new CommitFilePageJourney(this, browser, directory.resolve("commit-file-pages"),
                hostedRepository(), origin, repositoryId);
        commitFilePages.seedContext();
    }

    @Then("expanded context matches native Git hunks without changing the attachment or line totals")
    public void verifyCommitContext() throws Exception { commitFilePages.verifyContext(); }

    @Then("the browser restores the expanded file window and opens an added context line in the exact parent")
    public void browseCommitContext() throws Exception { commitFilePages.browseContext(); }

    @Then("expanded context keeps bounded unified output and rejects invalid or denied requests")
    public void checkCommitContextLimits() throws Exception { commitFilePages.checkContextLimits(); }

    @When("Git records a three-parent resolution with a one-parent change, committed attributes and bounded failure cases")
    public void seedCombinedMergeDiff() throws Exception {
        combinedMergeDiff = new CombinedMergeDiffJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository());
        combinedMergeDiff.seedMerge();
    }

    @When("a three-parent merge has individually stored objects and unchanged committed attributes")
    public void seedCombinedDiffObjectFaults() throws Exception {
        combinedMergeDiff = new CombinedMergeDiffJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository());
        combinedMergeDiff.seedObjectFaults();
    }

    @Then("a missing required source blob stops the combined diff and keyboard retry recovers the same merge after the branch moves")
    public void recoverRequiredCombinedDiffBlob() throws Exception { combinedMergeDiff.recoverRequiredMergeBlob(); }

    @Then("unavailable parents, trees and applicable attributes stop the combined diff before publishing output")
    public void checkRequiredCombinedDiffInputs() throws Exception { combinedMergeDiff.checkRequiredInputs(); }

    @Then("a missing object outside the combined changes leaves the native output intact")
    public void checkIndependentCombinedDiffObjects() throws Exception { combinedMergeDiff.checkIndependentObjects(); }

    @Then("fresh repository READ conceals the unavailable merge inputs from a denied retry")
    public void denyCombinedDiffObjectRetry() throws Exception { combinedMergeDiff.denyObjectRetry(); }

    @Then("combined merge inspection agrees with native Git and handles empty and unavailable output")
    public void checkCombinedMergeDiff() throws Exception { combinedMergeDiff.checkGit(); }

    @Then("the browser opens the combined diff at the exact merge after the branch advances")
    public void browseCombinedMergeDiff() throws Exception { combinedMergeDiff.checkBrowser(); }

    @Then("a revoked repository grant conceals the combined diff")
    public void denyCombinedMergeDiff() throws Exception {
        removeCurrentRepositoryReadGrant();
        combinedMergeDiff.checkDenied();
    }

    @When("the Git branch inventory contains exact, merged, unrelated and more than one window of matching tips")
    public void seedCommitContainment() throws Exception {
        commitContainment = new CommitContainmentJourney(this, browser, origin, hostedRepository(), repositoryId,
                sideCommit, inspectedMerge, defaultCommit);
        commitContainment.seed();
    }

    @Then("the authorized containment window agrees with native Git and rejects a concurrent ref generation")
    public void checkCommitContainment() throws Exception { commitContainment.checkInitial(); }

    @Then("the commit view refreshes containment after a branch moves and opens the captured code")
    public void browseCommitContainment() throws Exception { commitContainment.browserJourney(); }

    @Then("a revoked repository grant conceals the containment window")
    public void denyCommitContainment() throws Exception { commitContainment.checkDenied(); }

    @When("local Git tags name the inspected commit, later merges and unrelated or non-commit objects")
    public void seedCommitTagContainment() throws Exception {
        commitTagContainment = new CommitTagContainmentJourney(this, browser, origin, hostedRepository(), repositoryId,
                sideCommit, inspectedMerge, defaultCommit);
        commitTagContainment.seed();
    }

    @Then("the authorized containing tag window agrees with native Git and rejects a concurrent tag generation")
    public void checkCommitTagContainment() throws Exception { commitTagContainment.checkInitial(); }

    @Then("the commit view refreshes containing tags after a tag moves and opens the captured tagged revision")
    public void browseCommitTagContainment() throws Exception { commitTagContainment.browse(); }

    @Then("a revoked repository grant conceals the containing tag window")
    public void denyCommitTagContainment() throws Exception { commitTagContainment.deny(); }

    @Then("the containing tag and branch continuations recover every native Git result in order")
    public void checkCommitContainmentPaging() throws Exception {
        commitContainmentPaging = new CommitContainmentPagingJourney(this, browser, origin, hostedRepository(), repositoryId,
                sideCommit, inspectedMerge, defaultCommit);
        commitContainmentPaging.verifyWindows();
    }

    @Then("the browser pages with the keyboard and preserves the captured links across ref changes")
    public void browseCommitContainmentPaging() throws Exception { commitContainmentPaging.browse(); }

    @Then("invalid, stale and denied continuations publish no containing refs")
    public void denyCommitContainmentPaging() throws Exception { commitContainmentPaging.deny(); }

    @When("the inspected history includes a merge with distinct parents and binary and oversized changes")
    public void createInspectionFixture() throws Exception {
        Path seed = directory.resolve("revision-seed");
        try (var git = org.eclipse.jgit.api.Git.open(seed.toFile())) {
            rootCommit = runAt(List.of("git", "rev-list", "--max-parents=0", "HEAD"), Map.of(), seed).strip();
            git.checkout().setCreateBranch(true).setName("inspection-side").setStartPoint(selectedCommit).call();
            git.rm().addFilepattern("docs/guide.txt").call();
            Files.write(seed.resolve("binary.bin"), new byte[]{0, 1, 2});
            Files.writeString(seed.resolve("large.txt"), "z".repeat(70_000));
            Files.writeString(seed.resolve("review.txt"), "approved change\n");
            git.add().addFilepattern(".").call();
            sideCommit = git.commit().setMessage("Reviewed content").setAuthor("Reviewer", "review@example.test").call().name();
            git.checkout().setName("main").call();
            runAt(List.of("git", "merge", "--no-ff", "inspection-side", "-m", MERGE_TITLE, "-m", "Review notes"), gitEnvironment(), seed);
            inspectedMerge = git.getRepository().resolve("HEAD").name();
        }
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder().setGitDir(hostedRepository().toFile()).setBare().build();
                var hosted = new org.eclipse.jgit.api.Git(repo)) {
            hosted.fetch().setRemote(seed.toUri().toString()).setRefSpecs(
                    new org.eclipse.jgit.transport.RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
    }

    @Then("history identifies the real author title and timestamp of the tip")
    public void verifyHistoryMetadata() throws Exception {
        var metadata = revisionJson("/commits?commitId=" + inspectedMerge).path("commits").get(0).path("metadata");
        require(MERGE_TITLE.equals(metadata.path("title").asText()), "History has no matching Git commit title");
        var seed = directory.resolve("revision-seed");
        for (var field : Map.of("author", "%an", "committer", "%cn", "authoredAt", "%at", "committedAt", "%ct").entrySet()) {
            String expected = runAt(List.of("git", "show", "-s", "--format=" + field.getValue(), inspectedMerge), Map.of(), seed).strip();
            if (field.getKey().endsWith("At")) expected = java.time.Instant.ofEpochSecond(Long.parseLong(expected)).toString();
            require(expected.equals(metadata.path(field.getKey()).asText()), "Incorrect Git metadata: " + field.getKey());
        }
    }

    @Then("the graph shows the captured tip and real merge parents and restores its selected window after the branch moves")
    public void openCapturedCommitGraph() throws Exception {
        String revision = origin + "/#/repositories/" + repositoryId + "/revision/" + inspectedMerge;
        browser.setViewport(390, 844, true);
        browser.navigate(revision + "/commits");
        browser.waitForText(MERGE_TITLE);
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-open-commit-graph]')")),
                "The selected history has no commit graph destination");
        browser.evaluate("document.querySelector('[data-open-commit-graph]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForExpression("location.href === '" + revision + "/graph' && !!document.querySelector('[data-commit-graph] canvas')",
                "The graph draws the exact history window");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-current-ref')"
                + " && document.querySelector('[data-graph-tip]')?.textContent.includes('" + inspectedMerge.substring(0, 12) + "')")),
                "The captured graph displayed a mutable or unavailable ref status");
        String node = "document.querySelector('[data-graph-node=\"" + inspectedMerge + "\"]')";
        var nativeParents = runAt(List.of("git", "show", "-s", "--format=%P", inspectedMerge), Map.of(),
                directory.resolve("revision-seed")).strip();
        require(nativeParents.equals(browser.evaluate("[..." + node + ".querySelectorAll('[data-graph-parent]')].map(link => link.dataset.graphParent).join(' ')")),
                "The graph parent links differ from native Git parent order");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const canvas = document.querySelector('[data-commit-graph] canvas');
                  const painted = canvas.getContext('2d').getImageData(0, 0, canvas.width, canvas.height).data;
                  return canvas.getAttribute('aria-hidden') === 'true' && painted.some((value, index) => index % 4 === 3 && value > 0)
                    && document.documentElement.scrollWidth <= document.documentElement.clientWidth;
                })()
                """)), "The mobile graph did not draw or overflowed the viewport");
        browser.evaluate(node + ".querySelector('summary').focus()");
        browser.pressKey("Enter", "Enter", 13);
        require(Boolean.TRUE.equals(browser.evaluate(node + ".querySelector('details').open")), "Parents are unreachable from the keyboard");
        require(Boolean.TRUE.equals(browser.evaluate("(() => {const dot = " + node + ".querySelector('.commit-graph__node')?.getBoundingClientRect();"
                + " return dot && dot.width === dot.height;})()")), "Opening the parents distorted the graph node");
        browser.physicalClick(node + ".querySelector('[data-graph-parent]')", "Inspect the exact first Git parent");
        browser.waitForExpression("location.hash.endsWith('/commits/" + defaultCommit + "')", "Parent link opens the exact object");
        browser.back();
        browser.waitForExpression("!!" + node, "Back restores the captured graph");
        String next = revisionJson("/commits?commitId=" + inspectedMerge).path("page").path("nextCursor").asText();
        require(!next.isBlank(), "The graph fixture needs another history page");
        browser.physicalClick("document.querySelector('[data-history-next]')", "Open older graph commits");
        browser.waitForExpression("location.href === '" + revision + "/graph/after/" + next + "' && !!document.querySelector('[data-graph-node]')",
                "The graph continuation retains the same captured revision");
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder().setGitDir(hostedRepository().toFile()).setBare().build()) {
            var update = repo.updateRef("refs/heads/main");
            update.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit));
            require(update.forceUpdate() == org.eclipse.jgit.lib.RefUpdate.Result.FORCED, "Fixture could not move the default ref");
        }
        browser.reload();
        browser.waitForExpression("location.href === '" + revision + "/graph/after/" + next + "' && !!document.querySelector('[data-graph-node]')",
                "Graph reload keeps the window after the default ref moves");
        var older = revisionJson("/commits?commitId=" + inspectedMerge + "&cursor=" + next).path("commits");
        var expected = new java.util.ArrayList<String>();
        older.forEach(commit -> expected.add(commit.path("objectId").asText()));
        expected.sort(String::compareTo);
        require(String.join(" ", expected).equals(browser.evaluate("[...document.querySelectorAll('[data-graph-node]')]"
                + ".map(row => row.dataset.graphNode).sort().join(' ')")),
                "The continued graph differs from its authorized history window");
        browser.physicalClick("document.querySelector('[data-graph-commit-list]')", "View the selected window as a commit list");
        browser.waitForExpression("location.href === '" + revision + "/commits/after/" + next + "' && !!document.querySelector('[data-history-commit]')",
                "The list alternative retains the graph continuation");
    }

    @Then("a temporary graph read failure retries that same authorized history window")
    public void recoverCapturedCommitGraph() throws Exception {
        String next = revisionJson("/commits?commitId=" + inspectedMerge).path("page").path("nextCursor").asText();
        String destination = origin + "/#/repositories/" + repositoryId + "/revision/" + inspectedMerge + "/graph/after/" + next;
        String request = "/api/repositories/" + repositoryId + "/commits?commitId=" + inspectedMerge + "&cursor=" + next;
        var recovery = new RepositoryReadRecovery(browser, hostedRepository(), "[data-commit-history]", "/commits",
                "[data-commit-graph]", "[data-commit-history-retry]");
        recovery.failSelectedStorageRead(destination,
                () -> browser.physicalClick("document.querySelector('[data-open-commit-graph]')", "Open the older graph window"), request);
        recovery.recover(request, "document.querySelector('#commit-graph-title')");
        browser.waitForExpression("!!document.querySelector('[data-graph-node]')", "The authorized graph window is restored");
    }

    @Then("a window with more lanes than the graph can draw keeps its parent links and requires current READ")
    public void widenAndRevokeCommitGraph() throws Exception {
        Path seed = directory.resolve("revision-seed");
        String tree = runAt(List.of("git", "rev-parse", selectedCommit + "^{tree}"), Map.of(), seed).strip();
        var merge = new java.util.ArrayList<>(List.of("git", "commit-tree", tree, "-m", "Wide graph merge"));
        for (int lane = 1; lane <= 7; lane++) {
            String parent = runAt(List.of("git", "commit-tree", tree, "-p", selectedCommit,
                    "-m", "Independent graph lane " + lane), gitEnvironment(), seed).strip();
            merge.add("-p");
            merge.add(parent);
        }
        String tip = runAt(merge, gitEnvironment(), seed).strip();
        updateComparisonBranch(tip);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/revision/" + tip + "/graph");
        browser.waitForText("This window has too many paths to draw.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-commit-graph] canvas')"
                + " && document.querySelector('[data-graph-node=\"" + tip + "\"]').querySelectorAll('[data-graph-parent]').length === 7")),
                "A wide graph retained an inaccurate drawing or lost an exact parent link");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure("/commits?commitId=" + tip, 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-commit-graph], [data-graph-parent]')")),
                "Revoked repository access retained graph or parent data");
    }

    private tools.jackson.databind.JsonNode inspection(String oid, String parent) throws Exception {
        return revisionJson("/commit?commitId=" + oid + (parent == null ? "" : "&parentId=" + parent));
    }

    private CommitPatchDownloadJourney commitPatchDownload;

    @Then("Git can apply the downloaded selected-parent diff to reconstruct the exact commit tree")
    public void verifyCommitPatchDownload() throws Exception {
        commitPatchDownload = new CommitPatchDownloadJourney(this, browser, origin, directory, hostedRepository(),
                repositoryId, inspectedMerge, defaultCommit, sideCommit);
        commitPatchDownload.checkSelectedParent();
    }

    @Then("the root diff applies to an empty tree while partial comparisons withhold the attachment")
    public void verifyRootAndPartialCommitPatch() throws Exception { commitPatchDownload.checkRootAndPartial(rootCommit); }

    @Then("the browser downloads the selected parent diff by keyboard and discards a superseded response")
    public void verifyCommitPatchDownloadBrowser() throws Exception { commitPatchDownload.checkBrowser(); }

    @Then("revoking repository read prevents another download using the previously advertised link")
    public void verifyCommitPatchDownloadRevocation() throws Exception {
        removeCurrentRepositoryReadGrant();
        commitPatchDownload.checkRevoked();
    }

    private static final String COMMIT_PATCH_REL = "urn:magrathea-git:rel:commit-patch";
    private String binaryRoot;
    private String binaryOrdinary;
    private String binarySide;
    private String binaryMerge;
    private String binaryMergePatch;
    private String binaryPatchSpill;

    private static final String MAILBOX_REL = "urn:magrathea-git:rel:commit-mailbox-patch";
    private static final String MAILBOX_ACTION = "document.querySelector('[data-download-commit-mailbox-patch]')";
    private String mailboxCommit;
    private String ordinaryMailbox;

    @When("Git records an ordinary commit with a distinct author, a multiline message and a tracked diff attribute")
    public void seedCommitMailboxAuthor() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", binaryOrdinary), gitEnvironment(), seed);
        Files.writeString(seed.resolve(".gitattributes"), "data.txt -diff\n");
        Files.writeString(seed.resolve("data.txt"), "Render this text as a binary Git change.\n");
        runAt(List.of("git", "add", "--all"), gitEnvironment(), seed);
        runAt(List.of("git", "commit", "--author=Mélanie Example <melanie@example.test>",
                "--date=2025-01-03T11:12:13+02:00", "-m", "Conserve les données", "-m",
                "Keep the captured diff attribute.\nRetain the second line."), gitEnvironment(), seed);
        mailboxCommit = runAt(List.of("git", "rev-parse", "HEAD"), gitEnvironment(), seed).strip();
        updateComparisonBranch(mailboxCommit);
    }

    @Then("root and ordinary commit mailbox patches match native Git and apply with the original authorship and message")
    public void verifyCommitMailboxPatches() throws Exception {
        assertAppliesMailbox(binaryRoot, null, "root");
        ordinaryMailbox = assertAppliesMailbox(mailboxCommit, binaryOrdinary, "ordinary");
    }

    private String assertAppliesMailbox(String commit, String parent, String name) throws Exception {
        Path seed = directory.resolve("revision-seed");
        String expected = runAt(List.of("git", "--attr-source=" + commit, "format-patch", "--stdout", "--no-signature", "--binary",
                "--full-index", "--no-ext-diff", "--no-textconv", "--no-notes", "--root", "-1", commit, "--"),
                gitEnvironment(), seed);
        require(expected.contains("GIT binary patch\n") && expected.startsWith("From " + commit + " "),
                "Native Git did not produce a mailbox patch for the binary fixture");
        String href = inspection(commit, parent).path("_links").path(MAILBOX_REL).path("href").asText();
        require(href.equals(origin + "/api/repositories/" + repositoryId + mailboxPath(commit)),
                "An exact root or ordinary commit did not advertise its Git mailbox patch");
        var response = get(href);
        require(response.statusCode() == 200 && response.body().equals(expected)
                && response.headers().firstValue("Cache-Control").orElse("").equals("no-store")
                && response.headers().firstValue("Content-Disposition").orElse("").contains(mailboxFilename(commit)),
                "The attachment did not preserve the complete native Git mailbox representation");
        Path patch = Files.writeString(directory.resolve(name + ".patch"), response.body());
        Path destination = directory.resolve("apply-mailbox-" + name);
        if (parent == null) {
            Files.createDirectory(destination);
            runAt(List.of("git", "init", "--initial-branch=main"), gitEnvironment(), destination);
        } else {
            runAt(List.of("git", "worktree", "add", "--detach", destination.toString(), parent), gitEnvironment(), seed);
        }
        var importer = new java.util.HashMap<>(gitEnvironment());
        importer.put("GIT_COMMITTER_NAME", "Mailbox Importer");
        importer.put("GIT_COMMITTER_EMAIL", "importer@example.test");
        runAt(List.of("git", "am", patch.toString()), importer, destination);
        String format = "--format=%T%n%an%n%ae%n%aI%n%B";
        require(runAt(List.of("git", "show", "-s", format, "HEAD"), gitEnvironment(), destination)
                .equals(runAt(List.of("git", "show", "-s", format, commit), gitEnvironment(), seed))
                && runAt(List.of("git", "show", "-s", "--format=%cn", "HEAD"), gitEnvironment(), destination)
                        .strip().equals("Mailbox Importer"), "Git am did not preserve the tree, original author, date and message");
        return response.body();
    }

    @Then("the merge has no single-commit mailbox patch and mailbox downloads reject other query fields")
    public void verifyCommitMailboxSelection() throws Exception {
        for (String parent : List.of(binaryOrdinary, binarySide)) {
            var links = inspection(binaryMerge, parent).path("_links");
            require(links.has(COMMIT_PATCH_REL) && !links.has(MAILBOX_REL),
                    "A merge must keep its direct-parent diff without advertising a mailbox patch");
        }
        assertRevisionFailure(mailboxPath(binaryMerge), 422);
        assertRevisionFailure(mailboxPath(binaryOrdinary) + "&parentId=" + binaryRoot, 400);
        assertRevisionFailure(mailboxPath(binaryOrdinary) + "&commitId=" + binaryRoot, 400);
        assertRevisionFailure(mailboxPath("HEAD"), 404);
    }

    @Then("an over-budget mailbox response contains no partial attachment")
    public void rejectOversizedMailboxPatch() throws Exception {
        Path seed = directory.resolve("revision-seed");
        byte[] blob = new byte[65_537];
        Files.write(seed.resolve("over-mailbox-budget.bin"), blob);
        String oversized = commitComparisonFixture(seed, "Exceed a Git diff blob limit");
        updateComparisonBranch(oversized);
        require(!inspection(oversized, mailboxCommit).path("_links").has(MAILBOX_REL),
                "An over-budget comparison advertised a mailbox attachment");
        var response = get("/api/repositories/" + repositoryId + mailboxPath(oversized));
        require(response.statusCode() == 413 && response.headers().firstValue("Content-Disposition").isEmpty()
                && !response.body().contains("GIT binary patch"), "A partial mailbox patch escaped its work limits");
    }

    @Then("the no-login browser saves the same mailbox patch after branch movement and revoked READ denies the link")
    public void downloadCommitMailboxPatch() throws Exception {
        updateComparisonBranch(defaultCommit);
        Path downloads = Files.createDirectory(directory.resolve("mailbox-downloads"));
        browser.allowDownloads(downloads);
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits/" + mailboxCommit);
        browser.waitForExpression("!!" + MAILBOX_ACTION, "Exact commit offers a Git mailbox patch");
        browser.keyboardActivate(MAILBOX_ACTION, "Download the Git mailbox patch");
        Path saved = downloads.resolve(mailboxFilename(mailboxCommit));
        long deadline = System.nanoTime() + java.time.Duration.ofSeconds(10).toNanos();
        while (!Files.isRegularFile(saved) && System.nanoTime() < deadline) Thread.sleep(25);
        require(Files.isRegularFile(saved) && Files.readString(saved).equals(ordinaryMailbox),
                "The browser did not save the mailbox patch for the pinned commit");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(mailboxPath(mailboxCommit), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + MAILBOX_ACTION)), "Revoked READ retained the mailbox action");
    }

    private static String mailboxPath(String commit) { return "/commit-mailbox-patch?commitId=" + commit; }

    private static String mailboxFilename(String commit) { return "commit-" + commit.substring(0, 12) + ".patch"; }

    @When("the repository contains a binary root, an ordinary binary change and a merge with binary changes against both parents")
    public void seedBinaryCommitAttachments() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--orphan", "binary-attachments"), gitEnvironment(), seed);
        Files.writeString(seed.resolve("README.md"), "Binary comparison fixture\n");
        Files.write(seed.resolve("café asset.bin"), new byte[]{0, 1, 2, 3});
        Files.write(seed.resolve("remove.bin"), new byte[]{0, 41, 43});
        Files.write(seed.resolve("rename.bin"), new byte[]{0, 14, 17, 28});
        binaryRoot = commitComparisonFixture(seed, "Create a root with binary objects");
        runAt(List.of("git", "branch", "binary-side"), gitEnvironment(), seed);
        Files.write(seed.resolve("café asset.bin"), new byte[]{0, 5, 7, 11});
        Files.delete(seed.resolve("remove.bin"));
        Files.move(seed.resolve("rename.bin"), seed.resolve("renamed.bin"));
        binaryOrdinary = commitComparisonFixture(seed, "Modify, remove and rename binary files");
        runAt(List.of("git", "switch", "binary-side"), gitEnvironment(), seed);
        Files.write(seed.resolve("side.bin"), new byte[]{0, 9, 17, 25});
        Files.writeString(seed.resolve("side.txt"), "The other parent contributed a patch.\n");
        binarySide = commitComparisonFixture(seed, "Add a binary and text file in the other parent");
        runAt(List.of("git", "switch", "binary-attachments"), gitEnvironment(), seed);
        runAt(List.of("git", "merge", "--no-ff", "binary-side", "-m", "Merge binary parents"), gitEnvironment(), seed);
        binaryMerge = runAt(List.of("git", "rev-parse", "HEAD"), Map.of(), seed).strip();
        updateComparisonBranch(binaryMerge);
    }

    @Then("native Git applies and reverses each complete binary commit attachment against its exact base")
    public void verifyBinaryCommitAttachments() throws Exception {
        Path seed = directory.resolve("revision-seed");
        String root = readBinaryCommitAttachment(binaryRoot, null);
        Path patch = Files.writeString(directory.resolve("binary-root.diff"), root);
        Path empty = Files.createDirectory(directory.resolve("empty-binary-root"));
        runAt(List.of("git", "init", "--initial-branch=main"), gitEnvironment(), empty);
        String emptyTree = runAt(List.of("git", "write-tree"), Map.of(), empty).strip();
        runAt(List.of("git", "apply", "--index", patch.toString()), Map.of(), empty);
        require(runAt(List.of("git", "write-tree"), Map.of(), empty).strip()
                .equals(runAt(List.of("git", "rev-parse", binaryRoot + "^{tree}"), Map.of(), seed).strip()),
                "The attachment did not reconstruct the binary root");
        runAt(List.of("git", "apply", "--index", "--reverse", patch.toString()), Map.of(), empty);
        require(emptyTree.equals(runAt(List.of("git", "write-tree"), Map.of(), empty).strip()), "The root patch did not reverse to empty");
        verifyBinaryCommitPatch(binaryOrdinary, binaryRoot, "ordinary-binary");
        String first = verifyBinaryCommitPatch(binaryMerge, binaryOrdinary, "first-binary-parent");
        binaryMergePatch = verifyBinaryCommitPatch(binaryMerge, binarySide, "second-binary-parent");
        require(!first.equals(binaryMergePatch) && first.contains("+The other parent contributed a patch.")
                && binaryMergePatch.contains("rename from rename.bin\n"), "The two exact parent attachments lost their distinct changes");
        assertRevisionFailure("/commit-patch?commitId=" + binaryMerge, 404);
        assertRevisionFailure("/commit-patch?commitId=" + binaryMerge + "&parentId=" + binaryRoot, 404);
    }

    private String verifyBinaryCommitPatch(String commit, String parent, String label) throws Exception {
        String attachment = readBinaryCommitAttachment(commit, parent);
        Path patch = Files.writeString(directory.resolve(label + ".diff"), attachment);
        applyAndReverseComparisonPatch(patch, parent, commit, label);
        return attachment;
    }

    private String readBinaryCommitAttachment(String commit, String parent) throws Exception {
        String path = binaryCommitPatchPath(commit, parent);
        String advertised = inspection(commit, parent).path("_links").path(COMMIT_PATCH_REL).path("href").asText();
        require((origin + "/api/repositories/" + repositoryId + path).equals(advertised),
                "The bounded binary commit did not advertise its exact attachment");
        var response = get(advertised);
        require(response.statusCode() == 200 && response.body().contains("GIT binary patch\n")
                && response.headers().firstValue("Content-Type").orElse("").equals("text/x-diff")
                && response.headers().firstValue("Content-Disposition").orElse("").contains(binaryCommitPatchFilename(commit, parent))
                && response.headers().firstValue("Cache-Control").orElse("").equals("no-store"),
                "The binary attachment did not use the exact Git diff transport");
        return response.body();
    }

    @Then("the commit detail withholds the attachment when a blob or the serialized diff exceeds its limit")
    public void verifyBinaryCommitPatchLimits() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Files.write(seed.resolve("over-limit.bin"), new byte[65_537]);
        String oversized = commitComparisonFixture(seed, "Exceed one binary blob limit");
        updateComparisonBranch(oversized);
        assertBinaryCommitPatchLimit(oversized, binaryMerge, "TOO_LARGE");
        runAt(List.of("git", "switch", "--detach", binaryMerge), gitEnvironment(), seed);
        var random = new java.util.Random(173542L);
        for (String name : List.of("first.bin", "second.bin")) {
            byte[] data = new byte[60 * 1024];
            random.nextBytes(data);
            data[0] = 0;
            Files.write(seed.resolve(name), data);
        }
        binaryPatchSpill = commitComparisonFixture(seed, "Exceed the serialized binary patch limit");
        updateComparisonBranch(binaryPatchSpill);
        assertBinaryCommitPatchLimit(binaryPatchSpill, binaryMerge, "BINARY");
    }

    private void assertBinaryCommitPatchLimit(String commit, String parent, String previewStatus) throws Exception {
        var detail = inspection(commit, parent);
        require(!detail.path("_links").has(COMMIT_PATCH_REL) && !detail.path("changes").isEmpty()
                && detail.path("changes").valueStream().allMatch(file -> previewStatus.equals(file.path("status").asText())),
                "An over-budget patch was advertised or hid its file previews");
        var result = get("/api/repositories/" + repositoryId + binaryCommitPatchPath(commit, parent));
        require(result.statusCode() == 413 && result.headers().firstValue("Content-Disposition").isEmpty()
                && !result.body().contains("GIT binary patch"), "An over-budget patch was partly published");
    }

    @Then("the browser saves the selected binary merge diff after branch movement and denies the old link after read revocation")
    public void verifyBinaryCommitBrowserDownload() throws Exception {
        updateComparisonBranch(binaryMerge);
        browser.setViewport(390, 844, true);
        String address = origin + "/#/repositories/" + repositoryId + "/commits/" + binaryMerge + "/parents/" + binarySide;
        browser.navigate(address);
        browser.waitForText("Binary content");
        updateComparisonBranch(binaryPatchSpill);
        browser.reload();
        String action = "document.querySelector('[data-download-commit-patch]')";
        browser.waitForExpression("!!" + action, "The selected binary attachment survived reload after the branch moved");
        Path downloads = Files.createDirectory(directory.resolve("binary-commit-download"));
        browser.allowDownloads(downloads);
        browser.keyboardActivate(action, "Download the binary Git diff");
        Path saved = downloads.resolve(binaryCommitPatchFilename(binaryMerge, binarySide));
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The browser saved the binary commit attachment")
                && address.equals(browser.evaluate("location.href")) && Files.readString(saved).equals(binaryMergePatch),
                "The browser did not save the captured binary merge diff");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(binaryCommitPatchPath(binaryMerge, binarySide), 403);
        browser.keyboardActivate(action, "Try the old binary attachment after revocation");
        browser.waitForText("You do not have read access to this diff.");
    }

    private static String binaryCommitPatchPath(String commit, String parent) {
        return "/commit-patch?commitId=" + commit + (parent == null ? "" : "&parentId=" + parent);
    }

    private static String binaryCommitPatchFilename(String commit, String parent) {
        return "commit-" + commit.substring(0, 12) + "-" + (parent == null ? "root" : parent.substring(0, 12)) + ".diff";
    }

    private SubmoduleDiffJourney submoduleDiff;
    private SymbolicLinkDiffJourney symbolicLinkDiff;
    private DiffFileVersionsJourney diffFileVersions;

    @When("Git records different entry versions across two merge parents and a paged comparison")
    public void seedDiffFileVersions() throws Exception {
        diffFileVersions = new DiffFileVersionsJourney(this, browser, directory, origin, repositoryId);
        diffFileVersions.seed();
    }

    @Then("the commit diff advertises available entries for the exact selected parent and commit")
    public void verifyCommitVersions() throws Exception { diffFileVersions.verifyCommit(); }

    @Then("comparison file links use the effective base for each method")
    public void verifyComparisonVersions() throws Exception { diffFileVersions.verifyCompare(); }

    @Then("the numbered comparison hunks agree with Git within the displayed line budget")
    public void verifyNumberedComparison() throws Exception { diffFileVersions.verifyNumberedComparison(); }

    @Then("the browser follows both sides of the split diff and restores the exact layout and file page")
    public void browseNumberedComparison() throws Exception { diffFileVersions.browseNumberedComparison(); }

    @Then("the expanded comparison matches context from both native Git methods and keeps its exact patch")
    public void verifyComparisonContext() throws Exception { diffFileVersions.verifyContext(); }

    @Then("the browser preserves the expanded comparison and opens the captured context line after a ref moves")
    public void browseComparisonContext() throws Exception { diffFileVersions.browseContext(); }

    @Then("the display budget preserves the complete comparison download while invalid or denied context requests disclose no changes")
    public void verifyComparisonContextBudget() throws Exception { diffFileVersions.checkContextBudget(); }

    @When("a captured head adds paths that distinguish a literal file from a wildcard")
    public void prepareComparisonPathScope() throws Exception { diffFileVersions.preparePathScope(); }

    @Then("the scoped file pages, rename and copy pairings, and complete patch agree with native Git")
    public void verifyComparisonPathScope() throws Exception { diffFileVersions.verifyPathScope(); }

    @Then("the browser restores the scoped comparison and file page after branch movement")
    public void browseComparisonPathScope() throws Exception { diffFileVersions.browsePathScope(); }

    @Then("an invalid scope or revoked read cannot disclose scoped changes")
    public void denyComparisonPathScope() throws Exception { diffFileVersions.denyPathScope(); }

    @Then("the browser opens the recorded versions and returns to the same diff after the branch moves")
    public void browseDiffFileVersions() throws Exception { diffFileVersions.browse(); }

    @Then("revoking READ conceals the diff links and denies the old entry relations")
    public void denyDiffFileVersions() throws Exception { diffFileVersions.deny(); }


    @When("Git records replacements between symbolic links and regular or executable files")
    public void seedSymbolicLinkDiff() throws Exception {
        symbolicLinkDiff = new SymbolicLinkDiffJourney(this, browser, directory, origin, repositoryId);
        symbolicLinkDiff.seed();
    }

    @Then("the commit patch applies and reverses the exact recorded file types in native Git")
    public void checkSymbolicLinkCommitPatch() throws Exception { symbolicLinkDiff.verifyCommit(); }

    @Then("both comparison methods retain the same reversible patch on every file page")
    public void checkSymbolicLinkComparePatch() throws Exception { symbolicLinkDiff.verifyCompare(); }

    @Then("the browser shows the recorded mode transitions after a branch update")
    public void showSymbolicLinkModeTransitions() throws Exception { symbolicLinkDiff.verifyBrowser(); }

    @Then("an oversized replacement withholds the attachment and revoked READ conceals the diff")
    public void verifySymbolicLinkPatchLimitAndAccess() throws Exception { symbolicLinkDiff.verifyLimitAndAccess(); }

    private FileReviewJourney fileReviews;

    @When("Code Review contains open, closed and concealed reviews with different recorded changes across two windows")
    public void seedFileReviewCandidates() throws Exception {
        fileReviews = new FileReviewJourney(this, browser, origin, directory.resolve("revision-seed"),
                data.resolve("pull-requests.sqlite"), repositoryId, administrator.toString(), selectedCommit, defaultCommit);
        fileReviews.seed();
    }

    @Then("the selected file advertises reviews whose exact path changes in the recorded Git comparison for the target branch")
    public void verifyFileReviewPages() throws Exception { fileReviews.verifyPages(); }

    @Then("the browser retries the same related review window by keyboard and opens a matching review")
    public void visitFileReviewPages() throws Exception { fileReviews.browse(); }

    @Then("changing repository or review access conceals the corresponding file reviews")
    public void verifyFileReviewAccess() throws Exception { fileReviews.verifyGrants(); }

    @When("the hosted repository records added, updated, removed, renamed and replaced submodule references")
    public void seedSubmoduleDiff() throws Exception {
        submoduleDiff = new SubmoduleDiffJourney(this, browser, directory, hostedRepository(), origin, repositoryId);
        submoduleDiff.seed();
    }

    @When("Git records a submodule and its configuration in a pinned superproject commit")
    public void seedSubmoduleBrowse() throws Exception {
        seedSubmoduleDiff();
        submoduleDiff.seedBrowse();
    }

    @Then("the directory advertises an exact read of the recorded submodule revision and configuration")
    public void verifySubmoduleBrowse() throws Exception { submoduleDiff.verifyBrowse(); }

    @Then("the browser opens the submodule at the same commit from the directory and file tree after the branch moves")
    public void verifyPinnedSubmoduleBrowse() throws Exception { submoduleDiff.verifyPinnedBrowse(); }

    @Then("absent, malformed, ambiguous or oversized configuration preserves the gitlink while revoking read access conceals it")
    public void verifySubmoduleBrowseLimits() throws Exception { submoduleDiff.verifyBrowseLimits(); }

    @Then("the commit detail identifies each recorded submodule side and its patch reconstructs the exact index")
    public void verifySubmoduleCommitDiff() throws Exception { submoduleDiff.verifyCommit(); }

    @Then("the paged comparison retains the same complete submodule patch on every page")
    public void verifySubmoduleComparisonDiff() throws Exception { submoduleDiff.verifyPagedComparison(); }

    @Then("the browser restores the submodule references after the branch moves and saves the attachment through a refresh of the same selection")
    public void verifySubmoduleBrowserDiff() throws Exception { submoduleDiff.verifyBrowser(); }

    @Then("an oversized blob across a submodule type change withholds the attachment and revocation conceals the diff")
    public void verifySubmoduleDiffLimits() throws Exception { submoduleDiff.verifyLimitsAndRevocation(); }

    @Then("a failed commit diff download shows the logged reference and retries the same selected parent")
    public void recoverCommitPatchDownload() throws Exception {
        commitPatchDownload = new CommitPatchDownloadJourney(this, browser, origin, directory, hostedRepository(),
                repositoryId, inspectedMerge, defaultCommit, sideCommit);
        commitPatchDownload.recoverUnexpectedFailure(data.resolve("namespace-catalog.sqlite"));
    }

    @Then("a typed Git outage can retry the selected diff without a log reference")
    public void recoverCommitPatchStorageFailure() throws Exception { commitPatchDownload.recoverStorageFailure(); }

    @Then("a late download retry cannot save a diff after the reader changes parent")
    public void discardLateCommitPatchRetry() throws Exception {
        commitPatchDownload.discardLateRetry(data.resolve("namespace-catalog.sqlite"));
    }

    @Then("revoking repository READ before retry clears the old download recovery actions")
    public void denyCommitPatchRetry() throws Exception { commitPatchDownload.denyRetry(data.resolve("namespace-catalog.sqlite")); }

    private static final String SPLIT_VIEW = "document.querySelector('[data-commit-diff-layout=split]')";
    private static final String UNIFIED_VIEW = "document.querySelector('[data-commit-diff-layout=unified]')";

    @Then("the commit detail lets a keyboard user switch from unified to split with exact numbered changes")
    public void showSplitCommitDiff() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits/" + inspectedMerge);
        browser.waitForText("+approved change");
        require(Boolean.TRUE.equals(browser.evaluate(UNIFIED_VIEW + "?.getAttribute('aria-pressed')==='true' && !!" + SPLIT_VIEW)),
                "The unified commit detail does not offer a split presentation");
        browser.keyboardActivate(SPLIT_VIEW, "Show split view");
        browser.waitForExpression("""
                (() => {
                  const removed = document.querySelector('[data-split-path="docs/guide.txt"] [data-old-line="1"]');
                  const added = document.querySelector('[data-split-path="review.txt"] [data-new-line="1"]');
                  return removed?.textContent.includes('Selected guide') && added?.textContent.includes('approved change')
                    && !removed.parentElement.querySelector('[data-new-line]') && !added.parentElement.querySelector('[data-old-line]')
                    && document.querySelector('[data-commit-diff-layout=split]')?.getAttribute('aria-pressed')==='true'
                    && document.activeElement.matches('[data-commit-diff-layout=split]')
                    && document.body.innerText.includes('Binary content') && document.body.innerText.includes('Patch exceeds the display limit')
                    && document.documentElement.scrollWidth<=document.documentElement.clientWidth;
                })()
                """, "Numbered deletion and addition with unavailable changes kept in context");
    }

    @Then("changing the selected parent keeps the split view and replaces its line pairs and unavailable states")
    public void showDifferentParentSplitDiff() {
        browser.keyboardActivate("document.querySelector('[data-diff-parent=\"" + sideCommit + "\"]')", "Select the second parent");
        browser.waitForExpression("location.hash.endsWith('/parents/" + sideCommit + "') && " + """
                (() => {
                  const row = document.querySelector('[data-split-path="README.md"] [data-old-line="1"]')?.parentElement;
                  return row?.querySelector('[data-old-line="1"]').textContent.includes('# Selected revision')
                    && row?.querySelector('[data-new-line="1"]')?.textContent.includes('# Current default')
                    && document.querySelectorAll('[data-split-path]').length===1
                    && !document.body.innerText.includes('Binary content');
                })()
                """, "Replacement lines paired against the newly selected parent");
    }

    @Then("returning to unified retains the selected parent and its download action")
    public void restoreUnifiedCommitDiff() {
        browser.keyboardActivate(UNIFIED_VIEW, "Return to unified diff");
        browser.waitForExpression("location.hash.endsWith('/parents/" + sideCommit + "')"
                + " && document.querySelector('.commit-patch')?.textContent.includes('-# Selected revision')"
                + " && !!document.querySelector('[data-download-commit-patch]') && !document.querySelector('[data-split-path]')",
                "Restored unified presentation of the same exact comparison");
    }

    @Then("the split line limit falls back to complete unified content for the affected files")
    public void verifySplitLineLimit() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var git = gitEnvironment();
        var branches = new ArrayList<org.eclipse.jgit.transport.RefSpec>();
        var limits = new HashMap<Integer, String>();
        for (int size : List.of(2048, 2049)) {
            String ref = "split-limit-" + size;
            runAt(List.of("git", "switch", "-c", ref, inspectedMerge), git, seed);
            Files.writeString(seed.resolve("00-lines.txt"), "bounded line\n".repeat(size));
            Files.writeString(seed.resolve("01-small.txt"), "small ending without a newline");
            runAt(List.of("git", "add", "00-lines.txt", "01-small.txt"), git, seed);
            runAt(List.of("git", "commit", "-m", "Materialize the numbered line limit"), git, seed);
            limits.put(size, runAt(List.of("git", "rev-parse", "HEAD"), git, seed).strip());
            branches.add(new org.eclipse.jgit.transport.RefSpec("refs/heads/" + ref + ":refs/heads/" + ref));
        }
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build();
                var hosted = new org.eclipse.jgit.api.Git(repository)) {
            hosted.fetch().setRemote(seed.toUri().toString()).setRefSpecs(branches).call();
        }
        var exact = inspection(limits.get(2048), inspectedMerge).path("changes");
        var above = inspection(limits.get(2049), inspectedMerge).path("changes");
        require(exact.size() == 2 && above.size() == 2
                && exact.path(0).path("hunks").path(0).path("lines").size() == 2048
                && exact.get(1).path("hunks").isMissingNode() && above.get(0).path("hunks").isMissingNode()
                && above.get(0).path("lineStats").path("additions").asInt() == 2049
                && above.path(1).path("hunks").path(0).path("lines").path(0).path("missingNewline").asBoolean(),
                "The line ceiling changed the patch or supplied a partial numbered file");
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits/" + limits.get(2049));
        browser.waitForText("+bounded line");
        browser.keyboardActivate(SPLIT_VIEW, "Show split view at the line limit");
        browser.waitForExpression("document.body.innerText.includes('Split view line limit reached')"
                + " && document.querySelector('[data-split-path=\"01-small.txt\"]')?.textContent.includes('No newline at end of file')"
                + " && !document.querySelector('[data-split-path=\"00-lines.txt\"]')",
                "The whole unified patch remains available and small files keep numbered lines");
    }

    private CommitRenameJourney commitRenames;

    @When("Git records an exact rename, an edited rename and an addition copied from a retained path")
    public void prepareCommitRenames() throws Exception {
        commitRenames = new CommitRenameJourney(this, browser, origin, directory, hostedRepository(), repositoryId, gitEnvironment());
        commitRenames.prepare();
    }

    @Then("the selected parent comparison agrees with native Git rename identities, counts and applicable diff bytes")
    public void verifyCommitRenames() throws Exception { commitRenames.checkGit(); }

    @Then("the browser identifies both paths and displays only the edits made during the rename")
    public void verifyCommitRenamesBrowser() { commitRenames.checkBrowser(); }

    @Then("the incomplete changed-path window retains observed additions and deletions")
    public void verifyIncompleteRenameWindow() throws Exception { commitRenames.checkIncomplete(); }

    @Then("current repository read revocation conceals both rename paths")
    public void verifyCommitRenameRevocation() throws Exception {
        removeCurrentRepositoryReadGrant();
        commitRenames.checkRevoked();
    }

    private CommitGeneratedDiffJourney generatedDiff;

    @When("Git records conflicting generated attributes across the parent, selected commit and newer branch tip")
    public void prepareGeneratedCommitDiff() throws Exception {
        generatedDiff = new CommitGeneratedDiffJourney(this, browser, origin, directory, hostedRepository(), repositoryId,
                gitEnvironment());
        generatedDiff.prepare();
    }

    @Then("the comparison identifies generated files using the exact path and applicable committed tree")
    public void verifyGeneratedCommitDiff() throws Exception { generatedDiff.checkAttributes(); }

    @Then("the browser collapses generated patches until a keyboard user expands them")
    public void verifyGeneratedCommitDiffBrowser() { generatedDiff.checkBrowser(); }

    @Then("a read beyond the attribute limit retains the ordinary exact patch")
    public void verifyGeneratedCommitDiffLimit() throws Exception { generatedDiff.checkLimit(); }

    @Then("revoked repository READ conceals the generated file comparison")
    public void verifyGeneratedCommitDiffRevocation() throws Exception {
        removeCurrentRepositoryReadGrant();
        generatedDiff.checkRevoked();
    }

    @Then("history and the latest summary show bounded tags for the exact displayed commits")
    public void verifyHistoryTagLabels() throws Exception { commitReferences.checkHistoryInitial(); }

    private CommitSignatureJourney commitSignature;

    @When("native Git publishes an SSH-signed commit after an unsigned commit with signature-like message text")
    public void publishCommitSignature() throws Exception {
        commitSignature = new CommitSignatureJourney(this, browser, origin, repositoryId, directory);
        commitSignature.publish();
    }

    @Then("the authorized history and commit detail disclose signature presence for the exact Git objects")
    public void verifyCommitSignature() throws Exception { commitSignature.checkGitObjects(); }

    @Then("Code, history and detail disclose the recorded signature as unverified after the branch moves")
    public void browseCommitSignature() throws Exception { commitSignature.browse(); }

    @Then("revoked repository READ conceals the recorded signature and its commit")
    public void denyCommitSignature() throws Exception { commitSignature.deny(); }

    private CommitAuthorsJourney commitAuthors;

    @When("a captured revision adds Git author aliases and more than one hundred twenty-eight commits")
    public void publishCommitAuthors() throws Exception {
        commitAuthors = new CommitAuthorsJourney(this, browser, origin, repositoryId, directory, hostedRepository());
        commitAuthors.publish();
    }

    @Then("the advertised author report agrees with native Git shortlog and discloses its bounded window")
    public void verifyCommitAuthors() throws Exception { commitAuthors.checkGit(); }

    @Then("the browser restores the report and its Code and Commits links at the original revision after the branch and mailmap change")
    public void browseCommitAuthors() throws Exception { commitAuthors.browse(); }

    @Then("retry repeats the same author report after a Git storage outage")
    public void retryCommitAuthors() throws Exception { commitAuthors.retry(); }

    @Then("current repository READ governs both report data and its browser destination")
    public void denyCommitAuthors() throws Exception { commitAuthors.deny(); }

    @Then("the report matches native Git committer dates and mailmap names in twelve UTC weeks")
    public void verifyWeeklyCommitActivity() throws Exception { commitAuthors.checkWeeklyActivity(); }

    @Then("the mobile reader can compare all commits and each Git author's weekly activity with the keyboard after the branch and mailmap change")
    public void browseWeeklyCommitActivity() throws Exception { commitAuthors.browseWeeklyActivity(); }

    @Then("the Git shortlog counts remain readable if the weekly activity exceeds the native output limit")
    public void verifyWeeklyActivityOutputLimit() throws Exception { commitAuthors.checkWeeklyActivityLimit(); }

    @When("a captured author report and a later mailmap revision have individually stored Git objects")
    public void publishAnalyticsObjectFaultFixture() throws Exception {
        commitAuthors = new CommitAuthorsJourney(this, browser, origin, repositoryId, directory, hostedRepository());
        commitAuthors.publishObjectFaults();
    }

    @Then("a missing mailmap withholds the captured author report and keyboard retry restores its Git names after the default branch moves")
    public void recoverCapturedAuthors() throws Exception { commitAuthors.recoverMissingMailmap(); }

    @Then("a missing ancestor withholds history statistics and author counts while leaving the default language inventory readable")
    public void verifyUnavailableAnalyticsHistory() throws Exception { commitAuthors.withholdAncestor(); }

    @Then("keyboard retry restores native Git statistics from the same Code view")
    public void recoverRepositoryStatistics() throws Exception { commitAuthors.recoverStatistics(); }

    @Then("current repository READ governs the unavailable analytics responses")
    public void verifyUnavailableAnalyticsAdmission() throws Exception { commitAuthors.denyObjectFailures(); }

    @Then("the pinned history retains its commits and updates both rows' tags on reload")
    public void verifyMovedHistoryTagLabels() throws Exception { commitReferences.checkHistoryReload(); }

    @Then("an unstable or oversized tag capture preserves history while withholding its tags")
    public void verifyHistoryTagLimits() throws Exception { commitReferences.checkHistoryUnavailable(); }

    @Then("current repository READ governs history tag disclosure")
    public void verifyHistoryTagAdmission() throws Exception {
        removeCurrentRepositoryReadGrant();
        commitReferences.checkHistoryDenied();
    }

    @When("the collaborator opens the pinned commit history during a Git storage outage")
    public void failPinnedCommitHistory() throws Exception {
        commitHistoryRecovery = new CommitHistoryRecoveryJourney(browser, hostedRepository(), origin,
                repositoryId, selectedCommit, defaultCommit);
        commitHistoryRecovery.failPinnedHistory();
    }

    @Then("keyboard retry recovers the exact history after the source branch advances")
    public void recoverPinnedCommitHistory() throws Exception {
        commitHistoryRecovery.recoverAfterAdvance();
    }

    @Then("a delayed history retry does not replace a new selected revision")
    public void verifySupersededCommitHistoryRetry() throws Exception {
        commitHistoryRecovery.supersedeRetry();
    }

    @Then("retry after repository READ is revoked conceals history and removes the retry action")
    public void verifyRevokedCommitHistoryRetry() throws Exception {
        commitHistoryRecovery.failPinnedHistory();
        removeCurrentRepositoryReadGrant();
        commitHistoryRecovery.checkDenied();
    }

    @Then("the first history page offers a continuation for its exact captured commit")
    public void verifyFirstHistoryPage() throws Exception {
        commitHistoryPaging = new CommitHistoryPagingJourney(this, browser, hostedRepository(), origin,
                repositoryId, selectedCommit, defaultCommit);
        commitHistoryPaging.checkFirstPage();
    }

    @Then("the browser opens and restores older commits when the original branch moves")
    public void verifyContinuedCommitHistory() throws Exception {
        commitHistoryPaging.checkContinuationAfterAdvance();
    }

    @Then("retry repeats the exact continued window after a storage outage")
    public void recoverContinuedCommitHistory() throws Exception {
        commitHistoryPaging.recoverContinuation();
    }

    @Then("an unexpected history error shows its logged reference and retries the same older page after the branch moves")
    public void recoverInternalHistory() throws Exception { commitHistoryPaging.recoverUnexpectedContinuation(data.resolve("namespace-catalog.sqlite")); }

    @Then("revoking repository READ before the history retry clears the reference and commits")
    public void denyInternalHistory() throws Exception { commitHistoryPaging.denyUnexpectedContinuation(data.resolve("namespace-catalog.sqlite")); }

    @Then("history continuation is refused for a different request scope")
    public void verifyHistoryContinuationScope() throws Exception {
        commitHistoryPaging.checkScope();
    }

    @Then("long history stops at its graph budget with an explicit incomplete result")
    public void verifyHistoryGraphBudget() throws Exception {
        commitHistoryPaging.checkBudget();
    }

    @Then("a revoked READ grant conceals the continued history")
    public void verifyHistoryPageReadGrant() throws Exception {
        removeCurrentRepositoryReadGrant();
        commitHistoryPaging.checkDenied();
    }

    @Then("the commit line counts match native Git for the counted paths and identify incomplete coverage")
    public void verifyCommitLineCounts() throws Exception {
        verifyLineCounts(defaultCommit, List.of("docs/guide.txt", "review.txt"), false);
        verifyLineCounts(sideCommit, List.of("README.md"), true);
        var root = inspection(rootCommit, null);
        var summary = root.path("lineSummary");
        require(root.path("truncated").asBoolean() && summary.path("complete").isBoolean()
                && !summary.path("complete").asBoolean() && summary.path("countedPaths").asInt(-1) == 32,
                "A truncated root comparison did not disclose its line count coverage");
    }

    private void verifyLineCounts(String parent, List<String> countedPaths, boolean complete) throws Exception {
        var detail = inspection(inspectedMerge, parent);
        require(detail.path("objectId").asText().equals(inspectedMerge) && detail.path("base").asText().equals(parent),
                "Line counts were supplied for another parent comparison");
        var reference = runAt(List.of("git", "diff", "--numstat", "--no-renames", "--no-ext-diff", "--no-textconv",
                "--diff-algorithm=histogram", parent, inspectedMerge), gitEnvironment(), directory.resolve("revision-seed"));
        Map<String, String[]> expected = new java.util.HashMap<>();
        for (String line : reference.lines().toList()) {
            var fields = line.split("\t", 3);
            if (countedPaths.contains(fields[2])) expected.put(fields[2], fields);
        }
        require(expected.size() == countedPaths.size(), "Native diff did not exercise every selected path");
        int additions = 0;
        int deletions = 0;
        for (var change : detail.path("changes")) {
            var path = change.path("path").asText();
            var fields = expected.remove(path);
            var counts = change.path("lineStats");
            if (fields == null) {
                require(counts.isMissingNode(), "Unavailable line counts were populated for " + path);
            } else {
                var added = Integer.parseInt(fields[0]);
                var deleted = Integer.parseInt(fields[1]);
                require(counts.path("additions").asInt(-1) == added && counts.path("deletions").asInt(-1) == deleted,
                        "Commit detail did not match native Git line counts for " + path);
                additions += added;
                deletions += deleted;
            }
        }
        var summary = detail.path("lineSummary");
        require(expected.isEmpty() && summary.path("additions").asInt(-1) == additions
                && summary.path("deletions").asInt(-1) == deletions
                && summary.path("countedPaths").asInt(-1) == countedPaths.size()
                && summary.path("complete").isBoolean() && summary.path("complete").asBoolean() == complete,
                "The detail misreported the line count totals or coverage");
    }

    @Then("empty and mode-only changes have exact zero counts")
    public void verifyExactZeroLineCounts() throws Exception {
        var seed = directory.resolve("revision-seed");
        var git = gitEnvironment();
        runAt(List.of("git", "switch", "-c", "inspection-count-zero", inspectedMerge), git, seed);
        Files.createFile(seed.resolve("empty.txt"));
        runAt(List.of("git", "add", "empty.txt"), git, seed);
        runAt(List.of("git", "update-index", "--chmod=+x", "README.md"), git, seed);
        runAt(List.of("git", "commit", "-m", "Add an empty path and change the file mode"), git, seed);
        var commit = runAt(List.of("git", "rev-parse", "HEAD"), git, seed).strip();
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build();
                var hosted = new org.eclipse.jgit.api.Git(repository)) {
            hosted.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new org.eclipse.jgit.transport.RefSpec(
                    "refs/heads/inspection-count-zero:refs/heads/inspection-count-zero")).call();
        }
        var detail = inspection(commit, inspectedMerge);
        var changes = detail.path("changes");
        require(changes.size() == 2 && changes.get(0).path("path").asText().equals("README.md")
                && changes.get(0).path("status").asText().equals("MODE_ONLY")
                && changes.get(1).path("path").asText().equals("empty.txt") && changes.get(1).path("status").asText().equals("TEXT"),
                "The fixture did not expose one mode-only change and one empty addition");
        for (var changed : changes) {
            require(changed.path("lineStats").path("additions").asInt(-1) == 0
                    && changed.path("lineStats").path("deletions").asInt(-1) == 0,
                    "An exact zero line change was reported as unavailable or nonzero");
        }
        var totals = detail.path("lineSummary");
        require(totals.path("complete").asBoolean() && totals.path("countedPaths").asInt(-1) == 2
                && totals.path("additions").asInt(-1) == 0 && totals.path("deletions").asInt(-1) == 0,
                "Exact zero changes did not contribute to complete coverage");
    }

    @Then("choosing a different parent updates the displayed line counts and restores them after reload")
    public void verifyCommitLineCountsBrowser() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits/" + inspectedMerge);
        var summary = "document.querySelector('[data-commit-line-summary]')";
        browser.waitForExpression(summary + "?.textContent.includes('2 of 4')"
                + " && !!document.querySelector('[data-commit-line-counts][data-change-path=\"review.txt\"]')"
                + " && !document.querySelector('[data-commit-line-counts][data-change-path=\"large.txt\"]')",
                "Visible bounded line counts for the first parent");
        browser.keyboardActivate("document.querySelector('[data-diff-parent=\"" + sideCommit + "\"]')", "Select the other parent");
        var selected = "location.hash.endsWith('/parents/" + sideCommit + "')"
                + " && " + summary + "?.textContent.includes('1 addition')"
                + " && " + summary + "?.textContent.includes('1 deletion')"
                + " && !!document.querySelector('[data-commit-line-counts][data-change-path=\"README.md\"]')"
                + " && document.querySelectorAll('[data-commit-line-counts]').length===1"
                + " && document.documentElement.scrollWidth<=document.documentElement.clientWidth";
        browser.waitForExpression(selected, "Line counts for the second parent");
        browser.reload();
        browser.waitForExpression(selected, "Reloaded selected line counts");
    }

    @Then("the browser clears line counts after repository read is revoked")
    public void verifyCommitLineCountsRevocation() {
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-commit-line-summary], [data-commit-line-counts]')")),
                "Revocation retained commit line counts");
    }

    @Then("commit inspection compares changes with the selected parent and bounds file content")
    public void verifyInspectionPatch() throws Exception {
        var first = inspection(inspectedMerge, null);
        require(inspectedMerge.equals(first.path("objectId").asText()) && defaultCommit.equals(first.path("base").asText())
                && first.path("message").asText().contains("Review notes") && first.path("parents").size() == 2,
                "Merge detail lost its identity, message or parent ordering");
        var changes = first.path("changes");
        require(changes.size() == 4 && !first.path("truncated").asBoolean(), "Wrong changed file set");
        require(changes.get(0).path("status").asText().equals("BINARY")
                && changes.get(1).path("change").asText().equals("DELETE")
                && changes.get(1).path("patch").asText().contains("-Selected guide")
                && changes.get(2).path("status").asText().equals("TOO_LARGE")
                && changes.get(3).path("patch").asText().contains("+approved change"), "Incorrect bounded patch presentation");
        var second = inspection(inspectedMerge, sideCommit);
        require(second.path("changes").size() == 1 && sideCommit.equals(second.path("base").asText())
                && second.path("changes").get(0).path("patch").asText().contains("-# Selected revision"),
                "Second-parent diff did not follow its tree");
        var root = inspection(rootCommit, null);
        require(root.path("parents").size() == 0 && root.path("changes").size() == 32 && root.path("truncated").asBoolean()
                && root.path("changes").get(0).path("patch").asText().contains("+# Selected revision"), "Root diff lost its empty base or bound");
    }

    @Then("the browser shows the exact patch and restores a root commit outside the history page")
    public void verifyInspectionBrowser() {
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits");
        browser.waitForText(MERGE_TITLE);
        browser.physicalClick("document.querySelector('.commit-object-link')", "Inspect merge");
        browser.waitForText("+approved change");
        browser.waitForText("Review notes");
        browser.physicalClick("document.querySelector('[data-diff-parent=\"" + sideCommit + "\"]')", "Compare second parent");
        browser.waitForText("-# Selected revision");
        browser.reload();
        browser.waitForText("-# Selected revision");
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits/" + rootCommit);
        browser.waitForText("+# Selected revision");
        browser.reload();
        browser.waitForText("+# Selected revision");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('.commit-detail-heading').textContent.includes('" + rootCommit + "')")),
                "Restored detail identified another commit");
    }

    @Then("invalid object and parent selections and current read revocation conceal commit data")
    public void verifyInspectionAdmission() throws Exception {
        for (String invalid : List.of(selectedBlob, annotatedTag, "HEAD", "0".repeat(40))) assertRevisionFailure("/commit?commitId=" + invalid, 404);
        assertRevisionFailure("/commit?commitId=" + inspectedMerge + "&parentId=" + rootCommit, 404);
        assertRevisionFailure("/commit?commitId=" + inspectedMerge + "&parentId=" + sideCommit + "&parentId=" + defaultCommit, 400);
        denySelectedRevision();
        var revoked = get("/api/repositories/" + repositoryId + "/commit?commitId=" + inspectedMerge);
        require(!revoked.body().contains(MERGE_TITLE) && !revoked.body().contains("approved change"),
                "Revoked commit detail exposed metadata or patch content");
        assertRevisionFailure("/commit?commitId=" + inspectedMerge, 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.commit-patch')")), "Revocation retained a patch");
    }

    private boolean checkingComparison;
    private List<String> comparisonCommits;

    private String comparisonQuery(String base, String head, String method) {
        return "/compare?base=" + base + "&head=" + head + "&method=" + method;
    }

    private String equivalentBaseTip;
    private String equivalentHeadTip;
    private String equivalentBaseCommit;
    private String equivalentHeadCommit;

    @When("divergent histories contain separately committed equivalent patches on different pages")
    public void seedEquivalentComparisonPatches() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", selectedCommit), gitEnvironment(), seed);
        Files.writeString(seed.resolve("shared-patch.txt"), "This patch already exists on the other side.\n");
        equivalentBaseCommit = commitComparisonFixture(seed, "Apply patch on Base");
        Files.writeString(seed.resolve("base-change.txt"), "Only the Base side has this change.\n");
        equivalentBaseTip = commitComparisonFixture(seed, "Change Base content");
        updateComparisonBranch(equivalentBaseTip);

        runAt(List.of("git", "switch", "--detach", selectedCommit), gitEnvironment(), seed);
        runAt(List.of("git", "cherry-pick", "--no-commit", equivalentBaseCommit), gitEnvironment(), seed);
        equivalentHeadCommit = commitComparisonFixture(seed, "Carry the same patch to Head");
        Files.writeString(seed.resolve("head-change.txt"), "Only the Head side has this change.\n");
        String commit = commitComparisonFixture(seed, "Change Head content");
        String tree = runAt(List.of("git", "rev-parse", commit + "^{tree}"), gitEnvironment(), seed).strip();
        for (int number = 1; number <= 32; number++) {
            commit = runAt(List.of("git", "commit-tree", tree, "-p", commit, "-m", "Head only " + number), gitEnvironment(), seed).strip();
        }
        equivalentHeadTip = commit;
        updateComparisonBranch(equivalentHeadTip);
    }

    @Then("both commit sides mark only the native Git patch equivalents and retain the complete comparison")
    public void verifyNativeEquivalentComparison() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var nativeLines = runAt(List.of("git", "rev-list", "--cherry-mark", equivalentBaseTip + "..." + equivalentHeadTip),
                gitEnvironment(), seed).lines().toList();
        var nativeEquivalent = nativeLines.stream().filter(line -> line.startsWith("=")).map(line -> line.substring(1)).toList();
        require(nativeLines.size() == 36 && new java.util.HashSet<>(nativeEquivalent).equals(java.util.Set.of(equivalentBaseCommit, equivalentHeadCommit)),
                "Native Git did not mark exactly the pair of separately committed patches");
        for (String method : List.of("direct", "merge-base")) {
            String comparison = comparisonQuery(equivalentBaseTip, equivalentHeadTip, method);
            for (String window : List.of("", "&commitPage=2", "&commitSide=base")) {
                var ordinary = revisionJson(comparison + window);
                var marked = revisionJson(comparison + window + "&patchEquivalence=mark");
                var expected = ordinary.path("commits").valueStream().map(row -> row.path("objectId").asText())
                        .filter(nativeEquivalent::contains).toList();
                var observed = marked.path("patchEquivalence");
                require(observed.path("status").asText().equals("AVAILABLE") && observed.path("commits").isArray()
                                && observed.path("commits").valueStream().map(row -> row.asText()).toList().equals(expected),
                        "Compare did not expose the native Git patch equivalence for " + method + " " + window);
                require(!ordinary.has("patchEquivalence"), "Standard Compare requested patch equivalence");
                for (String field : List.of("base", "head", "method", "ahead", "behind", "commitPage", "commitSide", "commits",
                        "nextCommitPage", "previousCommitPage", "diffBase", "changes", "downloadPatch", "patchLineStats")) {
                    require(ordinary.path(field).equals(marked.path(field)), "Marking patches changed " + field);
                }
            }
        }
        for (String invalid : List.of("", "unknown", "mark&patchEquivalence=mark")) {
            assertRevisionFailure(comparisonQuery(equivalentBaseTip, equivalentHeadTip, "direct") + "&patchEquivalence=" + invalid, 400);
        }
    }

    @Then("the browser keeps the patch marks on the pinned commits across pages and branch movement")
    public void browseEquivalentComparisonPatches() throws Exception {
        String comparison = origin + "/#/repositories/" + repositoryId + "/compare/" + equivalentBaseTip + "/" + equivalentHeadTip + "/direct";
        browser.setViewport(390, 844, true);
        browser.navigate(comparison);
        browser.waitForText("Commits 1–32 of 34");
        browser.keyboardActivate("document.querySelector('[data-comparison-patch-equivalence]')", "Mark equivalent patches");
        browser.waitForExpression("location.href.endsWith('/direct/mark-equivalent') && !!document.querySelector('[data-comparison-commits]')",
                "the pinned marked comparison");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-equivalent-patch]')")),
                "The first Head page marked a unique patch");
        browser.keyboardActivate("document.querySelector('[data-comparison-page=next]')", "Open the next Head commit page");
        browser.waitForExpression("document.querySelector('[data-equivalent-patch]')?.closest('li').querySelector('a').hash.endsWith('/commits/"
                + equivalentHeadCommit + "')", "the equivalent Head commit on the second page");
        require((comparison + "/mark-equivalent/page/2").equals(browser.evaluate("location.href")), "Paging discarded marked comparison mode");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForText("Equivalent patch in base");
        browser.keyboardActivate("document.querySelector('[data-comparison-commit-side=base]')", "Open the marked Base commits");
        browser.waitForExpression("document.querySelector('[data-equivalent-patch]')?.closest('li').querySelector('a').hash.endsWith('/commits/"
                + equivalentBaseCommit + "')", "the equivalent Base commit after the branch advances");
        require((comparison + "/mark-equivalent/base-commits").equals(browser.evaluate("location.href")), "Side selection discarded marked comparison mode");
    }

    @Then("a missing historical Git tree withholds patch marks while the direct diff remains available")
    public void verifyUnavailableComparisonPatchMarks() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", equivalentHeadTip), gitEnvironment(), seed);
        Path temporary = Files.writeString(seed.resolve("historical-only.txt"), "A file that only existed in one historical tree.\n");
        String historical = commitComparisonFixture(seed, "Add a historical-only file");
        String historicalTree = runAt(List.of("git", "rev-parse", historical + "^{tree}"), gitEnvironment(), seed).strip();
        Files.delete(temporary);
        String tip = commitComparisonFixture(seed, "Remove the historical-only file");
        String branch = "refs/heads/equivalence-recovery";
        runAt(List.of("git", "update-ref", branch, tip), gitEnvironment(), seed);
        Path hosted = hostedRepository();
        runAt(List.of("git", "--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-auto-maintenance",
                seed.toUri().toString(), branch + ":" + branch), gitEnvironment(), seed);
        String comparison = comparisonQuery(equivalentBaseTip, tip, "direct");
        var expected = revisionJson(comparison);
        var marked = revisionJson(comparison + "&patchEquivalence=mark");
        require(marked.path("patchEquivalence").path("status").asText().equals("AVAILABLE")
                && expected.path("downloadPatch").asText().contains("head-change.txt"), "Expected complete marked and ordinary comparisons");
        Path tree = hosted.resolve("objects").resolve(historicalTree.substring(0, 2)).resolve(historicalTree.substring(2));
        Path withheld = Files.move(tree, directory.resolve("equivalence-withheld-tree"));
        try {
            var degraded = revisionJson(comparison + "&patchEquivalence=mark");
            require(degraded.path("patchEquivalence").path("status").asText().equals("UNAVAILABLE")
                            && degraded.path("patchEquivalence").path("commits").isEmpty()
                            && degraded.path("commits").equals(expected.path("commits"))
                            && degraded.path("downloadPatch").equals(expected.path("downloadPatch"))
                            && degraded.path("changes").equals(expected.path("changes")),
                    "A historical object failure lost the direct diff or published partial marks");
        } finally {
            Files.move(withheld, tree);
        }
        require(marked.equals(revisionJson(comparison + "&patchEquivalence=mark")), "Restoration changed the captured equivalence proof");
    }

    @Then("current READ is required to retrieve the equivalence marks")
    public void verifyEquivalentComparisonNeedsCurrentRead() throws Exception {
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(comparisonQuery(equivalentBaseTip, equivalentHeadTip, "direct") + "&patchEquivalence=mark&commitSide=base", 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-equivalent-patch]')")), "Revoked READ retained a patch mark");
    }

    private String renameComparisonBase;
    private String renameComparisonHead;
    private String copyComparisonBase;
    private String copyComparisonHead;

    @When("the comparison contains exact and edited renames across changed-file pages")
    public void seedComparisonRenames() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", selectedCommit), Map.of(), seed);
        Files.write(seed.resolve("a-original.bin"), new byte[] {0, 40, 41, 42});
        String original = "The first section is about Git objects.\n"
                + "Shared patch context with substantial text.\n".repeat(12) + "The last section describes object names.\n";
        Files.writeString(seed.resolve("a-original.txt"), original);
        Files.write(seed.resolve("a-original.legacy"), original.replace("Shared", "Café")
                .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        renameComparisonBase = commitComparisonFixture(seed, "Add the original paths");
        Files.move(seed.resolve("a-original.bin"), seed.resolve("z-renamed.bin"));
        Files.delete(seed.resolve("a-original.txt"));
        Files.writeString(seed.resolve("z-renamed.txt"), original.replace("object names", "tree entries"));
        Files.delete(seed.resolve("a-original.legacy"));
        Files.write(seed.resolve("z-renamed.legacy"), original.replace("Shared", "Café").replace("object names", "packed refs")
                .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        for (int index = 0; index < 31; index++) {
            Files.writeString(seed.resolve(String.format(java.util.Locale.ROOT, "entry-%02d.txt", index)), "Modified entry " + index + "\n");
        }
        renameComparisonHead = commitComparisonFixture(seed, "Rename two paths across the file windows");
        updateComparisonBranch(renameComparisonHead);
    }

    private String commitComparisonFixture(Path seed, String message) throws Exception {
        runAt(List.of("git", "add", "--all"), gitEnvironment(), seed);
        runAt(List.of("git", "commit", "-m", message), gitEnvironment(), seed);
        return runAt(List.of("git", "rev-parse", "HEAD"), Map.of(), seed).strip();
    }

    @When("a comparison includes a rename and copies from changed and unchanged source files")
    public void seedComparisonCopies() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", selectedCommit), Map.of(), seed);
        String original = "The original describes Git object storage.\n"
                + "A substantial line of shared content for similarity.\n".repeat(18);
        String unchanged = "Unmodified documents live in the source tree.\n".repeat(12);
        Files.writeString(seed.resolve("z-source.txt"), original);
        Files.writeString(seed.resolve("z-unchanged.txt"), unchanged);
        Files.write(seed.resolve("a-renamed.bin"), new byte[] {0, 42, 14, 63});
        copyComparisonBase = commitComparisonFixture(seed, "Record sources before copies");
        Files.writeString(seed.resolve("z-source.txt"), original + "Change the original separately.\n");
        Files.writeString(seed.resolve("zz-copy-exact.txt"), original);
        Files.writeString(seed.resolve("zz-copy-edited.txt"), original + "Adapt the copy for a new use.\n");
        Files.writeString(seed.resolve("zz-unchanged-source.txt"), unchanged);
        Files.move(seed.resolve("a-renamed.bin"), seed.resolve("zz-renamed.bin"));
        for (int index = 0; index < 32; index++) {
            Files.writeString(seed.resolve(String.format(java.util.Locale.ROOT, "entry-%02d.txt", index)), "Modified copy case " + index + "\n");
        }
        copyComparisonHead = commitComparisonFixture(seed, "Copy files from the base tree");
        updateComparisonBranch(copyComparisonHead);
    }

    private CommitCopiesJourney commitCopies;

    @When("the copied tree is recorded as a commit with two direct parents")
    public void prepareCommitCopies() throws Exception {
        commitCopies = new CommitCopiesJourney(this, browser, origin, directory, repositoryId, copyComparisonBase, copyComparisonHead);
        commitCopies.recordMerge();
    }

    @Then("copy modes match native Git across file pages for the selected parent and preserve the reversible download")
    public void verifyCommitCopies() throws Exception { commitCopies.verifyNative(); }

    @Then("the browser keeps the copy choice and opens the exact source and destination after a ref moves")
    public void browseCommitCopies() throws Exception { commitCopies.browse(); }

    @Then("exhausted copy detection falls back to ordinary changed files and revoked READ conceals both views")
    public void checkCommitCopyLimits() throws Exception { commitCopies.checkLimits(); }

    @Then("the optional copy view matches native Git and keeps a reversible complete download")
    public void verifyComparisonCopies() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var rows = runAt(List.of("git", "diff", "--name-status", "-C60%", copyComparisonBase, copyComparisonHead),
                Map.of(), seed).lines().map(line -> line.split("\t")).toList();
        require(rows.size() == 37 && rows.stream().filter(row -> row[0].startsWith("C")).count() == 2
                && rows.stream().anyMatch(row -> row[0].equals("R100")),
                "Native Git must detect a rename and two copies and exclude the unchanged candidate");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(copyComparisonBase, copyComparisonHead, method);
            var ordinary = revisionJson(query + "&filePage=2");
            require(ordinary.path("changes").get(1).path("change").asText().equals("ADD"), "The default comparison enables copy detection");
            var first = revisionJson(query + "&copies=detect");
            var second = revisionJson(query + "&copies=detect&filePage=2");
            require("detect".equals(first.path("copies").asText()) && "detect".equals(second.path("copies").asText())
                    && first.path("changedFilesTotal").asInt() == rows.size() && second.path("changedFilesTotal").asInt() == rows.size(),
                    "The selected Git copy view was not reported with the exact file count");
            require(first.path("changes").size() == 32 && second.path("changes").size() == 5, "Copy detection changed the page sizes");
            for (int index = 0; index < rows.size(); index++) {
                var item = (index < 32 ? first : second).path("changes").get(index % 32);
                var row = rows.get(index);
                require(row[row.length - 1].equals(item.path("path").asText()), "The copy view differs from native Git order");
                String change = switch (row[0].charAt(0)) {
                    case 'A' -> "ADD";
                    case 'C' -> "COPY";
                    case 'M' -> "MODIFY";
                    case 'R' -> "RENAME";
                    default -> throw new AssertionError("Unexpected Git copy fixture change");
                };
                require(change.equals(item.path("change").asText()), "The copy view differs from the native Git change type");
                if (row.length == 3) {
                    require(row[1].equals(item.path("oldPath").asText())
                            && Integer.parseInt(row[0].substring(1)) == item.path("similarity").asInt(),
                            "The copy view differs from the native Git source or similarity");
                }
            }
            var patch = first.path("downloadPatch");
            require(patch.isString() && patch.equals(second.path("downloadPatch")) && patch.equals(ordinary.path("downloadPatch")),
                    "The copy view changed the reversible patch download");
            Path patchFile = Files.writeString(directory.resolve("copies-" + method + ".diff"), patch.asText());
            applyAndReverseComparisonPatch(patchFile, copyComparisonBase, copyComparisonHead, "copies-" + method);
        }
        String query = comparisonQuery(copyComparisonBase, copyComparisonHead, "merge-base");
        for (String invalid : List.of("", "harder", "detect&copies=detect")) assertRevisionFailure(query + "&copies=" + invalid, 400);
    }

    @Then("the browser preserves copy detection on the selected file page after the branch moves")
    public void restoreComparisonCopies() throws Exception {
        String compare = origin + "/#/repositories/" + repositoryId + "/compare";
        String selected = compare + "/" + copyComparisonBase + "/" + copyComparisonHead + "/merge-base/copies";
        browser.setViewport(390, 844, true);
        browser.navigate(compare);
        browser.waitForExpression("!!document.querySelector('#compare-copies')", "The comparison form offers copy detection");
        browser.evaluate("document.querySelector('#compare-base').value='" + copyComparisonBase + "';"
                + "document.querySelector('#compare-head').value='" + copyComparisonHead + "'");
        browser.evaluate("document.querySelector('#compare-method').focus()");
        browser.pressTab();
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement.id === 'compare-renames' && document.activeElement.checked")),
                "Checked rename detection must precede the dependent copy option");
        browser.pressTab();
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement.id === 'compare-copies'")),
                "The copy option is missing from the comparison keyboard order");
        browser.pressSpace();
        browser.keyboardActivate("document.querySelector('#compare-submit')", "Compare selected commits");
        browser.waitForText("Files 1–32 of 37");
        browser.keyboardActivate("document.querySelector('[data-comparison-file-page=next]')", "Next changed-file page");
        browser.waitForText("Copied · z-source.txt → zz-copy-exact.txt");
        browser.waitForText("Renamed · a-renamed.bin → zz-renamed.bin");
        updateComparisonBranch(copyComparisonBase);
        browser.reload();
        browser.waitForText("Copied · z-source.txt → zz-copy-edited.txt");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('#compare-copies').checked"))
                && (selected + "/files/2").equals(browser.evaluate("location.href")), "Reload changed the copy view selection");
        Path file = downloadComparisonPatch(copyComparisonBase, copyComparisonHead, "browser-copies");
        require(Files.mismatch(file, directory.resolve("copies-merge-base.diff")) == -1,
                "The browser saved a different diff in the copy view");
    }

    @Then("the comparison discloses its copy detection limit and still checks current read access")
    public void verifyComparisonCopyBudget() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path additions = Files.createDirectory(seed.resolve("copy-budget"));
        for (int index = 0; index < 130; index++) {
            Files.writeString(additions.resolve(index + ".txt"), "Beyond the copy budget " + index + "\n");
        }
        var head = commitComparisonFixture(seed, "Exceed the copy detection budget");
        updateComparisonBranch(head);
        String query = comparisonQuery(copyComparisonBase, head, "merge-base");
        var fallback = revisionJson(query + "&copies=detect");
        require(fallback.path("copyDetectionLimited").asBoolean() && fallback.path("downloadPatch").isString()
                && fallback.path("changes").equals(revisionJson(query).path("changes")),
                "The copy limit did not restore the regular comparison and complete patch");
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/compare/" + copyComparisonBase
                + "/" + head + "/merge-base/copies");
        browser.waitForText("Copy detection was limited. Showing the regular comparison.");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(query + "&copies=detect", 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.comparison-result')")), "Revocation exposed the copy view");
    }

    @Then("the changed-file pages and complete patch agree with Git rename detection")
    public void verifyComparisonRenames() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var expected = runAt(List.of("git", "diff", "--name-status", "-M60%", renameComparisonBase, renameComparisonHead),
                Map.of(), seed).lines().map(line -> line.split("\t")).toList();
        require(expected.size() == 34 && expected.get(31)[0].equals("R100")
                && expected.subList(32, 34).stream().allMatch(row -> row[0].startsWith("R")),
                "Native Git did not recognize the three rename fixtures at the file-page boundary");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(renameComparisonBase, renameComparisonHead, method);
            var first = revisionJson(query);
            var second = revisionJson(query + "&filePage=2");
            require(first.path("changedFilesTotal").asInt() == expected.size() && second.path("changedFilesTotal").asInt() == expected.size()
                    && first.path("nextFilePage").asInt() == 2 && second.path("previousFilePage").asInt() == 1
                    && !second.has("nextFilePage"), "The pinned file pages counted rename sources and destinations separately");
            require(first.path("changes").size() == 32 && second.path("changes").size() == 2, "Unexpected grouped page sizes");
            for (int index = 0; index < expected.size(); index++) {
                var row = (index < 32 ? first : second).path("changes").get(index % 32);
                var nativeRow = expected.get(index);
                require(row.path("path").asText().equals(nativeRow[nativeRow.length - 1]), "A comparison path differs from Git order");
                if (nativeRow.length == 3) {
                    int score = row.path("similarity").asInt();
                    require(row.path("change").asText().equals("RENAME") && row.path("oldPath").asText().equals(nativeRow[1])
                            && (nativeRow[0].equals("R100") ? score == 100 : score >= 60 && score < 100),
                            "A Git rename lost its source, destination or similarity");
                } else {
                    require(row.path("change").asText().equals("MODIFY"), "A modification changed type during rename detection");
                }
            }
            var patch = first.path("downloadPatch");
            require(patch.equals(second.path("downloadPatch")) && patch.asText().contains("rename from a-original.bin\n")
                    && patch.asText().contains("rename to z-renamed.txt\n") && patch.asText().contains("GIT binary patch\n"),
                    "The complete patch lost a rename or changed between pages");
            Path patchFile = Files.writeString(directory.resolve("renames-" + method + ".diff"), patch.asText());
            applyAndReverseComparisonPatch(patchFile, first.path("diffBase").asText(), renameComparisonHead, "renames-" + method);
        }
    }

    @Then("disabling renames matches all native Git path rows and provides the complete reversible patch")
    public void verifyComparisonWithoutRenames() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var expected = runAt(List.of("git", "diff", "--name-status", "--no-renames", renameComparisonBase, renameComparisonHead),
                Map.of(), seed).lines().map(line -> line.split("\t")).toList();
        require(expected.size() == 37 && expected.getFirst()[0].equals("D")
                        && expected.getLast()[0].equals("A"), "The native fixture must separate renamed paths across the file pages");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(renameComparisonBase, renameComparisonHead, method) + "&renames=off";
            var first = revisionJson(query);
            var second = revisionJson(query + "&filePage=2");
            require(first.path("renames").asText().equals("off") && second.path("renames").asText().equals("off")
                            && first.path("changedFilesTotal").asInt() == 37 && second.path("changedFilesTotal").asInt() == 37
                            && first.path("nextFilePage").asInt() == 2 && second.path("previousFilePage").asInt() == 1
                            && !second.has("nextFilePage") && first.path("changes").size() == 32 && second.path("changes").size() == 5
                            && !first.path("renameDetectionLimited").asBoolean() && !second.path("renameDetectionLimited").asBoolean(),
                    "The response did not honor the raw path count, comparison mode and window");
            var changes = Map.of("A", "ADD", "D", "DELETE", "M", "MODIFY");
            for (int index = 0; index < expected.size(); index++) {
                var row = (index < 32 ? first : second).path("changes").get(index % 32);
                var nativeRow = expected.get(index);
                require(row.path("path").asText().equals(nativeRow[1]) && row.path("change").asText().equals(changes.get(nativeRow[0]))
                                && !row.has("similarity"),
                        "A raw compare row differs from native Git --no-renames");
            }
            var patch = first.path("downloadPatch");
            require(patch.isTextual() && patch.equals(second.path("downloadPatch")) && !patch.asText().contains("rename from ")
                            && !patch.asText().contains("rename to ") && patch.asText().contains("deleted file mode")
                            && patch.asText().contains("new file mode") && patch.asText().contains("GIT binary patch"),
                    "The complete patch failed to represent independent deleted and added Git paths on both pages");
            Path patchFile = Files.writeString(directory.resolve("no-renames-" + method + ".diff"), patch.asText());
            applyAndReverseComparisonPatch(patchFile, first.path("diffBase").asText(), renameComparisonHead, "no-renames-" + method);
            var scoped = revisionJson(query + "&path=a-original.bin");
            require(scoped.path("changes").size() == 1 && scoped.path("changes").get(0).path("change").asText().equals("DELETE")
                            && scoped.path("downloadPatch").asText().contains("deleted file mode")
                            && !scoped.path("downloadPatch").asText().contains("z-renamed.bin"),
                    "The raw comparison must apply the literal scope before the complete patch");
            require(revisionJson(comparisonQuery(renameComparisonBase, renameComparisonHead, method)).path("changedFilesTotal").asInt() == 34,
                    "Omitting the option no longer groups renames");
        }
    }

    @Then("the browser restores the no-renames file window and downloads the exact patch after the branch moves")
    public void restoreComparisonWithoutRenames() throws Exception {
        String pinned = origin + "/#/repositories/" + repositoryId + "/compare/" + renameComparisonBase
                + "/" + renameComparisonHead + "/merge-base";
        browser.setViewport(390, 844, true);
        browser.navigate(pinned);
        browser.waitForText("Renamed · a-original.bin → z-renamed.bin");
        String renames = "document.querySelector('#compare-renames')";
        String copies = "document.querySelector('#compare-copies')";
        browser.waitForExpression(renames + "?.checked === true", "Rename detection starts selected");
        browser.evaluate(copies + ".focus()");
        browser.pressKey(" ", "Space", 32);
        browser.waitForExpression(copies + "?.checked === true", "Select copy detection");
        browser.evaluate(renames + ".focus()");
        browser.pressKey(" ", "Space", 32);
        browser.waitForExpression(renames + "?.checked === false && " + copies + "?.checked === false && " + copies + "?.disabled === true",
                "Turning off rename detection clears conflicting copy selection");
        browser.keyboardActivate("document.querySelector('#compare-submit')", "Compare raw Git paths");
        browser.waitForExpression("location.hash.endsWith('/merge-base/no-renames') && !!document.querySelector('[data-comparison-file-page=next]')",
                "Submit the exact ungrouped comparison");
        browser.waitForText("DELETE · a-original.bin");
        browser.keyboardActivate("document.querySelector('[data-comparison-file-page=next]')", "Open the second raw file page");
        browser.waitForText("Files 33–37 of 37");
        browser.waitForText("ADD · z-renamed.bin");
        updateComparisonBranch(renameComparisonBase);
        browser.reload();
        browser.waitForText("Files 33–37 of 37");
        browser.waitForText("ADD · z-renamed.bin");
        require((pinned + "/no-renames/files/2").equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate(renames + "?.checked === false && document.documentElement.scrollWidth <= innerWidth")),
                "The restored file page lost the rename choice or overflowed on mobile");
        Path downloaded = downloadComparisonPatch(renameComparisonBase, renameComparisonHead, "browser-no-renames");
        require(Files.mismatch(downloaded, directory.resolve("no-renames-merge-base.diff")) == -1,
                "The restored raw page downloaded a different patch");
    }

    @Then("conflicting comparison options and revoked READ disclose no comparison")
    public void verifyNoRenamesAdmission() throws Exception {
        String query = comparisonQuery(renameComparisonBase, renameComparisonHead, "merge-base");
        for (String invalid : List.of("&renames=", "&renames=detect", "&renames=off&renames=off",
                "&renames=off&copies=detect", "&renames=off&copies=all")) assertRevisionFailure(query + invalid, 400);
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(query + "&renames=off&filePage=2", 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.comparison-result, [data-comparison-download]')")),
                "Revoked READ retained the raw file comparison");
    }

    @Then("the browser keeps both paths on the pinned file page after the branch moves")
    public void restoreComparisonRenames() throws Exception {
        String pinned = origin + "/#/repositories/" + repositoryId + "/compare/" + renameComparisonBase
                + "/" + renameComparisonHead + "/merge-base";
        browser.setViewport(390, 844, true);
        browser.navigate(pinned);
        browser.waitForText("Renamed · a-original.bin → z-renamed.bin");
        browser.keyboardActivate("document.querySelector('[data-comparison-file-page=next]')", "Next changed-file page");
        browser.waitForText("Renamed · a-original.txt → z-renamed.txt");
        updateComparisonBranch(renameComparisonBase);
        browser.reload();
        browser.waitForText("Files 33–34 of 34");
        browser.waitForText("Renamed · a-original.txt → z-renamed.txt");
        require((pinned + "/files/2").equals(browser.evaluate("location.href")), "The grouped page lost its exact selection");
        Path downloaded = downloadComparisonPatch(renameComparisonBase, renameComparisonHead, "browser-renames");
        require(Files.mismatch(downloaded, directory.resolve("renames-merge-base.diff")) == -1,
                "The pinned rename page downloaded a different patch");
    }

    @Then("the comparison discloses when the rename budget is exceeded")
    public void verifyComparisonRenameBudget() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path additions = Files.createDirectory(seed.resolve("budget"));
        for (int index = 0; index < 127; index++) {
            Files.writeString(additions.resolve(index + ".txt"), "Unpaired addition " + index + "\n");
        }
        var head = commitComparisonFixture(seed, "Exceed the comparison rename budget");
        updateComparisonBranch(head);
        var nativePaths = runAt(List.of("git", "diff", "--name-only", "--no-renames", renameComparisonBase, head),
                Map.of(), seed).lines().toList();
        var page = revisionJson(comparisonQuery(renameComparisonBase, head, "merge-base"));
        var paths = new java.util.ArrayList<String>();
        page.path("changes").forEach(change -> paths.add(change.path("path").asText()));
        require(page.path("renameDetectionLimited").asBoolean() && !page.path("fileTraversalLimited").asBoolean()
                && page.path("changedFilesTotal").asInt() == nativePaths.size() && paths.equals(nativePaths.subList(0, 32)),
                "The rename fallback did not retain and disclose the raw Git paths");
        Path patch = Files.writeString(directory.resolve("renames-fallback.diff"), page.path("downloadPatch").asText());
        applyAndReverseComparisonPatch(patch, renameComparisonBase, head, "renames-fallback");
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/compare/" + renameComparisonBase + "/" + head + "/merge-base");
        browser.waitForText("Showing individual paths because rename detection is limited.");
    }

    @When("a comparison branch has seventy commits after the selected base")
    public void seedComparisonPages() throws Exception {
        var commits = new java.util.ArrayList<String>();
        try (var source = org.eclipse.jgit.api.Git.open(directory.resolve("revision-seed").toFile());
                var walk = new org.eclipse.jgit.revwalk.RevWalk(source.getRepository());
                var inserter = source.getRepository().newObjectInserter()) {
            var tip = org.eclipse.jgit.lib.ObjectId.fromString(selectedCommit);
            var tree = walk.parseCommit(org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit)).getTree();
            for (int index = 0; index < 70; index++) {
                tip = insertComparisonCommit(inserter, tree, tip);
                commits.add(tip.name());
            }
            inserter.flush();
        }
        comparisonCommits = List.copyOf(commits.reversed());
        updateComparisonBranch(comparisonCommits.getFirst());
    }

    void updateComparisonBranch(String tip) throws Exception {
        String ref = "refs/heads/comparison-pages";
        Path source = directory.resolve("revision-seed");
        runAt(List.of("git", "update-ref", ref, tip), Map.of(), source);
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder().setGitDir(hostedRepository().toFile()).setBare().build();
                var hosted = new org.eclipse.jgit.api.Git(repo)) {
            repo.getConfig().setBoolean("gc", null, "autoDetach", false);
            hosted.fetch().setRemote(source.toUri().toString())
                    .setRefSpecs(new org.eclipse.jgit.transport.RefSpec("+" + ref + ":" + ref)).call();
        }
    }

    @Then("the comparison pages enumerate the native Git head-only set without changing the comparison")
    public void verifyComparisonCommitPages() throws Exception {
        String head = comparisonCommits.getFirst();
        var detail = revisionJson("");
        String template = detail.path("_links").path("urn:magrathea-git:rel:compare").path("href").asText();
        require(template.endsWith("{?base,head,method,commitPage,filePage,copies,path,whitespace,context,commitSide,ancestor,patchEquivalence,renames}"),
                "The advertised comparison cannot request a later commit page");
        var nativeOutput = runAt(List.of("git", "rev-list", selectedCommit + ".." + head), Map.of(), directory.resolve("revision-seed"));
        require(nativeOutput.lines().toList().equals(comparisonCommits), "Native Git disagreed with the fixture order");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(selectedCommit, head, method);
            var first = revisionJson(query);
            require(!first.path("changes").isEmpty() && first.has("downloadPatch"), "Fixture must also exercise a complete change set");
            for (int page = 1; page <= 3; page++) {
                var body = page == 1 ? first : revisionJson(query + "&commitPage=" + page);
                int start = (page - 1) * 32;
                var expected = comparisonCommits.subList(start, Math.min(start + 32, comparisonCommits.size()));
                var actual = new java.util.ArrayList<String>();
                body.path("commits").forEach(commit -> actual.add(commit.path("objectId").asText()));
                require(expected.equals(actual), "Comparison page changed the order or membership: " + page);
                require(body.path("commitPage").asInt() == page
                        && body.path("previousCommitPage").asInt() == (page == 1 ? 0 : page - 1)
                        && body.path("nextCommitPage").asInt() == (page == 3 ? 0 : page + 1),
                        "Incorrect comparison page boundaries: " + page);
                for (String field : List.of("base", "head", "method", "ahead", "behind", "mergeBase", "diffBase", "changes", "downloadPatch")) {
                    require(body.path(field).equals(first.path(field)), "Commit paging changed comparison field " + field);
                }
            }
            require(first.path("ahead").asInt() == 70 && first.path("behind").asInt(-1) == 0, "Incorrect full comparison counts");
            assertRevisionFailure(query + "&commitPage=4", 404);
        }
        String query = comparisonQuery(selectedCommit, head, "direct");
        for (String invalid : List.of("", "0", "02", "-1", "65", "2147483648", "2&commitPage=3")) {
            assertRevisionFailure(query + "&commitPage=" + invalid, 400);
        }
        assertRevisionFailure(comparisonQuery(selectedCommit, selectedCommit, "direct") + "&commitPage=2", 404);
    }

    @Then("keyboard paging reveals the new window and the browser restores it after the branch advances")
    public void restoreComparisonCommitPage() throws Exception {
        browser.setViewport(390, 844, true);
        String first = comparisonPageAddress(1);
        browser.navigate(first);
        browser.waitForText("Commits 1–32 of 70");
        browser.evaluate("document.querySelector('[data-comparison-page=next]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForText("Commits 33–64 of 70");
        require(comparisonPageAddress(2).equals(browser.evaluate("location.href")), "Next changed the pinned comparison address");
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement?.matches('[data-comparison-page-status]')")),
                "Keyboard navigation did not focus the new commit window");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const range = document.querySelector('[data-comparison-commits] p')?.getBoundingClientRect();
                  const controls = document.querySelector('[data-comparison-commits] nav')?.getBoundingClientRect();
                  return range && controls && range.top >= 0 && controls.bottom <= innerHeight;
                })()
                """)), "Keyboard paging left the new range and paging controls outside the mobile viewport");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Comparison overflows at 390px");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForText("Commits 33–64 of 70");
        String included = comparisonCommits.get(32);
        browser.waitForExpression("!!document.querySelector('[data-comparison-commits] a[href$=\"/" + included + "\"]')",
                "The restored comparison window must contain the original exact commit link");
        browser.physicalClick("document.querySelector('[data-comparison-page=next]')", "Compare the last six commits");
        browser.waitForText("Commits 65–70 of 70");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comparison-page=next]')")), "Last page still links forward");
        browser.evaluate("history.back()");
        browser.waitForText("Commits 33–64 of 70");
        browser.physicalClick("document.querySelector('[data-comparison-page=previous]')", "Compare the first 32 commits");
        browser.waitForText("Commits 1–32 of 70");
        require(first.equals(browser.evaluate("location.href")), "The first-page link did not use the original address");
    }

    @Then("a failed comparison commit page retries the same selection under current read access")
    public void recoverComparisonCommitPage() throws Exception {
        var recovery = comparisonRecovery();
        Runnable next = () -> browser.physicalClick("document.querySelector('[data-comparison-page=next]')", "Open the second comparison page");
        String failed = recovery.failRead(comparisonPageAddress(2), next);
        String suffix = comparisonQuery(selectedCommit, comparisonCommits.getFirst(), "merge-base") + "&commitPage=2";
        require(failed.equals("/api/repositories/" + repositoryId + suffix), "Retry lost the exact requested commit page");
        recovery.recover(failed, "document.querySelector('.compare-section .comparison-result')");
        browser.waitForText("Commits 33–64 of 70");
        browser.physicalClick("document.querySelector('[data-comparison-page=previous]')", "Restore the first comparison page");
        browser.waitForText("Commits 1–32 of 70");
        recovery.failRead(comparisonPageAddress(2), next);
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        assertRevisionFailure(suffix, 403);
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comparison-commits], #compare-refs option')")),
                "Revoking access disclosed commits or cached ref suggestions");
    }

    private String comparisonBaseWithMerge;
    private int baseExclusiveCount;
    private String secondPageBaseCommit;

    @When("a merge adds a second ancestry to the comparison base")
    public void seedBaseCommitSides() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var dates = new java.util.HashMap<>(gitEnvironment());
        dates.put("GIT_AUTHOR_DATE", "2030-02-02T12:00:00Z");
        dates.put("GIT_COMMITTER_DATE", "2030-02-02T12:00:00Z");
        String tree = runAt(List.of("git", "rev-parse", selectedCommit + "^{tree}"), dates, seed).strip();
        String side = runAt(List.of("git", "commit-tree", tree, "-p", selectedCommit, "-m", "Base-side work"), dates, seed).strip();
        String sideTip = runAt(List.of("git", "commit-tree", tree, "-p", side, "-m", "More base-side work"), dates, seed).strip();
        comparisonBaseWithMerge = runAt(List.of("git", "commit-tree", tree, "-p", comparisonCommits.getFirst(), "-p",
                sideTip, "-m", "Merge base-side work"), dates, seed).strip();
        updateComparisonBranch(comparisonBaseWithMerge);
    }

    @Then("the base commit pages match native Git while the comparison and patch keep their direction")
    public void verifyComparisonBaseSide() throws Exception {
        Path seed = directory.resolve("revision-seed");
        List<String> baseOnly = runAt(List.of("git", "rev-list", defaultCommit + ".." + comparisonBaseWithMerge),
                gitEnvironment(), seed).lines().toList();
        List<String> headOnly = runAt(List.of("git", "rev-list", comparisonBaseWithMerge + ".." + defaultCommit),
                gitEnvironment(), seed).lines().toList();
        baseExclusiveCount = baseOnly.size();
        secondPageBaseCommit = baseOnly.get(32);
        require(baseExclusiveCount == 73 && headOnly.equals(List.of(defaultCommit)), "Unexpected exclusive sets in the fixture");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(comparisonBaseWithMerge, defaultCommit, method);
            var normal = revisionJson(query);
            var active = revisionJson(query + "&commitSide=base");
            require(active.path("commitSide").asText().equals("base"),
                    "Comparison must publish an explicit base-commit window without reversing the revisions");
            require(normal.path("commits").valueStream().map(commit -> commit.path("objectId").asText()).toList().equals(headOnly)
                            && normal.path("ahead").asInt() == 1 && normal.path("behind").asInt() == baseExclusiveCount
                            && !normal.path("downloadPatch").asText().isEmpty(),
                    "The fixture must have both sides and a complete patch");
            for (int page = 1; page <= 3; page++) {
                var window = page == 1 ? active : revisionJson(query + "&commitPage=" + page + "&commitSide=base");
                var commits = window.path("commits").valueStream().map(commit -> commit.path("objectId").asText()).toList();
                require(commits.equals(baseOnly.subList((page - 1) * 32, Math.min(page * 32, baseExclusiveCount)))
                                && window.path("commitSide").asText().equals("base") && window.path("commitPage").asInt() == page
                                && window.path("previousCommitPage").asInt() == (page == 1 ? 0 : page - 1)
                                && window.path("nextCommitPage").asInt() == (page == 3 ? 0 : page + 1),
                        "Base window differs from native Git on page " + page + ": " + commits);
                for (String field : List.of("base", "head", "method", "ahead", "behind", "mergeBase", "diffBase", "changes", "downloadPatch")) {
                    require(window.path(field).equals(normal.path(field)), "Changing commit side changed " + field);
                }
            }
            assertRevisionFailure(query + "&commitPage=4&commitSide=base", 404);
        }
        String direct = comparisonQuery(comparisonBaseWithMerge, defaultCommit, "direct");
        for (String invalid : List.of("", "other", "base&commitSide=base")) {
            assertRevisionFailure(direct + "&commitSide=" + invalid, 400);
        }
        var empty = revisionJson(comparisonQuery(selectedCommit, defaultCommit, "direct") + "&commitSide=base");
        require(empty.path("behind").asInt(-1) == 0 && empty.path("commits").isEmpty() && !empty.has("nextCommitPage"),
                "An ancestor base has an empty exclusive set");
    }

    @Then("switching sides and paging retains the pinned comparison through branch movement and browser history")
    public void browseComparisonBaseSide() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(comparisonSideAddress(1).replace("/base-commits", ""));
        browser.waitForText("Commits only in head");
        browser.keyboardActivate("document.querySelector('[data-comparison-commit-side=base]')", "Show exclusive base commits");
        browser.waitForText("Commits 1–32 of " + baseExclusiveCount);
        require(comparisonSideAddress(1).equals(browser.evaluate("location.href")), "Switching sides changed the comparison options");
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement?.matches('[data-comparison-page-status]')")),
                "Keyboard switching did not focus the new commit window");
        browser.keyboardActivate("document.querySelector('[data-comparison-page=next]')", "Read the next base commits");
        browser.waitForText("Commits 33–64 of " + baseExclusiveCount);
        require(comparisonSideAddress(2).equals(browser.evaluate("location.href")), "Base paging changed the comparison selection");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForText("Commits 33–64 of " + baseExclusiveCount);
        browser.waitForExpression("!!document.querySelector('[data-comparison-commits] a[href$=\"/" + secondPageBaseCommit + "\"]')",
                "Restore the captured base commit window and its exact commit link");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Comparison side paging overflows the mobile viewport");
        browser.evaluate("history.back()");
        browser.waitForText("Commits 1–32 of " + baseExclusiveCount);
        browser.keyboardActivate("document.querySelector('[data-comparison-commit-side=head]')", "Return to the exclusive head commits");
        browser.waitForText("Commits only in head");
    }

    @Then("a base commit page retries at the same side under current read access")
    public void retryComparisonBaseSide() throws Exception {
        browser.navigate(comparisonSideAddress(1));
        browser.waitForText("Commits 1–32 of " + baseExclusiveCount);
        var recovery = comparisonRecovery();
        Runnable next = () -> browser.physicalClick("document.querySelector('[data-comparison-page=next]')", "Read the second base page");
        String query = comparisonQuery(comparisonBaseWithMerge, defaultCommit, "merge-base");
        String failed = recovery.failRead(comparisonSideAddress(2), next);
        require(failed.equals("/api/repositories/" + repositoryId + query + "&commitPage=2&path=README.md&commitSide=base"),
                "Retry lost the exact base window or comparison scope: " + failed);
        recovery.recover(failed, "document.querySelector('.compare-section .comparison-result')");
        browser.waitForText("Commits 33–64 of " + baseExclusiveCount);
        browser.navigate(comparisonSideAddress(1));
        browser.waitForText("Commits 1–32 of " + baseExclusiveCount);
        recovery.failRead(comparisonSideAddress(2), next);
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        assertRevisionFailure(query + "&commitPage=2&commitSide=base", 403);
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comparison-commits], #compare-refs option')")),
                "The refused retry exposed a commit side or remembered ref suggestions");
    }

    private String comparisonSideAddress(int page) {
        return origin + "/#/repositories/" + repositoryId + "/compare/" + comparisonBaseWithMerge + "/" + defaultCommit
                + "/merge-base/base-commits" + (page > 1 ? "/page/" + page : "") + "/layout/split/path/README.md";
    }

    private String crissCrossBase;
    private String crissCrossHead;
    private List<String> bestAncestors;

    @When("the comparison tips have two distinct best common ancestor trees")
    public void seedAmbiguousComparison() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var env = new java.util.HashMap<>(gitEnvironment());
        env.put("GIT_INDEX_FILE", directory.resolve("comparison-ancestor-index").toString());
        String selectedTree = runAt(List.of("git", "rev-parse", selectedCommit + "^{tree}"), env, seed).strip();
        String defaultTree = runAt(List.of("git", "rev-parse", defaultCommit + "^{tree}"), env, seed).strip();
        String other = runAt(List.of("git", "commit-tree", selectedTree, "-p", selectedCommit, "-m", "Other best ancestor"), env, seed).strip();
        runAt(List.of("git", "read-tree", selectedTree), env, seed);
        Path newContent = Files.writeString(directory.resolve("merge-readme.txt"), "# Result of both sides\n");
        String headBlob = runAt(List.of("git", "hash-object", "-w", newContent.toString()), env, seed).strip();
        runAt(List.of("git", "update-index", "--add", "--cacheinfo", "100644," + headBlob + ",README.md"), env, seed);
        String headTree = runAt(List.of("git", "write-tree"), env, seed).strip();
        crissCrossBase = runAt(List.of("git", "commit-tree", defaultTree, "-p", defaultCommit, "-p", other,
                "-m", "Left criss-cross tip"), env, seed).strip();
        crissCrossHead = runAt(List.of("git", "commit-tree", headTree, "-p", other, "-p", defaultCommit,
                "-m", "Right criss-cross tip"), env, seed).strip();
        bestAncestors = runAt(List.of("git", "merge-base", "--all", crissCrossBase, crissCrossHead), env, seed)
                .lines().sorted().toList();
        require(bestAncestors.size() == 2 && bestAncestors.containsAll(List.of(defaultCommit, other)),
                "The native fixture must have two different best ancestors");
        updateComparisonBranch(crissCrossBase);
        updateComparisonBranch(crissCrossHead);
    }

    @Then("Compare exposes the exact native Git merge bases and admits only those choices")
    public void verifyAmbiguousComparisonChoices() throws Exception {
        String compare = comparisonQuery(crissCrossBase, crissCrossHead, "merge-base");
        var initial = revisionJson(compare);
        require(initial.path("mergeBases").valueStream().map(tools.jackson.databind.JsonNode::asText).toList().equals(bestAncestors),
                "Compare should disclose the exact best ancestors from native Git");
        require(initial.path("graphStatus").asText().equals("MULTIPLE_BASES") && !initial.has("mergeBase")
                        && !initial.has("ancestor") && !initial.has("diffBase") && !initial.has("downloadPatch")
                        && initial.path("ahead").asInt() == 1 && initial.path("behind").asInt() == 1,
                "An ambiguous comparison selected an ancestor without the reader");
        for (String invalid : List.of(selectedCommit, crissCrossHead, "0".repeat(40))) {
            assertRevisionFailure(compare + "&ancestor=" + invalid, 404);
        }
        for (String invalid : List.of("not-an-oid", "", bestAncestors.getFirst() + "&ancestor=" + bestAncestors.getLast())) {
            assertRevisionFailure(compare + "&ancestor=" + invalid, 400);
        }
        assertRevisionFailure(comparisonQuery(crissCrossBase, crissCrossHead, "direct") + "&ancestor=" + bestAncestors.getFirst(), 400);
        var existing = revisionJson(comparisonQuery(selectedCommit, crissCrossHead, "merge-base"));
        require(existing.path("mergeBase").asText().equals(selectedCommit) && existing.path("diffBase").asText().equals(selectedCommit)
                        && !existing.has("ancestor"), "Unique ancestry must continue to select its ordinary diff base");
    }

    @When("the operator selects each ancestor in a scoped comparison")
    public void chooseComparisonAncestors() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(ancestorAddress(selectedCommit));
        browser.waitForText("The selected ancestor is unavailable for this comparison.");
        browser.keyboardActivate("document.querySelector('[data-reset-comparison-ancestor]')", "Open the proven ancestor choices");
        browser.waitForExpression("location.href === '" + ancestorAddress("") + "'", "Return to the same pair and scope");
        browser.waitForText("These histories have multiple best common ancestors.");
        browser.waitForExpression("document.querySelector('[data-comparison-ancestor] select')?.options.length === 3"
                + " && !document.querySelector('[data-comparison-files]')", "Two exact merge bases without an automatic diff");
        chooseAncestor(bestAncestors.getFirst());
        Path patch = downloadComparisonPatch(crissCrossBase, crissCrossHead, "first-ancestor-download");
        applyAndReverseComparisonPatch(patch, bestAncestors.getFirst(), crissCrossHead, "first-ancestor");
        chooseAncestor(bestAncestors.getLast());
    }

    @Then("the pinned file comparison and downloaded patch use the chosen ancestor")
    public void verifyChosenComparisonAncestors() throws Exception {
        var first = revisionJson(comparisonQuery(crissCrossBase, crissCrossHead, "merge-base")
                + "&path=README.md&ancestor=" + bestAncestors.getFirst());
        var last = revisionJson(comparisonQuery(crissCrossBase, crissCrossHead, "merge-base")
                + "&path=README.md&ancestor=" + bestAncestors.getLast());
        for (var entry : Map.of(bestAncestors.getFirst(), first, bestAncestors.getLast(), last).entrySet()) {
            var body = entry.getValue();
            require(body.path("ancestor").asText().equals(entry.getKey()) && body.path("diffBase").asText().equals(entry.getKey())
                            && body.path("base").asText().equals(crissCrossBase) && body.path("head").asText().equals(crissCrossHead)
                            && body.path("changes").size() == 1 && body.path("changes").get(0).path("path").asText().equals("README.md")
                            && body.path("ahead").asInt() == 1 && body.path("behind").asInt() == 1,
                    "The selected merge base altered the compared pair, scope or commit counts");
        }
        Path patch = downloadComparisonPatch(crissCrossBase, crissCrossHead, "second-ancestor-download");
        require(Files.readString(patch).equals(last.path("downloadPatch").asText())
                        && !first.path("downloadPatch").equals(last.path("downloadPatch")),
                "Distinct ancestor trees must yield distinct pinned patches");
        applyAndReverseComparisonPatch(patch, bestAncestors.getLast(), crissCrossHead, "second-ancestor");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForText("Download diff");
        require(ancestorAddress(bestAncestors.getLast()).equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Reload after a branch moved lost the compact pinned ancestor choice");
        browser.evaluate("history.back()");
        browser.waitForExpression("location.href === '" + ancestorAddress(bestAncestors.getFirst()) + "'"
                + " && document.querySelector('[data-comparison-ancestor] select')?.value === '" + bestAncestors.getFirst() + "'",
                "Back restores the first exact ancestor");
    }

    @Then("the same ancestor and scope are retried only under current repository read access")
    public void retryChosenComparisonAncestor() throws Exception {
        var recovery = comparisonRecovery();
        String ancestor = bestAncestors.getLast();
        Runnable switchAncestor = () -> submitAncestor(ancestor);
        String suffix = comparisonQuery(crissCrossBase, crissCrossHead, "merge-base") + "&path=README.md&ancestor=" + ancestor;
        String failed = recovery.failRead(ancestorAddress(ancestor), switchAncestor);
        require(failed.equals("/api/repositories/" + repositoryId + suffix), "Retry changed the chosen ancestor or scope: " + failed);
        recovery.recover(failed, "document.querySelector('.compare-section .comparison-result')");
        browser.waitForText("Download diff");
        browser.navigate(ancestorAddress(bestAncestors.getFirst()));
        browser.waitForText("Download diff");
        recovery.failRead(ancestorAddress(ancestor), switchAncestor);
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        assertRevisionFailure(suffix, 403);
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comparison-ancestor], #compare-refs option')")),
                "Revoking READ retained ancestor suggestions");
    }

    private void chooseAncestor(String ancestor) {
        submitAncestor(ancestor);
        browser.waitForExpression("location.href === '" + ancestorAddress(ancestor) + "'"
                + " && !!document.querySelector('[data-comparison-files]')", "Read the selected ancestor's changed files");
    }

    private void submitAncestor(String ancestor) {
        browser.evaluate("document.querySelector('[data-comparison-ancestor] select').value = '" + ancestor + "'");
        browser.keyboardActivate("document.querySelector('[data-comparison-ancestor] button')", "Compare from the selected ancestor");
    }

    private String ancestorAddress(String ancestor) {
        return origin + "/#/repositories/" + repositoryId + "/compare/" + crissCrossBase + "/" + crissCrossHead
                + "/merge-base" + (ancestor.isEmpty() ? "" : "/ancestor/" + ancestor) + "/layout/split/path/README.md";
    }

    private String comparisonPageAddress(int page) {
        String address = origin + "/#/repositories/" + repositoryId + "/compare/" + selectedCommit
                + "/" + comparisonCommits.getFirst() + "/merge-base";
        return page == 1 ? address : address + "/page/" + page;
    }

    private String comparisonFilesHead;
    private String binaryPatchAncestor;
    private String binaryPatchBase;
    private String binaryPatchHead;

    @When("the compared revisions have mixed text and binary changes")
    public void seedBinaryComparison() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", selectedCommit), gitEnvironment(), seed);
        Path assets = Files.createDirectory(seed.resolve("assets"));
        Files.write(assets.resolve("changed file.bin"), new byte[]{0, 1, 3, 4, 5});
        Files.write(assets.resolve("removed.bin"), new byte[]{0, 9, 7});
        Files.write(assets.resolve("link"), new byte[]{0, 6, 2});
        binaryPatchAncestor = commitBinaryFixture(seed, "Record original binary assets");

        Files.writeString(seed.resolve("base-only.txt"), "Base side only\n");
        binaryPatchBase = commitBinaryFixture(seed, "Advance the comparison base");
        updateComparisonBranch(binaryPatchBase);
        runAt(List.of("git", "switch", "--detach", binaryPatchAncestor), gitEnvironment(), seed);
        Files.write(assets.resolve("changed file.bin"), binaryFixtureBytes(2048, 41));
        Files.setPosixFilePermissions(assets.resolve("changed file.bin"), PosixFilePermissions.fromString("rwxr-xr-x"));
        Files.delete(assets.resolve("removed.bin"));
        Files.delete(assets.resolve("link"));
        Files.createSymbolicLink(assets.resolve("link"), Path.of("../README.md"));
        Files.write(assets.resolve("entrée.bin"), new byte[]{(byte) 0xff, (byte) 0xfe, 3, 5, 7});
        Files.writeString(seed.resolve("README.md"), "# Mixed comparison\n\nReview the selected assets.\n");
        binaryPatchHead = commitBinaryFixture(seed, "Change the text and binary assets");
        updateComparisonBranch(binaryPatchHead);
    }

    private String commitBinaryFixture(Path seed, String message) throws Exception {
        runAt(List.of("git", "add", "--all"), gitEnvironment(), seed);
        runAt(List.of("git", "commit", "-m", message), gitEnvironment(), seed);
        return runAt(List.of("git", "rev-parse", "HEAD"), Map.of(), seed).strip();
    }

    private static byte[] binaryFixtureBytes(int length, long seed) {
        byte[] bytes = new byte[length];
        new java.util.Random(seed).nextBytes(bytes);
        bytes[0] = 0;
        return bytes;
    }

    @Then("native Git applies and reverses the complete binary patch for each comparison method")
    public void verifyBinaryComparison() throws Exception {
        for (String method : List.of("direct", "merge-base")) {
            var result = revisionJson(comparisonQuery(binaryPatchBase, binaryPatchHead, method));
            String start = method.equals("direct") ? binaryPatchBase : binaryPatchAncestor;
            require(result.path("diffBase").asText().equals(start) && !result.path("truncated").asBoolean(),
                    "The mixed comparison must be complete at the selected method");
            String patch = result.path("downloadPatch").asText();
            require(patch.contains("GIT binary patch"), "The complete mixed comparison has no applicable binary download");
            require(patch.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 128 * 1024, "Patch exceeds the serialization budget");
            Path file = directory.resolve("comparison-" + method + ".diff");
            Files.writeString(file, patch);
            applyAndReverseComparisonPatch(file, start, binaryPatchHead, "binary-" + method);
        }
    }

    void applyAndReverseComparisonPatch(Path patch, String start, String head, String label) throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path client = directory.resolve("patch-client-" + label);
        runAt(List.of("git", "worktree", "add", "--detach", client.toString(), start), gitEnvironment(), seed);
        String beforeTree = runAt(List.of("git", "rev-parse", start + "^{tree}"), Map.of(), client).strip();
        String afterTree = runAt(List.of("git", "rev-parse", head + "^{tree}"), Map.of(), client).strip();
        runAt(List.of("git", "apply", "--index", patch.toString()), Map.of(), client);
        require(afterTree.equals(runAt(List.of("git", "write-tree"), Map.of(), client).strip()), "Applying the patch did not recreate the captured head tree");
        runAt(List.of("git", "apply", "--index", "--reverse", patch.toString()), Map.of(), client);
        require(beforeTree.equals(runAt(List.of("git", "write-tree"), Map.of(), client).strip()), "Reversing the patch did not restore the effective base tree");
    }

    @Then("comparisons exceeding a blob or serialization limit withhold the entire download")
    public void rejectOversizedBinaryComparisons() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path file = seed.resolve("assets/changed file.bin");
        Files.write(file, binaryFixtureBytes(65537, 17));
        String outsideBlob = commitBinaryFixture(seed, "Exceed the comparison blob limit");
        updateComparisonBranch(outsideBlob);
        var oversized = revisionJson(comparisonQuery(binaryPatchHead, outsideBlob, "direct"));
        require(!oversized.has("downloadPatch"), "Binary content exceeded the per-blob limit");

        Files.write(file, binaryFixtureBytes(60 * 1024, 11));
        String first = commitBinaryFixture(seed, "Add the first incompressible binary");
        Files.write(file, binaryFixtureBytes(60 * 1024, 12));
        String second = commitBinaryFixture(seed, "Change to a different incompressible binary");
        updateComparisonBranch(second);
        var outsidePatch = revisionJson(comparisonQuery(first, second, "direct"));
        require(!outsidePatch.path("truncated").asBoolean() && outsidePatch.path("changes").get(0).path("status").asText().equals("BINARY")
                && !outsidePatch.has("downloadPatch"), "An oversized binary serialization leaked a partial download");
    }

    @Then("the browser downloads the exact binary patch after a branch moves and conceals it after read revocation")
    public void downloadBinaryComparisonInBrowser() throws Exception {
        String address = origin + "/#/repositories/" + repositoryId + "/compare/" + binaryPatchBase + "/" + binaryPatchHead + "/merge-base";
        browser.setViewport(390, 844, true);
        browser.navigate(address);
        browser.waitForText("Binary content");
        browser.waitForText("Download diff");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForText("Download diff");
        Path file = downloadComparisonPatch(binaryPatchBase, binaryPatchHead, "browser-binary-comparison");
        require(Files.mismatch(file, directory.resolve("comparison-merge-base.diff")) == -1, "Download bytes differ from the previously authorized patch");
        applyAndReverseComparisonPatch(file, binaryPatchAncestor, binaryPatchHead, "browser-binary");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(comparisonQuery(binaryPatchBase, binaryPatchHead, "merge-base"), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.comparison-result')")), "Revocation retained the binary patch action");
    }

    private Path downloadComparisonPatch(String base, String head, String label) throws Exception {
        Path downloads = Files.createDirectory(directory.resolve(label));
        browser.allowDownloads(downloads);
        browser.keyboardActivate("[...document.querySelectorAll('button')].find(button => button.textContent === 'Download diff')",
                "Download the complete comparison diff");
        Path file = downloads.resolve(base.substring(0, 12) + "-" + head.substring(0, 12) + ".diff");
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!Files.isRegularFile(file) && System.nanoTime() < deadline) Thread.sleep(25);
        require(Files.isRegularFile(file), "The browser did not save the pinned comparison patch");
        return file;
    }

    @When("the comparison head changes more than two pages of files")
    public void seedChangedFilePages() throws Exception {
        Path source = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", comparisonCommits.getFirst()), gitEnvironment(), source);
        Path replaced = source.resolve("entry-00.txt");
        Files.delete(replaced);
        Files.writeString(Files.createDirectory(replaced).resolve("replacement.txt"), "A directory replaced the original file\n");
        Path changed = Files.createDirectory(source.resolve("review"));
        for (int index = 1; index <= 65; index++) {
            Files.writeString(changed.resolve(String.format(java.util.Locale.ROOT, "case-%02d.txt", index)), "Updated review case\n");
        }
        Files.write(changed.resolve("image.bin"), new byte[] {0, 1, 2});
        Files.writeString(Files.createDirectory(changed.resolve("notes")).resolve("next.txt"), "Nested addition\n");
        runAt(List.of("git", "add", "--all"), gitEnvironment(), source);
        runAt(List.of("git", "commit", "-m", "Add the review files"), gitEnvironment(), source);
        comparisonFilesHead = runAt(List.of("git", "rev-parse", "HEAD"), Map.of(), source).strip();
        updateComparisonBranch(comparisonFilesHead);
    }

    @Then("changed-file pages match native Git and offer the same complete applicable patch")
    public void verifyChangedFilePages() throws Exception {
        String template = revisionJson("").path("_links").path("urn:magrathea-git:rel:compare").path("href").asText();
        require(template.endsWith("{?base,head,method,commitPage,filePage,copies,path,whitespace,context,commitSide,ancestor,patchEquivalence,renames}"),
                "The comparison relation does not advertise a changed-file page");
        var expected = runAt(List.of("git", "diff", "--name-only", "--no-renames", selectedCommit, comparisonFilesHead),
                Map.of(), directory.resolve("revision-seed")).lines().toList();
        require(expected.size() == 70, "Fixture must change precisely seventy paths");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(selectedCommit, comparisonFilesHead, method) + "&commitPage=2";
            var initial = revisionJson(query);
            var completePatch = initial.path("downloadPatch");
            require(completePatch.asText().contains("GIT binary patch"),
                    "A complete comparison patch within the byte budget was withheld because its files spanned multiple pages");
            Path patchFile = directory.resolve("all-pages-" + method + ".diff");
            Files.writeString(patchFile, completePatch.asText());
            applyAndReverseComparisonPatch(patchFile, initial.path("diffBase").asText(), comparisonFilesHead, "all-pages-" + method);
            for (int page = 1; page <= 3; page++) {
                var actual = page == 1 ? initial : revisionJson(query + "&filePage=" + page);
                var paths = new java.util.ArrayList<String>();
                actual.path("changes").forEach(change -> paths.add(change.path("path").asText()));
                int start = (page - 1) * 32;
                require(paths.equals(expected.subList(start, Math.min(start + 32, expected.size()))), "Changed-file page differs from native Git");
                require(actual.path("filePage").asInt() == page && actual.path("changedFilesTotal").asInt() == 70
                        && !actual.path("fileTraversalLimited").asBoolean()
                        && actual.path("previousFilePage").asInt() == (page == 1 ? 0 : page - 1)
                        && actual.path("nextFilePage").asInt() == (page == 3 ? 0 : page + 1)
                        && actual.path("downloadPatch").equals(completePatch), "The changed-file page or its complete patch differs from the pinned comparison");
                for (String field : List.of("base", "head", "method", "diffBase", "commits", "commitPage", "ahead", "behind")) {
                    require(actual.path(field).equals(initial.path(field)), "Changed-file paging changed the selection: " + field);
                }
                if (page == 3) require(actual.path("changes").toString().contains("BINARY"), "The last page lost the binary change status");
            }
            assertRevisionFailure(query + "&filePage=4", 404);
        }
        String query = comparisonQuery(selectedCommit, comparisonFilesHead, "direct");
        for (String invalid : List.of("", "0", "02", "-1", "129", "2147483648", "2&filePage=3")) {
            assertRevisionFailure(query + "&filePage=" + invalid, 400);
        }
    }

    @Then("the file pages disclose an exhausted tree budget without offering a partial download")
    public void verifyChangedFileBudget() throws Exception {
        Path source = directory.resolve("revision-seed");
        Path many = Files.createDirectory(source.resolve("tree-limit"));
        for (int index = 0; index < 4100; index++) {
            Files.writeString(many.resolve(String.format(java.util.Locale.ROOT, "%04d.txt", index)), "Bounded traversal fixture\n");
        }
        runAt(List.of("git", "add", "tree-limit"), gitEnvironment(), source);
        runAt(List.of("git", "commit", "-m", "Exceed the comparison tree budget"), gitEnvironment(), source);
        String limitHead = runAt(List.of("git", "rev-parse", "HEAD"), Map.of(), source).strip();
        updateComparisonBranch(limitHead);
        String query = comparisonQuery(selectedCommit, limitHead, "merge-base");
        var page = revisionJson(query + "&filePage=2");
        require(page.path("fileTraversalLimited").asBoolean() && !page.has("changedFilesTotal")
                && !page.has("downloadPatch") && page.path("changes").size() == 32 && page.path("nextFilePage").asInt() == 3,
                "A bounded prefix must not claim an exact total or full patch");
        assertRevisionFailure(query + "&filePage=128", 404);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/compare/" + selectedCommit + "/" + limitHead + "/merge-base/files/2");
        browser.waitForText("Comparison limit reached. Showing available changes.");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('#comparison-file-range').textContent === 'Files 33–64'"
                + " && !Array.from(document.querySelectorAll('button')).some(button => button.textContent === 'Download diff')")),
                "An exhausted scan should show only the observed file range without a complete download");
        updateComparisonBranch(comparisonFilesHead);
    }

    @Then("complete patch line totals agree with native Git across comparison pages and path scopes")
    public void completeComparisonLineCounts() throws Exception {
        Path source = directory.resolve("revision-seed");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(selectedCommit, comparisonFilesHead, method) + "&commitPage=2";
            var first = revisionJson(query);
            String effectiveBase = first.path("diffBase").asText();
            var expected = nativePatchLineCounts(List.of("git", "diff", "--numstat", effectiveBase, comparisonFilesHead), source);
            require(expected.get(0) > 64 && expected.get(1) > 0 && expected.get(2) > 0,
                    "Native fixture must include changes spanning several pages, a deletion and binary data");
            for (int page = 1; page <= 3; page++) {
                var result = revisionJson(query + "&filePage=" + page);
                requirePatchLineCounts(result, expected);
                require(result.path("downloadPatch").equals(first.path("downloadPatch")), "Paging changed the counted patch");
            }
            var scoped = revisionJson(query + "&path=review&whitespace=ignore-all&context=10");
            var scopedCounts = nativePatchLineCounts(
                    List.of("git", "diff", "--numstat", effectiveBase, comparisonFilesHead, "--", "review"), source);
            require(scopedCounts.get(0) < expected.get(0) && scopedCounts.get(1) < expected.get(1)
                    && scopedCounts.get(2).equals(expected.get(2)), "The path fixture must exclude some changes");
            requirePatchLineCounts(scoped, scopedCounts);
            Path patch = directory.resolve("comparison-line-summary.diff");
            Files.writeString(patch, scoped.path("downloadPatch").asText());
            require(nativePatchLineCounts(List.of("git", "apply", "--numstat", patch.toString()), source).equals(scopedCounts),
                    "The scoped patch and Git diff must agree on numstat");
        }
        requirePatchLineCounts(revisionJson(comparisonQuery(selectedCommit, selectedCommit, "direct")), List.of(0, 0, 0));
    }

    private List<Integer> nativePatchLineCounts(List<String> command, Path source) throws Exception {
        int additions = 0;
        int deletions = 0;
        int binary = 0;
        for (String line : runAt(command, gitEnvironment(), source).lines().toList()) {
            var fields = line.split("\t", 3);
            require(fields.length == 3, "Unexpected native Git numstat row");
            if (fields[0].equals("-") && fields[1].equals("-")) {
                binary++;
            } else {
                additions += Integer.parseInt(fields[0]);
                deletions += Integer.parseInt(fields[1]);
            }
        }
        return List.of(additions, deletions, binary);
    }

    private static void requirePatchLineCounts(tools.jackson.databind.JsonNode comparison, List<Integer> expected) {
        var stats = comparison.path("patchLineStats");
        require(stats.isObject() && stats.path("additions").asInt(-1) == expected.get(0)
                        && stats.path("deletions").asInt(-1) == expected.get(1),
                "Complete patch line totals must match native Git numstat");
    }

    @Then("a truncated comparison withholds complete patch line totals")
    public void withholdTruncatedPatchLineCounts() throws Exception {
        verifyChangedFileBudget();
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comparison-patch-line-stats]')")),
                "A partial comparison must not display complete patch totals");
    }

    @Then("keyboard paging and reload preserve the complete totals under current repository read access")
    public void browseCompletePatchLineCounts() throws Exception {
        String first = origin + "/#/repositories/" + repositoryId + "/compare/" + selectedCommit + "/" + comparisonFilesHead + "/direct";
        browser.setViewport(390, 844, true);
        browser.navigate(first);
        browser.waitForText("Files 1–32 of 70");
        String summary = "document.querySelector('[data-comparison-patch-line-stats]')";
        browser.waitForExpression(summary + "?.textContent.includes('Complete patch')", "Read the complete patch totals");
        String text = String.valueOf(browser.evaluate(summary + ".textContent"));
        browser.keyboardActivate("document.querySelector('[data-comparison-file-page=next]')", "Next changed-file page");
        browser.waitForText("Files 33–64 of 70");
        require(text.equals(browser.evaluate(summary + ".textContent")), "Page two changed the complete patch totals");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForExpression(summary + "?.textContent === " + jsonText(text), "Reload the same complete totals after a branch moves");
        require((first + "/files/2").equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Reload must preserve the exact comparison and fit the mobile viewport");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(comparisonQuery(selectedCommit, comparisonFilesHead, "direct") + "&filePage=2", 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + summary)), "Denied navigation retained the patch statistics");
    }

    @Then("the browser restores the selected file page and its complete download after the branch moves and brings the recovered file controls into view under current access")
    public void restoreAndRetryChangedFilePage() throws Exception {
        String first = origin + "/#/repositories/" + repositoryId + "/compare/" + selectedCommit
                + "/" + comparisonFilesHead + "/merge-base/page/2";
        String second = first + "/files/2";
        browser.setViewport(390, 844, true);
        browser.navigate(first);
        browser.waitForText("Files 1–32 of 70");
        browser.evaluate("document.querySelector('[data-comparison-file-page=next]').focus()");
        browser.pressKey("Enter", "Enter", 13);
        browser.waitForExpression("document.activeElement?.matches('[data-comparison-file-status]')"
                + " && document.querySelector('[data-comparison-files] nav')?.getBoundingClientRect().bottom <= innerHeight",
                "Keyboard file paging places the current file range and controls in view");
        require(second.equals(browser.evaluate("location.href")), "File navigation changed the commit window or exact pair");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForText("Files 33–64 of 70");
        browser.waitForText("Commits 33–64 of 71");
        Path downloaded = downloadComparisonPatch(selectedCommit, comparisonFilesHead, "browser-all-pages");
        require(Files.mismatch(downloaded, directory.resolve("all-pages-merge-base.diff")) == -1,
                "The continued page did not download the same complete patch after the branch moved");
        browser.back();
        browser.waitForText("Files 1–32 of 70");
        var recovery = comparisonRecovery();
        Runnable next = () -> browser.physicalClick("document.querySelector('[data-comparison-file-page=next]')", "Next changed-file page");
        String request = "/api/repositories/" + repositoryId
                + comparisonQuery(selectedCommit, comparisonFilesHead, "merge-base") + "&commitPage=2&filePage=2";
        require(recovery.failRead(second, next).equals(request), "Changed-file recovery lost the selected page");
        recovery.recover(request, "document.querySelector('[data-comparison-file-status]')");
        browser.waitForText("Files 33–64 of 70");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-comparison-files] nav').getBoundingClientRect().bottom <= innerHeight")),
                "Retry left the restored Changed files controls outside the mobile viewport");
        browser.physicalClick("document.querySelector('[data-comparison-file-page=previous]')", "Previous changed-file page");
        browser.waitForText("Files 1–32 of 70");
        recovery.failRead(second, next);
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comparison-files], #compare-refs option')"
                        + " && ![...document.querySelectorAll('button')].some(button => button.textContent === 'Download diff')")),
                "Revoked comparison retained changed files or ref suggestions");
    }

    @Then("comparing the diverging tips agrees with native Git for both comparison methods")
    public void compareDivergingTips() throws Exception {
        var detail = get("/api/repositories/" + repositoryId);
        require(detail.body().contains("urn:magrathea-git:rel:compare"), "Repository has no advertised revision comparison");
        Path seed = directory.resolve("revision-seed");
        for (String method : List.of("direct", "merge-base")) {
            var result = revisionJson(comparisonQuery(sideCommit, defaultCommit, method));
            String ancestor = runAt(List.of("git", "merge-base", sideCommit, defaultCommit), Map.of(), seed).strip();
            require(result.path("base").asText().equals(sideCommit) && result.path("head").asText().equals(defaultCommit)
                    && result.path("method").asText().equals(method) && result.path("mergeBase").asText().equals(ancestor)
                    && result.path("diffBase").asText().equals(method.equals("direct") ? sideCommit : ancestor),
                    "Comparison substituted a tip, method or merge base");
            var nativeCounts = runAt(List.of("git", "rev-list", "--left-right", "--count", sideCommit + "..." + defaultCommit), Map.of(), seed).strip().split("\\s+");
            require(result.path("behind").asInt(-1) == Integer.parseInt(nativeCounts[0])
                    && result.path("ahead").asInt(-1) == Integer.parseInt(nativeCounts[1])
                    && result.path("commits").size() == 1 && result.path("commits").get(0).path("objectId").asText().equals(defaultCommit),
                    "Comparison lost the asymmetric Git commit sets");
            var expected = runAt(List.of("git", "diff", "--name-only", method.equals("direct") ? sideCommit : ancestor, defaultCommit), Map.of(), seed).lines().toList();
            var actual = new java.util.ArrayList<String>();
            result.path("changes").forEach(change -> actual.add(change.path("path").asText()));
            require(actual.equals(expected) && !result.path("truncated").asBoolean(), "File list differs from native Git");
        }
        var same = revisionJson(comparisonQuery(defaultCommit, defaultCommit, "merge-base"));
        require(same.path("ahead").asInt(-1) == 0 && same.path("behind").asInt(-1) == 0
                && same.path("changes").isEmpty() && same.path("diffBase").asText().equals(defaultCommit), "Equal tips changed");
    }

    @Then("comparison distinguishes unrelated histories and refuses an incomplete patch download")
    public void compareUnrelatedAndDownload() throws Exception {
        Path seed = directory.resolve("revision-seed");
        String unrelated = runAt(List.of("git", "commit-tree",
                runAt(List.of("git", "rev-parse", defaultCommit + "^{tree}"), Map.of(), seed).strip(), "-m", "Independent root"), gitEnvironment(), seed).strip();
        runAt(List.of("git", "update-ref", "refs/heads/independent", unrelated), Map.of(), seed);
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder().setGitDir(hostedRepository().toFile()).setBare().build();
                var hosted = new org.eclipse.jgit.api.Git(repo)) {
            hosted.fetch().setRemote(seed.toUri().toString()).setRefSpecs(
                    new org.eclipse.jgit.transport.RefSpec("+refs/heads/independent:refs/heads/independent")).call();
        }
        var disconnected = revisionJson(comparisonQuery(unrelated, defaultCommit, "merge-base"));
        require(disconnected.path("graphStatus").asText().equals("UNRELATED") && !disconnected.has("diffBase")
                && !disconnected.has("changedFilesTotal")
                && !disconnected.has("downloadPatch"), "Unrelated histories fabricated a merge base or patch");
        var direct = revisionJson(comparisonQuery(unrelated, defaultCommit, "direct"));
        require(direct.path("diffBase").asText().equals(unrelated) && direct.path("changes").isEmpty(), "Direct tree comparison required ancestry");
        var limited = revisionJson(comparisonQuery(sideCommit, defaultCommit, "direct"));
        require(!limited.has("downloadPatch"), "Incomplete binary or oversized changes were offered as a complete patch");
        var clean = revisionJson(comparisonQuery(sideCommit, defaultCommit, "merge-base"));
        String patch = clean.path("downloadPatch").asText();
        require(patch.contains("diff --git a/README.md b/README.md"), "Clean change has no Git patch headers");
        Path download = directory.resolve("comparison.diff");
        Files.writeString(download, patch);
        runAt(List.of("git", "apply", "--reverse", "--check", download.toString()), Map.of(), seed);
    }

    @Then("recent divergences in a deep history, ambiguous ancestry and graph limits have distinct outcomes")
    public void compareGraphBoundaries() throws Exception {
        org.eclipse.jgit.lib.ObjectId left, right, far, recentBase, recentHead;
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder().setGitDir(hostedRepository().toFile()).setBare().build();
                var walk = new org.eclipse.jgit.revwalk.RevWalk(repo); var inserter = repo.newObjectInserter()) {
            var first = walk.parseCommit(org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit));
            var second = walk.parseCommit(org.eclipse.jgit.lib.ObjectId.fromString(sideCommit));
            var tree = first.getTree();
            left = insertComparisonCommit(inserter, tree, first, second);
            right = insertComparisonCommit(inserter, tree, second, first);
            far = first;
            for (int i = 0; i < 2050; i++) far = insertComparisonCommit(inserter, tree, far);
            recentBase = insertComparisonCommit(inserter, first.getTree(), far);
            recentHead = insertComparisonCommit(inserter, second.getTree(), far);
            inserter.flush();
        }
        var recent = revisionJson(comparisonQuery(recentBase.name(), recentHead.name(), "merge-base"));
        require(recent.path("mergeBase").asText().equals(far.name()) && recent.path("ahead").asInt(-1) == 1
                && recent.path("behind").asInt(-1) == 1 && !recent.path("changes").isEmpty(),
                "A one-commit divergence on each side was obscured by older shared history");
        var ambiguous = revisionJson(comparisonQuery(left.name(), right.name(), "merge-base"));
        require(ambiguous.path("graphStatus").asText().equals("MULTIPLE_BASES") && !ambiguous.has("mergeBase")
                && !ambiguous.has("diffBase") && ambiguous.path("ahead").asInt(-1) == 1
                && ambiguous.path("behind").asInt(-1) == 1, "Criss-cross comparison invented a unique best base");
        var limited = revisionJson(comparisonQuery(defaultCommit, far.name(), "merge-base"));
        require(limited.path("graphStatus").asText().equals("LIMIT_EXCEEDED") && !limited.has("ahead")
                && !limited.has("behind") && !limited.has("diffBase") && !limited.has("downloadPatch"),
                "Incomplete graph advertised exact ancestry or a complete patch");
        var direct = revisionJson(comparisonQuery(defaultCommit, far.name(), "direct"));
        require(direct.path("graphStatus").asText().equals("LIMIT_EXCEEDED") && direct.path("diffBase").asText().equals(defaultCommit)
                && direct.path("changes").isEmpty(), "Direct tree diff was lost at the ancestry limit");
        var marked = revisionJson(comparisonQuery(defaultCommit, far.name(), "direct") + "&patchEquivalence=mark");
        require(marked.path("patchEquivalence").path("status").asText().equals("LIMIT_EXCEEDED")
                        && marked.path("patchEquivalence").path("commits").isEmpty()
                        && marked.path("diffBase").equals(direct.path("diffBase")) && marked.path("changes").equals(direct.path("changes")),
                "The graph limit published partial marks or lost the direct comparison");
        assertRevisionFailure(comparisonQuery(defaultCommit, far.name(), "direct") + "&commitPage=2", 404);
        var window = revisionJson(comparisonQuery(rootCommit, defaultCommit, "direct"));
        require(window.path("ahead").asInt(-1) > 32 && window.path("commitsTruncated").asBoolean()
                && window.path("commits").size() == 32, "Commit list did not retain its exact count and bounded window");
    }

    private static org.eclipse.jgit.lib.ObjectId insertComparisonCommit(org.eclipse.jgit.lib.ObjectInserter inserter,
            org.eclipse.jgit.lib.ObjectId tree, org.eclipse.jgit.lib.ObjectId... parents) throws java.io.IOException {
        var builder = new org.eclipse.jgit.lib.CommitBuilder();
        var author = new org.eclipse.jgit.lib.PersonIdent("Comparison fixture", "compare@example.test");
        builder.setAuthor(author);
        builder.setCommitter(author);
        builder.setTreeId(tree);
        builder.setParentIds(parents);
        builder.setMessage("Graph comparison fixture");
        return inserter.insert(builder);
    }

    @Then("the browser compares a branch, tag and exact commit, restores the method and downloads an applicable patch")
    public void compareInBrowser() throws Exception {
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits");
        browser.waitForText(MERGE_TITLE);
        browser.waitForText("Compare revisions");
        browser.physicalClick("document.querySelector('[data-open-compare]')", "Compare revisions");
        browser.waitForExpression("document.querySelector('#compare-refs option[value=\"refs/heads/main\"]') != null", "Compare ref choices");
        browser.evaluate("document.querySelector('#compare-base').value='refs/heads/main'; document.querySelector('#compare-head').value='" + defaultCommit + "'; document.querySelector('#compare-method').value='direct'");
        browser.physicalClick("document.querySelector('#compare-submit')", "Compare selected revisions");
        browser.waitForText("-approved change");
        require(String.valueOf(browser.evaluate("location.hash")).endsWith("/" + inspectedMerge + "/" + defaultCommit + "/direct"),
                "Comparison did not pin the branch at its displayed tip");
        browser.reload();
        browser.waitForText("-approved change");
        browser.evaluate("document.querySelector('#compare-method').value='merge-base'");
        browser.physicalClick("document.querySelector('#compare-submit')", "Change comparison method");
        browser.waitForText("No changed files");
        browser.evaluate("history.back()");
        browser.waitForText("-approved change");
        browser.evaluate("document.querySelector('#compare-base').value='refs/tags/selected-annotated'; document.querySelector('#compare-method').value='merge-base'");
        browser.physicalClick("document.querySelector('#compare-submit')", "Compare an annotated tag");
        browser.waitForText("+# Current default");
        browser.waitForText("Download diff");
        require(String.valueOf(browser.evaluate("location.hash")).endsWith("/" + selectedCommit + "/" + defaultCommit + "/merge-base"),
                "Tag choice did not preserve its peeled commit identity");
        Path downloads = Files.createDirectory(directory.resolve("comparison-downloads"));
        browser.allowDownloads(downloads);
        browser.physicalClick("Array.from(document.querySelectorAll('button')).find(b=>b.textContent==='Download diff')", "Download Git diff");
        Path file = downloads.resolve(selectedCommit.substring(0, 12) + "-" + defaultCommit.substring(0, 12) + ".diff");
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!Files.isRegularFile(file) && System.nanoTime() < deadline) Thread.sleep(25);
        require(Files.isRegularFile(file), "Browser did not download the selected patch");
        runAt(List.of("git", "apply", "--reverse", "--check", file.toString()), Map.of(), directory.resolve("revision-seed"));
        browser.setViewport(1440, 900, false);
        browser.evaluate("scrollTo(0,0)");
        require(Boolean.TRUE.equals(browser.evaluate("""
                Array.from(document.querySelectorAll('.repository-tab')).every(tab => tab.matches('a[href]') && !tab.textContent.includes('Unavailable'))
                && !document.querySelector('.repository-current-ref')
                """)), "Comparison showed a single current ref or marked live sibling destinations unavailable");
        browser.screenshot(Path.of("/tmp/magrathea-compare-desktop.png"));
        browser.setViewport(390, 844, true);
        browser.waitForText("Download diff");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Mobile comparison overflows the viewport");
        browser.screenshot(Path.of("/tmp/magrathea-compare-mobile.png"));
    }

    @Then("comparing invalid or foreign objects and revoking repository access conceals the result")
    public void comparisonAdmission() throws Exception {
        checkingComparison = true;
        assertRevisionFailure(comparisonQuery(selectedBlob, defaultCommit, "direct"), 404);
        assertRevisionFailure(comparisonQuery(defaultCommit, annotatedTag, "merge-base"), 404);
        assertRevisionFailure(comparisonQuery("HEAD", defaultCommit, "direct"), 404);
        assertRevisionFailure(comparisonQuery(defaultCommit, sideCommit, "unknown"), 400);
        assertRevisionFailure(comparisonQuery(defaultCommit, sideCommit, "direct") + "&base=" + defaultCommit, 400);
        denySelectedRevision();
        assertRevisionFailure(comparisonQuery(sideCommit, defaultCommit, "direct"), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.commit-patch')")), "Revocation retained comparison data");
    }

    private PatchObjectRecoveryJourney patchObjectRecovery;

    @When("a native Git merge has distinct small changes against its two parents")
    public void seedPatchObjectRecovery() throws Exception {
        patchObjectRecovery = new PatchObjectRecoveryJourney(this, browser, directory.resolve("revision-seed"),
                hostedRepository(), origin, repositoryId, defaultCommit);
        patchObjectRecovery.seed();
    }

    @Then("a missing diff blob prevents the selected comparison and retry recovers the pinned pair")
    public void recoverComparisonObject() throws Exception { patchObjectRecovery.recoverComparison(); }

    @Then("the selected merge parent and its patch require the same blob while independent diffs remain readable")
    public void recoverParentDiffObject() throws Exception { patchObjectRecovery.recoverParentDiff(); }

    @Then("a missing traversed commit or tree is distinguished from an unknown or invalid selection")
    public void verifyMissingComparisonInputs() throws Exception { patchObjectRecovery.checkGraphAndSelection(); }

    @Then("the native attributed diff identifies an unavailable required blob")
    public void checkAttributedComparisonObject() throws Exception { patchObjectRecovery.checkAttributedComparison(); }

    @Then("a fresh repository read denial conceals the unavailable comparison inputs")
    public void denyPatchObjectRecovery() throws Exception { patchObjectRecovery.checkDenied(); }

    @Then("retry recovers the exact comparison pair and method and restores keyboard focus")
    public void recoverComparisonRead() throws Exception {
        var recovery = comparisonRecovery();
        String failed = failComparisonRead(recovery);
        var observations = recovery.recover(failed, "document.querySelector('.compare-section .comparison-result')");
        browser.waitForText("+# Current default");
        browser.waitForText("Download diff");
        require(observations.requests().stream().allMatch(request -> request.pathAndQuery().contains("/compare?")),
                "Comparison retry read other repository resources");
        checkPinnedComparison();
    }

    @Then("the same comparison retry after permission revocation shows no diffs or ref suggestions")
    public void denyComparisonRetry() throws Exception {
        var recovery = comparisonRecovery();
        String destination = selectDirectComparison();
        browser.evaluate("""
                const compareFetch = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await compareFetch(...args);
                    const url = new URL(response.url);
                    if (response.ok && url.pathname.endsWith('/compare') && url.searchParams.get('method') === 'direct') {
                        return new Response(JSON.stringify({ type: 'urn:magrathea-git:problem:storage-unavailable', status: 503 }),
                            { status: 503, headers: { 'Content-Type': 'application/problem+json' } });
                    }
                    return response;
                };
                """);
        browser.evaluate("location.hash='" + URI.create(destination).getRawFragment() + "'");
        browser.waitForExpression("location.href==='" + destination + "' && !!document.querySelector('[data-patch-read-retry] button')"
                + " && !!document.querySelector('#compare-refs option')", "Transient comparison with authorized ref suggestions");
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('#compare-refs option')")),
                "Denied comparison disclosed cached ref suggestions");
        checkPinnedComparison();
    }

    @Then("an unexpected comparison error displays its logged reference and retries the selected pair and method")
    public void recoverInternalComparison() throws Exception {
        browser.setViewport(390, 844, true);
        var recovery = comparisonRecovery();
        String request = failInternalComparison(recovery);
        var observed = recovery.recover(request, "document.querySelector('.compare-section .comparison-result')");
        browser.waitForText("+# Current default");
        browser.waitForText("Download diff");
        require(observed.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "Comparison retry must only repeat the selected request");
        checkPinnedComparison();
        recovery.requireClearedPatchReference();
    }

    @Then("revoking the repository grant before the comparison retry removes its reference and ref suggestions")
    public void denyInternalComparison() throws Exception {
        var recovery = comparisonRecovery();
        failInternalComparison(recovery);
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('#compare-refs option')")),
                "The failure must leave the previously read authorized ref suggestions visible before revocation");
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('#compare-refs option')")),
                "A denied retry must remove the cached suggestions");
        checkPinnedComparison();
        recovery.requireClearedPatchReference();
    }

    private String failInternalComparison(RepositoryReadRecovery recovery) throws Exception {
        String destination = selectDirectComparison();
        String request = "/api/repositories/" + repositoryId + comparisonQuery(selectedCommit, defaultCommit, "direct");
        recovery.failInternalPatch(destination, this::submitPinnedComparison, request, data.resolve("namespace-catalog.sqlite"));
        checkPinnedComparison();
        return request;
    }

    private RepositoryReadRecovery comparisonRecovery() {
        return new RepositoryReadRecovery(browser, hostedRepository(), ".compare-section", "/compare",
                ".comparison-result, .commit-patch", "[data-patch-read-retry]");
    }

    private String failComparisonRead(RepositoryReadRecovery recovery) throws Exception {
        String failed = recovery.failRead(selectDirectComparison(), this::submitPinnedComparison);
        require(failed.contains("base=" + selectedCommit) && failed.contains("head=" + defaultCommit)
                && failed.contains("method=direct"), "Failed comparison lost its pinned Git selection");
        checkPinnedComparison();
        return failed;
    }

    private String selectDirectComparison() {
        String pair = origin + "/#/repositories/" + repositoryId + "/compare/" + selectedCommit + "/" + defaultCommit;
        browser.navigate(pair + "/merge-base");
        browser.waitForExpression("location.href==='" + pair + "/merge-base'"
                + " && document.querySelector('#compare-method')?.value==='merge-base'"
                + " && !!document.querySelector('.comparison-result')", "Initial pinned three-dot comparison");
        browser.evaluate("document.querySelector('#compare-method').value='direct'");
        return pair + "/direct";
    }

    private void submitPinnedComparison() {
        browser.physicalClick("document.querySelector('#compare-submit')", "Compare the pinned commit pair directly");
    }

    private void checkPinnedComparison() {
        require(selectedCommit.equals(browser.evaluate("document.querySelector('#compare-base')?.value"))
                && defaultCommit.equals(browser.evaluate("document.querySelector('#compare-head')?.value"))
                && "direct".equals(browser.evaluate("document.querySelector('#compare-method')?.value")),
                "Comparison form lost its pinned pair or method");
    }

    @Then("retry recovers the diff for the selected merge parent and restores keyboard focus")
    public void recoverCommitRead() throws Exception {
        var recovery = commitRecovery();
        String failed = failCommitRead(recovery);
        recovery.recover(failed, "document.querySelector('.commit-inspection')");
        browser.waitForText("-# Selected revision");
        require(sideCommit.equals(browser.evaluate("document.querySelector('[data-diff-parent][aria-current=true]')?.dataset.diffParent")),
                "Retry switched the selected merge parent");
    }

    @Then("the same commit retry after permission revocation shows no patch or parent choices")
    public void denyCommitRead() throws Exception {
        var recovery = commitRecovery();
        failCommitRead(recovery);
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        checkPatchSelection();
    }

    @Then("an unexpected commit error displays its logged reference and retries the selected merge parent")
    public void recoverInternalCommit() throws Exception {
        browser.setViewport(1440, 900, false);
        var recovery = commitRecovery();
        String request = failInternalCommit(recovery);
        var observed = recovery.recover(request, "document.querySelector('.commit-inspection')");
        browser.waitForText("-# Selected revision");
        require(sideCommit.equals(browser.evaluate("document.querySelector('[data-diff-parent][aria-current=true]')?.dataset.diffParent"))
                && observed.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "Commit retry must only read the original merge parent");
        recovery.requireClearedPatchReference();
    }

    @Then("revoking the repository grant before the commit retry removes its reference and patch")
    public void denyInternalCommit() throws Exception {
        var recovery = commitRecovery();
        failInternalCommit(recovery);
        removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        checkPatchSelection();
        recovery.requireClearedPatchReference();
    }

    private String failInternalCommit(RepositoryReadRecovery recovery) throws Exception {
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits/" + inspectedMerge);
        browser.waitForText("+approved change");
        String parent = "document.querySelector('[data-diff-parent=\"" + sideCommit + "\"]')";
        String destination = (String) browser.evaluate(parent + ".href");
        String request = "/api/repositories/" + repositoryId + "/commit?commitId=" + inspectedMerge + "&parentId=" + sideCommit;
        recovery.failInternalPatch(destination, () -> browser.keyboardActivate(parent, "Select the other merge parent"),
                request, data.resolve("namespace-catalog.sqlite"));
        checkPatchSelection();
        return request;
    }

    private RepositoryReadRecovery commitRecovery() {
        return new RepositoryReadRecovery(browser, hostedRepository(), ".repository-section--commits", "/commit",
                ".commit-inspection, .commit-patch, [data-diff-parent]", "[data-patch-read-retry]");
    }

    private String failCommitRead(RepositoryReadRecovery recovery) throws Exception {
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/commits/" + inspectedMerge);
        browser.waitForText("+approved change");
        String parent = "document.querySelector('[data-diff-parent=\"" + sideCommit + "\"]')";
        String failed = recovery.failNextWindow(parent);
        require(failed.contains("commitId=" + inspectedMerge) && failed.contains("parentId=" + sideCommit),
                "Failed commit read lost its selected merge parent");
        checkPatchSelection();
        return failed;
    }

    private void checkPatchSelection() {
        Object selection = browser.evaluate("document.querySelector('[data-patch-selection]')?.textContent");
        require(selection instanceof String text && text.contains(inspectedMerge.substring(0, 12))
                && text.contains(sideCommit.substring(0, 12)), "Failed commit view did not identify the selected commit and parent");
    }

    private CommitSearchAcceptanceJourney commitSearch;

    @When("the captured Git history adds, removes and preserves occurrences of literal text")
    public void seedChangedTextSearch() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedChangedText();
    }

    @Then("changed text search agrees with native Git across windows, paths and merge traversal")
    public void checkChangedTextSearch() throws Exception { commitSearch.checkChangedText(); }

    @Then("the browser applies changed text and restores its continuation after the branch moves")
    public void restoreChangedTextSearch() throws Exception { commitSearch.restoreChangedText(); }

    @Then("invalid changed text, exchanged continuations and revoked READ disclose no matching commits")
    public void rejectChangedTextSearch() throws Exception { commitSearch.rejectChangedTextQueries(); }

    @Then("pattern search matches Git's added and removed lines across pages, paths and merge traversal")
    public void checkPatchPatternSearch() throws Exception { commitSearch.checkPatchPattern(); }

    @Then("the mobile browser corrects an invalid Git pattern and restores its captured continuation after the branch moves")
    public void restorePatchPatternSearch() throws Exception { commitSearch.restorePatchPattern(); }

    @Then("invalid patterns, conflicting filters, exchanged cursors and revoked READ disclose no commits")
    public void rejectPatchPatternSearch() throws Exception { commitSearch.rejectPatchPatternQueries(); }

    @When("the captured history changes a shared binary blob and records an absent submodule target")
    public void seedChangedObjectSearch() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedObjectSearch();
    }

    @Then("exact object search agrees with native Git across paths, pages, merges and object types")
    public void checkChangedObjectSearch() throws Exception { commitSearch.checkObjectSearch(); }

    @Then("the browser opens the recorded submodule history and restores a paged object search after the branch moves")
    public void restoreChangedObjectSearch() throws Exception { commitSearch.restoreObjectSearch(); }

    @Then("invalid object IDs, conflicting filters, exchanged cursors and revoked READ disclose no commits")
    public void rejectChangedObjectSearch() throws Exception { commitSearch.rejectObjectSearchQueries(); }

    private FileBlobHistoryJourney fileBlobHistory;

    @When("Git records a binary file and a large text file under new names at a captured commit")
    public void seedFileBlobHistory() throws Exception {
        fileBlobHistory = new FileBlobHistoryJourney(this, browser, directory.resolve("file-blob-history"),
                hostedRepository(), origin, repositoryId);
        fileBlobHistory.publish();
    }

    @Then("both file responses identify the exact blob recorded by Git within their preview limits")
    public void checkFileBlobIdentity() throws Exception { fileBlobHistory.verifyFileIdentities(); }

    @Then("the browser opens native object history from binary, large and line-linked file views")
    public void followFileBlobHistory() throws Exception { fileBlobHistory.browse(); }

    @Then("the captured blob history stays available after the branch advances")
    public void restoreFileBlobHistory() throws Exception { fileBlobHistory.advanceAndRestore(); }

    @Then("current read revocation conceals both blob identity and object history")
    public void denyFileBlobHistory() throws Exception { fileBlobHistory.deny(); }

    @When("the captured Git history contains a literal directory, unrelated changes and a merge")
    public void seedCommitSearchPath() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedPathHistory();
    }

    @Then("paged path search agrees with native Git and composes with traversal and message filters")
    public void checkCommitSearchPath() throws Exception { commitSearch.checkNativePathHistory(); }

    @When("a merge keeps the path from its first parent and discards multiple pages of side changes")
    public void seedCommitFullPathHistory() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedFullPathHistory();
    }

    @Then("full path history pages agree with native Git across traversal and commit range options")
    public void checkCommitFullPathHistory() throws Exception { commitSearch.verifyFullPathHistory(); }

    @Then("the browser restores the pinned full path history and resets its mode when the path is cleared")
    public void browseCommitFullPathHistory() throws Exception { commitSearch.browseFullPathHistory(); }

    @Then("invalid history modes, unavailable side ancestry and revoked READ never disclose the selected window")
    public void admitCommitFullPathHistory() throws Exception { commitSearch.verifyFullPathHistoryAdmission(); }

    @When("a captured history has multiple pages of merge and non-merge commits")
    public void seedCommitTypeSearch() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedCommitTypeHistory();
    }

    @Then("both commit type filters page through the same results as native Git with path and traversal selections")
    public void checkCommitTypeSearch() throws Exception { commitSearch.verifyCommitTypeSearch(); }

    @Then("the browser restores a merge-only continuation after the branch advances and can select non-merge commits")
    public void restoreCommitTypeSearch() throws Exception { commitSearch.browseCommitTypeSearch(); }

    @Then("mismatched commit type cursors and revoked READ disclose no history")
    public void checkCommitTypeSearchAdmission() throws Exception { commitSearch.verifyCommitTypeAccess(); }

    @When("a captured history has an exact baseline on a divergent branch")
    public void seedCommitSearchRange() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedCommitRange();
    }

    @Then("the complete range pages agree with native Git with traversal, type and literal path filters")
    public void checkCommitSearchRange() throws Exception { commitSearch.verifyCommitRange(); }

    @Then("the browser restores the same range page after both branch tips advance")
    public void restoreCommitSearchRange() throws Exception { commitSearch.browseCommitRange(); }

    @Then("invalid endpoints, exchanged range cursors and revoked READ disclose no history")
    public void checkCommitSearchRangeAdmission() throws Exception { commitSearch.verifyCommitRangeAccess(); }

    @When("a captured range includes descendants of the excluded commit and merged side ancestry")
    public void seedCommitSearchAncestry() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedAncestryRange();
    }

    @Then("the ancestry pages agree with native Git for the pinned range and selected history filters")
    public void checkCommitSearchAncestry() throws Exception { commitSearch.verifyAncestryRange(); }

    @Then("the browser restores the ancestry continuation after both branches advance")
    public void restoreCommitSearchAncestry() throws Exception { commitSearch.browseAncestryRange(); }

    @Then("invalid ancestry selections, exchanged cursors and revoked READ disclose no history")
    public void checkCommitSearchAncestryAdmission() throws Exception { commitSearch.verifyAncestryRangeAccess(); }

    @Then("directory History opens the literal search and restores its window after the branch advances")
    public void restoreCommitSearchPath() throws Exception { commitSearch.restorePathHistory(); }

    @Then("invalid paths, exchanged continuations and revoked READ disclose no path history")
    public void rejectCommitSearchPath() throws Exception { commitSearch.rejectPathQueries(); }

    @When("a searchable merge history contains multiple authors, literal message text and dated commits")
    public void seedCommitSearch() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seed();
    }

    @When("a captured changed-text history has individually stored Git objects and an available later branch tip")
    public void seedCommitSearchObjectFaults() throws Exception {
        commitSearch = new CommitSearchAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        commitSearch.seedObjectFaults();
    }

    @Then("a missing merge parent stops the all-parent search and branch feed while first-parent metadata remains readable")
    public void checkRequiredSearchParent() throws Exception { commitSearch.checkRequiredParent(); }

    @Then("a missing historical tree stops native path search while metadata remains readable")
    public void checkRequiredSearchTree() throws Exception { commitSearch.checkRequiredSearchTree(); }

    @Then("a missing source blob stops the changed-text continuation and the exact browser retry succeeds after the branch advances")
    public void recoverRequiredSearchBlob() throws Exception { commitSearch.recoverRequiredSearchBlob(); }

    @Then("a current read denial conceals required history faults while an unknown selection remains absent")
    public void checkHistoryFaultAdmission() throws Exception { commitSearch.checkHistoryFaultAdmission(); }

    @Then("every page of filtered commits agrees with Git after the selected branch advances")
    public void checkCommitSearch() throws Exception { commitSearch.checkPages(); }

    @Then("the first-parent pages agree with native Git before and after a branch update")
    public void checkFirstParentSearch() throws Exception { commitSearch.checkFirstParentPages(); }

    @Then("first-parent and all-parent continuations cannot be exchanged")
    public void rejectExchangedTraversalCursors() throws Exception { commitSearch.checkTraversalCursors(); }

    @Then("the browser keeps first-parent traversal in the filtered search and restored continuation")
    public void restoreFirstParentSearch() throws Exception { commitSearch.restoreFirstParentSearch(); }

    @Then("revoking read access conceals the first-parent continuation")
    public void denyFirstParentSearch() throws Exception {
        removeCurrentRepositoryReadGrant();
        commitSearch.checkFirstParentRevocation();
    }

    @Then("a sparse search distinguishes further traversal, exhaustion and a hard storage work limit")
    public void checkSearchLimits() throws Exception { commitSearch.checkLimits(); }

    @Then("the browser filters the selected history, reloads its continuation and reopens a matching commit")
    public void checkSearchBrowser() throws Exception { commitSearch.checkBrowser(); }

    @Then("keyboard retry recovers the failed commit window with the same filters and cursor after the branch advances")
    public void retryCommitSearch() throws Exception { commitSearch.retryWindow(); }

    @Then("a delayed commit search retry cannot replace results for new filters")
    public void supersedeCommitSearchRetry() throws Exception { commitSearch.supersedeRetry(); }

    @Then("a denied commit search retry retains filters and displays no history")
    public void denyCommitSearchRetry() throws Exception {
        commitSearch.prepareDeniedRetry();
        removeCurrentRepositoryReadGrant();
        commitSearch.checkDeniedRetry();
    }

    @Then("an unexpected commit search error shows its logged reference and retries the captured filters and cursor after the branch moves")
    public void recoverInternalCommitSearch() throws Exception { commitSearch.recoverUnexpectedContinuation(data.resolve("namespace-catalog.sqlite")); }

    @Then("a denied commit search retry clears the reference and results while keeping the filters")
    public void denyInternalCommitSearch() throws Exception { commitSearch.denyUnexpectedRetry(data.resolve("namespace-catalog.sqlite")); }

    @Then("invalid queries, exchanged cursors, foreign objects and revoked access disclose no history")
    public void checkSearchPermissions() throws Exception {
        commitSearch.checkInvalid(selectedBlob);
        denySelectedRevision();
        commitSearch.checkRevocation();
    }

    @Then("the selected local branch feed survives the arrival of commit history and its XML points to the published commits")
    public void checkBranchFeed() throws Exception { commitSearch.checkFeed(); }

    @Then("polling the same feed after a ref advance yields the new head and preserves stable item identities")
    public void checkFeedMovement() throws Exception { commitSearch.checkFeedMovement(); }

    @Then("denied, invalid and foreign branch feed reads publish no cached items")
    public void checkFeedAdmission() throws Exception {
        commitSearch.checkFeedInputs();
        denySelectedRevision();
        commitSearch.checkRevokedFeed();
    }

    private FileBlameAcceptanceJourney fileBlame;

    @When("two branches contribute lines to a renamed file with a pinned ignore-revisions list")
    public void seedBlame() throws Exception {
        fileBlame = new FileBlameAcceptanceJourney(this, browser, origin, repositoryId, directory.resolve("revision-seed"),
                hostedRepository(), gitEnvironment());
        fileBlame.seed();
    }

    @When("a pinned blame fixture has individually stored Git objects")
    public void seedBlameObjectFaults() throws Exception {
        fileBlame = new FileBlameAcceptanceJourney(this, browser, origin, repositoryId, directory.resolve("revision-seed"),
                hostedRepository(), gitEnvironment());
        fileBlame.seedLoose();
    }

    @When("a parent commit becomes unavailable and native Git produces partial blame")
    public void loseBlameParent() throws Exception { fileBlame.loseBlameParent(); }

    @Then("the partial attribution is withheld and keyboard retry recovers the same Git line window after the branch moves")
    public void recoverBlameObjectWindow() throws Exception { fileBlame.recoverFaultWindow(); }

    @Then("a missing source blob, historical object or configured ignore blob reports a safe failure only where required")
    public void checkMissingBlameBlobs() throws Exception { fileBlame.checkMissingBlameBlobs(); }

    @Then("a fresh denial conceals object availability for the captured blame")
    public void denyBlameObjectFailure() throws Exception { fileBlame.denyObjectFailure(); }

    @Then("each blame line agrees with native Git for both configured and ordinary attribution")
    public void checkBlame() throws Exception { fileBlame.verifyAttribution(); }

    @Then("attribution distinguishes empty, binary, oversized and invalid ignore configuration states")
    public void checkBlameLimits() throws Exception { fileBlame.verifyLimits(); }

    @Then("the browser restores blame pages, attribution mode and the file before a selected change")
    public void checkBlameBrowser() throws Exception { fileBlame.browserJourney(); }

    @Then("following a blame line opens its original commit, path and selected source line")
    public void openOriginalSourceLine() throws Exception { fileBlame.checkSourcePermalink(); }

    @Then("keyboard retry restores the same blame lines and attribution mode after an outage")
    public void recoverBlameWindow() throws Exception { fileBlame.retryWindow(); }

    @Then("retrying blame after revocation shows no lines or attribution links")
    public void denyBlameRetry() throws Exception {
        fileBlame.failSelectedWindow();
        removeCurrentRepositoryReadGrant();
        fileBlame.checkDeniedRetry();
    }

    @Then("an unexpected attribution error shows its logged reference and retries the exact line window and mode")
    public void recoverInternalBlame() throws Exception { fileBlame.retryUnexpectedWindow(data.resolve("namespace-catalog.sqlite")); }

    @Then("a denied blame retry clears the reference and attribution links")
    public void denyInternalBlame() throws Exception { fileBlame.denyUnexpectedRetry(data.resolve("namespace-catalog.sqlite")); }

    @Then("exact blame rejects invalid selections, foreign objects and current permission revocation")
    public void checkBlameAdmission() throws Exception {
        fileBlame.checkInvalid(selectedBlob);
        denySelectedRevision();
        fileBlame.checkRevoked();
    }

    private FileHistoryAcceptanceJourney fileHistory;

    @When("a side branch edits and renames a tracked file and merges into the selected history")
    public void seedFileHistory() throws Exception {
        fileHistory = new FileHistoryAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        fileHistory.seed();
    }

    @When("Git records a file rename, first-parent edits and a merge that changes the file")
    public void seedFirstParentFileHistory() throws Exception {
        fileHistory = new FileHistoryAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        fileHistory.seedFirstParent();
    }

    @Then("first-parent file history matches Git across bounded pages and excludes side commits")
    public void compareFirstParentFileHistory() throws Exception { fileHistory.verifyFirstParent(); }

    @Then("first-parent history remains readable when an unselected merge parent is unavailable")
    public void ignoreMissingSideHistory() throws Exception { fileHistory.verifyFirstParentWithMissingSide(); }

    @Then("a dated first-parent page recovers and restores its historical path after the branch advances")
    public void recoverFirstParentFileHistory() throws Exception { fileHistory.recoverFirstParent(); }

    @Then("changing the traversal starts its own window and Back restores the captured page")
    public void restoreFirstParentFileHistory() { fileHistory.restoreTraversalWindow(); }

    @Then("mismatched traversal cursors and revoked permission disclose no file changes")
    public void denyFirstParentFileHistory() throws Exception { fileHistory.denyFirstParent(); }

    @When("a captured rename history has individually stored Git objects and an available later branch tip")
    public void seedHistoryObjectFaults() throws Exception {
        fileHistory = new FileHistoryAcceptanceJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository(), gitEnvironment());
        fileHistory.seedObjectFaults();
    }

    @When("a parent needed on the dated file history continuation becomes unavailable")
    public void failDatedHistoryObject() throws Exception { fileHistory.failDatedObjectWindow(); }

    @Then("the exact dated continuation recovers by keyboard after the object returns and the branch advances")
    public void recoverDatedHistoryObject() { fileHistory.recoverDatedObjectWindow(); }

    @Then("Commits also withholds partial history and retries the captured revision")
    public void recoverCommitHistoryObject() throws Exception { fileHistory.recoverCommitHistoryObject(); }

    @Then("a missing rename input reports an unavailable object while unrelated history and unknown selections keep their outcomes")
    public void checkUnavailableHistorySelections() throws Exception { fileHistory.checkHistoryMissingSelection(); }

    @Then("a fresh read denial conceals the state of the unavailable history input")
    public void denyUnavailableHistory() throws Exception { fileHistory.denyHistoryObjectFailure(); }

    @Then("file history reports real path changes across pages and follows the edited rename")
    public void checkFileHistory() throws Exception { fileHistory.checkHistory(); }

    @Then("a resolved merge preserves both path histories and their common change only once")
    public void checkMergedFileHistory() throws Exception { fileHistory.checkResolvedMerge(); }

    @Then("UTC date bounds filter the complete lineage and continuation stays bound to its query")
    public void checkFileHistoryDates() throws Exception { fileHistory.checkFilters(); }

    @Then("a browser opens history from the file, restores a page, and reads the older path at its commit")
    public void checkFileHistoryBrowser() throws Exception { fileHistory.browserJourney(); }

    @Then("keyboard retry restores the same dated file history window after an outage")
    public void recoverFileHistoryWindow() throws Exception { fileHistory.retryWindow(); }

    @Then("retrying file history after revocation retains the date filters and shows no changes")
    public void denyFileHistoryRetry() throws Exception {
        fileHistory.failDatedWindow();
        removeCurrentRepositoryReadGrant();
        fileHistory.checkDeniedRetry();
    }

    @Then("an unexpected history read shows its logged reference and retries the selected date window and cursor")
    public void recoverInternalFileHistory() throws Exception { fileHistory.retryUnexpectedWindow(data.resolve("namespace-catalog.sqlite")); }

    @Then("a denied file history retry clears the reference and changes while keeping the date selection")
    public void denyInternalFileHistory() throws Exception { fileHistory.denyUnexpectedRetry(data.resolve("namespace-catalog.sqlite")); }

    @Then("history identifies a signed commit and stays accessible when a file exceeds the preview limit")
    public void checkUnpreviewableFileHistory() throws Exception { fileHistory.checkSignatureAndLargeFile(); }

    @Then("file history contains invalid selections, work limits, foreign objects and revoked permissions")
    public void checkFileHistoryAdmission() throws Exception {
        fileHistory.checkFailures(selectedBlob);
        denySelectedRevision();
        fileHistory.checkRevoked();
    }

    private RepositoryProfileSourceJourney profileSource;
    private ProjectDocumentHeadingJourney documentHeadings;

    @When("native Git publishes a project document with duplicate headings and fenced examples")
    public void publishDocumentHeadings() throws Exception {
        documentHeadings = new ProjectDocumentHeadingJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("document-headings"));
        documentHeadings.publish();
    }

    @Then("Code exposes exact heading links while preserving the Git document text")
    public void verifyDocumentHeadings() throws Exception { documentHeadings.checkHeadingLinks(); }

    @When("the default moves and the reader opens the second Setup heading by keyboard")
    public void openCapturedDocumentHeading() throws Exception { documentHeadings.advanceAndOpenHeading(); }

    @Then("direct navigation and reload focus the original heading in the captured document")
    public void restoreDocumentHeading() throws Exception { documentHeadings.restoreHeading(); }

    @Then("an unavailable heading target leaves the captured document readable")
    public void checkUnavailableDocumentHeading() throws Exception { documentHeadings.checkUnavailableHeading(); }

    @Then("current repository READ governs the saved heading link")
    public void checkDocumentHeadingAdmission() throws Exception { documentHeadings.denyHeading(); }

    @When("native Git publishes a README that exceeds the file preview limit")
    public void publishOversizedReadme() throws Exception {
        documentHeadings = new ProjectDocumentHeadingJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("oversized-readme"));
        documentHeadings.publishOversizedReadme();
    }

    @Then("a keyboard reader can skip the dense file list to reach About without leaving the captured revision")
    public void skipFilesToAbout() { documentHeadings.skipFilesToAbout(); }

    @Then("About offers Raw for that exact README and commit beside the preview-limit notice")
    public void checkOversizedReadmeRawAction() { documentHeadings.checkRawAction(); }

    @When("the default moves and the reader opens Raw from that notice by keyboard")
    public void openCapturedReadmeAsRaw() throws Exception { documentHeadings.advanceAndOpenRaw(); }

    @Then("Raw and a fresh reload show all original Git text at the captured commit")
    public void checkCapturedReadmeRaw() throws Exception { documentHeadings.checkRawAndReload(); }

    @Then("current repository READ governs the saved project document Raw link")
    public void checkCapturedReadmeRawAdmission() throws Exception { documentHeadings.denySavedRaw(); }

    @When("the default commit contains a README and the previous commit has only a project document")
    public void seedProfileDocuments() throws Exception {
        profileSource = new RepositoryProfileSourceJourney(browser, repositoryId, hostedRepository());
        profileSource.seed(directory.resolve("profile-source"));
    }

    @Then("About identifies the README excerpt and links to its exact Git source")
    public void checkReadmeSource() {
        profileSource.checkReadme();
    }

    @When("the reader selects the revision with only the project document")
    public void selectProjectDocument() {
        profileSource.selectProjectDocument();
    }

    @Then("About identifies the project excerpt and links to its exact Git source")
    public void checkProjectSource() {
        profileSource.checkProject();
    }

    @When("the branch advances and the reader follows the saved excerpt link")
    public void followCapturedSource() throws Exception {
        profileSource.advanceBranchAndOpenLink();
    }

    @Then("the file view and a fresh reload show the complete original document at its captured commit")
    public void checkCapturedSource() {
        profileSource.checkRestoredFile();
    }

    @Then("revoking current repository read access conceals the file and the About excerpt on reload")
    public void checkRevokedProfileSource() throws Exception {
        removeCurrentRepositoryReadGrant();
        profileSource.checkRevoked();
    }

    @When("the reader switches revisions and the selected About source read fails unexpectedly")
    public void failAboutSource() throws Exception {
        profileSource.failProjectRead(data.resolve("namespace-catalog.sqlite"));
    }

    @Then("About shows its logged error reference while the selected file listing remains available")
    public void checkAboutReference() {
        profileSource.checkAboutReference();
    }

    @When("the selected branch advances and the reader retries About")
    public void recoverAboutSource() throws Exception {
        profileSource.recoverAfterBranchMoves();
    }

    @Then("About restores the exact previous excerpt and source link in place")
    public void checkRecoveredAboutSource() {
        profileSource.checkProject();
    }

    @Then("a typed Git outage on an About read can be retried without a log reference")
    public void recoverAboutOutage() throws Exception {
        profileSource.recoverStorageFailure();
    }

    @Then("revoking current repository read access before an About retry conceals its content and clears its actions")
    public void denyAboutRetry() throws Exception {
        profileSource.denyRetry(data.resolve("namespace-catalog.sqlite"), this);
    }

    private RepositoryCreationDateJourney creationDate;
    private java.time.Instant earliestCreation;

    @io.cucumber.java.Before("@REQ-WEB-045")
    public void beginCreationObservation() { earliestCreation = java.time.Instant.now(); }

    private RepositoryCreationDateJourney creationDateJourney() {
        return new RepositoryCreationDateJourney(this, browser, origin, data.resolve("namespace-catalog.sqlite"),
                administrator, subgroupId, repositoryId);
    }

    @Then("the authorized detail and the empty repository's About statistics display its recorded creation instant")
    public void showRepositoryCreationDate() throws Exception {
        creationDate = creationDateJourney();
        creationDate.checkNew(earliestCreation);
    }

    @Then("a hosted Git outage leaves the catalog creation date readable")
    public void readCreationDateDuringGitOutage() throws Exception { creationDate.checkGitOutage(hostedRepository()); }

    @When("the same online repository creation is replayed and the installation restarts")
    public void replayDatedCreation() throws Exception {
        creationDate.replay();
        context.close();
        context = application().run();
    }

    @Then("the creation instant agrees with the original catalog row on a fresh mobile page")
    public void verifyRestartedCreationDate() throws Exception { creationDate.checkRestart(); }

    @Then("revoking repository read conceals its creation date and removes it from the browser")
    public void concealCreationDate() throws Exception {
        removeCurrentRepositoryReadGrant();
        creationDate.checkDenied();
    }

    @Given("a populated development catalog from before repository creation dates")
    public void previousCreationDateCatalog() throws Exception {
        openInstallation();
        openBrowser();
        createCatalog();
        creationDate = creationDateJourney();
        context.close();
        context = null;
        creationDate.preparePreviousSchema();
    }

    @Given("a conflicting local trigger makes the date migration roll back before a retry")
    public void verifyCreationDateMigrationRollback() throws Exception { creationDate.checkMigrationRollback(); }

    @When("two catalog adapters open the earlier schema before the installation serves its repository page")
    public void openEarlierCatalog() {
        creationDate.openConcurrentAdapters();
        context = application().run();
        creationDate.reloadPage();
    }

    @Then("the original repository and its legacy-only sibling have no recorded creation instant")
    public void verifyUnknownCreationDates() throws Exception { creationDate.checkEarlierRows(); }

    @Then("About discloses that the original creation date is unavailable")
    public void discloseUnknownCreationDate() { creationDate.checkUnknownBrowser(); }

    @Then("a repository created after that upgrade receives a date that survives another restart")
    public void createInUpgradedCatalog() throws Exception {
        creationDate.createAfterUpgrade();
        context.close();
        context = application().run();
        creationDate.checkUpgradedRestart();
    }

    @Then("first access to Code Review on the new installation returns the current permission outcome")
    public void freshReviewRead() throws Exception {
        var response = get("/api/repositories/" + repositoryId + "/pull-requests");
        require(response.statusCode() == 403 && response.body().contains("urn:magrathea-git:problem:forbidden"),
                "Expected a current Code Review denial on fresh storage, got HTTP " + response.statusCode());
    }

    private OpeningReviewJourney opening;
    private PullRequestClosingJourney closing;

    @Then("the review opener can cancel the advertised close confirmation by keyboard")
    public void cancelClosingReview() throws Exception {
        closing = new PullRequestClosingJourney(this, browser, origin, data.resolve("pull-requests.sqlite"),
                hostedRepository(), repositoryId, opening.reviewId(), administrator.toString());
        closing.cancel();
    }

    @Then("a foreign origin or a revoked catalog, view or close grant prevents the advertised action from changing the review")
    public void denyClosingReview() throws Exception { closing.deny(); }

    @When("the opener confirms with current grants and the first response is lost")
    public void closeWithLostResponse() throws Exception { closing.confirmWithLostResponse(); }

    @Then("retry confirms the same closed review without moving the target branch")
    public void retryClosingReview() throws Exception { closing.retry(); }

    @Then("the closed review survives restart, disappears from Open and appears in Closed")
    public void inspectClosedReviewAfterRestart() throws Exception {
        opening.finishHostedFixture();
        context.close();
        context = application().run();
        closing.verifyRestart();
    }

    private LocalReviewEnablementJourney enablement() {
        return new LocalReviewEnablementJourney(data, repositoryId, administrator);
    }

    @Then("the current repository confirms collection denial and the browser shows its development launcher command")
    public void checkReviewSetupHint() throws Exception {
        var response = get("/api/repositories/" + repositoryId);
        require(response.statusCode() == 200, "The repository detail must be admitted");
        var repository = new ObjectMapper().readTree(response.body());
        require("denied".equals(repository.path("reviewCollectionAccess").asText()),
                "A definitive collection denial must be distinguished from unavailable admission");
        require(!repository.path("_links").has("urn:magrathea-git:rel:pull-requests"),
                "A denied collection must not be advertised");
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/pull-requests");
        browser.waitForText("Pull requests unavailable");
        String command = "bash scripts/dev-web.sh --acknowledge-single-operator --enable-code-review " + repositoryId;
        require(command.equals(browser.evaluate("document.querySelector('[data-review-setup]')?.textContent ?? ''")),
                "Denied development listing lacks its repository-specific setup command");
        freshReviewRead();
    }

    @Then("a running installation refuses local review enablement and the browser still lacks the grant")
    public void refuseLiveGrant() throws Exception {
        var sibling = send("/api/groups/" + subgroupId + "/repositories", "{\"name\":\"other-review-project\"}", null);
        require(sibling.statusCode() == 201, "Could not create a second readable repository");
        enablement().refuseLive();
        freshReviewRead();
    }

    @When("the installation owner enables Code Review for that repository and restarts the web application")
    public void enableLocalReviews() throws Exception {
        freshReviewRead();
        context.close();
        context = null;
        enablement().enableTwice();
        context = application().run();
    }

    @Then("the reloaded browser offers New pull request and only that repository and principal have gained review access")
    public void checkScopedEnablement() throws Exception {
        browser.reload();
        browser.waitForText("New pull request");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-setup]')")),
                "Granted repository retained its setup prompt");
        enablement().requireGrant(true);
    }

    @Then("a normal restart preserves an explicit review revocation")
    public void restartWithoutGrant() throws Exception {
        enablement().revoke();
        context.close();
        context = application().run();
        freshReviewRead();
        enablement().requireGrant(false);
    }

    @Then("unknown, malformed and currently unreadable repository IDs cannot receive a grant")
    public void refuseInvalidGrants() throws Exception {
        removeCurrentRepositoryReadGrant();
        context.close();
        context = null;
        enablement().refuseInvalidRequests();
    }

    @Then("the browser opens a review from two local branches and shows both observed commits")
    public void openRecordedReview() throws Exception {
        opening = new OpeningReviewJourney(this, browser, data.resolve("pull-requests.sqlite"), hostedRepository(),
                repositoryId, administrator.toString(), origin, defaultCommit, selectedCommit, selectedBlob);
        opening.openInBrowser();
    }

    @Then("the vanilla review identifies its absence of a merge policy without consulting Governance Git")
    public void inspectVanillaRequirements() {
        if (!Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-review-requirements]')"))) {
            throw new AssertionError("The PR has no visible summary of its merge policy");
        }
        browser.waitForText("This repository has no merge policy.");
        var reads = context.getBean(works.magrathea.git.code.review.application.PullRequestReadService.class);
        ReviewRequirementsJourney.verifyVanillaBypass(reads, repositoryId, opening.reviewId(), administrator.toString());
    }

    private ReviewRequirementsJourney requirements;

    @Then("a governed review shows the pinned target requirements and outstanding check names before expanding its evidence")
    public void inspectGovernedRequirements() throws Exception {
        requirements = new ReviewRequirementsJourney(browser, origin, data, administrator.toString(), selectedCommit, defaultCommit);
        opening.finishHostedFixture();
        requirements.prepare(repositoryId, hostedRepository());
    }

    @Then("refreshed requirements count only current approvals and successful results for the reviewed source")
    public void inspectCurrentRequirements() throws Exception { requirements.currentResults(); }

    @Then("a missing authority, an undeclared target or revoked review access cannot present satisfied requirements")
    public void inspectRequirementsLimits() throws Exception { requirements.limitations(); }

    @Then("an interrupted evidence continuation clears old summaries and actions and keyboard retry recovers that exact page")
    public void retryEvidenceContinuation() throws Exception { requirements.retryEvidenceContinuation(); }

    @Then("a temporary review store failure offers retry in the collapsed merge requirements summary")
    public void retryCollapsedRequirements() throws Exception { requirements.retryCollapsedRequirements(); }

    @Then("contention after the initial review admission remains a typed temporary outcome")
    public void classifyEvidenceStoreContention() {
        requirements.classifyEvidenceStoreContention(
                context.getBean(works.magrathea.git.code.review.application.PullRequestReadService.class),
                context.getBean(works.magrathea.git.code.review.application.ReadReviewRequirements.GovernedPolicy.class));
    }

    @Then("revoking individual access before evidence retry conceals the review")
    public void denyEvidenceRetry() throws Exception { requirements.denyEvidenceRetry(); }

    @Then("an unexpected continuation error shows its logged reference and retries the same evidence even after closing Review status")
    public void recoverInternalEvidencePage() throws Exception { requirements.recoverInternalContinuation(); }

    @Then("an unexpected summary error shows its logged reference and recovers without expanding Review status")
    public void recoverInternalRequirements() throws Exception { requirements.recoverInternalSummary(); }

    @Then("revoking view before an unexpected evidence retry conceals the review and its reference")
    public void denyInternalEvidenceRetry() throws Exception { requirements.denyInternalRetry(); }

    private DevelopmentSampleJourney sample;

    @Given("an initialized local operator in a fresh stopped development installation")
    public void freshSampleInstallation() throws Exception {
        initialize();
        sample = new DevelopmentSampleJourney(data, origin);
    }

    @Then("sample preparation refuses the active installation lock before creating sample storage")
    public void refuseLiveSample() throws Exception { sample.refuseLive(); }

    @Then("a pre-existing catalog sidecar prevents preparation without changing its target or creating sample storage")
    public void refusePartialSample() throws Exception { sample.refusePartial(); }

    @When("the owner removes that sidecar and prepares the governed review sample for the first time")
    public void prepareGovernedSample() throws Exception {
        Files.delete(data.resolve("namespace-catalog.sqlite-wal"));
        sample.prepare();
    }

    @Then("the same command refuses to replace the installed sample")
    public void protectExistingSample() throws Exception { sample.refuseReplacement(); }

    @Then("the no-login browser discovers the governed sample and its main and contribution branches")
    public void discoverGovernedSample() throws Exception {
        context = application().run();
        browser = ReqWeb003CdpBrowser.launch();
        browser.navigate(origin + "/");
        openEntity("development");
        openEntity("review-sample");
        sample.discover(browser);
    }

    @Then("native Git verifies the protected repository and its contribution commit")
    public void inspectSampleWithGit() throws Exception { sample.verifyNativeGit(); }

    @Then("the ordinary catalog recovery scan finds no pending creation in the prepared installation")
    public void scanPreparedSample() {
        var recovery = context.getBean(PendingOnlineVanillaRepositoryReconciliationPort.class);
        require(recovery.findNextCandidate().blockOptional(TIMEOUT).isEmpty(), "Unexpected pending sample creation");
    }

    @When("the operator opens a sample pull request from the contribution branch into main")
    public void openSamplePullRequest() throws Exception { sample.openReview(browser); }

    @Then("the review shows the protected target with two outstanding approvals and both missing checks")
    public void inspectSampleRequirements() throws Exception { sample.requireEvidence(browser); }

    @Then("after a normal restart the same review, policy binding and hosted commits remain available")
    public void verifyRestartedSample() throws Exception {
        context.close();
        context = application().run();
        browser.reload();
        sample.requireEvidence(browser);
    }

    @When("the development operator approves the sample revision and reloads the review")
    public void approveOwnSampleRevision() { sample.approveAndReload(browser); }

    @Then("the review identifies the operator's current approval and explains the need for a different reviewer")
    public void showDifferentReviewerNeeded() throws Exception { sample.verifyOwnApproval(browser); }

    @Given("the owner has prepared a protected review sample in a fresh development installation")
    public void freshProtectedSample() throws Exception {
        freshSampleInstallation();
        sample.prepare();
    }

    private GovernanceGitIsolationJourney governanceIsolation;

    @Given("the private Governance Git store has no hosted-repository identity or Namespace Catalog entry")
    public void preparePrivateGovernanceAuthority() throws Exception {
        freshProtectedSample();
        prepareSshTransport();
        sample.enrollKey(directory.resolve("client-key.pub"));
        context = application().run();
        governanceIsolation = new GovernanceGitIsolationJourney(this, directory, data, origin, sshPort);
        governanceIsolation.prepare();
    }

    @When("a tenant attempts to discover it through {}")
    public void requestPrivateGovernanceAuthority(String surface) throws Exception {
        governanceIsolation.probe(surface);
    }

    @Then("no Governance Git repository, path, ref, or clone location is disclosed")
    public void verifyPrivateGovernanceConcealment() {
        governanceIsolation.verifyConcealment();
    }

    @Then("the request cannot read or mutate governance authority")
    public void verifyPrivateGovernanceUnchanged() throws Exception {
        governanceIsolation.verifyUnchanged();
    }

    @Then("choosing another required check for the current source requires a new observed outcome")
    public void selectSampleCheck() throws Exception { sample.selectCheck(browser); }

    @Then("the copied worktree command checks out the tested source beside a clone with local changes")
    public void prepareCheckWorktree() throws Exception { sample.prepareCheckWorktree(browser); }

    @When("the installation owner records the selected check result while the service is stopped")
    public void reportSelectedSampleCheck() throws Exception {
        context.close();
        sample.recordSelectedCheck();
        context = application().run();
    }

    @Then("the restarted review shows the reported result and the other outstanding requirements")
    public void verifyRestartedCheck() throws Exception { sample.verifyRecordedCheck(browser); }

    @Then("moving the source rejects the copied result command and updates both commands to the new commit")
    public void rejectMovedSampleSource() throws Exception {
        context.close();
        sample.moveSourceAndReject();
        context = application().run();
        sample.captureMovedCommand(browser);
    }

    @Then("withdrawing review write access removes reporting instructions and rejects the retained command")
    public void withdrawSampleReporting() throws Exception {
        context.close();
        sample.withdrawWriteAccess();
        context = application().run();
        sample.verifyReadOnlyCheck(browser);
    }

    private LocalMergePermissionJourney localMergePermission;

    @Then("the governed review explains how its installation owner can enable merge permission for this repository")
    public void inspectLocalMergeSetup() {
        localMergePermission = new LocalMergePermissionJourney(requirements.mergeAssessment(), repositoryId);
        localMergePermission.requireSetup();
    }

    @Then("the local merge permission command refuses a running installation")
    public void refuseLiveMergeSetup() { localMergePermission.refuseLive(); }

    @When("the stopped installation owner enables merge permission twice for the governed repository")
    public void grantLocalMergePermission() throws Exception {
        context.close();
        localMergePermission.grant();
        context = application().run();
    }

    @Then("the restarted browser shows merge permission while the original approvals and checks remain outstanding")
    public void viewGrantedMergePermission() { localMergePermission.inspectGrant(); }

    @Then("the stopped owner can revoke that permission even after catalog access is lost and an ordinary restart preserves revocation")
    public void revokeLocalMergePermission() throws Exception {
        context.close();
        localMergePermission.revoke();
        context = application().run();
        browser.reload();
        localMergePermission.requireSetup();
    }

    private ReviewMergeAssessmentJourney mergeAssessment;

    @Then("meeting the review requirements still shows the permitted strategy and the operator's missing merge permission")
    public void inspectMergePermission() throws Exception {
        requirements.recordSatisfyingEvidence();
        mergeAssessment = requirements.mergeAssessment();
        mergeAssessment.withoutPermission();
    }

    @Then("an authorized operator sees already included changes and a clean divergent merge for the exact reviewed commits")
    public void inspectCleanMerge() throws Exception { mergeAssessment.clean(); }

    @Then("the preview shows the conflicting paths for the assessed commits and clears them when a Git read exceeds the budget")
    public void inspectMergeObstacles() throws Exception { mergeAssessment.obstacles(); }

    @Then("a large conflict set lists its first paths and discloses the limit")
    public void inspectBoundedMergeConflicts() throws Exception { mergeAssessment.boundedConflicts(); }

    @Then("the operator resolves the assessed commits in a linked Git worktree and the review recognizes the published source")
    public void resolveConflictsInWorktree() throws Exception { mergeAssessment.resolveInWorktree(); }

    @Then("a missing source branch keeps the current permission and strategy visible with an unavailable Git result")
    public void inspectMissingMergeSource() throws Exception { mergeAssessment.missingBranch(); }

    @Then("a pinned profile permitting only squash withholds the merge commit preview")
    public void inspectAlternativeStrategy() throws Exception { mergeAssessment.strategyChange(); }

    @Then("revoking merge permission clears the Git result while revoking view permission removes the assessment")
    public void revokeMergeAssessment() throws Exception { mergeAssessment.revoke(); }

    private WebOpenedMergeJourney webMerge;

    @When("the operator opens a new review through the governed repository's web API and its source advances")
    public void openMergeCandidate() throws Exception {
        webMerge = new WebOpenedMergeJourney(requirements.mergeAssessment());
        webMerge.open();
    }

    @When("an independent Git writer advances the source after the merge commit is prepared")
    public void mergeWithBusySource() throws Exception { webMerge.attemptWithMovingSource(); }

    @Then("publication preserves the competing source and leaves the target, review and audit unchanged")
    public void verifyBusySource() throws Exception { webMerge.verifyRefusal(); }

    @Then("the protected command requires individual access and approvals for the submitted commits before moving the target")
    public void executeWebOpenedMerge() throws Exception { webMerge.execute(); }

    @Then("the web shows a merged review with its original comparison and opening receipt, and storage retains the exact merge audit")
    public void inspectWebOpenedMerge() throws Exception { webMerge.verify(); }

    @When("the submitted commits have the required checks and approvals and the operator has merge permission")
    public void admitWebMerge() throws Exception {
        context.close();
        new LocalMergePermissionJourney(requirements.mergeAssessment(), repositoryId).enable();
        context = application().run();
        webMerge.readyForWebMerge();
    }

    @Then("the review offers a merge confirmation for those commits and cancelling it preserves the open review")
    public void cancelWebMerge() throws Exception { webMerge.cancelConfirmation(); }

    @Then("revoking repository access before confirmation leaves the target and audit untouched")
    public void revokeWebMerge() throws Exception { webMerge.revokeBeforeConfirmation(); }

    @Then("after access is restored the operator can confirm the merge and reload its original comparison")
    public void confirmWebMerge() throws Exception { webMerge.confirmInBrowser(); }

    @Then("replaying the same web submission returns the original receipt only while access remains current")
    public void replayWebMerge() throws Exception { webMerge.replayWebMerge(); }

    @When("the operator confirms the merge and storage temporarily cannot record the published result")
    public void interruptBrowserMerge() throws Exception { webMerge.delayCompletion(); }

    @Then("a close request cannot overtake the pending merge publication")
    public void refuseCloseDuringRecovery() throws Exception { webMerge.refuseClosingPending(); }

    @Then("reopening the review offers the original submission for recovery even after the target advances")
    public void offerRecovery() throws Exception { webMerge.offerRecovery(); }

    @Then("recovering in the browser records the published result once and preserves the later target")
    public void finishRecovery() throws Exception { webMerge.finishRecovery(); }

    @When("repository read permission is revoked after the protected command reserves its publication")
    public void revokeDuringPublication() throws Exception {
        webMerge.probePublication(context.getBean(works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort.PublicationGuard.class), true);
    }

    @Then("the command discards that refused attempt without moving either branch or completing the review")
    public void refusedPublication() throws Exception { webMerge.verifyDiscard(); }

    @Then("after restoring permission competing catalog, review and governance writers are excluded during the Git update")
    public void guardRealPublication() throws Exception {
        webMerge.probePublication(context.getBean(works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort.PublicationGuard.class), false);
    }

    private ReviewEvidenceJourney evidence;

    @Then("the browser shows the current review commits and lets the operator approve that exact revision")
    public void approveObservedRevision() throws Exception {
        evidence = new ReviewEvidenceJourney(browser, origin, repositoryId, opening.reviewId(), defaultCommit, selectedCommit,
                data, hostedRepository(), administrator.toString());
        evidence.approve();
    }

    @Then("the installation owner records a check against its tested commit and the browser shows its outcome")
    public void reportDevelopmentCheck() throws Exception {
        opening.finishHostedFixture();
        context.close();
        evidence.report();
        context = application().run();
        evidence.readCheck();
    }

    @Then("target movement invalidates the approval while source movement also invalidates the check")
    public void invalidateEvidence() throws Exception { evidence.moveBranches(); }

    @Then("the operator compares each changed branch against their own last approved commits using direct Git diffs")
    public void compareSinceApproval() throws Exception { evidence.compareChangesSinceApproval(); }

    @Then("legacy evidence remains unverified across pages and unavailable branches hide the approval action")
    public void reviewEvidencePages() throws Exception { evidence.pagesAndMissingBranch(); }

    @Then("the browser rejects stale approval submissions and a revoked grant hides review evidence")
    public void rejectObsoleteEvidence() throws Exception { evidence.rejections(); }

    private ReviewThreadJourney discussion;

    @Then("a restart upgrades a stored line comment from a database without discussion tables")
    public void upgradeExistingLineComment() throws Exception {
        opening.finishHostedFixture();
        context.close();
        var url = "jdbc:sqlite:" + data.resolve("pull-requests.sqlite");
        try (var db = java.sql.DriverManager.getConnection(url); var query = db.createStatement()) {
            try (var counts = query.executeQuery("SELECT (SELECT count(*) FROM pull_request_line_anchor),(SELECT count(*) FROM review_thread_result)")) {
                require(counts.next() && counts.getInt(1)==1 && counts.getInt(2)==0, "Upgrade fixture requires one untouched line comment");
            }
            query.execute("DROP TABLE review_thread_result");
            query.execute("DROP TABLE review_thread_reply");
            query.execute("DROP TABLE review_thread_progress");
        }
        context = application().run();
        browser.reload();
        browser.waitForText("Files changed");
        browser.keyboardActivate("document.querySelector('[data-review-files] > summary')", "Open upgraded Files changed");
        browser.waitForExpression("!!document.querySelector('[data-inline-comment]')", "Original comment after upgrade");
    }

    @Then("the browser can reply to that specific discussion and retry the uncertain reply exactly once")
    public void replyToDiscussion() throws Exception {
        discussion = new ReviewThreadJourney(browser, origin, repositoryId, opening.reviewId(), data.resolve("pull-requests.sqlite"), administrator.toString());
        discussion.reply();
    }

    @Then("resolving the discussion survives branch movement and restart and the operator can reopen it")
    public void restoreDiscussion() throws Exception {
        discussion.resolve();
        opening.moveBranches();
        context.close();
        context = application().run();
        inline.reopen();
        discussion.reopen();
    }

    @Then("competing updates to a second discussion on the same line admit only one observed version")
    public void racingDiscussionChanges() throws Exception { discussion.race(); }

    @Then("the thread rejects stale, foreign and revoked operations and pages replies in order")
    public void verifyDiscussionAdmission() throws Exception { discussion.verifyAdmission(); }

    @When("that line discussion has a continued reply page with a 64-bit cursor")
    public void seedDiscussionRecovery() throws Exception {
        discussion = new ReviewThreadJourney(browser, origin, repositoryId, opening.reviewId(),
                data.resolve("pull-requests.sqlite"), administrator.toString());
        discussion.seedReadRecovery();
    }

    @Then("a busy review store clears stale replies and keyboard retry recovers the exact discussion window")
    public void recoverDiscussionRead() throws Exception { discussion.recoverRead(); }

    @Then("revoking the individual grant before a discussion retry conceals the parent conversation")
    public void denyDiscussionReadRetry() throws Exception { discussion.denyReadRetry(); }

    @Then("an unexpected discussion error shows its logged reference and retries the same reply page")
    public void recoverInternalDiscussionRead() throws Exception { discussion.recoverInternalRead(); }

    @Then("revoking the individual grant before an unexpected discussion retry removes the parent conversation and reference")
    public void denyInternalDiscussionRetry() throws Exception { discussion.denyInternalRetry(); }

    private InlineReviewJourney inline;
    private String reviewMergeBase;
    private ReviewFileWindowsJourney fileWindows;
    private ReviewCommentLocationJourney commentLocation;
    private ReviewCurrentLocationJourney currentLocation;
    private ReviewCommitPagesJourney reviewCommitPages;
    private ReviewNavigationJourney reviewNavigation;
    private ReviewDescriptionJourney reviewDescription;
    private ReviewChecksJourney reviewChecks;

    @When("the review has more than one page of both approvals and recorded checks")
    public void seedIndependentChecks() throws Exception {
        reviewChecks = new ReviewChecksJourney(this, browser, data.resolve("pull-requests.sqlite"), repositoryId,
                opening.reviewId(), administrator.toString(), defaultCommit, selectedCommit);
        reviewChecks.seed();
    }

    @Then("the review advertises independent check pages with the tested source and reporter")
    public void verifyCheckPageContract() throws Exception { reviewChecks.advertised(); }

    @When("the operator opens the second check page by keyboard")
    public void navigateSecondCheckPage() { reviewChecks.navigate(); }

    @Then("moving the source leaves the recorded check results visible as stale at the same address")
    public void checkStaleResultsAtSameAddress() throws Exception {
        opening.moveBranches();
        reviewChecks.stale();
    }

    @Then("withdrawing individual review access conceals the check page")
    public void concealIndependentCheckPage() throws Exception { reviewChecks.deny(); }

    @When("the installation reopens a review stored before opening descriptions existed")
    public void prepareLegacyOpeningForDescription() throws Exception {
        reviewDescription = new ReviewDescriptionJourney(this, browser, origin, repositoryId, administrator.toString(),
                data.resolve("pull-requests.sqlite"));
        reviewDescription.seedLegacy();
        Path hosted = hostedRepository();
        context.close();
        OpeningReviewJourney.finishHostedFixture(hosted);
        reviewDescription.prepareOldSchema();
        context = application().run();
        reviewDescription.verifyLegacy();
    }

    @Then("the operator can supply literal multiline opening context from the development browser")
    public void fillReviewDescription() throws Exception { reviewDescription.fillOpeningForm(); }

    @Then("a lost opening response can be retried with the same context and exact review result")
    public void retryDescriptionOpening() throws Exception { reviewDescription.retryOpening(); }

    @Then("the description remains readable after branch movement and restart")
    public void verifyRestartedDescription() throws Exception {
        new OpeningReviewJourney(this, browser, data.resolve("pull-requests.sqlite"), hostedRepository(),
                repositoryId, administrator.toString(), origin, defaultCommit, selectedCommit, selectedBlob).moveBranches();
        context.close();
        context = application().run();
        reviewDescription.checkAfterRestart();
    }

    @Then("invalid changes and revoked review access cannot disclose or replace the description")
    public void rejectDescriptionMutationAndDisclosure() throws Exception { reviewDescription.denyInvalid(); }

    @Then("the review overview offers navigation scoped to that review and its advertised views")
    public void verifyReviewNavigation() {
        reviewNavigation = new ReviewNavigationJourney(browser, data.resolve("pull-requests.sqlite"),
                repositoryId, opening.reviewId(), administrator.toString());
        reviewNavigation.overview();
    }

    @When("the operator moves through Commits, later changed files and Conversation from that navigation")
    public void navigateReviewViews() { reviewNavigation.navigate(); }

    @Then("Back, Forward and reload restore the same review view and its current marker")
    public void restoreReviewView() { reviewNavigation.verifyHistory(); }

    @Then("withdrawing individual view or repository read access conceals the review identity and navigation")
    public void concealReviewNavigation() throws Exception { reviewNavigation.deny(this); }

    @When("the review source has seventy commits after its recorded target")
    public void seedReviewCommitPages() throws Exception {
        seedComparisonPages();
        defaultCommit = comparisonCommits.getFirst();
        Path seed = directory.resolve("revision-seed");
        String target = "refs/heads/topic/reader's-choice";
        try (var source = org.eclipse.jgit.api.Git.open(seed.toFile()); var insert = source.getRepository().newObjectInserter()) {
            var original = source.getRepository().resolve(selectedCommit);
            var tree = source.getRepository().resolve(selectedCommit + "^{tree}");
            selectedCommit = insertComparisonCommit(insert, tree, original).name();
            insert.flush();
        }
        runAt(List.of("git", "update-ref", target, selectedCommit), Map.of(), seed);
        var nativeOrder = runAt(List.of("git", "rev-list", selectedCommit + ".." + defaultCommit), Map.of(), seed);
        require(nativeOrder.lines().toList().equals(comparisonCommits), "Native Git disagreed with the source-only fixture");
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build(); var hosted = new org.eclipse.jgit.api.Git(repo)) {
            // Wait for the test fetch's maintenance before normalizing fixture file permissions.
            repo.getConfig().setBoolean("gc", null, "autoDetach", false);
            hosted.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new org.eclipse.jgit.transport.RefSpec("+" + target + ":" + target)).call();
            var main = repo.updateRef("refs/heads/main");
            main.setNewObjectId(org.eclipse.jgit.lib.ObjectId.fromString(defaultCommit));
            var update = main.forceUpdate();
            require(List.of("FORCED", "FAST_FORWARD").contains(update.name()), "Could not publish the recorded source fixture");
        }
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
    }

    @Then("the review advertises its exact source-only commit pages")
    public void checkReviewCommitPages() throws Exception {
        reviewCommitPages = new ReviewCommitPagesJourney(this, browser, hostedRepository(), data.resolve("pull-requests.sqlite"),
                repositoryId, opening.reviewId(), administrator.toString(), selectedCommit, comparisonCommits);
        reviewCommitPages.checkApi();
    }

    @When("the operator navigates the recorded commit pages with the keyboard")
    public void navigateReviewCommitPages() { reviewCommitPages.navigate(); }

    @Then("both branches can move while reload and Back still restore the recorded commits")
    public void verifyPinnedReviewCommits() throws Exception {
        opening.moveBranches();
        reviewCommitPages.verifyPinned();
    }

    @Then("retry restores the same commit page after a temporary Git outage")
    public void retryRecordedCommitPage() throws Exception { reviewCommitPages.retry(); }

    @Then("revoking the individual grant conceals the recorded commit page")
    public void denyRecordedCommitPage() throws Exception { reviewCommitPages.deny(); }

    @When("the recorded source changes more paths than a review file window holds")
    public void addReviewFileWindow() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path files = Files.createDirectory(seed.resolve("changes"));
        for (int index = 0; index < 35; index++) {
            Files.writeString(files.resolve(String.format(java.util.Locale.ROOT, "file-%02d.txt", index)),
                    "Recorded change " + index + "\n");
        }
        try (var git = org.eclipse.jgit.api.Git.open(seed.toFile())) {
            git.add().addFilepattern("changes").call();
            defaultCommit = git.commit().setMessage("Record changes across two review file pages")
                    .setAuthor("Operator", "operator@example.test").call().name();
        }
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build(); var git = new org.eclipse.jgit.api.Git(repo)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(
                    new org.eclipse.jgit.transport.RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
    }

    @When("the operator selects Split and comments on both recorded README sides")
    public void annotateSplitReview() throws Exception {
        var left = nativeHostedGit("show", selectedCommit + ":README.md").lines().toList();
        var right = nativeHostedGit("show", defaultCommit + ":README.md").lines().toList();
        fileWindows.annotateSplit(left, right);
    }

    @Then("both split comments keep the same Git coordinates in Unified and after the branches move")
    public void pinSplitReviewAnchors() throws Exception {
        opening.moveBranches();
        fileWindows.checkSplitAnchors();
    }

    @Then("paging, reload and retry restore the same split file window")
    public void recoverSplitReviewPage() throws Exception { fileWindows.recoverSplitPage(); }

    @Then("revoking access conceals the split comparison and comments")
    public void denySplitReviewPage() throws Exception { fileWindows.deny(); }

    private static final String REVIEW_PATCH_REL = "urn:magrathea-git:rel:recorded-review-patch";
    private static final String REVIEW_PATCH_BUTTON = "document.querySelector('[data-download-review-patch]')";
    private String recordedPatchBase;
    private String recordedPatchLink;
    private ReviewFileVersionsJourney reviewFileVersions;

    @When("the review records a rename, deletion, symbolic link replacement and submodule addition on a later file page")
    public void seedReviewFileVersions() throws Exception {
        reviewFileVersions = new ReviewFileVersionsJourney(this, browser, directory, data, origin, repositoryId, administrator.toString());
        reviewFileVersions.seed(selectedCommit);
        defaultCommit = reviewFileVersions.head();
        selectedCommit = reviewFileVersions.target();
        publishRecordedPatchFixture(directory.resolve("revision-seed"));
    }

    @Then("the file page advertises the exact merge-base and source versions recorded by Git")
    public void verifyReviewFileVersions() throws Exception { reviewFileVersions.verify(opening.reviewId()); }

    @When("both branches move after the file versions are discovered")
    public void moveReviewFileVersionBranches() throws Exception { opening.moveBranches(); }

    @Then("the browser opens each recorded file version and restores the review page")
    public void openReviewFileVersions() throws Exception { reviewFileVersions.browse(); }

    @Then("revoking review access hides the file links and repository READ governs their destinations")
    public void denyReviewFileVersions() throws Exception { reviewFileVersions.deny(); }

    private String oversizedReviewPatchLink;
    private Path recordedPatch;

    @When("the review source and target diverge with a mixed diff across two file pages")
    public void seedRecordedReviewPatch() throws Exception {
        var seed = directory.resolve("revision-seed");
        recordedPatchBase = selectedCommit;
        addReviewFileWindow();
        Files.write(seed.resolve("changes/later.bin"), new byte[] {0, 4, 7, 19});
        defaultCommit = commitComparisonFixture(seed, "Add a binary to the second review page");
        runAt(List.of("git", "switch", "-C", "topic/reader's-choice", recordedPatchBase), gitEnvironment(), seed);
        Files.writeString(seed.resolve("target-only.txt"), "Changes only on the target branch\n");
        selectedCommit = commitComparisonFixture(seed, "Diverge on the target branch");
        publishRecordedPatchFixture(seed);
        require(recordedPatchBase.equals(runAt(List.of("git", "merge-base", selectedCommit, defaultCommit), Map.of(), seed).strip()),
                "Native Git did not find the fixture merge base");
    }

    private void publishRecordedPatchFixture(Path seed) throws Exception {
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build(); var hosted = new org.eclipse.jgit.api.Git(repo)) {
            repo.getConfig().setBoolean("gc", null, "autoDetach", false);
            hosted.fetch().setRemote(seed.toUri().toString())
                    .setRefSpecs(new org.eclipse.jgit.transport.RefSpec("+refs/heads/*:refs/heads/*")).call();
        }
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
    }

    @Then("both file pages advertise the same complete patch that native Git applies and reverses at the recorded merge base")
    public void verifyRecordedReviewPatch() throws Exception {
        String files = "/api/repositories/" + repositoryId + "/pull-requests/" + opening.reviewId() + "/files";
        var first = reviewFilesJson(files);
        var second = reviewFilesJson(files + "?filePage=2");
        require(first.path("files").size() == 32 && second.path("files").size() > 0
                && recordedPatchBase.equals(first.path("base").asText()) && recordedPatchBase.equals(second.path("base").asText()),
                "The two review pages do not describe the expected merge-base fixture");
        recordedPatchLink = first.path("_links").path(REVIEW_PATCH_REL).path("href").asText();
        require(recordedPatchLink.equals(origin + files + "/patch")
                && recordedPatchLink.equals(second.path("_links").path(REVIEW_PATCH_REL).path("href").asText()),
                "The file windows did not advertise the same review-scoped attachment");
        var response = get(recordedPatchLink);
        require(response.statusCode() == 200 && response.body().contains("GIT binary patch\n")
                && response.body().contains("changes/file-00.txt") && !response.body().contains("target-only.txt")
                && response.headers().firstValue("Content-Type").orElse("").equals("text/x-diff")
                && response.headers().firstValue("Content-Disposition").orElse("").contains(recordedPatchFilename())
                && response.headers().firstValue("Cache-Control").orElse("").equals("no-store"),
                "The recorded patch lost the first or later changes, or served the target-only change");
        require(get(recordedPatchLink + "?filePage=2").statusCode() == 400, "An attachment accepted a page override");
        recordedPatch = Files.writeString(directory.resolve("recorded-review.diff"), response.body());
        applyAndReverseComparisonPatch(recordedPatch, recordedPatchBase, defaultCommit, "review-attachment");
    }

    @When("both branches move after the patch is discovered")
    public void moveRecordedPatchBranches() throws Exception { opening.moveBranches(); }

    @Then("the operator retries the download after a Git outage and saves the same patch from the later file page")
    public void downloadRecordedReviewPatch() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/pull-requests/" + opening.reviewId() + "/files/2");
        browser.waitForExpression("!!" + REVIEW_PATCH_BUTTON, "The later window offers the recorded diff download");
        var downloads = Files.createDirectory(directory.resolve("review-diff-download"));
        browser.allowDownloads(downloads);
        var hosted = hostedRepository();
        var offline = hosted.resolveSibling(hosted.getFileName() + ".offline");
        Files.move(hosted, offline);
        try {
            browser.keyboardActivate(REVIEW_PATCH_BUTTON, "Download the recorded diff during an outage");
            browser.waitForText("Try again");
            require(!Files.exists(downloads.resolve(recordedPatchFilename())), "An unavailable patch left a downloaded file");
        } finally {
            Files.move(offline, hosted);
        }
        browser.keyboardActivate("document.querySelector('.attachment-read-status button')", "Retry the exact recorded patch");
        Path saved = downloads.resolve(recordedPatchFilename());
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!Files.isRegularFile(saved) && System.nanoTime() < deadline) Thread.sleep(25);
        require(Files.isRegularFile(saved) && Files.mismatch(saved, recordedPatch) == -1,
                "Saved patch differs from the original reviewed diff after moving both branches");
    }

    @Then("revoking the individual view grant denies the recorded patch even with repository read access")
    public void denyRecordedReviewPatch() throws Exception {
        revokeRecordedPatchView();
        var denied = get(recordedPatchLink);
        require(denied.statusCode() == 403 && denied.headers().firstValue("Content-Disposition").isEmpty()
                && !denied.body().contains("changes/"), "A denied review still disclosed its attachment");
        require(get("/api/repositories/" + repositoryId).statusCode() == 200, "The repository itself should remain readable");
        browser.keyboardActivate(REVIEW_PATCH_BUTTON, "Refresh the review admission on attachment request");
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + REVIEW_PATCH_BUTTON)), "The denied review kept its download action");
    }

    private void revokeRecordedPatchView() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("pull-requests.sqlite"));
                var grant = db.prepareStatement("""
                        UPDATE pull_request_view_permission SET allowed=0
                        WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                        """)) {
            grant.setString(1, repositoryId);
            grant.setString(2, opening.reviewId());
            grant.setString(3, administrator.toString());
            require(grant.executeUpdate() == 1, "Could not withdraw the individual review grant");
        }
    }

    @Then("an oversized binary on a later page withholds the entire patch")
    public void withholdOversizedReviewPatch() throws Exception {
        var seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "main"), gitEnvironment(), seed);
        Files.write(seed.resolve("changes/z-oversized.bin"), new byte[65_537]);
        commitComparisonFixture(seed, "Exceed the binary limit on a later page");
        publishRecordedPatchFixture(seed);
        String collection = "/api/repositories/" + repositoryId + "/pull-requests";
        var opened = send(collection, """
                {"sourceRef":"refs/heads/main","targetRef":"refs/heads/topic/reader's-choice","title":"Review an oversized binary"}
                """, origin.toString());
        require(opened.statusCode() == 200, "Cannot open the oversized review fixture: " + opened.statusCode());
        String review = tools.jackson.databind.json.JsonMapper.builder().build().readTree(opened.body()).path("pullRequestId").asText();
        String files = collection + "/" + review + "/files";
        var second = reviewFilesJson(files + "?filePage=2");
        require(second.path("files").valueStream().anyMatch(file -> file.path("path").asText().equals("changes/z-oversized.bin")
                && file.path("status").asText().equals("TOO_LARGE")), "The oversized binary must appear on a later page");
        oversizedReviewPatchLink = reviewFilesJson(files).path("_links").path(REVIEW_PATCH_REL).path("href").asText();
        require(!oversizedReviewPatchLink.isEmpty(), "The first page has no review patch operation");
        var unavailable = get(oversizedReviewPatchLink);
        require(unavailable.statusCode() == 422 && unavailable.body().contains("urn:magrathea-git:problem:recorded-review-patch-unavailable")
                && unavailable.headers().firstValue("Content-Disposition").isEmpty() && !unavailable.body().contains("diff --git"),
                "The oversized review served a partial attachment");
    }

    @Then("revoking repository read access denies the patch before reading Git")
    public void denyReviewPatchByCatalog() throws Exception {
        removeCurrentRepositoryReadGrant();
        var denied = get(oversizedReviewPatchLink);
        require(denied.statusCode() == 404 && denied.headers().firstValue("Content-Disposition").isEmpty()
                && !denied.body().contains("recorded-review-patch-unavailable"), "A denied repository reached the Git patch read");
    }

    private static final String REVIEW_PATCH_STATS_REL = "urn:magrathea-git:rel:recorded-review-patch-summary";
    private static final String REVIEW_PATCH_STATS_BUTTON = "document.querySelector('[data-review-patch-totals] button')";
    private String reviewPatchStatsHref;
    private String reviewPatchTotals;

    @Then("both file pages offer the same recorded patch totals as native Git")
    public void verifyRecordedPatchTotals() throws Exception {
        verifyRecordedReviewPatch();
        String files = "/api/repositories/" + repositoryId + "/pull-requests/" + opening.reviewId() + "/files";
        reviewPatchStatsHref = reviewFilesJson(files).path("_links").path(REVIEW_PATCH_STATS_REL).path("href").asText();
        require(reviewPatchStatsHref.equals(origin + files + "/patch-summary")
                        && reviewPatchStatsHref.equals(reviewFilesJson(files + "?filePage=2")
                                .path("_links").path(REVIEW_PATCH_STATS_REL).path("href").asText()),
                "Both review windows must advertise the same complete patch summary");
        var counts = nativePatchLineCounts(List.of("git", "apply", "--numstat", recordedPatch.toString()), directory.resolve("revision-seed"));
        require(counts.get(0) > 32 && counts.get(2) > 0, "Git fixture must contain text changes across both pages and a binary record");
        var response = get(reviewPatchStatsHref);
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "The admitted summary must be readable and uncached");
        var payload = tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
        require(payload.path("repositoryId").asText().equals(repositoryId)
                        && payload.path("pullRequestId").asText().equals(opening.reviewId())
                        && payload.path("target").asText().equals(selectedCommit)
                        && payload.path("head").asText().equals(defaultCommit)
                        && payload.path("base").asText().equals(recordedPatchBase)
                        && payload.path("additions").asInt(-1) == counts.get(0)
                        && payload.path("deletions").asInt(-1) == counts.get(1)
                        && !payload.has("patch") && !response.body().contains("target-only.txt"),
                "Summary did not confirm the exact recorded comparison and native Git totals");
        require(get(reviewPatchStatsHref + "?filePage=2").statusCode() == 400, "The summary accepted a file page override");
        reviewPatchTotals = String.format("Complete patch · %d addition%s · %d deletion%s",
                counts.get(0), counts.get(0) == 1 ? "" : "s", counts.get(1), counts.get(1) == 1 ? "" : "s");
    }

    @Then("the browser retries the exact patch totals after a Git outage without losing its file page")
    public void browseReviewPatchTotals() throws Exception {
        String second = origin + "/#/repositories/" + repositoryId + "/pull-requests/" + opening.reviewId() + "/files/2";
        browser.setViewport(390, 844, true);
        var checkpoint = browser.markObservations();
        browser.navigate(second);
        browser.waitForExpression("!!" + REVIEW_PATCH_STATS_BUTTON, "A later file window offers complete patch totals");
        require(browser.observationsSince(checkpoint).requests().stream().noneMatch(row -> row.pathAndQuery().endsWith("/patch-summary")),
                "The partial file read eagerly requested the patch totals");
        var hosted = hostedRepository();
        var offline = hosted.resolveSibling(hosted.getFileName() + ".offline");
        Files.move(hosted, offline);
        try {
            browser.keyboardActivate(REVIEW_PATCH_STATS_BUTTON, "Read complete totals during a Git outage");
            browser.waitForText("Retry patch totals");
            require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-review-previous-files]')")),
                    "The unavailable totals replaced the recorded file page");
        } finally {
            Files.move(offline, hosted);
        }
        browser.keyboardActivate(REVIEW_PATCH_STATS_BUTTON, "Retry the same recorded patch totals");
        browser.waitForText(reviewPatchTotals);
        require(second.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Exact totals recovery lost the selected review window");
        var requested = URI.create(reviewPatchStatsHref).getPath();
        require(browser.observationsSince(checkpoint).requests().stream().filter(row -> row.pathAndQuery().equals(requested)).count() == 2,
                "Retry did not repeat the same review-scoped summary");
    }

    @Then("revoking the individual view grant conceals the recorded totals and review")
    public void denyReviewPatchTotals() throws Exception {
        revokeRecordedPatchView();
        var denied = get(reviewPatchStatsHref);
        require(denied.statusCode() == 403 && !denied.body().contains("additions")
                        && get("/api/repositories/" + repositoryId).statusCode() == 200,
                "Individual review denial exposed patch totals or changed repository READ");
        browser.keyboardActivate(REVIEW_PATCH_STATS_BUTTON, "Refresh access to recorded patch totals");
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + REVIEW_PATCH_STATS_BUTTON)), "Denied summary kept its action or result");
    }

    @Then("an oversized blob in the recorded patch provides no partial totals")
    public void withholdOversizedReviewTotals() throws Exception {
        withholdOversizedReviewPatch();
        var response = get(oversizedReviewPatchLink + "-summary");
        require(response.statusCode() == 422 && response.body().contains("recorded-review-patch-unavailable")
                        && !response.body().contains("additions"), "An oversized patch disclosed incomplete totals");
    }

    @Then("revoking repository read access conceals the recorded totals before reading Git")
    public void denyReviewTotalsByCatalog() throws Exception {
        removeCurrentRepositoryReadGrant();
        var denied = get(oversizedReviewPatchLink + "-summary");
        require(denied.statusCode() == 404 && !denied.body().contains("recorded-review-patch-unavailable")
                        && !denied.body().contains("additions"), "A denied repository reached the patch summary read");
    }

    private tools.jackson.databind.JsonNode reviewFilesJson(String url) throws Exception {
        var response = get(url);
        require(response.statusCode() == 200, "Cannot read the recorded file page: " + response.statusCode());
        return tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
    }

    private String recordedPatchFilename() { return "review-" + opening.reviewId() + ".diff"; }

    @When("the recorded review spans two file pages before Git groups its renames")
    public void seedReviewComparisonRenames() throws Exception {
        Path seed = directory.resolve("revision-seed");
        runAt(List.of("git", "switch", "--detach", selectedCommit), Map.of(), seed);
        for (int index = 0; index < 5; index++) {
            Files.writeString(seed.resolve("a-original-" + index + ".txt"), "Original content at path " + index + "\n");
        }
        selectedCommit = commitComparisonFixture(seed, "Add the paths which the review renames");
        String topic = "topic/reader's-choice";
        runAt(List.of("git", "branch", "--force", topic, selectedCommit), Map.of(), seed);
        runAt(List.of("git", "switch", "-C", "main", selectedCommit), Map.of(), seed);
        Files.writeString(seed.resolve("README.md"), "# Current default\n");
        Path files = Files.createDirectory(seed.resolve("changes"));
        for (int index = 5; index < 35; index++) {
            Files.writeString(files.resolve(String.format(java.util.Locale.ROOT, "file-%02d.txt", index)), "Recorded change " + index + "\n");
        }
        for (int index = 0; index < 5; index++) {
            Files.move(seed.resolve("a-original-" + index + ".txt"), seed.resolve("z-renamed-" + index + ".txt"));
        }
        defaultCommit = commitComparisonFixture(seed, "Record changed lines and five renames");
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build(); var git = new org.eclipse.jgit.api.Git(repo)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(
                    new org.eclipse.jgit.transport.RefSpec("+refs/heads/*:refs/heads/*")).call();
        }
    }

    @Then("the review advertises the next files of that exact comparison")
    public void checkReviewFileWindows() throws Exception {
        fileWindows = new ReviewFileWindowsJourney(this, browser, origin, hostedRepository(),
                data.resolve("pull-requests.sqlite"), repositoryId, opening.reviewId(), administrator.toString(),
                selectedCommit, defaultCommit);
        fileWindows.checkPages();
    }

    @When("the operator follows the next files and comments on a later changed line")
    public void commentOnSecondFileWindow() throws Exception { fileWindows.commentOnLaterFile(); }

    @Then("moving both branches leaves that file page and its comment at the recorded location")
    public void verifyPinnedReviewFileWindow() throws Exception {
        opening.moveBranches();
        fileWindows.verifyAfterMovement();
    }

    @Then("retry restores the same file page after a temporary Git outage")
    public void retrySecondFileWindow() throws Exception { fileWindows.retry(); }

    @Then("revoking access conceals the paged diff and its editing actions")
    public void concealSecondFileWindow() throws Exception { fileWindows.deny(); }

    @When("the review has a later conversation comment on a later changed file")
    public void recordCommentLocation() throws Exception {
        commentLocation = new ReviewCommentLocationJourney(this, browser, origin, data.resolve("pull-requests.sqlite"),
                repositoryId, opening.reviewId(), administrator.toString(), selectedCommit, defaultCommit);
        commentLocation.seed();
    }

    @Then("the operator can follow the comment to its exact recorded line and discussion using the keyboard")
    public void followCommentLocation() throws Exception { commentLocation.follow(); }

    @Then("the link keeps the original comparison and comment when the live branches move")
    public void restoreCommentLocation() throws Exception {
        opening.moveBranches();
        commentLocation.restore();
    }

    @Then("the link conceals the recorded line and comment after the individual grant is withdrawn")
    public void concealCommentLocation() throws Exception { commentLocation.deny(); }

    @When("a discussion is recorded on the later file before the source inserts a line above it")
    public void seedCurrentCommentLocation() throws Exception {
        currentLocation = currentLocationJourney();
        currentLocation.seed();
    }

    private ReviewCurrentLocationJourney currentLocationJourney() {
        return new ReviewCurrentLocationJourney(this, browser, origin, directory.resolve("revision-seed"),
                hostedRepository(), data.resolve("pull-requests.sqlite"), repositoryId, opening.reviewId(), administrator.toString(),
                selectedCommit, defaultCommit);
    }

    @When("a recorded discussion's source file is renamed into the first comparison page")
    public void seedRenamedCommentLocation() throws Exception {
        currentLocation = currentLocationJourney();
        currentLocation.seedRename();
    }

    @Then("the location check retains keyboard focus while waiting and the operator follows the verified rename using Tab")
    public void showRenamedCommentLocation() throws Exception { currentLocation.verifyRenamed(); }

    @Then("competing copies cannot move the discussion or override a retained original path")
    public void verifyCompetingCommentPaths() throws Exception { currentLocation.verifyCopies(); }

    @Then("the operator can find its unique changed line on the grouped comparison page")
    public void showCurrentCommentLocation() throws Exception { currentLocation.verifyMapped(); }

    @Then("a recorded line that is unchanged in a Git rename offers no current comparison link")
    public void omitUnchangedRenamedLineLocation() throws Exception { currentLocation.verifyRenameWithoutChangedLine(); }

    @Then("repeated or replaced content leaves the recorded discussion without a guessed current location")
    public void preserveUnmappedCommentLocation() throws Exception { currentLocation.verifyUnmapped(); }

    @Then("withdrawing review access conceals the recorded and current positions")
    public void concealCurrentCommentLocation() throws Exception { currentLocation.deny(); }

    @When("the target branch diverges from the source with the same final tree")
    public void divergeReviewTarget() throws Exception {
        reviewMergeBase = selectedCommit;
        try (var repo = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hostedRepository().toFile()).setBare().build(); var insert = repo.newObjectInserter()) {
            var target = insertComparisonCommit(insert, repo.resolve(defaultCommit + "^{tree}"), repo.resolve(selectedCommit));
            insert.flush();
            var ref = repo.updateRef("refs/heads/topic/reader's-choice");
            ref.setExpectedOldObjectId(repo.resolve(selectedCommit));
            ref.setNewObjectId(target);
            require(ref.update() == org.eclipse.jgit.lib.RefUpdate.Result.FAST_FORWARD, "Target branch did not diverge");
            selectedCommit = target.name();
        }
    }

    @Then("inline comment pages retain their order and a closed review preserves the discussion")
    public void verifyInlinePagesAndClosure() throws Exception { inline.pagesAndClosure(); }

    @When("the recorded comparison has more than one page of inline comments and the branches move")
    public void prepareInlineReadRecovery() throws Exception {
        inline.seedReadRecovery();
        opening.moveBranches();
    }

    @Then("a temporary Git storage outage clears the diff and the operator can retry the exact inline page by keyboard")
    public void recoverInlineRead() throws Exception { inline.recoverRead(hostedRepository()); }

    @Then("revoking individual review access before retry conceals the review and focuses its unavailable state")
    public void denyInlineReadRetry() throws Exception { inline.denyReadRetry(hostedRepository()); }

    @Then("an unexpected changed-files error shows its logged reference and retries the same recorded inline page")
    public void recoverInternalFilesRead() throws Exception { inline.recoverInternalRead(); }

    @Then("revoking the individual grant before a changed-files retry removes the review and its reference without leaving the destination")
    public void denyInternalFilesRetry() throws Exception { inline.denyInternalRetry(); }

    @Then("Files changed shows the removed and added README lines with their recorded coordinates")
    public void reviewChangedLines() throws Exception {
        inline = new InlineReviewJourney(browser, origin, repositoryId, opening.reviewId(), defaultCommit, selectedCommit, reviewMergeBase,
                data.resolve("pull-requests.sqlite"), administrator.toString());
        inline.readFiles();
    }

    @Then("the operator posts an inline comment and retries a lost reply on the same line")
    public void submitInlineComment() throws Exception { inline.postInBrowser(); }

    @Then("after the branches move and the installation restarts the comment remains on its original side and line")
    public void reopenInlineComment() throws Exception {
        opening.moveBranches();
        context.close();
        context = application().run();
        inline.reopen();
    }

    @Then("a wrong coordinate, a conflicting retry and a revoked review grant cannot add an inline comment")
    public void rejectInvalidInlineComment() throws Exception { inline.refusals(); }

    @Then("a retried opening returns its original review after the branches change and the installation restarts")
    public void replayRecordedReview() throws Exception {
        opening.moveBranches();
        context.close();
        context = application().run();
        opening.replay();
    }

    @Then("a Git reader observing concurrent atomic branch swaps returns only pairs from one generation")
    public void verifyAtomicReviewObservation() throws Exception {
        opening.atomicObservation(context.getBean(works.magrathea.git.git.repository.application.HostedBranchObservation.class));
    }

    @Then("the review opens the recorded changes on desktop and mobile while legacy unknown tips offer no comparison")
    public void compareRecordedReview() throws Exception { opening.compare(); }

    @Then("invalid branches, unavailable commits and revoked grants cannot open another review")
    public void rejectInvalidReview() throws Exception {
        opening.invalid();
        removeCurrentRepositoryReadGrant();
        opening.catalogDenied();
    }

    private CommentSubmissionJourney submission;

    @When("an open review grants the operator comment access without a listing grant")
    public void openCommentableReview() throws Exception {
        freshReviewRead();
        submission = new CommentSubmissionJourney(browser, data.resolve("pull-requests.sqlite"),
                repositoryId, administrator.toString(), origin);
        submission.seed();
    }

    @Then("a repeated submission with the same key returns the same dated comment and a changed body conflicts")
    public void repeatCommentSubmission() throws Exception { submission.repeat(); }

    @Then("the desktop and mobile operator can post a literal multiline comment and retry a lost reply")
    public void postBrowserComments() throws Exception { submission.browser(); }

    @Then("reopening the installation preserves the first receipt and its single comment")
    public void reopenSubmittedComment() throws Exception {
        context.close();
        context = application().run();
        submission.reopened();
    }

    @Then("a closed review or a revoked individual grant refuses further submissions")
    public void staleCommentAuthority() throws Exception { submission.stale(); }

    @Then("the catalog grant stays reserved until a delayed review write commits")
    public void holdCommentGrant() throws Exception {
        submission.verifyGrantReservation(data.resolve("namespace-catalog.sqlite"));
    }

    @Then("a catalog revocation racing a retry conceals its receipt on commit and permits replay on rollback")
    public void revokeCommentRepository() throws Exception {
        submission.concurrentCatalogDecision(data.resolve("namespace-catalog.sqlite"));
    }

    private ReviewConversationJourney conversation;

    @When("a closed review has two pages of attributed comments and a view grant without a list grant")
    public void seedReviewConversation() throws Exception {
        freshReviewRead();
        conversation = new ReviewConversationJourney(this, browser, data.resolve("pull-requests.sqlite"),
                repositoryId, administrator.toString(), origin);
        conversation.seed();
    }

    @When("the admitted repository advertises an individual review template without a collection link")
    public void inspectIndividualReviewTemplate() throws Exception { conversation.checkIndividualTemplate(); }

    @When("a closed review in a governed repository has two comment pages and an individual view grant")
    public void seedGovernedConversation() throws Exception {
        freshReviewRead();
        var governed = ReviewConversationJourney.insertGovernedFixture(data.resolve("namespace-catalog.sqlite"),
                repositoryId, administrator.toString());
        conversation = new ReviewConversationJourney(this, browser, data.resolve("pull-requests.sqlite"),
                governed, administrator.toString(), origin);
        conversation.seed();
    }

    @Then("its detail advertises a conversation scoped to that review with ordered attributed and dated comments")
    public void inspectReviewConversation() throws Exception { conversation.checkPage(); }

    @Then("a busy Code Review store reports a safe temporary failure for the exact conversation page")
    public void inspectBusyReviewConversation() throws Exception { conversation.checkBusyPage(); }

    @Then("keyboard retry restores that conversation continuation with its original comment identities")
    public void retryReviewConversation() throws Exception { conversation.retryBusyPage(); }

    @Then("an open review's busy reviewer admission retains the selected conversation for retry")
    public void inspectBusyReviewerAdmission() throws Exception { conversation.checkBusyReviewerAdmission(); }

    @Then("losing the individual view grant before retry conceals the conversation")
    public void denyReviewConversationRetry() throws Exception { conversation.denyRetryAfterRevocation(); }

    @Then("an unexpected comment read failure replaces the previous comments with its local log reference")
    public void showConversationFailureReference() throws Exception { conversation.showInternalFailure(); }

    @Then("keyboard retry clears the reference and restores the exact conversation continuation")
    public void recoverConversationFailureReference() { conversation.recoverInternalFailure(); }

    @Then("a failed review prerequisite shows its own reference until a newly denied retry conceals the conversation")
    public void denyConversationFailureReference() throws Exception { conversation.denyInternalRetry(); }

    @Then("the desktop and mobile browser can read both comment pages and restore the selected page")
    public void readReviewConversationInBrowser() { conversation.checkBrowser(); }

    @Then("an empty conversation and a foreign cursor yield distinct outcomes without exposing other reviews")
    public void inspectOtherConversation() throws Exception { conversation.checkIsolation(); }

    @Then("reopening the pre-index comment database preserves the conversation and uses an indexed continuation")
    public void reopenConversationStore() throws Exception {
        context.close();
        context = null;
        conversation.restorePreviousSchema();
        context = application().run();
        conversation.checkReopened();
    }

    @Then("revoking the review or repository grant prevents reading a conversation continuation")
    public void revokeConversation() throws Exception {
        conversation.checkReviewRevocation();
        removeCurrentRepositoryReadGrant();
        conversation.checkCatalogRevocation();
    }

    @Then("a direct review link shows the title, status and branch direction above the requirements without loading the review collection or code overview")
    public void openDedicatedReview() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        reviewJourney.directWorkspace();
    }

    @Then("a late repository ref response preserves the expanded review status and keyboard focus")
    public void finishReviewHeader() { reviewJourney.finishHeader(); }

    @Then("the Pull requests tab returns to the collection and browser history restores the selected review and list page")
    public void navigateFromDedicatedReview() { reviewJourney.workspaceHistory(); }

    @Then("a mobile operator with only individual review access can reload that review but cannot browse the collection")
    public void readDedicatedReviewOnMobile() throws Exception { reviewJourney.individualAccess(); }

    @Then("revoking access to the selected review removes its title, requirements and actions on reload")
    public void revokeDedicatedReviewAccess() throws Exception { reviewJourney.revokeWorkspace(); }

    @Then("a temporary review store failure keeps the pull request route and preserves retry focus when the header ref loads")
    public void showBusyReviewDetail() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        reviewJourney.checkBusyDetail();
    }

    @Then("keyboard retry recovers the same review under the individual grant without rereading the collection or refs")
    public void retryBusyReviewDetail() { reviewJourney.retryBusyDetail(); }

    @Then("a delayed retry cannot change another selected pull request or its keyboard focus")
    public void ignoreLateReviewDetail() throws Exception { reviewJourney.ignoreLateDetailRetry(); }

    @Then("revoking the individual grant before retry conceals the selected review")
    public void denyBusyReviewDetail() throws Exception { reviewJourney.denyDetailRetry(); }

    @Then("an unexpected review read failure shows a copyable reference that matches its local server log")
    public void showReviewFailureReference() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        reviewJourney.checkInternalFailureReference();
    }

    @Then("retry replaces the failure reference or restores the same authorized review")
    public void retryReviewFailureReference() { reviewJourney.recoverInternalFailure(); }

    @Then("a busy review and an access denial show no operator reference")
    public void concealReviewFailureReference() throws Exception { reviewJourney.checkUncorrelatedOutcomes(); }

    private PullRequestBrowsingJourney reviewJourney;

    @When("the browser uses a desktop viewport for catalog setup")
    public void desktopCatalogViewport() { browser.setViewport(1440, 900, false); }

    @When("the repository holds open, closed, merged and hidden reviews with tied creation times")
    public void seedClosedReviews() throws Exception {
        reviewJourney = new PullRequestBrowsingJourney(this, browser, data.resolve("pull-requests.sqlite"), repositoryId, administrator.toString(), origin);
        reviewJourney.seedClosedReviews();
    }

    @When("the review store holds open, closed and merged reviews with matching and nonmatching titles")
    public void seedMergedReviews() throws Exception {
        reviewJourney = new PullRequestBrowsingJourney(this, browser, data.resolve("pull-requests.sqlite"), repositoryId, administrator.toString(), origin);
        reviewJourney.seedMergedReviews();
    }

    @Then("the merged collection and title search page only visible merged reviews")
    public void checkMergedReviews() throws Exception { reviewJourney.checkMergedPages(); }

    @Then("keyboard navigation, browser history and retry preserve the merged title window")
    public void browseMergedReviews() throws Exception { reviewJourney.browseMergedPages(); }

    @Then("a current denial hides merged rows and invalidates their continuation")
    public void denyMergedReviews() throws Exception {
        reviewJourney.revokeMergedAnchor();
        removeCurrentRepositoryReadGrant();
        browser.reload();
        browser.waitForText("Repository unavailable");
    }

    @Then("the closed collection pages only currently viewable terminal reviews in stable order")
    public void checkClosedReviewPages() throws Exception { reviewJourney.checkClosedPages(); }

    @When("actual review titles include Unicode text and literal wildcard characters across both collections")
    public void seedReviewTitleSearch() throws Exception {
        seedClosedReviews();
        reviewJourney.seedSearchableTitles();
    }

    @Then("the advertised review search pages only matching rows with current individual access")
    public void checkReviewTitleSearch() throws Exception { reviewJourney.checkSearchPages(); }

    @Then("the browser keeps the submitted title through state selection, detail navigation, reload and retry")
    public void browseReviewSearchPages() throws Exception { reviewJourney.browseSearchPages(); }

    @Then("withdrawing a review grant conceals its search result and continuation anchor")
    public void revokeSearchAnchor() throws Exception {
        reviewJourney.revokeSearchAnchor();
        removeCurrentRepositoryReadGrant();
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.pull-request-entry')")),
                "Catalog denial retained previous search rows");
    }

    @Then("the browser restores the closed selection through detail navigation, reload and retry")
    public void browseClosedReviewPages() throws Exception { reviewJourney.browseClosedPages(); }

    @Then("revoking a review grant conceals its closed cursor while collection revocation preserves an individually viewable review")
    public void revokeClosedReviewGrants() throws Exception {
        reviewJourney.revokeClosedGrants();
        removeCurrentRepositoryReadGrant();
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.pull-request-entry')")), "Catalog denial retained closed reviews");
    }

    @When("that repository has more than one page of open pull requests with tied creation times")
    public void seedOpenReviews() throws Exception {
        reviewJourney = new PullRequestBrowsingJourney(this, browser, data.resolve("pull-requests.sqlite"),
                repositoryId, administrator.toString(), origin);
        reviewJourney.seed();
    }

    @Then("the authorized first page links to the remaining open reviews in stable order")
    public void checkOpenReviewPages() throws Exception { reviewJourney.checkPages(); }

    @Then("a busy review store reports a safe temporary problem for the selected continuation")
    public void showBusyReviewStore() throws Exception { reviewJourney.checkBusyCollectionProblem(); }

    @Then("the busy repository advertises recovery without asserting list permission and the mobile browser retries the same continuation after recovery")
    public void retryBusyReviewPage() throws Exception { reviewJourney.retryBusyCollection(); }

    @Then("an unexpected collection failure shows the exact logged reference in place of the old review rows")
    public void showCollectionFailureReference() throws Exception { reviewJourney.checkInternalCollectionFailure(); }

    @Then("keyboard retry restores the same continuation and clears the error reference")
    public void retryCollectionFailureReference() { reviewJourney.recoverInternalCollection(); }

    @Then("revoking collection access before a correlated retry clears the page while the individual review remains viewable")
    public void denyCollectionFailureReference() throws Exception { reviewJourney.denyInternalCollectionRetry(); }

    @Then("opening the first pull request page keeps its logged failure available to copy after the store recovers")
    public void keepFirstCollectionFailure() throws Exception { reviewJourney.checkFirstCollectionFailure(); }

    @Then("keyboard retry makes one first-page request and focuses the first restored review at the same location")
    public void retryFirstCollectionFailure() { reviewJourney.recoverFirstCollection(); }

    @Then("current collection denial on first-page retry clears the reference while the individual review remains viewable")
    public void denyFirstCollectionFailure() throws Exception { reviewJourney.denyFirstCollectionRetry(); }

    @Then("revoking the collection grant before retry clears the retry action while individual review access remains")
    public void denyBusyReviewPageRetry() throws Exception { reviewJourney.denyCollectionRetryAfterRevocation(); }

    @Then("the desktop and mobile browser show the selected review refs and recorded tips and return to the same page")
    public void navigateOpenReviewPages() throws Exception { reviewJourney.checkBrowser(); }

    @Then("reopening the populated pre-pagination database preserves review identities, grants and the indexed continuation")
    public void reopenReviewDatabase() throws Exception {
        context.close();
        context = null;
        reviewJourney.restorePreviousSchema();
        context = application().run();
        reviewJourney.checkUpgraded();
    }

    @Then("closing the remaining open reviews leaves an empty continuation with a return to the first page")
    public void checkEmptiedReviewPage() throws Exception { reviewJourney.checkEmptiedPage(); }

    @Then("revoking review and catalog grants independently prevents current list and detail reads")
    public void revokeReviewReads() throws Exception {
        reviewJourney.checkReviewGrants();
        removeCurrentRepositoryReadGrant();
        reviewJourney.checkCatalogRevocation();
    }

    private HostedRepositoryStorageJourney storageJourney;

    @Then("About reports the dated file bytes of that repository's hosted Git directory before the first commit")
    public void inspectInitialStorage() throws Exception {
        storageJourney = new HostedRepositoryStorageJourney(this, browser, repositoryId, hostedRepository(), directory);
        storageJourney.checkInitial();
    }

    @When("the hosted repository gains Git objects, hard links and symbolic links")
    public void growHostedStorage() throws Exception { storageJourney.addFiles(); }

    @Then("reopening Statistics on mobile measures the current in-scope file bytes and excludes linked targets")
    public void inspectRefreshedStorage() throws Exception { storageJourney.checkRefresh(); }

    @Then("the storage measurement includes a 32-level directory and reports a deeper subtree as unmeasured")
    public void inspectStorageDepth() throws Exception { storageJourney.checkDepth(); }

    @Then("exceeding the storage scan budget suppresses the byte total while keeping Git counts and the creation date")
    public void inspectStorageLimit() throws Exception { storageJourney.checkLimit(); }

    @Then("revoking repository read conceals the hosted storage measurement")
    public void concealHostedStorage() throws Exception {
        removeCurrentRepositoryReadGrant();
        storageJourney.checkDenied();
    }

    @After("@REQ-WEB-046")
    public void cleanStorageFixture() throws Exception {
        if (storageJourney != null) storageJourney.cleanFiles();
    }

    private RepositoryStatisticsJourney statisticsJourney;

    @Then("the authorized repository statistics distinguish an unborn branch from an empty count of refs")
    public void checkEmptyStatistics() throws Exception {
        statisticsJourney = new RepositoryStatisticsJourney(this, browser, origin, repositoryId, hostedRepository(),
                directory.resolve("statistics-oracle.git"), gitEnvironment());
        statisticsJourney.checkUnborn();
    }

    @When("a merge repository contains more branches and tags than the revision selector returns")
    public void seedRepositoryStatistics() throws Exception { statisticsJourney.seed(); }

    @Then("the statistics agree with native Git for all local branches, tags and reachable default commits")
    public void checkGitStatistics() throws Exception { statisticsJourney.checkNativeTotals(); }

    @Then("About opens the dated statistics for the default branch on desktop and a selected mobile revision")
    public void checkBrowserStatistics() { statisticsJourney.checkBrowser(); }

    @When("only the default history exceeds the statistics traversal budget")
    public void growStatisticsHistory() throws Exception { statisticsJourney.growHistory(); }

    @Then("branch and tag totals remain available and the browser discloses the uncounted history")
    public void checkLimitedStatistics() throws Exception { statisticsJourney.checkLimited(); }

    @Then("the ref budget includes the last admitted branch and tag and suppresses each overflowing total independently")
    public void checkStatisticsRefLimits() throws Exception { statisticsJourney.checkRefLimits(); }

    @Then("current read revocation conceals the statistics resource and its affordance")
    public void checkRevokedStatistics() throws Exception {
        removeCurrentRepositoryReadGrant();
        statisticsJourney.checkRevoked();
    }

    @Then("an unexpected Statistics failure shows its logged reference and retries only the report")
    public void recoverUnexpectedStatistics() throws Exception { statisticsJourney.recoverUnexpected(data.resolve("namespace-catalog.sqlite")); }

    @Then("a typed Git outage offers another Statistics read without a log reference")
    public void recoverStatisticsOutage() throws Exception { statisticsJourney.recoverStorageFailure(); }

    @Then("a denied Statistics retry clears its reference and hides the measurements and creation date")
    public void denyStatisticsRetry() throws Exception { statisticsJourney.denyRetry(data.resolve("namespace-catalog.sqlite")); }

    private RepositoryLanguagesJourney languageJourney;

    @Then("the Languages section reports that the default branch has no commits")
    public void checkUnbornLanguages() throws Exception {
        languageJourney = new RepositoryLanguagesJourney(this, browser, origin, repositoryId,
                directory.resolve("language-source"), hostedRepository());
        languageJourney.checkUnborn();
    }

    @When("the default branch contains classified files, nested attributes, and excluded entries")
    public void seedLanguageFiles() throws Exception { languageJourney.seed(); }

    @Then("the advertised language projection agrees with the exact included Git blob sizes")
    public void checkLanguageAnalysis() throws Exception { languageJourney.verifyOriginal(); }

    @Then("desktop and mobile show the language distribution and its captured default branch and commit")
    public void checkLanguageBrowser() { languageJourney.checkBrowser(); }

    @Then("the selected history omits the distribution and returning to Code restores it")
    public void checkLanguagesInCode() { languageJourney.checkHistoryNavigation(); }

    @When("the default branch advances while an older revision is selected")
    public void advanceLanguageSource() throws Exception { languageJourney.advance(); }

    @Then("reloading the page shows the new default commit and byte counts without changing the selected revision")
    public void refreshLanguageSummary() throws Exception { languageJourney.refreshSelected(); }

    @Then("an over-budget tree reports a limit without publishing partial counts")
    public void checkLanguageLimit() throws Exception { languageJourney.checkLimit(); }

    @Then("revoking current read permission conceals language data and removes the distribution")
    public void checkLanguageRevocation() throws Exception {
        removeCurrentRepositoryReadGrant();
        languageJourney.checkRevoked();
    }

    @Then("an unexpected Languages failure shows its logged reference and retries the default branch in the same Code view")
    public void recoverUnexpectedLanguages() throws Exception { languageJourney.recoverUnexpected(data.resolve("namespace-catalog.sqlite")); }

    @Then("a denied Languages retry clears its reference and conceals the distribution")
    public void denyLanguagesRetry() throws Exception { languageJourney.denyRetry(data.resolve("namespace-catalog.sqlite")); }

    @When("the default branch advances to a native Git inventory with separately stored source objects")
    public void publishLanguageObjectFixture() throws Exception { languageJourney.publishObjectFaults(); }

    @Then("Languages withholds the measured distribution when a required commit, tree, source blob or committed attribute is unavailable")
    public void verifyRequiredLanguageObjects() throws Exception { languageJourney.checkRequiredObjects(); }

    @Then("keyboard retry restores the native byte distribution without changing the selected Code revision")
    public void recoverLanguageObjectsOnCode() throws Exception { languageJourney.recoverCodeObjects(); }

    @Then("Analytics retries the default language report while preserving the selected activity and author")
    public void recoverLanguageObjectsOnAnalytics() throws Exception { languageJourney.recoverAnalyticsObjects(); }

    @Then("a denied Analytics retry conceals the report even while the required object is unavailable")
    public void denyLanguageObjectRetry() throws Exception { languageJourney.denyObjectRetry(); }

    @Then("Analytics explains the uninitialized default branch without requesting commit activity")
    public void checkAnalyticsBeforeFirstCommit() { languageJourney.checkAnalyticsUnborn(); }

    @Then("Analytics links from Code and keeps the measured default branch and captured activity distinct")
    public void checkAnalyticsSources() throws Exception { languageJourney.checkAnalyticsSources(); }

    @Then("a failed Languages read retries independently while Analytics preserves the selected author")
    public void recoverAnalyticsLanguages() throws Exception { languageJourney.recoverAnalyticsLanguages(data.resolve("namespace-catalog.sqlite")); }

    @Then("a denied activity retry removes both Analytics panels")
    public void denyAnalyticsActivity() throws Exception { languageJourney.denyAnalyticsActivity(data.resolve("namespace-catalog.sqlite")); }

    @Then("Analytics adopts the background-measured default after it advances and preserves captured activity")
    public void adoptMeasuredDefault() throws Exception { languageJourney.adoptMeasuredDefault(); }

    @Then("a temporary Git outage clears the previous language report and the next scheduled read recovers it")
    public void recoverTimedLanguageRead() throws Exception { languageJourney.recoverTimedLanguageRead(); }

    @Then("leaving Analytics cancels its pending language refresh")
    public void cancelTimedLanguageRead() { languageJourney.cancelTimedLanguageRead(); }

    @Then("a refreshed read after permission revocation conceals both panels")
    public void revokeDuringLanguageRefresh() throws Exception { languageJourney.revokeDuringLanguageRefresh(); }

    private RepositoryPushActivityJourney pushActivity;

    @Then("the authorized Activity entry explains that the repository has no recorded pushes")
    public void openEmptyPushActivity() throws Exception {
        pushActivity = new RepositoryPushActivityJourney(this, browser, origin, repositoryId, directory);
        pushActivity.empty();
    }

    @When("native Git publishes branch updates and creates and deletes a tag over SSH")
    public void publishPushActivity() throws Exception { pushActivity.publish(); }

    @Then("Activity reports only verified Git outcomes and keeps an older page stable during a new push")
    public void verifyPushActivity() throws Exception { pushActivity.browse(); }

    @Then("activity storage failure leaves the Git push committed and the retained pages recover independently")
    public void checkPushActivityRetentionAndStorage() throws Exception { pushActivity.retentionAndStorage(); }

    @Then("a runtime restart preserves recorded activity and current READ still governs the feed")
    public void verifyPushActivityAfterRestart() throws Exception { pushActivity.restartAndRevoke(); }

    private RepositoryReviewActivityJourney reviewActivity;

    @When("the review history contains submitted comments, tied openings, and a hidden review")
    public void seedReviewActivity() throws Exception {
        reviewActivity = new RepositoryReviewActivityJourney(this, browser, origin, repositoryId, administrator.toString(),
                data.resolve("pull-requests.sqlite"), opening.reviewId(), defaultCommit, selectedCommit);
        reviewActivity.seed();
    }

    @Then("Activity pages only visible review openings and comments at their recorded times")
    public void verifyReviewActivity() throws Exception { reviewActivity.browse(); }

    @Then("an older review activity page stays stable while a new comment arrives")
    public void verifyReviewActivityContinuation() throws Exception { reviewActivity.continuation(); }

    @Then("revoked item, collection and repository access conceal the affected review activity")
    public void verifyReviewActivityAdmission() throws Exception { reviewActivity.revoke(); }

    @After
    public void close() {
        try { if (browser != null) browser.close(); }
        finally { if (context != null) context.close(); }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    private ReviewTerminalActivityJourney terminalActivity;

    private ReviewTerminalActivityJourney terminalActivity(String repository, String review) {
        return new ReviewTerminalActivityJourney(this, browser, origin, data.resolve("pull-requests.sqlite"),
                repository, review, administrator.toString());
    }

    @Then("Activity shows no transition for a cancelled closure or legacy reviews without transition times")
    public void inspectUndatedReviews() throws Exception {
        terminalActivity = terminalActivity(repositoryId, opening.reviewId());
        terminalActivity.seedLegacyTerminals();
        terminalActivity.beforeTransition();
    }

    @Then("Activity shows one closure at the time of the committed state change")
    public void showClosureInActivity() throws Exception {
        terminalActivity.observe("CLOSED");
    }

    @Then("the installation restarts with the recorded closure")
    public void restartForTerminalActivity() throws Exception {
        opening.finishHostedFixture();
        context.close();
        context = application().run();
    }

    @Then("the original closure and its continuation survive replay and restart under the current individual grant")
    public void retainClosureActivity() throws Exception {
        terminalActivity.verifyReplayAndVisibility("Pull request closed");
    }

    @Then("Activity links an untitled historical review under its stable ID")
    public void openUntitledActivity() throws Exception { terminalActivity.openLegacyReview(); }

    @Then("Activity shows the opening while the Git publication awaits durable review completion")
    public void concealPendingMergeActivity() throws Exception {
        terminalActivity = terminalActivity(requirements.mergeAssessment().repository(), webMerge.reviewId());
        terminalActivity.beforeTransition();
    }

    @When("the operator recovers the already published result")
    public void recoverForActivity() throws Exception { webMerge.recover(); }

    @Then("Activity shows one merge at the time Code Review records that result")
    public void showMergeInActivity() throws Exception {
        terminalActivity.observe("MERGED");
    }

    @Then("the original merge and its continuation survive replay and restart under the current individual grant")
    public void retainMergeActivity() throws Exception {
        webMerge.repeatReceipt();
        restartForTerminalActivity();
        terminalActivity.verifyReplayAndVisibility("Pull request merge recorded");
    }

    private RepositoryShareJourney share;

    @Then("Share copies a repository link from the canonical origin and offers no snapshot for the unborn branch")
    public void copyUnbornRepository() throws Exception {
        share = new RepositoryShareJourney(browser, origin, repositoryId, hostedRepository());
        share.copyUnborn();
    }

    @Then("the operator copies the exact displayed Git snapshot from the repository header")
    public void copyCapturedRepository() throws Exception { share.copyCaptured(); }

    @Then("the menu stays keyboard usable on mobile when clipboard access is refused")
    public void useShareWithoutClipboard() throws Exception { share.manualCopy(); }

    @When("native Git moves the default branch to the other observed commit")
    public void advanceSharedDefault() throws Exception { share.moveDefault(selectedCommit); }

    @Then("the repository link follows the current default while the snapshot link still opens the original commit")
    public void openSharedLinks() throws Exception { share.reopen(); }

    @Then("both copied links conceal the repository after current read access is revoked")
    public void denySharedLinks() throws Exception {
        removeCurrentRepositoryReadGrant();
        share.deny();
    }

    private RepositoryTagCreationJourney tagCreation;

    @Then("the writable Tags page confirms the new tag with a link to the exact selected commit")
    public void createLightweightTag() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        tagCreation = new RepositoryTagCreationJourney(this, browser, origin, repositoryId, hostedRepository(),
                selectedCommit, defaultCommit, selectedBlob);
        tagCreation.create();
    }

    @Then("native Git and Tags show the same new lightweight ref after an ordinary restart")
    public void inspectNewLightweightTag() throws Exception {
        context.close();
        context = application().run();
        tagCreation.inspect();
    }

    @Then("duplicate names and competing creations cannot overwrite a tag")
    public void checkTagCreationConflicts() throws Exception { tagCreation.conflicts(); }

    @Then("invalid names, non-commit targets and foreign browser origins create no ref")
    public void rejectInvalidTagCreation() throws Exception { tagCreation.invalid(); }

    @Then("withdrawing current push or read access prevents a retained creation request from changing Git")
    public void withdrawTagCreationGrants() throws Exception {
        removeCurrentRepositoryPushGrant();
        tagCreation.denyPush();
        removeCurrentRepositoryReadGrant();
        tagCreation.denyRead();
    }

    void removeCurrentRepositoryPushGrant() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var delete = connection.prepareStatement("""
                        DELETE FROM current_repository_permission_grant
                        WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_PUSH'
                        """)) {
            delete.setString(1, administrator.toString());
            delete.setString(2, repositoryId);
            require(delete.executeUpdate() == 1, "The installation must have the direct push grant");
        }
    }

    private RepositoryTagDeletionJourney tagDeletion;

    @Then("Tags offers a confirmation with the annotated tag's direct object and a safe cancellation")
    public void cancelTagDeletion() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        tagDeletion = new RepositoryTagDeletionJourney(this, browser, origin, repositoryId, hostedRepository(),
                annotatedTag, selectedCommit, defaultCommit, selectedBlob);
        tagDeletion.cancel();
    }

    @Then("submitting the peeled commit cannot delete the annotated tag")
    public void rejectPeeledTagDeletion() throws Exception { tagDeletion.rejectPeeled(); }

    @When("the operator confirms deletion of the displayed annotated tag")
    public void confirmAnnotatedTagDeletion() throws Exception { tagDeletion.deleteAnnotated(); }

    @Then("native Git and Tags preserve the deletion and its underlying objects after restart")
    public void restartAfterTagDeletion() throws Exception {
        context.close();
        context = application().run();
        tagDeletion.verifyRestart();
    }

    @Then("a stale confirmation cannot delete a tag moved by native Git")
    public void preserveMovedTag() throws Exception { tagDeletion.preserveMovedTag(); }

    @Then("the operator can delete an exact tag to a blob while keeping the blob")
    public void deleteBlobTag() throws Exception { tagDeletion.deleteBlobTag(); }

    @Then("a branch selection, a foreign origin and withdrawn permissions cannot delete refs")
    public void denyTagDeletion() throws Exception {
        tagDeletion.rejectWrongRequests();
        removeCurrentRepositoryPushGrant();
        tagDeletion.denyPush();
        removeCurrentRepositoryReadGrant();
        tagDeletion.denyRead();
    }


    private RepositoryAnnotatedTagCreationJourney annotatedTagCreation;

    @Then("Tags allows the operator to annotate the exact selected commit")
    public void createAnnotatedTag() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        annotatedTagCreation = new RepositoryAnnotatedTagCreationJourney(this, browser, origin, repositoryId,
                hostedRepository(), selectedCommit, defaultCommit, selectedBlob, administrator.toString());
        annotatedTagCreation.create();
    }

    @Then("native Git and Tags retain the exact annotation and its tagger after restart")
    public void inspectNewAnnotatedTag() throws Exception {
        context.close();
        context = application().run();
        annotatedTagCreation.inspectAfterRestart();
    }

    @Then("invalid annotations, conflicting names, and foreign browser origins publish no ref")
    public void rejectInvalidAnnotations() throws Exception { annotatedTagCreation.rejectInvalid(); }

    @Then("current push and read grants govern any retained annotation command")
    public void withdrawAnnotationGrants() throws Exception {
        removeCurrentRepositoryPushGrant();
        annotatedTagCreation.denyPush();
        removeCurrentRepositoryReadGrant();
        annotatedTagCreation.denyRead();
    }

    private RepositoryTagAuditJourney tagAudit;

    @Then("the audit records the operator and the exact direct objects for web tag creation and deletion")
    public void observeTagAudit() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        tagAudit = new RepositoryTagAuditJourney(this, origin, data, hostedRepository(), administrator.toString(),
                repositoryId, selectedCommit, defaultCommit);
        tagAudit.observeChanges();
    }

    @Then("a duplicate name records a rejected change while an unauthorised request creates no audit entry")
    public void observeTagAuditRejection() throws Exception { tagAudit.observeRejection(); }

    @Then("unavailable audit storage prevents Git publication before the attempt is durable")
    public void failTagAuditReservation() throws Exception { tagAudit.failReservation(); }

    @Then("an interrupted audit confirmation retains the proposed object and an unresolved outcome after restart")
    public void retainUnresolvedTagAudit() throws Exception {
        tagAudit.loseConfirmation();
        context.close();
        context = application().run();
        tagAudit.verifyRestart();
    }

    private RepositoryTagAuditInspectionJourney inspectTagAudit;

    @Then("authorized Tags offers a repository-scoped audit with an empty first window")
    public void openEmptyTagAudit() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        inspectTagAudit = new RepositoryTagAuditInspectionJourney(this, browser, origin, data, hostedRepository(),
                administrator.toString(), repositoryId, selectedCommit, defaultCommit);
        inspectTagAudit.openEmpty();
    }

    @When("admitted Git commands record completed, rejected and pending attempts across two audit windows")
    public void seedTagAuditInspection() throws Exception { inspectTagAudit.seedEvidence(); }

    @Then("the operator inspects the exact evidence and its older window using the keyboard on mobile")
    public void inspectTagAuditWindows() throws Exception { inspectTagAudit.inspect(); }

    @Then("a newer attempt preserves the older window and arbitrary cursors reveal no other evidence")
    public void inspectStableTagAuditWindow() throws Exception { inspectTagAudit.verifyStableCursor(); }

    @Then("a temporary audit storage failure clears the evidence and allows retry")
    public void recoverTagAuditInspection() throws Exception { inspectTagAudit.recover(); }

    @Then("withdrawing direct push removes audit access while Tags stays readable")
    public void denyTagAuditInspection() throws Exception {
        removeCurrentRepositoryPushGrant();
        inspectTagAudit.deny();
    }

    private RepositoryGovernedTagJourney governedTags;

    private void grantGovernedPush() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var insert = connection.prepareStatement("""
                        INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission)
                        VALUES(?,?,'REPOSITORY_PUSH')
                        """)) {
            insert.setString(1, administrator.toString());
            insert.setString(2, branchProtection.repositoryId());
            require(insert.executeUpdate() == 1, "Missing governed direct push fixture grant");
        }
    }

    @When("the operator has direct push and the verified profile admits specific tag names")
    public void admitGovernedTagWrites() throws Exception {
        branchProtection.admitGovernedTagNames();
        grantGovernedPush();
        governedTags = new RepositoryGovernedTagJourney(this, browser, origin, data, branchProtection,
                selectedCommit, administrator.toString(), repositoryId);
    }

    @Then("governed Tags offers only the admitted exact names and conditional deletion")
    public void inspectGovernedTagCommands() throws Exception { governedTags.offer(); }

    @When("the operator publishes a governed annotated tag and removes an allowed direct tag")
    public void applyGovernedTagCommands() throws Exception { governedTags.publishAndDelete(); }

    @Then("native Git and the audit retain the exact changes and verified policy")
    public void verifyGovernedTagAudit() throws Exception {
        context.close();
        context = application().run();
        governedTags.verifyAudit();
    }

    @Then("conflicts, a protected name, and withdrawn push leave the native refs intact")
    public void rejectGovernedTagConflicts() throws Exception { governedTags.rejectAndRevoke(); }

    @Then("a changed or reserved Governance binding prevents a retained command from publishing")
    public void rejectStaleGovernedTagCommands() throws Exception { governedTags.rejectCurrentPolicyChanges(); }

    private RepositoryBranchCreationJourney branchCreation;

    @Then("writable Branches offers a new branch at the exact selected Git branch")
    public void createBranchFromSelected() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        branchCreation = new RepositoryBranchCreationJourney(this, browser, origin, repositoryId, hostedRepository(),
                selectedCommit, defaultCommit);
        branchCreation.createInBrowser();
    }

    @Then("native Git and the branch list keep the confirmed result after restart")
    public void verifyBranchCreationRestart() throws Exception {
        context.close();
        context = application().run();
        branchCreation.verifyRestart();
    }

    @Then("exact tags and object IDs resolve to the same starts as native Git")
    public void resolveBranchStarts() throws Exception { branchCreation.resolveOtherStarts(); }

    @Then("changed source refs are resolved at execution and existing branch names cannot be overwritten")
    public void rejectBranchCreationConflicts() throws Exception { branchCreation.rejectConflicts(); }

    @Then("invalid starts, foreign browser origins and withdrawn grants cannot create a branch")
    public void rejectBranchCreationInvalid() throws Exception {
        branchCreation.rejectInvalid();
        removeCurrentRepositoryPushGrant();
        branchCreation.denyPush();
        removeCurrentRepositoryReadGrant();
        branchCreation.denyRead();
    }

    @Then("a governed sibling with direct push cannot use the VANILLA branch command")
    public void rejectGovernedBranchCreation() throws Exception {
        prepareBranchProtection();
        grantGovernedPush();
        branchCreation.denyGoverned(branchProtection);
    }

    private RepositoryMergedBranchDeletionJourney mergedBranchDeletion;

    @When("native Git identifies merged and unmerged branches at the actual default")
    public void seedMergedBranchDeletion() throws Exception {
        mergedBranchDeletion = new RepositoryMergedBranchDeletionJourney(this, browser, origin, repositoryId, hostedRepository(),
                selectedCommit, defaultCommit);
        mergedBranchDeletion.seed();
    }

    @Then("Branches offers deletion only for an admitted merged branch with a cancellable confirmation")
    public void cancelMergedBranchDeletion() throws Exception { mergedBranchDeletion.cancel(); }

    @When("the operator confirms deletion of the displayed merged branch")
    public void deleteMergedBranch() { mergedBranchDeletion.deleteInBrowser(); }

    @Then("native Git and Branches retain only the confirmed deletion after restart")
    public void verifyMergedBranchDeletionRestart() throws Exception {
        context.close();
        context = application().run();
        mergedBranchDeletion.verifyRestart();
    }

    @Then("default, unmerged and invalid ref requests cannot delete branches")
    public void rejectInvalidBranchDeletion() throws Exception { mergedBranchDeletion.rejectInvalid(); }

    @Then("a moved branch, changed default or busy reftable invalidates the confirmed selection")
    public void rejectStaleBranchDeletion() throws Exception { mergedBranchDeletion.rejectStale(); }

    @Then("a foreign origin and revoked grants cannot delete a merged branch")
    public void denyMergedBranchDeletion() throws Exception {
        mergedBranchDeletion.denyOrigin();
        removeCurrentRepositoryPushGrant();
        mergedBranchDeletion.denyPush();
        removeCurrentRepositoryReadGrant();
        mergedBranchDeletion.denyRead();
    }

    @Then("direct push to a governed sibling does not admit the VANILLA deletion")
    public void denyGovernedMergedBranchDeletion() throws Exception {
        prepareBranchProtection();
        grantGovernedPush();
        mergedBranchDeletion.denyGoverned(branchProtection);
    }

    private RepositoryGovernedBranchJourney governedBranches;

    @When("current direct push and a verified profile admit specific governed branch names")
    public void admitGovernedBranchWrites() throws Exception {
        grantGovernedPush();
        governedBranches = new RepositoryGovernedBranchJourney(this, browser, origin, data, branchProtection,
                administrator.toString(), defaultCommit, selectedCommit);
        governedBranches.prepare();
    }

    @Then("governed Branches offers only admitted exact creation names and a merged permitted branch")
    public void inspectGovernedBranchCommands() throws Exception { governedBranches.offer(); }

    @When("the operator creates the admitted branch and deletes the permitted merged branch")
    public void applyGovernedBranchCommands() throws Exception { governedBranches.publish(); }

    @Then("native Git retains only those governed branch changes after restart")
    public void verifyGovernedBranchRestart() throws Exception {
        context.close();
        context = application().run();
        governedBranches.verifyRestart();
    }

    @Then("protected, unmerged, stale and withdrawn authority cannot change governed branch refs")
    public void rejectGovernedBranchCommands() throws Exception { governedBranches.reject(); }

    @Then("a reserved, changed or unavailable profile prevents retained governed branch commands")
    public void rejectStaleGovernedBranchCommands() throws Exception { governedBranches.rejectStaleProfile(); }


    private RepositoryBranchAuditJourney branchAudit;

    @Then("admitted branch creation and deletion retain exact Git and policy evidence")
    public void auditBranchEffects() throws Exception {
        prepareBranchAudit();
        branchAudit.observeChanges();
    }

    private void prepareBranchAudit() throws Exception {
        grantGovernedPush();
        branchProtection.configureBranchWrites(true);
        branchAudit = new RepositoryBranchAuditJourney(this, origin, data, hostedRepository(), branchProtection,
                administrator.toString(), repositoryId, selectedCommit, defaultCommit);
    }

    @Then("known ref conflicts and rejected ancestry are terminal while denied commands cannot enter the evidence")
    public void auditBranchRejections() throws Exception { branchAudit.observeRejections(); }

    @Then("Git cannot publish a branch change if the audit attempt fails to commit")
    public void blockBranchWhenAuditIsUnavailable() throws Exception { branchAudit.failReservation(); }

    @Then("a failed audit confirmation leaves the Git result pending across restart")
    public void verifyPendingBranchAuditAfterRestart() throws Exception {
        branchAudit.loseConfirmation();
        context.close();
        context = application().run();
        branchAudit.verifyRestart();
    }


    @When("exact branch effects lose their observations behind older attempts")
    public void interruptBranchAudit() throws Exception {
        prepareBranchAudit();
        branchAudit.seedRecovery();
    }

    @When("the development installation restarts with writable audit storage")
    public void restartBranchRecovery() throws Exception {
        context.close();
        branchAudit.releaseRecovery();
        context = application().run();
    }

    @Then("the exact published creation and deletion gain durable outcomes")
    public void checkRecoveredBranchAudit() throws Exception { branchAudit.verifyRecovered(); }

    @Then("matching native refs and incomplete evidence remain pending without any Git write")
    public void checkAmbiguousBranchAudit() throws Exception { branchAudit.verifyAmbiguity(); }


    private RepositoryDefaultBranchJourney defaultBranchSetting;
    private ShallowCloneJourney shallowClone;

    @When("native Git publishes a default and a topic history to the SSH address shown in Code")
    public void publishShallowCloneHistory() throws Exception {
        browser.waitForExpression("!!document.querySelector('.clone-url')", "The Code clone address");
        String address = String.valueOf(browser.evaluate("document.querySelector('.clone-url').value"));
        require(address.equals("ssh://git@127.0.0.1:" + sshPort + "/~/development/testing/sandbox.git"),
                "Code did not advertise the running restricted listener");
        shallowClone = new ShallowCloneJourney(this, browser, address,
                origin + "/#/repositories/" + repositoryId + "/revision/%s/commits", directory, hostedRepository());
        shallowClone.publish();
    }

    @Then("relative fetch moves the existing shallow boundary by one commit like native Git")
    public void verifyRelativeShallowFetch() throws Exception { shallowClone.deepenRelative(); }

    @Then("a further relative fetch advances the same boundary by one more commit")
    public void verifyRelativeShallowFetchAfterRestart() throws Exception { shallowClone.deepenRelativeAgain(); }

    @Then("disconnecting during relative negotiation releases the upload slot")
    public void verifyInterruptedRelativeFetch() throws Exception { shallowClone.disconnectDuringRelativeFetch(); }

    @Then("current READ still gates relative fetch and denial preserves both histories")
    public void verifyRelativeShallowFetchReadBoundary() throws Exception { shallowClone.verifyRelativeReadBoundary(); }

    @Then("a depth-one clone and an absolute depth-two fetch retain the exact default-branch shallow boundaries")
    public void verifyAbsoluteShallowFetch() throws Exception { shallowClone.updateAbsoluteDepth(); }

    @Then("cloning the topic at depth one selects only its published branch")
    public void verifyShallowTopicClone() throws Exception { shallowClone.cloneTopic(); }

    @When("the development service restarts before Git removes the shallow boundary")
    public void restartBeforeCompleteFetch() {
        context.close();
        context = application().run();
    }

    @Then("unshallow fetch and the no-login web read the same complete default history")
    public void verifyCompleteShallowFetch() throws Exception { shallowClone.restoreCompleteHistory(); }

    @Then("the read operations preserve the hosted graph and current READ still gates fetch")
    public void verifyShallowFetchReadBoundary() throws Exception { shallowClone.verifyReadBoundary(); }

    @When("a native SSH push publishes a first commit on a branch other than the unborn default")
    public void pushNonDefaultFirstBranch() throws Exception {
        defaultBranchSetting = new RepositoryDefaultBranchJourney(this, browser, origin, hostedRepository(),
                repositoryId, null, null);
        defaultBranchSetting.pushFirstBranch(directory);
    }

    @Then("protocol-v2 clone keeps the native unborn default and downloads the pushed branch")
    public void clonePopulatedRepositoryWithUnbornDefault() throws Exception {
        defaultBranchSetting.verifyUnbornCloneWithPushedBranch();
    }

    @Then("filtered ref listing and native Git fetch still retrieve the exact branch after restart")
    public void fetchPopulatedRepositoryWithUnbornDefault() throws Exception {
        context.close();
        context = application().run();
        defaultBranchSetting.verifyUnbornFetchAfterRestart();
    }

    @Then("Settings reviews the exact pushed branch while the original default has no commit")
    public void reviewPushedDefault() { defaultBranchSetting.reviewFirstPushedDefault(); }

    @When("the operator rejects the stale tip and confirms the freshly observed pushed branch")
    public void confirmPushedDefault() throws Exception { defaultBranchSetting.confirmFreshPushedDefault(); }

    @Then("default Code, Commits and a native SSH clone follow the selected tip across restart")
    public void verifyPushedDefault() throws Exception {
        context.close();
        context = application().run();
        defaultBranchSetting.verifyPushedDefaultAfterRestart();
    }

    @Then("a stale or newly unauthorized selection cannot redirect the recovered default")
    public void rejectPushedDefaultReplay() throws Exception {
        defaultBranchSetting.rejectPushedDefaultChange(409);
        removeCurrentRepositoryPushGrant();
        defaultBranchSetting.rejectPushedDefaultChange(403);
        removeCurrentRepositoryReadGrant();
        defaultBranchSetting.rejectPushedDefaultChange(404);
    }

    @Then("Settings offers a cancellable name change for the unborn symbolic Git default")
    public void inspectUnbornDefaultBranchSetting() throws Exception {
        defaultBranchSetting = new RepositoryDefaultBranchJourney(this, browser, origin, hostedRepository(),
                repositoryId, null, null);
        defaultBranchSetting.openAndCancelUnborn();
    }

    @When("the operator confirms the new unborn branch name")
    public void confirmUnbornDefaultBranchSetting() { defaultBranchSetting.confirmUnborn(); }

    @Then("a native empty clone and the restarted Code view use the new name without a fabricated branch tip")
    public void verifyUnbornDefaultBranchSetting() throws Exception {
        context.close();
        context = application().run();
        defaultBranchSetting.verifyUnbornRestart();
    }

    @Then("stale selections, invalid names and a busy reftable cannot change the unborn default")
    public void rejectUnbornDefaultRaces() throws Exception { defaultBranchSetting.rejectUnbornRaces(); }

    @When("the operator publishes the first file on the selected unborn branch")
    public void publishFirstFileOnSelectedDefault() throws Exception {
        inspectWebFirstCommit();
        saveWebFirstCommit();
    }

    @Then("a retained unborn name change cannot redirect a born default or bypass current authorization")
    public void rejectRetainedUnbornDefault() throws Exception {
        defaultBranchSetting.rejectBornUnbornSelection();
        removeCurrentRepositoryPushGrant();
        defaultBranchSetting.denyUnbornSelection(403);
        removeCurrentRepositoryReadGrant();
        defaultBranchSetting.denyUnbornSelection(404);
    }

    @When("the repository has two native default-branch candidates")
    public void seedDefaultBranchSetting() throws Exception {
        defaultBranchSetting = new RepositoryDefaultBranchJourney(this, browser, origin, hostedRepository(),
                repositoryId, defaultCommit, selectedCommit);
        defaultBranchSetting.seed();
    }

    @Then("Settings offers a cancellable change to the captured branch")
    public void inspectDefaultBranchSetting() throws Exception { defaultBranchSetting.openAndCancel(); }

    @When("the operator confirms the exact default branch change")
    public void changeDefaultBranchInSettings() { defaultBranchSetting.confirm(); }

    @Then("Git clone and default web reads follow the new symbolic HEAD across restart")
    public void verifyDefaultBranchSettingRestart() throws Exception {
        context.close();
        context = application().run();
        defaultBranchSetting.verifyRestart();
    }

    @Then("changed HEAD, changed tips and reftable contention reject the captured selection")
    public void rejectStaleDefaultBranchChange() throws Exception { defaultBranchSetting.rejectStale(); }

    @Then("the default change is refused for a readable legacy-only repository with direct grants and for a missing repository")
    public void rejectDefaultBranchChangeWithoutReadyRepository() throws Exception {
        UUID legacy = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        defaultBranchSetting.denyWithoutReadyRepository(data.resolve("namespace-catalog.sqlite"), administrator,
                legacy, hostedRepository(legacy), missing, hostedRepository(missing));
    }

    @Then("invalid refs, foreign origin and withdrawn grants cannot redirect HEAD")
    public void denyDefaultBranchChange() throws Exception {
        defaultBranchSetting.rejectInvalid();
        removeCurrentRepositoryPushGrant();
        defaultBranchSetting.denyPush();
        removeCurrentRepositoryReadGrant();
        defaultBranchSetting.denyRead();
    }

    @Then("a governed repository cannot use the VANILLA default change")
    public void denyGovernedDefaultBranchChange() throws Exception {
        prepareBranchProtection();
        grantGovernedPush();
        defaultBranchSetting.denyGoverned(branchProtection);
    }


    private RepositoryBranchRulesSettingsJourney settingsRules;

    @Then("Settings shows exact review and direct push rules to an admitted reader")
    public void inspectBranchRulesSettings() throws Exception {
        settingsRules = new RepositoryBranchRulesSettingsJourney(this, browser, origin, data, branchProtection, selectedCommit);
        settingsRules.inspect();
    }

    @When("the settings reader gains direct repository push")
    public void grantPushForSettingsRules() throws Exception { grantGovernedPush(); }

    @Then("Settings reflects current merged deletion availability for each exact branch")
    public void inspectSettingsDeletionAvailability() throws Exception { settingsRules.checkDeletionAvailability(); }

    @Then("Settings reflects the new binding and searches the exact readable branch window")
    public void inspectUpdatedSettingsRules() throws Exception { settingsRules.checkChangedPolicyAndSearch(); }

    @Then("Settings clears rules when verification is unavailable or repository READ is withdrawn")
    public void denySettingsRules() throws Exception { settingsRules.checkUnavailableAndRevoked(); }


    private RepositorySearchCapacityJourney searchCapacity;

    @When("native Git records a large tree and a separate source byte budget fixture")
    public void seedLargeSearch() throws Exception {
        searchCapacity = new RepositorySearchCapacityJourney(this, browser, origin, hostedRepository(), repositoryId);
        searchCapacity.seed();
    }

    @Then("authorized path and source searches preserve exact early matches and report their work limits")
    public void verifySearchBudgets() throws Exception { searchCapacity.checkBudgets(); }

    @Then("concurrent searches and repository detail preserve the same exact authorized values")
    public void verifyConcurrentSearchValues() throws Exception { searchCapacity.checkConcurrentReads(); }

    @When("the large repository default moves to the other fixture")
    public void moveLargeSearchDefault() throws Exception { searchCapacity.advance(); }

    @Then("the browser preserves the pinned search and explains the incomplete result")
    public void verifyLargePinnedSearch() { searchCapacity.browse(); }

    @Then("withdrawn repository READ conceals both large search results")
    public void denyLargeSearch() throws Exception {
        removeCurrentRepositoryReadGrant();
        searchCapacity.checkRevoked();
    }


    private RepositoryWebEditJourney webFileEdit;

    @Then("the current nested text file offers editing while its old snapshot stays read-only")
    public void inspectWebFileEdit() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        webFileEdit = new RepositoryWebEditJourney(this, browser, origin, hostedRepository(),
                repositoryId, defaultCommit, selectedCommit, administrator.toString());
        webFileEdit.open();
    }

    @When("the operator saves the edited file through a Git commit")
    public void saveWebFileEdit() { webFileEdit.save(); }

    @Then("native Git and the restarted browser show the exact one-file commit")
    public void verifyWebFileCommit() throws Exception {
        context.close();
        context = application().run();
        webFileEdit.verifyRestart();
    }

    @Then("a moved default preserves the browser draft and rejects the stale save")
    public void verifyStaleWebEdit() throws Exception { webFileEdit.conflict(); }

    @Then("invalid content, paths, origins and withdrawn grants cannot publish an edit")
    public void verifyWebEditDenials() throws Exception {
        webFileEdit.rejectInvalid();
        removeCurrentRepositoryPushGrant();
        webFileEdit.denyWrite();
        removeCurrentRepositoryReadGrant();
        webFileEdit.denyRead();
    }


    private RepositoryWebFileLifecycleJourney webFileLifecycle;

    @Then("the current directory offers file creation while the historical directory has no command")
    public void inspectWebFileCreation() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        webFileLifecycle = new RepositoryWebFileLifecycleJourney(this, browser, origin, hostedRepository(),
                repositoryId, defaultCommit, selectedCommit, administrator.toString());
        webFileLifecycle.open();
    }

    @When("the operator creates a nested text file from the directory")
    public void createWebFile() { webFileLifecycle.create(); }

    @Then("the new commit matches native Git staging and opens the exact new file")
    public void verifyWebFileCreation() throws Exception { webFileLifecycle.verifyCreation(); }

    @Then("the operator can cancel deletion and then confirm it in a new Git commit")
    public void deleteWebFile() throws Exception { webFileLifecycle.delete(); }

    @Then("native Git and the restarted web show the deleted path and pruned directories correctly")
    public void verifyWebFileDeletion() throws Exception {
        context.close();
        context = application().run();
        webFileLifecycle.verifyRestart();
    }

    @Then("stale selections, path collisions and withdrawn grants preserve the current Git tip")
    public void rejectWebFilePresenceChanges() throws Exception {
        webFileLifecycle.rejectChanges();
        removeCurrentRepositoryPushGrant();
        webFileLifecycle.denyWrite();
        removeCurrentRepositoryReadGrant();
        webFileLifecycle.denyRead();
    }


    private RepositoryWebFirstCommitJourney webFirstCommit;
    private RepositoryFileMoveJourney fileMove;
    private RepositoryFileCopyJourney fileCopy;

    @When("Git has an executable binary file and an occupied destination in the captured tree")
    public void seedFileMove() throws Exception {
        fileMove = new RepositoryFileMoveJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository());
        fileMove.seed();
    }

    @Then("the captured file offers a move even when it exceeds the preview limit")
    public void inspectFileMove() { fileMove.open(); }

    @When("the operator submits the move after a conflicting path and a stale branch")
    public void commitFileMove() throws Exception { fileMove.move(); }

    @Then("the published tree matches native Git move and records both exact paths")
    public void checkFileMove() throws Exception { fileMove.checkPublished(); }

    @Then("moves to other existing and new branches preserve the default and current grants govern further moves")
    public void checkFileMoveAdmission() throws Exception { fileMove.checkProtectedSelection(); }

    @When("Git tracks a binary executable and an occupied copy destination")
    public void seedFileCopy() throws Exception {
        fileCopy = new RepositoryFileCopyJourney(this, browser, origin, repositoryId,
                directory.resolve("revision-seed"), hostedRepository());
        fileCopy.seed();
    }

    @Then("the current oversized file offers Copy file through its authorized Git selection")
    public void inspectFileCopy() { fileCopy.open(); }

    @When("the operator copies the file after an occupied path and a changed branch tip")
    public void commitFileCopy() throws Exception { fileCopy.copy(); }

    @Then("native Git confirms both exact entries, the single-parent commit and the private copy evidence")
    public void verifyFileCopy() throws Exception { fileCopy.verify(); }

    @Then("a new copy branch leaves the default unchanged and withdrawing grants prevents further copies")
    public void verifyFileCopyAdmission() throws Exception { fileCopy.verifyAdmission(); }

    @Then("the writable empty Code view offers the first commit on that exact branch")
    public void inspectWebFirstCommit() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        webFirstCommit = new RepositoryWebFirstCommitJourney(this, browser, origin, hostedRepository(), directory,
                repositoryId, administrator.toString());
        webFirstCommit.open();
    }

    @Then("moving the unborn symbolic default leaves the attempted first file as a draft")
    public void rejectMovedFirstCommit() throws Exception { webFirstCommit.rejectMovedDefault(); }

    @When("the operator commits the first file on the restored default branch")
    public void saveWebFirstCommit() throws Exception { webFirstCommit.save(); }

    @Then("the new native Git root and a clone agree with the pinned file after restart")
    public void verifyWebFirstCommit() throws Exception {
        context.close();
        context = application().run();
        webFirstCommit.verifyRestart();
    }

    @Then("a retained first-commit command cannot replace the born branch or bypass current authorization")
    public void rejectRetainedWebFirstCommit() throws Exception {
        webFirstCommit.rejectRetained();
        removeCurrentRepositoryPushGrant();
        webFirstCommit.rejectViewer();
        removeCurrentRepositoryReadGrant();
        webFirstCommit.rejectRevoked();
    }


    private RepositoryWebFileUploadJourney uploads;

    private RepositoryWebFileUploadJourney uploads() throws Exception {
        if (uploads == null) uploads = new RepositoryWebFileUploadJourney(this, browser, origin, repositoryId,
                hostedRepository(), directory, selectedCommit, administrator.toString());
        return uploads;
    }

    @When("the current branch contains a native executable file for replacement")
    public void seedWebUpload() throws Exception { uploads().seed(); }

    @Then("only the current directory advertises file upload")
    public void inspectWebUpload() throws Exception { uploads().openUpload(); }

    @When("the operator chooses a local binary and commits it under the current directory")
    public void uploadWebBinary() throws Exception { uploads().upload(); }

    @Then("Git contains the exact selected bytes and an unchanged executable")
    public void verifyWebUpload() throws Exception { uploads().verifyUpload(); }

    @When("the operator replaces the executable with a local binary above the preview limit")
    public void replaceWebBinary() throws Exception { uploads().replace(); }

    @Then("native Git and the restarted browser preserve the exact replacement, mode and historical bytes")
    public void verifyWebReplacement() throws Exception {
        context.close();
        context = application().run();
        uploads().verifyRestart();
    }

    @Then("stale, oversized, invalid, foreign and unauthorized uploads leave the published ref unchanged")
    public void rejectWebUploads() throws Exception {
        uploads().reject();
        removeCurrentRepositoryPushGrant();
        uploads().deny(403);
        removeCurrentRepositoryReadGrant();
        uploads().deny(404);
    }

    @Then("the unborn default offers upload of the first file")
    public void inspectFirstWebUpload() throws Exception { uploads().openFirst(); }

    @When("the operator uploads a local file at the upload byte limit")
    public void uploadFirstWebBinary() throws Exception { uploads().uploadFirst(); }

    @Then("native Git shows one root commit with the exact file and the first upload disappears")
    public void verifyFirstWebUpload() throws Exception { uploads().verifyFirst(); }

    @Then("the current directory offers one bounded selection of multiple local files")
    public void inspectBatchUpload() throws Exception { uploads().openBatch(); }

    @Then("a colliding, malformed or over-budget batch leaves files, refs and audit evidence intact")
    public void rejectBatchUploads() throws Exception { uploads().rejectBatches(); }

    @When("the operator uploads two files together at the combined byte limit")
    public void uploadWebBatch() throws Exception { uploads().uploadBatch(); }

    @Then("native Git and the private audit confirm a single commit for the complete upload")
    public void verifyWebBatch() throws Exception { uploads().verifyBatch(); }

    @Then("stale or withdrawn authority prevents another batch publication")
    public void rejectRetainedBatch() throws Exception { uploads().rejectRetainedBatch(); }


    private RepositoryWebFileDestinationsJourney fileDestinations;

    @Then("the editor offers the live branches at the captured commit")
    public void inspectFileDestinations() throws Exception {
        fileDestinations = new RepositoryWebFileDestinationsJourney(this, browser, origin, hostedRepository(), repositoryId,
                defaultCommit, selectedCommit);
        fileDestinations.open();
    }

    @When("the operator commits the file to another existing branch at that commit")
    public void editOnExistingBranch() throws Exception { fileDestinations.saveExisting(); }

    @Then("Git changes only the selected existing branch")
    public void verifyExistingFileBranch() throws Exception { fileDestinations.checkExisting(); }

    @When("the operator commits another file edit to a new branch from the captured default")
    public void editOnNewBranch() throws Exception { fileDestinations.saveNew(); }

    @Then("the first tip of the new branch is the exact new commit and the default is unchanged")
    public void verifyNewFileBranch() throws Exception { fileDestinations.checkNew(); }

    @Then("the operator opens a pull request explicitly from the confirmed new branch")
    public void openReviewForFileBranch() throws Exception { fileDestinations.review(); }

    @Then("changed source or destination refs and occupied new branch names cannot publish")
    public void rejectStaleFileBranches() throws Exception { fileDestinations.denyStale(); }


    @Then("binary upload follows the same existing-branch destination guard")
    public void uploadOnExistingFileBranch() throws Exception { fileDestinations.uploadOnExisting(); }


    private RepositoryGovernedWebFileJourney governedFiles;

    @When("the governed repository grants direct push under a verified file policy")
    public void admitGovernedFileWrites() throws Exception {
        grantGovernedPush();
        branchProtection.configureFileWrites();
        governedFiles = new RepositoryGovernedWebFileJourney(this, browser, origin, data, branchProtection,
                defaultCommit, selectedCommit, administrator.toString());
    }

    @Then("the editor offers only the admitted exact branch and path destinations")
    public void inspectGovernedFileWrites() throws Exception { governedFiles.offer(); }

    @When("the operator edits a governed file on an existing branch and on a newly named branch")
    public void publishGovernedFileWrites() throws Exception { governedFiles.publish(); }

    @Then("native Git proves the governed parent and ref effects after restart")
    public void verifyGovernedFileWrites() throws Exception {
        context.close();
        context = application().run();
        governedFiles.verifyRestart();
    }

    @Then("exact path denies and withdrawn Catalog grants prevent retained file commands")
    public void rejectDeniedFileWrites() throws Exception { governedFiles.reject(); }

    @Then("creation, deletion and binary writes use the same path-aware authority")
    public void publishOtherGovernedFileWrites() throws Exception { governedFiles.otherOperations(); }

    @Then("a reserved, changed or unavailable profile prevents retained governed file writes")
    public void rejectStaleGovernedFileWrites() throws Exception { governedFiles.rejectPolicyChanges(); }

    @When("the governed repository grants direct push under a file move policy")
    public void admitGovernedFileMoves() throws Exception {
        grantGovernedPush();
        branchProtection.configureFileMoves();
        governedFiles = new RepositoryGovernedWebFileJourney(this, browser, origin, data, branchProtection,
                defaultCommit, selectedCommit, administrator.toString());
    }

    @Then("the captured source offers a governed move through the admitted branch choices")
    public void offerGovernedFileMove() throws Exception { governedFiles.offerMove(); }

    @When("the operator tries a destination the selected branch policy does not permit")
    public void tryDeniedGovernedFileMove() { governedFiles.tryDeniedMove(); }

    @Then("the draft remains and Git and file audit evidence are unchanged after denied moves")
    public void checkDeniedGovernedFileMoves() throws Exception { governedFiles.checkDeniedMoves(); }

    @When("the operator moves the file to a permitted destination on that existing branch and on a new branch")
    public void publishGovernedFileMoves() throws Exception { governedFiles.publishMoves(); }

    @Then("native Git and audit evidence confirm one guarded commit on each admitted branch")
    public void checkPublishedGovernedFileMoves() throws Exception { governedFiles.checkPublishedMoves(); }

    @Then("revoked access or a reserved or replaced profile prevents another captured move")
    public void rejectStaleGovernedFileMoves() throws Exception { governedFiles.rejectStaleMoves(); }

    @When("the governed repository grants direct push under a copy destination policy")
    public void admitGovernedFileCopies() throws Exception {
        grantGovernedPush();
        branchProtection.configureFileCopies();
        governedFiles = new RepositoryGovernedWebFileJourney(this, browser, origin, data, branchProtection,
                defaultCommit, selectedCommit, administrator.toString());
    }

    @Then("the protected source offers only copy destinations with a verified write candidate")
    public void offerGovernedFileCopy() throws Exception { governedFiles.offerCopy(); }

    @When("the operator chooses a copy path that the selected branch policy denies")
    public void tryDeniedGovernedFileCopy() { governedFiles.tryDeniedCopy(); }

    @Then("denied copies preserve the draft, Git objects, refs and file audit evidence")
    public void checkDeniedGovernedFileCopies() throws Exception { governedFiles.checkDeniedCopies(); }

    @When("the operator copies the protected source to an allowed path on an existing and a new branch")
    public void publishGovernedFileCopies() throws Exception { governedFiles.publishCopies(); }

    @Then("native Git and private audit evidence confirm both copies and the unchanged source")
    public void checkPublishedGovernedFileCopies() throws Exception { governedFiles.checkPublishedCopies(); }

    @Then("revoked access or a reserved or replaced profile rejects another captured copy")
    public void rejectStaleGovernedFileCopies() throws Exception { governedFiles.rejectStaleCopies(); }

    @When("the governed repository grants direct push under a mixed upload policy")
    public void admitGovernedUploadBatches() throws Exception {
        grantGovernedPush();
        branchProtection.configureUploadBatches();
        governedFiles = new RepositoryGovernedWebFileJourney(this, browser, origin, data, branchProtection,
                defaultCommit, selectedCommit, administrator.toString());
    }

    @Then("the captured directory offers multiple-file upload through the verified branch choices")
    public void offerGovernedUploadBatches() throws Exception { governedFiles.offerBatch(); }

    @When("the operator sends a batch containing a denied path to the selected branch")
    public void tryDeniedGovernedUploadBatch() throws Exception { governedFiles.tryDeniedBatch(); }

    @Then("the upload draft remains and no Git objects, refs or audit evidence change")
    public void checkDeniedGovernedUploadBatch() throws Exception { governedFiles.checkDeniedBatch(); }

    @When("the operator uploads the same files to an admitted existing branch and an admitted new branch")
    public void publishGovernedUploadBatches() throws Exception { governedFiles.publishBatches(); }

    @Then("native Git and the audit confirm one commit per branch with every path under the same binding")
    public void checkPublishedGovernedUploadBatches() throws Exception { governedFiles.checkPublishedBatches(); }

    @Then("stale tips, revoked grants and a reserved, missing or replaced profile refuse retained upload batches")
    public void rejectStaleGovernedUploadBatches() throws Exception { governedFiles.rejectStaleBatches(); }

    private RepositoryWebFileAuditJourney fileAudit;

    @When("the operator publishes audited text and governed binary changes")
    public void publishAuditedFiles() throws Exception {
        fileAudit = new RepositoryWebFileAuditJourney(this, origin, data, hostedRepository(), branchProtection,
                repositoryId, administrator.toString(), defaultCommit);
        fileAudit.publish();
    }

    @Then("private evidence identifies the exact native target, parent, result and reserved policy")
    public void verifyFileAudit() throws Exception { fileAudit.verify(); }

    @Then("unavailable attempt storage prevents publication")
    public void blockFilePublicationWithoutAudit() throws Exception { fileAudit.failBegin(); }

    @When("terminal audit storage fails after Git publishes a file commit")
    public void interruptFileAudit() throws Exception { fileAudit.failFinish(); }

    @When("another native Git commit advances the same branch before recovery")
    public void advanceAfterInterruptedFileAudit() throws Exception { fileAudit.advance(); }

    @When("a second pending attempt describes the same transition without the matching reflog witness")
    public void seedUnprovenFileAudit() throws Exception { fileAudit.seedUnproven(); }

    @Then("a restart confirms the original file outcome without changing the current Git tip")
    public void verifyRecoveredFileAudit() throws Exception {
        context.close();
        fileAudit.release();
        context = application().run();
        fileAudit.verifyRecovered();
    }

    @Then("the attempt without a matching witness remains pending")
    public void verifyUnprovenFileAudit() throws Exception { fileAudit.verifyUnproven(); }
    private String whitespaceBase;
    private String whitespaceHead;

    @When("Git publishes formatting-only and substantive changes between two commits")
    public void seedWhitespaceComparison() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Files.writeString(seed.resolve("docs/style.txt"), "alpha beta\ngamma");
        Files.writeString(seed.resolve("docs/content.txt"), "same word\nfrom the base\n");
        whitespaceBase = commitComparisonFixture(seed, "Capture formatting comparison base");
        Files.writeString(seed.resolve("docs/style.txt"), "  alpha\tbeta\n gamma  \n");
        Files.writeString(seed.resolve("docs/content.txt"), "\tsame word\nfrom the new commit\n\n");
        whitespaceHead = commitComparisonFixture(seed, "Mix a substantive change with formatting");
        updateComparisonBranch(whitespaceHead);
    }

    @Then("the whitespace view matches native Git and downloads the complete reversible patch")
    public void compareIgnoringWhitespace() throws Exception {
        String query = comparisonQuery(whitespaceBase, whitespaceHead, "direct");
        var ordinary = revisionJson(query);
        var filtered = revisionJson(query + "&whitespace=ignore-all");
        var nativeChanges = runAt(List.of("git", "diff", "--ignore-all-space", "--numstat",
                whitespaceBase, whitespaceHead, "--", "docs"), gitEnvironment(), directory.resolve("revision-seed"));
        require("ignore-all".equals(filtered.path("whitespace").asText()),
                "The comparison must support a captured native whitespace view");
        require(nativeChanges.strip().equals("2\t1\tdocs/content.txt"), "Native Git fixture did not select the substantive edit");
        var changes = filtered.path("changes");
        require(filtered.path("base").asText().equals(whitespaceBase)
                && filtered.path("head").asText().equals(whitespaceHead)
                && filtered.path("changedFilesTotal").asInt() == 2
                && changes.get(0).path("path").asText().equals("docs/content.txt")
                && changes.get(0).path("lineStats").path("additions").asInt(-1) == 2
                && changes.get(0).path("lineStats").path("deletions").asInt(-1) == 1
                && changes.get(1).path("path").asText().equals("docs/style.txt")
                && changes.get(1).path("lineStats").path("additions").asInt(-1) == 0
                && changes.get(1).path("lineStats").path("deletions").asInt(-1) == 0,
                "Displayed comparison and line counts disagree with native Git");
        var scoped = revisionJson(comparisonQuery(whitespaceBase, whitespaceHead, "merge-base")
                + "&path=docs%2Fstyle.txt&whitespace=ignore-all");
        require(scoped.path("diffBase").asText().equals(whitespaceBase)
                && scoped.path("changes").size() == 1
                && scoped.path("changes").get(0).path("patch").asText().isEmpty(),
                "The whitespace choice must apply to the exact scoped merge-base comparison");
        var diff = filtered.path("downloadPatch").asText();
        require(!diff.isEmpty() && diff.equals(ordinary.path("downloadPatch").asText()),
                "The selected comparison needs the complete patch including whitespace edits");
        Path patch = Files.writeString(directory.resolve("whitespace-comparison.diff"), diff);
        runAt(List.of("git", "apply", "--reverse", "--check", patch.toString()), gitEnvironment(), directory.resolve("revision-seed"));
    }

    @Then("the comparison browser restores the whitespace choice after ref movement and reload")
    public void restoreWhitespaceComparison() throws Exception {
        String exact = origin + "/#/repositories/" + repositoryId + "/compare/" + whitespaceBase + "/" + whitespaceHead + "/direct";
        browser.setViewport(390, 844, true);
        browser.navigate(exact);
        browser.waitForText("Download diff");
        browser.evaluate("document.querySelector('#compare-whitespace').focus()");
        browser.pressSpace();
        browser.keyboardActivate("document.querySelector('#compare-submit')", "Compare with the chosen whitespace setting");
        browser.waitForText("Only whitespace changed");
        require((exact + "/ignore-whitespace").equals(browser.evaluate("location.href")), "Comparison did not capture the whitespace choice");
        updateComparisonBranch(defaultCommit);
        browser.reload();
        browser.waitForText("Only whitespace changed");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('#compare-whitespace').checked"
                + " && document.documentElement.scrollWidth <= innerWidth")),
                "The pinned mobile comparison lost its whitespace selection");
        browser.back();
        browser.waitForExpression("location.href === " + tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(exact)
                + " && document.querySelector('#compare-whitespace')?.checked === false",
                "Back restores the ordinary pinned comparison");
    }

    @Then("duplicate whitespace options and revoked READ cannot return a comparison")
    public void denyInvalidWhitespaceComparison() throws Exception {
        String query = comparisonQuery(whitespaceBase, whitespaceHead, "direct");
        assertRevisionFailure(query + "&whitespace=ignore-all&whitespace=ignore-all", 400);
        assertRevisionFailure(query + "&whitespace=unknown", 400);
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(query + "&whitespace=ignore-all", 403);
    }

    private String attributeDiffBase;
    private String attributeDiffHead;
    private String attributeDiffRoot;
    private String attributeDiffPaged;

    @When("Git records binary diff attributes, nested overrides and text-looking blobs")
    public void seedAttributedDiffs() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Files.writeString(seed.resolve(".gitattributes"), """
                *.dat -diff
                *.opaque binary
                "docs/quoted name.txt" -diff
                docs/custom.txt diff=unset
                """);
        Files.writeString(seed.resolve("docs/.gitattributes"), "override.dat diff\n");
        for (String path : List.of("legacy.dat", "payload.opaque", "quoted name.txt", "override.dat", "custom.txt")) {
            Files.writeString(seed.resolve("docs").resolve(path), "before attributed change\n");
        }
        attributeDiffBase = commitComparisonFixture(seed, "Capture committed diff rules");
        Files.delete(seed.resolve("docs/legacy.dat"));
        for (String path : List.of("payload.opaque", "quoted name.txt", "override.dat", "custom.txt")) {
            Files.writeString(seed.resolve("docs").resolve(path), "after attributed change\n");
        }
        Files.writeString(seed.resolve("docs/added.dat"), "new text-looking data\n");
        attributeDiffHead = commitComparisonFixture(seed, "Change the attributed contents");

        for (int index = 0; index < 33; index++) {
            String name = "a-page-%02d.txt".formatted(index);
            Files.writeString(seed.resolve("docs").resolve(name), "Page entry " + index + "\n");
        }
        Files.writeString(seed.resolve("docs/z-last.dat"), "Binary on the second file page\n");
        attributeDiffPaged = commitComparisonFixture(seed, "Add a binary path on a later file page");

        Files.writeString(seed.resolve(".gitattributes"), "*.dat diff\n*.opaque diff\n");
        var later = commitComparisonFixture(seed, "Change diff preferences on the branch");
        attributeDiffRoot = runAt(List.of("git", "commit-tree", attributeDiffBase + "^{tree}", "-m", "Root with diff attributes"),
                gitEnvironment(), seed).strip();
        updateComparisonBranch(attributeDiffRoot);
        updateComparisonBranch(later);

        Path local = Files.createDirectories(hostedRepository().resolve("info")).resolve("attributes");
        Files.writeString(local, "docs/custom.txt -diff\n*.dat diff\n");
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
    }

    @Then("commit detail and Compare classify their exact changes like native Git")
    public void inspectAttributedDiffs() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var nativeStats = runAt(List.of("git", "--attr-source=" + attributeDiffHead, "diff", "--no-renames", "--numstat",
                attributeDiffBase, attributeDiffHead, "--", "docs"), gitEnvironment(), seed);
        var binary = nativeStats.lines().filter(line -> line.startsWith("-\t-\t"))
                .map(line -> line.substring(4)).collect(java.util.stream.Collectors.toSet());
        require(binary.equals(java.util.Set.of("docs/added.dat", "docs/legacy.dat", "docs/payload.opaque",
                "docs/quoted name.txt")), "The native fixture did not classify the intended binary paths");
        var detail = revisionJson("/commit?commitId=" + attributeDiffHead + "&parentId=" + attributeDiffBase);
        var compare = revisionJson(comparisonQuery(attributeDiffBase, attributeDiffHead, "direct"));
        var whitespace = revisionJson(comparisonQuery(attributeDiffBase, attributeDiffHead, "direct") + "&whitespace=ignore-all");
        for (var result : List.of(detail, compare, whitespace)) {
            var rows = result.path("changes");
            require(rows.size() == 6, "Expected each exact Git path in the attributed comparison");
            for (var file : rows) {
                String path = file.path("path").asText();
                if (binary.contains(path)) {
                    require(file.path("status").asText().equals("BINARY") && file.path("patch").asText().isEmpty()
                                    && !file.has("lineStats") && !file.has("hunks"),
                            "The comparison must honor the captured native binary diff attributes for " + path);
                } else {
                    require(file.path("status").asText().equals("TEXT") && file.path("patch").asText().contains("+after attributed change"),
                            "A named driver or explicit text override lost its text hunk for " + path);
                }
            }
        }
        var scoped = revisionJson(comparisonQuery(attributeDiffBase, attributeDiffHead, "merge-base") + "&path=docs%2Fpayload.opaque");
        require(scoped.path("changes").size() == 1 && scoped.path("changes").get(0).path("status").asText().equals("BINARY"),
                "The scoped comparison bypassed the captured binary attribute");
    }

    @Then("both downloads reconstruct the base and head Git trees")
    public void applyAttributedDiffs() throws Exception {
        String commit = readBinaryCommitAttachment(attributeDiffHead, attributeDiffBase);
        var comparison = revisionJson(comparisonQuery(attributeDiffBase, attributeDiffHead, "direct"));
        var attachments = List.of(commit, comparison.path("downloadPatch").asText());
        for (int index = 0; index < attachments.size(); index++) {
            String content = attachments.get(index);
            require(content.lines().filter("GIT binary patch"::equals).count() == 4, "The patch lost native binary change records");
            Path patch = Files.writeString(directory.resolve("attributed-diff-" + index + ".diff"), content);
            applyAndReverseComparisonPatch(patch, attributeDiffBase, attributeDiffHead, "attributed-" + index);
        }
    }

    @Then("a root commit and later file window retain their captured binary attributes")
    public void keepAttributedRootsAndFilePages() throws Exception {
        var root = inspection(attributeDiffRoot, null);
        require(java.util.stream.StreamSupport.stream(root.path("changes").spliterator(), false).anyMatch(row ->
                        row.path("path").asText().equals("docs/legacy.dat") && row.path("status").asText().equals("BINARY")),
                "A root comparison lost the committed binary classification");
        String query = comparisonQuery(attributeDiffHead, attributeDiffPaged, "direct");
        var first = revisionJson(query);
        var second = revisionJson(query + "&filePage=2");
        require(first.path("nextFilePage").asInt() == 2 && second.path("filePage").asInt() == 2
                && second.path("changes").size() == 2
                && second.path("changes").get(1).path("path").asText().equals("docs/z-last.dat")
                && second.path("changes").get(1).path("status").asText().equals("BINARY"),
                "The later file page lost the binary classification");
        String patch = first.path("downloadPatch").asText();
        require(patch.contains("GIT binary patch") && patch.equals(second.path("downloadPatch").asText()),
                "The complete download depends on the displayed file page");
    }

    @Then("the development browser renders the pinned binary changes after the attributes move")
    public void renderAttributedDiffs() throws Exception {
        String repository = origin + "/#/repositories/" + repositoryId;
        browser.navigate(repository + "/commits/" + attributeDiffHead + "/parents/" + attributeDiffBase);
        browser.waitForText("Binary content");
        browser.waitForText("+after attributed change");
        browser.setViewport(390, 844, true);
        browser.navigate(repository + "/compare/" + attributeDiffBase + "/" + attributeDiffHead + "/direct");
        browser.waitForText("Binary content");
        browser.waitForText("Download diff");
        browser.reload();
        browser.waitForText("Binary content");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The attributed comparison exceeds the mobile viewport");
    }

    @Then("revoked repository READ prevents the attributed comparison and download")
    public void denyAttributedDiffs() throws Exception {
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(comparisonQuery(attributeDiffBase, attributeDiffHead, "direct"), 403);
        assertRevisionFailure(binaryCommitPatchPath(attributeDiffHead, attributeDiffBase), 403);
    }

    @Then("the all-source copy view matches native Git and offers the complete reversible patch")
    public void compareWithUnchangedCopySources() throws Exception {
        Path seed = directory.resolve("revision-seed");
        var nativeCopies = runAt(List.of("git", "diff", "--name-status", "-C60%", "--find-copies-harder",
                "--diff-filter=CR", copyComparisonBase, copyComparisonHead), gitEnvironment(), seed).lines().toList();
        require(nativeCopies.contains("C100\tz-unchanged.txt\tzz-unchanged-source.txt"),
                "Native Git must identify the unchanged source and its copied destination");
        for (String method : List.of("direct", "merge-base")) {
            String query = comparisonQuery(copyComparisonBase, copyComparisonHead, method);
            var first = revisionJson(query + "&copies=all");
            var second = revisionJson(query + "&copies=all&filePage=2");
            require("all".equals(first.path("copies").asText()) && "all".equals(second.path("copies").asText())
                    && !first.has("copyDetectionLimited") && first.path("changedFilesTotal").asInt() == 37,
                    "The comparison must expose the native all-source copy selection");
            var shown = new java.util.ArrayList<String>();
            for (var page : List.of(first, second)) {
                for (var item : page.path("changes")) {
                    String prefix = switch (item.path("change").asText()) {
                        case "COPY" -> "C";
                        case "RENAME" -> "R";
                        default -> "";
                    };
                    if (!prefix.isEmpty()) {
                        shown.add(String.format(java.util.Locale.ROOT, "%s%03d\t%s\t%s", prefix, item.path("similarity").asInt(),
                                item.path("oldPath").asText(), item.path("path").asText()));
                    }
                }
            }
            require(shown.equals(nativeCopies), "The captured copy pairs differ from Git: " + shown + " versus " + nativeCopies);
            String patch = first.path("downloadPatch").asText();
            require(!patch.isEmpty() && patch.equals(second.path("downloadPatch").asText())
                            && patch.equals(revisionJson(query).path("downloadPatch").asText()),
                    "Copy presentation changed the complete patch");
            Path attachment = Files.writeString(directory.resolve("all-copies-" + method + ".diff"), patch);
            applyAndReverseComparisonPatch(attachment, copyComparisonBase, copyComparisonHead, "all-copies-" + method);
        }
        String query = comparisonQuery(copyComparisonBase, copyComparisonHead, "direct");
        var scoped = revisionJson(query + "&copies=all&path=zz-unchanged-source.txt");
        require(scoped.path("changes").size() == 1 && scoped.path("changes").get(0).path("change").asText().equals("ADD"),
                "The native literal path scope must govern both sides of copy detection");
        assertRevisionFailure(query + "&copies=all&copies=detect", 400);
    }

    @Then("an edited copy can be found when the scoped comparison only adds its destination")
    public void detectEditedCopyFromUnchangedSource() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path folder = Files.createDirectory(seed.resolve("unchanged-copy-scope"));
        String original = java.util.stream.IntStream.range(0, 24)
                .mapToObj(index -> "Uniquely scoped source line " + index + " remains in the original file.\n")
                .collect(java.util.stream.Collectors.joining());
        Files.writeString(folder.resolve("original.txt"), original);
        String base = commitComparisonFixture(seed, "Record an unchanged source in a new scope");
        Files.writeString(folder.resolve("edited.txt"), original.replace("source line 11", "edited line 11"));
        String head = commitComparisonFixture(seed, "Add one edited copy in the selected scope");
        updateComparisonBranch(head);
        OpeningReviewJourney.finishHostedFixture(hostedRepository());

        String nativePair = runAt(List.of("git", "diff", "-C60%", "--find-copies-harder", "--name-status",
                base, head, "--", "unchanged-copy-scope"), gitEnvironment(), seed).strip();
        String[] fields = nativePair.split("\t");
        require(fields.length == 3 && fields[0].startsWith("C") && !fields[0].equals("C100"),
                "Native Git must detect an edited copy under the selected directory scope");
        var result = revisionJson(comparisonQuery(base, head, "direct") + "&copies=all&path=unchanged-copy-scope");
        var changes = result.path("changes");
        var copy = changes.get(0);
        require(changes.size() == 1 && copy.path("change").asText().equals("COPY")
                && copy.path("oldPath").asText().equals(fields[1]) && copy.path("path").asText().equals(fields[2])
                && copy.path("similarity").asInt() == Integer.parseInt(fields[0].substring(1))
                && copy.path("patch").asText().contains("+Uniquely scoped edited line 11"),
                "A comparison with only an addition lost the native edited copy");
        String sourceUrl = copy.path("before").path("_links").path("self").path("href").asText();
        require(URI.create(sourceUrl).getQuery().equals("commitId=" + base + "&path=" + fields[1])
                && get(sourceUrl).statusCode() == 200,
                "The copied row must link to the exact unchanged source in the base tree");
    }

    @Then("the browser preserves unchanged copy sources on the pinned second file page")
    public void restoreUnchangedCopySources() throws Exception {
        String exact = origin + "/#/repositories/" + repositoryId + "/compare/" + copyComparisonBase
                + "/" + copyComparisonHead + "/merge-base/copies";
        browser.setViewport(390, 844, true);
        browser.navigate(exact);
        browser.waitForText("Files 1–32 of 37");
        browser.evaluate("document.querySelector('#compare-copy-all').focus()");
        browser.pressSpace();
        browser.keyboardActivate("document.querySelector('#compare-submit')", "Compare with unchanged copy sources");
        browser.waitForExpression("location.href.endsWith('/copies/all')", "The comparison captures the all-source copy choice");
        browser.keyboardActivate("document.querySelector('[data-comparison-file-page=next]')", "Next unchanged copy page");
        browser.waitForText("Copied · z-unchanged.txt → zz-unchanged-source.txt");
        updateComparisonBranch(copyComparisonBase);
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        browser.reload();
        browser.waitForText("Copied · z-unchanged.txt → zz-unchanged-source.txt");
        require((exact + "/all/files/2").equals(browser.evaluate("location.href"))
                && Boolean.TRUE.equals(browser.evaluate("document.querySelector('#compare-copy-all').checked"
                        + " && document.documentElement.scrollWidth <= innerWidth")),
                "The pinned second file page lost the unchanged source choice after the ref moved");
    }

    @Then("an exhausted unchanged source budget and revoked READ have distinct outcomes")
    public void checkUnchangedCopySourceLimit() throws Exception {
        Path seed = directory.resolve("revision-seed");
        Path sources = Files.createDirectory(seed.resolve("unchanged-copy-budget"));
        for (int index = 0; index < 129; index++) {
            Files.writeString(sources.resolve(index + ".txt"), "Another unchanged source " + index + "\n");
        }
        String base = commitComparisonFixture(seed, "Many unchanged copy candidates");
        Files.copy(seed.resolve("z-unchanged.txt"), seed.resolve("new-copy-destination.txt"));
        String head = commitComparisonFixture(seed, "Copy a single file in the large source tree");
        updateComparisonBranch(head);
        OpeningReviewJourney.finishHostedFixture(hostedRepository());
        String query = comparisonQuery(base, head, "direct");
        var requested = revisionJson(query + "&copies=all");
        var ordinary = revisionJson(query);
        require(requested.path("copyDetectionLimited").asBoolean()
                && requested.path("changes").equals(ordinary.path("changes"))
                && requested.path("downloadPatch").isString()
                && requested.path("downloadPatch").equals(ordinary.path("downloadPatch")),
                "An incomplete source scan claimed a complete copy assessment");
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/compare/" + base + "/" + head + "/direct/copies/all");
        browser.waitForText("Copy detection was limited. Showing the regular comparison.");
        browser.waitForText("Download diff");
        removeCurrentRepositoryReadGrant();
        assertRevisionFailure(query + "&copies=all", 403);
    }

    @When("a later Git commit copies lines from an unchanged file and moves a block within another file")
    public void seedBlameMovement() throws Exception {
        fileBlame = new FileBlameAcceptanceJourney(this, browser, origin, repositoryId, directory.resolve("revision-seed"),
                hostedRepository(), gitEnvironment());
        fileBlame.seedMovement();
    }

    @Then("traced blame matches native Git with and without the captured ignore list")
    public void inspectBlameMovement() throws Exception { fileBlame.verifyMovement(); }

    @Then("the browser restores traced blame after the branch moves and opens the original source line")
    public void restoreBlameMovement() throws Exception { fileBlame.restoreMovement(); }

    @Then("invalid trace options and revoked READ cannot disclose attribution")
    public void denyBlameMovement() throws Exception {
        fileBlame.rejectInvalidMovement();
        removeCurrentRepositoryReadGrant();
        fileBlame.rejectRevokedMovement();
    }

    @When("Git records a whitespace-only revision and a substantive change in a pinned text file")
    public void seedBlameWhitespace() throws Exception {
        fileBlame = new FileBlameAcceptanceJourney(this, browser, origin, repositoryId, directory.resolve("revision-seed"),
                hostedRepository(), gitEnvironment());
        fileBlame.seedWhitespace();
    }

    @Then("ignoring whitespace agrees with native Git for both ignore-list choices and movement tracing")
    public void inspectBlameWhitespace() throws Exception { fileBlame.verifyWhitespace(); }

    @Then("the mobile browser keeps the whitespace choice on the captured window through retry and branch movement")
    public void restoreBlameWhitespace() throws Exception { fileBlame.restoreWhitespace(); }

    @Then("the ordinary mode and the original source link remain available from the selected window")
    public void openBlameWhitespaceSource() throws Exception { fileBlame.checkWhitespaceSource(); }

    @Then("invalid whitespace options and revoked READ disclose no blame lines")
    public void denyBlameWhitespace() throws Exception { fileBlame.denyWhitespace(); }

    @Then("first-parent blame matches native Git and attributes the side branch line to the merge")
    public void inspectFirstParentBlame() throws Exception { fileBlame.verifyFirstParent(); }

    @Then("the browser keeps first-parent blame on the same window after the branch advances")
    public void restoreFirstParentBlame() throws Exception { fileBlame.restoreFirstParent(); }

    @Then("invalid traversal options and revoked READ disclose no blame lines")
    public void denyFirstParentBlame() throws Exception {
        fileBlame.rejectInvalidFirstParent();
        removeCurrentRepositoryReadGrant();
        fileBlame.rejectRevokedFirstParent();
    }

}
