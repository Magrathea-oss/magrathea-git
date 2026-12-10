package works.magrathea.git.acceptance.sshsvc005;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.bootstrap.SshGitProvisionCommand;

/** External OpenSSH/Git acceptance harness for the production REQ-SSH-SVC-005 lifecycle. */
final class RealRestrictedSshGitAcceptanceHarness implements AutoCloseable {

    private static final Duration COMMAND_TIMEOUT = Duration.ofSeconds(20);
    private static final Duration SOCKET_TIMEOUT = Duration.ofSeconds(3);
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
    private static final String RUNTIME_CLASS =
            "works.magrathea.git.bootstrap.ProductionSshGitServer";
    private static final String README = "README.md";
    private static final String FIRST_CONTENT =
            "# Road Runner\n\nProvisioned through restricted SSH.\n";
    private static final String SECOND_CONTENT = FIRST_CONTENT
            + "\nFast-forwarded through external Git.\n";

    private final Path scenarioRoot;
    private final Path dataDirectory;
    private final Path clientsDirectory;
    private final Path clientHome;
    private final Path clientPrivateKey;
    private final Path clientPublicKey;
    private final Path firstWorkspace;
    private final Path secondWorkspace;
    private final List<ClientInvocation> clientNetworkInvocations = new ArrayList<>();

    private Path hostPrivateKey;
    private Path hostPublicKey;
    private Path knownHosts;
    private String canonicalRepositoryPath;
    private String principalId;
    private UUID repositoryId;
    private String bindHost;
    private int bindPort;
    private String advertisedHost;
    private int advertisedPort;
    private String advertisedUri;
    private String transportUsername;
    private String gitSshCommand;
    private ConfigurableApplicationContext applicationContext;
    private Object productionRuntime;
    private String firstCommitId;
    private String secondCommitId;
    private String firstPushOutput;
    private String secondPushOutput;
    private String pullOutput;

    RealRestrictedSshGitAcceptanceHarness() throws IOException {
        Path target = Path.of("target").toAbsolutePath().normalize();
        Files.createDirectories(target);
        scenarioRoot = Files.createTempDirectory(target, "req-ssh-svc-005-");
        Files.setPosixFilePermissions(scenarioRoot, OWNER_DIRECTORY_PERMISSIONS);
        dataDirectory = scenarioRoot.resolve("installation-data");
        clientsDirectory = scenarioRoot.resolve("clients");
        clientHome = clientsDirectory.resolve("home");
        clientPrivateKey = clientsDirectory.resolve("alice-ed25519");
        clientPublicKey = clientsDirectory.resolve("alice-ed25519.pub");
        firstWorkspace = clientsDirectory.resolve("first-clone");
        secondWorkspace = clientsDirectory.resolve("second-clone");
    }

