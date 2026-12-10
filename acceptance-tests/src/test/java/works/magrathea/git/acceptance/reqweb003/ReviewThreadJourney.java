package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

final class ReviewThreadJourney {
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final String review;
    private final Path database;
    private final String actor;
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newHttpClient();
    private String thread;
    private String root;
    private String key;
    private URI continuation;
    private String lastReply;
    private static final String BODY = "This heading matches the guide.";
    private static final String READ_PROBLEM = "urn:magrathea-git:problem:review-read-unavailable";
    private static final String INLINE = "[data-inline-comment] [data-thread]";
    private static final String RETRY = "document.querySelector('[data-thread-retry] button')";
    private static final String REFERENCE = "document.querySelector('[data-thread-error-reference] code')";

    ReviewThreadJourney(ReqWeb003CdpBrowser browser, URI origin, String repository, String review, Path database, String actor) {
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.review = review;
        this.database = database;
        this.actor = actor;
    }

    private String resource() { return "/api/repositories/" + repository + "/pull-requests/" + review; }

    private HttpResponse<String> get(String url) throws Exception {
        return http.send(HttpRequest.newBuilder(origin.resolve(url)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String url, String key, Map<String,?> payload) throws Exception {
        return http.send(HttpRequest.newBuilder(origin.resolve(url)).header("Content-Type", "application/json")
                .header("Idempotency-Key", key).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private void activate(String selector) {
        browser.keyboardActivate("document.querySelector('" + selector + "')", selector);
    }

    void seedReadRecovery() throws Exception {
        var opening = json.readTree(get(resource() + "/files").body()).path("comments").get(0);
        root = opening.path("id").asText();
        thread = opening.path("_links").path("urn:magrathea-git:rel:review-thread").path("href").asText();
        try (var db = DriverManager.getConnection("jdbc:sqlite:" + database); var statement = db.createStatement()) {
            check(statement.executeUpdate("UPDATE sqlite_sequence SET seq=9007199254740992 WHERE name='pull_request_comment'") == 1,
                    "Missing comment sequence for the high cursor fixture");
        }
        for (int version = 0; version < 26; version++) {
            var response = post(thread, UUID.randomUUID().toString(), Map.of("operation", "REPLY",
                    "expectedVersion", Integer.toString(version), "body", "Discussion reply " + (version + 1)));
            check(response.statusCode() == 200, "Could not admit fixture reply " + version);
        }
        var first = json.readTree(get(thread).body());
        continuation = URI.create(first.path("_links").path("next").path("href").asText());
        check(first.path("comments").size() == 25 && continuation.getRawQuery().equals("after=9007199254741017"),
                "The reply page did not retain its 64-bit cursor");
        var last = json.readTree(get(continuation.toString()).body()).path("comments");
        check(last.size() == 1 && last.get(0).path("body").asText().equals("Discussion reply 26"),
                "The original reply continuation is inconsistent");
        lastReply = last.get(0).path("id").asText();
    }

    void recoverRead() throws Exception {
        openInlineReplyPage();
        ReviewStoreLock.duringExclusiveRead("jdbc:sqlite:" + database, () -> {
            var response = get(continuation.toString());
            check(response.statusCode() == 503, "A locked discussion returned HTTP " + response.statusCode());
            var body = response.body();
            check(response.headers().firstValue("Content-Type").orElse("").startsWith("application/problem+json")
                            && READ_PROBLEM.equals(json.readTree(body).path("type").asText())
                            && !body.contains("SQLITE") && !body.contains("pull-requests.sqlite") && !body.contains(lastReply),
                    "Discussion contention did not produce a safe typed problem");
        });
        busyPage(INLINE);
        recoverVisibleReplyPage();
    }

    void recoverInternalRead() throws Exception {
        openInlineReplyPage();
        unexpectedPage(INLINE);
        recoverVisibleReplyPage();
        check(Boolean.TRUE.equals(browser.evaluate("!" + REFERENCE)), "Recovery retained the earlier error reference");
    }

    private void openInlineReplyPage() {
        browser.setViewport(1440, 900, false);
        browser.reload();
        browser.waitForText("Files changed");
        activate("[data-review-files] > summary");
        browser.waitForExpression("!!document.querySelector('" + INLINE + "')", "The recorded line discussion is available");
        activate(INLINE + " > summary");
        browser.waitForExpression("document.querySelectorAll('" + INLINE + " [data-reply]').length === 25", "First reply window");
    }

    private void recoverVisibleReplyPage() {
        activate(INLINE + " > summary");
        activate(INLINE + " > summary");
        browser.waitForExpression("!!" + RETRY, "The same reply continuation remains available after reopening");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry the same recorded discussion window");
        expectResponse(checkpoint, 200);
        browser.waitForExpression("document.querySelectorAll('" + INLINE + " [data-reply]').length===1"
                        + " && document.querySelector('" + INLINE + " [data-reply]').dataset.reply === '" + lastReply + "'"
                        + " && document.activeElement === document.querySelector('" + INLINE + " [data-thread-results]')",
                "The original reply and keyboard focus recover");
    }

    void denyReadRetry() throws Exception {
        busyPage(openConversationReplyPage());
        denyVisibleReplyPage();
    }

    void denyInternalRetry() throws Exception {
        unexpectedPage(openConversationReplyPage());
        denyVisibleReplyPage();
    }

    private String openConversationReplyPage() {
        browser.setViewport(390, 844, true);
        activate("[data-review-conversation]");
        String chosen = ".review-comments [data-comment-id=\"" + root + "\"] [data-thread]";
        browser.waitForExpression("!!document.querySelector('" + chosen + "')", "The conversation exposes the same discussion root");
        activate(chosen + " > summary");
        browser.waitForExpression("document.querySelectorAll('" + chosen + " [data-reply]').length === 25",
                "The same reply page opens through the conversation");
        return chosen;
    }

    private void denyVisibleReplyPage() throws Exception {
        try (var store = new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:" + database, 1, 8)) {
            store.setViewPermission(repository, review, actor, false).block();
        }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(RETRY, "Retry after the individual review grant was revoked");
        expectResponse(checkpoint, 403);
        browser.waitForExpression("document.querySelector('.review-conversation').innerText.includes('do not have access')"
                        + " && !document.querySelector('.review-comments, .review-comment-form, [data-thread-retry], [data-thread-error-reference]')",
                "The current denial clears the parent conversation and all discussion actions");
        check(get(resource()).statusCode() == 403, "The revoked review detail remained available");
    }

    private void busyPage(String scope) throws Exception {
        ReviewStoreLock.duringExclusiveRead("jdbc:sqlite:" + database, () -> {
            requestReplyPage(scope, 503);
            requireFocusedRetry(scope);
        });
    }

    private void unexpectedPage(String scope) throws Exception {
        InternalReadFailure.withMissingReplies("jdbc:sqlite:" + database, records -> {
            requestReplyPage(scope, 500);
            browser.waitForExpression("!!document.querySelector('" + scope + " [role=alert]')", "Discussion failure is visible");
            InternalReadFailure.requireLoggedReference(browser, REFERENCE, records);
            requireFocusedRetry(scope);
            check(Boolean.TRUE.equals(browser.evaluate("document.querySelector('" + scope + " [role=alert]')"
                            + ".textContent.includes('server log')")), "The discussion failure lacked operator guidance");
        });
    }

    private void requestReplyPage(String scope, int status) {
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("[...document.querySelectorAll('" + scope + " button')]"
                + ".find(button => button.textContent === 'Next replies')", "Read the continued discussion");
        expectResponse(checkpoint, status);
    }

    private void requireFocusedRetry(String scope) {
        browser.waitForExpression("!!" + RETRY + " && document.activeElement === " + RETRY
                        + " && !document.querySelector('" + scope + " [data-reply]')"
                        + " && !document.querySelector('" + scope + " .review-thread-controls')",
                "The selected discussion clears stale replies and focuses its retry");
    }

    private void expectResponse(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, int status) {
        String path = continuation.getRawPath() + "?" + continuation.getRawQuery();
        check(browser.waitFor(() -> {
            var observed = browser.observationsSince(checkpoint);
            return observed.requests().stream().anyMatch(request -> path.equals(request.pathAndQuery()) && !request.authorizationPresent())
                    && observed.responses().stream().anyMatch(response -> path.equals(response.pathAndQuery()) && response.status() == status);
        }, "The no-login discussion continuation returns HTTP " + status), "No exact continuation with HTTP " + status);
    }

    void reply() throws Exception {
        var note = json.readTree(get(resource() + "/files").body()).path("comments").get(0);
        root = note.path("id").asText();
        thread = note.path("_links").path("urn:magrathea-git:rel:review-thread").path("href").asText();
        check(thread.equals(origin.resolve(resource() + "/threads/" + root).toString()), "Root line comment lacks its discussion relation");
        activate("[data-inline-comment] [data-thread] > summary");
        browser.waitForExpression("!!document.querySelector('[data-thread] textarea')", "Discussion reply editor");
        browser.evaluate("""
                (() => { const send=window.fetch.bind(window);window.replyKeys=[];
                  window.fetch=async (path,init) => {const result=await send(path,init);
                    if(init?.method==='POST' && String(path).includes('/threads/') && result.ok) {
                      window.replyKeys.push(new Headers(init.headers).get('Idempotency-Key'));
                      if(window.replyKeys.length===1) throw Error('lost reply');
                    } return result; }; })()
                """);
        browser.evaluate("const reply=document.querySelector('[data-thread] textarea');reply.value='"+BODY+"';reply.dispatchEvent(new Event('input',{bubbles:true}))");
        activate("[data-thread] button[type=submit]");
        browser.waitForText("Retry");
        activate("[data-thread] button[type=submit]");
        browser.waitForText(BODY);
        check(Boolean.TRUE.equals(browser.evaluate("window.replyKeys.length===2 && window.replyKeys[0]===window.replyKeys[1]")), "Reply changed key");
        key = browser.evaluate("window.replyKeys[0]").toString();
        var page = json.readTree(get(thread).body());
        check(page.path("version").asText().equals("1") && page.path("comments").size()==1 &&
                page.path("comments").get(0).path("authorId").asText().equals(actor), "Reply identity or cardinality lost");
        var conversation = json.readTree(get(resource()+"/conversation").body()).path("comments");
        check(conversation.size()==2 && conversation.get(1).path("threadRootId").asText().equals(root), "Conversation lost reply context");
    }

    void resolve() {
        activate("[data-resolve-thread]");
        browser.waitForExpression("!!document.querySelector('[data-reopen-thread]') && !document.querySelector('[data-thread] textarea')","Resolved discussion");
    }

    void reopen() throws Exception {
        check(Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-inline-comment] [data-thread] > summary').textContent.includes('Resolved')")),
                "Collapsed discussion hid its resolved state after reload");
        activate("[data-inline-comment] [data-thread] > summary");
        browser.waitForText(BODY);
        browser.waitForExpression("!!document.querySelector('[data-reopen-thread]')","Resolution after restart");
        var replay = post(thread,key,Map.of("operation","REPLY","expectedVersion","0","body",BODY));
        check(replay.statusCode()==200 && json.readTree(replay.body()).path("version").asText().equals("1"), "Replay lost original version");
        check(post(thread,UUID.randomUUID().toString(),Map.of("operation","REPLY","expectedVersion","2","body",BODY)).statusCode()==409, "Resolved thread accepted a reply");
        activate("[data-reopen-thread]");
        browser.waitForExpression("!!document.querySelector('[data-thread] textarea')","Reopened discussion");
    }

    void race() throws Exception {
        var first = json.readTree(get(thread).body());
        var anchor = first.path("opening").path("anchor");
        var second = post(resource()+"/conversation", UUID.randomUUID().toString(), Map.of("anchor",anchor,"body","Separate topic"));
        check(second.statusCode()==200, "Second line discussion unavailable");
        String secondUrl = json.readTree(second.body()).path("_links").path("urn:magrathea-git:rel:review-thread").path("href").asText();
        check(!thread.equals(secondUrl), "Distinct opening comments shared a discussion");
        var reply = Map.of("operation","REPLY","expectedVersion","0","body","Concurrent reply");
        var resolve = Map.of("operation","RESOLVE","expectedVersion","0");
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var attempts = new java.util.ArrayList<java.util.concurrent.Future<HttpResponse<String>>>();
            for (var change : List.of(reply, resolve)) {
                attempts.add(pool.submit(() -> {
                    barrier.await(10, TimeUnit.SECONDS);
                    return post(secondUrl, UUID.randomUUID().toString(), change);
                }));
            }
            int a = attempts.get(0).get(15, TimeUnit.SECONDS).statusCode();
            int b = attempts.get(1).get(15, TimeUnit.SECONDS).statusCode();
            check((a==200 && b==409) || (a==409 && b==200), "Competing actions both won or both failed");
            var raced = json.readTree(get(secondUrl).body());
            check(raced.path("version").asText().equals("1")
                    && raced.path("status").asText().equals(a==200 ? "OPEN" : "RESOLVED")
                    && raced.path("comments").size()==(a==200 ? 1 : 0), "Recorded state disagrees with winning action");
        }
        var unchanged = json.readTree(get(thread).body());
        check(unchanged.equals(first), "A different root on the same line affected the first thread");
        String collection = "/api/repositories/"+repository+"/pull-requests";
        var other = post(collection, UUID.randomUUID().toString(), Map.of("sourceRef","refs/heads/main",
                "targetRef","refs/heads/topic/reader's-choice","title","Another review"));
        check(other.statusCode()==200, "Cannot create second authorized review");
        String foreign = collection + "/" + json.readTree(other.body()).path("pullRequestId").asText() + "/threads/" + root;
        check(get(foreign).statusCode()==404 && post(foreign,UUID.randomUUID().toString(),reply).statusCode()==404,
                "Allowed cross-review access to a root");
    }

    void verifyAdmission() throws Exception {
        var payload = Map.of("operation","RESOLVE","expectedVersion","0");
        check(post(thread,key,payload).statusCode()==409, "Repurposed key accepted");
        check(post(thread,UUID.randomUUID().toString(),payload).statusCode()==409, "Stale state change accepted");
        var first = json.readTree(get(thread).body()).path("comments").get(0);
        String replyId = first.path("id").asText();
        check(get(resource()+"/threads/"+replyId).statusCode()==404, "Reply used as root");
        check(get(thread+"?after="+root).statusCode()==404, "Accepted a cursor from another discussion");
        for (int ver=3; ver<28; ver++) {
            check(post(thread,UUID.randomUUID().toString(),Map.of("operation","REPLY","expectedVersion",Integer.toString(ver),
                    "body","Follow-up "+ver)).statusCode()==200, "Reply failed at "+ver);
        }
        var page = json.readTree(get(thread).body());
        var rows = page.path("comments");
        check(rows.size()==25 && rows.get(0).path("id").asText().equals(replyId), "First reply page");
        String next = page.path("_links").path("next").path("href").asText();
        check(next.equals(thread+"?after="+rows.get(24).path("id").asText()), "Unscoped thread continuation");
        var last = json.readTree(get(next).body());
        check(last.path("comments").size()==1 && last.path("comments").get(0).path("body").asText().equals("Follow-up 27"), "Wrong reply continuation");
        browser.reload();
        browser.waitForText("Files changed");
        browser.keyboardActivate("document.querySelector('[data-review-files] > summary')", "Open changed files");
        browser.waitForExpression("!!document.querySelector('[data-inline-comment] [data-thread]')","Discussion available");
        activate("[data-inline-comment] [data-thread] > summary");
        browser.waitForText("Next replies");
        browser.keyboardActivate("Array.from(document.querySelectorAll('[data-thread] button')).find(b => b.textContent==='Next replies')","Next replies");
        browser.waitForText("Follow-up 27");
        check(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-reply]').length===1")), "Browser mixed reply pages");
        try (var store = new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:"+database,1,8)) {
            store.setClosePermission(repository, review, actor, true).block();
            store.close(repository, review, actor).block();
            check(get(thread).statusCode()==200 && post(thread,UUID.randomUUID().toString(),
                    Map.of("operation","RESOLVE","expectedVersion","28")).statusCode()==409, "Closed review admitted an operation");
            var closed = json.readTree(get(thread).body());
            check(!closed.path("_links").has("urn:magrathea-git:rel:update-thread"), "Closed review advertised mutation");
            var replay = post(thread,key,Map.of("operation","REPLY","expectedVersion","0","body",BODY));
            check(replay.statusCode()==200 && json.readTree(replay.body()).path("version").asText().equals("1"), "Closed review lost its saved result");
            store.setViewPermission(repository,review,actor,false).block();
        }
        check(get(thread).statusCode()==403 && post(thread,key,Map.of("operation","REPLY","expectedVersion","0","body",BODY)).statusCode()==403,
                "Revocation disclosed a thread or saved reply");
    }

    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
