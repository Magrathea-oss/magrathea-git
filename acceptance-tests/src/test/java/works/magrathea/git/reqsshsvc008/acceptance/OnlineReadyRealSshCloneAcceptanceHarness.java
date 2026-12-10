package works.magrathea.git.reqsshsvc008.acceptance;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import io.cucumber.datatable.DataTable;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Security;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.apache.sshd.common.config.keys.AuthorizedKeyEntry;
import org.apache.sshd.common.config.keys.PublicKeyEntryResolver;
import org.apache.sshd.server.StandardEnvironment;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.transport.GitProtocolConstants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.bootstrap.ProductionSshGitServer;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.domain.SshPublicKey;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.ssh.transport.application.AuthorizeSshGitServiceUseCase;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshGitServiceRequest;
import works.magrathea.git.ssh.transport.application.SshGitServicesAuthorizationPort;
import works.magrathea.git.ssh.transport.infrastructure.SqliteSshPublicKeyRepository;
import works.magrathea.git.ssh.transport.infrastructure.SshGitServicesCommand;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryEvidence;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryKind;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.QueryObservation;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.ResolutionSource;
import works.magrathea.git.ssh.transport.infrastructure.SqliteUngovernedSshGitCatalogAdapter.RouteSnapshotEvidence;

/**
 * Production-composition acceptance harness for one authoritative empty clone over the real SSH
 * listener. Test setup uses the online begin/completion components; client behavior uses the OS Git
 * and OpenSSH executables and never receives a server path.
 */
final class OnlineReadyRealSshCloneAcceptanceHarness implements AutoCloseable {

