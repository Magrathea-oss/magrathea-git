package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

final class CommitWhitespaceJourney {
    private static final String PATCH = "urn:magrathea-git:rel:commit-patch";
    private static final String TOGGLE = "document.querySelector('[data-commit-whitespace]')";
    private static final String STYLE = "docs/style.txt";
    private static final String CONTENT = "docs/content.txt";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final Path hosted;
    private final URI origin;
    private final String repository;
    private String first;
    private String second;
    private String root;
    private String merge;
    private String secondPatch;

    CommitWhitespaceJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path seed, Path hosted,
            URI origin, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.seed = seed;
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
    }

    void seed() throws Exception {
        Files.createDirectories(seed.resolve("docs"));
        git("init", "-q", "-b", "main");
        Files.writeString(seed.resolve(STYLE), "alpha beta\ngamma");
        Files.writeString(seed.resolve(CONTENT), "same word\nfrom the base\n");
        root = commit("Record the original formatting");
        git("checkout", "-qb", "side");
        Files.writeString(seed.resolve("side.txt"), "From the second parent\n");
        second = commit("Keep the second parent's file");
        git("checkout", "-q", "main");
        first = commit("Record the first parent");
        git("merge", "--no-commit", "--no-ff", "side");
        Files.writeString(seed.resolve(STYLE), "  alpha\tbeta\n gamma  \n");
        Files.writeString(seed.resolve(CONTENT), "\tsame word\nfrom the merged commit\n\n");
        merge = commit("Merge with whitespace and content changes");
        publish();
    }

    void verify() throws Exception {
        for (String parent : List.of(first, second)) {
            var plain = steps.revisionJson(query(merge, parent));
            var filtered = steps.revisionJson(query(merge, parent) + "&whitespace=ignore-all");
            require("ignore-all".equals(filtered.path("whitespace").asText()), "The selected commit detail must return the admitted whitespace view");
            require(merge.equals(filtered.path("objectId").asText()) && parent.equals(filtered.path("base").asText()),
                    "The selected merge parent changed with the whitespace mode");
            var stats = git("diff", "-w", "--histogram", "--numstat", parent, merge, "--", "docs");
            require(stats.equals("2\t1\t" + CONTENT), "The native fixture must distinguish a formatting-only edit from the content edit");
            var style = file(filtered, STYLE);
            var content = file(filtered, CONTENT);
            require(counts(style, 0, 0) && style.path("patch").asText().isEmpty() && counts(file(plain, STYLE), 2, 2)
                            && counts(content, 2, 1) && content.path("patch").asText().contains("from the merged commit")
                            && plain.path("changes").size() == filtered.path("changes").size(),
                    "Displayed files and line counts disagree with native Git");
            require(plain.path("_links").path(PATCH).equals(filtered.path("_links").path(PATCH)),
                    "The same exact attachment must be advertised for both views");
            var patch = steps.get(api() + patchQuery(parent));
            require(patch.statusCode() == 200 && patch.body().contains("+  alpha\tbeta"), "The exact download must preserve the whitespace bytes");
            verifyPatch(patch.body(), parent);
            if (parent.equals(second)) secondPatch = patch.body();
        }
        var rootView = steps.revisionJson(query(root, null) + "&whitespace=ignore-all");
        require(rootView.path("parents").isEmpty() && "ignore-all".equals(rootView.path("whitespace").asText())
                        && counts(file(rootView, STYLE), 2, 0), "The root view compares against the empty tree");
    }

    void browse() throws Exception {
        String exact = origin + "/#/repositories/" + repository + "/commits/" + merge;
        browser.setViewport(390, 844, true);
        browser.navigate(exact + "/parents/" + second);
        browser.waitForText("Download diff");
        browser.keyboardActivate(TOGGLE, "Ignore whitespace");
        browser.waitForText("Only whitespace changed");
        String filtered = exact + "/parents/" + second + "/ignore-whitespace";
        require(filtered.equals(browser.evaluate("location.href")), "The whitespace selection must be present in the pinned address");
        browser.keyboardActivate("document.querySelector('[data-diff-parent=\"" + first + "\"]')", "Switch to the first parent");
        browser.waitForText("Only whitespace changed");
        require((exact + "/parents/" + first + "/ignore-whitespace").equals(browser.evaluate("location.href")),
                "Selecting another parent must keep the whitespace view");
        browser.back();
        browser.waitForText("Only whitespace changed");
        Files.writeString(seed.resolve(STYLE), "Later branch content\n");
        commit("Advance beyond the captured merge");
        publish();
        browser.reload();
        browser.waitForText("Only whitespace changed");
        require(filtered.equals(browser.evaluate("location.href")), "The pinned view moved with the default branch");
        browser.keyboardActivate("document.querySelector('[data-commit-diff-layout=split]')", "Read the substantive edit side by side");
        browser.waitForExpression("!!document.querySelector('[data-split-path=\"" + CONTENT + "\"] [data-new-line=\"2\"]')"
                + " && document.documentElement.scrollWidth <= innerWidth", "Split preserves the exact line coordinate and mobile width");
        Path downloads = Files.createDirectory(seed.resolve("downloads"));
        browser.allowDownloads(downloads);
        browser.keyboardActivate("document.querySelector('[data-download-commit-patch]')", "Download exact diff in the filtered view");
        Path saved = downloads.resolve("commit-" + merge.substring(0, 12) + "-" + second.substring(0, 12) + ".diff");
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The browser saved the exact merge attachment")
                && secondPatch.equals(Files.readString(saved)), "The downloaded bytes depend on the display filter");
        browser.keyboardActivate(TOGGLE, "Include whitespace changes");
        browser.waitForExpression("location.href === '" + exact + "/parents/" + second + "' && !document.body.textContent.includes('Only whitespace changed')",
                "Disabling the filter restores the exact view at the same parent");
    }

    void deny() throws Exception {
        String request = query(merge, second);
        assertProblem(request + "&whitespace=other", 400);
        assertProblem(request + "&whitespace=ignore-all&whitespace=ignore-all", 400);
        assertProblem(patchQuery(second) + "&whitespace=ignore-all", 400);
        steps.removeCurrentRepositoryReadGrant();
        assertProblem(request + "&whitespace=ignore-all", 403);
        assertProblem(patchQuery(second), 403);
    }

    private void assertProblem(String resource, int status) throws Exception {
        var refused = steps.get(api() + resource);
        require(refused.statusCode() == status && !refused.body().contains(STYLE) && !refused.body().contains(merge)
                && refused.headers().firstValue("Content-Type").orElse("").contains("application/problem+json")
                && refused.headers().firstValue("Content-Disposition").isEmpty(), "Invalid or denied selection published Git content");
    }

    private void verifyPatch(String patch, String parent) throws Exception {
        Path diff = Files.writeString(seed.resolve("verified.diff"), patch);
        var env = new HashMap<>(steps.gitEnvironment());
        var index = seed.resolve("verification.index");
        Files.deleteIfExists(index);
        env.put("GIT_INDEX_FILE", index.toString());
        run(env, "read-tree", parent);
        run(env, "apply", "--cached", "--whitespace=nowarn", diff.toString());
        require(git("rev-parse", merge + "^{tree}").equals(run(env, "write-tree")), "The complete patch must reconstruct the merge tree");
        run(env, "apply", "--cached", "--reverse", "--whitespace=nowarn", diff.toString());
        require(git("rev-parse", parent + "^{tree}").equals(run(env, "write-tree")), "The reverse patch must restore the selected parent tree");
        Files.delete(diff);
        Files.delete(index);
    }

    private static JsonNode file(JsonNode detail, String path) {
        return detail.path("changes").valueStream().filter(row -> path.equals(row.path("path").asText())).findFirst().orElseThrow();
    }

    private static boolean counts(JsonNode row, int add, int remove) {
        return row.path("lineStats").path("additions").asInt(-1) == add && row.path("lineStats").path("deletions").asInt(-1) == remove;
    }

    private String commit(String title) throws Exception {
        git("add", "-A");
        git("commit", "--allow-empty", "--no-gpg-sign", "-qm", title);
        return git("rev-parse", "HEAD");
    }

    private void publish() throws Exception {
        git("--git-dir=" + hosted, "fetch", "--no-tags", "--no-auto-maintenance", seed.toUri().toString(), "refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private String git(String... args) throws Exception { return run(steps.gitEnvironment(), args); }

    private String run(Map<String, String> environment, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "core.autocrlf=false"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, environment, seed).strip();
    }

    private String api() { return "/api/repositories/" + repository; }
    private static String query(String commit, String parent) { return "/commit?commitId=" + commit + (parent == null ? "" : "&parentId=" + parent); }
    private String patchQuery(String parent) { return "/commit-patch?commitId=" + merge + "&parentId=" + parent; }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
