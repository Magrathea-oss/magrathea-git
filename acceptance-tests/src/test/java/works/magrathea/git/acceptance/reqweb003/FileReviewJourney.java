package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class FileReviewJourney {
    private static final String MAIN = "refs/heads/main";
    private static final String ALTERNATE = "refs/heads/topic/reader's-choice";
    private static final String FILE = "README.md";
    private static final String RELATION = "urn:magrathea-git:rel:file-pull-requests";
    private static final Map<String, String> GIT_CONFIG = Map.of("GIT_CONFIG_GLOBAL", "/dev/null", "GIT_CONFIG_NOSYSTEM", "1");
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path seed;
    private final String database;
    private final String repository;
    private final String actor;
    private final String ancestor;
    private final String fileCommit;
    private final JsonMapper json = JsonMapper.builder().build();
    private String changed;
    private String renamed;
    private String otherPath;
    private String more;

    FileReviewJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path seed,
            Path database, String repository, String actor, String ancestor, String fileCommit) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.seed = seed;
        this.database = "jdbc:sqlite:" + database;
        this.repository = repository;
        this.actor = actor;
        this.ancestor = ancestor;
        this.fileCommit = fileCommit;
    }

    void seed() throws Exception {
        require(steps.get(api("/pull-requests")).statusCode() == 403, "The new repository unexpectedly grants review collection access");
        git("switch", "--detach", ancestor);
        Files.writeString(seed.resolve("docs/guide.txt"), "Only the guide changes.\n");
        otherPath = commit("Change the other path");
        Files.writeString(seed.resolve(FILE), "Review changes on the selected path.\n");
        changed = commit("Change the README path");
        Files.move(seed.resolve(FILE), seed.resolve("new-name.md"));
        renamed = commit("Rename the reviewed README path");
        steps.updateComparisonBranch(renamed);
        try (var db = DriverManager.getConnection(database)) {
            db.setAutoCommit(false);
            grant(db, "INSERT INTO pull_request_read_permission VALUES(?,?,1)", repository, actor);
            review(db, "101", MAIN, changed, "OPEN", 1, true, "Update the README");
            review(db, "102", MAIN, "f".repeat(40), "OPEN", 2, true, "Unavailable comparison");
            for (int index = 0; index < 14; index++) {
                review(db, String.valueOf(103 + index), MAIN, otherPath, "OPEN", 10 + index, true, "Guide only");
            }
            review(db, "117", MAIN, renamed, "OPEN", 100, true, "Rename the README");
            review(db, "118", MAIN, changed, "CLOSED", 0, true, "Closed README review");
            review(db, "119", MAIN, changed, "OPEN", 0, false, "Hidden README review");
            review(db, "120", ALTERNATE, changed, "OPEN", 0, true, "README for the topic branch");
            db.commit();
        }
    }

    void verifyPages() throws Exception {
        for (String tip : List.of(changed, renamed)) {
            require(git("--literal-pathspecs", "diff", "--no-renames", "--name-only", fileCommit + "..." + tip, "--", FILE)
                    .equals(FILE), "Native Git did not detect the expected recorded path change");
        }
        require(git("--literal-pathspecs", "diff", "--no-renames", "--name-only", fileCommit + "..." + otherPath, "--", FILE)
                .isEmpty(), "A target-only change appeared in the recorded Git diff");
        String detail = api("/file?commitId=" + fileCommit + "&path=" + FILE);
        String link = read(detail).path("_links").path(RELATION).path("href").asText();
        require(link.equals(origin + api("/file-pull-requests?commitId=" + fileCommit + "&path=" + FILE) + "{&targetRef,after}"),
                "The exact file did not advertise its related reviews");
        var first = read(query(FILE, MAIN));
        require(ids(first).equals(List.of("101")) && first.path("page").path("partial").asBoolean()
                && first.path("page").path("scanned").asInt() == 16 && !first.has("total"), "The first window lost its scoped matches or coverage: " + first);
        more = first.path("_links").path("next").path("href").asText();
        var second = read(more);
        require(ids(second).equals(List.of("117")) && !second.path("page").path("partial").asBoolean()
                && !second.path("_links").has("next"), "The continuation omitted the Git rename or reported a false total");
        require(ids(read(query(FILE, ALTERNATE))).equals(List.of("120")), "The chosen target branch did not scope reviews");
        require(steps.get(more.replace("path=README.md", "path=docs%2Fguide.txt")).statusCode() == 404,
                "A continuation could be replayed for a different file");
        require(steps.get(query("not-present.md", MAIN)).statusCode() == 404
                && steps.get(query(FILE, "refs/heads/missing")).statusCode() == 404,
                "A missing file or branch exposed review data");
    }

    void browse() throws Exception {
        String filePage = origin + "/#/repositories/" + repository + "/blob/" + fileCommit + "/" + FILE;
        browser.setViewport(390, 844, true);
        browser.navigate(filePage);
        browser.keyboardActivate("document.querySelector('[data-open-file-reviews]')", "Open the file review panel");
        browser.waitForExpression("!!document.querySelector('[data-file-review-target] option[value=\"refs/heads/main\"]')",
                "The selected file offers the actual Git target branches");
        browser.keyboardActivate("document.querySelector('[data-load-file-reviews]')", "Find open pull requests");
        browser.waitForText("Update the README");
        browser.waitForText("Some recorded comparisons could not be checked.");
        browser.evaluate("""
                (() => {
                  const send = window.fetch.bind(window);
                  let failed = false;
                  window.fileReviewContinuationRequests = [];
                  window.fetch = async (href, options) => {
                    const url = new URL(href, location.href);
                    if (url.pathname.endsWith('/file-pull-requests') && url.searchParams.has('after')) {
                      window.fileReviewContinuationRequests.push(url.href);
                      if (!failed) {
                        failed = true;
                        return new Response(JSON.stringify({ type: 'urn:magrathea-git:problem:review-collection-unavailable', status: 503 }),
                          { status: 503, headers: { 'Content-Type': 'application/problem+json' } });
                      }
                    }
                    return send(href, options);
                  };
                })();
                """);
        browser.keyboardActivate("document.querySelector('[data-next-file-reviews]')", "Next matching review window");
        browser.waitForText("Open pull requests unavailable.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-file-review]')")),
                "A failed continuation retained the previous result");
        browser.keyboardActivate("document.querySelector('[data-retry-file-reviews]')", "Retry the same review window");
        browser.waitForText("Rename the README");
        require(Boolean.TRUE.equals(browser.evaluate("window.fileReviewContinuationRequests.length === 2"
                + " && window.fileReviewContinuationRequests[0] === window.fileReviewContinuationRequests[1]")),
                "Retry changed the related review query");
        require(filePage.equals(browser.evaluate("location.href")), "Related review paging changed the pinned file");
        browser.keyboardActivate("document.querySelector('[data-file-review=\"117\"]')", "Open the related review");
        browser.waitForExpression("location.hash.endsWith('/pull-requests/117')", "The link opens the selected review");
        browser.waitForExpression("document.querySelector('[data-review-workspace]')?.innerText.includes('Rename the README')",
                "The related review detail loads under current VIEW");
    }

    void verifyGrants() throws Exception {
        try (var db = DriverManager.getConnection(database)) {
            grant(db, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id='101'",
                    repository, actor);
            require(ids(read(query(FILE, MAIN))).equals(List.of("117")), "Withdrawing individual VIEW did not conceal the review");
            grant(db, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id='116'",
                    repository, actor);
            require(steps.get(more).statusCode() == 404, "A revoked continuation anchor still exposed review data");
            grant(db, "UPDATE pull_request_read_permission SET allowed=0 WHERE repository_id=? AND principal_id=?", repository, actor);
            require(steps.get(query(FILE, MAIN)).statusCode() == 403, "Withdrawing review collection READ still exposed file reviews");
            grant(db, "UPDATE pull_request_read_permission SET allowed=1 WHERE repository_id=? AND principal_id=?", repository, actor);
        }
        steps.removeCurrentRepositoryReadGrant();
        require(steps.get(query(FILE, MAIN)).statusCode() == 404 && steps.get(more).statusCode() == 404,
                "Withdrawing repository READ left related reviews available");
    }

    private void review(Connection db, String id, String target, String source, String status,
            long created, boolean visible, String title) throws Exception {
        try (var row = db.prepareStatement("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                VALUES(?,?,?,?,?,?,?,?,?)
                """)) {
            row.setString(1, repository); row.setString(2, id); row.setString(3, "refs/heads/comparison-pages");
            row.setString(4, target); row.setString(5, source); row.setString(6, target.equals(MAIN) ? fileCommit : ancestor);
            row.setString(7, title); row.setString(8, status); row.setLong(9, created);
            row.executeUpdate();
        }
        if (visible) grant(db, "INSERT INTO pull_request_view_permission VALUES(?,?,?,1)", repository, id, actor);
    }

    private static void grant(Connection db, String sql, String... values) throws Exception {
        try (var command = db.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) command.setString(index + 1, values[index]);
            require(command.executeUpdate() == 1, "The review fixture grant was not stored");
        }
    }

    private String commit(String title) throws Exception {
        git("add", "--all");
        git("-c", "user.name=Operator", "-c", "user.email=operator@example.test", "commit", "-m", title);
        return git("rev-parse", "HEAD");
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, GIT_CONFIG, seed).strip();
    }

    private JsonNode read(String path) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == 200, "Expected an authorized file review resource at " + path
                + " but received HTTP " + response.statusCode() + " " + response.body());
        return json.readTree(response.body());
    }

    private static List<String> ids(JsonNode result) {
        return result.path("pullRequests").valueStream().map(row -> row.path("pullRequestId").asText()).toList();
    }

    private String api(String path) { return "/api/repositories/" + repository + path; }
    private String query(String path, String ref) {
        return api("/file-pull-requests?commitId=" + fileCommit + "&path=" + URLEncoder.encode(path, StandardCharsets.UTF_8)
                + "&targetRef=" + URLEncoder.encode(ref, StandardCharsets.UTF_8));
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
