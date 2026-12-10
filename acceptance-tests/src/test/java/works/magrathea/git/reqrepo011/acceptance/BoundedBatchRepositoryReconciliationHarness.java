package works.magrathea.git.reqrepo011.acceptance;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import io.cucumber.datatable.DataTable;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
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
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.event.ApplicationStartedEvent;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.Ordered;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import works.magrathea.git.bootstrap.LocalAuthenticationProperties;
import works.magrathea.git.bootstrap.LocalGroupCatalogAuthorizationPort;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.bootstrap.VanillaRepositoryStartupReconciliationLifecycle;
import works.magrathea.git.git.repository.infrastructure.LocalBareHostedRepositoryProvisioningAdapter;
import works.magrathea.git.identity.access.infrastructure.InstallationSigningKeyStore;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalAdministratorRepository;
import works.magrathea.git.identity.access.infrastructure.SqliteLocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalAdministratorRecord;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationPort;
import works.magrathea.git.namespace.catalog.application.OnlineVanillaRepositoryCompletionUseCase;
import works.magrathea.git.namespace.catalog.application.VanillaRepositoryStartupReconciler;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryId;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteOnlineVanillaRepositoryCompletionTransaction;
import works.magrathea.git.namespace.catalog.infrastructure.SqlitePendingOnlineVanillaRepositoryReconciliationAdapter;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;
import works.magrathea.git.namespace.catalog.repository.application.PendingOnlineVanillaRepositoryReconciliationPort;

/**
 * Real production configuration, lifecycle, SQLite, authorization, and UUID-addressed JGit
 * acceptance boundary for REQ-REPO-011.
 */
final class BoundedBatchRepositoryReconciliationHarness implements AutoCloseable {

