package works.magrathea.git.reqsqlite011.acceptance;

import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.DriverPropertyInfo;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import works.magrathea.git.bootstrap.LocalGroupCatalogAuthorizationPort;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Facts;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationFingerprintPort.Fingerprint;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase.Result;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryKind;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.domain.RepositoryState;
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort;

/** Real file-backed SQLite acceptance harness for REQ-SQLITE-011. */
final class SqliteOnlineVanillaCreationHarness implements AutoCloseable {

    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000011");
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;
    private static final String WAL_TABLE = "vanilla_repository_creation_wal";
    private static final String JACKSON_ADAPTER_SIMPLE_NAME =
            "JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint";
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final String EXPECTED_EXCLUSIONS =
            "idempotency key, generated RepositoryId, route, authorization evidence, "
                    + "timestamps, and server or adapter configuration";
    private static final List<String> EXPECTED_FINGERPRINT_COMPONENTS = List.of(
            "operation",
            "contractVersion",
            "principalId",
            "parentGroupId",
            "repositoryName",
            "repositoryKind");
    private static final List<String> FORBIDDEN_WRITE_TABLES = List.of(
            "catalog_repository",
            "namespace_sibling_reservation",
            "vanilla_repository_provisioning",
            "repository_governance_metadata");

    private Path temporaryDirectory;
    private String directJdbcUrl;
    private String initialDirectJdbcUrl;
    private RecordingSqliteDriver recordingDriver;
    private SqliteNamespaceCatalogAdapter catalogSchema;
    private SqliteLocalCredentialExchangeRepository principalRepository;
    private SqliteOnlineVanillaRepositoryCreationBeginTransaction beginTransaction;
    private OnlineVanillaRepositoryCreationFingerprintPort fingerprintAdapter;
    private OnlineVanillaRepositoryCreationUseCase useCase;
    private GroupCatalogAuthorizationPort recordedAuthorization;
    private GroupId parentGroupId;
    private String parentRoute;
    private UUID principalId;
    private String capability;
    private OnlineVanillaRepositoryCreationCommand command;
    private final List<AuthorizationCall> authorizationCalls = new ArrayList<>();
    private final List<FingerprintCall> fingerprintCalls = new ArrayList<>();
    private final AtomicInteger allocationCount = new AtomicInteger();
    private Result startedResult;
    private Result replayedResult;
    private JdbcRecording firstRecording;
    private JdbcRecording replayRecording;
    private int startedEmissionCount;
    private int replayedEmissionCount;
    private boolean startedCommitVisibleAtEmission;
    private boolean replayCommitVisibleAtEmission;
    private ForbiddenSnapshot forbiddenBaseline;
    private int firstBeginTransactionIdentity;
    private int firstFingerprintAdapterIdentity;
    private int firstUseCaseIdentity;
    private int freshBeginTransactionIdentity;
    private int freshFingerprintAdapterIdentity;
    private int freshUseCaseIdentity;
    private boolean firstApplicationInstancesDiscarded;
    private boolean freshApplicationInstancesReconstructed;
    private byte[] expectedCanonicalBytes;
    private String expectedCanonicalDigest;

    void createMigratedCatalog(String rawParentGroupId, String route) throws Exception {
        parentGroupId = GroupId.of(requireCanonicalUuid(rawParentGroupId, "stable parent GroupId"));
        parentRoute = requireText(route, "current canonical route");
        List<String> routeSegments = List.of(parentRoute.split("/", -1));
        require(routeSegments.size() >= 2 && routeSegments.stream().noneMatch(String::isBlank),
                "The stable parent route must contain canonical nonblank segments");

        temporaryDirectory = Files.createTempDirectory("req-sqlite-011-");
        directJdbcUrl = "jdbc:sqlite:"
                + temporaryDirectory.resolve("online-vanilla-creation.sqlite");
        initialDirectJdbcUrl = directJdbcUrl;
        recordingDriver = RecordingSqliteDriver.register(directJdbcUrl);
        catalogSchema = new SqliteNamespaceCatalogAdapter(
                recordingDriver.recordingUrl(), DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        catalogSchema.initialize().block();
        beginTransaction = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                recordingDriver.recordingUrl(),
                DATABASE_THREAD_CAP,
                DATABASE_QUEUE_CAP,
                this::allocateRepositoryId);
        firstBeginTransactionIdentity = System.identityHashCode(beginTransaction);
        beginTransaction.initialize().block();
        insertMigratedParent(routeSegments);
        forbiddenBaseline = readForbiddenSnapshot();
        recordingDriver.reset();
    }

