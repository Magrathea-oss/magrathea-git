package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import works.magrathea.git.git.repository.application.HostedRefLimits;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter.RefDiscoveryStage;

final class CommitContainmentJourney {
    private static final String MAIN = "refs/heads/main";
    private static final String POINTING = "refs/heads/pointing";
    private static final String LOAD = "document.querySelector('[data-load-containing-branches]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String selected;
    private final String merged;
    private final String unrelated;

    CommitContainmentJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path hosted,
            String repository, String selected, String merged, String unrelated) {
        this.steps = steps; this.browser = browser; this.origin = origin; this.hosted = hosted;
        this.repository = repository; this.selected = selected; this.merged = merged; this.unrelated = unrelated;
    }

    void seed() throws Exception {
        git("update-ref", POINTING, selected);
        git("update-ref", "refs/heads/unrelated", unrelated);
        git("update-ref", "refs/tags/containment-tag", selected);
        for (int number = 1; number <= 18; number++) {
            git("update-ref", "refs/heads/z-contained/%02d".formatted(number), merged);
        }
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private String query(String commit) {
        return "/commit-containing-branches?commitId=" + commit;
    }

    private String detailLocation() {
        return origin + "/#/repositories/" + repository + "/commits/" + selected;
    }

    private void checkWindow(boolean includesMain) throws Exception {
        var expected = git("branch", "--contains", selected, "--sort=refname", "--format=%(refname):%(objectname)").lines().toList();
        require(expected.size() == (includesMain ? 20 : 19) && expected.contains(POINTING + ":" + selected)
                && expected.contains(MAIN + ":" + merged) == includesMain, "Fixture does not distinguish a second-parent merge from an exact tip");
        var result = steps.revisionJson(query(selected));
        var branches = result.path("branches");
        var items = new ArrayList<String>();
        branches.path("items").forEach(item -> items.add(item.path("fullRefName").asText() + ":" + item.path("fullCommitOid").asText()));
        require(result.path("commitId").asText().equals(selected) && branches.path("limit").asInt() == 16
                && branches.path("hasMore").asBoolean() && items.equals(expected.subList(0, 16)), "Containment window differs from native Git");
    }

    void checkInitial() throws Exception {
        checkWindow(true);
        steps.assertRevisionFailure(query("HEAD"), 404);
        steps.assertRevisionFailure(query(selected) + "&commitId=" + unrelated, 400);
        String retained = git("commit-tree", git("rev-parse", selected + "^{tree}"), "-m", "Retained unreferenced root");
        OpeningReviewJourney.finishHostedFixture(hosted);
        require(git("branch", "--contains", retained).isEmpty(), "The fixture root must have no containing branch");
        var empty = steps.revisionJson(query(retained)).path("branches");
        require(empty.path("items").isEmpty() && !empty.path("hasMore").asBoolean(), "An unreferenced commit should have a complete empty window");
        UUID id = UUID.fromString(repository);
        var moved = new AtomicBoolean();
        try (var reader = new LocalBareHostedRepositoryReadAdapter(hosted.getParent(), 1, 8,
                HostedRefLimits.hostedRefLimitsV1(), (observed, stage) -> {
                    if (!id.equals(observed) || stage != RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE
                            || !moved.compareAndSet(false, true)) return;
                    try {
                        git("update-ref", MAIN, unrelated, merged);
                        git("update-ref", MAIN, merged, unrelated);
                        OpeningReviewJourney.finishHostedFixture(hosted);
                    } catch (Exception e) {
                        throw new IllegalStateException("Could not move the real branch fixture", e);
                    }
                })) {
            try {
                reader.containingBranches(id, selected).block(Duration.ofSeconds(10));
                throw new AssertionError("A branch moved away and back and published an obsolete ref generation");
            } catch (RepositoryBrowsingException rejected) {
                require(moved.get() && rejected.reason() == Reason.REF_STATE_CHANGED, "Expected a ref generation conflict");
            }
        }
        checkWindow(true);
    }

    void browserJourney() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(detailLocation());
        browser.waitForText("Reviewed content");
        browser.keyboardActivate(LOAD, "Show containing branches");
        String mainLink = "document.querySelector('[data-containing-branch=\"refs/heads/main\"]')";
        browser.waitForExpression("!!" + mainLink, "Main contains the inspected second-parent commit");
        String pinned = origin + "/#/repositories/" + repository + "/revision/" + merged + "/code";
        require(pinned.equals(browser.evaluate(mainLink + ".href")), "The branch result does not pin its captured Git tip");
        browser.waitForText("More matching branches");
        git("update-ref", MAIN, unrelated, merged);
        OpeningReviewJourney.finishHostedFixture(hosted);
        checkWindow(false);
        browser.keyboardActivate(LOAD, "Refresh containing branches");
        browser.waitForExpression("!document.querySelector('[data-containing-branch=\"refs/heads/main\"]')"
                + " && !!document.querySelector('[data-containing-branch=\"refs/heads/pointing\"]')"
                + " && document.documentElement.scrollWidth <= innerWidth", "The refreshed page excludes main and retains the exact branch");
        browser.navigate(pinned);
        browser.waitForText("review.txt");
        require(pinned.equals(browser.evaluate("location.href")), "The captured Code link moved with the branch");
    }

    void checkDenied() throws Exception {
        browser.navigate(detailLocation());
        browser.waitForText("Reviewed content");
        browser.keyboardActivate(LOAD, "Load before revoking READ");
        browser.waitForExpression("!!document.querySelector('[data-containing-branch]')", "The initial branch results are visible");
        steps.removeCurrentRepositoryReadGrant();
        var refused = steps.get("/api/repositories/" + repository + query(selected));
        require(refused.statusCode() == 403 && !refused.body().contains(selected) && !refused.body().contains(POINTING),
                "Revocation disclosed containing branches");
        browser.keyboardActivate(LOAD, "Refresh after revoking READ");
        browser.waitForText("Current access does not allow reading containing branches.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-containing-branch]')")),
                "A denied refresh retained the previously displayed branches");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + LOAD + " && !document.querySelector('[data-containing-branch]')")),
                "Revocation left containing branches visible");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
