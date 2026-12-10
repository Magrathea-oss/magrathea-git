package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.ContentDisposition;
import tools.jackson.databind.json.JsonMapper;

final class FileDownloadJourney {
    private static final int LIMIT = 1024 * 1024;
    private static final int ATTACHMENT_LIMIT = 32 * LIMIT;
    private static final String BINARY = "samples/données #1+.dat";
    private static final String EXECUTABLE = "semi; \"quoted\".sh";
    private static final String RAW_TEXT = "samples/note #1 + è.html";
    private static final String RAW = "document.querySelector('[data-open-raw-file]')";
    private static final String NATIVE_RAW = "document.querySelector('[data-open-raw-text]')";
    private static final String RAW_REFERENCE = "[data-raw-file-error-reference]";
    private static final String RAW_RETRY = "[data-raw-file-retry]";
    private static final String RAW_TEXT_VIEW = ".raw-file pre";
    private static final String BUTTON = "document.querySelector('[data-download-file]')";
    private final Path work;
    private final Path hosted;
    private final URI origin;
    private final String repository;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private String commit;
    private String endpoint;
    private String rawEndpoint;
    private String attachmentValidator;
    private Path downloads;

    FileDownloadJourney(Path work, Path hosted, URI origin, String repository, ReqWeb003CdpBrowser browser) {
        this.work = work;
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
        this.browser = browser;
    }

