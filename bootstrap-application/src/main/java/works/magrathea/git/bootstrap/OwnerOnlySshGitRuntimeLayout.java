package works.magrathea.git.bootstrap;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SecureDirectoryStream;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Set;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;

/** Read-only validation and held service lock for provisioned owner-only SSH Git data. */
final class OwnerOnlySshGitRuntimeLayout implements AutoCloseable {

    private static final int UNIX_PERMISSION_MASK = 07777;
    private static final int UNIX_FILE_TYPE_MASK = 0170000;
    private static final int UNIX_DIRECTORY = 0040000;
    private static final int UNIX_REGULAR_FILE = 0100000;
    private static final int UNIX_SYMBOLIC_LINK = 0120000;
    private static final int OWNER_DIRECTORY_MODE = 0700;
    private static final int OWNER_FILE_MODE = 0600;
    private static final String SYMBOLIC_LINK_FAILURE = "SSH Git installation data contains a symbolic link";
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
            OwnerOnlyLegacyHostedRepositoryMigration.converge(root);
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
            boolean unixModeAvailable = root.getFileSystem().supportedFileAttributeViews().contains("unix");
            var rootEntry = entry(root, unixModeAvailable);
            inspectTree(root, rootEntry, unixModeAvailable, (path, entry) -> {
                if (!entry.owner().equals(rootEntry.owner())) {
                    throw new IllegalStateException("SSH Git runtime storage has mixed ownership");
                }
                if (!entry.directory() && !entry.regularFile()) {
                    throw new IllegalStateException("SSH Git runtime storage contains an unsafe node");
                }
                if (!unixModeAvailable || !entry.ownerOnlyPermissions()) {
                    Files.setPosixFilePermissions(path,
                            entry.directory() ? OWNER_DIRECTORY_PERMISSIONS : OWNER_FILE_PERMISSIONS);
                }
            });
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

    static void validateTree(Path root) {
        try {
            boolean unixModeAvailable = root.getFileSystem().supportedFileAttributeViews().contains("unix");
            var rootEntry = entry(root, unixModeAvailable);
            if (!rootEntry.directory() || !rootEntry.ownerOnlyPermissions()) {
                throw new IllegalStateException("SSH Git installation data is not owner-only");
            }
            inspectTree(root, rootEntry, unixModeAvailable, (path, entry) -> {
                if (!entry.owner().equals(rootEntry.owner())) {
                    throw new IllegalStateException("SSH Git installation data has mixed ownership");
                }
                if (!entry.directory() && !entry.regularFile()) {
                    throw new IllegalStateException("SSH Git installation data contains an unsafe node");
                }
                if (!entry.ownerOnlyPermissions()) {
                    String kind = entry.directory() ? "directory" : "file";
                    throw new IllegalStateException("SSH Git installation " + kind + " is not owner-only");
                }
            });
        } catch (IOException failure) {
            throw new IllegalStateException("SSH Git installation data is unavailable", failure);
        }
    }

    private static void inspectTree(
            Path root, EntryMode rootEntry, boolean unixModeAvailable, EntryInspection inspection) throws IOException {
        try (var directories = new DirectoryWalk()) {
            inspection.inspect(root, rootEntry);
            if (rootEntry.directory()) {
                directories.open(root);
            }
            for (Path path = directories.next(); path != null; path = directories.next()) {
                var observation = entry(path, unixModeAvailable);
                inspection.inspect(path, observation);
                if (observation.directory()) {
                    directories.open(path);
                }
            }
        }
    }

    @FunctionalInterface
    private interface EntryInspection {
        void inspect(Path path, EntryMode entry) throws IOException;
    }

    private static final class DirectoryWalk implements AutoCloseable {
        private record OpenDirectory(DirectoryStream<Path> stream, Iterator<Path> entries) {}

        private final ArrayDeque<OpenDirectory> directories = new ArrayDeque<>();

        void open(Path path) throws IOException {
            var parent = directories.peek();
            var stream = parent != null && parent.stream() instanceof SecureDirectoryStream<Path> secure
                    ? secure.newDirectoryStream(path.getFileName(), NOFOLLOW_LINKS)
                    : Files.newDirectoryStream(path);
            try {
                directories.push(new OpenDirectory(stream, stream.iterator()));
            } catch (RuntimeException failure) {
                try {
                    stream.close();
                } catch (IOException closeFailure) {
                    failure.addSuppressed(closeFailure);
                }
                throw failure;
            }
        }

        Path next() throws IOException {
            try {
                while (!directories.isEmpty()) {
                    var entries = directories.peek().entries();
                    if (entries.hasNext()) {
                        return entries.next();
                    }
                    directories.pop().stream().close();
                }
                return null;
            } catch (DirectoryIteratorException failure) {
                throw failure.getCause();
            }
        }

        @Override
        public void close() throws IOException {
            IOException failure = null;
            while (!directories.isEmpty()) {
                try {
                    directories.pop().stream().close();
                } catch (IOException closeFailure) {
                    if (failure == null) {
                        failure = closeFailure;
                    } else {
                        failure.addSuppressed(closeFailure);
                    }
                }
            }
            if (failure != null) {
                throw failure;
            }
        }
    }

    private static EntryMode entry(Path path, boolean unixModeAvailable) throws IOException {
        if (unixModeAvailable) {
            var attributes = Files.readAttributes(path, "unix:mode,uid", NOFOLLOW_LINKS);
            int mode = (int) attributes.get("mode");
            int type = mode & UNIX_FILE_TYPE_MASK;
            if (type == UNIX_SYMBOLIC_LINK) throw new IllegalStateException(SYMBOLIC_LINK_FAILURE);
            boolean directory = type == UNIX_DIRECTORY;
            int expected = directory ? OWNER_DIRECTORY_MODE : OWNER_FILE_MODE;
            return new EntryMode(attributes.get("uid"), directory, type == UNIX_REGULAR_FILE,
                    (mode & UNIX_PERMISSION_MASK) == expected);
        }
        var attributes = attributes(path);
        boolean directory = attributes.isDirectory();
        var expected = directory ? OWNER_DIRECTORY_PERMISSIONS : OWNER_FILE_PERMISSIONS;
        return new EntryMode(attributes.owner(), directory, attributes.isRegularFile(), attributes.permissions().equals(expected));
    }

    private record EntryMode(Object owner, boolean directory, boolean regularFile, boolean ownerOnlyPermissions) {}

    private static PosixFileAttributes attributes(Path path) throws IOException {
        var attributes = Files.readAttributes(path, PosixFileAttributes.class, NOFOLLOW_LINKS);
        if (attributes.isSymbolicLink()) {
            throw new IllegalStateException(SYMBOLIC_LINK_FAILURE);
        }
        return attributes;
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
