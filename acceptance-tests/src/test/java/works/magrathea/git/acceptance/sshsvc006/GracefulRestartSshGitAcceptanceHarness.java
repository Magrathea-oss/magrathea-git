package works.magrathea.git.acceptance.sshsvc006;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.bootstrap.ProductionSshGitServer;
import works.magrathea.git.bootstrap.SshGitProvisionCommand;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;

/** External Git/OpenSSH and genuine child-JVM lifecycle harness for REQ-SSH-SVC-006. */
final class GracefulRestartSshGitAcceptanceHarness implements AutoCloseable {

    private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration CHILD_START_TIMEOUT = Duration.ofSeconds(25);
    private static final Duration CHILD_STOP_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration EVIDENCE_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration SOCKET_TIMEOUT = Duration.ofMillis(500);
    private static final Pattern PROVISIONED_REPOSITORY = Pattern.compile(
            "Repository provisioned: ([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                    + "[0-9a-f]{4}-[0-9a-f]{12})\\R?");
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final String PRINCIPAL = "alice";
    private static final String README = "README.md";
    private static final String FIRST_CONTENT =
            "# Road Runner\n\nProvisioned through restricted SSH.\n";
    private static final String SECOND_CONTENT = FIRST_CONTENT
            + "\nExtended before graceful restart.\n";
    private static final String THIRD_CONTENT = SECOND_CONTENT
            + "\nVerified after graceful restart.\n";

    private final Path scenarioRoot;
    private final Path dataDirectory;
    private final Path clientsDirectory;
    private final Path clientHome;
    private final Path clientPrivateKey;
    private final Path clientPublicKey;
    private final Path hostPrivateKey;
    private final Path hostPublicKey;
    private final Path knownHosts;
    private final Path retainedWorkspace;
    private final Path postRestartWorkspace;
    private final List<NetworkInvocation> networkInvocations = new ArrayList<>();
    private final List<LaunchedProcess> launchedProcesses = new ArrayList<>();

    private String canonicalRepositoryPath;
    private UUID repositoryId;
    private String bindHost;
    private int bindPort;
    private String advertisedHost;
    private int advertisedPort;
    private String advertisedUri;
    private String gitSshCommand;
    private String childClasspath;
    private String childClasspathHash;
    private String configurationFingerprint;
    private LaunchedProcess activeProcess;
    private ApplicationProcessEvidence firstProcessEvidence;
    private PersistentState capturedState;
    private String firstCommitId;
    private String secondCommitId;
    private String restartCommitId;
    private String restartPushOutput;
    private String retainedPullOutput;

    GracefulRestartSshGitAcceptanceHarness() throws IOException {
        Path target = Path.of("target").toAbsolutePath().normalize();
        Files.createDirectories(target);
        scenarioRoot = Files.createTempDirectory(target, "req-ssh-svc-006-");
        Files.setPosixFilePermissions(scenarioRoot, OWNER_DIRECTORY_PERMISSIONS);
        dataDirectory = scenarioRoot.resolve("installation-data");
        clientsDirectory = scenarioRoot.resolve("clients");
        clientHome = clientsDirectory.resolve("home");
        clientPrivateKey = clientsDirectory.resolve("alice-ed25519");
        clientPublicKey = clientsDirectory.resolve("alice-ed25519.pub");
        hostPrivateKey = dataDirectory.resolve("ssh-host-ed25519");
        hostPublicKey = dataDirectory.resolve("ssh-host-ed25519.pub");
        knownHosts = clientsDirectory.resolve("known_hosts");
        retainedWorkspace = clientsDirectory.resolve("retained-before-restart");
        postRestartWorkspace = clientsDirectory.resolve("clone-after-restart");
    }

    void configureApplication(String bindAddress, String advertisedAddress) throws IOException {
        HostAndPort bind = HostAndPort.parse(bindAddress);
        HostAndPort advertised = HostAndPort.parse(advertisedAddress);
        requireEquals("127.0.0.1", bind.host(), "Restricted SSH bind host");
        requireEquals(29418, bind.port(), "Restricted SSH bind port");
        requireEquals(bind, advertised, "Bind and advertised addresses");
        bindHost = bind.host();
        bindPort = bind.port();
        advertisedHost = advertised.host();
        advertisedPort = advertised.port();
        requirePortAvailableForBind();
    }

    void serveUngovernedRepository(String repositoryPath) throws Exception {
        canonicalRepositoryPath = requireText(repositoryPath, "canonical repository path");
        require(bindHost != null, "SSH endpoint must be configured before provisioning");
        Files.createDirectory(dataDirectory);
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        Files.createDirectory(clientsDirectory);
        Files.setPosixFilePermissions(clientsDirectory, OWNER_DIRECTORY_PERMISSIONS);
        Files.createDirectory(clientHome);
        Files.setPosixFilePermissions(clientHome, OWNER_DIRECTORY_PERMISSIONS);

        requireSuccess(runProcess(
                scenarioRoot,
                Map.of(),
                COMMAND_TIMEOUT,
                List.of(
                        "ssh-keygen", "-q", "-t", "ed25519", "-N", "",
                        "-C", PRINCIPAL, "-f", clientPrivateKey.toString())),
                "OpenSSH client-key generation");
        Files.setPosixFilePermissions(clientPrivateKey, OWNER_FILE_PERMISSIONS);
        Files.setPosixFilePermissions(clientPublicKey, OWNER_FILE_PERMISSIONS);

        ByteArrayOutputStream standardOutput = new ByteArrayOutputStream();
        ByteArrayOutputStream standardError = new ByteArrayOutputStream();
        int exitCode;
        try (PrintStream output = new PrintStream(standardOutput, true, StandardCharsets.UTF_8);
                PrintStream error = new PrintStream(standardError, true, StandardCharsets.UTF_8)) {
            exitCode = new SshGitProvisionCommand().execute(
                    new String[] {
                        "ssh-git", "provision",
                        "--data-dir", dataDirectory.toString(),
                        "--repository-path", canonicalRepositoryPath,
                        "--principal", PRINCIPAL,
                        "--public-key-file", clientPublicKey.toString()
                    },
                    InputStream.nullInputStream(),
                    output,
                    error);
        }
        requireEquals(0, exitCode,
                "Production provisioning failed: "
                        + standardError.toString(StandardCharsets.UTF_8));
        Matcher provisioned = PROVISIONED_REPOSITORY.matcher(
                standardOutput.toString(StandardCharsets.UTF_8));
        require(provisioned.matches(),
                "Production provisioning did not report one stable repository UUID");
        repositoryId = UUID.fromString(provisioned.group(1));

        requireSuccess(runProcess(
                scenarioRoot,
                Map.of(),
                COMMAND_TIMEOUT,
                List.of(
                        "ssh-keygen", "-q", "-t", "ed25519", "-N", "",
                        "-C", "magrathea-git-host", "-f", hostPrivateKey.toString())),
                "persistent OpenSSH host-key generation");
        Files.setPosixFilePermissions(hostPrivateKey, OWNER_FILE_PERMISSIONS);
        Files.setPosixFilePermissions(hostPublicKey, OWNER_FILE_PERMISSIONS);

        advertisedUri = "ssh://git@" + advertisedHost + ":" + advertisedPort
                + "/~/" + canonicalRepositoryPath + ".git";
        configureStrictKnownHost();
        discoverExternalClients();
        requireOwnerOnlyTree(dataDirectory);
        startApplicationProcess(1);
    }

