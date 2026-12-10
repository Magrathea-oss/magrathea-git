package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryWebFileLifecycleJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MAIN = "refs/heads/main";
    private static final String PATH = "docs/new/deep/entry.txt";
    private static final String TEXT = "First line — <draft>\nSecond line\n";
    private static final String CREATE_FORM = "document.querySelector('[data-file-create-form]')";
    private static final String DELETE_FORM = "document.querySelector('[data-file-delete-form]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String base;
    private final String historical;
    private final String principal;
    private final String api;
    private String refs;
    private String created;
    private String deleted;
    private Path oracle;

    RepositoryWebFileLifecycleJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path hosted, String repository, String base, String historical, String principal) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.repository = repository;
        this.base = base;
        this.historical = historical;
        this.principal = principal;
        this.api = "/api/repositories/" + repository;
    }

    void open() throws Exception {
        refs = git("for-each-ref", "--format=%(refname) %(objectname)");
        require(link(tree(base), "create-file").equals(origin + api + "/file-create")
                        && link(tree(git("rev-parse", historical + "^")), "create-file").isEmpty(),
                "A current directory needs the native create-file relation while a historical directory has none");
        browser.setViewport(390, 844, true);
        browser.navigate(page("tree/" + base + "/docs"));
        browser.keyboardActivate("document.querySelector('[data-create-file] summary')", "Open file creation from the exact directory");
        browser.waitForExpression(CREATE_FORM + "?.offsetWidth>0", "File creation form");
    }

    void create() {
        fill(CREATE_FORM, "path", "new/deep/entry.txt");
        fill(CREATE_FORM, "content", TEXT);
        fill(CREATE_FORM, "message", "Add the nested entry");
        browser.keyboardActivate(CREATE_FORM + ".querySelector('button[type=submit]')", "Commit the exact new file");
        browser.waitForText("First line — <draft>");
    }

    void verifyCreation() throws Exception {
        created = git("rev-parse", MAIN);
        require(!created.equals(base) && git("rev-parse", created + "^").equals(base)
                && git("show", "-s", "--format=%an", created).equals(principal)
                && rawGit("show", created + ":" + PATH).equals(TEXT)
                && git("diff-tree", "--no-commit-id", "-r", "--name-status", created).equals("A\t" + PATH),
                "The native commit must add only the exact path at the expected parent");
        oracle = Files.createTempDirectory(hosted.getParent().getParent().getParent(), "web-file-native-");
        steps.runAt(List.of("git", "clone", "--no-local", hosted.toString(), oracle.toString()), steps.gitEnvironment(), hosted);
        nativeIndex("checkout", "--detach", base);
        Files.createDirectories(oracle.resolve(PATH).getParent());
        Files.writeString(oracle.resolve(PATH), TEXT);
        nativeIndex("-c", "core.autocrlf=false", "add", "--", PATH);
        require(nativeIndex("write-tree").equals(git("rev-parse", created + "^{tree}"))
                        && git("ls-tree", base, "--", PATH).isEmpty(),
                "The published tree must match the native index and leave the pinned parent unchanged");
        browser.waitForExpression("location.hash.endsWith(" + JSON.writeValueAsString("/blob/" + created + "/" + PATH) + ")",
                "Creation opens the exact new file");
    }

    void delete() throws Exception {
        require(link(file(created, PATH), "delete-file").equals(origin + api + "/file-delete"), "The exact new file must offer deletion");
        String toggle = "document.querySelector('[data-delete-file] summary')";
        browser.keyboardActivate(toggle, "Review removal of the new file");
        browser.waitForExpression(DELETE_FORM + "?.offsetWidth>0 && " + DELETE_FORM + ".textContent.includes('" + PATH + "')",
                "Deletion confirmation identifies the file");
        browser.keyboardActivate(DELETE_FORM + ".querySelector('[data-cancel-file-delete]')", "Cancel file removal");
        browser.waitForExpression("document.querySelector('[data-delete-file]')?.open === false"
                + " && document.activeElement === " + toggle, "Cancellation closes the confirmation and restores focus");
        require(git("rev-parse", MAIN).equals(created), "Cancelling changed the branch");
        browser.keyboardActivate(toggle, "Reopen file removal");
        fill(DELETE_FORM, "message", "Remove the nested entry");
        browser.keyboardActivate(DELETE_FORM + ".querySelector('button[type=submit]')", "Commit removal of the exact file");
        browser.waitForExpression("location.hash.includes('/revision/') && location.hash.endsWith('/code')", "Deletion opens the pinned repository tree");
    }

    void verifyRestart() throws Exception {
        deleted = git("rev-parse", MAIN);
        nativeIndex("checkout", "--detach", created);
        nativeIndex("rm", "--", PATH);
        require(git("rev-parse", deleted + "^").equals(created) && git("rev-parse", deleted + "^{tree}").equals(nativeIndex("write-tree"))
                && git("rev-parse", deleted + "^{tree}").equals(git("rev-parse", base + "^{tree}"))
                && git("diff-tree", "--no-commit-id", "-r", "--name-status", deleted).equals("D\t" + PATH)
                && git("for-each-ref", "--format=%(refname) %(objectname)").equals(refs.replace(MAIN + " " + base, MAIN + " " + deleted)),
                "Deletion must prune empty directories and leave all other native refs and entries intact");
        git("fsck", "--strict", "--no-dangling");
        require(steps.get(api + "/file?commitId=" + deleted + "&path=" + PATH).statusCode() == 404
                && link(file(created, PATH), "delete-file").isEmpty()
                && rawGit("show", created + ":" + PATH).equals(TEXT), "The file must remain readable only at its historical revision");
        browser.reload();
        browser.waitForExpression("location.hash.includes('" + deleted + "') && document.documentElement.scrollWidth<=innerWidth",
                "Pinned post-deletion tree survives restart without mobile overflow");
        browser.waitForText("README.md");
    }

    void rejectChanges() throws Exception {
        require(request("POST", "file-create", base, "docs/stale.txt", origin.toString()) == 409
                && request("DELETE", "file-delete", created, PATH, origin.toString()) == 409
                && request("POST", "file-create", deleted, "docs/guide.txt", origin.toString()) == 409
                && request("POST", "file-create", deleted, "docs", origin.toString()) == 409
                && request("POST", "file-create", deleted, "docs/guide.txt/child", origin.toString()) == 409
                && request("POST", "file-create", deleted, "docs/../new.txt", origin.toString()) == 400
                && request("DELETE", "file-delete", deleted, "docs", origin.toString()) == 422
                && request("DELETE", "file-delete", deleted, PATH, origin.toString()) == 422
                && request("POST", "file-create", deleted, "docs/blocked.txt", "https://foreign.invalid") == 403,
                "A stale, invalid, foreign or colliding command was not rejected precisely");
        unchanged();
    }

    void denyWrite() throws Exception {
        require(link(tree(deleted), "create-file").isEmpty() && link(file(deleted, "docs/guide.txt"), "delete-file").isEmpty(),
                "A viewer was offered a file mutation");
        require(request("POST", "file-create", deleted, "blocked.txt", origin.toString()) == 403
                && request("DELETE", "file-delete", deleted, "docs/guide.txt", origin.toString()) == 403,
                "A viewer published a file mutation");
        unchanged();
    }

    void denyRead() throws Exception {
        require(request("POST", "file-create", deleted, "blocked.txt", origin.toString()) == 404
                && request("DELETE", "file-delete", deleted, "docs/guide.txt", origin.toString()) == 404,
                "A revoked reader obtained a file mutation result");
        unchanged();
    }

    private void unchanged() throws Exception {
        require(git("rev-parse", MAIN).equals(deleted), "A rejected command changed the native branch");
    }

    private String page(String route) { return origin + "/#/repositories/" + repository + "/" + route; }

    private void fill(String form, String field, String value) {
        browser.evaluate(form + ".elements." + field + ".value=" + JSON.writeValueAsString(value));
    }

    private JsonNode tree(String commit) throws Exception { return read("/tree?commitId=" + commit + "&path=docs"); }
    private JsonNode file(String commit, String path) throws Exception { return read("/file?commitId=" + commit + "&path=" + path); }

    private JsonNode read(String suffix) throws Exception {
        var response = steps.get(api + suffix);
        require(response.statusCode() == 200, "Expected an authorized snapshot " + suffix);
        return JSON.readTree(response.body());
    }

    private static String link(JsonNode body, String name) {
        return body.path("_links").path("urn:magrathea-git:rel:" + name).path("href").asText();
    }

    private int request(String method, String endpoint, String commit, String path, String source) throws Exception {
        var fields = new HashMap<>(Map.of("branch", MAIN, "commitId", commit, "path", path, "message", "Try file change"));
        if ("POST".equals(method)) fields.put("content", TEXT);
        var command = HttpRequest.newBuilder(origin.resolve(api + "/" + endpoint)).timeout(Duration.ofSeconds(12))
                .header("Origin", source).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(fields))).build();
        return client.send(command, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String nativeIndex(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "-C", oracle.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), oracle).strip();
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
