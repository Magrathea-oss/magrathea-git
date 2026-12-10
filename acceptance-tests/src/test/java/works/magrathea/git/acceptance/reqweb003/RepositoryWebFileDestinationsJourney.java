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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryWebFileDestinationsJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PATH = "docs/guide.txt";
    private static final String DEFAULT = "refs/heads/main";
    private static final String OTHER = "refs/heads/work/existing";
    private static final String NEW_NAME = "work/web-guide";
    private static final String NEW = "refs/heads/" + NEW_NAME;
    private static final String EXISTING_BYTES = "Edit the existing branch.\n";
    private static final String NEW_BYTES = "Add a suggestion for review.\n";
    private static final String FORM = "[data-file-edit-form]";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String base;
    private final String side;
    private final String api;
    private String existingCommit;
    private String newCommit;
    private String before;

    RepositoryWebFileDestinationsJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser,
            URI origin, Path hosted, String repository, String base, String side) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.repository = repository;
        this.base = base;
        this.side = side;
        this.api = "/api/repositories/" + repository;
    }

    void open() throws Exception {
        git("update-ref", OTHER, side);
        OpeningReviewJourney.finishHostedFixture(hosted);
        before = refs();
        var file = get("/file?commitId=" + side + "&path=" + PATH);
        require(file.path("editBranches").toString().contains(OTHER)
                && !file.path("editBranches").toString().contains(DEFAULT)
                && file.path("_links").has("urn:magrathea-git:rel:edit-file"),
                "A current non-default file needs the exact matching branch destinations");
        browser.setViewport(390, 844, true);
        openEditor(side);
        browser.waitForExpression(field("destination") + " && [..." + field("destination") + ".options].some(x=>x.value==='" + OTHER + "')",
                "The existing exact branch option");
    }

    void saveExisting() throws Exception {
        choose(OTHER);
        submit(EXISTING_BYTES, "Update only the existing branch");
        browser.waitForText(EXISTING_BYTES.strip());
        existingCommit = git("rev-parse", OTHER);
    }

    void checkExisting() throws Exception {
        require(git("rev-parse", existingCommit + "^").equals(side)
                && git("show", existingCommit + ":" + PATH).equals(EXISTING_BYTES.strip())
                && git("rev-parse", DEFAULT).equals(base)
                && refs().equals(before.replace(OTHER + " " + side, OTHER + " " + existingCommit)),
                "The existing-branch commit must update only its selected native branch");
    }

    void saveNew() throws Exception {
        openEditor(base);
        choose("new");
        browser.waitForExpression(field("newBranch") + "?.offsetWidth>0", "New branch name input");
        set("newBranch", NEW_NAME);
        submit(NEW_BYTES, "Publish for review");
        browser.waitForText(NEW_BYTES.strip());
        newCommit = git("rev-parse", NEW);
    }

    void checkNew() throws Exception {
        require(git("rev-parse", newCommit + "^").equals(base)
                && git("show", newCommit + ":" + PATH).equals(NEW_BYTES.strip())
                && git("rev-parse", DEFAULT).equals(base)
                && git("symbolic-ref", "HEAD").equals(DEFAULT)
                && git("diff-tree", "--no-commit-id", "-r", "--name-only", newCommit).equals(PATH)
                && git("reflog", "show", "--format=%H", NEW).lines().allMatch(newCommit::equals),
                "The new branch must start at the exact changed commit and leave the base ref unchanged");
        git("fsck", "--strict", "--no-dangling");
    }

    void review() throws Exception {
        require(get("/pull-requests").path("pullRequests").isEmpty(), "Saving to a new branch must not create a review");
        browser.keyboardActivate("document.querySelector('[data-start-file-review]')", "Continue to the admitted new pull request");
        browser.waitForExpression("document.querySelector('#new-review-source')?.value==='" + NEW_NAME
                + "' && document.querySelector('#new-review-target')?.value==='main'", "Code Review gets the exact branch names");
        browser.evaluate("document.querySelector('#new-review-title').value='Review the guide update'");
        browser.keyboardActivate("document.querySelector('[data-submit-review]')", "Create the pull request explicitly");
        browser.waitForExpression("location.hash.includes('/pull-requests/')", "Recorded pull request location");
        require(get("/pull-requests").path("pullRequests").size() == 1, "Expected one review after explicit submission");
        var review = get("/pull-requests/" + get("/pull-requests").path("pullRequests").get(0).asText());
        require(review.path("sourceRef").asText().equals(NEW) && review.path("sourceTip").asText().equals(newCommit)
                && review.path("targetRef").asText().equals(DEFAULT) && review.path("targetTip").asText().equals(base),
                "Code Review must observe both authoritative native refs");
    }

    void denyStale() throws Exception {
        String recorded = refs();
        require(put(DEFAULT, base, "newBranch", NEW_NAME) == 409
                && put(DEFAULT, base, "newBranch", "work") == 409
                && put(DEFAULT, side, "newBranch", "work/stale-source") == 409
                && put(OTHER, side, "targetBranch", OTHER) == 409
                && put(DEFAULT, base, "newBranch", "bad..branch") == 400
                && refs().equals(recorded), "Invalid or stale branches must leave the inventory unchanged");
    }

    void uploadOnExisting() throws Exception {
        Path local = Files.createTempFile("branch-upload-native-", ".bin");
        Files.write(local, new byte[] {0, 1, 2, (byte) 255});
        var body = Map.of("branch", OTHER, "targetBranch", OTHER, "commitId", existingCommit,
                "path", "docs/branch.bin", "message", "Upload to the existing branch", "contentBase64", "AAEC/w==");
        require(send("POST", "/file-upload", body) == 201
                && git("rev-parse", OTHER + "^").equals(existingCommit)
                && git("rev-parse", OTHER + ":docs/branch.bin").equals(git("hash-object", local.toString()))
                && git("rev-parse", DEFAULT).equals(base) && git("rev-parse", NEW).equals(newCommit),
                "Binary upload must reuse the exact existing-branch destination");
    }

    private int put(String branch, String commit, String key, String value) throws Exception {
        var body = Map.of("branch", branch, "commitId", commit, "path", PATH, "content", "Rejected draft\n",
                "message", "Reject stale branches", key, value);
        return send("PUT", "/file-edit", body);
    }

    private int send(String method, String endpoint, Map<String, String> body) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(api + endpoint)).timeout(Duration.ofSeconds(12))
                .header("Origin", origin.toString()).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private JsonNode get(String suffix) throws Exception {
        var response = steps.get(api + suffix);
        require(response.statusCode() == 200, "Expected authorized data for " + suffix);
        return JSON.readTree(response.body());
    }

    private void openEditor(String revision) {
        browser.navigate(origin + "/#/repositories/" + repository + "/blob/" + revision + "/" + PATH);
        browser.keyboardActivate("document.querySelector('[data-edit-file] summary')", "Open the file editor");
    }

    private void choose(String destination) {
        browser.evaluate(field("destination") + ".value=" + JSON.writeValueAsString(destination) + ";"
                + field("destination") + ".dispatchEvent(new Event('change'))");
    }

    private void set(String name, String value) {
        browser.evaluate(field(name) + ".value=" + JSON.writeValueAsString(value));
    }

    private static String field(String name) {
        return "document.querySelector(" + JSON.writeValueAsString(FORM) + ").elements." + name;
    }

    private void submit(String text, String message) {
        set("content", text);
        set("message", message);
        browser.keyboardActivate("document.querySelector('[data-file-edit-form] button[type=submit]')", "Commit the exact file");
    }

    private String refs() throws Exception { return git("for-each-ref", "--format=%(refname) %(objectname)"); }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private static void require(boolean condition, String explanation) {
        if (!condition) throw new AssertionError(explanation);
    }
}
