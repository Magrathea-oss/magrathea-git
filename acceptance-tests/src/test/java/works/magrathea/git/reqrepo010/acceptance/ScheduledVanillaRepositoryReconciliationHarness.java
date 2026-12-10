package works.magrathea.git.reqrepo010.acceptance;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import io.cucumber.datatable.DataTable;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.Ordered;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Scheduler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationCommand;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCreationUseCase;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler;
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

/** Real production lifecycle, file SQLite, and UUID-addressed JGit harness for REQ-REPO-010. */
final class ScheduledVanillaRepositoryReconciliationHarness implements AutoCloseable {

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final UUID INSTALLATION_ID =
            UUID.fromString("7a6b5c4d-3e2f-4019-8a7b-6c5d4e3f2010");
    private static final UUID PRINCIPAL_ID =
            UUID.fromString("4d3e2f10-9a87-4c65-b321-7e8d9c0a1f24");
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("10000000-0000-4000-8000-000000000010");
    private static final UUID PARENT_GROUP_ID =
            UUID.fromString("b6c7d8e9-f012-4a34-8567-89abcdef0123");
    private static final UUID REPOSITORY_ID =
            UUID.fromString("9f8e7d6c-5b4a-4321-9876-0fedcba98765");
    private static final UUID IDEMPOTENCY_KEY =
            UUID.fromString("7f3a2c91-0d64-4e87-b5a2-91c0d6e4f738");
    private static final String REPOSITORY_NAME = "signal-garden";
    private static final String CANONICAL_ROUTE = "engineering/reliability/signal-garden";
    private static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final Duration FIXED_DELAY = Duration.ofSeconds(3);
    private static final Duration MAXIMUM_CYCLE_DURATION = Duration.ofSeconds(1);
    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final Duration ABSENT_RETRY_OBSERVATION = Duration.ofSeconds(5);
    private static final String REQUIREMENT_TAG = "@REQ-REPO-010";
    private static final String REQUIRED_TAG_LINE =
            "  @REQ-REPO-010 @functional-requirement @non-functional-requirement "
                    + "@implemented-and-validated\n";
    private static final String REQUIRED_SCENARIO_TITLE_LINE =
            "  Scenario: Recover one pending VANILLA creation through "
                    + "serial fixed-delay reconciliation\n";
    private static final String PROMOTION_EVIDENCE_DIRECTORY =
            "docs/reports/req-repo-010-scheduled-reconciliation-promotion";
    private static final String PROMOTION_MANIFEST_SHA256 =
            "88dd9fb37ee66cfa96bc898fb7b27ccdb7274a8027fc81145a829cb6d17f1417";
    private static final String TECHNICAL_EVIDENCE_DIRECTORY =
            "docs/reports/req-repo-010-scheduled-reconciliation";
    private static final String TECHNICAL_MANIFEST_SHA256 =
            "54ba072764b439599896ea919c4679b012d3056a0e4eb27fc6654e492a6376ae";
    private static final String SCHEDULED_RETRY_RED_RECEIPT_SHA256 =
            "9287db9d9eade87ad60267894eacb3959f1ab9e0c39e7f113b01bf3b4fd26d17";
    private static final String SCHEDULED_RETRY_RAW_SHA256 =
            "5fddb8ee7b6a0cbeb046fe560627809628b0a7e1d065f25db327589386e365ed";
    private static final String DEADLINE_DRAINING_RED_RECEIPT_SHA256 =
            "516eba9021364f1d13e5f3174e630d1d91d74815477c87e0c4053e909ec49d6d";
    private static final String DEADLINE_DRAINING_RAW_SHA256 =
            "6e1220c629e48336a54c76ab38a733578493c5cbaf98394a4dacfed9dcb7684c";
    private static final String RECONCILIATION_PREFIX =
            "magrathea.local-authentication.vanilla-repository-reconciliation";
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
    private static final List<String> LIFECYCLE_CLASS_NAMES = List.of(
            "works.magrathea.git.bootstrap.VanillaRepositoryReconciliationLifecycle",
            "works.magrathea.git.bootstrap.VanillaRepositoryStartupReconciliationLifecycle");
    private static final String FAILED_LOG =
            "VANILLA Repository reconciliation cycle failed safely";
    private static final String READY_LOG =
            "VANILLA Repository reconciliation cycle completed with one READY result";
    private static final String EMPTY_LOG =
            "VANILLA Repository reconciliation cycle completed empty";
    private static final String DEADLINE_LOG =
            "VANILLA Repository reconciliation cycle outcome "
                    + "DEADLINE_EXCEEDED timed-out-draining";

    private final CountDownLatch preReadyPrepared = new CountDownLatch(1);
    private final CountDownLatch releaseReadyPublication = new CountDownLatch(1);
    private final CountDownLatch applicationRunReturned = new CountDownLatch(1);
    private final AtomicReference<Throwable> startupFailure = new AtomicReference<>();
    private final ReconciliationProbe probe = new ReconciliationProbe(this);
    private final Set<Long> initialDescendantPids = ProcessHandle.current()
            .descendants()
            .map(ProcessHandle::pid)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    private Path dataDirectory;
    private Path catalogDatabase;
    private Path hostedRoot;
    private Path hostedRepository;
    private String hostedDirectoryName;
    private String jdbcUrl;
    private Thread startupThread;
    private volatile ConfigurableApplicationContext context;
    private volatile ConfigurableApplicationContext returnedContext;
    private OnlineVanillaRepositoryCreationUseCase.Result beginResult;
    private CreationSnapshot recoverySnapshot;
    private CreationSnapshot readySnapshot;
    private ExcludedSnapshot excludedBaseline;
    private HostedPhysicalSnapshot hostedBaseline;
    private Object lifecycle;
    private Scheduler lifecycleScheduler;
    private Disposable outerSubscription;
    private List<Scheduler> contextSchedulers = List.of();
    private boolean secondCycleStarted;
    private boolean thirdCycleStarted;
    private boolean fourthCycleStarted;
    private boolean fifthCycleStarted;
    private boolean deadlineObserved;
    private boolean heldBeyondDelayObserved;
    private boolean contextClosed;
    private int cyclesAtClose;
    private int logsAtClose;

    void openProductionContext() throws Exception {
        require(dataDirectory == null && context == null,
                "The production context was already prepared");
        dataDirectory = Files.createTempDirectory("req-repo-010-");
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        catalogDatabase = dataDirectory.resolve("namespace-catalog.sqlite");
        hostedRoot = dataDirectory.resolve("hosted-repositories");
        hostedDirectoryName = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(REPOSITORY_ID.toString().getBytes(StandardCharsets.UTF_8))
                + ".git";
        hostedRepository = hostedRoot.resolve(hostedDirectoryName);
        jdbcUrl = "jdbc:sqlite:" + catalogDatabase;
        require(Files.notExists(catalogDatabase) && Files.notExists(hostedRoot),
                "The acceptance authorities were not fresh");
        initializeLocalInstallation();

        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setRegisterShutdownHook(false);
        application.addInitializers(applicationContext -> registerAcceptanceDecorators(
                (GenericApplicationContext) applicationContext));
        application.addListeners(
                new PreReadyPreparationListener(this),
                new ReadyEventObserver(probe));
        application.setDefaultProperties(productionProperties());

        startupThread = Thread.ofPlatform()
                .name("req-repo-010-context-startup")
                .unstarted(() -> {
                    try {
                        returnedContext = application.run();
                    } catch (Throwable failure) {
                        startupFailure.compareAndSet(null, failure);
                    } finally {
                        applicationRunReturned.countDown();
                    }
                });
        startupThread.start();
        boolean prepared = preReadyPrepared.await(
                TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        throwIfStartupFailed();
        require(prepared,
                "The production context did not reach its bounded pre-ready barrier");
        require(context != null && context.isActive(),
                "The production context was not active before its ready event");
        require(Files.isRegularFile(catalogDatabase, LinkOption.NOFOLLOW_LINKS)
                        && Files.isDirectory(hostedRoot, LinkOption.NOFOLLOW_LINKS),
                "The production context did not open real private authorities");
    }

    void requireExactPendingCreation(DataTable table) throws Exception {
        Map<String, String> facts = table.asMap(String.class, String.class);
        require(facts.size() == 14
                        && "exact value".equals(facts.get("retained fact"))
                        && "CREATE_VANILLA_REPOSITORY".equals(facts.get("operation"))
                        && IDEMPOTENCY_KEY.toString().equals(facts.get("canonical idempotency key"))
                        && "1".equals(facts.get("contract version"))
                        && "the established exact contract-version-1 fingerprint for this retained request"
                                .equals(facts.get("request fingerprint"))
                        && PRINCIPAL_ID.toString().equals(facts.get("retained principal ID"))
                        && PARENT_GROUP_ID.toString().equals(facts.get("stable parent GroupId"))
                        && REPOSITORY_ID.toString().equals(facts.get("allocated RepositoryId"))
                        && REPOSITORY_NAME.equals(facts.get("exact RepositoryName"))
                        && "VANILLA".equals(facts.get("RepositoryKind"))
                        && CANONICAL_ROUTE.equals(facts.get("canonical route snapshot"))
                        && "RECOVERY_REQUIRED".equals(facts.get("Repository aggregate state"))
                        && "INTENT and RECOVERY_REQUIRED at revision 1"
                                .equals(facts.get("creation WAL status and result"))
                        && "SQL NULL".equals(facts.get("blocked reason")),
                "The declared retained creation facts changed");
        require(beginResult != null
                        && beginResult.repositoryId().value().equals(REPOSITORY_ID)
                        && beginResult.parentGroupId().value().equals(PARENT_GROUP_ID)
                        && beginResult.repositoryName().value().equals(REPOSITORY_NAME)
                        && "VANILLA".equals(beginResult.repositoryKind().name())
                        && "RECOVERY_REQUIRED".equals(beginResult.repositoryState().name())
                        && CANONICAL_ROUTE.equals(beginResult.canonicalRoute()),
                "The production begin path did not retain the exact pending result");
        requireExactRecoverySnapshot(readCreationSnapshot());
    }

    void requireExactMatchingCurrentState(DataTable table) throws Exception {
        List<String> records = table.asMaps(String.class, String.class).stream()
                .map(row -> row.get("durable record"))
                .toList();
        require(records.equals(List.of(
                        "Repository aggregate",
                        "stable sibling reservation",
                        "creator direct Repository grants",
                        "contract-version-1 creation WAL")),
                "The declared matching current-state records changed");
        require(recoverySnapshot.equals(readCreationSnapshot()),
                "The exact matching current state changed before readiness");
    }

    void requireCurrentAuthorization(
            String principalId, String capability, String parentGroupId) {
        require(PRINCIPAL_ID.equals(canonicalUuid(principalId, "retained principal"))
                        && REQUIRED_CAPABILITY.equals(capability)
                        && PARENT_GROUP_ID.equals(canonicalUuid(parentGroupId, "stable parent")),
                "The retained authorization input changed");
        Set<String> capabilities = context
                .getBean(CurrentStableGroupRepositoryCreationAuthorizationAcl.class)
                .resolveCurrentPrincipalCapabilities(
                        PRINCIPAL_ID.toString(), GroupId.of(PARENT_GROUP_ID))
                .block(TIMEOUT);
        require(capabilities != null && capabilities.contains(REQUIRED_CAPABILITY),
                "Current Identity and Access state did not authorize reconciliation");
    }

    void requireCompatibleHostedRepository(String repositoryId, String directoryName)
            throws Exception {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId"))
                        && hostedDirectoryName.equals(directoryName),
                "The stable hosted-storage address changed");
        requireOnlyOneHostedDirectory();
        requireHostedRepositoryShape();
        require(hostedBaseline.equals(readHostedPhysicalSnapshot()),
                "The compatible hosted repository changed before readiness");
    }

