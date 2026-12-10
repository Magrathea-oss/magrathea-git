package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

final class InlineReviewJourney {
    private static final String BODY = "Keep this heading consistent.";
    private static final String FILES_PANEL = "[data-review-files]";
    private static final String FILES_RETRY = "document.querySelector('[data-review-files-retry] button')";
    private static final String REFERENCE = "document.querySelector('[data-review-files-error-reference] code')";
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository, review, head, target, base, principal;
    private final Path database;
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newHttpClient();
    private String key;
    private String recoveryCursor;
    private String recoveredComment;

    InlineReviewJourney(ReqWeb003CdpBrowser browser, URI origin, String repository, String review,
            String head, String target, String base, Path database, String principal) {
        this.browser = browser; this.origin = origin; this.repository = repository; this.review = review;
        this.head = head; this.target = target; this.base = base; this.database = database; this.principal = principal;
    }

    private String resource() { return "/api/repositories/" + repository + "/pull-requests/" + review; }
    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(origin.resolve(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    private void expand() {
        browser.waitForText("Files changed");
        browser.keyboardActivate("document.querySelector('[data-review-files] > summary')","Open Files changed");
        browser.waitForExpression("!!document.querySelector('[data-side=RIGHT][data-line=\"1\"]')","Numbered added line");
    }

    void readFiles() throws Exception {
        var detail = json.readTree(get(resource()).body());
        check(origin.resolve(resource()+"/files").toString().equals(detail.path("_links").path("urn:magrathea-git:rel:review-files").path("href").asText()),
                "Review lacks its scoped Files changed action");
        expand();
        for (var side : List.of("LEFT","RIGHT")) {
            var selector = "document.querySelector('[data-side=" + side + "][data-line=\"1\"]')";
            check(browser.evaluate(selector + ".innerText").toString().contains(side.equals("LEFT") ? "# Selected revision" : "# Current default"),
                    "Wrong " + side + " README line");
        }
    }

    void postInBrowser() throws Exception {
        browser.evaluate("""
                (() => { const send = window.fetch.bind(window); window.inlineAttempts = [];
                 window.fetch = async (path, init) => {
                   const response = await send(path,init);
                   if (init?.method === 'POST' && String(path).endsWith('/conversation') && response.ok) {
                     window.inlineAttempts.push(new Headers(init.headers).get('Idempotency-Key'));
                     if (window.inlineAttempts.length === 1) throw Error('Lost reply');
                   } return response;
                 };
                })()
                """);
        browser.keyboardActivate("document.querySelector('[data-side=RIGHT][data-line=\"1\"] button')","Comment on the added line");
        browser.evaluate("const field=document.querySelector('[data-inline-editor] textarea');field.value='"+BODY+"';field.dispatchEvent(new Event('input',{bubbles:true}))");
        String submit="document.querySelector('[data-inline-editor] button[type=submit]')";
        browser.keyboardActivate(submit,"Submit inline comment");
        browser.waitForText("Retry");
        browser.keyboardActivate(submit,"Retry inline comment");
        browser.waitForExpression("document.querySelector('[data-side=RIGHT][data-line=\"1\"] [data-inline-comment]')?.innerText.includes('"+BODY+"')","Stored inline comment");
        key=browser.evaluate("window.inlineAttempts[0]").toString();
        check(Boolean.TRUE.equals(browser.evaluate("window.inlineAttempts.length===2 && window.inlineAttempts[0]===window.inlineAttempts[1]")), "Retry changed the key");
        var page=json.readTree(get(resource()+"/conversation").body());
        var comment=page.path("comments").get(0);
        check(page.path("comments").size()==1 && comment.path("body").asText().equals(BODY) && comment.path("authorId").asText().equals(principal)
                && comment.path("anchor").path("side").asText().equals("RIGHT") && comment.path("anchor").path("path").asText().equals("README.md")
                && comment.path("anchor").path("line").asInt()==1 && comment.path("anchor").path("head").asText().equals(head)
                && comment.path("anchor").path("base").asText().equals(base) && comment.path("anchor").path("target").asText().equals(target),
                "Conversation lost the exact anchor or duplicated the comment");
    }

    void reopen() throws Exception {
        browser.setViewport(390,850,true);
        browser.reload();
        expand();
        browser.waitForExpression("document.querySelector('[data-side=RIGHT][data-line=\"1\"] [data-inline-comment]')?.innerText.includes('"+BODY+"')","Original comment after restart");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-side=LEFT] [data-inline-comment]')")), "Comment moved to the removed line");
    }

    private HttpResponse<String> post(String attempt, String target, String path, String side, int line) throws Exception {
        var anchor=Map.of("target",target,"base",base,"head",head,"path",path,"side",side,"line",line);
        return http.send(HttpRequest.newBuilder(origin.resolve(resource()+"/conversation")).header("Content-Type","application/json")
                .header("Idempotency-Key",attempt).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("body",BODY,"anchor",anchor)))).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    void pagesAndClosure() throws Exception {
        appendLeftComments(25);
        var first = json.readTree(get(resource() + "/files").body());
        var notes = first.path("comments");
        check(notes.size() == 25 && notes.get(0).path("anchor").path("side").asText().equals("RIGHT"),
                "First inline comments page lost its original note");
        long previous = 0;
        for (var note : notes) {
            long id = Long.parseLong(note.path("id").asText());
            check(id > previous, "Inline comment order changed");
            previous = id;
        }
        String next = first.path("_links").path("next").path("href").asText();
        check(origin.resolve(resource() + "/files?after=" + previous).toString().equals(next),
                "Next page did not advertise the last visible comment");
        var second = json.readTree(get(next).body());
        check(second.path("comments").size() == 1 && !second.path("_links").has("next") &&
                Long.parseLong(second.path("comments").get(0).path("id").asText()) > previous, "Incorrect continuation");
        check(get(resource() + "/files?after=9223372036854775807").statusCode() == 404, "Unknown inline cursor accepted");
        browser.reload();
        expand();
        browser.keyboardActivate("Array.from(document.querySelectorAll('[data-review-files] button')).find(b=>b.textContent==='Next inline comments')",
                "Next page of inline comments");
        browser.waitForExpression("document.querySelectorAll('[data-inline-comment]').length===1 && !!document.querySelector('[data-side=LEFT] [data-inline-comment]')",
                "Next page kept its side");
        browser.keyboardActivate("Array.from(document.querySelectorAll('[data-review-files] button')).find(b=>b.textContent==='First inline comments')",
                "First page of inline comments");
        browser.waitForExpression("document.querySelectorAll('[data-inline-comment]').length===25", "First page restored");
        check(post(key, target, "README.md", "LEFT", 1).statusCode() == 409, "Changed coordinate replay accepted");
        for (var rejected : List.of(post(UUID.randomUUID().toString(), target, "README.md", "RIGHT", 57),
                post(UUID.randomUUID().toString(), base, "README.md", "RIGHT", 1),
                post(UUID.randomUUID().toString(), target, "missing.txt", "RIGHT", 1))) {
            check(rejected.statusCode() == 422, "Unobserved anchor accepted: " + rejected.statusCode());
        }
        try (var store = new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:" + database, 1, 8)) {
            store.setClosePermission(repository, review, principal, true).block();
            store.close(repository, review, principal).block();
        }
        var closed = json.readTree(get(resource()).body());
        check(!closed.path("_links").has("urn:magrathea-git:rel:add-comment") && get(resource() + "/files").statusCode() == 200,
                "Closed review lost its read boundary");
        check(post(key, target, "README.md", "RIGHT", 1).statusCode() == 200
                && post(UUID.randomUUID().toString(), target, "README.md", "LEFT", 1).statusCode() == 409,
                "Closure broke exact replay or accepted fresh work");
    }

