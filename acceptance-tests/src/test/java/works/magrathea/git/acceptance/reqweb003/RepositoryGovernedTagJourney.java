package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;

final class RepositoryGovernedTagJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String FORM = "document.querySelector('[data-create-lightweight-tag]')";
    private static final String RELEASE = "refs/tags/web-release";
    private static final String LIGHT = "refs/tags/web-light";
    private static final String SELECTED = "refs/tags/selected-lightweight";
    private static final String PROTECTED = "refs/tags/selected-annotated";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final BranchProtectionJourney fixture;
    private final String selected;
    private final String principal;
    private final URI origin;
    private final Path data;
    private final String tags;
    private final String governed;
    private final String vanilla;
    private String direct;
    private String defaultHead;

    RepositoryGovernedTagJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path data, BranchProtectionJourney fixture, String selected, String principal, String vanillaRepository) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.data = data;
        this.fixture = fixture;
        this.selected = selected;
        this.principal = principal;
        tags = "/api/repositories/" + fixture.repositoryId() + "/tags";
        governed = tags + "/governed";
        vanilla = "/api/repositories/" + vanillaRepository + "/tags";
    }

    void offer() throws Exception {
        var page = tags();
        require(link(page, "governed-create-lightweight-tag").equals(origin + governed)
                && link(page, "governed-create-annotated-tag").equals(origin + governed)
                && link(page, "governed-delete-tag").equals(origin + governed + "{?ref,expectedObjectId}"),
                "The governed Tags page must advertise its own Policy-bound operations");
        require(link(page, "create-lightweight-tag").isEmpty() && link(page, "delete-tag").isEmpty()
                && page.path("permittedTagNames").toString().equals("[\"selected-lightweight\",\"web-light\",\"web-release\"]"),
                "The governed editor disclosed an unrestricted or unrelated tag name");
        defaultHead = git("rev-parse", "HEAD");
        require(send(tagRequest(vanilla, Map.of("name", "prior-audit", "commitId", selected))) == 201
                && steps.get(vanilla + "/governed/audit").statusCode() == 404,
                "A vanilla audit needs its own repository and command authority");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/tags");
        browser.waitForExpression("!!" + FORM, "The governed tag editor");
        require(Boolean.TRUE.equals(browser.evaluate("!!" + row(SELECTED) + ".querySelector('[data-delete-tag]') && !"
                + row(PROTECTED) + ".querySelector('[data-delete-tag]')")), "Delete was offered on a protected tag");
    }

    void publishAndDelete() throws Exception {
        browser.keyboardActivate("document.querySelector('[data-new-tag] summary')", "Open governed tag creation");
        browser.pressTab();
        browser.waitForExpression("document.activeElement === " + FORM + ".elements.annotated", "The annotation choice is reachable");
        browser.pressSpace();
        browser.evaluate(FORM + ".elements.name.value='web-release'");
        browser.evaluate(FORM + ".elements.commitId.value='" + selected + "'");
        browser.evaluate(FORM + ".elements.message.value='Governed release'");
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Publish an admitted governed tag");
        browser.waitForText("Annotated tag created.");
        direct = git("rev-parse", RELEASE);
        require(post("web-light", null) == 201 && git("rev-parse", LIGHT).equals(selected), "Expected native lightweight tag creation");
        browser.keyboardActivate(row(SELECTED) + ".querySelector('[data-delete-tag]')", "Open the admitted delete confirmation");
        browser.keyboardActivate(row(SELECTED) + ".querySelector('[data-confirm-delete-tag]')", "Delete the exact allowed tag");
        browser.waitForText("Tag deleted.");
        browser.waitForExpression("!" + row(SELECTED), "The deleted ref is absent from Tags");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Governed Tags overflowed on mobile");
    }

    void verifyAudit() throws Exception {
        require(git("cat-file", "-t", direct).equals("tag") && git("rev-parse", RELEASE + "^{}").equals(selected)
                && git("cat-file", "-p", direct).endsWith("Governed release")
                && git("for-each-ref", "--format=%(refname)", SELECTED).isEmpty()

                && git("rev-parse", LIGHT).equals(selected) && defaultHead.equals(git("rev-parse", "HEAD")),
                "Native Git lost a confirmed governed change or moved its default");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("repository-tag-audit.sqlite"));
                var query = connection.prepareStatement("""
                        SELECT a.full_ref, a.expected_oid, a.replacement_oid, a.status, p.binding_revision, p.semantic_hash
                        FROM tag_mutation_audit a JOIN tag_mutation_policy p USING(attempt_id)
                        WHERE a.repository_id=? AND a.principal_id=? ORDER BY a.sequence
                        """)) {
            query.setString(1, fixture.repositoryId());
            query.setString(2, principal);
            try (var rows = query.executeQuery()) {
                var actual = new ArrayList<List<String>>();
                while (rows.next()) {
                    require(rows.getString(4).equals("APPLIED") && rows.getLong(5) == fixture.binding().revision()
                            && rows.getString(6).equals(fixture.binding().semanticHash()), "Audit lost the current Policy witness");
                    actual.add(List.of(rows.getString(1), rows.getString(2), rows.getString(3)));
                }
                String zero = "0".repeat(40);
                require(actual.equals(List.of(List.of(RELEASE, zero, direct), List.of(LIGHT, zero, selected),
                        List.of(SELECTED, selected, zero))), "Audit changed the native identities");
            }
        }
        var evidence = steps.get(governed + "/audit");
        require(evidence.statusCode() == 200 && JSON.readTree(evidence.body()).path("entries").size() == 3
                && steps.get(tags + "/audit").statusCode() == 404, "Governed evidence used the VANILLA authority");
        var prior = steps.get(vanilla + "/audit");
        var vanillaEntries = JSON.readTree(prior.body()).path("entries");
        require(prior.statusCode() == 200 && vanillaEntries.size() == 1
                && vanillaEntries.get(0).path("ref").asText().equals("refs/tags/prior-audit"),
                "Opening the governed audit changed the existing VANILLA evidence");

    }

    void rejectAndRevoke() throws Exception {
        require(post("web-light", null) == 409 && delete(RELEASE, selected) == 409,
                "Governed publication did not enforce the exact expected old object");
        require(post("forbidden", "Protected") == 403 && post("web-denied", null) == 403 && post("web-path", null) == 403
                && delete(PROTECTED, git("rev-parse", PROTECTED)) == 403,
                "A protected ref was writable through a direct API request");
        push(false);
        require(post("selected-lightweight", null) == 403 && link(tags(), "governed-create-lightweight-tag").isEmpty()
                && git("for-each-ref", "--format=%(refname)", SELECTED).isEmpty(),
                "A retained command bypassed the current direct PUSH grant");
        push(true);
        require(git("rev-parse", RELEASE).equals(direct) && git("rev-parse", LIGHT).equals(selected),
                "A denied or conflicting command changed the native refs");
    }

    void rejectCurrentPolicyChanges() throws Exception {
        try (var authority = new LocalBareGovernanceGitStore(data.resolve("governance.git"))) {
            int unavailable = authority.whileCurrentBinding(fixture.binding(), () -> post("selected-lightweight", null));
            require(unavailable == 503, "A reserved Governance binding was not respected");
        }
        fixture.changeTagBinding(false);
        require(post("selected-lightweight", null) == 403 && delete(RELEASE, direct) == 403
                && link(tags(), "governed-create-lightweight-tag").isEmpty()
                && git("for-each-ref", "--format=%(refname)", SELECTED).isEmpty()
                && git("rev-parse", RELEASE).equals(direct), "Stale browser controls bypassed the changed Governance binding");
    }

    private void push(boolean enable) throws Exception {
        String sql = enable
                ? "INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,'REPOSITORY_PUSH')"
                : "DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_PUSH'";
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var change = connection.prepareStatement(sql)) {
            change.setString(1, principal);
            change.setString(2, fixture.repositoryId());
            require(change.executeUpdate() == 1, "Expected the governed direct grant change");
        }
    }

    private int post(String name, String message) throws Exception {
        var command = message == null ? Map.of("name", name, "commitId", selected)
                : Map.of("name", name, "commitId", selected, "message", message);
        return send(tagRequest(governed, command));
    }

    private HttpRequest tagRequest(String path, Map<String, String> command) {
        return request(path).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(command))).build();
    }

    private int delete(String ref, String expected) throws Exception {
        return send(request(governed + "?ref=" + ref.replace("/", "%2F") + "&expectedObjectId=" + expected).DELETE().build());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(origin.resolve(path)).header("Origin", origin.toString()).timeout(Duration.ofSeconds(10));
    }

    private int send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private JsonNode tags() throws Exception {
        var response = steps.get(tags + "?tagLimit=64");
        require(response.statusCode() == 200, "Expected a readable governed tag inventory");
        return JSON.readTree(response.body());
    }

    private static String link(JsonNode page, String relation) {
        return page.at("/_links/urn:magrathea-git:rel:" + relation + "/href").asText();
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", fixture.hosted().toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), fixture.hosted()).strip();
    }

    private static String row(String ref) {
        return "document.querySelector('[data-tag-row=\"" + ref + "\"]')";
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
