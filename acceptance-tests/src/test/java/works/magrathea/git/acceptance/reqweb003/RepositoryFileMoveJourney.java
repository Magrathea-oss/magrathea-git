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

final class RepositoryFileMoveJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String REF = "refs/heads/main";
    private static final String OLD = "docs/move-only/old.sh";
    private static final String TARGET = "new tools/linux café.sh";
    private static final String TARGET_LINK = "new%20tools/linux%20caf%C3%A9.sh";
    private static final String OCCUPIED = "docs/occupied.txt";
    private static final String FORM = "document.querySelector('[data-file-move-form]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path seed;
    private final Path hosted;
    private final HttpClient client = HttpClient.newHttpClient();
    private String base;
    private String sourceBlob;
    private String oracleTree;
    private String published;

    RepositoryFileMoveJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path seed, Path hosted) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.seed = seed;
        this.hosted = hosted;
    }

    void seed() throws Exception {
        Path source = seed.resolve(OLD);
        Files.createDirectories(source.getParent());
        var bytes = new byte[8192];
        for (int i = 0; i < bytes.length; i++) bytes[i] = (byte) (i * 13);
        Files.write(source, bytes);
        Files.writeString(seed.resolve(OCCUPIED), "Existing destination\n");
        git(seed, "add", "-A");
        git(seed, "update-index", "--chmod=+x", OLD);
        git(seed, "commit", "-m", "Track the executable file for moving");
        base = git(seed, "rev-parse", "HEAD");
        sourceBlob = git(seed, "rev-parse", base + ":" + OLD);
        hosted("fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
        Path oracle = seed.getParent().resolve("native-file-move");
        git(seed, "worktree", "add", "--detach", oracle.toString(), base);
        Files.createDirectories(oracle.resolve(TARGET).getParent());
        git(oracle, "mv", "--", OLD, TARGET);
        oracleTree = git(oracle, "write-tree");
    }

    private String hosted(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("--git-dir=" + hosted));
        command.addAll(List.of(arguments));
        return git(seed, command.toArray(String[]::new));
    }

    private String git(Path directory, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), directory).strip();
    }

    void open() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/blob/" + base + "/" + OLD);
        browser.waitForText("File exceeds preview limit");
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-move-file] summary')")),
                "The authorized oversized file offers no move action");
        browser.keyboardActivate("document.querySelector('[data-move-file] summary')", "Open Move file");
    }

    void move() throws Exception {
        fill("path", OCCUPIED);
        fill("message", "Move the exact executable");
        submit();
        browser.waitForText("A file or directory already occupies that path.");
        require(hosted("rev-parse", REF).equals(base)
                && Boolean.TRUE.equals(browser.evaluate(FORM + ".elements.path.value === '" + OCCUPIED + "'")),
                "The collision published a change or lost the draft");
        require(command(base, OLD, OLD, Map.of(), origin.toString()) == 400
                && command(base, OLD, "../outside", Map.of(), origin.toString()) == 400
                && command(base, OLD, OLD + "/child", Map.of(), origin.toString()) == 409
                && command(base, OLD, "docs/move-only", Map.of(), origin.toString()) == 409,
                "Invalid or occupied exact paths were admitted");
        require(command(base, OLD, TARGET, Map.of(), "https://foreign.invalid") == 403, "A foreign origin reached the move");
        String advanced = git(seed, "commit-tree", git(seed, "rev-parse", base + "^{tree}"), "-p", base, "-m", "Advance before moving");
        git(seed, "update-ref", REF, advanced, base);
        hosted("fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
        fill("path", TARGET);
        submit();
        browser.waitForText("The default branch changed.");
        require(hosted("rev-parse", REF).equals(advanced) && Boolean.TRUE.equals(browser.evaluate(FORM
                + ".elements.path.value === " + JSON.writeValueAsString(TARGET))), "The stale move published or lost the draft");
        hosted("update-ref", REF, base, advanced);
        OpeningReviewJourney.finishHostedFixture(hosted);
        submit();
        browser.waitForExpression("location.hash.endsWith('/" + TARGET_LINK + "')", "Open the moved file at the published commit");
        published = hosted("rev-parse", REF);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The moved file panel overflows its viewport");
    }

    private void fill(String name, String value) {
        browser.evaluate(FORM + ".elements." + name + ".value=" + JSON.writeValueAsString(value));
    }

    private void submit() {
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Commit the file move");
    }

    void checkPublished() throws Exception {
        require(!published.equals(base) && hosted("rev-list", "--parents", "-1", published).equals(published + " " + base)
                        && hosted("rev-parse", published + "^{tree}").equals(oracleTree)
                        && hosted("rev-parse", published + ":" + TARGET).equals(sourceBlob)
                        && hosted("ls-tree", published, "--", TARGET).startsWith("100755 blob " + sourceBlob)
                        && hosted("ls-tree", published, "--", "docs/move-only").isEmpty(),
                "The published tree differs from native Git move");
        Path audit = hosted.getParent().getParent().resolve("repository-file-audit.sqlite");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + audit);
                var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT path,target_path,base_oid,replacement_oid,status FROM file_mutation_audit WHERE operation='MOVE_FILE'")) {
            require(rows.next() && rows.getString(1).equals(OLD) && rows.getString(2).equals(TARGET)
                    && rows.getString(3).equals(base) && rows.getString(4).equals(published)
                    && rows.getString(5).equals("APPLIED") && !rows.next(), "The exact move evidence was not recorded");
        }
    }

    void checkProtectedSelection() throws Exception {
        String movedAgain = "review/renamed.sh";
        require(command(published, TARGET, movedAgain, Map.of("newBranch", "web-move-review"), origin.toString()) == 201,
                "The captured move could not create an explicit review branch");
        String review = hosted("rev-parse", "refs/heads/web-move-review");
        require(hosted("rev-list", "--parents", "-1", review).equals(review + " " + published)
                && hosted("rev-parse", review + ":" + movedAgain).equals(sourceBlob)
                && hosted("rev-parse", REF).equals(published), "The review branch move changed the default");
        String existingRef = "refs/heads/existing-move";
        String renamedInPlace = "new tools/renamed.sh";
        hosted("update-ref", existingRef, published);
        OpeningReviewJourney.finishHostedFixture(hosted);
        require(command(published, TARGET, renamedInPlace, Map.of("targetBranch", existingRef), origin.toString()) == 201,
                "The captured move could not target an existing local branch");
        String existing = hosted("rev-parse", existingRef);
        require(hosted("rev-list", "--parents", "-1", existing).equals(existing + " " + published)
                && hosted("ls-tree", existing, "--", renamedInPlace).startsWith("100755 blob " + sourceBlob)
                && hosted("ls-tree", existing, "--", TARGET).isEmpty()
                && hosted("rev-parse", REF).equals(published), "The existing branch move changed the default or left the source");
        steps.removeCurrentRepositoryPushGrant();
        require(command(published, TARGET, movedAgain, Map.of(), origin.toString()) == 403, "A stale command bypassed current PUSH");
        steps.removeCurrentRepositoryReadGrant();
        require(command(published, TARGET, movedAgain, Map.of(), origin.toString()) == 404
                && hosted("rev-parse", REF).equals(published), "A denied move changed or disclosed the current Git tip");
    }

    private int command(String commit, String path, String target, Map<String, String> extra, String sourceOrigin) throws Exception {
        var fields = new LinkedHashMap<>(Map.of("branch", REF, "commitId", commit, "path", path,
                "targetPath", target, "message", "Move tracked file"));
        fields.putAll(extra);
        var request = HttpRequest.newBuilder(origin.resolve("/api/repositories/" + repository + "/file-move"))
                .timeout(Duration.ofSeconds(12)).header("Content-Type", "application/json").header("Origin", sourceOrigin)
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(fields))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
