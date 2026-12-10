package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;

final class BranchDistanceJourney {
    private static final String DIVERGED = "document.querySelector('[data-branch-row=\"refs/heads/graph/diverged\"]')";
    private static final String OVER_BUDGET = "document.querySelector('[data-branch-row=\"refs/heads/graph/00-long\"]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final Path seed;
    private final URI origin;
    private final String repositoryId;
    private final String base;
    private String divergedCommit;

    BranchDistanceJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, Path seed,
            URI origin, String repositoryId, String base) {
        this.steps = steps;
        this.browser = browser;
        this.seed = seed;
        this.origin = origin;
        this.repositoryId = repositoryId;
        this.base = base;
    }

    void publish(Path hosted) throws Exception {
        try (var source = Git.open(seed.toFile());
                var reader = new RevWalk(source.getRepository());
                var inserter = source.getRepository().newObjectInserter()) {
            var selected = reader.parseCommit(ObjectId.fromString(base));
            var commit = new CommitBuilder();
            var author = new PersonIdent("Operator", "operator@example.test");
            commit.setAuthor(author);
            commit.setCommitter(author);
            commit.setTreeId(selected.getTree());
            commit.setMessage("Unrelated history");
            var unrelated = inserter.insert(commit);
            commit.setMessage("Diverged from the captured default");
            commit.setParentId(selected.getParent(0));
            var diverged = inserter.insert(commit);
            divergedCommit = diverged.name();
            ObjectId longTip = selected;
            for (int index = 0; index < 300; index++) {
                commit.setMessage("Long history " + index);
                commit.setParentId(longTip);
                longTip = inserter.insert(commit);
            }
            inserter.flush();
            publish(source.getRepository(), "graph/behind", selected.getParent(0));
            publish(source.getRepository(), "graph/diverged", diverged);
            publish(source.getRepository(), "graph/unrelated", unrelated);
            publish(source.getRepository(), "graph/00-long", longTip);
        }
        try (var target = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var git = new Git(target)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/*:refs/heads/*")).call();
        }
    }

    private static void publish(Repository repository, String branch, ObjectId id) throws Exception {
        var ref = repository.updateRef("refs/heads/" + branch);
        ref.setNewObjectId(id);
        require(ref.update() == RefUpdate.Result.NEW, "Could not publish branch graph fixture " + branch);
    }

    void checkDistances() throws Exception {
        var page = steps.revisionJson("/branches?branchLimit=64");
        require(page.path("defaultBranch").path("fullCommitOid").asText().equals(base), "The fixture default changed");
        var byName = new LinkedHashMap<String, JsonNode>();
        page.path("branches").path("items").forEach(row -> byName.put(row.path("shortName").asText(), row));
        for (String name : List.of("graph/behind", "graph/diverged", "graph/unrelated", "main", "topic/reader's-choice")) {
            var branch = byName.get(name);
            String head = branch.path("fullCommitOid").asText();
            String[] nativeCounts = steps.runAt(List.of("git", "rev-list", "--left-right", "--count",
                    base + "..." + head), Map.of(), seed).strip().split("\\s+");
            var distance = branch.path("divergence");
            require(distance.path("status").asText().equals(name.equals("graph/unrelated") ? "unrelated" : "exact")
                    && distance.path("behind").asInt(-1) == Integer.parseInt(nativeCounts[0])
                    && distance.path("ahead").asInt(-1) == Integer.parseInt(nativeCounts[1]),
                    "Branch distance differs from native Git: " + name + " " + distance);
        }
        var limited = byName.get("graph/00-long").path("divergence");
        require(limited.path("status").asText().equals("limit-exceeded") && !limited.has("ahead") && !limited.has("behind"),
                "A graph limit returned partial or fabricated counts");
        require(!steps.revisionJson("/refs?branchLimit=64&tagLimit=64").toString().contains("divergence"),
                "The combined revision selector unexpectedly widened its branch projection");
    }

    void browse() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repositoryId + "/branches");
        browser.waitForExpression("!!" + DIVERGED + " && !!" + OVER_BUDGET, "branch graph rows");
        require(Boolean.TRUE.equals(browser.evaluate(DIVERGED + ".querySelector('[data-branch-distance]')?.textContent==='1 ahead · 1 behind'"
                + " && " + OVER_BUDGET + ".querySelector('[data-branch-distance]')?.textContent==='History limit reached'"
                + " && document.documentElement.scrollWidth<=document.documentElement.clientWidth")),
                "Mobile Branches omitted distances, limit status, or horizontal fit");
        require(("#/repositories/" + repositoryId + "/compare/" + base + "/" + divergedCommit + "/direct")
                .equals(browser.evaluate(DIVERGED + ".querySelector('[data-branch-compare]').hash")),
                "Compare did not use the same captured commits as the row");
        browser.physicalClick(DIVERGED + ".querySelector('[data-branch-compare]')", "Compare divergent branch");
        browser.waitForText("Head is 1 ahead and 1 behind base.");
        browser.back();
        browser.waitForExpression("!!document.querySelector('[data-branch-distance]')", "branch distances after Back");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
