package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class MarkdownFileHeadingJourney {
    private static final String GUIDE = "docs/setup.md";
    private static final String TEXT = "docs/setup.txt";
    private static final String BINARY = "docs/binary.md";
    private static final String DENSE = "docs/sections.markdown";
    private static final String SUMMARY = "document.querySelector('[data-source-headings]')";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ORIGINAL = """
            # Setup

            ```text
            # Fenced example
            ```

            <div>
            # Literal HTML
            </div>

            """ + "one\rtwo\n" + "x\n".repeat(94) + "\nSetup\n-----\n";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path hosted;
    private final Path seed;
    private final String base;
    private String captured;
    private String saved;
    private int laterLine;
    private String laterText;

    MarkdownFileHeadingJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repositoryId, Path hosted, Path seed) {
        this.steps = steps;
        this.browser = browser;
        this.hosted = hosted;
        this.seed = seed;
        this.base = origin + "/#/repositories/" + repositoryId;
    }

    void publish() throws Exception {
        Files.createDirectories(seed.resolve("docs"));
        git("init", "-q", "--initial-branch=main");
        Files.writeString(seed.resolve(GUIDE), ORIGINAL);
        Files.writeString(seed.resolve(TEXT), ORIGINAL);
        Files.write(seed.resolve(BINARY), new byte[]{'#', ' ', 'x', 0, '\n'});
        Files.writeString(seed.resolve(DENSE), "# Ω inside the long release documentation\n".repeat(105));
        git("add", "docs");
        git("commit", "--no-gpg-sign", "-qm", "Record a Markdown guide");
        captured = git("rev-parse", "HEAD").strip();
        publishMain();
        String[] nativeLines = hostedGit("cat-file", "blob", captured + ":" + GUIDE).split("\n");
        laterLine = List.of(nativeLines).indexOf("Setup") + 1;
        require(laterLine > 100, "The native Git heading must be beyond the first source window");
        laterText = nativeLines[laterLine - 1] + "\n";
        browser.setViewport(390, 844, true);
        browser.navigate(blob(GUIDE));
        browser.waitForExpression("document.querySelector('[data-line-text=\"1\"]')?.textContent === "
                + JSON.writeValueAsString(nativeLines[0] + "\n"), "The source view displays the native Git Markdown file");
    }

    void checkOutline() throws Exception {
        browser.keyboardActivate(SUMMARY, "Open the Markdown Headings disclosure");
        browser.waitForExpression("!!" + link(laterLine), "The later heading is listed in the outline");
        require(Boolean.TRUE.equals(browser.evaluate("""
                document.querySelector('[data-source-headings]').parentElement.open
                && !document.querySelector('.file-blob div')
                && document.documentElement.scrollWidth <= innerWidth
                """)), "The outline fits the mobile viewport and preserves literal source");
        require(("[1," + laterLine + "]").equals(browser.evaluate("""
                JSON.stringify(Array.from(document.querySelectorAll('[data-source-heading]'),
                  link => Number(link.dataset.sourceHeading)))
                """)), "Only real Markdown headings must link to their native Git line numbers");
        require((blob(GUIDE) + "#L1").equals(browser.evaluate(link(1) + ".href")), "The first Setup link must use its captured Git line");
        saved = (String) browser.evaluate(link(laterLine) + ".href");
        require((blob(GUIDE) + "#L" + laterLine).equals(saved), "The later Setup link must use its captured Git line");
        require(Boolean.TRUE.equals(browser.evaluate(link(1) + ".ariaLabel === 'Setup, line 1' && "
                + link(laterLine) + ".ariaLabel === 'Setup, line " + laterLine + "'")), "Duplicate headings need distinguishable accessible names");
    }

    void advanceAndOpen() throws Exception {
        Files.writeString(seed.resolve(GUIDE), "# Replaced guide\n");
        git("add", GUIDE);
        git("commit", "--no-gpg-sign", "-qm", "Replace the Markdown guide");
        publishMain();
        require(!hostedGit("rev-parse", "HEAD").strip().equals(captured), "Native Git must advance the default branch");
        long previousReads = fileReads();
        browser.keyboardActivate(link(laterLine), "Open the later Setup heading");
        checkSelection();
        require(fileReads() == previousReads, "The loaded outline must select a line without rereading the blob");
    }

    void restore() throws Exception {
        browser.reload();
        checkSelection();
        try (var reader = ReqWeb003CdpBrowser.launch()) {
            reader.navigate(saved);
            checkSelection(reader);
        }
    }

    void checkNonMarkdown() throws Exception {
        browser.navigate(blob(TEXT));
        browser.waitForExpression("document.querySelector('[data-line-text=\"1\"]')?.textContent === '# Setup\\n'",
                "The corresponding UTF-8 text file is available");
        require(Boolean.TRUE.equals(browser.evaluate("!" + SUMMARY)), "Plain text must have no Markdown outline");
        browser.navigate(blob(BINARY) + "#L1");
        browser.waitForText("Line links require UTF-8 text");
        require(Boolean.TRUE.equals(browser.evaluate("!" + SUMMARY)), "Binary Markdown paths must have no outline");
    }

    void checkBoundedOutline() throws Exception {
        browser.navigate(blob(DENSE));
        browser.waitForText("File exceeds preview limit");
        browser.physicalClick("document.querySelector('[data-open-lines]')", "Read the larger Markdown file");
        browser.waitForExpression("!!" + SUMMARY, "The .markdown file supplies a heading outline");
        browser.physicalClick(SUMMARY, "Open the dense Markdown outline");
        browser.waitForExpression("document.querySelectorAll('[data-source-heading]').length === 100 && !" + link(101),
                "The first outline window contains only the first 100 headings");
        browser.physicalClick("Array.from(document.querySelectorAll('.source-headings button'))"
                + ".find(button => button.textContent === 'Next headings')", "Open the remaining headings");
        browser.waitForExpression("document.activeElement === " + link(101)
                + " && document.querySelectorAll('[data-source-heading]').length === 5",
                "Paging moves keyboard focus to the first heading in the second window");
        require((blob(DENSE) + "#L105").equals(browser.evaluate(link(105) + ".href")),
                "The final heading remains reachable at its exact Git line");
    }

    void deny() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        browser.navigate(saved);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-source-headings], [data-line-text]')")),
                "Revoked READ must conceal the outline and the selected source line");
    }

    private void checkSelection() throws Exception { checkSelection(browser); }

    private void checkSelection(ReqWeb003CdpBrowser reader) throws Exception {
        reader.waitForExpression("location.href === " + JSON.writeValueAsString(saved)
                + " && document.activeElement?.dataset.sourceLine === '" + laterLine + "'"
                + " && document.activeElement.getAttribute('aria-current') === 'location'"
                + " && document.querySelector('[data-line-text=\"" + laterLine + "\"][data-selected]')?.textContent === "
                + JSON.writeValueAsString(laterText)
                + " && document.querySelectorAll('[data-source-line]').length <= 100",
                "The later source window selects and focuses the captured native Git line");
    }

    private long fileReads() {
        return browser.requests().stream().filter(request -> request.pathAndQuery().contains("/file?")
                || request.pathAndQuery().contains("/file-raw?")).count();
    }

    private String blob(String path) { return base + "/blob/" + captured + "/" + path; }

    private static String link(int line) { return "document.querySelector('[data-source-heading=\"" + line + "\"]')"; }

    private void publishMain() throws Exception {
        hostedGit("fetch", "--no-tags", "--no-auto-maintenance", seed.toUri().toString(),
                "refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private String hostedGit(String... args) throws Exception {
        var arguments = new ArrayList<>(List.of("--git-dir=" + hosted));
        arguments.addAll(List.of(args));
        return git(arguments.toArray(String[]::new));
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "core.autocrlf=false"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), seed);
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