    void requireProductionSchedulingConfiguration() {
        Duration configuredDelay = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".fixed-delay", Duration.class);
        Integer threadCap = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".timing.thread-cap", Integer.class);
        Integer queueCap = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".timing.queue-cap", Integer.class);
        require(FIXED_DELAY.equals(configuredDelay)
                        && Integer.valueOf(1).equals(threadCap)
                        && Integer.valueOf(1).equals(queueCap),
                "The normal production schedule configuration path changed");
    }

    void requireProductionMaximumCycleDuration() {
        Duration configuredMaximum = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".maximum-cycle-duration", Duration.class);
        require(MAXIMUM_CYCLE_DURATION.equals(configuredMaximum)
                        && positiveFinite(configuredMaximum),
                "The normal production configuration has no positive finite cycle maximum");
    }

    void requireOneShotCompletionDecorator() {
        require(probe.faultArmed.get()
                        && probe.observedCompletionUseCase != null
                        && context.getBean(OnlineVanillaRepositoryCompletionUseCase.class)
                                == probe.observedCompletionUseCase
                        && probe.realAuthorization != null
                        && probe.realCompletion != null
                        && probe.realHostedReadiness != null,
                "The one-shot decorator is not observing the real production collaborators");
    }

    void requireCycleSourceObserver(int heldCycle) {
        Class<?> portType = requiredClass(DISCOVERY_PORT_CLASS);
        require(heldCycle == 4
                        && probe.observedDiscoveryPort != null
                        && context.getBean(portType) == probe.observedDiscoveryPort
                        && probe.realDiscoveryAdapter != null
                        && requiredClass(DISCOVERY_ADAPTER_CLASS)
                                .isInstance(probe.realDiscoveryAdapter)
                        && probe.holdTarget.compareAndSet(0, heldCycle),
                "The acceptance source observer is not armed only for real cycle 4 discovery");
    }

    void publishProductionReadyEvent() throws Exception {
        releaseReadyPublication.countDown();
        require(probe.readyObserved.await(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                "The production ApplicationReadyEvent was not observed");
        require(applicationRunReturned.await(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                "SpringApplication did not return after its ready event");
        throwIfStartupFailed();
        require(returnedContext == context
                        && probe.readyEvents.get() == 1
                        && probe.readyContext == context,
                "The context did not publish exactly one matching production ready event");
    }

    void requireOneOuterRecurringSubscription() throws Exception {
        require(probe.awaitCycleTerminal(1, TIMEOUT),
                "Cycle 1 did not terminate within its acceptance bound");
        require(probe.logs.awaitCount(1, TIMEOUT),
                "Cycle 1 produced no bounded operational outcome log");
        lifecycle = findLifecycleBean();
        require(lifecycle != null, "Bootstrap has no reconciliation lifecycle bean");
        AtomicReference<?> subscriptionReference = atomicReferenceField(
                lifecycle, "activeSubscription");
        Object subscription = subscriptionReference.get();
        require(subscription instanceof Disposable,
                "Bootstrap did not retain its one outer subscription handle");
        outerSubscription = (Disposable) subscription;
        require(probe.readyEvents.get() == 1
                        && probe.discoverySubscriptions.get() == 1,
                "Readiness started a different number of reconciliation subscriptions");
    }

    void requireBootstrapSubscriptionBoundary() throws Exception {
        VanillaRepositoryStartupReconciler reconciler =
                context.getBean(VanillaRepositoryStartupReconciler.class);
        int callsBefore = probe.discoveryCalls.get();
        Mono<?> coldPublisher = reconciler.reconcileOnce();
        require(coldPublisher != null && probe.discoveryCalls.get() == callsBefore,
                "Application reconciliation subscribed or blocked while creating its Mono");
        require(Stream.of(reconciler.getClass().getDeclaredFields())
                        .map(Field::getType)
                        .noneMatch(type -> Scheduler.class.isAssignableFrom(type)
                                || Disposable.class.isAssignableFrom(type)),
                "The application reconciler acquired subscription or scheduling ownership");
    }

    void requireImmediateColdFirstCycle() {
        CycleReceipt cycle = probe.receipt(1);
        long readyToStart = cycle.startNanos() - probe.readyNanos;
        require(readyToStart >= 0L
                        && readyToStart < FIXED_DELAY.toNanos()
                        && cycle.candidates() == 1
                        && probe.discoverySubscriptions.get() == 1,
                "Cycle 1 was not an immediate cold 0..1 readiness cycle");
    }

    void requireIndexedSingleKeyDiscovery(String idempotencyKey) throws Exception {
        require(IDEMPOTENCY_KEY.equals(canonicalUuid(idempotencyKey, "idempotency key")),
                "The canonical reconciliation key changed");
        Class<?> adapterType = requiredClass(DISCOVERY_ADAPTER_CLASS);
        Object adapter = context.getBean(adapterType);
        Field sqlField = adapterType.getDeclaredField("PENDING_CANDIDATE_SQL");
        sqlField.setAccessible(true);
        String sql = (String) sqlField.get(null);
        String normalized = normalizeSql(sql);
        require(normalized.contains(
                        "FROM VANILLA_REPOSITORY_CREATION_WAL INDEXED BY VANILLA_REPOSITORY_CREATION_RECONCILIATION")
                        && normalized.contains("ORDER BY REPOSITORY_ID ASC, IDEMPOTENCY_KEY ASC")
                        && normalized.endsWith("LIMIT 1")
                        && explainQueryUsesReconciliationIndex(sql),
                "Production discovery is not indexed, deterministic, and LIMIT 1");
        CycleReceipt cycle = probe.receipt(1);
        require(cycle.candidateKeys().equals(List.of(IDEMPOTENCY_KEY))
                        && cycle.candidates() == 1,
                "Cycle 1 did not emit only the canonical key");
    }

    void requireUnchangedFirstCompletionPath(String repositoryId) {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId")),
                "The completion Git identity changed");
        MutableCycle cycle = probe.cycle(1);
        Intent intent = cycle.loadedIntent;
        require(intent != null
                        && intent.idempotencyKey().equals(IDEMPOTENCY_KEY)
                        && intent.principalId().equals(PRINCIPAL_ID)
                        && intent.parentGroupId().value().equals(PARENT_GROUP_ID)
                        && intent.repositoryId().value().equals(REPOSITORY_ID)
                        && intent.repositoryName().value().equals(REPOSITORY_NAME)
                        && cycle.authorizationCalls.size() == 2
                        && cycle.authorizationCalls.stream()
                                .allMatch(call -> call.matches(PRINCIPAL_ID, PARENT_GROUP_ID))
                        && cycle.gitInputs.equals(List.of(new RepositoryId(REPOSITORY_ID)))
                        && cycle.before(Event.INTENT_LOADED, 1, Event.AUTHORIZATION_REQUESTED, 1)
                        && cycle.before(Event.AUTHORIZATION_RESOLVED, 1, Event.GIT_REQUESTED, 1)
                        && cycle.before(Event.GIT_VERIFIED, 1, Event.AUTHORIZATION_REQUESTED, 2),
                "Cycle 1 bypassed or changed the existing completion path");
    }

    void requireControlledFirstFailure() {
        MutableCycle cycle = probe.cycle(1);
        require(probe.faultSignals.get() == 1
                        && !probe.faultArmed.get()
                        && cycle.realCompletionDelegations.get() == 0
                        && cycle.before(Event.AUTHORIZATION_RESOLVED, 2, Event.CONTROLLED_FAILURE, 1)
                        && cycle.events.stream().noneMatch(Event.REAL_COMPLETION_REQUESTED::equals),
                "The controlled fault did not occur after both authorizations and Git verification");
    }

    void requireFirstCycleFailedSafely() {
        CycleReceipt cycle = probe.receipt(1);
        require(cycle.outcome() == TerminalOutcome.CONTROLLED_FAILURE
                        && cycle.readyResults() == 0
                        && probe.totalReadyResults.get() == 0
                        && !readyStateIsCommitted(),
                "Cycle 1 emitted or committed a false READY outcome");
    }

    void requireRecoveryStateUnchanged() throws Exception {
        require(recoverySnapshot.equals(readCreationSnapshot()),
                "Cycle 1 changed the exact revision-1 recovery state");
        require(excludedBaseline.equals(readExcludedSnapshot())
                        && hostedBaseline.equals(readHostedPhysicalSnapshot()),
                "Cycle 1 changed an excluded or hosted authority");
    }

    void awaitSecondCycleAfterFixedDelay() throws Exception {
        secondCycleStarted = probe.awaitCycleStart(2, ABSENT_RETRY_OBSERVATION);
    }

    void requireDelayedNonOverlappingSecondCycle() {
        require(secondCycleStarted,
                "The one-shot lifecycle stopped after cycle 1 and never started delayed cycle 2");
        CycleReceipt second = probe.receipt(2);
        CycleLog firstTerminal = probe.logs.get(1);
        require(second.startNanos() - firstTerminal.nanoTime() >= FIXED_DELAY.toNanos()
                        && probe.maxInFlight.get() == 1
                        && probe.discoverySubscriptions.get() == 2,
                "Cycle 2 started before the completion-relative delay or overlapped cycle 1");
    }

    void requireSecondCycleRediscovery() throws Exception {
        require(probe.awaitCycleTerminal(2, TIMEOUT),
                "Cycle 2 did not terminate within its acceptance bound");
        require(probe.logs.awaitCount(2, TIMEOUT),
                "Cycle 2 produced no bounded terminal outcome log");
        CycleReceipt cycle = probe.receipt(2);
        require(cycle.candidates() == 1
                        && cycle.candidateKeys().equals(List.of(IDEMPOTENCY_KEY))
                        && cycle.completionDelegations() == 1
                        && probe.discoverySubscriptions.get() == 2,
                "Cycle 2 did not independently rediscover and delegate the same one key");
    }

    void requireSecondCompletionPathAndUnchangedGit() throws Exception {
        CycleReceipt cycle = probe.receipt(2);
        require(cycle.authorizations() == 2
                        && cycle.gitVerifications() == 1
                        && probe.cycle(2).gitInputs.equals(List.of(new RepositoryId(REPOSITORY_ID)))
                        && hostedBaseline.equals(readHostedPhysicalSnapshot()),
                "Cycle 2 changed the authorization, UUID-only JGit, or hosted-byte contract");
    }

    void requireAtomicReadyCompletion() throws Exception {
        readySnapshot = readCreationSnapshot();
        require(recoverySnapshot.aggregate().sameImmutableFacts(readySnapshot.aggregate())
                        && "READY".equals(readySnapshot.aggregate().repositoryState())
                        && recoverySnapshot.reservation().equals(readySnapshot.reservation())
                        && recoverySnapshot.grants().equals(readySnapshot.grants())
                        && recoverySnapshot.wal().sameFrozenFacts(readySnapshot.wal())
                        && "COMPLETED".equals(readySnapshot.wal().status())
                        && "READY".equals(readySnapshot.wal().resultRepositoryState())
                        && readySnapshot.wal().revision() == 2L,
                "Cycle 2 did not atomically advance only the aggregate and WAL to READY");
    }

    void requireOnePostCommitReadyResult() {
        MutableCycle cycle = probe.cycle(2);
        OnlineVanillaRepositoryCompletionPort.Result result = cycle.completionResult;
        require(cycle.readyVisibleBeforeCompletion == Boolean.FALSE
                        && cycle.readyVisibleAtResult == Boolean.TRUE
                        && result != null
                        && result.repository().id().value().equals(REPOSITORY_ID)
                        && result.repository().parentId().value().equals(PARENT_GROUP_ID)
                        && result.repository().name().value().equals(REPOSITORY_NAME)
                        && "VANILLA".equals(result.repository().kind().name())
                        && "READY".equals(result.repository().state().name())
                        && CANONICAL_ROUTE.equals(result.canonicalRoute())
                        && probe.receipt(2).readyResults() == 1
                        && probe.totalReadyResults.get() == 1,
                "Cycle 2 did not emit exactly one exact post-commit READY result");
    }

    void awaitNextCycleAfterFixedDelay(int previousCycle) throws Exception {
        require(previousCycle == 2 || previousCycle == 3,
                "Only the declared cycle-2 and cycle-3 recurrence boundaries are accepted");
        boolean started = probe.awaitCycleStart(previousCycle + 1, TIMEOUT);
        if (previousCycle == 2) {
            thirdCycleStarted = started;
        } else {
            fourthCycleStarted = started;
        }
    }

    void requireDelayedNonOverlappingThirdCycle() {
        require(thirdCycleStarted, "The recurring lifecycle never started cycle 3");
        CycleReceipt third = probe.receipt(3);
        CycleLog secondTerminal = probe.logs.get(2);
        require(third.startNanos() - secondTerminal.nanoTime() >= FIXED_DELAY.toNanos()
                        && probe.maxInFlight.get() == 1
                        && probe.discoverySubscriptions.get() == 3
                        && probe.realDiscoverySubscriptions.get() == 3,
                "Cycle 3 started before the second fixed delay or overlapped cycle 2");
    }

    void requireEmptyThirdCycle() throws Exception {
        require(probe.awaitCycleTerminal(3, TIMEOUT)
                        && probe.logs.awaitCount(3, TIMEOUT),
                "Cycle 3 did not finish empty within its bound");
        CycleReceipt cycle = probe.receipt(3);
        require(cycle.candidates() == 0
                        && cycle.completionDelegations() == 0
                        && cycle.readyResults() == 0
                        && cycle.deadlineOutcomes() == 0
                        && cycle.outcome() == TerminalOutcome.EMPTY
                        && readySnapshot.equals(readCreationSnapshot())
                        && hostedBaseline.equals(readHostedPhysicalSnapshot())
                        && excludedBaseline.equals(readExcludedSnapshot()),
                "Cycle 3 was not an empty, mutation-free 0..1 cycle");
    }

    void requireDelayedHeldCycleStart(int cycleNumber) {
        require(cycleNumber == 4
                        && fourthCycleStarted
                        && probe.cycleSequence.get() == 4
                        && probe.activeCycles.get() == 1
                        && probe.maxInFlight.get() == 1,
                "Cycle 4 was not the sole delayed in-flight cold cycle");
        CycleReceipt fourth = probe.receipt(cycleNumber);
        CycleLog thirdTerminal = probe.logs.get(3);
        require(fourth.startNanos() - thirdTerminal.nanoTime() >= FIXED_DELAY.toNanos()
                        && probe.discoverySubscriptions.get() == 4
                        && probe.realDiscoverySubscriptions.get() == 4,
                "Cycle 4 started before cycle 3 terminal plus the full fixed delay");
    }

    void requireHeldEmptyDiscovery(int limit, int cycleNumber) throws Exception {
        require(limit == 1 && cycleNumber == 4,
                "The held acceptance cycle must retain deterministic LIMIT 1 cardinality");
        MutableCycle cycle = probe.cycle(cycleNumber);
        require(cycle.realDiscoveryTerminal.await(TIMEOUT.toNanos(), TimeUnit.NANOSECONDS)
                        && cycle.holdApplied.get()
                        && !cycle.releaseRequested.get()
                        && cycle.sourceQuiescence.getCount() == 1L
                        && cycle.terminal.getCount() == 1L
                        && cycle.candidates.get() == 0
                        && cycle.completionDelegations.get() == 0
                        && cycle.readyResults.get() == 0
                        && probe.activeCycles.get() == 1,
                "The observer did not hold cycle 4's delegated real empty terminal in flight");
    }

    void awaitCycleDeadline(int cycleNumber) throws Exception {
        require(cycleNumber == 4 && probe.cycle(cycleNumber).holdApplied.get(),
                "The deadline observation is limited to the held cycle 4 source");
        deadlineObserved = probe.logs.awaitMessage(
                DEADLINE_LOG, MAXIMUM_CYCLE_DURATION.plusSeconds(2));
    }

    void requireDeadlineOutcome(String code, String outcomeClass, int cycleNumber) {
        require("DEADLINE_EXCEEDED".equals(code)
                        && "timed-out-draining".equals(outcomeClass)
                        && cycleNumber == 4,
                "The declared sanitized deadline classification changed");
        List<CycleLog> deadlineLogs = probe.logs.entries().stream()
                .filter(log -> DEADLINE_LOG.equals(log.message()))
                .toList();
        MutableCycle cycle = probe.cycle(cycleNumber);
        require(deadlineObserved && deadlineLogs.size() == 1,
                "The current lifecycle emitted no required DEADLINE_EXCEEDED "
                        + "timed-out-draining outcome for held cycle 4");
        CycleLog deadlineLog = deadlineLogs.getFirst();
        cycle.deadlineOutcomes.set(1);
        cycle.deadlineNanos = deadlineLog.nanoTime();
        cycle.outcome = TerminalOutcome.TIMED_OUT_DRAINING;
        cycle.deadlineCancellationNotifications.set(1);
        require(Level.WARN.equals(deadlineLog.level())
                        && !deadlineLog.hasThrowable()
                        && deadlineLog.nanoTime() - cycle.startNanos
                                >= MAXIMUM_CYCLE_DURATION.toNanos()
                        && cycle.candidates.get() == 0
                        && cycle.completionDelegations.get() == 0
                        && cycle.readyResults.get() == 0
                        && probe.totalReadyResults.get() == 1
                        && probe.activeCycles.get() == 1
                        && cycle.terminal.getCount() == 1L,
                "Cycle 4 deadline reporting was early, repeated, unsafe, or falsely successful");
    }

    void requireCancellationIsNotQuiescence(int cycleNumber) {
        MutableCycle cycle = probe.cycle(cycleNumber);
        require(cycleNumber == 4
                        && cycle.deadlineCancellationNotifications.get() == 1
                        && cycle.sourceCancellationNotifications.get() == 0
                        && cycle.sourceQuiescence.getCount() == 1L
                        && cycle.terminal.getCount() == 1L
                        && !cycle.releaseRequested.get()
                        && probe.activeCycles.get() == 1
                        && probe.cycleSequence.get() == 4,
                "Deadline cancellation notification released the source-quiescence fence");
    }

    void observeHeldCycleBeyondDelay(int cycleNumber) throws Exception {
        MutableCycle cycle = probe.cycle(cycleNumber);
        long started = System.nanoTime();
        boolean quiesced = cycle.sourceQuiescence.await(
                FIXED_DELAY.plusMillis(300).toNanos(), TimeUnit.NANOSECONDS);
        long elapsed = System.nanoTime() - started;
        heldBeyondDelayObserved = !quiesced && elapsed >= FIXED_DELAY.toNanos();
    }

    void requireNoSuccessorWhileHeld(int successorCycle, int heldCycle) {
        MutableCycle cycle = probe.cycle(heldCycle);
        long deadlineCount = probe.logs.entries().stream()
                .filter(log -> DEADLINE_LOG.equals(log.message()))
                .count();
        require(successorCycle == 5
                        && heldCycle == 4
                        && heldBeyondDelayObserved
                        && probe.cycleSequence.get() == 4
                        && !probe.cycles.containsKey(successorCycle)
                        && probe.activeCycles.get() == 1
                        && probe.maxInFlight.get() == 1
                        && cycle.sourceQuiescence.getCount() == 1L
                        && deadlineCount == 1L,
                "Held cycle 4 released overlap, cycle 5, or a repeated deadline outcome");
    }

    void releaseHeldCycle(int cycleNumber) {
        MutableCycle cycle = probe.cycle(cycleNumber);
        require(cycleNumber == 4
                        && cycle.releaseRequested.compareAndSet(false, true),
                "Only the acceptance step may release held cycle 4 once");
        cycle.releaseNanos = System.nanoTime();
        require(cycle.release.tryEmitEmpty() == Sinks.EmitResult.OK,
                "The acceptance observer could not release held cycle 4");
    }

    void requireActualSourceQuiescence(int cycleNumber) throws Exception {
        MutableCycle cycle = probe.cycle(cycleNumber);
        require(cycle.sourceQuiescence.await(TIMEOUT.toNanos(), TimeUnit.NANOSECONDS)
                        && cycle.terminal.await(TIMEOUT.toNanos(), TimeUnit.NANOSECONDS),
                "Released cycle 4 never reached actual decorated-source quiescence");
        require(cycle.sourceQuiescenceNanos >= cycle.releaseNanos
                        && cycle.deadlineNanos < cycle.sourceQuiescenceNanos
                        && cycle.candidates.get() == 0
                        && cycle.completionDelegations.get() == 0
                        && cycle.readyResults.get() == 0
                        && cycle.deadlineOutcomes.get() == 1
                        && cycle.outcome == TerminalOutcome.TIMED_OUT_DRAINING
                        && probe.activeCycles.get() == 0
                        && readySnapshot.equals(readCreationSnapshot())
                        && hostedBaseline.equals(readHostedPhysicalSnapshot())
                        && excludedBaseline.equals(readExcludedSnapshot()),
                "Cycle 4 quiescence produced a result, mutation, or unsafe recurrence boundary");
    }

    void awaitCycleAfterActualQuiescence(int cycleNumber) throws Exception {
        require(cycleNumber == 4 && probe.cycle(cycleNumber).sourceQuiescence.getCount() == 0L,
                "The post-deadline delay may start only after cycle 4 source quiescence");
        fifthCycleStarted = probe.awaitCycleStart(5, TIMEOUT);
    }

    void requirePostQuiescenceCycleStart(int cycleNumber) {
        require(cycleNumber == 5 && fifthCycleStarted,
                "The recurring lifecycle did not start cycle 5 after safe draining");
        CycleReceipt fifth = probe.receipt(cycleNumber);
        MutableCycle fourth = probe.cycle(4);
        require(fifth.startNanos() - fourth.sourceQuiescenceNanos >= FIXED_DELAY.toNanos()
                        && probe.cycle(cycleNumber).inFlightAtStart == 1
                        && probe.maxInFlight.get() == 1
                        && probe.discoverySubscriptions.get() == 5
                        && probe.realDiscoverySubscriptions.get() == 5,
                "Cycle 5 did not wait the full ordinary delay after source quiescence");
    }

    void requireLaterEmptyCycle(int limit, int cycleNumber) throws Exception {
        require(limit == 1 && cycleNumber == 5
                        && probe.awaitCycleTerminal(cycleNumber, TIMEOUT)
                        && probe.logs.awaitCount(5, TIMEOUT),
                "Cycle 5 did not complete empty within its bounded observation");
        CycleReceipt cycle = probe.receipt(cycleNumber);
        require(cycle.candidates() == 0
                        && cycle.completionDelegations() == 0
                        && cycle.readyResults() == 0
                        && cycle.deadlineOutcomes() == 0
                        && cycle.outcome() == TerminalOutcome.EMPTY
                        && readySnapshot.equals(readCreationSnapshot())
                        && hostedBaseline.equals(readHostedPhysicalSnapshot())
                        && excludedBaseline.equals(readExcludedSnapshot()),
                "Cycle 5 was not an empty, mutation-free, non-deadline 0..1 cycle");
    }

    void requireExactPerCycleEvidence(DataTable table) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 5, "The bounded five-cycle evidence declaration changed");
        List<TerminalOutcome> outcomes = List.of(
                TerminalOutcome.CONTROLLED_FAILURE,
                TerminalOutcome.SUCCESS,
                TerminalOutcome.EMPTY,
                TerminalOutcome.TIMED_OUT_DRAINING,
                TerminalOutcome.EMPTY);
        List<String> boundaries = List.of(
                "controlled failure; quiescent at terminal signal",
                "successful completion; quiescent at terminal signal",
                "empty completion; quiescent at terminal signal",
                "timed-out-draining; quiescent only after release",
                "empty completion; quiescent at terminal signal");
        List<String> starts = List.of(
                "immediate after the production ready event",
                "after a complete fixed delay from cycle 1 terminal signal",
                "after a complete fixed delay from cycle 2 terminal signal",
                "after a complete fixed delay from cycle 3 terminal signal",
                "after a complete fixed delay from cycle 4 actual source quiescence");
        for (int index = 0; index < rows.size(); index++) {
            int number = index + 1;
            CycleReceipt cycle = probe.receipt(number);
            Map<String, String> row = rows.get(index);
            require(Integer.toString(number).equals(row.get("cycle"))
                            && starts.get(index).equals(row.get(
                                    "start relative to the ready event or preceding safe recurrence boundary"))
                            && Integer.toString(cycle.candidates()).equals(row.get("candidates"))
                            && Integer.toString(cycle.completionDelegations())
                                    .equals(row.get("completion delegations"))
                            && Integer.toString(cycle.authorizations())
                                    .equals(row.get("current authorizations"))
                            && Integer.toString(cycle.gitVerifications())
                                    .equals(row.get("real JGit verifications"))
                            && Integer.toString(cycle.readyResults())
                                    .equals(row.get("READY results"))
                            && Integer.toString(cycle.deadlineOutcomes())
                                    .equals(row.get("deadline outcomes"))
                            && cycle.outcome() == outcomes.get(index)
                            && boundaries.get(index)
                                    .equals(row.get("observed outcome and source boundary")),
                    "The sanitized receipt for cycle " + number + " changed");
        }
        require(!probe.logs.overflow.get(), "Operational evidence exceeded its fixed bound");
    }

    void requireExactFinalTotals(int finalCycle, DataTable table) throws Exception {
        List<String> subjects = table.asMaps(String.class, String.class).stream()
                .map(row -> row.get("retained authority or effect"))
                .toList();
        require(finalCycle == 5
                        && subjects.equals(List.of(
                                "Repository aggregate",
                                "stable sibling reservation",
                                "creator direct Repository grants",
                                "contract-version-1 creation WAL",
                                "UUID-addressed hosted repository",
                                "committed and emitted READY recovery result",
                                "recurring cycles started",
                                "sanitized deadline operational outcome",
                                "overlapping cycles")),
                "The exact retained-authority and five-cycle total declaration changed");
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
                        "The final durable totals changed");
            }
        }
        requireOnlyOneHostedDirectory();
        require(probe.totalReadyResults.get() == 1
                        && probe.cycleSequence.get() == 5
                        && probe.receipts().stream()
                                .mapToInt(CycleReceipt::deadlineOutcomes)
                                .sum() == 1
                        && probe.receipt(4).deadlineOutcomes() == 1
                        && probe.maxInFlight.get() == 1,
                "The committed result, recurring-cycle, deadline, or overlap total changed");
    }

    void requireNoRepeatedOrExcludedEffects() throws Exception {
        require(beginResult != null
                        && readySnapshot != null
                        && recoverySnapshot.aggregate().sameImmutableFacts(readySnapshot.aggregate())
                        && recoverySnapshot.reservation().equals(readySnapshot.reservation())
                        && recoverySnapshot.grants().equals(readySnapshot.grants())
                        && recoverySnapshot.wal().sameFrozenFacts(readySnapshot.wal())
                        && probe.cycle(1).realCompletionDelegations.get() == 0
                        && probe.cycle(2).realCompletionDelegations.get() == 1
                        && probe.cycle(3).realCompletionDelegations.get() == 0
                        && probe.cycle(4).realCompletionDelegations.get() == 0
                        && probe.cycle(5).realCompletionDelegations.get() == 0
                        && hostedBaseline.equals(readHostedPhysicalSnapshot())
                        && excludedBaseline.equals(readExcludedSnapshot()),
                "Scheduled reconciliation repeated or introduced an excluded effect");
        require(noDurableSchedulingTable(),
                "A scheduler, queue, outbox, or cycle counter became product persistence");
    }

    void requireSerialSingleCandidateCycles() throws Exception {
        require(probe.cycleSequence.get() == 5
                        && probe.discoverySubscriptions.get() == 5
                        && probe.realDiscoverySubscriptions.get() == 5
                        && probe.maxInFlight.get() == 1
                        && probe.activeCycles.get() == 0
                        && probe.receipts().stream()
                                .allMatch(cycle -> cycle.candidates() <= 1
                                        && cycle.readyResults() <= 1
                                        && cycle.deadlineOutcomes() <= 1),
                "Reconciliation batched, overlapped, resubscribed, or exceeded 0..1 cardinality");
        byte[] reconcilerBytes = classBytes(VanillaRepositoryStartupReconciler.class);
        String reconcilerSymbols = new String(reconcilerBytes, StandardCharsets.ISO_8859_1);
        require(Stream.of("block", "blockLast", "subscribe", "collectList")
                        .noneMatch(reconcilerSymbols::contains)
                        && integerField(lifecycle, "maximumCandidatesPerCycle") == 1,
                "Default reconciliation acquired blocking/subscription behavior or selected batch mode");
        String lifecycleSymbols = new String(
                classBytes(lifecycle.getClass()), StandardCharsets.ISO_8859_1);
        require(Stream.of(
                        "schedulePeriodically",
                        "retryWhen",
                        "retryBackoff",
                        "collectList",
                        "interval")
                        .noneMatch(lifecycleSymbols::contains),
                "The lifecycle uses fixed-rate, retry, collection, or interval behavior");
    }

    void requireDeadlineRecurrenceBoundary() {
        MutableCycle fourth = probe.cycle(4);
        CycleReceipt fifth = probe.receipt(5);
        require(fourth.deadlineOutcomes.get() == 1
                        && fourth.sourceQuiescenceNanos > fourth.deadlineNanos
                        && fifth.startNanos() - fourth.sourceQuiescenceNanos
                                >= FIXED_DELAY.toNanos()
                        && probe.maxInFlight.get() == 1
                        && probe.cycleSequence.get() == 5,
                "Deadline expiration became retry or bypassed quiescence plus ordinary delay");
    }

    void requireTimingResourceIsolation() throws Exception {
        Field delayField = lifecycle.getClass().getDeclaredField("fixedDelay");
        delayField.setAccessible(true);
        Object configuredDelay = delayField.get(lifecycle);
        Field maximumField = lifecycle.getClass().getDeclaredField("maximumCycleDuration");
        maximumField.setAccessible(true);
        Object consumedMaximum = maximumField.get(lifecycle);
        lifecycleScheduler = schedulerField(lifecycle, "lifecycleScheduler");
        require(FIXED_DELAY.equals(configuredDelay)
                        && MAXIMUM_CYCLE_DURATION.equals(consumedMaximum)
                        && lifecycleScheduler != null
                        && !lifecycleScheduler.isDisposed(),
                "The lifecycle did not consume both configured bounded timing values");
        require(probe.receipts().stream()
                        .flatMap(receipt -> Stream.of(
                                receipt.candidateThread(), receipt.gitThread()))
                        .filter(Objects::nonNull)
                        .noneMatch(thread -> thread.contains("reconciliation-timer")),
                "A timing worker executed observed SQLite or JGit blocking work");
        require(noDurableSchedulingTable(),
                "Timing or acceptance evidence became a durable recovery authority");
        require(Stream.of(lifecycle.getClass().getDeclaredFields())
                        .noneMatch(field -> AtomicInteger.class.isAssignableFrom(field.getType())
                                || field.getType().equals(long.class)
                                || java.util.Collection.class.isAssignableFrom(field.getType())
                                || Map.class.isAssignableFrom(field.getType())),
                "The production lifecycle retained cycle counters, timestamps, or receipts");
    }

    void requireSafeOperationalLogs(int deadlineCycle) {
        List<CycleLog> logs = probe.logs.entries();
        require(deadlineCycle == 4
                        && logs.size() == 5
                        && FAILED_LOG.equals(logs.get(0).message())
                        && Level.WARN.equals(logs.get(0).level())
                        && READY_LOG.equals(logs.get(1).message())
                        && Level.INFO.equals(logs.get(1).level())
                        && EMPTY_LOG.equals(logs.get(2).message())
                        && Level.INFO.equals(logs.get(2).level())
                        && DEADLINE_LOG.equals(logs.get(3).message())
                        && Level.WARN.equals(logs.get(3).level())
                        && EMPTY_LOG.equals(logs.get(4).message())
                        && Level.INFO.equals(logs.get(4).level())
                        && logs.stream().filter(log -> DEADLINE_LOG.equals(log.message())).count()
                                == 1L
                        && logs.stream().noneMatch(CycleLog::hasThrowable),
                "Operational cycle logs changed, repeated deadline, or retained an exception");
        String rendered = logs.stream()
                .map(CycleLog::message)
                .collect(java.util.stream.Collectors.joining("\n"));
        List<String> forbidden = List.of(
                IDEMPOTENCY_KEY.toString(),
                PRINCIPAL_ID.toString(),
                PARENT_GROUP_ID.toString(),
                REPOSITORY_ID.toString(),
                REPOSITORY_NAME,
                CANONICAL_ROUTE,
                dataDirectory.toString(),
                jdbcUrl,
                hostedDirectoryName,
                "SELECT ",
                "credential",
                "bearer",
                "scheduler");
        require(forbidden.stream().noneMatch(rendered::contains),
                "Operational logs exposed private reconciliation detail");
    }

    void closeContextWhileWaiting(int completedCycle) throws Exception {
        require(completedCycle == 5
                        && probe.logs.entries().size() == 5
                        && probe.activeCycles.get() == 0
                        && probe.cycleSequence.get() == 5,
                "The context was not waiting after the empty fifth cycle");
        lifecycleScheduler = schedulerField(lifecycle, "lifecycleScheduler");
        outerSubscription = (Disposable) atomicReferenceField(
                        lifecycle, "activeSubscription")
                .get();
        contextSchedulers = captureContextSchedulers();
        cyclesAtClose = probe.cycleSequence.get();
        logsAtClose = probe.logs.entries().size();
        context.close();
        contextClosed = true;
        require(!context.isActive(), "The production context remained active after close");
        if (startupThread != null) {
            startupThread.join(TIMEOUT.toMillis());
        }
    }

    void requirePendingCycleAndResourcesDisposed(int pendingCycle) {
        require(pendingCycle == 6
                        && contextClosed
                        && lifecycleScheduler != null
                        && lifecycleScheduler.isDisposed()
                        && outerSubscription != null
                        && outerSubscription.isDisposed()
                        && atomicReferenceField(lifecycle, "activeSubscription").get() == null
                        && contextSchedulers.stream().allMatch(Scheduler::isDisposed),
                "Context close did not dispose the pending cycle and context-owned schedulers");
    }

    void requireNoCycleAfterClose(int firstForbiddenCycle) throws Exception {
        require(firstForbiddenCycle == 6,
                "The first forbidden post-close cycle must be cycle 6");
        boolean sixthStarted = probe.awaitCycleStart(
                firstForbiddenCycle, FIXED_DELAY.plusMillis(250));
        require(!sixthStarted
                        && probe.cycleSequence.get() == cyclesAtClose
                        && probe.logs.entries().size() == logsAtClose
                        && probe.totalReadyResults.get() == 1,
                "Cycle 6, a later cycle, or a successful outcome appeared after context close");
    }

    void requireNoLeakedRuntimeResource() throws Exception {
        require(startupThread == null || !startupThread.isAlive(),
                "The bounded context-startup thread leaked");
        require(awaitNoReconciliationThreads(Duration.ofSeconds(3)),
                "A reconciliation, SQLite, or JGit scheduler thread leaked");
        try (OwnerOnlyInstallationLock ignored =
                OwnerOnlyInstallationLock.acquire(dataDirectory)) {
            require(true, "The owner-only installation lock was not released");
        }
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT 1")) {
            require(result.next() && result.getInt(1) == 1,
                    "SQLite was unavailable after context shutdown");
        }
        requireHostedRepositoryShape();
        Set<Long> descendants = ProcessHandle.current()
                .descendants()
                .map(ProcessHandle::pid)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        require(descendants.equals(initialDescendantPids),
                "Context shutdown left a descendant process");
    }

    void requireStatusPreconditionRemainsHonest() throws Exception {
        byte[] feature;
        try (InputStream input = getClass().getResourceAsStream(
                "/features/repository-creation-and-browsing.feature")) {
            require(input != null, "The canonical Repository feature resource is absent");
            feature = input.readAllBytes();
        }
        String text = new String(feature, StandardCharsets.UTF_8);
        int requirementStart = text.indexOf(REQUIREMENT_TAG);
        int tagLineStart = text.indexOf(REQUIRED_TAG_LINE);
        require(tagLineStart >= 0
                        && requirementStart == tagLineStart + 2
                        && text.indexOf(
                                        REQUIREMENT_TAG,
                                        requirementStart + REQUIREMENT_TAG.length())
                                < 0,
                "The canonical REQ-REPO-010 tag or status changed");
        int scenarioStart = tagLineStart + REQUIRED_TAG_LINE.length();
        require(text.startsWith(REQUIRED_SCENARIO_TITLE_LINE, scenarioStart),
                "The canonical REQ-REPO-010 scenario title changed");
        byte[] scenarioBody = exactScenarioBody(text, scenarioStart);

        Path promotionRoot = projectRoot().resolve(PROMOTION_EVIDENCE_DIRECTORY);
        JsonNode promotionManifest = readPinnedJson(
                promotionRoot.resolve("manifest.json"),
                PROMOTION_MANIFEST_SHA256,
                "REQ-REPO-010 promotion evidence manifest");
        JsonNode promotedRequirement = promotionManifest.path("requirementSource");
        JsonNode historicalEvidence = promotionManifest.path("historicalEvidenceBoundary");
        require("REQ-REPO-010".equals(promotedRequirement.path("requirementId").asText())
                        && "implemented-and-validated".equals(
                                promotedRequirement.path("declaredStatus").asText())
                        && TECHNICAL_MANIFEST_SHA256.equals(
                                historicalEvidence.path("technicalManifestSha256").asText())
                        && SCHEDULED_RETRY_RED_RECEIPT_SHA256.equals(historicalEvidence
                                .path("scheduledRetryRedReceiptSha256")
                                .asText())
                        && SCHEDULED_RETRY_RAW_SHA256.equals(
                                historicalEvidence.path("scheduledRetryRawSha256").asText())
                        && DEADLINE_DRAINING_RED_RECEIPT_SHA256.equals(historicalEvidence
                                .path("deadlineDrainingRedReceiptSha256")
                                .asText())
                        && DEADLINE_DRAINING_RAW_SHA256.equals(historicalEvidence
                                .path("deadlineDrainingRawSha256")
                                .asText()),
                "The pinned promotion manifest no longer binds the promoted requirement "
                        + "and technical evidence");
        JsonNode promotionReceipt = readPinnedManifestEntryJson(
                promotionRoot,
                promotionManifest,
                "promotion-receipt.json",
                "REQ-REPO-010 promotion receipt");
        JsonNode promotionBoundary = promotionReceipt.path("promotionBoundary");
        JsonNode currentRequirement = promotionReceipt.path("currentRequirementSource");
        JsonNode promotedSource = promotionManifest.path("source");
        require("REQ-REPO-010".equals(promotionReceipt.path("requirementId").asText())
                        && "PASS".equals(promotionReceipt.path("result").asText())
                        && promotionBoundary.path("scenarioTitleBodyAndTablesUnchanged")
                                .asBoolean()
                        && "not-implemented".equals(
                                promotionBoundary.path("declaredStatusBefore").asText())
                        && "implemented-and-validated".equals(
                                promotionBoundary.path("declaredStatusAfter").asText())
                        && promotedSource.path("commit").asText().equals(
                                promotionBoundary.path("promotionCommit").asText())
                        && promotedSource.path("tree").asText().equals(
                                promotionBoundary.path("promotionTree").asText())
                        && promotedRequirement.path("featureSha256").asText().equals(
                                currentRequirement.path("featureSha256").asText())
                        && "implemented-and-validated".equals(
                                currentRequirement.path("effectiveTag").asText())
                        && currentRequirement.path("scenarioCountForRequirement").asInt() == 1
                        && currentRequirement.path("concreteCaseCountForRequirement").asInt() == 1
                        && promotionBoundary.path("scenarioBodySha256BeforeAndAfter")
                                .asText()
                                .equals(sha256(scenarioBody))
                        && promotionBoundary.path("scenarioBodyBytesBeforeAndAfter").asInt()
                                == scenarioBody.length
                        && promotionBoundary.path("scenarioBodyLfLinesBeforeAndAfter").asLong()
                                == countLf(scenarioBody),
                "The canonical REQ-REPO-010 scenario block no longer matches immutable "
                        + "promotion evidence");

        Path evidenceRoot = projectRoot().resolve(TECHNICAL_EVIDENCE_DIRECTORY);
        JsonNode manifest = readPinnedJson(
                evidenceRoot.resolve("manifest.json"),
                TECHNICAL_MANIFEST_SHA256,
                "REQ-REPO-010 technical evidence manifest");
        JsonNode historicalRedAuthority = manifest.path("historicalRedAuthority");
        require("REQ-REPO-010".equals(
                                manifest.path("requirementSource").path("requirementId").asText())
                        && "not-implemented".equals(manifest.path("requirementSource")
                                .path("declaredStatus")
                                .asText())
                        && SCHEDULED_RETRY_RAW_SHA256.equals(
                                historicalRedAuthority.path("scheduledRetryRawSha256").asText())
                        && DEADLINE_DRAINING_RAW_SHA256.equals(historicalRedAuthority
                                .path("deadlineDrainingRawSha256")
                                .asText()),
                "The pinned technical manifest no longer binds both required RED histories");
        requireRedReceipt(
                evidenceRoot.resolve("scheduled-retry-red-receipt.json"),
                SCHEDULED_RETRY_RED_RECEIPT_SHA256,
                "MEANINGFUL_PRODUCTION_RED",
                SCHEDULED_RETRY_RAW_SHA256);
        requireRedReceipt(
                evidenceRoot.resolve("deadline-draining-red-receipt.json"),
                DEADLINE_DRAINING_RED_RECEIPT_SHA256,
                "MEANINGFUL_PRODUCTION_DEADLINE_RED",
                DEADLINE_DRAINING_RAW_SHA256);
    }

    void requireRefinementEvidenceIsNotDeadlineEvidence() {
        require(deadlineObserved
                        && probe.receipt(4).deadlineOutcomes() == 1
                        && probe.receipt(4).sourceQuiescenceNanos()
                                > probe.receipt(4).deadlineNanos(),
                "Requirement refinement or dry-run binding was substituted for deadline evidence");
    }

    void requireFiniteDeadlineScope() throws Exception {
        String lifecycleSymbols = new String(
                classBytes(lifecycle.getClass()), StandardCharsets.ISO_8859_1);
        require(Stream.of(
                        "destroyForcibly",
                        "schedulePeriodically",
                        "retryWhen",
                        "retryBackoff")
                        .noneMatch(lifecycleSymbols::contains)
                        && probe.receipt(4).outcome()
                                == TerminalOutcome.TIMED_OUT_DRAINING,
                "The finite deadline became hard termination, periodic scheduling, or retry");
    }

    void requireExcludedScopeNotInferred() {
        require(contextClosed
                        && probe.receipts().size() == 5
                        && probe.receipt(1).outcome() == TerminalOutcome.CONTROLLED_FAILURE
                        && probe.receipt(2).outcome() == TerminalOutcome.SUCCESS
                        && probe.receipt(3).outcome() == TerminalOutcome.EMPTY
                        && probe.receipt(4).outcome() == TerminalOutcome.TIMED_OUT_DRAINING
                        && probe.receipt(5).outcome() == TerminalOutcome.EMPTY
                        && probe.activeCycles.get() == 0
                        && initialDescendantPids.equals(ProcessHandle.current()
                                .descendants()
                                .map(ProcessHandle::pid)
                                .collect(java.util.stream.Collectors.toUnmodifiableSet())),
                "The acceptance boundary expanded beyond five in-process single-candidate cycles");
    }

    @Override
    public void close() throws Exception {
        releaseReadyPublication.countDown();
        applicationRunReturned.await(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
        RuntimeException closeFailure = null;
        if (context != null && context.isActive()) {
            try {
                context.close();
            } catch (RuntimeException failure) {
                closeFailure = failure;
            }
        }
        probe.logs.detach();
        if (startupThread != null && startupThread.isAlive()) {
            startupThread.join(TIMEOUT.toMillis());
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

    private void registerAcceptanceDecorators(GenericApplicationContext generic) {
        generic.registerBean(
                "reqRepo010DeterministicBeginAdapter",
                SqliteOnlineVanillaRepositoryCreationBeginTransaction.class,
                () -> new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                        jdbcUrl, THREAD_CAP, QUEUE_CAP, () -> REPOSITORY_ID),
                definition -> {
                    definition.setPrimary(true);
                    definition.setDestroyMethodName("close");
                });
        generic.registerBean(
                "reqRepo010ObservedCompletionUseCase",
                OnlineVanillaRepositoryCompletionUseCase.class,
                () -> probe.observedCompletionUseCase(generic),
                definition -> definition.setPrimary(true));
        probe.registerDiscoveryObserver(generic);
    }

    private void prepareBeforeReady(ConfigurableApplicationContext applicationContext) {
        context = applicationContext;
        try {
            probe.logs.attach();
            SqliteNamespaceCatalogAdapter catalog =
                    context.getBean(SqliteNamespaceCatalogAdapter.class);
            catalog.initialize().block(TIMEOUT);
            insertStableParent();
            catalog.saveCurrentGroupPermissionGrant(new CurrentGroupPermissionGrantRow(
                            PRINCIPAL_ID.toString(),
                            GroupId.of(PARENT_GROUP_ID),
                            RepositoryPermission.REPOSITORY_CREATE))
                    .block(TIMEOUT);
            OnlineVanillaRepositoryCreationUseCase creation =
                    context.getBean(OnlineVanillaRepositoryCreationUseCase.class);
            beginResult = creation.execute(new OnlineVanillaRepositoryCreationCommand(
                            IDEMPOTENCY_KEY,
                            PRINCIPAL_ID,
                            GroupId.of(PARENT_GROUP_ID),
                            new RepositoryName(REPOSITORY_NAME)))
                    .block(TIMEOUT);
            LocalBareHostedRepositoryProvisioningAdapter hosted =
                    context.getBean(LocalBareHostedRepositoryProvisioningAdapter.class);
            hosted.provisionAndVerifyEmpty(REPOSITORY_ID).block(TIMEOUT);
            hostedRepository = hosted.repositoryDirectory(REPOSITORY_ID);
            recoverySnapshot = readCreationSnapshot();
            requireExactRecoverySnapshot(recoverySnapshot);
            excludedBaseline = readExcludedSnapshot();
            requireOnlyOneHostedDirectory();
            requireHostedRepositoryShape();
            hostedBaseline = readHostedPhysicalSnapshot();
            probe.faultArmed.set(true);
        } catch (Throwable failure) {
            startupFailure.compareAndSet(null, failure);
        } finally {
            preReadyPrepared.countDown();
        }
        try {
            if (!releaseReadyPublication.await(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException("The bounded ready-event barrier expired");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            startupFailure.compareAndSet(null, interrupted);
            throw new IllegalStateException("The ready-event barrier was interrupted", interrupted);
        }
        throwIfStartupFailedUnchecked();
    }

    private Map<String, Object> productionProperties() {
        return Map.ofEntries(
                Map.entry("server.address", "127.0.0.1"),
                Map.entry("server.port", "0"),
                Map.entry("spring.main.banner-mode", "off"),
                Map.entry("logging.level.root", "OFF"),
                Map.entry("logging.level.works.magrathea.git.bootstrap", "INFO"),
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
                Map.entry("magrathea.local-authentication.token-validation.queue-cap", "8"),
                Map.entry(RECONCILIATION_PREFIX + ".fixed-delay", "3s"),
                Map.entry(RECONCILIATION_PREFIX + ".maximum-cycle-duration", "1s"),
                Map.entry(RECONCILIATION_PREFIX + ".timing.thread-cap", "1"),
                Map.entry(RECONCILIATION_PREFIX + ".timing.queue-cap", "1"));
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
                legacy.setString(1, "engineering/reliability");
                legacy.setString(2, "engineering");
                require(legacy.executeUpdate() == 1, "Cannot seed the migrated parent group");

                stable.setString(1, ROOT_GROUP_ID.toString());
                stable.setString(2, "engineering");
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, "engineering");
                require(stable.executeUpdate() == 1, "Cannot seed the stable root group");
                stable.setString(1, PARENT_GROUP_ID.toString());
                stable.setString(2, "reliability");
                stable.setString(3, ROOT_GROUP_ID.toString());
                stable.setString(4, ROOT_GROUP_ID.toString());
                stable.setString(5, "engineering/reliability");
                require(stable.executeUpdate() == 1, "Cannot seed the stable parent group");

                reservation.setString(1, ROOT_GROUP_ID.toString());
                reservation.setString(2, "reliability");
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
                    FROM namespace_repository_catalog WHERE repository_id = ?
                    """)) {
                statement.setString(1, REPOSITORY_ID.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The retained Repository aggregate is absent");
                    aggregate = new AggregateSnapshot(
                            result.getString(1), result.getString(2), result.getString(3),
                            result.getString(4), result.getString(5));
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
                            result.getString(1), result.getString(2),
                            result.getString(3), result.getString(4));
                    require(!result.next(), "The retained stable reservation is duplicated");
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, permission
                    FROM current_repository_permission_grant
                    WHERE repository_id = ? ORDER BY principal_id, permission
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
                    FROM vanilla_repository_creation_wal WHERE idempotency_key = ?
                    """)) {
                statement.setString(1, IDEMPOTENCY_KEY.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "The retained creation WAL is absent");
                    wal = new WalSnapshot(
                            result.getString(1), result.getInt(2), result.getString(3),
                            result.getString(4), result.getString(5), result.getString(6),
                            result.getString(7), result.getString(8), result.getString(9),
                            result.getString(10), result.getString(11), result.getLong(12),
                            result.getString(13));
                    require(!result.next(), "The retained creation WAL is duplicated");
                }
            }
        }
        return new CreationSnapshot(aggregate, reservation, List.copyOf(grants), wal);
    }

    private void requireExactRecoverySnapshot(CreationSnapshot snapshot) {
        require(snapshot.aggregate().equals(new AggregateSnapshot(
                        REPOSITORY_ID.toString(), PARENT_GROUP_ID.toString(),
                        REPOSITORY_NAME, "VANILLA", "RECOVERY_REQUIRED"))
                        && snapshot.reservation().equals(new ReservationSnapshot(
                                PARENT_GROUP_ID.toString(), REPOSITORY_NAME,
                                "REPOSITORY", REPOSITORY_ID.toString()))
                        && Set.copyOf(snapshot.grants()).equals(Set.of(
                                new GrantSnapshot(PRINCIPAL_ID.toString(), "REPOSITORY_READ"),
                                new GrantSnapshot(PRINCIPAL_ID.toString(), "REPOSITORY_PUSH")))
                        && snapshot.wal().idempotencyKey().equals(IDEMPOTENCY_KEY.toString())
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
                "The exact contract-v1 revision-1 recovery state changed");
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
                        stableRelative, "SYMBOLIC_LINK", -1L,
                        Files.readSymbolicLink(path).toString());
            }
            if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
                return new HostedPathSnapshot(stableRelative, "DIRECTORY", -1L, "");
            }
            byte[] bytes = Files.readAllBytes(path);
            return new HostedPathSnapshot(
                    stableRelative, "REGULAR_FILE", bytes.length, sha256(bytes));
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
                            && repository.getRefDatabase()
                                    .getRefsByPrefix(Constants.R_REFS)
                                    .isEmpty(),
                    "The hosted JGit repository is not the compatible empty shape");
            try (Stream<Path> objects = Files.walk(hostedRepository.resolve(Constants.OBJECTS))) {
                require(objects.noneMatch(path -> Files.isRegularFile(
                                path, LinkOption.NOFOLLOW_LINKS)),
                        "The hosted repository contains a tenant object");
            }
        }
    }

    private void requireOnlyOneHostedDirectory() throws Exception {
        require(Files.isDirectory(hostedRoot, LinkOption.NOFOLLOW_LINKS)
                        && Files.isDirectory(hostedRepository, LinkOption.NOFOLLOW_LINKS),
                "The hosted-storage authority is unavailable");
        try (Stream<Path> children = Files.list(hostedRoot)) {
            require(children.map(path -> path.getFileName().toString())
                            .sorted()
                            .toList()
                            .equals(List.of(hostedDirectoryName)),
                    "Hosted storage contains a duplicate or differently addressed directory");
        }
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

    private boolean noDurableSchedulingTable() throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT name FROM sqlite_master
                        WHERE type = 'table' ORDER BY name
                        """)) {
            while (result.next()) {
                String name = result.getString(1).toLowerCase(Locale.ROOT);
                if (name.contains("schedule")
                        || name.contains("reconciliation_cycle")
                        || name.contains("outbox")
                        || name.contains("durable_queue")) {
                    return false;
                }
            }
            return true;
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
    }

    private Object findLifecycleBean() {
        List<Object> beans = new ArrayList<>();
        for (String className : LIFECYCLE_CLASS_NAMES) {
            Class<?> type = loadOptional(className);
            if (type != null) {
                for (Object bean : context.getBeansOfType(type).values()) {
                    if (!beans.contains(bean)) {
                        beans.add(bean);
                    }
                }
            }
        }
        require(beans.size() == 1,
                "Bootstrap did not assemble exactly one reconciliation lifecycle");
        return beans.getFirst();
    }

    private List<Scheduler> captureContextSchedulers() {
        List<Scheduler> schedulers = new ArrayList<>();
        for (Object bean : context.getBeansOfType(Object.class).values()) {
            Class<?> type = bean.getClass();
            if (!type.getName().startsWith("works.magrathea.git.")) {
                continue;
            }
            for (Field field : type.getDeclaredFields()) {
                if (Scheduler.class.isAssignableFrom(field.getType())) {
                    try {
                        field.setAccessible(true);
                        Object value = field.get(bean);
                        if (value instanceof Scheduler scheduler) {
                            schedulers.add(scheduler);
                        }
                    } catch (ReflectiveOperationException failure) {
                        throw new AssertionError("Cannot inspect a context-owned scheduler", failure);
                    }
                }
            }
        }
        require(!schedulers.isEmpty(), "No context-owned scheduler was captured");
        return List.copyOf(schedulers);
    }

    private boolean awaitNoReconciliationThreads(Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            boolean present = Thread.getAllStackTraces().keySet().stream()
                    .filter(Thread::isAlive)
                    .map(Thread::getName)
                    .anyMatch(name -> name.contains("vanilla-repository-reconciliation")
                            || name.contains("vanilla-repository-startup-reconciliation")
                            || name.contains("pending-online-vanilla-reconciliation-sqlite")
                            || name.contains("git-repository-provisioning"));
            if (!present) {
                return true;
            }
            new CountDownLatch(1).await(25, TimeUnit.MILLISECONDS);
        }
        return false;
    }

    private static AtomicReference<?> atomicReferenceField(Object target, String fieldName) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            Object value = field.get(target);
            require(value instanceof AtomicReference<?>,
                    "Lifecycle field is not an atomic reference: " + fieldName);
            return (AtomicReference<?>) value;
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect lifecycle field " + fieldName, failure);
        }
    }

    private static Scheduler schedulerField(Object target, String fieldName) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            Object value = field.get(target);
            require(value instanceof Scheduler,
                    "Lifecycle field is not a Scheduler: " + fieldName);
            return (Scheduler) value;
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect lifecycle scheduler", failure);
        }
    }

    private static int integerField(Object target, String fieldName) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            return field.getInt(target);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect lifecycle integer", failure);
        }
    }

    private static byte[] classBytes(Class<?> type) throws Exception {
        String resource = "/" + type.getName().replace('.', '/') + ".class";
        try (InputStream input = type.getResourceAsStream(resource)) {
            require(input != null, "Compiled class resource is absent: " + type.getName());
            return input.readAllBytes();
        }
    }

    private void throwIfStartupFailed() {
        Throwable failure = startupFailure.get();
        if (failure != null) {
            throw new AssertionError("Production context preparation failed", failure);
        }
    }

    private void throwIfStartupFailedUnchecked() {
        Throwable failure = startupFailure.get();
        if (failure == null) {
            return;
        }
        if (failure instanceof RuntimeException runtime) {
            throw runtime;
        }
        throw new IllegalStateException("Production context preparation failed", failure);
    }

    private static boolean positiveFinite(Duration duration) {
        if (duration == null) {
            return false;
        }
        try {
            return duration.toNanos() > 0L;
        } catch (ArithmeticException overflow) {
            return false;
        }
    }

    private static Path projectRoot() {
        String configured = System.getProperty("maven.multiModuleProjectDirectory");
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured);
        }
        Path current = Path.of("").toAbsolutePath();
        return "acceptance-tests".equals(String.valueOf(current.getFileName()))
                ? current.getParent()
                : current;
    }

    private static String normalizeSql(String sql) {
        return sql.replaceAll("\\s+", " ").trim().toUpperCase(Locale.ROOT);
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

    private static UUID canonicalUuid(String raw, String subject) {
        try {
            UUID value = UUID.fromString(raw);
            require(value.toString().equals(raw), subject + " is not canonical UUID text");
            return value;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a UUID", failure);
        }
    }

    private static byte[] exactScenarioBody(String feature, int scenarioStart) {
        int nextRequirementBoundary = feature.indexOf("\n  @REQ-", scenarioStart);
        int scenarioEnd = nextRequirementBoundary < 0
                ? feature.length()
                : nextRequirementBoundary + 1;
        while (scenarioEnd > scenarioStart + 1
                && feature.charAt(scenarioEnd - 1) == '\n'
                && feature.charAt(scenarioEnd - 2) == '\n') {
            scenarioEnd--;
        }
        return feature.substring(scenarioStart, scenarioEnd).getBytes(StandardCharsets.UTF_8);
    }

    private static JsonNode readPinnedJson(
            Path path, String expectedSha256, String subject) throws Exception {
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS), subject + " is absent");
        byte[] bytes = Files.readAllBytes(path);
        require(expectedSha256.equals(sha256(bytes)), subject + " bytes changed");
        JsonNode document = JSON.readTree(bytes);
        require(document != null && document.isObject(), subject + " is not a JSON object");
        return document;
    }

    private static JsonNode readPinnedManifestEntryJson(
            Path root, JsonNode manifest, String relativePath, String subject) throws Exception {
        JsonNode selected = null;
        JsonNode entries = manifest.path("entries");
        require(entries.isArray(), subject + " manifest entries are absent");
        for (JsonNode entry : entries) {
            if (relativePath.equals(entry.path("path").asText())) {
                require(selected == null, subject + " manifest entry is duplicated");
                selected = entry;
            }
        }
        require(selected != null, subject + " manifest entry is absent");
        Path path = root.resolve(relativePath);
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS), subject + " is absent");
        byte[] bytes = Files.readAllBytes(path);
        require(selected.path("sha256").asText().equals(sha256(bytes))
                        && selected.path("bytes").asLong() == bytes.length
                        && selected.path("lines").asLong() == countLf(bytes),
                subject + " no longer matches its pinned manifest entry");
        JsonNode document = JSON.readTree(bytes);
        require(document != null && document.isObject(), subject + " is not a JSON object");
        return document;
    }

    private static long countLf(byte[] bytes) {
        long count = 0L;
        for (byte value : bytes) {
            if (value == '\n') {
                count++;
            }
        }
        return count;
    }

    private static void requireRedReceipt(
            Path path,
            String expectedReceiptSha256,
            String expectedClassification,
            String expectedRawSha256) throws Exception {
        JsonNode receipt = readPinnedJson(path, expectedReceiptSha256, "REQ-REPO-010 RED receipt");
        require("REQ-REPO-010".equals(receipt.path("requirementId").asText())
                        && expectedClassification.equals(receipt.path("classification").asText())
                        && "EXPECTED_RED_CONFIRMED".equals(receipt.path("result").asText())
                        && expectedRawSha256.equals(receipt.path("producerEvidence")
                                .path("rawSha256")
                                .asText()),
                "The pinned RED receipt classification or producer hash changed");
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

    private static final class PreReadyPreparationListener
            implements ApplicationListener<ApplicationStartedEvent>, Ordered {

        private final ScheduledVanillaRepositoryReconciliationHarness harness;

        private PreReadyPreparationListener(
                ScheduledVanillaRepositoryReconciliationHarness harness) {
            this.harness = harness;
        }

        @Override
        public int getOrder() {
            return Ordered.HIGHEST_PRECEDENCE;
        }

        @Override
        public void onApplicationEvent(ApplicationStartedEvent event) {
            harness.prepareBeforeReady(event.getApplicationContext());
        }
    }

    private static final class ReadyEventObserver
            implements ApplicationListener<ApplicationReadyEvent>, Ordered {

        private final ReconciliationProbe probe;

        private ReadyEventObserver(ReconciliationProbe probe) {
            this.probe = probe;
        }

        @Override
        public int getOrder() {
            return Ordered.HIGHEST_PRECEDENCE;
        }

        @Override
        public void onApplicationEvent(ApplicationReadyEvent event) {
            probe.readyContext = event.getApplicationContext();
            probe.readyNanos = System.nanoTime();
            probe.readyEvents.incrementAndGet();
            probe.readyObserved.countDown();
        }
    }

    private static final class ReconciliationProbe {

        private final ScheduledVanillaRepositoryReconciliationHarness harness;
        private final AtomicBoolean faultArmed = new AtomicBoolean();
        private final AtomicInteger faultSignals = new AtomicInteger();
        private final AtomicInteger totalReadyResults = new AtomicInteger();
        private final AtomicInteger discoveryCalls = new AtomicInteger();
        private final AtomicInteger discoverySubscriptions = new AtomicInteger();
        private final AtomicInteger realDiscoverySubscriptions = new AtomicInteger();
        private final AtomicInteger cycleSequence = new AtomicInteger();
        private final AtomicInteger activeCycles = new AtomicInteger();
        private final AtomicInteger maxInFlight = new AtomicInteger();
        private final AtomicInteger activeCompletionCycle = new AtomicInteger();
        private final AtomicInteger readyEvents = new AtomicInteger();
        private final AtomicInteger holdTarget = new AtomicInteger();
        private final CountDownLatch readyObserved = new CountDownLatch(1);
        private final ConcurrentHashMap<Integer, MutableCycle> cycles =
                new ConcurrentHashMap<>();
        private final ConcurrentLinkedQueue<Integer> pendingCompletionCycles =
                new ConcurrentLinkedQueue<>();
        private final ReconciliationLogCapture logs = new ReconciliationLogCapture();
        private volatile ConfigurableApplicationContext readyContext;
        private volatile long readyNanos;
        private volatile OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase;
        private volatile Object observedDiscoveryPort;
        private volatile Object realDiscoveryAdapter;
        private volatile GroupCatalogAuthorizationPort realAuthorization;
        private volatile SqliteOnlineVanillaRepositoryCompletionTransaction realCompletion;
        private volatile LocalHostedRepositoryReadinessAcl realHostedReadiness;

        private ReconciliationProbe(
                ScheduledVanillaRepositoryReconciliationHarness harness) {
            this.harness = harness;
        }

        private OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase(
                GenericApplicationContext context) {
            realAuthorization = context.getBean(
                    CurrentStableGroupRepositoryCreationAuthorizationAcl.class);
            realCompletion = context.getBean(
                    SqliteOnlineVanillaRepositoryCompletionTransaction.class);
            realHostedReadiness = context.getBean(LocalHostedRepositoryReadinessAcl.class);

            GroupCatalogAuthorizationPort authorization = (principal, parent) ->
                    Mono.defer(() -> {
                        MutableCycle cycle = activeCompletion();
                        cycle.authorizationCalls.add(new AuthorizationCall(principal, parent));
                        cycle.add(Event.AUTHORIZATION_REQUESTED);
                        return realAuthorization
                                .resolveCurrentPrincipalCapabilities(principal, parent)
                                .doOnNext(ignored -> cycle.add(Event.AUTHORIZATION_RESOLVED));
                    });
            OnlineVanillaRepositoryCompletionIntentPort intent = key ->
                    Mono.defer(() -> {
                        Integer number = pendingCompletionCycles.poll();
                        require(number != null, "Completion began without one discovered candidate");
                        require(activeCompletionCycle.compareAndSet(0, number),
                                "Overlapping completion cycles were observed");
                        MutableCycle cycle = cycle(number);
                        cycle.completionDelegations.incrementAndGet();
                        cycle.add(Event.INTENT_LOAD_REQUESTED);
                        return realCompletion.loadExactIntent(key).doOnNext(loaded -> {
                            cycle.loadedIntent = loaded;
                            cycle.add(Event.INTENT_LOADED);
                        });
                    });
            OnlineVanillaHostedRepositoryReadinessPort hosted = repositoryId ->
                    Mono.defer(() -> {
                        MutableCycle cycle = activeCompletion();
                        cycle.gitInputs.add(repositoryId);
                        cycle.add(Event.GIT_REQUESTED);
                        return realHostedReadiness
                                .provisionAndVerifyEmpty(repositoryId)
                                .doOnNext(ignored -> {
                                    cycle.gitThread = Thread.currentThread().getName();
                                    cycle.add(Event.GIT_VERIFIED);
                                });
                    });
            OnlineVanillaRepositoryCompletionPort completion = request ->
                    Mono.defer(() -> {
                        int number = activeCompletionCycle.get();
                        require(number > 0, "Completion reached its port outside a cycle");
                        MutableCycle cycle = cycle(number);
                        cycle.completionRequest = request;
                        cycle.readyVisibleBeforeCompletion = harness.readyStateIsCommitted();
                        cycle.add(Event.COMPLETION_DECORATOR_REQUESTED);
                        if (faultArmed.compareAndSet(true, false)) {
                            faultSignals.incrementAndGet();
                            cycle.add(Event.CONTROLLED_FAILURE);
                            return Mono.<OnlineVanillaRepositoryCompletionPort.Result>error(
                                            new ControlledAcceptanceFault())
                                    .doFinally(ignored -> finishCompletionCycle(
                                            number, TerminalOutcome.CONTROLLED_FAILURE));
                        }
                        cycle.realCompletionDelegations.incrementAndGet();
                        cycle.add(Event.REAL_COMPLETION_REQUESTED);
                        return realCompletion.complete(request)
                                .doOnNext(result -> {
                                    cycle.completionResult = result;
                                    cycle.readyResults.incrementAndGet();
                                    totalReadyResults.incrementAndGet();
                                    cycle.readyVisibleAtResult = harness.readyStateIsCommitted();
                                    cycle.add(Event.COMPLETION_COMMITTED);
                                    cycle.add(Event.READY_RESULT);
                                })
                                .doFinally(ignored -> finishCompletionCycle(
                                        number,
                                        cycle.readyResults.get() == 1
                                                ? TerminalOutcome.SUCCESS
                                                : TerminalOutcome.FAILURE));
                    });
            observedCompletionUseCase = new OnlineVanillaRepositoryCompletionUseCase(
                    authorization, intent, hosted, completion);
            return observedCompletionUseCase;
        }

        @SuppressWarnings({"rawtypes", "unchecked"})
        private void registerDiscoveryObserver(GenericApplicationContext context) {
            Class<?> portType = requiredClass(DISCOVERY_PORT_CLASS);
            Class<?> adapterType = requiredClass(DISCOVERY_ADAPTER_CLASS);
            context.registerBean(
                    "reqRepo010ObservedDiscoveryPort",
                    (Class) portType,
                    () -> {
                        realDiscoveryAdapter = context.getBean(adapterType);
                        observedDiscoveryPort = Proxy.newProxyInstance(
                                portType.getClassLoader(),
                                new Class<?>[] {portType},
                                (proxy, method, arguments) -> invokeDiscovery(
                                        proxy, method, arguments, realDiscoveryAdapter));
                        return observedDiscoveryPort;
                    },
                    definition -> definition.setPrimary(true));
        }

        private Object invokeDiscovery(
                Object proxy, Method method, Object[] arguments, Object delegate) throws Throwable {
            if (method.getDeclaringClass().equals(Object.class)) {
                return switch (method.getName()) {
                    case "toString" -> "REQ-REPO-010 observed production discovery port";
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
            return Mono.defer(() -> {
                int number = cycleSequence.incrementAndGet();
                int inFlight = activeCycles.incrementAndGet();
                maxInFlight.accumulateAndGet(inFlight, Math::max);
                MutableCycle cycle = new MutableCycle(number, System.nanoTime(), inFlight);
                require(cycles.putIfAbsent(number, cycle) == null,
                        "A reconciliation cycle number was reused");
                discoverySubscriptions.incrementAndGet();
                cycle.add(Event.DISCOVERY_STARTED);
                Mono<Object> source;
                try {
                    @SuppressWarnings("unchecked")
                    Mono<Object> reflected = (Mono<Object>) method.invoke(delegate);
                    source = reflected;
                } catch (InvocationTargetException failure) {
                    return Mono.error(failure.getCause());
                } catch (ReflectiveOperationException failure) {
                    return Mono.error(failure);
                }
                Mono<Object> delegated = source
                        .doOnSubscribe(ignored -> {
                            realDiscoverySubscriptions.incrementAndGet();
                            cycle.started.countDown();
                        })
                        .doOnNext(candidate -> {
                            cycle.candidates.incrementAndGet();
                            cycle.candidateThread = Thread.currentThread().getName();
                            cycle.candidateKeys.add(captureCandidate(candidate));
                            pendingCompletionCycles.add(number);
                            cycle.add(Event.CANDIDATE_EMITTED);
                        });
                Mono<Object> observed = holdCycleFourTerminal(number, cycle, delegated)
                        .doOnCancel(() -> {
                            cycle.sourceCancellationNotifications.incrementAndGet();
                            cycle.cancellationNotified.countDown();
                        });
                return observed
                        .doOnSuccess(candidate -> {
                            if (candidate == null) {
                                finishCycle(number, TerminalOutcome.EMPTY);
                            }
                        })
                        .doOnError(ignored -> finishCycle(number, TerminalOutcome.FAILURE));
            });
        }

        private Mono<Object> holdCycleFourTerminal(
                int number, MutableCycle cycle, Mono<Object> delegated) {
            if (number != holdTarget.get()) {
                return delegated;
            }
            require(number == 4
                            && receipt(1).outcome() == TerminalOutcome.CONTROLLED_FAILURE
                            && receipt(2).outcome() == TerminalOutcome.SUCCESS
                            && receipt(3).outcome() == TerminalOutcome.EMPTY
                            && holdTarget.compareAndSet(4, -4),
                    "The acceptance observer armed before cycles 1 through 3 were safe");
            cycle.holdApplied.set(true);
            return delegated.materialize()
                    .flatMap(signal -> holdEmptyTerminal(cycle, signal))
                    .dematerialize();
        }

        private Mono<Signal<Object>> holdEmptyTerminal(
                MutableCycle cycle, Signal<Object> signal) {
            require(signal.isOnComplete() && !signal.hasValue(),
                    "Held cycle 4 did not delegate the real empty SQLite source");
            cycle.realDiscoveryTerminalNanos = System.nanoTime();
            cycle.realDiscoveryTerminal.countDown();
            return cycle.release.asMono()
                    .doOnSuccess(ignored -> {
                        cycle.sourceQuiescenceNanos = System.nanoTime();
                        cycle.sourceQuiescence.countDown();
                    })
                    .thenReturn(signal);
        }

        private UUID captureCandidate(Object candidate) {
            var components = candidate.getClass().getRecordComponents();
            require(components != null
                            && components.length == 1
                            && "idempotencyKey".equals(components[0].getName())
                            && UUID.class.equals(components[0].getType()),
                    "The reconciliation candidate is not the immutable key-only projection");
            try {
                return (UUID) components[0].getAccessor().invoke(candidate);
            } catch (ReflectiveOperationException failure) {
                throw new AssertionError("Cannot inspect the reconciliation candidate", failure);
            }
        }

        private MutableCycle activeCompletion() {
            int number = activeCompletionCycle.get();
            require(number > 0, "A completion collaborator ran outside its cycle");
            return cycle(number);
        }

        private void finishCompletionCycle(int number, TerminalOutcome outcome) {
            activeCompletionCycle.compareAndSet(number, 0);
            finishCycle(number, outcome);
        }

        private void finishCycle(int number, TerminalOutcome outcome) {
            MutableCycle cycle = cycle(number);
            if (cycle.finished.compareAndSet(false, true)) {
                if (cycle.holdApplied.get()) {
                    require(cycle.releaseRequested.get()
                                    && cycle.deadlineOutcomes.get() == 1
                                    && cycle.outcome == TerminalOutcome.TIMED_OUT_DRAINING,
                            "Held cycle 4 quiesced without release and one deadline outcome");
                    require(cycle.sourceQuiescence.getCount() == 0L,
                            "Held cycle 4 terminal preceded source quiescence");
                    cycle.terminalNanos = cycle.sourceQuiescenceNanos;
                } else {
                    cycle.outcome = outcome;
                    cycle.terminalNanos = System.nanoTime();
                    cycle.sourceQuiescenceNanos = cycle.terminalNanos;
                    cycle.sourceQuiescence.countDown();
                }
                activeCycles.decrementAndGet();
                cycle.terminal.countDown();
            }
        }

        private MutableCycle cycle(int number) {
            MutableCycle cycle = cycles.get(number);
            require(cycle != null, "Cycle " + number + " was not observed");
            return cycle;
        }

        private CycleReceipt receipt(int number) {
            return cycle(number).receipt();
        }

        private List<CycleReceipt> receipts() {
            return cycles.keySet().stream().sorted().map(this::receipt).toList();
        }

        private boolean awaitCycleStart(int number, Duration timeout) throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            while (System.nanoTime() < deadline) {
                MutableCycle cycle = cycles.get(number);
                if (cycle != null && cycle.started.getCount() == 0L) {
                    return true;
                }
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            return false;
        }

        private boolean awaitCycleTerminal(int number, Duration timeout)
                throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            if (!awaitCycleStart(number, timeout)) {
                return false;
            }
            MutableCycle cycle = cycles.get(number);
            long remainingNanos = deadline - System.nanoTime();
            return remainingNanos > 0L
                    && cycle.terminal.await(remainingNanos, TimeUnit.NANOSECONDS);
        }
    }

    private static final class MutableCycle {

        private final int number;
        private final long startNanos;
        private final int inFlightAtStart;
        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch realDiscoveryTerminal = new CountDownLatch(1);
        private final CountDownLatch cancellationNotified = new CountDownLatch(1);
        private final CountDownLatch sourceQuiescence = new CountDownLatch(1);
        private final CountDownLatch terminal = new CountDownLatch(1);
        private final AtomicBoolean finished = new AtomicBoolean();
        private final AtomicBoolean holdApplied = new AtomicBoolean();
        private final AtomicBoolean releaseRequested = new AtomicBoolean();
        private final AtomicInteger candidates = new AtomicInteger();
        private final AtomicInteger completionDelegations = new AtomicInteger();
        private final AtomicInteger realCompletionDelegations = new AtomicInteger();
        private final AtomicInteger readyResults = new AtomicInteger();
        private final AtomicInteger deadlineOutcomes = new AtomicInteger();
        private final AtomicInteger deadlineCancellationNotifications = new AtomicInteger();
        private final AtomicInteger sourceCancellationNotifications = new AtomicInteger();
        private final Sinks.Empty<Void> release = Sinks.empty();
        private final List<UUID> candidateKeys = new CopyOnWriteArrayList<>();
        private final List<AuthorizationCall> authorizationCalls =
                new CopyOnWriteArrayList<>();
        private final List<RepositoryId> gitInputs = new CopyOnWriteArrayList<>();
        private final List<Event> events = new CopyOnWriteArrayList<>();
        private volatile long terminalNanos;
        private volatile long realDiscoveryTerminalNanos;
        private volatile long deadlineNanos;
        private volatile long releaseNanos;
        private volatile long sourceQuiescenceNanos;
        private volatile String candidateThread;
        private volatile String gitThread;
        private volatile TerminalOutcome outcome;
        private volatile Intent loadedIntent;
        private volatile OnlineVanillaRepositoryCompletionPort.Request completionRequest;
        private volatile OnlineVanillaRepositoryCompletionPort.Result completionResult;
        private volatile Boolean readyVisibleBeforeCompletion;
        private volatile Boolean readyVisibleAtResult;

        private MutableCycle(int number, long startNanos, int inFlightAtStart) {
            this.number = number;
            this.startNanos = startNanos;
            this.inFlightAtStart = inFlightAtStart;
        }

        private void add(Event event) {
            events.add(event);
        }

        private boolean before(
                Event first, int firstOccurrence, Event second, int secondOccurrence) {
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

        private CycleReceipt receipt() {
            return new CycleReceipt(
                    number,
                    startNanos,
                    terminalNanos,
                    candidates.get(),
                    completionDelegations.get(),
                    authorizationCalls.size(),
                    gitInputs.size(),
                    readyResults.get(),
                    deadlineOutcomes.get(),
                    deadlineNanos,
                    sourceQuiescenceNanos,
                    outcome,
                    List.copyOf(candidateKeys),
                    candidateThread,
                    gitThread);
        }
    }

    private static final class ReconciliationLogCapture {

        private static final int MAX_ENTRIES = 8;

        private final List<CycleLog> entries = new CopyOnWriteArrayList<>();
        private final AtomicBoolean overflow = new AtomicBoolean();
        private final ReconciliationLogAppender appender =
                new ReconciliationLogAppender(this);
        private volatile Logger logger;

        private void attach() {
            logger = (Logger) LoggerFactory.getLogger("works.magrathea.git.bootstrap");
            appender.setContext(logger.getLoggerContext());
            appender.start();
            logger.addAppender(appender);
        }

        private void detach() {
            Logger attached = logger;
            if (attached != null) {
                attached.detachAppender(appender);
            }
            appender.stop();
            logger = null;
        }

        private void capture(ILoggingEvent event) {
            String message = event.getFormattedMessage();
            if (message == null
                    || !message.startsWith("VANILLA Repository")
                    || !message.toLowerCase(Locale.ROOT).contains("reconciliation")) {
                return;
            }
            if (entries.size() >= MAX_ENTRIES) {
                overflow.set(true);
                return;
            }
            entries.add(new CycleLog(
                    entries.size() + 1,
                    System.nanoTime(),
                    event.getLevel(),
                    message,
                    event.getThrowableProxy() != null));
        }

        private boolean awaitCount(int count, Duration timeout) throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            while (System.nanoTime() < deadline) {
                if (entries.size() >= count) {
                    return true;
                }
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            return entries.size() >= count;
        }

        private boolean awaitMessage(String message, Duration timeout)
                throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            while (System.nanoTime() < deadline) {
                if (entries.stream().anyMatch(entry -> message.equals(entry.message()))) {
                    return true;
                }
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            return entries.stream().anyMatch(entry -> message.equals(entry.message()));
        }

        private CycleLog get(int ordinal) {
            require(ordinal > 0 && entries.size() >= ordinal,
                    "The requested bounded cycle log is absent");
            return entries.get(ordinal - 1);
        }

        private List<CycleLog> entries() {
            return List.copyOf(entries);
        }
    }

    private static final class ReconciliationLogAppender
            extends AppenderBase<ILoggingEvent> {

        private final ReconciliationLogCapture capture;

        private ReconciliationLogAppender(ReconciliationLogCapture capture) {
            this.capture = capture;
        }

        @Override
        protected void append(ILoggingEvent eventObject) {
            capture.capture(eventObject);
        }
    }

    private enum Event {
        DISCOVERY_STARTED,
        CANDIDATE_EMITTED,
        INTENT_LOAD_REQUESTED,
        INTENT_LOADED,
        AUTHORIZATION_REQUESTED,
        AUTHORIZATION_RESOLVED,
        GIT_REQUESTED,
        GIT_VERIFIED,
        COMPLETION_DECORATOR_REQUESTED,
        REAL_COMPLETION_REQUESTED,
        COMPLETION_COMMITTED,
        CONTROLLED_FAILURE,
        READY_RESULT
    }

    private enum TerminalOutcome {
        CONTROLLED_FAILURE("controlled failure"),
        SUCCESS("successful completion"),
        EMPTY("empty completion"),
        TIMED_OUT_DRAINING("timed-out-draining"),
        FAILURE("failure");

        private final String gherkinText;

        TerminalOutcome(String gherkinText) {
            this.gherkinText = gherkinText;
        }

        private String gherkinText() {
            return gherkinText;
        }
    }

    private record AuthorizationCall(String principalId, GroupId parentGroupId) {
        boolean matches(UUID principal, UUID parent) {
            return principal.toString().equals(principalId)
                    && parent.equals(parentGroupId.value());
        }
    }

    private record CycleReceipt(
            int cycle,
            long startNanos,
            long terminalNanos,
            int candidates,
            int completionDelegations,
            int authorizations,
            int gitVerifications,
            int readyResults,
            int deadlineOutcomes,
            long deadlineNanos,
            long sourceQuiescenceNanos,
            TerminalOutcome outcome,
            List<UUID> candidateKeys,
            String candidateThread,
            String gitThread) {

        private CycleReceipt {
            candidateKeys = List.copyOf(candidateKeys);
        }
    }

    private record CycleLog(
            int ordinal, long nanoTime, Level level, String message, boolean hasThrowable) {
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
