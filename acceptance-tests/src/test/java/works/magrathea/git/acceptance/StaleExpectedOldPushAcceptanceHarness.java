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
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.jgit.internal.storage.pack.PackWriter;
import org.eclipse.jgit.lib.BatchRefUpdate;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.transport.ReceiveCommand;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.BeginGovernedReceivePackCommand;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.ExecuteGovernedReceivePackUseCase;
import works.magrathea.git.governance.application.GovernedReceivePackAdmission;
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
import works.magrathea.git.governance.repository.application.AcceptedReceivePackAudit;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.PolicyAllowedRawReceivePackCommandSet;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.RejectedStaleExpectedOld;
import works.magrathea.git.governance.repository.application.RejectedStaleExpectedOld.JGitResult;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.namespace.catalog.application.NamespaceCatalogService;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;
import works.magrathea.git.namespace.catalog.infrastructure.SqliteNamespaceCatalogAdapter;
import works.magrathea.git.namespace.catalog.repository.application.CurrentRepositoryPermissionGrantRow;
import works.magrathea.git.namespace.catalog.repository.application.GovernedRepositoryMetadataRow;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryPermission;
import works.magrathea.git.namespace.catalog.repository.application.RepositoryRow;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;
import works.magrathea.git.ssh.transport.application.SshGitCommand;
import works.magrathea.git.ssh.transport.application.SshGitProtocolPort;
import works.magrathea.git.ssh.transport.application.SshReceivePackPolicyPort;
import works.magrathea.git.ssh.transport.infrastructure.LocalBareSshGitProtocolAdapter;

/** Real SQLite/Governance-Git/JGit stale expected-old acceptance assembly for REQ-PUSH-005. */
final class StaleExpectedOldPushAcceptanceHarness implements AutoCloseable {

