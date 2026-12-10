package works.magrathea.git.acceptance.reqweb003;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.DriverManager;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeCommand;
import works.magrathea.git.code.review.application.ExecutePullRequestMergeUseCase;
import works.magrathea.git.code.review.infrastructure.LocalBarePullRequestMergeAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestMergeStore;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

final class WebOpenedMergeJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final ReviewMergeAssessmentJourney fixture;
    private final HttpClient client = HttpClient.newHttpClient();
    private final String key = UUID.randomUUID().toString();
    private JsonNode opening;
    private String review;
    private String submitted;
    private String result;
    private boolean sourceRefused;
    private String competing;

    WebOpenedMergeJourney(ReviewMergeAssessmentJourney fixture) { this.fixture = fixture; }

    String reviewId() { return review; }

    void checkCommitAssociations(CommitReviewJourney related) throws Exception {
        related.checkMerged(fixture.repository(), fixture.initialSource(), submitted, result, review);
    }

    private String collection() { return "/api/repositories/" + fixture.repository() + "/pull-requests"; }
    private String jdbc() { return "jdbc:sqlite:" + fixture.data().resolve("pull-requests.sqlite"); }

    private JsonNode submitOpening() throws Exception {
        var body = JSON.writeValueAsString(Map.of("sourceRef", fixture.sourceRef(), "targetRef", fixture.targetRef(),
                "title", "Merge the revised change"));
        var request = HttpRequest.newBuilder(fixture.origin().resolve(collection())).header("Content-Type", "application/json")
                .header("Idempotency-Key", key).POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return read(request);
    }

    private JsonNode read(HttpRequest request) throws Exception {
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        check(response.statusCode() == 200, request.uri() + " returned " + response.statusCode());
        return JSON.readTree(response.body());
    }

    void open() throws Exception {
        opening = submitOpening();
        review = opening.path("pullRequestId").asText();
        check(!review.isBlank() && "OPEN".equals(opening.path("status").asText()), "Missing opening receipt");
        submitted = fixture.change("submitted.txt", "Reviewed after opening\n");
        check(!submitted.equals(fixture.initialSource()), "The submitted source never advanced");
    }

    void attemptWithMovingSource() throws Exception {
        try (var merge = new SqlitePullRequestMergeStore(jdbc(), 1, 8);
                var policy = new LocalBareGovernanceGitStore(fixture.data().resolve("governance.git"));
                var hosted = new LocalBarePullRequestMergeAdapter(fixture.git().getParent())) {
            merge.initialize().block();
            merge.setMergePermission(fixture.repository(), fixture.actor(), true).block();
            recordEvidence(submitted);
            competing = hosted.createCommit(fixture.repository(), List.of(submitted), "Independent source writer").block();
            try {
                var service = new ExecutePullRequestMergeUseCase(policy, policy, merge, merge,
                        cmd -> hosted.prepare(cmd).flatMap(prepared -> hosted.compareAndSetRef(fixture.repository(),
                                fixture.sourceRef(), Optional.of(submitted), competing).thenReturn(prepared)), merge);
                service.execute(command(policy)).block();
            } catch (IllegalStateException refused) {
                check(refused.getMessage().contains("compare-and-set"), "Unexpected refusal: " + refused);
                sourceRefused = true;
            }
        }
    }

    void verifyRefusal() throws Exception {
        check(sourceRefused, "The prepared merge was published after an independent writer replaced its source");
        try (var hosted = new LocalBarePullRequestMergeAdapter(fixture.git().getParent());
                var merge = new SqlitePullRequestMergeStore(jdbc(), 1, 8)) {
            check(fixture.target().equals(hosted.ref(fixture.repository(), fixture.targetRef()).block())
                    && competing.equals(hosted.ref(fixture.repository(), fixture.sourceRef()).block())
                    && merge.findAudits(fixture.repository(), review).block().isEmpty(), "The failed ref transaction had side effects");
        }
        var detail = read(HttpRequest.newBuilder(fixture.origin().resolve(collection() + "/" + review)).GET().build());
        check("OPEN".equals(detail.path("status").asText()), "The failed publication did not preserve the open review");
    }

    private ExecutePullRequestMergeCommand command(LocalBareGovernanceGitStore policy) {
        var binding = policy.verify(fixture.repository()).block().binding();
        return new ExecutePullRequestMergeCommand(fixture.repository(), review, fixture.actor(), binding.revision(),
                binding.semanticHash(), submitted, fixture.target(), MergeStrategy.MERGE_COMMIT);
    }

    void execute() throws Exception {
        var repository = fixture.repository();
        var actor = fixture.actor();
        submitted = competing;
        try (var reviews = new SqlitePullRequestRepositoryAdapter(jdbc(), 1, 8);
                var merge = new SqlitePullRequestMergeStore(jdbc(), 1, 8);
                var policy = new LocalBareGovernanceGitStore(fixture.data().resolve("governance.git"));
                var hosted = new LocalBarePullRequestMergeAdapter(fixture.git().getParent())) {
            merge.initialize().block();
            merge.setMergePermission(repository, actor, true).block();
            var command = command(policy);
            var service = new ExecutePullRequestMergeUseCase(policy, policy, merge, merge, hosted, merge);
            recordEvidence(fixture.initialSource());
            denied(service, command, "denied by the exact active profile");
            recordEvidence(submitted);
            reviews.setViewPermission(repository, review, actor, false).block();
            denied(service, command, "Current pull request is unavailable");
            check(fixture.target().equals(hosted.ref(repository, fixture.targetRef()).block())
                    && merge.findAudits(repository, review).block().isEmpty(), "A refused command changed Git or the audit");
            reviews.setViewPermission(repository, review, actor, true).block();
            var receipt = service.execute(command).block();
            result = receipt.newObjectId();
            check(List.of(fixture.target(), submitted).equals(hosted.parentObjectIds(repository, result).block())
                    && result.equals(hosted.ref(repository, fixture.targetRef()).block()), "Wrong merged Git revision");
        }
        OpeningReviewJourney.finishHostedFixture(fixture.git());
    }

    private static void denied(ExecutePullRequestMergeUseCase service, ExecutePullRequestMergeCommand command, String reason) {
        try {
            service.execute(command).block();
            throw new AssertionError("An inadmissible submitted revision changed the target");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains(reason), "Unexpected refusal: " + expected);
        }
    }

    private void recordEvidence(String source) throws Exception {
        try (var db = DriverManager.getConnection(jdbc());
                var approval = db.prepareStatement("""
                        INSERT OR REPLACE INTO pull_request_approval(repository_id,pull_request_id,reviewer_id,observed_source,observed_target)
                        VALUES (?,?,?,?,?)
                        """);
                var tested = db.prepareStatement("""
                        INSERT OR REPLACE INTO pull_request_check(repository_id,pull_request_id,check_name,observed_source,status)
                        VALUES (?,?,?,?,'SUCCESS')
                        """)) {
            db.setAutoCommit(false);
            for (String reviewer : List.of("reviewer-1", "reviewer-2")) {
                approval.setString(1, fixture.repository()); approval.setString(2, review);
                approval.setString(3, reviewer); approval.setString(4, source); approval.setString(5, fixture.target());
                approval.executeUpdate();
            }
            for (String name : List.of("build", "security")) {
                tested.setString(1, fixture.repository()); tested.setString(2, review);
                tested.setString(3, name); tested.setString(4, source); tested.executeUpdate();
            }
            db.commit();
        }
    }

    void verify() throws Exception {
        try (var store = new SqlitePullRequestMergeStore(jdbc(), 1, 8)) {
            store.initialize().block();
            var audits = store.findAudits(fixture.repository(), review).block();
            check(audits.size() == 1 && submitted.equals(audits.getFirst().sourceTip())
                    && fixture.target().equals(audits.getFirst().oldTargetObjectId()) && result.equals(audits.getFirst().newTargetObjectId()),
                    "Lost the exact executed revision after reopening storage");
        }
        var detail = read(HttpRequest.newBuilder(fixture.origin().resolve(collection() + "/" + review)).GET().build());
        check(review.equals(detail.path("pullRequestId").asText()) && "MERGED".equals(detail.path("status").asText())
                && fixture.initialSource().equals(detail.path("sourceTip").asText())
                && fixture.target().equals(detail.path("targetTip").asText()), "Web detail lost its original comparison or merged lifecycle");
        var files = read(HttpRequest.newBuilder(fixture.origin().resolve(collection() + "/" + review + "/files")).GET().build());
        check(fixture.initialSource().equals(files.path("head").asText()) && fixture.target().equals(files.path("target").asText()),
                "The recorded changes page switched to the submitted revision");
        check(opening.equals(submitOpening()), "Replaying the original opening returned a different receipt");
        var evidence = read(HttpRequest.newBuilder(fixture.origin().resolve(collection() + "/" + review + "/evidence")).GET().build());
        check("MERGED".equals(evidence.path("requirements").path("state").asText()) && !evidence.hasNonNull("mergeAssessment"),
                "The web requirements describe a merged review as " + evidence.path("requirements").path("state").asText());
        try (var reviews = new SqlitePullRequestRepositoryAdapter(jdbc(), 1, 8)) {
            reviews.setClosePermission(fixture.repository(), "other-target", fixture.actor(), true).block();
            reviews.close(fixture.repository(), "other-target", fixture.actor()).block();
        }
        var closed = read(HttpRequest.newBuilder(fixture.origin().resolve(collection() + "/other-target/evidence")).GET().build());
        check("CLOSED".equals(closed.path("requirements").path("state").asText()), "Closing another review reported a merge");
        fixture.browser().navigate(fixture.origin() + "/#/repositories/" + fixture.repository() + "/pull-requests/" + review);
        fixture.browser().waitForText("Merge the revised change");
        fixture.browser().waitForText("MERGED");
        fixture.browser().waitForText("No further approvals are needed for this merged pull request.");
    }

    private Map<String,Object> webSubmission;

    void readyForWebMerge() throws Exception {
        try (var merge = new SqlitePullRequestMergeStore(jdbc(), 1, 8);
                var policy = new LocalBareGovernanceGitStore(fixture.data().resolve("governance.git"))) {
            merge.initialize().block();
            recordEvidence(submitted);
            var accepted = command(policy);
            webSubmission = Map.of("source", submitted, "target", fixture.target(), "bindingRevision",
                    accepted.acceptedBindingRevision(), "semanticHash", accepted.acceptedSemanticHash(), "strategy", "MERGE_COMMIT");
        }
        fixture.browser().setViewport(1440,900,false);
        fixture.browser().navigate(fixture.origin() + "/#/repositories/" + fixture.repository() + "/pull-requests/" + review);
        fixture.browser().waitForText("Git can combine these commits without conflicts.");
    }

    void cancelConfirmation() throws Exception {
        action("merge-request");
        fixture.browser().waitForText("Confirm merge");
        captureConfirmation("desktop");
        fixture.browser().keyboardActivate("document.querySelector('[data-cancel-merge]')", "Cancel merge");
        check(Boolean.TRUE.equals(fixture.browser().evaluate("document.activeElement.matches('[data-merge-request]')")), "Cancellation lost focus");
        check(!shown("confirm-merge") && shown("merge-request"), "Cancellation did not restore the merge control");
        unchanged();
    }

    void revokeBeforeConfirmation() throws Exception {
        action("merge-request");
        catalogGrant(false);
        action("confirm-merge");
        fixture.browser().waitForExpression("!document.querySelector('[data-confirm-merge]') && "
                + "(!document.body.innerText.includes('Merge the revised change'))", "revoked repository hides review details");
        check(postMerge().statusCode()==404, "Revoked catalog access disclosed the review");
        unchanged();
    }

    void confirmInBrowser() throws Exception {
        catalogGrant(true);
        fixture.browser().setViewport(390,844,true);
        fixture.browser().reload();
        fixture.browser().waitForText("Merge pull request");
        action("merge-request");
        check(Boolean.TRUE.equals(fixture.browser().evaluate("document.documentElement.scrollWidth <= innerWidth")), "Merge confirmation exceeds the mobile viewport");
        captureConfirmation("mobile");
        action("confirm-merge");
        fixture.browser().waitForText("Status: MERGED");
        fixture.browser().reload();
        fixture.browser().waitForText("No further approvals are needed for this merged pull request.");
        check(!shown("merge-request"), "A merged review still offers a new merge");
        try (var hosted = new LocalBarePullRequestMergeAdapter(fixture.git().getParent())) {
            result = hosted.ref(fixture.repository(), fixture.targetRef()).block();
            check(List.of(fixture.target(), submitted).equals(hosted.parentObjectIds(fixture.repository(), result).block()),
                    "Web command did not publish the approved two-parent result");
        }
        verify();
    }

    void replayWebMerge() throws Exception {
        repeatReceipt();
        catalogGrant(false);
        check(postMerge().statusCode()==404, "Revoked replay returned the prior receipt");
    }

    void repeatReceipt() throws Exception {
        var replay = postMerge();
        check(replay.statusCode()==200 && result.equals(JSON.readTree(replay.body()).path("newObjectId").asText()), "Wrong replay receipt");
        try (var store = new SqlitePullRequestMergeStore(jdbc(), 1, 8)) {
            check(store.findAudits(fixture.repository(),review).block().size()==1, "Replay appended a second audit");
        }
    }

    private String laterTarget;

    void delayCompletion() throws Exception {
        try (var db = DriverManager.getConnection(jdbc()); var ddl = db.createStatement()) {
            ddl.executeUpdate("""
                    CREATE TRIGGER simulate_unavailable_completion BEFORE UPDATE OF completed ON pull_request_merge_publication
                    WHEN NEW.completed=1 BEGIN SELECT RAISE(ABORT,'Temporary completion failure'); END
                    """);
        }
        action("merge-request");
        action("confirm-merge");
        fixture.browser().waitForText("Merge result unconfirmed");
        try (var db = DriverManager.getConnection(jdbc()); var ddl = db.createStatement()) {
            ddl.executeUpdate("DROP TRIGGER simulate_unavailable_completion");
        }
        try (var hosted = new LocalBarePullRequestMergeAdapter(fixture.git().getParent())) {
            result = hosted.ref(fixture.repository(), fixture.targetRef()).block();
            check(List.of(fixture.target(),submitted).equals(hosted.parentObjectIds(fixture.repository(),result).block()),"Missing original Git update");
            laterTarget = hosted.createCommit(fixture.repository(),List.of(result),"Advance after the web confirmation").block();
            hosted.compareAndSetRef(fixture.repository(),fixture.targetRef(),Optional.of(result),laterTarget).block();
        }
        OpeningReviewJourney.finishHostedFixture(fixture.git());
    }

    void offerRecovery() throws Exception {
        java.nio.file.Files.move(fixture.data().resolve("governance.git"), fixture.data().resolve("offline-governance.git"));
        fixture.browser().reload();
        fixture.browser().waitForText("Recover confirmed merge");
        check(!shown("merge-request") && shown("recover-merge"), "The pending merge was offered as a new mutation");
        fixture.browser().waitForText("Merge requirements unavailable");
        fixture.browser().evaluate("document.querySelector('[data-recover-merge]').scrollIntoView({block:'center'})");
        fixture.browser().screenshot(java.nio.file.Path.of("/tmp/magrathea-web059-recovery.png"));
    }

    void refuseClosingPending() throws Exception {
        var detailPath = fixture.origin().resolve(collection() + "/" + review);
        var detail = read(HttpRequest.newBuilder(detailPath).GET().build());
        var close = client.send(HttpRequest.newBuilder(java.net.URI.create(detailPath + "/close"))
                .PUT(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        check(close.statusCode() == 409 && close.body().contains("urn:magrathea-git:problem:review-close-conflict")
                && "OPEN".equals(detail.path("status").asText())
                && !detail.path("_links").has("urn:magrathea-git:rel:close-pull-request"),
                "A pending merge allowed closure or advertised a competing mutation");
        try (var store = new SqlitePullRequestMergeStore(jdbc(), 1, 8)) {
            var pending = store.find(fixture.repository(), review).block();
            check(pending != null && !pending.completed(), "Closing lost the pending publication");
        }
    }

    void finishRecovery() throws Exception {
        recover();
        replayWebMerge();
    }

    void recover() throws Exception {
        action("recover-merge");
        fixture.browser().waitForText("Status: MERGED");
        try (var hosted = new LocalBarePullRequestMergeAdapter(fixture.git().getParent())) {
            check(laterTarget.equals(hosted.ref(fixture.repository(),fixture.targetRef()).block()), "Recovery replaced a later target");
        }
        java.nio.file.Files.move(fixture.data().resolve("offline-governance.git"), fixture.data().resolve("governance.git"));
        verify();
    }

    void verifyDiscard() throws Exception {
        unchanged();
        try (var store = new SqlitePullRequestMergeStore(jdbc(),1,8)) {
            check(store.find(fixture.repository(),review).block()==null, "Definitively refused publication remained pending");
        }
    }

    void probePublication(works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort.PublicationGuard guard,
            boolean revoke) throws Exception {
        if (!revoke) catalogGrant(true);
        var competingRepository = UUID.randomUUID().toString();
        try (var store = new SqlitePullRequestMergeStore(jdbc(),1,8);
                var governance = new LocalBareGovernanceGitStore(fixture.data().resolve("governance.git"))) {
            var accepted = command(governance);
            var binding = governance.verify(fixture.repository()).block().binding();
            var competingBinding = new works.magrathea.git.governance.repository.application.RepositoryProfileBinding(
                    competingRepository,1,binding.family(),binding.version(),binding.semanticHash());
            try (var git = new LocalBarePullRequestMergeAdapter(fixture.git().getParent(), (cmd, attempt, update) ->
                    reactor.core.publisher.Mono.fromCallable(() -> {
                        if (revoke) catalogGrant(false);
                        return true;
                    }).then(guard.publish(cmd,attempt,() -> {
                        if (!revoke) {
                            writerExcluded("jdbc:sqlite:"+fixture.data().resolve("namespace-catalog.sqlite"));
                            writerExcluded(jdbc());
                            try {
                                governance.create(competingBinding).block();
                                throw new AssertionError("Governance writer raced the hosted Git update");
                            } catch (LocalBareGovernanceGitStore.BindingUnavailable expected) {
                                // An independent JVM must still observe the OS lock after the in-process contender exits.
                                GovernanceWriterProbe.requireExcluded(fixture.data().resolve("governance.git"), competingBinding);
                            }
                        }
                        return update.call();
                    })))) {
                var service = new ExecutePullRequestMergeUseCase(governance,governance,store,store,git,store);
                if (revoke) {
                    try {
                        service.execute(accepted).block();
                        throw new AssertionError("Publication proceeded after the catalog revoked access");
                    } catch (works.magrathea.git.code.review.application.ConfirmReviewMerge.Unavailable expected) { }
                } else {
                    result=service.execute(accepted).block().newObjectId();
                    check(result.equals(git.ref(fixture.repository(),fixture.targetRef()).block()),"Fenced Git update missing");
                    check(governance.create(competingBinding).block().equals(competingBinding),"Governance writer failed after publication");
                    fixture.browser().reload();
                    verify();
                }
            }
        }
    }

    private static void writerExcluded(String jdbc) throws Exception {
        try (var db = DriverManager.getConnection(jdbc); var tx = db.createStatement()) {
            tx.execute("PRAGMA busy_timeout=0");
            try {
                tx.execute("BEGIN IMMEDIATE");
                tx.execute("ROLLBACK");
                throw new AssertionError("Competing writer entered during Git publication");
            } catch (java.sql.SQLException busy) {
                check(busy.getErrorCode()==5 || busy.getErrorCode()==6, "Unexpected writer error: "+busy);
            }
        }
    }

    private HttpResponse<String> postMerge() throws Exception {
        return client.send(HttpRequest.newBuilder(fixture.origin().resolve(collection()+"/"+review+"/merge"))
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(webSubmission)))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private void catalogGrant(boolean grant) throws Exception {
        String sql = grant ? "INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,'REPOSITORY_READ')"
                : "DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_READ'";
        try (var db = DriverManager.getConnection("jdbc:sqlite:"+fixture.data().resolve("namespace-catalog.sqlite"));
                var update = db.prepareStatement(sql)) {
            update.setString(1,fixture.actor()); update.setString(2,fixture.repository());
            check(update.executeUpdate()==1, "Catalog grant did not change");
        }
    }

    private void unchanged() throws Exception {
        try (var hosted = new LocalBarePullRequestMergeAdapter(fixture.git().getParent());
                var store = new SqlitePullRequestMergeStore(jdbc(), 1, 8);
                var reviews = new SqlitePullRequestRepositoryAdapter(jdbc(),1,8)) {
            check(fixture.target().equals(hosted.ref(fixture.repository(),fixture.targetRef()).block())
                    && "OPEN".equals(reviews.load(fixture.repository(),review).block().status())
                    && store.findAudits(fixture.repository(),review).block().isEmpty(),"An unaccepted web merge changed durable state");
        }
    }

    private void captureConfirmation(String viewport) throws java.io.IOException {
        fixture.browser().evaluate("document.querySelector('[data-confirm-merge]').scrollIntoView({block:'center'})");
        fixture.browser().waitForText("into " + fixture.targetRef().substring("refs/heads/".length()) + " with a merge commit.");
        fixture.browser().screenshot(java.nio.file.Path.of("/tmp/magrathea-web058-"+viewport+".png"));
    }

    private boolean shown(String id) {
        return Boolean.TRUE.equals(fixture.browser().evaluate("!!document.querySelector('[data-"+id+"]')"));
    }

    private void action(String id) {
        check(shown(id), "Missing review control: "+id);
        fixture.browser().physicalClick("document.querySelector('[data-"+id+"]')", id);
    }

    private static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }
}
