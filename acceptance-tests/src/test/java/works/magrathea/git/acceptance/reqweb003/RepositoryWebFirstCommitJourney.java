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
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryWebFirstCommitJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String BRANCH = "refs/heads/release/current";
    private static final String PATH = "docs/intro.txt";
    private static final String TEXT = "First commit — literal <draft>\n";
    private static final String MESSAGE = "Start the repository";
    private static final String FORM = "document.querySelector('[data-file-initialize-form]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final Path hosted;
    private final Path fixtures;
    private final String repository;
    private final String principal;
    private final String endpoint;
    private String committed;

    RepositoryWebFirstCommitJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser,
            URI origin, Path hosted, Path fixtures, String repository, String principal) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.fixtures = fixtures;
        this.repository = repository;
        this.principal = principal;
        this.endpoint = "/api/repositories/" + repository + "/first-file";
    }

    void open() throws Exception {
        require(git("for-each-ref", "--format=%(refname)").isEmpty() && git("symbolic-ref", "HEAD").equals(BRANCH)
                && relation().equals(origin + endpoint), "An admitted native unborn default must advertise creation of its first file");
        browser.setViewport(390, 844, true);
        browser.keyboardActivate("document.querySelector('[data-initialize-file] summary')", "Open the first commit form");
        browser.waitForExpression(FORM + "?.textContent.includes('" + BRANCH + "')", "The captured unborn branch");
        fill("path", PATH);
        fill("content", TEXT);
        fill("message", MESSAGE);
    }

    void rejectMovedDefault() throws Exception {
        setHead("refs/heads/other");
        try {
            clickCommit();
            browser.waitForText("The default branch changed.");
            browser.waitForExpression(FORM + ".elements.path.value===" + JSON.writeValueAsString(PATH)
                    + " && " + FORM + ".elements.content.value===" + JSON.writeValueAsString(TEXT)
                    + " && " + FORM + ".elements.message.value===" + JSON.writeValueAsString(MESSAGE), "The first file draft remains");
            require(git("symbolic-ref", "HEAD").equals("refs/heads/other") && git("for-each-ref", "--format=%(refname)").isEmpty(),
                    "A stale command must preserve the new unborn target and ref absence");
        } finally {
            setHead(BRANCH);
        }
    }

    void save() throws Exception {
        clickCommit();
        browser.waitForText("First commit — literal <draft>");
        committed = git("rev-parse", BRANCH);
        browser.waitForExpression("location.hash.endsWith('/blob/" + committed + "/" + PATH + "')", "The exact first file");
    }

    void verifyRestart() throws Exception {
        require(git("symbolic-ref", "HEAD").equals(BRANCH)
                && git("for-each-ref", "--format=%(refname) %(objectname)").equals(BRANCH + " " + committed)
                && git("rev-list", "--parents", "-n", "1", committed).equals(committed)
                && git("show", "-s", "--format=%an%n%cn%n%s", committed).equals(principal + "\n" + principal + "\n" + MESSAGE)
                && git("diff-tree", "--root", "--no-commit-id", "-r", "--name-status", committed).equals("A\t" + PATH)
                && rawGit("show", committed + ":" + PATH).equals(TEXT),
                "Expected an exact root commit and the unchanged symbolic HEAD");
        git("fsck", "--strict", "--no-dangling");
        Path clone = Files.createTempDirectory(fixtures, "web-root-native-");
        steps.runAt(List.of("git", "clone", "--no-local", hosted.toString(), clone.toString()), steps.gitEnvironment(), fixtures);
        require(steps.runAt(List.of("git", "symbolic-ref", "HEAD"), steps.gitEnvironment(), clone).strip().equals(BRANCH)
                && steps.runAt(List.of("git", "rev-parse", "HEAD"), steps.gitEnvironment(), clone).strip().equals(committed)
                && Files.readString(clone.resolve(PATH)).equals(TEXT), "The native clone must check out the first commit");
        require(relation().isEmpty(), "The root command must disappear after publication");
        browser.reload();
        browser.waitForText("First commit — literal <draft>");
        browser.waitForExpression("location.hash.includes('" + committed + "') && document.documentElement.scrollWidth<=innerWidth",
                "Pinned first file survives restart on mobile");
    }

    void rejectRetained() throws Exception {
        require(request(origin.toString()) == 409 && request("https://foreign.invalid") == 403, "A retained command must conflict or be denied");
        unchanged();
    }

    void rejectViewer() throws Exception {
        require(request(origin.toString()) == 403, "Missing current PUSH must deny the command");
        unchanged();
    }

    void rejectRevoked() throws Exception {
        require(request(origin.toString()) == 404, "Missing current READ must conceal the command");
        unchanged();
    }

    private void unchanged() throws Exception {
        require(git("rev-parse", BRANCH).equals(committed), "A rejected command moved the default branch");
    }

    private void setHead(String branch) throws Exception {
        git("symbolic-ref", "HEAD", branch);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private void clickCommit() {
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Publish the first file");
    }

    private void fill(String field, String value) {
        browser.evaluate(FORM + ".elements." + field + ".value=" + JSON.writeValueAsString(value));
    }

    private String relation() throws Exception {
        var response = steps.get("/api/repositories/" + repository + "/refs?branchLimit=64&tagLimit=64");
        require(response.statusCode() == 200, "Expected authorized reference discovery");
        return JSON.readTree(response.body()).path("_links").path("urn:magrathea-git:rel:create-first-file").path("href").asText();
    }

    private int request(String source) throws Exception {
        var fields = Map.of("branch", BRANCH, "path", PATH, "message", MESSAGE, "content", TEXT);
        var command = HttpRequest.newBuilder(origin.resolve(endpoint)).timeout(Duration.ofSeconds(12))
                .header("Origin", source).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(fields))).build();
        return client.send(command, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String git(String... args) throws Exception { return rawGit(args).strip(); }
    private String rawGit(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), hosted);
    }

    private static void require(boolean condition, String explanation) {
        if (!condition) throw new AssertionError(explanation);
    }
}
