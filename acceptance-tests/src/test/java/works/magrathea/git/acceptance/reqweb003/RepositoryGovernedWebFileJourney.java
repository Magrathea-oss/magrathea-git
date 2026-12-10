package works.magrathea.git.acceptance.reqweb003;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;

final class RepositoryGovernedWebFileJourney {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String MAIN = "refs/heads/main";
    private static final String LIVE = "refs/heads/feature/navigation";
    private static final String PATH_ONLY = "refs/heads/topic/reader's-choice";
    private static final String NEW_NAME = "feature/web-file";
    private static final String GUIDE = "docs/guide.txt";
    private static final String FORM = "document.querySelector('[data-file-edit-form]')";
    private static final String MOVE_FORM = "document.querySelector('[data-file-move-form]')";
    private static final String MOVE_ENDPOINT = "/file-move/governed";
    private static final String MOVED = "docs/approved-move.txt";
    private static final String BLOCKED = "docs/blocked-move.txt";
    private static final String COPY_FORM = "document.querySelector('[data-file-copy-form]')";
    private static final String COPY_ENDPOINT = "/file-copy/governed";
    private static final String COPY_SOURCE = "README.md";
    private static final String COPIED = "docs/approved-copy.txt";
    private static final String COPY_DENIED = "docs/blocked-copy.txt";
    private static final String UPLOAD_FORM = "document.querySelector('[data-file-upload-form]')";
    private static final String BATCH_ENDPOINT = "/files-upload/governed";
    private static final String BATCH_BINARY = "approved-batch.bin";
    private static final String BATCH_EMPTY = "approved-batch-empty.txt";
    private static final String BATCH_MESSAGE = "Upload both files";
    private static final List<Map<String, String>> BATCH_FILES = List.of(
            Map.of("path", BATCH_BINARY, "contentBase64", "AAEC/w=="), Map.of("path", BATCH_EMPTY, "contentBase64", ""));
    private final OpenDevelopmentAccessSteps steps;
    private final ReqWeb003CdpBrowser browser;
    private final URI origin;
    private final Path data;
    private final BranchProtectionJourney fixture;
    private final String base;
    private final String shared;
    private final String principal;
    private final String api;
    private final HttpClient client = HttpClient.newHttpClient();
    private String originalRefs;
    private List<String> originalObjects;
    private String edited;
    private String created;
    private List<Path> uploadFiles;

    RepositoryGovernedWebFileJourney(OpenDevelopmentAccessSteps steps, ReqWeb003CdpBrowser browser, URI origin, Path data,
            BranchProtectionJourney fixture, String base, String shared, String principal) {
        this.steps = steps;
        this.browser = browser;
        this.origin = origin;
        this.data = data;
        this.fixture = fixture;
        this.base = base;
        this.shared = shared;
        this.principal = principal;
        api = "/api/repositories/" + fixture.repositoryId();
    }

    void offer() throws Exception {
        originalRefs = refs();
        var file = file(shared, GUIDE);
        require(link(file, "governed-edit-file").equals(origin + api + "/file-edit/governed")
                && link(file, "edit-file").isEmpty(), "The governed guide needs the distinct admitted file relation");
        require(file.path("editBranches").toString().contains(LIVE) && file.path("editBranches").toString().contains(PATH_ONLY)
                && file.path("newFileBranches").toString().equals("[\"feature/web-file\"]"),
                "Unexpected existing and new branch choices: " + file.path("editBranches") + " / " + file.path("newFileBranches"));
        var protectedFile = file(base, GUIDE);
        require(protectedFile.path("editBranches").isEmpty() && link(protectedFile, "governed-edit-file").endsWith("/governed"),
                "The protected default may supply the parent of a separate authorized new branch");
        require(link(file(shared, "README.md"), "governed-edit-file").isEmpty(),
                "A path deny and an unrelated path-only rule must suppress the protected file");
        browser.setViewport(390, 844, true);
    }

    void publish() throws Exception {
        open(shared);
        choose(LIVE);
        submit("Write on the admitted existing branch.\n");
        browser.waitForText("Write on the admitted existing branch.");
        edited = git("rev-parse", LIVE);
        open(base);
        browser.waitForExpression(field("destination") + ".value==='new'"
                + " && " + field("destination") + ".options.length===1", "Only create a branch from the protected parent");
        browser.evaluate(field("newBranch") + ".value=" + JSON.writeValueAsString(NEW_NAME));
        submit("Write on a governed new branch.\n");
        browser.waitForText("Write on a governed new branch.");
        created = git("rev-parse", "refs/heads/" + NEW_NAME);
    }

    void verifyRestart() throws Exception {
        require(git("rev-parse", edited + "^").equals(shared) && git("rev-parse", created + "^").equals(base)
                && git("show", edited + ":" + GUIDE).equals("Write on the admitted existing branch.")
                && git("show", created + ":" + GUIDE).equals("Write on a governed new branch.")
                && git("show", "-s", "--format=%an", created).equals(principal)
                && git("diff-tree", "--no-commit-id", "-r", "--name-only", created).equals(GUIDE)
                && git("symbolic-ref", "HEAD").equals(MAIN)
                && refs().lines().sorted().toList().equals((originalRefs.replace(LIVE + " " + shared, LIVE + " " + edited)
                    + "\nrefs/heads/" + NEW_NAME + " " + created).lines().sorted().toList()),
                "Only the admitted native branch tips must publish from their captured parents");
        git("fsck", "--strict", "--no-dangling");
        browser.reload();
        browser.waitForText("Write on a governed new branch.");
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The governed file editor overflowed the mobile viewport");
    }

