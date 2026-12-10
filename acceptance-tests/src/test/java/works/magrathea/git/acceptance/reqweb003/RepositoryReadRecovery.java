package works.magrathea.git.acceptance.reqweb003;

import java.nio.file.Files;
import java.nio.file.Path;

final class RepositoryReadRecovery {
    private static final String PATCH_REFERENCE = "[data-patch-error-reference]";
    private final ReqWeb003CdpBrowser browser;
    private final Path hosted;
    private final String view;
    private final String endpoint;
    private final String artifacts;
    private final String retry;

    RepositoryReadRecovery(ReqWeb003CdpBrowser browser, Path hosted, String view, String endpoint, String artifacts) {
        this(browser, hosted, view, endpoint, artifacts, "[data-file-inspection-retry]");
    }

    RepositoryReadRecovery(ReqWeb003CdpBrowser browser, Path hosted, String view, String endpoint, String artifacts, String retryPanel) {
        this.browser = browser;
        this.hosted = hosted;
        this.view = view;
        this.endpoint = endpoint;
        this.artifacts = artifacts;
        this.retry = "document.querySelector('" + retryPanel + " button')";
    }

    String failNextWindow(String next) throws Exception {
        String destination = (String) browser.evaluate(next + ".href");
        return failRead(destination, () -> browser.physicalClick(next, "Open the selected Git view during a storage outage"));
    }

    String failRead(String destination, Runnable open) throws Exception {
        return failRead(destination, open, null);
    }

