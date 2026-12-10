package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CommitSearchAcceptanceJourney {
    private static final String REF = "refs/heads/searchable";
    private static final String FILTER = "&author=aDa&message=body%2Fneedle%20%2B&since=2025-01-02&until=2025-01-03";
    private static final String FIRST_PARENT = "&traversal=first-parent";
    private static final String FULL_PATH_HISTORY = "&pathHistory=full";
    private static final String ANCESTRY_PATH = "&ancestryPath=true";
    private static final String HISTORY_DIRECTORY = "docs/pkg[1] café";
    private static final String HISTORY_FILE = HISTORY_DIRECTORY + "/child.txt";
    private static final String CHANGED_TEXT = "-Dswitch[1]+ café";
    private static final String PATCH_PATTERN = "-Dswitch\\[1\\]\\+ café$";
    private static final String OBJECT_SUBMODULE = "modules/vendor";
    private static final String OBJECT_SUBMODULE_TARGET = "51".repeat(20);
    private static final String INVALID_PATTERN_MESSAGE = "The changed-lines pattern is not a valid Git regular expression.";
    private static final String NEXT = "document.querySelector('[data-search-next]')";
    private static final String FIRST_MATCH = "document.querySelector('[data-search-commit]')";
    private static final String RETRY = "document.querySelector('[data-commit-search-retry] button')";
    private static final String REFERENCE = "[data-commit-search-error-reference]";
    private static final String OBJECT_PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String FILTERS_RETAINED = """
            document.querySelector('#commit-search-author')?.value === 'aDa'
                && document.querySelector('#commit-search-message')?.value === 'body/needle +'
                && document.querySelector('#commit-search-since')?.value === '2025-01-02'
                && document.querySelector('#commit-search-until')?.value === '2025-01-03'
            """;
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path seed, hosted;
    private final Map<String, String> environment;
    private String tip, advanced, huge, cursor;
    private String feedPath;
    private String filteredLocation;
    private String firstParentCursor;
    private List<String> firstParentMatches;
    private String pathCursor;
    private List<String> pathMatches;
    private String fullPathBase, fullPathMissingAncestor, fullPathCursor;
    private List<String> fullPathMatches;
    private String changedTextCursor;
    private List<String> changedTextMatches;
    private String patchPatternCursor;
    private List<String> patchPatternMatches;
    private String searchedBlob, searchedTree, renamedBlobCommit, objectCursor;
    private List<String> objectMatches;
    private String mergesCursor;
    private List<String> mergeMatches;
    private List<String> nonMergeMatches;
    private String rangeBase, rangeFork, rangeCursor;
    private List<String> rangeMatches;
    private String ancestryCursor, ordinaryRangeCursor;
    private List<String> ancestryMatches;

    CommitSearchAcceptanceJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path seed, Path hosted, Map<String, String> environment) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.seed = seed;
        this.hosted = hosted;
        this.environment = environment;
    }

    private static ObjectId commit(ObjectInserter insert, ObjectId tree, int hour, String author, String message,
            ObjectId... parents) throws Exception {
        var at = Instant.parse("2025-01-01T00:00:00Z").plusSeconds(hour * 1800L);
        if (message.startsWith("Side contribution")) at = at.plusSeconds(5);
        var builder = new CommitBuilder();
        builder.setTreeId(tree);
        builder.setParentIds(parents);
        // Authored date deliberately differs from committed date.
        builder.setAuthor(new PersonIdent(author, "private@example.test", at.minusSeconds(86400), ZoneOffset.UTC));
        builder.setCommitter(new PersonIdent("Build operator", "private@example.test", at, ZoneOffset.UTC));
        builder.setMessage(message);
        return insert.insert(builder);
    }

    void seed() throws Exception {
        try (var local = new FileRepositoryBuilder().setGitDir(seed.resolve(".git").toFile()).build();
             var insert = local.newObjectInserter()) {
            var tree = insert.insert(new TreeFormatter());
            ObjectId current = commit(insert, tree, 0, "Ada", "Unique ancient record");
            ObjectId side = null;
            for (int i = 1; i <= 168; i++) {
                String author = i % 3 == 0 ? "Grace" : "Ada Developer";
                current = commit(insert, tree, i, author, "Change " + i + "\n\n" + (i % 2 == 0 ? "Body/Needle +" : "Other"), current);
                if (i == 70) side = commit(insert, tree, i, "Ada Developer", "Side contribution\n\nBody/Needle +", current);
            }
            var merge = commit(insert, tree, 169, "Integrator", "Merge side", current, side);
            tip = merge.name();
            advanced = commit(insert, tree, 170, "Ada Developer", "Later <head> & updates\n\nBody/Needle +", merge).name();
            huge = commit(insert, tree, 171, "Ada Developer", "x".repeat(70000), merge).name();
            insert.flush();
            setRef(local, REF, tip);
            setRef(local, "refs/heads/advanced-search", advanced);
            setRef(local, "refs/heads/oversize-search", huge);
        }
        try (var remote = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var git = new Git(remote)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/*:refs/heads/*")).call();
        }
    }

    void seedPathHistory() throws Exception {
        Path file = seed.resolve(HISTORY_FILE);
        Path sibling = seed.resolve("docs/pkg1 café/unrelated.txt");
        Files.createDirectories(file.getParent());
        Files.createDirectories(sibling.getParent());
        Files.writeString(file, "First captured version\n");
        Files.writeString(file.resolveSibling("retired.txt"), "Removed before the captured revision\n");
        commitPathHistory("Track literal directory");
        for (int index = 1; index <= 17; index++) {
            Files.writeString(file, "Version " + index + "\n");
            commitPathHistory("Update literal directory " + index);
        }
        git("checkout", "-b", "directory-side");
        Files.delete(file.resolveSibling("retired.txt"));
        commitPathHistory("Remove retired path on side");
        git("checkout", "main");
        Files.writeString(sibling, "Unrelated path that also matches a glob\n");
        commitPathHistory("Update unrelated directory");
        git("merge", "--no-ff", "directory-side", "-m", "Merge removal into the default branch");
        tip = git("rev-parse", "HEAD");
        publishPathHistory();
    }

    void seedCommitTypeHistory() throws Exception {
        git("switch", "main");
        Path file = seed.resolve(HISTORY_FILE);
        Files.createDirectories(file.getParent());
        for (int index = 1; index <= 18; index++) {
            String fork = git("rev-parse", "HEAD");
            String side = git("commit-tree", git("rev-parse", "HEAD^{tree}"), "-p", fork, "-m", "Side commit " + index);
            Files.writeString(file, "Non-merge content " + index + "\n");
            commitPathHistory("Record an ordinary change " + index);
            String parent = git("rev-parse", "HEAD");
            Files.writeString(file, "Merge content " + index + "\n");
            git("add", "--", HISTORY_FILE);
            String merge = git("commit-tree", git("write-tree"), "-p", parent, "-p", side, "-m", "Integrate a side commit " + index);
            git("reset", "--hard", merge);
        }
        tip = git("rev-parse", "HEAD");
        publishPathHistory();
    }

    void seedFullPathHistory() throws Exception {
        git("switch", "main");
        Path file = seed.resolve(HISTORY_FILE);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "Common file contents\n");
        commitPathHistory("Track the literal path");
        fullPathBase = git("rev-parse", "HEAD");
        git("switch", "-c", "side-path-history");
        for (int change = 1; change <= 21; change++) {
            Files.writeString(file, "Discarded side edit " + change + "\n");
            commitPathHistory("Side edit " + change);
            if (change == 6) fullPathMissingAncestor = git("rev-parse", "HEAD");
        }
        git("switch", "main");
        Files.writeString(file, "Contents retained on main\n");
        commitPathHistory("Select main's content");
        git("merge", "-s", "ours", "--no-ff", "side-path-history", "-m", "Keep main's tree");
        tip = git("rev-parse", "HEAD");
        git("--git-dir=" + hosted, "config", "fetch.unpackLimit", "200");
        publishPathHistory();
        fullPathMatches = nativePathHistory(HISTORY_DIRECTORY, "--full-history");
        var simplified = nativePathHistory(HISTORY_DIRECTORY);
        require(fullPathMatches.size() > 16 && fullPathMatches.contains(fullPathMissingAncestor)
                        && simplified.size() == 2 && !simplified.contains(fullPathMissingAncestor),
                "The fixture must expose side path changes pruned by native default history");
    }

    void verifyFullPathHistory() throws Exception {
        verifyFullPathPages(pathFilter(HISTORY_DIRECTORY), fullPathMatches);
        for (String path : List.of(HISTORY_DIRECTORY, HISTORY_FILE)) {
            verifyFullPathPages(pathFilter(path) + FIRST_PARENT, nativePathHistory(path, "--full-history", "--first-parent"));
            verifyFullPathPages(pathFilter(path) + "&commitType=no-merges", nativePathHistory(path, "--full-history", "--no-merges"));
            var expected = git("--literal-pathspecs", "log", "--format=%H", "--full-history", fullPathBase + ".." + tip, "--", path)
                    .lines().toList();
            verifyFullPathPages(pathFilter(path) + "&excludeCommit=" + fullPathBase, expected);
        }
        require(commitIds(read(pathFilter(HISTORY_DIRECTORY))).equals(nativePathHistory(HISTORY_DIRECTORY)),
                "Default Git path simplification changed");
    }

    private void verifyFullPathPages(String selection, List<String> expected) throws Exception {
        var results = new ArrayList<String>();
        String continuation = "";
        for (int page = 0; page < 4; page++) {
            var window = read(selection + FULL_PATH_HISTORY + continuation);
            require(tip.equals(window.path("commitId").asText()) && "full".equals(window.path("pathHistory").asText())
                            && window.path("commits").size() <= 16, "The search did not confirm its full path scope and page bounds");
            results.addAll(commitIds(window));
            if (window.path("status").asText().equals("COMPLETE")) {
                require(results.equals(expected) && !window.has("nextCursor"), "The ordered pages differ from native Git --full-history");
                return;
            }
            var next = window.path("nextCursor").asText();
            require(window.path("status").asText().equals("MORE") && !next.isBlank(), "Expected a bounded full-history continuation");
            if (selection.equals(pathFilter(HISTORY_DIRECTORY)) && page == 0) fullPathCursor = next;
            continuation = "&cursor=" + next;
        }
        throw new AssertionError("Full path history did not exhaust the fixture");
    }

    void browseFullPathHistory() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commit-search/" + tip);
        String mode = "document.querySelector('#commit-search-pathHistory')";
        String path = "document.querySelector('#commit-search-path')";
        browser.waitForExpression(mode + "?.disabled === true", "Full history requires a literal path");
        browser.evaluate(path + ".value = " + JSON.writeValueAsString(HISTORY_DIRECTORY) + "; "
                + path + ".dispatchEvent(new Event('input', { bubbles: true }))");
        browser.waitForExpression(mode + "?.disabled === false", "Typing the literal path enables the history mode");
        browser.evaluate(mode + ".focus()");
        browser.pressKey("End", "End", 35);
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply full Git path history");
        browser.waitForExpression("location.hash.includes('/pathHistory/full') && !!" + NEXT, "Load the first full path history window");
        browser.keyboardActivate(NEXT, "Continue full path history");
        String restored = FIRST_MATCH + "?.dataset.searchCommit === '" + fullPathMatches.get(16) + "' && "
                + mode + "?.value === 'full' && location.hash.endsWith('/cursor/" + fullPathCursor + "')";
        browser.waitForExpression(restored, "Load the second native full history page");
        filteredLocation = String.valueOf(browser.evaluate("location.href"));
        Files.writeString(seed.resolve(HISTORY_FILE), "Advance the live branch\n");
        commitPathHistory("Advance main after capturing full path history");
        publishPathHistory();
        browser.reload();
        browser.waitForExpression(restored, "The second page still uses the captured full path history");
        require(filteredLocation.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Full path history changed on reload or overflowed on mobile");
        browser.evaluate(path + ".value = ''; " + path + ".dispatchEvent(new Event('input', { bubbles: true }))");
        browser.waitForExpression(mode + "?.disabled === true && " + mode + "?.value === ''", "Clearing the literal path clears full history");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply ordinary unscoped history");
        browser.waitForExpression("location.hash.endsWith('/commit-search/" + tip + "') && !!" + FIRST_MATCH,
                "The new selection has no path history mode or continuation");
    }

    void verifyFullPathHistoryAdmission() throws Exception {
        String path = pathFilter(HISTORY_DIRECTORY);
        String cursor = "&cursor=" + fullPathCursor;
        for (String invalid : List.of(FULL_PATH_HISTORY, path + "&pathHistory=", path + "&pathHistory=simplified",
                path + FULL_PATH_HISTORY + FULL_PATH_HISTORY, path + cursor,
                pathFilter(HISTORY_FILE) + FULL_PATH_HISTORY + cursor)) {
            steps.assertRevisionFailure(query(tip, invalid), 400);
        }
        withoutObject(fullPathMissingAncestor, () -> {
            requireReportedMissing(fullPathMissingAncestor);
            requireObjectFailure(query(tip, path + FULL_PATH_HISTORY), fullPathMissingAncestor);
            require(commitIds(read(path)).equals(nativePathHistory(HISTORY_DIRECTORY)),
                    "The default path query visited history it should prune");
        });
        require(commitIds(read(path + FULL_PATH_HISTORY + cursor)).equals(fullPathMatches.subList(16, fullPathMatches.size())),
                "Restoring the side history did not restore the continuation");
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(query(tip, path + FULL_PATH_HISTORY + cursor), 403);
        browser.navigate(filteredLocation);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH)), "Revoked READ retained full path history");
    }

    void verifyCommitTypeSearch() throws Exception {
        for (String type : List.of("merges", "no-merges")) {
            for (boolean firstParent : List.of(false, true)) {
                for (String path : Arrays.asList(null, HISTORY_DIRECTORY)) {
                    var command = new ArrayList<>(List.of("--literal-pathspecs", "log", "--format=%H", "--" + type));
                    if (firstParent) command.add("--first-parent");
                    command.addAll(List.of(tip, "--"));
                    if (path != null) command.add(path);
                    var expected = git(command.toArray(String[]::new)).lines().toList();
                    require(expected.size() > 16, "Commit type fixture must have multiple native Git pages");
                    String selection = "&commitType=" + type + (firstParent ? FIRST_PARENT : "") + (path == null ? "" : pathFilter(path));
                    verifyCommitTypePages(selection, type, expected);
                    if (firstParent && path != null) {
                        if (type.equals("merges")) {
                            mergeMatches = expected;
                            mergesCursor = read(selection).path("nextCursor").asText();
                        } else nonMergeMatches = expected;
                    }
                }
            }
        }
    }

    private void verifyCommitTypePages(String selection, String type, List<String> expected) throws Exception {
        var observed = new ArrayList<String>();
        String continuation = "";
        for (int page = 0; page < 5; page++) {
            var result = read(selection + continuation);
            require(type.equals(result.path("commitType").asText()) && tip.equals(result.path("commitId").asText())
                            && result.path("commits").size() <= 16 && result.path("commits").valueStream()
                            .allMatch(row -> (row.path("parents").size() > 1) == type.equals("merges")),
                    "Commit type selection lost original parents, its pinned revision or its page bound");
            observed.addAll(commitIds(result));
            if (result.path("status").asText().equals("COMPLETE")) {
                require(observed.equals(expected) && !result.has("nextCursor"), "Commit type pages differ from native git log --" + type);
                return;
            }
            var next = result.path("nextCursor").asText();
            require(result.path("status").asText().equals("MORE") && !next.isBlank(), "Expected a commit type continuation");
            continuation = "&cursor=" + next;
        }
        throw new AssertionError("Commit type search did not exhaust the test history");
    }

    void browseCommitTypeSearch() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commit-search/" + tip);
        String type = "document.querySelector('#commit-search-commitType')";
        browser.waitForExpression("!!" + type, "the supported commit type filter");
        browser.evaluate(type + ".focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.evaluate("document.querySelector('#commit-search-path').value = " + JSON.writeValueAsString(HISTORY_DIRECTORY)
                + "; document.querySelector('#commit-search-traversal').value = 'first-parent'");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply the merge commit filter");
        browser.waitForExpression("location.hash.includes('/commitType/merges') && !!" + NEXT, "paged merge commits");
        browser.keyboardActivate(NEXT, "Open the next merge commit page");
        String restored = FIRST_MATCH + "?.dataset.searchCommit === '" + mergeMatches.get(16) + "' && " + type + "?.value === 'merges'"
                + " && location.hash.endsWith('/cursor/" + mergesCursor + "')";
        browser.waitForExpression(restored, "the second native merge commit page");
        filteredLocation = String.valueOf(browser.evaluate("location.href"));
        Files.writeString(seed.resolve(HISTORY_FILE), "A different live branch tip\n");
        commitPathHistory("Advance main after the captured type query");
        publishPathHistory();
        browser.reload();
        browser.waitForExpression(restored, "the restored merge continuation after branch movement");
        require(filteredLocation.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The merge selection changed on reload or overflowed on mobile");
        browser.evaluate(type + ".focus()");
        browser.pressKey("End", "End", 35);
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply the non-merge commit filter");
        browser.waitForExpression("location.hash.includes('/commitType/no-merges') && !location.hash.includes('/cursor/') && "
                        + FIRST_MATCH + "?.dataset.searchCommit === '" + nonMergeMatches.getFirst() + "'",
                "the non-merge filter starts with its first native page");
    }

    void verifyCommitTypeAccess() throws Exception {
        String scope = FIRST_PARENT + pathFilter(HISTORY_DIRECTORY);
        for (String invalid : List.of("&commitType=", "&commitType=all", "&commitType=merges&commitType=no-merges",
                "&cursor=" + mergesCursor, "&commitType=no-merges&cursor=" + mergesCursor)) {
            steps.assertRevisionFailure(query(tip, scope + invalid), 400);
        }
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(query(tip, scope + "&commitType=merges&cursor=" + mergesCursor), 403);
        browser.navigate(filteredLocation);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH)), "Revoked READ retained merge results");
    }

    void seedCommitRange() throws Exception {
        seedCommitTypeHistory();
        rangeFork = git("rev-parse", "HEAD~24");
        rangeBase = git("commit-tree", git("rev-parse", rangeFork + "^{tree}"), "-p", rangeFork, "-m", "Record a divergent baseline");
        git("update-ref", "refs/heads/range-base", rangeBase);
        publishRangeBase();
        require(rangeFork.equals(git("merge-base", rangeBase, tip)), "The baseline must diverge at the fixture fork");
    }

    void verifyCommitRange() throws Exception {
        for (String baseline : List.of(rangeBase, rangeFork, tip)) {
            for (boolean firstParent : List.of(false, true)) {
                for (boolean pathAndType : List.of(false, true)) {
                    var command = new ArrayList<>(List.of("--literal-pathspecs", "log", "--format=%H"));
                    if (firstParent) command.add("--first-parent");
                    if (pathAndType) command.add("--no-merges");
                    command.addAll(List.of(baseline + ".." + tip, "--"));
                    if (pathAndType) command.add(HISTORY_DIRECTORY);
                    var expected = git(command.toArray(String[]::new)).lines().toList();
                    String selection = "&excludeCommit=" + baseline + (firstParent ? FIRST_PARENT : "")
                            + (pathAndType ? pathFilter(HISTORY_DIRECTORY) + "&commitType=no-merges" : "");
                    var observed = new ArrayList<String>();
                    String continuation = "";
                    for (int page = 0; page < 8; page++) {
                        var result = read(selection + continuation);
                        require(baseline.equals(result.path("excludeCommit").asText())
                                        && tip.equals(result.path("commitId").asText()) && result.path("commits").size() <= 16,
                                "Range search did not echo its exact endpoints or keep its page bound");
                        observed.addAll(commitIds(result));
                        if (result.path("status").asText().equals("COMPLETE")) {
                            require(!result.has("nextCursor"), "A complete range must have no continuation");
                            break;
                        }
                        var next = result.path("nextCursor").asText();
                        require(result.path("status").asText().equals("MORE") && !next.isBlank() && page < 7,
                                "Expected the bounded range to continue before it exhausts");
                        if (baseline.equals(rangeBase) && firstParent && !pathAndType && page == 0) {
                            rangeMatches = expected;
                            rangeCursor = next;
                        }
                        continuation = "&cursor=" + next;
                    }
                    require(observed.equals(expected), "Search pages differ from native Git range " + command);
                }
            }
        }
        require(rangeMatches != null && rangeMatches.size() > 16, "The pinned browser fixture must have a continuation");
    }

    void browseCommitRange() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commit-search/" + tip);
        String field = "document.querySelector('#commit-search-excludeCommit')";
        browser.waitForExpression("!!" + field, "the advertised commit range field");
        browser.evaluate(field + ".value = '" + rangeBase + "'; document.querySelector('#commit-search-traversal').value = 'first-parent'");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply the pinned Git range");
        browser.waitForExpression("location.hash.includes('/excludeCommit/" + rangeBase + "') && !!" + NEXT, "the first page of the native range");
        browser.keyboardActivate(NEXT, "Open the next page of the Git range");
        String restored = FIRST_MATCH + "?.dataset.searchCommit === '" + rangeMatches.get(16) + "' && "
                + field + "?.value === '" + rangeBase + "' && location.hash.endsWith('/cursor/" + rangeCursor + "')";
        browser.waitForExpression(restored, "the second native range page");
        filteredLocation = String.valueOf(browser.evaluate("location.href"));
        Files.writeString(seed.resolve(HISTORY_FILE), "Advance the live included branch\n");
        commitPathHistory("Advance the included branch after capture");
        String nextBaseline = git("commit-tree", git("rev-parse", "HEAD^{tree}"), "-p", tip, "-p", rangeBase, "-m", "Advance the excluded branch");
        git("update-ref", "refs/heads/range-base", nextBaseline, rangeBase);
        publishPathHistory();
        publishRangeBase();
        browser.reload();
        browser.waitForExpression(restored, "the exact range after both branches advance");
        require(filteredLocation.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Range selection changed on reload or overflowed on mobile");
        browser.evaluate(field + ".value = '" + rangeFork + "'");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Change the excluded commit");
        browser.waitForExpression("location.hash.includes('/excludeCommit/" + rangeFork + "') && !location.hash.includes('/cursor/') && !!" + FIRST_MATCH,
                "the new range starts at its first page");
    }

    void verifyCommitRangeAccess() throws Exception {
        String selection = "&excludeCommit=" + rangeBase;
        String continuation = "&cursor=" + rangeCursor;
        String blob = git("rev-parse", tip + ":" + HISTORY_FILE);
        for (String invalid : List.of("&excludeCommit=", "&excludeCommit=main", "&excludeCommit=" + rangeBase.substring(0, 12),
                selection + "&excludeCommit=" + rangeFork, continuation, "&excludeCommit=" + rangeFork + continuation)) {
            steps.assertRevisionFailure(query(tip, FIRST_PARENT + invalid), 400);
        }
        steps.assertRevisionFailure(query(tip, "&excludeCommit=" + blob), 404);
        steps.assertRevisionFailure(query(tip, "&excludeCommit=" + "1f".repeat(20)), 404);
        steps.assertRevisionFailure(query(rangeFork, FIRST_PARENT + selection + continuation), 400);
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(query(tip, FIRST_PARENT + selection + continuation), 403);
        browser.navigate(filteredLocation);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH)), "Revoked READ retained the range results");
    }

    private void publishRangeBase() throws Exception {
        git("--git-dir=" + hosted, "fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/range-base:refs/heads/range-base");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void seedAncestryRange() throws Exception {
        seedCommitTypeHistory();
        rangeBase = git("rev-parse", "HEAD~23");
        rangeFork = git("rev-parse", "HEAD~22^2");
        git("update-ref", "refs/heads/range-base", rangeBase);
        publishRangeBase();
        ancestryMatches = git("log", "--format=%H", "--ancestry-path", rangeBase + ".." + tip).lines().toList();
        var regular = git("log", "--format=%H", rangeBase + ".." + tip).lines().toList();
        require(ancestryMatches.size() > 16 && regular.size() > ancestryMatches.size(),
                "Fixture must span multiple ancestry pages and omit some merged side commits");
    }

    void verifyAncestryRange() throws Exception {
        String range = "&excludeCommit=" + rangeBase;
        var template = steps.revisionJson("").path("_links").path("urn:magrathea-git:rel:commit-search").path("href").asText();
        require(template.endsWith("pathHistory,ancestryPath}"), "The pinned search does not advertise the Git ancestry path");
        ordinaryRangeCursor = read(range).path("nextCursor").asText();
        ancestryCursor = read(range + ANCESTRY_PATH).path("nextCursor").asText();
        require(!ancestryCursor.isBlank() && !ordinaryRangeCursor.isBlank() && !ancestryCursor.equals(ordinaryRangeCursor),
                "Ancestry and ordinary range need distinct continuations");
        checkAncestryPages(rangeBase, range, List.of());
        checkAncestryPages(rangeBase, range + FIRST_PARENT + "&commitType=no-merges",
                List.of("--first-parent", "--no-merges"));
        checkAncestryPages(rangeBase, range + FULL_PATH_HISTORY + pathFilter(HISTORY_DIRECTORY),
                List.of("--full-history"));
        checkAncestryPages(rangeFork, "&excludeCommit=" + rangeFork + "&commitType=merges", List.of("--merges"));
        checkAncestryPages(tip, "&excludeCommit=" + tip, List.of());
    }

    private void checkAncestryPages(String baseline, String filters, List<String> options) throws Exception {
        var command = new ArrayList<>(List.of("--literal-pathspecs", "log", "--format=%H", "--ancestry-path"));
        command.addAll(options);
        command.addAll(List.of(baseline + ".." + tip, "--"));
        if (options.contains("--full-history")) command.add(HISTORY_DIRECTORY);
        var expected = git(command.toArray(String[]::new)).lines().toList();
        var observed = new ArrayList<String>();
        String continuation = "";
        for (int page = 0; page < 8; page++) {
            var result = read(filters + ANCESTRY_PATH + continuation);
            require(result.path("ancestryPath").isBoolean() && result.path("ancestryPath").asBoolean()
                            && baseline.equals(result.path("excludeCommit").asText())
                            && tip.equals(result.path("commitId").asText()) && result.path("commits").size() <= 16,
                    "Ancestry search lost its selection, exact endpoints or page bound");
            observed.addAll(commitIds(result));
            if (result.path("status").asText().equals("COMPLETE")) {
                require(observed.equals(expected) && !result.has("nextCursor"), "Ancestry pages differ from " + command);
                return;
            }
            var next = result.path("nextCursor").asText();
            require(result.path("status").asText().equals("MORE") && !next.isBlank(), "Expected an ancestry continuation");
            continuation = "&cursor=" + next;
        }
        throw new AssertionError("Ancestry search did not exhaust the test history");
    }

    void browseAncestryRange() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commit-search/" + tip);
        String base = "document.querySelector('#commit-search-excludeCommit')";
        String ancestry = "document.querySelector('#commit-search-ancestryPath')";
        browser.waitForExpression(ancestry + "?.disabled === true", "ancestry is disabled until a base is entered");
        browser.evaluate(base + ".value = '" + rangeBase + "'; " + base + ".dispatchEvent(new Event('input')); " + base + ".focus()");
        browser.pressTab();
        browser.waitForExpression("document.activeElement === " + ancestry, "the ancestry option is next in tab order");
        browser.pressSpace();
        browser.waitForExpression(ancestry + ".checked", "Space selects descendants of the excluded commit");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply the ancestry path");
        browser.waitForExpression("location.hash.includes('/ancestryPath/true') && !!" + NEXT, "the first ancestry page");
        browser.keyboardActivate(NEXT, "Open the next ancestry page");
        String restored = FIRST_MATCH + "?.dataset.searchCommit === '" + ancestryMatches.get(16) + "' && "
                + base + "?.value === '" + rangeBase + "' && " + ancestry + "?.checked === true"
                + " && location.hash.endsWith('/cursor/" + ancestryCursor + "')";
        browser.waitForExpression(restored, "the native second ancestry page");
        filteredLocation = String.valueOf(browser.evaluate("location.href"));
        Files.writeString(seed.resolve(HISTORY_FILE), "Advance the live ancestry branch\n");
        commitPathHistory("Advance the branch after ancestry capture");
        String nextBaseline = git("commit-tree", git("rev-parse", "HEAD^{tree}"), "-p", rangeBase, "-m", "Advance the excluded branch");
        git("update-ref", "refs/heads/range-base", nextBaseline, rangeBase);
        publishPathHistory();
        publishRangeBase();
        browser.reload();
        browser.waitForExpression(restored, "the exact ancestry continuation after both refs move");
        require(filteredLocation.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The ancestry page changed on reload or overflowed on mobile");
        browser.evaluate(base + ".value = ''; " + base + ".dispatchEvent(new Event('input'))");
        browser.waitForExpression(ancestry + ".disabled && !" + ancestry + ".checked", "clearing the base clears ancestry");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply the open-ended history");
        browser.waitForExpression("!location.hash.includes('/ancestryPath/') && !location.hash.includes('/excludeCommit/')"
                + " && !location.hash.includes('/cursor/') && !!" + FIRST_MATCH, "the unfiltered first page");
    }

    void verifyAncestryRangeAccess() throws Exception {
        String range = "&excludeCommit=" + rangeBase;
        String ancestryPage = range + ANCESTRY_PATH + "&cursor=" + ancestryCursor;
        for (String invalid : List.of(ANCESTRY_PATH, range + "&ancestryPath=", range + "&ancestryPath=false",
                range + ANCESTRY_PATH + ANCESTRY_PATH, range + "&cursor=" + ancestryCursor,
                range + ANCESTRY_PATH + "&cursor=" + ordinaryRangeCursor)) {
            steps.assertRevisionFailure(query(tip, invalid), 400);
        }
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(query(tip, ancestryPage), 403);
        browser.navigate(filteredLocation);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH)), "Revoked READ retained ancestry results");
    }

    void seedChangedText() throws Exception {
        recordChangedText();
        publishPathHistory();
    }

    void seedObjectSearch() throws Exception {
        var directory = Files.createDirectories(seed.resolve(HISTORY_DIRECTORY));
        var data = new byte[] {0, 17, 1, (byte) 255, 0, 32};
        Files.write(directory.resolve("first.bin"), data);
        commitPathHistory("Add the exact binary object");
        searchedBlob = git("rev-parse", "HEAD:" + HISTORY_DIRECTORY + "/first.bin");
        searchedTree = git("rev-parse", "HEAD:" + HISTORY_DIRECTORY);
        git("mv", HISTORY_DIRECTORY + "/first.bin", HISTORY_DIRECTORY + "/retained.bin");
        commitPathHistory("Rename the file with identical blob contents");
        renamedBlobCommit = git("rev-parse", "HEAD");
        Path repeat = directory.resolve("repeated.bin");
        for (int change = 1; change <= 18; change++) {
            if (change % 2 == 1) Files.write(repeat, data);
            else Files.delete(repeat);
            commitPathHistory("Toggle an occurrence of the exact object " + change);
        }
        Path sibling = Files.createDirectories(seed.resolve("docs/pkg1 café")).resolve("extra.bin");
        Files.write(sibling, data);
        commitPathHistory("Add the object outside the literal scope");
        git("checkout", "-b", "find-object-side");
        Files.write(directory.resolve("side.bin"), data);
        commitPathHistory("Add the exact object on a side branch");
        git("checkout", "main");
        Files.writeString(seed.resolve("README.md"), "Unrelated work before the object merge\n");
        commitPathHistory("Change an unrelated file on main");
        git("merge", "--no-ff", "find-object-side", "-m", "Merge a new occurrence of the object");
        git("update-index", "--add", "--cacheinfo", "160000," + OBJECT_SUBMODULE_TARGET + "," + OBJECT_SUBMODULE);
        git("commit", "-m", "Record a submodule target absent from this repository");
        tip = git("rev-parse", "HEAD");
        publishPathHistory();
    }

    void checkObjectSearch() throws Exception {
        String scoped = changedObjectFilter(searchedBlob) + pathFilter(HISTORY_DIRECTORY);
        var first = read(scoped);
        objectMatches = nativeChangeSelection("--find-object=" + searchedBlob, HISTORY_DIRECTORY);
        require(objectMatches.size() > 16 && objectMatches.contains(renamedBlobCommit),
                "Native Git must find the unchanged binary blob after a rename and across pages");
        objectCursor = first.path("nextCursor").asText();
        require(first.path("changedObject").asText().equals(searchedBlob) && first.path("commitId").asText().equals(tip)
                        && first.path("path").asText().equals(HISTORY_DIRECTORY) && first.path("status").asText().equals("MORE")
                        && !objectCursor.isBlank() && commitIds(first).equals(objectMatches.subList(0, 16)),
                "The selected object window must match native Git");
        var second = read(scoped + "&cursor=" + objectCursor);
        require(second.path("status").asText().equals("COMPLETE") && !second.has("nextCursor")
                        && commitIds(second).equals(objectMatches.subList(16, objectMatches.size())), "The older object window must match native Git");
        verifyNativePrefix(scoped + FIRST_PARENT, nativeChangeSelection("--find-object=" + searchedBlob, HISTORY_DIRECTORY, "--first-parent"));
        verifyNativePrefix(changedObjectFilter(searchedBlob), nativeChangeSelection("--find-object=" + searchedBlob, null));
        verifyNativePrefix(changedObjectFilter(searchedTree), nativeChangeSelection("--find-object=" + searchedTree, null));
        require(!git("--git-dir=" + hosted, "cat-file", "--batch-all-objects", "--batch-check=%(objectname)")
                        .lines().anyMatch(OBJECT_SUBMODULE_TARGET::equals), "The submodule target must be absent from the hosted object database");
        var gitlink = read(changedObjectFilter(OBJECT_SUBMODULE_TARGET));
        require(gitlink.path("status").asText().equals("COMPLETE") && commitIds(gitlink).equals(List.of(tip))
                        && commitIds(gitlink).equals(nativeChangeSelection("--find-object=" + OBJECT_SUBMODULE_TARGET, null)),
                "The recorded gitlink match must work with an absent target commit");
        var unknown = read(changedObjectFilter("0".repeat(40)));
        require(unknown.path("status").asText().equals("COMPLETE") && commitIds(unknown).isEmpty(), "An unmatched object ID must return a complete empty result");
    }

    void restoreObjectSearch() throws Exception {
        String base = origin + "/#/repositories/" + repository;
        browser.setViewport(390, 844, true);
        browser.navigate(base + "/submodule/" + tip + "/" + OBJECT_SUBMODULE);
        browser.waitForText(OBJECT_SUBMODULE_TARGET);
        browser.keyboardActivate("document.querySelector('[data-submodule-object-history]')", "Find this submodule commit in history");
        browser.waitForExpression(FIRST_MATCH + "?.dataset.searchCommit === '" + tip + "'"
                        + " && document.querySelector('#commit-search-changedObject')?.value === '" + OBJECT_SUBMODULE_TARGET + "'",
                "The submodule action searches the captured superproject for its recorded target ID");
        browser.evaluate("document.querySelector('#commit-search-changedObject').value='" + searchedBlob + "';"
                + "document.querySelector('#commit-search-path').value=" + JSON.writeValueAsString(HISTORY_DIRECTORY));
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Search for the exact binary object");
        browser.waitForExpression(FIRST_MATCH + "?.dataset.searchCommit === '" + objectMatches.getFirst() + "'", "The first object window matches Git");
        browser.keyboardActivate(NEXT, "Open the older object window");
        String older = FIRST_MATCH + "?.dataset.searchCommit === '" + objectMatches.get(16) + "'";
        browser.waitForExpression(older, "The older object window matches Git");
        filteredLocation = (String) browser.evaluate("location.href");
        Files.writeString(seed.resolve("README.md"), "Later branch content\n");
        git("add", "--", "README.md");
        git("commit", "-m", "Advance beyond the selected object search");
        publishPathHistory();
        browser.reload();
        browser.waitForExpression(older + " && document.querySelector('#commit-search-changedObject')?.value === '" + searchedBlob + "'",
                "Reload must preserve the exact object ID and window after the branch moves");
        require(filteredLocation.equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The captured object search must fit the mobile viewport");
    }

    void rejectObjectSearchQueries() throws Exception {
        String valid = changedObjectFilter(searchedBlob);
        String selection = query(tip, pathFilter(HISTORY_DIRECTORY));
        for (String invalid : List.of("", "HEAD", searchedBlob.substring(0, 12), searchedBlob.toUpperCase(java.util.Locale.ROOT), searchedBlob + "^")) {
            steps.assertRevisionFailure(selection + changedObjectFilter(invalid), 400);
        }
        for (String extra : List.of(valid + valid, valid + patchPatternFilter(PATCH_PATTERN), valid + changedTextFilter(CHANGED_TEXT),
                changedObjectFilter(searchedTree) + "&cursor=" + objectCursor, "&cursor=" + objectCursor)) {
            steps.assertRevisionFailure(selection + extra, 400);
        }
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(selection + valid + "&cursor=" + objectCursor, 403);
        steps.assertRevisionFailure(query(tip, changedObjectFilter(OBJECT_SUBMODULE_TARGET)), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-search-commit], [data-search-next]')")),
                "A saved exact object search must conceal its results without current READ");
    }

    private static String changedObjectFilter(String id) {
        return "&changedObject=" + URLEncoder.encode(id, StandardCharsets.UTF_8);
    }

    void seedObjectFaults() throws Exception {
        recordChangedText();
        advanced = git("commit-tree", git("rev-parse", tip + "^{tree}"), "-p", tip, "-m", "Advance past the captured search");
        git("update-ref", "refs/heads/search-retry-head", advanced);
        git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-auto-maintenance",
                seed.toUri().toString(), "+refs/heads/main:refs/heads/main",
                "refs/heads/search-retry-head:refs/heads/search-retry-head");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private void recordChangedText() throws Exception {
        Path file = seed.resolve(HISTORY_FILE);
        Path sibling = seed.resolve("docs/pkg1 café/unrelated.txt");
        Files.createDirectories(file.getParent());
        Files.createDirectories(sibling.getParent());
        for (int index = 1; index <= 18; index++) {
            Files.writeString(file, "Version " + index + "\n" + (index % 2 == 0 ? "" : CHANGED_TEXT + "\n"));
            commitPathHistory("Toggle option " + index);
        }
        Files.writeString(file, "Same count with a changed line\n");
        commitPathHistory("Change a line without changing the count");
        Files.writeString(sibling, CHANGED_TEXT + "\n");
        commitPathHistory("Add the literal outside the selected path");
        git("checkout", "-b", "changed-text-side");
        Files.writeString(file, "Setting " + CHANGED_TEXT + "\n");
        commitPathHistory("Add the option on a side branch");
        git("checkout", "main");
        Files.writeString(seed.resolve("README.md"), "Main branch note\n");
        commitPathHistory("Mention in the message " + CHANGED_TEXT);
        git("merge", "--no-ff", "changed-text-side", "-m", "Merge changed text from the side");
        Files.writeString(file, "Same occurrence in a new line " + CHANGED_TEXT + "\n"
                + CHANGED_TEXT.toUpperCase(java.util.Locale.ROOT) + "\n");
        commitPathHistory("Reword the line and add uppercase text");
        Files.writeString(file.resolveSibling("settings.bin"), "\0" + CHANGED_TEXT + "\0");
        commitPathHistory("Add an occurrence to binary data");
        tip = git("rev-parse", "HEAD");
    }

    void checkRequiredParent() throws Exception {
        var expected = read(FIRST_PARENT);
        String parent = git("rev-parse", tip + "~2^2");
        withoutObject(parent, () -> {
            requireReportedMissing(parent);
            requireObjectFailure(query(tip, ""), parent);
            requireObjectFailure(query(tip, pathFilter(HISTORY_DIRECTORY)), parent);
            requireObjectFailure("/branch-feed?ref=refs%2Fheads%2Fmain", parent);
            require(expected.equals(read(FIRST_PARENT)), "An untraversed side parent changed the first-parent metadata page");
        });
    }

    void checkRequiredSearchTree() throws Exception {
        String oldest = nativeChangedText(CHANGED_TEXT, HISTORY_DIRECTORY).getLast();
        String tree = git("rev-parse", oldest + ":" + HISTORY_DIRECTORY);
        var expected = read("");
        withoutObject(tree, () -> {
            requireReportedMissing(tree);
            requireObjectFailure(query(tip, pathFilter(HISTORY_DIRECTORY)), tree);
            require(expected.equals(read("")), "Metadata depends on commit objects rather than trees");
        });
    }

    void recoverRequiredSearchBlob() throws Exception {
        checkChangedText();
        var filters = pathFilter(HISTORY_DIRECTORY) + changedTextFilter(CHANGED_TEXT);
        String pathSearch = pathFilter(HISTORY_DIRECTORY);
        var expectedPaths = read(pathSearch);
        String selected = "&cursor=" + changedTextCursor + filters;
        var expected = read(selected);
        String blob = git("rev-parse", changedTextMatches.getLast() + ":" + HISTORY_FILE);
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commit-search/" + tip);
        browser.waitForExpression("!!document.querySelector('#commit-search-changedText')", "Captured search filters are available");
        browser.evaluate("document.querySelector('#commit-search-changedText').value='" + CHANGED_TEXT + "';"
                + "document.querySelector('#commit-search-path').value='" + HISTORY_DIRECTORY + "'");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Submit the literal changed-text search");
        browser.waitForExpression("!!" + NEXT, "The literal search has a continuation");
        withoutObject(blob, () -> {
            requireReportedMissing(blob);
            requireNativePartialFailure(blob);
            requireObjectFailure(query(tip, selected), blob);
            require(expectedPaths.equals(read(pathSearch)), "An unavailable source blob changed path-only history");
            browser.keyboardActivate(NEXT, "Read the captured continuation during an object failure");
            browser.waitForText("Git could not read an object required for this revision.");
            require(Boolean.TRUE.equals(browser.evaluate("!!" + RETRY + " && !" + FIRST_MATCH + " && !" + NEXT)),
                    "The incomplete native selection left stale commits or omitted retry");
            git("--git-dir=" + hosted, "update-ref", "refs/heads/main", advanced, tip);
            OpeningReviewJourney.finishHostedFixture(hosted);
        });
        String request = endpoint(query(tip, selected));
        var retried = searchRecovery().recover(request, FIRST_MATCH);
        require(expected.equals(read(selected)) && commitIds(expected).equals(browser.evaluate(
                        "[...document.querySelectorAll('[data-search-commit]')].map(a=>a.dataset.searchCommit)"))
                && Boolean.TRUE.equals(browser.evaluate("document.querySelector('#commit-search-path').value==='" + HISTORY_DIRECTORY
                        + "' && document.querySelector('#commit-search-changedText').value==='" + CHANGED_TEXT + "'"))
                && retried.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "Retry changed the selected revision, path, text, cursor or result order");
    }

    void checkHistoryFaultAdmission() throws Exception {
        for (String filter : List.of("", pathFilter(HISTORY_DIRECTORY))) {
            steps.assertRevisionFailure(query("1".repeat(40), filter), 404);
            steps.assertRevisionFailure(query(git("rev-parse", tip + ":" + HISTORY_FILE), filter), 404);
        }
        git("--git-dir=" + hosted, "fsck", "--strict", "--no-dangling");
        steps.removeCurrentRepositoryReadGrant();
        String parent = git("rev-parse", tip + "~2^2");
        withoutObject(parent, () -> {
            for (String selection : List.of(query(tip, ""), query(tip, pathFilter(HISTORY_DIRECTORY)), "/branch-feed?ref=refs%2Fheads%2Fmain")) {
                var denied = steps.get(endpoint(selection));
                require(denied.statusCode() == 403 && !denied.body().contains(OBJECT_PROBLEM) && !denied.body().contains(parent),
                        "Current read denial disclosed the unavailable history object");
            }
        });
    }

    private String endpoint(String selection) { return "/api/repositories/" + repository + selection; }

    private void requireObjectFailure(String selection, String missing) throws Exception {
        var response = steps.get(endpoint(selection));
        require(response.statusCode() == 503, "Expected an unavailable history object but received HTTP " + response.statusCode());
        var problem = JSON.readTree(response.body());
        require(OBJECT_PROBLEM.equals(problem.path("type").asText()) && !problem.has("commits") && !problem.has("nextCursor")
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !response.body().contains(missing) && !response.body().contains(hosted.toString()),
                "The unavailable object produced an unsafe or partial response: " + problem.path("type").asText());
    }

    private void requireReportedMissing(String oid) throws Exception {
        var inventory = git("--git-dir=" + hosted, "rev-list", "--objects", "--missing=print", tip);
        require(inventory.lines().anyMatch(("?" + oid)::equals), "Native Git must confirm the unavailable history object");
    }

    private void requireNativePartialFailure(String oid) throws Exception {
        try {
            git("--git-dir=" + hosted, "--literal-pathspecs", "log", "--format=%H", "--no-patch",
                    "--no-ext-diff", "--no-textconv", "--max-count=145", "-S" + CHANGED_TEXT, tip, "--", HISTORY_DIRECTORY);
        } catch (AssertionError failure) {
            require(failure.getMessage().contains("unable to read " + oid) && failure.getMessage().contains(tip),
                    "Native Git must emit an earlier match and identify the missing blob");
            return;
        }
        throw new AssertionError("Git completed a changed-text query without its required blob");
    }

    private void withoutObject(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolveSibling("withheld-commit-search-object");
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

    private static String changedTextFilter(String value) {
        return "&changedText=" + URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private List<String> nativeChangedText(String literal, String path, String... options) throws Exception {
        return nativeChangeSelection("-S" + literal, path, options);
    }

    private List<String> nativeChangeSelection(String selector, String path, String... options) throws Exception {
        var command = new ArrayList<>(List.of("--literal-pathspecs", "log", "--format=%H", "--no-ext-diff", "--no-textconv", selector));
        command.addAll(List.of(options));
        command.addAll(List.of(tip, "--"));
        if (path != null) command.add(path);
        return git(command.toArray(String[]::new)).lines().toList();
    }

    void checkPatchPattern() throws Exception {
        String scoped = patchPatternFilter(PATCH_PATTERN) + pathFilter(HISTORY_DIRECTORY);
        var first = read(scoped);
        patchPatternMatches = nativeChangeSelection("-G" + PATCH_PATTERN, HISTORY_DIRECTORY);
        var literal = nativeChangedText(CHANGED_TEXT, HISTORY_DIRECTORY);
        String rewrite = git("rev-parse", tip + "^");
        require(patchPatternMatches.size() > 16 && patchPatternMatches.contains(rewrite) && !literal.contains(rewrite)
                        && !patchPatternMatches.contains(tip) && literal.contains(tip), "Native -G must distinguish a same-count rewrite and a binary change from -S");
        patchPatternCursor = first.path("nextCursor").asText();
        require(first.path("patchPattern").asText().equals(PATCH_PATTERN)
                        && first.path("path").asText().equals(HISTORY_DIRECTORY) && first.path("commitId").asText().equals(tip)
                        && first.path("status").asText().equals("MORE") && !patchPatternCursor.isBlank()
                        && commitIds(first).equals(patchPatternMatches.subList(0, 16)), "The selected pattern window must reproduce native Git rows");
        var second = read(scoped + "&cursor=" + patchPatternCursor);
        require(second.path("status").asText().equals("COMPLETE") && !second.has("nextCursor")
                        && commitIds(second).equals(patchPatternMatches.subList(16, patchPatternMatches.size())),
                "The continuation must finish the same pattern search in native order");
        verifyNativePrefix(scoped + FIRST_PARENT, nativeChangeSelection("-G" + PATCH_PATTERN, HISTORY_DIRECTORY, "--first-parent"));
        verifyNativePrefix(patchPatternFilter(PATCH_PATTERN), nativeChangeSelection("-G" + PATCH_PATTERN, null));
        verifyNativePrefix(scoped + "&message=Reword", nativeChangeSelection("-G" + PATCH_PATTERN, HISTORY_DIRECTORY, "--fixed-strings", "--grep=Reword"));
        verifyNativePrefix(patchPatternFilter(" ") + pathFilter(HISTORY_FILE), nativeChangeSelection("-G ", HISTORY_FILE));
    }

    private void verifyNativePrefix(String query, List<String> expected) throws Exception {
        require(commitIds(read(query)).equals(expected.subList(0, Math.min(16, expected.size()))), "Native change search must compose with the captured filters");
    }

    void restorePatchPattern() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commit-search/" + tip);
        browser.waitForExpression("!!document.querySelector('#commit-search-patchPattern')", "The Git pattern filter is advertised");
        submitPatchPattern("[");
        browser.waitForText(INVALID_PATTERN_MESSAGE);
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-search-commit], [data-search-next], [data-commit-search-retry]')")),
                "Malformed regex must show a field correction rather than stale results or a retry");
        submitPatchPattern(PATCH_PATTERN);
        browser.waitForExpression(FIRST_MATCH + "?.dataset.searchCommit === '" + patchPatternMatches.getFirst() + "'", "Native -G first page is visible");
        browser.keyboardActivate(NEXT, "Open the older matching changes");
        String older = FIRST_MATCH + "?.dataset.searchCommit === '" + patchPatternMatches.get(16) + "'";
        browser.waitForExpression(older, "The older page contains the captured Git result");
        filteredLocation = (String) browser.evaluate("location.href");
        Files.writeString(seed.resolve(HISTORY_FILE), "Replacement after the captured pattern search\n");
        commitPathHistory("Advance the branch past the pattern search");
        publishPathHistory();
        browser.reload();
        browser.waitForExpression(older + " && document.querySelector('#commit-search-patchPattern')?.value === " + JSON.writeValueAsString(PATCH_PATTERN),
                "Reload must preserve the exact pattern and older window after the branch moves");
        require(filteredLocation.equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The captured pattern and path must fit the mobile view");
    }

    private void submitPatchPattern(String pattern) throws Exception {
        browser.evaluate("document.querySelector('#commit-search-patchPattern').value=" + JSON.writeValueAsString(pattern)
                + ";document.querySelector('#commit-search-path').value=" + JSON.writeValueAsString(HISTORY_DIRECTORY));
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply the changed-lines pattern");
    }

    void rejectPatchPatternQueries() throws Exception {
        String valid = patchPatternFilter(PATCH_PATTERN);
        String scoped = pathFilter(HISTORY_DIRECTORY);
        String selection = query(tip, scoped);
        var malformed = steps.get("/api/repositories/" + repository + query(tip, pathFilter("missing-path") + patchPatternFilter("[")));
        var problem = JSON.readTree(malformed.body());
        require(malformed.statusCode() == 400 && problem.path("type").asText().equals("urn:magrathea-git:problem:invalid-change-pattern")
                        && problem.path("detail").asText().equals(INVALID_PATTERN_MESSAGE) && !problem.has("commits")
                        && !malformed.body().contains(hosted.toString()), "Native syntax validation must give a safe failure even for an absent path");
        for (String extra : List.of(valid + valid, valid + changedTextFilter(CHANGED_TEXT), patchPatternFilter(""),
                patchPatternFilter("x".repeat(129)), patchPatternFilter("line\nbreak"),
                patchPatternFilter("different") + "&cursor=" + patchPatternCursor,
                changedTextFilter(CHANGED_TEXT) + "&cursor=" + patchPatternCursor)) {
            steps.assertRevisionFailure(selection + extra, 400);
        }
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(selection + valid + "&cursor=" + patchPatternCursor, 403);
        steps.assertRevisionFailure(selection + patchPatternFilter("["), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-search-commit], [data-search-next]')")),
                "A saved pattern cannot expose commits after read permission is revoked");
    }

    private static String patchPatternFilter(String pattern) {
        return "&patchPattern=" + URLEncoder.encode(pattern, StandardCharsets.UTF_8).replace("+", "%20");
    }

    void checkChangedText() throws Exception {
        String changed = changedTextFilter(CHANGED_TEXT);
        String scoped = changed + pathFilter(HISTORY_DIRECTORY);
        changedTextMatches = nativeChangedText(CHANGED_TEXT, HISTORY_DIRECTORY);
        var firstParent = nativeChangedText(CHANGED_TEXT, HISTORY_DIRECTORY, "--first-parent");
        var unscoped = nativeChangedText(CHANGED_TEXT, null);
        require(changedTextMatches.size() == 20 && firstParent.size() == 20 && !firstParent.equals(changedTextMatches)
                        && unscoped.size() == 21 && changedTextMatches.getFirst().equals(tip),
                "The native fixture must distinguish literal paths, count changes, binary data and merge traversal");
        var first = read(scoped);
        changedTextCursor = first.path("nextCursor").asText();
        require(first.path("changedText").asText().equals(CHANGED_TEXT)
                        && first.path("path").asText().equals(HISTORY_DIRECTORY)
                        && !changedTextCursor.isEmpty() && first.path("status").asText().equals("MORE")
                        && commitIds(first).equals(changedTextMatches.subList(0, 16)),
                "The scoped changed-text window did not reproduce ordered Git results");
        var last = read(scoped + "&cursor=" + changedTextCursor);
        require(last.path("status").asText().equals("COMPLETE") && !last.has("nextCursor")
                        && commitIds(last).equals(changedTextMatches.subList(16, changedTextMatches.size())),
                "The scoped continuation lost ordered Git results");
        require(commitIds(read(scoped + FIRST_PARENT)).equals(firstParent.subList(0, 16))
                        && commitIds(read(changed)).equals(unscoped.subList(0, 16))
                        && commitIds(read(scoped + "&message=Toggle%20option%202")).equals(
                                nativeChangedText(CHANGED_TEXT, HISTORY_DIRECTORY, "--fixed-strings", "--grep=Toggle option 2")),
                "Changed text did not compose with traversal, path and message selection");
        var spaces = read(changedTextFilter(" ") + pathFilter(HISTORY_FILE));
        var expectedSpaces = nativeChangedText(" ", HISTORY_FILE);
        require(commitIds(spaces).equals(expectedSpaces.subList(0, Math.min(16, expectedSpaces.size()))),
                "The literal changed-text search did not preserve spaces");
    }

    void restoreChangedText() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commit-search/" + tip);
        browser.waitForExpression("!!document.querySelector('#commit-search-changedText')", "The changed-text filter is offered");
        browser.evaluate("document.querySelector('#commit-search-changedText').value='" + CHANGED_TEXT + "';"
                + "document.querySelector('#commit-search-path').value='" + HISTORY_DIRECTORY + "'");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply changed text and path");
        browser.waitForExpression(FIRST_MATCH + "?.dataset.searchCommit === '" + changedTextMatches.getFirst() + "'",
                "The changed-text first page matches Git");
        browser.keyboardActivate(NEXT, "Open the next changed-text window");
        String pinnedMatch = FIRST_MATCH + "?.dataset.searchCommit === '" + changedTextMatches.get(16) + "'";
        browser.waitForExpression(pinnedMatch, "The next changed-text page matches Git");
        filteredLocation = String.valueOf(browser.evaluate("location.href"));
        Files.writeString(seed.resolve(HISTORY_FILE), "Remove the occurrence after the selected checkout\n");
        commitPathHistory("Advance the default past the changed-text search");
        publishPathHistory();
        browser.reload();
        browser.waitForExpression(pinnedMatch + " && document.querySelector('#commit-search-changedText')?.value === '" + CHANGED_TEXT + "'",
                "The pinned changed-text filter and continuation are restored");
        require(filteredLocation.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Changed-text search lost the pinned address or overflows on mobile");
    }

    void rejectChangedTextQueries() throws Exception {
        var scoped = pathFilter(HISTORY_DIRECTORY);
        var changed = changedTextFilter(CHANGED_TEXT);
        String url = query(tip, scoped);
        for (String invalid : List.of("", "a".repeat(129), "line\nbreak", "null\0byte")) {
            steps.assertRevisionFailure(url + changedTextFilter(invalid), 400);
        }
        steps.assertRevisionFailure(url + changed + changed, 400);
        steps.assertRevisionFailure(url + changedTextFilter("different") + "&cursor=" + changedTextCursor, 400);
        steps.assertRevisionFailure(url + "&cursor=" + changedTextCursor, 400);
        steps.assertRevisionFailure(query(tip, changed) + "&cursor=" + changedTextCursor, 400);
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get("/api/repositories/" + repository + url + changed + "&cursor=" + changedTextCursor);
        require(denied.statusCode() == 403 && !denied.body().contains(changedTextMatches.get(16)), "A revoked changed-text page disclosed commits");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH)), "Denied changed-text history retained commits");
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, environment, seed).strip();
    }

    private void commitPathHistory(String message) throws Exception {
        git("add", "-A");
        git("commit", "-m", message);
    }

    private void publishPathHistory() throws Exception {
        git("--git-dir=" + hosted, "fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private static String pathFilter(String path) {
        return "&path=" + URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private List<String> nativePathHistory(String path, String... options) throws Exception {
        var command = new ArrayList<>(List.of("--literal-pathspecs", "log", "--format=%H"));
        command.addAll(List.of(options));
        command.addAll(List.of(tip, "--", path));
        return git(command.toArray(String[]::new)).lines().toList();
    }

    void checkNativePathHistory() throws Exception {
        pathMatches = nativePathHistory(HISTORY_DIRECTORY);
        var firstParent = nativePathHistory(HISTORY_DIRECTORY, "--first-parent");
        require(pathMatches.size() == 19 && firstParent.size() == 19 && !pathMatches.equals(firstParent),
                "Fixture must exercise native history simplification and continuation");
        String path = pathFilter(HISTORY_DIRECTORY);
        var page = read(path);
        pathCursor = page.path("nextCursor").asText();
        require(page.path("path").asText().equals(HISTORY_DIRECTORY) && page.path("status").asText().equals("MORE")
                        && !pathCursor.isEmpty() && commitIds(page).equals(pathMatches.subList(0, 16)),
                "The first literal path page must match native Git");
        var rest = read(path + "&cursor=" + pathCursor);
        require(rest.path("status").asText().equals("COMPLETE") && !rest.has("nextCursor")
                        && commitIds(rest).equals(pathMatches.subList(16, pathMatches.size())),
                "The continuation must contain the remaining native Git commits");
        var firstParentPage = read(path + FIRST_PARENT);
        require(commitIds(firstParentPage).equals(firstParent.subList(0, 16))
                        && firstParentPage.path("commits").get(0).path("parents").size() == 2
                        && commitIds(read(path + "&message=literal%20directory%2017"))
                                .equals(nativePathHistory(HISTORY_DIRECTORY, "--fixed-strings", "--grep=literal directory 17")),
                "The literal path did not compose with traversal or message filtering");
        String retired = HISTORY_DIRECTORY + "/retired.txt";
        require(commitIds(read(pathFilter(retired))).equals(nativePathHistory(retired)),
                "The literal path search lost a deleted file");
        var absent = read(pathFilter("docs/never-tracked.txt"));
        require(absent.path("status").asText().equals("COMPLETE") && absent.path("commits").isEmpty(),
                "An unmatched literal path must have a complete empty history");
    }

    private static List<String> commitIds(JsonNode page) {
        var commits = new ArrayList<String>();
        page.path("commits").forEach(row -> commits.add(row.path("objectId").asText()));
        return commits;
    }

    void restorePathHistory() throws Exception {
        String pinned = origin + "/#/repositories/" + repository;
        browser.setViewport(390, 844, true);
        browser.navigate(pinned + "/tree/" + tip + "/docs/pkg%5B1%5D%20caf%C3%A9");
        browser.waitForText("child.txt");
        browser.keyboardActivate("document.querySelector('[data-directory-history]')", "Directory History");
        browser.waitForExpression("document.querySelector('#commit-search-path')?.value === '" + HISTORY_DIRECTORY + "'",
                "Search retains the directory path");
        browser.keyboardActivate(NEXT, "Next commits from this directory");
        browser.waitForExpression(FIRST_MATCH + "?.getAttribute('data-search-commit') === '" + pathMatches.get(16) + "'",
                "The next page displays the native path commit");
        filteredLocation = String.valueOf(browser.evaluate("location.href"));
        Files.writeString(seed.resolve(HISTORY_FILE), "New branch tip\n");
        commitPathHistory("Move the default beyond the captured path history");
        publishPathHistory();
        browser.reload();
        browser.waitForExpression(FIRST_MATCH + "?.getAttribute('data-search-commit') === '" + pathMatches.get(16) + "'",
                "Reload restores the same native path commit");
        require(filteredLocation.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Path search lost the canonical address or clipped the mobile page");
        browser.keyboardActivate(FIRST_MATCH, "Open the matching commit");
        browser.waitForExpression("location.hash.endsWith('/commits/" + pathMatches.get(16) + "')",
                "Matching commits open their own exact Git object");
        browser.navigate(filteredLocation);
        browser.waitForExpression("!!document.querySelector('#commit-search-path')", "The path filter is available");
        String retired = HISTORY_DIRECTORY + "/retired.txt";
        browser.evaluate("document.querySelector('#commit-search-path').value = '" + retired + "'");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply the historical file path filter");
        browser.waitForExpression("!location.hash.includes('/cursor/') && " + FIRST_MATCH
                + "?.dataset.searchCommit === '" + nativePathHistory(retired).getFirst() + "'",
                "Submitting a historical path starts its own first page");
    }

    void rejectPathQueries() throws Exception {
        String query = query(tip, "");
        for (String path : List.of("", "/docs", "docs/../src", "docs//pkg", "docs/", "é".repeat(513))) {
            steps.assertRevisionFailure(query + pathFilter(path), 400);
        }
        steps.assertRevisionFailure(query + pathFilter(HISTORY_DIRECTORY) + pathFilter(HISTORY_FILE), 400);
        steps.assertRevisionFailure(query + pathFilter(HISTORY_FILE) + "&cursor=" + pathCursor, 400);
        steps.assertRevisionFailure(query + "&cursor=" + pathCursor, 400);
        steps.assertRevisionFailure(query + pathFilter(HISTORY_DIRECTORY) + FIRST_PARENT + "&cursor=" + pathCursor, 400);
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get("/api/repositories/" + repository + query + pathFilter(HISTORY_DIRECTORY) + "&cursor=" + pathCursor);
        require(denied.statusCode() == 403 && !denied.body().contains(pathMatches.get(16)) && !denied.body().contains(HISTORY_DIRECTORY),
                "A revoked path continuation disclosed history");
        browser.navigate(filteredLocation);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH)), "Denied path history retained commits");
    }

    private static void setRef(Repository repo, String ref, String commit) throws Exception {
        var update = repo.updateRef(ref);
        update.setNewObjectId(ObjectId.fromString(commit));
        var result = update.update();
        require(result == RefUpdate.Result.NEW || result == RefUpdate.Result.FAST_FORWARD, "Cannot publish fixture branch " + result);
    }

    private static String query(String at, String filters) { return "/commit-search?commitId=" + at + filters; }
    private JsonNode read(String filters) throws Exception { return steps.revisionJson(query(tip, filters)); }

    private List<String> nativeFilteredCommits(boolean firstParent) throws Exception {
        var command = new ArrayList<>(List.of("git","log","--format=%H","--fixed-strings","--regexp-ignore-case",
                "--author=ada","--grep=Body/Needle +","--since-as-filter=2025-01-02T00:00:00Z",
                "--until=2025-01-03T23:59:59Z"));
        if (firstParent) command.add("--first-parent");
        command.add(tip);
        return steps.runAt(command, environment, seed).strip().lines().toList();
    }

    void checkPages() throws Exception {
        require(steps.get("/api/repositories/" + repository).body().contains("urn:magrathea-git:rel:commit-search"),
                "Authorized repository does not advertise commit search");
        var expected = nativeFilteredCommits(false);
        require(expected.size() > 16, "Missing oracle continuation");
        var actual = new ArrayList<String>();
        String continuation = null;
        for (int page = 0; page < 20; page++) {
            var result = read(FILTER + (continuation == null ? "" : "&cursor=" + continuation));
            require(result.path("repositoryId").asText().equals(repository) && result.path("commitId").asText().equals(tip)
                    && result.path("author").asText().equals("aDa") && result.path("message").asText().equals("body/needle +")
                    && result.path("since").asText().equals("2025-01-02") && result.path("until").asText().equals("2025-01-03")
                    && result.path("commits").size() <= 16 && !result.toString().contains("private@example.test"), "Wrong commit query or disclosure");
            for (var row : result.path("commits")) {
                require(row.path("metadata").path("author").asText().startsWith("Ada"), "Incorrect author filter");
                actual.add(row.path("objectId").asText());
            }
            if (page == 0) {
                cursor = result.path("nextCursor").asText();
                require(!cursor.isBlank() && result.path("commits").size()==16, "First window not bounded");
                try (var remote = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) { setRef(remote, REF, advanced); }
            }
            if (result.path("status").asText().equals("COMPLETE")) {
                require(!result.has("nextCursor"), "Completed query has a continuation");
                break;
            }
            continuation = result.path("nextCursor").asText();
            require(!continuation.isBlank(), "Incomplete search has no cursor");
        }
        require(actual.equals(expected), "Ordered IDs differ from native Git or moved with the ref: " + actual.size() + "/" + expected.size());
    }

    void checkFirstParentPages() throws Exception {
        firstParentMatches = nativeFilteredCommits(true);
        require(firstParentMatches.size() > 16 && nativeFilteredCommits(false).size() == firstParentMatches.size() + 1,
                "The first-parent fixture needs a side match and a continuation");
        var response = steps.get("/api/repositories/" + repository + query(tip, FIRST_PARENT));
        require(response.statusCode() == 200, "The authorized history does not support first-parent traversal");
        require(steps.get("/api/repositories/" + repository).body().contains("since,until,traversal,cursor"),
                "The advertised history search does not admit first-parent traversal");
        var merge = read(FIRST_PARENT).path("commits").get(0);
        require(tip.equals(merge.path("objectId").asText()) && merge.path("parents").size() == 2,
                "First-parent traversal lost the merge commit or altered its true parents");
        var actual = new ArrayList<String>();
        String continuation = "";
        for (int page = 0; page < 20; page++) {
            var result = read(FILTER + FIRST_PARENT + continuation);
            require(result.path("commitId").asText().equals(tip)
                    && result.path("traversal").asText().equals("first-parent")
                    && result.path("commits").size() <= 16, "First-parent window lost its selection or bound");
            result.path("commits").forEach(commit -> actual.add(commit.path("objectId").asText()));
            if (result.path("status").asText().equals("COMPLETE")) {
                require(actual.equals(firstParentMatches) && !result.has("nextCursor"),
                        "First-parent pages differ from native git log --first-parent");
                return;
            }
            var next = result.path("nextCursor").asText();
            require(result.path("status").asText().equals("MORE") && !next.isBlank(), "First-parent window lacks a continuation");
            if (page == 0) {
                firstParentCursor = next;
                try (var remote = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
                    setRef(remote, REF, advanced);
                }
            }
            continuation = "&cursor=" + next;
        }
        throw new AssertionError("The first-parent fixture did not finish");
    }

    void checkTraversalCursors() throws Exception {
        var allParentsCursor = read(FILTER).path("nextCursor").asText();
        require(!allParentsCursor.isBlank() && !allParentsCursor.equals(firstParentCursor),
                "Distinct Git traversals advertise the same continuation");
        for (var invalid : List.of(FILTER + "&cursor=" + firstParentCursor,
                FILTER + FIRST_PARENT + "&cursor=" + allParentsCursor,
                FIRST_PARENT + FIRST_PARENT, "&traversal=unknown")) {
            steps.assertRevisionFailure(query(tip, invalid), 400);
        }
    }

    void restoreFirstParentSearch() throws Exception {
        browser.setViewport(390, 844, true);
        openFilteredSearch();
        browser.evaluate("document.querySelector('#commit-search-traversal').focus()");
        browser.pressKey("End", "End", 35);
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply first-parent traversal");
        browser.waitForExpression("location.hash.includes('/traversal/first-parent') && " + NEXT + " != null",
                "First-parent results are available");
        browser.keyboardActivate(NEXT, "Next first-parent commits");
        var firstOnSecondPage = firstParentMatches.get(16);
        var restored = FIRST_MATCH + "?.dataset.searchCommit === '" + firstOnSecondPage + "'"
                + " && document.querySelector('#commit-search-traversal')?.value === 'first-parent'"
                + " && location.hash.endsWith('/cursor/" + firstParentCursor + "')";
        browser.waitForExpression(restored, "The next first-parent window matches Git");
        browser.reload();
        browser.waitForExpression(restored + " && (" + FILTERS_RETAINED + ")", "The pinned first-parent continuation was restored");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The first-parent search overflows on mobile");
    }

    void checkFirstParentRevocation() throws Exception {
        var response = steps.get("/api/repositories/" + repository + query(tip, FILTER + FIRST_PARENT + "&cursor=" + firstParentCursor));
        require(response.statusCode() == 403 && !response.body().contains(firstParentMatches.get(16)),
                "Revoked access disclosed first-parent history");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH)), "Denied page retained first-parent commits");
    }

    void checkLimits() throws Exception {
        var sparse = read("&message=Unique");
        require(sparse.path("status").asText().equals("MORE") && sparse.path("commits").isEmpty(), "Sparse page claimed exhaustion");
        var last = read("&message=Unique&cursor=" + sparse.path("nextCursor").asText());
        require(last.path("status").asText().equals("COMPLETE") && last.path("commits").size() == 1, "Sparse traversal lost the root");
        var oversized = steps.revisionJson(query(huge, ""));
        require(oversized.path("status").asText().equals("LIMIT_REACHED") && !oversized.has("nextCursor"), "Hard work limit claimed completeness");
        checkVisitCeiling();
        require(read("&author=private%40example.test").path("commits").isEmpty(), "Email is searchable as an author name");
    }

    private void checkVisitCeiling() throws Exception {
        ObjectId head;
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
             var insert = repo.newObjectInserter()) {
            var tree = insert.insert(new TreeFormatter());
            head = commit(insert, tree, 0, "Builder", "Unvisited root match");
            for (int index = 1; index <= 2048; index++) head = commit(insert, tree, index, "Builder", "Ordinary commit", head);
            insert.flush();
        }
        String continuation = "";
        for (int window = 1; window <= 16; window++) {
            var page = steps.revisionJson(query(head.name(), "&message=Unvisited" + continuation));
            require(page.path("commits").isEmpty(), "A commit beyond the advertised work ceiling was visited");
            if (window < 16) {
                require(page.path("status").asText().equals("MORE"), "Traversal stopped before its bounded window");
                continuation = "&cursor=" + page.path("nextCursor").asText();
            } else {
                require(page.path("status").asText().equals("LIMIT_REACHED") && !page.has("nextCursor"),
                        "Incomplete traversal presented empty history as complete");
            }
        }
    }

    void checkBrowser() throws Exception {
        openFilteredSearch();
        browser.physicalClick(NEXT, "Next commits");
        browser.waitForExpression("location.hash.includes('/cursor/') && document.querySelector('[data-search-commit]') != null", "Second page");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('.repository-tabs [aria-current=page]')?.textContent.includes('Commits')")),
                "Commit search lost its active repository section");
        String first = String.valueOf(browser.evaluate("document.querySelector('[data-search-commit]').getAttribute('href')"));
        browser.reload();
        browser.waitForExpression("document.querySelector('[data-search-commit]')?.getAttribute('href') === '" + first + "'", "Pinned reload");
        browser.setViewport(390, 844, true);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Mobile search overflows");
        browser.evaluate("document.querySelector('#commit-search-title').scrollIntoView()");
        browser.screenshot(Path.of("/tmp/magrathea-commit-search-mobile.png"));
        browser.setViewport(1440, 900, false);
        browser.screenshot(Path.of("/tmp/magrathea-commit-search-desktop.png"));
        browser.physicalClick("document.querySelector('[data-search-commit]')", "Open matching commit");
        browser.waitForText("Commit " + first.substring(first.lastIndexOf('/') + 1));
        browser.evaluate("history.back()");
        browser.waitForExpression("document.querySelector('[data-search-commit]')?.getAttribute('href') === '" + first + "'", "Back restores result");
    }

    private void openFilteredSearch() {
        browser.navigate(origin + "/#/repositories/" + repository + "/revision/" + tip + "/commits");
        browser.waitForText("Search history");
        browser.physicalClick("document.querySelector('[data-commit-search]')", "Search history");
        browser.waitForExpression("document.querySelector('[name=message]') != null", "Commit filters");
        browser.evaluate("document.querySelector('[name=author]').value='aDa'; document.querySelector('[name=message]').value='body/needle +';"
                + "document.querySelector('[name=since]').value='2025-01-02'; document.querySelector('[name=until]').value='2025-01-03'");
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply commit filters");
        browser.waitForExpression("location.hash.includes('needle') && document.querySelector('[data-search-next]') != null", "Filtered continuation");
    }

    void retryWindow() throws Exception {
        openFilteredSearch();
        filteredLocation = (String) browser.evaluate("location.href");
        String nextCursor = read(FILTER).path("nextCursor").asText();
        require(!nextCursor.isBlank(), "The fixture lacks a filtered continuation");
        var expected = continuedMatches(nextCursor);
        try (var remote = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            setRef(remote, REF, advanced);
        }
        String failedRead = failContinuation();
        String location = (String) browser.evaluate("location.href");
        Object history = browser.evaluate("history.length");
        browser.evaluate("window.commitSearchDocument = true");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry commit search");
        browser.waitForExpression("!!" + FIRST_MATCH + " && document.activeElement===" + FIRST_MATCH,
                "The recovered window receives focus");
        require(failedRead.contains("cursor=" + nextCursor) && location.contains(tip) && location.equals(browser.evaluate("location.href"))
                        && history.equals(browser.evaluate("history.length"))
                        && Boolean.TRUE.equals(browser.evaluate("window.commitSearchDocument === true && (" + FILTERS_RETAINED + ")"))
                        && expected.equals(browser.evaluate("[...document.querySelectorAll('[data-search-commit]')].map(a=>a.dataset.searchCommit)"))
                        && browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 200
                        && failedRead.equals(response.pathAndQuery())), "Retry moved off the original filtered continuation");
    }

    void supersedeRetry() throws Exception {
        prepareDeniedRetry();
        browser.evaluate("""
                const searchFetch = window.fetch.bind(window);
                const delayedSearch = new Promise(resolve => { window.releaseCommitSearch = resolve; });
                window.fetch = async (...args) => {
                    const response = await searchFetch(...args);
                    const url = new URL(response.url);
                    if (response.ok && url.pathname.endsWith('/commit-search') && url.searchParams.has('cursor')) {
                        window.commitRetryPending = true;
                        await delayedSearch;
                        window.commitRetryReleased = true;
                    }
                    return response;
                };
                """);
        browser.keyboardActivate(RETRY, "Retry the pending filtered continuation");
        browser.waitForExpression("window.commitRetryPending===true", "An authorized continuation reply is pending");
        browser.evaluate("""
                document.querySelector('#commit-search-author').value='';
                document.querySelector('#commit-search-message').value='Merge side';
                document.querySelector('#commit-search-since').value='';
                document.querySelector('#commit-search-until').value='';
                """);
        browser.keyboardActivate("document.querySelector('[data-search-submit]')", "Apply new filters while retry is pending");
        String newest = FIRST_MATCH + "?.dataset.searchCommit==='" + tip + "'";
        browser.waitForExpression(newest, "The new query shows the matching merge commit");
        String location = (String) browser.evaluate("location.href");
        browser.evaluate("window.releaseCommitSearch()");
        browser.waitForExpression("window.commitRetryReleased===true", "The old reply is released");
        browser.evaluate("new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))");
        require(location.equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(browser.evaluate(newest
                        + " && document.querySelector('#commit-search-message').value==='Merge side' && !" + RETRY)),
                "Late continuation replaced the newer query result");
    }

    void prepareDeniedRetry() throws Exception {
        browser.navigate(filteredLocation);
        browser.waitForExpression("!!" + NEXT, "The first filtered window is available");
        failContinuation();
    }

    void checkDeniedRetry() {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry after permission revocation");
        browser.waitForText("You do not have read access to search this commit history.");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FIRST_MATCH + " && !" + NEXT + " && !" + RETRY
                        + " && (" + FILTERS_RETAINED + ")"))
                        && browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 403
                        && response.pathAndQuery().contains("/commit-search?") && response.pathAndQuery().contains("cursor=")),
                "The denied continuation retained commits or forgot its filters");
    }

    void recoverUnexpectedContinuation(Path catalog) throws Exception {
        browser.setViewport(1440, 900, false);
        var recovery = searchRecovery();
        String next = read(FILTER).path("nextCursor").asText();
        var expected = continuedMatches(next);
        String request = failUnexpectedContinuation(recovery, catalog, next);
        try (var remote = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            setRef(remote, REF, advanced);
            require(advanced.equals(remote.resolve(REF).name()), "The fixture branch must move before retry");
        }
        var reads = recovery.recover(request, FIRST_MATCH);
        require(Boolean.TRUE.equals(browser.evaluate(FILTERS_RETAINED))
                && expected.equals(browser.evaluate("[...document.querySelectorAll('[data-search-commit]')].map(a=>a.dataset.searchCommit)"))
                && reads.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "The commit retry must restore only the captured filtered continuation");
        recovery.requireClearedReference(REFERENCE);
    }

    void denyUnexpectedRetry(Path catalog) throws Exception {
        var recovery = searchRecovery();
        failUnexpectedContinuation(recovery, catalog, read(FILTER).path("nextCursor").asText());
        steps.removeCurrentRepositoryReadGrant();
        checkDeniedRetry();
        recovery.requireClearedReference(REFERENCE);
    }

    private RepositoryReadRecovery searchRecovery() {
        return new RepositoryReadRecovery(browser, hosted, ".commit-search", "/commit-search",
                "[data-search-commit], [data-search-next]", "[data-commit-search-retry]");
    }

    private String failUnexpectedContinuation(RepositoryReadRecovery recovery, Path catalog, String cursor) throws Exception {
        require(!cursor.isBlank(), "The fixture must have a filtered continuation");
        openFilteredSearch();
        String request = "/api/repositories/" + repository + query(tip, FILTER + "&cursor=" + cursor);
        recovery.failInternalRead((String) browser.evaluate(NEXT + ".href"),
                () -> browser.keyboardActivate(NEXT, "Open the captured filtered continuation"),
                request, catalog, REFERENCE, null);
        require(Boolean.TRUE.equals(browser.evaluate(FILTERS_RETAINED)), "The failure lost its submitted filters");
        return request;
    }

    private List<String> continuedMatches(String cursor) throws Exception {
        var expected = new ArrayList<String>();
        for (var match : read(FILTER + "&cursor=" + cursor).path("commits")) {
            expected.add(match.path("objectId").asText());
        }
        require(!expected.isEmpty(), "The fixture continuation lacks matching commits");
        return expected;
    }

    private String failContinuation() throws Exception {
        Path offline = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, offline);
        try {
            var checkpoint = browser.markObservations();
            browser.physicalClick(NEXT, "Open the filtered continuation while Git storage is offline");
            browser.waitForExpression("location.hash.includes('/cursor/') && !!document.querySelector('.commit-search [role=alert]')",
                    "The continued search reaches a terminal failure");
            var replies = browser.observationsSince(checkpoint).responses();
            var failure = replies.stream().filter(response -> response.status() == 503 && response.pathAndQuery().contains("/commit-search?"))
                    .findFirst().orElseThrow(() -> new AssertionError("The real commit search returned no storage denial: " + replies));
            require(Boolean.TRUE.equals(browser.evaluate("document.body.innerText.includes('Git storage is temporarily unavailable.')"
                            + " && !!" + RETRY + " && !" + FIRST_MATCH + " && !" + NEXT + " && (" + FILTERS_RETAINED + ")")),
                    "The outage did not explain the failed continuation, retain filters and offer an accessible retry");
            return failure.pathAndQuery();
        } finally {
            Files.move(offline, hosted);
        }
    }

    void checkFeed() throws Exception {
        require(steps.get("/api/repositories/" + repository).body().contains("urn:magrathea-git:rel:branch-feed"),
                "Repository does not advertise a branch feed");
        browser.navigate("about:blank");
        browser.navigateWithStartupScript(origin + "/#/repositories/" + repository + "/revision/" + tip + "/commits", """
                const release = new Promise(resolve => { window.releaseHistory = resolve; });
                const request = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await request(...args);
                    if (new URL(response.url).pathname.endsWith('/commits')) {
                        window.historyReadPending = true;
                        await release;
                    }
                    return response;
                };
                """);
        browser.waitForExpression("document.querySelector('[data-feed-branch] option[value=\"refs/heads/searchable\"]') != null", "Branch subscription choices");
        browser.waitForExpression("window.historyReadPending === true", "Real commit history response is pending");
        browser.evaluate("const field = document.querySelector('[data-feed-branch]'); field.value='refs/heads/searchable';"
                + "field.dispatchEvent(new Event('change',{bubbles:true}));");
        browser.evaluate("window.releaseHistory()");
        browser.waitForExpression("!!document.querySelector('[data-commit-search]')", "Commit history finished rendering");
        var url = URI.create(String.valueOf(browser.evaluate("document.querySelector('[data-feed-link]').href")));
        require(origin.getAuthority().equals(url.getAuthority()) && url.getPath().equals("/api/repositories/" + repository + "/branch-feed")
                && ("ref=" + REF).equals(url.getQuery()), "Feed lost its selected branch as commit history arrived");
        feedPath = url.getRawPath() + "?" + url.getRawQuery();
        var items = feedItems();
        require(items.size() == 16 && items.getFirst().equals(tip), "Wrong initial RSS window");
    }

    private List<String> feedItems() throws Exception {
        var response = steps.get(feedPath);
        require(response.statusCode() == 200 && response.headers().firstValue("Content-Type").orElse("").startsWith("application/rss+xml")
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store"), "Uncacheable RSS expected");
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        var xml = factory.newDocumentBuilder().parse(new org.xml.sax.InputSource(new java.io.StringReader(response.body())));
        require(xml.getDocumentElement().getAttribute("version").equals("2.0")
                && !response.body().contains("private@example.test"), "Unsafe or malformed RSS");
        var items = xml.getElementsByTagName("item");
        var ids = new ArrayList<String>();
        for (int i = 0; i < items.getLength(); i++) {
            var item = (org.w3c.dom.Element)items.item(i);
            String link = item.getElementsByTagName("link").item(0).getTextContent();
            String oid = link.substring(link.lastIndexOf('/') + 1);
            require(link.equals(origin + "/#/repositories/" + repository + "/commits/" + oid)
                    && oid.matches("[0-9a-f]{40}") && item.getElementsByTagName("guid").item(0).getTextContent().equals(link)
                    && !item.getElementsByTagName("title").item(0).getTextContent().isBlank(), "RSS item lost stable identity");
            java.time.ZonedDateTime.parse(item.getElementsByTagName("pubDate").item(0).getTextContent(), java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME);
            ids.add(oid);
        }
        return ids;
    }

    void checkFeedMovement() throws Exception {
        var before = feedItems();
        try (var remote = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) { setRef(remote, REF, advanced); }
        var after = feedItems();
        require(after.getFirst().equals(advanced) && after.subList(1,16).equals(before.subList(0,15)), "Feed is stale or changed stable identities");
        require(steps.get(feedPath).body().contains("Later &lt;head&gt; &amp; updates"), "Git titles were not escaped in RSS");
    }

    void checkFeedInputs() throws Exception {
        for (String ref : List.of("HEAD", "main", "refs/tags/v1", "refs/heads/../main", tip, "refs/heads/missing")) {
            steps.assertRevisionFailure("/branch-feed?ref=" + ref,404);
        }
        steps.assertRevisionFailure("/branch-feed?ref=" + REF + "&ref=" + REF,400);
        steps.assertRevisionFailure("/branch-feed?ref=" + REF + "&commitId=" + tip,400);
    }

    void checkRevokedFeed() throws Exception {
        var response = steps.get(feedPath);
        require(response.statusCode()==403 && !response.body().contains("<item>") && !response.body().contains(tip)
                && !response.body().contains(advanced), "Revoked feed retained items");
    }

    void checkInvalid(String blob) throws Exception {
        steps.assertRevisionFailure(query(blob, ""),404);
        for (String invalid : List.of("&author=a&author=b", "&regex=true", "&limit=8192", "&message=%00", "&message=" + "a".repeat(129),
                "&since=2025-01-02&until=2025-01-01", "&since=2025-02-30", "&cursor=bad",
                "&message=changed&cursor=" + cursor)) steps.assertRevisionFailure(query(tip, invalid),400);
        steps.assertRevisionFailure(query(advanced,FILTER + "&cursor=" + cursor),400);
    }

    void verifyForeign(String other) throws Exception {
        if (feedPath != null) {
            var foreign = steps.get("/api/repositories/" + other + "/branch-feed?ref=" + REF);
            require(foreign.statusCode()==404 && !foreign.body().contains("<item>"), "Feed crossed repository identity");
        }
        require(steps.get("/api/repositories/" + other + query(tip, "")).statusCode() == 404, "Foreign commit escaped repository");
    }

    void checkRevocation() throws Exception {
        steps.assertRevisionFailure(query(tip,FILTER + "&cursor=" + cursor),403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-search-commit]')")), "Revoked results remained visible");
    }

    private static void require(boolean condition, String reason) { if (!condition) throw new AssertionError(reason); }
}
