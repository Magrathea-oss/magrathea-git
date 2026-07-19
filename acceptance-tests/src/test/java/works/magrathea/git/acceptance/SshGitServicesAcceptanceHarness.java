package works.magrathea.git.acceptance;

import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.channel.ClientChannel;
import org.apache.sshd.client.channel.ClientChannelEvent;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.channel.StreamingChannel;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.domain.SshPublicKeyFingerprint;
import works.magrathea.git.identity.access.repository.application.SshPublicKeyRepository;
import works.magrathea.git.ssh.transport.application.AuthorizeSshGitServiceUseCase;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshGitServicesAuthorizationPort;
import works.magrathea.git.ssh.transport.application.SshPublicKeyAuthenticationService;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.ProposedRefUpdate;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort.Request;
import works.magrathea.git.ssh.transport.application.SshRepositoryResolverPort;
import works.magrathea.git.ssh.transport.infrastructure.EmbeddedSshServerHarness;
import works.magrathea.git.ssh.transport.infrastructure.LocalBareSshGitProtocolAdapter;
import works.magrathea.git.ssh.transport.infrastructure.MagratheaPublickeyAuthenticator;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;
import works.magrathea.git.ssh.transport.infrastructure.SshGitCommandFactory;

/** Real SSH/JGit acceptance harness for REQ-SSH-SVC-001 through REQ-SSH-SVC-004. */
final class SshGitServicesAcceptanceHarness implements AutoCloseable {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final String GENERIC_REJECTION = "SSH request rejected\n";
    private static final String MAIN_REF = Constants.R_HEADS + "main";
    private static final PersonIdent COMMITTER = new PersonIdent(
            "SSH Acceptance", "ssh-acceptance@localhost", Instant.EPOCH, ZoneOffset.UTC);

    private final Path database;
    private final Path repositoriesRoot;
    private final SshPublicKeyRepository keyRepository;
    private final Scheduler scheduler;
    private final EmbeddedSshServerHarness server;
    private final KeyPair clientKeyPair;
    private final Map<String, String> namespaceToRepository = new ConcurrentHashMap<>();
    private final Map<String, Map<String, Permission>> permissions = new ConcurrentHashMap<>();
    private final AtomicInteger resolverInvocations = new AtomicInteger();
    private final AtomicInteger authorizationInvocations = new AtomicInteger();
    private final AtomicInteger storageInvocations = new AtomicInteger();
    private final AtomicInteger policyInvocations = new AtomicInteger();

    private volatile SshGitProtocolPort.Request lastProtocolRequest;
    private volatile Throwable protocolFailure;
    private volatile Request lastPolicyRequest;
    private volatile RequestKind requestKind;
    private volatile int exitCode = 255;
    private volatile String publicResponse = "";
    private volatile List<String> advertisedLines = List.of();
    private volatile byte[] protocolResponse = new byte[0];
    private volatile String requestedObjectId;
    private volatile String existingObjectId;
    private volatile String proposedObjectId;
    private volatile String fixtureRepositoryId;