    void publish() throws Exception {
        Path seed = Files.createDirectory(work.resolve("file-seed"));
        git(seed, "init", "-b", "main");
        Files.createDirectory(seed.resolve("samples"));
        Files.writeString(seed.resolve("guide.txt"), "First revision\r\nA final line.");
        byte[] binary = new byte[12 * 1024];
        for (int i = 0; i < binary.length; i++) binary[i] = (byte) i;
        Files.write(seed.resolve(BINARY), binary);
        Files.write(seed.resolve("small.bin"), new byte[] {0, 1});
        Files.write(seed.resolve("empty.txt"), new byte[0]);
        Files.writeString(seed.resolve(RAW_TEXT), "\uFEFF<h1>Literal source</h1>\r\nPlain café\t終\r\n");
        Files.writeString(seed.resolve("max.txt"), "x".repeat(LIMIT));
        Files.write(seed.resolve("invalid-utf8.txt"), new byte[] {(byte) 0xc3, 0x28});
        Files.writeString(seed.resolve(EXECUTABLE), "#!/bin/sh\nexit 0\n");
        Files.setPosixFilePermissions(seed.resolve(EXECUTABLE), java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
        Files.write(seed.resolve("limit.bin"), new byte[LIMIT]);
        byte[] larger = new byte[2 * LIMIT + 17];
        new java.util.Random(72).nextBytes(larger);
        Files.write(seed.resolve("large.bin"), larger);
        for (int size : List.of(ATTACHMENT_LIMIT, ATTACHMENT_LIMIT + 1)) {
            try (var file = Files.newByteChannel(seed.resolve("attachment-" + size + ".bin"),
                    java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE)) {
                file.position(size - 1L);
                file.write(java.nio.ByteBuffer.wrap(new byte[] {42}));
            }
        }
        Files.createSymbolicLink(seed.resolve("shortcut"), Path.of("guide.txt"));
        git(seed, "add", ".");
        git(seed, "commit", "-qm", "Pin attachment test files");
        commit = new String(git(seed, "rev-parse", "HEAD"), StandardCharsets.US_ASCII).trim();
        Files.writeString(seed.resolve("guide.txt"), "Newer tip\n");
        Files.writeString(seed.resolve(RAW_TEXT), "Replacement on main\n");
        Files.write(seed.resolve("large.bin"), new byte[] {9, 8, 7});
        git(seed, "commit", "-qam", "Move branch tip");
        try (var repository = new org.eclipse.jgit.storage.file.FileRepositoryBuilder()
                .setGitDir(hosted.toFile()).setBare().build(); var target = new org.eclipse.jgit.api.Git(repository)) {
            target.fetch().setRemote(seed.toUri().toString()).setRefSpecs(
                    new org.eclipse.jgit.transport.RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
        rawEndpoint = "/api/repositories/" + this.repository + "/file-raw";
    }

    void checkAdvertisement() throws Exception {
        var detail = read("/api/repositories/" + repository);
        var link = JsonMapper.builder().build().readTree(detail.body()).path("_links").path("urn:magrathea-git:rel:file-download");
        endpoint = "/api/repositories/" + repository + "/file-download";
        require(link.path("templated").asBoolean() && (origin + endpoint + "{?commitId,path}").equals(link.path("href").asText()),
                "The authorized repository did not advertise its pinned file download");
    }

    void checkPlacementAndListing() {
        for (boolean desktop : List.of(true, false)) {
            browser.setViewport(desktop ? 1440 : 390, desktop ? 900 : 844, !desktop);
            openFile(desktop ? "guide.txt" : BINARY);
            require(Boolean.TRUE.equals(browser.evaluate(BUTTON + ".getBoundingClientRect().bottom <= innerHeight"
                            + " && !document.querySelector('.file-browser-table') && document.documentElement.scrollWidth <= innerWidth")),
                    "The selected file must expose Download within the initial viewport");
            String code = "document.querySelector('a[data-widget-id=code-navigation]')";
            String root = "#/repositories/" + repository + "/revision/" + commit + "/code";
            require(Boolean.TRUE.equals(browser.evaluate(code + "?.hash === '" + root + "'")),
                    "The file download view lost its link to the selected Git tree");
            browser.keyboardActivate(code, "Open the pinned repository listing");
            browser.waitForExpression("location.hash === '" + root
                    + "' && !!document.querySelector('.file-browser-table [data-root-entry=\"guide.txt\"]')",
                    "Code opens the pinned repository listing");
        }
    }

    void saveInBrowser() throws Exception {
        downloads = Files.createDirectory(work.resolve("downloaded"));
        browser.allowDownloads(downloads);
        for (String path : List.of("guide.txt", BINARY, "empty.txt")) {
            boolean desktop = path.equals("guide.txt");
            browser.setViewport(desktop ? 1440 : 390, desktop ? 900 : 844, !desktop);
            openFile(path);
            if (path.equals(BINARY)) browser.waitForText("File exceeds preview limit");
            if (desktop) {
                browser.evaluate(BUTTON + ".focus()");
                browser.pressEnter();
            } else {
                browser.physicalClick(BUTTON, "Download original Git bytes");
            }
            Path saved = downloads.resolve(Path.of(path).getFileName());
            long deadline = System.nanoTime() + Duration.ofSeconds(12).toNanos();
            while (!Files.isRegularFile(saved) && System.nanoTime() < deadline) Thread.sleep(25);
            require(Files.isRegularFile(saved) && Arrays.equals(Files.readAllBytes(saved), git(work.resolve("file-seed"), "show", commit + ":" + path)),
                    "The browser did not save the bytes of the selected revision for " + path);
        }
    }

    void checkResponses(String foreign) throws Exception {
        for (String path : List.of(BINARY, "empty.txt", "limit.bin", EXECUTABLE)) {
            var response = read(query(endpoint, path));
            var headers = response.headers();
            var disposition = ContentDisposition.parse(headers.firstValue("Content-Disposition").orElseThrow());
            require(response.statusCode() == 200 && disposition.isAttachment()
                    && Path.of(path).getFileName().toString().equals(disposition.getFilename())
                    && headers.firstValue("Content-Type").orElse("").equals("application/octet-stream")
                    && headers.firstValue("X-Content-Type-Options").orElse("").equals("nosniff")
                    && headers.firstValue("Cache-Control").orElse("").contains("no-store")
                    && Arrays.equals(response.body(), git(work.resolve("file-seed"), "show", commit + ":" + path)), "Invalid attachment for " + path);
        }
        failure(query(endpoint, "attachment-" + (ATTACHMENT_LIMIT + 1) + ".bin"), 413);
        for (String invalid : List.of("shortcut", "samples", "missing", "../guide.txt")) failure(query(endpoint, invalid), 404);
        failure(query(endpoint.replace(repository, foreign), "guide.txt"), 404);
        failure(query(endpoint, "guide.txt") + "&path=empty.txt", 400);
        failure(query(endpoint, "guide.txt") + "&ref=refs/heads/main", 400);
        failure(endpoint + "?commitId=main&path=guide.txt", 404);
        openFile("attachment-" + (ATTACHMENT_LIMIT + 1) + ".bin");
        browser.physicalClick(BUTTON, "Download an oversized file");
        browser.waitForText("File exceeds the download limit");
        openFile("guide.txt");
    }

    void checkRevocation() throws Exception {
        browser.physicalClick(BUTTON, "Attempt the download after revocation");
        browser.waitForText("File download unavailable");
        failure(query(endpoint, "guide.txt"), 403);
        try (var files = Files.list(downloads)) { require(files.count() == 3, "A refused download saved a file"); }
        browser.reload();
        browser.waitForText("Repository unavailable");
        browser.waitForExpression("!document.querySelector('[data-download-file]') && !document.body.innerText.includes('First revision')",
                "Revoked file content and download action cleared");
    }

    void resumeAttachment() throws Exception {
        String path = query(endpoint, BINARY);
        byte[] original = git(work.resolve("file-seed"), "show", commit + ":" + BINARY);
        var first = transfer(path, "GET", "bytes=0-511", null);
        require(first.statusCode() == 206, "Attachment range returned " + first.statusCode() + " instead of 206");
        String tag = first.headers().firstValue("ETag").orElse("");
        attachmentValidator = tag;
        require(tag.matches("\"[!-~]+\"") && first.headers().firstValue("Accept-Ranges").orElse("").equals("bytes"),
                "Attachment did not advertise a strong validator and byte ranges");
        verifyRange(first, tag, original, 0, 511);
        verifyRange(transfer(path, "GET", "bytes=512-", tag), tag, original, 512, original.length - 1);
        verifyRange(transfer(path, "GET", "bytes=-71", tag), tag, original, original.length - 71, original.length - 1);
        verifyRange(transfer(path, "GET", "bytes=12200-99999", null), tag, original, 12200, original.length - 1);
        verifyRange(transfer(path, "GET", "bytes=12200-999999999999999999999999", null), tag, original, 12200, original.length - 1);
        var head = transfer(path, "HEAD", "bytes=0-511", null);
        require(head.statusCode() == 200 && head.body().length == 0 && head.headers().firstValue("ETag").orElse("").equals(tag)
                && head.headers().firstValueAsLong("Content-Length").orElse(-1) == original.length
                && head.headers().firstValue("Accept-Ranges").orElse("").equals("bytes")
                && head.headers().firstValue("Content-Range").isEmpty(), "HEAD must describe the whole attachment");
        for (String validator : List.of("\"different\"", "W/" + tag, "Wed, 21 Oct 2015 07:28:00 GMT")) {
            var full = transfer(path, "GET", "bytes=512-", validator);
            require(full.statusCode() == 200 && full.headers().firstValue("Content-Range").isEmpty()
                    && Arrays.equals(original, full.body()), "A nonmatching validator did not return the complete attachment");
        }
        var conditional = client.send(HttpRequest.newBuilder(origin.resolve(path))
                .timeout(Duration.ofSeconds(10)).header("Range", "bytes=0-23").header("If-None-Match", tag)
                .GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        require(conditional.statusCode() == 304 && conditional.body().length == 0
                && conditional.headers().firstValue("Content-Range").isEmpty(), "Conditional GET must precede range negotiation");
        var large = transfer(query(endpoint, "large.bin"), "GET", "bytes=1048576-", null);
        byte[] largeOriginal = git(work.resolve("file-seed"), "show", commit + ":large.bin");
        verifyRange(large, large.headers().firstValue("ETag").orElseThrow(), largeOriginal, LIMIT, largeOriginal.length - 1);
    }

    private void verifyRange(HttpResponse<byte[]> response, String validator, byte[] original, int start, int end) {
        require(response.statusCode() == 206
                && response.headers().firstValue("Content-Range").orElse("").equals("bytes " + start + "-" + end + "/" + original.length)
                && response.headers().firstValueAsLong("Content-Length").orElse(-1) == end - start + 1
                && response.headers().firstValue("ETag").orElse("").equals(validator)
                && response.headers().firstValue("Content-Disposition").orElse("").startsWith("attachment")
                && Arrays.equals(response.body(), Arrays.copyOfRange(original, start, end + 1)),
                "Attachment returned a different byte window");
    }

    void saveLargeInBrowser() throws Exception {
        Path folder = Files.createDirectory(work.resolve("native-download"));
        browser.allowDownloads(folder);
        openFile("large.bin");
        browser.evaluate("""
                window.__selectedAttachmentHref = '';
                const previous = HTMLAnchorElement.prototype.click;
                HTMLAnchorElement.prototype.click = function () {
                  if (this.hasAttribute('download')) window.__selectedAttachmentHref = this.href;
                  return previous.call(this);
                };
                """);
        browser.evaluate(BUTTON + ".focus()");
        browser.pressEnter();
        Path saved = folder.resolve("large.bin");
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!Files.isRegularFile(saved) && System.nanoTime() < deadline) Thread.sleep(25);
        require(Files.isRegularFile(saved) && Arrays.equals(Files.readAllBytes(saved),
                git(work.resolve("file-seed"), "show", commit + ":large.bin")), "Browser did not save the selected large file");
        require((origin + query(endpoint, "large.bin")).equals(browser.evaluate("window.__selectedAttachmentHref"))
                && browser.requests().stream().anyMatch(request -> request.method().equals("HEAD")
                    && request.pathAndQuery().startsWith(endpoint + "?") && request.pathAndQuery().contains("path=large.bin")
                    && !request.authorizationPresent()), "The no-login browser did not use a native pinned attachment URL");
    }

    void invalidRanges() throws Exception {
        for (String range : List.of("bytes=12288-", "bytes=800-799", "bytes=-0", "bytes=0-1,4-5", "bytes=--")) {
            var refused = transfer(query(endpoint, BINARY), "GET", range, null);
            require(refused.statusCode() == 416 && refused.headers().firstValue("Content-Range").orElse("").equals("bytes */12288")
                    && refused.headers().firstValue("Content-Disposition").isEmpty() && refused.body().length == 0,
                    "Invalid range leaked content or had no unsatisfied Content-Range: " + range);
        }
        var empty = transfer(query(endpoint, "empty.txt"), "GET", "bytes=0-", null);
        require(empty.statusCode() == 416 && empty.headers().firstValue("Content-Range").orElse("").equals("bytes */0"),
                "Empty files have no satisfiable byte range");
        var unknown = transfer(query(endpoint, BINARY), "GET", "items=0-1", null);
        require(unknown.statusCode() == 200 && unknown.body().length == 12288, "Unknown range unit did not return the whole file");
        failure(query(endpoint, "attachment-" + (ATTACHMENT_LIMIT + 1) + ".bin"), 413);
        var last = transfer(query(endpoint, "attachment-" + ATTACHMENT_LIMIT + ".bin"), "GET", "bytes=-1", null);
        require(last.statusCode() == 206 && Arrays.equals(last.body(), new byte[] {42}), "The maximum permitted attachment cannot resume");
    }

    void revokedResume() throws Exception {
        var denied = transfer(query(endpoint, BINARY), "GET", "bytes=10-", attachmentValidator);
        require(denied.statusCode() == 403 && denied.headers().firstValue("Content-Range").isEmpty()
                && denied.headers().firstValue("ETag").isEmpty() && denied.headers().firstValue("Content-Disposition").isEmpty(),
                "Resuming an attachment disclosed information after read permission was revoked");
        require(transfer(query(endpoint, BINARY), "HEAD", null, null).statusCode() == 403,
                "Header-only request bypassed current repository read permission");
    }

    private HttpResponse<byte[]> transfer(String path, String method, String range, String ifRange) throws Exception {
        var builder = HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(15))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (range != null) builder.header("Range", range);
        if (ifRange != null) builder.header("If-Range", ifRange);
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    void rawRepresentation() throws Exception {
        var response = read("/api/repositories/" + repository);
        var link = JsonMapper.builder().build().readTree(response.body()).path("_links").path("urn:magrathea-git:rel:file-raw");
        require(link.path("templated").asBoolean() && (origin + rawEndpoint + "{?commitId,path}").equals(link.path("href").asText()),
                "Authorized detail lacks the raw file template");
        for (String path : List.of(RAW_TEXT, "max.txt", "empty.txt", EXECUTABLE)) {
            var file = read(query(rawEndpoint, path));
            var headers = file.headers();
            byte[] expected = git(work.resolve("file-seed"), "show", commit + ":" + path);
            require(file.statusCode() == 200 && headers.firstValue("Content-Type").orElse("").equalsIgnoreCase("text/plain;charset=UTF-8")
                    && headers.firstValue("Content-Disposition").orElse("").equals("inline")
                    && headers.firstValue("Content-Security-Policy").orElse("").contains("sandbox")
                    && headers.firstValue("X-Content-Type-Options").orElse("").equals("nosniff")
                    && headers.firstValue("Cache-Control").orElse("").contains("no-store")
                    && headers.firstValueAsLong("Content-Length").orElse(-1) == expected.length
                    && Arrays.equals(expected, file.body()), "Raw bytes or response boundaries differ from Git for " + path);
        }
        var range = client.send(HttpRequest.newBuilder(origin.resolve(query(rawEndpoint, RAW_TEXT)))
                .header("Range", "bytes=0-3").timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        require(range.statusCode() == 200 && range.headers().firstValue("Content-Range").isEmpty()
                && Arrays.equals(range.body(), git(work.resolve("file-seed"), "show", commit + ":" + RAW_TEXT)),
                "Raw representation returned a partial file");
    }

    void rawInBrowser() throws Exception {
        for (boolean desktop : List.of(true, false)) {
            try (var b = ReqWeb003CdpBrowser.launch()) {
                b.setViewport(desktop ? 1440 : 390, desktop ? 900 : 844, !desktop);
                b.navigate(origin + "/#/repositories/" + repository + "/blob/" + commit + "/samples/" + encode(Path.of(RAW_TEXT).getFileName().toString()));
                b.waitForExpression("!!" + RAW, "Raw action beside the pinned file");
                require(rawLocation(RAW_TEXT).equals(b.evaluate(RAW + ".href")), "Raw link changed the commit or path");
                b.keyboardActivate(RAW, "Open the recoverable Raw view");
                checkRawText(b);
                require((origin + query(rawEndpoint, RAW_TEXT)).equals(b.evaluate(NATIVE_RAW + "?.href")),
                        "The native Raw link changed the commit or path");
                b.evaluate(NATIVE_RAW + ".focus()");
                b.pressEnter();
                b.waitForExpression("document.contentType==='text/plain' && document.body.textContent.includes('<h1>Literal source</h1>')", "Literal HTML source");
                require(Boolean.TRUE.equals(b.evaluate("!document.querySelector('h1') && !document.body.textContent.includes('Replacement on main')")),
                        "Raw view interpreted markup or followed a moved branch");
                b.screenshot(Path.of("/tmp/magrathea-web070-" + (desktop ? "desktop" : "mobile") + ".png"));
            }
        }
    }

    void recoverUnexpectedRaw(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        failRawRead(catalog);
        browser.allowClipboard(origin.toString());
        Object reference = browser.evaluate("document.querySelector('" + RAW_REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + RAW_REFERENCE + " button')", "Copy the Raw error reference");
        browser.waitForExpression("document.querySelector('" + RAW_REFERENCE + " .copy-status')?.textContent==='Copied'", "Raw confirms the copy");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "The Raw clipboard value must match the log");
        recoverRawText();
    }

    void recoverRawStorageFailure() throws Exception {
        String request = query(rawEndpoint, RAW_TEXT);
        openFile(RAW_TEXT);
        browser.waitForExpression("!!" + RAW, "The selected file offers Raw before the outage");
        recovery().failRead(rawLocation(RAW_TEXT), () -> browser.keyboardActivate(RAW, "Open Raw during a Git outage"), request);
        recovery().requireClearedReference(RAW_REFERENCE);
        recoverRawText();
    }

    void checkRawViewLimits() {
        for (String path : List.of(BINARY, "invalid-utf8.txt", "large.bin")) {
            browser.navigate(rawLocation(path));
            browser.waitForText(path.equals("large.bin") ? "The file exceeds the 1 MiB raw text limit." : "The raw view requires UTF-8 text.");
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + RAW_TEXT_VIEW + ", " + RAW_RETRY + ", " + RAW_REFERENCE
                    + ", [data-open-raw-text]')")), "Unavailable text retained content, a reference or extra actions");
        }
    }

