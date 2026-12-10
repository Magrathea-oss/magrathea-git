package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

final class CombinedMergeDiffJourney {
    private static final String RESOLUTION = "docs/resolution.txt";
    private static final String OPAQUE = "docs/opaque.txt";
    private static final String TITLE = "Resolve a three-parent merge";
    private static final String LOAD = "document.querySelector('[data-load-merge-combined-diff]')";
    private static final String PREVIEW = "document.querySelector('[data-combined-merge-diff]')";
    private static final String PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String UNAVAILABLE = "Git could not read an object required for this revision.";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final String repository;
    private final Path seed;
    private final Path hosted;
    private final List<String> parents = new ArrayList<>();
    private String merge;
    private String empty;
    private String tooLarge;
    private String invalidUtf8;
    private String advanced;

    CombinedMergeDiffJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, String repository,
            Path seed, Path hosted) {
        this.steps = steps; this.browser = browser; this.origin = origin; this.repository = repository; this.seed = seed; this.hosted = hosted;
    }

    void seedMerge() throws Exception {
        seed(false);
    }

    void seedObjectFaults() throws Exception {
        seed(true);
    }

    private void seed(boolean loose) throws Exception {
        if (loose) {
            Files.createDirectories(seed.resolve("unchanged-folder"));
            Files.writeString(seed.resolve("docs/.gitattributes"), "opaque.txt -diff\n");
            Files.writeString(seed.resolve("unchanged-folder/.gitattributes"), "*.txt -diff\n");
            git("add", "-A");
            git("commit", "-m", "Record unchanged attribute rules");
        }
        String base = commit("rev-parse", "main");
        for (String name : List.of("left", "right", "third")) {
            git("checkout", "-b", "combined-" + name, base);
            Files.writeString(seed.resolve(RESOLUTION), "common\n" + name + " parent line\n");
            Files.writeString(seed.resolve(OPAQUE), "opaque on " + name + "\n");
            if (name.equals("left")) Files.writeString(seed.resolve("retained-from-left.txt"), "Only changed from other parents\n");
            git("add", "-A");
            git("commit", "-m", "Prepare " + name + " merge parent");
            parents.add(commit("rev-parse", "HEAD"));
        }
        git("checkout", "combined-left");
        empty = mergeTree(commit("rev-parse", "HEAD^{tree}"), "Record an unchanged tree merge");
        Files.writeString(seed.resolve(RESOLUTION), "common\nresolved <literal> café\n");
        Files.writeString(seed.resolve(OPAQUE), "opaque merge resolution\n");
        if (!loose) Files.writeString(seed.resolve(".gitattributes"), "docs/opaque.txt -diff\n");
        merge = stagedMerge(TITLE);
        Files.writeString(seed.resolve(RESOLUTION), "x".repeat(140_000) + "\n");
        tooLarge = stagedMerge("Record an oversized combined diff");
        Files.write(seed.resolve(RESOLUTION), new byte[]{(byte) 0xc3, 0x28, 0x0a});
        invalidUtf8 = stagedMerge("Record a combined diff with invalid UTF-8");
        git("update-ref", "refs/heads/main", merge);
        git("update-ref", "refs/heads/combined-empty", empty);
        git("update-ref", "refs/heads/combined-large", tooLarge);
        git("update-ref", "refs/heads/combined-invalid", invalidUtf8);
        if (loose) {
            advanced = commit("commit-tree", commit("rev-parse", merge + "^{tree}"), "-p", merge, "-m", "Advance beyond the captured merge");
            git("update-ref", "refs/heads/combined-retry-head", advanced);
            git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/*:refs/heads/*");
        } else {
            git("--git-dir=" + hosted, "fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/*:refs/heads/*");
        }
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    private String stagedMerge(String title) throws Exception {
        git("add", "-A");
        return mergeTree(commit("write-tree"), title);
    }

    private String mergeTree(String tree, String title) throws Exception {
        var args = new ArrayList<>(List.of("commit-tree", tree, "-m", title));
        for (String parent : parents) args.addAll(List.of("-p", parent));
        return commit(args.toArray(String[]::new));
    }

    private String commit(String... arguments) throws Exception {
        return git(arguments).strip();
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), seed);
    }

    private String nativeDiff(String oid) throws Exception {
        return git("--no-replace-objects", "--attr-source=" + oid, "show", "--cc", "--combined-all-paths", "--format=",
                "--no-color", "--no-ext-diff", "--no-textconv", "--abbrev=12", oid, "--");
    }

    private static String query(String oid) {
        return "/commit-merge-diff?commitId=" + oid;
    }

    void recoverRequiredMergeBlob() throws Exception {
        checkGit();
        browser.setViewport(390, 844, true);
        browser.navigate(location());
        browser.waitForText(TITLE);
        String oid = commit("rev-parse", merge + "^3:" + RESOLUTION);
        withoutObject(oid, () -> {
            try {
                hostedDiff();
                throw new AssertionError("Native Git accepted an unavailable required source blob");
            } catch (AssertionError failure) {
                require(failure.getMessage().contains("unable to read " + oid) && failure.getMessage().contains("diff --cc " + OPAQUE),
                        "Native Git must identify the missing blob after producing an earlier diff");
            }
            requireObjectFailure(oid);
            openUnavailable();
            git("--git-dir=" + hosted, "update-ref", "refs/heads/main", advanced, merge);
            OpeningReviewJourney.finishHostedFixture(hosted);
        });
        Object history = browser.evaluate("history.length");
        var checkpoint = browser.markObservations();
        show();
        checkPreview();
        var reads = browser.observationsSince(checkpoint);
        require(history.equals(browser.evaluate("history.length")) && reads.requests().size() == 1
                && reads.responses().stream().anyMatch(reply -> reply.status() == 200 && endpoint().equals(reply.pathAndQuery()))
                && Boolean.TRUE.equals(browser.evaluate("document.activeElement===" + LOAD)),
                "Retry changed history, the request, or keyboard focus");
    }

    void checkRequiredInputs() throws Exception {
        for (String name : List.of(merge + "^3", merge + "^3:docs")) {
            String oid = commit("rev-parse", name);
            withoutObject(oid, () -> requireObjectFailure(oid));
        }
        String attributes = commit("rev-parse", merge + ":docs/.gitattributes");
        withoutObject(attributes, () -> {
            require(hostedDiff().contains("opaque merge resolution"), "Native Git must demonstrate the successful but different diff");
            requireObjectFailure(attributes);
        });
        steps.assertRevisionFailure(query("1".repeat(40)), 404);
        steps.assertRevisionFailure(query(attributes), 404);
    }

    void checkIndependentObjects() throws Exception {
        var expected = steps.revisionJson(query(merge));
        for (String file : List.of("retained-from-left.txt", "unchanged-folder/.gitattributes")) {
            String blob = commit("rev-parse", merge + ":" + file);
            withoutObject(blob, () -> require(expected.equals(steps.revisionJson(query(merge)))
                            && expected.path("content").asText().equals(hostedDiff()),
                    "An object outside the combined changes affected the native result"));
        }
        git("--git-dir=" + hosted, "fsck", "--strict", "--no-dangling");
    }

    void denyObjectRetry() throws Exception {
        browser.keyboardActivate(LOAD, "Close the combined diff before rereading");
        String oid = commit("rev-parse", merge + "^3:" + RESOLUTION);
        withoutObject(oid, () -> {
            openUnavailable();
            steps.removeCurrentRepositoryReadGrant();
            browser.keyboardActivate(LOAD, "Retry after repository READ is withdrawn");
            browser.waitForText("Current access does not allow reading this combined diff.");
            var denied = steps.get(endpoint());
            require(denied.statusCode() == 403 && !denied.body().contains(oid) && !denied.body().contains(PROBLEM)
                    && Boolean.TRUE.equals(browser.evaluate("!" + PREVIEW)), "A denial disclosed unavailable Git objects or diff output");
        });
    }

    private String endpoint() {
        return "/api/repositories/" + repository + query(merge);
    }

    private String hostedDiff() throws Exception {
        return git("--git-dir=" + hosted, "--no-replace-objects", "--attr-source=" + merge, "show", "--cc", "--combined-all-paths",
                "--format=", "--no-color", "--no-ext-diff", "--no-textconv", "--abbrev=12", merge, "--");
    }

    private void requireObjectFailure(String oid) throws Exception {
        var failed = steps.get(endpoint());
        require(failed.statusCode() == 503, "Expected an unavailable combined diff object, received HTTP " + failed.statusCode());
        var problem = JSON.readTree(failed.body());
        require(PROBLEM.equals(problem.path("type").asText()) && !problem.has("content") && !problem.has("parents")
                && failed.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && !failed.body().contains(oid) && !failed.body().contains(hosted.toString()),
                "The unavailable object produced an unsafe or partial diff: " + problem.path("type").asText());
    }

    private void openUnavailable() {
        browser.keyboardActivate(LOAD, "Read the combined diff during an object failure");
        browser.waitForText(UNAVAILABLE);
        require(Boolean.TRUE.equals(browser.evaluate("!" + PREVIEW + " && " + LOAD + ".textContent==='Try again'"
                + " && !!document.querySelector('.commit-inspection .commit-patch')")), "The failure did not leave the selected parent and exact retry available");
    }

    private void withoutObject(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolveSibling("withheld-merge-diff-object");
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

    void checkGit() throws Exception {
        var expected = nativeDiff(merge);
        require(expected.contains("diff --cc " + RESOLUTION) && expected.contains("@@@@ ") && expected.contains("resolved <literal> café")
                        && expected.contains("diff --cc " + OPAQUE) && !expected.contains("opaque merge resolution")
                        && !expected.contains("retained-from-left.txt"), "Native fixture did not exercise every merge-parent and attribute condition");
        var combined = steps.revisionJson(query(merge));
        var actualParents = new ArrayList<String>();
        combined.path("parents").forEach(parent -> actualParents.add(parent.asText()));
        require(combined.path("commitId").asText().equals(merge) && actualParents.equals(parents)
                        && combined.path("content").asText().equals(expected), "Combined output differs from native Git");
        var noChanges = steps.revisionJson(query(empty));
        require(nativeDiff(empty).isEmpty() && noChanges.path("content").isTextual() && noChanges.path("content").asText().isEmpty()
                        && noChanges.path("parents").size() == 3, "An empty native combined diff must preserve the merge identity");
        steps.assertRevisionFailure(query(tooLarge), 413);
        steps.assertRevisionFailure(query(invalidUtf8), 415);
        steps.assertRevisionFailure(query(parents.getFirst()), 404);
        steps.assertRevisionFailure(query(merge) + "&parentId=" + parents.getFirst(), 400);
    }

    private String location() {
        return origin + "/#/repositories/" + repository + "/commits/" + merge + "/parents/" + parents.get(1);
    }

    void checkBrowser() throws Exception {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commits/" + parents.getFirst());
        browser.waitForText("Prepare left merge parent");
        require(Boolean.TRUE.equals(browser.evaluate("!" + LOAD)), "An ordinary commit offers the combined diff");
        browser.navigate(origin + "/#/repositories/" + repository + "/commits/" + empty);
        browser.waitForText("Record an unchanged tree merge");
        browser.keyboardActivate(LOAD, "Open the empty combined diff");
        browser.waitForText("No combined changes for this merge.");
        browser.navigate(origin + "/#/repositories/" + repository + "/commits/" + tooLarge);
        browser.waitForText("Record an oversized combined diff");
        browser.keyboardActivate(LOAD, "Open the oversized combined diff");
        browser.waitForText("The combined diff exceeds the Git inspection limit.");
        browser.navigate(location());
        browser.waitForText(TITLE);
        show();
        checkPreview();
        browser.keyboardActivate(LOAD, "Hide combined merge diff");
        browser.waitForExpression("!" + PREVIEW, "The combined view can be collapsed independently");
        String advanced = commit("commit-tree", commit("rev-parse", merge + "^{tree}"), "-p", merge, "-m", "Advance beyond the inspected merge");
        git("update-ref", "refs/heads/main", advanced, merge);
        git("--git-dir=" + hosted, "fetch", "--no-auto-maintenance", seed.toUri().toString(), "+refs/heads/main:refs/heads/main");
        OpeningReviewJourney.finishHostedFixture(hosted);
        browser.reload();
        browser.waitForText(TITLE);
        show();
        checkPreview();
    }

    private void show() {
        browser.keyboardActivate(LOAD, "Show combined merge diff");
        browser.waitForExpression("!!" + PREVIEW, "Combined merge diff is visible");
    }

    private void checkPreview() throws Exception {
        require(nativeDiff(merge).equals(browser.evaluate(PREVIEW + ".textContent"))
                        && location().equals(browser.evaluate("location.href"))
                        && Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth"
                                + " && document.querySelector('[data-diff-parent][aria-current]')?.dataset.diffParent === '" + parents.get(1) + "'")),
                "The combined view changed the selected parent, changed native bytes or clipped the page");
    }

    void checkDenied() throws Exception {
        var denied = steps.get("/api/repositories/" + repository + query(merge));
        require(denied.statusCode() == 403 && !denied.body().contains(merge) && !denied.body().contains(RESOLUTION),
                "Current READ denial disclosed a combined diff");
        browser.keyboardActivate(LOAD, "Close the previously authorized diff");
        browser.keyboardActivate(LOAD, "Request the diff again after READ was withdrawn");
        browser.waitForText("Current access does not allow reading this combined diff.");
        require(Boolean.TRUE.equals(browser.evaluate("!" + PREVIEW)), "Denied reread retained the previously displayed diff");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!" + PREVIEW + " && !" + LOAD)), "Revoked combined output remained visible");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