    private static final UUID INSTALLATION_ID =
            UUID.fromString("01101101-1011-4011-8011-011011011011");
    private static final UUID INSTALLATION_ADMIN =
            UUID.fromString("011ad011-0110-4011-8011-011011011011");
    private static final UUID ROOT_GROUP_ID =
            UUID.fromString("01000000-0000-4000-8000-000000000011");
    private static final String LOCAL_ADMIN_CREDENTIAL_PHC =
            "$argon2id$v=19$m=65536,t=3,p=1$c2FsdA$aGFzaA";
    private static final String RECONCILIATION_PREFIX =
            "magrathea.local-authentication.vanilla-repository-reconciliation";
    private static final Duration FIXED_DELAY = Duration.ofSeconds(3);
    private static final Duration MAXIMUM_CYCLE_DURATION = Duration.ofSeconds(30);
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final int MAXIMUM_CANDIDATES = 2;
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;
    private static final String REQUIRED_CAPABILITY = "CREATE_REPOSITORY";
    private static final String FAILED_LOG =
            "VANILLA Repository reconciliation cycle failed safely";
    private static final String COMPLETED_LOG =
            "VANILLA Repository reconciliation batch cycle outcome COMPLETED";
    private static final String READY_LOG =
            "VANILLA Repository reconciliation cycle completed with one READY result";
    private static final String EMPTY_LOG =
            "VANILLA Repository reconciliation cycle completed empty";
    private static final String DEADLINE_FRAGMENT = "DEADLINE_EXCEEDED";
    private static final String REQUIREMENT_TAG = "@REQ-REPO-011";
    private static final String FEATURE_PATH =
            "src/test/resources/features/repository-creation-and-browsing.feature";
    private static final String PROMOTED_REQUIREMENT_TAG_LINE =
            "@REQ-REPO-011 @functional-requirement @non-functional-requirement "
                    + "@implemented-and-validated";
    private static final String PROMOTED_SCENARIO_TITLE =
            "Scenario: Reconcile at most two pending VANILLA creations serially in each scheduled cycle";
    private static final String PROMOTED_SCENARIO_BLOCK_SHA256 =
            "bf7f47335a2bd1b0ad0977b82530722fe1c3320a453307b28a3166ccc70e0679";
    private static final String BASELINE_DOCUMENT_COMMIT =
            "36899f8a188226295c5d76238c05a5371ecc1d9b";
    private static final String BASELINE_PATH =
            "docs/baseline-repository-bounded-batch-reconciliation-receipt.md";
    private static final String BASELINE_SHA256 =
            "30f63e454c91eac033f66c4562e0c24e6ee7c7beb4fb056eb5116a54d098665e";
    private static final String TECHNICAL_MANIFEST_PATH =
            "docs/reports/req-repo-011-bounded-batch-reconciliation/manifest.json";
    private static final String TECHNICAL_MANIFEST_SHA256 =
            "18553dcc758cdfb52a779769d1dfe6d5f70ca1d44ce8cc568b285e3c0cb6dd27";
    private static final String COVERAGE_MANIFEST_PATH =
            "docs/reports/req-repo-011-bounded-batch-reconciliation-coverage/manifest.json";
    private static final String COVERAGE_MANIFEST_SHA256 =
            "8ae398849b63d6222ac42d5242567d3daeca9646ae990d1add6e770bbf8c19d5";
    private static final String RED_RECEIPT_PATH =
            "docs/reports/req-repo-011-bounded-batch-reconciliation/fully-bound-red-receipt.json";
    private static final String RED_RECEIPT_SHA256 =
            "9aa4e7f882201bc1e635aeeb3cd03cce1871b5a9e17e7561513aadce0f102cb3";
    private static final String RED_LOG_PATH =
            "docs/reports/req-repo-011-bounded-batch-reconciliation/fully-bound-red.log";
    private static final String RED_LOG_SHA256 =
            "7e5730f95d64f55ae50c83de6a2feec51074cd669b9a4567be975eda99c2afb2";
    private static final Set<PosixFilePermission> OWNER_DIRECTORY_PERMISSIONS = Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE);

    private static final CandidateFixture A = new CandidateFixture(
            CandidateLabel.A,
            UUID.fromString("a1111111-1111-4111-8111-111111111111"),
            UUID.fromString("11111111-1111-4111-8111-111111111111"),
            UUID.fromString("a0a0a0a0-0a0a-4a0a-8a0a-a0a0a0a0a0a0"),
            UUID.fromString("0a111111-1111-4a11-8a11-111111111111"),
            "amber-lantern",
            "engineering/alpha/amber-lantern",
            "sha256:495fc55da8a76b01010fd93be9110a6361a31919b5d3110454939636f2d40b0d");
    private static final CandidateFixture B = new CandidateFixture(
            CandidateLabel.B,
            UUID.fromString("b5555555-5555-4555-8555-555555555555"),
            UUID.fromString("55555555-5555-4555-8555-555555555555"),
            UUID.fromString("b0b0b0b0-0b0b-4b0b-8b0b-b0b0b0b0b0b0"),
            UUID.fromString("0b555555-5555-4b55-8b55-555555555555"),
            "brass-orchard",
            "engineering/beta/brass-orchard",
            "sha256:9c3d307ed6bfa8e87ef94a4dff1a2118d8496e25275dee7474610b03f5519d34");
    private static final CandidateFixture C = new CandidateFixture(
            CandidateLabel.C,
            UUID.fromString("c9999999-9999-4999-8999-999999999999"),
            UUID.fromString("99999999-9999-4999-8999-999999999999"),
            UUID.fromString("c0c0c0c0-0c0c-4c0c-8c0c-c0c0c0c0c0c0"),
            UUID.fromString("0c999999-9999-4c99-8c99-999999999999"),
            "cobalt-harbor",
            "engineering/gamma/cobalt-harbor",
            "sha256:e0cb8ae9cb495585634e38a774aad685e331866a9442f626fb5424b9ba7f39f4");
    private static final List<CandidateFixture> SQL_ORDER = List.of(A, B, C);
    private static final List<CandidateFixture> INSERTION_ORDER = List.of(C, A, B);
    private static final Map<UUID, CandidateFixture> BY_KEY = Map.of(
            A.idempotencyKey(), A,
            B.idempotencyKey(), B,
            C.idempotencyKey(), C);
    private static final Map<UUID, CandidateFixture> BY_REPOSITORY = Map.of(
            A.repositoryId(), A,
            B.repositoryId(), B,
            C.repositoryId(), C);

    private final CountDownLatch preReadyPrepared = new CountDownLatch(1);
    private final CountDownLatch releaseReadyPublication = new CountDownLatch(1);
    private final CountDownLatch applicationRunReturned = new CountDownLatch(1);
    private final AtomicReference<Throwable> startupFailure = new AtomicReference<>();
    private final AtomicInteger fixtureInsertions = new AtomicInteger();
    private final List<SqliteLocalCredentialExchangeRepository> authorizationStores =
            new ArrayList<>();
    private final Map<UUID, GroupCatalogAuthorizationPort> authorizationDelegates =
            new LinkedHashMap<>();
    private final ReconciliationProbe probe = new ReconciliationProbe(this);

    private ConfigurationMatrix configurationMatrix;
    private DataTable configurationCases;
    private Path dataDirectory;
    private Path catalogDatabase;
    private Path hostedRoot;
    private String jdbcUrl;
    private Thread startupThread;
    private volatile ConfigurableApplicationContext context;
    private volatile ConfigurableApplicationContext returnedContext;
    private Map<CandidateLabel, CreationSnapshot> recoverySnapshots = Map.of();
    private Map<CandidateLabel, HostedPhysicalSnapshot> hostedBaselines = Map.of();
    private ExcludedSnapshot excludedBaseline;
    private Object lifecycle;
    private Scheduler lifecycleScheduler;
    private Disposable outerSubscription;
    private int cyclesAtClose;
    private int logsAtClose;
    private boolean contextClosed;

    void inspectConfigurationAdmission(String propertyName) {
        require("maximum-candidates-per-cycle".equals(propertyName),
                "The admitted configuration property name changed");
        configurationMatrix = evaluateConfigurationMatrix();
        require(configurationMatrix.casesEvaluated() == 8,
                "The real production binding matrix was not evaluated for all eight cases");
    }

    void inspectConfigurationModes(DataTable cases) {
        configurationCases = cases;
        List<Map<String, String>> rows = cases.asMaps(String.class, String.class);
        require(rows.size() == 8
                        && rows.stream().map(row -> row.get("effective maximum")).toList()
                                .equals(List.of("1", "1", "1", "2", "none", "none", "none", "none"))
                        && rows.get(0).get("selected reconciliation source")
                                .contains("REQ-REPO-010 cold Mono")
                        && rows.get(3).get("selected reconciliation source")
                                .contains("finite serial batch Flux")
                        && rows.subList(4, 8).stream().allMatch(row ->
                                row.get("readiness boundary").contains("fails before")),
                "The declared immutable mode-selection table changed");
    }

    void openProductionContext() throws Exception {
        require(configurationMatrix != null && configurationCases != null,
                "Configuration admission was not inspected before context construction");
        require(dataDirectory == null && context == null,
                "The production context was already prepared");
        dataDirectory = Files.createTempDirectory("req-repo-011-");
        Files.setPosixFilePermissions(dataDirectory, OWNER_DIRECTORY_PERMISSIONS);
        catalogDatabase = dataDirectory.resolve("namespace-catalog.sqlite");
        hostedRoot = dataDirectory.resolve("hosted-repositories");
        jdbcUrl = "jdbc:sqlite:" + catalogDatabase;
        initializeLocalInstallation(dataDirectory, INSTALLATION_ADMIN, "runtime-admin");
        initializeAuthorizationAuthorities();

        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setRegisterShutdownHook(false);
        application.addInitializers(applicationContext -> registerAcceptanceDecorators(
                (GenericApplicationContext) applicationContext));
        application.addListeners(
                new PreReadyPreparationListener(this),
                new ReadyEventObserver(probe));
        application.setDefaultProperties(productionProperties());

        startupThread = Thread.ofPlatform()
                .name("req-repo-011-context-startup")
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
                        && Files.isDirectory(hostedRoot, LinkOption.NOFOLLOW_LINKS)
                        && FIXED_DELAY.equals(context.getEnvironment().getProperty(
                                RECONCILIATION_PREFIX + ".fixed-delay", Duration.class))
                        && MAXIMUM_CYCLE_DURATION.equals(context.getEnvironment().getProperty(
                                RECONCILIATION_PREFIX + ".maximum-cycle-duration", Duration.class))
                        && Integer.valueOf(MAXIMUM_CANDIDATES).equals(
                                context.getEnvironment().getProperty(
                                        RECONCILIATION_PREFIX
                                                + ".maximum-candidates-per-cycle",
                                        Integer.class)),
                "The exercised real production context did not retain its exact supplied values");
    }

    void requireExactPendingCreations(DataTable candidates) throws Exception {
        List<Map<String, String>> rows = candidates.asMaps(String.class, String.class);
        require(rows.size() == 3
                        && rows.stream().map(row -> row.get("candidate"))
                                .toList().equals(List.of("C", "A", "B"))
                        && rows.stream().map(row -> row.get("insertion ordinal"))
                                .toList().equals(List.of("1", "2", "3"))
                        && rows.stream().map(row -> row.get("deterministic SQL ordinal"))
                                .toList().equals(List.of("3", "1", "2")),
                "The pinned insertion and deterministic SQL order changed");
        for (Map<String, String> row : rows) {
            CandidateFixture fixture = fixture(row.get("candidate"));
            require(fixture.idempotencyKey().toString()
                                    .equals(row.get("canonical idempotency key"))
                            && fixture.repositoryId().toString()
                                    .equals(row.get("allocated RepositoryId")),
                    "The exact identity fixture changed for candidate " + fixture.label());
        }
        require(fixtureInsertions.get() == 3
                        && queryCandidateOrder().equals(SQL_ORDER.stream()
                                .map(CandidateFixture::idempotencyKey)
                                .toList()),
                "Real SQLite did not retain C/A/B insertion with deterministic A/B/C discovery");
    }

    void requireImmutableFacts(DataTable facts) throws Exception {
        List<Map<String, String>> rows = facts.asMaps(String.class, String.class);
        require(rows.size() == 3, "The immutable-facts table must contain A, B, and C");
        for (Map<String, String> row : rows) {
            CandidateFixture fixture = fixture(row.get("candidate"));
            CreationSnapshot snapshot = readCreationSnapshot(fixture);
            require(fixture.fingerprint().equals(row.get("request fingerprint"))
                            && fixture.principalId().toString()
                                    .equals(row.get("retained principal ID"))
                            && fixture.parentGroupId().toString()
                                    .equals(row.get("stable parent GroupId"))
                            && fixture.name().equals(row.get("exact RepositoryName"))
                            && fixture.route().equals(row.get("canonical route snapshot"))
                            && snapshot.wal().requestFingerprint().equals(fixture.fingerprint())
                            && snapshot.wal().principalId().equals(fixture.principalId().toString())
                            && snapshot.wal().parentGroupId().equals(fixture.parentGroupId().toString())
                            && snapshot.wal().repositoryName().equals(fixture.name())
                            && snapshot.wal().canonicalRoute().equals(fixture.route()),
                    "The retained immutable facts changed for candidate " + fixture.label());
        }
    }

    void requireMatchingCurrentState(DataTable state) throws Exception {
        List<Map<String, String>> rows = state.asMaps(String.class, String.class);
        require(rows.size() == 4
                        && rows.stream().map(row -> row.get("durable record")).toList()
                                .equals(List.of(
                                        "Repository aggregate",
                                        "stable sibling reservation",
                                        "creator direct Repository grants",
                                        "creation WAL"))
                        && rows.stream().map(row -> row.get("exact total")).toList()
                                .equals(List.of("3", "3", "6", "3")),
                "The declared current-state authority table changed");
        for (CandidateFixture fixture : SQL_ORDER) {
            requireRecoverySnapshot(fixture, readCreationSnapshot(fixture));
        }
        requireGlobalDatabaseCounts(false);
        require(recoverySnapshots.equals(readAllCreationSnapshots()),
                "The exact recovery baseline changed before readiness");
    }

    void requireCurrentAuthorization() {
        GroupCatalogAuthorizationPort authorization = context.getBean(
                "reqRepo011ObservedAuthorization",
                GroupCatalogAuthorizationPort.class);
        for (CandidateFixture fixture : SQL_ORDER) {
            Set<String> capabilities = authorization.resolveCurrentPrincipalCapabilities(
                            fixture.principalId().toString(),
                            GroupId.of(fixture.parentGroupId()))
                    .block(TIMEOUT);
            require(capabilities != null && capabilities.contains(REQUIRED_CAPABILITY),
                    "Real current Identity and Access state did not authorize "
                            + fixture.label());
        }
        probe.clearPreReadyAuthorizationEvidence();
    }

    void requireCompatibleHostedRepositories(DataTable repositories) throws Exception {
        List<Map<String, String>> rows = repositories.asMaps(String.class, String.class);
        require(rows.size() == 3, "Hosted storage must declare exactly A, B, and C");
        for (Map<String, String> row : rows) {
            CandidateFixture fixture = fixture(row.get("candidate"));
            require(fixture.repositoryId().toString().equals(row.get("RepositoryId"))
                            && fixture.hostedDirectoryName()
                                    .equals(row.get("exact derived directory")),
                    "The hosted address changed for candidate " + fixture.label());
        }
        requireOnlyExpectedHostedDirectories();
        require(hostedBaselines.equals(readAllHostedSnapshots()),
                "A compatible hosted repository changed before readiness");
    }

    void requireHostedRepositoryShapes(String suffix, String head) throws Exception {
        require(".git".equals(suffix) && "refs/heads/main".equals(head),
                "The admitted hosted repository shape changed");
        for (CandidateFixture fixture : SQL_ORDER) {
            require(fixture.hostedDirectoryName().equals(Base64.getUrlEncoder()
                            .withoutPadding()
                            .encodeToString(fixture.repositoryId().toString()
                                    .getBytes(StandardCharsets.UTF_8)) + suffix),
                    "The hosted directory is not the exact UUID-derived address");
            requireHostedRepositoryShape(fixture);
        }
    }

    void requireOneShotFaultDecorator() {
        require(probe.faultArmed.get()
                        && probe.observedCompletionUseCase != null
                        && probe.realCompletion != null
                        && probe.realHostedReadiness != null
                        && context.getBean(OnlineVanillaRepositoryCompletionUseCase.class)
                                == probe.observedCompletionUseCase,
                "The one-shot B decorator is not around every real completion collaborator");
    }

    void requireDelegatingObservers() {
        require(probe.observedDiscovery != null
                        && probe.realDiscovery != null
                        && context.getBean(PendingOnlineVanillaRepositoryReconciliationPort.class)
                                == probe.observedDiscovery
                        && context.getBean(SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.class)
                                == probe.realDiscovery
                        && authorizationDelegates.size() == 3,
                "The acceptance observers are not delegating the real cold boundaries");
    }

    void publishReadyEvent() throws Exception {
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

    void requireOneOuterSubscription() throws Exception {
        require(probe.awaitCycleTerminal(1, TIMEOUT),
                "Cycle 1 did not terminate within its acceptance bound");
        lifecycle = context.getBean(VanillaRepositoryStartupReconciliationLifecycle.class);
        outerSubscription = disposableField(lifecycle, "activeSubscription");
        require(outerSubscription != null
                        && !outerSubscription.isDisposed()
                        && context.getBeansOfType(
                                        VanillaRepositoryStartupReconciliationLifecycle.class)
                                .size() == 1
                        && probe.readyEvents.get() == 1,
                "Bootstrap did not retain exactly one recurring outer subscription");
    }

    void requireFirstBatchCycle() throws Exception {
        MutableCycle cycle = probe.cycle(1);
        boolean requiredProgression = cycle.lookupSubscriptions.get() == 2
                && cycle.candidateLabels.equals(List.of(CandidateLabel.A, CandidateLabel.B))
                && cycle.readyLabels.equals(List.of(CandidateLabel.A))
                && cycle.terminalSignal == TerminalSignal.ERROR
                && cycle.outcome == CycleOutcome.FAILED_SAFELY;
        require(requiredProgression,
                "Configured maximum 2 cannot perform required cycle-1 A then B progression; "
                        + "observed lookups=" + cycle.lookupSubscriptions.get()
                        + ", candidates=" + cycle.candidateLabels
                        + ", outcome=" + cycle.outcome);
        require(configurationMatrix.pass()
                        && configuredMaximumFromContext() == MAXIMUM_CANDIDATES,
                "The real production configuration did not bind immutable batch maximum 2");
    }

    void requireColdIndexedLookup() throws Exception {
        Field field = SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.class
                .getDeclaredField("PENDING_CANDIDATE_SQL");
        field.setAccessible(true);
        String sql = (String) field.get(null);
        String normalized = normalizeSql(sql);
        require(normalized.contains(
                        "FROM VANILLA_REPOSITORY_CREATION_WAL INDEXED BY VANILLA_REPOSITORY_CREATION_RECONCILIATION")
                        && normalized.contains(
                                "ORDER BY REPOSITORY_ID ASC, IDEMPOTENCY_KEY ASC")
                        && normalized.endsWith("LIMIT 1")
                        && explainQueryUsesReconciliationIndex(sql)
                        && probe.lookupCalls.get() == probe.lookupSubscriptions.get(),
                "Candidate discovery is not a fresh indexed key-only cold LIMIT 1 Mono");
    }

    void requireSerialBoundedDemand() throws Exception {
        MutableCycle first = probe.cycle(1);
        require(first.lookupRequests.stream().allMatch(requested -> requested > 0L)
                        && probe.maxCompletionsInFlight.get() == 1
                        && probe.maxLookupsInFlight.get() == 1
                        && first.lookupSubscriptions.get() == 2
                        && first.completionAttempts.size() == 2
                        && noRejectedReactiveSymbols(),
                "Batch discovery/completion was prefetched, collected, concurrent, or unbounded");
    }

    void requireWholeBatchFence() throws Exception {
        lifecycleScheduler = schedulerField(lifecycle, "lifecycleScheduler");
        require(MAXIMUM_CYCLE_DURATION.equals(durationField(
                                lifecycle, "maximumCycleDuration"))
                        && FIXED_DELAY.equals(durationField(lifecycle, "fixedDelay"))
                        && lifecycleScheduler != null
                        && !lifecycleScheduler.isDisposed()
                        && probe.maxCyclesInFlight.get() == 1
                        && probe.deadlineOutcomes.get() == 0,
                "One whole-batch deadline/quiescence fence did not enclose cycle 1");
    }

    void requireFirstCycleOrder(DataTable observations) {
        require(observations.asMaps(String.class, String.class).size() == 8,
                "Cycle 1 must retain its eight declared ordered observations");
        require(probe.before(1, EventType.LOOKUP_SUBSCRIBED, CandidateLabel.A, 1,
                                EventType.INTENT_LOADED, CandidateLabel.A, 1)
                        && probe.before(1, EventType.INTENT_LOADED, CandidateLabel.A, 1,
                                EventType.AUTHORIZATION_REQUESTED, CandidateLabel.A, 1)
                        && probe.before(1, EventType.AUTHORIZATION_RESOLVED, CandidateLabel.A, 1,
                                EventType.GIT_REQUESTED, CandidateLabel.A, 1)
                        && probe.before(1, EventType.GIT_VERIFIED, CandidateLabel.A, 1,
                                EventType.AUTHORIZATION_REQUESTED, CandidateLabel.A, 2)
                        && probe.before(1, EventType.COMMIT_OBSERVED, CandidateLabel.A, 1,
                                EventType.READY_ON_NEXT, CandidateLabel.A, 1)
                        && probe.before(1, EventType.READY_ON_NEXT, CandidateLabel.A, 1,
                                EventType.COMPLETION_ON_COMPLETE, CandidateLabel.A, 1)
                        && probe.before(1, EventType.COMPLETION_ON_COMPLETE, CandidateLabel.A, 1,
                                EventType.LOOKUP_GENERATED, CandidateLabel.B, 1)
                        && probe.before(1, EventType.GIT_VERIFIED, CandidateLabel.B, 1,
                                EventType.CONTROLLED_ERROR, CandidateLabel.B, 1),
                "Cycle 1 did not preserve READY-onNext/onComplete-ordered A then B order");
    }

    void requireFirstCycleFailedSafely() {
        MutableCycle first = probe.cycle(1);
        require(first.terminalSignal == TerminalSignal.ERROR
                        && first.outcome == CycleOutcome.FAILED_SAFELY
                        && first.readyLabels.equals(List.of(CandidateLabel.A))
                        && probe.faultSignals.get() == 1
                        && probe.totalReadyResults.get() == 1,
                "Partial-success cycle 1 was delayed, empty, successful, or falsely READY");
    }

    void requireNonAtomicFirstCycleState() throws Exception {
        requireReadySnapshot(A, readCreationSnapshot(A));
        requireRecoverySnapshot(B, readCreationSnapshot(B));
        requireRecoverySnapshot(C, readCreationSnapshot(C));
        require(hostedBaselines.equals(readAllHostedSnapshots()),
                "Cycle 1 changed hosted authority while preserving non-atomic commits");
    }

    void requireFirstCycleStop() throws Exception {
        MutableCycle first = probe.cycle(1);
        require(first.readyLabels.equals(List.of(CandidateLabel.A))
                        && !first.candidateLabels.contains(CandidateLabel.C)
                        && first.lookupSubscriptions.get() == 2
                        && probe.attempts(CandidateLabel.B) == 1
                        && probe.attempts(CandidateLabel.C) == 0
                        && probe.cycleSequence.get() == 1
                        && readCreationSnapshot(A).equals(first.readySnapshots.get(CandidateLabel.A)),
                "Cycle 1 reached C, retried immediately, emitted B, or compensated A");
    }

    void awaitSecondCycle() throws Exception {
        require(probe.cycle(1).terminalSignal == TerminalSignal.ERROR,
                "Cycle 1 did not expose actual batch-source onError");
        require(probe.awaitCycleStart(2, FIXED_DELAY.plus(TIMEOUT)),
                "Cycle 2 did not start after the ordinary fixed delay");
    }

    void requireDelayedSecondCycle() {
        MutableCycle first = probe.cycle(1);
        MutableCycle second = probe.cycle(2);
        require(second.startNanos - first.sourceTerminalNanos >= FIXED_DELAY.toNanos()
                        && second.inFlightAtStart == 1
                        && probe.maxCyclesInFlight.get() == 1
                        && probe.cycleSequence.get() == 2,
                "Cycle 2 started before cycle-1 quiescence plus PT3S or overlapped");
    }

    void requireSecondCycleOrder(DataTable observations) throws Exception {
        require(observations.asMaps(String.class, String.class).size() == 7,
                "Cycle 2 must retain its seven declared ordered observations");
        require(probe.awaitCycleTerminal(2, TIMEOUT),
                "Cycle 2 did not terminate within its acceptance bound");
        MutableCycle second = probe.cycle(2);
        require(second.candidateLabels.equals(List.of(CandidateLabel.B, CandidateLabel.C))
                        && second.readyLabels.equals(List.of(CandidateLabel.B, CandidateLabel.C))
                        && second.lookupSubscriptions.get() == 2
                        && second.terminalSignal == TerminalSignal.COMPLETE
                        && second.outcome == CycleOutcome.COMPLETED
                        && probe.before(2, EventType.COMPLETION_ON_COMPLETE, CandidateLabel.B, 1,
                                EventType.LOOKUP_GENERATED, CandidateLabel.C, 1)
                        && probe.before(2, EventType.COMMIT_OBSERVED, CandidateLabel.C, 1,
                                EventType.READY_ON_NEXT, CandidateLabel.C, 1)
                        && probe.before(2, EventType.READY_ON_NEXT, CandidateLabel.C, 1,
                                EventType.COMPLETION_ON_COMPLETE, CandidateLabel.C, 1),
                "Cycle 2 did not freshly reconcile B then C and stop exactly at maximum 2");
        requireReadySnapshot(B, readCreationSnapshot(B));
        requireReadySnapshot(C, readCreationSnapshot(C));
    }

    void awaitThirdCycle() throws Exception {
        require(probe.cycle(2).terminalSignal == TerminalSignal.COMPLETE,
                "Cycle 2 did not expose actual batch-source onComplete");
        require(probe.awaitCycleStart(3, FIXED_DELAY.plus(TIMEOUT)),
                "Cycle 3 did not start after the second ordinary fixed delay");
    }

    void requireDelayedThirdCycle() {
        MutableCycle second = probe.cycle(2);
        MutableCycle third = probe.cycle(3);
        require(third.startNanos - second.sourceTerminalNanos >= FIXED_DELAY.toNanos()
                        && third.inFlightAtStart == 1
                        && third.lookupSubscriptions.get() == 1
                        && probe.maxCyclesInFlight.get() == 1,
                "Cycle 3 started early, overlapped, or did not subscribe one fresh lookup");
    }

    void requireEmptyThirdCycle() throws Exception {
        require(probe.awaitCycleTerminal(3, TIMEOUT),
                "Cycle 3 did not terminate empty within its acceptance bound");
        MutableCycle third = probe.cycle(3);
        require(third.lookupSubscriptions.get() == 1
                        && third.candidateLabels.isEmpty()
                        && third.completionAttempts.isEmpty()
                        && third.readyLabels.isEmpty()
                        && third.terminalSignal == TerminalSignal.COMPLETE
                        && third.outcome == CycleOutcome.EMPTY
                        && readAllCreationSnapshots().values().stream()
                                .allMatch(this::isReadySnapshot)
                        && hostedBaselines.equals(readAllHostedSnapshots()),
                "Cycle 3 did not stop after one real empty lookup without mutation");
    }

    void closeContextWhileWaiting() throws Exception {
        require(probe.cycleSequence.get() == 3
                        && probe.cycle(3).terminal.getCount() == 0L,
                "The context was not waiting after cycle 3 actual termination");
        lifecycleScheduler = schedulerField(lifecycle, "lifecycleScheduler");
        outerSubscription = disposableField(lifecycle, "activeSubscription");
        cyclesAtClose = probe.cycleSequence.get();
        logsAtClose = probe.logs.entries().size();
        context.close();
        contextClosed = true;
        if (startupThread != null) {
            startupThread.join(TIMEOUT.toMillis());
        }
        require(!context.isActive(), "The production context remained active after close");
    }

    void requireNoFourthCycle() throws Exception {
        boolean fourth = probe.awaitCycleStart(4, FIXED_DELAY.plusMillis(350));
        require(contextClosed
                        && !fourth
                        && probe.cycleSequence.get() == cyclesAtClose
                        && probe.logs.entries().size() == logsAtClose
                        && lifecycleScheduler.isDisposed()
                        && outerSubscription != null
                        && outerSubscription.isDisposed()
                        && atomicReferenceField(lifecycle, "activeSubscription").get() == null,
                "Context close failed to cancel pending cycle 4 and dispose sole timing ownership");
    }

    void requireCycleEvidence(DataTable observations) {
        List<Map<String, String>> rows = observations.asMaps(String.class, String.class);
        require(rows.size() == 3, "Cycle evidence must contain exactly three bounded rows");
        List<CycleOutcome> outcomes = List.of(
                CycleOutcome.FAILED_SAFELY, CycleOutcome.COMPLETED, CycleOutcome.EMPTY);
        List<TerminalSignal> signals = List.of(
                TerminalSignal.ERROR, TerminalSignal.COMPLETE, TerminalSignal.COMPLETE);
        List<List<CandidateLabel>> attempts = List.of(
                List.of(CandidateLabel.A, CandidateLabel.B),
                List.of(CandidateLabel.B, CandidateLabel.C),
                List.of());
        List<List<CandidateLabel>> ready = List.of(
                List.of(CandidateLabel.A),
                List.of(CandidateLabel.B, CandidateLabel.C),
                List.of());
        for (int index = 0; index < rows.size(); index++) {
            MutableCycle cycle = probe.cycle(index + 1);
            Map<String, String> row = rows.get(index);
            require(Integer.toString(index + 1).equals(row.get("cycle"))
                            && Integer.toString(cycle.lookupSubscriptions.get())
                                    .equals(row.get("lookup subscriptions"))
                            && parseLabels(row.get("completion attempts"))
                                    .equals(attempts.get(index))
                            && parseLabels(row.get("READY results")).equals(ready.get(index))
                            && terminalText(signals.get(index))
                                    .equals(row.get("actual batch terminal"))
                            && outcomes.get(index).name()
                                    .equals(row.get("sanitized outcome class")),
                    "Cycle evidence changed for cycle " + (index + 1));
        }
    }

    void requireGlobalTotals(DataTable totals) {
        Map<String, String> values = totals.asMap(String.class, String.class);
        require("1".equals(values.get("matching ready events"))
                        && "1".equals(values.get("outer recurring subscriptions"))
                        && "3".equals(values.get("cycles started"))
                        && "5".equals(values.get("cold lookup Mono subscriptions"))
                        && "1".equals(values.get("candidate A completion attempts"))
                        && "2".equals(values.get("candidate B completion attempts"))
                        && "1".equals(values.get("candidate C completion attempts"))
                        && "8".equals(values.get("current stable-parent authorizations"))
                        && "4".equals(values.get("real UUID-only JGit verifications"))
                        && "3".equals(values.get("committed and emitted READY results"))
                        && "1".equals(values.get("maximum candidate completions in flight"))
                        && "0".equals(values.get("overlapping cycles"))
                        && "0".equals(values.get("deadline outcomes"))
                        && probe.readyEvents.get() == 1
                        && probe.cycleSequence.get() == 3
                        && probe.lookupSubscriptions.get() == 5
                        && probe.attempts(CandidateLabel.A) == 1
                        && probe.attempts(CandidateLabel.B) == 2
                        && probe.attempts(CandidateLabel.C) == 1
                        && probe.authorizationCalls.get() == 8
                        && probe.gitVerifications.get() == 4
                        && probe.totalReadyResults.get() == 3
                        && probe.maxCompletionsInFlight.get() == 1
                        && probe.maxCyclesInFlight.get() == 1
                        && probe.deadlineOutcomes.get() == 0,
                "The exact global batch totals changed");
    }

    void requireFinalAuthorities(DataTable authorities) throws Exception {
        List<Map<String, String>> rows = authorities.asMaps(String.class, String.class);
        require(rows.size() == 6
                        && rows.stream().map(row -> row.get("retained authority")).toList()
                                .equals(List.of(
                                        "Repository aggregates",
                                        "stable sibling reservations",
                                        "creator direct Repository grants",
                                        "contract-version-1 creation WAL rows",
                                        "UUID-addressed hosted repositories",
                                        "committed and emitted READY results")),
                "The final authority declaration changed");
        requireGlobalDatabaseCounts(true);
        for (CandidateFixture fixture : SQL_ORDER) {
            requireReadySnapshot(fixture, readCreationSnapshot(fixture));
        }
        requireOnlyExpectedHostedDirectories();
        require(hostedBaselines.equals(readAllHostedSnapshots())
                        && probe.totalReadyResults.get() == 3,
                "Final hosted identities, bytes, or committed READY results changed");
    }

    void requireNoExcludedEffects() throws Exception {
        require(fixtureInsertions.get() == 3
                        && excludedBaseline.equals(readExcludedSnapshot())
                        && hostedBaselines.equals(readAllHostedSnapshots())
                        && noDurableSchedulingTable()
                        && probe.attempts(CandidateLabel.A) == 1
                        && probe.attempts(CandidateLabel.B) == 2
                        && probe.attempts(CandidateLabel.C) == 1,
                "Reconciliation repeated begin/provisioning or introduced an excluded effect");
    }

    void requireEvidenceNotAuthority() throws Exception {
        require(probe.deadlineOutcomes.get() == 0
                        && probe.maxCyclesInFlight.get() == 1
                        && noDurableSchedulingTable()
                        && Stream.of(lifecycle.getClass().getDeclaredFields())
                                .noneMatch(field -> Map.class.isAssignableFrom(field.getType())
                                        || java.util.Collection.class.isAssignableFrom(field.getType())
                                        || AtomicInteger.class.isAssignableFrom(field.getType()))
                        && noRejectedLifecycleSymbols(),
                "Timing/evidence became recovery authority or bypassed the whole-source fence");
    }

    void requireSanitizedLogs() {
        List<CycleLog> logs = probe.logs.entries();
        require(logs.size() == 3
                        && Level.WARN.equals(logs.get(0).level())
                        && FAILED_LOG.equals(logs.get(0).message())
                        && Level.INFO.equals(logs.get(1).level())
                        && COMPLETED_LOG.equals(logs.get(1).message())
                        && Level.INFO.equals(logs.get(2).level())
                        && EMPTY_LOG.equals(logs.get(2).message())
                        && logs.stream().noneMatch(CycleLog::hasThrowable),
                "Operational output did not contain only FAILED_SAFELY, COMPLETED, and EMPTY");
        String rendered = logs.stream().map(CycleLog::message)
                .collect(java.util.stream.Collectors.joining("\n"));
        List<String> forbidden = new ArrayList<>(List.of(
                dataDirectory.toString(), jdbcUrl, "SELECT ", "credential", "exception",
                "scheduler", "maximum", "candidate", "count"));
        for (CandidateFixture fixture : SQL_ORDER) {
            forbidden.add(fixture.idempotencyKey().toString());
            forbidden.add(fixture.repositoryId().toString());
            forbidden.add(fixture.principalId().toString());
            forbidden.add(fixture.parentGroupId().toString());
            forbidden.add(fixture.name());
            forbidden.add(fixture.route());
            forbidden.add(fixture.hostedDirectoryName());
        }
        require(forbidden.stream().noneMatch(rendered::contains),
                "Operational logs exposed private batch or repository detail");
    }

    void requirePromotedStatusPrecondition() throws Exception {
        Path root = projectRoot();
        Path featurePath = root.resolve(FEATURE_PATH);
        require(Files.isRegularFile(featurePath, LinkOption.NOFOLLOW_LINKS),
                "The canonical Repository feature source is absent");
        String feature = Files.readString(featurePath, StandardCharsets.UTF_8);
        String scenarioBlock = extractRequirementScenarioBlock(feature);
        String promotedHeader = "  " + PROMOTED_REQUIREMENT_TAG_LINE + "\n  "
                + PROMOTED_SCENARIO_TITLE + "\n";
        String scenarioBlockSha256 =
                sha256(scenarioBlock.getBytes(StandardCharsets.UTF_8));
        require(scenarioBlock.startsWith(promotedHeader)
                        && PROMOTED_SCENARIO_BLOCK_SHA256.equals(scenarioBlockSha256)
                        && configurationMatrix.pass(),
                "The exact promoted REQ-REPO-011 tag, title, scoped block, or real configuration matrix changed");
        requirePinnedGitBlob(
                root, BASELINE_DOCUMENT_COMMIT, BASELINE_PATH, BASELINE_SHA256,
                "immutable REQ-REPO-011 promotion-evidence document");
        requirePinnedFile(root.resolve(TECHNICAL_MANIFEST_PATH), TECHNICAL_MANIFEST_SHA256,
                "REQ-REPO-011 technical manifest");
        requirePinnedFile(root.resolve(COVERAGE_MANIFEST_PATH), COVERAGE_MANIFEST_SHA256,
                "REQ-REPO-011 aggregate coverage manifest");
        requirePinnedFile(root.resolve(RED_RECEIPT_PATH), RED_RECEIPT_SHA256,
                "REQ-REPO-011 fully bound RED receipt");
        requirePinnedFile(root.resolve(RED_LOG_PATH), RED_LOG_SHA256,
                "REQ-REPO-011 fully bound RED log");
    }

    void requireMeaningfulRuntimeEvidence() {
        require(contextClosed
                        && probe.readyEvents.get() == 1
                        && probe.cycleSequence.get() == 3
                        && probe.lookupSubscriptions.get() == 5
                        && probe.totalReadyResults.get() == 3
                        && probe.faultSignals.get() == 1,
                "Parser, inventory, or dry-run evidence replaced real runtime acceptance");
    }

    void requireFocusedExclusions() {
        require(contextClosed
                        && SQL_ORDER.size() == 3
                        && MAXIMUM_CANDIDATES == 2
                        && probe.faultSignals.get() == 1
                        && probe.deadlineOutcomes.get() == 0
                        && probe.cycle(1).outcome == CycleOutcome.FAILED_SAFELY
                        && probe.cycle(2).outcome == CycleOutcome.COMPLETED
                        && probe.cycle(3).outcome == CycleOutcome.EMPTY,
                "Focused evidence was broadened into an excluded behavior claim");
    }

    void requireBroadExclusions() {
        require(contextClosed
                        && ProcessHandle.current().descendants().noneMatch(process ->
                                process.info().command().orElse("").contains("req-repo-011"))
                        && probe.cycles.size() == 3,
                "The in-process single-context evidence escaped its declared boundary");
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
        for (SqliteLocalCredentialExchangeRepository store : authorizationStores) {
            store.close();
        }
        authorizationStores.clear();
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
                "reqRepo011ObservedAuthorization",
                GroupCatalogAuthorizationPort.class,
                probe::observedAuthorization,
                definition -> definition.setAutowireCandidate(false));
        generic.registerBean(
                "reqRepo011ObservedCompletionUseCase",
                OnlineVanillaRepositoryCompletionUseCase.class,
                () -> probe.observedCompletionUseCase(generic),
                definition -> definition.setPrimary(true));
        generic.registerBean(
                "reqRepo011ObservedDiscovery",
                PendingOnlineVanillaRepositoryReconciliationPort.class,
                () -> probe.observedDiscovery(generic),
                definition -> definition.setPrimary(true));
    }

    private void prepareBeforeReady(ConfigurableApplicationContext applicationContext) {
        context = applicationContext;
        try {
            probe.logs.attach();
            SqliteNamespaceCatalogAdapter catalog =
                    context.getBean(SqliteNamespaceCatalogAdapter.class);
            catalog.initialize().block(TIMEOUT);
            context.getBean(SqliteOnlineVanillaRepositoryCompletionTransaction.class)
                    .initialize()
                    .block(TIMEOUT);
            insertStableParents();
            insertExactCandidateFixtures();
            LocalBareHostedRepositoryProvisioningAdapter hosted =
                    context.getBean(LocalBareHostedRepositoryProvisioningAdapter.class);
            for (CandidateFixture fixture : INSERTION_ORDER) {
                hosted.provisionAndVerifyEmpty(fixture.repositoryId()).block(TIMEOUT);
            }
            recoverySnapshots = readAllCreationSnapshots();
            for (CandidateFixture fixture : SQL_ORDER) {
                requireRecoverySnapshot(fixture, recoverySnapshots.get(fixture.label()));
            }
            requireGlobalDatabaseCounts(false);
            excludedBaseline = readExcludedSnapshot();
            requireOnlyExpectedHostedDirectories();
            for (CandidateFixture fixture : SQL_ORDER) {
                requireHostedRepositoryShape(fixture);
            }
            hostedBaselines = readAllHostedSnapshots();
            probe.resetRuntimeEvidence();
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
                Map.entry(RECONCILIATION_PREFIX + ".fixed-delay", "PT3S"),
                Map.entry(RECONCILIATION_PREFIX + ".maximum-cycle-duration", "PT30S"),
                Map.entry(RECONCILIATION_PREFIX + ".maximum-candidates-per-cycle", "2"),
                Map.entry(RECONCILIATION_PREFIX + ".timing.thread-cap", "1"),
                Map.entry(RECONCILIATION_PREFIX + ".timing.queue-cap", "1"));
    }

    private void initializeAuthorizationAuthorities() throws Exception {
        for (CandidateFixture fixture : SQL_ORDER) {
            Path directory = dataDirectory.resolve("identity-" + fixture.label().name().toLowerCase(Locale.ROOT));
            Files.createDirectory(directory);
            Files.setPosixFilePermissions(directory, OWNER_DIRECTORY_PERMISSIONS);
            initializeLocalInstallation(
                    directory,
                    fixture.principalId(),
                    "candidate-" + fixture.label().name().toLowerCase(Locale.ROOT));
            SqliteLocalCredentialExchangeRepository store =
                    new SqliteLocalCredentialExchangeRepository(directory, THREAD_CAP, QUEUE_CAP);
            authorizationStores.add(store);
            authorizationDelegates.put(
                    fixture.principalId(), new LocalGroupCatalogAuthorizationPort(store));
        }
    }

    private static void initializeLocalInstallation(
            Path directory, UUID principal, String username) {
        try (SqliteLocalAdministratorRepository repository =
                new SqliteLocalAdministratorRepository(directory, THREAD_CAP, QUEUE_CAP)) {
            LocalAdministratorRecord administrator = new LocalAdministratorRecord(
                    principal, username, LOCAL_ADMIN_CREDENTIAL_PHC);
            LocalAdministratorRecord stored = repository.initialize(administrator)
                    .block(TIMEOUT);
            require(administrator.equals(stored),
                    "The real LOCAL installation changed its administrator");
        }
        InstallationSigningKeyStore signingKeys = new InstallationSigningKeyStore(directory);
        require(!signingKeys.material().kid().isBlank(),
                "A real LOCAL installation signing key is unavailable");
    }

    private void insertStableParents() throws SQLException {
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

                stable.setString(1, ROOT_GROUP_ID.toString());
                stable.setString(2, "engineering");
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, "engineering");
                require(stable.executeUpdate() == 1, "Cannot seed the stable root group");

                for (CandidateFixture fixture : SQL_ORDER) {
                    String slug = fixture.route().split("/")[1];
                    legacy.setString(1, "engineering/" + slug);
                    legacy.setString(2, "engineering");
                    require(legacy.executeUpdate() == 1,
                            "Cannot seed migrated parent " + fixture.label());

                    stable.setString(1, fixture.parentGroupId().toString());
                    stable.setString(2, slug);
                    stable.setString(3, ROOT_GROUP_ID.toString());
                    stable.setString(4, ROOT_GROUP_ID.toString());
                    stable.setString(5, "engineering/" + slug);
                    require(stable.executeUpdate() == 1,
                            "Cannot seed stable parent " + fixture.label());

                    reservation.setString(1, ROOT_GROUP_ID.toString());
                    reservation.setString(2, slug);
                    reservation.setString(3, fixture.parentGroupId().toString());
                    require(reservation.executeUpdate() == 1,
                            "Cannot seed stable parent reservation " + fixture.label());
                }
            }
            connection.commit();
        }
    }

    private void insertExactCandidateFixtures() throws SQLException {
        for (CandidateFixture fixture : INSERTION_ORDER) {
            try (Connection connection = open()) {
                connection.setAutoCommit(false);
                try (PreparedStatement aggregate = connection.prepareStatement("""
                                INSERT INTO namespace_repository_catalog(
                                    repository_id, parent_group_id, repository_name,
                                    repository_kind, repository_state)
                                VALUES (?, ?, ?, 'VANILLA', 'RECOVERY_REQUIRED')
                                """);
                        PreparedStatement reservation = connection.prepareStatement("""
                                INSERT INTO namespace_stable_sibling_reservation(
                                    parent_group_id, admitted_name, owner_type, owner_id)
                                VALUES (?, ?, 'REPOSITORY', ?)
                                """);
                        PreparedStatement grant = connection.prepareStatement("""
                                INSERT INTO current_repository_permission_grant(
                                    principal_id, repository_id, permission)
                                VALUES (?, ?, ?)
                                """);
                        PreparedStatement wal = connection.prepareStatement("""
                                INSERT INTO vanilla_repository_creation_wal(
                                    idempotency_key, contract_version, request_fingerprint,
                                    principal_id, parent_group_id, repository_name,
                                    repository_kind, repository_id, canonical_route,
                                    status, result_repository_state, revision, blocked_reason)
                                VALUES (?, 1, ?, ?, ?, ?, 'VANILLA', ?, ?,
                                        'INTENT', 'RECOVERY_REQUIRED', 1, NULL)
                                """)) {
                    aggregate.setString(1, fixture.repositoryId().toString());
                    aggregate.setString(2, fixture.parentGroupId().toString());
                    aggregate.setString(3, fixture.name());
                    require(aggregate.executeUpdate() == 1,
                            "Cannot insert Repository fixture " + fixture.label());

                    reservation.setString(1, fixture.parentGroupId().toString());
                    reservation.setString(2, fixture.name());
                    reservation.setString(3, fixture.repositoryId().toString());
                    require(reservation.executeUpdate() == 1,
                            "Cannot insert reservation fixture " + fixture.label());

                    for (String permission : List.of("REPOSITORY_READ", "REPOSITORY_PUSH")) {
                        grant.setString(1, fixture.principalId().toString());
                        grant.setString(2, fixture.repositoryId().toString());
                        grant.setString(3, permission);
                        require(grant.executeUpdate() == 1,
                                "Cannot insert direct grant fixture " + fixture.label());
                    }

                    wal.setString(1, fixture.idempotencyKey().toString());
                    wal.setString(2, fixture.fingerprint());
                    wal.setString(3, fixture.principalId().toString());
                    wal.setString(4, fixture.parentGroupId().toString());
                    wal.setString(5, fixture.name());
                    wal.setString(6, fixture.repositoryId().toString());
                    wal.setString(7, fixture.route());
                    require(wal.executeUpdate() == 1,
                            "Cannot insert WAL fixture " + fixture.label());
                }
                connection.commit();
                fixtureInsertions.incrementAndGet();
            }
        }
    }

    private CreationSnapshot readCreationSnapshot(CandidateFixture fixture) throws SQLException {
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
                statement.setString(1, fixture.repositoryId().toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "Repository aggregate is absent for " + fixture.label());
                    aggregate = new AggregateSnapshot(
                            result.getString(1), result.getString(2), result.getString(3),
                            result.getString(4), result.getString(5));
                    require(!result.next(), "Repository aggregate is duplicated for " + fixture.label());
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT parent_group_id, admitted_name, owner_type, owner_id
                    FROM namespace_stable_sibling_reservation
                    WHERE parent_group_id = ? AND admitted_name = ?
                    """)) {
                statement.setString(1, fixture.parentGroupId().toString());
                statement.setString(2, fixture.name());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "Stable reservation is absent for " + fixture.label());
                    reservation = new ReservationSnapshot(
                            result.getString(1), result.getString(2),
                            result.getString(3), result.getString(4));
                    require(!result.next(), "Stable reservation is duplicated for " + fixture.label());
                }
            }
            try (PreparedStatement statement = connection.prepareStatement("""
                    SELECT principal_id, permission
                    FROM current_repository_permission_grant
                    WHERE repository_id = ? ORDER BY principal_id, permission
                    """)) {
                statement.setString(1, fixture.repositoryId().toString());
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
                statement.setString(1, fixture.idempotencyKey().toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "Creation WAL is absent for " + fixture.label());
                    wal = new WalSnapshot(
                            result.getString(1), result.getInt(2), result.getString(3),
                            result.getString(4), result.getString(5), result.getString(6),
                            result.getString(7), result.getString(8), result.getString(9),
                            result.getString(10), result.getString(11), result.getLong(12),
                            result.getString(13));
                    require(!result.next(), "Creation WAL is duplicated for " + fixture.label());
                }
            }
        }
        return new CreationSnapshot(aggregate, reservation, List.copyOf(grants), wal);
    }

    private Map<CandidateLabel, CreationSnapshot> readAllCreationSnapshots() throws SQLException {
        Map<CandidateLabel, CreationSnapshot> snapshots = new EnumMap<>(CandidateLabel.class);
        for (CandidateFixture fixture : SQL_ORDER) {
            snapshots.put(fixture.label(), readCreationSnapshot(fixture));
        }
        return Map.copyOf(snapshots);
    }

    private void requireRecoverySnapshot(CandidateFixture fixture, CreationSnapshot snapshot) {
        require(snapshot.aggregate().equals(new AggregateSnapshot(
                        fixture.repositoryId().toString(), fixture.parentGroupId().toString(),
                        fixture.name(), "VANILLA", "RECOVERY_REQUIRED"))
                        && snapshot.reservation().equals(new ReservationSnapshot(
                                fixture.parentGroupId().toString(), fixture.name(),
                                "REPOSITORY", fixture.repositoryId().toString()))
                        && Set.copyOf(snapshot.grants()).equals(Set.of(
                                new GrantSnapshot(fixture.principalId().toString(), "REPOSITORY_READ"),
                                new GrantSnapshot(fixture.principalId().toString(), "REPOSITORY_PUSH")))
                        && snapshot.wal().idempotencyKey().equals(fixture.idempotencyKey().toString())
                        && snapshot.wal().contractVersion() == 1
                        && snapshot.wal().requestFingerprint().equals(fixture.fingerprint())
                        && snapshot.wal().principalId().equals(fixture.principalId().toString())
                        && snapshot.wal().parentGroupId().equals(fixture.parentGroupId().toString())
                        && snapshot.wal().repositoryName().equals(fixture.name())
                        && snapshot.wal().repositoryKind().equals("VANILLA")
                        && snapshot.wal().repositoryId().equals(fixture.repositoryId().toString())
                        && snapshot.wal().canonicalRoute().equals(fixture.route())
                        && snapshot.wal().status().equals("INTENT")
                        && snapshot.wal().resultRepositoryState().equals("RECOVERY_REQUIRED")
                        && snapshot.wal().revision() == 1L
                        && snapshot.wal().blockedReason() == null,
                "Candidate " + fixture.label() + " is not exact revision-1 recovery state");
    }

    private void requireReadySnapshot(CandidateFixture fixture, CreationSnapshot snapshot) {
        CreationSnapshot recovery = recoverySnapshots.get(fixture.label());
        require(recovery.aggregate().sameImmutableFacts(snapshot.aggregate())
                        && "READY".equals(snapshot.aggregate().repositoryState())
                        && recovery.reservation().equals(snapshot.reservation())
                        && recovery.grants().equals(snapshot.grants())
                        && recovery.wal().sameFrozenFacts(snapshot.wal())
                        && "COMPLETED".equals(snapshot.wal().status())
                        && "READY".equals(snapshot.wal().resultRepositoryState())
                        && snapshot.wal().revision() == 2L
                        && snapshot.wal().blockedReason() == null,
                "Candidate " + fixture.label() + " is not exact revision-2 READY state");
    }

    private boolean isReadySnapshot(CreationSnapshot snapshot) {
        return "READY".equals(snapshot.aggregate().repositoryState())
                && "COMPLETED".equals(snapshot.wal().status())
                && "READY".equals(snapshot.wal().resultRepositoryState())
                && snapshot.wal().revision() == 2L;
    }

    private void requireGlobalDatabaseCounts(boolean ready) throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT
                          (SELECT COUNT(*) FROM namespace_repository_catalog),
                          (SELECT COUNT(*) FROM namespace_repository_catalog
                           WHERE repository_state = 'READY'),
                          (SELECT COUNT(*) FROM namespace_stable_sibling_reservation
                           WHERE owner_type = 'REPOSITORY'),
                          (SELECT COUNT(*) FROM current_repository_permission_grant),
                          (SELECT COUNT(*) FROM vanilla_repository_creation_wal),
                          (SELECT COUNT(*) FROM vanilla_repository_creation_wal
                           WHERE status = 'COMPLETED'
                             AND result_repository_state = 'READY' AND revision = 2)
                        """)) {
            require(result.next()
                            && result.getInt(1) == 3
                            && result.getInt(2) == (ready ? 3 : 0)
                            && result.getInt(3) == 3
                            && result.getInt(4) == 6
                            && result.getInt(5) == 3
                            && result.getInt(6) == (ready ? 3 : 0)
                            && !result.next(),
                    "The exact global SQLite authority counts changed");
        }
    }

    private List<UUID> queryCandidateOrder() throws SQLException {
        List<UUID> keys = new ArrayList<>();
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT idempotency_key
                        FROM vanilla_repository_creation_wal
                        WHERE contract_version = 1
                          AND repository_kind = 'VANILLA'
                          AND status = 'INTENT'
                          AND result_repository_state = 'RECOVERY_REQUIRED'
                          AND revision = 1
                          AND blocked_reason IS NULL
                        ORDER BY repository_id, idempotency_key
                        """)) {
            while (result.next()) {
                keys.add(UUID.fromString(result.getString(1)));
            }
        }
        return List.copyOf(keys);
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

    private Map<CandidateLabel, HostedPhysicalSnapshot> readAllHostedSnapshots()
            throws Exception {
        Map<CandidateLabel, HostedPhysicalSnapshot> snapshots =
                new EnumMap<>(CandidateLabel.class);
        for (CandidateFixture fixture : SQL_ORDER) {
            snapshots.put(fixture.label(), readHostedSnapshot(fixture));
        }
        return Map.copyOf(snapshots);
    }

    private HostedPhysicalSnapshot readHostedSnapshot(CandidateFixture fixture)
            throws Exception {
        Path repository = hostedRoot.resolve(fixture.hostedDirectoryName());
        List<HostedPathSnapshot> entries;
        try (Stream<Path> paths = Files.walk(repository)) {
            entries = paths.sorted(Comparator.comparing(path -> repository.relativize(path).toString()))
                    .map(path -> hostedPathSnapshot(repository, path))
                    .toList();
        }
        return new HostedPhysicalSnapshot(entries);
    }

    private static HostedPathSnapshot hostedPathSnapshot(Path root, Path path) {
        String relative = root.relativize(path).toString();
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

    private void requireHostedRepositoryShape(CandidateFixture fixture) throws Exception {
        Path path = hostedRoot.resolve(fixture.hostedDirectoryName());
        require(Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)
                        && !Files.isSymbolicLink(path),
                "Hosted repository is absent or symbolic for " + fixture.label());
        try (org.eclipse.jgit.lib.Repository repository = new FileRepositoryBuilder()
                .setGitDir(path.toFile())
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
                                    .getRefsByPrefix(Constants.R_REFS).isEmpty(),
                    "Hosted repository shape changed for " + fixture.label());
            try (Stream<Path> objects = Files.walk(path.resolve(Constants.OBJECTS))) {
                require(objects.noneMatch(candidate -> Files.isRegularFile(
                                candidate, LinkOption.NOFOLLOW_LINKS)),
                        "Hosted repository contains a tenant object for " + fixture.label());
            }
        }
    }

    private void requireOnlyExpectedHostedDirectories() throws Exception {
        List<String> expected = SQL_ORDER.stream()
                .map(CandidateFixture::hostedDirectoryName).sorted().toList();
        try (Stream<Path> children = Files.list(hostedRoot)) {
            require(children.map(path -> path.getFileName().toString())
                            .sorted().toList().equals(expected),
                    "Hosted storage contains a duplicate or unknown directory");
        }
    }

    private boolean readyStateIsCommitted(CandidateFixture fixture) {
        try {
            return isReadySnapshot(readCreationSnapshot(fixture));
        } catch (SQLException failure) {
            throw new AssertionError("Cannot observe durable READY state", failure);
        }
    }

    private boolean explainQueryUsesReconciliationIndex(String sql) throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("EXPLAIN QUERY PLAN " + sql)) {
            while (result.next()) {
                String detail = result.getString("detail");
                if (detail != null
                        && detail.contains("vanilla_repository_creation_reconciliation")) {
                    return true;
                }
            }
            return false;
        }
    }

    private boolean noDurableSchedulingTable() throws SQLException {
        try (Connection connection = open();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name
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

    private int configuredMaximumFromContext() {
        try {
            LocalAuthenticationProperties properties =
                    context.getBean(LocalAuthenticationProperties.class);
            Method effective = LocalAuthenticationProperties.class.getDeclaredMethod(
                    "effectiveVanillaRepositoryReconciliation");
            effective.setAccessible(true);
            return maximumFromSchedule(effective.invoke(properties));
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect effective reconciliation configuration", failure);
        }
    }

    private static ConfigurationMatrix evaluateConfigurationMatrix() {
        Integer wholeOmitted = null;
        try {
            LocalAuthenticationProperties properties = new LocalAuthenticationProperties(
                    false, null, null, null, null, null, null, null, null, null);
            Method effective = LocalAuthenticationProperties.class.getDeclaredMethod(
                    "effectiveVanillaRepositoryReconciliation");
            effective.setAccessible(true);
            wholeOmitted = maximumFromSchedule(effective.invoke(properties));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // Recorded as a matrix defect and asserted only after the semantic RED boundary.
        }
        Integer explicitOmitted = bindMaximum(null);
        Integer explicitOne = bindMaximum("1");
        Integer explicitTwo = bindMaximum("2");
        boolean nonIntegerRejected = bindingRejected("two");
        boolean zeroRejected = bindingRejected("0");
        boolean thirtyThreeRejected = bindingRejected("33");
        boolean overflowRejected = bindingRejected("2147483648");
        return new ConfigurationMatrix(
                wholeOmitted,
                explicitOmitted,
                explicitOne,
                explicitTwo,
                nonIntegerRejected,
                zeroRejected,
                thirtyThreeRejected,
                overflowRejected);
    }

    private static Integer bindMaximum(String maximum) {
        try {
            Object schedule = bindSchedule(maximum);
            return maximumFromSchedule(schedule);
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private static boolean bindingRejected(String maximum) {
        try {
            bindSchedule(maximum);
            return false;
        } catch (RuntimeException failure) {
            return true;
        }
    }

    private static Object bindSchedule(String maximum) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("schedule.fixed-delay", "PT3S");
        values.put("schedule.maximum-cycle-duration", "PT30S");
        values.put("schedule.timing.thread-cap", "1");
        values.put("schedule.timing.queue-cap", "1");
        if (maximum != null) {
            values.put("schedule.maximum-candidates-per-cycle", maximum);
        }
        Binder binder = new Binder(new MapConfigurationPropertySource(values));
        return binder.bind(
                        "schedule",
                        Bindable.of(LocalAuthenticationProperties.ReconciliationSchedule.class))
                .orElseThrow(() -> new IllegalStateException("Explicit schedule did not bind"));
    }

    private static int maximumFromSchedule(Object schedule) {
        try {
            Method maximum = schedule.getClass().getMethod("maximumCandidatesPerCycle");
            Object value = maximum.invoke(schedule);
            return ((Number) value).intValue();
        } catch (ReflectiveOperationException | ClassCastException failure) {
            throw new IllegalStateException("Production schedule has no batch maximum", failure);
        }
    }

    private boolean noRejectedReactiveSymbols() throws Exception {
        String reconciler = new String(
                classBytes(VanillaRepositoryStartupReconciler.class),
                StandardCharsets.ISO_8859_1);
        return Stream.of(
                        "collectList", "flatMapSequential", "concatMapDelayError",
                        "retryWhen", "retryBackoff", "parallel", "subscribe", "blockLast")
                .noneMatch(reconciler::contains);
    }

    private boolean noRejectedLifecycleSymbols() throws Exception {
        String symbols = new String(
                classBytes(VanillaRepositoryStartupReconciliationLifecycle.class),
                StandardCharsets.ISO_8859_1);
        return Stream.of(
                        "schedulePeriodically", "retryWhen", "retryBackoff",
                        "collectList", "interval")
                .noneMatch(symbols::contains);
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

    private static CandidateFixture fixture(String label) {
        try {
            return switch (CandidateLabel.valueOf(label)) {
                case A -> A;
                case B -> B;
                case C -> C;
            };
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError("Unknown candidate label " + label, failure);
        }
    }

    private static List<CandidateLabel> parseLabels(String text) {
        if (text == null || "none".equals(text)) {
            return List.of();
        }
        return Stream.of(text.split(","))
                .map(String::trim)
                .map(CandidateLabel::valueOf)
                .toList();
    }

    private static String terminalText(TerminalSignal signal) {
        return switch (signal) {
            case ERROR -> "onError";
            case COMPLETE -> "onComplete";
        };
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

    private static String extractRequirementScenarioBlock(String feature) {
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
        require(targetTagLines == 1,
                "The canonical feature must contain exactly one REQ-REPO-011 tag line");
        return feature.substring(start, end);
    }

    private static boolean isRequirementTagLine(List<String> tags) {
        return !tags.isEmpty()
                && tags.stream().allMatch(tag -> tag.startsWith("@"))
                && tags.stream().anyMatch(tag -> tag.startsWith("@REQ-"));
    }

    private static void requirePinnedFile(
            Path path, String expectedSha256, String subject) throws Exception {
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
                        && expectedSha256.equals(sha256(Files.readAllBytes(path))),
                "The pinned " + subject + " changed");
    }

    private static void requirePinnedGitBlob(
            Path root,
            String documentCommit,
            String documentPath,
            String expectedSha256,
            String subject)
            throws Exception {
        byte[] blob = gitBlob(root, documentCommit, documentPath);
        require(expectedSha256.equals(sha256(blob)), "The pinned " + subject + " changed");
    }

    private static byte[] gitBlob(Path root, String documentCommit, String documentPath)
            throws IOException {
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
            throw new IOException(
                    "Interrupted while reading the promotion-evidence document",
                    interrupted);
        }
    }

    private static String normalizeSql(String sql) {
        return sql.replaceAll("\\s+", " ").trim().toUpperCase(Locale.ROOT);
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

    private static Disposable disposableField(Object target, String fieldName) {
        Object value = atomicReferenceField(target, fieldName).get();
        require(value == null || value instanceof Disposable,
                "Lifecycle subscription field is not Disposable");
        return (Disposable) value;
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

    private static Duration durationField(Object target, String fieldName) {
        try {
            Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            Object value = field.get(target);
            require(value instanceof Duration,
                    "Lifecycle field is not a Duration: " + fieldName);
            return (Duration) value;
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("Cannot inspect lifecycle duration", failure);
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

    private static long countOccurrences(List<ObservedEvent> events, EventType type) {
        return events.stream().filter(event -> event.type() == type).count();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class PreReadyPreparationListener
            implements ApplicationListener<ApplicationStartedEvent>, Ordered {

        private final BoundedBatchRepositoryReconciliationHarness harness;

        private PreReadyPreparationListener(BoundedBatchRepositoryReconciliationHarness harness) {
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

        private final BoundedBatchRepositoryReconciliationHarness harness;
        private final Object cycleMonitor = new Object();
        private final AtomicLong eventSequence = new AtomicLong();
        private final AtomicBoolean faultArmed = new AtomicBoolean();
        private final AtomicInteger faultSignals = new AtomicInteger();
        private final AtomicInteger readyEvents = new AtomicInteger();
        private final AtomicInteger cycleSequence = new AtomicInteger();
        private final AtomicInteger currentCycle = new AtomicInteger();
        private final AtomicInteger activeCycles = new AtomicInteger();
        private final AtomicInteger maxCyclesInFlight = new AtomicInteger();
        private final AtomicInteger lookupCalls = new AtomicInteger();
        private final AtomicInteger lookupSubscriptions = new AtomicInteger();
        private final AtomicInteger activeLookups = new AtomicInteger();
        private final AtomicInteger maxLookupsInFlight = new AtomicInteger();
        private final AtomicInteger activeCompletions = new AtomicInteger();
        private final AtomicInteger maxCompletionsInFlight = new AtomicInteger();
        private final AtomicInteger authorizationCalls = new AtomicInteger();
        private final AtomicInteger gitVerifications = new AtomicInteger();
        private final AtomicInteger totalReadyResults = new AtomicInteger();
        private final AtomicInteger deadlineOutcomes = new AtomicInteger();
        private final Map<CandidateLabel, AtomicInteger> attemptTotals =
                new EnumMap<>(CandidateLabel.class);
        private final ConcurrentHashMap<Integer, MutableCycle> cycles =
                new ConcurrentHashMap<>();
        private final AtomicReference<Attempt> activeAttempt = new AtomicReference<>();
        private final ReconciliationLogCapture logs = new ReconciliationLogCapture(this);
        private final CountDownLatch readyObserved = new CountDownLatch(1);
        private volatile long readyNanos;
        private volatile ConfigurableApplicationContext readyContext;
        private volatile PendingOnlineVanillaRepositoryReconciliationPort observedDiscovery;
        private volatile SqlitePendingOnlineVanillaRepositoryReconciliationAdapter realDiscovery;
        private volatile OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase;
        private volatile SqliteOnlineVanillaRepositoryCompletionTransaction realCompletion;
        private volatile LocalHostedRepositoryReadinessAcl realHostedReadiness;

        private ReconciliationProbe(BoundedBatchRepositoryReconciliationHarness harness) {
            this.harness = harness;
            for (CandidateLabel label : CandidateLabel.values()) {
                attemptTotals.put(label, new AtomicInteger());
            }
        }

        private GroupCatalogAuthorizationPort observedAuthorization() {
            return (principal, parent) -> Mono.defer(() -> {
                UUID principalId = canonicalUuid(principal, "authorization principal");
                GroupCatalogAuthorizationPort delegate =
                        harness.authorizationDelegates.get(principalId);
                require(delegate != null,
                        "No real current authorization authority for retained principal");
                Attempt attempt = activeAttempt.get();
                if (attempt != null) {
                    require(attempt.fixture.principalId().equals(principalId)
                                    && attempt.fixture.parentGroupId()
                                            .equals(parent.value()),
                            "Authorization did not use the reloaded principal and stable parent");
                    authorizationCalls.incrementAndGet();
                    add(attempt.cycle, EventType.AUTHORIZATION_REQUESTED, attempt.fixture.label());
                }
                return delegate.resolveCurrentPrincipalCapabilities(principal, parent)
                        .doOnNext(capabilities -> {
                            require(capabilities.contains(REQUIRED_CAPABILITY),
                                    "Real current authorization denied retained candidate");
                            if (attempt != null) {
                                add(attempt.cycle,
                                        EventType.AUTHORIZATION_RESOLVED,
                                        attempt.fixture.label());
                            }
                        });
            });
        }

        private OnlineVanillaRepositoryCompletionUseCase observedCompletionUseCase(
                GenericApplicationContext generic) {
            GroupCatalogAuthorizationPort authorization =
                    generic.getBean("reqRepo011ObservedAuthorization",
                            GroupCatalogAuthorizationPort.class);
            realCompletion = generic.getBean(
                    SqliteOnlineVanillaRepositoryCompletionTransaction.class);
            realHostedReadiness = generic.getBean(LocalHostedRepositoryReadinessAcl.class);

            OnlineVanillaRepositoryCompletionIntentPort intent = key -> Mono.defer(() -> {
                CandidateFixture fixture = BY_KEY.get(key);
                require(fixture != null, "Completion received an unknown candidate key");
                int cycle = currentCycle.get();
                require(cycle > 0, "Completion began outside an observed cycle");
                int ordinal = attemptTotals.get(fixture.label()).incrementAndGet();
                Attempt attempt = new Attempt(cycle, fixture, ordinal);
                require(activeAttempt.compareAndSet(null, attempt),
                        "Candidate completions overlapped");
                int inFlight = activeCompletions.incrementAndGet();
                maxCompletionsInFlight.accumulateAndGet(inFlight, Math::max);
                MutableCycle receipt = cycle(cycle);
                receipt.completionAttempts.add(fixture.label());
                add(cycle, EventType.INTENT_LOAD_REQUESTED, fixture.label());
                return realCompletion.loadExactIntent(key)
                        .doOnNext(loaded -> {
                            require(loaded.idempotencyKey().equals(fixture.idempotencyKey())
                                            && loaded.principalId().equals(fixture.principalId())
                                            && loaded.parentGroupId().value()
                                                    .equals(fixture.parentGroupId())
                                            && loaded.repositoryId().value()
                                                    .equals(fixture.repositoryId()),
                                    "Real intent reload changed retained candidate facts");
                            add(cycle, EventType.INTENT_LOADED, fixture.label());
                        });
            });

            OnlineVanillaHostedRepositoryReadinessPort hosted = repositoryId -> Mono.defer(() -> {
                Attempt attempt = requireActiveAttempt();
                require(attempt.fixture.repositoryId().equals(repositoryId.value()),
                        "JGit received anything other than the candidate RepositoryId");
                add(attempt.cycle, EventType.GIT_REQUESTED, attempt.fixture.label());
                return realHostedReadiness.provisionAndVerifyEmpty(repositoryId)
                        .doOnNext(ignored -> {
                            gitVerifications.incrementAndGet();
                            add(attempt.cycle,
                                    EventType.GIT_VERIFIED,
                                    attempt.fixture.label());
                        });
            });

            OnlineVanillaRepositoryCompletionPort completion = request -> Mono.defer(() -> {
                Attempt attempt = requireActiveAttempt();
                CandidateFixture fixture = attempt.fixture;
                require(request.intent().idempotencyKey().equals(fixture.idempotencyKey()),
                        "Completion request changed candidate identity");
                if (fixture.label() == CandidateLabel.B
                        && attempt.ordinal == 1
                        && faultArmed.compareAndSet(true, false)) {
                    faultSignals.incrementAndGet();
                    add(attempt.cycle, EventType.CONTROLLED_ERROR, fixture.label());
                    markSourceTerminal(attempt.cycle, TerminalSignal.ERROR);
                    return Mono.<OnlineVanillaRepositoryCompletionPort.Result>error(
                                    new ControlledAcceptanceFault())
                            .doFinally(ignored -> finishAttempt(attempt));
                }
                add(attempt.cycle, EventType.REAL_COMPLETION_REQUESTED, fixture.label());
                return realCompletion.complete(request)
                        .doOnEach(signal -> {
                            if (signal.isOnNext()) {
                                require(harness.readyStateIsCommitted(fixture),
                                        "READY result preceded the real SQLite commit");
                                cycle(attempt.cycle).readyLabels.add(fixture.label());
                                cycle(attempt.cycle).readySnapshots.put(
                                        fixture.label(),
                                        readSnapshotUnchecked(fixture));
                                totalReadyResults.incrementAndGet();
                                add(attempt.cycle, EventType.COMMIT_OBSERVED, fixture.label());
                                add(attempt.cycle, EventType.READY_ON_NEXT, fixture.label());
                            } else if (signal.isOnComplete()) {
                                add(attempt.cycle,
                                        EventType.COMPLETION_ON_COMPLETE,
                                        fixture.label());
                                if (cycle(attempt.cycle).lookupSubscriptions.get()
                                                == MAXIMUM_CANDIDATES
                                        && fixture.label() == CandidateLabel.C) {
                                    markSourceTerminal(
                                            attempt.cycle, TerminalSignal.COMPLETE);
                                }
                            }
                        })
                        .doFinally(ignored -> finishAttempt(attempt));
            });

            observedCompletionUseCase = new OnlineVanillaRepositoryCompletionUseCase(
                    authorization, intent, hosted, completion);
            return observedCompletionUseCase;
        }

        private PendingOnlineVanillaRepositoryReconciliationPort observedDiscovery(
                GenericApplicationContext generic) {
            realDiscovery = generic.getBean(
                    SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.class);
            observedDiscovery = () -> {
                lookupCalls.incrementAndGet();
                CandidateFixture expected = expectedNextCandidate();
                int cycle = ensureCurrentCycle();
                add(cycle, EventType.LOOKUP_GENERATED,
                        expected == null ? null : expected.label());
                return Mono.defer(() -> {
                    MutableCycle receipt = cycle(cycle);
                    receipt.lookupSubscriptions.incrementAndGet();
                    lookupSubscriptions.incrementAndGet();
                    int inFlight = activeLookups.incrementAndGet();
                    maxLookupsInFlight.accumulateAndGet(inFlight, Math::max);
                    add(cycle, EventType.LOOKUP_SUBSCRIBED,
                            expected == null ? null : expected.label());
                    return realDiscovery.findNextCandidate()
                            .doOnRequest(requested -> receipt.lookupRequests.add(requested))
                            .doOnNext(candidate -> {
                                CandidateFixture fixture = BY_KEY.get(candidate.idempotencyKey());
                                require(fixture != null,
                                        "Real discovery emitted an unknown operation key");
                                receipt.candidateLabels.add(fixture.label());
                                add(cycle, EventType.LOOKUP_ON_NEXT, fixture.label());
                            })
                            .doOnSuccess(candidate -> {
                                if (candidate == null) {
                                    add(cycle, EventType.LOOKUP_EMPTY_COMPLETE, null);
                                    markSourceTerminal(cycle, TerminalSignal.COMPLETE);
                                } else {
                                    CandidateFixture fixture = BY_KEY.get(candidate.idempotencyKey());
                                    add(cycle, EventType.LOOKUP_ON_COMPLETE, fixture.label());
                                }
                            })
                            .doFinally(ignored -> activeLookups.decrementAndGet());
                });
            };
            return observedDiscovery;
        }

        private CandidateFixture expectedNextCandidate() {
            try {
                List<UUID> pending = harness.queryCandidateOrder();
                return pending.isEmpty() ? null : BY_KEY.get(pending.getFirst());
            } catch (SQLException failure) {
                throw new AssertionError("Cannot observe next durable candidate", failure);
            }
        }

        private int ensureCurrentCycle() {
            synchronized (cycleMonitor) {
                int current = currentCycle.get();
                if (current > 0) {
                    return current;
                }
                int number = cycleSequence.incrementAndGet();
                int inFlight = activeCycles.incrementAndGet();
                maxCyclesInFlight.accumulateAndGet(inFlight, Math::max);
                MutableCycle cycle = new MutableCycle(number, System.nanoTime(), inFlight);
                require(cycles.putIfAbsent(number, cycle) == null,
                        "A cycle number was reused");
                currentCycle.set(number);
                cycle.started.countDown();
                return number;
            }
        }

        private void acceptLog(ILoggingEvent event) {
            String message = event.getFormattedMessage();
            CycleOutcome outcome;
            if (FAILED_LOG.equals(message)) {
                outcome = CycleOutcome.FAILED_SAFELY;
            } else if (COMPLETED_LOG.equals(message)) {
                outcome = CycleOutcome.COMPLETED;
            } else if (READY_LOG.equals(message)) {
                outcome = CycleOutcome.SINGLE_READY;
            } else if (EMPTY_LOG.equals(message)) {
                outcome = CycleOutcome.EMPTY;
            } else if (message != null && message.contains(DEADLINE_FRAGMENT)) {
                deadlineOutcomes.incrementAndGet();
                outcome = CycleOutcome.DEADLINE_EXCEEDED;
            } else {
                return;
            }
            synchronized (cycleMonitor) {
                int number = currentCycle.get();
                require(number > 0, "Operational outcome appeared outside a cycle");
                MutableCycle cycle = cycle(number);
                cycle.outcome = outcome;
                cycle.logNanos = System.nanoTime();
                if (cycle.sourceTerminalNanos == 0L) {
                    cycle.sourceTerminalNanos = cycle.logNanos;
                    cycle.terminalSignal = outcome == CycleOutcome.FAILED_SAFELY
                            ? TerminalSignal.ERROR
                            : TerminalSignal.COMPLETE;
                }
                currentCycle.set(0);
                activeCycles.decrementAndGet();
                cycle.terminal.countDown();
            }
        }

        private void markSourceTerminal(int cycle, TerminalSignal signal) {
            MutableCycle receipt = cycle(cycle);
            synchronized (receipt) {
                if (receipt.sourceTerminalNanos == 0L) {
                    receipt.sourceTerminalNanos = System.nanoTime();
                    receipt.terminalSignal = signal;
                    add(cycle, EventType.BATCH_SOURCE_TERMINAL, null);
                } else {
                    require(receipt.terminalSignal == signal,
                            "Cycle source reported conflicting terminal signals");
                }
            }
        }

        private Attempt requireActiveAttempt() {
            Attempt attempt = activeAttempt.get();
            require(attempt != null, "Completion collaborator ran outside an attempt");
            return attempt;
        }

        private void finishAttempt(Attempt attempt) {
            activeAttempt.compareAndSet(attempt, null);
            activeCompletions.decrementAndGet();
        }

        private CreationSnapshot readSnapshotUnchecked(CandidateFixture fixture) {
            try {
                return harness.readCreationSnapshot(fixture);
            } catch (SQLException failure) {
                throw new AssertionError("Cannot capture post-commit state", failure);
            }
        }

        private void add(int cycle, EventType type, CandidateLabel label) {
            cycle(cycle).events.add(new ObservedEvent(
                    eventSequence.incrementAndGet(), type, label));
        }

        private boolean before(
                int cycle,
                EventType first,
                CandidateLabel firstLabel,
                int firstOccurrence,
                EventType second,
                CandidateLabel secondLabel,
                int secondOccurrence) {
            List<ObservedEvent> events = cycle(cycle).events;
            return occurrence(events, first, firstLabel, firstOccurrence)
                    < occurrence(events, second, secondLabel, secondOccurrence);
        }

        private static long occurrence(
                List<ObservedEvent> events,
                EventType type,
                CandidateLabel label,
                int occurrence) {
            int seen = 0;
            for (ObservedEvent event : events) {
                if (event.type() == type
                        && Objects.equals(event.label(), label)
                        && ++seen == occurrence) {
                    return event.sequence();
                }
            }
            return Long.MAX_VALUE;
        }

        private int attempts(CandidateLabel label) {
            return attemptTotals.get(label).get();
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

        private void clearPreReadyAuthorizationEvidence() {
            authorizationCalls.set(0);
        }

        private void resetRuntimeEvidence() {
            eventSequence.set(0L);
            faultSignals.set(0);
            cycleSequence.set(0);
            currentCycle.set(0);
            activeCycles.set(0);
            maxCyclesInFlight.set(0);
            lookupCalls.set(0);
            lookupSubscriptions.set(0);
            activeLookups.set(0);
            maxLookupsInFlight.set(0);
            activeCompletions.set(0);
            maxCompletionsInFlight.set(0);
            authorizationCalls.set(0);
            gitVerifications.set(0);
            totalReadyResults.set(0);
            deadlineOutcomes.set(0);
            activeAttempt.set(null);
            cycles.clear();
            for (AtomicInteger attempts : attemptTotals.values()) {
                attempts.set(0);
            }
        }
    }

    private static final class MutableCycle {

        private final int number;
        private final long startNanos;
        private final int inFlightAtStart;
        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch terminal = new CountDownLatch(1);
        private final AtomicInteger lookupSubscriptions = new AtomicInteger();
        private final List<Long> lookupRequests = new CopyOnWriteArrayList<>();
        private final List<CandidateLabel> candidateLabels = new CopyOnWriteArrayList<>();
        private final List<CandidateLabel> completionAttempts = new CopyOnWriteArrayList<>();
        private final List<CandidateLabel> readyLabels = new CopyOnWriteArrayList<>();
        private final Map<CandidateLabel, CreationSnapshot> readySnapshots =
                new ConcurrentHashMap<>();
        private final List<ObservedEvent> events = new CopyOnWriteArrayList<>();
        private volatile long sourceTerminalNanos;
        private volatile long logNanos;
        private volatile TerminalSignal terminalSignal;
        private volatile CycleOutcome outcome;

        private MutableCycle(int number, long startNanos, int inFlightAtStart) {
            this.number = number;
            this.startNanos = startNanos;
            this.inFlightAtStart = inFlightAtStart;
        }
    }

    private static final class ReconciliationLogCapture {

        private static final int MAX_ENTRIES = 6;

        private final ReconciliationProbe probe;
        private final List<CycleLog> entries = new CopyOnWriteArrayList<>();
        private final ReconciliationLogAppender appender;
        private volatile Logger logger;

        private ReconciliationLogCapture(ReconciliationProbe probe) {
            this.probe = probe;
            this.appender = new ReconciliationLogAppender(this);
        }

        private void attach() {
            logger = (Logger) LoggerFactory.getLogger(
                    "works.magrathea.git.bootstrap");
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
            require(entries.size() < MAX_ENTRIES,
                    "Operational evidence exceeded its fixed bound");
            entries.add(new CycleLog(
                    entries.size() + 1,
                    System.nanoTime(),
                    event.getLevel(),
                    message,
                    event.getThrowableProxy() != null));
            probe.acceptLog(event);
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

    private enum CandidateLabel {
        A,
        B,
        C
    }

    private enum EventType {
        LOOKUP_GENERATED,
        LOOKUP_SUBSCRIBED,
        LOOKUP_ON_NEXT,
        LOOKUP_ON_COMPLETE,
        LOOKUP_EMPTY_COMPLETE,
        INTENT_LOAD_REQUESTED,
        INTENT_LOADED,
        AUTHORIZATION_REQUESTED,
        AUTHORIZATION_RESOLVED,
        GIT_REQUESTED,
        GIT_VERIFIED,
        REAL_COMPLETION_REQUESTED,
        COMMIT_OBSERVED,
        READY_ON_NEXT,
        COMPLETION_ON_COMPLETE,
        CONTROLLED_ERROR,
        BATCH_SOURCE_TERMINAL
    }

    private enum TerminalSignal {
        ERROR,
        COMPLETE
    }

    private enum CycleOutcome {
        FAILED_SAFELY,
        COMPLETED,
        EMPTY,
        SINGLE_READY,
        DEADLINE_EXCEEDED
    }

    private record CandidateFixture(
            CandidateLabel label,
            UUID idempotencyKey,
            UUID repositoryId,
            UUID principalId,
            UUID parentGroupId,
            String name,
            String route,
            String fingerprint) {

        private String hostedDirectoryName() {
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(repositoryId.toString().getBytes(StandardCharsets.UTF_8))
                    + ".git";
        }
    }

    private record Attempt(int cycle, CandidateFixture fixture, int ordinal) {
    }

    private record ObservedEvent(long sequence, EventType type, CandidateLabel label) {
    }

    private record ConfigurationMatrix(
            Integer wholeScheduleOmitted,
            Integer maximumOmitted,
            Integer explicitOne,
            Integer explicitTwo,
            boolean nonIntegerRejected,
            boolean zeroRejected,
            boolean thirtyThreeRejected,
            boolean overflowRejected) {

        private int casesEvaluated() {
            return 8;
        }

        private boolean pass() {
            return Integer.valueOf(1).equals(wholeScheduleOmitted)
                    && Integer.valueOf(1).equals(maximumOmitted)
                    && Integer.valueOf(1).equals(explicitOne)
                    && Integer.valueOf(2).equals(explicitTwo)
                    && nonIntegerRejected
                    && zeroRejected
                    && thirtyThreeRejected
                    && overflowRejected;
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

    private static UUID canonicalUuid(String raw, String subject) {
        try {
            UUID value = UUID.fromString(raw);
            require(value.toString().equals(raw), subject + " is not canonical UUID text");
            return value;
        } catch (IllegalArgumentException | NullPointerException failure) {
            throw new AssertionError(subject + " is not a UUID", failure);
        }
    }
}
