package works.magrathea.git.reqsqlite012.acceptance;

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
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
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
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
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
import works.magrathea.git.namespace.catalog.infrastructure.JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationBeginPort.Request;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationIntegrityException;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCreationIntegrityException.Reason;

/** Real-file acceptance harness for the three independent REQ-SQLITE-012 conflicts. */
final class SqliteOnlineVanillaCreationConflictHarness implements AutoCloseable {

    private static final int CASE_COUNT = 3;
    private static final int DATABASE_THREAD_CAP = 1;
    private static final int DATABASE_QUEUE_CAP = 8;
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000012");
    private static final String ORIGINAL_PARENT_ROLE = "original";
    private static final String ALTERNATE_PARENT_ROLE = "alternate";
    private static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";
    private static final String EXPECTED_OPERATION = "CREATE_VANILLA_REPOSITORY";
    private static final int EXPECTED_CONTRACT_VERSION = 1;
    private static final String EXPECTED_KIND = "VANILLA";
    private static final String EXPECTED_RETAINED_FINGERPRINT =
            "sha256:487d0154df656cf2fc440e9c51e57cb116f2db3482b57a56d9ed6c621557ed63";
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final Set<String> EXPECTED_CHANGED_FACTS = Set.of(
            "principal ID", "parent GroupId", "exact RepositoryName");

    private final Map<String, ParentFixture> stableParents = new LinkedHashMap<>();
    private final List<ConflictCase> cases = new ArrayList<>();
    private RetainedFacts retainedFacts;
    private boolean commandsDefined;
    private String configuredCapability;

