package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

public final class ReviewerPanelBrowser {
    private static final String LIST_RETRY = "document.querySelector('[data-reviewer-list-retry] button')";
    private static final String SEARCH_RETRY = "document.querySelector('[data-reviewer-search-retry] button')";
    private static final String SEARCH = "document.querySelector('[data-search-reviewer]')";
    private static final String MATCHES = "document.querySelector('[data-reviewer-search-results]')";
    private static final String LIST_REFERENCE = "document.querySelector('[data-reviewer-list-reference] code')";
    private static final String SEARCH_REFERENCE = "document.querySelector('[data-reviewer-search-reference] code')";
    private static final String ISSUER = "https://team-20.example";
    private ReviewerPanelBrowser() {}

    public static void recover(URI page, URI endpoint, Path database, String repository, String operator, String cursor,
            String lastReviewer) throws Exception {
        var next = URI.create(endpoint + "?after=" + cursor);
        var exact = URI.create(endpoint + "?subject=Shared&issuer=https%3A%2F%2Fteam-20.example");
        var jdbc = "jdbc:sqlite:" + database.toUri().toASCIIString();
        try (var browser = ReqWeb003CdpBrowser.launch()) {
            browser.setViewport(1440, 900, false);
            browser.navigate(page.toString());
            browser.waitForExpression("document.querySelectorAll('[data-assigned-reviewer]').length === 20", "First assigned reviewer page");
            ReviewStoreLock.duringWriteReservation(jdbc, () -> assertTypedProblem(next));
            busy(browser, jdbc, next, "document.querySelector('[data-next-reviewers]')", LIST_RETRY,
                    "!document.querySelector('[data-assigned-reviewer],[data-remove-reviewer]')");
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(LIST_RETRY, "Retry the same assigned reviewer page");
            expect(browser, checkpoint, next, 200);
            browser.waitForExpression("document.querySelectorAll('[data-assigned-reviewer]').length === 1"
                            + " && !!document.querySelector('[data-assigned-reviewer=\"" + lastReviewer + "\"]')"
                            + " && document.activeElement === document.querySelector('[data-reviewer-list-results]')",
                    "The continued reviewer page and focus recover");

            browser.keyboardActivate("document.querySelector('[data-find-reviewer]')", "Open reviewer search");
            browser.evaluate("document.querySelector('[name=reviewerSubject]').value = 'Shared'");
            browser.keyboardActivate(SEARCH, "Find the shared subject");
            browser.waitForExpression("!document.querySelector('[name=reviewerIssuer]').parentElement.hidden", "Provider entry is visible");
            browser.evaluate("document.querySelector('[name=reviewerIssuer]').value = '" + ISSUER + "'");
            browser.keyboardActivate(SEARCH, "Find the selected provider");
            expectProvider(browser);
            busy(browser, jdbc, exact, SEARCH, SEARCH_RETRY, "!" + MATCHES + ".innerText.includes('Requested')");
            checkpoint = browser.markObservations();
            browser.keyboardActivate(SEARCH_RETRY, "Retry the same subject and provider");
            expect(browser, checkpoint, exact, 200);
            expectProvider(browser);
            browser.waitForExpression("document.activeElement === " + MATCHES, "Search returns focus to the matching reviewer");

            browser.setViewport(390, 844, true);
            busy(browser, jdbc, exact, SEARCH, SEARCH_RETRY, "!" + MATCHES + ".innerText.includes('Requested')");
            try (var store = new SqlitePullRequestRepositoryAdapter(jdbc, 1, 8)) {
                store.setReadPermission(repository, operator, false).block();
            }
            checkpoint = browser.markObservations();
            browser.keyboardActivate(SEARCH_RETRY, "Retry after management is revoked");
            expect(browser, checkpoint, exact, 403);
            browser.waitForExpression("document.querySelector('.pull-request-title')?.textContent === 'Another review'"
                            + " && !document.querySelector('.reviewers-panel,[data-request-reviewer],[data-remove-reviewer]')",
                    "Fresh admission preserves the readable PR and removes reviewer management");
        }
    }

