package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;
import java.util.Map;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.transport.RefSpec;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;

final class DirectoryJourney {
    private static final String SUB = "api # è";
    private static final String PATH = "docs/" + SUB;
    private static final String ENCODED = "docs/api%20%23%20%C3%A8";
    private static final String FILE_RELATION = "urn:magrathea-git:rel:file";
    private static final String REGULAR_PATH = PATH + "/Read me.md";
    private static final String SYMLINK_PATH = PATH + "/read-pointer";
    private static final String EXECUTABLE_PATH = PATH + "/Run +%? #.sh ";
    private static final String FILE_PANEL = "[data-repository-read=file]";
    private static final String FILE_COMMIT = FILE_PANEL + " [data-selected-file-commit]";
    private static final String FILE_REFERENCE = "[data-file-error-reference]";
    private static final String FILE_TREE_REFERENCE = "[data-file-tree-error-reference]";
    private static final String RETRY = "document.querySelector('[data-read-issue] button')";
    private static final String REFERENCE = "[data-tree-error-reference]";
    private static final String FILE_TREE_RETRY = "document.querySelector('[data-file-tree-retry]')";
    private static final String FILE_TREE_NEXT = "document.querySelector('[data-file-tree-next=\"large\"]')";
    private static final String SEARCH_FIELD = "document.querySelector('#file-search-term')";
    private static final String SEARCH_RESULT = "document.querySelector('[data-file-search-result]')";
    private static final String SEARCH_RETRY = "document.querySelector('[data-file-search-retry] button')";
    private static final String SEARCH_REFERENCE = "[data-file-search-error-reference]";
    private static final String RETAINED_SEARCH_TERM = "API # È/READ";
    private final OpenDevelopmentAccessSteps steps;
    private final Path hosted;
    private final Path seed;
    private final ReqWeb003CdpBrowser browser;
    private final String base;
    private String commit;
    private String advanced;
    private String secondPage;
    private String continuation;
    private String finderLocation;
    private String recentChange;
    private String lastChangeTail;
    private URI authorizedFile;
    private URI authorizedExecutable;

    DirectoryJourney(OpenDevelopmentAccessSteps steps, Path hosted, Path seed, ReqWeb003CdpBrowser browser, URI origin, String repository) {
        this.steps = steps;
        this.hosted = hosted;
        this.seed = seed;
        this.browser = browser;
        base = origin + "/#/repositories/" + repository;
    }

    void publish() throws Exception { publish(false); }

    void publishFileAffordanceFixture() throws Exception { publish(true); }

    void publishLastChangesFixture() throws Exception {
        try (var repo = new FileRepositoryBuilder().setGitDir(seed.toFile()).setBare().build();
                var reader = repo.newObjectReader(); var walk = new RevWalk(reader); var objects = repo.newObjectInserter()) {
            var initial = walk.parseCommit(ObjectId.fromString(commit));
            ObjectId docs;
            ObjectId empty;
            ObjectId large;
            ObjectId originalBlob;
            try (var entry = TreeWalk.forPath(reader, "docs", initial.getTree())) {
                docs = entry.getObjectId(0).copy();
            }
            try (var entry = TreeWalk.forPath(reader, "empty", initial.getTree())) {
                empty = entry.getObjectId(0).copy();
            }
            try (var entry = TreeWalk.forPath(reader, "large", initial.getTree())) {
                large = entry.getObjectId(0).copy();
            }
            try (var entry = TreeWalk.forPath(reader, "large/file-065.txt", initial.getTree())) {
                originalBlob = entry.getObjectId(0).copy();
            }
            var left = new TreeFormatter();
            left.append("docs", FileMode.TREE, docs);
            left.append("empty", FileMode.TREE, empty);
            left.append("large", FileMode.TREE, large);
            left.append("left.txt", FileMode.REGULAR_FILE, originalBlob);
            var first = insertDirectoryRevision(objects, left, "Change only the first parent", initial);

            var changedLarge = new TreeFormatter();
            for (int index = 1; index <= 135; index++) {
                changedLarge.append("file-%03d.txt".formatted(index),
                        index == 65 ? FileMode.EXECUTABLE_FILE : FileMode.REGULAR_FILE, originalBlob);
            }
            changedLarge.append("zzz\t.txt", FileMode.REGULAR_FILE, originalBlob);
            var largeTree = objects.insert(changedLarge);
            var right = new TreeFormatter();
            right.append("docs", FileMode.TREE, docs);
            right.append("empty", FileMode.TREE, empty);
            right.append("large", FileMode.TREE, largeTree);
            var second = insertDirectoryRevision(objects, right, "Make the later directory entry executable", initial);
            recentChange = second.name();

            var merge = new TreeFormatter();
            merge.append("docs", FileMode.TREE, docs);
            merge.append("empty", FileMode.TREE, empty);
            merge.append("large", FileMode.TREE, largeTree);
            merge.append("left.txt", FileMode.REGULAR_FILE, originalBlob);
            merge.append("merge.txt", FileMode.REGULAR_FILE, originalBlob);
            commit = insertDirectoryRevision(objects, merge, "Record a merge-only file", first, second).name();
            objects.flush();
        }
        updateMain(commit);
    }

    private static ObjectId insertDirectoryRevision(ObjectInserter objects, TreeFormatter tree, String message,
            ObjectId... parents) throws Exception {
        var revision = new CommitBuilder();
        var author = new PersonIdent("Operator", "operator@example.test");
        revision.setAuthor(author);
        revision.setCommitter(author);
        revision.setMessage(message);
        revision.setTreeId(objects.insert(tree));
        revision.setParentIds(parents);
        return objects.insert(revision);
    }

    void verifyLastChanges() throws Exception {
        var rootQuery = "/tree?commitId=" + commit;
        var root = steps.revisionJson(rootQuery + "&lastChanges=include");
        require(root.path("page").path("lastChangesStatus").asText().equals("complete"),
                "A requested directory must include its Git last-change coverage");
        verifyLastChangeRows(root);
        require(!steps.revisionJson(rootQuery).path("page").has("lastChangesStatus"),
                "The plain tree request unexpectedly runs path history");
        var first = steps.revisionJson(rootQuery + "&path=large&lastChanges=include");
        continuation = first.path("page").path("nextCursor").asText();
        require(!continuation.isBlank(), "The first directory window must have a continuation");
        var second = steps.revisionJson(rootQuery + "&path=large&cursor=" + continuation + "&lastChanges=include");
        require(second.path("entries").size() == 64 && second.path("entries").path(0).path("path").asText().equals("large/file-065.txt"),
                "The page did not start at the expected Git entry");
        verifyLastChangeRows(second);
        require(second.path("entries").path(0).path("lastChange").path("objectId").asText().equals(recentChange),
                "A merge with an identical second-parent entry was misidentified as the last change");
        lastChangeTail = second.path("page").path("nextCursor").asText();
        require(steps.get(treeApi("large", commit) + "&lastChanges=include&lastChanges=include").statusCode() == 400,
                "Duplicate history options do not select a valid directory read");
    }

    void verifyLastChangeCoverage() throws Exception {
        require(!lastChangeTail.isBlank(), "The later directory continuation is absent");
        var tail = steps.revisionJson("/tree?commitId=" + commit + "&path=large&cursor=" + lastChangeTail + "&lastChanges=include");
        var rows = tail.path("entries");
        require(tail.path("page").path("lastChangesStatus").asText().equals("limited") && rows.size() == 8
                && rows.path(0).has("lastChange") && rows.path(7).path("path").asText().equals("large/zzz\t.txt")
                && !rows.path(7).has("lastChange"), "An unsupported history entry hid the directory or claimed a known change");
    }

    private void verifyLastChangeRows(tools.jackson.databind.JsonNode page) throws Exception {
        for (var row : page.path("entries")) {
            String path = row.path("path").asText();
            String nativeLog = steps.runAt(List.of("git", "--literal-pathspecs", "log", "-1", "--format=%H%x09%s%x09%cI",
                    commit, "--", path), Map.of("GIT_CONFIG_NOSYSTEM", "1", "GIT_CONFIG_GLOBAL", "/dev/null"), seed).strip();
            if (nativeLog.isEmpty()) {
                require(!row.has("lastChange"), "An empty Git history was assigned a commit for " + path);
                continue;
            }
            var fields = nativeLog.split("\t", 3);
            var last = row.path("lastChange");
            require(last.path("objectId").asText().equals(fields[0])
                    && last.path("metadata").path("title").asText().equals(fields[1])
                    && last.path("metadata").path("committedAt").asText().equals(OffsetDateTime.parse(fields[2]).toInstant().toString()),
                    "The last change differs from Git log for " + path);
        }
    }

