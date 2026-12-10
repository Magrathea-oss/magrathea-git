package works.magrathea.git.repository.provisioning.acceptance;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.sshd.common.config.keys.PublicKeyEntry;
import org.apache.sshd.common.util.security.SecurityUtils;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;

/** Production-command acceptance harness for the stopped-service {@code REQ-REPO-004} journey. */
final class VanillaRepositoryProvisioningAcceptanceHarness implements AutoCloseable {

    private static final Pattern SUCCESS_OUTPUT = Pattern.compile(
            "Repository provisioned: ([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-"
                    + "[0-9a-f]{4}-[0-9a-f]{12})\\R?");
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final String CATALOG_DATABASE = "namespace-catalog.sqlite";
    private static final String KEY_DATABASE = "ssh-public-keys.sqlite";
    private static final String HOSTED_DIRECTORY = "hosted-repositories";

    private final Map<String, KeyFixture> keys = new LinkedHashMap<>();
    private final List<ReplayObservation> replayObservations = new ArrayList<>();

    private Path scenarioRoot;
    private Path dataDirectory;
    private boolean serviceStopped;
    private InvocationOutcome initialOutcome;
    private UUID repositoryId;
    private String canonicalPath;
    private String writerPrincipal;
    private String initialKeyFile;
    private CompleteState stateBeforeReplays;

    void start() throws IOException {
        Path target = Path.of("target");
        Files.createDirectories(target);
        scenarioRoot = Files.createTempDirectory(target, "req-repo-004-");
        Files.setPosixFilePermissions(scenarioRoot, OWNER_DIRECTORY_PERMISSIONS);
    }

    void serviceIsStopped() {
        serviceStopped = true;
    }

    void createFreshOwnerOnlyDataDirectory() throws IOException {
        require(serviceStopped, "the application service to remain stopped");
        dataDirectory = scenarioRoot.resolve("installation-data");
        Files.createDirectory(dataDirectory);
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        requireOwnerOnlyDirectory(dataDirectory);
    }

    void writeOpenSshPublicKey(String filename, String principal) throws Exception {
        require(dataDirectory != null, "the fresh installation data directory");
        require(!keys.containsKey(filename), "each public-key fixture name to be unique");
        var generator = SecurityUtils.getKeyPairGenerator(SecurityUtils.ED25519);
        PublicKey publicKey = generator.generateKeyPair().getPublic();
        String openSsh = PublicKeyEntry.toString(publicKey) + " " + principal + System.lineSeparator();
        Path path = scenarioRoot.resolve(filename);
        Files.writeString(path, openSsh, StandardCharsets.US_ASCII);
        Files.setPosixFilePermissions(path, OWNER_FILE_PERMISSIONS);
        keys.put(filename, new KeyFixture(path, principal, publicKey, openSsh));
    }

    void runInitialProvisioning(Map<String, String> invocation) {
        requireEqual("the fresh installation data directory", invocation.get("data directory"),
                "scenario data-directory token");
        canonicalPath = required(invocation, "repository path");
        writerPrincipal = required(invocation, "writer principal");
        initialKeyFile = required(invocation, "public-key file");
        initialOutcome = invoke(canonicalPath, writerPrincipal, initialKeyFile);
    }

    void requireInitialSuccessAndStableUuid() {
        require(initialOutcome != null, "an initial command outcome");
        require(initialOutcome.acceptedBeforeSpring(),
                "the ssh-git command to be accepted before Spring startup");
        requireEqual(0, initialOutcome.springStarts(), "Spring startup count");
        requireEqual(0, initialOutcome.exitCode(), "successful provisioning exit code");
        requireEqual("", initialOutcome.standardError(), "successful provisioning stderr");
        repositoryId = parseReportedRepositoryId(initialOutcome.standardOutput());
        require(initialOutcome.arguments().stream()
                        .noneMatch(argument -> keys.values().stream()
                                .anyMatch(key -> key.openSsh().contains(argument)
                                        && argument.startsWith("ssh-"))),
                "public-key material to be absent from argv");
    }

