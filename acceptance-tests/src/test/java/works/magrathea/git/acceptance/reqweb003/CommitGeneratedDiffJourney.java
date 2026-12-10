package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CommitGeneratedDiffJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String DISCLOSURE = "document.querySelector('[data-generated-diff=\"src/auto.gen\"]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final Path seed;
    private final String repository;
    private final Map<String, String> environment;
    private String parent;
    private String selected;
    private String latest;
    private String limited;

    CommitGeneratedDiffJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path directory, Path hosted, String repository, Map<String, String> environment) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.seed = directory.resolve("generated-diff-seed");
        this.repository = repository;
        this.environment = environment;
    }

    void prepare() throws Exception {
        Files.createDirectories(seed.resolve("src"));
        git("init", "--initial-branch=main");
        write(".gitattributes", "*.gen linguist-generated\nmarked.txt linguist-generated\n"
                + "erase.txt linguist-generated\nmoving.txt linguist-generated\n");
        write("src/.gitattributes", "same.gen -linguist-generated\n");
        write("src/auto.gen", "previous generated text\n");
        write("src/same.gen", "old manual text\n");
        write("marked.txt", "previously marked text\n");
        write("erase.txt", "deleted generated text\n");
        write("moving.txt", "Unique unchanged move\n");
        parent = commit("Parent attributes");

        write(".gitattributes", "*.gen linguist-generated\nmarked.txt -linguist-generated\nactive.txt linguist-generated=true\n");
        write("src/auto.gen", "generated text from the selected commit\n");
        write("src/same.gen", "manual text remains in view\n");
        write("marked.txt", "explicitly unmarked now\n");
        write("active.txt", "attribute with a value\n");
        git("rm", "erase.txt");
        git("mv", "moving.txt", "moved.txt");
        selected = commit("Selected attributes and comparison");

        write(".gitattributes", "*.gen -linguist-generated\nmarked.txt linguist-generated\n");
        write("src/auto.gen", "different bytes at the current branch tip\n");
        latest = commit("Later classification from the default branch");
        write(".gitattributes", ("#" + "x".repeat(127) + "\n").repeat(520));
        write("src/auto.gen", "ordinary patch after the attribute limit\n");
        limited = commit("Oversized attribute source");

        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var target = new Git(repository)) {
            target.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
        Files.createDirectories(hosted.resolve("info"));
        Files.writeString(hosted.resolve("info/attributes"), "marked.txt linguist-generated\nsrc/auto.gen -linguist-generated\n");
    }

    void checkAttributes() throws Exception {
        require(nativeValue(parent, "erase.txt").equals("set") && nativeValue(selected, "src/auto.gen").equals("set")
                && nativeValue(selected, "src/same.gen").equals("unset") && nativeValue(selected, "active.txt").equals("true")
                && nativeValue(latest, "src/auto.gen").equals("unset"), "The native Git attribute fixture differs");
        var detail = inspect(selected, parent);
        for (String path : List.of("src/auto.gen", "erase.txt", "active.txt")) {
            require(row(detail, path).path("generated").asBoolean(), "The exact committed attributes did not identify " + path);
        }
        for (String path : List.of("marked.txt", "src/same.gen", "moved.txt")) {
            require(!row(detail, path).path("generated").asBoolean(), "Incorrect source tree or host attributes identified " + path);
        }
        require(row(detail, "moved.txt").path("oldPath").asText().equals("moving.txt")
                && detail.path("_links").has("urn:magrathea-git:rel:commit-patch"), "Generated classification changed rename or download eligibility");
    }

    void checkBrowser() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commits/" + selected + "/parents/" + parent);
        browser.waitForExpression("!!" + DISCLOSURE + " && !" + DISCLOSURE + ".open"
                + " && !document.body.innerText.includes('generated text from the selected commit')"
                + " && document.body.innerText.includes('manual text remains in view')", "Generated text is collapsed beside visible manual edits");
        browser.keyboardActivate(DISCLOSURE + ".querySelector('summary')", "Expand the generated patch");
        browser.waitForExpression(DISCLOSURE + ".open && document.body.innerText.includes('generated text from the selected commit')"
                + " && document.documentElement.scrollWidth<=document.documentElement.clientWidth", "The generated patch is readable after keyboard activation");
        browser.reload();
        browser.waitForExpression("!!" + DISCLOSURE + " && !" + DISCLOSURE + ".open && location.hash.endsWith('/parents/" + parent + "')",
                "Reload retains the selected generated comparison after the branch advances");
    }

    void checkLimit() throws Exception {
        var row = row(inspect(limited, latest), "src/auto.gen");
        require(!row.path("generated").asBoolean() && row.path("status").asText().equals("TEXT")
                && row.path("patch").asText().contains("+ordinary patch after the attribute limit"),
                "The attribute ceiling removed the authorized ordinary patch");
    }

    void checkRevoked() throws Exception {
        var response = steps.get(detailPath(selected, parent));
        require(response.statusCode() == 403 && !response.body().contains("src/auto.gen"), "Revoked READ disclosed generated file details");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + DISCLOSURE)), "The browser kept a denied generated diff disclosure");
    }

    private String detailPath(String commit, String base) {
        return "/api/repositories/" + repository + "/commit?commitId=" + commit + "&parentId=" + base;
    }

    private JsonNode inspect(String commit, String base) throws Exception {
        var response = steps.get(detailPath(commit, base));
        require(response.statusCode() == 200, "The selected comparison is unavailable");
        var body = JSON.readTree(response.body());
        require(body.path("objectId").asText().equals(commit) && body.path("base").asText().equals(base),
                "Classification used another commit or parent");
        return body;
    }

    private static JsonNode row(JsonNode detail, String path) {
        for (var row : detail.path("changes")) if (row.path("path").asText().equals(path)) return row;
        throw new AssertionError("Missing changed path " + path);
    }

    private String nativeValue(String commit, String path) throws Exception {
        return git("check-attr", "--source=" + commit, "linguist-generated", "--", path).strip().split(": ")[2];
    }

    private void write(String path, String content) throws Exception { Files.writeString(seed.resolve(path), content); }

    private String commit(String title) throws Exception {
        git("add", ".");
        git("commit", "-m", title);
        return git("rev-parse", "HEAD").strip();
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, environment, seed);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
