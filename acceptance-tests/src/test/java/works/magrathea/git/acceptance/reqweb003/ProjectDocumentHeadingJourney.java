package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class ProjectDocumentHeadingJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String PREVIEW = "document.querySelector('.repository-readme-content')";
    private static final String ORIGINAL = """
            # Release notes

            ## Setup
            Install the local release.

            Setup
            -----

            ```text
            # Heading inside a sample
            ```

            <div>
            # Heading inside literal HTML
            </div>

            ### Déploiement
            """;
    private static final String NEW_DOCUMENT = "# Latest release\n\nThe default branch has advanced.\n";
    private static final String OVERSIZED = "# Original documentation\n\n"
            + "<strong>Literal Git text</strong> with café.\n".repeat(200);
    private static final String RAW_ACTION = "document.querySelector('.repository-about [data-open-project-document-raw]')";
    private static final String RAW_TEXT = "document.querySelector('.raw-file pre')";
    private static final String SKIP_FILES = "document.querySelector('[data-skip-files-to-about]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path hosted;
    private final Path seed;
    private final String base;
    private String captured;
    private String saved;

    ProjectDocumentHeadingJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repositoryId, Path hosted, Path seed) {
        this.steps = steps;
        this.browser = browser;
        this.hosted = hosted;
        this.seed = seed;
        this.base = origin + "/#/repositories/" + repositoryId;
    }

    void publish() throws Exception {
        Files.createDirectories(seed);
        git("init", "-q", "--initial-branch=main");
        record(ORIGINAL, "Document the local release");
        captured = git("rev-parse", "HEAD").strip();
        publishMain();
        browser.setViewport(390, 844, true);
        browser.reload();
        checkDocument(captured);
    }

    void checkHeadingLinks() throws Exception {
        checkDocument(captured);
        Object lines = browser.evaluate("""
                JSON.stringify(Array.from(document.querySelectorAll('.repository-readme-content a[data-project-heading]'),
                  link => Number(link.dataset.projectHeading)))
                """);
        require("[1,3,6,17]".equals(lines), "Code must expose only the CommonMark headings at their exact Git source lines");
        require(address(3).equals(browser.evaluate(link(3) + ".href"))
                && address(6).equals(browser.evaluate(link(6) + ".href")),
                "Duplicate titles must link to their distinct source occurrences at the captured commit");
        require(Boolean.TRUE.equals(browser.evaluate(link(6) + "?.getAttribute('aria-label').includes('Setup')"
                + " && " + link(3) + ".getAttribute('aria-label') !== " + link(6) + ".getAttribute('aria-label')"
                + " && " + link(6) + "?.closest('[role=heading]')?.getAttribute('aria-level') === '2'"
                + " && !document.querySelector('.repository-readme-content div')")), "The heading is accessible and literal HTML stays text");
        saved = (String) browser.evaluate(link(6) + ".href");
    }

    void advanceAndOpenHeading() throws Exception {
        record(NEW_DOCUMENT, "Advance the release document");
        publishMain();
        require(!hostedGit("rev-parse", "HEAD").strip().equals(captured), "Native Git must advance the default branch");
        browser.keyboardActivate(link(6), "Open the second Setup heading");
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(saved), "The keyboard link opens the exact heading address");
    }

    void restoreHeading() throws Exception {
        checkFocusedHeading();
        browser.reload();
        checkFocusedHeading();
        browser.navigate(base + "/code");
        String latest = hostedGit("rev-parse", "HEAD").strip();
        checkDocument(latest);
        browser.navigate(saved);
        checkFocusedHeading();
    }

    void checkUnavailableHeading() throws Exception {
        browser.navigate(address(10));
        checkDocument(captured);
        browser.waitForExpression("!!document.querySelector('[data-project-heading-unavailable]')"
                + " && !document.querySelector('[data-project-heading][aria-current]')", "The fenced example is not an addressable heading");
    }

    void denyHeading() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        browser.navigate(saved);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-readme-content, [data-project-heading]')")),
                "A saved heading address must not disclose document headings after READ revocation");
    }

    void publishOversizedReadme() throws Exception {
        Files.createDirectories(seed);
        git("init", "-q", "--initial-branch=main");
        for (int index = 0; index < 52; index++) {
            Files.writeString(seed.resolve("file-%02d.txt".formatted(index)), "Tracked fixture entry\n");
        }
        git("add", "--all");
        record(OVERSIZED, "Publish the original oversized README");
        captured = git("rev-parse", "HEAD").strip();
        publishMain();
        browser.setViewport(1280, 900, false);
        browser.navigate(base + "/revision/" + captured + "/code");
    }

    void skipFilesToAbout() {
        browser.waitForText("The project document exceeds the preview size limit.");
        browser.waitForExpression("document.querySelectorAll('[data-root-entry]').length === 53", "the dense repository file list");
        require(Boolean.TRUE.equals(browser.evaluate("!!" + SKIP_FILES + " && !!(" + SKIP_FILES
                + ".compareDocumentPosition(document.querySelector('[data-root-entry]')) & Node.DOCUMENT_POSITION_FOLLOWING)")),
                "Code must expose a keyboard shortcut to About before the file list");

        for (int tab = 0; tab < 24 && !Boolean.TRUE.equals(browser.evaluate("document.activeElement === " + SKIP_FILES)); tab++) {
            browser.pressTab();
        }
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement === " + SKIP_FILES)),
                "Sequential keyboard navigation must reach the About shortcut without crossing the file list");
        browser.waitForExpression(SKIP_FILES + ".getBoundingClientRect().top >= 0 && "
                + SKIP_FILES + ".getBoundingClientRect().bottom <= innerHeight", "the focused About shortcut is visible");
        String pinned = base + "/revision/" + captured + "/code";
        browser.keyboardActivate(SKIP_FILES, "Skip the file list and focus About");
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement === document.querySelector('.repository-about') && location.href === "
                + JSON.writeValueAsString(pinned))), "The keyboard shortcut must focus About on the same captured revision");
    }

    void checkRawAction() {
        browser.waitForText("The project document exceeds the preview size limit.");
        saved = base + "/raw/" + captured + "/README.md";
        require(saved.equals(browser.evaluate(RAW_ACTION + "?.href")),
                "The preview-limit notice must link directly to Raw at the captured repository, commit and path");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-readme-content')")),
                "Code must keep the file preview bounded");
        require(browser.requests().stream().noneMatch(request -> request.pathAndQuery().contains("/file-raw?")),
                "Code must fetch Raw only when the reader opens it");
    }

    void advanceAndOpenRaw() throws Exception {
        record(NEW_DOCUMENT, "Advance the default past the oversized README");
        publishMain();
        require(!hostedGit("rev-parse", "HEAD").strip().equals(captured), "The default branch must advance");
        browser.keyboardActivate(RAW_ACTION, "Open the captured README as Raw text");
    }

    void checkRawAndReload() throws Exception {
        String nativeText = hostedGit("cat-file", "-p", captured + ":README.md");
        checkRaw(nativeText);
        browser.reload();
        checkRaw(nativeText);
    }

    void denySavedRaw() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + RAW_TEXT + " && !" + RAW_ACTION)),
                "A saved Raw address must conceal the captured document after READ revocation");
    }

    private void checkRaw(String nativeText) {
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(saved)
                + " && " + RAW_TEXT + "?.textContent === " + JSON.writeValueAsString(nativeText)
                + " && !document.querySelector('.raw-file pre strong')",
                "The exact Raw address renders the entire native Git README as inert text");
    }

    private void checkFocusedHeading() throws Exception {
        checkDocument(captured);
        browser.waitForExpression("location.href === " + JSON.writeValueAsString(saved)
                + " && document.activeElement === " + link(6) + " && " + link(6) + ".getAttribute('aria-current') === 'location'"
                + " && " + link(6) + ".getBoundingClientRect().top >= 0"
                + " && " + link(6) + ".getBoundingClientRect().bottom <= innerHeight",
                "The deep link focuses and scrolls to the second exact Setup heading");
    }

    private void checkDocument(String commit) throws Exception {
        String nativeText = hostedGit("cat-file", "-p", commit + ":README.md");
        browser.waitForExpression(PREVIEW + "?.textContent === " + JSON.writeValueAsString(nativeText),
                "The visible document matches the captured native Git blob");
    }

    private String address(int line) {
        return base + "/revision/" + captured + "/code/heading/" + line;
    }

    private static String link(int line) {
        return "document.querySelector('[data-project-heading=\"" + line + "\"]')";
    }

    private void record(String document, String message) throws Exception {
        Files.writeString(seed.resolve("README.md"), document);
        git("add", "README.md");
        git("commit", "--no-gpg-sign", "-qm", message);
    }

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
