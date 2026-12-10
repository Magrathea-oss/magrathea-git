package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class FileFinderPagingJourney {
    private static final String SCOPE = "review [notes] #";
    private static final String TERM = "report";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private String captured;
    private List<String> ranked;

    FileFinderPagingJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path directory,
            URI origin, String repository, Path hosted) {
        this.steps = steps;
        this.browser = browser;
        this.seed = directory.resolve("revision-seed");
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
    }

    void seed() throws Exception {
        for (int index = 0; index < 31; index++) {
            Path folder = Files.createDirectories(seed.resolve(SCOPE + "/samples/%02d".formatted(index)));
            Files.writeString(folder.resolve(TERM), "Exact filename " + index + "\n");
        }
        for (int index = 0; index < 38; index++) {
            Files.writeString(seed.resolve(SCOPE + "/report-%02d.txt".formatted(index)), "Prefix filename " + index + "\n");
        }
        for (int index = 0; index < 48; index++) {
            Files.writeString(seed.resolve(SCOPE + "/notes-report-%02d.txt".formatted(index)), "Substring filename " + index + "\n");
        }
        Files.writeString(seed.resolve("outside-report.txt"), "An out of scope matching path\n");
        captured = commit("Record three ranked filename windows");
        publish(captured);
    }

    void verify() throws Exception {
        ranked = nativeMatches(captured);
        require(ranked.size() == 117, "Native Git must supply three windows with different ranking groups");
        var observed = new ArrayList<String>();
        for (int page = 1; page <= 3; page++) {
            var window = steps.revisionJson(query() + (page == 1 ? "" : "&page=" + page));
            var paths = window.path("paths").valueStream().map(JsonNode::asText).toList();
            int offset = 50 * (page - 1);
            require(window.path("page").asInt() == page && window.path("path").asText().equals(SCOPE)
                            && window.path("q").asText().equals(TERM) && window.path("commitId").asText().equals(captured)
                            && paths.equals(ranked.subList(offset, Math.min(offset + 50, ranked.size()))),
                    "The finder must admit each bounded filename page at the exact query");
            require(window.path("previousPage").asInt(0) == (page == 1 ? 0 : page - 1)
                            && window.path("nextPage").asInt(0) == (page == 3 ? 0 : page + 1)
                            && window.path("status").asText().equals(page == 3 ? "COMPLETE" : "MORE_MATCHES"),
                    "Only available adjacent filename windows may be advertised");
            observed.addAll(paths);
        }
        require(observed.equals(ranked), "Filename pagination duplicated, omitted or reordered Git paths");
    }

    void browse() throws Exception {
        String shell = origin + "/#/repositories/" + repository;
        String submitted = shell + "/file-search/" + captured + "/q/" + TERM;
        String path = "/path/" + encode(SCOPE);
        String second = submitted + "/page/2" + path;
        String third = submitted + "/page/3" + path;
        browser.setViewport(390, 844, true);
        browser.navigate(submitted + path);
        press("next");
        browser.waitForText("Matches 51–100.");
        require(second.equals(browser.evaluate("location.href")), "Next must retain the filename term and literal folder");
        press("next");
        browser.waitForText("Matches 101–117.");
        String original = ranked.get(100);
        git("mv", "--", original, SCOPE + "/replacement.txt");
        String advanced = commit("Move the first filename on the last search page");
        publish(advanced);
        require(!nativeMatches(advanced).contains(original), "A later branch tip must lack the original matching path");
        browser.reload();
        browser.waitForText("Matches 101–117.");
        require(third.equals(browser.evaluate("location.href")) && Boolean.TRUE.equals(
                        browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Reload must restore the later search at its exact Git revision");
        browser.keyboardActivate("document.querySelector('[data-file-search-result]')", "Open the original file from the last page");
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(shell + "/blob/" + captured + "/" + routePath(original)),
                "The result opens the file at the original Git commit");
        browser.back();
        browser.waitForText("Matches 101–117.");
        press("previous");
        browser.waitForText("Matches 51–100.");
        press("previous");
        browser.waitForText("Showing 50 matches.");
        require((submitted + path).equals(browser.evaluate("location.href")), "Previous must return to the first scoped page");
    }

    void deny() throws Exception {
        for (String invalid : List.of("", "0", "02", "201", "2&page=3")) {
            assertProblem(query() + "&page=" + invalid, 400);
        }
        assertProblem(query() + "&page=4", 404);
        steps.removeCurrentRepositoryReadGrant();
        assertProblem(query() + "&page=2", 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-search-result], [data-file-search-page]')")),
                "Current denial must clear paths and pagination controls");
    }

    private void assertProblem(String suffix, int status) throws Exception {
        var response = steps.get("/api/repositories/" + repository + suffix);
        var body = JSON.readTree(response.body());
        require(response.statusCode() == status && !body.has("paths") && !body.has("entries"), "An unavailable page disclosed matches");
    }

    private void press(String direction) {
        browser.keyboardActivate("document.querySelector('[data-file-search-page=" + direction + "]')", direction + " filename window");
    }

    private String query() { return "/file-search?commitId=" + captured + "&q=" + TERM + "&path=" + encode(SCOPE); }

    private List<String> nativeMatches(String revision) throws Exception {
        return git("--literal-pathspecs", "ls-tree", "-r", "--name-only", revision, "--", SCOPE).lines()
                .filter(path -> path.contains(TERM)).sorted(Comparator.comparingInt(FileFinderPagingJourney::rank)).toList();
    }

    private static int rank(String path) {
        var name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        return name.equals(TERM) ? 0 : name.startsWith(TERM) ? 1 : 2;
    }

    private String commit(String message) throws Exception {
        git("add", "-A");
        git("commit", "--no-gpg-sign", "-qm", message);
        return git("rev-parse", "HEAD").strip();
    }

    private void publish(String revision) throws Exception {
        steps.updateComparisonBranch(revision);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), seed);
    }

    private static String encode(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20"); }

    private static String routePath(String path) {
        return String.join("/", Arrays.stream(path.split("/")).map(FileFinderPagingJourney::encode).toList());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
