package works.magrathea.git.reqsshsvc008.acceptance;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;

/** Production-runtime acceptance fixture for fail-closed legacy-root collision handling. */
final class ConflictingHostedRepositoryRootsAcceptanceHarness implements AutoCloseable {

    private static final UUID REPOSITORY_ID =
            UUID.fromString("c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9");
    private static final UUID UNRELATED_REPOSITORY_ID =
            UUID.fromString("f0e1d2c3-b4a5-4678-9abc-def012345678");
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final String EXPECTED_CONFLICT_MESSAGE =
            "Conflicting repository identities occupy both hosted-storage roots";

    private final Path runtimeDirectory = Path.of(
                    "target", "req-ssh-svc-008-conflict-evidence", "runtime")
            .toAbsolutePath().normalize();
    private final Path dataDirectory = runtimeDirectory.resolve("installation-data");
    private final Path hostedRoot = dataDirectory.resolve("hosted-repositories");
    private final Path formerRoot = dataDirectory.resolve("repositories");
    private final Path hostKey = dataDirectory.resolve("ssh-host-ed25519");

    private Map<String, String> hostedTreeBefore;
    private Map<String, String> formerTreeBefore;
    private Map<String, String> sourceTreeBefore;
    private Map<String, String> destinationTreeBefore;
    private Map<String, String> completeDataBefore;
    private RuntimeException startupFailure;
    private int bindPort;

    void prepareConflictingRepositoryTrees() throws Exception {
        deleteRecursively(runtimeDirectory);
        Files.createDirectories(dataDirectory);
        Files.createDirectory(hostedRoot);
        Files.createDirectory(formerRoot);
        setOwnerOnlyDirectory(runtimeDirectory);
        setOwnerOnlyDirectory(dataDirectory);
        setOwnerOnlyDirectory(hostedRoot);
        setOwnerOnlyDirectory(formerRoot);

        try (OwnerOnlyInstallationLock lock = OwnerOnlyInstallationLock.acquire(dataDirectory)) {
            require(lock.isHeld(), "The owner-only installation lock was not acquired for setup");
        }
        try (LocalBareHostedRepositoryProvisioningAdapter hosted =
                        new LocalBareHostedRepositoryProvisioningAdapter(
                                hostedRoot, THREAD_CAP, QUEUE_CAP);
                LocalBareHostedRepositoryProvisioningAdapter former =
                        new LocalBareHostedRepositoryProvisioningAdapter(
                                formerRoot, THREAD_CAP, QUEUE_CAP)) {
            require(hosted.provision(REPOSITORY_ID).block() != null,
                    "The canonical hosted-root repository fixture was not provisioned");
            require(former.provision(REPOSITORY_ID).block() != null,
                    "The conflicting former-root repository fixture was not provisioned");
            require(former.provision(UNRELATED_REPOSITORY_ID).block() != null,
                    "The unrelated former-root repository fixture was not provisioned");
        }

        Path conflictingSource = repositoryDirectory(formerRoot, REPOSITORY_ID);
        Path conflictingDestination = repositoryDirectory(hostedRoot, REPOSITORY_ID);
        Path marker = conflictingSource.resolve("migration-conflict.marker");
        Files.writeString(marker, "different repository tree\n", StandardCharsets.UTF_8);
        Files.setPosixFilePermissions(marker, OWNER_FILE_PERMISSIONS);
        secureOwnerOnlyTree(dataDirectory);

        String conflictingName = conflictingSource.getFileName().toString();
        String laterUnrelatedName = repositoryDirectory(formerRoot, UNRELATED_REPOSITORY_ID)
                .getFileName().toString();
        require(conflictingName.compareTo(laterUnrelatedName) < 0,
                "The conflict fixture must precede the unrelated directory in migration order");
        require(!tree(conflictingSource).equals(tree(conflictingDestination)),
                "The same-RepositoryId trees are not different before startup");

        try (ServerSocket probe = new ServerSocket()) {
            probe.setReuseAddress(false);
            probe.bind(new InetSocketAddress("127.0.0.1", 0));
            bindPort = probe.getLocalPort();
        }
        hostedTreeBefore = tree(hostedRoot);
        formerTreeBefore = tree(formerRoot);
        sourceTreeBefore = tree(conflictingSource);
        destinationTreeBefore = tree(conflictingDestination);
        completeDataBefore = completeDataTree();
    }

    void startAgainstConflictingRoots() {
        require(bindPort > 0, "No loopback bind port was captured");
        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setRegisterShutdownHook(false);
        application.setDefaultProperties(productionProperties());

        ConfigurableApplicationContext startedContext = null;
        try {
            startedContext = application.run();
        } catch (RuntimeException failure) {
            startupFailure = failure;
        } finally {
            if (startedContext != null) {
                startedContext.close();
            }
        }
    }

