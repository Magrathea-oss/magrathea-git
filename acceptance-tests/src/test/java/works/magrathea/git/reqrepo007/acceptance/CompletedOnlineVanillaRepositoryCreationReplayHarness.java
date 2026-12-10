package works.magrathea.git.reqrepo007.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import works.magrathea.git.bootstrap.LocalGroupCatalogAuthorizationPort;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Facts;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Fingerprint;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort;

/** Real SQLite and JGit acceptance harness for REQ-REPO-007 completed-result replay. */
final class CompletedOnlineVanillaRepositoryCreationReplayHarness implements AutoCloseable {

    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000007");
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final List<String> EXPECTED_REPEATED_EFFECTS = List.of(
            "RepositoryId allocation",
            "SQLite insert, update, or delete",
            "Identity-and-Access grant write",
            "JGit or hosted-repository provisioning call",
            "hosted-repository readiness call",
            "Repository Governance call or write",
            "legacy catalog_repository, route-keyed namespace_sibling_reservation, or vanilla_repository_provisioning write",
            "duplicate aggregate, reservation, WAL, grant, hosted-repository, governance, or legacy effect");

    private Path temporaryDirectory;
    private Path catalogDatabase;
    private Path identityDatabase;
    private Path hostedRoot;
    private String directJdbcUrl;
    private String parentRoute;
    private GroupId parentGroupId;
    private UUID idempotencyKey;
    private UUID principalId;
    private UUID repositoryId;
    private RepositoryName repositoryName;
    private String canonicalRoute;
    private String requestFingerprint;
    private OnlineVanillaRepositoryCreationCommand command;

    private RecordingSqliteDriver recordingDriver;
    private SqliteNamespaceCatalogAdapter catalogSchema;
    private SqliteLocalCredentialExchangeRepository originalPrincipalRepository;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction originalBeginTransaction;
    private JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint originalFingerprint;
    private OnlineVanillaRepositoryCreationUseCase originalCreationUseCase;
    private SqliteOnlineVanillaRepositoryCompletionTransaction completionTransaction;
    private LocalBareHostedRepositoryProvisioningAdapter hostedRepositories;

    private SqliteLocalCredentialExchangeRepository freshPrincipalRepository;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction freshBeginTransaction;
    private JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint freshFingerprint;
    private OnlineVanillaRepositoryCreationUseCase freshCreationUseCase;

    private int originalBeginIdentity;
    private int originalFingerprintIdentity;
    private int originalUseCaseIdentity;
    private int freshBeginIdentity;
    private int freshFingerprintIdentity;
    private int freshUseCaseIdentity;
    private boolean originalsDiscarded;
    private boolean freshInstancesReconstructed;

    private final AtomicInteger repositoryIdAllocations = new AtomicInteger();
    private final AtomicInteger hostedReadinessCalls = new AtomicInteger();
    private final List<AuthorizationCall> replayAuthorizationCalls = new ArrayList<>();
    private final List<FingerprintCall> replayFingerprintCalls = new ArrayList<>();
    private OnlineVanillaRepositoryCreationUseCase.Result replayResult;
    private JdbcRecording replayRecording;
    private int replayEmissions;
    private boolean snapshotCommittedAtEmission;
    private int allocationsBeforeReplay;
    private int hostedCallsBeforeReplay;
    private DatabaseSnapshot catalogBeforeReplay;
    private DatabaseSnapshot identityBeforeReplay;
    private HostedSnapshot hostedBeforeReplay;
    private TargetCounts countsBeforeReplay;

    void createCatalog(String rawParentGroupId, String route) throws Exception {
        parentGroupId = GroupId.of(canonicalUuid(rawParentGroupId, "stable parent GroupId"));
        parentRoute = requireText(route, "canonical parent route");
        List<String> routeSegments = List.of(parentRoute.split("/", -1));
        require(routeSegments.size() == 2 && routeSegments.stream().noneMatch(String::isBlank),
                "The REQ-REPO-007 parent route must have two canonical segments");

        temporaryDirectory = Files.createTempDirectory("req-repo-007-");
        catalogDatabase = temporaryDirectory.resolve("catalog.sqlite");
        identityDatabase = temporaryDirectory.resolve(
                SqliteLocalAdministratorRepository.DATABASE_FILENAME);
        hostedRoot = temporaryDirectory.resolve("hosted");
        directJdbcUrl = "jdbc:sqlite:" + catalogDatabase;
        recordingDriver = RecordingSqliteDriver.register(directJdbcUrl);
        catalogSchema = new SqliteNamespaceCatalogAdapter(directJdbcUrl, THREAD_CAP, QUEUE_CAP);
        catalogSchema.initialize().block(TIMEOUT);
        insertStableParent(routeSegments);
    }

    void completeWithRealProductionFlow(DataTable table) throws Exception {
        Map<String, String> facts = table.asMap(String.class, String.class);
        require("CREATE_VANILLA_REPOSITORY".equals(fact(facts, "operation")),
                "Unexpected retained WAL operation");
        idempotencyKey = canonicalUuid(
                fact(facts, "canonical idempotency key"), "idempotency key");
        require("1".equals(fact(facts, "contract version")),
                "Unexpected retained contract version");
        requestFingerprint = fact(facts, "request fingerprint");
        require(requestFingerprint.matches("sha256:[0-9a-f]{64}"),
                "Invalid retained request fingerprint");
        principalId = canonicalUuid(fact(facts, "principal ID"), "principal ID");
        require(parentGroupId.equals(GroupId.of(canonicalUuid(
                        fact(facts, "stable parent GroupId"), "retained parent GroupId"))),
                "The retained parent GroupId differs from the catalog fixture");
        repositoryName = new RepositoryName(fact(facts, "exact RepositoryName"));
        require("VANILLA".equals(fact(facts, "RepositoryKind")),
                "Unexpected retained RepositoryKind");
        repositoryId = canonicalUuid(
                fact(facts, "result RepositoryId"), "result RepositoryId");
        canonicalRoute = fact(facts, "result canonical route");
        require(canonicalRoute.equals(parentRoute + "/" + repositoryName.value()),
                "The retained canonical route is not derived from current stable-parent facts");
        require("COMPLETED".equals(fact(facts, "WAL status"))
                        && "READY".equals(fact(facts, "result RepositoryState"))
                        && "2".equals(fact(facts, "monotonic revision")),
                "The retained result is not COMPLETED/READY revision 2");

        try (SqliteLocalAdministratorRepository initializer =
                new SqliteLocalAdministratorRepository(
                        temporaryDirectory, THREAD_CAP, QUEUE_CAP)) {
            initializer.initialize(new LocalAdministratorRecord(
                            principalId, "local-admin", LOCAL_ADMIN_CREDENTIAL_PHC))
                    .block(TIMEOUT);
        }
        originalPrincipalRepository = new SqliteLocalCredentialExchangeRepository(
                temporaryDirectory, THREAD_CAP, QUEUE_CAP);
        GroupCatalogAuthorizationPort authorization =
                new LocalGroupCatalogAuthorizationPort(originalPrincipalRepository);
        command = new OnlineVanillaRepositoryCreationCommand(
                idempotencyKey, principalId, parentGroupId, repositoryName);

        originalBeginTransaction = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                directJdbcUrl, THREAD_CAP, QUEUE_CAP, this::allocateExpectedRepositoryId);
        originalBeginTransaction.initialize().block(TIMEOUT);
        originalFingerprint =
                new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint();
        originalCreationUseCase = new OnlineVanillaRepositoryCreationUseCase(
                authorization, originalFingerprint, originalBeginTransaction);
        originalBeginIdentity = System.identityHashCode(originalBeginTransaction);
        originalFingerprintIdentity = System.identityHashCode(originalFingerprint);
        originalUseCaseIdentity = System.identityHashCode(originalCreationUseCase);

