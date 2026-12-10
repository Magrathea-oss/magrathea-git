package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;
import java.util.Set;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorInitializationRejectedException;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorInitializationRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;

/** SQLite adapter that atomically creates the sole principal, login binding, and PHC credential. */
public final class SqliteLocalAdministratorRepository
        implements LocalAdministratorInitializationRepository, AutoCloseable {

    public static final String DATABASE_FILENAME = "identity-access.sqlite";

    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final Path databasePath;
    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteLocalAdministratorRepository(Path dataDirectory, int threadCap, int queueCap) {
        Path directory = OwnerOnlyInstallationLock.validateDirectory(dataDirectory);
        databasePath = directory.resolve(DATABASE_FILENAME);
        prepareDatabaseFile();
        jdbcUrl = "jdbc:sqlite:" + databasePath.toUri().toASCIIString();
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "local-admin-sqlite");
    }

    @Override
    public Mono<LocalAdministratorRecord> initialize(LocalAdministratorRecord administrator) {
        Objects.requireNonNull(administrator, "administrator");
        return Mono.fromCallable(() -> initializeTransaction(administrator))
                .subscribeOn(scheduler);
    }

    public Path databasePath() {
        return databasePath;
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private LocalAdministratorRecord initializeTransaction(LocalAdministratorRecord administrator) {
        validateDatabaseFile();
        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            execute(connection, "PRAGMA foreign_keys = ON");
            execute(connection, "PRAGMA busy_timeout = 5000");
            execute(connection, "BEGIN IMMEDIATE");
            try {
                createSchema(connection);
                if (hasInitializationState(connection)) {
                    throw new LocalAdministratorInitializationRejectedException();
                }
                insertPrincipal(connection, administrator);
                insertLogin(connection, administrator);
                execute(connection, "COMMIT");
                return administrator;
            } catch (LocalAdministratorInitializationRejectedException failure) {
                rollbackPreservingOriginalFailure(connection, failure);
                throw failure;
            } catch (SQLException failure) {
                rollbackPreservingOriginalFailure(connection, failure);
                throw new LocalAdministratorInitializationRejectedException(failure);
            } catch (RuntimeException failure) {
                rollbackPreservingOriginalFailure(connection, failure);
                throw failure;
            }
        } catch (LocalAdministratorInitializationRejectedException failure) {
            throw failure;
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private void prepareDatabaseFile() {
        try {
            try {
                Files.createFile(
                        databasePath,
                        PosixFilePermissions.asFileAttribute(OWNER_FILE_PERMISSIONS));
            } catch (FileAlreadyExistsException existingFile) {
                // Existing state is accepted only when its type and mode are already exact.
            }
            validateDatabaseFile();
        } catch (java.io.IOException | UnsupportedOperationException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private void validateDatabaseFile() {
        try {
            PosixFileAttributes attributes = Files.readAttributes(
                    databasePath, PosixFileAttributes.class, NOFOLLOW_LINKS);
            if (!attributes.isRegularFile()
                    || !attributes.permissions().equals(OWNER_FILE_PERMISSIONS)) {
                throw new LocalAdministratorInfrastructureException();
            }
        } catch (java.io.IOException | UnsupportedOperationException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static void createSchema(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS local_principal (
                    installation_slot INTEGER PRIMARY KEY CHECK (installation_slot = 1),
                    principal_id TEXT NOT NULL UNIQUE,
                    principal_kind TEXT NOT NULL UNIQUE CHECK (principal_kind = 'LOCAL_ADMIN')
                )
                """);
        execute(connection, """
                CREATE TABLE IF NOT EXISTS local_login (
                    username TEXT PRIMARY KEY COLLATE BINARY,
                    principal_id TEXT NOT NULL UNIQUE
                        REFERENCES local_principal(principal_id),
                    credential_phc TEXT NOT NULL
                        CHECK (credential_phc LIKE '$argon2id$v=19$m=65536,t=3,p=1$%')
                )
                """);
        execute(connection, """
                CREATE TRIGGER IF NOT EXISTS immutable_local_administrator_principal
                BEFORE UPDATE OF principal_id ON local_principal
                BEGIN
                    SELECT RAISE(ABORT, 'local administrator principal is immutable');
                END
                """);
        execute(connection, """
                CREATE TRIGGER IF NOT EXISTS immutable_local_administrator_principal_delete
                BEFORE DELETE ON local_principal
                BEGIN
                    SELECT RAISE(ABORT, 'local administrator principal is immutable');
                END
                """);
    }

    private static boolean hasInitializationState(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT
                            (SELECT COUNT(*) FROM local_principal)
                          + (SELECT COUNT(*) FROM local_login) AS state_count
                        """)) {
            return result.next() && result.getInt("state_count") != 0;
        }
    }

    private static void insertPrincipal(
            Connection connection, LocalAdministratorRecord administrator) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO local_principal(installation_slot, principal_id, principal_kind)
                VALUES (1, ?, 'LOCAL_ADMIN')
                """)) {
            statement.setString(1, administrator.principalId().toString());
            statement.executeUpdate();
        }
    }

    private static void insertLogin(
            Connection connection, LocalAdministratorRecord administrator) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO local_login(username, principal_id, credential_phc)
                VALUES (?, ?, ?)
                """)) {
            statement.setString(1, administrator.username());
            statement.setString(2, administrator.principalId().toString());
            statement.setString(3, administrator.credentialPhc());
            statement.executeUpdate();
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static void rollbackPreservingOriginalFailure(
            Connection connection, Throwable originalFailure) {
        try {
            execute(connection, "ROLLBACK");
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }
}