    private static final Duration REACTIVE_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration PROCESS_TIMEOUT = Duration.ofSeconds(30);
    private static final Duration SOCKET_TIMEOUT = Duration.ofSeconds(5);
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000005");
    private static final UUID IDEMPOTENCY_KEY =
            UUID.fromString("2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4");
    private static final UUID PRINCIPAL_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    private static final UUID PARENT_GROUP_ID =
            UUID.fromString("a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d");
    private static final UUID REPOSITORY_ID =
            UUID.fromString("c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9");
    private static final UUID LEGACY_REPOSITORY_ID =
            UUID.fromString("f0e1d2c3-b4a5-4678-9abc-def012345678");
    private static final String REPOSITORY_NAME = "road-runner";
    private static final String PARENT_ROUTE = "engineering/platform";
    private static final String CANONICAL_ROUTE = PARENT_ROUTE + "/" + REPOSITORY_NAME;
    private static final String REQUEST_FINGERPRINT =
            "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63";
    private static final String ENCODED_REPOSITORY_DIRECTORY =
            "YzBhODAxMmUtN2Y0Yi00ZDNhLTllNjItMWI1YzhmMDdhNGQ5.git";
    private static final String EXPECTED_RAW_COMMAND =
            "git-upload-pack '~/engineering/platform/road-runner.git'";
    private static final String CLIENT_DEFAULT_BRANCH = "master";
    private static final String SERVER_DEFAULT_BRANCH = "main";
    private static final String PROTOCOL_VERSION_2 = GitProtocolConstants.VERSION_2_REQUEST;
    private static final String PROTOCOL_ENVIRONMENT_PAIR =
            GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE + "=" + PROTOCOL_VERSION_2;
    private static final String PROTOCOL_UNBORN_RESPONSE =
            "unborn " + Constants.HEAD + " "
                    + GitProtocolConstants.REF_ATTR_SYMREF_TARGET
                    + Constants.R_HEADS + SERVER_DEFAULT_BRANCH;
    private static final String GENERIC_SSH_REJECTION = "SSH request rejected\n";
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<PosixFilePermission> OWNER_FILE_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE);
    private static final Set<String> ROUTE_QUERY_TABLES = Set.of(
            "sqlite_schema",
            "namespace_repository_catalog",
            "namespace_group_catalog",
            "vanilla_repository_creation_wal",
            "catalog_repository",
            "vanilla_repository_provisioning");

    private final Path evidenceDirectory;
    private final Path runtimeDirectory;
    private final Path dataDirectory;
    private final Path hostedRoot;
    private final Path formerRepositoriesRoot;
    private final Path formerQuarantineRoot;
    private final Path hostedQuarantineRoot;
    private final Path clientRoot;
    private final Path clientHome;
    private final Path clientPrivateKey;
    private final Path clientPublicKey;
    private final Path clientWorkspace;
    private final Path hostPrivateKey;
    private final Path hostPublicKey;
    private final Path runtimeReport;
    private final Path cloneTrace;
    private final List<ClientInvocation> networkInvocations = new ArrayList<>();
    private final List<List<String>> localGitInvocations = new ArrayList<>();

    private RepositoryFacts expectedFacts;
    private String gitVersion;
    private String sshVersion;
    private String hostFingerprint;
    private String transportUsername;
    private String gitSshCommand;
    private String bindHost;
    private int bindPort;
    private String advertisedUri;
    private String sshBanner;
    private String acceptedKeyFingerprint;
    private String configuredClientDefaultBranch;
    private String headImmediatelyAfterClone;
    private List<String> exactCloneInvocation = List.of();
    private boolean protocolV2ResponseObserved;
    private boolean unbornCapabilityObserved;
    private boolean lsRefsRequestObserved;
    private boolean unbornRequestObserved;
    private boolean unbornResponseObserved;
    private boolean protocolEnvironmentAdmissionVerified;
    private ProcessResult cloneResult;
    private ConfigurableApplicationContext applicationContext;
    private ProductionSshGitServer productionRuntime;
    private QueryEvidence runtimeQueries;
    private StateHashes baselineNamedState;
    private TreeSnapshot baselineHostedTree;
    private TreeSnapshot baselineCompleteDataTree;
    private TreeSnapshot finalCompleteDataTree;
    private TreeSnapshot legacyRepositoryBeforeMigration;
    private Path formerQuarantineAttempt;
    private Path hostedQuarantineAttempt;
    private TreeSnapshot formerQuarantineAttemptBefore;
    private TreeSnapshot hostedQuarantineAttemptBefore;
    private TreeSnapshot formerSharedQuarantineAttemptBefore;
    private TreeSnapshot hostedSharedQuarantineAttemptBefore;
    private TreeSnapshot mergedQuarantineBaseline;
    private boolean freshInstallationPrepared;
    private boolean productionBeginComposed;
    private boolean grantlessCreationDenied;
    private boolean productionCompletionComposed;
    private boolean socketObserved;
    private boolean strictKnownHostConfigured;
    private boolean applicationClosed;
    private int applicationStarts;

    OnlineReadyRealSshCloneAcceptanceHarness() {
        Path target = Path.of("target").toAbsolutePath().normalize();
        evidenceDirectory = target.resolve("req-ssh-svc-008-evidence");
        runtimeDirectory = evidenceDirectory.resolve("runtime");
        dataDirectory = runtimeDirectory.resolve("installation-data");
        hostedRoot = dataDirectory.resolve("hosted-repositories");
        formerRepositoriesRoot = dataDirectory.resolve("repositories");
        formerQuarantineRoot = formerRepositoriesRoot.resolve(".receive-pack-quarantine");
        hostedQuarantineRoot = hostedRoot.resolve(".receive-pack-quarantine");
        clientRoot = runtimeDirectory.resolve("external-client");
        clientHome = clientRoot.resolve("home");
        clientPrivateKey = clientRoot.resolve("alice-ed25519");
        clientPublicKey = clientRoot.resolve("alice-ed25519.pub");
        clientWorkspace = clientRoot.resolve("clone");
        hostPrivateKey = dataDirectory.resolve("ssh-host-ed25519");
        hostPublicKey = dataDirectory.resolve("ssh-host-ed25519.pub");
        runtimeReport = evidenceDirectory.resolve("runtime-evidence.txt");
        cloneTrace = evidenceDirectory.resolve("runtime-clone-trace.log");
    }

    void prepareFreshOwnerOnlyInstallation() throws Exception {
        deleteRecursively(runtimeDirectory);
        Files.createDirectories(evidenceDirectory);
        Files.deleteIfExists(runtimeReport);
        Files.deleteIfExists(cloneTrace);
        Files.createDirectory(runtimeDirectory);
        Files.createDirectory(dataDirectory);
        Files.createDirectory(hostedRoot);
        Files.createDirectory(formerRepositoriesRoot);
        Files.createDirectory(clientRoot);
        Files.createDirectory(clientHome);
        Files.setPosixFilePermissions(runtimeDirectory, OWNER_DIRECTORY_PERMISSIONS);
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        Files.setPosixFilePermissions(hostedRoot, OWNER_DIRECTORY_PERMISSIONS);
        Files.setPosixFilePermissions(formerRepositoriesRoot, OWNER_DIRECTORY_PERMISSIONS);
        Files.setPosixFilePermissions(clientRoot, OWNER_DIRECTORY_PERMISSIONS);
        Files.setPosixFilePermissions(clientHome, OWNER_DIRECTORY_PERMISSIONS);
        try (OwnerOnlyInstallationLock ignored = OwnerOnlyInstallationLock.acquire(dataDirectory)) {
            require(ignored.isHeld(), "The production installation lock was not held during setup");
        }
        try (LocalBareHostedRepositoryProvisioningAdapter legacyRepository =
                new LocalBareHostedRepositoryProvisioningAdapter(
                        formerRepositoriesRoot, THREAD_CAP, QUEUE_CAP)) {
            require(legacyRepository.provision(LEGACY_REPOSITORY_ID).block() != null,
                    "The former-root regression Repository was not provisioned");
        }
        legacyRepositoryBeforeMigration = snapshotTree(legacyRepositoryDirectory());
        secureOwnerOnlyTree(dataDirectory);
        requireOwnerOnlyTree(dataDirectory);
        require(!clientRoot.startsWith(dataDirectory),
                "The external client root overlaps installation data");
        freshInstallationPrepared = true;
    }

    void createOnlineReadyRepository(DataTable table) throws Exception {
        require(freshInstallationPrepared, "Fresh owner-only data was not prepared");
        Map<String, String> row = oneRow(table, "online-created Repository facts");
        expectedFacts = new RepositoryFacts(
                canonicalUuid(row.get("principal ID"), "principal ID"),
                canonicalUuid(row.get("RepositoryId"), "RepositoryId"),
                canonicalUuid(row.get("stable parent GroupId"), "parent GroupId"),
                requiredText(row.get("exact RepositoryName"), "RepositoryName"),
                requiredText(row.get("canonical route"), "canonical route"),
                RepositoryKind.valueOf(row.get("RepositoryKind")),
                RepositoryState.valueOf(row.get("RepositoryState")));
        require(expectedFacts.equals(new RepositoryFacts(
                        PRINCIPAL_ID,
                        REPOSITORY_ID,
                        PARENT_GROUP_ID,
                        REPOSITORY_NAME,
                        CANONICAL_ROUTE,
                        RepositoryKind.VANILLA,
                        RepositoryState.READY)),
                "The scenario facts differ from the exact authoritative fixture");

        Path catalogDatabase = catalogDatabase();
        String catalogJdbc = "jdbc:sqlite:" + catalogDatabase;
        try (SqliteNamespaceCatalogAdapter schema =
                new SqliteNamespaceCatalogAdapter(catalogJdbc, THREAD_CAP, QUEUE_CAP)) {
            require(schema.initialize().block(REACTIVE_TIMEOUT) == null,
                    "The production catalog schema initializer emitted a value");
        }
        insertMigratedParent(catalogJdbc);

        try (SqliteLocalAdministratorRepository initializer =
                new SqliteLocalAdministratorRepository(dataDirectory, THREAD_CAP, QUEUE_CAP)) {
            LocalAdministratorRecord initialized = initializer.initialize(
                            new LocalAdministratorRecord(
                                    PRINCIPAL_ID,
                                    "local-admin",
                                    LOCAL_ADMIN_CREDENTIAL_PHC))
                    .block(REACTIVE_TIMEOUT);
            require(initialized != null && initialized.principalId().equals(PRINCIPAL_ID),
                    "The production LOCAL administrator fixture was not initialized");
        }

        try (SqliteNamespaceCatalogAdapter catalog =
                        new SqliteNamespaceCatalogAdapter(catalogJdbc, THREAD_CAP, QUEUE_CAP);
                SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction =
                        new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                                catalogJdbc,
                                THREAD_CAP,
                                QUEUE_CAP,
                                () -> REPOSITORY_ID);
                SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction =
                        new SqliteOnlineVanillaRepositoryCompletionTransaction(
                                catalogJdbc, THREAD_CAP, QUEUE_CAP);
                LocalBareHostedRepositoryProvisioningAdapter hostedRepositories =
                        new LocalBareHostedRepositoryProvisioningAdapter(
                                hostedRoot, THREAD_CAP, QUEUE_CAP)) {
            beginTransaction.initialize().block(REACTIVE_TIMEOUT);
            completionTransaction.initialize().block(REACTIVE_TIMEOUT);
            var authorization = new CurrentStableGroupRepositoryCreationAuthorizationAcl(catalog);
            var beginUseCase = new OnlineVanillaRepositoryCreationUseCase(
                    authorization,
                    new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint(),
                    beginTransaction);
            var create = new OnlineVanillaRepositoryCreationCommand(
                    IDEMPOTENCY_KEY, PRINCIPAL_ID, GroupId.of(PARENT_GROUP_ID), new RepositoryName(REPOSITORY_NAME));
            requireGrantlessCreationDenied(beginUseCase, create);
            catalog.saveCurrentGroupPermissionGrant(new CurrentGroupPermissionGrantRow(
                    PRINCIPAL_ID.toString(), create.parentGroupId(), RepositoryPermission.REPOSITORY_CREATE))
                    .block(REACTIVE_TIMEOUT);
            OnlineVanillaRepositoryCreationUseCase.Result begin = beginUseCase.execute(create)
                    .block(REACTIVE_TIMEOUT);
            require(begin != null
                            && begin.outcome()
                                    == OnlineVanillaRepositoryCreationUseCase.Outcome.STARTED
                            && begin.repositoryId().value().equals(REPOSITORY_ID)
                            && begin.parentGroupId().value().equals(PARENT_GROUP_ID)
                            && begin.repositoryName().value().equals(REPOSITORY_NAME)
                            && begin.repositoryKind() == RepositoryKind.VANILLA
                            && begin.repositoryState() == RepositoryState.RECOVERY_REQUIRED
                            && begin.canonicalRoute().equals(CANONICAL_ROUTE),
                    "REQ-SQLITE-011 production begin did not emit its exact recovery result");
            productionBeginComposed = true;

            var completionUseCase = new OnlineVanillaRepositoryCompletionUseCase(
                    authorization,
                    completionTransaction,
                    new LocalHostedRepositoryReadinessAcl(hostedRepositories),
                    completionTransaction);
            OnlineVanillaRepositoryCompletionUseCase.Result completed = completionUseCase.execute(
                            new OnlineVanillaRepositoryCompletionCommand(IDEMPOTENCY_KEY))
                    .block(REACTIVE_TIMEOUT);
            require(completed != null
                            && completed.outcome()
                                    == OnlineVanillaRepositoryCompletionUseCase.Outcome.READY
                            && completed.repositoryId().value().equals(REPOSITORY_ID)
                            && completed.parentGroupId().value().equals(PARENT_GROUP_ID)
                            && completed.repositoryName().value().equals(REPOSITORY_NAME)
                            && completed.repositoryKind() == RepositoryKind.VANILLA
                            && completed.repositoryState() == RepositoryState.READY
                            && completed.canonicalRoute().equals(CANONICAL_ROUTE),
                    "REQ-REPO-005 production completion did not emit its exact READY result");
            productionCompletionComposed = true;
        }
        secureOwnerOnlyTree(dataDirectory);
        requireOwnerOnlyTree(dataDirectory);
    }

    private void requireGrantlessCreationDenied(OnlineVanillaRepositoryCreationUseCase creation,
            OnlineVanillaRepositoryCreationCommand command) throws Exception {
        var hostedBefore = snapshotTree(hostedRoot);
        try {
            creation.execute(command).block(REACTIVE_TIMEOUT);
            throw new AssertionError("The administrator's role admitted creation without the exact stable-parent grant");
        } catch (GroupCatalogAuthorizationDeniedException expected) {
            require(count(catalogDatabase(), "SELECT COUNT(*) FROM namespace_repository_catalog") == 0
                            && count(catalogDatabase(), "SELECT COUNT(*) FROM vanilla_repository_creation_wal") == 0
                            && count(catalogDatabase(), "SELECT COUNT(*) FROM current_repository_permission_grant") == 0
                            && count(catalogDatabase(), """
                                    SELECT COUNT(*) FROM namespace_stable_sibling_reservation
                                    WHERE owner_type = 'REPOSITORY'
                                    """) == 0
                            && hostedBefore.equals(snapshotTree(hostedRoot)),
                    "Grantless creation wrote catalog, WAL, reservations, direct grants, or hosted storage");
            grantlessCreationDenied = true;
        }
    }

    void requireExactCreationGrantBoundary() throws Exception {
        require(grantlessCreationDenied && productionBeginComposed && productionCompletionComposed,
                "Online creation did not exercise both sides of the current group grant boundary");
        try (Connection connection = openReadOnly(catalogDatabase());
                PreparedStatement query = connection.prepareStatement("""
                        SELECT principal_id, group_id, permission FROM current_group_permission_grant
                        """);
                ResultSet grants = query.executeQuery()) {
            require(grants.next()
                            && grants.getString("principal_id").equals(PRINCIPAL_ID.toString())
                            && grants.getString("group_id").equals(PARENT_GROUP_ID.toString())
                            && grants.getString("permission").equals("REPOSITORY_CREATE")
                            && !grants.next(),
                    "The fixture did not use the exact current principal and stable-parent creation grant");
        }
    }

    void requireAuthoritativeRepositoryRow() throws Exception {
        require(productionBeginComposed && productionCompletionComposed,
                "The production online creation path was not composed");
        try (Connection connection = openReadOnly(catalogDatabase());
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT repository_id, parent_group_id, repository_name,
                               repository_kind, repository_state
                        FROM namespace_repository_catalog
                        ORDER BY repository_id
                        """)) {
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The authoritative Repository row is absent");
                require(result.getString("repository_id").equals(REPOSITORY_ID.toString())
                                && result.getString("parent_group_id")
                                        .equals(PARENT_GROUP_ID.toString())
                                && result.getString("repository_name").equals(REPOSITORY_NAME)
                                && result.getString("repository_kind").equals("VANILLA")
                                && result.getString("repository_state").equals("READY")
                                && !result.next(),
                        "The authoritative catalog is not exactly the expected READY Repository");
            }
        }
    }

    void requireExactCompletionWal(
            String status,
            String repositoryState,
            int contractVersion,
            long revision) throws Exception {
        require("COMPLETED".equals(status)
                        && "READY".equals(repositoryState)
                        && contractVersion == 1
                        && revision == 2L,
                "The scenario selected an unexpected WAL completion contract");
        try (Connection connection = openReadOnly(catalogDatabase());
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT idempotency_key, contract_version, request_fingerprint,
                               principal_id, repository_id, parent_group_id,
                               repository_name, repository_kind, canonical_route,
                               status, result_repository_state, revision, blocked_reason
                        FROM vanilla_repository_creation_wal
                        ORDER BY idempotency_key
                        """)) {
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "The production creation WAL row is absent");
                require(result.getString("idempotency_key").equals(IDEMPOTENCY_KEY.toString())
                                && result.getInt("contract_version") == contractVersion
                                && result.getString("request_fingerprint")
                                        .equals(REQUEST_FINGERPRINT)
                                && result.getString("principal_id").equals(PRINCIPAL_ID.toString())
                                && result.getString("repository_id")
                                        .equals(REPOSITORY_ID.toString())
                                && result.getString("parent_group_id")
                                        .equals(PARENT_GROUP_ID.toString())
                                && result.getString("repository_name").equals(REPOSITORY_NAME)
                                && result.getString("repository_kind").equals("VANILLA")
                                && result.getString("canonical_route").equals(CANONICAL_ROUTE)
                                && result.getString("status").equals(status)
                                && result.getString("result_repository_state")
                                        .equals(repositoryState)
                                && result.getLong("revision") == revision
                                && result.getString("blocked_reason") == null
                                && !result.next(),
                        "The production WAL is not the exact frozen revision-2 READY result");
            }
        }
    }

    void requireExactDirectGrants(DataTable table) throws Exception {
        List<Map<String, String>> expectedRows = table.asMaps(String.class, String.class);
        require(expectedRows.size() == 2,
                "The scenario must declare exactly two current direct grants");
        Map<String, String> expected = new LinkedHashMap<>();
        for (Map<String, String> row : expectedRows) {
            require(row.get("principal ID").equals(PRINCIPAL_ID.toString()),
                    "A direct grant uses another principal");
            expected.put(row.get("permission"), row.get("principal ID"));
        }
        require(expected.keySet().equals(Set.of("REPOSITORY_READ", "REPOSITORY_PUSH")),
                "The scenario direct-grant set differs");
        try (Connection connection = openReadOnly(catalogDatabase());
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT principal_id, permission
                        FROM current_repository_permission_grant
                        WHERE repository_id = ?
                        ORDER BY permission
                        """)) {
            statement.setString(1, REPOSITORY_ID.toString());
            List<String> actual = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    actual.add(result.getString("principal_id") + ":" + result.getString("permission"));
                }
            }
            require(actual.equals(List.of(
                            PRINCIPAL_ID + ":REPOSITORY_PUSH",
                            PRINCIPAL_ID + ":REPOSITORY_READ")),
                    "The production begin did not retain exactly the two creator grants");
        }
        require(count(catalogDatabase(),
                        "SELECT COUNT(*) FROM current_repository_permission_grant") == 2L,
                "A direct grant exists outside the exact Repository fixture");
    }

    void requireExactHostedStorageAddress(String directory, String suffix) throws Exception {
        require(".git".equals(suffix), "The hosted-storage suffix is not .git");
        String independentlyEncoded = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(REPOSITORY_ID.toString().getBytes(StandardCharsets.UTF_8))
                + suffix;
        require(independentlyEncoded.equals(ENCODED_REPOSITORY_DIRECTORY)
                        && directory.equals(independentlyEncoded),
                "The hosted directory is not exact URL-safe unpadded UUID-text Base64");
        List<String> children;
        try (Stream<Path> stream = Files.list(hostedRoot)) {
            children = stream.map(path -> path.getFileName().toString()).sorted().toList();
        }
        require(children.equals(List.of(ENCODED_REPOSITORY_DIRECTORY)),
                "The production hosted root contains another storage address");
        require(Files.isDirectory(serverRepositoryDirectory(), NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(serverRepositoryDirectory()),
                "The derived hosted Repository directory is absent or symbolic");
    }

    void requireEmptyExistingHostedRepository(String symbolicRef, String target)
            throws Exception {
        require("HEAD".equals(symbolicRef)
                        && (Constants.R_HEADS + "main").equals(target),
                "The scenario selected an unexpected symbolic HEAD");
        requireServerRepositoryShape();
    }

    void requireFormerRootFixture(String formerRoot) throws Exception {
        require("repositories".equals(formerRoot),
                "The scenario selected an unexpected former storage root");
        require(Files.isDirectory(legacyRepositoryDirectory(), NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(legacyRepositoryDirectory())
                        && legacyRepositoryBeforeMigration.equals(
                                snapshotTree(legacyRepositoryDirectory())),
                "The former-root Repository fixture is not intact before startup");
        require(Files.isDirectory(formerRepositoriesRoot, NOFOLLOW_LINKS),
                "The former repositories root is absent before startup");
    }

    void prepareQuarantineMigrationFixtures() throws Exception {
        require(Files.notExists(formerQuarantineRoot, NOFOLLOW_LINKS)
                        && Files.notExists(hostedQuarantineRoot, NOFOLLOW_LINKS),
                "A quarantine fixture already exists before setup");
        formerQuarantineAttempt = formerQuarantineRoot.resolve("receive-pack-former-retained");
        hostedQuarantineAttempt = hostedQuarantineRoot.resolve("receive-pack-hosted-retained");
        createQuarantineAttempt(
                formerQuarantineRoot,
                formerQuarantineAttempt,
                "attempt.marker",
                "retained former-root quarantine attempt\n");
        createQuarantineAttempt(
                hostedQuarantineRoot,
                hostedQuarantineAttempt,
                "attempt.marker",
                "retained hosted-root quarantine attempt\n");
        Path formerSharedAttempt = formerQuarantineRoot.resolve("receive-pack-shared-retained");
        Path hostedSharedAttempt = hostedQuarantineRoot.resolve("receive-pack-shared-retained");
        createQuarantineAttempt(
                formerQuarantineRoot,
                formerSharedAttempt,
                "attempt.marker",
                "byte-identical retained quarantine attempt\n");
        createQuarantineAttempt(
                hostedQuarantineRoot,
                hostedSharedAttempt,
                "attempt.marker",
                "byte-identical retained quarantine attempt\n");
        formerQuarantineAttemptBefore = snapshotTree(formerQuarantineAttempt);
        hostedQuarantineAttemptBefore = snapshotTree(hostedQuarantineAttempt);
        formerSharedQuarantineAttemptBefore = snapshotTree(formerSharedAttempt);
        hostedSharedQuarantineAttemptBefore = snapshotTree(hostedSharedAttempt);
        secureOwnerOnlyTree(dataDirectory);
        requireOwnerOnlyTree(dataDirectory);
    }

    void requireFormerRootMigration(String formerRoot) throws Exception {
        require("repositories".equals(formerRoot),
                "The scenario selected an unexpected former storage root");
        Path migratedDirectory = hostedRoot.resolve(repositoryDirectoryName(LEGACY_REPOSITORY_ID));
        require(Files.notExists(formerRepositoriesRoot, NOFOLLOW_LINKS),
                "The former repositories root remains after startup convergence");
        require(Files.isDirectory(migratedDirectory, NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(migratedDirectory)
                        && legacyRepositoryBeforeMigration.equals(snapshotTree(migratedDirectory)),
                "Startup did not preserve the exact former-root Repository tree");
        Path migratedFormerAttempt = hostedQuarantineRoot.resolve(
                formerQuarantineAttempt.getFileName());
        Path migratedSharedAttempt = hostedQuarantineRoot.resolve("receive-pack-shared-retained");
        require(Files.isDirectory(hostedQuarantineRoot, NOFOLLOW_LINKS)
                        && Files.notExists(formerQuarantineRoot, NOFOLLOW_LINKS)
                        && formerQuarantineAttemptBefore.equals(snapshotTree(migratedFormerAttempt))
                        && hostedQuarantineAttemptBefore.equals(snapshotTree(hostedQuarantineAttempt))
                        && formerSharedQuarantineAttemptBefore.equals(snapshotTree(migratedSharedAttempt))
                        && hostedSharedQuarantineAttemptBefore.equals(snapshotTree(migratedSharedAttempt)),
                "Startup did not preserve distinct attempts and deduplicate only the exact quarantine copy");
        mergedQuarantineBaseline = snapshotTree(hostedQuarantineRoot);
    }

    void requireNoLegacyOrGovernanceState() throws Exception {
        require(count(catalogDatabase(), "SELECT COUNT(*) FROM catalog_repository") == 0L,
                "The authoritative fixture contains a legacy catalog row");
        require(count(catalogDatabase(),
                        "SELECT COUNT(*) FROM vanilla_repository_provisioning") == 0L,
                "The authoritative fixture contains a stopped-service provisioning row");
        try (Connection connection = openReadOnly(catalogDatabase());
                PreparedStatement tables = connection.prepareStatement("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE type = 'table'
                          AND (lower(name) LIKE '%governance%'
                            OR lower(name) LIKE '%profile%'
                            OR lower(name) LIKE '%binding%')
                        ORDER BY name
                        """)) {
            try (ResultSet result = tables.executeQuery()) {
                while (result.next()) {
                    String table = result.getString(1);
                    require(count(connection, "SELECT COUNT(*) FROM " + quoteIdentifier(table)) == 0L,
                            "Governance/profile/binding state exists in " + table);
                }
            }
        }
        try (Stream<Path> paths = Files.walk(dataDirectory)) {
            require(paths.noneMatch(path -> path.getFileName().toString()
                            .toLowerCase(java.util.Locale.ROOT)
                            .contains("governance")),
                    "The fixture contains a governance storage path");
        }
    }

    void persistAcceptedActiveKey(String publicKeyFile, String principalId) throws Exception {
        require("alice-ed25519.pub".equals(publicKeyFile),
                "The accepted public-key fixture has an unexpected filename");
        require(PRINCIPAL_ID.equals(canonicalUuid(principalId, "principal ID")),
                "The accepted key targets another principal");
        requireSuccess(runProcess(
                        clientRoot,
                        Map.of(),
                        PROCESS_TIMEOUT,
                        List.of(
                                "ssh-keygen", "-q", "-t", "ed25519", "-N", "",
                                "-C", "alice", "-f", clientPrivateKey.toString())),
                "OpenSSH client key generation");
        Files.setPosixFilePermissions(clientPrivateKey, OWNER_FILE_PERMISSIONS);
        Files.setPosixFilePermissions(clientPublicKey, OWNER_FILE_PERMISSIONS);

        Security.addProvider(new BouncyCastleProvider());
        String line = Files.readString(clientPublicKey, StandardCharsets.US_ASCII).strip();
        AuthorizedKeyEntry entry = AuthorizedKeyEntry.parseAuthorizedKeyEntry(line);
        require(entry.getLoginOptions().isEmpty(),
                "The generated OpenSSH key unexpectedly contains login options");
        PublicKey resolved = entry.resolvePublicKey(null, PublicKeyEntryResolver.FAILING);
        SshPublicKey key = new SshPublicKey(entry.getKeyType(), resolved.getEncoded());
        acceptedKeyFingerprint = key.fingerprint().hex();
        try (SqliteSshPublicKeyRepository keys = new SqliteSshPublicKeyRepository(
                "jdbc:sqlite:" + keyDatabase(), THREAD_CAP, QUEUE_CAP)) {
            keys.initialize().block(REACTIVE_TIMEOUT);
            var accepted = keys.registerActive(key, key.fingerprint(), PRINCIPAL_ID.toString())
                    .block(REACTIVE_TIMEOUT);
            require(accepted != null
                            && accepted.active()
                            && accepted.principalId().equals(PRINCIPAL_ID.toString())
                            && accepted.fingerprint().hex().equals(acceptedKeyFingerprint)
                            && accepted.key().algorithm().equals(entry.getKeyType())
                            && Arrays.equals(accepted.key().keyBytes(), resolved.getEncoded()),
                    "The production SSH key repository did not return the exact active mapping");
        }
        secureOwnerOnlyTree(dataDirectory);
        requireExactKeyState();
    }

    void generatePersistentHostKey() throws Exception {
        requireSuccess(runProcess(
                        runtimeDirectory,
                        Map.of(),
                        PROCESS_TIMEOUT,
                        List.of(
                                "ssh-keygen", "-q", "-t", "ed25519", "-N", "",
                                "-C", "magrathea-git-host", "-f", hostPrivateKey.toString())),
                "persistent OpenSSH host key generation");
        Files.setPosixFilePermissions(hostPrivateKey, OWNER_FILE_PERMISSIONS);
        Files.setPosixFilePermissions(hostPublicKey, OWNER_FILE_PERMISSIONS);
        hostFingerprint = fingerprint(hostPublicKey);
        require(hostFingerprint.startsWith("SHA256:"),
                "The persistent host key has no SHA-256 fingerprint");
        secureOwnerOnlyTree(dataDirectory);
        requireOwnerOnlyTree(dataDirectory);
    }

    void captureAndConfigureLoopbackEndpoint() throws Exception {
        bindHost = "127.0.0.1";
        try (ServerSocket probe = new ServerSocket()) {
            probe.setReuseAddress(false);
            probe.bind(new InetSocketAddress(bindHost, 0));
            bindPort = probe.getLocalPort();
            require(bindPort > 0 && bindPort <= 65_535,
                    "The captured loopback port is outside the TCP range");
        }
        advertisedUri = "ssh://git@" + bindHost + ":" + bindPort
                + "/~/" + CANONICAL_ROUTE + ".git";
    }

    void configureExternalClient(String publicKeyFile) throws Exception {
        require("alice-ed25519.pub".equals(publicKeyFile)
                        && Files.isRegularFile(clientPrivateKey, NOFOLLOW_LINKS)
                        && Files.isRegularFile(clientPublicKey, NOFOLLOW_LINKS),
                "The external client's exact key pair is unavailable");
        ProcessResult git = runProcess(
                clientRoot, Map.of(), PROCESS_TIMEOUT, List.of("git", "--version"));
        requireSuccess(git, "standard external Git CLI discovery");
        gitVersion = git.output().strip();
        require(gitVersion.startsWith("git version "),
                "The external Git executable did not identify itself as Git");
        ProcessResult ssh = runProcess(
                clientRoot, Map.of(), PROCESS_TIMEOUT, List.of("ssh", "-V"));
        requireSuccess(ssh, "OpenSSH discovery");
        sshVersion = ssh.output().strip();
        require(sshVersion.contains("OpenSSH_"),
                "The external SSH executable did not identify itself as OpenSSH");
        ProcessResult derivedPublic = runProcess(
                clientRoot,
                Map.of(),
                PROCESS_TIMEOUT,
                List.of("ssh-keygen", "-y", "-f", clientPrivateKey.toString()));
        requireSuccess(derivedPublic, "private/public client-key correspondence check");
        String[] actual = derivedPublic.output().strip().split("\\s+");
        String[] expected = Files.readString(clientPublicKey, StandardCharsets.US_ASCII)
                .strip()
                .split("\\s+");
        require(actual.length >= 2
                        && expected.length >= 2
                        && actual[0].equals(expected[0])
                        && actual[1].equals(expected[1]),
                "The client private key does not correspond to alice-ed25519.pub");
        require(!clientRoot.startsWith(dataDirectory)
                        && !clientWorkspace.startsWith(dataDirectory)
                        && Files.notExists(clientWorkspace, NOFOLLOW_LINKS),
                "The external client workspace is not clean and isolated");
    }

    void configureClientDefaultBranch(String setting, String expectedValue) throws Exception {
        require("init.defaultBranch=master".equals(setting)
                        && CLIENT_DEFAULT_BRANCH.equals(expectedValue),
                "The negative control must select exact client default branch master");
        requireSuccess(runProcess(
                        clientRoot,
                        clientEnvironment(false),
                        PROCESS_TIMEOUT,
                        List.of(
                                "git", "config", "--global",
                                "init.defaultBranch", CLIENT_DEFAULT_BRANCH)),
                "isolated external Git negative-control configuration");
        ProcessResult configuredDefault = runProcess(
                clientRoot,
                clientEnvironment(false),
                PROCESS_TIMEOUT,
                List.of("git", "config", "--global", "--get", "init.defaultBranch"));
        requireSuccess(configuredDefault, "external Git default-branch inspection");
        configuredClientDefaultBranch = configuredDefault.output().strip();
        require(configuredClientDefaultBranch.equals(CLIENT_DEFAULT_BRANCH),
                "The isolated external Git client did not retain master as its negative control");
    }

    void configureStrictSshTransport(String username) throws Exception {
        transportUsername = requiredText(username, "transport username");
        require("git".equals(transportUsername),
                "The SSH transport username is not the fixed value git");
        Path knownHosts = clientRoot.resolve("known_hosts");
        String[] hostKey = Files.readString(hostPublicKey, StandardCharsets.US_ASCII)
                .strip()
                .split("\\s+");
        require(hostKey.length >= 2, "The persistent host public key is malformed");
        Files.writeString(
                knownHosts,
                "[" + bindHost + "]:" + bindPort + " "
                        + hostKey[0] + " " + hostKey[1] + System.lineSeparator(),
                StandardCharsets.US_ASCII);
        Files.setPosixFilePermissions(knownHosts, OWNER_FILE_PERMISSIONS);
        require(fingerprint(knownHosts).equals(hostFingerprint),
                "The strict known-host entry does not pin the persistent host key");
        gitSshCommand = "ssh -F /dev/null"
                + " -i " + shellQuote(clientPrivateKey.toString())
                + " -o IdentitiesOnly=yes"
                + " -o BatchMode=yes"
                + " -o StrictHostKeyChecking=yes"
                + " -o UserKnownHostsFile=" + shellQuote(knownHosts.toString())
                + " -o GlobalKnownHostsFile=/dev/null"
                + " -o PasswordAuthentication=no"
                + " -o KbdInteractiveAuthentication=no"
                + " -o PreferredAuthentications=publickey"
                + " -o SendEnv=" + GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE
                + " -vv";
        require(gitSshCommand.contains("StrictHostKeyChecking=yes")
                        && gitSshCommand.contains("IdentitiesOnly=yes")
                        && gitSshCommand.contains("PreferredAuthentications=publickey")
                        && gitSshCommand.contains("PasswordAuthentication=no")
                        && gitSshCommand.contains("SendEnv=GIT_PROTOCOL"),
                "The external Git transport is not strict public-key-only protocol-v2 OpenSSH");
        strictKnownHostConfigured = true;
    }

    void requireClientIsolationBeforeStart() throws Exception {
        require(strictKnownHostConfigured, "Strict known-host verification is not configured");
        Map<String, String> environment = clientEnvironment(true);
        require(environment.values().stream().noneMatch(this::containsServerPath),
                "A Git/OpenSSH environment value discloses server storage");
        require(!clientRoot.startsWith(dataDirectory)
                        && !clientPrivateKey.startsWith(dataDirectory)
                        && !clientWorkspace.startsWith(dataDirectory),
                "External client material overlaps server data");
        require(Files.notExists(clientWorkspace.resolve(".git/objects/info/alternates")),
                "The clean client already has an object alternate");
    }

    void startApplication() throws Exception {
        require(applicationContext == null && applicationStarts == 0,
                "The production application was already started");
        secureOwnerOnlyTree(dataDirectory);
        requireOwnerOnlyTree(dataDirectory);
        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setRegisterShutdownHook(false);
        application.setDefaultProperties(productionProperties());
        applicationContext = application.run();
        applicationStarts++;
        Map<String, ProductionSshGitServer> runtimes =
                applicationContext.getBeansOfType(ProductionSshGitServer.class);
        require(runtimes.size() == 1,
                "Spring did not create exactly one production restricted SSH lifecycle");
        productionRuntime = runtimes.values().iterator().next();
        require(productionRuntime.isRunning(),
                "The production restricted SSH lifecycle did not auto-start");
        baselineNamedState = namedStateHashes();
        baselineHostedTree = snapshotTree(hostedRoot);
        baselineCompleteDataTree = snapshotCompleteDataTreeWithoutLockMarkers();
    }

    void requireRealRestrictedListener() throws Exception {
        require(productionRuntime != null && productionRuntime.isRunning(),
                "The production restricted SSH listener is not running");
        require(productionRuntime.boundHost().equals(bindHost)
                        && productionRuntime.boundPort() == bindPort,
                "The production listener did not bind the captured endpoint");
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(bindHost, bindPort),
                    Math.toIntExact(SOCKET_TIMEOUT.toMillis()));
            socket.setSoTimeout(Math.toIntExact(SOCKET_TIMEOUT.toMillis()));
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    socket.getInputStream(), StandardCharsets.US_ASCII))) {
                sshBanner = reader.readLine();
            }
        }
        require(sshBanner != null && sshBanner.startsWith("SSH-2.0-"),
                "The captured TCP endpoint did not advertise an SSH-2.0 listener");
        socketObserved = true;
    }

    void requireExactAdvertisedUri(String scheme, String username, String path) {
        require("ssh".equals(scheme)
                        && "git".equals(username)
                        && ("/~/" + CANONICAL_ROUTE + ".git").equals(path),
                "The scenario selected an unexpected advertised URI component");
        String productionUri = productionRuntime.advertisedCloneUri(CANONICAL_ROUTE);
        require(productionUri.equals(advertisedUri),
                "The production listener advertised a different clone URI");
        URI parsed = URI.create(productionUri);
        require(parsed.getScheme().equals(scheme)
                        && parsed.getUserInfo().equals(username)
                        && parsed.getHost().equals(bindHost)
                        && parsed.getPort() == bindPort
                        && parsed.getPath().equals(path)
                        && parsed.getQuery() == null
                        && parsed.getFragment() == null,
                "The production clone URI does not retain the exact endpoint and path");
    }

    void cloneFromAdvertisedUri(String command) throws Exception {
        require("git clone".equals(command), "The external client command is not git clone");
        exactCloneInvocation = List.of(
                "git", "clone", advertisedUri, clientWorkspace.toString());
        require(exactCloneInvocation.stream().noneMatch(this::containsServerPath),
                "The external clone command contains a server path");
        cloneResult = runProcess(
                clientRoot,
                clientEnvironment(true),
                PROCESS_TIMEOUT,
                exactCloneInvocation);
        networkInvocations.add(new ClientInvocation(
                exactCloneInvocation, gitSshCommand, cloneResult.output()));
        String sanitizedTrace = cloneResult.output()
                .replace(
                        runtimeDirectory.toString(),
                        "acceptance-tests/target/req-ssh-svc-008-evidence/runtime");
        Files.writeString(cloneTrace, sanitizedTrace, StandardCharsets.UTF_8);
        Files.setPosixFilePermissions(cloneTrace, OWNER_FILE_PERMISSIONS);
        if (!cloneResult.timedOut()
                && cloneResult.exitCode() == 0
                && Files.isDirectory(clientWorkspace.resolve(".git"), NOFOLLOW_LINKS)) {
            headImmediatelyAfterClone = gitOutput(
                    clientWorkspace, "symbolic-ref", "--short", Constants.HEAD);
        }
        runtimeQueries = productionRuntime.queryEvidence();
    }

    void requireUnforcedCloneInvocation(String forbiddenOption, String branch) throws Exception {
        require("--initial-branch".equals(forbiddenOption)
                        && SERVER_DEFAULT_BRANCH.equals(branch),
                "The scenario selected another branch-selection control");
        require(exactCloneInvocation.equals(List.of(
                        "git", "clone", advertisedUri, clientWorkspace.toString())),
                "The external clone invocation contains an unapproved argument");
        require(exactCloneInvocation.stream().noneMatch(argument ->
                        argument.equals(forbiddenOption)
                                || argument.equals("-b")
                                || argument.equals("--branch")
                                || argument.startsWith("--branch=")
                                || argument.startsWith("--initial-branch=")
                                || argument.equals("-c")
                                || argument.equals("--config")
                                || argument.startsWith("--config=")),
                "The clone invocation masks the remote default branch");
        require(CLIENT_DEFAULT_BRANCH.equals(configuredClientDefaultBranch)
                        && clientConfiguredDefaultBranch().equals(CLIENT_DEFAULT_BRANCH),
                "The client negative-control default branch changed before clone validation");
    }

    void requireExactProtocolV2Negotiation(String environmentPair) throws Exception {
        require(PROTOCOL_ENVIRONMENT_PAIR.equals(environmentPair),
                "The scenario selected another Git protocol environment pair");
        require(PROTOCOL_VERSION_2.equals(
                        clientEnvironment(true).get(
                                GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE))
                        && gitSshCommand.contains("SendEnv=GIT_PROTOCOL")
                        && cloneResult.output().contains(
                                "setting env GIT_PROTOCOL = \"version=2\""),
                "The Git/OpenSSH trace does not prove exact GIT_PROTOCOL=version=2 SendEnv negotiation");
    }

    void captureRestrictedProtocolParameterEvidence(String protocolParameter) throws Exception {
        require(PROTOCOL_VERSION_2.equals(protocolParameter),
                "The scenario selected another UploadPack protocol parameter");
        require(countOccurrences(
                        cloneResult.output(),
                        "setting env GIT_PROTOCOL = \"version=2\"") == 1
                        && !cloneResult.output().contains("setting env LC_")
                        && !cloneResult.output().contains("setting env MALICIOUS"),
                "OpenSSH sent environment content outside the one exact supported pair");
        protocolV2ResponseObserved = cloneResult.output().contains("clone< version 2");
    }

    void requireExternalEmptyClone() throws Exception {
        require(cloneResult != null, "The external clone was not invoked");
        requireSuccess(cloneResult, "external git clone over production SSH");
        require(socketObserved && productionRuntime.isRunning(),
                "The clone was not associated with the observed production socket");
        require(Files.isDirectory(clientWorkspace.resolve(".git"), NOFOLLOW_LINKS),
                "The external Git CLI did not create a clone worktree");
        require(runtimeQueries.pathResolutionQueries() == 1L
                        && runtimeQueries.readPermissionQueries() == 1L,
                "The clone did not cross production route and direct READ admission");
        ProcessResult showRef = runGitLocal(clientWorkspace, "show-ref");
        require(!showRef.timedOut() && showRef.exitCode() == 1 && showRef.output().isBlank(),
                "The empty clone unexpectedly contains a local ref");
        ProcessResult objects = runGitLocal(clientWorkspace, "rev-list", "--all", "--objects");
        requireSuccess(objects, "empty clone object inventory");
        require(objects.output().isBlank(), "The empty clone unexpectedly contains an object");
        require(cloneResult.output().contains("ssh")
                        && cloneResult.output().contains(Integer.toString(bindPort))
                        && cloneResult.output().contains("git@" + bindHost)
                        && cloneResult.output().contains("git-upload-pack")
                        && cloneResult.output().contains("~/" + CANONICAL_ROUTE + ".git"),
                "Git trace does not prove the external OpenSSH upload-pack crossing");
    }

    void requirePublicKeyAuthentication(String principalId) throws Exception {
        require(PRINCIPAL_ID.equals(canonicalUuid(principalId, "principal ID")),
                "The scenario selected another authenticated principal");
        require(strictKnownHostConfigured
                        && gitSshCommand.contains(shellQuote(clientPrivateKey.toString()))
                        && gitSshCommand.contains("IdentitiesOnly=yes")
                        && gitSshCommand.contains("PreferredAuthentications=publickey")
                        && advertisedUri.startsWith("ssh://git@"),
                "The successful clone did not use the exact public-key-only client identity");
        requireExactKeyState();
        QueryObservation directRead = uniqueObservation(QueryKind.DIRECT_READ);
        require(PRINCIPAL_ID.toString().equals(directRead.principalId())
                        && REPOSITORY_ID.toString().equals(directRead.repositoryId()),
                "Production admission did not carry the immutable accepted-key principal");
    }

    void requireExactRestrictedCommand(String request) {
        require(EXPECTED_RAW_COMMAND.equals(request),
                "The scenario selected another restricted SSH request");
        SshGitServiceRequest parsed = SshGitServiceRequest.parseExact(request)
                .orElseThrow(() -> new AssertionError("The exact upload-pack request was rejected"));
        require(parsed.command() == SshGitCommand.UPLOAD_PACK
                        && parsed.repositoryPath().value().equals(CANONICAL_ROUTE),
                "Strict command parsing did not normalize the exact transport-relative path");
        require(cloneResult.output().contains("git-upload-pack")
                        && cloneResult.output().contains("~/" + CANONICAL_ROUTE + ".git")
                        && !cloneResult.output().contains("git-receive-pack"),
                "The external Git trace did not retain only the expected upload-pack request");
        require(runtimeQueries.pathResolutionQueries() == 1L,
                "More than one restricted command reached repository resolution");
    }

    void requireAuthoritativeRouteSnapshot(
            String route,
            String repositoryKind,
            String repositoryState,
            String walStatus,
            String walResultState,
            String repositoryId) throws Exception {
        require(CANONICAL_ROUTE.equals(route)
                        && "VANILLA".equals(repositoryKind)
                        && "READY".equals(repositoryState)
                        && "COMPLETED".equals(walStatus)
                        && "READY".equals(walResultState)
                        && REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId")),
                "The authoritative route assertion selected unexpected facts");
        QueryObservation routeQuery = uniqueObservation(QueryKind.PATH_RESOLUTION);
        RouteSnapshotEvidence snapshot = routeQuery.routeSnapshotEvidence();
        require(routeQuery.canonicalPath().equals(CANONICAL_ROUTE)
                        && routeQuery.repositoryId().equals(REPOSITORY_ID.toString())
                        && routeQuery.queriedTables().equals(ROUTE_QUERY_TABLES)
                        && snapshot != null
                        && snapshot.authoritativeSchemaPresent()
                        && snapshot.creationWalSchemaPresent()
                        && snapshot.authoritativeClaims() == 1L
                        && snapshot.creationWalClaims() == 1L
                        && snapshot.legacyClaims() == 0L
                        && snapshot.legacyProvisioningClaims() == 0L
                        && snapshot.selectedSource() == ResolutionSource.AUTHORITATIVE,
                "The production route snapshot is not the exact authoritative/WAL result");
        requireAuthoritativeRepositoryRow();
        requireExactCompletionWal("COMPLETED", "READY", 1, 2L);
        require(sha256(catalogDatabase()).equals(baselineNamedState.catalogDatabase()),
                "A supposedly query-only route snapshot changed the catalog database file");
    }

    void requireFreshDirectReadAuthorization(String permission) {
        require("REPOSITORY_READ".equals(permission),
                "The scenario selected another direct permission");
        require(runtimeQueries.pathResolutionQueries() == 1L
                        && runtimeQueries.readPermissionQueries() == 1L
                        && runtimeQueries.observations().size() == 2
                        && runtimeQueries.observations().getFirst().kind()
                                == QueryKind.PATH_RESOLUTION
                        && runtimeQueries.observations().get(1).kind() == QueryKind.DIRECT_READ,
                "Fresh direct READ authorization did not follow unique route resolution");
        QueryObservation authorization = uniqueObservation(QueryKind.DIRECT_READ);
        require(PRINCIPAL_ID.toString().equals(authorization.principalId())
                        && REPOSITORY_ID.toString().equals(authorization.repositoryId())
                        && permission.equals(authorization.permission())
                        && authorization.canonicalPath() == null
                        && authorization.queriedTables()
                                .equals(Set.of("current_repository_permission_grant")),
                "The fresh permission query did not use only principal and stable RepositoryId");
    }

    void requireExistingOnlyUploadPack() throws Exception {
        require(snapshotTree(hostedRoot).equals(baselineHostedTree),
                "Upload-pack provisioned, repaired, or mutated hosted storage");
        List<String> rootEntries;
        try (Stream<Path> entries = Files.list(hostedRoot)) {
            rootEntries = entries.map(path -> path.getFileName().toString()).sorted().toList();
        }
        List<String> expectedEntries = List.of(
                        ENCODED_REPOSITORY_DIRECTORY,
                        repositoryDirectoryName(LEGACY_REPOSITORY_ID),
                        ".receive-pack-quarantine")
                .stream()
                .sorted()
                .toList();
        require(rootEntries.equals(expectedEntries),
                "Upload-pack created an unexpected hosted-storage entry");
        requireServerRepositoryShape();
        QueryObservation route = uniqueObservation(QueryKind.PATH_RESOLUTION);
        QueryObservation read = uniqueObservation(QueryKind.DIRECT_READ);
        require(route.repositoryId().equals(REPOSITORY_ID.toString())
                        && read.repositoryId().equals(REPOSITORY_ID.toString())
                        && read.canonicalPath() == null
                        && cloneResult.output().indexOf(dataDirectory.toString()) < 0
                        && cloneResult.output().indexOf(hostedRoot.toString()) < 0,
                "Hosted access used or disclosed a client-supplied server path");
    }

    void captureProtocolV2UnbornAdvertisement(String symbolicRef, String target)
            throws Exception {
        require(Constants.HEAD.equals(symbolicRef)
                        && (Constants.R_HEADS + SERVER_DEFAULT_BRANCH).equals(target),
                "The protocol-v2 unborn assertion selected another symbolic ref");
        String trace = cloneResult.output();
        unbornCapabilityObserved = trace.contains("clone< ls-refs=unborn");
        lsRefsRequestObserved = trace.contains("clone> command=ls-refs");
        unbornRequestObserved = trace.contains("clone> unborn");
        unbornResponseObserved = trace.contains("clone< " + PROTOCOL_UNBORN_RESPONSE);
        require(trace.contains("packet:"),
                "Git packet tracing did not capture the clone protocol exchange");
    }

    void requireRuntimeQueryEvidence(String source) {
        require(ResolutionSource.valueOf(source) == ResolutionSource.AUTHORITATIVE,
                "The scenario selected an unexpected resolution source");
        QueryObservation route = uniqueObservation(QueryKind.PATH_RESOLUTION);
        RouteSnapshotEvidence snapshot = route.routeSnapshotEvidence();
        require(snapshot.selectedSource() == ResolutionSource.AUTHORITATIVE
                        && snapshot.legacySchemaPresent()
                        && snapshot.legacyProvisioningSchemaPresent()
                        && snapshot.legacyRouteProbePerformed()
                        && snapshot.legacyProvisioningRouteProbePerformed()
                        && snapshot.legacyClaims() == 0L
                        && snapshot.legacyProvisioningClaims() == 0L
                        && runtimeQueries.governanceQueries() == 0L
                        && runtimeQueries.observations().stream()
                                .noneMatch(QueryObservation::touchesGovernance)
                        && runtimeQueries.pushAdmissionQueries() == 0L
                        && runtimeQueries.pushPreReceiveQueries() == 0L,
                "Runtime query evidence selected legacy/governance/push behavior");
    }

    void requireLocalSymbolicHead(String symbolicRef, String branch) throws Exception {
        require("HEAD".equals(symbolicRef) && "main".equals(branch),
                "The scenario selected another local symbolic branch");
        String actual = gitOutput(
                clientWorkspace, "symbolic-ref", "--short", Constants.HEAD);
        require(actual.equals(branch),
                "The empty clone selected client-controlled branch " + actual
                        + " instead of server-authoritative main");
    }

    void requireNoPostCloneHeadRewrite(String symbolicRef) throws Exception {
        require(Constants.HEAD.equals(symbolicRef),
                "The no-rewrite assertion selected another symbolic ref");
        String currentHead = gitOutput(
                clientWorkspace, "symbolic-ref", "--short", Constants.HEAD);
        require(SERVER_DEFAULT_BRANCH.equals(headImmediatelyAfterClone)
                        && SERVER_DEFAULT_BRANCH.equals(currentHead),
                "The local symbolic HEAD differs from its immediate post-clone value");
        require(localGitInvocations.stream().allMatch(this::isReadOnlyGitInspection),
                "A post-clone Git invocation could have rewritten local HEAD");
        Path postCheckout = clientWorkspace.resolve(".git/hooks/post-checkout");
        require(!Files.isExecutable(postCheckout)
                        && gitOptionalOutput(clientWorkspace, "config", "--get", "core.hooksPath")
                                .isEmpty(),
                "A hook configuration could have rewritten local HEAD");
    }

    void requireServerAuthoritativeDefaultBranch(
            String branch,
            String negativeControl,
            String symbolicRef) throws Exception {
        require(SERVER_DEFAULT_BRANCH.equals(branch)
                        && "init.defaultBranch=master".equals(negativeControl)
                        && Constants.HEAD.equals(symbolicRef),
                "The authoritative-default-branch assertion selected unexpected facts");
        require(protocolV2ResponseObserved
                        && unbornCapabilityObserved
                        && lsRefsRequestObserved
                        && unbornRequestObserved
                        && unbornResponseObserved,
                "The trace lacks the complete protocol-v2 ls-refs unborn HEAD exchange");
        require(SERVER_DEFAULT_BRANCH.equals(headImmediatelyAfterClone)
                        && SERVER_DEFAULT_BRANCH.equals(gitOutput(
                                clientWorkspace,
                                "symbolic-ref",
                                "--short",
                                Constants.HEAD))
                        && CLIENT_DEFAULT_BRANCH.equals(clientConfiguredDefaultBranch()),
                "The isolated client negative control, protocol response, and local HEAD disagree");
        requireProtocolEnvironmentAdmissionContract();
    }

    void requireExactOrigin(String remote) throws Exception {
        require("origin".equals(remote), "The scenario selected another Git remote");
        require(gitOutput(clientWorkspace, "remote", "get-url", remote)
                        .equals(advertisedUri),
                "The local origin differs from the exact advertised URI");
    }

    void requireUnchangedUnbornServerRepository(String symbolicRef, String target)
            throws Exception {
        require("HEAD".equals(symbolicRef)
                        && (Constants.R_HEADS + "main").equals(target),
                "The server symbolic-ref assertion selected another target");
        requireServerRepositoryShape();
        require(snapshotTree(hostedRoot).equals(baselineHostedTree),
                "The server's unborn repository state changed after clone");
    }

    void requireQuarantineAttemptsUnchanged() throws Exception {
        require(mergedQuarantineBaseline != null
                        && mergedQuarantineBaseline.equals(snapshotTree(hostedQuarantineRoot))
                        && Files.notExists(formerQuarantineRoot, NOFOLLOW_LINKS),
                "The migrated receive-pack quarantine contents changed after clone");
    }

    void requireNamedDurableStateUnchanged() throws Exception {
        require(baselineNamedState.equals(namedStateHashes()),
                "A named authoritative/key/host/hosted durable state hash changed");
        requireAuthoritativeRepositoryRow();
        requireExactCompletionWal("COMPLETED", "READY", 1, 2L);
        requireExactDirectGrantRows();
        requireExactKeyState();
        requireServerRepositoryShape();
        require(fingerprint(hostPublicKey).equals(hostFingerprint),
                "The persistent host-key fingerprint changed");
    }

    void requireNoMutationOrRestrictedSurfaceEscape() throws Exception {
        require(runtimeQueries.pushAdmissionQueries() == 0L
                        && runtimeQueries.pushPreReceiveQueries() == 0L
                        && runtimeQueries.governanceQueries() == 0L,
                "Receive-pack or governance behavior was invoked");
        require(networkInvocations.size() == 1
                        && networkInvocations.getFirst().command().size() >= 2
                        && networkInvocations.getFirst().command().getFirst().equals("git")
                        && networkInvocations.getFirst().command().get(1).equals("clone")
                        && networkInvocations.getFirst().sshCommand().equals(gitSshCommand),
                "A network command outside the exact external clone was invoked");
        require(networkInvocations.getFirst().command().stream()
                                .noneMatch(this::containsServerPath)
                        && !containsServerPath(networkInvocations.getFirst().output())
                        && !Files.exists(
                                clientWorkspace.resolve(".git/objects/info/alternates"),
                                NOFOLLOW_LINKS)
                        && mergedQuarantineBaseline != null
                        && mergedQuarantineBaseline.equals(snapshotTree(hostedQuarantineRoot)),
                "The clone disclosed server storage or changed migrated receive-pack quarantine state");
        closeApplication();
        requireOwnerOnlyTree(dataDirectory);
        finalCompleteDataTree = snapshotCompleteDataTreeWithoutLockMarkers();
        require(finalCompleteDataTree.equals(baselineCompleteDataTree),
                "The complete owner-only installation data tree changed after listener shutdown");
        require(baselineNamedState.equals(namedStateHashes()),
                "SQLite, key, host-key, or hosted-state bytes changed after shutdown");
        try (Stream<Path> paths = Files.walk(dataDirectory)) {
            require(paths.noneMatch(path -> {
                        String name = path.getFileName().toString();
                        return name.endsWith("-journal")
                                || name.endsWith("-wal")
                                || name.endsWith("-shm")
                                || name.equals(".installation.lock.owner");
                    }),
                    "A SQLite journal/WAL or installation owner marker survived shutdown");
        }
        writeRuntimeEvidence();
    }

    void requireExcludedBehaviorRemainsOutside() {
        require(applicationStarts == 1 && applicationClosed,
                "The scenario crossed the process-restart boundary");
        require(networkInvocations.size() == 1
                        && networkInvocations.getFirst().command().get(1).equals("clone")
                        && networkInvocations.getFirst().command().stream()
                                .noneMatch(argument -> argument.equals("push")
                                        || argument.equals("pull")
                                        || argument.equals("fetch")),
                "The scenario crossed its clone-only network boundary");
        require(localGitInvocations.stream().noneMatch(command -> command.contains("push")),
                "A local command crossed the excluded push boundary");
    }

    private Map<String, Object> productionProperties() {
        Map<String, Object> properties = new HashMap<>();
        properties.put("spring.main.banner-mode", "off");
        properties.put("logging.level.root", "OFF");
        properties.put("magrathea.ssh-git.enabled", "true");
        properties.put("magrathea.ssh-git.data-directory", dataDirectory.toString());
        properties.put("magrathea.ssh-git.bind-host", bindHost);
        properties.put("magrathea.ssh-git.bind-port", Integer.toString(bindPort));
        properties.put("magrathea.ssh-git.advertised-host", bindHost);
        properties.put("magrathea.ssh-git.advertised-port", Integer.toString(bindPort));
        properties.put("magrathea.ssh-git.host-key-path", hostPrivateKey.toString());
        properties.put("magrathea.ssh-git.request.thread-cap", "2");
        properties.put("magrathea.ssh-git.request.queue-cap", "16");
        properties.put("magrathea.ssh-git.upload-pack.thread-cap", "2");
        properties.put("magrathea.ssh-git.upload-pack.queue-cap", "8");
        properties.put("magrathea.ssh-git.receive-pack.thread-cap", "1");
        properties.put("magrathea.ssh-git.receive-pack.queue-cap", "4");
        return Map.copyOf(properties);
    }

    private void insertMigratedParent(String jdbcUrl) throws Exception {
        try (Connection connection = DriverManager.getConnection(jdbcUrl)) {
            connection.setAutoCommit(false);
            try (PreparedStatement legacy = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)");
                    PreparedStatement stable = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement reservation = connection.prepareStatement("""
                            INSERT INTO namespace_stable_sibling_reservation(
                                parent_group_id, admitted_name, owner_type, owner_id)
                            VALUES (?, ?, 'GROUP', ?)
                            """)) {
                legacy.setString(1, "engineering");
                legacy.setNull(2, Types.VARCHAR);
                require(legacy.executeUpdate() == 1, "Cannot seed the migrated root group");
                legacy.setString(1, PARENT_ROUTE);
                legacy.setString(2, "engineering");
                require(legacy.executeUpdate() == 1, "Cannot seed the migrated parent group");

                stable.setString(1, ROOT_GROUP_ID.toString());
                stable.setString(2, "engineering");
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, "engineering");
                require(stable.executeUpdate() == 1, "Cannot seed the stable root group");
                stable.setString(1, PARENT_GROUP_ID.toString());
                stable.setString(2, "platform");
                stable.setString(3, ROOT_GROUP_ID.toString());
                stable.setString(4, ROOT_GROUP_ID.toString());
                stable.setString(5, PARENT_ROUTE);
                require(stable.executeUpdate() == 1, "Cannot seed the stable parent group");

                reservation.setString(1, ROOT_GROUP_ID.toString());
                reservation.setString(2, "platform");
                reservation.setString(3, PARENT_GROUP_ID.toString());
                require(reservation.executeUpdate() == 1,
                        "Cannot seed the stable parent reservation");
            }
            connection.commit();
        }
    }

    private void requireExactDirectGrantRows() throws Exception {
        require(count(catalogDatabase(), """
                        SELECT COUNT(*)
                        FROM current_repository_permission_grant
                        WHERE principal_id = '86bbc59a-fdb8-47f7-9254-ece0389a637d'
                          AND repository_id = 'c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9'
                          AND permission IN ('REPOSITORY_READ', 'REPOSITORY_PUSH')
                        """) == 2L
                        && count(catalogDatabase(),
                                "SELECT COUNT(*) FROM current_repository_permission_grant") == 2L,
                "The exact two current direct grants changed");
    }

    private void requireExactKeyState() throws Exception {
        try (Connection connection = openReadOnly(keyDatabase());
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT fingerprint, algorithm, key_bytes, principal, active
                        FROM ssh_public_key
                        ORDER BY fingerprint
                        """)) {
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getString("fingerprint")
                                        .equals(acceptedKeyFingerprint)
                                && result.getString("algorithm").equals("ssh-ed25519")
                                && result.getBytes("key_bytes").length > 0
                                && result.getString("principal")
                                        .equals(PRINCIPAL_ID.toString())
                                && result.getInt("active") == 1
                                && !result.next(),
                        "The accepted active public-key mapping is not exact and unique");
            }
        }
    }

    private void requireServerRepositoryShape() throws Exception {
        Path directory = serverRepositoryDirectory();
        require(Files.isDirectory(directory, NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(directory),
                "The existing hosted Repository directory is unavailable or symbolic");
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(directory.toFile())
                .setBare()
                .build()) {
            var head = repository.exactRef(Constants.HEAD);
            require(repository.isBare()
                            && repository.getConfig().getLong(
                                    "core", null, "repositoryFormatVersion", 0L) == 1L
                            && "reftable".equalsIgnoreCase(repository.getConfig().getString(
                                    "extensions", null, "refStorage"))
                            && head != null
                            && head.isSymbolic()
                            && head.getTarget().getName().equals(Constants.R_HEADS + "main")
                            && repository.getRefDatabase()
                                    .getRefsByPrefix(Constants.R_REFS)
                                    .isEmpty(),
                    "The hosted Repository is not the exact empty reftable/main shape");
        }
        Path objects = directory.resolve(Constants.OBJECTS);
        require(Files.isDirectory(objects, NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(objects),
                "The hosted object database is unavailable or symbolic");
        try (Stream<Path> paths = Files.walk(objects)) {
            require(paths.filter(path -> !path.equals(objects))
                            .noneMatch(path -> Files.isRegularFile(path, NOFOLLOW_LINKS)
                                    || Files.isSymbolicLink(path)),
                    "The hosted Repository contains a tenant object");
        }
    }

    private QueryObservation uniqueObservation(QueryKind kind) {
        require(runtimeQueries != null, "Runtime query evidence was not captured");
        List<QueryObservation> matches = runtimeQueries.observations().stream()
                .filter(observation -> observation.kind() == kind)
                .toList();
        require(matches.size() == 1,
                "Expected one " + kind + " observation but found " + matches.size());
        return matches.getFirst();
    }

    private StateHashes namedStateHashes() throws Exception {
        return new StateHashes(
                sha256(catalogDatabase()),
                sha256(keyDatabase()),
                sha256(dataDirectory.resolve(
                        SqliteLocalAdministratorRepository.DATABASE_FILENAME)),
                sha256(hostPrivateKey),
                sha256(hostPublicKey),
                snapshotTree(hostedRoot).aggregateHash());
    }

    private static void createQuarantineAttempt(
            Path quarantineRoot,
            Path attempt,
            String markerName,
            String markerContents) throws IOException {
        if (!Files.exists(quarantineRoot, NOFOLLOW_LINKS)) {
            Files.createDirectory(quarantineRoot);
        }
        require(Files.isDirectory(quarantineRoot, NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(quarantineRoot),
                "A quarantine fixture root is not a real directory");
        Files.setPosixFilePermissions(quarantineRoot, OWNER_DIRECTORY_PERMISSIONS);
        Files.createDirectory(attempt);
        Files.setPosixFilePermissions(attempt, OWNER_DIRECTORY_PERMISSIONS);
        Path marker = attempt.resolve(markerName);
        Files.writeString(marker, markerContents, StandardCharsets.UTF_8);
        Files.setPosixFilePermissions(marker, OWNER_FILE_PERMISSIONS);
    }

    private TreeSnapshot snapshotTree(Path root) throws Exception {
        List<NodeSnapshot> nodes = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted().toList()) {
                String relative = path.equals(root)
                        ? "."
                        : root.relativize(path).toString().replace('\\', '/');
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, NOFOLLOW_LINKS);
                require(!Files.isSymbolicLink(path),
                        "Snapshot encountered a symbolic link: " + relative);
                if (attributes.isDirectory()) {
                    nodes.add(new NodeSnapshot(
                            relative, "directory", attributes.permissions(), "-"));
                } else if (attributes.isRegularFile()) {
                    nodes.add(new NodeSnapshot(
                            relative, "file", attributes.permissions(), sha256(path)));
                } else {
                    throw new AssertionError("Snapshot encountered an unsafe node: " + relative);
                }
            }
        }
        return new TreeSnapshot(nodes);
    }

    private TreeSnapshot snapshotCompleteDataTreeWithoutLockMarkers() throws Exception {
        TreeSnapshot complete = snapshotTree(dataDirectory);
        return new TreeSnapshot(complete.nodes().stream()
                .filter(node -> !node.relativePath().equals(".installation.lock")
                        && !node.relativePath().equals(".installation.lock.owner"))
                .toList());
    }

    private void writeRuntimeEvidence() throws Exception {
        RouteSnapshotEvidence route = uniqueObservation(QueryKind.PATH_RESOLUTION)
                .routeSnapshotEvidence();
        List<String> lines = List.of(
                "REQ-SSH-SVC-008 production runtime acceptance evidence",
                "status=implemented-and-validated",
                "application.class=" + MagratheaGitApplication.class.getName(),
                "runtime.class=" + ProductionSshGitServer.class.getName(),
                "online.begin.class=" + OnlineVanillaRepositoryCreationUseCase.class.getName(),
                "online.completion.class="
                        + OnlineVanillaRepositoryCompletionUseCase.class.getName(),
                "git.version=" + gitVersion,
                "ssh.version=" + sshVersion,
                "listener.endpoint=" + bindHost + ":" + bindPort,
                "listener.banner=" + sshBanner,
                "clone.uri=" + advertisedUri,
                "clone.request=" + EXPECTED_RAW_COMMAND,
                "clone.trace.path=acceptance-tests/target/req-ssh-svc-008-evidence/runtime-clone-trace.log",
                "clone.trace.sha256=" + sha256(cloneTrace),
                "repository.id=" + REPOSITORY_ID,
                "repository.directory=" + ENCODED_REPOSITORY_DIRECTORY,
                "creation.authorization=exact-current-group-grant",
                "creation.grantless-attempt-denied=" + grantlessCreationDenied,
                "client.default-branch-control=" + configuredClientDefaultBranch,
                "client.head=" + headImmediatelyAfterClone,
                "protocol.environment=" + PROTOCOL_ENVIRONMENT_PAIR,
                "protocol.version-2=" + protocolV2ResponseObserved,
                "protocol.ls-refs-unborn-capability=" + unbornCapabilityObserved,
                "protocol.ls-refs-request=" + lsRefsRequestObserved,
                "protocol.unborn-request=" + unbornRequestObserved,
                "protocol.unborn-response=" + PROTOCOL_UNBORN_RESPONSE,
                "protocol.environment-filtering=" + protocolEnvironmentAdmissionVerified,
                "client.origin=" + advertisedUri,
                "query.path-resolution=" + runtimeQueries.pathResolutionQueries(),
                "query.direct-read=" + runtimeQueries.readPermissionQueries(),
                "query.push-admission=" + runtimeQueries.pushAdmissionQueries(),
                "query.push-pre-receive=" + runtimeQueries.pushPreReceiveQueries(),
                "query.governance=" + runtimeQueries.governanceQueries(),
                "query.resolution-source=" + route.selectedSource(),
                "query.authoritative-claims=" + route.authoritativeClaims(),
                "query.creation-wal-claims=" + route.creationWalClaims(),
                "query.legacy-claims=" + route.legacyClaims(),
                "query.legacy-provisioning-claims=" + route.legacyProvisioningClaims(),
                "query.legacy-identity-probes=" + route.legacyIdentityProbeCount(),
                "query.legacy-provisioning-identity-probes="
                        + route.legacyProvisioningIdentityProbeCount(),
                "state.catalog.before.sha256=" + baselineNamedState.catalogDatabase(),
                "state.catalog.after.sha256=" + namedStateHashes().catalogDatabase(),
                "state.key-database.before.sha256=" + baselineNamedState.keyDatabase(),
                "state.key-database.after.sha256=" + namedStateHashes().keyDatabase(),
                "state.hosted.before.sha256=" + baselineNamedState.hostedTree(),
                "state.hosted.after.sha256=" + namedStateHashes().hostedTree(),
                "state.complete.before.sha256=" + baselineCompleteDataTree.aggregateHash(),
                "state.complete.after.sha256=" + finalCompleteDataTree.aggregateHash(),
                "state.exact-match=true",
                "server.tenant-refs=0",
                "server.tenant-objects=0");
        Files.writeString(
                runtimeReport,
                String.join(System.lineSeparator(), lines) + System.lineSeparator(),
                StandardCharsets.UTF_8);
        Files.setPosixFilePermissions(runtimeReport, OWNER_FILE_PERMISSIONS);
        System.out.println(
                "REQ-SSH-SVC-008 runtime evidence: "
                        + "acceptance-tests/target/req-ssh-svc-008-evidence/runtime-evidence.txt"
                        + " state=" + finalCompleteDataTree.aggregateHash()
                        + " source=" + route.selectedSource());
    }

    private void closeApplication() {
        if (applicationContext == null) {
            return;
        }
        applicationContext.close();
        applicationContext = null;
        productionRuntime = null;
        applicationClosed = true;
    }

    private ProcessResult runGitLocal(Path workingDirectory, String... arguments)
            throws Exception {
        List<String> command = new ArrayList<>();
        command.add("git");
        command.addAll(List.of(arguments));
        localGitInvocations.add(List.copyOf(command));
        return runProcess(
                workingDirectory,
                clientEnvironment(false),
                PROCESS_TIMEOUT,
                command);
    }

    private String gitOutput(Path workingDirectory, String... arguments) throws Exception {
        ProcessResult result = runGitLocal(workingDirectory, arguments);
        requireSuccess(result, "local Git inspection: " + String.join(" ", arguments));
        return result.output().strip();
    }

    private Map<String, String> clientEnvironment(boolean trace) {
        Map<String, String> environment = new HashMap<>();
        environment.put("HOME", clientHome.toString());
        environment.put("XDG_CONFIG_HOME", clientHome.resolve(".config").toString());
        environment.put("GIT_CONFIG_GLOBAL", clientHome.resolve(".gitconfig").toString());
        environment.put("GIT_CONFIG_NOSYSTEM", "1");
        environment.put("GIT_TERMINAL_PROMPT", "0");
        environment.put("GIT_ASKPASS", "/bin/false");
        environment.put("SSH_ASKPASS", "/bin/false");
        environment.put("LC_ALL", "C");
        if (gitSshCommand != null) {
            environment.put("GIT_SSH_COMMAND", gitSshCommand);
        }
        if (trace) {
            environment.put("GIT_TRACE", "1");
            environment.put("GIT_TRACE_PACKET", "1");
            environment.put(
                    GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE,
                    PROTOCOL_VERSION_2);
        }
        return Map.copyOf(environment);
    }

    private String clientConfiguredDefaultBranch() throws Exception {
        ProcessResult configured = runProcess(
                clientRoot,
                clientEnvironment(false),
                PROCESS_TIMEOUT,
                List.of("git", "config", "--global", "--get", "init.defaultBranch"));
        requireSuccess(configured, "isolated client default-branch inspection");
        return configured.output().strip();
    }

    private String gitOptionalOutput(Path workingDirectory, String... arguments)
            throws Exception {
        ProcessResult result = runGitLocal(workingDirectory, arguments);
        require(!result.timedOut() && (result.exitCode() == 0 || result.exitCode() == 1),
                "Optional local Git inspection failed: " + result.output());
        return result.output().strip();
    }

    private boolean isReadOnlyGitInspection(List<String> command) {
        if (command.size() < 2 || !"git".equals(command.getFirst())) {
            return false;
        }
        return switch (command.get(1)) {
            case "show-ref" -> command.equals(List.of("git", "show-ref"));
            case "rev-list" -> command.equals(
                    List.of("git", "rev-list", "--all", "--objects"));
            case "symbolic-ref" -> command.equals(
                    List.of("git", "symbolic-ref", "--short", Constants.HEAD));
            case "config" -> command.equals(
                    List.of("git", "config", "--get", "core.hooksPath"));
            default -> false;
        };
    }

    private void requireProtocolEnvironmentAdmissionContract() throws Exception {
        ProtocolEnvironmentProbe supported = probeProtocolEnvironment(Map.of(
                GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE,
                PROTOCOL_VERSION_2,
                "UNTRUSTED_ENVIRONMENT_CONTENT",
                "must-not-propagate"));
        require(supported.exitCode() == 0
                        && supported.resolutionInvocations() == 1
                        && supported.authorizationInvocations() == 1
                        && supported.protocolRequest() != null
                        && supported.protocolRequest().protocolParameters()
                                .equals(List.of(PROTOCOL_VERSION_2))
                        && isImmutable(supported.protocolRequest().protocolParameters()),
                "The command did not propagate only immutable exact supported parameters");

        ProtocolEnvironmentProbe absent = probeProtocolEnvironment(Map.of(
                "UNTRUSTED_ENVIRONMENT_CONTENT", "must-not-propagate"));
        require(absent.exitCode() == 0
                        && absent.resolutionInvocations() == 1
                        && absent.authorizationInvocations() == 1
                        && absent.protocolRequest() != null
                        && absent.protocolRequest().protocolParameters().isEmpty()
                        && isImmutable(absent.protocolRequest().protocolParameters()),
                "Protocol-parameter absence did not retain the backward-compatible path");

        ProtocolEnvironmentProbe unsupported = probeProtocolEnvironment(Map.of(
                GitProtocolConstants.PROTOCOL_ENVIRONMENT_VARIABLE,
                "version=unsupported",
                "UNTRUSTED_ENVIRONMENT_CONTENT",
                "must-not-propagate"));
        require(unsupported.exitCode() == 1
                        && unsupported.errorOutput().equals(GENERIC_SSH_REJECTION)
                        && unsupported.resolutionInvocations() == 0
                        && unsupported.authorizationInvocations() == 0
                        && unsupported.protocolRequest() == null,
                "Unsupported GIT_PROTOCOL was not rejected generically before delegation");
        protocolEnvironmentAdmissionVerified = true;
    }

    private ProtocolEnvironmentProbe probeProtocolEnvironment(Map<String, String> variables)
            throws Exception {
        AtomicInteger resolutions = new AtomicInteger();
        AtomicInteger authorizations = new AtomicInteger();
        AtomicReference<SshGitProtocolPort.Request> protocolRequest = new AtomicReference<>();
        var resolver = (works.magrathea.git.ssh.transport.application.SshRepositoryResolverPort)
                repositoryPath -> {
                    resolutions.incrementAndGet();
                    return Mono.just(REPOSITORY_ID.toString());
                };
        SshGitServicesAuthorizationPort authorization = new SshGitServicesAuthorizationPort() {
            @Override
            public Mono<Boolean> mayRead(String principalId, String repositoryId) {
                authorizations.incrementAndGet();
                return Mono.just(true);
            }

            @Override
            public Mono<Boolean> mayWrite(String principalId, String repositoryId) {
                authorizations.incrementAndGet();
                return Mono.just(true);
            }
        };
        SshGitProtocolPort protocol = request -> {
            protocolRequest.set(request);
            return Mono.empty();
        };
        var command = new SshGitServicesCommand(
                PRINCIPAL_ID.toString(),
                SshGitServiceRequest.parseExact(EXPECTED_RAW_COMMAND).orElseThrow(),
                new AuthorizeSshGitServiceUseCase(resolver, authorization),
                protocol,
                Schedulers.immediate());
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        AtomicInteger exitCode = new AtomicInteger(Integer.MIN_VALUE);
        CountDownLatch completed = new CountDownLatch(1);
        command.setInputStream(java.io.InputStream.nullInputStream());
        command.setOutputStream(output);
        command.setErrorStream(error);
        command.setExitCallback((value, message, closeImmediately) -> {
            exitCode.set(value);
            completed.countDown();
        });
        StandardEnvironment environment = new StandardEnvironment();
        variables.forEach(environment::set);
        command.start(null, environment);
        require(completed.await(PROCESS_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                "Protocol-environment command probe did not complete");
        return new ProtocolEnvironmentProbe(
                exitCode.get(),
                error.toString(StandardCharsets.UTF_8),
                resolutions.get(),
                authorizations.get(),
                protocolRequest.get());
    }

    private static boolean isImmutable(List<String> parameters) {
        try {
            parameters.add("unsupported");
            return false;
        } catch (UnsupportedOperationException expected) {
            return true;
        }
    }

    private static int countOccurrences(String value, String fragment) {
        int count = 0;
        for (int index = value.indexOf(fragment);
                index >= 0;
                index = value.indexOf(fragment, index + fragment.length())) {
            count++;
        }
        return count;
    }

    private boolean containsServerPath(String value) {
        return value != null
                && (value.contains(dataDirectory.toString())
                        || value.contains(hostedRoot.toString()));
    }

    private Path catalogDatabase() {
        return dataDirectory.resolve("namespace-catalog.sqlite");
    }

    private Path keyDatabase() {
        return dataDirectory.resolve("ssh-public-keys.sqlite");
    }

    private Path serverRepositoryDirectory() {
        return hostedRoot.resolve(ENCODED_REPOSITORY_DIRECTORY);
    }

    private Path legacyRepositoryDirectory() {
        return formerRepositoriesRoot.resolve(repositoryDirectoryName(LEGACY_REPOSITORY_ID));
    }

    private static String repositoryDirectoryName(UUID repositoryId) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8))
                + ".git";
    }

    private static Connection openReadOnly(Path database) throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
        try {
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA busy_timeout = 5000");
                statement.execute("PRAGMA foreign_keys = ON");
                statement.execute("PRAGMA query_only = ON");
            }
            return connection;
        } catch (SQLException failure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    private static long count(Path database, String sql) throws SQLException {
        try (Connection connection = openReadOnly(database)) {
            return count(connection, sql);
        }
    }

    private static long count(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            require(result.next(), "Count query emitted no row");
            long count = result.getLong(1);
            require(!result.wasNull() && !result.next(), "Count query was not singular");
            return count;
        }
    }

    private static String quoteIdentifier(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    private static Map<String, String> oneRow(DataTable table, String subject) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1, "Expected exactly one " + subject + " row");
        return rows.getFirst();
    }

    private static UUID canonicalUuid(String value, String subject) {
        try {
            UUID parsed = UUID.fromString(value);
            require(parsed.toString().equals(value), subject + " is not canonical UUID text");
            return parsed;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a UUID", failure);
        }
    }

    private static String requiredText(String value, String subject) {
        require(value != null && !value.isBlank() && value.equals(value.strip()),
                subject + " must be exact non-blank text");
        return value;
    }

    private static void secureOwnerOnlyTree(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                require(!Files.isSymbolicLink(path),
                        "Owner-only fixture contains a symbolic link");
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, NOFOLLOW_LINKS);
                if (attributes.isDirectory()) {
                    Files.setPosixFilePermissions(path, OWNER_DIRECTORY_PERMISSIONS);
                } else if (attributes.isRegularFile()) {
                    Files.setPosixFilePermissions(path, OWNER_FILE_PERMISSIONS);
                } else {
                    throw new AssertionError("Owner-only fixture contains an unsafe node");
                }
            }
        }
    }

    private static void requireOwnerOnlyTree(Path root) throws IOException {
        PosixFileAttributes rootAttributes = Files.readAttributes(
                root, PosixFileAttributes.class, NOFOLLOW_LINKS);
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.toList()) {
                require(!Files.isSymbolicLink(path),
                        "Installation data contains a symbolic link");
                PosixFileAttributes attributes = Files.readAttributes(
                        path, PosixFileAttributes.class, NOFOLLOW_LINKS);
                require(attributes.owner().equals(rootAttributes.owner()),
                        "Installation data contains mixed ownership");
                Set<PosixFilePermission> expected = attributes.isDirectory()
                        ? OWNER_DIRECTORY_PERMISSIONS
                        : OWNER_FILE_PERMISSIONS;
                require(attributes.permissions().equals(expected),
                        "Installation data is not owner-only: " + path.getFileName());
                require(attributes.isDirectory() || attributes.isRegularFile(),
                        "Installation data contains an unsafe node");
            }
        }
    }

    private static ProcessResult runProcess(
            Path workingDirectory,
            Map<String, String> environment,
            Duration timeout,
            List<String> command) throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(workingDirectory.toFile());
        builder.redirectErrorStream(true);
        Map<String, String> processEnvironment = builder.environment();
        for (String unsafe : List.copyOf(processEnvironment.keySet())) {
            if (Set.of(
                            "GIT_DIR",
                            "GIT_WORK_TREE",
                            "GIT_OBJECT_DIRECTORY",
                            "GIT_ALTERNATE_OBJECT_DIRECTORIES",
                            "GIT_COMMON_DIR",
                            "GIT_SSH",
                            "GIT_SSH_VARIANT",
                            "GIT_CONFIG_PARAMETERS",
                            "GIT_CONFIG_COUNT")
                    .contains(unsafe)
                    || unsafe.startsWith("GIT_CONFIG_KEY_")
                    || unsafe.startsWith("GIT_CONFIG_VALUE_")) {
                processEnvironment.remove(unsafe);
            }
        }
        processEnvironment.putAll(environment);
        Process process = builder.start();
        boolean completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
        if (!completed) {
            process.destroyForcibly();
            process.waitFor();
        }
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new ProcessResult(completed ? process.exitValue() : 124, output, !completed);
    }

    private static String fingerprint(Path keyFile) throws Exception {
        ProcessResult result = runProcess(
                keyFile.getParent(),
                Map.of(),
                PROCESS_TIMEOUT,
                List.of("ssh-keygen", "-l", "-E", "sha256", "-f", keyFile.toString()));
        requireSuccess(result, "OpenSSH SHA-256 fingerprint");
        return Arrays.stream(result.output().strip().split("\\s+"))
                .filter(token -> token.startsWith("SHA256:"))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "ssh-keygen did not report a SHA-256 fingerprint"));
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) {
                    digest.update(buffer, 0, read);
                }
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static void requireSuccess(ProcessResult result, String operation) {
        require(!result.timedOut() && result.exitCode() == 0,
                operation + " failed (exit=" + result.exitCode() + "): " + result.output());
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void deleteRecursively(Path root) throws IOException {
        if (!Files.exists(root, NOFOLLOW_LINKS)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    @Override
    public void close() throws Exception {
        Throwable failure = null;
        if (applicationContext != null) {
            try {
                closeApplication();
            } catch (Throwable closeFailure) {
                failure = closeFailure;
            }
        }
        try {
            deleteRecursively(runtimeDirectory);
        } catch (Throwable cleanupFailure) {
            if (failure == null) {
                failure = cleanupFailure;
            } else {
                failure.addSuppressed(cleanupFailure);
            }
        }
        if (failure instanceof Exception exception) {
            throw exception;
        }
        if (failure instanceof Error error) {
            throw error;
        }
    }

    private record RepositoryFacts(
            UUID principalId,
            UUID repositoryId,
            UUID parentGroupId,
            String repositoryName,
            String canonicalRoute,
            RepositoryKind repositoryKind,
            RepositoryState repositoryState) {
    }

    private record ProcessResult(int exitCode, String output, boolean timedOut) {
    }

    private record ProtocolEnvironmentProbe(
            int exitCode,
            String errorOutput,
            int resolutionInvocations,
            int authorizationInvocations,
            SshGitProtocolPort.Request protocolRequest) {
    }

    private record ClientInvocation(
            List<String> command,
            String sshCommand,
            String output) {
    }

    private record StateHashes(
            String catalogDatabase,
            String keyDatabase,
            String identityDatabase,
            String hostPrivateKey,
            String hostPublicKey,
            String hostedTree) {
    }

    private record NodeSnapshot(
            String relativePath,
            String type,
            Set<PosixFilePermission> permissions,
            String contentHash) {

        private NodeSnapshot {
            permissions = Set.copyOf(permissions);
        }

        private String canonicalLine() {
            List<String> modes = permissions.stream().map(Enum::name).sorted().toList();
            return relativePath + "|" + type + "|" + String.join(",", modes) + "|" + contentHash;
        }
    }

    private record TreeSnapshot(List<NodeSnapshot> nodes) {

        private TreeSnapshot {
            nodes = List.copyOf(nodes);
        }

        private String aggregateHash() {
            return sha256(nodes.stream()
                    .map(NodeSnapshot::canonicalLine)
                    .reduce("", (left, right) -> left + right + "\n"));
        }
    }
}
