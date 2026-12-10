package works.magrathea.git.acceptance.reqweb003;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryWebFileUploadJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MAIN = "refs/heads/main";
    private static final String UNBORN = "refs/heads/release/current";
    private static final String UPLOAD = "docs/compiled.bin";
    private static final String EXECUTABLE = "docs/guide.txt";
    private static final String FIRST = "assets/first.bin";
    private static final int LIMIT = 1024 * 1024;
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final String repository;
    private final String api;
    private final Path hosted;
    private final Path fixtures;
    private final String historical;
    private final String principal;
    private String base;
    private String initialRefs;
    private String added;
    private String replaced;
    private String first;
    private Path selected;
    private Path replacement;
    private Path initial;

    RepositoryWebFileUploadJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path hosted, Path fixtures, String historical, String principal) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        this.fixtures = fixtures;
        this.historical = historical;
        this.principal = principal;
        api = "/api/repositories/" + repository;
    }

    void seed() throws Exception {
        Path clone = Files.createTempDirectory(fixtures, "upload-native-");
        steps.runAt(List.of("git", "clone", "--no-local", hosted.toString(), clone.toString()), steps.gitEnvironment(), fixtures);
        Files.createSymbolicLink(clone.resolve("docs/link"), Path.of("guide.txt"));
        local(clone, "add", "--", "docs/link");
        local(clone, "update-index", "--chmod=+x", EXECUTABLE);
        local(clone, "-c", "user.name=Native fixture", "-c", "user.email=fixture@example.test", "commit", "-m", "Executable mode");
        local(clone, "push", "origin", "HEAD:" + MAIN);
        OpeningReviewJourney.finishHostedFixture(hosted);
        base = git("rev-parse", MAIN);
        initialRefs = git("for-each-ref", "--format=%(refname) %(objectname)");
        selected = Files.write(fixtures.resolve("compiled.bin"), payload(73, 99));
        replacement = Files.write(fixtures.resolve("replacement.bin"), payload(37, 12288));
        require(git("ls-tree", base, "--", EXECUTABLE).startsWith("100755 blob "), "Native executable fixture must have mode 100755");
    }

    void openUpload() throws Exception {
        var current = get("/tree?commitId=" + base + "&path=docs", 200);
        var old = get("/tree?commitId=" + git("rev-parse", historical + "^") + "&path=docs", 200);
        require(link(current, "upload-file").equals(origin + api + "/file-upload") && link(old, "upload-file").isEmpty(),
                "The current directory needs an admitted upload-file relation and historical directories have none");
        browser.setViewport(390, 844, true);
        browser.navigate(page("tree/" + base + "/docs"));
        open("upload");
    }

    void upload() throws Exception {
        submit("upload", selected, "compiled.bin", "Upload compiled bytes");
        browser.waitForExpression("location.hash.includes('/blob/') && location.hash.endsWith('/" + UPLOAD + "')", "Uploaded file navigation");
        added = git("rev-parse", MAIN);
        browser.waitForExpression("location.hash.endsWith('/blob/" + added + "/" + UPLOAD + "')", "The pinned upload");
    }

    void verifyUpload() throws Exception {
        require(git("rev-parse", added + "^").equals(base)
                && git("diff-tree", "--no-commit-id", "-r", "--name-status", added).equals("A\t" + UPLOAD)
                && git("ls-tree", added, "--", EXECUTABLE).equals(git("ls-tree", base, "--", EXECUTABLE))
                && git("rev-parse", added + ":" + UPLOAD).equals(git("hash-object", selected.toString()))
                && Arrays.equals(download(added, UPLOAD), Files.readAllBytes(selected)), "The native upload must preserve all bytes and other entries");
    }

    void replace() throws Exception {
        browser.navigate(page("blob/" + added + "/" + EXECUTABLE));
        open("replace");
        submit("replace", replacement, null, "Replace executable bytes");
        browser.waitForExpression("location.hash.includes('/blob/') && !location.hash.includes('" + added + "')", "Replacement navigation");
        replaced = git("rev-parse", MAIN);
        browser.waitForExpression("location.hash.endsWith('/blob/" + replaced + "/" + EXECUTABLE + "')", "The pinned replacement");
        browser.waitForText("File exceeds preview limit");
        browser.waitForExpression("!!document.querySelector('[data-replace-file]')", "Replace remains available above the preview bound");
    }

    void verifyRestart() throws Exception {
        require(git("rev-parse", replaced + "^").equals(added)
                && git("show", "-s", "--format=%an", replaced).equals(principal)
                && git("diff-tree", "--no-commit-id", "-r", "--name-status", replaced).equals("M\t" + EXECUTABLE)
                && git("ls-tree", replaced, "--", EXECUTABLE).startsWith("100755 blob ")
                && git("rev-parse", replaced + ":" + EXECUTABLE).equals(git("hash-object", replacement.toString()))
                && git("for-each-ref", "--format=%(refname) %(objectname)").equals(initialRefs.replace(MAIN + " " + base, MAIN + " " + replaced))
                && Arrays.equals(download(replaced, EXECUTABLE), Files.readAllBytes(replacement))
                && new String(download(added, EXECUTABLE), java.nio.charset.StandardCharsets.UTF_8).equals("Selected guide\n"),
                "Only the executable contents must change and the historical bytes must remain immutable");
        git("fsck", "--strict", "--no-dangling");
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-replace-file]') && document.documentElement.scrollWidth<=innerWidth",
                "The oversized replacement remains navigable on mobile after restart");
    }

    void reject() throws Exception {
        open("replace");
        String form = form("replace");
        browser.setFileInput(form + " input[type=file]", selected);
        fill(form, "message", "Retry draft");
        git("update-ref", MAIN, added, replaced);
        OpeningReviewJourney.finishHostedFixture(hosted);
        try {
            click("replace");
            browser.waitForText("The default branch changed.");
            browser.waitForExpression("document.querySelector(" + JSON.writeValueAsString(form + " input[type=file]")
                    + ").files[0].name==='compiled.bin' && document.querySelector(" + JSON.writeValueAsString(form)
                    + ").elements.message.value==='Retry draft'", "A conflicted replacement retains the selected local file and message");
        } finally {
            git("update-ref", MAIN, replaced, added);
            OpeningReviewJourney.finishHostedFixture(hosted);
        }
        String sameBytes = Base64.getEncoder().encodeToString(Files.readAllBytes(replacement));
        require(write("file-replace", replaced, EXECUTABLE, sameBytes, origin.toString()) == 409
                && write("file-upload", replaced, UPLOAD, "AA==", origin.toString()) == 409
                && write("file-upload", replaced, "../file.bin", "AA==", origin.toString()) == 400
                && write("file-replace", replaced, "docs/link", "AA==", origin.toString()) == 422
                && write("file-upload", replaced, "docs/link/child.bin", "AA==", origin.toString()) == 409
                && write("file-upload", replaced, "docs/new.bin", "****", origin.toString()) == 400
                && write("file-upload", replaced, "docs/new.bin", Base64.getEncoder().encodeToString(new byte[LIMIT + 1]), origin.toString()) == 413
                && write("file-upload", replaced, "docs/new.bin", "AA==", "https://foreign.invalid") == 403
                && oversizedChunkedBody() == 413,
                "A malformed, stale, identical, occupied, oversized or foreign upload cannot publish");
        unchanged();
    }

    void deny(int status) throws Exception {
        require(write("file-upload", replaced, "docs/new.bin", "AA==", origin.toString()) == status
                && write("file-replace", replaced, EXECUTABLE, "AA==", origin.toString()) == status, "A retained command must repeat authorization");
        unchanged();
    }

    void openFirst() throws Exception {
        OpeningReviewJourney.finishHostedFixture(hosted);
        require(git("symbolic-ref", "HEAD").equals(UNBORN) && git("for-each-ref", "--format=%(refname)").isEmpty()
                && link(refs(), "upload-first-file").equals(origin + api + "/first-file-upload"), "An admitted unborn branch needs first-file upload");
        initial = Files.write(fixtures.resolve("first.bin"), payload(97, LIMIT));
        open("initialize-upload");
    }

    void uploadFirst() throws Exception {
        submit("initialize-upload", initial, FIRST, "Start from uploaded bytes");
        browser.waitForExpression("location.hash.includes('/blob/') && location.hash.endsWith('/" + FIRST + "')", "First upload navigation");
        first = git("rev-parse", UNBORN);
        browser.waitForExpression("location.hash.endsWith('/blob/" + first + "/" + FIRST + "')", "The pinned first binary");
    }

    void verifyFirst() throws Exception {
        require(git("rev-list", "--parents", "-n", "1", first).equals(first)
                && git("for-each-ref", "--format=%(refname) %(objectname)").equals(UNBORN + " " + first)
                && git("rev-parse", first + ":" + FIRST).equals(git("hash-object", initial.toString()))
                && Arrays.equals(download(first, FIRST), Files.readAllBytes(initial))
                && link(refs(), "upload-first-file").isEmpty(), "The first-file receipt must match a native root at the exact limit");
    }

    void openBatch() throws Exception {
        var current = get("/tree?commitId=" + base + "&path=docs", 200);
        var old = get("/tree?commitId=" + git("rev-parse", historical + "^") + "&path=docs", 200);
        require(link(current, "upload-files").equals(origin + api + "/files-upload") && link(old, "upload-files").isEmpty(),
                "Exact current directories must advertise a multiple-file upload");
        browser.setViewport(390, 844, true);
        browser.navigate(page("tree/" + base + "/docs"));
        open("upload");
        browser.waitForExpression("document.querySelector('[data-file-upload-form] input[type=file]')?.multiple",
                "The current directory accepts several files in one selection");
    }

    void rejectBatches() throws Exception {
        var objects = git("cat-file", "--batch-all-objects", "--batch-check=%(objectname)");
        Path occupied = Files.writeString(fixtures.resolve("guide.txt"), "Do not replace the executable");
        browser.setFileInput(form("upload") + " input[type=file]", selected, occupied);
        fill(form("upload"), "message", "Keep the conflicting draft");
        click("upload");
        browser.waitForText("A file or directory already occupies that path.");
        require(Boolean.TRUE.equals(browser.evaluate("""
                document.querySelector('[data-file-upload-form] input[type=file]').files.length === 2
                && document.querySelector('[data-file-upload-form]').elements.message.value === 'Keep the conflicting draft'
                """)), "The rejected batch lost its selected local files or commit message");
        var valid = entry("available.bin", "AA==");
        require(batch(base, List.of(valid, entry("available.bin", "AQ==")), origin.toString()) == 400
                        && batch(base, List.of(valid, entry("available.bin/child", "AQ==")), origin.toString()) == 400
                        && batch(base, List.of(valid, entry("link/child.bin", "AQ==")), origin.toString()) == 409
                        && batch(base, List.of(valid, entry("../escape.bin", "AA==")), origin.toString()) == 400
                        && batch(base, List.of(valid, entry("wrong.bin", "%%%")), origin.toString()) == 400
                        && batch(base, List.of(valid, entry("large.bin", Base64.getEncoder().encodeToString(new byte[LIMIT]))),
                                origin.toString()) == 413
                        && batch(base, java.util.stream.IntStream.range(0, 17).mapToObj(i -> entry("file-" + i, "")).toList(),
                                origin.toString()) == 400
                        && batch(base, List.of(valid, entry("other.bin", "")), "https://foreign.invalid") == 403,
                "Malformed, oversized or foreign batch requests must be refused");
        require(git("for-each-ref", "--format=%(refname) %(objectname)").equals(initialRefs)
                        && git("cat-file", "--batch-all-objects", "--batch-check=%(objectname)").equals(objects)
                        && Files.notExists(batchAudit()), "A refused batch changed Git or started an audit attempt");
    }

    void uploadBatch() throws Exception {
        selected = Files.write(fixtures.resolve("artifact.bin"), payload(53, LIMIT));
        replacement = Files.write(fixtures.resolve("empty.txt"), new byte[0]);
        browser.setFileInput(form("upload") + " input[type=file]", selected, replacement);
        fill(form("upload"), "message", "Stage both files in one commit");
        click("upload");
        browser.waitForExpression("location.hash.includes('/tree/') && !location.hash.includes('" + base + "')",
                "Open the directory at the committed batch");
        added = git("rev-parse", MAIN);
        browser.waitForExpression("location.hash.endsWith('/tree/" + added + "/docs')", "The batch receipt pins the exact directory");
        browser.waitForText("artifact.bin");
        browser.waitForText("empty.txt");
    }

    void verifyBatch() throws Exception {
        Path oracle = Files.createTempDirectory(fixtures, "native-batch-index-");
        local(fixtures, "clone", "--no-local", "--no-checkout", hosted.toString(), oracle.toString());
        local(oracle, "read-tree", base);
        for (Path file : List.of(selected, replacement)) {
            String path = "docs/" + file.getFileName();
            Files.createDirectories(oracle.resolve("docs"));
            Files.copy(file, oracle.resolve(path));
            local(oracle, "add", "--", path);
            require(Arrays.equals(download(added, path), Files.readAllBytes(file)), "The batch changed the selected file bytes");
        }
        String nativeTree = steps.runAt(List.of("git", "write-tree"), steps.gitEnvironment(), oracle).strip();
        require(git("rev-list", "--parents", "-1", added).equals(added + " " + base)
                        && git("rev-parse", added + "^{tree}").equals(nativeTree)
                        && git("for-each-ref", "--format=%(refname) %(objectname)").equals(initialRefs.replace(MAIN + " " + base, MAIN + " " + added)),
                "The batch differs from staging two files in one native Git commit");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + batchAudit());
                var statement = connection.createStatement();
                var rows = statement.executeQuery("""
                        SELECT audit.operation, audit.path, audit.expected_oid, audit.replacement_oid, audit.status, paths.path, audit.attempt_id
                        FROM file_mutation_audit audit
                        JOIN file_upload_audit_path paths ON paths.attempt_id=audit.attempt_id
                        ORDER BY paths.position
                        """)) {
            String attempt = null;
            for (String path : List.of("docs/artifact.bin", "docs/empty.txt")) {
                require(rows.next() && rows.getString(1).equals("UPLOAD_FILES") && rows.getString(2).equals("docs")
                                && rows.getString(3).equals(base) && rows.getString(4).equals(added)
                                && rows.getString(5).equals("APPLIED") && rows.getString(6).equals(path),
                        "Audit evidence must retain the exact batch paths and proposed transition");
                if (attempt == null) attempt = rows.getString(7);
                require(attempt.equals(rows.getString(7)), "The complete upload must use one audit attempt");
            }
            require(!rows.next(), "The batch contains extra audit path records");
        }
        git("fsck", "--strict", "--no-dangling");
        browser.reload();
        browser.waitForText("artifact.bin");
        browser.waitForText("empty.txt");
    }

    void rejectRetainedBatch() throws Exception {
        var entries = List.of(entry("another.bin", "AA=="), entry("extra.txt", ""));
        require(batch(base, entries, origin.toString()) == 409, "A stale batch advanced the branch again");
        steps.removeCurrentRepositoryPushGrant();
        require(batch(added, entries, origin.toString()) == 403, "A retained batch bypassed current PUSH");
        steps.removeCurrentRepositoryReadGrant();
        require(batch(added, entries, origin.toString()) == 404 && git("rev-parse", MAIN).equals(added),
                "The unauthorized batch changed or disclosed the current branch");
    }

    private Path batchAudit() { return hosted.getParent().getParent().resolve("repository-file-audit.sqlite"); }

    private static Map<String, String> entry(String path, String content) {
        return Map.of("path", path, "contentBase64", content);
    }

    private int batch(String commit, List<Map<String, String>> files, String source) throws Exception {
        var fields = Map.of("branch", MAIN, "commitId", commit, "directory", "docs", "files", files, "message", "Add files together");
        var request = HttpRequest.newBuilder(origin.resolve(api + "/files-upload")).timeout(Duration.ofSeconds(12))
                .header("Origin", source).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(fields))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private void unchanged() throws Exception { require(git("rev-parse", MAIN).equals(replaced), "A rejected upload changed the ref"); }
    private String page(String route) { return origin + "/#/repositories/" + repository + "/" + route; }
    private JsonNode refs() throws Exception { return get("/refs?branchLimit=64&tagLimit=64", 200); }
    private static String link(JsonNode body, String name) { return body.path("_links").path("urn:magrathea-git:rel:" + name).path("href").asText(); }
    private static String form(String operation) { return "[data-file-" + operation + "-form]"; }

    private void open(String operation) {
        browser.keyboardActivate("document.querySelector('[data-" + operation + "-file] summary')", "Open " + operation);
    }

    private void submit(String operation, Path disk, String path, String message) {
        String form = form(operation);
        browser.setFileInput(form + " input[type=file]", disk);
        if (path != null) fill(form, "path", path);
        fill(form, "message", message);
        click(operation);
    }

    private void fill(String form, String field, String value) {
        browser.evaluate("document.querySelector(" + JSON.writeValueAsString(form) + ").elements." + field + ".value=" + JSON.writeValueAsString(value));
    }

    private void click(String operation) {
        browser.keyboardActivate("document.querySelector(" + JSON.writeValueAsString(form(operation) + " button[type=submit]")
                + ")", "Commit " + operation);
    }

    private JsonNode get(String suffix, int status) throws Exception {
        var response = steps.get(api + suffix);
        require(response.statusCode() == status, "Unexpected snapshot response " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private byte[] download(String commit, String path) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(api + "/file-download?commitId=" + commit + "&path=" + path))
                .timeout(Duration.ofSeconds(12)).GET().build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        require(response.statusCode() == 200, "Expected exact hosted binary attachment");
        return response.body();
    }

    private int write(String endpoint, String commit, String path, String encoded, String source) throws Exception {
        var fields = Map.of("branch", MAIN, "commitId", commit, "path", path, "message", "Verify upload", "contentBase64", encoded);
        var request = HttpRequest.newBuilder(origin.resolve(api + "/" + endpoint)).timeout(Duration.ofSeconds(12))
                .header("Origin", source).header("Content-Type", "application/json")
                .method(endpoint.equals("file-replace") ? "PUT" : "POST", HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(fields))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private int oversizedChunkedBody() throws Exception {
        byte[] padded = (" ".repeat(1500000) + "{}").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        var request = HttpRequest.newBuilder(origin.resolve(api + "/file-upload")).timeout(Duration.ofSeconds(12))
                .header("Origin", origin.toString()).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(padded))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static byte[] payload(int pattern, int length) {
        var bytes = new byte[length];
        for (int i = 0; i < length; i++) bytes[i] = (byte) (i * pattern + 7);
        return bytes;
    }

    private void local(Path clone, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "-C", clone.toString()));
        command.addAll(List.of(args));
        steps.runAt(command, steps.gitEnvironment(), clone);
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private static void require(boolean condition, String explanation) {
        if (!condition) throw new AssertionError(explanation);
    }
}
