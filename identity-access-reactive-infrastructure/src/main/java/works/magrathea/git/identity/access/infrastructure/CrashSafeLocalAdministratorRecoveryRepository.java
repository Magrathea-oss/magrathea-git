package works.magrathea.git.identity.access.infrastructure;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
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
import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.identity.access.application.LocalAdministratorRecoveryFailpoint;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecoveryIntent;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecoveryRejectedException;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecoveryRepository;

/** SQLite and signing-file adapter implementing the durable REQ-AUTH-005 protocol. */
public final class CrashSafeLocalAdministratorRecoveryRepository
        implements LocalAdministratorRecoveryRepository, AutoCloseable {

    static final String INTENT_TABLE = "local_administrator_recovery_intent";
    static final String AUDIT_TABLE = "local_administrator_recovery_audit";
    static final String EVENT_TYPE = "LOCAL_ADMINISTRATOR_RECOVERED";

    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final long MAX_PREPARED_BYTES = 16_384L;

    private final Path dataDirectory;
    private final Path databasePath;
    private final String jdbcUrl;
    private final InstallationSigningKeyStore signingKeyStore;
    private final Scheduler scheduler;
    private final LocalAdministratorRecoveryFailpoint failpoint;

    public CrashSafeLocalAdministratorRecoveryRepository(
            OwnerOnlyInstallationLock installationLock,
            int threadCap,
            int queueCap,
            LocalAdministratorRecoveryFailpoint failpoint) {
        if (threadCap <= 0 || queueCap <= 0) {
            throw new IllegalArgumentException("Recovery worker capacity must be positive");
        }
        if (installationLock == null || !installationLock.isHeld()) {
            throw new LocalAdministratorInfrastructureException();
        }
        this.failpoint = Objects.requireNonNull(failpoint, "failpoint");
        Path dataDirectory = installationLock.dataDirectory();
        this.dataDirectory = dataDirectory;
        databasePath = this.dataDirectory.resolve(
                SqliteLocalAdministratorRepository.DATABASE_FILENAME);
        validateOwnerOnlyRegularFile(databasePath);
        Path signingPath = this.dataDirectory.resolve(
                InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME);
        if (!Files.exists(signingPath, NOFOLLOW_LINKS)) {
            throw new LocalAdministratorInfrastructureException();
        }
        signingKeyStore = new InstallationSigningKeyStore(this.dataDirectory);
        jdbcUrl = "jdbc:sqlite:" + databasePath.toUri().toASCIIString();
        scheduler = Schedulers.newBoundedElastic(
                threadCap, queueCap, "local-admin-recovery");
    }

    public CrashSafeLocalAdministratorRecoveryRepository(
            OwnerOnlyInstallationLock installationLock,
            int threadCap,
            int queueCap) {
        this(installationLock, threadCap, queueCap, LocalAdministratorRecoveryFailpoint.NONE);
    }

    @Override
    public Mono<Optional<LocalAdministratorRecoveryIntent>> pendingRecovery() {
        return Mono.fromCallable(this::findPendingRecovery)
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<Optional<LocalAdministratorRecord>> completedRecovery() {
        return Mono.fromCallable(this::findCompletedRecovery)
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<LocalAdministratorRecoveryIntent> prepare(String replacementCredentialPhc) {
        Objects.requireNonNull(replacementCredentialPhc, "replacementCredentialPhc");
        return Mono.fromCallable(() -> prepareRecovery(replacementCredentialPhc))
                .subscribeOn(scheduler);
    }

    @Override
    public Mono<Void> activateSigningKey(LocalAdministratorRecoveryIntent intent) {
        Objects.requireNonNull(intent, "intent");
        return Mono.fromRunnable(() -> activate(intent))
                .subscribeOn(scheduler)
                .then();
    }

    @Override
    public Mono<LocalAdministratorRecord> complete(LocalAdministratorRecoveryIntent intent) {
        Objects.requireNonNull(intent, "intent");
        return Mono.fromCallable(() -> completeRecovery(intent))
                .subscribeOn(scheduler);
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private Optional<LocalAdministratorRecoveryIntent> findPendingRecovery() {
        validateOwnerOnlyRegularFile(databasePath);
        try (Connection connection = openConnection()) {
            createRecoverySchema(connection);
            Optional<LocalAdministratorRecoveryIntent> pending = readIntent(connection);
            Path prepared = preparedPath();
            if (pending.isEmpty()) {
                if (Files.exists(prepared, NOFOLLOW_LINKS)) {
                    discardOrphanPrepared(prepared);
                }
                return Optional.empty();
            }
            requirePreparedOrActivated(pending.orElseThrow());
            return pending;
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private Optional<LocalAdministratorRecord> findCompletedRecovery() {
        validateOwnerOnlyRegularFile(databasePath);
        try (Connection connection = openConnection()) {
            createRecoverySchema(connection);
            if (readIntent(connection).isPresent()
                    || count(connection, AUDIT_TABLE) == 0) {
                return Optional.empty();
            }
            return Optional.of(readSoleAdministrator(connection));
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private LocalAdministratorRecoveryIntent prepareRecovery(String replacementCredentialPhc) {
        validateOwnerOnlyRegularFile(databasePath);
        if (Files.exists(preparedPath(), NOFOLLOW_LINKS)) {
            throw new LocalAdministratorInfrastructureException();
        }
        LocalAdministratorRecord administrator;
        try (Connection connection = openConnection()) {
            createRecoverySchema(connection);
            if (readIntent(connection).isPresent()) {
                throw new LocalAdministratorRecoveryRejectedException();
            }
            administrator = readSoleAdministrator(connection);
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }

        InstallationSigningKeyStore.SigningMaterial prepared =
                signingKeyStore.prepareReplacement();
        LocalAdministratorRecoveryIntent intent = new LocalAdministratorRecoveryIntent(
                UUID.randomUUID(),
                administrator.principalId(),
                administrator.username(),
                administrator.credentialPhc(),
                replacementCredentialPhc,
                prepared.kid(),
                UUID.randomUUID(),
                Instant.now());

        try (Connection connection = openConnection()) {
            execute(connection, "BEGIN IMMEDIATE");
            try {
                if (readIntent(connection).isPresent()
                        || !readSoleAdministrator(connection).equals(administrator)) {
                    throw new LocalAdministratorRecoveryRejectedException();
                }
                insertIntent(connection, intent);
                execute(connection, "COMMIT");
            } catch (SQLException | RuntimeException failure) {
                rollbackPreservingOriginalFailure(connection, failure);
                throw failure;
            }
        } catch (LocalAdministratorRecoveryRejectedException failure) {
            throw failure;
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
        forceDatabaseAndDirectory();
        return intent;
    }

    private void activate(LocalAdministratorRecoveryIntent expected) {
        LocalAdministratorRecoveryIntent persisted = requirePersistedIntent(expected);
        requirePreparedOrActivated(persisted);
        signingKeyStore.activatePreparedReplacement(persisted.replacementKid());
    }

    private LocalAdministratorRecord completeRecovery(
            LocalAdministratorRecoveryIntent expected) {
        validateOwnerOnlyRegularFile(databasePath);
        String activeKid = new InstallationSigningKeyStore(dataDirectory)
                .material().kid();
        if (Files.exists(preparedPath(), NOFOLLOW_LINKS)) {
            throw new LocalAdministratorRecoveryRejectedException();
        }
        LocalAdministratorRecord recovered;
        try (Connection connection = openConnection()) {
            execute(connection, "BEGIN IMMEDIATE");
            try {
                LocalAdministratorRecoveryIntent persisted = readIntent(connection)
                        .orElseThrow(LocalAdministratorRecoveryRejectedException::new);
                if (!persisted.equals(expected)) {
                    throw new LocalAdministratorRecoveryRejectedException();
                }
                if (!activeKid.equals(persisted.replacementKid())) {
                    throw new LocalAdministratorRecoveryRejectedException();
                }
                updateCredential(connection, persisted);
                insertAuditMarker(connection, persisted);
                deleteIntent(connection, persisted.operationId());
                recovered = readSoleAdministrator(connection);
                if (!recovered.principalId().equals(persisted.principalId())
                        || !recovered.username().equals(persisted.username())
                        || !recovered.credentialPhc().equals(
                                persisted.replacementCredentialPhc())) {
                    throw new LocalAdministratorRecoveryRejectedException();
                }
                execute(connection, "COMMIT");
            } catch (SQLException | RuntimeException failure) {
                rollbackPreservingOriginalFailure(connection, failure);
                throw failure;
            }
        } catch (LocalAdministratorRecoveryRejectedException failure) {
            throw failure;
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
        failpoint.afterRecoveryCommit();
        forceDatabaseAndDirectory();
        requireNoRecoveryArtifacts();
        return recovered;
    }

    private LocalAdministratorRecoveryIntent requirePersistedIntent(
            LocalAdministratorRecoveryIntent expected) {
        try (Connection connection = openConnection()) {
            LocalAdministratorRecoveryIntent persisted = readIntent(connection)
                    .orElseThrow(LocalAdministratorRecoveryRejectedException::new);
            if (!persisted.equals(expected)) {
                throw new LocalAdministratorRecoveryRejectedException();
            }
            return persisted;
        } catch (SQLException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private void requirePreparedOrActivated(LocalAdministratorRecoveryIntent intent) {
        Path prepared = preparedPath();
        if (Files.exists(prepared, NOFOLLOW_LINKS)) {
            if (!signingKeyStore.preparedReplacement().kid().equals(intent.replacementKid())) {
                throw new LocalAdministratorInfrastructureException();
            }
            return;
        }
        if (!new InstallationSigningKeyStore(dataDirectory)
                .material().kid().equals(intent.replacementKid())) {
            throw new LocalAdministratorInfrastructureException();
        }
    }

    private Connection openConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        execute(connection, "PRAGMA foreign_keys = ON");
        execute(connection, "PRAGMA busy_timeout = 5000");
        execute(connection, "PRAGMA synchronous = FULL");
        execute(connection, "PRAGMA secure_delete = ON");
        return connection;
    }

    static void createRecoverySchema(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE IF NOT EXISTS local_administrator_recovery_intent (
                    installation_slot INTEGER PRIMARY KEY CHECK (installation_slot = 1),
                    operation_id TEXT NOT NULL UNIQUE,
                    principal_id TEXT NOT NULL,
                    username TEXT NOT NULL COLLATE BINARY,
                    previous_credential_phc TEXT NOT NULL,
                    replacement_credential_phc TEXT NOT NULL,
                    replacement_kid TEXT NOT NULL,
                    event_id TEXT NOT NULL UNIQUE,
                    occurred_at TEXT NOT NULL
                )
                """);
        execute(connection, """
                CREATE TABLE IF NOT EXISTS local_administrator_recovery_audit (
                    event_id TEXT PRIMARY KEY,
                    event_type TEXT NOT NULL
                        CHECK (event_type = 'LOCAL_ADMINISTRATOR_RECOVERED'),
                    principal_id TEXT NOT NULL,
                    occurred_at TEXT NOT NULL
                )
                """);
    }

    static Optional<LocalAdministratorRecoveryIntent> readIntent(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT operation_id, principal_id, username,
                               previous_credential_phc, replacement_credential_phc,
                               replacement_kid, event_id, occurred_at
                        FROM local_administrator_recovery_intent
                        """)) {
            if (!result.next()) {
                return Optional.empty();
            }
            LocalAdministratorRecoveryIntent intent = new LocalAdministratorRecoveryIntent(
                    UUID.fromString(result.getString("operation_id")),
                    UUID.fromString(result.getString("principal_id")),
                    result.getString("username"),
                    result.getString("previous_credential_phc"),
                    result.getString("replacement_credential_phc"),
                    result.getString("replacement_kid"),
                    UUID.fromString(result.getString("event_id")),
                    Instant.parse(result.getString("occurred_at")));
            if (result.next()) {
                throw new LocalAdministratorInfrastructureException();
            }
            return Optional.of(intent);
        } catch (IllegalArgumentException invalidPersistedValue) {
            throw new LocalAdministratorInfrastructureException(invalidPersistedValue);
        }
    }

    static LocalAdministratorRecord readSoleAdministrator(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT p.principal_id, p.principal_kind,
                               l.username, l.credential_phc
                        FROM local_principal p
                        JOIN local_login l ON l.principal_id = p.principal_id
                        WHERE p.installation_slot = 1
                        """)) {
            if (!result.next() || !"LOCAL_ADMIN".equals(result.getString("principal_kind"))) {
                throw new LocalAdministratorRecoveryRejectedException();
            }
            LocalAdministratorRecord administrator = new LocalAdministratorRecord(
                    UUID.fromString(result.getString("principal_id")),
                    result.getString("username"),
                    result.getString("credential_phc"));
            if (result.next()
                    || count(connection, "local_principal") != 1
                    || count(connection, "local_login") != 1) {
                throw new LocalAdministratorRecoveryRejectedException();
            }
            return administrator;
        } catch (IllegalArgumentException invalidPersistedValue) {
            throw new LocalAdministratorRecoveryRejectedException(invalidPersistedValue);
        }
    }

    private static void insertIntent(
            Connection connection, LocalAdministratorRecoveryIntent intent) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO local_administrator_recovery_intent(
                    installation_slot, operation_id, principal_id, username,
                    previous_credential_phc, replacement_credential_phc,
                    replacement_kid, event_id, occurred_at)
                VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setString(1, intent.operationId().toString());
            statement.setString(2, intent.principalId().toString());
            statement.setString(3, intent.username());
            statement.setString(4, intent.previousCredentialPhc());
            statement.setString(5, intent.replacementCredentialPhc());
            statement.setString(6, intent.replacementKid());
            statement.setString(7, intent.eventId().toString());
            statement.setString(8, intent.occurredAt().toString());
            requireOne(statement.executeUpdate());
        }
    }

    private static void updateCredential(
            Connection connection, LocalAdministratorRecoveryIntent intent) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE local_login
                SET credential_phc = ?
                WHERE username = ? COLLATE BINARY
                  AND principal_id = ?
                  AND credential_phc = ?
                """)) {
            statement.setString(1, intent.replacementCredentialPhc());
            statement.setString(2, intent.username());
            statement.setString(3, intent.principalId().toString());
            statement.setString(4, intent.previousCredentialPhc());
            requireOne(statement.executeUpdate());
        }
    }

    private static void insertAuditMarker(
            Connection connection, LocalAdministratorRecoveryIntent intent) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO local_administrator_recovery_audit(
                    event_id, event_type, principal_id, occurred_at)
                VALUES (?, 'LOCAL_ADMINISTRATOR_RECOVERED', ?, ?)
                """)) {
            statement.setString(1, intent.eventId().toString());
            statement.setString(2, intent.principalId().toString());
            statement.setString(3, intent.occurredAt().toString());
            requireOne(statement.executeUpdate());
        }
    }

    private static void deleteIntent(Connection connection, UUID operationId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                DELETE FROM local_administrator_recovery_intent
                WHERE operation_id = ?
                """)) {
            statement.setString(1, operationId.toString());
            requireOne(statement.executeUpdate());
        }
    }

    private void discardOrphanPrepared(Path prepared) {
        validateOwnerOnlyRegularFile(prepared);
        try {
            long size = Files.size(prepared);
            if (size <= 0 || size > MAX_PREPARED_BYTES) {
                throw new LocalAdministratorInfrastructureException();
            }
            byte[] zeroes = new byte[(int) size];
            try (FileChannel channel = FileChannel.open(prepared, WRITE, NOFOLLOW_LINKS)) {
                ByteBuffer buffer = ByteBuffer.wrap(zeroes);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.truncate(size);
                channel.force(true);
            } finally {
                Arrays.fill(zeroes, (byte) 0);
            }
            Files.delete(prepared);
            forceDirectory(dataDirectory);
        } catch (IOException | UnsupportedOperationException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private void forceDatabaseAndDirectory() {
        try (FileChannel database = FileChannel.open(databasePath, WRITE)) {
            database.force(true);
            forceDirectory(dataDirectory);
        } catch (IOException | UnsupportedOperationException failure) {
            throw new LocalAdministratorInfrastructureException(failure);
        }
    }

    private void requireNoRecoveryArtifacts() {
        if (Files.exists(preparedPath(), NOFOLLOW_LINKS)
                || Files.exists(Path.of(databasePath + "-journal"), NOFOLLOW_LINKS)
                || Files.exists(Path.of(databasePath + "-wal"), NOFOLLOW_LINKS)
                || Files.exists(Path.of(databasePath + "-shm"), NOFOLLOW_LINKS)) {
            throw new LocalAdministratorInfrastructureException();
        }
    }

    private Path preparedPath() {
        return dataDirectory.resolve(InstallationSigningKeyStore.RECOVERY_PREPARED_FILENAME);
    }

    private static void validateOwnerOnlyRegularFile(Path path) {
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

    private static int count(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            if (!result.next()) {
                throw new LocalAdministratorInfrastructureException();
            }
            return result.getInt(1);
        }
    }

    private static void requireOne(int affectedRows) {
        if (affectedRows != 1) {
            throw new LocalAdministratorRecoveryRejectedException();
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

    private static void forceDirectory(Path directory) throws IOException {
        try (FileChannel channel = FileChannel.open(directory, READ)) {
            channel.force(true);
        }
    }
}
