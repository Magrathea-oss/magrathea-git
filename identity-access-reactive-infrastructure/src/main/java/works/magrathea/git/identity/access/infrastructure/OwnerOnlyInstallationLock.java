package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.util.Set;

/** Owner-only directory validation and process-wide exclusive installation lock. */
public final class OwnerOnlyInstallationLock implements AutoCloseable {

    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final FileChannel channel;
    private final FileLock lock;

    private OwnerOnlyInstallationLock(FileChannel channel, FileLock lock) {
        this.channel = channel;
        this.lock = lock;
    }

    public static OwnerOnlyInstallationLock acquire(Path dataDirectory) {
        Path directory = validateDirectory(dataDirectory);
        Path lockPath = directory.resolve(".installation.lock");
        if (Files.isSymbolicLink(lockPath)) {
            throw new LocalAdministratorInfrastructureException();
        }

        FileChannel channel = null;
        try {
            channel = FileChannel.open(lockPath, CREATE, WRITE, NOFOLLOW_LINKS);
            Files.setPosixFilePermissions(lockPath, OWNER_FILE_PERMISSIONS);
            FileLock lock = channel.tryLock();
            if (lock == null) {
                channel.close();
                throw new LocalAdministratorInfrastructureException();
            }
            return new OwnerOnlyInstallationLock(channel, lock);
        } catch (IOException | OverlappingFileLockException failure) {
            closeQuietly(channel, failure);
            throw new LocalAdministratorInfrastructureException(failure);
        }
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
        try {
            lock.release();
        } catch (IOException failure) {
            try {
                channel.close();
            } catch (IOException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw new LocalAdministratorInfrastructureException(failure);
        }
        try {
            channel.close();
        } catch (IOException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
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
