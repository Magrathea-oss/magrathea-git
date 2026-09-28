package works.magrathea.git.bootstrap;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.util.Set;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;

/** Read-only validation and held service lock for provisioned owner-only SSH Git data. */
final class OwnerOnlySshGitRuntimeLayout implements AutoCloseable {

    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final OwnerOnlyInstallationLock installationLock;
    private final boolean ownsInstallationLock;
    private final Path root;
    private final Path catalogDatabase;
    private final Path keyDatabase;
    private final Path hostedRepositories;
    private final Path hostKey;

    private OwnerOnlySshGitRuntimeLayout(
            OwnerOnlyInstallationLock installationLock,
            boolean ownsInstallationLock,
            Path root,
            Path catalogDatabase,
            Path keyDatabase,
            Path hostedRepositories,
            Path hostKey) {
        this.installationLock = installationLock;
        this.ownsInstallationLock = ownsInstallationLock;
        this.root = root;
        this.catalogDatabase = catalogDatabase;
        this.keyDatabase = keyDatabase;
        this.hostedRepositories = hostedRepositories;
        this.hostKey = hostKey;
    }

    static OwnerOnlySshGitRuntimeLayout open(Path configuredRoot, Path configuredHostKey) {
        Path root = requireAbsoluteNormalized(configuredRoot, "data directory");
        Path hostKey = requireAbsoluteNormalized(configuredHostKey, "host-key path");
        requireHostKeyInside(root, hostKey);
        OwnerOnlyInstallationLock lock = OwnerOnlyInstallationLock.acquire(root);
        return openWithLock(lock, root, hostKey, true);
    }

    /**
     * Opens the runtime layout on an installation lock the composition root already
     * holds for this same data directory.
     *
     * <p>{@code OwnerOnlyInstallationLock} stays exclusive and fails closed on a
     * nested acquisition, which is the {@code REQ-AUTH-001} offline-initialization
     * guarantee. The SSH runtime therefore reuses the held lock rather than
     * acquiring a second one. Reuse transfers no ownership: closing this layout
     * never releases a lock it does not own.</p>
     */
    static OwnerOnlySshGitRuntimeLayout open(
            Path configuredRoot,
            Path configuredHostKey,
            OwnerOnlyInstallationLock heldLock) {
        Path root = requireAbsoluteNormalized(configuredRoot, "data directory");
        Path hostKey = requireAbsoluteNormalized(configuredHostKey, "host-key path");
        requireHostKeyInside(root, hostKey);
        if (!heldLock.dataDirectory().equals(root)) {
            throw new IllegalStateException(
                    "SSH Git runtime may share only the installation lock held for its own data directory");
        }
        return openWithLock(heldLock, root, hostKey, false);
    }

