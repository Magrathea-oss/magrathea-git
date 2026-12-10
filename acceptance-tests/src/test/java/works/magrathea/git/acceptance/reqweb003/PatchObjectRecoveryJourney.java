package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class PatchObjectRecoveryJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String NOTE = "comparison-note.txt";
    private static final String SIDE_NOTE = "side-note.txt";
    private static final String PROBLEM = "urn:magrathea-git:problem:snapshot-object-unavailable";
    private static final String RETRY = "[data-patch-read-retry]";
    private static final String RESULT = ".comparison-result, .commit-inspection, .commit-patch";

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final Path hosted;
    private final Map<String, String> environment;
    private final String api;
    private final String route;
    private final String base;
    private String first;
    private String second;
    private String merge;
    private String blob;
    private String attributed;

    PatchObjectRecoveryJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path seed,
            Path hosted, URI origin, String repositoryId, String base) {
        this.steps = steps;
        this.browser = browser;
        this.seed = seed;
        this.hosted = hosted;
        this.environment = steps.gitEnvironment();
        this.api = "/api/repositories/" + repositoryId;
        this.route = origin + "/#/repositories/" + repositoryId;
        this.base = base;
    }

    void seed() throws Exception {
        git("checkout", "-b", "patch-first", base);
        Files.writeString(seed.resolve(NOTE), "Captured comparison line\n");
        Files.writeString(seed.resolve("another-note.txt"), "Another change in the selected diff\n");
        git("add", "--", NOTE, "another-note.txt");
        git("commit", "-m", "Record first-parent notes");
        first = git("rev-parse", "HEAD");
        git("checkout", "-b", "patch-side", base);
        Files.writeString(seed.resolve(SIDE_NOTE), "Independent side line\n");
        git("add", "--", SIDE_NOTE);
        git("commit", "-m", "Record second-parent note");
        second = git("rev-parse", "HEAD");
        git("checkout", "patch-first");
        git("merge", "--no-ff", "patch-side", "-m", "Merge comparison notes");
        merge = git("rev-parse", "HEAD");
        blob = git("rev-parse", merge + ":" + NOTE);
        git("checkout", "-b", "patch-attributed", merge);
        Files.writeString(seed.resolve(".gitattributes"), "*.txt text\n");
        git("add", "--", ".gitattributes");
        git("commit", "-m", "Use committed text attributes");
        attributed = git("rev-parse", "HEAD");
        git("--git-dir=" + hosted, "-c", "fetch.unpackLimit=1000", "fetch", "--no-auto-maintenance",
                seed.toUri().toString(), "+refs/heads/patch-first:refs/heads/main",
                "refs/heads/patch-attributed:refs/heads/patch-attributed");
        OpeningReviewJourney.finishHostedFixture(hosted);
    }

    void recoverComparison() throws Exception {
        String selection = comparison(second);
        var expected = read(selection);
        requireGitDiff(expected);
        browser.setViewport(390, 844, true);
        without(blob, () -> {
            requireNativeDiffFailure(merge);
            requireObjectFailure(selection, blob);
            openFailed(route + "/compare/" + second + "/" + merge + "/direct");
            git("--git-dir=" + hosted, "update-ref", "refs/heads/main", first, merge);
            OpeningReviewJourney.finishHostedFixture(hosted);
        });
        var recovery = new RepositoryReadRecovery(browser, hosted, ".compare-section", "/compare", RESULT, RETRY);
        recovery.recover(api + selection, "document.querySelector('.compare-section .comparison-result')");
        check(expected.equals(read(selection)), "Retry changed the captured comparison after the branch moved");
    }

    void recoverParentDiff() throws Exception {
        String selection = commit("/commit", second);
        String patch = commit("/commit-patch", second);
        var expected = read(selection);
        requireGitDiff(expected);
        var attachment = steps.get(api + patch);
        check(attachment.statusCode() == 200 && attachment.body().contains("+Captured comparison line"), "Expected a complete commit patch");
        Path patchFile = seed.resolveSibling("recovered-parent.patch");
        Files.writeString(patchFile, attachment.body());
        git("checkout", "--detach", second);
        git("apply", "--check", patchFile.toString());
        String scoped = comparison(base) + "&path=" + SIDE_NOTE;
        var expectedScoped = read(scoped);
        var firstParent = read(commit("/commit", first)).path("changes");
        check(expectedScoped.path("changes").size() == 1 && firstParent.size() == 1
                && expectedScoped.path("changes").get(0).path("path").asText().equals(SIDE_NOTE)
                && firstParent.get(0).path("patch").equals(expectedScoped.path("changes").get(0).path("patch")),
                "Expected the unaffected path and first-parent diff to agree");
        without(blob, () -> {
            requireObjectFailure(selection, blob);
            requireObjectFailure(patch, blob);
            check(expectedScoped.equals(read(scoped)) && firstParent.equals(read(commit("/commit", first)).path("changes")),
                    "The missing object affected a healthy scoped diff or another parent");
            openFailed(route + "/commits/" + merge + "/parents/" + second);
        });
        var recovery = new RepositoryReadRecovery(browser, hosted, ".repository-section--commits", "/commit", RESULT, RETRY);
        recovery.recover(api + selection, "document.querySelector('.commit-inspection')");
        check(expected.equals(read(selection)) && attachment.body().equals(steps.get(api + patch).body()),
                "Recovered commit or downloadable patch differs from the captured result");
    }

    void checkGraphAndSelection() throws Exception {
        String selection = comparison(second);
        without(first, () -> requireObjectFailure(selection, first));
        without(second, () -> {
            requireObjectFailure(commit("/commit", second), second);
            requireObjectFailure(commit("/commit-patch", second), second);
        });
        String tree = git("rev-parse", merge + "^{tree}");
        without(tree, () -> {
            requireObjectFailure(selection, tree);
            requireObjectFailure(commit("/commit", second), tree);
        });
        String unknown = "1".repeat(40);
        steps.assertRevisionFailure(comparison(unknown), 404);
        steps.assertRevisionFailure(comparison(blob), 404);
        steps.assertRevisionFailure("/commit?commitId=" + unknown, 404);
        steps.assertRevisionFailure(commit("/commit", base), 404);
        steps.assertRevisionFailure(commit("/commit-patch", base), 404);
        git("--git-dir=" + hosted, "fsck", "--strict", "--no-dangling");
    }

    void checkAttributedComparison() throws Exception {
        String selection = "/compare?base=" + second + "&head=" + attributed + "&method=direct&path=" + NOTE;
        var expected = read(selection);
        check(expected.path("changes").size() == 1 && expected.path("changes").get(0).path("path").asText().equals(NOTE),
                "Expected the exact file with native attribute classification");
        without(blob, () -> {
            requireNativeDiffFailure(attributed);
            requireObjectFailure(selection, blob);
        });
        check(expected.equals(read(selection)), "The restored file changed the captured attributed diff");
    }

    void checkDenied() throws Exception {
        steps.removeCurrentRepositoryReadGrant();
        without(blob, () -> {
            for (String selection : List.of(comparison(second), commit("/commit", second), commit("/commit-patch", second))) {
                var denied = steps.get(api + selection);
                check(denied.statusCode() == 403 && !denied.body().contains(PROBLEM) && !denied.body().contains(blob),
                        "The current access denial exposed a required Git object");
            }
        });
    }

    private void requireGitDiff(JsonNode read) throws Exception {
        String expected = git("diff", "--numstat", second, merge, "--");
        var changes = read.path("changes");
        var paths = new ArrayList<String>();
        changes.forEach(change -> paths.add(change.path("path").asText()));
        check(paths.equals(expected.lines().map(row -> row.split("\t")[2]).toList())
                && changes.get(1).path("patch").asText().contains("+Captured comparison line"), "Diff differs from native Git");
    }

    private void requireNativeDiffFailure(String head) throws Exception {
        try {
            git("--git-dir=" + hosted, "--attr-source=" + head, "diff", second, head, "--", NOTE);
        } catch (AssertionError failed) {
            check(failed.getMessage().contains(blob), "Native Git failed for a different reason");
            return;
        }
        throw new AssertionError("Native Git completed a diff without the required blob");
    }

    private void openFailed(String destination) {
        browser.navigate(destination);
        browser.waitForText("Git could not read an object required for this revision.");
        browser.waitForExpression("!!document.querySelector('" + RETRY + " button') && !document.querySelector('" + RESULT + "')",
                "The unavailable Git object clears partial diffs and offers retry");
    }

    private JsonNode read(String selection) throws Exception {
        var response = steps.get(api + selection);
        check(response.statusCode() == 200, "Expected the selected Git diff, received HTTP " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private void requireObjectFailure(String selection, String missing) throws Exception {
        var response = steps.get(api + selection);
        check(response.statusCode() == 503, "Expected an unavailable Git object from " + selection.split("\\?")[0]
                + " but received HTTP " + response.statusCode());
        var body = JSON.readTree(response.body());
        check(PROBLEM.equals(body.path("type").asText()) && !body.has("changes") && !body.has("patch")
                && !response.body().contains(missing) && !response.body().contains(hosted.toString())
                && response.headers().firstValue("Cache-Control").orElse("").contains("no-store")
                && response.headers().firstValue("Content-Disposition").isEmpty(), "Unsafe or partial unavailable object response");
    }

    private String comparison(String start) {
        return "/compare?base=" + start + "&head=" + merge + "&method=direct";
    }

    private String commit(String endpoint, String parent) {
        return endpoint + "?commitId=" + merge + "&parentId=" + parent;
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, environment, seed).strip();
    }

    private void without(String oid, CheckedAction action) throws Exception {
        Path object = hosted.resolve("objects").resolve(oid.substring(0, 2)).resolve(oid.substring(2));
        Path withheld = seed.resolveSibling("withheld-patch-object");
        Files.move(object, withheld);
        try {
            action.run();
        } finally {
            Files.move(withheld, object);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }
}