    SshGitServicesAcceptanceHarness() throws Exception {
        database = Files.createTempFile("req-ssh-svc-", ".sqlite");
        repositoriesRoot = Files.createTempDirectory("req-ssh-svc-repos-");
        clientKeyPair = generateRsaKeyPair();
        keyRepository = new SqliteSshPublicKeyRepository("jdbc:sqlite:" + database, 1, 16);
        keyRepository.initialize().block();
        var authenticationService = new SshPublicKeyAuthenticationService(keyRepository);
        var authenticator = new MagratheaPublickeyAuthenticator(authenticationService);
        scheduler = Schedulers.newBoundedElastic(2, 32, "ssh-git-services-acceptance");

        SshRepositoryResolverPort resolver = repositoryPath -> Mono.defer(() -> {
            resolverInvocations.incrementAndGet();
            return Mono.justOrEmpty(namespaceToRepository.get(repositoryPath.value()));
        });
        SshGitServicesAuthorizationPort authorization = new SshGitServicesAuthorizationPort() {
            @Override
            public Mono<Boolean> mayRead(String principalId, String repositoryId) {
                return Mono.fromSupplier(() -> {
                    authorizationInvocations.incrementAndGet();
                    Permission permission = permission(principalId, repositoryId);
                    return permission == Permission.READ || permission == Permission.WRITE;
                });
            }

            @Override
            public Mono<Boolean> mayWrite(String principalId, String repositoryId) {
                return Mono.fromSupplier(() -> {
                    authorizationInvocations.incrementAndGet();
                    return permission(principalId, repositoryId) == Permission.WRITE;
                });
            }
        };
        SshReceivePackPolicyPort policy = request -> {
            policyInvocations.incrementAndGet();
            lastPolicyRequest = request;
            return SshReceivePackPolicyPort.Admission.deny();
        };
        SshGitProtocolPort localProtocol = new LocalBareSshGitProtocolAdapter(
                repositoriesRoot, policy, scheduler);
        SshGitProtocolPort recordingProtocol = request -> Mono.defer(() -> {
            storageInvocations.incrementAndGet();
            lastProtocolRequest = request;
            return localProtocol.execute(request).doOnError(failure -> protocolFailure = failure);
        });
        var useCase = new AuthorizeSshGitServiceUseCase(resolver, authorization);
        var commandFactory = new SshGitCommandFactory(useCase, recordingProtocol, scheduler);
        server = new EmbeddedSshServerHarness(authenticator, commandFactory);
    }

    void identifyPrincipal(String principalId) {
        SshPublicKey key = new SshPublicKey("ssh-rsa", clientKeyPair.getPublic().getEncoded());
        SshPublicKeyFingerprint fingerprint = key.fingerprint();
        keyRepository.save(key, fingerprint, principalId, true).block();
    }

    void resolve(String namespacePath, String repositoryId) throws Exception {
        namespaceToRepository.put(namespacePath, repositoryId);
        createExistingRepository(repositoryId);
    }

    void grantRead(String principalId, String repositoryId) {
        permissions.computeIfAbsent(repositoryId, ignored -> new ConcurrentHashMap<>())
                .put(principalId, Permission.READ);
    }

    void grantWrite(String principalId, String repositoryId) {
        permissions.computeIfAbsent(repositoryId, ignored -> new ConcurrentHashMap<>())
                .put(principalId, Permission.WRITE);
    }

    void request(String command) {
        if (command.startsWith("git-upload-pack ")) {
            executeUploadPack(command);
        } else if (command.startsWith("git-receive-pack ")) {
            executeReceivePack(command);
        } else {
            executeRejectedExec(command);
        }
    }

    void requestUploadPack(String repositoryPath) {
        executeRejectedExec("git-upload-pack '" + repositoryPath + "'");
    }

    void requestUploadPackWithNul() {
        executeRejectedExec("git-upload-pack 'private/secret\0.git'");
    }

    void requestInteractiveShell() {
        executeShell(false);
    }

    void requestPty() {
        executeShell(true);
    }

    void assertUploadPackStarted(String repositoryId) {
        assertExitSuccess("upload-pack");
        assertProtocolInvocation(SshGitCommand.UPLOAD_PACK, repositoryId);
    }

    void assertReceivePackStarted(String repositoryId) {
        assertExitSuccess("receive-pack");
        assertProtocolInvocation(SshGitCommand.RECEIVE_PACK, repositoryId);
    }

    void assertAdvertisedRefsAndObjectNegotiation() {
        boolean advertisedMain = advertisedLines.stream()
                .anyMatch(line -> line.startsWith(existingObjectId + " " + MAIN_REF));
        if (!advertisedMain) {
            throw new AssertionError("Expected the existing main ref in upload-pack advertisement");
        }
        if (!existingObjectId.equals(requestedObjectId)) {
            throw new AssertionError("The client did not request the advertised object");
        }
        if (indexOf(protocolResponse, "PACK".getBytes(StandardCharsets.US_ASCII)) < 0) {
            throw new AssertionError("Upload-pack did not return a real Git pack for the requested object");
        }
    }