    void verifyPersistentIdentityAndAuthorizationState() throws Exception {
        require(activeProcess != null && activeProcess.process().isAlive(),
                "The first application process is not running");
        requireEquals(
                List.of(new CatalogMapping(
                        repositoryId.toString(),
                        "engineering/platform",
                        "road-runner",
                        canonicalRepositoryPath)),
                queryCatalogMappings(),
                "Canonical catalog mapping");
        List<ActiveKey> activeKeys = queryActiveKeys();
        requireEquals(1, activeKeys.size(), "Active SSH key count");
        requireEquals(PRINCIPAL, activeKeys.getFirst().principal(),
                "Active SSH key principal");
        requireEquals(1, activeKeys.getFirst().active(), "Active SSH key state");
        requireEquals(
                List.of(
                        new DirectGrant(PRINCIPAL, repositoryId.toString(), "REPOSITORY_PUSH"),
                        new DirectGrant(PRINCIPAL, repositoryId.toString(), "REPOSITORY_READ")),
                queryDirectGrants(),
                "Exact current direct grants");
        requireEquals(List.of(), queryGovernanceRows(),
                "Ungoverned repository metadata");
        require(Files.isRegularFile(hostPrivateKey, NOFOLLOW_LINKS)
                        && Files.isRegularFile(hostPublicKey, NOFOLLOW_LINKS),
                "Persistent SSH host key pair is absent");
        requireOwnerOnlyTree(dataDirectory);
    }

    void createTwoOneRefPushes(
            String firstMessage, String secondMessage, String refName) throws Exception {
        requireEquals("Add road-runner README", firstMessage, "First commit message");
        requireEquals("Extend road-runner README", secondMessage, "Second commit message");
        requireEquals(Constants.R_HEADS + "main", refName, "Only accepted pushed ref");
        require(Files.notExists(retainedWorkspace, NOFOLLOW_LINKS),
                "Retained workspace was not clean before clone");

        ProcessResult clone = runGitNetwork(
                "pre-restart-clone",
                clientsDirectory,
                List.of("git", "clone", "--", advertisedUri, retainedWorkspace.toString()));
        requireSuccess(clone, "pre-restart external clone");
        configureCommitter(retainedWorkspace);
        requireEquals("main", gitOutput(retainedWorkspace, "symbolic-ref", "--short", "HEAD"),
                "Empty repository clone branch");

        firstCommitId = commitAndPush(
                retainedWorkspace, firstMessage, FIRST_CONTENT, refName, "first one-ref push");
        requireEquals(firstCommitId, serverRefObjectId(refName),
                "First hosted main object ID");
        requireEquals(firstMessage, serverCommitMessage(refName),
                "First hosted commit message");

        secondCommitId = commitAndPush(
                retainedWorkspace, secondMessage, SECOND_CONTENT, refName,
                "second one-ref push");
        requireEquals(firstCommitId,
                gitOutput(retainedWorkspace, "rev-parse", "HEAD^"),
                "Second commit parent");
        requireEquals(secondCommitId, serverRefObjectId(refName),
                "Second hosted main object ID");
        requireEquals(secondMessage, serverCommitMessage(refName),
                "Second hosted commit message");
        requireEquals(SECOND_CONTENT,
                Files.readString(retainedWorkspace.resolve(README), StandardCharsets.UTF_8),
                "Retained pre-restart workspace content");
        requireEquals(
                Map.of(
                        Constants.HEAD, "symbolic:" + Constants.R_HEADS + "main",
                        Constants.R_HEADS + "main", secondCommitId),
                refInventory(),
                "Hosted refs after exactly two one-ref pushes");
    }

    void verifyPinnedExternalClient(String username, String principal) throws Exception {
        requireEquals("git", username, "Fixed SSH transport username");
        requireEquals(PRINCIPAL, principal, "Accepted-key principal");
        require(advertisedUri.startsWith("ssh://git@"),
                "Advertised URI did not use the fixed transport username");
        require(gitSshCommand.contains("StrictHostKeyChecking=yes")
                        && gitSshCommand.contains("UserKnownHostsFile=")
                        && gitSshCommand.contains("GlobalKnownHostsFile=/dev/null")
                        && gitSshCommand.contains("IdentitiesOnly=yes")
                        && gitSshCommand.contains("PreferredAuthentications=publickey"),
                "External Git did not receive strict OpenSSH host/authentication settings");
        requireEquals(fingerprint(hostPublicKey), fingerprint(knownHosts),
                "Pinned persistent host-key fingerprint");

        ProcessResult derived = runProcess(
                clientsDirectory,
                Map.of(),
                COMMAND_TIMEOUT,
                List.of("ssh-keygen", "-y", "-f", clientPrivateKey.toString()));
        requireSuccess(derived, "client private-to-public-key derivation");
        String[] derivedFields = derived.output().strip().split("\\s+");
        String[] publicFields = Files.readString(clientPublicKey, StandardCharsets.US_ASCII)
                .strip()
                .split("\\s+");
        require(derivedFields.length >= 2 && publicFields.length >= 2,
                "OpenSSH client key material was malformed");
        requireEquals(publicFields[0] + " " + publicFields[1],
                derivedFields[0] + " " + derivedFields[1],
                "Private key corresponding to the accepted public key");
        requireEquals(PRINCIPAL, queryActiveKeys().getFirst().principal(),
                "Accepted public-key identity");
    }

    void capturePersistentState() throws Exception {
        ApplicationProcessEvidence live = waitForEvidence(
                activeProcess,
                evidence -> evidence.queries().observationCount() >= 8,
                "first-process pre-restart query evidence",
                EVIDENCE_TIMEOUT);
        requireQueryEvidence(live.queries(), 3, 1, 2, 2);
        capturedState = snapshotPersistentState();
        requireEquals(secondCommitId,
                capturedState.refs().get(Constants.R_HEADS + "main"),
                "Captured hosted main ref");
        require(capturedState.objects().containsKey(firstCommitId)
                        && capturedState.objects().containsKey(secondCommitId),
                "Captured complete hosted object inventory omitted a declared commit");
        requireEquals(fileState(knownHosts), capturedState.knownHosts(),
                "Captured strict known-host entry");
    }

    void stopApplicationGracefully() throws Exception {
        require(capturedState != null,
                "Persistent state must be captured before graceful stop");
        firstProcessEvidence = stopActiveProcess();
        requireQueryEvidence(firstProcessEvidence.queries(), 3, 1, 2, 2);
    }

    void startNewApplicationProcess() throws Exception {
        require(firstProcessEvidence != null,
                "First process must stop before the restart process starts");
        startApplicationProcess(2);
        ApplicationProcessEvidence restarted = waitForEvidence(
                activeProcess,
                evidence -> "RUNNING".equals(evidence.state()) && evidence.running(),
                "genuinely new application-process evidence",
                EVIDENCE_TIMEOUT);
        require(firstProcessEvidence.pid() != restarted.pid(),
                "Graceful restart reused the first operating-system process");
        require(!firstProcessEvidence.startInstant().equals(restarted.startInstant()),
                "Graceful restart reused the first process start identity");
        require(restarted.startInstant().isAfter(firstProcessEvidence.startInstant()),
                "Restarted application process did not start after the stopped process");
        require(ProcessHandle.of(firstProcessEvidence.pid()).isEmpty()
                        || !ProcessHandle.of(firstProcessEvidence.pid()).orElseThrow().isAlive(),
                "The stopped application process remained alive during restart");
        requireEquals(2, restarted.generation(),
                "Restarted application process generation");
        requireEquals(configurationFingerprint, restarted.configurationFingerprint(),
                "Same-volume/address restart configuration");
        requireEquals(capturedState.knownHosts(), fileState(knownHosts),
                "Restart process changed the strict known-host entry");
        requireOwnerOnlyTree(dataDirectory);
    }

    void requireUnchangedHostFingerprint() throws Exception {
        PersistentState current = snapshotPersistentState();
        requireEquals(capturedState.hostFingerprint(), current.hostFingerprint(),
                "Persistent SSH host-key fingerprint after restart");
        requireEquals(capturedState.hostPrivateKey(), current.hostPrivateKey(),
                "Persistent SSH host private-key bytes after restart");
        requireEquals(capturedState.hostPublicKey(), current.hostPublicKey(),
                "Persistent SSH host public-key bytes after restart");
        requireEquals(capturedState.knownHosts(), current.knownHosts(),
                "Unchanged strict known-host entry after restart");
    }

