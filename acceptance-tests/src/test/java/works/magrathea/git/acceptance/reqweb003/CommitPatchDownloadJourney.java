package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class CommitPatchDownloadJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String RELATION = "urn:magrathea-git:rel:commit-patch";
    private static final String ACTION = "document.querySelector('[data-download-commit-patch]')";
    private static final String REFERENCE = "[data-commit-patch-error-reference]";
    private static final String RETRY = "document.querySelector('[data-commit-patch-retry] button')";
    private static final Map<String, String> GIT = Map.of(
            "GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1");

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path directory;
    private final Path hosted;
    private final String repository;
    private final String head;
    private final String firstParent;
    private final String selectedParent;
    private String href;
    private String patch;

    CommitPatchDownloadJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path directory, Path hosted, String repository, String head, String firstParent, String selectedParent) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.directory = directory;
        this.hosted = hosted;
        this.repository = repository;
        this.head = head;
        this.firstParent = firstParent;
        this.selectedParent = selectedParent;
    }

    void checkSelectedParent() throws Exception {
        href = discover(head, selectedParent);
        patch = getPatch(href, filename(head, selectedParent));
        Path seed = directory.resolve("revision-seed");
        Path staged = directory.resolve("apply-selected-parent");
        steps.runAt(List.of("git", "worktree", "add", "--detach", staged.toString(), selectedParent), GIT, seed);
        assertApplies(staged, patch, readTree(seed, head));
        reject(patchPath(head, null), 404);
        reject(patchPath(head, "HEAD"), 404);
        reject(href + "&parentId=" + firstParent, 400);
        reject(href + "&download=true", 400);
    }

    void checkRootAndPartial(String unrelatedRoot) throws Exception {
        require(relation(head, firstParent).isEmpty(), "An oversized comparison advertised an attachment");
        reject(patchPath(head, firstParent), 413);
        reject(patchPath(head, unrelatedRoot), 404);

        Path seed = init("patch-root-source");
        Files.writeString(seed.resolve("café with spaces.txt"), "first line\nlast line without a newline", StandardCharsets.UTF_8);
        String root = commit(seed, "Small root");
        Path limitedSeed = init("patch-limited-root-source");
        Files.writeString(limitedSeed.resolve("README.md"), "An observed change before the traversal bound\n");
        Path deep = limitedSeed.resolve("zz-depth");
        for (int i = 0; i < 34; i++) deep = deep.resolve("nested");
        Files.createDirectories(deep);
        Files.writeString(deep.resolve("hidden-by-depth.txt"), "Beyond the tree depth limit\n");
        String limitedRoot = commit(limitedSeed, "Root beyond the tree traversal budget");
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hosted.toFile()).setBare().build(); var git = new org.eclipse.jgit.api.Git(repository)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new org.eclipse.jgit.transport.RefSpec(
                    "refs/heads/main:refs/heads/patch-root")).call();
            git.fetch().setRemote(limitedSeed.toUri().toString()).setRefSpecs(new org.eclipse.jgit.transport.RefSpec(
                    "refs/heads/main:refs/heads/patch-limited-root")).call();
        }
        require(relation(limitedRoot, null).isEmpty(), "An incomplete root comparison advertised an attachment");
        reject(patchPath(limitedRoot, null), 413);
        String rootPatch = getPatch(discover(root, null), filename(root, null));
        assertApplies(init("apply-root"), rootPatch, readTree(seed, root));
    }

    void checkBrowser() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(page(firstParent));
        browser.waitForExpression("!!document.querySelector('.commit-patch') && !" + ACTION, "Incomplete comparison conceals download");
        browser.keyboardActivate(parentAction(selectedParent), "Select the second parent");
        browser.waitForExpression("!!" + ACTION + " && document.documentElement.scrollWidth<=document.documentElement.clientWidth",
                "The selected parent offers an accessible download");
        Path downloads = Files.createDirectory(directory.resolve("patch-downloads"));
        browser.allowDownloads(downloads);
        browser.keyboardActivate(ACTION, "Download the selected Git diff");
        Path file = downloads.resolve(filename(head, selectedParent));
        long deadline = System.nanoTime() + java.time.Duration.ofSeconds(10).toNanos();
        while (!Files.isRegularFile(file) && System.nanoTime() < deadline) Thread.sleep(25);
        require(Files.isRegularFile(file) && Files.readString(file).equals(patch),
                "Chrome did not save the exact selected-parent response");

        Path discarded = Files.createDirectory(directory.resolve("discarded-patch-downloads"));
        browser.allowDownloads(discarded);
        discardSupersededDownload(ACTION, discarded);
        browser.reload();
        browser.waitForExpression("!!document.querySelector('.commit-patch')", "First parent restored");
        browser.keyboardActivate(parentAction(selectedParent), "Return to the downloadable parent");
        browser.waitForExpression("!!" + ACTION, "The authorized link is available before revocation");
    }

    private void discardSupersededDownload(String action, Path discarded) throws Exception {
        browser.evaluate("""
                (() => {
                  const original = window.fetch.bind(window);
                  window.patchDelivered = false;
                  window.fetch = async (path, init) => {
                    const response = await original(path, init);
                    if (!new URL(path, location.href).pathname.endsWith('/commit-patch')) return response;
                    window.fetch = original;
                    await new Promise(resolve => { window.releasePatch = resolve; });
                    setTimeout(() => { window.patchDelivered = true; }, 300);
                    return response;
                  };
                })()
                """);
        browser.keyboardActivate(action, "Begin a download before selecting another parent");
        browser.waitForExpression("typeof window.releasePatch === 'function'", "Held exact-parent response");
        browser.keyboardActivate(parentAction(firstParent), "Select the first parent again");
        browser.waitForExpression(parentAction(firstParent) + "?.getAttribute('aria-current')==='true' && !" + ACTION,
                "New parent has replaced the downloading comparison");
        browser.evaluate("window.releasePatch()");
        browser.waitForExpression("window.patchDelivered === true", "Release superseded download response");
        try (var files = Files.list(discarded)) {
            require(files.findAny().isEmpty(), "An attachment from the previous parent was saved");
        }
    }

    void recoverUnexpectedFailure(Path catalog) throws Exception {
        Path downloads = prepareRecovery();
        failInternally(catalog, downloads);
        browser.allowClipboard(origin.toString());
        Object reference = browser.evaluate("document.querySelector('" + REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + REFERENCE + " button')", "Copy the failed diff reference");
        browser.waitForExpression("document.querySelector('" + REFERENCE + " .copy-status')?.textContent==='Copied'", "Copy is announced");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "The copied diff reference must match the log");
        recoverAndSave(downloads);
    }

    void recoverStorageFailure() throws Exception {
        Path downloads = prepareRecovery();
        Path unavailable = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, unavailable);
        try {
            assertDownloadResponse(ACTION, 503);
            browser.waitForText("Git storage is temporarily unavailable.");
            browser.waitForExpression("!!" + RETRY + " && !document.querySelector('" + REFERENCE + "')",
                    "The Git outage is retryable without an internal error reference");
            requireEmpty(downloads);
        } finally {
            Files.move(unavailable, hosted);
        }
        recoverAndSave(downloads);
    }

    void discardLateRetry(Path catalog) throws Exception {
        Path downloads = prepareRecovery();
        failInternally(catalog, downloads);
        discardSupersededDownload(RETRY, downloads);
        browser.waitForExpression("!document.querySelector('" + REFERENCE + "') && !" + RETRY,
                "The new parent has no old download feedback");
    }

    void denyRetry(Path catalog) throws Exception {
        Path downloads = prepareRecovery();
        failInternally(catalog, downloads);
        steps.removeCurrentRepositoryReadGrant();
        assertDownloadResponse(RETRY, 403);
        browser.waitForText("You do not have read access to this diff.");
        browser.waitForExpression("!document.querySelector('" + REFERENCE + "') && !" + RETRY,
                "A denied retry clears the prior reference and retry action");
        requireEmpty(downloads);
    }

    private Path prepareRecovery() throws Exception {
        browser.setViewport(390, 844, true);
        String target = page(selectedParent);
        var checkpoint = browser.markObservations();
        if (target.equals(browser.evaluate("location.href"))) browser.reload();
        else browser.navigate(target);
        browser.waitForExpression("!!" + ACTION + " && " + parentAction(selectedParent) + "?.getAttribute('aria-current')==='true'",
                "The captured parent has an authorized diff download action");
        String summary = "/api/repositories/" + repository + "/file?commitId=" + head + "&path=README.md";
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                        .anyMatch(response -> response.status() == 200 && summary.equals(response.pathAndQuery())),
                "The page's independent README read finishes"), "The fixture did not load the repository summary");
        Path downloads = Files.createTempDirectory(directory, "diff-recovery-");
        browser.allowDownloads(downloads);
        return downloads;
    }

    private void failInternally(Path catalog, Path downloads) throws Exception {
        InternalReadFailure.withMissingRepositoryGrants("jdbc:sqlite:" + catalog, records -> {
            assertDownloadResponse(ACTION, 500);
            browser.waitForText("Diff download unavailable.");
            InternalReadFailure.requireLoggedReference(browser, "document.querySelector('" + REFERENCE + " code')", records);
            browser.waitForExpression("!!" + RETRY + " && " + parentAction(selectedParent) + "?.getAttribute('aria-current')==='true'",
                    "Retry remains within the captured commit and parent");
        });
        requireEmpty(downloads);
    }

    private void recoverAndSave(Path downloads) throws Exception {
        String expected = getPatch(discover(head, selectedParent), filename(head, selectedParent));
        Object history = browser.evaluate("history.length");
        assertDownloadResponse(RETRY, 200);
        Path saved = downloads.resolve(filename(head, selectedParent));
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The retried diff is saved"), "The retry saved no diff");
        browser.waitForExpression("document.activeElement===" + ACTION + " && !" + RETRY
                + " && !document.querySelector('" + REFERENCE + "')", "Recovery restores focus and clears the obsolete error");
        require(Files.readString(saved).equals(expected), "Retry saved different diff bytes");
        require(history.equals(browser.evaluate("history.length")), "Retry added a history entry");
    }

    private void assertDownloadResponse(String action, int status) {
        String exact = patchPath(head, selectedParent);
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(action, "Read the advertised commit diff");
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                        .anyMatch(response -> response.status() == status && exact.equals(response.pathAndQuery())),
                "The captured diff responds"), "The selected-parent diff did not return HTTP " + status);
        var requests = browser.observationsSince(checkpoint).requests().stream()
                .filter(read -> read.pathAndQuery().startsWith("/api/repositories/")).toList();
        Object location = browser.evaluate("location.href");
        require(requests.size() == 1 && requests.getFirst().pathAndQuery().equals(exact)
                && requests.getFirst().method().equals("GET") && !requests.getFirst().authorizationPresent()
                && page(selectedParent).equals(location), "Download at " + location + " observed repository requests " + requests);
    }

    private static void requireEmpty(Path downloads) throws java.io.IOException {
        try (var files = Files.list(downloads)) {
            require(files.findAny().isEmpty(), "A failed download saved a diff");
        }
    }

    void checkRevoked() throws Exception {
        reject(href, 403);
        browser.keyboardActivate(ACTION, "Try previously advertised download after revocation");
        browser.waitForExpression("document.querySelector('[data-commit-patch-status] [role=alert]')?.textContent.includes('You do not have read access to this diff.')",
                "Fresh repository READ is required for the attachment");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + ACTION)), "Revocation retained the download action");
    }

    private String discover(String commit, String parent) throws Exception {
        String link = relation(commit, parent);
        require(link.equals(origin + patchPath(commit, parent)), "Commit detail did not advertise the exact patch download link");
        return link;
    }

    private String relation(String commit, String parent) throws Exception {
        var response = steps.get("/api/repositories/" + repository + "/commit?" + query(commit, parent));
        require(response.statusCode() == 200, "Commit comparison fixture is unavailable");
        return JSON.readTree(response.body()).path("_links").path(RELATION).path("href").asText();
    }

    private String getPatch(String link, String name) throws Exception {
        var response = steps.get(link);
        var headers = response.headers();
        require(response.statusCode() == 200 && headers.firstValue("Content-Type").orElse("").equals("text/x-diff")
                && headers.firstValue("Content-Disposition").orElse("").contains("filename*=UTF-8''" + name)
                && headers.firstValue("Cache-Control").orElse("").equals("no-store")
                && headers.firstValueAsLong("Content-Length").orElse(-1) == response.body().getBytes(StandardCharsets.UTF_8).length
                && response.body().startsWith("diff --git "), "The download is not a complete Git diff attachment");
        return response.body();
    }

    private void reject(String path, int status) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == status && response.headers().firstValue("Content-Disposition").isEmpty()
                && !response.body().contains("diff --git ") && !response.body().contains("Selected revision"),
                "Rejected commit patch returned status " + response.statusCode() + " or disclosed content");
    }

    private Path init(String name) throws Exception {
        Path location = Files.createDirectory(directory.resolve(name));
        steps.runAt(List.of("git", "init", "--initial-branch=main"), GIT, location);
        return location;
    }

    private String commit(Path worktree, String message) throws Exception {
        steps.runAt(List.of("git", "add", "."), GIT, worktree);
        steps.runAt(List.of("git", "-c", "user.name=Operator", "-c", "user.email=operator@example.test",
                "commit", "-m", message), GIT, worktree);
        return steps.runAt(List.of("git", "rev-parse", "HEAD"), GIT, worktree).strip();
    }

    private void assertApplies(Path worktree, String value, String expected) throws Exception {
        Path file = Files.createTempFile(directory, "apply-commit-", ".diff");
        Files.writeString(file, value);
        steps.runAt(List.of("git", "apply", "--index", file.toString()), GIT, worktree);
        require(steps.runAt(List.of("git", "write-tree"), GIT, worktree).strip().equals(expected),
                "Applying the downloaded diff did not reproduce the exact Git tree");
    }

    private String readTree(Path worktree, String commit) throws Exception {
        return steps.runAt(List.of("git", "rev-parse", commit + "^{tree}"), GIT, worktree).strip();
    }

    private String page(String parent) {
        return origin + "/#/repositories/" + repository + "/commits/" + head + "/parents/" + parent;
    }

    private String patchPath(String commit, String parent) {
        return "/api/repositories/" + repository + "/commit-patch?" + query(commit, parent);
    }

    private static String query(String commit, String parent) {
        return "commitId=" + commit + (parent == null ? "" : "&parentId=" + parent);
    }

    private static String filename(String commit, String parent) {
        return "commit-" + commit.substring(0, 12) + "-" + (parent == null ? "root" : parent.substring(0, 12)) + ".diff";
    }

    private static String parentAction(String parent) { return "document.querySelector('[data-diff-parent=\"" + parent + "\"]')"; }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
