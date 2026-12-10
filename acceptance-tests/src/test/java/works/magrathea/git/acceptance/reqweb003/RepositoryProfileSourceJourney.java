package works.magrathea.git.acceptance.reqweb003;

import java.nio.file.Files;
import java.nio.file.Path;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.RefSpec;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryProfileSourceJourney {
    private static final String PROJECT_FILE = "Project.md";
    private static final String PROJECT_INTRO = "Notes for developers working locally.";
    private static final String README_INTRO = "Instructions for people using the current release.";
    private static final String PROJECT = "# Developer notes\n\n" + PROJECT_INTRO + "\n\nFull build instructions.\n";
    private static final String ABOUT = "document.querySelector('.repository-about')";
    private static final String SOURCE = ABOUT + "?.querySelector('.about-facts a')";
    private static final String REFERENCE = "[data-about-error-reference]";
    private static final String RETRY = "[data-about-retry]";
    private static final String EXCERPT = ".repository-about .about-copy, .repository-about .about-facts a, [data-project-description]";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ReqWeb003CdpBrowser browser;
    private final String repositoryId;
    private final Path hosted;
    private String projectCommit;
    private String readmeCommit;
    private String savedSource;

    RepositoryProfileSourceJourney(ReqWeb003CdpBrowser browser, String repositoryId, Path hosted) {
        this.browser = browser;
        this.repositoryId = repositoryId;
        this.hosted = hosted;
    }

    void seed(Path seed) throws Exception {
        try (var git = Git.init().setDirectory(seed.toFile()).setInitialBranch("main").call()) {
            Files.writeString(seed.resolve(PROJECT_FILE), PROJECT);
            git.add().addFilepattern(".").call();
            projectCommit = git.commit().setAuthor("Developer", "dev@example.test").setMessage("Document development").call().name();
            git.branchCreate().setName("documentation").call();
            Files.writeString(seed.resolve(PROJECT_FILE), "Revised development instructions.\n");
            Files.writeString(seed.resolve("README.md"), "# Release\n\n" + README_INTRO + "\n\nInstallation details.\n");
            git.add().addFilepattern(".").call();
            readmeCommit = git.commit().setAuthor("Developer", "dev@example.test").setMessage("Document release").call().name();
        }
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build();
                var git = new Git(repository)) {
            git.fetch().setRemote(seed.toUri().toString()).setRefSpecs(new RefSpec("+refs/heads/*:refs/heads/*")).call();
        }
        browser.reload();
    }

    void checkReadme() {
        checkExcerpt("README.md", readmeCommit, README_INTRO);
    }

    private String checkExcerpt(String path, String commit, String intro) {
        browser.waitForExpression(ABOUT + "?.querySelector('.about-copy')?.textContent === " + JSON.writeValueAsString(intro),
                "the first prose paragraph of " + path);
        String expected = "#/repositories/" + repositoryId + "/blob/" + commit + "/" + path;
        var facts = browser.evaluateMap("({href:" + SOURCE + "?.getAttribute('href'), label:" + SOURCE
                + "?.textContent, text:" + ABOUT + "?.textContent})");
        if (!expected.equals(facts.get("href")) || !String.valueOf(facts.get("label")).contains(path)
                || !String.valueOf(facts.get("label")).contains(commit.substring(0, 12))
                || !String.valueOf(facts.get("text")).contains("Excerpt from")) {
            throw new AssertionError("About must identify the excerpt and its exact source link: " + facts);
        }
        return expected;
    }

    void selectProjectDocument() {
        selectRevision("refs/heads/documentation");
    }

    private void selectRevision(String ref) {
        browser.evaluate("""
                (() => {
                  const selector = document.querySelector('select[aria-label="Select revision"]');
                  selector.value = %s;
                  selector.dispatchEvent(new Event('change', {bubbles:true}));
                })()
                """.formatted(JSON.writeValueAsString(ref)));
    }

    void checkProject() {
        savedSource = checkExcerpt(PROJECT_FILE, projectCommit, PROJECT_INTRO);
    }

    void advanceBranchAndOpenLink() throws Exception {
        advanceBranch();
        browser.setViewport(390, 844, true);
        browser.physicalClick(SOURCE, "Open the exact source of the project excerpt");
    }

    private void advanceBranch() throws Exception {
        try (var repository = new FileRepositoryBuilder().setGitDir(hosted.toFile()).setBare().build()) {
            var update = repository.updateRef("refs/heads/documentation");
            update.setExpectedOldObjectId(ObjectId.fromString(projectCommit));
            update.setNewObjectId(ObjectId.fromString(readmeCommit));
            if (update.update() != RefUpdate.Result.FAST_FORWARD) throw new AssertionError("Fixture branch did not advance");
        }
    }

    void failProjectRead(Path catalog) throws Exception {
        browser.setViewport(390, 844, true);
        recovery().failInternalRead(revisionLocation(projectCommit), this::selectProjectDocument,
                request(projectCommit, PROJECT_FILE), catalog, REFERENCE, null);
    }

    void checkAboutReference() {
        checkFileListing();
        browser.allowClipboard((String) browser.evaluate("location.origin"));
        Object reference = browser.evaluate("document.querySelector('" + REFERENCE + " code').textContent");
        browser.keyboardActivate("document.querySelector('" + REFERENCE + " button')", "Copy the About error reference");
        browser.waitForExpression("document.querySelector('" + REFERENCE + " .copy-status')?.textContent==='Copied'",
                "About confirms copying the error reference");
        if (!reference.equals(browser.evaluate("navigator.clipboard.readText()"))) {
            throw new AssertionError("The copied About reference must match the logged error reference");
        }
    }

    void recoverAfterBranchMoves() throws Exception {
        advanceBranch();
        recoverExcerpt(projectCommit, PROJECT_FILE, PROJECT_INTRO);
    }

    void recoverStorageFailure() throws Exception {
        String readme = "README.md";
        recovery().failSelectedStorageRead(revisionLocation(readmeCommit), () -> selectRevision("refs/heads/main"), request(readmeCommit, readme));
        recovery().requireClearedReference(REFERENCE);
        checkFileListing();
        recoverExcerpt(readmeCommit, readme, README_INTRO);
    }

    void denyRetry(Path catalog, OpenDevelopmentAccessSteps steps) throws Exception {
        String destination = revisionLocation(projectCommit);
        recovery().failInternalRead(destination, () -> browser.evaluate("location.href=" + JSON.writeValueAsString(destination)),
                request(projectCommit, PROJECT_FILE), catalog, REFERENCE, null);
        steps.removeCurrentRepositoryReadGrant();
        recovery().denied("You do not have read access to this project document.");
        recovery().requireClearedReference(REFERENCE);
    }

    private void recoverExcerpt(String commit, String path, String intro) {
        var observed = recovery().recover(request(commit, path), "document.querySelector('.repository-about:has(.about-copy)')");
        if (observed.requests().stream().filter(read -> read.pathAndQuery().startsWith("/api/repositories/")).count() != 1) {
            throw new AssertionError("The retry reloaded another repository resource");
        }
        recovery().requireClearedReference(REFERENCE);
        checkFileListing();
        checkExcerpt(path, commit, intro);
    }

    private void checkFileListing() {
        browser.waitForExpression("!!document.querySelector('[data-entry-name=\"Project.md\"]')",
                "The selected Code file list remains visible during About recovery");
    }

    private RepositoryReadRecovery recovery() {
        return new RepositoryReadRecovery(browser, hosted, ".repository-about", "/file", EXCERPT, RETRY);
    }

    private String revisionLocation(String commit) {
        return browser.evaluate("location.origin") + "/#/repositories/" + repositoryId + "/revision/" + commit + "/code";
    }

    private String request(String commit, String path) {
        return "/api/repositories/" + repositoryId + "/file?commitId=" + commit + "&path=" + path;
    }

    void checkRestoredFile() {
        checkFile();
        browser.reload();
        checkFile();
    }

    private void checkFile() {
        browser.waitForExpression("location.hash === " + JSON.writeValueAsString(savedSource)
                + " && document.querySelector('.file-blob')?.textContent === " + JSON.writeValueAsString(PROJECT),
                "the original complete project file at its immutable source URL");
    }

    void checkRevoked() {
        browser.reload();
        browser.waitForText("Repository unavailable");
        if (!Boolean.TRUE.equals(browser.evaluate("!document.querySelector('.file-blob, .repository-about a')"
                + " && !document.body.textContent.includes(" + JSON.writeValueAsString(PROJECT_INTRO) + ")"))) {
            throw new AssertionError("Revocation left the excerpt, source link or file in the page");
        }
    }
}