    void requireUnchangedCanonicalMapping(String repositoryPath) throws Exception {
        requireEquals(canonicalRepositoryPath, repositoryPath,
                "Canonical scenario repository path");
        requireEquals(capturedState.catalogMappings(), queryCatalogMappings(),
                "Canonical path-to-stable-UUID mapping after restart");
        requireEquals(repositoryId.toString(),
                queryCatalogMappings().getFirst().repositoryId(),
                "Stable repository UUID after restart");
    }

    void requireUnchangedKeyAndGrants(
            String principal, String readPermission, String pushPermission) throws Exception {
        requireEquals(PRINCIPAL, principal, "Restarted accepted-key principal");
        requireEquals("REPOSITORY_READ", readPermission, "Direct read permission");
        requireEquals("REPOSITORY_PUSH", pushPermission, "Direct push permission");
        requireEquals(capturedState.activeKeys(), queryActiveKeys(),
                "Active SSH public-key bytes and identity after restart");
        requireEquals(capturedState.directGrants(), queryDirectGrants(),
                "Exact current direct grants after restart");
    }

    void requireUnchangedGitInventory() throws Exception {
        requireEquals(capturedState.refs(), refInventory(),
                "Complete hosted ref inventory before new mutation");
        requireEquals(capturedState.objects(), objectInventory(),
                "Complete hosted object identity/content inventory before new mutation");
    }

    void requireNoGovernanceStateOrQueries() throws Exception {
        requireEquals(capturedState.governanceRows(), queryGovernanceRows(),
                "Governance metadata after graceful restart");
        requireEquals(List.of(), queryGovernanceRows(),
                "Ungoverned repository metadata after graceful restart");
        requireNoGovernanceArtifacts();
        requireEquals(0L, firstProcessEvidence.queries().governance(),
                "First process governance-query count");
        require(firstProcessEvidence.queries().observations().stream()
                        .noneMatch(QueryObservation::touchesGovernance),
                "First process crossed a governance query/path");
        ApplicationProcessEvidence restarted = waitForEvidence(
                activeProcess,
                evidence -> "RUNNING".equals(evidence.state()),
                "new-process startup evidence",
                EVIDENCE_TIMEOUT);
        requireQueryEvidence(restarted.queries(), 0, 0, 0, 0);
    }

    void cloneAfterRestart(String cloneUri) throws Exception {
        requireEquals(advertisedUri, cloneUri, "Post-restart advertised clone URI");
        FileState knownHostBeforeClone = fileState(knownHosts);
        requireEquals(capturedState.knownHosts(), knownHostBeforeClone,
                "Strict known-host entry before post-restart clone");
        ProcessResult clone = runGitNetwork(
                "post-restart-clone",
                clientsDirectory,
                List.of("git", "clone", "--", cloneUri, postRestartWorkspace.toString()));
        requireSuccess(clone, "post-restart external clone");
        requireEquals(knownHostBeforeClone, fileState(knownHosts),
                "Strict known-host entry was rewritten during post-restart clone");
        configureCommitter(postRestartWorkspace);
    }

    void requirePostRestartClone(String message, String branch) throws Exception {
        requireEquals("Extend road-runner README", message,
                "Post-restart clone commit message");
        requireEquals("main", branch, "Post-restart clone branch");
        requireEquals(branch,
                gitOutput(postRestartWorkspace, "branch", "--show-current"),
                "Post-restart checked-out branch");
        requireEquals(secondCommitId,
                gitOutput(postRestartWorkspace, "rev-parse", "HEAD"),
                "Post-restart clone commit object ID");
        requireEquals(message,
                gitOutput(postRestartWorkspace, "show", "-s", "--format=%s", "HEAD"),
                "Post-restart clone commit message");
        requireEquals(SECOND_CONTENT,
                Files.readString(postRestartWorkspace.resolve(README), StandardCharsets.UTF_8),
                "Post-restart clone content");
    }

    void pushAfterRestart(String message, String refName) throws Exception {
        requireEquals("Verify graceful restart", message, "Restart commit message");
        requireEquals(Constants.R_HEADS + "main", refName,
                "Post-restart one-ref push");
        Files.writeString(
                postRestartWorkspace.resolve(README), THIRD_CONTENT, StandardCharsets.UTF_8);
        requireSuccess(runGitLocal(postRestartWorkspace, "git", "add", "--", README),
                "post-restart git add");
        requireSuccess(runGitLocal(
                postRestartWorkspace, "git", "commit", "-m", message),
                "post-restart local commit");
        restartCommitId = gitOutput(postRestartWorkspace, "rev-parse", "HEAD");
        requireObjectId(restartCommitId, "post-restart commit object ID");
        requireEquals(secondCommitId,
                gitOutput(postRestartWorkspace, "rev-parse", "HEAD^"),
                "Post-restart commit parent");
        ProcessResult push = runGitNetwork(
                "post-restart-push",
                postRestartWorkspace,
                List.of(
                        "git", "push", "--porcelain", "origin",
                        refName + ":" + refName));
        restartPushOutput = push.output();
        requireSuccess(push, "post-restart one-ref push");
        require(restartPushOutput.contains(refName),
                "External Git did not report the exact post-restart pushed ref");
        requireEquals(restartCommitId, serverRefObjectId(refName),
                "Post-restart hosted main object ID");
    }

    void retainedWorkspacePulls(String command) throws Exception {
        requireEquals("git pull --ff-only", command, "Retained workspace command");
        ProcessResult pull = runGitNetwork(
                "post-restart-retained-pull",
                retainedWorkspace,
                List.of("git", "pull", "--ff-only"));
        retainedPullOutput = pull.output();
        requireSuccess(pull, "retained pre-restart workspace pull --ff-only");
    }

    void requireRetainedWorkspaceFastForward(String message) throws Exception {
        requireEquals("Verify graceful restart", message,
                "Retained workspace expected commit message");
        require(retainedPullOutput != null
                        && (retainedPullOutput.contains("Fast-forward")
                                || retainedPullOutput.contains("Updating")),
                "Retained workspace pull did not report a fast-forward");
        requireEquals(restartCommitId,
                gitOutput(retainedWorkspace, "rev-parse", "HEAD"),
                "Retained workspace fast-forwarded object ID");
        requireEquals(message,
                gitOutput(retainedWorkspace, "show", "-s", "--format=%s", "HEAD"),
                "Retained workspace fast-forwarded message");
        requireEquals(THIRD_CONTENT,
                Files.readString(retainedWorkspace.resolve(README), StandardCharsets.UTF_8),
                "Retained workspace fast-forwarded content");
        requireSuccess(runGitLocal(
                retainedWorkspace,
                "git", "merge-base", "--is-ancestor", secondCommitId, restartCommitId),
                "retained-workspace fast-forward ancestry proof");
    }

