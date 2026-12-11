package works.magrathea.git.acceptance.reqweb003;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.net.URI;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class PullRequestBrowsingJourney {
    private static final String ANCHOR = "050 +&";
    private static final String SECOND_PAGE = "/pull-requests/after/050%20%2B%26";
    private static final String CLOSED_ANCHOR = "archived-050 +&";
    private static final String CLOSED_LOCATION = "/pull-requests/list/closed";
    private static final String CLOSED_SECOND_PAGE = CLOSED_LOCATION + "/after/archived-050%20%2B%26";
    private static final String SEARCH_QUERY = "édition %_";
    private static final String ENCODED_QUERY = "%C3%A9dition%20%25_";
    private static final String SEARCH_SECOND_PAGE = CLOSED_LOCATION + "/search/" + ENCODED_QUERY + "/after/archived-050%20%2B%26";
    private static final String COLLECTION_RETRY = "document.querySelector('[data-review-page-retry] button')";
    private static final String COLLECTION_REFERENCE = "document.querySelector('[data-review-collection-reference] code')";
    private static final String COLLECTION_PROBLEM = "urn:magrathea-git:problem:review-collection-unavailable";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final String jdbc;
    private final String repository;
    private final String principal;
    private final URI origin;
    private String listing;
    private String next;
    private String closedListing;
    private String closedNext;
    private String searchNext;
    private String mergedNext;
    private ReqWeb003CdpBrowser.ObservationCheckpoint firstCollectionOpening;

    PullRequestBrowsingJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path database,
            String repository, String principal, URI origin) {
        this.steps = steps;
        this.browser = browser;
        this.jdbc = "jdbc:sqlite:" + database;
        this.repository = repository;
        this.principal = principal;
        this.origin = origin;
    }

    void seedClosedReviews() throws Exception { seedTerminalReviews(52); }

    private void seedTerminalReviews(int count) throws Exception {
        try (var db = DriverManager.getConnection(jdbc);
                var insert = db.prepareStatement("""
                        INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                        VALUES(?,?,'refs/heads/topic','refs/heads/main',?,?,?, ?,?)
                        """); var grant = db.prepareStatement("INSERT INTO pull_request_view_permission VALUES(?,?,?,?)");
                var collection = db.prepareStatement("INSERT INTO pull_request_read_permission VALUES(?,?,1)")) {
            db.setAutoCommit(false);
            collection.setString(1, repository);
            collection.setString(2, principal);
            collection.executeUpdate();
            for (int index = count; index >= 1; index--) {
                String id = index == 50 ? CLOSED_ANCHOR : String.format(Locale.ROOT, "archived-%03d", index);
                insertClosedFixture(insert, repository, id, index % 2 == 0 ? "CLOSED" : "MERGED", 700);
                grant.setString(1, repository);
                grant.setString(2, id);
                grant.setString(3, principal);
                grant.setBoolean(4, true);
                grant.executeUpdate();
            }
            insertClosedFixture(insert, repository, "hidden-terminal", "CLOSED", 600);
            insertClosedFixture(insert, repository, "open-review", "OPEN", 700);
            insertClosedFixture(insert, UUID.randomUUID().toString(), "foreign-terminal", "MERGED", 600);
            db.commit();
        }
        listing = get("/api/repositories/" + repository).path("_links").path("urn:magrathea-git:rel:pull-requests").path("href").asText();
        require(!listing.isBlank(), "Missing catalog relation");
    }

    private static void insertClosedFixture(java.sql.PreparedStatement statement, String repositoryId, String id,
            String status, long creationTime) throws Exception {
        statement.setString(1, repositoryId);
        statement.setString(2, id);
        statement.setString(3, "a".repeat(40));
        statement.setString(4, "b".repeat(40));
        statement.setString(5, "Review title " + id);
        statement.setString(6, status);
        statement.setLong(7, creationTime);
        statement.executeUpdate();
    }

    void seedSearchableTitles() throws Exception {
        try (var db = DriverManager.getConnection(jdbc); var title = db.prepareStatement("""
                UPDATE pull_request SET title='Édition %_ ' || pull_request_id WHERE repository_id=?
                """); var insert = db.prepareStatement("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                VALUES(?,?,'refs/heads/topic','refs/heads/main',?,?,?, ?,?)
                """); var grant = db.prepareStatement("INSERT INTO pull_request_view_permission VALUES(?,?,?,1)")) {
            db.setAutoCommit(false);
            title.setString(1, repository);
            title.executeUpdate();
            insertClosedFixture(insert, repository, "edition-wrong", "CLOSED", 680);
            insertClosedFixture(insert, repository, "hidden-open", "OPEN", 500);
            try (var labels = db.prepareStatement("""
                    UPDATE pull_request SET title=CASE pull_request_id
                        WHEN 'hidden-open' THEN 'Édition %_ hidden'
                        ELSE 'Édition xy' END
                    WHERE repository_id=? AND pull_request_id IN ('edition-wrong', 'hidden-open')
                    """)) {
                labels.setString(1, repository);
                labels.executeUpdate();
            }
            for (String id : List.of("open-review", "edition-wrong")) {
                grant.setString(1, repository);
                grant.setString(2, id);
                grant.setString(3, principal);
                grant.executeUpdate();
            }
            db.commit();
        }
    }

    void seedMergedReviews() throws Exception {
        seedTerminalReviews(104);
        seedSearchableTitles();
        try (var db = DriverManager.getConnection(jdbc);
                var insert = db.prepareStatement("""
                    INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                    VALUES(?,?,'refs/heads/topic','refs/heads/main',?,?,?, ?,?)
                    """); var grant = db.prepareStatement("INSERT INTO pull_request_view_permission VALUES(?,?,?,1)")) {
            insertClosedFixture(insert, repository, "hidden-merged", "MERGED", 600);
            insertClosedFixture(insert, repository, "unmatched-merged", "MERGED", 680);
            grant.setString(1, repository);
            grant.setString(2, "unmatched-merged");
            grant.setString(3, principal);
            grant.executeUpdate();
        }
    }

    void checkMergedPages() throws Exception {
        var link = get("/api/repositories/" + repository).path("_links").path("urn:magrathea-git:rel:merged-pull-requests");
        String merged = link.path("href").asText();
        require(merged.equals(listing + "?state=merged"), "Authorized detail must advertise the merged review collection");
        var first = get(merged);
        require(first.path("state").asText().equals("merged") && first.path("pullRequests").size() == 50
                        && first.path("pullRequests").get(0).path("pullRequestId").asText().equals("unmatched-merged"),
                "The merged collection must preserve stable visible order before paging");
        require(first.path("pullRequests").valueStream().allMatch(row -> row.path("status").asText().equals("MERGED"))
                        && !first.toString().contains("hidden-merged")
                        && !first.path("_links").has("urn:magrathea-git:rel:open-pull-request"),
                "The merged collection contains a hidden, open or closed-only row");
        String next = first.path("_links").path("next").path("href").asText();
        var tail = get(next);
        require(tail.path("pullRequests").size() == 3 && !tail.path("_links").has("next"), "Merged listing lost rows at the boundary");

        var search = get(searchHref("merged"));
        require(search.path("state").asText().equals("merged") && search.path("q").asText().equals(SEARCH_QUERY)
                        && search.path("pullRequests").size() == 50
                        && search.path("pullRequests").get(49).path("pullRequestId").asText().equals("archived-099")
                        && !search.toString().contains("unmatched-merged"), "Merged title search widened or truncated its scope");
        mergedNext = search.path("_links").path("next").path("href").asText();
        require(get(mergedNext).path("pullRequests").valueStream().map(row -> row.path("pullRequestId").asText()).toList()
                        .equals(List.of("archived-101", "archived-103")), "Merged title continuation returned different rows");
        for (String anchor : List.of("archived-002", "open-review", "hidden-merged", "foreign-terminal")) {
            var failure = steps.get(merged + "&cursor=" + anchor);
            require(failure.statusCode() == 404 && !failure.body().contains(anchor), "Merged lookup disclosed a foreign or nonmatching anchor");
        }
        require(steps.get(searchHref("merged") + "&cursor=unmatched-merged").statusCode() == 404,
                "Search accepted a merged review outside the submitted title");
    }

    void browseMergedPages() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + CLOSED_LOCATION + "/search/" + ENCODED_QUERY);
        browser.waitForExpression("!!document.querySelector('[data-merged-reviews]')", "Review list offers Merged");
        browser.keyboardActivate("document.querySelector('[data-merged-reviews]')", "Find the same title in Merged");
        browser.waitForExpression("location.hash.includes('/list/merged/search/') && document.querySelectorAll('.pull-request-entry').length === 50",
                "Merged selection keeps the submitted title");
        browser.keyboardActivate("document.querySelector('[data-review-next]')", "Continue Merged title results");
        awaitMergedWindow();
        browser.keyboardActivate("document.querySelector('[data-pull-request-id=archived-101]')", "Open the merged review");
        browser.waitForExpression("location.hash.endsWith('/pull-requests/archived-101')", "The visible row opens its review");
        browser.waitForText("Édition %_ archived-101");
        browser.back();
        awaitMergedWindow();
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            browser.reload();
            browser.waitForExpression("!!" + COLLECTION_RETRY + " && !document.querySelector('.pull-request-entry')",
                    "Busy Merged search clears previous rows");
        });
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the Merged title continuation");
        awaitMergedWindow();
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "Merged title search overflows on mobile");
    }

    private void awaitMergedWindow() {
        browser.waitForExpression("location.hash.endsWith('/pull-requests/list/merged/search/" + ENCODED_QUERY + "/after/archived-099')"
                        + " && document.querySelector('[data-review-search-query]')?.value === 'édition %_'"
                        + " && document.querySelectorAll('.pull-request-entry').length === 2",
                "Merged title search restores the selected window");
    }

    void revokeMergedAnchor() throws Exception {
        try (var db = DriverManager.getConnection(jdbc); var update = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id='archived-099'
                """)) {
            update.setString(1, repository);
            update.setString(2, principal);
            require(update.executeUpdate() == 1, "Revoke the merged continuation anchor");
        }
        require(steps.get(mergedNext).statusCode() == 404 && !get(searchHref("merged")).toString().contains("archived-099"),
                "Revoked merged anchor remained readable");
        revokeCollectionGrant();
        require(steps.get(searchHref("merged")).statusCode() == 403
                        && get(listing + "/archived-101").path("status").asText().equals("MERGED"),
                "Merged collection revocation must preserve individually viewable detail");
        browser.reload();
        browser.waitForExpression("location.hash.includes('/list/merged/search/')"
                        + " && !document.querySelector('.pull-request-entry, [data-review-next]')"
                        + " && document.body.textContent.includes('Pull requests unavailable')",
                "Current collection denial clears the merged title results");
    }

    void checkSearchPages() throws Exception {
        var affordance = get("/api/repositories/" + repository).path("_links").path("urn:magrathea-git:rel:search-pull-requests");
        require(affordance.path("templated").asBoolean() && affordance.path("href").asText().equals(listing + "{?state,q,cursor}"),
                "The repository does not advertise title search for its review collection");
        var open = get(searchHref("open"));
        require(open.path("state").asText().equals("open") && open.path("q").asText().equals(SEARCH_QUERY)
                && open.path("pullRequests").size() == 1
                && open.path("pullRequests").get(0).path("pullRequestId").asText().equals("open-review"),
                "Open search included hidden or terminal rows");
        require(open.path("_links").path("urn:magrathea-git:rel:open-pull-request").path("href").asText().equals(listing),
                "Open search lost the current review opening action");
        var closed = get(searchHref("closed"));
        require(closed.path("pullRequests").size() == 50 && closed.path("q").asText().equals(SEARCH_QUERY)
                && closed.path("pullRequests").get(49).path("pullRequestId").asText().equals(CLOSED_ANCHOR)
                && !closed.path("_links").has("urn:magrathea-git:rel:open-pull-request")
                && !closed.toString().contains("edition-wrong") && !closed.toString().contains("hidden-terminal"),
                "Closed search lost literal title matching or the stable visible first window");
        searchNext = closed.path("_links").path("next").path("href").asText();
        var second = get(searchNext);
        require(second.path("pullRequests").size() == 2 && second.path("page").path("after").asText().equals(CLOSED_ANCHOR)
                && second.path("pullRequests").get(0).path("pullRequestId").asText().equals("archived-051"),
                "Searched continuation has the wrong matching rows");
        for (String anchor : List.of("edition-wrong", "hidden-terminal", "foreign-terminal", "open-review")) {
            var response = steps.get(searchHref("closed") + "&cursor=" + anchor);
            require(response.statusCode() == 404 && !response.body().contains(anchor), "Search leaked an out-of-scope anchor");
        }
        require(steps.get(searchHref("open") + "&q=duplicate").statusCode() == 400
                && steps.get(listing + "?state=open&q=%20").statusCode() == 400, "Search accepted an ambiguous or blank title");
    }

    void browseSearchPages() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForExpression("!!document.querySelector('[data-review-search-query]')", "An admitted review list offers title search");
        browser.evaluate("document.querySelector('[data-review-search-query]').value='édition %_'");
        browser.keyboardActivate("document.querySelector('[data-review-search-submit]')", "Search Open by title");
        browser.waitForExpression("location.hash.endsWith('/list/open/search/" + ENCODED_QUERY + "')"
                + " && document.querySelector('.pull-request-entry')?.textContent === 'Édition %_ open-review'",
                "Open uses the submitted title and shows the matching review title");
        browser.keyboardActivate("document.querySelector('[data-closed-reviews]')", "Find the same title in Closed");
        browser.waitForExpression("document.querySelectorAll('.pull-request-entry').length === 50", "Closed matches title beyond its first window");
        browser.keyboardActivate("document.querySelector('[data-review-next]')", "Continue searching Closed");
        waitForSearchContinuation();
        browser.keyboardActivate("document.querySelector('[data-pull-request-id=archived-051]')", "Open a title result");
        browser.waitForText("Édition %_ archived-051");
        browser.back();
        waitForSearchContinuation();
        browser.reload();
        waitForSearchContinuation();
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            browser.reload();
            browser.waitForExpression("!!" + COLLECTION_RETRY + " && !document.querySelector('.pull-request-entry')",
                    "A busy search clears stale matches");
        });
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the same title search");
        waitForSearchContinuation();
        browser.waitForExpression("document.activeElement === document.querySelector('.pull-request-entry')",
                "Search retry restores focus to a recovered result");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")), "Search overflows on mobile");
    }

    private void waitForSearchContinuation() {
        browser.waitForExpression("location.hash.endsWith('" + SEARCH_SECOND_PAGE + "')"
                + " && document.querySelector('[data-review-search-query]')?.value === 'édition %_'"
                + " && document.querySelectorAll('.pull-request-entry').length === 2"
                + " && !!document.querySelector('.repository-tab[data-widget-id=pull-requests-navigation][data-widget-data-status=derived-live]')",
                "Search keeps its title, state and exact continuation");
    }

    void revokeSearchAnchor() throws Exception {
        try (var db = DriverManager.getConnection(jdbc); var update = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id=?
                """)) {
            update.setString(1, repository);
            update.setString(2, principal);
            update.setString(3, CLOSED_ANCHOR);
            require(update.executeUpdate() == 1, "Could not revoke the matching anchor grant");
        }
        require(steps.get(searchNext).statusCode() == 404 && !get(searchHref("closed")).toString().contains(CLOSED_ANCHOR),
                "A revoked title result remained visible or usable as a continuation");
    }

    private String searchHref(String state) { return listing + "?state=" + state + "&q=" + ENCODED_QUERY; }

    void checkClosedPages() throws Exception {
        closedListing = get("/api/repositories/" + repository).path("_links")
                .path("urn:magrathea-git:rel:closed-pull-requests").path("href").asText();
        require(!closedListing.isBlank(), "The repository does not advertise a closed review collection");
        var first = get(closedListing);
        var rows = first.path("pullRequests");
        require(repository.equals(first.path("repositoryId").asText()) && first.path("state").asText().equals("closed")
                && rows.size() == 50 && !first.path("_links").has("urn:magrathea-git:rel:open-pull-request"),
                "The closed page was unbounded or advertised an open write affordance");
        for (int index = 1; index <= 50; index++) {
            String id = index == 50 ? CLOSED_ANCHOR : String.format(Locale.ROOT, "archived-%03d", index);
            var row = rows.get(index - 1);
            require(row.path("pullRequestId").asText().equals(id) && row.path("title").asText().equals("Review title " + id)
                    && row.path("status").asText().equals(index % 2 == 0 ? "CLOSED" : "MERGED"),
                    "Closed rows are not the expected viewable reviews in stable order");
        }
        closedNext = first.path("_links").path("next").path("href").asText();
        var last = get(closedNext);
        require(last.path("page").path("after").asText().equals(CLOSED_ANCHOR) && !last.path("_links").has("next")
                && last.path("pullRequests").size() == 2 && last.path("pullRequests").get(0).path("pullRequestId").asText().equals("archived-051")
                && last.path("pullRequests").get(1).path("pullRequestId").asText().equals("archived-052"),
                "The closed continuation lost its scope, skipped a row or duplicated a review");
        for (String hidden : List.of("open-review", "hidden-terminal", "foreign-terminal")) {
            var response = steps.get(closedListing + "&cursor=" + hidden);
            require(response.statusCode() == 404 && !response.body().contains(hidden), "An out-of-scope closed cursor disclosed a review");
        }
        require(steps.get(closedListing + "&state=closed").statusCode() == 400
                && steps.get(closedListing + "&cursor=").statusCode() == 400
                && steps.get(listing + "?cursor=archived-051").statusCode() == 400,
                "An ambiguous or wrongly scoped closed cursor was accepted");
        var open = get(listing).path("pullRequests");
        require(open.size() == 1 && open.get(0).asText().equals("open-review"), "The existing open collection changed");
    }

    void browseClosedPages() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForExpression("!!document.querySelector('[data-closed-reviews]')", "The Open listing offers Closed");
        browser.keyboardActivate("document.querySelector('[data-closed-reviews]')", "Open the closed pull request list");
        browser.waitForExpression("location.hash.endsWith('" + CLOSED_LOCATION + "')"
                + " && document.querySelectorAll('.pull-request-entry').length === 50", "The first terminal review page");
        browser.keyboardActivate("document.querySelector('[data-review-next]')", "Open the remaining closed reviews");
        waitForClosedContinuation();
        browser.keyboardActivate("document.querySelector('[data-pull-request-id=archived-051]')", "Open the merged review");
        browser.waitForText("Review title archived-051");
        browser.back();
        waitForClosedContinuation();
        browser.reload();
        waitForClosedContinuation();
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= document.documentElement.clientWidth")),
                "The closed review page overflows at mobile width");
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            browser.reload();
            browser.waitForExpression("!!" + COLLECTION_RETRY + " && !document.querySelector('.pull-request-entry')",
                    "The busy closed store clears stale rows and advertises Try again");
        });
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the same closed review page");
        waitForClosedContinuation();
        browser.waitForExpression("document.activeElement === document.querySelector('.pull-request-entry')", "Focus returns to the recovered review");
    }

    private void waitForClosedContinuation() {
        browser.waitForExpression("location.hash.endsWith('" + CLOSED_SECOND_PAGE + "')"
                + " && document.querySelectorAll('.pull-request-entry').length === 2"
                + " && document.querySelector('[data-closed-reviews]')?.getAttribute('aria-current') === 'page'"
                + " && document.querySelector('.repository-tab[data-widget-id=pull-requests-navigation]')"
                + "?.getAttribute('data-widget-data-status') === 'derived-live'"
                + " && document.querySelector('[data-pull-request-id=archived-051]').closest('li').textContent.includes('Merged')",
                "The selected closed page distinguishes the merged review and retains its filter");
    }

    void revokeClosedGrants() throws Exception {
        try (var db = DriverManager.getConnection(jdbc); var view = db.prepareStatement("""
                UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=? AND pull_request_id=?
                """)) {
            view.setString(1, repository);
            view.setString(2, principal);
            view.setString(3, CLOSED_ANCHOR);
            require(view.executeUpdate() == 1, "Could not revoke the individual anchor grant");
        }
        require(steps.get(closedNext).statusCode() == 404 && !get(closedListing).toString().contains(CLOSED_ANCHOR),
                "A revoked review remained discoverable in Closed or as a cursor");
        revokeCollectionGrant();
        require(steps.get(closedListing).statusCode() == 403 && get(listing + "/archived-051").path("status").asText().equals("MERGED"),
                "Collection revocation did not respect the independent view grant");
        browser.reload();
        browser.waitForExpression("location.hash.endsWith('" + CLOSED_SECOND_PAGE + "')"
                + " && !document.querySelector('.pull-request-entry, [data-review-next], [data-review-page-retry]')"
                + " && document.body.textContent.includes('Pull requests unavailable')", "A revoked collection clears the closed page");
    }

    private void revokeCollectionGrant() throws Exception {
        try (var db = DriverManager.getConnection(jdbc); var collection = db.prepareStatement("""
                UPDATE pull_request_read_permission SET allowed=0 WHERE repository_id=? AND principal_id=?
                """)) {
            collection.setString(1, repository);
            collection.setString(2, principal);
            require(collection.executeUpdate() == 1, "Could not revoke the collection grant");
        }
    }

    void seed() throws Exception {
        try (var con = DriverManager.getConnection(jdbc); var insert = con.prepareStatement("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                VALUES(?,?,'refs/heads/topic','refs/heads/main',?,?,?, ?,?)
                """)) {
            con.setAutoCommit(false);
            for (int i = 54; i > 0; i--) {
                String id = i == 50 ? ANCHOR : String.format(Locale.ROOT,"%03d", i);
                insert.setString(1, repository);
                insert.setString(2, id);
                insert.setString(3, "a".repeat(40));
                insert.setString(4, "b".repeat(40));
                insert.setString(5, "Review title " + id);
                insert.setString(6, i == 54 ? "CLOSED" : "OPEN");
                insert.setLong(7, 700L);
                insert.executeUpdate();
            }
            insert.setString(1, UUID.randomUUID().toString());
            insert.setString(2, "foreign");
            insert.setString(6, "OPEN");
            insert.setLong(7, 1L);
            insert.executeUpdate();
            setGrants(con, true, true);
            con.commit();
        }
        var detail = get("/api/repositories/" + repository);
        listing = detail.path("_links").path("urn:magrathea-git:rel:pull-requests").path("href").asText();
        require(!listing.isBlank(), "Missing catalog relation");
    }

    void checkPages() throws Exception {
        var page = get(listing);
        require(repository.equals(page.path("repositoryId").asText()) && page.path("pullRequests").size() == 50,
                "First page is unbounded or belongs to another repository");
        var first = page.path("pullRequests");
        for (int i = 0; i < 49; i++) require(String.format(Locale.ROOT,"%03d", i+1).equals(first.get(i).asText()), "Unstable tied order");
        require(ANCHOR.equals(first.get(49).asText()) && page.path("page").path("truncated").asBoolean(), "Wrong last row");
        next = page.path("_links").path("next").path("href").asText();
        var last = get(next);
        require(last.path("page").path("after").asText().equals(ANCHOR) && !last.path("_links").has("next")
                && !last.path("page").path("truncated").asBoolean(), "Last page has an inconsistent cursor");
        var ids = new ArrayList<String>();
        last.path("pullRequests").forEach(node -> ids.add(node.asText()));
        require(ids.equals(List.of("051","052","053")), "Last page includes duplicates, closed or foreign reviews");
        require(steps.get(listing + "?after=foreign").statusCode() == 404, "A foreign review anchored a local listing");
        require(steps.get(listing + "?after=").statusCode() == 400, "Blank cursor accepted");
        var review = get(listing + "/052");
        require(review.path("title").asText().equals("Review title 052") && review.path("sourceTip").asText().equals("a".repeat(40))
                && review.path("targetTip").asText().equals("b".repeat(40)), "Review detail lost its context");
    }

    void checkBrowser() throws Exception {
        browser.setViewport(1440, 900, false);
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForExpression("document.querySelectorAll('.pull-request-entry').length === 50", "first review page");
        try (var con = DriverManager.getConnection(jdbc);
                var close = con.prepareStatement("UPDATE pull_request SET status='CLOSED' WHERE repository_id=? AND pull_request_id=?")) {
            close.setString(1, repository);
            close.setString(2, ANCHOR);
            require(close.executeUpdate() == 1, "Anchor fixture was absent");
        }
        browser.keyboardActivate("document.querySelector('[data-review-next]')", "Next review page");
        waitForLastPage();
        inspectReviewAndReturn();
        browser.setViewport(390, 844, true);
        browser.reload();
        waitForLastPage();
        inspectReviewAndReturn();
    }

    void checkBusyCollectionProblem() throws Exception {
        checkPages();
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            var response = steps.get(next);
            require(response.statusCode() == 503,
                    "A locked review collection did not return HTTP 503: " + response.statusCode());
            var problem = JsonMapper.builder().build().readTree(response.body());
            require(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                            && problem.path("type").asText().equals(COLLECTION_PROBLEM)
                            && problem.path("status").asInt() == 503
                            && !response.body().contains("SQLITE") && !response.body().contains("pull-requests.sqlite")
                            && !response.body().contains(repository) && !response.body().contains("\"052\""),
                    "The review collection failure did not provide a safe typed problem");
        });
    }

    void retryBusyCollection() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForExpression("document.querySelectorAll('.pull-request-entry').length === 50", "first review page");
        checkBusyBrowserRead(() -> browser.keyboardActivate("document.querySelector('[data-review-next]')",
                "Request the exact continuation while the store is busy"));
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the same review continuation");
        waitForLastPage();
        waitForCollectionResponse(checkpoint, 200);
        require(Boolean.TRUE.equals(browser.evaluate("!" + COLLECTION_RETRY)), "The recovered page retained a retry action");
    }

    void denyCollectionRetryAfterRevocation() throws Exception {
        checkBusyBrowserRead(browser::reload);
        try (var con = DriverManager.getConnection(jdbc)) {
            setGrants(con, false, true);
        }
        var revokedLinks = get("/api/repositories/" + repository).path("_links");
        require(!revokedLinks.has("urn:magrathea-git:rel:recover-pull-requests"),
                "A definitive list denial must not be presented as temporary recovery");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the continuation with a revoked listing grant");
        waitForCollectionResponse(checkpoint, 403);
        browser.waitForExpression("location.hash.endsWith('" + SECOND_PAGE + "') && !" + COLLECTION_RETRY
                + " && !document.querySelector('.pull-request-entry, [data-review-next], [data-review-first]')",
                "Current collection denial clears retry and review data");
        require(get(listing + "/052").path("pullRequestId").asText().equals("052"),
                "Collection revocation also removed the independent review view grant");
    }

    void checkInternalCollectionFailure() throws Exception {
        checkPages();
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForExpression("document.querySelectorAll('.pull-request-entry').length === 50", "First open review page");
        withMissingReviewTable(records -> showInternalCollectionFailure(records,
                () -> browser.keyboardActivate("document.querySelector('[data-review-next]')", "Open the advertised next page")));
    }

    void recoverInternalCollection() {
        var checkpoint = browser.markObservations();
        Object history = browser.evaluate("history.length");
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the failed open review continuation");
        waitForCollectionResponse(checkpoint, 200);
        waitForLastPage();
        browser.waitForExpression("!" + COLLECTION_REFERENCE + " && !" + COPY_REFERENCE
                        + " && document.activeElement === document.querySelector('.pull-request-entry')",
                "Recovery clears the reference and focuses the first result of the same page");
        require(history.equals(browser.evaluate("history.length")), "Collection retry changed browser history");
    }

    void denyInternalCollectionRetry() throws Exception {
        withMissingReviewTable(records -> showInternalCollectionFailure(records, browser::reload));
        try (var db = DriverManager.getConnection(jdbc)) { setGrants(db, false, true); }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(COLLECTION_RETRY, "Retry after the collection grant was withdrawn");
        waitForCollectionResponse(checkpoint, 403);
        browser.waitForExpression("location.hash.endsWith('" + SECOND_PAGE + "') && !" + COLLECTION_REFERENCE
                        + " && !" + COLLECTION_RETRY + " && !document.querySelector('.pull-request-entry, [data-review-next], [data-review-first]')",
                "Current denial clears the page and its operator reference");
        require(get(listing + "/052").path("pullRequestId").asText().equals("052"),
                "Collection revocation also removed the independent review view grant");
    }

    void checkFirstCollectionFailure() throws Exception {
        browser.setViewport(390, 844, true);
        browser.allowClipboard(origin.toString());
        browser.navigate("about:blank");
        firstCollectionOpening = browser.markObservations();
        String reference = failFirstCollection(() -> browser.navigate(firstCollectionLocation()));
        try {
            browser.keyboardActivate(COPY_REFERENCE, "Copy the first-page error reference after storage recovers");
        } finally {
            requireFirstCollectionRequests(firstCollectionOpening, 1);
        }
        browser.waitForExpression("document.querySelector('[data-review-collection-reference] .copy-status')?.textContent === 'Copied'",
                "copy confirmation for the first-page log reference");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")),
                "The reference from the initial HTTP 500 changed before keyboard retry");
    }

    void recoverFirstCollection() {
        var checkpoint = browser.markObservations();
        Object history = browser.evaluate("history.length");
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the first pull request page");
        waitForFirstCollectionResponse(checkpoint, 200);
        browser.waitForExpression("location.href === '" + firstCollectionLocation() + "'"
                        + " && document.querySelectorAll('.pull-request-entry').length === 50"
                        + " && document.activeElement === document.querySelector('.pull-request-entry')"
                        + " && !!document.querySelector('[data-review-next]') && !" + COLLECTION_REFERENCE,
                "the first page returns, clears the error and focuses its first result");
        require(history.equals(browser.evaluate("history.length")), "First-page retry changed browser history");
        requireFirstCollectionRequests(firstCollectionOpening, 2);
        requireFirstCollectionRequests(checkpoint, 1);
    }

    void denyFirstCollectionRetry() throws Exception {
        failFirstCollection(browser::reload);
        try (var db = DriverManager.getConnection(jdbc)) { setGrants(db, false, true); }
        var checkpoint = browser.markObservations();
        Object history = browser.evaluate("history.length");
        browser.keyboardActivate(COLLECTION_RETRY, "Retry the first page after list access is revoked");
        waitForFirstCollectionResponse(checkpoint, 403);
        browser.waitForExpression("location.href === '" + firstCollectionLocation() + "'"
                        + " && !" + COLLECTION_REFERENCE + " && !" + COLLECTION_RETRY
                        + " && !document.querySelector('.pull-request-entry, [data-review-next], [data-review-first]')",
                "current collection denial clears the first page and its operator reference");
        require(history.equals(browser.evaluate("history.length")), "Denied first-page retry changed browser history");
        requireFirstCollectionRequests(checkpoint, 1);
        require(get(listing + "/052").path("pullRequestId").asText().equals("052"),
                "Collection revocation also removed the independent review view grant");
    }

    private String failFirstCollection(Runnable open) throws Exception {
        var checkpoint = browser.markObservations();
        var reference = new java.util.concurrent.atomic.AtomicReference<String>();
        withMissingReviewTable(records -> {
            open.run();
            waitForFirstCollectionResponse(checkpoint, 500);
            browser.waitForExpression("!!" + COLLECTION_REFERENCE + " && !!" + COLLECTION_RETRY
                            + " && !document.querySelector('.pull-request-entry, [data-review-next]')",
                    "the first page displays the failure reference and Retry without showing review rows");
            requireFirstCollectionRequests(checkpoint, 1);
            reference.set(matchingReference(COLLECTION_REFERENCE, records));
        });
        return reference.get();
    }

    private String firstCollectionLocation() {
        return origin + "/#/repositories/" + repository + "/pull-requests";
    }

    private void waitForFirstCollectionResponse(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, int status) {
        String path = URI.create(listing).getRawPath();
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                        .anyMatch(response -> response.status() == status && path.equals(response.pathAndQuery())),
                "the first pull request page returns HTTP " + status),
                "No HTTP " + status + " for the advertised first pull request page " + path);
    }

    private void requireFirstCollectionRequests(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, int expected) {
        String path = URI.create(listing).getRawPath();
        var requests = browser.observationsSince(checkpoint).requests().stream()
                .filter(request -> path.equals(request.pathAndQuery())).toList();
        require(requests.size() == expected,
                "Expected " + expected + " first-page collection request(s) but observed " + requests.size()
                        + "; the browser must wait for explicit retry after a failure");
        require(requests.stream().allMatch(request -> "GET".equals(request.method()) && !request.authorizationPresent()),
                "First-page collection access must use the advertised no-login GET");
    }

    private void showInternalCollectionFailure(ListAppender<ILoggingEvent> records, Runnable request) {
        var checkpoint = browser.markObservations();
        request.run();
        waitForCollectionResponse(checkpoint, 500);
        browser.waitForText("Pull requests unavailable");
        matchingReference(COLLECTION_REFERENCE, records);
        require(Boolean.TRUE.equals(browser.evaluate("location.hash.endsWith('" + SECOND_PAGE + "') && !!" + COLLECTION_RETRY
                        + " && !!" + COPY_REFERENCE + " && !document.querySelector('.pull-request-entry, [data-review-next], [data-review-first],"
                        + " [data-review-setup], [data-widget-id=pull-requests-navigation] .repository-tab-state')"
                        + " && document.querySelector('[data-repository-read=pull-requests]').innerText.includes('server log')"
                        + " && !/SQLITE|unavailable_review_fixture/.test(document.querySelector('[data-repository-read=pull-requests]').innerText)")),
                "The operator panel must replace stale collection results and disclose only safe log guidance");
    }

    private void checkBusyBrowserRead(Runnable action) throws Exception {
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            var detail = get("/api/repositories/" + repository);
            require(!detail.has("reviewCollectionAccess"), "Busy admission must not be presented as a denial");
            var links = detail.path("_links");
            require(!links.has("urn:magrathea-git:rel:pull-requests"), "Busy admission must not assert a list grant");
            require(links.has("urn:magrathea-git:rel:recover-pull-requests"), "Busy admission must advertise recovery");
            var checkpoint = browser.markObservations();
            action.run();
            waitForCollectionResponse(checkpoint, 503);
            browser.waitForExpression("location.hash.endsWith('" + SECOND_PAGE + "') && !!" + COLLECTION_RETRY
                    + " && !document.querySelector('.pull-request-entry, [data-review-next], [data-review-first], [data-review-setup]')",
                    "Busy review collection replaces earlier data and offers one retry");
            require(Boolean.TRUE.equals(browser.evaluate(
                    "!document.querySelector('[data-widget-id=pull-requests-navigation] .repository-tab-state')")),
                    "The Pull requests tab repeated the status shown in the collection panel");
        });
    }

    private void waitForCollectionResponse(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, int status) {
        var target = URI.create(next);
        String path = target.getRawPath() + "?" + target.getRawQuery();
        require(browser.waitFor(() -> {
            var observations = browser.observationsSince(checkpoint);
            return observations.requests().stream().anyMatch(request -> path.equals(request.pathAndQuery()) && !request.authorizationPresent())
                    && observations.responses().stream().anyMatch(response -> response.status() == status && response.pathAndQuery().equals(path));
        },
                "The exact review continuation returns HTTP " + status),
                "No HTTP " + status + " for the advertised review continuation " + path);
    }

    private static final String COLLECTION_TAB = "document.querySelector('a[data-widget-id=pull-requests-navigation]')";
    private static final String SELECTED = "document.querySelector('.pull-request-entry[data-pull-request-id=\"052\"]')";
    private static final String DETAIL_RETRY = "document.querySelector('[data-review-detail-retry] button')";
    private static final String FAILURE_REFERENCE = "document.querySelector('[data-review-detail-reference] code')";
    private static final String COPY_REFERENCE = "document.querySelector('[data-copy=review-failure-reference]')";
    private static final String REVIEW_CONTENT = "document.querySelector('.pull-request-title, .pull-request-revisions, "
            + "[data-review-branches], [data-review-requirements], [data-review-evidence], [data-review-files], "
            + "[data-review-conversation], [data-review-compare], .pull-request-entry, [data-review-setup]')";
    private static final String CONVERSATION_LINK = "document.querySelector('[data-review-conversation]')";

    void checkBusyDetail() throws Exception {
        try (var db = DriverManager.getConnection(jdbc);
                var view = db.prepareStatement("INSERT OR REPLACE INTO pull_request_view_permission VALUES(?,'053',?,1)")) {
            setGrants(db, false, true);
            view.setString(1, repository);
            view.setString(2, principal);
            view.executeUpdate();
        }
        require(steps.get(listing).statusCode() == 403, "The individual review fixture can list the collection");
        browser.setViewport(1440, 900, false);
        holdResponse("/api/repositories/" + repository + "/refs");
        busyDetail(() -> browser.navigate(reviewLocation("052")));
        browser.waitForExpression("window.heldReviewResponseReady === true", "The independent Git ref response is held");
        browser.evaluate(DETAIL_RETRY + ".focus()");
        releaseResponse();
        browser.waitForExpression("document.querySelector('[data-widget-id=current-ref]')?.dataset.repositoryRef === 'refs/heads/main'",
                "Independent header refs update during the outage");
        require(Boolean.TRUE.equals(browser.evaluate("document.activeElement === " + DETAIL_RETRY)),
                "The independent ref response replaced the focused retry");
    }

    void retryBusyDetail() {
        var checkpoint = browser.markObservations();
        int first = browser.requests().size();
        var historyLength = browser.evaluate("history.length");
        browser.keyboardActivate(DETAIL_RETRY, "Retry review 052");
        waitForDetailResponse(checkpoint, "052", 200);
        checkWorkspace(first);
        require(historyLength.equals(browser.evaluate("history.length")), "Retry added a browser history entry");
        browser.waitForExpression("document.activeElement === document.querySelector('[data-review-workspace]')",
                "Focus returns to the recovered review workspace");
        require(browser.observationsSince(checkpoint).requests().stream().noneMatch(request ->
                request.pathAndQuery().equals("/api/repositories/" + repository + "/refs")),
                "Retry unnecessarily reread the independent Git refs");
    }

    void ignoreLateDetailRetry() throws Exception {
        busyDetail(browser::reload);
        holdResponse(URI.create(listing + "/052").getRawPath());
        browser.keyboardActivate(DETAIL_RETRY, "Start a retry for the earlier review");
        browser.waitForExpression("window.heldReviewResponseReady === true", "The authorized retry result is held");
        browser.navigate(reviewLocation("053"));
        browser.waitForText("Review title 053");
        browser.waitForText("This repository has no merge policy.");
        browser.evaluate(CONVERSATION_LINK + ".focus()");
        releaseResponse();
        require(Boolean.TRUE.equals(browser.evaluate("location.hash.endsWith('/pull-requests/053') && "
                + "document.querySelector('.pull-request-title').textContent === 'Review title 053'"
                + " && document.activeElement === " + CONVERSATION_LINK)),
                "Late retry replaced the newer review or moved its focus");
    }

    void denyDetailRetry() throws Exception {
        browser.setViewport(390, 844, true);
        busyDetail(() -> browser.navigate(reviewLocation("052")));
        try (var db = DriverManager.getConnection(jdbc)) { setGrants(db, false, false); }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(DETAIL_RETRY, "Retry the review after individual access was revoked");
        waitForDetailResponse(checkpoint, "052", 403);
        browser.waitForExpression("location.hash.endsWith('/pull-requests/052') && !" + DETAIL_RETRY
                + " && !" + REVIEW_CONTENT + " && document.querySelector('[data-review-workspace]').innerText.includes('do not have access')",
                "Current denial hides review data and actions");
        require(steps.get(listing + "/053").statusCode() == 200, "Revocation changed another review's view grant");
    }

    void checkInternalFailureReference() throws Exception {
        browser.setViewport(1440, 900, false);
        browser.allowClipboard(origin.toString());
        browser.navigate(reviewLocation("052"));
        browser.waitForText("Review title 052");
        require(Boolean.TRUE.equals(browser.evaluate("!" + FAILURE_REFERENCE)), "A successful review displayed an error reference");

        withMissingReviewTable(records -> {
            var checkpoint = browser.markObservations();
            browser.reload();
            waitForDetailResponse(checkpoint, "052", 500);
            browser.waitForText("Pull request unavailable");
            String first = readFailureReference(records);
            browser.keyboardActivate(COPY_REFERENCE, "Copy the displayed review error reference");
            browser.waitForExpression("document.querySelector('[data-review-detail-reference] .copy-status')?.textContent === 'Copied'",
                    "Copying the server reference was confirmed");
            require(first.equals(browser.evaluate("navigator.clipboard.readText()")), "Copy changed the server log reference");
            browser.setViewport(390, 844, true);
            checkpoint = browser.markObservations();
            browser.keyboardActivate(DETAIL_RETRY, "Retry the selected review while the unexpected failure persists");
            waitForDetailResponse(checkpoint, "052", 500);
            browser.waitForExpression(FAILURE_REFERENCE + "?.textContent !== '" + first + "' && !!" + FAILURE_REFERENCE
                            + " && document.activeElement === " + DETAIL_RETRY,
                    "The latest failure replaces the old reference and restores keyboard focus");
            require(!first.equals(readFailureReference(records)), "Two failed requests cannot share a reference");
        });
    }

    private void withMissingReviewTable(Consumer<ListAppender<ILoggingEvent>> operation) throws Exception {
        var logger = (Logger) LoggerFactory.getLogger("works.magrathea.git.web.experience.adapter.InternalFailureRecord");
        var records = new ListAppender<ILoggingEvent>();
        records.start();
        logger.addAppender(records);
        try (var db = DriverManager.getConnection(jdbc); var statement = db.createStatement()) {
            statement.execute("ALTER TABLE pull_request RENAME TO unavailable_review_fixture");
            try {
                operation.accept(records);
            } finally {
                statement.execute("ALTER TABLE unavailable_review_fixture RENAME TO pull_request");
            }
        } finally {
            logger.detachAppender(records);
            records.stop();
        }
    }

    private String readFailureReference(ListAppender<ILoggingEvent> records) {
        String reference = matchingReference(FAILURE_REFERENCE, records);
        require(Boolean.TRUE.equals(browser.evaluate("(() => { const view = document.querySelector('[data-review-workspace]');"
                        + " return view.innerText.includes('server log') && !/SQLITE|unavailable_review_fixture|Review title/.test(view.innerText)"
                        + " && !" + REVIEW_CONTENT + " && location.hash.endsWith('/pull-requests/052'); })()")),
                "The failed review must supply operator help without stale review content or internal diagnostics");
        return reference;
    }

    private String matchingReference(String selector, ListAppender<ILoggingEvent> records) {
        require(Boolean.TRUE.equals(browser.evaluate("!!" + selector)), "The unexpected read failure must offer an operator reference");
        String reference = (String) browser.evaluate(selector + ".textContent");
        require(reference.matches("urn:uuid:[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}"),
                "The operator reference must be an opaque canonical UUID URN");
        long matches = records.list.stream().map(ILoggingEvent::getFormattedMessage)
                .filter(message -> message.startsWith("Sanitized internal problem instance=" + reference + " failure="))
                .count();
        require(matches == 1, "The visible reference must match exactly one real server log record");
        return reference;
    }

    void recoverInternalFailure() {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(DETAIL_RETRY, "Restore the same review after the server recovers");
        waitForDetailResponse(checkpoint, "052", 200);
        browser.waitForExpression("document.querySelector('.pull-request-title')?.textContent === 'Review title 052'"
                        + " && document.activeElement === document.querySelector('[data-review-workspace]')"
                        + " && !" + FAILURE_REFERENCE + " && !" + COPY_REFERENCE,
                "Recovery replaces the reference with the same review and returns keyboard focus");
    }

    void checkUncorrelatedOutcomes() throws Exception {
        busyDetail(browser::reload);
        require(Boolean.TRUE.equals(browser.evaluate("!" + FAILURE_REFERENCE + " && !" + COPY_REFERENCE)),
                "A known transient review failure must keep the retry and omit the operator reference");
        try (var db = DriverManager.getConnection(jdbc)) { setGrants(db, false, false); }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(DETAIL_RETRY, "Retry after the review's view grant is withdrawn");
        waitForDetailResponse(checkpoint, "052", 403);
        browser.waitForExpression("!" + FAILURE_REFERENCE + " && !" + COPY_REFERENCE + " && !" + REVIEW_CONTENT
                        + " && document.querySelector('[data-review-workspace]').innerText.includes('do not have access')",
                "Denied reviews must conceal the reference together with the review content");
    }

    private String reviewLocation(String id) {
        return origin + "/#/repositories/" + repository + "/pull-requests/" + id;
    }

    private void busyDetail(Runnable open) throws Exception {
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            var checkpoint = browser.markObservations();
            open.run();
            waitForDetailResponse(checkpoint, "052", 503);
            browser.waitForText("Pull request unavailable");
            require(Boolean.TRUE.equals(browser.evaluate("location.hash.endsWith('/pull-requests/052') && !!" + DETAIL_RETRY
                    + " && !" + REVIEW_CONTENT + " && !document.querySelector('.repository-tab-state')")),
                    "The unavailable review did not offer a retry for the selected page or displayed stale content");
        });
    }

    private void waitForDetailResponse(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, String id, int status) {
        String path = URI.create(listing + "/" + id).getRawPath();
        require(browser.waitFor(() -> {
            var observed = browser.observationsSince(checkpoint);
            return observed.requests().stream().anyMatch(request -> path.equals(request.pathAndQuery()) && !request.authorizationPresent())
                    && observed.responses().stream().anyMatch(response -> path.equals(response.pathAndQuery()) && response.status() == status);
        }, "The selected no-login review returns HTTP " + status), "No matching response for " + path);
    }

    private void holdResponse(String path) {
        browser.evaluate("""
                (() => {
                  window.heldReviewResponseReady = false;
                  window.heldReviewResponseReleased = false;
                  const read = Response.prototype.json;
                  const gate = new Promise(resolve => window.releaseHeldReviewResponse = resolve);
                  Response.prototype.json = async function (...args) {
                    const value = await read.apply(this, args);
                    if (this.ok && new URL(this.url).pathname === '%s') {
                      Response.prototype.json = read;
                      window.heldReviewResponseReady = true;
                      await gate;
                      setTimeout(() => window.heldReviewResponseReleased = true, 0);
                    }
                    return value;
                  };
                })()
                """.formatted(path));
    }

    private void releaseResponse() {
        browser.evaluate("window.releaseHeldReviewResponse()");
        browser.waitForExpression("window.heldReviewResponseReleased === true", "The held response settled");
    }

    void directWorkspace() {
        browser.setViewport(1440, 900, false);
        browser.navigate("about:blank");
        browser.waitForExpression("location.href === 'about:blank'", "previous repository document unloaded");
        int first = browser.requests().size();
        browser.navigateWithStartupScript(origin + "/#/repositories/" + repository + "/pull-requests/052", """
                (() => {
                  const read = Response.prototype.json;
                  const released = new Promise(resolve => window.releaseReviewRefs = resolve);
                  Response.prototype.json = async function (...args) {
                    const value = await read.apply(this, args);
                    if (new URL(this.url).pathname.endsWith('/refs')) {
                      Response.prototype.json = read;
                      await released;
                    }
                    return value;
                  };
                })()
                """);
        checkWorkspace(first);
    }

    void finishHeader() {
        String toggle = "document.querySelector('[data-review-evidence] > summary')";
        browser.keyboardActivate(toggle, "Open review status while the repository ref is loading");
        browser.waitForExpression("document.querySelector('[data-review-evidence]').open", "Expanded review status");
        browser.evaluate("window.releaseReviewRefs()");
        browser.waitForExpression("document.querySelector('[data-widget-id=current-ref]')?.dataset.repositoryRef === 'refs/heads/main'",
                "Current repository ref");
        require(Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-review-evidence]').open && document.activeElement === " + toggle)),
                "The late ref response discarded the open review status or keyboard focus");
    }

    private void checkWorkspace(int first) {
        browser.waitForText("Review title 052");
        require(Boolean.TRUE.equals(browser.evaluate("""
                !document.querySelector('.pull-request-list, [data-review-setup], [data-review-next], [data-new-review]')
                    && !document.querySelector('.repository-sidebar')
                """)), "The individual review still renders collection or overview content");
        browser.waitForText("This repository has no merge policy.");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const section = document.querySelector('[data-review-workspace]');
                  const heading = section?.querySelector('h2');
                  const summary = section?.querySelector('[data-review-requirements]');
                  return heading?.textContent.includes('Review title 052') && section.innerText.includes('OPEN')
                      && heading.getBoundingClientRect().top >= 0 && summary?.getBoundingClientRect().bottom <= innerHeight
                      && summary.getBoundingClientRect().right <= innerWidth
                      && !document.querySelector('[data-review-evidence]').open;
                })()
                """)), "The review title and requirements must be visible on arrival");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const workspace = document.querySelector('[data-review-workspace]');
                  const branches = workspace.querySelector('[data-review-branches]');
                  const identity = workspace.querySelector('.pull-request-detail-heading');
                  const requirements = workspace.querySelector('[data-review-requirements]');
                  const codes = Array.from(branches?.querySelectorAll('code') ?? [], el => el.textContent);
                  return codes.join('|') === 'topic|main' && branches.innerText.includes('into')
                    && branches.getBoundingClientRect().bottom <= requirements.getBoundingClientRect().top
                    && branches.getBoundingClientRect().top >= 0 && branches.getBoundingClientRect().right <= innerWidth
                    && identity?.textContent === 'PR 052' && Boolean(requirements.compareDocumentPosition(identity) & Node.DOCUMENT_POSITION_FOLLOWING)
                    && document.documentElement.scrollWidth <= innerWidth;
                })()
                """)), "The review must show the source and destination before requirements and retain its full ID in the details");
        var api = "/api/repositories/" + repository + "/";
        var all = browser.requests();
        var paths = all.subList(first, all.size()).stream().map(ReqWeb003CdpBrowser.BrowserRequest::pathAndQuery)
                .map(path -> path.split("[?]", 2)[0]).toList();
        require(paths.contains(api + "pull-requests/052"), "The browser never loaded the selected review");
        require(("#/repositories/" + repository + "/pull-requests").equals(browser.evaluate(COLLECTION_TAB + "?.getAttribute('href')")),
                "The parent tab lacks the canonical first-page URL");
        for (var suffix : List.of("pull-requests", "tree", "commits", "file", "statistics", "languages")) {
            require(!paths.contains(api + suffix), "Individual review unnecessarily requested " + suffix);
        }
    }

    void workspaceHistory() {
        browser.keyboardActivate(COLLECTION_TAB, "Open the collection from the selected review");
        browser.waitForExpression("document.querySelectorAll('.pull-request-entry').length === 50", "First review page");
        browser.keyboardActivate("document.querySelector('[data-review-next]')", "Continue the review collection");
        waitForLastPage();
        browser.keyboardActivate(SELECTED, "Open the selected review from the second page");
        browser.waitForText("Review title 052");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.pull-request-entry')")),
                "Second page leaked into the review workspace");
        browser.back();
        waitForLastPage();
        int start = browser.requests().size();
        browser.forward();
        checkWorkspace(start);
    }

    void individualAccess() throws Exception {
        try (var db = DriverManager.getConnection(jdbc)) { setGrants(db, false, true); }
        browser.setViewport(390, 844, true);
        int start = browser.requests().size();
        browser.reload();
        checkWorkspace(start);
        browser.keyboardActivate(COLLECTION_TAB, "Check current collection access");
        browser.waitForText("Pull requests unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.pull-request-entry, [data-review-workspace]')")),
                "Denied collection retained review content");
        browser.back();
        browser.waitForText("Review title 052");
    }

    void revokeWorkspace() throws Exception {
        try (var db = DriverManager.getConnection(jdbc)) { setGrants(db, false, false); }
        browser.reload();
        browser.waitForText("Pull request unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("""
                !document.querySelector('[data-review-requirements], [data-review-conversation], [data-review-files], .pull-request-entry')
                    && !document.body.innerText.includes('Review title 052') && !document.querySelector('[data-review-setup]')
                """)), "Denied detail retained a review or collection action");
    }

    private void inspectReviewAndReturn() {
        browser.keyboardActivate("document.querySelector('.pull-request-entry[data-pull-request-id=\"052\"]')", "Open review 052");
        browser.waitForText("Review title 052");
        var rendered = browser.evaluate("""
                Array.from(document.querySelectorAll('.pull-request-revisions > div'), row => {
                    const label = row.querySelector('dt');
                    const values = row.querySelectorAll('dd code');
                    return [label?.innerText, ...Array.from(values, value => value.innerText)];
                })
                """);
        require(List.of(List.of("Source", "refs/heads/topic", "a".repeat(40)),
                List.of("Target", "refs/heads/main", "b".repeat(40))).equals(rendered),
                "Review detail must show each ref together with its recorded tip, got " + rendered);
        require(Boolean.TRUE.equals(browser.evaluate("""
                Array.from(document.querySelectorAll('.pull-request-revisions code')).every(element => {
                    const rect = element.getBoundingClientRect();
                    return rect.width > 0 && rect.left >= 0 && rect.right <= innerWidth;
                })
                """)), "A review ref or recorded tip overflows the viewport");
        browser.back();
        waitForLastPage();
    }

    private void waitForLastPage() {
        browser.waitForExpression("location.hash.endsWith('" + SECOND_PAGE + "') && "
                + "Array.from(document.querySelectorAll('.pull-request-entry'),e=>e.dataset.pullRequestId).join(',') === '051,052,053'"
                + " && !document.querySelector('[data-review-next]')", "last review page");
    }

    void checkReviewGrants() throws Exception {
        try (var con = DriverManager.getConnection(jdbc)) {
            setGrants(con, true, false);
            require(steps.get(listing + "/052").statusCode() == 403 && get(next).path("pullRequests").size() == 3,
                    "View revocation did not preserve the independent list grant");
            setGrants(con, false, true);
            require(steps.get(next).statusCode() == 403 && get(listing + "/052").path("pullRequestId").asText().equals("052"),
                    "List revocation did not preserve the independent view grant");
            browser.reload();
            browser.waitForText("Pull requests unavailable");
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.pull-request-entry')")), "Denied reviews remained visible");
            setGrants(con, true, true);
        }
    }

    void checkEmptiedPage() throws Exception {
        try (var con = DriverManager.getConnection(jdbc); var update = con.prepareStatement("""
                UPDATE pull_request SET status=? WHERE repository_id=? AND pull_request_id IN ('051','052','053')
                """)) {
            update.setString(1, "CLOSED");
            update.setString(2, repository);
            require(update.executeUpdate() == 3, "Missing final-page reviews");
            browser.reload();
            browser.waitForText("No more open pull requests");
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.pull-request-entry') && !document.querySelector('[data-review-next]')")),
                    "An exhausted continuation retained reviews or another page");
            browser.keyboardActivate("document.querySelector('[data-review-first]')", "First review page");
            browser.waitForExpression("location.hash.endsWith('/pull-requests') && document.querySelectorAll('.pull-request-entry').length === 49",
                    "remaining first-page reviews");
            update.setString(1, "OPEN");
            update.executeUpdate();
        }
    }

    void restorePreviousSchema() throws Exception {
        // The only schema addition for paging is this index. The stopped fixture keeps its original rows and grants.
        try (var con = DriverManager.getConnection(jdbc); var statement = con.createStatement()) {
            statement.executeUpdate("DROP INDEX pull_request_open_page");
        }
    }

    void checkUpgraded() throws Exception {
        require(get(next).path("pullRequests").size() == 3 && get(listing + "/052").path("title").asText().equals("Review title 052"),
                "Restart changed stored reviews, the closed anchor or its grants");
        try (var con = DriverManager.getConnection(jdbc); var statement = con.prepareStatement("""
                EXPLAIN QUERY PLAN SELECT pull_request_id FROM pull_request WHERE repository_id=? AND status='OPEN'
                AND (created_at, pull_request_id) > (?, ?) ORDER BY created_at, pull_request_id LIMIT 51
                """)) {
            statement.setString(1, repository);
            statement.setLong(2, 700L);
            statement.setString(3, ANCHOR);
            var plan = new StringBuilder();
            try (var rows = statement.executeQuery()) {
                while (rows.next()) plan.append(rows.getString("detail"));
            }
            require(plan.toString().contains("pull_request_open_page") && !plan.toString().contains("TEMP B-TREE"),
                    "SQLite did not seek and order through the migrated index: " + plan);
        }
    }

    void checkCatalogRevocation() throws Exception {
        for (String url : List.of(next, listing + "/052")) {
            var response = steps.get(url);
            require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains("Review title")
                    && !response.body().contains("canonicalPath"), "Catalog revocation disclosed a review");
        }
    }

    private void setGrants(Connection con, boolean read, boolean view) throws Exception {
        try (var list = con.prepareStatement("INSERT OR REPLACE INTO pull_request_read_permission VALUES(?,?,?)");
                var detail = con.prepareStatement("INSERT OR REPLACE INTO pull_request_view_permission VALUES(?,'052',?,?)")) {
            list.setString(1, repository);
            list.setString(2, principal);
            list.setBoolean(3, read);
            list.executeUpdate();
            detail.setString(1, repository);
            detail.setString(2, principal);
            detail.setBoolean(3, view);
            detail.executeUpdate();
        }
    }

    private JsonNode get(String url) throws Exception {
        var response = steps.get(url);
        require(response.statusCode() == 200, "Unexpected HTTP " + response.statusCode() + " at " + url);
        return JsonMapper.builder().build().readTree(response.body());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
