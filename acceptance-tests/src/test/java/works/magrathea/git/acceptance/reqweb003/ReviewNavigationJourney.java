package works.magrathea.git.acceptance.reqweb003;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;

final class ReviewNavigationJourney {
    private static final String NAV = "document.querySelector('[data-review-navigation]')";
    private final ReqWeb003CdpBrowser browser;
    private final Path database;
    private final String repository, review, actor;

    ReviewNavigationJourney(ReqWeb003CdpBrowser browser, Path database, String repository, String review, String actor) {
        this.browser = browser;
        this.database = database;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
    }

    void overview() {
        require(Boolean.TRUE.equals(browser.evaluate("!!" + NAV)), "The review overview has no shared navigation for its authorized views");
        checkView("overview", "");
    }

    void navigate() {
        browser.setViewport(390, 844, true);
        activate("[data-review-view=commits]", "Open the review's commits");
        checkView("commits", "/commits/1");
        browser.waitForText("Record changes across two review file pages");
        activate("[data-review-view=files]", "Open the recorded diff from the commits view");
        checkView("files", "/files/1");
        activate("[data-review-next-files]", "Open the second changed-file page");
        checkView("files", "/files/2");
        browser.waitForText("changes/file-34.txt");
        activate("[data-review-view=conversation]", "Open the conversation from the second file page");
        checkView("conversation", "/conversation");
        browser.waitForText("No comments yet.");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Review navigation overflows mobile");
    }

    void verifyHistory() {
        browser.back();
        checkView("files", "/files/2");
        browser.waitForText("changes/file-34.txt");
        browser.forward();
        checkView("conversation", "/conversation");
        browser.reload();
        checkView("conversation", "/conversation");
        browser.waitForText("No comments yet.");
        browser.evaluate("location.hash += '/after/12345'");
        browser.waitForText("Conversation unavailable");
        checkView("conversation", "/conversation/after/12345");
        activate("[data-review-view=overview]", "Return to the same review overview");
        checkView("overview", "");
    }

    void deny(OpenDevelopmentAccessSteps steps) throws Exception {
        holdConversation();
        setIndividualGrant(false);
        releaseAndVerifyDenied();
        setIndividualGrant(true);
        browser.back();
        checkView("overview", "");
        holdConversation();
        steps.removeCurrentRepositoryReadGrant();
        releaseAndVerifyDenied();
    }

    private void holdConversation() {
        browser.evaluate("""
                (() => {
                  const original = window.fetch.bind(window);
                  window.fetch = async (href, init) => {
                    if (new URL(href, location.href).pathname.endsWith('/conversation')) {
                      window.fetch = original;
                      await new Promise(resolve => { window.releaseReviewNavigationRead = resolve; });
                    }
                    return original(href, init);
                  };
                })()
                """);
        activate("[data-review-view=conversation]", "Wait for the admitted conversation fetch");
        browser.waitForExpression("typeof window.releaseReviewNavigationRead === 'function' && !!" + NAV,
                "The authorized review title and navigation settle before the held conversation read");
    }

    private void setIndividualGrant(boolean allowed) throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database); var grant = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=? WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            grant.setBoolean(1, allowed);
            grant.setString(2, repository);
            grant.setString(3, review);
            grant.setString(4, actor);
            require(grant.executeUpdate() == 1, "Could not change the review grant in the fixture");
        }
    }

    private void releaseAndVerifyDenied() {
        browser.evaluate("(() => { const release = window.releaseReviewNavigationRead; delete window.releaseReviewNavigationRead; release(); })()");
        browser.waitForText("Conversation unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-navigation], .pull-request-title, [data-review-branches], [data-comment-id], [data-post-comment]')")),
                "The denied route retained the review identity or navigation");
    }

    private void checkView(String key, String path) {
        String root = "#/repositories/" + repository;
        String base = root + "/pull-requests/" + review;
        String conversations = root + "/reviews/" + review;
        String active = ("conversation".equals(key) ? conversations : base) + path;
        browser.waitForExpression("location.hash === '" + active + "' && " + NAV
                + "?.querySelector('[aria-current=page]')?.dataset.reviewView === '" + key + "'", "The current review view is marked");
        require(Boolean.TRUE.equals(browser.evaluate("(() => { const nav = " + NAV + "; return nav.querySelectorAll('[aria-current=page]').length === 1"
                + " && document.querySelector('.pull-request-title')?.textContent === 'Review the recorded README'"
                + " && document.querySelector('[data-review-branches]')?.textContent === \"From main into topic/reader's-choice\""
                + " && document.querySelector('.pull-request-status')?.textContent === 'Status: OPEN'; })()")), "The selected view lost its review identity or active marker");
        var expected = List.of(base, conversations + "/conversation", base + "/commits/1", base + "/checks", base + "/files/1").stream()
                .map(href -> "'" + href + "'").toList();
        require(Boolean.TRUE.equals(browser.evaluate("JSON.stringify(Array.from(" + NAV + ".querySelectorAll('a'), a=>a.hash)) === JSON.stringify(["
                + String.join(",", expected) + "])")), "Navigation links escaped their authorized review");
    }

    private void activate(String selector, String description) {
        browser.waitForExpression("!!document.querySelector('" + selector + "')", description);
        browser.keyboardActivate("document.querySelector('" + selector + "')", description);
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
