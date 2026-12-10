package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.ObjectMapper;

/** A real executable, SQLite, Chromium and native Git across packaged runtime replacement. */
public final class PackagedLocalRecoverySteps {
    private static final String OPERATOR = "development.admin";
    private static final String NAME = "recoverable";
    private static final String GROUP = "development/testing/services";
    private static final String ROUTE = GROUP + "/" + NAME;
    private static final String FORM = "document.querySelector('form[aria-label=\"Create repository\"]')";
    private static final String SIGN_IN = "document.querySelector('form[aria-label=\"Sign in\"]')";
    private static final String SENTINEL = "Unavailable hosted storage fixture\n";
    private static final String README = "# <strong>Recovered packaged LOCAL repository</strong>\n";
    private static final String UPDATED_README = "# Published after Code captured its revision\n";
    private static final String MAIN = "refs/heads/main";
    private static final ObjectMapper JSON = new ObjectMapper();

    private HttpClient http = HttpClient.newHttpClient();
    private Path work;
    private Path data;
    private Path executable;
    private Path hosted;
    private Path heldHosted;
    private Path runtimeLog;
    private String operatorId;
    private String secret;
    private String installationId;
    private URI origin;
    private int sshPort;
    private Process runtime;
    private PackagedLocalRecoveryContainer container;
    private String containerId;
    private ReqWeb003CdpBrowser browser;
    private Creation pending;
    private String commit;
    private String updatedCommit;
    private String cloneUrl;
    private ReqWeb003CdpBrowser.ObservationCheckpoint codeLoad;

    @Given("the packaged LOCAL installation has one administrator and an accepted Git key")
    public void startPackagedInstallation() throws Exception {
        prepareInstallation(false, System.getenv("MAGRATHEA_LOCAL_RECOVERY_TEST_IMAGE"));
        launch("original");
        try (var paths = Files.list(hosted)) {
            require(paths.findAny().isEmpty(), "Key enrollment must leave the hosted repository root empty");
        }
        var discovery = get("/api");
        var links = JSON.readTree(discovery.body()).path("_links");
        require(discovery.statusCode() == 200 && links.size() == 2 && links.has("self")
                        && (origin + "/_internal/local-credential-exchange").equals(
                                links.path("urn:magrathea-git:rel:local-credential-exchange").path("href").asText()),
                "The anonymous catalog must advertise only self and the credential exchange");
        require(get("/api/groups").statusCode() == 401, "The packaged catalog must require a LOCAL bearer");
    }

    void prepareInstallation(boolean withReviewSample) throws Exception {
        prepareInstallation(withReviewSample, null);
    }

