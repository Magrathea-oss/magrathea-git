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
import java.sql.ResultSet;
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
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.BeginGovernedReceivePackCommand;
import works.magrathea.git.governance.application.ExecuteGovernedReceivePackUseCase;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryCommand;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.PolicyYamlValidator;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRawReceivePackMutationAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.SqliteAcceptedReceivePackAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteBootstrapProvenanceStore;
import works.magrathea.git.governance.infrastructure.SqliteRawReceivePackDenialAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteReceivePackPermissionDenialAuditStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RawReceivePackDenialAudit;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.CreateRepositoryCommand;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.infrastructure.LocalBareSshGitProtocolAdapter;

/** Real SQLite/Governance-Git/JGit production-protocol acceptance assembly for protected main. */
final class ProtectedMainQuarantinedPushAcceptanceHarness implements AutoCloseable {

    private static final String ROUTE = "engineering/platform/road-runner";
    private static final String REPOSITORY_LABEL = "repo-1042";
    private static final String PRINCIPAL = "alice";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String VERSION_1_0 = "1.0.0";
    private static final String VERSION_1_1 = "1.1.0";
    private static final String EXPECTED_HASH =
            "sha256:665e98a35646320aedeb2ad443804afd663d3ef55f8eade4157c2c24e1ad087d";
    private static final String MAIN_REF = Constants.R_HEADS + "main";
    private static final String DIAGNOSTIC_CODE = "GOV-POLICY-002";
    private static final String DIAGNOSTIC_MESSAGE =
            "An exact deny rule matched the input facts.";
    private static final PersonIdent COMMITTER = new PersonIdent(
            "Protected Main Push Acceptance",
            "protected-main-push-acceptance@localhost",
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
    private final SqliteBootstrapProvenanceStore bootstrapProvenance;
    private final SqliteAcceptedReceivePackAuditStore acceptedAudits;
    private final SqliteReceivePackPermissionDenialAuditStore permissionDenials;
    private SqliteRawReceivePackDenialAuditStore policyDenials;
    private final LocalBareGovernanceGitStore governanceGit;
    private final LocalBareHostedRepositoryBootstrapAdapter hostedBootstrap;
    private final LocalBareHostedRawReceivePackMutationAdapter hostedMutation;
    private final SshGitProtocolPort receivePackProtocol;
    private final CountDownLatch policyBoundaryReached = new CountDownLatch(1);
    private final CountDownLatch permitExecution = new CountDownLatch(1);
    private final AtomicInteger authorityReads = new AtomicInteger();
    private final AtomicInteger bindingReads = new AtomicInteger();
    private final AtomicInteger profileReads = new AtomicInteger();
    private final AtomicInteger profileValidations = new AtomicInteger();
    private final AtomicInteger completionCalls = new AtomicInteger();
    private final AtomicInteger eventOrder = new AtomicInteger();

    private UUID repositoryId;
    private PublishedProfileVersion profile1;
    private PublishedProfileVersion profile11;
    private RepositoryProfileBinding binding;
    private ExecuteGovernedReceivePackUseCase governedPush;
    private String commitA;
    private String commitB;
    private String commitBTree;
    private byte[] packB;
    private ChangeKind changeKind;
    private byte[] receivePackInput = new byte[0];
    private int postFlushByteCount = -1;
    private Map<String, String> initialRefs = Map.of();
    private List<String> initialOrdinaryObjectFiles = List.of();
    private CompletableFuture<Void> protocolExecution;
    private Throwable protocolFailure;
    private OrderingResponseOutputStream responseOutput;
    private ByteArrayOutputStream errorOutput;
    private byte[] protocolResponse = new byte[0];
    private byte[] protocolError = new byte[0];
    private SshReceivePackPolicyPort.Request evaluatedRequest;
    private List<RawReceivePackDenialAudit> denialRecords = List.of();
    private int denialCommitOrder;
    private int rejectionReportOrder;

    ProtectedMainQuarantinedPushAcceptanceHarness() throws Exception {
        fixtureScheduler = Schedulers.newBoundedElastic(2, 32, "protected-main-push-fixture");
        protocolScheduler = Schedulers.newBoundedElastic(2, 32, "protected-main-push-protocol");
        scenarioRoot = fixture(() -> {
            Path target = Path.of("target");
            Files.createDirectories(target);
            return Files.createTempDirectory(target, "protected-main-push-");
        });
        hostedRoot = scenarioRoot.resolve("hosted");
        quarantineRoot = scenarioRoot.resolve("physical-quarantine");
        jdbcUrl = "jdbc:sqlite:" + scenarioRoot.resolve("application.sqlite");
        catalogSqlite = new SqliteNamespaceCatalogAdapter(jdbcUrl, 1, 32);
        catalogSqlite.initialize().block();
        namespaceCatalog = new NamespaceCatalogService(catalogSqlite, catalogSqlite);
        bootstrapProvenance = new SqliteBootstrapProvenanceStore(jdbcUrl, 1, 32);
        bootstrapProvenance.initialize().block();
        acceptedAudits = new SqliteAcceptedReceivePackAuditStore(jdbcUrl, 1, 32);
        acceptedAudits.initialize().block();
        permissionDenials = new SqliteReceivePackPermissionDenialAuditStore(jdbcUrl, 1, 32);
        permissionDenials.initialize().block();
        policyDenials = new SqliteRawReceivePackDenialAuditStore(jdbcUrl, 1, 32);
        policyDenials.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(scenarioRoot.resolve("governance.git"));
        hostedBootstrap = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
        hostedMutation = new LocalBareHostedRawReceivePackMutationAdapter(hostedRoot);
        receivePackProtocol = new LocalBareSshGitProtocolAdapter(
                hostedRoot, quarantineRoot, receivePackPolicy(), protocolScheduler);
    }

    void resolveCanonicalRoute(String route, String repositoryLabel) {
        requireEqual(ROUTE, route, "canonical route fixture");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository UUID fixture label");
        NamespacePath group = path("engineering/platform");
        namespaceCatalog.createHierarchy(group).block();
        var metadata = namespaceCatalog.createGovernedRepositoryPending(
                new CreateRepositoryCommand(group, "road-runner"),
                FAMILY,
                "GOVERNANCE_BOOTSTRAP_PENDING").block();
        require(metadata != null, "durable pending repository metadata");
        repositoryId = metadata.repositoryId();
        var first = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        var second = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        require(first != null && second != null, "canonical route resolution");
        requireEqual(repositoryId, first.repositoryId(), "first stable repository UUID resolution");
        requireEqual(repositoryId, second.repositoryId(), "repeated stable repository UUID resolution");
        UUID.fromString(repositoryId.toString());
    }

    void grantCurrentRepositoryPermission(
            String principal, String permission, String repositoryLabel) {
        requireEqual(PRINCIPAL, principal, "principal fixture");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "repository permission fixture");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository UUID fixture label");
        catalogSqlite.saveCurrentRepositoryPermissionGrant(new CurrentRepositoryPermissionGrantRow(
                principal, repositoryId, RepositoryPermission.REPOSITORY_PUSH)).block();
        var current = catalogSqlite.findCurrentPushAuthority(principal, repositoryId).block();
        require(current != null, "durable repository-scoped push grant");
        requireEqual(RepositoryPermission.REPOSITORY_PUSH,
                current.permission(), "current direct repository permission");
    }