    void authorizePrincipal(String rawPrincipalId, String requestedCapability) {
        principalId = requireCanonicalUuid(rawPrincipalId, "principal UUID");
        capability = requireText(requestedCapability, "authorization capability");
        require("CREATE_REPOSITORY".equals(capability),
                "REQ-SQLITE-011 requires CREATE_REPOSITORY authorization");

        try (SqliteLocalAdministratorRepository initializer =
                new SqliteLocalAdministratorRepository(
                        temporaryDirectory, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP)) {
            initializer.initialize(new LocalAdministratorRecord(
                            principalId, "local-admin", LOCAL_ADMIN_CREDENTIAL_PHC))
                    .block();
        }
        principalRepository = new SqliteLocalCredentialExchangeRepository(
                temporaryDirectory, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        GroupCatalogAuthorizationPort productionAuthorization =
                new LocalGroupCatalogAuthorizationPort(principalRepository);
        recordedAuthorization = (currentPrincipal, currentParent) -> {
            recordingDriver.recordExternal(JdbcOperationKind.AUTHORIZATION);
            authorizationCalls.add(new AuthorizationCall(currentPrincipal, currentParent));
            return productionAuthorization
                    .resolveCurrentPrincipalCapabilities(currentPrincipal, currentParent)
                    .doOnNext(ignored -> recordingDriver.recordExternal(
                            JdbcOperationKind.AUTHORIZATION_RESOLVED));
        };
        installApplicationInstances(
                new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint());
        firstFingerprintAdapterIdentity = System.identityHashCode(fingerprintAdapter);
        firstUseCaseIdentity = System.identityHashCode(useCase);
    }

    void defineCommand(DataTable table) {
        Map<String, String> row = onlyRow(table, "online creation command");
        UUID idempotencyKey = requireCanonicalUuid(
                requireFact(row, "canonical UUID idempotency key"), "idempotency key");
        UUID commandPrincipal = requireCanonicalUuid(
                requireFact(row, "exact principal ID"), "command principal");
        GroupId commandParent = GroupId.of(requireCanonicalUuid(
                requireFact(row, "stable parent GroupId"), "command parent GroupId"));
        RepositoryName repositoryName = new RepositoryName(
                requireFact(row, "exact RepositoryName"));
        require(principalId.equals(commandPrincipal),
                "The command principal differs from the authorized principal");
        require(parentGroupId.equals(commandParent),
                "The command parent differs from the stable parent fixture");
        command = new OnlineVanillaRepositoryCreationCommand(
                idempotencyKey, commandPrincipal, commandParent, repositoryName);
    }

    void requireNoInitialTargetRows(DataTable table) throws SQLException {
        require(command != null, "The canonical command must be defined first");
        Map<String, String> row = onlyRow(table, "initial durable states");
        String authoritative = requireFact(row, "authoritative creation state");
        String subordinate = requireFact(row, "legacy or subordinate state");
        for (String tableName : List.of(
                "namespace_repository_catalog",
                "namespace_stable_sibling_reservation",
                "current_repository_permission_grant",
                WAL_TABLE)) {
            require(authoritative.contains(tableName),
                    "The authoritative-state table list omits " + tableName);
        }
        for (String tableName : FORBIDDEN_WRITE_TABLES) {
            String expected = "namespace_sibling_reservation".equals(tableName)
                    ? "route-keyed namespace_sibling_reservation"
                    : tableName;
            require(subordinate.contains(expected),
                    "The subordinate-state table list omits " + expected);
        }
        TargetCounts counts = readTargetCounts(null);
        require(counts.equals(new TargetCounts(0, 0, 0, 0)),
                "An authoritative target row exists before online begin");
        requireNoForbiddenTargetRows();
    }

    void begin() {
        require(command != null, "The canonical command must be defined before begin");
        recordingDriver.reset();
        startedResult = useCase.execute(command)
                .doOnNext(result -> {
                    startedEmissionCount++;
                    startedCommitVisibleAtEmission = recordingDriver.commitCount() == 1;
                    recordingDriver.recordExternal(JdbcOperationKind.EMISSION);
                })
                .block();
        firstRecording = recordingDriver.snapshot();
    }

    void requireFirstAuthorization(String expectedCapability) {
        require(capability.equals(expectedCapability),
                "The scenario capability differs from the configured capability");
        require(authorizationCalls.size() == 1,
                "The first invocation did not authorize exactly once");
        AuthorizationCall call = authorizationCalls.getFirst();
        require(principalId.toString().equals(call.principalId())
                        && parentGroupId.equals(call.parentGroupId())
                        && call.parentGroupId() != null,
                "Authorization did not use the exact principal and non-null stable parent");
        require(firstRecording.firstIndex(JdbcOperationKind.AUTHORIZATION)
                        < firstRecording.firstIndex(JdbcOperationKind.AUTHORIZATION_RESOLVED)
                        && firstRecording.firstIndex(JdbcOperationKind.AUTHORIZATION_RESOLVED)
                                < firstRecording.firstIndex(
                                        JdbcOperationKind.TRANSACTION_BEGIN),
                "Current production authorization did not resolve before the writer transaction");
    }

    void requireFirstFingerprint(String prefix, DataTable table) {
        require("sha256:".equals(prefix), "The fingerprint prefix is not sha256:");
        require(fingerprintCalls.size() == 1,
                "The first invocation did not compute exactly one fingerprint");
        FingerprintCall call = fingerprintCalls.getFirst();
        Map<String, String> expected = onlyRow(table, "fingerprint facts");
        Facts facts = call.facts();
        require(requireFact(expected, "operation").equals(facts.operation().name()),
                "The fingerprint operation differs");
        require(Integer.parseInt(requireFact(expected, "contract version"))
                        == facts.contractVersion(),
                "The fingerprint contract version differs");
        require(requireFact(expected, "principal ID").equals(facts.principalId().toString()),
                "The fingerprint principal differs");
        require(requireFact(expected, "parent GroupId")
                        .equals(facts.parentGroupId().value().toString()),
                "The fingerprint parent differs");
        require(requireFact(expected, "exact RepositoryName")
                        .equals(facts.repositoryName().value()),
                "The fingerprint RepositoryName differs");
        require(requireFact(expected, "RepositoryKind")
                        .equals(facts.repositoryKind().name()),
                "The fingerprint RepositoryKind differs");
        require(call.fingerprint().contractVersion() == 1
                        && call.fingerprint().value().matches("sha256:[0-9a-f]{64}"),
                "The versioned fingerprint does not use exact lowercase SHA-256 syntax");
        require(firstRecording.firstIndex(JdbcOperationKind.FINGERPRINT)
                        < firstRecording.firstIndex(JdbcOperationKind.CONNECTION_OPEN),
                "The server did not compute the fingerprint before SQLite begin");
    }

    void requireCanonicalBytes(
            int contractVersion, int expectedByteLength, String canonicalJson) {
        require(contractVersion == 1, "The canonical byte vector is not contract version 1");
        require(canonicalJson != null && !canonicalJson.isEmpty(),
                "The canonical JSON vector is absent");
        byte[] canonicalBytes = canonicalJson.getBytes(StandardCharsets.UTF_8);
        require(canonicalBytes.length == expectedByteLength,
                "Canonical JSON length was " + canonicalBytes.length
                        + " bytes instead of " + expectedByteLength);
        require(canonicalBytes.length < 3
                        || (canonicalBytes[0] & 0xff) != 0xef
                        || (canonicalBytes[1] & 0xff) != 0xbb
                        || (canonicalBytes[2] & 0xff) != 0xbf,
                "The canonical JSON starts with a UTF-8 byte-order mark");
        require(canonicalJson.codePoints().noneMatch(Character::isWhitespace),
                "The canonical JSON contains whitespace or a newline");
        int previousMember = -1;
        for (String member : EXPECTED_FINGERPRINT_COMPONENTS) {
            int memberIndex = canonicalJson.indexOf('"' + member + "\":", previousMember + 1);
            require(memberIndex > previousMember,
                    "The canonical JSON member order differs at " + member);
            previousMember = memberIndex;
        }
        for (String typeMetadata : List.of("@class", "@type", "$type", "java.", "works.magrathea")) {
            require(!canonicalJson.contains(typeMetadata),
                    "The canonical JSON contains type metadata " + typeMetadata);
        }
        expectedCanonicalBytes = canonicalBytes.clone();
        expectedCanonicalDigest = "sha256:" + sha256Hex(expectedCanonicalBytes);

        Fingerprint actual = fingerprintCalls.getFirst().fingerprint();
        require(expectedCanonicalDigest.equals(actual.value()),
                "Canonical fingerprint mismatch: current digest " + actual.value()
                        + "; expected frozen digest " + expectedCanonicalDigest
                        + " over " + expectedByteLength + " canonical bytes");
    }

    void requireCanonicalDigest(int expectedByteLength, String expectedDigest) {
        require(expectedCanonicalBytes != null,
                "The canonical byte vector must be verified before its digest");
        require(expectedCanonicalBytes.length == expectedByteLength,
                "The digest step declares a different canonical byte length");
        require(expectedDigest.equals(expectedCanonicalDigest),
                "The declared SHA-256 does not match the exact canonical bytes");
        require(expectedDigest.equals(fingerprintCalls.getFirst().fingerprint().value()),
                "The production fingerprint differs from the declared SHA-256");
    }

    void requireJacksonCorePortDelegation() {
        require(fingerprintCalls.size() == 1,
                "The first process manager did not invoke one fingerprint adapter");
        FingerprintCall call = fingerprintCalls.getFirst();
        require(call.adapterIdentity() == firstFingerprintAdapterIdentity,
                "The process manager did not delegate through the installed fingerprint port");
        require(JACKSON_ADAPTER_SIMPLE_NAME.equals(call.adapterType().getSimpleName()),
                "The installed fingerprint adapter is not the Jackson Core adapter");
        String bytecode = classFileText(call.adapterType());
        require(bytecode.contains("tools/jackson/core/json/JsonFactory")
                        && bytecode.contains("tools/jackson/core/JsonGenerator"),
                "The fingerprint adapter does not delegate canonical JSON to Jackson Core");
    }

    void requireNoRejectedEncodingMechanism() {
        FingerprintCall call = fingerprintCalls.getFirst();
        Class<?> adapterType = call.adapterType();
        require(!java.io.Serializable.class.isAssignableFrom(adapterType),
                "The fingerprint adapter implements Serializable");
        require(Stream.of(adapterType.getDeclaredClasses())
                        .noneMatch(java.io.Serializable.class::isAssignableFrom),
                "The fingerprint adapter declares a Serializable codec envelope");
        String bytecode = classFileText(adapterType);
        for (String forbidden : List.of(
                "java/io/ObjectOutputStream",
                "java/io/Serializable",
                "java/io/DataOutputStream",
                "java/nio/ByteBuffer",
                "writeRaw",
                "writeUTF",
                "java/lang/invoke/StringConcatFactory",
                "{\"operation\"")) {
            require(!bytecode.contains(forbidden),
                    "The fingerprint adapter contains rejected encoding symbol " + forbidden);
        }
        require(expectedCanonicalBytes != null
                        && new String(expectedCanonicalBytes, StandardCharsets.UTF_8)
                                .codePoints()
                                .noneMatch(Character::isWhitespace),
                "The emitted canonical vector contains formatting or type metadata");
    }

    void requireFingerprintExclusions(DataTable table) {
        Map<String, String> row = onlyRow(table, "fingerprint exclusions");
        require(EXPECTED_EXCLUSIONS.equals(requireFact(row, "excluded value")),
                "The declared fingerprint exclusions differ");
        List<String> components = Stream.of(Facts.class.getRecordComponents())
                .map(component -> component.getName())
                .toList();
        require(EXPECTED_FINGERPRINT_COMPONENTS.equals(components),
                "The specialized fingerprint input accepts facts outside the six-fact contract");
        for (String excluded : List.of(
                "idempotencyKey",
                "repositoryId",
                "canonicalRoute",
                "authorizationEvidence",
                "timestamp",
                "configuration")) {
            require(!components.contains(excluded),
                    "The fingerprint input contains excluded component " + excluded);
        }
    }

    void requireAtomicCurrentState(DataTable table) throws SQLException {
        require(table.asMaps().size() == 4,
                "The committed-state table must declare four logical records");
        require(startedResult != null, "The STARTED result is absent");
        require(allocationCount.get() == 1,
                "The fresh branch did not allocate exactly one RepositoryId");
        require(startedResult.repositoryId().value().toString()
                        .equals(startedResult.repositoryId().value().toString().toLowerCase()),
                "The allocated RepositoryId is not canonical lowercase UUID text");
        require(firstRecording.connectionCount() == 1
                        && firstRecording.transactionsBegun() == 1
                        && firstRecording.commits() == 1
                        && firstRecording.rollbacks() == 0,
                "Fresh begin did not use exactly one committed SQLite transaction");
        require(firstRecording.dml().size() == 5
                        && firstRecording.hasDml("insert", "namespace_repository_catalog")
                        && firstRecording.hasDml(
                                "insert", "namespace_stable_sibling_reservation")
                        && firstRecording.dmlCount(
                                "insert", "current_repository_permission_grant") == 2
                        && firstRecording.hasDml("insert", WAL_TABLE),
                "Fresh begin did not issue exactly the aggregate/reservation/two-grant/WAL DML");
        require(firstRecording.dmlConnectionCount() == 1,
                "Atomic begin DML crossed more than one SQLite connection");
        int walRead = firstRecording.firstSqlIndex(
                JdbcOperationKind.READ, WAL_TABLE);
        int allocation = firstRecording.firstIndex(JdbcOperationKind.ALLOCATION);
        int parentRead = firstRecording.firstSqlIndex(
                JdbcOperationKind.READ, "namespace_group_catalog");
        int preflight = firstRecording.firstSqlIndexContainingAll(
                JdbcOperationKind.READ,
                List.of(
                        "catalog_repository",
                        "namespace_sibling_reservation",
                        "namespace_stable_sibling_reservation"));
        int firstDml = firstRecording.firstDmlIndex();
        require(walRead < allocation
                        && allocation < parentRead
                        && parentRead < preflight
                        && preflight < firstDml,
                "Fresh begin did not follow absent-key -> allocate -> route -> preflight -> DML");

        CreationSnapshot state = readCreationSnapshot();
        require(state.aggregate().repositoryId().equals(
                        startedResult.repositoryId().value().toString())
                        && state.aggregate().parentGroupId().equals(
                                parentGroupId.value().toString())
                        && state.aggregate().repositoryName().equals(
                                command.repositoryName().value())
                        && "VANILLA".equals(state.aggregate().repositoryKind())
                        && "RECOVERY_REQUIRED".equals(state.aggregate().repositoryState()),
                "The committed Repository aggregate facts differ");
        require(state.reservation().parentGroupId().equals(parentGroupId.value().toString())
                        && state.reservation().admittedName().equals(
                                command.repositoryName().value())
                        && "REPOSITORY".equals(state.reservation().ownerType())
                        && state.reservation().ownerId().equals(
                                startedResult.repositoryId().value().toString()),
                "The stable sibling reservation facts differ");
        List<GrantRow> expectedGrants = List.of(
                new GrantRow(principalId.toString(), "REPOSITORY_PUSH"),
                new GrantRow(principalId.toString(), "REPOSITORY_READ"));
        require(expectedGrants.equals(state.grants()),
                "The creator does not have exactly READ and PUSH by stable RepositoryId");
    }

    void requireWal(DataTable table) throws SQLException {
        require(table.asMaps().size() == 2,
                "The WAL table must declare request and exact-result fact groups");
        WalSnapshot wal = readCreationSnapshot().wal();
        Fingerprint expectedFingerprint = fingerprintCalls.getFirst().fingerprint();
        require(wal.idempotencyKey().equals(command.idempotencyKey().toString())
                        && wal.contractVersion() == 1
                        && wal.requestFingerprint().equals(expectedFingerprint.value())
                        && wal.principalId().equals(principalId.toString())
                        && wal.parentGroupId().equals(parentGroupId.value().toString())
                        && wal.repositoryName().equals(command.repositoryName().value())
                        && "VANILLA".equals(wal.repositoryKind())
                        && wal.repositoryId().equals(
                                startedResult.repositoryId().value().toString())
                        && wal.canonicalRoute().equals(
                                parentRoute + "/" + command.repositoryName().value())
                        && "INTENT".equals(wal.status())
                        && "RECOVERY_REQUIRED".equals(wal.resultRepositoryState())
                        && wal.revision() == 1L
                        && wal.blockedReason() == null,
                "The WAL INTENT does not preserve the exact request and recovery result");
        requireWalSchemaContract();
    }

    void requireStartedResult(DataTable table) {
        Map<String, String> expected = onlyRow(table, "STARTED recovery result");
        require(startedEmissionCount == 1 && startedCommitVisibleAtEmission,
                "The STARTED result was not emitted exactly once after commit");
        require("STARTED".equals(requireFact(expected, "outcome"))
                        && startedResult.outcome().name().equals("STARTED")
                        && requireFact(expected, "parent GroupId")
                                .equals(startedResult.parentGroupId().value().toString())
                        && requireFact(expected, "exact RepositoryName")
                                .equals(startedResult.repositoryName().value())
                        && requireFact(expected, "RepositoryKind")
                                .equals(startedResult.repositoryKind().name())
                        && requireFact(expected, "RepositoryState")
                                .equals(startedResult.repositoryState().name())
                        && requireFact(expected, "canonical route")
                                .equals(startedResult.canonicalRoute()),
                "The STARTED recovery result fields differ");
        require(firstRecording.firstIndex(JdbcOperationKind.COMMIT)
                        < firstRecording.firstIndex(JdbcOperationKind.EMISSION),
                "STARTED was observed before SQLite commit");
    }

    void discardFirstApplicationInstances() {
        require(startedResult != null,
                "The first process manager cannot be discarded before STARTED");
        require(System.identityHashCode(useCase) == firstUseCaseIdentity
                        && System.identityHashCode(fingerprintAdapter)
                                == firstFingerprintAdapterIdentity
                        && System.identityHashCode(beginTransaction)
                                == firstBeginTransactionIdentity,
                "The active first application instances differ from the recorded instances");
        beginTransaction.close();
        beginTransaction = null;
        fingerprintAdapter = null;
        useCase = null;
        firstApplicationInstancesDiscarded = true;
    }

    void reconstructApplicationInstances() {
        require(firstApplicationInstancesDiscarded,
                "The first application instances must be discarded before reconstruction");
        require(beginTransaction == null && fingerprintAdapter == null && useCase == null,
                "A first application instance remains active during reconstruction");
        require(initialDirectJdbcUrl.equals(directJdbcUrl),
                "The SQLite file identity changed before reconstruction");
        int allocationsBeforeReconstruction = allocationCount.get();
        beginTransaction = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                recordingDriver.recordingUrl(),
                DATABASE_THREAD_CAP,
                DATABASE_QUEUE_CAP,
                this::allocateRepositoryId);
        freshBeginTransactionIdentity = System.identityHashCode(beginTransaction);
        require(freshBeginTransactionIdentity != firstBeginTransactionIdentity,
                "The SQLite begin adapter was not reconstructed as a fresh instance");
        beginTransaction.initialize().block();
        installApplicationInstances(
                new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint());
        freshFingerprintAdapterIdentity = System.identityHashCode(fingerprintAdapter);
        freshUseCaseIdentity = System.identityHashCode(useCase);
        require(freshFingerprintAdapterIdentity != firstFingerprintAdapterIdentity
                        && freshUseCaseIdentity != firstUseCaseIdentity,
                "The fingerprint adapter or process manager was not reconstructed freshly");
        require(allocationCount.get() == allocationsBeforeReconstruction,
                "Reconstruction allocated a RepositoryId");
        freshApplicationInstancesReconstructed = true;
    }