    public static void recoverInternalReads(URI page, URI endpoint, Path database, String repository, String operator, String cursor,
            String lastReviewer) throws Exception {
        var next = URI.create(endpoint + "?after=" + cursor);
        var exact = URI.create(endpoint + "?subject=Shared&issuer=https%3A%2F%2Fteam-20.example");
        var jdbc = "jdbc:sqlite:" + database.toUri().toASCIIString();
        try (var browser = ReqWeb003CdpBrowser.launch()) {
            browser.setViewport(1440, 900, false);
            browser.navigate(page.toString());
            browser.waitForExpression("document.querySelectorAll('[data-assigned-reviewer]').length === 20", "First assigned reviewer page");
            failInternalRead(browser, jdbc, next, "document.querySelector('[data-next-reviewers]')", LIST_RETRY, LIST_REFERENCE,
                    "!document.querySelector('[data-assigned-reviewer],[data-remove-reviewer]')");
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(LIST_RETRY, "Retry the original assigned reviewer page");
            expect(browser, checkpoint, next, 200);
            browser.waitForExpression("document.querySelectorAll('[data-assigned-reviewer]').length === 1"
                            + " && !!document.querySelector('[data-assigned-reviewer=\"" + lastReviewer + "\"]') && !" + LIST_REFERENCE
                            + " && document.activeElement === document.querySelector('[data-reviewer-list-results]')",
                    "The original assignment continuation recovers and clears its reference");

            browser.keyboardActivate("document.querySelector('[data-find-reviewer]')", "Open reviewer search");
            browser.evaluate("document.querySelector('[name=reviewerSubject]').value = 'Shared'");
            browser.keyboardActivate(SEARCH, "Find the shared subject");
            browser.waitForExpression("!document.querySelector('[name=reviewerIssuer]').parentElement.hidden", "Provider entry is visible");
            browser.evaluate("document.querySelector('[name=reviewerIssuer]').value = '" + ISSUER + "'");
            browser.keyboardActivate(SEARCH, "Find the exact provider");
            expectProvider(browser);
            failInternalRead(browser, jdbc, exact, SEARCH, SEARCH_RETRY, SEARCH_REFERENCE, "!" + MATCHES + ".innerText.includes('Requested')");
            checkpoint = browser.markObservations();
            browser.keyboardActivate(SEARCH_RETRY, "Retry the original subject and provider");
            expect(browser, checkpoint, exact, 200);
            expectProvider(browser);
            browser.waitForExpression("!" + SEARCH_REFERENCE + " && document.activeElement === " + MATCHES,
                    "The exact reviewer search clears its reference and restores focus");

            browser.setViewport(390, 844, true);
            failInternalRead(browser, jdbc, exact, SEARCH, SEARCH_RETRY, SEARCH_REFERENCE, "!" + MATCHES + ".innerText.includes('Requested')");
            browser.evaluate("(() => { const issuer = document.querySelector('[name=reviewerIssuer]');"
                    + " issuer.value = 'https://another.example'; issuer.dispatchEvent(new Event('input', {bubbles:true})); })()");
            browser.waitForExpression("!" + SEARCH_REFERENCE + " && !" + SEARCH_RETRY, "Editing the provider clears the prior reference and retry");
            browser.evaluate("document.querySelector('[name=reviewerIssuer]').value = '" + ISSUER + "'");
            failInternalRead(browser, jdbc, exact, SEARCH, SEARCH_RETRY, SEARCH_REFERENCE, "!" + MATCHES + ".innerText.includes('Requested')");
            try (var store = new SqlitePullRequestRepositoryAdapter(jdbc, 1, 8)) {
                store.setReadPermission(repository, operator, false).block();
            }
            checkpoint = browser.markObservations();
            browser.keyboardActivate(SEARCH_RETRY, "Retry after management is revoked");
            expect(browser, checkpoint, exact, 403);
            browser.waitForExpression("document.querySelector('.pull-request-title')?.textContent === 'Another review'"
                            + " && !document.querySelector('.reviewers-panel,[data-request-reviewer],[data-remove-reviewer]')",
                    "Fresh admission removes reviewer management and preserves the readable PR");
        }
    }

