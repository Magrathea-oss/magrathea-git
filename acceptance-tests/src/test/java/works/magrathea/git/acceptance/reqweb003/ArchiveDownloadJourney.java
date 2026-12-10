package works.magrathea.git.acceptance.reqweb003;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipInputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import org.springframework.http.ContentDisposition;
import tools.jackson.databind.json.JsonMapper;

final class ArchiveDownloadJourney {
    private static final String DIRECTORY = "samples #1";
    private static final String ACTION = "document.querySelector('[data-download-source-archive]')";
    private static final String TAR_ACTION = "document.querySelector('[data-download-source-tar-gz]')";
    private static final String ANNOTATED_ZIP = tagAction("annotated-source", "zip");
    private static final String LIGHTWEIGHT_TAR = tagAction("lightweight-source", "tar.gz");
    private static final String EXECUTABLE = DIRECTORY + "/nested/run.sh";
    private static final String MODULES_DIRECTORY = "vendor # ü";
    private static final String VISIBLE_GITLINK = MODULES_DIRECTORY + "/pinned module";
    private static final String IGNORED_GITLINK = MODULES_DIRECTORY + "/excluded module";
    private static final String GITLINK_TARGET = "37".repeat(20);
    private static final int SOURCE_BYTES_LIMIT = 32 * 1024 * 1024;
    private final Path work;
    private final Path hosted;
    private final Path seed;
    private final URI origin;
    private final String repository;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient http = HttpClient.newHttpClient();
    private final Map<String, String> filenames = new LinkedHashMap<>();
    private final Map<String, String> tarFilenames = new LinkedHashMap<>();
    private final Map<String, String> archiveValidators = new LinkedHashMap<>();
    private String capturedCommit;
    private String unsafeCommit;
    private String oversizedCommit;
    private String tooManyEntriesCommit;
    private String advancedAttributesCommit;
    private String advancedGitlinkCommit;

    ArchiveDownloadJourney(Path work, Path hosted, URI origin, String repository, ReqWeb003CdpBrowser browser) {
        this.work = work;
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
        this.browser = browser;
        this.seed = work.resolve("archive-seed");
    }

    String capturedCommit() { return capturedCommit; }

    void publish() throws Exception {
        publishSourceHistory();
        Path links = Files.createDirectories(seed.resolve("unsafe").resolve("links"));
        Path names = Files.createDirectories(seed.resolve("unsafe").resolve("names"));
        Files.createSymbolicLink(links.resolve("outside"), Path.of("../../outside"));
        Files.writeString(names.resolve("windows\\escape.txt"), "Unsafe archive entry");
        unsafeCommit = commit("Store archive entries outside the supported extraction contract");
        Files.write(seed.resolve(DIRECTORY).resolve("large.bin"), new byte[SOURCE_BYTES_LIMIT + 1]);
        oversizedCommit = commit("Exceed the uncompressed archive budget");
        Path hugeTree = Files.createDirectory(seed.resolve("many-entries"));
        for (int entry = 0; entry < 4097; entry++) {
            Files.createFile(hugeTree.resolve("entry-" + entry));
        }
        tooManyEntriesCommit = commit("Exceed the archive entry budget");
        fetchSource(false);
    }