    void seedReadRecovery() throws Exception {
        appendLeftComments(26);
        String files = resource() + "/files";
        var first = json.readTree(get(files).body());
        check(first.path("comments").size() == 25, "The recovery fixture did not fill the first inline page");
        recoveryCursor = first.path("comments").get(24).path("id").asText();
        var next = first.path("_links").path("next").path("href").asText();
        check(origin.resolve(files + "?after=" + recoveryCursor).toString().equals(next),
                "The recovery fixture did not advertise the exact next inline page");
        var page = json.readTree(get(next).body());
        check(page.path("comments").size() == 1 && page.path("target").asText().equals(target)
                        && page.path("base").asText().equals(base) && page.path("head").asText().equals(head),
                "The recovery fixture lost the recorded comparison");
        recoveredComment = page.path("comments").get(0).path("id").asText();
    }

    void recoverRead(Path hosted) throws Exception {
        browser.setViewport(390, 844, true);
        browser.reload();
        expand();
        browser.waitForExpression("document.querySelectorAll('[data-inline-comment]').length === 25", "The first inline page is visible");
        String path = resource() + "/files?after=" + recoveryCursor;
        requestDuringOutage(hosted, path, "Next inline comments", true);
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(FILES_RETRY, "Retry the same inline comment page");
        waitForRead(checkpoint, path, 200);
        browser.waitForExpression("document.querySelectorAll('[data-inline-comment]').length === 1"
                + " && !!document.querySelector('[data-inline-comment=\"" + recoveredComment + "\"]')"
                + " && document.querySelector('[data-side=RIGHT][data-line=\"1\"]')?.textContent.includes('# Current default')",
                "The exact inline page and recorded line are restored after the branch moves");
    }