    void assertProposedUpdatesReachedPolicy() throws Exception {
        if (policyInvocations.get() != 1 || lastPolicyRequest == null) {
            throw new AssertionError("Expected exactly one receive-pack policy invocation");
        }
        if (!"alice".equals(lastPolicyRequest.principalId())
                || !fixtureRepositoryId.equals(lastPolicyRequest.repositoryId())) {
            throw new AssertionError("Policy did not receive the authenticated principal and stable repository ID");
        }
        List<ProposedRefUpdate> commands = lastPolicyRequest.commands();
        if (commands.size() != 1) {
            throw new AssertionError("Expected one proposed ref update but received " + commands.size());
        }
        ProposedRefUpdate command = commands.getFirst();
        if (!MAIN_REF.equals(command.refName())
                || !existingObjectId.equals(command.oldObjectId())
                || !proposedObjectId.equals(command.newObjectId())) {
            throw new AssertionError("Policy did not receive the exact proposed old/new ref command");
        }
        String response = new String(protocolResponse, StandardCharsets.UTF_8);
        if (!response.contains("unpack ok") || !response.contains("ng " + MAIN_REF)) {
            throw new AssertionError("Receive-pack did not report the policy denial through Git protocol");
        }
        try (Repository repository = openFixtureRepository(fixtureRepositoryId)) {
            String actual = repository.exactRef(MAIN_REF).getObjectId().name();
            if (!existingObjectId.equals(actual)) {
                throw new AssertionError("Denied receive-pack command changed the protected ref");
            }
        }
    }

    void assertRejected() {
        if (exitCode == 0) {
            throw new AssertionError("Expected the SSH request to be rejected");
        }
    }

    void assertNoShellCommandExecuted() {
        if (requestKind == null || lastProtocolRequest != null || storageInvocations.get() != 0) {
            throw new AssertionError("A rejected SSH request reached executable Git or shell behavior");
        }
    }

    void assertNoRepositoryAccess() {
        if (resolverInvocations.get() != 0
                || authorizationInvocations.get() != 0
                || storageInvocations.get() != 0) {
            throw new AssertionError("Rejected input reached repository resolution, authorization, or storage");
        }
    }

    void assertNoPrivateInformationDisclosed() {
        if (!GENERIC_REJECTION.equals(publicResponse)) {
            throw new AssertionError("Unsafe path rejection did not use the one generic response");
        }
    }

    @Override
    public void close() throws Exception {
        try {
            server.close();
        } finally {
            try {
                keyRepository.close();
            } finally {
                scheduler.dispose();
                Files.deleteIfExists(database);
                deleteDirectory(repositoriesRoot);
            }
        }
    }

    private Permission permission(String principalId, String repositoryId) {
        return permissions.getOrDefault(repositoryId, Map.of()).get(principalId);
    }

    private void executeUploadPack(String command) {
        executeProtocol(command, true);
    }

    private void executeReceivePack(String command) {
        executeProtocol(command, false);
    }

