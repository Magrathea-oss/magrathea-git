package works.magrathea.git.acceptance.reqweb003;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryNamespaceRecoveryJourney {
    private static final String PANEL = "[data-repository-read-panel=namespace-context]";
    private static final String REFERENCE = "[data-namespace-context-error-reference]";
    private static final String RETRY = "[data-namespace-context-retry] button";
    private static final String LISTING = "[data-root-entry='README.md']";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String GROUP_API = "/api/groups/";

    private final ReqWeb003CdpBrowser browser;
    private final String origin;
    private final String repository;
    private final String jdbc;
    private final String child;
    private final String root;
    private final String location;

    RepositoryNamespaceRecoveryJourney(ReqWeb003CdpBrowser browser, String origin, String repository, String child,
                                       Path hosted, Path catalog) throws Exception {
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.child = child;
        jdbc = "jdbc:sqlite:" + catalog;
        try (var connection = DriverManager.getConnection(jdbc);
                var lookup = connection.prepareStatement("SELECT parent_group_id FROM namespace_group_catalog WHERE group_id = ?")) {
            lookup.setString(1, child);
            try (var rows = lookup.executeQuery()) {
                require(rows.next(), "The seeded owning group is missing");
                root = rows.getString(1);
            }
        }
        try (var git = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            location = origin + "/#/repositories/" + repository + "/revision/" + git.resolve("refs/heads/main").name() + "/code";
        }
    }

    void failOwningGroup() throws Exception {
        browser.setViewport(390, 844, true);
        failDuringOpen(child);
    }

    void copyReference() {
        browser.allowClipboard(origin);
        Object expected = browser.evaluate(query(REFERENCE + " code") + ".textContent");
        browser.keyboardActivate(query(REFERENCE + " button"), "Copy the namespace error reference");
        browser.waitForExpression(query(REFERENCE + " .copy-status") + "?.textContent==='Copied'", "The namespace copy is announced");
        require(expected.equals(browser.evaluate("navigator.clipboard.readText()")), "The clipboard differs from the logged reference");
    }

    void retryOwningGroup() {
        retry(List.of(child, root), 200);
    }

    void checkFullBreadcrumb() {
        browser.waitForExpression("JSON.stringify([...document.querySelectorAll('#breadcrumbs li')].map(row=>row.textContent.trim()))"
                + "==='[\"Groups\",\"development\",\"testing\",\"sandbox\"]' && !!" + query(crumb(root)) + " && !!" + query(crumb(child))
                + " && !" + query(PANEL) + " && !" + query(REFERENCE)
                + " && document.activeElement===" + query("#repository-page-title"), "The exact breadcrumb chain and workspace focus are restored");
        checkCode();
    }

    void recoverAncestor() throws Exception {
        failDuringOpen(root);
        retry(List.of(root), 200);
        checkFullBreadcrumb();
    }

    void ignoreLateAncestor() throws Exception {
        failDuringOpen(root);
        holdNamespaceRead(GROUP_API + root);
        browser.keyboardActivate(query(RETRY), "Retry the ancestor before moving to another section");
        browser.waitForExpression("typeof window.sendNamespaceFixtureRead==='function'", "The retry is waiting on the selected ancestor");
        checkCode();
        require(Boolean.TRUE.equals(browser.evaluate("!" + query(REFERENCE) + " && !!" + query(PANEL + " [role=status]"))),
                "Pending recovery must replace the obsolete failure and keep the workspace");
        sendHeldRead();
        String next = "#/repositories/" + repository + "/branches";
        browser.evaluate("location.hash=" + js(next));
        browser.waitForExpression("location.hash===" + js(next) + " && !!" + query(".branch-inventory") + " && !!" + query(crumb(root)),
                "The new repository destination has its own verified context");
        Object history = browser.evaluate("history.length");
        deliverHeldRead();
        browser.waitForExpression("window.namespaceFixtureDelivered===true", "The earlier response was released to the application");
        require(Boolean.TRUE.equals(browser.evaluate("location.hash===" + js(next) + " && !!" + query(".branch-inventory")
                + " && !" + query(PANEL) + " && !!" + query(crumb(root)))) && history.equals(browser.evaluate("history.length")),
                "The superseded response changed the newer repository destination");
    }

    void rejectUnavailableAncestor() throws Exception {
        failDuringOpen(root);
        try (var connection = DriverManager.getConnection(jdbc);
                var sql = connection.createStatement();
                var conceal = connection.prepareStatement("DELETE FROM namespace_group_catalog WHERE group_id = ?")) {
            conceal.setString(1, root);
            sql.execute("CREATE TEMP TABLE hidden_ancestor_fixture AS SELECT * FROM namespace_group_catalog WHERE slug = 'development' AND parent_group_id IS NULL");
            require(conceal.executeUpdate() == 1, "The fixture did not hide exactly one ancestor");
            try {
                retry(List.of(root), 404);
                browser.waitForExpression("!!" + query(PANEL + " [role=alert]") + " && !" + query(RETRY) + " && !" + query(REFERENCE)
                        + " && !" + query(crumb(root)) + " && !!" + query(crumb(child)),
                        "The terminal result conceals the unavailable ancestor and clears the old recovery actions");
                checkCode();
            } finally {
                require(sql.executeUpdate("INSERT INTO namespace_group_catalog SELECT * FROM hidden_ancestor_fixture") == 1,
                        "The fixture could not restore the ancestor");
            }
        }
    }

    private void failDuringOpen(String group) throws Exception {
        browser.evaluate("location.hash=" + js("#/repositories/" + repository + "/commits"));
        browser.waitForExpression("!!" + query(".repository-section--commits") + " && !!" + query(crumb(root)), "The preceding destination has confirmed breadcrumb context");
        String request = GROUP_API + group;
        holdNamespaceRead(request);
        var checkpoint = browser.markObservations();
        browser.evaluate("location.href=" + js(location));
        browser.waitForExpression("typeof window.sendNamespaceFixtureRead==='function'", "The precise namespace request is ready");
        var logged = new AtomicReference<ListAppender<ILoggingEvent>>();
        // Restore SQLite before delivering the failed response to the application.
        InternalReadFailure.withMissingNamespaceGroups(jdbc, records -> {
            sendHeldRead();
            browser.waitForExpression("typeof window.deliverNamespaceFixtureRead==='function'", "The real namespace request has completed");
            require(browser.observationsSince(checkpoint).responses().stream()
                    .anyMatch(reply -> request.equals(reply.pathAndQuery()) && reply.status() == 500), "The selected group read did not return HTTP 500");
            require(browser.observationsSince(checkpoint).requests().stream()
                    .anyMatch(read -> request.equals(read.pathAndQuery()) && !read.authorizationPresent()), "The fixture must use the no-login transport");
            logged.set(records);
        });
        deliverHeldRead();
        checkCode();
        require(Boolean.TRUE.equals(browser.evaluate("!" + query(crumb(group))
                + (group.equals(root) ? " && !!" + query(crumb(child)) : " && !" + query(crumb(root))))),
                "The browser must keep only confirmed groups on the trail");
        InternalReadFailure.requireLoggedReference(browser, query(REFERENCE + " code"), logged.get());
        require(Boolean.TRUE.equals(browser.evaluate("!!" + query(RETRY) + " && " + query(PANEL + " [role=alert]")
                + "?.textContent.includes('server log')")), "The affected status must explain recovery and the log reference");
    }

    private void holdNamespaceRead(String request) {
        browser.evaluate("""
                (() => {
                  const expected = %s;
                  const fetch = window.fetch;
                  window.namespaceFixtureDelivered = false;
                  window.fetch = async (input, options) => {
                    const url = new URL(input, location.origin);
                    if (url.pathname + url.search !== expected) return fetch.call(window, input, options);
                    window.fetch = fetch;
                    await new Promise(resolve => { window.sendNamespaceFixtureRead = resolve; });
                    const response = await fetch.call(window, input, options);
                    await new Promise(resolve => { window.deliverNamespaceFixtureRead = resolve; });
                    const json = response.json.bind(response);
                    response.json = async () => {
                      const body = await json();
                      setTimeout(() => { window.namespaceFixtureDelivered = true; }, 0);
                      return body;
                    };
                    return response;
                  };
                })()
                """.formatted(js(request)));
    }

    private void sendHeldRead() {
        browser.evaluate("window.sendNamespaceFixtureRead(); delete window.sendNamespaceFixtureRead;");
    }

    private void deliverHeldRead() {
        browser.waitForExpression("typeof window.deliverNamespaceFixtureRead==='function'", "The held response can be delivered");
        browser.evaluate("window.deliverNamespaceFixtureRead(); delete window.deliverNamespaceFixtureRead;");
    }

    private void retry(List<String> groups, int status) {
        Object history = browser.evaluate("history.length");
        browser.evaluate("window.namespaceFixtureDocument = true");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(query(RETRY), "Retry the namespace context");
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                .anyMatch(reply -> (GROUP_API + groups.getFirst()).equals(reply.pathAndQuery()) && reply.status() == status),
                "The retry reaches the same current namespace read"), "The retry did not reach the expected group");
        browser.waitForExpression("!" + query(REFERENCE), "The failed reference is gone after retry");
        if (status == 200) browser.waitForExpression("!" + query(PANEL), "The authorized namespace context has settled");
        var requests = browser.observationsSince(checkpoint).requests().stream().map(ReqWeb003CdpBrowser.BrowserRequest::pathAndQuery)
                .filter(path -> path.startsWith("/api/")).toList();
        require(requests.equals(groups.stream().map(id -> GROUP_API + id).toList()),
                "Namespace retry changed the requested suffix or reloaded the repository workspace: " + requests);
        require(location.equals(browser.evaluate("location.href")) && history.equals(browser.evaluate("history.length"))
                && Boolean.TRUE.equals(browser.evaluate("window.namespaceFixtureDocument===true")), "Namespace retry changed browser navigation");
    }

    private void checkCode() {
        browser.waitForExpression("location.href===" + js(location) + " && !!" + query(LISTING)
                + " && " + query(".repository-identity") + "?.dataset.repositoryId===" + js(repository),
                "The exact authorized Code listing stays available");
    }

    private static String crumb(String group) { return "#breadcrumbs a[href='#/groups/" + group + "']"; }

    private static String query(String selector) { return "document.querySelector(" + js(selector) + ")"; }

    private static String js(String value) { return JSON.writeValueAsString(value); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
