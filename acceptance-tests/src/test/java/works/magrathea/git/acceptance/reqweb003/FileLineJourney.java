package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;

final class FileLineJourney {
    private static final String FILE = "guide #L2?+.txt";
    private static final String TEXT = "start\r\n\r\n<strong>α & β</strong>\nlast";
    private final Path directory;
    private final Path hosted;
    private final URI origin;
    private final String repository;
    private final ReqWeb003CdpBrowser browser;
    private String commit;
    private String copied;

    FileLineJourney(Path directory, Path hosted, URI origin, String repository, ReqWeb003CdpBrowser browser) {
        this.directory = directory;
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
        this.browser = browser;
    }

    void publish() throws Exception {
        Path seed = Files.createDirectory(directory.resolve("source-lines"));
        try (var git = Git.init().setDirectory(seed.toFile()).setInitialBranch("main").call()) {
            Files.writeString(seed.resolve(FILE), TEXT);
            StringBuilder source = new StringBuilder();
            for (int n = 1; n <= 210; n++) source.append("Original source line number ").append(n).append('\n');
            Files.writeString(seed.resolve("long.txt"), source);
            Files.write(seed.resolve("empty.txt"), new byte[0]);
            Files.write(seed.resolve("binary.bin"), new byte[]{65, 0, 66});
            Files.write(seed.resolve("invalid.txt"), new byte[]{(byte) 255});
            Files.write(seed.resolve("huge.txt"), new byte[1024 * 1024 + 1]);
            git.add().addFilepattern(".").call();
            commit = git.commit().setAuthor("Operator", "operator@example.test").setMessage("Source at original commit").call().name();
            Files.writeString(seed.resolve(FILE), "Replacement line\n");
            Files.writeString(seed.resolve("long.txt"), "Replacement line\n");
            git.add().addFilepattern(".").call();
            git.commit().setAuthor("Operator", "operator@example.test").setMessage("Move main").call();
        }
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var target = new Git(repo)) {
            target.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
    }

    private String file(String name) {
        return origin + "/#/repositories/" + repository + "/blob/" + commit + "/" +
                URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");
    }

    void checkGutter() {
        browser.navigate(file(FILE));
        browser.waitForText("<strong>α & β</strong>");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-source-line]').length === 4")),
                "The exact text file did not expose its four line links");
        require(FILE.equals(browser.evaluate("document.querySelector('.file-blob-heading').textContent")), "Reserved path characters changed");
        require(Boolean.TRUE.equals(browser.evaluate("""
                document.querySelector('[data-source-line="2"]').getAttribute('aria-label') === 'Line 2'
                && document.querySelector('[data-line-text="2"]').textContent.trim() === ''
                && !document.querySelector('.file-blob strong')
                """)), "Blank line, source escaping or accessible gutter changed");
    }

    void selectAndCopy() {
        long readsBeforeSelection = fileReads();
        browser.allowClipboard(origin.toString());
        browser.evaluate("document.querySelector('[data-source-line=\"1\"]').focus()");
        browser.pressKey("ArrowDown", "ArrowDown", 40);
        browser.pressEnter();
        selected(browser, "#L2", "2");
        browser.physicalClick("document.querySelector('[data-source-line=\"4\"]')", "Extend selection with Shift-click", 8);
        selected(browser, "#L2-L4", "2,3,4");
        browser.physicalClick("document.querySelector('[data-copy=\"line-link\"]')", "Copy line permalink");
        browser.waitForText("Copied");
        require(fileReads() == readsBeforeSelection, "Selecting displayed lines reread the Git file");
        copied = String.valueOf(browser.evaluate("navigator.clipboard.readText()"));
        require(copied.equals(file(FILE) + "#L2-L4"), "Copied line link changed the revision, path or range");
        browser.evaluate("history.back()");
        selected(browser, "#L2", "2");
        browser.evaluate("history.forward()");
        selected(browser, "#L2-L4", "2,3,4");
        browser.reload();
        selected(browser, "#L2-L4", "2,3,4");
    }

    private long fileReads() {
        return browser.requests().stream().filter(r -> r.pathAndQuery().contains("/file?")
                || r.pathAndQuery().contains("/file-raw?")).count();
    }

    private static void range(ReqWeb003CdpBrowser b, int start, int end) {
        b.evaluate("document.querySelector('[name=lineStart]').value='" + start + "';document.querySelector('[name=lineEnd]').value='" + end + "'");
        b.physicalClick("document.querySelector('[data-apply-lines]')", "Select source lines");
    }

    private static void selected(ReqWeb003CdpBrowser b, String suffix, String lines) {
        b.waitForExpression("location.hash.endsWith('" + suffix + "') && [...document.querySelectorAll('[data-line-text][data-selected]')].map(el=>el.dataset.lineText).join(',')==='" + lines + "'", "Restored selected source lines " + lines);
    }

    void mobile() throws Exception {
        try (var b = ReqWeb003CdpBrowser.launch()) {
            b.setViewport(390, 844, true);
            b.navigate(copied);
            selected(b, "#L2-L4", "2,3,4");
            b.waitForExpression("document.activeElement?.dataset.sourceLine==='2'", "Keyboard focus on linked line");
            require(Boolean.TRUE.equals(b.evaluate("document.documentElement.scrollWidth<=innerWidth")), "Line range overflowed mobile viewport");
            b.navigate(file("long.txt"));
            b.waitForText("File exceeds preview limit");
            b.physicalClick("document.querySelector('[data-open-lines]')", "Read larger text");
            selected(b, "#L1", "1");
            b.physicalClick("document.querySelector('[data-select-lines]')", "Select distant lines");
            range(b, 95, 185);
            b.waitForExpression("location.hash.endsWith('#L95-L185') && document.querySelector('[data-line-text=\"95\"][data-selected]')?.textContent.trim()==='Original source line number 95'", "Original line at selected start");
            b.physicalClick("document.querySelector('[data-next-lines]')", "Read the next lines in the selection");
            b.waitForExpression("!!document.querySelector('[data-line-text=\"185\"][data-selected]') && !document.querySelector('[data-line-text=\"186\"][data-selected]') && document.querySelectorAll('[data-source-line]').length<=100 && location.hash.endsWith('#L95-L185')", "Second source window retains the range");
        }
    }

    void invalidSelections() {
        for (var example : List.of(new String[]{FILE + "|#L99","Line selection outside this file"},
                new String[]{"binary.bin|#L1","Line links require UTF-8 text"}, new String[]{"invalid.txt|#L1","Line links require UTF-8 text"},
                new String[]{"empty.txt|#L1","This file is empty"}, new String[]{"huge.txt|#L1","Source lines exceed the 1 MiB limit"})) {
            String[] location = example[0].split("\\|");
            browser.navigate(file(location[0]) + location[1]);
            browser.waitForText(example[1]);
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-copy=\"line-link\"], [data-line-text][data-selected]')")), "Unavailable selection offered a permalink");
        }
        browser.navigate(file(FILE) + "#L02-L3");
        browser.waitForText("The requested browser location is invalid");
    }

    void checkDenied() {
        browser.navigate(copied);
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-source-line], [data-copy=\"line-link\"]') && !document.body.innerText.includes('α & β')")),
                "Revoked source remained visible");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
