package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.ReadReviewRequirements;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.ReviewRequirements;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestId;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.ClasspathBundledPolicyProfileLoader;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;

final class ReviewRequirementsJourney {
    private static final String SOURCE = "refs/heads/topic/reader's-choice";
    private static final String TARGET = "refs/heads/main";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String EVIDENCE_RETRY = "document.querySelector('[data-review-evidence-retry] button')";
    private static final String RESULTS = "document.querySelector('[data-review-evidence-results]')";
    private static final String SUMMARY = "document.querySelector('[data-review-requirements]')";
    private static final String REFERENCE = "document.querySelector('[data-review-evidence-reference] code')";
    private static final String STATUS = "document.querySelector('[data-review-evidence] > summary')";
    private static final String EVIDENCE_DATA = "document.querySelector('[data-evidence-kind], [data-evidence-current], "
            + "[data-approve-revision], [data-review-merge-assessment], [data-merge-request], [data-recover-merge], "
            + "[data-local-check-report], [aria-label=\"Required checks\"]')";
    private final String governed = UUID.randomUUID().toString();
    private final String review = "policy-review";
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path data;
    private final String actor;
    private final String source;
    private final String target;
    private final Path git;
    private URI continuation;
    private List<String> continuedNames;

    void retryEvidenceContinuation() throws Exception {
        recordSatisfyingEvidence();
        var page = JSON.readTree(get(review).body());
        continuation = URI.create(page.path("_links").path("next").path("href").asText());
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(continuation).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        check(response.statusCode() == 200, "The baseline continuation is unavailable");
        var names = new java.util.ArrayList<String>();
        JSON.readTree(response.body()).path("items").forEach(item -> names.add(item.path("name").asText()));
        continuedNames = List.copyOf(names);
        check(!continuedNames.isEmpty(), "A nonempty continuation is required");
        browser.setViewport(1440, 900, false);
        browser.reload();
        openStatus();
        busyEvidence(continuation, () -> browser.keyboardActivate(evidenceButton("Next results"), "Open the continued evidence window"));
        browser.keyboardActivate(STATUS, "Close the evidence disclosure");
        browser.keyboardActivate(STATUS, "Reopen the evidence disclosure");
        browser.waitForExpression("!!" + EVIDENCE_RETRY, "The continued retry survives collapsing the disclosure");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(EVIDENCE_RETRY, "Retry the selected evidence cursor");
        expectEvidenceResponse(checkpoint, continuation, 200);
        expectContinuedRows();
        browser.waitForExpression("document.activeElement === " + RESULTS, "Focus returns to the recovered evidence results");
    }

    void retryCollapsedRequirements() throws Exception {
        var detail = origin.resolve("/api/repositories/" + governed + "/pull-requests/" + review);
        browser.navigate("about:blank");
        browser.navigateWithStartupScript(origin + "/#/repositories/" + governed + "/pull-requests/" + review, """
                (() => {
                  const read = Response.prototype.json;
                  const gate = new Promise(resolve => window.releaseEvidenceDetail = resolve);
                  Response.prototype.json = async function (...args) {
                    const value = await read.apply(this, args);
                    if (this.ok && new URL(this.url).pathname === '%s') {
                      Response.prototype.json = read;
                      window.evidenceDetailReady = true;
                      await gate;
                    }
                    return value;
                  };
                })()
                """.formatted(detail.getRawPath()));
        browser.waitForExpression("window.evidenceDetailReady === true", "The selected real detail is held");
        var href = URI.create(detail + "/evidence");
        busyEvidence(href, () -> browser.evaluate("window.releaseEvidenceDetail()"));
        browser.waitForExpression("document.querySelector('[data-review-requirements]').contains(" + EVIDENCE_RETRY
                + ") && !document.querySelector('[data-review-evidence]').open",
                "The existing workspace shows the retry while Review status is collapsed");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(EVIDENCE_RETRY, "Retry merge requirements without opening Review status");
        expectEvidenceResponse(checkpoint, href, 200);
        browser.waitForText("2 of 2 required approvals");
        browser.waitForExpression("!document.querySelector('[data-review-evidence]').open && !" + EVIDENCE_RETRY,
                "Summary retry restores current requirements and keeps the disclosure collapsed");
    }