    private void executeProtocol(String command, boolean uploadPack) {
        resetRequestEvidence(RequestKind.EXEC);
        SshClient client = authenticatedClient();
        try (client;
                ClientSession session = connect(client);
                ClientChannel channel = session.createExecChannel(command)) {
            channel.setStreaming(StreamingChannel.Streaming.Sync);
            channel.open().verify(TIMEOUT);
            InputStream remoteOutput = channel.getInvertedOut();
            InputStream remoteError = channel.getInvertedErr();
            OutputStream remoteInput = channel.getInvertedIn();
            advertisedLines = readAdvertisement(remoteOutput);
            if (uploadPack) {
                String mainAdvertisement = advertisedLines.stream()
                        .filter(line -> line.contains(" " + MAIN_REF))
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("No advertised main ref"));
                requestedObjectId = mainAdvertisement.substring(0, Constants.OBJECT_ID_STRING_LENGTH);
                writePacket(remoteInput, "want " + requestedObjectId + "\n");
                writeFlush(remoteInput);
                writePacket(remoteInput, "done\n");
            } else {
                writePacket(remoteInput, existingObjectId + " " + proposedObjectId + " "
                        + MAIN_REF + "\0report-status\n");
                writeFlush(remoteInput);
                writeEmptyPack(remoteInput);
            }
            remoteInput.flush();
            remoteInput.close();
            protocolResponse = remoteOutput.readAllBytes();
            byte[] errors = remoteError.readAllBytes();
            publicResponse = new String(errors, StandardCharsets.UTF_8);
            waitForExit(channel);
        } catch (Throwable failure) {
            exitCode = 255;
            publicResponse = publicResponse.isEmpty()
                    ? failure.getClass().getSimpleName()
                    : publicResponse;
        }
    }

    private void executeRejectedExec(String command) {
        resetRequestEvidence(RequestKind.EXEC);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        SshClient client = authenticatedClient();
        try (client;
                ClientSession session = connect(client);
                ClientChannel channel = session.createExecChannel(command)) {
            channel.setOut(output);
            channel.setErr(error);
            channel.open().verify(TIMEOUT);
            waitForExit(channel);
        } catch (Throwable failure) {
            exitCode = 255;
        } finally {
            publicResponse = output.toString(StandardCharsets.UTF_8)
                    + error.toString(StandardCharsets.UTF_8);
        }
    }

    private void executeShell(boolean requestPty) {
        resetRequestEvidence(requestPty ? RequestKind.PTY : RequestKind.SHELL);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        SshClient client = authenticatedClient();
        try (client;
                ClientSession session = connect(client);
                var channel = session.createShellChannel()) {
            channel.setUsePty(requestPty);
            channel.setOut(output);
            channel.setErr(error);
            channel.open().verify(TIMEOUT);
            waitForExit(channel);
        } catch (Throwable failure) {
            exitCode = 255;
        } finally {
            publicResponse = output.toString(StandardCharsets.UTF_8)
                    + error.toString(StandardCharsets.UTF_8);
        }
    }

    private SshClient authenticatedClient() {
        SshClient client = SshClient.setUpDefaultClient();
        client.setServerKeyVerifier((session, remoteAddress, serverKey) -> true);
        client.start();
        return client;
    }

    private ClientSession connect(SshClient client) throws IOException {
        ClientSession session = client.connect("git", "127.0.0.1", server.port())
                .verify(TIMEOUT)
                .getClientSession();
        session.addPublicKeyIdentity(clientKeyPair);
        session.auth().verify(TIMEOUT);
        return session;
    }

    private void waitForExit(ClientChannel channel) {
        channel.waitFor(
                List.of(ClientChannelEvent.EXIT_STATUS, ClientChannelEvent.CLOSED),
                TIMEOUT);
        Integer status = channel.getExitStatus();
        exitCode = status == null ? 255 : status;
    }

    private void assertExitSuccess(String service) {
        if (exitCode != 0) {
            throw new AssertionError("Expected " + service + " to complete but exit status was "
                    + exitCode + " (client evidence: " + publicResponse
                    + ", resolver=" + resolverInvocations.get()
                    + ", authorization=" + authorizationInvocations.get()
                    + ", storage=" + storageInvocations.get()
                    + ", protocolFailure=" + protocolFailure + ")");
        }
    }

    private void assertProtocolInvocation(SshGitCommand command, String repositoryId) {
        if (lastProtocolRequest == null
                || lastProtocolRequest.command() != command
                || !repositoryId.equals(lastProtocolRequest.repositoryId())) {
            throw new AssertionError("Git protocol did not use the resolved stable repository ID");
        }
        if (resolverInvocations.get() != 1
                || authorizationInvocations.get() != 1
                || storageInvocations.get() != 1) {
            throw new AssertionError("Expected one ordered resolver, authorization, and storage invocation");
        }
    }

    private void resetRequestEvidence(RequestKind kind) {
        requestKind = kind;
        exitCode = 255;
        publicResponse = "";
        advertisedLines = List.of();
        protocolResponse = new byte[0];
        requestedObjectId = null;
    }

    private void createExistingRepository(String repositoryId) throws Exception {
        fixtureRepositoryId = repositoryId;
        Path gitDirectory = repositoryDirectory(repositoryId);
        try (Repository repository = FileRepositoryBuilder.create(gitDirectory.toFile())) {
            repository.create(true);
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                ObjectId tree = inserter.insert(Constants.OBJ_TREE, new byte[0]);
                existingObjectId = insertCommit(inserter, tree, null, "Advertised commit").name();
                proposedObjectId = insertCommit(
                        inserter,
                        tree,
                        ObjectId.fromString(existingObjectId),
                        "Policy candidate commit").name();
                inserter.flush();
            }
            RefUpdate main = repository.updateRef(MAIN_REF);
            main.setExpectedOldObjectId(ObjectId.zeroId());
            main.setNewObjectId(ObjectId.fromString(existingObjectId));
            RefUpdate.Result result = main.update();
            if (result != RefUpdate.Result.NEW) {
                throw new IOException("Could not create acceptance main ref: " + result);
            }
            RefUpdate.Result head = repository.updateRef(Constants.HEAD).link(MAIN_REF);
            if (head != RefUpdate.Result.NEW
                    && head != RefUpdate.Result.NO_CHANGE
                    && head != RefUpdate.Result.FORCED) {
                throw new IOException("Could not link acceptance HEAD: " + head);
            }
        }
    }

    private static ObjectId insertCommit(
            ObjectInserter inserter,
            ObjectId tree,
            ObjectId parent,
            String message) throws IOException {
        CommitBuilder commit = new CommitBuilder();
        commit.setTreeId(tree);
        if (parent != null) {
            commit.setParentId(parent);
        }
        commit.setAuthor(COMMITTER);
        commit.setCommitter(COMMITTER);
        commit.setMessage(message + "\n");
        return inserter.insert(commit);
    }

    private Repository openFixtureRepository(String repositoryId) throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(repositoryDirectory(repositoryId).toFile())
                .setBare()
                .build();
    }

    private Path repositoryDirectory(String repositoryId) {
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.getBytes(StandardCharsets.UTF_8));
        return repositoriesRoot.resolve(encoded + ".git");
    }

    private static List<String> readAdvertisement(InputStream input) throws IOException {
        List<String> lines = new ArrayList<>();
        while (true) {
            int length = readPacketLength(input);
            if (length == 0) {
                return List.copyOf(lines);
            }
            if (length < 4) {
                throw new IOException("Invalid pkt-line length");
            }
            lines.add(new String(input.readNBytes(length - 4), StandardCharsets.UTF_8));
        }
    }

    private static int readPacketLength(InputStream input) throws IOException {
        byte[] header = input.readNBytes(4);
        if (header.length != 4) {
            throw new EOFException("Git service ended before a pkt-line header");
        }
        try {
            return Integer.parseInt(new String(header, StandardCharsets.US_ASCII), 16);
        } catch (NumberFormatException malformed) {
            throw new IOException("Git service did not return pkt-line protocol", malformed);
        }
    }

    private static void writePacket(OutputStream output, String payload) throws IOException {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        output.write(String.format("%04x", bytes.length + 4).getBytes(StandardCharsets.US_ASCII));
        output.write(bytes);
    }

    private static void writeFlush(OutputStream output) throws IOException {
        output.write("0000".getBytes(StandardCharsets.US_ASCII));
    }

    private static void writeEmptyPack(OutputStream output) throws IOException {
        byte[] header = new byte[] {
            'P', 'A', 'C', 'K',
            0, 0, 0, 2,
            0, 0, 0, 0
        };
        output.write(header);
        try {
            output.write(MessageDigest.getInstance("SHA-1").digest(header));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IOException("SHA-1 required by Git pack protocol is unavailable", unavailable);
        }
    }

    private static int indexOf(byte[] bytes, byte[] target) {
        outer:
        for (int index = 0; index <= bytes.length - target.length; index++) {
            for (int offset = 0; offset < target.length; offset++) {
                if (bytes[index + offset] != target[offset]) {
                    continue outer;
                }
            }
            return index;
        }
        return -1;
    }

    private static KeyPair generateRsaKeyPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private enum Permission {
        READ,
        WRITE
    }

    private enum RequestKind {
        EXEC,
        SHELL,
        PTY
    }
}