    void reject() throws Exception {
        var before = refs();
        require(edit("/file-edit", LIVE, edited, GUIDE, "targetBranch", LIVE) == 403
                && edit("/file-edit/governed", MAIN, base, GUIDE, "targetBranch", MAIN) == 403
                && edit("/file-edit/governed", LIVE, edited, "README.md", "targetBranch", LIVE) == 403
                && edit("/file-edit/governed", MAIN, base, GUIDE, "newBranch", "feature/only-path") == 403
                && edit("/file-edit/governed", LIVE, shared, GUIDE, "targetBranch", LIVE) == 409,
                "Protected branches, path denies, missing new ref authority or stale tips must refuse the write");
        var binary = Map.of("branch", LIVE, "targetBranch", LIVE, "commitId", edited, "path", "README.md",
                "message", "Blocked binary replace", "contentBase64", "AAEC/w==");
        require(send("PUT", "/file-replace/governed", binary) == 403, "Binary replacement must evaluate the same prohibited path");
        grant("REPOSITORY_PUSH", false);
        require(edit("/file-edit/governed", LIVE, edited, GUIDE, "targetBranch", LIVE) == 403
                && link(file(edited, GUIDE), "governed-edit-file").isEmpty(),
                "The current direct PUSH grant decides both offer and execution");
        grant("REPOSITORY_PUSH", true);
        grant("REPOSITORY_READ", false);
        require(edit("/file-edit/governed", LIVE, edited, GUIDE, "targetBranch", LIVE) == 404,
                "A revoked reader may not execute a retained command");
        grant("REPOSITORY_READ", true);
        require(refs().equals(before), "A denied file command changed a ref");
    }

    void otherOperations() throws Exception {
        var directoryRead = steps.get(api + "/tree?commitId=" + edited + "&path=docs");
        require(directoryRead.statusCode() == 200, "The governed directory must remain readable");
        var directory = JSON.readTree(directoryRead.body());
        require(link(directory, "governed-create-file").endsWith("/file-create/governed")
                && link(directory, "governed-upload-file").endsWith("/file-upload/governed"), "The governed directory must offer both creation modes");

        var create = Map.of("branch", LIVE, "targetBranch", LIVE, "commitId", edited, "path", "docs/created.txt",
                "message", "Create governed text", "content", "Text file\n");
        require(send("POST", "/file-create/governed", create) == 201, "Expected admitted governed text creation");
        String withFile = git("rev-parse", LIVE);
        require(git("rev-parse", withFile + "^").equals(edited)
                && git("show", withFile + ":docs/created.txt").equals("Text file"), "Git did not publish the exact new file");
        var remove = Map.of("branch", LIVE, "targetBranch", LIVE, "commitId", withFile, "path", "docs/created.txt",
                "message", "Remove governed text");
        require(send("DELETE", "/file-delete/governed", remove) == 201, "Expected admitted governed file deletion");
        String removed = git("rev-parse", LIVE);
        require(git("rev-parse", removed + "^").equals(withFile) && git("ls-tree", removed, "--", "docs/created.txt").isEmpty(),
                "Git did not remove the exact file");

        Path nativeBytes = Files.createTempFile("governed-web-native-", ".bin");
        Files.write(nativeBytes, new byte[] {0, 1, 2, (byte) 255});
        String nativeBlob = git("hash-object", nativeBytes.toString());
        var upload = Map.of("branch", LIVE, "targetBranch", LIVE, "commitId", removed, "path", "docs/upload.bin",
                "message", "Upload governed bytes", "contentBase64", "AAEC/w==");
        require(send("POST", "/file-upload/governed", upload) == 201, "Expected admitted governed binary creation");
        edited = git("rev-parse", LIVE);
        require(git("rev-parse", edited + "^").equals(removed) && git("rev-parse", edited + ":docs/upload.bin").equals(nativeBlob),
                "Governed binary upload must use an exact native blob and parent");

        var binary = Map.of("branch", PATH_ONLY, "targetBranch", PATH_ONLY, "commitId", shared, "path", GUIDE,
                "message", "Replace under an exact path rule", "contentBase64", "AAEC/w==");
        require(send("PUT", "/file-replace/governed", binary) == 201
                && git("rev-parse", PATH_ONLY + "^").equals(shared)
                && git("rev-parse", PATH_ONLY + ":" + GUIDE).equals(nativeBlob),
                "An exact path-only permission must admit the binary change to its existing branch");
        require(git("rev-parse", MAIN).equals(base) && git("rev-parse", "refs/heads/" + NEW_NAME).equals(created),
                "Additional governed file effects changed an unrelated ref");
    }