    void classifyEvidenceStoreContention(PullRequestReadService reviews, ReadReviewRequirements.GovernedPolicy governance) {
        try (var store = store()) {
            var query = new ReadReviewRequirements(reviews, governance, (scope, after, policy, mode, selection) -> Mono.fromCallable(() -> {
                var snapshot = new java.util.concurrent.atomic.AtomicReference<ReadReviewRequirements.Snapshot>();
                ReviewStoreLock.duringExclusiveRead("jdbc:sqlite:" + data.resolve("pull-requests.sqlite"), () ->
                        snapshot.set(store.evidenceUnderAdmission(scope, after, (id, sourceRef, targetRef) ->
                                new ReviewEvidence.Revision(source, target), policy, mode, selection)));
                return snapshot.get();
            }), (id, revision) -> Mono.error(new AssertionError("A blocked evidence snapshot reached Git merge preview")));
            var result = query.read(new ReviewEvidence.Scope(UUID.fromString(governed), review, actor), null).materialize().block();
            check(result != null && result.getThrowable() instanceof PullRequestReadService.ReviewReadUnavailable,
                    "Contention inside the snapshot was not translated by the Code Review application");
        }
    }

    void denyEvidenceRetry() throws Exception {
        browser.setViewport(390, 844, true);
        openStatus();
        busyEvidence(continuation, () -> browser.keyboardActivate(evidenceButton("Next results"), "Read continued evidence before revocation"));
        try (var store = store()) { store.setViewPermission(governed, review, actor, false).block(); }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(EVIDENCE_RETRY, "Retry evidence after individual access is revoked");
        expectEvidenceResponse(checkpoint, continuation, 403);
        browser.waitForExpression("!" + EVIDENCE_RETRY + " && !" + EVIDENCE_DATA
                + " && !document.querySelector('.pull-request-title,[data-review-conversation],[data-review-files]')"
                + " && document.querySelector('[data-review-workspace]').textContent.includes('do not have access')",
                "A denied evidence retry conceals the selected review and its former actions");
    }

    void recoverInternalContinuation() throws Exception {
        recordSatisfyingEvidence();
        var page = JSON.readTree(get(review).body());
        continuation = URI.create(page.path("_links").path("next").path("href").asText());
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(continuation).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        check(response.statusCode() == 200, "The baseline continuation is unavailable");
        var names = new java.util.ArrayList<String>();
        JSON.readTree(response.body()).path("items").forEach(item -> names.add(item.path("name").asText()));
        continuedNames = List.copyOf(names);
        check(!continuedNames.isEmpty(), "A nonempty continuation is required");
        browser.setViewport(1440, 900, false);
        browser.reload();
        openStatus();
        internalFailure(continuation, () -> browser.keyboardActivate(evidenceButton("Next results"), "Open continued evidence"), RESULTS);
        var reference = browser.evaluate(REFERENCE + ".textContent");
        browser.keyboardActivate(STATUS, "Close Review status");
        browser.keyboardActivate(STATUS, "Reopen Review status");
        check(reference.equals(browser.evaluate(REFERENCE + "?.textContent")), "Reopening discarded the pending evidence reference");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(EVIDENCE_RETRY, "Retry the original evidence cursor");
        expectEvidenceResponse(checkpoint, continuation, 200);
        expectContinuedRows();
        browser.waitForExpression("!" + REFERENCE + " && document.activeElement === " + RESULTS,
                "The recovered evidence clears the reference and restores focus");
    }

    void recoverInternalSummary() throws Exception {
        browser.setViewport(390, 844, true);
        var uri = origin.resolve("/api/repositories/" + governed + "/pull-requests/" + review + "/evidence");
        internalFailure(uri, browser::reload, SUMMARY);
        browser.waitForExpression("!document.querySelector('[data-review-evidence]').open", "Review status stays collapsed");
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(EVIDENCE_RETRY, "Retry the visible merge requirements");
        expectEvidenceResponse(checkpoint, uri, 200);
        browser.waitForText("2 of 2 required approvals");
        browser.waitForExpression("!" + REFERENCE + " && !document.querySelector('[data-review-evidence]').open"
                        + " && document.activeElement === " + SUMMARY,
                "The summary recovers and clears the reference without expanding Review status");
    }

