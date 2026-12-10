package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;

final class RepositoryGovernedBranchJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String CREATION = "governed-create-branch";
    private static final String DELETION = "governed-delete-merged-branch";
    private static final String PARAMETERS = "{?ref,expectedObjectId,defaultRef,expectedDefaultObjectId}";
    private static final String MAIN = "refs/heads/main";
    private static final String MERGED = "refs/heads/feature/navigation";
    private static final String CREATED = "refs/heads/feature/web-created";
    private static final String PROTECTED = "refs/heads/topic/blocked";
    private static final String UNMERGED = "refs/heads/feature/unmerged";
    private static final String FORM = "document.querySelector('[data-create-branch]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path data;
    private final BranchProtectionJourney fixture;
    private final String principal;
    private final String defaultTip;
    private final String selectedTip;
    private final String branches;
    private final String command;
    private final HttpClient client = HttpClient.newHttpClient();
    private List<String> expectedRefs;
    private String divergent;

    RepositoryGovernedBranchJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path data,
            BranchProtectionJourney fixture, String principal, String defaultTip, String selectedTip) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.data = data;
        this.fixture = fixture;
        this.principal = principal;
        this.defaultTip = defaultTip;
        this.selectedTip = selectedTip;
        branches = "/api/repositories/" + fixture.repositoryId() + "/branches";
        command = branches + "/governed";
    }

    void prepare() throws Exception {
        fixture.configureBranchWrites(true);
        git("update-ref", MERGED, defaultTip, selectedTip);
        divergent = git("commit-tree", git("rev-parse", defaultTip + "^{tree}"), "-p", selectedTip, "-m", "Unmerged work");
        git("update-ref", UNMERGED, divergent);
        git("branch", "topic/blocked", "HEAD");
        OpeningReviewJourney.finishHostedFixture(fixture.hosted());
        var integrated = git("for-each-ref", "--merged=HEAD", "--format=%(refname)", "refs/heads").lines().toList();
        require(integrated.containsAll(List.of(MAIN, MERGED, PROTECTED)) && !integrated.contains(UNMERGED),
                "Fixture lacks native merged and divergent branch evidence");
        Path oracle = data.resolveSibling("governed-branch-native-oracle.git");
        try (var paths = Files.walk(fixture.hosted())) {
            for (var source : paths.toList()) {
                Path destination = oracle.resolve(fixture.hosted().relativize(source));
                if (Files.isDirectory(source)) Files.createDirectory(destination);
                else Files.copy(source, destination);
            }
        }
        gitAt(oracle, "branch", "feature/web-created", "refs/tags/selected-annotated");
        gitAt(oracle, "branch", "-d", "feature/navigation");
        expectedRefs = gitAt(oracle, "for-each-ref", "--format=%(refname) %(objectname)").lines().sorted().toList();
    }

    void offer() throws Exception {
        JsonNode page = page();
        require(link(page, CREATION).equals(origin + command) && link(page, DELETION).equals(origin + command + PARAMETERS),
                "An admitted governed repository must offer separate exact branch commands");
        require(link(page, "create-branch").isEmpty() && link(page, "delete-merged-branch").isEmpty()
                && page.path("permittedBranchNames").toString().equals("[\"feature/navigation\",\"feature/unmerged\",\"feature/web-created\"]"),
                "Governed commands offered a denied, path-bound, or tag-only name");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/branches");
        browser.waitForExpression("!!" + FORM, "The governed branch editor");
        browser.waitForExpression(row(MERGED) + "?.querySelector('[data-delete-branch]')"
                + " && !" + row(PROTECTED) + "?.querySelector('[data-delete-branch]')"
                + " && !" + row(MAIN) + "?.querySelector('[data-delete-branch]')"
                + " && !" + row(UNMERGED) + "?.querySelector('[data-delete-branch]')",
                "Only the merged admitted branch offers deletion");
    }

    void publish() throws Exception {
        browser.keyboardActivate("document.querySelector('[data-new-branch] summary')", "Open governed branch creation");
        browser.waitForExpression("!!" + FORM + ".elements.name.querySelector('[value=\"feature/web-created\"]')",
                "The governed creation form lists the admitted destination");
        browser.evaluate(FORM + ".elements.name.value='feature/web-created'");
        browser.evaluate(FORM + ".elements.startPoint.value='refs/tags/selected-annotated'");
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Create the governed branch from its exact tag");
        browser.waitForText("Branch created.");
        browser.waitForExpression("!!" + row(CREATED), "The created branch is visible");
        require(git("rev-parse", CREATED).equals(git("rev-parse", "refs/tags/selected-annotated^{commit}")),
                "The governed branch did not point to the Git-peeled commit");
        browser.keyboardActivate(row(MERGED) + ".querySelector('[data-delete-branch]')", "Select the admitted merged branch");
        browser.waitForExpression("document.activeElement.matches('[data-cancel-branch-delete]')",
                "Deletion initially focuses Cancel");
        browser.pressKey("Escape", "Escape", 27);
        require(refs().stream().anyMatch(value -> value.startsWith(MERGED + " ")), "Cancel removed a ref");
        browser.keyboardActivate(row(MERGED) + ".querySelector('[data-delete-branch]')", "Reopen the exact confirmation");
        browser.keyboardActivate(row(MERGED) + ".querySelector('[data-confirm-branch-delete]')", "Confirm the governed deletion");
        browser.waitForText("Branch deleted.");
        browser.waitForExpression("!" + row(MERGED), "The deleted branch is absent");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Governed Branches overflowed on mobile");
    }

    void verifyRestart() throws Exception {
        require(refs().equals(expectedRefs) && git("symbolic-ref", "HEAD").equals(MAIN)
                && git("cat-file", "-t", defaultTip).equals("commit"), "Restart changed Git state outside the two admitted refs");
        require(link(page(), CREATION).equals(origin + command), "Restart lost the admitted governed controls");
    }

    void reject() throws Exception {
        require(post(branches, "feature/navigation") == 403 && delete(branches, PROTECTED, defaultTip, defaultTip) == 403,
                "The VANILLA endpoint accepted a governed mutation");
        require(post(command, "feature/web-created") == 409
                && post(command, "topic/blocked") == 403 && post(command, "topic/path-only") == 403
                && post(command, "refs/tags/release") == 403
                && delete(command, PROTECTED, defaultTip, defaultTip) == 403,
                "A name collision or a rule outside the exact branch authority admitted publication");
        require(delete(command, UNMERGED, divergent, defaultTip) == 422
                && delete(command, CREATED, defaultTip, defaultTip) == 409,
                "Governance bypassed the exact expected tip or the native ancestry check");
        require(client.send(HttpRequest.newBuilder(origin.resolve(command)).header("Origin", "https://foreign.invalid")
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(
                        "{\"name\":\"feature/navigation\",\"startPoint\":\"HEAD\"}")).build(),
                HttpResponse.BodyHandlers.discarding()).statusCode() == 403, "A foreign origin reached a governed branch writer");
        grant("REPOSITORY_PUSH", false);
        require(post(command, "feature/navigation") == 403 && link(page(), CREATION).isEmpty(),
                "Retained controls bypassed a withdrawn direct PUSH grant");
        grant("REPOSITORY_PUSH", true);
        grant("REPOSITORY_READ", false);
        require(post(command, "feature/navigation") == 404 && steps.get(branches + "?branchLimit=64").statusCode() == 404,
                "Retained controls bypassed a withdrawn READ grant");
        grant("REPOSITORY_READ", true);
        verifyRestart();
    }

    void rejectStaleProfile() throws Exception {
        try (var store = new LocalBareGovernanceGitStore(data.resolve("governance.git"))) {
            require(store.whileCurrentBinding(fixture.binding(), () -> post(command, "feature/navigation")) == 503,
                    "A reserved Governance binding did not prevent publication");
        }
        fixture.configureBranchWrites(false);
        require(post(command, "feature/navigation") == 403 && delete(command, CREATED, selectedTip, defaultTip) == 403
                && link(page(), CREATION).isEmpty() && link(page(), DELETION).isEmpty(),
                "Retained controls bypassed the changed verified profile");
        Path authority = data.resolve("governance.git");
        Path unavailable = data.resolve("withheld-governance.git");
        Files.move(authority, unavailable);
        try {
            require(post(command, "feature/navigation") == 503 && link(page(), CREATION).isEmpty(),
                    "Unavailable Governance was treated as VANILLA");
        } finally {
            Files.move(unavailable, authority);
        }
        require(refs().equals(expectedRefs), "Denied attempts changed Git refs");
    }

    private void grant(String permission, boolean enable) throws Exception {
        String sql = enable
                ? "INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,?)"
                : "DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission=?";
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var query = connection.prepareStatement(sql)) {
            query.setString(1, principal);
            query.setString(2, fixture.repositoryId());
            query.setString(3, permission);
            require(query.executeUpdate() == 1, "Expected one current grant change");
        }
    }

    private JsonNode page() throws Exception {
        var response = steps.get(branches + "?branchLimit=64");
        require(response.statusCode() == 200, "The governed Branches page is unreadable");
        return JSON.readTree(response.body());
    }

    private int post(String path, String name) throws Exception {
        return send(request(path).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(
                JSON.writeValueAsString(Map.of("name", name, "startPoint", "HEAD")))).build());
    }

    private int delete(String path, String ref, String expected, String defaultObject) throws Exception {
        return send(request(path + "?ref=" + ref.replace("/", "%2F") + "&expectedObjectId=" + expected
                + "&defaultRef=refs%2Fheads%2Fmain&expectedDefaultObjectId=" + defaultObject).DELETE().build());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(origin.resolve(path)).header("Origin", origin.toString()).timeout(Duration.ofSeconds(10));
    }

    private int send(HttpRequest request) throws Exception {
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static String link(JsonNode page, String name) {
        return page.at("/_links/urn:magrathea-git:rel:" + name + "/href").asText();
    }

    private List<String> refs() throws Exception {
        return git("for-each-ref", "--format=%(refname) %(objectname)").lines().sorted().toList();
    }

    private String git(String... args) throws Exception {
        return gitAt(fixture.hosted(), args);
    }

    private String gitAt(Path repository, String... args) throws Exception {
        var commandLine = new ArrayList<>(List.of("git", "--git-dir", repository.toString()));
        commandLine.addAll(List.of(args));
        return steps.runAt(commandLine, steps.gitEnvironment(), repository).strip();
    }

    private static String row(String ref) {
        return "document.querySelector(" + JSON.writeValueAsString("[data-branch-row=\"" + ref + "\"]") + ")";
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
