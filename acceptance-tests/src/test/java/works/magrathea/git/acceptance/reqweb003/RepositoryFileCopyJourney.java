package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryFileCopyJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REF = "refs/heads/main";
    private static final String SOURCE = "docs/assets/fixture.sh";
    private static final String TARGET = "test tools/café #.sh";
    private static final String TARGET_LINK = "test%20tools/caf%C3%A9%20%23.sh";
    private static final String OCCUPIED = "docs/existing.txt";
    private static final String FORM = "document.querySelector('[data-file-copy-form]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path seed;
    private final Path hosted;
    private final HttpClient client = HttpClient.newHttpClient();
    private String base;
    private String blob;
    private String oracleTree;
    private String published;

    RepositoryFileCopyJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path seed, Path hosted) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.seed = seed;
        this.hosted = hosted;
    }

    void seed() throws Exception {
        Path source = seed.resolve(SOURCE);
        Files.createDirectories(source.getParent());
        byte[] bytes = new byte[1_048_577];
        for (int index = 0; index < bytes.length; index++) bytes[index] = (byte) (index * 17);
        Files.write(source, bytes);
        Files.writeString(seed.resolve(OCCUPIED), "Keep this tracked file\n");
        Files.createSymbolicLink(seed.resolve("docs/link.sh"), Path.of("assets/fixture.sh"));
        git("add", "--", "docs");
        git("update-index", "--chmod=+x", SOURCE);
        git("commit", "-m", "Track the executable file for copying");
        base = git("rev-parse", "HEAD");
        blob = git("rev-parse", base + ":" + SOURCE);
        publishSeed();
        git("update-index", "--add", "--cacheinfo", "100755," + blob + "," + TARGET);
        oracleTree = git("write-tree");
        git("update-index", "--force-remove", "--", TARGET);
    }

    void open() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/blob/" + base + "/" + SOURCE);
        browser.waitForText("File exceeds preview limit");
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-copy-file] summary')")),
                "The authorized oversized file offers no copy action");
        browser.keyboardActivate("document.querySelector('[data-copy-file] summary')", "Open Copy file");
    }

    void copy() throws Exception {
        fill("path", OCCUPIED);
        fill("message", "Copy the exact executable");
        submit();
        browser.waitForText("A file or directory already occupies that path.");
        require(hosted("rev-parse", REF).equals(base)
                        && OCCUPIED.equals(browser.evaluate(FORM + ".elements.path.value")),
                "An occupied path published a copy or discarded the draft");
        require(command(base, SOURCE, SOURCE, Map.of(), origin.toString()) == 400
                        && command(base, SOURCE, ".git/invalid", Map.of(), origin.toString()) == 400
                        && command(base, SOURCE, SOURCE + "/child", Map.of(), origin.toString()) == 409
                        && command(base, "docs/link.sh", TARGET, Map.of(), origin.toString()) == 422,
                "An invalid path or non-file source passed Git tree admission");
        require(command(base, SOURCE, TARGET, Map.of(), "https://foreign.invalid") == 403,
                "A foreign origin reached the copy command");

        String advanced = git("commit-tree", git("rev-parse", base + "^{tree}"), "-p", base, "-m", "Advance before copying");
        git("update-ref", REF, advanced, base);
        publishSeed();
        fill("path", TARGET);
        submit();
        browser.waitForText("The default branch changed.");
        require(hosted("rev-parse", REF).equals(advanced) && TARGET.equals(browser.evaluate(FORM + ".elements.path.value")),
                "A stale selection published a copy or discarded the draft");
        hosted("update-ref", REF, base, advanced);
        OpeningReviewJourney.finishHostedFixture(hosted);
        submit();
        browser.waitForExpression("location.hash.endsWith('/" + TARGET_LINK + "')", "Open the captured copy at its published commit");
        published = hosted("rev-parse", REF);
        require(browser.evaluate("location.hash").equals("#/repositories/" + repository + "/blob/" + published + "/" + TARGET_LINK)
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The browser lost the pinned copied file or overflowed its viewport");
    }

    void verify() throws Exception {
        require(!published.equals(base) && hosted("rev-list", "--parents", "-1", published).equals(published + " " + base)
                        && hosted("rev-parse", published + "^{tree}").equals(oracleTree)
                        && hosted("ls-tree", published, "--", SOURCE).startsWith("100755 blob " + blob)
                        && hosted("ls-tree", published, "--", TARGET).startsWith("100755 blob " + blob)
                        && hosted("diff-tree", "--no-commit-id", "--name-status", "--no-renames", "-r", "-z", base, published)
                                .equals("A\0" + TARGET + "\0"),
                "The copy does not match the native Git tree, source mode or exact parent");
        Path audit = hosted.getParent().getParent().resolve("repository-file-audit.sqlite");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + audit);
                var statement = connection.createStatement();
                var rows = statement.executeQuery("""
                        SELECT path,target_path,base_oid,expected_oid,replacement_oid,status FROM file_mutation_audit
                        WHERE operation='COPY_FILE'
                        """)) {
            require(rows.next() && rows.getString("path").equals(SOURCE) && rows.getString("target_path").equals(TARGET)
                            && rows.getString("base_oid").equals(base) && rows.getString("expected_oid").equals(base)
                            && rows.getString("replacement_oid").equals(published) && rows.getString("status").equals("APPLIED")
                            && !rows.next(), "The private audit did not retain the exact copy evidence");
        }
        hosted("fsck", "--strict", "--no-dangling");
    }

    void verifyAdmission() throws Exception {
        String alternate = "review/additional.sh";
        require(command(published, SOURCE, alternate, Map.of("newBranch", "web-copy-review"), origin.toString()) == 201,
                "The copy could not publish to an explicit new branch");
        String review = hosted("rev-parse", "refs/heads/web-copy-review");
        require(hosted("rev-list", "--parents", "-1", review).equals(review + " " + published)
                        && hosted("rev-parse", review + ":" + alternate).equals(blob)
                        && hosted("rev-parse", review + ":" + SOURCE).equals(blob)
                        && hosted("rev-parse", REF).equals(published), "The new branch copy changed the default or source");
        steps.removeCurrentRepositoryPushGrant();
        require(command(published, SOURCE, alternate, Map.of(), origin.toString()) == 403,
                "An old command bypassed current PUSH");
        browser.reload();
        browser.waitForText("File exceeds preview limit");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-copy-file]')")),
                "A fresh denied write still advertised Copy file");
        steps.removeCurrentRepositoryReadGrant();
        require(command(published, SOURCE, alternate, Map.of(), origin.toString()) == 404
                        && hosted("rev-parse", REF).equals(published), "A denied copy disclosed or changed the current branch");
    }

    private int command(String commit, String source, String target, Map<String, String> extra, String sourceOrigin) throws Exception {
        var fields = new LinkedHashMap<>(Map.of("branch", REF, "commitId", commit, "path", source,
                "targetPath", target, "message", "Copy tracked file"));
        fields.putAll(extra);
        var request = HttpRequest.newBuilder(origin.resolve("/api/repositories/" + repository + "/file-copy"))
                .timeout(Duration.ofSeconds(12)).header("Content-Type", "application/json").header("Origin", sourceOrigin)
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(fields))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private void publishSeed() throws Exception {
        hosted("fetch", "--no-auto-maintenance", seed.toUri().toString(), "+" + REF + ":" + REF);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private String hosted(String... args) throws Exception {
        var command = new ArrayList<>(List.of("--git-dir=" + hosted));
        command.addAll(List.of(args));
        return git(command.toArray(String[]::new));
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), seed).strip();
    }

    private void fill(String name, String value) {
        browser.evaluate(FORM + ".elements." + name + ".value=" + JSON.writeValueAsString(value));
    }

    private void submit() {
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Commit the copy");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
