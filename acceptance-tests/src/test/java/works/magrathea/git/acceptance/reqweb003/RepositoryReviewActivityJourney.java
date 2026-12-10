package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryReviewActivityJourney {
    private static final String SELECTOR = "document.querySelector('[data-review-activity]')";
    private static final String OPENED_TITLE = "Review the recorded README";
    private static final String PRIVATE_TITLE = "Confidential review not granted";
    private static final String PRIVATE_BODY = "Confidential text absent from repository Activity";
    private static final String TIED_AT = "2025-10-15T14:01:02Z";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository, principal, jdbc, review, head, base, api, shell;
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newHttpClient();
    private JsonNode firstComment;
    private String cursor, anchoredReview;

    RepositoryReviewActivityJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, String principal, Path database, String review, String head, String base) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.principal = principal;
        this.jdbc = "jdbc:sqlite:" + database;
        this.review = review;
        this.head = head;
        this.base = base;
        this.api = "/api/repositories/" + repository;
        this.shell = origin + "/#/repositories/" + repository;
    }

    void seed() throws Exception {
        firstComment = comment("Recorded first comment in the review");
        try (var db = DriverManager.getConnection(jdbc); var row = db.prepareStatement("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                VALUES (?,?,'refs/heads/main','refs/heads/topic',?,?,?,'OPEN',?)
                """); var permission = db.prepareStatement("""
                INSERT INTO pull_request_view_permission(repository_id,pull_request_id,principal_id,allowed) VALUES (?,?,?,?)
                """)) {
            db.setAutoCommit(false);
            for (int index = 0; index < 19; index++) {
                boolean visible = index < 18;
                String id = visible ? "review-%02d".formatted(index) : "private-review";
                row.setString(1, repository);
                row.setString(2, id);
                row.setString(3, head);
                row.setString(4, base);
                row.setString(5, visible ? "Tied review " + index : PRIVATE_TITLE);
                row.setLong(6, Instant.parse(visible ? TIED_AT : "2090-12-01T00:00:00Z").toEpochMilli());
                row.executeUpdate();
                permission.setString(1, repository);
                permission.setString(2, id);
                permission.setString(3, principal);
                permission.setInt(4, visible ? 1 : 0);
                permission.executeUpdate();
            }
            try (var comment = db.prepareStatement("""
                    INSERT INTO pull_request_comment(repository_id,pull_request_id,author_id,body,created_at)
                    VALUES (?,'private-review',?,?,?)
                    """)) {
                comment.setString(1, repository);
                comment.setString(2, principal);
                comment.setString(3, PRIVATE_BODY);
                comment.setLong(4, Instant.parse("2090-12-02T00:00:00Z").toEpochMilli());
                comment.executeUpdate();
            }
            db.commit();
        }
    }

    void browse() throws Exception {
        var link = steps.revisionJson("").path("_links").path("urn:magrathea-git:rel:review-activity").path("href").asText();
        require(link.endsWith(api + "/review-activity{?before}"), "The authorized repository must advertise review Activity");
        var first = page("");
        var events = first.path("entries");
        require(events.size() == 16 && events.get(0).path("kind").asText().equals("COMMENTED")
                && events.get(0).path("occurredAt").asText().equals(firstComment.path("createdAt").asText())
                && events.get(1).path("kind").asText().equals("OPENED") && events.get(1).path("pullRequestId").asText().equals(review),
                "Activity must show the committed opening and exact comment time");
        require(events.get(2).path("title").asText().equals("Tied review 17")
                && events.get(15).path("occurredAt").asText().equals(TIED_AT), "Tied openings must have a stable order");
        require(!first.toString().contains(PRIVATE_TITLE) && !first.toString().contains(PRIVATE_BODY)
                && !first.toString().contains(firstComment.path("body").asText()) && !first.toString().contains(principal),
                "Review activity disclosed a hidden review, a private actor, or a comment body");
        cursor = first.path("nextBefore").asText();
        anchoredReview = events.get(15).path("pullRequestId").asText();
        browser.setViewport(390, 844, true);
        browser.navigate(shell + "/activity");
        browser.waitForText("Recorded SSH pushes");
        browser.keyboardActivate("document.querySelector('[data-review-activity-tab]')", "Open Reviews in Activity");
        browser.waitForExpression(SELECTOR + "?.innerText.includes('" + OPENED_TITLE + "') && document.documentElement.scrollWidth <= innerWidth",
                "Review activity at the mobile viewport");
        browser.keyboardActivate(SELECTOR + ".querySelector('a[href$=\"/conversation\"]')", "Open the recorded comment's conversation");
        browser.waitForText("Recorded first comment in the review");
        browser.back();
        browser.waitForExpression("location.href === '" + shell + "/activity/reviews' && !!" + SELECTOR, "Back restores review Activity");
    }

    void continuation() throws Exception {
        var older = page("?before=" + cursor);
        require(older.path("entries").size() == 4 && older.path("entries").get(3).path("title").asText().equals("Tied review 0"),
                "Activity lost the earlier authorized openings");
        browser.keyboardActivate("document.querySelector('[data-review-activity-next]')", "Open older review activity");
        browser.waitForExpression("location.href === '" + shell + "/activity/reviews/before/" + cursor + "' && "
                + SELECTOR + "?.innerText.includes('Tied review 0')", "The exact older activity page is visible");
        var next = comment("Later committed comment");
        require(older.equals(page("?before=" + cursor)), "The new comment changed the older activity page");
        var recent = page("").path("entries").get(0);
        require(recent.path("occurredAt").asText().equals(next.path("createdAt").asText())
                        && recent.path("conversationAfter").asText().equals(firstComment.path("id").asText()),
                "A later comment must link to its exact conversation window");
        browser.reload();
        browser.waitForText("Tied review 0");
    }

    void revoke() throws Exception {
        changeGrant("UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id=?",
                anchoredReview);
        require(page("?before=" + cursor).path("status").asText().equals("EXPIRED"),
                "A hidden anchor must not disclose the remaining review page");
        browser.reload();
        browser.waitForText("This review activity page is no longer available.");
        browser.keyboardActivate(SELECTOR + ".querySelector('a[href$=\"/activity/reviews\"]')", "Return to recent review activity");
        browser.waitForText(OPENED_TITLE);
        changeGrant("UPDATE pull_request_read_permission SET allowed=0 WHERE repository_id=? AND principal_id=?", null);
        require(steps.get(api + "/review-activity").statusCode() == 403
                && steps.get(api + "/pull-requests/" + review).statusCode() == 200, "Collection access must govern Activity independently of review detail");
        browser.reload();
        browser.waitForText("Review activity unavailable");
        require(!Boolean.TRUE.equals(browser.evaluate(SELECTOR + "?.innerText.includes('" + OPENED_TITLE + "')")),
                "Collection denial retained review activity");
        browser.keyboardActivate("document.querySelector('[data-push-activity-tab]')", "Open independently authorized pushes");
        browser.waitForText("Recorded SSH pushes");
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get(api + "/review-activity");
        require(denied.statusCode() == 404 && !denied.body().contains(OPENED_TITLE), "Repository denial must conceal review activity");
    }

    private void changeGrant(String sql, String item) throws Exception {
        try (var db = DriverManager.getConnection(jdbc); var update = db.prepareStatement(sql)) {
            update.setString(1, repository);
            update.setString(2, principal);
            if (item != null) update.setString(3, item);
            require(update.executeUpdate() == 1, "The fixture did not change the current grant");
        }
    }

    private JsonNode page(String suffix) throws Exception {
        var response = steps.get(api + "/review-activity" + suffix);
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "The authorized review Activity page is unavailable or cacheable");
        var result = json.readTree(response.body());
        require(result.path("repositoryId").asText().equals(repository), "Activity returned a different review repository");
        return result;
    }

    private JsonNode comment(String body) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(api + "/pull-requests/" + review + "/conversation"))
                .timeout(Duration.ofSeconds(8)).header("Content-Type", "application/json")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("body", body)))).build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        require(response.statusCode() == 200, "The fixture could not submit a production review comment");
        return json.readTree(response.body());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
