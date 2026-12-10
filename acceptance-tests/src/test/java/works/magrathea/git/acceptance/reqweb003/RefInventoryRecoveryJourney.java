package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.IntPredicate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RefInventoryRecoveryJourney {
    private static final String TERM = "a-window";
    private static final String LAST = "a-window-64";
    private static final String BRANCH_REF = "refs/heads/" + LAST;
    private static final String TAG_REF = "refs/tags/" + LAST;
    private static final String INNER_TAG = "inventory-inner";
    private static final String OBJECT_PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String RETRY = "document.querySelector('[data-ref-inventory-retry] button')";
    private static final String REFERENCE = "[data-ref-inventory-error-reference]";
    private static final Inventory BRANCHES = new Inventory("branches", "branch", "heads");
    private static final Inventory TAGS = new Inventory("tags", "tag", "tags");

    private final ReqWeb003CdpBrowser browser;
    private final OpenDevelopmentAccessSteps steps;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private final Path seed;
    private final String originalTip;
    private String tagContinuation;
    private String branchTip;
    private String innerTag;
    private String outerTag;
    private String taggedCommit;

    RefInventoryRecoveryJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository,
            Path hosted, Path seed, String originalTip) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        this.seed = seed;
        this.originalTip = originalTip;
    }

    void seedObjectFaults() throws Exception {
        var environment = new HashMap<>(steps.gitEnvironment());
        String at = git("show", "-s", "--format=%cI", originalTip);
        environment.put("GIT_AUTHOR_DATE", at);
        environment.put("GIT_COMMITTER_DATE", at);
        String tree = git("rev-parse", originalTip + "^{tree}");
        branchTip = steps.runAt(List.of("git", "commit-tree", tree, "-p", originalTip, "-m", "Capture the last activity row"),
                environment, seed).strip();
        taggedCommit = git("commit-tree", tree, "-p", originalTip, "-m", "Record the nested tag target");
        git("update-ref", BRANCH_REF, branchTip);
        git("tag", "-a", "-m", "Inner inventory tag", INNER_TAG, taggedCommit);
        git("-c", "advice.nestedTag=false", "tag", "-a", "-m", "Outer inventory tag", LAST, INNER_TAG);
        innerTag = git("rev-parse", "refs/tags/" + INNER_TAG);
        outerTag = git("rev-parse", TAG_REF);
        git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-tags", "--no-auto-maintenance",
                seed.toUri().toString(), "+" + BRANCH_REF + ":" + BRANCH_REF, "+" + TAG_REF + ":" + TAG_REF);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void recoverMissingBranchTip() throws Exception {
        openInventory(BRANCHES);
        String request = nextRequest(search(BRANCHES), BRANCHES);
        require(request.contains("activity=active") && request.contains("activityAsOf="), "Expected an activity-scoped continuation");
        String ordinaryFirst = endpoint(BRANCHES) + "branchLimit=64&q=" + TERM;
        var expected = read(ordinaryFirst).path("branches");
        withoutObject(branchTip, () -> {
            requireRecordedRef(BRANCH_REF, branchTip);
            requireObjectFailure(request, branchTip);
            require(expected.equals(read(ordinaryFirst).path("branches")), "A missing tip outside the ordinary window changed its rows");
            openFailedPage(BRANCHES, request);
        });
        recovery(BRANCHES).recover(request, BRANCHES.pageTwoStatus());
        checkLastPage(BRANCHES, branchTip);
    }

    void recoverMissingTagObjects() throws Exception {
        openInventory(TAGS);
        String first = search(TAGS);
        String request = nextRequest(first, TAGS);
        var expected = read(request).path("tags");
        require(git("rev-parse", TAG_REF + "^{}").equals(taggedCommit), "Native Git must peel the exact nested tag");
        var expectedFirst = read(first).path("tags");
        withoutObject(innerTag, () -> {
            requireRecordedRef(TAG_REF, outerTag);
            requireObjectFailure(request, innerTag);
            require(expectedFirst.equals(read(first).path("tags")), "A nonreturned tag changed the first window");
            openFailedPage(TAGS, request);
        });
        recovery(TAGS).recover(request, TAGS.pageTwoStatus());
        checkLastPage(TAGS, taggedCommit);
        require(expected.equals(read(request).path("tags")), "Retry changed the tag target or annotation");
        for (String oid : List.of(outerTag, taggedCommit)) {
            withoutObject(oid, () -> requireObjectFailure(request, oid));
        }
    }

    void checkDefaultAndAbsentRefs() throws Exception {
        String defaultRef = git("--git-dir=" + hosted, "symbolic-ref", "HEAD");
        git("--git-dir=" + hosted, "symbolic-ref", "HEAD", BRANCH_REF);
        try {
            String independentTag = endpoint(TAGS) + "tagLimit=64&q=" + LAST;
            var expected = read(independentTag).path("tags");
            withoutObject(branchTip, () -> {
                requireObjectFailure(endpoint(BRANCHES) + "branchLimit=64&q=not-a-ref", branchTip);
                requireObjectFailure(api("/refs?branchLimit=64&tagLimit=64&q=not-a-ref"), branchTip);
                require(expected.equals(read(independentTag).path("tags")), "Tag discovery must work without the default branch target");
            });
        } finally {
            git("--git-dir=" + hosted, "symbolic-ref", "HEAD", defaultRef);
            OpeningReviewJourney.finishHostedFixture(hosted);
        }
        require(read(endpoint(BRANCHES) + "branchLimit=64&q=not-a-ref").path("branches").path("items").isEmpty()
                && read(endpoint(TAGS) + "tagLimit=64&q=not-a-ref").path("tags").path("items").isEmpty(),
                "An absent ref name should yield an empty inventory");
        steps.assertRevisionFailure("/commits?ref=refs%2Fheads%2Fnot-a-ref", 404);
        git("--git-dir=" + hosted, "fsck", "--strict", "--no-dangling");
    }

    void denyObjectRetry() throws Exception {
        openInventory(TAGS);
        tagContinuation = nextRequest(search(TAGS), TAGS);
        withoutObject(innerTag, () -> {
            openFailedPage(TAGS, tagContinuation);
            steps.removeCurrentRepositoryReadGrant();
            checkDenied();
            var denied = steps.get(tagContinuation);
            require((denied.statusCode() == 403 || denied.statusCode() == 404) && !denied.body().contains(OBJECT_PROBLEM)
                    && !denied.body().contains(innerTag), "A denied inventory disclosed the unavailable tag object");
        });
    }

    private void openFailedPage(Inventory inventory, String request) {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(inventory.next(), "Read the exact inventory window with an unavailable Git object");
        browser.waitForText("Git could not read an object required for this revision.");
        assertRequest(checkpoint, inventory, request, status -> status == 503);
        require(Boolean.TRUE.equals(browser.evaluate("!!" + RETRY + " && !document.querySelector('" + inventory.artifacts() + "')")),
                "The failed inventory retained ref rows or lost its exact retry");
    }

    private void requireRecordedRef(String ref, String oid) throws Exception {
        require(git("--git-dir=" + hosted, "for-each-ref", "--format=%(objectname)", ref).equals(oid),
                "Native Git must still record the ref with its exact object ID");
    }

    private JsonNode read(String request) throws Exception {
        var response = steps.get(request);
        require(response.statusCode() == 200, "Expected a readable inventory, received HTTP " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private void requireObjectFailure(String request, String oid) throws Exception {
        var response = steps.get(request);
        require(response.statusCode() == 503, "Expected an unavailable ref target but received HTTP " + response.statusCode());
        var body = JSON.readTree(response.body());
        require(OBJECT_PROBLEM.equals(body.path("type").asText()) && !body.has("branches") && !body.has("tags") && !body.has("_links")
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !response.body().contains(oid) && !response.body().contains(hosted.toString()), "Unsafe or partial inventory response");
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), seed).strip();
    }

    private void withoutObject(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolveSibling("withheld-inventory-object");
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

    private String api(String path) {
        return "/api/repositories/" + repository + path;
    }

    void recoverContinuedWindows() throws Exception {
        for (Inventory inventory : List.of(BRANCHES, TAGS)) {
            openInventory(inventory);
            search(inventory);
            String request = failNext(inventory);
            require(request.contains("q=" + TERM) && request.contains("cursor="),
                    "Outage did not affect a scoped continuation: " + request);
            if (inventory == BRANCHES) {
                require(request.contains("activity=active") && request.contains("activityAsOf="),
                        "Failed branch continuation lost the selected activity scope");
            }
            recovery(inventory).recover(request, inventory.pageTwoStatus());
            checkLastPage(inventory, originalTip);
        }
    }

    void recoverUnexpectedContinuations(Path catalog) throws Exception {
        browser.allowClipboard(origin.toString());
        for (Inventory inventory : List.of(BRANCHES, TAGS)) {
            openInventory(inventory);
            browser.setViewport(390, 844, true);
            String request = failUnexpectedContinuation(inventory, catalog);
            var target = browser.evaluateMap(RETRY + ".getBoundingClientRect().toJSON()");
            require(((Number) target.get("width")).doubleValue() >= 44
                            && ((Number) target.get("height")).doubleValue() >= 44,
                    inventory.route() + " retry must have a mobile target of at least 44 by 44 CSS pixels: " + target);
            Object reference = browser.evaluate("document.querySelector('" + REFERENCE + " code').textContent");
            browser.keyboardActivate("document.querySelector('" + REFERENCE + " button')", "Copy the inventory error reference");
            browser.waitForText("Copied");
            require(reference.equals(browser.evaluate("navigator.clipboard.readText()")),
                    "Copy must preserve the exact error reference");
            recovery(inventory).recover(request, inventory.pageTwoStatus());
            recovery(inventory).requireClearedReference(REFERENCE);
            checkLastPage(inventory, originalTip);
        }
    }

    void failUnexpectedTagContinuation(Path catalog) throws Exception {
        tagContinuation = failUnexpectedContinuation(TAGS, catalog);
    }

    void failTagContinuation() throws Exception {
        search(TAGS);
        tagContinuation = failNext(TAGS);
    }

    void checkStaleAndRestart(String newTip) throws Exception {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry the original tag continuation after the tag moved");
        browser.waitForText("Tags changed. Submit the search again for the current list.");
        assertRequest(checkpoint, TAGS, tagContinuation, code -> code == 409);
        assertCleared(TAGS);
        search(TAGS);
        browser.keyboardActivate(TAGS.next(), "Open the new tag continuation");
        checkLastPage(TAGS, newTip);
    }

    void checkDenied() {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry after the repository read grant was revoked");
        browser.waitForText("Repository inventory unavailable.");
        assertRequest(checkpoint, TAGS, tagContinuation, code -> code == 403 || code == 404);
        assertCleared(TAGS);
    }

    private void openInventory(Inventory inventory) {
        browser.setViewport(inventory == BRANCHES ? 1440 : 390, inventory == BRANCHES ? 900 : 844, inventory == TAGS);
        String location = origin + "/#/repositories/" + repository + "/" + inventory.route();
        if (location.equals(browser.evaluate("location.href"))) browser.reload();
        else browser.navigate(location);
        browser.waitForExpression("!!" + inventory.row("a-window-00") + " && !!" + inventory.next(),
                "The initial inventory has settled before filtering");
    }

    private String search(Inventory inventory) {
        String input = "document.querySelector('#" + inventory.rowKind() + "-inventory-term')";
        browser.waitForExpression("!!" + input, "The inventory name filter");
        String activity = inventory == BRANCHES ? "document.querySelector('[data-branch-activity-filter]').value='active'; " : "";
        browser.evaluate(activity + input + ".value='" + TERM + "'");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + inventory.view() + " button[type=submit]')", "Search the ref inventory");
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                        .anyMatch(reply -> reply.status() == 200 && reply.pathAndQuery().startsWith(endpoint(inventory))
                                && reply.pathAndQuery().contains("q=" + TERM)
                                && (inventory != BRANCHES || reply.pathAndQuery().contains("activity=active"))),
                "The filtered first window was fetched"), "No successful filtered " + inventory.route() + " request was observed: "
                + browser.observationsSince(checkpoint).responses());
        browser.waitForExpression("!!" + inventory.next() + " && !!" + inventory.row("a-window-00")
                + " && !" + inventory.row("a-window-64"), "The first filtered inventory window");
        return assertRequest(checkpoint, inventory, null, code -> code == 200).pathAndQuery();
    }

    private String failUnexpectedContinuation(Inventory inventory, Path catalog) throws Exception {
        String first = search(inventory);
        String request = nextRequest(first, inventory);
        if (inventory == BRANCHES) {
            require(request.contains("activity=active") && request.contains("activityAsOf="),
                    "The branch continuation must retain its activity filter and captured UTC date");
        }
        String location = (String) browser.evaluate("location.href");
        recovery(inventory).failInternalRead(location,
                () -> browser.keyboardActivate(inventory.next(), "Read the exact continuation during an unexpected failure"),
                request, catalog, REFERENCE, null);
        return request;
    }

    private String nextRequest(String first, Inventory inventory) {
        String request = (String) browser.evaluate("fetch('" + first + "').then(reply => reply.json()).then(page => {"
                + "const next = new URL(page._links.next.href, location.origin); return next.pathname + next.search; })");
        require(request.startsWith(endpoint(inventory)) && request.contains("q=" + TERM) && request.contains("cursor="),
                "Expected the advertised filtered inventory continuation");
        return request;
    }

    private RepositoryReadRecovery recovery(Inventory inventory) {
        return new RepositoryReadRecovery(browser, hosted, inventory.view(), "/" + inventory.route(),
                inventory.artifacts(), "[data-ref-inventory-retry]");
    }

    private String failNext(Inventory inventory) throws Exception {
        Path unavailable = hosted.resolveSibling(hosted.getFileName() + ".inventory-unavailable");
        Files.move(hosted, unavailable);
        try {
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(inventory.next(), "Open the next inventory page during a Git outage");
            browser.waitForExpression(inventory.status() + "?.textContent.endsWith('unavailable.')"
                    + " && !document.querySelector('" + inventory.artifacts() + "')", "The terminal inventory outage");
            var failed = assertRequest(checkpoint, inventory, null, code -> code == 503);
            require(failed.mimeType().startsWith("application/problem+json"), "Storage outage did not return a typed problem");
            require(Boolean.TRUE.equals(browser.evaluate("!!" + RETRY
                    + " && document.querySelector('" + inventory.view() + " [role=alert]')?.textContent.includes('Git storage is temporarily unavailable.')")),
                    "The inventory received a real storage 503 but omitted the explanation and retry for the exact continued window");
            return failed.pathAndQuery();
        } finally {
            Files.move(unavailable, hosted);
        }
    }

    private void checkLastPage(Inventory inventory, String tip) {
        browser.waitForExpression(inventory.status() + "?.textContent==='Page 2' && "
                + inventory.row("a-window-64") + "?.querySelector('[data-" + inventory.rowKind() + "-code]')?.hash.endsWith('/revision/"
                + tip + "/code') && document.querySelectorAll('[data-" + inventory.rowKind() + "-row]').length===1 && !" + RETRY,
                "Only the captured ref and its exact Code link return on page two");
    }

    private void assertCleared(Inventory inventory) {
        require(Boolean.TRUE.equals(browser.evaluate("!" + RETRY + " && !document.querySelector('"
                + inventory.artifacts() + ", " + REFERENCE + "')")),
                "The failed inventory retained old rows, continuations, a retry action or an error reference");
    }

    private ReqWeb003CdpBrowser.BrowserResponse assertRequest(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint,
            Inventory inventory, String exactRequest, IntPredicate requiredStatus) {
        var responses = browser.observationsSince(checkpoint).responses();
        return responses.stream().filter(reply -> requiredStatus.test(reply.status()) && reply.pathAndQuery().startsWith(endpoint(inventory))
                && (exactRequest == null || exactRequest.equals(reply.pathAndQuery()))).findFirst()
                .orElseThrow(() -> new AssertionError("No matching response for the exact inventory request: " + responses));
    }

    private String endpoint(Inventory inventory) {
        return "/api/repositories/" + repository + "/" + inventory.route() + "?";
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Inventory(String route, String rowKind, String namespace) {
        String view() { return "." + rowKind + "-inventory"; }
        String status() { return "document.querySelector('[data-" + rowKind + "-page-status]')"; }
        String pageTwoStatus() { return "(" + status() + "?.textContent==='Page 2' ? " + status() + " : null)"; }
        String next() { return "document.querySelector('[data-" + rowKind + "-page=next]')"; }
        String artifacts() { return "[data-" + rowKind + "-row], [data-" + rowKind + "-page]"; }
        String row(String name) { return "document.querySelector('[data-" + rowKind + "-row=\"refs/" + namespace + "/" + name + "\"]')"; }
    }
}
