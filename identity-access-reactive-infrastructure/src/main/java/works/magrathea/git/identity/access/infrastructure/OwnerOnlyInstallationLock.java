package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.UserPrincipal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Owner-only directory validation and process-wide exclusive installation lock. */
public final class OwnerOnlyInstallationLock implements AutoCloseable {

    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final Set<Path> PROCESS_LOCK_PATHS = new HashSet<>();
    private static final String OWNER_MARKER_FILENAME = ".installation.lock.owner";
    private static final int MAX_OWNER_MARKER_BYTES = 256;

    private final Path lockPath;
    private final Path ownerMarkerPath;
    private final String ownerToken;
    private final FileChannel channel;
    private final FileLock lock;
    private SharedAcquisition shared;
    private boolean released;

    /** One held lock per data directory, with the subsystems relying on it. */
    private static final Map<Path, SharedAcquisition> SHARED_ACQUISITIONS =
            new LinkedHashMap<>();

    /** A held installation lock and the number of runtime subsystems relying on it. */
    private static final class SharedAcquisition {
        private final OwnerOnlyInstallationLock lock;
        private int references;

        private SharedAcquisition(OwnerOnlyInstallationLock lock) {
            this.lock = lock;
            this.references = 1;
        }
    }

    private OwnerOnlyInstallationLock(
            Path lockPath,
            Path ownerMarkerPath,
            String ownerToken,
            FileChannel channel,
            FileLock lock) {
        this.lockPath = lockPath;
        this.ownerMarkerPath = ownerMarkerPath;
        this.ownerToken = ownerToken;
        this.channel = channel;
        this.lock = lock;
    }

    /**
     * Acquires the installation lock for a data directory. One operating-system
     * process holds one lock per data directory, and a second acquisition inside
     * that same process returns the lock already held while recording an extra
     * reference. Runtime subsystems that legitimately share one installation -
     * the local authentication runtime and the SSH Git runtime, for example -
     * therefore coexist instead of colliding. The lock is released when the last
     * reference is closed.
     */
    public static OwnerOnlyInstallationLock acquire(Path dataDirectory) {
        Path directory = validateDirectory(dataDirectory);
        Path lockPath = directory.resolve(".installation.lock");
        if (Files.isSymbolicLink(lockPath)) {
            throw new LocalAdministratorInfrastructureException();
        }

        synchronized (SHARED_ACQUISITIONS) {
            SharedAcquisition existing = SHARED_ACQUISITIONS.get(lockPath);
            if (existing != null) {
                existing.references++;
                return existing.lock;
            }
            OwnerOnlyInstallationLock acquired = acquireExclusive(directory, lockPath);
            SharedAcquisition registration = new SharedAcquisition(acquired);
            acquired.shared = registration;
            SHARED_ACQUISITIONS.put(lockPath, registration);
            return acquired;
        }
    }