    void denyRawRetry(Path catalog, OpenDevelopmentAccessSteps steps) throws Exception {
        failRawRead(catalog);
        steps.removeCurrentRepositoryReadGrant();
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + RAW_RETRY + " button')", "Retry Raw after READ revocation");
        browser.waitForText("You do not have read access to this file.");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> query(rawEndpoint, RAW_TEXT).equals(reply.pathAndQuery())
                && reply.status() == 403), "The Raw retry must recheck current repository READ");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + RAW_TEXT_VIEW + ", " + RAW_RETRY + ", " + RAW_REFERENCE
                + ", [data-open-raw-text]')")), "Denied Raw retained text, a reference or read actions");
    }

    private String rawLocation(String path) {
        String encoded = String.join("/", Arrays.stream(path.split("/")).map(FileDownloadJourney::encode).toList());
        return origin + "/#/repositories/" + repository + "/raw/" + commit + "/" + encoded;
    }

    private void failRawRead(Path catalog) throws Exception {
        openFile(RAW_TEXT);
        browser.waitForExpression("!!" + RAW, "The selected file is ready for Raw navigation");
        String destination = rawLocation(RAW_TEXT);
        recovery().failInternalRead(destination, () -> browser.evaluate("location.hash='" + URI.create(destination).getRawFragment() + "'"),
                query(rawEndpoint, RAW_TEXT), catalog, RAW_REFERENCE, null);
    }

    private RepositoryReadRecovery recovery() {
        return new RepositoryReadRecovery(browser, hosted, ".raw-file", "/file-raw", RAW_TEXT_VIEW + ", [data-open-raw-text]", RAW_RETRY);
    }

    private void recoverRawText() throws Exception {
        var result = recovery().recover(query(rawEndpoint, RAW_TEXT), "document.querySelector('.raw-file:has(pre)')");
        require(result.requests().stream().filter(read -> read.pathAndQuery().startsWith("/api/repositories/")).count() == 1,
                "Raw retry requested another repository view");
        recovery().requireClearedReference(RAW_REFERENCE);
        checkRawText(browser);
    }

    private void checkRawText(ReqWeb003CdpBrowser target) throws Exception {
        String expected = new String(git(work.resolve("file-seed"), "show", commit + ":" + RAW_TEXT), StandardCharsets.UTF_8);
        if (expected.startsWith("\uFEFF")) expected = expected.substring(1);
        String literal = JsonMapper.builder().build().writeValueAsString(expected);
        target.waitForExpression("document.querySelector('" + RAW_TEXT_VIEW + "')?.textContent===" + literal
                + " && !document.querySelector('" + RAW_TEXT_VIEW + " h1')", "Exact decoded Git text is displayed as inert source");
    }

    void refusedRaw() throws Exception {
        for (String binary : List.of(BINARY, "invalid-utf8.txt")) failure(query(rawEndpoint, binary), 415);
        failure(query(rawEndpoint, "large.bin"), 413);
        for (String invalid : List.of("shortcut", "samples", "../guide.txt")) failure(query(rawEndpoint, invalid), 404);
        failure(query(rawEndpoint, RAW_TEXT) + "&path=empty.txt", 400);
        failure(query(rawEndpoint, RAW_TEXT) + "&ref=refs/heads/main", 400);
        failure(query(rawEndpoint, RAW_TEXT) + "&commitId=" + commit, 400);
        failure(rawEndpoint + "?path=guide.txt", 400);
        openFile("small.bin");
        require(Boolean.TRUE.equals(browser.evaluate("!" + RAW)), "A known binary file offered raw text");
    }

    void revokedRaw() throws Exception {
        failure(query(rawEndpoint, RAW_TEXT), 403);
        browser.navigate(origin + query(rawEndpoint, RAW_TEXT));
        browser.waitForExpression("document.contentType!=='text/plain' && !document.body.textContent.includes('Literal source')",
                "A reopened raw link no longer discloses the file");
    }

    private void openFile(String path) {
        String encoded = String.join("/", Arrays.stream(path.split("/")).map(FileDownloadJourney::encode).toList());
        browser.navigate(origin + "/#/repositories/" + repository + "/blob/" + commit + "/" + encoded);
        browser.waitForExpression("!!" + BUTTON, "File download action");
    }

    private static String encode(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20"); }
    private String query(String base, String path) { return base + "?commitId=" + commit + "&path=" + encode(path); }

    private HttpResponse<byte[]> read(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(10)).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private void failure(String path, int expected) throws Exception {
        var response = read(path);
        require(response.statusCode() == expected && response.headers().firstValue("Content-Disposition").isEmpty()
                && response.headers().firstValue("Content-Type").orElse("").contains("application/problem+json")
                && !new String(response.body(), StandardCharsets.UTF_8).contains(commit), "Unexpected download failure " + response.statusCode() + " at " + path);
    }

    private static byte[] git(Path cwd, String... arguments) throws Exception {
        var command = new java.util.ArrayList<>(List.of("git", "-c", "user.name=Operator", "-c", "user.email=operator@example.test"));
        command.addAll(List.of(arguments));
        var process = new ProcessBuilder(command).directory(cwd.toFile()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        byte[] output = process.getInputStream().readAllBytes();
        require(process.waitFor() == 0, "Native Git fixture failed");
        return output;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
