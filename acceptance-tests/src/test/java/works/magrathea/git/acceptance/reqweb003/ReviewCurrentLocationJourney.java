package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewCurrentLocationJourney {
    private static final String PATH = "changes/file-34.txt";
    private static final String ORIGINAL = "Recorded change 34";
    private static final String RENAMED = "A-renamed review.txt";
    private static final String COPY = "A-competing copy.txt";
    private static final String DISCUSSION = "Follow this original changed line.";
    private static final String CHECK = "document.querySelector('[data-check-current-review-location]')";
    private static final String COMPARISON = "document.querySelector('[data-current-review-comparison]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path checkout;
    private final Path hosted;
    private final Path database;
    private final String repository;
    private final String review;
    private final String actor;
    private final String target;
    private final String head;
    private final JsonMapper json = JsonMapper.builder().build();
    private String comment;
    private String unchangedRenameComment;
    private JsonNode openingAssessment;
    private String sourceRef;
    private String latest;

    ReviewCurrentLocationJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path checkout,
            Path hosted, Path database, String repository, String review, String actor, String target, String head) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.checkout = checkout;
        this.hosted = hosted;
        this.database = database;
        this.repository = repository;
        this.review = review;
        this.actor = actor;
        this.target = target;
        this.head = head;
    }

    void seed() throws Exception {
        recordDiscussion();
        openingAssessment = read(location() + "/current");
        unchangedRenameComment = recordDiscussion("z-renamed-0.txt");
        advance("New line above the comment\n" + ORIGINAL + "\n");
        openDiscussion();
    }

    void seedRename() throws Exception {
        recordDiscussion();
        Files.move(checkout.resolve(PATH), checkout.resolve(RENAMED));
        commitAndPublish(RENAMED);
        openDiscussion();
    }

    private void recordDiscussion() throws Exception {
        sourceRef = read(detail()).path("sourceRef").asText();
        comment = recordDiscussion(PATH);
    }

    private String recordDiscussion(String path) throws Exception {
        var submission = Map.of("body", DISCUSSION, "filePage", 2,
                "anchor", Map.of("target", target, "base", target, "head", head, "path", path, "side", "RIGHT", "line", 1));
        var request = HttpRequest.newBuilder(origin.resolve(detail() + "/conversation")).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json").header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(submission))).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        require(response.statusCode() == 200 || response.statusCode() == 201, "Could not record the discussion");
        String id = json.readTree(response.body()).path("id").asText();
        require(id.matches("[1-9][0-9]*"), "The stored discussion identity is missing");
        return id;
    }

    private void openDiscussion() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests/" + review + "/files/at/" + comment);
        browser.waitForText(DISCUSSION);
    }

    void verifyMapped() throws Exception {
        require(openingAssessment.path("status").asText().equals("MATCHED") && openingAssessment.path("filePage").asInt() == 1,
                "An unchanged commit pair still needs the current link to use the grouped comparison page");
        startCheck();
        verifyPosition(PATH, 2, 1);
    }

    void verifyRenameWithoutChangedLine() throws Exception {
        var unchanged = read(detail() + "/files/at/" + unchangedRenameComment + "/current");
        require(unchanged.path("status").asText().equals("OUTDATED") && !unchanged.has("position") && !unchanged.has("filePage"),
                "The current link identified an added line which is unchanged in the grouped Git diff");
    }

    void verifyRenamed() throws Exception {
        var result = read(location() + "/current");
        require(result.path("status").asText().equals("MATCHED") && result.path("pathMatch").asText().equals("RENAMED")
                && result.path("position").path("path").asText().equals(RENAMED),
                "The unchanged reviewed line could not be found at the verified renamed path");
        verifyPendingKeyboardCheck();
        verifyPosition(RENAMED, 1, 1);
    }

    void verifyCopies() throws Exception {
        Files.copy(checkout.resolve(RENAMED), checkout.resolve(COPY));
        commitAndPublish(COPY);
        checkUnmapped("AMBIGUOUS_PATH", "Git found more than one possible file correspondence.");
        Files.copy(checkout.resolve(RENAMED), checkout.resolve(PATH));
        commitAndPublish(PATH);
        var retained = read(location() + "/current");
        require(retained.path("status").asText().equals("MATCHED") && retained.path("pathMatch").asText().equals("SAME_PATH")
                && retained.path("position").path("path").asText().equals(PATH), "Copies displaced the retained original path");
        startCheck();
        verifyPosition(PATH, 1, 2);
    }

    private void startCheck() {
        browser.keyboardActivate(CHECK, "Check the current location");
    }

    private void verifyPendingKeyboardCheck() {
        browser.evaluate("""
                (() => {
                  const fetch = window.fetch.bind(window);
                  const pending = new Promise(resolve => { window.releaseReviewLocation = resolve; });
                  window.reviewLocationRequests = 0;
                  window.fetch = async (href, init) => {
                    if (new URL(href, location.href).pathname.endsWith('/current')) {
                      window.reviewLocationRequests++;
                      await pending;
                    }
                    return fetch(href, init);
                  };
                })()
                """);
        startCheck();
        browser.waitForExpression("window.reviewLocationRequests === 1", "The location check is waiting for the live request");
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement === " + CHECK)),
                "The current-location check lost keyboard focus while the Git response was pending");
        require(Boolean.TRUE.equals(browser.evaluate(CHECK + ".matches(':focus-visible[aria-disabled=true]')"
                + " && " + CHECK + ".nextElementSibling.matches('[role=status]')"
                + " && " + CHECK + ".nextElementSibling.textContent.includes('Checking the current comparison')")),
                "The focused check must indicate that it is waiting");
        browser.pressEnter();
        browser.pressSpace();
        require(Boolean.TRUE.equals(browser.evaluate("window.reviewLocationRequests === 1")),
                "Repeated keyboard activation sent another location request while the first was pending");
        browser.evaluate("window.releaseReviewLocation()");
    }

    private void verifyPosition(String path, int line, int page) throws Exception {
        browser.waitForText("Current comparison · Added line " + line);
        if (path.equals(RENAMED)) browser.waitForText("Renamed file · " + RENAMED);
        var result = read(location() + "/current");
        var position = result.path("position");
        require(result.path("status").asText().equals("MATCHED") && result.path("filePage").asInt() == page
                && position.path("head").asText().equals(latest) && position.path("target").asText().equals(target)
                && position.path("base").asText().equals(target) && position.path("path").asText().equals(path)
                && position.path("side").asText().equals("RIGHT") && position.path("line").asInt() == line,
                "The location did not identify the verified current changed line and commits");
        String compare = "/compare/" + target + "/" + latest + "/merge-base" + (page > 1 ? "/files/" + page : "");
        browser.waitForExpression(COMPARISON + "?.getAttribute('href')?.endsWith('"
                + compare + "')", "The comparison link identifies the verified Git pair and page");
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement === " + CHECK)),
                "The location result displaced the keyboard focus");
        browser.pressTab();
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement === " + COMPARISON)),
                "Tab after the location check did not reach the verified comparison link");
        browser.pressEnter();
        browser.waitForExpression("location.hash.endsWith('" + compare + "') && !!document.querySelector('.compare-section')",
                "The verified comparison is usable");
        browser.waitForExpression("document.querySelector('[data-comparison-files]')?.innerText.includes('" + path + "')",
                "The verified file is present on the selected page");
        browser.back();
        browser.waitForText(DISCUSSION);
        require(read(location()).path("selectedComment").path("anchor").path("line").asInt() == 1,
                "Checking the current line changed the recorded coordinate");
    }

    void verifyUnmapped() throws Exception {
        advance("New line\n" + ORIGINAL + "\n" + ORIGINAL + "\n");
        checkUnmapped("AMBIGUOUS", "More than one line matches the recorded text.");
        advance("The reviewed line was replaced.\n");
        checkUnmapped("OUTDATED", "This line no longer appears as the same change in the current comparison.");
        var missing = steps.get(detail() + "/files/at/30000/current");
        require(missing.statusCode() == 422 && !missing.body().contains(PATH), "Unknown comment disclosed a current location");
    }

    void deny() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database); var grant = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND pull_request_id=? AND principal_id=?
                """)) {
            grant.setString(1, repository);
            grant.setString(2, review);
            grant.setString(3, actor);
            require(grant.executeUpdate() == 1, "Could not withdraw the fixture grant");
        }
        var result = steps.get(location() + "/current");
        require(result.statusCode() == 403 && !result.body().contains(PATH) && !result.body().contains(latest),
                "A denied current assessment leaked the stored or live position");
        startCheck();
        browser.waitForText("Pull request unavailable");
    }

    private void checkUnmapped(String status, String message) throws Exception {
        startCheck();
        browser.waitForText(message);
        var result = read(location() + "/current");
        require(result.path("status").asText().equals(status) && !result.has("position") && !result.has("filePage"),
                "The unmapped result revealed a guessed location");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-current-review-comparison]')"
                + " && document.querySelector('[data-selected-comment]')?.innerText.includes('" + DISCUSSION + "')")),
                "The browser retained a guessed link or removed the original discussion");
    }

    private void advance(String content) throws Exception {
        Files.writeString(checkout.resolve(PATH), content);
        commitAndPublish(PATH);
    }

    private void commitAndPublish(String writtenPath) throws Exception {
        try (var work = Git.open(checkout.toFile())) {
            require(sourceRef.equals(work.getRepository().getFullBranch()), "The source fixture branch is not checked out");
            work.add().setUpdate(true).addFilepattern(".").call();
            work.add().addFilepattern(writtenPath).call();
            latest = work.commit().setMessage("Update the line-location fixture").setAuthor("Operator", "operator@example.test").call().name();
        }
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build(); var git = new Git(repo)) {
            repo.getConfig().setBoolean("gc", null, "autoDetach", false);
            git.fetch().setRemote(checkout.toUri().toString()).setRefSpecs(new RefSpec("+" + sourceRef + ":" + sourceRef)).call();
        }
    }

    private String detail() { return "/api/repositories/" + repository + "/pull-requests/" + review; }
    private String location() { return detail() + "/files/at/" + comment; }

    private JsonNode read(String path) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == 200, "Expected an authorized review resource, got HTTP " + response.statusCode());
        return json.readTree(response.body());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