    private static OwnerOnlyInstallationLock acquireExclusive(
            Path directory, Path lockPath) {
        reserveProcessLock(lockPath);
        Path ownerMarkerPath = directory.resolve(OWNER_MARKER_FILENAME);
        String ownerToken = null;
        FileChannel channel = null;
        try {
            ownerToken = claimOwnerMarker(directory, ownerMarkerPath);
            channel = FileChannel.open(lockPath, CREATE, WRITE, NOFOLLOW_LINKS);
            Files.setPosixFilePermissions(lockPath, OWNER_FILE_PERMISSIONS);
            FileLock lock = channel.tryLock();
            if (lock == null) {
                throw new LocalAdministratorInfrastructureException();
            }
            return new OwnerOnlyInstallationLock(
                    lockPath, ownerMarkerPath, ownerToken, channel, lock);
        } catch (IOException | RuntimeException failure) {
            closeQuietly(channel, failure);
            releaseOwnerMarker(ownerMarkerPath, ownerToken, failure);
            releaseProcessLock(lockPath);
            if (failure instanceof LocalAdministratorInfrastructureException sanitized) {
                throw sanitized;
            }
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    /** Returns the locked data directory. */
    public Path dataDirectory() {
        return lockPath.getParent();
    }

    /** Returns true while the underlying file lock is still valid. */
    public boolean isHeld() {
        return lock.isValid();
    }

    public static Path validateDirectory(Path dataDirectory) {
        if (dataDirectory == null) {
            throw new LocalAdministratorInfrastructureException();
        }
        Path directory = dataDirectory.toAbsolutePath().normalize();
        try {
            if (containsSymbolicLink(directory)
                    || !Files.isDirectory(directory, NOFOLLOW_LINKS)) {
                throw new LocalAdministratorInfrastructureException();
            }
            PosixFileAttributeView attributes = Files.getFileAttributeView(
                    directory, PosixFileAttributeView.class, NOFOLLOW_LINKS);
            if (attributes == null
                    || !attributes.readAttributes().permissions()
                            .equals(OWNER_DIRECTORY_PERMISSIONS)) {
                throw new LocalAdministratorInfrastructureException();
            }
            UserPrincipal currentOperator = directory.getFileSystem()
                    .getUserPrincipalLookupService()
                    .lookupPrincipalByName(System.getProperty("user.name"));
            if (!attributes.readAttributes().owner().equals(currentOperator)) {
                throw new LocalAdministratorInfrastructureException();
            }
            return directory;
        } catch (IOException | RuntimeException failure) {
            if (failure instanceof LocalAdministratorInfrastructureException sanitized) {
                throw sanitized;
            }
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static boolean containsSymbolicLink(Path absoluteDirectory) {
        Path current = absoluteDirectory.getRoot();
        for (Path component : absoluteDirectory) {
            current = current == null ? component : current.resolve(component);
            if (Files.isSymbolicLink(current)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() {
        if (shared != null) {
            synchronized (SHARED_ACQUISITIONS) {
                if (shared.references > 1) {
                    shared.references--;
                    return;
                }
                SHARED_ACQUISITIONS.remove(lockPath, shared);
            }
        }
        if (released) {
            return;
        }
        released = true;
        IOException failure = null;
        try {
            lock.release();
        } catch (IOException releaseFailure) {
            failure = releaseFailure;
        }
        try {
            channel.close();
        } catch (IOException closeFailure) {
            if (failure == null) {
                failure = closeFailure;
            } else {
                failure.addSuppressed(closeFailure);
            }
        }
        try {
            releaseOwnerMarker(ownerMarkerPath, ownerToken);
        } catch (RuntimeException markerFailure) {
            if (failure == null) {
                throw markerFailure;
            }
            failure.addSuppressed(markerFailure);
        } finally {
            releaseProcessLock(lockPath);
        }
        if (failure != null) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static String claimOwnerMarker(Path directory, Path marker) throws IOException {
        for (int attempt = 0; attempt < 4; attempt++) {
            String token = ownerToken();
            byte[] encoded = token.getBytes(StandardCharsets.UTF_8);
            try (FileChannel markerChannel = FileChannel.open(
                    marker,
                    Set.of(CREATE_NEW, WRITE),
                    PosixFilePermissions.asFileAttribute(OWNER_FILE_PERMISSIONS))) {
                ByteBuffer content = ByteBuffer.wrap(encoded);
                while (content.hasRemaining()) {
                    markerChannel.write(content);
                }
                markerChannel.force(true);
                forceDirectory(directory);
                return token;
            } catch (FileAlreadyExistsException occupied) {
                String existing = readOwnerMarker(marker);
                if (ownerIsAlive(existing)) {
                    throw new LocalAdministratorInfrastructureException(occupied);
                }
                Path stale = directory.resolve(
                        OWNER_MARKER_FILENAME + ".stale-" + UUID.randomUUID());
                try {
                    Files.move(marker, stale, ATOMIC_MOVE);
                    Files.delete(stale);
                    forceDirectory(directory);
                } catch (NoSuchFileException raced) {
                    // Another stopped-service contender reclaimed the stale marker first.
                }
            } finally {
                java.util.Arrays.fill(encoded, (byte) 0);
            }
        }
        throw new LocalAdministratorInfrastructureException();
    }

    private static String ownerToken() {
        ProcessHandle current = ProcessHandle.current();
        long startedAt = current.info().startInstant()
                .map(Instant::toEpochMilli)
                .orElse(-1L);
        return current.pid() + ":" + startedAt + ":" + UUID.randomUUID();
    }

    private static boolean ownerIsAlive(String token) {
        String[] parts = token.split(":", -1);
        if (parts.length != 3) {
            throw new LocalAdministratorInfrastructureException();
        }
        try {
            long pid = Long.parseLong(parts[0]);
            long expectedStart = Long.parseLong(parts[1]);
            UUID.fromString(parts[2]);
            return ProcessHandle.of(pid)
                    .filter(ProcessHandle::isAlive)
                    .filter(process -> expectedStart < 0
                            || process.info().startInstant()
                                    .map(Instant::toEpochMilli)
                                    .filter(start -> start == expectedStart)
                                    .isPresent())
                    .isPresent();
        } catch (IllegalArgumentException invalidMarker) {
            throw new LocalAdministratorInfrastructureException(invalidMarker);
        }
    }

    private static String readOwnerMarker(Path marker) {
        validateOwnerMarker(marker);
        try {
            long size = Files.size(marker);
            if (size <= 0 || size > MAX_OWNER_MARKER_BYTES) {
                throw new LocalAdministratorInfrastructureException();
            }
            return Files.readString(marker, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static void validateOwnerMarker(Path marker) {
        try {
            var attributes = Files.readAttributes(
                    marker, java.nio.file.attribute.PosixFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()
                    || !attributes.permissions().equals(OWNER_FILE_PERMISSIONS)) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (IOException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static void releaseOwnerMarker(Path marker, String expectedToken) {
        if (expectedToken == null) {
            return;
        }
        if (!readOwnerMarker(marker).equals(expectedToken)) {
            throw new LocalAdministratorInfrastructureException();
        }
        try {
            Files.delete(marker);
            forceDirectory(marker.getParent());
        } catch (IOException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static void releaseOwnerMarker(
            Path marker, String expectedToken, Throwable originalFailure) {
        try {
            releaseOwnerMarker(marker, expectedToken);
        } catch (RuntimeException releaseFailure) {
            originalFailure.addSuppressed(releaseFailure);
        }
    }

    private static void forceDirectory(Path directory) throws IOException {
        try (FileChannel directoryChannel = FileChannel.open(directory, READ)) {
            directoryChannel.force(true);
        }
    }

    private static void reserveProcessLock(Path lockPath) {
        synchronized (PROCESS_LOCK_PATHS) {
            if (!PROCESS_LOCK_PATHS.add(lockPath)) {
                throw new LocalAdministratorInfrastructureException(
                        new OverlappingFileLockException());
            }
        }
    }

    private static void releaseProcessLock(Path lockPath) {
        synchronized (PROCESS_LOCK_PATHS) {
            PROCESS_LOCK_PATHS.remove(lockPath);
        }
    }

    private static void closeQuietly(FileChannel channel, Exception originalFailure) {
        if (channel == null) {
            return;
        }
        try {
            channel.close();
        } catch (IOException closeFailure) {
            originalFailure.addSuppressed(closeFailure);
        }
    }
}
