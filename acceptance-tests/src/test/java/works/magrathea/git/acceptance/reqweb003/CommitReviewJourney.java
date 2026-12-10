package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CommitReviewJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ACTION = "document.querySelector('[data-commit-reviews]')";
    private static final String NEXT = "document.querySelector('[data-commit-review-next]')";
    private static final String ROWS = "document.querySelectorAll('[data-commit-review]')";
    private static final String RETRY = "document.querySelector('[data-commit-review-retry] button')";
    private static final String STATUS = "document.querySelector('[data-commit-review-status]')";
    private static final String REFERENCE = "document.querySelector('[data-commit-review-reference] code')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path database;
    private final String repository;
    private final String principal;
    private final String commit;
    private final String otherCommit;
    private String first;
    private String next;

    CommitReviewJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path database,
            String repository, String principal, String commit, String otherCommit) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.database = database;
        this.repository = repository;
        this.principal = principal;
        this.commit = commit;
        this.otherCommit = otherCommit;
    }

    void checkMerged(String governed, String proposed, String integrated, String published, String review) throws Exception {
        require(!proposed.equals(integrated) && !integrated.equals(published), "Merge fixture reused a commit role");
        checkAssociation(governed, proposed, review, "recorded-source");
        checkAssociation(governed, integrated, review, "integrated-source");
        checkAssociation(governed, published, review, "merge-result");
        openPanel(governed, published);
        browser.waitForExpression("document.querySelector('[data-commit-review=\"" + review + "\"]')?.textContent.includes('Merge the revised change')"
                + " && document.querySelector('[data-commit-review-panel]')?.textContent.includes('Merge result')",
                "The exact published commit links to its real merged review");
    }

    private void checkAssociation(String id, String tip, String review, String association) throws Exception {
        var matches = page(discover(id, tip), id, tip).path("pullRequests");
        var row = StreamSupport.stream(matches.spliterator(), false).filter(item -> item.path("pullRequestId").asText().equals(review))
                .findFirst().orElseThrow(() -> new AssertionError("No merged review association for " + tip));
        require(row.path("status").asText().equals("MERGED") && row.path("associations").size() == 1
                && row.path("associations").get(0).asText().equals(association), "Incorrect recorded commit role " + row);
    }

    void seed() throws Exception {
        try (var db = connection()) {
            db.setAutoCommit(false);
            for (int number = 52; number > 0; number--) {
                insert(db, repository, id(number), commit, otherCommit, number == 51 ? "CLOSED" : "OPEN", 700, true);
            }
            insert(db, repository, "hidden-review", commit, otherCommit, "OPEN", 1, false);
            insert(db, repository, "target-baseline", otherCommit, commit, "OPEN", 2, true);
            insert(db, UUID.randomUUID().toString(), "foreign-review", commit, otherCommit, "OPEN", 3, true);
            db.commit();
        }
    }

    void checkPages(String openedReview) throws Exception {
        first = discover(repository, commit);
        var page = page(first, repository, commit);
        require(ids(page).equals(IntStream.rangeClosed(1, 50).mapToObj(CommitReviewJourney::id).toList()),
                "A hidden, target-only or foreign review leaked into the page or changed its order");
        next = page.path("_links").path("next").path("href").asText();
        require(!next.isEmpty(), "The first full page omitted its continuation");
        var last = page(next, repository, commit);
        require(ids(last).equals(List.of(id(51), id(52), openedReview)),
                "The continuation returned unexpected reviews: " + ids(last));
        require(!last.path("_links").has("next"), "The terminal page advertised another continuation");
        require(last.path("pullRequests").get(0).path("status").asText().equals("CLOSED"),
                "The continuation lost the closed review's lifecycle status");
        reject(next.replace(commit, otherCommit), 404);
        reject(first + "&after=hidden-review", 404);
        reject(first + "&after=foreign-review", 404);
        reject(first + "&commitId=" + otherCommit, 400);
        reject(first.replace(commit, "main"), 400);

        openPanel(repository, commit);
        browser.waitForExpression(ROWS + ".length===50 && !!" + NEXT, "The first authorized commit review page");
        browser.keyboardActivate(NEXT, "Next related pull requests");
        browser.waitForExpression(ROWS + ".length===3 && !!document.querySelector('[data-commit-review=review-051]')",
                "The second authorized commit review page");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "The related review panel overflowed the mobile viewport");
        browser.keyboardActivate("document.querySelector('[data-commit-review=review-051]')", "Open the related closed review");
        browser.waitForExpression("location.hash.endsWith('/pull-requests/review-051') && document.body.innerText.includes('Review review-051')",
                "Open the existing current-authorized review detail");
        browser.back();
        activatePanel();
    }

    void revokeReviewGrants() throws Exception {
        browser.waitForExpression(ROWS + ".length===50 && !!" + NEXT, "The original first page after Back");
        try (var db = connection()) {
            changeGrant(db, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id='review-050'");
            reject(next, 404);
            require(!ids(page(first, repository, commit)).contains(id(50)), "A fresh page retained the revoked review");
            browser.keyboardActivate(NEXT, "Next after revoking the anchor review");
            browser.waitForExpression("document.querySelector('[data-commit-review-status]')?.textContent==='Related pull requests unavailable.'"
                    + " && " + ROWS + ".length===0 && !" + NEXT + " && !!document.querySelector('.commit-patch')",
                    "The rejected continuation clears the related reviews and retains the patch");
            changeGrant(db, "UPDATE pull_request_read_permission SET allowed=0 WHERE repository_id=? AND principal_id=?");
            reject(first, 403);
            changeGrant(db, "UPDATE pull_request_read_permission SET allowed=1 WHERE repository_id=? AND principal_id=?");
        }
    }

    void interruptContinuation() throws Exception {
        first = discover(repository, commit);
        next = page(first, repository, commit).path("_links").path("next").path("href").asText();
        require(!next.isEmpty(), "The first commit review page must have a continuation");
        openPanel(repository, commit);
        browser.waitForExpression(ROWS + ".length === 50 && !!" + NEXT, "First page for the inspected commit");
        ReviewStoreLock.duringExclusiveRead("jdbc:sqlite:" + database, () -> {
            var response = steps.get(next);
            require(response.statusCode() == 503, "A locked commit review page returned HTTP " + response.statusCode());
            var problem = JSON.readTree(response.body());
            require(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                            && problem.path("status").asInt() == 503
                            && problem.path("type").asText().equals("urn:magrathea-git:problem:review-collection-unavailable")
                            && !response.body().contains("SQLITE") && !response.body().contains(commit),
                    "The related review outage lacks its safe temporary problem");
            attemptContinuation();
        });
    }

    void recoverContinuation(String openedReview) {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry the original commit review page");
        expectContinuation(checkpoint, 200);
        browser.waitForExpression(ROWS + ".length === 3"
                        + " && !!document.querySelector('[data-commit-review=review-051]')"
                        + " && !!document.querySelector('[data-commit-review=review-052]')"
                        + " && !!document.querySelector('[data-commit-review=\"" + openedReview + "\"]')"
                        + " && document.activeElement === " + STATUS + " && " + commitRemainsSelected(),
                "The exact related reviews and keyboard focus recover in the inspected commit");
    }

    void denyContinuation() throws Exception {
        browser.keyboardActivate(ACTION, "Close the previous related review page");
        activatePanel();
        browser.waitForExpression(ROWS + ".length === 50 && !!" + NEXT, "First commit review page before revocation");
        ReviewStoreLock.duringExclusiveRead("jdbc:sqlite:" + database, this::attemptContinuation);
        try (var db = connection()) {
            changeGrant(db, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id='review-050'");
        }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry after view access to the original cursor was revoked");
        expectContinuation(checkpoint, 404);
        browser.waitForExpression("!" + RETRY + " && " + ROWS + ".length === 0 && " + commitRemainsSelected(),
                "The denied review page clears while the selected patch remains available");
    }

    void interruptWithInternalFailure() throws Exception {
        first = discover(repository, commit);
        next = page(first, repository, commit).path("_links").path("next").path("href").asText();
        require(!next.isEmpty(), "The first commit review page must have a continuation");
        openPanel(repository, commit);
        failInternalContinuation();
    }

    void recoverInternalFailure(String openedReview) {
        recoverContinuation(openedReview);
        require(Boolean.TRUE.equals(browser.evaluate("!" + REFERENCE)), "Recovered related reviews retained an error reference");
    }

    void denyInternalRetry() throws Exception {
        browser.keyboardActivate(ACTION, "Close the previous related review page");
        activatePanel();
        failInternalContinuation();
        try (var connection = connection()) {
            changeGrant(connection, "UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id='review-050'");
        }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry after view of the original cursor was withdrawn");
        expectContinuation(checkpoint, 404);
        browser.waitForExpression("!" + RETRY + " && !" + REFERENCE + " && " + ROWS + ".length === 0 && " + commitRemainsSelected(),
                "The denied related page clears its reference and rows while preserving the commit patch");
    }

    private void failInternalContinuation() throws Exception {
        browser.waitForExpression(ROWS + ".length === 50 && !!" + NEXT, "First review page for the inspected commit");
        InternalReadFailure.withMissingReviews("jdbc:sqlite:" + database, records -> {
            var checkpoint = browser.markObservations();
            browser.keyboardActivate(NEXT, "Read the advertised related review continuation");
            expectContinuation(checkpoint, 500);
            browser.waitForText("Related pull requests unavailable");
            InternalReadFailure.requireLoggedReference(browser, REFERENCE, records);
            browser.waitForExpression("document.activeElement === " + RETRY + " && " + ROWS + ".length === 0 && " + commitRemainsSelected()
                            + " && document.querySelector('[data-commit-review-panel]').innerText.includes('server log')"
                            + " && !/SQLITE|unavailable_review_page_fixture/.test(document.querySelector('[data-commit-review-panel]').innerText)",
                    "The operator sees safe log guidance and focuses retry while the patch remains visible");
        });
    }

    private void attemptContinuation() {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(NEXT, "Read the related review continuation while the store is busy");
        expectContinuation(checkpoint, 503);
        browser.waitForExpression("!!" + RETRY + " && document.activeElement === " + RETRY + " && "
                        + ROWS + ".length === 0 && " + commitRemainsSelected(),
                "The busy review page clears stale rows, preserves the patch and focuses Try again");
    }

    private String commitRemainsSelected() {
        return "!!document.querySelector('.commit-patch') && location.hash.includes('/commits/" + commit + "')";
    }

    private void expectContinuation(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, int code) {
        var uri = URI.create(next);
        String path = uri.getRawPath() + "?" + uri.getRawQuery();
        require(browser.waitFor(() -> {
            var observations = browser.observationsSince(checkpoint);
            return observations.requests().stream().anyMatch(request -> path.equals(request.pathAndQuery()) && !request.authorizationPresent())
                    && observations.responses().stream().anyMatch(response -> path.equals(response.pathAndQuery()) && response.status() == code);
        }, "The original public commit review continuation responds with HTTP " + code),
                "The exact no-login commit review continuation did not return HTTP " + code);
    }

    void checkCatalogRevocation() throws Exception {
        var response = steps.get(first);
        require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains("review-051"),
                "Revoked Catalog READ disclosed commit reviews");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate(ROWS + ".length===0 && !" + ACTION)),
                "The browser retained commit reviews after Catalog READ was revoked");
    }

    private void openPanel(String id, String oid) {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + id + "/commits/" + oid);
        activatePanel();
    }

    private void activatePanel() {
        browser.waitForExpression("!!" + ACTION, "The advertised related pull request action");
        browser.keyboardActivate(ACTION, "Show related pull requests for this commit");
    }

    private String discover(String id, String oid) throws Exception {
        var response = steps.get("/api/repositories/" + id + "/commit?commitId=" + oid);
        require(response.statusCode() == 200, "The fixture's exact commit detail is unavailable");
        var body = JSON.readTree(response.body());
        URI href = origin.resolve(body.path("_links").path("urn:magrathea-git:rel:commit-pull-requests").path("href").asText());
        require(origin.equals(URI.create(href.getScheme() + "://" + href.getAuthority()))
                && href.getPath().equals("/api/repositories/" + id + "/commit-pull-requests")
                && ("commitId=" + oid).equals(href.getRawQuery()), "The authorized commit detail omitted its exact Code Review link");
        return href.toString();
    }

    private JsonNode page(String href, String id, String oid) throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").equals("no-store"),
                "The commit review page was unavailable or cacheable: " + response.statusCode());
        var data = JSON.readTree(response.body());
        require(data.path("repositoryId").asText().equals(id) && data.path("commitId").asText().equals(oid), "Another commit or repository supplied reviews");
        return data;
    }

    private void reject(String href, int status) throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == status && !response.body().contains("Review review-"),
                "A rejected commit review query disclosed results: " + response.statusCode());
    }

    private void insert(Connection db, String repo, String review, String source, String target, String status, long created,
            boolean viewable) throws Exception {
        try (var row = db.prepareStatement("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                VALUES(?,?,'refs/heads/recorded-source','refs/heads/main',?,?,?,?,?)
                """)) {
            row.setString(1, repo); row.setString(2, review); row.setString(3, source); row.setString(4, target);
            row.setString(5, "Review " + review); row.setString(6, status); row.setLong(7, created);
            row.executeUpdate();
        }
        if (viewable) {
            try (var grant = db.prepareStatement("INSERT INTO pull_request_view_permission VALUES(?,?,?,1)")) {
                grant.setString(1, repo); grant.setString(2, review); grant.setString(3, principal);
                grant.executeUpdate();
            }
        }
    }

    private void changeGrant(Connection db, String sql) throws Exception {
        try (var change = db.prepareStatement(sql)) {
            change.setString(1, repository); change.setString(2, principal);
            require(change.executeUpdate() == 1, "Expected one granted fixture");
        }
    }

    private Connection connection() throws Exception { return DriverManager.getConnection("jdbc:sqlite:" + database); }

    private static List<String> ids(JsonNode data) {
        List<String> ids = new ArrayList<>();
        data.path("pullRequests").forEach(row -> ids.add(row.path("pullRequestId").asText()));
        return ids;
    }

    private static String id(int number) { return String.format(Locale.ROOT, "review-%03d", number); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
