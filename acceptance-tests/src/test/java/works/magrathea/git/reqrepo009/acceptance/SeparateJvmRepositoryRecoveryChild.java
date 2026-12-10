package works.magrathea.git.reqrepo009.acceptance;

import static works.magrathea.git.reqrepo009.acceptance.ReqRepo009Contract.require;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import works.magrathea.git.bootstrap.CurrentStableGroupRepositoryCreationAuthorizationAcl;
import works.magrathea.git.bootstrap.LocalHostedRepositoryReadinessAcl;
import works.magrathea.git.bootstrap.MagratheaGitApplication;
import works.magrathea.git.identity.access.infrastructure.OwnerOnlyInstallationLock;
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
import works.magrathea.git.namespace.catalog.infrastructure.SqlitePendingOnlineVanillaRepositoryReconciliationAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentGroupPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaHostedRepositoryReadinessPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionIntentPort;
import works.magrathea.git.namespace.catalog.repository.application.OnlineVanillaRepositoryCompletionPort;
import works.magrathea.git.namespace.catalog.repository.application.PendingOnlineVanillaRepositoryReconciliationPort;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;

/** Opt-in child-JVM driver; it is never a production launcher or recovery authority. */
public final class SeparateJvmRepositoryRecoveryChild {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;

    private SeparateJvmRepositoryRecoveryChild() {
    }

    public static void main(String[] arguments) {
        ReqRepo009Contract.Phase phase = null;
        try {
            require(arguments.length == 4, "The child oracle argument count changed");
            phase = ReqRepo009Contract.Phase.valueOf(arguments[0]);
            Path dataDirectory = Path.of(arguments[1]).toAbsolutePath().normalize();
            Path receiptFile = Path.of(arguments[2]).toAbsolutePath().normalize();
            UUID correlation = UUID.fromString(arguments[3]);
            run(phase, dataDirectory, receiptFile, correlation);
            System.out.println(
                    "REQ-REPO-009 child phase=" + phase.name()
                            + " outcome=" + (phase == ReqRepo009Contract.Phase.A
                                    ? "RECOVERY_REQUIRED"
                                    : "READY")
                            + " receipt=v1");
        } catch (Throwable failure) {
            String safePhase = phase == null ? "UNPARSED" : phase.name();
            System.err.println(
                    "REQ-REPO-009 child phase=" + safePhase + " outcome=FAILED code=70");
            System.exit(70);
        }
    }

    private static void run(
            ReqRepo009Contract.Phase phase,
            Path dataDirectory,
            Path receiptFile,
            UUID correlation) throws Exception {
        require(receiptFile.getParent() != null
                        && !receiptFile.startsWith(dataDirectory)
                        && !receiptFile.equals(dataDirectory),
                "The test receipt overlaps product durable state");
        ChildProbe probe = new ChildProbe(phase, dataDirectory);
        SpringApplication application = new SpringApplication(MagratheaGitApplication.class);
        application.setRegisterShutdownHook(false);
        application.setLogStartupInfo(false);
        application.addInitializers(context -> {
            require(context instanceof GenericApplicationContext,
                    "The production reactive context does not accept acceptance observers");
            probe.register((GenericApplicationContext) context);
        });
        application.setDefaultProperties(productionProperties(dataDirectory));

        ConfigurableApplicationContext context = null;
        RepositoryRecoveryStateInspector.Snapshot snapshot;
        boolean lockHeld;
        try {
            context = application.run();
            require(context.isActive(), "The production Spring context is not active");
            OwnerOnlyInstallationLock lock = context.getBean(OwnerOnlyInstallationLock.class);
            lockHeld = lock.isHeld();
            require(lockHeld, "The production owner-only installation lock is not held");
            if (phase == ReqRepo009Contract.Phase.A) {
                snapshot = runPhaseA(context, probe);
            } else {
                snapshot = runPhaseB(probe);
            }
        } finally {
            if (context != null) {
                context.close();
                require(!context.isActive(), "The production Spring context did not close");
            }
        }

        ReqRepo009Contract.ChildReceipt receipt = receipt(
                phase, dataDirectory, correlation, probe, snapshot, lockHeld);
        ReqRepo009Contract.writeReceipt(receiptFile, receipt);
    }

