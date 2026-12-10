package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class SymlinkJourney {
    private static final String LINK = "links/through";
    private static final String TARGET = "redirect/../picked.md";
    private static final String CONTENT = "Content reached after resolving the nested Git link";
    private static final String REL = "urn:magrathea-git:rel:symlink";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path seed;
    private final JsonMapper json = JsonMapper.builder().build();
    private String pinned;
    private String href;

    SymlinkJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository, Path seed) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.seed = seed;
    }

    void publish() throws Exception {
        Files.createDirectories(seed.resolve("actual/nested"));
        Files.createDirectories(seed.resolve("links"));
        Files.writeString(seed.resolve("actual/picked.md"), CONTENT + "\n");
        Files.writeString(seed.resolve("actual/nested/entry.md"), "Nested target\n");
        Files.writeString(seed.resolve("links/picked.md"), "Wrong lexical target\n");
        symlink(LINK, TARGET);
        symlink("links/redirect", "../actual/nested");
        symlink("links/folder", "../actual/nested");
        symlink("links/root", "..");
        symlink("links/outside", "../../outside");
        symlink("links/absolute", "/outside");
        symlink("links/missing", "lost.md");
        symlink("links/loop-a", "loop-b");
        symlink("links/loop-b", "loop-a");
        require(Files.readString(seed.resolve(LINK)).equals(CONTENT + "\n"), "POSIX link traversal fixture is wrong");
        pinned = commit("Record symbolic links and their targets");
        steps.updateComparisonBranch(pinned);
    }

    void verify() throws Exception {
        var entries = read(api("/tree?commitId=" + pinned + "&path=links")).path("entries");
        var link = entries.valueStream().filter(item -> LINK.equals(item.path("path").asText())).findFirst().orElseThrow();
        href = link.path("_links").path(REL).path("href").asText();
        require(!href.isBlank() && !link.path("_links").has("urn:magrathea-git:rel:file"),
                "The Git symbolic link lacks its own exact advertised relation");
        var result = read(href);
        var nativeBlob = git("rev-parse", pinned + ":" + LINK);
        require(result.path("repositoryId").asText().equals(repository) && result.path("commitId").asText().equals(pinned)
                && result.path("path").asText().equals(LINK) && result.path("objectId").asText().equals(nativeBlob)
                && result.path("target").asText().equals(git("cat-file", "-p", nativeBlob))
                && result.path("destination").path("path").asText().equals("actual/picked.md")
                && result.path("destination").path("kind").asText().equals("BLOB")
                && result.path("status").asText().equals("RESOLVED"),
                "The symbolic link read did not match the committed blob and in-tree destination");
        require(steps.get(href.replace("/symlink?", "/file?")).statusCode() == 404 && steps.get(href + "&path=README.md").statusCode() == 400,
                "The symbolic link accepted a blob read or ambiguous selection");
        var folder = read(detail("links/folder")).path("destination");
        require(folder.path("kind").asText().equals("TREE") && folder.path("path").asText().equals("actual/nested"),
                "An in-tree directory target was not retained");
        require(read(detail("links/root")).path("destination").path("path").asText("missing").isEmpty(), "The Git root was not selectable");
    }

    void follow() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(shell() + "/tree/" + pinned + "/links");
        var link = "document.querySelector('[data-root-entry=\"links/through\"] a[data-hal-relation$=symlink]')";
        browser.waitForExpression("!!" + link, "The directory advertises its symbolic link");
        browser.keyboardActivate(link, "Inspect the pinned symbolic link");
        browser.waitForText(TARGET);
        String address = browser.evaluate("location.hash").toString();
        require(address.endsWith("/symlink/" + pinned + "/links/through"), "The detail location lost the superproject commit");
        Files.delete(seed.resolve(LINK));
        symlink(LINK, "picked.md");
        steps.updateComparisonBranch(commit("Advance the branch with another link target"));
        browser.reload();
        browser.waitForText(TARGET);
        browser.keyboardActivate("document.querySelector('[data-symlink-destination]')", "Follow the pinned in-tree target");
        browser.waitForText(CONTENT);
        require(browser.evaluate("location.hash").toString().endsWith("/blob/" + pinned + "/actual/picked.md"),
                "Following the link substituted an updated commit or a lexical target");
        browser.back();
        browser.waitForText(TARGET);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=innerWidth")), "The detail overflowed the viewport");
        browser.navigate(shell() + "/symlink/" + pinned + "/links/folder");
        browser.waitForText("Open actual/nested");
        browser.keyboardActivate("document.querySelector('[data-symlink-destination]')", "Follow the pinned directory target");
        browser.waitForText("entry.md");
        require(browser.evaluate("location.hash").toString().endsWith("/tree/" + pinned + "/actual/nested"),
                "The linked directory did not use the selected commit");
        browser.navigate(shell() + "/file-tree/" + pinned);
        browser.waitForExpression("!!document.querySelector('[data-file-tree-next=\"\"]')", "The root tree has a continuation");
        browser.evaluate("document.querySelector('.file-tree [role=treeitem][tabindex=\"0\"]').focus()");
        browser.pressKey("End", "End", 35);
        browser.pressEnter();
        browser.waitForExpression("!!document.querySelector('[data-file-tree-path=links]')", "The later tree page shows the link directory");
        focusTreeEntry("links");
        browser.pressEnter();
        browser.waitForExpression("!!document.querySelector('[data-file-tree-path=\"links/through\"]')", "The expandable tree shows the link");
        focusTreeEntry(LINK);
        browser.pressEnter();
        browser.waitForText(TARGET);
        require(address.equals(browser.evaluate("location.hash")), "The expandable tree used a different link identity");
    }

    private void focusTreeEntry(String path) {
        for (int index = 0; index < 64; index++) {
            if (path.equals(browser.evaluate("document.activeElement.dataset.fileTreePath ?? ''"))) return;
            browser.pressKey("ArrowDown", "ArrowDown", 40);
        }
        throw new AssertionError("Tree keyboard navigation did not reach " + path);
    }

    void verifyLimits() throws Exception {
        for (var expectation : Map.of("absolute", "EXTERNAL", "outside", "EXTERNAL", "missing", "MISSING", "loop-a", "LIMIT_REACHED").entrySet()) {
            var link = read(detail("links/" + expectation.getKey()));
            require(link.path("status").asText().equals(expectation.getValue()) && link.has("target") && !link.has("destination"),
                    "An unresolved target offered a different destination or concealed its recorded text");
        }
        steps.removeCurrentRepositoryReadGrant();
        var response = steps.get(href);
        require(response.statusCode() == 403 && !response.body().contains(TARGET), "Revoked repository READ exposed the symbolic link");
        browser.reload();
        browser.waitForText("Repository unavailable");
    }

    private String detail(String path) { return api("/symlink?commitId=" + pinned + "&path=" + path.replace("/", "%2F")); }
    private String shell() { return origin + "/#/repositories/" + repository; }
    private String api(String path) { return "/api/repositories/" + repository + path; }
    private void symlink(String path, String target) throws Exception { Files.createSymbolicLink(seed.resolve(path), Path.of(target)); }

    private String commit(String message) throws Exception {
        git("add", "--all");
        git("-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "-m", message);
        return git("rev-parse", "HEAD");
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1"), seed).strip();
    }

    private JsonNode read(String location) throws Exception {
        var response = steps.get(location);
        require(response.statusCode() == 200, "Expected HTTP 200 for " + location + ", got " + response.statusCode());
        return json.readTree(response.body());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
