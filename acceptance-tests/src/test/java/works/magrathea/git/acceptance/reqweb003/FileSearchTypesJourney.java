package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class FileSearchTypesJourney {
    private static final String LINK = "docs/needle";
    private static final String SUBMODULE = "deps/needle vendor ü";
    private static final String FILE = "notes/reference-needle.txt";
    private static final List<String> PATHS = List.of(LINK, SUBMODULE, FILE);
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path workspace;
    private final Path seed;
    private final JsonMapper json = JsonMapper.builder().build();
    private String pinned;
    private String foreign;

    FileSearchTypesJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository, Path workspace) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.workspace = workspace;
        this.seed = workspace.resolve("revision-seed");
    }

    void publish() throws Exception {
        var dependency = Files.createDirectory(workspace.resolve("dependency"));
        git(dependency, "init", "--initial-branch=main");
        foreign = commit(dependency, "Record a commit in a separate repository");
        Files.createDirectories(seed.resolve("docs"));
        Files.createDirectories(seed.resolve("notes"));
        Files.createSymbolicLink(seed.resolve(LINK), Path.of("../README.md"));
        Files.writeString(seed.resolve(FILE), "A normal file from the tracked snapshot\n");
        git(seed, "add", "--all");
        git(seed, "update-index", "--add", "--cacheinfo", "160000," + foreign + "," + SUBMODULE);
        pinned = commit(seed, "Record the three matching Git entries");
        steps.updateComparisonBranch(pinned);
    }

    void verify() throws Exception {
        var answer = readSearch(pinned);
        require(answer.path("paths").valueStream().map(JsonNode::asText).toList().equals(PATHS)
                && answer.path("status").asText().equals("COMPLETE"),
                "The search did not rank exact, prefix and substring matches across Git types");
        var expectedModes = List.of("120000", "160000", "100644");
        var kinds = List.of("SYMLINK", "GITLINK", "BLOB");
        var resources = List.of("symlink", "submodule", "file");
        require(answer.path("entries").size() == PATHS.size(), "Typed matches do not cover the path result");
        for (int index = 0; index < PATHS.size(); index++) {
            String path = PATHS.get(index);
            var match = answer.path("entries").get(index);
            var endpoint = resources.get(index);
            var advertised = match.path("_links").path("urn:magrathea-git:rel:" + endpoint);
            String nativeEntry = git(seed, "-c", "core.quotePath=false", "ls-tree", pinned, "--", path);
            require(nativeEntry.startsWith(expectedModes.get(index) + " ")
                    && match.path("path").asText().equals(path) && match.path("kind").asText().equals(kinds.get(index))
                    && advertised.path("href").asText().equals(origin + api("/" + endpoint + "?commitId=" + pinned + "&path=" + encode(path)))
                    && !advertised.path("templated").asBoolean(true),
                    "The result lost its exact tree mode or pinned action for " + path);
        }
    }

    void browse() throws Exception {
        Files.delete(seed.resolve(LINK));
        Files.writeString(seed.resolve(LINK), "The new branch uses an ordinary file\n");
        git(seed, "add", "--", LINK);
        git(seed, "update-index", "--force-remove", "--", SUBMODULE);
        var advanced = commit(seed, "Change one entry type and remove the submodule");
        steps.updateComparisonBranch(advanced);
        var newer = readSearch(advanced);
        require(newer.path("entries").get(0).path("kind").asText().equals("BLOB")
                && newer.path("paths").valueStream().noneMatch(path -> SUBMODULE.equals(path.asText())),
                "The new branch fixture did not replace types");
        browser.setViewport(390, 844, true);
        var search = origin + "/#/repositories/" + repository + "/file-search/" + pinned + "/q/needle";
        browser.navigate(search);
        waitForMatches();
        require(Boolean.TRUE.equals(browser.evaluate(
                "Array.from(document.querySelectorAll('[data-file-search-result] .file-search-kind'), label => label.textContent).join(',') === 'Symbolic link,Submodule'")),
                "The finder did not identify the symbolic link and submodule");
        browser.evaluate("document.querySelector('#file-search-term').focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.pressEnter();
        browser.waitForExpression("document.querySelector('[data-symlink-target]')?.textContent === '../README.md'", "The original symbolic link opened");
        require(browser.evaluate("location.hash").toString().endsWith("/symlink/" + pinned + "/" + LINK),
                "The symbolic link match opened a different commit");
        browser.back();
        waitForMatches();
        browser.evaluate("document.querySelector('#file-search-term').focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.pressEnter();
        browser.waitForText(foreign);
        require(browser.evaluate("location.hash").toString().contains("/submodule/" + pinned + "/"),
                "The submodule match did not open the recorded detail");
        browser.back();
        waitForMatches();
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Typed file search results overflow mobile");
    }

    private void waitForMatches() {
        browser.waitForExpression("document.querySelectorAll('[data-file-search-result]').length === 3", "All three captured matches are shown");
    }

    void deny() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        var answer = steps.get(searchUrl(pinned));
        require(answer.statusCode() == 403 && !answer.body().contains("needle"), "Revoked repository READ disclosed typed matches");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-search-result]')")), "Denied search retained its results");
    }

    private JsonNode readSearch(String commit) throws Exception {
        var response = steps.get(searchUrl(commit));
        require(response.statusCode() == 200, "The captured file search returned HTTP " + response.statusCode());
        require(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "The authorized file search response can be cached");
        return json.readTree(response.body());
    }

    private String searchUrl(String commit) { return api("/file-search?commitId=" + commit + "&q=needle"); }
    private String api(String path) { return "/api/repositories/" + repository + path; }
    private static String encode(String path) { return URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20"); }

    private String commit(Path directory, String message) throws Exception {
        git(directory, "-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "--allow-empty", "-m", message);
        return git(directory, "rev-parse", "HEAD");
    }

    private String git(Path directory, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1"), directory).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
