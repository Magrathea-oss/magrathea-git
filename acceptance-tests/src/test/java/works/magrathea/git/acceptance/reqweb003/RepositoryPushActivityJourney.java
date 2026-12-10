package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

final class RepositoryPushActivityJourney {
    private static final String ZERO = "0".repeat(40);
    private static final String MAIN = "refs/heads/main";
    private static final String TAG = "refs/tags/development-marker";
    private static final String OPEN = "document.querySelector('[data-open-push-activity]')";
    private static final String PANEL = "document.querySelector('[data-push-activity]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final String shell;
    private final String api;
    private final String repository;
    private final Path seed;
    private final Path directory;
    private final List<String> main = new ArrayList<>();
    private String clone;
    private Instant started;
    private String earlierCursor;

    RepositoryPushActivityJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser,
            URI origin, String repository, Path directory) {
        this.steps = steps;
        this.browser = browser;
        this.directory = directory;
        this.repository = repository;
        this.seed = directory.resolve("push-activity-client");
        this.shell = origin + "/#/repositories/" + repository;
        this.api = "/api/repositories/" + repository;
    }

    void empty() throws Exception {
        var links = steps.revisionJson("").path("_links");
        require(links.path("urn:magrathea-git:rel:push-activity").path("href").asText().endsWith(api + "/activity{?before}"),
                "The authorized repository must advertise recorded push activity");
        clone = links.path("urn:magrathea-git:rel:clone-ssh").path("href").asText();
        require(page("").path("entries").isEmpty(), "An unpushed repository has no recorded activity");
        browser.waitForExpression(OPEN + "?.href === '" + shell + "/activity'", "About advertises Activity");
        browser.keyboardActivate(OPEN, "Open empty Activity");
        browser.waitForText("No pushes have been recorded for this repository.");
    }

    void publish() throws Exception {
        gitAt(directory, "clone", clone, seed.toString());
        started = Instant.now();
        for (int index = 0; index < 18; index++) pushMain();
        gitAt(seed, "tag", "development-marker");
        gitAt(seed, "push", "origin", TAG);
        gitAt(seed, "push", "origin", ":" + TAG);
        var rejected = new ProcessBuilder("git", "push", "--atomic", "origin",
                "HEAD:refs/heads/unpublished-one", "HEAD:refs/heads/unpublished-two")
                .directory(seed.toFile()).redirectErrorStream(true);
        rejected.environment().putAll(steps.gitEnvironment());
        var process = rejected.start();
        try (var output = process.getInputStream()) {
            output.transferTo(java.io.OutputStream.nullOutputStream());
        }
        require(process.waitFor() != 0, "The unsupported multi-ref push was accepted");
        var refs = gitAt(seed, "ls-remote", "--refs", "origin").strip();
        require(refs.equals(main.getLast() + "\t" + MAIN), "Native Git reports an unexpected completed ref update");
    }

    void browse() throws Exception {
        var first = page("");
        require(first.path("entries").size() == 16, "Activity must cap each response at sixteen recorded updates");
        String before = first.path("nextBefore").asText();
        UUID.fromString(before);
        earlierCursor = before;
        checkEvent(first.path("entries").path(0), TAG, "DELETED", main.get(17), ZERO);
        checkEvent(first.path("entries").path(1), TAG, "CREATED", ZERO, main.get(17));
        checkEvent(first.path("entries").path(2), MAIN, "UPDATED", main.get(16), main.get(17));
        var older = page("?before=" + before);
        require(older.path("entries").size() == 4 && older.path("nextBefore").isMissingNode(),
                "Only the committed branch and tag updates belong to the retained activity");
        checkEvent(older.path("entries").path(3), MAIN, "CREATED", ZERO, main.getFirst());
        require(!first.toString().contains("unpublished") && !first.toString().contains("@example.test"),
                "Activity disclosed rejected data or Git email metadata");

        browser.setViewport(390, 844, true);
        browser.reload();
        browser.waitForText("Tag deleted");
        browser.waitForExpression(PANEL + "?.querySelector('a[href$=\"/commits/" + main.get(17) + "\"]') != null"
                + " && document.documentElement.scrollWidth <= innerWidth", "Activity links to recorded Git commit objects");
        String next = "document.querySelector('[data-push-activity-next]')";
        browser.keyboardActivate(next, "Open the older recorded pushes");
        String destination = shell + "/activity/before/" + before;
        browser.waitForExpression("location.href === '" + destination + "' && " + PANEL + "?.innerText.includes('Branch created')",
                "The older activity page restores its exact continuation");
        pushMain();
        browser.reload();
        browser.waitForText("Branch created");
        require(older.equals(page("?before=" + before)), "A new push changed an older activity page");
        var fresh = page("");
        checkEvent(fresh.path("entries").get(0), MAIN, "UPDATED", main.get(17), main.getLast());
        require(steps.get(api + "/activity?before=" + before + "&before=" + before).statusCode() == 400,
                "Activity accepts only one cursor");
        require(page("?before=" + UUID.randomUUID()).path("status").asText().equals("EXPIRED"),
                "The feed must signal that an unknown continuation cannot be restored");
    }

    void retentionAndStorage() throws Exception {
        String database = "jdbc:sqlite:" + directory.resolve("data/repository-activity.sqlite");
        var beforeFailure = page("");
        try (var connection = DriverManager.getConnection(database); var lock = connection.createStatement()) {
            lock.execute("BEGIN IMMEDIATE");
            try {
                pushMain();
                require(gitAt(seed, "ls-remote", "--refs", "origin").strip().equals(main.getLast() + "\t" + MAIN),
                        "Projection storage contention changed the Git push outcome");
            } finally {
                lock.execute("ROLLBACK");
            }
        }
        require(beforeFailure.equals(page("")), "A failed activity insert changed previously recorded events");
        while (main.size() < 70) pushMain();
        require(page("?before=" + earlierCursor).path("status").asText().equals("EXPIRED"),
                "An evicted continuation is presented as expired");
        String query = "";
        var retained = new java.util.HashSet<String>();
        for (int window = 0; window < 4; window++) {
            var report = page(query);
            require(report.path("entries").size() == 16, "The retained suffix contains sixteen events per page");
            for (var row : report.path("entries")) require(retained.add(row.path("id").asText()), "Activity duplicated a retained update");
            String next = report.path("nextBefore").asText();
            require(next.isEmpty() == (window == 3), "Activity retains exactly four windows after capacity is exceeded");
            query = "?before=" + next;
        }
        require(retained.size() == 64, "Activity retention exceeded its repository bound");

        browser.reload();
        browser.waitForText("This activity page is no longer retained.");
        browser.keyboardActivate(PANEL + ".querySelector('a[href$=\"/activity\"]')", "Return to recent activity");
        browser.waitForText("Branch updated");
        try (var connection = DriverManager.getConnection(database); var lock = connection.createStatement()) {
            lock.execute("BEGIN EXCLUSIVE");
            try {
                browser.reload();
                browser.waitForExpression(PANEL + "?.innerText.includes('Recorded pushes unavailable')"
                        + " && !" + PANEL + ".querySelector('[data-recorded-push]')",
                        "Activity clears recorded rows while its projection is unavailable");
            } finally {
                lock.execute("ROLLBACK");
            }
        }
        browser.keyboardActivate("document.querySelector('[data-push-activity-retry] button')", "Retry the recorded push view");
        browser.waitForExpression("location.href === '" + shell + "/activity' && " + PANEL
                + "?.querySelector('[data-recorded-push]') != null && document.activeElement === " + PANEL,
                "Activity recovers the same route and restores keyboard focus");
    }

    void restartAndRevoke() throws Exception {
        var before = page("");
        steps.restart();
        require(before.equals(page("")), "Restart lost or changed completed activity");
        steps.removeCurrentRepositoryReadGrant();
        var denied = steps.get(api + "/activity");
        require(denied.statusCode() == 403 && !denied.body().contains(main.getLast()),
                "Current READ denial must conceal the activity");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + PANEL)), "A denied activity route retained its rows");
    }

    private JsonNode page(String query) throws Exception {
        var response = steps.get(api + "/activity" + query);
        require(response.statusCode() == 200, "The authorized Activity read failed with " + response.statusCode());
        require(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"), "Activity allows HTTP caching");
        var page = tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.body());
        require(page.path("repositoryId").asText().equals(repository), "Activity returned a different repository");
        return page;
    }

    private void pushMain() throws Exception {
        gitAt(seed, "commit", "--no-gpg-sign", "--allow-empty", "-m", "Push activity " + main.size());
        gitAt(seed, "push", "origin", "HEAD:" + MAIN);
        main.add(gitAt(seed, "rev-parse", "HEAD").strip());
    }

    private String gitAt(Path cwd, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), cwd);
    }

    private void checkEvent(JsonNode entry, String ref, String kind, String oldTip, String newTip) {
        require(entry.path("ref").asText().equals(ref) && entry.path("kind").asText().equals(kind)
                && entry.path("oldObjectId").asText().equals(oldTip) && entry.path("newObjectId").asText().equals(newTip)
                && !Instant.parse(entry.path("recordedAt").asText()).isBefore(started),
                "Activity does not match the exact recorded Git update");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
