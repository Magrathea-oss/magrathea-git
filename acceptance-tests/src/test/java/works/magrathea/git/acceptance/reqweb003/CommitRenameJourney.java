package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class CommitRenameJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String OLD_EXACT = "archived.txt";
    private static final String NEW_EXACT = "renamed manual.txt";
    private static final String OLD_EDITED = "notes.txt";
    private static final String NEW_EDITED = "guide revised.txt";
    private static final String PATCH = "urn:magrathea-git:rel:commit-patch";

    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path directory;
    private final Path hosted;
    private final Path seed;
    private final String repository;
    private final Map<String, String> git;
    private String parent;
    private String head;
    private String limited;
    private String download;

    CommitRenameJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path directory,
            Path hosted, String repository, Map<String, String> git) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.directory = directory;
        this.hosted = hosted;
        this.seed = directory.resolve("rename-seed");
        this.repository = repository;
        this.git = git;
    }

    void prepare() throws Exception {
        Files.createDirectory(seed);
        command(seed, "init", "--initial-branch=main");
        Files.writeString(seed.resolve(OLD_EXACT), "Exact preserved text\n");
        String paragraphs = IntStream.rangeClosed(1, 40)
                .mapToObj(line -> "Paragraph " + line + " has distinct wording for the similarity fixture.\n")
                .collect(java.util.stream.Collectors.joining());
        Files.writeString(seed.resolve(OLD_EDITED), paragraphs);
        Files.writeString(seed.resolve("retained.txt"), "Copied text\n");
        parent = commit("Original paths");

        command(seed, "mv", OLD_EXACT, NEW_EXACT);
        command(seed, "mv", OLD_EDITED, NEW_EDITED);
        Files.writeString(seed.resolve(NEW_EDITED), paragraphs.replace("Paragraph 20 has", "Paragraph 20 changes"));
        Files.copy(seed.resolve("retained.txt"), seed.resolve("copy.txt"));
        head = commit("Move and edit paths");

        command(seed, "mv", "copy.txt", "00-new-copy.txt");
        for (int i = 0; i < 33; i++) Files.writeString(seed.resolve("zz-extra-" + i + ".txt"), "Extra path " + i);
        Path beyondTraversal = seed.resolve("zz-limited");
        for (int i = 0; i < 34; i++) beyondTraversal = beyondTraversal.resolve("nested");
        Files.createDirectories(beyondTraversal);
        Files.writeString(beyondTraversal.resolve("unobserved.txt"), "Past the admitted tree depth\n");
        limited = commit("Exceed the changed path traversal depth");
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var adapter = new Git(repository)) {
            adapter.fetch().setRemote(seed.toUri().toString())
                    .setRefSpecs(new RefSpec("+refs/heads/main:refs/heads/main")).call();
        }
    }

    void checkGit() throws Exception {
        List<String> nativeChanges = command(seed, "diff", "--name-status", "--find-renames=60%", parent, head).lines().toList();
        require(nativeChanges.size() == 3 && nativeChanges.contains("A\tcopy.txt")
                && nativeChanges.contains("R100\t" + OLD_EXACT + "\t" + NEW_EXACT)
                && nativeChanges.stream().anyMatch(row -> row.startsWith("R") && row.endsWith("\t" + OLD_EDITED + "\t" + NEW_EDITED)),
                "Native Git did not observe the intended renames and addition");
        var detail = inspection(head, parent);
        var exact = row(detail, NEW_EXACT);
        require(exact.path("change").asText().equals("RENAME") && exact.path("oldPath").asText().equals(OLD_EXACT)
                && exact.path("similarity").asInt(-1) == 100 && exact.path("status").asText().equals("RENAME_ONLY")
                && exact.path("lineStats").path("additions").asInt(-1) == 0
                && exact.path("lineStats").path("deletions").asInt(-1) == 0, "The exact rename did not preserve its paths and zero counts");
        var edited = row(detail, NEW_EDITED);
        require(edited.path("change").asText().equals("RENAME") && edited.path("oldPath").asText().equals(OLD_EDITED)
                && edited.path("similarity").asInt(-1) >= 60 && edited.path("similarity").asInt() < 100
                && edited.path("lineStats").path("additions").asInt(-1) == 1 && edited.path("lineStats").path("deletions").asInt(-1) == 1
                && edited.path("patch").asText().contains("+Paragraph 20 changes"), "The edited rename did not show only the content edits");
        require(detail.path("changes").size() == 3 && row(detail, "copy.txt").path("change").asText().equals("ADD")
                && detail.path("lineSummary").path("complete").asBoolean()
                && detail.path("lineSummary").path("additions").asInt(-1) == 2
                && detail.path("lineSummary").path("deletions").asInt(-1) == 1, "Rename accounting changed the copy or total counts");

        download = detail.path("_links").path(PATCH).path("href").asText();
        var response = steps.get(download);
        require(response.statusCode() == 200 && response.body().contains("rename from " + OLD_EXACT)
                && response.body().contains("rename from " + OLD_EDITED), "The attachment omitted Git rename headers");
        Path patch = Files.writeString(directory.resolve("renames.diff"), response.body());
        Path staged = directory.resolve("apply-renames");
        command(seed, "worktree", "add", "--detach", staged.toString(), parent);
        command(staged, "apply", "--index", patch.toString());
        require(command(staged, "write-tree").strip().equals(command(seed, "rev-parse", head + "^{tree}").strip()),
                "Applying the rename patch did not recreate the selected tree");
    }

    void checkBrowser() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/commits/" + head + "/parents/" + parent);
        browser.waitForExpression("""
                (() => {
                  const headings = [...document.querySelectorAll('.commit-inspection h4')].map(row => row.textContent);
                  return headings.some(text => text.includes('archived.txt → renamed manual.txt'))
                    && headings.some(text => text.includes('notes.txt → guide revised.txt'))
                    && document.body.innerText.includes('Renamed without content changes')
                    && document.body.innerText.includes('+Paragraph 20 changes')
                    && document.querySelector('[data-download-commit-patch]')
                    && document.documentElement.scrollWidth<=document.documentElement.clientWidth;
                })()
                """, "Rename paths and edited content in the selected comparison");
    }

    void checkIncomplete() throws Exception {
        var detail = inspection(limited, head);
        require(detail.path("truncated").asBoolean() && detail.path("fileTraversalLimited").asBoolean()
                && !detail.has("changedFilesTotal") && detail.path("nextFilePage").asInt() == 2
                && detail.path("changes").size() == 32
                && row(detail, "00-new-copy.txt").path("change").asText().equals("ADD")
                && row(detail, "copy.txt").path("change").asText().equals("DELETE")
                && detail.path("_links").path(PATCH).isMissingNode(), "An incomplete tree window asserted a rename");
        var second = JSON.readTree(steps.get(detailPath(limited, head) + "&filePage=2").body());
        require(second.path("filePage").asInt() == 2 && second.path("fileTraversalLimited").asBoolean()
                && second.path("previousFilePage").asInt() == 1 && second.path("changes").size() == 3
                && !second.has("changedFilesTotal") && !second.has("nextFilePage"),
                "The observed prefix must remain pageable without claiming a complete traversal");
    }

    void checkRevoked() throws Exception {
        var detail = steps.get(detailPath(head, parent));
        var patch = steps.get(download);
        require(detail.statusCode() == 403 && patch.statusCode() == 403 && !detail.body().contains(NEW_EXACT)
                && !patch.body().contains(OLD_EDITED), "Revoked READ disclosed a rename path");
        browser.reload();
        browser.waitForText("Repository unavailable");
        require(Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.commit-inspection')")), "Browser retained the denied comparison");
    }

    private JsonNode inspection(String oid, String base) throws Exception {
        var response = steps.get(detailPath(oid, base));
        var body = JSON.readTree(response.body());
        require(response.statusCode() == 200 && body.path("objectId").asText().equals(oid)
                && body.path("base").asText().equals(base), "The exact comparison was unavailable");
        return body;
    }

    private String detailPath(String oid, String base) {
        return "/api/repositories/" + repository + "/commit?commitId=" + oid + "&parentId=" + base;
    }

    private static JsonNode row(JsonNode detail, String path) {
        for (var row : detail.path("changes")) if (row.path("path").asText().equals(path)) return row;
        throw new AssertionError("Missing observed path " + path);
    }

    private String commit(String message) throws Exception {
        command(seed, "add", ".");
        command(seed, "commit", "-m", message);
        return command(seed, "rev-parse", "HEAD").strip();
    }

    private String command(Path cwd, String... args) throws Exception {
        var command = new ArrayList<String>();
        command.add("git");
        command.addAll(List.of(args));
        return steps.runAt(command, git, cwd);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
