package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class PackagedGitBundleInventorySteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private Path work;
    private Path source;
    private Path bundle;
    private String digest;
    private String refsBefore;
    private List<CommandResult> refused;
    private JsonNode report;
    private Path scratch;
    private CommandResult verification;
    private String objectFormat;
    private Path planningTarget;
    private Path destinationSnapshot;
    private String destinationBefore;
    private String capturedDestination;
    private String requestedDigest;
    private CommandResult plan;
    private Path captureSource;
    private Path captureParent;
    private Path captureOutput;
    private String captureCondition;
    private String nativeSymbolicHead;
    private String nativeHeadObject;
    private String nativeCaptureRefs;
    private Path detachedLinkedWorktree;
    private String detachedLinkedHead;
    private CommandResult capture;
    private boolean captureRaceObserved;

    @Given("a native Git bundle has two branches at one tip, an annotated tag and a notes ref")
    public void prepareStandalone() throws Exception {
        createSource("sha1");
        git("branch", "same-tip");
        git("tag", "-a", "v1", "-m", "Preserve the direct tag object");
        git("notes", "add", "-m", "Preserve a non-branch ref");
        git("bundle", "create", bundle.toString(), "--all");
        freezeSource();
    }

    @Given("^native Git produces a (incremental|filtered|SHA-256) bundle$")
    public void prepareVariant(String variant) throws Exception {
        createSource(variant.equals("SHA-256") ? "sha256" : "sha1");
        switch (variant) {
            case "incremental" -> {
                git("commit", "--allow-empty", "-m", "A second commit");
                git("bundle", "create", bundle.toString(), "HEAD^..HEAD");
            }
            case "filtered" -> git("bundle", "create", "--version=3", bundle.toString(), "--all", "--filter=blob:none");
            case "SHA-256" -> git("bundle", "create", bundle.toString(), "--all");
            default -> throw new AssertionError("Unknown Git fixture variant");
        }
        freezeSource();
    }

    @Given("^native Git produces a standalone (sha1|sha256|sha1 reftable|HEAD-only) bundle for object verification$")
    public void preparePayload(String variant) throws Exception {
        objectFormat = variant.equals("sha256") ? "sha256" : "sha1";
        switch (variant) {
            case "sha1" -> prepareStandalone();
            case "sha256" -> prepareVariant("SHA-256");
            case "sha1 reftable" -> {
                createSource("sha1", "reftable");
                git("branch", "release/stable");
                git("branch", "release/étape");
                git("bundle", "create", bundle.toString(), "--all");
                freezeSource();
            }
            case "HEAD-only" -> {
                createSource("sha1");
                git("bundle", "create", bundle.toString(), "HEAD");
                freezeSource();
            }
            default -> throw new AssertionError("Unknown Git payload fixture");
        }
        scratch = Files.createDirectory(work.resolve("selected-scratch"));
    }

    @Given("^the payload verification fixture uses a (truncated payload|missing advertised object|filtered|incremental|invalid full ref|duplicate branch|duplicate HEAD|conflicting ref prefix|unqualified pseudoref) bundle$")
    public void preparePayloadFault(String fault) throws Exception {
        switch (fault) {
            case "truncated payload", "missing advertised object" -> {
                prepareStandalone();
                byte[] bytes = Files.readAllBytes(bundle);
                if (fault.equals("truncated payload")) {
                    Files.write(bundle, Arrays.copyOf(bytes, bytes.length - 12), StandardOpenOption.TRUNCATE_EXISTING);
                } else {
                    String trunk = git("rev-parse", "refs/heads/trunk");
                    int offset = new String(bytes, StandardCharsets.ISO_8859_1).indexOf(trunk + " refs/heads/trunk\n");
                    require(offset >= 0, "Missing the real advertised trunk ref");
                    byte[] absent = "1".repeat(40).getBytes(StandardCharsets.US_ASCII);
                    System.arraycopy(absent, 0, bytes, offset, absent.length);
                    Files.write(bundle, bytes, StandardOpenOption.TRUNCATE_EXISTING);
                }
                require(git("bundle", "list-heads", bundle.toString()).contains("refs/heads/trunk"),
                        "Payload faults must retain a native-readable header");
                freezeSource();
            }
            case "invalid full ref" -> appendAdvertisedName("refs/heads/illegal..name", 1);
            case "duplicate branch" -> appendAdvertisedName("refs/heads/trunk", 2);
            case "duplicate HEAD" -> appendAdvertisedName("HEAD", 2);
            case "conflicting ref prefix" -> appendAdvertisedName("refs/heads/trunk/child", 1);
            case "unqualified pseudoref" -> appendAdvertisedName("ORIG_HEAD", 1);
            default -> prepareVariant(fault);
        }
        scratch = Files.createDirectory(work.resolve("selected-scratch"));
    }

    private void appendAdvertisedName(String name, long expectedOccurrences) throws Exception {
        prepareStandalone();
        var bytes = Files.readAllBytes(bundle);
        var original = new String(bytes, StandardCharsets.ISO_8859_1);
        int headerEnd = original.indexOf("\n\n");
        require(headerEnd > 0, "The native fixture must contain a header and pack");
        String entry = git("rev-parse", "HEAD") + " " + name;
        String changed = original.substring(0, headerEnd) + "\n" + entry + original.substring(headerEnd);
        Files.write(bundle, changed.getBytes(StandardCharsets.ISO_8859_1));
        git("bundle", "verify", bundle.toString());
        String advertised = git("bundle", "list-heads", bundle.toString());
        require(advertised.lines().filter(entry::equals).count() == expectedOccurrences,
                "Native Git must read the invalid or duplicate entry in the fixture header");
        var inventory = cli(bundle);
        require(inventory.exit() == 0, "The read-only header inventory must still describe the fixture");
        var listed = new ArrayList<String>();
        for (var ref : JSON.readTree(inventory.output()).required("refs")) {
            listed.add(ref.required("objectId").asText() + " " + ref.required("name").asText());
        }
        require(listed.equals(advertised.lines().toList()), "Header inventory must retain native entry order and bytes");
        freezeSource();
    }

    private void createSource(String format) throws Exception {
        createSource(format, "files");
    }

    private void createSource(String format, String refFormat) throws Exception {
        work = Files.createTempDirectory("magrathea-git-import-inventory-");
        source = Files.createDirectory(work.resolve("external-source"));
        bundle = work.resolve("staged-source.bundle");
        git("init", "-q", "--initial-branch=trunk", "--object-format=" + format, "--ref-format=" + refFormat);
        Files.writeString(source.resolve("README.md"), "Original Git blob\n");
        git("add", "README.md");
        git("commit", "-m", "Initial source history");
    }

    private void freezeSource() throws Exception {
        digest = digest();
        refsBefore = git("show-ref", "--head");
    }

    @When("the operator inventories the staged bundle through the executable")
    public void inspect() throws Exception {
        var result = cli(bundle);
        require(result.exit() == 0 && result.output().startsWith("{"), "The packaged command did not return a bundle inventory");
        report = JSON.readTree(result.output());
    }

    @Then("its byte size, SHA-1 format and ordered advertised refs agree with native Git")
    public void verifyStandalone() throws Exception {
        verifyVariant("sha1", "STANDALONE_HEADER");
        require(ref("refs/heads/trunk").required("kind").asText().equals("BRANCH")
                        && ref("refs/notes/commits").required("kind").asText().equals("OTHER")
                        && ref("refs/tags/v1").required("kind").asText().equals("TAG")
                        && ref("refs/tags/v1").required("objectId").asText().equals(git("rev-parse", "refs/tags/v1"))
                        && !git("rev-parse", "refs/tags/v1^{}").equals(git("rev-parse", "refs/tags/v1")),
                "The inventory lost a ref or substituted the peeled commit for the tag object");
    }

    @Then("the report preserves HEAD as an object ID without guessing its symbolic branch")
    public void verifyHead() throws Exception {
        var head = ref("HEAD");
        String id = head.required("objectId").asText();
        require("HEAD".equals(head.required("kind").asText()) && git("rev-parse", "HEAD").equals(id)
                        && ref("refs/heads/trunk").required("objectId").asText().equals(id)
                        && ref("refs/heads/same-tip").required("objectId").asText().equals(id)
                        && !report.has("defaultBranch"), "A bundle HEAD cannot identify the original symbolic branch");
    }

    @Then("^the report shows (sha1|sha256) and (PREREQUISITES_UNVERIFIED|FILTERED_HEADER|STANDALONE_HEADER) with the original advertised object IDs$")
    public void verifyVariant(String format, String history) throws Exception {
        var actual = new ArrayList<String>();
        for (var ref : report.required("refs")) {
            actual.add(ref.required("objectId").asText() + " " + ref.required("name").asText());
        }
        require(actual.equals(git("bundle", "list-heads", bundle.toString()).lines().toList()),
                "The report differs from Git's ordered advertised ref list");
        require(format.equals(git("rev-parse", "--show-object-format")) && format.equals(report.required("objectFormat").asText())
                        && history.equals(report.required("history").asText()) && Files.size(bundle) == report.required("bundleBytes").asLong(),
                "The report lost native source format, history status or transfer size");
    }

    @When("the operator tries to inventory a directory, a symbolic link and a non-Git file")
    public void inspectRejectedInputs() throws Exception {
        Path link = Files.createSymbolicLink(work.resolve("linked.bundle"), bundle);
        Path plain = Files.writeString(work.resolve("not-a-bundle"), "other file\n");
        refused = List.of(cli(source.resolve(".git")), cli(link), cli(plain));
    }

    @Then("each input is refused without disclosing source paths or refs")
    public void verifyRejected() {
        for (var result : refused) {
            require(result.exit() == 4 && result.output().isEmpty()
                            && result.error().lines().reduce((first, last) -> last).orElseThrow()
                                    .equals("Git bundle inventory unavailable. Check the staged regular bundle file and Git inspection limits."),
                    "The packaged command accepted an unsupported input or returned a noncanonical diagnostic");
        }
    }

    @Then("the staged bundle and native source refs remain unchanged")
    public void verifyUnchanged() throws Exception {
        require(digest.equals(digest()) && refsBefore.equals(git("show-ref", "--head")), "Inspection changed the source bundle or refs");
    }

    @When("the operator verifies the staged bundle in the selected scratch directory")
    public void verifyPayloadCommand() throws Exception {
        verification = packaged("git-import", "verify-bundle", "--bundle", bundle.toString(), "--scratch-dir", scratch.toString());
    }

    @Then("the verification proves the native ref names, direct object IDs and exact bundle digest")
    public void verifyPayloadReport() throws Exception {
        require(verification.exit() == 0 && verification.output().startsWith("{"), "The packaged command did not return verified payload evidence");
        var payload = JSON.readTree(verification.output());
        report = payload.required("inventory");
        verifyVariant(objectFormat, "STANDALONE_HEADER");
        var header = cli(bundle);
        require(header.exit() == 0 && JSON.readTree(header.output()).equals(report),
                "The standalone header and payload commands must return the same exact inventory");
        long expectedObjects = git("bundle", "list-heads", bundle.toString()).lines().map(line -> line.split(" ", 2)[0]).distinct().count();
        require(payload.required("bundleSha256").asText().equals(digest)
                        && payload.required("advertisedObjectsChecked").asLong() == expectedObjects,
                "Verification does not identify the exact source artifact and its checked object IDs");
    }

    @Then("the command refuses payload verification with a bounded diagnostic")
    public void verifyPayloadRefusal() {
        require(verification.exit() == 4 && verification.output().isEmpty()
                        && verification.error().lines().reduce((a, b) -> b).orElseThrow()
                                .equals("Git bundle payload verification unavailable. Check the standalone bundle, scratch directory and Git verification limits."),
                "Invalid or non-standalone payload produced proof or a noncanonical diagnostic");
    }

    @Then("the selected scratch directory is empty and the original source is unchanged")
    public void verifyCleanPayloadScratch() throws Exception {
        try (var entries = Files.list(scratch)) {
            require(entries.findAny().isEmpty(), "Git verification left scratch data behind");
        }
        verifyUnchanged();
    }

    @Given("^the transfer planning fixture has (.+) evidence from native Git$")
    public void prepareTransferPlan(String scenario) throws Exception {
        switch (scenario) {
            case "SHA-256 source" -> preparePayload("sha256");
            case "HEAD-only source" -> preparePayload("HEAD-only");
            default -> preparePayload("sha1");
        }
        planningTarget = work.resolve("destination.git");
        git("init", "--quiet", "--bare", "--object-format=sha1", planningTarget.toString());
        switch (scenario) {
            case "interrupted transfer", "duplicate observation" ->
                    git("push", planningTarget.toString(), "refs/heads/trunk:refs/heads/trunk");
            case "completed transfer" -> git("push", "--mirror", planningTarget.toString());
            case "divergent tag" -> git("push", planningTarget.toString(), "refs/tags/v1^{}:refs/tags/v1");
            case "unexpected branch" -> git("push", planningTarget.toString(), "HEAD:refs/heads/unrelated");
            case "peeled observation" -> git("push", planningTarget.toString(), "refs/tags/v1:refs/tags/v1");
        }
        destinationBefore = git("ls-remote", "--refs", planningTarget.toString());
        String captured = switch (scenario) {
            case "duplicate observation" -> destinationBefore + "\n" + destinationBefore;
            case "peeled observation" -> git("ls-remote", planningTarget.toString());
            default -> destinationBefore;
        };
        capturedDestination = captured.isEmpty() ? "" : captured + "\n";
        destinationSnapshot = Files.writeString(work.resolve("native-destination-refs"), capturedDestination);
        Files.writeString(scratch.resolve("unrelated"), "Keep the operator file\n");
        requestedDigest = scenario.equals("wrong digest") ? "0".repeat(64) : digest;
    }

    @When("the operator plans the verified bundle transfer through the packaged command")
    public void planTransfer() throws Exception {
        plan = packaged("git-import", "plan-transfer", "--bundle", bundle.toString(), "--scratch-dir", scratch.toString(),
                "--bundle-sha256", requestedDigest, "--destination-refs", destinationSnapshot.toString());
    }

    @Then("^the command reports (.+) using the exact direct Git objects$")
    public void verifyTransferPlan(String outcome) throws Exception {
        var diagnostics = plan.error().lines().filter(line -> !line.startsWith("Picked up JAVA_TOOL_OPTIONS:")).toList();
        if (outcome.equals("a bounded refusal")) {
            require(plan.exit() == 4 && plan.output().isEmpty() && diagnostics.equals(List.of(
                            "Git bundle transfer plan unavailable. Check the verified SHA-1 bundle and native destination snapshot.")),
                    "Invalid transfer evidence produced a plan or a noncanonical diagnostic");
            return;
        }

        var expected = parseNativeRefs(git("for-each-ref", "--format=%(objectname)%09%(refname)"));
        var destination = parseNativeRefs(destinationBefore);
        boolean blocked = outcome.equals("a differing object") || outcome.equals("an unexpected ref");
        require(plan.exit() == (blocked ? 5 : 0) && diagnostics.isEmpty() && plan.output().startsWith("{"),
                "The packaged command did not emit the expected transfer plan");
        var result = JSON.readTree(plan.output());
        var matching = new LinkedHashMap<>(expected);
        matching.entrySet().removeIf(ref -> !ref.getValue().equals(destination.get(ref.getKey())));
        var pending = new LinkedHashMap<>(expected);
        pending.keySet().removeAll(destination.keySet());
        require(digest.equals(result.required("bundleSha256").asText())
                        && planRefs(result.required("matching")).equals(matching)
                        && planRefs(result.required("pending")).equals(blocked ? Map.of() : pending),
                "The plan changed a direct ref, scheduled a conflicting write or missed a native match");

        var conflicts = result.required("conflicts");
        if (blocked) {
            boolean tag = outcome.equals("a differing object");
            String refName = tag ? "refs/tags/v1" : "refs/heads/unrelated";
            require(result.required("status").asText().equals("BLOCKED") && conflicts.size() == 1,
                    "A differing or extra ref must block the entire plan");
            var conflict = conflicts.get(0);
            require(refName.equals(conflict.required("name").asText())
                            && destination.get(refName).equals(conflict.required("destinationObjectId").asText())
                            && (tag ? expected.get(refName).equals(conflict.required("sourceObjectId").asText())
                                    : conflict.required("sourceObjectId").isNull())
                            && conflict.required("reason").asText().equals(tag ? "DIFFERENT_OBJECT" : "UNEXPECTED_REF"),
                    "The conflict does not identify the exact native ref and objects");
        } else {
            require(conflicts.isEmpty() && result.required("status").asText().equals(pending.isEmpty() ? "COMPLETE" : "READY"),
                    "The status must reflect the remaining native refs");
            require(switch (outcome) {
                case "all missing refs" -> matching.isEmpty() && pending.size() == expected.size();
                case "only missing refs" -> matching.size() == 1 && pending.size() == expected.size() - 1;
                case "no pending refs" -> matching.size() == expected.size() && pending.isEmpty();
                default -> false;
            }, "The native destination did not exercise the stated transfer state");
        }
    }

    @Then("planning preserves the bundle, destination refs and selected scratch parent")
    public void verifyPlanningPreservation() throws Exception {
        verifyUnchanged();
        require(destinationBefore.equals(git("ls-remote", "--refs", planningTarget.toString()))
                        && capturedDestination.equals(Files.readString(destinationSnapshot)),
                "The planner changed the destination evidence or underlying refs");
        try (var entries = Files.list(scratch)) {
            require(entries.map(path -> path.getFileName().toString()).toList().equals(List.of("unrelated"))
                            && Files.readString(scratch.resolve("unrelated")).equals("Keep the operator file\n"),
                    "The planner changed the operator file or leaked scratch contents");
        }
    }

    private static Map<String, String> parseNativeRefs(String output) {
        var refs = new LinkedHashMap<String, String>();
        output.lines().forEach(line -> {
            String[] fields = line.split("\t", 2);
            refs.put(fields[1], fields[0]);
        });
        return refs;
    }

    private static Map<String, String> planRefs(JsonNode refs) {
        var result = new LinkedHashMap<String, String>();
        for (var ref : refs) {
            require(result.put(ref.required("name").asText(), ref.required("objectId").asText()) == null,
                    "The transfer plan repeated a ref");
        }
        return result;
    }

    @Given("^native Git supplies a (.+) repository for source capture$")
    public void prepareCapture(String posture) throws Exception {
        if (posture.equals("bare SHA-256")) {
            createSource("sha256");
            Path bare = work.resolve("native-bare.git");
            git("clone", "--bare", source.toString(), bare.toString());
            source = bare;
        } else {
            prepareStandalone();
            switch (posture) {
                case "same-tip symbolic" -> {
                    git("symbolic-ref", "refs/heads/native-alias", "refs/heads/same-tip");
                    git("symbolic-ref", "HEAD", "refs/heads/native-alias");
                }
                case "detached" -> {
                    git("switch", "--detach");
                    git("commit", "--allow-empty", "-m", "Only the detached HEAD reaches this commit");
                }
                case "multi-worktree" -> {
                    detachedLinkedWorktree = work.resolve("detached-linked");
                    git("worktree", "add", "--detach", detachedLinkedWorktree.toString(), "HEAD");
                    git("-C", detachedLinkedWorktree.toString(), "commit", "--allow-empty", "-m",
                            "Only the linked worktree reaches this commit");
                    detachedLinkedHead = git("-C", detachedLinkedWorktree.toString(), "rev-parse", "HEAD");
                }
                case "unborn with other refs" -> git("symbolic-ref", "HEAD", "refs/heads/yet-unborn");
                default -> throw new AssertionError("Unknown capture posture");
            }
        }
        selectCapturePaths();
        nativeSymbolicHead = posture.equals("detached") ? null : git("symbolic-ref", "--no-recurse", "HEAD");
        nativeHeadObject = posture.equals("unborn with other refs") ? null : git("rev-parse", "HEAD");
    }

    @Given("^the source capture fixture has a (.+) condition$")
    public void prepareCaptureCondition(String condition) throws Exception {
        captureCondition = condition;
        prepareStandalone();
        Path originalMetadata = source.resolve(".git");
        if (condition.equals("linked worktree metadata output")) {
            Path linked = work.resolve("linked-source");
            git("worktree", "add", "-b", "linked-source", linked.toString());
            source = linked;
        }
        if (isCaptureRace()) {
            var random = new Random(41);
            byte[] block = new byte[64 * 1024];
            try (var data = Files.newOutputStream(source.resolve("large.bin"))) {
                for (int index = 0; index < 768; index++) {
                    random.nextBytes(block);
                    data.write(block);
                }
            }
            git("add", "large.bin");
            git("commit", "-m", "Make the capture observable while Git builds the pack");
            git("branch", "-f", "same-tip", "HEAD");
        }
        selectCapturePaths();
        switch (condition) {
            case "pre-existing output" -> Files.writeString(captureOutput, "Keep the operator's file\n");
            case "worktree subdirectory" -> captureSource = Files.createDirectory(source.resolve("not-the-root"));
            case "concurrent HEAD change", "concurrent output creation" -> {}
            case "source metadata output", "linked worktree metadata output" -> {
                captureOutput = originalMetadata.resolve("packed-refs");
                require(Files.notExists(captureOutput), "The fixture requires an unused native metadata filename");
            }
            default -> throw new AssertionError("Unknown capture condition");
        }
        nativeSymbolicHead = git("symbolic-ref", "--no-recurse", "HEAD");
        nativeHeadObject = git("rev-parse", "HEAD");
    }

    private void selectCapturePaths() throws Exception {
        captureSource = source;
        nativeCaptureRefs = git("show-ref", "--head");
        captureParent = Files.createDirectory(work.resolve("capture-output"));
        captureOutput = captureParent.resolve("captured.bundle");
        scratch = Files.createDirectory(work.resolve("capture-scratch"));
        Files.writeString(scratch.resolve("unrelated"), "Keep the operator's scratch file\n");
    }

    @When("the operator captures the source into a new bundle through the executable")
    public void captureSource() throws Exception {
        var running = start(packagedArguments("git-import", "capture-source", "--source", captureSource.toString(),
                "--bundle", captureOutput.toString(), "--scratch-dir", scratch.toString()));
        try {
            if (isCaptureRace()) {
                var child = running.process();
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (child.isAlive() && System.nanoTime() < deadline) {
                    if (capturePackIsBeingWritten()) {
                        if (captureCondition.equals("concurrent HEAD change")) {
                            git("symbolic-ref", "HEAD", "refs/heads/same-tip");
                            nativeSymbolicHead = "refs/heads/same-tip";
                        } else {
                            Files.writeString(captureOutput, "Keep the operator's file\n", StandardOpenOption.CREATE_NEW);
                        }
                        captureRaceObserved = true;
                        break;
                    }
                    Thread.sleep(5);
                }
            }
            capture = finish(running);
        } finally {
            if (running.process().isAlive()) running.process().destroyForcibly().waitFor();
        }
    }

    private boolean isCaptureRace() {
        return "concurrent HEAD change".equals(captureCondition) || "concurrent output creation".equals(captureCondition);
    }

    private boolean capturePackIsBeingWritten() throws Exception {
        try (var directories = Files.list(captureParent)) {
            return directories.filter(path -> path.getFileName().toString().startsWith("magrathea-bundle-capture-"))
                    .anyMatch(path -> Files.isRegularFile(path.resolve("source.bundle.lock")));
        }
    }

    @Then("the capture records the exact native HEAD posture, direct refs and verified bundle digest")
    public void verifyCapture() throws Exception {
        require(capture.exit() == 0 && Files.isRegularFile(captureOutput), "Expected a published verified capture");
        var result = JSON.readTree(capture.output());
        var head = result.required("sourceHead");
        require(nullableValue(head.required("symbolicRef")).equals(java.util.Optional.ofNullable(nativeSymbolicHead))
                        && nullableValue(head.required("objectId")).equals(java.util.Optional.ofNullable(nativeHeadObject)),
                "Capture changed the source's exact symbolic or detached HEAD evidence");
        var proof = result.required("payload");
        var entries = new ArrayList<String>();
        for (var item : proof.required("inventory").required("refs")) {
            entries.add(item.required("objectId").asText() + " " + item.required("name").asText());
        }
        var expected = new ArrayList<>(nativeCaptureRefs.lines().toList());
        expected.sort(String::compareTo);
        entries.sort(String::compareTo);
        require(entries.equals(expected) && proof.required("bundleSha256").asText().equals(
                        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(captureOutput)))),
                "Published artifact did not bind the native direct refs and exact digest");
    }

    @Then("the published bundle verifies independently and the private scratch directories are cleaned")
    public void independentlyVerifyCapture() throws Exception {
        var proof = packaged("git-import", "verify-bundle", "--bundle", captureOutput.toString(), "--scratch-dir", scratch.toString());
        require(proof.exit() == 0 && JSON.readTree(proof.output()).equals(JSON.readTree(capture.output()).required("payload")),
                "Standalone verification differs from the published capture receipt");
        verifyCapturePreservation();
    }

    @Then("the capture fails without publishing or replacing an artifact")
    public void verifyCaptureRefusal() throws Exception {
        require(capture.exit() == 4 && capture.output().isEmpty()
                        && capture.error().lines().reduce((first, last) -> last).orElseThrow().equals(
                                "Git source capture unavailable. Check the local repository, new bundle path and verification limits."),
                "Capture did not return a bounded refusal");
        if (captureCondition.equals("pre-existing output") || captureCondition.equals("concurrent output creation")) {
            require(Files.readString(captureOutput).equals("Keep the operator's file\n"), "Capture replaced the operator's file");
        } else {
            require(Files.notExists(captureOutput), "Refused capture created a public bundle");
        }
        if (isCaptureRace()) {
            require(captureRaceObserved, "The test did not observe and inject the concurrent change during native pack creation");
        }
    }

    @Then("source capture preserves the observed Git state and cleans its private scratch directories")
    public void verifyCapturePreservation() throws Exception {
        require(nativeCaptureRefs.equals(git("show-ref", "--head")), "Capture changed the direct native source refs");
        if (detachedLinkedWorktree != null) {
            require(detachedLinkedHead.equals(git("-C", detachedLinkedWorktree.toString(), "rev-parse", "HEAD")),
                    "Capture changed the separate linked worktree HEAD");
        }
        if (nativeSymbolicHead != null) {
            require(nativeSymbolicHead.equals(git("symbolic-ref", "--no-recurse", "HEAD")), "Capture changed native symbolic HEAD");
        } else {
            require(git("for-each-ref", "--include-root-refs", "--format=%(symref)", "HEAD").isEmpty(),
                    "Capture changed the native detached HEAD");
        }
        try (var entries = Files.list(captureParent); var scratchEntries = Files.list(scratch)) {
            require(entries.allMatch(captureOutput::equals) && scratchEntries.toList().equals(List.of(scratch.resolve("unrelated")))
                            && Files.readString(scratch.resolve("unrelated")).equals("Keep the operator's scratch file\n"),
                    "Capture leaked private scratch files or changed the operator's file");
        }
    }

    private static java.util.Optional<String> nullableValue(JsonNode node) {
        return node.isNull() ? java.util.Optional.empty() : java.util.Optional.of(node.asText());
    }

    private JsonNode ref(String name) {
        for (var ref : report.required("refs")) {
            if (name.equals(ref.required("name").asText())) return ref;
        }
        throw new AssertionError("Inventory omitted " + name);
    }

    private String digest() throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(bundle)));
    }

    private CommandResult cli(Path candidate) throws Exception {
        return packaged("git-import", "inspect-bundle", "--bundle", candidate.toString());
    }

    private CommandResult packaged(String... arguments) throws Exception {
        return run(packagedArguments(arguments));
    }

    private List<String> packagedArguments(String... arguments) throws Exception {
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String jar = Path.of("../bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar").toRealPath().toString();
        var command = new ArrayList<>(List.of(java, "-jar", jar));
        command.addAll(List.of(arguments));
        return command;
    }

    private String git(String... arguments) throws Exception {
        var command = new ArrayList<>(List.of("git", "-C", source.toString(), "-c", "user.name=Git fixture",
                "-c", "user.email=fixture@example.test"));
        command.addAll(List.of(arguments));
        var result = run(command);
        require(result.exit() == 0, "Native Git fixture command failed: " + result.error());
        return result.output();
    }

    private CommandResult run(List<String> command) throws Exception {
        var running = start(command);
        try {
            return finish(running);
        } finally {
            if (running.process().isAlive()) running.process().destroyForcibly().waitFor();
        }
    }

    private RunningCommand start(List<String> command) throws Exception {
        Path stdout = Files.createTempFile(work, "stdout-", ".log");
        Path stderr = Files.createTempFile(work, "stderr-", ".log");
        var builder = new ProcessBuilder(command).directory(work.toFile()).redirectOutput(stdout.toFile()).redirectError(stderr.toFile());
        var env = builder.environment();
        env.keySet().removeIf(name -> name.startsWith("GIT_"));
        env.put("GIT_CONFIG_GLOBAL", "/dev/null");
        env.put("GIT_CONFIG_NOSYSTEM", "1");
        env.put("LC_ALL", "C");
        env.put("SPRING_MAIN_WEB_APPLICATION_TYPE", "none");
        var process = builder.start();
        process.getOutputStream().close();
        return new RunningCommand(process, stdout, stderr);
    }

    private static CommandResult finish(RunningCommand running) throws Exception {
        require(running.process().waitFor(35, TimeUnit.SECONDS), "Staged source operation did not terminate");
        return new CommandResult(running.process().exitValue(), Files.readString(running.stdout()).strip(),
                Files.readString(running.stderr()).strip());
    }

    @After("@REQ-GIT-IMPORT-001 or @REQ-GIT-IMPORT-002 or @REQ-GIT-IMPORT-003 or @REQ-GIT-IMPORT-004 or @REQ-GIT-IMPORT-005"
            + " or @REQ-GIT-IMPORT-007 or @REQ-GIT-IMPORT-012 or @REQ-GIT-IMPORT-013")
    public void cleanUp() throws Exception {
        if (work == null) return;
        try (var paths = Files.walk(work)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    private record CommandResult(int exit, String output, String error) {}
    private record RunningCommand(Process process, Path stdout, Path stderr) {}

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
