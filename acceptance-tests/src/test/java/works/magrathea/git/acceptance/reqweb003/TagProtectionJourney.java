package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class TagProtectionJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ANNOTATED = "refs/tags/selected-annotated";
    private static final String LIGHTWEIGHT = "refs/tags/selected-lightweight";

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final BranchProtectionJourney fixture;
    private final URI origin;
    private final Path authority;
    private final String selectedCommit;
    private final String vanilla;
    private final String root;
    private String secondPage;

    TagProtectionJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, BranchProtectionJourney fixture,
            URI origin, Path data, String selectedCommit, String vanilla) {
        this.steps = steps;
        this.browser = browser;
        this.fixture = fixture;
        this.origin = origin;
        this.selectedCommit = selectedCommit;
        this.vanilla = vanilla;
        authority = data.resolve("governance.git");
        root = "/api/repositories/" + fixture.repositoryId();
    }

    void checkPolicy() throws Exception {
        var first = read(root + "/tags?tagLimit=1&q=selected-");
        require(first.path("tagPolicy").asText().equals("profile-applied"),
                "The authorized Tags page omitted its verified protection result");
        var annotated = checkRule(first, ANNOTATED, "blocked");
        require(annotated.path("form").asText().equals("annotated")
                && annotated.path("annotation").path("message").asText().equals("Selected release")
                && !annotated.path("fullDirectOid").asText().equals(selectedCommit),
                "Tag policy lost the annotation or its direct Git object");
        secondPage = first.path("_links").path("next").path("href").asText();
        require(!secondPage.isEmpty(), "The protected tag page lost its continuation");
        var lightweight = checkRule(read(secondPage), LIGHTWEIGHT, "permitted");
        require(lightweight.path("form").asText().equals("lightweight")
                && lightweight.path("fullDirectOid").asText().equals(selectedCommit),
                "The shared peeled object changed the lightweight tag's own policy");

        var ungoverned = read("/api/repositories/" + vanilla + "/tags?tagLimit=64");
        require(ungoverned.path("tagPolicy").asText().equals("no-profile") && !ungoverned.toString().contains("directPush"),
                "The vanilla route fabricated tag rules");
        var combined = read(root + "/refs?branchLimit=64&tagLimit=64");
        require(!combined.has("tagPolicy") && !combined.toString().contains("directPush"),
                "The combined revision selector received tag policy");
    }

    void browse() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/tags");
        String annotated = "document.querySelector('[data-tag-row=\"refs/tags/selected-annotated\"]')";
        String light = "document.querySelector('[data-tag-row=\"refs/tags/selected-lightweight\"]')";
        browser.waitForExpression(annotated + "?.querySelector('[data-tag-protection=blocked]')?.textContent==='Protected' && "
                + light + "?.querySelector('[data-tag-protection=permitted]')?.textContent==='Direct push permitted by policy'",
                "separate protection states for tags at the same commit");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "Tag protection overflowed the mobile viewport");
        browser.keyboardActivate(light + ".querySelector('[data-tag-code]')", "Open the exact lightweight tag revision");
        browser.waitForExpression("location.hash.includes('" + selectedCommit + "')", "the captured tag Code route");
        browser.back();
        browser.waitForExpression("!!" + light + "?.querySelector('[data-tag-protection=permitted]')", "the admitted Tags view after Back");
    }

    void refuseVanillaCommand() throws Exception {
        var page = read(root + "/tags?tagLimit=64");
        require(!page.path("_links").has("urn:magrathea-git:rel:create-lightweight-tag")
                        && !page.path("_links").has("urn:magrathea-git:rel:create-annotated-tag")
                        && !page.path("_links").has("urn:magrathea-git:rel:delete-tag")
                        && !page.path("_links").has("urn:magrathea-git:rel:tag-audit"),
                "Governed Tags advertised a VANILLA mutation despite its distinct policy authority");
        require(steps.get(root + "/tags/audit").statusCode() == 404,
                "Development tag audit exposed a governed repository");
        var request = HttpRequest.newBuilder(origin.resolve(root + "/tags")).header("Content-Type", "application/json")
                .header("Origin", origin.toString()).POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(
                        java.util.Map.of("name", "governed-web-tag", "commitId", selectedCommit)))).build();
        require(HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 403,
                "A governed repository accepted the VANILLA web command");
        var annotate = HttpRequest.newBuilder(origin.resolve(root + "/tags")).header("Content-Type", "application/json")
                .header("Origin", origin.toString()).POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(
                        java.util.Map.of("name", "governed-web-tag", "commitId", selectedCommit, "message", "Governed tag")))).build();
        require(HttpClient.newHttpClient().send(annotate, HttpResponse.BodyHandlers.discarding()).statusCode() == 403,
                "A governed repository accepted the VANILLA annotated tag command");
        require(read(root + "/tags?tagLimit=64&q=governed-web-tag").path("tags").path("items").isEmpty(),
                "A denied governed command changed Git");
        var target = "/tags?ref=refs%2Ftags%2Fselected-lightweight&expectedObjectId=" + selectedCommit;
        var delete = HttpRequest.newBuilder(origin.resolve(root + target)).header("Origin", origin.toString()).DELETE().build();
        require(HttpClient.newHttpClient().send(delete, HttpResponse.BodyHandlers.discarding()).statusCode() == 403,
                "A governed repository accepted the VANILLA delete command");
        var remaining = read(root + "/tags?tagLimit=64&q=selected-lightweight").path("tags").path("items");
        require(remaining.size() == 1 && remaining.get(0).path("fullDirectOid").asText().equals(selectedCommit),
                "A denied governed deletion changed the tag");
    }

    void checkBindingChange() throws Exception {
        checkRule(read(secondPage), LIGHTWEIGHT, "blocked");
        browser.reload();
        browser.waitForExpression("!!document.querySelector('[data-tag-row=\"refs/tags/selected-lightweight\"] [data-tag-protection=blocked]')",
                "the current policy on a stable tag ref");
    }

    void checkUnavailableAndDenied() throws Exception {
        Path hidden = authority.resolveSibling("unavailable-tag-governance.git");
        Files.move(authority, hidden);
        try {
            var page = read(secondPage);
            require(page.path("tagPolicy").asText().equals("unavailable")
                    && page.path("tags").path("items").size() == 1 && !page.toString().contains("directPush"),
                    "Unavailable policy removed a tag or presented stale rules");
            browser.reload();
            browser.waitForExpression("document.querySelector('[data-tag-policy-status]')?.textContent==='Tag rules unavailable.'"
                    + " && !!document.querySelector('[data-tag-row]') && !document.querySelector('[data-tag-protection]')",
                    "visible tags with unavailable rule evidence");
        } finally {
            Files.move(hidden, authority);
        }
        checkRule(read(secondPage), LIGHTWEIGHT, "blocked");
        fixture.revokeRead();
        var response = steps.get(secondPage);
        require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains("tagPolicy")
                && !response.body().contains(LIGHTWEIGHT), "The denied continuation disclosed tag rules or refs");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-tag-protection], [data-tag-row]')")),
                "The browser retained denied tag rows");
    }

    private JsonNode checkRule(JsonNode page, String ref, String expected) {
        var items = page.path("tags").path("items");
        require(items.size() == 1 && page.path("tagPolicy").asText().equals("profile-applied"),
                "The tag policy did not belong to the requested page");
        var row = items.get(0);
        require(row.path("fullRefName").asText().equals(ref) && row.path("fullPeeledOid").asText().equals(selectedCommit)
                && row.path("policy").path("directPush").asText().equals(expected)
                && !row.path("policy").has("pullRequestMerge"), "The tag rule did not describe the exact ref");
        return row;
    }

    private JsonNode read(String path) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == 200, "Tag policy request returned " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