    void denyInternalRetry() throws Exception {
        openStatus();
        internalFailure(continuation, () -> browser.keyboardActivate(evidenceButton("Next results"), "Read the selected continuation"), RESULTS);
        try (var store = store()) { store.setViewPermission(governed, review, actor, false).block(); }
        var checkpoint = browser.markObservations();
        browser.keyboardActivate(EVIDENCE_RETRY, "Retry evidence after view access is revoked");
        expectEvidenceResponse(checkpoint, continuation, 403);
        browser.waitForExpression("!" + REFERENCE + " && !" + EVIDENCE_RETRY + " && !" + EVIDENCE_DATA
                + " && !document.querySelector('.pull-request-title,[data-review-conversation],[data-review-files]')"
                + " && document.querySelector('[data-review-workspace]').textContent.includes('do not have access')",
                "Current denial conceals the selected review and its old operator reference");
    }

    private void internalFailure(URI uri, Runnable action, String container) throws Exception {
        InternalReadFailure.withMissingApprovals("jdbc:sqlite:" + data.resolve("pull-requests.sqlite"), records -> {
            var checkpoint = browser.markObservations();
            action.run();
            expectEvidenceResponse(checkpoint, uri, 500);
            browser.waitForExpression(SUMMARY + "?.innerText.includes('unavailable')", "The evidence request has failed");
            InternalReadFailure.requireLoggedReference(browser, REFERENCE, records);
            check(Boolean.TRUE.equals(browser.evaluate(container + ".contains(" + REFERENCE + ") && !!" + EVIDENCE_RETRY
                            + " && !" + EVIDENCE_DATA + " && !!document.querySelector('.pull-request-title')"
                            + " && " + container + ".innerText.includes('server log')"
                            + " && !/SQLITE|unavailable_review_page_fixture/.test(" + container + ".innerText)")),
                    "The affected evidence read presents its safe reference and retry in the visible scope");
        });
    }

    private void openStatus() {
        browser.waitForText("2 of 2 required approvals");
        browser.keyboardActivate(STATUS, "Open Review status");
        browser.waitForText("Next results");
    }

    private void busyEvidence(URI uri, Runnable action) throws Exception {
        ReviewStoreLock.duringExclusiveRead("jdbc:sqlite:" + data.resolve("pull-requests.sqlite"), () -> {
            var checkpoint = browser.markObservations();
            action.run();
            expectEvidenceResponse(checkpoint, uri, 503);
            browser.waitForText("Review status unavailable");
            check(Boolean.TRUE.equals(browser.evaluate("!!" + EVIDENCE_RETRY + " && !" + EVIDENCE_DATA
                            + " && !!document.querySelector('.pull-request-title')")),
                    "The evidence failure has no exact retry or still displays earlier evidence");
        });
    }

    private void expectContinuedRows() {
        var actual = browser.evaluate("Array.from(document.querySelectorAll('[data-evidence-kind] strong'), "
                + "node => node.textContent.replace(/^(Review by |Check · )/, ''))");
        check(continuedNames.equals(actual), "Retry did not restore the evidence rows at the original cursor");
    }

    private static String evidenceButton(String label) {
        return "[...document.querySelectorAll('[data-review-evidence] button')].find(button => button.textContent === '" + label + "')";
    }

    private void expectEvidenceResponse(ReqWeb003CdpBrowser.ObservationCheckpoint checkpoint, URI uri, int status) {
        String href = uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        check(browser.waitFor(() -> {
            var observed = browser.observationsSince(checkpoint);
            return observed.requests().stream().anyMatch(request -> href.equals(request.pathAndQuery()) && !request.authorizationPresent())
                    && observed.responses().stream().anyMatch(response -> href.equals(response.pathAndQuery()) && response.status() == status);
        }, "The selected no-login evidence request returns HTTP " + status), "No matching HTTP " + status + " for " + href);
    }

