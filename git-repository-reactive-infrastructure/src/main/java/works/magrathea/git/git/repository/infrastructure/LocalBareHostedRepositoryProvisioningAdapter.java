package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.FileVisitResult;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.HostedRepositoryProvisioningPort;
import works.magrathea.git.git.repository.application.ExistingHostedRepositoryVerificationPort;
import works.magrathea.git.git.repository.application.HostedRepositoryReadinessPort;
import works.magrathea.git.git.repository.application.ProvisionedHostedRepository;

/**
 * Provisions existing-compatible bare JGit storage by stable repository UUID.
 *
 * <p>All filesystem and JGit work is scheduled on an explicitly bounded scheduler. Namespace paths
 * never enter this adapter. Provisioning and readiness share the established URL-safe
 * Base64-without-padding UUID-text mapping with a {@code .git} suffix.</p>
 */
public final class LocalBareHostedRepositoryProvisioningAdapter
        implements HostedRepositoryProvisioningPort,
                HostedRepositoryReadinessPort,
                ExistingHostedRepositoryVerificationPort,
                AutoCloseable {

    private static final String REFTABLE_CONFIG = """
            [core]
            \trepositoryFormatVersion = 1
            \tbare = true
            [extensions]
            \trefStorage = reftable
            """;

    /**
     * The hosted storage an online creation leaves behind is part of the
     * installation data directory, which
     * {@code OwnerOnlySshGitRuntimeLayout.validateTree} requires to be exactly
     * owner-only at every node. Creating it under the process file-creation mask
     * produced {@code rwxr-xr-x} directories and {@code rw-r--r--} files, so the
     * combined API-plus-SSH runtime failed closed on a directory the online path
     * had served.
     */
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final Path root;
    private final Scheduler scheduler;
    private final Object provisioningLock = new Object();

    public LocalBareHostedRepositoryProvisioningAdapter(Path root) {
        this(root, 4, 128);
    }

    public LocalBareHostedRepositoryProvisioningAdapter(
            Path root,
            int threadCap,
            int queueCap) {
        this.root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
        this.scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "git-repository-provisioning");
    }

    @Override
    public Mono<ProvisionedHostedRepository> provision(UUID repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return Mono.fromCallable(() -> provisionSynchronously(repositoryId))
                .subscribeOn(scheduler);
    }

    /**
     * Provisions and verifies the empty-storage contract used by online VANILLA completion through
     * the same established address resolver as {@link #provision(UUID)}.
     */
    @Override
    public Mono<HostedRepositoryReadinessPort.Verification> provisionAndVerifyEmpty(
            UUID repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return Mono.fromCallable(() -> provisionAndVerifyEmptySynchronously(repositoryId))
                .subscribeOn(scheduler);
    }

    /** Filesystem location derived by the same stable-ID mapping used by hosted SSH adapters. */
    public Path repositoryDirectory(UUID repositoryId) {
        Objects.requireNonNull(repositoryId, "repositoryId");
        return root.resolve(safe(repositoryId.toString()) + ".git");
    }

    @Override
    public Mono<UUID> verifyExisting(UUID repositoryId) {
        return Mono.fromCallable(() -> {
            Path directory = repositoryDirectory(repositoryId);
            verifyPrivateExistingTree(directory);
            long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(5);
            Path scratch = Files.createTempDirectory("magrathea-hosted-admission-");
            try {
                Path output = scratch.resolve("git-output");
                BoundedNativeGit.runForStoppedAdmission(scratch, output,
                        List.of("--git-dir=" + directory, "rev-parse", "--is-bare-repository", "--show-object-format"), deadline);
                if (!Files.readAllLines(output).equals(List.of("true", "sha1"))) throw new IOException("Expected an existing bare SHA-1 repository");
                BoundedNativeGit.runForStoppedAdmission(scratch, output,
                        List.of("--git-dir=" + directory, "fsck", "--full", "--strict", "--no-dangling"), deadline);
                return repositoryId;
            } finally {
                BoundedNativeGit.removeScratch(scratch);
            }
        }).subscribeOn(scheduler);
    }

    private void verifyPrivateExistingTree(Path directory) throws IOException {
        var noFollow = LinkOption.NOFOLLOW_LINKS;
        if (!Files.isDirectory(root, noFollow) || !Files.isDirectory(directory, noFollow)
                || !Files.isRegularFile(directory.resolve("config"), noFollow)
                || !Files.isDirectory(directory.resolve("objects"), noFollow)) {
            throw new IOException("Expected existing UUID-addressed hosted storage");
        }
        for (String external : List.of("commondir", "objects/info/alternates", "objects/info/http-alternates")) {
            if (!Files.notExists(directory.resolve(external), noFollow)) throw new IOException("Hosted storage has an external location");
        }
        var rootAttributes = Files.readAttributes(root, PosixFileAttributes.class, noFollow);
        var owner = rootAttributes.owner();
        if (!rootAttributes.permissions().equals(OWNER_DIRECTORY_PERMISSIONS) || !owner.equals(Files.getOwner(root.getParent(), noFollow))) {
            throw new IOException("Hosted root is not owner-only");
        }
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path path, BasicFileAttributes attributes) throws IOException {
                requireOwnerOnly(path, OWNER_DIRECTORY_PERMISSIONS);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path path, BasicFileAttributes attributes) throws IOException {
                if (!attributes.isRegularFile()) throw new IOException("Hosted repository contains an unsafe entry");
                requireOwnerOnly(path, OWNER_FILE_PERMISSIONS);
                return FileVisitResult.CONTINUE;
            }

            private void requireOwnerOnly(Path path, Set<PosixFilePermission> permissions) throws IOException {
                var attributes = Files.readAttributes(path, PosixFileAttributes.class, noFollow);
                if (!attributes.owner().equals(owner) || !attributes.permissions().equals(permissions)) {
                    throw new IOException("Hosted storage is not owner-only");
                }
            }
        });
    }

    private ProvisionedHostedRepository provisionSynchronously(UUID repositoryId)
            throws IOException {
        Path gitDirectory = repositoryDirectory(repositoryId);
        synchronized (provisioningLock) {
            ensureOwnerOnlyRoot();
            if (Files.isSymbolicLink(gitDirectory)) {
                throw new IOException("Hosted repository directory must not be a symbolic link");
            }
            ensureConfigured(gitDirectory);
            try (Repository repository = build(gitDirectory)) {
                ensureStorageDatabases(repository, gitDirectory);
                ensureSymbolicMainHead(repository);
                requireCompatible(repository);
            }
            secureOwnerOnlyTree(gitDirectory);
            ensureReftableDiscoveryMarkers(gitDirectory);
        }
        return new ProvisionedHostedRepository(repositoryId);
    }

    private HostedRepositoryReadinessPort.Verification
            provisionAndVerifyEmptySynchronously(UUID repositoryId) throws IOException {
        Path gitDirectory = repositoryDirectory(repositoryId);
        synchronized (provisioningLock) {
            ensureOwnerOnlyRoot();
            if (!gitDirectory.getParent().equals(root)
                    || Files.isSymbolicLink(gitDirectory)) {
                throw new IOException(
                        "Online hosted repository must use its non-symbolic derived .git directory");
            }
            ensureConfigured(gitDirectory);
            if (Files.isSymbolicLink(gitDirectory)) {
                throw new IOException(
                        "Online hosted repository derived .git directory became a symbolic link");
            }
            try (Repository repository = build(gitDirectory)) {
                ensureStorageDatabases(repository, gitDirectory);
                ensureSymbolicMainHead(repository);
                requireCompatible(repository);
                requireEmptyTenantRefs(repository);
                requireEmptyTenantObjects(gitDirectory);
            }
            secureOwnerOnlyTree(gitDirectory);
            ensureReftableDiscoveryMarkers(gitDirectory);
        }
        return new HostedRepositoryReadinessPort.Verification(
                repositoryId,
                HostedRepositoryReadinessPort.StorageAddress
                        .URL_SAFE_BASE64_UNPADDED_UUID_TEXT_DOT_GIT_DIRECTORY,
                HostedRepositoryReadinessPort.PathSafety.NON_SYMBOLIC_LINK,
                HostedRepositoryReadinessPort.RepositoryShape.BARE_FORMAT_1_REFTABLE,
                Constants.R_HEADS + "main",
                HostedRepositoryReadinessPort.TenantContent.EMPTY,
                HostedRepositoryReadinessPort.TenantContent.EMPTY);
    }

    /** Creates the hosted repositories root owner-only, or converges an existing root. */
    private void ensureOwnerOnlyRoot() throws IOException {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) {
            Files.createDirectories(root);
        } else if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Hosted repositories root must be a directory");
        }
        Files.setPosixFilePermissions(root, OWNER_DIRECTORY_PERMISSIONS);
    }

    /**
     * Converges the provisioned repository tree to the owner-only installation
     * layout: directories {@code rwx------}, regular files {@code rw-------}, and
     * no symbolic link or other node. The walk is idempotent, so an installation
     * whose modes were broader under the previous behavior is repaired at the
     * next admission instead of by an operator chmod.
     */
    private static void secureOwnerOnlyTree(Path gitDirectory) throws IOException {
        try (var paths = Files.walk(gitDirectory)) {
            for (Path path : paths.toList()) {
                if (Files.isSymbolicLink(path)) {
                    throw new IOException(
                            "Hosted repository storage must not contain a symbolic link");
                }
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (attributes.isDirectory()) {
                    Files.setPosixFilePermissions(path, OWNER_DIRECTORY_PERMISSIONS);
                } else if (attributes.isRegularFile()) {
                    Files.setPosixFilePermissions(path, OWNER_FILE_PERMISSIONS);
                } else {
                    throw new IOException(
                            "Hosted repository storage contains an unsafe node");
                }
            }
        }
    }

    private static void ensureConfigured(Path gitDirectory) throws IOException {
        Path config = gitDirectory.resolve("config");
        if (Files.exists(config)) {
            return;
        }
        Files.createDirectories(gitDirectory);
        Files.writeString(
                config,
                REFTABLE_CONFIG,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE);
    }

    private static void ensureStorageDatabases(
            Repository repository,
            Path gitDirectory) throws IOException {
        repository.getRefDatabase().create();
        if (!repository.getObjectDatabase().exists()) {
            repository.getObjectDatabase().create();
        }
        Files.createDirectories(gitDirectory.resolve("branches"));
        Files.createDirectories(gitDirectory.resolve("hooks"));
    }

    /** Native Git discovers reftable directories through these compatibility files. */
    private static void ensureReftableDiscoveryMarkers(Path gitDirectory) throws IOException {
        Path refs = gitDirectory.resolve("refs");
        Files.createDirectories(refs, PosixFilePermissions.asFileAttribute(OWNER_DIRECTORY_PERMISSIONS));
        if (!Files.isDirectory(refs, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Hosted reftable refs marker parent must be a local directory");
        }
        ensureDiscoveryFile(refs.resolve("heads"), "this repository uses the reftable format\n");
        // The actual symbolic HEAD remains in the reftable, so publish the discovery marker last.
        ensureDiscoveryFile(gitDirectory.resolve(Constants.HEAD), "ref: refs/heads/.invalid\n");
    }

    private static void ensureDiscoveryFile(Path path, String contents) throws IOException {
        if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return;

        Path staged = Files.createTempFile(path.getParent(), ".reftable-marker-", ".tmp",
                PosixFilePermissions.asFileAttribute(OWNER_FILE_PERMISSIONS));
        try {
            Files.writeString(staged, contents, StandardCharsets.UTF_8);
            // A complete marker becomes visible in one operation and cannot replace an existing file.
            Files.createLink(path, staged);
        } catch (FileAlreadyExistsException existing) {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw existing;
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private static void ensureSymbolicMainHead(Repository repository) throws IOException {
        Ref existingHead = repository.exactRef(Constants.HEAD);
        if (existingHead != null) {
            if (!existingHead.isSymbolic()
                    || !(Constants.R_HEADS + "main").equals(
                            existingHead.getTarget().getName())) {
                throw new IOException("Hosted repository HEAD must target refs/heads/main");
            }
            return;
        }

        RefUpdate head = repository.updateRef(Constants.HEAD);
        head.disableRefLog();
        RefUpdate.Result result = head.link(Constants.R_HEADS + "main");
        if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.NO_CHANGE) {
            throw new IOException("Cannot initialize hosted repository HEAD: " + result);
        }
    }

    private static void requireCompatible(Repository repository) throws IOException {
        String refStorage = repository.getConfig().getString("extensions", null, "refStorage");
        long format = repository.getConfig().getLong(
                "core", null, "repositoryFormatVersion", 0);
        if (!repository.isBare()
                || format != 1
                || !"reftable".equalsIgnoreCase(refStorage)
                || !repository.getRefDatabase().performsAtomicTransactions()) {
            throw new IOException(
                    "Hosted repository must be bare repository-format-v1 reftable storage");
        }
        if (!(repository.exactRef(Constants.HEAD) != null
                && repository.exactRef(Constants.HEAD).isSymbolic()
                && (Constants.R_HEADS + "main").equals(
                        repository.exactRef(Constants.HEAD).getTarget().getName()))) {
            throw new IOException("Hosted repository HEAD must target refs/heads/main");
        }
    }

    private static void requireEmptyTenantRefs(Repository repository) throws IOException {
        if (!repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).isEmpty()) {
            throw new IOException("Online hosted repository must not contain tenant refs");
        }
    }

    private static void requireEmptyTenantObjects(Path gitDirectory) throws IOException {
        Path objects = gitDirectory.resolve(Constants.OBJECTS);
        if (Files.isSymbolicLink(objects)
                || !Files.isDirectory(objects, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Hosted object database must be a local directory");
        }
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(objects)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                if (!("info".equals(name) || "pack".equals(name))
                        || Files.isSymbolicLink(entry)
                        || !Files.isDirectory(entry, LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException(
                            "Online hosted repository must not contain tenant objects");
                }
                requireEmptyDirectory(entry);
            }
        }
    }

    private static void requireEmptyDirectory(Path directory) throws IOException {
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            if (entries.iterator().hasNext()) {
                throw new IOException(
                        "Online hosted repository must not contain tenant objects");
            }
        }
    }

    private static Repository build(Path gitDirectory) throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build();
    }

    private static String safe(String stableId) {
        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(stableId.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {
        scheduler.dispose();
    }
}
