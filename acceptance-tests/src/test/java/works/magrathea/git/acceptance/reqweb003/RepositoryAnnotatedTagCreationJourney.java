package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryAnnotatedTagCreationJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REL = "urn:magrathea-git:rel:create-annotated-tag";
    private static final String FORM = "document.querySelector('[data-create-lightweight-tag]')";
    private static final String NAME = "release/annotated";
    private static final String REF = "refs/tags/" + NAME;
    private static final String MESSAGE = "Café release\n\n# Literal notes  \nSecond line";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private final String selected;
    private final String defaultCommit;
    private final String blob;
    private final String administrator;
    private final HttpClient client = HttpClient.newHttpClient();
    private String tagObject;

    RepositoryAnnotatedTagCreationJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path hosted, String selected, String defaultCommit, String blob, String administrator) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        this.selected = selected;
        this.defaultCommit = defaultCommit;
        this.blob = blob;
        this.administrator = administrator;
    }

    void create() throws Exception {
        require(origin.resolve(inventory()).toString().equals(advertisedCommand()),
                "Writable Tags must advertise its exact annotated creation command");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/tags");
        browser.waitForExpression("!!" + FORM, "The admitted tag editor");
        browser.keyboardActivate("document.querySelector('[data-new-tag] summary')", "Open the tag editor");
        browser.pressTab();
        browser.waitForExpression("document.activeElement === " + FORM + ".elements.annotated",
                "The native tag type checkbox follows the New tag control");
        browser.pressSpace();
        browser.waitForExpression(FORM + ".elements.message.required", "An annotated tag requires the message");
        browser.evaluate(FORM + ".elements.name.value=" + JSON.writeValueAsString(NAME));
        browser.evaluate(FORM + ".elements.commitId.value=" + JSON.writeValueAsString(selected));
        browser.evaluate(FORM + ".elements.message.value=" + JSON.writeValueAsString(MESSAGE));
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Publish the annotation at the selected commit");
        browser.waitForText("Annotated tag created.");
        browser.waitForExpression("document.activeElement?.hasAttribute('data-tag-creation-status')",
                "Submitting the tag moves focus to its result");
        browser.waitForExpression("document.querySelector('[data-created-tag-code]')?.getAttribute('href') === "
                + "'#/repositories/" + repository + "/revision/" + selected + "/code'",
                "The receipt goes to the selected commit");
        browser.waitForExpression("document.documentElement.scrollWidth <= innerWidth", "Tags fits the mobile view");
        tagObject = git("rev-parse", REF).strip();
        require(!tagObject.equals(selected) && tagObject.matches("[a-f0-9]{40}"), "Git must publish a distinct tag object");
        Path fanout = hosted.resolve("objects").resolve(tagObject.substring(0, 2));
        require(Files.getPosixFilePermissions(fanout).equals(PosixFilePermissions.fromString("rwx------"))
                && Files.getPosixFilePermissions(fanout.resolve(tagObject.substring(2)))
                        .equals(PosixFilePermissions.fromString("rw-------")),
                "The native tag object and fanout must be private");
    }

    void inspectAfterRestart() throws Exception {
        require(git("cat-file", "-t", REF).strip().equals("tag")
                && git("rev-parse", REF).strip().equals(tagObject)
                && git("rev-parse", REF + "^{}").strip().equals(selected)
                && git("rev-parse", "HEAD").strip().equals(defaultCommit), "Native Git must retain both object identities and HEAD");
        String object = git("cat-file", "-p", tagObject);
        String[] parts = object.split("\n\n", 2);
        require(parts.length == 2 && parts[0].matches("object " + selected + "\ntype commit\ntag " + NAME
                + "\ntagger " + administrator + " <tags@localhost> [0-9]+ \\+0000") && parts[1].equals(MESSAGE),
                "Native Git must preserve the admitted tagger and the exact verbatim UTF-8 annotation");
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-tag-row=\"refs/tags/release/annotated\"] a[data-tag-code]')",
                "The restarted web inventory reads the native tag");
        var response = steps.get(inventory() + "?tagLimit=64&q=release%2Fannotated");
        require(response.statusCode() == 200, "Expected the filtered tag inventory after restart");
        var row = JSON.readTree(response.body()).at("/tags/items/0");
        require(row.path("fullDirectOid").asText().equals(tagObject) && row.path("fullPeeledOid").asText().equals(selected)
                && row.path("form").asText().equals("annotated")
                && row.path("annotation").path("signaturePresent").isBoolean()
                && !row.path("annotation").path("signaturePresent").asBoolean(), "Inventory must retain the direct and peeled Git identities");
    }

    void rejectInvalid() throws Exception {
        String before = git("for-each-ref", "--format=%(refname) %(objectname)", "refs/tags/");
        require(post(command(NAME, defaultCommit, "Replacement"), origin.toString()) == 409, "A duplicate replaced the native object");
        require(post(command("release", selected, "Prefix conflict"), origin.toString()) == 409, "A Git namespace conflict was accepted");
        require(post(command("blank", selected, " \n "), origin.toString()) == 400, "A blank annotation was accepted");
        require(post(command("oversize", selected, "é".repeat(4097)), origin.toString()) == 400, "The UTF-8 write ceiling was bypassed");
        require(post(command("signature", selected, "Literal note\n-----BEGIN SSH SIGNATURE-----\nclaimed"),
                origin.toString()) == 400, "A signature marker entered through the unsigned command");
        require(post(command("blob-annotation", blob, MESSAGE), origin.toString()) == 422, "A non-commit target was accepted");
        require(post(Map.of("name", "impersonated", "commitId", selected, "message", MESSAGE, "tagger", "Someone else"),
                origin.toString()) == 400, "The browser can substitute an identity");
        require(post(command("foreign", selected, MESSAGE), "https://elsewhere.example.test") == 403,
                "A foreign browser origin can create a tag");
        require(git("for-each-ref", "--format=%(refname) %(objectname)", "refs/tags/").equals(before),
                "At least one rejected command changed a Git ref");
    }

    void denyPush() throws Exception {
        require(post(command("push-denied", selected, MESSAGE), origin.toString()) == 403 && advertisedCommand().isEmpty(),
                "The retained command bypassed current push or stayed available");
        require(git("for-each-ref", "--format=%(refname)", "refs/tags/push-denied").isEmpty(), "Denied push mutated Git");
    }

    void denyRead() throws Exception {
        require(post(command("read-denied", selected, MESSAGE), origin.toString()) == 404,
                "The retained command bypassed current read");
        require(git("for-each-ref", "--format=%(refname)", "refs/tags/read-denied").isEmpty(), "Denied read mutated Git");
    }

    private String advertisedCommand() throws Exception {
        var response = steps.get(inventory() + "?tagLimit=64");
        require(response.statusCode() == 200, "Expected the authorized tag inventory");
        return JSON.readTree(response.body()).path("_links").path(REL).path("href").asText();
    }

    private String inventory() { return "/api/repositories/" + repository + "/tags"; }

    private static Map<String, String> command(String tag, String commit, String message) {
        return Map.of("name", tag, "commitId", commit, "message", message);
    }

    private int post(Map<String, String> command, String requestOrigin) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(inventory())).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json").header("Origin", requestOrigin)
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(command))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), hosted);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
