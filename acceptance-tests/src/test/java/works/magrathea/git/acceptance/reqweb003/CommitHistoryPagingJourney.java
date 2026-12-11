package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;

final class CommitHistoryPagingJourney {
    private static final int PAGE_SIZE = 32;
    private static final int GRAPH_VISITS = 512;
    private static final String SOURCE = "refs/heads/topic/reader's-choice";
    private static final String NEXT = "document.querySelector('[data-history-next]')";
    private static final String FIRST = "document.querySelector('[data-history-commit]')";
    private static final String REFERENCE = "[data-commit-history-error-reference]";
    private static final String VISIBLE_IDS =
            "[...document.querySelectorAll('[data-history-commit]')].map(row=>row.dataset.historyCommit)";

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path hosted;
    private final String route;
    private final String endpoint;
    private final String selected;
    private final String newer;
    private String cursor;
    private List<String> expected;

    CommitHistoryPagingJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path hosted,
            URI origin, String repository, String selected, String newer) {
        this.steps = steps;
        this.browser = browser;
        this.hosted = hosted;
        this.selected = selected;
        this.newer = newer;
        route = origin + "/#/repositories/" + repository + "/revision/" + selected + "/commits";
        endpoint = "/api/repositories/" + repository + "/commits";
    }

    void checkFirstPage() throws Exception {
        expected = new ArrayList<>();
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var walk = new RevWalk(repository)) {
            var current = ObjectId.fromString(selected);
            while (current != null) {
                var commit = walk.parseCommit(current);
                expected.add(commit.name());
                current = commit.getParentCount() == 0 ? null : commit.getParent(0).getId();
            }
        }
        var result = steps.revisionJson("/commits?ref=" + URLEncoder.encode(SOURCE, StandardCharsets.UTF_8));
        require(expected.size() > PAGE_SIZE && rows(result).equals(expected.subList(0, PAGE_SIZE))
                        && selected.equals(result.path("capturedTip").asText()) && result.path("page").path("truncated").asBoolean(),
                "The selected branch did not expose the initial ordered history window");
        cursor = result.path("page").path("nextCursor").asText();
        require(!cursor.isBlank(), "The first history page is truncated but has no exact continuation");
        browser.navigate(route);
        browser.waitForExpression("!!" + NEXT + " && " + FIRST + "?.dataset.historyCommit==='" + selected + "'",
                "The first history page offers an older window by keyboard");
        checkTabAvailability();
    }

    void checkContinuationAfterAdvance() throws Exception {
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            advanceSource(repository);
            var tag = repository.updateRef("refs/tags/older-release");
            tag.setExpectedOldObjectId(ObjectId.zeroId());
            tag.setNewObjectId(ObjectId.fromString(expected.get(PAGE_SIZE)));
            require(tag.update() == RefUpdate.Result.NEW, "The selected older commit could not receive a tag");
        }
        require(newer.equals(steps.revisionJson("/commits?ref=" + URLEncoder.encode(SOURCE, StandardCharsets.UTF_8))
                .path("capturedTip").asText()), "The fixture no longer exposes the current branch tip");
        var next = steps.revisionJson(continuedRead(selected));
        require(next.path("page").path("cursor").asText().equals(cursor) && next.path("page").path("complete").asBoolean()
                        && !next.path("page").has("nextCursor") && rows(next).equals(expected.subList(PAGE_SIZE, expected.size())),
                "The captured continuation lost, duplicated or substituted a commit");
        browser.keyboardActivate(NEXT, "Open the next history page");
        String nextLocation = "location.href==='" + route + "/after/" + cursor + "'";
        String olderRows = FIRST + "?.dataset.historyCommit==='" + expected.get(PAGE_SIZE) + "'";
        browser.waitForExpression(nextLocation + " && " + olderRows, "The older page has a canonical exact location");
        checkTabAvailability();
        require(expected.subList(PAGE_SIZE, expected.size()).equals(browser.evaluate(VISIBLE_IDS))
                        && Boolean.TRUE.equals(browser.evaluate(FIRST + "?.querySelector('[data-history-tag]')?.dataset.historyTag==='refs/tags/older-release' ")),
                "Browser history does not match the exact Git lineage and its tag");
        browser.reload();
        browser.waitForExpression(nextLocation + " && " + olderRows, "Reload restores the older page");
        browser.evaluate("history.back()");
        browser.waitForExpression("location.href==='" + route + "' && " + FIRST + "?.dataset.historyCommit==='" + selected + "'",
                "Back returns to the captured first page");
        browser.evaluate("history.forward()");
        browser.waitForExpression(nextLocation + " && " + olderRows, "Forward restores the same continuation");
        browser.keyboardActivate("document.querySelector('[data-widget-id=code-navigation]')",
                "Return from the continued history to the pinned repository Code view");
        browser.waitForExpression("document.querySelector('[data-latest-commit]')?.dataset.latestCommit==='" + selected + "' ",
                "Code shows the captured tip after viewing older commits");
    }

    void recoverContinuation() throws Exception {
        browser.navigate(route);
        browser.waitForExpression("!!" + NEXT, "The initial page is available before continuing during the outage");
        var recovery = new RepositoryReadRecovery(browser, hosted, ".repository-section--commits", endpoint,
                "[data-history-commit]", "[data-commit-history-retry]");
        String unavailable = recovery.failNextWindow(NEXT);
        require(unavailable.equals(endpoint + "?commitId=" + selected + "&cursor=" + cursor),
                "The temporary outage must affect the exact continued request");
        recovery.recover(unavailable, FIRST + "?.querySelector('.commit-object-link')");
        require(expected.subList(PAGE_SIZE, expected.size()).equals(browser.evaluate(VISIBLE_IDS)),
                "Retry substituted a different history page");
    }

    void recoverUnexpectedContinuation(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        var recovery = historyRecovery();
        String request = failUnexpectedContinuation(recovery, catalog);
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            advanceSource(repository);
        }
        require(newer.equals(steps.revisionJson("/commits?ref=" + URLEncoder.encode(SOURCE, StandardCharsets.UTF_8))
                .path("capturedTip").asText()), "The branch must move before retrying the captured window");
        var observed = recovery.recover(request, FIRST + "?.querySelector('.commit-object-link')");
        var actualRows = browser.evaluate(VISIBLE_IDS);
        var expectedRows = expected.subList(PAGE_SIZE, expected.size());
        var otherReads = observed.requests().stream().map(ReqWeb003CdpBrowser.BrowserRequest::pathAndQuery)
                .filter(path -> !request.equals(path)).toList();
        require(expectedRows.equals(actualRows), "The browser retry returned different rows: " + actualRows);
        require(otherReads.isEmpty(), "The browser retry issued other reads: " + otherReads);
        recovery.requireClearedReference(REFERENCE);
    }

    void denyUnexpectedContinuation(Path catalog) throws Exception {
        var recovery = historyRecovery();
        failUnexpectedContinuation(recovery, catalog);
        steps.removeCurrentRepositoryReadGrant();
        recovery.denied("You do not have read access to this repository.");
        recovery.requireClearedReference(REFERENCE);
    }

    private String failUnexpectedContinuation(RepositoryReadRecovery recovery, Path catalog) throws Exception {
        browser.navigate("about:blank");
        var opening = browser.markObservations();
        browser.navigate(route);
        browser.waitForExpression("!!" + NEXT + " && " + FIRST + "?.dataset.historyCommit==='" + selected + "'",
                "The captured first history page offers an older window");
        require(browser.waitFor(() -> browser.observationsSince(opening).responses().stream().anyMatch(reply ->
                        reply.status() == 200 && reply.pathAndQuery().contains("/file?commitId=")
                                && reply.pathAndQuery().endsWith("&path=README.md")),
                "The first history page completes its independent README read"),
                "The first history page did not finish loading the fixture README");
        String request = endpoint + "?commitId=" + selected + "&cursor=" + cursor;
        // The root tree starts a separate README read before the history retry.
        recovery.failInternalRead((String) browser.evaluate(NEXT + ".href"),
                () -> browser.keyboardActivate(NEXT, "Open the captured older history page"), request, catalog,
                REFERENCE, "/file?commitId=");
        return request;
    }

    private RepositoryReadRecovery historyRecovery() {
        return new RepositoryReadRecovery(browser, hosted, ".repository-section--commits", endpoint,
                "[data-history-commit], [data-history-next], [data-history-previous]", "[data-commit-history-retry]");
    }

    private void advanceSource(org.eclipse.jgit.lib.Repository repository) throws java.io.IOException {
        var change = repository.updateRef(SOURCE);
        change.setExpectedOldObjectId(ObjectId.fromString(selected));
        change.setNewObjectId(ObjectId.fromString(newer));
        require(change.update() == RefUpdate.Result.FAST_FORWARD, "The original branch could not advance");
    }

    void checkScope() throws Exception {
        steps.assertRevisionFailure(continuedRead(newer), 400);
        steps.assertRevisionFailure("/commits?ref=" + URLEncoder.encode(SOURCE, StandardCharsets.UTF_8) + "&cursor=" + cursor, 400);
        steps.assertRevisionFailure(continuedRead(selected) + "&cursor=" + cursor, 400);
    }

    void checkBudget() throws Exception {
        ObjectId tip = ObjectId.fromString(newer);
        ObjectId side;
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var walk = new RevWalk(repository); var objects = repository.newObjectInserter()) {
            ObjectId tree = walk.parseCommit(tip).getTree().getId();
            side = fixtureCommit(objects, tree, GRAPH_VISITS - 10, "Merge side", tip);
            for (int index = 0; index <= GRAPH_VISITS; index++) {
                tip = index == GRAPH_VISITS - 8
                        ? fixtureCommit(objects, tree, index, "Merge", tip, side)
                        : fixtureCommit(objects, tree, index, "Reachable history", tip);
            }
            objects.flush();
        }
        String selection = "/commits?commitId=" + tip.name();
        var seen = new HashSet<String>();
        String query = selection;
        for (int index = 0; index < GRAPH_VISITS / PAGE_SIZE; index++) {
            var result = steps.revisionJson(query);
            var page = result.path("page");
            var ids = rows(result);
            require(ids.size() == PAGE_SIZE && ids.stream().allMatch(seen::add),
                    "A bounded history page lost or duplicated rows");
            if (index + 1 == GRAPH_VISITS / PAGE_SIZE) {
                require(page.path("limitReached").asBoolean() && page.path("truncated").asBoolean()
                                && !page.path("complete").asBoolean() && !page.has("nextCursor"),
                        "The history graph limit did not terminate the continuation explicitly");
            } else {
                require(page.hasNonNull("nextCursor") && !page.path("limitReached").asBoolean(),
                        "History stopped before the graph budget");
                query = selection + "&cursor=" + page.path("nextCursor").asText();
            }
        }
        require(seen.size() == GRAPH_VISITS && seen.contains(side.name()),
                "The bounded walk must include the merge side exactly once");
    }

    private static ObjectId fixtureCommit(org.eclipse.jgit.lib.ObjectInserter objects, ObjectId tree, int index,
            String label, ObjectId... parents) throws java.io.IOException {
        var commit = new CommitBuilder();
        var author = new PersonIdent("History Fixture", "history@example.test",
                Instant.parse("2025-01-01T00:00:00Z").plusSeconds(index), ZoneOffset.UTC);
        commit.setAuthor(author);
        commit.setCommitter(author);
        commit.setTreeId(tree);
        commit.setParentIds(parents);
        commit.setMessage(label + " " + index);
        return objects.insert(commit);
    }

    void checkDenied() throws Exception {
        steps.assertRevisionFailure(continuedRead(selected), 403);
    }

    private String continuedRead(String commit) { return "/commits?commitId=" + commit + "&cursor=" + cursor; }

    private void checkTabAvailability() {
        require(Boolean.TRUE.equals(browser.evaluate(
                "!document.querySelector('[data-widget-id=commits-navigation] .repository-tab-state')")),
                "The Commits tab calls an available verified history page unavailable");
    }

    private static List<String> rows(JsonNode result) {
        var commits = new ArrayList<String>();
        for (var row : result.path("commits")) commits.add(row.path("objectId").asText());
        return List.copyOf(commits);
    }

    private static void require(boolean valid, String failure) {
        if (!valid) throw new AssertionError(failure);
    }
}
