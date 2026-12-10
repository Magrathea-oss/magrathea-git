package works.magrathea.git.acceptance;

import static org.springframework.util.Assert.isTrue;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.acceptance.reqweb003.ProtectedReviewConfirmation;
import works.magrathea.git.acceptance.reqweb003.ReviewerPanelBrowser;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

public final class AssignedReviewSteps {
    private static final String ISSUER = "https://id.example.test";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final OidcBearerAdmissionAcceptanceHarness oidc = new OidcBearerAdmissionAcceptanceHarness();
    private final HttpClient client = HttpClient.newHttpClient();
    private final String installation = UUID.randomUUID().toString();
    private Path data;
    private String repository, review, sibling, principal, token, approval, operator, otherReviewer;
    private URI origin;
    private JsonNode pair;
    private ConfigurableApplicationContext open;
    private String finalReviewer;

    @After("@REQ-PR-014 or @REQ-WEB-063 or @REQ-WEB-116 or @REQ-WEB-124")
    public void close() throws Exception {
        if (open != null) open.close();
        oidc.close();
    }

    @Given("a private development installation whose path contains spaces, a hash and a question mark has an open sample pull request, one operator approval and two successful checks")
    public void sample() throws Exception {
        oidc.configureOidc("OIDC", ISSUER, "magrathea-api", "review # ? ");
        data = oidc.bindingDirectory();
        command("local-admin","init","--data-dir",data.toString(),"--username","development.admin","--secret-stdin");
        repository = command("review-sample","prepare","--data-dir",data.toString()).lines()
                .filter(line -> line.startsWith("Repository: ")).findFirst().orElseThrow().substring(12);
        startOpen();
        review = openReview("Review navigation");
        sibling = openReview("Another review");
        pair = http("GET", path(review) + "/evidence", null, null, 200).get("current");
        operator = http("PUT", path(review) + "/evidence/approval", null, pair, 200).path("reviewer").asString();
        stopOpen();
        git("fsck","--full");
        isTrue(git("ls-tree","--name-only","-r",pair.get("source").asString()).lines().toList()
                .equals(List.of("README.md","navigation.md")), "Unexpected sample source tree");
        for (var check : List.of("build","security")) {
            command("review-check","record","--data-dir",data.toString(),"--repository",repository,"--review",review,
                    "--source",pair.get("source").asString(),"--name",check,"--status","SUCCESS");
        }
        command("review-access","enable-merge","--data-dir",data.toString(),"--repository",repository);
    }

    @Given("a distinct reviewer has an active external identity for the same installation")
    public void identity() throws Exception {
        oidc.startTrustedHttpsIssuer("issuer", ISSUER);
        principal = command("oidc-binding","enable","--data-dir",data.toString(),"--issuer",ISSUER,"--subject","Reviewer").strip();
        UUID.fromString(principal);
    }

    @When("the owner grants repository read from its private catalog and assigns that reviewer to this pull request")
    public void assign() throws Exception {
        var catalog = data.resolve("namespace-catalog.sqlite");
        var alias = Files.createLink(data.resolve("linked-catalog.sqlite"), catalog);
        try {
            var result = MagratheaGitApplication.launch(
                    new String[]{"reviewer-access","allow-read","--data-dir",data.toString(),
                            "--repository",repository,"--principal",principal},
                    System.in, () -> null, System.out, System.err,
                    () -> { throw new AssertionError("Owner command fell through to web startup"); });
            isTrue(result.osLocalCommand() && result.exitCode() != 0, "A linked catalog received a reviewer grant");
        } finally {
            Files.delete(alias);
        }
        access("allow-read");
        access("assign");
        access("assign");
    }

    @Then("the authenticated reviewer can inspect its current commits and actual changes, while another review and an unbound identity remain unavailable")
    public void inspect() throws Exception {
        startOidc();
        oidc.assertReviewerAdmission(token, UUID.fromString(principal));
        var item = http("GET", path(review) + "/review-request", token, null, 200);
        isTrue(pair.equals(item.path("current")) && "Review navigation".equals(item.path("title").asString()), "Wrong review or commits");
        var diff = item.path("diff");
        isTrue(pair.get("source").equals(diff.path("head")) && pair.get("target").equals(diff.path("target"))
                && diff.path("files").toString().contains("Open Files changed to review this contribution."), "Observed diff is missing");
        approval = item.at("/_links/urn:magrathea-git:rel:approve-revision/href").asString();
        isTrue(approval.equals(path(review) + "/evidence/approval"), "Wrong approval link");
        http("GET", path(sibling) + "/review-request", token, null, 403);
        http("PUT", path(sibling) + "/evidence/approval", token, pair, 403);
        http("GET", path(review) + "/review-request", oidc.signedReviewerToken("Unbound"), null, 403);
        http("PUT", approval, null, pair, 401);
        http("POST", path(review) + "/merge", token, Map.of(), 403);
        http("POST", "/api/repositories/" + repository + "/pull-requests", token,
                Map.of("sourceRef","refs/heads/feature/navigation", "targetRef","refs/heads/main", "title","Unassigned"), 403);
        http("PUT", approval, token, Map.of("source", pair.get("source"), "target", pair.get("target"),
                "reviewer", UUID.randomUUID().toString()), 400);
    }

