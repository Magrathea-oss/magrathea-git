package works.magrathea.git.reqrepo009.acceptance;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardOpenOption.CREATE_NEW;
import static java.nio.file.StandardOpenOption.WRITE;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/** Bounded immutable acceptance protocol shared by the REQ-REPO-009 parent and child JVMs. */
final class ReqRepo009Contract {

    static final int PROTOCOL_VERSION = 1;
    static final int MAX_RECEIPT_BYTES = 4_096;
    static final UUID INSTALLATION_ID =
            UUID.fromString("8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1");
    static final UUID PRINCIPAL_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000008");
    static final UUID PARENT_GROUP_ID =
            UUID.fromString("a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d");
    static final UUID REPOSITORY_ID =
            UUID.fromString("c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9");
    static final UUID IDEMPOTENCY_KEY =
            UUID.fromString("2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4");
    static final String REPOSITORY_NAME = "road-runner";
    static final String CANONICAL_ROUTE = "engineering/platform/road-runner";
    static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";
    static final String REQUEST_FINGERPRINT =
            "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63";
    static final String HOSTED_DIRECTORY =
            "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git";
    static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";

    private static final Set<PosixFilePermission> IMMUTABLE_RECEIPT_PERMISSIONS =
            Set.of(PosixFilePermission.OWNER_READ);
    private static final Set<String> RECEIPT_KEYS = Set.of(
            "protocol.version",
            "phase",
            "process.pid",
            "process.start-instant",
            "correlation",
            "outcome",
            "context.closed",
            "lock.held",
            "configuration.sha256",
            "classpath.sha256",
            "classpath.entries",
            "java.feature",
            "fixture.initializers",
            "explicit.completion-invocations",
            "lifecycle.events",
            "discovery.subscriptions",
            "discovery.candidates",
            "intent.loads",
            "authorization.calls",
            "git.verifications",
            "completion.delegations",
            "fault.signals",
            "ready.results",
            "aggregate.count",
            "reservation.count",
            "grant.count",
            "wal.count",
            "hosted.count",
            "repository.state",
            "wal.status",
            "wal.revision");

    private ReqRepo009Contract() {
    }

    static String configurationFingerprint(Path dataDirectory) {
        String canonical = String.join(
                "\u0000",
                dataDirectory.toAbsolutePath().normalize().toString(),
                INSTALLATION_ID.toString(),
                "LOCAL",
                "sqlite=1/8",
                "credential=1/8",
                "signing=1/4",
                "token=1/8");
        return sha256(canonical.getBytes(StandardCharsets.UTF_8));
    }