    void requirePostRestartSecurityEvidence() throws Exception {
        ApplicationProcessEvidence restarted = waitForEvidence(
                activeProcess,
                evidence -> evidence.queries().observationCount() >= 7,
                "post-restart clone/pull/push query evidence",
                EVIDENCE_TIMEOUT);
        requireQueryEvidence(restarted.queries(), 3, 2, 1, 1);
        requireEquals(capturedState.hostFingerprint(), fingerprint(hostPublicKey),
                "Post-restart Git operations host fingerprint");
        requireEquals(capturedState.knownHosts(), fileState(knownHosts),
                "Post-restart strict known-host entry");
        requireEquals(capturedState.activeKeys(), queryActiveKeys(),
                "Post-restart accepted public-key identity");
        requireEquals(capturedState.directGrants(), queryDirectGrants(),
                "Post-restart current direct repository grants");
        requireEquals(List.of(), queryGovernanceRows(),
                "Post-restart governance metadata");

        List<NetworkInvocation> postRestartInvocations = networkInvocations.stream()
                .filter(invocation -> invocation.generation() == 2)
                .toList();
        requireEquals(
                List.of(
                        "post-restart-clone",
                        "post-restart-push",
                        "post-restart-retained-pull"),
                postRestartInvocations.stream().map(NetworkInvocation::operation).toList(),
                "Post-restart external network operations");
        for (NetworkInvocation invocation : postRestartInvocations) {
            requireEquals(gitSshCommand, invocation.gitSshCommand(),
                    "Unchanged strict OpenSSH command for " + invocation.operation());
            requireEquals(capturedState.knownHosts().sha256(), invocation.knownHostsSha256(),
                    "Unchanged known-host bytes for " + invocation.operation());
            require(!invocation.workingDirectory().startsWith(dataDirectory),
                    "External Git operation ran inside server data");
            require(invocation.command().stream()
                            .noneMatch(argument -> argument.contains(dataDirectory.toString())),
                    "External Git operation received the server-data path");
        }
        requireOwnerOnlyTree(dataDirectory);
    }

    @Override
    public void close() throws Exception {
        Throwable failure = null;
        try {
            terminateActiveProcessForCleanup();
        } catch (Throwable cleanupFailure) {
            failure = cleanupFailure;
        }
        try {
            assertNoChildProcessOrSocketLeak();
        } catch (Throwable leakFailure) {
            failure = append(failure, leakFailure);
        }
        try {
            if (Files.isDirectory(dataDirectory, NOFOLLOW_LINKS)) {
                releaseOrReclaimInstallationLockForCleanup();
            }
        } catch (Throwable lockFailure) {
            failure = append(failure, lockFailure);
        }
        try {
            deleteDirectory(scenarioRoot);
        } catch (Throwable deleteFailure) {
            failure = append(failure, deleteFailure);
        }
        if (failure instanceof Exception exception) {
            throw exception;
        }
        if (failure instanceof Error error) {
            throw error;
        }
    }

    private void configureStrictKnownHost() throws Exception {
        String[] publicKey = Files.readString(hostPublicKey, StandardCharsets.US_ASCII)
                .strip()
                .split("\\s+");
        require(publicKey.length >= 2, "Persistent host public key was malformed");
        Files.writeString(
                knownHosts,
                "[" + advertisedHost + "]:" + advertisedPort + " "
                        + publicKey[0] + " " + publicKey[1] + System.lineSeparator(),
                StandardCharsets.US_ASCII);
        Files.setPosixFilePermissions(knownHosts, OWNER_FILE_PERMISSIONS);
        requireEquals(fingerprint(hostPublicKey), fingerprint(knownHosts),
                "Strict known-host fingerprint pin");
        gitSshCommand = "ssh -F /dev/null"
                + " -i " + shellQuote(clientPrivateKey.toString())
                + " -o IdentitiesOnly=yes"
                + " -o BatchMode=yes"
                + " -o StrictHostKeyChecking=yes"
                + " -o UserKnownHostsFile=" + shellQuote(knownHosts.toString())
                + " -o GlobalKnownHostsFile=/dev/null"
                + " -o PasswordAuthentication=no"
                + " -o KbdInteractiveAuthentication=no"
                + " -o PreferredAuthentications=publickey";
    }

    private void discoverExternalClients() throws Exception {
        ProcessResult gitVersion = runProcess(
                clientsDirectory, Map.of(), COMMAND_TIMEOUT, List.of("git", "--version"));
        requireSuccess(gitVersion, "standard external Git CLI discovery");
        require(gitVersion.output().startsWith("git version "),
                "The external executable was not the standard Git CLI");
        ProcessResult sshVersion = runProcess(
                clientsDirectory, Map.of(), COMMAND_TIMEOUT, List.of("ssh", "-V"));
        requireSuccess(sshVersion, "OpenSSH transport discovery");
        require(sshVersion.output().contains("OpenSSH_"),
                "Git transport did not use OpenSSH");
        requireSuccess(runProcess(
                clientsDirectory,
                gitEnvironment(null),
                COMMAND_TIMEOUT,
                List.of("git", "config", "--global", "init.defaultBranch", "main")),
                "external Git default-branch configuration");
        require(!clientsDirectory.startsWith(dataDirectory)
                        && !clientPrivateKey.startsWith(dataDirectory),
                "Client material overlaps server data");
    }

    private void startApplicationProcess(int generation) throws Exception {
        require(activeProcess == null, "An application process is already active");
        requirePortAvailableForBind();
        if (childClasspath == null) {
            childClasspath = System.getProperty("surefire.test.class.path");
            if (childClasspath == null || childClasspath.isBlank()) {
                childClasspath = System.getProperty("java.class.path");
            }
            require(childClasspath != null && !childClasspath.isBlank(),
                    "Surefire child-process classpath is unavailable");
            require(classpathContains("acceptance-tests", "target", "test-classes"),
                    "Surefire classpath omitted acceptance child-process classes");
            require(classpathContains("bootstrap-application", "target", "classes"),
                    "Surefire classpath omitted production bootstrap classes");
            childClasspathHash = sha256(childClasspath.getBytes(StandardCharsets.UTF_8));
        }
        String currentConfiguration = configurationFingerprint();
        if (configurationFingerprint == null) {
            configurationFingerprint = currentConfiguration;
        } else {
            requireEquals(configurationFingerprint, currentConfiguration,
                    "Restarted process production configuration");
        }

        Path evidenceFile = scenarioRoot.resolve("child-process-" + generation + ".properties");
        Path outputLog = scenarioRoot.resolve("child-process-" + generation + ".log");
        Files.deleteIfExists(evidenceFile);
        Files.deleteIfExists(outputLog);
        String javaExecutable = Path.of(
                System.getProperty("java.home"), "bin", "java").toString();
        List<String> command = new ArrayList<>();
        command.add(javaExecutable);
        command.add("-cp");
        command.add(childClasspath);
        command.add("-Dreq.ssh.svc.006.evidence-file=" + evidenceFile);
        command.add("-Dreq.ssh.svc.006.generation=" + generation);
        command.add("-Dreq.ssh.svc.006.configuration-fingerprint="
                + configurationFingerprint);
        command.add(MagratheaGitApplication.class.getName());
        command.add("--spring.main.banner-mode=off");
        command.add("--spring.main.web-application-type=none");
        command.add("--spring.main.keep-alive=true");
        command.add("--spring.main.register-shutdown-hook=true");
        command.add("--logging.level.root=OFF");
        command.add("--magrathea.ssh-git.enabled=true");
        command.add("--magrathea.ssh-git.data-directory=" + dataDirectory);
        command.add("--magrathea.ssh-git.bind-host=" + bindHost);
        command.add("--magrathea.ssh-git.bind-port=" + bindPort);
        command.add("--magrathea.ssh-git.advertised-host=" + advertisedHost);
        command.add("--magrathea.ssh-git.advertised-port=" + advertisedPort);
        command.add("--magrathea.ssh-git.host-key-path=" + hostPrivateKey);
        command.add("--magrathea.ssh-git.request.thread-cap=2");
        command.add("--magrathea.ssh-git.request.queue-cap=16");
        command.add("--magrathea.ssh-git.upload-pack.thread-cap=2");
        command.add("--magrathea.ssh-git.upload-pack.queue-cap=8");
        command.add("--magrathea.ssh-git.receive-pack.thread-cap=1");
        command.add("--magrathea.ssh-git.receive-pack.queue-cap=4");

        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(scenarioRoot.toFile());
        builder.redirectErrorStream(true);
        builder.redirectOutput(outputLog.toFile());
        builder.environment().put("LC_ALL", "C");
        for (String unsafe : List.of(
                "SPRING_APPLICATION_JSON",
                "SPRING_CONFIG_LOCATION",
                "SPRING_CONFIG_ADDITIONAL_LOCATION")) {
            builder.environment().remove(unsafe);
        }
        Process process = builder.start();
        LaunchedProcess launched = new LaunchedProcess(
                generation, process, evidenceFile, outputLog, List.copyOf(command));
        activeProcess = launched;
        launchedProcesses.add(launched);

        ApplicationProcessEvidence evidence = waitForEvidence(
                launched,
                candidate -> "RUNNING".equals(candidate.state())
                        && candidate.running(),
                "child-process startup",
                CHILD_START_TIMEOUT);
        requireEquals(process.pid(), evidence.pid(), "Child process PID evidence");
        requireEquals(generation, evidence.generation(), "Child process generation evidence");
        requireEquals(MagratheaGitApplication.class.getName(), evidence.launcherClass(),
                "Child process production main class");
        requireEquals(
                ReqSshSvc006ProcessEvidenceInitializer.class.getName(),
                evidence.evidenceInitializerClass(),
                "Child process opt-in evidence initializer");
        requireEquals(MagratheaGitApplication.class.getName(), evidence.applicationSourceClass(),
                "Child process production application source");
        requireEquals(ProductionSshGitServer.class.getName(), evidence.runtimeBeanClass(),
                "Child process production lifecycle bean");
        requireEquals(configurationFingerprint, evidence.configurationFingerprint(),
                "Child process production configuration fingerprint");
        requireEquals(childClasspathHash, evidence.classpathSha256(),
                "Child process Surefire classpath fingerprint");
        requireEquals(classpathEntryCount(childClasspath), evidence.classpathEntries(),
                "Child process Surefire classpath entry count");
        waitForSocketListening(launched);
        System.out.println(
                "REQ-SSH-SVC-006 child process generation=" + generation
                        + " pid=" + process.pid()
                        + " main=" + evidence.launcherClass()
                        + " evidence=" + evidence.evidenceInitializerClass()
                        + " runtime=" + evidence.runtimeBeanClass()
                        + " classpathEntries=" + evidence.classpathEntries()
                        + " classpathSha256=" + evidence.classpathSha256());
    }

