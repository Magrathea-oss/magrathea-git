package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheEditor;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestMergeStore;
import works.magrathea.git.code.review.infrastructure.SqlitePullRequestRepositoryAdapter;

/** Exercises the normal evidence resource and checks that the read leaves hosted Git unchanged. */
record ReviewMergeAssessmentJourney(ReqWeb003CdpBrowser browser, URI origin, Path data, Path git,
        String repository, String review, String actor, String sourceRef, String targetRef, String initialSource, String target) {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    void withoutPermission() throws Exception {
        check(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-review-merge-assessment]')")),
                "The governed review does not show the operator's merge assessment");
        inspect("You do not have merge permission.", false, "NOT_CHECKED", initialSource);
        browser.waitForText("Policy strategies: Merge commit");
        browser.waitForText("Review requirements met");
    }

    void clean() throws Exception {
        grant(true);
        inspect("The target already contains the source.", true, "ALREADY_INCLUDED", initialSource);
        String source = change("contribution.txt", "Independent content\n");
        inspect("Git can combine these commits without conflicts.", true, "CLEAN", source);
        browser.waitForText("Review requirements outstanding");
    }

    void obstacles() throws Exception {
        browser.setViewport(390,844,true);
        String source = change("README.md", "# Conflicting source\n");
        inspect("These commits have merge conflicts.", true, "CONFLICT", source);
        verifyConflicts(nativeConflicts(target, source), false);
        source = change("README.md", "large input\n".repeat(200_000));
        inspect("These changes exceed the merge preview limit.", true, "LIMIT_EXCEEDED", source);
        requireNoConflicts();
    }

    void boundedConflicts() throws Exception {
        var sourceFiles = new LinkedHashMap<String, String>();
        var targetFiles = new LinkedHashMap<String, String>();
        for (int index = 0; index < 33; index++) {
            String path = "conflicts/change %02d.txt".formatted(index);
            sourceFiles.put(path, "Source content " + index + "\n");
            targetFiles.put(path, "Target content " + index + "\n");
        }
        String originalSource = currentOid(sourceRef);
        String expandedTarget = change(targetRef, target, targetFiles);
        try {
            String expandedSource = change(sourceRef, initialSource, sourceFiles);
            inspect("These commits have merge conflicts.", true, "CONFLICT", expandedSource, expandedTarget);
            var paths = nativeConflicts(expandedTarget, expandedSource);
            check(paths.size() == 33, "Native Git did not find all 33 conflicts");
            verifyConflicts(paths.subList(0, 32), true);
            check(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                    "The conflict list overflowed the mobile viewport");
        } finally {
            restoreRef(sourceRef, originalSource);
            restoreRef(targetRef, target);
        }
    }

    private List<String> nativeConflicts(String expectedTarget, String expectedSource) throws Exception {
        var scratch = Files.createTempDirectory(data.getParent(), "native-merge-oracle-");
        runGit(0, "clone", "--bare", "--no-local", "--", git.toString(), scratch.toString());
        String result = runGit(1, "--git-dir", scratch.toString(), "merge-tree",
                "--write-tree", "--name-only", "--no-messages", "-z", expectedTarget, expectedSource);
        var fields = result.split("\u0000");
        check(fields.length > 1 && fields[0].matches("[a-f0-9]{40}"), "Native Git did not return merge-tree conflict paths");
        return List.of(fields).subList(1, fields.length);
    }

    private String runGit(int expected, String... args) throws Exception {
        var command = new java.util.ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        return run(expected, new ProcessBuilder(command));
    }

    private String run(int expected, ProcessBuilder command) throws Exception {
        var log = Files.createTempFile(data.getParent(), "native-merge-", ".log");
        var job = command.redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            check(job.waitFor(20, TimeUnit.SECONDS), "Native Git did not terminate");
            check(job.exitValue() == expected, "Native Git exited with " + job.exitValue() + ": " + Files.readString(log));
            return Files.readString(log, StandardCharsets.UTF_8);
        } finally {
            if (job.isAlive()) job.destroyForcibly().waitFor();
        }
    }

    void resolveInWorktree() throws Exception {
        String source = change("README.md", "# Source awaiting a conflict resolution\n");
        inspect("These commits have merge conflicts.", true, "CONFLICT", source);
        check(Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-merge-resolution] > summary')")),
                "The conflict assessment does not offer a native worktree resolution");
        browser.keyboardActivate("document.querySelector('[data-merge-resolution] > summary')", "Resolve locally");
        browser.waitForExpression("document.querySelector('[name=merge-worktree-path]')?.value === '../resolve-"
                + source.substring(0, 12) + "'", "Resolution worktree is named for the observed source");
        String before = (String) browser.evaluate("document.querySelector('[data-merge-worktree-command]').textContent");
        check(before.contains(source) && before.contains(target), "The default worktree command omitted a full commit ID");
        String destination = "../resolve 'fixture' $PATH";
        browser.evaluate("""
                (() => {
                  const path = document.querySelector('[name=merge-worktree-path]');
                  path.value = "../resolve 'fixture' $PATH";
                  path.dispatchEvent(new Event('input', { bubbles: true }));
                })()
                """);
        browser.allowClipboard(origin.toString());
        browser.keyboardActivate("document.querySelector('[data-copy=merge-worktree-command]')", "Copy the resolution commands");
        browser.waitForExpression("document.querySelector('[data-copy=merge-worktree-command] + .copy-status')?.textContent === 'Copied'",
                "Worktree command copied");
        check(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The resolution commands overflowed the mobile viewport");
        String script = (String) browser.evaluate("navigator.clipboard.readText()");
        String quoted = "'../resolve '\\''fixture'\\'' $PATH'";
        check(script.equals("git worktree add --detach -- " + quoted + " '" + source + "' &&\n"
                + "git -C " + quoted + " merge --no-commit --no-ff -s resolve -- '" + target + "'"),
                "The copied resolution commands lost the exact revisions, path or Git strategy");

        var root = Files.createTempDirectory(data.getParent(), "native-conflict-resolution-");
        var clone = root.resolve("working clone");
        var worktree = clone.resolve(destination).normalize();
        runGit(0, "clone", "--no-local", "--", git.toString(), clone.toString());
        runGit(0, "-C", clone.toString(), "switch", "--detach", target);
        runGit(0, "-C", clone.toString(), "config", "user.name", "Conflict resolver");
        runGit(0, "-C", clone.toString(), "config", "user.email", "resolver@example.test");
        Files.writeString(clone.resolve("README.md"), "Uncommitted work in the primary clone\n");
        String localStatus = runGit(0, "-C", clone.toString(), "status", "--porcelain");
        check(!localStatus.isBlank(), "The primary clone should contain local edits");
        String competingSource = change("other-contribution.txt", "An independent writer moved the source\n");
        run(1, new ProcessBuilder("bash", "-c", script).directory(clone.toFile()));
        check(runGit(0, "-C", worktree.toString(), "rev-parse", "HEAD", "MERGE_HEAD").lines().toList().equals(List.of(source, target)),
                "The isolated merge did not start from the assessed pair in source-to-target order");
        var conflicts = runGit(0, "-C", worktree.toString(), "diff", "--name-only", "--diff-filter=U").lines().toList();
        check(conflicts.equals(List.of("README.md")), "Local Git did not reproduce the assessed conflict");
        check(runGit(0, "-C", clone.toString(), "rev-parse", "HEAD").strip().equals(target)
                        && runGit(0, "-C", clone.toString(), "status", "--porcelain").equals(localStatus)
                        && Files.readString(clone.resolve("README.md")).equals("Uncommitted work in the primary clone\n"),
                "The worktree operation changed the primary checkout");
        check(currentOid(targetRef).equals(target) && currentOid(sourceRef).equals(competingSource),
                "Preparing local resolution changed the hosted review refs");

        Files.writeString(worktree.resolve("README.md"), "# Conflict resolved in the linked worktree\n");
        runGit(0, "-C", worktree.toString(), "add", "--", "README.md");
        runGit(0, "-C", worktree.toString(), "commit", "-m", "Resolve review conflict");
        var resolved = runGit(0, "-C", worktree.toString(), "rev-parse", "HEAD", "HEAD^1", "HEAD^2").lines().toList();
        check(resolved.subList(1, 3).equals(List.of(source, target)), "The local resolution did not integrate both assessed commits");
        runGit(1, "-C", worktree.toString(), "push", "origin", "HEAD:" + sourceRef);
        check(currentOid(sourceRef).equals(competingSource) && currentOid(targetRef).equals(target),
                "The competing source or target moved after a rejected native push");
        restoreRef(sourceRef, source);
        runGit(0, "-C", worktree.toString(), "push", "origin", "HEAD:" + sourceRef);
        OpeningReviewJourney.finishHostedFixture(git);
        inspect("Git can combine these commits without conflicts.", true, "CLEAN", resolved.getFirst());
        requireNoConflicts();
        browser.waitForText("Review requirements outstanding");
    }

    private void verifyConflicts(List<String> expected, boolean truncated) throws Exception {
        var facts = JSON.readTree(get().body()).path("mergeAssessment");
        var paths = facts.path("conflictPaths").valueStream().map(row -> row.asText()).toList();
        check(!expected.isEmpty() && paths.equals(expected) && facts.path("conflictsTruncated").isBoolean()
                && truncated == facts.path("conflictsTruncated").asBoolean(), "The assessment did not retain native conflict paths: " + facts);
        var listed = browser.evaluate("[...document.querySelectorAll('[data-merge-conflicts] li code')].map(row => row.textContent)");
        check(expected.equals(listed), "The browser did not render the exact conflict paths: " + listed);
        check(truncated == Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-merge-conflicts-limited]')")),
                "The browser did not report the conflict path limit");
    }

    private void requireNoConflicts() throws Exception {
        var facts = JSON.readTree(get().body()).path("mergeAssessment");
        check(!facts.has("conflictPaths") && !facts.has("conflictsTruncated")
                        && Boolean.TRUE.equals(browser.evaluate("!document.querySelector('[data-merge-conflicts], [data-merge-resolution]')")),
                "The assessment retained conflict paths without a conflict result");
    }

    void missingBranch() throws Exception {
        try (var hosted = new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build()) {
            var id = hosted.resolve(sourceRef);
            var remove = hosted.updateRef(sourceRef);
            remove.setExpectedOldObjectId(id);
            remove.setForceUpdate(true);
            check(remove.delete()==RefUpdate.Result.FORCED, "Fixture could not delete the source");
            OpeningReviewJourney.finishHostedFixture(git);
            browser.reload();
            browser.waitForText("Current branch commits are unavailable.");
            var page = JSON.readTree(get().body());
            check(!page.hasNonNull("current") && "UNAVAILABLE".equals(page.path("mergeAssessment").path("git").asText())
                    && page.path("mergeAssessment").path("actorMayMerge").asBoolean(),
                    "A missing Git ref discarded the independently known merge permission or strategy");
            browser.waitForText("Policy strategies: Merge commit");
            browser.waitForText("Git merge preview unavailable.");
            check(!Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-review-merge-assessment] a')")), "Missing source retained an assessed pair");
            var restore = hosted.updateRef(sourceRef);
            restore.setExpectedOldObjectId(ObjectId.zeroId());
            restore.setNewObjectId(id);
            check(restore.update()==RefUpdate.Result.NEW, "Fixture could not restore the source");
        }
        OpeningReviewJourney.finishHostedFixture(git);
    }

    void strategyChange() throws Exception {
        bindStrategy("1.1.0", "squash");
        browser.reload();
        browser.waitForText("Policy strategies: Squash");
        browser.waitForText("Git preview is unavailable for the permitted strategies.");
        var page = JSON.readTree(get().body());
        var assessment = page.path("mergeAssessment");
        check("1.1.0".equals(page.path("requirements").path("policy").path("version").asText())
                && assessment.path("actorMayMerge").asBoolean() && "SQUASH".equals(assessment.path("strategies").get(0).asText())
                && "NOT_CHECKED".equals(assessment.path("git").asText()), "A squash rule used the merge commit preview");
        bindStrategy("1.2.0", "merge_commit");
    }

    private void bindStrategy(String version, String strategy) throws Exception {
        var path = data.resolve("governance.git");
        try (var authority = new LocalBareGovernanceGitStore(path);
                var resource = getClass().getResourceAsStream("/works/magrathea/git/governance/profiles/protected-main-via-pr-1.1.0.yaml")) {
            var previous = authority.verify(repository).block().binding();
            var yaml = new String(resource.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("version: 1.1.0", "version: " + version).replace("- merge_commit", "- " + strategy);
            var next = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), authority)
                    .publish(new PublishProfileVersionCommand("installer", previous.family(), version, yaml)).block();
            authority.appendCompatibleUpgrade(repository, previous.revision(), previous.semanticHash(),
                    new RepositoryProfileBinding(repository, previous.revision()+1, previous.family(), version, next.semanticHash())).block();
        }
        OpeningReviewJourney.finishHostedFixture(path);
    }

    void revoke() throws Exception {
        String source = change("contribution.txt", "Second independent change\n");
        inspect("Git can combine these commits without conflicts.", true, "CLEAN", source);
        source = change("README.md", "Conflict before withdrawing merge permission\n");
        inspect("These commits have merge conflicts.", true, "CONFLICT", source);
        verifyConflicts(List.of("README.md"), false);
        grant(false);
        inspect("You do not have merge permission.", false, "NOT_CHECKED", source);
        requireNoConflicts();
        check(!Boolean.TRUE.equals(browser.evaluate("document.body.innerText.includes('Git can combine these commits')")), "Revoked merge result remained visible");
        try (var reviews = new SqlitePullRequestRepositoryAdapter(jdbc(), 1, 8)) {
            reviews.setViewPermission(repository, review, actor, false).block();
        }
        browser.reload();
        browser.waitForText("Pull request unavailable");
        check(get().statusCode()==403 && !Boolean.TRUE.equals(browser.evaluate("!!document.querySelector('[data-review-merge-assessment]')")),
                "Revoked individual review exposed a merge assessment");
    }

    private void inspect(String message, boolean allowed, String outcome, String source) throws Exception {
        inspect(message, allowed, outcome, source, target);
    }

    private void inspect(String message, boolean allowed, String outcome, String source, String observedTarget) throws Exception {
        var objects = inventory();
        browser.reload();
        browser.waitForText(message);
        var response = get();
        check(response.statusCode()==200, "Evidence HTTP status " + response.statusCode());
        var page = JSON.readTree(response.body());
        var facts = page.path("mergeAssessment");
        check(facts.path("actorMayMerge").isBoolean() && allowed == facts.path("actorMayMerge").asBoolean()
                && outcome.equals(facts.path("git").asText()) && facts.path("strategies").size()==1
                && "MERGE_COMMIT".equals(facts.path("strategies").get(0).asText()), "Incorrect merge facts " + facts);
        check(source.equals(page.path("current").path("source").asText()) && observedTarget.equals(page.path("current").path("target").asText()),
                "Assessment describes a different pair");
        var comparison = browser.evaluate("document.querySelector('[data-review-merge-assessment] a')?.getAttribute('href') ?? ''");
        String expected = allowed ? "#/repositories/" + repository + "/compare/" + observedTarget + "/" + source + "/merge-base" : "";
        check(expected.equals(comparison), "Incorrect link for assessed commits: " + comparison);
        try (var hosted = new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build()) {
            check(source.equals(hosted.resolve(sourceRef).name()) && observedTarget.equals(hosted.resolve(targetRef).name()),
                    "Preview moved a review branch");
        }
        check(objects.equals(inventory()), "Preview wrote hosted Git objects");
        check("OPEN".equals(JSON.readTree(HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                origin.resolve("/api/repositories/"+repository+"/pull-requests/"+review)).GET().build(),
                HttpResponse.BodyHandlers.ofString()).body()).path("status").asText()), "Preview changed the review lifecycle");
    }

    private List<Path> inventory() throws Exception {
        try (var paths = Files.walk(git.resolve("objects"))) {
            return paths.filter(Files::isRegularFile).sorted().toList();
        }
    }

    private HttpResponse<String> get() throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                origin.resolve("/api/repositories/"+repository+"/pull-requests/"+review+"/evidence")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private String jdbc() { return "jdbc:sqlite:"+data.resolve("pull-requests.sqlite"); }
    private void grant(boolean allowed) {
        try (var grants = new SqlitePullRequestMergeStore(jdbc(),1,8)) {
            grants.setMergePermission(repository,actor,allowed).block();
        }
    }

    String change(String name, String content) throws Exception {
        return change(sourceRef, initialSource, Map.of(name, content));
    }

    private String change(String branch, String base, Map<String, String> files) throws Exception {
        try (var hosted = new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build();
                var reader = hosted.newObjectReader(); var walk = new RevWalk(reader); var writer = hosted.newObjectInserter()) {
            var parent = walk.parseCommit(ObjectId.fromString(base));
            var tree = DirCache.read(reader, parent.getTree());
            var editor = tree.editor();
            for (var file : files.entrySet()) {
                var blob = writer.insert(Constants.OBJ_BLOB, file.getValue().getBytes(StandardCharsets.UTF_8));
                editor.add(new DirCacheEditor.PathEdit(file.getKey()) {
                    @Override public void apply(DirCacheEntry entry) {
                        entry.setFileMode(FileMode.REGULAR_FILE);
                        entry.setObjectId(blob);
                    }
                });
            }
            editor.finish();
            var commit = new CommitBuilder();
            commit.setTreeId(tree.writeTree(writer));
            commit.setParentId(parent);
            var author = new PersonIdent("Developer", "dev@example.test");
            commit.setAuthor(author);
            commit.setCommitter(author);
            commit.setMessage("Test merge feasibility");
            var id = writer.insert(commit);
            writer.flush();
            var ref = hosted.updateRef(branch);
            ref.setExpectedOldObjectId(hosted.resolve(branch));
            ref.setNewObjectId(id);
            var result = ref.forceUpdate();
            check(result == RefUpdate.Result.FORCED || result == RefUpdate.Result.FAST_FORWARD, "Fixture ref update " + result);
            OpeningReviewJourney.finishHostedFixture(git);
            return id.name();
        }
    }

    private String currentOid(String name) throws Exception {
        try (var hosted = new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build()) {
            return hosted.resolve(name).name();
        }
    }

    private void restoreRef(String name, String id) throws Exception {
        try (var hosted = new FileRepositoryBuilder().setGitDir(git.toFile()).setBare().build()) {
            var ref = hosted.updateRef(name);
            ref.setNewObjectId(ObjectId.fromString(id));
            var updated = ref.forceUpdate();
            check(List.of(RefUpdate.Result.FORCED, RefUpdate.Result.FAST_FORWARD, RefUpdate.Result.NO_CHANGE).contains(updated),
                    "Fixture could not restore the ref: " + updated);
        }
        OpeningReviewJourney.finishHostedFixture(git);
    }

    private static void check(boolean success, String reason) { if (!success) throw new AssertionError(reason); }
}
