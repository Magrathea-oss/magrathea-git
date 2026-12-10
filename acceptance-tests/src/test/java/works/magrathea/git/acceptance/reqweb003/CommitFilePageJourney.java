package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

final class CommitFilePageJourney {
    private static final String SOURCE = "aa-old.txt";
    private static final String DESTINATION = "zz-renamed.txt";
    private static final String PATCH_REL = "urn:magrathea-git:rel:commit-patch";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final Path hosted;
    private final URI origin;
    private final String repository;
    private String parent;
    private String captured;
    private String advanced;
    private String completePatch;

    CommitFilePageJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path seed, Path hosted,
            URI origin, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.seed = seed;
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
    }

    void seed() throws Exception {
        seed(false);
    }

    void seedContext() throws Exception {
        seed(true);
    }

    private void seed(boolean contextFixture) throws Exception {
        Files.createDirectories(seed.resolve("files"));
        git("init", "-q", "-b", "main");
        Files.writeString(seed.resolve(SOURCE), "Distinct file to rename unchanged\n");
        for (int i = 1; i <= 70; i++) Files.writeString(seed.resolve(path(i)), "Original line " + i + "\n");
        if (contextFixture) Files.writeString(seed.resolve(path(69)), contextText(64));
        parent = commit("Record the exact parent of the file windows");
        for (int i = 1; i <= 70; i++) Files.writeString(seed.resolve(path(i)), "Captured line " + i + "\n");
        if (contextFixture) {
            var text = contextText(64).replace("Context fixture line 5\n", "  Context fixture line 5\n");
            Files.writeString(seed.resolve(path(69)), changeContextLines(text, 24, 38));
        }
        Files.writeString(seed.resolve(path(34)), "  Original line 34\n");
        git("mv", SOURCE, DESTINATION);
        captured = commit("Capture three changed-file windows");
        publish();
    }

    void verify() throws Exception {
        var nativeRows = git("diff", "--name-status", "-M", parent, captured, "--").lines().toList();
        require(nativeRows.size() == 71 && nativeRows.getLast().equals("R100\t" + SOURCE + "\t" + DESTINATION),
                "The native fixture must pair a rename from opposite ends of the path order");
        var first = steps.revisionJson(query());
        require(first.path("filePage").asInt() == 1 && first.path("nextFilePage").asInt() == 2,
                "The first commit file window must expose the exact next page");
        var second = steps.revisionJson(query() + "&filePage=" + first.path("nextFilePage").asInt());
        var third = steps.revisionJson(query() + "&filePage=" + second.path("nextFilePage").asInt());
        var pages = List.of(first, second, third);
        for (int index = 0; index < pages.size(); index++) {
            var window = pages.get(index);
            int offset = index * 32;
            require(window.path("filePage").asInt() == index + 1 && captured.equals(window.path("objectId").asText())
                            && parent.equals(window.path("base").asText()) && !window.path("fileTraversalLimited").asBoolean(true)
                            && window.path("changedFilesTotal").asInt() == nativeRows.size()
                            && rows(window).equals(nativeRows.subList(offset, Math.min(offset + 32, nativeRows.size()))),
                    "A bounded file window differs from native Git");
        }
        require(!third.has("nextFilePage") && third.path("previousFilePage").asInt() == 2
                        && second.path("previousFilePage").asInt() == 1 && !first.has("previousFilePage")
                        && second.equals(steps.revisionJson(query() + "&filePage=" + third.path("previousFilePage").asInt())),
                "Reverse paging must restore the same complete observed window");
        var filtered = steps.revisionJson(query() + "&filePage=2&whitespace=ignore-all");
        var style = filtered.path("changes").valueStream().filter(row -> row.path("path").asText().equals(path(34))).findFirst().orElseThrow();
        require(rows(filtered).equals(rows(second)) && style.path("patch").asText().isEmpty(), "Whitespace filtering must preserve window membership");
    }

    void browse() throws Exception {
        String base = origin + "/#/repositories/" + repository + "/commits/" + captured + "/parents/" + parent;
        browser.setViewport(390, 844, true);
        browser.navigate(base);
        browser.waitForText("Files 1–32 of 71");
        press("[data-commit-whitespace]", "Ignore whitespace");
        browser.waitForExpression("location.href === '" + base + "/ignore-whitespace'", "The pinned filter is selected");
        press("[data-commit-file-page=next]", "Next files");
        browser.waitForText("Files 33–64 of 71");
        browser.waitForText("Only whitespace changed");
        require((base + "/ignore-whitespace/files/2").equals(browser.evaluate("location.href")), "The file page and filter must be in the address");
        Files.writeString(seed.resolve(path(34)), "Later branch content\n");
        advanced = commit("Advance past the captured file windows");
        publish();
        browser.reload();
        browser.waitForText("Only whitespace changed");
        press("[data-commit-file-page=next]", "Next files");
        browser.waitForText("Files 65–71 of 71");
        browser.waitForText("Renamed · " + SOURCE + " → " + DESTINATION);
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-commit-file-page=next]')"
                + " && document.documentElement.scrollWidth <= innerWidth")), "The terminal mobile window must end without overflow");
        press("[data-commit-file-page=previous]", "Previous files");
        browser.waitForText("Files 33–64 of 71");
        press("[data-commit-whitespace]", "Include whitespace changes on the same page");
        browser.waitForExpression("location.href === '" + base + "/files/2' && document.body.textContent.includes('Files 33–64 of 71')"
                + " && !document.body.textContent.includes('Only whitespace changed')", "Changing the display must retain the file page");
    }

    void deny() throws Exception {
        assertProblem(query() + "&filePage=4", 404);
        assertProblem(query() + "&filePage=129", 400);
        assertProblem(query() + "&filePage=2&filePage=3", 400);
        Path deep = seed.resolve("zz-depth");
        for (int i = 0; i < 34; i++) deep = deep.resolve("nested");
        Files.createDirectories(deep);
        Files.writeString(deep.resolve("hidden-by-depth.txt"), "Beyond the tree depth limit\n");
        String limited = commit("Reach the tree traversal ceiling");
        publish();
        var bounded = steps.revisionJson("/commit?commitId=" + limited + "&parentId=" + advanced);
        require(bounded.path("fileTraversalLimited").asBoolean() && !bounded.has("changedFilesTotal")
                && !bounded.has("nextFilePage") && !bounded.path("_links").has(PATCH_REL),
                "A work-limited tree must disclose its incomplete observation and withhold its attachment");
        assertProblem(patchQuery(limited, advanced), 413);
        steps.removeCurrentRepositoryReadGrant();
        assertProblem(query() + "&filePage=2", 403);
    }

    void verifyFilter() throws Exception {
        var nativeRows = git("diff", "--name-status", "-M", parent, captured, "--").lines().toList();
        for (String term : List.of("files/", ".txt", SOURCE, path(69), "change-0*", "CHANGE-69")) {
            var expected = nativeRows.stream().filter(row -> List.of(row.split("\t")).stream().skip(1)
                    .anyMatch(path -> path.contains(term))).toList();
            var combined = new ArrayList<String>();
            var window = steps.revisionJson(filterQuery(term));
            for (int page = 1; ; page++) {
                require(term.equals(window.path("fileFilter").asText()) && window.path("filePage").asInt() == page
                                && window.path("changedFilesTotal").asInt(-1) == expected.size()
                                && captured.equals(window.path("objectId").asText()) && parent.equals(window.path("base").asText()),
                        "The file window must describe the admitted literal filter at the exact parent");
                combined.addAll(rows(window));
                if (!window.has("nextFilePage")) break;
                require(window.path("nextFilePage").asInt() == page + 1 && page < 3, "Invalid filtered continuation");
                window = steps.revisionJson(filterQuery(term) + "&filePage=" + (page + 1));
            }
            require(expected.equals(combined), "Filtering must precede paging and preserve the Git rename pair and order");
        }
        require(steps.revisionJson(filterQuery(SOURCE)).path("changes").get(0).path("path").asText().equals(DESTINATION),
                "The previous name must find the same rename and its destination");
    }

    void browseFilter() throws Exception {
        String base = origin + "/#/repositories/" + repository + "/commits/" + captured + "/parents/" + parent;
        browser.setViewport(390, 844, true);
        browser.navigate(base);
        browser.waitForText("Files 1–32 of 71");
        press("[data-commit-whitespace]", "Ignore whitespace before filtering");
        submitFilter("files/");
        browser.waitForText("Files 1–32 of 70");
        press("[data-commit-file-page=next]", "Next matched files");
        browser.waitForText("Files 33–64 of 70");
        browser.waitForText("Only whitespace changed");
        Files.writeString(seed.resolve(path(34)), "Later branch content\n");
        advanced = commit("Advance past the captured file filter");
        publish();
        browser.reload();
        browser.waitForText("Files 33–64 of 70");
        require((base + "/ignore-whitespace/files/2/match/files%2F").equals(browser.evaluate("location.href"))
                        && "files/".equals(browser.evaluate("document.querySelector('[data-commit-file-filter]').value")),
                "The matched file page and filter must be pinned across reload");
        submitFilter("change-69");
        browser.waitForText("Captured line 69");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-commit-file-page=next]')"
                + " && document.documentElement.scrollWidth <= innerWidth && location.hash.endsWith('/ignore-whitespace/match/change-69')")),
                "The new filter must start at its first page and show the later file directly");
        press("[data-clear-commit-file-filter]", "Clear the changed-file filter");
        browser.waitForText("Files 1–32 of 71");
        String small = "/commit?commitId=" + advanced + "&parentId=" + captured;
        var ordinary = steps.revisionJson(small);
        var filtered = steps.revisionJson(small + "&fileFilter=unmatched");
        require(filtered.path("changes").isEmpty() && ordinary.path("_links").has(PATCH_REL)
                        && ordinary.path("_links").path(PATCH_REL).equals(filtered.path("_links").path(PATCH_REL)),
                "The eligible attachment must still refer to the complete unfiltered diff");
    }

    private void submitFilter(String term) throws Exception {
        browser.waitForExpression("!!document.querySelector('[data-commit-file-filter]')", "The changed-file filter is available");
        browser.evaluate("document.querySelector('[data-commit-file-filter]').value = '" + term + "'");
        press("[data-apply-commit-file-filter]", "Filter changed files");
    }

    void denyFilter() throws Exception {
        assertProblem(query() + "&fileFilter=", 400);
        assertProblem(filterQuery("change-69") + "&fileFilter=renamed", 400);
        assertProblem(filterQuery("a".repeat(129)), 400);
        assertProblem(query() + "&fileFilter=%0A", 400);
        assertProblem(filterQuery("change-69") + "&filePage=2", 404);
        steps.removeCurrentRepositoryReadGrant();
        assertProblem(filterQuery("change-69"), 403);
    }

    void verifyAttachment() throws Exception {
        String expected = origin + "/api/repositories/" + repository + patchQuery(captured, parent);
        for (String selection : List.of(query(), query() + "&filePage=2", query() + "&filePage=3",
                filterQuery("files/") + "&filePage=2&whitespace=ignore-all", filterQuery("unmatched"))) {
            require(expected.equals(steps.revisionJson(selection).path("_links").path(PATCH_REL).path("href").asText()),
                    "The file window must advertise the complete selected-parent attachment across pages and display filters");
        }
        completePatch = attachment(captured, parent);
        require(completePatch.contains("rename from " + SOURCE) && completePatch.contains("rename to " + DESTINATION),
                "The complete attachment must preserve rename metadata across file windows");
        verifyApply(completePatch, captured, parent);
        verifyApply(attachment(parent, null), parent, null);
    }

    void browseAttachment() throws Exception {
        String address = origin + "/#/repositories/" + repository + "/commits/" + captured + "/parents/" + parent
                + "/ignore-whitespace/files/2/match/files%2F";
        browser.setViewport(390, 844, true);
        browser.navigate(address);
        browser.waitForText("Files 33–64 of 70");
        browser.waitForText("Download full diff");
        Files.writeString(seed.resolve(path(34)), "Later branch content\n");
        advanced = commit("Advance beyond the captured attachment");
        publish();
        browser.reload();
        browser.waitForText("Download full diff");
        var downloads = Files.createTempDirectory(seed.getParent(), "whole-diff-download-");
        browser.allowDownloads(downloads);
        press("[data-download-commit-patch]", "Download the complete diff from the filtered page");
        var saved = downloads.resolve(filename(captured, parent));
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The browser saved the complete attachment")
                        && completePatch.equals(Files.readString(saved)) && address.equals(browser.evaluate("location.href")),
                "The saved whole diff must reproduce the original attachment and retain the filtered route");
    }

    void denyAttachment() throws Exception {
        for (int i = 1; i <= 50; i++) Files.writeString(seed.resolve(path(i)), "Attachment spill " + i + " " + "x".repeat(4096) + "\n");
        String tooLarge = commit("Reach the complete attachment byte limit");
        publish();
        var page = steps.revisionJson("/commit?commitId=" + tooLarge + "&parentId=" + advanced + "&filePage=2");
        require(!page.path("fileTraversalLimited").asBoolean(true) && page.path("filePage").asInt() == 2
                        && page.path("changedFilesTotal").asInt() == 50 && !page.path("_links").has(PATCH_REL),
                "A comparison beyond the attachment byte limit must still show the later file page");
        assertProblem(patchQuery(tooLarge, advanced), 413);
        assertProblem(patchQuery(captured, parent) + "&filePage=2", 400);
        steps.removeCurrentRepositoryReadGrant();
        assertProblem(patchQuery(captured, parent), 403);
    }

    void verifyContext() throws Exception {
        String selection = filterQuery("files/") + "&filePage=3&whitespace=ignore-all&copies=detect";
        var regular = steps.revisionJson(selection);
        var expanded = steps.revisionJson(selection + "&context=10");
        require(expanded.path("context").asInt() == 10 && !regular.has("context") && rows(expanded).equals(rows(regular))
                        && expanded.path("filePage").asInt() == 3 && parent.equals(expanded.path("base").asText())
                        && expanded.path("whitespace").asText().equals("ignore-all") && expanded.path("copies").asText().equals("detect"),
                "The requested ten lines of context must be admitted on the exact selected file page");
        for (int context : List.of(3, 10)) {
            var change = row(context == 3 ? regular : expanded, path(69));
            var nativeDiff = git("diff", "--histogram", "-w", "-U" + context, parent, captured, "--", path(69));
            String nativeHunks = nativeDiff.substring(nativeDiff.indexOf("@@ ")).replaceAll("(?m)^(@@ .*? @@) .*$", "$1").stripTrailing();
            require(change.path("patch").asText().stripTrailing().equals(nativeHunks)
                            && change.path("hunks").size() == (context == 3 ? 2 : 1),
                    "The numbered and unified views must follow the native Git hunk boundaries");
        }
        var contextLine = row(expanded, path(69)).path("hunks").get(0).path("lines").get(0);
        require(contextLine.path("oldLine").asInt() == 14 && contextLine.path("newLine").asInt() == 14,
                "An expanded unchanged line must keep both exact line coordinates");
        require(regular.path("lineSummary").equals(expanded.path("lineSummary"))
                        && regular.path("_links").has(PATCH_REL)
                        && regular.path("_links").path(PATCH_REL).equals(expanded.path("_links").path(PATCH_REL)),
                "More context must preserve edit totals and the exact complete attachment");
        verifyApply(attachment(captured, parent), captured, parent);
    }

    void browseContext() throws Exception {
        String base = origin + "/#/repositories/" + repository;
        String exact = base + "/commits/" + captured + "/parents/" + parent + "/copies/ignore-whitespace";
        String selection = "/files/3/match/files%2F";
        String expanded = exact + "/more-context" + selection;
        browser.setViewport(390, 844, true);
        browser.navigate(exact + selection);
        browser.waitForText("Files 65–70 of 70");
        press("[data-commit-context]", "Show more Git context");
        browser.waitForExpression("location.href==='" + expanded + "' && document.activeElement.matches('[data-commit-context]')",
                "The context action keeps its focus and exact selection");
        Files.writeString(seed.resolve(path(34)), "Advance after recording the context\n");
        advanced = commit("Advance beyond the captured context");
        publish();
        browser.reload();
        browser.waitForText("Show less context");
        press("[data-commit-diff-layout=split]", "Show numbered context in split layout");
        String link = "document.querySelector('[data-split-path=\"" + path(69) + "\"] [data-old-line=\"14\"] a')";
        String expectedFile = base + "/blob/" + parent + "/" + path(69) + "#L14";
        browser.waitForExpression(link + "?.href==='" + expectedFile + "' && document.documentElement.scrollWidth <= innerWidth",
                "The added context row links to the exact parent line without mobile overflow");
        browser.keyboardActivate(link, "Open the added context line");
        browser.waitForExpression("location.href==='" + expectedFile + "'", "The browser opens the captured parent line");
        browser.navigate(expanded);
        browser.waitForText("Show less context");
        press("[data-commit-context]", "Restore the default context");
        browser.waitForExpression("location.href==='" + exact + selection + "' && document.body.textContent.includes('Show more context')",
                "Default context restores the same file page, filter and copy mode");
    }

    void checkContextLimits() throws Exception {
        for (int i = 1; i <= 32; i++) Files.writeString(seed.resolve(path(i)), contextText(146));
        String before = commit("Record files for the context line budget");
        for (int i = 1; i <= 32; i++) {
            Files.writeString(seed.resolve(path(i)), changeContextLines(contextText(146), 14, 44, 74, 104, 134));
        }
        String after = commit("Exhaust the numbered context line budget");
        publish();
        String selection = "/commit?commitId=" + after + "&parentId=" + before;
        var ordinary = steps.revisionJson(selection);
        var expanded = steps.revisionJson(selection + "&context=10");
        var last = row(expanded, path(32));
        require(row(ordinary, path(32)).has("hunks") && !last.has("hunks") && last.path("status").asText().equals("TEXT")
                        && last.path("patch").asText().contains("Amended fixture line 134"),
                "The numbered row limit must preserve the full unified text in its bounded file page");
        for (String badContext : List.of("", "3", "11", "-1", "010", "10&context=10")) {
            assertProblem(query() + "&context=" + badContext, 400);
        }
        assertProblem(patchQuery(captured, parent) + "&context=10", 400);
        steps.removeCurrentRepositoryReadGrant();
        assertProblem(query() + "&context=10", 403);
        assertProblem(patchQuery(captured, parent), 403);
    }

    private static JsonNode row(JsonNode detail, String path) {
        return detail.path("changes").valueStream().filter(item -> item.path("path").asText().equals(path)).findFirst().orElseThrow();
    }

    private static String contextText(int lines) {
        var text = new StringBuilder();
        for (int line = 1; line <= lines; line++) text.append("Context fixture line ").append(line).append('\n');
        return text.toString();
    }

    private static String changeContextLines(String text, int... lines) {
        for (int line : lines) text = text.replace("Context fixture line " + line + "\n", "Amended fixture line " + line + "\n");
        return text;
    }

    private String attachment(String head, String base) throws Exception {
        var response = steps.get("/api/repositories/" + repository + patchQuery(head, base));
        require(response.statusCode() == 200 && response.headers().firstValue("Content-Disposition").orElse("").contains(filename(head, base))
                        && response.body().getBytes(StandardCharsets.UTF_8).length <= 128 * 1024,
                "The full Git attachment must be bounded and named for the exact comparison");
        return response.body();
    }

    private void verifyApply(String patch, String head, String base) throws Exception {
        Path file = Files.writeString(seed.resolve("verified-complete.diff"), patch);
        var index = seed.resolve("verification.index");
        var env = new HashMap<>(steps.gitEnvironment());
        env.put("GIT_INDEX_FILE", index.toString());
        try {
            if (base == null) git(env, "read-tree", "--empty");
            else git(env, "read-tree", base);
            String before = git(env, "write-tree");
            git(env, "apply", "--cached", "--whitespace=nowarn", file.toString());
            require(git("rev-parse", head + "^{tree}").equals(git(env, "write-tree")), "The whole patch must reconstruct the captured commit tree");
            git(env, "apply", "--cached", "--reverse", "--whitespace=nowarn", file.toString());
            require(before.equals(git(env, "write-tree")), "The reverse whole patch must restore the original tree");
        } finally {
            Files.deleteIfExists(index);
            Files.delete(file);
        }
    }

    private static String patchQuery(String head, String base) {
        return "/commit-patch?commitId=" + head + (base == null ? "" : "&parentId=" + base);
    }

    private static String filename(String head, String base) {
        return "commit-" + head.substring(0, 12) + "-" + (base == null ? "root" : base.substring(0, 12)) + ".diff";
    }

    private static List<String> rows(JsonNode detail) {
        return detail.path("changes").valueStream().map(row -> row.path("change").asText().equals("RENAME")
                ? "R" + row.path("similarity").asInt() + "\t" + row.path("oldPath").asText() + "\t" + row.path("path").asText()
                : row.path("change").asText().substring(0, 1) + "\t" + row.path("path").asText()).toList();
    }

    private void assertProblem(String resource, int status) throws Exception {
        var response = steps.get("/api/repositories/" + repository + resource);
        require(response.statusCode() == status && !response.body().contains(path(34)) && !response.body().contains(SOURCE)
                        && response.headers().firstValue("Content-Type").orElse("").contains("application/problem+json"),
                "Invalid or denied file page exposed Git content");
    }

    private void press(String selector, String description) throws Exception {
        browser.keyboardActivate("document.querySelector('" + selector + "')", description);
    }

    private void publish() throws Exception {
        git("--git-dir=" + hosted, "fetch", "--no-tags", "--no-auto-maintenance", seed.toUri().toString(), "refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private String commit(String message) throws Exception {
        git("add", "-A");
        git("commit", "--no-gpg-sign", "-qm", message);
        return git("rev-parse", "HEAD");
    }

    private String git(String... arguments) throws Exception {
        return git(steps.gitEnvironment(), arguments);
    }

    private String git(Map<String, String> environment, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "core.autocrlf=false"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, environment, seed).strip();
    }

    private String query() { return "/commit?commitId=" + captured + "&parentId=" + parent; }
    private String filterQuery(String term) { return query() + "&fileFilter=" + URLEncoder.encode(term, StandardCharsets.UTF_8); }
    private static String path(int number) { return "files/change-%02d.txt".formatted(number); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