    @Then("a stale revision is rejected and retrying approval of the observed revision identifies the same reviewer")
    public void approve() throws Exception {
        http("PUT", approval, token, Map.of("source",pair.get("target"),"target",pair.get("target")),409);
        for (int attempt = 0; attempt < 2; attempt++) {
            var receipt = http("PUT",approval,token,pair,200);
            isTrue(principal.equals(receipt.path("reviewer").asString()) && pair.equals(receipt.path("revision")),
                    "Approval lost the authenticated principal or the observed pair");
        }
        oidc.stopAssignedReviewListener();
    }

    @When("the owner removes the repository grant and then independently withdraws the assignment")
    public void removeRead() throws Exception {
        access("remove-read");
        startOidc();
        http("PUT",approval,token,pair,404);
        oidc.stopAssignedReviewListener();
        access("allow-read");
        access("unassign");
        access("unassign");
    }

    @Then("each withdrawal prevents another approval and retains the evidence already recorded")
    public void removed() throws Exception {
        startOidc();
        http("GET", path(review) + "/review-request",token,null,403);
        http("PUT",approval,token,pair,403);
        oidc.stopAssignedReviewListener();
        startOpen();
        var evidence = http("GET",path(review)+"/evidence",null,null,200);
        isTrue(evidence.at("/requirements/currentApprovals").asInt() == 2
                && evidence.at("/requirements/minimumApprovals").asInt()==2
                && "MET".equals(evidence.at("/requirements/state").asString()), "Two current independent approvals required");
    }

    @Then("the local operator can confirm the approved merge in the no-login browser and verify both parents in Git")
    public void merge() throws Exception {
        var reviewPage = origin.resolve("/#/repositories/" + repository + "/pull-requests/" + review);
        ProtectedReviewConfirmation.confirm(reviewPage);
        String commit = git("rev-parse", "refs/heads/main");
        isTrue(git("show", "-s", "--format=%P", commit)
                        .equals(pair.get("target").asString() + " " + pair.get("source").asString()),
                "Published target does not have the reviewed parents");
        isTrue("MERGED".equals(http("GET",path(review),null,null,200).path("status").asString()), "Review was not merged");
    }

    @Given("only the intended external reviewer has repository read access for the assignment")
    public void candidates() throws Exception {
        access("allow-read");
        otherReviewer = command("oidc-binding", "enable", "--data-dir", data.toString(), "--issuer", "https://elsewhere.example",
                "--subject", "Reviewer").strip();
        startOpen();
    }

    @When("the operator opens Reviewers on the pull request and selects the eligible external subject")
    public void requestInBrowser() throws Exception {
        var detail = http("GET", path(review), null, null, 200);
        String href = detail.at("/_links/urn:magrathea-git:rel:reviewers/href").asString("");
        isTrue(!href.isBlank() && origin.resolve(path(review) + "/reviewers").toString().equals(href),
                "The open review did not advertise its Reviewers panel");
        var route = path(review) + "/reviewers";
        http("POST", route, null, Map.of("principal", otherReviewer, "assigned", true), 403);
        http("POST", route, null, Map.of("principal", operator, "assigned", true), 403);
        http("POST", route, null, Map.of("principal", principal, "actor", operator, "assigned", true), 400);
        isTrue(http("GET", route + "?subject=reviewer", null, null, 200).path("matches").isEmpty(),
                "Subject matching must be exact");
        ReviewerPanelBrowser.request(origin.resolve("/#/repositories/" + repository + "/pull-requests/" + review), principal);
    }