    String failRead(String destination, Runnable open, String exactRequest) throws Exception {
        Path offline = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, offline);
        try {
            var checkpoint = browser.markObservations();
            open.run();
            browser.waitForExpression("location.href===" + js(destination)
                    + " && !!document.querySelector('" + view + " [role=alert]')", "Terminal failure on the selected window");
            var observed = browser.observationsSince(checkpoint).responses();
            var response = observed.stream()
                    .filter(reply -> reply.status() == 503 && (reply.pathAndQuery().contains(endpoint + "?")
                            || reply.pathAndQuery().endsWith(endpoint))
                            && (exactRequest == null || exactRequest.equals(reply.pathAndQuery())))
                    .findFirst().orElseThrow(() -> new AssertionError("Expected a real storage failure from " + endpoint + ": " + observed));
            check("document.body.innerText.includes('Git storage is temporarily unavailable.') && !!" + retry
                    + " && !document.querySelector('" + artifacts + "')", "Failure retained stale rows or provided no retry");
            return response.pathAndQuery();
        } finally {
            Files.move(offline, hosted);
        }
    }

    void failInternalPatch(String destination, Runnable open, String request, Path catalog) throws Exception {
        failInternalRead(destination, open, request, catalog, PATCH_REFERENCE, endpoint.equals("/compare") ? "/refs?" : null);
    }

    void failInternalRead(String destination, Runnable open, String request, Path catalog, String reference, String independentRead)
            throws Exception {
        holdExactRead(request);
        var checkpoint = browser.markObservations();
        open.run();
        waitForHeldRead(destination);
        if (independentRead != null && !browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                    .anyMatch(reply -> reply.status() == 200 && reply.pathAndQuery().contains(independentRead)),
                    "The independent authorized read completed before the failure")) {
            throw new AssertionError("The view did not finish its independent read before the selected failure");
        }
        InternalReadFailure.withMissingRepositoryGrants("jdbc:sqlite:" + catalog, records -> {
            sendHeldRead();
            if (!browser.waitFor(() -> {
                var observed = browser.observationsSince(checkpoint);
                return observed.requests().stream().anyMatch(read -> request.equals(read.pathAndQuery()) && !read.authorizationPresent())
                        && observed.responses().stream().anyMatch(reply -> reply.status() == 500 && request.equals(reply.pathAndQuery()));
            }, "The no-login content read returns HTTP 500 from the application")) {
                throw new AssertionError("The exact no-login content read did not receive HTTP 500");
            }
            browser.waitForExpression("[...document.querySelectorAll(" + js(view + " [role=status]," + view + " [role=alert]," + view + "[aria-live]")
                            + ")].some(status => /unavailable|could not be loaded/i.test(status.textContent))",
                    "The selected content failure is presented");
            InternalReadFailure.requireLoggedReference(browser, "document.querySelector(" + js(reference + " code") + ")", records);
            check("!!" + retry + " && !document.querySelector('" + artifacts + "')"
                    + " && document.querySelector('" + view + " [role=alert]').textContent.includes('server log')",
                    "The failed view must clear stale data and explain how to retry and find the log record");
        });
    }

    void failSelectedStorageRead(String destination, Runnable open, String request) throws Exception {
        holdExactRead(request);
        var checkpoint = browser.markObservations();
        open.run();
        waitForHeldRead(destination);
        Path offline = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, offline);
        try {
            sendHeldRead();
            browser.waitForExpression("document.querySelector(" + js(view + " [role=alert]")
                    + ")?.textContent.includes('Git storage is temporarily unavailable.')", "The selected view explains the storage outage");
            check("!!" + retry + " && !document.querySelector('" + artifacts + "')", "The storage failure retained stale data or omitted retry");
            if (!browser.observationsSince(checkpoint).responses().stream()
                    .anyMatch(reply -> reply.status() == 503 && request.equals(reply.pathAndQuery()))) {
                throw new AssertionError("The selected content read did not receive HTTP 503");
            }
        } finally {
            Files.move(offline, hosted);
        }
    }

    private void holdExactRead(String request) {
        // Let the routed metadata load before interrupting the exact content read.
        browser.evaluate("""
                (() => {
                  const exact = %s;
                  const fetch = window.fetch;
                  window.fetch = async (input, options) => {
                    const url = new URL(input, location.origin);
                    if (url.pathname + url.search === exact) {
                      window.fetch = fetch;
                      await new Promise(resolve => { window.sendFixtureContentRead = resolve; });
                    }
                    return fetch.call(window, input, options);
                  };
                })()
                """.formatted(js(request)));
    }

    private void waitForHeldRead(String destination) {
        browser.waitForExpression("location.href===" + js(destination) + " && typeof window.sendFixtureContentRead==='function'",
                "The selected repository view is ready to send its exact content request");
    }

    private void sendHeldRead() {
        browser.evaluate("window.sendFixtureContentRead(); delete window.sendFixtureContentRead;");
    }

    void requireClearedPatchReference() {
        requireClearedReference(PATCH_REFERENCE);
    }

    void requireClearedReference(String reference) {
        check("!document.querySelector(" + js(reference) + ")", "The view retained an obsolete error reference");
    }

    ReqWeb003CdpBrowser.ActionObservations recover(String request, String focus) {
        Object location = browser.evaluate("location.href");
        Object history = browser.evaluate("history.length");
        browser.evaluate("window.fileInspectionDocument = true");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(retry, "Retry the pinned Git read");
        browser.waitForExpression("!!" + focus + " && document.activeElement===" + focus, "Focus restored to the first recovered row");
        if (!location.equals(browser.evaluate("location.href")) || !history.equals(browser.evaluate("history.length"))
                || !Boolean.TRUE.equals(browser.evaluate("window.fileInspectionDocument===true"))
                || browser.observationsSince(checkpoint).responses().stream().noneMatch(reply -> reply.status() == 200
                && request.equals(reply.pathAndQuery()))) {
            throw new AssertionError("Retry did not preserve the exact request and browser location");
        }
        return browser.observationsSince(checkpoint);
    }

    void denied() {
        denied("You do not have read access to this file.");
    }

    void denied(String message) {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(retry, "Retry after revoking repository access");
        browser.waitForText(message);
        check("!" + retry + " && !document.querySelector('" + artifacts + "')", "Denied read retained rows or actions");
        if (browser.observationsSince(checkpoint).responses().stream().noneMatch(reply -> reply.status() == 403
                && reply.pathAndQuery().contains(endpoint + "?"))) {
            throw new AssertionError("Retry did not reach current read authorization");
        }
    }

    private void check(String behavior, String failure) {
        if (!Boolean.TRUE.equals(browser.evaluate(behavior))) throw new AssertionError(failure);
    }

    private static String js(String value) {
        return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(value);
    }
}
