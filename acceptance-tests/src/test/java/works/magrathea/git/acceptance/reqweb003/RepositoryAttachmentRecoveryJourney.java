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

final class RepositoryAttachmentRecoveryJourney {
    private static final Selection FILE = new Selection("file-download", "/file-download", "/blob/", "root.txt", "[data-download-file]");
    private static final Selection ZIP = new Selection("source-archive-zip", "/source-archive", "/revision/", "", "[data-download-source-archive]");
    private static final Selection TAR = new Selection("source-archive-tar-gz", "/source-archive-tar-gz", "/tree/", "samples #1", "[data-download-source-tar-gz]");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final String commit;
    private final Path hosted;
    private final Path work;
    private final String jdbc;
    private final HttpClient http = HttpClient.newHttpClient();
    private ArchiveFault unavailableArchive;

    RepositoryAttachmentRecoveryJourney(ReqWeb003CdpBrowser browser, URI origin, String repository, String commit,
                                        Path hosted, Path work, Path catalog) {
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.commit = commit;
        this.hosted = hosted;
        this.work = work;
        this.jdbc = "jdbc:sqlite:" + catalog;
    }

    void recoverFile() throws Exception {
        recoverAfterInternalFailure(FILE, 390);
    }

    void recoverArchives() throws Exception {
        recoverAfterInternalFailure(ZIP, 1440);
        recoverAfterInternalFailure(TAR, 390);
    }

    void recoverStorageFailure() throws Exception {
        Path folder = prepare(FILE, 390);
        var expected = request(FILE, "GET");
        Path offline = hosted.resolveSibling(hosted.getFileName() + ".fixture-offline");
        Files.move(hosted, offline);
        try {
            assertFailedPreflight(FILE, FILE.action(), 503, "storage-unavailable");
            browser.waitForText("Git storage is temporarily unavailable.");
            browser.waitForExpression("!!" + query(FILE.retry()) + " && !" + query(FILE.reference()), "Typed storage failure admits retry without an opaque reference");
        } finally {
            Files.move(offline, hosted);
        }
        retryAndSave(FILE, expected, folder);
    }

    void failSourceObject(String directory, Path object) throws Exception {
        var tar = new Selection(TAR.id(), TAR.endpoint(), TAR.route(), directory, TAR.action());
        var folder = prepare(ZIP, 390);
        var expected = request(ZIP, "GET");
        failArchiveWithMissingObject(ZIP, object);
        unavailableArchive = new ArchiveFault(tar, object, folder, expected);
    }

    void retrySourceObjects() throws Exception {
        retryAndSave(ZIP, unavailableArchive.zipBytes(), unavailableArchive.zipFolder());
        var tar = unavailableArchive.tar();
        var folder = prepare(tar, 390);
        var expected = request(tar, "GET");
        failArchiveWithMissingObject(tar, unavailableArchive.missingObject());
        retryAndSave(tar, expected, folder);
    }

    private record ArchiveFault(Selection tar, Path missingObject, Path zipFolder, HttpResponse<byte[]> zipBytes) {}

