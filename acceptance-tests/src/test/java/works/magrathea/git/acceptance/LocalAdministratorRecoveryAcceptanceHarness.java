package works.magrathea.git.acceptance;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.reactive.function.server.support.RouterFunctionMapping;
import org.springframework.web.reactive.result.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.identity.access.application.LocalAdministratorRecoveryFailpoint;
import works.magrathea.git.identity.access.application.RecoverLocalAdministratorCommand;
import works.magrathea.git.identity.access.infrastructure.Argon2idLocalCredentialHasher;
import works.magrathea.git.identity.access.infrastructure.Argon2idLocalCredentialVerifier;
import works.magrathea.git.identity.access.infrastructure.Es256LocalAccessTokenIssuer;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.LocalAdministratorInfrastructureException;
import works.magrathea.git.identity.access.infrastructure.OfflineLocalAdministratorRecoverySession;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;

/** Production-boundary acceptance harness for the isolated REQ-AUTH-005 RED. */
final class LocalAdministratorRecoveryAcceptanceHarness implements AutoCloseable {

    private static final String DOCUMENTED_DATA_DIRECTORY = "/var/lib/magrathea-git";
    private static final UUID INSTALLATION_ID =
            UUID.fromString("8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1");
    private static final UUID PRINCIPAL_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    private static final String USERNAME = "local.admin";
    private static final URI PUBLIC_ORIGIN = URI.create("http://127.0.0.1");
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final Pattern EXACT_PHC = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=65536,t=3,p=1\\$([^$]+)\\$([^$]+)$");
    private static final Pattern SAFE_SQL_IDENTIFIER = Pattern.compile("[A-Za-z0-9_]+");
    private static final Set<String> EXACT_AUDIT_FIELDS = Set.of(
            "event_id", "event_type", "principal_id", "occurred_at");
    private static final String ABSENT_CAPABILITY =
            "REQ-AUTH-005 production local-administrator recovery capability is absent: the"
                    + " packaged local-admin recover command was rejected before any stopped-service"
                    + " atomic credential, signing-key, and recovery-audit replacement";
    private static final ObjectMapper JSON = JsonMapper.builder().build();

    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private final char[] oldSecret = ("old-local-secret-" + UUID.randomUUID()).toCharArray();
    private final char[] replacementSecret =
            ("replacement-local-secret-" + UUID.randomUUID()).toCharArray();

    private Path dataDirectory;
    private Path blockedDirectory;
    private Path interruptedDirectory;
    private Path orphanPreparedDirectory;
    private Path postCommitDirectory;
    private Path ttyDirectory;
    private Path packagedJar;
    private List<String> recoveryArguments;
    private AdministratorSnapshot initialAdministrator;
    private AdministratorSnapshot recoveredAdministrator;
    private String oldCredentialPhc;
    private String oldToken;
    private String predecessorKid;
    private byte[] predecessorMaterialBytes;
    private byte[] predecessorPrivateKey;
    private byte[] predecessorPublicKey;
    private ProcessResult recoveryResult;
    private Set<String> observedRecoveryFileNames = Set.of();
    private boolean observedHeldRecoveryLock;
    private AuditMarker auditMarker;
    private String postCommitKid;
    private SecuritySnapshot postCommitSnapshot;
    private URLClassLoader bootstrapLoader;
    private ConfigurableApplicationContext runtime;
    private int runtimePort;
    private HttpResponse<String> oldTokenResponse;
    private HttpResponse<String> discoveryResponse;
    private HttpResponse<String> oldCredentialResponse;
    private HttpResponse<String> replacementCredentialResponse;
    private URI exchangeTarget;

    void prepareStoppedLocalInstallation(String mode, String documentedDataDirectory)
            throws Exception {
        assertEquals("LOCAL", mode, "The recovery fixture left LOCAL mode");
        assertEquals(
                DOCUMENTED_DATA_DIRECTORY,
                documentedDataDirectory,
                "The documented production data directory changed");
        dataDirectory = Files.createTempDirectory("req-auth-005-");
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        assertFalse(Files.isSymbolicLink(dataDirectory), "The fixture data directory is a symlink");
        assertEquals(
                OWNER_DIRECTORY_PERMISSIONS,
                Files.getPosixFilePermissions(dataDirectory),
                "The fixture data directory is not owner-only");
        try (OwnerOnlyInstallationLock held = OwnerOnlyInstallationLock.acquire(dataDirectory)) {
            assertCompetingLockIsRefused(dataDirectory);
        }
    }

    void installInitialAdministrator(String principalId, String username) throws Exception {
        assertEquals(PRINCIPAL_ID, UUID.fromString(principalId), "The immutable principal changed");
        assertEquals(USERNAME, username, "The exact case-sensitive username changed");
        oldCredentialPhc = hash(oldSecret);
        assertExactPhc(oldCredentialPhc, 16, 32);
        try (SqliteLocalAdministratorRepository repository =
                new SqliteLocalAdministratorRepository(dataDirectory, 1, 8)) {
            LocalAdministratorRecord stored = repository.initialize(
                            new LocalAdministratorRecord(
                                    PRINCIPAL_ID, USERNAME, oldCredentialPhc))
                    .block(Duration.ofSeconds(30));
            assertNotNull(stored, "The real LOCAL initialization returned no administrator");
        }
        initialAdministrator = readAdministrator(dataDirectory);
        assertEquals(
                new AdministratorSnapshot(PRINCIPAL_ID.toString(), USERNAME, oldCredentialPhc),
                initialAdministrator,
                "The real SQLite fixture did not preserve exact LOCAL identity state");
    }

    void issueOutstandingPredecessorToken(String keyIdMember) throws Exception {
        assertEquals("kid", keyIdMember, "The predecessor key identifier member changed");
        InstallationSigningKeyStore keyStore = new InstallationSigningKeyStore(dataDirectory);
        predecessorKid = keyStore.material().kid();
        predecessorPrivateKey = keyStore.material().privateKey().getEncoded().clone();
        predecessorPublicKey = keyStore.material().publicKey().getEncoded().clone();
        predecessorMaterialBytes = Files.readAllBytes(keyStore.materialPath());
        try (Es256LocalAccessTokenIssuer issuer =
                new Es256LocalAccessTokenIssuer(INSTALLATION_ID, keyStore, 1, 8)) {
            oldToken = issuer.issue(PRINCIPAL_ID, Instant.now()).block(Duration.ofSeconds(10));
        }
        assertNotNull(oldToken, "The real production issuer returned no predecessor token");
        SignedJWT parsed = SignedJWT.parse(oldToken);
        assertEquals(JWSAlgorithm.ES256, parsed.getHeader().getAlgorithm(),
                "The predecessor fixture token is not ES256");
        assertEquals(predecessorKid, parsed.getHeader().getKeyID(),
                "The predecessor fixture token does not use the current kid");
        assertTrue(parsed.verify(new ECDSAVerifier(keyStore.material().publicKey())),
                "The predecessor fixture token does not verify with real signing material");
        assertEquals(PRINCIPAL_ID.toString(), parsed.getJWTClaimsSet().getSubject(),
                "The predecessor fixture token subject changed");

        blockedDirectory = copyInstallation(dataDirectory, "req-auth-005-blocked-");
        interruptedDirectory = copyInstallation(dataDirectory, "req-auth-005-interrupted-");
        orphanPreparedDirectory = copyInstallation(
                dataDirectory, "req-auth-005-orphan-prepared-");
        postCommitDirectory = copyInstallation(
                dataDirectory, "req-auth-005-post-commit-");
        ttyDirectory = copyInstallation(dataDirectory, "req-auth-005-tty-");
    }