    private static void failInternalRead(ReqWeb003CdpBrowser browser, String jdbc, URI href, String action,
            String retry, String reference, String cleared) throws Exception {
        InternalReadFailure.withMissingAssignments(jdbc, records -> {
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(action, "Read the selected reviewer window with the assignment table unavailable");
            expect(browser, checkpoint, href, 500);
            browser.waitForText(retry.equals(LIST_RETRY) ? "Reviewers unavailable" : "Reviewer search unavailable");
            InternalReadFailure.requireLoggedReference(browser, reference, records);
            browser.waitForExpression("!!" + retry + " && document.activeElement === " + retry + " && " + cleared
                            + " && document.querySelector('.reviewers-panel').innerText.includes('server log')"
                            + " && !/SQLITE|unavailable_review_page_fixture/.test(document.querySelector('.reviewers-panel').innerText)",
                    "The affected reviewer read shows only safe log guidance and focuses its retry");
        });
    }

    private static void assertTypedProblem(URI href) throws Exception {
        var result = HttpClient.newHttpClient().send(HttpRequest.newBuilder(href).GET().build(), HttpResponse.BodyHandlers.ofString());
        check(result.statusCode() == 503, "A locked reviewer page returned HTTP " + result.statusCode());
        var body = result.body();
        var problem = JsonMapper.builder().build().readTree(body);
        check(result.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                        && problem.path("status").asInt() == 503 && problem.path("type").asString().equals(
                                "urn:magrathea-git:problem:review-read-unavailable")
                        && !body.contains("SQLITE") && !body.contains("Shared") && !body.contains(href.getRawQuery()),
                "Reviewer contention disclosed details or lacked its temporary problem type");
    }

    private static void busy(ReqWeb003CdpBrowser browser, String jdbc, URI href, String action, String retry, String cleared)
            throws Exception {
        ReviewStoreLock.duringWriteReservation(jdbc, () -> {
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(action, "Read the selected reviewer window while SQLite is busy");
            expect(browser, checkpoint, href, 503);
            browser.waitForExpression("!!" + retry + " && document.activeElement === " + retry + " && " + cleared,
                    "The busy reviewer read clears earlier results and focuses its retry");
            check(Boolean.TRUE.equals(browser.evaluate("(() => { const button = " + retry
                    + "; const copy = button.parentElement.querySelector('.status-copy');"
                    + " return button.getBoundingClientRect().top >= copy.getBoundingClientRect().bottom; })()")),
                    "The reviewer retry action must sit below its message in the narrow panel");
        });
    }

    private static void expectProvider(ReqWeb003CdpBrowser browser) {
        browser.waitForExpression(MATCHES + "?.innerText.includes('" + ISSUER + "') && "
                + MATCHES + "?.innerText.includes('Requested')", "The exact assigned candidate is restored");
    }