    private void failArchiveWithMissingObject(Selection selected, Path object) throws Exception {
        Path withheld = work.resolve("withheld-archive-object");
        Files.move(object, withheld);
        try {
            assertFailedPreflight(selected, selected.action(), 503, "snapshot-object-unavailable");
            browser.waitForText("Git could not read an object required for this revision.");
            var ranged = http.send(HttpRequest.newBuilder(origin.resolve(path(selected)))
                    .timeout(Duration.ofSeconds(10)).header("Range", "bytes=0-6").GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            require(ranged.statusCode() == 503 && JSON.readTree(ranged.body()).path("type").asText()
                    .equals("urn:magrathea-git:problem:snapshot-object-unavailable")
                    && ranged.headers().firstValue("Content-Range").isEmpty()
                    && ranged.headers().firstValue("Content-Disposition").isEmpty(),
                    "A failed range request produced attachment data");
        } finally {
            Files.move(withheld, object);
        }
    }


    void retryMissingArchiveAttributes(String directory, Path object) throws Exception {
        var format = new Selection(TAR.id(), TAR.endpoint(), TAR.route(), directory, TAR.action());
        var folder = prepare(format, 390);
        var expected = request(format, "GET");
        failArchiveWithMissingObject(format, object);
        retryAndSave(format, expected, folder);
    }

    void denyRetry(OpenDevelopmentAccessSteps steps) throws Exception {
        Path folder = prepare(FILE, 390);
        failInternally(FILE);
        steps.removeCurrentRepositoryReadGrant();
        assertFailedPreflight(FILE, FILE.retry(), 403, "forbidden");
        browser.waitForText("You do not have read access to this file.");
        browser.waitForExpression("!" + query(FILE.reference()) + " && !" + query(FILE.retry()), "A denied retry clears the temporary recovery actions");
        try (var files = Files.list(folder)) {
            require(files.findAny().isEmpty(), "The refused download created a file");
        }
    }

    private void recoverAfterInternalFailure(Selection selected, int width) throws Exception {
        Path folder = prepare(selected, width);
        var expected = request(selected, "GET");
        failInternally(selected);
        browser.allowClipboard(origin.toString());
        Object reference = browser.evaluate(query(selected.reference() + " code") + ".textContent");
        browser.keyboardActivate(query(selected.reference() + " button"), "Copy the download error reference");
        browser.waitForExpression(query(selected.reference() + " .copy-status") + "?.textContent==='Copied'", "Copy is announced");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "The clipboard does not contain the logged reference");
        retryAndSave(selected, expected, folder);
    }

    private Path prepare(Selection selected, int width) throws Exception {
        browser.setViewport(width, width == 390 ? 844 : 900, width == 390);
        browser.navigate(location(selected));
        browser.waitForExpression("!!" + query(selected.action()), "The selected download action is ready");
        Path folder = Files.createTempDirectory(work, selected.id() + "-");
        browser.allowDownloads(folder);
        browser.evaluate("""
                (() => {
                  const exact = %s;
                  window.downloadFixtureHrefs = [];
                  const click = window.fixtureAnchorClick ??= HTMLAnchorElement.prototype.click;
                  HTMLAnchorElement.prototype.click = function () {
                    if (this.hasAttribute('download')) window.downloadFixtureHrefs.push(this.href);
                    return click.call(this);
                  };
                  const fetch = window.fixtureDownloadFetch ??= window.fetch;
                  window.fetch = async (input, options) => {
                    const response = await fetch.call(window, input, options);
                    const url = new URL(input, location.href);
                    if (options?.method === 'HEAD' && url.pathname + url.search === exact && !response.ok) {
                      const headers = response.headers;
                      window.downloadFixtureProblem = {
                        mediaType: headers.get('Content-Type'), type: headers.get('Magrathea-Problem-Type'),
                        instance: headers.get('Magrathea-Problem-Instance'), cache: headers.get('Cache-Control'),
                        disposition: headers.get('Content-Disposition'), validator: headers.get('ETag'),
                        range: headers.get('Content-Range'), ranges: headers.get('Accept-Ranges'),
                        body: await response.clone().text()
                      };
                    }
                    return response;
                  };
                })()
                """.formatted(JSON.writeValueAsString(path(selected))));
        return folder;
    }

    private void failInternally(Selection selection) throws Exception {
        InternalReadFailure.withMissingRepositoryGrants(jdbc, records -> {
            assertFailedPreflight(selection, selection.action(), 500, "internal-error");
            browser.waitForText(selection == FILE ? "File download unavailable" : "Source archive unavailable");
            InternalReadFailure.requireLoggedReference(browser, query(selection.reference() + " code"), records);
            require(Boolean.TRUE.equals(browser.evaluate(query(selection.reference() + " code")
                    + ".textContent===window.downloadFixtureProblem.instance")), "The displayed reference differs from the HEAD header");
            browser.waitForExpression("!!" + query(selection.retry()), "The failed download offers an explicit retry");
            if (selection != FILE) {
                require(Boolean.TRUE.equals(browser.evaluate(query(ZIP.action()) + ".getBoundingClientRect().top==="
                        + query(TAR.action()) + ".getBoundingClientRect().top")),
                        "Feedback split the ZIP and TAR.GZ controls into separate rows");
            }
        });
    }