    private static RepositoryRecoveryStateInspector.Snapshot runPhaseA(
            ConfigurableApplicationContext context,
            ChildProbe probe) throws Exception {
        require(probe.awaitDiscovery(TIMEOUT),
                "Child A did not finish its initial empty startup discovery");
        require(probe.discoverySubscriptions.get() == 1
                        && probe.discoveryCandidates.get() == 0,
                "Child A startup discovery was not exactly one empty subscription");
        initializeCatalogAndStableParent(context, probe.databasePath);

        OnlineVanillaRepositoryCreationUseCase creation =
                context.getBean(OnlineVanillaRepositoryCreationUseCase.class);
        OnlineVanillaRepositoryCreationUseCase.Result begin = creation.execute(
                        new OnlineVanillaRepositoryCreationCommand(
                                ReqRepo009Contract.IDEMPOTENCY_KEY,
                                ReqRepo009Contract.PRINCIPAL_ID,
                                GroupId.of(ReqRepo009Contract.PARENT_GROUP_ID),
                                new RepositoryName(ReqRepo009Contract.REPOSITORY_NAME)))
                .block(TIMEOUT);
        require(begin != null
                        && begin.repositoryId().equals(new RepositoryId(
                                ReqRepo009Contract.REPOSITORY_ID))
                        && begin.parentGroupId().equals(GroupId.of(
                                ReqRepo009Contract.PARENT_GROUP_ID))
                        && begin.repositoryName().value()
                                .equals(ReqRepo009Contract.REPOSITORY_NAME)
                        && "VANILLA".equals(begin.repositoryKind().name())
                        && "RECOVERY_REQUIRED".equals(begin.repositoryState().name())
                        && ReqRepo009Contract.CANONICAL_ROUTE.equals(begin.canonicalRoute()),
                "Child A did not establish the exact production begin result");

        probe.armFault();
        probe.explicitCompletionInvocations.incrementAndGet();
        Signal<OnlineVanillaRepositoryCompletionUseCase.Result> signal = context
                .getBean(OnlineVanillaRepositoryCompletionUseCase.class)
                .execute(new OnlineVanillaRepositoryCompletionCommand(
                        ReqRepo009Contract.IDEMPOTENCY_KEY))
                .materialize()
                .block(TIMEOUT);
        require(signal != null
                        && signal.isOnError()
                        && signal.getThrowable() instanceof ControlledAcceptanceFault,
                "Child A did not terminate at the controlled post-Git boundary");
        probe.requirePhaseAOrdering();

        RepositoryRecoveryStateInspector.Snapshot snapshot =
                RepositoryRecoveryStateInspector.inspect(probe.dataDirectory);
        snapshot.requireRecoveryRequired();
        require(probe.faultSignals.get() == 1
                        && probe.completionDelegations.get() == 0
                        && probe.readyResults.get() == 0,
                "Child A emitted or committed a false READY result");
        return snapshot;
    }

    private static RepositoryRecoveryStateInspector.Snapshot runPhaseB(ChildProbe probe)
            throws Exception {
        require(probe.awaitCompletion(TIMEOUT),
                "Child B did not observe production startup completion within its bound");
        require(probe.awaitDiscovery(TIMEOUT),
                "Child B did not finish its bounded startup discovery");
        require(probe.completionFailure.get() == null,
                "Child B production startup reconciliation failed closed");
        probe.requirePhaseBOrdering();
        RepositoryRecoveryStateInspector.Snapshot snapshot =
                RepositoryRecoveryStateInspector.inspect(probe.dataDirectory);
        snapshot.requireReady();
        require(probe.discoverySubscriptions.get() == 1
                        && probe.discoveryCandidates.get() == 1
                        && probe.completionDelegations.get() == 1
                        && probe.readyResults.get() == 1,
                "Child B did not observe one lifecycle-owned post-commit READY result");
        return snapshot;
    }

