package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.revwalk.RevWalk;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CommitAuthorsJourney {
    private static final String RELATION = "urn:magrathea-git:rel:commit-authors";
    private static final String ROUTE = "/commit-authors?commitId=";
    private static final String LINK = "document.querySelector('[data-open-commit-authors]')";
    private static final String AUTHOR = "Alíce Example";
    private static final String OBJECT_PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String OBJECT_MESSAGE = "Git could not read an object required for this revision.";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final LocalDate FIRST_WEEK = LocalDate.parse("2026-09-07");
    private static final Map<String, String> ENV = Map.of("GIT_CONFIG_NOSYSTEM", "1", "GIT_CONFIG_GLOBAL", "/dev/null");
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path directory;
    private final Path seed;
    private final Path hosted;
    private final String shell;
    private final String api;
    private String basic;
    private String head;
    private String advanced;

    CommitAuthorsJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository,
            Path directory, Path hosted) {
        this.steps = steps;
        this.browser = browser;
        this.directory = directory;
        this.seed = directory.resolve("revision-seed");
        this.hosted = hosted;
        this.shell = origin + "/#/repositories/" + repository;
        this.api = "/api/repositories/" + repository;
    }

    void publish() throws Exception {
        recordHistory();
        steps.updateComparisonBranch(head);
    }

    private void recordHistory() throws Exception {
        Files.writeString(seed.resolve(".mailmap"), mailmap(AUTHOR));
        gitAt(seed, "add", ".mailmap");
        gitAt(seed, "commit", "--no-gpg-sign", "-qm", "Record the Git author aliases");
        basic = gitAt(seed, "rev-parse", "HEAD").strip();
        String[] names = {"Alias One", "Alias Two", "Grace Example", "Grace Example"};
        String[] emails = {"alias-one@example.test", "alias-two@example.test", "grace-one@example.test", "grace-two@example.test"};
        try (var git = Git.open(seed.toFile()); var walk = new RevWalk(git.getRepository());
                var objects = git.getRepository().newObjectInserter()) {
            ObjectId tip = ObjectId.fromString(basic);
            var tree = walk.parseCommit(tip).getTree();
            for (int index = 0; index < 130; index++) {
                var commit = new CommitBuilder();
                commit.setTreeId(tree);
                commit.setParentId(tip);
                commit.setCommitter(committer(index));
                commit.setAuthor(new PersonIdent(names[index % 4], emails[index % 4],
                        Instant.parse("2026-10-01T10:00:00Z").plusSeconds(index), ZoneOffset.UTC));
                commit.setMessage("Author window fixture " + index);
                tip = objects.insert(commit);
            }
            objects.flush();
            head = tip.name();
        }
    }

    void publishObjectFaults() throws Exception {
        recordHistory();
        recordAdvancedMailmap();
        String main = "refs/heads/main";
        String later = "refs/heads/authors-retry-head";
        gitAt(seed, "update-ref", main, head);
        gitAt(seed, "update-ref", later, advanced);
        hostedGit("-c", "fetch.unpackLimit=1000", "fetch", "--no-tags", "--no-auto-maintenance", seed.toUri().toString(),
                "+" + main + ":" + main, later + ":" + later);
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void recoverMissingMailmap() throws Exception {
        String blob = hostedGit("rev-parse", head + ":.mailmap");
        String tree = hostedGit("rev-parse", head + "^{tree}");
        String withoutMailmap = hostedGit("rev-parse", basic + "^");
        String request = api + ROUTE + head;
        var original = verifyWeeklyActivity(head);
        int count = nativeHistory(head);
        assertStatistics(head, count);
        var recovery = new RepositoryReadRecovery(browser, hosted, "[data-commit-authors]", "/commit-authors",
                ".commit-author-counts", "[data-commit-authors-retry]");
        withoutObject(blob, () -> {
            String aliases = hostedGit("-c", "mailmap.blob=" + head + ":.mailmap", "shortlog", "-sn", "--max-count=128", head, "--");
            require(aliases.contains("Alias One") && aliases.contains("Alias Two") && !aliases.contains(AUTHOR),
                    "Native Git must emit fallback names when the recorded mailmap blob is missing");
            expectUnavailable(ROUTE + head, blob);
            assertStatistics(head, count);
            require(!verifyReport(withoutMailmap).path("authors").isEmpty(), "A revision with no recorded mailmap must remain readable");
            browser.navigate(shell + "/revision/" + head + "/authors");
            browser.waitForText(OBJECT_MESSAGE);
            require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-commit-authors-retry]')"
                    + " && !document.querySelector('.commit-author-counts, [data-activity-count]')")), "The failed panel exposed fallback authors");
            hostedGit("update-ref", "refs/heads/main", advanced, head);
            OpeningReviewJourney.finishHostedFixture(hosted);
        });
        recovery.recover(request, "document.querySelector('[data-commit-authors]:has(.commit-author-counts)')");
        browser.waitForText(AUTHOR);
        checkRenderedActivity(original, -1);
        require(verifyReport(advanced).path("authors").valueStream()
                .anyMatch(row -> row.path("name").asText().equals("New Display Name")), "The live branch must use the new mailmap");
        withoutObject(tree, () -> {
            expectUnavailable(ROUTE + head, tree);
            assertStatistics(advanced, nativeHistory(advanced));
        });
        steps.assertRevisionFailure(ROUTE + "f".repeat(40), 404);
        steps.assertRevisionFailure(ROUTE + blob, 404);
    }

    void withholdAncestor() throws Exception {
        String parent = hostedGit("rev-parse", head + "~2");
        var language = steps.revisionJson("/languages");
        String code = shell + "/revision/" + basic + "/code";
        browser.navigate(code);
        String button = "document.querySelector('[data-repository-statistics]')";
        browser.waitForExpression("!!" + button, "Captured Code offers repository statistics");
        withoutObject(parent, () -> {
            expectUnavailable("/statistics", parent);
            expectUnavailable(ROUTE + head, parent);
            var available = steps.revisionJson("/languages");
            require(advanced.equals(available.path("commitId").asText()) && "complete".equals(available.path("status").asText())
                    && language.path("classifiedBytes").equals(available.path("classifiedBytes"))
                    && language.path("languages").equals(available.path("languages")), "Missing Git history affected the independent tree inventory");
            browser.keyboardActivate(button, "Open repository statistics with a missing ancestor");
            browser.waitForText(OBJECT_MESSAGE);
            require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-statistics-retry]')"
                    + " && !document.querySelector('[data-statistic], [data-statistics-error-reference]')")), "Failed Statistics presented counts or an internal error");
        });
    }

    void recoverStatistics() throws Exception {
        String request = api + "/statistics";
        var recovery = new RepositoryReadRecovery(browser, hosted, "#repository-statistics-panel", "/statistics",
                "[data-statistic]", "[data-statistics-retry]");
        var observed = recovery.recover(request, "document.querySelector('#repository-statistics-panel:has([data-statistic])')");
        require(observed.requests().stream().noneMatch(read -> read.pathAndQuery().contains("/tree?")),
                "Statistics retry reloaded the captured Code tree");
        int count = nativeHistory(advanced);
        browser.waitForExpression("document.querySelector('[data-statistic=defaultHistory]')?.innerText === '" + count + "'",
                "Statistics retry displays the native Git count");
        assertStatistics(advanced, count);
    }

    void denyObjectFailures() throws Exception {
        String parent = hostedGit("rev-parse", head + "~2");
        steps.removeCurrentRepositoryReadGrant();
        withoutObject(parent, () -> {
            for (String route : List.of(ROUTE + head, "/statistics", "/languages")) {
                var denied = steps.get(api + route);
                require((denied.statusCode() == 403 || denied.statusCode() == 404) && !denied.body().contains(OBJECT_PROBLEM)
                        && !denied.body().contains(parent), "A denied analytics request disclosed the unavailable object");
            }
        });
        hostedGit("fsck", "--strict", "--no-dangling");
    }

    private int nativeHistory(String oid) throws Exception {
        return Integer.parseInt(hostedGit("rev-list", "--count", oid));
    }

    private void assertStatistics(String oid, int count) throws Exception {
        var actual = steps.revisionJson("/statistics");
        require(oid.equals(actual.path("commitId").asText())
                && "exact".equals(actual.path("defaultHistory").path("status").asText())
                && actual.path("defaultHistory").path("count").asInt(-1) == count, "Statistics differed from native Git history");
    }

    private void expectUnavailable(String route, String oid) throws Exception {
        var response = steps.get(api + route);
        require(response.statusCode() == 503, "Expected an unavailable Git object for " + route + ", received HTTP " + response.statusCode());
        var body = JSON.readTree(response.body());
        require(OBJECT_PROBLEM.equals(body.path("type").asText()) && !body.has("authors") && !body.has("activity")
                && !body.has("commitId") && !body.has("defaultHistory") && !body.has("branches") && !body.has("storage")
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !response.body().contains(oid) && !response.body().contains(hosted.toString()), "Unsafe or partial analytics problem");
    }

    private void withoutObject(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = directory.resolve("withheld-analytics-object");
        Files.move(object, withheld);
        try {
            action.run();
        } finally {
            Files.move(withheld, object);
        }
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }

    private static PersonIdent committer(int index) {
        String date = switch (index) {
            case 20 -> "2026-12-09T10:00:00Z";
            case 33 -> "2026-11-08T23:59:59Z";
            case 34 -> "2026-11-09T00:00:00Z";
            default -> switch (Math.min(index / 32, 3)) {
                case 0 -> "2026-09-03T10:00:00Z";
                case 1 -> "2026-11-02T10:00:00Z";
                case 2 -> "2026-11-16T10:00:00Z";
                default -> "2026-11-23T10:00:00Z";
            };
        };
        var offset = index == 33 ? ZoneOffset.ofHours(2) : ZoneOffset.ofHours(-5);
        return new PersonIdent("Recorder", "recorder@example.test", Instant.parse(date), offset);
    }

    void checkGit() throws Exception {
        var advertised = steps.revisionJson("").path("_links").path(RELATION);
        require(advertised.path("href").asText().endsWith(api + "/commit-authors{?commitId}")
                && advertised.path("templated").asBoolean(), "The authorized repository must advertise exact Git author reports");
        var shortHistory = verifyReport(basic);
        require(shortHistory.path("sampledCommits").asInt() < 128 && !shortHistory.path("moreHistory").asBoolean(),
                "The small fixture should have complete history");
        String beforeMailmap = gitAt(seed, "rev-parse", basic + "^").strip();
        require(!verifyReport(beforeMailmap).path("authors").isEmpty(), "A commit without a mailmap must retain its Git authors");
        var recent = verifyReport(head);
        require(recent.path("sampledCommits").asInt() == 128 && recent.path("moreHistory").asBoolean()
                && recent.path("authors").size() == 2
                && recent.path("authors").path(0).path("name").asText().equals(AUTHOR)
                && recent.path("authors").path(0).path("commits").asInt() == 64,
                "Git aliases and the recent commit boundary must be visible in the report");
        var response = steps.get(api + ROUTE + head);
        require(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "The author report must recheck current repository READ");
        steps.assertRevisionFailure(ROUTE + head + "&commitId=" + basic, 400);
        steps.assertRevisionFailure("/commit-authors", 400);
    }

    private JsonNode verifyReport(String oid) throws Exception {
        String nativeRows = gitAt(directory, "--git-dir=" + hosted, "-c", "mailmap.blob=" + oid + ":.mailmap",
                "shortlog", "-sn", "--max-count=128", oid, "--");
        var expected = nativeRows.lines().map(String::stripLeading).toList();
        var report = steps.revisionJson(ROUTE + oid);
        var observed = report.path("authors").valueStream().map(row ->
                row.path("commits").asInt() + "\t" + row.path("name").asText()).toList();
        require(expected.equals(observed) && report.path("commitId").asText().equals(oid)
                && report.path("windowLimit").asInt() == 128 && report.path("unattributedCommits").asInt(-1) == 0,
                "The report differs from the native named commit counts at the captured revision");
        require(!report.toString().contains("@example.test"), "The author report exposed email fields");
        return report;
    }

    void checkWeeklyActivity() throws Exception {
        var activity = verifyWeeklyActivity(head);
        require(activity.path("weeks").path(8).path("totalCommits").asInt() == 31
                && activity.path("weeks").path(9).path("totalCommits").asInt() == 1
                && activity.path("weeks").path(0).path("totalCommits").asInt() == 0
                && activity.path("outside").path("totalCommits").asInt() == 30,
                "The Git fixture must exercise both UTC week boundaries, empty weeks and dates outside the window");
    }

    private JsonNode verifyWeeklyActivity(String oid) throws Exception {
        var report = verifyReport(oid);
        var activity = report.path("activity");
        require(activity.path("weeks").size() == 12, "The captured report must expose twelve UTC weeks of Git activity");
        var names = report.path("authors").valueStream().map(author -> author.path("name").asText()).toList();
        var commits = gitAt(directory, "--git-dir=" + hosted, "-c", "mailmap.blob=" + oid + ":.mailmap",
                "log", "--use-mailmap", "--format=%ct%x09%aN", "--max-count=128", oid, "--").lines()
                .map(row -> row.split("\t", 2))
                .map(fields -> new CommitDate(Instant.ofEpochSecond(Long.parseLong(fields[0])).atOffset(ZoneOffset.UTC).toLocalDate(),
                        fields[1]))
                .toList();
        for (int index = 0; index < 12; index++) {
            var start = FIRST_WEEK.plusWeeks(index);
            var end = start.plusWeeks(1);
            var bucket = activity.path("weeks").path(index);
            require(bucket.path("weekStart").asText().equals(start.toString()), "The report must keep ascending Monday UTC boundaries");
            checkCounts(bucket, names, commits.stream().filter(row -> !row.date().isBefore(start) && row.date().isBefore(end)).toList());
        }
        checkCounts(activity.path("outside"), names, commits.stream()
                .filter(row -> row.date().isBefore(FIRST_WEEK) || !row.date().isBefore(FIRST_WEEK.plusWeeks(12))).toList());
        return activity;
    }

    private static void checkCounts(JsonNode bucket, List<String> names, List<CommitDate> commits) {
        require(bucket.path("totalCommits").asInt(-1) == commits.size(), "The weekly total differs from native Git");
        var observed = bucket.path("authorCommits").valueStream().map(row -> row.asInt(-1)).toList();
        var expected = names.stream().map(name -> (int) commits.stream().filter(row -> row.author().equals(name)).count()).toList();
        require(observed.equals(expected), "The weekly counts by Git author differ from native Git");
    }

    void browseWeeklyActivity() throws Exception {
        browse();
        var original = verifyWeeklyActivity(head);
        verifyWeeklyActivity(advanced);
        browser.waitForExpression("document.querySelectorAll('[data-activity-count]').length === 12", "All twelve UTC weeks are rendered");
        checkRenderedActivity(original, -1);
        browser.evaluate("document.querySelector('[data-activity-author]').focus()");
        for (int author = 0; author < 2; author++) {
            browser.pressKey("ArrowDown", "ArrowDown", 40);
            checkRenderedActivity(original, author);
        }
        browser.pressKey("Home", "Home", 36);
        checkRenderedActivity(original, -1);
        require(Boolean.TRUE.equals(browser.evaluate("""
                document.activeElement === document.querySelector('[data-activity-author]')
                  && document.documentElement.scrollWidth <= innerWidth
                """)), "The author filter must keep keyboard focus and fit the mobile viewport");
    }

    private void checkRenderedActivity(JsonNode activity, int author) {
        var expected = activity.path("weeks").valueStream().map(week -> countFor(week, author)).toList();
        int outside = countFor(activity.path("outside"), author);
        browser.waitForExpression("""
                JSON.stringify([...document.querySelectorAll('[data-activity-count]')].map(cell => Number(cell.textContent))) === '%s'
                  && document.querySelector('[data-activity-outside]').textContent.includes('· %s')
                """.formatted(expected.toString().replace(" ", ""), outside), "Keyboard filtering compares exact Git activity counts");
    }

    private static int countFor(JsonNode bucket, int author) {
        return author < 0 ? bucket.path("totalCommits").asInt() : bucket.path("authorCommits").path(author).asInt();
    }

    void checkWeeklyActivityLimit() throws Exception {
        String longName = "Long Git author " + "x".repeat(18_000);
        String tip;
        try (var git = Git.open(seed.toFile()); var walk = new RevWalk(git.getRepository());
                var objects = git.getRepository().newObjectInserter()) {
            ObjectId parent = ObjectId.fromString(head);
            var tree = walk.parseCommit(parent).getTree();
            var author = new PersonIdent(longName, "long@example.test", Instant.parse("2026-11-23T10:00:00Z"), ZoneOffset.UTC);
            for (int index = 0; index < 128; index++) {
                var commit = new CommitBuilder();
                commit.setTreeId(tree);
                commit.setParentId(parent);
                commit.setCommitter(committer(129));
                commit.setAuthor(author);
                commit.setMessage("Activity output limit fixture " + index);
                parent = objects.insert(commit);
            }
            objects.flush();
            tip = parent.name();
        }
        steps.updateComparisonBranch(tip);
        var report = verifyReport(tip);
        require(report.path("authors").path(0).path("commits").asInt() == 128
                && report.path("authors").path(0).path("name").asText().equals(longName)
                && !report.hasNonNull("activity"), "The optional activity limit must leave native shortlog counts available");
        browser.navigate(shell + "/revision/" + tip + "/authors");
        browser.waitForText("Weekly activity is unavailable for this read.");
        require(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('.commit-author-counts tbody tr')")),
                "The browser must keep the author counts when weekly activity is unavailable");
    }

    private record CommitDate(LocalDate date, String author) {}

    void browse() throws Exception {
        String code = shell + "/revision/" + head + "/code";
        String report = shell + "/revision/" + head + "/authors";
        browser.setViewport(390, 844, true);
        browser.navigate(code);
        browser.waitForExpression(LINK + "?.href === '" + report + "'", "Code advertises an exact author window");
        browser.keyboardActivate(LINK, "Open commit authors");
        browser.waitForText("Alíce Example");
        browser.waitForText("Newest 128 commits");
        require(report.equals(browser.evaluate("location.href")), "The author report did not retain the Git commit");
        recordAdvancedMailmap();
        steps.updateComparisonBranch(advanced);
        require(verifyReport(advanced).path("authors").valueStream().anyMatch(row -> row.path("name").asText().equals("New Display Name")),
                "The new revision must use its own mailmap");
        browser.back();
        browser.waitForExpression("location.href === '" + code + "' && !!" + LINK, "Back restored the captured Code view");
        browser.forward();
        browser.waitForText(AUTHOR);
        browser.reload();
        browser.waitForText(AUTHOR);
        require(Boolean.TRUE.equals(browser.evaluate("location.href === '" + report + "' && document.documentElement.scrollWidth <= innerWidth"
                + " && !document.querySelector('[data-commit-authors]').textContent.includes('New Display Name')")),
                "The restored report used a different revision or overflowed the mobile viewport");
        require(Boolean.TRUE.equals(browser.evaluate("""
                (() => {
                  const nav = document.querySelector('[aria-label="Repository sections"]');
                  return nav.querySelector('a[aria-current="location"]')?.href === '%s'
                    && [...nav.querySelectorAll('a')].some(link => link.href === '%s')
                    && !nav.querySelector('.repository-tab-state')
                    && !document.querySelector('.repository-current-ref');
                })()
                """.formatted(code, shell + "/revision/" + head + "/commits"))),
                "The captured author report must show working Code and Commits tabs without unavailable ref or count labels");
    }

    void deny() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        steps.assertRevisionFailure(ROUTE + head, 403);
        require(!steps.get(api + ROUTE + head).body().contains(AUTHOR), "A denied response disclosed an author row");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-commit-authors]')")),
                "The denied repository kept its author report");
    }

    void retry() throws Exception {
        String code = shell + "/revision/" + head + "/code";
        String report = shell + "/revision/" + head + "/authors";
        String request = api + ROUTE + head;
        browser.navigate(code);
        browser.waitForExpression(LINK + "?.href === '" + report + "'", "The original author report is available");
        var recovery = new RepositoryReadRecovery(browser, hosted, "[data-commit-authors]", "/commit-authors",
                ".commit-author-counts", "[data-commit-authors-retry]");
        recovery.failSelectedStorageRead(report, () -> browser.keyboardActivate(LINK, "Open the author report during a storage outage"), request);
        recovery.recover(request, "document.querySelector('[data-commit-authors]:has(.commit-author-counts)')");
        browser.waitForText(AUTHOR);
    }

    private void recordAdvancedMailmap() throws Exception {
        gitAt(seed, "switch", "--detach", head);
        Files.writeString(seed.resolve(".mailmap"), mailmap("New Display Name"));
        gitAt(seed, "add", ".mailmap");
        var env = new HashMap<>(ENV);
        env.put("GIT_COMMITTER_DATE", "2026-11-26T10:00:00Z");
        gitAt(seed, env, "commit", "--no-gpg-sign", "-qm", "Change the mailmap on the branch");
        advanced = gitAt(seed, "rev-parse", "HEAD").strip();
    }

    private static String mailmap(String canonical) {
        return canonical + " <mapped@example.test> <alias-one@example.test>\n"
                + canonical + " <mapped@example.test> <alias-two@example.test>\n";
    }

    private String gitAt(Path cwd, String... args) throws Exception {
        return gitAt(cwd, ENV, args);
    }

    private String hostedGit(String... args) throws Exception {
        var command = new ArrayList<>(List.of("--git-dir=" + hosted));
        command.addAll(List.of(args));
        return gitAt(directory, command.toArray(String[]::new)).strip();
    }

    private String gitAt(Path cwd, Map<String, String> env, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "-c", "user.name=Recorder", "-c", "user.email=recorder@example.test"));
        command.addAll(List.of(args));
        return steps.runAt(command, env, cwd);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
