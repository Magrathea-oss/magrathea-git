package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class PackagedGitBundleBatchSteps {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String REF = "refs/heads/main";
    private static final String CLONE = "urn:magrathea-git:rel:clone-ssh";
    private static final String CHANGE_DEFAULT = "urn:magrathea-git:rel:change-default-branch";
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private final List<Source> sources = new ArrayList<>();
    private Path data;
    private Path work;
    private Path scratch;
    private Path manifest;
    private String manifestBytes;
    private List<String> refsBefore;
    private JsonNode interrupted;
    private Path interruptedPushes;
    private JsonNode inspected;
    private List<String> headsBefore;
    private String localBearer;
    private JsonNode localResult;
    private int revokedDefaultStatus;

    @Given("one packaged no-login installation has sixteen empty destinations and their verified Git bundles")
    public void createSixteen() throws Exception {
        prepare(16, true, System.getenv(PackagedGitBundleTransferSteps.IMPORT_IMAGE_ENV));
    }

    @Given("the manifest destinations use the selected packaged runtime")
    public void verifySelectedRuntime() {
        PackagedGitBundleTransferSteps.requireSelectedRuntime(runtime, System.getenv(PackagedGitBundleTransferSteps.IMPORT_IMAGE_ENV));
    }

    @Given("the packaged no-login installation has three empty destinations and their verified Git bundles")
    public void createThree() throws Exception {
        prepare(3, false, null);
    }

    private void prepare(int count, boolean captureFirstDefault, String image) throws Exception {
        prepare(count, captureFirstDefault, image, false);
    }

    private void prepare(int count, boolean captureFirstDefault, String image, boolean local) throws Exception {
        runtime.prepareInstallation(true, image);
        data = runtime.dataDirectory();
        work = data.getParent();
        scratch = Files.createDirectory(work.resolve("batch-scratch"));
        if (local) {
            runtime.launch("bundle-batch-local", data);
            localBearer = runtime.authenticate();
        } else {
            runtime.launchOpen("bundle-batch", data);
        }
        var groups = get("/api/groups").required("groups");
        String collection = "/api/groups/" + groups.get(0).required("groupId").asText() + "/repositories";
        for (int position = 1; position <= count; position++) {
            String name = "batch-%02d".formatted(position);
            var created = runtime.request(collection, localBearer, UUID.randomUUID().toString(), JSON.writeValueAsString(Map.of("name", name)));
            require(created.statusCode() == 201, "Expected one newly created ready VANILLA destination");
            String detail = created.headers().firstValue("Location").orElseThrow();
            String destination = get(detail).required("_links").required(CLONE).required("href").asText();

            Path repository = Files.createDirectory(work.resolve(name + "-source"));
            boolean restore = captureFirstDefault && position == 1;
            String branch = restore ? "release/batch-default" : "main";
            runtime.git(repository, "init", "--initial-branch=" + branch, "--object-format=sha1");
            Files.writeString(repository.resolve("README.md"), "Native source " + position + " before migration\n");
            runtime.git(repository, "add", "README.md");
            runtime.git(repository, "commit", "-m", "Native baseline " + position);
            String base = runtime.git(repository, "rev-parse", "HEAD");
            runtime.git(repository, "commit", "--allow-empty", "-m", "Native tip " + position);
            String tip = runtime.git(repository, "rev-parse", "HEAD");
            Path bundle = work.resolve(name + ".bundle");
            Path capture = null;
            JsonNode classified;
            if (restore) {
                var captured = parseQuietCli(runtime.workstationCli(List.of("git-import", "capture-source", "--source", repository.toString(),
                        "--bundle", bundle.toString(), "--scratch-dir", scratch.toString()), null));
                capture = Files.writeString(work.resolve(name + ".capture.json"), JSON.writeValueAsString(captured));
                classified = captured.required("payload");
            } else {
                runtime.git(repository, "bundle", "create", bundle.toString(), "--all");
                classified = parseQuietCli(runtime.workstationCli(List.of("git-import", "verify-bundle", "--bundle", bundle.toString(),
                        "--scratch-dir", scratch.toString()), null));
            }
            String digest = classified.required("bundleSha256").asText();
            require(digest.equals(digest(bundle)), "Native bundle digest differs from the packaged verifier");
            sources.add(new Source(repository, bundle, digest, base, tip, "refs/heads/" + branch, detail, destination,
                    capture, runtime.origin().resolve(detail).toString()));
        }
        manifestBytes = JSON.writeValueAsString(sources.stream().map(Source::selection).toList());
        manifest = Files.writeString(work.resolve("native-transfer-manifest.json"), manifestBytes);
        require(observedRefs().stream().allMatch(String::isEmpty), "Expected isolated empty destinations");
    }

    @Given("a packaged no-login manifest selects an unapplied default, matching refs and an empty destination")
    public void prepareInspection() throws Exception {
        prepare(3, true, null);
        for (var source : sources.subList(0, 2)) {
            runtime.git(source.repository(), "push", "--force-with-lease=" + source.ref() + ":", source.destination(),
                    source.tip() + ":" + source.ref());
        }
        refsBefore = observedRefs();
        headsBefore = nativeHeads();
        require(refsBefore.equals(List.of(sources.get(0).advertisement(), sources.get(1).advertisement(), ""))
                        && headsBefore.equals(List.of(REF, REF, REF)),
                "The fixtures must include exact refs, an unapplied symbolic default and an empty destination");
    }

    @When("the operator runs the manifest in read-only mode")
    public void inspect() throws Exception {
        inspected = run(manifest, work.resolve("read-only-batch-pushes"), 0, false, "--preflight-only");
    }

    @Then("the receipt reports the observed ref state and work remaining for each entry in order")
    public void verifyInspection() {
        var entries = inspected.required("entries");
        require("CHECKED".equals(inspected.required("status").asText())
                        && "PREFLIGHT".equals(inspected.required("phase").asText()) && entries.size() == sources.size(),
                "Expected a read-only receipt covering the entire manifest");
        verifyInspectedEntries(entries);
    }

    private void verifyInspectedEntries(JsonNode entries) {
        for (int index = 0; index < entries.size(); index++) {
            var entry = entries.get(index);
            var source = sources.get(index);
            boolean matches = index < 2;
            require(entry.required("entry").asInt() == index + 1
                            && source.destination().equals(entry.required("destination").asText())
                            && source.digest().equals(entry.required("bundleSha256").asText())
                            && (matches ? "COMPLETE" : "READY").equals(entry.required("refStatus").asText())
                            && entry.required("matchingRefs").asInt() == (matches ? 1 : 0)
                            && entry.required("pendingRefs").asInt() == (matches ? 0 : 1)
                            && entry.has("defaultSelection") == (index == 0)
                            && !entry.has("published"),
                    "The receipt must report the native comparison and selected restoration without a write claim");
        }
        var selection = entries.get(0).required("defaultSelection");
        require(REF.equals(selection.required("currentRef").asText()) && selection.required("currentObjectId").isNull()
                        && sources.getFirst().ref().equals(selection.required("targetRef").asText())
                        && sources.getFirst().tip().equals(selection.required("targetObjectId").asText()),
                "The inspection must distinguish the current unborn default from the exact captured target");
    }

    @Then("the read-only command reports the late conflict with the exact native object IDs and retains prior observations")
    public void verifyInspectionConflict() throws Exception {
        Path pushes = work.resolve("blocked-read-only-batch-pushes");
        var result = run(manifest, pushes, 5, false, "--preflight-only");
        verifyBlocked(result, pushes, 2);
        verifyInspectedEntries(result.required("entries"));
    }

    @Then("the inspection makes no native push and preserves all destination refs, symbolic defaults and source bundles")
    public void verifyInspectionPreservation() throws Exception {
        require(countPushes(work.resolve("read-only-batch-pushes")) == 0
                        && countPushes(work.resolve("blocked-read-only-batch-pushes")) == 0
                        && observedRefs().equals(refsBefore) && nativeHeads().equals(headsBefore),
                "Read-only preflight must leave every native destination unchanged");
        verifySources();
    }

    @Given("a packaged LOCAL installation has an empty VANILLA destination and a verified bundle captured from a different default branch")
    public void prepareLocalTransfer() throws Exception {
        prepare(1, true, System.getenv(PackagedGitBundleTransferSteps.IMPORT_IMAGE_ENV), true);
        verifySelectedRuntime();
        refsBefore = observedRefs();
        headsBefore = nativeHeads();
    }

    @When("the operator tries the manifest without LOCAL authorization")
    public void omitLocalAuthorization() throws Exception {
        localResult = run(manifest, work.resolve("missing-authorization-pushes"), 4, false);
    }

    @Then("the preflight fails and no native refs or symbolic HEAD change")
    public void verifyUnauthorizedLocalTransfer() throws Exception {
        require("INCOMPLETE".equals(localResult.required("status").asText())
                        && "PREFLIGHT".equals(localResult.required("phase").asText())
                        && countPushes(work.resolve("missing-authorization-pushes")) == 0,
                "An unauthenticated operation must fail before publication");
        verifyUnchangedLocalDestination();
    }

    @When("the operator chooses an API origin that is different from the manifest destination")
    public void selectOtherOrigin() throws Exception {
        localResult = runLocal("different-origin-pushes", 4, "https://another-installation.invalid");
    }

    @Then("the bearer is withheld and the manifest is refused before any native push")
    public void verifyOtherOriginRefused() throws Exception {
        require(localResult.isNull() && countPushes(work.resolve("different-origin-pushes")) == 0,
                "Reject a mismatched credential origin before planning the manifest");
        verifyUnchangedLocalDestination();
    }

    @When("the operator supplies the LOCAL bearer through stdin and runs read-only preflight for the selected origin")
    public void inspectLocalManifest() throws Exception {
        localResult = runLocal("local-read-only-pushes", 0, runtime.origin().toString(), "--preflight-only");
    }

    @Then("the receipt identifies the exact pending ref and symbolic default without publishing anything")
    public void verifyLocalManifestInspection() throws Exception {
        var entry = localResult.required("entries").get(0);
        var selection = entry.required("defaultSelection");
        var source = sources.getFirst();
        require("CHECKED".equals(localResult.required("status").asText())
                        && "READY".equals(entry.required("refStatus").asText()) && entry.required("pendingRefs").asInt() == 1
                        && REF.equals(selection.required("currentRef").asText()) && selection.required("currentObjectId").isNull()
                        && source.ref().equals(selection.required("targetRef").asText())
                        && source.tip().equals(selection.required("targetObjectId").asText())
                        && countPushes(work.resolve("local-read-only-pushes")) == 0,
                "LOCAL preflight must identify the pending Git work without publishing it");
        verifyUnchangedLocalDestination();
    }

    @When("the operator loses the current repository PUSH grant and submits the previously advertised default selection")
    public void submitRevokedDefaultSelection() throws Exception {
        String settings = get(localBranches()).required("_links").required(CHANGE_DEFAULT).required("href").asText();
        var selection = localResult.required("entries").get(0).required("defaultSelection");
        setLocalPushGrant(false);
        revokedDefaultStatus = runtime.put(settings, localBearer, selection.toString()).statusCode();
    }

    @Then("the LOCAL API refuses the selection and removes the default affordance without changing native Git")
    public void verifyRevokedDefaultSelection() throws Exception {
        require(revokedDefaultStatus == 403 && !get(localBranches()).required("_links").has(CHANGE_DEFAULT),
                "The application must reauthorize a retained default command using current grants");
        verifyUnchangedLocalDestination();
    }

    @When("the operator applies and replays the manifest with the same LOCAL authorization")
    public void applyLocalManifest() throws Exception {
        setLocalPushGrant(true);
        var applied = runLocal("local-apply-pushes", 0, runtime.origin().toString());
        var entry = applied.required("entries").get(0);
        require("COMPLETE".equals(applied.required("status").asText()) && entry.required("published").asInt() == 1
                        && entry.required("defaultBranch").required("changed").asBoolean(),
                "One native ref and the captured default must be published");
        localResult = runLocal("local-replay-pushes", 0, runtime.origin().toString());
    }

    @Then("native Git confirms the captured symbolic HEAD and exact refs and replay sends zero pushes")
    public void verifyLocalManifestResult() throws Exception {
        verifyComplete(localResult, true);
        require(countPushes(work.resolve("local-apply-pushes")) == 1 && countPushes(work.resolve("local-replay-pushes")) == 0,
                "A completed LOCAL resume must observe native Git without another receive-pack");
        verifySources();
    }

    private String localBranches() {
        return sources.getFirst().detail() + "/branches?branchLimit=1";
    }

    private void setLocalPushGrant(boolean present) throws Exception {
        String detail = sources.getFirst().detail();
        String repositoryId = detail.substring(detail.lastIndexOf('/') + 1);
        String sql = present
                ? "INSERT INTO current_repository_permission_grant(principal_id, repository_id, permission) VALUES (?, ?, 'REPOSITORY_PUSH')"
                : "DELETE FROM current_repository_permission_grant WHERE principal_id=? AND repository_id=? AND permission='REPOSITORY_PUSH'";
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("namespace-catalog.sqlite"));
                var statement = connection.prepareStatement(sql)) {
            statement.setString(1, runtime.administratorId());
            statement.setString(2, repositoryId);
            require(statement.executeUpdate() == 1, "The LOCAL fixture must change one direct PUSH grant");
        }
    }

    private void verifyUnchangedLocalDestination() throws Exception {
        require(observedRefs().equals(refsBefore) && nativeHeads().equals(headsBefore),
                "Read-only or refused LOCAL preflight must preserve native Git state");
    }

    private JsonNode runLocal(String traceName, int exit, String origin, String... options) throws Exception {
        var environment = PackagedGitBundleTransferSteps.traceSsh(runtime, work, work.resolve(traceName), false);
        var selection = new ArrayList<>(List.of("--manifest", manifest.toString(), "--local-bearer-origin", origin));
        selection.addAll(List.of(options));
        String output = PackagedGitBundleTransferSteps.runOperator(work, scratch, exit, environment, selection, localBearer + "\n");
        return output.isEmpty() ? JSON.nullNode() : JSON.readTree(output);
    }

    private List<String> nativeHeads() throws Exception {
        var heads = new ArrayList<String>();
        for (var source : sources) {
            String identity = source.detail().substring(source.detail().lastIndexOf('/') + 1);
            String directory = Base64.getUrlEncoder().withoutPadding().encodeToString(identity.getBytes(StandardCharsets.UTF_8));
            heads.add(runtime.git(data.resolve("hosted-repositories").resolve(directory + ".git"), "symbolic-ref", "HEAD"));
        }
        return heads;
    }

    @Then("the first repository exposes the captured default branch through native SSH")
    public void verifyFirstDefault() throws Exception {
        var first = sources.getFirst();
        require(interrupted.required("entries").get(0).required("defaultBranch").required("changed").asBoolean(),
                "The first completed entry must report the default change before the interrupted entry");
        verifyNativeDefault(first);
    }

    @When("the batch command loses SSH access while publishing the second repository")
    public void interrupt() throws Exception {
        interruptedPushes = work.resolve("interrupted-batch-pushes");
        interrupted = run(manifest, interruptedPushes, 4, true);
    }

    @Then("the batch reports the failed entry and only the first repository has its exact Git refs")
    public void verifyPartial() throws Exception {
        require("INCOMPLETE".equals(interrupted.required("status").asText())
                        && "APPLY".equals(interrupted.required("phase").asText())
                        && interrupted.required("failure").required("entry").asInt() == 2
                        && sources.get(1).destination().equals(interrupted.required("failure").required("destination").asText())
                        && interrupted.required("entries").size() == 1
                        && interrupted.required("entries").get(0).required("published").asInt() == 1
                        && countPushes(interruptedPushes) == 2, "The second native failure did not stop the ordered batch");
        refsBefore = observedRefs();
        require(refsBefore.getFirst().equals(sources.getFirst().advertisement())
                        && refsBefore.subList(1, sources.size()).stream().allMatch(String::isEmpty),
                "Only the first independent repository may have received a ref");
    }

    @When("the installation restarts and the operator reruns the same manifest")
    public void restart() throws Exception {
        runtime.stopRuntime();
        runtime.launchOpen("bundle-batch-resumed", data);
        require(observedRefs().equals(refsBefore), "Restart changed the persisted destination refs");
        for (var source : sources) {
            require(source.destination().equals(get(source.detail()).required("_links").required(CLONE).required("href").asText()),
                    "Restart changed a stable destination's advertised route");
        }
    }

    @Then("the batch publishes only the fifteen remaining repositories and verifies every native ref set")
    public void resume() throws Exception {
        Path pushes = work.resolve("resumed-batch-pushes");
        verifyComplete(run(manifest, pushes, 0, false), false);
        require(countPushes(pushes) == 15, "Resume must publish exactly one native ref for each missing repository");
    }

    @Then("replaying the manifest sends zero pushes and preserves all source bundles")
    public void replay() throws Exception {
        Path pushes = work.resolve("replayed-batch-pushes");
        verifyComplete(run(manifest, pushes, 0, false), true);
        require(countPushes(pushes) == 0, "Completed batch replay issued a native push");
        verifySources();
    }

    @When("the operator runs a manifest with duplicate destinations")
    public void tryDuplicate() throws Exception {
        Path path = Files.writeString(work.resolve("duplicate-destination.json"),
                JSON.writeValueAsString(List.of(sources.getFirst().selection(), sources.getFirst().selection())));
        require(run(path, work.resolve("duplicate-batch-pushes"), 4, false).isNull(),
                "Duplicate destinations must not produce a usable batch receipt");
    }

    @Then("the batch refuses the manifest without a native push")
    public void verifyDuplicate() throws Exception {
        require(countPushes(work.resolve("duplicate-batch-pushes")) == 0
                        && observedRefs().stream().allMatch(String::isEmpty),
                "Manifest validation must precede any destination mutation");
    }

    @When("the final destination contains a source ref at a different exact Git object")
    public void divergeFinal() throws Exception {
        var source = sources.getLast();
        runtime.git(source.repository(), "push", "--force-with-lease=" + REF + ":", source.destination(), source.base() + ":" + REF);
        refsBefore = observedRefs();
        require(refsBefore.getLast().equals(source.base() + "\t" + REF), "Expected a real divergent final destination");
    }

    @Then("the valid batch reports the final conflict during preflight without publishing any entry")
    public void verifyBlocked() throws Exception {
        Path pushes = work.resolve("blocked-batch-pushes");
        verifyBlocked(run(manifest, pushes, 5, false), pushes, 0);
    }

    private void verifyBlocked(JsonNode result, Path pushes, int precedingObservations) throws Exception {
        var failed = result.required("failure");
        var conflict = failed.required("conflicts").get(0);
        var source = sources.getLast();
        require("BLOCKED".equals(result.required("status").asText()) && "PREFLIGHT".equals(result.required("phase").asText())
                        && failed.required("entry").asInt() == sources.size() && source.destination().equals(failed.required("destination").asText())
                        && source.ref().equals(conflict.required("name").asText()) && "DIFFERENT_OBJECT".equals(conflict.required("reason").asText())
                        && source.tip().equals(conflict.required("sourceObjectId").asText())
                        && source.base().equals(conflict.required("destinationObjectId").asText())
                        && result.required("entries").size() == precedingObservations && countPushes(pushes) == 0,
                "A conflict in the last entry must block the entire preflight before any native push");
    }

    @Then("all destination refs and source bundles preserve their prior values")
    public void verifyPreservation() throws Exception {
        require(observedRefs().equals(refsBefore), "Blocked preflight changed a destination");
        verifySources();
    }

    private void verifyComplete(JsonNode result, boolean replay) throws Exception {
        var entries = result.required("entries");
        require("COMPLETE".equals(result.required("status").asText()) && "APPLY".equals(result.required("phase").asText())
                        && entries.size() == sources.size(), "Expected a complete ordered receipt for every destination");
        for (int index = 0; index < sources.size(); index++) {
            var source = sources.get(index);
            var entry = entries.get(index);
            require(entry.required("entry").asInt() == index + 1 && source.destination().equals(entry.required("destination").asText())
                            && source.digest().equals(entry.required("bundleSha256").asText())
                            && entry.required("published").asInt() == (index == 0 || replay ? 0 : 1),
                    "A receipt changed the source binding, order or publication count");
            if (source.capture() != null) {
                var head = entry.required("defaultBranch");
                require(source.ref().equals(head.required("ref").asText()) && source.tip().equals(head.required("objectId").asText())
                                && !head.required("changed").asBoolean(), "Completed replay changed or lost the captured default");
                verifyNativeDefault(source);
            }
        }
        require(observedRefs().equals(sources.stream().map(Source::advertisement).toList()),
                "The final direct native ref set differs from its source");
    }

    private void verifyNativeDefault(Source source) throws Exception {
        String seen = runtime.git(work, "ls-remote", "--symref", source.destination(), "HEAD");
        require(seen.lines().toList().equals(List.of("ref: " + source.ref() + "\tHEAD", source.tip() + "\tHEAD")),
                "The native destination did not expose the exact captured default");
    }

    private void verifySources() throws Exception {
        require(Files.readString(manifest).equals(manifestBytes), "The batch changed the manifest");
        for (var source : sources) {
            require(digest(source.bundle()).equals(source.digest()) && source.tip().equals(runtime.git(source.repository(), "rev-parse", source.ref())),
                    "The batch changed a staged bundle or original source ref");
        }
    }

    private JsonNode run(Path selected, Path trace, int exit, boolean interrupt, String... options) throws Exception {
        var environment = PackagedGitBundleTransferSteps.traceSsh(runtime, work, trace, interrupt);
        var selection = new ArrayList<>(List.of("--manifest", selected.toString()));
        selection.addAll(List.of(options));
        String result = PackagedGitBundleTransferSteps.runOperator(work, scratch, exit, environment, selection);
        return result.isEmpty() ? JSON.nullNode() : JSON.readTree(result);
    }

    private List<String> observedRefs() throws Exception {
        var actual = new ArrayList<String>();
        for (var source : sources) actual.add(runtime.git(work, "ls-remote", "--refs", source.destination()));
        return actual;
    }

    private JsonNode get(String resource) throws Exception {
        var response = runtime.request(resource, localBearer, null, null);
        require(response.statusCode() == 200, "Expected an admitted catalog resource");
        return JSON.readTree(response.body());
    }

    private static String digest(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }

    private static JsonNode parseQuietCli(String output) {
        return JSON.readTree(output.lines().filter(line -> line.startsWith("{")).findFirst().orElseThrow());
    }

    private static int countPushes(Path path) throws Exception {
        return Files.exists(path) ? Files.readAllLines(path).size() : 0;
    }

    @After("@REQ-GIT-IMPORT-010 or @REQ-GIT-IMPORT-011 or @REQ-GIT-IMPORT-015 or @REQ-GIT-IMPORT-016")
    public void cleanUp() throws Exception {
        runtime.cleanUp();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Source(Path repository, Path bundle, String digest, String base, String tip, String ref, String detail,
            String destination, Path capture, String repositoryApi) {
        Map<String, String> selection() {
            var value = new LinkedHashMap<>(Map.of("bundle", bundle.getFileName().toString(), "bundleSha256", digest,
                    "destination", destination));
            if (capture != null) {
                value.put("captureReceipt", capture.getFileName().toString());
                value.put("repositoryApi", repositoryApi);
            }
            return value;
        }

        String advertisement() { return tip + "\t" + ref; }
    }
}
