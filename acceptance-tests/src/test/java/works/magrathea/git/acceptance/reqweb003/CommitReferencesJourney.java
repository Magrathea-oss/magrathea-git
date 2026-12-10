package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.TagBuilder;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.git.repository.application.HostedRefLimits;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryReadAdapter.RefDiscoveryStage;

final class CommitReferencesJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MOVING_BRANCH = "refs/heads/inspect-movable";
    private static final String MOVING_TAG = "refs/tags/inspect-movable";
    private static final String NESTED_TAG = "refs/tags/nested-inspect";
    private static final String DIRECT_TAG = "refs/tags/release-inspect";
    private static final String MARKERS = "[data-commit-ref]";

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path hosted;
    private final URI origin;
    private final String repository;
    private final String inspected;
    private final String parent;
    private final String location;
    private String nestedOid;
    private JsonNode changes;
    private List<String> historyIds;

    CommitReferencesJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path hosted, URI origin,
            String repository, String inspected, String parent) {
        this.steps = steps;
        this.browser = browser;
        this.hosted = hosted;
        this.origin = origin;
        this.repository = repository;
        this.inspected = inspected;
        this.parent = parent;
        location = origin + "/#/repositories/" + repository + "/commits/" + inspected + "/parents/" + parent;
    }

    void publish() throws Exception {
        try (var git = openGit()) {
            ObjectId target = ObjectId.fromString(inspected);
            update(git, MOVING_BRANCH, target, ObjectId.zeroId(), RefUpdate.Result.NEW);
            update(git, MOVING_TAG, target, ObjectId.zeroId(), RefUpdate.Result.NEW);
            ObjectId direct = annotate(git, DIRECT_TAG, target, Constants.OBJ_COMMIT, "Inspected release");
            nestedOid = annotate(git, NESTED_TAG, direct, Constants.OBJ_TAG, "Release alias").name();
            for (int index = 0; index < 17; index++) {
                String ref = String.format(Locale.ROOT, "refs/tags/z-inspect-%02d", index);
                update(git, ref, target, ObjectId.zeroId(), RefUpdate.Result.NEW);
            }
        }
    }

    void checkInitial() throws Exception {
        var detail = detail(inspected, "&parentId=" + parent);
        changes = detail.path("changes");
        require(detail.path("base").asText().equals(parent) && changes.toString().contains("Current default"),
                "The commit fixture did not retain the selected parent patch");
        var refs = detail.path("references");
        require(refs.path("status").asText().equals("available"),
                "The commit detail omitted a verified current ref window for its exact Git object");
        checkRefs(refs, false);
        browser.setViewport(390, 844, true);
        browser.navigate(location);
        browser.waitForExpression(browserRef(NESTED_TAG) + "?.textContent==='nested-inspect' && !!" + browserRef(MOVING_BRANCH)
                + " && !!document.querySelector('[data-commit-refs-truncated=tags]')", "The exact matching refs and the tag bound");
        checkPatch();
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "Commit references overflowed the mobile viewport");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.repository-current-ref')")),
                "The repository default was displayed as the current ref of an exact commit");
    }

    void move() throws Exception {
        try (var git = openGit()) {
            ObjectId expected = ObjectId.fromString(inspected);
            ObjectId updated = ObjectId.fromString(parent);
            update(git, MOVING_BRANCH, updated, expected, RefUpdate.Result.FORCED);
            update(git, MOVING_TAG, updated, expected, RefUpdate.Result.FORCED);
        }
    }

    void checkReload() throws Exception {
        var detail = detail(inspected, "&parentId=" + parent);
        checkRefs(detail.path("references"), true);
        require(changes.equals(detail.path("changes")), "Changing refs rewrote the commit patch");
        var earlier = detail(parent, "").path("references");
        require(names(earlier.path("branches")).contains(MOVING_BRANCH) && names(earlier.path("tags")).contains(MOVING_TAG),
                "The ref labels did not follow their updated exact commit");
        browser.reload();
        browser.waitForExpression("!!" + browserRef(NESTED_TAG) + " && !" + browserRef(MOVING_BRANCH)
                + " && !" + browserRef(MOVING_TAG), "Reload removes labels that now point to another commit");
        checkPatch();
    }

    void checkRefBound() throws Exception {
        try (var git = openGit()) {
            annotate(git, "refs/tags/a-inspect-large", ObjectId.fromString(inspected), Constants.OBJ_COMMIT, "x".repeat(17_000));
        }
        var detail = detail(inspected, "&parentId=" + parent);
        var refs = detail.path("references");
        require(refs.path("status").asText().equals("unavailable") && !refs.has("branches") && !refs.has("tags")
                && changes.equals(detail.path("changes")), "An unverified ref window leaked rows or changed the commit inspection");
        browser.reload();
        browser.waitForExpression("document.querySelector('[data-commit-refs-status]')?.textContent==='References unavailable.'"
                + " && !document.querySelector('" + MARKERS + "')", "The browser reports unavailable references and removes old labels");
        checkPatch();
    }

    void checkConcurrentCapture() throws Exception {
        UUID id = UUID.fromString(repository);
        var moved = new AtomicBoolean();
        try (var reader = racingReader(moved)) {
            var result = reader.inspectCommit(id, inspected, Optional.of(parent)).block(Duration.ofSeconds(10));
            require(moved.get() && result != null && result.objectId().equals(inspected) && result.base().equals(Optional.of(parent))
                            && result.references().isEmpty() && result.changes().stream().anyMatch(file -> file.patch().contains("Current default")),
                    "The changed ref generation published labels or discarded the pinned diff");
        }
        checkRefs(detail(inspected, "&parentId=" + parent).path("references"), true);
    }

    void checkHistoryInitial() throws Exception {
        var result = history("commitId=" + inspected);
        historyIds = commitIds(result);
        require(!historyIds.isEmpty() && historyIds.getFirst().equals(inspected) && historyIds.contains(parent),
                "Pinned history did not include both fixture commits");
        checkHistoryWindows(result, false);
        var branch = history("ref=refs/heads/main");
        require(branch.path("capturedTip").asText().equals(inspected) && commitIds(branch).equals(historyIds),
                "Exact branch history differs from its actual current tip");
        checkHistoryWindows(branch, false);
        browser.setViewport(1440, 900, false);
        browser.navigate(origin + "/#/repositories/" + repository + "/revision/" + inspected + "/code");
        browser.waitForExpression("document.querySelector('[data-latest-commit-tag]')?.textContent==='inspect-movable'",
                "The latest summary shows a tag at its exact commit");
        browser.setViewport(390, 844, true);
        browser.navigate(historyLocation());
        browser.waitForExpression(historyTag(inspected, NESTED_TAG) + "?.textContent==='nested-inspect' && !!"
                + historyTag(inspected, MOVING_TAG)
                + " && !!document.querySelector('[data-history-tags-truncated]')"
                + " && !document.querySelector('[data-history-tag=\"refs/tags/blob-only\"]')"
                + " && document.documentElement.scrollWidth<=document.documentElement.clientWidth",
                "History shows exact bounded tags in their commit rows at a narrow width");
    }

    void checkHistoryReload() throws Exception {
        var result = history("commitId=" + inspected);
        require(commitIds(result).equals(historyIds), "A tag move changed the immutable commit window");
        checkHistoryWindows(result, true);
        browser.reload();
        browser.waitForExpression("location.href===" + JSON.writeValueAsString(historyLocation())
                + " && !!" + historyTag(parent, MOVING_TAG) + " && !" + historyTag(inspected, MOVING_TAG)
                + " && !!" + historyTag(inspected, NESTED_TAG), "Reload moves only the tag to its new exact commit");
    }

    void checkHistoryUnavailable() throws Exception {
        var moved = new AtomicBoolean();
        try (var reader = racingReader(moved)) {
            var result = reader.browseHistoryAtCommit(UUID.fromString(repository), inspected, 10).block(Duration.ofSeconds(10));
            require(moved.get() && result != null && result.capturedTip().equals(inspected)
                    && result.tagLabels().isEmpty() && result.commits().stream().anyMatch(commit -> commit.objectId().equals(parent)),
                    "The changed tag generation published history tags or discarded the commits");
        }
        checkHistoryWindows(history("commitId=" + inspected), true);
        try (var git = openGit()) {
            annotate(git, "refs/tags/a-history-large", ObjectId.fromString(inspected), Constants.OBJ_COMMIT, "x".repeat(17_000));
        }
        var unavailable = history("commitId=" + inspected);
        require(commitIds(unavailable).equals(historyIds) && unavailable.path("tagLabels").path("status").asText().equals("unavailable")
                && !unavailable.toString().contains(NESTED_TAG), "An oversized tag leaked a partial observation or changed history");
        browser.reload();
        browser.waitForExpression("document.querySelector('[data-history-tag-status]')?.textContent==='Tag labels unavailable.'"
                + " && !!document.querySelector('.commit-object-link') && !document.querySelector('[data-history-tag]')",
                "Unverified tag labels disappear while the commit links remain");
    }

    void checkHistoryDenied() throws Exception {
        var denied = steps.get(historyApi("commitId=" + inspected));
        require(denied.statusCode() == 403 && !denied.body().contains(inspected) && !denied.body().contains("tagLabels"),
                "Denied history disclosed commits or tag observations");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-history-tag], .commit-object-link')")),
                "The browser retained history after READ was revoked");
    }

    private LocalBareHostedRepositoryReadAdapter racingReader(AtomicBoolean moved) {
        UUID id = UUID.fromString(repository);
        return new LocalBareHostedRepositoryReadAdapter(hosted.getParent(), 1, 8,
                HostedRefLimits.hostedRefLimitsV1(), (observed, stage) -> {
                    if (!id.equals(observed) || stage != RefDiscoveryStage.INITIAL_CAPTURE_COMPLETE
                            || !moved.compareAndSet(false, true)) return;
                    try (var git = openGit()) {
                        ObjectId before = ObjectId.fromString(nestedOid);
                        ObjectId alternate = ObjectId.fromString(parent);
                        update(git, NESTED_TAG, alternate, before, RefUpdate.Result.FORCED);
                        update(git, NESTED_TAG, before, alternate, RefUpdate.Result.FORCED);
                    } catch (Exception error) {
                        throw new IllegalStateException("Could not update the real reftable capture fixture", error);
                    }
                });
    }

    private void checkHistoryWindows(JsonNode result, boolean moved) {
        require(result.path("tagLabels").path("status").asText().equals("available"), "The history lacks a verified tag capture");
        var inspectedTags = historyRow(result, inspected).path("tags");
        var parentTags = historyRow(result, parent).path("tags");
        require(inspectedTags.path("limit").asInt() == 16 && inspectedTags.path("hasMore").asBoolean()
                && names(inspectedTags).size() == 16 && names(inspectedTags).equals(names(inspectedTags).stream().sorted().toList())
                && names(inspectedTags).contains(NESTED_TAG) && names(inspectedTags).contains(MOVING_TAG) != moved
                && names(parentTags).contains(MOVING_TAG) == moved && names(parentTags).contains("refs/tags/selected-lightweight")
                && !result.toString().contains("refs/tags/blob-only"), "Tag windows do not match their exact commits and bounds");
        for (var row : result.path("commits")) for (var tag : row.path("tags").path("items")) {
            require(tag.path("fullPeeledOid").asText().equals(row.path("objectId").asText())
                    && tag.path("peeledType").asText().equals("commit"), "A tag decorated an unrelated history commit");
        }
    }

    private static JsonNode historyRow(JsonNode result, String oid) {
        for (var row : result.path("commits")) if (row.path("objectId").asText().equals(oid)) return row;
        throw new AssertionError("Missing commit " + oid);
    }

    private static List<String> commitIds(JsonNode result) {
        var ids = new ArrayList<String>();
        result.path("commits").forEach(row -> ids.add(row.path("objectId").asText()));
        return ids;
    }

    private JsonNode history(String query) throws Exception {
        var response = steps.get(historyApi(query));
        require(response.statusCode() == 200 && response.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "The scoped history is unavailable or cacheable: " + response.statusCode());
        var body = JSON.readTree(response.body());
        require(body.path("repositoryId").asText().equals(repository) && body.path("capturedTip").asText().equals(inspected),
                "History changed repository or selected tip");
        return body;
    }

    private String historyApi(String query) { return "/api/repositories/" + repository + "/commits?" + query; }

    private String historyLocation() { return origin + "/#/repositories/" + repository + "/revision/" + inspected + "/commits"; }

    private static String historyTag(String commit, String tag) {
        return "document.querySelector('[data-history-commit=\"" + commit + "\"] [data-history-tag=\"" + tag + "\"]')";
    }

    void checkDenied() throws Exception {
        var denied = steps.get(api(inspected, "&parentId=" + parent));
        require(denied.statusCode() == 403 && !denied.body().contains("references") && !denied.body().contains("Current default"),
                "Denied detail did not preserve the commit read contract: " + denied.statusCode());
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('" + MARKERS + ", .commit-patch')")),
                "The browser retained ref labels or a patch after READ was revoked");
    }

    private void checkRefs(JsonNode refs, boolean moved) {
        var branches = refs.path("branches");
        require(branches.path("limit").asInt() == 16 && !branches.path("hasMore").asBoolean()
                && names(branches).equals(moved ? List.of("refs/heads/main") : List.of(MOVING_BRANCH, "refs/heads/main")),
                "The branch window was not exact and ordered");
        branches.path("items").forEach(branch -> require(branch.path("fullCommitOid").asText().equals(inspected),
                "A branch points to another commit"));
        var tags = refs.path("tags");
        List<String> expected = new ArrayList<>();
        if (!moved) expected.add(MOVING_TAG);
        expected.addAll(List.of(NESTED_TAG, DIRECT_TAG));
        IntStream.range(0, 16 - expected.size()).mapToObj(index -> String.format(Locale.ROOT, "refs/tags/z-inspect-%02d", index))
                .forEach(expected::add);
        require(tags.path("limit").asInt() == 16 && tags.path("hasMore").asBoolean() && names(tags).equals(expected),
                "The tag window did not filter exact targets before applying its bound");
        tags.path("items").forEach(tag -> require(tag.path("fullPeeledOid").asText().equals(inspected)
                && tag.path("peeledType").asText().equals("commit"), "A non-commit tag or another target escaped the filter"));
        var nested = tags.path("items").get(moved ? 0 : 1);
        require(nested.path("fullDirectOid").asText().equals(nestedOid) && nested.path("form").asText().equals("annotated"),
                "The nested tag lost its direct object or annotated identity");
    }

    private static List<String> names(JsonNode page) {
        List<String> names = new ArrayList<>();
        page.path("items").forEach(item -> names.add(item.path("fullRefName").asText()));
        return names;
    }

    private void checkPatch() {
        browser.waitForExpression("location.href===" + JSON.writeValueAsString(location)
                + " && document.querySelector('[data-diff-parent][aria-current]')?.dataset.diffParent==='" + parent + "'"
                + " && document.querySelector('.commit-patch')?.textContent.includes('+# Current default')", "The exact parent and patch");
    }

    private JsonNode detail(String oid, String parentQuery) throws Exception {
        var result = steps.get(api(oid, parentQuery));
        require(result.statusCode() == 200 && result.headers().firstValue("Cache-Control").orElse("").contains("no-store"),
                "Commit detail lacked an authorized, non-cacheable response: " + result.statusCode());
        var body = JSON.readTree(result.body());
        require(body.path("repositoryId").asText().equals(repository) && body.path("objectId").asText().equals(oid),
                "Commit detail changed repository or object identity");
        return body;
    }

    private String api(String oid, String parentQuery) {
        return "/api/repositories/" + repository + "/commit?commitId=" + oid + parentQuery;
    }

    private Repository openGit() throws Exception {
        return new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
    }

    private static ObjectId annotate(Repository git, String ref, ObjectId target, int type, String message) throws Exception {
        try (var objects = git.newObjectInserter()) {
            var tag = new TagBuilder();
            tag.setTag(ref.substring(Constants.R_TAGS.length()));
            tag.setObjectId(target, type);
            tag.setMessage(message);
            ObjectId id = objects.insert(tag);
            objects.flush();
            update(git, ref, id, ObjectId.zeroId(), RefUpdate.Result.NEW);
            return id;
        }
    }

    private static void update(Repository git, String ref, ObjectId target, ObjectId old,
            RefUpdate.Result expected) throws Exception {
        var change = git.updateRef(ref);
        change.setExpectedOldObjectId(old);
        change.setNewObjectId(target);
        require(change.forceUpdate() == expected, "Could not write exact fixture " + ref);
    }

    private static String browserRef(String ref) {
        return "document.querySelector('[data-commit-ref=\"" + ref + "\"]')";
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
