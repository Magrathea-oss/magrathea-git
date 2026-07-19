package works.magrathea.git.acceptance;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.jgit.internal.storage.pack.PackWriter;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.BeginGovernedReceivePackCommand;
import works.magrathea.git.governance.application.ExecuteGovernedReceivePackUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRawReceivePackMutationAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.SqliteAcceptedReceivePackAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteRawReceivePackDenialAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteReceivePackPermissionDenialAuditStore;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackAudit;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.PolicyAllowedRawReceivePackCommandSet;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.ReceivePackDenialOutcome;
import works.magrathea.git.governance.repository.application.ReceivePackPermissionDenialAudit;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.ssh.transport.application.AuthorizeSshGitServiceUseCase;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshGitServiceRequest;
import works.magrathea.git.ssh.transport.application.SshGitServicesAuthorizationPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.application.SshRepositoryPath;
import works.magrathea.git.ssh.transport.infrastructure.LocalBareSshGitProtocolAdapter;

/** Real pack/JGit/SQLite acceptance assembly for REQ-PUSH-002. */
final class RevokedQuarantinedPushAcceptanceHarness implements AutoCloseable {

    private static final String ROUTE = "engineering/platform/road-runner";
    private static final String REPOSITORY_LABEL = "repo-1042";
    private static final String PRINCIPAL = "alice";
    private static final String FEATURE_REF = "refs/heads/feature/navigation";
    private static final PersonIdent COMMITTER = new PersonIdent(
            "Revoked Push Acceptance",
            "revoked-push-acceptance@localhost",
            Instant.EPOCH,
            ZoneOffset.UTC);

    private final Scheduler fixtureScheduler;
    private final Scheduler protocolScheduler;
    private final Path scenarioRoot;
    private final Path hostedRoot;
    private final Path quarantineRoot;
    private final String jdbcUrl;
    private final SqliteNamespaceCatalogAdapter catalogSqlite;
    private final NamespaceCatalogService namespaceCatalog;
    private SqliteAcceptedReceivePackAuditStore acceptedAudits;
    private SqliteReceivePackPermissionDenialAuditStore permissionDenials;
    private final SqliteRawReceivePackDenialAuditStore policyDenials;
    private final LocalBareHostedRepositoryBootstrapAdapter hostedBootstrap;
    private final LocalBareHostedRawReceivePackMutationAdapter hostedMutation;
    private final ExecuteGovernedReceivePackUseCase governedPush;
    private final SshGitProtocolPort receivePackProtocol;
    private final CountDownLatch policyBoundaryReached = new CountDownLatch(1);
    private final CountDownLatch permitExecution = new CountDownLatch(1);
    private final AtomicInteger executionAuthorityReads = new AtomicInteger();

    private UUID repositoryId;
    private String commitA;
    private String commitB;
    private byte[] packB;
    private Map<String, String> initialRefs = Map.of();
    private boolean serviceAdmitted;
    private boolean executionAuthorityPresent = true;
    private CompletableFuture<Void> protocolExecution;
    private Throwable protocolFailure;
    private byte[] protocolResponse = new byte[0];
    private byte[] protocolError = new byte[0];

