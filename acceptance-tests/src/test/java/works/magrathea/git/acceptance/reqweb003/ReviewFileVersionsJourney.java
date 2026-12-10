package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewFileVersionsJourney {
    private static final String OLD = "zz-review/old name ü.txt";
    private static final String RENAMED = "zz-review/renamed # ü.txt";
    private static final String DELETED = "zz-review/removed.txt";
    private static final String REPLACED = "zz-review/type.txt";
    private static final String SUBMODULE = "zz-review/vendor";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path directory;
    private final Path seed;
    private final Path data;
    private final URI origin;
    private final String repository;
    private final String principal;
    private final JsonMapper json = JsonMapper.builder().build();
    private String base;
    private String head;
    private String target;
    private String foreign;
    private String review;
    private String previousFileRead;

    ReviewFileVersionsJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path directory,
            Path data, URI origin, String repository, String principal) {
        this.steps = steps;
        this.browser = browser;
        this.directory = directory;
        this.seed = directory.resolve("revision-seed");
        this.data = data;
        this.origin = origin;
        this.repository = repository;
        this.principal = principal;
    }

    String head() { return head; }
    String target() { return target; }

    void seed(String startingCommit) throws Exception {
        Path dependency = Files.createDirectory(directory.resolve("navigation-vendor"));
        git(dependency, "init", "--initial-branch=main");
        foreign = commit(dependency, "Separate repository revision");
        git(seed, "switch", "--detach", startingCommit);
        Files.createDirectory(seed.resolve("zz-review"));
        String original = "Base navigation text\n";
        Files.writeString(seed.resolve(OLD), original.repeat(10));
        Files.writeString(seed.resolve(DELETED), "Historical deleted file\n");
        Files.writeString(seed.resolve(REPLACED), "Regular file before replacement\n");
        git(seed, "add", "--", "zz-review");
        base = commit(seed, "Record merge-base file entries");
        git(seed, "switch", "-C", "main", base);
        git(seed, "mv", "--", OLD, RENAMED);
        Files.writeString(seed.resolve(RENAMED), "Source navigation addition\n", StandardOpenOption.APPEND);
        Files.delete(seed.resolve(DELETED));
        Files.delete(seed.resolve(REPLACED));
        Files.createSymbolicLink(seed.resolve(REPLACED), Path.of("renamed # ü.txt"));
        Path earlier = Files.createDirectory(seed.resolve("zz-before-files"));
        for (int index = 0; index < 32; index++) {
            Files.writeString(earlier.resolve(String.format(Locale.ROOT, "%02d.txt", index)), "File page prefix " + index + "\n");
        }
        git(seed, "add", "--all");
        git(seed, "update-index", "--add", "--cacheinfo", "160000," + foreign + "," + SUBMODULE);
        head = commit(seed, "Rename, remove and replace recorded file entries");
        git(seed, "switch", "-C", "topic/reader's-choice", base);
        Files.writeString(seed.resolve(OLD), "Target-only content\n");
        git(seed, "add", "--", OLD);
        target = commit(seed, "Diverge on the target ref");
        require(git(seed, "merge-base", head, target).equals(base) && !base.equals(target),
                "The fixture needs a distinct merge base and target tip");
    }

    void verify(String reviewId) throws Exception {
        review = reviewId;
        var response = steps.get(filesApi());
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").equals("no-store"),
                "The recorded file window was unavailable");
        var page = json.readTree(response.body());
        require(page.path("filePage").asInt() == 2 && page.path("target").asText().equals(target)
                && page.path("base").asText().equals(base) && page.path("head").asText().equals(head),
                "The file window lost the exact reviewed commits");
        String nativeChanges = git(seed, "diff", "--name-status", "-z", "-M60%", base, head);
        require(nativeChanges.contains("\0" + OLD + "\0" + RENAMED + "\0"), "Native Git did not detect the rename");
        previousFileRead = version(file(page, OLD), "before", base, OLD, "FILE", "file", "100644");
        version(file(page, RENAMED), "after", head, RENAMED, "FILE", "file", "100644");
        var deleted = file(page, DELETED);
        version(deleted, "before", base, DELETED, "FILE", "file", "100644");
        require(!deleted.has("after"), "A deleted path advertised a source version");
        var replaced = file(page, REPLACED);
        version(replaced, "before", base, REPLACED, "FILE", "file", "100644");
        version(replaced, "after", head, REPLACED, "SYMLINK", "symlink", "120000");
        var submodule = file(page, SUBMODULE);
        require(!submodule.has("before"), "An added gitlink advertised a merge-base version");
        version(submodule, "after", head, SUBMODULE, "SUBMODULE", "submodule", "160000");
    }

    void browse() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(reviewAddress());
        follow(OLD, "before", "Base navigation text", "/blob/" + base + "/");
        follow(RENAMED, "after", "Source navigation addition", "/blob/" + head + "/");
        follow(DELETED, "before", "Historical deleted file", "/blob/" + base + "/");
        follow(REPLACED, "after", "renamed # ü.txt", "/symlink/" + head + "/");
        follow(SUBMODULE, "after", foreign, "/submodule/" + head + "/");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The review file versions overflow the mobile page");
    }

    private void follow(String path, String side, String text, String selection) throws Exception {
        String selector = "document.querySelector('[data-review-file-path=\"" + path
                + "\"] [data-review-file-version=" + side + "]')";
        browser.waitForExpression("!!" + selector, "The recorded file version is visible");
        browser.keyboardActivate(selector, "Open the recorded file version");
        browser.waitForExpression("location.hash.includes('" + selection + "')", "The opened file keeps its original commit");
        browser.waitForText(text);
        browser.back();
        browser.waitForExpression("!!" + selector, "Back restores the selected file page");
        require(reviewAddress().equals(browser.evaluate("location.href")), "The browser returned to another review window");
    }

    void deny() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("pull-requests.sqlite"));
                var grant = db.prepareStatement("""
                        UPDATE pull_request_view_permission SET allowed=0
                        WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                        """)) {
            grant.setString(1, repository);
            grant.setString(2, review);
            grant.setString(3, principal);
            require(grant.executeUpdate() == 1, "Could not withdraw the individual review grant");
        }
        var denied = steps.get(filesApi());
        require(denied.statusCode() == 403 && !denied.body().contains(RENAMED),
                "A denied review exposed its file versions");
        require(steps.get(previousFileRead).statusCode() == 200, "A repository file requires only independent repository READ");
        browser.reload();
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-file-version]')")),
                "The denied review retained file links");
        steps.removeCurrentRepositoryReadGrant();
        require(steps.get(previousFileRead).statusCode() == 403, "The recorded link bypassed current repository READ");
    }

    private String version(JsonNode row, String side, String commit, String path, String kind, String endpoint, String mode) throws Exception {
        require(git(seed, "ls-tree", commit, "--", path).startsWith(mode + " "), "Native Git does not confirm the selected entry type");
        var version = row.path(side);
        var relation = version.path("_links").path("self");
        String href = relation.path("href").asText();
        require(version.path("path").asText().equals(path) && version.path("kind").asText().equals(kind)
                && href.equals(origin + "/api/repositories/" + repository + "/" + endpoint + "?commitId=" + commit + "&path=" + escape(path))
                && !relation.path("templated").asBoolean(true), "The recorded " + side + " file version is missing or points to another entry");
        return href;
    }

    private static JsonNode file(JsonNode page, String path) {
        return page.path("files").valueStream().filter(row -> path.equals(row.path("path").asText())).findFirst().orElseThrow();
    }

    private String filesApi() {
        return "/api/repositories/" + repository + "/pull-requests/" + review + "/files?filePage=2";
    }

    private String reviewAddress() {
        return origin + "/#/repositories/" + repository + "/pull-requests/" + review + "/files/2";
    }

    private static String escape(String path) {
        return URLEncoder.encode(path, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String commit(Path worktree, String message) throws Exception {
        git(worktree, "-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "--allow-empty", "-qm", message);
        return git(worktree, "rev-parse", "HEAD");
    }

    private String git(Path worktree, String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1"), worktree).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
