package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Set;

/** Fail-closed runtime validation for complete LOCAL administrator recovery state. */
public final class LocalAdministratorRecoveryState {

    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private LocalAdministratorRecoveryState() {
    }

    /** Requires that no interrupted or orphaned recovery state exists. */
    public static void requireCompleteForRuntime(Path dataDirectory) {
        Path directory = OwnerOnlyInstallationLock.validateDirectory(dataDirectory);
        Path database = directory.resolve(SqliteLocalAdministratorRepository.DATABASE_FILENAME);
        requireAbsent(directory.resolve(InstallationSigningKeyStore.RECOVERY_PREPARED_FILENAME));
        requireAbsent(Path.of(database + "-journal"));
        requireAbsent(Path.of(database + "-wal"));
        requireAbsent(Path.of(database + "-shm"));
        if (!Files.exists(database, NOFOLLOW_LINKS)) {
            return;
        }
        requireOwnerOnlyRegularFile(database);

        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=ro")) {
            if (tableExists(connection, CrashSafeLocalAdministratorRecoveryRepository.INTENT_TABLE)
                    && CrashSafeLocalAdministratorRecoveryRepository.readIntent(connection)
                            .isPresent()) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (SQLException | RuntimeException failure) {
            if (failure instanceof LocalAdministratorInfrastructureException sanitized) {
                throw sanitized;
            }
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static boolean tableExists(Connection connection, String table) throws SQLException {
        try (var statement = connection.prepareStatement("""
                SELECT COUNT(*)
                FROM sqlite_master
                WHERE type = 'table' AND name = ?
                """)) {
            statement.setString(1, table);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getInt(1) == 1;
            }
        }
    }

    private static void requireOwnerOnlyRegularFile(Path path) {
        try {
            PosixFileAttributes attributes = Files.readAttributes(
                    path, PosixFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()
                    || !attributes.permissions().equals(OWNER_FILE_PERMISSIONS)) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (IOException | UnsupportedOperationException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static void requireAbsent(Path path) {
        if (Files.exists(path, NOFOLLOW_LINKS) || Files.isSymbolicLink(path)) {
            throw new LocalAdministratorInfrastructureException();
        }
    }
}