    RevokedQuarantinedPushAcceptanceHarness() throws Exception {
        fixtureScheduler = Schedulers.newBoundedElastic(2, 32, "req-push-002-fixture");
        protocolScheduler = Schedulers.newBoundedElastic(2, 32, "req-push-002-protocol");
        scenarioRoot = fixture(() -> {
            Path target = Path.of("target");
            Files.createDirectories(target);
            return Files.createTempDirectory(target, "req-push-002-");
        });
        hostedRoot = scenarioRoot.resolve("hosted");
        quarantineRoot = hostedRoot.resolve(".receive-pack-quarantine");
        jdbcUrl = "jdbc:sqlite:" + scenarioRoot.resolve("application.sqlite");
        catalogSqlite = new SqliteNamespaceCatalogAdapter(jdbcUrl, 1, 32);
        catalogSqlite.initialize().block();
        namespaceCatalog = new NamespaceCatalogService(catalogSqlite, catalogSqlite);
        acceptedAudits = new SqliteAcceptedReceivePackAuditStore(jdbcUrl, 1, 32);
        acceptedAudits.initialize().block();
        permissionDenials = new SqliteReceivePackPermissionDenialAuditStore(jdbcUrl, 1, 32);
        permissionDenials.initialize().block();
        policyDenials = new SqliteRawReceivePackDenialAuditStore(jdbcUrl, 1, 32);
        policyDenials.initialize().block();
        hostedBootstrap = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
        hostedMutation = new LocalBareHostedRawReceivePackMutationAdapter(hostedRoot);
        governedPush = new ExecuteGovernedReceivePackUseCase(
                (principal, stableRepositoryId) -> Mono.defer(() -> {
                    executionAuthorityReads.incrementAndGet();
                    return catalogSqlite.findCurrentPushAuthority(
                                    principal, UUID.fromString(stableRepositoryId))
                            .map(value -> new CurrentPushRepositoryAuthority(
                                    value.principalId(),
                                    value.repositoryId().toString(),
                                    value.permission().name(),
                                    value.writeState()))
                            .doOnSuccess(value -> executionAuthorityPresent = value != null);
                }),
                ignored -> Mono.error(new AssertionError(
                        "permission denial must precede profile binding resolution")),
                (ignoredFamily, ignoredVersion) -> Mono.error(new AssertionError(
                        "permission denial must precede profile resolution")),
                ignored -> Mono.error(new AssertionError(
                        "permission denial must precede profile validation")),
                acceptedAudits,
                permissionDenials,
                policyDenials);
        receivePackProtocol = new LocalBareSshGitProtocolAdapter(
                hostedRoot, quarantineRoot, receivePackPolicy(), protocolScheduler);
    }

    void resolveCanonicalRoute(String route, String repositoryLabel) {
        requireEqual(ROUTE, route, "canonical route fixture");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository fixture label");
        NamespacePath group = path("engineering/platform");
        namespaceCatalog.createHierarchy(group).block();
        var metadata = namespaceCatalog.createGovernedRepositoryPending(
                new CreateRepositoryCommand(group, "road-runner"),
                "magrathea:protected-main-via-pr",
                "GOVERNANCE_BOOTSTRAP_PENDING").block();
        require(metadata != null, "durable repository metadata");
        repositoryId = metadata.repositoryId();
        var first = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        var second = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        require(first != null && second != null, "canonical route resolution");
        requireEqual(repositoryId, first.repositoryId(), "first stable repository UUID resolution");
        requireEqual(repositoryId, second.repositoryId(), "repeated stable repository UUID resolution");
        UUID.fromString(repositoryId.toString());
    }

    void admitReceivePackService(
            String principal,
            String permissionPrincipal,
            String permission,
            String repositoryLabel) {
        requireEqual(PRINCIPAL, principal, "service principal");
        requireEqual(PRINCIPAL, permissionPrincipal, "permission principal");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "repository permission");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository fixture label");
        catalogSqlite.saveCurrentRepositoryPermissionGrant(new CurrentRepositoryPermissionGrantRow(
                principal, repositoryId, RepositoryPermission.REPOSITORY_PUSH)).block();

