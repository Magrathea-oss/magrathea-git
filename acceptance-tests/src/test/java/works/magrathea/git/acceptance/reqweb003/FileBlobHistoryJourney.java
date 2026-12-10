package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class FileBlobHistoryJourney {
    private static final String BINARY = "docs/snapshot #1+.bin";
    private static final String LARGE = "docs/archive #2+.txt";
    private static final String LINE = "Original large source line";
    private static final byte[] ORIGINAL_BYTES = {0, 17, 33, (byte) 255};
    private static final String ACTION = "document.querySelector('[data-file-blob-history]')";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final Path hosted;
    private final String api;
    private final String base;
    private final String repository;
    private String captured;
    private String binaryId;
    private String largeId;

    FileBlobHistoryJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path seed,
            Path hosted, URI origin, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.seed = seed;
        this.hosted = hosted;
        this.repository = repository;
        this.api = "/api/repositories/" + repository;
        this.base = origin + "/#/repositories/" + repository;
    }

    void publish() throws Exception {
        Files.createDirectories(seed.resolve("docs"));
        git("init", "-q", "-b", "main");
        Files.write(seed.resolve("original.bin"), ORIGINAL_BYTES);
        Files.writeString(seed.resolve("original.txt"), (LINE + "\n").repeat(256));
        commit("Record the original binary and text objects");
        git("mv", "original.bin", BINARY);
        git("mv", "original.txt", LARGE);
        commit("Capture both renamed files");
        captured = git("rev-parse", "HEAD");
        binaryId = git("rev-parse", captured + ":" + BINARY);
        largeId = git("rev-parse", captured + ":" + LARGE);
        publishMain();
    }

    void verifyFileIdentities() throws Exception {
        var binary = steps.get(fileApi(BINARY));
        require(binary.statusCode() == 200, "The bounded binary file must remain readable");
        var body = JSON.readTree(binary.body());
        checkIdentity(body, BINARY, binaryId);
        require(Arrays.equals(Base64.getDecoder().decode(body.path("content").asText()), ORIGINAL_BYTES),
                "The binary snapshot did not preserve the selected bytes");
        var limited = steps.get(fileApi(LARGE));
        require(limited.statusCode() == 413 && limited.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "The text file must remain subject to the existing non-cacheable preview limit");
        var problem = JSON.readTree(limited.body());
        checkIdentity(problem.path("file"), LARGE, largeId);
        require(!problem.has("content") && !problem.path("file").has("content") && !limited.body().contains(LINE),
                "The limited preview must carry the admitted file identity without file content");
    }

    private void checkIdentity(JsonNode file, String path, String id) {
        require(file.path("repositoryId").asText().equals(repository) && file.path("commitId").asText().equals(captured)
                        && file.path("path").asText().equals(path) && file.path("blobId").asText().equals(id),
                "The file response must identify the exact Git blob for its captured repository, commit and path");
    }

    void browse() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(fileAddress(BINARY));
        follow(binaryId);

        var checkpoint = browser.markObservations();
        browser.navigate(fileAddress(LARGE));
        browser.waitForText("File exceeds preview limit");
        follow(largeId);
        require(browser.observationsSince(checkpoint).requests().stream().noneMatch(request ->
                        request.pathAndQuery().contains("/file-raw?") || request.pathAndQuery().contains("/file-download?")),
                "Object history for the limited preview must not fetch its file bytes");

        browser.navigate(fileAddress(LARGE) + "#L145");
        browser.waitForExpression("document.querySelector('[data-line-text=\"145\"]')?.textContent === "
                + JSON.writeValueAsString(LINE + "\n"), "The larger file opens on the pinned line through Raw");
        follow(largeId);
    }

    void advanceAndRestore() throws Exception {
        Files.write(seed.resolve(BINARY), new byte[] {0, 99, (byte) 255});
        Files.writeString(seed.resolve(LARGE), "Replacement on the later branch\n");
        commit("Move main beyond both captured files");
        publishMain();
        require(!git("--git-dir=" + hosted, "rev-parse", "HEAD").equals(captured), "Native Git must advance the default branch");
        browser.reload();
        checkHistory(largeId);
        browser.navigate(fileAddress(BINARY));
        follow(binaryId);
    }

    void deny() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        for (String endpoint : List.of(fileApi(BINARY), fileApi(LARGE), api + "/commit-search?commitId=" + captured + "&changedObject=" + binaryId)) {
            var response = steps.get(endpoint);
            require(response.statusCode() == 403 && !response.body().contains(binaryId) && !response.body().contains(largeId),
                    "Revoked read permission must conceal Git object identities and search results");
        }
        browser.navigate(fileAddress(LARGE));
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + ACTION)), "The denied browser cannot offer the blob history action");
    }

    private void follow(String blobId) throws Exception {
        browser.waitForExpression("!!" + ACTION, "The admitted file offers its exact object history");
        require(historyAddress(blobId).equals(browser.evaluate(ACTION + ".href")), "The shortcut must use the exact blob across all paths at the captured commit");
        browser.keyboardActivate(ACTION, "Find this object in history");
        checkHistory(blobId);
    }

    private void checkHistory(String blobId) throws Exception {
        var commits = git("log", "--format=%H", "--find-object=" + blobId, captured, "--").lines().toList();
        require(commits.size() == 2, "The fixture must prove exact object history across a rename");
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(historyAddress(blobId))
                + " && JSON.stringify([...document.querySelectorAll('[data-search-commit]')].map(link => link.dataset.searchCommit)) === "
                + JSON.writeValueAsString(JSON.writeValueAsString(commits)), "The shortcut shows both native Git changes in order");
    }

    private String historyAddress(String id) { return base + "/commit-search/" + captured + "/changedObject/" + id; }

    private String fileAddress(String path) {
        return base + "/blob/" + captured + "/" + String.join("/", Arrays.stream(path.split("/")).map(FileBlobHistoryJourney::encode).toList());
    }

    private String fileApi(String path) { return api + "/file?commitId=" + captured + "&path=" + encode(path); }

    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20"); }

    private void publishMain() throws Exception {
        git("--git-dir=" + hosted, "fetch", "--no-tags", "--no-auto-maintenance", seed.toUri().toString(), "refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private void commit(String title) throws Exception {
        git("add", "-A");
        git("commit", "--no-gpg-sign", "-qm", title);
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "core.autocrlf=false"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), seed).strip();
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
