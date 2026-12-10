package works.magrathea.git.reqrepo008.acceptance;

import io.cucumber.datatable.DataTable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCreationBeginTransaction;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Intent;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** Real production-context, file SQLite, and UUID-addressed JGit harness for REQ-REPO-008. */
final class VanillaRepositoryStartupReconciliationHarness implements AutoCloseable {

    private static final UUID INSTALLATION_ID =
            UUID.fromString("8eaa35a0-9cf0-45b9-862f-14d3cb90f9a1");
    private static final UUID PRINCIPAL_ID =
            UUID.fromString("86bbc59a-fdb8-47f7-9254-ece0389a637d");
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000008");
    private static final UUID PARENT_GROUP_ID =
            UUID.fromString("a1b2c3d4-5e6f-4a8b-9c0d-1e2f3a4b5c6d");
    private static final UUID REPOSITORY_ID =
            UUID.fromString("c0a8012e-7f4b-4d3a-9e62-1b5c8f07a4d9");
    private static final UUID IDEMPOTENCY_KEY =
            UUID.fromString("2d6f1c8a-23e4-4a5b-8c6d-7e8f9012a3b4");
    private static final String REPOSITORY_NAME = "road-runner";
    private static final String CANONICAL_ROUTE = "engineering/platform/road-runner";
    private static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);

    private static final String DISCOVERY_PORT_CLASS =
            "works.magrathea.git.namespace.catalog.repository.application."
                    + "PendingOnlineVanillaRepositoryReconciliationPort";
    private static final String DISCOVERY_ADAPTER_CLASS =
            "works.magrathea.git.namespace.catalog.infrastructure."
                    + "SqlitePendingOnlineVanillaRepositoryReconciliationAdapter";
    private static final String RECONCILER_CLASS =
            "works.magrathea.git.namespace.catalog.application."
                    + "VanillaRepositoryStartupReconciler";
    private static final String LIFECYCLE_CLASS =
            "works.magrathea.git.bootstrap."
                    + "VanillaRepositoryStartupReconciliationLifecycle";

    private Path dataDirectory;
    private Path catalogDatabase;
    private Path hostedRoot;
    private Path hostedRepository;
    private String hostedDirectoryName;
    private String jdbcUrl;
    private long processId;
    private ConfigurableApplicationContext firstContext;
    private ConfigurableApplicationContext freshContext;
    private ContextProbe firstProbe;
    private ContextProbe freshProbe;
    private FirstContextReceipt firstContextReceipt;
    private OnlineVanillaRepositoryCreationUseCase.Result beginResult;
    private CreationSnapshot recoverySnapshot;
    private CreationSnapshot readySnapshot;
    private ExcludedSnapshot excludedBaseline;
    private HostedPhysicalSnapshot hostedAfterFault;
    private String catalogFileKey;
    private boolean firstFaultObserved;
    private boolean firstContextClosed;
    private boolean freshContextOpened;
    private boolean automaticRecoveryObserved;
    private boolean emptyDiscoveryVerified;

    void openFirstProductionContext() throws Exception {
        require(firstContext == null && dataDirectory == null,
                "The first production context was already opened");
        processId = ProcessHandle.current().pid();
        dataDirectory = Files.createTempDirectory("req-repo-008-");
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        catalogDatabase = dataDirectory.resolve("namespace-catalog.sqlite");
        hostedRoot = dataDirectory.resolve("hosted-repositories");
        hostedDirectoryName = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(REPOSITORY_ID.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8))
                + ".git";
        hostedRepository = hostedRoot.resolve(hostedDirectoryName);
        jdbcUrl = "jdbc:sqlite:" + catalogDatabase;

        require(Files.notExists(catalogDatabase),
                "The Namespace Catalog database was not fresh");
        require(Files.notExists(hostedRoot),
                "The hosted-storage root was not initially empty");
        initializeLocalInstallation();

        firstProbe = new ContextProbe(this, true);
        firstContext = startProductionContext(firstProbe, true);
        require(firstContext.isActive(), "The first production context is not active");
        awaitInitialDiscoveryAttemptWhenAvailable(firstProbe);

        SqliteNamespaceCatalogAdapter catalog =
                firstContext.getBean(SqliteNamespaceCatalogAdapter.class);
        catalog.initialize().block(TIMEOUT);
        require(Files.isRegularFile(catalogDatabase, LinkOption.NOFOLLOW_LINKS),
                "The first context did not open a real file-backed Namespace Catalog database");
        require(Files.notExists(hostedRoot) || directoryIsEmpty(hostedRoot),
                "The first context changed the initially empty hosted-storage root");
        insertStableParent();
        catalog.saveCurrentGroupPermissionGrant(new CurrentGroupPermissionGrantRow(
                        PRINCIPAL_ID.toString(),
                        GroupId.of(PARENT_GROUP_ID),
                        RepositoryPermission.REPOSITORY_CREATE))
                .block(TIMEOUT);
        catalogFileKey = fileKey(catalogDatabase);
    }

    void commitExactBeginState(DataTable table) throws Exception {
        require(firstContext != null && firstContext.isActive(),
                "The first context is unavailable");
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 4,
                "The exact begin state must declare aggregate, reservation, grants, and WAL");
        require(rows.stream().map(row -> row.get("durable record")).toList().equals(List.of(
                        "Repository aggregate",
                        "stable sibling reservation",
                        "creator direct Repository grants",
                        "creation WAL")),
                "The declared durable begin records changed");

        OnlineVanillaRepositoryCreationUseCase creation =
                firstContext.getBean(OnlineVanillaRepositoryCreationUseCase.class);
        beginResult = creation.execute(new OnlineVanillaRepositoryCreationCommand(
                        IDEMPOTENCY_KEY,
                        PRINCIPAL_ID,
                        GroupId.of(PARENT_GROUP_ID),
                        new RepositoryName(REPOSITORY_NAME)))
                .block(TIMEOUT);
        require(beginResult != null
                        && "STARTED".equals(beginResult.outcome().name())
                        && beginResult.repositoryId().value().equals(REPOSITORY_ID)
                        && beginResult.parentGroupId().value().equals(PARENT_GROUP_ID)
                        && REPOSITORY_NAME.equals(beginResult.repositoryName().value())
                        && "VANILLA".equals(beginResult.repositoryKind().name())
                        && "RECOVERY_REQUIRED".equals(beginResult.repositoryState().name())
                        && CANONICAL_ROUTE.equals(beginResult.canonicalRoute()),
                "REQ-SQLITE-011 did not commit the exact recovery-required result");

        recoverySnapshot = readCreationSnapshot();
        requireExactRecoverySnapshot(recoverySnapshot);
        excludedBaseline = readExcludedSnapshot();
        require(Files.notExists(hostedRoot) || directoryIsEmpty(hostedRoot),
                "The SQLite begin phase changed hosted storage");
    }

    void requireCurrentAuthorization(
            String principalId, String capability, String parentGroupId) {
        require(PRINCIPAL_ID.equals(canonicalUuid(principalId, "retained principal")),
                "The retained principal changed");
        require(REQUIRED_CAPABILITY.equals(capability),
                "The required completion capability changed");
        require(PARENT_GROUP_ID.equals(canonicalUuid(parentGroupId, "stable parent")),
                "The retained stable parent changed");
        Set<String> capabilities = firstContext
                .getBean(CurrentStableGroupRepositoryCreationAuthorizationAcl.class)
                .resolveCurrentPrincipalCapabilities(
                        PRINCIPAL_ID.toString(), GroupId.of(PARENT_GROUP_ID))
                .block(TIMEOUT);
        require(capabilities != null && capabilities.contains(REQUIRED_CAPABILITY),
                "Current Identity and Access state does not authorize retained completion");
    }

    void armControlledFault() {
        require(firstProbe != null && !firstProbe.faultArmed.get(),
                "The controlled acceptance fault was already armed");
        firstProbe.faultArmed.set(true);
    }

    void delegateFirstCompletion(String idempotencyKey) {
        require(IDEMPOTENCY_KEY.equals(canonicalUuid(idempotencyKey, "idempotency key")),
                "The first completion key changed");
        OnlineVanillaRepositoryCompletionUseCase completion =
                firstContext.getBean(OnlineVanillaRepositoryCompletionUseCase.class);
        Signal<OnlineVanillaRepositoryCompletionUseCase.Result> signal = completion
                .execute(new OnlineVanillaRepositoryCompletionCommand(IDEMPOTENCY_KEY))
                .materialize()
                .block(TIMEOUT);
        require(signal != null && signal.isOnError()
                        && signal.getThrowable() instanceof ControlledAcceptanceFault,
                "The first completion did not terminate at the controlled acceptance boundary");
        firstFaultObserved = true;
    }

    void requireFirstAuthorizationBeforeGit(String capability) {
        require(REQUIRED_CAPABILITY.equals(capability),
                "The current capability changed");
        require(firstProbe.authorizationCalls.size() == 2,
                "The first completion did not authorize exactly before Git and completion");
        AuthorizationCall first = firstProbe.authorizationCalls.getFirst();
        require(first.matches(PRINCIPAL_ID, PARENT_GROUP_ID),
                "The first current authorization used different retained identities");
        require(firstProbe.before(Event.AUTHORIZATION_RESOLVED, 1, Event.GIT_REQUESTED, 1),
                "Current authorization did not resolve immediately before Git collaboration");
    }

    void requireFirstUuidOnlyGitBoundary(String repositoryId) {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId")),
                "The retained RepositoryId changed");
        require(firstProbe.gitInputs.equals(List.of(new RepositoryId(REPOSITORY_ID))),
                "The Namespace Git ACL did not receive only the retained RepositoryId");
    }

    void requireFirstCompatibleHostedRepository(String directoryName) throws Exception {
        require(hostedDirectoryName.equals(directoryName),
                "The independently derived hosted directory changed");
        require(Files.isDirectory(hostedRepository, LinkOption.NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(hostedRepository),
                "The real UUID-addressed JGit directory is absent or unsafe");
        requireHostedRepositoryShape();
        requireOnlyOneHostedDirectory();
        hostedAfterFault = readHostedPhysicalSnapshot();
    }

    void requireControlledFaultBoundary() {
        require(firstFaultObserved && firstProbe.faultSignals.get() == 1,
                "The controlled fault was not observed exactly once");
        require(firstProbe.realCompletionDelegations.get() == 0,
                "The controlled fault reached the real completion port");
        require(firstProbe.before(Event.GIT_VERIFIED, 1, Event.FAULT_TERMINATED, 1),
                "The controlled fault did not follow trusted Git verification");
        require(firstProbe.events.stream().noneMatch(Event.COMPLETION_REQUESTED::equals),
                "A SQLite completion transaction began before the controlled fault");
    }

    void requireNoFirstReadySignal() {
        require(firstProbe.applicationResultSignals.get() == 0
                        && firstProbe.completionPortResults.get() == 0,
                "The failed first completion emitted a READY result");
        require(!readyStateIsCommitted(),
                "The failed first completion exposed durable READY state");
    }

    void requireRecoveryStateRetained() throws Exception {
        CreationSnapshot retained = readCreationSnapshot();
        require(recoverySnapshot.equals(retained),
                "The failed completion changed the exact recovery state");
        requireExactRecoverySnapshot(retained);
        require(excludedBaseline.equals(readExcludedSnapshot()),
                "The failed completion changed an excluded persistence authority");
    }

    void closeFirstProductionContext() throws Exception {
        require(firstContext != null && firstContext.isActive(),
                "The first production context is unavailable");
        Map<String, Integer> beanIdentities = captureRelevantBeanIdentities(firstContext);
        SqliteOnlineVanillaRepositoryCreationBeginTransaction beginAdapter =
                firstContext.getBean(SqliteOnlineVanillaRepositoryCreationBeginTransaction.class);
        SqliteOnlineVanillaRepositoryCompletionTransaction completionAdapter =
                firstContext.getBean(SqliteOnlineVanillaRepositoryCompletionTransaction.class);
        LocalBareHostedRepositoryProvisioningAdapter hostedAdapter =
                firstContext.getBean(LocalBareHostedRepositoryProvisioningAdapter.class);
        Object lifecycle = optionalBean(firstContext, LIFECYCLE_CLASS);
        int probeIdentity = System.identityHashCode(firstProbe);

        firstContext.close();
        require(!firstContext.isActive(), "The first Spring context remained active after close");
        requirePublisherRejected(
                beginAdapter.begin(new works.magrathea.git.namespace.catalog.repository.application
                        .OnlineVanillaRepositoryCreationBeginPort.Request(
                                UUID.randomUUID(),
                                1,
                                "sha256:" + "0".repeat(64),
                                PRINCIPAL_ID,
                                GroupId.of(PARENT_GROUP_ID),
                                new RepositoryName("discard-probe"),
                                works.magrathea.git.namespace.catalog.domain.RepositoryKind.VANILLA)),
                "first-context begin adapter scheduler");
        requirePublisherRejected(
                completionAdapter.loadExactIntent(IDEMPOTENCY_KEY),
                "first-context completion adapter scheduler");
        requirePublisherRejected(
                hostedAdapter.provisionAndVerifyEmpty(REPOSITORY_ID),
                "first-context hosted Git adapter scheduler");
        boolean lifecycleDisposed = lifecycle == null || lifecycleSchedulerDisposed(lifecycle);

        firstContextReceipt = new FirstContextReceipt(
                Map.copyOf(beanIdentities),
                probeIdentity,
                lifecycleDisposed,
                firstProbe.faultSignals.get(),
                firstProbe.applicationResultSignals.get(),
                recoverySnapshot);
        firstContext = null;
        firstProbe = null;
        firstContextClosed = true;
    }

    void requireFirstContextDiscarded() {
        require(firstContextClosed && firstContext == null && firstProbe == null,
                "The first context or its acceptance probe is still retained");
        require(firstContextReceipt != null && firstContextReceipt.lifecycleDisposed(),
                "A first-context lifecycle scheduler was not disposed");
        require(firstContextReceipt.faultSignals() == 1
                        && firstContextReceipt.applicationResults() == 0,
                "The discarded first context retained a successful result");
    }

    void openFreshProductionContext() throws Exception {
        require(firstContextClosed && freshContext == null,
                "The first context was not discarded before reconstruction");
        require(Files.isRegularFile(catalogDatabase, LinkOption.NOFOLLOW_LINKS)
                        && Files.isDirectory(hostedRepository, LinkOption.NOFOLLOW_LINKS),
                "The durable SQLite or hosted-Git authority is unavailable");
        require(catalogFileKey.equals(fileKey(catalogDatabase)),
                "The catalog database identity changed before reconstruction");
        freshProbe = new ContextProbe(this, false);
        freshContext = startProductionContext(freshProbe, false);
        require(freshContext.isActive(), "The fresh production context is not active");
        freshContextOpened = true;
    }

    void requireOnlyDurableRecoveryAuthority() {
        require(freshContextOpened && firstContextReceipt != null,
                "The fresh context was not reconstructed from durable authorities");
        Map<String, Integer> freshIdentities = captureRelevantBeanIdentities(freshContext);
        firstContextReceipt.beanIdentities().forEach((type, oldIdentity) -> {
            Integer freshIdentity = freshIdentities.get(type);
            require(freshIdentity == null || !freshIdentity.equals(oldIdentity),
                    "A first-context instance was reused: " + type);
        });
        require(System.identityHashCode(freshProbe) != firstContextReceipt.probeIdentity(),
                "The first-context acceptance probe was reused");
        require(freshProbe.candidateComponentNames.isEmpty()
                        || freshProbe.candidateComponentNames.equals(List.of("idempotencyKey")),
                "A cached route, path, or retained snapshot became recovery authority");
    }

    void requireAutomaticStartupLifecycle() throws Exception {
        Class<?> lifecycleType = loadOptional(LIFECYCLE_CLASS);
        if (lifecycleType == null) {
            requireExactRecoverySnapshot(readCreationSnapshot());
            throw new AssertionError(
                    "Fresh production context retained the exact revision-1 INTENT because "
                            + "automatic Bootstrap startup reconciliation is absent");
        }
        Map<?, ?> lifecycleBeans = freshContext.getBeansOfType(lifecycleType);
        require(lifecycleBeans.size() == 1,
                "Bootstrap did not own exactly one startup reconciliation lifecycle");
        require(freshProbe.awaitCompletion(TIMEOUT),
                "Automatic startup reconciliation did not emit its post-commit result");
        require(freshProbe.discoverySubscriptions.get() == 1,
                "Bootstrap did not own exactly one discovery subscription");
        require(freshProbe.discoveryCandidates.size() == 1,
                "Automatic discovery did not emit exactly one pending candidate");
        require(freshProbe.completionPortResults.get() == 1,
                "Automatic reconciliation did not complete exactly once");
        require(readyStateIsCommitted(),
                "Automatic reconciliation completed without durable READY state");
        automaticRecoveryObserved = true;
    }

    void requireColdMonoApplicationChain() throws Exception {
        require(automaticRecoveryObserved, "Automatic recovery was not observed");
        Class<?> reconcilerType = requiredClass(RECONCILER_CLASS);
        Object reconciler = freshContext.getBean(reconcilerType);
        Method reconcile = reconcilerType.getMethod("reconcileOnce");
        require(Mono.class.equals(reconcile.getReturnType()),
                "The startup reconciler does not preserve 0..1 Mono cardinality");
        int callsBefore = freshProbe.discoveryCalls.get();
        Object coldPublisher = reconcile.invoke(reconciler);
        require(coldPublisher instanceof Mono<?>,
                "The startup reconciler did not return a Mono");
        require(freshProbe.discoveryCalls.get() == callsBefore,
                "Application reconciliation subscribed or blocked during method invocation");
        require(reconcilerType.getDeclaredFields().length == 2,
                "The reconciler owns state beyond discovery and existing completion delegation");
    }

    void requireBoundedIndexedDiscovery() throws Exception {
        Class<?> adapterType = requiredClass(DISCOVERY_ADAPTER_CLASS);
        Map<?, ?> adapters = freshContext.getBeansOfType(adapterType);
        require(adapters.size() == 1,
                "The production SQLite discovery adapter was not assembled exactly once");
        var sqlField = adapterType.getDeclaredField("PENDING_CANDIDATE_SQL");
        sqlField.setAccessible(true);
        String sql = (String) sqlField.get(null);
        String normalized = normalizeSql(sql);
        require(normalized.contains(
                        "FROM VANILLA_REPOSITORY_CREATION_WAL INDEXED BY VANILLA_REPOSITORY_CREATION_RECONCILIATION"),
                "Discovery does not force the existing reconciliation index");
        require(normalized.contains("CONTRACT_VERSION = 1")
                        && normalized.contains("REPOSITORY_KIND = 'VANILLA'")
                        && normalized.contains("STATUS = 'INTENT'")
                        && normalized.contains("RESULT_REPOSITORY_STATE = 'RECOVERY_REQUIRED'")
                        && normalized.contains("REVISION = 1")
                        && normalized.contains("BLOCKED_REASON IS NULL"),
                "Discovery does not use the exact contract-v1 pending predicate");
        require(normalized.contains("ORDER BY REPOSITORY_ID ASC, IDEMPOTENCY_KEY ASC")
                        && normalized.endsWith("LIMIT 1"),
                "Discovery is not deterministic and bounded to one candidate");
        require(explainQueryUsesReconciliationIndex(sql),
                "SQLite did not execute discovery through the existing reconciliation index");
    }

    void requireExactCandidate(String idempotencyKey, DataTable table) {
        require(IDEMPOTENCY_KEY.equals(canonicalUuid(idempotencyKey, "candidate key")),
                "The candidate key changed");
        Map<String, String> contract = table.asMap(String.class, String.class);
        require(contract.size() == 7
                        && "exact required value".equals(contract.get("candidate predicate"))
                        && "1".equals(contract.get("contract version"))
                        && "VANILLA".equals(contract.get("RepositoryKind"))
                        && "INTENT".equals(contract.get("WAL status"))
                        && "RECOVERY_REQUIRED".equals(contract.get("result RepositoryState"))
                        && "1".equals(contract.get("monotonic revision"))
                        && "absent".equals(contract.get("blocked reason")),
                "The declared pending-candidate predicate changed");
        require(freshProbe.discoveryCandidates.equals(List.of(IDEMPOTENCY_KEY)),
                "The 0..1 discovery Mono emitted a different candidate");
    }

    void requireKeyOnlyCandidate() {
        require(freshProbe.candidateComponentNames.equals(List.of("idempotencyKey"))
                        && freshProbe.candidateComponentTypes.equals(List.of(UUID.class.getName())),
                "The immutable reconciliation candidate exposes more than its UUID key");
    }

    void requireOneCompletionDelegation() {
        require(freshProbe.intentLoadKeys.equals(List.of(IDEMPOTENCY_KEY)),
                "The startup reconciler did not delegate the discovered key exactly once");
        require(freshProbe.before(Event.CANDIDATE_EMITTED, 1, Event.INTENT_LOAD_REQUESTED, 1),
                "Completion delegation preceded durable candidate discovery");
    }

    void requireReloadedRetainedState() {
        Intent intent = freshProbe.loadedIntent;
        require(intent != null
                        && intent.idempotencyKey().equals(IDEMPOTENCY_KEY)
                        && intent.principalId().equals(PRINCIPAL_ID)
                        && intent.parentGroupId().value().equals(PARENT_GROUP_ID)
                        && intent.repositoryId().value().equals(REPOSITORY_ID)
                        && intent.repositoryName().value().equals(REPOSITORY_NAME)
                        && "VANILLA".equals(intent.repositoryKind().name())
                        && "INTENT".equals(intent.status().name())
                        && "RECOVERY_REQUIRED".equals(intent.resultRepositoryState().name())
                        && intent.revision() == 1L,
                "The completion path did not reload the exact retained revision-1 intent");
        require(freshProbe.completionRequest != null
                        && freshProbe.completionRequest.intent().equals(intent),
                "The completion transaction did not receive the reloaded retained intent");
    }

    void requireFreshAuthorizationBeforeGit(
            String principalId, String capability, String parentGroupId) {
        require(PRINCIPAL_ID.equals(canonicalUuid(principalId, "retained principal"))
                        && REQUIRED_CAPABILITY.equals(capability)
                        && PARENT_GROUP_ID.equals(canonicalUuid(parentGroupId, "stable parent")),
                "The fresh current-authorization identity or capability changed");
        require(freshProbe.authorizationCalls.size() == 2
                        && freshProbe.authorizationCalls.getFirst()
                                .matches(PRINCIPAL_ID, PARENT_GROUP_ID),
                "Fresh completion did not reauthorize the retained principal and parent");
        require(freshProbe.before(Event.AUTHORIZATION_RESOLVED, 1, Event.GIT_REQUESTED, 1),
                "Fresh current authorization did not immediately precede Git");
    }

    void requireFreshUuidOnlyGitBoundary(String repositoryId) {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId")),
                "The fresh Git boundary RepositoryId changed");
        require(freshProbe.gitInputs.equals(List.of(new RepositoryId(REPOSITORY_ID))),
                "Fresh reconciliation passed more than the retained RepositoryId to Git");
    }

    void requireExistingGitUnchanged() throws Exception {
        requireOnlyOneHostedDirectory();
        requireHostedRepositoryShape();
        HostedPhysicalSnapshot afterReconciliation = readHostedPhysicalSnapshot();
        require(hostedAfterFault.equals(afterReconciliation),
                "Existing Git verification provisioned or mutated hosted storage");
    }

    void requireFreshAuthorizationBeforeCompletion(String capability) {
        require(REQUIRED_CAPABILITY.equals(capability),
                "The completion authorization capability changed");
        require(freshProbe.authorizationCalls.size() == 2
                        && freshProbe.authorizationCalls.get(1)
                                .matches(PRINCIPAL_ID, PARENT_GROUP_ID),
                "SQLite completion did not use the same retained principal and parent");
        require(freshProbe.before(
                        Event.GIT_VERIFIED, 1, Event.AUTHORIZATION_REQUESTED, 2)
                        && freshProbe.before(
                                Event.AUTHORIZATION_RESOLVED, 2, Event.COMPLETION_REQUESTED, 1),
                "The second current authorization did not immediately precede completion");
    }

    void requireAtomicReadyCommit(DataTable table) throws Exception {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 2
                        && "Repository aggregate".equals(rows.getFirst().get("durable record"))
                        && "creation WAL".equals(rows.get(1).get("durable record")),
                "The exact atomic completion changes changed");
        readySnapshot = readCreationSnapshot();
        require(recoverySnapshot.aggregate().sameImmutableFacts(readySnapshot.aggregate())
                        && "READY".equals(readySnapshot.aggregate().repositoryState()),
                "The same Repository aggregate did not transition atomically to READY");
        require(recoverySnapshot.reservation().equals(readySnapshot.reservation())
                        && recoverySnapshot.grants().equals(readySnapshot.grants()),
                "Completion changed the retained reservation or creator grants");
        require(recoverySnapshot.wal().sameFrozenFacts(readySnapshot.wal())
                        && "COMPLETED".equals(readySnapshot.wal().status())
                        && "READY".equals(readySnapshot.wal().resultRepositoryState())
                        && readySnapshot.wal().revision() == 2L
                        && readySnapshot.wal().blockedReason() == null,
                "The same WAL did not advance atomically to COMPLETED/READY revision 2");
    }

    void requireNoPreCommitResult() {
        require(freshProbe.readyVisibleBeforeCompletion == Boolean.FALSE,
                "READY was visible before the completion transaction");
        require(freshProbe.readyVisibleAtPortResult == Boolean.TRUE,
                "The completion result was emitted before durable READY became visible");
    }

    void requireOneExactReadyResult(String outcome, String canonicalRoute) {
        require("READY".equals(outcome) && CANONICAL_ROUTE.equals(canonicalRoute),
                "The expected post-commit result changed");
        OnlineVanillaRepositoryCompletionPort.Result result = freshProbe.completionPortResult;
        require(freshProbe.completionPortResults.get() == 1
                        && result != null
                        && result.repository().id().value().equals(REPOSITORY_ID)
                        && result.repository().parentId().value().equals(PARENT_GROUP_ID)
                        && result.repository().name().value().equals(REPOSITORY_NAME)
                        && "VANILLA".equals(result.repository().kind().name())
                        && "READY".equals(result.repository().state().name())
                        && CANONICAL_ROUTE.equals(result.canonicalRoute()),
                "The existing completion path did not emit one exact post-commit READY result");
        freshProbe.applicationResultSignals.set(1);
    }

    void requireExactTotals(DataTable table) throws Exception {
        require(table.asMaps(String.class, String.class).size() == 6,
                "The retained-authority total declaration changed");
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM namespace_repository_catalog
                             WHERE repository_id = ? AND repository_state = 'READY'),
                            (SELECT COUNT(*) FROM namespace_stable_sibling_reservation
                             WHERE parent_group_id = ? AND admitted_name = ?
                               AND owner_type = 'REPOSITORY' AND owner_id = ?),
                            (SELECT COUNT(*) FROM current_repository_permission_grant
                             WHERE repository_id = ? AND principal_id = ?
                               AND permission IN ('REPOSITORY_READ', 'REPOSITORY_PUSH')),
                            (SELECT COUNT(*) FROM vanilla_repository_creation_wal
                             WHERE idempotency_key = ? AND status = 'COMPLETED'
                               AND result_repository_state = 'READY' AND revision = 2)
                        """)) {
            statement.setString(1, REPOSITORY_ID.toString());
            statement.setString(2, PARENT_GROUP_ID.toString());
            statement.setString(3, REPOSITORY_NAME);
            statement.setString(4, REPOSITORY_ID.toString());
            statement.setString(5, REPOSITORY_ID.toString());
            statement.setString(6, PRINCIPAL_ID.toString());
            statement.setString(7, IDEMPOTENCY_KEY.toString());
            try (ResultSet result = statement.executeQuery()) {
                require(result.next()
                                && result.getInt(1) == 1
                                && result.getInt(2) == 1
                                && result.getInt(3) == 2
                                && result.getInt(4) == 1
                                && !result.next(),
                        "The durable retained-authority totals changed");
            }
        }
        requireOnlyOneHostedDirectory();
        require(freshProbe.applicationResultSignals.get() == 1,
                "The post-commit READY result total changed");
    }

    void requireNoDuplicateEffects() throws Exception {
        require(beginResult != null
                        && beginResult.repositoryId().value().equals(REPOSITORY_ID)
                        && readySnapshot != null
                        && recoverySnapshot.aggregate().sameImmutableFacts(readySnapshot.aggregate()),
                "Startup recovery replaced or reallocated the Repository identity");
        require(freshProbe.realCompletionDelegations.get() == 1
                        && freshProbe.faultSignals.get() == 0,
                "Fresh reconciliation repeated or bypassed the real completion transaction");
        Class<?> reconcilerType = requiredClass(RECONCILER_CLASS);
        List<String> collaboratorTypes = Stream.of(reconcilerType.getDeclaredFields())
                .map(field -> field.getType().getName())
                .toList();
        require(collaboratorTypes.stream().noneMatch(type -> type.contains("CreationUseCase")
                        || type.contains("Begin")
                        || type.contains("Governance")
                        || type.contains("Flux")),
                "The reconciler gained a begin, governance, or batching collaborator");
        require(hostedAfterFault.equals(readHostedPhysicalSnapshot()),
                "Startup recovery repeated a Git mutation");
        require(excludedBaseline.equals(readExcludedSnapshot()),
                "Startup recovery changed a legacy or governance authority");
    }

    void requireNoExcludedPersistenceChange() throws Exception {
        require(excludedBaseline.equals(readExcludedSnapshot()),
                "A legacy or governance persistence row changed");
    }

    void requireEmptyAndFailClosedBoundaries() throws Exception {
        CreationSnapshot before = readCreationSnapshot();
        ExcludedSnapshot excludedBefore = readExcludedSnapshot();
        HostedPhysicalSnapshot hostedBefore = readHostedPhysicalSnapshot();
        Class<?> portType = requiredClass(DISCOVERY_PORT_CLASS);
        Object query = freshContext.getBean(portType);
        Method find = portType.getMethod("findNextCandidate");
        Object publisher = find.invoke(query);
        require(publisher instanceof Mono<?>, "Discovery did not return a Mono");
        Signal<?> signal = ((Mono<?>) publisher).materialize().block(TIMEOUT);
        require(signal != null && signal.isOnComplete(),
                "Empty discovery did not complete without a candidate");
        require(before.equals(readCreationSnapshot())
                        && excludedBefore.equals(readExcludedSnapshot())
                        && hostedBefore.equals(readHostedPhysicalSnapshot()),
                "Empty discovery mutated a durable or hosted authority");
        require(firstContextReceipt.faultSignals() == 1
                        && firstContextReceipt.applicationResults() == 0
                        && firstContextReceipt.recoverySnapshot().equals(recoverySnapshot),
                "A failed completion emitted false READY state or result");
        emptyDiscoveryVerified = true;
    }

    void requireNegativeMatricesExcluded() {
        require(emptyDiscoveryVerified,
                "The bounded empty/failure behavior was not verified");
        require(freshProbe.discoverySubscriptions.get() == 2,
                "The scenario expanded beyond one startup and one bounded empty query");
    }

    void requireContextReconstructionClaimOnly() {
        require(processId == ProcessHandle.current().pid()
                        && firstContextClosed
                        && freshContext != null
                        && freshContext.isActive(),
                "The evidence boundary is not two contexts inside one unchanged process");
    }

    void requireRemainingScopeExcluded() {
        Class<?> reconcilerType = requiredClass(RECONCILER_CLASS);
        Map<String, Class<?>> operations = Stream.of(reconcilerType.getDeclaredMethods())
                .filter(method -> !method.isSynthetic())
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Method::getName, Method::getReturnType));
        require(operations.equals(Map.of(
                                "reconcileOnce", Mono.class,
                                "reconcileBatch", Flux.class))
                        && freshProbe.discoveryCandidates.size() == 1
                        && freshProbe.applicationResultSignals.get() == 1,
                "The startup scenario used batching or exposed a scheduling/polling operation");
        require(Stream.of(reconcilerType.getAnnotations())
                        .noneMatch(annotation -> annotation.annotationType().getName()
                                .contains("web.bind.annotation")),
                "The application reconciler acquired a public web mapping");
    }

    @Override
    public void close() throws Exception {
        RuntimeException closeFailure = null;
        if (firstContext != null) {
            try {
                firstContext.close();
            } catch (RuntimeException failure) {
                closeFailure = failure;
            } finally {
                firstContext = null;
                firstProbe = null;
            }
        }
        if (freshContext != null) {
            try {
                freshContext.close();
            } catch (RuntimeException failure) {
                if (closeFailure == null) {
                    closeFailure = failure;
                } else {
                    closeFailure.addSuppressed(failure);
                }
            } finally {
                freshContext = null;
                freshProbe = null;
            }
        }
        if (dataDirectory != null && Files.exists(dataDirectory)) {
            try (Stream<Path> paths = Files.walk(dataDirectory)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
        if (closeFailure != null) {
            throw closeFailure;
        }
    }

    private ConfigurableApplicationContext startProductionContext(
            ContextProbe probe, boolean deterministicRepositoryId) {
        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setRegisterShutdownHook(false);
        application.addInitializers(applicationContext -> {
            if (!(applicationContext instanceof GenericApplicationContext generic)) {
                throw new IllegalStateException(
                        "The production reactive context cannot accept acceptance decorators");
            }
            if (deterministicRepositoryId) {
                generic.registerBean(
                        "reqRepo008DeterministicBeginAdapter",
                        SqliteOnlineVanillaRepositoryCreationBeginTransaction.class,
                        () -> new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                                jdbcUrl, THREAD_CAP, QUEUE_CAP, () -> REPOSITORY_ID),
                        definition -> {
                            definition.setPrimary(true);
                            definition.setDestroyMethodName("close");
                        });
            }
            generic.registerBean(
                    "reqRepo008ObservedCompletionUseCase",
                    OnlineVanillaRepositoryCompletionUseCase.class,
                    () -> probe.observedCompletionUseCase(generic),
                    definition -> definition.setPrimary(true));
            probe.registerDiscoveryObserver(generic);
        });
        application.setDefaultProperties(productionProperties());
        return application.run();
    }

    private Map<String, Object> productionProperties() {
        return Map.ofEntries(
                Map.entry("server.address", "127.0.0.1"),
                Map.entry("server.port", "0"),
                Map.entry("spring.main.banner-mode", "off"),
                Map.entry("logging.level.root", "OFF"),
                Map.entry("magrathea.local-authentication.enabled", "true"),
                Map.entry("magrathea.local-authentication.mode", "LOCAL"),
                Map.entry("magrathea.local-authentication.public-origin", "https://git.example.test"),
                Map.entry("magrathea.local-authentication.data-directory", dataDirectory.toString()),
                Map.entry("magrathea.local-authentication.installation-id", INSTALLATION_ID.toString()),
                Map.entry("magrathea.local-authentication.sqlite.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.sqlite.queue-cap", "8"),
                Map.entry("magrathea.local-authentication.credential-verification.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.credential-verification.queue-cap", "8"),
                Map.entry("magrathea.local-authentication.signing.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.signing.queue-cap", "4"),
                Map.entry("magrathea.local-authentication.token-validation.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.token-validation.queue-cap", "8"));
    }

    private void initializeLocalInstallation() {
        try (SqliteLocalAdministratorRepository repository =
                new SqliteLocalAdministratorRepository(dataDirectory, THREAD_CAP, QUEUE_CAP)) {
            LocalAdministratorRecord administrator = new LocalAdministratorRecord(
                    PRINCIPAL_ID, "local-admin", LOCAL_ADMIN_CREDENTIAL_PHC);
            LocalAdministratorRecord stored = repository.initialize(administrator).block(TIMEOUT);
            require(administrator.equals(stored),
                    "The real LOCAL installation repository changed the administrator");
        }
        InstallationSigningKeyStore signingKeys = new InstallationSigningKeyStore(dataDirectory);
        require(!signingKeys.material().kid().isBlank(),
                "The real LOCAL installation signing key is unavailable");
    }

    private void awaitInitialDiscoveryAttemptWhenAvailable(ContextProbe probe)
            throws InterruptedException {
        if (loadOptional(LIFECYCLE_CLASS) != null) {
            require(probe.awaitDiscovery(Duration.ofSeconds(5)),
                    "The first production lifecycle did not finish its initial empty attempt");
            require(probe.discoveryCandidates.isEmpty(),
                    "The fresh first context discovered a candidate before begin");
        }
    }

    private void insertStableParent() throws SQLException {
        try (Connection connection = open()) {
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
                legacy.setString(1, "engineering/platform");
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
                stable.setString(5, "engineering/platform");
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

    private CreationSnapshot readCreationSnapshot() throws SQLException {
        AggregateSnapshot aggregate;
        ReservationSnapshot reservation;
        List<GrantSnapshot> grants = new ArrayList<>();
        WalSnapshot wal;
        try (Connection connection = open()) {
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT repository_id, parent_group_id, repository_name,
                           repository_kind, repository_state
                    FROM namespace_repository_catalog
                    WHERE repository_id = ?
                    """)) {
                statement.setString(1, REPOSITORY_ID.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The retained Repository aggregate is absent");
                    aggregate = new AggregateSnapshot(
                            result.getString(1),
                            result.getString(2),
                            result.getString(3),
                            result.getString(4),
                            result.getString(5));
                    require(!result.next(), "The retained Repository aggregate is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT parent_group_id, admitted_name, owner_type, owner_id
                    FROM namespace_stable_sibling_reservation
                    WHERE parent_group_id = ? AND admitted_name = ?
                    """)) {
                statement.setString(1, PARENT_GROUP_ID.toString());
                statement.setString(2, REPOSITORY_NAME);
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The retained stable reservation is absent");
                    reservation = new ReservationSnapshot(
                            result.getString(1),
                            result.getString(2),
                            result.getString(3),
                            result.getString(4));
                    require(!result.next(), "The retained stable reservation is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, permission
                    FROM current_repository_permission_grant
                    WHERE repository_id = ?
                    ORDER BY principal_id, permission
                    """)) {
                statement.setString(1, REPOSITORY_ID.toString());
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        grants.add(new GrantSnapshot(result.getString(1), result.getString(2)));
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
                statement.setString(1, IDEMPOTENCY_KEY.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The retained VANILLA creation WAL is absent");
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
                    require(!result.next(), "The retained VANILLA creation WAL is duplicated");
                }
            }
        }
        return new CreationSnapshot(aggregate, reservation, List.copyOf(grants), wal);
    }

    private void requireExactRecoverySnapshot(CreationSnapshot snapshot) {
        require(snapshot.aggregate().equals(new AggregateSnapshot(
                        REPOSITORY_ID.toString(),
                        PARENT_GROUP_ID.toString(),
                        REPOSITORY_NAME,
                        "VANILLA",
                        "RECOVERY_REQUIRED")),
                "The recovery aggregate changed");
        require(snapshot.reservation().equals(new ReservationSnapshot(
                        PARENT_GROUP_ID.toString(),
                        REPOSITORY_NAME,
                        "REPOSITORY",
                        REPOSITORY_ID.toString())),
                "The stable Repository reservation changed");
        require(Set.copyOf(snapshot.grants()).equals(Set.of(
                        new GrantSnapshot(PRINCIPAL_ID.toString(), "REPOSITORY_READ"),
                        new GrantSnapshot(PRINCIPAL_ID.toString(), "REPOSITORY_PUSH"))),
                "The creator direct grant pair changed");
        require(snapshot.wal().idempotencyKey().equals(IDEMPOTENCY_KEY.toString())
                        && snapshot.wal().contractVersion() == 1
                        && snapshot.wal().requestFingerprint().matches("sha256:[0-9a-f]{64}")
                        && snapshot.wal().principalId().equals(PRINCIPAL_ID.toString())
                        && snapshot.wal().parentGroupId().equals(PARENT_GROUP_ID.toString())
                        && snapshot.wal().repositoryName().equals(REPOSITORY_NAME)
                        && snapshot.wal().repositoryKind().equals("VANILLA")
                        && snapshot.wal().repositoryId().equals(REPOSITORY_ID.toString())
                        && snapshot.wal().canonicalRoute().equals(CANONICAL_ROUTE)
                        && snapshot.wal().status().equals("INTENT")
                        && snapshot.wal().resultRepositoryState().equals("RECOVERY_REQUIRED")
                        && snapshot.wal().revision() == 1L
                        && snapshot.wal().blockedReason() == null,
                "The exact contract-v1 revision-1 WAL INTENT changed");
    }

    private ExcludedSnapshot readExcludedSnapshot() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = open()) {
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
        return new ExcludedSnapshot(List.copyOf(rows));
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

    private HostedPhysicalSnapshot readHostedPhysicalSnapshot() throws Exception {
        require(Files.isDirectory(hostedRepository, LinkOption.NOFOLLOW_LINKS),
                "The hosted Repository is absent");
        List<HostedPathSnapshot> entries;
        try (Stream<Path> paths = Files.walk(hostedRepository)) {
            entries = paths.sorted(Comparator.comparing(path -> hostedRepository
                            .relativize(path)
                            .toString()))
                    .map(this::hostedPathSnapshot)
                    .toList();
        }
        return new HostedPhysicalSnapshot(entries);
    }

    private HostedPathSnapshot hostedPathSnapshot(Path path) {
        String relative = hostedRepository.relativize(path).toString();
        String stableRelative = relative.isEmpty() ? "." : relative.replace('\\', '/');
        try {
            if (Files.isSymbolicLink(path)) {
                return new HostedPathSnapshot(
                        stableRelative,
                        "SYMBOLIC_LINK",
                        -1L,
                        Files.readSymbolicLink(path).toString());
            }
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                return new HostedPathSnapshot(stableRelative, "DIRECTORY", -1L, "");
            }
            if (Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                byte[] bytes = Files.readAllBytes(path);
                return new HostedPathSnapshot(
                        stableRelative, "REGULAR_FILE", bytes.length, sha256(bytes));
            }
            return new HostedPathSnapshot(stableRelative, "OTHER", -1L, "");
        } catch (Exception failure) {
            throw new HostedSnapshotFailure(failure);
        }
    }

    private void requireHostedRepositoryShape() throws Exception {
        try (org.eclipse.jgit.lib.Repository repository = new FileRepositoryBuilder()
                .setGitDir(hostedRepository.toFile())
                .setBare()
                .build()) {
            var head = repository.exactRef(Constants.HEAD);
            require(repository.isBare()
                            && repository.getConfig().getLong(
                                    "core", null, "repositoryFormatVersion", 0L) == 1L
                            && "reftable".equals(repository.getConfig().getString(
                                    "extensions", null, "refStorage"))
                            && head != null
                            && head.isSymbolic()
                            && Constants.R_HEADS.concat("main")
                                    .equals(head.getTarget().getName())
                            && repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS).isEmpty(),
                    "The hosted JGit Repository is not the established compatible empty shape");
            try (Stream<Path> objects = Files.walk(hostedRepository.resolve(Constants.OBJECTS))) {
                require(objects.noneMatch(path -> Files.isRegularFile(
                                path, LinkOption.NOFOLLOW_LINKS)),
                        "The compatible hosted Repository contains a tenant object");
            }
        }
    }

    private void requireOnlyOneHostedDirectory() throws Exception {
        require(Files.isDirectory(hostedRoot, LinkOption.NOFOLLOW_LINKS)
                        && Files.isDirectory(hostedRepository, LinkOption.NOFOLLOW_LINKS),
                "The hosted-storage authority is unavailable");
        try (Stream<Path> children = Files.list(hostedRoot)) {
            require(children.map(path -> path.getFileName().toString()).sorted().toList()
                            .equals(List.of(hostedDirectoryName)),
                    "Hosted storage contains a duplicate or differently addressed directory");
        }
        require(Files.notExists(hostedRoot.resolve(REPOSITORY_ID.toString())),
                "A raw UUID hosted directory was created");
    }

    private boolean readyStateIsCommitted() {
        try (Connection connection = open();
                PreparedStatement statement = connection.prepareStatement("""
                        SELECT
                            (SELECT COUNT(*) FROM namespace_repository_catalog
                             WHERE repository_id = ? AND repository_state = 'READY'),
                            (SELECT COUNT(*) FROM vanilla_repository_creation_wal
                             WHERE idempotency_key = ? AND status = 'COMPLETED'
                               AND result_repository_state = 'READY' AND revision = 2)
                        """)) {
            statement.setString(1, REPOSITORY_ID.toString());
            statement.setString(2, IDEMPOTENCY_KEY.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        && result.getInt(1) == 1
                        && result.getInt(2) == 1
                        && !result.next();
            }
        } catch (SQLException failure) {
            throw new AssertionError("Cannot observe durable READY state", failure);
        }
    }

    private boolean explainQueryUsesReconciliationIndex(String sql) throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("EXPLAIN QUERY PLAN " + sql)) {
            List<String> details = new ArrayList<>();
            while (result.next()) {
                details.add(result.getString("detail"));
            }
            return details.stream().anyMatch(detail -> detail != null
                    && detail.contains("vanilla_repository_creation_reconciliation"));
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private Map<String, Integer> captureRelevantBeanIdentities(
            ConfigurableApplicationContext context) {
        Map<String, Integer> identities = new LinkedHashMap<>();
        for (Class<?> type : List.of(
                OnlineVanillaRepositoryCreationUseCase.class,
                OnlineVanillaRepositoryCompletionUseCase.class,
                SqliteOnlineVanillaRepositoryCreationBeginTransaction.class,
                SqliteOnlineVanillaRepositoryCompletionTransaction.class,
                LocalBareHostedRepositoryProvisioningAdapter.class)) {
            Object bean = context.getBean(type);
            identities.put(type.getName(), System.identityHashCode(bean));
        }
        for (String typeName : List.of(
                DISCOVERY_ADAPTER_CLASS, RECONCILER_CLASS, LIFECYCLE_CLASS)) {
            Object bean = optionalBean(context, typeName);
            if (bean != null) {
                identities.put(typeName, System.identityHashCode(bean));
            }
        }
        return Map.copyOf(identities);
    }

    private static Object optionalBean(
            ConfigurableApplicationContext context, String className) {
        Class<?> type = loadOptional(className);
        if (type == null) {
            return null;
        }
        Map<?, ?> beans = context.getBeansOfType(type);
        return beans.size() == 1 ? beans.values().iterator().next() : null;
    }

    private static boolean lifecycleSchedulerDisposed(Object lifecycle) {
        try {
            var field = lifecycle.getClass().getDeclaredField("lifecycleScheduler");
            field.setAccessible(true);
            Object scheduler = field.get(lifecycle);
            return scheduler instanceof reactor.core.scheduler.Scheduler actual
                    && actual.isDisposed();
        } catch (ReflectiveOperationException failure) {
            return false;
        }
    }

    private static void requirePublisherRejected(Mono<?> publisher, String subject) {
        Signal<?> signal = publisher.materialize().block(Duration.ofSeconds(2));
        require(signal != null && signal.isOnError(),
                "The discarded " + subject + " still accepted work");
    }

    private static String normalizeSql(String sql) {
        return sql.replaceAll("\\s+", " ").trim().toUpperCase(java.util.Locale.ROOT);
    }

    private static Class<?> requiredClass(String className) {
        Class<?> type = loadOptional(className);
        require(type != null, "Required production type is absent: " + className);
        return type;
    }

    private static Class<?> loadOptional(String className) {
        try {
            return Class.forName(className);
        } catch (ClassNotFoundException absent) {
            return null;
        }
    }

    private static boolean directoryIsEmpty(Path directory) throws Exception {
        try (Stream<Path> children = Files.list(directory)) {
            return children.findAny().isEmpty();
        }
    }

    private static String fileKey(Path path) throws Exception {
        Object key = Files.readAttributes(
                        path,
                        java.nio.file.attribute.BasicFileAttributes.class,
                        LinkOption.NOFOLLOW_LINKS)
                .fileKey();
        return String.valueOf(key);
    }

    private static UUID canonicalUuid(String raw, String subject) {
        try {
            UUID value = UUID.fromString(raw);
            require(value.toString().equals(raw), subject + " is not canonical UUID text");
            return value;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a UUID", failure);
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

    private static final class ContextProbe {

        private final VanillaRepositoryStartupReconciliationHarness harness;
        private final boolean firstContext;
        private final AtomicBoolean faultArmed = new AtomicBoolean();
        private final AtomicInteger faultSignals = new AtomicInteger();
        private final AtomicInteger realCompletionDelegations = new AtomicInteger();
        private final AtomicInteger completionPortResults = new AtomicInteger();
        private final AtomicInteger applicationResultSignals = new AtomicInteger();
        private final AtomicInteger discoveryCalls = new AtomicInteger();
        private final AtomicInteger discoverySubscriptions = new AtomicInteger();
        private final CountDownLatch discoveryTerminal = new CountDownLatch(1);
        private final CountDownLatch completionTerminal = new CountDownLatch(1);
        private final List<Event> events = new CopyOnWriteArrayList<>();
        private final List<AuthorizationCall> authorizationCalls =
                new CopyOnWriteArrayList<>();
        private final List<RepositoryId> gitInputs = new CopyOnWriteArrayList<>();
        private final List<UUID> intentLoadKeys = new CopyOnWriteArrayList<>();
        private final List<UUID> discoveryCandidates = new CopyOnWriteArrayList<>();
        private volatile List<String> candidateComponentNames = List.of();
        private volatile List<String> candidateComponentTypes = List.of();
        private volatile Intent loadedIntent;
        private volatile OnlineVanillaRepositoryCompletionPort.Request completionRequest;
        private volatile OnlineVanillaRepositoryCompletionPort.Result completionPortResult;
        private volatile Boolean readyVisibleBeforeCompletion;
        private volatile Boolean readyVisibleAtPortResult;

        private ContextProbe(
                VanillaRepositoryStartupReconciliationHarness harness,
                boolean firstContext) {
            this.harness = harness;
            this.firstContext = firstContext;
        }

        private OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase(
                GenericApplicationContext context) {
            GroupCatalogAuthorizationPort authorization = context.getBean(
                    CurrentStableGroupRepositoryCreationAuthorizationAcl.class);
            SqliteOnlineVanillaRepositoryCompletionTransaction completion =
                    context.getBean(SqliteOnlineVanillaRepositoryCompletionTransaction.class);
            LocalHostedRepositoryReadinessAcl hosted =
                    context.getBean(LocalHostedRepositoryReadinessAcl.class);

            GroupCatalogAuthorizationPort observedAuthorization = (principal, parent) ->
                    Mono.defer(() -> {
                        authorizationCalls.add(new AuthorizationCall(principal, parent));
                        events.add(Event.AUTHORIZATION_REQUESTED);
                        return authorization.resolveCurrentPrincipalCapabilities(principal, parent)
                                .doOnNext(ignored -> events.add(Event.AUTHORIZATION_RESOLVED));
                    });
            OnlineVanillaRepositoryCompletionIntentPort observedIntent = key ->
                    Mono.defer(() -> {
                        intentLoadKeys.add(key);
                        events.add(Event.INTENT_LOAD_REQUESTED);
                        return completion.loadExactIntent(key).doOnNext(intent -> {
                            loadedIntent = intent;
                            events.add(Event.INTENT_LOADED);
                        });
                    });
            OnlineVanillaHostedRepositoryReadinessPort observedHosted = repositoryId ->
                    Mono.defer(() -> {
                        gitInputs.add(repositoryId);
                        events.add(Event.GIT_REQUESTED);
                        return hosted.provisionAndVerifyEmpty(repositoryId)
                                .doOnNext(ignored -> events.add(Event.GIT_VERIFIED));
                    });
            OnlineVanillaRepositoryCompletionPort observedCompletion = request ->
                    Mono.defer(() -> {
                        completionRequest = request;
                        readyVisibleBeforeCompletion = harness.readyStateIsCommitted();
                        if (faultArmed.compareAndSet(true, false)) {
                            faultSignals.incrementAndGet();
                            events.add(Event.FAULT_TERMINATED);
                            return Mono.error(new ControlledAcceptanceFault());
                        }
                        realCompletionDelegations.incrementAndGet();
                        events.add(Event.COMPLETION_REQUESTED);
                        return completion.complete(request).doOnNext(result -> {
                            completionPortResult = result;
                            completionPortResults.incrementAndGet();
                            readyVisibleAtPortResult = harness.readyStateIsCommitted();
                            events.add(Event.COMPLETION_COMMITTED);
                            completionTerminal.countDown();
                        }).doOnError(ignored -> completionTerminal.countDown());
                    });
            return new OnlineVanillaRepositoryCompletionUseCase(
                    observedAuthorization, observedIntent, observedHosted, observedCompletion);
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        private void registerDiscoveryObserver(GenericApplicationContext context) {
            Class<?> portType = loadOptional(DISCOVERY_PORT_CLASS);
            Class<?> adapterType = loadOptional(DISCOVERY_ADAPTER_CLASS);
            if (portType == null || adapterType == null) {
                return;
            }
            context.registerBean(
                    "reqRepo008ObservedDiscoveryPort",
                    (Class) portType,
                    () -> Proxy.newProxyInstance(
                            portType.getClassLoader(),
                            new Class<?>[] {portType},
                            (proxy, method, arguments) -> invokeDiscovery(
                                    proxy,
                                    method,
                                    arguments,
                                    context.getBean(adapterType))),
                    definition -> definition.setPrimary(true));
        }

        private Object invokeDiscovery(
                Object proxy, Method method, Object[] arguments, Object delegate) throws Throwable {
            if (method.getDeclaringClass().equals(Object.class)) {
                return switch (method.getName()) {
                    case "toString" -> "REQ-REPO-008 observed production discovery port";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == arguments[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                };
            }
            if (!"findNextCandidate".equals(method.getName())
                    || method.getParameterCount() != 0) {
                throw new UnsupportedOperationException(
                        "Unexpected reconciliation query method " + method);
            }
            discoveryCalls.incrementAndGet();
            events.add(Event.DISCOVERY_REQUESTED);
            Mono<?> source;
            try {
                source = (Mono<?>) method.invoke(delegate);
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
            return Mono.defer(() -> {
                discoverySubscriptions.incrementAndGet();
                events.add(Event.DISCOVERY_SUBSCRIBED);
                return source.doOnNext(candidate -> {
                            captureCandidate(candidate);
                            events.add(Event.CANDIDATE_EMITTED);
                        })
                        .doOnSuccess(ignored -> discoveryTerminal.countDown())
                        .doOnError(ignored -> discoveryTerminal.countDown());
            });
        }

        private void captureCandidate(Object candidate) {
            var components = candidate.getClass().getRecordComponents();
            require(components != null, "The reconciliation candidate is not immutable record data");
            candidateComponentNames = Stream.of(components)
                    .map(java.lang.reflect.RecordComponent::getName)
                    .toList();
            candidateComponentTypes = Stream.of(components)
                    .map(component -> component.getType().getName())
                    .toList();
            try {
                Object value = components[0].getAccessor().invoke(candidate);
                require(value instanceof UUID, "The reconciliation candidate key is not UUID data");
                discoveryCandidates.add((UUID) value);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Cannot inspect the reconciliation candidate", failure);
            }
        }

        private boolean awaitDiscovery(Duration timeout) throws InterruptedException {
            return discoveryTerminal.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        private boolean awaitCompletion(Duration timeout) throws InterruptedException {
            return completionTerminal.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        private boolean before(Event first, int firstOccurrence, Event second, int secondOccurrence) {
            return occurrence(first, firstOccurrence) < occurrence(second, secondOccurrence);
        }

        private int occurrence(Event event, int occurrence) {
            int seen = 0;
            for (int index = 0; index < events.size(); index++) {
                if (events.get(index) == event && ++seen == occurrence) {
                    return index;
                }
            }
            return Integer.MAX_VALUE;
        }
    }

    private enum Event {
        DISCOVERY_REQUESTED,
        DISCOVERY_SUBSCRIBED,
        CANDIDATE_EMITTED,
        INTENT_LOAD_REQUESTED,
        INTENT_LOADED,
        AUTHORIZATION_REQUESTED,
        AUTHORIZATION_RESOLVED,
        GIT_REQUESTED,
        GIT_VERIFIED,
        FAULT_TERMINATED,
        COMPLETION_REQUESTED,
        COMPLETION_COMMITTED
    }

    private record AuthorizationCall(String principalId, GroupId parentGroupId) {
        boolean matches(UUID principal, UUID parent) {
            return principal.toString().equals(principalId)
                    && parent.equals(parentGroupId.value());
        }
    }

    private record FirstContextReceipt(
            Map<String, Integer> beanIdentities,
            int probeIdentity,
            boolean lifecycleDisposed,
            int faultSignals,
            int applicationResults,
            CreationSnapshot recoverySnapshot) {
    }

    private record AggregateSnapshot(
            String repositoryId,
            String parentGroupId,
            String repositoryName,
            String repositoryKind,
            String repositoryState) {

        boolean sameImmutableFacts(AggregateSnapshot other) {
            return repositoryId.equals(other.repositoryId)
                    && parentGroupId.equals(other.parentGroupId)
                    && repositoryName.equals(other.repositoryName)
                    && repositoryKind.equals(other.repositoryKind);
        }
    }

    private record ReservationSnapshot(
            String parentGroupId, String admittedName, String ownerType, String ownerId) {
    }

    private record GrantSnapshot(String principalId, String permission) {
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

        boolean sameFrozenFacts(WalSnapshot other) {
            return idempotencyKey.equals(other.idempotencyKey)
                    && contractVersion == other.contractVersion
                    && requestFingerprint.equals(other.requestFingerprint)
                    && principalId.equals(other.principalId)
                    && parentGroupId.equals(other.parentGroupId)
                    && repositoryName.equals(other.repositoryName)
                    && repositoryKind.equals(other.repositoryKind)
                    && repositoryId.equals(other.repositoryId)
                    && canonicalRoute.equals(other.canonicalRoute);
        }
    }

    private record CreationSnapshot(
            AggregateSnapshot aggregate,
            ReservationSnapshot reservation,
            List<GrantSnapshot> grants,
            WalSnapshot wal) {
    }

    private record ExcludedSnapshot(List<String> rows) {
    }

    private record HostedPhysicalSnapshot(List<HostedPathSnapshot> entries) {
        private HostedPhysicalSnapshot {
            entries = List.copyOf(entries);
        }
    }

    private record HostedPathSnapshot(
            String relativePath, String kind, long size, String content) {
    }

    private static final class ControlledAcceptanceFault extends RuntimeException {
        private ControlledAcceptanceFault() {
            super("Controlled acceptance termination after trusted Git verification");
        }
    }

    private static final class HostedSnapshotFailure extends RuntimeException {
        private HostedSnapshotFailure(Throwable cause) {
            super(cause);
        }
    }
}
