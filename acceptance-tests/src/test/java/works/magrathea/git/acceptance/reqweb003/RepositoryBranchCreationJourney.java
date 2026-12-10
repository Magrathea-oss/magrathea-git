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
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryBranchCreationJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REL = "urn:magrathea-git:rel:create-branch";
    private static final String FORM = "document.querySelector('[data-create-branch]')";
    private static final String SOURCE = "refs/heads/topic/reader's-choice";
    private static final String TAG = "refs/tags/selected-annotated";
    private static final String NAME = "work/from-branch";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private final String selected;
    private final String defaultCommit;
    private final HttpClient client = HttpClient.newHttpClient();

    RepositoryBranchCreationJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository,
            Path hosted, String selected, String defaultCommit) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        this.selected = selected;
        this.defaultCommit = defaultCommit;
    }

    void createInBrowser() throws Exception {
        require(advertised(repository).equals(origin.resolve(resource(repository)).toString()),
                "Writable Branches must advertise its exact branch command");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.waitForExpression("!!" + FORM, "The admitted branch form");
        browser.keyboardActivate("document.querySelector('[data-new-branch] summary')", "Open branch creation");
        browser.evaluate(FORM + ".elements.name.value=" + JSON.writeValueAsString(NAME));
        browser.evaluate(FORM + ".elements.startPoint.value=" + JSON.writeValueAsString(SOURCE));
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Create a branch at the exact source ref");
        browser.waitForText("Branch created.");
        browser.waitForExpression("document.activeElement?.hasAttribute('data-branch-creation-status')",
                "A successful branch action focuses its outcome");
        browser.waitForExpression("document.querySelector('[data-created-branch-code]')?.getAttribute('href') === "
                + "'#/repositories/" + repository + "/revision/" + selected + "/code'",
                "The receipt links to the exact captured commit");
        browser.waitForExpression("document.documentElement.scrollWidth <= innerWidth", "The branch form fits the mobile viewport");
    }

    void verifyRestart() throws Exception {
        require(git("rev-parse", "refs/heads/" + NAME).equals(selected) && git("rev-parse", SOURCE).equals(selected)
                && git("symbolic-ref", "HEAD").equals("refs/heads/main") && git("rev-parse", "HEAD").equals(defaultCommit),
                "Native Git lost a confirmed branch or moved an existing ref");
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-branch-row=\"refs/heads/" + NAME + "\"] a[data-branch-code]')",
                "The created branch appears following an ordinary restart");
    }

    void resolveOtherStarts() throws Exception {
        require(post(repository, "work/from-tag", TAG, origin.toString()) == 201
                && git("rev-parse", "refs/heads/work/from-tag").equals(git("rev-parse", TAG + "^{commit}")),
                "The annotated tag did not peel to the native commit");
        require(post(repository, "work/from-id", defaultCommit, origin.toString()) == 201
                && git("rev-parse", "refs/heads/work/from-id").equals(defaultCommit), "A direct Git commit ID did not resolve");
        String tagObject = git("rev-parse", TAG);
        require(!tagObject.equals(selected) && post(repository, "work/from-tag-id", tagObject, origin.toString()) == 201
                && git("rev-parse", "refs/heads/work/from-tag-id").equals(selected), "The tag object ID was not peeled");
        require(post(repository, "work/from-head", "HEAD", origin.toString()) == 201
                && git("rev-parse", "refs/heads/work/from-head").equals(defaultCommit), "HEAD did not select the actual default tip");

        git("symbolic-ref", "HEAD", "refs/heads/future-default");
        try {
            require(post(repository, "unborn-start", "HEAD", origin.toString()) == 422,
                    "An unborn default was accepted as a commit");
            require(post(repository, "future-default", SOURCE, origin.toString()) == 201
                    && git("symbolic-ref", "HEAD").equals("refs/heads/future-default")
                    && git("rev-parse", "HEAD").equals(selected), "Git did not birth the existing symbolic HEAD");
        } finally {
            git("symbolic-ref", "HEAD", "refs/heads/main");
        }

    }

    void rejectConflicts() throws Exception {
        git("update-ref", SOURCE, defaultCommit, selected);
        require(post(repository, "work/from-moved-source", SOURCE, origin.toString()) == 201
                && git("rev-parse", "refs/heads/work/from-moved-source").equals(defaultCommit),
                "The branch used a stale source observation instead of the current Git ref");
        require(post(repository, NAME, defaultCommit, origin.toString()) == 409
                && post(repository, "work", selected, origin.toString()) == 409
                && git("rev-parse", "refs/heads/" + NAME).equals(selected), "A name collision replaced an existing branch");
        var left = client.sendAsync(request(repository, "competing", selected, origin.toString()), HttpResponse.BodyHandlers.discarding());
        var right = client.sendAsync(request(repository, "competing", defaultCommit, origin.toString()), HttpResponse.BodyHandlers.discarding());
        int a = left.get(12, TimeUnit.SECONDS).statusCode();
        int b = right.get(12, TimeUnit.SECONDS).statusCode();
        require(((a == 201 && b == 409) || (b == 201 && a == 409))
                && git("rev-parse", "refs/heads/competing").equals(a == 201 ? selected : defaultCommit),
                "Concurrent creation did not produce one exact Git result");
    }

    void rejectInvalid() throws Exception {
        String refs = git("for-each-ref", "--format=%(refname) %(objectname)");
        require(post(repository, "HEAD", selected, origin.toString()) == 400
                && post(repository, "-command", selected, origin.toString()) == 400
                && post(repository, "bad..name", selected, origin.toString()) == 400, "Native Git branch-name constraints were bypassed");
        require(post(repository, "unsupported", "HEAD~1", origin.toString()) == 400
                && post(repository, "wrong-namespace", "refs/remotes/other/main", origin.toString()) == 400,
                "The web admitted an expression outside the exact start-point contract");
        require(post(repository, "unavailable", "refs/tags/not-here", origin.toString()) == 422
                && post(repository, "blob", "refs/tags/blob-only", origin.toString()) == 422
                && post(repository, "missing-id", "f".repeat(40), origin.toString()) == 422,
                "An unavailable or non-commit start point was accepted");
        require(post(repository, "other-origin", selected, "https://elsewhere.example.test") == 403
                && git("for-each-ref", "--format=%(refname) %(objectname)").equals(refs),
                "A rejected request changed Git refs");
    }

    void denyPush() throws Exception {
        require(post(repository, "push-denied", selected, origin.toString()) == 403 && advertised(repository).isEmpty(),
                "A retained request bypassed direct push");
        browser.reload();
        browser.waitForText(NAME);
        require(Boolean.TRUE.equals(browser.evaluate("!" + FORM)), "Read-only Branches still exposes creation");
    }

    void denyRead() throws Exception {
        require(post(repository, "read-denied", selected, origin.toString()) == 404
                && git("for-each-ref", "--format=%(refname)", "refs/heads/read-denied").isEmpty(), "A retained request bypassed READ");
    }

    void denyGoverned(BranchProtectionJourney fixture) throws Exception {
        require(advertised(fixture.repositoryId()).isEmpty()
                && post(fixture.repositoryId(), "web-governed", selected, origin.toString()) == 403
                && steps.runAt(List.of("git", "--git-dir", fixture.hosted().toString(), "for-each-ref", "--format=%(refname)",
                        "refs/heads/web-governed"), steps.gitEnvironment(), fixture.hosted()).isEmpty(),
                "A governed repository used the VANILLA command");
    }

    private String advertised(String id) throws Exception {
        var response = steps.get(resource(id) + "?branchLimit=64");
        require(response.statusCode() == 200, "Expected authorized Branches");
        return JSON.readTree(response.body()).path("_links").path(REL).path("href").asText();
    }

    private static String resource(String id) { return "/api/repositories/" + id + "/branches"; }

    private int post(String id, String name, String start, String requestOrigin) throws Exception {
        return client.send(request(id, name, start, requestOrigin), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private HttpRequest request(String id, String name, String start, String requestOrigin) {
        return HttpRequest.newBuilder(origin.resolve(resource(id))).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json").header("Origin", requestOrigin)
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("name", name, "startPoint", start))))
                .build();
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