    @Then("the assignment survives reload, rechecks both grants, belongs only to this pull request and admits the external reviewer")
    public void verifyRequested() throws Exception {
        String route = path(review) + "/reviewers";
        var request = Map.of("principal", principal, "assigned", true);
        http("POST", route, null, request, 200);
        var byId = http("GET", route + "?subject=" + principal, null, null, 200).path("matches");
        isTrue(byId.size() == 1 && byId.get(0).path("requested").asBoolean() && principal.equals(byId.get(0).path("principal").asString()),
                "Searching for the bound reviewer ID did not show the current request");
        isTrue(http("GET", route, null, null, 200).path("reviewers").size() == 1, "A repeated request created another assignment");
        try (var catalog = SqliteNamespaceCatalogAdapter.forFile(data.resolve("namespace-catalog.sqlite"), 1, 8);
                var reviews = new SqlitePullRequestRepositoryAdapter("jdbc:sqlite:" + data.resolve("pull-requests.sqlite").toUri().toASCIIString(), 1, 8)) {
            catalog.changeDirectReviewerRead(UUID.fromString(operator), UUID.fromString(principal), UUID.fromString(repository), false).block();
            http("POST", route, null, request, 403);
            isTrue(http("GET", route + "?subject=Reviewer", null, null, 200).path("matches").isEmpty(), "A withdrawn reader remained selectable");
            catalog.changeDirectReviewerRead(UUID.fromString(operator), UUID.fromString(principal), UUID.fromString(repository), true).block();
            reviews.setReadPermission(repository, operator, false).block();
            var detail = http("GET", path(review), null, null, 200);
            isTrue(detail.at("/_links/urn:magrathea-git:rel:reviewers").isMissingNode(), "View-only detail advertised assignment management");
            http("GET", route, null, null, 403);
            http("POST", route, null, Map.of("principal", principal, "assigned", false), 403);
            reviews.setReadPermission(repository, operator, true).block();
        }
        isTrue(http("GET", path(sibling) + "/reviewers", null, null, 200).path("reviewers").isEmpty(),
                "Assignment leaked into a sibling review");
        stopOpen();
        startOidc();
        http("GET", path(review) + "/review-request", token, null, 200);
        http("GET", path(sibling) + "/review-request", token, null, 403);
        http("GET", path(review) + "/reviewers", token, null, 404);
        oidc.stopAssignedReviewListener();
        startOpen();
    }

    @When("the operator removes the request from the mobile Reviewers panel")
    public void removeInBrowser() throws Exception {
        ReviewerPanelBrowser.remove(origin.resolve("/#/repositories/" + repository + "/pull-requests/" + review), principal);
        stopOpen();
    }

    @Then("a new authenticated review request is denied and the original approval count is unchanged")
    public void verifyRemovedInBrowser() throws Exception {
        startOidc();
        http("GET", path(review) + "/review-request", token, null, 403);
        oidc.stopAssignedReviewListener();
        startOpen();
        var requirements = http("GET", path(review) + "/evidence", null, null, 200).path("requirements");
        isTrue(requirements.path("currentApprovals").asInt() == 1, "Requesting a review altered the approval count");
    }

    @Then("the operator can disambiguate a shared subject by issuer and reach every requested reviewer across pages")
    public void reviewerPages() throws Exception {
        stopOpen();
        var ids = seedSharedReviewers(20);
        startOpen();
        ReviewerPanelBrowser.disambiguate(origin.resolve("/#/repositories/" + repository + "/pull-requests/" + sibling),
                ids.last());
        var route = path(sibling) + "/reviewers";
        var first = http("GET", route, null, null, 200);
        var last = http("GET", route + "?after=" + first.get("next").asString(), null, null, 200);
        var observed = new ArrayList<String>();
        for (var page : List.of(first, last)) {
            for (var person : page.get("reviewers")) observed.add(person.get("principal").asString());
        }
        isTrue(first.path("reviewers").size() == 20 && last.path("reviewers").size() == 1 && !last.has("next")
                && observed.equals(List.copyOf(ids)), "Reviewer pagination omitted, repeated or reordered an assignment");
    }

    @Given("the second review has twenty-one assigned reviewers sharing a subject across identity providers")
    public void prepareReviewerRetry() throws Exception {
        finalReviewer = seedSharedReviewers(21).last();
        startOpen();
    }

    @Then("a busy review store clears stale reviewer rows and keyboard retry reads the same assignment page and exact subject and provider search")
    public void retryReviewerReads() throws Exception {
        var route = path(sibling) + "/reviewers";
        var first = http("GET", route, null, null, 200);
        isTrue(first.path("reviewers").size() == 20 && first.has("next"), "Missing reviewer continuation");
        var page = origin.resolve("/#/repositories/" + repository + "/pull-requests/" + sibling);
        var endpoint = origin.resolve(route);
        ReviewerPanelBrowser.recover(page, endpoint, data.resolve("pull-requests.sqlite"), repository, operator,
                first.get("next").asString(), finalReviewer);
    }

