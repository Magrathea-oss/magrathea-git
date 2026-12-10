package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class BranchActivityJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String ACTIVE_FILTER = "document.querySelector('[data-branch-activity-filter]')";
    private static final String CORE = "activity-core-";

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path hosted;
    private final LocalDate day = LocalDate.now(ZoneOffset.UTC);
    private final Instant boundary = midnight(day.minusMonths(3));
    private final Map<String, ObjectId> tips = new HashMap<>();
    private final Map<String, Instant> times = new HashMap<>();
    private final ObjectId original;
    private String next;
    private ObjectId advanced;

    BranchActivityJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            String repository, Path hosted, String selected) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.repository = repository;
        this.hosted = hosted;
        original = ObjectId.fromString(selected);
    }

    void publish() throws Exception {
        try (var git = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var objects = git.newObjectInserter()) {
            var tree = git.resolve(original.name() + "^{tree}");
            for (var entry : Map.of("default", midnight(day), "fresh", midnight(day.minusDays(1)),
                    "alpha-tie", midnight(day.minusDays(10)), "zulu-tie", midnight(day.minusDays(10)),
                    "boundary", boundary, "edge-stale", boundary.minusSeconds(1),
                    "old", midnight(day.minusYears(1)), "future", midnight(day.plusDays(2)),
                    "large", midnight(day.minusDays(2))).entrySet()) {
                var commit = new CommitBuilder();
                commit.setTreeId(tree);
                commit.setParentId(original);
                commit.setAuthor(new PersonIdent("Author", "author@example.test", Instant.EPOCH, ZoneOffset.UTC));
                commit.setCommitter(new PersonIdent("Committer", "committer@example.test", entry.getValue(), ZoneOffset.UTC));
                String message = "Activity fixture " + entry.getKey();
                commit.setMessage(entry.getKey().equals("large") ? message + "\n" + "x".repeat(70_000) : message);
                tips.put(entry.getKey(), objects.insert(commit));
                times.put(entry.getKey(), entry.getValue());
            }
            objects.flush();
            for (var entry : tips.entrySet()) {
                var ref = git.updateRef("refs/heads/" + CORE + entry.getKey());
                ref.setNewObjectId(entry.getValue());
                require(ref.update() == RefUpdate.Result.NEW, "Could not publish exact activity fixtures");
            }
            for (int index = 0; index < 65; index++) {
                var ref = git.updateRef(String.format(Locale.ROOT, "refs/heads/activity-bulk-%02d", index));
                ref.setNewObjectId(tips.get("fresh"));
                require(ref.update() == RefUpdate.Result.NEW, "Could not publish the second activity page");
            }
            var head = git.updateRef("HEAD");
            head.link("refs/heads/" + CORE + "default");
            require(git.exactRef("HEAD").getTarget().getName().equals("refs/heads/" + CORE + "default"),
                    "Could not publish the activity fixture default");
        }
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void checkActivity() throws Exception {
        var detail = json(root());
        String template = detail.path("_links").path("urn:magrathea-git:rel:repository-branches").path("href").asText();
        require(template.equals(origin + root() + "/branches{?branchLimit,q,activity,cursor,activityAsOf,integration}"),
                "The authorized branch inventory does not advertise its activity filter");
        var all = json(branches(64, ""));
        require(all.path("activity").asText().equals("all") && all.path("activityAsOf").asText().equals(day.toString()),
                "The inventory omitted its activity scope");
        require(names(all).equals(List.of("alpha-tie", "boundary", "default", "edge-stale", "fresh", "future", "large", "old", "zulu-tie")),
                "The All window changed its branch name order or scope");
        checkRow(all, "fresh", "active", times.get("fresh"));
        checkRow(all, "boundary", "active", boundary);
        checkRow(all, "edge-stale", "stale", times.get("edge-stale"));
        checkRow(all, "future", "unavailable", null);
        checkRow(all, "large", "unavailable", null);

        var active = json(branches(2, "active"));
        require(active.path("activity").asText().equals("active") && names(active).equals(List.of("fresh", "alpha-tie"))
                && active.path("branches").path("hasMore").asBoolean(), "The Active window filtered after paging or lost chronological order");
        next = active.path("_links").path("next").path("href").asText();
        require(next.contains("activity=active") && next.contains("activityAsOf=" + day), "The continuation lost its activity date");
        var later = json(next);
        require(names(later).equals(List.of("zulu-tie", "boundary")) && !later.path("branches").path("hasMore").asBoolean(),
                "Tied activity or the inclusive calendar cutoff changed the continuation");
        var previous = json(later.path("_links").path("prev").path("href").asText());
        require(previous.path("branches").equals(active.path("branches")), "Previous did not restore the original activity page");
        var stale = json(branches(2, "stale"));
        require(names(stale).equals(List.of("old", "edge-stale")) && !stale.path("branches").path("hasMore").asBoolean(),
                "The Stale window included the default, lost the time order or applied the wrong cutoff");

        reject(next.replace("activity=active", "activity=stale"), 409);
        reject(next.replace(day.toString(), day.minusDays(1).toString()), 409);
        reject(next.replace("activity-core-", "activity-bulk-"), 409);
        reject(next.replace("&activityAsOf=" + day, ""), 400);
        reject(branches(2, "active") + "&activityAsOf=" + day, 400);
        reject(branches(2, "active") + "&activity=stale", 400);
        reject(branches(2, "unknown"), 400);
        var refs = json(root() + "/refs?branchLimit=64&tagLimit=64");
        require(!refs.has("activityAsOf") && rows(refs).stream().noneMatch(row -> row.has("activity")),
                "The revision selector received branch activity fields");
    }

    void browse() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.waitForExpression("!!" + ACTIVE_FILTER + " && !!document.querySelector('[data-branch-tip-date]')", "the live filtered branch inventory");
        browser.evaluate(ACTIVE_FILTER + ".value='active'; document.querySelector('#branch-inventory-term').value='activity-bulk-'");
        browser.keyboardActivate("document.querySelector('.branch-inventory button[type=submit]')", "Search only active bulk branches");
        browser.waitForExpression("document.querySelectorAll('[data-branch-row]').length===64"
                + " && [...document.querySelectorAll('[data-branch-row]')].every(row=>row.dataset.branchRow.startsWith('refs/heads/activity-bulk-'))",
                "the first combined name and activity page");
        browser.keyboardActivate("document.querySelector('[data-branch-page=next]')", "Next Active page");
        browser.waitForExpression("document.querySelectorAll('[data-branch-row]').length===1"
                + " && document.querySelector('[data-branch-row]').dataset.branchRow==='refs/heads/activity-bulk-64'"
                + " && " + ACTIVE_FILTER + ".value==='active' && document.querySelector('[data-branch-tip-date]').dateTime.length>0",
                "the last active branch retains its filter and tip date");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "The branch activity controls overflowed the mobile viewport");
    }

    void advance() throws Exception {
        try (var git = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            var ref = git.updateRef("refs/heads/" + CORE + "zulu-tie");
            ref.setExpectedOldObjectId(tips.get("zulu-tie"));
            advanced = tips.get("old");
            ref.setNewObjectId(advanced);
            require(ref.forceUpdate() == RefUpdate.Result.FORCED, "The fixture ref did not move to its older tip");
        }
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void checkConflict() throws Exception {
        reject(next, 409);
        var fresh = json(branches(64, "stale"));
        require(names(fresh).equals(List.of("old", "zulu-tie", "edge-stale")), "A fresh Stale window missed the moved branch");
        var moved = checkRow(fresh, "zulu-tie", "stale", times.get("old"));
        require(moved.path("fullCommitOid").asText().equals(advanced.name()), "The activity row lost its exact Git tip");
    }

    void checkDenied() throws Exception {
        var response = steps.get(branches(64, "active"));
        require(response.statusCode() == 404 && !response.body().contains("activityAsOf"), "A denied request disclosed branch activity");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-branch-tip-date]')")),
                "The browser retained dates after repository READ was revoked");
    }

    private String root() { return "/api/repositories/" + repository; }

    private String branches(int limit, String filter) {
        return root() + "/branches?branchLimit=" + limit + "&q=" + CORE
                + (filter.isEmpty() ? "" : "&activity=" + filter);
    }

    private JsonNode json(String path) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == 200, "Activity request returned " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private void reject(String path, int status) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == status && !response.body().contains("committedAt"),
                "Invalid activity cursor did not fail closed with " + status);
    }

    private static JsonNode checkRow(JsonNode page, String name, String status, Instant time) {
        var row = rows(page).stream().filter(item -> item.path("shortName").asText().equals(CORE + name)).findFirst().orElseThrow();
        var activity = row.path("activity");
        require(activity.path("status").asText().equals(status)
                && (time == null ? !activity.has("committedAt") : time.toString().equals(activity.path("committedAt").asText())),
                "The activity projection did not match the stored committer time for " + name);
        return row;
    }

    private static List<String> names(JsonNode page) {
        return rows(page).stream().map(row -> row.path("shortName").asText().substring(CORE.length())).toList();
    }

    private static List<JsonNode> rows(JsonNode page) {
        return StreamSupport.stream(page.path("branches").path("items").spliterator(), false).toList();
    }

    private static Instant midnight(LocalDate day) { return day.atStartOfDay().toInstant(ZoneOffset.UTC); }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
