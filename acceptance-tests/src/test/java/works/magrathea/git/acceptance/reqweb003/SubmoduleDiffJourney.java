package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class SubmoduleDiffJourney {
    private static final Map<String, String> GIT_CONFIGURATION = Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1");
    private static final String PATCH_RELATION = "urn:magrathea-git:rel:commit-patch";
    private static final String UPDATE = "deps/advance ü";
    private static final String CHANGE_TO_BLOB = "deps/to-blob";
    private static final String CHANGE_TO_LINK = "deps/from-blob";
    private static final int GITLINK = 0160000;

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path directory;
    private final Path seed;
    private final Path hosted;
    private final URI origin;
    private final String repository;
    private final JsonMapper json = JsonMapper.builder().build();
    private List<String> externalCommits;
    private String base;
    private String head;
    private String wide;
    private String commitPatch;
    private String configured;
    private String malformed;
    private String duplicate;
    private String oversized;
    private String submoduleHref;

    SubmoduleDiffJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path directory, Path hosted,
            URI origin, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.directory = directory;
        this.seed = directory.resolve("revision-seed");
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
    }

    void seed() throws Exception {
        Path external = Files.createDirectory(directory.resolve("submodule-objects"));
        git(external, "init", "--initial-branch=main");
        var commits = new ArrayList<String>();
        for (int index = 0; index < 7; index++) commits.add(commit(external, "Foreign commit " + index));
        externalCommits = List.copyOf(commits);
        git(seed, "switch", "--orphan", "submodule-diff");
        Files.writeString(seed.resolve("README.md"), "A superproject with recorded dependencies.\n");
        Files.createDirectories(seed.resolve("deps"));
        Files.writeString(seed.resolve(CHANGE_TO_LINK), "Regular file before the submodule.\n");
        git(seed, "add", "--", "README.md", CHANGE_TO_LINK);
        stageLink(UPDATE, 0);
        stageLink("deps/remove", 1);
        stageLink("deps/rename-source", 2);
        stageLink(CHANGE_TO_BLOB, 3);
        base = commit(seed, "Record the original submodule references");
        stageLink(UPDATE, 4);
        git(seed, "update-index", "--force-remove", "--", "deps/remove", "deps/rename-source", CHANGE_TO_BLOB);
        Files.write(seed.resolve(CHANGE_TO_BLOB), new byte[]{0, 19, 39, 100});
        Files.delete(seed.resolve(CHANGE_TO_LINK));
        git(seed, "add", "--", CHANGE_TO_BLOB);
        stageLink(CHANGE_TO_LINK, 6);
        stageLink("deps/renamed", 2);
        stageLink("deps/added", 5);
        head = commit(seed, "Update and replace submodule references");
        Path prefix = Files.createDirectory(seed.resolve("a-sort-before-deps"));
        for (int index = 0; index < 32; index++) {
            Files.writeString(prefix.resolve(String.format(Locale.ROOT, "%02d.txt", index)), "Comparison page boundary " + index + "\n");
        }
        git(seed, "add", "--", prefix.getFileName().toString());
        wide = commit(seed, "Move submodule changes to a later comparison page");
        steps.updateComparisonBranch(wide);
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            for (String object : externalCommits) {
                require(!repository.getObjectDatabase().has(ObjectId.fromString(object)),
                        "A submodule object unexpectedly exists in the superproject");
            }
        }
    }

    void seedBrowse() throws Exception {
        Path include = Files.writeString(directory.resolve("not-in-the-commit.conf"),
                "[submodule \"Foreign module\"]\nurl = file:///outside-commit\n");
        Files.writeString(seed.resolve(".gitmodules"), """
                [submodule "Foreign module"]
                  path = "deps/advance ü"
                  url = "javascript:example()"
                [include]
                  path = "%s"
                """.formatted(include));
        git(seed, "add", "--", ".gitmodules");
        configured = commit(seed, "Record the submodule declaration");
        Files.writeString(seed.resolve(".gitmodules"), "[invalid syntax\n");
        git(seed, "add", "--", ".gitmodules");
        malformed = commit(seed, "Record an unreadable declaration");
        Files.writeString(seed.resolve(".gitmodules"), """
                [submodule "first"]
                  path = "deps/advance ü"
                  url = ../first.git
                [submodule "second"]
                  path = "deps/advance ü"
                  url = ../second.git
                """);
        git(seed, "add", "--", ".gitmodules");
        duplicate = commit(seed, "Record ambiguous metadata for one gitlink");
        Files.writeString(seed.resolve(".gitmodules"), "#" + " ".repeat(65_537) + "\n");
        git(seed, "add", "--", ".gitmodules");
        oversized = commit(seed, "Exceed the metadata read budget");
        steps.updateComparisonBranch(oversized);
    }

    void verifyBrowse() throws Exception {
        var directory = read("/tree?commitId=" + configured + "&path=deps");
        var row = directory.path("entries").valueStream().filter(entry -> UPDATE.equals(entry.path("path").asText())).findFirst().orElseThrow();
        submoduleHref = row.path("_links").path("urn:magrathea-git:rel:submodule").path("href").asText();
        require(submoduleHref.equals(origin + api(submodule(configured))) && !row.path("_links").has("urn:magrathea-git:rel:file"),
                "The Gitlink has no pinned submodule relation");
        var response = steps.get(submoduleHref);
        var detail = json.readTree(response.body());
        var nativeTree = git(seed, "-c", "core.quotePath=false", "ls-tree", configured, "--", UPDATE);
        String nativeId = nativeTree.split("[ \t]", 4)[2];
        String nativeUrl = git(seed, "config", "--no-includes", "--blob", configured + ":.gitmodules", "--get", "submodule.Foreign module.url");
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").equals("no-store")
                && detail.path("repositoryId").asText().equals(repository) && detail.path("commitId").asText().equals(configured)
                && detail.path("path").asText().equals(UPDATE) && detail.path("objectId").asText().equals(nativeId)
                && detail.path("metadataStatus").asText().equals("CONFIGURED") && detail.path("name").asText().equals("Foreign module")
                && detail.path("url").asText().equals(nativeUrl)
                && detail.path("_links").path("self").path("href").asText().equals(submoduleHref), "The read differs from native Git");
        require(steps.get(submoduleHref.replace("/submodule?", "/file?")).statusCode() == 404
                && steps.get(submoduleHref + "&path=README.md").statusCode() == 400
                && steps.get(submoduleHref.replace(escape(UPDATE), "README.md")).statusCode() == 404,
                "The Gitlink was treated as a blob or accepted an ambiguous path");
    }

    void verifyPinnedBrowse() throws Exception {
        browser.setViewport(390, 844, true);
        String shell = origin + "/#/repositories/" + repository;
        browser.navigate(shell + "/tree/" + configured + "/deps");
        var link = "document.querySelector('[data-root-entry=\"deps/advance ü\"] a[data-hal-relation$=submodule]')";
        browser.waitForExpression("!!" + link, "A nested Gitlink is actionable");
        browser.keyboardActivate(link, "Open submodule detail");
        browser.waitForText(externalCommits.get(4));
        browser.waitForExpression("!!document.querySelector('[data-submodule-detail]')", "The submodule detail has its own destination");
        String destination = browser.evaluate("location.hash").toString();
        require(destination.equals("#/repositories/" + repository + "/submodule/" + configured + "/deps/advance%20%C3%BC"),
                "The submodule location lost its pinned superproject commit");
        require(Boolean.TRUE.equals(browser.evaluate("""
                document.querySelector('[data-submodule-url]')?.textContent === 'javascript:example()'
                  && !document.querySelector('[data-submodule-url] a')
                """)), "The .gitmodules URL was absent or actionable");
        steps.updateComparisonBranch(head);
        browser.reload();
        browser.waitForText(externalCommits.get(4));
        browser.navigate(shell + "/file-tree/" + configured);
        browser.waitForExpression("!!document.querySelector('[data-file-tree-path=deps]')", "The expandable tree contains the directory");
        browser.evaluate("document.querySelector('.file-tree [role=treeitem][tabindex=\"0\"]').focus()");
        advanceTreeFocus("deps");
        browser.pressEnter();
        browser.waitForExpression("!!document.querySelector('a[data-file-tree-path=\"deps/advance ü\"]')", "The submodule has a tree link");
        advanceTreeFocus(UPDATE);
        browser.pressEnter();
        browser.waitForText(externalCommits.get(4));
        require(destination.equals(browser.evaluate("location.hash")), "The two submodule entry points disagree");
    }

    private void advanceTreeFocus(String path) {
        for (int index = 0; index < 12; index++) {
            if (path.equals(browser.evaluate("document.activeElement.dataset.fileTreePath ?? ''"))) return;
            browser.pressKey("ArrowDown", "ArrowDown", 40);
        }
        throw new AssertionError("The tree keyboard could not reach " + path);
    }

    void verifyBrowseLimits() throws Exception {
        for (String commit : List.of(head, malformed, duplicate, oversized)) {
            var detail = read(submodule(commit));
            require(detail.path("objectId").asText().equals(externalCommits.get(4)) && !detail.has("url")
                    && detail.path("metadataStatus").asText().equals(commit.equals(head) ? "UNCONFIGURED" : "UNAVAILABLE"),
                    "Missing or malformed metadata hid or replaced the recorded object");
        }
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get(submoduleHref);
        require(denied.statusCode() == 403 && !denied.body().contains(externalCommits.get(4)), "Revocation exposed a Gitlink");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-submodule-detail]')")),
                "Revocation left a submodule attached to the browser");
    }

    private String submodule(String commit) { return "/submodule?commitId=" + commit + "&path=" + escape(UPDATE); }

    private static String escape(String path) {
        return URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private void stageLink(String path, int commit) throws Exception {
        git(seed, "update-index", "--add", "--cacheinfo", "160000," + externalCommits.get(commit) + "," + path);
    }

    void verifyCommit() throws Exception {
        var detail = read("/commit?commitId=" + head + "&parentId=" + base);
        require(detail.path("changes").size() == 6, "The changed-file window split a Git type transition into separate rows");
        checkSide(change(detail, UPDATE), 0, 4);
        checkSide(change(detail, "deps/added"), null, 5);
        checkSide(change(detail, "deps/remove"), 1, null);
        checkSide(change(detail, CHANGE_TO_BLOB), 3, null);
        checkSide(change(detail, CHANGE_TO_LINK), null, 6);
        var renamed = change(detail, "deps/renamed");
        checkSide(renamed, 2, 2);
        require("RENAME".equals(renamed.path("change").asText()) && "deps/rename-source".equals(renamed.path("oldPath").asText()),
                "The rename lost its Git source path");
        String href = detail.path("_links").path(PATCH_RELATION).path("href").asText();
        require((origin + api(attachment(head))).equals(href), "The selected submodule commit did not offer its complete attachment");
        var response = steps.get(href);
        require(response.statusCode() == 200 && response.headers().firstValue("Content-Type").orElse("").equals("text/x-diff")
                && response.headers().firstValue("Cache-Control").orElse("").equals("no-store"), "The commit attachment was unavailable");
        commitPatch = response.body();
        String nativeDiff = git(seed, "diff", "--full-index", "--binary", "--submodule=short", "-M60%", base, head);
        for (String line : nativeDiff.lines().filter(row -> row.startsWith("+Subproject commit ") || row.startsWith("-Subproject commit ")).toList()) {
            require(commitPatch.contains(line + "\n"), "A Git submodule hunk was missing: " + line);
        }
        require(commitPatch.contains("GIT binary patch\n") && commitPatch.contains("rename from deps/rename-source\n"),
                "The mixed attachment lost the binary transition or the rename");
        verifyPatch(commitPatch, head, "submodule-commit");
    }

    void verifyPagedComparison() throws Exception {
        for (String method : List.of("direct", "merge-base")) {
            String query = compare(wide, method);
            var first = read(query);
            var second = read(query + "&filePage=2");
            require(first.path("changedFilesTotal").asInt() == 38 && second.path("changes").size() == 6
                    && first.path("nextFilePage").asInt() == 2, "Comparison lost the later submodule window");
            checkSide(change(second, UPDATE), 0, 4);
            String patch = first.path("downloadPatch").asText();
            require(patch.contains("+Subproject commit " + externalCommits.get(4)) && patch.equals(second.path("downloadPatch").asText()),
                    "Compare did not return the same complete submodule patch on every page");
            verifyPatch(patch, wide, "submodule-" + method);
        }
    }

    void verifyBrowser() throws Exception {
        String commitPage = origin + "/#/repositories/" + repository + "/commits/" + head + "/parents/" + base;
        browser.setViewport(390, 844, true);
        browser.navigate(commitPage);
        waitForReferences();
        browser.waitForText("+ File content");
        browser.waitForText("− File content");
        steps.updateComparisonBranch(base);
        browser.navigate("about:blank");
        browser.navigateWithStartupScript(commitPage, """
                (() => {
                  const fetchResource = window.fetch.bind(window);
                  const refs = new Promise(resolve => { window.releaseSubmoduleRefs = resolve; });
                  const patch = new Promise(resolve => { window.releaseSubmodulePatch = resolve; });
                  window.fetch = async (href, options) => {
                    const path = new URL(href, location.href).pathname;
                    if (path.endsWith('/refs')) await refs;
                    if (path.endsWith('/commit-patch')) {
                      window.submodulePatchRequested = true;
                      await patch;
                    }
                    return fetchResource(href, options);
                  };
                })();
                """);
        waitForReferences();
        require(commitPage.equals(browser.evaluate("location.href")), "Reload changed the selected submodule commit");
        Path downloads = Files.createDirectory(directory.resolve("submodule-attachments"));
        browser.allowDownloads(downloads);
        browser.evaluate("window.originalSubmoduleDownload = document.querySelector('[data-download-commit-patch]')");
        browser.keyboardActivate("document.querySelector('[data-download-commit-patch]')", "Download the submodule commit patch");
        browser.waitForExpression("window.submodulePatchRequested === true", "The attachment request is in flight");
        browser.evaluate("window.releaseSubmoduleRefs()");
        browser.waitForExpression("window.originalSubmoduleDownload.isConnected === false"
                + " && !!document.querySelector('[data-download-commit-patch]') && location.href === '" + commitPage + "'",
                "Other repository reads refreshed the view while the same commit and parent stayed selected");
        browser.evaluate("window.releaseSubmodulePatch()");
        Path saved = downloads.resolve("commit-" + head.substring(0, 12) + "-" + base.substring(0, 12) + ".diff");
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The submodule attachment was saved")
                && Files.readString(saved).equals(commitPatch), "The browser did not save the exact submodule patch");
        browser.navigate(origin + "/#/repositories/" + repository + "/compare/" + base + "/" + wide + "/merge-base/files/2");
        waitForReferences();
        browser.waitForText("Files 33–38 of 38");
    }

    private void waitForReferences() {
        browser.waitForExpression("""
                [...document.querySelectorAll('[data-submodule-change]')].some(node =>
                   node.innerText.includes('%s') && node.innerText.includes('%s') && !node.querySelector('a'))
                """.formatted(externalCommits.get(0), externalCommits.get(4)), "Both submodule commit IDs are visible without local commit links");
    }

    void verifyLimitsAndRevocation() throws Exception {
        git(seed, "update-index", "--force-remove", "--", UPDATE);
        Files.write(seed.resolve(UPDATE), new byte[65_537]);
        git(seed, "add", "--", UPDATE);
        String beyond = commit(seed, "Exceed the blob limit at a submodule replacement");
        steps.updateComparisonBranch(beyond);
        String selected = "/commit?commitId=" + beyond + "&parentId=" + wide;
        require(!read(selected).path("_links").has(PATCH_RELATION), "The oversized blob transition advertised an attachment");
        var rejected = steps.get(api("/commit-patch?commitId=" + beyond + "&parentId=" + wide));
        require(rejected.statusCode() == 413 && rejected.headers().firstValue("Content-Disposition").isEmpty(),
                "The oversized blob transition published a patch");
        steps.removeCurrentRepositoryReadGrant();
        require(steps.get(api(attachment(head))).statusCode() == 403
                && steps.get(api(compare(wide, "merge-base"))).statusCode() == 403, "Revoked access retained a submodule diff");
        browser.reload();
        browser.waitForText("Repository unavailable");
    }

    private void checkSide(JsonNode change, Integer before, Integer after) {
        require(change.path("status").asText().equals("GITLINK")
                && (before != null) == (change.path("oldMode").asInt() == GITLINK)
                && (after != null) == (change.path("newMode").asInt() == GITLINK)
                && (before == null || externalCommits.get(before).equals(change.path("oldObjectId").asText()))
                && (after == null || externalCommits.get(after).equals(change.path("newObjectId").asText())),
                "The selected tree diff did not report the exact submodule side");
    }

    private static JsonNode change(JsonNode comparison, String path) {
        return comparison.path("changes").valueStream().filter(row -> path.equals(row.path("path").asText())).findFirst().orElseThrow();
    }

    private void verifyPatch(String content, String expected, String label) throws Exception {
        Path file = Files.writeString(directory.resolve(label + ".diff"), content);
        Path index = Files.createDirectory(directory.resolve("index-" + label));
        git(index, "init", "--initial-branch=main");
        git(index, "fetch", "--quiet", seed.toUri().toString(), "refs/heads/submodule-diff");
        git(index, "read-tree", base);
        git(index, "apply", "--cached", file.toString());
        require(git(index, "write-tree").equals(git(seed, "rev-parse", expected + "^{tree}")), "Patch did not reproduce the expected Git index");
        git(index, "apply", "--cached", "--reverse", file.toString());
        require(git(index, "write-tree").equals(git(seed, "rev-parse", base + "^{tree}")), "Patch did not restore the original Git index");
    }

    private String commit(Path worktree, String message) throws Exception {
        git(worktree, "-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "--allow-empty", "-m", message);
        return git(worktree, "rev-parse", "HEAD");
    }

    private String git(Path worktree, String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, GIT_CONFIGURATION, worktree).strip();
    }

    private JsonNode read(String path) throws Exception {
        var response = steps.get(api(path));
        require(response.statusCode() == 200, "Expected an authorized submodule comparison for " + path);
        return json.readTree(response.body());
    }

    private String api(String path) { return "/api/repositories/" + repository + path; }
    private String attachment(String commit) { return "/commit-patch?commitId=" + commit + "&parentId=" + base; }
    private String compare(String tip, String method) { return "/compare?base=" + base + "&head=" + tip + "&method=" + method; }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
