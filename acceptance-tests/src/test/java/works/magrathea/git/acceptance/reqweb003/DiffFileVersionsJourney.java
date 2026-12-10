package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

final class DiffFileVersionsJourney {
    private static final String OLD = "files/old name.txt";
    private static final String RENAMED = "files/renamed # ü.txt";
    private static final String REPLACED = "files/type";
    private static final String DELETED = "files/deleted.txt";
    private static final String ADDED = "files/added.txt";
    private static final String LONG = "files/zz-long.txt";
    private static final String LITERAL = "earlier/[literal] # ü.txt";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final URI origin;
    private final String repository;
    private String base;
    private String target;
    private String merge;
    private String wide;
    private String scopedHead;
    private String copyBase;
    private String copyHead;
    private String oldLink;

    DiffFileVersionsJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path directory,
            URI origin, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.seed = directory.resolve("revision-seed");
        this.origin = origin;
        this.repository = repository;
    }

    void seed() throws Exception {
        git("switch", "--orphan", "diff-navigation-root");
        Files.createDirectory(seed.resolve("files"));
        Files.writeString(seed.resolve(OLD), "Shared rename context\n".repeat(15) + "Original base text\n");
        Files.writeString(seed.resolve(REPLACED), "The regular file used in the base\n");
        Files.writeString(seed.resolve(DELETED), "Removed from the source\n");
        base = commit("Record the merge-base entries");
        git("switch", "-c", "diff-navigation-target");
        Files.writeString(seed.resolve(OLD), "Target parent text\n", StandardOpenOption.APPEND);
        target = commit("Change the original file only on the target");

        git("switch", "-c", "diff-navigation-source", base);
        git("mv", "--", OLD, RENAMED);
        Files.writeString(seed.resolve(RENAMED), "Source revision text\n", StandardOpenOption.APPEND);
        Files.delete(seed.resolve(REPLACED));
        Files.createSymbolicLink(seed.resolve(REPLACED), Path.of("renamed # ü.txt"));
        Files.delete(seed.resolve(DELETED));
        Files.writeString(seed.resolve(ADDED), "Added on the source\n");
        String head = commit("Record a rename and a type replacement");
        merge = git("-c", "user.name=Operator", "-c", "user.email=operator@example.test",
                "commit-tree", head + "^{tree}", "-p", target, "-p", base, "-m", "Review a merge relative to either parent");
        Path prefix = Files.createDirectory(seed.resolve("earlier"));
        for (int index = 0; index < 32; index++) {
            Files.writeString(prefix.resolve(String.format(Locale.ROOT, "%02d.txt", index)), "Earlier changed file " + index + "\n");
        }
        Files.writeString(seed.resolve(LONG), "x\n".repeat(2049));
        wide = commit("Place the recorded file changes on the later comparison page");
        require(git("merge-base", target, wide).equals(base), "The fixture needs different direct and common bases");
        steps.updateComparisonBranch(merge);
        steps.updateComparisonBranch(wide);
    }

    void verifyCommit() throws Exception {
        for (var parent : List.of(target, base)) {
            var detail = steps.revisionJson(detail(parent));
            require(detail.path("base").asText().equals(parent), "The commit selected a different parent");
            verifySides(detail, parent, merge);
        }
        var root = steps.revisionJson("/commit?commitId=" + base);
        var entry = file(root, OLD);
        require(!root.has("base") && !entry.has("before"), "A root change advertised a parent version");
        version(entry, "after", base, OLD, "FILE", "file", "100644");
        oldLink = file(steps.revisionJson(detail(target)), RENAMED).path("before").path("_links").path("self").path("href").asText();
    }

    void verifyCompare() throws Exception {
        for (var method : List.of("direct", "merge-base")) {
            var effective = method.equals("direct") ? target : base;
            var page = steps.revisionJson(compare(method));
            require(page.path("diffBase").asText().equals(effective) && page.path("filePage").asInt() == 2,
                    "The comparison discarded the selected base or file page");
            verifySides(page, effective, wide);
        }
    }

    void verifyNumberedComparison() throws Exception {
        for (var method : List.of("direct", "merge-base")) {
            boolean direct = method.equals("direct");
            String effective = direct ? target : base;
            var page = steps.revisionJson(compare(method));
            var renamed = file(page, RENAMED);
            String nativeDiff = git("diff", "--no-ext-diff", "--no-color", "-M", effective, wide, "--", OLD, RENAMED);
            var hunk = renamed.path("hunks").path(0);
            String header = "@@ -" + hunk.path("oldStart").asInt() + "," + hunk.path("oldCount").asInt()
                    + " +" + hunk.path("newStart").asInt() + "," + hunk.path("newCount").asInt() + " @@";
            require(nativeDiff.contains(header) && renamed.path("hunks").size() == 1,
                    "The comparison must publish the rename hunk with Git's old and new coordinates");
            var oldLines = git("show", effective + ":" + OLD).lines().toList();
            var newLines = git("show", wide + ":" + RENAMED).lines().toList();
            for (var line : hunk.path("lines")) {
                int oldLine = line.path("oldLine").asInt();
                int newLine = line.path("newLine").asInt();
                String contents = line.path("text").asText();
                require((oldLine > 0 || newLine > 0)
                        && (oldLine == 0 || oldLines.get(oldLine - 1).equals(contents))
                        && (newLine == 0 || newLines.get(newLine - 1).equals(contents)),
                        "A recorded coordinate identifies different source text in Git");
            }
            require(hunk.path("lines").valueStream().anyMatch(line -> line.path("oldLine").asInt() == 0
                    && line.path("newLine").asInt() == 17), "The source addition must have only its new coordinate");
            require(hunk.path("lines").valueStream().anyMatch(line -> line.path("oldLine").asInt() == 17
                    && line.path("newLine").asInt() == 0) == direct, "Only the direct diff removes the target-only line");
            var longFile = file(page, LONG);
            require(longFile.path("status").asText().equals("TEXT") && longFile.path("patch").asText().contains("+x")
                    && !longFile.has("hunks"), "An over-budget split file must keep its unified text");
        }
    }

    void preparePathScope() throws Exception {
        Files.writeString(seed.resolve(LITERAL), "The literal path\n");
        Files.writeString(seed.resolve("earlier/l # ü.txt"), "A wildcard could match this path\n");
        Files.writeString(seed.resolve("earlier-other.txt"), "A prefix without a directory boundary\n");
        scopedHead = commit("Add a literal path and a competing wildcard match");
        Files.createDirectory(seed.resolve("copies"));
        var inside = seed.resolve("copies/source.txt");
        var outside = seed.resolve("outside-source.txt");
        Files.writeString(inside, "An inside copy source\n".repeat(10));
        Files.writeString(outside, "An outside copy source\n".repeat(10));
        copyBase = commit("Record distinct copy sources inside and outside a directory");
        Files.copy(inside, seed.resolve("copies/inside.txt"));
        Files.copy(outside, seed.resolve("copies/outside.txt"));
        Files.writeString(inside, "Change the original inside the scope\n", StandardOpenOption.APPEND);
        Files.writeString(outside, "Change the original outside the scope\n", StandardOpenOption.APPEND);
        copyHead = commit("Copy both original files while changing their sources");
        steps.updateComparisonBranch(copyHead);
    }

    void verifyPathScope() throws Exception {
        var first = scoped("direct", "earlier", 1, false);
        require(first.path("path").asText().equals("earlier"), "The comparison must bind its result to the requested literal path");
        var second = scoped("direct", "earlier", 2, false);
        var expected = git("--literal-pathspecs", "diff", "--name-only", "-z", target, scopedHead, "--", "earlier").split("\u0000");
        var paths = new ArrayList<String>();
        for (var page : List.of(first, second)) {
            for (var row : page.path("changes")) paths.add(row.path("path").asText());
            require(page.path("changedFilesTotal").asInt() == expected.length, "The changed-file total includes other paths");
        }
        require(paths.equals(List.of(expected)) && first.path("changes").size() == 32 && second.path("changes").size() == 2,
                "The literal directory must be restricted before changed-file paging");
        var patch = first.path("downloadPatch").asText();
        require(!patch.isEmpty() && patch.equals(second.path("downloadPatch").asText()),
                "All pages must provide the same complete scoped patch");
        Path index = seed.getParent().resolve("scoped-comparison-index");
        Path attachment = seed.getParent().resolve("scoped-comparison.diff");
        Files.writeString(attachment, patch);
        var env = Map.of("GIT_INDEX_FILE", index.toString(), "GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1");
        steps.runAt(List.of("git", "read-tree", target), env, seed);
        steps.runAt(List.of("git", "apply", "--cached", attachment.toString()), env, seed);
        String patched = steps.runAt(List.of("git", "diff", "--cached", "--name-only", "-z", target), env, seed);
        require(patched.equals(String.join("\u0000", expected) + "\u0000"), "The download edits paths beyond the requested scope");
        var expectedTree = git("rev-parse", scopedHead + ":earlier");
        var scopedTree = steps.runAt(List.of("git", "write-tree", "--prefix=earlier/"), env, seed).strip();
        require(scopedTree.equals(expectedTree), "Applying the patch must reconstruct exactly the selected directory");
        steps.runAt(List.of("git", "apply", "--cached", "--reverse", attachment.toString()), env, seed);
        require(steps.runAt(List.of("git", "write-tree"), env, seed).strip().equals(git("rev-parse", target + "^{tree}")),
                "Reversing the patch must restore the selected Git base tree");
        for (var method : List.of("direct", "merge-base")) {
            String effective = method.equals("direct") ? target : base;
            var rename = scoped(method, "files", 1, true);
            require(rename.path("diffBase").asText().equals(effective) && file(rename, RENAMED).path("oldPath").asText().equals(OLD),
                    "Rename detection must work when both paths lie in the selected directory");
            var literalRename = scoped(method, RENAMED, 1, true);
            require(git("--literal-pathspecs", "diff", "--name-status", "-M60%", effective, scopedHead, "--", RENAMED).startsWith("A\t")
                    && literalRename.path("changes").size() == 1 && file(literalRename, RENAMED).path("change").asText().equals("ADD"),
                    "Git limits the candidate paths before detecting a rename");
        }
        var literal = scoped("direct", LITERAL, 1, false);
        require(literal.path("changes").size() == 1 && file(literal, LITERAL).path("change").asText().equals("ADD"),
                "Pathspec punctuation is part of the filename");
        var missing = scoped("direct", "missing path", 1, false);
        require(missing.path("changedFilesTotal").asInt(-1) == 0 && missing.path("changes").isEmpty()
                && !missing.has("downloadPatch"), "An empty scope offered unrelated changes or a download");
        verifyScopedCopies();
    }

    private void verifyScopedCopies() throws Exception {
        String nativePairs = git("--literal-pathspecs", "diff", "--name-status", "-C60%", copyBase, copyHead, "--", "copies");
        require(nativePairs.lines().anyMatch(line -> line.equals("C100\tcopies/source.txt\tcopies/inside.txt"))
                && nativePairs.lines().anyMatch(line -> line.equals("A\tcopies/outside.txt")),
                "The fixture must expose an inside copy and an out-of-scope source in native Git");
        var result = steps.revisionJson("/compare?base=" + copyBase + "&head=" + copyHead + "&method=direct&copies=detect&path=copies");
        var copy = file(result, "copies/inside.txt");
        require(!result.path("copyDetectionLimited").asBoolean() && result.path("changes").size() == 3
                && copy.path("change").asText().equals("COPY") && copy.path("oldPath").asText().equals("copies/source.txt")
                && file(result, "copies/outside.txt").path("change").asText().equals("ADD"),
                "Copy detection crossed the literal directory or lost the native in-scope source");
    }

    void browsePathScope() throws Exception {
        steps.updateComparisonBranch(target);
        String address = origin + "/#/repositories/" + repository + "/compare/" + target + "/" + scopedHead + "/direct";
        browser.setViewport(390, 844, true);
        browser.navigate(address);
        browser.waitForExpression("!!document.querySelector('#compare-path')", "The compare form exposes a literal path field");
        browser.evaluate("document.querySelector('#compare-path').value = 'earlier'");
        browser.keyboardActivate("document.querySelector('#compare-submit')", "Compare under the selected directory");
        String first = address + "/path/earlier";
        String next = "document.querySelector('[data-comparison-file-page=next]')";
        browser.waitForExpression("location.href === '" + first + "' && !!" + next, "The submitted directory is recorded in the comparison location");
        browser.keyboardActivate(next, "Follow the second page of the scoped comparison");
        String second = address + "/files/2/path/earlier";
        browser.waitForExpression("location.href === '" + second + "' && !!document.querySelector('[data-comparison-file-page=previous]')",
                "The next file page keeps the path and the exact Git pair");
        browser.reload();
        browser.waitForText("Files 33–34 of 34");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('#compare-path').value === 'earlier' "
                + "&& document.documentElement.scrollWidth <= innerWidth")), "Reload lost the path field or overflowed the viewport");
        browser.back();
        browser.waitForExpression("location.href === '" + first + "' && !!" + next, "Back restores the first scoped page");
    }

    void denyPathScope() throws Exception {
        String query = compare("direct").replace(wide, scopedHead).replace("&filePage=2", "");
        steps.assertRevisionFailure(query + "&path=../files", 400);
        steps.assertRevisionFailure(query + "&path=files&path=earlier", 400);
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(query + "&path=earlier", 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comparison-files]')")),
                "The denied view retained the scoped file window");
    }

    private JsonNode scoped(String method, String path, int page, boolean copies) throws Exception {
        return steps.revisionJson(compare(method).replace(wide, scopedHead).replace("&filePage=2", "&filePage=" + page)
                + (copies ? "&copies=detect" : "") + "&path=" + URLEncoder.encode(path, StandardCharsets.UTF_8));
    }

    void browseNumberedComparison() throws Exception {
        steps.updateComparisonBranch(target);
        String shell = origin + "/#/repositories/" + repository;
        String comparison = shell + "/compare/" + target + "/" + wide + "/merge-base/files/2";
        String split = comparison + "/layout/split";
        String toggle = "document.querySelector('[data-commit-diff-layout=split]')";
        browser.setViewport(390, 844, true);
        browser.navigate(comparison);
        browser.waitForExpression(toggle + " && !document.querySelector('[data-split-path]')", "Compare starts in unified layout");
        browser.keyboardActivate(toggle, "Select split layout with the keyboard");
        browser.waitForExpression("location.href === '" + split + "' && document.activeElement === " + toggle,
                "Split layout keeps the exact comparison and keyboard focus");
        followLine("old", 16, shell + "/blob/" + base + "/files/old%20name.txt#L16", split);
        followLine("new", 17, shell + "/blob/" + wide + "/files/renamed%20%23%20%C3%BC.txt#L17", split);
        browser.reload();
        browser.waitForExpression(toggle + "?.getAttribute('aria-pressed') === 'true'", "Reload restores split layout");
        browser.waitForText("Split view line limit reached. Showing the unified diff.");
        String previous = "document.querySelector('[data-comparison-file-page=previous]')";
        browser.keyboardActivate(previous, "Open the previous changed-file page in split layout");
        String first = comparison.replace("/files/2", "") + "/layout/split";
        browser.waitForExpression("location.href === '" + first + "' && !!document.querySelector('[data-split-path]')",
                "File pagination retains the layout and pinned revisions");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The split comparison overflows the mobile viewport");
        browser.navigate(split.replace("/merge-base/", "/direct/"));
        browser.waitForText("Base");
        String renamedTable = "document.querySelector('[data-split-path=\"" + RENAMED + "\"]')";
        browser.waitForExpression(renamedTable + "?.querySelector('[data-old-line=\"17\"] a')?.href === '"
                + shell + "/blob/" + target + "/files/old%20name.txt#L17'", "The direct diff links the removed target-only line");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-split-path=\"" + REPLACED
                + "\"] [data-new-line] a')")), "A symbolic link was offered as a numbered source file");
        browser.keyboardActivate("document.querySelector('[data-commit-diff-layout=unified]')", "Return to unified layout");
        browser.waitForExpression("location.href === '" + comparison.replace("/merge-base/", "/direct/")
                + "' && document.querySelector('[data-commit-diff-layout=unified]')?.getAttribute('aria-pressed') === 'true'",
                "Unified removes only the layout from the direct comparison address");
    }

    void verifyContext() throws Exception {
        for (String method : List.of("direct", "merge-base")) {
            String effective = method.equals("direct") ? target : git("merge-base", target, wide);
            String query = compare(method) + "&copies=detect&whitespace=ignore-all";
            var regular = steps.revisionJson(query);
            var expanded = steps.revisionJson(query + "&context=10");
            require(expanded.path("context").asInt() == 10 && !regular.has("context")
                            && expanded.path("filePage").asInt() == 2 && expanded.path("diffBase").asText().equals(effective)
                            && expanded.path("copies").asText().equals("detect") && expanded.path("whitespace").asText().equals("ignore-all"),
                    "The hosted comparison must admit the ten-line context at the exact effective base and file window");
            require(expanded.path("changes").valueStream().map(row -> row.path("path").asText()).toList()
                            .equals(regular.path("changes").valueStream().map(row -> row.path("path").asText()).toList())
                            && expanded.path("commits").equals(regular.path("commits")),
                    "Display context must preserve the comparison file and commit windows");
            for (int lines : List.of(3, 10)) {
                var change = file(lines == 3 ? regular : expanded, RENAMED);
                String nativeDiff = git("diff", "--histogram", "-C60%", "-w", "-U" + lines, effective, wide, "--", OLD, RENAMED);
                String expected = nativeDiff.substring(nativeDiff.indexOf("@@ ")).replaceAll("(?m)^(@@ .*? @@) .*$", "$1");
                require(change.path("patch").asText().stripTrailing().equals(expected)
                                && change.path("hunks").get(0).path("lines").valueStream().anyMatch(line ->
                                    line.path("oldLine").asInt() == (lines == 3 ? 15 : 8) && line.path("newLine").asInt() == (lines == 3 ? 15 : 8)),
                        "The context hunk and line coordinates must agree with native Git for " + method);
            }
            var exactPatch = regular.path("downloadPatch");
            require(exactPatch.isString() && exactPatch.equals(expanded.path("downloadPatch")),
                    "Expanded context must keep the complete ordinary attachment");
            var patch = Files.writeString(seed.getParent().resolve("comparison-context-" + method + ".diff"), exactPatch.asText());
            steps.applyAndReverseComparisonPatch(patch, effective, wide, "context-" + method);
        }
        String scope = compare("direct").replace("&filePage=2", "") + "&path=files";
        var ordinary = steps.revisionJson(scope);
        var expanded = steps.revisionJson(scope + "&context=10");
        require(expanded.path("path").asText().equals("files") && ordinary.path("changes").size() == expanded.path("changes").size()
                        && ordinary.path("downloadPatch").isString() && ordinary.path("downloadPatch").equals(expanded.path("downloadPatch")),
                "A literal scope must retain the same full scoped download at either context");
    }

    void browseContext() throws Exception {
        String shell = origin + "/#/repositories/" + repository;
        String selection = shell + "/compare/" + target + "/" + wide + "/merge-base/copies/ignore-whitespace";
        String page = selection + "/files/2/layout/split";
        String expanded = selection + "/more-context/files/2/layout/split";
        var control = "document.querySelector('[data-comparison-context]')";
        browser.setViewport(390, 844, true);
        browser.navigate(page);
        browser.waitForText("Show more context");
        browser.keyboardActivate(control, "Expand the pinned comparison context");
        browser.waitForExpression("location.href === '" + expanded + "' && document.activeElement === " + control,
                "Keyboard focus stays on the comparison context control");
        steps.updateComparisonBranch(target);
        browser.reload();
        browser.waitForText("Show less context");
        followLine("old", 8, shell + "/blob/" + base + "/files/old%20name.txt#L8", expanded);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Expanded split context must fit the mobile comparison viewport");
        browser.keyboardActivate(control, "Restore the ordinary comparison context");
        browser.waitForExpression("location.href === '" + page + "' && document.body.textContent.includes('Show more context')",
                "The ordinary context restores the exact pair, display mode and file window");
    }

    void checkContextBudget() throws Exception {
        var directory = Files.createDirectory(seed.resolve("context-budget"));
        var baseline = new StringBuilder();
        for (int row = 1; row <= 24; row++) baseline.append("Line ").append(row).append(" content ".repeat(28)).append('\n');
        String beforeText = baseline.toString();
        String afterText = beforeText.replace("Line 12 ", "Edited 12 ");
        for (int index = 1; index <= 32; index++) Files.writeString(directory.resolve(index + ".txt"), beforeText);
        String before = commit("Record a comparison with a large expanded context");
        for (int index = 1; index <= 32; index++) Files.writeString(directory.resolve(index + ".txt"), afterText);
        String after = commit("Change one isolated line in each file");
        steps.updateComparisonBranch(after);
        String query = "/compare?base=" + before + "&head=" + after + "&method=direct";
        var ordinary = steps.revisionJson(query);
        var expanded = steps.revisionJson(query + "&context=10");
        require(ordinary.path("changes").valueStream().allMatch(row -> row.path("status").asText().equals("TEXT"))
                        && expanded.path("changes").valueStream().anyMatch(row -> row.path("status").asText().equals("TOO_LARGE"))
                        && expanded.path("context").asInt() == 10 && ordinary.path("downloadPatch").isString()
                        && ordinary.path("downloadPatch").equals(expanded.path("downloadPatch")),
                "An expanded display over its byte limit must retain the complete reversible attachment");
        var patch = Files.writeString(seed.getParent().resolve("comparison-context-budget.diff"), expanded.path("downloadPatch").asText());
        steps.applyAndReverseComparisonPatch(patch, before, after, "context-budget");
        for (String bad : List.of("", "3", "010", "11", "10&context=10")) {
            steps.assertRevisionFailure(query + "&context=" + bad, 400);
        }
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(compare("merge-base") + "&context=10", 403);
    }

    private void followLine(String side, int number, String destination, String comparison) throws Exception {
        String link = "document.querySelector('[data-split-path=\"" + RENAMED + "\"] [data-" + side + "-line=\""
                + number + "\"] a')";
        browser.waitForExpression(link + "?.href === '" + destination + "'", "The number links to the exact Git file and line");
        browser.keyboardActivate(link, "Open the recorded source line");
        browser.waitForExpression("location.href === '" + destination + "' && !!document.querySelector('[data-source-line=\""
                + number + "\"][aria-current=location]')", "The file viewer highlights the selected line");
        browser.back();
        browser.waitForExpression("location.href === '" + comparison + "' && !!" + link, "Back restores the split diff and file page");
    }

    private void verifySides(JsonNode window, String effective, String source) throws Exception {
        var renamed = file(window, RENAMED);
        require(renamed.path("change").asText().equals("RENAME") && renamed.path("oldPath").asText().equals(OLD),
                "The fixture must group a rename on the visible file page");
        version(renamed, "before", effective, OLD, "FILE", "file", "100644");
        version(renamed, "after", source, RENAMED, "FILE", "file", "100644");
        var replaced = file(window, REPLACED);
        version(replaced, "before", effective, REPLACED, "FILE", "file", "100644");
        version(replaced, "after", source, REPLACED, "SYMLINK", "symlink", "120000");
        var deleted = file(window, DELETED);
        version(deleted, "before", effective, DELETED, "FILE", "file", "100644");
        require(!deleted.has("after"), "A removed file advertised a source link");
        var added = file(window, ADDED);
        version(added, "after", source, ADDED, "FILE", "file", "100644");
        require(!added.has("before"), "An added file advertised a base link");
    }

    void browse() throws Exception {
        steps.updateComparisonBranch(target);
        var shell = origin + "/#/repositories/" + repository;
        var detail = shell + "/commits/" + merge + "/parents/" + target;
        browser.setViewport(390, 844, true);
        browser.navigate(detail);
        follow(RENAMED, "before", "/blob/" + target + "/", "Target parent text", detail);
        browser.keyboardActivate("document.querySelector('[data-diff-parent=\"" + base + "\"]')", "Select the other recorded Git parent");
        detail = shell + "/commits/" + merge + "/parents/" + base;
        follow(RENAMED, "before", "/blob/" + base + "/", "Original base text", detail);
        follow(REPLACED, "after", "/symlink/" + merge + "/", "renamed # ü.txt", detail);

        var comparison = shell + "/compare/" + target + "/" + wide + "/merge-base/files/2";
        browser.navigate(comparison);
        follow(RENAMED, "before", "/blob/" + base + "/", "Original base text", comparison);
        follow(RENAMED, "after", "/blob/" + wide + "/", "Source revision text", comparison);
        browser.reload();
        follow(REPLACED, "after", "/symlink/" + wide + "/", "renamed # ü.txt", comparison);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The file-version actions overflow the mobile comparison");
    }

    private void follow(String path, String side, String destination, String text, String diffAddress) throws Exception {
        String link = "document.querySelector('[data-diff-file-path=\"" + path + "\"] [data-diff-file-version=" + side + "]')";
        browser.waitForExpression("location.href === '" + diffAddress + "' && !!" + link, "The recorded entry is actionable in the exact diff");
        browser.keyboardActivate(link, "Open the recorded entry");
        browser.waitForExpression("location.hash.includes('" + destination + "')", "The entry kept its recorded commit");
        browser.waitForText(text);
        browser.back();
        browser.waitForExpression("location.href === '" + diffAddress + "' && !!" + link, "Back restored the original diff");
    }

    void deny() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        require(steps.get(oldLink).statusCode() == 403 && steps.get(api(detail(target))).statusCode() == 403
                && steps.get(api(compare("merge-base"))).statusCode() == 403, "Revoked READ disclosed a recorded entry or diff");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-diff-file-version]')")),
                "The denied view retained its file links");
    }

    private void version(JsonNode row, String side, String commit, String path, String kind, String endpoint, String mode) throws Exception {
        require(git("ls-tree", commit, "--", path).startsWith(mode + " "), "The advertised entry kind differs from the Git tree");
        var version = row.path(side);
        var self = version.path("_links").path("self");
        String encoded = URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20");
        require(version.path("path").asText().equals(path) && version.path("kind").asText().equals(kind)
                && self.path("href").asText().equals(origin + api("/" + endpoint + "?commitId=" + commit + "&path=" + encoded))
                && !self.path("templated").asBoolean(true), "The diff did not advertise an exact " + side + " file version");
    }

    private static JsonNode file(JsonNode diff, String path) {
        return diff.path("changes").valueStream().filter(row -> path.equals(row.path("path").asText())).findFirst().orElseThrow();
    }

    private String detail(String parent) { return "/commit?commitId=" + merge + "&parentId=" + parent; }
    private String compare(String method) { return "/compare?base=" + target + "&head=" + wide + "&method=" + method + "&filePage=2"; }
    private String api(String suffix) { return "/api/repositories/" + repository + suffix; }

    private String commit(String message) throws Exception {
        git("add", "--all");
        git("-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "-qm", message);
        return git("rev-parse", "HEAD");
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1"), seed).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
