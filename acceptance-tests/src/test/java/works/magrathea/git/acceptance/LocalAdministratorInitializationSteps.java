package works.magrathea.git.acceptance;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Base64;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorInfrastructureException;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;

public final class LocalAdministratorInitializationSteps {

    private static final Set<PosixFilePermission> OWNER_ONLY_DIRECTORY = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_ONLY_FILE = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final Set<PosixFilePermission> BROAD_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.GROUP_READ);
    private static final Pattern REQUIRED_CREDENTIAL = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=65536,t=3,p=1\\$([^$]+)\\$([^$]+)$");

    private static final int SUCCESS = 0;
    private static final int INVALID_INVOCATION = 2;
    private static final int INITIALIZATION_REFUSED = 3;
    private static final int INFRASTRUCTURE_UNAVAILABLE = 4;

    private final ProductionBootstrapHarness bootstrap = new ProductionBootstrapHarness();
    private final ProductionWebSurfaceHarness productionWebSurface =
            new ProductionWebSurfaceHarness();
    private Path dataDirectory;
    private char[] validSecret;
    private String[] commandArguments;
    private int firstExitCode;
    private int repeatedExitCode;
    private ByteArrayOutputStream firstOutput;
    private ByteArrayOutputStream firstError;
    private ByteArrayOutputStream repeatedOutput;
    private ByteArrayOutputStream repeatedError;
    private AtomicBoolean webStartupEntered;
    private StoredAdministrator originalAdministrator;

    @After("@REQ-AUTH-001")
    public void removeInstallationFixture() throws IOException {
        if (validSecret != null) {
            Arrays.fill(validSecret, '\0');
        }
        if (dataDirectory != null && Files.exists(dataDirectory)) {
            try (var paths = Files.walk(dataDirectory)) {
                paths.sorted((left, right) -> right.compareTo(left))
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException failure) {
                                throw new IllegalStateException(failure);
                            }
                        });
            }
        }
    }

    @Given("a fresh installation is configured for {string} mode")
    public void freshInstallationIsConfiguredForMode(String mode) throws IOException {
        assertEquals("LOCAL", mode, "The selected slice must use exact LOCAL mode");
        dataDirectory = Files.createTempDirectory("req-auth-001-");
        Files.setPosixFilePermissions(dataDirectory, OWNER_ONLY_DIRECTORY);
    }

    @Given("the service is stopped and the owner-only installation data directory is exclusively locked")
    public void stoppedServiceHasOwnerOnlyLockableDirectory() throws IOException {
        assertFalse(Files.isSymbolicLink(dataDirectory), "The installation directory is a symlink");
        assertEquals(
                OWNER_ONLY_DIRECTORY,
                Files.getPosixFilePermissions(dataDirectory),
                "The installation directory is not owner-only");
        try (OwnerOnlyInstallationLock ignored =
                OwnerOnlyInstallationLock.acquire(dataDirectory)) {
            try {
                OwnerOnlyInstallationLock.acquire(dataDirectory).close();
                throw new AssertionError("A second exclusive installation lock was acquired");
            } catch (LocalAdministratorInfrastructureException expectedRefusal) {
                // The production lock fails closed while the installation operation is held.
            }
        }

        Path symlink = dataDirectory.resolveSibling(dataDirectory.getFileName() + "-symlink");
        Files.createSymbolicLink(symlink, dataDirectory);
        try {
            OwnerOnlyInstallationLock.acquire(symlink).close();
            throw new AssertionError("A symlinked installation directory was accepted");
        } catch (LocalAdministratorInfrastructureException expectedRefusal) {
            // The production directory boundary follows no symlink.
        } finally {
            Files.deleteIfExists(symlink);
        }
    }

    @Given("no local administrator or conflicting initialization state exists")
    public void noInitializationStateExists() {
        Path database = databasePath();
        assertFalse(Files.exists(database), "A fresh installation already has identity state");
    }

    @When("the OS-local operator supplies username {string} and a valid secret through a TTY or stdin secret channel")
    public void operatorInitializesThroughStdin(String username) throws IOException {
        validSecret = "correct-horse-battery-42".toCharArray();
        commandArguments = new String[] {
            "local-admin",
            "init",
            "--data-dir",
            dataDirectory.toString(),
            "--username",
            username,
            "--secret-stdin"
        };
        firstOutput = new ByteArrayOutputStream();
        firstError = new ByteArrayOutputStream();
        webStartupEntered = new AtomicBoolean(false);

        ProductionBootstrapHarness.Launch launch = bootstrap.launch(
                commandArguments,
                stdinSecret(validSecret),
                () -> {
                    throw new AssertionError("The stdin invocation attempted to read from a TTY");
                },
                new java.io.PrintStream(firstOutput, true, StandardCharsets.UTF_8),
                new java.io.PrintStream(firstError, true, StandardCharsets.UTF_8),
                () -> webStartupEntered.set(true));
        firstExitCode = launch.exitCode();

        assertTrue(launch.localAdminCommand(), "The bootstrap launcher did not select local-admin mode");
        assertEquals(SUCCESS, firstExitCode, "Initialization did not succeed");
        assertFalse(webStartupEntered.get(), "The service web startup path was entered");
    }

    @Then("initialization creates exactly one immutable local-administrator principal ID and one case-sensitive login binding")
    public void exactlyOneImmutablePrincipalAndCaseSensitiveBindingExist() throws SQLException, IOException {
        originalAdministrator = readStoredAdministrator();
        UUID principalId = UUID.fromString(originalAdministrator.principalId());
        assertEquals(4, principalId.version(), "The principal UUID is not random version 4");
        assertEquals(2, principalId.variant(), "The principal UUID is not an RFC 4122 variant");
        assertEquals("local.admin", originalAdministrator.username(), "The exact username changed");
        assertEquals(
                OWNER_ONLY_FILE,
                Files.getPosixFilePermissions(databasePath()),
                "The identity database does not have exact owner read/write mode 0600");
        assertEquals(1, count("SELECT COUNT(*) FROM local_principal"), "Principal cardinality changed");
        assertEquals(1, count("SELECT COUNT(*) FROM local_login"), "Login cardinality changed");
        assertEquals(
                0,
                count("SELECT COUNT(*) FROM local_login WHERE username = 'LOCAL.ADMIN' COLLATE BINARY"),
                "The username binding is not case-sensitive");

        assertPrincipalCannotBeChanged(principalId);
        assertSecondAdministratorCannotBeInserted();

        Matcher credential = REQUIRED_CREDENTIAL.matcher(originalAdministrator.credentialPhc());
        assertTrue(credential.matches(), "The stored credential does not use the exact Argon2id v19 PHC profile");
        assertEquals(16, Base64.getDecoder().decode(credential.group(1)).length, "Unexpected salt length");
        assertEquals(32, Base64.getDecoder().decode(credential.group(2)).length, "Unexpected output length");
    }

    @Then("no default, emergency, or second network account exists")
    public void noAlternateAccountExists() throws SQLException {
        assertEquals(
                1,
                count("SELECT COUNT(*) FROM local_principal WHERE principal_kind = 'LOCAL_ADMIN'"),
                "The sole persisted principal is not the local administrator");
        assertEquals(
                0,
                count("SELECT COUNT(*) FROM local_principal WHERE principal_kind <> 'LOCAL_ADMIN'"),
                "An alternate account exists");
    }

    @Then("the secret appears in no command argument, environment variable, URL, log, or response")
    public void secretDoesNotEscapeItsChannel() throws IOException {
        String secretOracle = new String(validSecret);
        assertFalse(String.join(" ", commandArguments).contains(secretOracle), "The secret is in command arguments");
        assertFalse(System.getenv().containsValue(secretOracle), "The secret is in the process environment");
        assertFalse(firstOutput.toString(StandardCharsets.UTF_8).contains(secretOracle), "The secret is in stdout");
        assertFalse(firstError.toString(StandardCharsets.UTF_8).contains(secretOracle), "The secret is in stderr");
        assertFalse(
                contains(Files.readAllBytes(databasePath()), secretOracle.getBytes(StandardCharsets.UTF_8)),
                "The plaintext secret is in SQLite storage");
        assertFalse(
                originalAdministrator.credentialPhc().contains(secretOracle),
                "The persisted credential contains the plaintext secret");

        String[] rejectedSecretArgument = {
            "local-admin",
            "init",
            "--data-dir",
            dataDirectory.toString(),
            "--username",
            "local.admin",
            "--password",
            "argument-secret-must-be-rejected"
        };
        ByteArrayOutputStream rejectionOutput = new ByteArrayOutputStream();
        ByteArrayOutputStream rejectionError = new ByteArrayOutputStream();
        AtomicBoolean rejectionWebStartup = new AtomicBoolean(false);
        ProductionBootstrapHarness.Launch rejection = bootstrap.launch(
                rejectedSecretArgument,
                new ByteArrayInputStream(new byte[0]),
                () -> {
                    throw new AssertionError("An invalid secret argument attempted a TTY read");
                },
                new java.io.PrintStream(rejectionOutput, true, StandardCharsets.UTF_8),
                new java.io.PrintStream(rejectionError, true, StandardCharsets.UTF_8),
                () -> rejectionWebStartup.set(true));
        assertEquals(
                INVALID_INVOCATION,
                rejection.exitCode(),
                "A command-argument secret transport was not rejected");
        assertFalse(rejectionWebStartup.get(), "Rejected secret transport entered web startup");
        assertEquals("", rejectionOutput.toString(StandardCharsets.UTF_8), "Rejected transport emitted stdout");
        assertEquals(
                "Invalid local administrator initialization request.\n",
                rejectionError.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"),
                "Rejected transport did not use the sanitized invocation outcome");
    }

    @Then("no HTTP bootstrap, self-registration, or online initialization endpoint exists")
    public void initializationDoesNotEnterTheOnlineBoundary() throws SQLException {
        assertFalse(webStartupEntered.get(), "A local initialization invocation entered web startup");
        assertEquals(
                "Local administrator initialized.\n",
                firstOutput.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"),
                "The command response is not the stable sanitized outcome");
        assertEquals("", firstError.toString(StandardCharsets.UTF_8), "Initialization emitted an error detail");

        StoredAdministratorBytes beforeProbes = readStoredAdministratorBytes();
        productionWebSurface.assertNoOnlineAdministratorSurface(dataDirectory);
        StoredAdministratorBytes afterProbes = readStoredAdministratorBytes();
        assertArrayEquals(
                beforeProbes.principalId(),
                afterProbes.principalId(),
                "Production HTTP probes changed the persisted principal ID bytes");
        assertArrayEquals(
                beforeProbes.username(),
                afterProbes.username(),
                "Production HTTP probes changed the persisted exact login bytes");
        assertArrayEquals(
                beforeProbes.credentialPhc(),
                afterProbes.credentialPhc(),
                "Production HTTP probes changed the persisted PHC credential bytes");
    }

    @When("the operator repeats initialization for the same installation")
    public void operatorRepeatsInitialization() throws IOException {
        repeatedOutput = new ByteArrayOutputStream();
        repeatedError = new ByteArrayOutputStream();
        AtomicBoolean repeatedWebStartup = new AtomicBoolean(false);
        ProductionBootstrapHarness.Launch launch = bootstrap.launch(
                commandArguments,
                stdinSecret(validSecret),
                () -> {
                    throw new AssertionError("The repeated stdin invocation attempted to read from a TTY");
                },
                new java.io.PrintStream(repeatedOutput, true, StandardCharsets.UTF_8),
                new java.io.PrintStream(repeatedError, true, StandardCharsets.UTF_8),
                () -> repeatedWebStartup.set(true));
        repeatedExitCode = launch.exitCode();
        assertTrue(launch.localAdminCommand(), "The repeated invocation left local-admin mode");
        assertFalse(repeatedWebStartup.get(), "The repeated invocation entered web startup");
    }

    @Then("initialization fails closed without changing the existing principal or credential")
    public void repeatedInitializationFailsWithoutChange() throws SQLException, IOException {
        assertEquals(
                INITIALIZATION_REFUSED,
                repeatedExitCode,
                "Repeated initialization did not fail with the stable refusal");
        assertEquals("", repeatedOutput.toString(StandardCharsets.UTF_8), "Repeat emitted a success response");
        assertEquals(
                "Local administrator initialization was refused.\n",
                repeatedError.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"),
                "Repeat did not emit the sanitized refusal");
        assertEquals(
                originalAdministrator,
                readStoredAdministrator(),
                "Repeat changed the principal, exact username binding, or credential bytes");
        assertEquals(1, count("SELECT COUNT(*) FROM local_principal"), "Repeat changed principal cardinality");
        assertEquals(1, count("SELECT COUNT(*) FROM local_login"), "Repeat changed login cardinality");

        assertBroadlyPermissionedDatabaseIsRefusedWithoutChange();
        assertSymlinkDatabaseIsRefusedWithoutChange();
        assertEquals(
                originalAdministrator,
                readStoredAdministrator(),
                "Invalid database-file probes changed the valid administrator state");
    }

    private void assertBroadlyPermissionedDatabaseIsRefusedWithoutChange() throws IOException {
        Path database = databasePath();
        byte[] validState = Files.readAllBytes(database);
        Files.setPosixFilePermissions(database, BROAD_FILE_PERMISSIONS);
        try {
            assertDatabaseBoundaryRefusal("broadly permissioned database");
            assertTrue(
                    Arrays.equals(validState, Files.readAllBytes(database)),
                    "Refusal changed the broadly permissioned database bytes");
            assertEquals(
                    BROAD_FILE_PERMISSIONS,
                    Files.getPosixFilePermissions(database),
                    "Refusal silently corrected broad database permissions");
        } finally {
            Files.setPosixFilePermissions(database, OWNER_ONLY_FILE);
        }
    }

    private void assertSymlinkDatabaseIsRefusedWithoutChange() throws IOException {
        Path database = databasePath();
        Path validStatePath = database.resolveSibling(database.getFileName() + ".valid-state");
        byte[] validState = Files.readAllBytes(database);
        Files.move(database, validStatePath);
        Files.createSymbolicLink(database, validStatePath.getFileName());
        try {
            assertDatabaseBoundaryRefusal("symlink database");
            assertTrue(Files.isSymbolicLink(database), "Refusal replaced the database symlink");
            assertTrue(
                    Arrays.equals(validState, Files.readAllBytes(validStatePath)),
                    "Refusal changed the symlink target's valid state");
        } finally {
            Files.deleteIfExists(database);
            Files.move(validStatePath, database);
        }
    }

    private void assertDatabaseBoundaryRefusal(String fixture) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        AtomicBoolean boundaryEntered = new AtomicBoolean(false);
        ProductionBootstrapHarness.Launch launch = bootstrap.launch(
                commandArguments,
                stdinSecret(validSecret),
                () -> {
                    throw new AssertionError("The " + fixture + " probe attempted a TTY read");
                },
                new java.io.PrintStream(output, true, StandardCharsets.UTF_8),
                new java.io.PrintStream(error, true, StandardCharsets.UTF_8),
                () -> boundaryEntered.set(true));
        assertTrue(launch.localAdminCommand(), "The " + fixture + " probe left local-admin mode");
        assertFalse(boundaryEntered.get(), "The " + fixture + " probe entered web startup");
        assertEquals(
                INFRASTRUCTURE_UNAVAILABLE,
                launch.exitCode(),
                "The " + fixture + " was not refused at the infrastructure boundary");
        assertEquals("", output.toString(StandardCharsets.UTF_8), "The " + fixture + " emitted stdout");
        assertEquals(
                "Local administrator initialization is unavailable.\n",
                error.toString(StandardCharsets.UTF_8).replace("\r\n", "\n"),
                "The " + fixture + " did not emit the sanitized unavailable outcome");
    }

    private void assertPrincipalCannotBeChanged(UUID principalId) throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE local_principal SET principal_id = ? WHERE principal_id = ?")) {
                statement.setString(1, UUID.randomUUID().toString());
                statement.setString(2, principalId.toString());
                statement.executeUpdate();
                throw new AssertionError("The immutable principal ID was updated");
            } catch (SQLException expectedConstraint) {
                connection.rollback();
            }
        }
    }

    private void assertSecondAdministratorCannotBeInserted() throws SQLException {
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement("""
                    INSERT INTO local_principal(installation_slot, principal_id, principal_kind)
                    VALUES (2, ?, 'LOCAL_ADMIN')
                    """)) {
                statement.setString(1, UUID.randomUUID().toString());
                statement.executeUpdate();
                throw new AssertionError("The schema admitted a second local administrator");
            } catch (SQLException expectedConstraint) {
                connection.rollback();
            }
        }
    }

    private StoredAdministrator readStoredAdministrator() throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT p.principal_id, l.username, l.credential_phc
                        FROM local_principal p
                        JOIN local_login l ON l.principal_id = p.principal_id
                        """)) {
            if (!result.next()) {
                throw new AssertionError("The local administrator was not persisted");
            }
            StoredAdministrator stored = new StoredAdministrator(
                    result.getString("principal_id"),
                    result.getString("username"),
                    result.getString("credential_phc"));
            if (result.next()) {
                throw new AssertionError("More than one local administrator was persisted");
            }
            return stored;
        }
    }

    private StoredAdministratorBytes readStoredAdministratorBytes() throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT p.principal_id, l.username, l.credential_phc
                        FROM local_principal p
                        JOIN local_login l ON l.principal_id = p.principal_id
                        """)) {
            if (!result.next()) {
                throw new AssertionError("The local administrator bytes were not persisted");
            }
            StoredAdministratorBytes stored = new StoredAdministratorBytes(
                    result.getBytes("principal_id"),
                    result.getBytes("username"),
                    result.getBytes("credential_phc"));
            if (result.next()) {
                throw new AssertionError("More than one local administrator was persisted");
            }
            return stored;
        }
    }

    private int count(String sql) throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            if (!result.next()) {
                throw new AssertionError("Count query returned no row");
            }
            return result.getInt(1);
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private Path databasePath() {
        return dataDirectory.resolve(SqliteLocalAdministratorRepository.DATABASE_FILENAME);
    }

    private static ByteArrayInputStream stdinSecret(char[] secret) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (var writer = new java.io.OutputStreamWriter(bytes, StandardCharsets.UTF_8)) {
            writer.write(secret);
            writer.write('\n');
        }
        return new ByteArrayInputStream(bytes.toByteArray());
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        outer:
        for (int index = 0; index <= haystack.length - needle.length; index++) {
            for (int offset = 0; offset < needle.length; offset++) {
                if (haystack[index + offset] != needle[offset]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }

    private static void assertArrayEquals(byte[] expected, byte[] actual, String message) {
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError(message);
        }
    }

    private record StoredAdministrator(String principalId, String username, String credentialPhc) {
    }

    private record StoredAdministratorBytes(byte[] principalId, byte[] username, byte[] credentialPhc) {
    }
}