    void preparePackagedRecoveryCommand(String ttyCommand, String stdinCommand) throws Exception {
        assertEquals(
                "local-admin recover --data-dir " + DOCUMENTED_DATA_DIRECTORY,
                ttyCommand,
                "The authoritative TTY recovery command changed");
        assertEquals(
                "local-admin recover --data-dir " + DOCUMENTED_DATA_DIRECTORY
                        + " --secret-stdin",
                stdinCommand,
                "The authoritative stdin recovery command changed");
        packagedJar = locatePackagedProductionJar();
        assertPackagedBootJar(packagedJar);
        recoveryArguments = List.of(
                "local-admin",
                "recover",
                "--data-dir",
                dataDirectory.toString(),
                "--secret-stdin");
        String replacementOracle = new String(replacementSecret);
        assertFalse(String.join(" ", recoveryArguments).contains(replacementOracle),
                "The replacement secret was copied into a command argument");
    }

    void executePackagedRecoveryThroughStdin() throws Exception {
        assertNotNull(recoveryArguments, "The packaged recovery command was not prepared");
        byte[] stateBefore = installationDigest(dataDirectory);
        RecoveryExecution execution = runPackagedRecovery(
                dataDirectory, replacementSecret, true, false);
        recoveryResult = execution.result();
        observedRecoveryFileNames = execution.observedFileNames();
        observedHeldRecoveryLock = execution.observedHeldLock();

        if (recoveryResult.exitCode() == 2
                && normalizeLines(recoveryResult.standardError())
                        .equals("Invalid local administrator initialization request.\n")
                && Arrays.equals(stateBefore, installationDigest(dataDirectory))) {
            throw new UnsupportedOperationException(ABSENT_CAPABILITY);
        }
        assertEquals(0, recoveryResult.exitCode(),
                "The packaged production recovery command did not succeed; stderr="
                        + sanitize(recoveryResult.standardError()));
        recoveredAdministrator = readAdministrator(dataDirectory);
        assertTtyProductionDispatch();
    }

    private void assertTtyProductionDispatch() throws Exception {
        AtomicBoolean webStartup = new AtomicBoolean();
        AtomicInteger secretReads = new AtomicInteger();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        String[] arguments = {
                "local-admin", "recover", "--data-dir", ttyDirectory.toString()
        };
        ProductionBootstrapHarness.Launch launch = new ProductionBootstrapHarness().launch(
                arguments,
                java.io.InputStream.nullInputStream(),
                () -> {
                    secretReads.incrementAndGet();
                    return replacementSecret.clone();
                },
                new java.io.PrintStream(output, true, StandardCharsets.UTF_8),
                new java.io.PrintStream(error, true, StandardCharsets.UTF_8),
                () -> webStartup.set(true));

        assertTrue(launch.localAdminCommand(),
                "The exact no-flag TTY command bypassed production local-admin dispatch");
        assertEquals(0, launch.exitCode(),
                "The exact no-flag TTY production dispatch failed: "
                        + sanitize(error.toString(StandardCharsets.UTF_8)));
        assertEquals(1, secretReads.get(),
                "The production ConsoleSecretSource was not used exactly once");
        assertFalse(webStartup.get(),
                "The exact no-flag TTY production dispatch entered web startup");
        assertEquivalentRecoveredInstallation(ttyDirectory, 1);
    }