    void denyReadRetry(Path hosted) throws Exception {
        String path = resource() + "/files";
        requestDuringOutage(hosted, path, "First inline comments", false);
        denyVisiblePage(path);
    }

    void recoverInternalRead() throws Exception {
        browser.setViewport(390, 844, true);
        browser.reload();
        expand();
        browser.waitForExpression("document.querySelectorAll('[data-inline-comment]').length === 25", "The first inline page is visible");
        String path = resource() + "/files?after=" + recoveryCursor;
        requestDuringInternalFailure(path, "Next inline comments");
        browser.keyboardActivate("document.querySelector('[data-review-files] > summary')", "Close Files changed");
        browser.keyboardActivate("document.querySelector('[data-review-files] > summary')", "Reopen Files changed");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(FILES_RETRY, "Retry the same recorded inline page");
        waitForRead(checkpoint, path, 200);
        browser.waitForExpression("document.querySelectorAll('[data-inline-comment]').length === 1"
                + " && !!document.querySelector('[data-inline-comment=\"" + recoveredComment + "\"]')"
                + " && document.querySelector('[data-side=RIGHT][data-line=\"1\"]')?.textContent.includes('# Current default')"
                + " && document.activeElement === document.querySelector('[data-review-files] > div') && !" + REFERENCE,
                "The same diff and continued inline page recover with keyboard focus");
    }

    void denyInternalRetry() throws Exception {
        browser.setViewport(1440, 900, false);
        String path = resource() + "/files";
        requestDuringInternalFailure(path, "First inline comments");
        denyVisiblePage(path);
    }

    private void denyVisiblePage(String path) throws Exception {
        try (var store = new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:" + database, 1, 8)) {
            store.setViewPermission(repository, review, principal, false).block();
        }
        Object location = browser.evaluate("location.href");
        Object history = browser.evaluate("history.length");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(FILES_RETRY, "Retry the recorded comparison after view access is revoked");
        waitForRead(checkpoint, path, 403);
        browser.waitForExpression("!document.querySelector('[data-review-files-retry]')"
                + " && !!document.querySelector('[data-review-workspace] [role=alert]')", "The denied read has settled");
        check(Boolean.TRUE.equals(browser.evaluate(
                        "document.querySelector('[data-review-workspace] [role=alert]').textContent.includes('Pull request unavailable')"
                        + " && !" + REFERENCE + " && !document.querySelector('.pull-request-title, [data-review-branches], "
                        + "[data-review-requirements], .reviewers-panel, [data-review-files], [data-inline-comment], [data-inline-editor]')")),
                "A current HTTP 403 from Files changed must conceal the entire review and its actions");
        browser.waitForExpression("document.activeElement === document.querySelector('[data-review-workspace]')",
                "Keyboard focus moves to the unavailable review");
        check(location.equals(browser.evaluate("location.href")) && history.equals(browser.evaluate("history.length")),
                "Current denial changed the review location or browser history");
    }