    void rejectPolicyChanges() throws Exception {
        var before = refs();
        try (var store = new LocalBareGovernanceGitStore(data.resolve("governance.git"))) {
            require(store.whileCurrentBinding(fixture.binding(),
                    () -> edit("/file-edit/governed", LIVE, edited, GUIDE, "targetBranch", LIVE)) == 503,
                    "A reserved binding must stop file publication");
        }
        fixture.configureBranchWrites(false);
        require(edit("/file-edit/governed", LIVE, edited, GUIDE, "targetBranch", LIVE) == 403
                && link(file(edited, GUIDE), "governed-edit-file").isEmpty(),
                "Retained commands must evaluate the newer immutable profile");
        Path authority = data.resolve("governance.git");
        Path withheld = data.resolve("withheld-file-governance.git");
        Files.move(authority, withheld);
        try {
            require(edit("/file-edit/governed", LIVE, edited, GUIDE, "targetBranch", LIVE) == 503
                    && link(file(edited, GUIDE), "governed-edit-file").isEmpty(),
                    "Unavailable Governance must deny publication");
        } finally {
            Files.move(withheld, authority);
        }
        require(refs().equals(before), "A profile failure changed a native ref");
    }

    void offerMove() throws Exception {
        originalRefs = refs();
        originalObjects = objects();
        var snapshot = file(shared, GUIDE);
        require(link(snapshot, "governed-move-file").equals(origin + api + MOVE_ENDPOINT)
                && link(snapshot, "move-file").isEmpty(), "The admitted source offers no governed move action");
        require(link(file(shared, "README.md"), "governed-move-file").isEmpty(),
                "The governed source path denial should suppress the move action");
        browser.setViewport(390, 844, true);
        openMove(shared);
        chooseMoveDestination(PATH_ONLY);
    }

    void tryDeniedMove() {
        submitMove(BLOCKED);
    }

    void checkDeniedMoves() throws Exception {
        browser.waitForText("Current repository access does not permit this change.");
        require(Boolean.TRUE.equals(browser.evaluate(MOVE_FORM + ".elements.path.value === " + JSON.writeValueAsString(BLOCKED))),
                "The denied move lost its destination draft");
        require(move(MOVE_ENDPOINT, LIVE, shared, GUIDE, BLOCKED, "targetBranch", LIVE) == 403
                && move(MOVE_ENDPOINT, LIVE, shared, "README.md", MOVED, "targetBranch", LIVE) == 403
                && move(MOVE_ENDPOINT, MAIN, base, GUIDE, MOVED, "targetBranch", MAIN) == 403
                && move(MOVE_ENDPOINT, MAIN, base, GUIDE, MOVED, "newBranch", "feature/only-path") == 403
                && move("/file-move", LIVE, shared, GUIDE, MOVED, "targetBranch", LIVE) == 403,
                "A move bypassed exact path, branch, new ref or repository-kind authorization");
        require(originalRefs.equals(refs()) && originalObjects.equals(objects())
                && Files.notExists(data.resolve("repository-file-audit.sqlite")),
                "A denied move changed Git objects, refs or file audit evidence");
    }

    void publishMoves() throws Exception {
        submitMove(MOVED);
        browser.waitForExpression("location.hash.endsWith('/" + MOVED + "')", "Open the published governed move");
        edited = git("rev-parse", PATH_ONLY);
        openMove(base);
        browser.waitForExpression(MOVE_FORM + ".elements.destination.value === 'new'",
                "Use the captured protected branch only as a parent");
        browser.evaluate(MOVE_FORM + ".elements.newBranch.value=" + JSON.writeValueAsString(NEW_NAME));
        submitMove(MOVED);
        browser.waitForExpression("location.hash.endsWith('/" + MOVED + "')", "Open the governed move on the new branch");
        created = git("rev-parse", "refs/heads/" + NEW_NAME);
    }

    void checkPublishedMoves() throws Exception {
        Path oracle = Files.createTempDirectory(data.getParent(), "native-governed-move-");
        nativeGit(oracle, "clone", "--no-local", "--no-checkout", fixture.hosted().toUri().toString(), ".");
        checkNativeMove(oracle, shared, edited);
        checkNativeMove(oracle, base, created);
        require(git("symbolic-ref", "HEAD").equals(MAIN)
                && refs().lines().sorted().toList().equals((originalRefs.replace(PATH_ONLY + " " + shared, PATH_ONLY + " " + edited)
                    + "\nrefs/heads/" + NEW_NAME + " " + created).lines().sorted().toList()),
                "The authorized moves changed unrelated Git refs");
        require(move(MOVE_ENDPOINT, PATH_ONLY, shared, GUIDE, MOVED, "targetBranch", PATH_ONLY) == 409,
                "A stale retained move advanced the destination again");
        checkMoveAudit();
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The governed move overflowed the mobile viewport");
    }

