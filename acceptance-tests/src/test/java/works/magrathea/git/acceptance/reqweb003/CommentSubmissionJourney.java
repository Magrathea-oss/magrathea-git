package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CommentSubmissionJourney {
    private final ReqWeb003CdpBrowser browser;
    private final String jdbc;
    private final String repository;
    private final String principal;
    private final URI origin;
    private final URI detail;
    private URI conversation;
    private final String key = UUID.randomUUID().toString();
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient client = HttpClient.newHttpClient();
    private JsonNode receipt;

    CommentSubmissionJourney(ReqWeb003CdpBrowser browser, Path storage, String repository, String principal, URI origin) {
        this.browser = browser;
        this.jdbc = "jdbc:sqlite:" + storage;
        this.repository = repository;
        this.principal = principal;
        this.origin = origin;
        detail = origin.resolve("/api/repositories/" + repository + "/pull-requests/42");
    }

    void seed() throws Exception {
        update("""
                INSERT INTO pull_request(repository_id,pull_request_id,source_ref,target_ref,source_tip,target_tip,title,status,created_at)
                VALUES(?,'42','source','target','a','b','Write review','OPEN',1)
                """, repository);
        update("INSERT INTO pull_request_view_permission VALUES(?,'42',?,1)", repository, principal);
    }

    void repeat() throws Exception {
        var links = getDetail().path("_links");
        String advertised = links.path("urn:magrathea-git:rel:add-comment").path("href").asText();
        require(!advertised.isBlank(), "The open review lacks its comment submission affordance");
        conversation = URI.create(advertised);
        require(conversation.equals(detail.resolve(detail.getPath() + "/conversation")), "Foreign submission link");
        var request = request(key, Map.of("body","First comment"));
        var a = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        var b = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        receipt = successful(a.get(10, TimeUnit.SECONDS));
        require(receipt.equals(successful(b.get(10, TimeUnit.SECONDS))), "Concurrent retries diverged");
        require(repository.equals(receipt.path("repositoryId").asText()) && "42".equals(receipt.path("pullRequestId").asText())
                && principal.equals(receipt.path("authorId").asText()) && receipt.path("id").isString()
                && Long.parseLong(receipt.path("id").asText()) > 0 && "First comment".equals(receipt.path("body").asText())
                && Instant.parse(receipt.path("createdAt").asText()).toEpochMilli() > 0, "Wrong stored comment receipt");
        require(post(key,Map.of("body","Changed")).statusCode() == 409, "Conflicting key was accepted");
        var fresh = UUID.randomUUID().toString();
        require(post(fresh, Map.of("body","Spoofed","authorId","another")).statusCode() == 400, "Accepted a client author");
        require(post(fresh,Map.of("body","   ")).statusCode() == 400, "Accepted an empty comment");
        require(post("invalid",Map.of("body","Invalid")).statusCode() == 400, "Accepted an invalid key");
        require(post(fresh, Map.of("body", "x".repeat(4097))).statusCode() == 400, "Accepted an oversized comment");
        var foreignOrigin = HttpRequest.newBuilder(conversation).header("Origin", "https://other.example")
                .header("Content-Type", "application/json").header("Idempotency-Key",fresh)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("body", "Foreign origin")))).build();
        require(client.send(foreignOrigin, HttpResponse.BodyHandlers.ofString()).statusCode() == 403, "Accepted a foreign origin");
        require(count() == 1, "The database must contain one comment");
    }

    void browser() throws Exception {
        for (var width : List.of(1440,390)) {
            browser.setViewport(width, 860, width == 390);
            browser.navigate(origin + "/#/repositories/" + repository + "/reviews/42/conversation");
            browser.waitForExpression("!!document.querySelector('textarea[name=comment]')", "Comment editor");
            long previous;
            try (var conn = DriverManager.getConnection(jdbc); var query = conn.prepareStatement(
                    "SELECT max(comment_id) FROM pull_request_comment WHERE repository_id=? AND pull_request_id='42'")) {
                query.setString(1, repository);
                try (var row = query.executeQuery()) { row.next(); previous = row.getLong(1); }
            }
            String body = "Please keep <b>this</b>\non two lines.";
            String value = json.writeValueAsString(body);
            browser.evaluate("(() => { const field=document.querySelector('textarea[name=comment]'); field.value=" + value
                    + "; field.dispatchEvent(new Event('input',{bubbles:true})); return true; })()");
            if (width == 390) {
                browser.evaluate("""
                        (() => {
                          const send = window.fetch.bind(window);
                          window.submissionKeys = [];
                          window.fetch = async (path, init) => {
                            const response = await send(path, init);
                            if (init?.method === 'POST' && String(path).endsWith('/conversation')) {
                              window.submissionKeys.push(new Headers(init.headers).get('Idempotency-Key'));
                              if (response.ok && window.submissionKeys.length === 1) {
                                throw new TypeError('Fixture discarded the committed response');
                              }
                            }
                            return response;
                          };
                          return true;
                        })()
                        """);
            }
            browser.keyboardActivate("document.querySelector('button[data-post-comment]')", "Post comment");
            if (width == 390) {
                browser.waitForText("Posting could not be confirmed.");
                browser.waitForExpression("document.querySelector('textarea[name=comment]').value === " + value, "Draft kept for retry");
                browser.keyboardActivate("document.querySelector('button[data-post-comment]')", "Retry same comment");
            }
            browser.waitForExpression("Array.from(document.querySelectorAll('[data-comment-id]')).some(row => "
                    + "row.querySelector('p').textContent === " + value + " && !row.querySelector('b') && "
                    + "row.querySelector('strong').textContent === '" + principal + "') && !document.querySelector('textarea[name=comment]')?.value",
                    "Stored literal comment by the local operator");
            if (width == 390) {
                require(Boolean.TRUE.equals(browser.evaluate("window.submissionKeys.length === 2 && "
                        + "!!window.submissionKeys[0] && window.submissionKeys[0] === window.submissionKeys[1]")),
                        "The browser retried a different submission");
            }
            browser.waitForExpression("location.hash.endsWith('/after/" + previous + "') && "
                    + "BigInt(document.querySelector('[data-comment-id]').dataset.commentId) > " + previous + "n",
                    "Conversation page containing the newly stored comment");
            require(count() == (width == 1440 ? 2 : 3), "A new intentional submission did not create exactly one comment");
        }
    }

    void reopened() throws Exception {
        require(receipt.equals(successful(post(key,Map.of("body","First comment")))) && count() == 3,
                "Restart lost the exact submission result");
    }

    void stale() throws Exception {
        update("UPDATE pull_request SET status='CLOSED' WHERE repository_id=? AND pull_request_id='42'",repository);
        require(!getDetail().path("_links").has("urn:magrathea-git:rel:add-comment"),"Closed review advertises a write");
        require(receipt.equals(successful(post(key, Map.of("body", "First comment")))), "Closed review lost a prior receipt");
        require(post(UUID.randomUUID().toString(),Map.of("body","Too late")).statusCode() == 409, "Closed review admitted a comment");
        update("UPDATE pull_request SET status='OPEN' WHERE repository_id=? AND pull_request_id='42'",repository);
        update("UPDATE pull_request_view_permission SET allowed=0 WHERE repository_id=? AND principal_id=?",repository,principal);
        require(post(UUID.randomUUID().toString(), Map.of("body", "Revoked")).statusCode() == 403, "Revoked viewer wrote a comment");
        require(post(key,Map.of("body","First comment")).statusCode() == 403, "Revoked review exposed an old receipt");
        require(count() == 3, "Refused submission changed the conversation");
        update("UPDATE pull_request_view_permission SET allowed=1 WHERE repository_id=? AND principal_id=?",repository,principal);
    }

    void verifyGrantReservation(Path catalog) throws Exception {
        try (var reviewConnection = DriverManager.getConnection(jdbc); var reviewLock = reviewConnection.createStatement();
                var catalogConnection = DriverManager.getConnection("jdbc:sqlite:" + catalog);
                var catalogProbe = catalogConnection.createStatement()) {
            reviewLock.execute("BEGIN IMMEDIATE");
            catalogProbe.execute("PRAGMA busy_timeout=0");
            var pending = client.sendAsync(request(UUID.randomUUID().toString(), Map.of("body", "Delayed comment")),
                    HttpResponse.BodyHandlers.ofString());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            boolean reserved = false;
            while (!reserved && System.nanoTime() < deadline) {
                try {
                    catalogProbe.execute("BEGIN IMMEDIATE");
                    catalogProbe.execute("ROLLBACK");
                    Thread.sleep(15);
                } catch (java.sql.SQLException busy) {
                    if (busy.getErrorCode() != 5) throw busy;
                    reserved = true;
                }
            }
            require(reserved, "The catalog grant was released before the review could write");
            try {
                pending.get(200, TimeUnit.MILLISECONDS);
                throw new AssertionError("The comment completed while another review writer owned the lock");
            } catch (TimeoutException waiting) {
                try {
                    catalogProbe.execute("BEGIN IMMEDIATE");
                    throw new AssertionError("A catalog writer acquired the reserved grant before the comment committed");
                } catch (java.sql.SQLException busy) {
                    if (busy.getErrorCode() != 5) throw busy;
                }
                reviewLock.execute("ROLLBACK");
            }
            require(successful(pending.get(8, TimeUnit.SECONDS)).path("body").asText().equals("Delayed comment")
                    && count() == 4, "The reserved write failed after the blocker released");
            catalogProbe.execute("BEGIN IMMEDIATE");
            catalogProbe.execute("ROLLBACK");
        }
    }

    void concurrentCatalogDecision(Path catalog) throws Exception {
        for (boolean committed : List.of(false, true)) {
            try (var writer = DriverManager.getConnection("jdbc:sqlite:" + catalog);
                    var revoke = writer.prepareStatement("DELETE FROM current_repository_permission_grant "
                            + "WHERE repository_id=? AND principal_id=? AND permission='REPOSITORY_READ'")) {
                writer.setAutoCommit(false);
                revoke.setString(1, repository);
                revoke.setString(2, principal);
                require(revoke.executeUpdate() == 1, "Missing catalog grant");
                var pending = client.sendAsync(request(key, Map.of("body", "First comment")), HttpResponse.BodyHandlers.ofString());
                try {
                    pending.get(250, TimeUnit.MILLISECONDS);
                    throw new AssertionError("A retry completed before the competing catalog transaction ended");
                } catch (TimeoutException waiting) {
                    if (committed) writer.commit(); else writer.rollback();
                }
                var reply = pending.get(8, TimeUnit.SECONDS);
                if (committed) require(reply.statusCode() == 404 && !reply.body().contains("First comment"), "Revoked receipt disclosed");
                else require(receipt.equals(successful(reply)), "Rolled back revocation lost the receipt");
            }
        }
        var answer = post(key,Map.of("body","First comment"));
        require(answer.statusCode() == 404 && !answer.body().contains("First comment") && count() == 4,
                "Revoked catalog authority disclosed the previous submission");
    }

    private JsonNode getDetail() throws Exception {
        return successful(client.send(HttpRequest.newBuilder(detail).GET().build(), HttpResponse.BodyHandlers.ofString()));
    }

    private HttpRequest request(String id, Map<String,String> fields) {
        return HttpRequest.newBuilder(conversation).timeout(Duration.ofSeconds(8)).header("Content-Type","application/json")
                .header("Idempotency-Key",id).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(fields))).build();
    }

    private HttpResponse<String> post(String id, Map<String,String> fields) throws Exception {
        return client.send(request(id,fields),HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode successful(HttpResponse<String> response) {
        require(response.statusCode() == 200, "Expected HTTP 200, got " + response.statusCode());
        return json.readTree(response.body());
    }

    private long count() throws java.sql.SQLException {
        try (var connection = DriverManager.getConnection(jdbc); var query = connection.prepareStatement(
                "SELECT count(*) FROM pull_request_comment WHERE repository_id=? AND pull_request_id='42'")) {
            query.setString(1, repository);
            try (var result = query.executeQuery()) { result.next(); return result.getLong(1); }
        }
    }

    private void update(String sql, String... args) throws Exception {
        try (var connection = DriverManager.getConnection(jdbc); var statement = connection.prepareStatement(sql)) {
            for (int i=0; i<args.length; i++) statement.setString(i+1,args[i]);
            require(statement.executeUpdate() == 1, "Expected exactly one fixture row");
        }
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
