package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryTagDeletionJourney {
    private static final String REL = "urn:magrathea-git:rel:delete-tag";
    private static final String ANNOTATED = "refs/tags/selected-annotated";
    private static final String LIGHTWEIGHT = "refs/tags/selected-lightweight";
    private static final String BLOB = "refs/tags/blob-only";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private final String annotation;
    private final String selected;
    private final String defaultCommit;
    private final String blob;
    private final HttpClient client = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    RepositoryTagDeletionJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository,
            Path hosted, String annotation, String selected, String defaultCommit, String blob) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        this.annotation = annotation;
        this.selected = selected;
        this.defaultCommit = defaultCommit;
        this.blob = blob;
    }

    void cancel() throws Exception {
        require(git("rev-parse", ANNOTATED).equals(annotation) && git("rev-parse", ANNOTATED + "^{}").equals(selected),
                "Native Git must show distinct direct and peeled objects");
        require(advertisement().equals(origin.resolve(inventory()) + "{?ref,expectedObjectId}"),
                "Writable Tags must advertise a conditional deletion scoped to the repository");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/tags");
        open(ANNOTATED, annotation);
        browser.waitForExpression("document.activeElement?.hasAttribute('data-cancel-delete-tag')", "Focus defaults to Cancel");
        browser.keyboardActivate(row(ANNOTATED) + ".querySelector('[data-cancel-delete-tag]')", "Cancel deleting the tag");
        browser.waitForExpression("document.activeElement?.hasAttribute('data-delete-tag')", "Cancel restores the Delete tag control");
        require(git("rev-parse", ANNOTATED).equals(annotation), "Cancelling changed the native ref");
    }

    void rejectPeeled() throws Exception {
        require(delete(ANNOTATED, selected, origin.toString()) == 409 && git("rev-parse", ANNOTATED).equals(annotation),
                "A peeled target must never satisfy the direct-object precondition");
    }

    void deleteAnnotated() throws Exception {
        open(ANNOTATED, annotation);
        confirm(ANNOTATED, "Tag deleted.");
        browser.waitForExpression("!" + row(ANNOTATED), "The refreshed page omits the deleted tag");
        require(nativeRef(ANNOTATED).isEmpty()
                && delete(ANNOTATED, annotation, origin.toString()) == 409, "The absent ref was misreported as a second deletion");
    }

    void verifyRestart() throws Exception {
        require(nativeRef(ANNOTATED).isEmpty() && git("cat-file", "-t", annotation).equals("tag")
                && git("cat-file", "-t", selected).equals("commit")
                && git("rev-parse", LIGHTWEIGHT).equals(selected) && git("rev-parse", "HEAD").equals(defaultCommit),
                "Deleting a tag changed an object, sibling ref, or default branch");
        browser.reload();
        browser.waitForExpression("!!" + row(LIGHTWEIGHT) + " && !" + row(ANNOTATED), "The deleted tag stays absent after restart");
    }

    void preserveMovedTag() throws Exception {
        open(LIGHTWEIGHT, selected);
        git("update-ref", LIGHTWEIGHT, defaultCommit, selected);
        confirm(LIGHTWEIGHT, "The tag changed or is already absent.");
        browser.waitForExpression(row(LIGHTWEIGHT) + "?.innerText.includes('" + defaultCommit + "')",
                "A stale confirmation refreshes the exact current object");
        require(git("rev-parse", LIGHTWEIGHT).equals(defaultCommit), "A stale confirmation deleted the moved tag");
    }

    void deleteBlobTag() throws Exception {
        open(BLOB, blob);
        confirm(BLOB, "Tag deleted.");
        browser.waitForExpression("!" + row(BLOB), "The refreshed inventory omits the blob tag");
        require(nativeRef(BLOB).isEmpty() && git("cat-file", "-t", blob).equals("blob"), "Deletion lost the tagged blob");
    }

    void rejectWrongRequests() throws Exception {
        require(delete("refs/heads/main", defaultCommit, origin.toString()) == 400, "A tag command accepted a branch ref");
        require(delete(LIGHTWEIGHT, defaultCommit, "https://elsewhere.example.test") == 403, "A foreign origin deleted a tag");
        require(git("rev-parse", LIGHTWEIGHT).equals(defaultCommit) && git("rev-parse", "HEAD").equals(defaultCommit),
                "An invalid command changed Git");
    }

    void denyPush() throws Exception {
        require(delete(LIGHTWEIGHT, defaultCommit, origin.toString()) == 403 && advertisement().isEmpty(),
                "A retained command or affordance ignored current direct PUSH");
        browser.reload();
        browser.waitForExpression("!!" + row(LIGHTWEIGHT) + " && !document.querySelector('[data-delete-tag]')",
                "Tags stays readable after losing deletion access");
    }

    void denyRead() throws Exception {
        require(delete(LIGHTWEIGHT, defaultCommit, origin.toString()) == 404
                && git("rev-parse", LIGHTWEIGHT).equals(defaultCommit), "Revoked READ disclosed or deleted a ref");
    }

    private void open(String ref, String expected) {
        var action = row(ref) + "?.querySelector('[data-delete-tag]')";
        browser.waitForExpression("!!" + action, "The writable inventory contains " + ref);
        browser.keyboardActivate(action, "Ask before deleting " + ref);
        browser.waitForExpression(row(ref) + ".querySelector('[data-tag-delete-confirmation]')?.innerText.includes('" + expected + "')",
                "Confirmation shows the exact direct Git object");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Tag confirmation overflows the mobile viewport");
    }

    private void confirm(String ref, String message) {
        browser.keyboardActivate(row(ref) + ".querySelector('[data-confirm-delete-tag]')", "Confirm deletion of " + ref);
        browser.waitForExpression("document.activeElement?.hasAttribute('data-tag-deletion-status')"
                + " && document.activeElement.textContent === '" + message + "'", "Focus identifies the exact deletion outcome");
    }

    private int delete(String ref, String expected, String requestOrigin) throws Exception {
        var uri = origin.resolve(inventory() + "?ref=" + URLEncoder.encode(ref, StandardCharsets.UTF_8) + "&expectedObjectId=" + expected);
        var request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
                .header("Origin", requestOrigin).DELETE().build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String advertisement() throws Exception {
        var response = steps.get(inventory() + "?tagLimit=64");
        require(response.statusCode() == 200, "Tag inventory unavailable");
        return JSON.readTree(response.body()).path("_links").path(REL).path("href").asText();
    }

    private String inventory() { return "/api/repositories/" + repository + "/tags"; }

    private String nativeRef(String ref) throws Exception { return git("for-each-ref", "--format=%(objectname)", ref); }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private static String row(String ref) { return "document.querySelector('[data-tag-row=\"" + ref + "\"]')"; }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
