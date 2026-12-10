package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewDescriptionJourney {
    private static final String DESCRIPTION = "Explain café handling.\n\n<b id=literal-review-marker>Example markup</b>\nKeep the second commit.";
    private static final Map<String, Object> BRANCHES = Map.of("sourceRef", "refs/heads/main", "targetRef", "refs/heads/topic/reader's-choice");
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository, actor, database;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    private final String legacyKey = UUID.randomUUID().toString();
    private JsonNode legacy, receipt;
    private String key, review;

    ReviewDescriptionJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, String actor, Path database) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.actor = actor;
        this.database = "jdbc:sqlite:" + database;
    }

    void seedLegacy() throws Exception { legacy = success(post(legacyKey, "Legacy review", null)); }

    void prepareOldSchema() throws Exception {
        try (var db = DriverManager.getConnection(database); var statement = db.createStatement()) {
            boolean described = false;
            try (var columns = statement.executeQuery("PRAGMA table_info(pull_request)")) {
                while (columns.next()) if ("description".equals(columns.getString("name"))) described = true;
            }
            if (described) statement.executeUpdate("ALTER TABLE pull_request DROP COLUMN description");
        }
    }

    void verifyLegacy() throws Exception {
        var loaded = success(steps.get(collection() + "/" + legacy.path("pullRequestId").asText()));
        require(loaded.path("title").asText().equals("Legacy review") && loaded.path("description").asText("").isEmpty(),
                "A review from the older schema lost its identity or gained a description");
        require(legacy.equals(success(post(legacyKey, "Legacy review", null))), "An older opening request lost its exact result");
    }

    void fillOpeningForm() throws Exception {
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForText("New pull request");
        browser.keyboardActivate("document.querySelector('[data-new-review]')", "Open the pull request form");
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('textarea[name=description]')")),
                "The opening form has no field for multiline review context");
        browser.evaluate("""
                (() => {
                  const details = { source: 'main', target: "topic/reader's-choice", title: 'Explain the recorded change', description: %s };
                  const form = document.querySelector('.review-opening-form');
                  for (const [name,value] of Object.entries(details)) {
                    const field = form.elements.namedItem(name);
                    field.value = value;
                    field.dispatchEvent(new Event('input',{bubbles:true}));
                  }
                })()
                """.formatted(json.writeValueAsString(DESCRIPTION)));
    }

    void retryOpening() throws Exception {
        browser.evaluate("""
                (() => {
                  const original = window.fetch.bind(window);
                  window.descriptionOpenRequests = [];
                  window.fetch = async (href, init) => {
                    const response = await original(href, init);
                    if (init?.method === 'POST' && String(href).endsWith('/pull-requests') && response.ok) {
                      window.descriptionOpenRequests.push([new Headers(init.headers).get('Idempotency-Key'), JSON.parse(init.body).description]);
                      window.descriptionOpenReceipt = await response.clone().json();
                      if (window.descriptionOpenRequests.length === 1) throw new Error('Fixture removed the committed response');
                    }
                    return response;
                  };
                })()
                """);
        browser.keyboardActivate("document.querySelector('[data-submit-review]')", "Open a review with context");
        browser.waitForText("Opening could not be confirmed");
        require(count() == 2 && Boolean.TRUE.equals(browser.evaluate("document.querySelector('textarea[name=description]').value === "
                + json.writeValueAsString(DESCRIPTION))), "The committed review or the original draft was lost");
        browser.keyboardActivate("document.querySelector('[data-submit-review]')", "Retry the same opening after the lost response");
        browser.waitForText("Explain the recorded change");
        browser.waitForExpression("window.descriptionOpenRequests.length >= 2 && /\\/pull-requests\\/[^/]+$/.test(location.hash)",
                "Both submissions settled and the browser opened the created review");
        receipt = json.readTree((String) browser.evaluate("JSON.stringify(window.descriptionOpenReceipt)"));
        var requests = json.readTree((String) browser.evaluate("JSON.stringify(window.descriptionOpenRequests)"));
        key = requests.path(0).path(0).asText();
        review = receipt.path("pullRequestId").asText();
        require(requests.size() == 2, "The browser made an unexpected number of opening requests: " + requests.size());
        require(!key.isBlank() && key.equals(requests.path(1).path(0).asText()), "The retry changed the opening key");
        require(DESCRIPTION.equals(requests.path(0).path(1).asText()) && DESCRIPTION.equals(requests.path(1).path(1).asText()),
                "An opening request omitted or changed its multiline description");
        require(count() == 2 && DESCRIPTION.equals(receipt.path("description").asText()), "The exact opening receipt omitted the stored context");
        browser.keyboardActivate("document.querySelector('[data-review-conversation]')", "Read the recorded description");
        checkVisible();
    }

    void checkAfterRestart() throws Exception {
        browser.reload();
        checkVisible();
        var stored = success(steps.get(collection() + "/" + review));
        require(receipt.equals(success(post(key, "Explain the recorded change", DESCRIPTION)))
                && DESCRIPTION.equals(stored.path("description").asText()) && count() == 2, "Restart or branch movement changed the saved opening intent");
        verifyLegacy();
    }

    void denyInvalid() throws Exception {
        require(post(key, "Explain the recorded change", DESCRIPTION + " Changed.").statusCode() == 409,
                "A changed description was accepted on an existing key");
        for (Object invalid : new Object[] { "a".repeat(4097), "line\0end", 7 }) {
            require(post(UUID.randomUUID().toString(), "Invalid context", invalid).statusCode() == 400,
                    "Invalid opening context did not receive a safe validation response");
        }
        require(count() == 2 && DESCRIPTION.equals(success(steps.get(collection() + "/" + review)).path("description").asText()),
                "Refused requests changed the current review");
        try (var db = DriverManager.getConnection(database); var grant = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            grant.setString(1, repository);
            grant.setString(2, review);
            grant.setString(3, actor);
            require(grant.executeUpdate() == 1, "The fixture did not revoke the review grant");
        }
        var detail = steps.get(collection() + "/" + review);
        var retry = post(key, "Explain the recorded change", DESCRIPTION);
        require(detail.statusCode() == 403 && retry.statusCode() == 403 && !detail.body().contains("café") && !retry.body().contains("café"),
                "The revoked review still disclosed its description");
        browser.reload();
        browser.waitForText("Conversation unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-description]')")), "The revoked browser retained the description");
    }

    private void checkVisible() throws Exception {
        browser.waitForExpression("document.querySelector('[data-review-description]')?.textContent === "
                + json.writeValueAsString(DESCRIPTION), "The conversation renders the exact literal multiline opening context");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('#literal-review-marker')")), "Opening markup was rendered as an element");
    }

    private int count() throws Exception {
        try (var db = DriverManager.getConnection(database); var sql = db.createStatement(); var rows = sql.executeQuery("SELECT COUNT(*) FROM pull_request")) {
            rows.next();
            return rows.getInt(1);
        }
    }

    private String collection() { return "/api/repositories/" + repository + "/pull-requests"; }
    private HttpResponse<String> post(String token, String title, Object description) throws Exception {
        var body = new HashMap<>(BRANCHES);
        body.put("title", title);
        if (description != null) body.put("description", description);
        var request = HttpRequest.newBuilder(origin.resolve(collection())).header("Content-Type", "application/json")
                .header("Origin", origin.toString()).header("Idempotency-Key", token)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode success(HttpResponse<String> response) throws Exception {
        require(response.statusCode() == 200, "Opening context resource returned HTTP " + response.statusCode());
        return json.readTree(response.body());
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
