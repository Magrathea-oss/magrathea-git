package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;

final class DevelopmentSampleJourney {
    private final Path data;
    private final URI origin;
    private String repository;
    private String review;
    private String main;
    private String contribution;
    private List<String> selectedCheckCommand;
    private String reporter;
    private Path checkClone;

    DevelopmentSampleJourney(Path data, URI origin) { this.data = data; this.origin = origin; }

    private String invoke(int expected) throws Exception {
        return invoke(expected, List.of("review-sample", "prepare", "--data-dir", data.toString()));
    }

    private String invoke(int expected, List<String> arguments) throws Exception {
        var log = Files.createTempFile(data.getParent(), "sample-command-", ".log");
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
                MagratheaGitApplication.class.getName()));
        command.addAll(arguments);
        var process = new ProcessBuilder(command)
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            check(process.waitFor(30, TimeUnit.SECONDS), "Stopped-service command did not exit: " + Files.readString(log));
            String output = Files.readString(log);
            check(process.exitValue() == expected, "Unexpected sample command result: " + output);
            return output;
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor();
        }
    }

    void prepare() throws Exception {
        String message = invoke(0);
        repository = UUID.fromString(message.lines().filter(line -> line.startsWith("Repository: ")).findFirst().orElseThrow()
                .substring("Repository: ".length())).toString();
    }

    void enrollKey(Path publicKey) throws Exception {
        invoke(0, List.of("ssh-git", "enroll-local-key", "--data-dir", data.toString(), "--public-key-file", publicKey.toString()));
    }

    void refuseReplacement() throws Exception {
        check(invoke(3).contains("fresh installation"), "Existing sample replacement refusal missing");
    }

    void refuseLive() throws Exception {
        try (var lock = OwnerOnlyInstallationLock.acquire(data)) {
            invoke(4);
            requireNoSampleStores();
        }
    }

    void refusePartial() throws Exception {
        var sentinel = Files.writeString(data.getParent().resolve("existing-file"), "existing contents");
        var sidecar = Files.createSymbolicLink(data.resolve("namespace-catalog.sqlite-wal"), sentinel);
        refuseReplacement();
        check(Files.readSymbolicLink(sidecar).equals(sentinel) && Files.readString(sentinel).equals("existing contents"),
                "Sample preparation changed pre-existing data");
        requireNoSampleStores();
    }

    private void requireNoSampleStores() {
        for (var name : List.of("namespace-catalog.sqlite", "pull-requests.sqlite", "hosted-repositories", "governance.git")) {
            check(Files.notExists(data.resolve(name), LinkOption.NOFOLLOW_LINKS), "Unexpected sample store " + name);
        }
    }

    void discover(ReqWeb003CdpBrowser browser) {
        browser.waitForText("README.md");
        check(browser.evaluate("location.hash").toString().contains(repository), "Wrong catalog repository");
        try (var git = new LocalBarePullRequestMergeAdapter(data.resolve("hosted-repositories"))) {
            main = git.ref(repository,"refs/heads/main").block();
            contribution = git.ref(repository,"refs/heads/feature/navigation").block();
            check(main != null && !main.equals(contribution) && List.of(main).equals(git.parentObjectIds(repository,contribution).block()),
                    "Missing real contribution based on the protected target");
        }
    }

    private Path hosted() {
        String storageName = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repository.getBytes(StandardCharsets.UTF_8)) + ".git";
        return data.resolve("hosted-repositories").resolve(storageName);
    }

    void verifyNativeGit() throws Exception {
        Path hosted = hosted();
        check(nativeGit(hosted, "symbolic-ref", "HEAD").equals("refs/heads/main"), "Wrong native default branch");
        check(nativeGit(hosted, "rev-parse", "main", "feature/navigation", "feature/navigation^").lines().toList()
                .equals(List.of(main, contribution, main)), "Native refs or ancestry differ from the web repository");
        nativeGit(hosted, "fsck", "--strict", "--no-dangling");
    }

    private String nativeGit(Path hosted, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return runGit(data.getParent(), command);
    }

    private String worktreeGit(Path directory, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return runGit(directory, command);
    }

    private String runGit(Path directory, List<String> command) throws Exception {
        var log = Files.createTempFile(data.getParent(), "sample-git-", ".log");
        var process = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            check(process.waitFor(15, TimeUnit.SECONDS), "Native Git check did not exit");
            String output = Files.readString(log).strip();
            check(process.exitValue() == 0, "Native Git rejected the prepared repository: " + output);
            return output;
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor();
        }
    }

    void openReview(ReqWeb003CdpBrowser browser) {
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForText("New pull request");
        browser.keyboardActivate("document.querySelector('[data-new-review]')", "Open the review editor");
        browser.waitForExpression("document.querySelector('#review-branch-choices option[value=main]') !== null"
                + " && document.querySelector('[name=target]').value === 'main'", "Current branch choices");
        browser.evaluate("""
                (() => {
                  for (const [name,value] of [['source','feature/navigation'],['target','main'],['title','Review sample navigation']]) {
                    const field=document.querySelector('[name="'+name+'"]');
                    field.value=value; field.dispatchEvent(new Event('input',{bubbles:true}));
                  }
                })()
                """);
        browser.keyboardActivate("document.querySelector('[data-submit-review]')","Open protected sample review");
        browser.waitForText("Review requirements outstanding");
        String path=browser.evaluate("location.hash").toString();
        review=UUID.fromString(path.substring(path.lastIndexOf('/')+1)).toString();
    }

    void requireEvidence(ReqWeb003CdpBrowser browser) throws Exception {
        browser.waitForText("Review sample navigation");
        browser.waitForText("0 of 2 required approvals");
        browser.waitForText("build · Missing");
        browser.waitForText("security · Missing");
        var url=origin.resolve("/api/repositories/"+repository+"/pull-requests/"+review+"/evidence");
        try (var client=HttpClient.newHttpClient()) {
            var response=client.send(HttpRequest.newBuilder(url).GET().build(),HttpResponse.BodyHandlers.ofString());
            check(response.statusCode()==200,"Could not reopen evidence");
            var page=JsonMapper.builder().build().readTree(response.body());
            check(page.path("requirements").path("policy").path("family").asText().equals("magrathea:protected-main-via-pr")
                    && page.path("requirements").path("policy").path("bindingRevision").asInt()==1
                    && page.path("requirements").path("policy").path("version").asText().equals("1.1.0")
                    && page.path("mergeAssessment").path("actorMayMerge").isBoolean()
                    && !page.path("mergeAssessment").path("actorMayMerge").asBoolean()
                    && main.equals(page.path("current").path("target").asText())
                    && contribution.equals(page.path("current").path("source").asText()),
                    "Sample policy, grants or hosted commits differ from the review");
        }
        check(browser.requests().stream().noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent), "Sample used a bearer");
    }

    void approveAndReload(ReqWeb003CdpBrowser browser) {
        browser.keyboardActivate("document.querySelector('[data-review-evidence] > summary')", "Open review status");
        browser.waitForExpression("!!document.querySelector('[data-approve-revision]')", "Approval available for fresh revision");
        browser.keyboardActivate("document.querySelector('[data-approve-revision]')", "Approve sample revision");
        browser.waitForText("1 of 2 required approvals");
        browser.reload();
        browser.waitForText("1 of 2 required approvals");
    }

    void verifyOwnApproval(ReqWeb003CdpBrowser browser) throws Exception {
        check(Boolean.TRUE.equals(browser.evaluate("""
                document.querySelector('[data-review-requirements]')?.innerText.includes('You approved this revision.')
                  && document.querySelector('[data-review-requirements]').innerText.includes('A different reviewer')
                """)), "The review does not identify the operator's approval or the need for a different reviewer");
        browser.keyboardActivate("document.querySelector('[data-review-evidence] > summary')", "Inspect recorded approval");
        browser.waitForText("Current source");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-approve-revision]')")),
                "A second approval action was offered for the same reviewer and commits");
        try (var client = HttpClient.newHttpClient()) {
            var uri = origin.resolve("/api/repositories/" + repository + "/pull-requests/" + review + "/evidence");
            var page = JsonMapper.builder().build().readTree(client.send(HttpRequest.newBuilder(uri).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).body());
            var after = URI.create(uri + "?afterKind=APPROVAL&afterName=" + UUID.fromString(page.path("items").get(0).path("name").asText()));
            var continuation = JsonMapper.builder().build().readTree(client.send(HttpRequest.newBuilder(after).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).body());
            check(continuation.path("items").isEmpty() && continuation.path("viewerApprovedCurrentRevision").asBoolean()
                    && continuation.path("requirements").path("currentApprovals").asInt() == 1,
                    "Personal approval depended on the current evidence page");
        }
    }

    void prepareCheckWorktree(ReqWeb003CdpBrowser browser) throws Exception {
        browser.waitForText("build · Missing");
        check(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-local-check-report] > summary')")),
                "The required checks do not offer instructions to report the tested source");
        browser.setViewport(390, 844, true);
        browser.keyboardActivate("document.querySelector('[data-local-check-report] > summary')", "Report a development check");
        browser.waitForText(contribution);
        check(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-check-worktree-command]')")),
                "The check workflow lacks a native command to prepare the tested source");
        check(Files.notExists(data.getParent().resolve("review-" + contribution.substring(0, 12))),
                "Opening the check panel created a local directory");
        checkClone = data.getParent().resolve("working clone");
        worktreeGit(data.getParent(), "clone", "--no-local", hosted().toString(), checkClone.toString());
        check(worktreeGit(checkClone, "rev-parse", "HEAD").equals(main), "Expected a clone on the original target");
        Files.writeString(checkClone.resolve("README.md"), "A staged edit\n");
        worktreeGit(checkClone, "add", "--", "README.md");
        Files.writeString(checkClone.resolve("README.md"), "A separate unstaged edit\n");
        Files.writeString(checkClone.resolve("local.txt"), "A local untracked file\n");
        String originalStatus = worktreeGit(checkClone, "status", "--porcelain=v1");
        String staged = worktreeGit(checkClone, "diff", "--cached");
        String unstaged = worktreeGit(checkClone, "diff");
        check(originalStatus.equals("MM README.md\n?? local.txt"), "The primary clone must have staged, unstaged and untracked changes");
        String destination = "../check 'fixture' $PATH";
        assertWorktreeCopies(browser, contribution, destination);
        Path worktree = checkClone.resolve(destination).normalize();
        check(worktreeGit(worktree, "rev-parse", "HEAD^{tree}").equals(worktreeGit(checkClone, "rev-parse", contribution + "^{tree}"))
                && worktreeGit(worktree, "status", "--porcelain=v1").isEmpty()
                && worktreeGit(worktree, "rev-parse", "--abbrev-ref", "HEAD").equals("HEAD"),
                "The check worktree did not contain the exact clean detached source");
        check(worktreeGit(checkClone, "worktree", "list", "--porcelain").contains("worktree " + worktree)
                && worktreeGit(checkClone, "rev-parse", "HEAD").equals(main)
                && worktreeGit(checkClone, "status", "--porcelain=v1").equals(originalStatus)
                && worktreeGit(checkClone, "diff", "--cached").equals(staged)
                && worktreeGit(checkClone, "diff").equals(unstaged)
                && Files.readString(checkClone.resolve("local.txt")).equals("A local untracked file\n"),
                "Preparing the worktree changed the clone's branch, index or local edits");
    }

    private void assertWorktreeCopies(ReqWeb003CdpBrowser browser, String source, String destination) throws Exception {
        var input = "document.querySelector('[name=check-worktree-path]')";
        var field = input + ".value";
        check(browser.evaluate(field).equals("../review-" + source.substring(0, 12)), "The suggested path is not for this revision");
        setWorktreePath(browser, input, "");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-copy=review-check-worktree]')")),
                "A blank worktree path offers an unusable command");
        setWorktreePath(browser, input, destination);
        browser.allowClipboard(origin.toString());
        browser.keyboardActivate("document.querySelector('[data-copy=review-check-worktree]')", "Copy the worktree command");
        var arguments = readCopiedCommand(browser, "review-check-worktree", "data-check-worktree-command");
        check(arguments.equals(List.of("git", "worktree", "add", "--detach", "--", destination, source)),
                "The copied command lost the exact path or Git revision");
        runGit(checkClone, arguments);
    }

    private static void setWorktreePath(ReqWeb003CdpBrowser browser, String input, String value) {
        String literal = JsonMapper.builder().build().writeValueAsString(value);
        browser.evaluate("(() => { const path = " + input + "; path.value = " + literal
                + "; path.dispatchEvent(new Event('input', { bubbles: true })); })()");
    }

    void selectCheck(ReqWeb003CdpBrowser browser) throws Exception {
        browser.waitForText(contribution);
        check(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                    const panel = document.querySelector('[data-local-check-report]');
                    return Array.from(panel.querySelector('[name=check]').options, o => o.value).join(',') === 'build,security'
                        && panel.querySelector('[name=outcome]').value === '' && !panel.querySelector('[data-check-command]')
                        && panel.innerText.includes('MAGRATHEA_DEV_DATA_DIRECTORY');
                })()
                """)), "The report must name the policy checks, identify the installation and await an explicit outcome");
        verifyNativeGit();
        int before = browser.requests().size();
        chooseOutcome(browser, "security", "FAILURE");
        String code = "document.querySelector('[data-check-command]').textContent";
        browser.waitForExpression(code + ".includes('FAILURE') && " + code + ".includes('security')", "Selected failure command");
        browser.evaluate("""
                (() => {
                    const check = document.querySelector('[data-local-check-report] [name=check]');
                    check.value = 'build';
                    check.dispatchEvent(new Event('change', { bubbles: true }));
                })()
                """);
        check(Boolean.TRUE.equals(browser.evaluate("document.querySelector('[name=outcome]').value === ''"
                        + " && !document.querySelector('[data-check-command]') && !document.querySelector('[data-copy=review-check-command]')")),
                "Switching to another check reused the previous outcome");
        selectedCheckCommand = copyBuildCommand(browser, contribution);
        check(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The check command overflows the mobile viewport");
        check(browser.requests().stream().skip(before).allMatch(r -> r.method().equals("GET")),
                "Selecting an outcome wrote evidence from the browser");
    }

    private static void chooseOutcome(ReqWeb003CdpBrowser browser, String name, String status) {
        browser.evaluate("""
                (() => {
                    const panel = document.querySelector('[data-local-check-report]');
                    for (const [field, value] of [['check','%s'],['outcome','%s']]) {
                        const select = panel.querySelector('[name=' + field + ']');
                        select.value = value;
                        select.dispatchEvent(new Event('change', { bubbles: true }));
                    }
                })()
                """.formatted(name, status));
    }

    private List<String> copyBuildCommand(ReqWeb003CdpBrowser browser, String expectedSource) throws Exception {
        chooseOutcome(browser, "build", "SUCCESS");
        browser.allowClipboard(origin.toString());
        browser.keyboardActivate("document.querySelector('[data-copy=review-check-command]')", "Copy the selected check command");
        var args = readCopiedCommand(browser, "review-check-command", "data-check-command");
        check(args.equals(List.of("bash", "scripts/dev-web.sh", "--acknowledge-single-operator",
                "--record-review-check", repository, review, expectedSource, "build", "SUCCESS")), "Wrong displayed launcher command");
        return args;
    }

    private static List<String> readCopiedCommand(ReqWeb003CdpBrowser browser, String action, String command) throws Exception {
        browser.waitForExpression("document.querySelector('[data-copy=" + action + "] + .copy-status')?.textContent === 'Copied'",
                "Clipboard confirms " + action);
        String copied = browser.evaluate("navigator.clipboard.readText()").toString();
        check(copied.equals(browser.evaluate("document.querySelector('[" + command + "]').textContent")),
                "The clipboard differs from the displayed command");
        var parser = new ProcessBuilder("python3", "-c", "import shlex, sys; print(*shlex.split(sys.argv[1]), sep=chr(10))",
                copied).start();
        check(parser.waitFor(5, TimeUnit.SECONDS) && parser.exitValue() == 0, "Unable to read launcher arguments");
        return new String(parser.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
    }

    private String invokeCopied(int expected) throws Exception {
        var args = selectedCheckCommand;
        return invoke(expected, List.of("review-check", "record", "--data-dir", data.toString(), "--repository", args.get(4),
                "--review", args.get(5), "--source", args.get(6), "--name", args.get(7), "--status", args.get(8)));
    }

    void recordSelectedCheck() throws Exception {
        check(invokeCopied(0).contains("Recorded build SUCCESS for " + contribution), "The command did not confirm the tested commit");
    }

    void verifyRecordedCheck(ReqWeb003CdpBrowser browser) throws Exception {
        browser.reload();
        browser.waitForText("build · Success");
        browser.waitForText("security · Missing");
        browser.waitForText("0 of 2 required approvals");
        browser.keyboardActivate("document.querySelector('[data-review-evidence] > summary')", "Read recorded check");
        browser.waitForExpression("document.querySelector('[data-evidence-kind=CHECK]')?.innerText.includes('Success · Current')"
                + " && document.querySelector('[data-evidence-kind=CHECK]').innerText.includes('" + contribution + "')",
                "The recorded check does not refer to the tested source");
        try (var client = HttpClient.newHttpClient()) {
            var uri = origin.resolve("/api/repositories/" + repository + "/pull-requests/" + review + "/evidence");
            var page = JsonMapper.builder().build().readTree(client.send(HttpRequest.newBuilder(uri).GET().build(),
                    HttpResponse.BodyHandlers.ofString()).body());
            reporter = UUID.fromString(page.path("items").get(0).path("reporter").asText()).toString();
        }
    }

    void moveSourceAndReject() throws Exception {
        nativeGit(hosted(), "update-ref", "refs/heads/feature/navigation", main, contribution);
        check(invokeCopied(3).contains("does not match the current review source"), "Stale command was accepted");
    }

    void captureMovedCommand(ReqWeb003CdpBrowser browser) throws Exception {
        browser.reload();
        browser.waitForText("build · Stale");
        browser.keyboardActivate("document.querySelector('[data-local-check-report] > summary')", "Inspect new source");
        assertWorktreeCopies(browser, main, "../moved check");
        selectedCheckCommand = copyBuildCommand(browser, main);
    }

    void withdrawWriteAccess() throws Exception {
        try (var store = new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:" + data.resolve("pull-requests.sqlite"), 1, 8)) {
            store.setReadPermission(repository, reporter, false).block();
        }
        check(invokeCopied(1).contains("Check recording unavailable"), "Retained command wrote after revocation");
    }

    void verifyReadOnlyCheck(ReqWeb003CdpBrowser browser) {
        browser.reload();
        browser.waitForText("build · Stale");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-local-check-report]')")),
                "A read-only review still offered a local report");
    }

    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
}