    ReviewRequirementsJourney(ReqWeb003CdpBrowser browser, URI origin, Path data, String actor, String source, String target) {
        this.browser = browser;
        this.origin = origin;
        this.data = data;
        this.actor = actor;
        this.source = source;
        this.target = target;
        git = data.resolve("hosted-repositories").resolve(Base64.getUrlEncoder().withoutPadding()
                .encodeToString(governed.getBytes(StandardCharsets.UTF_8)) + ".git");
    }

    static void verifyVanillaBypass(PullRequestReadService reviews, String repository, String review, String actor) {
        var query = new ReadReviewRequirements(reviews, (id, ref) -> {
            throw new AssertionError("Vanilla consulted Governance Git");
        }, (scope, cursor, policy, mode, selection) -> {
            check(policy instanceof ReviewRequirements.NoRequirements none && none.reason() == ReviewRequirements.State.NO_POLICY,
                    "Catalog kind did not select the vanilla path");
            return Mono.just(new ReadReviewRequirements.Snapshot(new ReviewEvidence.Page(scope, null, false, cursor, List.of(), false,
                    ReviewRequirements.notice(ReviewRequirements.State.NO_POLICY, null), null), true));
        }, (id, revision) -> { throw new AssertionError("Vanilla consulted the governed merge preview"); });
        check(query.read(new ReviewEvidence.Scope(UUID.fromString(repository), review, actor), null).block() != null,
                "Vanilla did not reach the admitted evidence reader");
    }

    private void openReview(String id, String expected) {
        browser.navigate(origin + "/#/repositories/" + governed + "/pull-requests/" + id);
        browser.waitForExpression("document.querySelector('[data-review-requirements]')?.innerText.includes('"+expected+"')",expected);
    }

