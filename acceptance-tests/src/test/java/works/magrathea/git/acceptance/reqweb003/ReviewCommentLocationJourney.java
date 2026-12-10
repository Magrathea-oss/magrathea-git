package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewCommentLocationJourney {
    private static final String PATH = "changes/file-34.txt";
    private static final String TARGET_COMMENT = "This exact recorded change needs a follow-up.";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path database;
    private final String repository;
    private final String review;
    private final String actor;
    private final String target;
    private final String head;
    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    private long comment;

    ReviewCommentLocationJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path database,
            String repository, String review, String actor, String target, String head) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.database = database;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
        this.target = target;
        this.head = head;
    }

    void seed() throws Exception {
        for (int number = 1; number <= 26; number++) {
            String body = number == 26 ? TARGET_COMMENT : "Earlier comment " + number;
            var submission = Map.of("body", body, "filePage", 2,
                    "anchor", Map.of("target", target, "base", target, "head", head, "path", PATH, "side", "RIGHT", "line", 1));
            var request = HttpRequest.newBuilder(origin.resolve(detail() + "/conversation")).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json").header("Idempotency-Key", UUID.randomUUID().toString())
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(submission))).build();
            var response = http.send(request, HttpResponse.BodyHandlers.ofString());
            require(response.statusCode() == 200 || response.statusCode() == 201, "Could not write the authorized inline fixture");
        }
        var first = read(detail() + "/conversation");
        var next = first.path("_links").path("next").path("href").asText();
        require(first.path("comments").size() == 25 && !next.isBlank(), "Fixture did not create a later conversation page");
        var last = read(next).path("comments").get(0);
        require(last.path("body").asText().equals(TARGET_COMMENT), "Fixture did not reach the target inline comment");
        comment = last.path("id").asLong();
        require(comment > 0, "The target inline comment lacks a stored identity");
    }

    void follow() throws Exception {
        browser.setViewport(390, 844, true);
        browser.keyboardActivate("document.querySelector('[data-review-view=conversation]')", "Open Conversation");
        browser.keyboardActivate("document.querySelector('[data-next-comments]')", "Open the later conversation page");
        browser.waitForText(TARGET_COMMENT);
        String link = "document.querySelector('[data-comment-id=\"" + comment + "\"] [data-view-comment-in-diff]')";
        require(Boolean.TRUE.equals(browser.evaluate("!!" + link)), "The recorded inline comment has no link to its diff line");
        browser.keyboardActivate(link, "Open the recorded changed line");
        position();
        var result = read(location());
        require(result.path("filePage").asInt() == 2 && result.path("head").asText().equals(head)
                && result.path("target").asText().equals(target) && result.path("base").asText().equals(target)
                && result.path("selectedComment").path("id").asLong() == comment, "The authorized read did not locate the exact comment and diff page");
        var missing = steps.get(detail() + "/files/at/" + (comment + 1000));
        require(missing.statusCode() == 422 && !missing.body().contains(TARGET_COMMENT) && !missing.body().contains(PATH),
                "An unknown comment must not project an unrelated line or comment");
    }

    void restore() {
        browser.reload();
        position();
        browser.back();
        browser.waitForExpression("!!document.querySelector('[data-comment-id=\"" + comment + "\"] [data-view-comment-in-diff]')",
                "Back restores the selected conversation page");
        browser.forward();
        position();
    }

    void deny() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database); var grant = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            grant.setString(1, repository);
            grant.setString(2, review);
            grant.setString(3, actor);
            require(grant.executeUpdate() == 1, "Could not withdraw the fixture view grant");
        }
        var denied = steps.get(location());
        require(denied.statusCode() == 403 && !denied.body().contains(PATH) && !denied.body().contains(TARGET_COMMENT),
                "Denied recorded location disclosed its contents");
        browser.reload();
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-files], [data-inline-comment]')")),
                "Revocation did not clear the recorded line and comment");
    }

    private void position() {
        String line = "document.querySelector('[data-review-file-path=\"" + PATH + "\"] [data-side=RIGHT][data-line=\"1\"]')";
        browser.waitForExpression("location.hash.endsWith('/files/at/" + comment + "') && "
                + line + "?.querySelector('[data-inline-comment=\"" + comment + "\"]')?.innerText.includes('" + TARGET_COMMENT + "')",
                "The selected comment is shown on its original added line");
        browser.waitForExpression("document.activeElement?.dataset.inlineComment === '" + comment + "'"
                + " && !!document.activeElement.querySelector('[data-thread] > summary')"
                + " && document.querySelector('[data-review-view=files]')?.getAttribute('aria-current') === 'page'"
                + " && document.documentElement.scrollWidth <= innerWidth", "Focus and layout follow the selected comment");
    }

    private String detail() { return "/api/repositories/" + repository + "/pull-requests/" + review; }
    private String location() { return detail() + "/files/at/" + comment; }

    private JsonNode read(String uri) throws Exception {
        var response = steps.get(uri);
        require(response.statusCode() == 200, "Expected an authorized review resource, got HTTP " + response.statusCode());
        return json.readTree(response.body());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
