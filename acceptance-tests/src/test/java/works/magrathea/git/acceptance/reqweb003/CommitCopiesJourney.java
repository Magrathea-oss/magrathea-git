package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

final class CommitCopiesJourney {
    private static final String PATCH = "urn:magrathea-git:rel:commit-patch";
    private static final String SOURCE = "z-unchanged.txt";
    private static final String DESTINATION = "zz-unchanged-source.txt";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path directory;
    private final Path seed;
    private final String repository;
    private final String parent;
    private final String copied;
    private String merge;

    CommitCopiesJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path directory, String repository, String parent, String copied) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.directory = directory;
        this.seed = directory.resolve("revision-seed");
        this.repository = repository;
        this.parent = parent;
        this.copied = copied;
    }

    void recordMerge() throws Exception {
        merge = git("commit-tree", copied + "^{tree}", "-p", parent, "-p", copied, "-m", "Merge the copied tree").strip();
        steps.updateComparisonBranch(merge);
    }

    void verifyNative() throws Exception {
        String query = query(merge, parent);
        var standard = steps.revisionJson(query + "&filePage=2");
        require(!standard.has("copies") && standard.path("changes").valueStream().noneMatch(row -> row.path("change").asText().equals("COPY")),
                "The ordinary view must preserve its change classification");
        String exactPatch = standard.path("_links").path(PATCH).path("href").asText();
        require(!exactPatch.isEmpty(), "The ordinary view must offer the full selected-parent diff");
        for (String mode : List.of("detect", "all")) {
            var arguments = new ArrayList<>(List.of("diff", "--name-status", "-C60%"));
            if (mode.equals("all")) arguments.add("--find-copies-harder");
            arguments.addAll(List.of(parent, merge, "--"));
            var expected = git(arguments.toArray(String[]::new)).lines().toList();
            require(expected.size() == 37 && expected.stream().filter(row -> row.startsWith("C")).count() == (mode.equals("all") ? 3 : 2),
                    "The native fixture must distinguish the two copy modes");
            var rows = new ArrayList<String>();
            for (int page = 1; page <= 2; page++) {
                var observed = steps.revisionJson(query + "&copies=" + mode + "&filePage=" + page);
                require(observed.path("copies").asText().equals(mode) && !observed.has("copyDetectionLimited")
                                && observed.path("filePage").asInt() == page && observed.path("base").asText().equals(parent)
                                && observed.path("objectId").asText().equals(merge) && observed.path("changedFilesTotal").asInt() == expected.size()
                                && observed.path("_links").path(PATCH).path("href").asText().equals(exactPatch),
                        "The selected copy mode, parent and complete patch must survive file paging");
                observed.path("changes").valueStream().map(CommitCopiesJourney::nameStatus).forEach(rows::add);
            }
            require(expected.equals(rows), "The commit file pages must match Git copy and rename paths, scores and ordering");
        }
        var filtered = steps.revisionJson(query + "&copies=all&fileFilter=" + SOURCE + "&whitespace=ignore-all");
        var copy = filtered.path("changes").get(0);
        require(filtered.path("changes").size() == 1 && nameStatus(copy).equals("C100\t" + SOURCE + "\t" + DESTINATION)
                        && filtered.path("_links").path(PATCH).path("href").asText().equals(exactPatch),
                "A literal filter on the unchanged source must find the copy without changing the complete attachment");
        checkFile(copy.path("before"), parent, SOURCE);
        checkFile(copy.path("after"), merge, DESTINATION);
        var other = steps.revisionJson(query(merge, copied) + "&copies=all");
        require(other.path("copies").asText().equals("all") && other.path("base").asText().equals(copied)
                        && other.path("changes").isEmpty() && !other.path("_links").has(PATCH),
                "The identical second parent must produce its own empty comparison");
        var response = steps.get(exactPatch);
        require(response.statusCode() == 200 && response.headers().firstValue("Content-Disposition").orElse("").startsWith("attachment;"),
                "Copy display changed attachment admission");
        Path patch = Files.writeString(directory.resolve("commit-copy-view.diff"), response.body());
        steps.applyAndReverseComparisonPatch(patch, parent, merge, "commit-copy-view");
        for (var invalid : List.of("", "harder", "detect&copies=all")) steps.assertRevisionFailure(query + "&copies=" + invalid, 400);
        steps.assertRevisionFailure(exactPatch.substring(exactPatch.indexOf("/commit-patch")) + "&copies=all", 400);
    }

    private void checkFile(JsonNode link, String commit, String path) throws Exception {
        String href = link.path("_links").path("self").path("href").asText();
        require(URI.create(href).getQuery().equals("commitId=" + commit + "&path=" + path) && steps.get(href).statusCode() == 200,
                "A copy side must open the captured Git file");
    }

    private static String nameStatus(JsonNode row) {
        String path = row.path("path").asText();
        return switch (row.path("change").asText()) {
            case "ADD" -> "A\t" + path;
            case "MODIFY" -> "M\t" + path;
            case "DELETE" -> "D\t" + path;
            case "COPY", "RENAME" -> row.path("change").asText().substring(0, 1)
                    + "%03d".formatted(row.path("similarity").asInt()) + "\t" + row.path("oldPath").asText() + "\t" + path;
            default -> throw new AssertionError("Unexpected change " + row);
        };
    }

    void browse() throws Exception {
        String exact = address(merge, parent);
        browser.setViewport(390, 844, true);
        browser.navigate(exact);
        browser.waitForText("Files 1–32 of 37");
        toggle("data-commit-copies");
        browser.waitForExpression("location.href.endsWith('/copies') && document.querySelector('[data-commit-copies]').checked",
                "Detect copies uses the captured parent");
        toggle("data-commit-copy-all");
        browser.waitForExpression("location.href.endsWith('/copies/all') && document.querySelector('[data-commit-copy-all]').checked",
                "The browser shows the all-source copy view");
        press("[data-commit-file-page=next]", "Open the second copy page");
        browser.waitForText("Copied · " + SOURCE + " → " + DESTINATION);
        steps.updateComparisonBranch(parent);
        browser.reload();
        browser.waitForText("Copied · " + SOURCE + " → " + DESTINATION);
        require((exact + "/copies/all/files/2").equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-commit-copy-all]').checked"
                                + " && document.documentElement.scrollWidth <= innerWidth")),
                "Copy mode and file page must survive branch movement without mobile overflow");
        press("[data-diff-parent='" + copied + "']", "Show the second parent");
        browser.waitForExpression("location.href.endsWith('/parents/" + copied + "/copies/all')"
                + " && document.querySelector('[data-diff-parent].active, [data-diff-parent][aria-current]')?.dataset.diffParent==='" + copied + "'",
                "Changing parent preserves the copy mode and starts a new file window");
        browser.navigate(exact + "/copies/all/files/2");
        browser.waitForText("Copied · " + SOURCE + " → " + DESTINATION);
        press("[data-commit-whitespace]", "Ignore whitespace in copied files");
        browser.waitForExpression("location.href.endsWith('/copies/all/ignore-whitespace/files/2')"
                + " && document.querySelector('[data-commit-copy-all]').checked", "Whitespace changes keep the copy mode and page");
        browser.evaluate("document.querySelector('[data-commit-file-filter]').value = '" + SOURCE + "'");
        press("[data-apply-commit-file-filter]", "Find the unchanged source path");
        browser.waitForText("Copied · " + SOURCE + " → " + DESTINATION);
        String filtered = exact + "/copies/all/ignore-whitespace/match/" + SOURCE;
        require(filtered.equals(browser.evaluate("location.href")), "A literal copy filter must start at the first matching file page");
        openCopySide("before", parent, SOURCE);
        browser.navigate(filtered);
        browser.waitForText("Copied · " + SOURCE + " → " + DESTINATION);
        openCopySide("after", merge, DESTINATION);
    }

    private void openCopySide(String side, String commit, String path) throws Exception {
        press("[data-diff-file-path='" + DESTINATION + "'] [data-diff-file-version='" + side + "']", "Open the captured copy " + side);
        browser.waitForExpression("location.hash.endsWith('/blob/" + commit + "/" + path + "')",
                "The copied file side opens its exact Git snapshot");
        browser.waitForText("Unmodified documents live in the source tree.");
    }

    void checkLimits() throws Exception {
        Path sources = Files.createDirectory(seed.resolve("other-copy-sources"));
        for (int index = 0; index < 129; index++) Files.writeString(sources.resolve(index + ".txt"), "Other copy source " + index + "\n");
        git("add", "-A");
        git("commit", "-m", "Record many possible copy sources");
        String crowded = git("rev-parse", "HEAD").strip();
        Files.copy(seed.resolve(SOURCE), seed.resolve("new-copy.txt"));
        git("add", "-A");
        git("commit", "-m", "Copy an unchanged path in the large tree");
        String head = git("rev-parse", "HEAD").strip();
        steps.updateComparisonBranch(head);
        String query = query(head, crowded);
        var regular = steps.revisionJson(query);
        var limited = steps.revisionJson(query + "&copies=all");
        require(limited.path("copies").asText().equals("all") && limited.path("copyDetectionLimited").asBoolean()
                        && limited.path("changes").equals(regular.path("changes")) && regular.path("_links").has(PATCH)
                        && limited.path("_links").path(PATCH).equals(regular.path("_links").path(PATCH)),
                "An exhausted source scan must keep the ordinary rows and full patch");
        browser.navigate(address(head, crowded) + "/copies/all");
        browser.waitForText("Copy detection was limited. Showing the regular comparison.");
        steps.removeCurrentRepositoryReadGrant();
        for (var suffix : List.of("", "&copies=detect", "&copies=all")) steps.assertRevisionFailure(query + suffix, 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-commit-copies], [data-download-commit-patch]')")),
                "The browser must conceal copy controls and patch after revocation");
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), seed);
    }

    private void toggle(String attribute) {
        String focused = "document.activeElement?.hasAttribute('" + attribute + "')";
        for (int index = 0; index < 96 && !Boolean.TRUE.equals(browser.evaluate(focused)); index++) browser.pressTab();
        require(Boolean.TRUE.equals(browser.evaluate(focused)), "The copy control must be keyboard reachable");
        browser.pressSpace();
    }

    private void press(String selector, String name) {
        browser.keyboardActivate("document.querySelector(\"" + selector + "\")", name);
    }

    private String query(String commit, String base) { return "/commit?commitId=" + commit + "&parentId=" + base; }

    private String address(String commit, String base) {
        return origin + "/#/repositories/" + repository + "/commits/" + commit + "/parents/" + base;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