    void replay() {
        require(freshApplicationInstancesReconstructed,
                "Exact replay must use reconstructed application instances");
        int allocationsBeforeReplay = allocationCount.get();
        recordingDriver.reset();
        replayedResult = useCase.execute(command)
                .doOnNext(result -> {
                    replayedEmissionCount++;
                    replayCommitVisibleAtEmission = recordingDriver.commitCount() == 1;
                    recordingDriver.recordExternal(JdbcOperationKind.EMISSION);
                })
                .block();
        replayRecording = recordingDriver.snapshot();
        require(allocationCount.get() == allocationsBeforeReplay,
                "Exact replay allocated another RepositoryId");
    }

    void requireSecondAuthorization(String expectedCapability) {
        require(capability.equals(expectedCapability),
                "The replay capability differs from the configured capability");
        require(authorizationCalls.size() == 2,
                "Exact replay did not perform a fresh second authorization");
        AuthorizationCall call = authorizationCalls.get(1);
        require(principalId.toString().equals(call.principalId())
                        && parentGroupId.equals(call.parentGroupId())
                        && call.parentGroupId() != null,
                "Replay authorization did not use exact current stable-parent facts");
        require(replayRecording.firstIndex(JdbcOperationKind.AUTHORIZATION)
                        < replayRecording.firstIndex(JdbcOperationKind.AUTHORIZATION_RESOLVED)
                        && replayRecording.firstIndex(JdbcOperationKind.AUTHORIZATION_RESOLVED)
                                < replayRecording.firstIndex(
                                        JdbcOperationKind.TRANSACTION_BEGIN),
                "Replay production authorization did not resolve before the SQLite snapshot");
    }