    private ApplicationProcessEvidence stopActiveProcess() throws Exception {
        require(activeProcess != null, "No application process is active");
        LaunchedProcess stopping = activeProcess;
        require(stopping.process().isAlive(), "Application process exited before graceful stop");
        long pid = stopping.process().pid();
        stopping.process().destroy();
        boolean exited = stopping.process().waitFor(
                CHILD_STOP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        if (!exited) {
            stopping.process().destroyForcibly();
            stopping.process().waitFor();
            activeProcess = null;
            throw new AssertionError(
                    "Application process did not complete graceful shutdown: "
                            + childLogTail(stopping));
        }
        activeProcess = null;
        ApplicationProcessEvidence terminal = waitForEvidence(
                stopping,
                evidence -> "STOPPED".equals(evidence.state()),
                "child-process graceful shutdown",
                EVIDENCE_TIMEOUT);
        requireEquals(pid, terminal.pid(), "Stopped child process PID evidence");
        require(!terminal.running(), "Production SSH lifecycle remained running after close");
        require(terminal.contextCloseCompleted(),
                "Spring context did not complete production lifecycle close");
        requireEquals(configurationFingerprint, terminal.configurationFingerprint(),
                "Stopped child process production configuration fingerprint");
        require(!stopping.process().isAlive(), "Stopped child process is still alive");
        require(stopping.process().descendants().noneMatch(ProcessHandle::isAlive),
                "Stopped child process retained live descendants");
        requireSocketNotListening();
        require(Files.notExists(dataDirectory.resolve(".installation.lock.owner"), NOFOLLOW_LINKS),
                "Graceful shutdown did not release the installation lock owner marker");
        try (OwnerOnlyInstallationLock released =
                OwnerOnlyInstallationLock.acquire(dataDirectory)) {
            require(released.isHeld(),
                    "Graceful shutdown did not release the installation lock");
        }
        require(Files.notExists(dataDirectory.resolve(".installation.lock.owner"), NOFOLLOW_LINKS),
                "Installation lock verification leaked an owner marker");
        System.out.println(
                "REQ-SSH-SVC-006 child process generation=" + stopping.generation()
                        + " pid=" + pid
                        + " gracefulContextClose=true"
                        + " exit=" + stopping.process().exitValue()
                        + " installationLockReleased=true");
        return terminal;
    }

    private void terminateActiveProcessForCleanup() throws Exception {
        if (activeProcess == null) {
            return;
        }
        if (activeProcess.process().isAlive()) {
            stopActiveProcess();
        } else {
            activeProcess = null;
        }
    }

    private void assertNoChildProcessOrSocketLeak() throws Exception {
        for (LaunchedProcess launched : launchedProcesses) {
            require(!launched.process().isAlive(),
                    "REQ-SSH-SVC-006 leaked child PID " + launched.process().pid());
            require(launched.process().descendants().noneMatch(ProcessHandle::isAlive),
                    "REQ-SSH-SVC-006 leaked a child-process descendant");
        }
        if (bindHost != null && bindPort > 0) {
            requireSocketNotListening();
        }
    }

    private void releaseOrReclaimInstallationLockForCleanup() {
        try (OwnerOnlyInstallationLock lock =
                OwnerOnlyInstallationLock.acquire(dataDirectory)) {
            require(lock.isHeld(), "Cleanup could not acquire the installation lock");
        }
    }

    private ApplicationProcessEvidence waitForEvidence(
            LaunchedProcess launched,
            Predicate<ApplicationProcessEvidence> predicate,
            String description,
            Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        ApplicationProcessEvidence last = null;
        while (System.nanoTime() < deadline) {
            if (Files.isRegularFile(launched.evidenceFile(), NOFOLLOW_LINKS)) {
                try {
                    last = readEvidence(launched.evidenceFile());
                    if (predicate.test(last)) {
                        return last;
                    }
                } catch (IOException | RuntimeException transientWrite) {
                    // Atomic replacement should make this rare; retry until the bounded deadline.
                }
            }
            if (!launched.process().isAlive()
                    && (last == null || !predicate.test(last))) {
                break;
            }
            Thread.sleep(25L);
        }
        throw new AssertionError(
                description + " was unavailable; lastEvidence=" + last
                        + "; childLog=" + childLogTail(launched));
    }

    private static ApplicationProcessEvidence readEvidence(Path file) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        }
        int observationCount = integer(properties, "observation.count");
        List<QueryObservation> observations = new ArrayList<>();
        for (int index = 0; index < observationCount; index++) {
            String prefix = "observation." + index + ".";
            observations.add(new QueryObservation(
                    required(properties, prefix + "kind"),
                    required(properties, prefix + "principal"),
                    required(properties, prefix + "repository"),
                    required(properties, prefix + "path"),
                    required(properties, prefix + "permission"),
                    Boolean.parseBoolean(required(
                            properties, prefix + "touches-governance"))));
        }
        QueryEvidence queries = new QueryEvidence(
                number(properties, "query.path-resolution"),
                number(properties, "query.direct-read"),
                number(properties, "query.direct-push-admission"),
                number(properties, "query.direct-push-pre-receive"),
                number(properties, "query.governance"),
                List.copyOf(observations));
        return new ApplicationProcessEvidence(
                required(properties, "state"),
                number(properties, "process.pid"),
                Instant.parse(required(properties, "process.start-instant")),
                integer(properties, "process.generation"),
                required(properties, "process.launcher-class"),
                required(properties, "process.evidence-initializer-class"),
                required(properties, "application.source-class"),
                required(properties, "runtime.bean-class"),
                Boolean.parseBoolean(required(properties, "runtime.running")),
                Boolean.parseBoolean(required(properties, "context.close-completed")),
                required(properties, "configuration.fingerprint"),
                required(properties, "classpath.sha256"),
                integer(properties, "classpath.entries"),
                required(properties, "java.version"),
                queries);
    }

    private void requireQueryEvidence(
            QueryEvidence evidence,
            long expectedPath,
            long expectedRead,
            long expectedPushAdmission,
            long expectedPushPreReceive) {
        requireEquals(expectedPath, evidence.pathResolution(),
                "Production ACL path-resolution query count");
        requireEquals(expectedRead, evidence.directRead(),
                "Production ACL current direct-read query count");
        requireEquals(expectedPushAdmission, evidence.directPushAdmission(),
                "Production ACL current direct-push admission query count");
        requireEquals(expectedPushPreReceive, evidence.directPushPreReceive(),
                "Production ACL current direct-push pre-receive query count");
        requireEquals(0L, evidence.governance(),
                "Production ACL governance-query count");
        requireEquals(
                expectedPath + expectedRead + expectedPushAdmission + expectedPushPreReceive,
                (long) evidence.observationCount(),
                "Production ACL complete query-observation count");
        requireObservationKind(evidence, "PATH_RESOLUTION", expectedPath, null, null);
        requireObservationKind(
                evidence, "DIRECT_READ", expectedRead, PRINCIPAL, "REPOSITORY_READ");
        requireObservationKind(
                evidence, "DIRECT_PUSH_ADMISSION", expectedPushAdmission,
                PRINCIPAL, "REPOSITORY_PUSH");
        requireObservationKind(
                evidence, "DIRECT_PUSH_PRE_RECEIVE", expectedPushPreReceive,
                PRINCIPAL, "REPOSITORY_PUSH");
        require(evidence.observations().stream().noneMatch(QueryObservation::touchesGovernance),
                "Production ungoverned ACL crossed a governance query/path");
    }

    private void requireObservationKind(
            QueryEvidence evidence,
            String kind,
            long expectedCount,
            String expectedPrincipal,
            String expectedPermission) {
        List<QueryObservation> matches = evidence.observations().stream()
                .filter(observation -> kind.equals(observation.kind()))
                .toList();
        requireEquals(expectedCount, (long) matches.size(), kind + " observation count");
        for (QueryObservation observation : matches) {
            requireEquals(repositoryId.toString(), observation.repositoryId(),
                    kind + " stable repository UUID");
            if ("PATH_RESOLUTION".equals(kind)) {
                requireEquals(canonicalRepositoryPath, observation.canonicalPath(),
                        "Resolved canonical repository path");
            } else {
                requireEquals(expectedPrincipal, observation.principalId(),
                        kind + " principal");
                requireEquals(expectedPermission, observation.permission(),
                        kind + " permission");
            }
        }
    }

    private PersistentState snapshotPersistentState() throws Exception {
        requireOwnerOnlyTree(dataDirectory);
        requireNoGovernanceArtifacts();
        return new PersistentState(
                fingerprint(hostPublicKey),
                fileState(hostPrivateKey),
                fileState(hostPublicKey),
                fileState(knownHosts),
                queryCatalogMappings(),
                queryActiveKeys(),
                queryDirectGrants(),
                queryGovernanceRows(),
                refInventory(),
                objectInventory());
    }

    private List<CatalogMapping> queryCatalogMappings() throws SQLException {
        List<CatalogMapping> rows = new ArrayList<>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + catalogDatabase());
                var statement = connection.prepareStatement("""
                        SELECT repository_id, group_path, name, canonical_path
                        FROM catalog_repository
                        ORDER BY canonical_path, repository_id
                        """);
                var result = statement.executeQuery()) {
            while (result.next()) {
                rows.add(new CatalogMapping(
                        result.getString("repository_id"),
                        result.getString("group_path"),
                        result.getString("name"),
                        result.getString("canonical_path")));
            }
        }
        return List.copyOf(rows);
    }

    private List<ActiveKey> queryActiveKeys() throws SQLException {
        List<ActiveKey> rows = new ArrayList<>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + keyDatabase());
                var statement = connection.prepareStatement("""
                        SELECT fingerprint, algorithm, key_bytes, principal, active
                        FROM ssh_public_key
                        WHERE active = 1
                        ORDER BY fingerprint
                        """);
                var result = statement.executeQuery()) {
            while (result.next()) {
                rows.add(new ActiveKey(
                        result.getString("fingerprint"),
                        result.getString("algorithm"),
                        Base64.getEncoder().encodeToString(result.getBytes("key_bytes")),
                        result.getString("principal"),
                        result.getInt("active")));
            }
        }
        return List.copyOf(rows);
    }

    private List<DirectGrant> queryDirectGrants() throws SQLException {
        List<DirectGrant> rows = new ArrayList<>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + catalogDatabase());
                var statement = connection.prepareStatement("""
                        SELECT principal_id, repository_id, permission
                        FROM current_repository_permission_grant
                        WHERE repository_id = ?
                        ORDER BY permission, principal_id
                        """)) {
            statement.setString(1, repositoryId.toString());
            try (var result = statement.executeQuery()) {
                while (result.next()) {
                    rows.add(new DirectGrant(
                            result.getString("principal_id"),
                            result.getString("repository_id"),
                            result.getString("permission")));
                }
            }
        }
        return List.copyOf(rows);
    }

    private List<GovernanceRow> queryGovernanceRows() throws SQLException {
        List<GovernanceRow> rows = new ArrayList<>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + catalogDatabase());
                var statement = connection.prepareStatement("""
                        SELECT repository_id, lifetime_governance_family, write_state
                        FROM repository_governance_metadata
                        ORDER BY repository_id
                        """);
                var result = statement.executeQuery()) {
            while (result.next()) {
                rows.add(new GovernanceRow(
                        result.getString("repository_id"),
                        result.getString("lifetime_governance_family"),
                        result.getString("write_state")));
            }
        }
        return List.copyOf(rows);
    }

    private void requireNoGovernanceArtifacts() throws IOException {
        try (var paths = Files.walk(dataDirectory)) {
            List<Path> artifacts = paths
                    .filter(path -> !path.equals(dataDirectory))
                    .filter(path -> {
                        String name = path.getFileName().toString()
                                .toLowerCase(java.util.Locale.ROOT);
                        return name.contains("governance")
                                || name.contains("profile")
                                || name.contains("binding");
                    })
                    .toList();
            requireEquals(List.of(), artifacts,
                    "Governance/profile/binding volume artifacts");
        }
    }

    private Map<String, String> refInventory() throws IOException {
        Map<String, String> refs = new TreeMap<>();
        try (Repository repository = openServerRepository()) {
            Ref head = repository.exactRef(Constants.HEAD);
            require(head != null && head.isSymbolic(),
                    "Hosted repository HEAD is not symbolic");
            refs.put(Constants.HEAD, "symbolic:" + head.getTarget().getName());
            for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS)) {
                require(ref.getObjectId() != null,
                        "Hosted ref has no object identity: " + ref.getName());
                refs.put(ref.getName(), ref.getObjectId().name());
            }
        }
        return Map.copyOf(refs);
    }

    private Map<String, ObjectInventoryEntry> objectInventory() throws Exception {
        Path objectsDirectory = serverRepositoryDirectory().resolve(Constants.OBJECTS);
        List<String> objectNames = new ArrayList<>();
        List<Path> unsupportedObjectStorage = new ArrayList<>();
        try (var paths = Files.walk(objectsDirectory)) {
            for (Path path : paths.filter(candidate -> Files.isRegularFile(
                    candidate, NOFOLLOW_LINKS)).toList()) {
                Path relative = objectsDirectory.relativize(path);
                if (relative.getNameCount() == 2
                        && relative.getName(0).toString().matches("[0-9a-f]{2}")
                        && relative.getName(1).toString().matches("[0-9a-f]{38}")) {
                    objectNames.add(relative.getName(0) + relative.getName(1).toString());
                } else {
                    unsupportedObjectStorage.add(relative);
                }
            }
        }
        requireEquals(List.of(), unsupportedObjectStorage,
                "Fresh hosted repository unexpected packed/alternate object storage");
        objectNames.sort(Comparator.naturalOrder());

        Map<String, ObjectInventoryEntry> objects = new TreeMap<>();
        try (Repository repository = openServerRepository()) {
            for (String objectName : objectNames) {
                requireObjectId(objectName, "enumerated hosted object ID");
                ObjectLoader loader = repository.open(ObjectId.fromString(objectName));
                byte[] content = loader.getBytes();
                ObjectInventoryEntry previous = objects.put(
                        objectName,
                        new ObjectInventoryEntry(
                                Constants.typeString(loader.getType()),
                                loader.getSize(),
                                sha256(content)));
                require(previous == null, "Hosted object inventory contained a duplicate object");
            }
        }
        require(!objects.isEmpty(), "Hosted object inventory was unexpectedly empty");
        return Map.copyOf(objects);
    }

    private String commitAndPush(
            Path workspace,
            String message,
            String content,
            String refName,
            String operation) throws Exception {
        Files.writeString(workspace.resolve(README), content, StandardCharsets.UTF_8);
        requireSuccess(runGitLocal(workspace, "git", "add", "--", README),
                operation + " git add");
        requireSuccess(runGitLocal(workspace, "git", "commit", "-m", message),
                operation + " local commit");
        String commitId = gitOutput(workspace, "rev-parse", "HEAD");
        requireObjectId(commitId, operation + " commit object ID");
        requireEquals(message,
                gitOutput(workspace, "show", "-s", "--format=%s", "HEAD"),
                operation + " local commit message");
        ProcessResult push = runGitNetwork(
                operation,
                workspace,
                List.of(
                        "git", "push", "--porcelain", "origin",
                        refName + ":" + refName));
        requireSuccess(push, operation);
        require(push.output().contains(refName),
                operation + " did not report the exact pushed ref");
        return commitId;
    }

    private ProcessResult runGitNetwork(
            String operation, Path workingDirectory, List<String> command) throws Exception {
        require(activeProcess != null && activeProcess.process().isAlive(),
                "External Git network operation has no live application process");
        String knownHostHash = fileState(knownHosts).sha256();
        ProcessResult result = runProcess(
                workingDirectory,
                gitEnvironment(gitSshCommand),
                COMMAND_TIMEOUT,
                command);
        networkInvocations.add(new NetworkInvocation(
                operation,
                activeProcess.generation(),
                workingDirectory,
                List.copyOf(command),
                gitSshCommand,
                knownHostHash,
                result.output()));
        return result;
    }

    private ProcessResult runGitLocal(Path workingDirectory, String... command)
            throws Exception {
        return runProcess(
                workingDirectory,
                gitEnvironment(null),
                COMMAND_TIMEOUT,
                List.of(command));
    }

    private String gitOutput(Path workingDirectory, String... arguments) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(List.of(arguments));
        ProcessResult result = runGitLocal(
                workingDirectory, command.toArray(String[]::new));
        requireSuccess(result, "local Git inspection: " + String.join(" ", arguments));
        return result.output().strip();
    }

    private String serverRefObjectId(String refName) throws IOException {
        try (Repository repository = openServerRepository()) {
            Ref ref = repository.exactRef(refName);
            require(ref != null && ref.getObjectId() != null,
                    "Hosted ref is absent: " + refName);
            return ref.getObjectId().name();
        }
    }

    private String serverCommitMessage(String refName) throws IOException {
        try (Repository repository = openServerRepository();
                RevWalk walk = new RevWalk(repository)) {
            Ref ref = repository.exactRef(refName);
            require(ref != null && ref.getObjectId() != null,
                    "Hosted ref is absent: " + refName);
            return walk.parseCommit(ref.getObjectId()).getFullMessage().strip();
        }
    }

    private void configureCommitter(Path workspace) throws Exception {
        requireSuccess(runGitLocal(
                workspace, "git", "config", "user.name", "SSH Restart Acceptance"),
                "local Git user.name configuration");
        requireSuccess(runGitLocal(
                workspace, "git", "config", "user.email", "ssh-restart@localhost"),
                "local Git user.email configuration");
    }

    private Map<String, String> gitEnvironment(String sshCommand) {
        Map<String, String> environment = new LinkedHashMap<>();
        environment.put("HOME", clientHome.toString());
        environment.put("GIT_CONFIG_NOSYSTEM", "1");
        environment.put("GIT_TERMINAL_PROMPT", "0");
        environment.put("GIT_ASKPASS", "/bin/false");
        environment.put("SSH_ASKPASS", "/bin/false");
        environment.put("LC_ALL", "C");
        if (sshCommand != null) {
            environment.put("GIT_SSH_COMMAND", sshCommand);
        }
        return Map.copyOf(environment);
    }

    private Repository openServerRepository() throws IOException {
        Path gitDirectory = serverRepositoryDirectory();
        require(Files.isDirectory(gitDirectory, NOFOLLOW_LINKS),
                "UUID-mapped bare hosted repository is absent");
        return new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
    }

    private Path serverRepositoryDirectory() {
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8));
        return dataDirectory.resolve("hosted-repositories").resolve(encoded + ".git");
    }

    private Path catalogDatabase() {
        return dataDirectory.resolve("namespace-catalog.sqlite");
    }

    private Path keyDatabase() {
        return dataDirectory.resolve("ssh-public-keys.sqlite");
    }

    private String configurationFingerprint() {
        String configuration = String.join("\u0000",
                dataDirectory.toString(),
                bindHost,
                Integer.toString(bindPort),
                advertisedHost,
                Integer.toString(advertisedPort),
                hostPrivateKey.toString(),
                "request=2/16",
                "upload=2/8",
                "receive=1/4");
        return sha256(configuration.getBytes(StandardCharsets.UTF_8));
    }

    private boolean classpathContains(String... components) {
        for (String element : childClasspath.split(Pattern.quote(File.pathSeparator))) {
            Path path = Path.of(element).normalize();
            boolean matches = true;
            int offset = path.getNameCount() - components.length;
            if (offset < 0) {
                continue;
            }
            for (int index = 0; index < components.length; index++) {
                if (!components[index].equals(path.getName(offset + index).toString())) {
                    matches = false;
                    break;
                }
            }
            if (matches) {
                return true;
            }
        }
        return false;
    }

    private void waitForSocketListening(LaunchedProcess process) throws Exception {
        long deadline = System.nanoTime() + CHILD_START_TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            if (!process.process().isAlive()) {
                throw new AssertionError(
                        "Child application exited before its SSH socket listened: "
                                + childLogTail(process));
            }
            try (Socket socket = new Socket()) {
                socket.connect(
                        new InetSocketAddress(bindHost, bindPort),
                        (int) SOCKET_TIMEOUT.toMillis());
                return;
            } catch (IOException notListeningYet) {
                Thread.sleep(25L);
            }
        }
        throw new AssertionError(
                "Child application did not expose the configured SSH socket: "
                        + childLogTail(process));
    }

    private void requireSocketNotListening() throws Exception {
        try (Socket socket = new Socket()) {
            socket.connect(
                    new InetSocketAddress(bindHost, bindPort),
                    (int) SOCKET_TIMEOUT.toMillis());
            throw new AssertionError("Restricted SSH socket remained reachable after process exit");
        } catch (java.net.ConnectException expectedClosedSocket) {
            // No listener retained the configured address.
        } catch (java.net.SocketTimeoutException unexpectedReachableTimeout) {
            throw new AssertionError(
                    "Configured SSH address did not fail closed after process exit",
                    unexpectedReachableTimeout);
        }
    }

    private void requirePortAvailableForBind() throws IOException {
        try (ServerSocket probe = new ServerSocket()) {
            probe.setReuseAddress(false);
            probe.bind(new InetSocketAddress(bindHost, bindPort));
        }
    }

    private static ProcessResult runProcess(
            Path workingDirectory,
            Map<String, String> environment,
            Duration timeout,
            List<String> command) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workingDirectory.toFile());
        builder.redirectErrorStream(true);
        Map<String, String> processEnvironment = builder.environment();
        for (String unsafe : List.of(
                "GIT_DIR",
                "GIT_WORK_TREE",
                "GIT_OBJECT_DIRECTORY",
                "GIT_ALTERNATE_OBJECT_DIRECTORIES",
                "GIT_COMMON_DIR",
                "GIT_SSH",
                "GIT_SSH_VARIANT")) {
            processEnvironment.remove(unsafe);
        }
        processEnvironment.putAll(environment);
        Process process = builder.start();
        boolean completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!completed) {
            process.destroy();
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor();
            }
        }
        String output = new String(
                process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new ProcessResult(completed ? process.exitValue() : 124, output, !completed);
    }

    private static FileState fileState(Path file) throws IOException {
        byte[] content = Files.readAllBytes(file);
        return new FileState(content.length, sha256(content));
    }

    private static String fingerprint(Path keyFile) throws Exception {
        ProcessResult result = runProcess(
                keyFile.getParent(),
                Map.of("LC_ALL", "C"),
                COMMAND_TIMEOUT,
                List.of("ssh-keygen", "-l", "-E", "sha256", "-f", keyFile.toString()));
        requireSuccess(result, "OpenSSH SHA-256 fingerprint");
        return java.util.Arrays.stream(result.output().strip().split("\\s+"))
                .filter(token -> token.startsWith("SHA256:"))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "ssh-keygen did not report a SHA-256 fingerprint"));
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static int classpathEntryCount(String classpath) {
        return classpath.split(Pattern.quote(File.pathSeparator), -1).length;
    }

    private static String childLogTail(LaunchedProcess launched) {
        try {
            if (!Files.isRegularFile(launched.outputLog(), NOFOLLOW_LINKS)) {
                return "<no child log>";
            }
            String log = Files.readString(launched.outputLog(), StandardCharsets.UTF_8);
            int start = Math.max(0, log.length() - 4_000);
            return log.substring(start);
        } catch (IOException unavailable) {
            return "<child log unavailable>";
        }
    }

    private static void requireOwnerOnlyTree(Path root) throws IOException {
        PosixFileAttributes rootAttributes = Files.readAttributes(
                root, PosixFileAttributes.class, NOFOLLOW_LINKS);
        try (var paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                require(!Files.isSymbolicLink(path),
                        "Persistent data volume contains a symbolic link");
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, NOFOLLOW_LINKS);
                requireEquals(rootAttributes.owner(), attributes.owner(),
                        "Persistent data owner for " + path.getFileName());
                Set<PosixFilePermission> expected = attributes.isDirectory()
                        ? OWNER_DIRECTORY_PERMISSIONS
                        : OWNER_FILE_PERMISSIONS;
                requireEquals(expected, attributes.permissions(),
                        "Owner-only persistent-data permissions for " + path.getFileName());
                require(attributes.isDirectory() || attributes.isRegularFile(),
                        "Persistent data contains a non-file, non-directory node");
            }
        }
    }

    private static void deleteDirectory(Path root) throws IOException {
        if (!Files.exists(root, NOFOLLOW_LINKS)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static Throwable append(Throwable current, Throwable additional) {
        if (current == null) {
            return additional;
        }
        current.addSuppressed(additional);
        return current;
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static String required(Properties properties, String name) {
        String value = properties.getProperty(name);
        if (value == null) {
            throw new IllegalArgumentException("Missing child-process evidence property: " + name);
        }
        return value;
    }

    private static long number(Properties properties, String name) {
        return Long.parseLong(required(properties, name));
    }

    private static int integer(Properties properties, String name) {
        return Integer.parseInt(required(properties, name));
    }

    private static String requireText(String value, String description) {
        require(value != null && !value.isBlank(), description + " must not be blank");
        return value;
    }

    private static void requireObjectId(String value, String description) {
        require(value != null && value.matches("[0-9a-f]{40}"),
                description + " was not an exact SHA-1 object ID: " + value);
    }

    private static void requireSuccess(ProcessResult result, String operation) {
        require(!result.timedOut() && result.exitCode() == 0,
                operation + " failed (exit=" + result.exitCode() + "): " + result.output());
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireEquals(Object expected, Object actual, String description) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(
                    description + " expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private record HostAndPort(String host, int port) {
        private static HostAndPort parse(String value) {
            int separator = value == null ? -1 : value.lastIndexOf(':');
            require(separator > 0 && separator < value.length() - 1,
                    "SSH endpoint must be host:port");
            int parsedPort;
            try {
                parsedPort = Integer.parseInt(value.substring(separator + 1));
            } catch (NumberFormatException invalidPort) {
                throw new AssertionError("SSH endpoint port was invalid", invalidPort);
            }
            require(parsedPort > 0 && parsedPort <= 65_535,
                    "SSH endpoint port was outside the TCP range");
            return new HostAndPort(value.substring(0, separator), parsedPort);
        }
    }

    private record CatalogMapping(
            String repositoryId, String groupPath, String name, String canonicalPath) {
    }

    private record ActiveKey(
            String fingerprint,
            String algorithm,
            String encodedKeyBytes,
            String principal,
            int active) {
    }

    private record DirectGrant(String principal, String repositoryId, String permission) {
    }

    private record GovernanceRow(
            String repositoryId, String governanceFamily, String writeState) {
    }

    private record FileState(long size, String sha256) {
    }

    private record ObjectInventoryEntry(String type, long size, String contentSha256) {
    }

    private record PersistentState(
            String hostFingerprint,
            FileState hostPrivateKey,
            FileState hostPublicKey,
            FileState knownHosts,
            List<CatalogMapping> catalogMappings,
            List<ActiveKey> activeKeys,
            List<DirectGrant> directGrants,
            List<GovernanceRow> governanceRows,
            Map<String, String> refs,
            Map<String, ObjectInventoryEntry> objects) {

        private PersistentState {
            catalogMappings = List.copyOf(catalogMappings);
            activeKeys = List.copyOf(activeKeys);
            directGrants = List.copyOf(directGrants);
            governanceRows = List.copyOf(governanceRows);
            refs = Map.copyOf(refs);
            objects = Map.copyOf(objects);
        }
    }

    private record QueryObservation(
            String kind,
            String principalId,
            String repositoryId,
            String canonicalPath,
            String permission,
            boolean touchesGovernance) {
    }

    private record QueryEvidence(
            long pathResolution,
            long directRead,
            long directPushAdmission,
            long directPushPreReceive,
            long governance,
            List<QueryObservation> observations) {

        private QueryEvidence {
            observations = List.copyOf(observations);
        }

        private int observationCount() {
            return observations.size();
        }
    }

    private record ApplicationProcessEvidence(
            String state,
            long pid,
            Instant startInstant,
            int generation,
            String launcherClass,
            String evidenceInitializerClass,
            String applicationSourceClass,
            String runtimeBeanClass,
            boolean running,
            boolean contextCloseCompleted,
            String configurationFingerprint,
            String classpathSha256,
            int classpathEntries,
            String javaVersion,
            QueryEvidence queries) {
    }

    private record LaunchedProcess(
            int generation,
            Process process,
            Path evidenceFile,
            Path outputLog,
            List<String> command) {

        private LaunchedProcess {
            command = List.copyOf(command);
        }
    }

    private record NetworkInvocation(
            String operation,
            int generation,
            Path workingDirectory,
            List<String> command,
            String gitSshCommand,
            String knownHostsSha256,
            String output) {

        private NetworkInvocation {
            command = List.copyOf(command);
        }
    }

    private record ProcessResult(int exitCode, String output, boolean timedOut) {
    }
}
