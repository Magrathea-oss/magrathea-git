package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;

final class CommitHistoryRecoveryJourney {
    private static final String VIEW = ".repository-section--commits";
    private static final String RETRY_PANEL = "[data-commit-history-retry]";
    private static final String RETRY = "document.querySelector('" + RETRY_PANEL + " button')";
    private static final String FIRST_ROW = "document.querySelector('[data-history-commit]')";
    private static final String FIRST_COMMIT = FIRST_ROW + "?.querySelector('.commit-object-link')";

    private final ReqWeb003CdpBrowser browser;
    private final Path hosted;
    private final RepositoryReadRecovery recovery;
    private final String endpoint;
    private final String location;
    private final String selected;
    private final String newer;
    private String failedRead;

    CommitHistoryRecoveryJourney(ReqWeb003CdpBrowser browser, Path hosted, URI origin, String repository,
            String selected, String newer) {
        this.browser = browser;
        this.hosted = hosted;
        this.selected = selected;
        this.newer = newer;
        endpoint = "/api/repositories/" + repository + "/commits";
        location = origin + "/#/repositories/" + repository + "/revision/";
        recovery = new RepositoryReadRecovery(browser, hosted, VIEW, endpoint, "[data-history-commit]", RETRY_PANEL);
    }

    void failPinnedHistory() throws Exception {
        String target = location + selected + "/commits";
        if (target.equals(browser.evaluate("location.href"))) {
            browser.evaluate("location.hash='/groups'");
            browser.waitForExpression("location.hash==='#/groups' && !document.querySelector('" + VIEW + "')",
                    "Leave the history before reopening it during a fresh outage");
        }
        String request = endpoint + "?commitId=" + selected;
        var checkpoint = browser.markObservations();
        failedRead = recovery.failRead(target, () -> browser.navigate(target), request);
        var observed = browser.observationsSince(checkpoint).responses();
        require(observed.stream().anyMatch(response ->
                                response.status() == 503 && failedRead.equals(response.pathAndQuery())
                                        && response.mimeType().startsWith("application/problem+json")),
                "The exact pinned history request must return a typed storage problem: " + observed);
    }

    void recoverAfterAdvance() throws Exception {
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            var update = repository.updateRef("refs/heads/topic/reader's-choice");
            update.setExpectedOldObjectId(ObjectId.fromString(selected));
            update.setNewObjectId(ObjectId.fromString(newer));
            var updated = update.update();
            require(updated == RefUpdate.Result.FAST_FORWARD, "The original source branch could not advance: " + updated);
        }
        recovery.recover(failedRead, FIRST_COMMIT);
        browser.waitForExpression(exactTip(selected) + " && ![...document.querySelectorAll('[data-history-commit]')]"
                + ".some(row=>row.dataset.historyCommit==='" + newer + "') && !" + RETRY, "Only the pinned history returns despite the branch advance");
    }

    void supersedeRetry() throws Exception {
        failPinnedHistory();
        browser.evaluate("""
                const historyFetch = window.fetch.bind(window);
                const delayedHistory = new Promise(resolve => { window.releaseHistoryRetry = resolve; });
                window.fetch = async (...args) => {
                    const response = await historyFetch(...args);
                    const url = new URL(response.url);
                    if (response.ok && url.pathname === '%s' && url.searchParams.get('commitId') === '%s') {
                        window.historyRetryPending = true;
                        await delayedHistory;
                        window.historyRetryReleased = true;
                    }
                    return response;
                };
                """.formatted(endpoint, selected));
        browser.keyboardActivate(RETRY, "Retry the selected history while delivery of the old response is delayed");
        browser.waitForExpression("window.historyRetryPending===true", "A real authorized history response is pending");
        browser.evaluate("location.hash = '" + URI.create(location + newer + "/commits").getFragment() + "'");
        browser.waitForExpression(exactTip(newer), "The new revision's history settles first");
        Object newLocation = browser.evaluate("location.href");
        browser.evaluate("window.releaseHistoryRetry()");
        browser.waitForExpression("window.historyRetryReleased===true", "The delayed response has been released");
        browser.evaluate("new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve)))");
        require(newLocation.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate(exactTip(newer) + " && !" + RETRY)),
                "The delayed retry replaced the selected revision");
    }

    void checkDenied() {
        recovery.denied("You do not have read access to this repository.");
    }

    private static String exactTip(String oid) {
        return FIRST_ROW + "?.dataset.historyCommit==='" + oid + "'";
    }

    private static void require(boolean valid, String failure) {
        if (!valid) throw new AssertionError(failure);
    }
}
