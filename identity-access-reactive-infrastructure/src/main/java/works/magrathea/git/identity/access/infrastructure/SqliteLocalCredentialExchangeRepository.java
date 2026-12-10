package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.domain.LocalLoginAttemptKey;
import works.magrathea.git.identity.access.domain.LocalLoginRollingLimiter;
import works.magrathea.git.identity.access.repository.application.LocalBearerPrincipalRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorPrincipalRepository;
import works.magrathea.git.identity.access.repository.application.LocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalCredentialRecord;

/** Owner-only SQLite credential lookup and durable exact-pair rolling limiter adapter. */
public final class SqliteLocalCredentialExchangeRepository
        implements LocalCredentialExchangeRepository, LocalBearerPrincipalRepository,
                LocalAdministratorPrincipalRepository, AutoCloseable {

    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);

    private final Path databasePath;
    private final String jdbcUrl;
    private final Scheduler scheduler;

    public SqliteLocalCredentialExchangeRepository(
            Path dataDirectory, int threadCap, int queueCap) {
        if (threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("SQLite worker capacity must be positive");
        }
        Path directory = OwnerOnlyInstallationLock.validateDirectory(dataDirectory);
        databasePath = directory.resolve(SqliteLocalAdministratorRepository.DATABASE_FILENAME);
        validateDatabaseFile();
        jdbcUrl = "jdbc:sqlite:" + databasePath.toUri().toASCIIString();
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "local-login-sqlite");
    }

    @Override
    public Mono<Optional<LocalCredentialRecord>> findByExactUsername(String username) {
        return Mono.fromCallable(() -> findCredential(username)).subscribeOn(scheduler);
    }

    @Override
    public Mono<Optional<UUID>> findActiveImmutableAdministrator(UUID claimedPrincipalId) {
        return Mono.fromCallable(() -> findAdministrator(claimedPrincipalId))
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<UUID> findActiveSingletonAdministrator() {
        return Mono.fromCallable(this::findSingletonAdministrator)
                .subscribeOn(scheduler)
                .flatMap(Mono::justOrEmpty);
    }

    /** Synchronous pre-listener validation on the bootstrap thread, never on an event loop. */
    public void requireInitializedAdministratorForStartup() {
        if (findSingletonAdministrator().isEmpty()) {
            throw new IllegalStateException("Open web access requires one initialized local administrator");
        }
    }

    private Optional<UUID> findSingletonAdministrator() {
        validateDatabaseFile();
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT principal.principal_id
                        FROM local_principal principal
                        JOIN local_login login ON login.principal_id = principal.principal_id
                        WHERE principal.installation_slot = 1
                          AND principal.principal_kind = 'LOCAL_ADMIN'
                        """);
                ResultSet result = statement.executeQuery()) {
            if (!result.next()) return Optional.empty();
            UUID principal = UUID.fromString(result.getString("principal_id"));
            if (result.next()) throw new LocalAdministratorInfrastructureException();
            return Optional.of(principal);
        } catch (SQLException | IllegalArgumentException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    @Override
    public Mono<LocalLoginRollingLimiter.AttemptDecision> decisionAt(
            LocalLoginAttemptKey key, Instant attemptAt) {
        return Mono.fromCallable(() -> loadLimiter(key, attemptAt).decisionAt(attemptAt))
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<LocalLoginRollingLimiter.AttemptDecision> registerFailure(
            LocalLoginAttemptKey key, Instant failureAt) {
        return Mono.fromCallable(() -> registerFailureTransaction(key, failureAt))
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<Void> clearFailures(LocalLoginAttemptKey key) {
        return Mono.fromRunnable(() -> deleteFailures(key)).subscribeOn(scheduler).then();
    }

    public Path databasePath() {
        return databasePath;
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private Optional<LocalCredentialRecord> findCredential(String username) {
        validateDatabaseFile();
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT principal_id, username, credential_phc
                        FROM local_login
                        WHERE username = ? COLLATE BINARY
                        """)) {
            statement.setString(1, username);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(new LocalCredentialRecord(
                        UUID.fromString(result.getString("principal_id")),
                        result.getString("username"),
                        result.getString("credential_phc")));
            }
        } catch (SQLException | IllegalArgumentException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private Optional<UUID> findAdministrator(UUID claimedPrincipalId) {
        validateDatabaseFile();
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT principal.principal_id
                        FROM local_principal principal
                        JOIN local_login login
                          ON login.principal_id = principal.principal_id
                        WHERE principal.installation_slot = 1
                          AND principal.principal_kind = 'LOCAL_ADMIN'
                          AND principal.principal_id = ?
                        """)) {
            statement.setString(1, claimedPrincipalId.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        ? Optional.of(UUID.fromString(result.getString("principal_id")))
                        : Optional.empty();
            }
        } catch (SQLException | IllegalArgumentException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private LocalLoginRollingLimiter loadLimiter(
            LocalLoginAttemptKey key, Instant attemptAt) {
        validateDatabaseFile();
        try (Connection connection = open()) {
            createLimiterSchema(connection);
            return readLimiter(connection, key, attemptAt);
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private LocalLoginRollingLimiter.AttemptDecision registerFailureTransaction(
            LocalLoginAttemptKey key, Instant failureAt) {
        validateDatabaseFile();
        try (Connection connection = open()) {
            execute(connection, "BEGIN IMMEDIATE");
            try {
                createLimiterSchema(connection);
                pruneExpiredPairFailures(connection, key, failureAt);
                LocalLoginRollingLimiter.AttemptDecision decision =
                        readLimiter(connection, key, failureAt).decisionAt(failureAt);
                if (decision instanceof LocalLoginRollingLimiter.Allowed) {
                    insertFailure(connection, key, failureAt);
                }
                execute(connection, "COMMIT");
                return decision;
            } catch (SQLException | RuntimeException failure) {
                rollback(connection, failure);
                throw failure;
            }
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private static LocalLoginRollingLimiter readLimiter(
            Connection connection,
            LocalLoginAttemptKey key,
            Instant attemptAt) throws SQLException {
        List<Instant> failures = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement("""
                SELECT failed_at_epoch_millis
                FROM local_login_failure
                WHERE direct_remote_ip = ?
                  AND username = ? COLLATE BINARY
                  AND failed_at_epoch_millis > ?
                  AND failed_at_epoch_millis <= ?
                ORDER BY failed_at_epoch_millis, failure_id
                """)) {
            statement.setString(1, key.directRemoteIpAddress().canonicalKey());
            statement.setString(2, key.username());
            statement.setLong(3, attemptAt.minus(WINDOW).toEpochMilli());
            statement.setLong(4, attemptAt.toEpochMilli());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    failures.add(Instant.ofEpochMilli(result.getLong(1)));
                }
            }
        }

        LocalLoginRollingLimiter limiter = LocalLoginRollingLimiter.forKey(key);
        for (Instant failure : failures) {
            limiter = limiter.recordFailureAt(failure);
        }
        return limiter;
    }

    private static void pruneExpiredPairFailures(
            Connection connection,
            LocalLoginAttemptKey key,
            Instant failureAt) throws SQLException {
        try (PreparedStatement prune = connection.prepareStatement("""
                DELETE FROM local_login_failure
                WHERE direct_remote_ip = ?
                  AND username = ? COLLATE BINARY
                  AND failed_at_epoch_millis <= ?
                """)) {
            prune.setString(1, key.directRemoteIpAddress().canonicalKey());
            prune.setString(2, key.username());
            prune.setLong(3, failureAt.minus(WINDOW).toEpochMilli());
            prune.executeUpdate();
        }
    }

    private static void insertFailure(
            Connection connection,
            LocalLoginAttemptKey key,
            Instant failureAt) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO local_login_failure(
                    direct_remote_ip, username, failed_at_epoch_millis)
                VALUES (?, ?, ?)
                """)) {
            insert.setString(1, key.directRemoteIpAddress().canonicalKey());
            insert.setString(2, key.username());
            insert.setLong(3, failureAt.toEpochMilli());
            insert.executeUpdate();
        }
    }

    private void deleteFailures(LocalLoginAttemptKey key) {
        validateDatabaseFile();
        try (Connection connection = open()) {
            createLimiterSchema(connection);
            try (PreparedStatement statement = connection.prepareStatement("""
                    DELETE FROM local_login_failure
                    WHERE direct_remote_ip = ? AND username = ? COLLATE BINARY
                    """)) {
                statement.setString(1, key.directRemoteIpAddress().canonicalKey());
                statement.setString(2, key.username());
                statement.executeUpdate();
            }
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        execute(connection, "PRAGMA foreign_keys = ON");
        execute(connection, "PRAGMA busy_timeout = 5000");
        return connection;
    }

    private static void createLimiterSchema(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS local_login_failure (
                    failure_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    direct_remote_ip TEXT NOT NULL,
                    username TEXT NOT NULL COLLATE BINARY,
                    failed_at_epoch_millis INTEGER NOT NULL
                )
                """);
        execute(connection, """
                CREATE INDEX IF NOT EXISTS local_login_failure_pair_time
                ON local_login_failure(
                    direct_remote_ip, username, failed_at_epoch_millis, failure_id)
                """);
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

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static void rollback(Connection connection, Exception originalFailure) {
        try {
            execute(connection, "ROLLBACK");
        } catch (SQLException rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }
}
