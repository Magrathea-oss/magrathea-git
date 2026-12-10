package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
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

final class CommitTagContainmentJourney {
    private static final String MOVING = "refs/tags/!contains/01-moving";
    private static final String NESTED = "refs/tags/!contains/02-nested";
    private static final String EXACT = "refs/tags/!contains/03-exact";
    private static final String RELATION = "urn:magrathea-git:rel:commit-containing-tags";
    private static final String LOAD = "document.querySelector('[data-load-containing-tags]')";
    private static final String TAG = "document.querySelector('[data-containing-tag=\"" + MOVING + "\"]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String selected;
    private final String merged;
    private final String unrelated;

    CommitTagContainmentJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path hosted,
            String repository, String selected, String merged, String unrelated) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.repository = repository;
        this.selected = selected;
        this.merged = merged;
        this.unrelated = unrelated;
    }

    void seed() throws Exception {
        git("update-ref", MOVING, merged);
        git("tag", "--no-sign", "-a", "!contains/02-inner", merged, "-m", "Inner tag on a merge");
        git("tag", "--no-sign", "-a", "!contains/02-nested", "!contains/02-inner", "-m", "Outer tag");
        git("update-ref", EXACT, selected);
        git("update-ref", "refs/tags/!contains/04-unrelated", unrelated);
        git("update-ref", "refs/tags/!contains/05-tree", git("rev-parse", selected + "^{tree}"));
        git("tag", "--no-sign", "-a", "!contains/06-blob", selected + ":review.txt", "-m", "Blob annotation");
        for (int index = 1; index <= 16; index++) {
            git("update-ref", "refs/tags/z-contained/%02d".formatted(index), merged);
        }
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void checkInitial() throws Exception {
        var detail = steps.revisionJson("/commit?commitId=" + selected);
        require((origin + api() + query(selected)).equals(detail.path("_links").path(RELATION).path("href").asText()),
                "The authorized commit must advertise the exact native containing tags read");
        checkWindow(true);
        steps.assertRevisionFailure(query("HEAD"), 404);
        steps.assertRevisionFailure(query(selected) + "&commitId=" + unrelated, 400);
        String detached = git("commit-tree", git("rev-parse", selected + "^{tree}"), "-m", "Retained without a tag");
        OpeningReviewJourney.finishHostedFixture(hosted);
        require(git("tag", "--contains", detached).isEmpty(), "The selected detached commit must have no matching tag");
        var empty = steps.revisionJson(query(detached)).path("tags");
        require(empty.path("items").isEmpty() && !empty.path("hasMore").asBoolean(), "Expected a complete empty tag window");
        verifyConcurrentGeneration();
        verifyWorkLimit();
        verifyMissingTag();
        checkWindow(true);
    }

    private void verifyConcurrentGeneration() {
        UUID id = UUID.fromString(repository);
        var moved = new AtomicBoolean();
        try (var reader = new LocalBareHostedRepositoryReadAdapter(hosted.getParent(), 1, 8,
                HostedRefLimits.hostedRefLimitsV1(), (observed, stage) -> {
                    if (!id.equals(observed) || stage != RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE
                            || !moved.compareAndSet(false, true)) return;
                    try {
                        git("update-ref", MOVING, unrelated, merged);
                        git("update-ref", MOVING, merged, unrelated);
                        OpeningReviewJourney.finishHostedFixture(hosted);
                    } catch (Exception failure) {
                        throw new IllegalStateException("Could not move the real tag fixture", failure);
                    }
                })) {
            expectFailure(reader, Reason.REF_STATE_CHANGED);
            require(moved.get(), "The real tag generation must move away and back before publication");
        }
    }

    private void verifyWorkLimit() {
        var limits = new HostedRefLimits(4, 8, 16_384, 64, 64);
        try (var reader = new LocalBareHostedRepositoryReadAdapter(hosted.getParent(), 1, 8, limits)) {
            expectFailure(reader, Reason.REQUEST_LIMIT_EXCEEDED);
        }
    }

    private void expectFailure(LocalBareHostedRepositoryReadAdapter reader, Reason reason) {
        try {
            reader.containingTags(UUID.fromString(repository), selected).block(Duration.ofSeconds(10));
            throw new AssertionError("Tag containment published a window after " + reason);
        } catch (RepositoryBrowsingException rejected) {
            require(rejected.reason() == reason, "Expected " + reason + " for the containing tag read");
        }
    }

    private void verifyMissingTag() throws Exception {
        String direct = git("rev-parse", NESTED);
        var object = hosted.resolve("objects").resolve(direct.substring(0, 2)).resolve(direct.substring(2));
        var held = hosted.resolve("held-containment-tag");
        Files.move(object, held);
        try {
            var unavailable = steps.get(api() + query(selected));
            require(unavailable.statusCode() == 503 && !unavailable.body().contains(direct)
                            && !unavailable.body().contains(EXACT), "An unavailable tag object must withhold the complete window");
        } finally {
            Files.move(held, object);
        }
    }

    private void checkWindow(boolean includesMoving) throws Exception {
        var expected = git("tag", "--contains", selected, "--sort=refname", "--format=%(refname)").lines().toList();
        require(expected.size() == (includesMoving ? 20 : 19) && expected.contains(MOVING) == includesMoving
                && expected.contains(NESTED) && expected.contains(EXACT) && !expected.contains("refs/tags/!contains/05-tree"),
                "The tag fixture must distinguish exact, second-parent, unrelated and non-commit Git targets");
        var result = steps.revisionJson(query(selected));
        var tags = result.path("tags");
        var actual = new ArrayList<String>();
        for (var tag : tags.path("items")) {
            String ref = tag.path("fullRefName").asText();
            actual.add(ref);
            require("commit".equals(tag.path("peeledType").asText()) && ref.equals("refs/tags/" + tag.path("shortName").asText())
                            && git("rev-parse", ref).equals(tag.path("fullDirectOid").asText())
                            && git("rev-parse", ref + "^{commit}").equals(tag.path("fullPeeledOid").asText()),
                    "The containing tag must preserve both its recorded object and its recursively peeled commit");
        }
        require(repository.equals(result.path("repositoryId").asText()) && selected.equals(result.path("commitId").asText())
                && tags.path("limit").asInt() == 16 && tags.path("hasMore").asBoolean() && actual.equals(expected.subList(0, 16)),
                "The bounded containing tag window must match native Git in refname order");
    }

    void browse() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(detailLocation());
        browser.waitForText("Reviewed content");
        browser.keyboardActivate(LOAD, "Show containing tags");
        browser.waitForExpression("!!" + TAG, "The moved tag initially contains the selected second-parent commit");
        String pinned = origin + "/#/repositories/" + repository + "/revision/" + merged + "/code";
        require(pinned.equals(browser.evaluate(TAG + ".href")), "The tagged revision link must pin the observed Git commit");
        browser.waitForText("More matching tags");
        git("update-ref", MOVING, unrelated, merged);
        OpeningReviewJourney.finishHostedFixture(hosted);
        browser.keyboardActivate(LOAD, "Refresh containing tags");
        browser.waitForExpression("!" + TAG + " && !!document.querySelector('[data-containing-tag=\"" + EXACT + "\"]')"
                + " && document.documentElement.scrollWidth <= innerWidth", "Refresh excludes the moved tag and retains the exact tag");
        checkWindow(false);
        browser.navigate(pinned);
        browser.waitForText("review.txt");
        require(pinned.equals(browser.evaluate("location.href")), "The captured Code link must survive a tag move");
    }

    void deny() throws Exception {
        browser.navigate(detailLocation());
        browser.waitForText("Reviewed content");
        browser.keyboardActivate(LOAD, "Show containing tags before revocation");
        browser.waitForExpression("!!document.querySelector('[data-containing-tag]')", "Containing tags are visible");
        steps.removeCurrentRepositoryReadGrant();
        var refused = steps.get(api() + query(selected));
        require(refused.statusCode() == 403 && !refused.body().contains(selected) && !refused.body().contains(EXACT),
                "Revoked READ must conceal the tag window");
        browser.keyboardActivate(LOAD, "Refresh containing tags after revocation");
        browser.waitForText("Current access does not allow reading containing tags.");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-containing-tag]')")),
                "A denied tag refresh must remove the previous result");
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private String api() { return "/api/repositories/" + repository; }
    private String query(String commit) { return "/commit-containing-tags?commitId=" + commit; }
    private String detailLocation() { return origin + "/#/repositories/" + repository + "/commits/" + selected; }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