    private static ReqRepo009Contract.ChildReceipt receipt(
            ReqRepo009Contract.Phase phase,
            Path dataDirectory,
            UUID correlation,
            ChildProbe probe,
            RepositoryRecoveryStateInspector.Snapshot snapshot,
            boolean lockHeld) {
        String classpath = System.getProperty("java.class.path", "");
        int classpathEntries = classpath.isEmpty()
                ? 0
                : classpath.split(java.util.regex.Pattern.quote(File.pathSeparator), -1).length;
        ProcessHandle current = ProcessHandle.current();
        var durable = snapshot.durable();
        return new ReqRepo009Contract.ChildReceipt(
                ReqRepo009Contract.PROTOCOL_VERSION,
                phase,
                current.pid(),
                current.info().startInstant().orElse(java.time.Instant.EPOCH),
                correlation,
                durable.aggregate().repositoryState(),
                true,
                lockHeld,
                ReqRepo009Contract.configurationFingerprint(dataDirectory),
                ReqRepo009Contract.sha256(classpath.getBytes(StandardCharsets.UTF_8)),
                classpathEntries,
                Runtime.version().feature(),
                phase == ReqRepo009Contract.Phase.A ? 1 : 0,
                probe.explicitCompletionInvocations.get(),
                probe.lifecycleEvents.get(),
                probe.discoverySubscriptions.get(),
                probe.discoveryCandidates.get(),
                probe.intentLoads.get(),
                probe.authorizationCalls.get(),
                probe.gitVerifications.get(),
                probe.completionDelegations.get(),
                probe.faultSignals.get(),
                probe.readyResults.get(),
                1,
                1,
                durable.grants().size(),
                1,
                snapshot.hosted().hostedDirectories(),
                durable.aggregate().repositoryState(),
                durable.wal().status(),
                durable.wal().revision());
    }

    private static Map<String, Object> productionProperties(Path dataDirectory) {
        return Map.ofEntries(
                Map.entry("server.address", "127.0.0.1"),
                Map.entry("server.port", "0"),
                Map.entry("spring.main.banner-mode", "off"),
                Map.entry("spring.main.log-startup-info", "false"),
                Map.entry("spring.jmx.enabled", "false"),
                Map.entry("logging.level.root", "OFF"),
                Map.entry("magrathea.local-authentication.enabled", "true"),
                Map.entry("magrathea.local-authentication.mode", "LOCAL"),
                Map.entry(
                        "magrathea.local-authentication.public-origin",
                        "https://git.example.test"),
                Map.entry(
                        "magrathea.local-authentication.data-directory",
                        dataDirectory.toString()),
                Map.entry(
                        "magrathea.local-authentication.installation-id",
                        ReqRepo009Contract.INSTALLATION_ID.toString()),
                Map.entry("magrathea.local-authentication.sqlite.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.sqlite.queue-cap", "8"),
                Map.entry(
                        "magrathea.local-authentication.credential-verification.thread-cap", "1"),
                Map.entry(
                        "magrathea.local-authentication.credential-verification.queue-cap", "8"),
                Map.entry("magrathea.local-authentication.signing.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.signing.queue-cap", "4"),
                Map.entry("magrathea.local-authentication.token-validation.thread-cap", "1"),
                Map.entry("magrathea.local-authentication.token-validation.queue-cap", "8"));
    }

