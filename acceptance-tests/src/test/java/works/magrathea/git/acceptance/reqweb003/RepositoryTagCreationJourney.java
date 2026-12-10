package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryTagCreationJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REL = "urn:magrathea-git:rel:create-lightweight-tag";
    private static final String FORM = "document.querySelector('[data-create-lightweight-tag]')";
    private static final String TAG = "release/v2";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private final String selected;
    private final String defaultCommit;
    private final String blob;
    private final HttpClient client = HttpClient.newHttpClient();
    private URI commandUri;

    RepositoryTagCreationJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository,
            Path hosted, String selected, String defaultCommit, String blob) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        this.selected = selected;
        this.defaultCommit = defaultCommit;
        this.blob = blob;
    }

    void create() throws Exception {
        require(git("rev-parse", "HEAD").equals(defaultCommit) && !defaultCommit.equals(selected), "Distinct native Git commits required");
        String offered = advertisedCommand();
        require(origin.resolve(inventory()).toString().equals(offered), "Writable Tags must advertise its exact creation command");
        commandUri = URI.create(offered);
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/tags");
        browser.waitForExpression("!!" + FORM, "An admitted lightweight-tag form");
        browser.keyboardActivate("document.querySelector('[data-new-tag] summary')", "Open the lightweight tag form");
        browser.evaluate(FORM + ".elements.name.value='" + TAG + "'");
        browser.evaluate(FORM + ".elements.commitId.value='" + selected + "'");
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Create a tag at the full selected commit");
        browser.waitForText("Lightweight tag created.");
        browser.waitForExpression("document.querySelector('[data-created-tag-code]')?.getAttribute('href') === "
                + "'#/repositories/" + repository + "/revision/" + selected + "/code'",
                "The successful receipt links to the exact selected commit independently of the list");
        browser.waitForExpression("document.activeElement?.hasAttribute('data-tag-creation-status')",
                "Submitting the tag moves focus to the confirmed result");
        browser.waitForExpression("document.documentElement.scrollWidth <= innerWidth",
                "The created tag and no-login form fit the mobile view");
    }

    void inspect() throws Exception {
        String ref = "refs/tags/" + TAG;
        require(git("rev-parse", ref).equals(selected) && git("cat-file", "-t", ref).equals("commit")
                && git("rev-parse", "HEAD").equals(defaultCommit),
                "Native Git must see a direct tag to the selected commit with the default unchanged");
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-tag-row=\"refs/tags/release/v2\"] a[data-tag-code]')",
                "The reloaded inventory follows the native tag");
    }

    void conflicts() throws Exception {
        require(post(TAG, defaultCommit, origin.toString()).statusCode() == 409, "A stale expected absence must conflict");
        require(post(TAG, selected, origin.toString()).statusCode() == 409, "An existing identical ref is still a conflict");
        var left = client.sendAsync(request("competing", defaultCommit, origin.toString()), HttpResponse.BodyHandlers.ofString());
        var right = client.sendAsync(request("competing", selected, origin.toString()), HttpResponse.BodyHandlers.ofString());
        int a = left.get(12, TimeUnit.SECONDS).statusCode();
        int b = right.get(12, TimeUnit.SECONDS).statusCode();
        require((a == 201 && b == 409 || a == 409 && b == 201)
                && git("rev-parse", "refs/tags/competing").equals(a == 201 ? defaultCommit : selected)
                && git("rev-parse", "refs/tags/" + TAG).equals(selected), "Competing writes did not preserve the first successful Git result");
    }

    void invalid() throws Exception {
        require(post("bad..name", selected, origin.toString()).statusCode() == 400, "An invalid Git ref name was accepted");
        require(post("blob-target", blob, origin.toString()).statusCode() == 422, "A blob was accepted as a commit target");
        require(post("absent-target", "f".repeat(40), origin.toString()).statusCode() == 422, "A missing commit was accepted");
        require(post("foreign-origin", selected, "https://elsewhere.example.test").statusCode() == 403, "A foreign request created a tag");
        var refs = git("for-each-ref", "--format=%(refname)", "refs/tags/");
        require(!refs.contains("bad..name") && !refs.contains("blob-target") && !refs.contains("absent-target") && !refs.contains("foreign-origin"),
                "A failure left a Git ref behind");
    }

    void denyPush() throws Exception {
        require(post("push-denied", selected, origin.toString()).statusCode() == 403, "A retained action bypassed current push");
        require(advertisedCommand().isEmpty(), "A read-only Tags page still advertises creation");
        browser.reload();
        browser.waitForText(TAG);
        require(Boolean.TRUE.equals(browser.evaluate("!" + FORM)), "A revoked action remained in the tag inventory");
        require(git("for-each-ref", "--format=%(refname)", "refs/tags/push-denied").isEmpty(), "Denied push mutated Git");
    }

    void denyRead() throws Exception {
        require(post("read-denied", selected, origin.toString()).statusCode() == 404, "Missing current READ did not conceal the repo");
        require(git("for-each-ref", "--format=%(refname)", "refs/tags/read-denied").isEmpty(), "Denied READ mutated Git");
    }

    private String advertisedCommand() throws Exception {
        var response = steps.get(inventory() + "?tagLimit=64");
        require(response.statusCode() == 200, "Expected the authorized tag inventory");
        return JSON.readTree(response.body()).path("_links").path(REL).path("href").asText();
    }

    private String inventory() { return "/api/repositories/" + repository + "/tags"; }

    private HttpRequest request(String tag, String commit, String requestOrigin) {
        return HttpRequest.newBuilder(commandUri).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json").header("Origin", requestOrigin)
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("name", tag, "commitId", commit))))
                .build();
    }

    private HttpResponse<String> post(String tag, String commit, String requestOrigin) throws Exception {
        return client.send(request(tag, commit, requestOrigin), HttpResponse.BodyHandlers.ofString());
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError("The native Git command timed out");
        }
        String result = new String(process.getInputStream().readNBytes(4096), StandardCharsets.UTF_8).strip();
        require(process.exitValue() == 0, "Native Git failed: " + result);
        return result;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
