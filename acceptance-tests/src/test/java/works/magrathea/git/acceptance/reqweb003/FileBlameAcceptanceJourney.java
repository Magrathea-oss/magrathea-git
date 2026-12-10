package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class FileBlameAcceptanceJourney {
    private static final String FILE = "docs/line + origins.txt";
    private static final String MOVEMENT_SOURCE = "docs/original café.txt";
    private static final String MOVEMENT_TARGET = "docs/copied-lines.txt";
    private static final String REORDERED = "docs/reordered-lines.txt";
    private static final String WHITESPACE_FILE = "docs/spacing + notes.txt";
    private static final String WHITESPACE_PATH = "docs/spacing%20%2B%20notes.txt";
    private static final String WHITESPACE_LINE = "document.querySelector('[data-blame-line=\"66\"] .blame-number')";
    private static final String OLD = "original lines.txt";
    private static final String NEXT = "document.querySelector('[data-blame-next]')";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String REFERENCE = "[data-file-inspection-error-reference]";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path seed, hosted;
    private final Map<String,String> env;
    private final RepositoryReadRecovery recovery;
    private String tip, formatted, invalid;
    private String movementOrigin, movementTip, movementFormatting;
    private String whitespaceOrigin, whitespaceFormatting, whitespaceMeaning, whitespaceIgnored, whitespaceTip;
    private String savedWhitespace;
    private tools.jackson.databind.JsonNode expectedFaultWindow;
    private static final String DEEP = "level/".repeat(32) + "file";

    FileBlameAcceptanceJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository,
            Path seed, Path hosted, Map<String,String> env) {
        this.steps = steps; this.browser = browser; this.origin = origin; this.repository = repository;
        this.seed = seed; this.hosted = hosted; this.env = env;
        this.recovery = new RepositoryReadRecovery(browser, hosted, ".file-blame", "/blame",
                "[data-blame-line], [data-blame-mode], [data-blame-movement], [data-blame-whitespace], [data-blame-parent], [data-blame-prev-page], [data-blame-next]");
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, env, seed).stripTrailing();
    }

    void seed() throws Exception {
        seed(false);
    }

    void seedLoose() throws Exception {
        seed(true);
    }

    private void seed(boolean loose) throws Exception {
        var lines = new ArrayList<String>();
        for (int n = 1; n <= 72; n++) lines.add("original line " + n);
        Files.writeString(seed.resolve(OLD), String.join("\n", lines) + "\n");
        Files.write(seed.resolve("binary.data"), new byte[]{0, 5, 7});
        Files.write(seed.resolve("invalid-utf8"), new byte[]{(byte) 0xc3, 0x28});
        Files.writeString(seed.resolve("empty.txt"), "");
        Files.writeString(seed.resolve("huge.txt"), "x".repeat(300_000));
        Files.writeString(seed.resolve("endings.txt"), "alpha\r\nbeta");
        Files.writeString(seed.resolve("late-nul.data"), "x".repeat(12000) + "\0binary tail");
        Files.writeString(seed.resolve("too-many.txt"), "x\n".repeat(16385));
        Files.writeString(seed.resolve("unassigned.txt"), "earlier line\n");
        Files.writeString(seed.resolve("café.txt"), "Unicode path\n");
        Files.createDirectories(seed.resolve(DEEP).getParent());
        Files.writeString(seed.resolve(DEEP), "Bounded tree work\n");
        git("add", "-A"); git("commit", "-m", "Introduce original lines");
        git("checkout", "-b", "side-lines");
        lines.set(69, "side branch line seventy");
        Files.writeString(seed.resolve(OLD), String.join("\n", lines) + "\n");
        git("commit", "-am", "Side branch contribution");
        git("checkout", "main");
        lines.set(69, "original line 70");
        lines.set(2, "main branch line three");
        Files.writeString(seed.resolve(OLD), String.join("\n", lines) + "\n");
        git("commit", "-am", "Main branch contribution");
        git("merge", "--no-ff", "side-lines", "-m", "Merge both sets of lines");
        git("mv", OLD, FILE);
        var text = Files.readString(seed.resolve(FILE)).replace("original line 7\n", "revised seventh line\n");
        Files.writeString(seed.resolve(FILE), text);
        git("add", "-A"); git("commit", "-m", "Rename and edit seventh line");
        Files.writeString(seed.resolve(FILE), text.replace("main branch line three", "    main branch line three"));
        Files.writeString(seed.resolve("unassigned.txt"), "earlier line\n!! ??? && 8910334 ??? !!\n");
        git("add", "-A");
        git("commit", "-m", "Indent a line");
        formatted = git("rev-parse", "HEAD");
        Files.writeString(seed.resolve(".git-blame-ignore-revs"), "# Formatting\n" + formatted + "\n");
        git("add", "-A"); git("commit", "-m", "Record formatting revision"); tip = git("rev-parse", "HEAD");
        git("checkout", "-b", "bad-blame-config");
        Files.writeString(seed.resolve(".git-blame-ignore-revs"), "refs/heads/main\n");
        git("commit", "-am", "Invalid ignore configuration"); invalid = git("rev-parse", "HEAD");
        git("checkout", "main");
        if (loose) {
            git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=100", "fetch", "--no-auto-maintenance",
                    seed.toUri().toString(), "+refs/heads/*:refs/heads/*");
            OpeningReviewJourney.finishHostedFixture(hosted);
        } else {
            try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var remote = new Git(repo)) {
                remote.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/*:refs/heads/*")).call();
            }
        }
    }

    void seedMovement() throws Exception {
        String original = numberedLines("Original shared provenance block", 8);
        String target = numberedLines("Existing destination before the copied block", 72);
        String shortBlock = numberedLines("The moved block preserves its original author", 3);
        String longBlock = numberedLines("The longer block retains its relative order", 14);
        Files.writeString(seed.resolve(MOVEMENT_SOURCE), original);
        Files.writeString(seed.resolve(MOVEMENT_TARGET), target);
        Files.writeString(seed.resolve(REORDERED), shortBlock + longBlock);
        movementOrigin = commit("Introduce the original and destination files");

        Files.writeString(seed.resolve(MOVEMENT_TARGET), target + original);
        Files.writeString(seed.resolve(REORDERED), longBlock + shortBlock);
        commit("Copy from an unchanged file and move a block in another file");
        Files.writeString(seed.resolve(MOVEMENT_TARGET), target.replace("before the copied block 3", " before the copied block 3") + original);
        movementFormatting = commit("Format an existing destination line");
        Files.writeString(seed.resolve(".git-blame-ignore-revs"), movementFormatting + "\n");
        movementTip = commit("Capture the ignore list for traced blame");
        publishMain();
    }

    void seedWhitespace() throws Exception {
        Path file = seed.resolve(WHITESPACE_FILE);
        String original = numberedLines("Original attribution record", 72);
        Files.writeString(file, original);
        whitespaceOrigin = commit("Introduce the line records");
        String indented = original.replace("Original attribution record 66\n", " \tOriginal attribution record 66  \n");
        Files.writeString(file, indented);
        whitespaceFormatting = commit("Indent the record on line sixty-six");
        String changed = indented.replace("Original attribution record 67", "Keep the substantive change on line sixty-seven");
        Files.writeString(file, changed);
        whitespaceMeaning = commit("Record a substantive change to line sixty-seven");
        Files.writeString(file, changed.replace("Original attribution record 72", "Original attribution record seventy-two"));
        whitespaceIgnored = commit("Spell out a record number");
        Files.writeString(seed.resolve(".git-blame-ignore-revs"), whitespaceIgnored + "\n");
        whitespaceTip = commit("Capture the separate ignore-revisions list");
        publishMain();
    }

    void verifyWhitespace() throws Exception {
        var ordinary = steps.revisionJson(query(whitespaceTip, WHITESPACE_FILE, 65, "all"));
        check(!ordinary.has("whitespace") && ordinary.path("lines").get(1).path("objectId").asText().equals(whitespaceFormatting),
                "Default blame must identify the spacing revision for the formatted line");
        for (String mode : List.of("all", "repository")) {
            for (boolean trace : List.of(false, true)) {
                for (int start : List.of(1, 65)) {
                    int end = start == 1 ? 64 : 72;
                    var page = steps.revisionJson(whitespaceQuery(start, mode, trace));
                    check(page.path("whitespace").asText().equals("ignore-all") && page.path("mode").asText().equals(mode)
                                    && page.path("movement").asText().equals(trace ? "trace" : "")
                                    && page.path("start").asInt() == start && page.path("commitId").asText().equals(whitespaceTip),
                            "Blame must identify its captured commit, attribution choices and line window");
                    var args = new ArrayList<>(List.of("--literal-pathspecs", "blame", "--line-porcelain", "--no-textconv",
                            "-w", "-L", start + "," + end));
                    if (trace) args.addAll(List.of("-M", "-C", "-C", "-C"));
                    if (mode.equals("repository")) args.addAll(List.of("--ignore-rev", whitespaceIgnored));
                    args.addAll(List.of(whitespaceTip, "--", WHITESPACE_FILE));
                    var porcelain = git(args.toArray(String[]::new)).lines().toList();
                    var lines = page.path("lines");
                    verifyNativeOrigins(porcelain, lines, WHITESPACE_FILE, start, end);
                    var texts = porcelain.stream().filter(line -> line.startsWith("\t")).map(line -> line.substring(1)).toList();
                    check(texts.equals(lines.valueStream().map(line -> line.path("text").asText()).toList()),
                            "Whitespace matching must preserve the captured source text byte for byte in each line");
                    if (start == 65) {
                        check(lines.get(1).path("objectId").asText().equals(whitespaceOrigin)
                                        && lines.get(2).path("objectId").asText().equals(whitespaceMeaning),
                                "Attribution must skip spacing-only edits and retain substantive changes");
                    }
                }
            }
        }
    }

    void restoreWhitespace() throws Exception {
        String base = origin + "/#/repositories/" + repository;
        browser.setViewport(390, 844, true);
        browser.navigate(base + "/blob/" + whitespaceTip + "/" + WHITESPACE_PATH);
        browser.waitForText("Original attribution record 1");
        browser.keyboardActivate("document.querySelector('[data-file-blame]')", "Open file blame");
        browser.waitForText("Ignore whitespace");
        browser.keyboardActivate("document.querySelector('[data-blame-whitespace]')", "Ignore whitespace");
        browser.waitForExpression("location.hash.includes('/repository/1/ignore-whitespace/path/')", "Save the whitespace choice");
        browser.waitForText("Include whitespace changes");
        browser.keyboardActivate("document.querySelector('[data-blame-movement]')", "Trace moved and copied lines");
        browser.waitForExpression("location.hash.includes('/repository/1/trace/ignore-whitespace/path/') && !!" + NEXT,
                "Movement tracing and whitespace filtering are independent");
        String request = recovery.failNextWindow(NEXT);
        check(request.contains("whitespace=ignore-all") && request.contains("movement=trace") && request.contains("start=65")
                        && request.contains("mode=repository") && request.contains(whitespaceTip), "The failed request lost its attribution selection");
        Files.writeString(seed.resolve(WHITESPACE_FILE), "Replacement text on the advanced branch\n");
        commit("Advance the default beyond the whitespace selection");
        publishMain();
        recovery.recover(request, "document.querySelector('[data-blame-line] .blame-number')");
        savedWhitespace = base + "/blame/" + whitespaceTip + "/repository/65/trace/ignore-whitespace/path/" + WHITESPACE_PATH;
        browser.reload();
        browser.waitForText("Lines 65–72 of 72");
        check(savedWhitespace.equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The captured window and whitespace choice must survive a mobile reload after the default moves");
    }

    void checkWhitespaceSource() throws Exception {
        browser.keyboardActivate("document.querySelector('[data-blame-mode]')", "Show every revision in the same window");
        browser.waitForExpression("location.hash.includes('/all/65/trace/ignore-whitespace/path/') && !!" + WHITESPACE_LINE,
                "Changing the ignore-revisions mode must preserve both independent choices");
        browser.keyboardActivate("document.querySelector('[data-blame-whitespace]')", "Include whitespace changes in attribution");
        String formattingLink = "/blob/" + whitespaceFormatting + "/" + WHITESPACE_PATH + "#L66";
        browser.waitForExpression("location.hash.includes('/all/65/trace/path/') && " + WHITESPACE_LINE + "?.href.endsWith("
                + JSON.writeValueAsString(formattingLink) + ")", "Ordinary blame restores the formatting commit");
        browser.back();
        String original = "/blob/" + whitespaceOrigin + "/" + WHITESPACE_PATH + "#L66";
        browser.waitForExpression(WHITESPACE_LINE + "?.href.endsWith(" + JSON.writeValueAsString(original) + ")",
                "Back restores the original Git attribution");
        browser.keyboardActivate(WHITESPACE_LINE, "Open the pre-formatting source line");
        browser.waitForExpression("location.hash.endsWith(" + JSON.writeValueAsString(original) + ")"
                + " && document.activeElement?.dataset.sourceLine === '66'"
                + " && document.querySelector('[data-line-text=\"66\"]')?.textContent === 'Original attribution record 66\\n'",
                "The source permalink opens the original line text and focuses the selected line");
    }

    void denyWhitespace() throws Exception {
        String ordinary = query(whitespaceTip, WHITESPACE_FILE, 65, "all");
        steps.assertRevisionFailure(ordinary + "&whitespace=unknown", 400);
        steps.assertRevisionFailure(ordinary + "&whitespace=", 400);
        steps.assertRevisionFailure(ordinary + "&whitespace=ignore-all&whitespace=ignore-all", 400);
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(whitespaceQuery(65, "repository", true), 403);
        browser.navigate(savedWhitespace);
        browser.waitForText("Repository unavailable");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-blame-line], [data-blame-whitespace]')")),
                "The saved whitespace selection cannot display attribution after revocation");
    }

    private String whitespaceQuery(int start, String mode, boolean trace) {
        return query(whitespaceTip, WHITESPACE_FILE, start, mode) + (trace ? "&movement=trace" : "") + "&whitespace=ignore-all";
    }

    private static String numberedLines(String label, int count) {
        return java.util.stream.IntStream.rangeClosed(1, count).mapToObj(number -> label + " " + number + "\n")
                .collect(java.util.stream.Collectors.joining());
    }

    private String commit(String message) throws Exception {
        git("add", "-A");
        git("commit", "-m", message);
        return git("rev-parse", "HEAD");
    }

    private void publishMain() throws Exception {
        git("--git-dir=" + hosted, "fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void verifyMovement() throws Exception {
        var ordinary = steps.revisionJson(query(movementTip, MOVEMENT_TARGET, 65, "all"));
        check(ordinary.path("lines").get(8).path("sourcePath").asText().equals(MOVEMENT_TARGET),
                "The standard fixture must attribute the copied line to its destination");
        for (String mode : List.of("all", "repository")) {
            verifyNativeMovement(MOVEMENT_TARGET, 1, 64, mode);
            verifyNativeMovement(MOVEMENT_TARGET, 65, 80, mode);
        }
        verifyNativeMovement(REORDERED, 1, 17, "all");
        var moved = steps.revisionJson(traceQuery(REORDERED, 1, "all")).path("lines").get(14);
        check(moved.path("objectId").asText().equals(movementOrigin) && moved.path("sourceLine").asInt() == 1,
                "Native tracing must locate the original line before the intra-file move");
        var traced = steps.revisionJson(traceQuery(MOVEMENT_TARGET, 65, "all"));
        var copied = traced.path("lines").get(8);
        check(copied.path("sourcePath").asText().equals(MOVEMENT_SOURCE)
                        && copied.path("objectId").asText().equals(movementOrigin) && copied.path("sourceLine").asInt() == 1,
                "Native tracing must locate the unchanged original, not just the copy commit");
        var configured = steps.revisionJson(traceQuery(MOVEMENT_TARGET, 1, "repository")).path("lines").get(2);
        check(configured.path("ignored").asBoolean() && configured.path("text").asText().contains("before the copied block 3"),
                "Tracing lost the captured ignore rule or changed the displayed line");
    }

    private void verifyNativeMovement(String path, int start, int end, String mode) throws Exception {
        var args = new ArrayList<>(List.of("-c", "core.quotePath=true", "blame", "--line-porcelain",
                "-M", "-C", "-C", "-C", "-L", start + "," + end));
        if (mode.equals("repository")) args.addAll(List.of("--ignore-rev", movementFormatting));
        args.addAll(List.of(movementTip, "--", path));
        var porcelain = git(args.toArray(String[]::new)).lines().toList();
        var page = steps.revisionJson(traceQuery(path, start, mode));
        check(page.path("movement").asText().equals("trace") && page.path("start").asInt() == start
                        && page.path("mode").asText().equals(mode), "Blame must expose the exact selected native movement trace");
        verifyNativeOrigins(porcelain, page.path("lines"), path, start, end);
    }

    private static void verifyNativeOrigins(List<String> porcelain, JsonNode lines, String path, int start, int end) {
        var origins = porcelain.stream().filter(line -> line.matches("[0-9a-f]{40} [0-9]+ [0-9]+( [0-9]+)?")).toList();
        var paths = porcelain.stream().filter(line -> line.startsWith("filename "))
                .map(line -> org.eclipse.jgit.util.QuotedString.GIT_PATH.dequote(line.substring(9))).toList();
        check(lines.size() == end - start + 1 && paths.size() == lines.size() && origins.size() == lines.size(),
                "Blame must expose the complete selected window");
        for (int index = 0; index < lines.size(); index++) {
            var row = lines.get(index);
            String[] expected = origins.get(index).split(" ");
            check(row.path("objectId").asText().equals(expected[0]) && row.path("sourceLine").asInt() == Integer.parseInt(expected[1])
                            && row.path("number").asInt() == Integer.parseInt(expected[2]) && row.path("sourcePath").asText().equals(paths.get(index)),
                    "Attributed line differs from native Git at " + path + ":" + (start + index));
        }
    }

    void restoreMovement() throws Exception {
        String pinned = origin + "/#/repositories/" + repository + "/blame/" + movementTip;
        browser.setViewport(390, 844, true);
        browser.navigate(pinned + "/all/1/path/" + MOVEMENT_TARGET);
        browser.keyboardActivate("document.querySelector('[data-blame-movement]')", "Trace moved and copied lines");
        browser.waitForExpression("location.href.includes('/all/1/trace/path/')", "The movement choice is captured");
        browser.keyboardActivate(NEXT, "Next traced lines");
        browser.waitForText("Lines 65–80 of 80");
        Files.writeString(seed.resolve(MOVEMENT_TARGET), "A later revision has a different file.\n");
        commit("Move the default beyond the traced revision");
        publishMain();
        browser.reload();
        browser.waitForText("Lines 65–80 of 80");
        check((pinned + "/all/65/trace/path/" + MOVEMENT_TARGET).equals(browser.evaluate("location.href")),
                "Reload lost the captured movement choice or line window");
        browser.keyboardActivate("document.querySelector('[data-blame-mode]')", "Apply repository ignore list");
        browser.waitForExpression("location.hash.includes('/repository/65/trace/path/')", "Changing the ignore mode keeps tracing");
        browser.waitForText("Lines 65–80 of 80");
        check(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Mobile traced blame overflows horizontally");
        browser.keyboardActivate("document.querySelectorAll('[data-blame-line]')[8].querySelector('.blame-number')", "Open the original copied line");
        browser.waitForExpression("location.hash.endsWith('/blob/" + movementOrigin
                + "/docs/original%20caf%C3%A9.txt#L1') && !!document.querySelector('[data-line-text][data-selected]')",
                "The source permalink selects the original object, path and line");
        var selectedText = browser.evaluate("document.querySelector('[data-line-text][data-selected]').textContent");
        check("Original shared provenance block 1".equals(String.valueOf(selectedText).stripTrailing()),
                "The permalink did not select the original Git line text");
    }

    void rejectInvalidMovement() throws Exception {
        steps.assertRevisionFailure(query(movementTip, MOVEMENT_TARGET, 65, "all") + "&movement=unknown", 400);
        steps.assertRevisionFailure(traceQuery(MOVEMENT_TARGET, 65, "all") + "&movement=trace", 400);
    }

    void rejectRevokedMovement() throws Exception {
        steps.assertRevisionFailure(traceQuery(MOVEMENT_TARGET, 65, "all"), 403);
        browser.navigate(origin + "/#/repositories/" + repository + "/blame/" + movementTip + "/all/65/trace/path/" + MOVEMENT_TARGET);
        browser.waitForText("Repository unavailable");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-blame-line], [data-blame-movement]')")),
                "Revoked traced attribution remained visible");
    }

    private String traceQuery(String path, int start, String mode) {
        return query(movementTip, path, start, mode) + "&movement=trace";
    }

    private String query(String commit, String path, int start, String mode) {
        return "/blame?commitId=" + commit + "&path=" + URLEncoder.encode(path, StandardCharsets.UTF_8) + "&start=" + start + "&mode=" + mode;
    }

    void verifyAttribution() throws Exception {
        check(steps.get("/api/repositories/" + repository).body().contains("urn:magrathea-git:rel:blame"), "Repository has no advertised line attribution");
        var titles = new HashMap<String, String>();
        for (String mode : List.of("repository", "all")) {
            var args = new ArrayList<>(List.of("-c", "blame.markIgnoredLines=true", "-c", "blame.markUnblamableLines=true",
                    "blame", "--line-porcelain"));
            if (mode.equals("repository")) args.addAll(List.of("--ignore-rev", formatted));
            args.addAll(List.of(tip, "--", FILE));
            var porcelain = git(args.toArray(String[]::new)).lines().toList();
            var origins = porcelain.stream().filter(s -> s.matches("[0-9a-f]{40} [0-9]+ [0-9]+( [0-9]+)?")).toList();
            var names = porcelain.stream().filter(s -> s.startsWith("filename ")).map(s -> s.substring(9)).toList();
            check(origins.size() == 72 && names.size() == 72, "Native blame oracle incomplete");
            int index = 0;
            for (int start : List.of(1,65)) {
                var page = steps.revisionJson(query(tip, FILE, start, mode));
                check(page.path("status").asText().equals("TEXT") && page.path("totalLines").asInt() == 72
                        && page.path("commitId").asText().equals(tip) && page.path("path").asText().equals(FILE)
                        && page.path("mode").asText().equals(mode) && page.path("start").asInt() == start
                        && page.path("lines").size() == (start == 1 ? 64 : 8)
                        && (start == 1 ? page.path("nextStart").asInt() == 65 : !page.has("nextStart")), "Blame window is not pinned or bounded");
                for (var row : page.path("lines")) {
                    String[] expected = origins.get(index).split(" ");
                    check(row.path("number").asInt() == Integer.parseInt(expected[2])
                            && row.path("sourceLine").asInt() == Integer.parseInt(expected[1])
                            && row.path("objectId").asText().equals(expected[0]) && row.path("sourcePath").asText().equals(names.get(index)),
                            "Incorrect native Git line provenance at " + (index+1) + " in " + mode);
                    if (!titles.containsKey(expected[0])) titles.put(expected[0], git("show", "-s", "--format=%s", expected[0]));
                    check(!row.path("metadata").path("author").asText().isBlank() && row.path("metadata").path("title").asText().equals(titles.get(expected[0])), "Missing source metadata");
                    if (index == 2) check(row.path("ignored").asBoolean() == mode.equals("repository")
                            && row.path("text").asText().equals("    main branch line three"), "Ignored revision changed the displayed text or attribution flag");
                    index++;
                }
                check(!page.toString().contains("author-mail") && !page.toString().contains("@example.test"), "Porcelain email leaked");
            }
        }
    }

    void verifyFirstParent() throws Exception {
        String merge = git("rev-parse", tip + "~3");
        String side = git("rev-parse", merge + "^2");
        var ordinary = steps.revisionJson(query(tip, FILE, 65, "all"));
        check(ordinary.path("lines").get(5).path("objectId").asText().equals(side),
                "Ordinary blame must attribute line seventy to the side branch");
        for (String mode : List.of("all", "repository")) {
            for (int start : List.of(1, 65)) {
                int end = start == 1 ? 64 : 72;
                var args = new ArrayList<>(List.of("blame", "--line-porcelain", "--first-parent", "-L", start + "," + end));
                String options = "&traversal=first-parent";
                if (mode.equals("repository")) {
                    args.addAll(List.of("--ignore-rev", formatted, "-w", "-M", "-C", "-C", "-C"));
                    options += "&movement=trace&whitespace=ignore-all";
                }
                args.addAll(List.of(tip, "--", FILE));
                var porcelain = git(args.toArray(String[]::new)).lines().toList();
                var page = steps.revisionJson(query(tip, FILE, start, mode) + options);
                var lines = page.path("lines");
                verifyNativeOrigins(porcelain, lines, FILE, start, end);
                var text = porcelain.stream().filter(line -> line.startsWith("\t")).map(line -> line.substring(1)).toList();
                check(page.path("traversal").asText().equals("first-parent") && page.path("mode").asText().equals(mode)
                                && page.path("commitId").asText().equals(tip) && page.path("start").asInt() == start
                                && text.equals(lines.valueStream().map(line -> line.path("text").asText()).toList()),
                        "Blame did not return the captured first-parent selection");
                if (start == 65) check(lines.get(5).path("objectId").asText().equals(merge),
                        "First-parent blame must attribute the side branch line to the integration merge");
            }
        }
    }

    void restoreFirstParent() throws Exception {
        String base = origin + "/#/repositories/" + repository + "/blame/" + tip + "/all/65";
        String path = "/path/docs/line%20%2B%20origins.txt";
        String selected = base + "/first-parent" + path;
        String toggle = "document.querySelector('[data-blame-traversal]')";
        browser.setViewport(390, 844, true);
        browser.navigate(base + path);
        browser.waitForText("Side branch contribution");
        browser.keyboardActivate(toggle, "Follow only first parents");
        browser.waitForText("Merge both sets of lines");
        check(selected.equals(browser.evaluate("location.href")), "Traversal changed the captured line window");
        Files.writeString(seed.resolve(FILE), "Replacement on the advanced branch\n");
        commit("Advance the default branch beyond the captured blame");
        publishMain();
        browser.reload();
        browser.waitForText("Lines 65–72 of 72");
        browser.waitForText("Merge both sets of lines");
        String source = "/blob/" + git("rev-parse", tip + "~3") + "/original%20lines.txt#L70";
        browser.waitForExpression("document.querySelector('[data-blame-line=\"70\"] .blame-number')?.href.endsWith("
                + JSON.writeValueAsString(source) + ") && document.documentElement.scrollWidth <= innerWidth",
                "First-parent blame links to the integration commit's source line without mobile overflow");
        browser.keyboardActivate(toggle, "Follow all parents");
        browser.waitForText("Side branch contribution");
        browser.back();
        browser.waitForText("Merge both sets of lines");
        check(selected.equals(browser.evaluate("location.href")), "Back did not restore first-parent blame");
    }

    void rejectInvalidFirstParent() throws Exception {
        String base = query(tip, FILE, 65, "all");
        steps.assertRevisionFailure(base + "&traversal=all-parents", 400);
        steps.assertRevisionFailure(base + "&traversal=", 400);
        steps.assertRevisionFailure(base + "&traversal=first-parent&traversal=first-parent", 400);
    }

    void rejectRevokedFirstParent() throws Exception {
        steps.assertRevisionFailure(query(tip, FILE, 65, "all") + "&traversal=first-parent", 403);
        browser.reload();
        browser.waitForText("Repository unavailable");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-blame-line], [data-blame-parent], [data-blame-traversal]')")),
                "Revoked READ must conceal the first-parent attribution");
    }

    void verifyLimits() throws Exception {
        for (var item : Map.of("binary.data","BINARY","invalid-utf8","BINARY","late-nul.data","BINARY",
                "huge.txt","TOO_LARGE","too-many.txt","TOO_LARGE","empty.txt","TEXT",DEEP,"WORK_LIMIT").entrySet()) {
            var p = steps.revisionJson(query(tip,item.getKey(),1,"repository"));
            check(p.path("status").asText().equals(item.getValue()) && p.path("lines").isEmpty() && !p.has("nextStart"), "Incorrect blame state for " + item.getKey());
        }
        var named = steps.revisionJson(query(tip,"café.txt",1,"all")).path("lines").get(0);
        check(named.path("sourcePath").asText().equals("café.txt"), "Git-quoted name lost its original UTF-8 path");
        var newLine = steps.revisionJson(query(tip,"unassigned.txt",1,"repository")).path("lines").get(1);
        var marked = git("-c","blame.markUnblamableLines=true","blame","--root","-s","-l","--ignore-rev",formatted,tip,"--","unassigned.txt");
        check(marked.lines().skip(1).findFirst().orElseThrow().startsWith("*")
                && newLine.path("unblamable").asBoolean() && newLine.path("objectId").asText().equals(formatted),
                "Git's unassignable origin changed");
        var ends = steps.revisionJson(query(tip,"endings.txt",1,"all")).path("lines");
        check(ends.size()==2 && ends.get(0).path("text").asText().equals("alpha") && ends.get(1).path("text").asText().equals("beta"), "Line endings changed the displayed content");
        check(steps.revisionJson(query(invalid,FILE,1,"repository")).path("status").asText().equals("INVALID_IGNORE_FILE"), "Invalid ignore configuration was silently applied");
        check(steps.revisionJson(query(invalid,FILE,1,"all")).path("lines").size()==64, "Ordinary blame depends on ignore configuration");
    }

    void browserJourney() throws Exception {
        browser.navigate(origin + "/#/repositories/" + repository + "/blob/" + tip + "/docs/line%20%2B%20origins.txt");
        browser.waitForText("side branch line seventy");
        browser.keyboardActivate("document.querySelector('[data-file-blame]')", "Blame file");
        browser.waitForText("Main branch contribution");
        browser.waitForText("Ignored revision");
        browser.physicalClick("document.querySelector('[data-blame-next]')", "Next blame lines");
        browser.waitForText("Side branch contribution");
        browser.reload();
        browser.waitForText("Side branch contribution");
        check(String.valueOf(browser.evaluate("document.querySelector('[data-blame-line]').getAttribute('data-blame-line')")).equals("65"), "Reload lost line window");
        browser.physicalClick("document.querySelector('[data-blame-mode]')", "Show every revision");
        browser.waitForExpression("location.hash.includes('/all/')", "Ordinary blame address");
        browser.waitForText("Apply repository ignore list");
        browser.physicalClick("document.querySelector('[data-blame-prev-page]')", "First blame lines");
        browser.waitForText("Indent a line");
        browser.physicalClick("document.querySelector('[data-blame-line=\"3\"] [data-blame-parent]')", "Blame before the change");
        browser.waitForText("Main branch contribution");
        browser.evaluate("history.back()");
        browser.waitForText("Indent a line");
        browser.setViewport(1440,900,false); browser.screenshot(Path.of("/tmp/magrathea-blame-desktop.png"));
        browser.setViewport(390,844,true);
        check(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Mobile blame overflows horizontally");
        browser.screenshot(Path.of("/tmp/magrathea-blame-mobile.png"));
    }

    void checkSourcePermalink() throws Exception {
        String location = origin + "/#/repositories/" + repository + "/blame/" + tip + "/all/65/path/docs/line%20%2B%20origins.txt";
        browser.navigate(location);
        browser.waitForText("side branch line seventy");
        var porcelain = git("blame", "--line-porcelain", "-L", "70,70", tip, "--", FILE).lines().toList();
        var row = porcelain.getFirst().split(" ");
        String original = porcelain.stream().filter(s -> s.startsWith("filename ")).findFirst().orElseThrow().substring(9);
        String expectedText = git("show", row[0] + ":" + original).lines().toList().get(Integer.parseInt(row[1]) - 1);
        check(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-blame-line=\"70\"] a.blame-number')")),
                "The annotated line number has no original-source permalink");
        browser.physicalClick("document.querySelector('[data-blame-line=\"70\"] a.blame-number')", "Open original source line");
        String expectedPath = java.util.Arrays.stream(original.split("/"))
                .map(s -> URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20")).collect(java.util.stream.Collectors.joining("/"));
        browser.waitForExpression("location.hash.endsWith('/blob/" + row[0] + "/" + expectedPath + "#L" + row[1]
                + "') && !!document.querySelector('[data-line-text][data-selected]')", "Native Git commit, historical file and line");
        check(expectedText.equals(String.valueOf(browser.evaluate("document.querySelector('[data-line-text][data-selected]').textContent")).stripTrailing()),
                "Selected origin disagrees with the original Git blob");
    }

    void retryWindow() throws Exception {
        String failed = failSelectedWindow();
        check(failed.contains("start=65") && failed.contains("mode=repository"),
                "The failed request lost its line window or ignore mode");
        recoverSelectedWindow(failed);
    }

    void retryUnexpectedWindow(Path catalog) throws Exception {
        browser.setViewport(1440, 900, false);
        recoverSelectedWindow(failUnexpectedWindow(catalog));
        recovery.requireClearedReference(REFERENCE);
    }

    void denyUnexpectedRetry(Path catalog) throws Exception {
        failUnexpectedWindow(catalog);
        steps.removeCurrentRepositoryReadGrant();
        checkDeniedRetry();
        recovery.requireClearedReference(REFERENCE);
    }

    private void recoverSelectedWindow(String request) {
        var reads = recovery.recover(request, "document.querySelector('[data-blame-line] .blame-number')");
        check(reads.requests().stream().allMatch(read -> request.equals(read.pathAndQuery())),
                "Blame retry read a resource other than the selected window");
        check(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-blame-line=\"65\"]')"
                + " && !document.querySelector('[data-blame-line=\"1\"]')"
                + " && document.querySelector('[data-blame-line=\"70\"] code')?.textContent==='side branch line seventy'")),
                "Recovered blame does not render the exact pinned lines");
        browser.waitForText("Show every revision");
    }

    String failSelectedWindow() throws Exception {
        openFirstWindow();
        return recovery.failNextWindow(NEXT);
    }

    private String failUnexpectedWindow(Path catalog) throws Exception {
        openFirstWindow();
        String request = "/api/repositories/" + repository + query(tip, FILE, 65, "repository").replace("+", "%20");
        recovery.failInternalRead((String) browser.evaluate(NEXT + ".href"),
                () -> browser.keyboardActivate(NEXT, "Open the next line window in repository mode"),
                request, catalog, REFERENCE, null);
        return request;
    }

    private void openFirstWindow() {
        browser.navigate(origin + "/#/repositories/" + repository + "/blame/" + tip + "/repository/1/path/docs/line%20%2B%20origins.txt");
        browser.waitForExpression("!!" + NEXT, "Attribution has a second line window");
    }

    void loseBlameParent() throws Exception {
        expectedFaultWindow = steps.revisionJson(faultQuery("all"));
        check(expectedFaultWindow.path("lines").size() == 8, "The captured fault fixture needs eight lines");
        browser.setViewport(390, 844, true);
        browser.navigate(faultLocation());
        browser.waitForExpression("!!document.querySelector('[data-blame-line=\"70\"]')", "The original traced blame window is visible");
        withoutBlameObject(formatted, () -> {
            var nativeResult = git("--git-dir=" + hosted, "blame", "--line-porcelain", "-L", "65,72", tip, "--", FILE);
            check(nativeResult.contains("Could not read " + formatted) && nativeResult.contains("filename "),
                    "Native Git did not produce a partial successful attribution");
            assertUnavailable(faultQuery("all"), formatted);
            git("--git-dir=" + hosted, "update-ref", "refs/heads/main", invalid, tip);
            OpeningReviewJourney.finishHostedFixture(hosted);
            browser.reload();
            browser.waitForText("Git could not read an object required for this revision.");
            check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-blame-line], [data-blame-parent]')"
                    + " && !!document.querySelector('[data-file-inspection-retry] button')")),
                    "The failed native attribution displayed partial lines or hid the retry");
        });
    }

    void recoverFaultWindow() throws Exception {
        var observed = recovery.recover("/api/repositories/" + repository + faultQuery("all").replace("+", "%20"),
                "document.querySelector('[data-blame-line] .blame-number')");
        check(observed.requests().stream().allMatch(read -> read.pathAndQuery().endsWith(faultQuery("all").replace("+", "%20")))
                && faultLocation().equals(browser.evaluate("location.href")) && expectedFaultWindow.equals(steps.revisionJson(faultQuery("all"))),
                "Recovery changed the bounded line window, source path, trace mode or capture");
        check(git("--git-dir=" + hosted, "rev-parse", "refs/heads/main").equals(invalid), "The default branch did not advance");
        verifyAttribution();
    }

    void checkMissingBlameBlobs() throws Exception {
        for (String selection : List.of(tip + ":" + FILE, formatted + "^:" + FILE, formatted + "^^{tree}", tip + ":.git-blame-ignore-revs")) {
            String oid = git("rev-parse", selection);
            if (selection.endsWith(".git-blame-ignore-revs")) {
                withoutBlameObject(oid, () -> {
                    assertUnavailable(faultQuery("repository"), oid);
                    check(expectedFaultWindow.equals(steps.revisionJson(faultQuery("all"))),
                            "Ordinary blame consulted unavailable ignore rules");
                });
            } else {
                withoutBlameObject(oid, () -> assertUnavailable(faultQuery("all"), oid));
            }
        }
        git("--git-dir=" + hosted, "fsck", "--strict", "--no-dangling");
    }

    void denyObjectFailure() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        withoutBlameObject(formatted, () -> {
            var response = steps.get("/api/repositories/" + repository + faultQuery("all"));
            check(response.statusCode() == 403 && !response.body().contains(PROBLEM) && !response.body().contains(formatted),
                    "A denied request disclosed object availability");
        });
    }

    private String faultQuery(String mode) {
        return query(tip, FILE, 65, mode) + "&movement=trace";
    }

    private String faultLocation() {
        return origin + "/#/repositories/" + repository + "/blame/" + tip + "/all/65/trace/path/docs/line%20%2B%20origins.txt";
    }

    private void assertUnavailable(String selection, String object) throws Exception {
        var response = steps.get("/api/repositories/" + repository + selection);
        check(response.statusCode() == 503, "Required blame object failed to return a typed 503, received " + response.statusCode());
        var problem = JSON.readTree(response.body());
        check(PROBLEM.equals(problem.path("type").asText())
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !problem.has("lines") && !response.body().contains(object) && !response.body().contains(hosted.toString()),
                "Blame did not return a safe unavailable object problem");
    }

    private void withoutBlameObject(String object, CheckedAction body) throws Exception {
        Path stored = hosted.resolve("objects").resolve(object.substring(0, 2)).resolve(object.substring(2));
        Path withheld = seed.resolve("withheld-native-blame-object");
        Files.move(stored, withheld);
        try {
            body.run();
        } finally {
            Files.move(withheld, stored);
        }
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }

    void checkDeniedRetry() { recovery.denied(); }

    void checkInvalid(String blob) throws Exception {
        steps.assertRevisionFailure(query(blob,FILE,1,"all"),404);
        steps.assertRevisionFailure(query(tip,"../README.md",1,"all"),404);
        steps.assertRevisionFailure(query(tip,"docs",1,"all"),404);
        steps.assertRevisionFailure(query(tip,FILE,0,"all"),400);
        steps.assertRevisionFailure(query(tip,FILE,73,"all"),400);
        steps.assertRevisionFailure(query(tip,FILE,1,"other"),400);
        steps.assertRevisionFailure(query(tip,FILE,1,"all") + "&start=2",400);
    }
    void verifyForeign(String other) throws Exception {
        var response = steps.get("/api/repositories/" + other + query(tip,FILE,1,"all"));
        check(response.statusCode() == 404 && !response.body().contains(FILE) && !response.body().contains(tip), "Blame crossed repository identity");
    }
    void checkRevoked() throws Exception {
        steps.assertRevisionFailure(query(tip,FILE,65,"repository"),403);
        browser.reload(); browser.waitForText("Repository unavailable");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-blame-line]')")), "Revoked line data remained visible");
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