    void defineStableParents(DataTable table) {
        require(stableParents.isEmpty(), "The stable parents were already defined");
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 2, "REQ-SQLITE-012 requires exactly two stable parents");
        for (Map<String, String> row : rows) {
            String role = requireText(row.get("parent role"), "parent role");
            UUID groupId = requireCanonicalUuid(
                    row.get("stable parent GroupId"), role + " stable parent GroupId");
            String route = requireCanonicalRoute(
                    row.get("current canonical route"), role + " canonical route");
            require(stableParents.put(role, new ParentFixture(role, GroupId.of(groupId), route))
                            == null,
                    "The stable-parent role is duplicated: " + role);
        }
        require(stableParents.keySet().equals(
                        new LinkedHashSet<>(List.of(ORIGINAL_PARENT_ROLE, ALTERNATE_PARENT_ROLE))),
                "The parent roles must be exactly original and alternate in that order");
        ParentFixture original = stableParents.get(ORIGINAL_PARENT_ROLE);
        ParentFixture alternate = stableParents.get(ALTERNATE_PARENT_ROLE);
        require(!original.groupId().equals(alternate.groupId()),
                "The original and alternate stable GroupIds must differ");
        require(!original.canonicalRoute().equals(alternate.canonicalRoute()),
                "The original and alternate canonical routes must differ");
    }

    void createIndependentCommittedBaselines(DataTable table) throws Exception {
        require(stableParents.size() == 2, "The stable parents must be defined first");
        require(cases.isEmpty(), "The committed baselines were already created");
        Map<String, String> row = onlyRow(table, "retained command facts");
        require(EXPECTED_OPERATION.equals(requireFact(row, "operation")),
                "The retained operation differs from CREATE_VANILLA_REPOSITORY");
        int contractVersion = parseInteger(requireFact(row, "contract version"),
                "retained contract version");
        require(contractVersion == EXPECTED_CONTRACT_VERSION,
                "The retained fingerprint contract version is not 1");
        UUID idempotencyKey = requireCanonicalUuid(
                requireFact(row, "canonical UUID idempotency key"),
                "retained idempotency key");
        UUID principalId = requireCanonicalUuid(
                requireFact(row, "exact principal ID"), "retained principal ID");
        GroupId parentGroupId = GroupId.of(requireCanonicalUuid(
                requireFact(row, "stable parent GroupId"),
                "retained stable parent GroupId"));
        RepositoryName repositoryName =
                new RepositoryName(requireFact(row, "exact RepositoryName"));
        require(EXPECTED_KIND.equals(requireFact(row, "RepositoryKind")),
                "The retained RepositoryKind is not VANILLA");
        String retainedFingerprint = requireFact(row, "retained request fingerprint");
        require(EXPECTED_RETAINED_FINGERPRINT.equals(retainedFingerprint),
                "The retained request fingerprint differs from the frozen v1 vector");
        require(parentGroupId.equals(stableParents.get(ORIGINAL_PARENT_ROLE).groupId()),
                "The retained stable parent does not equal the original stable parent");

        retainedFacts = new RetainedFacts(
                idempotencyKey,
                principalId,
                parentGroupId,
                repositoryName,
                retainedFingerprint);
        try {
            for (int index = 0; index < CASE_COUNT; index++) {
                cases.add(ConflictCase.create(
                        index + 1, List.copyOf(stableParents.values()), retainedFacts));
            }
        } catch (Exception | Error failure) {
            closeSuppressing(failure);
            throw failure;
        }
    }

    void requireExactCommittedBaselineState() throws Exception {
        requireIndependentCases();
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireExactCommittedBaselineState();
        }
    }

    void requireRetainedRecoveryResult(String expectedRoute) {
        requireIndependentCases();
        require(expectedRoute.equals(
                        stableParents.get(ORIGINAL_PARENT_ROLE).canonicalRoute()
                                + "/" + retainedFacts.repositoryName().value()),
                "The declared retained canonical route differs from the original facts");
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireRetainedRecoveryResult(expectedRoute);
        }
    }

    void defineIndependentChangedCommands(DataTable table) {
        requireIndependentCases();
        require(!commandsDefined, "The changed commands were already defined");
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == CASE_COUNT,
                "REQ-SQLITE-012 requires exactly three independent changed commands");
        Set<String> labels = new LinkedHashSet<>();
        for (int index = 0; index < rows.size(); index++) {
            Map<String, String> row = rows.get(index);
            String changedFact = requireFact(row, "changed canonical fact");
            require(labels.add(changedFact), "A changed canonical fact is duplicated");
            UUID idempotencyKey = requireCanonicalUuid(
                    requireFact(row, "canonical UUID idempotency key"),
                    changedFact + " idempotency key");
            UUID principalId = requireCanonicalUuid(
                    requireFact(row, "exact principal ID"),
                    changedFact + " principal ID");
            GroupId parentGroupId = GroupId.of(requireCanonicalUuid(
                    requireFact(row, "stable parent GroupId"),
                    changedFact + " stable parent GroupId"));
            RepositoryName repositoryName =
                    new RepositoryName(requireFact(row, "exact RepositoryName"));
            ChangedCommand changed = new ChangedCommand(
                    changedFact,
                    new OnlineVanillaRepositoryCreationCommand(
                            idempotencyKey, principalId, parentGroupId, repositoryName));
            cases.get(index).assignChangedCommand(changed);
        }
        require(labels.equals(new LinkedHashSet<>(List.of(
                        "principal ID", "parent GroupId", "exact RepositoryName"))),
                "The conflict matrix must change principal, parent, and name in that order");
        require(labels.equals(EXPECTED_CHANGED_FACTS),
                "The conflict matrix changed an unsupported canonical fact");
        commandsDefined = true;
    }

    void requireExactlyOneNamedFactChanges() {
        requireCommandsDefined();
        ParentFixture original = stableParents.get(ORIGINAL_PARENT_ROLE);
        ParentFixture alternate = stableParents.get(ALTERNATE_PARENT_ROLE);
        for (ConflictCase conflictCase : cases) {
            ChangedCommand changed = conflictCase.changedCommand();
            OnlineVanillaRepositoryCreationCommand command = changed.command();
            require(command.idempotencyKey().equals(retainedFacts.idempotencyKey()),
                    changed.changedFact() + " changed the idempotency key");
            boolean principalChanged = !command.principalId().equals(retainedFacts.principalId());
            boolean parentChanged = !command.parentGroupId().equals(retainedFacts.parentGroupId());
            boolean nameChanged = !command.repositoryName().equals(retainedFacts.repositoryName());
            int changedCount = (principalChanged ? 1 : 0)
                    + (parentChanged ? 1 : 0)
                    + (nameChanged ? 1 : 0);
            require(changedCount == 1,
                    changed.changedFact() + " does not change exactly one canonical fact");
            require(principalChanged == "principal ID".equals(changed.changedFact())
                            && parentChanged == "parent GroupId".equals(changed.changedFact())
                            && nameChanged == "exact RepositoryName".equals(changed.changedFact()),
                    "The named changed fact does not match the actual command difference");
            require(parentChanged
                            ? command.parentGroupId().equals(alternate.groupId())
                            : command.parentGroupId().equals(original.groupId()),
                    changed.changedFact() + " uses an unknown stable parent");
        }
    }

    void installFreshAuthorizedApplicationInstances(String capability) throws Exception {
        requireCommandsDefined();
        configuredCapability = requireText(capability, "authorization capability");
        require(REQUIRED_CAPABILITY.equals(configuredCapability),
                "REQ-SQLITE-012 requires CREATE_REPOSITORY authorization");
        for (ConflictCase conflictCase : cases) {
            conflictCase.installFreshAuthorizedApplication(configuredCapability);
        }
    }

    void capturePreInvocationState() throws Exception {
        requireFreshApplicationsInstalled();
        for (ConflictCase conflictCase : cases) {
            conflictCase.capturePreInvocationState();
        }
    }

    void invokeChangedCommands() throws Exception {
        requireFreshApplicationsInstalled();
        for (ConflictCase conflictCase : cases) {
            conflictCase.invokeChangedCommand();
        }
    }

    void requireAuthorizationBeforeComparison(String capability) {
        require(configuredCapability != null, "Current authorization was not configured");
        require(configuredCapability.equals(capability),
                "The asserted capability differs from the configured capability");
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireAuthorizationBeforeComparison(capability);
        }
    }

    void requireFreshJacksonCoreFingerprints(String prefix) {
        require("sha256:".equals(prefix), "The required fingerprint prefix is not sha256:");
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireFreshJacksonCoreFingerprint(prefix);
        }
    }

    void requireFingerprintsDiffer(String retainedFingerprint) {
        require(retainedFacts.fingerprint().equals(retainedFingerprint),
                "The asserted retained fingerprint differs from the committed baseline");
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireFingerprintDiffers(retainedFingerprint);
        }
    }

    void requireExactTypedConflicts(String rawReason, String rawIdempotencyKey) {
        Reason reason;
        try {
            reason = Reason.valueOf(rawReason);
        } catch (IllegalArgumentException failure) {
            throw new AssertionError("The declared integrity reason is unknown", failure);
        }
        UUID idempotencyKey = requireCanonicalUuid(rawIdempotencyKey,
                "asserted conflict idempotency key");
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireExactTypedConflict(reason, idempotencyKey);
        }
    }

    void requireZeroResultsAndOnNextSignals() {
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireZeroResultsAndOnNextSignals();
        }
    }

    void requireZeroChangedCommandAllocations() {
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireZeroChangedCommandAllocations();
        }
    }

    void requireZeroDmlAndDownstreamCalls() {
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireZeroDmlAndDownstreamCalls();
        }
    }

    void requireOnlyAuthorizedReadOnlyComparisonPath() {
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireOnlyAuthorizedReadOnlyComparisonPath();
        }
    }

    void requireSanitizedExceptionMessages(String expectedMessage) {
        requireText(expectedMessage, "expected sanitized exception message");
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireSanitizedExceptionMessage(expectedMessage);
        }
    }

    void requireByteIdenticalDatabaseFiles() {
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireByteIdenticalDatabaseFile();
        }
    }

    void requireLogicalStateUnchanged() throws Exception {
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireLogicalStateUnchanged();
        }
    }

    void requireNoFallbackOrReplacementKey() {
        for (ConflictCase conflictCase : cases) {
            conflictCase.requireNoFallbackOrReplacementKey();
        }
    }

    private void requireIndependentCases() {
        require(retainedFacts != null && cases.size() == CASE_COUNT,
                "Three independent production-created baselines are required first");
        require(cases.stream().map(ConflictCase::databasePath).distinct().count() == CASE_COUNT,
                "The conflict cases do not use three independent SQLite files");
    }

    private void requireCommandsDefined() {
        requireIndependentCases();
        require(commandsDefined && cases.stream().allMatch(ConflictCase::hasChangedCommand),
                "All three changed commands must be defined first");
    }

    private void requireFreshApplicationsInstalled() {
        requireCommandsDefined();
        require(configuredCapability != null
                        && cases.stream().allMatch(ConflictCase::freshApplicationInstalled),
                "Fresh authorized application instances must be installed first");
    }

    @Override
    public void close() throws Exception {
        Exception firstFailure = null;
        for (ConflictCase conflictCase : cases) {
            try {
                conflictCase.close();
            } catch (Exception failure) {
                if (firstFailure == null) {
                    firstFailure = failure;
                } else {
                    firstFailure.addSuppressed(failure);
                }
            }
        }
        cases.clear();
        if (firstFailure != null) {
            throw firstFailure;
        }
    }

    private void closeSuppressing(Throwable originalFailure) {
        try {
            close();
        } catch (Exception cleanupFailure) {
            originalFailure.addSuppressed(cleanupFailure);
        }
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

    private static int parseInteger(String value, String subject) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException failure) {
            throw new AssertionError(subject + " is not an integer", failure);
        }
    }

    private static UUID requireCanonicalUuid(String raw, String subject) {
        try {
            UUID parsed = UUID.fromString(raw);
            require(parsed.toString().equals(raw), subject + " must use canonical UUID text");
            return parsed;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a canonical UUID: " + raw, failure);
        }
    }

    private static String requireCanonicalRoute(String raw, String subject) {
        String route = requireText(raw, subject);
        List<String> segments = List.of(route.split("/", -1));
        require(segments.size() >= 2 && segments.stream().noneMatch(String::isBlank),
                subject + " must contain canonical nonblank segments");
        require(route.equals(String.join("/", segments)), subject + " is not canonical");
        return route;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private record ParentFixture(String role, GroupId groupId, String canonicalRoute) {
    }

    private record RetainedFacts(
            UUID idempotencyKey,
            UUID principalId,
            GroupId parentGroupId,
            RepositoryName repositoryName,
            String fingerprint) {

        OnlineVanillaRepositoryCreationCommand command() {
            return new OnlineVanillaRepositoryCreationCommand(
                    idempotencyKey, principalId, parentGroupId, repositoryName);
        }
    }

    private record ChangedCommand(
            String changedFact, OnlineVanillaRepositoryCreationCommand command) {
    }

    /** One independently created real-file baseline and its one changed invocation. */
    private static final class ConflictCase implements AutoCloseable {

        private static final String WAL_TABLE = "vanilla_repository_creation_wal";
        private static final String JACKSON_ADAPTER_SIMPLE_NAME =
                "JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint";
        private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE,
                PosixFilePermission.OWNER_EXECUTE);

        private final int caseNumber;
        private final List<ParentFixture> parents;
        private final RetainedFacts retained;
        private final AtomicInteger allocationCount = new AtomicInteger();
        private final List<AuthorizationCall> authorizationCalls = new ArrayList<>();
        private final List<Set<String>> authorizationResults = new ArrayList<>();
        private final List<FingerprintCall> fingerprintCalls = new ArrayList<>();
        private final List<Request> beginRequests = new ArrayList<>();
        private Path temporaryDirectory;
        private Path databasePath;
        private String directJdbcUrl;
        private RecordingSqliteDriver recordingDriver;
        private SqliteNamespaceCatalogAdapter catalogSchema;
        private SqliteLocalCredentialExchangeRepository baselinePrincipalRepository;
        private SqliteLocalCredentialExchangeRepository changedPrincipalRepository;
        private SqliteOnlineVanillaRepositoryCreationBeginTransaction baselineBeginAdapter;
        private SqliteOnlineVanillaRepositoryCreationBeginTransaction freshBeginAdapter;
        private OnlineVanillaRepositoryCreationFingerprintPort baselineFingerprintAdapter;
        private OnlineVanillaRepositoryCreationFingerprintPort freshFingerprintAdapter;
        private OnlineVanillaRepositoryCreationUseCase baselineUseCase;
        private OnlineVanillaRepositoryCreationUseCase freshUseCase;
        private Result baselineResult;
        private CreationState baselineState;
        private ChangedCommand changed;
        private CreationState preInvocationState;
        private CreationState postInvocationState;
        private byte[] preInvocationBytes;
        private byte[] postInvocationBytes;
        private int allocationsBeforeInvocation;
        private int onNextCount;
        private List<Signal<Result>> signals = List.of();
        private JdbcRecording invocationRecording;
        private boolean freshInstalled;
        private boolean captured;
        private boolean invoked;

        private ConflictCase(
                int caseNumber, List<ParentFixture> parents, RetainedFacts retained) {
            this.caseNumber = caseNumber;
            this.parents = List.copyOf(parents);
            this.retained = retained;
        }

        static ConflictCase create(
                int caseNumber, List<ParentFixture> parents, RetainedFacts retained)
                throws Exception {
            ConflictCase conflictCase = new ConflictCase(caseNumber, parents, retained);
            try {
                conflictCase.createCommittedBaseline();
                return conflictCase;
            } catch (Exception | Error failure) {
                try {
                    conflictCase.close();
                } catch (Exception cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
                throw failure;
            }
        }

        Path databasePath() {
            return databasePath;
        }

        boolean hasChangedCommand() {
            return changed != null;
        }

        ChangedCommand changedCommand() {
            require(changed != null, label() + " changed command is absent");
            return changed;
        }

        boolean freshApplicationInstalled() {
            return freshInstalled;
        }

        void assignChangedCommand(ChangedCommand command) {
            require(changed == null, label() + " changed command was already assigned");
            changed = Objects.requireNonNull(command, "command");
        }

        private void createCommittedBaseline() throws Exception {
            temporaryDirectory = Files.createTempDirectory("req-sqlite-012-case-");
            databasePath = temporaryDirectory.resolve("namespace-catalog.sqlite");
            directJdbcUrl = "jdbc:sqlite:" + databasePath;
            recordingDriver = RecordingSqliteDriver.register(
                    "case-" + caseNumber + "-" + UUID.randomUUID(), directJdbcUrl);
            catalogSchema = new SqliteNamespaceCatalogAdapter(
                    recordingDriver.recordingUrl(),
                    DATABASE_THREAD_CAP,
                    DATABASE_QUEUE_CAP);
            catalogSchema.initialize().block();
            insertMigratedParents();

            baselineBeginAdapter = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                    recordingDriver.recordingUrl(),
                    DATABASE_THREAD_CAP,
                    DATABASE_QUEUE_CAP,
                    this::allocateRepositoryId);
            baselineBeginAdapter.initialize().block();
            Path baselineIdentity = createOwnerOnlyDirectory("baseline-identity");
            baselinePrincipalRepository = initializeAdministrator(
                    baselineIdentity, retained.principalId(), "baseline-admin");
            GroupCatalogAuthorizationPort baselineAuthorization =
                    new LocalGroupCatalogAuthorizationPort(baselinePrincipalRepository);
            baselineFingerprintAdapter =
                    new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint();
            baselineUseCase = new OnlineVanillaRepositoryCreationUseCase(
                    baselineAuthorization, baselineFingerprintAdapter, baselineBeginAdapter);
            baselineResult = baselineUseCase.execute(retained.command()).block();
            require(baselineResult != null
                            && baselineResult.outcome()
                                    == OnlineVanillaRepositoryCreationUseCase.Outcome.STARTED,
                    label() + " production REQ-SQLITE-011 begin did not return STARTED");
            require(allocationCount.get() == 1,
                    label() + " production baseline did not allocate exactly once");
            baselineState = readCreationState();
            baselineBeginAdapter.close();
            baselinePrincipalRepository.close();
            recordingDriver.reset();
        }

        void requireExactCommittedBaselineState() {
            require(baselineState != null, label() + " baseline state is absent");
            require(baselineState.aggregates().size() == 1,
                    label() + " baseline does not contain one Repository aggregate");
            AggregateRow aggregate = baselineState.aggregates().getFirst();
            require(aggregate.repositoryId().equals(
                            baselineResult.repositoryId().value().toString())
                            && aggregate.parentGroupId().equals(
                                    retained.parentGroupId().value().toString())
                            && aggregate.repositoryName().equals(
                                    retained.repositoryName().value())
                            && EXPECTED_KIND.equals(aggregate.repositoryKind())
                            && "RECOVERY_REQUIRED".equals(aggregate.repositoryState()),
                    label() + " baseline Repository aggregate facts differ");

            require(baselineState.reservations().size() == 1,
                    label() + " baseline does not contain one stable reservation");
            ReservationRow reservation = baselineState.reservations().getFirst();
            require(reservation.parentGroupId().equals(
                            retained.parentGroupId().value().toString())
                            && reservation.admittedName().equals(
                                    retained.repositoryName().value())
                            && "REPOSITORY".equals(reservation.ownerType())
                            && reservation.ownerId().equals(aggregate.repositoryId()),
                    label() + " baseline stable reservation facts differ");

            require(baselineState.grants().equals(List.of(
                            new GrantRow(retained.principalId().toString(), "REPOSITORY_PUSH"),
                            new GrantRow(retained.principalId().toString(), "REPOSITORY_READ"))),
                    label() + " baseline does not contain exactly creator PUSH and READ grants");
            require(baselineState.walRows().size() == 1,
                    label() + " baseline does not contain one WAL exact-result row");
            WalRow wal = baselineState.walRows().getFirst();
            require(wal.idempotencyKey().equals(retained.idempotencyKey().toString())
                            && wal.contractVersion() == EXPECTED_CONTRACT_VERSION
                            && wal.requestFingerprint().equals(retained.fingerprint())
                            && wal.principalId().equals(retained.principalId().toString())
                            && wal.parentGroupId().equals(
                                    retained.parentGroupId().value().toString())
                            && wal.repositoryName().equals(retained.repositoryName().value())
                            && EXPECTED_KIND.equals(wal.repositoryKind())
                            && wal.repositoryId().equals(aggregate.repositoryId())
                            && "INTENT".equals(wal.status())
                            && "RECOVERY_REQUIRED".equals(wal.resultRepositoryState())
                            && wal.revision() == 1L
                            && wal.blockedReason() == null,
                    label() + " baseline WAL request/result facts differ");
        }

        void requireRetainedRecoveryResult(String expectedRoute) {
            require(baselineResult != null && baselineState != null,
                    label() + " committed recovery result is absent");
            WalRow wal = baselineState.walRows().getFirst();
            require(baselineResult.repositoryId().value().toString().equals(wal.repositoryId())
                            && expectedRoute.equals(baselineResult.canonicalRoute())
                            && expectedRoute.equals(wal.canonicalRoute()),
                    label() + " did not retain the allocated RepositoryId and route");
        }

        void installFreshAuthorizedApplication(String capability) throws Exception {
            require(changed != null, label() + " changed command must be assigned first");
            require(!freshInstalled, label() + " fresh application is already installed");
            Path changedIdentity = createOwnerOnlyDirectory("changed-identity");
            changedPrincipalRepository = initializeAdministrator(
                    changedIdentity, changed.command().principalId(), "changed-admin");
            GroupCatalogAuthorizationPort productionAuthorization =
                    new LocalGroupCatalogAuthorizationPort(changedPrincipalRepository);
            Set<String> admitted = productionAuthorization
                    .resolveCurrentPrincipalCapabilities(
                            changed.command().principalId().toString(),
                            changed.command().parentGroupId())
                    .block();
            require(admitted != null && admitted.contains(capability),
                    label() + " production current authorization did not explicitly allow "
                            + capability);

            freshBeginAdapter = new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                    recordingDriver.recordingUrl(),
                    DATABASE_THREAD_CAP,
                    DATABASE_QUEUE_CAP,
                    this::allocateRepositoryId);
            freshBeginAdapter.initialize().block();
            freshFingerprintAdapter =
                    new JacksonCoreSha256OnlineVanillaRepositoryCreationFingerprint();
            require(freshBeginAdapter != baselineBeginAdapter
                            && freshFingerprintAdapter != baselineFingerprintAdapter,
                    label() + " did not reconstruct fresh SQLite/fingerprint adapters");

            GroupCatalogAuthorizationPort observedAuthorization = (principalId, parentId) ->
                    Mono.defer(() -> {
                        recordingDriver.recordExternal(JdbcOperationKind.AUTHORIZATION);
                        authorizationCalls.add(new AuthorizationCall(principalId, parentId));
                        return productionAuthorization
                                .resolveCurrentPrincipalCapabilities(principalId, parentId)
                                .doOnNext(result -> {
                                    authorizationResults.add(Set.copyOf(result));
                                    recordingDriver.recordExternal(
                                            JdbcOperationKind.AUTHORIZATION_RESOLVED);
                                });
                    });
            OnlineVanillaRepositoryCreationFingerprintPort observedFingerprint = facts ->
                    Mono.defer(() -> freshFingerprintAdapter.fingerprint(facts)
                            .doOnNext(fingerprint -> {
                                fingerprintCalls.add(new FingerprintCall(
                                        facts,
                                        fingerprint,
                                        freshFingerprintAdapter.getClass()));
                                recordingDriver.recordExternal(JdbcOperationKind.FINGERPRINT);
                            }));
            OnlineVanillaRepositoryCreationBeginPort observedBegin = request -> Mono.defer(() -> {
                beginRequests.add(request);
                recordingDriver.recordExternal(JdbcOperationKind.BEGIN_REQUEST);
                return freshBeginAdapter.begin(request);
            });
            freshUseCase = new OnlineVanillaRepositoryCreationUseCase(
                    observedAuthorization, observedFingerprint, observedBegin);
            require(freshUseCase != baselineUseCase,
                    label() + " did not reconstruct a fresh process manager");
            freshInstalled = true;
        }

        void capturePreInvocationState() throws Exception {
            require(freshInstalled, label() + " fresh application is absent");
            preInvocationState = readCreationState();
            require(preInvocationState.equals(baselineState),
                    label() + " fresh baseline copy differs before invocation");
            preInvocationBytes = Files.readAllBytes(databasePath);
            allocationsBeforeInvocation = allocationCount.get();
            require(allocationsBeforeInvocation == 1,
                    label() + " did not preserve the one baseline allocation");
            authorizationCalls.clear();
            authorizationResults.clear();
            fingerprintCalls.clear();
            beginRequests.clear();
            onNextCount = 0;
            signals = List.of();
            invocationRecording = null;
            recordingDriver.reset();
            captured = true;
        }

        void invokeChangedCommand() throws Exception {
            require(captured, label() + " pre-invocation state was not captured");
            Signal<Result> observed = freshUseCase.execute(changed.command())
                    .doOnNext(ignored -> {
                        onNextCount++;
                        recordingDriver.recordExternal(JdbcOperationKind.RESULT_ON_NEXT);
                    })
                    .materialize()
                    .block();
            signals = List.of(Objects.requireNonNull(observed, "materialized signal"));
            invocationRecording = recordingDriver.snapshot();
            postInvocationBytes = Files.readAllBytes(databasePath);
            invoked = true;
        }

        void requireAuthorizationBeforeComparison(String capability) {
            requireInvoked();
            require(authorizationCalls.size() == 1 && authorizationResults.size() == 1,
                    label() + " did not perform exactly one current authorization decision");
            AuthorizationCall call = authorizationCalls.getFirst();
            require(call.principalId().equals(changed.command().principalId().toString())
                            && call.parentGroupId() != null
                            && call.parentGroupId().equals(changed.command().parentGroupId()),
                    label() + " authorization used different principal/parent facts");
            require(authorizationResults.getFirst().contains(capability),
                    label() + " current authorization did not allow " + capability);
            int authorization = invocationRecording.firstIndex(
                    JdbcOperationKind.AUTHORIZATION);
            int resolved = invocationRecording.firstIndex(
                    JdbcOperationKind.AUTHORIZATION_RESOLVED);
            int comparison = invocationRecording.firstSqlIndex(
                    JdbcOperationKind.READ, WAL_TABLE);
            require(authorization < resolved && resolved < comparison,
                    label() + " authorization did not resolve before idempotency comparison");
        }

        void requireFreshJacksonCoreFingerprint(String prefix) {
            requireInvoked();
            require(fingerprintCalls.size() == 1,
                    label() + " did not compute exactly one changed-request fingerprint");
            FingerprintCall call = fingerprintCalls.getFirst();
            Facts facts = call.facts();
            Fingerprint fingerprint = call.fingerprint();
            require(JACKSON_ADAPTER_SIMPLE_NAME.equals(call.adapterType().getSimpleName()),
                    label() + " did not use the Jackson Core fingerprint adapter");
            String bytecode = classFileText(call.adapterType());
            require(bytecode.contains("tools/jackson/core/json/JsonFactory")
                            && bytecode.contains("tools/jackson/core/JsonGenerator"),
                    label() + " fingerprint adapter does not delegate to Jackson Core");
            require(facts.operation()
                            == OnlineVanillaRepositoryCreationFingerprintPort.Operation
                                    .CREATE_VANILLA_REPOSITORY
                            && facts.contractVersion() == EXPECTED_CONTRACT_VERSION
                            && facts.principalId().equals(changed.command().principalId())
                            && facts.parentGroupId().equals(changed.command().parentGroupId())
                            && facts.repositoryName().equals(changed.command().repositoryName())
                            && facts.repositoryKind() == RepositoryKind.VANILLA,
                    label() + " fingerprint input differs from the changed command");
            require(fingerprint.contractVersion() == EXPECTED_CONTRACT_VERSION
                            && fingerprint.value().matches(
                                    Pattern.quote(prefix) + "[0-9a-f]{64}"),
                    label() + " fingerprint is not a valid lowercase contract-v1 SHA-256");
        }

        void requireFingerprintDiffers(String retainedFingerprint) {
            requireInvoked();
            require(fingerprintCalls.size() == 1
                            && !retainedFingerprint.equals(
                                    fingerprintCalls.getFirst().fingerprint().value()),
                    label() + " recomputed the retained fingerprint for changed facts");
        }

        void requireExactTypedConflict(Reason expectedReason, UUID expectedKey) {
            OnlineVanillaRepositoryCreationIntegrityException failure = conflictFailure();
            require(failure.getClass()
                            == OnlineVanillaRepositoryCreationIntegrityException.class,
                    label() + " did not terminate with the exact typed integrity exception");
            require(failure.reason() == expectedReason
                            && failure.idempotencyKey().equals(expectedKey),
                    label() + " integrity reason or retained idempotency key differs");
        }

        void requireZeroResultsAndOnNextSignals() {
            requireInvoked();
            require(onNextCount == 0
                            && signals.size() == 1
                            && signals.getFirst().isOnError()
                            && signals.stream().noneMatch(Signal::isOnNext),
                    label() + " emitted a recovery result/onNext before termination");
        }

        void requireZeroChangedCommandAllocations() {
            requireInvoked();
            require(allocationCount.get() == allocationsBeforeInvocation,
                    label() + " invoked the RepositoryId allocator for a retained key");
            require(invocationRecording.count(JdbcOperationKind.ALLOCATION) == 0,
                    label() + " recorded an allocation during the changed invocation");
        }

        void requireZeroDmlAndDownstreamCalls() {
            requireInvoked();
            require(invocationRecording.dml().isEmpty(),
                    label() + " executed INSERT, UPDATE, or DELETE SQL");
            List<? extends Class<?>> collaborators = Stream.of(
                            OnlineVanillaRepositoryCreationUseCase.class.getDeclaredFields())
                    .filter(field -> !java.lang.reflect.Modifier.isStatic(field.getModifiers()))
                    .map(field -> field.getType())
                    .toList();
            require(collaborators.size() == 3
                            && Set.copyOf(collaborators).equals(Set.of(
                                    GroupCatalogAuthorizationPort.class,
                                    OnlineVanillaRepositoryCreationFingerprintPort.class,
                                    OnlineVanillaRepositoryCreationBeginPort.class)),
                    label() + " process manager has an unexpected downstream collaborator");
            require(invocationRecording.operations().stream().allMatch(operation ->
                            EnumSet.of(
                                            JdbcOperationKind.AUTHORIZATION,
                                            JdbcOperationKind.AUTHORIZATION_RESOLVED,
                                            JdbcOperationKind.FINGERPRINT,
                                            JdbcOperationKind.BEGIN_REQUEST,
                                            JdbcOperationKind.CONNECTION_OPEN,
                                            JdbcOperationKind.TRANSACTION_BEGIN,
                                            JdbcOperationKind.READ,
                                            JdbcOperationKind.OTHER,
                                            JdbcOperationKind.ROLLBACK,
                                            JdbcOperationKind.CONNECTION_CLOSE)
                                    .contains(operation.kind())),
                    label() + " invoked an operation outside authorization/fingerprint/SQLite");
        }

        void requireOnlyAuthorizedReadOnlyComparisonPath() {
            requireInvoked();
            require(invocationRecording.count(JdbcOperationKind.AUTHORIZATION) == 1
                            && invocationRecording.count(
                                    JdbcOperationKind.AUTHORIZATION_RESOLVED) == 1
                            && invocationRecording.count(JdbcOperationKind.FINGERPRINT) == 1
                            && invocationRecording.count(JdbcOperationKind.BEGIN_REQUEST) == 1,
                    label() + " repeated an application boundary on the conflict path");
            require(invocationRecording.connectionCount() == 1
                            && invocationRecording.count(
                                    JdbcOperationKind.TRANSACTION_BEGIN) == 1
                            && invocationRecording.count(JdbcOperationKind.READ) == 1
                            && invocationRecording.readsOnlyTable(WAL_TABLE)
                            && invocationRecording.count(JdbcOperationKind.COMMIT) == 0
                            && invocationRecording.count(JdbcOperationKind.ROLLBACK) == 1
                            && invocationRecording.dml().isEmpty()
                            && invocationRecording.count(JdbcOperationKind.DDL) == 0,
                    label() + " did not stop after one read-only WAL comparison");
            require(invocationRecording.operations().stream()
                            .filter(operation -> operation.kind() == JdbcOperationKind.OTHER)
                            .allMatch(operation -> operation.sql() != null
                                    && operation.sql().stripLeading()
                                            .toUpperCase()
                                            .startsWith("PRAGMA")),
                    label() + " executed a non-PRAGMA operation outside the WAL read");
            Request request = beginRequests.getFirst();
            require(request.idempotencyKey().equals(changed.command().idempotencyKey())
                            && request.contractVersion() == EXPECTED_CONTRACT_VERSION
                            && request.principalId().equals(changed.command().principalId())
                            && request.parentGroupId().equals(changed.command().parentGroupId())
                            && request.repositoryName().equals(changed.command().repositoryName())
                            && request.repositoryKind() == RepositoryKind.VANILLA,
                    label() + " SQLite comparison request differs from the supplied command");
        }

        void requireSanitizedExceptionMessage(String expectedMessage) {
            OnlineVanillaRepositoryCreationIntegrityException failure = conflictFailure();
            require(expectedMessage.equals(failure.getMessage()),
                    label() + " conflict message differs from the exact sanitized text");
            require(failure.getCause() == null && failure.getSuppressed().length == 0,
                    label() + " sanitized conflict exposes a nested infrastructure failure");
            List<String> forbidden = new ArrayList<>(List.of(
                    retained.idempotencyKey().toString(),
                    retained.principalId().toString(),
                    changed.command().principalId().toString(),
                    retained.parentGroupId().value().toString(),
                    changed.command().parentGroupId().value().toString(),
                    retained.repositoryName().value(),
                    changed.command().repositoryName().value(),
                    retained.fingerprint(),
                    fingerprintCalls.getFirst().fingerprint().value(),
                    baselineResult.canonicalRoute(),
                    baselineResult.repositoryId().value().toString(),
                    databasePath.toString(),
                    "SELECT",
                    WAL_TABLE));
            for (ParentFixture parent : parents) {
                forbidden.add(parent.groupId().value().toString());
                forbidden.add(parent.canonicalRoute());
            }
            for (String value : forbidden) {
                require(!failure.getMessage().contains(value),
                        label() + " conflict message leaks " + value);
            }
        }

        void requireByteIdenticalDatabaseFile() {
            requireInvoked();
            require(preInvocationBytes != null && postInvocationBytes != null
                            && Arrays.equals(preInvocationBytes, postInvocationBytes),
                    label() + " SQLite database bytes changed on fingerprint conflict");
        }

        void requireLogicalStateUnchanged() throws Exception {
            requireInvoked();
            postInvocationState = readCreationState();
            require(postInvocationState.equals(preInvocationState)
                            && postInvocationState.equals(baselineState),
                    label() + " aggregate/reservation/grants/WAL logical state changed");
            require(postInvocationState.aggregates().size() == 1
                            && postInvocationState.reservations().size() == 1
                            && postInvocationState.grants().size() == 2
                            && postInvocationState.walRows().size() == 1,
                    label() + " logical state counts changed or contain duplicates");
        }

        void requireNoFallbackOrReplacementKey() {
            requireInvoked();
            require(beginRequests.size() == 1
                            && beginRequests.getFirst().idempotencyKey()
                                    .equals(retained.idempotencyKey())
                            && changed.command().idempotencyKey()
                                    .equals(retained.idempotencyKey())
                            && fingerprintCalls.size() == 1
                            && authorizationCalls.size() == 1
                            && allocationCount.get() == allocationsBeforeInvocation,
                    label() + " followed a fallback/retry or replaced the idempotency key");
            CreationState verified = postInvocationState == null
                    ? preInvocationState
                    : postInvocationState;
            require(verified != null
                            && verified.walRows().size() == 1
                            && verified.walRows().getFirst().idempotencyKey()
                                    .equals(retained.idempotencyKey().toString()),
                    label() + " generated or substituted a WAL idempotency key");
        }

        private OnlineVanillaRepositoryCreationIntegrityException conflictFailure() {
            requireInvoked();
            require(signals.size() == 1 && signals.getFirst().isOnError(),
                    label() + " did not terminate with one error signal");
            Throwable failure = signals.getFirst().getThrowable();
            require(failure instanceof OnlineVanillaRepositoryCreationIntegrityException,
                    label() + " terminated with "
                            + (failure == null ? "no failure" : failure.getClass().getName()));
            return (OnlineVanillaRepositoryCreationIntegrityException) failure;
        }

        private void requireInvoked() {
            require(invoked && invocationRecording != null,
                    label() + " changed command was not invoked");
        }

        private UUID allocateRepositoryId() {
            if (recordingDriver != null) {
                recordingDriver.recordExternal(JdbcOperationKind.ALLOCATION);
            }
            allocationCount.incrementAndGet();
            return UUID.randomUUID();
        }

        private SqliteLocalCredentialExchangeRepository initializeAdministrator(
                Path identityDirectory, UUID principalId, String username) {
            try (SqliteLocalAdministratorRepository initializer =
                    new SqliteLocalAdministratorRepository(
                            identityDirectory, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP)) {
                LocalAdministratorRecord initialized = initializer.initialize(
                                new LocalAdministratorRecord(
                                        principalId, username, LOCAL_ADMIN_CREDENTIAL_PHC))
                        .block();
                require(initialized != null && initialized.principalId().equals(principalId),
                        label() + " could not initialize the explicit local administrator");
            }
            return new SqliteLocalCredentialExchangeRepository(
                    identityDirectory, DATABASE_THREAD_CAP, DATABASE_QUEUE_CAP);
        }

        private Path createOwnerOnlyDirectory(String name) throws IOException {
            return Files.createDirectory(
                    temporaryDirectory.resolve(name),
                    PosixFilePermissions.asFileAttribute(OWNER_DIRECTORY_PERMISSIONS));
        }

        private void insertMigratedParents() throws SQLException {
            Map<String, String> legacyPaths = new LinkedHashMap<>();
            for (ParentFixture parent : parents) {
                List<String> segments = List.of(parent.canonicalRoute().split("/", -1));
                for (int length = 1; length <= segments.size(); length++) {
                    String path = String.join("/", segments.subList(0, length));
                    String parentPath = length == 1
                            ? null
                            : String.join("/", segments.subList(0, length - 1));
                    legacyPaths.put(path, parentPath);
                }
            }
            List<String> rootSegments = parents.stream()
                    .map(parent -> parent.canonicalRoute().split("/", -1)[0])
                    .distinct()
                    .toList();
            require(rootSegments.size() == 1,
                    label() + " fixture parents must share one migrated root segment");
            String rootSegment = rootSegments.getFirst();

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
                    for (Map.Entry<String, String> path : legacyPaths.entrySet()) {
                        legacyGroup.setString(1, path.getKey());
                        if (path.getValue() == null) {
                            legacyGroup.setNull(2, Types.VARCHAR);
                        } else {
                            legacyGroup.setString(2, path.getValue());
                        }
                        require(legacyGroup.executeUpdate() == 1,
                                label() + " did not insert the migrated group path");
                    }

                    stableGroup.setString(1, ROOT_GROUP_ID.toString());
                    stableGroup.setString(2, rootSegment);
                    stableGroup.setString(3, "INSTALLATION_ROOT");
                    stableGroup.setNull(4, Types.VARCHAR);
                    stableGroup.setString(5, rootSegment);
                    require(stableGroup.executeUpdate() == 1,
                            label() + " did not insert the stable root Group");

                    for (ParentFixture parent : parents) {
                        List<String> segments =
                                List.of(parent.canonicalRoute().split("/", -1));
                        String slug = segments.getLast();
                        String parentRoute = String.join(
                                "/", segments.subList(0, segments.size() - 1));
                        stableGroup.setString(1, parent.groupId().value().toString());
                        stableGroup.setString(2, slug);
                        stableGroup.setString(3, ROOT_GROUP_ID.toString());
                        stableGroup.setString(4, ROOT_GROUP_ID.toString());
                        stableGroup.setString(5, parent.canonicalRoute());
                        require(stableGroup.executeUpdate() == 1,
                                label() + " did not insert stable parent " + parent.role());

                        stableReservation.setString(1, ROOT_GROUP_ID.toString());
                        stableReservation.setString(2, slug);
                        stableReservation.setString(3, parent.groupId().value().toString());
                        require(stableReservation.executeUpdate() == 1,
                                label() + " did not insert stable parent reservation");

                        routeReservation.setString(1, parentRoute);
                        routeReservation.setString(2, slug);
                        require(routeReservation.executeUpdate() == 1,
                                label() + " did not insert route-keyed parent reservation");
                    }
                }
                connection.commit();
            }
        }

        private CreationState readCreationState() throws SQLException {
            String repositoryId = baselineResult.repositoryId().value().toString();
            List<AggregateRow> aggregates = new ArrayList<>();
            List<ReservationRow> reservations = new ArrayList<>();
            List<GrantRow> grants = new ArrayList<>();
            List<WalRow> walRows = new ArrayList<>();
            try (Connection connection = openFixtureConnection()) {
                try (PreparedStatement statement = connection.prepareStatement("""
                        SELECT repository_id, parent_group_id, repository_name,
                               repository_kind, repository_state
                        FROM namespace_repository_catalog
                        WHERE repository_id = ?
                        ORDER BY repository_id
                        """)) {
                    statement.setString(1, repositoryId);
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            aggregates.add(new AggregateRow(
                                    result.getString(1), result.getString(2),
                                    result.getString(3), result.getString(4),
                                    result.getString(5)));
                        }
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement("""
                        SELECT parent_group_id, admitted_name, owner_type, owner_id
                        FROM namespace_stable_sibling_reservation
                        WHERE owner_id = ? AND owner_type = 'REPOSITORY'
                        ORDER BY parent_group_id, admitted_name, owner_id
                        """)) {
                    statement.setString(1, repositoryId);
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            reservations.add(new ReservationRow(
                                    result.getString(1), result.getString(2),
                                    result.getString(3), result.getString(4)));
                        }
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
                        ORDER BY idempotency_key
                        """)) {
                    statement.setString(1, retained.idempotencyKey().toString());
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            walRows.add(new WalRow(
                                    result.getString(1), result.getInt(2),
                                    result.getString(3), result.getString(4),
                                    result.getString(5), result.getString(6),
                                    result.getString(7), result.getString(8),
                                    result.getString(9), result.getString(10),
                                    result.getString(11), result.getLong(12),
                                    result.getString(13)));
                        }
                    }
                }
            }
            return new CreationState(
                    List.copyOf(aggregates),
                    List.copyOf(reservations),
                    List.copyOf(grants),
                    List.copyOf(walRows));
        }

        private Connection openFixtureConnection() throws SQLException {
            Connection connection = DriverManager.getConnection(directJdbcUrl);
            try (Statement statement = connection.createStatement()) {
                statement.execute("PRAGMA foreign_keys = ON");
            }
            return connection;
        }

        private String label() {
            return "Conflict case " + caseNumber;
        }

        @Override
        public void close() throws Exception {
            Exception firstFailure = null;
            firstFailure = closeResource(freshBeginAdapter, firstFailure);
            freshBeginAdapter = null;
            firstFailure = closeResource(baselineBeginAdapter, firstFailure);
            baselineBeginAdapter = null;
            firstFailure = closeResource(changedPrincipalRepository, firstFailure);
            changedPrincipalRepository = null;
            firstFailure = closeResource(baselinePrincipalRepository, firstFailure);
            baselinePrincipalRepository = null;
            firstFailure = closeResource(catalogSchema, firstFailure);
            catalogSchema = null;
            firstFailure = closeResource(recordingDriver, firstFailure);
            recordingDriver = null;
            if (temporaryDirectory != null && Files.exists(temporaryDirectory)) {
                try (Stream<Path> paths = Files.walk(temporaryDirectory)) {
                    for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException failure) {
                            if (firstFailure == null) {
                                firstFailure = failure;
                            } else {
                                firstFailure.addSuppressed(failure);
                            }
                        }
                    }
                }
            }
            if (firstFailure != null) {
                throw firstFailure;
            }
        }

        private static Exception closeResource(AutoCloseable resource, Exception prior) {
            if (resource == null) {
                return prior;
            }
            try {
                resource.close();
                return prior;
            } catch (Exception failure) {
                if (prior == null) {
                    return failure;
                }
                prior.addSuppressed(failure);
                return prior;
            }
        }

        private static String classFileText(Class<?> type) {
            String resource = "/" + type.getName().replace('.', '/') + ".class";
            try (InputStream input = type.getResourceAsStream(resource)) {
                require(input != null, "The fingerprint adapter class bytes are unavailable");
                return new String(input.readAllBytes(), StandardCharsets.ISO_8859_1);
            } catch (IOException failure) {
                throw new AssertionError(
                        "Cannot inspect the fingerprint adapter class bytes", failure);
            }
        }

        private record AuthorizationCall(String principalId, GroupId parentGroupId) {
        }

        private record FingerprintCall(
                Facts facts, Fingerprint fingerprint, Class<?> adapterType) {
        }

        private record AggregateRow(
                String repositoryId,
                String parentGroupId,
                String repositoryName,
                String repositoryKind,
                String repositoryState) {
        }

        private record ReservationRow(
                String parentGroupId,
                String admittedName,
                String ownerType,
                String ownerId) {
        }

        private record GrantRow(String principalId, String permission) {
        }

        private record WalRow(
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

        private record CreationState(
                List<AggregateRow> aggregates,
                List<ReservationRow> reservations,
                List<GrantRow> grants,
                List<WalRow> walRows) {
        }
    }

    private enum JdbcOperationKind {
        AUTHORIZATION,
        AUTHORIZATION_RESOLVED,
        FINGERPRINT,
        BEGIN_REQUEST,
        ALLOCATION,
        RESULT_ON_NEXT,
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
        CONNECTION_CLOSE
    }

    private record JdbcOperation(long connectionId, JdbcOperationKind kind, String sql) {
    }

    private record JdbcRecording(List<JdbcOperation> operations) {

        JdbcRecording {
            operations = List.copyOf(operations);
        }

        long count(JdbcOperationKind kind) {
            return operations.stream().filter(operation -> operation.kind() == kind).count();
        }

        long connectionCount() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.CONNECTION_OPEN)
                    .map(JdbcOperation::connectionId)
                    .distinct()
                    .count();
        }

        List<JdbcOperation> dml() {
            return operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.INSERT
                            || operation.kind() == JdbcOperationKind.UPDATE
                            || operation.kind() == JdbcOperationKind.DELETE)
                    .toList();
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

        boolean readsOnlyTable(String table) {
            List<JdbcOperation> reads = operations.stream()
                    .filter(operation -> operation.kind() == JdbcOperationKind.READ)
                    .toList();
            return reads.size() == 1 && containsTable(reads.getFirst().sql(), table);
        }

        private static boolean containsTable(String sql, String table) {
            if (sql == null) {
                return false;
            }
            return Pattern.compile(
                            "(?s).*\\b" + Pattern.quote(table) + "\\b.*",
                            Pattern.CASE_INSENSITIVE)
                    .matcher(sql)
                    .matches();
        }
    }

    /** JDBC proxy that records only production namespace-catalog adapter connections. */
    private static final class RecordingSqliteDriver implements Driver, AutoCloseable {

        private final Driver delegate;
        private final String directUrl;
        private final String recordingUrl;
        private final List<JdbcOperation> operations = new ArrayList<>();
        private long connectionSequence;

        private RecordingSqliteDriver(
                Driver delegate, String directUrl, String recordingUrl) {
            this.delegate = delegate;
            this.directUrl = directUrl;
            this.recordingUrl = recordingUrl;
        }

        static RecordingSqliteDriver register(String identifier, String directUrl)
                throws Exception {
            Driver sqlite = (Driver) Class.forName("org.sqlite.JDBC")
                    .getConstructor()
                    .newInstance();
            String recordingUrl = "jdbc:req-sqlite-012:" + identifier + ":" + directUrl;
            RecordingSqliteDriver recording =
                    new RecordingSqliteDriver(sqlite, directUrl, recordingUrl);
            DriverManager.registerDriver(recording);
            return recording;
        }

        String recordingUrl() {
            return recordingUrl;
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
            return recordingUrl.equals(url);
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
                    Statement statement =
                            (Statement) invoke(delegateConnection, method, arguments);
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
