package works.magrathea.git.acceptance.reqweb003;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class HostedRepositoryStorageJourney {
    private static final String BUTTON = "document.querySelector('[data-repository-statistics]')";
    private static final String SIZE = "document.querySelector('[data-statistic=hostedStorage]')";
    private static final String TIME = "document.querySelector('time[data-storage-observed]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final String id;
    private final Path hosted;
    private final Path scratch;
    private final List<Path> fixtureRoots = new ArrayList<>();
    private String href;
    private long originalBytes;
    private String originalDisplayTime;

    HostedRepositoryStorageJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, String id,
            Path hosted, Path scratch) {
        this.steps = steps;
        this.browser = browser;
        this.id = id;
        this.hosted = hosted;
        this.scratch = scratch;
    }

    void checkInitial() throws Exception {
        var detail = JsonMapper.builder().build().readTree(steps.get("/api/repositories/" + id).body());
        href = detail.path("_links").path("urn:magrathea-git:rel:statistics").path("href").asText();
        require(!href.isBlank(), "Missing authorized statistics relation");
        var before = Instant.now();
        var report = read();
        require("unborn".equals(report.path("defaultHistory").path("status").asText()), "Expected an unborn repository");
        originalBytes = fileBytes();
        require(originalBytes > 0, "A real bare repository already has metadata files");
        measured(report, originalBytes, before);
        browser.setViewport(1440, 900, false);
        browser.waitForText("No commits on main");
        browser.physicalClick(BUTTON, "Open repository storage");
        checkVisible(originalBytes);
        originalDisplayTime = (String) browser.evaluate(TIME + ".dateTime");
    }

    void addFiles() throws Exception {
        try (var git = Git.open(hosted.toFile()); var insert = git.getRepository().newObjectInserter()) {
            insert.insert(Constants.OBJ_BLOB, new byte[]{1, 2, 3, 4});
            insert.flush();
        }
        var fixture = Files.createDirectory(hosted.resolve("storage-fixture"));
        fixtureRoots.add(fixture);
        var sparse = fixture.resolve("large");
        try (var file = new RandomAccessFile(sparse.toFile(), "rw")) { file.setLength(3_000_000_001L); }
        Files.createLink(fixture.resolve("second-name"), sparse);
        var external = Files.createDirectory(scratch.resolve("outside-storage"));
        fixtureRoots.add(external);
        Files.writeString(external.resolve("external-file"), "belongs to another directory");
        Files.createSymbolicLink(fixture.resolve("linked-file"), external.resolve("external-file"));
        Files.createSymbolicLink(fixture.resolve("linked-directory"), external);
        Files.createSymbolicLink(fixture.resolve("loop"), hosted);
        Files.createSymbolicLink(fixture.resolve("no-target"), external.resolve("missing"));
    }

    void checkRefresh() throws Exception {
        var before = Instant.now();
        long expected = fileBytes();
        require(expected >= originalBytes + 6_000_000_002L, "The fixture lost one linked file entry");
        measured(read(), expected, before);
        browser.setViewport(390, 844, true);
        browser.keyboardActivate(BUTTON, "Close repository storage");
        browser.waitForExpression("!" + SIZE, "closed storage disclosure");
        browser.keyboardActivate(BUTTON, "Refresh repository storage");
        checkVisible(expected);
        Instant latest = Instant.parse((String) browser.evaluate(TIME + ".dateTime"));
        require(latest.isAfter(Instant.parse(originalDisplayTime)) && !latest.isBefore(before), "UI reused the old observation");
    }

    void checkDepth() throws Exception {
        var deepest = Files.createDirectory(hosted.resolve("depth-fixture"));
        fixtureRoots.add(deepest);
        for (int depth = 2; depth <= 32; depth++) deepest = Files.createDirectory(deepest.resolve("level"));
        Files.writeString(deepest.resolve("included"), "at depth 32");
        var before = Instant.now();
        measured(read(), fileBytes(), before);
        var beyond = Files.createDirectory(deepest.resolve("below-limit"));
        requireLimited(read());
        Files.delete(beyond);
    }

    void checkLimit() throws Exception {
        var filler = Files.createDirectory(hosted.resolve("scan-budget"));
        fixtureRoots.add(filler);
        long entries;
        try (var paths = Files.walk(hosted)) { entries = paths.count() - 1; }
        for (long index = entries; index < 4096; index++) Files.createFile(filler.resolve("item-" + index));
        var before = Instant.now();
        measured(read(), fileBytes(), before);
        Files.createFile(filler.resolve("overflow"));
        var report = read();
        requireLimited(report);
        require(report.path("branches").path("count").asInt(-1) == 0, "Storage overflow removed the Git counts");
        browser.keyboardActivate(BUTTON, "Close measured storage");
        browser.keyboardActivate(BUTTON, "Open limited storage");
        browser.waitForExpression(SIZE + "?.textContent === 'Scan limit reached' && !" + TIME
                + " && document.querySelector('[data-statistic=branches]')?.textContent === '0'"
                + " && !!document.querySelector('[data-repository-created]')", "independent storage limit");
    }

    private static void requireLimited(JsonNode report) {
        var storage = report.path("hostedStorage");
        require("limit-reached".equals(storage.path("status").asText()) && !storage.has("bytes")
                && !storage.has("observedAt"), "An incomplete scan published a storage observation");
    }

    void cleanFiles() throws IOException {
        for (var root : fixtureRoots) {
            try (var entries = Files.walk(root)) {
                for (var path : entries.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    void checkDenied() throws Exception {
        var denied = steps.get(href);
        require((denied.statusCode() == 403 || denied.statusCode() == 404) && !denied.body().contains("hostedStorage"),
                "Denied storage observation was disclosed");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + BUTTON + " && !" + SIZE)), "Revocation left storage visible");
    }

    private JsonNode read() throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "Expected an authorized, non-cacheable measurement");
        var report = JsonMapper.builder().build().readTree(response.body());
        require(id.equals(report.path("repositoryId").asText()), "Storage belongs to a different repository");
        return report;
    }

    private long fileBytes() throws Exception {
        long total = 0;
        try (var entries = Files.walk(hosted)) {
            var iterator = entries.iterator();
            while (iterator.hasNext()) {
                Path path = iterator.next();
                if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) total += Files.size(path);
            }
        }
        return total;
    }

    private static void measured(JsonNode report, long expected, Instant before) {
        var storage = report.path("hostedStorage");
        require("measured".equals(storage.path("status").asText()), "Missing measured hosted Git file bytes");
        require(storage.path("bytes").isString() && Long.toString(expected).equals(storage.path("bytes").asText()),
                "The API and filesystem total disagree");
        Instant at = Instant.parse(storage.path("observedAt").asText());
        require(!at.isBefore(before) && !at.isAfter(Instant.now()), "The measurement has no current observation time");
    }

    private void checkVisible(long bytes) {
        browser.waitForExpression(SIZE + "?.textContent === BigInt('" + bytes + "').toLocaleString() + ' bytes'"
                + " && !!" + TIME + "?.dateTime && " + SIZE + ".getBoundingClientRect().height > 0"
                + " && document.documentElement.scrollWidth <= document.documentElement.clientWidth", "visible hosted file bytes and date");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
