package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryWebEditJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PATH = "docs/guide.txt";
    private static final String MAIN = "refs/heads/main";
    private static final String TEXT = "Updated guide — literal <script>\nSecond line.\n";
    private static final String MESSAGE = "Update the guide";
    private static final String FORM = "document.querySelector('[data-file-edit-form]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String original;
    private final String older;
    private final String principal;
    private final String api;
    private String published;
    private String initialRefs;

    RepositoryWebEditJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path hosted,
            String repository, String original, String older, String principal) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.repository = repository;
        this.original = original;
        this.older = older;
        this.principal = principal;
        this.api = "/api/repositories/" + repository;
    }

    void open() throws Exception {
        initialRefs = git("for-each-ref", "--format=%(refname) %(objectname)");
        require(editRelation(original).equals(origin + api + "/file-edit") && editRelation(git("rev-parse", older + "^")).isEmpty(),
                "The current editable text needs an admitted edit relation and historical text stays read-only");
        browser.setViewport(390, 844, true);
        browser.navigate(browserFile(original));
        openEditor();
        browser.waitForExpression(FORM + ".elements.content.value==='Selected guide\\n'", "The editor starts at the captured Git content");
    }

    void save() {
        input(TEXT, MESSAGE);
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Commit the exact edited file");
        browser.waitForText("Second line.");
        browser.waitForExpression("!location.hash.includes('" + original + "')", "Published file opens at the new commit");
    }

    void verifyRestart() throws Exception {
        published = git("rev-parse", MAIN);
        require(!published.equals(original) && git("rev-parse", published + "^").equals(original)
                && git("show", "-s", "--format=%s", published).equals(MESSAGE)
                && git("show", "-s", "--format=%an", published).equals(principal)
                && git("show", "-s", "--format=%cn", published).equals(principal)
                && git("diff-tree", "--no-commit-id", "-r", "--name-only", published).equals(PATH)
                && rawGit("show", published + ":" + PATH).equals(TEXT)
                && git("for-each-ref", "--format=%(refname) %(objectname)").equals(initialRefs.replace(MAIN + " " + original, MAIN + " " + published)),
                "Native Git did not record the exact author, parent, bytes and one changed path");
        require(rawGit("show", original + ":" + PATH).equals("Selected guide\n"), "The pinned original changed");
        browser.reload();
        browser.waitForText("Second line.");
        browser.waitForExpression("location.hash.includes('" + published + "') && document.documentElement.scrollWidth <= innerWidth",
                "The pinned edited file survived restart on mobile");
    }

    void conflict() throws Exception {
        openEditor();
        input("Draft retained across a conflict\n", "Stale edit");
        git("update-ref", MAIN, older, published);
        OpeningReviewJourney.finishHostedFixture(hosted);
        try {
            browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Submit the stale captured edit");
            browser.waitForText("The default branch changed.");
            browser.waitForExpression(FORM + ".elements.content.value==='Draft retained across a conflict\\n'"
                    + " && " + FORM + ".elements.message.value==='Stale edit'", "The editor retains the attempted draft");
            require(git("rev-parse", MAIN).equals(older), "The stale edit overwrote a newer ref");
        } finally {
            git("update-ref", MAIN, published, older);
            OpeningReviewJourney.finishHostedFixture(hosted);
        }

        String alternate = "refs/heads/same-commit";
        git("update-ref", alternate, published);
        git("symbolic-ref", "HEAD", alternate);
        OpeningReviewJourney.finishHostedFixture(hosted);
        try {
            require(put(MAIN, published, PATH, "Stale symbolic target\n", origin.toString()) == 409
                    && git("rev-parse", MAIN).equals(published) && git("rev-parse", alternate).equals(published),
                    "An edit ignored a changed symbolic HEAD pointing at the same commit");
        } finally {
            git("symbolic-ref", "HEAD", MAIN);
            git("update-ref", "-d", alternate, published);
            OpeningReviewJourney.finishHostedFixture(hosted);
        }
    }

    void rejectInvalid() throws Exception {
        require(put(MAIN, published, "../config", "No\n", origin.toString()) == 400
                && put(MAIN, published, PATH, "bad\u0000text", origin.toString()) == 400
                && put(MAIN, published, PATH, TEXT, origin.toString()) == 409
                && put("refs/tags/selected-lightweight", published, PATH, "No\n", origin.toString()) == 400
                && put(MAIN, published, PATH, "No\n", "https://foreign.invalid") == 403
                && git("rev-parse", MAIN).equals(published), "An invalid, empty-effect or foreign edit published a ref");
    }

    void denyWrite() throws Exception {
        require(editRelation(published).isEmpty() && put(MAIN, published, PATH, "No\n", origin.toString()) == 403,
                "A viewer obtained the edit capability");
    }

    void denyRead() throws Exception {
        require(put(MAIN, published, PATH, "No\n", origin.toString()) == 404 && git("rev-parse", MAIN).equals(published),
                "Revoked READ did not conceal the write");
    }

    private void openEditor() {
        browser.keyboardActivate("document.querySelector('[data-edit-file] summary')", "Open the exact file editor");
        browser.waitForExpression("!!" + FORM + " && " + FORM + ".offsetWidth>0", "Editable file form");
    }

    private void input(String content, String message) {
        browser.evaluate(FORM + ".elements.content.value=" + JSON.writeValueAsString(content)
                + "; " + FORM + ".elements.message.value=" + JSON.writeValueAsString(message));
    }

    private String browserFile(String commit) { return origin + "/#/repositories/" + repository + "/blob/" + commit + "/" + PATH; }

    private String editRelation(String commit) throws Exception {
        var response = steps.get(api + "/file?commitId=" + commit + "&path=docs%2Fguide.txt");
        require(response.statusCode() == 200, "Expected an admitted file snapshot");
        return JSON.readTree(response.body()).path("_links").path("urn:magrathea-git:rel:edit-file").path("href").asText();
    }

    private int put(String branch, String commit, String path, String content, String requestOrigin) throws Exception {
        var command = JSON.writeValueAsString(Map.of("branch", branch, "commitId", commit,
                "path", path, "content", content, "message", "Test exact edit"));
        var request = HttpRequest.newBuilder(origin.resolve(api + "/file-edit"))
                .timeout(Duration.ofSeconds(12)).header("Origin", requestOrigin).header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(command)).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String git(String... arguments) throws Exception { return rawGit(arguments).strip(); }

    private String rawGit(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), hosted);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