    private void requestDuringInternalFailure(String path, String button) throws Exception {
        InternalReadFailure.withMissingLineAnchors("jdbc:sqlite:" + database, records -> {
            var checkpoint = browser.markObservations();
            activateInlinePage(button);
            waitForRead(checkpoint, path, 500);
            check(browser.observationsSince(checkpoint).requests().stream()
                    .anyMatch(request -> request.pathAndQuery().equals(path) && !request.authorizationPresent()),
                    "The failed comparison read did not use the no-login route");
            browser.waitForExpression("!!document.querySelector('" + FILES_PANEL + " [role=alert]')", "The comparison failure is visible");
            InternalReadFailure.requireLoggedReference(browser, REFERENCE, records);
            check(Boolean.TRUE.equals(browser.evaluate("!!" + FILES_RETRY + " && document.activeElement === " + FILES_RETRY
                    + " && !document.querySelector('.review-diff-file, [data-inline-comment], [data-inline-editor]')"
                    + " && document.querySelector('" + FILES_PANEL + " [role=alert]').textContent.includes('server log')")),
                    "The comparison must clear the earlier diff and focus the retry beside its log guidance");
        });
    }

    private void activateInlinePage(String button) {
        browser.keyboardActivate("[...document.querySelectorAll('" + FILES_PANEL
                + " button')].find(b => b.textContent === '" + button + "')", button);
    }

    private void requestDuringOutage(Path hosted, String path, String button, boolean checkProblem) throws Exception {
        Path unavailable = hosted.resolveSibling(hosted.getFileName() + ".review-files-test-unavailable");
        Files.move(hosted, unavailable);
        try {
            if (checkProblem) {
                var response = get(path);
                var problem = json.readTree(response.body());
                check(response.statusCode() == 503 && problem.path("status").asInt() == 503
                                && problem.path("type").asText().equals("urn:magrathea-git:problem:review-storage-unavailable")
                                && !response.body().contains(head) && !response.body().contains(hosted.toString()),
                        "Expected a sanitized temporary problem from the recorded comparison");
            }
            var checkpoint = browser.markObservations();
            activateInlinePage(button);
            waitForRead(checkpoint, path, 503);
            browser.waitForExpression("!!document.querySelector('" + FILES_PANEL + " [role=alert]')",
                    "Files changed reports temporary unavailability");
            check(Boolean.TRUE.equals(browser.evaluate("!!" + FILES_RETRY
                            + " && !document.querySelector('.review-diff-file, [data-inline-comment], [data-inline-editor]')")),
                    "Files changed did not offer an explicit retry for the failed page or retained old data");
        } finally {
            Files.move(unavailable, hosted);
        }
    }

    private void waitForRead(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, String path, int status) {
        check(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream()
                .anyMatch(response -> response.pathAndQuery().equals(path) && response.status() == status),
                "The exact review files request returns HTTP " + status), "Missing HTTP " + status + " for " + path);
    }

    private void appendLeftComments(int count) throws Exception {
        for (int i = 0; i < count; i++) {
            check(post(UUID.randomUUID().toString(), target, "README.md", "LEFT", 1).statusCode() == 200,
                    "Failed to append to the left side");
        }
    }

    void refusals() throws Exception {
        try (var store=new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:"+database,1,8)) {
            store.setViewPermission(repository,review,principal,false).block();
        }
        check(get(resource()+"/files").statusCode()==403 && post(key,target,"README.md","RIGHT",1).statusCode()==403
                && post(UUID.randomUUID().toString(),target,"README.md","LEFT",1).statusCode()==403,"Revoked grant disclosed review activity");
        try (var db=DriverManager.getConnection("jdbc:sqlite:"+database);var query=db.createStatement();var row=query.executeQuery("SELECT COUNT(*) FROM pull_request_comment")) {
            check(row.next() && row.getInt(1)==26,"Rejected commands changed conversation");
        }
    }
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
}
