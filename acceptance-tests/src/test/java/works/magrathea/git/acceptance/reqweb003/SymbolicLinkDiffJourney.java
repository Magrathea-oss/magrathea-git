package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

final class SymbolicLinkDiffJourney {
    private static final String PATCH_RELATION = "urn:magrathea-git:rel:commit-patch";
    private static final String TO_LINK = "links/to link ü";
    private static final String TO_EXECUTABLE = "links/to-executable";
    private static final String TO_BINARY = "links/to-binary";
    private static final String RETARGET = "links/retarget";
    private static final String CHMOD = "links/chmod";
    private static final List<String> PATHS = List.of(TO_LINK, TO_EXECUTABLE, TO_BINARY, RETARGET, CHMOD);
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path directory;
    private final Path seed;
    private final URI origin;
    private final String repository;
    private String base;
    private String head;
    private String wide;
    private String attachment;
    private String savedPatch;

    SymbolicLinkDiffJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path directory,
            URI origin, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.directory = directory;
        this.seed = directory.resolve("revision-seed");
        this.origin = origin;
        this.repository = repository;
    }

    void seed() throws Exception {
        git("switch", "--orphan", "symbolic-link-diff");
        Files.createDirectory(seed.resolve("links"));
        Files.writeString(seed.resolve(TO_LINK), "target.txt");
        link(TO_EXECUTABLE, "script.sh");
        link(TO_BINARY, "payload.dat");
        link(RETARGET, "old.txt");
        Files.writeString(seed.resolve(CHMOD), "#!/bin/sh\n");
        git("add", "--all");
        base = commit("Record original files and symbolic links");

        replace(TO_LINK);
        link(TO_LINK, "target.txt");
        Files.writeString(replace(TO_EXECUTABLE), "#!/bin/sh\nexit 0\n");
        Files.write(replace(TO_BINARY), new byte[]{0, 16, 32, 64});
        replace(RETARGET);
        link(RETARGET, "new.txt");
        git("add", "--all");
        git("update-index", "--chmod=+x", "--", TO_EXECUTABLE, CHMOD);
        head = commit("Change tracked entry types and file modes");

        var earlier = Files.createDirectory(seed.resolve("earlier"));
        for (int index = 0; index < 32; index++) {
            Files.writeString(earlier.resolve(String.format(Locale.ROOT, "%02d.txt", index)), "Comparison filler " + index + "\n");
        }
        git("add", "--", "earlier");
        wide = commit("Separate the mode changes from the first comparison page");
        steps.updateComparisonBranch(wide);
    }

    void verifyCommit() throws Exception {
        var detail = steps.revisionJson("/commit?commitId=" + head + "&parentId=" + base);
        verifyRecordedSides(detail, head);
        var sameBlob = change(detail, TO_LINK);
        require(sameBlob.path("oldObjectId").asText().equals(sameBlob.path("newObjectId").asText()),
                "The fixture needs a type change with identical bytes");
        attachment = detail.path("_links").path(PATCH_RELATION).path("href").asText();
        require(attachment.equals(origin + api("/commit-patch?commitId=" + head + "&parentId=" + base)),
                "The complete commit diff was not advertised");
        var response = steps.get(attachment);
        require(response.statusCode() == 200, "The pinned commit patch was unavailable");
        savedPatch = response.body();
        var patch = Files.writeString(directory.resolve("symlink-commit.diff"), savedPatch);
        steps.applyAndReverseComparisonPatch(patch, base, head, "symlink-commit");
        require(savedPatch.contains("deleted file mode 100644\n") && savedPatch.contains("new file mode 120000\n")
                && savedPatch.contains("old mode 100644\nnew mode 100755\n")
                && savedPatch.contains("GIT binary patch\n"), "The patch lost native mode or binary records");
    }

    void verifyCompare() throws Exception {
        for (String method : List.of("direct", "merge-base")) {
            var first = steps.revisionJson(compare(method));
            var second = steps.revisionJson(compare(method) + "&filePage=2");
            require(first.path("changedFilesTotal").asInt() == 37 && first.path("nextFilePage").asInt() == 2,
                    "The type changes did not stay on the captured second file page");
            verifyRecordedSides(second, wide);
            String patch = first.path("downloadPatch").asText();
            require(!patch.isBlank() && patch.equals(second.path("downloadPatch").asText()),
                    "The two comparison file pages do not share a complete patch");
            var stored = Files.writeString(directory.resolve("symlink-" + method + ".diff"), patch);
            steps.applyAndReverseComparisonPatch(stored, base, wide, "symlink-" + method);
        }
    }

    void verifyBrowser() throws Exception {
        steps.updateComparisonBranch(base);
        String selected = origin + "/#/repositories/" + repository + "/commits/" + head + "/parents/" + base;
        browser.setViewport(390, 844, true);
        browser.navigate(selected);
        verifyLabels();
        browser.reload();
        verifyLabels();
        var downloads = Files.createDirectory(directory.resolve("symlink-download"));
        browser.allowDownloads(downloads);
        browser.keyboardActivate("document.querySelector('[data-download-commit-patch]')", "Download the pinned Git diff");
        var saved = downloads.resolve("commit-" + head.substring(0, 12) + "-" + base.substring(0, 12) + ".diff");
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The pinned diff is saved") && Files.readString(saved).equals(savedPatch),
                "The browser saved a different commit patch");
        browser.navigate(origin + "/#/repositories/" + repository + "/compare/" + base + "/" + wide + "/merge-base/files/2");
        verifyLabels();
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The mode changes overflow the mobile view");
    }

    void verifyLimitAndAccess() throws Exception {
        Files.write(replace(TO_LINK), new byte[65_537]);
        git("add", "--", TO_LINK);
        var oversized = commit("Replace the symbolic link with a blob beyond the patch budget");
        steps.updateComparisonBranch(oversized);
        var selection = "commitId=" + oversized + "&parentId=" + wide;
        require(!steps.revisionJson("/commit?" + selection).path("_links").has(PATCH_RELATION)
                && steps.get(api("/commit-patch?" + selection)).statusCode() == 413,
                "An oversized replacement offered a complete patch");
        steps.removeCurrentRepositoryReadGrant();
        require(steps.get(attachment).statusCode() == 403 && steps.get(api(compare("merge-base") + "&filePage=2")).statusCode() == 403,
                "Revoked READ exposed a historical diff");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-git-mode-change]')")),
                "The denied browser retained the recorded mode transitions");
    }

    private void verifyLabels() {
        browser.waitForExpression("""
                [...document.querySelectorAll('[data-git-mode-change]')].some(row =>
                  row.dataset.gitModeChange === 'links/to link ü' &&
                  row.textContent.includes('Regular file (100644)') && row.textContent.includes('Symbolic link (120000)')) &&
                [...document.querySelectorAll('[data-git-mode-change]')].some(row =>
                  row.dataset.gitModeChange === 'links/to-executable' &&
                  row.textContent.includes('Symbolic link (120000)') && row.textContent.includes('Executable file (100755)'))
                """, "The recorded file types and octal modes are visible");
    }

    private void verifyRecordedSides(JsonNode delta, String target) throws Exception {
        require(delta.path("changes").size() == PATHS.size(), "A type replacement must stay on one file row");
        for (String path : PATHS) {
            var row = change(delta, path);
            verifySide(row, "old", base, path);
            verifySide(row, "new", target, path);
        }
    }

    private void verifySide(JsonNode row, String side, String commit, String path) throws Exception {
        var nativeEntry = git("ls-tree", commit, "--", path).split("[ \t]", 4);
        require(row.path(side + "Mode").asInt() == Integer.parseInt(nativeEntry[0], 8)
                && row.path(side + "ObjectId").asText().equals(nativeEntry[2]), "The diff changed a recorded Git mode or blob ID");
    }

    private static JsonNode change(JsonNode delta, String path) {
        return delta.path("changes").valueStream().filter(row -> path.equals(row.path("path").asText())).findFirst().orElseThrow();
    }

    private void link(String path, String target) throws Exception {
        Files.createSymbolicLink(seed.resolve(path), Path.of(target));
    }

    private Path replace(String path) throws Exception {
        var entry = seed.resolve(path);
        Files.delete(entry);
        return entry;
    }

    private String commit(String message) throws Exception {
        git("-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "-qm", message);
        return git("rev-parse", "HEAD");
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1"), seed).strip();
    }

    private String compare(String method) {
        return "/compare?base=" + base + "&head=" + wide + "&method=" + method;
    }

    private String api(String path) { return "/api/repositories/" + repository + path; }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
