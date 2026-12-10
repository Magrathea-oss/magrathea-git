package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class RepositorySnapshotObjectJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String DIRECTORY = "docs/object-state";
    private static final String FILE = DIRECTORY + "/report.txt";
    private static final String EXCLUDED = DIRECTORY + "/excluded.txt";
    private static final String ROOT_ATTRIBUTES = ".gitattributes";
    private static final String ANCESTOR_ATTRIBUTES = "docs/.gitattributes";
    private static final String LOCAL_ATTRIBUTES = DIRECTORY + "/.gitattributes";
    private static final String ORIGINAL = "Content from the captured object.";
    private static final String ADVANCED = "Content from the advanced branch.";
    private static final String PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String PANEL_TEXT = "Git could not read an object required for this revision.";
    private static final String FILE_PANEL = "[data-repository-read=file]";
    private static final String FILE_RESULTS = "[data-selected-file-commit], .file-blob, [aria-label=\"File actions\"]";
    private static final String TREE_PANEL = "[data-repository-read=tree]";
    private static final String TREE_RESULTS = "[data-root-entry]";
    private static final String RAW_PANEL = ".raw-file";
    private static final String RAW_RETRY = "[data-raw-file-retry]";
    private static final String DOWNLOAD = "document.querySelector('[data-download-file]')";
    private static final String DOWNLOAD_RETRY = "document.querySelector('[data-file-download-retry] button')";
    private static final String RETRY = "[data-read-issue]";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final HttpClient http = HttpClient.newHttpClient();
    private final Path hosted;
    private final Path seed;
    private final String api;
    private final String page;
    private String captured;
    private String advanced;
    private String blob;
    private String tree;
    private String fileRetryRequest;
    private String treeRetryRequest;
    private Path downloads;
    private List<HttpResponse<byte[]>> originalScopedArchives;

    RepositorySnapshotObjectJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path hosted, Path seed) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.seed = seed;
        api = "/api/repositories/" + repository;
        page = origin + "/#/repositories/" + repository;
    }

    void seed() throws Exception {
        Files.createDirectories(seed.resolve(DIRECTORY));
        git(seed, "init", "--initial-branch=main");
        Files.writeString(seed.resolve(FILE), ORIGINAL + "\n");
        git(seed, "add", "--all");
        git(seed, "commit", "-m", "Capture the original file");
        captured = git(seed, "rev-parse", "HEAD");
        blob = git(seed, "rev-parse", captured + ":" + FILE);
        tree = git(seed, "rev-parse", captured + ":" + DIRECTORY);
        fetch("main");
        git(seed, "switch", "-c", "fixture-next");
        Files.writeString(seed.resolve(FILE), ADVANCED + "\n");
        git(seed, "commit", "-am", "Record the other file version");
        advanced = git(seed, "rev-parse", "HEAD");
        fetch("fixture-next");
        require(hostedGit("rev-parse", "refs/heads/main").equals(captured), "Git did not retain the original default");
    }

    void seedArchive() throws Exception {
        Files.createDirectories(seed.resolve(DIRECTORY));
        Files.writeString(seed.resolve(".gitattributes"), "/" + EXCLUDED + " export-ignore\n");
        Files.writeString(seed.resolve(EXCLUDED), "This file is excluded by Git archive.\n");
        seed();
        advanceBranch();
    }

    void seedArchiveAttributeFaults() throws Exception {
        Path selected = Files.createDirectories(seed.resolve(DIRECTORY));
        Path sibling = Files.createDirectories(seed.resolve("sibling"));
        Files.writeString(seed.resolve(".gitattributes"), """
                **/.gitattributes export-ignore
                /docs/object-state/root-only.txt export-ignore
                """);
        Files.writeString(seed.resolve("docs/.gitattributes"), "object-state/ancestor-only.txt export-ignore\n");
        Files.writeString(selected.resolve(".gitattributes"), "local-only.txt export-ignore\n");
        Files.writeString(sibling.resolve(".gitattributes"), "sibling-only.txt export-ignore\n");
        Files.writeString(sibling.resolve("sibling-only.txt"), "Sibling content\n");
        for (String excluded : List.of("root-only.txt", "ancestor-only.txt", "local-only.txt")) {
            Files.writeString(selected.resolve(excluded), "Excluded by " + excluded + "\n");
        }
        seed();
        Files.writeString(seed.resolve(ROOT_ATTRIBUTES), "**/.gitattributes export-ignore\n");
        git(seed, "commit", "-am", "Change the root export rules on the newer branch");
        advanced = git(seed, "rev-parse", "HEAD");
        fetch("fixture-next");
        advanceBranch();
    }

    void checkScopedArchiveAttributes() throws Exception {
        String expected = nativeArchiveMembers(DIRECTORY);
        require(expected.contains(FILE) && !expected.contains(".gitattributes") && !expected.contains("-only.txt")
                && nativeArchiveMembers(advanced, DIRECTORY).contains(DIRECTORY + "/root-only.txt"),
                "The captured and current native archives did not exercise different export rules");
        originalScopedArchives = scopedArchives();
        for (var archive : originalScopedArchives) {
            require(archive.statusCode() == 200, "The captured archive is unavailable");
        }
        try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(originalScopedArchives.get(0).body()));
                var tar = new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(
                        new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(originalScopedArchives.get(1).body())))) {
            var zipPaths = new ArrayList<String>();
            for (var member = zip.getNextEntry(); member != null; member = zip.getNextEntry()) zipPaths.add(member.getName());
            var tarPaths = new ArrayList<String>();
            for (var member = tar.getNextEntry(); member != null; member = tar.getNextEntry()) tarPaths.add(member.getName());
            List<String> files = expected.lines().filter(path -> !path.endsWith("/")).toList();
            require(files.equals(zipPaths.stream().filter(path -> !path.endsWith("/")).toList())
                    && files.equals(tarPaths.stream().filter(path -> !path.endsWith("/")).toList()),
                    "Scoped archive membership differs from native Git");
        }
    }

    void failScopedArchiveAttributes() throws Exception {
        for (var fault : List.of(
                java.util.Map.entry(ROOT_ATTRIBUTES, "root-only.txt"),
                java.util.Map.entry(ANCESTOR_ATTRIBUTES, "ancestor-only.txt"),
                java.util.Map.entry(LOCAL_ATTRIBUTES, "local-only.txt"))) {
            String id = hostedGit("rev-parse", captured + ":" + fault.getKey());
            withoutObject(id, () -> {
                require(nativeArchiveMembers(DIRECTORY).contains(DIRECTORY + "/" + fault.getValue()),
                        "Native Git did not demonstrate the incomplete export");
                for (var endpoint : List.of("/source-archive", "/source-archive-tar-gz")) {
                    var failed = steps.get(api + endpoint + "?commitId=" + captured + "&path=" + DIRECTORY.replace("/", "%2F"));
                    assertUnavailable(failed, id);
                    require(failed.headers().firstValue("Content-Disposition").isEmpty()
                            && failed.headers().firstValue("ETag").isEmpty()
                            && !failed.body().contains(fault.getKey()), "The failure exposed archive metadata or an attributes path");
                }
            });
        }
    }

    Path scopedArchiveAttributeObject() throws Exception {
        return looseObject(hostedGit("rev-parse", captured + ":" + LOCAL_ATTRIBUTES));
    }

    void checkUnrelatedArchiveAttributes() throws Exception {
        var sibling = hostedGit("rev-parse", captured + ":sibling/.gitattributes");
        withoutObject(sibling, this::checkCapturedArchiveBytes);
        checkCapturedArchiveBytes();
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    private List<HttpResponse<byte[]>> scopedArchives() throws Exception {
        var scope = "&path=" + DIRECTORY.replace("/", "%2F");
        return List.of(archive("/source-archive", scope), archive("/source-archive-tar-gz", scope));
    }

    private void checkCapturedArchiveBytes() throws Exception {
        var current = scopedArchives();
        for (int i = 0; i < current.size(); i++) {
            var actual = current.get(i);
            var original = originalScopedArchives.get(i);
            require(actual.statusCode() == 200 && java.util.Arrays.equals(original.body(), actual.body())
                    && actual.headers().firstValue("ETag").equals(original.headers().firstValue("ETag")),
                    "The restored or unrelated attributes state changed the captured archive");
        }
    }

    String capturedCommit() { return captured; }
    String archiveDirectory() { return DIRECTORY; }
    Path requiredArchiveObject() { return looseObject(blob); }

    void checkExcludedArchiveObject() throws Exception {
        var original = archives();
        String excluded = hostedGit("rev-parse", captured + ":" + EXCLUDED);
        String nativeMembers = nativeArchiveMembers("");
        require(!nativeMembers.contains(EXCLUDED) && nativeMembers.contains(FILE), "The native fixture does not exclude the expected file");
        withoutObject(excluded, () -> {
            require(nativeMembers.equals(nativeArchiveMembers("")), "The missing excluded object changed the native archive");
            var missingExcluded = archives();
            for (int index = 0; index < original.size(); index++) {
                var expected = original.get(index);
                var actual = missingExcluded.get(index);
                require(expected.statusCode() == 200 && actual.statusCode() == 200
                        && java.util.Arrays.equals(expected.body(), actual.body())
                        && expected.headers().firstValue("ETag").equals(actual.headers().firstValue("ETag")),
                        "The absent excluded object changed archive bytes or their validator");
            }
        });
    }

    void checkMissingArchiveTree() throws Exception {
        withoutObject(tree, () -> {
            for (var endpoint : List.of("/source-archive", "/source-archive-tar-gz")) {
                var response = steps.get(api + endpoint + "?commitId=" + captured);
                assertUnavailable(response, tree);
                require(response.headers().firstValue("Content-Disposition").isEmpty()
                        && response.headers().firstValue("ETag").isEmpty(),
                        "A missing tree yielded attachment metadata");
            }
        });
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    void denyArchives() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        withoutObject(blob, () -> {
            for (var response : archives()) {
                require(response.statusCode() == 403 && response.headers().firstValue("Content-Disposition").isEmpty()
                        && !new String(response.body(), java.nio.charset.StandardCharsets.UTF_8).contains(PROBLEM),
                        "A denied archive exposed an attachment or reported object availability");
            }
        });
    }

    private List<HttpResponse<byte[]>> archives() throws Exception {
        return List.of(archive("/source-archive", ""),
                archive("/source-archive-tar-gz", "&path=" + DIRECTORY.replace("/", "%2F")));
    }

    private HttpResponse<byte[]> archive(String endpoint, String treeSelection) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(api + endpoint + "?commitId=" + captured + treeSelection))
                .timeout(Duration.ofSeconds(15)).build();
        return http.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private String nativeArchiveMembers(String scope) throws Exception {
        return nativeArchiveMembers(captured, scope);
    }

    private String nativeArchiveMembers(String commit, String scope) throws Exception {
        Path output = seed.resolve("native-fixture.tar");
        try {
            var command = new ArrayList<>(List.of("archive", "--format=tar", "--output=" + output, commit, "--"));
            if (!scope.isEmpty()) command.add(scope);
            hostedGit(command.toArray(String[]::new));
            return steps.runAt(List.of("tar", "-tf", output.toString()), java.util.Map.of(), seed);
        } finally {
            Files.deleteIfExists(output);
        }
    }

    private void fetch(String branch) throws Exception {
        String ref = "refs/heads/" + branch;
        hostedGit("-c", "fetch.unpackLimit=100", "fetch", "--no-auto-maintenance", seed.toUri().toString(), ref + ":" + ref);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void checkInitialRead() throws Exception {
        require(get("/file", captured, DIRECTORY + "/absent.txt").statusCode() == 404
                && get("/tree", captured, DIRECTORY + "/absent").statusCode() == 404
                && get("/file", "1111111111111111111111111111111111111111", FILE).statusCode() == 404,
                "A genuinely absent path or unknown commit did not preserve its concealed 404");
        browser.setViewport(390, 844, true);
        browser.navigate(fileLocation());
        browser.waitForText(ORIGINAL);
    }

    void loseBlobAndAdvance() throws Exception {
        withoutObject(blob, () -> {
            require(hostedGit("ls-tree", captured, "--", FILE).contains(blob),
                    "The captured tree lost the path instead of the blob");
            var checkpoint = browser.markObservations();
            browser.reload();
            assertUnavailable(get("/file", captured, FILE), blob);
            fileRetryRequest = checkPanel(checkpoint, "/file", FILE_PANEL, FILE_RESULTS);
            advanceBranch();
            require(get("/file", advanced, FILE).statusCode() == 200, "The readable newer file was marked unavailable");
        });
    }

    void retryFile() throws Exception {
        fileRecovery().recover(fileRetryRequest, "document.querySelector('" + FILE_PANEL + "')");
        browser.waitForText(ORIGINAL);
        checkWrongObjectType();
        require(hostedGit("rev-parse", "refs/heads/main").equals(advanced)
                && Boolean.TRUE.equals(browser.evaluate("!document.body.innerText.includes(" + JSON.writeValueAsString(ADVANCED) + ")"
                + " && document.querySelector('[data-selected-file-commit]')?.dataset.selectedFileCommit === '" + captured + "'")),
                "Retry followed the moved branch or lost the pinned commit");
    }

    private void checkWrongObjectType() throws Exception {
        Path requiredBlob = looseObject(blob);
        withoutObject(blob, () -> {
            Files.copy(looseObject(tree), requiredBlob);
            try {
                require(hostedGit("cat-file", "-t", blob).equals("tree"),
                        "The fault fixture did not substitute a Git object of the wrong type");
                assertUnavailable(get("/file", captured, FILE), blob);
            } finally {
                Files.delete(requiredBlob);
            }
        });
    }

    void loseTree() throws Exception {
        withoutObject(tree, () -> {
            require(hostedGit("ls-tree", captured, "--", DIRECTORY).contains(tree),
                    "The parent tree lost the directory entry instead of the child object");
            var checkpoint = browser.markObservations();
            browser.navigate(page + "/tree/" + captured + "/" + DIRECTORY);
            assertUnavailable(get("/tree", captured, DIRECTORY), tree);
            treeRetryRequest = checkPanel(checkpoint, "/tree", TREE_PANEL, TREE_RESULTS);
        });
    }

    void retryTree() throws Exception {
        recovery("/tree", TREE_PANEL, TREE_RESULTS).recover(treeRetryRequest, "document.querySelector('" + TREE_PANEL + "')");
        browser.waitForExpression("!!document.querySelector('[data-root-entry=\"" + FILE + "\"]')",
                "Restore the exact nested tree entries");
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    void denyRetry() throws Exception {
        withoutObject(blob, () -> {
            var checkpoint = browser.markObservations();
            browser.navigate(fileLocation());
            checkPanel(checkpoint, "/file", FILE_PANEL, FILE_RESULTS);
        });
        steps.removeCurrentRepositoryReadGrant();
        fileRecovery().denied();
        var denied = get("/file", captured, FILE);
        require(denied.statusCode() == 403 && !denied.body().contains(PROBLEM) && !denied.body().contains(blob),
                "The denied request disclosed object availability");
    }

    void loseRaw() throws Exception {
        browser.setViewport(390, 844, true);
        withoutObject(blob, () -> {
            advanceBranch();
            var checkpoint = browser.markObservations();
            browser.navigate(page + "/raw/" + captured + "/" + FILE);
            assertUnavailable(get("/file-raw", captured, FILE), blob);
            browser.waitForText(PANEL_TEXT);
            require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('" + RAW_RETRY
                    + " button') && !document.querySelector('" + RAW_PANEL + " pre, [data-open-raw-text]')"))
                    && browser.observationsSince(checkpoint).responses().stream().anyMatch(reply ->
                            reply.status() == 503 && fileRequest("/file-raw").equals(reply.pathAndQuery())),
                    "Raw did not retain the captured retry or cleared text");
        });
    }

    void retryRaw() throws Exception {
        var recovery = new RepositoryReadRecovery(browser, hosted, RAW_PANEL, "/file-raw",
                RAW_PANEL + " pre", RAW_RETRY);
        recovery.recover(fileRequest("/file-raw"), "document.querySelector('" + RAW_PANEL + ":has(pre)')");
        var expected = hostedGit("show", captured + ":" + FILE) + "\n";
        require(expected.equals(browser.evaluate("document.querySelector('.raw-file pre')?.textContent"))
                && expected.equals(get("/file-raw", captured, FILE).body()), "Raw retry returned different Git bytes");
    }

    void failDownload() throws Exception {
        browser.navigate(fileLocation());
        browser.waitForExpression("!!" + DOWNLOAD, "Open the download action for the captured file");
        downloads = Files.createTempDirectory(seed.getParent(), "snapshot-object-download-");
        browser.allowDownloads(downloads);
        withoutObject(blob, () -> {
            pressDownload(DOWNLOAD, 503);
            browser.waitForText(PANEL_TEXT);
            browser.waitForExpression("!!" + DOWNLOAD_RETRY, "The unreadable blob offers a download retry");
            requireNoSavedFile();
        });
    }

    void checkDownloadProblem() throws Exception {
        withoutObject(blob, () -> {
            var head = downloadRequest("HEAD", null);
            var range = downloadRequest("GET", "bytes=0-6");
            require(head.statusCode() == 503 && head.body().isEmpty()
                    && head.headers().firstValue("Magrathea-Problem-Type").orElse("").equals(PROBLEM)
                    && head.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                    "The attachment HEAD did not distinctly report unavailable Git content");
            assertUnavailable(range, blob);
            for (var response : List.of(head, range)) {
                for (String header : List.of("Content-Disposition", "Content-Range", "Accept-Ranges", "ETag")) {
                    require(response.headers().firstValue(header).isEmpty(), "The failure exposed attachment metadata: " + header);
                }
            }
        });
    }

    void retryDownload() throws Exception {
        var expected = hostedGit("show", captured + ":" + FILE) + "\n";
        Object history = browser.evaluate("history.length");
        Path saved = downloads.resolve("report.txt");
        pressDownload(DOWNLOAD_RETRY, 200);
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The captured native download completed"),
                "Download retry did not save the original file");
        browser.waitForExpression("!" + DOWNLOAD_RETRY + " && document.activeElement===" + DOWNLOAD,
                "Successful download retry restores keyboard focus");
        require(Files.readString(saved).equals(expected) && fileLocation().equals(browser.evaluate("location.href"))
                && history.equals(browser.evaluate("history.length")), "Download retry followed the advanced branch");
        var range = downloadRequest("GET", "bytes=0-6");
        require(range.statusCode() == 206 && range.body().equals(expected.substring(0, 7))
                && range.headers().firstValue("Content-Range").orElse("").equals("bytes 0-6/" + expected.length()),
                "The recovered range did not match the captured Git blob");
    }

    void denyDownloadRetry() throws Exception {
        failDownload();
        steps.removeCurrentRepositoryReadGrant();
        pressDownload(DOWNLOAD_RETRY, 403);
        browser.waitForText("You do not have read access to this file.");
        browser.waitForExpression("!" + DOWNLOAD_RETRY, "Denied download no longer offers an object retry");
        var denied = downloadRequest("GET", "bytes=0-6");
        require(denied.statusCode() == 403 && !denied.body().contains(PROBLEM) && !denied.body().contains(blob),
                "Denied download disclosed the blob state");
        requireNoSavedFile();
    }

    private void pressDownload(String control, int status) {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(control, "Check the captured download");
        String request = fileRequest("/file-download");
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream().anyMatch(reply ->
                        reply.status() == status && request.equals(reply.pathAndQuery())), "The captured download HEAD returns " + status),
                "Expected response for the captured download HEAD");
        var requests = browser.observationsSince(checkpoint).requests().stream()
                .filter(received -> request.equals(received.pathAndQuery())).toList();
        require(requests.stream().anyMatch(received -> received.method().equals("HEAD") && !received.authorizationPresent())
                && (status == 200 || requests.size() == 1), "The failed HEAD initiated a transfer or lost its captured selection");
    }

    private HttpResponse<String> downloadRequest(String method, String range) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(fileRequest("/file-download"))).timeout(Duration.ofSeconds(10))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (range != null) request.header("Range", range);
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String fileRequest(String endpoint) {
        return api + endpoint + "?commitId=" + captured + "&path=" + FILE.replace("/", "%2F");
    }

    private void requireNoSavedFile() throws Exception {
        try (var files = Files.list(downloads)) {
            require(files.findAny().isEmpty(), "A failed preflight saved a file");
        }
    }

    private void advanceBranch() throws Exception {
        hostedGit("update-ref", "refs/heads/main", advanced, captured);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private void assertUnavailable(HttpResponse<String> response, String missing) {
        require(response.statusCode() == 503, "Expected unavailable Git object but received HTTP " + response.statusCode());
        var problem = JSON.readTree(response.body());
        require(PROBLEM.equals(problem.path("type").asText())
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                && !problem.has("content") && !response.body().contains(missing) && !response.body().contains(hosted.toString()),
                "The required Git object was not reported as a safe snapshot failure: " + response.statusCode() + " " + response.body());
    }

    private String checkPanel(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, String endpoint, String panel, String results) {
        browser.waitForText(PANEL_TEXT);
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('" + panel + " [data-read-issue=snapshot-object-unavailable] button')"
                + " && !document.querySelector(" + JSON.writeValueAsString(results) + ")")),
                "The failed view retained data or suppressed keyboard retry");
        return browser.observationsSince(checkpoint).responses().stream()
                .filter(reply -> reply.status() == 503 && reply.pathAndQuery().startsWith(api + endpoint + "?")
                        && reply.pathAndQuery().contains("commitId=" + captured))
                .findFirst().orElseThrow(() -> new AssertionError("The browser did not read the pinned snapshot")).pathAndQuery();
    }

    private RepositoryReadRecovery fileRecovery() {
        return recovery("/file", FILE_PANEL, FILE_RESULTS);
    }

    private RepositoryReadRecovery recovery(String endpoint, String panel, String results) {
        return new RepositoryReadRecovery(browser, hosted, panel, endpoint, results, RETRY);
    }

    private String fileLocation() { return page + "/blob/" + captured + "/" + FILE; }

    private HttpResponse<String> get(String endpoint, String commit, String path) throws Exception {
        return steps.get(api + endpoint + "?commitId=" + commit + "&path=" + path);
    }

    private void withoutObject(String id, CheckedAction action) throws Exception {
        Path object = looseObject(id);
        Path withheld = seed.resolve("withheld-object");
        Files.move(object, withheld);
        try {
            require(hostedGit("rev-list", "--objects", "--missing=print", captured).lines().anyMatch(("?" + id)::equals),
                    "Native Git did not observe the missing object in the captured revision");
            action.run();
        } finally {
            Files.move(withheld, object);
        }
    }

    private Path looseObject(String id) {
        return hosted.resolve("objects").resolve(id.substring(0, 2)).resolve(id.substring(2));
    }

    private String hostedGit(String... args) throws Exception {
        var command = new ArrayList<>(List.of("--git-dir=" + hosted));
        command.addAll(List.of(args));
        return git(seed, command.toArray(String[]::new));
    }

    private String git(Path directory, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), directory).strip();
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