    void prepareInstallation(boolean withReviewSample, String image) throws Exception {
        work = Files.createTempDirectory("magrathea-packaged-local-recovery-");
        data = Files.createDirectory(work.resolve("data"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        executable = Path.of("../bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar").toRealPath();
        hosted = data.resolve("hosted-repositories");
        heldHosted = work.resolve("held-hosted-repositories");
        secret = UUID.randomUUID().toString();
        installationId = UUID.randomUUID().toString();
        try (var http = reservePort(); var ssh = reservePort()) {
            origin = URI.create((image == null ? "http" : "https") + "://127.0.0.1:" + http.getLocalPort());
            sshPort = ssh.getLocalPort();
        }
        if (image != null) {
            container = new PackagedLocalRecoveryContainer(work, origin, sshPort,
                    (command, input) -> run(command, work, Map.of(), input));
            http = container.prepare(image, executable);
        }
        Path runtimeData = commandDataDirectory(data);
        cli(List.of("local-admin", "init", "--data-dir", runtimeData.toString(), "--username", OPERATOR, "--secret-stdin"),
                secret + "\n");
        try (var connection = readDatabase("identity-access.sqlite");
                var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT principal_id FROM local_principal")) {
            require(rows.next(), "The executable did not initialize a LOCAL administrator");
            operatorId = UUID.fromString(rows.getString(1)).toString();
            require(!rows.next(), "The release fixture requires one administrator");
        }
        if (withReviewSample) {
            cli(List.of("review-sample", "prepare", "--data-dir", runtimeData.toString()), null);
        }
        run(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", work.resolve("client-key").toString()), work, Map.of(), null);
        run(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", data.resolve("host-key").toString()), work, Map.of(), null);
        Files.setPosixFilePermissions(data.resolve("host-key.pub"), PosixFilePermissions.fromString("rw-------"));
        if (container != null) {
            Path mountedPublicKey = Files.copy(work.resolve("client-key.pub"), data.resolve("client-key.pub"));
            Files.setPosixFilePermissions(mountedPublicKey, PosixFilePermissions.fromString("rw-------"));
        }
        String enrolled = cli(List.of("ssh-git", "enroll-local-key", "--data-dir", runtimeData.toString(),
                "--public-key-file", commandPublicKey().toString()), null);
        require(enrolled.lines().filter(line -> line.startsWith("SSH public key enrolled for: ")).toList()
                        .equals(List.of("SSH public key enrolled for: " + operatorId)),
                "The executable must enroll the key for the same immutable LOCAL administrator");
        Files.writeString(work.resolve("known_hosts"), "[127.0.0.1]:" + sshPort + " " + Files.readString(data.resolve("host-key.pub")));
    }

    Path dataDirectory() { return data; }

    String administratorId() { return operatorId; }

    URI origin() { return origin; }

    Path commandDataDirectory(Path installation) {
        return container == null ? installation : PackagedLocalRecoveryContainer.INSTALLATION;
    }

    Path commandPublicKey() {
        return (container == null ? work : PackagedLocalRecoveryContainer.INSTALLATION).resolve("client-key.pub");
    }

    boolean verifiedContainerGeneration() { return containerId != null; }

    Optional<Path> workstationCertificate() {
        return container == null ? Optional.empty() : Optional.of(container.certificate());
    }

    ReqWeb003CdpBrowser launchBrowser() {
        return container == null ? ReqWeb003CdpBrowser.launch() : ReqWeb003CdpBrowser.launch(container.browserEnvironment());
    }

    String sshAddress(String repositoryRoute) { return "ssh://git@127.0.0.1:" + sshPort + "/~/" + repositoryRoute + ".git"; }

    @When("the operator signs in and opens a nested repository creation form")
    public void openNestedCreation() {
        browser = launchBrowser();
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/");
        signIn();
        createGroup("Create root group", "development");
        createGroup("Create subgroup", "testing");
        createGroup("Create subgroup", "services");
        browser.waitForExpression("!!" + FORM, "the admitted nested creation form");
        browser.evaluate("""
                (() => {
                  const request = window.fetch.bind(window);
                  window.creationAttempts = [];
                  window.fetch = async (href, options) => {
                    const url = new URL(href, location.href);
                    if (options?.method !== 'POST' || !url.pathname.endsWith('/repositories')) {
                      return request(href, options);
                    }
                    const attempt = { path: url.pathname, key: new Headers(options.headers).get('Idempotency-Key'),
                      request: options.body };
                    window.creationAttempts.push(attempt);
                    const response = await request(href, options);
                    attempt.status = response.status;
                    attempt.location = response.headers.get('Location');
                    attempt.response = await response.clone().text();
                    return response;
                  };
                })()
                """);
    }

    @Then("browsing the nested catalog on the packaged LOCAL origin shows breadcrumbs and immediate children only")
    public void verifyOneLevelNavigation() {
        browser.waitForExpression("!!document.querySelector('[data-group-route=\"" + GROUP + "\"]')",
                "the nested namespace");
        String breadcrumbs = "Array.from(document.querySelectorAll('[aria-label=\"Context breadcrumbs\"] .crumb'))";
        require(Boolean.TRUE.equals(browser.evaluate(breadcrumbs + ".map(crumb => crumb.textContent.trim()).join('/')"
                        + " === 'Groups/development/testing/services'")), "The namespace breadcrumb lost an ancestor");
        var navigation = browser.markObservations();
        browser.physicalClick(breadcrumbs + ".find(crumb => crumb.textContent.trim() === 'development')",
                "Return to the development group through its breadcrumb");
        browser.waitForExpression("!!document.querySelector('[data-group-route=\"development\"]')", "the root group");
        String items = "Array.from(document.querySelectorAll('.entity-card'))";
        browser.waitForExpression(items + ".some(item => item.querySelector('.entity-title')?.textContent.trim() === 'testing')",
                "the direct child group");
        require(Boolean.TRUE.equals(browser.evaluate(items + ".map(item => item.querySelector('.entity-title').textContent.trim())"
                        + ".join('/') === 'testing'")), "A group page must list its immediate children only");
        openCatalogGroup("testing", "development/testing");
        openCatalogGroup("services", GROUP);
        browser.waitForExpression("!!" + FORM, "the linked nested creation form");
        var requests = browser.observationsSince(navigation).requests().stream()
                .filter(request -> request.pathAndQuery().startsWith("/api/groups/")).toList();
        require(!requests.isEmpty() && requests.stream().allMatch(request -> request.method().equals("GET")
                        && request.authorizationPresent() && request.url().startsWith(origin + "/api/groups/")),
                "Group navigation must use the same-origin protected catalog API");
    }

    private void openCatalogGroup(String name, String route) {
        String link = "Array.from(document.querySelectorAll('a.entity-card--group[data-hal-href]'))"
                + ".find(card => card.querySelector('.entity-title')?.textContent.trim() === '" + name + "')";
        browser.waitForExpression("!!(" + link + ")", "the advertised link to " + name);
        browser.physicalClick(link, "Open " + name + " from its group card");
        browser.waitForExpression("!!document.querySelector('[data-group-route=\"" + route + "\"]')", "group " + route);
    }

    @When("hosted Git storage fails while the operator creates a repository")
    public void failHostedCreation() throws Exception {
        Files.move(hosted, heldHosted);
        Files.writeString(hosted, SENTINEL);
        Files.setPosixFilePermissions(hosted, PosixFilePermissions.fromString("rw-------"));
        browser.evaluate(FORM + ".closest('details').open = true; " + FORM + ".elements.name.value = '" + NAME + "'");
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Create the nested repository");
    }

    @Then("the browser keeps the submitted name and the catalog retains one pending creation")
    public void verifyPendingCreation() throws Exception {
        browser.waitForText("Creation could not be confirmed. Retry with the same name.");
        require(NAME.equals(browser.evaluate(FORM + ".elements.name.value")), "The failed form lost the original name");
        Map<String, Object> attempt = attempt(0);
        require(((Number) attempt.get("status")).intValue() == 500, "Expected the hosted adapter failure");
        String response = (String) attempt.get("response");
        var problem = JSON.readTree(response);
        require(problem.path("type").asText().equals("urn:magrathea-git:problem:internal-error")
                        && problem.path("detail").asText().equals("The request could not be completed.")
                        && !response.contains(data.toString()),
                "The failure must expose a safe problem response");
        String incident = problem.path("instance").asText();
        await(() -> Files.readString(runtimeLog).contains(incident), "the operator record for the returned problem instance");
        pending = snapshot();
        requirePending(pending);
        require(identityMatchesAttempt(pending.identity(), attempt), "The pending command differs from the browser submission");
        require(Files.notExists(heldHosted.resolve(hostedRepository(pending.identity()).getFileName())),
                "The failed provisioning made hosted storage for the pending repository");
    }

    @When("a replacement packaged runtime starts over the same installation with hosted Git storage restored")
    public void replacePackagedProcess() throws Exception {
        long original = runtime.pid();
        stopRuntime(true);
        require(pending.equals(snapshot()), "The pending creation changed after the first process stopped");
        restoreHostedRoot();
        launch("replacement");
        require(runtime.pid() != original, "The process was not replaced");
    }

    @Then("startup completes the same pending repository before another browser request")
    public void verifyAutomaticCompletion() throws Exception {
        await(() -> snapshot().ready()
                        && Files.readString(runtimeLog).contains("VANILLA Repository reconciliation cycle completed with one READY result"),
                "the packaged startup reconciler's READY result");
        requireReady(snapshot());
        require(((Number) browser.evaluate("window.creationAttempts.length")).longValue() == 1,
                "A retry occurred before automatic completion");
        require(git(work, "--git-dir=" + hostedRepository(pending.identity()), "symbolic-ref", "HEAD").equals(MAIN),
                "Native Git did not observe the recovered symbolic default");
        require(git(work, "--git-dir=" + hostedRepository(pending.identity()), "for-each-ref").isEmpty(),
                "The recovered repository does not begin with empty refs");
    }

    @Then("the operator replays the original form and opens the same repository from the refreshed group")
    public void replayOriginalForm() throws Exception {
        require(NAME.equals(browser.evaluate(FORM + ".elements.name.value")), "The form did not retain the submitted name across process replacement");
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Retry the original repository creation");
        browser.waitForExpression("window.creationAttempts[1]?.status === 201", "the retained completion receipt");
        Map<String, Object> replay = attempt(1);
        require(identityMatchesAttempt(pending.identity(), replay), "The retained form changed the original path, key or command");
        var receipt = JSON.readTree((String) replay.get("response"));
        require(receipt.path("repositoryId").asText().equals(pending.identity().repository())
                        && receipt.path("repositoryState").asText().equals("READY")
                        && ("/api/repositories/" + pending.identity().repository()).equals(replay.get("location")),
                "The original command did not return the retained identity");
        requireReady(snapshot());
        String cards = "Array.from(document.querySelectorAll('.entity-card--repository')).filter(card => "
                + "card.querySelector('.entity-title')?.textContent.trim()==='" + NAME + "')";
        browser.waitForExpression(cards + ".length === 1 && " + cards + "[0].hash.startsWith('#/repositories/"
                + pending.identity().repository() + "')", "one recovered repository in the refreshed group");
        browser.physicalClick(cards + "[0]", "Open the recovered repository");
        browser.waitForExpression("location.hash.startsWith('#/repositories/" + pending.identity().repository() + "')",
                "the recovered repository URL");
    }

    @When("the administrator signs in again and pushes through the recovered SSH address")
    public void pushThroughRecoveredAddress() throws Exception {
        browser.reload();
        signIn();
        browser.waitForExpression("!!document.querySelector('.planned-toolbar-scroll')", "the mobile repository toolbar");
        browser.waitForExpression("!!document.querySelector('.repository-clone summary')"
                        + " && !!document.querySelector('[data-onboarding-state=\"empty\"]')", "the recovered empty Code page");
        browser.evaluate("document.querySelector('.repository-clone summary').scrollIntoView({block:'nearest', inline:'nearest'})");
        browser.physicalClick("document.querySelector('.repository-clone summary')", "Open the recovered Code menu");
        browser.waitForExpression("document.querySelector('.repository-clone')?.open && !document.querySelector('.clone-panel')?.hidden",
                "the visible recovered SSH address");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth === document.documentElement.clientWidth")),
                "The mobile Code toolbar must scroll within the page without widening the page");
        cloneUrl = String.valueOf(browser.evaluate("document.querySelector('.clone-url').value"));
        require(cloneUrl.equals("ssh://git@127.0.0.1:" + sshPort + "/~/" + ROUTE + ".git"),
                "Recovered Code did not advertise the same hosted SSH route");
        git(work, "-c", "init.defaultBranch=client-default", "clone", cloneUrl, "writer");
        Path writer = work.resolve("writer");
        require(git(writer, "symbolic-ref", "HEAD").equals(MAIN), "Native clone did not open the recovered branch");
        Files.writeString(writer.resolve("README.md"), README);
        git(writer, "add", "README.md");
        git(writer, "commit", "--quiet", "-m", "Verify native Git after creation recovery");
        commit = git(writer, "rev-parse", "HEAD");
        git(writer, "push", "origin", "HEAD:" + MAIN);
    }

    @Then("the browser and a fresh native Git clone show the exact published commit")
    public void verifyRecoveredGit() throws Exception {
        git(work, "clone", cloneUrl, "reader");
        Path reader = work.resolve("reader");
        require(git(reader, "rev-parse", "HEAD").equals(commit) && Files.readString(reader.resolve("README.md")).equals(README),
                "Fresh Git clone did not receive the pushed object and README bytes");
        browser.evaluate("location.hash = '#/repositories/" + pending.identity().repository() + "/commits'");
        browser.waitForExpression("!!document.querySelector('[data-history-commit=\"" + commit + "\"]')",
                "the exact recovered commit in history");
        browser.evaluate("location.hash = '#/repositories/" + pending.identity().repository() + "/code'");
        browser.waitForExpression("!!document.querySelector('.repository-readme-content')", "the recovered repository's README");
        require(README.equals(browser.evaluate("document.querySelector('.repository-readme-content').textContent")),
                "Code did not show the same README bytes as native Git");
        require(Boolean.TRUE.equals(browser.evaluate("localStorage.length===0 && sessionStorage.length===0 && !document.cookie")),
                "LOCAL recovery persisted browser credentials");
        requireReady(snapshot());
    }

    @When("native Git advances the default branch after Code captures its commit")
    public void advanceDefaultAfterCapture() throws Exception {
        String repository = pending.identity().repository();
        browser.evaluate("location.hash = '#/repositories/" + repository + "/commits'");
        browser.waitForExpression("!!document.querySelector('[data-history-commit=\"" + commit + "\"]')",
                "the original commit before the branch advances");
        codeLoad = browser.markObservations();
        browser.evaluate("""
                (() => {
                  const base = '/api/repositories/%s/';
                  const request = window.fetch;
                  window.capturedPages = {};
                  window.restoreCodeFetch = () => { window.fetch = request };
                  window.fetch = async (href, options) => {
                    const response = await request(href, options);
                    const path = new URL(href, location.href).pathname;
                    if (path === base + 'refs' && response.ok && !window.resumeCode) {
                      const refs = await response.clone().json();
                      window.capturedDefault = refs.defaultBranch?.fullCommitOid;
                      await new Promise(resolve => { window.resumeCode = resolve });
                    } else if (response.ok && (path === base + 'tree' || path === base + 'commits')) {
                      window.capturedPages[path.slice(base.length)] = await response.clone().json();
                    } else if (response.ok && path === base.slice(0, -1)) {
                      window.capturedPages.links = (await response.clone().json())._links;
                    }
                    return response;
                  };
                  location.hash = '#/repositories/%s/code';
                })()
                """.formatted(repository, repository));
        browser.waitForExpression("typeof window.resumeCode === 'function'", "the real captured ref response");
        require(commit.equals(browser.evaluate("window.capturedDefault")), "Code did not capture the original Git ref");
        Path writer = work.resolve("writer");
        Files.writeString(writer.resolve("README.md"), UPDATED_README);
        Files.writeString(writer.resolve("new-entry.txt"), "Introduced by the newer native commit\n");
        git(writer, "add", "README.md", "new-entry.txt");
        git(writer, "commit", "--quiet", "-m", "Advance the native default branch");
        updatedCommit = git(writer, "rev-parse", "HEAD");
        git(writer, "push", "origin", "HEAD:" + MAIN);
        require(git(work, "ls-remote", cloneUrl, MAIN).equals(updatedCommit + "\t" + MAIN),
                "The external Git client must see the newer default ref before Code reads its snapshot");
        browser.evaluate("window.resumeCode()");
    }

    @Then("Code displays the captured tree, plain-text README and latest commit using bounded reads")
    public void verifyCapturedSnapshot() {
        verifySnapshot(commit, README, false, codeLoad);
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const { tree, commits } = window.capturedPages;
                  const bounded = (page, rows) => Array.isArray(rows) && Number.isSafeInteger(page?.limit)
                    && page.limit > 0 && rows.length <= page.limit && page.complete === true && page.truncated === false;
                  return tree?.commitId === window.capturedDefault && commits?.capturedTip === window.capturedDefault
                    && bounded(tree.page, tree.entries) && bounded(commits.page, commits.commits)
                    && commits.commits.length === 1 && commits.commits[0].objectId === window.capturedDefault;
                })()
                """)), "The actual Code tree and history responses must be bounded pages for the original commit");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const relations = Object.keys(window.capturedPages.links ?? {});
                  return relations.includes('urn:magrathea-git:rel:code-tree') && relations.includes('urn:magrathea-git:rel:commits')
                    && !relations.some(relation => /pull-requests|review-activity|policy|governance/.test(relation));
                })()
                """)), "Repository HAL must advertise Git reads and omit unavailable Code Review navigation");
        browser.evaluate("window.restoreCodeFetch()");
    }

    @Then("a fresh Code visit shows the new native Git snapshot without advertising Code Review before a review grant")
    public void verifyFreshSnapshot() throws Exception {
        var freshView = browser.markObservations();
        browser.reload();
        browser.waitForExpression("!!" + SIGN_IN + " && !document.querySelector('.repository-readme-content')",
                "credential loss and concealed Code on reload");
        signIn();
        verifySnapshot(updatedCommit, UPDATED_README, true, freshView);
        require(Boolean.TRUE.equals(browser.evaluate("localStorage.length===0 && sessionStorage.length===0 && !document.cookie"
                        + " && !document.querySelector('a[href*=\"/pull-requests\"], a[href*=\"/policy\"], a[href*=\"/governance\"]')")),
                "VANILLA Code must omit active review and policy links and keep LOCAL credentials ephemeral");
        requireReady(snapshot());
    }

    private void verifySnapshot(String oid, String expectedReadme, boolean newer,
            ReqWeb003CdpBrowser.ObservationCheckpoint load) {
        String latest = "document.querySelector('[data-latest-commit=\"" + oid + "\"]')";
        String readme = "document.querySelector('.repository-readme-content')";
        browser.waitForExpression("!!" + latest + " && !!" + readme, "Code snapshot " + oid);
        require(expectedReadme.equals(browser.evaluate(readme + ".textContent"))
                        && Boolean.TRUE.equals(browser.evaluate("!" + readme + ".querySelector('strong')")),
                "README must show the exact Git text with literal markup");
        var expectedEntries = newer ? List.of("README.md", "new-entry.txt") : List.of("README.md");
        require(expectedEntries.equals(browser.evaluate("Array.from(document.querySelectorAll('[data-root-entry]'))"
                        + ".map(entry => entry.dataset.rootEntry)")), "Code's tree did not match the captured Git commit");
        var observed = browser.observationsSince(load);
        String base = "/api/repositories/" + pending.identity().repository() + "/";
        for (String resource : List.of("tree", "file", "commits")) {
            String path = base + resource;
            var calls = observed.requests().stream().filter(request -> URI.create(request.url()).getPath().equals(path)).toList();
            require(!calls.isEmpty() && calls.stream().allMatch(request -> request.authorizationPresent()
                            && request.url().startsWith(origin + path + "?")
                            && List.of(URI.create(request.url()).getQuery().split("&")).contains("commitId=" + oid)),
                    "The protected " + resource + " read must request the captured Git commit");
        }
        var unavailableRequests = observed.requests().stream().map(ReqWeb003CdpBrowser.BrowserRequest::pathAndQuery)
                .filter(path -> path.startsWith(base + "pull-requests") || path.startsWith(base + "review-activity")
                        || path.startsWith(base + "policy") || path.startsWith(base + "governance")).toList();
        require(unavailableRequests.isEmpty(), "Code requested unavailable capabilities: " + unavailableRequests);
    }

    private void signIn() {
        signIn(browser);
    }

    void signIn(ReqWeb003CdpBrowser page) {
        page.waitForExpression("!!" + SIGN_IN, "the advertised LOCAL sign-in form");
        page.evaluate(SIGN_IN + ".elements.username.value='" + OPERATOR + "'; "
                + SIGN_IN + ".elements.secret.value='" + secret + "'");
        page.keyboardActivate(SIGN_IN + ".querySelector('button[type=submit]')", "Submit the installed LOCAL credential");
    }

    private void createGroup(String label, String slug) {
        String form = "document.querySelector('form[aria-label=\"" + label + "\"]')";
        browser.waitForExpression("!!" + form, label);
        browser.evaluate(form + ".closest('details').open = true; " + form + ".elements.slug.value='" + slug + "'");
        browser.physicalClick(form + ".querySelector('button[type=submit]')", label);
        String card = "Array.from(document.querySelectorAll('.entity-card')).find(card => "
                + "card.querySelector('.entity-title')?.textContent.trim()==='" + slug + "')";
        browser.waitForExpression("!!(" + card + ")", "the created group " + slug);
        browser.physicalClick(card, "Open " + slug);
    }

    private Map<String, Object> attempt(int index) {
        browser.waitForExpression("window.creationAttempts[" + index + "]?.response !== undefined", "the live creation response");
        return browser.evaluateMap("window.creationAttempts[" + index + "]");
    }

    private static boolean identityMatchesAttempt(Identity identity, Map<String, Object> attempt) {
        return identity.key().equals(attempt.get("key"))
                && ("/api/groups/" + identity.parent() + "/repositories").equals(attempt.get("path"))
                && ("{\"name\":\"" + NAME + "\"}").equals(attempt.get("request"));
    }

    private Creation snapshot() throws Exception {
        try (var connection = readDatabase("namespace-catalog.sqlite");
                var query = connection.prepareStatement("""
                    SELECT r.repository_id, r.parent_group_id, w.idempotency_key, w.principal_id,
                           w.request_fingerprint, w.canonical_route, r.repository_state,
                           w.status, w.revision, w.result_repository_state, w.blocked_reason
                    FROM namespace_repository_catalog r
                    JOIN vanilla_repository_creation_wal w ON w.repository_id = r.repository_id
                    JOIN namespace_group_catalog g ON g.group_id = r.parent_group_id
                    WHERE r.repository_name = ? AND r.repository_kind = 'VANILLA'
                      AND g.canonical_route = ? AND w.parent_group_id = r.parent_group_id
                      AND w.repository_name = r.repository_name AND w.repository_kind = r.repository_kind
                      AND w.contract_version = 1
                    """)) {
            query.setString(1, NAME);
            query.setString(2, GROUP);
            try (var rows = query.executeQuery()) {
                require(rows.next(), "The browser creation does not have a durable catalog identity and WAL");
                var identity = new Identity(rows.getString(1), rows.getString(2), rows.getString(3),
                        rows.getString(4), rows.getString(5), rows.getString(6));
                var result = new Creation(identity, rows.getString(7), rows.getString(8),
                        rows.getInt(9), rows.getString(10), rows.getString(11));
                require(operatorId.equals(identity.principal()) && ROUTE.equals(identity.route()) && !rows.next(),
                        "Expected a unique WAL and catalog identity for the existing LOCAL administrator");
                checkReservationAndGrants(connection, identity);
                return result;
            }
        }
    }

    private static void checkReservationAndGrants(java.sql.Connection connection, Identity identity) throws Exception {
        try (var query = connection.prepareStatement("""
                SELECT owner_type, owner_id FROM namespace_stable_sibling_reservation
                WHERE parent_group_id = ? AND admitted_name = ?
                """)) {
            query.setString(1, identity.parent());
            query.setString(2, NAME);
            try (var rows = query.executeQuery()) {
                require(rows.next() && "REPOSITORY".equals(rows.getString(1))
                                && identity.repository().equals(rows.getString(2)) && !rows.next(),
                        "The stable sibling reservation must belong to the exact repository");
            }
        }
        try (var query = connection.prepareStatement("""
                SELECT principal_id, permission FROM current_repository_permission_grant
                WHERE repository_id = ? ORDER BY permission
                """)) {
            query.setString(1, identity.repository());
            try (var rows = query.executeQuery()) {
                for (String permission : List.of("REPOSITORY_PUSH", "REPOSITORY_READ")) {
                    require(rows.next() && identity.principal().equals(rows.getString(1))
                                    && permission.equals(rows.getString(2)),
                            "The exact creator grant pair must survive the failure and restart");
                }
                require(!rows.next(), "Creation added a second grant pair");
            }
        }
    }

    private static void requirePending(Creation creation) {
        require(creation.state().equals("RECOVERY_REQUIRED") && creation.walStatus().equals("INTENT")
                        && creation.result().equals("RECOVERY_REQUIRED") && creation.revision() == 1
                        && creation.blockedReason() == null,
                "The failed attempt must retain a recoverable revision-one intent");
    }

    private void requireReady(Creation creation) {
        require(creation.identity().equals(pending.identity()) && creation.ready() && creation.blockedReason() == null,
                "Startup and retry must retain the original UUID, request facts and completed WAL");
    }

    private record Creation(Identity identity, String state, String walStatus, int revision, String result, String blockedReason) {
        boolean ready() {
            return "READY".equals(state) && "COMPLETED".equals(walStatus) && revision == 2 && "READY".equals(result);
        }
    }

    private record Identity(String repository, String parent, String key, String principal, String fingerprint, String route) {}

    private java.sql.Connection readDatabase(String name) throws Exception {
        return DriverManager.getConnection("jdbc:sqlite:" + data.resolve(name).toUri() + "?mode=ro");
    }

    private Path hostedRepository(Identity identity) {
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(identity.repository().getBytes(StandardCharsets.UTF_8));
        return hosted.resolve(encoded + ".git");
    }

    private void launch(String generation) throws Exception {
        launch(generation, data);
    }

    void launch(String generation, Path installation) throws Exception {
        launch(generation, installation, false);
    }

    void launchOpen(String generation, Path installation) throws Exception {
        launch(generation, installation, true);
    }

    private void launch(String generation, Path installation, boolean open) throws Exception {
        runtimeLog = work.resolve(generation + ".log");
        var command = new ArrayList<>(container == null
                ? directCommand(installation, open) : container.launchCommand(installation, installationId, open));
        if (open) {
            command.add("--magrathea.open-access.enabled=true");
            command.add("--magrathea.open-access.single-operator-acknowledged=true");
        }
        for (var entry : Map.of("local-authentication", List.of("sqlite", "credential-verification", "signing"),
                "ssh-git", List.of("request", "upload-pack", "receive-pack")).entrySet()) {
            for (String capacity : entry.getValue()) {
                String property = "--magrathea." + entry.getKey() + "." + capacity;
                command.add(property + ".thread-cap=1");
                command.add(property + ".queue-cap=16");
            }
        }
        runtime = new ProcessBuilder(command).directory(work.toFile()).redirectErrorStream(true)
                .redirectOutput(runtimeLog.toFile()).start();
        runtime.getOutputStream().close();
        await(() -> {
            try {
                return get("/api").statusCode() == 200
                        && Files.readString(runtimeLog).contains("SSH Git host key for 127.0.0.1");
            } catch (IOException starting) {
                return false;
            }
        }, "both packaged listeners");
        if (container != null) {
            String replacement = container.verifyRunning(installation);
            require(!replacement.equals(containerId), "The OCI container was not replaced");
            containerId = replacement;
        }
    }

    private List<String> directCommand(Path installation, boolean open) {
        return packagedCommand(List.of(
                "--server.address=127.0.0.1", "--server.port=" + origin.getPort(),
                "--magrathea.local-authentication.enabled=" + !open, "--magrathea.local-authentication.mode=LOCAL",
                "--magrathea.local-authentication.public-origin=" + origin,
                "--magrathea.local-authentication.data-directory=" + installation,
                "--magrathea.local-authentication.installation-id=" + installationId,
                "--magrathea.ssh-git.enabled=true", "--magrathea.ssh-git.data-directory=" + installation,
                "--magrathea.ssh-git.bind-host=127.0.0.1", "--magrathea.ssh-git.bind-port=" + sshPort,
                "--magrathea.ssh-git.advertised-host=127.0.0.1", "--magrathea.ssh-git.advertised-port=" + sshPort,
                "--magrathea.ssh-git.host-key-path=" + installation.resolve("host-key")));
    }

    void stopRuntime() throws Exception {
        stopRuntime(false);
    }

    private void stopRuntime(boolean abrupt) throws Exception {
        if (container != null) container.stop(abrupt);
        else if (abrupt) runtime.destroyForcibly();
        else runtime.destroy();
        require(runtime.waitFor(20, TimeUnit.SECONDS), "The packaged runtime did not exit");
    }

    String authenticate() throws Exception {
        var response = request("/_internal/local-credential-exchange", null, null,
                JSON.writeValueAsString(Map.of("username", OPERATOR, "secret", secret)));
        require(response.statusCode() == 200, "LOCAL credential exchange failed after startup");
        var document = JSON.readTree(response.body());
        require("Bearer".equals(document.path("token_type").asText()), "LOCAL returned an invalid credential type");
        return document.required("access_token").asText();
    }

    HttpResponse<String> request(String resource, String bearer, String key, String json) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(resource)).timeout(Duration.ofSeconds(15));
        if (bearer != null) request.header("Authorization", "Bearer " + bearer);
        if (key != null) request.header("Idempotency-Key", key);
        if (json != null) {
            request.header("Content-Type", "application/json").header("Origin", origin.toString())
                    .POST(HttpRequest.BodyPublishers.ofString(json));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> put(String resource, String bearer, String json) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(resource)).timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + bearer)
                .header("Content-Type", "application/json").header("Origin", origin.toString())
                .PUT(HttpRequest.BodyPublishers.ofString(json)).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String resource) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(origin.resolve(resource)).timeout(Duration.ofSeconds(2)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @FunctionalInterface
    private interface Condition { boolean satisfied() throws Exception; }

    private void await(Condition condition, String description) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(25).toNanos();
        while (System.nanoTime() < deadline && runtime.isAlive()) {
            if (condition.satisfied()) return;
            Thread.sleep(100);
        }
        throw new AssertionError("Timed out waiting for " + description + ". Runtime log: " + runtimeLog);
    }

    String cli(List<String> arguments, String input) throws Exception {
        return cli(data, arguments, input);
    }

    String cli(Path installation, List<String> arguments, String input) throws Exception {
        if (container != null) return container.offline(installation, arguments, input);
        return workstationCli(arguments, input);
    }

    String workstationCli(List<String> arguments, String input) throws Exception {
        return run(packagedCommand(arguments), work, Map.of(), input);
    }

    String rejectedCli(List<String> arguments, int expectedExit) throws Exception {
        return run(packagedCommand(arguments), work, Map.of(), null, expectedExit);
    }

    private ArrayList<String> packagedCommand(List<String> arguments) {
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar", executable.toString()));
        command.addAll(arguments);
        return command;
    }

    String git(Path directory, String... arguments) throws Exception {
        return git(directory, 0, arguments);
    }

    String git(Path directory, int expectedExit, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return run(command, directory, gitEnvironment(), null, expectedExit);
    }

    Map<String, String> gitEnvironment() {
        return Map.of(
                "GIT_SSH_COMMAND", "ssh -F /dev/null -o BatchMode=yes -o IdentitiesOnly=yes"
                        + " -o GlobalKnownHostsFile=/dev/null -o StrictHostKeyChecking=yes -o UpdateHostKeys=no"
                        + " -o UserKnownHostsFile=" + work.resolve("known_hosts") + " -i " + work.resolve("client-key"),
                "GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1",
                "GIT_AUTHOR_NAME", "LOCAL operator", "GIT_AUTHOR_EMAIL", "operator@example.test",
                "GIT_COMMITTER_NAME", "LOCAL operator", "GIT_COMMITTER_EMAIL", "operator@example.test");
    }

    String run(List<String> command, Path directory, Map<String, String> environment, String input) throws Exception {
        return run(command, directory, environment, input, 0);
    }

    private String run(List<String> command, Path directory, Map<String, String> environment,
            String input, int expectedExit) throws Exception {
        Path output = Files.createTempFile(work, "command-", ".log");
        var builder = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true)
                .redirectOutput(output.toFile());
        builder.environment().putAll(environment);
        var process = builder.start();
        try {
            try (var stdin = process.getOutputStream()) {
                if (input != null) stdin.write(input.getBytes(StandardCharsets.UTF_8));
            }
            require(process.waitFor(35, TimeUnit.SECONDS), "Command timed out: " + command.getFirst());
            String text = Files.readString(output).strip();
            require(process.exitValue() == expectedExit, "Unexpected command exit: " + command.getFirst() + "\n" + text);
            return text;
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private void restoreHostedRoot() throws IOException {
        require(Files.isRegularFile(hosted) && Files.readString(hosted).equals(SENTINEL),
                "The hosted storage fixture was changed unexpectedly");
        Files.delete(hosted);
        Files.move(heldHosted, hosted);
    }

    @After("@REQ-WEB-284")
    public void cleanUp() throws Exception {
        try (var deployment = container) {
            if (browser != null) browser.close();
        } finally {
            if (runtime != null && runtime.isAlive()) {
                runtime.destroy();
                if (!runtime.waitFor(15, TimeUnit.SECONDS)) runtime.destroyForcibly().waitFor();
            }
            if (heldHosted != null && Files.exists(heldHosted)) restoreHostedRoot();
        }
    }

    private static ServerSocket reservePort() throws IOException {
        return new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