    void assertStoppedServiceAndCompleteExclusiveLock() throws Exception {
        RuntimeLaunch live = startRuntime(blockedDirectory);
        try {
            assertTrue(live.context().containsBean("localRuntimeInstallationLock"),
                    "The LOCAL runtime installation-lock lifecycle bean was not assembled");
            assertExternalLockProbeIsRefused(blockedDirectory);
            HttpResponse<String> discovery = client.send(
                    HttpRequest.newBuilder(URI.create(
                                    "http://127.0.0.1:" + live.port() + "/api"))
                            .timeout(Duration.ofSeconds(10))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertEquals(200, discovery.statusCode(),
                    "The equivalent LOCAL runtime was not live before lock-refusal evidence");
            byte[] blockedBefore = installationDigest(blockedDirectory);
            RecoveryExecution blocked = runPackagedRecovery(
                    blockedDirectory, replacementSecret, false, false);
            assertExternalLockProbeIsRefused(blockedDirectory);
            assertTrue(blocked.result().exitCode() != 0,
                    "Packaged recovery proceeded while the real LOCAL runtime was live; exit="
                            + blocked.result().exitCode() + ", stderr="
                            + sanitize(blocked.result().standardError()));
            assertArrayEquals(blockedBefore, installationDigest(blockedDirectory),
                    "A live-runtime lock-refused recovery changed installation bytes");
        } finally {
            live.context().close();
            live.loader().close();
        }

        RecoveryExecution afterShutdown = runPackagedRecovery(
                blockedDirectory, replacementSecret, false, false);
        assertEquals(0, afterShutdown.result().exitCode(),
                "Packaged recovery remained locked after LOCAL runtime shutdown");
        assertEquivalentRecoveredInstallation(blockedDirectory, 1);
        assertTrue(observedHeldRecoveryLock,
                "The successful packaged recovery was never observed holding its installation lock");
        assertFalse(Files.isSymbolicLink(dataDirectory),
                "Recovery replaced the installation directory with a symlink");
        assertEquals(OWNER_DIRECTORY_PERMISSIONS, Files.getPosixFilePermissions(dataDirectory),
                "Recovery broadened installation-directory permissions");
    }

    void assertReplacementSecretConfinement() throws Exception {
        String replacementOracle = new String(replacementSecret);
        assertFalse(String.join(" ", recoveryArguments).contains(replacementOracle),
                "The replacement secret appeared in command arguments");
        assertFalse(System.getenv().containsValue(replacementOracle),
                "The replacement secret appeared in the harness environment");
        assertFalse(recoveryResult.standardOutput().contains(replacementOracle),
                "The replacement secret appeared in command stdout");
        assertFalse(recoveryResult.standardError().contains(replacementOracle),
                "The replacement secret appeared in command stderr");
        assertArgumentAndEnvironmentSecretInputsAreRejected();
        for (Path file : regularFiles(dataDirectory)) {
            assertFalse(contains(Files.readAllBytes(file), bytes(replacementSecret)),
                    "The replacement secret appeared raw in " + file.getFileName());
        }
    }

    void assertOnlyCredentialChanged() throws Exception {
        recoveredAdministrator = readAdministrator(dataDirectory);
        assertEquals(initialAdministrator.principalId(), recoveredAdministrator.principalId(),
                "Recovery changed the immutable principal ID");
        assertEquals(initialAdministrator.username(), recoveredAdministrator.username(),
                "Recovery changed the exact username");
        assertFalse(initialAdministrator.credentialPhc().equals(
                        recoveredAdministrator.credentialPhc()),
                "Recovery retained the predecessor PHC credential");
        try (Connection connection = openDatabase(dataDirectory);
                Statement statement = connection.createStatement()) {
            assertCount(statement, "SELECT COUNT(*) FROM local_principal", 1,
                    "Principal cardinality changed");
            assertCount(statement, "SELECT COUNT(*) FROM local_login", 1,
                    "Login cardinality changed");
        }
    }

    void assertExactReplacementCredential(
            int saltBytes,
            int outputBytes,
            String memoryCost,
            String iterationCost,
            String parallelism) throws Exception {
        assertEquals(16, saltBytes, "The replacement PHC salt length changed");
        assertEquals(32, outputBytes, "The replacement PHC output length changed");
        assertEquals("m=65536", memoryCost, "The replacement PHC memory cost changed");
        assertEquals("t=3", iterationCost, "The replacement PHC iteration cost changed");
        assertEquals("p=1", parallelism, "The replacement PHC parallelism changed");
        String replacementPhc = readAdministrator(dataDirectory).credentialPhc();
        assertExactPhc(replacementPhc, saltBytes, outputBytes);
        assertFalse(replacementPhc.equals(oldCredentialPhc),
                "Recovery reused the predecessor PHC credential");
        try (Argon2idLocalCredentialVerifier verifier =
                new Argon2idLocalCredentialVerifier(1, 8)) {
            assertEquals(Boolean.FALSE,
                    verifier.verify(oldSecret, replacementPhc).block(Duration.ofSeconds(30)),
                    "The predecessor secret still verifies after recovery");
            assertEquals(Boolean.TRUE,
                    verifier.verify(replacementSecret, replacementPhc).block(Duration.ofSeconds(30)),
                    "The replacement secret does not verify against the fresh PHC");
        }
    }

    void assertAtomicP256Replacement(String keyIdMember) throws Exception {
        assertEquals("kid", keyIdMember, "The current key identifier member changed");
        InstallationSigningKeyStore current = new InstallationSigningKeyStore(dataDirectory);
        assertFalse(Arrays.equals(predecessorMaterialBytes,
                        Files.readAllBytes(current.materialPath())),
                "Recovery retained predecessor signing material bytes");
        assertEquals(256,
                current.material().publicKey().getParams().getCurve().getField().getFieldSize(),
                "The replacement signing key is not P-256");
        assertEquals("EC", current.material().privateKey().getAlgorithm(),
                "The replacement private key is not EC");
        assertEquals(OWNER_FILE_PERMISSIONS,
                Files.getPosixFilePermissions(current.materialPath()),
                "The replacement signing material is not owner-only");
        assertFalse(Files.isSymbolicLink(current.materialPath()),
                "The replacement signing material is a symlink");
        assertTrue(observedRecoveryFileNames.contains(
                        InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME),
                "The successful command did not expose the canonical atomic signing target");
    }

    void assertKeyIdChanged(String currentKeyId, String predecessorKeyId) {
        assertEquals("kid", currentKeyId, "The current key identifier member changed");
        assertEquals("kid", predecessorKeyId, "The predecessor key identifier member changed");
        String current = new InstallationSigningKeyStore(dataDirectory).material().kid();
        assertFalse(current.equals(predecessorKid),
                "Recovery retained the predecessor opaque kid");
        assertTrue(decodedBase64UrlLength(current) >= 16,
                "The replacement kid has less than 128 bits of random opacity");
    }

    void assertNoPredecessorMaterialRemains() throws Exception {
        for (Path file : regularFiles(dataDirectory)) {
            byte[] content = Files.readAllBytes(file);
            assertFalse(contains(content, predecessorPrivateKey),
                    "Predecessor private-key material remains in " + file.getFileName());
            assertFalse(contains(content, predecessorPublicKey),
                    "Predecessor public-key material remains in " + file.getFileName());
            String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
            assertFalse(name.contains("history") || name.endsWith(".tmp") || name.contains("backup"),
                    "A key-history or temporary replacement artifact remains: " + name);
        }
        long signingFiles = regularFiles(dataDirectory).stream()
                .filter(path -> path.getFileName().toString().contains("signing"))
                .count();
        assertEquals(1L, signingFiles,
                "Recovery left more than one signing-material file");
    }

    void assertExactAuditMarker(
            String fieldSet,
            String eventId,
            String eventType,
            String principalId,
            String occurredAt,
            String utcSuffix) throws Exception {
        assertEquals("{event_id,event_type,principal_id,occurred_at}", fieldSet,
                "The required audit field set changed");
        assertEquals("event_id", eventId, "The audit event-ID field changed");
        assertEquals("event_type=LOCAL_ADMINISTRATOR_RECOVERED", eventType,
                "The recovery event type changed");
        assertEquals(PRINCIPAL_ID, UUID.fromString(principalId),
                "The audit principal changed");
        assertEquals("occurred_at", occurredAt, "The audit timestamp field changed");
        assertEquals("Z", utcSuffix, "The audit timestamp UTC suffix changed");
        List<AuditMarker> markers = findRecoveryAuditMarkers(dataDirectory);
        assertEquals(1, markers.size(), "Recovery did not commit exactly one audit marker");
        auditMarker = markers.getFirst();
        UUID.fromString(auditMarker.eventId());
        assertEquals("LOCAL_ADMINISTRATOR_RECOVERED", auditMarker.eventType(),
                "The durable recovery event type changed");
        assertEquals(PRINCIPAL_ID.toString(), auditMarker.principalId(),
                "The durable audit principal changed");
        assertTrue(auditMarker.occurredAt().endsWith("Z"),
                "The durable audit timestamp is not UTC Z form");
        try {
            Instant.parse(auditMarker.occurredAt());
            DateTimeFormatter.ISO_INSTANT.parse(auditMarker.occurredAt());
        } catch (DateTimeParseException failure) {
            throw new AssertionError("The durable audit timestamp is not RFC 3339 UTC", failure);
        }
    }

    void assertAuditMarkerContainsNoSensitiveMaterial(String keyId) throws Exception {
        assertEquals("kid", keyId, "The forbidden audit key identifier member changed");
        assertNotNull(auditMarker, "The exact recovery audit marker was not loaded");
        String audit = String.join("|", auditMarker.values());
        for (String forbidden : List.of(
                new String(oldSecret),
                new String(replacementSecret),
                oldCredentialPhc,
                readAdministrator(dataDirectory).credentialPhc(),
                predecessorKid,
                new InstallationSigningKeyStore(dataDirectory).material().kid())) {
            assertFalse(audit.contains(forbidden),
                    "The recovery audit marker contains sensitive material");
        }
    }

    void assertNoAlternateRecoveryOrAdministrator() throws Exception {
        try (Connection connection = openDatabase(dataDirectory);
                Statement statement = connection.createStatement()) {
            assertCount(statement, "SELECT COUNT(*) FROM local_principal", 1,
                    "Recovery created another principal");
            assertCount(statement, "SELECT COUNT(*) FROM local_login", 1,
                    "Recovery created another login");
        }
        assertEquals(1, findRecoveryAuditMarkers(dataDirectory).size(),
                "Recovery created an alternate audit path");
    }

    void interruptEquivalentRecoveryAfterKeyActivation() throws Exception {
        byte[] predecessor = Files.readAllBytes(interruptedDirectory.resolve(
                InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME));
        try (OfflineLocalAdministratorRecoverySession session =
                OfflineLocalAdministratorRecoverySession.open(
                        interruptedDirectory,
                        () -> { throw new ExpectedRecoveryInterruption(); })) {
            RecoverLocalAdministratorCommand command =
                    new RecoverLocalAdministratorCommand(replacementSecret);
            try {
                session.useCase().recover(command).toFuture().get();
                throw new AssertionError(
                        "The production recovery failpoint did not interrupt execution");
            } catch (java.util.concurrent.ExecutionException failure) {
                assertTrue(failure.getCause() instanceof ExpectedRecoveryInterruption,
                        "Recovery failed outside the deterministic post-activation failpoint");
            }
        }
        assertFalse(Arrays.equals(predecessor, Files.readAllBytes(interruptedDirectory.resolve(
                        InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME))),
                "The interruption fixture did not activate replacement signing material");
        assertEquals(oldCredentialPhc,
                readAdministrator(interruptedDirectory).credentialPhc(),
                "The interruption occurred after credential commit instead of before it");
        assertTrue(findRecoveryAuditMarkers(interruptedDirectory).isEmpty(),
                "The interruption occurred after the recovery audit commit");

        try (OwnerOnlyInstallationLock ignored =
                OwnerOnlyInstallationLock.acquire(orphanPreparedDirectory)) {
            new InstallationSigningKeyStore(orphanPreparedDirectory).prepareReplacement();
        }

        LocalAdministratorRecoveryFailpoint postCommitFailpoint =
                new LocalAdministratorRecoveryFailpoint() {
                    @Override
                    public void afterSigningKeyActivation() {
                    }

                    @Override
                    public void afterRecoveryCommit() {
                        throw new ExpectedPostCommitInterruption();
                    }
                };
        try (OfflineLocalAdministratorRecoverySession session =
                OfflineLocalAdministratorRecoverySession.open(
                        postCommitDirectory, postCommitFailpoint)) {
            RecoverLocalAdministratorCommand command =
                    new RecoverLocalAdministratorCommand(replacementSecret);
            try {
                session.useCase().recover(command).toFuture().get();
                throw new AssertionError(
                        "The deterministic post-COMMIT failpoint did not interrupt execution");
            } catch (java.util.concurrent.ExecutionException failure) {
                assertTrue(failure.getCause() instanceof ExpectedPostCommitInterruption,
                        "Recovery failed outside the deterministic post-COMMIT failpoint");
            }
        }
        assertEquivalentRecoveredInstallation(postCommitDirectory, 1);
        postCommitKid = new InstallationSigningKeyStore(postCommitDirectory).material().kid();
        postCommitSnapshot = securitySnapshot(postCommitDirectory);
    }

    void assertInterruptedInstallationFailsClosedAndResumes() throws Exception {
        RecoveryExecution committedRetry = runPackagedRecovery(
                postCommitDirectory, replacementSecret, false, false);
        assertEquals(0, committedRetry.result().exitCode(),
                "The same packaged command did not recognize committed recovery state");
        assertEquals(postCommitSnapshot, securitySnapshot(postCommitDirectory),
                "A same-secret post-COMMIT retry changed credential, key, or audit state");
        assertEquals(postCommitKid,
                new InstallationSigningKeyStore(postCommitDirectory).material().kid(),
                "A same-secret post-COMMIT retry rotated the current kid again");
        assertEquals(1, findRecoveryAuditMarkers(postCommitDirectory).size(),
                "A same-secret post-COMMIT retry created a second audit marker");

        char[] differentReplacement =
                ("different-replacement-" + UUID.randomUUID()).toCharArray();
        try {
            RecoveryExecution genuinelyDifferent = runPackagedRecovery(
                    postCommitDirectory, differentReplacement, false, false);
            assertEquals(0, genuinelyDifferent.result().exitCode(),
                    "A genuinely different replacement could not start a new recovery");
            String differentKid = new InstallationSigningKeyStore(
                    postCommitDirectory).material().kid();
            assertFalse(differentKid.equals(postCommitKid),
                    "A genuinely different recovery did not rotate the current kid");
            assertEquals(2, findRecoveryAuditMarkers(postCommitDirectory).size(),
                    "A genuinely different recovery did not commit exactly one new audit");
            try (Argon2idLocalCredentialVerifier verifier =
                    new Argon2idLocalCredentialVerifier(1, 8)) {
                assertEquals(Boolean.TRUE,
                        verifier.verify(
                                        differentReplacement,
                                        readAdministrator(postCommitDirectory).credentialPhc())
                                .block(Duration.ofSeconds(30)),
                        "The genuinely different replacement credential was not committed");
            }
        } finally {
            Arrays.fill(differentReplacement, '\0');
        }

        assertRuntimeStartupFails(interruptedDirectory);
        byte[] interruptedState = installationDigest(interruptedDirectory);
        RecoveryExecution wrongSecret = runPackagedRecovery(
                interruptedDirectory, oldSecret, false, false);
        assertEquals(3, wrongSecret.result().exitCode(),
                "Incomplete recovery accepted a different replacement secret");
        assertArrayEquals(interruptedState, installationDigest(interruptedDirectory),
                "A mismatched resume secret changed incomplete recovery state");
        assertRuntimeStartupFails(interruptedDirectory);

        RecoveryExecution resumed = runPackagedRecovery(
                interruptedDirectory, replacementSecret, false, false);
        assertEquals(0, resumed.result().exitCode(),
                "The same stopped-service recovery command did not resume incomplete state");
        assertRuntimeStarts(interruptedDirectory,
                "The completed recovery installation did not start");

        assertRuntimeStartupFails(orphanPreparedDirectory);
        RecoveryExecution orphanRestart = runPackagedRecovery(
                orphanPreparedDirectory, replacementSecret, false, false);
        assertEquals(0, orphanRestart.result().exitCode(),
                "Packaged recovery did not securely restart a prepared-key orphan");
        assertFalse(Files.exists(orphanPreparedDirectory.resolve(
                        InstallationSigningKeyStore.RECOVERY_PREPARED_FILENAME)),
                "Secure restart retained the orphan prepared signing key");
        assertRuntimeStarts(orphanPreparedDirectory,
                "The securely restarted orphan installation did not start");
    }

    private void assertRuntimeStarts(Path directory, String message) throws Exception {
        ConfigurableApplicationContext resumedRuntime = null;
        URLClassLoader resumedLoader = null;
        try {
            RuntimeLaunch launch = startRuntime(directory);
            resumedRuntime = launch.context();
            resumedLoader = launch.loader();
            assertNotNull(resumedRuntime, message);
        } finally {
            if (resumedRuntime != null) {
                resumedRuntime.close();
            }
            if (resumedLoader != null) {
                resumedLoader.close();
            }
        }
    }

    void presentOldTokenToRecoveredRuntime(String mode, String path) throws Exception {
        assertEquals("LOCAL", mode, "The recovered runtime left LOCAL mode");
        assertEquals("/api", path, "The recovered API path changed");
        RuntimeLaunch launch = startRuntime(dataDirectory);
        runtime = launch.context();
        bootstrapLoader = launch.loader();
        runtimePort = launch.port();
        oldTokenResponse = liveExchange(
                HttpMethod.GET, path, null, Map.of(HttpHeaders.AUTHORIZATION, "Bearer " + oldToken));
    }

    void assertOldTokenRejectedGenerically(int status, String challengeHeader) {
        assertEquals(401, status, "The predecessor-token rejection status changed");
        assertEquals(HttpHeaders.WWW_AUTHENTICATE, challengeHeader,
                "The predecessor-token challenge header changed");
        assertEquals(status, oldTokenResponse.statusCode(),
                "The predecessor token remained live after recovery");
        assertTrue(oldTokenResponse.headers().firstValue(challengeHeader)
                        .orElse("").startsWith("Bearer"),
                "The predecessor-token 401 lacks a Bearer challenge");
        String lower = oldTokenResponse.body().toLowerCase(Locale.ROOT);
        assertFalse(lower.contains("recover") || lower.contains("replac")
                        || lower.contains(predecessorKid.toLowerCase(Locale.ROOT)),
                "The predecessor-token response disclosed recovery or key replacement");
    }

    void discoverCredentialExchange(String path) throws Exception {
        assertEquals("/api", path, "The local discovery path changed");
        discoveryResponse = liveExchange(HttpMethod.GET, path, null, Map.of());
        assertEquals(200, discoveryResponse.statusCode(),
                "Recovered LOCAL anonymous discovery did not succeed");
        assertTrue(discoveryResponse.headers().firstValue(HttpHeaders.CONTENT_TYPE)
                        .orElse("").startsWith("application/hal+json"),
                "Recovered LOCAL discovery is not HAL");
        JsonNode body = JSON.readTree(discoveryResponse.body());
        String href = body.path("_links")
                .path("urn:magrathea-git:rel:local-credential-exchange")
                .path("href")
                .asText();
        assertFalse(href.isBlank(), "Recovered LOCAL discovery omitted its exchange target");
        exchangeTarget = URI.create(href);
        assertEquals(runtimePort, exchangeTarget.getPort(),
                "The discovered exchange target does not use the live production listener");
    }

    void exchangeOldAndReplacementCredentials(String username) throws Exception {
        assertEquals(USERNAME, username, "The recovered exact username changed");
        oldCredentialResponse = credentialExchange(oldSecret);
        replacementCredentialResponse = credentialExchange(replacementSecret);
    }

    void assertOldCredentialRejected(int status) {
        assertEquals(401, status, "The predecessor-credential rejection status changed");
        assertEquals(status, oldCredentialResponse.statusCode(),
                "The predecessor credential remained live after recovery");
        assertEquals("Bearer", oldCredentialResponse.headers()
                        .firstValue(HttpHeaders.WWW_AUTHENTICATE).orElse(null),
                "The predecessor credential did not receive the generic Bearer challenge");
    }

    void assertReplacementCredentialReturnsCurrentToken(String keyIdMember) throws Exception {
        assertEquals("kid", keyIdMember, "The returned key identifier member changed");
        assertEquals(200, replacementCredentialResponse.statusCode(),
                "The replacement credential did not authenticate");
        String compact = JSON.readTree(replacementCredentialResponse.body())
                .path("access_token").asText();
        assertFalse(compact.isBlank(), "The replacement exchange returned no bearer token");
        SignedJWT token = SignedJWT.parse(compact);
        InstallationSigningKeyStore current = new InstallationSigningKeyStore(dataDirectory);
        assertEquals(JWSAlgorithm.ES256, token.getHeader().getAlgorithm(),
                "The replacement exchange token is not ES256");
        assertEquals(current.material().kid(), token.getHeader().getKeyID(),
                "The replacement exchange token does not use the new current kid");
        assertFalse(token.getHeader().getKeyID().equals(predecessorKid),
                "The replacement exchange token reused the predecessor kid");
        assertTrue(token.verify(new ECDSAVerifier(current.material().publicKey())),
                "The replacement exchange token does not verify with the current public key");
    }

    void assertNoRecoveryRouteMappings() {
        assertNotNull(runtime, "The recovered production runtime is not active");
        List<RouteProbe> candidates = recoveryRouteCandidates();
        List<RouterFunctionMapping> functional = List.copyOf(
                runtime.getBeansOfType(RouterFunctionMapping.class).values());
        List<RequestMappingHandlerMapping> annotated = List.copyOf(
                runtime.getBeansOfType(RequestMappingHandlerMapping.class).values());
        assertFalse(functional.isEmpty(), "No functional route mapping was assembled");
        assertFalse(annotated.isEmpty(), "No annotated mapping infrastructure was assembled");
        for (RouteProbe candidate : candidates) {
            assertFalse(maps(functional, candidate),
                    "A functional HTTP recovery mapping exists at " + candidate.path());
            assertFalse(maps(annotated, candidate),
                    "An annotated HTTP recovery mapping exists at " + candidate.path());
        }
    }

    void assertLiveRecoveryRouteProbesAreUnmappedAndNonMutating() throws Exception {
        SecuritySnapshot before = securitySnapshot(dataDirectory);
        HttpResponse<String> control = liveExchange(
                HttpMethod.POST, "/__req_auth_005_unmapped_control__", "{}", Map.of());
        for (RouteProbe candidate : recoveryRouteCandidates()) {
            HttpResponse<String> response = liveExchange(
                    candidate.method(), candidate.path(), candidate.body(), Map.of());
            assertEquals(control.statusCode(), response.statusCode(),
                    "A recovery candidate differs from the unmapped control");
            assertEquals(control.body(), response.body(),
                    "A recovery candidate body differs from the unmapped control");
            assertEquals(
                    control.headers().firstValue(HttpHeaders.WWW_AUTHENTICATE),
                    response.headers().firstValue(HttpHeaders.WWW_AUTHENTICATE),
                    "A recovery candidate challenge differs from the unmapped control");
        }
        assertEquals(before, securitySnapshot(dataDirectory),
                "HTTP recovery probes changed protected installation state");
    }

    @Override
    public void close() throws Exception {
        Exception failure = null;
        if (runtime != null) {
            try {
                runtime.close();
            } catch (Exception closeFailure) {
                failure = closeFailure;
            }
        }
        if (bootstrapLoader != null) {
            try {
                bootstrapLoader.close();
            } catch (Exception closeFailure) {
                failure = preserve(failure, closeFailure);
            }
        }
        Arrays.fill(oldSecret, '\0');
        Arrays.fill(replacementSecret, '\0');
        if (predecessorMaterialBytes != null) {
            Arrays.fill(predecessorMaterialBytes, (byte) 0);
        }
        if (predecessorPrivateKey != null) {
            Arrays.fill(predecessorPrivateKey, (byte) 0);
        }
        if (predecessorPublicKey != null) {
            Arrays.fill(predecessorPublicKey, (byte) 0);
        }
        for (Path directory : new Path[] {
                dataDirectory,
                blockedDirectory,
                interruptedDirectory,
                orphanPreparedDirectory,
                postCommitDirectory,
                ttyDirectory}) {
            try {
                deleteTree(directory);
            } catch (Exception closeFailure) {
                failure = preserve(failure, closeFailure);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private static void assertExternalLockProbeIsRefused(Path directory) throws Exception {
        Process probe = new ProcessBuilder(
                        javaExecutable().toString(),
                        "-cp",
                        System.getProperty("java.class.path"),
                        "works.magrathea.git.acceptance.LocalRuntimeInstallationLockProbe",
                        directory.toString())
                .start();
        assertTrue(probe.waitFor(10, TimeUnit.SECONDS),
                "The external installation-lock probe did not terminate");
        assertEquals(7, probe.exitValue(),
                "A separate JVM acquired the real LOCAL runtime installation lock");
    }

    private void assertArgumentAndEnvironmentSecretInputsAreRejected() throws Exception {
        byte[] unchanged = installationDigest(interruptedDirectory);
        String secretOracle = new String(replacementSecret);
        ByteArrayOutputStream argumentError = new ByteArrayOutputStream();
        ProductionBootstrapHarness.Launch argumentLaunch = new ProductionBootstrapHarness().launch(
                new String[] {
                        "local-admin",
                        "recover",
                        "--data-dir",
                        interruptedDirectory.toString(),
                        "--secret",
                        secretOracle
                },
                java.io.InputStream.nullInputStream(),
                () -> replacementSecret.clone(),
                new java.io.PrintStream(new ByteArrayOutputStream()),
                new java.io.PrintStream(argumentError),
                () -> { throw new AssertionError("Rejected argv entered web startup"); });
        assertTrue(argumentLaunch.localAdminCommand(),
                "A recovery argv rejection bypassed production command dispatch");
        assertEquals(2, argumentLaunch.exitCode(),
                "A replacement secret supplied through argv was not rejected");
        assertFalse(argumentError.toString(StandardCharsets.UTF_8).contains(secretOracle),
                "The argv rejection copied the secret into stderr");
        assertArrayEquals(unchanged, installationDigest(interruptedDirectory),
                "A rejected argv secret changed installation bytes");

        List<String> command = List.of(
                javaExecutable().toString(),
                "-jar",
                packagedJar.toString(),
                "local-admin",
                "recover",
                "--data-dir",
                interruptedDirectory.toString());
        ProcessBuilder environmentAttempt = new ProcessBuilder(command);
        environmentAttempt.environment().put("MAGRATHEA_LOCAL_ADMIN_SECRET", secretOracle);
        Process process = environmentAttempt.start();
        process.getOutputStream().close();
        assertTrue(process.waitFor(30, TimeUnit.SECONDS),
                "The environment-secret rejection did not terminate");
        String environmentError = new String(
                process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(4, process.exitValue(),
                "A replacement secret supplied only through environment was not rejected");
        assertFalse(environmentError.contains(secretOracle),
                "The environment rejection copied the secret into stderr");
        assertArrayEquals(unchanged, installationDigest(interruptedDirectory),
                "A rejected environment secret changed installation bytes");
    }

    private void assertEquivalentRecoveredInstallation(Path directory, int expectedAudits)
            throws Exception {
        AdministratorSnapshot recovered = readAdministrator(directory);
        assertEquals(initialAdministrator.principalId(), recovered.principalId(),
                "Equivalent recovery changed the immutable principal ID");
        assertEquals(initialAdministrator.username(), recovered.username(),
                "Equivalent recovery changed the exact username");
        assertExactPhc(recovered.credentialPhc(), 16, 32);
        try (Argon2idLocalCredentialVerifier verifier =
                new Argon2idLocalCredentialVerifier(1, 8)) {
            assertEquals(Boolean.TRUE,
                    verifier.verify(replacementSecret, recovered.credentialPhc())
                            .block(Duration.ofSeconds(30)),
                    "Equivalent recovery did not install the selected replacement secret");
        }
        String currentKid = new InstallationSigningKeyStore(directory).material().kid();
        assertFalse(currentKid.equals(predecessorKid),
                "Equivalent recovery retained the predecessor kid");
        assertEquals(expectedAudits, findRecoveryAuditMarkers(directory).size(),
                "Equivalent recovery audit cardinality changed");
        assertFalse(Files.exists(directory.resolve(
                        InstallationSigningKeyStore.RECOVERY_PREPARED_FILENAME)),
                "Equivalent recovery retained a prepared signing artifact");
    }

    private RecoveryExecution runPackagedRecovery(
            Path directory,
            char[] secret,
            boolean observeLock,
            boolean interruptAfterKeyActivation) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(javaExecutable().toString());
        command.add("-jar");
        command.add(packagedJar.toString());
        command.add("local-admin");
        command.add("recover");
        command.add("--data-dir");
        command.add(directory.toString());
        command.add("--secret-stdin");
        String secretOracle = new String(secret);
        assertFalse(String.join(" ", command).contains(secretOracle),
                "A packaged invocation copied the secret into argv");
        ProcessBuilder builder = new ProcessBuilder(command);
        assertFalse(builder.environment().containsValue(secretOracle),
                "A packaged invocation copied the secret into its environment");
        Process process = builder.start();
        try (var input = process.getOutputStream()) {
            input.write(bytes(secret));
            input.write('\n');
        }

        Set<String> observedNames = new HashSet<>();
        boolean heldLock = false;
        boolean interrupted = false;
        byte[] originalSigning = Files.readAllBytes(directory.resolve(
                InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME));
        long deadline = System.nanoTime() + Duration.ofSeconds(60).toNanos();
        while (process.isAlive() && System.nanoTime() < deadline) {
            try (Stream<Path> paths = Files.list(directory)) {
                paths.map(path -> path.getFileName().toString()).forEach(observedNames::add);
            }
            if (observeLock) {
                try (OwnerOnlyInstallationLock ignored = OwnerOnlyInstallationLock.acquire(directory)) {
                    // The command has not acquired the lock yet, or has already released it.
                } catch (LocalAdministratorInfrastructureException expectedWhileHeld) {
                    heldLock = true;
                }
            }
            if (interruptAfterKeyActivation) {
                byte[] current = Files.readAllBytes(directory.resolve(
                        InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME));
                if (!Arrays.equals(originalSigning, current)) {
                    process.destroyForcibly();
                    interrupted = true;
                    break;
                }
            }
            Thread.sleep(2);
        }
        if (process.isAlive() && !interrupted) {
            process.destroyForcibly();
            throw new AssertionError("The packaged recovery command exceeded 60 seconds");
        }
        assertTrue(process.waitFor(10, TimeUnit.SECONDS),
                "The packaged recovery process did not terminate");
        String stdout = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String stderr = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        return new RecoveryExecution(
                new ProcessResult(process.exitValue(), stdout, stderr),
                Set.copyOf(observedNames),
                heldLock,
                interrupted);
    }

    private RuntimeLaunch startRuntime(Path directory) throws Exception {
        int port = availablePort();
        URLClassLoader loader = new URLClassLoader(
                new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader());
        try {
            Class<?> applicationType = loader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            SpringApplication application = new SpringApplication(applicationType);
            application.setResourceLoader(new DefaultResourceLoader(loader));
            application.setRegisterShutdownHook(false);
            application.setDefaultProperties(localRuntimeProperties(directory, port));
            ConfigurableApplicationContext context = application.run();
            return new RuntimeLaunch(loader, context, port);
        } catch (Exception failure) {
            loader.close();
            throw failure;
        }
    }

    private void assertRuntimeStartupFails(Path directory) throws Exception {
        int selectedPort = availablePort();
        AtomicBoolean webServerInitialized = new AtomicBoolean();
        URLClassLoader loader = new URLClassLoader(
                new URL[] {bootstrapClassesUrl()}, getClass().getClassLoader());
        ConfigurableApplicationContext context = null;
        boolean startupFailed = false;
        try {
            Class<?> applicationType = loader.loadClass(
                    "works.magrathea.git.bootstrap.MagratheaGitApplication");
            SpringApplication application = new SpringApplication(applicationType);
            application.setResourceLoader(new DefaultResourceLoader(loader));
            application.setRegisterShutdownHook(false);
            application.setDefaultProperties(localRuntimeProperties(directory, selectedPort));
            ApplicationListener<WebServerInitializedEvent> listener =
                    ignored -> webServerInitialized.set(true);
            application.addListeners(listener);
            context = application.run();
        } catch (RuntimeException expectedFailClosed) {
            startupFailed = true;
        } finally {
            if (context != null) {
                context.close();
            }
            loader.close();
        }
        assertTrue(startupFailed,
                "An incomplete recovery installation did not fail startup");
        assertFalse(webServerInitialized.get(),
                "An incomplete recovery emitted WebServerInitializedEvent");
        try (Socket probe = new Socket()) {
            probe.connect(new InetSocketAddress("127.0.0.1", selectedPort), 500);
            throw new AssertionError(
                    "An incomplete recovery installation bound the selected listener port");
        } catch (IOException expectedUnboundPort) {
            // Direct selected-port evidence complements the absent lifecycle event.
        }
    }

    private Map<String, Object> localRuntimeProperties(Path directory, int port) {
        return Map.ofEntries(
                Map.entry("server.address", "127.0.0.1"),
                Map.entry("server.port", Integer.toString(port)),
                Map.entry("spring.main.banner-mode", "off"),
                Map.entry("logging.level.root", "OFF"),
                Map.entry("magrathea.local-authentication.enabled", "true"),
                Map.entry("magrathea.local-authentication.mode", "LOCAL"),
                Map.entry("magrathea.local-authentication.public-origin",
                        PUBLIC_ORIGIN + ":" + port),
                Map.entry("magrathea.local-authentication.data-directory", directory.toString()),
                Map.entry("magrathea.local-authentication.installation-id",
                        INSTALLATION_ID.toString()),
                Map.entry("magrathea.local-authentication.sqlite.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.sqlite.queue-cap", "16"),
                Map.entry("magrathea.local-authentication.credential-verification.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.credential-verification.queue-cap", "16"),
                Map.entry("magrathea.local-authentication.signing.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.signing.queue-cap", "8"));
    }

    private HttpResponse<String> credentialExchange(char[] secret) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", USERNAME);
        body.put("secret", new String(secret));
        return liveExchange(
                HttpMethod.POST,
                exchangeTarget,
                JSON.writeValueAsString(body),
                Map.of(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE));
    }

    private HttpResponse<String> liveExchange(
            HttpMethod method, String path, String body, Map<String, String> headers)
            throws Exception {
        return liveExchange(
                method,
                URI.create("http://127.0.0.1:" + runtimePort + path),
                body,
                headers);
    }

    private HttpResponse<String> liveExchange(
            HttpMethod method, URI uri, String body, Map<String, String> headers)
            throws Exception {
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8);
        HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .method(method.name(), publisher);
        headers.forEach(request::header);
        return client.send(request.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static List<RouteProbe> recoveryRouteCandidates() {
        return List.of(
                post("/local-admin/recover"),
                post("/api/local-admin/recover"),
                post("/local-admin/recovery"),
                post("/api/local-admin/recovery"),
                post("/local-admin/password-reset"),
                post("/api/local-admin/password-reset"),
                post("/password-reset"),
                post("/api/password-reset"),
                get("/local-admin/recover"),
                get("/password-reset"));
    }

    private static boolean maps(
            List<? extends HandlerMapping> mappings, RouteProbe probe) {
        return mappings.stream().anyMatch(mapping -> mapping
                .getHandler(exchangeFor(probe))
                .blockOptional(Duration.ofSeconds(5))
                .isPresent());
    }

    private static MockServerWebExchange exchangeFor(RouteProbe probe) {
        URI uri = URI.create("http://127.0.0.1" + probe.path());
        MockServerHttpRequest.BaseBuilder<?> request =
                MockServerHttpRequest.method(probe.method(), uri);
        if (probe.body() != null) {
            request.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        }
        return MockServerWebExchange.from(request.build());
    }

    private static RouteProbe post(String path) {
        return new RouteProbe(HttpMethod.POST, path, "{}");
    }

    private static RouteProbe get(String path) {
        return new RouteProbe(HttpMethod.GET, path, null);
    }

    private static String hash(char[] secret) {
        try (Argon2idLocalCredentialHasher hasher =
                new Argon2idLocalCredentialHasher(1, 8)) {
            String phc = hasher.hash(secret).block(Duration.ofSeconds(30));
            assertNotNull(phc, "The real Argon2id adapter returned no PHC credential");
            return phc;
        }
    }

    private static AdministratorSnapshot readAdministrator(Path directory) throws SQLException {
        try (Connection connection = openDatabase(directory);
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT p.principal_id, l.username, l.credential_phc
                        FROM local_principal p
                        JOIN local_login l ON l.principal_id = p.principal_id
                        """)) {
            assertTrue(result.next(), "The installation has no local administrator");
            AdministratorSnapshot snapshot = new AdministratorSnapshot(
                    result.getString("principal_id"),
                    result.getString("username"),
                    result.getString("credential_phc"));
            assertFalse(result.next(), "The installation has more than one administrator");
            return snapshot;
        }
    }

    private static List<AuditMarker> findRecoveryAuditMarkers(Path directory)
            throws SQLException {
        List<AuditMarker> markers = new ArrayList<>();
        try (Connection connection = openDatabase(directory);
                Statement tables = connection.createStatement();
                ResultSet tableRows = tables.executeQuery(
                        "SELECT name FROM sqlite_master WHERE type='table' ORDER BY name")) {
            List<String> names = new ArrayList<>();
            while (tableRows.next()) {
                names.add(tableRows.getString(1));
            }
            for (String table : names) {
                if (!SAFE_SQL_IDENTIFIER.matcher(table).matches()) {
                    continue;
                }
                Set<String> columns = new HashSet<>();
                try (Statement schema = connection.createStatement();
                        ResultSet columnRows = schema.executeQuery("PRAGMA table_info(" + table + ")")) {
                    while (columnRows.next()) {
                        columns.add(columnRows.getString("name"));
                    }
                }
                if (!columns.equals(EXACT_AUDIT_FIELDS)) {
                    continue;
                }
                try (Statement audit = connection.createStatement();
                        ResultSet rows = audit.executeQuery("SELECT event_id, event_type,"
                                + " principal_id, occurred_at FROM " + table)) {
                    while (rows.next()) {
                        if ("LOCAL_ADMINISTRATOR_RECOVERED".equals(
                                rows.getString("event_type"))) {
                            markers.add(new AuditMarker(
                                    rows.getString("event_id"),
                                    rows.getString("event_type"),
                                    rows.getString("principal_id"),
                                    rows.getString("occurred_at")));
                        }
                    }
                }
            }
        }
        return List.copyOf(markers);
    }

    private static SecuritySnapshot securitySnapshot(Path directory) throws Exception {
        AdministratorSnapshot administrator = readAdministrator(directory);
        byte[] signing = Files.readAllBytes(directory.resolve(
                InstallationSigningKeyStore.SIGNING_MATERIAL_FILENAME));
        List<AuditMarker> audit = findRecoveryAuditMarkers(directory);
        return new SecuritySnapshot(administrator, Base64.getEncoder().encodeToString(signing), audit);
    }

    private static Connection openDatabase(Path directory) throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:"
                + directory.resolve(SqliteLocalAdministratorRepository.DATABASE_FILENAME));
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static void assertCount(
            Statement statement, String sql, int expected, String message) throws SQLException {
        try (ResultSet result = statement.executeQuery(sql)) {
            assertTrue(result.next(), message + ": count query returned no row");
            assertEquals(expected, result.getInt(1), message);
        }
    }

    private static void assertExactPhc(String phc, int saltBytes, int outputBytes) {
        Matcher matcher = EXACT_PHC.matcher(phc);
        assertTrue(matcher.matches(), "The credential does not use the exact Argon2id v19 profile");
        assertEquals(saltBytes, Base64.getDecoder().decode(matcher.group(1)).length,
                "The PHC salt length changed");
        assertEquals(outputBytes, Base64.getDecoder().decode(matcher.group(2)).length,
                "The PHC output length changed");
    }

    private static void assertCompetingLockIsRefused(Path directory) {
        try {
            OwnerOnlyInstallationLock.acquire(directory).close();
            throw new AssertionError("A competing installation lock was acquired");
        } catch (LocalAdministratorInfrastructureException expectedRefusal) {
            // Real production lock evidence: one stopped-service operation owns the boundary.
        }
    }

    private static Path copyInstallation(Path source, String prefix) throws IOException {
        Path copy = Files.createTempDirectory(prefix);
        Files.setPosixFilePermissions(copy, OWNER_DIRECTORY_PERMISSIONS);
        try (Stream<Path> files = Files.list(source)) {
            for (Path file : files.toList()) {
                if (!Files.isRegularFile(file) || Files.isSymbolicLink(file)) {
                    continue;
                }
                Path target = copy.resolve(file.getFileName().toString());
                Files.copy(file, target);
                Files.setPosixFilePermissions(target, Files.getPosixFilePermissions(file));
            }
        }
        return copy;
    }

    private static byte[] installationDigest(Path directory) throws Exception {
        if (directory == null || !Files.exists(directory)) {
            return new byte[0];
        }
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        for (Path file : regularFiles(directory)) {
            digest.update(file.getFileName().toString().getBytes(StandardCharsets.UTF_8));
            digest.update(Files.readAllBytes(file));
        }
        return digest.digest();
    }

    private static List<Path> regularFiles(Path directory) throws IOException {
        if (directory == null || !Files.exists(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(directory)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> !Files.isSymbolicLink(path))
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
        }
    }

    private static Path locatePackagedProductionJar() throws IOException {
        Path target = reactorRoot().resolve("bootstrap-application/target");
        try (Stream<Path> files = Files.list(target)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith("bootstrap-application-"))
                    .filter(path -> path.getFileName().toString().endsWith(".jar"))
                    .filter(path -> !path.getFileName().toString().startsWith("original-"))
                    .sorted()
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(
                            "The packaged bootstrap production jar is absent; run the focused"
                                    + " acceptance test through Maven verify"));
        }
    }

    private static void assertPackagedBootJar(Path jar) throws IOException {
        try (java.util.jar.JarFile archive = new java.util.jar.JarFile(jar.toFile())) {
            assertNotNull(archive.getEntry("BOOT-INF/classes/works/magrathea/git/bootstrap/"
                            + "MagratheaGitApplication.class"),
                    "The selected production artifact is not a packaged Spring Boot jar");
            assertEquals("works.magrathea.git.bootstrap.MagratheaGitApplication",
                    archive.getManifest().getMainAttributes().getValue("Start-Class"),
                    "The packaged production Start-Class changed");
        }
    }

    private static URL bootstrapClassesUrl() throws java.net.MalformedURLException {
        return reactorRoot().resolve("bootstrap-application/target/classes").toUri().toURL();
    }

    private static Path reactorRoot() {
        Path root = Path.of("").toAbsolutePath().normalize();
        if (!Files.isDirectory(root.resolve("bootstrap-application"))) {
            root = Objects.requireNonNull(root.getParent(), "The reactor root is unavailable");
        }
        return root;
    }

    private static Path javaExecutable() {
        return Path.of(System.getProperty("java.home"), "bin", "java");
    }

    private static int availablePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static int decodedBase64UrlLength(String value) {
        return Base64.getUrlDecoder().decode(value).length;
    }

    private static byte[] bytes(char[] characters) {
        java.nio.ByteBuffer encoded =
                StandardCharsets.UTF_8.encode(java.nio.CharBuffer.wrap(characters));
        byte[] result = new byte[encoded.remaining()];
        encoded.get(result);
        return result;
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        if (needle.length == 0 || haystack.length < needle.length) {
            return false;
        }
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

    private static String sanitize(String value) {
        String normalized = normalizeLines(value);
        return normalized.length() <= 240 ? normalized : normalized.substring(0, 240);
    }

    private static String normalizeLines(String value) {
        return value.replace("\r\n", "\n");
    }

    private static Exception preserve(Exception original, Exception additional) {
        if (original == null) {
            return additional;
        }
        original.addSuppressed(additional);
        return original;
    }

    private static void deleteTree(Path directory) throws IOException {
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        assertTrue(!condition, message);
    }

    private static void assertNotNull(Object value, String message) {
        assertTrue(value != null, message);
    }

    private static void assertArrayEquals(byte[] expected, byte[] actual, String message) {
        assertTrue(Arrays.equals(expected, actual), message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(message + "; expected=" + expected + ", actual=" + actual);
        }
    }

    private record AdministratorSnapshot(
            String principalId, String username, String credentialPhc) {
    }

    private record ProcessResult(int exitCode, String standardOutput, String standardError) {
    }

    private record RecoveryExecution(
            ProcessResult result,
            Set<String> observedFileNames,
            boolean observedHeldLock,
            boolean interruptedAfterKeyActivation) {
    }

    private record AuditMarker(
            String eventId, String eventType, String principalId, String occurredAt) {
        List<String> values() {
            return List.of(eventId, eventType, principalId, occurredAt);
        }
    }

    private record RuntimeLaunch(
            URLClassLoader loader,
            ConfigurableApplicationContext context,
            int port) {
    }

    private record RouteProbe(HttpMethod method, String path, String body) {
    }

    private record SecuritySnapshot(
            AdministratorSnapshot administrator,
            String signingMaterial,
            List<AuditMarker> auditMarkers) {
    }

    private static final class ExpectedRecoveryInterruption extends RuntimeException {
    }

    private static final class ExpectedPostCommitInterruption extends RuntimeException {
    }
}

/** Separate-JVM probe for real operating-system installation-lock ownership. */
final class LocalRuntimeInstallationLockProbe {

    private LocalRuntimeInstallationLockProbe() {
    }

    public static void main(String[] arguments) {
        try (OwnerOnlyInstallationLock ignored =
                OwnerOnlyInstallationLock.acquire(Path.of(arguments[0]))) {
            System.exit(0);
        } catch (LocalAdministratorInfrastructureException expectedRefusal) {
            System.exit(7);
        }
    }
}