        OnlineVanillaRepositoryCreationUseCase.Result started =
                originalCreationUseCase.execute(command).block(TIMEOUT);
        require(started != null
                        && started.outcome()
                                == OnlineVanillaRepositoryCreationUseCase.Outcome.STARTED
                        && started.repositoryId().value().equals(repositoryId)
                        && started.parentGroupId().equals(parentGroupId)
                        && started.repositoryName().equals(repositoryName)
                        && started.repositoryKind() == RepositoryKind.VANILLA
                        && started.repositoryState() == RepositoryState.RECOVERY_REQUIRED
                        && started.canonicalRoute().equals(canonicalRoute),
                "The real REQ-SQLITE-011 begin did not emit the frozen recovery result");
        require(repositoryIdAllocations.get() == 1,
                "REQ-SQLITE-011 did not allocate exactly the retained RepositoryId");
        require(readCreationSnapshot().wal().requestFingerprint().equals(requestFingerprint),
                "The real fingerprint adapter did not persist the retained fingerprint");

        completionTransaction = new SqliteOnlineVanillaRepositoryCompletionTransaction(
                directJdbcUrl, THREAD_CAP, QUEUE_CAP);
        completionTransaction.initialize().block(TIMEOUT);
        hostedRepositories = new LocalBareHostedRepositoryProvisioningAdapter(
                hostedRoot, THREAD_CAP, QUEUE_CAP);
        var productionGitAcl = new LocalHostedRepositoryReadinessAcl(hostedRepositories);
        OnlineVanillaHostedRepositoryReadinessPort recordedGitAcl = stableRepositoryId -> {
            hostedReadinessCalls.incrementAndGet();
            return productionGitAcl.provisionAndVerifyEmpty(stableRepositoryId);
        };
        var completionUseCase = new OnlineVanillaRepositoryCompletionUseCase(
                authorization,
                completionTransaction,
                recordedGitAcl,
                completionTransaction);
        OnlineVanillaRepositoryCompletionUseCase.Result completed = completionUseCase
                .execute(new OnlineVanillaRepositoryCompletionCommand(idempotencyKey))
                .block(TIMEOUT);
        require(completed != null
                        && completed.outcome()
                                == OnlineVanillaRepositoryCompletionUseCase.Outcome.READY
                        && completed.repositoryId().value().equals(repositoryId)
                        && completed.parentGroupId().equals(parentGroupId)
                        && completed.repositoryName().equals(repositoryName)
                        && completed.repositoryKind() == RepositoryKind.VANILLA
                        && completed.repositoryState() == RepositoryState.READY
                        && completed.canonicalRoute().equals(canonicalRoute),
                "The real REQ-REPO-005 flow did not emit the completed READY result");
        require(hostedReadinessCalls.get() == 1,
                "REQ-REPO-005 did not perform exactly one real hosted readiness collaboration");
    }

    void requireMatchingCompletedState(DataTable table) throws SQLException {
        List<String> records = table.asMaps(String.class, String.class).stream()
                .map(row -> fact(row, "durable record"))
                .toList();
        require(records.equals(List.of(
                        "READY Repository aggregate",
                        "immutable stable sibling reservation")),
                "The completed-state declaration differs");
        CreationSnapshot snapshot = readCreationSnapshot();
        require(snapshot.aggregate().equals(new AggregateSnapshot(
                                repositoryId.toString(),
                                parentGroupId.value().toString(),
                                repositoryName.value(),
                                "VANILLA",
                                "READY"))
                        && snapshot.reservation().equals(new ReservationSnapshot(
                                parentGroupId.value().toString(),
                                repositoryName.value(),
                                "REPOSITORY",
                                repositoryId.toString()))
                        && snapshot.grants().equals(List.of(
                                new GrantRow(principalId.toString(), "REPOSITORY_PUSH"),
                                new GrantRow(principalId.toString(), "REPOSITORY_READ")))
                        && snapshot.wal().matchesCompleted(
                                idempotencyKey,
                                requestFingerprint,
                                principalId,
                                parentGroupId,
                                repositoryName,
                                repositoryId,
                                canonicalRoute),
                "The catalog does not contain the exact REQ-REPO-005 completed state");
    }

    void requireCurrentAuthorization(String rawPrincipalId, String capability) {
        require(principalId.equals(canonicalUuid(rawPrincipalId, "principal ID"))
                        && "CREATE_REPOSITORY".equals(capability),
                "The current authorization declaration differs");
        Set<String> capabilities = new LocalGroupCatalogAuthorizationPort(
                        originalPrincipalRepository)
                .resolveCurrentPrincipalCapabilities(principalId.toString(), parentGroupId)
                .block(TIMEOUT);
        require(capabilities != null && capabilities.contains(capability),
                "Current Identity and Access state does not authorize creation");
    }

    void revokePushGrant(
            String rawPrincipalId,
            String rawRepositoryId,
            String completionRead,
            String completionPush,
            String retainedRead,
            String revokedPush) throws SQLException {
        require(principalId.equals(canonicalUuid(rawPrincipalId, "principal ID"))
                        && repositoryId.equals(canonicalUuid(
                                rawRepositoryId, "RepositoryId"))
                        && "REPOSITORY_READ".equals(completionRead)
                        && "REPOSITORY_PUSH".equals(completionPush)
                        && completionRead.equals(retainedRead)
                        && completionPush.equals(revokedPush),
                "The current-grant mutation declaration differs");
        try (Connection connection = openCatalog();
                PreparedStatement statement = connection.prepareStatement("""
                        DELETE FROM current_repository_permission_grant
                        WHERE principal_id = ? AND repository_id = ?
                          AND permission = 'REPOSITORY_PUSH'
                        """)) {
            statement.setString(1, principalId.toString());
            statement.setString(2, repositoryId.toString());
            require(statement.executeUpdate() == 1,
                    "The completion-time PUSH grant was not revoked exactly once");
        }
        requireExactCurrentReadOnlyGrant();
    }

    void requireRealHostedRepository(String declaredDirectory) throws Exception {
        String derived = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8))
                + ".git";
        require(derived.equals(declaredDirectory),
                "The declared hosted address is not the UUID-derived address");
        Path repositoryPath = hostedRoot.resolve(derived).normalize();
        require(repositoryPath.getParent().equals(hostedRoot)
                        && Files.isDirectory(repositoryPath, LinkOption.NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(repositoryPath),
                "The real UUID-addressed hosted repository is absent or unsafe");
        try (Repository repository = new FileRepositoryBuilder()
                .setGitDir(repositoryPath.toFile())
                .setBare()
                .build()) {
            var head = repository.exactRef(Constants.HEAD);
            require(repository.isBare()
                            && repository.getConfig().getLong(
                                            "core", null, "repositoryFormatVersion", 0L)
                                    == 1L
                            && "reftable".equals(repository.getConfig().getString(
                                    "extensions", null, "refStorage"))
                            && head != null
                            && head.isSymbolic()
                            && "refs/heads/main".equals(head.getTarget().getName())
                            && repository.getRefDatabase()
                                    .getRefsByPrefix(Constants.R_REFS)
                                    .isEmpty(),
                    "The retained JGit repository is not the REQ-REPO-005 verified shape");
        }
    }

    void discardOriginalCreationObjects() {
        require(originalCreationUseCase != null
                        && originalFingerprint != null
                        && originalBeginTransaction != null,
                "The original creation objects are already absent");
        originalBeginTransaction.close();
        originalBeginTransaction = null;
        originalFingerprint = null;
        originalCreationUseCase = null;
        if (completionTransaction != null) {
            completionTransaction.close();
            completionTransaction = null;
        }
        if (hostedRepositories != null) {
            hostedRepositories.close();
            hostedRepositories = null;
        }
        if (originalPrincipalRepository != null) {
            originalPrincipalRepository.close();
            originalPrincipalRepository = null;
        }
        if (catalogSchema != null) {
            catalogSchema.close();
            catalogSchema = null;
        }
        originalsDiscarded = true;
    }

    void reconstructFreshCreationObjects() {
        require(originalsDiscarded
                        && originalBeginTransaction == null
                        && originalFingerprint == null
                        && originalCreationUseCase == null
                        && Files.isRegularFile(catalogDatabase),
                "Original creation objects or the retained SQLite file are unavailable");
        freshPrincipalRepository = new SqliteLocalCredentialExchangeRepository(
                temporaryDirectory, THREAD_CAP, QUEUE_CAP);
        GroupCatalogAuthorizationPort productionAuthorization =
                new LocalGroupCatalogAuthorizationPort(freshPrincipalRepository);
        GroupCatalogAuthorizationPort recordedAuthorization = (currentPrincipal, currentParent) -> {
            recordingDriver.recordExternal(JdbcOperationKind.AUTHORIZATION);
            replayAuthorizationCalls.add(new AuthorizationCall(currentPrincipal, currentParent));
            return productionAuthorization
                    .resolveCurrentPrincipalCapabilities(currentPrincipal, currentParent)
                    .doOnNext(ignored -> recordingDriver.recordExternal(
                            JdbcOperationKind.AUTHORIZATION_RESOLVED));
        };

        freshBeginTransaction = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                recordingDriver.recordingUrl(),
                THREAD_CAP,
                QUEUE_CAP,
                this::allocateUnexpectedRepositoryId);
        freshBeginTransaction.initialize().block(TIMEOUT);
        freshFingerprint =
                new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint();
        OnlineVanillaRepositoryCreationFingerprintPort recordedFingerprint = facts ->
                freshFingerprint.fingerprint(facts).doOnNext(fingerprint -> {
                    recordingDriver.recordExternal(JdbcOperationKind.FINGERPRINT);
                    replayFingerprintCalls.add(new FingerprintCall(
                            facts,
                            fingerprint,
                            System.identityHashCode(freshFingerprint)));
                });
        freshCreationUseCase = new OnlineVanillaRepositoryCreationUseCase(
                recordedAuthorization, recordedFingerprint, freshBeginTransaction);
        freshBeginIdentity = System.identityHashCode(freshBeginTransaction);
        freshFingerprintIdentity = System.identityHashCode(freshFingerprint);
        freshUseCaseIdentity = System.identityHashCode(freshCreationUseCase);
        require(freshBeginIdentity != originalBeginIdentity
                        && freshFingerprintIdentity != originalFingerprintIdentity
                        && freshUseCaseIdentity != originalUseCaseIdentity,
                "The reconstructed creation collaborators are not fresh instances");
        recordingDriver.reset();
        freshInstancesReconstructed = true;
    }

    void replayCompletedResult(DataTable table) throws Exception {
        require(freshInstancesReconstructed,
                "Completed replay requires fresh production creation objects");
        Map<String, String> row = onlyRow(table, "replayed creation command");
        OnlineVanillaRepositoryCreationCommand supplied =
                new OnlineVanillaRepositoryCreationCommand(
                        canonicalUuid(
                                fact(row, "canonical UUID idempotency key"),
                                "idempotency key"),
                        canonicalUuid(fact(row, "exact principal ID"), "principal ID"),
                        GroupId.of(canonicalUuid(
                                fact(row, "stable parent GroupId"), "parent GroupId")),
                        new RepositoryName(fact(row, "exact RepositoryName")));
        require("VANILLA".equals(fact(row, "RepositoryKind"))
                        && supplied.equals(command),
                "The replay command differs from the completed request");

        catalogBeforeReplay = snapshotDatabase(catalogDatabase);
        identityBeforeReplay = snapshotDatabase(identityDatabase);
        hostedBeforeReplay = snapshotHostedStorage();
        countsBeforeReplay = readTargetCounts();
        allocationsBeforeReplay = repositoryIdAllocations.get();
        hostedCallsBeforeReplay = hostedReadinessCalls.get();
        replayAuthorizationCalls.clear();
        replayFingerprintCalls.clear();
        replayEmissions = 0;
        recordingDriver.reset();

        replayResult = freshCreationUseCase.execute(supplied)
                .doOnNext(result -> {
                    replayEmissions++;
                    snapshotCommittedAtEmission = recordingDriver.commitCount() == 1;
                    recordingDriver.recordExternal(JdbcOperationKind.EMISSION);
                })
                .block(TIMEOUT);
        replayRecording = recordingDriver.snapshot();
    }

    void requireAuthorizationBeforeReplay(String capability, String rawParentGroupId) {
        require("CREATE_REPOSITORY".equals(capability)
                        && parentGroupId.equals(GroupId.of(canonicalUuid(
                                rawParentGroupId, "parent GroupId")))
                        && replayAuthorizationCalls.equals(List.of(
                                new AuthorizationCall(
                                        principalId.toString(), parentGroupId))),
                "Completed replay did not perform the exact current authorization");
        require(replayRecording.firstIndex(JdbcOperationKind.AUTHORIZATION)
                                < replayRecording.firstIndex(
                                        JdbcOperationKind.AUTHORIZATION_RESOLVED)
                        && replayRecording.firstIndex(
                                        JdbcOperationKind.AUTHORIZATION_RESOLVED)
                                < replayRecording.firstIndex(JdbcOperationKind.FINGERPRINT)
                        && replayRecording.firstIndex(JdbcOperationKind.FINGERPRINT)
                                < replayRecording.firstIndex(
                                        JdbcOperationKind.TRANSACTION_BEGIN),
                "Current authorization did not resolve before fingerprint and replay decision");
    }

    void requireFreshFingerprint(String expectedFingerprint) {
        require(requestFingerprint.equals(expectedFingerprint)
                        && replayFingerprintCalls.size() == 1,
                "Completed replay did not recompute exactly one retained fingerprint");
        FingerprintCall call = replayFingerprintCalls.getFirst();
        require(call.adapterIdentity() == freshFingerprintIdentity
                        && call.facts().operation()
                                == OnlineVanillaRepositoryCreationFingerprintPort.Operation
                                        .CREATE_VANILLA_REPOSITORY
                        && call.facts().contractVersion() == 1
                        && call.facts().principalId().equals(principalId)
                        && call.facts().parentGroupId().equals(parentGroupId)
                        && call.facts().repositoryName().equals(repositoryName)
                        && call.facts().repositoryKind() == RepositoryKind.VANILLA
                        && call.fingerprint().contractVersion() == 1
                        && call.fingerprint().value().equals(expectedFingerprint),
                "The fresh production fingerprint adapter did not reproduce contract version 1");
    }

    void requireOneReadOnlyCompletedSnapshot(DataTable table) throws SQLException {
        List<String> subjects = table.asMaps(String.class, String.class).stream()
                .map(row -> fact(row, "durable evidence"))
                .toList();
        require(subjects.equals(List.of(
                        "retained WAL request",
                        "retained WAL completed result",
                        "READY Repository aggregate",
                        "immutable stable sibling reservation")),
                "The completed replay evidence declaration differs");
        require(replayRecording.connectionCount() == 1
                        && replayRecording.transactionsBegun() == 1
                        && replayRecording.commits() == 1
                        && replayRecording.rollbacks() == 0
                        && replayRecording.readsTable("vanilla_repository_creation_wal")
                        && replayRecording.readsTable("namespace_group_catalog")
                        && replayRecording.readsTable("namespace_repository_catalog")
                        && replayRecording.readsTable(
                                "namespace_stable_sibling_reservation")
                        && replayRecording.firstIndex(
                                        JdbcOperationKind.TRANSACTION_BEGIN)
                                < replayRecording.firstReadIndex()
                        && replayRecording.lastReadIndex()
                                < replayRecording.firstIndex(JdbcOperationKind.COMMIT),
                "Completed replay did not validate through one coherent SQLite snapshot");
        require(readCreationSnapshot().matchesReadyCompleted(
                        idempotencyKey,
                        requestFingerprint,
                        principalId,
                        parentGroupId,
                        repositoryName,
                        repositoryId,
                        canonicalRoute),
                "The completed state no longer matches the replay result");
    }

    void requireNoCurrentGrantRead() {
        require(!replayRecording.readsTable("current_repository_permission_grant"),
                "Completed replay read mutable current Repository grants");
    }

    void requireOneReplayedReadyResult(DataTable table) {
        Map<String, String> expected = onlyRow(table, "completed replay result");
        require(replayResult != null
                        && replayEmissions == 1
                        && snapshotCommittedAtEmission
                        && replayRecording.firstIndex(JdbcOperationKind.COMMIT)
                                < replayRecording.firstIndex(JdbcOperationKind.EMISSION)
                        && "REPLAYED".equals(fact(expected, "outcome"))
                        && replayResult.outcome()
                                == OnlineVanillaRepositoryCreationUseCase.Outcome.REPLAYED
                        && replayResult.repositoryId().value().toString()
                                .equals(fact(expected, "RepositoryId"))
                        && replayResult.parentGroupId().value().toString()
                                .equals(fact(expected, "parent GroupId"))
                        && replayResult.repositoryName().value()
                                .equals(fact(expected, "exact RepositoryName"))
                        && replayResult.repositoryKind().name()
                                .equals(fact(expected, "RepositoryKind"))
                        && replayResult.repositoryState().name()
                                .equals(fact(expected, "RepositoryState"))
                        && replayResult.canonicalRoute()
                                .equals(fact(expected, "canonical route")),
                "The singular replayed READY result differs from the retained exact result");
    }

    void requireCurrentGrantsUnchanged(
            String rawPrincipalId,
            String rawRepositoryId,
            String retainedPermission,
            String absentPermission) throws SQLException {
        require(principalId.equals(canonicalUuid(rawPrincipalId, "principal ID"))
                        && repositoryId.equals(canonicalUuid(
                                rawRepositoryId, "RepositoryId"))
                        && "REPOSITORY_READ".equals(retainedPermission)
                        && "REPOSITORY_PUSH".equals(absentPermission),
                "The post-replay current-grant declaration differs");
        requireExactCurrentReadOnlyGrant();
    }

    void requireZeroRepeatedEffects(DataTable table) throws Exception {
        List<String> effects = table.asMaps(String.class, String.class).stream()
                .map(row -> fact(row, "repeated effect"))
                .toList();
        require(effects.equals(EXPECTED_REPEATED_EFFECTS),
                "The repeated-effect exclusion matrix differs");
        require(repositoryIdAllocations.get() == allocationsBeforeReplay,
                "Completed replay allocated another RepositoryId");
        require(replayRecording.dml().isEmpty(),
                "Completed replay executed SQLite DML");
        require(hostedReadinessCalls.get() == hostedCallsBeforeReplay
                        && hostedBeforeReplay.equals(snapshotHostedStorage()),
                "Completed replay invoked or changed hosted Git/readiness");
        require(countsBeforeReplay.equals(readTargetCounts()),
                "Completed replay created a duplicate durable effect");
        List<? extends Class<?>> collaborators = Stream.of(
                        OnlineVanillaRepositoryCreationUseCase.class.getDeclaredFields())
                .filter(field -> !java.lang.reflect.Modifier.isStatic(field.getModifiers()))
                .map(field -> field.getType())
                .toList();
        require(collaborators.equals(List.of(
                        GroupCatalogAuthorizationPort.class,
                        OnlineVanillaRepositoryCreationFingerprintPort.class,
                        OnlineVanillaRepositoryCreationBeginPort.class)),
                "The creation process acquired a Git, readiness, governance, or legacy port");
    }

    void requireAllDurableLogicalStateUnchanged() throws Exception {
        require(catalogBeforeReplay.equals(snapshotDatabase(catalogDatabase))
                        && identityBeforeReplay.equals(snapshotDatabase(identityDatabase))
                        && hostedBeforeReplay.equals(snapshotHostedStorage())
                        && countsBeforeReplay.equals(readTargetCounts()),
                "Durable logical state or counts changed during completed replay");
    }

    void requireLaterRequirementsExcluded() {
        List<String> resultComponents = Stream.of(
                        OnlineVanillaRepositoryCreationUseCase.Result.class
                                .getRecordComponents())
                .map(component -> component.getName())
                .toList();
        require(resultComponents.equals(List.of(
                        "outcome",
                        "repositoryId",
                        "parentGroupId",
                        "repositoryName",
                        "repositoryKind",
                        "repositoryState",
                        "canonicalRoute")),
                "Completed replay inferred a later endpoint, restart, or reconciliation result");
        String names = String.join(" ", resultComponents).toLowerCase();
        for (String excluded : List.of("endpoint", "restart", "reconciliation")) {
            require(!names.contains(excluded),
                    "Completed replay inferred later requirement " + excluded);
        }
    }

    private UUID allocateExpectedRepositoryId() {
        repositoryIdAllocations.incrementAndGet();
        return repositoryId;
    }

    private UUID allocateUnexpectedRepositoryId() {
        recordingDriver.recordExternal(JdbcOperationKind.ALLOCATION);
        repositoryIdAllocations.incrementAndGet();
        return UUID.randomUUID();
    }

    private void requireExactCurrentReadOnlyGrant() throws SQLException {
        try (Connection connection = openCatalog();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT principal_id, permission
                        FROM current_repository_permission_grant
                        WHERE repository_id = ?
                        ORDER BY principal_id, permission
                        """)) {
            statement.setString(1, repositoryId.toString());
            List<GrantRow> grants = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    grants.add(new GrantRow(result.getString(1), result.getString(2)));
                }
            }
            require(grants.equals(List.of(
                            new GrantRow(principalId.toString(), "REPOSITORY_READ"))),
                    "Current direct grants are not exactly one retained READ grant");
        }
    }

    private CreationSnapshot readCreationSnapshot() throws SQLException {
        AggregateSnapshot aggregate;
        ReservationSnapshot reservation;
        List<GrantRow> grants = new ArrayList<>();
        WalSnapshot wal;
        try (Connection connection = openCatalog()) {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, parent_group_id, repository_name,
                           repository_kind, repository_state
                    FROM namespace_repository_catalog
                    WHERE repository_id = ?
                    """)) {
                statement.setString(1, repositoryId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The Repository aggregate is absent");
                    aggregate = new AggregateSnapshot(
                            result.getString(1),
                            result.getString(2),
                            result.getString(3),
                            result.getString(4),
                            result.getString(5));
                    require(!result.next(), "The Repository aggregate is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT parent_group_id, admitted_name, owner_type, owner_id
                    FROM namespace_stable_sibling_reservation
                    WHERE parent_group_id = ? AND admitted_name = ?
                    """)) {
                statement.setString(1, parentGroupId.value().toString());
                statement.setString(2, repositoryName.value());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The stable Repository reservation is absent");
                    reservation = new ReservationSnapshot(
                            result.getString(1),
                            result.getString(2),
                            result.getString(3),
                            result.getString(4));
                    require(!result.next(), "The stable Repository reservation is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, permission
                    FROM current_repository_permission_grant
                    WHERE repository_id = ?
                    ORDER BY principal_id, permission
                    """)) {
                statement.setString(1, repositoryId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        grants.add(new GrantRow(result.getString(1), result.getString(2)));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT idempotency_key, contract_version, request_fingerprint,
                           principal_id, parent_group_id, repository_name,
                           repository_kind, repository_id, canonical_route,
                           status, result_repository_state, revision, blocked_reason
                    FROM vanilla_repository_creation_wal
                    WHERE idempotency_key = ?
                    """)) {
                statement.setString(1, idempotencyKey.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The online creation WAL row is absent");
                    wal = new WalSnapshot(
                            result.getString(1),
                            result.getInt(2),
                            result.getString(3),
                            result.getString(4),
                            result.getString(5),
                            result.getString(6),
                            result.getString(7),
                            result.getString(8),
                            result.getString(9),
                            result.getString(10),
                            result.getString(11),
                            result.getLong(12),
                            result.getString(13));
                    require(!result.next(), "The online creation WAL row is duplicated");
                }
            }
        }
        return new CreationSnapshot(aggregate, reservation, List.copyOf(grants), wal);
    }

    private TargetCounts readTargetCounts() throws SQLException {
        try (Connection connection = openCatalog();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM namespace_repository_catalog
                             WHERE repository_id = ?),
                            (SELECT COUNT(*) FROM namespace_stable_sibling_reservation
                             WHERE parent_group_id = ? AND admitted_name = ?
                               AND owner_type = 'REPOSITORY' AND owner_id = ?),
                            (SELECT COUNT(*) FROM current_repository_permission_grant
                             WHERE repository_id = ?),
                            (SELECT COUNT(*) FROM vanilla_repository_creation_wal
                             WHERE idempotency_key = ?),
                            (SELECT COUNT(*) FROM catalog_repository),
                            (SELECT COUNT(*) FROM namespace_sibling_reservation),
                            (SELECT COUNT(*) FROM vanilla_repository_provisioning),
                            (SELECT COUNT(*) FROM repository_governance_metadata)
                        """)) {
            int parameter = 1;
            statement.setString(parameter++, repositoryId.toString());
            statement.setString(parameter++, parentGroupId.value().toString());
            statement.setString(parameter++, repositoryName.value());
            statement.setString(parameter++, repositoryId.toString());
            statement.setString(parameter++, repositoryId.toString());
            statement.setString(parameter, idempotencyKey.toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next(), "Durable target counts are unavailable");
                TargetCounts counts = new TargetCounts(
                        result.getInt(1),
                        result.getInt(2),
                        result.getInt(3),
                        result.getInt(4),
                        result.getInt(5),
                        result.getInt(6),
                        result.getInt(7),
                        result.getInt(8));
                require(!result.next(), "Durable target counts are ambiguous");
                return counts;
            }
        }
    }

    private HostedSnapshot snapshotHostedStorage() throws IOException {
        if (!Files.exists(hostedRoot, LinkOption.NOFOLLOW_LINKS)) {
            return new HostedSnapshot(List.of());
        }
        List<HostedPath> entries;
        try (Stream<Path> paths = Files.walk(hostedRoot)) {
            entries = paths.sorted(Comparator.comparing(path -> hostedRoot
                            .relativize(path)
                            .toString()))
                    .map(this::snapshotHostedPath)
                    .toList();
        }
        return new HostedSnapshot(entries);
    }

    private HostedPath snapshotHostedPath(Path path) {
        String relative = hostedRoot.relativize(path).toString();
        String stableRelative = relative.isEmpty() ? "." : relative.replace('\\', '/');
        try {
            if (Files.isSymbolicLink(path)) {
                return new HostedPath(
                        stableRelative,
                        "SYMBOLIC_LINK",
                        Files.readSymbolicLink(path).toString());
            }
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                return new HostedPath(stableRelative, "DIRECTORY", "");
            }
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                return new HostedPath(
                        stableRelative,
                        "REGULAR_FILE",
                        sha256(Files.readAllBytes(path)));
            }
            return new HostedPath(stableRelative, "OTHER", "");
        } catch (IOException failure) {
            throw new HostedSnapshotFailure(failure);
        }
    }

    private static DatabaseSnapshot snapshotDatabase(Path database) throws SQLException {
        List<TableSnapshot> tables = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                Statement names = connection.createStatement();
                ResultSet tableNames = names.executeQuery("""
                        SELECT name
                        FROM sqlite_schema
                        WHERE type = 'table' AND name NOT LIKE 'sqlite_%'
                        ORDER BY name
                        """)) {
            List<String> namesInOrder = new ArrayList<>();
            while (tableNames.next()) {
                namesInOrder.add(tableNames.getString(1));
            }
            for (String table : namesInOrder) {
                tables.add(snapshotTable(connection, table));
            }
        }
        return new DatabaseSnapshot(tables);
    }

    private static TableSnapshot snapshotTable(Connection connection, String table)
            throws SQLException {
        String quoted = '"' + table.replace("\"", "\"\"") + '"';
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT * FROM " + quoted)) {
            ResultSetMetaData metadata = result.getMetaData();
            List<String> columns = new ArrayList<>(metadata.getColumnCount());
            for (int column = 1; column <= metadata.getColumnCount(); column++) {
                columns.add(metadata.getColumnName(column));
            }
            List<List<String>> rows = new ArrayList<>();
            while (result.next()) {
                List<String> row = new ArrayList<>(metadata.getColumnCount());
                for (int column = 1; column <= metadata.getColumnCount(); column++) {
                    Object value = result.getObject(column);
                    row.add(value instanceof byte[] bytes
                            ? "bytes:" + Base64.getEncoder().encodeToString(bytes)
                            : Objects.toString(value, "<null>"));
                }
                rows.add(List.copyOf(row));
            }
            rows.sort(Comparator.comparing(Object::toString));
            return new TableSnapshot(table, columns, rows);
        }
    }

    private void insertStableParent(List<String> segments) throws SQLException {
        String rootRoute = segments.getFirst();
        try (Connection connection = openCatalog()) {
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
                legacy.setString(1, rootRoute);
                legacy.setNull(2, Types.VARCHAR);
                require(legacy.executeUpdate() == 1, "Cannot insert legacy root Group");
                legacy.setString(1, parentRoute);
                legacy.setString(2, rootRoute);
                require(legacy.executeUpdate() == 1, "Cannot insert legacy parent Group");

                stable.setString(1, ROOT_GROUP_ID.toString());
                stable.setString(2, rootRoute);
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, rootRoute);
                require(stable.executeUpdate() == 1, "Cannot insert stable root Group");
                stable.setString(1, parentGroupId.value().toString());
                stable.setString(2, segments.getLast());
                stable.setString(3, ROOT_GROUP_ID.toString());
                stable.setString(4, ROOT_GROUP_ID.toString());
                stable.setString(5, parentRoute);
                require(stable.executeUpdate() == 1, "Cannot insert stable parent Group");

                reservation.setString(1, ROOT_GROUP_ID.toString());
                reservation.setString(2, segments.getLast());
                reservation.setString(3, parentGroupId.value().toString());
                require(reservation.executeUpdate() == 1,
                        "Cannot insert stable parent reservation");
            }
            connection.commit();
        }
    }

    private Connection openCatalog() throws SQLException {
        Connection connection = DriverManager.getConnection(directJdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private static Map<String, String> onlyRow(DataTable table, String subject) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1, "Expected exactly one " + subject + " row");
        return rows.getFirst();
    }

    private static String fact(Map<String, String> facts, String key) {
        return requireText(facts.get(key), key);
    }

    private static String requireText(String value, String subject) {
        require(value != null && !value.isBlank(), subject + " must not be blank");
        return value;
    }

    private static UUID canonicalUuid(String raw, String subject) {
        try {
            UUID parsed = UUID.fromString(raw);
            require(parsed.toString().equals(raw), subject + " must use canonical UUID text");
            return parsed;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a canonical UUID", failure);
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new AssertionError("SHA-256 is unavailable", unavailable);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void close() throws Exception {
        if (freshBeginTransaction != null) {
            freshBeginTransaction.close();
            freshBeginTransaction = null;
        }
        if (originalBeginTransaction != null) {
            originalBeginTransaction.close();
            originalBeginTransaction = null;
        }
        if (completionTransaction != null) {
            completionTransaction.close();
            completionTransaction = null;
        }
        if (hostedRepositories != null) {
            hostedRepositories.close();
            hostedRepositories = null;
        }
        if (catalogSchema != null) {
            catalogSchema.close();
            catalogSchema = null;
        }
        if (freshPrincipalRepository != null) {
            freshPrincipalRepository.close();
            freshPrincipalRepository = null;
        }
        if (originalPrincipalRepository != null) {
            originalPrincipalRepository.close();
            originalPrincipalRepository = null;
        }
        if (recordingDriver != null) {
            recordingDriver.close();
            recordingDriver = null;
        }
        if (temporaryDirectory == null || !Files.exists(temporaryDirectory)) {
            return;
        }
        IOException cleanupFailure = null;
        try (Stream<Path> paths = Files.walk(temporaryDirectory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException failure) {
                    if (cleanupFailure == null) {
                        cleanupFailure = failure;
                    } else {
                        cleanupFailure.addSuppressed(failure);
                    }
                }
            }
        }
        if (cleanupFailure != null) {
            throw cleanupFailure;
        }
    }

    private record AuthorizationCall(String principalId, GroupId parentGroupId) {
    }

    private record FingerprintCall(
            Facts facts, Fingerprint fingerprint, int adapterIdentity) {
    }

    private record AggregateSnapshot(
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {
    }

    private record ReservationSnapshot(
            String parentGroupId,
            String admittedName,
            String ownerType,
            String ownerId) {
    }

    private record GrantRow(String principalId, String permission) {
    }

    private record WalSnapshot(
            String idempotencyKey,
            int contractVersion,
            String requestFingerprint,
            String principalId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryId,
            String canonicalRoute,
            String status,
            String resultRepositoryState,
            long revision,
            String blockedReason) {

        boolean matchesCompleted(
                UUID expectedKey,
                String expectedFingerprint,
                UUID expectedPrincipal,
                GroupId expectedParent,
                RepositoryName expectedName,
                UUID expectedRepository,
                String expectedRoute) {
            return idempotencyKey.equals(expectedKey.toString())
                    && contractVersion == 1
                    && requestFingerprint.equals(expectedFingerprint)
                    && principalId.equals(expectedPrincipal.toString())
                    && parentGroupId.equals(expectedParent.value().toString())
                    && repositoryName.equals(expectedName.value())
                    && repositoryKind.equals("VANILLA")
                    && repositoryId.equals(expectedRepository.toString())
                    && canonicalRoute.equals(expectedRoute)
                    && status.equals("COMPLETED")
                    && resultRepositoryState.equals("READY")
                    && revision == 2L
                    && blockedReason == null;
        }
    }

    private record CreationSnapshot(
            AggregateSnapshot aggregate,
            ReservationSnapshot reservation,
            List<GrantRow> grants,
            WalSnapshot wal) {

        boolean matchesReadyCompleted(
                UUID expectedKey,
                String expectedFingerprint,
                UUID expectedPrincipal,
                GroupId expectedParent,
                RepositoryName expectedName,
                UUID expectedRepository,
                String expectedRoute) {
            return aggregate.equals(new AggregateSnapshot(
                            expectedRepository.toString(),
                            expectedParent.value().toString(),
                            expectedName.value(),
                            "VANILLA",
                            "READY"))
                    && reservation.equals(new ReservationSnapshot(
                            expectedParent.value().toString(),
                            expectedName.value(),
                            "REPOSITORY",
                            expectedRepository.toString()))
                    && grants.equals(List.of(
                            new GrantRow(expectedPrincipal.toString(), "REPOSITORY_READ")))
                    && wal.matchesCompleted(
                            expectedKey,
                            expectedFingerprint,
                            expectedPrincipal,
                            expectedParent,
                            expectedName,
                            expectedRepository,
                            expectedRoute);
        }
    }

    private record TargetCounts(
            int repositories,
            int reservations,
            int grants,
            int walRows,
            int legacyRepositories,
            int routeReservations,
            int provisioningRows,
            int governanceRows) {
    }

    private record DatabaseSnapshot(List<TableSnapshot> tables) {
        DatabaseSnapshot {
            tables = List.copyOf(tables);
        }
    }

    private record TableSnapshot(
            String table, List<String> columns, List<List<String>> rows) {
        TableSnapshot {
            columns = List.copyOf(columns);
            rows = List.copyOf(rows);
        }
    }

    private record HostedSnapshot(List<HostedPath> entries) {
        HostedSnapshot {
            entries = List.copyOf(entries);
        }
    }

    private record HostedPath(String relativePath, String kind, String evidence) {
    }

    private static final class HostedSnapshotFailure extends RuntimeException {

        private static final long serialVersionUID = 1L;

        HostedSnapshotFailure(IOException cause) {
            super(cause);
        }
    }

    private enum JdbcOperationKind {
        AUTHORIZATION,
        AUTHORIZATION_RESOLVED,
        FINGERPRINT,
        ALLOCATION,
        CONNECTION_OPEN,
        TRANSACTION_BEGIN,
        READ,
        INSERT,
        UPDATE,
        DELETE,
        DDL,
        OTHER,
        COMMIT,
        ROLLBACK,
        EMISSION,
        CONNECTION_CLOSE
    }

    private record JdbcOperation(long connectionId, JdbcOperationKind kind, String sql) {
    }

    private record JdbcRecording(List<JdbcOperation> operations) {

        JdbcRecording {
            operations = List.copyOf(operations);
        }

        long connectionCount() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.CONNECTION_OPEN)
                    .map(JdbcOperation::connectionId)
                    .distinct()
                    .count();
        }

        long transactionsBegun() {
            return count(JdbcOperationKind.TRANSACTION_BEGIN);
        }

        long commits() {
            return count(JdbcOperationKind.COMMIT);
        }

        long rollbacks() {
            return count(JdbcOperationKind.ROLLBACK);
        }

        List<JdbcOperation> dml() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.INSERT
                            || operation.kind() == JdbcOperationKind.UPDATE
                            || operation.kind() == JdbcOperationKind.DELETE)
                    .toList();
        }

        boolean readsTable(String table) {
            return operations.stream().anyMatch(operation ->
                    operation.kind() == JdbcOperationKind.READ
                            && containsTable(operation.sql(), table));
        }

        int firstIndex(JdbcOperationKind kind) {
            for (int index = 0; index < operations.size(); index++) {
                if (operations.get(index).kind() == kind) {
                    return index;
                }
            }
            return Integer.MAX_VALUE;
        }

        int firstReadIndex() {
            return firstIndex(JdbcOperationKind.READ);
        }

        int lastReadIndex() {
            int last = -1;
            for (int index = 0; index < operations.size(); index++) {
                if (operations.get(index).kind() == JdbcOperationKind.READ) {
                    last = index;
                }
            }
            return last;
        }

        private long count(JdbcOperationKind kind) {
            return operations.stream()
                    .filter(operation -> operation.kind() == kind)
                    .count();
        }

        private static boolean containsTable(String sql, String table) {
            return sql != null && Pattern.compile(
                            "(?s).*\\b" + Pattern.quote(table) + "\\b.*",
                            Pattern.CASE_INSENSITIVE)
                    .matcher(sql)
                    .matches();
        }
    }

    /** JDBC proxy recording only the fresh production replay adapter connection. */
    private static final class RecordingSqliteDriver implements Driver, AutoCloseable {

        private static final String PREFIX = "jdbc:req-repo-007:";

        private final Driver delegate;
        private final String directUrl;
        private final List<JdbcOperation> operations = new ArrayList<>();
        private long connectionSequence;

        private RecordingSqliteDriver(Driver delegate, String directUrl) {
            this.delegate = delegate;
            this.directUrl = directUrl;
        }

        static RecordingSqliteDriver register(String directUrl) throws Exception {
            Driver sqlite = (Driver) Class.forName("org.sqlite.JDBC")
                    .getConstructor()
                    .newInstance();
            RecordingSqliteDriver recording =
                    new RecordingSqliteDriver(sqlite, directUrl);
            DriverManager.registerDriver(recording);
            return recording;
        }

        String recordingUrl() {
            return PREFIX + directUrl;
        }

        synchronized void reset() {
            operations.clear();
        }

        synchronized void recordExternal(JdbcOperationKind kind) {
            operations.add(new JdbcOperation(0L, kind, null));
        }

        synchronized JdbcRecording snapshot() {
            return new JdbcRecording(List.copyOf(operations));
        }

        synchronized long commitCount() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.COMMIT)
                    .count();
        }

        @Override
        public Connection connect(String url, Properties info) throws SQLException {
            if (!acceptsURL(url)) {
                return null;
            }
            Connection connection = delegate.connect(directUrl, info);
            if (connection == null) {
                throw new SQLException("SQLite delegate did not accept the fixture URL");
            }
            long connectionId;
            synchronized (this) {
                connectionId = ++connectionSequence;
                operations.add(new JdbcOperation(
                        connectionId, JdbcOperationKind.CONNECTION_OPEN, null));
            }
            return proxyConnection(connection, connectionId);
        }

        @Override
        public boolean acceptsURL(String url) {
            return url != null && url.startsWith(PREFIX);
        }

        @Override
        public DriverPropertyInfo[] getPropertyInfo(String url, Properties info)
                throws SQLException {
            return delegate.getPropertyInfo(directUrl, info);
        }

        @Override
        public int getMajorVersion() {
            return delegate.getMajorVersion();
        }

        @Override
        public int getMinorVersion() {
            return delegate.getMinorVersion();
        }

        @Override
        public boolean jdbcCompliant() {
            return delegate.jdbcCompliant();
        }

        @Override
        public Logger getParentLogger() {
            return Logger.getLogger(RecordingSqliteDriver.class.getName());
        }

        private Connection proxyConnection(Connection delegateConnection, long connectionId) {
            InvocationHandler handler = (proxy, method, arguments) -> {
                String name = method.getName();
                if (name.equals("prepareStatement")
                        && arguments != null
                        && arguments.length > 0
                        && arguments[0] instanceof String sql) {
                    PreparedStatement prepared = (PreparedStatement) invoke(
                            delegateConnection, method, arguments);
                    return proxyStatement(
                            prepared, PreparedStatement.class, connectionId, sql);
                }
                if (name.equals("createStatement")) {
                    Statement statement = (Statement) invoke(
                            delegateConnection, method, arguments);
                    return proxyStatement(statement, Statement.class, connectionId, null);
                }
                if (name.equals("setAutoCommit")
                        && arguments != null
                        && arguments.length == 1
                        && Boolean.FALSE.equals(arguments[0])) {
                    record(connectionId, JdbcOperationKind.TRANSACTION_BEGIN, null);
                } else if (name.equals("commit")) {
                    record(connectionId, JdbcOperationKind.COMMIT, null);
                } else if (name.equals("rollback")) {
                    record(connectionId, JdbcOperationKind.ROLLBACK, null);
                } else if (name.equals("close")) {
                    record(connectionId, JdbcOperationKind.CONNECTION_CLOSE, null);
                }
                return invoke(delegateConnection, method, arguments);
            };
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[] {Connection.class},
                    handler);
        }

        private Object proxyStatement(
                Statement delegateStatement,
                Class<?> contract,
                long connectionId,
                String preparedSql) {
            InvocationHandler handler = (proxy, method, arguments) -> {
                String name = method.getName();
                if (name.startsWith("execute")
                        && !name.equals("executeBatch")
                        && !name.equals("executeLargeBatch")) {
                    String sql = preparedSql;
                    if (sql == null
                            && arguments != null
                            && arguments.length > 0
                            && arguments[0] instanceof String suppliedSql) {
                        sql = suppliedSql;
                    }
                    if (sql != null) {
                        record(connectionId, classify(sql), sql);
                    }
                }
                return invoke(delegateStatement, method, arguments);
            };
            return Proxy.newProxyInstance(
                    Statement.class.getClassLoader(),
                    new Class<?>[] {contract},
                    handler);
        }

        private synchronized void record(
                long connectionId, JdbcOperationKind kind, String sql) {
            operations.add(new JdbcOperation(connectionId, kind, sql));
        }

        private static JdbcOperationKind classify(String sql) {
            String normalized = sql.stripLeading().toUpperCase();
            if (normalized.equals("BEGIN IMMEDIATE")) {
                return JdbcOperationKind.TRANSACTION_BEGIN;
            }
            if (normalized.equals("COMMIT")) {
                return JdbcOperationKind.COMMIT;
            }
            if (normalized.equals("ROLLBACK")) {
                return JdbcOperationKind.ROLLBACK;
            }
            if (normalized.startsWith("SELECT") || normalized.startsWith("WITH")) {
                return JdbcOperationKind.READ;
            }
            if (normalized.startsWith("INSERT")) {
                return JdbcOperationKind.INSERT;
            }
            if (normalized.startsWith("UPDATE")) {
                return JdbcOperationKind.UPDATE;
            }
            if (normalized.startsWith("DELETE")) {
                return JdbcOperationKind.DELETE;
            }
            if (normalized.startsWith("CREATE")
                    || normalized.startsWith("ALTER")
                    || normalized.startsWith("DROP")) {
                return JdbcOperationKind.DDL;
            }
            return JdbcOperationKind.OTHER;
        }

        private static Object invoke(Object target, Method method, Object[] arguments)
                throws Throwable {
            try {
                return method.invoke(target, arguments);
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
        }

        @Override
        public void close() throws SQLException {
            DriverManager.deregisterDriver(this);
        }
    }
}