    static String sha256(byte[] value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(value));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    static void writeReceipt(Path destination, ChildReceipt receipt) throws IOException {
        require(destination.isAbsolute(), "The child receipt path must be absolute");
        require(Files.isDirectory(destination.getParent(), NOFOLLOW_LINKS),
                "The child receipt directory is unavailable");
        require(Files.notExists(destination, NOFOLLOW_LINKS),
                "The child receipt already exists");
        Properties properties = receipt.toProperties();
        Path temporary = destination.resolveSibling(
                destination.getFileName() + ".tmp-" + ProcessHandle.current().pid());
        try {
            try (OutputStream output = Files.newOutputStream(temporary, CREATE_NEW, WRITE)) {
                properties.store(output, "REQ-REPO-009 immutable child receipt v1");
            }
            Files.setPosixFilePermissions(temporary, IMMUTABLE_RECEIPT_PERMISSIONS);
            require(Files.size(temporary) <= MAX_RECEIPT_BYTES,
                    "The child receipt exceeded its byte bound");
            try {
                Files.move(temporary, destination, ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unavailable) {
                Files.move(temporary, destination);
            }
            Files.setPosixFilePermissions(destination, IMMUTABLE_RECEIPT_PERMISSIONS);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static ChildReceipt readReceipt(Path source) throws IOException {
        require(Files.isRegularFile(source, NOFOLLOW_LINKS) && !Files.isSymbolicLink(source),
                "The child receipt is absent or unsafe");
        require(Files.size(source) > 0 && Files.size(source) <= MAX_RECEIPT_BYTES,
                "The child receipt size is invalid");
        require(Files.getPosixFilePermissions(source, NOFOLLOW_LINKS)
                        .equals(IMMUTABLE_RECEIPT_PERMISSIONS),
                "The child receipt is not immutable owner-only evidence");
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(source)) {
            properties.load(input);
        }
        require(new LinkedHashSet<>(properties.stringPropertyNames()).equals(RECEIPT_KEYS),
                "The child receipt schema changed");
        return ChildReceipt.fromProperties(properties);
    }

    static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    enum Phase {
        A,
        B
    }

    record ChildReceipt(
            int protocolVersion,
            Phase phase,
            long pid,
            Instant startInstant,
            UUID correlation,
            String outcome,
            boolean contextClosed,
            boolean lockHeld,
            String configurationSha256,
            String classpathSha256,
            int classpathEntries,
            int javaFeature,
            int fixtureInitializers,
            int explicitCompletionInvocations,
            int lifecycleEvents,
            int discoverySubscriptions,
            int discoveryCandidates,
            int intentLoads,
            int authorizationCalls,
            int gitVerifications,
            int completionDelegations,
            int faultSignals,
            int readyResults,
            int aggregateCount,
            int reservationCount,
            int grantCount,
            int walCount,
            int hostedCount,
            String repositoryState,
            String walStatus,
            long walRevision) {

        ChildReceipt {
            require(protocolVersion == PROTOCOL_VERSION, "Unsupported child receipt version");
            require(phase != null, "The child receipt phase is absent");
            require(pid > 0L, "The child receipt PID is invalid");
            require(startInstant != null && !Instant.EPOCH.equals(startInstant),
                    "The child receipt start instant is unavailable");
            require(correlation != null, "The child receipt correlation is absent");
            require(Set.of("RECOVERY_REQUIRED", "READY").contains(outcome),
                    "The child receipt outcome is invalid");
            require(configurationSha256.matches("[0-9a-f]{64}"),
                    "The configuration fingerprint is invalid");
            require(classpathSha256.matches("[0-9a-f]{64}"),
                    "The classpath fingerprint is invalid");
            require(classpathEntries > 0 && classpathEntries <= 256,
                    "The child classpath entry count is invalid");
            require(javaFeature >= 21, "The child Java runtime is below Java 21");
            for (int count : new int[] {
                fixtureInitializers,
                explicitCompletionInvocations,
                lifecycleEvents,
                discoverySubscriptions,
                discoveryCandidates,
                intentLoads,
                authorizationCalls,
                gitVerifications,
                completionDelegations,
                faultSignals,
                readyResults,
                aggregateCount,
                reservationCount,
                grantCount,
                walCount,
                hostedCount
            }) {
                require(count >= 0 && count <= 8, "A child receipt count is outside its bound");
            }
            require(Set.of("RECOVERY_REQUIRED", "READY").contains(repositoryState),
                    "The repository state receipt is invalid");
            require(Set.of("INTENT", "COMPLETED").contains(walStatus),
                    "The WAL state receipt is invalid");
            require(walRevision == 1L || walRevision == 2L,
                    "The WAL revision receipt is invalid");
        }

        private Properties toProperties() {
            Properties properties = new Properties();
            properties.setProperty("protocol.version", Integer.toString(protocolVersion));
            properties.setProperty("phase", phase.name());
            properties.setProperty("process.pid", Long.toString(pid));
            properties.setProperty("process.start-instant", startInstant.toString());
            properties.setProperty("correlation", correlation.toString());
            properties.setProperty("outcome", outcome);
            properties.setProperty("context.closed", Boolean.toString(contextClosed));
            properties.setProperty("lock.held", Boolean.toString(lockHeld));
            properties.setProperty("configuration.sha256", configurationSha256);
            properties.setProperty("classpath.sha256", classpathSha256);
            properties.setProperty("classpath.entries", Integer.toString(classpathEntries));
            properties.setProperty("java.feature", Integer.toString(javaFeature));
            properties.setProperty("fixture.initializers", Integer.toString(fixtureInitializers));
            properties.setProperty(
                    "explicit.completion-invocations",
                    Integer.toString(explicitCompletionInvocations));
            properties.setProperty("lifecycle.events", Integer.toString(lifecycleEvents));
            properties.setProperty(
                    "discovery.subscriptions", Integer.toString(discoverySubscriptions));
            properties.setProperty(
                    "discovery.candidates", Integer.toString(discoveryCandidates));
            properties.setProperty("intent.loads", Integer.toString(intentLoads));
            properties.setProperty("authorization.calls", Integer.toString(authorizationCalls));
            properties.setProperty("git.verifications", Integer.toString(gitVerifications));
            properties.setProperty(
                    "completion.delegations", Integer.toString(completionDelegations));
            properties.setProperty("fault.signals", Integer.toString(faultSignals));
            properties.setProperty("ready.results", Integer.toString(readyResults));
            properties.setProperty("aggregate.count", Integer.toString(aggregateCount));
            properties.setProperty("reservation.count", Integer.toString(reservationCount));
            properties.setProperty("grant.count", Integer.toString(grantCount));
            properties.setProperty("wal.count", Integer.toString(walCount));
            properties.setProperty("hosted.count", Integer.toString(hostedCount));
            properties.setProperty("repository.state", repositoryState);
            properties.setProperty("wal.status", walStatus);
            properties.setProperty("wal.revision", Long.toString(walRevision));
            return properties;
        }

        private static ChildReceipt fromProperties(Properties properties) {
            return new ChildReceipt(
                    integer(properties, "protocol.version"),
                    Phase.valueOf(required(properties, "phase")),
                    number(properties, "process.pid"),
                    Instant.parse(required(properties, "process.start-instant")),
                    UUID.fromString(required(properties, "correlation")),
                    required(properties, "outcome"),
                    bool(properties, "context.closed"),
                    bool(properties, "lock.held"),
                    required(properties, "configuration.sha256"),
                    required(properties, "classpath.sha256"),
                    integer(properties, "classpath.entries"),
                    integer(properties, "java.feature"),
                    integer(properties, "fixture.initializers"),
                    integer(properties, "explicit.completion-invocations"),
                    integer(properties, "lifecycle.events"),
                    integer(properties, "discovery.subscriptions"),
                    integer(properties, "discovery.candidates"),
                    integer(properties, "intent.loads"),
                    integer(properties, "authorization.calls"),
                    integer(properties, "git.verifications"),
                    integer(properties, "completion.delegations"),
                    integer(properties, "fault.signals"),
                    integer(properties, "ready.results"),
                    integer(properties, "aggregate.count"),
                    integer(properties, "reservation.count"),
                    integer(properties, "grant.count"),
                    integer(properties, "wal.count"),
                    integer(properties, "hosted.count"),
                    required(properties, "repository.state"),
                    required(properties, "wal.status"),
                    number(properties, "wal.revision"));
        }

        private static String required(Properties properties, String key) {
            String value = properties.getProperty(key);
            require(value != null && !value.isBlank(), "A child receipt field is absent");
            return value;
        }

        private static int integer(Properties properties, String key) {
            return Integer.parseInt(required(properties, key));
        }

        private static long number(Properties properties, String key) {
            return Long.parseLong(required(properties, key));
        }

        private static boolean bool(Properties properties, String key) {
            String value = required(properties, key);
            require("true".equals(value) || "false".equals(value),
                    "A child receipt boolean is invalid");
            return Boolean.parseBoolean(value);
        }
    }
}