    private static void expect(ReqWeb003CdpBrowser browser, ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, URI href, int status) {
        String path = href.getRawPath() + "?" + href.getRawQuery();
        check(browser.waitFor(() -> {
            var observations = browser.observationsSince(checkpoint);
            return observations.requests().stream().anyMatch(request -> path.equals(request.pathAndQuery()) && !request.authorizationPresent())
                    && observations.responses().stream().anyMatch(response -> path.equals(response.pathAndQuery()) && status == response.status());
        }, "The exact no-login reviewer read returns HTTP " + status), "No HTTP " + status + " for " + path);
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    public static void request(URI page, String principal) throws Exception {
        try (var browser = ReqWeb003CdpBrowser.launch()) {
            browser.setViewport(1440, 900, false);
            browser.navigate(page.toString());
            browser.waitForText("No reviewers requested");
            browser.keyboardActivate("document.querySelector('[data-find-reviewer]')", "Find a reviewer");
            browser.evaluate("document.querySelector('[name=reviewerSubject]').value='Reviewer'");
            browser.keyboardActivate("document.querySelector('[data-search-reviewer]')", "Search");
            browser.waitForExpression("document.querySelectorAll('[data-request-reviewer]').length === 1", "Only the eligible subject is offered");
            browser.keyboardActivate("document.querySelector('[data-request-reviewer]')", "Request review");
            browser.waitForExpression("!!document.querySelector('[data-assigned-reviewer=\"" + principal + "\"]')", "Assignment recorded");
            boolean singleLine = Boolean.TRUE.equals(browser.evaluate("""
                    (() => {
                      const range = document.createRange();
                      range.selectNodeContents(document.querySelector('[data-remove-reviewer]'));
                      return range.getClientRects().length === 1;
                    })()
                    """));
            if (!singleLine) throw new AssertionError("The desktop Remove label wraps within its button");
            browser.reload();
            browser.waitForExpression("document.querySelector('[data-assigned-reviewer=\"" + principal + "\"]')?.innerText.includes('Reviewer')", "Assignment restored");
        }
    }

    public static void disambiguate(URI page, String last) throws Exception {
        try (var browser = ReqWeb003CdpBrowser.launch()) {
            browser.setViewport(1440, 900, false);
            browser.navigate(page.toString());
            browser.waitForExpression("document.querySelectorAll('[data-assigned-reviewer]').length === 20", "First 20 assignments");
            browser.keyboardActivate("document.querySelector('[data-find-reviewer]')", "Find reviewer");
            browser.evaluate("document.querySelector('[name=reviewerSubject]').value='Shared'");
            browser.keyboardActivate("document.querySelector('[data-search-reviewer]')", "Search for the shared subject");
            browser.waitForExpression("!document.querySelector('[name=reviewerIssuer]').parentElement.hidden", "Provider selection");
            browser.evaluate("document.querySelector('[name=reviewerIssuer]').value='https://team-20.example'");
            browser.keyboardActivate("document.querySelector('[data-search-reviewer]')", "Search by provider");
            browser.waitForExpression("document.querySelector('[data-request-reviewer]')?.parentElement.innerText.includes('https://team-20.example')", "Exact provider");
            browser.keyboardActivate("document.querySelector('[data-request-reviewer]')", "Request the selected reviewer");
            browser.waitForExpression("!!document.querySelector('[data-next-reviewers]')", "Next page available");
            browser.keyboardActivate("document.querySelector('[data-next-reviewers]')", "Next reviewers");
            browser.waitForExpression("document.querySelectorAll('[data-assigned-reviewer]').length === 1 && !!document.querySelector('[data-assigned-reviewer=\"" + last + "\"]')", "Final reviewer");
            browser.keyboardActivate("document.querySelector('[data-first-reviewers]')", "First reviewers");
            browser.waitForExpression("document.querySelectorAll('[data-assigned-reviewer]').length === 20", "First page restored");
        }
    }

    public static void remove(URI page, String principal) throws Exception {
        try (var browser = ReqWeb003CdpBrowser.launch()) {
            browser.setViewport(390, 844, true);
            browser.navigate(page.toString());
            String button = "document.querySelector('[data-assigned-reviewer=\"" + principal + "\"] [data-remove-reviewer]')";
            browser.waitForExpression("!!" + button, "Assigned reviewer");
            if (!Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth"))) {
                throw new AssertionError("Reviewers exceeds the mobile viewport");
            }
            browser.physicalClick(button, "Remove review request");
            browser.waitForText("No reviewers requested");
            browser.reload();
            browser.waitForText("No reviewers requested");
        }
    }
}