    private static OwnerOnlySshGitRuntimeLayout openWithLock(
            OwnerOnlyInstallationLock lock,
            Path root,
            Path hostKey,
            boolean ownsLock) {
        try {
            Path catalog = root.resolve(OwnerOnlyProvisioningDataLayout.CATALOG_DATABASE_FILENAME);
            Path keys = root.resolve(OwnerOnlyProvisioningDataLayout.KEY_DATABASE_FILENAME);
            Path repositories = root.resolve(
                    OwnerOnlyProvisioningDataLayout.HOSTED_REPOSITORIES_DIRECTORY);
            validateTree(root);
            requireRegularFile(catalog, "namespace catalog database");
            requireRegularFile(keys, "SSH public-key database");
            requireDirectory(repositories, "hosted repository storage");
            requireRegularFile(hostKey, "persistent SSH host key");
            return new OwnerOnlySshGitRuntimeLayout(
                    lock, ownsLock, root, catalog, keys, repositories, hostKey);
        } catch (RuntimeException failure) {
            if (!ownsLock) {
                throw failure;
            }
            try {
                lock.close();
            } catch (RuntimeException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private static void requireHostKeyInside(Path root, Path hostKey) {
        if (!hostKey.startsWith(root)) {
            throw new IllegalStateException("SSH host key must remain inside installation data");
        }
    }

    Path root() {
        return root;
    }

    Path catalogDatabase() {
        return catalogDatabase;
    }

    Path keyDatabase() {
        return keyDatabase;
    }

    Path hostedRepositories() {
        return hostedRepositories;
    }

    Path hostKey() {
        return hostKey;
    }

    void secureRuntimeWrites() {
        try {
            UserPrincipal owner = attributes(root).owner();
            try (var paths = Files.walk(root)) {
                for (Path path : paths.toList()) {
                    PosixFileAttributes attributes = attributes(path);
                    if (!attributes.owner().equals(owner)) {
                        throw new IllegalStateException(
                                "SSH Git runtime storage has mixed ownership");
                    }
                    if (attributes.isDirectory()) {
                        Files.setPosixFilePermissions(path, OWNER_DIRECTORY_PERMISSIONS);
                    } else if (attributes.isRegularFile()) {
                        Files.setPosixFilePermissions(path, OWNER_FILE_PERMISSIONS);
                    } else {
                        throw new IllegalStateException(
                                "SSH Git runtime storage contains an unsafe node");
                    }
                }
            }
            validateTree(root);
        } catch (IOException failure) {
            throw new IllegalStateException("SSH Git runtime storage could not be secured", failure);
        }
    }

    void validateStillOwnerOnly() {
        validateTree(root);
    }

    @Override
    public void close() {
        if (ownsInstallationLock) {
            installationLock.close();
        }
    }

    private static Path requireAbsoluteNormalized(Path path, String description) {
        if (path == null || !path.isAbsolute() || !path.normalize().equals(path)) {
            throw new IllegalStateException("SSH Git " + description + " must be absolute and normalized");
        }
        return path;
    }

    private static void validateTree(Path root) {
        try {
            PosixFileAttributes rootAttributes = attributes(root);
            if (!rootAttributes.isDirectory()
                    || !rootAttributes.permissions().equals(OWNER_DIRECTORY_PERMISSIONS)) {
                throw new IllegalStateException("SSH Git installation data is not owner-only");
            }
            UserPrincipal owner = rootAttributes.owner();
            try (var paths = Files.walk(root)) {
                for (Path path : paths.toList()) {
                    PosixFileAttributes attributes = attributes(path);
                    if (!attributes.owner().equals(owner)) {
                        throw new IllegalStateException("SSH Git installation data has mixed ownership");
                    }
                    if (attributes.isDirectory()) {
                        if (!attributes.permissions().equals(OWNER_DIRECTORY_PERMISSIONS)) {
                            throw new IllegalStateException(
                                    "SSH Git installation directory is not owner-only");
                        }
                    } else if (attributes.isRegularFile()) {
                        if (!attributes.permissions().equals(OWNER_FILE_PERMISSIONS)) {
                            throw new IllegalStateException(
                                    "SSH Git installation file is not owner-only");
                        }
                    } else {
                        throw new IllegalStateException(
                                "SSH Git installation data contains an unsafe node");
                    }
                }
            }
        } catch (IOException failure) {
            throw new IllegalStateException("SSH Git installation data is unavailable", failure);
        }
    }

    private static PosixFileAttributes attributes(Path path) throws IOException {
        if (Files.isSymbolicLink(path)) {
            throw new IllegalStateException("SSH Git installation data contains a symbolic link");
        }
        return Files.readAttributes(path, PosixFileAttributes.class, NOFOLLOW_LINKS);
    }

    private static void requireRegularFile(Path path, String description) {
        try {
            if (!attributes(path).isRegularFile()) {
                throw new IllegalStateException(description + " is not a regular file");
            }
        } catch (IOException failure) {
            throw new IllegalStateException(description + " is unavailable", failure);
        }
    }

    private static void requireDirectory(Path path, String description) {
        try {
            if (!attributes(path).isDirectory()) {
                throw new IllegalStateException(description + " is not a directory");
            }
        } catch (IOException failure) {
            throw new IllegalStateException(description + " is unavailable", failure);
        }
    }
}
