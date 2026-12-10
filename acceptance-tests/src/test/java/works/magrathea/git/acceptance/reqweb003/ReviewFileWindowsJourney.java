package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewFileWindowsJourney {
    private static final String LATER_PATH = "changes/file-34.txt";
    private static final String COMMENT = "Keep the recorded change in the later file.";
    private static final String SECOND_URL = "/files/2";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final Path database;
    private final String repository;
    private final String review;
    private final String actor;
    private final String target;
    private final String head;
    private final JsonMapper json = JsonMapper.builder().build();
    private String files;
    private String next;
    private String cursor;

    ReviewFileWindowsJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path hosted, Path database, String repository, String review, String actor, String target, String head) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.database = database;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
        this.target = target;
        this.head = head;
    }

    void checkPages() throws Exception {
        files = read(detail()).path("_links").path("urn:magrathea-git:rel:review-files").path("href").asText();
        require(!files.isBlank(), "The review does not advertise its recorded comparison");
        var first = read(files);
        next = first.path("_links").path("next-files").path("href").asText();
        require(next.equals(files + "?filePage=2"), "A review with more than 32 changed paths lacks its next file page");
        require(first.path("filePage").asInt() == 1 && paths(first).size() == 32 && paths(first).getFirst().equals("README.md")
                && paths(first).getLast().equals("changes/file-30.txt"), "The ordinary first review window changed");
        var second = read(next);
        require(second.path("filePage").asInt() == 2 && second.path("target").asText().equals(target)
                && second.path("head").asText().equals(head) && second.path("base").asText().equals(target)
                && paths(second).equals(List.of("changes/file-31.txt", "changes/file-32.txt", "changes/file-33.txt", LATER_PATH))
                && second.path("_links").path("previous-files").path("href").asText().equals(files)
                && !second.path("_links").has("next-files"), "The second window lost paths or the exact comparison");
        for (String invalid : List.of("0", "02", "129", "2&filePage=3")) {
            require(steps.get(files + "?filePage=" + invalid).statusCode() == 400, "Accepted an invalid file page");
        }
        var absent = steps.get(files + "?filePage=3");
        require(absent.statusCode() == 422 && absent.body().contains("urn:magrathea-git:problem:review-file-window-unavailable"),
                "A nonexistent file window did not explain its position");
    }

    void commentOnLaterFile() throws Exception {
        browser.setViewport(390, 844, true);
        browser.keyboardActivate("document.querySelector('[data-review-files] > summary')", "Open changed files");
        browser.waitForExpression("!!document.querySelector('[data-review-next-files]')", "The first file window advertises its continuation");
        browser.waitForText("Only part of the recorded diff is displayed.");
        browser.keyboardActivate("document.querySelector('[data-review-next-files]')", "Open later changed files");
        waitForLaterWindow();
        var post = HttpRequest.newBuilder(origin.resolve(detail() + "/conversation")).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json").header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("body", "Wrong file window",
                        "anchor", Map.of("target", target, "base", target, "head", head,
                                "path", LATER_PATH, "side", "RIGHT", "line", 1))))).build();
        require(HttpClient.newHttpClient().send(post, HttpResponse.BodyHandlers.ofString()).statusCode() == 422,
                "An anchor outside the submitted file window was accepted");
        String later = "Array.from(document.querySelectorAll('[data-review-file-path]')).find(f=>f.dataset.reviewFilePath==='"
                + LATER_PATH + "')";
        browser.keyboardActivate(later + ".querySelector('[data-side=RIGHT] button')", "Comment on the changed line of the later file");
        browser.evaluate("""
                (() => {
                  const field = document.querySelector('[data-inline-editor] textarea');
                  field.value = 'Keep the recorded change in the later file.';
                  field.dispatchEvent(new Event('input',{bubbles:true}));
                })()
                """);
        browser.keyboardActivate("document.querySelector('[data-inline-editor] button[type=submit]')", "Post the later-file comment");
        browser.waitForText(COMMENT);
        var comments = read(next).path("comments");
        require(comments.size() == 1 && comments.get(0).path("anchor").path("path").asText().equals(LATER_PATH),
                "The later comment lost its stored path or appeared more than once");
        cursor = comments.get(0).path("id").asText();
        require(read(files).path("comments").isEmpty() && steps.get(files + "?after=" + cursor).statusCode() == 404
                && read(next + "&after=" + cursor).path("comments").isEmpty(), "An inline cursor crossed file windows");
    }

    void verifyAfterMovement() throws Exception {
        browser.reload();
        waitForLaterWindow();
        browser.waitForText(COMMENT);
        require(read(next).path("head").asText().equals(head) && read(next).path("target").asText().equals(target),
                "Live refs replaced the recorded comparison");
        browser.back();
        browser.waitForExpression("!location.hash.endsWith('" + SECOND_URL + "')", "Back restores the first review location");
        browser.forward();
        waitForLaterWindow();
        browser.waitForText(COMMENT);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "File navigation overflows mobile");
    }

    void retry() throws Exception {
        var moved = hosted.resolveSibling(hosted.getFileName() + ".offline");
        Files.move(hosted, moved);
        try {
            browser.reload();
            browser.waitForExpression("!!document.querySelector('[data-review-files-retry] button')"
                    + " && !document.querySelector('[data-review-file-path]')", "An unavailable later page offers exact retry");
        } finally {
            Files.move(moved, hosted);
        }
        browser.keyboardActivate("document.querySelector('[data-review-files-retry] button')", "Retry the same files");
        waitForLaterWindow();
        browser.waitForText(COMMENT);
    }

    void deny() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database); var grant = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            grant.setString(1, repository);
            grant.setString(2, review);
            grant.setString(3, actor);
            require(grant.executeUpdate() == 1, "The fixture cannot withdraw review access");
        }
        var denied = steps.get(next);
        require(denied.statusCode() == 403 && !denied.body().contains(LATER_PATH) && !denied.body().contains(COMMENT),
                "Denial disclosed the paged comparison");
        browser.reload();
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-files], [data-inline-editor]')")),
                "Revocation left the changed-files panel or editor visible");
    }

    private static final String SPLIT_PATH = "[data-review-split-path=README\\.md]";
    private static final String LEFT_COMMENT = "Review the removed README line in Split.";
    private static final String RIGHT_COMMENT = "Review the added README line in Split.";
    private static final String SPLIT_LAYOUT = "document.querySelector('[data-review-diff-layout=split]')";

    void annotateSplit(List<String> before, List<String> after) throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests/" + review + "/files/1");
        browser.waitForExpression("!!document.querySelector('[data-review-file-path]')", "Read the ordinary recorded diff");
        require(Boolean.TRUE.equals(browser.evaluate("!!" + SPLIT_LAYOUT)), "A recorded file window must offer Split");
        browser.keyboardActivate(SPLIT_LAYOUT, "Switch the recorded diff to Split");
        waitForSplit(1);
        var recorded = read(files).path("files").get(0);
        require(recorded.path("path").asText().equals("README.md"), "README must begin the fixture window");
        for (String side : List.of("LEFT", "RIGHT")) {
            String kind = side.equals("LEFT") ? "REMOVE" : "ADD";
            var expected = recorded.path("lines").valueStream().filter(line -> line.path("kind").asText().equals(kind)).findFirst().orElseThrow();
            int line = expected.path(side.equals("LEFT") ? "oldLine" : "newLine").asInt();
            var nativeFile = side.equals("LEFT") ? before : after;
            require(line > 0 && line <= nativeFile.size() && nativeFile.get(line - 1).equals(expected.path("text").asText()),
                    "Recorded coordinates differ from native Git file content");
            String cell = "document.querySelector(" + json.writeValueAsString(SPLIT_PATH) + ")"
                    + ".querySelector('[data-review-split-side=" + side + "] [data-side=" + side + "][data-line=\"" + line + "\"]')";
            require(Boolean.TRUE.equals(browser.evaluate(cell + ".querySelector('code').textContent.endsWith("
                            + json.writeValueAsString(expected.path("text").asText()) + ")")),
                    "Split changed text or line number from the recorded Git side");
            browser.keyboardActivate(cell + ".querySelector('button')", "Comment on the " + side + " side of the recorded diff");
            var body = side.equals("LEFT") ? LEFT_COMMENT : RIGHT_COMMENT;
            browser.evaluate("(() => { const field=document.querySelector('[data-inline-editor] textarea'); field.value="
                    + json.writeValueAsString(body) + "; field.dispatchEvent(new Event('input',{bubbles:true})); })()");
            browser.keyboardActivate("document.querySelector('[data-inline-editor] [type=submit]')", "Post the recorded side comment");
            browser.waitForExpression(cell + "?.textContent.includes(" + json.writeValueAsString(body) + ")", "The comment stays in its recorded side");
            var anchor = read(files).path("comments").valueStream().filter(note -> note.path("body").asText().equals(body))
                    .findFirst().orElseThrow().path("anchor");
            require(anchor.path("target").asText().equals(target) && anchor.path("base").asText().equals(target)
                            && anchor.path("head").asText().equals(head) && anchor.path("path").asText().equals("README.md")
                            && anchor.path("side").asText().equals(side) && anchor.path("line").asInt() == line,
                    "Split changed the admitted comment anchor");
        }
    }

    void checkSplitAnchors() throws Exception {
        browser.reload();
        waitForSplit(1);
        browser.waitForText(LEFT_COMMENT);
        browser.waitForText(RIGHT_COMMENT);
        browser.keyboardActivate("document.querySelector('[data-review-diff-layout=unified]')", "Return to Unified");
        browser.waitForExpression("location.hash.endsWith('/files/1') && !document.querySelector('[data-review-split-path]')"
                + " && document.querySelectorAll('[data-inline-comment]').length === 2", "Unified restores both recorded discussions");
        browser.back();
        waitForSplit(1);
        browser.waitForText(LEFT_COMMENT);
        browser.waitForText(RIGHT_COMMENT);
        String commentId = read(files).path("comments").valueStream()
                .filter(note -> note.path("body").asText().equals(LEFT_COMMENT))
                .findFirst().orElseThrow().path("id").asText();
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests/" + review + "/files/at/" + commentId + "/split");
        browser.waitForExpression("document.querySelector('[data-review-split-side=LEFT] [data-selected-comment]')?.textContent.includes("
                + json.writeValueAsString(LEFT_COMMENT) + ")", "A direct Split comment address focuses the originally removed line");
        browser.keyboardActivate("Array.from(document.querySelectorAll('[data-review-files] a')).find(link=>link.textContent==='Show file page')",
                "Open the file page from the focused Split comment");
        waitForSplit(1);
    }

    void recoverSplitPage() throws Exception {
        browser.keyboardActivate("document.querySelector('[data-review-next-files]')", "Page the split comparison by keyboard");
        waitForSplit(2);
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-inline-comment]')"
                        + " && document.documentElement.scrollWidth <= innerWidth")), "Split overflowed or carried comments into a different file window");
        var moved = hosted.resolveSibling(hosted.getFileName() + ".offline");
        Files.move(hosted, moved);
        try {
            browser.reload();
            browser.waitForExpression("location.hash.endsWith('/files/2/split') && !!document.querySelector('[data-review-files-retry] button')",
                    "Split page offers an exact retry during Git outage");
        } finally {
            Files.move(moved, hosted);
        }
        browser.keyboardActivate("document.querySelector('[data-review-files-retry] button')", "Retry the same split page");
        waitForSplit(2);
        browser.keyboardActivate("document.querySelector('[data-review-previous-files]')", "Return to the first split file window");
        waitForSplit(1);
        browser.waitForText(RIGHT_COMMENT);
    }

    private void waitForSplit(int page) {
        browser.waitForExpression("location.hash.endsWith('/files/" + page + "/split')"
                + " && !!document.querySelector('[data-review-split-path]')"
                + " && document.querySelector('[data-review-diff-layout=split]')?.getAttribute('aria-current') === 'page'",
                "Restore the selected split window");
    }

    private void waitForLaterWindow() {
        browser.waitForExpression("location.hash.endsWith('" + SECOND_URL + "')"
                + " && document.querySelector('[data-review-files]')?.open"
                + " && document.querySelectorAll('[data-review-file-path]').length === 4",
                "The exact later window is open at its canonical address");
    }

    private String detail() { return "/api/repositories/" + repository + "/pull-requests/" + review; }

    private JsonNode read(String uri) throws Exception {
        var response = steps.get(uri);
        require(response.statusCode() == 200, "Expected a readable review resource, got HTTP " + response.statusCode());
        return json.readTree(response.body());
    }

    private static List<String> paths(JsonNode body) {
        return body.path("files").values().stream().map(file -> file.path("path").asText()).toList();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