    @Then("unexpected reviewer reads show their logged references and retry the exact assignment page or subject and provider search")
    public void retryUnexpectedReviewerReads() throws Exception {
        var route = path(sibling) + "/reviewers";
        var first = http("GET", route, null, null, 200);
        isTrue(first.path("reviewers").size() == 20 && first.has("next"), "Missing reviewer continuation");
        var page = origin.resolve("/#/repositories/" + repository + "/pull-requests/" + sibling);
        ReviewerPanelBrowser.recoverInternalReads(page, origin.resolve(route), data.resolve("pull-requests.sqlite"),
                repository, operator, first.get("next").asString(), finalReviewer);
    }

    @Then("revoking management before a reviewer retry removes the panel while individual review access still applies")
    public void verifyReviewerRetryAdmission() throws Exception {
        var detail = http("GET", path(sibling), null, null, 200);
        isTrue("Another review".equals(detail.path("title").asString())
                && detail.at("/_links/urn:magrathea-git:rel:reviewers").isMissingNode(),
                "View-only detail did not retain the review independently of management");
        http("GET", path(sibling) + "/reviewers?subject=Shared&issuer=https%3A%2F%2Fteam-20.example", null, null, 403);
    }

    private TreeSet<String> seedSharedReviewers(int assignedCount) {
        var ids = new TreeSet<String>();
        for (int index = 0; index < 21; index++) {
            String id = command("oidc-binding", "enable", "--data-dir", data.toString(), "--issuer",
                    "https://team-" + index + ".example", "--subject", "Shared").strip();
            access("allow-read", id, sibling);
            if (index < assignedCount) access("assign", id, sibling);
            ids.add(id);
        }
        return ids;
    }

    private String git(String... args) throws Exception {
        String key = Base64.getUrlEncoder().withoutPadding().encodeToString(repository.getBytes(StandardCharsets.UTF_8));
        var command = new ArrayList<>(List.of("git","--git-dir",data.resolve("hosted-repositories/"+key+".git").toString()));
        command.addAll(List.of(args));
        var proc = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        isTrue(proc.waitFor()==0,output);
        return output;
    }

    private void access(String operation) { access(operation, principal, review); }

    private void access(String operation, String targetPrincipal, String targetReview) {
        var args = new ArrayList<>(List.of("reviewer-access",operation,"--data-dir",data.toString(),"--repository",repository,"--principal",targetPrincipal));
        if (operation.endsWith("assign")) args.addAll(List.of("--review",targetReview));
        command(args.toArray(String[]::new));
    }

    private String command(String... args) {
        var bytes = new ByteArrayOutputStream();
        try (var stream = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            var input = new ByteArrayInputStream((UUID.randomUUID().toString()+"\n").getBytes(StandardCharsets.UTF_8));
            var result = MagratheaGitApplication.launch(args,input,()->null,stream,stream,
                    ()->{throw new AssertionError("Missing owner command: "+args[0]+" "+args[1]);});
            isTrue(result.osLocalCommand() && result.exitCode()==0, bytes.toString(StandardCharsets.UTF_8));
            return bytes.toString(StandardCharsets.UTF_8);
        }
    }

    private String path(String id) { return "/api/repositories/"+repository+"/pull-requests/"+id; }

    private String openReview(String title) throws Exception {
        return http("POST",path("").replaceFirst("/$",""),null,Map.of("sourceRef","refs/heads/feature/navigation",
                "targetRef","refs/heads/main","title",title),200).path("pullRequestId").asString();
    }

    private JsonNode http(String method, String path, String bearer, Object body, int expected) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(12))
                .header("Content-Type","application/json");
        if (bearer != null) request.header("Authorization","Bearer "+bearer);
        if (method.equals("POST")) request.header("Idempotency-Key", UUID.randomUUID().toString());
        var response = client.send(request.method(method,body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
        isTrue(response.statusCode()==expected,method+" "+path+" expected "+expected+" got "+response.statusCode()+" "+response.body());
        return response.body().isEmpty() ? JSON.nullNode() : JSON.readTree(response.body());
    }

    private void startOidc() {
        origin = oidc.startAssignedReviewListener();
        token = oidc.signedReviewerToken("Reviewer");
    }

    private void startOpen() throws Exception {
        int port;
        try (var socket = new ServerSocket(0,1,InetAddress.getLoopbackAddress())) { port=socket.getLocalPort(); }
        origin = URI.create("http://127.0.0.1:"+port);
        var app = new SpringApplication(MagratheaGitApplication.class);
        app.setRegisterShutdownHook(false);
        open = app.run("--spring.profiles.active=development","--server.port="+port,"--server.address=127.0.0.1",
                "--magrathea.local-authentication.public-origin="+origin,"--magrathea.local-authentication.data-directory="+data,
                "--magrathea.local-authentication.installation-id="+installation,"--magrathea.open-access.single-operator-acknowledged=true");
    }

    private void stopOpen() { open.close(); open=null; }
}
