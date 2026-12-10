package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CommitContainmentPagingJourney {
    private static final String MOVING = "refs/tags/!contains/01-moving";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String commit;
    private final String merge;
    private final String unrelated;

    CommitContainmentPagingJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path hosted,
            String repository, String commit, String merge, String unrelated) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.repository = repository;
        this.commit = commit;
        this.merge = merge;
        this.unrelated = unrelated;
    }

    void verifyWindows() throws Exception {
        for (int i = 1; i <= 14; i++) {
            git("update-ref", "refs/heads/zz-more/%02d".formatted(i), merge);
            git("update-ref", "refs/tags/zz-more/%02d".formatted(i), merge);
        }
        OpeningReviewJourney.finishHostedFixture(hosted);
        for (String kind : List.of("tags", "branches")) {
            var expected = nativeRefs(kind);
            require(expected.size() > 32 && expected.size() < 48, "The native fixture must span three windows");
            var first = steps.revisionJson(query(kind, commit));
            String next = follow(first, "next", kind, commit);
            require(first.path("page").asInt() == 1 && !first.path("_links").has("prev"), "The initial page must have no predecessor");
            var second = steps.revisionJson(next);
            var third = steps.revisionJson(follow(second, "next", kind, commit));
            require(second.path("page").asInt() == 2 && third.path("page").asInt() == 3
                            && !third.path("_links").has("next") && !third.path(kind).path("hasMore").asBoolean(),
                    "The last window must terminate");
            var all = new ArrayList<>(rows(first, kind));
            all.addAll(rows(second, kind));
            all.addAll(rows(third, kind));
            require(all.equals(expected), "Published containing " + kind + " differ from the complete native query");
            require(rows(steps.revisionJson(follow(second, "prev", kind, commit)), kind).equals(rows(first, kind)),
                    "The predecessor must return the same generation and first window");
            require(rows(steps.revisionJson(follow(third, "prev", kind, commit)), kind).equals(rows(second, kind)),
                    "The last window must return to the exact middle window");
            String cursor = next.substring(next.indexOf("&cursor="));
            steps.assertRevisionFailure(query(kind, merge) + cursor, 409);
            String other = kind.equals("tags") ? "branches" : "tags";
            steps.assertRevisionFailure(query(other, commit) + cursor, 409);
            steps.assertRevisionFailure(query(kind, commit) + "&cursor=invalid", 400);
            steps.assertRevisionFailure(next + "&cursor=invalid", 400);
            steps.assertRevisionFailure(next.replace("v1-1-", "v1-1023-"), 400);
        }
    }

    void browse() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commits/" + commit);
        browser.waitForText("Reviewed content");
        for (String kind : List.of("tags", "branches")) {
            var expected = nativeRefs(kind);
            activate("load-containing-" + kind, "Show containing " + kind);
            waitForRows(kind, expected.subList(0, 16));
            activate("containing-" + kind + "-next", "Next " + kind);
            waitForRows(kind, expected.subList(16, 32));
            activate("containing-" + kind + "-next", "Next " + kind);
            waitForRows(kind, expected.subList(32, expected.size()));
            require(Boolean.TRUE.equals(browser.evaluate("document.activeElement.hasAttribute('data-containing-" + kind + "-prev')")),
                    "Keyboard focus must land on the available page control");
            activate("containing-" + kind + "-prev", "Previous " + kind);
            waitForRows(kind, expected.subList(16, 32));
            activate("containing-" + kind + "-prev", "Previous " + kind);
            waitForRows(kind, expected.subList(0, 16));
        }
        String pin = (String) browser.evaluate("document.querySelector('[data-containing-tag=\"" + MOVING + "\"]').href");
        String stale = follow(steps.revisionJson(query("tags", commit)), "next", "tags", commit);
        git("update-ref", MOVING, unrelated, merge);
        git("update-ref", MOVING, merge, unrelated);
        OpeningReviewJourney.finishHostedFixture(hosted);
        steps.assertRevisionFailure(stale, 409);
        activate("containing-tags-next", "Next tags after a same-name ref move and return");
        browser.waitForText("Git tags changed during the read. Refresh to try again.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-containing-tag]')"
                + " && !!document.querySelector('[data-containing-branch]')")), "An obsolete tag window may not clear independent branch results");
        activate("load-containing-tags", "Refresh containing tags");
        waitForRows("tags", nativeRefs("tags").subList(0, 16));
        git("update-ref", MOVING, unrelated, merge);
        OpeningReviewJourney.finishHostedFixture(hosted);
        browser.navigate(pin);
        browser.waitForText("review.txt");
        require((origin + "/#/repositories/" + repository + "/revision/" + merge + "/code").equals(browser.evaluate("location.href")),
                "The saved result must still open its captured tagged revision");
    }

    void deny() throws Exception {
        browser.navigate(origin + "/#/repositories/" + repository + "/commits/" + commit);
        browser.waitForText("Reviewed content");
        activate("load-containing-tags", "Show containing tags");
        waitForRows("tags", nativeRefs("tags").subList(0, 16));
        String tags = follow(steps.revisionJson(query("tags", commit)), "next", "tags", commit);
        String branches = follow(steps.revisionJson(query("branches", commit)), "next", "branches", commit);
        steps.removeCurrentRepositoryReadGrant();
        for (String next : List.of(tags, branches)) {
            var refused = steps.get(api() + next);
            require(refused.statusCode() == 403 && !refused.body().contains(commit) && !refused.body().contains("_links"),
                    "A previously authorized continuation may not disclose a result after revocation");
        }
        activate("containing-tags-next", "Next tags after revocation");
        browser.waitForText("Current access does not allow reading containing tags.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-containing-tag]')")),
                "The denied continuation must remove previous tag results");
    }

    private List<String> nativeRefs(String kind) throws Exception {
        return git(kind.equals("tags") ? "tag" : "branch", "--contains", commit, "--sort=refname", "--format=%(refname)").lines().toList();
    }

    private static List<String> rows(JsonNode page, String kind) {
        var items = new ArrayList<String>();
        page.path(kind).path("items").forEach(item -> items.add(item.path("fullRefName").asText()));
        return items;
    }

    private void waitForRows(String kind, List<String> refs) throws Exception {
        String singular = kind.equals("tags") ? "tag" : "branch";
        browser.waitForExpression("JSON.stringify([...document.querySelectorAll('[data-containing-" + singular
                + "]')].map(item => item.getAttribute('data-containing-" + singular + "'))) === "
                + JSON.writeValueAsString(JSON.writeValueAsString(refs))
                + " && document.documentElement.scrollWidth <= innerWidth", "The browser lists the expected native " + kind);
    }

    private void activate(String attribute, String label) throws Exception {
        browser.keyboardActivate("document.querySelector('[data-" + attribute + "]')", label);
    }

    private String follow(JsonNode response, String rel, String kind, String selected) {
        String href = response.path("_links").path(rel).path("href").asText();
        require(href.startsWith(origin + api() + query(kind, selected) + "&cursor=v1-"),
                "The admitted containing " + kind + " window must advertise a scoped " + rel + " continuation");
        return href.substring((origin + api()).length());
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private String api() { return "/api/repositories/" + repository; }
    private static String query(String kind, String commit) { return "/commit-containing-" + kind + "?commitId=" + commit; }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