    void requireFreshFingerprintVector(int expectedByteLength, String expectedDigest) {
        require(fingerprintCalls.size() == 2,
                "Exact replay did not recompute the fingerprint exactly once");
        require(expectedCanonicalBytes != null
                        && expectedCanonicalBytes.length == expectedByteLength
                        && expectedDigest.equals(expectedCanonicalDigest),
                "The replay vector declaration differs from the frozen canonical vector");
        FingerprintCall first = fingerprintCalls.getFirst();
        FingerprintCall second = fingerprintCalls.get(1);
        require(first.adapterIdentity() == firstFingerprintAdapterIdentity
                        && second.adapterIdentity() == freshFingerprintAdapterIdentity
                        && first.adapterIdentity() != second.adapterIdentity(),
                "Replay did not use a fresh request-fingerprint adapter instance");
        require(first.facts().equals(second.facts())
                        && first.fingerprint().equals(second.fingerprint())
                        && second.fingerprint().contractVersion() == 1
                        && expectedDigest.equals(second.fingerprint().value()),
                "The fresh adapter did not reproduce the exact canonical vector digest");
    }

    void requireOneReplaySnapshot() {
        require(replayRecording.connectionCount() == 1
                        && replayRecording.transactionsBegun() == 1
                        && replayRecording.commits() == 1
                        && replayRecording.rollbacks() == 0,
                "Exact replay did not validate through one SQLite snapshot transaction");
        for (String table : List.of(
                WAL_TABLE,
                "namespace_group_catalog",
                "namespace_repository_catalog",
                "namespace_stable_sibling_reservation",
                "current_repository_permission_grant")) {
            require(replayRecording.readsTable(table),
                    "Exact replay did not validate " + table);
        }
        require(replayRecording.firstIndex(JdbcOperationKind.TRANSACTION_BEGIN)
                        < replayRecording.firstReadIndex()
                        && replayRecording.lastReadIndex()
                                < replayRecording.firstIndex(JdbcOperationKind.COMMIT),
                "Replay validation reads were not enclosed by one snapshot transaction");
    }

