package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class PullRequestClosingJourney {
    private static final String CLOSE_REL = "urn:magrathea-git:rel:close-pull-request";
    private static final String CLOSE = "document.querySelector('[data-close-review]')";
    private static final String CONFIRM = "document.querySelector('[data-confirm-close-review]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final Path database;
    private final String repository;
    private final String review;
    private final String actor;
    private final JsonMapper json = JsonMapper.builder().build();
    private String closeHref;
    private String targetRef;
    private String targetCommit;

    PullRequestClosingJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path database, Path hosted, String repository, String review, String actor) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.database = database;
        this.hosted = hosted;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
    }

    void cancel() throws Exception {
        var detail = read(detailPath());
        closeHref = href(detail, CLOSE_REL);
        require(!closeHref.isBlank(), "An open review created in development lacks its authorized close action");
        require(URI.create(closeHref).equals(origin.resolve(detailPath() + "/close")),
                "The advertised action is not scoped to this review");
        targetRef = detail.required("targetRef").asText();
        targetCommit = actualTip();
        require(targetCommit.equals(detail.required("targetTip").asText()), "The fixture needs the recorded target in hosted Git");
        browser.keyboardActivate(CLOSE, "Open the close confirmation");
        browser.waitForExpression("document.activeElement === document.querySelector('[data-cancel-close-review]')",
                "The confirmation initially focuses Cancel");
        browser.keyboardActivate("document.querySelector('[data-cancel-close-review]')", "Cancel closing the review");
        browser.waitForExpression("!" + CONFIRM + " && document.activeElement === " + CLOSE,
                "Cancel restores focus to Close pull request");
        require("OPEN".equals(read(detailPath()).required("status").asText()), "Cancel changed the lifecycle");
    }

    void deny() throws Exception {
        require(write("https://foreign.example.test").statusCode() == 403, "A foreign origin executed a close command");
        reviewGrant("pull_request_close_permission", false);
        require(href(read(detailPath()), CLOSE_REL).isBlank(), "A revoked grant still advertises the action");
        require(write(null).statusCode() == 403, "The previously advertised command ignored current close permission");
        require("OPEN".equals(read(detailPath()).required("status").asText()) && targetCommit.equals(actualTip()),
                "The denied command changed the review or target");
        reviewGrant("pull_request_close_permission", true);
        reviewGrant("pull_request_view_permission", false);
        require(write(null).statusCode() == 404, "Closure disclosed an unviewable review");
        reviewGrant("pull_request_view_permission", true);
        steps.removeCurrentRepositoryReadGrant();
        require(write(null).statusCode() == 404, "Closure disclosed an unreadable repository");
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database.resolveSibling("namespace-catalog.sqlite"));
                var insert = db.prepareStatement("""
                        INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission)
                        VALUES(?,?,'REPOSITORY_READ')
                        """)) {
            insert.setString(1, actor);
            insert.setString(2, repository);
            require(insert.executeUpdate() == 1, "Could not restore the test repository grant");
        }
        require("OPEN".equals(read(detailPath()).required("status").asText()) && targetCommit.equals(actualTip()),
                "A concealed attempt changed the lifecycle or target");
    }

    void confirmWithLostResponse() throws Exception {
        browser.setViewport(390, 844, true);
        browser.reload();
        browser.keyboardActivate(CLOSE, "Open the close confirmation on mobile");
        browser.evaluate("""
                (() => {
                  const request = window.fetch.bind(window);
                  window.closeAttempts = [];
                  window.fetch = async (path, init) => {
                    const result = await request(path, init);
                    if (init?.method === 'PUT' && String(path).endsWith('/close')) {
                      window.closeAttempts.push(String(path));
                      if (result.ok && window.closeAttempts.length === 1) throw new TypeError('Fixture dropped the close response');
                    }
                    return result;
                  };
                  return true;
                })()
                """);
        browser.keyboardActivate(CONFIRM, "Confirm closing the review");
        browser.waitForText("Closing could not be confirmed.");
        require("CLOSED".equals(read(detailPath()).required("status").asText()),
                "The first admitted closure did not commit");
    }

    void retry() throws Exception {
        browser.keyboardActivate(CONFIRM, "Retry the same closure");
        browser.waitForExpression("document.querySelector('[data-review-close-result]')?.textContent.includes('Pull request closed')"
                + " && !" + CLOSE
                + " && window.closeAttempts.length === 2 && window.closeAttempts[0] === window.closeAttempts[1]",
                "Retry confirms closure at the same review");
        require("CLOSED".equals(read(detailPath()).required("status").asText()) && targetCommit.equals(actualTip()),
                "Closure replay changed the target or failed to confirm the closed state");
        require(href(read(detailPath()), CLOSE_REL).isBlank(), "A closed review advertises a new close action");
    }

    void verifyRestart() throws Exception {
        var detail = read(detailPath());
        require("CLOSED".equals(detail.required("status").asText()) && targetCommit.equals(actualTip()),
                "Restart lost the closed state or moved the ref");
        var open = read(collection());
        require(open.required("pullRequests").isEmpty(), "The review remains in the open collection");
        var closed = read(collection() + "?state=closed");
        require(closed.required("pullRequests").size() == 1
                && review.equals(closed.required("pullRequests").get(0).required("pullRequestId").asText()),
                "The closed collection does not contain the exact closed review");
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests/list/closed");
        browser.waitForExpression("!!document.querySelector('[data-pull-request-id=\"" + review + "\"]')",
                "The closed review is reachable after restart");
    }

    private void reviewGrant(String table, boolean allowed) throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database);
                var update = db.prepareStatement("""
                        UPDATE %s SET allowed=?
                        WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                        """.formatted(table))) {
            update.setBoolean(1, allowed);
            update.setString(2, repository);
            update.setString(3, review);
            update.setString(4, actor);
            require(update.executeUpdate() == 1, "The actual review opener lacks an individual grant");
        }
    }

    private HttpResponse<String> write(String requestOrigin) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(closeHref)).timeout(Duration.ofSeconds(10))
                .PUT(HttpRequest.BodyPublishers.noBody());
        if (requestOrigin != null) request.header("Origin", requestOrigin);
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode read(String path) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == 200, "Expected a readable review resource at " + path);
        return json.readTree(response.body());
    }

    private String actualTip() throws Exception {
        try (var git = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            return git.exactRef(targetRef).getObjectId().name();
        }
    }

    private static String href(JsonNode body, String relation) {
        return body.path("_links").path(relation).path("href").asText();
    }

    private String collection() { return "/api/repositories/" + repository + "/pull-requests"; }

    private String detailPath() { return collection() + "/" + review; }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