    void rejectStaleMoves() throws Exception {
        String before = refs();
        var beforeObjects = objects();
        grant("REPOSITORY_PUSH", false);
        require(move(MOVE_ENDPOINT, LIVE, shared, GUIDE, MOVED, "targetBranch", LIVE) == 403
                && link(file(shared, GUIDE), "governed-move-file").isEmpty(), "The move bypassed current PUSH");
        grant("REPOSITORY_PUSH", true);
        grant("REPOSITORY_READ", false);
        require(move(MOVE_ENDPOINT, LIVE, shared, GUIDE, MOVED, "targetBranch", LIVE) == 404,
                "The move bypassed current READ");
        grant("REPOSITORY_READ", true);
        try (var store = new LocalBareGovernanceGitStore(data.resolve("governance.git"))) {
            require(store.whileCurrentBinding(fixture.binding(),
                    () -> move(MOVE_ENDPOINT, LIVE, shared, GUIDE, MOVED, "targetBranch", LIVE)) == 503,
                    "A reserved binding did not prevent publication");
        }
        checkMoveAudit();
        fixture.configureBranchWrites(false);
        require(move(MOVE_ENDPOINT, LIVE, shared, GUIDE, MOVED, "targetBranch", LIVE) == 403
                && link(file(shared, GUIDE), "governed-move-file").isEmpty()
                && refs().equals(before) && objects().equals(beforeObjects) && moveAttemptCount() == 2,
                "A newer binding failed to revoke a retained move");
    }

    private void checkNativeMove(Path oracle, String parent, String commit) throws Exception {
        nativeGit(oracle, "checkout", "--force", "--detach", parent);
        nativeGit(oracle, "mv", "--", GUIDE, MOVED);
        require(git("rev-list", "--parents", "-1", commit).equals(commit + " " + parent)
                && git("rev-parse", commit + "^{tree}").equals(nativeGit(oracle, "write-tree")),
                "The governed Git commit differs from the native move");
    }

    private void checkMoveAudit() throws Exception {
        checkPathAudit("MOVE_FILE", GUIDE, MOVED);
    }