    void requireConflictRejectedAndTreesPreserved() throws Exception {
        require(startupFailure != null,
                "Production startup accepted different trees for one RepositoryId");
        require(causeChainContains(startupFailure, EXPECTED_CONFLICT_MESSAGE),
                "Production startup failed for a reason other than the exact storage conflict");
        require(tree(hostedRoot).equals(hostedTreeBefore),
                "Startup changed the configured hosted-storage tree");
        require(tree(formerRoot).equals(formerTreeBefore),
                "Startup changed the former root or partially moved an earlier repository");
        require(tree(repositoryDirectory(formerRoot, REPOSITORY_ID)).equals(sourceTreeBefore),
                "Startup changed the conflicting former-root repository bytes or modes");
        require(tree(repositoryDirectory(hostedRoot, REPOSITORY_ID)).equals(destinationTreeBefore),
                "Startup changed the conflicting hosted-root repository bytes or modes");
        require(Files.isDirectory(repositoryDirectory(formerRoot, UNRELATED_REPOSITORY_ID),
                        NOFOLLOW_LINKS),
                "The unrelated later-sorted legacy repository is no longer available for retry");
        require(completeDataTree().equals(completeDataBefore),
                "Startup changed installation data outside the held-lock marker files");
        require(Files.notExists(dataDirectory.resolve("namespace-catalog.sqlite"), NOFOLLOW_LINKS)
                        && Files.notExists(dataDirectory.resolve("ssh-public-keys.sqlite"), NOFOLLOW_LINKS),
                "Startup crossed the migration failure boundary and created SQLite state");
        require(!listenerAcceptsConnections(),
                "The SSH listener bound before the unsafe storage conflict was rejected");
    }

    private Map<String, Object> productionProperties() {
        Map<String, Object> properties = new HashMap<>();
        properties.put("spring.main.banner-mode", "off");
        properties.put("logging.level.root", "OFF");
        properties.put("magrathea.ssh-git.enabled", "true");
        properties.put("magrathea.ssh-git.data-directory", dataDirectory.toString());
        properties.put("magrathea.ssh-git.bind-host", "127.0.0.1");
        properties.put("magrathea.ssh-git.bind-port", Integer.toString(bindPort));
        properties.put("magrathea.ssh-git.advertised-host", "127.0.0.1");
        properties.put("magrathea.ssh-git.advertised-port", Integer.toString(bindPort));
        properties.put("magrathea.ssh-git.host-key-path", hostKey.toString());
        properties.put("magrathea.ssh-git.request.thread-cap", "1");
        properties.put("magrathea.ssh-git.request.queue-cap", "8");
        properties.put("magrathea.ssh-git.upload-pack.thread-cap", "1");
        properties.put("magrathea.ssh-git.upload-pack.queue-cap", "8");
        properties.put("magrathea.ssh-git.receive-pack.thread-cap", "1");
        properties.put("magrathea.ssh-git.receive-pack.queue-cap", "8");
        return Map.copyOf(properties);
    }

    private boolean listenerAcceptsConnections() {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", bindPort), 500);
            return true;
        } catch (IOException expectedRefusal) {
            return false;
        }
    }

    private Map<String, String> completeDataTree() throws Exception {
        Map<String, String> nodes = new HashMap<>(tree(dataDirectory));
        nodes.keySet().removeIf(path -> path.equals(".installation.lock")
                || path.equals(".installation.lock.owner"));
        return Map.copyOf(nodes);
    }

    private static Map<String, String> tree(Path root) throws Exception {
        Map<String, String> nodes = new java.util.TreeMap<>();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, NOFOLLOW_LINKS);
                require(!Files.isSymbolicLink(path), "A snapshot encountered a symbolic link");
                String relative = path.equals(root)
                        ? "."
                        : root.relativize(path).toString().replace('\\', '/');
                String type;
                String content;
                if (attributes.isDirectory()) {
                    type = "directory";
                    content = "-";
                } else if (attributes.isRegularFile()) {
                    type = "file";
                    content = sha256(path);
                } else {
                    throw new AssertionError("A snapshot encountered an unsafe filesystem node");
                }
                List<String> permissions = attributes.permissions().stream()
                        .map(Enum::name).sorted().toList();
                nodes.put(relative, type + "|" + String.join(",", permissions) + "|" + content);
            }
        }
        return Map.copyOf(nodes);
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) {
                    digest.update(buffer, 0, read);
                }
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static Path repositoryDirectory(Path root, UUID repositoryId) {
        String encoded = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8));
        return root.resolve(encoded + ".git");
    }

    private static void secureOwnerOnlyTree(Path root) throws IOException {
        PosixFileAttributes rootAttributes = Files.readAttributes(
                root, PosixFileAttributes.class, NOFOLLOW_LINKS);
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                require(!Files.isSymbolicLink(path), "Fixture contains a symbolic link");
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, NOFOLLOW_LINKS);
                require(attributes.owner().equals(rootAttributes.owner()),
                        "Fixture contains a foreign-owned filesystem node");
                if (attributes.isDirectory()) {
                    Files.setPosixFilePermissions(path, OWNER_DIRECTORY_PERMISSIONS);
                } else if (attributes.isRegularFile()) {
                    Files.setPosixFilePermissions(path, OWNER_FILE_PERMISSIONS);
                } else {
                    throw new AssertionError("Fixture contains an unsafe filesystem node");
                }
            }
        }
    }

    private static void setOwnerOnlyDirectory(Path directory) throws IOException {
        Files.setPosixFilePermissions(directory, OWNER_DIRECTORY_PERMISSIONS);
    }

    private static boolean causeChainContains(Throwable failure, String message) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (message.equals(current.getMessage())) {
                return true;
            }
        }
        return false;
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (Files.notExists(root, NOFOLLOW_LINKS)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void close() throws Exception {
        deleteRecursively(runtimeDirectory);
    }
}