    private void assertFailedPreflight(Selection selected, String action, int status, String type) {
        browser.evaluate("delete window.downloadFixtureProblem");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(query(action), "Start the selected download preflight");
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                .anyMatch(reply -> reply.status() == status && reply.pathAndQuery().equals(path(selected))),
                "The exact preflight returns its failure"), "The selected preflight did not return HTTP " + status);
        var matching = browser.observationsSince(checkpoint).requests().stream().filter(read -> read.pathAndQuery().equals(path(selected))).toList();
        require(matching.size() == 1 && matching.getFirst().method().equals("HEAD") && !matching.getFirst().authorizationPresent()
                && Boolean.TRUE.equals(browser.evaluate("window.downloadFixtureHrefs.length===0")),
                "The failed no-login HEAD may not launch a native transfer or make a GET fallback");
        browser.waitForExpression("window.downloadFixtureProblem != null", "The browser observed the failed HEAD headers");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const p = window.downloadFixtureProblem;
                  return p?.type === 'urn:magrathea-git:problem:%s' && p.mediaType === 'application/problem+json'
                    && p.cache?.includes('no-store') && p.body === '' && p.disposition === null && p.validator === null
                    && p.range === null && p.ranges === null && %s;
                })()
                """.formatted(type, status == 500 ? "typeof p.instance === 'string'" : "p.instance === null"))),
                "The failed HEAD should carry " + type + " without attachment data: "
                        + browser.evaluate("JSON.stringify(window.downloadFixtureProblem)"));
    }

    private void retryAndSave(Selection selected, HttpResponse<byte[]> expected, Path folder) throws Exception {
        require(expected.statusCode() == 200, "The admitted download is unavailable in the fixture");
        String name = ContentDisposition.parse(expected.headers().firstValue("Content-Disposition").orElseThrow()).getFilename();
        var checkpoint = browser.markObservations();
        Object history = browser.evaluate("history.length");
        browser.keyboardActivate(query(selected.retry()), "Retry the captured download");
        Path saved = folder.resolve(name);
        require(browser.waitFor(() -> Files.isRegularFile(saved), "The native download completes"), "The retry did not save the captured attachment");
        browser.waitForExpression("!" + query(selected.reference()) + " && !" + query(selected.retry())
                + " && document.activeElement===" + query(selected.action()), "The successful retry clears the reference and restores keyboard focus");
        require(Arrays.equals(Files.readAllBytes(saved), expected.body()), "The browser saved a different attachment");
        require(location(selected).equals(browser.evaluate("location.href")) && history.equals(browser.evaluate("history.length"))
                && List.of(origin.resolve(path(selected)).toString()).equals(browser.evaluate("window.downloadFixtureHrefs"))
                && browser.observationsSince(checkpoint).requests().stream().anyMatch(read -> read.method().equals("HEAD")
                && read.pathAndQuery().equals(path(selected)) && !read.authorizationPresent()), "Retry changed the selection or bypassed HEAD");
    }

    private HttpResponse<byte[]> request(Selection selected, String method) throws Exception {
        return http.send(HttpRequest.newBuilder(origin.resolve(path(selected))).timeout(Duration.ofSeconds(10))
                .method(method, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private String path(Selection selected) {
        return "/api/repositories/" + repository + selected.endpoint() + "?commitId=" + commit
                + (selected.path().isEmpty() ? "" : "&path=" + encode(selected.path()));
    }

    private String location(Selection selected) {
        return origin + "/#/repositories/" + repository + selected.route() + commit + "/"
                + (selected.path().isEmpty() ? "code"
                        : String.join("/", Arrays.stream(selected.path().split("/")).map(RepositoryAttachmentRecoveryJourney::encode).toList()));
    }

    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20"); }
    private static String query(String selector) { return "document.querySelector(" + JSON.writeValueAsString(selector) + ")"; }

    private record Selection(String id, String endpoint, String route, String path, String action) {
        String reference() { return "[data-" + id + "-error-reference]"; }
        String retry() { return "[data-" + id + "-retry] button"; }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
