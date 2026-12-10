package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class RepositoryShareJourney {
    private static final String MENU = "document.querySelector('[data-repository-share]')";
    private static final String TRIGGER = MENU + "?.querySelector('summary')";
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final String shell;
    private String repositoryLink;
    private String snapshotLink;
    private String original;
    private String advanced;

    RepositoryShareJourney(ReqWeb003CdpBrowser browser, URI origin, String repository, Path hosted) {
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.shell = origin.resolve("/").toString() + "#/repositories/" + repository;
    }

    void copyUnborn() {
        var alternateEntry = origin.resolve("/index.html?source=clipboard-test");
        browser.navigate(alternateEntry + shell.substring(shell.indexOf('#')) + "/code");
        browser.waitForExpression("!!document.querySelector('[data-setup=new]')", "The actual unborn repository is ready");
        browser.allowClipboard(origin.toString());
        browser.waitForExpression("!!" + TRIGGER, "The authorized repository header offers its share control");
        openMenu();
        require(Boolean.TRUE.equals(browser.evaluate("!" + MENU + ".querySelector('[data-copy=snapshot-link]')")),
                "An unborn repository offered a snapshot");
        repositoryLink = copy("repository-link");
        require(repositoryLink.equals(shell + "/code"), "Repository link did not use the canonical shell and stable repository ID");
    }

    void copyCaptured() throws Exception {
        original = git("rev-parse", "HEAD^{commit}");
        require(original.matches("[0-9a-f]{40}"), "Native Git did not resolve the default to a full commit");
        browser.navigate(shell + "/code");
        browser.reload();
        observe(browser, original);
        openMenu();
        snapshotLink = copy("snapshot-link");
        require(snapshotLink.equals(shell + "/revision/" + original + "/code"),
                "The share control did not preserve the exact commit verified by Git");
        require(copy("repository-link").equals(repositoryLink), "The repository link unexpectedly pinned the branch");
    }

    void manualCopy() {
        browser.setViewport(390, 844, true);
        browser.waitForExpression("document.documentElement.scrollWidth <= innerWidth", "Share fits the mobile viewport");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                    Object.defineProperty(navigator.clipboard, 'writeText', {
                        configurable: true,
                        value: () => Promise.reject(new DOMException('Fixture denied clipboard', 'NotAllowedError'))
                    });
                    return true;
                })()
                """)), "Could not deny clipboard for the browser fixture");
        String snapshot = control("snapshot-link");
        browser.keyboardActivate(snapshot, "Try to copy the snapshot with clipboard access refused");
        browser.waitForExpression(snapshot + ".nextElementSibling.textContent.includes('Copy unavailable')",
                "The denied clipboard operation is explained beside its selection");
        require(snapshotLink.equals(browser.evaluate(MENU + ".querySelector('[data-share-input=snapshot-link]').value")),
                "No exact selectable snapshot URL remains after clipboard refusal");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The long manual snapshot URL overflowed the mobile viewport");
        browser.pressKey("Escape", "Escape", 27);
        browser.waitForExpression("!" + MENU + ".open && document.activeElement === " + TRIGGER,
                "Escape closes Share and returns focus to the trigger");
    }

    void moveDefault(String next) throws Exception {
        String ref = git("symbolic-ref", "HEAD");
        require(ref.startsWith("refs/heads/") && next.matches("[0-9a-f]{40}") && !original.equals(next),
                "The fixture needs a distinct second commit and a symbolic default");
        git("update-ref", ref, next, original);
        advanced = git("rev-parse", "HEAD^{commit}");
        require(advanced.equals(next), "Native Git did not move the default ref to the selected commit");
    }

    void reopen() throws Exception {
        try (var recipient = ReqWeb003CdpBrowser.launch()) {
            recipient.setViewport(390, 844, true);
            recipient.navigate(repositoryLink);
            observe(recipient, advanced);
            recipient.navigate(snapshotLink);
            observe(recipient, original);
            require(snapshotLink.equals(recipient.evaluate("location.href")), "The pinned browser location drifted");
        }
    }

    void deny() {
        for (String href : List.of(repositoryLink, snapshotLink)) {
            browser.navigate("about:blank");
            browser.navigate(href);
            browser.waitForText("Repository unavailable");
            require(Boolean.TRUE.equals(browser.evaluate("!" + MENU + " && !document.querySelector('[data-latest-commit]')")),
                    "The denied URL retained repository sharing or the previous commit");
        }
    }

    private void openMenu() {
        browser.keyboardActivate(TRIGGER, "Open repository Share by keyboard");
        browser.waitForExpression(MENU + "?.open", "The share options are expanded");
    }

    private String copy(String kind) {
        String button = control(kind);
        browser.keyboardActivate(button, "Copy " + kind);
        browser.waitForExpression(button + ".nextElementSibling.textContent === 'Copied'", "The clipboard confirmed " + kind);
        return String.valueOf(browser.evaluate("navigator.clipboard.readText()"));
    }

    private static String control(String name) {
        return MENU + ".querySelector('[data-copy=" + name + "]')";
    }

    private static void observe(ReqWeb003CdpBrowser browser, String commit) {
        browser.waitForExpression("!!document.querySelector('[data-latest-commit=\"" + commit + "\"]')",
                "Code shows the exact commit " + commit);
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        var git = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (!git.waitFor(10, TimeUnit.SECONDS)) {
            git.destroyForcibly();
            throw new AssertionError("The native Git command timed out");
        }
        var output = new String(git.getInputStream().readNBytes(2048), StandardCharsets.UTF_8).strip();
        require(git.exitValue() == 0, "Native Git failed: " + output);
        return output;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