    void publishAttributes() throws Exception {
        Files.createDirectory(seed);
        git("init", "-b", "main");
        Path docs = Files.createDirectory(seed.resolve("docs"));
        Path internal = Files.createDirectories(docs.resolve("internal/deep"));
        Files.writeString(seed.resolve(".gitattributes"), """
                *.skip export-ignore
                docs/internal/ export-ignore
                docs/custom.txt export-ignore=set
                "docs/hidden space.txt" export-ignore
                /docs/version.txt export-subst
                """);
        Files.writeString(docs.resolve(".gitattributes"), """
                keep.skip -export-ignore
                local.txt export-ignore
                """);
        Files.writeString(seed.resolve("private.skip"), "Private root file");
        Files.writeString(docs.resolve("keep.skip"), "Nested override");
        Files.writeString(docs.resolve("custom.txt"), "A custom value does not set the attribute");
        Files.writeString(docs.resolve("local.txt"), "Nested exclusion");
        Files.writeString(docs.resolve("hidden space.txt"), "Quoted native attribute");
        Files.writeString(docs.resolve("version.txt"), "version=$Format:%H$\n");
        Files.writeString(internal.resolve("payload.txt"), "Ignored by its ancestor");
        Files.createSymbolicLink(internal.resolve("ignored-link"), Path.of("../.."));
        capturedCommit = commit("Capture pinned export rules");

        Files.writeString(seed.resolve(".gitattributes"), "docs/internal/ export-ignore\n");
        Files.writeString(docs.resolve(".gitattributes"), "keep.skip export-ignore\n");
        advancedAttributesCommit = commit("Advance to a different export selection");
        fetchSource(false);
        Files.writeString(Files.createDirectories(hosted.resolve("info")).resolve("attributes"), "docs/custom.txt export-ignore\n");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void checkAttributes() throws Exception {
        for (var format : List.of("zip", "tar.gz")) {
            compareWithNativeArchive(capturedCommit, "", format);
            compareWithNativeArchive(capturedCommit, "docs", format);
            compareWithNativeArchive(advancedAttributesCommit, "docs", format);
        }
    }

    void publishGitlinks() throws Exception {
        Files.createDirectory(seed);
        git("init", "-b", "main");
        Files.createDirectory(seed.resolve(MODULES_DIRECTORY));
        Files.writeString(seed.resolve(MODULES_DIRECTORY).resolve("about.txt"), "Source at the captured commit\n");
        Files.writeString(seed.resolve(".gitattributes"), "\"/" + IGNORED_GITLINK + "\" export-ignore\n");
        Files.writeString(seed.resolve(".gitmodules"), """
                [submodule "pinned"]
                    path = "%s"
                    url = https://modules.example.test/pinned.git
                [submodule "excluded"]
                    path = "%s"
                    url = https://modules.example.test/excluded.git
                """.formatted(VISIBLE_GITLINK, IGNORED_GITLINK));
        git("add", ".");
        for (String path : List.of(VISIBLE_GITLINK, IGNORED_GITLINK)) {
            git("update-index", "--add", "--cacheinfo", "160000," + GITLINK_TARGET + "," + path);
        }
        git("commit", "-qm", "Record two submodules without importing their target");
        capturedCommit = new String(git("rev-parse", "HEAD"), StandardCharsets.US_ASCII).strip();

        git("--literal-pathspecs", "update-index", "--force-remove", "--", VISIBLE_GITLINK);
        Path replacement = Files.createDirectory(seed.resolve(VISIBLE_GITLINK)).resolve("replacement.txt");
        Files.writeString(replacement, "Content added after the branch advances\n");
        git("--literal-pathspecs", "add", "--", VISIBLE_GITLINK);
        git("commit", "-qm", "Replace the visible submodule with a regular directory");
        advancedGitlinkCommit = new String(git("rev-parse", "HEAD"), StandardCharsets.US_ASCII).strip();
        git("--git-dir=" + hosted, "fetch", "--no-tags", "--no-auto-maintenance", seed.toUri().toString(),
                "refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);

        var targetInventory = new String(git("--git-dir=" + hosted, "cat-file", "--batch-all-objects", "--batch-check=%(objectname)"),
                StandardCharsets.US_ASCII);
        var tree = new String(git("--git-dir=" + hosted, "ls-tree", "-r", capturedCommit), StandardCharsets.UTF_8);
        require(!targetInventory.lines().anyMatch(GITLINK_TARGET::equals)
                        && tree.lines().filter(line -> line.startsWith("160000 commit " + GITLINK_TARGET + "\t")).count() == 2,
                "The native Git fixture must retain both gitlinks while their target is absent");
    }

    void checkGitlinkArchives() throws Exception {
        for (String format : List.of("zip", "tar.gz")) {
            for (String path : List.of("", MODULES_DIRECTORY)) {
                var archive = compareWithNativeArchive(capturedCommit, path, format);
                require(archive.directories().contains(VISIBLE_GITLINK + "/")
                                && !archive.directories().contains(IGNORED_GITLINK + "/")
                                && archive.files().keySet().stream().noneMatch(name -> name.startsWith(VISIBLE_GITLINK + "/")),
                        "The visible submodule must be empty and the excluded submodule must remain outside the archive");
            }
            var advanced = compareWithNativeArchive(advancedGitlinkCommit, MODULES_DIRECTORY, format);
            require(advanced.files().containsKey(VISIBLE_GITLINK + "/replacement.txt"),
                    "The advanced commit must contain a real directory at the old submodule path");
        }
    }

    void saveGitlinkArchives() throws Exception { savePinnedArchives(MODULES_DIRECTORY); }

    void checkGitlinkArchiveRanges() throws Exception { checkResumedArchives(MODULES_DIRECTORY); }

    void revokeGitlinkArchives() throws Exception {
        for (String path : List.of("", MODULES_DIRECTORY)) {
            refused(selection(capturedCommit, path), 403);
            refused(tarSelection(capturedCommit, path), 403);
        }
        revokeArchiveRanges();
    }

    void checkExcludedDirectory() throws Exception {
        for (var format : List.of("zip", "tar.gz")) {
            var archive = compareWithNativeArchive(capturedCommit, "docs/internal/deep", format);
            require(archive.files().isEmpty() && archive.directories().isEmpty(),
                    "An excluded tree must not contribute entries or containers");
        }
    }

    void checkArchiveSubstitution() throws Exception {
        for (var format : List.of("zip", "tar.gz")) {
            var archive = compareWithNativeArchive(capturedCommit, "docs", format);
            require(Arrays.equals(archive.files().get("docs/version.txt"),
                    ("version=" + capturedCommit + "\n").getBytes(StandardCharsets.UTF_8)),
                    "Git must expand the recorded commit in the exported bytes");
        }
    }

    void saveAttributedArchives() throws Exception {
        savePinnedArchives("docs");
    }

    private void savePinnedArchives(String directory) throws Exception {
        for (var format : List.of("zip", "tar.gz")) {
            boolean zip = format.equals("zip");
            String path = zip ? "" : directory;
            String url = zip ? selection(capturedCommit, path) : tarSelection(capturedCommit, path);
            var expected = request(url);
            require(expected.statusCode() == 200, "Expected the pinned archive attachment");
            String filename = ContentDisposition.parse(expected.headers().firstValue("Content-Disposition").orElseThrow()).getFilename();
            Path saved = saveArchive(path, zip ? ACTION : TAR_ACTION, filename, url);
            require(Arrays.equals(Files.readAllBytes(saved), expected.body()),
                    "Browser saved a different attributed archive for " + path);
        }
    }

    void checkAttributeRevocation() throws Exception {
        refused(selection(capturedCommit, ""), 403);
        refused(tarSelection(capturedCommit, ""), 403);
    }

    private ArchiveEntries compareWithNativeArchive(String commit, String path, String format) throws Exception {
        var response = request(format.equals("zip") ? selection(commit, path) : tarSelection(commit, path));
        require(response.statusCode() == 200, "Expected an archive for " + path + " in " + format + ", got " + response.statusCode());
        var actual = archiveEntries(response.body(), format);
        var nativeBytes = path.isEmpty() ? git("archive", "--format=zip", commit)
                : git("--literal-pathspecs", "archive", "--format=zip", commit, "--", path);
        var expected = archiveEntries(nativeBytes, "zip");
        require(actual.directories().equals(expected.directories()), "Archive directory membership differs from Git for " + path);
        require(actual.files().keySet().equals(expected.files().keySet()),
                "Archive file membership differs from Git for " + path + " in " + format + ": " + actual.files().keySet());
        for (var file : expected.files().entrySet()) {
            require(Arrays.equals(actual.files().get(file.getKey()), file.getValue()), "Archive bytes differ from Git for " + file.getKey());
        }
        return actual;
    }

    private static ArchiveEntries archiveEntries(byte[] bytes, String format) throws Exception {
        var files = new LinkedHashMap<String, byte[]>();
        var directories = new HashSet<String>();
        try (var input = new ByteArrayInputStream(bytes)) {
            if (format.equals("zip")) {
                try (var archive = new ZipInputStream(input, StandardCharsets.UTF_8)) {
                    for (var entry = archive.getNextEntry(); entry != null; entry = archive.getNextEntry()) {
                        if (entry.isDirectory()) {
                            require(archive.read() == -1, "A source archive directory must be empty of member data");
                            directories.add(entry.getName());
                        }
                        else files.put(entry.getName(), archive.readAllBytes());
                    }
                }
            } else {
                try (var archive = new TarArchiveInputStream(new GZIPInputStream(input))) {
                    for (var entry = archive.getNextEntry(); entry != null; entry = archive.getNextEntry()) {
                        if (entry.isDirectory()) {
                            require(entry.getSize() == 0, "A source archive directory must have no member data");
                            directories.add(entry.getName());
                        }
                        else files.put(entry.getName(), archive.readAllBytes());
                    }
                }
            }
        }
        return new ArchiveEntries(files, directories);
    }

    private record ArchiveEntries(Map<String, byte[]> files, Set<String> directories) {}

    private void publishSourceHistory() throws Exception {
        Files.createDirectory(seed);
        git("init", "-b", "main");
        Files.writeString(seed.resolve("root.txt"), "Original source\r\n");
        Path nested = Files.createDirectories(seed.resolve(DIRECTORY).resolve("nested"));
        Files.write(seed.resolve(DIRECTORY).resolve("empty.txt"), new byte[0]);
        Files.write(nested.resolve("données #1+.bin"), new byte[] {0, 1, (byte) 255});
        Files.writeString(nested.resolve("é".repeat(70) + ".txt"), "Long UTF-8 source path");
        Files.writeString(seed.resolve(EXECUTABLE), "#!/bin/sh\nexit 0\n");
        Files.setPosixFilePermissions(seed.resolve(EXECUTABLE),
                java.nio.file.attribute.PosixFilePermissions.fromString("rwxr-xr-x"));
        capturedCommit = commit("Capture source tree");
        Files.writeString(seed.resolve("root.txt"), "Replacement on main\n");
        Files.delete(nested.resolve("données #1+.bin"));
        Files.writeString(nested.resolve("replacement.txt"), "main\n");
        commit("Advance main past the selected revision");
    }

    private void fetchSource(boolean includeTags) throws Exception {
        var refs = new ArrayList<>(List.of(new RefSpec("+refs/heads/main:refs/heads/main")));
        if (includeTags) refs.add(new RefSpec("+refs/tags/*:refs/tags/*"));
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var target = new Git(repository)) {
            target.fetch().setRemote(seed.toUri().toString()).setRefSpecs(refs).call();
        }
    }

    void publishTaggedSource() throws Exception {
        publishSourceHistory();
        git("tag", "-a", "annotated-source", "-m", "Archived fixture", capturedCommit);
        git("tag", "lightweight-source", capturedCommit);
        git("tag", "blob-source", capturedCommit + ":root.txt");
        fetchSource(true);
    }

    void openTagInventory() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/tags");
        browser.waitForExpression("document.querySelectorAll('[data-tag-row]').length===3",
                "typed tags from the published Git objects");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-tag-archive]').length===4"
                + " && !!" + ANNOTATED_ZIP + " && !!" + LIGHTWEIGHT_TAR
                + " && !document.querySelector('[data-tag-row=\"refs/tags/blob-source\"] [data-tag-archive]')"
                + " && document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "Commit tags do not offer both source formats without overflow and non-commit actions");
    }

    void moveTags() throws Exception {
        git("tag", "-fa", "annotated-source", "-m", "Moved annotation", "main");
        git("tag", "-f", "lightweight-source", "main");
        fetchSource(true);
        var current = JsonMapper.builder().build().readTree(
                request("/api/repositories/" + repository + "/tags?tagLimit=64").body()).path("tags").path("items");
        String main = new String(git("rev-parse", "main"), StandardCharsets.US_ASCII).trim();
        require(!main.equals(capturedCommit)
                && current.get(0).path("fullPeeledOid").asText().equals(main)
                && current.get(2).path("fullPeeledOid").asText().equals(main),
                "Native Git did not move the annotated and lightweight tag targets");
    }

    void saveTagArchives() throws Exception {
        Path zip = saveTaggedArchive(ANNOTATED_ZIP, selection(capturedCommit, ""));
        checkContents("", Files.readAllBytes(zip));
        Path tar = saveTaggedArchive(LIGHTWEIGHT_TAR, tarSelection(capturedCommit, ""));
        checkTarContents("", tar);
    }

    private Path saveTaggedArchive(String action, String exactUrl) throws Exception {
        var full = request(exactUrl);
        require(full.statusCode() == 200, "Could not obtain the expected source archive from the captured Git commit");
        String filename = ContentDisposition.parse(full.headers().firstValue("Content-Disposition").orElseThrow()).getFilename();
        Path downloads = Files.createTempDirectory(work, "tag-archive-");
        browser.allowDownloads(downloads);
        observeNativeAttachmentUrl();
        var checkpoint = browser.markObservations();
        activateArchive(action);
        Path saved = waitForArchive(downloads, filename);
        require(Arrays.equals(Files.readAllBytes(saved), full.body())
                && (origin + exactUrl).equals(browser.evaluate("window.__selectedArchiveUrl"))
                && browser.observationsSince(checkpoint).requests().stream().anyMatch(request ->
                    request.method().equals("HEAD") && request.pathAndQuery().equals(exactUrl) && !request.authorizationPresent())
                && Boolean.TRUE.equals(browser.evaluate("location.hash.endsWith('/tags')")),
                "The login-free Tags page did not download the exact archived bytes without leaving the list");
        return saved;
    }

    void discardLateTagDownload() {
        observeNativeAttachmentUrl();
        browser.evaluate("""
                (() => {
                  const realFetch = window.fetch.bind(window);
                  window.fetch = async (input, init) => {
                    const response = await realFetch(input, init);
                    if (init?.method === 'HEAD' && new URL(input, location.href).pathname.endsWith('/source-archive')) {
                      window.fetch = realFetch;
                      await new Promise(release => { window.__releaseTagArchive = release; });
                    }
                    return response;
                  };
                })()
                """);
        activateArchive(ANNOTATED_ZIP);
        browser.waitForExpression("typeof window.__releaseTagArchive === 'function'", "the authorized archive HEAD is held");
        browser.evaluate("(() => {const search=document.querySelector('#tag-inventory-term');"
                + "search.focus();search.value='lightweight-source';})()");
        browser.pressEnter();
        browser.waitForExpression("!" + ANNOTATED_ZIP + " && !!" + LIGHTWEIGHT_TAR, "the new tag search result is displayed");
        browser.evaluate("(() => {window.__releaseTagArchive();"
                + "return new Promise(done => requestAnimationFrame(() => requestAnimationFrame(done)));})()");
        require("".equals(browser.evaluate("window.__selectedArchiveUrl")),
                "A superseded Tags selection started a native download");
    }

    void rejectRevokedTagDownload() throws Exception {
        observeNativeAttachmentUrl();
        var checkpoint = browser.markObservations();
        activateArchive(LIGHTWEIGHT_TAR);
        browser.waitForText("Source archive unavailable.");
        var requests = browser.observationsSince(checkpoint);
        require(requests.responses().stream().anyMatch(response -> response.status() == 403
                && response.pathAndQuery().contains("/source-archive-tar-gz?commitId="))
                && "".equals(browser.evaluate("window.__selectedArchiveUrl")),
                "The revoked archive preflight did not prevent the native download");
        refused(tarSelection(capturedCommit, ""), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        browser.waitForExpression("!document.querySelector('[data-tag-archive]')",
                "Tag archive controls removed after revocation");
    }

    private void activateArchive(String action) {
        browser.evaluate(action + ".focus()");
        browser.pressEnter();
    }

    private static String tagAction(String tag, String format) {
        return "document.querySelector('[data-tag-row=\"refs/tags/" + tag + "\"] [data-tag-archive=\"" + format + "\"]')";
    }

    void checkArchives() throws Exception {
        var detail = request("/api/repositories/" + repository);
        var relation = JsonMapper.builder().build().readTree(detail.body()).path("_links")
                .path("urn:magrathea-git:rel:source-archive");
        require(relation.path("templated").asBoolean()
                && (origin + archiveApi() + "{?commitId,path}").equals(relation.path("href").asText()),
                "Authorized repository detail lacks the exact-commit source archive template");
        for (String path : List.of("", DIRECTORY)) {
            var response = request(selection(capturedCommit, path));
            var headers = response.headers();
            require(response.statusCode() == 200
                    && headers.firstValue("Content-Type").orElse("").equals("application/zip")
                    && headers.firstValue("X-Content-Type-Options").orElse("").equals("nosniff")
                    && headers.firstValue("Cache-Control").orElse("").contains("no-store")
                    && headers.firstValueAsLong("Content-Length").orElse(-1) == response.body().length,
                    "Archive response does not describe the complete ZIP attachment");
            var disposition = ContentDisposition.parse(headers.firstValue("Content-Disposition").orElseThrow());
            String filename = disposition.getFilename();
            require(disposition.isAttachment() && filename != null && filename.endsWith(".zip")
                    && !filename.contains("/") && !filename.contains("\\"),
                    "Source ZIP does not have a safe attachment filename");
            filenames.put(path, filename);
            checkContents(path, response.body());
        }
        require(!filenames.get("").equals(filenames.get(DIRECTORY)), "Root and directory have the same filename");
    }

    void saveInBrowser() throws Exception {
        for (String path : List.of("", DIRECTORY)) {
            Path saved = saveArchive(path, ACTION, filenames.get(path));
            checkContents(path, Files.readAllBytes(saved));
        }
    }

    void checkTarArchives() throws Exception {
        var detail = request("/api/repositories/" + repository);
        var links = JsonMapper.builder().build().readTree(detail.body()).path("_links");
        var relation = links.path("urn:magrathea-git:rel:source-archive-tar-gz");
        require(relation.path("templated").asBoolean()
                && (origin + archiveApi() + "-tar-gz{?commitId,path}").equals(relation.path("href").asText()),
                "Authorized repository detail lacks the exact-commit TAR.GZ template");
        require((origin + archiveApi() + "{?commitId,path}").equals(
                links.path("urn:magrathea-git:rel:source-archive").path("href").asText()), "ZIP relation changed");
        for (String path : List.of("", DIRECTORY)) {
            var response = request(tarSelection(capturedCommit, path));
            var headers = response.headers();
            require(response.statusCode() == 200
                    && headers.firstValue("Content-Type").orElse("").equals("application/gzip")
                    && headers.firstValue("Content-Encoding").isEmpty()
                    && headers.firstValue("X-Content-Type-Options").orElse("").equals("nosniff")
                    && headers.firstValue("Cache-Control").orElse("").contains("no-store")
                    && headers.firstValueAsLong("Content-Length").orElse(-1) == response.body().length,
                    "TAR.GZ response did not describe the complete compressed bytes");
            var disposition = ContentDisposition.parse(headers.firstValue("Content-Disposition").orElseThrow());
            String filename = disposition.getFilename();
            require(disposition.isAttachment() && filename != null && filename.endsWith(".tar.gz")
                    && !filename.contains("/") && !filename.contains("\\"), "Unsafe TAR.GZ attachment filename");
            tarFilenames.put(path, filename);
            Path saved = Files.createTempFile(work, "tar-validation-", ".tar.gz");
            Files.write(saved, response.body());
            checkTarContents(path, saved);
        }
        require(!tarFilenames.get("").equals(tarFilenames.get(DIRECTORY)), "Root and directory TAR filenames match");
    }

    void saveTarInBrowser() throws Exception {
        for (String path : List.of("", DIRECTORY)) {
            Path saved = saveArchive(path, TAR_ACTION, tarFilenames.get(path));
            require(Boolean.TRUE.equals(browser.evaluate("!!" + ACTION + " && document.documentElement.scrollWidth <= innerWidth")),
                    "TAR.GZ replaced ZIP or made the Code view overflow");
            checkTarContents(path, saved);
        }
    }

    private Path saveArchive(String path, String action, String filename) throws Exception {
        return saveArchive(path, action, filename, null);
    }

    private Path saveArchive(String path, String action, String filename, String expectedAttachment) throws Exception {
        Path downloads = Files.createTempDirectory(work, "archive-download-");
        boolean desktop = path.isEmpty();
        browser.allowDownloads(downloads);
        browser.setViewport(desktop ? 1440 : 390, desktop ? 900 : 844, !desktop);
        String view = desktop ? "/revision/" + capturedCommit + "/code"
                : "/tree/" + capturedCommit + "/" + encode(path);
        browser.navigate(origin + "/#/repositories/" + repository + view);
        browser.waitForExpression("!!" + action, "Download action for the selected tree");
        if (expectedAttachment != null) observeNativeAttachmentUrl();
        activateArchive(action);
        Path saved = waitForArchive(downloads, filename);
        if (expectedAttachment != null) {
            require((origin + expectedAttachment).equals(browser.evaluate("window.__selectedArchiveUrl"))
                    && browser.requests().stream().anyMatch(request -> request.method().equals("HEAD")
                        && request.pathAndQuery().equals(expectedAttachment) && !request.authorizationPresent()),
                    "The browser did not hand a checked, exact archive URL to its native download manager");
        }
        return saved;
    }

    private void observeNativeAttachmentUrl() {
        browser.evaluate("""
                    (() => {
                      window.__selectedArchiveUrl = '';
                      const previous = HTMLAnchorElement.prototype.click;
                      HTMLAnchorElement.prototype.click = function () {
                        if (this.hasAttribute('download')) {
                          window.__selectedArchiveUrl = this.href;
                          HTMLAnchorElement.prototype.click = previous;
                        }
                        return previous.call(this);
                      };
                    })()
                    """);
    }

    private static Path waitForArchive(Path downloads, String filename) throws InterruptedException {
        Path saved = downloads.resolve(filename);
        long deadline = System.nanoTime() + Duration.ofSeconds(12).toNanos();
        while (!Files.isRegularFile(saved) && System.nanoTime() < deadline) Thread.sleep(25);
        require(Files.isRegularFile(saved), "Chromium did not save the selected source archive");
        return saved;
    }

    private void checkTarContents(String directory, Path saved) throws Exception {
        String prefix = directory.isEmpty() ? "" : directory + "/";
        var expected = Arrays.stream(new String(git("ls-tree", "-r", "--name-only", "-z", capturedCommit),
                StandardCharsets.UTF_8).split("\0")).filter(path -> path.startsWith(prefix)).toList();
        List<String> entries = new String(tar(saved, "--list"), StandardCharsets.UTF_8).lines().toList();
        require(entries.stream().allMatch(path -> path.startsWith(prefix) && !path.startsWith("/") && !path.contains("\\"))
                && entries.stream().filter(path -> !path.endsWith("/")).sorted().toList().equals(expected.stream().sorted().toList()),
                "TAR paths differ from the selected Git tree");
        for (String path : expected) {
            require(Arrays.equals(tar(saved, "--extract", "--to-stdout", "--", path),
                    git("show", capturedCommit + ":" + path)), "TAR contents differ from Git for " + path);
        }
        String modes = new String(tar(saved, "--list", "--verbose"), StandardCharsets.UTF_8);
        require(modes.lines().anyMatch(line -> line.startsWith("-rwxr-xr-x ") && line.endsWith(EXECUTABLE)),
                "TAR did not retain the executable bit");
    }

    private static byte[] tar(Path archive, String... options) throws Exception {
        var args = new ArrayList<>(List.of("tar", "--gzip", "--quoting-style=literal", "--file", archive.toString()));
        args.addAll(List.of(options));
        var builder = new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.INHERIT);
        builder.environment().put("LC_ALL", "C.UTF-8");
        var process = builder.start();
        byte[] output = process.getInputStream().readAllBytes();
        require(process.waitFor() == 0, "Native tar could not decode the attachment");
        return output;
    }

    void rejectInvalidTar() throws Exception {
        refused(tarSelection("main", ""), 404);
        refused(tarSelection(capturedCommit, "../" + DIRECTORY), 404);
        refused(tarSelection(capturedCommit, DIRECTORY) + "&path=other", 400);
        refused(tarSelection(unsafeCommit, "unsafe/links"), 422);
        refused(tarSelection(unsafeCommit, "unsafe/names"), 422);
        refused(tarSelection(oversizedCommit, DIRECTORY), 413);
        refused(tarSelection(tooManyEntriesCommit, "many-entries"), 413);
    }

    void checkTarRevocation() throws Exception {
        refused(tarSelection(capturedCommit, ""), 403);
        refused(tarSelection(capturedCommit, DIRECTORY), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        browser.waitForExpression("!" + TAR_ACTION + " && !" + ACTION, "Archive controls removed after revocation");
    }

    void checkResumedArchives() throws Exception {
        checkResumedArchives(DIRECTORY);
    }

    private void checkResumedArchives(String directory) throws Exception {
        for (String path : List.of("", directory)) {
            for (boolean compressedTar : List.of(false, true)) {
                String url = compressedTar ? tarSelection(capturedCommit, path) : selection(capturedCommit, path);
                var first = transfer(url, "GET", "bytes=0-63", null);
                require(first.statusCode() == 206, "Archive range returned " + first.statusCode() + " instead of 206");
                var full = request(url);
                require(full.statusCode() == 200 && full.headers().firstValue("Accept-Ranges").orElse("").equals("bytes"),
                        "Complete archive did not advertise byte ranges");
                byte[] expected = full.body();
                String digest = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(expected));
                String tag = full.headers().firstValue("ETag").orElse("");
                require(tag.equals("\"sha256-" + digest + "\""), "Strong archive validator did not identify the compressed bytes");
                archiveValidators.put(url, tag);
                compareRange(first, expected, tag, 0, 63);
                var remainder = transfer(url, "GET", "bytes=64-", tag);
                compareRange(remainder, expected, tag, 64, expected.length - 1);
                compareRange(transfer(url, "GET", "bytes=-21", tag), expected, tag, expected.length - 21, expected.length - 1);
                var head = transfer(url, "HEAD", "bytes=64-", tag);
                require(head.statusCode() == 200 && head.body().length == 0
                        && head.headers().firstValue("Accept-Ranges").orElse("").equals("bytes")
                        && head.headers().firstValueAsLong("Content-Length").orElse(-1) == expected.length
                        && head.headers().firstValue("ETag").orElse("").equals(tag)
                        && head.headers().firstValue("Content-Range").isEmpty(), "HEAD did not describe the full selected archive");
                String filename = ContentDisposition.parse(full.headers().firstValue("Content-Disposition").orElseThrow()).getFilename();
                (compressedTar ? tarFilenames : filenames).put(path, filename);
            }
        }
        require(new java.util.HashSet<>(archiveValidators.values()).size() == 4, "Different archive representations share a validator");
    }

    private static void compareRange(HttpResponse<byte[]> response, byte[] expected, String validator, int first, int last) {
        require(response.statusCode() == 206
                && response.headers().firstValue("ETag").orElse("").equals(validator)
                && response.headers().firstValue("Content-Range").orElse("").equals("bytes " + first + "-" + last + "/" + expected.length)
                && response.headers().firstValueAsLong("Content-Length").orElse(-1) == last - first + 1
                && Arrays.equals(response.body(), Arrays.copyOfRange(expected, first, last + 1)), "Archive returned a different byte window");
    }

    void saveNativeArchives() throws Exception {
        String root = selection(capturedCommit, "");
        Path zip = saveArchive("", ACTION, filenames.get(""), root);
        checkContents("", Files.readAllBytes(zip));
        String directory = tarSelection(capturedCommit, DIRECTORY);
        Path tar = saveArchive(DIRECTORY, TAR_ACTION, tarFilenames.get(DIRECTORY), directory);
        checkTarContents(DIRECTORY, tar);
    }

    void checkArchiveRangeFailures() throws Exception {
        String zip = selection(capturedCommit, "");
        String tar = tarSelection(capturedCommit, "");
        for (String url : List.of(zip, tar)) {
            byte[] expected = request(url).body();
            String siblingValidator = archiveValidators.get(url.equals(zip) ? tar : zip);
            var full = transfer(url, "GET", "bytes=21-", siblingValidator);
            require(full.statusCode() == 200 && full.headers().firstValue("Content-Range").isEmpty()
                    && Arrays.equals(full.body(), expected), "A stale validator should return the complete archive");
            for (String range : List.of("bytes=0-1,4-5", "bytes=" + expected.length + "-", "bytes=-0")) {
                var invalid = transfer(url, "GET", range, null);
                require(invalid.statusCode() == 416 && invalid.body().length == 0
                        && invalid.headers().firstValue("Content-Range").orElse("").equals("bytes */" + expected.length)
                        && invalid.headers().firstValue("Content-Disposition").isEmpty(), "Invalid byte range leaked archive data");
            }
            var notModified = conditional(url, archiveValidators.get(url));
            require(notModified.statusCode() == 304 && notModified.body().length == 0
                    && notModified.headers().firstValue("Content-Range").isEmpty(), "Archive precondition must run before selecting a range");
        }
        for (String oversized : List.of(selection(oversizedCommit, DIRECTORY), tarSelection(oversizedCommit, DIRECTORY))) {
            var refused = transfer(oversized, "GET", "bytes=0-21", null);
            require(refused.statusCode() == 413 && refused.headers().firstValue("Content-Disposition").isEmpty()
                    && refused.headers().firstValue("Content-Range").isEmpty(), "Range request bypassed the source archive ceiling");
        }
    }

    void revokeArchiveRanges() throws Exception {
        for (String url : archiveValidators.keySet()) {
            var get = transfer(url, "GET", "bytes=21-", archiveValidators.get(url));
            var head = transfer(url, "HEAD", null, null);
            for (var denied : List.of(get, head, conditional(url, "*"))) {
                require(denied.statusCode() == 403 && denied.headers().firstValue("ETag").isEmpty()
                        && denied.headers().firstValue("Content-Range").isEmpty()
                        && denied.headers().firstValue("Content-Disposition").isEmpty(),
                        "Archive negotiation disclosed metadata after revocation");
            }
        }
    }

    private HttpResponse<byte[]> conditional(String path, String validator) throws Exception {
        return http.send(HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(15))
                .header("Range", "bytes=21-").header("If-None-Match", validator).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private HttpResponse<byte[]> transfer(String path, String method, String range, String ifRange) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(15))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (range != null) request.header("Range", range);
        if (ifRange != null) request.header("If-Range", ifRange);
        return http.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    void rejectInvalid(String foreignRepository) throws Exception {
        refused(selection("main", ""), 404);
        refused(selection(capturedCommit, "missing"), 404);
        refused(selection(capturedCommit, "root.txt"), 404);
        refused(selection(capturedCommit, "../" + DIRECTORY), 404);
        refused(selection(capturedCommit, DIRECTORY) + "&path=other", 400);
        refused(selection(capturedCommit, "") + "&ref=main", 400);
        refused(archiveApi() + "?path=missing", 400);
        refused(selection(capturedCommit, "") + "&commitId=" + capturedCommit, 400);
        refused(selection(capturedCommit, "").replace(repository, UUID.randomUUID().toString()), 403);
        refused(selection(capturedCommit, "").replace(repository, foreignRepository), 404);
        refused(selection(unsafeCommit, "unsafe/links"), 422);
        refused(selection(unsafeCommit, "unsafe/names"), 422);
        refused(selection(oversizedCommit, DIRECTORY), 413);
        refused(selection(tooManyEntriesCommit, "many-entries"), 413);
    }

    void checkRevocation() throws Exception {
        refused(selection(capturedCommit, ""), 403);
        refused(selection(capturedCommit, DIRECTORY), 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        browser.waitForExpression("!" + ACTION, "Archive action removed after revocation");
    }

    private void checkContents(String directory, byte[] body) throws Exception {
        String prefix = directory.isEmpty() ? "" : directory + "/";
        var expected = new LinkedHashMap<String, String>();
        for (String entry : new String(git("ls-tree", "-r", "--name-only", "-z", capturedCommit),
                StandardCharsets.UTF_8).split("\0")) {
            if (entry.startsWith(prefix)) {
                expected.put(entry.substring(prefix.length()), entry);
            }
        }
        try (var zip = new ZipInputStream(new ByteArrayInputStream(body), StandardCharsets.UTF_8)) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                String entryName = entry.getName();
                require(entryName.startsWith(prefix) && !entryName.contains("\\") && !entryName.startsWith("/"),
                        "ZIP entry escapes the selected Git directory");
                if (entry.isDirectory()) {
                    continue;
                }
                String source = expected.remove(entryName.substring(prefix.length()));
                require(source != null && java.util.Arrays.equals(zip.readAllBytes(), git("show", capturedCommit + ":" + source)),
                        "Archive entry differs from the exact Git commit: " + entryName);
            }
        }
        require(expected.isEmpty(), "Archive omitted selected Git paths: " + expected.keySet());
    }

    private String commit(String message) throws Exception {
        git("add", ".");
        git("commit", "-qm", message);
        return new String(git("rev-parse", "HEAD"), StandardCharsets.US_ASCII).trim();
    }

    private byte[] git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "user.name=Operator", "-c", "user.email=operator@example.test"));
        command.addAll(List.of(arguments));
        var process = new ProcessBuilder(command).directory(seed.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] output = process.getInputStream().readAllBytes();
        require(process.waitFor() == 0, "Native Git archive fixture failed");
        return output;
    }

    private void refused(String destination, int status) throws Exception {
        var response = request(destination);
        require(response.statusCode() == status
                && response.headers().firstValue("Content-Disposition").isEmpty()
                && response.headers().firstValue("Content-Type").orElse("").contains("application/problem+json"),
                "Archive request did not return a safe " + status + " response, got " + response.statusCode());
    }

    private HttpResponse<byte[]> request(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(15)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private String archiveApi() {
        return "/api/repositories/" + repository + "/source-archive";
    }

    private String selection(String commit, String directory) {
        return archiveApi() + "?commitId=" + commit + (directory.isEmpty() ? "" : "&path=" + encode(directory));
    }

    private String tarSelection(String commit, String directory) {
        return archiveApi() + "-tar-gz?commitId=" + commit + (directory.isEmpty() ? "" : "&path=" + encode(directory));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
