package works.magrathea.git.reqrepo013.acceptance;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import io.cucumber.datatable.DataTable;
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
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.reactivestreams.Subscription;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.Ordered;
import reactor.core.CoreSubscriber;
import reactor.core.Disposable;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Operators;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import reactor.util.context.Context;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.bootstrap.VanillaRepositoryStartupReconciliationLifecycle;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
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
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionQueryRepository;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort.Intent;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** Production Spring, file-backed SQLite, and UUID-addressed JGit harness for REQ-REPO-013. */
final class SecondAuthorizationRevocationReconciliationHarness implements AutoCloseable {

    private static final UUID INSTALLATION_ID =
            UUID.fromString("9a8b7c6d-5e4f-4012-9345-6789abcdef01");
    private static final UUID PRINCIPAL_ID =
            UUID.fromString("3b5d7f91-2468-4ace-8bdf-13579bdf2468");
    private static final UUID UNRELATED_PRINCIPAL_ID =
            UUID.fromString("3579bdf1-2468-4ace-9bdf-13579bdf2468");
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("c0d1e2f3-a4b5-46c7-88d9-e0f1a2b3c4d5");
    private static final UUID PARENT_GROUP_ID =
            UUID.fromString("e2f3a4b5-c6d7-48e9-80f1-a2b3c4d5e6f7");
    private static final UUID REPOSITORY_ID =
            UUID.fromString("7a6b5c4d-3e2f-4981-87d6-c5b4a3928170");
    private static final UUID IDEMPOTENCY_KEY =
            UUID.fromString("e13a7c90-4b62-4d85-9f31-a0c2e4b6d8f0");
    private static final String REPOSITORY_NAME = "still-water";
    private static final String CANONICAL_ROUTE = "engineering/recovery/still-water";
    private static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final Duration FIXED_DELAY = Duration.ofSeconds(3);
    private static final Duration MAXIMUM_CYCLE_DURATION = Duration.ofSeconds(10);
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final String RECONCILIATION_PREFIX =
            "magrathea.local-authentication.vanilla-repository-reconciliation";
    private static final String FAILED_LOG =
            "VANILLA Repository reconciliation cycle failed safely";
    private static final String READY_LOG =
            "VANILLA Repository reconciliation cycle completed with one READY result";
    private static final String EMPTY_LOG =
            "VANILLA Repository reconciliation cycle completed empty";
    private static final String FEATURE_PATH =
            "src/test/resources/features/repository-creation-and-browsing.feature";
    private static final String BASELINE_DOCUMENT_COMMIT =
            "36899f8a188226295c5d76238c05a5371ecc1d9b";
    private static final String BASELINE_PATH =
            "docs/baseline-repository-reconciliation-second-authorization-revocation-receipt.md";
    private static final String BASELINE_SHA256 =
            "f36a095c340efcf3e02aa75aa46cc166801b1a1b1c7a2b90880488d74d6bf838";
    private static final String PROMOTED_SCENARIO_BLOCK_SHA256 =
            "cec8e0767017ad085a5ee8deee8e40e0c1ed9751c93e18182885fe0c823b144c";
    private static final String REQUIREMENT_TAG = "@REQ-REPO-013";
    private static final String PROMOTED_REQUIREMENT_TAG_LINE =
            "  @REQ-REPO-013 @functional-requirement @non-functional-requirement "
                    + "@implemented-and-validated\n";
    private static final String DISCOVERY_PORT_CLASS =
            "works.magrathea.git.namespace.catalog.repository.application."
                    + "PendingOnlineVanillaRepositoryReconciliationPort";
    private static final String DISCOVERY_ADAPTER_CLASS =
            "works.magrathea.git.namespace.catalog.infrastructure."
                    + "SqlitePendingOnlineVanillaRepositoryReconciliationAdapter";
    private static final String ERROR_HOOK_KEY = "req-repo-013-denial-observer";
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);
    private static final Set<String> COMPLETION_MUTABLE_TABLES = Set.of(
            "namespace_repository_catalog",
            "vanilla_repository_creation_wal");

    private final CountDownLatch preReadyPrepared = new CountDownLatch(1);
    private final CountDownLatch releaseReadyPublication = new CountDownLatch(1);
    private final CountDownLatch applicationRunReturned = new CountDownLatch(1);
    private final CountDownLatch delegateCompleted = new CountDownLatch(1);
    private final CountDownLatch deletionFinished = new CountDownLatch(1);
    private final AtomicReference<Throwable> startupFailure = new AtomicReference<>();
    private final AtomicReference<Throwable> interleavingFailure = new AtomicReference<>();
    private final AtomicReference<OnlineVanillaHostedRepositoryReadinessPort.Verification>
            withheldVerification = new AtomicReference<>();
    private final AtomicReference<OnlineVanillaHostedRepositoryReadinessPort.Verification>
            reemittedVerification = new AtomicReference<>();
    private final AtomicBoolean interleavingArmed = new AtomicBoolean(true);
    private final AtomicInteger acceptanceGrantDeletions = new AtomicInteger();
    private final AtomicInteger acceptanceGrantRestorations = new AtomicInteger();
    private final Sinks.One<GrantMutationRequest> deletionTrigger = Sinks.one();
    private final Scheduler acceptanceInterleavingScheduler = Schedulers.newBoundedElastic(
            1, 1, "req-repo-013-acceptance-interleaving");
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
    private CreationSnapshot initialCreation;
    private CreationSnapshot revokedCreation;
    private CreationSnapshot readyCreation;
    private CatalogLogicalSnapshot initialLogical;
    private CatalogLogicalSnapshot jgitLogical;
    private CatalogLogicalSnapshot revokedLogical;
    private CatalogLogicalSnapshot deniedLogical;
    private CatalogLogicalSnapshot restoredLogical;
    private CatalogLogicalSnapshot readyLogical;
    private HostedPhysicalSnapshot initialHosted;
    private HostedPhysicalSnapshot jgitHosted;
    private HostedPhysicalSnapshot revokedHosted;
    private HostedPhysicalSnapshot readyHosted;
    private List<GroupGrantSnapshot> initialGroupGrants;
    private List<GroupGrantSnapshot> revokedGroupGrants;
    private byte[] initialMainFile;
    private byte[] jgitMainFile;
    private byte[] revokedMainFile;
    private byte[] deniedMainFile;
    private byte[] readyMainFile;
    private VanillaRepositoryStartupReconciliationLifecycle lifecycle;
    private Scheduler lifecycleScheduler;
    private Disposable outerSubscription;
    private boolean contextClosed;
    private long restorationCommitNanos;
    private volatile String deletionThread;
    private int cyclesAtClose;
    private int logsAtClose;

    void openProductionContext() throws Exception {
        require(dataDirectory == null && context == null,
                "The production context was already prepared");
        dataDirectory = Files.createTempDirectory("req-repo-013-");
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
        application.addInitializers(applicationContext -> registerAcceptanceObservers(
                (GenericApplicationContext) applicationContext));
        application.addListeners(
                new PreReadyPreparationListener(this),
                new ReadyEventObserver(probe));
        application.setDefaultProperties(productionProperties());

        startupThread = Thread.ofPlatform()
                .name("req-repo-013-context-startup")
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
        require(preReadyPrepared.await(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                "The production context did not reach its bounded pre-ready barrier");
        throwIfStartupFailed();
        require(context != null
                        && context.isActive()
                        && Files.isRegularFile(catalogDatabase, LinkOption.NOFOLLOW_LINKS)
                        && Files.isDirectory(hostedRoot, LinkOption.NOFOLLOW_LINKS),
                "The production context did not open the real private authorities");
    }

    void requireExactPendingCreation(DataTable table) throws Exception {
        Map<String, String> facts = table.asMap(String.class, String.class);
        require(facts.size() == 14
                        && "exact value".equals(facts.get("retained fact"))
                        && "CREATE_VANILLA_REPOSITORY".equals(facts.get("operation"))
                        && IDEMPOTENCY_KEY.toString().equals(
                                facts.get("canonical idempotency key"))
                        && "1".equals(facts.get("contract version"))
                        && "the established exact contract-version-1 fingerprint for these retained facts"
                                .equals(facts.get("request fingerprint"))
                        && PRINCIPAL_ID.toString().equals(facts.get("retained principal ID"))
                        && PARENT_GROUP_ID.toString().equals(
                                facts.get("stable parent GroupId"))
                        && REPOSITORY_ID.toString().equals(
                                facts.get("allocated RepositoryId"))
                        && REPOSITORY_NAME.equals(facts.get("exact RepositoryName"))
                        && "VANILLA".equals(facts.get("RepositoryKind"))
                        && CANONICAL_ROUTE.equals(facts.get("canonical route snapshot"))
                        && "RECOVERY_REQUIRED".equals(
                                facts.get("Repository aggregate state"))
                        && "INTENT and RECOVERY_REQUIRED at revision 1".equals(
                                facts.get("creation WAL status and result"))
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
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 5
                        && rows.stream().map(row -> row.get("durable record")).toList().equals(
                                List.of(
                                        "Repository aggregate",
                                        "stable sibling reservation",
                                        "creator direct Repository grants",
                                        "contract-version-1 creation WAL",
                                        "current stable-parent creation grant"))
                        && rows.stream().map(row -> row.get("exact total")).toList().equals(
                                List.of("1", "1", "2", "1", "1")),
                "The declared matching current-state table changed");
        require(initialCreation.equals(readCreationSnapshot()),
                "The exact matching creation state changed before revocation");
        require(initialGroupGrants.equals(readGroupGrants())
                        && initialGroupGrants.contains(requiredCreateGrant()),
                "The stable current Group-grant fixture changed");
        require(countCreationWalRows() == 1,
                "The catalog contains another online VANILLA creation state");
    }

    void requireCompatibleHostedRepository(String repositoryId, String directory)
            throws Exception {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId"))
                        && hostedDirectoryName.equals(directory),
                "The UUID-addressed hosted-storage input changed");
        requireOnlyOneHostedDirectory();
        requireHostedRepositoryShape();
        require(initialHosted.equals(readHostedPhysicalSnapshot()),
                "The compatible hosted repository changed before revocation");
    }

    void requireExactHostedRepositoryShape(String suffix, String head) throws Exception {
        require(".git".equals(suffix)
                        && "refs/heads/main".equals(head)
                        && hostedDirectoryName.equals(Base64.getUrlEncoder()
                                .withoutPadding()
                                .encodeToString(REPOSITORY_ID.toString()
                                        .getBytes(StandardCharsets.UTF_8)) + suffix),
                "The declared UUID-addressed directory derivation changed");
        require(!Files.isSymbolicLink(hostedRepository),
                "The hosted repository directory became a symbolic link");
        requireHostedRepositoryShape();
    }

    void requireProductionReconciliationConfiguration() throws Exception {
        Duration fixedDelay = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".fixed-delay", Duration.class);
        Duration maximum = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".maximum-cycle-duration", Duration.class);
        Integer maximumCandidates = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".maximum-candidates-per-cycle", Integer.class);
        Integer timingThreads = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".timing.thread-cap", Integer.class);
        Integer timingQueue = context.getEnvironment().getProperty(
                RECONCILIATION_PREFIX + ".timing.queue-cap", Integer.class);
        lifecycle = context.getBean(VanillaRepositoryStartupReconciliationLifecycle.class);
        require(FIXED_DELAY.equals(fixedDelay)
                        && MAXIMUM_CYCLE_DURATION.equals(maximum)
                        && positiveFinite(maximum)
                        && Integer.valueOf(1).equals(maximumCandidates)
                        && Integer.valueOf(1).equals(timingThreads)
                        && Integer.valueOf(1).equals(timingQueue)
                        && integerField(lifecycle, "maximumCandidatesPerCycle") == 1,
                "The production default/configured-one reconciliation mode changed");
    }

    void requireOneShotAcceptanceInterleavingDecorator() {
        require(probe.observedCompletionUseCase != null
                        && probe.realHostedReadiness != null
                        && interleavingArmed.get()
                        && !acceptanceInterleavingScheduler.isDisposed()
                        && withheldVerification.get() == null
                        && reemittedVerification.get() == null
                        && acceptanceGrantDeletions.get() == 0,
                "The one-shot hosted-readiness interleaving decorator was not armed");
    }

    void requireDelegatingAcceptanceObservers() {
        require(probe.observedCompletionUseCase != null
                        && probe.productionCompletionUseCase != null
                        && probe.realAuthorization != null
                        && probe.realIntent != null
                        && probe.realHostedReadiness != null
                        && probe.realCompletion != null
                        && probe.observedDiscoveryPort != null
                        && probe.realDiscoveryAdapter != null
                        && probe.observedCurrentQueries != null
                        && probe.realCurrentQueries != null,
                "Acceptance instrumentation did not delegate the production collaborators");
    }

    void captureAdmittedSnapshotS0() throws Exception {
        initialCreation = readCreationSnapshot();
        initialGroupGrants = readGroupGrants();
        initialLogical = readCatalogLogicalSnapshot();
        initialMainFile = Files.readAllBytes(catalogDatabase);
        initialHosted = readHostedPhysicalSnapshot();
        requireExactRecoverySnapshot(initialCreation);
        require(initialGroupGrants.contains(requiredCreateGrant())
                        && initialGroupGrants.contains(unrelatedReadGrant())
                        && initialGroupGrants.size() == 2
                        && countCreationWalRows() == 1,
                "S0 did not retain the exact grant-present recovery plan");
        requireOnlyOneHostedDirectory();
        requireHostedRepositoryShape();
        probe.recordingArmed.set(true);
        probe.installErrorObserver();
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
                "The context did not publish exactly one matching ready event");
    }

    void requireOneOuterSubscription() throws Exception {
        require(probe.awaitCycleStart(1, TIMEOUT),
                "Cycle 1 did not start within its acceptance bound");
        lifecycle = context.getBean(VanillaRepositoryStartupReconciliationLifecycle.class);
        require(context.getBeansOfType(VanillaRepositoryStartupReconciliationLifecycle.class)
                                .size()
                        == 1,
                "Bootstrap assembled another reconciliation lifecycle");
        Object active = atomicReferenceField(lifecycle, "activeSubscription").get();
        require(active instanceof Disposable,
                "Bootstrap did not retain its sole outer subscription");
        outerSubscription = (Disposable) active;
        require(probe.readyEvents.get() == 1
                        && probe.discoverySubscriptions.get() == 1
                        && probe.activeCycles.get() <= 1,
                "Readiness started another subscription or retained candidate");
    }

    void requireImmediateColdCycleOne() {
        MutableCycle cycle = probe.cycle(1);
        require(cycle.startNanos >= probe.readyNanos
                        && cycle.startNanos - probe.readyNanos < FIXED_DELAY.toNanos()
                        && cycle.discoverySubscriptions.get() == 1
                        && probe.maxInFlight.get() == 1,
                "Cycle 1 was not the immediate cold 0..1 readiness cycle");
    }

    void requireCycleOneDiscovery(String key) throws Exception {
        require(IDEMPOTENCY_KEY.equals(canonicalUuid(key, "idempotency key")),
                "The canonical reconciliation key changed");
        requireIndexedDiscovery();
        MutableCycle cycle = probe.cycle(1);
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (cycle.candidates.get() == 0 && System.nanoTime() < deadline) {
            new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
        }
        require(cycle.candidates.get() == 1
                        && cycle.candidateKeys.equals(List.of(IDEMPOTENCY_KEY)),
                "Cycle 1 did not freshly emit only the canonical key");
    }

    void requireCycleOneIntentAndFirstQuery(String principal, String group) throws Exception {
        require(PRINCIPAL_ID.equals(canonicalUuid(principal, "principal"))
                        && PARENT_GROUP_ID.equals(canonicalUuid(group, "stable parent")),
                "The declared first current-query input changed");
        awaitObservation(
                () -> probe.cycle(1).intentLoads.get() == 1
                        && !probe.currentQueries(1).isEmpty()
                        && !probe.cycle(1).authorizationCalls.isEmpty(),
                "Cycle 1 did not reach its first current authorization");
        MutableCycle cycle = probe.cycle(1);
        CurrentQueryObservation query = probe.currentQueries(1).getFirst();
        require(cycle.loadedIntent != null
                        && cycle.loadedIntent.idempotencyKey().equals(IDEMPOTENCY_KEY)
                        && cycle.loadedIntent.principalId().equals(PRINCIPAL_ID)
                        && cycle.loadedIntent.parentGroupId().value().equals(PARENT_GROUP_ID)
                        && cycle.loadedIntent.repositoryId().value().equals(REPOSITORY_ID)
                        && query.matches(
                                PRINCIPAL_ID,
                                PARENT_GROUP_ID,
                                RepositoryPermission.REPOSITORY_CREATE,
                                "findCurrentGroupPermission"),
                "Cycle 1 did not reload the exact intent and exact first current query");
    }

    void requireFirstQueryAllowsBeforeJgit() {
        MutableCycle cycle = probe.cycle(1);
        CurrentQueryObservation query = probe.currentQueries(1).getFirst();
        AuthorizationCall authorization = cycle.authorizationCalls.getFirst();
        require(query.positive
                        && authorization.matches(PRINCIPAL_ID, PARENT_GROUP_ID)
                        && authorization.capabilities().equals(Set.of(REQUIRED_CAPABILITY))
                        && cycle.before(Event.CURRENT_QUERY_RESOLVED, 1,
                                Event.AUTHORIZATION_RESOLVED, 1)
                        && cycle.before(Event.AUTHORIZATION_RESOLVED, 1,
                                Event.GIT_REQUESTED, 1),
                "The first exact current query did not allow before hosted readiness");
    }

    void requireUnderlyingRealJgitDelegate(String repositoryId) throws Exception {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId")),
                "The declared JGit RepositoryId changed");
        require(delegateCompleted.await(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                "The underlying real JGit delegate did not complete");
        throwIfInterleavingFailed();
        MutableCycle cycle = probe.cycle(1);
        require(cycle.gitInvocations.get() == 1
                        && cycle.gitInputs.equals(List.of(new RepositoryId(REPOSITORY_ID)))
                        && withheldVerification.get() != null
                        && withheldVerification.get().repositoryId().value().equals(REPOSITORY_ID)
                        && cycle.occurrence(Event.GIT_DELEGATE_NEXT, 1) < Integer.MAX_VALUE
                        && cycle.occurrence(Event.GIT_DELEGATE_COMPLETED, 1) < Integer.MAX_VALUE
                        && cycle.before(Event.GIT_DELEGATE_NEXT, 1,
                                Event.GIT_DELEGATE_COMPLETED, 1),
                "The real same-ID JGit delegate did not emit and complete exactly once");
        requireOnlyOneHostedDirectory();
        requireHostedRepositoryShape();
    }

    void requireDecoratorWithholdsVerification() {
        MutableCycle cycle = probe.cycle(1);
        require(withheldVerification.get() != null
                        && reemittedVerification.get() == null
                        && acceptanceGrantDeletions.get() == 0
                        && probe.currentQueries(1).size() == 1
                        && cycle.completionInvocations.get() == 0
                        && cycle.terminal.getCount() == 1L,
                "The decorator exposed the verification before the admitted deletion");
    }

    void requireJ1EqualsS0() {
        require(jgitLogical != null
                        && jgitMainFile != null
                        && jgitHosted != null
                        && initialLogical.equals(jgitLogical)
                        && MessageDigest.isEqual(initialMainFile, jgitMainFile)
                        && initialHosted.equals(jgitHosted),
                "J1 changed SQLite or hosted authority after read-only JGit verification");
    }

    void commitDeletionAfterJ1(DataTable table) throws Exception {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 1
                        && PRINCIPAL_ID.toString().equals(rows.getFirst().get("principal_id"))
                        && PARENT_GROUP_ID.toString().equals(rows.getFirst().get("group_id"))
                        && "REPOSITORY_CREATE".equals(rows.getFirst().get("permission"))
                        && delegateCompleted.getCount() == 0L
                        && reemittedVerification.get() == null
                        && probe.currentQueries(1).size() == 1,
                "The admitted post-JGit deletion tuple or ordering changed");
        Sinks.EmitResult emitted = deletionTrigger.tryEmitValue(new GrantMutationRequest(
                PRINCIPAL_ID,
                PARENT_GROUP_ID,
                RepositoryPermission.REPOSITORY_CREATE));
        require(emitted == Sinks.EmitResult.OK,
                "The one-shot deletion trigger was not accepted exactly once");
        require(deletionFinished.await(TIMEOUT.toMillis(), TimeUnit.MILLISECONDS),
                "The bounded acceptance deletion did not finish");
        throwIfInterleavingFailed();
    }

    void requireS1DiffersOnlyByDeletion() throws Exception {
        Set<String> grantTable = Set.of("current_group_permission_grant");
        require(revokedCreation != null
                        && revokedLogical != null
                        && revokedMainFile != null
                        && revokedHosted != null
                        && revokedCreation.equals(initialCreation)
                        && initialLogical.withoutTables(grantTable)
                                .equals(revokedLogical.withoutTables(grantTable))
                        && initialGroupGrants.size() == revokedGroupGrants.size() + 1
                        && !revokedGroupGrants.contains(requiredCreateGrant())
                        && revokedGroupGrants.contains(unrelatedReadGrant())
                        && initialGroupGrants.stream()
                                .filter(grant -> !grant.equals(requiredCreateGrant()))
                                .toList()
                                .equals(revokedGroupGrants)
                        && initialHosted.equals(revokedHosted)
                        && acceptanceGrantDeletions.get() == 1,
                "S1 changed authority beyond the exact current-grant deletion");
    }

    void requireUnchangedReemissionBeforeSecondQuery() throws Exception {
        awaitObservation(
                () -> reemittedVerification.get() != null
                        && probe.currentQueries(1).size() == 2,
                "The unchanged verification did not trigger the second fresh query");
        MutableCycle cycle = probe.cycle(1);
        require(reemittedVerification.get() == withheldVerification.get()
                        && cycle.before(Event.GIT_DELEGATE_COMPLETED, 1,
                                Event.SNAPSHOT_J1, 1)
                        && cycle.before(Event.SNAPSHOT_J1, 1,
                                Event.ACCEPTANCE_DELETE_COMMITTED, 1)
                        && cycle.before(Event.ACCEPTANCE_DELETE_COMMITTED, 1,
                                Event.SNAPSHOT_S1, 1)
                        && cycle.before(Event.SNAPSHOT_S1, 1,
                                Event.GIT_REEMITTED, 1)
                        && cycle.before(Event.GIT_REEMITTED, 1,
                                Event.CURRENT_QUERY_REQUESTED, 2),
                "The decorator altered or reordered the delegate verification");
    }

    void requireFreshSecondQueryDenies() throws Exception {
        require(probe.awaitCycleTerminal(1, TIMEOUT),
                "Cycle 1 did not terminate after the second authorization denial");
        List<CurrentQueryObservation> queries = probe.currentQueries(1);
        MutableCycle cycle = probe.cycle(1);
        require(queries.size() == 2
                        && queries.stream().allMatch(query -> query.matches(
                                PRINCIPAL_ID,
                                PARENT_GROUP_ID,
                                RepositoryPermission.REPOSITORY_CREATE,
                                "findCurrentGroupPermission"))
                        && queries.getFirst().positive
                        && !queries.get(1).positive
                        && cycle.authorizationCalls.size() == 2
                        && cycle.authorizationCalls.getFirst().capabilities()
                                .equals(Set.of(REQUIRED_CAPABILITY))
                        && cycle.authorizationCalls.get(1).capabilities().isEmpty()
                        && probe.typedDenialCount() == 1,
                "The distinct second current query did not observe the committed absence");
    }

    void requireNoCycleOneCompletion() {
        MutableCycle cycle = probe.cycle(1);
        require(cycle.discoverySubscriptions.get() == 1
                        && cycle.candidates.get() == 1
                        && cycle.completionDelegations.get() == 1
                        && cycle.intentLoads.get() == 1
                        && cycle.gitInvocations.get() == 1
                        && cycle.completionInvocations.get() == 0
                        && cycle.completionResults.get() == 0
                        && cycle.readyResults.get() == 0,
                "Cycle 1 reached SQLite completion or emitted READY");
    }

    void requireCycleOneSafeTerminal() {
        MutableCycle cycle = probe.cycle(1);
        require(cycle.sourceSignal == SourceSignal.ON_ERROR
                        && cycle.outcome == TerminalOutcome.FAILED_SAFELY
                        && cycle.terminal.getCount() == 0L
                        && cycle.terminalNanos > cycle.startNanos
                        && probe.logs.entries().size() >= 1
                        && FAILED_LOG.equals(probe.logs.entries().getFirst().message()),
                "Cycle 1 did not terminate onError with one FAILED_SAFELY outcome");
    }

    void requireSafeFailedOutput() {
        List<CycleLog> logs = probe.logs.entries();
        require(logs.size() >= 1
                        && FAILED_LOG.equals(logs.getFirst().message())
                        && Level.WARN.equals(logs.getFirst().level())
                        && !logs.getFirst().hasThrowable(),
                "The FAILED_SAFELY operational output changed");
        requireSafeLog(logs.getFirst());
    }

    void captureAndRequireS2EqualsS1() throws Exception {
        deniedLogical = readCatalogLogicalSnapshot();
        deniedMainFile = Files.readAllBytes(catalogDatabase);
        require(revokedCreation.equals(readCreationSnapshot())
                        && revokedLogical.equals(deniedLogical)
                        && revokedGroupGrants.equals(readGroupGrants())
                        && MessageDigest.isEqual(revokedMainFile, deniedMainFile),
                "S2 changed the deliberate-deletion SQLite state retained at S1");
    }

    void requireS1AndS2RetainedState(DataTable table) throws Exception {
        List<String> authorities = table.asMaps(String.class, String.class).stream()
                .map(row -> row.get("retained authority"))
                .toList();
        require(authorities.equals(List.of(
                        "Repository aggregate",
                        "stable sibling reservation",
                        "creator direct Repository grants",
                        "contract-version-1 creation WAL",
                        "current stable-parent creation grant",
                        "Group hierarchy and unrelated SQLite state"))
                        && revokedCreation.equals(readCreationSnapshot())
                        && revokedCreation.wal().blockedReason() == null
                        && revokedGroupGrants.equals(readGroupGrants()),
                "The declared S1/S2 preservation matrix or retained state changed");
    }

    void requireAllHostedSnapshotsExact() throws Exception {
        HostedPhysicalSnapshot current = readHostedPhysicalSnapshot();
        require(initialHosted.equals(jgitHosted)
                        && initialHosted.equals(revokedHosted)
                        && initialHosted.equals(current),
                "The complete hosted tree changed between S0, J1, S1, and S2");
    }

    void requireNoDenialSideEffect() throws Exception {
        require(revokedLogical.equals(deniedLogical)
                        && initialHosted.equals(readHostedPhysicalSnapshot())
                        && noObservabilityOrRecoveryTable()
                        && countCreationWalRows() == 1
                        && probe.cycle(1).gitInvocations.get() == 1
                        && probe.cycle(1).completionInvocations.get() == 0,
                "Second-precondition denial created a recovery, Git, legacy, governance, or compensation effect");
    }

    void requireOrdinaryDelayAfterCycleOne() throws Exception {
        MutableCycle cycle = probe.cycle(1);
        long elapsed = System.nanoTime() - cycle.terminalNanos;
        require(cycle.terminal.getCount() == 0L
                        && elapsed < FIXED_DELAY.toNanos()
                        && !probe.awaitCycleStart(2, Duration.ofMillis(100))
                        && probe.activeCycles.get() == 0
                        && probe.maxInFlight.get() == 1,
                "Denial triggered an immediate, overlapping, or special-delay retry");
        String lifecycleSource = Files.readString(projectRoot().resolve(
                "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/"
                        + "VanillaRepositoryStartupReconciliationLifecycle.java"));
        require(!lifecycleSource.contains("retryWhen")
                        && !lifecycleSource.contains("retryBackoff")
                        && !lifecycleSource.contains("schedulePeriodically"),
                "The lifecycle acquired retry, backoff, or fixed-rate behavior");
    }

    void restoreCurrentGroupGrantAndCaptureS3() throws Exception {
        require(probe.cycle(1).terminal.getCount() == 0L
                        && !probe.cycles.containsKey(2),
                "Grant restoration did not occur during the pending ordinary delay");
        context.getBean(SqliteNamespaceCatalogAdapter.class)
                .saveCurrentGroupPermissionGrant(new CurrentGroupPermissionGrantRow(
                        PRINCIPAL_ID.toString(),
                        GroupId.of(PARENT_GROUP_ID),
                        RepositoryPermission.REPOSITORY_CREATE))
                .block(TIMEOUT);
        acceptanceGrantRestorations.incrementAndGet();
        restorationCommitNanos = System.nanoTime();
        restoredLogical = readCatalogLogicalSnapshot();
    }

    void requireS3DiffersOnlyByRestoration() throws Exception {
        require(restoredLogical != null
                        && restoredLogical.equals(initialLogical)
                        && initialCreation.equals(readCreationSnapshot())
                        && readGroupGrants().equals(initialGroupGrants)
                        && initialHosted.equals(readHostedPhysicalSnapshot())
                        && acceptanceGrantRestorations.get() == 1,
                "S3 changed more than restoration of the exact current tuple");
    }

    void requireRestorationSuppliesNoRecoveryAuthority() {
        require(probe.cycleSequence.get() == 1
                        && restorationCommitNanos > probe.cycle(1).terminalNanos
                        && acceptanceGrantDeletions.get() == 1
                        && acceptanceGrantRestorations.get() == 1
                        && !probe.cycles.containsKey(2),
                "Grant restoration triggered or shortened production recovery");
    }

    void awaitCycleTwo() throws Exception {
        require(probe.awaitCycleTerminal(2, TIMEOUT),
                "Cycle 2 did not freshly run after restoration and the ordinary delay");
        require(probe.logs.awaitCount(2, TIMEOUT),
                "Cycle 2 produced no bounded terminal output");
    }

    void requireDelayedCycleTwo() {
        MutableCycle first = probe.cycle(1);
        MutableCycle second = probe.cycle(2);
        require(second.startNanos - first.terminalNanos >= FIXED_DELAY.toNanos()
                        && second.startNanos > restorationCommitNanos
                        && second.inFlightAtStart == 1
                        && probe.maxInFlight.get() == 1
                        && second.discoverySubscriptions.get() == 1,
                "Cycle 2 started early, overlapped, or reused the first source");
    }

    void requireCycleTwoRediscoveryAndIntent() {
        MutableCycle cycle = probe.cycle(2);
        require(cycle.candidates.get() == 1
                        && cycle.candidateKeys.equals(List.of(IDEMPOTENCY_KEY))
                        && cycle.completionDelegations.get() == 1
                        && cycle.intentLoads.get() == 1
                        && cycle.loadedIntent != null
                        && cycle.loadedIntent.idempotencyKey().equals(IDEMPOTENCY_KEY)
                        && cycle.loadedIntent.repositoryId().value().equals(REPOSITORY_ID)
                        && probe.discoverySubscriptions.get() == 2,
                "Cycle 2 retained a candidate or intent instead of freshly reloading the key");
    }

    void requireCycleTwoCurrentAuthorization() {
        MutableCycle cycle = probe.cycle(2);
        List<CurrentQueryObservation> queries = probe.currentQueries(2);
        require(queries.size() == 2
                        && queries.stream().allMatch(query -> query.matches(
                                PRINCIPAL_ID,
                                PARENT_GROUP_ID,
                                RepositoryPermission.REPOSITORY_CREATE,
                                "findCurrentGroupPermission") && query.positive)
                        && cycle.authorizationCalls.size() == 2
                        && cycle.authorizationCalls.stream()
                                .allMatch(call -> call.matches(PRINCIPAL_ID, PARENT_GROUP_ID)
                                        && call.capabilities().equals(
                                                Set.of(REQUIRED_CAPABILITY)))
                        && cycle.before(Event.AUTHORIZATION_RESOLVED, 1,
                                Event.GIT_REQUESTED, 1)
                        && cycle.before(Event.GIT_DELEGATE_COMPLETED, 1,
                                Event.AUTHORIZATION_REQUESTED, 2)
                        && cycle.before(Event.AUTHORIZATION_RESOLVED, 2,
                                Event.COMPLETION_REQUESTED, 1),
                "Cycle 2 did not perform two fresh positive current authorizations");
    }

    void requireUnarmedDecoratorAndSecondJgit(String repositoryId) throws Exception {
        require(REPOSITORY_ID.equals(canonicalUuid(repositoryId, "RepositoryId")),
                "The cycle-2 JGit RepositoryId changed");
        MutableCycle cycle = probe.cycle(2);
        require(!interleavingArmed.get()
                        && acceptanceGrantDeletions.get() == 1
                        && cycle.gitInvocations.get() == 1
                        && cycle.gitInputs.equals(List.of(new RepositoryId(REPOSITORY_ID)))
                        && cycle.occurrence(Event.GIT_DELEGATE_NEXT, 1) < Integer.MAX_VALUE
                        && cycle.occurrence(Event.GIT_DELEGATE_COMPLETED, 1) < Integer.MAX_VALUE
                        && initialHosted.equals(readHostedPhysicalSnapshot()),
                "The unarmed decorator did not delegate cycle-2 JGit unchanged");
        requireOnlyOneHostedDirectory();
        requireHostedRepositoryShape();
    }

    void requireAtomicCompletion(DataTable table) throws Exception {
        List<String> records = table.asMaps(String.class, String.class).stream()
                .map(row -> row.get("durable record"))
                .toList();
        require(records.equals(List.of("Repository aggregate", "creation WAL")),
                "The declared atomic completion matrix changed");
        readyCreation = readCreationSnapshot();
        require(initialCreation.aggregate().sameImmutableFacts(readyCreation.aggregate())
                        && "READY".equals(readyCreation.aggregate().repositoryState())
                        && initialCreation.reservation().equals(readyCreation.reservation())
                        && initialCreation.grants().equals(readyCreation.grants())
                        && initialCreation.wal().sameFrozenFacts(readyCreation.wal())
                        && "COMPLETED".equals(readyCreation.wal().status())
                        && "READY".equals(readyCreation.wal().resultRepositoryState())
                        && readyCreation.wal().revision() == 2L
                        && readyCreation.wal().blockedReason() == null,
                "Cycle 2 did not atomically advance only aggregate and WAL state");
    }

    void requirePostCommitReadyResult() {
        MutableCycle cycle = probe.cycle(2);
        OnlineVanillaRepositoryCompletionPort.Result result = cycle.completionResult;
        require(Boolean.FALSE.equals(cycle.readyVisibleBeforeCompletion)
                        && Boolean.TRUE.equals(cycle.readyVisibleAtResult)
                        && cycle.completionInvocations.get() == 1
                        && cycle.completionResults.get() == 1
                        && cycle.readyResults.get() == 1
                        && result != null
                        && result.repository().id().value().equals(REPOSITORY_ID)
                        && result.repository().parentId().value().equals(PARENT_GROUP_ID)
                        && result.repository().name().value().equals(REPOSITORY_NAME)
                        && "VANILLA".equals(result.repository().kind().name())
                        && "READY".equals(result.repository().state().name())
                        && CANONICAL_ROUTE.equals(result.canonicalRoute())
                        && cycle.outcome == TerminalOutcome.READY,
                "Cycle 2 did not emit exactly one exact post-commit READY result");
    }

    void captureAndRequireS4CompletionDelta() throws Exception {
        readyLogical = readCatalogLogicalSnapshot();
        readyMainFile = Files.readAllBytes(catalogDatabase);
        readyHosted = readHostedPhysicalSnapshot();
        require(readyCreation.equals(readCreationSnapshot())
                        && readyLogical.withoutTables(COMPLETION_MUTABLE_TABLES)
                                .equals(restoredLogical.withoutTables(COMPLETION_MUTABLE_TABLES))
                        && readGroupGrants().equals(initialGroupGrants)
                        && readyHosted.equals(initialHosted),
                "S4 changed authority beyond aggregate and WAL completion");
    }

    void awaitCycleThree() throws Exception {
        require(probe.awaitCycleTerminal(3, TIMEOUT)
                        && probe.logs.awaitCount(3, TIMEOUT),
                "Cycle 3 did not run after cycle 2 terminal plus the ordinary delay");
    }

    void requireEmptyCycleThree() {
        MutableCycle second = probe.cycle(2);
        MutableCycle third = probe.cycle(3);
        require(third.startNanos - second.terminalNanos >= FIXED_DELAY.toNanos()
                        && third.discoverySubscriptions.get() == 1
                        && third.candidates.get() == 0
                        && third.completionDelegations.get() == 0
                        && third.intentLoads.get() == 0
                        && third.authorizationCalls.isEmpty()
                        && probe.currentQueries(3).isEmpty()
                        && third.gitInvocations.get() == 0
                        && third.completionInvocations.get() == 0
                        && third.readyResults.get() == 0
                        && third.outcome == TerminalOutcome.EMPTY,
                "Cycle 3 was not a fresh empty cycle");
    }

    void requireS5EqualsS4() throws Exception {
        require(readyCreation.equals(readCreationSnapshot())
                        && readyLogical.equals(readCatalogLogicalSnapshot())
                        && MessageDigest.isEqual(readyMainFile, Files.readAllBytes(catalogDatabase))
                        && readyHosted.equals(readHostedPhysicalSnapshot()),
                "S5 changed the completed SQLite or hosted state retained at S4");
    }

    void closeContextDuringDelay() throws Exception {
        require(probe.cycle(3).terminal.getCount() == 0L
                        && !probe.cycles.containsKey(4),
                "The context was not in the delay following cycle 3");
        lifecycleScheduler = schedulerField(lifecycle, "lifecycleScheduler");
        outerSubscription = (Disposable) atomicReferenceField(
                        lifecycle, "activeSubscription")
                .get();
        cyclesAtClose = probe.cycleSequence.get();
        logsAtClose = probe.logs.entries().size();
        context.close();
        acceptanceInterleavingScheduler.dispose();
        contextClosed = true;
        require(!context.isActive(), "The production context remained active after close");
        if (startupThread != null) {
            startupThread.join(TIMEOUT.toMillis());
        }
    }

    void requireCycleFourPrevented() throws Exception {
        boolean fourthStarted = probe.awaitCycleStart(
                4, FIXED_DELAY.plusMillis(350));
        require(contextClosed
                        && !fourthStarted
                        && probe.cycleSequence.get() == cyclesAtClose
                        && probe.logs.entries().size() == logsAtClose
                        && lifecycleScheduler != null
                        && lifecycleScheduler.isDisposed()
                        && outerSubscription != null
                        && outerSubscription.isDisposed()
                        && atomicReferenceField(lifecycle, "activeSubscription").get() == null,
                "Context close did not prevent cycle 4 and dispose the sole timer subscription");
    }

    void requireExactTotals(DataTable table) {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 10
                        && rows.stream().map(row -> row.get("observed fact")).toList().equals(
                                List.of(
                                        "fresh indexed lookup subscriptions",
                                        "completion delegations and exact intent loads",
                                        "fresh current stable-parent point queries",
                                        "real UUID-only JGit verifications",
                                        "acceptance-only current-grant writes",
                                        "real SQLite completion transactions",
                                        "committed and emitted READY results",
                                        "sanitized scheduled outcomes",
                                        "outer recurring subscriptions",
                                        "maximum reconciliations in flight")),
                "The declared cycle-total table changed");
        requireCycleTotals(1, 1, 1, 1, 2, 1, 0, 0, TerminalOutcome.FAILED_SAFELY);
        requireCycleTotals(2, 1, 1, 1, 2, 1, 1, 1, TerminalOutcome.READY);
        requireCycleTotals(3, 1, 0, 0, 0, 0, 0, 0, TerminalOutcome.EMPTY);
        List<Boolean> querySequence = probe.currentQueries.stream()
                .map(query -> query.positive)
                .toList();
        require(probe.discoverySubscriptions.get() == 3
                        && probe.currentQueries.size() == 4
                        && querySequence.equals(List.of(true, false, true, true))
                        && probe.cycles.values().stream()
                                .mapToInt(cycle -> cycle.gitInvocations.get()).sum() == 2
                        && acceptanceGrantDeletions.get() == 1
                        && acceptanceGrantRestorations.get() == 1
                        && probe.maxInFlight.get() == 1
                        && probe.readyEvents.get() == 1
                        && probe.logs.entries().size() == 3,
                "The exact global three-cycle totals or ordering changed");
    }

    void requireFinalAuthorityState() throws Exception {
        require(readyCreation.equals(readCreationSnapshot())
                        && readGroupGrants().equals(initialGroupGrants)
                        && readyHosted.equals(readHostedPhysicalSnapshot())
                        && readyLogical.equals(readCatalogLogicalSnapshot())
                        && countCreationWalRows() == 1,
                "Final completion changed identity, immutable facts, grants, or hosted bytes");
    }

    void requireNoDuplicateOrExcludedEffect() throws Exception {
        CatalogLogicalSnapshot finalLogical = readCatalogLogicalSnapshot();
        CreationSnapshot finalCreation = readCreationSnapshot();
        require(beginResult != null
                        && initialCreation.aggregate().sameImmutableFacts(finalCreation.aggregate())
                        && initialCreation.reservation().equals(finalCreation.reservation())
                        && initialCreation.grants().equals(finalCreation.grants())
                        && initialCreation.wal().sameFrozenFacts(finalCreation.wal())
                        && probe.cycles.values().stream()
                                .mapToInt(cycle -> cycle.completionInvocations.get()).sum() == 1
                        && probe.cycles.values().stream()
                                .mapToInt(cycle -> cycle.gitInvocations.get()).sum() == 2
                        && finalLogical.withoutTables(COMPLETION_MUTABLE_TABLES).equals(
                                initialLogical.withoutTables(COMPLETION_MUTABLE_TABLES))
                        && readGroupGrants().equals(initialGroupGrants)
                        && readLegacyAndGovernanceRows().isEmpty()
                        && noObservabilityOrRecoveryTable(),
                "Scheduled reconciliation repeated creation or introduced an excluded effect");
    }

    void requireReactiveBoundaries() throws Exception {
        require(probe.cycleSequence.get() == 3
                        && probe.discoverySubscriptions.get() == 3
                        && probe.maxInFlight.get() == 1
                        && probe.activeCycles.get() == 0
                        && probe.cycles.values().stream().allMatch(cycle ->
                                cycle.candidates.get() <= 1 && cycle.readyResults.get() <= 1),
                "Reconciliation exceeded Mono 0..1 cardinality or overlapped");
        Path root = projectRoot();
        String reconcilerSource = Files.readString(root.resolve(
                "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/"
                        + "namespace/catalog/application/VanillaRepositoryStartupReconciler.java"));
        String completionSource = Files.readString(root.resolve(
                "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/"
                        + "namespace/catalog/application/OnlineVanillaRepositoryCompletionUseCase.java"));
        for (String source : List.of(reconcilerSource, completionSource)) {
            require(Stream.of(".block(", ".blockLast(", ".subscribe(", ".collectList(")
                            .noneMatch(source::contains),
                    "Production application code acquired blocking, subscribing, or collection");
        }
    }

    void requireBlockingIsolation() throws Exception {
        List<String> blockingThreads = new ArrayList<>();
        probe.cycles.values().forEach(cycle -> {
            addIfPresent(blockingThreads, cycle.candidateThread);
            addIfPresent(blockingThreads, cycle.intentThread);
            addIfPresent(blockingThreads, cycle.gitThread);
            addIfPresent(blockingThreads, cycle.completionThread);
        });
        probe.currentQueries.stream().forEach(query -> addIfPresent(
                blockingThreads, query.completionThread));
        require(blockingThreads.stream()
                        .noneMatch(thread -> thread.contains(
                                "vanilla-repository-reconciliation-timer"))
                        && blockingThreads.stream().anyMatch(
                                thread -> thread.contains("sqlite"))
                        && lifecycleScheduler.isDisposed()
                        && acceptanceInterleavingScheduler.isDisposed()
                        && deletionThread != null
                        && deletionThread.contains("req-repo-013-acceptance-interleaving"),
                "Blocking work crossed the production timing or acceptance interleaving boundary");
        String lifecycleSource = Files.readString(projectRoot().resolve(
                "bootstrap-application/src/main/java/works/magrathea/git/bootstrap/"
                        + "VanillaRepositoryStartupReconciliationLifecycle.java"));
        require(lifecycleSource.contains(".subscribe(")
                        && !Files.readString(projectRoot().resolve(
                                "namespace-catalog-reactive-application/src/main/java/"
                                        + "works/magrathea/git/namespace/catalog/application/"
                                        + "VanillaRepositoryStartupReconciler.java"))
                                .contains(".subscribe("),
                "Bootstrap is not the sole subscription boundary");
    }

    void requireReactiveAcceptanceDecorator() throws Exception {
        String source = Files.readString(projectRoot().resolve(
                "acceptance-tests/src/test/java/works/magrathea/git/reqrepo013/acceptance/"
                        + "SecondAuthorizationRevocationReconciliationHarness.java"));
        int start = source.indexOf(
                "        private Mono<OnlineVanillaHostedRepositoryReadinessPort.Verification>\n"
                        + "                decorateHostedReadiness(");
        int end = start < 0 ? -1 : source.indexOf(
                "        private OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase(",
                start);
        require(start >= 0
                        && end > start
                        && Stream.of(".subscribe(", ".block(", "Thread.sleep", "new Verification(")
                                .noneMatch(source.substring(start, end)::contains)
                        && withheldVerification.get() == reemittedVerification.get()
                        && acceptanceGrantDeletions.get() == 1
                        && acceptanceGrantRestorations.get() == 1,
                "The acceptance decorator blocked, subscribed, raced, or fabricated verification");
    }

    void requireAllOutputBounded() throws Exception {
        List<CycleLog> logs = probe.logs.entries();
        require(logs.size() == 3
                        && FAILED_LOG.equals(logs.get(0).message())
                        && READY_LOG.equals(logs.get(1).message())
                        && EMPTY_LOG.equals(logs.get(2).message())
                        && Level.WARN.equals(logs.get(0).level())
                        && Level.INFO.equals(logs.get(1).level())
                        && Level.INFO.equals(logs.get(2).level())
                        && logs.stream().noneMatch(CycleLog::hasThrowable),
                "The bounded FAILED_SAFELY, READY, and EMPTY output changed");
        logs.forEach(this::requireSafeLog);
        require(noObservabilityOrRecoveryTable(),
                "Acceptance observations became product recovery persistence");
    }

    void requireStatusPreconditions(DataTable table) throws Exception {
        List<Map<String, String>> rows = table.asMaps(String.class, String.class);
        require(rows.size() == 6
                        && rows.stream().map(row -> row.get("order")).toList().equals(
                                List.of("1", "2", "3", "4", "5", "6"))
                        && rows.stream().allMatch(row -> {
                            String precondition = row.get("mandatory precondition");
                            return precondition != null && !precondition.isBlank();
                        }),
                "The ordered REQ-REPO-013 evidence preconditions changed");
        Path root = projectRoot();
        byte[] baseline = gitBlob(root, BASELINE_DOCUMENT_COMMIT, BASELINE_PATH);
        String feature = Files.readString(root.resolve(FEATURE_PATH), StandardCharsets.UTF_8);
        require(BASELINE_SHA256.equals(sha256(baseline)),
                "The immutable REQ-REPO-013 promotion-evidence document changed");
        String scenarioBlock = extractRequirementScenarioBlock(feature);
        require(isPromotedScenarioBlock(scenarioBlock),
                "The sealed REQ-REPO-013 promoted tag, scoped block, or 59-step scenario changed");
        requireScopedBlockExtractionChecks(feature, scenarioBlock);
    }

    void requireAuthoringIsNotRuntimeEvidence() {
        require(probe.cycleSequence.get() == 3
                        && probe.typedDenialCount() == 1
                        && probe.currentQueries.size() == 4
                        && probe.logs.entries().size() == 3,
                "Parser, inventory, or dry-run evidence replaced the production execution");
    }

    void requireFirstAuthorizationBoundaryExcluded() {
        require(probe.typedDenialCount() == 1
                        && probe.currentQueries(1).size() == 2
                        && probe.currentQueries(1).getFirst().positive
                        && !probe.currentQueries(1).get(1).positive
                        && probe.currentQueries(2).size() == 2
                        && probe.currentQueries.stream().allMatch(query ->
                                "findCurrentGroupPermission".equals(query.method)),
                "The execution crossed into first-check denial or another grant-policy variant");
    }

    void requireMismatchAndFailureMatrixExcluded() throws Exception {
        require(probe.cycles.size() == 3
                        && countCreationWalRows() == 1
                        && initialCreation.aggregate().sameImmutableFacts(
                                readCreationSnapshot().aggregate())
                        && initialCreation.wal().sameFrozenFacts(readCreationSnapshot().wal())
                        && acceptanceGrantDeletions.get() == 1
                        && acceptanceGrantRestorations.get() == 1,
                "The execution widened into mismatch, corruption, or storage-failure behavior");
    }

    void requireBroaderScopeExcluded() {
        require(contextClosed
                        && probe.cycles.size() == 3
                        && probe.maxInFlight.get() == 1
                        && initialDescendantPids.equals(ProcessHandle.current()
                                .descendants()
                                .map(ProcessHandle::pid)
                                .collect(java.util.stream.Collectors.toUnmodifiableSet())),
                "The slice expanded into batch, process, deployment, public, or release behavior");
    }

    void requireNoUnauthorizedProductionHook() throws Exception {
        String completionSource = Files.readString(projectRoot().resolve(
                "namespace-catalog-reactive-application/src/main/java/works/magrathea/git/"
                        + "namespace/catalog/application/OnlineVanillaRepositoryCompletionUseCase.java"));
        require(countOccurrences(completionSource, "authorize(intent)") == 2
                        && !completionSource.contains("REQ-REPO-013")
                        && noObservabilityOrRecoveryTable(),
                "REQ-REPO-013 introduced a production hook, state, or persistence mechanism");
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
        acceptanceInterleavingScheduler.dispose();
        probe.removeErrorObserver();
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

    private void registerAcceptanceObservers(GenericApplicationContext generic) {
        generic.registerBean(
                "reqRepo013DeterministicBeginAdapter",
                SqliteOnlineVanillaRepositoryCreationBeginTransaction.class,
                () -> new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                        jdbcUrl, THREAD_CAP, QUEUE_CAP, () -> REPOSITORY_ID),
                definition -> {
                    definition.setPrimary(true);
                    definition.setDestroyMethodName("close");
                });
        probe.registerCurrentQueryObserver(generic);
        generic.registerBean(
                "reqRepo013ObservedCompletionUseCase",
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
            catalog.saveCurrentGroupPermissionGrant(new CurrentGroupPermissionGrantRow(
                            UNRELATED_PRINCIPAL_ID.toString(),
                            GroupId.of(ROOT_GROUP_ID),
                            RepositoryPermission.REPOSITORY_READ))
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
            initialCreation = readCreationSnapshot();
            requireExactRecoverySnapshot(initialCreation);
            initialGroupGrants = readGroupGrants();
            initialLogical = readCatalogLogicalSnapshot();
            requireOnlyOneHostedDirectory();
            requireHostedRepositoryShape();
            initialHosted = readHostedPhysicalSnapshot();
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
                Map.entry(RECONCILIATION_PREFIX + ".maximum-cycle-duration", "10s"),
                Map.entry(RECONCILIATION_PREFIX + ".maximum-candidates-per-cycle", "1"),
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
                    "The LOCAL installation repository changed its administrator");
        }
        InstallationSigningKeyStore signingKeys = new InstallationSigningKeyStore(dataDirectory);
        require(!signingKeys.material().kid().isBlank(),
                "The LOCAL installation signing key is unavailable");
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
                require(legacy.executeUpdate() == 1, "Cannot seed the legacy root Group");
                legacy.setString(1, "engineering/recovery");
                legacy.setString(2, "engineering");
                require(legacy.executeUpdate() == 1, "Cannot seed the legacy parent Group");

                stable.setString(1, ROOT_GROUP_ID.toString());
                stable.setString(2, "engineering");
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, "engineering");
                require(stable.executeUpdate() == 1, "Cannot seed the stable root Group");
                stable.setString(1, PARENT_GROUP_ID.toString());
                stable.setString(2, "recovery");
                stable.setString(3, ROOT_GROUP_ID.toString());
                stable.setString(4, ROOT_GROUP_ID.toString());
                stable.setString(5, "engineering/recovery");
                require(stable.executeUpdate() == 1, "Cannot seed the stable parent Group");

                reservation.setString(1, ROOT_GROUP_ID.toString());
                reservation.setString(2, "recovery");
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
        List<RepositoryGrantSnapshot> grants = new ArrayList<>();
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
                        grants.add(new RepositoryGrantSnapshot(
                                result.getString(1), result.getString(2)));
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
                                new RepositoryGrantSnapshot(
                                        PRINCIPAL_ID.toString(), "REPOSITORY_READ"),
                                new RepositoryGrantSnapshot(
                                        PRINCIPAL_ID.toString(), "REPOSITORY_PUSH")))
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

    private List<GroupGrantSnapshot> readGroupGrants() throws SQLException {
        List<GroupGrantSnapshot> rows = new ArrayList<>();
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT principal_id, group_id, permission
                        FROM current_group_permission_grant
                        ORDER BY principal_id, group_id, permission
                        """)) {
            while (result.next()) {
                rows.add(new GroupGrantSnapshot(
                        result.getString(1), result.getString(2), result.getString(3)));
            }
        }
        return List.copyOf(rows);
    }

    private GroupGrantSnapshot requiredCreateGrant() {
        return new GroupGrantSnapshot(
                PRINCIPAL_ID.toString(),
                PARENT_GROUP_ID.toString(),
                RepositoryPermission.REPOSITORY_CREATE.name());
    }

    private GroupGrantSnapshot unrelatedReadGrant() {
        return new GroupGrantSnapshot(
                UNRELATED_PRINCIPAL_ID.toString(),
                ROOT_GROUP_ID.toString(),
                RepositoryPermission.REPOSITORY_READ.name());
    }

    private CatalogLogicalSnapshot readCatalogLogicalSnapshot() throws SQLException {
        List<String> schema = new ArrayList<>();
        Map<String, List<String>> tables = new TreeMap<>();
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT type, name, tbl_name, sql
                        FROM sqlite_master
                        WHERE name NOT LIKE 'sqlite_%'
                        ORDER BY type, name
                        """)) {
            List<String> tableNames = new ArrayList<>();
            while (result.next()) {
                String type = result.getString(1);
                String name = result.getString(2);
                schema.add(encodeValues(
                        type, name, result.getString(3), result.getString(4)));
                if ("table".equals(type)) {
                    tableNames.add(name);
                }
            }
            for (String table : tableNames) {
                List<String> rows = new ArrayList<>();
                try (Statement rowStatement = connection.createStatement();
                        ResultSet rowResult = rowStatement.executeQuery(
                                "SELECT * FROM \"" + table.replace("\"", "\"\"") + "\"")) {
                    ResultSetMetaData metadata = rowResult.getMetaData();
                    while (rowResult.next()) {
                        List<Object> values = new ArrayList<>();
                        for (int column = 1; column <= metadata.getColumnCount(); column++) {
                            Object value = rowResult.getObject(column);
                            values.add(value instanceof byte[] bytes
                                    ? "bytes:" + HexFormat.of().formatHex(bytes)
                                    : value);
                        }
                        rows.add(encodeValues(values.toArray()));
                    }
                }
                rows.sort(String::compareTo);
                tables.put(table, List.copyOf(rows));
            }
        }
        return new CatalogLogicalSnapshot(List.copyOf(schema), Map.copyOf(tables));
    }

    private List<String> readLegacyAndGovernanceRows() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection connection = open()) {
            appendRows(connection, rows, "catalog_repository", """
                    SELECT repository_id, group_path, name, canonical_path
                    FROM catalog_repository ORDER BY repository_id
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
        return List.copyOf(rows);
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
                    "Hosted storage contains a duplicate or alternate directory");
        }
    }

    private OnlineVanillaHostedRepositoryReadinessPort.Verification captureJ1AfterDelegate(
            OnlineVanillaHostedRepositoryReadinessPort.Verification verification,
            MutableCycle cycle) throws Exception {
        try {
            require(verification != null
                            && verification.repositoryId().value().equals(REPOSITORY_ID),
                    "The real JGit delegate emitted no exact verification");
            jgitLogical = readCatalogLogicalSnapshot();
            jgitMainFile = Files.readAllBytes(catalogDatabase);
            jgitHosted = readHostedPhysicalSnapshot();
            cycle.add(Event.SNAPSHOT_J1);
            return verification;
        } catch (Exception | AssertionError failure) {
            interleavingFailure.compareAndSet(null, failure);
            throw failure;
        } finally {
            delegateCompleted.countDown();
        }
    }

    private OnlineVanillaHostedRepositoryReadinessPort.Verification
            commitDeletionAndCaptureS1(
                    GrantMutationRequest request,
                    OnlineVanillaHostedRepositoryReadinessPort.Verification verification,
                    MutableCycle cycle) throws Exception {
        try {
            require(request.matches(
                            PRINCIPAL_ID,
                            PARENT_GROUP_ID,
                            RepositoryPermission.REPOSITORY_CREATE),
                    "The decorator received a different grant mutation request");
            deletionThread = Thread.currentThread().getName();
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try {
                    try (PreparedStatement statement = connection.prepareStatement("""
                            DELETE FROM current_group_permission_grant
                            WHERE principal_id = ? AND group_id = ? AND permission = ?
                            """)) {
                        statement.setString(1, PRINCIPAL_ID.toString());
                        statement.setString(2, PARENT_GROUP_ID.toString());
                        statement.setString(
                                3, RepositoryPermission.REPOSITORY_CREATE.name());
                        require(statement.executeUpdate() == 1,
                                "The exact current stable-parent grant was not deleted once");
                    }
                    connection.commit();
                } catch (SQLException | RuntimeException | AssertionError failure) {
                    try {
                        connection.rollback();
                    } catch (SQLException rollbackFailure) {
                        failure.addSuppressed(rollbackFailure);
                    }
                    throw failure;
                }
            }
            acceptanceGrantDeletions.incrementAndGet();
            cycle.add(Event.ACCEPTANCE_DELETE_COMMITTED);
            revokedCreation = readCreationSnapshot();
            revokedGroupGrants = readGroupGrants();
            revokedLogical = readCatalogLogicalSnapshot();
            revokedMainFile = Files.readAllBytes(catalogDatabase);
            revokedHosted = readHostedPhysicalSnapshot();
            cycle.add(Event.SNAPSHOT_S1);
            return verification;
        } catch (Exception | AssertionError failure) {
            interleavingFailure.compareAndSet(null, failure);
            throw failure;
        } finally {
            deletionFinished.countDown();
        }
    }

    private void awaitObservation(BooleanSupplier condition, String failureMessage)
            throws InterruptedException {
        long deadline = System.nanoTime() + TIMEOUT.toNanos();
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) {
            new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
        }
        require(condition.getAsBoolean(), failureMessage);
    }

    private void throwIfInterleavingFailed() {
        Throwable failure = interleavingFailure.get();
        if (failure != null) {
            throw new AssertionError("TEST_HARNESS_INTERLEAVING_FAILURE", failure);
        }
    }

    private static int countOccurrences(String source, String expected) {
        int count = 0;
        int cursor = 0;
        while ((cursor = source.indexOf(expected, cursor)) >= 0) {
            count++;
            cursor += expected.length();
        }
        return count;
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

    private int countCreationWalRows() throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(
                        "SELECT COUNT(*) FROM vanilla_repository_creation_wal")) {
            require(result.next(), "The creation-WAL count is absent");
            return result.getInt(1);
        }
    }

    private void requireIndexedDiscovery() throws Exception {
        Class<?> adapterType = requiredClass(DISCOVERY_ADAPTER_CLASS);
        Field sqlField = adapterType.getDeclaredField("PENDING_CANDIDATE_SQL");
        sqlField.setAccessible(true);
        String sql = (String) sqlField.get(null);
        String normalized = normalizeSql(sql);
        require(normalized.contains(
                        "FROM VANILLA_REPOSITORY_CREATION_WAL INDEXED BY VANILLA_REPOSITORY_CREATION_RECONCILIATION")
                        && normalized.contains(
                                "ORDER BY REPOSITORY_ID ASC, IDEMPOTENCY_KEY ASC")
                        && normalized.endsWith("LIMIT 1")
                        && explainQueryUsesReconciliationIndex(sql),
                "Production discovery is not indexed, deterministic, and LIMIT 1");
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

    private boolean noObservabilityOrRecoveryTable() throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT name FROM sqlite_master
                        WHERE type = 'table' ORDER BY name
                        """)) {
            while (result.next()) {
                String name = result.getString(1).toLowerCase(Locale.ROOT);
                if (name.contains("denial")
                        || name.contains("retry")
                        || name.contains("reconciliation_cycle")
                        || name.contains("outbox")
                        || name.contains("audit")
                        || name.contains("queue")) {
                    return false;
                }
            }
            return true;
        }
    }

    private void requireCycleTotals(
            int number,
            int lookups,
            int delegations,
            int intentLoads,
            int currentQueries,
            int git,
            int completion,
            int ready,
            TerminalOutcome outcome) {
        MutableCycle cycle = probe.cycle(number);
        require(cycle.discoverySubscriptions.get() == lookups
                        && cycle.completionDelegations.get() == delegations
                        && cycle.intentLoads.get() == intentLoads
                        && probe.currentQueries(number).size() == currentQueries
                        && cycle.gitInvocations.get() == git
                        && cycle.completionInvocations.get() == completion
                        && cycle.readyResults.get() == ready
                        && cycle.outcome == outcome,
                "Cycle " + number + " totals changed");
    }

    private void requireSafeLog(CycleLog log) {
        String message = log.message();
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
                "REPOSITORY_CREATE",
                "permission_scope",
                "SELECT ",
                "JDBC",
                "credential",
                "exception",
                "scheduler");
        require(forbidden.stream().noneMatch(message::contains),
                "Operational output exposed private reconciliation detail");
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
        }
        return connection;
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

    private static <T> T fieldValue(Object target, String name, Class<T> type) {
        try {
            Field field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return type.cast(field.get(target));
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect production collaborator " + name, failure);
        }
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
        try {
            return Class.forName(className);
        } catch (ClassNotFoundException failure) {
            throw new AssertionError("Required production type is absent: " + className, failure);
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

    private static void requireScopedBlockExtractionChecks(
            String feature, String scenarioBlock) {
        int blockStart = feature.indexOf(scenarioBlock);
        require(blockStart >= 0
                        && feature.indexOf(scenarioBlock, blockStart + scenarioBlock.length()) < 0,
                "The canonical REQ-REPO-013 scoped block is absent or ambiguous");
        int boundaryStart = blockStart + scenarioBlock.length();
        require(boundaryStart < feature.length()
                        && boundaryStart > blockStart
                        && feature.charAt(boundaryStart - 1) == '\n',
                "The canonical next requirement boundary is absent");
        int boundaryLineEnd = feature.indexOf('\n', boundaryStart);
        int boundaryContentEnd = boundaryLineEnd < 0 ? feature.length() : boundaryLineEnd;
        int afterBoundaryLine = boundaryLineEnd < 0 ? feature.length() : boundaryLineEnd + 1;
        String boundaryLine = feature.substring(boundaryStart, boundaryContentEnd).trim();
        List<String> boundaryTags = boundaryLine.isEmpty()
                ? List.of()
                : List.of(boundaryLine.split("\\s+"));
        require(isRequirementTagLine(boundaryTags)
                        && !boundaryTags.contains(REQUIREMENT_TAG),
                "The canonical next requirement tag line is malformed or duplicated");

        int tagLineEnd = scenarioBlock.indexOf('\n');
        require(tagLineEnd >= 0,
                "The canonical REQ-REPO-013 tag line has no content boundary");
        String currentRequirementTagLine = scenarioBlock.substring(0, tagLineEnd + 1);
        require(PROMOTED_REQUIREMENT_TAG_LINE.equals(currentRequirementTagLine),
                "The canonical REQ-REPO-013 promoted tag line changed");
        String scenarioContent = scenarioBlock.substring(tagLineEnd + 1);
        String downgradedRequirementTagLine = PROMOTED_REQUIREMENT_TAG_LINE.replace(
                "@implemented-and-validated", "@not-implemented");
        String downgraded = replaceExactlyOnce(
                feature, currentRequirementTagLine, downgradedRequirementTagLine);
        String downgradedScenarioBlock = extractRequirementScenarioBlock(downgraded);
        String downgradedScenarioBlockSha256 =
                sha256(downgradedScenarioBlock.getBytes(StandardCharsets.UTF_8));
        require(downgradedScenarioBlock.startsWith(downgradedRequirementTagLine)
                        && scenarioContent.equals(downgradedScenarioBlock.substring(
                                downgradedRequirementTagLine.length()))
                        && !isPromotedScenarioBlock(downgradedScenarioBlock)
                        && !promotedRequirementBlockAccepted(downgraded),
                "A byte-identical in-memory REQ-REPO-013 status downgrade was accepted");
        require(!isPromotedScenarioStatusHashPair(
                                downgradedRequirementTagLine,
                                PROMOTED_SCENARIO_BLOCK_SHA256)
                        && !isPromotedScenarioStatusHashPair(
                                PROMOTED_REQUIREMENT_TAG_LINE,
                                downgradedScenarioBlockSha256)
                        && !isPromotedScenarioStatusHashPair(
                                downgradedRequirementTagLine,
                                downgradedScenarioBlockSha256),
                "A mismatched or historical REQ-REPO-013 status/hash pair was accepted");

        String insertedInside = feature.substring(0, boundaryStart - 1)
                + "    And in-memory inserted content\n"
                + feature.substring(boundaryStart - 1);
        require(!promotedRequirementBlockAccepted(insertedInside),
                "Inserted in-memory REQ-REPO-013 content was accepted");

        String unauthorizedStatus = replaceExactlyOnce(
                feature,
                currentRequirementTagLine,
                PROMOTED_REQUIREMENT_TAG_LINE.replace(
                        "@implemented-and-validated", "@partial"));
        require(!promotedRequirementBlockAccepted(unauthorizedStatus),
                "An unauthorized in-memory REQ-REPO-013 status was accepted");

        String duplicated = feature.substring(0, blockStart)
                + currentRequirementTagLine
                + feature.substring(blockStart);
        require(!promotedRequirementBlockAccepted(duplicated),
                "Duplicate in-memory REQ-REPO-013 tag lines were accepted");

        String malformedBoundary = feature.substring(0, boundaryContentEnd)
                + " malformed-boundary"
                + feature.substring(boundaryContentEnd);
        require(!promotedRequirementBlockAccepted(malformedBoundary),
                "A malformed in-memory next requirement boundary was accepted");

        String absentBoundary = feature.substring(0, boundaryStart)
                + feature.substring(afterBoundaryLine);
        require(!promotedRequirementBlockAccepted(absentBoundary),
                "An absent in-memory next boundary before trailing feature content was accepted");

        String targetAtEndOfFile = feature.substring(0, boundaryStart);
        require(promotedRequirementBlockAccepted(targetAtEndOfFile),
                "A valid in-memory REQ-REPO-013 block at EOF was rejected");

        String outsideChanges = "# unrelated in-memory prefix change\n"
                + feature.substring(0, afterBoundaryLine)
                + "  # unrelated in-memory content after the next requirement boundary\n"
                + feature.substring(afterBoundaryLine)
                + "\n# unrelated in-memory suffix change\n";
        String blockAfterOutsideChanges = extractRequirementScenarioBlock(outsideChanges);
        require(scenarioBlock.equals(blockAfterOutsideChanges)
                        && isPromotedScenarioBlock(blockAfterOutsideChanges),
                "Changes outside REQ-REPO-013 affected its scoped block or hash");
    }

    private static boolean promotedRequirementBlockAccepted(String feature) {
        String scenarioBlock = tryExtractRequirementScenarioBlock(feature);
        return scenarioBlock != null && isPromotedScenarioBlock(scenarioBlock);
    }

    private static String extractRequirementScenarioBlock(String feature) {
        String scenarioBlock = tryExtractRequirementScenarioBlock(feature);
        require(scenarioBlock != null,
                "The canonical feature must contain exactly one REQ-REPO-013 tag line");
        return scenarioBlock;
    }

    private static String tryExtractRequirementScenarioBlock(String feature) {
        if (feature == null) {
            return null;
        }
        int start = -1;
        int end = feature.length();
        int targetTagLines = 0;
        int cursor = 0;
        while (cursor < feature.length()) {
            int newline = feature.indexOf('\n', cursor);
            int lineEnd = newline < 0 ? feature.length() : newline;
            int nextLine = newline < 0 ? feature.length() : newline + 1;
            String trimmed = feature.substring(cursor, lineEnd).trim();
            List<String> tags = trimmed.isEmpty()
                    ? List.of()
                    : List.of(trimmed.split("\\s+"));
            if (isRequirementTagLine(tags)) {
                if (tags.contains(REQUIREMENT_TAG)) {
                    targetTagLines++;
                    if (start < 0) {
                        start = cursor;
                    }
                } else if (start >= 0 && end == feature.length()) {
                    end = cursor;
                }
            }
            cursor = nextLine;
        }
        return targetTagLines == 1 ? feature.substring(start, end) : null;
    }

    private static boolean isRequirementTagLine(List<String> tags) {
        return !tags.isEmpty()
                && tags.stream().allMatch(tag -> tag.startsWith("@"))
                && tags.stream().anyMatch(tag -> tag.startsWith("@REQ-"));
    }

    private static String replaceExactlyOnce(
            String source, String expected, String replacement) {
        int first = source.indexOf(expected);
        require(first >= 0
                        && source.indexOf(expected, first + expected.length()) < 0,
                "The in-memory REQ-REPO-013 probe source was absent or ambiguous");
        return source.substring(0, first)
                + replacement
                + source.substring(first + expected.length());
    }

    static boolean isPromotedScenarioBlock(String scenarioBlock) {
        if (scenarioBlock == null) {
            return false;
        }
        int tagLineEnd = scenarioBlock.indexOf('\n');
        if (tagLineEnd < 0) {
            return false;
        }
        String requirementTagLine = scenarioBlock.substring(0, tagLineEnd + 1);
        String scenarioBlockSha256 =
                sha256(scenarioBlock.getBytes(StandardCharsets.UTF_8));
        return isPromotedScenarioStatusHashPair(
                        requirementTagLine, scenarioBlockSha256)
                && countSourceSteps(scenarioBlock) == 59;
    }

    static boolean isPromotedScenarioStatusHashPair(
            String requirementTagLine, String scenarioBlockSha256) {
        return PROMOTED_REQUIREMENT_TAG_LINE.equals(requirementTagLine)
                && PROMOTED_SCENARIO_BLOCK_SHA256.equals(scenarioBlockSha256);
    }

    private static long countSourceSteps(String block) {
        return block.lines()
                .map(String::stripLeading)
                .filter(line -> Stream.of("Given ", "When ", "Then ", "And ", "But ")
                        .anyMatch(line::startsWith))
                .count();
    }

    private static String encodeValues(Object... values) {
        StringBuilder encoded = new StringBuilder();
        for (Object value : values) {
            if (value == null) {
                encoded.append("-1:");
            } else {
                String text = String.valueOf(value);
                encoded.append(text.length()).append(':').append(text);
            }
            encoded.append('|');
        }
        return encoded.toString();
    }

    private static byte[] gitBlob(Path root, String documentCommit, String documentPath) {
        try {
            Process process = new ProcessBuilder(
                            "git", "show", documentCommit + ":" + documentPath)
                    .directory(root.toFile())
                    .redirectErrorStream(true)
                    .start();
            byte[] blob = process.getInputStream().readAllBytes();
            int exit = process.waitFor();
            require(exit == 0 && blob.length > 0,
                    "The promotion-evidence document is not readable from git");
            return blob;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new AssertionError(
                    "Interrupted while reading the promotion-evidence document",
                    interrupted);
        } catch (Exception failure) {
            throw new AssertionError(
                    "The promotion-evidence document is not readable from git", failure);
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

    private static void addIfPresent(List<String> values, String value) {
        if (value != null) {
            values.add(value);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class PreReadyPreparationListener
            implements ApplicationListener<ApplicationStartedEvent>, Ordered {

        private final SecondAuthorizationRevocationReconciliationHarness harness;

        private PreReadyPreparationListener(
                SecondAuthorizationRevocationReconciliationHarness harness) {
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

        private final SecondAuthorizationRevocationReconciliationHarness harness;
        private final AtomicBoolean recordingArmed = new AtomicBoolean();
        private final AtomicBoolean errorHookInstalled = new AtomicBoolean();
        private final AtomicInteger discoverySubscriptions = new AtomicInteger();
        private final AtomicInteger realDiscoverySubscriptions = new AtomicInteger();
        private final AtomicInteger cycleSequence = new AtomicInteger();
        private final AtomicInteger activeCycles = new AtomicInteger();
        private final AtomicInteger maxInFlight = new AtomicInteger();
        private final AtomicInteger activeCompletionCycle = new AtomicInteger();
        private final AtomicInteger readyEvents = new AtomicInteger();
        private final CountDownLatch readyObserved = new CountDownLatch(1);
        private final ConcurrentHashMap<Integer, MutableCycle> cycles =
                new ConcurrentHashMap<>();
        private final ConcurrentLinkedQueue<Integer> pendingCompletionCycles =
                new ConcurrentLinkedQueue<>();
        private final List<CurrentQueryObservation> currentQueries =
                new CopyOnWriteArrayList<>();
        private final Set<Throwable> typedDenials = Collections.newSetFromMap(
                new IdentityHashMap<>());
        private final ReconciliationLogCapture logs = new ReconciliationLogCapture(this);
        private volatile ConfigurableApplicationContext readyContext;
        private volatile long readyNanos;
        private volatile OnlineVanillaRepositoryCompletionUseCase productionCompletionUseCase;
        private volatile OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase;
        private volatile GroupCatalogAuthorizationPort realAuthorization;
        private volatile OnlineVanillaRepositoryCompletionIntentPort realIntent;
        private volatile OnlineVanillaHostedRepositoryReadinessPort realHostedReadiness;
        private volatile OnlineVanillaRepositoryCompletionPort realCompletion;
        private volatile CurrentGroupPermissionQueryRepository observedCurrentQueries;
        private volatile CurrentGroupPermissionQueryRepository realCurrentQueries;
        private volatile Object observedDiscoveryPort;
        private volatile Object realDiscoveryAdapter;

        private ReconciliationProbe(SecondAuthorizationRevocationReconciliationHarness harness) {
            this.harness = harness;
        }

        private void registerCurrentQueryObserver(GenericApplicationContext context) {
            context.registerBean(
                    "reqRepo013ObservedCurrentGroupPermissionQueries",
                    CurrentGroupPermissionQueryRepository.class,
                    () -> {
                        realCurrentQueries = context.getBean(SqliteNamespaceCatalogAdapter.class);
                        observedCurrentQueries = new CurrentGroupPermissionQueryRepository() {
                            @Override
                            public Mono<CurrentGroupPermissionGrantRow>
                                    findCurrentGroupPermission(
                                            String principalId,
                                            GroupId groupId,
                                            RepositoryPermission permission) {
                                return observeExactQuery(principalId, groupId, permission);
                            }

                            @Override
                            public Mono<GroupId> findNearestCurrentGroupPermission(
                                    String principalId,
                                    GroupId targetGroupId,
                                    RepositoryPermission permission) {
                                return observeNearestQuery(
                                        principalId, targetGroupId, permission);
                            }
                        };
                        return observedCurrentQueries;
                    },
                    definition -> definition.setPrimary(true));
        }

        private Mono<CurrentGroupPermissionGrantRow> observeExactQuery(
                String principalId, GroupId groupId, RepositoryPermission permission) {
            return Mono.defer(() -> {
                CurrentQueryObservation observation = beginQueryObservation(
                        "findCurrentGroupPermission", principalId, groupId, permission);
                return realCurrentQueries.findCurrentGroupPermission(
                                principalId, groupId, permission)
                        .doOnSuccess(row -> completeQueryObservation(
                                observation, row != null));
            });
        }

        private Mono<GroupId> observeNearestQuery(
                String principalId, GroupId groupId, RepositoryPermission permission) {
            return Mono.defer(() -> {
                CurrentQueryObservation observation = beginQueryObservation(
                        "findNearestCurrentGroupPermission", principalId, groupId, permission);
                return realCurrentQueries.findNearestCurrentGroupPermission(
                                principalId, groupId, permission)
                        .doOnSuccess(row -> completeQueryObservation(
                                observation, row != null));
            });
        }

        private CurrentQueryObservation beginQueryObservation(
                String method,
                String principalId,
                GroupId groupId,
                RepositoryPermission permission) {
            if (!recordingArmed.get()) {
                return null;
            }
            int cycleNumber = activeCompletionCycle.get();
            require(cycleNumber > 0,
                    "A current Group query ran outside a reconciliation completion");
            CurrentQueryObservation observation = new CurrentQueryObservation(
                    cycleNumber, method, principalId, groupId, permission);
            currentQueries.add(observation);
            cycle(cycleNumber).add(Event.CURRENT_QUERY_REQUESTED);
            return observation;
        }

        private void completeQueryObservation(
                CurrentQueryObservation observation, boolean positive) {
            if (observation == null) {
                return;
            }
            observation.positive = positive;
            observation.completionThread = Thread.currentThread().getName();
            cycle(observation.cycle).add(Event.CURRENT_QUERY_RESOLVED);
        }

        private Mono<OnlineVanillaHostedRepositoryReadinessPort.Verification>
                decorateHostedReadiness(RepositoryId repositoryId) {
            return Mono.defer(() -> {
                MutableCycle cycle = activeCompletion();
                boolean interleave = harness.interleavingArmed.compareAndSet(true, false);
                AtomicReference<OnlineVanillaHostedRepositoryReadinessPort.Verification>
                        delegateValue = new AtomicReference<>();
                cycle.gitInvocations.incrementAndGet();
                cycle.gitInputs.add(repositoryId);
                cycle.add(Event.GIT_REQUESTED);
                var delegate = realHostedReadiness.provisionAndVerifyEmpty(repositoryId)
                        .doOnNext(verification -> {
                            require(delegateValue.compareAndSet(null, verification),
                                    "The real JGit delegate emitted more than one verification");
                            if (interleave) {
                                require(harness.withheldVerification.compareAndSet(
                                                null, verification),
                                        "The one-shot decorator retained another verification");
                            }
                            cycle.gitThread = Thread.currentThread().getName();
                            cycle.add(Event.GIT_VERIFIED);
                            cycle.add(Event.GIT_DELEGATE_NEXT);
                        })
                        .flux()
                        .doOnComplete(() -> cycle.add(Event.GIT_DELEGATE_COMPLETED));
                if (!interleave) {
                    return delegate.singleOrEmpty();
                }
                return delegate
                        .then(Mono.fromCallable(() -> harness.captureJ1AfterDelegate(
                                        delegateValue.get(), cycle))
                                .subscribeOn(harness.acceptanceInterleavingScheduler))
                        .flatMap(verification -> harness.deletionTrigger.asMono()
                                .flatMap(request -> Mono.fromCallable(() ->
                                                harness.commitDeletionAndCaptureS1(
                                                        request, verification, cycle))
                                        .subscribeOn(
                                                harness.acceptanceInterleavingScheduler)))
                        .doOnNext(verification -> {
                            require(harness.reemittedVerification.compareAndSet(
                                            null, verification),
                                    "The decorator re-emitted more than one verification");
                            cycle.add(Event.GIT_REEMITTED);
                        });
            });
        }

        private OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase(
                GenericApplicationContext context) {
            productionCompletionUseCase = context.getBean(
                    "onlineVanillaRepositoryCompletionUseCase",
                    OnlineVanillaRepositoryCompletionUseCase.class);
            realAuthorization = fieldValue(
                    productionCompletionUseCase,
                    "authorization",
                    GroupCatalogAuthorizationPort.class);
            realIntent = fieldValue(
                    productionCompletionUseCase,
                    "intentPort",
                    OnlineVanillaRepositoryCompletionIntentPort.class);
            realHostedReadiness = fieldValue(
                    productionCompletionUseCase,
                    "hostedRepositoryPort",
                    OnlineVanillaHostedRepositoryReadinessPort.class);
            realCompletion = fieldValue(
                    productionCompletionUseCase,
                    "completionPort",
                    OnlineVanillaRepositoryCompletionPort.class);

            GroupCatalogAuthorizationPort authorization = (principal, parent) ->
                    Mono.defer(() -> {
                        MutableCycle cycle = activeCompletion();
                        cycle.add(Event.AUTHORIZATION_REQUESTED);
                        return realAuthorization
                                .resolveCurrentPrincipalCapabilities(principal, parent)
                                .doOnNext(capabilities -> {
                                    cycle.authorizationCalls.add(new AuthorizationCall(
                                            principal, parent, Set.copyOf(capabilities)));
                                    cycle.add(Event.AUTHORIZATION_RESOLVED);
                                });
                    });
            OnlineVanillaRepositoryCompletionIntentPort intent = key ->
                    Mono.defer(() -> {
                        Integer number = pendingCompletionCycles.poll();
                        require(number != null,
                                "Completion began without one freshly discovered key");
                        require(activeCompletionCycle.compareAndSet(0, number),
                                "Completion cycles overlapped");
                        MutableCycle cycle = cycle(number);
                        cycle.completionDelegations.incrementAndGet();
                        cycle.intentLoads.incrementAndGet();
                        cycle.add(Event.INTENT_LOAD_REQUESTED);
                        return realIntent.loadExactIntent(key).doOnNext(loaded -> {
                            cycle.loadedIntent = loaded;
                            cycle.intentThread = Thread.currentThread().getName();
                            cycle.add(Event.INTENT_LOADED);
                        });
                    });
            OnlineVanillaHostedRepositoryReadinessPort hosted =
                    this::decorateHostedReadiness;
            OnlineVanillaRepositoryCompletionPort completion = request ->
                    Mono.defer(() -> {
                        MutableCycle cycle = activeCompletion();
                        cycle.completionInvocations.incrementAndGet();
                        cycle.completionRequest = request;
                        cycle.readyVisibleBeforeCompletion = harness.readyStateIsCommitted();
                        cycle.add(Event.COMPLETION_REQUESTED);
                        return realCompletion.complete(request).doOnNext(result -> {
                            cycle.completionResults.incrementAndGet();
                            cycle.readyResults.incrementAndGet();
                            cycle.completionResult = result;
                            cycle.readyVisibleAtResult = harness.readyStateIsCommitted();
                            cycle.completionThread = Thread.currentThread().getName();
                            cycle.add(Event.COMPLETION_COMMITTED);
                            cycle.add(Event.READY_RESULT);
                        });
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
                    "reqRepo013ObservedDiscoveryPort",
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
                    case "toString" -> "REQ-REPO-013 observed production discovery port";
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
            return Mono.defer(() -> {
                int number = cycleSequence.incrementAndGet();
                int inFlight = activeCycles.incrementAndGet();
                maxInFlight.accumulateAndGet(inFlight, Math::max);
                MutableCycle cycle = new MutableCycle(number, System.nanoTime(), inFlight);
                require(cycles.putIfAbsent(number, cycle) == null,
                        "A reconciliation cycle number was reused");
                discoverySubscriptions.incrementAndGet();
                cycle.discoverySubscriptions.incrementAndGet();
                cycle.add(Event.DISCOVERY_STARTED);
                cycle.started.countDown();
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
                return source
                        .doOnSubscribe(ignored -> realDiscoverySubscriptions.incrementAndGet())
                        .doOnNext(candidate -> {
                            cycle.candidateThread = Thread.currentThread().getName();
                            cycle.candidateKeys.add(captureCandidate(candidate));
                            pendingCompletionCycles.add(number);
                            cycle.add(Event.CANDIDATE_EMITTED);
                            cycle.candidates.incrementAndGet();
                        });
            });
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

        private void observeOperationalLog(String message, long nanoTime) {
            int number = cycleSequence.get();
            MutableCycle cycle = cycle(number);
            require(cycle.terminal.getCount() == 1L,
                    "A reconciliation cycle emitted more than one terminal outcome");
            cycle.outcome = switch (message) {
                case FAILED_LOG -> TerminalOutcome.FAILED_SAFELY;
                case READY_LOG -> TerminalOutcome.READY;
                case EMPTY_LOG -> TerminalOutcome.EMPTY;
                default -> throw new AssertionError(
                        "Unexpected reconciliation outcome: " + message);
            };
            cycle.sourceSignal = FAILED_LOG.equals(message)
                    ? SourceSignal.ON_ERROR
                    : SourceSignal.ON_COMPLETE;
            cycle.terminalNanos = nanoTime;
            activeCompletionCycle.compareAndSet(number, 0);
            activeCycles.decrementAndGet();
            cycle.terminal.countDown();
        }

        private void installErrorObserver() {
            if (!errorHookInstalled.compareAndSet(false, true)) {
                return;
            }
            Hooks.onEachOperator(
                    ERROR_HOOK_KEY,
                    Operators.lift((scannable, subscriber) ->
                            new DenialObservingSubscriber<>(subscriber, this)));
        }

        private void removeErrorObserver() {
            if (errorHookInstalled.compareAndSet(true, false)) {
                Hooks.resetOnEachOperator(ERROR_HOOK_KEY);
            }
        }

        private void observeError(Throwable failure) {
            Throwable current = failure;
            while (current != null) {
                if (current instanceof GroupCatalogAuthorizationDeniedException) {
                    synchronized (typedDenials) {
                        typedDenials.add(current);
                    }
                    return;
                }
                current = current.getCause();
            }
        }

        private int typedDenialCount() {
            synchronized (typedDenials) {
                return typedDenials.size();
            }
        }

        private List<CurrentQueryObservation> currentQueries(int cycle) {
            return currentQueries.stream()
                    .filter(query -> query.cycle == cycle)
                    .toList();
        }

        private MutableCycle cycle(int number) {
            MutableCycle cycle = cycles.get(number);
            require(cycle != null, "Cycle " + number + " was not observed");
            return cycle;
        }

        private boolean awaitCycleStart(int number, Duration timeout)
                throws InterruptedException {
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
            long remaining = deadline - System.nanoTime();
            return remaining > 0L
                    && cycle(number).terminal.await(remaining, TimeUnit.NANOSECONDS);
        }
    }

    private static final class DenialObservingSubscriber<T> implements CoreSubscriber<T> {

        private final CoreSubscriber<? super T> delegate;
        private final ReconciliationProbe probe;

        private DenialObservingSubscriber(
                CoreSubscriber<? super T> delegate, ReconciliationProbe probe) {
            this.delegate = delegate;
            this.probe = probe;
        }

        @Override
        public Context currentContext() {
            return delegate.currentContext();
        }

        @Override
        public void onSubscribe(Subscription subscription) {
            delegate.onSubscribe(subscription);
        }

        @Override
        public void onNext(T value) {
            delegate.onNext(value);
        }

        @Override
        public void onError(Throwable failure) {
            probe.observeError(failure);
            delegate.onError(failure);
        }

        @Override
        public void onComplete() {
            delegate.onComplete();
        }
    }

    private static final class MutableCycle {

        private final int number;
        private final long startNanos;
        private final int inFlightAtStart;
        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch terminal = new CountDownLatch(1);
        private final AtomicInteger discoverySubscriptions = new AtomicInteger();
        private final AtomicInteger candidates = new AtomicInteger();
        private final AtomicInteger completionDelegations = new AtomicInteger();
        private final AtomicInteger intentLoads = new AtomicInteger();
        private final AtomicInteger gitInvocations = new AtomicInteger();
        private final AtomicInteger completionInvocations = new AtomicInteger();
        private final AtomicInteger completionResults = new AtomicInteger();
        private final AtomicInteger readyResults = new AtomicInteger();
        private final List<UUID> candidateKeys = new CopyOnWriteArrayList<>();
        private final List<AuthorizationCall> authorizationCalls =
                new CopyOnWriteArrayList<>();
        private final List<RepositoryId> gitInputs = new CopyOnWriteArrayList<>();
        private final List<Event> events = new CopyOnWriteArrayList<>();
        private volatile long terminalNanos;
        private volatile SourceSignal sourceSignal;
        private volatile TerminalOutcome outcome;
        private volatile Intent loadedIntent;
        private volatile OnlineVanillaRepositoryCompletionPort.Request completionRequest;
        private volatile OnlineVanillaRepositoryCompletionPort.Result completionResult;
        private volatile Boolean readyVisibleBeforeCompletion;
        private volatile Boolean readyVisibleAtResult;
        private volatile String candidateThread;
        private volatile String intentThread;
        private volatile String gitThread;
        private volatile String completionThread;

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
    }

    private static final class CurrentQueryObservation {

        private final int cycle;
        private final String method;
        private final String principalId;
        private final GroupId groupId;
        private final RepositoryPermission permission;
        private volatile boolean positive;
        private volatile String completionThread;

        private CurrentQueryObservation(
                int cycle,
                String method,
                String principalId,
                GroupId groupId,
                RepositoryPermission permission) {
            this.cycle = cycle;
            this.method = method;
            this.principalId = principalId;
            this.groupId = groupId;
            this.permission = permission;
        }

        private boolean matches(
                UUID principal,
                UUID group,
                RepositoryPermission expectedPermission,
                String expectedMethod) {
            return principal.toString().equals(principalId)
                    && group.equals(groupId.value())
                    && permission == expectedPermission
                    && expectedMethod.equals(method);
        }
    }

    private static final class ReconciliationLogCapture {

        private static final int MAX_ENTRIES = 4;

        private final ReconciliationProbe probe;
        private final List<CycleLog> entries = new CopyOnWriteArrayList<>();
        private final AtomicBoolean overflow = new AtomicBoolean();
        private final ReconciliationLogAppender appender;
        private volatile Logger logger;

        private ReconciliationLogCapture(ReconciliationProbe probe) {
            this.probe = probe;
            this.appender = new ReconciliationLogAppender(this);
        }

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
            if (!FAILED_LOG.equals(message)
                    && !READY_LOG.equals(message)
                    && !EMPTY_LOG.equals(message)) {
                return;
            }
            if (entries.size() >= MAX_ENTRIES) {
                overflow.set(true);
                return;
            }
            long now = System.nanoTime();
            entries.add(new CycleLog(
                    entries.size() + 1,
                    now,
                    event.getLevel(),
                    message,
                    event.getThrowableProxy() != null));
            probe.observeOperationalLog(message, now);
        }

        private boolean awaitCount(int count, Duration timeout)
                throws InterruptedException {
            long deadline = System.nanoTime() + timeout.toNanos();
            while (System.nanoTime() < deadline) {
                if (entries.size() >= count) {
                    return true;
                }
                new CountDownLatch(1).await(10, TimeUnit.MILLISECONDS);
            }
            return entries.size() >= count;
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
        CURRENT_QUERY_REQUESTED,
        CURRENT_QUERY_RESOLVED,
        AUTHORIZATION_RESOLVED,
        GIT_REQUESTED,
        GIT_VERIFIED,
        GIT_DELEGATE_NEXT,
        GIT_DELEGATE_COMPLETED,
        SNAPSHOT_J1,
        ACCEPTANCE_DELETE_COMMITTED,
        SNAPSHOT_S1,
        GIT_REEMITTED,
        COMPLETION_REQUESTED,
        COMPLETION_COMMITTED,
        READY_RESULT
    }

    private enum SourceSignal {
        ON_ERROR,
        ON_COMPLETE
    }

    private enum TerminalOutcome {
        FAILED_SAFELY,
        READY,
        EMPTY
    }

    private record GrantMutationRequest(
            UUID principalId, UUID groupId, RepositoryPermission permission) {

        private boolean matches(
                UUID expectedPrincipal,
                UUID expectedGroup,
                RepositoryPermission expectedPermission) {
            return principalId.equals(expectedPrincipal)
                    && groupId.equals(expectedGroup)
                    && permission == expectedPermission;
        }
    }

    private record AuthorizationCall(
            String principalId, GroupId parentGroupId, Set<String> capabilities) {

        private AuthorizationCall {
            capabilities = Set.copyOf(capabilities);
        }

        private boolean matches(UUID principal, UUID parent) {
            return principal.toString().equals(principalId)
                    && parent.equals(parentGroupId.value());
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

        private boolean sameImmutableFacts(AggregateSnapshot other) {
            return repositoryId.equals(other.repositoryId)
                    && parentGroupId.equals(other.parentGroupId)
                    && repositoryName.equals(other.repositoryName)
                    && repositoryKind.equals(other.repositoryKind);
        }
    }

    private record ReservationSnapshot(
            String parentGroupId, String admittedName, String ownerType, String ownerId) {
    }

    private record RepositoryGrantSnapshot(String principalId, String permission) {
    }

    private record GroupGrantSnapshot(
            String principalId, String groupId, String permission) {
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

        private boolean sameFrozenFacts(WalSnapshot other) {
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
            List<RepositoryGrantSnapshot> grants,
            WalSnapshot wal) {

        private CreationSnapshot {
            grants = List.copyOf(grants);
        }
    }

    private record CatalogLogicalSnapshot(
            List<String> schema, Map<String, List<String>> tables) {

        private CatalogLogicalSnapshot {
            schema = List.copyOf(schema);
            Map<String, List<String>> copied = new TreeMap<>();
            tables.forEach((name, rows) -> copied.put(name, List.copyOf(rows)));
            tables = Map.copyOf(copied);
        }

        private CatalogLogicalSnapshot withoutTables(Set<String> excluded) {
            Map<String, List<String>> retainedTables = new TreeMap<>();
            tables.forEach((name, rows) -> {
                if (!excluded.contains(name)) {
                    retainedTables.put(name, rows);
                }
            });
            List<String> retainedSchema = schema.stream()
                    .filter(row -> excluded.stream()
                            .noneMatch(table -> row.contains("|" + table + "|")))
                    .toList();
            return new CatalogLogicalSnapshot(retainedSchema, retainedTables);
        }
    }

    private record HostedPhysicalSnapshot(List<HostedPathSnapshot> entries) {

        private HostedPhysicalSnapshot {
            entries = List.copyOf(entries);
        }
    }

    private record HostedPathSnapshot(
            String relativePath, String kind, long size, String content) {
    }

    private static final class HostedSnapshotFailure extends RuntimeException {

        private HostedSnapshotFailure(Throwable cause) {
            super(cause);
        }
    }
}
