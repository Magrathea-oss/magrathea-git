package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryMergedBranchDeletionJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REL = "urn:magrathea-git:rel:delete-merged-branch";
    private static final String MAIN = "refs/heads/main";
    private static final String MERGED = "refs/heads/merged-work";
    private static final String UNMERGED = "refs/heads/unmerged-work";
    private static final String STALE = "refs/heads/moved-work";
    private static final String REMAINING = "refs/heads/retained-work";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private final String selected;
    private final String defaultCommit;
    private final HttpClient client = HttpClient.newHttpClient();
    private String divergence;
    private String before;

    RepositoryMergedBranchDeletionJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path hosted, String selected, String defaultCommit) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        this.selected = selected;
        this.defaultCommit = defaultCommit;
    }

    void seed() throws Exception {
        divergence = git("commit-tree", git("rev-parse", defaultCommit + "^{tree}").strip(), "-p", selected, "-m", "Unmerged work").strip();
        for (String ref : List.of(MERGED, STALE, REMAINING)) git("update-ref", ref, selected);
        git("update-ref", UNMERGED, divergence);
        List<String> merged = git("branch", "--merged", MAIN, "--format=%(refname)").lines().toList();
        require(git("rev-parse", UNMERGED + "^{tree}").equals(git("rev-parse", MAIN + "^{tree}"))
                && merged.containsAll(List.of(MAIN, MERGED, STALE, REMAINING)) && !merged.contains(UNMERGED),
                "Native Git must distinguish merged, default and unmerged branches");
        OpeningReviewJourney.finishHostedFixture(hosted);
        before = git("for-each-ref", "--format=%(refname) %(objectname)");
    }

    void cancel() throws Exception {
        require(advertised().equals(origin + resource() + "{?ref,expectedObjectId,defaultRef,expectedDefaultObjectId}"),
                "Writable Branches must offer an exact merged-branch delete command");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.waitForExpression("!!" + row(MERGED) + "?.querySelector('[data-delete-branch]')", "The admitted delete control");
        require(Boolean.TRUE.equals(browser.evaluate("!" + row(MAIN) + ".querySelector('[data-delete-branch]') && !"
                + row(UNMERGED) + ".querySelector('[data-delete-branch]')")), "Default or unmerged deletion was offered");
        browser.keyboardActivate(row(MERGED) + ".querySelector('[data-delete-branch]')", "Confirm the exact merged branch");
        browser.waitForExpression(row(MERGED) + ".querySelector('[data-branch-delete-confirmation]').textContent.includes('" + selected
                + "') && " + row(MERGED) + ".querySelector('[data-branch-delete-confirmation]').textContent.includes('" + defaultCommit + "')",
                "The confirmation contains both exact Git object IDs");
        browser.waitForExpression("document.activeElement?.hasAttribute('data-cancel-branch-delete')", "Cancel receives initial focus");
        browser.keyboardActivate(row(MERGED) + ".querySelector('[data-cancel-branch-delete]')", "Cancel branch deletion");
        require(git("for-each-ref", "--format=%(refname) %(objectname)").equals(before), "Cancellation changed a Git ref");
    }

    void deleteInBrowser() {
        browser.keyboardActivate(row(MERGED) + ".querySelector('[data-delete-branch]')", "Open the merged branch confirmation");
        browser.keyboardActivate(row(MERGED) + ".querySelector('[data-confirm-branch-delete]')", "Delete the exact merged branch");
        browser.waitForText("Branch deleted.");
        browser.waitForExpression("!" + row(MERGED) + " && document.activeElement?.hasAttribute('data-branch-deletion-status')",
                "Deletion refreshes the window and focuses the outcome");
        browser.waitForExpression("document.documentElement.scrollWidth <= innerWidth", "Branch deletion fits the mobile view");
    }

    void verifyRestart() throws Exception {
        require(git("for-each-ref", "--format=%(refname) %(objectname)").equals(before.replace(MERGED + " " + selected + "\n", ""))
                && git("cat-file", "-t", selected).strip().equals("commit") && git("symbolic-ref", "HEAD").strip().equals(MAIN),
                "Restart lost an object or changed an unrelated ref");
        browser.reload();
        browser.waitForExpression("!!" + row(REMAINING) + " && !" + row(MERGED), "The restarted Branches page agrees with native Git");
    }

    void rejectInvalid() throws Exception {
        String refs = git("for-each-ref", "--format=%(refname) %(objectname)");
        require(delete(MAIN, defaultCommit, MAIN, defaultCommit, origin.toString()) == 409,
                "The actual default could be deleted");
        require(delete(UNMERGED, divergence, MAIN, defaultCommit, origin.toString()) == 422,
                "A divergent branch could be deleted");
        require(delete("refs/tags/selected-lightweight", selected, MAIN, defaultCommit, origin.toString()) == 400
                && delete(REMAINING, "0".repeat(40), MAIN, defaultCommit, origin.toString()) == 400,
                "An invalid ref or object selector was admitted");
        require(git("for-each-ref", "--format=%(refname) %(objectname)").equals(refs), "A refused request changed a ref");
    }

    void rejectStale() throws Exception {
        git("update-ref", STALE, divergence, selected);
        require(delete(STALE, selected, MAIN, defaultCommit, origin.toString()) == 409
                && git("rev-parse", STALE).strip().equals(divergence), "A stale request deleted the moved branch");

        git("update-ref", MAIN, divergence, defaultCommit);
        try {
            require(delete(REMAINING, selected, MAIN, defaultCommit, origin.toString()) == 409,
                    "A stale default commit was accepted even though the new default still contains the branch");
        } finally {
            git("update-ref", MAIN, defaultCommit, divergence);
        }

        git("symbolic-ref", "HEAD", REMAINING);
        try {
            require(delete(REMAINING, selected, MAIN, defaultCommit, origin.toString()) == 409
                    && git("symbolic-ref", "HEAD").strip().equals(REMAINING), "A newly selected default could be deleted");
        } finally {
            git("symbolic-ref", "HEAD", MAIN);
        }

        Path lock = hosted.resolve("reftable/tables.list.lock");
        Files.createFile(lock, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try {
            require(delete(REMAINING, selected, MAIN, defaultCommit, origin.toString()) == 409, "A busy Git table accepted the deletion");
        } finally {
            Files.delete(lock);
        }
        require(git("rev-parse", REMAINING).strip().equals(selected) && git("rev-parse", MAIN).strip().equals(defaultCommit),
                "A stale or unavailable transaction modified a protected ref");
    }

    void denyOrigin() throws Exception {
        require(delete(REMAINING, selected, MAIN, defaultCommit, "https://elsewhere.example.test") == 403,
                "A foreign browser origin could use the deletion");
    }

    void denyPush() throws Exception {
        require(delete(REMAINING, selected, MAIN, defaultCommit, origin.toString()) == 403 && advertised().isEmpty(),
                "A retained deletion bypassed the current direct PUSH grant");
        browser.reload();
        browser.waitForExpression("!!" + row(REMAINING) + " && !" + row(REMAINING) + ".querySelector('[data-delete-branch]')",
                "Read-only Branches omits deletion");
    }

    void denyRead() throws Exception {
        require(delete(REMAINING, selected, MAIN, defaultCommit, origin.toString()) == 404
                && git("rev-parse", REMAINING).strip().equals(selected), "A retained deletion bypassed current READ");
    }

    void denyGoverned(BranchProtectionJourney fixture) throws Exception {
        String path = "/api/repositories/" + fixture.repositoryId() + "/branches";
        var inventory = steps.get(path + "?branchLimit=64");
        require(inventory.statusCode() == 200 && !JSON.readTree(inventory.body()).path("_links").has(REL)
                && deleteAt(path, REMAINING, selected, MAIN, defaultCommit, origin.toString()) == 403
                && steps.runAt(List.of("git", "--git-dir", fixture.hosted().toString(), "rev-parse", REMAINING),
                        steps.gitEnvironment(), fixture.hosted()).strip().equals(selected),
                "A governed branch bypassed its own authority");
    }

    private String advertised() throws Exception {
        var response = steps.get(resource() + "?branchLimit=64");
        require(response.statusCode() == 200, "Expected the readable Branches page");
        return JSON.readTree(response.body()).path("_links").path(REL).path("href").asText();
    }

    private int delete(String ref, String expected, String target, String targetId, String requestOrigin) throws Exception {
        return deleteAt(resource(), ref, expected, target, targetId, requestOrigin);
    }

    private int deleteAt(String path, String ref, String expected, String target, String targetId, String requestOrigin) throws Exception {
        var uri = origin.resolve(path + "?ref=" + URLEncoder.encode(ref, StandardCharsets.UTF_8) + "&expectedObjectId=" + expected
                + "&defaultRef=" + URLEncoder.encode(target, StandardCharsets.UTF_8) + "&expectedDefaultObjectId=" + targetId);
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).header("Origin", requestOrigin).DELETE().build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String resource() { return "/api/repositories/" + repository + "/branches"; }

    private static String row(String ref) { return "document.querySelector('[data-branch-row=\"" + ref + "\"]')"; }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), hosted);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
