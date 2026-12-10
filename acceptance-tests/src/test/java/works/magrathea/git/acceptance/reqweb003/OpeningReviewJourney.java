package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.ReceiveCommand;
import works.magrathea.git.git.repository.application.HostedBranchObservation;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

final class OpeningReviewJourney {
    private static final String SOURCE = "refs/heads/main";
    private static final String TARGET = "refs/heads/topic/reader's-choice";
    private static final String TITLE = "Review the recorded README";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path database;
    private final Path hosted;
    private final String repository;
    private final String principal;
    private final URI origin;
    private final String head, base, blob;
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient client = HttpClient.newHttpClient();
    private String key, id;
    private JsonNode receipt;

    OpeningReviewJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path database, Path hosted,
            String repository, String principal, URI origin, String head, String base, String blob) {
        this.steps = steps;
        this.browser = browser;
        this.database = database;
        this.hosted = hosted;
        this.repository = repository;
        this.principal = principal;
        this.origin = origin;
        this.head = head;
        this.base = base;
        this.blob = blob;
    }

    String reviewId() { return id; }

    private String collection() { return "/api/repositories/" + repository + "/pull-requests"; }
    private String reviewHash(String review) { return "/#/repositories/" + repository + "/pull-requests/" + review; }
    private String jdbc() { return "jdbc:sqlite:" + database; }
    void grant(boolean allowed) {
        try (var store = new SqlitePullRequestRepositoryAdapter(jdbc(), 1, 8)) {
            store.setReadPermission(repository, principal, allowed).block();
        }
    }

    void openInBrowser() throws Exception {
        var listing = json.readTree(steps.get(collection()).body());
        check(origin.resolve(collection()).toString().equals(listing.path("_links").path("urn:magrathea-git:rel:open-pull-request").path("href").asText()),
                "Authorized collection lacks its scoped opening action");
        browser.navigate(origin + "/#/repositories/" + repository + "/pull-requests");
        browser.waitForText("New pull request");
        browser.keyboardActivate("document.querySelector('[data-new-review]')","Open the PR editor");
        browser.waitForExpression("document.querySelector('#review-branch-choices option[value=main]') !== null && "
                + "document.querySelector('[name=target]').value === 'main'", "Current Git branch suggestions and base");
        browser.evaluate("""
                (() => {
                  const fetchOriginal = window.fetch.bind(window);
                  window.openAttempts = [];
                  window.fetch = async (path, init) => {
                    const response = await fetchOriginal(path, init);
                    if (init?.method === 'POST' && String(path).endsWith('/pull-requests') && response.ok) {
                      window.openKey = new Headers(init.headers).get('Idempotency-Key');
                      window.openReceipt = await response.clone().json();
                      window.openAttempts.push(window.openKey);
                      if (window.openAttempts.length === 1) throw new TypeError('Fixture dropped the committed opening response');

                    }
                    return response;
                  };
                  for (const [name,value] of [['source',"main"],['target',"topic/reader's-choice"],['title','Review the recorded README']]) {
                    const field = document.querySelector('[name="'+name+'"]');
                    field.value=value; field.dispatchEvent(new Event('input',{bubbles:true}));
                  }
                  return true;
                })()
                """);
        browser.keyboardActivate("document.querySelector('[data-submit-review]')", "Create pull request");
        browser.waitForText("Opening could not be confirmed.");
        check(count() == 1 && Boolean.TRUE.equals(browser.evaluate("document.querySelector('[name=title]').value === 'Review the recorded README'")),
                "The committed opening or its draft was lost");
        browser.keyboardActivate("document.querySelector('[data-submit-review]')", "Retry opening");
        browser.waitForText("Recorded commit");
        browser.waitForText(head);
        browser.waitForText(base);
        check(Boolean.TRUE.equals(browser.evaluate("window.openAttempts.length===2 && window.openAttempts[0]===window.openAttempts[1]"))
                && count() == 1, "Browser retried with a different key or duplicated the review");
        key = (String)browser.evaluate("window.openKey");
        receipt = json.readTree((String)browser.evaluate("JSON.stringify(window.openReceipt)"));
        id = UUID.fromString(receipt.path("pullRequestId").asText()).toString();
        check(browser.evaluate("location.hash").equals(reviewHash(id).substring(1)) && receipt.path("repositoryId").asText().equals(repository),
                "The browser did not open the newly created review");
        verifyDetail();
    }

    private void verifyDetail() throws Exception {
        var answer = steps.get(collection() + "/" + id);
        var detail = json.readTree(answer.body());
        check(answer.statusCode() == 200 && detail.path("sourceRef").asText().equals(SOURCE) && detail.path("targetRef").asText().equals(TARGET)
                && detail.path("sourceTip").asText().equals(head) && detail.path("targetTip").asText().equals(base)
                && detail.path("title").asText().equals(TITLE), "The persisted observation differs from hosted Git");
    }

    void moveBranches() throws Exception {
        try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            for (var change : Map.of(SOURCE, base, TARGET, head, "refs/heads/noncommit", blob).entrySet()) {
                var update = repo.updateRef(change.getKey());
                update.setNewObjectId(ObjectId.fromString(change.getValue()));
                update.setForceUpdate(true);
                var result = update.update();
                check(List.of("NEW","FORCED","FAST_FORWARD").contains(result.name()), "Failed to move fixture branch: " + result);
            }
        }
        finishHostedFixture();
    }

    void finishHostedFixture() throws Exception { finishHostedFixture(hosted); }

    static void finishHostedFixture(Path hosted) throws Exception {
        // Direct fixture fetches and ref updates bypass the SSH writer's normal owner-only finalization.
        try (var nodes = Files.walk(hosted)) {
            for (var node : nodes.toList()) {
                check(!Files.isSymbolicLink(node), "Unexpected symlink in fixture");
                Files.setPosixFilePermissions(node, PosixFilePermissions.fromString(Files.isDirectory(node) ? "rwx------" : "rw-------"));
            }
        }
    }

    private HttpResponse<String> post(String attempt, String source, String target, String title) throws Exception {
        var request = openingRequest(attempt, source, target, title);
        return client.send(request,HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest openingRequest(String attempt, String source, String target, String title) {
        return HttpRequest.newBuilder(origin.resolve(collection())).header("Content-Type","application/json")
                .header("Idempotency-Key",attempt).POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(
                        Map.of("sourceRef",source,"targetRef",target,"title",title)))).build();
    }

    void replay() throws Exception {
        var retry = post(key,SOURCE,TARGET,TITLE);
        check(retry.statusCode() == 200 && json.readTree(retry.body()).equals(receipt), "Replay lost the original opening receipt");
        check(post(key,SOURCE,TARGET,TITLE+" edited").statusCode() == 409, "Key conflict accepted");
        verifyDetail();
        check(count() == 1, "Replay duplicated a review");
    }

    void atomicObservation(HostedBranchObservation reader) throws Exception {
        var rendezvous = new CyclicBarrier(2);
        try (var writes = Executors.newSingleThreadExecutor()) {
            var writer = writes.submit(() -> {
                try (var repo = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                        var walk = new RevWalk(repo)) {
                    for (int i = 0; i < 32; i++) {
                        var from = ObjectId.fromString(i % 2 == 0 ? base : head);
                        var to = ObjectId.fromString(i % 2 == 0 ? head : base);
                        var first = new ReceiveCommand(from, to, SOURCE);
                        var second = new ReceiveCommand(to, from, TARGET);
                        var batch = repo.getRefDatabase().newBatchUpdate().setAllowNonFastForwards(true).setAtomic(true);
                        batch.addCommand(first, second);
                        rendezvous.await(5, TimeUnit.SECONDS);
                        batch.execute(walk, NullProgressMonitor.INSTANCE);
                        check(first.getResult() == ReceiveCommand.Result.OK && second.getResult() == ReceiveCommand.Result.OK,
                                "Fixture did not atomically swap both branches");
                        rendezvous.await(5, TimeUnit.SECONDS);
                    }
                }
                return null;
            });
            for (int i = 0; i < 32; i++) {
                rendezvous.await(5, TimeUnit.SECONDS);
                var pair = reader.observeBranches(UUID.fromString(repository), SOURCE, TARGET);
                check(pair.sourceCommit().equals(head) && pair.targetCommit().equals(base)
                        || pair.sourceCommit().equals(base) && pair.targetCommit().equals(head), "Mixed two reftable generations");
                rendezvous.await(5, TimeUnit.SECONDS);
            }
            writer.get(5, TimeUnit.SECONDS);
        }
    }

    void compare() throws Exception {
        for (int width : List.of(1440,390)) {
            browser.setViewport(width,850,width == 390);
            browser.navigate(origin + reviewHash(id));
            browser.waitForText("Compare recorded commits");
            browser.keyboardActivate("document.querySelector('[data-review-compare]')","Compare opening revisions");
            browser.waitForText("README.md");
            browser.waitForExpression("location.hash.includes('" + base + "') && location.hash.includes('" + head + "') && location.hash.includes('merge-base')", "Exact base and head");
            browser.reload();
            browser.waitForText("README.md");
            browser.back();
            browser.waitForText("Compare recorded commits");
        }
        try (var store = new SqlitePullRequestRepositoryAdapter(jdbc(),1,8)) {
            store.open(repository,"legacy",SOURCE,TARGET,"0".repeat(40),"0".repeat(40),"Earlier review").block();
            store.setViewPermission(repository,"legacy",principal,true).block();
        }
        browser.navigate(origin + reviewHash("legacy"));
        browser.waitForText("Earlier review");
        browser.waitForText("Commit not recorded");
        check(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-review-compare]')")), "Legacy placeholders linked to a diff");
    }

    void invalid() throws Exception {
        for (var source : List.of("refs/heads/gone","refs/tags/selected-lightweight","HEAD~1","refs/heads/noncommit",TARGET)) {
            var answer = post(UUID.randomUUID().toString(),source,TARGET,TITLE);
            check(answer.statusCode() == 400 || answer.statusCode() == 422, "Invalid branch accepted or mishandled: " + source + " " + answer.statusCode());
        }
        check(count() == 2, "Rejected inputs created reviews");
        var request = openingRequest(UUID.randomUUID().toString(), SOURCE, TARGET, "Concurrent opening");
        var first = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        var second = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
        var one = first.get(8, TimeUnit.SECONDS);
        var two = second.get(8, TimeUnit.SECONDS);
        check(one.statusCode() == 200 && two.statusCode() == 200 && json.readTree(one.body()).equals(json.readTree(two.body()))
                && count() == 3, "Simultaneous retries created different reviews");
        grant(false);
        check(post(key,SOURCE,TARGET,TITLE).statusCode() == 403, "Revoked review grant exposed an opening receipt");
        check(post(UUID.randomUUID().toString(),SOURCE,TARGET,TITLE).statusCode() == 403, "Revoked review grant allowed opening");
        check(count() == 3, "Refused opening left extra rows");
        grant(true);
    }

    void catalogDenied() throws Exception {
        check(post(key,SOURCE,TARGET,TITLE).statusCode() == 404
                && post(UUID.randomUUID().toString(),SOURCE,TARGET,TITLE).statusCode() == 404 && count() == 3, "Missing catalog grant failed to conceal replay");
    }
    private long count() throws Exception {
        try (var connection = DriverManager.getConnection(jdbc()); var rows = connection.createStatement();
                var result = rows.executeQuery("SELECT count(*) FROM pull_request")) { result.next(); return result.getLong(1); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