    private HttpResponse<String> get(String id) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve("/api/repositories/"+governed+"/pull-requests/"+id+"/evidence")).GET().build();
        return HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode requirements(String id) throws Exception {
        var response = get(id);
        check(response.statusCode()==200,"Review evidence read failed: "+response.statusCode());
        return JSON.readTree(response.body()).path("requirements");
    }

    void prepare(String vanilla, Path before) throws Exception {
        try (var db = DriverManager.getConnection("jdbc:sqlite:"+data.resolve("namespace-catalog.sqlite"));
                var repo = db.prepareStatement("""
                    INSERT INTO namespace_repository_catalog(repository_id,parent_group_id,repository_name,repository_kind,repository_state)
                    SELECT ?,parent_group_id,'governed-demo','GOVERNED','READY' FROM namespace_repository_catalog WHERE repository_id=?
                    """); var grant = db.prepareStatement("""
                    INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,'REPOSITORY_READ')
                    """)) {
            repo.setString(1,governed); repo.setString(2,vanilla);
            check(repo.executeUpdate()==1,"Missing catalog parent");
            grant.setString(1,actor); grant.setString(2,governed); grant.executeUpdate();
        }
        try (var entries = Files.walk(before)) {
            for (var file : entries.toList()) {
                var dest = git.resolve(before.relativize(file));
                if (Files.isDirectory(file)) Files.createDirectories(dest);
                else Files.copy(file,dest);
            }
        }
        OpeningReviewJourney.finishHostedFixture(git);
        try (var reviews = store()) {
            reviews.setReadPermission(governed,actor,true).block();
            seedReview(reviews, review, SOURCE, TARGET, source, target);
            seedReview(reviews, "other-target", TARGET, SOURCE, target, source);
        }
        openReview(review,"Merge requirements unavailable");
        check(!Files.exists(data.resolve("governance.git")), "Policy query created authority");
        try (var authority = new LocalBareGovernanceGitStore(data.resolve("governance.git"));
                var profiles = new ClasspathBundledPolicyProfileLoader(new StrictPolicyYamlValidator())) {
            var bundled = profiles.loadInCatalogOrder().filter(p -> p.family().equals(FAMILY) && p.version().equals("1.0.0")).single().block();
            var profile = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(),authority)
                    .publish(new PublishProfileVersionCommand("installer", FAMILY, bundled.version(), bundled.yaml())).block();
            authority.create(new RepositoryProfileBinding(governed,1,FAMILY,profile.version(),profile.semanticHash())).block();
            OpeningReviewJourney.finishHostedFixture(data.resolve("governance.git"));
            var expectedCommit = authority.verify(governed).block().pinnedCommitObjectId();
            var result = requirements(review);
            check(expectedCommit.equals(result.path("policy").path("commit").asText()),"Wrong policy revision");
            check(result.path("policy").path("bindingRevision").asLong()==1 && result.path("minimumApprovals").asInt()==2,"Wrong requirements");
        }
        browser.reload();
        browser.waitForText("0 of 2 required approvals");
        browser.waitForText("security");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-evidence]').open")),"Evidence had to be expanded");
        assertCheck("build","MISSING"); assertCheck("security","MISSING");
    }

    private SqlitePullRequestRepositoryAdapter store() {
        return new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:"+data.resolve("pull-requests.sqlite"),1,8);
    }
    private void seedReview(SqlitePullRequestRepositoryAdapter reviews,String id,String src,String dst,String a,String b) {
        reviews.open(PullRequest.open(PullRequestId.fromStored(id),governed,src,dst,a,b,id,Instant.EPOCH)).block();
        reviews.setViewPermission(governed,id,actor,true).block();
    }

    void recordSatisfyingEvidence() throws Exception {
        try (var db=DriverManager.getConnection("jdbc:sqlite:"+data.resolve("pull-requests.sqlite"));
                var approval=db.prepareStatement("INSERT INTO pull_request_approval(repository_id,pull_request_id,reviewer_id,observed_source,observed_target) VALUES(?,?,?,?,?)");
                var result=db.prepareStatement("INSERT INTO pull_request_check(repository_id,pull_request_id,check_name,observed_source,status) VALUES(?,?,?,?,?)")) {
            for (var who : List.of("reviewer-a","reviewer-b")) {
                approval.setString(1,governed); approval.setString(2,review); approval.setString(3,who);
                approval.setString(4,source); approval.setString(5,target); approval.executeUpdate();
            }
            result.setString(1,governed); result.setString(2,review); result.setString(4,source); result.setString(5,"SUCCESS");
            for (int i=0; i<27; i++) { result.setString(3,"extra-"+i); result.executeUpdate(); }
            for (var check : List.of("build","security")) {result.setString(3,check);result.executeUpdate();}
        }
    }

    void currentResults() throws Exception {
        recordSatisfyingEvidence();
        browser.reload(); browser.waitForText("Review requirements met");
        var evidence = JSON.readTree(get(review).body());
        check(evidence.path("requirements").path("currentApprovals").asInt()==2
                        && !evidence.path("viewerApprovedCurrentRevision").asBoolean(true),
                "Other reviewers' approvals must count without being attributed to the viewer");
        assertCheck("security","SUCCESS");
        browser.setViewport(390,844,true);
        browser.waitForExpression("document.querySelector('[data-review-requirements]').getBoundingClientRect().right <= innerWidth",
                "Mobile requirements overflowed the screen");
        try (var db = DriverManager.getConnection("jdbc:sqlite:"+data.resolve("pull-requests.sqlite"));
                var change = db.prepareStatement("UPDATE pull_request_check SET observed_source=?,status=? WHERE repository_id=? AND pull_request_id=? AND check_name='build'")) {
            change.setString(3, governed);
            change.setString(4, review);
            for (var status : List.of("FAILURE", "PENDING", "UNVERIFIED", "SUCCESS")) {
                change.setString(1, status.equals("UNVERIFIED") ? null : source);
                change.setString(2, status.equals("UNVERIFIED") ? "SUCCESS" : status);
                check(change.executeUpdate()==1, "Fixture failed to change the required check");
                assertCheck("build",status);
                check(requirements(review).path("state").asText().equals(status.equals("SUCCESS") ? "MET" : "OUTSTANDING"),
                        "Overall review requirements disagree with the required check");
            }
        }
        try (var repo=new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build()) {
            var ref=repo.updateRef(SOURCE);
            ref.setExpectedOldObjectId(ObjectId.fromString(source));
            ref.setNewObjectId(ObjectId.fromString(target));
            ref.setForceUpdate(true);
            check(List.of(org.eclipse.jgit.lib.RefUpdate.Result.FAST_FORWARD,org.eclipse.jgit.lib.RefUpdate.Result.FORCED).contains(ref.update()),"Source did not advance");
        }
        OpeningReviewJourney.finishHostedFixture(git);
        browser.reload(); browser.waitForText("0 of 2 required approvals");
        assertCheck("build","STALE");
        check(!Boolean.TRUE.equals(browser.evaluate("document.querySelector('[data-review-requirements]').innerText.includes('Review requirements met')")),"Stale evidence appeared satisfied");
    }

    private void upgradePolicy() throws Exception {
        var path = data.resolve("governance.git");
        var previousCommit = requirements(review).path("policy").path("commit").asText();
        try (var authority = new LocalBareGovernanceGitStore(path);
                var resource = ReviewRequirementsJourney.class.getResourceAsStream(
                        "/works/magrathea/git/governance/profiles/protected-main-via-pr-1.1.0.yaml")) {
            check(resource != null, "Missing bundled profile upgrade");
            var yaml = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
            var next = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), authority)
                    .publish(new PublishProfileVersionCommand("installer", FAMILY, "1.1.0", yaml)).block();
            var initial = authority.verify(governed).block().binding();
            authority.appendCompatibleUpgrade(governed, initial.revision(), initial.semanticHash(),
                    new RepositoryProfileBinding(governed, 2, FAMILY, next.version(), next.semanticHash())).block();
            OpeningReviewJourney.finishHostedFixture(path);
            var pinned = authority.verify(governed).block().pinnedCommitObjectId();
            var policy = requirements(review).path("policy");
            check(!pinned.equals(previousCommit) && pinned.equals(policy.path("commit").asText())
                    && policy.path("bindingRevision").asLong()==2 && policy.path("version").asText().equals("1.1.0"),
                    "The summary kept an obsolete binding or profile revision");
        }
        browser.reload();
        browser.waitForText("Binding revision 2");
    }

    void limitations() throws Exception {
        upgradePolicy();
        openReview("other-target","No merge rule for this target");
        var authority = data.resolve("governance.git");
        var offline = data.resolve("offline-governance.git");
        Files.move(authority, offline);
        try {
            openReview(review, "Merge requirements unavailable");
            check(!Files.exists(authority) && !requirements(review).hasNonNull("policy"),
                    "Missing authority reused a previous policy or created a store");
        } finally {
            Files.move(offline, authority);
        }
        try (var repo = new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build()) {
            var ref = repo.updateRef(SOURCE);
            ref.setExpectedOldObjectId(ObjectId.fromString(target));
            ref.setForceUpdate(true);
            check(ref.delete()==org.eclipse.jgit.lib.RefUpdate.Result.FORCED,"Failed to remove the observed source");
        }
        OpeningReviewJourney.finishHostedFixture(git);
        browser.reload();
        browser.waitForText("Current branch commits are unavailable.");
        check(requirements(review).path("state").asText().equals("REVISION_UNAVAILABLE"), "Missing source produced a readiness count");
        try (var reviews=store()) {reviews.setViewPermission(governed,review,actor,false).block();}
        var rejected=get(review);
        check(rejected.statusCode()==403 && !rejected.body().contains(FAMILY),"Revocation disclosed policy");
        browser.reload();
        browser.waitForText("Pull request unavailable");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-requirements]')")),
                "The revoked review retained its policy summary");
    }
    ReviewMergeAssessmentJourney mergeAssessment() {
        return new ReviewMergeAssessmentJourney(browser, origin, data, git, governed, review, actor, SOURCE, TARGET, source, target);
    }

    private void assertCheck(String name,String status) throws Exception {
        for (var entry : requirements(review).path("checks")) {
            if (entry.path("name").asText().equals(name)) {check(status.equals(entry.path("status").asText()),"Wrong status for "+name); return;}
        }
        throw new AssertionError("Missing required check "+name);
    }
    private static void check(boolean yes,String message) {if (!yes) throw new AssertionError(message);}
}