    private void checkPathAudit(String operation, String source, String target) throws Exception {
        var binding = fixture.binding();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("repository-file-audit.sqlite"));
                var query = connection.prepareStatement("""
                        SELECT operation, path, target_path, profile_family, profile_version, binding_revision,
                               semantic_hash, status, full_ref, base_oid, replacement_oid
                        FROM file_mutation_audit WHERE repository_id=? ORDER BY sequence
                        """)) {
            query.setString(1, fixture.repositoryId());
            try (var rows = query.executeQuery()) {
                for (var expected : List.of(List.of(PATH_ONLY, shared, edited), List.of("refs/heads/" + NEW_NAME, base, created))) {
                    require(rows.next() && rows.getString(1).equals(operation) && rows.getString(2).equals(source)
                            && rows.getString(3).equals(target) && rows.getString(4).equals(binding.family())
                            && rows.getString(5).equals(binding.version()) && rows.getLong(6) == binding.revision()
                            && rows.getString(7).equals(binding.semanticHash()) && rows.getString(8).equals("APPLIED")
                            && rows.getString(9).equals(expected.get(0)) && rows.getString(10).equals(expected.get(1))
                            && rows.getString(11).equals(expected.get(2)), "Missing exact governed file audit evidence");
                }
                require(!rows.next(), "A refused command created an audit attempt");
            }
        }
    }

    void offerCopy() throws Exception {
        originalRefs = refs();
        originalObjects = objects();
        var snapshot = file(shared, COPY_SOURCE);
        require(link(snapshot, "governed-copy-file").equals(origin + api + COPY_ENDPOINT)
                        && link(snapshot, "copy-file").isEmpty(),
                "The readable protected source offers no governed copy action");
        var choices = snapshot.path("copyChoices");
        require(choices.path("editBranches").valueStream().map(JsonNode::asText).sorted().toList()
                        .equals(List.of(LIVE, PATH_ONLY))
                        && choices.path("newFileBranches").valueStream().map(JsonNode::asText).toList().equals(List.of(NEW_NAME))
                        && link(snapshot, "governed-edit-file").isEmpty()
                        && link(snapshot, "governed-move-file").isEmpty()
                        && link(snapshot, "governed-delete-file").isEmpty(),
                "Copy destinations must be independent of writing the source");
        browser.setViewport(390, 844, true);
        openCopy(shared);
        browser.evaluate(COPY_FORM + ".elements.destination.value=" + JSON.writeValueAsString(PATH_ONLY) + ";"
                + COPY_FORM + ".elements.destination.dispatchEvent(new Event('change'))");
    }

    void tryDeniedCopy() {
        submitCopy(COPY_DENIED);
    }

    void checkDeniedCopies() throws Exception {
        browser.waitForText("Current repository access does not permit this change.");
        require(COPY_DENIED.equals(browser.evaluate(COPY_FORM + ".elements.path.value")),
                "The denied copy lost the destination draft");
        require(copy(COPY_ENDPOINT, LIVE, shared, COPY_DENIED, "targetBranch", LIVE) == 403
                        && copy(COPY_ENDPOINT, MAIN, base, COPIED, "targetBranch", MAIN) == 403
                        && copy(COPY_ENDPOINT, MAIN, base, COPIED, "newBranch", "feature/only-path") == 403
                        && copy("/file-copy", LIVE, shared, COPIED, "targetBranch", LIVE) == 403,
                "A copy bypassed exact path, new ref or repository-kind admission");
        require(refs().equals(originalRefs) && objects().equals(originalObjects)
                        && Files.notExists(data.resolve("repository-file-audit.sqlite")),
                "A denied copy changed Git objects, refs or file audit evidence");
    }

    void publishCopies() throws Exception {
        submitCopy(COPIED);
        browser.waitForExpression("location.hash.endsWith('/" + COPIED + "')", "Open the governed copy on its existing branch");
        edited = git("rev-parse", PATH_ONLY);
        openCopy(base);
        browser.waitForExpression(COPY_FORM + ".elements.destination.value === 'new'",
                "Use the protected default as the parent of an allowed new branch");
        browser.evaluate(COPY_FORM + ".elements.newBranch.value=" + JSON.writeValueAsString(NEW_NAME));
        submitCopy(COPIED);
        browser.waitForExpression("location.hash.endsWith('/" + COPIED + "')", "Open the governed copy on its new branch");
        created = git("rev-parse", "refs/heads/" + NEW_NAME);
    }

    void checkPublishedCopies() throws Exception {
        Path oracle = Files.createTempDirectory(data.getParent(), "native-governed-copy-");
        nativeGit(oracle, "clone", "--no-local", "--no-checkout", fixture.hosted().toUri().toString(), ".");
        checkNativeCopy(oracle, shared, edited);
        checkNativeCopy(oracle, base, created);
        require(git("symbolic-ref", "HEAD").equals(MAIN)
                        && refs().lines().sorted().toList().equals((originalRefs.replace(PATH_ONLY + " " + shared, PATH_ONLY + " " + edited)
                                + "\nrefs/heads/" + NEW_NAME + " " + created).lines().sorted().toList()),
                "The authorized copies changed unrelated Git refs");
        require(copy(COPY_ENDPOINT, PATH_ONLY, shared, COPIED, "targetBranch", PATH_ONLY) == 409,
                "A copy submitted from the old tip advanced the destination");
        checkPathAudit("COPY_FILE", COPY_SOURCE, COPIED);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The governed copy overflowed the mobile viewport");
    }

    void rejectStaleCopies() throws Exception {
        String before = refs();
        List<String> beforeObjects = objects();
        grant("REPOSITORY_PUSH", false);
        require(copy(COPY_ENDPOINT, LIVE, shared, COPIED, "targetBranch", LIVE) == 403
                        && link(file(shared, COPY_SOURCE), "governed-copy-file").isEmpty(), "The copy bypassed current PUSH");
        grant("REPOSITORY_PUSH", true);
        grant("REPOSITORY_READ", false);
        require(copy(COPY_ENDPOINT, LIVE, shared, COPIED, "targetBranch", LIVE) == 404, "The copy bypassed current READ");
        grant("REPOSITORY_READ", true);
        try (var store = new LocalBareGovernanceGitStore(data.resolve("governance.git"))) {
            require(store.whileCurrentBinding(fixture.binding(),
                            () -> copy(COPY_ENDPOINT, LIVE, shared, COPIED, "targetBranch", LIVE)) == 503,
                    "The copy bypassed a reserved profile binding");
        }
        checkPathAudit("COPY_FILE", COPY_SOURCE, COPIED);
        fixture.configureBranchWrites(false);
        require(copy(COPY_ENDPOINT, LIVE, shared, COPIED, "targetBranch", LIVE) == 403
                        && link(file(shared, COPY_SOURCE), "governed-copy-file").isEmpty()
                        && before.equals(refs()) && beforeObjects.equals(objects()) && moveAttemptCount() == 2,
                "The newer profile did not revoke the retained copy selection");
    }

    void offerBatch() throws Exception {
        originalRefs = refs();
        originalObjects = objects();
        var directory = directory(shared);
        require(link(directory, "governed-upload-files").equals(origin + api + BATCH_ENDPOINT)
                        && link(directory, "upload-files").isEmpty(),
                "The governed directory must advertise its admitted multiple-file upload");
        require(directory.path("editBranches").valueStream().map(JsonNode::asText).sorted().toList().equals(List.of(LIVE, PATH_ONLY))
                        && directory.path("newFileBranches").valueStream().map(JsonNode::asText).toList().equals(List.of(NEW_NAME)),
                "Upload candidates must come from the verified branch and directory choices");
        browser.setViewport(390, 844, true);
        openBatch(shared);
        Path files = Files.createTempDirectory(data.getParent(), "governed-upload-");
        uploadFiles = List.of(Files.write(files.resolve(BATCH_BINARY), new byte[] {0, 1, 2, (byte) 255}),
                Files.createFile(files.resolve(BATCH_EMPTY)));
    }

    void tryDeniedBatch() throws Exception {
        chooseBatchDestination(LIVE);
        selectBatch();
        submitBatch();
    }

    void checkDeniedBatch() throws Exception {
        browser.waitForText("Current repository access does not permit this change.");
        require(Boolean.TRUE.equals(browser.evaluate(UPLOAD_FORM + ".elements.file.files.length === 2 && "
                        + UPLOAD_FORM + ".elements.message.value === " + JSON.writeValueAsString(BATCH_MESSAGE))),
                "The denied batch lost the selected files or message");
        var split = List.of(BATCH_FILES.getLast(), Map.of("path", "live-only.bin", "contentBase64", "AQ=="));
        require(batch("/files-upload", PATH_ONLY, shared, "targetBranch", PATH_ONLY, BATCH_FILES) == 403
                        && batch(BATCH_ENDPOINT, LIVE, shared, "targetBranch", LIVE, split) == 403
                        && batch(BATCH_ENDPOINT, PATH_ONLY, shared, "targetBranch", PATH_ONLY, split) == 403
                        && batch(BATCH_ENDPOINT, MAIN, base, "targetBranch", MAIN, BATCH_FILES) == 403
                        && batch(BATCH_ENDPOINT, MAIN, base, "newBranch", "feature/only-path", BATCH_FILES) == 403,
                "The batch bypassed repository kind, branch creation or all-path authorization on one branch");
        require(originalRefs.equals(refs()) && originalObjects.equals(objects())
                        && Files.notExists(data.resolve("repository-file-audit.sqlite")),
                "A refused batch changed Git or started an audit attempt");
    }

    void publishBatches() throws Exception {
        chooseBatchDestination(PATH_ONLY);
        submitBatch();
        edited = waitForBatch(shared, PATH_ONLY);
        openBatch(base);
        browser.waitForExpression(UPLOAD_FORM + ".elements.destination.value === 'new'", "The protected default can only supply the parent");
        browser.evaluate(UPLOAD_FORM + ".elements.newBranch.value=" + JSON.writeValueAsString(NEW_NAME));
        selectBatch();
        submitBatch();
        created = waitForBatch(base, "refs/heads/" + NEW_NAME);
    }

    void checkPublishedBatches() throws Exception {
        Path oracle = Files.createTempDirectory(data.getParent(), "native-governed-upload-");
        nativeGit(oracle, "clone", "--no-local", "--no-checkout", fixture.hosted().toUri().toString(), ".");
        for (var selection : List.of(List.of(shared, edited), List.of(base, created))) {
            String parent = selection.getFirst();
            String commit = selection.getLast();
            nativeGit(oracle, "read-tree", parent);
            for (Path file : uploadFiles) {
                String blob = nativeGit(oracle, "hash-object", "-w", file.toString());
                nativeGit(oracle, "update-index", "--add", "--cacheinfo", "100644," + blob + ",docs/" + file.getFileName());
            }
            require(git("rev-list", "--parents", "-1", commit).equals(commit + " " + parent)
                            && git("rev-parse", commit + "^{tree}").equals(nativeGit(oracle, "write-tree")),
                    "The governed upload differs from one complete change to the native Git index");
        }
        require(git("symbolic-ref", "HEAD").equals(MAIN)
                        && refs().lines().sorted().toList().equals((originalRefs.replace(PATH_ONLY + " " + shared, PATH_ONLY + " " + edited)
                                + "\nrefs/heads/" + NEW_NAME + " " + created).lines().sorted().toList()),
                "A batch changed an unrelated ref or the symbolic default");
        checkUploadAudit();
        git("fsck", "--strict", "--no-dangling");
    }

    void rejectStaleBatches() throws Exception {
        String before = refs();
        List<String> beforeObjects = objects();
        require(batch(BATCH_ENDPOINT, PATH_ONLY, shared, "targetBranch", PATH_ONLY, BATCH_FILES) == 409,
                "A stale batch advanced the branch again");
        grant("REPOSITORY_PUSH", false);
        require(batch(BATCH_ENDPOINT, MAIN, base, "newBranch", NEW_NAME, BATCH_FILES) == 403
                        && link(directory(base), "governed-upload-files").isEmpty(), "A batch bypassed current PUSH");
        grant("REPOSITORY_PUSH", true);
        grant("REPOSITORY_READ", false);
        require(batch(BATCH_ENDPOINT, MAIN, base, "newBranch", NEW_NAME, BATCH_FILES) == 404, "A batch bypassed current READ");
        grant("REPOSITORY_READ", true);
        try (var store = new LocalBareGovernanceGitStore(data.resolve("governance.git"))) {
            require(store.whileCurrentBinding(fixture.binding(),
                            () -> batch(BATCH_ENDPOINT, MAIN, base, "newBranch", NEW_NAME, BATCH_FILES)) == 503,
                    "A batch bypassed the profile reservation");
        }
        Path authority = data.resolve("governance.git");
        Path hidden = authority.resolveSibling("withheld-upload-governance.git");
        Files.move(authority, hidden);
        try {
            require(batch(BATCH_ENDPOINT, MAIN, base, "newBranch", NEW_NAME, BATCH_FILES) == 503
                            && link(directory(base), "governed-upload-files").isEmpty(), "A batch bypassed missing profile authority");
        } finally {
            Files.move(hidden, authority);
        }
        checkUploadAudit();
        fixture.configureBranchWrites(false);
        require(batch(BATCH_ENDPOINT, MAIN, base, "newBranch", NEW_NAME, BATCH_FILES) == 403
                        && link(directory(base), "governed-upload-files").isEmpty()
                        && before.equals(refs()) && beforeObjects.equals(objects()) && moveAttemptCount() == 2,
                "A refused retained batch changed the native state or audit");
    }

    private void checkUploadAudit() throws Exception {
        var binding = fixture.binding();
        require(moveAttemptCount() == 2, "Expected one audit attempt per admitted branch");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("repository-file-audit.sqlite"));
                var query = connection.prepareStatement("""
                        SELECT a.operation, a.path, a.profile_family, a.profile_version, a.binding_revision, a.semantic_hash,
                               a.status, a.full_ref, a.base_oid, a.expected_oid, a.replacement_oid, a.attempt_id, p.path
                        FROM file_mutation_audit a JOIN file_upload_audit_path p ON a.attempt_id=p.attempt_id
                        WHERE a.repository_id=? ORDER BY a.sequence, p.position
                        """)) {
            query.setString(1, fixture.repositoryId());
            try (var rows = query.executeQuery()) {
                for (var selection : List.of(List.of(PATH_ONLY, shared, shared, edited),
                        List.of("refs/heads/" + NEW_NAME, base, "0".repeat(40), created))) {
                    String attempt = null;
                    for (String file : List.of(BATCH_BINARY, BATCH_EMPTY)) {
                        require(rows.next() && rows.getString(1).equals("UPLOAD_FILES") && rows.getString(2).equals("docs")
                                        && rows.getString(3).equals(binding.family()) && rows.getString(4).equals(binding.version())
                                        && rows.getLong(5) == binding.revision() && rows.getString(6).equals(binding.semanticHash())
                                        && rows.getString(7).equals("APPLIED") && rows.getString(8).equals(selection.get(0))
                                        && rows.getString(9).equals(selection.get(1)) && rows.getString(10).equals(selection.get(2))
                                        && rows.getString(11).equals(selection.get(3)) && rows.getString(13).equals("docs/" + file),
                                "The manifest must retain the exact batch, profile and changed ref");
                        if (attempt == null) attempt = rows.getString(12);
                        require(attempt.equals(rows.getString(12)), "The manifest must have one attempt ID");
                    }
                    require(git("reflog", "show", "-1", "--format=%H %gs", selection.getFirst())
                                    .startsWith(selection.getLast() + " ")
                                    && git("reflog", "show", "-1", "--format=%gs", selection.getFirst()).endsWith(attempt),
                            "The native ref must carry the exact audit witness");
                }
                require(!rows.next(), "An unexpected path was recorded");
            }
        }
    }

    private JsonNode directory(String commit) throws Exception {
        var response = steps.get(api + "/tree?commitId=" + commit + "&path=docs");
        require(response.statusCode() == 200, "Expected an authorized directory snapshot");
        return JSON.readTree(response.body());
    }

    private void openBatch(String commit) {
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/tree/" + commit + "/docs");
        browser.keyboardActivate("document.querySelector('[data-upload-file] summary')", "Open the governed upload");
        browser.waitForExpression(UPLOAD_FORM + "?.elements.file.multiple", "The governed upload accepts several local files");
    }

    private void chooseBatchDestination(String destination) {
        browser.evaluate(UPLOAD_FORM + ".elements.destination.value=" + JSON.writeValueAsString(destination) + ";"
                + UPLOAD_FORM + ".elements.destination.dispatchEvent(new Event('change'))");
    }

    private void selectBatch() throws Exception {
        browser.setFileInput("[data-file-upload-form] input[type=file]", uploadFiles.toArray(Path[]::new));
        browser.evaluate(UPLOAD_FORM + ".elements.message.value=" + JSON.writeValueAsString(BATCH_MESSAGE));
    }

    private void submitBatch() {
        browser.keyboardActivate(UPLOAD_FORM + ".querySelector('button[type=submit]')", "Commit the governed batch");
    }

    private String waitForBatch(String parent, String target) throws Exception {
        browser.waitForExpression("location.hash.includes('/tree/') && !location.hash.includes('" + parent + "')",
                "Open the directory at the published batch");
        String commit = git("rev-parse", target);
        browser.waitForExpression("location.hash.endsWith('/tree/" + commit + "/docs')", "Pin the confirmed directory");
        browser.waitForText(BATCH_BINARY);
        browser.waitForText(BATCH_EMPTY);
        require(Boolean.TRUE.equals(browser.evaluate("document.documentElement.scrollWidth <= innerWidth")),
                "The governed upload overflowed the mobile viewport");
        return commit;
    }

    private int batch(String endpoint, String branch, String commit, String key, String target, List<Map<String, String>> files)
            throws Exception {
        return send("POST", endpoint, Map.of("branch", branch, "commitId", commit, "directory", "docs",
                "message", BATCH_MESSAGE, key, target, "files", files));
    }

    private void checkNativeCopy(Path oracle, String parent, String commit) throws Exception {
        String[] source = git("ls-tree", parent, "--", COPY_SOURCE).split("[ \t]", 4);
        nativeGit(oracle, "read-tree", parent);
        nativeGit(oracle, "update-index", "--add", "--cacheinfo", source[0] + "," + source[2] + "," + COPIED);
        require(git("rev-list", "--parents", "-1", commit).equals(commit + " " + parent)
                        && git("rev-parse", commit + "^{tree}").equals(nativeGit(oracle, "write-tree"))
                        && git("ls-tree", commit, "--", COPY_SOURCE).equals(git("ls-tree", parent, "--", COPY_SOURCE))
                        && git("diff-tree", "--no-commit-id", "--no-renames", "--name-status", "-r", "-z", parent, commit)
                                .equals("A\0" + COPIED + "\0"),
                "The governed copy differs from the native Git tree");
    }

    private void openCopy(String commit) {
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/blob/" + commit + "/" + COPY_SOURCE);
        browser.keyboardActivate("document.querySelector('[data-copy-file] summary')", "Open Copy file for the protected source");
    }

    private void submitCopy(String destination) {
        browser.evaluate(COPY_FORM + ".elements.path.value=" + JSON.writeValueAsString(destination) + ";"
                + COPY_FORM + ".elements.message.value='Copy the governed file'");
        browser.keyboardActivate(COPY_FORM + ".querySelector('button[type=submit]')", "Commit the governed copy");
    }

    private int copy(String endpoint, String branch, String commit, String destination, String key, String ref)
            throws Exception {
        return send("POST", endpoint, Map.of("branch", branch, "commitId", commit, "path", COPY_SOURCE,
                "targetPath", destination, "message", "Copy the governed file", key, ref));
    }

    private int moveAttemptCount() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("repository-file-audit.sqlite"));
                var query = connection.prepareStatement("SELECT count(*) FROM file_mutation_audit WHERE repository_id=?")) {
            query.setString(1, fixture.repositoryId());
            try (var rows = query.executeQuery()) {
                return rows.getInt(1);
            }
        }
    }

    private void openMove(String commit) {
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/blob/" + commit + "/" + GUIDE);
        browser.keyboardActivate("document.querySelector('[data-move-file] summary')", "Open the governed file move");
    }

    private void chooseMoveDestination(String destination) {
        browser.evaluate(MOVE_FORM + ".elements.destination.value=" + JSON.writeValueAsString(destination) + ";"
                + MOVE_FORM + ".elements.destination.dispatchEvent(new Event('change'))");
    }

    private void submitMove(String destination) {
        browser.evaluate(MOVE_FORM + ".elements.path.value=" + JSON.writeValueAsString(destination) + ";"
                + MOVE_FORM + ".elements.message.value='Move the governed file'");
        browser.keyboardActivate(MOVE_FORM + ".querySelector('button[type=submit]')", "Commit the governed file move");
    }

    private int move(String endpoint, String branch, String commit, String path, String destination, String key, String ref)
            throws Exception {
        return send("POST", endpoint, Map.of("branch", branch, "commitId", commit, "path", path,
                "targetPath", destination, "message", "Move the governed file", key, ref));
    }

    private String nativeGit(Path directory, String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(arguments));
        return steps.runAt(command, steps.gitEnvironment(), directory).strip();
    }

    private JsonNode file(String commit, String path) throws Exception {
        var response = steps.get(api + "/file?commitId=" + commit + "&path=" + path);
        require(response.statusCode() == 200, "Expected the authorized file snapshot");
        return JSON.readTree(response.body());
    }

    private static String link(JsonNode body, String rel) {
        return body.path("_links").path("urn:magrathea-git:rel:" + rel).path("href").asText();
    }

    private void open(String commit) {
        browser.navigate(origin + "/#/repositories/" + fixture.repositoryId() + "/blob/" + commit + "/" + GUIDE);
        browser.keyboardActivate("document.querySelector('[data-edit-file] summary')", "Open the governed file editor");
    }

    private void choose(String destination) {
        browser.evaluate(field("destination") + ".value=" + JSON.writeValueAsString(destination) + ";"
                + field("destination") + ".dispatchEvent(new Event('change'))");
    }

    private void submit(String text) {
        browser.evaluate(field("content") + ".value=" + JSON.writeValueAsString(text) + ";"
                + field("message") + ".value='Apply governed change'");
        browser.keyboardActivate(FORM + ".querySelector('button[type=submit]')", "Publish the admitted governed commit");
    }

    private static String field(String name) { return FORM + ".elements." + name; }

    private int edit(String endpoint, String branch, String commit, String path, String key, String value) throws Exception {
        return send("PUT", endpoint, Map.of("branch", branch, "commitId", commit, "path", path, "content", "Retained change\n",
                "message", "Try the retained command", key, value));
    }

    private int send(String method, String endpoint, Map<String, ?> body) throws Exception {
        var request = HttpRequest.newBuilder(origin.resolve(api + endpoint)).timeout(Duration.ofSeconds(12))
                .header("Origin", origin.toString()).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build();
        return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private void grant(String permission, boolean enable) throws Exception {
        String sql = enable
                ? "INSERT INTO current_repository_permission_grant(principal_id,repository_id,permission) VALUES(?,?,?)"
                : "DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission=?";
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var command = connection.prepareStatement(sql)) {
            command.setString(1, principal);
            command.setString(2, fixture.repositoryId());
            command.setString(3, permission);
            require(command.executeUpdate() == 1, "Expected one Catalog grant change");
        }
    }

    private List<String> objects() throws Exception {
        return git("cat-file", "--batch-all-objects", "--batch-check=%(objectname)").lines().sorted().toList();
    }

    private String refs() throws Exception { return git("for-each-ref", "--format=%(refname) %(objectname)"); }
    private String git(String... args) throws Exception {
        Path hosted = fixture.hosted();
        var command = new ArrayList<>(List.of("git", "--git-dir", hosted.toString()));
        command.addAll(List.of(args));
        return steps.runAt(command, steps.gitEnvironment(), hosted).strip();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