    void createWritableExactlyBoundRepository(
            String repositoryLabel,
            String writeState,
            String revision,
            String family,
            String version,
            String semanticHash) {
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository UUID fixture label");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                writeState, "current write state fixture");
        requireEqual("2", revision, "scenario-private binding revision");
        requireEqual(FAMILY, family, "profile family fixture");
        requireEqual(VERSION_1_1, version, "profile version fixture");
        requireEqual(EXPECTED_HASH, semanticHash, "profile semantic hash fixture");

        var publisher = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceGit);
        String yaml1 = resource("protected-main-via-pr-1.0.0.yaml");
        String yaml11 = resource("protected-main-via-pr-1.1.0.yaml");
        profile1 = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_0, yaml1)).block();
        profile11 = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_1, yaml11)).block();
        require(profile1 != null && profile11 != null, "scenario-private immutable profile publication");
        requireEqual(EXPECTED_HASH, profile11.semanticHash(), "published exact 1.1.0 semantic hash");
        requireEqual(yaml1, profile1.sourceYaml(), "preserved immutable 1.0.0 source");

        RepositoryProfileBinding initial = governanceGit.create(new RepositoryProfileBinding(
                repositoryId.toString(), 1, FAMILY, VERSION_1_0, profile1.semanticHash())).block();
        require(initial != null, "initial binding revision");
        binding = governanceGit.appendCompatibleUpgrade(
                repositoryId.toString(),
                initial.revision(),
                initial.semanticHash(),
                new RepositoryProfileBinding(
                        repositoryId.toString(), 2, FAMILY, VERSION_1_1, profile11.semanticHash()))
                .block();
        require(binding != null, "scenario-private exact binding revision");
        requireEqual(2L, binding.revision(), "selected exact binding revision");
        requireEqual(profile1, governanceGit.resolve(FAMILY, VERSION_1_0).block(),
                "preserved immutable 1.0.0 profile");

        commitA = hostedBootstrap.createSeedCommit(repositoryId.toString()).block();
        var bootstrap = new InitializeGovernedRepositoryUseCase(
                (actor, repository) -> PRINCIPAL.equals(actor),
                governanceGit,
                governanceGit,
                hostedBootstrap,
                bootstrapProvenance);
        var receipt = bootstrap.initialize(new InitializeGovernedRepositoryCommand(
                repositoryId.toString(),
                PRINCIPAL,
                binding.revision(),
                binding.family(),
                binding.version(),
                binding.semanticHash(),
                commitA,
                "req-push-003-bootstrap")).block();
        require(receipt != null && receipt.writable(), "verified bootstrap before writability");
        requireEqual(writeState, bootstrapProvenance.writeState(repositoryId.toString()).block(),
                "durable current repository writability");

        StrictPolicyYamlValidator strictValidator = new StrictPolicyYamlValidator();
        PolicyYamlValidator countingValidator = yaml -> Mono.defer(() -> {
            profileValidations.incrementAndGet();
            return strictValidator.validate(yaml);
        });
        governedPush = new ExecuteGovernedReceivePackUseCase(
                (currentPrincipal, stableRepositoryId) -> Mono.defer(() -> {
                    authorityReads.incrementAndGet();
                    return catalogSqlite.findCurrentPushAuthority(
                                    currentPrincipal, UUID.fromString(stableRepositoryId))
                            .map(value -> new CurrentPushRepositoryAuthority(
                                    value.principalId(),
                                    value.repositoryId().toString(),
                                    value.permission().name(),
                                    value.writeState()));
                }),
                stableRepositoryId -> Mono.defer(() -> {
                    bindingReads.incrementAndGet();
                    return governanceGit.resolve(stableRepositoryId);
                }),
                (selectedFamily, selectedVersion) -> Mono.defer(() -> {
                    profileReads.incrementAndGet();
                    return governanceGit.resolve(selectedFamily, selectedVersion);
                }),
                countingValidator,
                acceptedAudits,
                permissionDenials,
                this::recordPolicyDenials);
    }

    void assertSymbolicDefaultBranchContext(String symbolicRef, String targetRef) {
        requireEqual(Constants.HEAD, symbolicRef, "symbolic ref fixture");
        requireEqual(MAIN_REF, targetRef, "symbolic target fixture");
        fixture(() -> {
            try (Repository repository = openTarget()) {
                Ref head = repository.exactRef(symbolicRef);
                require(head != null && head.isSymbolic(), "symbolic HEAD fixture");
                requireEqual(targetRef, head.getTarget().getName(), "HEAD target fixture only");
            }
            return null;
        });
    }

    void assertExactInitialRef(String refName, String commitLabel) {
        requireEqual(MAIN_REF, refName, "exact initial ref");
        requireEqual("A", commitLabel, "initial commit label");
        requireObjectId(commitA, "real commit A");
        initialRefs = hostedMutation.refs(repositoryId.toString()).block();
        require(initialRefs != null, "initial complete ref snapshot");
        requireEqual(Map.of(MAIN_REF, commitA), initialRefs, "exact initial main ref A");
        require(ordinaryObjectPresent(commitA), "A visible in ordinary target object storage");
        initialOrdinaryObjectFiles = ordinaryObjectFiles();
        require(!initialOrdinaryObjectFiles.isEmpty(), "ordinary target object file snapshot");
    }

    void createIncomingDescendant(String descendantLabel, String ancestorLabel) {
        requireEqual("B", descendantLabel, "incoming descendant label");
        requireEqual("A", ancestorLabel, "incoming ancestor label");
        PackedCommit packed = fixture(this::packRealDescendant);
        commitB = packed.objectId();
        commitBTree = packed.treeObjectId();
        packB = packed.pack();
        changeKind = ChangeKind.FAST_FORWARD;
        requireObjectId(commitB, "real commit B");
        requireObjectId(commitBTree, "real tree closure for B");
        requireEqual(commitA, packed.parentObjectId(), "B's exact real parent A");
        assertRealPackForB();
        require(!ordinaryObjectPresent(commitB),
                "incoming B absent from ordinary target object storage");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "ordinary object visibility unchanged while preparing client pack");
    }

    void createIncomingDivergent(String divergentLabel, String existingLabel) {
        requireEqual("B", divergentLabel, "incoming divergent label");
        requireEqual("A", existingLabel, "existing commit label");
        PackedCommit packed = fixture(this::packRealDivergent);
        commitB = packed.objectId();
        commitBTree = packed.treeObjectId();
        packB = packed.pack();
        changeKind = ChangeKind.NON_FAST_FORWARD;
        requireObjectId(commitB, "real divergent commit B");
        requireObjectId(commitBTree, "real divergent B tree closure");
        requireEqual(RawReceivePackRefCommand.ZERO_OBJECT_ID,
                packed.parentObjectId(), "divergent B has no parent");
        require(!commitA.equals(commitB), "distinct divergent A and B object identities");
        assertRealPackForB();
        require(!ordinaryObjectPresent(commitB),
                "divergent B absent from ordinary target object storage");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "ordinary object visibility unchanged while preparing divergent client pack");
    }

    void useExactAllZeroAbsenceSentinel() {
        commitB = RawReceivePackRefCommand.ZERO_OBJECT_ID;
        commitBTree = null;
        packB = new byte[0];
        changeKind = ChangeKind.DELETION;
        requireEqual("0000000000000000000000000000000000000000",
                commitB, "exact all-zero SHA-1 absence sentinel");
    }

    void captureCompleteTargetSnapshots() {
        initialRefs = hostedMutation.refs(repositoryId.toString()).block();
        require(initialRefs != null, "complete target-ref snapshot before attempt");
        requireEqual(Map.of(MAIN_REF, commitA), initialRefs,
                "complete target-ref snapshot contains only main at A");
        initialOrdinaryObjectFiles = ordinaryObjectFiles();
        require(!initialOrdinaryObjectFiles.isEmpty(),
                "complete ordinary target object-file snapshot before attempt");
        require(ordinaryObjectPresent(commitA), "A readable from ordinary target storage");
        if (changeKind == ChangeKind.NON_FAST_FORWARD) {
            require(!ordinaryObjectPresent(commitB),
                    "divergent B absent from ordinary target storage at snapshot");
        }
    }

    void startFastForward(
            String principal, String refName, String oldLabel, String newLabel) {
        requireEqual(PRINCIPAL, principal, "push principal");
        requireEqual(MAIN_REF, refName, "pushed exact ref");
        requireEqual("A", oldLabel, "expected-old label");
        requireEqual("B", newLabel, "incoming-new label");
        requireEqual(ChangeKind.FAST_FORWARD, changeKind, "fast-forward fixture kind");
        startReceivePack(principal, commitB);
    }

    void startProtectedMainChange(
            String principal,
            String change,
            String refName,
            String oldLabel,
            String newObject,
            String adapterName) {
        requireEqual(PRINCIPAL, principal, "push principal");
        requireEqual(MAIN_REF, refName, "pushed exact ref");
        requireEqual("A", oldLabel, "expected-old label");
        requireEqual("LocalBareSshGitProtocolAdapter", adapterName,
                "production receive-pack adapter");
        ChangeKind expectedKind = switch (change) {
            case "non-fast-forward force update" -> ChangeKind.NON_FAST_FORWARD;
            case "deletion" -> ChangeKind.DELETION;
            default -> throw new AssertionError("Unexpected REQ-PUSH-004 change " + change);
        };
        requireEqual(expectedKind, changeKind, "selected REQ-PUSH-004 production path");
        requireEqual(commitB, objectIdFor(newObject), "exact proposed new object");
        startReceivePack(principal, commitB);
    }

    void assertCommandFlushThenRealPack(String commitLabel) {
        requireEqual("B", commitLabel, "packed commit label");
        requireEqual(ChangeKind.NON_FAST_FORWARD, changeKind,
                "non-fast-forward pack input path");
        assertRealPackForB();
        requireEqual(packB.length, postFlushByteCount,
                "command flush followed by the complete real B pack");
        require(postFlushByteCount > 0, "nonempty bytes after command flush");
    }

    void assertCommandFlushThenImmediateEof() {
        requireEqual(ChangeKind.DELETION, changeKind, "deletion input path");
        requireEqual(0, packB.length, "deletion has no pack fixture bytes");
        requireEqual(0, postFlushByteCount,
                "command flush followed immediately by EOF with zero pack bytes");
        require(receivePackInput.length >= 4, "framed deletion input");
        requireEqual("0000", new String(
                receivePackInput,
                receivePackInput.length - 4,
                4,
                StandardCharsets.US_ASCII), "terminal deletion command flush");
    }

    void assertIncomingCommitIsPhysicallyQuarantined(String commitLabel) {
        requireEqual("B", commitLabel, "quarantined commit label");
        require(!ordinaryObjectPresent(commitB),
                "B absent from ordinary target storage before policy execution");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "ordinary object visibility unchanged before policy execution");
        List<Path> attempts = quarantineAttempts();
        requireEqual(1, attempts.size(), "one fresh physical per-attempt quarantine");
        fixture(() -> {
            try (Repository quarantine = new FileRepositoryBuilder()
                    .setGitDir(attempts.getFirst().toFile())
                    .setBare()
                    .build()) {
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitA)),
                        "quarantine alternate access to target A");
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitB)),
                        "incoming B physically visible in quarantine");
            }
            return null;
        });
    }

    void assertDivergentCommitPhysicallyQuarantined(String commitLabel) {
        requireEqual("B", commitLabel, "quarantined divergent commit label");
        requireEqual(ChangeKind.NON_FAST_FORWARD, changeKind,
                "non-fast-forward quarantine path");
        require(!ordinaryObjectPresent(commitB),
                "divergent B absent from ordinary target storage before policy");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "ordinary object files unchanged before non-fast-forward policy");
        Path attempt = onlyQuarantineAttempt();
        List<String> receivedFiles = receivedObjectFiles(attempt);
        String looseB = commitB.substring(0, 2) + "/" + commitB.substring(2);
        require(receivedFiles.contains(looseB)
                        || receivedFiles.stream().anyMatch(value -> value.endsWith(".pack")),
                "divergent B has physical received storage in quarantine");
        fixture(() -> {
            try (Repository quarantine = new FileRepositoryBuilder()
                    .setGitDir(attempt.toFile())
                    .setBare()
                    .build();
                    RevWalk walk = new RevWalk(quarantine)) {
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitA)),
                        "quarantine alternate access to target A");
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitB)),
                        "divergent B physically visible in quarantine");
                var parsedB = walk.parseCommit(ObjectId.fromString(commitB));
                requireEqual(0, parsedB.getParentCount(), "divergent B remains a root commit");
                requireEqual(commitBTree, parsedB.getTree().name(),
                        "quarantined B has its exact real tree closure");
                require(quarantine.getObjectDatabase().has(parsedB.getTree()),
                        "quarantined B tree closure is readable");
            }
            return null;
        });
    }

    void assertDeletionQuarantineUsesOnlyTargetAlternate(String commitLabel) {
        requireEqual("A", commitLabel, "alternate-readable commit label");
        requireEqual(ChangeKind.DELETION, changeKind, "deletion quarantine path");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "ordinary object files unchanged before deletion policy");
        Path attempt = onlyQuarantineAttempt();
        requireEqual(List.of(), receivedObjectFiles(attempt),
                "no received loose-object, pack, or pack-index files for deletion");
        fixture(() -> {
            Path alternateFile = attempt.resolve("objects/info/alternates");
            require(Files.isRegularFile(alternateFile), "physical target-object alternate file");
            requireEqual(targetGitDirectory().resolve("objects").toRealPath().toString(),
                    Files.readString(alternateFile, StandardCharsets.UTF_8).strip(),
                    "exact ordinary target-object alternate");
            try (Repository quarantine = new FileRepositoryBuilder()
                    .setGitDir(attempt.toFile())
                    .setBare()
                    .build();
                    RevWalk walk = new RevWalk(quarantine)) {
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitA)),
                        "deletion quarantine reads A through target alternate");
                requireEqual(commitA,
                        walk.parseCommit(ObjectId.fromString(commitA)).name(),
                        "alternate-readable real commit A");
            }
            return null;
        });
    }

    void executeAndAssertFreshRevalidation(
            String principal, String permission, String writeState) {
        requireEqual(PRINCIPAL, principal, "fresh authority principal");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "fresh permission fixture");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                writeState, "fresh write-state fixture");
        permitExecution.countDown();
        awaitProtocolCompletion();
        require(protocolFailure == null, "policy denial returned control to JGit without adapter failure");
        requireEqual(1, authorityReads.get(),
                "one fresh permission and writability read by stable repository UUID");
        requireEqual(1, bindingReads.get(), "one fresh exact binding read");
        requireEqual(1, profileReads.get(), "one fresh immutable profile read");
        requireEqual(1, profileValidations.get(),
                "one fresh profile source/stored/compiled integrity validation");
        requireEqual(repositoryId.toString(), evaluatedRequest.repositoryId(),
                "policy request stable repository UUID");
        requireEqual(PRINCIPAL, evaluatedRequest.principalId(),
                "policy request authenticated principal");
        requireEqual(2L, binding.revision(), "fresh exact binding revision");
        requireEqual(FAMILY, binding.family(), "fresh exact profile family");
        requireEqual(VERSION_1_1, binding.version(), "fresh exact profile version");
        requireEqual(EXPECTED_HASH, binding.semanticHash(), "fresh exact profile hash");
    }

    void assertExactPolicyDenial(
            String refName, String decision, String code, String message) {
        requireEqual(MAIN_REF, refName, "policy-evaluated exact ref");
        requireEqual(Decision.DENY.name(), decision, "policy decision fixture");
        requireEqual(DIAGNOSTIC_CODE, code, "policy diagnostic fixture");
        requireEqual(DIAGNOSTIC_MESSAGE, message, "policy message fixture");
        denialRecords = policyDenials.findByRepository(repositoryId.toString()).block();
        require(denialRecords != null, "production policy-denial integration query");
        requireEqual(1, denialRecords.size(),
                "production governed receive-pack policy-denial audit boundary");
        RawReceivePackDenialAudit record = denialRecords.getFirst();
        requireEqual(Decision.DENY, record.decision(), "exact compiled policy decision");
        requireEqual(code, record.diagnosticCode(), "exact compiled policy diagnostic");
        requireEqual(message, record.diagnosticMessage(), "exact compiled policy message");
    }

    void assertExactDenialAudit(
            String repositoryLabel,
            String principal,
            String refName,
            String oldLabel,
            String newLabel,
            String revision,
            String decision,
            String code) {
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository UUID fixture label");
        requireEqual(PRINCIPAL, principal, "audit principal fixture");
        requireEqual(MAIN_REF, refName, "audit ref fixture");
        requireEqual("A", oldLabel, "audit old-object label");
        requireEqual("B", newLabel, "audit new-object label");
        requireEqual("2", revision, "audit binding revision fixture");
        requireEqual(Decision.DENY.name(), decision, "audit decision fixture");
        requireEqual(DIAGNOSTIC_CODE, code, "audit diagnostic fixture");
        requireEqual(1, denialRecords.size(), "one exact command-level denial audit");
        assertExactAudit(denialRecords.getFirst());
    }

    void assertExistingRawDenialAudit(
            String auditType,
            String repositoryLabel,
            String principal,
            String refName,
            String oldLabel,
            String newObject,
            String revision,
            String decision,
            String code) {
        requireEqual("RawReceivePackDenialAudit", auditType, "existing denial audit type");
        requireEqual(REPOSITORY_LABEL, repositoryLabel, "repository UUID fixture label");
        requireEqual(PRINCIPAL, principal, "audit principal fixture");
        requireEqual(MAIN_REF, refName, "audit ref fixture");
        requireEqual("A", oldLabel, "audit old-object label");
        requireEqual("2", revision, "audit binding revision fixture");
        requireEqual(Decision.DENY.name(), decision, "audit decision fixture");
        requireEqual(DIAGNOSTIC_CODE, code, "audit diagnostic fixture");
        requireEqual(1, denialRecords.size(), "one existing durable raw denial audit");
        requireEqual(objectIdFor(newObject), denialRecords.getFirst().newObjectId(),
                "exact audited new object");
        assertExactAudit(denialRecords.getFirst());
    }

    void assertAuditPreservesNewObjectVerbatim(String newObject, String fieldName) {
        requireEqual("RawReceivePackDenialAudit.newObjectId", fieldName,
                "raw denial audit field fixture");
        requireEqual(1, denialRecords.size(), "one raw denial audit for verbatim assertion");
        requireEqual(objectIdFor(newObject), denialRecords.getFirst().newObjectId(),
                "verbatim raw receive-pack new object ID");
        if (changeKind == ChangeKind.DELETION) {
            requireEqual(RawReceivePackRefCommand.ZERO_OBJECT_ID,
                    denialRecords.getFirst().newObjectId(),
                    "forty-zero deletion object ID preserved verbatim");
        }
    }

    void assertAuditCommittedBeforeGenericRejection(String rejection) {
        requireEqual("ng " + MAIN_REF + " ref update rejected", rejection,
                "generic receive-pack rejection fixture");
        String response = new String(protocolResponse, StandardCharsets.UTF_8);
        require(response.contains(rejection), "generic rejection was reported");
        require(denialCommitOrder > 0, "durable denial transaction completion was observed");
        require(rejectionReportOrder > 0, "generic rejection report was observed");
        require(denialCommitOrder < rejectionReportOrder,
                "durable denial audit committed before generic rejection reporting");
    }

    void assertSanitizedProtocolResponse() {
        String response = new String(protocolResponse, StandardCharsets.UTF_8);
        String error = new String(protocolError, StandardCharsets.UTF_8);
        String genericRejection = "ng " + MAIN_REF + " ref update rejected";
        requireEqual(1, occurrences(response, genericRejection),
                "one generic command rejection and no alternative command diagnostic");
        requireEqual("", error, "empty receive-pack diagnostic stream");
        List<String> forbidden = List.of(
                DIAGNOSTIC_CODE,
                DIAGNOSTIC_MESSAGE,
                FAMILY,
                VERSION_1_1,
                EXPECTED_HASH,
                repositoryId.toString(),
                ROUTE,
                "jdbc:sqlite:",
                scenarioRoot.toString(),
                hostedRoot.toString(),
                quarantineRoot.toString(),
                "SecurityException");
        for (String value : forbidden) {
            require(!response.contains(value), "no response disclosure of " + value);
            require(!error.contains(value), "no error disclosure of " + value);
        }
    }

    void assertNoAcceptancePromotionCompletionOrMutation() {
        requireEqual(0, acceptedIntentCount(), "no accepted push intent");
        require(!ordinaryObjectPresent(commitB), "no incoming object promotion");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "ordinary target object visibility exactly unchanged");
        requireEqual(0, completionCalls.get(), "no post-receive completion invocation");
        requireEqual(initialRefs, hostedMutation.refs(repositoryId.toString()).block(),
                "complete target ref snapshot unchanged");
    }

    void assertNoAcceptancePromotionCompletionOrMutationForCurrentChange() {
        requireEqual(0, acceptedIntentCount(), "no accepted push intent");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "no ordinary object-file promotion");
        if (changeKind == ChangeKind.NON_FAST_FORWARD) {
            require(!ordinaryObjectPresent(commitB),
                    "divergent B remains absent from ordinary target storage");
        }
        requireEqual(0, completionCalls.get(), "no post-receive completion invocation");
        requireEqual(initialRefs, hostedMutation.refs(repositoryId.toString()).block(),
                "no target ref mutation");
    }

    void assertQuarantineRemoved() {
        requireEqual(0, quarantineAttempts().size(), "physical per-attempt quarantine removed");
    }

    void assertCompleteTargetSnapshotsUnchanged(String refName, String commitLabel) {
        requireEqual(MAIN_REF, refName, "unchanged exact ref");
        requireEqual("A", commitLabel, "unchanged real commit label");
        Map<String, String> currentRefs = hostedMutation.refs(repositoryId.toString()).block();
        requireEqual(initialRefs, currentRefs, "complete target-ref snapshot exactly unchanged");
        requireEqual(commitA, currentRefs.get(MAIN_REF), "main remains exactly at real A");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "complete ordinary target object-file snapshot exactly unchanged");
        require(ordinaryObjectPresent(commitA), "real A remains ordinarily readable");
        if (changeKind == ChangeKind.NON_FAST_FORWARD) {
            require(!ordinaryObjectPresent(commitB),
                    "divergent B remains absent from ordinary target storage after denial");
        }
    }

    void assertExactTargetStateUnchanged(
            String refName, String oldLabel, String incomingLabel) {
        requireEqual(MAIN_REF, refName, "unchanged exact ref");
        requireEqual("A", oldLabel, "unchanged old commit label");
        requireEqual("B", incomingLabel, "absent incoming commit label");
        Map<String, String> currentRefs = hostedMutation.refs(repositoryId.toString()).block();
        requireEqual(initialRefs, currentRefs, "complete target ref snapshot remains unchanged");
        requireEqual(commitA, currentRefs.get(MAIN_REF), "main remains exactly at real A");
        require(ordinaryObjectPresent(commitA), "real A remains ordinarily visible");
        require(!ordinaryObjectPresent(commitB), "real B remains absent from ordinary storage");
        requireEqual(initialOrdinaryObjectFiles, ordinaryObjectFiles(),
                "ordinary object visibility remains exactly unchanged");
    }

    void assertDenialAuditSurvivesReopen() {
        policyDenials.close();
        policyDenials = new SqliteRawReceivePackDenialAuditStore(jdbcUrl, 1, 32);
        policyDenials.initialize().block();
        List<RawReceivePackDenialAudit> reopened =
                policyDenials.findByRepository(repositoryId.toString()).block();
        require(reopened != null, "reopened raw denial audit query");
        requireEqual(1, reopened.size(), "one durable denial audit after store reopen");
        assertExactAudit(reopened.getFirst());
    }

    void assertRawDenialAuditSurvivesReopen(String auditType) {
        requireEqual("RawReceivePackDenialAudit", auditType, "reopened denial audit type");
        assertDenialAuditSurvivesReopen();
    }

    private SshReceivePackPolicyPort receivePackPolicy() {
        return new SshReceivePackPolicyPort() {
            @Override
            public Admission evaluate(Request request) {
                evaluatedRequest = request;
                policyBoundaryReached.countDown();
                await(permitExecution, "fresh policy execution release");
                require(governedPush != null, "configured governed push use case");
                requireEqual(1, request.commands().size(), "one policy command");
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
                        binding.revision(),
                        binding.family(),
                        binding.version(),
                        binding.semanticHash(),
                        RawReceivePackInvocationKind.RAW_RECEIVE_PACK,
                        commands)).block();
                return Admission.allow(admission.attemptId());
            }

            @Override
            public void complete(Completion completion) {
                completionCalls.incrementAndGet();
                throw new AssertionError("Policy-denied receive-pack must not complete acceptance");
            }
        };
    }

    private Mono<Void> recordPolicyDenials(List<RawReceivePackDenialAudit> audits) {
        return policyDenials.recordDeniedCommandSet(audits).doOnSuccess(ignored ->
                denialCommitOrder = eventOrder.incrementAndGet());
    }

    private void assertExactAudit(RawReceivePackDenialAudit audit) {
        requireEqual(repositoryId.toString(), audit.repositoryId(),
                "durable stable repository UUID");
        requireEqual(PRINCIPAL, audit.actorId(), "durable actor Alice");
        requireEqual(PRINCIPAL, audit.principalId(), "durable authenticated principal Alice");
        requireEqual(RawReceivePackInvocationKind.RAW_RECEIVE_PACK,
                audit.invocationKind(), "durable raw receive-pack invocation");
        requireEqual(FAMILY, audit.profileFamily(), "durable exact profile family");
        requireEqual(VERSION_1_1, audit.profileVersion(), "durable exact profile version");
        requireEqual(EXPECTED_HASH, audit.semanticHash(), "durable exact profile hash");
        requireEqual(2L, audit.bindingRevision(), "durable exact binding revision");
        requireEqual(MAIN_REF, audit.refName(), "durable exact ref");
        requireEqual(commitA, audit.oldObjectId(), "durable exact old object A");
        requireEqual(commitB, audit.newObjectId(), "durable exact incoming object B");
        requireEqual(Decision.DENY, audit.decision(), "durable exact policy decision");
        requireEqual(DIAGNOSTIC_CODE, audit.diagnosticCode(),
                "durable stable policy diagnostic code");
        requireEqual(DIAGNOSTIC_MESSAGE, audit.diagnosticMessage(),
                "durable stable policy diagnostic message");
    }

    private void awaitProtocolCompletion() {
        try {
            protocolExecution.get(20, TimeUnit.SECONDS);
        } catch (Exception failure) {
            protocolFailure = failure;
        } finally {
            protocolResponse = responseOutput.toByteArray();
            protocolError = errorOutput.toByteArray();
        }
    }

    private void startReceivePack(String principal, String newObjectId) {
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try {
            writePacket(input, commitA + " " + newObjectId + " " + MAIN_REF
                    + "\0report-status\n");
            writeFlush(input);
            int flushEnd = input.size();
            input.write(packB);
            receivePackInput = input.toByteArray();
            postFlushByteCount = receivePackInput.length - flushEnd;
        } catch (IOException failure) {
            throw new AssertionError("Could not frame receive-pack input", failure);
        }
        responseOutput = new OrderingResponseOutputStream();
        errorOutput = new ByteArrayOutputStream();
        protocolExecution = receivePackProtocol.execute(new SshGitProtocolPort.Request(
                        SshGitCommand.RECEIVE_PACK,
                        principal,
                        repositoryId.toString(),
                        new ByteArrayInputStream(receivePackInput),
                        responseOutput,
                        errorOutput))
                .doOnError(failure -> protocolFailure = failure)
                .toFuture();
        await(policyBoundaryReached, "production JGit pre-receive policy boundary");
        require(evaluatedRequest != null, "one production policy request");
        requireEqual(1, evaluatedRequest.commands().size(), "one-command receive-pack boundary");
        var command = evaluatedRequest.commands().getFirst();
        requireEqual(MAIN_REF, command.refName(), "production policy command exact ref");
        requireEqual(commitA, command.oldObjectId(), "production policy command exact old A");
        requireEqual(newObjectId, command.newObjectId(),
                "production policy command exact proposed new object");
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
                commit.setMessage("Protected main update denied by exact policy\n");
                objectId = inserter.insert(commit);
                inserter.flush();
            }
            String parent;
            ByteArrayOutputStream pack = new ByteArrayOutputStream();
            try (RevWalk walk = new RevWalk(repository);
                    PackWriter writer = new PackWriter(repository)) {
                var parsed = walk.parseCommit(objectId);
                parent = parsed.getParent(0).name();
                writer.preparePack(List.<RevObject>of(
                        parsed, walk.parseAny(tree)).iterator());
                writer.writePack(
                        NullProgressMonitor.INSTANCE,
                        NullProgressMonitor.INSTANCE,
                        pack);
            }
            return new PackedCommit(
                    objectId.name(), parent, tree.name(), pack.toByteArray());
        }
    }

    private PackedCommit packRealDivergent() throws Exception {
        Path clientGit = scenarioRoot.resolve("divergent-client.git");
        try (Repository repository = FileRepositoryBuilder.create(clientGit.toFile())) {
            repository.create(true);
            Path alternates = clientGit.resolve("objects/info/alternates");
            Files.createDirectories(alternates.getParent());
            Files.writeString(
                    alternates,
                    targetGitDirectory().resolve("objects").toRealPath() + "\n",
                    StandardCharsets.UTF_8);
            ObjectId objectId;
            ObjectId tree;
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                tree = inserter.insert(Constants.OBJ_TREE, new byte[0]);
                CommitBuilder commit = new CommitBuilder();
                commit.setTreeId(tree);
                commit.setAuthor(COMMITTER);
                commit.setCommitter(COMMITTER);
                commit.setMessage("Divergent protected main update denied by exact policy\n");
                objectId = inserter.insert(commit);
                inserter.flush();
            }
            ByteArrayOutputStream pack = new ByteArrayOutputStream();
            try (RevWalk walk = new RevWalk(repository);
                    PackWriter writer = new PackWriter(repository)) {
                var parsedA = walk.parseCommit(ObjectId.fromString(commitA));
                var parsedB = walk.parseCommit(objectId);
                requireEqual(0, parsedB.getParentCount(), "real divergent B parent count");
                require(!walk.isMergedInto(parsedA, parsedB),
                        "real A is not an ancestor of divergent B");
                writer.preparePack(List.<RevObject>of(
                        parsedB, walk.parseAny(tree)).iterator());
                writer.writePack(
                        NullProgressMonitor.INSTANCE,
                        NullProgressMonitor.INSTANCE,
                        pack);
            }
            return new PackedCommit(
                    objectId.name(),
                    RawReceivePackRefCommand.ZERO_OBJECT_ID,
                    tree.name(),
                    pack.toByteArray());
        }
    }

    private String resource(String name) {
        return fixture(() -> {
            String location = "/works/magrathea/git/governance/profiles/" + name;
            try (InputStream input = ProtectedMainQuarantinedPushAcceptanceHarness.class
                    .getResourceAsStream(location)) {
                if (input == null) {
                    throw new IOException("Missing profile resource " + location);
                }
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        });
    }

    private boolean ordinaryObjectPresent(String objectId) {
        return fixture(() -> {
            try (Repository repository = openTarget()) {
                return repository.getObjectDatabase().has(ObjectId.fromString(objectId));
            }
        });
    }

    private List<String> ordinaryObjectFiles() {
        return fixture(() -> {
            Path objects = targetGitDirectory().resolve("objects");
            try (var paths = Files.walk(objects)) {
                return paths.filter(Files::isRegularFile)
                        .map(objects::relativize)
                        .map(Path::toString)
                        .sorted()
                        .toList();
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

    private Path onlyQuarantineAttempt() {
        List<Path> attempts = quarantineAttempts();
        requireEqual(1, attempts.size(), "one fresh physical per-attempt quarantine");
        return attempts.getFirst();
    }

    private List<String> receivedObjectFiles(Path quarantine) {
        return fixture(() -> {
            Path objects = quarantine.resolve("objects");
            try (var paths = Files.walk(objects)) {
                return paths.filter(Files::isRegularFile)
                        .map(objects::relativize)
                        .map(Path::toString)
                        .map(value -> value.replace('\\', '/'))
                        .filter(value -> value.matches("[0-9a-f]{2}/[0-9a-f]{38}")
                                || value.matches("pack/.*\\.(pack|idx)"))
                        .sorted()
                        .toList();
            }
        });
    }

    private void assertRealPackForB() {
        require(packB.length > 32, "non-empty real Git pack for B closure");
        requireEqual("PACK", new String(packB, 0, 4, StandardCharsets.US_ASCII),
                "Git pack framing");
    }

    private String objectIdFor(String labelOrObjectId) {
        return switch (labelOrObjectId) {
            case "A" -> commitA;
            case "B" -> commitB;
            case RawReceivePackRefCommand.ZERO_OBJECT_ID -> RawReceivePackRefCommand.ZERO_OBJECT_ID;
            default -> throw new AssertionError("Unexpected object fixture " + labelOrObjectId);
        };
    }

    private int acceptedIntentCount() {
        return fixture(() -> {
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                    PreparedStatement statement = connection.prepareStatement("""
                            SELECT COUNT(*) FROM accepted_receive_pack_attempt
                            WHERE repository_id = ?
                            """)) {
                statement.setString(1, repositoryId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "accepted intent count result");
                    return result.getInt(1);
                }
            }
        });
    }

    private Repository openTarget() throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(targetGitDirectory().toFile())
                .setBare()
                .build();
    }

    private Path targetGitDirectory() {
        return hostedRoot.resolve(encoded(repositoryId.toString()) + ".git");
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
            governanceGit.close();
            bootstrapProvenance.close();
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

    private static int occurrences(String value, String fragment) {
        int count = 0;
        int offset = 0;
        while ((offset = value.indexOf(fragment, offset)) >= 0) {
            count++;
            offset += fragment.length();
        }
        return count;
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
        require(value != null && value.matches("[0-9a-f]{40}"),
                description + " exact SHA-1 ID");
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

    private final class OrderingResponseOutputStream extends ByteArrayOutputStream {

        private boolean rejectionObserved;

        @Override
        public synchronized void write(int value) {
            super.write(value);
            observeGenericRejection();
        }

        @Override
        public synchronized void write(byte[] values, int offset, int length) {
            super.write(values, offset, length);
            observeGenericRejection();
        }

        private void observeGenericRejection() {
            if (!rejectionObserved
                    && toString(StandardCharsets.UTF_8)
                            .contains("ng " + MAIN_REF + " ref update rejected")) {
                rejectionObserved = true;
                rejectionReportOrder = eventOrder.incrementAndGet();
            }
        }
    }

    private enum ChangeKind {
        FAST_FORWARD,
        NON_FAST_FORWARD,
        DELETION
    }

    private record PackedCommit(
            String objectId, String parentObjectId, String treeObjectId, byte[] pack) {
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