    void requireCatalogMapping(String expectedPath) {
        requireEqual(expectedPath, canonicalPath, "requested canonical path");
        List<List<Object>> rows = rows(catalogDatabase(), """
                SELECT repository_id, canonical_path
                FROM catalog_repository
                ORDER BY canonical_path
                """);
        requireEqual(List.of(List.of(repositoryId.toString(), expectedPath)), rows,
                "the exact catalog path-to-UUID mapping");
        List<List<Object>> intent = rows(catalogDatabase(), """
                SELECT repository_id, canonical_path, principal_id, key_fingerprint
                FROM vanilla_repository_provisioning
                ORDER BY canonical_path
                """);
        requireEqual(1, intent.size(), "vanilla provisioning exact-result record count");
        requireEqual(repositoryId.toString(), intent.getFirst().get(0),
                "provisioning record repository UUID");
        requireEqual(expectedPath, intent.getFirst().get(1),
                "provisioning record canonical path");
        requireEqual(writerPrincipal, intent.getFirst().get(2),
                "provisioning record writer principal");
        requireEqual(key(initialKeyFile).fingerprint(), intent.getFirst().get(3),
                "provisioning record key fingerprint");
    }

    void requireExactDirectGrants(List<Map<String, String>> expectedRows) {
        List<List<Object>> expected = expectedRows.stream()
                .map(row -> List.<Object>of(
                        required(row, "principal"),
                        resolveRepositoryId(required(row, "repository")),
                        required(row, "permission")))
                .sorted(Comparator.comparing(row -> row.get(2).toString()))
                .toList();
        List<List<Object>> actual = rows(catalogDatabase(), """
                SELECT principal_id, repository_id, permission
                FROM current_repository_permission_grant
                ORDER BY permission
                """);
        requireEqual(expected, actual, "exact direct repository grants");

        try (var catalog = new SqliteNamespaceCatalogAdapter(
                "jdbc:sqlite:" + catalogDatabase(), 1, 4)) {
            var directRead = catalog.findCurrentRepositoryPermission(
                            writerPrincipal,
                            repositoryId,
                            RepositoryPermission.REPOSITORY_READ)
                    .block();
            var directPush = catalog.findCurrentRepositoryPermission(
                            writerPrincipal,
                            repositoryId,
                            RepositoryPermission.REPOSITORY_PUSH)
                    .block();
            require(directRead != null, "the direct repository-read permission query");
            require(directPush != null, "the generic direct repository-push permission query");
            require(catalog.findCurrentPushAuthority(writerPrincipal, repositoryId).block() == null,
                    "the governed push query to remain governance-checked");
        }
    }

    void requireExactActiveKey(String filename, String expectedPrincipal) {
        KeyFixture fixture = key(filename);
        List<List<Object>> actual = rows(keyDatabase(), """
                SELECT fingerprint, algorithm, hex(key_bytes), principal, active
                FROM ssh_public_key
                ORDER BY fingerprint
                """);
        requireEqual(List.of(List.of(
                        fixture.fingerprint(),
                        "ssh-ed25519",
                        hex(fixture.publicKey().getEncoded()).toUpperCase(),
                        expectedPrincipal,
                        1L)),
                actual,
                "the exact active accepted public key");
    }

