package works.magrathea.git.acceptance.reqweb003;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

record ReviewEvidenceJourney(ReqWeb003CdpBrowser browser, URI origin, String repository, String review,
        String head, String target, Path data, Path hosted, String actor) {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final String SOURCE_CHANGE = "[data-approval-change=source]";
    private static final String TARGET_CHANGE = "[data-approval-change=target]";
    private String resource() { return "/api/repositories/"+repository+"/pull-requests/"+review; }
    private HttpResponse<String> get(String path) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(origin.resolve(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> put(String path, Map<String,String> body) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(origin.resolve(path)).header("Content-Type","application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build(), HttpResponse.BodyHandlers.ofString());
    }

    private void expand(boolean reload) {
        if (reload) browser.reload();
        browser.waitForText("Review status");
        browser.keyboardActivate("document.querySelector('[data-review-evidence] > summary')","Read review status");
        browser.waitForExpression("!!document.querySelector('[data-evidence-current]')","Current observed revision");
    }

    private JsonNode item(String kind, String name) throws Exception {
        for (var row : JSON.readTree(get(resource()+"/evidence").body()).path("items")) {
            if (kind.equals(row.path("kind").asText()) && name.equals(row.path("name").asText())) return row;
        }
        throw new AssertionError("Missing "+kind+" evidence for "+name);
    }

    void approve() throws Exception {
        var detail = JSON.readTree(get(resource()).body());
        check(origin.resolve(resource()+"/evidence").toString().equals(detail.path("_links").path("urn:magrathea-git:rel:review-evidence").path("href").asText()),
                "Review lacks the scoped evidence relation");
        expand(false);
        browser.waitForText(head);
        browser.waitForText(target);
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-approval-change]')")),
                "The review offered an approval comparison before the viewer approved");
        browser.keyboardActivate("document.querySelector('[data-approve-revision]')","Approve this exact revision");
        browser.waitForExpression("document.querySelector('[data-evidence-kind=APPROVAL]')?.innerText.includes('Current')","Current approval");
        var approval = item("APPROVAL",actor);
        check(head.equals(approval.path("source").asText()) && target.equals(approval.path("target").asText()),"Wrong approved pair");
        check(put(resource()+"/evidence/approval",Map.of("source",head,"target",target)).statusCode()==200,"Same approval failed");
        check(JSON.readTree(get(resource()+"/evidence").body()).path("items").size()==1,"Duplicate approval");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-approval-change]')")),
                "A current approval offered a comparison with itself");
    }

    private int command(String commit,String status) {
        var buffer = new ByteArrayOutputStream();
        try (var out = new PrintStream(buffer)) {
            var result = MagratheaGitApplication.launch(new String[]{"review-check","record","--data-dir",data.toString(),
                    "--repository",repository,"--review",review,"--source",commit,"--name","build","--status",status},
                    InputStream.nullInputStream(), () -> { throw new AssertionError("Unexpected prompt"); },out,out,
                    () -> { throw new AssertionError("Check command fell through to web startup"); });
            check(result.osLocalCommand(),"Command selection");
            return result.exitCode();
        }
    }

    void report() {
        check(command(target,"SUCCESS")!=0,"Unobserved check accepted");
        check(command(head,"PENDING")==0 && command(head,"FAILURE")==0 && command(head,"SUCCESS")==0,"Unable to record check results");
    }

    void readCheck() throws Exception {
        browser.setViewport(390,850,true);
        expand(true);
        browser.waitForExpression("document.querySelector('[data-evidence-kind=CHECK]')?.innerText.includes('Success')","Stored check in browser");
        var row = item("CHECK","build");
        check(row.path("source").asText().equals(head) && row.path("validity").asText().equals("CURRENT")
                && row.path("reporter").asText().equals(actor),"Lost check provenance or tested commit");
    }

    private void move(String ref, String oldId, String newId) throws Exception {
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            var update = repo.updateRef(ref);
            update.setExpectedOldObjectId(ObjectId.fromString(oldId));
            update.setNewObjectId(ObjectId.fromString(newId));
            update.setForceUpdate(true);
            var result=update.update();
            check(result==org.eclipse.jgit.lib.RefUpdate.Result.FORCED || result==org.eclipse.jgit.lib.RefUpdate.Result.FAST_FORWARD,"Git ref did not move");
        }
    }

    void moveBranches() throws Exception {
        String targetRef = "refs/heads/topic/reader's-choice";
        move(targetRef,target,head);
        expand(true);
        browser.waitForExpression("!!document.querySelector('[data-approve-revision]')", "A changed target can be approved");
        move(targetRef,head,target);
        browser.keyboardActivate("document.querySelector('[data-approve-revision]')","Attempt approval from the previous observation");
        browser.waitForText("The review changed.");
        check(item("APPROVAL",actor).path("source").asText().equals(head) && item("APPROVAL",actor).path("target").asText().equals(target),
                "Stale browser approval overwrote the original evidence");
        move(targetRef,target,head);
        expand(true);
        browser.waitForExpression("document.querySelector('[data-evidence-kind=APPROVAL]')?.innerText.includes('Stale')","Target movement invalidates review");
        check(item("CHECK","build").path("validity").asText().equals("CURRENT"),"A target-only change invalidated a source check");
        checkComparisonLink(TARGET_CHANGE, target, head);
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + SOURCE_CHANGE + "')")),
                "A target-only move offered a source comparison");
        move("refs/heads/main",head,target);
        expand(true);
        browser.waitForExpression("document.querySelector('[data-evidence-kind=CHECK]')?.innerText.includes('Stale')","Source movement invalidates check");
    }

    void compareChangesSinceApproval() throws Exception {
        var evidence = JSON.readTree(get(resource() + "/evidence").body());
        check(head.equals(evidence.path("previousApproval").path("source").asText())
                && target.equals(evidence.path("previousApproval").path("target").asText()),
                "The evidence did not retain the viewer's exact stale approval");
        check(!JSON.readTree(get(resource() + "/checks").body()).has("previousApproval"),
                "The checks collection disclosed the approval projection");
        checkComparisonLink(SOURCE_CHANGE, head, target);
        checkComparisonLink(TARGET_CHANGE, target, head);
        checkNativeChanges(head, target);
        checkNativeChanges(target, head);
        move("refs/heads/main", target, head);
        try {
            browser.keyboardActivate("document.querySelector('" + SOURCE_CHANGE + "')", "Compare the source since my approval");
            browser.waitForExpression("location.hash === '" + comparisonHash(head, target) + "'"
                    + " && !!document.querySelector('[data-comparison-files]')", "The pinned direct comparison opens by keyboard after the ref moves");
            browser.waitForText("README.md");
        } finally {
            move("refs/heads/main", head, target);
        }
        browser.back();
        browser.waitForText("Review status");
        expand(false);
        checkComparisonLink(SOURCE_CHANGE, head, target);
    }

    private void checkComparisonLink(String selector, String before, String after) {
        check(comparisonHash(before, after).equals(browser.evaluate("document.querySelector('" + selector + "')?.getAttribute('href')")),
                "The review did not link the approved commit to the observed commit for " + selector);
    }

    private String comparisonHash(String before, String after) {
        return "#/repositories/" + repository + "/compare/" + before + "/" + after + "/direct";
    }

    private void checkNativeChanges(String before, String after) throws Exception {
        var git = new ProcessBuilder("git", "--git-dir", hosted.toString(), "diff", "--name-only", "--no-renames", before, after)
                .redirectErrorStream(true).start();
        try {
            check(git.waitFor(10, TimeUnit.SECONDS) && git.exitValue() == 0, "Native Git could not compare the review snapshots");
            List<String> expected = new String(git.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList();
            var comparison = get("/api/repositories/" + repository + "/compare?base=" + before + "&head=" + after + "&method=direct");
            check(comparison.statusCode() == 200, "The fixed comparison was unavailable");
            var paths = JSON.readTree(comparison.body()).path("changes").valueStream().map(row -> row.path("path").asText()).toList();
            check(!expected.isEmpty() && paths.equals(expected), "The review comparison does not match native Git: " + paths);
        } finally {
            if (git.isAlive()) git.destroyForcibly().waitFor();
        }
    }

    void pagesAndMissingBranch() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:"+data.resolve("pull-requests.sqlite"));
                var insert = db.prepareStatement("INSERT INTO pull_request_check(repository_id,pull_request_id,check_name,status) VALUES(?,?,?,'SUCCESS')")) {
            insert.setString(1,repository);
            insert.setString(2,review);
            for (int n=0; n<25; n++) {
                insert.setString(3, "unbound / " + String.format("%02d", n));
                insert.executeUpdate();
            }
        }
        expand(true);
        browser.waitForText("Next results");
        browser.keyboardActivate("Array.from(document.querySelectorAll('[data-review-evidence] button')).find(b=>b.textContent==='Next results')","Next evidence page");
        browser.waitForText("unbound / 24");
        check(Boolean.TRUE.equals(browser.evaluate("document.querySelectorAll('[data-evidence-kind]').length===2 && !document.querySelector('[data-evidence-kind=APPROVAL]')")),
                "Browser mixed evidence pages");
        browser.waitForText("Commit unverified");
        checkComparisonLink(SOURCE_CHANGE, head, target);
        checkComparisonLink(TARGET_CHANGE, target, head);
        var continued = JSON.readTree(get(resource()+"/evidence?afterKind=APPROVAL&afterName="+actor).body());
        check(head.equals(continued.path("previousApproval").path("source").asText()),
                "The personal approval disappeared past its evidence page");
        checkLegacyOwnApprovalIsNotCompared();
        check(get(resource()+"/evidence?afterKind=CHECK&afterName=missing").statusCode()==404, "Unknown evidence cursor accepted");
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            var ref = repo.updateRef("refs/heads/topic/reader's-choice");
            ref.setExpectedOldObjectId(ObjectId.fromString(head));
            ref.setForceUpdate(true);
            check(ref.delete()==org.eclipse.jgit.lib.RefUpdate.Result.FORCED, "Target was not removed");
            browser.reload();
            browser.waitForText("Review status");
            browser.keyboardActivate("document.querySelector('[data-review-evidence] > summary')","Read evidence without target");
            browser.waitForText("Current branch commits are unavailable.");
            check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-approve-revision]')")), "Unavailable branches offered approval");
            var unavailable = JSON.readTree(get(resource()+"/evidence").body());
            check(!unavailable.path("viewerApprovedCurrentRevision").asBoolean(true)
                    && !unavailable.has("previousApproval")
                    && Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-approval-change]')"))
                    && item("CHECK","build").path("validity").asText().equals("UNAVAILABLE"), "Missing branch treated as verified");
            var restore = repo.updateRef("refs/heads/topic/reader's-choice");
            restore.setNewObjectId(ObjectId.fromString(head));
            check(restore.update()==org.eclipse.jgit.lib.RefUpdate.Result.NEW, "Target was not restored");
        }
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private void checkLegacyOwnApprovalIsNotCompared() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:"+data.resolve("pull-requests.sqlite"));
                var legacy = db.prepareStatement("""
                        UPDATE pull_request_approval SET observed_target=?
                        WHERE repository_id=? AND pull_request_id=? AND reviewer_id=?
                        """);
                var other = db.prepareStatement("""
                        INSERT INTO pull_request_approval(repository_id,pull_request_id,reviewer_id,observed_source,observed_target)
                        VALUES(?,?,?,?,?)
                        """)) {
            legacy.setString(2, repository);
            legacy.setString(3, review);
            legacy.setString(4, actor);
            other.setString(1, repository);
            other.setString(2, review);
            other.setString(3, "different-reviewer");
            other.setString(4, head);
            other.setString(5, target);
            other.executeUpdate();
            try {
                legacy.setString(1, null);
                check(legacy.executeUpdate() == 1, "Cannot prepare legacy approval");
                expand(true);
                browser.waitForText("Commit unverified");
                check(!JSON.readTree(get(resource()+"/evidence").body()).has("previousApproval")
                        && Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-approval-change]')")),
                        "A legacy or other reviewer's approval was substituted for the viewer's verified pair");
            } finally {
                legacy.setString(1, target);
                legacy.executeUpdate();
            }
        }
    }

    void rejections() throws Exception {
        String href = resource()+"/evidence/approval";
        check(put(href,Map.of("source",head,"target",target)).statusCode()==409,"Approved a stale displayed pair");
        check(put(href,Map.of("source",target,"target",head,"reviewer","other")).statusCode()==400,"Accepted caller-supplied reviewer");
        try (var store = new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:"+data.resolve("pull-requests.sqlite"),1,8)) {
            store.setReadPermission(repository,actor,false).block();
            var readOnly = JSON.readTree(get(resource()+"/evidence").body());
            check(readOnly.path("items").size()==25 && !readOnly.path("_links").has("urn:magrathea-git:rel:approve-revision")
                    && put(href,Map.of("source",target,"target",head)).statusCode()==403, "Viewing alone allowed an approval");
            store.setReadPermission(repository,actor,true).block();
            store.setClosePermission(repository, review, actor, true).block();
            store.close(repository, review, actor).block();
            check(get(resource()+"/evidence").statusCode()==200 && put(href,Map.of("source",target,"target",head)).statusCode()==409,
                    "Closed review did not retain read-only evidence");
            store.setViewPermission(repository,review,actor,false).block();
        }
        check(get(resource()+"/evidence").statusCode()==403 && put(href,Map.of("source",target,"target",head)).statusCode()==403,"Revoked grant disclosed or changed evidence");
    }

    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
}