    void openLastChange() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(base + "/revision/" + commit + "/code");
        browser.waitForExpression("!!document.querySelector('[data-root-entry=large] a[data-entry-last-change]')",
                "The pinned root shows a last-change link for the directory");
        browser.keyboardActivate(entry("large"), "Open the recorded directory");
        String next = "document.querySelector('[data-directory-next]')";
        browser.waitForExpression("!!" + next, "The directory exposes its next page");
        browser.keyboardActivate(next, "Open the next directory page");
        String location = String.valueOf(browser.evaluate("location.href"));
        String change = "document.querySelector('[data-root-entry=\"large/file-065.txt\"] a[data-entry-last-change]')";
        browser.waitForExpression(change + "?.href === '" + base + "/commits/" + recentChange + "'", "The row links to the actual change");
        advance();
        browser.keyboardActivate(change, "Open the last change by keyboard");
        browser.waitForText("Make the later directory entry executable");
        browser.back();
        browser.waitForExpression("location.href === '" + location + "' && !!" + change, "Back restores the pinned page and entry");
        browser.reload();
        browser.waitForExpression("!!" + change + " && document.documentElement.scrollWidth <= innerWidth",
                "The last change remains usable after reloading the mobile directory");
        browser.keyboardActivate(next, "Open the page with limited last-change coverage");
        browser.waitForText("Some last changes are unavailable.");
        browser.back();
        browser.waitForExpression("location.href === '" + location + "' && !!" + change, "The covered page is available again");
    }

    void denyLastChanges() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        require(steps.get(treeApi("large", commit) + "&lastChanges=include").statusCode() == 403
                && steps.get(treeApi("", commit).split("/tree")[0] + "/commit?commitId=" + recentChange).statusCode() == 403,
                "Revoked READ admitted the last change or its commit");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-entry-last-change]')")),
                "The denied directory retained a last-change link");
    }

    private void publish(boolean includeExecutable) throws Exception {
        steps.runAt(List.of("git", "init", "--bare", "-b", "main", seed.toString()), Map.of(), seed.getParent());
        try (var repo = new FileRepositoryBuilder().setGitDir(seed.toFile()).setBare().build();
                var objects = repo.newObjectInserter()) {
            var blob = objects.insert(Constants.OBJ_BLOB, "Original nested content\n".getBytes(StandardCharsets.UTF_8));
            var api = new TreeFormatter();
            api.append("Read me.md", FileMode.REGULAR_FILE, blob);
            if (includeExecutable) api.append("Run +%? #.sh ", FileMode.EXECUTABLE_FILE, blob);
            api.append("read-pointer", FileMode.SYMLINK, blob);
            var docs = new TreeFormatter();
            docs.append(SUB, FileMode.TREE, objects.insert(api));
            docs.append("index.txt", FileMode.REGULAR_FILE, blob);
            var large = new TreeFormatter();
            for (int n = 1; n <= 135; n++) large.append("file-%03d.txt".formatted(n), FileMode.REGULAR_FILE, blob);
            var root = new TreeFormatter();
            root.append("docs", FileMode.TREE, objects.insert(docs));
            root.append("empty", FileMode.TREE, objects.insert(new TreeFormatter()));
            root.append("large", FileMode.TREE, objects.insert(large));
            var revision = new CommitBuilder();
            var actor = new PersonIdent("Operator", "operator@example.test");
            revision.setAuthor(actor);
            revision.setCommitter(actor);
            revision.setTreeId(objects.insert(root));
            revision.setMessage("Nested development tree");
            var first = objects.insert(revision);
            commit = first.name();
            var replacement = new TreeFormatter();
            for (int n = 1; n <= 70; n++) replacement.append("file-%03d.txt".formatted(n), FileMode.REGULAR_FILE, blob);
            replacement.append("replacement.txt", FileMode.REGULAR_FILE, blob);
            revision.setTreeId(objects.insert(replacement));
            revision.setParentId(first);
            revision.setMessage("Move main to a different tree");
            advanced = objects.insert(revision).name();
            objects.flush();
        }
        updateMain(commit);
    }

    private void updateMain(String oid) throws Exception {
        steps.runAt(List.of("git", "update-ref", "refs/heads/main", oid), Map.of(), seed);
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var target = new Git(repo)) {
            target.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
    }

    private String directory(String encoded) { return base + "/tree/" + commit + "/" + encoded; }

    private String pinnedFileLocation() { return base + "/blob/" + commit + "/" + ENCODED + "/Read%20me.md"; }

    private static String entry(String path) { return "document.querySelector('[data-root-entry=\"" + path + "\"] a')"; }

    private static String names() {
        return "[...document.querySelectorAll('#repository-files [data-entry-name]')].map(e=>e.textContent).join('\\n')";
    }

    private void checkNames(ReqWeb003CdpBrowser b, String path, int limit) throws Exception {
        String tree = path.isEmpty() ? commit : commit + ":" + path;
        String git = steps.runAt(List.of("git", "-c", "core.quotepath=false", "ls-tree", "--name-only", tree), Map.of(), seed);
        String expected = String.join("\n", git.lines().limit(limit).toList());
        require(expected.equals(b.evaluate(names())), "Displayed child names differ from native git ls-tree in " + path);
    }

    void openNested() throws Exception {
        browser.setViewport(1440, 900, false);
        browser.navigate("about:blank");
        browser.navigate(base + "/code");
        browser.waitForExpression("!!document.querySelector('[data-root-entry=\"docs\"]')", "Root tree is available");
        require(directory("docs").equals(browser.evaluate(entry("docs") + "?.href")), "Root directory has no commit-pinned link");
        browser.evaluate(entry("docs") + ".focus()");
        browser.pressEnter();
        browser.waitForExpression(entry(PATH) + "?.href === '" + directory(ENCODED) + "'", "Nested link preserves encoded path");
        checkNames(browser, "docs", 64);
        browser.physicalClick(entry(PATH), "Open the nested directory");
        browser.waitForExpression("location.href==='" + directory(ENCODED) + "' && !!" + entry(PATH + "/Read me.md"), "Open second level");
        checkNames(browser, PATH, 64);
    }

    void checkAdvertisedFile() throws Exception {
        String tree = "/tree?commitId=" + commit + "&path="
                + java.net.URLEncoder.encode(PATH, StandardCharsets.UTF_8);
        var repository = steps.revisionJson("");
        var template = repository.path("_links").path(FILE_RELATION);
        var representation = steps.revisionJson(tree);
        var regular = java.util.stream.StreamSupport.stream(representation.path("entries").spliterator(), false)
                .filter(row -> row.path("path").asText().equals(REGULAR_PATH)).findFirst().orElseThrow();
        var executable = java.util.stream.StreamSupport.stream(representation.path("entries").spliterator(), false)
                .filter(row -> row.path("path").asText().equals(EXECUTABLE_PATH)).findFirst().orElseThrow();
        var symlink = java.util.stream.StreamSupport.stream(representation.path("entries").spliterator(), false)
                .filter(row -> row.path("path").asText().equals(SYMLINK_PATH)).findFirst().orElseThrow();
        require(template.path("templated").asBoolean()
                        && template.path("href").asText().endsWith("/file{?commitId,path}"),
                "The current authorized repository omitted its file relation");
        var relation = regular.path("_links").path(FILE_RELATION);
        authorizedFile = URI.create(relation.path("href").asText());
        String repositoryId = repository.path("repositoryId").asText();
        require(!relation.path("templated").asBoolean()
                        && authorizedFile.isAbsolute() && authorizedFile.getHost().equals(URI.create(base).getHost())
                        && authorizedFile.getPath().equals("/api/repositories/" + repositoryId + "/file")
                        && authorizedFile.getQuery().equals("commitId=" + commit + "&path=" + REGULAR_PATH)
                        && !symlink.path("_links").has(FILE_RELATION),
                "The directory did not advertise the exact regular-file read, or treated the symlink as a file");
        var execLink = executable.path("_links").path(FILE_RELATION);
        authorizedExecutable = URI.create(execLink.path("href").asText());
        require(executable.path("kind").asText().equals("EXECUTABLE_BLOB") && !execLink.path("templated").asBoolean()
                        && authorizedExecutable.getPath().equals(authorizedFile.getPath())
                        && authorizedExecutable.getQuery().equals("commitId=" + commit + "&path=" + EXECUTABLE_PATH)
                        && authorizedExecutable.getRawQuery().endsWith("%20"),
                "The executable file relation lost literal filename characters");
        var response = steps.get(fileRequest());
        var file = JsonMapper.builder().build().readTree(response.body());
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").equals("no-store")
                        && file.path("path").asText().equals(REGULAR_PATH) && file.path("commitId").asText().equals(commit)
                        && file.path("_links").path("self").path("href").asText().equals(authorizedFile.toASCIIString()),
                "The file resource and its self link lost the selected commit or path");
    }

    void followAdvertisedFile() throws Exception {
        openNested();
        require(authorizedFile.toASCIIString().equals(browser.evaluate(entry(REGULAR_PATH) + "?.dataset.halHref")),
                "The browser row did not take its file action from the directory relation");
        require(Boolean.TRUE.equals(browser.evaluate(entry(SYMLINK_PATH) + "?.dataset.halRelation !== '" + FILE_RELATION + "'")),
                "A symlink was offered as an ordinary file action");
        advance();
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(entry(REGULAR_PATH), "Open the advertised file after the branch advances");
        browser.waitForText("Original nested content");
        checkFileRequest(checkpoint);
        String canonical = pinnedFileLocation();
        require(canonical.equals(browser.evaluate("location.href")), "The file action lost its canonical pinned address");

        browser.evaluate("location.hash='" + URI.create(directory(ENCODED)).getRawFragment() + "'");
        browser.waitForExpression("!!" + entry(EXECUTABLE_PATH), "The exact directory still offers its linked executable");
        var executableCheckpoint = browser.markObservations();
        browser.keyboardActivate(entry(EXECUTABLE_PATH), "Open the executable with literal reserved characters and a trailing space");
        browser.waitForText("Original nested content");
        String executableRequest = authorizedExecutable.getRawPath() + "?" + authorizedExecutable.getRawQuery();
        require(browser.observationsSince(executableCheckpoint).responses().stream()
                        .anyMatch(response -> response.status() == 200 && response.pathAndQuery().equals(executableRequest)),
                "The browser did not follow the exact executable target");

        browser.navigate("about:blank");
        checkpoint = browser.markObservations();
        browser.navigate(canonical);
        browser.waitForText("Original nested content");
        checkFileRequest(checkpoint);
    }

    void openPinnedFileAfterBranchMoves() throws Exception {
        browser.setViewport(1440, 900, false);
        browser.navigate(directory(ENCODED));
        browser.waitForExpression("!!" + entry(REGULAR_PATH), "The pinned directory offers the file");
        advance();
        browser.keyboardActivate(entry(REGULAR_PATH), "Open the file from its pinned directory");
        browser.waitForExpression("location.href === '" + pinnedFileLocation()
                + "' && document.querySelector('[aria-label=\"Selected file\"]')?.textContent.includes('Original nested content')",
                "The selected file still contains its original source after the branch moves");
    }

    void navigateFromSelectedFile() {
        checkFileSectionLabels();
        String code = "document.querySelector('[aria-label=\"Repository sections\"] [data-widget-id=code-navigation]')";
        String pinnedRoot = base + "/revision/" + commit + "/code";
        require(Boolean.TRUE.equals(browser.evaluate(code + "?.matches('a[aria-current=location]') && "
                + code + ".href === '" + pinnedRoot + "'")),
                "The Code section must link to the pinned root and identify the selected file as a child location");
        browser.keyboardActivate(code, "Return to the captured Code root");
        browser.waitForExpression("location.href === '" + pinnedRoot
                + "' && !!document.querySelector('[data-root-entry=docs]')"
                + " && !document.querySelector('[data-root-entry=\"replacement.txt\"]')",
                "Code shows the captured root after keyboard activation");
    }

    void showFileOutageInSelectedFilePanel() throws Exception {
        Path unavailable = hosted.resolveSibling(hosted.getFileName() + ".section-test-unavailable");
        Files.move(hosted, unavailable);
        try {
            browser.setViewport(390, 844, true);
            browser.navigate("about:blank");
            browser.navigate(pinnedFileLocation());
            browser.waitForExpression("!!document.querySelector('[aria-label=\"Selected file\"] "
                    + "[data-read-issue=storage-unavailable][role=status] button')"
                    + " && !document.querySelector('[aria-label=\"Selected file\"]')?.textContent.includes('Original nested content')",
                    "The selected file reports the storage outage with a retry action and no stale content");
            checkFileSectionLabels();
        } finally {
            Files.move(unavailable, hosted);
        }
    }

    private void checkFileSectionLabels() {
        Object labels = browser.evaluate("""
                [...document.querySelectorAll('[aria-label="Repository sections"] .repository-tab')]
                  .map(tab => tab.textContent.trim()).join('|')
                """);
        require("Code|Commits|Pull requests".equals(labels),
                "Exact file navigation showed unrelated read statuses: " + labels);
    }

    void checkDedicatedFileView() {
        var file = browser.evaluateMap("""
                (() => {
                  const panel = document.querySelector('%s');
                  const commit = document.querySelector('%s');
                  const folder = panel?.querySelector('[aria-label="Directory path"] a:last-of-type');
                  return {
                    commit: commit?.dataset.selectedFileCommit ?? '',
                    label: commit?.textContent.trim() ?? '',
                    content: panel?.querySelector('.file-blob')?.textContent ?? '',
                    parent: folder?.href ?? '',
                    overview: !!document.querySelector('.repository-current-ref, .repository-toolbar, .repository-sidebar, #repository-files, .project-document'),
                    fileActions: ['data-download-file', 'data-open-raw-file', 'data-file-history', 'data-file-blame']
                      .every(action => !!panel?.querySelector('[' + action + ']')),
                    browsingActions: ['data-go-to-file', 'data-open-file-tree']
                      .every(action => !!panel?.querySelector('a[' + action + ']')),
                  };
                })()
                """.formatted(FILE_PANEL, FILE_COMMIT));
        require(commit.equals(file.get("commit")) && String.valueOf(file.get("label")).contains(commit.substring(0, 12)),
                "The exact file panel omitted its confirmed Git commit: " + file.get("label"));
        require(String.valueOf(file.get("content")).contains("Original nested content")
                        && directory(ENCODED).equals(file.get("parent"))
                        && Boolean.TRUE.equals(file.get("fileActions"))
                        && Boolean.TRUE.equals(file.get("browsingActions"))
                        && Boolean.FALSE.equals(file.get("overview")),
                "The exact file lost its content or actions, or rendered the repository overview: " + file);
    }

    void visitDedicatedFileOnMobile() {
        browser.setViewport(390, 844, true);
        browser.navigate("about:blank");
        var checkpoint = browser.markObservations();
        browser.navigate(pinnedFileLocation());
        browser.waitForExpression("!!document.querySelector('" + FILE_PANEL + " .file-blob')", "The direct mobile file is ready");
        checkDedicatedFileView();
        String basePath = "/api" + URI.create(base).getFragment() + "/";
        var contentReads = browser.observationsSince(checkpoint).requests().stream()
                .map(ReqWeb003CdpBrowser.BrowserRequest::pathAndQuery)
                .filter(path -> path.startsWith(basePath)).toList();
        require(contentReads.size() == 1 && contentReads.getFirst().startsWith(basePath + "file?"),
                "The exact file route requested repository overview data: " + contentReads);
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('" + FILE_PANEL
                + " .file-blob').getBoundingClientRect().top < innerHeight")),
                "The file content is below the initial mobile viewport");
    }

    void loadFileNavigationSections() {
        browser.keyboardActivate("document.querySelector('a[data-widget-id=commits-navigation]')",
                "Open the history of the file revision");
        browser.waitForExpression("location.href === '" + base + "/revision/" + commit + "/commits'"
                + " && document.querySelector('.commit-item')?.textContent.includes('Nested development tree')",
                "Commits loads the history of the captured commit");
        returnToDedicatedFile();

        browser.keyboardActivate("document.querySelector('a[data-widget-id=pull-requests-navigation]')",
                "Open the repository's pull requests");
        browser.waitForExpression("location.href === '" + base + "/pull-requests'"
                + " && document.querySelector('.repository-current-ref')?.dataset.repositoryRef === 'refs/heads/main'"
                + " && !!document.querySelector('.repository-section--pull-requests :is(.status-panel,.pull-request-list)')",
                "Pull requests loads the repository's current default ref and collection");
        returnToDedicatedFile();
    }

    private void returnToDedicatedFile() {
        browser.evaluate("history.back()");
        browser.waitForExpression("location.href === '" + pinnedFileLocation() + "'"
                + " && document.querySelector('" + FILE_COMMIT + "')?.dataset.selectedFileCommit === '" + commit + "'",
                "The browser restores the exact file after leaving its view");
    }

    void reopenFileWithUnavailableStorage() throws Exception {
        Path unavailable = hosted.resolveSibling(hosted.getFileName() + ".file-view-test-unavailable");
        Files.move(hosted, unavailable);
        try {
            browser.reload();
            browser.waitForExpression("!!document.querySelector('" + FILE_PANEL
                    + " [data-read-issue=storage-unavailable] button')"
                    + " && !document.querySelector('" + FILE_COMMIT + ", " + FILE_PANEL + " .file-blob')",
                    "A file outage clears the confirmed commit and old content");
        } finally {
            Files.move(unavailable, hosted);
        }
    }

    void recoverDedicatedFileRevision() {
        browser.keyboardActivate("document.querySelector('" + FILE_PANEL + " [data-read-issue] button')",
                "Retry the selected file after storage recovery");
        browser.waitForExpression("location.href === '" + pinnedFileLocation() + "'"
                + " && document.querySelector('" + FILE_COMMIT + "')?.dataset.selectedFileCommit === '" + commit + "'",
                "Keyboard retry confirms the original file commit again");
        checkDedicatedFileView();
    }

    void recoverUnexpectedFile(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        var recovery = fileRecovery();
        String request = failUnexpectedFile(recovery, catalog);
        advance();
        var reads = recovery.recover(request, "document.querySelector('" + FILE_PANEL + "')");
        require(reads.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "Retry loaded a resource other than the selected file");
        checkDedicatedFileView();
        recovery.requireClearedReference(FILE_REFERENCE);
    }

    void denyUnexpectedFile(Path catalog) throws Exception {
        var recovery = fileRecovery();
        failUnexpectedFile(recovery, catalog);
        steps.removeCurrentRepositoryReadGrant();
        recovery.denied();
        recovery.requireClearedReference(FILE_REFERENCE);
    }

    private String failUnexpectedFile(RepositoryReadRecovery recovery, Path catalog) throws Exception {
        browser.navigate(directory(ENCODED));
        String file = entry(REGULAR_PATH);
        browser.waitForExpression("!!" + file + "?.dataset.halHref", "The selected file offers its concrete relation");
        var relation = URI.create((String) browser.evaluate(file + ".dataset.halHref"));
        String request = relation.getRawPath() + "?" + relation.getRawQuery();
        recovery.failInternalRead(pinnedFileLocation(), () -> browser.keyboardActivate(file, "Read the selected file"),
                request, catalog, FILE_REFERENCE, null);
        return request;
    }

    private RepositoryReadRecovery fileRecovery() {
        return new RepositoryReadRecovery(browser, hosted, FILE_PANEL, "/file",
                FILE_COMMIT + ", " + FILE_PANEL + " .file-blob, " + FILE_PANEL + " [aria-label=\"File actions\"]", "[data-read-issue]");
    }

    void concealInvalidFileLink() {
        browser.evaluate("""
                const baseFetch = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await baseFetch(...args);
                    const url = new URL(response.url);
                    if (!response.ok || !url.pathname.endsWith('/tree') || url.searchParams.get('path') !== '%s') return response;
                    const tree = await response.json();
                    const blob = tree.entries.find(row=>row.path==='%s');
                    const link = blob._links['%s'];
                    if (window.removeFileRelation) delete blob._links['%s'];
                    else link.href = link.href.replace(tree.commitId, '0'.repeat(40));
                    window.observedFileRelationTest = window.removeFileRelation ? 'missing' : 'mismatched';
                    return new Response(JSON.stringify(tree), {status: 200, headers: response.headers});
                };
                """.formatted(PATH, REGULAR_PATH, FILE_RELATION, FILE_RELATION));
        showInertFile("mismatched");
        browser.evaluate("window.removeFileRelation=true; location.hash='" + URI.create(base + "/code").getRawFragment() + "'");
        browser.waitForExpression("!!document.querySelector('[data-browse-root-tree]')",
                "The current root settles before opening the same pinned directory again");
        showInertFile("missing");
    }

    private void showInertFile(String test) {
        browser.evaluate("location.hash='" + URI.create(directory(ENCODED)).getRawFragment() + "'");
        browser.waitForExpression("!!document.querySelector('[data-root-entry=\""+REGULAR_PATH+"\"]')",
                "The known file remains listed when its advertised relation mismatches");
        require(Boolean.TRUE.equals(browser.evaluate("window.observedFileRelationTest==='" + test + "' && !" + entry(REGULAR_PATH))),
                "The browser made a file entry actionable with a " + test + " relation");
    }

    void verifyFileLinkDenial() throws Exception {
        var response = steps.get(fileRequest());
        require(response.statusCode() == 403
                        && response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                        && !response.body().contains(commit) && !response.body().contains("Original nested content"),
                "Revoked READ disclosed the linked file: " + response.statusCode());
    }

    private void checkFileRequest(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint) {
        var request = fileRequest();
        require(browser.observationsSince(checkpoint).responses().stream()
                        .anyMatch(response -> response.status() == 200 && response.pathAndQuery().equals(request)),
                "The browser did not follow the authorized file target");
    }

    private String fileRequest() { return authorizedFile.getRawPath() + "?" + authorizedFile.getRawQuery(); }

    void advance() throws Exception { updateMain(advanced); }

    void navigation() throws Exception {
        browser.reload();
        browser.waitForExpression("!!" + entry(PATH + "/Read me.md"), "Direct reload after ref movement");
        checkNames(browser, PATH, 64);
        String crumbs = "document.querySelector('nav[aria-label=\"Directory path\"]')";
        require(Boolean.TRUE.equals(browser.evaluate(crumbs + "?.querySelector('[aria-current=page]')?.textContent==='" + SUB + "'")),
                "Current path segment is absent from the breadcrumb");
        String parent = crumbs + ".querySelector('a[href$=\"/docs\"]')";
        browser.physicalClick(parent, "Open parent directory");
        browser.waitForExpression("location.href==='" + directory("docs") + "' && !!" + entry(PATH), "Parent at original commit");
        browser.evaluate("history.back()");
        browser.waitForExpression("location.href==='" + directory(ENCODED) + "' && !!" + entry(PATH + "/Read me.md"), "Back to nested tree");
        browser.evaluate("history.forward()");
        browser.waitForExpression("!!" + entry(PATH), "Forward to parent");
        browser.physicalClick(entry(PATH), "Return to child");
        browser.waitForExpression("!!" + entry(PATH + "/Read me.md"), "Child file link");
        browser.screenshot(Path.of("/tmp/magrathea-directory-desktop.png"));
        browser.physicalClick(entry(PATH + "/Read me.md"), "Open pinned file");
        browser.waitForText("Original nested content");
        require((base + "/blob/" + commit + "/" + ENCODED + "/Read%20me.md").equals(browser.evaluate("location.href")), "File identity changed");
        browser.physicalClick("document.querySelector('nav[aria-label=\"Directory path\"] a[href$=\"/" + ENCODED + "\"]')", "Open file parent");
        browser.waitForExpression("location.href==='" + directory(ENCODED) + "' && !!" + entry(PATH + "/Read me.md"), "File parent at original commit");
    }

    void changeRevision() {
        browser.waitForExpression("document.querySelector('#repository-revision option[value=\"refs/heads/main\"]')?.dataset.commitId === '" +
                advanced + "'", "Updated branch choice");
        browser.evaluate("const select = document.querySelector('#repository-revision'); select.value='refs/heads/main';" +
                "select.dispatchEvent(new Event('change', {bubbles:true}))");
        browser.waitForExpression("location.hash.includes('" + advanced + "')", "Changed browsing revision");
        require((base + "/tree/" + advanced + "/" + ENCODED).equals(browser.evaluate("location.href")), "Selecting a revision discarded the directory path");
        browser.waitForText("This directory is missing at the selected commit.");
        require("".equals(browser.evaluate(names())), "Missing directory retained the previous revision");
        browser.evaluate("history.back()");
        browser.waitForExpression("!!" + entry(PATH + "/Read me.md"), "Back to earlier revision and directory");
    }

    void bounds() throws Exception {
        try (var mobile = ReqWeb003CdpBrowser.launch()) {
            mobile.setViewport(390, 844, true);
            mobile.navigate(directory(ENCODED));
            mobile.waitForExpression("!!" + entry(PATH + "/Read me.md"), "Restore nested tree on another browser");
            checkNames(mobile, PATH, 64);
            require(Boolean.TRUE.equals(mobile.evaluate("document.documentElement.scrollWidth<=innerWidth")), "Directory view overflows the phone");
            mobile.evaluate("document.querySelector('#repository-files').scrollIntoView({block:'center'})");
            mobile.screenshot(Path.of("/tmp/magrathea-directory-mobile.png"));
            mobile.navigate(directory("empty"));
            mobile.waitForText("This directory is empty.");
            require("".equals(mobile.evaluate(names())), "Empty tree retained entries");
            mobile.navigate(directory("large"));
            mobile.waitForText("Showing the first 64 entries");
            checkNames(mobile, "large", 64);
            mobile.navigate(directory("missing"));
            mobile.waitForText("Directory unavailable");
            require("".equals(mobile.evaluate(names())), "Unavailable tree retained entries");
        }
    }

    void delayed() {
        browser.navigate("about:blank");
        browser.navigateWithStartupScript(directory("docs"), """
                const gate = new Promise(resolve => { window.releaseDirectory = resolve; });
                const request = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await request(...args);
                    const url = new URL(response.url);
                    if (url.pathname.endsWith('/tree') && url.searchParams.get('path') === 'docs') {
                        window.directoryWaiting = true;
                        await gate;
                        window.directoryReleased = true;
                    }
                    return response;
                };
                """);
        browser.waitForExpression("window.directoryWaiting === true", "Real directory response is waiting");
        browser.evaluate("location.hash='" + directory("large").split("#", 2)[1] + "'");
        browser.waitForText("Showing the first 64 entries");
        browser.evaluate("window.releaseDirectory()");
        browser.waitForExpression("window.directoryReleased===true", "Late reply delivered");
        browser.evaluate("new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))");
        require(Boolean.TRUE.equals(browser.evaluate("location.href==='" + directory("large") + "' && !!" + entry("large/file-064.txt") +
                " && !" + entry(PATH))), "Late directory replaced the new listing");
    }

    void explainMissingDirectory() {
        browser.navigate(directory(ENCODED));
        browser.waitForExpression("!!" + entry(PATH + "/Read me.md"), "Original directory entries");
        browser.navigate(directory("missing"));
        browser.waitForText("Directory unavailable");
        Object retainedActions = browser.evaluate("""
                Array.from(document.querySelectorAll(
                    '#repository-files [data-root-entry], [data-download-source-archive], [data-download-source-tar-gz], [data-read-issue] button'
                ), element => element.textContent.trim())
                """);
        require(List.of().equals(retainedActions), "Missing directory retained entries or actions: " + retainedActions);
    }

    void retryDirectoryStorage() throws Exception {
        var firstPage = steps.get(treeApi("large", commit));
        String cursor = JsonMapper.builder().build().readTree(firstPage.body()).path("page").path("nextCursor").asText();
        require(!cursor.isBlank(), "The directory test fixture did not publish a continuation");
        String target = directory("large") + "#page=" + cursor;
        Path disconnected = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, disconnected);
        try {
            var checkpoint = browser.markObservations();
            browser.navigate(target);
            browser.waitForText("Git storage is temporarily unavailable.");
            require(browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.pathAndQuery().contains("/tree?")
                            && response.pathAndQuery().contains(cursor) && response.status() == 503),
                    "The directory did not receive the real typed storage failure");
            require(Boolean.TRUE.equals(browser.evaluate("""
                    !document.querySelector('#repository-files [data-root-entry]')
                      && !document.querySelector('[data-download-source-archive]')
                    """)), "Storage failure left stale entries or archive actions");
        } finally {
            Files.move(disconnected, hosted);
        }
        Object historyLength = browser.evaluate("history.length");
        pressRetry();
        browser.waitForExpression("!!" + entry("large/file-065.txt"), "The selected continuation recovered");
        browser.waitForExpression("document.activeElement.id === 'repository-files'", "Focus restored after retry");
        require(target.equals(browser.evaluate("location.href")) && historyLength.equals(browser.evaluate("history.length"))
                        && Boolean.TRUE.equals(browser.evaluate("!" + entry("large/file-001.txt") + " && !" + RETRY)),
                "Retry changed the selected commit, directory, cursor or browser history");
    }

    void recoverUnexpectedRoot(Path catalog) throws Exception {
        browser.setViewport(1440, 900, false);
        browser.navigate(directory("docs"));
        String root = "document.querySelector('[aria-label=\"Directory path\"] a')";
        browser.waitForExpression("!!" + root + " && !!" + entry("docs/index.txt"), "The captured directory is ready");
        String request = treeRead("") + "&lastChanges=include";
        var recovery = treeRecovery();
        recovery.failInternalRead((String) browser.evaluate(root + ".href"),
                () -> browser.keyboardActivate(root, "Open the captured Code root"), request, catalog, REFERENCE, "/commits?");
        requireUnclippedReferenceFocus();
        advance();
        recovery.recover(request, "document.querySelector('#repository-files')");
        browser.waitForExpression("!!" + entry("docs") + " && !" + entry("replacement.txt"),
                "The Code root recovers the captured revision after main moves");
        recovery.requireClearedReference(REFERENCE);
    }

    private static final String REVISION_REFERENCE = "[data-revision-load-reference]";
    private static final String REVISION_RETRY = "[data-revision-load-retry]";
    private static final String REVISION_CHOICES = "#repository-revision optgroup, [data-ref-search]";

    void recoverCodeRevisionDiscovery(Path catalog) throws Exception {
        browser.setViewport(1440, 900, false);
        browser.navigate(directory("docs"));
        browser.waitForExpression("!!" + entry("docs/index.txt"), "The fixture is ready for a new Code route");
        String code = base + "/code";
        browser.evaluate("""
                (() => {
                  const fetch = window.fetch;
                  const pending = new Promise(resolve => {
                    window.releaseFixtureCode = () => { window.fetch = fetch; resolve(); };
                  });
                  window.fetch = async (input, options) => {
                    if (/\\/(tree|commits|pull-requests)$/.test(new URL(input, location.origin).pathname)) await pending;
                    return fetch.call(window, input, options);
                  };
                })()
                """);
        try {
            failRevisionDiscovery(code, () -> browser.evaluate("location.hash='" + URI.create(code).getRawFragment() + "'"), catalog, null);
        } finally {
            browser.evaluate("window.releaseFixtureCode(); delete window.releaseFixtureCode;");
        }
        browser.waitForExpression("!!" + entry("docs"), "The independent fallback tree shows the original Code root");
        var url = URI.create(base);
        browser.allowClipboard(url.getScheme() + "://" + url.getAuthority());
        Object reference = browser.evaluate("document.querySelector('" + REVISION_REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + REVISION_REFERENCE + " button')", "Copy the revision load error");
        browser.waitForExpression("document.querySelector('" + REVISION_REFERENCE + " .copy-status')?.textContent==='Copied'",
                "The reference was copied");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "The clipboard must match the logged reference");
        advance();
        retryRevisionDiscovery();
        require(Boolean.TRUE.equals(browser.evaluate(entry("docs") + "?.href==='" + directory("docs") + "'"
                + " && !" + entry("replacement.txt")
                + " && document.querySelector('#repository-revision option[value=\"refs/heads/main\"]')?.dataset.commitId==='" + advanced + "'"
                + " && document.querySelector('#repository-revision')?.selectedOptions[0]?.textContent==='Commit " + commit.substring(0, 12) + "'")),
                "New ref choices must describe current Git without relabeling the independently captured Code tree");
    }

    void recoverDirectoryRevisionDiscovery(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        failRevisionDiscovery(directory("docs"), this::restoreRevisionDirectory, catalog, "/tree?");
        retryRevisionDiscovery();
        browser.waitForExpression("!!" + entry("docs/index.txt"), "The captured directory entries are retained");
    }

    void recoverUnavailableRevisionDiscovery() throws Exception {
        browser.navigate(base + "/revision/" + commit + "/code");
        browser.waitForExpression("!!" + entry("docs"), "The pinned Code root is ready");
        var recovery = revisionRecovery();
        recovery.failRead(directory("docs"), this::restoreRevisionDirectory, revisionRequest());
        recovery.requireClearedReference(REVISION_REFERENCE);
        retryRevisionDiscovery();
    }

    void denyRevisionDiscovery(Path catalog) throws Exception {
        browser.navigate(base + "/revision/" + commit + "/code");
        browser.waitForExpression("!!" + entry("docs"), "The pinned Code root is ready for the denial test");
        failRevisionDiscovery(directory("docs"), this::restoreRevisionDirectory, catalog, "/tree?");
        steps.removeCurrentRepositoryReadGrant();
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + REVISION_RETRY + " button')", "Retry revision discovery after READ revocation");
        browser.waitForText("Repository references unavailable.");
        require(browser.observationsSince(checkpoint).responses().stream()
                        .anyMatch(reply -> reply.status() == 404 && revisionRequest().equals(reply.pathAndQuery())),
                "The exact retry must reach current catalog authorization");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + REVISION_CHOICES + ", "
                + REVISION_REFERENCE + ", " + REVISION_RETRY + "')")), "Denied revision discovery retained previous choices or actions");
    }

    private void failRevisionDiscovery(String location, Runnable open, Path catalog, String independentRead) throws Exception {
        revisionRecovery().failInternalRead(location, open, revisionRequest(), catalog, REVISION_REFERENCE, independentRead);
    }

    private void restoreRevisionDirectory() {
        browser.evaluate("location.hash='" + URI.create(directory("docs")).getRawFragment() + "'");
    }

    private void retryRevisionDiscovery() {
        var recovery = revisionRecovery();
        var observed = recovery.recover(revisionRequest(), "document.querySelector('#repository-revision')");
        recovery.requireClearedReference(REVISION_REFERENCE);
        require(observed.requests().stream().noneMatch(read -> read.pathAndQuery().contains("/tree?")
                || read.pathAndQuery().contains("/commits?")), "Revision retry replaced an independent Git read");
    }

    private RepositoryReadRecovery revisionRecovery() {
        return new RepositoryReadRecovery(browser, hosted, ".repository-primary", "/refs", REVISION_CHOICES, REVISION_RETRY);
    }

    private String revisionRequest() {
        return "/api" + URI.create(base).getFragment() + "/refs?branchLimit=64&tagLimit=64";
    }

    void recoverUnexpectedDirectory(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        var recovery = treeRecovery();
        String request = failUnexpectedDirectory(recovery, catalog);
        recovery.recover(request, "document.querySelector('#repository-files')");
        browser.waitForExpression("!!" + entry("large/file-065.txt") + " && !" + entry("large/file-001.txt"),
                "The exact next directory page recovers after main moves");
        recovery.requireClearedReference(REFERENCE);
    }

    void denyUnexpectedDirectory(Path catalog) throws Exception {
        var recovery = treeRecovery();
        failUnexpectedDirectory(recovery, catalog);
        steps.removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this directory.");
        recovery.requireClearedReference(REFERENCE);
    }

    private String failUnexpectedDirectory(RepositoryReadRecovery recovery, Path catalog) throws Exception {
        browser.navigate(directory("large"));
        String next = "document.querySelector('[data-directory-next]')";
        browser.waitForExpression("!!" + next, "The first bounded directory offers the next page");
        var first = JsonMapper.builder().build().readTree(steps.get(treeApi("large", commit)).body());
        String cursor = first.path("page").path("nextCursor").asText();
        require(!cursor.isBlank(), "Missing exact directory continuation");
        String request = treeRead("large") + "&cursor=" + cursor + "&lastChanges=include";
        recovery.failInternalRead((String) browser.evaluate(next + ".href"),
                () -> browser.keyboardActivate(next, "Open the next directory page"), request, catalog, REFERENCE, "/refs?");
        requireUnclippedReferenceFocus();
        return request;
    }

    private void requireUnclippedReferenceFocus() {
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const pane = document.querySelector('#repository-files');
                  const copy = pane.querySelector('[data-tree-error-reference] button');
                  copy.focus();
                  const style = getComputedStyle(copy);
                  const outset = parseFloat(style.outlineWidth) + parseFloat(style.outlineOffset);
                  return copy.matches(':focus-visible') && outset > 0
                    && copy.getBoundingClientRect().left - pane.getBoundingClientRect().left >= outset;
                })()
                """)), "The repository files pane clips the keyboard focus indicator of Copy reference");
    }

    private RepositoryReadRecovery treeRecovery() {
        return new RepositoryReadRecovery(browser, hosted, "#repository-files", "/tree",
                "#repository-files [data-root-entry], [data-download-source-archive], [data-download-source-tar-gz]", "[data-read-issue]");
    }

    private String treeRead(String path) {
        return "/api/repositories/" + base.substring(base.lastIndexOf('/') + 1)
                + "/tree?" + (path.isEmpty() ? "" : "path=" + path + "&") + "commitId=" + commit;
    }

    void explainRefChange() {
        browser.navigate("about:blank");
        browser.navigateWithStartupScript(base + "/blob/" + commit + "/" + ENCODED + "/Read%20me.md", """
                const realFetch = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await realFetch(...args);
                    const url = new URL(response.url);
                    if (response.ok && url.pathname.endsWith('/file') && url.searchParams.get('path')?.endsWith('/Read me.md')) {
                        window.checkedFileRead = true;
                        return new Response(JSON.stringify({
                            type: 'urn:magrathea-git:problem:concurrent-change',
                            status: 409, title: 'Untrusted title',
                            detail: 'Unexpected internal pathname /fixture/private-hosted-pack',
                        }), { status: 409, headers: { 'Content-Type': 'application/problem+json' } });
                    }
                    return response;
                };
                """);
        browser.waitForText("Repository refs changed during the read.");
        require(Boolean.TRUE.equals(browser.evaluate("""
                window.checkedFileRead === true
                  && !document.querySelector('.repository-blob-detail [data-download-file], .repository-blob-detail pre')
                  && !document.body.textContent.includes('/fixture/private-hosted-pack')
                  && !document.body.textContent.includes('Untrusted title')
                """)), "The conflict rendered stale bytes or untrusted problem text");
        browser.waitForExpression("!!" + RETRY, "File conflict offers retry");
    }

    void revokedReadRetry() {
        String target = String.valueOf(browser.evaluate("location.href"));
        var checkpoint = browser.markObservations();
        pressRetry();
        browser.waitForText("You do not have read access to this file.");
        require(target.equals(browser.evaluate("location.href"))
                        && browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.pathAndQuery().contains("/file?")
                            && response.status() == 403)
                        && Boolean.TRUE.equals(browser.evaluate("!" + RETRY + " && !document.querySelector("
                            + "'.repository-blob-detail [data-download-file], .repository-blob-detail pre')")),
                "Retry did not reauthorize the file or left a content action after revocation");
    }

    private void pressRetry() {
        browser.waitForExpression("!!" + RETRY, "Repository read retry action");
        browser.evaluate(RETRY + ".focus()");
        browser.pressEnter();
    }

    void pages() throws Exception {
        var response = steps.get(treeApi("large", commit));
        require(response.statusCode() == 200, "First directory page is unavailable");
        continuation = JsonMapper.builder().build().readTree(response.body()).path("page").path("nextCursor").asText();
        require(!continuation.isBlank(), "The full first window did not advertise a continuation");

        browser.navigate(directory("large"));
        String next = "document.querySelector('[data-directory-next]')";
        String previous = "document.querySelector('[data-directory-previous]')";
        browser.waitForExpression("!!" + next, "Next directory page");
        checkNames(browser, "large", 64);
        secondPage = String.valueOf(browser.evaluate(next + ".href"));
        browser.physicalClick(next, "Next directory page");
        checkWindow(browser, 64);
        browser.physicalClick(next, "Final directory page");
        checkWindow(browser, 128);
        require(Boolean.TRUE.equals(browser.evaluate("!" + next)), "Final window links past the end");
        browser.physicalClick(previous, "Previous directory page");
        checkWindow(browser, 64);
        browser.evaluate("history.back()");
        checkWindow(browser, 128);
    }

    private void checkWindow(ReqWeb003CdpBrowser b, int skip) throws Exception {
        int count = Math.min(64, 135 - skip);
        String git = steps.runAt(List.of("git", "ls-tree", "--name-only", commit + ":large"), Map.of(), seed);
        String expected = String.join("\n", git.lines().skip(skip).limit(64).toList());
        b.waitForExpression("document.querySelectorAll('#repository-files [data-entry-name]').length===" + count
                + " && !!" + entry("large/file-%03d.txt".formatted(skip + 1)), "Directory window after " + skip + " entries");
        require(expected.equals(b.evaluate(names())), "Directory window disagrees with native Git");
    }

    void reopenPage() throws Exception {
        advance();
        try (var mobile = ReqWeb003CdpBrowser.launch()) {
            mobile.setViewport(390, 844, true);
            mobile.navigate(secondPage);
            checkWindow(mobile, 64);
            mobile.reload();
            checkWindow(mobile, 64);
            require(Boolean.TRUE.equals(mobile.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Directory paging overflows mobile");
        }
    }

    private String treeApi(String path, String oid) {
        return "/api/repositories/" + base.substring(base.lastIndexOf('/') + 1) + "/tree?commitId=" + oid + "&path=" + path;
    }

    void rootPageAndInvalidCursors() throws Exception {
        var root = treeApi("", advanced);
        for (String path : List.of(treeApi("empty", commit), treeApi("large", advanced), root)) {
            require(steps.get(path + "&cursor=" + continuation).statusCode() == 400, "A cursor accepted a different tree scope");
        }
        require(steps.get(treeApi("large", commit) + "&cursor=").statusCode() == 400, "Empty cursor accepted");
        require(steps.get(treeApi("large", commit) + "&cursor=" + continuation + "&cursor=" + continuation).statusCode() == 400,
                "Ambiguous cursor accepted");
        browser.navigate(base + "/code");
        browser.waitForExpression("!!document.querySelector('[data-browse-root-tree]')", "Browse the large root directory");
        browser.physicalClick("document.querySelector('[data-browse-root-tree]')", "Browse root");
        browser.waitForExpression("!!document.querySelector('[data-directory-next]')", "Page the root directory");
        browser.physicalClick("document.querySelector('[data-directory-next]')", "Next root directory window");
        browser.waitForExpression("!!" + entry("replacement.txt"), "Last root entry appears on page two");
    }

    void deniedPage() throws Exception {
        var response = steps.get(treeApi("large", commit) + "&cursor=" + continuation);
        require(response.statusCode() == 403 || response.statusCode() == 404, "A revoked read returned a directory page");
        browser.navigate(secondPage);
        browser.waitForText("Repository unavailable");
        require("".equals(browser.evaluate(names())), "A revoked directory continuation showed entries");
    }

    private String searchApi(String term) {
        return "/api/repositories/" + base.substring(base.lastIndexOf('/') + 1) + "/file-search?commitId=" + commit
                + "&q=" + java.net.URLEncoder.encode(term, StandardCharsets.UTF_8);
    }

    void findFile() throws Exception {
        browser.setViewport(1440, 900, false);
        browser.navigate("about:blank");
        browser.navigate(base + "/code");
        browser.waitForExpression("!!document.querySelector('[data-root-entry=\"docs\"]')", "Root tree loaded");
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-go-to-file][href]')")),
                "A readable selected commit did not offer file search");
        browser.physicalClick("document.querySelector('[data-go-to-file]')", "Go to file");
        String field = "document.querySelector('#file-search-term')";
        browser.waitForExpression("!!" + field, "File search field");
        browser.evaluate(field + ".value='API # È/READ ME';" + field + ".focus()");
        browser.pressEnter();
        String result = "document.querySelector('[data-file-search-result]')";
        browser.waitForExpression("!!" + result, "Matching nested file");
        finderLocation = String.valueOf(browser.evaluate("location.href"));
        require(finderLocation.contains(commit), "Search location lost the selected commit");
        String expected = steps.runAt(List.of("git", "-c", "core.quotepath=false", "ls-tree", "-r", "--name-only", commit), Map.of(), seed)
                .lines().filter(path -> path.toLowerCase(java.util.Locale.ROOT).contains("api # è/read me")).findFirst().orElseThrow();
        require(expected.equals(browser.evaluate(result + ".textContent")), "Search path differs from native Git");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-file-search-result]').length===1")),
                "The literal ordinary file query did not return exactly one match");
        browser.evaluate(field + ".focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement === " + result)), "Arrow Down did not focus the first file");
        browser.pressEnter();
        browser.waitForText("Original nested content");
        browser.evaluate("history.back()");
        browser.waitForExpression("!!" + result, "Back restores the search");
    }

    void reopenFinder() throws Exception {
        advance();
        try (var mobile = ReqWeb003CdpBrowser.launch()) {
            mobile.setViewport(390, 844, true);
            mobile.navigate(base + "/revision/" + commit + "/code");
            mobile.waitForExpression("!!document.querySelector('.file-finder-compact[data-go-to-file]')", "Mobile Go to file action");
            mobile.physicalClick("document.querySelector('.file-finder-compact[data-go-to-file]')", "Go to file on mobile");
            mobile.waitForExpression("!!document.querySelector('#file-search-term')", "Mobile file finder opened");
            mobile.navigate(finderLocation);
            mobile.waitForExpression("document.querySelector('[data-file-search-result]')?.textContent === 'docs/api # è/Read me.md'", "Pinned file on mobile");
            require(Boolean.TRUE.equals(mobile.evaluate("document.documentElement.scrollWidth<=innerWidth")), "Search results overflow mobile");
            mobile.screenshot(Path.of("/tmp/magrathea-web068-mobile.png"));
        }
    }

    void finderLimits() throws Exception {
        var many = steps.get(searchApi("file-"));
        var mapper = JsonMapper.builder().build();
        var body = mapper.readTree(many.body());
        require(many.statusCode() == 200 && body.path("paths").size() == 50
                && body.path("status").asText().equals("MORE_MATCHES") && body.path("nextPage").asInt() == 2,
                "Search did not report a bounded first page and its proven continuation");
        var none = mapper.readTree(steps.get(searchApi("does-not-exist")).body());
        require(none.path("status").asText().equals("COMPLETE") && none.path("paths").isEmpty(), "No-match state is incorrect");
        var directory = mapper.readTree(steps.get(searchApi("empty")).body());
        require(directory.path("status").asText().equals("COMPLETE") && directory.path("paths").isEmpty(),
                "The empty directory was presented as a file search match");
        browser.navigate(finderLocation.substring(0, finderLocation.lastIndexOf("/q/")) + "/q/does-not-exist");
        browser.waitForText("No matching files.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-search-result]')")), "Empty search retained previous matches");

        try (var source = new FileRepositoryBuilder().setGitDir(seed.toFile()).setBare().build();
                var objects = source.newObjectInserter()) {
            var blob = objects.insert(Constants.OBJ_BLOB, new byte[0]);
            var wide = new TreeFormatter();
            for (int n = 0; n < 10_020; n++) wide.append("entry-%05d.txt".formatted(n), FileMode.REGULAR_FILE, blob);
            var builder = new CommitBuilder();
            var actor = new PersonIdent("Operator", "operator@example.test");
            builder.setAuthor(actor);
            builder.setCommitter(actor);
            builder.setTreeId(objects.insert(wide));
            builder.setParentId(org.eclipse.jgit.lib.ObjectId.fromString(advanced));
            builder.setMessage("Directory that exceeds the search budget");
            var oversized = objects.insert(builder).name();
            objects.flush();
            updateMain(oversized);
            var limited = mapper.readTree(steps.get(searchApi("does-not-exist").replace(commit, oversized)).body());
            require(limited.path("status").asText().equals("WORK_LIMIT") && limited.path("paths").isEmpty(),
                    "Search called an incomplete scan an exhaustive no-match result");
            var selection = searchApi("entry-").replace(commit, oversized);
            var partial = mapper.readTree(steps.get(selection).body());
            require(partial.path("status").asText().equals("WORK_LIMIT") && partial.path("paths").size() == 50
                            && !partial.has("nextPage"), "An incomplete ranking may show a first preview without a continuation");
            var unavailable = steps.get(selection + "&page=2");
            require(unavailable.statusCode() == 404 && !mapper.readTree(unavailable.body()).has("paths"),
                    "An incomplete ranking must withhold its later paths");
        }
    }

    void invalidFinderRequests() throws Exception {
        for (String path : List.of(searchApi(""), searchApi("a".repeat(129)), searchApi("read") + "&q=two",
                searchApi("read").replace("commitId=" + commit + "&", ""), searchApi("read") + "&ref=main")) {
            require(steps.get(path).statusCode() == 400, "Invalid search did not fail closed");
        }
    }

    void deniedFinder() throws Exception {
        var response = steps.get(searchApi("read"));
        require(response.statusCode() == 403 || response.statusCode() == 404, "Denied search returned matches");
        browser.navigate("about:blank");
        browser.navigate(finderLocation);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-search-result]')")), "Denied page retained results");
    }

    void retryFileSearch() throws Exception {
        browser.navigate(base + "/file-search/" + commit + "/q/file-");
        browser.waitForText("Showing 50 matches.");
        advance();
        String query = RETAINED_SEARCH_TERM;
        String failedRead = failFileSearch(query);
        String location = (String) browser.evaluate("location.href");
        Object history = browser.evaluate("history.length");
        browser.evaluate("window.finderDocumentMarker = true");
        var checkpoint = browser.markObservations();
        activateControl(SEARCH_RETRY);
        browser.waitForExpression("document.activeElement===" + SEARCH_FIELD + " && !!" + SEARCH_RESULT,
                "Search field focused with the recovered result available");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + SEARCH_RESULT)),
                "Recovered result was unreachable from the search field");
        require(query.equals(browser.evaluate(SEARCH_FIELD + ".value"))
                        && (PATH + "/Read me.md").equals(browser.evaluate(SEARCH_RESULT + ".textContent"))
                        && location.contains(commit) && location.equals(browser.evaluate("location.href"))
                        && history.equals(browser.evaluate("history.length"))
                        && Boolean.TRUE.equals(browser.evaluate("window.finderDocumentMarker===true"))
                        && browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 200
                        && failedRead.equals(response.pathAndQuery())),
                "Retry changed the saved search or returned files from a different commit");
    }

    void supersedeFileSearchRetry() throws Exception {
        failFileSearch("Read me");
        browser.evaluate("""
                const searchFetch = window.fetch.bind(window);
                const delayedSearch = new Promise(resolve => { window.releaseSearch = resolve; });
                window.fetch = async (...args) => {
                    const response = await searchFetch(...args);
                    const url = new URL(response.url);
                    if (response.ok && url.pathname.endsWith('/file-search') && url.searchParams.get('q') === 'Read me') {
                        window.retrySearchPending = true;
                        await delayedSearch;
                        window.retrySearchReleased = true;
                    }
                    return response;
                };
                """);
        activateControl(SEARCH_RETRY);
        browser.waitForExpression("window.retrySearchPending===true", "Held successful search retry");
        submitFileSearch("does-not-exist");
        browser.waitForText("No matching files.");
        String location = (String) browser.evaluate("location.href");
        browser.evaluate("window.releaseSearch()");
        browser.waitForExpression("window.retrySearchReleased===true", "Old retry released");
        browser.evaluate("new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))");
        require(location.equals(browser.evaluate("location.href"))
                        && "does-not-exist".equals(browser.evaluate(SEARCH_FIELD + ".value"))
                        && Boolean.TRUE.equals(browser.evaluate("!" + SEARCH_RESULT + " && !" + SEARCH_RETRY
                        + " && document.body.innerText.includes('No matching files.')")),
                "Late retry replaced an exhaustive empty search");
    }

    void prepareDeniedFileSearchRetry() throws Exception { failFileSearch(RETAINED_SEARCH_TERM); }

    void checkDeniedFileSearchRetry() {
        var checkpoint = browser.markObservations();
        activateControl(SEARCH_RETRY);
        browser.waitForText("You do not have read access to search files in this repository.");
        require(RETAINED_SEARCH_TERM.equals(browser.evaluate(SEARCH_FIELD + ".value"))
                        && Boolean.TRUE.equals(browser.evaluate("!" + SEARCH_RESULT + " && !" + SEARCH_RETRY))
                        && browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 403
                        && response.pathAndQuery().contains("/file-search?")), "A revoked search retained filenames or a retry action");
    }

    void recoverUnexpectedFileSearch(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        var recovery = fileSearchRecovery();
        String request = failUnexpectedFileSearch(recovery, catalog);
        advance();
        var reads = recovery.recover(request, SEARCH_FIELD);
        browser.waitForExpression("!!" + SEARCH_RESULT, "The original file result is visible");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + SEARCH_RESULT))
                && RETAINED_SEARCH_TERM.equals(browser.evaluate(SEARCH_FIELD + ".value"))
                && (PATH + "/Read me.md").equals(browser.evaluate(SEARCH_RESULT + ".textContent"))
                && reads.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "The retry must preserve the original term, revision, exact file and keyboard navigation");
        recovery.requireClearedReference(SEARCH_REFERENCE);
    }

    void denyUnexpectedFileSearch(Path catalog) throws Exception {
        var recovery = fileSearchRecovery();
        failUnexpectedFileSearch(recovery, catalog);
        steps.removeCurrentRepositoryReadGrant();
        checkDeniedFileSearchRetry();
        recovery.requireClearedReference(SEARCH_REFERENCE);
    }

    private String failUnexpectedFileSearch(RepositoryReadRecovery recovery, Path catalog) throws Exception {
        String location = base + "/file-search/" + commit + "/q/";
        browser.navigate(location + "file-");
        browser.waitForText("Showing 50 matches.");
        String request = searchApi(RETAINED_SEARCH_TERM).replace("+", "%20");
        String term = request.substring(request.lastIndexOf("&q=") + 3);
        recovery.failInternalRead(location + term, () -> submitFileSearch(RETAINED_SEARCH_TERM),
                request, catalog, SEARCH_REFERENCE, null);
        return request;
    }

    private RepositoryReadRecovery fileSearchRecovery() {
        return new RepositoryReadRecovery(browser, hosted, ".file-finder", "/file-search",
                "[data-file-search-result]", "[data-file-search-retry]");
    }

    private String failFileSearch(String query) throws Exception {
        Path offline = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, offline);
        try {
            var checkpoint = browser.markObservations();
            submitFileSearch(query);
            browser.waitForExpression("!!" + SEARCH_FIELD + " && /File search unavailable|Git storage is temporarily unavailable/.test("
                    + "document.querySelector('.file-finder [role=status]')?.textContent)", "File search reaches its failure state");
            var searchResponses = browser.observationsSince(checkpoint).responses();
            var failed = searchResponses.stream()
                    .filter(response -> response.status() == 503 && response.pathAndQuery().contains("/file-search?"))
                    .findFirst().orElseThrow(() -> new AssertionError("File search did not receive a real storage failure: " + searchResponses));
            require(Boolean.TRUE.equals(browser.evaluate("document.body.innerText.includes('Git storage is temporarily unavailable.')"
                            + " && !!" + SEARCH_RETRY + " && !" + SEARCH_RESULT))
                            && query.equals(browser.evaluate(SEARCH_FIELD + ".value")),
                    "Storage failure did not explain the outcome, preserve the query and offer a safe retry");
            return failed.pathAndQuery();
        } finally {
            Files.move(offline, hosted);
        }
    }

    private void submitFileSearch(String query) {
        browser.evaluate(SEARCH_FIELD + ".value=" + JsonMapper.builder().build().writeValueAsString(query));
        activateControl(SEARCH_FIELD);
    }

    private String fileTreeLocation() { return base + "/file-tree/" + commit; }

    private static String treeItem(String path) {
        return "document.querySelector('[data-file-tree-path=\"" + path + "\"]')";
    }

    void retryFileTreeRoot() throws Exception {
        var failed = fileTreeStorageFailure(() -> browser.navigate(fileTreeLocation()));
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-tree-path]') && "
                        + FILE_TREE_RETRY + ".tabIndex===0")), "An unavailable root retained entries or had no keyboard stop");
        var checkpoint = browser.markObservations();
        activateControl(FILE_TREE_RETRY);
        browser.waitForExpression("document.activeElement===" + treeItem("docs"), "Focus on the recovered root entry");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 200
                && failed.equals(response.pathAndQuery())), "Root retry did not request the same pinned window");
    }

    void retryFileTreeContinuation() throws Exception {
        browser.evaluate(treeItem("docs") + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("!!" + treeItem(PATH), "Unrelated expanded directory");
        browser.evaluate(treeItem("large") + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("!!" + FILE_TREE_NEXT, "The first directory continuation");
        var history = browser.evaluate("history.length");
        var failed = fileTreeStorageFailure(() -> activateControl(FILE_TREE_NEXT));
        require(failed.contains("path=large") && failed.contains("cursor=")
                        && Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + FILE_TREE_RETRY
                        + " && !!" + treeItem(PATH) + " && !" + treeItem("large/file-064.txt")
                        + " && " + treeItem("large") + ".getAttribute('aria-expanded')==='true'")),
                "Failed continuation lost its folder or exposed the previous page");
        var checkpoint = browser.markObservations();
        activateControl(FILE_TREE_RETRY);
        browser.waitForExpression("document.activeElement===" + treeItem("large/file-065.txt"), "Focus on the recovered continuation");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 200
                        && failed.equals(response.pathAndQuery())) && fileTreeLocation().equals(browser.evaluate("location.href"))
                        && history.equals(browser.evaluate("history.length"))
                        && Boolean.TRUE.equals(browser.evaluate("!!" + treeItem(PATH) + " && !" + FILE_TREE_RETRY)),
                "Retry replaced a sibling, changed the browser location or requested a different window");
    }

    void prepareDeniedFileTreeRetry() throws Exception {
        fileTreeStorageFailure(() -> activateControl(FILE_TREE_NEXT));
        holdPendingFileTreeRead();
    }

    void recoverUnexpectedFileTreeRoot(Path catalog) throws Exception {
        browser.setViewport(1440, 900, false);
        browser.navigate(base + "/revision/" + commit + "/code");
        String open = "document.querySelector('[data-open-file-tree]')";
        browser.waitForExpression("!!" + open, "Code advertises the expandable tree for the captured revision");
        var recovery = fileTreeRecovery("[data-file-tree-path]");
        String request = treeRead("");
        recovery.failInternalRead(fileTreeLocation(), () -> browser.keyboardActivate(open, "Open File tree"),
                request, catalog, FILE_TREE_REFERENCE, null);
        browser.waitForExpression(FILE_TREE_RETRY + "?.tabIndex===0", "The root retry is the tree's keyboard stop");
        recovery.recover(request, treeItem("docs"));
        recovery.requireClearedReference(FILE_TREE_REFERENCE);
    }

    void recoverUnexpectedFileTreeContinuation(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        browser.evaluate(treeItem("docs") + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("!!" + treeItem(PATH), "The unrelated folder stays open");
        browser.evaluate(treeItem("large") + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("!!" + FILE_TREE_NEXT, "The folder offers its next window");
        String rootRead = treeRead("large");
        continuation = nextTreeCursor(rootRead);
        var recovery = fileTreeRecovery("[data-file-tree-path=\"large/file-064.txt\"]");
        String request = rootRead + "&cursor=" + continuation;
        failUnexpectedFolderRead(recovery, catalog, request);
        require(Boolean.TRUE.equals(browser.evaluate("!!" + treeItem(PATH) + " && document.activeElement===" + FILE_TREE_RETRY)),
                "An unexpected folder error displaced a sibling or failed to focus the retry");
        copyFileTreeReference();
        var reads = recovery.recover(request, treeItem("large/file-065.txt"));
        require(reads.requests().stream().allMatch(read -> request.equals(read.pathAndQuery()))
                        && Boolean.TRUE.equals(browser.evaluate("!!" + treeItem(PATH))),
                "Recovering the failed folder read must preserve its open sibling");
        recovery.requireClearedReference(FILE_TREE_REFERENCE);
    }

    void denyUnexpectedFileTreeRetry(Path catalog) throws Exception {
        String directory = treeRead("large");
        String next = nextTreeCursor(directory + "&cursor=" + continuation);
        var recovery = fileTreeRecovery("[data-file-tree-path=\"large/file-128.txt\"]");
        failUnexpectedFolderRead(recovery, catalog, directory + "&cursor=" + next);
        holdPendingFileTreeRead();
        steps.removeCurrentRepositoryReadGrant();
        checkDeniedFileTreeRetry();
        recovery.requireClearedReference(FILE_TREE_REFERENCE);
    }

    private void failUnexpectedFolderRead(RepositoryReadRecovery recovery, Path catalog, String request) throws Exception {
        recovery.failInternalRead(fileTreeLocation(), () -> activateControl(FILE_TREE_NEXT), request, catalog, FILE_TREE_REFERENCE, null);
    }

    private String nextTreeCursor(String request) throws Exception {
        var response = steps.get(request);
        require(response.statusCode() == 200, "The fixture could not read its directory continuation");
        String cursor = JsonMapper.builder().build().readTree(response.body()).path("page").path("nextCursor").asText();
        require(!cursor.isBlank(), "The directory fixture has no next cursor");
        return cursor;
    }

    private RepositoryReadRecovery fileTreeRecovery(String artifacts) {
        return new RepositoryReadRecovery(browser, hosted, ".file-tree", "/tree", artifacts,
                ".file-tree-list > li:has(> [data-file-tree-retry])");
    }

    private void copyFileTreeReference() {
        var url = URI.create(base);
        browser.allowClipboard(url.getScheme() + "://" + url.getAuthority());
        String copy = "document.querySelector('" + FILE_TREE_REFERENCE + " button')";
        String reference = "document.querySelector('" + FILE_TREE_REFERENCE + " code').textContent";
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.waitForExpression("document.activeElement===" + copy + " && " + copy + ".tabIndex===0",
                "The tree keyboard navigation reaches Copy reference");
        browser.pressEnter();
        browser.waitForText("Copied");
        require(browser.evaluate(reference).equals(browser.evaluate("navigator.clipboard.readText()")),
                "Clipboard value differs from the logged tree reference");
        browser.pressKey("ArrowUp", "ArrowUp", 38);
        browser.waitForExpression("document.activeElement===" + FILE_TREE_RETRY,
                "The tree returns to the same scoped retry control");
    }

    private void holdPendingFileTreeRead() {
        browser.evaluate("""
                const fileTreeRead = window.fetch.bind(window);
                const pendingChild = new Promise(resolve => { window.releasePendingChild = resolve; });
                window.fetch = async (...args) => {
                    const response = await fileTreeRead(...args);
                    const url = new URL(response.url);
                    if (response.ok && url.pathname.endsWith('/tree') && url.searchParams.get('path') === '%s') {
                        args[1]?.signal?.addEventListener('abort', () => { window.childReadCancelled = true; });
                        window.childReadPending = true;
                        await pendingChild;
                        window.childReadReleased = true;
                    }
                    return response;
                };
                """.formatted(PATH));
        browser.evaluate(treeItem(PATH) + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("window.childReadPending===true", "An authorized child reply held before revocation");
    }

    void checkDeniedFileTreeRetry() {
        var checkpoint = browser.markObservations();
        activateControl(FILE_TREE_RETRY);
        browser.waitForText("You do not have read access to this directory.");
        browser.waitForExpression("window.childReadCancelled===true", "Outstanding child read cancelled");
        browser.evaluate("window.releasePendingChild()");
        browser.waitForExpression("window.childReadReleased===true", "Held reply released after cancellation");
        browser.evaluate("new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(response -> response.status() == 403
                        && response.pathAndQuery().contains("path=large"))
                        && Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-tree-path], [data-file-tree-retry]')")),
                "A newly denied file tree retained previous filenames or retry controls");
    }

    private String fileTreeStorageFailure(Runnable read) throws Exception {
        Path offline = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, offline);
        try {
            var checkpoint = browser.markObservations();
            read.run();
            browser.waitForText("Git storage is temporarily unavailable.");
            browser.waitForExpression("!!" + FILE_TREE_RETRY, "Retry for the failed file tree window");
            return browser.observationsSince(checkpoint).responses().stream()
                    .filter(response -> response.status() == 503 && response.pathAndQuery().contains("/tree?"))
                    .findFirst().orElseThrow(() -> new AssertionError("Expected storage failure from the real tree endpoint"))
                    .pathAndQuery();
        } finally {
            Files.move(offline, hosted);
        }
    }

    private void activateControl(String control) {
        browser.waitForExpression("!!" + control, "Keyboard target");
        browser.evaluate(control + ".focus()");
        browser.pressEnter();
    }

    void expandFileTree() {
        browser.setViewport(1440, 900, false);
        browser.navigate("about:blank");
        browser.navigate(base + "/code");
        browser.waitForExpression("!!document.querySelector('[data-root-entry=\"docs\"]')", "Root Code listing");
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-open-file-tree][href]')")),
                "The selected commit did not offer a file tree");
        var before = browser.markObservations();
        browser.physicalClick("document.querySelector('[data-open-file-tree]')", "Open File tree");
        String docs = treeItem("docs");
        String nested = treeItem(PATH);
        browser.waitForExpression("!!" + docs, "Root file tree");
        require(fileTreeLocation().equals(browser.evaluate("location.href")), "File tree lost its selected commit");
        require(browser.observationsSince(before).requests().stream()
                        .noneMatch(request -> request.pathAndQuery().contains("path=docs") || request.pathAndQuery().contains("path=large")),
                "The collapsed tree loaded child paths before expansion");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[role=treeitem][tabindex=\"0\"]').length===1")),
                "File tree exposes multiple tab stops");
        browser.evaluate(docs + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression(docs + ".getAttribute('aria-expanded')==='true' && !!" + nested, "Expand docs on Right Arrow");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + nested)), "Right Arrow did not move to the first child");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("!!" + treeItem(PATH + "/Read me.md"), "Load the selected nested directory");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + treeItem(PATH + "/Read me.md"))),
                "A second Right Arrow did not focus the nested file");
        browser.pressKey("ArrowLeft", "ArrowLeft", 37);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + nested)), "Left Arrow did not return to the parent");
        browser.pressKey("ArrowLeft", "ArrowLeft", 37);
        require(Boolean.TRUE.equals(browser.evaluate(nested + ".getAttribute('aria-expanded')==='false' && !" + treeItem(PATH + "/Read me.md"))),
                "Left Arrow did not collapse the selected folder");
        browser.pressKey("End", "End", 35);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + treeItem("large"))), "End did not reach the last visible entry");
        browser.pressKey("Home", "Home", 36);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + docs)), "Home did not return to the first visible entry");
        browser.pressKey("e", "KeyE", 69);
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + treeItem("empty"))), "Typing did not focus a matching folder");
        browser.pressEnter();
        browser.waitForText("This directory is empty.");
    }

    void collapsePendingTree() throws Exception {
        browser.navigate("about:blank");
        browser.navigateWithStartupScript(fileTreeLocation(), """
                const gate = new Promise(resolve => { window.releaseTree = resolve; });
                const request = window.fetch.bind(window);
                window.fetch = async (...args) => {
                    const response = await request(...args);
                    const url = new URL(response.url);
                    if (!window.treeWaiting && url.pathname.endsWith('/tree') && url.searchParams.get('path') === 'docs') {
                        window.treeWaiting = true;
                        await gate;
                        window.treeReleased = true;
                    }
                    return response;
                };
                """);
        String docs = treeItem("docs");
        browser.waitForExpression("!!" + docs, "Root tree");
        browser.evaluate(docs + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("window.treeWaiting===true", "First directory response held");
        browser.pressKey("ArrowLeft", "ArrowLeft", 37);
        browser.evaluate("window.releaseTree()");
        browser.waitForExpression("window.treeReleased===true", "First response released");
        browser.evaluate("new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r)))");
        require(Boolean.TRUE.equals(browser.evaluate("!" + treeItem(PATH) + " && " + docs + ".getAttribute('aria-expanded')==='false'")),
                "A late response reopened the collapsed folder");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("!!" + treeItem(PATH), "Reopening fetches the current directory page");
        browser.evaluate(treeItem(PATH) + ".focus()");
        browser.pressKey("ArrowRight", "ArrowRight", 39);
        browser.waitForExpression("!!" + treeItem(PATH + "/Read me.md"), "Nested file shown for the screenshot");
        browser.screenshot(Path.of("/tmp/magrathea-web069-desktop.png"));
    }

    void mobileTree() throws Exception {
        advance();
        try (var mobile = ReqWeb003CdpBrowser.launch()) {
            mobile.setViewport(390, 844, true);
            mobile.navigate(fileTreeLocation());
            String large = treeItem("large");
            mobile.waitForExpression("!!" + large, "Original root tree on mobile");
            mobile.physicalClick(large + ".querySelector('[data-folder-label]')", "Expand the large folder");
            String next = "document.querySelector('[data-file-tree-next=\"large\"]')";
            mobile.waitForExpression("!!" + next, "Folder page continuation");
            mobile.physicalClick(next, "Open the next folder page");
            mobile.waitForExpression("!!" + treeItem("large/file-065.txt") + " && !" + treeItem("large/file-064.txt"), "Second folder page");
            mobile.physicalClick(next, "Open the final folder page");
            String first = treeItem("large/file-129.txt");
            mobile.waitForExpression("!!" + first + " && !" + next, "Final folder page");
            var nativePaths = steps.runAt(List.of("git", "ls-tree", "--name-only", commit + ":large"), Map.of(), seed)
                    .lines().skip(128).map(path -> "large/" + path).toList();
            var rendered = mobile.evaluate("[...document.querySelectorAll('[data-file-tree-path^=\"large/\"]')].map(el=>el.dataset.fileTreePath).join(String.fromCharCode(10))");
            require(String.join("\n", nativePaths).equals(rendered), "Mobile tree page differs from Git");
            require(Boolean.TRUE.equals(mobile.evaluate("document.documentElement.scrollWidth<=innerWidth")), "Mobile tree overflows the page");
            mobile.screenshot(Path.of("/tmp/magrathea-web069-mobile.png"));
            mobile.physicalClick(first, "Open a file at the captured commit");
            mobile.waitForText("Original nested content");
        }
    }

    void deniedFileTree() {
        browser.navigate("about:blank");
        browser.navigate(fileTreeLocation());
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-tree-path]')")), "The denied tree exposed filenames");
    }

    void denied() {
        browser.navigate(directory(ENCODED));
        browser.waitForText("Repository unavailable");
        require("".equals(browser.evaluate(names())), "Revoked link retained directory entries");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