    void requireEmptyBareRepository(String symbolicRef) {
        Path gitDirectory = repositoryDirectory();
        String expectedName = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8))
                + ".git";
        requireEqual(expectedName, gitDirectory.getFileName().toString(),
                "stable UUID filesystem mapping");
        require(Files.isDirectory(gitDirectory, NOFOLLOW_LINKS),
                "one real hosted repository directory");
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(gitDirectory.toFile())
                .setBare()
                .build()) {
            require(repository.isBare(), "a bare repository");
            requireEqual(1L, repository.getConfig().getLong(
                            "core", null, "repositoryFormatVersion", 0),
                    "repository format version");
            requireEqual("reftable", repository.getConfig().getString(
                            "extensions", null, "refStorage"),
                    "repository ref storage");
            require(repository.getRefDatabase().performsAtomicTransactions(),
                    "reftable atomic ref capability");
            var head = repository.exactRef(Constants.HEAD);
            require(head != null && head.isSymbolic(), "a symbolic HEAD");
            requireEqual(symbolicRef, head.getTarget().getName(), "symbolic HEAD target");
            require(repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).isEmpty(),
                    "an empty repository ref inventory");
            require(noRegularFiles(gitDirectory.resolve("objects")),
                    "an empty repository object inventory");
        } catch (IOException failure) {
            throw new AssertionError("Cannot inspect the provisioned bare repository", failure);
        }
    }

    void requireInstallationDataOwnerOnly() throws IOException {
        requireOwnerOnlyDirectory(dataDirectory);
        try (var paths = Files.walk(dataDirectory)) {
            for (Path path : paths.toList()) {
                require(!Files.isSymbolicLink(path), "installation data without symbolic links");
                if (Files.isDirectory(path, NOFOLLOW_LINKS)) {
                    require(noGroupOrOtherPermissions(path),
                            "owner-only installation directory " + dataDirectory.relativize(path));
                } else if (Files.isRegularFile(path, NOFOLLOW_LINKS)) {
                    require(noGroupOrOtherPermissions(path),
                            "owner-only installation file " + dataDirectory.relativize(path));
                }
            }
        }
    }

    void requireNoGovernanceState() throws IOException {
        requireEqual(List.of(), rows(catalogDatabase(), """
                SELECT repository_id, lifetime_governance_family, write_state
                FROM repository_governance_metadata
                ORDER BY repository_id
                """), "repository governance metadata");
        try (var paths = Files.walk(dataDirectory)) {
            List<String> forbidden = paths
                    .map(path -> dataDirectory.relativize(path).toString().toLowerCase())
                    .filter(path -> path.contains("profile")
                            || path.contains("binding")
                            || path.contains("governance"))
                    .toList();
            requireEqual(List.of(), forbidden,
                    "governance profile, binding, and metadata storage artifacts");
        }
    }

    void runReplayMatrix(List<Map<String, String>> replayRows) {
        requireEqual(3, replayRows.size(), "the authoritative replay matrix cardinality");
        stateBeforeReplays = completeState();
        for (Map<String, String> replay : replayRows) {
            CompleteState before = completeState();
            InvocationOutcome outcome = invoke(
                    canonicalPath,
                    required(replay, "writer principal"),
                    required(replay, "public-key file"));
            CompleteState after = completeState();
            requireEqual(required(replay, "expected outcome"), switch (required(replay, "invocation")) {
                case "exact replay" -> "same repository UUID and no changes";
                case "conflicting writer", "conflicting key" -> "fail closed without any change";
                default -> throw new AssertionError("Unexpected replay invocation");
            }, "authoritative replay expectation");
            replayObservations.add(new ReplayObservation(
                    required(replay, "invocation"), outcome, before, after));
        }
    }

    void requireExactReplayReturnedOriginalUuid() {
        ReplayObservation exact = replay("exact replay");
        require(exact.outcome().acceptedBeforeSpring(), "exact replay command selection");
        requireEqual(0, exact.outcome().springStarts(), "exact replay Spring startup count");
        requireEqual(0, exact.outcome().exitCode(), "exact replay exit code");
        requireEqual(repositoryId, parseReportedRepositoryId(exact.outcome().standardOutput()),
                "exact replay repository UUID");
        requireEqual("", exact.outcome().standardError(), "exact replay stderr");
    }

    void requireConflictingInvocationsRejected() {
        for (String invocation : List.of("conflicting writer", "conflicting key")) {
            InvocationOutcome outcome = replay(invocation).outcome();
            require(outcome.acceptedBeforeSpring(), invocation + " command selection");
            requireEqual(0, outcome.springStarts(), invocation + " Spring startup count");
            requireEqual(3, outcome.exitCode(), invocation + " refusal exit code");
            requireEqual("", outcome.standardOutput(), invocation + " stdout");
            requireEqual("SSH Git provisioning was refused." + System.lineSeparator(),
                    outcome.standardError(), invocation + " sanitized stderr");
        }

        CompleteState beforeRebindProbe = completeState();
        KeyFixture original = key(initialKeyFile);
        SshPublicKey accepted = new SshPublicKey(
                "ssh-ed25519", original.publicKey().getEncoded());
        RuntimeException rebindFailure = null;
        try (var acceptedKeys = new SqliteSshPublicKeyRepository(
                "jdbc:sqlite:" + keyDatabase(), 1, 4)) {
            try {
                acceptedKeys.save(
                                accepted,
                                accepted.fingerprint(),
                                "different-principal",
                                true)
                        .block();
            } catch (RuntimeException expected) {
                rebindFailure = expected;
            }
        }
        require(rebindFailure != null,
                "the SQLite accepted-key boundary to reject fingerprint rebinding");
        requireEqual(beforeRebindProbe, completeState(),
                "fingerprint-rebinding rejection state");
    }

    void requireFinalCardinalities() {
        requireEqual(1L, scalar(catalogDatabase(), "SELECT COUNT(*) FROM catalog_repository"),
                "catalog mapping count");
        requireEqual(1L, scalar(catalogDatabase(), """
                SELECT COUNT(DISTINCT principal_id)
                FROM vanilla_repository_provisioning
                """), "writer principal count");
        requireEqual(1L, scalar(keyDatabase(), """
                SELECT COUNT(*) FROM ssh_public_key WHERE active = 1
                """), "active key count");
        requireEqual(2L, scalar(catalogDatabase(), """
                SELECT COUNT(*) FROM current_repository_permission_grant
                """), "direct grant count");
        requireEqual(1L, repositoryDirectories(), "bare repository count");
        requireEqual(repositoryId.toString(), scalarText(catalogDatabase(), """
                SELECT repository_id FROM catalog_repository
                """), "remaining repository UUID");
    }

    void requireCompleteStateUnchangedAfterEveryReplay() {
        requireEqual(3, replayObservations.size(), "observed replay count");
        for (ReplayObservation replay : replayObservations) {
            requireEqual(replay.before(), replay.after(),
                    replay.invocation() + " complete persisted state");
            requireEqual(stateBeforeReplays, replay.after(),
                    replay.invocation() + " state relative to initial provisioning");
        }
    }

    private InvocationOutcome invoke(String repositoryPath, String principal, String keyFilename) {
        KeyFixture fixture = key(keyFilename);
        String[] arguments = {
            "ssh-git",
            "provision",
            "--data-dir",
            dataDirectory.toAbsolutePath().toString(),
            "--repository-path",
            repositoryPath,
            "--principal",
            principal,
            "--public-key-file",
            fixture.path().toAbsolutePath().toString()
        };
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        AtomicInteger springStarts = new AtomicInteger();
        MagratheaGitApplication.LaunchResult result;
        try (PrintStream standardOutput = new PrintStream(stdout, true, StandardCharsets.UTF_8);
                PrintStream standardError = new PrintStream(stderr, true, StandardCharsets.UTF_8)) {
            result = MagratheaGitApplication.launch(
                    arguments,
                    new ByteArrayInputStream(new byte[0]),
                    () -> null,
                    standardOutput,
                    standardError,
                    springStarts::incrementAndGet);
        }
        return new InvocationOutcome(
                result.localAdminCommand(),
                result.exitCode(),
                stdout.toString(StandardCharsets.UTF_8),
                stderr.toString(StandardCharsets.UTF_8),
                springStarts.get(),
                List.of(arguments));
    }

    private CompleteState completeState() {
        try {
            List<List<Object>> catalog = rows(catalogDatabase(), """
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository ORDER BY canonical_path
                    """);
            List<List<Object>> intents = rows(catalogDatabase(), """
                    SELECT repository_id, canonical_path, principal_id, key_fingerprint
                    FROM vanilla_repository_provisioning ORDER BY canonical_path
                    """);
            List<List<Object>> grants = rows(catalogDatabase(), """
                    SELECT principal_id, repository_id, permission
                    FROM current_repository_permission_grant
                    ORDER BY principal_id, repository_id, permission
                    """);
            List<List<Object>> governance = rows(catalogDatabase(), """
                    SELECT repository_id, lifetime_governance_family, write_state
                    FROM repository_governance_metadata ORDER BY repository_id
                    """);
            List<List<Object>> acceptedKeys = rows(keyDatabase(), """
                    SELECT fingerprint, algorithm, hex(key_bytes), principal, active
                    FROM ssh_public_key ORDER BY fingerprint
                    """);
            List<String> refs;
            try (Repository repository = new FileRepositoryBuilder()
                    .setGitDir(repositoryDirectory().toFile())
                    .setBare()
                    .build()) {
                refs = new ArrayList<>();
                var head = repository.exactRef(Constants.HEAD);
                refs.add(head == null
                        ? "HEAD=ABSENT"
                        : "HEAD->" + (head.isSymbolic()
                                ? head.getTarget().getName()
                                : head.getObjectId().name()));
                repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).forEach(ref ->
                        refs.add(ref.getName() + "=" + ref.getObjectId().name()));
            }
            return new CompleteState(
                    catalog,
                    intents,
                    grants,
                    governance,
                    acceptedKeys,
                    List.copyOf(refs),
                    regularFileDigests(dataDirectory));
        } catch (IOException failure) {
            throw new AssertionError("Cannot capture complete provisioning state", failure);
        }
    }

    private Map<String, String> regularFileDigests(Path root) throws IOException {
        Map<String, String> files = new LinkedHashMap<>();
        try (var paths = Files.walk(root)) {
            for (Path path : paths.filter(candidate -> Files.isRegularFile(candidate, NOFOLLOW_LINKS))
                    .sorted()
                    .toList()) {
                files.put(
                        root.relativize(path).toString(),
                        Files.getPosixFilePermissions(path, NOFOLLOW_LINKS) + ":"
                                + sha256(Files.readAllBytes(path)));
            }
        }
        return Map.copyOf(files);
    }

    private long repositoryDirectories() {
        Path root = dataDirectory.resolve(HOSTED_DIRECTORY);
        if (!Files.isDirectory(root, NOFOLLOW_LINKS)) {
            return 0;
        }
        try (var entries = Files.list(root)) {
            return entries.filter(path -> Files.isDirectory(path, NOFOLLOW_LINKS)).count();
        } catch (IOException failure) {
            throw new AssertionError("Cannot count hosted repositories", failure);
        }
    }

    private static List<List<Object>> rows(Path database, String sql) {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            List<List<Object>> rows = new ArrayList<>();
            ResultSetMetaData metadata = result.getMetaData();
            while (result.next()) {
                List<Object> row = new ArrayList<>();
                for (int index = 1; index <= metadata.getColumnCount(); index++) {
                    Object value = result.getObject(index);
                    row.add(value instanceof Integer number ? number.longValue() : value);
                }
                rows.add(List.copyOf(row));
            }
            return List.copyOf(rows);
        } catch (SQLException failure) {
            throw new AssertionError("Cannot query provisioning state", failure);
        }
    }

    private static long scalar(Path database, String sql) {
        Object value = rows(database, sql).getFirst().getFirst();
        return ((Number) value).longValue();
    }

    private static String scalarText(Path database, String sql) {
        return rows(database, sql).getFirst().getFirst().toString();
    }

    private Path catalogDatabase() {
        return dataDirectory.resolve(CATALOG_DATABASE);
    }

    private Path keyDatabase() {
        return dataDirectory.resolve(KEY_DATABASE);
    }

    private Path repositoryDirectory() {
        String encoded = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8));
        return dataDirectory.resolve(HOSTED_DIRECTORY).resolve(encoded + ".git");
    }

    private String resolveRepositoryId(String value) {
        return switch (value) {
            case "the reported repository UUID" -> repositoryId.toString();
            default -> value;
        };
    }

    private ReplayObservation replay(String name) {
        return replayObservations.stream()
                .filter(observation -> observation.invocation().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Replay was not observed: " + name));
    }

    private KeyFixture key(String filename) {
        KeyFixture fixture = keys.get(filename);
        if (fixture == null) {
            throw new AssertionError("Unknown public-key fixture: " + filename);
        }
        return fixture;
    }

    private static String required(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new AssertionError("Missing scenario value: " + key);
        }
        return value;
    }

    private static UUID parseReportedRepositoryId(String output) {
        Matcher matcher = SUCCESS_OUTPUT.matcher(output);
        if (!matcher.matches()) {
            throw new AssertionError("Unexpected stable provisioning output: " + output);
        }
        return UUID.fromString(matcher.group(1));
    }

    private static boolean noRegularFiles(Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            return paths.noneMatch(path -> Files.isRegularFile(path, NOFOLLOW_LINKS));
        }
    }

    private static void requireOwnerOnlyDirectory(Path path) throws IOException {
        require(Files.isDirectory(path, NOFOLLOW_LINKS), "an installation data directory");
        requireEqual(OWNER_DIRECTORY_PERMISSIONS,
                Files.getPosixFilePermissions(path, NOFOLLOW_LINKS),
                "owner-only installation data permissions");
    }

    private static boolean noGroupOrOtherPermissions(Path path) throws IOException {
        return Files.getPosixFilePermissions(path, NOFOLLOW_LINKS).stream()
                .noneMatch(permission -> permission.name().startsWith("GROUP_")
                        || permission.name().startsWith("OTHERS_"));
    }

    private static String sha256(byte[] content) {
        try {
            return hex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new AssertionError("SHA-256 is unavailable", unavailable);
        }
    }

    private static String hex(byte[] content) {
        StringBuilder encoded = new StringBuilder(content.length * 2);
        for (byte value : content) {
            encoded.append(String.format("%02x", value));
        }
        return encoded.toString();
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    @Override
    public void close() throws IOException {
        if (scenarioRoot == null || !Files.exists(scenarioRoot, NOFOLLOW_LINKS)) {
            return;
        }
        try (var paths = Files.walk(scenarioRoot)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private record KeyFixture(
            Path path,
            String principal,
            PublicKey publicKey,
            String openSsh) {

        private String fingerprint() {
            return sha256(publicKey.getEncoded());
        }
    }

    private record InvocationOutcome(
            boolean acceptedBeforeSpring,
            int exitCode,
            String standardOutput,
            String standardError,
            int springStarts,
            List<String> arguments) {
    }

    private record ReplayObservation(
            String invocation,
            InvocationOutcome outcome,
            CompleteState before,
            CompleteState after) {
    }

    private record CompleteState(
            List<List<Object>> catalog,
            List<List<Object>> intents,
            List<List<Object>> grants,
            List<List<Object>> governance,
            List<List<Object>> acceptedKeys,
            List<String> refs,
            Map<String, String> regularFiles) {
    }
}
