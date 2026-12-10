package works.magrathea.git.acceptance.reqweb003;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewCommitPagesJourney {
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path hosted, database;
    private final String repository, review, actor, target;
    private final List<String> commits;
    private final JsonMapper json = JsonMapper.builder().build();
    private String first;

    ReviewCommitPagesJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path hosted, Path database,
            String repository, String review, String actor, String target, List<String> commits) {
        this.steps = steps;
        this.browser = browser;
        this.hosted = hosted;
        this.database = database;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
        this.target = target;
        this.commits = commits;
    }

    void checkApi() throws Exception {
        first = read("/api/repositories/" + repository + "/pull-requests/" + review)
                .path("_links").path("urn:magrathea-git:rel:review-commits").path("href").asText();
        require(!first.isBlank(), "The authorized review does not advertise its recorded source-only commits");
        for (int number = 1; number <= 3; number++) verifyPage(number);
        for (String invalid : List.of("", "0", "02", "65", "2&commitPage=3", "2&head=" + target)) {
            require(steps.get(first + "?commitPage=" + invalid).statusCode() == 400, "Accepted a replacement revision or invalid page");
        }
        require(steps.get(url(4)).statusCode() == 422, "An unavailable commit page needs a typed error");
    }

    void navigate() {
        browser.setViewport(390, 844, true);
        activate("[data-review-commits-link]", "Open the review's commits");
        waitForPage(1);
        activate("[data-review-next-commits]", "Read commit page two");
        waitForPage(2);
        activate("[data-review-next-commits]", "Read commit page three");
        waitForPage(3);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Commit list overflows mobile");
        activate("[data-review-commit-id=\"" + commits.getLast() + "\"] a", "Inspect the exact recorded commit");
        browser.waitForExpression("location.hash.endsWith('/commits/" + commits.getLast() + "')"
                + " && document.querySelector('.commit-detail-heading')?.textContent === 'Commit " + commits.getLast() + "'",
                "The selected recorded object opens in Git commit inspection");
        browser.back();
        waitForPage(3);
    }

    void verifyPinned() throws Exception {
        browser.reload();
        waitForPage(3);
        browser.back();
        waitForPage(2);
        browser.forward();
        waitForPage(3);
        verifyPage(3);
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-review-detail-link]')"
                + " && document.body.textContent.includes('Review the recorded README')")), "Commits lost the individual review context");
        browser.evaluate("location.hash = location.hash.replace(/3$/, '4')");
        browser.waitForText("The recorded comparison has no commits on this page.");
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-review-first-commits]')")), "An unavailable page lacks a return to the first commit page");
        browser.back();
        waitForPage(3);
    }

    void retry() throws Exception {
        var moved = hosted.resolveSibling(hosted.getFileName() + ".offline");
        Files.move(hosted, moved);
        try {
            browser.reload();
            browser.waitForExpression("!!document.querySelector('[data-review-commits-retry] button')"
                    + " && !document.querySelector('[data-review-commit-id]')", "The unavailable page offers retry");
        } finally {
            Files.move(moved, hosted);
        }
        activate("[data-review-commits-retry] button", "Retry the selected commit page");
        waitForPage(3);
    }

    void deny() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database); var grant = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            grant.setString(1, repository);
            grant.setString(2, review);
            grant.setString(3, actor);
            require(grant.executeUpdate() == 1, "Could not withdraw the individual review grant");
        }
        var denied = steps.get(url(3));
        require(denied.statusCode() == 403 && !denied.body().contains(commits.getLast()), "Revocation exposed recorded commits");
        browser.reload();
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-commit-id], [data-review-next-commits]')")),
                "Revocation left commits visible");
    }

    private void verifyPage(int number) throws Exception {
        var page = read(url(number));
        var links = page.path("_links");
        require(page.path("repositoryId").asText().equals(repository) && page.path("pullRequestId").asText().equals(review)
                && page.path("target").asText().equals(target) && page.path("head").asText().equals(commits.getFirst())
                && page.path("commitPage").asInt() == number && page.path("total").asInt() == 70, "A page changed the recorded review scope or count");
        var rows = page.path("commits").values();
        require(rows.stream().map(row -> row.path("objectId").asText()).toList().equals(expected(number))
                && rows.stream().allMatch(row -> row.path("title").asText().equals("Graph comparison fixture")), "The commit page disagrees with the native Git fixture");
        require((number == 1 ? !links.has("prev") : links.path("prev").path("href").asText().equals(url(number - 1)))
                && (number == 3 ? !links.has("next") : links.path("next").path("href").asText().equals(url(number + 1))), "Broken commit page links");
    }

    private List<String> expected(int number) { return commits.subList((number - 1) * 32, Math.min(number * 32, commits.size())); }
    private String url(int number) { return number == 1 ? first : first + "?commitPage=" + number; }

    private void waitForPage(int number) {
        var ids = expected(number);
        browser.waitForExpression("location.hash.endsWith('/commits/" + number + "') && "
                + "document.querySelectorAll('[data-review-commit-id]').length === " + ids.size()
                + " && !!document.querySelector('[data-review-commit-id=\"" + ids.getLast() + "\"]')", "Open the exact recorded commit page " + number);
    }

    private void activate(String selector, String description) { browser.keyboardActivate("document.querySelector('" + selector + "')", description); }

    private JsonNode read(String location) throws Exception {
        var result = steps.get(location);
        require(result.statusCode() == 200, "Could not read the recorded commit resource: " + result.statusCode());
        return json.readTree(result.body());
    }

    private static void require(boolean state, String message) { if (!state) throw new AssertionError(message); }
}
