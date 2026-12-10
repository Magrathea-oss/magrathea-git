package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewTerminalActivityJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PANEL = "document.querySelector('[data-review-activity]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path database;
    private final String repository;
    private final String review;
    private final String actor;
    private final String activity;
    private Instant beforeTransition;
    private JsonNode event;

    ReviewTerminalActivityJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path database, String repository, String review, String actor) {
        this.steps = steps;
        this.browser = browser;
        this.database = database;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
        this.activity = origin + "/#/repositories/" + repository + "/activity/reviews";
    }

    void seedLegacyTerminals() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database);
                var copy = db.prepareStatement("""
                        INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                        SELECT repository_id,?,source_ref,target_ref,source_tip,target_tip,?,?,created_at
                          FROM pull_request WHERE repository_id=? AND pull_request_id=?
                        """);
                var grant = db.prepareStatement("""
                        INSERT INTO pull_request_view_permission(repository_id,pull_request_id,principal_id,allowed) VALUES(?,?,?,1)
                        """)) {
            db.setAutoCommit(false);
            for (String status : List.of("CLOSED", "MERGED")) {
                String id = "legacy-" + status;
                copy.setString(1, id);
                copy.setString(2, status.equals("CLOSED") ? "" : "Legacy terminal review " + status);
                copy.setString(3, status);
                copy.setString(4, repository);
                copy.setString(5, review);
                require(copy.executeUpdate() == 1, "Could not stage the legacy review");
                grant.setString(1, repository);
                grant.setString(2, id);
                grant.setString(3, actor);
                require(grant.executeUpdate() == 1, "Could not grant legacy review access");
            }
            db.commit();
        }
    }

    void beforeTransition() throws Exception {
        var page = page("");
        require(events(page, review).stream().anyMatch(entry -> entry.path("kind").asText().equals("OPENED")),
                "Activity must show the existing opening");
        require(terminal(page, review).isEmpty()
                && terminal(page, "legacy-CLOSED").isEmpty() && terminal(page, "legacy-MERGED").isEmpty(),
                "Activity published a transition before Code Review recorded its occurrence");
        beforeTransition = Instant.now();
    }

    void observe(String kind) throws Exception {
        var page = page("");
        var transitions = terminal(page, review);
        require(transitions.size() == 1 && transitions.getFirst().path("kind").asText().equals(kind),
                "Activity must contain one recorded " + kind + " transition");
        event = transitions.getFirst();
        var occurred = Instant.parse(event.required("occurredAt").asText());
        require(!occurred.isBefore(beforeTransition.truncatedTo(java.time.temporal.ChronoUnit.MILLIS)) && !occurred.isAfter(Instant.now()),
                "Activity used a timestamp outside the durable transition interval");
        require(!event.has("conversationAfter") && events(page, review).getFirst().equals(event),
                "The committed terminal event must lead its older review history");
    }

    void verifyReplayAndVisibility(String label) throws Exception {
        var current = page("");
        require(terminal(current, review).equals(List.of(event)), "Replay or restart altered the first recorded transition");
        String cursor = event.required("key").asText();
        var older = page("?before=" + cursor);
        require(older.path("status").asText().equals("READY")
                        && terminal(older, review).isEmpty()
                        && events(older, review).stream().anyMatch(entry -> entry.path("kind").asText().equals("OPENED")),
                "The terminal event is not a usable exclusive continuation");
        browser.navigate(activity);
        browser.waitForText(label);
        String row = "Array.from(" + PANEL + ".querySelectorAll('li')).find(row => row.querySelector('h3')?.textContent === '"
                + label + "')";
        browser.keyboardActivate("(" + row + ").querySelector('a')", "Open the terminal review");
        browser.waitForExpression("location.hash === '#/repositories/" + repository + "/pull-requests/" + review + "'",
                "The event opens its exact review");
        revokeView();
        var expired = page("?before=" + cursor);
        require(expired.path("status").asText().equals("EXPIRED") && expired.required("entries").isEmpty()
                && events(page(""), review).isEmpty(), "A revoked terminal cursor or review remained visible");
    }

    void openLegacyReview() {
        browser.navigate(activity);
        browser.waitForText("PR legacy-CLOSED");
        browser.keyboardActivate(PANEL + ".querySelector('a[href$=\"/pull-requests/legacy-CLOSED\"]')",
                "Open the untitled historical review under its stable ID");
        browser.waitForExpression("location.hash === '#/repositories/" + repository + "/pull-requests/legacy-CLOSED'",
                "The legacy opening links to the exact review");
    }

    private void revokeView() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database);
                var update = db.prepareStatement("""
                        UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                        """)) {
            update.setString(1, repository);
            update.setString(2, review);
            update.setString(3, actor);
            require(update.executeUpdate() == 1, "Expected one current review grant");
        }
    }

    private JsonNode page(String query) throws Exception {
        var response = steps.get("/api/repositories/" + repository + "/review-activity" + query);
        require(response.statusCode() == 200, "Expected authorized review Activity, got HTTP " + response.statusCode());
        var data = JSON.readTree(response.body());
        require(repository.equals(data.required("repositoryId").asText()), "Review Activity returned a foreign repository");
        return data;
    }

    private static List<JsonNode> terminal(JsonNode page, String review) {
        return events(page, review).stream().filter(event -> List.of("CLOSED", "MERGED").contains(event.path("kind").asText())).toList();
    }

    private static List<JsonNode> events(JsonNode page, String review) {
        var matching = new ArrayList<JsonNode>();
        for (var entry : page.required("entries")) {
            if (review.equals(entry.path("pullRequestId").asText())) matching.add(entry);
        }
        return matching;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
