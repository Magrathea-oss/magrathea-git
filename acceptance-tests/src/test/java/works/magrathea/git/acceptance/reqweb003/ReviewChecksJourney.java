package works.magrathea.git.acceptance.reqweb003;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Locale;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewChecksJourney {
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final String database, repository, review, actor, source, target;
    private final JsonMapper json = JsonMapper.builder().build();
    private String checks, next;

    ReviewChecksJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path database,
            String repository, String review, String actor, String source, String target) {
        this.steps = steps;
        this.browser = browser;
        this.database = "jdbc:sqlite:" + database;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
        this.source = source;
        this.target = target;
    }

    void seed() throws Exception {
        try (var db = DriverManager.getConnection(database);
                var approval = db.prepareStatement("""
                        INSERT INTO pull_request_approval(repository_id,pull_request_id,reviewer_id,observed_source,observed_target)
                        VALUES(?,?,?,?,?)
                        """); var check = db.prepareStatement("""
                        INSERT INTO pull_request_check(repository_id,pull_request_id,check_name,status,observed_source,reporter_id)
                        VALUES(?,?,?,?,?,?)
                        """)) {
            db.setAutoCommit(false);
            approval.setString(1, repository);
            approval.setString(2, review);
            approval.setString(4, source);
            approval.setString(5, target);
            check.setString(1, repository);
            check.setString(2, review);
            for (int number = 1; number <= 28; number++) {
                approval.setString(3, "reviewer-" + number);
                approval.addBatch();
                check.setString(3, String.format(Locale.ROOT, "build/%02d", number));
                check.setString(4, number == 26 ? "FAILURE" : number == 27 ? "PENDING" : "SUCCESS");
                check.setString(5, number == 28 ? null : source);
                check.setString(6, number == 28 ? null : actor);
                check.addBatch();
            }
            approval.executeBatch();
            check.executeBatch();
            db.commit();
        }
    }

    void advertised() throws Exception {
        String detail = "/api/repositories/" + repository + "/pull-requests/" + review;
        checks = read(detail).path("_links").path("urn:magrathea-git:rel:review-checks").path("href").asText();
        require(!checks.isBlank(), "The authorized review lacks a dedicated recorded checks relation");
        var first = read(checks);
        require(first.path("items").size() == 25 && first.path("items").values().stream().allMatch(row -> row.path("kind").asText().equals("CHECK")),
                "Approvals consumed or entered the check page");
        require(first.path("items").get(0).path("name").asText().equals("build/01")
                && read(detail + "/evidence").path("items").values().stream().allMatch(row -> row.path("kind").asText().equals("APPROVAL")),
                "The independent check query changed the first combined evidence page");
        next = first.path("_links").path("next").path("href").asText();
        require(!next.isBlank(), "The first checks page lacks a continuation");
        var second = read(next);
        require(second.path("items").size() == 3 && !second.path("_links").has("next")
                && !second.path("_links").has("urn:magrathea-git:rel:approve-revision")
                && !second.path("_links").has("urn:magrathea-git:rel:merge-pull-request"), "The final check page has the wrong shape");
        var result = second.path("items").get(0);
        require(result.path("name").asText().equals("build/26") && result.path("source").asText().equals(source)
                && result.path("reporter").asText().equals(actor) && result.path("validity").asText().equals("CURRENT"), "Check provenance was lost");
        require(steps.get(checks + "?afterKind=APPROVAL&afterName=reviewer-1").statusCode() == 400,
                "The check read accepted an approval cursor");
        var missing = steps.get(checks + "?afterKind=CHECK&afterName=missing");
        require(missing.statusCode() == 422 && missing.body().contains("urn:magrathea-git:problem:review-check-page-unavailable"),
                "A missing check cursor was not identified without changing the review scope");
    }

    void navigate() {
        browser.setViewport(390, 844, true);
        browser.keyboardActivate("document.querySelector('[data-review-view=checks]')", "Open the checks tab");
        browser.waitForExpression("document.querySelectorAll('[data-review-check]').length === 25", "First page contains 25 checks");
        browser.keyboardActivate("document.querySelector('[data-next-review-checks]')", "Read the second checks page");
        position("Current");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth"
                + " && document.querySelector('[data-review-view=checks]').getAttribute('aria-current') === 'page'")), "Mobile checks cannot hold their width or active view");
    }

    void stale() throws Exception {
        browser.reload();
        position("Stale");
        browser.waitForText("Commit unverified");
        require(read(next).path("items").get(0).path("validity").asText().equals("STALE"), "Moving the source did not stale the stored check");
        browser.back();
        browser.waitForExpression("location.hash.endsWith('/checks') && document.querySelectorAll('[data-review-check]').length === 25", "Back restores the first page");
        browser.forward();
        position("Stale");
    }

    void deny() throws Exception {
        try (var db = DriverManager.getConnection(database); var grant = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            grant.setString(1, repository);
            grant.setString(2, review);
            grant.setString(3, actor);
            require(grant.executeUpdate() == 1, "Could not withdraw the fixture view grant");
        }
        var denied = steps.get(next);
        require(denied.statusCode() == 403 && !denied.body().contains("build/26") && !denied.body().contains(source), "Denied continuation disclosed evidence");
        browser.reload();
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-check], [data-review-navigation]')")), "Revoked checks remained on the page");
    }

    private void position(String validity) {
        browser.waitForExpression("location.hash.endsWith('/checks/after/build%2F25')"
                + " && document.querySelectorAll('[data-review-check]').length === 3"
                + " && document.querySelector('[data-review-check]').innerText.includes('" + validity + "')", "Exact check continuation and validity");
    }

    private JsonNode read(String href) throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == 200, "Expected check resource but received HTTP " + response.statusCode());
        return json.readTree(response.body());
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
