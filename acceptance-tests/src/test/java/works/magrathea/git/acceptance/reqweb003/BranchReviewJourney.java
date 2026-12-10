package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.IntStream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class BranchReviewJourney {
    private static final String BRANCH_ACTION = """
            document.querySelector(`[data-branch-row="refs/heads/topic/reader's-choice"] [data-branch-reviews]`)
            """.strip();
    private static final String NEXT = "document.querySelector('[data-branch-review-next]')";
    private static final String RETRY = "document.querySelector('[data-branch-review-retry] button')";
    private static final String STATUS = "document.querySelector('[data-branch-review-status]')";
    private static final String ROWS = "document.querySelectorAll('[data-branch-review]')";
    private static final String REFERENCE = "document.querySelector('[data-branch-review-reference] code')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final String jdbc;
    private final URI origin;
    private final String repository;
    private final String principal;
    private final String ref;
    private final String oldTip;
    private final String newTip;
    private String first;
    private String next;

    BranchReviewJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path database, URI origin,
            String repository, String principal, String ref, String oldTip, String newTip) {
        this.steps = steps;
        this.browser = browser;
        this.jdbc = "jdbc:sqlite:" + database;
        this.origin = origin;
        this.repository = repository;
        this.principal = principal;
        this.ref = ref;
        this.oldTip = oldTip;
        this.newTip = newTip;
    }

    void seed() throws Exception {
        require(steps.get("/api/repositories/" + repository + "/pull-requests").statusCode() == 403,
                "The fresh Code Review repository unexpectedly had a collection grant");
        try (var db = DriverManager.getConnection(jdbc)) {
            db.setAutoCommit(false);
            for (int i = 53; i >= 1; i--) {
                insert(db, repository, id(i), ref, oldTip, "OPEN", 700L, true);
            }
            insert(db, repository, "hidden", ref, oldTip, "OPEN", 1L, false);
            insert(db, repository, "closed", ref, oldTip, "CLOSED", 2L, true);
            insert(db, repository, "target-only", "refs/heads/another", oldTip, "OPEN", 3L, true);
            insert(db, repository, "advanced", ref, newTip, "OPEN", 4L, true);
            insert(db, UUID.randomUUID().toString(), "foreign", ref, oldTip, "OPEN", 5L, true);
            try (var grant = db.prepareStatement("INSERT INTO pull_request_read_permission VALUES(?,?,1)")) {
                grant.setString(1, repository);
                grant.setString(2, principal);
                grant.executeUpdate();
            }
            db.commit();
        }
    }

    private void insert(Connection db, String id, String review, String source, String tip, String status,
            long created, boolean viewable) throws Exception {
        try (var row = db.prepareStatement("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,
                                         title,status,created_at) VALUES(?,?,?,?,?,?,?,?,?)
                """)) {
            row.setString(1, id);
            row.setString(2, review);
            row.setString(3, source);
            row.setString(4, review.equals("target-only") ? ref : "refs/heads/main");
            row.setString(5, tip);
            row.setString(6, newTip);
            row.setString(7, "Review " + review);
            row.setString(8, status);
            row.setLong(9, created);
            row.executeUpdate();
        }
        if (!viewable) return;
        try (var view = db.prepareStatement("INSERT INTO pull_request_view_permission VALUES(?,?,?,1)")) {
            view.setString(1, id);
            view.setString(2, review);
            view.setString(3, principal);
            view.executeUpdate();
        }
    }

    void checkPages() throws Exception {
        var inventory = steps.revisionJson("/branches?branchLimit=64");
        var relation = inventory.path("_links").path("urn:magrathea-git:rel:branch-pull-requests");
        String endpoint = origin + "/api/repositories/" + repository + "/branch-pull-requests";
        require(relation.path("templated").asBoolean()
                && relation.path("href").asText().equals(endpoint + "{?sourceRef,sourceTip,after}"),
                "The branch inventory lacks the authorized Code Review query template");
        first = endpoint + "?sourceRef=" + encode(ref) + "&sourceTip=" + oldTip;
        var firstPage = page(first, oldTip);
        require(ids(firstPage).equals(IntStream.rangeClosed(1, 50).mapToObj(BranchReviewJourney::id).toList()),
                "First page changed tied creation order or included invisible, closed or unrelated reviews");
        next = firstPage.path("_links").path("next").path("href").asText();
        var second = page(next, oldTip);
        require(ids(second).equals(List.of(id(51), id(52), id(53))) && !second.path("_links").has("next")
                && second.path("pullRequests").get(0).path("_links").path("self").path("href").asText()
                        .equals(origin + "/api/repositories/" + repository + "/pull-requests/" + id(51)),
                "Continuation lost the exact scope, order or review detail link");
        require(next.startsWith(endpoint + "?")
                && URI.create(next).getQuery().contains("sourceRef=" + ref)
                && URI.create(next).getQuery().contains("sourceTip=" + oldTip),
                "The continuation did not retain the exact captured branch");
        reject(next.replace(oldTip, newTip), 404);
        reject(first + "&after=hidden", 404);
        reject(first + "&after=foreign", 404);
        reject(first + "&sourceTip=" + newTip, 400);
        reject(first.replace(oldTip, "main"), 400);
    }

    void browse() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.waitForExpression("!!" + BRANCH_ACTION, "branch pull request action");
        browser.keyboardActivate(BRANCH_ACTION, "Pull requests for the captured branch");
        browser.waitForExpression("document.querySelectorAll('[data-branch-review]').length===50", "first branch review page");
        browser.keyboardActivate("document.querySelector('[data-branch-review-next]')", "Next branch review page");
        browser.waitForExpression("document.querySelectorAll('[data-branch-review]').length===3"
                + " && !!document.querySelector('[data-branch-review=\"review-051\"]')", "last branch review page");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "The branch review panel overflows the mobile viewport");
        browser.physicalClick("document.querySelector('[data-branch-review=\"review-051\"]')", "Open related review");
        browser.waitForExpression("location.hash.endsWith('/pull-requests/review-051')"
                + " && document.body.innerText.includes('Review review-051')", "selected review detail");
        browser.back();
        browser.waitForExpression("location.hash.endsWith('/branches') && !!" + BRANCH_ACTION, "return to Branches");
    }

    void checkAdvance() throws Exception {
        require(ids(page(first.replace(oldTip, newTip), newTip)).equals(List.of("advanced"))
                && ids(page(next, oldTip)).equals(List.of(id(51), id(52), id(53))),
                "Advancing the Git ref retargeted existing review associations");
        browser.reload();
        browser.waitForExpression("!!" + BRANCH_ACTION, "branch action for the new capture");
        browser.keyboardActivate(BRANCH_ACTION, "Pull requests for the advanced branch");
        browser.waitForExpression("document.querySelectorAll('[data-branch-review]').length===1"
                + " && !!document.querySelector('[data-branch-review=advanced]')", "reviews at the new captured tip");
    }

    void interruptContinuation() throws Exception {
        checkPages();
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.waitForExpression("!!" + BRANCH_ACTION, "The captured branch offers pull requests");
        browser.keyboardActivate(BRANCH_ACTION, "Open pull requests for the selected branch capture");
        browser.waitForExpression(ROWS + ".length === 50", "The first page of the captured branch");
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            var response = steps.get(next);
            require(response.statusCode() == 503, "A locked branch review page returned HTTP " + response.statusCode());
            var problem = JsonMapper.builder().build().readTree(response.body());
            require(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                            && problem.path("status").asInt() == 503
                            && problem.path("type").asText().equals("urn:magrathea-git:problem:review-collection-unavailable")
                            && !response.body().contains("SQLITE") && !response.body().contains(oldTip),
                    "The branch review outage lacks its safe temporary problem");
            attemptContinuation();
        });
    }

    void recoverContinuation() {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry the original branch and cursor after the Git ref advances");
        expectContinuation(checkpoint, 200);
        browser.waitForExpression(ROWS + ".length === 3"
                        + " && !!document.querySelector('[data-branch-review=review-051]')"
                        + " && !document.querySelector('[data-branch-review=advanced]')"
                        + " && document.activeElement === " + STATUS + " && location.hash.endsWith('/branches')",
                "The original captured page and keyboard focus recover within Branches");
    }

    void denyContinuation() throws Exception {
        browser.keyboardActivate(BRANCH_ACTION, "Close the prior branch review page");
        browser.keyboardActivate(BRANCH_ACTION, "Read the first captured branch page again");
        browser.waitForExpression(ROWS + ".length === 50", "The original first page returns");
        ReviewStoreLock.duringExclusiveRead(jdbc, this::attemptContinuation);
        try (var database = DriverManager.getConnection(jdbc)) {
            update(database, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=?"
                    + " AND pull_request_id='review-050'");
        }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry the captured page after revoking its anchor's VIEW grant");
        expectContinuation(checkpoint, 404);
        browser.waitForExpression("!!" + BRANCH_ACTION + " && !" + RETRY + " && " + ROWS + ".length === 0"
                        + " && location.hash.endsWith('/branches')",
                "An explicit denial conceals review results and keeps the admitted inventory");
    }

    void interruptWithInternalFailure() throws Exception {
        checkPages();
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.waitForExpression("!!" + BRANCH_ACTION, "The captured branch offers pull requests");
        browser.keyboardActivate(BRANCH_ACTION, "Open reviews on the captured branch");
        failInternalContinuation();
    }

    void recoverInternalFailure() {
        recoverContinuation();
        require(Boolean.TRUE.equals(browser.evaluate("!" + REFERENCE)), "Recovered branch reviews retained an error reference");
    }

    void denyInternalRetry() throws Exception {
        browser.keyboardActivate(BRANCH_ACTION, "Close the prior branch page");
        browser.keyboardActivate(BRANCH_ACTION, "Open the original captured branch again");
        failInternalContinuation();
        try (var database = DriverManager.getConnection(jdbc)) {
            update(database, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=?"
                    + " AND pull_request_id='review-050'");
        }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry after view of the original cursor was withdrawn");
        expectContinuation(checkpoint, 404);
        browser.waitForExpression("!!" + BRANCH_ACTION + " && !" + RETRY + " && !" + REFERENCE
                        + " && " + ROWS + ".length === 0 && location.hash.endsWith('/branches')",
                "The denied branch page clears the reference and review rows within the admitted inventory");
    }

    private void failInternalContinuation() throws Exception {
        browser.waitForExpression(ROWS + ".length === 50 && !!" + NEXT, "First review page for the captured branch");
        InternalReadFailure.withMissingReviews(jdbc, records -> {
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(NEXT, "Read the advertised branch review continuation");
            expectContinuation(checkpoint, 500);
            browser.waitForText("Open pull requests unavailable");
            InternalReadFailure.requireLoggedReference(browser, REFERENCE, records);
            browser.waitForExpression("document.activeElement === " + RETRY + " && " + ROWS + ".length === 0"
                            + " && document.querySelector('.branch-review-panel').innerText.includes('server log')"
                            + " && !/SQLITE|unavailable_review_page_fixture/.test(document.querySelector('.branch-review-panel').innerText)",
                    "The operator sees safe log guidance and focuses retry in place of old reviews");
        });
    }

    private void attemptContinuation() {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(NEXT, "Read the selected continuation while the review store is busy");
        expectContinuation(checkpoint, 503);
        browser.waitForExpression("!!" + RETRY + " && document.activeElement === " + RETRY + " && " + ROWS + ".length === 0",
                "The busy continuation clears stale rows and focuses Try again");
    }

    private void expectContinuation(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, int code) {
        var uri = URI.create(next);
        String path = uri.getRawPath() + "?" + uri.getRawQuery();
        require(browser.waitFor(() -> {
            var observations = browser.observationsSince(checkpoint);
            return observations.requests().stream().anyMatch(request -> path.equals(request.pathAndQuery()) && !request.authorizationPresent())
                    && observations.responses().stream().anyMatch(response -> path.equals(response.pathAndQuery()) && response.status() == code);
        }, "The original public continuation responds with HTTP " + code), "The exact no-login continuation did not return HTTP " + code);
    }

    void checkReviewGrants() throws Exception {
        try (var db = DriverManager.getConnection(jdbc)) {
            update(db, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=?"
                    + " AND pull_request_id IN ('review-050','advanced')");
            require(ids(page(first.replace(oldTip, newTip), newTip)).isEmpty(), "Revoked individual grant leaked a review");
            reject(next, 404);
            update(db, "UPDATE pull_request_read_permission SET allowed=0 WHERE repository_id=? AND principal_id=?");
            reject(first, 403);
            update(db, "UPDATE pull_request_read_permission SET allowed=1 WHERE repository_id=? AND principal_id=?");
        }
    }

    void checkRepositoryGrant() throws Exception {
        var response = steps.get(first);
        require((response.statusCode() == 403 || response.statusCode() == 404)
                && !response.body().contains("Review review-") && !response.body().contains("canonicalPath"),
                "Catalog revocation disclosed branch reviews");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-branch-review]')")),
                "Repository revocation left a branch review visible");
    }

    private void update(Connection db, String sql) throws Exception {
        try (var statement = db.prepareStatement(sql)) {
            statement.setString(1, repository);
            statement.setString(2, principal);
            require(statement.executeUpdate() > 0, "Review grant fixture was absent");
        }
    }

    private JsonNode page(String url, String expectedTip) throws Exception {
        var response = steps.get(url);
        require(response.statusCode() == 200, "Branch review page returned HTTP " + response.statusCode());
        var result = JsonMapper.builder().build().readTree(response.body());
        require(result.path("repositoryId").asText().equals(repository) && result.path("sourceRef").asText().equals(ref)
                && result.path("sourceTip").asText().equals(expectedTip), "Branch review projection changed identity");
        return result;
    }

    private void reject(String url, int expected) throws Exception {
        var response = steps.get(url);
        require(response.statusCode() == expected && !response.body().contains("Review review-"),
                "Invalid or denied branch review page returned HTTP " + response.statusCode());
    }

    private static List<String> ids(JsonNode page) {
        var ids = new ArrayList<String>();
        page.path("pullRequests").forEach(row -> ids.add(row.path("pullRequestId").asText()));
        return ids;
    }

    private static String id(int number) {
        return String.format(Locale.ROOT, "review-%03d", number);
    }

    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
