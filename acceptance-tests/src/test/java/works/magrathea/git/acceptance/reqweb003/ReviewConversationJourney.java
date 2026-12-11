package works.magrathea.git.acceptance.reqweb003;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.net.URI;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class ReviewConversationJourney {
    private static final String REVIEW = "52 +&";
    private static final String ENCODED = "52%20%2B%26";
    private static final long START = 9_007_199_254_740_993L;
    private static final String REL = "urn:magrathea-git:rel:conversation";
    private static final String BUSY_PROBLEM = "urn:magrathea-git:problem:review-read-unavailable";
    private static final String RETRY = "document.querySelector('[data-conversation-retry] button')";
    private static final String REFERENCE = "document.querySelector('[data-conversation-error-reference] code')";
    private static final String COMMENT_DATA = "document.querySelector('.review-comments, [data-next-comments], "
            + ".review-conversation nav, .review-comment-form')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final String jdbc;
    private final String repo;
    private final String principal;
    private final URI origin;
    private String detail;
    private String conversation;
    private String next;
    private String failedLocation;

    ReviewConversationJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path database,
            String repo, String principal, URI origin) {
        this.steps = steps;
        this.browser = browser;
        this.jdbc = "jdbc:sqlite:" + database;
        this.repo = repo;
        this.principal = principal;
        this.origin = origin;
    }

    static String insertGovernedFixture(Path catalog, String sibling, String principal) throws Exception {
        var repository = UUID.randomUUID().toString();
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + catalog)) {
            db.setAutoCommit(false);
            try (var row = db.prepareStatement("""
                    INSERT INTO namespace_repository_catalog(repository_id,parent_group_id,repository_name,repository_kind,repository_state)
                    SELECT ?,parent_group_id,'conversation-review','GOVERNED','READY'
                    FROM namespace_repository_catalog WHERE repository_id=?
                    """); var grant = db.prepareStatement("""
                    INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission)
                    VALUES(?,?,'REPOSITORY_READ')
                    """)) {
                row.setString(1, repository);
                row.setString(2, sibling);
                require(row.executeUpdate() == 1, "The governed conversation's catalog parent is absent");
                grant.setString(1, principal);
                grant.setString(2, repository);
                require(grant.executeUpdate() == 1, "The governed conversation's catalog grant is absent");
            }
            db.commit();
        }
        return repository;
    }

    void seed() throws Exception {
        var repositoryDetail = get("/api/repositories/" + repo);
        require(!repositoryDetail.path("_links").has("urn:magrathea-git:rel:pull-requests"),
                "A denied collection must not be advertised");
        String collection = "/api/repositories/" + repo + "/pull-requests";
        detail = collection + "/" + ENCODED;
        require(steps.get(collection).statusCode() == 403, "Unexpected list grant");
        try (var con = DriverManager.getConnection(jdbc)) {
            con.setAutoCommit(false);
            var foreign = UUID.randomUUID().toString();
            for (var pair : List.of(List.of(repo, REVIEW), List.of(repo, "empty"), List.of(repo, "other"), List.of(foreign, REVIEW))) {
                try (var row = con.prepareStatement("""
                        INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                        VALUES(?,?,'source','target','a','b','Conversation fixture','CLOSED',1)
                        """)) {
                    row.setString(1, pair.getFirst());
                    row.setString(2, pair.getLast());
                    row.executeUpdate();
                }
            }
            for (int i = 26; i >= 0; i--) comment(con, repo, REVIEW, START + i, "author-" + i, body(i));
            comment(con, repo, "other", START + 30, "other", "Other review only");
            comment(con, foreign, REVIEW, START + 31, "foreign", "Foreign review only");
            grant(con, REVIEW, true);
            grant(con, "empty", true);
            con.commit();
        }
    }

    private static String body(int i) { return i == 0 ? "Please keep <b>these words</b>\non two lines." : "Comment " + i; }

    void checkIndividualTemplate() throws Exception {
        var links = get("/api/repositories/" + repo).path("_links");
        require(!links.has("urn:magrathea-git:rel:pull-requests"), "The list remains unadvertised");
        var template = links.path("urn:magrathea-git:rel:pull-request-detail");
        require(template.path("templated").asBoolean(false), "Individual review link must be templated");
        require(template.path("href").asText().equals(origin + "/api/repositories/" + repo
                + "/pull-requests{/pullRequestId}"), "Individual review template differs from its repository scope");
    }

    private static void comment(Connection con, String repository, String review, long id, String author, String body) throws Exception {
        try (var row = con.prepareStatement("INSERT INTO pull_request_comment(repository_id,pull_request_id,comment_id,author_id,body,created_at) VALUES(?,?,?,?,?,?)")) {
            row.setString(1, repository);
            row.setString(2, review);
            row.setLong(3, id);
            row.setString(4, author);
            row.setString(5, body);
            row.setLong(6, 700L);
            row.executeUpdate();
        }
    }

    private void grant(Connection con, String review, boolean allowed) throws Exception {
        try (var row = con.prepareStatement("INSERT OR REPLACE INTO pull_request_view_permission VALUES(?,?,?,?)")) {
            row.setString(1, repo);
            row.setString(2, review);
            row.setString(3, principal);
            row.setBoolean(4, allowed);
            row.executeUpdate();
        }
    }

    void checkPage() throws Exception {
        var review = get(detail);
        conversation = review.path("_links").path(REL).path("href").asText();
        require(!conversation.isBlank(), "Authorized review detail has no conversation link");
        var page = get(conversation);
        require(repo.equals(page.path("repositoryId").asText()) && REVIEW.equals(page.path("pullRequestId").asText()),
                "Mismatched conversation identity");
        var comments = page.path("comments");
        require(comments.size() == 25 && !page.has("after"), "Unexpected initial comment page");
        for (int i = 0; i < 25; i++) checkComment(comments.get(i), i);
        next = page.path("_links").path("next").path("href").asText();
        var last = get(next);
        require(last.path("comments").size() == 2 && !last.path("_links").has("next")
                && Long.toString(START + 24).equals(last.path("after").asText()), "Unstable final comment page");
        checkComment(last.path("comments").get(0), 25);
        checkComment(last.path("comments").get(1), 26);
    }

    private static void checkComment(JsonNode comment, int i) {
        require(comment.path("id").isString() && Long.toString(START + i).equals(comment.path("id").asText())
                && ("author-" + i).equals(comment.path("authorId").asText()) && body(i).equals(comment.path("body").asText())
                && Instant.ofEpochMilli(700).equals(Instant.parse(comment.path("createdAt").asText())), "Comment fields diverged at " + i);
    }

    void checkBusyPage() throws Exception {
        checkPage();
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> assertBusyProblem(next));
        browser.setViewport(1440, 900, false);
        browser.navigate(origin + "/#/repositories/" + repo + "/reviews/" + ENCODED + "/conversation");
        browser.waitForExpression("document.querySelectorAll('[data-comment-id]').length === 25", "First conversation page");
        String detailPath = URI.create(detail).getRawPath();
        browser.evaluate("""
                (() => {
                  const read = Response.prototype.json;
                  const gate = new Promise(resolve => window.releaseConversationDetail = resolve);
                  Response.prototype.json = async function (...args) {
                    const data = await read.apply(this, args);
                    if (this.ok && new URL(this.url).pathname === '%s') {
                      Response.prototype.json = read;
                      window.conversationDetailReady = true;
                      await gate;
                    }
                    return data;
                  };
                })()
                """.formatted(detailPath));
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('[data-next-comments]')", "Open the next comment page");
        browser.waitForExpression("window.conversationDetailReady === true && !" + COMMENT_DATA,
                "The exact continuation clears the earlier page while awaiting the review");
        failedLocation = (String) browser.evaluate("location.hash");
        require(failedLocation.endsWith("/after/" + (START + 24)), "The browser did not retain the exact cursor");
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            browser.evaluate("window.releaseConversationDetail()");
            waitForResponse(checkpoint, next, 503);
            waitForBusyView();
        });
    }

    void retryBusyPage() {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry the selected conversation page");
        waitForResponse(checkpoint, next, 200);
        waitForLastPage();
        browser.waitForExpression("location.hash === '" + failedLocation + "' && !" + RETRY
                + " && document.querySelector('.review-conversation') === document.activeElement"
                + " && document.querySelectorAll('[data-comment-id]')[1].dataset.commentId === '" + (START + 26) + "'",
                "The same continuation restores both comment IDs and keyboard focus");
    }

    void showInternalFailure() throws Exception {
        checkPage();
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repo + "/reviews/" + ENCODED + "/conversation");
        browser.waitForExpression("document.querySelectorAll('[data-comment-id]').length === 25", "First conversation page");
        checkInternalResponse("pull_request_comment", next,
                () -> browser.keyboardActivate("document.querySelector('[data-next-comments]')", "Open the exact next comments page"));
        failedLocation = (String) browser.evaluate("location.hash");
        require(failedLocation.endsWith("/after/" + (START + 24)), "The failure changed the conversation cursor");
    }

    void recoverInternalFailure() {
        retryBusyPage();
        require(Boolean.TRUE.equals(browser.evaluate("!" + REFERENCE)), "The recovered comments retained an error reference");
    }

    void denyInternalRetry() throws Exception {
        checkInternalResponse("pull_request", detail, browser::reload);
        try (var connection = DriverManager.getConnection(jdbc)) {
            grant(connection, REVIEW, false);
        }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry the conversation after individual access was withdrawn");
        waitForResponse(checkpoint, detail, 403);
        browser.waitForExpression("location.hash === '" + failedLocation + "' && !" + RETRY + " && !" + REFERENCE + " && !" + COMMENT_DATA
                + " && document.querySelector('.review-conversation').innerText.includes('do not have access')",
                "Current denial clears the operator reference, retry and comments");
        require(browser.observationsSince(checkpoint).requests().stream().noneMatch(request -> request.pathAndQuery().contains("/conversation")),
                "The browser followed a comment link after current review admission failed");
    }

    private void checkInternalResponse(String table, String href, Runnable open) throws Exception {
        var logger = (Logger) LoggerFactory.getLogger("works.magrathea.git.web.experience.adapter.InternalFailureRecord");
        var captured = new ListAppender<ILoggingEvent>();
        captured.start();
        logger.addAppender(captured);
        try (var db = DriverManager.getConnection(jdbc); var sql = db.createStatement()) {
            sql.execute("ALTER TABLE " + table + " RENAME TO unavailable_conversation_fixture");
            try {
                var checkpoint = browser.markObservations();
                open.run();
                waitForResponse(checkpoint, href, 500);
                browser.waitForText("Conversation unavailable");
                require(Boolean.TRUE.equals(browser.evaluate("!!" + REFERENCE)), "The failed conversation must show an operator reference");
                var reference = (String) browser.evaluate(REFERENCE + ".textContent");
                require(reference.matches("urn:uuid:[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}"), "Invalid operator reference");
                long matches = captured.list.stream().map(ILoggingEvent::getFormattedMessage)
                        .filter(message -> message.startsWith("Sanitized internal problem instance=" + reference + " failure="))
                        .count();
                require(matches == 1, "The visible reference must match exactly one server record for the failed resource");
                require(Boolean.TRUE.equals(browser.evaluate("!!" + RETRY + " && !" + COMMENT_DATA
                                + " && document.querySelector('.review-conversation').innerText.includes('server log')"
                                + " && !/SQLITE|unavailable_conversation_fixture/.test(document.querySelector('.review-conversation').innerText)")),
                        "The failed conversation must replace old comments with safe log guidance and a retry");
            } finally {
                sql.execute("ALTER TABLE unavailable_conversation_fixture RENAME TO " + table);
            }
        } finally {
            logger.detachAppender(captured);
            captured.stop();
        }
    }

    void checkBusyReviewerAdmission() throws Exception {
        try (var connection = DriverManager.getConnection(jdbc);
                var review = connection.prepareStatement("UPDATE pull_request SET status='OPEN' WHERE repository_id=? AND pull_request_id=?")) {
            review.setString(1, repo);
            review.setString(2, REVIEW);
            require(review.executeUpdate() == 1, "The open review fixture is absent");
        }
        require("OPEN".equals(get(detail).path("status").asText()), "The review did not become open");
        ReviewStoreLock.duringWriteReservation(jdbc, () -> {
            require(get(next).path("comments").size() == 2, "The reservation also prevented the ordinary conversation read");
            var checkpoint = browser.markObservations();
            browser.reload();
            waitForResponse(checkpoint, detail, 503);
            waitForBusyView();
        });
        retryBusyPage();
    }

    void denyRetryAfterRevocation() throws Exception {
        browser.setViewport(390, 844, true);
        ReviewStoreLock.duringExclusiveRead(jdbc, () -> {
            var checkpoint = browser.markObservations();
            browser.reload();
            waitForResponse(checkpoint, detail, 503);
            waitForBusyView();
        });
        try (var connection = DriverManager.getConnection(jdbc)) {
            grant(connection, REVIEW, false);
        }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry after individual review access was revoked");
        waitForResponse(checkpoint, detail, 403);
        browser.waitForExpression("location.hash === '" + failedLocation + "' && !" + RETRY + " && !" + COMMENT_DATA
                + " && document.querySelector('.review-conversation').textContent.includes('do not have access')",
                "Current denial clears the retry action and all comment data");
        require(steps.get(next).statusCode() == 403, "The continuation read ignored the revoked individual grant");
    }

    private void assertBusyProblem(String href) throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == 503, "A locked conversation returned HTTP " + response.statusCode());
        var body = response.body();
        var problem = JsonMapper.builder().build().readTree(body);
        require(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                && BUSY_PROBLEM.equals(problem.path("type").asText()) && problem.path("status").asInt() == 503
                && !body.contains("SQLITE") && !body.contains("pull-requests.sqlite") && !body.contains(repo)
                && !body.contains("Comment 25") && !body.contains(Long.toString(START + 24)),
                "A temporary conversation failure disclosed internal data or lacked its public type");
    }

    private void waitForBusyView() {
        browser.waitForExpression("location.hash === '" + failedLocation + "' && !!" + RETRY + " && !" + COMMENT_DATA
                + " && document.querySelector('.review-conversation').textContent.includes('temporarily busy')",
                "The busy conversation retains its route and replaces stale content with a retry");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-tab-state')")),
                "The conversation failure also labelled unrequested repository tabs unavailable");
    }

    private void waitForResponse(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, String href, int status) {
        var uri = URI.create(href);
        String path = uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                .anyMatch(response -> response.status() == status && path.equals(response.pathAndQuery())),
                "The exact review resource returns HTTP " + status), "No HTTP " + status + " for " + path);
    }

    void checkBrowser() {
        browser.setViewport(1440, 900, false);
        browser.navigate(origin + "/#/repositories/" + repo + "/pull-requests/" + ENCODED);
        browser.waitForExpression("!!document.querySelector('[data-review-conversation]')", "The admitted review offers Conversation");
        browser.keyboardActivate("document.querySelector('[data-review-conversation]')", "Open conversation");
        browser.waitForExpression("document.querySelectorAll('[data-comment-id]').length === 25", "first conversation page");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => { const row = document.querySelector('[data-comment-id]');
                  return row.dataset.commentId === '9007199254740993' && row.innerText.includes('author-0')
                    && row.querySelector('time').dateTime === '1970-01-01T00:00:00.700Z'
                    && row.querySelector('p').textContent === 'Please keep <b>these words</b>\\non two lines.'
                    && !row.querySelector('b'); })()
                """)), "Browser lost author, date or literal multiline comment");
        browser.keyboardActivate("document.querySelector('[data-next-comments]')", "Next comments");
        waitForLastPage();
        browser.setViewport(390, 844, true);
        browser.reload();
        waitForLastPage();
        browser.back();
        browser.waitForExpression("document.querySelectorAll('[data-comment-id]').length === 25", "first conversation after Back");
        browser.keyboardActivate("document.querySelector('[data-next-comments]')", "Next comments again");
        waitForLastPage();
    }

    private void waitForLastPage() {
        browser.waitForExpression("document.querySelectorAll('[data-comment-id]').length === 2 && "
                + "document.querySelector('[data-comment-id]').dataset.commentId === '" + (START + 25)
                + "' && !document.querySelector('[data-next-comments]')", "last conversation page");
    }

    void checkIsolation() throws Exception {
        var emptyDetail = detail.substring(0, detail.lastIndexOf('/') + 1) + "empty";
        var emptyHref = get(emptyDetail).path("_links").path(REL).path("href").asText();
        var empty = get(emptyHref);
        require(empty.path("comments").isArray() && empty.path("comments").isEmpty() && !empty.path("_links").has("next"), "Empty review leaked a comment");
        browser.navigate(origin + "/#/repositories/" + repo + "/reviews/empty/conversation");
        browser.waitForText("No comments yet.");
        browser.back();
        waitForLastPage();
        for (long cursor : List.of(START + 30, START + 31, START + 99)) {
            require(steps.get(conversation + "?after=" + cursor).statusCode() == 404, "Unrelated cursor was accepted");
        }
        for (String query : List.of("0", "-1", "01", "9223372036854775808", "1&after=2")) {
            require(steps.get(conversation + "?after=" + query).statusCode() == 400, "Invalid cursor was accepted: " + query);
        }
    }

    void restorePreviousSchema() throws Exception {
        try (var connection = DriverManager.getConnection(jdbc); var statement = connection.createStatement()) {
            statement.executeUpdate("DROP INDEX pull_request_comment_page");
        }
    }

    void checkReopened() throws Exception {
        var comments = get(next).path("comments");
        require(comments.size() == 2, "Restart lost the end of the conversation");
        checkComment(comments.get(0), 25);
        checkComment(comments.get(1), 26);
        try (var connection = DriverManager.getConnection(jdbc); var query = connection.prepareStatement("""
                EXPLAIN QUERY PLAN SELECT comment_id, author_id, body, created_at FROM pull_request_comment
                WHERE repository_id=? AND pull_request_id=? AND comment_id>? ORDER BY comment_id LIMIT 26
                """)) {
            query.setString(1, repo);
            query.setString(2, REVIEW);
            query.setLong(3, START + 24);
            try (var rows = query.executeQuery()) {
                require(rows.next() && rows.getString("detail").contains("pull_request_comment_page") && !rows.next(),
                        "Continuation failed to seek through the comment index");
            }
        }
    }

    void checkReviewRevocation() throws Exception {
        try (var con = DriverManager.getConnection(jdbc)) {
            grant(con, REVIEW, false);
            require(steps.get(next).statusCode() == 403, "Revoked view grant still reads comments");
            browser.reload();
            browser.waitForText("Conversation unavailable");
            require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-comment-id]')")), "Denied comments remained visible");
            grant(con, REVIEW, true);
        }
        require(get(next).path("comments").size() == 2, "Restored grant did not restore the conversation");
    }

    void checkCatalogRevocation() throws Exception {
        var response = steps.get(next);
        require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains("author-"),
                "Catalog denial exposed a comment");
    }

    private JsonNode get(String href) throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == 200, "Expected HTTP 200 at " + href + ", got " + response.statusCode());
        return JsonMapper.builder().build().readTree(response.body());
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