    private static void initializeCatalogAndStableParent(
            ConfigurableApplicationContext context,
            Path database) throws SQLException {
        SqliteNamespaceCatalogAdapter catalog =
                context.getBean(SqliteNamespaceCatalogAdapter.class);
        catalog.initialize().block(TIMEOUT);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database)) {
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
                require(legacy.executeUpdate() == 1,
                        "Child A could not seed the migrated root group");
                legacy.setString(1, "engineering/platform");
                legacy.setString(2, "engineering");
                require(legacy.executeUpdate() == 1,
                        "Child A could not seed the migrated parent group");

                stable.setString(1, ReqRepo009Contract.ROOT_GROUP_ID.toString());
                stable.setString(2, "engineering");
                stable.setString(3, "INSTALLATION_ROOT");
                stable.setNull(4, Types.VARCHAR);
                stable.setString(5, "engineering");
                require(stable.executeUpdate() == 1,
                        "Child A could not seed the stable root group");
                stable.setString(1, ReqRepo009Contract.PARENT_GROUP_ID.toString());
                stable.setString(2, "platform");
                stable.setString(3, ReqRepo009Contract.ROOT_GROUP_ID.toString());
                stable.setString(4, ReqRepo009Contract.ROOT_GROUP_ID.toString());
                stable.setString(5, "engineering/platform");
                require(stable.executeUpdate() == 1,
                        "Child A could not seed the stable parent group");

                reservation.setString(1, ReqRepo009Contract.ROOT_GROUP_ID.toString());
                reservation.setString(2, "platform");
                reservation.setString(3, ReqRepo009Contract.PARENT_GROUP_ID.toString());
                require(reservation.executeUpdate() == 1,
                        "Child A could not seed the stable parent reservation");
            }
            connection.commit();
        }
        catalog.saveCurrentGroupPermissionGrant(new CurrentGroupPermissionGrantRow(
                        ReqRepo009Contract.PRINCIPAL_ID.toString(),
                        GroupId.of(ReqRepo009Contract.PARENT_GROUP_ID),
                        RepositoryPermission.REPOSITORY_CREATE))
                .block(TIMEOUT);
    }

    private static final class ChildProbe {
        private final ReqRepo009Contract.Phase phase;
        private final Path dataDirectory;
        private final Path databasePath;
        private final AtomicInteger explicitCompletionInvocations = new AtomicInteger();
        private final AtomicInteger lifecycleEvents = new AtomicInteger();
        private final AtomicInteger discoverySubscriptions = new AtomicInteger();
        private final AtomicInteger discoveryCandidates = new AtomicInteger();
        private final AtomicInteger intentLoads = new AtomicInteger();
        private final AtomicInteger authorizationCalls = new AtomicInteger();
        private final AtomicInteger gitVerifications = new AtomicInteger();
        private final AtomicInteger completionDelegations = new AtomicInteger();
        private final AtomicInteger faultSignals = new AtomicInteger();
        private final AtomicInteger readyResults = new AtomicInteger();
        private final AtomicBoolean faultArmed = new AtomicBoolean();
        private final AtomicReference<Throwable> completionFailure = new AtomicReference<>();
        private final CountDownLatch discoveryTerminal = new CountDownLatch(1);
        private final CountDownLatch completionTerminal = new CountDownLatch(1);
        private final List<Event> events = new CopyOnWriteArrayList<>();

        private ChildProbe(ReqRepo009Contract.Phase phase, Path dataDirectory) {
            this.phase = phase;
            this.dataDirectory = dataDirectory;
            databasePath = dataDirectory.resolve("namespace-catalog.sqlite");
        }

        private void register(GenericApplicationContext context) {
            context.addApplicationListener(event -> {
                if (event instanceof ApplicationReadyEvent ready
                        && ready.getApplicationContext() == context) {
                    lifecycleEvents.incrementAndGet();
                    events.add(Event.APPLICATION_READY);
                }
            });
            if (phase == ReqRepo009Contract.Phase.A) {
                registerDeterministicBegin(context);
            }
            registerObservedDiscovery(context);
            registerObservedCompletion(context);
        }

        private void registerDeterministicBegin(GenericApplicationContext context) {
            context.registerBean(
                    "reqRepo009DeterministicBeginAdapter",
                    SqliteOnlineVanillaRepositoryCreationBeginTransaction.class,
                    () -> new SqliteOnlineVanillaRepositoryCreationBeginTransaction(
                            "jdbc:sqlite:" + databasePath,
                            THREAD_CAP,
                            QUEUE_CAP,
                            () -> ReqRepo009Contract.REPOSITORY_ID),
                    definition -> {
                        definition.setPrimary(true);
                        definition.setDestroyMethodName("close");
                    });
        }

        private void registerObservedDiscovery(GenericApplicationContext context) {
            context.registerBean(
                    "reqRepo009ObservedPendingReconciliation",
                    PendingOnlineVanillaRepositoryReconciliationPort.class,
                    () -> observedDiscovery(context.getBean(
                            SqlitePendingOnlineVanillaRepositoryReconciliationAdapter.class)),
                    definition -> definition.setPrimary(true));
        }

        private PendingOnlineVanillaRepositoryReconciliationPort observedDiscovery(
                PendingOnlineVanillaRepositoryReconciliationPort delegate) {
            return () -> Mono.defer(() -> {
                discoverySubscriptions.incrementAndGet();
                events.add(Event.DISCOVERY_SUBSCRIBED);
                return delegate.findNextCandidate()
                        .doOnNext(candidate -> {
                            require(candidate.idempotencyKey()
                                            .equals(ReqRepo009Contract.IDEMPOTENCY_KEY),
                                    "Startup discovery selected a different operation");
                            discoveryCandidates.incrementAndGet();
                            events.add(Event.CANDIDATE_EMITTED);
                        })
                        .doFinally(ignored -> discoveryTerminal.countDown());
            });
        }

        private void registerObservedCompletion(GenericApplicationContext context) {
            context.registerBean(
                    "reqRepo009ObservedCompletionUseCase",
                    OnlineVanillaRepositoryCompletionUseCase.class,
                    () -> phase == ReqRepo009Contract.Phase.A
                            ? phaseACompletion(context)
                            : phaseBCompletion(context),
                    definition -> definition.setPrimary(true));
        }

        private OnlineVanillaRepositoryCompletionUseCase phaseACompletion(
                GenericApplicationContext context) {
            SqliteOnlineVanillaRepositoryCompletionTransaction transaction = context.getBean(
                    SqliteOnlineVanillaRepositoryCompletionTransaction.class);
            return observedUseCase(
                    context.getBean(
                            CurrentStableGroupRepositoryCreationAuthorizationAcl.class),
                    transaction,
                    context.getBean(LocalHostedRepositoryReadinessAcl.class),
                    request -> Mono.defer(() -> {
                        require(faultArmed.compareAndSet(true, false),
                                "The child-A-only fault was not armed exactly once");
                        faultSignals.incrementAndGet();
                        events.add(Event.FAULT_TERMINATED);
                        return Mono.error(new ControlledAcceptanceFault());
                    }));
        }

        private OnlineVanillaRepositoryCompletionUseCase phaseBCompletion(
                GenericApplicationContext context) {
            SqliteOnlineVanillaRepositoryCompletionTransaction transaction = context.getBean(
                    SqliteOnlineVanillaRepositoryCompletionTransaction.class);
            OnlineVanillaRepositoryCompletionPort observedCompletion = request -> Mono.defer(() -> {
                completionDelegations.incrementAndGet();
                events.add(Event.COMPLETION_DELEGATED);
                return transaction.complete(request)
                        .doOnNext(result -> {
                            require("READY".equals(result.repository().state().name()),
                                    "The production completion result is not READY");
                            readyResults.incrementAndGet();
                            events.add(Event.READY_RESULT);
                            completionTerminal.countDown();
                        })
                        .doOnError(failure -> {
                            completionFailure.compareAndSet(null, failure);
                            completionTerminal.countDown();
                        });
            });
            return observedUseCase(
                    context.getBean(
                            CurrentStableGroupRepositoryCreationAuthorizationAcl.class),
                    transaction,
                    context.getBean(LocalHostedRepositoryReadinessAcl.class),
                    observedCompletion);
        }

        private OnlineVanillaRepositoryCompletionUseCase observedUseCase(
                GroupCatalogAuthorizationPort authorization,
                OnlineVanillaRepositoryCompletionIntentPort intent,
                OnlineVanillaHostedRepositoryReadinessPort hosted,
                OnlineVanillaRepositoryCompletionPort completion) {
            GroupCatalogAuthorizationPort observedAuthorization = (principal, parent) ->
                    Mono.defer(() -> {
                        require(principal.equals(ReqRepo009Contract.PRINCIPAL_ID.toString())
                                        && parent.equals(GroupId.of(
                                                ReqRepo009Contract.PARENT_GROUP_ID)),
                                "Completion authorization used different retained identities");
                        authorizationCalls.incrementAndGet();
                        events.add(Event.AUTHORIZATION);
                        return authorization.resolveCurrentPrincipalCapabilities(principal, parent);
                    });
            OnlineVanillaRepositoryCompletionIntentPort observedIntent = key ->
                    Mono.defer(() -> {
                        require(key.equals(ReqRepo009Contract.IDEMPOTENCY_KEY),
                                "Completion loaded a different retained operation");
                        intentLoads.incrementAndGet();
                        events.add(Event.INTENT_LOAD);
                        return intent.loadExactIntent(key);
                    });
            OnlineVanillaHostedRepositoryReadinessPort observedHosted = repositoryId ->
                    Mono.defer(() -> {
                        require(repositoryId.equals(new RepositoryId(
                                        ReqRepo009Contract.REPOSITORY_ID)),
                                "More than the retained RepositoryId crossed the Git boundary");
                        return hosted.provisionAndVerifyEmpty(repositoryId)
                                .doOnNext(ignored -> {
                                    gitVerifications.incrementAndGet();
                                    events.add(Event.GIT_VERIFIED);
                                });
                    });
            return new OnlineVanillaRepositoryCompletionUseCase(
                    observedAuthorization, observedIntent, observedHosted, completion);
        }

        private void armFault() {
            require(faultArmed.compareAndSet(false, true),
                    "The child-A-only acceptance fault was already armed");
        }

        private boolean awaitDiscovery(Duration timeout) throws InterruptedException {
            return discoveryTerminal.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        private boolean awaitCompletion(Duration timeout) throws InterruptedException {
            return completionTerminal.await(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        private void requirePhaseAOrdering() {
            List<Event> completionEvents = events.stream()
                    .filter(event -> event != Event.APPLICATION_READY
                            && event != Event.DISCOVERY_SUBSCRIBED)
                    .toList();
            require(lifecycleEvents.get() == 1
                            && completionEvents.equals(List.of(
                                    Event.INTENT_LOAD,
                                    Event.AUTHORIZATION,
                                    Event.GIT_VERIFIED,
                                    Event.AUTHORIZATION,
                                    Event.FAULT_TERMINATED)),
                    "Child A did not fault exactly after real Git and second authorization");
        }

        private void requirePhaseBOrdering() {
            List<Event> recoveryEvents = events.stream()
                    .filter(event -> event != Event.APPLICATION_READY)
                    .toList();
            require(lifecycleEvents.get() == 1
                            && recoveryEvents.equals(List.of(
                                    Event.DISCOVERY_SUBSCRIBED,
                                    Event.CANDIDATE_EMITTED,
                                    Event.INTENT_LOAD,
                                    Event.AUTHORIZATION,
                                    Event.GIT_VERIFIED,
                                    Event.AUTHORIZATION,
                                    Event.COMPLETION_DELEGATED,
                                    Event.READY_RESULT)),
                    "Child B did not recover solely through the production ready lifecycle");
        }
    }

    private enum Event {
        APPLICATION_READY,
        DISCOVERY_SUBSCRIBED,
        CANDIDATE_EMITTED,
        INTENT_LOAD,
        AUTHORIZATION,
        GIT_VERIFIED,
        COMPLETION_DELEGATED,
        READY_RESULT,
        FAULT_TERMINATED
    }

    private static final class ControlledAcceptanceFault extends RuntimeException {
        private ControlledAcceptanceFault() {
            super("Controlled acceptance termination after trusted Git verification");
        }
    }
}
