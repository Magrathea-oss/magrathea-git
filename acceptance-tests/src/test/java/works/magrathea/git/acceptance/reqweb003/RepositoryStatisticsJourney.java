package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TreeFormatter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.transport.ReceiveCommand;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryStatisticsJourney {
    private static final String BUTTON = "document.querySelector('[data-repository-statistics]')";
    private static final String PANEL = "document.querySelector('[aria-label=\"Repository statistics\"]')";
    private static final String REFERENCE = "[data-statistics-error-reference]";
    private static final String RETRY = "[data-statistics-retry]";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String id;
    private final Path hosted;
    private final Path oracle;
    private final Map<String, String> environment;
    private String href;
    private ObjectId tip, root;

    RepositoryStatisticsJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String id, Path hosted, Path oracle, Map<String, String> environment) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.id = id;
        this.hosted = hosted;
        this.oracle = oracle;
        this.environment = environment;
    }

    void checkUnborn() throws Exception {
        var detail = JsonMapper.builder().build().readTree(steps.get("/api/repositories/" + id).body());
        var link = detail.path("_links").path("urn:magrathea-git:rel:statistics").path("href").asText("");
        require(!link.isEmpty(), "Authorized repository detail does not advertise statistics");
        href = URI.create(link).getPath();
        var stats = read();
        exact(stats, "branches", 0);
        exact(stats, "tags", 0);
        absentCount(stats, "defaultHistory", "unborn");
        require(!stats.has("commitId"), "Unborn repository has an invented commit");
    }

    void seed() throws Exception {
        try (var git = Git.init().setBare(true).setDirectory(oracle.toFile()).setInitialBranch("main").call();
                var insert = git.getRepository().newObjectInserter()) {
            var repo = git.getRepository();
            var tree = insert.insert(new TreeFormatter());
            root = commit(insert, tree, "root");
            var left = commit(insert, tree, "left", root);
            var right = commit(insert, tree, "right", root);
            tip = commit(insert, tree, "merge", left, right);
            var detached = commit(insert, tree, "outside default history");
            insert.flush();
            update(repo, "refs/heads/main", tip);
            for (int i = 0; i < 65; i++) {
                update(repo, "refs/heads/side-" + i, detached);
                update(repo, "refs/tags/release-" + i, root);
            }
            update(repo, "refs/tags/tree-tag", tree);
            update(repo, "refs/notes/test", detached);
        }
        try (var repo = repository(); var git = new Git(repo)) {
            git.fetch().setRemote(oracle.toUri().toString()).setRefSpecs(new RefSpec("+refs/*:refs/*")).call();
        }
    }

    void checkNativeTotals() throws Exception {
        var stats = read();
        long branches = git("for-each-ref", "--format=%(refname)", "refs/heads/").lines().count();
        long tags = git("for-each-ref", "--format=%(refname)", "refs/tags/").lines().count();
        int commits = Integer.parseInt(git("rev-list", "--count", "refs/heads/main").strip());
        require(branches == 66 && tags == 66 && commits == 4, "Invalid native Git statistics fixture");
        exact(stats, "branches", branches);
        exact(stats, "tags", tags);
        exact(stats, "defaultHistory", commits);
        require(tip.name().equals(stats.path("commitId").asText()), "Statistics captured another commit");
        var response = steps.get("/api/repositories/" + id + "/refs?branchLimit=64&tagLimit=64");
        var refs = JsonMapper.builder().build().readTree(response.body());
        require(response.statusCode() == 200 && refs.path("branches").path("hasMore").asBoolean()
                && refs.path("tags").path("hasMore").asBoolean(), "Selector pages did not truncate independently of totals");
    }

    void checkBrowser() {
        browser.setViewport(1440, 900, false);
        browser.reload();
        open(false);
        checkPanel("4", tip);
        browser.setViewport(390, 844, true);
        browser.navigate(origin.resolve("/#/repositories/" + id + "/revision/" + root.name() + "/code").toString());
        open(true);
        checkPanel("4", tip);
        require(String.valueOf(browser.evaluate("location.hash")).contains(root.name()), "Statistics changed the selected revision");
    }

    void growHistory() throws Exception {
        try (var repo = repository(); var insert = repo.newObjectInserter()) {
            var tree = insert.insert(new TreeFormatter());
            for (int n = 0; n < 2048; n++) tip = commit(insert, tree, "commit " + n, tip);
            insert.flush();
            update(repo, "refs/heads/main", tip);
        }
    }

    void checkLimited() throws Exception {
        var stats = read();
        exact(stats, "branches", 66);
        exact(stats, "tags", 66);
        absentCount(stats, "defaultHistory", "limit-reached");
        browser.reload();
        open(false);
        checkPanel("Analysis limit reached", tip);
    }

    void checkRevoked() throws Exception {
        var response = steps.get(href);
        require((response.statusCode() == 403 || response.statusCode() == 404) && !response.body().contains(tip.name())
                && !response.body().contains("defaultHistory"), "Denied statistics disclosed source or counts");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + BUTTON + " && !" + PANEL)), "Revocation retained statistics");
    }

    void recoverUnexpected(Path catalog) throws Exception {
        browser.setViewport(1440, 900, false);
        var checkpoint = browser.markObservations();
        browser.navigate(pinnedCode());
        require(browser.waitFor(() -> browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> reply.status() == 200
                && reply.pathAndQuery().contains("/tree?") && reply.pathAndQuery().contains(root.name())),
                "Code opens at the older captured commit"), "The selected Code tree did not load");
        failUnexpected(catalog);
        browser.allowClipboard(origin.toString());
        Object reference = browser.evaluate("document.querySelector('" + REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + REFERENCE + " button')", "Copy the Statistics reference");
        browser.waitForExpression("document.querySelector('" + REFERENCE + " .copy-status')?.textContent==='Copied'", "Statistics confirms the copy");
        require(reference.equals(browser.evaluate("navigator.clipboard.readText()")), "The Statistics clipboard value must match the log");
        recoverReport();
    }

    void recoverStorageFailure() throws Exception {
        browser.setViewport(390, 844, true);
        closePanel();
        recovery().failRead(pinnedCode(), () -> open(true), href);
        recovery().requireClearedReference(REFERENCE);
        recoverReport();
    }

    void denyRetry(Path catalog) throws Exception {
        closePanel();
        failUnexpected(catalog);
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-repository-created]')")),
                "The independent catalog creation date should be present before READ revocation");
        steps.removeCurrentRepositoryReadGrant();
        var checkpoint = browser.markObservations();
        browser.keyboardActivate("document.querySelector('" + RETRY + " button')", "Retry Statistics after READ revocation");
        browser.waitForExpression(PANEL + "?.textContent.includes('Statistics unavailable') && !document.querySelector('"
                + REFERENCE + ", " + RETRY + ", [data-statistic], [data-repository-created]')", "Denied Statistics clears the reference and report");
        require(browser.observationsSince(checkpoint).responses().stream().anyMatch(reply -> href.equals(reply.pathAndQuery())
                && (reply.status() == 403 || reply.status() == 404)), "Statistics retry must recheck current repository READ");
    }

    private void recoverReport() {
        var observed = recovery().recover(href, "document.querySelector('#repository-statistics-panel:has([data-statistic])')");
        require(observed.requests().stream().noneMatch(read -> read.pathAndQuery().contains("/tree?")), "Statistics retry reloaded Code");
        recovery().requireClearedReference(REFERENCE);
        checkPanel("4", tip);
    }

    private void failUnexpected(Path catalog) throws Exception {
        recovery().failInternalRead(pinnedCode(), () -> open(true), href, catalog, REFERENCE, null);
    }

    private RepositoryReadRecovery recovery() {
        return new RepositoryReadRecovery(browser, hosted, "#repository-statistics-panel", "/statistics", "[data-statistic]", RETRY);
    }

    private void closePanel() {
        browser.keyboardActivate(BUTTON, "Close the current report");
        browser.waitForExpression("!" + PANEL, "Statistics panel is closed");
    }

    private String pinnedCode() { return origin + "/#/repositories/" + id + "/revision/" + root.name() + "/code"; }

    void checkRefLimits() throws Exception {
        try (var repo = repository(); var walk = new RevWalk(repo)) {
            var reset = repo.updateRef("refs/heads/main");
            reset.setExpectedOldObjectId(tip);
            reset.setNewObjectId(root);
            require(reset.forceUpdate() == RefUpdate.Result.FORCED, "Fixture did not shorten the default history");
            tip = root;
            var batch = repo.getRefDatabase().newBatchUpdate().setAtomic(true);
            for (String prefix : List.of("refs/heads/", "refs/tags/")) {
                for (int i = 66; i < 1024; i++) {
                    batch.addCommand(new ReceiveCommand(ObjectId.zeroId(), root, prefix + "extra-" + i));
                }
            }
            batch.execute(walk, NullProgressMonitor.INSTANCE);
            require(batch.getCommands().stream().allMatch(c -> c.getResult() == ReceiveCommand.Result.OK),
                    "Fixture did not publish the exact ref budget");
            var atLimit = read();
            exact(atLimit, "branches", 1024);
            exact(atLimit, "tags", 1024);
            exact(atLimit, "defaultHistory", 1);
            update(repo, "refs/tags/over-budget", root);
            var tagLimit = read();
            absentCount(tagLimit, "tags", "limit-reached");
            exact(tagLimit, "branches", 1024);
            update(repo, "refs/heads/over-budget", root);
            var both = read();
            absentCount(both, "branches", "limit-reached");
            absentCount(both, "tags", "limit-reached");
            exact(both, "defaultHistory", 1);
        }
    }

    private void open(boolean keyboard) {
        browser.waitForExpression(BUTTON + " != null", "About statistics affordance");
        if (keyboard) browser.keyboardActivate(BUTTON, "Repository statistics");
        else browser.physicalClick(BUTTON, "Repository statistics");
    }

    private void checkPanel(String history, ObjectId captured) {
        browser.waitForExpression("(() => { const p = " + PANEL + "; if (!p) return false;"
                + "const value = key => p.querySelector('[data-statistic=' + key + ']')?.innerText;"
                + "return value('branches') === '66' && value('tags') === '66' && value('defaultHistory') === '" + history
                + "' && p.innerText.includes('main') && p.innerText.includes('" + captured.name().substring(0, 12)
                + "') && p.querySelector('time[datetime]')?.getBoundingClientRect().height > 0"
                + " && document.documentElement.scrollWidth <= document.documentElement.clientWidth; })()", "visible scoped statistics");
    }

    private JsonNode read() throws Exception {
        var response = steps.get(href);
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "Statistics require an authorized non-cacheable response");
        var stats = JsonMapper.builder().build().readTree(response.body());
        require(stats.path("repositoryId").asText().equals(id) && stats.path("branch").asText().equals("refs/heads/main"),
                "Statistics source identity or branch disagrees");
        Instant.parse(stats.path("observedAt").asText());
        return stats;
    }

    private static void exact(JsonNode stats, String name, long expected) {
        var metric = stats.path(name);
        require("exact".equals(metric.path("status").asText()) && metric.path("count").asLong(-1) == expected,
                "Wrong " + name + " count: " + metric);
    }

    private static void absentCount(JsonNode stats, String name, String status) {
        var metric = stats.path(name);
        require(status.equals(metric.path("status").asText()) && !metric.has("count"), "Unmeasured count escaped: " + metric);
    }

    private Repository repository() throws Exception {
        return new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
    }

    private String git(String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir=" + oracle));
        command.addAll(List.of(args));
        return steps.runAt(command, environment, oracle).stripTrailing();
    }

    private static ObjectId commit(ObjectInserter insert, ObjectId tree, String name, ObjectId... parents) throws Exception {
        var builder = new CommitBuilder();
        var person = new PersonIdent("Developer", "dev@example.test");
        builder.setTreeId(tree);
        builder.setParentIds(parents);
        builder.setAuthor(person);
        builder.setCommitter(person);
        builder.setMessage(name);
        return insert.insert(builder);
    }

    private static void update(Repository repo, String name, ObjectId value) throws Exception {
        var ref = repo.updateRef(name);
        ref.setNewObjectId(value);
        var result = ref.update();
        require(result == RefUpdate.Result.NEW || result == RefUpdate.Result.FAST_FORWARD, "Fixture ref update failed " + result);
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