    private static final String ROUTE = "engineering/platform/road-runner";
    private static final UUID REPOSITORY_ID =
            UUID.fromString("6f3c2e6d-1ac8-4e7f-9a2b-104200000001");
    private static final String PRINCIPAL = "alice";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String VERSION_1_0 = "1.0.0";
    private static final String VERSION_1_1 = "1.1.0";
    private static final String EXPECTED_HASH =
            "sha256:665e98a35646320aedeb2ad443804afd663d3ef55f8eade4157c2c24e1ad087d";
    private static final String FEATURE_BRANCH = "feature/navigation";
    private static final String FEATURE_REF = Constants.R_HEADS + FEATURE_BRANCH;
    private static final PersonIdent COMMITTER = new PersonIdent(
            "Stale Push Acceptance",
            "stale-push-acceptance@localhost",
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
    private SqliteAcceptedReceivePackAuditStore acceptedAudits;
    private final SqliteReceivePackPermissionDenialAuditStore permissionDenials;
    private final SqliteRawReceivePackDenialAuditStore policyDenials;
    private final LocalBareGovernanceGitStore governanceGit;
    private final LocalBareHostedRepositoryBootstrapAdapter hostedBootstrap;
    private final LocalBareHostedRawReceivePackMutationAdapter hostedMutation;
    private final SshGitProtocolPort receivePackProtocol;
    private final CountDownLatch admissionPersisted = new CountDownLatch(1);
    private final CountDownLatch allowPreReceiveReturn = new CountDownLatch(1);
    private final AtomicInteger authorityReads = new AtomicInteger();
    private final AtomicInteger bindingReads = new AtomicInteger();
    private final AtomicInteger profileReads = new AtomicInteger();
    private final AtomicInteger profileValidations = new AtomicInteger();
    private final AtomicInteger completionCalls = new AtomicInteger();

    private PublishedProfileVersion profile1;
    private PublishedProfileVersion profile11;
    private RepositoryProfileBinding binding;
    private ExecuteGovernedReceivePackUseCase governedPush;
    private GovernedReceivePackAdmission admission;
    private String commitA;
    private String commitB;
    private String commitC;
    private byte[] packB = new byte[0];
    private Map<String, String> initialRefs = Map.of();
    private CompletableFuture<Void> protocolExecution;
    private Throwable protocolFailure;
    private byte[] protocolResponse = new byte[0];
    private byte[] protocolError = new byte[0];
    private String terminalOutcome;
    private String terminalRef;
    private String terminalExpected;
    private String terminalProposed;
    private String terminalObserved;
    private String terminalJGitResult;

    StaleExpectedOldPushAcceptanceHarness() throws Exception {
        fixtureScheduler = Schedulers.newBoundedElastic(2, 32, "req-push-005-fixture");
        protocolScheduler = Schedulers.newBoundedElastic(2, 32, "req-push-005-protocol");
        scenarioRoot = fixture(() -> {
            Path target = Path.of("target");
            Files.createDirectories(target);
            return Files.createTempDirectory(target, "req-push-005-");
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

    void resolveCanonicalRoute(String route, String repositoryId) {
        requireEqual(ROUTE, route, "canonical route fixture");
        requireEqual(REPOSITORY_ID.toString(), repositoryId, "stable repository UUID fixture");
        NamespacePath group = path("engineering/platform");
        namespaceCatalog.createHierarchy(group).block();
        var repository = new RepositoryRow(
                REPOSITORY_ID, group, "road-runner", path(ROUTE));
        var metadata = new GovernedRepositoryMetadataRow(
                REPOSITORY_ID,
                ROUTE,
                FAMILY,
                "GOVERNANCE_BOOTSTRAP_PENDING");
        requireEqual(metadata,
                catalogSqlite.createGovernedRepositoryPending(repository, metadata).block(),
                "fixed-UUID durable repository metadata");
        var first = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        var second = catalogSqlite.findRepositoryByCanonicalPath(path(route)).block();
        require(first != null && second != null, "canonical route resolution");
        requireEqual(REPOSITORY_ID, first.repositoryId(), "first stable UUID resolution");
        requireEqual(REPOSITORY_ID, second.repositoryId(), "repeated stable UUID resolution");
    }

    void grantCurrentRepositoryPermission(
            String principal, String permission, String repositoryId) {
        requireEqual(PRINCIPAL, principal, "principal fixture");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "repository permission fixture");
        requireEqual(REPOSITORY_ID.toString(), repositoryId, "permission stable UUID");
        catalogSqlite.saveCurrentRepositoryPermissionGrant(new CurrentRepositoryPermissionGrantRow(
                principal, REPOSITORY_ID, RepositoryPermission.REPOSITORY_PUSH)).block();
    }

    void createWritableExactlyBoundRepository(
            String repositoryId,
            String writeState,
            String revision,
            String family,
            String version,
            String semanticHash) {
        requireEqual(REPOSITORY_ID.toString(), repositoryId, "binding stable UUID");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                writeState, "write-state fixture");
        requireEqual("2", revision, "binding revision fixture");
        requireEqual(FAMILY, family, "profile family fixture");
        requireEqual(VERSION_1_1, version, "profile version fixture");
        requireEqual(EXPECTED_HASH, semanticHash, "profile hash fixture");

        var publisher = new PublishProfileVersionUseCase(
                new StrictPolicyYamlValidator(), governanceGit);
        String yaml1 = resource("protected-main-via-pr-1.0.0.yaml");
        String yaml11 = resource("protected-main-via-pr-1.1.0.yaml");
        profile1 = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_0, yaml1)).block();
        profile11 = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_1, yaml11)).block();
        require(profile1 != null && profile11 != null, "immutable profiles published");
        requireEqual(EXPECTED_HASH, profile11.semanticHash(), "exact 1.1.0 semantic hash");
        requireEqual(yaml1, profile1.sourceYaml(), "preserved immutable 1.0.0 source");

        RepositoryProfileBinding initial = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID.toString(), 1, FAMILY, VERSION_1_0, profile1.semanticHash())).block();
        require(initial != null, "initial binding revision");
        binding = governanceGit.appendCompatibleUpgrade(
                REPOSITORY_ID.toString(),
                initial.revision(),
                initial.semanticHash(),
                new RepositoryProfileBinding(
                        REPOSITORY_ID.toString(), 2, FAMILY, VERSION_1_1, profile11.semanticHash()))
                .block();
        require(binding != null, "exact immutable binding revision 2");

        commitA = hostedBootstrap.createSeedCommit(REPOSITORY_ID.toString()).block();
        var bootstrap = new InitializeGovernedRepositoryUseCase(
                (actor, repository) -> PRINCIPAL.equals(actor),
                governanceGit,
                governanceGit,
                hostedBootstrap,
                bootstrapProvenance);
        var receipt = bootstrap.initialize(new InitializeGovernedRepositoryCommand(
                REPOSITORY_ID.toString(),
                PRINCIPAL,
                binding.revision(),
                binding.family(),
                binding.version(),
                binding.semanticHash(),
                commitA,
                "req-push-005-bootstrap")).block();
        require(receipt != null && receipt.writable(), "verified profile bootstrap");
        requireEqual(writeState, bootstrapProvenance.writeState(REPOSITORY_ID.toString()).block(),
                "durable governance writability");

        StrictPolicyYamlValidator strict = new StrictPolicyYamlValidator();
        PolicyYamlValidator countingValidator = yaml -> Mono.defer(() -> {
            profileValidations.incrementAndGet();
            return strict.validate(yaml);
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
                policyDenials);
    }

    void requireExactProfileAllows(String branch) {
        requireEqual(FEATURE_BRANCH, branch, "exact allowed branch fixture");
        var selected = governanceGit.resolve(FAMILY, VERSION_1_1).block();
        require(selected != null, "exact immutable profile available");
        var policy = CompiledPolicyPersistenceFields.decode(selected.normalizedSemanticFields());
        requireEqual(EXPECTED_HASH, policy.snapshot().semanticHash(),
                "recomputed semantic hash integrity");
        requireEqual(Decision.ALLOW,
                policy.evaluate(new InputFacts(branch, Optional.empty())).decision(),
                "exact feature/navigation allowance");
    }

    void assertExactInitialRef(String refName, String commitLabel) {
        requireEqual(FEATURE_REF, refName, "exact feature ref fixture");
        requireEqual("A", commitLabel, "initial commit label");
        Map<String, String> refs = hostedMutation.execute(new PolicyAllowedRawReceivePackCommandSet(
                REPOSITORY_ID.toString(),
                List.of(new RawReceivePackRefCommand(
                        FEATURE_REF, RawReceivePackRefCommand.ZERO_OBJECT_ID, commitA))))
                .block();
        require(refs != null, "feature-ref initialization result");
        requireEqual(commitA, refs.get(FEATURE_REF), "feature ref starts at real A");
    }

    void createSiblingDescendants(
            String firstLabel, String secondLabel, String ancestorLabel) {
        requireEqual("B", firstLabel, "incoming sibling label");
        requireEqual("C", secondLabel, "competing sibling label");
        requireEqual("A", ancestorLabel, "sibling parent label");
        PackedCommit packed = fixture(this::packRealSiblingB);
        commitB = packed.objectId();
        packB = packed.pack();
        commitC = hostedMutation.storeCommit(
                REPOSITORY_ID.toString(), Optional.of(commitA), "Competing sibling C").block();
        requireObjectId(commitB, "real sibling B");
        requireObjectId(commitC, "real sibling C");
        requireEqual(commitA, packed.parentObjectId(), "B has exact parent A");
        require(!commitB.equals(commitC), "B and C are distinct siblings");
        require(Boolean.TRUE.equals(hostedMutation.isAncestor(
                REPOSITORY_ID.toString(), commitA, commitC).block()),
                "C is a real descendant of A");
        require(packB.length > 32, "nonempty real pack for B");
        requireEqual("PACK", new String(packB, 0, 4, StandardCharsets.US_ASCII),
                "real B pack framing");
    }

    void assertInitialObjectVisibility(String ordinaryLabel, String absentLabel) {
        requireEqual("C", ordinaryLabel, "ordinary object label");
        requireEqual("B", absentLabel, "absent object label");
        require(ordinaryObjectPresent(commitC), "C ordinarily stored before receive-pack");
        require(!ordinaryObjectPresent(commitB), "B absent from ordinary target storage");
    }

    void captureInitialRefs() {
        initialRefs = hostedMutation.refs(REPOSITORY_ID.toString()).block();
        require(initialRefs != null && !initialRefs.isEmpty(), "complete initial ref snapshot");
        requireEqual(commitA, initialRefs.get(FEATURE_REF), "initial feature ref A");
        require(!initialRefs.containsValue(commitB), "no initial ref at B");
        require(!initialRefs.containsValue(commitC), "C stored without an initial ref");
    }

    void startUpdate(
            String principal,
            String refName,
            String expectedLabel,
            String proposedLabel,
            String adapterName) {
        requireEqual(PRINCIPAL, principal, "push principal");
        requireEqual(FEATURE_REF, refName, "pushed ref");
        requireEqual("A", expectedLabel, "expected-old label");
        requireEqual("B", proposedLabel, "proposed-new label");
        requireEqual("LocalBareSshGitProtocolAdapter", adapterName,
                "production protocol adapter");
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try {
            writePacket(input, commitA + " " + commitB + " " + FEATURE_REF
                    + "\0report-status\n");
            writeFlush(input);
            input.write(packB);
        } catch (IOException failure) {
            throw new AssertionError("Could not frame receive-pack input", failure);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        protocolExecution = receivePackProtocol.execute(new SshGitProtocolPort.Request(
                        SshGitCommand.RECEIVE_PACK,
                        principal,
                        REPOSITORY_ID.toString(),
                        new ByteArrayInputStream(input.toByteArray()),
                        output,
                        error))
                .doOnError(failure -> protocolFailure = failure)
                .doFinally(ignored -> {
                    protocolResponse = output.toByteArray();
                    protocolError = error.toByteArray();
                })
                .toFuture();
        await(admissionPersisted, "application admission after durable accepted intent");
    }

    void assertPhysicalQuarantine(String commitLabel) {
        requireEqual("B", commitLabel, "quarantined incoming label");
        require(!ordinaryObjectPresent(commitB),
                "B remains absent from ordinary target storage before admission release");
        Path attempt = onlyQuarantineAttempt();
        fixture(() -> {
            try (Repository quarantine = new FileRepositoryBuilder()
                    .setGitDir(attempt.toFile()).setBare().build()) {
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitA)),
                        "quarantine reads target A through its alternate");
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(commitB)),
                        "real incoming B is physically present in quarantine");
            }
            return null;
        });
    }

    void assertFreshRevalidation(
            String principal, String permission, String writeState, String branch) {
        requireEqual(PRINCIPAL, principal, "revalidated principal");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                permission, "revalidated permission");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                writeState, "revalidated write state");
        requireEqual(FEATURE_BRANCH, branch, "revalidated exact branch allowance");
        requireEqual(1, authorityReads.get(), "one fresh stable-UUID authority read");
        requireEqual(1, bindingReads.get(), "one fresh exact binding read");
        requireEqual(1, profileReads.get(), "one fresh immutable profile read");
        requireEqual(1, profileValidations.get(), "one fresh source/storage/compiler/hash validation");
        require(admission != null, "application admission after complete revalidation");
        requireEqual(REPOSITORY_ID.toString(), admission.repositoryId(),
                "admission stable repository UUID");
        requireEqual(2L, admission.bindingRevision(), "admission binding revision");
        requireEqual(EXPECTED_HASH, admission.semanticHash(), "admission profile hash");
    }

    void assertPendingIntentPrecedesEffects(String status, String proposedLabel) {
        requireEqual("PENDING", status, "accepted intent status");
        requireEqual("B", proposedLabel, "proposed object label");
        requireEqual(1, pendingBaseIntentCount(), "one durable pending base intent");
        require(!ordinaryObjectPresent(commitB), "intent persisted before B promotion");
        requireEqual(initialRefs, hostedMutation.refs(REPOSITORY_ID.toString()).block(),
                "intent persisted before either client or competing ref command");
    }

    void moveRefWithCompetingJGitWriter(
            String refName, String expectedLabel, String competingLabel) {
        requireEqual(FEATURE_REF, refName, "competing exact ref");
        requireEqual("A", expectedLabel, "competing expected-old label");
        requireEqual("C", competingLabel, "competing proposed label");
        executeDirectJGitExpectedOldUpdate(commitA, commitC);
        requireEqual(commitC,
                hostedMutation.refs(REPOSITORY_ID.toString()).block().get(FEATURE_REF),
                "competing direct-JGit A-to-C update");
        allowPreReceiveReturn.countDown();
        awaitProtocolCompletion();
        require(protocolFailure == null,
                "adapter returns normally after recording the admitted stale terminal outcome; actual failure was "
                        + failureSummary(protocolFailure));
    }

    void assertLockFailure(String result, String expectedLabel, String proposedLabel) {
        requireEqual("LOCK_FAILURE", result, "JGit stale result fixture");
        requireEqual("A", expectedLabel, "stale expected label");
        requireEqual("B", proposedLabel, "stale proposed label");
        requireEqual("LOCK_FAILURE", terminalJGitResult, "typed complete JGit result");
    }

    void assertExactReportStatus(String unpackStatus, String commandStatus) {
        String response = new String(protocolResponse, StandardCharsets.UTF_8);
        int unpack = response.indexOf(unpackStatus);
        int command = response.indexOf(commandStatus);
        require(unpack >= 0, "exact unpack-ok report status");
        require(command > unpack, "exact failed-to-lock status after unpack ok");
        requireEqual(1, occurrences(response, commandStatus), "one exact lock-failure report");
    }

    void assertSanitizedResponse() {
        String response = new String(protocolResponse, StandardCharsets.UTF_8);
        String error = new String(protocolError, StandardCharsets.UTF_8);
        requireEqual("", error, "empty receive-pack diagnostic stream");
        List<String> forbidden = List.of(
                "GOV-POLICY-", FAMILY, VERSION_1_1, EXPECTED_HASH,
                REPOSITORY_ID.toString(), ROUTE, scenarioRoot.toString(), hostedRoot.toString(),
                quarantineRoot.toString(), "REJECTED_STALE_EXPECTED_OLD",
                "Exception", "at works.magrathea", "java.lang.");
        for (String value : forbidden) {
            require(!response.contains(value), "response does not disclose " + value);
            require(!error.contains(value), "error stream does not disclose " + value);
        }
    }

    void assertEmptySuccessSubsetAndCompleteOutcome(
            String refName, String expectedLabel, String proposedLabel, String result) {
        requireEqual(0, completionCalls.get(),
                "empty post-receive successful subset never becomes accepted completion");
        requireEqual(FEATURE_REF, refName, "complete outcome ref");
        requireEqual("A", expectedLabel, "complete outcome expected label");
        requireEqual("B", proposedLabel, "complete outcome proposed label");
        requireEqual("LOCK_FAILURE", result, "complete outcome JGit result fixture");
        requireEqual(FEATURE_REF, terminalRef, "complete outcome retained ref");
        requireEqual(commitA, terminalExpected, "complete outcome retained expected A");
        requireEqual(commitB, terminalProposed, "complete outcome retained proposed B");
        requireEqual(result, terminalJGitResult, "complete outcome retained LOCK_FAILURE");
    }

    void assertNoAcceptedCompletionOrPolicyDenial() {
        List<AcceptedReceivePackAudit> accepted = acceptedAudits
                .findAcceptedByRepository(REPOSITORY_ID.toString()).block();
        require(accepted != null, "accepted completion query");
        requireEqual(0, accepted.size(), "no accepted completion persisted");
        requireEqual(0, policyDenials.findByRepository(REPOSITORY_ID.toString()).block().size(),
                "no policy-denial audit for an allowed command");
    }

    void assertDurableTerminalBeforeReturn(
            String outcome,
            String refName,
            String expectedLabel,
            String proposedLabel,
            String observedLabel,
            String result) {
        requireEqual("REJECTED_STALE_EXPECTED_OLD", outcome, "terminal outcome fixture");
        requireEqual(FEATURE_REF, refName, "terminal ref fixture");
        requireEqual("A", expectedLabel, "terminal expected label");
        requireEqual("B", proposedLabel, "terminal proposed label");
        requireEqual("C", observedLabel, "terminal observed label");
        requireEqual("LOCK_FAILURE", result, "terminal JGit result fixture");
        require(protocolExecution.isDone() && protocolFailure == null,
                "terminal persistence completed before normal adapter return");
        requireEqual(outcome, terminalOutcome, "typed terminal outcome");
        requireEqual(commitC, terminalObserved, "typed terminal observed C");
        requireEqual(1, terminalRowCount(), "one durable terminal overlay row");
    }

    void assertFinalRefs(
            String refName,
            String expectedLabel,
            String competingLabel,
            String proposedLabel) {
        requireEqual(FEATURE_REF, refName, "final exact ref");
        requireEqual("A", expectedLabel, "initial ref label");
        requireEqual("C", competingLabel, "final competing label");
        requireEqual("B", proposedLabel, "rejected proposed label");
        Map<String, String> expected = new LinkedHashMap<>(initialRefs);
        expected.put(FEATURE_REF, commitC);
        Map<String, String> actual = hostedMutation.refs(REPOSITORY_ID.toString()).block();
        requireEqual(Map.copyOf(expected), actual,
                "complete refs differ only by the competing A-to-C move");
        require(!actual.containsValue(commitB), "no final ref points to B");
    }

    void assertOrdinaryButUnreachable(String proposedLabel) {
        requireEqual("B", proposedLabel, "unreachable proposed label");
        require(ordinaryObjectPresent(commitB), "promoted B remains ordinarily stored");
        fixture(() -> {
            try (Repository repository = openTarget(); RevWalk walk = new RevWalk(repository)) {
                var proposed = walk.parseCommit(ObjectId.fromString(commitB));
                for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_REFS)) {
                    var tip = walk.parseCommit(ref.getObjectId());
                    require(!walk.isMergedInto(proposed, tip),
                            "B is unreachable from final ref " + ref.getName());
                }
            }
            return null;
        });
    }

    void assertQuarantineRemovedAndPromotedCommitRetained(String proposedLabel) {
        requireEqual("B", proposedLabel, "retained promoted label");
        requireEqual(0, quarantineAttempts().size(), "fresh quarantine removed");
        require(ordinaryObjectPresent(commitB),
                "quarantine cleanup does not erase or garbage-collect ordinary B");
    }

    void assertReopenedTerminalState(String terminal, String unresolved) {
        requireEqual("REJECTED_STALE_EXPECTED_OLD", terminal, "reopened terminal fixture");
        requireEqual("PENDING", unresolved, "unresolved base status fixture");
        acceptedAudits.close();
        acceptedAudits = new SqliteAcceptedReceivePackAuditStore(jdbcUrl, 1, 32);
        acceptedAudits.initialize().block();
        RejectedStaleExpectedOld reopened = acceptedAudits
                .findRejectedStaleByAttempt(admission.attemptId()).block();
        require(reopened != null, "reopened known-stale terminal outcome");
        requireEqual(RejectedStaleExpectedOld.TerminalOutcome.REJECTED_STALE_EXPECTED_OLD,
                reopened.outcome(), "reopened typed terminal outcome");
        requireEqual(commitC, reopened.observedObjectId(), "reopened exact observed C");
        require(acceptedAudits.findIntentByAttempt(admission.attemptId()).block() != null,
                "reopened journal retains the base accepted intent");
        requireEqual(0,
                acceptedAudits.findUnresolvedPendingByRepository(REPOSITORY_ID.toString())
                        .block().size(),
                "known-stale attempt excluded from unresolved pending query");
        requireEqual(0,
                acceptedAudits.findAcceptedByRepository(REPOSITORY_ID.toString()).block().size(),
                "reopened journal has no accepted completion");
        var lateCompletion = new AcceptedReceivePackCompletion(
                admission.attemptId(),
                List.of(new AcceptedReceivePackCompletion.CommandResult(
                        FEATURE_REF,
                        commitA,
                        commitB,
                        AcceptedReceivePackCompletion.Status.OK)),
                Map.of(FEATURE_REF, commitB));
        Throwable failure = null;
        try {
            acceptedAudits.recordAcceptedCompletion(lateCompletion).block();
        } catch (RuntimeException rejected) {
            failure = rejected;
        }
        require(failure != null,
                "later accepted completion is rejected after terminal stale evidence");
        requireEqual(1, terminalRowCount(), "late completion preserves terminal overlay");
    }

    private SshReceivePackPolicyPort receivePackPolicy() {
        return new SshReceivePackPolicyPort() {
            @Override
            public Admission evaluate(Request request) {
                require(governedPush != null, "configured governed push use case");
                requireEqual(1, request.commands().size(), "one-command scenario boundary");
                List<RawReceivePackRefCommand> commands = request.commands().stream()
                        .map(value -> new RawReceivePackRefCommand(
                                value.refName(), value.oldObjectId(), value.newObjectId()))
                        .toList();
                admission = governedPush.begin(new BeginGovernedReceivePackCommand(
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
                require(admission != null, "durably admitted receive-pack intent");
                admissionPersisted.countDown();
                await(allowPreReceiveReturn, "test-controlled competing JGit writer");
                return Admission.allow(admission.attemptId());
            }

            @Override
            public void complete(Completion completion) {
                completionCalls.incrementAndGet();
                List<AcceptedReceivePackCompletion.CommandResult> results =
                        completion.commandResults().stream()
                                .map(value -> new AcceptedReceivePackCompletion.CommandResult(
                                        value.refName(),
                                        value.oldObjectId(),
                                        value.newObjectId(),
                                        value.status() == SshReceivePackPolicyPort.CommandStatus.OK
                                                ? AcceptedReceivePackCompletion.Status.OK
                                                : AcceptedReceivePackCompletion.Status.REJECTED))
                                .toList();
                governedPush.complete(new AcceptedReceivePackCompletion(
                        completion.attemptId(), results, completion.resultingRefs())).block();
            }

            @Override
            public void rejectStaleExpectedOld(StaleExpectedOldRejection rejection) {
                var terminal = new RejectedStaleExpectedOld(
                        rejection.attemptId(),
                        rejection.refName(),
                        rejection.expectedOldObjectId(),
                        rejection.proposedNewObjectId(),
                        rejection.observedObjectId(),
                        JGitResult.valueOf(rejection.result().name()));
                governedPush.rejectStaleExpectedOld(terminal).block();
                terminalOutcome = terminal.outcome().name();
                terminalRef = terminal.refName();
                terminalExpected = terminal.expectedOldObjectId();
                terminalProposed = terminal.proposedNewObjectId();
                terminalObserved = terminal.observedObjectId();
                terminalJGitResult = terminal.jgitResult().name();
            }
        };
    }

    private void executeDirectJGitExpectedOldUpdate(String expectedOld, String proposedNew) {
        fixture(() -> {
            try (Repository repository = openTarget(); RevWalk walk = new RevWalk(repository)) {
                ReceiveCommand command = new ReceiveCommand(
                        ObjectId.fromString(expectedOld),
                        ObjectId.fromString(proposedNew),
                        FEATURE_REF);
                BatchRefUpdate update = repository.getRefDatabase().newBatchUpdate();
                update.setAtomic(true);
                update.setAllowNonFastForwards(true);
                require(update.isAtomic(), "competing JGit writer uses atomic reftable");
                update.addCommand(command);
                update.execute(walk, NullProgressMonitor.INSTANCE);
                requireEqual(ReceiveCommand.Result.OK, command.getResult(),
                        "direct-JGit expected-A-to-C command result");
            }
            return null;
        });
    }

    private PackedCommit packRealSiblingB() throws Exception {
        Path clientGit = scenarioRoot.resolve("client-b.git");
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
                commit.setMessage("Incoming sibling B\n");
                objectId = inserter.insert(commit);
                inserter.flush();
            }
            ByteArrayOutputStream pack = new ByteArrayOutputStream();
            try (RevWalk walk = new RevWalk(repository);
                    PackWriter writer = new PackWriter(repository)) {
                var parsed = walk.parseCommit(objectId);
                writer.preparePack(List.<RevObject>of(
                        parsed, walk.parseAny(tree)).iterator());
                writer.writePack(
                        NullProgressMonitor.INSTANCE,
                        NullProgressMonitor.INSTANCE,
                        pack);
            }
            return new PackedCommit(objectId.name(), commitA, pack.toByteArray());
        }
    }

    private String resource(String name) {
        return fixture(() -> {
            String location = "/works/magrathea/git/governance/profiles/" + name;
            try (InputStream input = StaleExpectedOldPushAcceptanceHarness.class
                    .getResourceAsStream(location)) {
                if (input == null) {
                    throw new IOException("Missing profile resource " + location);
                }
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        });
    }

    private void awaitProtocolCompletion() {
        try {
            protocolExecution.get(20, TimeUnit.SECONDS);
        } catch (Exception failure) {
            if (protocolFailure == null) {
                protocolFailure = failure;
            }
        }
    }

    private boolean ordinaryObjectPresent(String objectId) {
        return fixture(() -> {
            try (Repository repository = openTarget()) {
                return repository.getObjectDatabase().has(ObjectId.fromString(objectId));
            }
        });
    }

    private int pendingBaseIntentCount() {
        return queryCount("""
                SELECT COUNT(*) FROM accepted_receive_pack_attempt
                WHERE repository_id = ? AND status = 'PENDING'
                """);
    }

    private int terminalRowCount() {
        return queryCount("""
                SELECT COUNT(*) FROM accepted_receive_pack_stale_terminal terminal
                JOIN accepted_receive_pack_attempt attempt
                  ON attempt.attempt_id = terminal.attempt_id
                WHERE attempt.repository_id = ?
                """);
    }

    private int unresolvedPendingCount() {
        return queryCount("""
                SELECT COUNT(*) FROM accepted_receive_pack_attempt attempt
                WHERE attempt.repository_id = ? AND attempt.status = 'PENDING'
                  AND NOT EXISTS (
                    SELECT 1 FROM accepted_receive_pack_stale_terminal terminal
                    WHERE terminal.attempt_id = attempt.attempt_id)
                """);
    }

    private int queryCount(String sql) {
        return fixture(() -> {
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                    PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, REPOSITORY_ID.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "SQLite count query result");
                    return result.getInt(1);
                }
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
        requireEqual(1, attempts.size(), "one fresh physical quarantine");
        return attempts.getFirst();
    }

    private Repository openTarget() throws IOException {
        return new FileRepositoryBuilder()
                .setGitDir(hostedRoot.resolve(encoded(REPOSITORY_ID.toString()) + ".git").toFile())
                .setBare()
                .build();
    }

    @Override
    public void close() throws Exception {
        allowPreReceiveReturn.countDown();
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

    private static String encoded(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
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

    private static String failureSummary(Throwable failure) {
        if (failure == null) {
            return "none";
        }
        Throwable current = failure;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current.getClass().getSimpleName() + ": " + current.getMessage();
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

    private record PackedCommit(String objectId, String parentObjectId, byte[] pack) {
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
