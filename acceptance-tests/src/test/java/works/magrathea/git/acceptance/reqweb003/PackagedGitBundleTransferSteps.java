package works.magrathea.git.acceptance.reqweb003;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.OutputStream;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class PackagedGitBundleTransferSteps {
    static final String IMPORT_IMAGE_ENV = "MAGRATHEA_GIT_IMPORT_TEST_IMAGE";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String CREATE = "{\"name\":\"external-import\"}";
    private static final String CURRENT_DEFAULT = "refs/heads/main";
    private static final String TOPIC = "refs/heads/topic";
    private static final String HEAD_SUFFIX_TAG = "refs/tags/release/HEAD";
    private static final String README = "# <strong>Original external repository</strong>\n";
    private static final int PAYLOAD_BYTES = 128 * 1024 * 1024;
    private final PackagedLocalRecoverySteps runtime = new PackagedLocalRecoverySteps();
    private Path data;
    private Path work;
    private Path original;
    private Path staged;
    private Path bundle;
    private Path captureReceipt;
    private Path selectedCapture;
    private String selectedApi;
    private String bundleDigest;
    private Map<String, String> expectedRefs;
    private String sourceDefault;
    private String repoId;
    private String collection;
    private String creationReceipt;
    private String creationKey;
    private String cloneUrl;
    private String policyRefs;
    private Map<String, String> retainedRefs;
    private String retainedObjects;
    private Path pushLog;
    private OperatorExecution stalledExecution;
    private ReqWeb003CdpBrowser browser;
    private String destinationImage;

    @Before("@REQ-GIT-IMPORT-006")
    public void selectDestinationImage() {
        destinationImage = System.getenv(IMPORT_IMAGE_ENV);
    }

    @Given("a verified standalone bundle has divergent branches, a direct annotated tag ending in HEAD and a notes ref")
    public void prepareSource() throws Exception {
        runtime.prepareInstallation(true, destinationImage);
        data = runtime.dataDirectory();
        work = data.getParent();
        original = Files.createDirectory(work.resolve("git-import-source"));
        runtime.git(original, "init", "--object-format=sha1", "--initial-branch=release/stable");
        Files.writeString(original.resolve("README.md"), "Initial external snapshot\n");
        runtime.git(original, "add", "README.md");
        runtime.git(original, "commit", "-m", "Initial source history");
        runtime.git(original, "branch", "topic");
        Files.writeString(original.resolve("README.md"), README);
        writePayload(original.resolve("payload.bin"));
        runtime.git(original, "add", "README.md", "payload.bin");
        runtime.git(original, "commit", "-m", "External release");
        runtime.git(original, "tag", "-a", "release/HEAD", "-m", "Preserve this tag object");
        runtime.git(original, "notes", "add", "-m", "Preserve this notes ref");
        runtime.git(original, "switch", "topic");
        Files.writeString(original.resolve("topic.txt"), "Independent work\n");
        runtime.git(original, "add", "topic.txt");
        runtime.git(original, "commit", "-m", "Divergent topic");
        runtime.git(original, "switch", "release/stable");
        sourceDefault = runtime.git(original, "symbolic-ref", "HEAD");
        expectedRefs = localRefs(original);
        require(expectedRefs.keySet().equals(Set.of(sourceDefault, TOPIC, HEAD_SUFFIX_TAG, "refs/notes/commits"))
                        && expectedRefs.values().stream().distinct().count() == 4,
                "The source must contain distinct branch, tag and notes objects");
        bundle = work.resolve("verified-source.bundle");
        Path scratch = Files.createDirectory(work.resolve("bundle-verification"));
        String result = runtime.workstationCli(List.of("git-import", "capture-source", "--source", original.toString(),
                "--bundle", bundle.toString(), "--scratch-dir", scratch.toString()), null);
        require(Files.size(bundle) > PAYLOAD_BYTES, "The source payload must exercise a large native pack");
        bundleDigest = digest(bundle);
        var captured = cliJson(result);
        captureReceipt = Files.writeString(work.resolve("source-capture.json"), JSON.writeValueAsString(captured));
        var proof = captured.required("payload");
        require(bundleDigest.equals(proof.required("bundleSha256").asText())
                        && proof.required("advertisedObjectsChecked").asInt() == 4
                        && sourceDefault.equals(captured.required("sourceHead").required("symbolicRef").asText()),
                "The packaged verification must prove the selected transfer file");
        staged = work.resolve("external-stage.git");
        stageBundle(staged);
        policyRefs = runtime.git(data.resolve("governance.git"), "for-each-ref", "--format=%(refname) %(objectname)");
        require(!policyRefs.isBlank(), "The installation fixture needs private Governance Git authority");
    }

    @Given("the packaged no-login development installation creates an empty VANILLA repository")
    public void createEmptyDestination() throws Exception {
        runtime.launchOpen("external-import-initial", data);
        var groups = read("/api/groups").required("groups");
        require(groups.size() == 1 && "development".equals(groups.get(0).required("slug").asText()), "Expected the fixture namespace");
        collection = "/api/groups/" + groups.get(0).required("groupId").asText() + "/repositories";
        creationKey = UUID.randomUUID().toString();
        var response = create();
        creationReceipt = response.body();
        var repository = JSON.readTree(creationReceipt);
        repoId = UUID.fromString(repository.required("repositoryId").asText()).toString();
        require("READY".equals(repository.required("repositoryState").asText()) && "VANILLA".equals(repository.required("repositoryKind").asText())
                        && response.headers().firstValue("Location").orElseThrow().equals(detailPath()), "Expected a fresh ready destination");
        cloneUrl = advertisedCloneUrl();
        require(remoteRefs().isEmpty(), "The destination already contains refs");
    }

    @Given("the import destination uses the selected packaged runtime")
    public void verifySelectedRuntime() {
        requireSelectedRuntime(runtime, destinationImage);
    }

    static void requireSelectedRuntime(PackagedLocalRecoverySteps runtime, String image) {
        boolean selectedImage = image != null;
        require(selectedImage == runtime.verifiedContainerGeneration()
                        && (selectedImage ? "https" : "http").equals(runtime.origin().getScheme()),
                "The destination did not use the selected packaged runtime");
    }

    @When("the native client attempts a multi-ref mirror push and then publishes the source default alone")
    public void transferFirstRef() throws Exception {
        runtime.git(staged, 1, "push", "--mirror", cloneUrl);
        require(remoteRefs().isEmpty()
                        && runtime.git(hosted(), "cat-file", "--batch-all-objects", "--batch-check=%(objectname)").isEmpty(),
                "A rejected multi-ref command advanced destination refs or stored objects");
        publishAbsent(sourceDefault, expectedRefs.get(sourceDefault));
    }

    @Then("only the first individually published ref exists under the destination UUID")
    public void verifyPartialTransfer() throws Exception {
        var partial = Map.of(sourceDefault, expectedRefs.get(sourceDefault));
        require(partial.equals(remoteRefs()) && partial.equals(localRefs(hosted()))
                        && CURRENT_DEFAULT.equals(runtime.git(hosted(), "symbolic-ref", "HEAD")),
                "Single-ref transfer did not preserve the current destination state");
    }

    @When("the destination restarts and the operator resumes the import from the same bundle")
    public void resumeTransfer() throws Exception {
        runtime.stopRuntime();
        runtime.launchOpen("external-import-resumed", data);
        require(cloneUrl.equals(advertisedCloneUrl()), "The reopened repository changed its advertised SSH identity");
        staged = work.resolve("external-resumed.git");
        stageBundle(staged);
        verifyPartialTransfer();
    }

    @Then("an expected-absent push cannot overwrite the existing destination ref")
    public void rejectStaleRef() throws Exception {
        runtime.git(staged, 1, "push", "--force-with-lease=" + sourceDefault + ":", cloneUrl,
                expectedRefs.get(TOPIC) + ":" + sourceDefault);
        verifyPartialTransfer();
    }

    @Then("the operator command publishes the missing refs and restores the captured symbolic default through the advertised settings link")
    public void completeTransfer() throws Exception {
        retainedRefs = Map.of(sourceDefault, expectedRefs.get(sourceDefault));
        Path pushes = work.resolve("resumed-pushes");
        var receipt = JSON.readTree(runOperator(0, traceSsh(pushes, false), captureReceipt, runtime.origin().resolve(detailPath()).toString()));
        var restored = receipt.required("defaultBranch");
        require(sourceDefault.equals(restored.required("ref").asText())
                        && expectedRefs.get(sourceDefault).equals(restored.required("objectId").asText())
                        && restored.required("changed").asBoolean(), "The command must verify the exact restored symbolic default");
        verifyOperatorCompletion(receipt, pushes);
        runtime.stopRuntime();
        runtime.launchOpen("external-import-complete", data);
    }

    @When("the operator command loses SSH access on its second native push")
    public void interruptOperator() throws Exception {
        pushLog = work.resolve("interrupted-pushes");
        var result = runOperator(4, traceSsh(pushLog, true));
        require(result.isEmpty(), "A failed native push must withhold the completion receipt");
    }

    @Then("only the first accepted ref persists and the command stops sending refs")
    public void verifyOperatorInterruption() throws Exception {
        retainedRefs = remoteRefs();
        require(Files.readAllLines(pushLog).size() == 2 && retainedRefs.size() == 1
                        && expectedRefs.entrySet().containsAll(retainedRefs.entrySet()) && localRefs(hosted()).equals(retainedRefs),
                "The command must stop after the failed push and preserve the first exact native publication");
    }

    @When("the operator's second native push stalls after the destination accepts its ref")
    public void stallNativePush() throws Exception {
        pushLog = work.resolve("stalled-pushes");
        Path acceptance = work.resolve("accepted-before-timeout");
        var environment = traceSsh(pushLog, false);
        environment.put("IMPORT_TEST_STALL_AFTER_ACCEPTANCE", acceptance.toString());
        Path launcher = Files.writeString(work.resolve("short-push-deadline.py"), """
                import importlib.util
                import sys
                spec = importlib.util.spec_from_file_location("operator_transfer", sys.argv.pop(1))
                operator = importlib.util.module_from_spec(spec)
                spec.loader.exec_module(operator)
                original = operator.push_absent
                attempts = 0

                def push_with_deadline(*args, **kwargs):
                    global attempts
                    attempts += 1
                    if attempts != 2:
                        return original(*args, **kwargs)
                    configured = operator.GIT_TIMEOUT
                    try:
                        operator.GIT_TIMEOUT = 5
                        return original(*args, **kwargs)
                    finally:
                        operator.GIT_TIMEOUT = configured

                operator.push_absent = push_with_deadline
                raise SystemExit(operator.main())
                """);
        stalledExecution = runOperatorProcess(work, work.resolve("bundle-verification"), 4, environment,
                List.of("--bundle", bundle.toString(), "--bundle-sha256", bundleDigest, "--destination", cloneUrl),
                null, List.of(launcher.toString()));
        require(Files.exists(acceptance), "The second native receive-pack must complete before the client deadline");
    }

    @Then("the operator reports the native push timeout and the two accepted refs remain exact")
    public void verifyNativePushTimeout() throws Exception {
        retainedRefs = remoteRefs();
        require(Files.readAllLines(pushLog).size() == 2 && retainedRefs.size() == 2
                        && expectedRefs.entrySet().containsAll(retainedRefs.entrySet()) && localRefs(hosted()).equals(retainedRefs),
                "The operator must stop sending refs and both server-accepted refs must remain exact");
        require(stalledExecution.output().isEmpty()
                        && stalledExecution.error().equals("Native Git push timed out. Rerun the transfer to observe what remains."),
                "Expected an exact native push timeout diagnostic, received " + stalledExecution.error());
    }

    @When("the destination restarts and the operator reruns the command with the same bundle")
    public void restartAfterOperatorFailure() throws Exception {
        runtime.stopRuntime();
        runtime.launchOpen("resumed-operator-import", data);
        require(cloneUrl.equals(advertisedCloneUrl()) && remoteRefs().equals(retainedRefs),
                "Restart must preserve the SSH destination and its partial ref set");
    }

    @Then("the command publishes only the remaining refs and verifies the completed native ref set")
    public void verifyOperatorCompletion() throws Exception {
        Path resumedPushes = work.resolve("resumed-pushes");
        var result = JSON.readTree(runOperator(0, traceSsh(resumedPushes, false)));
        verifyOperatorCompletion(result, resumedPushes);
    }

    private void verifyOperatorCompletion(JsonNode result, Path resumedPushes) throws Exception {
        var missing = new TreeMap<>(expectedRefs);
        missing.keySet().removeAll(retainedRefs.keySet());
        require("COMPLETE".equals(result.required("status").asText()) && bundleDigest.equals(result.required("bundleSha256").asText())
                        && receiptRefs(result.required("published")).equals(missing)
                        && receiptRefs(result.required("matching")).equals(expectedRefs)
                        && Files.readAllLines(resumedPushes).size() == missing.size()
                        && remoteRefs().equals(expectedRefs) && localRefs(hosted()).equals(expectedRefs),
                "The operator must upload exactly the missing refs and verify their direct remote object IDs");
    }

    @When("^the operator selects (.+) for default restoration$")
    public void selectUnrelatedRestoration(String choice) throws Exception {
        selectedCapture = captureReceipt;
        selectedApi = runtime.origin().resolve(detailPath()).toString();
        if (choice.equals("a different repository API")) {
            var other = runtime.request(collection, null, UUID.randomUUID().toString(), "{\"name\":\"unrelated-default\"}");
            require(other.statusCode() == 201, "Expected a separate published catalog identity");
            selectedApi = runtime.origin().resolve(other.headers().firstValue("Location").orElseThrow()).toString();
        } else if (choice.equals("a receipt for a different bundle digest")) {
            var changed = JSON.readTree(Files.readString(captureReceipt)).deepCopy();
            ((tools.jackson.databind.node.ObjectNode) changed.required("payload")).put("bundleSha256", "0".repeat(64));
            selectedCapture = Files.writeString(work.resolve("different-capture.json"), JSON.writeValueAsString(changed));
        } else {
            throw new AssertionError("Unexpected restoration fixture");
        }
    }

    @Then("the operator command refuses the selected default restoration before sending a native push")
    public void requireEarlyRefusal() throws Exception {
        Path pushes = work.resolve("refused-restoration-pushes");
        String result = runOperator(4, traceSsh(pushes, false), selectedCapture, selectedApi);
        require(result.isEmpty() && Files.notExists(pushes), "Mismatched cutover evidence reached native publication");
    }

    @Then("the selected repository retains its original symbolic HEAD and has no published refs")
    public void verifyUnchangedDefault() throws Exception {
        require(remoteRefs().isEmpty() && localRefs(hosted()).isEmpty()
                        && CURRENT_DEFAULT.equals(runtime.git(hosted(), "symbolic-ref", "HEAD")),
                "Refused restoration changed the selected native destination");
    }

    @Then("rerunning the complete transfer records no new pushes")
    public void verifyOperatorReplay() throws Exception {
        Path replayPushes = work.resolve("replay-pushes");
        var result = JSON.readTree(runOperator(0, traceSsh(replayPushes, false)));
        require("COMPLETE".equals(result.required("status").asText()) && result.required("published").isEmpty()
                        && receiptRefs(result.required("matching")).equals(expectedRefs) && Files.notExists(replayPushes),
                "A completed native destination must not receive more pushes");
    }

    @When("the destination already contains a source branch name at a different exact Git object")
    public void makeDivergentDestination() throws Exception {
        publishAbsent(sourceDefault, expectedRefs.get(TOPIC));
        retainedRefs = remoteRefs();
        retainedObjects = hostedObjects();
        require(retainedRefs.equals(Map.of(sourceDefault, expectedRefs.get(TOPIC))), "Expected a divergent native source branch");
    }

    @Then("the operator command reports the conflict and sends no native push")
    public void verifyOperatorBlock() throws Exception {
        pushLog = work.resolve("blocked-pushes");
        var result = JSON.readTree(runOperator(5, traceSsh(pushLog, false)));
        var conflicts = result.required("conflicts");
        require("BLOCKED".equals(result.required("status").asText()) && result.required("published").isEmpty()
                        && conflicts.size() == 1 && sourceDefault.equals(conflicts.get(0).required("name").asText())
                        && expectedRefs.get(sourceDefault).equals(conflicts.get(0).required("sourceObjectId").asText())
                        && retainedRefs.get(sourceDefault).equals(conflicts.get(0).required("destinationObjectId").asText())
                        && Files.notExists(pushLog), "A divergent ref must block the command before Git requests write access");
    }

    @Then("the destination refs and stored Git objects preserve their exact prior state")
    public void verifyBlockedDestination() throws Exception {
        require(remoteRefs().equals(retainedRefs) && localRefs(hosted()).equals(retainedRefs)
                        && hostedObjects().equals(retainedObjects) && digest(bundle).equals(bundleDigest),
                "Blocked transfer changed the existing destination or bundle");
    }

    private String hostedObjects() throws Exception {
        return runtime.git(hosted(), "cat-file", "--batch-all-objects", "--batch-check=%(objectname)");
    }

    private static Map<String, String> receiptRefs(JsonNode entries) {
        var refs = new TreeMap<String, String>();
        for (var entry : entries) {
            require(refs.put(entry.required("name").asText(), entry.required("objectId").asText()) == null,
                    "A ref was repeated in the transfer receipt");
        }
        return refs;
    }

    private Map<String, String> traceSsh(Path pushes, boolean interrupt) throws Exception {
        return traceSsh(runtime, work, pushes, interrupt);
    }

    static Map<String, String> traceSsh(PackagedLocalRecoverySteps runtime, Path work, Path pushes, boolean interrupt)
            throws Exception {
        Path trace = work.resolve("trace-import-ssh.py");
        Files.writeString(trace, """
                import os, shlex, subprocess, sys, time
                from pathlib import Path
                arguments = sys.argv[1:]
                command = shlex.split(os.environ['IMPORT_TEST_BASE_SSH']) + arguments
                if arguments[-1].startswith('git-receive-pack '):
                    log = Path(os.environ['IMPORT_TEST_PUSH_LOG'])
                    with log.open('a') as stream:
                        stream.write('receive-pack\\n')
                    if len(log.read_text().splitlines()) == 2:
                        if os.environ['IMPORT_TEST_INTERRUPTED'] == 'yes':
                            sys.exit(255)
                        if marker := os.environ.get('IMPORT_TEST_STALL_AFTER_ACCEPTANCE'):
                            result = subprocess.run(command)
                            if result.returncode == 0:
                                Path(marker).touch()
                                time.sleep(30)
                            sys.exit(result.returncode)
                os.execvp(command[0], command)
                """);
        var environment = new LinkedHashMap<>(runtime.gitEnvironment());
        runtime.workstationCertificate().ifPresent(certificate -> environment.put("SSL_CERT_FILE", certificate.toString()));
        environment.put("IMPORT_TEST_BASE_SSH", environment.get("GIT_SSH_COMMAND"));
        environment.put("IMPORT_TEST_PUSH_LOG", pushes.toString());
        environment.put("IMPORT_TEST_INTERRUPTED", interrupt ? "yes" : "no");
        environment.put("GIT_SSH_COMMAND", "python3 '" + trace + "'");
        environment.put("GIT_SSH_VARIANT", "ssh");
        return environment;
    }

    private String runOperator(int expectedExit, Map<String, String> environment) throws Exception {
        return runOperator(expectedExit, environment, null, null);
    }

    private String runOperator(int expectedExit, Map<String, String> environment, Path receipt, String repositoryApi) throws Exception {
        var selection = new java.util.ArrayList<>(List.of("--bundle", bundle.toString(), "--bundle-sha256", bundleDigest,
                "--destination", cloneUrl));
        if (receipt != null) selection.addAll(List.of("--capture-receipt", receipt.toString(), "--repository-api", repositoryApi));
        return runOperator(work, work.resolve("bundle-verification"), expectedExit, environment, selection);
    }

    static String runOperator(Path work, Path scratch, int expectedExit, Map<String, String> environment, List<String> selection)
            throws Exception {
        return runOperator(work, scratch, expectedExit, environment, selection, null);
    }

    static String runOperator(Path work, Path scratch, int expectedExit, Map<String, String> environment,
            List<String> selection, String input) throws Exception {
        return runOperatorProcess(work, scratch, expectedExit, environment, selection, input, List.of()).output();
    }

    private record OperatorExecution(String output, String error) {}

    private static OperatorExecution runOperatorProcess(Path work, Path scratch, int expectedExit,
            Map<String, String> environment, List<String> selection, String input, List<String> launcher) throws Exception {
        Path script = Path.of("../scripts/transfer-git-bundle.py").toAbsolutePath().normalize();
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        Path jar = Path.of("../bootstrap-application/target/bootstrap-application-0.1.0-SNAPSHOT-executable.jar").toRealPath();
        Path stdout = Files.createTempFile(work, "operator-stdout", ".log");
        Path stderr = Files.createTempFile(work, "operator-stderr", ".log");
        var command = new java.util.ArrayList<>(List.of("python3"));
        command.addAll(launcher);
        command.addAll(List.of(script.toString(), "--java", java.toString(), "--jar", jar.toString(),
                "--scratch-dir", scratch.toString()));
        command.addAll(selection);
        var builder = new ProcessBuilder(command)
                .directory(work.toFile()).redirectOutput(stdout.toFile()).redirectError(stderr.toFile());
        builder.environment().putAll(environment);
        var child = builder.start();
        try {
            try (var stdin = child.getOutputStream()) {
                if (input != null) stdin.write(input.getBytes(StandardCharsets.UTF_8));
            }
            require(child.waitFor(180, TimeUnit.SECONDS), "The operator command did not finish");
            require(child.exitValue() == expectedExit,
                    "Unexpected operator exit " + child.exitValue() + ": " + Files.readString(stderr));
            try (var entries = Files.list(scratch)) {
                require(entries.findAny().isEmpty(), "The command leaked its private scratch data");
            }
            String output = Files.readString(stdout).strip();
            String error = Files.readString(stderr).strip();
            if (input != null) {
                require(!output.contains(input.strip()) && !error.contains(input.strip()),
                        "The operator output must not disclose its credential");
            }
            return new OperatorExecution(output, error);
        } finally {
            if (child.isAlive()) {
                child.descendants().forEach(ProcessHandle::destroyForcibly);
                child.destroyForcibly();
            }
        }
    }

    @Then("a fresh native clone and the no-login browser read the exact original Git history")
    public void verifyNativeAndBrowser() throws Exception {
        String head = runtime.git(staged, "ls-remote", "--symref", cloneUrl, "HEAD");
        require(head.lines().filter(line -> line.endsWith("\tHEAD")).toList()
                        .equals(List.of("ref: " + sourceDefault + "\tHEAD", expectedRefs.get(sourceDefault) + "\tHEAD"))
                        && head.lines().anyMatch(line -> line.equals(expectedRefs.get(HEAD_SUFFIX_TAG) + "\t" + HEAD_SUFFIX_TAG)),
                "SSH did not advertise the source's exact symbolic default after restart");
        Path fetched = work.resolve("external-received.git");
        runtime.git(work, "clone", "--mirror", "--", cloneUrl, fetched.toString());
        runtime.git(fetched, "fsck", "--full", "--strict");
        require(expectedRefs.equals(localRefs(fetched)) && reachableObjects(original).equals(reachableObjects(fetched)),
                "Fresh clone changed a direct ref or reachable native object");
        browser = runtime.launchBrowser();
        browser.navigate(runtime.origin() + "/#/repositories/" + repoId + "/code");
        browser.waitForExpression("!!document.querySelector('[data-latest-commit=\"" + expectedRefs.get(sourceDefault)
                + "\"]') && !!document.querySelector('.repository-readme-content')", "the original native Git snapshot");
        require(README.equals(browser.evaluate("document.querySelector('.repository-readme-content').textContent"))
                        && browser.requests().stream().filter(request -> request.pathAndQuery().startsWith("/api/"))
                                .noneMatch(ReqWeb003CdpBrowser.BrowserRequest::authorizationPresent),
                "Development Code did not show the exact original README without a bearer");
    }

    @Then("the original bundle, destination identity and private Governance Git authority are preserved")
    public void verifySeparation() throws Exception {
        var replay = create();
        require(bundleDigest.equals(digest(bundle)) && expectedRefs.equals(localRefs(original))
                        && creationReceipt.equals(replay.body()) && replay.headers().firstValue("Location").orElseThrow().equals(detailPath())
                        && cloneUrl.equals(advertisedCloneUrl())
                        && policyRefs.equals(runtime.git(data.resolve("governance.git"), "for-each-ref", "--format=%(refname) %(objectname)")),
                "Transfer changed the original bundle, destination identity or private authority");
    }

    private void stageBundle(Path destination) throws Exception {
        require(bundleDigest.equals(digest(bundle)), "The staged bundle changed after verification");
        runtime.git(work, "clone", "--mirror", "--", bundle.toString(), destination.toString());
        require(expectedRefs.equals(localRefs(destination)), "The staged mirror differs from the source refs");
    }

    private static JsonNode cliJson(String output) {
        return JSON.readTree(output.lines().filter(line -> !line.startsWith("Picked up JAVA_TOOL_OPTIONS:"))
                .collect(Collectors.joining("\n")));
    }

    private void publishAbsent(String ref, String objectId) throws Exception {
        runtime.git(staged, "push", "--force-with-lease=" + ref + ":", cloneUrl, objectId + ":" + ref);
    }

    private Path hosted() {
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(repoId.getBytes(StandardCharsets.US_ASCII));
        return data.resolve("hosted-repositories").resolve(encoded + ".git");
    }

    private Map<String, String> localRefs(Path directory) throws Exception {
        return runtime.git(directory, "for-each-ref", "--format=%(refname) %(objectname)").lines()
                .map(line -> line.split(" ", 2)).collect(Collectors.toMap(parts -> parts[0], parts -> parts[1], (a, b) -> a, TreeMap::new));
    }

    private Map<String, String> remoteRefs() throws Exception {
        return runtime.git(staged, "ls-remote", "--refs", cloneUrl).lines().map(line -> line.split("\t", 2))
                .collect(Collectors.toMap(parts -> parts[1], parts -> parts[0]));
    }

    private Set<String> reachableObjects(Path directory) throws Exception {
        return runtime.git(directory, "rev-list", "--objects", "--no-object-names", "--all").lines().collect(Collectors.toSet());
    }

    private JsonNode read(String path) throws Exception {
        var response = runtime.request(path, null, null, null);
        require(response.statusCode() == 200, "Expected a live no-login resource " + path);
        return JSON.readTree(response.body());
    }

    private HttpResponse<String> create() throws Exception {
        var response = runtime.request(collection, null, creationKey, CREATE);
        require(response.statusCode() == 201, "Expected the exact ready shell creation response");
        return response;
    }

    private String advertisedCloneUrl() throws Exception {
        return read(detailPath()).required("_links").required("urn:magrathea-git:rel:clone-ssh").required("href").asText();
    }

    private String detailPath() { return "/api/repositories/" + repoId; }

    private static String digest(Path path) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        try (var input = new DigestInputStream(Files.newInputStream(path), digest)) {
            input.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void writePayload(Path path) throws Exception {
        var random = new Random(1);
        byte[] block = new byte[64 * 1024];
        try (var output = Files.newOutputStream(path)) {
            for (int written = 0; written < PAYLOAD_BYTES; written += block.length) {
                random.nextBytes(block);
                output.write(block);
            }
        }
    }

    @After("@REQ-GIT-IMPORT-006 or @REQ-GIT-IMPORT-008 or @REQ-GIT-IMPORT-009 or @REQ-GIT-IMPORT-014 or @REQ-GIT-IMPORT-017")
    public void close() throws Exception {
        try {
            if (browser != null) browser.close();
        } finally {
            runtime.cleanUp();
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