    void requireReplayedResult(String replayed, String started) {
        require("REPLAYED".equals(replayed) && "STARTED".equals(started),
                "The scenario result labels differ");
        require(replayedEmissionCount == 1 && replayCommitVisibleAtEmission,
                "REPLAYED was not emitted exactly once after snapshot commit");
        require(replayedResult.outcome().name().equals("REPLAYED")
                        && startedResult.repositoryId().equals(replayedResult.repositoryId())
                        && startedResult.parentGroupId().equals(replayedResult.parentGroupId())
                        && startedResult.repositoryName().equals(replayedResult.repositoryName())
                        && startedResult.repositoryKind() == replayedResult.repositoryKind()
                        && startedResult.repositoryState() == replayedResult.repositoryState()
                        && startedResult.canonicalRoute().equals(
                                replayedResult.canonicalRoute()),
                "REPLAYED recovery fields differ from STARTED");
        require(replayRecording.firstIndex(JdbcOperationKind.COMMIT)
                        < replayRecording.firstIndex(JdbcOperationKind.EMISSION),
                "REPLAYED was observed before snapshot commit");
    }

    void requireZeroReplayDml(DataTable table) throws SQLException {
        require(replayRecording.dml().isEmpty(),
                "Exact replay executed insert, update, or delete SQL");
        require(allocationCount.get() == 1,
                "Exact replay changed the one-allocation count");
        Map<String, Integer> expected = table.asMaps().stream().collect(
                java.util.stream.Collectors.toMap(
                        row -> requireFact(row, "durable record"),
                        row -> Integer.parseInt(requireFact(row, "exact count"))));
        TargetCounts counts = readTargetCounts(startedResult.repositoryId().value());
        require(expected.get("Repository aggregate") == counts.repositories()
                        && expected.get("stable sibling reservation")
                                == counts.reservations()
                        && expected.get("creator direct Repository grants") == counts.grants()
                        && expected.get("VANILLA Repository creation WAL INTENT")
                                == counts.walIntents(),
                "Post-replay target counts differ or contain duplicates");
    }

    void requireNoForbiddenWrites() throws SQLException {
        for (JdbcRecording recording : List.of(firstRecording, replayRecording)) {
            for (String table : FORBIDDEN_WRITE_TABLES) {
                require(!recording.hasAnyDml(table),
                        "Online begin/replay wrote forbidden table " + table);
            }
        }
        require(forbiddenBaseline.equals(readForbiddenSnapshot()),
                "Legacy, provisioning, or governance state changed across begin/replay");
    }

