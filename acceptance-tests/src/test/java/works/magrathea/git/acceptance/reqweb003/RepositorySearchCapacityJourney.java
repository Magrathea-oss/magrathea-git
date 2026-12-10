package works.magrathea.git.acceptance.reqweb003;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositorySearchCapacityJourney {
    static final int TREE_FILES = 12_000;
    static final int SOURCE_FILES = 400;
    static final String EARLY_PATH = "dir-000/native-window-early.txt";
    static final String LATE_PATH = "dir-119/native-window-late.txt";
    static final String EARLY_SOURCE = "sources/unit-000.txt";
    static final String LATE_SOURCE = "sources/unit-399.txt";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CONTENT = "bounded-literal";
    private static final String NAME = "native-window";
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String api;
    private final HttpClient http = HttpClient.newHttpClient();
    private String largeTree;
    private String largeSources;

    RepositorySearchCapacityJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser,
            URI origin, Path hosted, String repository) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.repository = repository;
        this.api = "/api/repositories/" + repository;
    }

    void seed() throws Exception {
        Path log = Files.createTempFile(hosted.getParent().getParent().getParent(), "native-large-search-", ".log");
        var importer = new ProcessBuilder("git", "--git-dir", hosted.toString(), "fast-import", "--quiet", "--done")
                .redirectErrorStream(true).redirectOutput(log.toFile());
        importer.environment().putAll(steps.gitEnvironment());
        var process = importer.start();
        try {
            try (var input = new BufferedOutputStream(process.getOutputStream())) {
                for (int index = 0; index < TREE_FILES; index++) {
                    blob(input, treeMark(index), (treeMatch(index) ? CONTENT : "ordinary fixture line") + " " + index + "\n");
                }
                commit(input, "refs/heads/main", "Large search tree", TREE_FILES, false);
                for (int index = 0; index < SOURCE_FILES; index++) {
                    String header = (index == 0 || index == SOURCE_FILES - 1 ? CONTENT : "ordinary fixture line") + " " + index + "\n";
                    blob(input, sourceMark(index), header + ("source-unit-" + index + " capacity evidence\n").repeat(1_400));
                }
                commit(input, "refs/heads/source-budget", "Large source bytes", SOURCE_FILES, true);
                ascii(input, "done\n");
            }
            require(process.waitFor(35, TimeUnit.SECONDS) && process.exitValue() == 0, "Native fixture import failed: " + Files.readString(log));
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
        largeTree = git("rev-parse", "refs/heads/main");
        largeSources = git("rev-parse", "refs/heads/source-budget");
        git("update-ref", "refs/heads/tree-budget", largeTree);
        OpeningReviewJourney.finishHostedFixture(hosted);
        var paths = git("ls-tree", "-r", "--name-only", largeTree).lines().toList();
        require(paths.size() == TREE_FILES && paths.stream().filter(path -> path.contains(NAME)).toList().equals(List.of(EARLY_PATH, LATE_PATH)),
                "Native Git did not establish both ends of the large tree");
        require(git("ls-tree", "-r", "--name-only", largeSources).lines().count() == SOURCE_FILES
                && git("ls-tree", "-rl", largeSources).lines().mapToLong(row -> Long.parseLong(row.split("\\s+", 5)[3])).sum() > 16L * 1024 * 1024,
                "The large source fixture did not cross the documented byte budget");
        expectNativeContent(largeTree, EARLY_PATH, LATE_PATH);
        expectNativeContent(largeSources, EARLY_SOURCE, LATE_SOURCE);
    }

    private static void blob(OutputStream input, int mark, String content) throws IOException {
        ascii(input, "blob\nmark :" + mark + "\n");
        data(input, content);
    }

    private static void commit(OutputStream input, String ref, String message, int files, boolean source) throws IOException {
        ascii(input, "commit " + ref + "\ncommitter Search Fixture <search@example.test> 1700000000 +0000\n");
        data(input, message);
        ascii(input, "deleteall\n");
        for (int index = 0; index < files; index++) {
            String path = source ? String.format(Locale.ROOT, "sources/unit-%03d.txt", index) : treePath(index);
            ascii(input, "M 100644 :" + (source ? sourceMark(index) : treeMark(index)) + " " + path + "\n");
        }
        ascii(input, "\n");
    }

    private static void data(OutputStream input, String content) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.US_ASCII);
        ascii(input, "data " + bytes.length + "\n");
        input.write(bytes);
        ascii(input, "\n");
    }

    private static void ascii(OutputStream input, String command) throws IOException {
        input.write(command.getBytes(StandardCharsets.US_ASCII));
    }

    private static int treeMark(int index) { return index + 1; }
    private static int sourceMark(int index) { return TREE_FILES + index + 1; }
    private static boolean treeMatch(int index) { return index == 0 || index == TREE_FILES - 1; }

    private static String treePath(int index) {
        if (index == 0) return EARLY_PATH;
        if (index == TREE_FILES - 1) return LATE_PATH;
        return String.format(Locale.ROOT, "dir-%03d/unit-%05d.txt", index / 100, index);
    }

    void checkBudgets() throws Exception {
        checkName(send(pathSearch()), largeTree);
        checkCode(send(codeSearch(largeTree)), largeTree, EARLY_PATH);
        checkCode(send(codeSearch(largeSources)), largeSources, EARLY_SOURCE);
    }

    void checkConcurrentReads() throws Exception {
        var filenames = http.sendAsync(request(pathSearch()), HttpResponse.BodyHandlers.ofString());
        var treeCode = http.sendAsync(request(codeSearch(largeTree)), HttpResponse.BodyHandlers.ofString());
        var byteCode = http.sendAsync(request(codeSearch(largeSources)), HttpResponse.BodyHandlers.ofString());
        var detail = http.sendAsync(request(api), HttpResponse.BodyHandlers.ofString());
        require(json(detail.get(15, TimeUnit.SECONDS)).path("repositoryId").asText().equals(repository),
                "Repository detail was unavailable amid bounded searches");
        checkName(filenames.get(15, TimeUnit.SECONDS), largeTree);
        checkCode(treeCode.get(15, TimeUnit.SECONDS), largeTree, EARLY_PATH);
        checkCode(byteCode.get(15, TimeUnit.SECONDS), largeSources, EARLY_SOURCE);
    }

    void advance() throws Exception {
        git("update-ref", "refs/heads/main", largeSources, largeTree);
        OpeningReviewJourney.finishHostedFixture(hosted);
        require(git("rev-parse", "HEAD").equals(largeSources), "Native default did not move");
        checkName(send(pathSearch()), largeTree);
        checkCode(send(codeSearch(largeTree)), largeTree, EARLY_PATH);
    }

    void browse() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/file-search/" + largeTree + "/q/" + NAME);
        browser.waitForText("The search reached its Git work limit. Some paths may be missing.");
        browser.waitForExpression("document.querySelector('[data-file-search-result]')?.textContent.includes('" + EARLY_PATH + "')"
                + " && !document.body.innerText.includes('" + LATE_PATH + "') && location.hash.includes('" + largeTree + "')",
                "The browser displays the captured partial result rather than an exhaustive result");
    }

    void checkRevoked() throws Exception {
        for (String path : List.of(pathSearch(), codeSearch(largeTree), codeSearch(largeSources))) {
            var response = send(path);
            require(response.statusCode() == 403 && !response.body().contains(EARLY_PATH) && !response.body().contains(EARLY_SOURCE),
                    "A withdrawn read did not conceal the bounded search result, HTTP " + response.statusCode());
        }
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-search-result], [data-code-search-result]')")),
                "A revoked browser session retained bounded search results");
    }

    private void expectNativeContent(String commit, String early, String late) throws Exception {
        var lines = git("grep", "-I", "-n", "-F", CONTENT, commit).lines().toList();
        require(lines.size() == 2 && lines.getFirst().startsWith(commit + ":" + early + ":1:")
                && lines.getLast().startsWith(commit + ":" + late + ":1:"), "Native Git lost a search boundary marker");
    }

    private void checkName(HttpResponse<String> response, String commit) {
        var result = checked(response, commit);
        require(result.path("paths").size() == 1 && result.path("paths").get(0).asText().equals(EARLY_PATH),
                "The bounded filename search changed the early native path");
    }

    private void checkCode(HttpResponse<String> response, String commit, String early) {
        var result = checked(response, commit);
        var rows = result.path("matches");
        require(rows.size() == 1 && rows.get(0).path("path").asText().equals(early)
                && rows.get(0).path("line").asInt() == 1 && rows.get(0).path("preview").asText().startsWith(CONTENT),
                "The bounded code search changed the early native match");
    }

    private JsonNode checked(HttpResponse<String> response, String commit) {
        var body = json(response);
        require(body.path("status").asText().equals("WORK_LIMIT") && body.path("commitId").asText().equals(commit)
                && body.path("repositoryId").asText().equals(repository), "The response must report the exact bounded observation");
        return body;
    }

    private static JsonNode json(HttpResponse<String> response) {
        require(response.statusCode() == 200, "Expected an authorized search or detail, got " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private HttpResponse<String> send(String path) throws Exception {
        return http.send(request(path), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest request(String path) {
        return HttpRequest.newBuilder(origin.resolve(path)).timeout(TIMEOUT).GET().build();
    }

    private String pathSearch() { return api + "/file-search?commitId=" + largeTree + "&q=" + NAME; }
    private String codeSearch(String commit) { return api + "/code-search?commitId=" + commit + "&q=" + CONTENT; }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
