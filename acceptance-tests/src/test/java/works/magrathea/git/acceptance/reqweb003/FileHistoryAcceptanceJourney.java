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
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class FileHistoryAcceptanceJourney {
    private static final String OLD = "original design.txt";
    private static final String FILE = "docs/design + notes.txt";
    private static final String NEXT = "document.querySelector('[data-history-next]')";
    private static final String REFERENCE = "[data-file-inspection-error-reference]";
    private static final String PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String OBJECT_MESSAGE = "Git could not read an object required for this revision.";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String DATE_FILTER = "&since=2025-01-01&until=2025-01-20";
    private static final String FIRST_PARENT = "&traversal=first-parent";
    private static final String FIRST_PARENT_DATES = "&since=2025-01-01";
    private static final String BROWSER_PATH = "docs/design%20%2B%20notes.txt";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path seed;
    private final Path hosted;
    private final Map<String, String> env;
    private final RepositoryReadRecovery recovery;
    private String first, renamed, topic, tip, cursor;
    private String advanced;
    private String failedFileWindow;
    private List<String> expectedFileWindow;
    private String firstParentCursor, allParentsCursor, savedFirstParent;

    FileHistoryAcceptanceJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path seed, Path hosted, Map<String, String> env) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.seed = seed;
        this.hosted = hosted;
        this.env = env;
        this.recovery = new RepositoryReadRecovery(browser, hosted, ".file-history", "/file-history",
                "[data-history-entry], [data-history-file], [data-history-next]");
    }

    void seed() throws Exception {
        seed(false);
    }

    void seedObjectFaults() throws Exception {
        seed(true);
    }

    void seedFirstParent() throws Exception {
        git("checkout", "main");
        String source = java.util.stream.IntStream.rangeClosed(1, 30).mapToObj(i -> "Stable design record " + i + "\n")
                .collect(java.util.stream.Collectors.joining());
        Files.writeString(seed.resolve(OLD), source);
        first = commit(1, "Introduce the original design file");
        git("mv", OLD, FILE);
        Files.writeString(seed.resolve(FILE), source.replace("Stable design record 4", "Clarify the fourth design record"));
        renamed = commit(3, "Rename the original design file");
        for (int day = 4; day <= 22; day++) {
            Files.writeString(seed.resolve(FILE), "First-parent design revision " + day + "\n", java.nio.file.StandardOpenOption.APPEND);
            commit(day, "First-parent design revision " + day);
        }
        git("checkout", "-b", "file-history-side");
        Files.writeString(seed.resolve(FILE), "Design change contributed on the side branch\n", java.nio.file.StandardOpenOption.APPEND);
        topic = commit(23, "Edit the design on the side branch");
        git("checkout", "main");
        Files.writeString(seed.resolve("unrelated-first-parent.txt"), "Main branch changes an unrelated file\n");
        commit(24, "Change an unrelated file on main");
        git("merge", "--no-ff", "file-history-side", "-m", "Merge the contributed design change");
        tip = git("rev-parse", "HEAD");
        publishFirstParent();
    }

    private void publishFirstParent() throws Exception {
        git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-tags", "--no-auto-maintenance",
                seed.toUri().toString(), "refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void verifyFirstParent() throws Exception {
        var page = read(FIRST_PARENT_DATES + FIRST_PARENT);
        check(page.path("traversal").asText().equals("first-parent") && page.path("commitId").asText().equals(tip)
                        && page.path("path").asText().equals(FILE) && page.path("entries").size() == 16
                        && page.path("status").asText().equals("MORE"), "File history must return its captured first-parent window");
        firstParentCursor = page.path("nextCursor").asText();
        var older = read(FIRST_PARENT_DATES + FIRST_PARENT + "&cursor=" + q(firstParentCursor));
        check(older.path("cursor").asText().equals(firstParentCursor) && older.path("status").asText().equals("COMPLETE"),
                "The first-parent continuation must finish the same lineage");
        var actual = new ArrayList<>(historyIds(page));
        actual.addAll(historyIds(older));
        var nativeIds = git("--literal-pathspecs", "log", "--first-parent", "--follow", "-M60%", "--format=%H", tip, "--", FILE).lines().toList();
        check(actual.equals(nativeIds) && actual.getFirst().equals(tip) && !actual.contains(topic),
                "The merge and first-parent history must match native Git without side commits");
        check(page.path("entries").get(0).path("change").asText().equals("MERGE"), "The incoming merge must describe its file change");
        var rename = older.path("entries").valueStream().filter(row -> row.path("commit").path("objectId").asText().equals(renamed))
                .findFirst().orElseThrow();
        check(rename.path("previousPath").asText().equals(OLD)
                        && older.path("entries").get(older.path("entries").size() - 1).path("path").asText().equals(OLD),
                "The first-parent history must keep the historical path across the rename");
        for (var window : List.of(page, older)) {
            for (var row : window.path("entries")) {
                check(row.path("blobId").asText().equals(git("rev-parse", row.path("commit").path("objectId").asText() + ":" + row.path("path").asText())),
                        "File history returned a different historical blob than Git");
            }
        }
        var all = read(FIRST_PARENT_DATES);
        check(!all.has("traversal") && historyIds(all).contains(topic) && !historyIds(all).contains(tip), "The default history must still follow the explaining side parent");
        allParentsCursor = all.path("nextCursor").asText();
        check(!allParentsCursor.isBlank() && !allParentsCursor.equals(firstParentCursor), "Traversal must be part of continuation identity");
    }

    void verifyFirstParentWithMissingSide() throws Exception {
        var expected = historyIds(read(FIRST_PARENT_DATES + FIRST_PARENT));
        withoutObject(topic, () -> {
            check(historyIds(read(FIRST_PARENT_DATES + FIRST_PARENT)).equals(expected),
                    "A second-parent object outside the selected lineage must not change the first-parent page");
            assertObjectFailure(endpoint(query(tip, FILE) + FIRST_PARENT_DATES), topic);
        });
    }

    void recoverFirstParent() throws Exception {
        String base = origin + "/#/repositories/" + repository;
        browser.setViewport(390, 844, true);
        browser.navigate(base + "/blob/" + tip + "/" + BROWSER_PATH);
        browser.waitForText("Design change contributed on the side branch");
        browser.keyboardActivate("document.querySelector('[data-file-history]')", "Open file history");
        browser.waitForText("First parent");
        browser.keyboardActivate("document.querySelector('[data-file-history-traversal]')", "Select the first parent");
        browser.waitForExpression("location.hash.includes('/traversal/first-parent/path/') && !!" + NEXT, "The first-parent window is open");
        browser.evaluate("document.querySelector('#history-since').value='2025-01-01'");
        browser.keyboardActivate("document.querySelector('#history-filter')", "Apply the date filter to first-parent history");
        browser.waitForExpression("location.hash.includes('/since/2025-01-01/traversal/first-parent/path/') && !!" + NEXT,
                "The date filter preserves traversal and starts a fresh window");
        String failed = recovery.failNextWindow(NEXT);
        check(failed.contains("traversal=first-parent") && failed.contains("since=2025-01-01")
                        && failed.contains("cursor=" + firstParentCursor) && failed.contains(tip), "The failed continuation lost its capture");
        Files.writeString(seed.resolve(FILE), "File replacement on the advanced branch\n");
        advanced = commit(26, "Advance main beyond the captured first-parent history");
        publishFirstParent();
        recovery.recover(failed, "document.querySelector('[data-history-entry] a')");
        savedFirstParent = (String) browser.evaluate("location.href");
        browser.reload();
        browser.waitForText("Introduce the original design file");
        check(savedFirstParent.equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Reload must restore the exact mobile continuation after the branch advances");
        browser.keyboardActivate("document.querySelector('[data-history-file=\"" + first + "\"]')", "Open the file before the rename");
        browser.waitForExpression("location.hash.endsWith('/blob/" + first + "/original%20design.txt')"
                + " && !!document.querySelector('[data-line-text=\"1\"]')", "The link opens the historical path at the exact Git commit");
        browser.back();
        browser.waitForText("Introduce the original design file");
    }

    void restoreTraversalWindow() {
        browser.keyboardActivate("document.querySelector('[data-file-history-traversal]')", "Restore all parents");
        browser.waitForExpression("location.hash.includes('/since/2025-01-01/path/') && !location.hash.includes('/cursor/')"
                + " && !!document.querySelector('[data-history-entry=\"" + topic + "\"]')", "Changing traversal starts a fresh window at the same date and commit");
        browser.back();
        browser.waitForText("Introduce the original design file");
        check(savedFirstParent.equals(browser.evaluate("location.href")), "Back must restore the selected traversal and cursor");
    }

    void denyFirstParent() throws Exception {
        String selection = query(tip, FILE) + FIRST_PARENT_DATES;
        for (String invalid : List.of(selection + "&cursor=" + q(firstParentCursor), selection + FIRST_PARENT + "&cursor=" + q(allParentsCursor),
                selection + "&traversal=unknown", selection + FIRST_PARENT + FIRST_PARENT)) {
            steps.assertRevisionFailure(invalid, 400);
        }
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(selection + FIRST_PARENT + "&cursor=" + q(firstParentCursor), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-history-entry], [data-file-history-traversal]')")),
                "Revocation must conceal the captured first-parent results");
    }

    private static List<String> historyIds(JsonNode page) {
        return page.path("entries").valueStream().map(row -> row.path("commit").path("objectId").asText()).toList();
    }

    private void seed(boolean loose) throws Exception {
        git("checkout", "-b", "file-evolution");
        Path signingKey = seed.resolveSibling("file-history-signing-key");
        steps.runAt(List.of("ssh-keygen", "-q", "-t", "ed25519", "-N", "", "-f", signingKey.toString()), env, seed);
        Files.write(seed.resolve("archive.bin"), new byte[70_000]);
        String initial = "Original design evidence\n" + java.util.stream.IntStream.range(0, 30)
                .mapToObj(i -> "Reference line " + i + "\n").collect(java.util.stream.Collectors.joining());
        Files.writeString(seed.resolve(OLD), initial);
        first = commit(1, "Introduce original design");
        git("mv", OLD, FILE);
        Files.writeString(seed.resolve(FILE), initial.replace("Reference line 4\n", "Revised fourth line\n"));
        renamed = commit(2, "Rename and revise design");
        for (int day = 3; day <= 20; day++) {
            Files.writeString(seed.resolve(FILE), "Design revision " + day + "\n", java.nio.file.StandardOpenOption.APPEND);
            topic = commit(day, "Design revision " + day);
        }
        git("checkout", "main");
        Files.writeString(seed.resolve("other.txt"), "Unrelated work\n");
        commit(21, "Unrelated work on main");
        git("merge", "--no-ff", "file-evolution", "-m", "Merge file evolution");
        tip = git("rev-parse", "HEAD");
        if (loose) {
            advanced = git("commit-tree", git("rev-parse", tip + "^{tree}"), "-p", tip, "-m", "Later work on the original branch");
            git("update-ref", "refs/heads/history-retry-head", advanced);
            git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-auto-maintenance",
                    seed.toUri().toString(), "+refs/heads/main:refs/heads/main",
                    "refs/heads/history-retry-head:refs/heads/history-retry-head");
            OpeningReviewJourney.finishHostedFixture(hosted);
        } else {
            try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var remote = new Git(repo)) {
                remote.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/main:refs/heads/main")).call();
            }
        }
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, env, seed).strip();
    }

    private String commit(int day, String title) throws Exception {
        git("add", "-A");
        var dated = new HashMap<>(env);
        var when = "2025-01-%02dT12:00:00Z".formatted(day);
        dated.put("GIT_AUTHOR_DATE", when);
        dated.put("GIT_COMMITTER_DATE", when);
        var command = day == 2 ? List.of("git", "-c", "gpg.format=ssh", "-c", "user.signingkey=" + seed.resolveSibling("file-history-signing-key"),
                "commit", "-S", "-m", title) : List.of("git", "commit", "-m", title);
        steps.runAt(command, dated, seed);
        return git("rev-parse", "HEAD");
    }

    private static String q(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8); }
    private String query(String at, String path) { return "/file-history?commitId=" + at + "&path=" + q(path); }
    private JsonNode read(String suffix) throws Exception { return steps.revisionJson(query(tip, FILE) + suffix); }

    void checkHistory() throws Exception {
        var detail = steps.get("/api/repositories/" + repository);
        check(detail.body().contains("urn:magrathea-git:rel:file-history"), "Repository has no advertised file history");
        var page = read("");
        check(page.path("commitId").asText().equals(tip) && page.path("path").asText().equals(FILE)
                && page.path("entries").size() == 16 && page.path("status").asText().equals("MORE"), "Unpinned or unbounded history page");
        cursor = page.path("nextCursor").asText();
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            var move = repo.updateRef("refs/heads/main");
            move.setExpectedOldObjectId(ObjectId.fromString(tip));
            move.setNewObjectId(ObjectId.fromString(first));
            check(move.forceUpdate() == org.eclipse.jgit.lib.RefUpdate.Result.FORCED, "Could not move the ref between history pages");
        }
        var second = read("&cursor=" + q(cursor));
        check(!cursor.isEmpty() && second.path("status").asText().equals("COMPLETE") && !second.has("nextCursor"), "Invalid continuation");
        var commits = new ArrayList<String>();
        for (var result : List.of(page, second)) {
            for (var entry : result.path("entries")) {
                String id = entry.path("commit").path("objectId").asText();
                commits.add(id);
                check(entry.path("commit").path("metadata").path("title").asText().equals(git("show", "-s", "--format=%s", id)),
                        "Synthetic file history metadata");
                String path = entry.path("path").asText();
                check(git("rev-parse", id + ":" + path).equals(entry.path("blobId").asText()), "Row points at a different historical blob");
                if (id.equals(renamed)) check(entry.path("change").asText().equals("RENAME") && entry.path("previousPath").asText().equals(OLD),
                        "Edited rename lost its original path");
                if (id.equals(first)) check(path.equals(OLD), "Historical path used its newer spelling");
            }
        }
        var expected = git("log", "--follow", "--format=%H", topic, "--", FILE).lines().toList();
        check(commits.equals(expected) && commits.contains(renamed) && commits.contains(first)
                && !commits.contains(tip), "Merge history differs from native Git lineage");
    }

    void checkResolvedMerge() throws Exception {
        ObjectId merge;
        try (var local = Git.open(seed.toFile()); var inserter = local.getRepository().newObjectInserter()) {
            var root = pathCommit(inserter, 1);
            var left = pathCommit(inserter, 2, root);
            var right = root;
            for (int day = 3; day <= 7; day++) right = pathCommit(inserter, day, right);
            merge = pathCommit(inserter, 9, left, right);
            inserter.flush();
        }
        git("update-ref", "refs/heads/resolved-file", merge.name());
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var remote = new Git(repo)) {
            remote.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/resolved-file:refs/heads/resolved-file")).call();
        }
        var result = steps.revisionJson(query(merge.name(), "lineage.txt"));
        var ids = new ArrayList<String>();
        result.path("entries").forEach(row -> ids.add(row.path("commit").path("objectId").asText()));
        var expected = git("log", "--format=%H", merge.name(), "--", "lineage.txt").lines().toList();
        check(ids.equals(expected) && ids.size() == 8 && result.path("entries").get(0).path("change").asText().equals("MERGE"),
                "Resolved file history order or membership disagrees with native Git");
    }

    private static ObjectId pathCommit(org.eclipse.jgit.lib.ObjectInserter inserter, int day, ObjectId... parents) throws Exception {
        var tree = new org.eclipse.jgit.lib.TreeFormatter();
        tree.append("lineage.txt", org.eclipse.jgit.lib.FileMode.REGULAR_FILE,
                inserter.insert(org.eclipse.jgit.lib.Constants.OBJ_BLOB, ("revision " + day).getBytes(StandardCharsets.UTF_8)));
        var time = java.time.Instant.parse("2025-02-%02dT12:00:00Z".formatted(day));
        var author = new PersonIdent("Merge author", "merge@example.test", time, java.time.ZoneOffset.UTC);
        var builder = new CommitBuilder();
        builder.setAuthor(author);
        builder.setCommitter(author);
        builder.setTreeId(inserter.insert(tree));
        builder.setParentIds(parents);
        builder.setMessage("Lineage revision " + day);
        return inserter.insert(builder);
    }

    void checkFilters() throws Exception {
        var days = read("&since=2025-01-02&until=2025-01-02");
        check(days.path("entries").size() == 1 && days.path("entries").get(0).path("commit").path("objectId").asText().equals(renamed),
                "UTC date filter did not include both day boundaries");
        steps.assertRevisionFailure(query(tip, FILE) + "&cursor=" + q(cursor) + "&since=2025-01-01", 400);
        steps.assertRevisionFailure(query(topic, FILE) + "&cursor=" + q(cursor), 400);
        steps.assertRevisionFailure(query(tip, "README.md") + "&cursor=" + q(cursor), 400);
        steps.assertRevisionFailure(query(tip, FILE) + "&since=2025-02-30", 400);
        steps.assertRevisionFailure(query(tip, FILE) + "&since=2025-01-10&until=2025-01-02", 400);
    }

    void browserJourney() throws Exception {
        String blob = origin + "/#/repositories/" + repository + "/blob/" + tip + "/docs/design%20%2B%20notes.txt";
        browser.navigate(blob);
        browser.waitForText("Design revision 20");
        browser.physicalClick("document.querySelector('[data-file-history]')", "File history");
        browser.waitForText("Design revision 19");
        browser.physicalClick("document.querySelector('[data-history-next]')", "Older changes");
        browser.waitForText("Introduce original design");
        String saved = String.valueOf(browser.evaluate("location.hash"));
        browser.reload();
        browser.waitForText("Rename and revise design");
        browser.physicalClick("document.querySelector('[data-history-file=\"" + first + "\"]')", "Open historical file");
        browser.waitForText("Original design evidence");
        check(String.valueOf(browser.evaluate("document.querySelector('.file-blob-heading').textContent")).equals(OLD), "Historical blob lost its old path");
        browser.evaluate("history.back()");
        browser.waitForText("Introduce original design");
        check(saved.equals(String.valueOf(browser.evaluate("location.hash"))), "Back did not restore the exact page");
        browser.evaluate("document.querySelector('#history-since').value='2025-01-02';document.querySelector('#history-until').value='2025-01-02'");
        browser.physicalClick("document.querySelector('#history-filter')", "Filter history");
        browser.waitForText("Rename and revise design");
        browser.waitForExpression("document.querySelectorAll('[data-history-entry]').length===1", "Filtered history");
        browser.reload();
        browser.waitForText("Rename and revise design");
        check(!String.valueOf(browser.evaluate("document.querySelector('.file-history').textContent")).contains("Introduce original design"), "Reload dropped the date filter");
        browser.setViewport(390, 844, true);
        check(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Mobile history overflows");
        browser.screenshot(Path.of("/tmp/magrathea-file-history-mobile.png"));
        browser.setViewport(1440, 900, false);
        browser.screenshot(Path.of("/tmp/magrathea-file-history-desktop.png"));
    }

    void checkSignatureAndLargeFile() throws Exception {
        Path signers = seed.resolveSibling("history-allowed-signers");
        Files.writeString(signers, "fixture " + Files.readString(seed.resolveSibling("file-history-signing-key.pub")));
        git("-c", "gpg.ssh.allowedSignersFile=" + signers, "verify-commit", renamed);
        var signed = read("&since=2025-01-02&until=2025-01-02").path("entries").get(0);
        check(signed.path("signaturePresent").asBoolean() && !signed.has("verified"), "File history omitted or misclassified the embedded Git signature");
        browser.waitForText("Signature present");
        check(!String.valueOf(browser.evaluate("document.querySelector('.file-history').textContent")).contains("Verified"),
                "The browser claimed a signature trust decision");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-current-ref')")),
                "Pinned file history displayed an unrelated ref status");
        String filtered = String.valueOf(browser.evaluate("location.hash"));
        browser.navigate(origin + "/#/repositories/" + repository + "/blob/" + tip + "/archive.bin");
        browser.waitForText("File exceeds preview limit");
        browser.physicalClick("document.querySelector('[data-file-history]')", "History of an oversized file");
        browser.waitForText("Introduce original design");
        check(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-history-entry]').length===1")),
                "Large file history depended on loading its bytes");
        browser.navigate(origin + "/" + filtered);
        browser.waitForText("Rename and revise design");
    }

    void retryWindow() throws Exception {
        String nextCursor = datedCursor();
        var expected = datedEntries(nextCursor);
        String failed = failDatedWindow();
        check(failed.contains("cursor=" + nextCursor) && failed.contains("since=2025-01-01")
                && failed.contains("until=2025-01-20"), "The failed request lost its dates or cursor");
        recoverDatedEntries(failed, expected);
    }

    void retryUnexpectedWindow(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        String nextCursor = datedCursor();
        var expected = datedEntries(nextCursor);
        recoverDatedEntries(failUnexpectedDatedWindow(catalog, nextCursor), expected);
        recovery.requireClearedReference(REFERENCE);
    }

    void denyUnexpectedRetry(Path catalog) throws Exception {
        failUnexpectedDatedWindow(catalog, datedCursor());
        steps.removeCurrentRepositoryReadGrant();
        checkDeniedRetry();
        recovery.requireClearedReference(REFERENCE);
    }

    private String datedCursor() throws Exception {
        String next = read(DATE_FILTER).path("nextCursor").asText();
        check(!next.isBlank(), "Dated history has no continuation");
        return next;
    }

    private List<String> datedEntries(String cursor) throws Exception {
        var expected = new ArrayList<String>();
        for (var entry : read(DATE_FILTER + "&cursor=" + q(cursor)).path("entries")) {
            expected.add(entry.path("commit").path("objectId").asText());
        }
        check(!expected.isEmpty(), "Dated continuation lacks real Git changes");
        return expected;
    }

    private void recoverDatedEntries(String request, List<String> expected) {
        var reads = recovery.recover(request, "document.querySelector('[data-history-entry] a')");
        check(reads.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "History retry read a resource other than the selected continuation");
        check(expected.equals(browser.evaluate("[...document.querySelectorAll('[data-history-entry]')].map(row=>row.dataset.historyEntry)")),
                "Recovered history renders a different Git window");
        checkDatesRetained();
    }

    String failDatedWindow() throws Exception {
        openDatedHistory();
        String failed = recovery.failNextWindow(NEXT);
        checkDatesRetained();
        return failed;
    }

    private String failUnexpectedDatedWindow(Path catalog, String cursor) throws Exception {
        openDatedHistory();
        String request = "/api/repositories/" + repository + query(tip, FILE).replace("+", "%20") + DATE_FILTER + "&cursor=" + q(cursor);
        recovery.failInternalRead((String) browser.evaluate(NEXT + ".href"),
                () -> browser.keyboardActivate(NEXT, "Open the older change at the selected date bounds"),
                request, catalog, REFERENCE, null);
        checkDatesRetained();
        return request;
    }

    private void openDatedHistory() {
        browser.navigate(origin + "/#/repositories/" + repository + "/file-history/" + tip
                + "/since/2025-01-01/until/2025-01-20/path/docs/design%20%2B%20notes.txt");
        browser.waitForExpression("!!" + NEXT, "Dated Git history has older changes");
    }

    void failDatedObjectWindow() throws Exception {
        browser.setViewport(390, 844, true);
        var nextCursor = datedCursor();
        expectedFileWindow = datedEntries(nextCursor);
        check(expectedFileWindow.equals(git("log", "--follow", "--skip=16", "--format=%H", topic, "--", FILE).lines().toList()),
                "The initial continuation does not agree with native Git");
        openDatedHistory();
        withoutObject(first, () -> {
            checkReportedMissing(first);
            failedFileWindow = endpoint(query(tip, FILE).replace("+", "%20") + DATE_FILTER + "&cursor=" + q(nextCursor));
            assertObjectFailure(failedFileWindow, first);
            check(steps.get(endpoint(query(tip, FILE) + DATE_FILTER)).statusCode() == 200,
                    "A missing ancestor outside the admitted first page disabled it");
            browser.keyboardActivate(NEXT, "Open the dated continuation with an unavailable parent");
            waitForObjectProblem("[data-file-inspection-retry]", "[data-history-entry], [data-history-file]");
            checkDatesRetained();
            git("--git-dir=" + hosted, "update-ref", "refs/heads/main", advanced, tip);
            OpeningReviewJourney.finishHostedFixture(hosted);
        });
    }

    void recoverDatedObjectWindow() {
        recoverDatedEntries(failedFileWindow, expectedFileWindow);
    }

    void recoverCommitHistoryObject() throws Exception {
        String selection = endpoint("/commits?commitId=" + tip);
        var expected = JSON.readTree(steps.get(selection).body());
        check(expected.path("commits").get(0).path("objectId").asText().equals(tip), "Expected the captured history tip");
        String location = origin + "/#/repositories/" + repository + "/revision/" + tip + "/commits";
        String commitPanel = "[data-commit-history-retry]";
        var commits = new RepositoryReadRecovery(browser, hosted, ".repository-section--commits", "/commits",
                "[data-history-commit]", commitPanel);
        withoutObject(topic, () -> {
            checkReportedMissing(topic);
            assertObjectFailure(selection, topic);
            browser.navigate(location);
            waitForObjectProblem(commitPanel, "[data-history-commit], [data-graph-node]");
        });
        commits.recover(selection, "document.querySelector('[data-history-commit] .commit-object-link')");
        check(expected.equals(JSON.readTree(steps.get(selection).body()))
                && git("--git-dir=" + hosted, "rev-parse", "refs/heads/main").equals(advanced),
                "Commit history recovery changed its graph or followed the new branch tip");
    }

    void checkHistoryMissingSelection() throws Exception {
        String olderBlob = git("rev-parse", first + ":" + OLD);
        var unrelatedFile = endpoint(query(tip, "archive.bin"));
        var expectedUnrelatedHistory = JSON.readTree(steps.get(unrelatedFile).body());
        check(expectedUnrelatedHistory.path("entries").size() == 1, "Expected the independent root file entry");
        withoutObject(olderBlob, () -> {
            assertObjectFailure(failedFileWindow, olderBlob);
            var unrelatedHistory = steps.get(unrelatedFile);
            check(unrelatedHistory.statusCode() == 200
                    && expectedUnrelatedHistory.equals(JSON.readTree(unrelatedHistory.body())),
                    "A rename input outside the selected file lineage changed its history");
        });
        steps.assertRevisionFailure(query("1111111111111111111111111111111111111111", FILE), 404);
        steps.assertRevisionFailure(query(tip, "docs/nonexistent.txt"), 404);
        steps.assertRevisionFailure("/commits?commitId=1111111111111111111111111111111111111111", 404);
        withoutObject(advanced, () -> {
            assertObjectFailure(endpoint("/commits?ref=refs%2Fheads%2Fmain"), advanced);
            assertObjectFailure(endpoint("/commits"), advanced);
        });
        git("--git-dir=" + hosted, "fsck", "--strict", "--no-dangling");
    }

    void denyHistoryObjectFailure() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        assertDeniedObjectFailure(failedFileWindow, first);
        assertDeniedObjectFailure(endpoint("/commits?commitId=" + tip), topic);
    }

    private void assertDeniedObjectFailure(String request, String missing) throws Exception {
        withoutObject(missing, () -> {
            var denied = steps.get(request);
            check(denied.statusCode() == 403 && !denied.body().contains(PROBLEM) && !denied.body().contains(missing),
                    "Current READ denial disclosed the unavailable history input");
        });
    }

    private String endpoint(String selection) {
        return "/api/repositories/" + repository + selection;
    }

    private void waitForObjectProblem(String retry, String rows) {
        browser.waitForText(OBJECT_MESSAGE);
        check(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('" + retry + " button')"
                + " && !document.querySelector('" + rows + "')")), "Unavailable history offered partial rows or omitted retry");
    }

    private void assertObjectFailure(String url, String missing) throws Exception {
        var response = steps.get(url);
        check(response.statusCode() == 503, "Expected unavailable history input but received HTTP " + response.statusCode());
        var problem = JSON.readTree(response.body());
        check(PROBLEM.equals(problem.path("type").asText()) && !problem.has("entries") && !problem.has("commits")
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !response.body().contains(missing) && !response.body().contains(hosted.toString()),
                "The unavailable history input was exposed or returned a partial history");
    }

    private void checkReportedMissing(String oid) throws Exception {
        var diagnostic = git("--git-dir=" + hosted, "rev-list", "--objects", "--missing=print", tip);
        check(diagnostic.lines().anyMatch(("?" + oid)::equals), "Native Git must confirm the missing ancestor");
    }

    private void withoutObject(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolve("withheld-history-object");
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

    void checkDeniedRetry() {
        recovery.denied();
        checkDatesRetained();
    }

    private void checkDatesRetained() {
        check(Boolean.TRUE.equals(browser.evaluate("document.querySelector('#history-since')?.value==='2025-01-01'"
                + " && document.querySelector('#history-until')?.value==='2025-01-20'")), "History discarded the date filters");
    }

    void checkFailures(String blob) throws Exception {
        steps.assertRevisionFailure(query(blob, FILE), 404);
        steps.assertRevisionFailure(query(tip, "../README.md"), 404);
        steps.assertRevisionFailure(query(tip, "docs"), 404);
        steps.assertRevisionFailure(query(tip, "missing"), 404);
        steps.assertRevisionFailure(query(tip, FILE) + "&path=README.md", 400);
        String deep;
        String far = null;
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var walk = new RevWalk(repo); var inserter = repo.newObjectInserter()) {
            var start = walk.parseCommit(ObjectId.fromString(tip));
            var author = new PersonIdent("History fixture", "history@example.test");
            var builder = new CommitBuilder();
            builder.setTreeId(start.getTree());
            builder.setCommitter(author);
            builder.setAuthor(author);
            builder.setMessage("Unrelated empty commit");
            ObjectId current = start;
            for (int n = 0; n < 2050; n++) {
                builder.setParentId(current);
                current = inserter.insert(builder);
                if (n == 149) far = current.name();
            }
            inserter.flush();
            deep = current.name();
        }
        var sparse = steps.revisionJson(query(far, FILE));
        check(sparse.path("entries").isEmpty() && sparse.path("status").asText().equals("MORE"),
                "Sparse history either scanned beyond its page bound or claimed completion");
        var next = steps.revisionJson(query(far, FILE) + "&cursor=" + q(sparse.path("nextCursor").asText()));
        check(next.path("entries").get(0).path("commit").path("objectId").asText().equals(topic), "Continuation lost the real change");
        var terminal = steps.revisionJson(query(deep, FILE));
        for (int page = 1; page < 16; page++) {
            check(terminal.path("status").asText().equals("MORE"), "Sparse history stopped before its graph ceiling");
            terminal = steps.revisionJson(query(deep, FILE) + "&cursor=" + q(terminal.path("nextCursor").asText()));
        }
        check(terminal.path("status").asText().equals("LIMIT_REACHED") && terminal.path("entries").isEmpty() && !terminal.has("nextCursor"),
                "Hard traversal limit was presented as complete or traversable");
    }

    void verifyForeign(String other) throws Exception {
        var response = steps.get("/api/repositories/" + other + query(tip, FILE));
        check(response.statusCode() == 404 && !response.body().contains(FILE), "Cross-repository history leak");
    }

    void checkRevoked() throws Exception {
        steps.assertRevisionFailure(query(tip, FILE) + "&cursor=" + q(cursor), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        check(Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-history-entry]')===null")), "Revoked history retained rows");
    }

    private static void check(boolean success, String message) { if (!success) throw new AssertionError(message); }
}
