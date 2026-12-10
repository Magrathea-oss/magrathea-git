package works.magrathea.git.acceptance.reqweb003;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;
import java.util.UUID;
import org.eclipse.jgit.api.Git;
import tools.jackson.databind.json.JsonMapper;

final class NestedRepositoryCreationJourney {
    private static final String GROUP_ROUTE = "development/testing/security";
    private static final String FORM = "document.querySelector('form[aria-label=\"Create repository\"]')";
    private static final String NAME = FORM + ".querySelector('input')";
    private static final String SUBMIT = FORM + ".querySelector('button[type=submit]')";
    private final ReqWeb003CdpBrowser browser;
    private final Path data;
    private final JsonMapper json = JsonMapper.builder().build();
    private Map<String, Object> firstCreation;
    private int retryIndex = 1;
    private long postsBeforeReload;
    private String repositoryId;

    NestedRepositoryCreationJourney(ReqWeb003CdpBrowser browser, Path data) {
        this.browser = browser;
        this.data = data;
    }

    void loseBody() {
        submitFirstCreation(null);
    }

    void receiveDifferentParent(String differentParent) {
        submitFirstCreation(UUID.fromString(differentParent));
    }

    private void submitFirstCreation(UUID differentParent) {
        browser.waitForExpression("!!" + FORM, "The nested collection offers repository creation");
        observeRequests(differentParent, true);
        browser.evaluate(FORM + ".closest('details').open = true; " + NAME + ".value = 'key-service'");
        browser.keyboardActivate(SUBMIT, "Create the repository in the nested collection");
        browser.waitForExpression("window.nestedCreationRequests.length === 1", "The first creation reached the catalog");
    }

    private void observeRequests(UUID differentParent, boolean interruptFirst) {
        browser.evaluate("""
                (() => {
                  const differentParent = %s;
                  const interruptFirst = %s;
                  const fetch = window.fetch.bind(window);
                  window.nestedCreationRequests = [];
                  window.fetch = async (href, init) => {
                    const response = await fetch(href, init);
                    if (init?.method !== 'POST' || !new URL(href, location.href).pathname.endsWith('/repositories')) {
                      return response;
                    }
                    const record = { href: String(href), key: new Headers(init.headers).get('Idempotency-Key'),
                      location: response.headers.get('Location'), mediaType: response.headers.get('Content-Type'),
                      request: init.body, status: response.status, body: await response.clone().text() };
                    window.nestedCreationRequests.push(record);
                    if (!interruptFirst || window.nestedCreationRequests.length !== 1) return response;
                    if (differentParent) {
                      const receipt = JSON.parse(record.body);
                      receipt.parentGroupId = differentParent;
                      return new Response(JSON.stringify(receipt), { status: response.status, headers: response.headers });
                    }
                    const lostBody = new ReadableStream({ start(controller) { controller.error(new TypeError('Lost creation response body')); } });
                    return new Response(lostBody, { status: response.status, headers: response.headers });
                  };
                })()
                """.formatted(differentParent == null ? "null" : "'" + differentParent + "'", interruptFirst));
    }

    void verifyUnconfirmed() throws Exception {
        firstCreation = request(0);
        repositoryId = checkReceipt(firstCreation);
        checkStore();
        browser.waitForText("Creation could not be confirmed. Retry with the same name.");
        require("key-service".equals(browser.evaluate(NAME + ".value")),
                "The nested form discarded the repository name before creation was confirmed");
    }

    void retry() {
        browser.keyboardActivate(SUBMIT, "Retry the same nested repository creation");
        browser.waitForExpression("window.nestedCreationRequests.length === " + (retryIndex + 1), "The exact retry reached the catalog");
    }

    void verifyOtherGroup(String address) {
        String original = String.valueOf(browser.evaluate("location.href"));
        browser.navigate(address);
        browser.waitForExpression("!!" + FORM, "The other group offers repository creation");
        require("".equals(browser.evaluate(NAME + ".value")), "The other group inherited a pending name");
        browser.navigate(original);
        browser.waitForExpression("!!" + FORM, "Return to the original group");
    }