    void provisionOwnerOnlyRepository(String repositoryPath, String principal) throws Exception {
        canonicalRepositoryPath = requireText(repositoryPath, "repositoryPath");
        principalId = requireText(principal, "principal");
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
                        "-C", principalId, "-f", clientPrivateKey.toString())),
                "OpenSSH client-key generation");
        Files.setPosixFilePermissions(clientPrivateKey, OWNER_FILE_PERMISSIONS);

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
                        "--principal", principalId,
                        "--public-key-file", clientPublicKey.toString()
                    },
                    InputStream.nullInputStream(),
                    output,
                    error);
        }
        requireEquals(0, exitCode,
                "Production provisioning failed: " + standardError.toString(StandardCharsets.UTF_8));
        Matcher result = PROVISIONED_REPOSITORY.matcher(
                standardOutput.toString(StandardCharsets.UTF_8));
        require(result.matches(), "Provisioning did not report one stable repository UUID");
        repositoryId = UUID.fromString(result.group(1));

        try (Repository repository = openServerRepository()) {
            require(repository.isBare(), "Provisioning did not create a bare repository");
            requireEquals(Constants.R_HEADS + "main", repository.getFullBranch(),
                    "Provisioning did not preserve the symbolic main HEAD");
            require(repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).isEmpty(),
                    "The provisioned repository was not empty");
        }
        requireOwnerOnlyTree(dataDirectory);
    }

    void verifyProvisionedIdentityPermissionsAndHostKey(
            String expectedPrincipal,
            String readPermission,
            String pushPermission) throws Exception {
        requireEquals(principalId, expectedPrincipal, "Provisioned writer principal");
        requireEquals("REPOSITORY_READ", readPermission, "Direct read permission name");
        requireEquals("REPOSITORY_PUSH", pushPermission, "Direct push permission name");
        requireEquals(
                List.of("REPOSITORY_PUSH", "REPOSITORY_READ"),
                queryStrings(
                        catalogDatabase(),
                        """
                        SELECT permission
                        FROM current_repository_permission_grant
                        WHERE principal_id = ? AND repository_id = ?
                        ORDER BY permission
                        """,
                        principalId,
                        repositoryId.toString()),
                "Provisioned exact direct grants");
        requireEquals(
                List.of(principalId),
                queryStrings(
                        keyDatabase(),
                        "SELECT principal FROM ssh_public_key WHERE active = 1",
                        null,
                        null),
                "Provisioned active SSH key principal");
        requireEquals(
                List.of(repositoryId.toString()),
                queryStrings(
                        catalogDatabase(),
                        "SELECT repository_id FROM catalog_repository WHERE canonical_path = ?",
                        canonicalRepositoryPath,
                        null),
                "Canonical path-to-stable-UUID mapping");
        requireEquals(
                0L,
                queryCount(catalogDatabase(), "SELECT COUNT(*) FROM repository_governance_metadata"),
                "Ungoverned repository metadata count");

        hostPrivateKey = dataDirectory.resolve("ssh-host-ed25519");
        hostPublicKey = dataDirectory.resolve("ssh-host-ed25519.pub");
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
        requireOwnerOnlyTree(dataDirectory);
    }

    void configureEndpoint(String bindAddress, String advertisedAddress) throws IOException {
        HostAndPort bind = HostAndPort.parse(bindAddress);
        HostAndPort advertised = HostAndPort.parse(advertisedAddress);
        bindHost = bind.host();
        bindPort = bind.port();
        advertisedHost = advertised.host();
        advertisedPort = advertised.port();
        requireEquals("127.0.0.1", bindHost, "Restricted SSH bind host");
        requireEquals(29418, bindPort, "Restricted SSH bind port");
        requireEquals(bind, advertised, "Advertised SSH endpoint");
        try (ServerSocket probe = new ServerSocket()) {
            probe.setReuseAddress(false);
            probe.bind(new InetSocketAddress(bindHost, bindPort));
        }
        advertisedUri = "ssh://git@" + advertisedHost + ":" + advertisedPort
                + "/~/" + canonicalRepositoryPath + ".git";
    }

    void configureExternalGitClients(String expectedPrincipal) throws Exception {
        requireEquals(principalId, expectedPrincipal, "External-client principal");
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
        require(Files.notExists(firstWorkspace) && Files.notExists(secondWorkspace),
                "Client workspaces were not clean before clone");
        require(!clientPrivateKey.startsWith(dataDirectory)
                        && !clientsDirectory.startsWith(dataDirectory),
                "Client material overlaps server data");
    }

    void requireFixedTransportUsername(String username) {
        transportUsername = requireText(username, "transport username");
        requireEquals("git", transportUsername, "Fixed SSH transport username");
        require(advertisedUri.startsWith("ssh://git@"),
                "Advertised URI did not use the fixed transport username");
    }

    void configureStrictKnownHost(String address) throws Exception {
        requireEquals(advertisedHost + ":" + advertisedPort, address,
                "Strict known-host endpoint");
        String[] publicKey = Files.readString(hostPublicKey, StandardCharsets.US_ASCII)
                .strip()
                .split("\\s+");
        require(publicKey.length >= 2, "Persistent host public key was malformed");
        knownHosts = clientsDirectory.resolve("known_hosts");
        Files.writeString(
                knownHosts,
                "[" + advertisedHost + "]:" + advertisedPort + " "
                        + publicKey[0] + " " + publicKey[1] + System.lineSeparator(),
                StandardCharsets.US_ASCII);
        Files.setPosixFilePermissions(knownHosts, OWNER_FILE_PERMISSIONS);

        String hostFingerprint = fingerprint(hostPublicKey);
        String pinnedFingerprint = fingerprint(knownHosts);
        requireEquals(hostFingerprint, pinnedFingerprint,
                "Strict known-host fingerprint pin");
        gitSshCommand = gitSshCommand(knownHosts);
        require(gitSshCommand.contains("StrictHostKeyChecking=yes")
                        && gitSshCommand.contains("UserKnownHostsFile=")
                        && gitSshCommand.contains("GlobalKnownHostsFile=/dev/null")
                        && gitSshCommand.contains("IdentitiesOnly=yes")
                        && gitSshCommand.contains("PreferredAuthentications=publickey"),
                "External Git did not receive strict OpenSSH host/authentication settings");
    }

    void startApplication() {
        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setRegisterShutdownHook(false);
        application.setDefaultProperties(productionProperties());
        applicationContext = application.run();
        try {
            Class<?> runtimeType = Class.forName(
                    RUNTIME_CLASS, true, applicationContext.getClassLoader());
            Map<String, ?> runtimes = applicationContext.getBeansOfType(runtimeType);
            requireEquals(1, runtimes.size(),
                    "Exactly one production restricted SSH lifecycle bean");
            productionRuntime = runtimes.values().iterator().next();
            require((boolean) invoke(productionRuntime, "isRunning"),
                    "Production restricted SSH lifecycle did not start");
        } catch (ClassNotFoundException absentRuntime) {
            throw new AssertionError(
                    "Packaged production restricted SSH listener is absent", absentRuntime);
        }
    }

    void requireRealRestrictedSocket() throws Exception {
        require(productionRuntime != null, "Production restricted SSH runtime");
        requireEquals(bindHost, invoke(productionRuntime, "boundHost"),
                "Production SSH bound host");
        requireEquals(bindPort, invoke(productionRuntime, "boundPort"),
                "Production SSH bound port");
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(bindHost, bindPort), (int) SOCKET_TIMEOUT.toMillis());
            require(socket.isConnected(), "External TCP connection did not reach the SSH listener");
        }
        proveStrictHostVerificationRejectsWrongKey();
    }

    void requireAdvertisedCloneUri(String expectedUri) {
        requireEquals(expectedUri, advertisedUri, "Scenario advertised clone URI");
        requireEquals(
                expectedUri,
                invoke(productionRuntime, "advertisedCloneUri", canonicalRepositoryPath),
                "Production advertised clone URI");
    }

    void firstClientClonesEmptyRepository() throws Exception {
        ProcessResult clone = runGitNetwork(
                clientsDirectory,
                List.of("git", "clone", "--", advertisedUri, firstWorkspace.toString()));
        requireSuccess(clone, "first external clone");
        require(Files.isDirectory(firstWorkspace.resolve(".git"), NOFOLLOW_LINKS),
                "First external clone did not create a Git worktree");
        requireEquals("main", gitOutput(firstWorkspace, "symbolic-ref", "--short", "HEAD"),
                "Empty clone branch");
        configureCommitter(firstWorkspace);
    }

    void firstClientCommitsAndPushes(String message, String branch, String refName)
            throws Exception {
        requireEquals("Add road-runner README", message, "First commit message");
        requireEquals("main", branch, "First commit branch");
        requireEquals(Constants.R_HEADS + "main", refName, "First pushed ref");
        Files.writeString(firstWorkspace.resolve(README), FIRST_CONTENT, StandardCharsets.UTF_8);
        requireSuccess(runGitLocal(firstWorkspace, "git", "add", "--", README),
                "first git add");
        requireSuccess(runGitLocal(firstWorkspace, "git", "commit", "-m", message),
                "first local commit");
        firstCommitId = gitOutput(firstWorkspace, "rev-parse", "HEAD");
        requireObjectId(firstCommitId, "first commit object ID");
        requireEquals(message, gitOutput(firstWorkspace, "show", "-s", "--format=%s", "HEAD"),
                "First local commit message");
        requireEquals(FIRST_CONTENT,
                gitOutputPreservingNewline(firstWorkspace, "show", "HEAD:" + README),
                "First local commit content");
        ProcessResult push = runGitNetwork(
                firstWorkspace,
                List.of("git", "push", "--porcelain", "origin", refName + ":" + refName));
        firstPushOutput = push.output();
        requireSuccess(push, "first one-ref push");
    }

    void requireFirstPush(String refName) throws Exception {
        requireEquals(Constants.R_HEADS + "main", refName, "First accepted ref");
        require(firstPushOutput != null && firstPushOutput.contains(refName),
                "Git did not report the exact first pushed ref");
        requireServerCommit(refName, firstCommitId, "Add road-runner README", FIRST_CONTENT, null);
    }

    void secondClientClones() throws Exception {
        ProcessResult clone = runGitNetwork(
                clientsDirectory,
                List.of("git", "clone", "--", advertisedUri, secondWorkspace.toString()));
        requireSuccess(clone, "second external clone");
        configureCommitter(secondWorkspace);
    }

    void requireSecondClone(String branch, String message) throws Exception {
        requireEquals("main", branch, "Second clone branch");
        requireEquals("Add road-runner README", message, "Second clone expected message");
        requireEquals(branch, gitOutput(secondWorkspace, "branch", "--show-current"),
                "Second clone checked-out branch");
        requireEquals(firstCommitId, gitOutput(secondWorkspace, "rev-parse", "HEAD"),
                "Second clone commit object ID");
        requireEquals(message,
                gitOutput(secondWorkspace, "show", "-s", "--format=%s", "HEAD"),
                "Second clone commit message");
        requireEquals(FIRST_CONTENT,
                Files.readString(secondWorkspace.resolve(README), StandardCharsets.UTF_8),
                "Second clone README content");
    }

    void firstClientPushesDescendant(String message, String refName) throws Exception {
        requireEquals("Extend road-runner README", message, "Descendant commit message");
        requireEquals(Constants.R_HEADS + "main", refName, "Descendant pushed ref");
        Files.writeString(firstWorkspace.resolve(README), SECOND_CONTENT, StandardCharsets.UTF_8);
        requireSuccess(runGitLocal(firstWorkspace, "git", "add", "--", README),
                "descendant git add");
        requireSuccess(runGitLocal(firstWorkspace, "git", "commit", "-m", message),
                "descendant local commit");
        secondCommitId = gitOutput(firstWorkspace, "rev-parse", "HEAD");
        requireObjectId(secondCommitId, "descendant commit object ID");
        requireEquals(firstCommitId, gitOutput(firstWorkspace, "rev-parse", "HEAD^"),
                "Descendant commit parent");
        ProcessResult push = runGitNetwork(
                firstWorkspace,
                List.of("git", "push", "--porcelain", "origin", refName + ":" + refName));
        secondPushOutput = push.output();
        requireSuccess(push, "descendant one-ref push");
        require(secondPushOutput.contains(refName),
                "Git did not report the exact descendant pushed ref");
        requireServerCommit(
                refName, secondCommitId, message, SECOND_CONTENT, firstCommitId);
    }

    void secondClientExecutes(String command) throws Exception {
        requireEquals("git pull --ff-only", command, "Second client command");
        ProcessResult pull = runGitNetwork(
                secondWorkspace, List.of("git", "pull", "--ff-only"));
        pullOutput = pull.output();
        requireSuccess(pull, "external git pull --ff-only");
    }

    void requireFastForward(String message) throws Exception {
        requireEquals("Extend road-runner README", message, "Fast-forwarded commit message");
        require(pullOutput != null
                        && (pullOutput.contains("Fast-forward") || pullOutput.contains("Updating")),
                "git pull --ff-only did not report a fast-forward");
        requireEquals(secondCommitId, gitOutput(secondWorkspace, "rev-parse", "HEAD"),
                "Fast-forwarded object ID");
        requireEquals(message,
                gitOutput(secondWorkspace, "show", "-s", "--format=%s", "HEAD"),
                "Fast-forwarded commit message");
        requireEquals(SECOND_CONTENT,
                Files.readString(secondWorkspace.resolve(README), StandardCharsets.UTF_8),
                "Fast-forwarded README content");
        ProcessResult ancestor = runGitLocal(
                secondWorkspace, "git", "merge-base", "--is-ancestor", firstCommitId, secondCommitId);
        requireSuccess(ancestor, "fast-forward ancestry proof");
    }

    void requireCurrentDirectReadChecks(String expectedPrincipal, String permission) {
        requireEquals(principalId, expectedPrincipal, "Read-query principal");
        requireEquals("REPOSITORY_READ", permission, "Read-query permission");
        Object evidence = invoke(productionRuntime, "queryEvidence");
        requireEquals(3, intValue(evidence, "readPermissionQueries"),
                "Current direct read-query count");
        requireEquals(5, intValue(evidence, "pathResolutionQueries"),
                "Canonical path-resolution count");
        requireQueryObservations(
                evidence, "DIRECT_READ", 3, expectedPrincipal, permission);
        requireResolutionObservations(evidence, 5);
    }

    void requireCurrentDirectPushChecks(String expectedPrincipal, String permission) {
        requireEquals(principalId, expectedPrincipal, "Push-query principal");
        requireEquals("REPOSITORY_PUSH", permission, "Push-query permission");
        Object evidence = invoke(productionRuntime, "queryEvidence");
        requireEquals(2, intValue(evidence, "pushAdmissionQueries"),
                "Current direct push service-admission query count");
        requireEquals(2, intValue(evidence, "pushPreReceiveQueries"),
                "Current direct push pre-receive query count");
        requireQueryObservations(
                evidence, "DIRECT_PUSH_ADMISSION", 2, expectedPrincipal, permission);
        requireQueryObservations(
                evidence, "DIRECT_PUSH_PRE_RECEIVE", 2, expectedPrincipal, permission);
    }

    void requireZeroGovernanceQueries() throws SQLException {
        Object evidence = invoke(productionRuntime, "queryEvidence");
        requireEquals(0, intValue(evidence, "governanceQueries"),
                "Runtime governance-query count");
        for (Object observation : listValue(evidence, "observations")) {
            require(!(boolean) invoke(observation, "touchesGovernance"),
                    "SSH runtime issued a governance query");
        }
        requireEquals(
                0L,
                queryCount(catalogDatabase(), "SELECT COUNT(*) FROM repository_governance_metadata"),
                "Governance metadata created by the SSH runtime");
    }

    void requireSocketIsolation() throws Exception {
        requireEquals(5, clientNetworkInvocations.size(),
                "Scenario external Git network-operation count");
        for (ClientInvocation invocation : clientNetworkInvocations) {
            require(!invocation.workingDirectory().startsWith(dataDirectory),
                    "A client operation ran inside server data");
            require(invocation.command().stream()
                            .noneMatch(argument -> argument.contains(dataDirectory.toString())),
                    "A client command received the server-data path");
            requireEquals(gitSshCommand, invocation.gitSshCommand(),
                    "A client operation bypassed strict OpenSSH configuration");
            require(!invocation.output().contains(dataDirectory.toString()),
                    "A client response disclosed the server-data path");
        }
        require(!firstWorkspace.startsWith(dataDirectory)
                        && !secondWorkspace.startsWith(dataDirectory),
                "Client workspaces overlap server data");
        requireEquals(advertisedUri, gitOutput(firstWorkspace, "remote", "get-url", "origin"),
                "First client origin URI");
        requireEquals(advertisedUri, gitOutput(secondWorkspace, "remote", "get-url", "origin"),
                "Second client origin URI");
        require(Files.notExists(firstWorkspace.resolve(".git/objects/info/alternates"))
                        && Files.notExists(secondWorkspace.resolve(".git/objects/info/alternates")),
                "A client received direct server-object storage access");
        requireOwnerOnlyTree(dataDirectory);
    }

    void requireRestrictedSurface() throws Exception {
        int repositoryQueriesBefore = listValue(
                invoke(productionRuntime, "queryEvidence"), "observations").size();
        ProcessResult shell = runExternalSsh(List.of("-T"), null, true);
        requireRejected(shell, "interactive shell");

        for (PathProbe probe : List.of(
                new PathProbe(
                        "absolute server filesystem path",
                        "git-upload-pack '/srv/git/private/road-runner.git'"),
                new PathProbe(
                        "repository traversal path",
                        "git-upload-pack '../../private/road-runner.git'"),
                new PathProbe(
                        "non-transport tilde path",
                        "git-upload-pack '~alice/private/road-runner.git'"))) {
            ProcessResult rejected = runExternalSsh(List.of("-T"), probe.command(), true);
            requireRejected(rejected, probe.description());
            require(rejected.output().contains("SSH request rejected")
                            && !rejected.output().contains(dataDirectory.toString()),
                    "Unsafe raw path did not receive the generic restricted response: "
                            + probe.description());
        }

        ProcessResult pty = runExternalSsh(List.of("-tt"), null, true);
        requireRejected(pty, "PTY request");

        ProcessResult subsystem = runExternalSsh(List.of("-s"), "sftp", true);
        requireRejected(subsystem, "SSH subsystem");

        ProcessResult password = runExternalSsh(
                List.of(
                        "-T",
                        "-o", "PubkeyAuthentication=no",
                        "-o", "PreferredAuthentications=password",
                        "-o", "PasswordAuthentication=yes",
                        "-o", "NumberOfPasswordPrompts=0"),
                null,
                false);
        requireRejected(password, "password authentication");

        ProcessResult forwarding = runExternalSsh(
                List.of(
                        "-N",
                        "-o", "ExitOnForwardFailure=yes",
                        "-R", "0:127.0.0.1:9"),
                null,
                true);
        requireRejected(forwarding, "remote forwarding");
        int repositoryQueriesAfter = listValue(
                invoke(productionRuntime, "queryEvidence"), "observations").size();
        requireEquals(repositoryQueriesBefore, repositoryQueriesAfter,
                "Restricted-surface probes reached repository access");
        requireOwnerOnlyTree(dataDirectory);
    }

    @Override
    public void close() throws Exception {
        Throwable failure = null;
        if (applicationContext != null) {
            try {
                applicationContext.close();
            } catch (Throwable closeFailure) {
                failure = closeFailure;
            }
        }
        try {
            deleteDirectory(scenarioRoot);
        } catch (Throwable cleanupFailure) {
            if (failure == null) {
                failure = cleanupFailure;
            } else {
                failure.addSuppressed(cleanupFailure);
            }
        }
        if (failure instanceof Exception exception) {
            throw exception;
        }
        if (failure instanceof Error error) {
            throw error;
        }
    }

    private Map<String, Object> productionProperties() {
        Map<String, Object> properties = new HashMap<>();
        properties.put("spring.main.banner-mode", "off");
        properties.put("logging.level.root", "OFF");
        properties.put("magrathea.ssh-git.enabled", "true");
        properties.put("magrathea.ssh-git.data-directory", dataDirectory.toString());
        properties.put("magrathea.ssh-git.bind-host", bindHost);
        properties.put("magrathea.ssh-git.bind-port", Integer.toString(bindPort));
        properties.put("magrathea.ssh-git.advertised-host", advertisedHost);
        properties.put("magrathea.ssh-git.advertised-port", Integer.toString(advertisedPort));
        properties.put("magrathea.ssh-git.host-key-path", hostPrivateKey.toString());
        properties.put("magrathea.ssh-git.request.thread-cap", "2");
        properties.put("magrathea.ssh-git.request.queue-cap", "16");
        properties.put("magrathea.ssh-git.upload-pack.thread-cap", "2");
        properties.put("magrathea.ssh-git.upload-pack.queue-cap", "8");
        properties.put("magrathea.ssh-git.receive-pack.thread-cap", "1");
        properties.put("magrathea.ssh-git.receive-pack.queue-cap", "4");
        return Map.copyOf(properties);
    }

    private void proveStrictHostVerificationRejectsWrongKey() throws Exception {
        Path wrongKey = clientsDirectory.resolve("wrong-host-ed25519");
        requireSuccess(runProcess(
                clientsDirectory,
                Map.of(),
                COMMAND_TIMEOUT,
                List.of(
                        "ssh-keygen", "-q", "-t", "ed25519", "-N", "",
                        "-C", "wrong-host", "-f", wrongKey.toString())),
                "wrong known-host fixture generation");
        String[] wrongPublicKey = Files.readString(
                        Path.of(wrongKey + ".pub"), StandardCharsets.US_ASCII)
                .strip()
                .split("\\s+");
        Path wrongKnownHosts = clientsDirectory.resolve("wrong_known_hosts");
        Files.writeString(
                wrongKnownHosts,
                "[" + advertisedHost + "]:" + advertisedPort + " "
                        + wrongPublicKey[0] + " " + wrongPublicKey[1] + System.lineSeparator(),
                StandardCharsets.US_ASCII);
        Files.setPosixFilePermissions(wrongKnownHosts, OWNER_FILE_PERMISSIONS);
        Map<String, String> environment = gitEnvironment(gitSshCommand(wrongKnownHosts));
        ProcessResult rejected = runProcess(
                clientsDirectory,
                environment,
                COMMAND_TIMEOUT,
                List.of("git", "ls-remote", "--refs", advertisedUri, Constants.R_HEADS + "main"));
        requireRejected(rejected, "wrong strict known-host fingerprint");
        require(rejected.output().contains("Host key verification failed")
                        || rejected.output().contains("REMOTE HOST IDENTIFICATION HAS CHANGED"),
                "Strict host-key mismatch was not enforced by OpenSSH");
        Object evidence = invoke(productionRuntime, "queryEvidence");
        requireEquals(0, intValue(evidence, "pathResolutionQueries"),
                "Wrong-host probe crossed SSH authentication into repository access");
    }

    private ProcessResult runGitNetwork(Path workingDirectory, List<String> command)
            throws Exception {
        ProcessResult result = runProcess(
                workingDirectory,
                gitEnvironment(gitSshCommand),
                COMMAND_TIMEOUT,
                command);
        clientNetworkInvocations.add(new ClientInvocation(
                workingDirectory,
                List.copyOf(command),
                gitSshCommand,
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
        ProcessResult result = runGitLocal(workingDirectory, command.toArray(String[]::new));
        requireSuccess(result, "local Git inspection: " + String.join(" ", arguments));
        return result.output().strip();
    }

    private String gitOutputPreservingNewline(Path workingDirectory, String... arguments)
            throws Exception {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(List.of(arguments));
        ProcessResult result = runGitLocal(workingDirectory, command.toArray(String[]::new));
        requireSuccess(result, "local Git content inspection: " + String.join(" ", arguments));
        return result.output();
    }

    private void configureCommitter(Path workspace) throws Exception {
        requireSuccess(runGitLocal(
                workspace, "git", "config", "user.name", "SSH Acceptance"),
                "local Git user.name configuration");
        requireSuccess(runGitLocal(
                workspace, "git", "config", "user.email", "ssh-acceptance@localhost"),
                "local Git user.email configuration");
    }

    private Map<String, String> gitEnvironment(String sshCommand) {
        Map<String, String> environment = new HashMap<>();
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

    private String gitSshCommand(Path knownHostsFile) {
        return "ssh -F /dev/null"
                + " -i " + shellQuote(clientPrivateKey.toString())
                + " -o IdentitiesOnly=yes"
                + " -o BatchMode=yes"
                + " -o StrictHostKeyChecking=yes"
                + " -o UserKnownHostsFile=" + shellQuote(knownHostsFile.toString())
                + " -o GlobalKnownHostsFile=/dev/null"
                + " -o PasswordAuthentication=no"
                + " -o KbdInteractiveAuthentication=no"
                + " -o PreferredAuthentications=publickey";
    }

    private ProcessResult runExternalSsh(
            List<String> additionalOptions,
            String remoteCommand,
            boolean includeIdentity) throws Exception {
        List<String> command = new ArrayList<>();
        command.add("ssh");
        command.add("-F");
        command.add("/dev/null");
        command.add("-p");
        command.add(Integer.toString(bindPort));
        command.add("-o");
        command.add("BatchMode=yes");
        command.add("-o");
        command.add("StrictHostKeyChecking=yes");
        command.add("-o");
        command.add("UserKnownHostsFile=" + knownHosts);
        command.add("-o");
        command.add("GlobalKnownHostsFile=/dev/null");
        if (includeIdentity) {
            command.add("-i");
            command.add(clientPrivateKey.toString());
            command.add("-o");
            command.add("IdentitiesOnly=yes");
            command.add("-o");
            command.add("PreferredAuthentications=publickey");
        }
        command.addAll(additionalOptions);
        command.add(transportUsername + "@" + bindHost);
        if (remoteCommand != null) {
            command.add(remoteCommand);
        }
        return runProcess(clientsDirectory, gitEnvironment(null), Duration.ofSeconds(8), command);
    }

    private void requireServerCommit(
            String refName,
            String expectedObjectId,
            String expectedMessage,
            String expectedContent,
            String expectedParent) throws Exception {
        try (Repository repository = openServerRepository();
                RevWalk walk = new RevWalk(repository)) {
            ObjectId refObject = repository.resolve(refName);
            require(refObject != null, "Accepted server ref is absent: " + refName);
            requireEquals(expectedObjectId, refObject.name(), "Accepted server ref object ID");
            RevCommit commit = walk.parseCommit(refObject);
            requireEquals(expectedMessage, commit.getFullMessage().strip(),
                    "Accepted server commit message");
            if (expectedParent == null) {
                requireEquals(0, commit.getParentCount(), "Initial accepted commit parent count");
            } else {
                requireEquals(1, commit.getParentCount(), "Descendant accepted commit parent count");
                requireEquals(expectedParent, commit.getParent(0).name(),
                        "Descendant accepted commit parent object ID");
            }
            TreeWalk readme = TreeWalk.forPath(repository, README, commit.getTree());
            require(readme != null, "Accepted server commit did not contain README.md");
            byte[] bytes = repository.open(readme.getObjectId(0)).getBytes();
            requireEquals(expectedContent, new String(bytes, StandardCharsets.UTF_8),
                    "Accepted server commit README content");
        }
    }

    private Repository openServerRepository() throws IOException {
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8));
        Path gitDirectory = dataDirectory.resolve("hosted-repositories").resolve(encoded + ".git");
        require(Files.isDirectory(gitDirectory, NOFOLLOW_LINKS),
                "UUID-mapped bare server repository is absent");
        return new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
    }

    private void requireQueryObservations(
            Object evidence,
            String expectedKind,
            int expectedCount,
            String expectedPrincipal,
            String expectedPermission) {
        List<?> matches = listValue(evidence, "observations").stream()
                .filter(observation -> expectedKind.equals(
                        String.valueOf(invoke(observation, "kind"))))
                .toList();
        requireEquals(expectedCount, matches.size(), expectedKind + " observation count");
        for (Object observation : matches) {
            requireEquals(expectedPrincipal, invoke(observation, "principalId"),
                    expectedKind + " principal");
            requireEquals(repositoryId.toString(), invoke(observation, "repositoryId"),
                    expectedKind + " stable repository UUID");
            requireEquals(expectedPermission, invoke(observation, "permission"),
                    expectedKind + " permission");
            require(!(boolean) invoke(observation, "touchesGovernance"),
                    expectedKind + " governance isolation");
        }
    }

    private void requireResolutionObservations(Object evidence, int expectedCount) {
        List<?> matches = listValue(evidence, "observations").stream()
                .filter(observation -> "PATH_RESOLUTION".equals(
                        String.valueOf(invoke(observation, "kind"))))
                .toList();
        requireEquals(expectedCount, matches.size(), "Path-resolution observation count");
        for (Object observation : matches) {
            requireEquals(canonicalRepositoryPath, invoke(observation, "canonicalPath"),
                    "Resolved canonical repository path");
            requireEquals(repositoryId.toString(), invoke(observation, "repositoryId"),
                    "Resolved stable repository UUID");
            require(!(boolean) invoke(observation, "touchesGovernance"),
                    "Path-resolution governance isolation");
        }
    }

    private static int intValue(Object target, String method) {
        return ((Number) invoke(target, method)).intValue();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> listValue(Object target, String method) {
        return (List<Object>) invoke(target, method);
    }

    private static Object invoke(Object target, String method, Object... arguments) {
        Objects.requireNonNull(target, "reflection target");
        try {
            Method candidate = java.util.Arrays.stream(target.getClass().getMethods())
                    .filter(found -> found.getName().equals(method)
                            && found.getParameterCount() == arguments.length)
                    .findFirst()
                    .orElseThrow(() -> new NoSuchMethodException(method));
            return candidate.invoke(target, arguments);
        } catch (InvocationTargetException failure) {
            Throwable cause = failure.getCause();
            if (cause instanceof RuntimeException runtimeFailure) {
                throw runtimeFailure;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Production runtime invocation failed: " + method, cause);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Production runtime evidence is unavailable: " + method, failure);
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
        boolean completed = process.waitFor(timeout.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        if (!completed) {
            process.destroyForcibly();
            process.waitFor();
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new ProcessResult(completed ? process.exitValue() : 124, output, !completed);
    }

    private static String fingerprint(Path keyFile) throws Exception {
        ProcessResult result = runProcess(
                keyFile.getParent(),
                Map.of(),
                COMMAND_TIMEOUT,
                List.of("ssh-keygen", "-l", "-E", "sha256", "-f", keyFile.toString()));
        requireSuccess(result, "OpenSSH SHA-256 fingerprint");
        return java.util.Arrays.stream(result.output().strip().split("\\s+"))
                .filter(token -> token.startsWith("SHA256:"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("ssh-keygen did not report a SHA-256 fingerprint"));
    }

    private static List<String> queryStrings(
            Path database,
            String sql,
            String firstParameter,
            String secondParameter) throws SQLException {
        List<String> values = new ArrayList<>();
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.prepareStatement(sql)) {
            if (firstParameter != null) {
                statement.setString(1, firstParameter);
            }
            if (secondParameter != null) {
                statement.setString(2, secondParameter);
            }
            try (var result = statement.executeQuery()) {
                while (result.next()) {
                    values.add(result.getString(1));
                }
            }
        }
        return List.copyOf(values);
    }

    private static long queryCount(Path database, String sql) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement();
                var result = statement.executeQuery(sql)) {
            return result.getLong(1);
        }
    }

    private Path catalogDatabase() {
        return dataDirectory.resolve("namespace-catalog.sqlite");
    }

    private Path keyDatabase() {
        return dataDirectory.resolve("ssh-public-keys.sqlite");
    }

    private static void requireOwnerOnlyTree(Path root) throws IOException {
        PosixFileAttributes rootAttributes = Files.readAttributes(
                root, PosixFileAttributes.class, NOFOLLOW_LINKS);
        try (var paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                require(!Files.isSymbolicLink(path), "Server data contains a symbolic link");
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, NOFOLLOW_LINKS);
                requireEquals(rootAttributes.owner(), attributes.owner(),
                        "Server-data owner for " + path.getFileName());
                Set<PosixFilePermission> expected = attributes.isDirectory()
                        ? OWNER_DIRECTORY_PERMISSIONS
                        : OWNER_FILE_PERMISSIONS;
                requireEquals(expected, attributes.permissions(),
                        "Owner-only server-data permissions for " + path.getFileName());
                require(attributes.isDirectory() || attributes.isRegularFile(),
                        "Server data contains a non-file, non-directory node");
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

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static void requireObjectId(String value, String description) {
        require(value != null && value.matches("[0-9a-f]{40}"),
                description + " was not an exact SHA-1 object ID: " + value);
    }

    private static String requireText(String value, String description) {
        require(value != null && !value.isBlank(), description + " must not be blank");
        return value;
    }

    private static void requireSuccess(ProcessResult result, String operation) {
        require(!result.timedOut() && result.exitCode() == 0,
                operation + " failed (exit=" + result.exitCode() + "): " + result.output());
    }

    private static void requireRejected(ProcessResult result, String operation) {
        require(!result.timedOut() && result.exitCode() != 0,
                operation + " was not rejected: " + result.output());
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireEquals(Object expected, Object actual, String description) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(description + " expected <" + expected + "> but was <" + actual + ">");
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

    private record ProcessResult(int exitCode, String output, boolean timedOut) {
    }

    private record PathProbe(String description, String command) {
    }

    private record ClientInvocation(
            Path workingDirectory,
            List<String> command,
            String gitSshCommand,
            String output) {
    }
}
