package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class DefaultCodeRecoveryJourney {
    private static final String FIRST = "refs/heads/release-line";
    private static final String NEXT = "refs/heads/release-next";
    private static final String FALLBACK_TAG = "refs/tags/fallback-required";
    private static final String OBJECT_PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String REFS = "/refs?branchLimit=64&tagLimit=64";
    private static final String REVISION_RETRY = "[data-revision-load-retry] button";
    private static final String TREE_RETRY = "#repository-files [data-read-issue] button";
    private static final String CODE_TAB = "document.querySelector('[data-widget-id=\"code-navigation\"]')";
    private static final String COMMITS_TAB = "document.querySelector('[data-widget-id=\"commits-navigation\"]')";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path hosted;
    private final Path seed;
    private final String api;
    private final String repositoryUrl;
    private final String code;
    private String first;
    private String next;
    private String fallbackTag;

    DefaultCodeRecoveryJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path hosted, Path seed) {
        this.steps = steps;
        this.browser = browser;
        this.hosted = hosted;
        this.seed = seed;
        this.api = "/api/repositories/" + repository;
        this.repositoryUrl = origin + "/#/repositories/" + repository;
        this.code = repositoryUrl + "/code";
    }

    void publish() throws Exception {
        git("switch", "-c", "release-line");
        Files.writeString(seed.resolve("captured.txt"), "Captured default content\n");
        git("add", "captured.txt");
        git("commit", "--no-gpg-sign", "-m", "Captured default");
        first = git("rev-parse", "HEAD");
        git("switch", "-c", "release-next");
        git("rm", "captured.txt");
        Files.writeString(seed.resolve("replacement.txt"), "Replacement default content\n");
        git("add", "replacement.txt");
        git("commit", "--no-gpg-sign", "-m", "Replacement default");
        next = git("rev-parse", "HEAD");
        hostedGit("-c", "fetch.unpackLimit=1000", "fetch", "--no-tags", "--no-auto-maintenance", seed.toUri().toString(),
                FIRST + ":" + FIRST, NEXT + ":" + NEXT);
        defaultTo(FIRST);
        require(!first.equals(next) && hostedGit("ls-tree", "--name-only", first, "--", "captured.txt").equals("captured.txt")
                && hostedGit("ls-tree", "--name-only", next, "--", "replacement.txt").equals("replacement.txt"),
                "The Git default branches must have distinct commits and roots");
    }

    void checkMissingTip() throws Exception {
        withoutObject(first, () -> {
            require(hostedGit("symbolic-ref", "HEAD").equals(FIRST) && hostedGit("rev-parse", "HEAD").equals(first),
                    "The missing object must still be the recorded Git default target");
            expectObjectProblem("/tree", first);
            expectObjectProblem(REFS, first);
            expectObjectProblem("/commits", first);
            steps.assertRevisionFailure("/tree?commitId=" + "f".repeat(40), 404);
        });
    }

    void recoverFromRevisions() throws Exception {
        recoverInitialCode();
        browser.reload();
        awaitCode(next, "replacement.txt", "captured.txt");
    }

    void recoverInitialCode() throws Exception {
        browser.setViewport(390, 844, true);
        var initial = browser.markObservations();
        withoutObject(first, () -> {
            openFailedDefault();
            require(browser.waitFor(() -> {
                var responses = browser.observationsSince(initial).responses();
                return responses.stream().anyMatch(reply -> reply.status() == 503 && reply.pathAndQuery().equals(api + "/commits"))
                        && responses.stream().anyMatch(reply -> (reply.status() == 200 || reply.status() == 403)
                                && reply.pathAndQuery().equals(api + "/pull-requests"));
            }, "Initial history fails while the independent review list settles"), "Initial history and review reads did not settle");
        });
        var checkpoint = browser.markObservations();
        Object length = browser.evaluate("history.length");
        holdNextTreeRead();
        browser.keyboardActivate("document.querySelector('" + REVISION_RETRY + "')", "Retry the initial Git revisions");
        browser.waitForExpression("typeof window.defaultTreeRetry?.release === 'function'",
                "Initial revision recovery requests the root tree");
        try {
            String capturedRequest = api + treeRead(first);
            require(capturedRequest.equals(browser.evaluate("window.defaultTreeRetry.request")),
                    "The root request must use the default commit captured by the successful ref retry");
            require(browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> reply.status() == 200
                    && (api + REFS).equals(reply.pathAndQuery())), "The retry must reread the authorized Git ref relation");
            defaultTo(NEXT);
            require(hostedGit("rev-parse", "HEAD").equals(next), "Git HEAD must move before the root request reaches the server");
        } finally {
            browser.evaluate("window.defaultTreeRetry.release()");
        }
        awaitCode(first, "captured.txt", "replacement.txt");
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream().anyMatch(reply ->
                        reply.status() == 200 && reply.pathAndQuery().equals(api + "/commits?commitId=" + first)),
                "The exact recovered history settles"), "Recovery did not read history at the selected commit");
        browser.waitForExpression("document.activeElement === document.querySelector('#repository-revision')",
                "Keyboard focus returns to the recovered revision selector");
        require(code.equals(browser.evaluate("location.href")) && length.equals(browser.evaluate("history.length"))
                && Boolean.TRUE.equals(browser.evaluate("window.defaultTreeRetry != null")),
                "Initial revision retry must keep the document and Code history entry");
        var requests = browser.observationsSince(checkpoint).requests();
        require(requests.stream().noneMatch(request -> request.pathAndQuery().contains("/pull-requests")),
                "Recovery must preserve the review panel without issuing another collection request");
        require(steps.revisionJson("/tree").path("commitId").asText().equals(next),
                "A new native default tree observation must see the moved HEAD");
    }

    void openCapturedHistory() throws Exception {
        String history = revision("commits");
        require(history.equals(browser.evaluate(COMMITS_TAB + "?.href")),
                "A recovered Code view must advertise the captured history link");
        Object length = browser.evaluate("history.length");
        require(Boolean.TRUE.equals(browser.evaluate(CODE_TAB + "?.getAttribute('aria-current') === 'page'"
                + " && (" + CODE_TAB + ".href == null || " + CODE_TAB + ".href === '" + code + "')")),
                "The active Code tab must represent the current location");
        if (code.equals(browser.evaluate(CODE_TAB + "?.href"))) {
            browser.keyboardActivate(CODE_TAB, "Activate the current Code tab");
        }
        awaitCode(first, "captured.txt", "replacement.txt");
        require(code.equals(browser.evaluate("location.href")) && length.equals(browser.evaluate("history.length")),
                "Activating the selected Code tab must keep the visible snapshot and URL");
        browser.keyboardActivate(COMMITS_TAB, "Open the captured history from Code");
        awaitHistory(history, first);
    }

    void checkHistoryAddresses() throws Exception {
        String history = revision("commits");
        browser.reload();
        awaitHistory(history, first);
        require(revision("code").equals(browser.evaluate(CODE_TAB + "?.href")), "Captured history must link back to its exact Code revision");
        browser.keyboardActivate(CODE_TAB, "Return to the captured Code revision");
        awaitCode(first, "captured.txt", "replacement.txt");
        require(revision("code").equals(browser.evaluate("location.href")), "The Code link must carry the captured commit");
        browser.navigate(code);
        awaitCode(next, "replacement.txt", "captured.txt");
        String defaultHistory = repositoryUrl + "/commits";
        browser.navigate(defaultHistory);
        awaitHistory(defaultHistory, next);
        browser.navigate(history);
        awaitHistory(history, first);
    }

    void denyCapturedHistory() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-history-commit], [data-root-entry], .commit-object-link')")),
                "A denied captured history disclosed revision content");
        var response = steps.get(api + "/commits?commitId=" + first);
        require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains(first),
                "A copied history address must recheck the current READ grant");
    }

    void moveHeadAfterFallbackRoot() throws Exception {
        publishFallbackTag();
        browser.setViewport(390, 844, true);
        withoutObject(fallbackTag, () -> {
            expectObjectProblem(REFS, fallbackTag);
            browser.navigate("about:blank");
            var checkpoint = browser.markObservations();
            browser.navigateWithStartupScript(code, fallbackReadBarrier(true));
            browser.waitForExpression("window.fallbackRead?.root?.commitId === '" + first + "'",
                    "The real fallback tree read captures the first symbolic default");
            try {
                require(first.equals(steps.revisionJson("/tree").path("commitId").asText()),
                        "Ref discovery failure must leave the original default root readable");
                defaultTo(NEXT);
                require(next.equals(steps.revisionJson("/commits").path("capturedTip").asText()),
                        "An unqualified history request must now observe the moved Git default");
            } finally {
                browser.evaluate("window.fallbackRead.release()");
            }
            require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream().anyMatch(reply ->
                            reply.status() == 200 && reply.pathAndQuery().startsWith(api + "/commits")),
                    "The browser reads real Git history after the HEAD move"), "No successful fallback history read arrived");
        });
    }

    void checkFallbackCode() {
        Object request = browser.evaluate("window.fallbackRead.history[0]");
        require((api + "/commits?commitId=" + first).equals(request),
                "Code must request history at the readable root's captured commit, received " + request);
        require(Boolean.TRUE.equals(browser.evaluate("window.fallbackRead.history.length === 1 && window.fallbackRead.startedBeforeRoot === false")),
                "Code must issue one history request after it receives the readable root");
        awaitCode(first, "captured.txt", "replacement.txt");
        require(revision("commits").equals(browser.evaluate(COMMITS_TAB + "?.href"))
                && code.equals(browser.evaluate("location.href")), "The fallback keeps Code's address and advertises exact history");
    }

    void recoverFallbackRefs() throws Exception {
        var recovery = new RepositoryReadRecovery(browser, hosted, ".repository-primary", "/refs", "#repository-revision",
                "[data-revision-load-retry]");
        var observed = recovery.recover(api + REFS, "document.querySelector('#repository-revision')");
        require(observed.requests().stream().noneMatch(request -> request.pathAndQuery().contains("/tree?")
                || request.pathAndQuery().contains("/commits?")), "Revision retry must preserve the successful fallback reads");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('#repository-revision option[value=\"" + NEXT
                + "\"]')?.dataset.commitId === '" + next + "'")), "Ref retry must expose the current native default choice");
        awaitCode(first, "captured.txt", "replacement.txt");
    }

    void checkIndependentDefaultHistory() throws Exception {
        String nextTree = hostedGit("rev-parse", next + "^{tree}");
        withoutObject(fallbackTag, () -> withoutObject(nextTree, () -> {
            expectObjectProblem(REFS, fallbackTag);
            expectObjectProblem("/tree", nextTree);
            browser.reload();
            browser.waitForExpression("!!document.querySelector('#repository-files [data-read-issue=snapshot-object-unavailable]')"
                    + " && !!document.querySelector('[data-latest-commit=\"" + next + "\"]')",
                    "Code keeps independent Git history when no default root can be displayed");
            String location = repositoryUrl + "/commits";
            browser.navigate(location);
            awaitHistory(location, next);
        }));
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    void openCommitsWhileCodeWaits() throws Exception {
        publishFallbackTag();
        browser.setViewport(390, 844, true);
        withoutObject(fallbackTag, () -> {
            expectObjectProblem(REFS, fallbackTag);
            browser.navigate("about:blank");
            browser.navigateWithStartupScript(code, fallbackReadBarrier(false));
            browser.waitForExpression("window.fallbackRead?.root?.commitId === '" + first + "'"
                    + " && " + COMMITS_TAB + "?.tagName === 'A'", "Code holds its first root while the Commits link is available");
            try {
                defaultTo(NEXT);
                require(next.equals(steps.revisionJson("/commits").path("capturedTip").asText()),
                        "The live history must now resolve the new symbolic default");
                browser.keyboardActivate(COMMITS_TAB, "Open default Commits while Code is still loading");
                awaitHistory(repositoryUrl + "/commits", next);
                require(Boolean.TRUE.equals(browser.evaluate("window.fallbackRead.released === false")),
                        "The standalone history must settle independently of the prior Code root");
            } finally {
                browser.evaluate("window.fallbackRead.release()");
            }
            browser.waitForExpression("window.fallbackRead.afterRootDelivery === true", "The old root response has reached the browser");
        });
    }

    void checkSupersededCodeRoot() throws Exception {
        awaitHistory(repositoryUrl + "/commits", next);
        require(Boolean.TRUE.equals(browser.evaluate("window.fallbackRead.history.length === 1"
                + " && window.fallbackRead.history[0] === '" + api + "/commits'"
                + " && !window.fallbackRead.documents.includes('" + first + "')")),
                "The superseded Code root must start neither exact history nor a project document read for its old commit");
    }

    void returnToFreshCode() throws Exception {
        withoutObject(fallbackTag, () -> {
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(CODE_TAB, "Return to the current default Code view");
            awaitCode(next, "replacement.txt", "captured.txt");
            require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream().anyMatch(reply ->
                            reply.status() == 200 && reply.pathAndQuery().equals(api + "/commits?commitId=" + next)),
                    "Returning Code obtains exact history for the current root"), "No exact Code history arrived");
            require(code.equals(browser.evaluate("location.href"))
                    && (repositoryUrl + "/revision/" + next + "/commits").equals(browser.evaluate(COMMITS_TAB + "?.href")),
                    "The newly captured Code view must keep its address and link to its exact history");
            var requests = browser.observationsSince(checkpoint).requests();
            require(requests.stream().filter(request -> request.pathAndQuery().startsWith(api + "/tree?")).count() == 1
                    && requests.stream().filter(request -> request.pathAndQuery().startsWith(api + "/commits")).count() == 1,
                    "Returning Code must perform one root read and one exact history read");
        });
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    private void publishFallbackTag() throws Exception {
        git("tag", "-am", "Required discovery object", "fallback-required", first);
        hostedGit("-c", "fetch.unpackLimit=1000", "fetch", "--no-tags", "--no-auto-maintenance",
                seed.toUri().toString(), FALLBACK_TAG + ":" + FALLBACK_TAG);
        OpeningReviewJourney.finishHostedFixture(hosted);
        fallbackTag = hostedGit("rev-parse", FALLBACK_TAG);
        require(hostedGit("cat-file", "-t", fallbackTag).equals("tag"), "The fixture must publish a native annotated tag");
    }

    private String fallbackReadBarrier(boolean holdHistory) {
        return """
                (() => {
                  const fetch = window.fetch;
                  const read = window.fallbackRead = { history: [], documents: [], released: false, startedBeforeRoot: false };
                  const gate = new Promise(resolve => {
                    read.release = () => { read.released = true; resolve(); };
                  });
                  window.fetch = async (input, options) => {
                    const url = new URL(input, location.origin);
                    if (url.pathname === '%s/commits') {
                      read.history.push(url.pathname + url.search);
                      if (!read.released) read.startedBeforeRoot = true;
                      if (%s) await gate;
                    }
                    if (url.pathname === '%s/file') {
                      read.documents.push(url.searchParams.get('commitId'));
                    }
                    const response = await fetch.call(window, input, options);
                    if (url.pathname === '%s/tree' && response.ok && read.root == null) {
                      read.root = await response.clone().json();
                      await gate;
                      requestAnimationFrame(() => requestAnimationFrame(() => { read.afterRootDelivery = true; }));
                    }
                    return response;
                  };
                })()
                """.formatted(api, holdHistory, api, api);
    }

    private String revision(String section) {
        return repositoryUrl + "/revision/" + first + "/" + section;
    }

    private void awaitHistory(String location, String commit) throws Exception {
        var expected = hostedGit("rev-list", commit).lines().toList();
        String expectedJson = JSON.writeValueAsString(expected);
        browser.waitForExpression("location.href === '" + location + "'"
                + " && JSON.stringify(Array.from(document.querySelectorAll('[data-history-commit]'), row => row.dataset.historyCommit)) === '"
                + expectedJson + "'", "History retains the exact native Git commit window");
    }

    void recoverCapturedTree() throws Exception {
        String root = hostedGit("rev-parse", next + "^{tree}");
        withoutObject(root, () -> {
            browser.reload();
            browser.waitForExpression("!!document.querySelector('#repository-revision')"
                    + " && !!document.querySelector('#repository-files [data-read-issue=snapshot-object-unavailable] button')",
                    "A known default commit remains selected during an unavailable root tree read");
            defaultTo(FIRST);
        });
        var recovery = new RepositoryReadRecovery(browser, hosted, "#repository-files", "/tree", "[data-root-entry]",
                "[data-read-issue]");
        var observed = recovery.recover(api + treeRead(next), "document.querySelector('#repository-files')");
        require(observed.requests().stream().noneMatch(request -> request.pathAndQuery().contains("/refs?")
                || request.pathAndQuery().contains("/commits?")), "A scoped tree retry must preserve available ref and history reads");
        awaitCode(next, "replacement.txt", "captured.txt");
    }

    void denyRetry() throws Exception {
        withoutObject(first, () -> {
            openFailedDefault();
            steps.removeCurrentRepositoryReadGrant();
            var checkpoint = browser.markObservations();
            browser.keyboardActivate("document.querySelector('" + REVISION_RETRY + "')", "Retry initial revisions after READ revocation");
            browser.waitForExpression("document.querySelector('[data-revision-load-status]')?.textContent.includes('Repository references unavailable')"
                    + " && !document.querySelector('#repository-files [data-root-entry], [data-latest-commit], "
                    + REVISION_RETRY + ", " + TREE_RETRY + ", [data-read-issue=snapshot-object-unavailable]')",
                    "Denied initial recovery removes prior snapshot guidance and publishes no Git content");
            var observations = browser.observationsSince(checkpoint);
            require(observations.responses().stream().anyMatch(reply -> (api + REFS).equals(reply.pathAndQuery())
                    && (reply.status() == 403 || reply.status() == 404))
                    && observations.requests().stream().noneMatch(request -> request.pathAndQuery().contains("/tree")),
                    "Denied revision retry must stop before reading the Code tree");
        });
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    private void openFailedDefault() {
        if (code.equals(browser.evaluate("location.href"))) browser.reload();
        else browser.navigate(code);
        browser.waitForExpression("!!document.querySelector('" + REVISION_RETRY + "')"
                + " && !!document.querySelector('#repository-files [data-read-issue=snapshot-object-unavailable] button')"
                + " && !document.querySelector('#repository-files [data-root-entry], .repository-setup')",
                "The recorded default failure withholds initial Git files and empty repository setup");
    }

    private void awaitCode(String oid, String expected, String other) {
        browser.waitForExpression("document.querySelector('#repository-files [data-root-entry=\"" + expected + "\"]')"
                + " && !document.querySelector('#repository-files [data-root-entry=\"" + other + "\"]')"
                + " && !!document.querySelector('[data-latest-commit=\"" + oid + "\"]')",
                "Code entries and latest history identify the same captured Git commit");
    }

    private void holdNextTreeRead() {
        browser.evaluate("""
                (() => {
                  const fetch = window.fetch;
                  window.fetch = async (input, options) => {
                    const url = new URL(input, location.origin);
                    if (url.pathname === '%s/tree') {
                      window.fetch = fetch;
                      window.defaultTreeRetry = { request: url.pathname + url.search };
                      await new Promise(resolve => { window.defaultTreeRetry.release = resolve; });
                    }
                    return fetch.call(window, input, options);
                  };
                })()
                """.formatted(api));
    }

    private void expectObjectProblem(String endpoint, String object) throws Exception {
        var response = steps.get(api + endpoint);
        var body = JSON.readTree(response.body());
        require(response.statusCode() == 503 && OBJECT_PROBLEM.equals(body.path("type").asText()),
                endpoint + " must identify the required default object failure, received HTTP " + response.statusCode()
                        + " " + body.path("type").asText());
        require(response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !body.has("defaultBranch") && !body.has("entries") && !body.has("commits")
                && !response.body().contains(object) && !response.body().contains(hosted.toString()),
                "The failed default observation exposed partial content or an internal path");
    }

    private void defaultTo(String ref) throws Exception {
        hostedGit("symbolic-ref", "HEAD", ref);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private static String treeRead(String oid) {
        return "/tree?commitId=" + oid + "&lastChanges=include";
    }

    private String hostedGit(String... args) throws Exception {
        var command = new ArrayList<>(List.of("--git-dir=" + hosted));
        command.addAll(List.of(args));
        return git(command.toArray(String[]::new));
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), seed).strip();
    }

    private void withoutObject(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolveSibling("withheld-code-object-" + oid);
        Files.move(object, withheld);
        try {
            action.run();
        } finally {
            Files.move(withheld, object);
        }
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }

    private static void require(boolean valid, String description) {
        if (!valid) throw new AssertionError(description);
    }
}