        var serviceAdmission = new AuthorizeSshGitServiceUseCase(
                repositoryPath -> catalogSqlite.findRepositoryByCanonicalPath(path(repositoryPath.value()))
                        .map(row -> row.repositoryId().toString()),
                new SshGitServicesAuthorizationPort() {
                    @Override
                    public Mono<Boolean> mayRead(String currentPrincipal, String stableRepositoryId) {
                        return Mono.just(false);
                    }

                    @Override
                    public Mono<Boolean> mayWrite(String currentPrincipal, String stableRepositoryId) {
                        return catalogSqlite.findCurrentPushAuthority(
                                        currentPrincipal, UUID.fromString(stableRepositoryId))
                                .map(row -> row.permission() == RepositoryPermission.REPOSITORY_PUSH)
                                .defaultIfEmpty(false);
                    }
                });
        String admittedRepositoryId = serviceAdmission.authorize(
                principal,
                new SshGitServiceRequest(
                        SshGitCommand.RECEIVE_PACK, SshRepositoryPath.from(ROUTE)))
                .block();
        requireEqual(repositoryId.toString(), admittedRepositoryId,
                "provisional service admission stable repository UUID");
        serviceAdmitted = true;
    }

    void prepareRealUpdate(String refName, String oldLabel, String newLabel) {
        require(serviceAdmitted, "provisional receive-pack service admission");
        requireEqual(FEATURE_REF, refName, "proposed ref");
        requireEqual("A", oldLabel, "old commit label");
        requireEqual("B", newLabel, "incoming commit label");
        commitA = hostedBootstrap.createSeedCommit(repositoryId.toString()).block();
        requireObjectId(commitA, "real commit A");
        Map<String, String> initialized = hostedMutation.execute(
                new PolicyAllowedRawReceivePackCommandSet(
                        repositoryId.toString(),
                        List.of(new RawReceivePackRefCommand(
                                FEATURE_REF,
                                RawReceivePackRefCommand.ZERO_OBJECT_ID,
                                commitA))))
                .block();
        require(initialized != null, "initial real ref result");
        PackedCommit incoming = fixture(this::packRealDescendant);
        commitB = incoming.objectId();
        packB = incoming.pack();
        requireObjectId(commitB, "real incoming commit B");
        requireEqual(commitA, incoming.parentObjectId(), "B's exact parent A");
        require(packB.length > 32, "non-empty real incoming pack");
        requireEqual("PACK", new String(packB, 0, 4, StandardCharsets.US_ASCII),
                "real pack framing");
    }

    void assertInitialTargetState(String refName, String oldLabel, String incomingLabel) {
        requireEqual(FEATURE_REF, refName, "initial ref");
        requireEqual("A", oldLabel, "initial object label");
        requireEqual("B", incomingLabel, "incoming object label");
        initialRefs = hostedMutation.refs(repositoryId.toString()).block();
        require(initialRefs != null, "initial ref snapshot");
        requireEqual(commitA, initialRefs.get(FEATURE_REF), "initial feature ref A");
        require(ordinaryObjectPresent(commitA), "pre-existing A in ordinary target storage");
        require(!ordinaryObjectPresent(commitB),
                "incoming B absent from ordinary target storage before receive-pack");
    }

    void startAndAssertQuarantinedPack() {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try {
            writePacket(input, commitA + " " + commitB + " " + FEATURE_REF + "\0report-status\n");
            writeFlush(input);
            input.write(packB);
        } catch (IOException failure) {
            throw new AssertionError("Could not frame receive-pack input", failure);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        protocolExecution = receivePackProtocol.execute(new SshGitProtocolPort.Request(
                        SshGitCommand.RECEIVE_PACK,
                        PRINCIPAL,
                        repositoryId.toString(),
                        new ByteArrayInputStream(input.toByteArray()),
                        output,
                        error))
                .doOnError(failure -> protocolFailure = failure)
                .doFinally(ignored -> {
                    protocolResponse = output.toByteArray();
                    protocolError = error.toByteArray();
                })
                .toFuture();
        await(policyBoundaryReached, "JGit pre-receive policy boundary");

        require(!ordinaryObjectPresent(commitB),
                "incoming commit B isolated from ordinary target storage before the current permission query");
        List<Path> attempts = quarantineAttempts();
        requireEqual(1, attempts.size(), "one physical per-attempt quarantine");
        fixture(() -> {
            try (Repository quarantine = new FileRepositoryBuilder()
                    .setGitDir(attempts.getFirst().toFile())
                    .setBare()
                    .build()) {
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitA)),
                        "quarantine read access to target object A");
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitB)),
                        "incoming B in quarantine");
            }
            return null;
        });
    }

    void revokePermissionBeforeExecution(String principal) {
        requireEqual(PRINCIPAL, principal, "revoked principal");
        int deleted = fixture(() -> {
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                    PreparedStatement statement = connection.prepareStatement("""
                            DELETE FROM current_repository_permission_grant
                            WHERE principal_id = ? AND repository_id = ? AND permission = ?
                            """)) {
                statement.setString(1, principal);
                statement.setString(2, repositoryId.toString());
                statement.setString(3, RepositoryPermission.REPOSITORY_PUSH.name());
                return statement.executeUpdate();
            }
        });
        requireEqual(1, deleted, "exact durable repository push grant revocation");
    }

    void executeFreshPermissionQuery(
            String principal, String permission, String repositoryLabel) {
        requireEqual(PRINCIPAL, principal, "queried principal");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "queried permission");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "queried repository label");
        permitExecution.countDown();
        try {
            protocolExecution.get(20, TimeUnit.SECONDS);
        } catch (Exception failure) {
            protocolFailure = failure;
        }
    }

    void assertFreshPermissionAbsent() {
        requireEqual(1, executionAuthorityReads.get(),
                "one execution-time current permission query");
        require(!executionAuthorityPresent, "fresh current permission absence");
    }

    void assertUpdateDenied() {
        require(protocolFailure == null, "receive-pack denial completed without adapter failure");
        String response = new String(protocolResponse, StandardCharsets.UTF_8);
        require(response.contains("ng " + FEATURE_REF + " ref update rejected"),
                "JGit receive-pack denial response");
        require(!response.contains(" atomic"), "no client-negotiated atomic capability");
        requireEqual("", new String(protocolError, StandardCharsets.UTF_8),
                "no sensitive receive-pack error output");
    }

    void assertNoAcceptedIntent() {
        List<AcceptedReceivePackAudit> accepted = acceptedAudits
                .findAcceptedByRepository(repositoryId.toString()).block();
        require(accepted != null, "accepted audit query");
        requireEqual(0, accepted.size(), "no durable accepted push intent");
    }

    void assertNoIncomingObjectPromoted() {
        require(!ordinaryObjectPresent(commitB), "incoming B not promoted to ordinary target storage");
    }

    void assertNoRefMutation() {
        requireEqual(initialRefs, hostedMutation.refs(repositoryId.toString()).block(),
                "complete target ref snapshot unchanged");
    }

    void assertQuarantineRemoved() {
        requireEqual(0, quarantineAttempts().size(), "removed per-attempt quarantine");
    }

    void assertTargetStateExactlyUnchanged(String refName, String oldLabel) {
        requireEqual(FEATURE_REF, refName, "unchanged ref");
        requireEqual("A", oldLabel, "unchanged object label");
        Map<String, String> currentRefs = hostedMutation.refs(repositoryId.toString()).block();
        requireEqual(initialRefs, currentRefs, "all refs exactly unchanged");
        requireEqual(commitA, currentRefs.get(FEATURE_REF), "feature ref remains exactly A");
        require(ordinaryObjectPresent(commitA), "pre-existing A remains ordinarily visible");
        require(!ordinaryObjectPresent(commitB), "incoming B remains ordinarily unavailable");
    }

    void assertDurableSanitizedDenialAfterReopen(String outcome) {
        requireEqual("DENIED_PERMISSION", outcome, "stable denial outcome");
        permissionDenials.close();
        permissionDenials = new SqliteReceivePackPermissionDenialAuditStore(jdbcUrl, 1, 32);
        permissionDenials.initialize().block();
        List<ReceivePackPermissionDenialAudit> records = permissionDenials
                .findByRepository(repositoryId.toString()).block();
        require(records != null, "reopened permission-denial audit query");
        requireEqual(1, records.size(), "one durable permission-denial audit");
        ReceivePackPermissionDenialAudit evidence = records.getFirst();
        requireEqual(ReceivePackDenialOutcome.DENIED_PERMISSION,
                evidence.outcome(), "durable denial outcome");
        requireEqual(PRINCIPAL, evidence.principalId(), "durable principal");
        requireEqual(repositoryId.toString(), evidence.repositoryId(),
                "durable stable repository UUID");
        requireEqual(RawReceivePackInvocationKind.RAW_RECEIVE_PACK,
                evidence.invocationKind(), "durable invocation kind");
        requireEqual(List.of(new RawReceivePackRefCommand(FEATURE_REF, commitA, commitB)),
                evidence.commands(), "durable exact proposed commands");
        String serialized = String.join("|",
                evidence.outcome().name(), evidence.principalId(), evidence.repositoryId(),
                evidence.invocationKind().name(), evidence.commands().toString());
        require(!serialized.contains(ROUTE), "no canonical path disclosure");
        require(!serialized.contains("jdbc:"), "no JDBC disclosure");
        require(!serialized.contains("SELECT ") && !serialized.contains("INSERT "),
                "no SQL disclosure");
        require(!serialized.contains("protected-main-via-pr"), "no profile disclosure");
        require(!serialized.contains(scenarioRoot.toString()), "no filesystem path disclosure");
    }

    private SshReceivePackPolicyPort receivePackPolicy() {
        return new SshReceivePackPolicyPort() {
            @Override
            public Admission evaluate(Request request) {
                policyBoundaryReached.countDown();
                await(permitExecution, "permission-revocation release");
                List<RawReceivePackRefCommand> commands = request.commands().stream()
                        .map(value -> new RawReceivePackRefCommand(
                                value.refName(), value.oldObjectId(), value.newObjectId()))
                        .toList();
                var admission = governedPush.begin(new BeginGovernedReceivePackCommand(
                        request.repositoryId(),
                        request.principalId(),
                        request.principalId(),
                        CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                        CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                        1,
                        "admission-context",
                        "admission-context",
                        "admission-context",
                        RawReceivePackInvocationKind.RAW_RECEIVE_PACK,
                        commands)).block();
                return Admission.allow(admission.attemptId());
            }

            @Override
            public void complete(Completion completion) {
                throw new AssertionError("Denied receive-pack must not complete an accepted push");
            }
        };
    }

    private PackedCommit packRealDescendant() throws Exception {
        Path clientGit = scenarioRoot.resolve("client.git");
        try (Repository repository = FileRepositoryBuilder.create(clientGit.toFile())) {
            repository.create(true);
            ObjectId objectId;
            ObjectId tree;
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                tree = inserter.insert(Constants.OBJ_TREE, new byte[0]);
                CommitBuilder commit = new CommitBuilder();
                commit.setTreeId(tree);
                commit.setParentId(ObjectId.fromString(commitA));
                commit.setAuthor(COMMITTER);
                commit.setCommitter(COMMITTER);
                commit.setMessage("Incoming update denied after permission revocation\n");
                objectId = inserter.insert(commit);
                inserter.flush();
            }
            String parent;
            ByteArrayOutputStream pack = new ByteArrayOutputStream();
            try (RevWalk walk = new RevWalk(repository);
                    PackWriter writer = new PackWriter(repository)) {
                var parsed = walk.parseCommit(objectId);
                parent = parsed.getParent(0).name();
                writer.preparePack(List.<RevObject>of(parsed).iterator());
                writer.writePack(
                        NullProgressMonitor.INSTANCE,
                        NullProgressMonitor.INSTANCE,
                        pack);
            }
            return new PackedCommit(objectId.name(), parent, pack.toByteArray());
        }
    }

    private boolean ordinaryObjectPresent(String objectId) {
        return fixture(() -> {
            try (Repository repository = openTarget()) {
                return repository.getObjectDatabase().has(ObjectId.fromString(objectId));
            }
        });
    }

    private List<Path> quarantineAttempts() {
        return fixture(() -> {
            if (!Files.isDirectory(quarantineRoot)) {
                return List.of();
            }
            try (var paths = Files.list(quarantineRoot)) {
                return paths.filter(Files::isDirectory).sorted().toList();
            }
        });
    }

    private Repository openTarget() throws IOException {
        Path gitDirectory = hostedRoot.resolve(encoded(repositoryId.toString()) + ".git");
        return new FileRepositoryBuilder().setGitDir(gitDirectory.toFile()).setBare().build();
    }

    @Override
    public void close() throws Exception {
        permitExecution.countDown();
        if (protocolExecution != null && !protocolExecution.isDone()) {
            try {
                protocolExecution.get(10, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // The scenario assertion remains the primary failure.
            }
        }
        try {
            acceptedAudits.close();
            permissionDenials.close();
            policyDenials.close();
            hostedMutation.close();
            hostedBootstrap.close();
            catalogSqlite.close();
        } finally {
            protocolScheduler.dispose();
            try {
                fixture(() -> {
                    deleteDirectory(scenarioRoot);
                    return null;
                });
            } finally {
                fixtureScheduler.dispose();
            }
        }
    }

    private <T> T fixture(CheckedSupplier<T> work) {
        return Mono.fromCallable(work::get).subscribeOn(fixtureScheduler).block();
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static String encoded(String repositoryId) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(repositoryId.getBytes(StandardCharsets.UTF_8));
    }

    private static void writePacket(ByteArrayOutputStream output, String payload) throws IOException {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        output.write(String.format("%04x", bytes.length + 4)
                .getBytes(StandardCharsets.US_ASCII));
        output.write(bytes);
    }

    private static void writeFlush(ByteArrayOutputStream output) throws IOException {
        output.write("0000".getBytes(StandardCharsets.US_ASCII));
    }

    private static void await(CountDownLatch latch, String description) {
        try {
            require(latch.await(20, TimeUnit.SECONDS), description);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while awaiting " + description, failure);
        }
    }

    private static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void requireObjectId(String value, String description) {
        require(value != null && value.matches("[0-9a-f]{40}"), description + " exact SHA-1 ID");
    }

    private static void require(boolean condition, String description) {
        if (!condition) {
            throw new AssertionError("Expected " + description);
        }
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private record PackedCommit(String objectId, String parentObjectId, byte[] pack) {
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
