package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryTagAuditInspectionJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REL = "urn:magrathea-git:rel:tag-audit";
    private static final String PANEL = "document.querySelector('[data-tag-audit]')";
    private static final String ROWS = "[data-tag-audit-row]";
    private static final String ZERO = "0".repeat(40);
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final String repository;
    private final String principal;
    private final String selected;
    private final Path database;
    private final RepositoryTagAuditJourney fixture;
    private String continuation;
    private List<String> first;
    private List<String> older;

    RepositoryTagAuditInspectionJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path data, Path hosted, String principal, String repository, String selected, String defaultCommit) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.principal = principal;
        this.selected = selected;
        this.database = data.resolve("repository-tag-audit.sqlite");
        this.fixture = new RepositoryTagAuditJourney(steps, origin, data, hosted, principal, repository, selected, defaultCommit);
    }

    void openEmpty() throws Exception {
        var inventory = inventory();
        require(inventory.at("/_links/" + REL + "/href").asText().equals(origin + resource() + "/audit{?before}"),
                "Writable Tags must advertise its exact audit resource");
        var page = steps.get(resource() + "/audit");
        require(page.statusCode() == 200 && JSON.readTree(page.body()).path("entries").isEmpty()
                && !JSON.readTree(page.body()).has("nextBefore") && Files.notExists(database), "Fresh audit storage should read as an empty window");
        openPage();
        browser.waitForText("No tag attempts yet.");
    }

    void seedEvidence() throws Exception {
        fixture.observeChanges();
        fixture.observeRejection();
        fixture.loseConfirmation();
        for (int i = 0; i < 12; i++) create("audit/window-" + i);
    }

    void inspect() throws Exception {
        var current = steps.get(resource() + "/audit");
        require(current.statusCode() == 200 && current.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "Expected a current private audit page");
        JsonNode page = JSON.readTree(current.body());
        first = ids(page);
        continuation = page.path("nextBefore").asText();
        require(page.path("repositoryId").asText().equals(repository) && first.size() == 16 && !page.has("before")
                && continuation.equals(first.getLast()), "The audit must return exactly one scoped sixteen-row window");
        boolean pending = false;
        boolean rejected = false;
        boolean deleted = false;
        for (JsonNode row : page.path("entries")) {
            require(row.path("principalId").asText().equals(principal) && row.path("requestedAt").isTextual(),
                    "Every row must retain the actual operator and time");
            String operation = row.path("operation").asText();
            String ref = row.path("ref").asText();
            String state = row.path("status").asText();
            if (ref.equals("refs/tags/audit/confirmation-lost")) {
                pending = state.equals("PENDING") && operation.equals("CREATE_ANNOTATED") && !row.has("finishedAt")
                        && row.path("expectedObjectId").asText().equals(ZERO)
                        && !row.path("replacementObjectId").asText().equals(selected);
            }
            rejected |= ref.equals("refs/tags/audit/lightweight") && state.equals("REJECTED")
                    && row.path("rejection").asText().equals("CONFLICT") && row.has("finishedAt");
            deleted |= operation.equals("DELETE") && state.equals("APPLIED")
                    && row.path("replacementObjectId").asText().equals(ZERO) && row.has("finishedAt");
        }
        require(pending && rejected && deleted && !current.body().contains("Notes for an uncertain publication"),
                "The audit must keep exact outcomes without exporting the annotation");
        browser.reload();
        openPage();
        browser.waitForExpression(PANEL + ".querySelectorAll('" + ROWS + "').length === 16", "The first sixteen audit attempts");
        browser.waitForText("Pending");
        browser.waitForText("Rejected");
        require(first.equals(browser.evaluate("Array.from(" + PANEL + ".querySelectorAll('" + ROWS
                + "'), row => row.getAttribute('data-tag-audit-row'))")), "The browser window differs from the admitted evidence");
        browser.waitForExpression("document.documentElement.scrollWidth <= innerWidth", "The audit fits a narrow viewport");
        browser.keyboardActivate(PANEL + ".querySelector('[data-tag-audit-older]')", "Open older audit attempts");
        browser.waitForExpression(PANEL + ".querySelectorAll('" + ROWS + "').length === 2", "The two older audit attempts");
        browser.waitForExpression("document.activeElement?.hasAttribute('data-tag-audit-message')", "Audit navigation restores focus");
        var next = steps.get(resource() + "/audit?before=" + continuation);
        require(next.statusCode() == 200, "Expected the older audit page");
        older = ids(JSON.readTree(next.body()));
        var union = new HashSet<>(first);
        union.addAll(older);
        require(older.size() == 2 && union.size() == 18, "The windows must contain disjoint attempts");
    }

    void verifyStableCursor() throws Exception {
        create("audit/newer");
        var unchanged = steps.get(resource() + "/audit?before=" + continuation);
        require(unchanged.statusCode() == 200 && ids(JSON.readTree(unchanged.body())).equals(older),
                "The older window shifted after a new attempt");
        require(steps.get(resource() + "/audit?before=00000000-0000-0000-0000-000000000000").statusCode() == 404
                && steps.get(resource() + "/audit?before=invalid").statusCode() == 400,
                "Unknown or invalid evidence cursors were accepted");
        UUID otherRepository = UUID.randomUUID();
        UUID otherAttempt = UUID.randomUUID();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var insert = connection.prepareStatement("""
                        INSERT INTO tag_mutation_audit (attempt_id, principal_id, repository_id, operation,
                            full_ref, expected_oid, replacement_oid, requested_at, status)
                        VALUES (?, ?, ?, 'CREATE_LIGHTWEIGHT', 'refs/tags/audit/isolated', ?, ?, 1, 'PENDING')
                        """)) {
            insert.setString(1, otherAttempt.toString());
            insert.setString(2, principal);
            insert.setString(3, otherRepository.toString());
            insert.setString(4, ZERO);
            insert.setString(5, selected);
            require(insert.executeUpdate() == 1, "Expected independent repository evidence");
        }
        require(steps.get(resource() + "/audit?before=" + otherAttempt).statusCode() == 404
                && !steps.get(resource() + "/audit").body().contains(otherAttempt.toString()),
                "A cursor or page crossed the repository boundary");
    }

    void recover() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var lock = connection.createStatement()) {
            lock.execute("BEGIN EXCLUSIVE");
            try {
                require(steps.get(resource() + "/audit").statusCode() == 503,
                        "Temporary storage failure must return a retryable response");
                browser.keyboardActivate(PANEL + ".querySelector('[data-tag-audit-latest]')", "Read temporarily unavailable evidence");
                browser.waitForText("Tag audit could not be loaded.");
                browser.waitForExpression(PANEL + ".querySelectorAll('" + ROWS + "').length === 0",
                        "A failed audit page clears displayed evidence");
            } finally {
                lock.execute("ROLLBACK");
            }
        }
        browser.keyboardActivate(PANEL + ".querySelector('[data-tag-audit-retry]')", "Retry the same audit position");
        browser.waitForExpression(PANEL + ".querySelectorAll('" + ROWS + "').length === 16", "The retried audit is available");
        browser.keyboardActivate(PANEL + ".querySelector('[data-tag-audit-older]')", "Return to older audit attempts");
        browser.waitForExpression(PANEL + ".querySelectorAll('" + ROWS + "').length === 3", "The newer attempt is now paged from a fresh window");
    }

    void deny() throws Exception {
        require(steps.get(resource() + "/audit").statusCode() == 404 && !inventory().path("_links").has(REL),
                "Read-only access must conceal audit evidence and the link");
        browser.keyboardActivate(PANEL + ".querySelector('[data-tag-audit-latest]')", "Request the latest evidence after revocation");
        browser.waitForText("Tag audit unavailable for this repository.");
        browser.waitForExpression(PANEL + ".querySelectorAll('" + ROWS + "').length === 0", "Revocation clears displayed evidence");
        browser.reload();
        browser.waitForText("audit/lightweight");
        require(Boolean.TRUE.equals(browser.evaluate("!" + PANEL)), "Fresh Tags still offers the audit after revocation");
    }

    private void openPage() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/tags");
        browser.waitForExpression("!!" + PANEL, "The admitted audit disclosure");
        browser.keyboardActivate(PANEL + ".querySelector('summary')", "Inspect tag audit");
    }

    private JsonNode inventory() throws Exception {
        var response = steps.get(resource() + "?tagLimit=64");
        require(response.statusCode() == 200, "Expected the readable Tags inventory");
        return JSON.readTree(response.body());
    }

    private void create(String name) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(resource())).timeout(Duration.ofSeconds(10))
                .header("Origin", origin.toString()).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("name", name, "commitId", selected))))
                .build();
        require(client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 201, "Expected an admitted tag mutation");
    }

    private static List<String> ids(JsonNode page) {
        var ids = new ArrayList<String>();
        for (JsonNode row : page.path("entries")) ids.add(UUID.fromString(row.path("id").asText()).toString());
        return ids;
    }

    private String resource() { return "/api/repositories/" + repository + "/tags"; }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
