package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

final class RepositoryDefaultBranchJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MAIN = "refs/heads/main";
    private static final String STABLE = "refs/heads/release/stable";
    private static final String CANDIDATE = "refs/heads/release/next";
    private static final String FIRST_DEFAULT = "refs/heads/release/current";
    private static final String FORM = "document.querySelector('[data-default-branch-settings]')";
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final HttpClient client = HttpClient.newHttpClient();
    private final URI origin;
    private final Path hosted;
    private final String repository;
    private final String original;
    private final String selected;
    private final String api;
    private String before;
    private Path pushedWorkingTree;
    private String sshUrl;
    private String pushedTip;

    RepositoryDefaultBranchJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin,
            Path hosted, String repository, String original, String selected) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.hosted = hosted;
        this.repository = repository;
        this.original = original;
        this.selected = selected;
        api = "/api/repositories/" + repository;
    }

    void seed() throws Exception {
        git("update-ref", STABLE, selected);
        git("update-ref", CANDIDATE, original);
        OpeningReviewJourney.finishHostedFixture(hosted);
        before = refs();
    }

    void openAndCancel() throws Exception {
        require(command(api).equals(origin + api + "/settings/default-branch"),
                "Writable branches must disclose the default branch Settings command");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.keyboardActivate("document.querySelector('[data-repository-settings]')", "Open repository Settings");
        browser.waitForExpression("!!" + FORM, "Authorized default branch Settings");
        require(Boolean.TRUE.equals(browser.evaluate("location.hash.endsWith('/settings')")),
                "Settings does not have its own repository location");
        browser.evaluate("document.querySelector('#branch-inventory-term').value='release/stable'");
        browser.keyboardActivate("document.querySelector('.default-branch-settings form[role=search] button')",
                "Search for the branch to select");
        browser.waitForExpression(FORM + "?.elements.defaultBranch.options.length===2"
                + " && " + FORM + ".elements.defaultBranch.options[1].value==='" + STABLE + "'", "Settings keeps the exact search window");
        openReview();
        browser.waitForExpression("document.activeElement.matches('[data-cancel-default-branch]')"
                + " && " + FORM + ".innerText.includes('" + original + "')"
                + " && " + FORM + ".innerText.includes('" + selected + "')", "Review shows both captured Git tips");
        browser.pressKey("Escape", "Escape", 27);
        browser.waitForExpression("!document.querySelector('[data-confirm-default-branch]')", "Cancel closes the review");
        require(git("symbolic-ref", "HEAD").equals(MAIN) && refs().equals(before), "Cancellation changed Git");
    }

    private void openReview() {
        browser.evaluate(FORM + ".elements.defaultBranch.value='" + STABLE + "'; "
                + FORM + ".elements.defaultBranch.dispatchEvent(new Event('change', {bubbles:true}))");
        browser.keyboardActivate(FORM + ".querySelector('[data-review-default-branch]')", "Review the captured default change");
    }

    void confirm() {
        openReview();
        browser.keyboardActivate(FORM + ".querySelector('[data-confirm-default-branch]')", "Confirm the default branch change");
        browser.waitForText("Default branch updated.");
        browser.waitForExpression("document.querySelector('[data-current-default-branch]')?.textContent.includes('release/stable')"
                + " && document.documentElement.scrollWidth <= innerWidth", "Settings displays the new default on mobile");
    }

    void openAndCancelUnborn() throws Exception {
        require(command(api).equals(origin + api + "/settings/default-branch"),
                "A writable unborn default must advertise the same Settings command");
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/branches");
        browser.keyboardActivate("document.querySelector('[data-repository-settings]')", "Open default branch Settings");
        browser.waitForText("Default branch main has no commits.");
        openUnbornReview();
        browser.waitForExpression("document.activeElement.matches('[data-cancel-default-branch]')"
                + " && " + FORM + ".innerText.includes('release/current')", "Review the new name before publication");
        browser.pressKey("Escape", "Escape", 27);
        browser.waitForExpression("!document.querySelector('[data-confirm-default-branch]')", "Cancel the unborn default change");
        require(git("symbolic-ref", "HEAD").equals(MAIN) && refs().isEmpty(), "Cancel changed Git");
    }

    private void openUnbornReview() {
        browser.evaluate(FORM + ".elements.defaultBranch.value='release/current'");
        browser.keyboardActivate(FORM + ".querySelector('[data-review-default-branch]')", "Review the proposed unborn branch name");
    }

    void confirmUnborn() {
        openUnbornReview();
        browser.keyboardActivate(FORM + ".querySelector('[data-confirm-default-branch]')", "Set the new unborn branch name");
        browser.waitForText("Default branch updated.");
        browser.waitForText("Default branch release/current has no commits.");
    }

    void verifyUnbornRestart() throws Exception {
        require(git("symbolic-ref", "HEAD").equals(FIRST_DEFAULT) && refs().isEmpty(), "The new default must remain unborn");
        Path clone = Files.createTempDirectory(hosted.getParent().getParent().getParent(), "unborn-default-clone-");
        steps.runAt(List.of("git", "-c", "init.defaultBranch=fallback", "-c", "protocol.version=2", "clone", "--no-local",
                hosted.toString(), clone.toString()), steps.gitEnvironment(), clone);
        require(steps.runAt(List.of("git", "symbolic-ref", "HEAD"), steps.gitEnvironment(), clone).strip().equals(FIRST_DEFAULT)
                && steps.runAt(List.of("git", "for-each-ref"), steps.gitEnvironment(), clone).isBlank(),
                "The native empty clone must follow Git's unborn HEAD instead of its configured fallback");
        var listing = json(api + "/branches?branchLimit=64").path("defaultBranch");
        require(listing.path("fullRefName").asText().equals(FIRST_DEFAULT) && !listing.has("fullCommitOid"),
                "The branch inventory invented an object for the new name");
        browser.navigate(origin + "/#/repositories/" + repository + "/code");
        browser.waitForText("Push your first commit to release/current");
    }

    void rejectUnbornRaces() throws Exception {
        require(change(api, MAIN, null, STABLE, null, origin.toString()) == 409
                && change(api, FIRST_DEFAULT, null, FIRST_DEFAULT, null, origin.toString()) == 400
                && change(api, FIRST_DEFAULT, null, "refs/heads/invalid name", null, origin.toString()) == 400
                && change(api, FIRST_DEFAULT, null, CANDIDATE, "1".repeat(40), origin.toString()) == 409
                && change(api, FIRST_DEFAULT, "1".repeat(40), CANDIDATE, null, origin.toString()) == 400
                && change(api, FIRST_DEFAULT, null, CANDIDATE, null, "https://foreign.invalid") == 403,
                "Stale or invalid unborn commands reached the Git redirect");
        for (String occupied : List.of(CANDIDATE, CANDIDATE + "/nested")) {
            git("symbolic-ref", occupied, "refs/heads/also-absent");
            try {
                require(change(api, FIRST_DEFAULT, null, CANDIDATE, null, origin.toString()) == 409
                        && git("symbolic-ref", "--no-recurse", occupied).equals("refs/heads/also-absent"),
                        "A dangling symbolic branch occupies its name and namespace");
            } finally {
                git("symbolic-ref", "--delete", occupied);
                OpeningReviewJourney.finishHostedFixture(hosted);
            }
        }
        String cyclePeer = "refs/heads/cycle-peer";
        git("symbolic-ref", CANDIDATE, cyclePeer);
        git("symbolic-ref", cyclePeer, CANDIDATE);
        try {
            require(change(api, FIRST_DEFAULT, null, CANDIDATE, null, origin.toString()) == 409
                    && git("symbolic-ref", "--no-recurse", CANDIDATE).equals(cyclePeer),
                    "A cyclic symbol must not be mistaken for an absent branch");
        } finally {
            git("symbolic-ref", "--delete", CANDIDATE);
            git("symbolic-ref", "--delete", cyclePeer);
            OpeningReviewJourney.finishHostedFixture(hosted);
        }
        var lock = hosted.resolve("reftable/tables.list.lock");
        Files.createFile(lock, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try {
            require(change(api, FIRST_DEFAULT, null, CANDIDATE, null, origin.toString()) == 409,
                    "The unborn change ignored the active ref reservation");
        } finally {
            Files.delete(lock);
        }
        require(git("symbolic-ref", "HEAD").equals(FIRST_DEFAULT) && refs().isEmpty(), "A rejected unborn change modified Git");
    }

    void rejectBornUnbornSelection() throws Exception {
        require(change(api, FIRST_DEFAULT, null, CANDIDATE, null, origin.toString()) == 409,
                "A retained unborn selection must not change a now-born default");
        require(git("symbolic-ref", "HEAD").equals(FIRST_DEFAULT) && git("rev-parse", "HEAD").length() == 40,
                "The retained selection modified the born default");
    }

    void denyUnbornSelection(int status) throws Exception {
        if (status == 403) require(command(api).isEmpty(), "A viewer still sees the default branch command");
        require(change(api, FIRST_DEFAULT, null, CANDIDATE, null, origin.toString()) == status
                && git("symbolic-ref", "HEAD").equals(FIRST_DEFAULT), "Revoked access was bypassed");
    }

    void pushFirstBranch(Path fixtures) throws Exception {
        sshUrl = json(api).path("_links").path("urn:magrathea-git:rel:clone-ssh").path("href").asText();
        require(sshUrl.startsWith("ssh://git@127.0.0.1:"), "Expected the admitted local SSH relation");
        pushedWorkingTree = Files.createTempDirectory(fixtures, "pushed-default-");
        localGit("init", "--quiet", "--initial-branch=release/stable");
        pushReadme("# First Git push on another branch\n", "Publish the initial branch");
        require(git("symbolic-ref", "HEAD").equals(MAIN) && refs().equals(STABLE + " " + pushedTip),
                "The initial push must leave the original symbolic HEAD unborn");
    }

    void verifyUnbornCloneWithPushedBranch() throws Exception {
        Path fixtures = pushedWorkingTree.getParent();
        Path nativeRemote = fixtures.resolve("native-unborn-source.git");
        steps.runAt(List.of("git", "init", "--quiet", "--bare", "--initial-branch=main", nativeRemote.toString()),
                steps.gitEnvironment(), fixtures);
        localGit("push", nativeRemote.toString(), "HEAD:" + STABLE);
        Path nativeClone = fixtures.resolve("native-unborn-clone");
        cloneUnborn(nativeRemote.toUri().toString(), nativeClone);
        require(MAIN.equals(cloneGit(nativeClone, "symbolic-ref", "HEAD")),
                "The Git-native oracle did not restore the unborn default");
        Path sshClone = fixtures.resolve("ssh-unborn-clone");
        cloneUnborn(sshUrl, sshClone);
        String defaultRef = cloneGit(sshClone, "symbolic-ref", "HEAD");
        require(defaultRef.equals(cloneGit(nativeClone, "symbolic-ref", "HEAD")),
                "SSH clone used " + defaultRef + " while native Git selected " + MAIN);
        String tracking = "refs/remotes/origin/release/stable";
        require(pushedTip.equals(cloneGit(sshClone, "rev-parse", tracking))
                        && cloneGit(sshClone, "rev-list", "--branches").isEmpty()
                        && !Files.exists(sshClone.resolve("README.md"))
                        && cloneGit(sshClone, "show", tracking + ":README.md")
                                .equals(cloneGit(nativeClone, "show", tracking + ":README.md")),
                "The clone must keep its default unborn and the exact fetched remote commits");
    }

    private void cloneUnborn(String remote, Path checkout) throws Exception {
        steps.runAt(List.of("git", "-c", "protocol.version=2", "-c", "init.defaultBranch=master",
                "clone", remote, checkout.toString()), steps.gitEnvironment(), checkout.getParent());
    }

    void verifyUnbornFetchAfterRestart() throws Exception {
        Path fixtures = pushedWorkingTree.getParent();
        Path trace = fixtures.resolve("unborn-listing.packet");
        var environment = new HashMap<>(steps.gitEnvironment());
        environment.put("GIT_TRACE_PACKET", trace.toString());
        String advertised = steps.runAt(List.of("git", "-c", "protocol.version=2", "ls-remote", "--heads",
                sshUrl, STABLE), environment, fixtures).strip();
        require((pushedTip + "\t" + STABLE).equals(advertised)
                        && !Files.readString(trace).contains("unborn HEAD symref-target:"),
                "A branch-only advertisement must return its exact ref without HEAD");
        Path fresh = fixtures.resolve("unborn-fetch");
        steps.runAt(List.of("git", "init", "--quiet", fresh.toString()), steps.gitEnvironment(), fixtures);
        cloneGit(fresh, "-c", "protocol.version=2", "fetch", "--depth=1", sshUrl, STABLE);
        require(pushedTip.equals(cloneGit(fresh, "rev-parse", "FETCH_HEAD"))
                        && cloneGit(fresh, "show", "FETCH_HEAD:README.md").equals("# First Git push on another branch"),
                "Native Git did not fetch the exact branch and blob after restart");
        verifyUnchangedUnbornDefault();
    }

    private String cloneGit(Path checkout, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), checkout).strip();
    }

    private void verifyUnchangedUnbornDefault() throws Exception {
        require(git("symbolic-ref", "HEAD").equals(MAIN) && refs().equals(STABLE + " " + pushedTip),
                "Clone or fetch changed the server's symbolic HEAD or refs");
    }

    private String localGit(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), pushedWorkingTree).strip();
    }

    private void pushReadme(String content, String message) throws Exception {
        Files.writeString(pushedWorkingTree.resolve("README.md"), content);
        localGit("add", "README.md");
        localGit("commit", "--quiet", "-m", message);
        localGit("push", sshUrl, "HEAD:" + STABLE);
        pushedTip = localGit("rev-parse", "HEAD");
        before = refs();
    }

    void reviewFirstPushedDefault() {
        browser.setViewport(390, 844, true);
        browser.navigate(origin + "/#/repositories/" + repository + "/code");
        browser.keyboardActivate("document.querySelector('[data-branches-link]')", "Open Branches from Code");
        browser.keyboardActivate("document.querySelector('[data-repository-settings]')", "Open default branch Settings");
        browser.waitForText("Default branch main has no commits.");
        browser.waitForExpression(FORM + "?.elements.defaultBranch.tagName === 'SELECT'", "Select a branch with an existing commit");
        browser.evaluate("document.querySelector('#branch-inventory-term').value='release/stable'");
        browser.keyboardActivate("document.querySelector('[data-settings-branch-search]')", "Search for the pushed branch");
        browser.waitForExpression(FORM + "?.elements.defaultBranch.options[1]?.value === '" + STABLE + "'", "Select the exact filtered branch");
        openReview();
        requireReviewedPushedTip();
    }

    private void requireReviewedPushedTip() {
        browser.waitForExpression("document.activeElement.matches('[data-cancel-default-branch]')"
                + " && document.querySelector('[data-confirmation-default-branch] code')?.textContent === '" + pushedTip + "'",
                "The review uses the existing Git tip without fabricating a current commit");
    }

    void confirmFreshPushedDefault() throws Exception {
        var capturedTip = pushedTip;
        pushReadme("# Current README on recovered default\n", "Advance the pushed branch after review");
        require(!capturedTip.equals(pushedTip), "The captured tip must become stale");
        browser.keyboardActivate("document.querySelector('[data-confirm-default-branch]')", "Try the stale captured branch");
        browser.waitForText("The branch selection changed or Git is busy.");
        require(git("symbolic-ref", "HEAD").equals(MAIN) && refs().equals(before), "A moved target changed the default");
        git("update-ref", MAIN, pushedTip);
        try {
            require(change(api, MAIN, null, STABLE, pushedTip, origin.toString()) == 409
                    && git("symbolic-ref", "HEAD").equals(MAIN) && git("rev-parse", MAIN).equals(pushedTip),
                    "The original branch becoming born must invalidate an unborn capture");
        } finally {
            git("update-ref", "-d", MAIN, pushedTip);
            OpeningReviewJourney.finishHostedFixture(hosted);
        }
        localGit("push", sshUrl, "HEAD:refs/heads/main/retained");
        before = refs();
        browser.waitForExpression(FORM + "?.elements.defaultBranch.options[1]?.value === '" + STABLE + "'", "Reload the filtered branch inventory");
        openReview();
        requireReviewedPushedTip();
        browser.keyboardActivate("document.querySelector('[data-confirm-default-branch]')", "Set the existing branch as default");
        browser.waitForText("Default branch updated.");
        browser.waitForExpression("document.querySelector('[data-current-default-branch]')?.textContent === 'Current default release/stable'"
                + " && document.documentElement.scrollWidth <= innerWidth", "Settings shows the recovered default on mobile");
    }

    void verifyPushedDefaultAfterRestart() throws Exception {
        var listing = json(api + "/branches?branchLimit=64");
        var history = json(api + "/commits");
        require(git("symbolic-ref", "HEAD").equals(STABLE) && git("rev-parse", "HEAD").equals(pushedTip)
                && refs().equals(before) && listing.path("defaultBranch").path("fullCommitOid").asText().equals(pushedTip)
                && history.path("ref").asText().equals(STABLE) && history.path("capturedTip").asText().equals(pushedTip)
                && json(api + "/tree").path("commitId").asText().equals(pushedTip), "Default reads or stored refs disagree with Git");
        Path clone = Files.createTempDirectory(pushedWorkingTree.getParent(), "recovered-default-clone-");
        steps.runAt(List.of("git", "clone", sshUrl, clone.toString()), steps.gitEnvironment(), clone);
        require(steps.runAt(List.of("git", "symbolic-ref", "HEAD"), steps.gitEnvironment(), clone).strip().equals(STABLE)
                && steps.runAt(List.of("git", "rev-parse", "HEAD"), steps.gitEnvironment(), clone).strip().equals(pushedTip)
                && Files.readString(clone.resolve("README.md")).equals("# Current README on recovered default\n"),
                "A fresh SSH clone did not check out the selected Git branch");
        browser.navigate(origin + "/#/repositories/" + repository + "/code");
        browser.waitForText("Current README on recovered default");
        browser.navigate(origin + "/#/repositories/" + repository + "/commits");
        browser.waitForExpression("document.querySelector('.commit-object-link')?.href.endsWith('/" + pushedTip + "')",
                "Default Commits uses the recovered branch");
    }

    void rejectPushedDefaultChange(int status) throws Exception {
        if (status == 403) require(command(api).isEmpty(), "A viewer still sees the default branch command");
        require(change(api, MAIN, null, STABLE, pushedTip, origin.toString()) == status
                && git("symbolic-ref", "HEAD").equals(STABLE) && refs().equals(before),
                "A replay or permission denial modified Git");
    }

    void verifyRestart() throws Exception {
        require(git("symbolic-ref", "HEAD").equals(STABLE) && git("rev-parse", "HEAD").equals(selected)
                && refs().equals(before), "Changing the default moved a branch or object");
        Path clone = Files.createTempDirectory(hosted.getParent().getParent().getParent(), "default-branch-clone-");
        steps.runAt(List.of("git", "clone", "--no-local", hosted.toString(), clone.toString()), steps.gitEnvironment(), clone);
        require(steps.runAt(List.of("git", "-C", clone.toString(), "symbolic-ref", "HEAD"),
                steps.gitEnvironment(), clone).strip().equals(STABLE), "Native clone checked out the old default");
        var listing = json(api + "/branches?branchLimit=64");
        var history = json(api + "/commits");
        require(listing.path("defaultBranch").path("fullRefName").asText().equals(STABLE)
                && history.path("ref").asText().equals(STABLE) && history.path("capturedTip").asText().equals(selected)
                && json(api + "/tree").path("commitId").asText().equals(selected)
                && json(api + "/tree?commitId=" + original).path("commitId").asText().equals(original),
                "Default or pinned web reads disagreed with native Git");
        browser.navigate(origin + "/#/repositories/" + repository + "/code");
        browser.waitForExpression("document.querySelector('.repository-current-ref')?.textContent.includes('release/stable')",
                "Code follows the current default in the repository header");
        browser.navigate(origin + "/#/repositories/" + repository + "/commits");
        browser.waitForExpression("document.querySelector('.commit-object-link')?.href.endsWith('/" + selected + "')",
                "Default browser history follows the changed HEAD");
    }

    void rejectStale() throws Exception {
        git("update-ref", CANDIDATE, selected, original);
        try {
            require(change(api, STABLE, selected, CANDIDATE, original, origin.toString()) == 409
                    && git("symbolic-ref", "HEAD").equals(STABLE), "A moved requested branch changed HEAD");
        } finally {
            git("update-ref", CANDIDATE, original, selected);
        }
        git("update-ref", STABLE, original, selected);
        try {
            require(change(api, STABLE, selected, CANDIDATE, original, origin.toString()) == 409
                    && git("symbolic-ref", "HEAD").equals(STABLE), "A moved current branch changed HEAD");
        } finally {
            git("update-ref", STABLE, selected, original);
        }
        git("symbolic-ref", "HEAD", MAIN);
        try {
            require(change(api, STABLE, selected, CANDIDATE, original, origin.toString()) == 409
                    && git("symbolic-ref", "HEAD").equals(MAIN), "A stale symbolic selection changed HEAD");
        } finally {
            git("symbolic-ref", "HEAD", STABLE);
            OpeningReviewJourney.finishHostedFixture(hosted);
        }
        var lock = hosted.resolve("reftable/tables.list.lock");
        Files.createFile(lock, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        try {
            require(change(api, STABLE, selected, CANDIDATE, original, origin.toString()) == 409,
                    "The existing reftable reservation was ignored");
        } finally {
            Files.delete(lock);
        }
        require(git("symbolic-ref", "HEAD").equals(STABLE) && refs().equals(before), "A rejected command mutated Git");
    }

    void rejectInvalid() throws Exception {
        require(change(api, STABLE, selected, "refs/tags/selected-annotated", selected, origin.toString()) == 400
                && change(api, STABLE, selected, "refs/heads/absent", original, origin.toString()) == 409
                && change(api, STABLE, selected, CANDIDATE, original, "https://foreign.invalid") == 403,
                "Invalid branch refs or foreign origin reached the Git write");
    }

    void denyWithoutReadyRepository(Path catalog, UUID principal, UUID legacyId, Path legacyGit,
            UUID missingId, Path missingGit) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + catalog);
                var groups = connection.createStatement();
                var repository = connection.prepareStatement("""
                        INSERT INTO catalog_repository(repository_id,group_path,name,canonical_path)
                        VALUES(?,'development/testing','legacy-default','development/testing/legacy-default')
                        """);
                var grants = connection.prepareStatement("""
                        INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission)
                        VALUES(?,?,'REPOSITORY_READ'),(?,?,'REPOSITORY_PUSH')
                        """)) {
            groups.executeUpdate("""
                    INSERT OR IGNORE INTO namespace_group(path,parent_path)
                    VALUES('development',NULL),('development/testing','development')
                    """);
            repository.setString(1, legacyId.toString());
            repository.executeUpdate();
            grants.setString(1, principal.toString());
            grants.setString(2, legacyId.toString());
            grants.setString(3, principal.toString());
            grants.setString(4, legacyId.toString());
            grants.executeUpdate();
        }

        steps.runAt(List.of("git", "clone", "--mirror", "--no-local", "--ref-format=reftable",
                hosted.toString(), legacyGit.toString()), steps.gitEnvironment(), hosted.getParent());
        OpeningReviewJourney.finishHostedFixture(legacyGit);
        require(runGit(legacyGit, "symbolic-ref", "HEAD").equals(STABLE) && refs(legacyGit).equals(before),
                "The legacy fixture must start with the same native branch and tag state");
        String legacy = "/api/repositories/" + legacyId;
        require(json(legacy).path("repositoryId").asText().equals(legacyId.toString())
                && json(legacy + "/tree").path("commitId").asText().equals(selected),
                "The legacy repository must be readable by stable ID at its native default");
        require(command(legacy).isEmpty(), "The legacy repository advertises a default branch command");
        require(change(legacy, STABLE, selected, CANDIDATE, original, origin.toString()) == 403,
                "Direct grants admitted the default change without a current repository");
        require(change("/api/repositories/" + missingId, STABLE, selected, CANDIDATE, original, origin.toString()) == 404,
                "A missing repository must be concealed by the default branch command");

        require(runGit(legacyGit, "symbolic-ref", "HEAD").equals(STABLE) && refs(legacyGit).equals(before)
                && git("symbolic-ref", "HEAD").equals(STABLE) && refs().equals(before) && Files.notExists(missingGit),
                "A refused command changed hosted Git state");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + catalog);
                var query = connection.prepareStatement("""
                        SELECT repository_id FROM namespace_repository_catalog WHERE repository_id IN (?,?)
                        """)) {
            query.setString(1, legacyId.toString());
            query.setString(2, missingId.toString());
            try (var rows = query.executeQuery()) {
                require(!rows.next(), "A refused command created a current catalog row");
            }
        }
    }

    void denyPush() throws Exception {
        require(command(api).isEmpty()
                && change(api, STABLE, selected, CANDIDATE, original, origin.toString()) == 403
                && git("symbolic-ref", "HEAD").equals(STABLE), "Retained settings bypassed current direct PUSH");
    }

    void denyRead() throws Exception {
        require(change(api, STABLE, selected, CANDIDATE, original, origin.toString()) == 404,
                "Retained settings bypassed current READ");
    }

    void denyGoverned(BranchProtectionJourney fixture) throws Exception {
        String governed = "/api/repositories/" + fixture.repositoryId();
        require(command(governed).isEmpty()
                && change(governed, STABLE, selected, CANDIDATE, original, origin.toString()) == 403
                && runGit(fixture.hosted(), "symbolic-ref", "HEAD").equals(STABLE),
                "Governed HEAD accepted the VANILLA settings command");
    }

    private int change(String repo, String currentRef, String currentTip, String targetRef, String targetTip, String requestOrigin)
            throws Exception {
        var selection = new LinkedHashMap<String, String>();
        selection.put("currentRef", currentRef);
        selection.put("currentObjectId", currentTip);
        selection.put("targetRef", targetRef);
        selection.put("targetObjectId", targetTip);
        var request = HttpRequest.newBuilder(origin.resolve(repo + "/settings/default-branch"))
                .timeout(Duration.ofSeconds(10)).header("Origin", requestOrigin).header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(selection))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String command(String repo) throws Exception {
        return json(repo + "/branches?branchLimit=64").path("_links").path("urn:magrathea-git:rel:change-default-branch")
                .path("href").asText();
    }

    private JsonNode json(String path) throws Exception {
        var response = steps.get(path);
        require(response.statusCode() == 200, "Expected a readable resource " + path + " but got " + response.statusCode());
        return JSON.readTree(response.body());
    }

    private String refs() throws Exception { return refs(hosted); }
    private String refs(Path repo) throws Exception { return runGit(repo, "for-each-ref", "--format=%(refname) %(objectname)"); }
    private String git(String... arguments) throws Exception { return runGit(hosted, arguments); }

    private String runGit(Path repo, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "--git-dir", repo.toString()));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), repo).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