    void requireNoExternalOrReadinessBoundary() throws SQLException {
        List<? extends Class<?>> collaborators = Stream.of(
                        OnlineVanillaRepositoryCreationUseCase.class.getDeclaredFields())
                .filter(field -> !java.lang.reflect.Modifier.isStatic(field.getModifiers()))
                .map(field -> field.getType())
                .toList();
        require(collaborators.equals(List.of(
                        GroupCatalogAuthorizationPort.class,
                        OnlineVanillaRepositoryCreationFingerprintPort.class,
                        OnlineVanillaRepositoryCreationBeginPort.class)),
                "The online process manager has an SSH, Git, readiness, governance, or legacy collaborator");
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM namespace_repository_catalog
                             WHERE repository_id = ?
                               AND repository_state = 'READY'),
                            (SELECT COUNT(*)
                             FROM vanilla_repository_creation_wal
                             WHERE idempotency_key = ?
                               AND result_repository_state = 'READY'),
                            (SELECT COUNT(*)
                             FROM vanilla_repository_provisioning
                             WHERE repository_id = ?),
                            (SELECT COUNT(*)
                             FROM repository_governance_metadata
                             WHERE repository_id = ?)
                        """)) {
            String repositoryId = startedResult.repositoryId().value().toString();
            statement.setString(1, repositoryId);
            statement.setString(2, command.idempotencyKey().toString());
            statement.setString(3, repositoryId);
            statement.setString(4, repositoryId);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 0
                                && result.getInt(2) == 0
                                && result.getInt(3) == 0
                                && result.getInt(4) == 0
                                && !result.next(),
                        "READY, provisioning, or governance state was inferred or persisted");
            }
        }
    }

    private void installApplicationInstances(
            OnlineVanillaRepositoryCreationFingerprintPort adapter) {
        OnlineVanillaRepositoryCreationFingerprintPort installed =
                Objects.requireNonNull(adapter, "adapter");
        fingerprintAdapter = installed;
        OnlineVanillaRepositoryCreationFingerprintPort recordedFingerprint = facts ->
                installed.fingerprint(facts).doOnNext(value -> {
                    recordingDriver.recordExternal(JdbcOperationKind.FINGERPRINT);
                    fingerprintCalls.add(new FingerprintCall(
                            facts,
                            value,
                            System.identityHashCode(installed),
                            installed.getClass()));
                });
        useCase = new OnlineVanillaRepositoryCreationUseCase(
                recordedAuthorization, recordedFingerprint, beginTransaction);
    }

    private static String sha256Hex(byte[] canonicalBytes) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonicalBytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException(
                    "The required SHA-256 provider is unavailable", failure);
        }
    }

    private static String classFileText(Class<?> type) {
        String resource = "/" + type.getName().replace('.', '/') + ".class";
        try (InputStream input = type.getResourceAsStream(resource)) {
            require(input != null, "The fingerprint adapter class bytes are unavailable");
            return new String(input.readAllBytes(), StandardCharsets.ISO_8859_1);
        } catch (IOException failure) {
            throw new AssertionError("Cannot inspect the fingerprint adapter class bytes", failure);
        }
    }

    private UUID allocateRepositoryId() {
        recordingDriver.recordExternal(JdbcOperationKind.ALLOCATION);
        allocationCount.incrementAndGet();
        return UUID.randomUUID();
    }

    private void insertMigratedParent(List<String> routeSegments) throws SQLException {
        try (Connection connection = openFixtureConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement legacyGroup = connection.prepareStatement(
                            "INSERT INTO namespace_group(path, parent_path) VALUES (?, ?)");
                    PreparedStatement stableGroup = connection.prepareStatement("""
                            INSERT INTO namespace_group_catalog(
                                group_id, slug, scope, parent_group_id, canonical_route)
                            VALUES (?, ?, ?, ?, ?)
                            """);
                    PreparedStatement stableReservation = connection.prepareStatement("""
                            INSERT INTO namespace_stable_sibling_reservation(
                                parent_group_id, admitted_name, owner_type, owner_id)
                            VALUES (?, ?, 'GROUP', ?)
                            """);
                    PreparedStatement routeReservation = connection.prepareStatement("""
                            INSERT INTO namespace_sibling_reservation(
                                parent_scope, sibling_slug)
                            VALUES (?, ?)
                            """)) {
                String previous = null;
                for (int length = 1; length <= routeSegments.size(); length++) {
                    String current = String.join("/", routeSegments.subList(0, length));
                    legacyGroup.setString(1, current);
                    if (previous == null) {
                        legacyGroup.setNull(2, Types.VARCHAR);
                    } else {
                        legacyGroup.setString(2, previous);
                    }
                    require(legacyGroup.executeUpdate() == 1,
                            "The migrated legacy group hierarchy was not inserted");
                    previous = current;
                }

                stableGroup.setString(1, ROOT_GROUP_ID.toString());
                stableGroup.setString(2, routeSegments.getFirst());
                stableGroup.setString(3, "INSTALLATION_ROOT");
                stableGroup.setNull(4, Types.VARCHAR);
                stableGroup.setString(5, routeSegments.getFirst());
                require(stableGroup.executeUpdate() == 1,
                        "The stable root Group fixture was not inserted");

                stableGroup.setString(1, parentGroupId.value().toString());
                stableGroup.setString(2, routeSegments.getLast());
                stableGroup.setString(3, ROOT_GROUP_ID.toString());
                stableGroup.setString(4, ROOT_GROUP_ID.toString());
                stableGroup.setString(5, parentRoute);
                require(stableGroup.executeUpdate() == 1,
                        "The stable parent Group fixture was not inserted");

                stableReservation.setString(1, ROOT_GROUP_ID.toString());
                stableReservation.setString(2, routeSegments.getLast());
                stableReservation.setString(3, parentGroupId.value().toString());
                require(stableReservation.executeUpdate() == 1,
                        "The migrated parent stable reservation was not inserted");

                routeReservation.setString(1, routeSegments.getFirst());
                routeReservation.setString(2, routeSegments.getLast());
                require(routeReservation.executeUpdate() == 1,
                        "The migrated parent route reservation was not inserted");
            }
            connection.commit();
        }
    }

    private CreationSnapshot readCreationSnapshot() throws SQLException {
        String repositoryId = startedResult.repositoryId().value().toString();
        AggregateSnapshot aggregate;
        ReservationSnapshot reservation;
        List<GrantRow> grants = new ArrayList<>();
        WalSnapshot wal;
        try (Connection connection = openFixtureConnection()) {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, parent_group_id, repository_name,
                           repository_kind, repository_state
                    FROM namespace_repository_catalog
                    WHERE repository_id = ?
                    """)) {
                statement.setString(1, repositoryId);
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The committed Repository aggregate is absent");
                    aggregate = new AggregateSnapshot(
                            result.getString(1), result.getString(2), result.getString(3),
                            result.getString(4), result.getString(5));
                    require(!result.next(), "The committed Repository aggregate is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT parent_group_id, admitted_name, owner_type, owner_id
                    FROM namespace_stable_sibling_reservation
                    WHERE parent_group_id = ? AND admitted_name = ?
                    """)) {
                statement.setString(1, parentGroupId.value().toString());
                statement.setString(2, command.repositoryName().value());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The stable Repository reservation is absent");
                    reservation = new ReservationSnapshot(
                            result.getString(1), result.getString(2),
                            result.getString(3), result.getString(4));
                    require(!result.next(), "The stable Repository reservation is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, permission
                    FROM current_repository_permission_grant
                    WHERE repository_id = ?
                    ORDER BY principal_id, permission
                    """)) {
                statement.setString(1, repositoryId);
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
                statement.setString(1, command.idempotencyKey().toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The VANILLA creation WAL INTENT is absent");
                    wal = new WalSnapshot(
                            result.getString(1), result.getInt(2), result.getString(3),
                            result.getString(4), result.getString(5), result.getString(6),
                            result.getString(7), result.getString(8), result.getString(9),
                            result.getString(10), result.getString(11), result.getLong(12),
                            result.getString(13));
                    require(!result.next(), "The VANILLA creation WAL INTENT is duplicated");
                }
            }
        }
        return new CreationSnapshot(aggregate, reservation, List.copyOf(grants), wal);
    }

    private TargetCounts readTargetCounts(UUID repositoryId) throws SQLException {
        String repositoryIdText = repositoryId == null ? "" : repositoryId.toString();
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*)
                             FROM namespace_repository_catalog
                             WHERE parent_group_id = ? AND repository_name = ?),
                            (SELECT COUNT(*)
                             FROM namespace_stable_sibling_reservation
                             WHERE parent_group_id = ? AND admitted_name = ?
                               AND owner_type = 'REPOSITORY'),
                            (SELECT COUNT(*)
                             FROM current_repository_permission_grant
                             WHERE principal_id = ? AND repository_id = ?),
                            (SELECT COUNT(*)
                             FROM vanilla_repository_creation_wal
                             WHERE idempotency_key = ? AND status = 'INTENT')
                        """)) {
            statement.setString(1, parentGroupId.value().toString());
            statement.setString(2, command.repositoryName().value());
            statement.setString(3, parentGroupId.value().toString());
            statement.setString(4, command.repositoryName().value());
            statement.setString(5, principalId.toString());
            statement.setString(6, repositoryIdText);
            statement.setString(7, command.idempotencyKey().toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next() && !result.isAfterLast(),
                        "Target-state counts are unavailable");
                TargetCounts counts = new TargetCounts(
                        result.getInt(1), result.getInt(2), result.getInt(3), result.getInt(4));
                require(!result.next(), "Target-state counts are ambiguous");
                return counts;
            }
        }
    }

    private void requireNoForbiddenTargetRows() throws SQLException {
        String route = parentRoute + "/" + command.repositoryName().value();
        try (Connection connection = openFixtureConnection();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM catalog_repository
                             WHERE (group_path = ? AND name = ?) OR canonical_path = ?),
                            (SELECT COUNT(*) FROM namespace_sibling_reservation
                             WHERE parent_scope = ? AND sibling_slug = ?),
                            (SELECT COUNT(*) FROM vanilla_repository_provisioning
                             WHERE canonical_path = ?),
                            (SELECT COUNT(*) FROM repository_governance_metadata)
                        """)) {
            statement.setString(1, parentRoute);
            statement.setString(2, command.repositoryName().value());
            statement.setString(3, route);
            statement.setString(4, parentRoute);
            statement.setString(5, command.repositoryName().value());
            statement.setString(6, route);
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 0
                                && result.getInt(2) == 0
                                && result.getInt(3) == 0
                                && result.getInt(4) == 0
                                && !result.next(),
                        "A forbidden target row exists before online begin");
            }
        }
    }

    private ForbiddenSnapshot readForbiddenSnapshot() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = openFixtureConnection()) {
            appendRows(connection, rows, "catalog_repository", """
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository ORDER BY repository_id
                    """);
            appendRows(connection, rows, "namespace_sibling_reservation", """
                    SELECT parent_scope, sibling_slug
                    FROM namespace_sibling_reservation ORDER BY parent_scope, sibling_slug
                    """);
            appendRows(connection, rows, "vanilla_repository_provisioning", """
                    SELECT repository_id, canonical_path, principal_id, key_fingerprint
                    FROM vanilla_repository_provisioning ORDER BY repository_id
                    """);
            appendRows(connection, rows, "repository_governance_metadata", """
                    SELECT repository_id, lifetime_governance_family, write_state
                    FROM repository_governance_metadata ORDER BY repository_id
                    """);
        }
        return new ForbiddenSnapshot(List.copyOf(rows));
    }

    private static void appendRows(
            Connection connection, List<String> rows, String table, String sql)
            throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            int columns = result.getMetaData().getColumnCount();
            while (result.next()) {
                StringBuilder row = new StringBuilder(table);
                for (int column = 1; column <= columns; column++) {
                    row.append('|').append(result.getString(column));
                }
                rows.add(row.toString());
            }
        }
    }

    private void requireWalSchemaContract() throws SQLException {
        List<String> columns = new ArrayList<>();
        String tableSql;
        List<String> indexColumns = new ArrayList<>();
        List<String> triggerSql = new ArrayList<>();
        try (Connection connection = openFixtureConnection()) {
            try (Statement statement = connection.createStatement();
                    ResultSet result = statement.executeQuery(
                            "PRAGMA table_info('vanilla_repository_creation_wal')")) {
                while (result.next()) {
                    columns.add(result.getString("name"));
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT sql FROM sqlite_schema
                    WHERE type = 'table' AND name = 'vanilla_repository_creation_wal'
                    """)) {
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The WAL table definition is absent");
                    tableSql = result.getString(1);
                    require(!result.next(), "The WAL table definition is ambiguous");
                }
            }
            try (Statement statement = connection.createStatement();
                    ResultSet result = statement.executeQuery(
                            "PRAGMA index_info('vanilla_repository_creation_reconciliation')")) {
                while (result.next()) {
                    indexColumns.add(result.getString("name"));
                }
            }
            try (Statement statement = connection.createStatement();
                    ResultSet result = statement.executeQuery("""
                            SELECT sql FROM sqlite_schema
                            WHERE type = 'trigger'
                              AND tbl_name = 'vanilla_repository_creation_wal'
                            ORDER BY name
                            """)) {
                while (result.next()) {
                    triggerSql.add(result.getString(1));
                }
            }
        }
        require(columns.equals(List.of(
                        "idempotency_key",
                        "contract_version",
                        "request_fingerprint",
                        "principal_id",
                        "parent_group_id",
                        "repository_name",
                        "repository_kind",
                        "repository_id",
                        "canonical_route",
                        "status",
                        "result_repository_state",
                        "revision",
                        "blocked_reason")),
                "The WAL columns differ from the approved minimal contract");
        String normalized = tableSql.toUpperCase().replaceAll("\\s+", "");
        require(normalized.contains("LENGTH(REQUEST_FINGERPRINT)=71")
                        && normalized.contains("SUBSTR(REQUEST_FINGERPRINT,1,7)='SHA256:'")
                        && normalized.contains("NOTGLOB'*[^0-9A-F]*'")
                        && normalized.contains("STATUSIN('INTENT','COMPLETED','BLOCKED')")
                        && normalized.contains("STATUS='INTENT'ANDREVISION=1")
                        && normalized.contains("RESULT_REPOSITORY_STATE='READY'")
                        && normalized.contains("RESULT_REPOSITORY_STATE='RECOVERY_REQUIRED'"),
                "The WAL SHA/status/result-state/revision checks differ");
        require(indexColumns.equals(List.of("status", "repository_id")),
                "The bounded reconciliation index differs");
        String guards = String.join("\n", triggerSql).toLowerCase();
        for (String immutable : List.of(
                "idempotency_key",
                "contract_version",
                "request_fingerprint",
                "principal_id",
                "parent_group_id",
                "repository_name",
                "repository_kind",
                "repository_id",
                "canonical_route")) {
            require(guards.contains(immutable),
                    "The WAL immutability guards omit " + immutable);
        }
        require(guards.contains("new.revision")
                        && guards.contains("old.revision + 1")
                        && guards.contains("before delete"),
                "The WAL monotonic-revision or retention guard is absent");
    }

    private Connection openFixtureConnection() throws SQLException {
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

    private static String requireFact(Map<String, String> row, String key) {
        return requireText(row.get(key), key);
    }

    private static String requireText(String value, String subject) {
        require(value != null && !value.isBlank(), subject + " must not be blank");
        return value;
    }

    private static UUID requireCanonicalUuid(String raw, String subject) {
        try {
            UUID parsed = UUID.fromString(raw);
            require(parsed.toString().equals(raw), subject + " must use canonical UUID text");
            return parsed;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a canonical UUID", failure);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Override
    public void close() throws Exception {
        if (beginTransaction != null) {
            beginTransaction.close();
            beginTransaction = null;
        }
        if (catalogSchema != null) {
            catalogSchema.close();
            catalogSchema = null;
        }
        if (principalRepository != null) {
            principalRepository.close();
            principalRepository = null;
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
            Facts facts, Fingerprint fingerprint, int adapterIdentity, Class<?> adapterType) {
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
    }

    private record CreationSnapshot(
            AggregateSnapshot aggregate,
            ReservationSnapshot reservation,
            List<GrantRow> grants,
            WalSnapshot wal) {
    }

    private record TargetCounts(int repositories, int reservations, int grants, int walIntents) {
    }

    private record ForbiddenSnapshot(List<String> rows) {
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

        long dmlConnectionCount() {
            return dml().stream().map(JdbcOperation::connectionId).distinct().count();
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
            return operations.stream().anyMatch(operation -> operation.kind() == JdbcOperationKind.READ
                    && containsTable(operation.sql(), table));
        }

        boolean hasDml(String operation, String table) {
            return dmlCount(operation, table) > 0;
        }

        long dmlCount(String operation, String table) {
            JdbcOperationKind kind = JdbcOperationKind.valueOf(operation.toUpperCase());
            return dml().stream().filter(item -> item.kind() == kind
                    && containsTable(item.sql(), table)).count();
        }

        boolean hasAnyDml(String table) {
            return dml().stream().anyMatch(item -> containsTable(item.sql(), table));
        }

        int firstIndex(JdbcOperationKind kind) {
            for (int index = 0; index < operations.size(); index++) {
                if (operations.get(index).kind() == kind) {
                    return index;
                }
            }
            return Integer.MAX_VALUE;
        }

        int firstSqlIndex(JdbcOperationKind kind, String table) {
            for (int index = 0; index < operations.size(); index++) {
                JdbcOperation operation = operations.get(index);
                if (operation.kind() == kind && containsTable(operation.sql(), table)) {
                    return index;
                }
            }
            return Integer.MAX_VALUE;
        }

        int firstSqlIndexContainingAll(JdbcOperationKind kind, List<String> tables) {
            for (int index = 0; index < operations.size(); index++) {
                JdbcOperation operation = operations.get(index);
                if (operation.kind() == kind
                        && tables.stream().allMatch(table -> containsTable(operation.sql(), table))) {
                    return index;
                }
            }
            return Integer.MAX_VALUE;
        }

        int firstDmlIndex() {
            for (int index = 0; index < operations.size(); index++) {
                JdbcOperationKind kind = operations.get(index).kind();
                if (kind == JdbcOperationKind.INSERT
                        || kind == JdbcOperationKind.UPDATE
                        || kind == JdbcOperationKind.DELETE) {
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
            return operations.stream().filter(operation -> operation.kind() == kind).count();
        }

        private static boolean containsTable(String sql, String table) {
            if (sql == null) {
                return false;
            }
            Pattern tableName = Pattern.compile(
                    "(?s).*\\b" + Pattern.quote(table) + "\\b.*",
                    Pattern.CASE_INSENSITIVE);
            return tableName.matcher(sql).matches();
        }
    }

    /** JDBC proxy recording only production adapter connections for this scenario. */
    private static final class RecordingSqliteDriver implements Driver, AutoCloseable {

        private static final String PREFIX = "jdbc:req-sqlite-011:";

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
            RecordingSqliteDriver recording = new RecordingSqliteDriver(sqlite, directUrl);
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
                if (name.equals("prepareStatement") && arguments != null
                        && arguments.length > 0 && arguments[0] instanceof String sql) {
                    PreparedStatement prepared = (PreparedStatement) invoke(
                            delegateConnection, method, arguments);
                    return proxyStatement(prepared, PreparedStatement.class, connectionId, sql);
                }
                if (name.equals("createStatement")) {
                    Statement statement = (Statement) invoke(delegateConnection, method, arguments);
                    return proxyStatement(statement, Statement.class, connectionId, null);
                }
                if (name.equals("setAutoCommit") && arguments != null
                        && arguments.length == 1 && Boolean.FALSE.equals(arguments[0])) {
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
                    Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, handler);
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
                    if (sql == null && arguments != null && arguments.length > 0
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
                    Statement.class.getClassLoader(), new Class<?>[] {contract}, handler);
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