    void reload() {
        retryIndex = 0;
        postsBeforeReload = repositoryCreationPosts();
        browser.reload();
        browser.waitForExpression("!!" + FORM, "The original group is visible after reloading");
        observeRequests(null, false);
    }

    void verifyRestored() {
        require("key-service".equals(browser.evaluate(NAME + ".value")),
                "Reload cleared the pending repository name");
        require(repositoryCreationPosts() == postsBeforeReload, "Reload automatically submitted a repository creation");
        browser.waitForText("Creation could not be confirmed. Retry with the same name.");
        require(Boolean.TRUE.equals(browser.evaluate(FORM + ".closest('details').open")),
                "The restored creation form is hidden");
    }

    private long repositoryCreationPosts() {
        return browser.requests().stream().filter(request -> "POST".equals(request.method())
                && request.pathAndQuery().endsWith("/repositories")).count();
    }

    void verifyReplay(Path hostedDirectory) throws Exception {
        var replay = request(retryIndex);
        require(firstCreation.equals(replay), "Retry changed the target, key, request or exact result");
        require(repositoryId.equals(checkReceipt(replay)), "Retry returned a different repository identity");
        checkStore();
        try (var git = Git.open(hostedDirectory.toFile())) {
            var hosted = git.getRepository();
            require(hosted.isBare() && "refs/heads/main".equals(hosted.getFullBranch()),
                    "The authoritative repository does not have its original bare Git directory and symbolic HEAD");
        }
    }

    String repositoryId() { return repositoryId; }

    String creationKey() { return (String) firstCreation.get("key"); }

    private Map<String, Object> request(int index) {
        return browser.evaluateMap("window.nestedCreationRequests[" + index + "]");
    }

    private String checkReceipt(Map<String, Object> exchange) throws Exception {
        require(((Number) exchange.get("status")).intValue() == 201, "Expected the authoritative READY creation receipt");
        require("{\"name\":\"key-service\"}".equals(exchange.get("request")), "The request changed the submitted name");
        require(UUID.fromString((String) exchange.get("key")).toString().equals(exchange.get("key")), "Missing canonical request key");
        var receipt = json.readTree((String) exchange.get("body"));
        var parent = receipt.path("parentGroupId").asText();
        require(((String) exchange.get("href")).endsWith("/api/groups/" + parent + "/repositories"),
                "The POST did not follow the stable parent affordance");
        require((GROUP_ROUTE + "/key-service").equals(receipt.path("canonicalPath").asText())
                && "READY".equals(receipt.path("repositoryState").asText()), "The receipt did not identify the nested READY repository");
        String id = UUID.fromString(receipt.path("repositoryId").asText()).toString();
        require("application/json".equals(exchange.get("mediaType"))
                        && ("/api/repositories/" + id).equals(exchange.get("location")),
                "The READY receipt did not carry the expected media type and stable Location");
        return id;
    }

    private void checkStore() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.createStatement();
                var rows = statement.executeQuery("""
                        SELECT r.repository_id, r.repository_state, g.canonical_route, w.status, w.revision, w.idempotency_key
                        FROM namespace_repository_catalog r
                        JOIN namespace_group_catalog g ON g.group_id = r.parent_group_id
                        JOIN vanilla_repository_creation_wal w ON w.repository_id = r.repository_id AND w.parent_group_id = g.group_id
                        WHERE r.repository_name = 'key-service'
                        """)) {
            require(rows.next() && repositoryId.equals(rows.getString(1)) && "READY".equals(rows.getString(2))
                    && GROUP_ROUTE.equals(rows.getString(3)) && "COMPLETED".equals(rows.getString(4))
                    && rows.getInt(5) == 2 && creationKey().equals(rows.getString(6)) && !rows.next(),
                    "The completed WAL and catalog do not contain the one original nested repository");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
