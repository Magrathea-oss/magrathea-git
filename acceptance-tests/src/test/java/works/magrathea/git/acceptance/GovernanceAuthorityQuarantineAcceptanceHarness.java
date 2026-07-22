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
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.internal.storage.pack.PackWriter;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.NullProgressMonitor;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.lib.RefUpdate;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.BeginGovernedReceivePackCommand;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.ExecuteGovernedReceivePackUseCase;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryCommand;
import works.magrathea.git.governance.application.InitializeGovernedRepositoryUseCase;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RebuildGovernanceProjectionsUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRawReceivePackMutationAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.LocalFilesystemGovernanceProjectionStore;
import works.magrathea.git.governance.infrastructure.SqliteAcceptedReceivePackAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteBootstrapProvenanceStore;
import works.magrathea.git.governance.infrastructure.SqliteRawReceivePackDenialAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteReceivePackPermissionDenialAuditStore;
import works.magrathea.git.governance.infrastructure.SqliteRepositoryIntegrityQuarantineStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackAudit;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.PolicyAllowedRawReceivePackCommandSet;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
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

/** Real Governance Git, SQLite, hosted JGit, pack, and production receive-pack assembly for REQ-GOV-020. */
final class GovernanceAuthorityQuarantineAcceptanceHarness implements AutoCloseable {

    private static final UUID REPOSITORY_ID =
            UUID.fromString("6f3c2e6d-1ac8-4e7f-9a2b-104200000001");
    private static final String ROUTE = "engineering/platform/road-runner";
    private static final String PRINCIPAL = "alice";
    private static final String FAMILY = "magrathea:protected-main-via-pr";
    private static final String VERSION_1_0 = "1.0.0";
    private static final String VERSION_1_1 = "1.1.0";
    private static final String FEATURE_BRANCH = "feature/navigation";
    private static final String FEATURE_REF = Constants.R_HEADS + FEATURE_BRANCH;
    private static final String GOVERNANCE_REF = "refs/heads/governance";
    private static final PersonIdent COMMITTER = new PersonIdent(
            "Governance Integrity Acceptance",
            "governance-integrity-acceptance@localhost",
            Instant.EPOCH,
            ZoneOffset.UTC);

    private final Scheduler fixtureScheduler;
    private final Scheduler protocolScheduler;
    private final Path scenarioRoot;
    private final Path hostedRoot;
    private final Path quarantineRoot;
    private final Path governanceDirectory;
    private final String jdbcUrl;
    private final SqliteNamespaceCatalogAdapter catalog;
    private final NamespaceCatalogService namespaceCatalog;
    private final SqliteBootstrapProvenanceStore bootstrapProvenance;
    private final SqliteAcceptedReceivePackAuditStore acceptedAudits;
    private final SqliteReceivePackPermissionDenialAuditStore permissionDenials;
    private final SqliteRawReceivePackDenialAuditStore policyDenials;
    private SqliteRepositoryIntegrityQuarantineStore integrityQuarantine;
    private final LocalBareHostedRepositoryBootstrapAdapter hostedBootstrap;
    private final LocalBareHostedRawReceivePackMutationAdapter hostedMutation;
    private final LocalFilesystemGovernanceProjectionStore staleProjection;
    private final SshGitProtocolPort receivePack;
    private final AtomicInteger authorityReads = new AtomicInteger();
    private final AtomicInteger verifiedAuthorityReads = new AtomicInteger();
    private final AtomicInteger physicalQuarantineObservations = new AtomicInteger();
    private final AtomicInteger completions = new AtomicInteger();

    private LocalBareGovernanceGitStore governanceGit;
    private ExecuteGovernedReceivePackUseCase governedPush;
    private PublishedProfileVersion boundProfile;
    private RepositoryProfileBinding binding;
    private String commitP;
    private String commitA;
    private String commitB;
    private byte[] packA;
    private byte[] packB;
    private String originalAuthorityHead;
    private String corruptAuthorityHead;
    private String expectedOperatorCode;
    private String expectedVerificationStage;
    private String expectedQuarantinedIncoming;
    private byte[] positiveResponse = new byte[0];
    private byte[] positiveError = new byte[0];
    private byte[] corruptResponse = new byte[0];
    private byte[] corruptError = new byte[0];
    private byte[] repeatResponse = new byte[0];
    private byte[] repeatError = new byte[0];
    private Map<String, String> postPositiveRefs = Map.of();
    private List<String> postPositiveObjects = List.of();

    GovernanceAuthorityQuarantineAcceptanceHarness() throws Exception {
        fixtureScheduler = Schedulers.newBoundedElastic(2, 64, "req-gov-020-fixture");
        protocolScheduler = Schedulers.newBoundedElastic(2, 64, "req-gov-020-protocol");
        scenarioRoot = fixture(() -> {
            Files.createDirectories(Path.of("target"));
            return Files.createTempDirectory(Path.of("target"), "req-gov-020-");
        });
        hostedRoot = scenarioRoot.resolve("hosted");
        quarantineRoot = scenarioRoot.resolve("physical-quarantine");
        governanceDirectory = scenarioRoot.resolve("governance.git");
        jdbcUrl = "jdbc:sqlite:" + scenarioRoot.resolve("application.sqlite");
        catalog = new SqliteNamespaceCatalogAdapter(jdbcUrl, 1, 32);
        catalog.initialize().block();
        namespaceCatalog = new NamespaceCatalogService(catalog, catalog);
        bootstrapProvenance = new SqliteBootstrapProvenanceStore(jdbcUrl, 1, 32);
        bootstrapProvenance.initialize().block();
        acceptedAudits = new SqliteAcceptedReceivePackAuditStore(jdbcUrl, 1, 32);
        acceptedAudits.initialize().block();
        permissionDenials = new SqliteReceivePackPermissionDenialAuditStore(jdbcUrl, 1, 32);
        permissionDenials.initialize().block();
        policyDenials = new SqliteRawReceivePackDenialAuditStore(jdbcUrl, 1, 32);
        policyDenials.initialize().block();
        integrityQuarantine = new SqliteRepositoryIntegrityQuarantineStore(jdbcUrl, 1, 32);
        integrityQuarantine.initialize().block();
        governanceGit = new LocalBareGovernanceGitStore(governanceDirectory);
        hostedBootstrap = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
        hostedMutation = new LocalBareHostedRawReceivePackMutationAdapter(hostedRoot);
        staleProjection = new LocalFilesystemGovernanceProjectionStore(scenarioRoot.resolve("stale-projection"));
        receivePack = new LocalBareSshGitProtocolAdapter(
                hostedRoot, quarantineRoot, receivePackPolicy(), protocolScheduler);
    }

    void resolveCanonicalRoute(String route, String repositoryId) {
        requireEqual(ROUTE, route, "canonical route");
        requireEqual(REPOSITORY_ID.toString(), repositoryId, "stable repository UUID");
        NamespacePath group = path("engineering/platform");
        namespaceCatalog.createHierarchy(group).block();
        var row = new RepositoryRow(REPOSITORY_ID, group, "road-runner", path(ROUTE));
        var metadata = new GovernedRepositoryMetadataRow(
                REPOSITORY_ID, ROUTE, FAMILY, "GOVERNANCE_BOOTSTRAP_PENDING");
        requireEqual(metadata, catalog.createGovernedRepositoryPending(row, metadata).block(),
                "fixed-UUID catalog row");
        requireEqual(REPOSITORY_ID,
                catalog.findRepositoryByCanonicalPath(path(route)).block().repositoryId(),
                "stable route resolution");
    }

    void grantPermission(String principal, String permission, String repositoryId) {
        requireEqual(PRINCIPAL, principal, "principal");
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_PERMISSION, permission, "permission");
        requireEqual(REPOSITORY_ID.toString(), repositoryId, "permission repository UUID");
        catalog.saveCurrentRepositoryPermissionGrant(new CurrentRepositoryPermissionGrantRow(
                principal, REPOSITORY_ID, RepositoryPermission.REPOSITORY_PUSH)).block();
    }

    void createWritableBinding(
            String writeState, String revision, String family, String version) {
        requireEqual(CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE, writeState, "write state");
        requireEqual("2", revision, "binding revision");
        requireEqual(FAMILY, family, "profile family");
        requireEqual(VERSION_1_1, version, "profile version");
        var publisher = new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit);
        PublishedProfileVersion first = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_0, resource("protected-main-via-pr-1.0.0.yaml")))
                .block();
        boundProfile = publisher.publish(new PublishProfileVersionCommand(
                "catalog-installer", FAMILY, VERSION_1_1, resource("protected-main-via-pr-1.1.0.yaml")))
                .block();
        RepositoryProfileBinding initial = governanceGit.create(new RepositoryProfileBinding(
                REPOSITORY_ID.toString(), 1, FAMILY, VERSION_1_0, first.semanticHash())).block();
        binding = governanceGit.appendCompatibleUpgrade(
                REPOSITORY_ID.toString(), 1, first.semanticHash(), new RepositoryProfileBinding(
                        REPOSITORY_ID.toString(), 2, FAMILY, VERSION_1_1, boundProfile.semanticHash()))
                .block();
        commitP = hostedBootstrap.createSeedCommit(REPOSITORY_ID.toString()).block();
        var initialized = new InitializeGovernedRepositoryUseCase(
                (actor, repository) -> PRINCIPAL.equals(actor),
                governanceGit, governanceGit, hostedBootstrap, bootstrapProvenance)
                .initialize(new InitializeGovernedRepositoryCommand(
                        REPOSITORY_ID.toString(), PRINCIPAL, binding.revision(), binding.family(),
                        binding.version(), binding.semanticHash(), commitP, "req-gov-020-bootstrap"))
                .block();
        require(initialized != null && initialized.writable(), "governed repository bootstrap");
        governedPush = productionGovernedPush();
    }

    void assertExactProfileAllows(String branch) {
        requireEqual(FEATURE_BRANCH, branch, "allowed feature branch");
        var compiled = CompiledPolicyPersistenceFields.decode(boundProfile.normalizedSemanticFields());
        requireEqual(Decision.ALLOW,
                compiled.evaluate(new InputFacts(branch, Optional.empty())).decision(),
                "exact profile fast-forward allowance");
    }

    void createInitialRef(String refName, String commitLabel) {
        requireEqual(FEATURE_REF, refName, "feature ref");
        requireEqual("P", commitLabel, "seed commit label");
        Map<String, String> refs = hostedMutation.execute(new PolicyAllowedRawReceivePackCommandSet(
                REPOSITORY_ID.toString(), List.of(new RawReceivePackRefCommand(
                        FEATURE_REF, RawReceivePackRefCommand.ZERO_OBJECT_ID, commitP)))).block();
        requireEqual(commitP, refs.get(FEATURE_REF), "initial feature ref P");
    }

    void createIncomingCommits() {
        PackedUpdates updates = fixture(this::packDescendants);
        commitA = updates.commitA();
        commitB = updates.commitB();
        packA = updates.packA();
        packB = updates.packB();
        require(!ordinaryObjectPresent(commitA) && !ordinaryObjectPresent(commitB),
                "A and B absent from ordinary storage");
    }

    void assertRealAncestryAndOrdinaryAbsence() {
        requireObjectId(commitP, "P");
        requireObjectId(commitA, "A");
        requireObjectId(commitB, "B");
        require(packA.length > 32 && packB.length > 32, "real nonempty A and B packs");
    }

    void assertIntactAuthorityAndNoFence() {
        requireEqual(binding, governanceGit.resolve(REPOSITORY_ID.toString()).block(),
                "intact current binding");
        requireEqual("ABSENT", quarantineState(), "no pre-existing integrity fence");
    }

    void createAllowingFallbackFixtures() {
        String alternateYaml = resource("protected-main-via-pr-1.1.0.yaml")
                .replace(FAMILY, "magrathea:alternate-allowing")
                .replace("version: 1.1.0", "version: 9.9.9");
        new PublishProfileVersionUseCase(new StrictPolicyYamlValidator(), governanceGit)
                .publish(new PublishProfileVersionCommand(
                        "catalog-installer", "magrathea:alternate-allowing", "9.9.9", alternateYaml))
                .block();
        new RebuildGovernanceProjectionsUseCase(governanceGit, staleProjection).rebuild().block();
        requireEqual(binding, staleProjection.resolveProjectedBinding(REPOSITORY_ID.toString()).block(),
                "real stale allowing projection");
        requireEqual(boundProfile.semanticHash(),
                staleProjection.resolveProjectedProfile(FAMILY, VERSION_1_1).block().semanticHash(),
                "real stale allowing compiled cache material");
        originalAuthorityHead = authorityHead();
    }

    void sendPositiveControl(String principal, String refName, String oldLabel, String newLabel) {
        requireEqual(PRINCIPAL, principal, "positive-control principal");
        requireEqual(FEATURE_REF, refName, "positive-control ref");
        requireEqual("P", oldLabel, "positive expected old");
        requireEqual("A", newLabel, "positive proposed new");
        ProtocolResult result = execute(commitP, commitA, packA);
        positiveResponse = result.response();
        positiveError = result.error();
    }

    void assertPositiveControlEffects() {
        assertAllowedResponse(positiveResponse, positiveError, FEATURE_REF);
        postPositiveRefs = refs();
        postPositiveObjects = ordinaryObjectFiles();
        requireEqual(commitA, postPositiveRefs.get(FEATURE_REF), "positive ref at A");
        require(ordinaryObjectPresent(commitA), "A promoted after positive control");
        require(!ordinaryObjectPresent(commitB), "B still absent after positive control");
        requireEqual(1, acceptedRecords().size(), "one accepted positive-control completion");
        requireEqual(0, quarantineAttempts().size(), "positive-control quarantine cleanup");
    }

    void corruptAuthority(String integrityFailure, String stage, String operatorCode) {
        expectedVerificationStage = stage;
        expectedOperatorCode = operatorCode;
        corruptAuthorityHead = fixture(() -> corruptAuthorityCommit(integrityFailure));
        require(!originalAuthorityHead.equals(corruptAuthorityHead), "new corrupt authority commit");
    }

    void assertCurrentFixturesStillHold() {
        require(catalog.findCurrentPushAuthority(PRINCIPAL, REPOSITORY_ID).block() != null,
                "current direct permission and writability");
        requireEqual(binding, staleProjection.resolveProjectedBinding(REPOSITORY_ID.toString()).block(),
                "stale allowing projection remains available");
        requireEqual(commitA, refs().get(FEATURE_REF), "otherwise-valid A-to-B update");
    }

    void capturePostPositiveSnapshots() {
        requireEqual(postPositiveRefs, refs(), "captured complete hosted ref snapshot");
        requireEqual(postPositiveObjects, ordinaryObjectFiles(), "captured ordinary object snapshot");
    }

    void sendCorruptAttempt(String principal) {
        requireEqual(PRINCIPAL, principal, "corrupt-attempt principal");
        ProtocolResult result = execute(commitA, commitB, packB);
        corruptResponse = result.response();
        corruptError = result.error();
    }

    void assertPhysicalQuarantineObserved(int expectedObservations) {
        requireEqual(expectedObservations, physicalQuarantineObservations.get(),
                "physical quarantine observed before authority verification");
    }

    void assertFreshChecksAndPinnedRead() {
        require(authorityReads.get() >= 1, "fresh permission/writability checks");
        require(verifiedAuthorityReads.get() >= 1,
                "fresh pinned governance authority read attempt");
    }

    void assertStrictAuthorityContract() {
        requireEqual(corruptAuthorityHead, authorityHead(), "one selected corrupt authority commit");
    }

    void assertTypedFailure(String stage, String operatorCode) {
        requireEqual(expectedVerificationStage, stage, "expected verification stage");
        requireEqual(expectedOperatorCode, operatorCode, "expected operator code");
    }

    void assertDurableFenceAndEvidence() {
        requireEqual("QUARANTINED", quarantineState(),
                "durable repository-scoped governance-integrity fence");
        Map<String, String> evidence = quarantineEvidence();
        requireEqual(REPOSITORY_ID.toString(), evidence.get("repository_id"), "evidence repository UUID");
        requireEqual(expectedOperatorCode, evidence.get("operator_code"), "evidence operator code");
        requireEqual(expectedVerificationStage, evidence.get("verification_stage"),
                "evidence verification stage");
        requireEqual(corruptAuthorityHead, evidence.get("pinned_authority_commit"),
                "evidence pinned authority commit");
        require(evidence.get("attempt_id") != null && evidence.get("occurred_at") != null,
                "bounded attempt and timing evidence");
        requireEqual(6, evidence.size(), "bounded evidence field count");
    }

    void assertGenericDenialAndNoFallback() {
        assertDeniedResponse(corruptResponse, corruptError);
        requireEqual(binding, staleProjection.resolveProjectedBinding(REPOSITORY_ID.toString()).block(),
                "unused stale fallback remains allowing");
    }

    void assertNoAuditOrMutationEffects() {
        requireEqual(1, acceptedRecords().size(), "only positive-control accepted audit");
        requireEqual(0, policyDenials.findByRepository(REPOSITORY_ID.toString()).block().size(),
                "no ordinary policy-denial audit");
        assertPostPositiveState();
    }

    void assertNoIntegrityLeakage() {
        String response = new String(corruptResponse, StandardCharsets.UTF_8);
        String error = new String(corruptError, StandardCharsets.UTF_8);
        for (String forbidden : List.of(
                expectedOperatorCode, expectedVerificationStage, FAMILY, VERSION_1_1,
                REPOSITORY_ID.toString(), ROUTE, governanceDirectory.toString(), jdbcUrl,
                "Exception", "java.lang.", "profile.yaml", "bindings/")) {
            require(!response.contains(forbidden) && !error.contains(forbidden),
                    "no receive-pack integrity disclosure of " + forbidden);
        }
    }

    void assertPostPositiveState() {
        requireEqual(postPositiveRefs, refs(), "complete hosted refs unchanged after denial");
        requireEqual(postPositiveObjects, ordinaryObjectFiles(),
                "complete ordinary object files unchanged after denial");
        requireEqual(commitA, refs().get(FEATURE_REF), "feature ref remains A");
        require(!ordinaryObjectPresent(commitB), "B absent from ordinary storage");
    }

    void assertQuarantineCleanup() {
        requireEqual(0, quarantineAttempts().size(), "deterministic physical quarantine cleanup");
    }

    void reopenIntegrityAndAuthorityStores() {
        governanceGit.close();
        integrityQuarantine.close();
        governanceGit = new LocalBareGovernanceGitStore(governanceDirectory);
        integrityQuarantine = new SqliteRepositoryIntegrityQuarantineStore(jdbcUrl, 1, 32);
        integrityQuarantine.initialize().block();
        governedPush = productionGovernedPush();
    }

    void repairRawAuthorityWithoutClearance() {
        fixture(() -> {
            try (Repository repository = openGovernance()) {
                RefUpdate update = repository.updateRef(GOVERNANCE_REF);
                update.setExpectedOldObjectId(ObjectId.fromString(corruptAuthorityHead));
                update.setNewObjectId(ObjectId.fromString(originalAuthorityHead));
                update.setForceUpdate(true);
                RefUpdate.Result result = update.update();
                require(result == RefUpdate.Result.FORCED || result == RefUpdate.Result.FAST_FORWARD
                                || result == RefUpdate.Result.NEW,
                        "raw authority repair ref update");
            }
            return null;
        });
        requireEqual(originalAuthorityHead, authorityHead(), "raw authority bytes repaired");
    }

    void repeatAfterRepair(String principal) {
        requireEqual(PRINCIPAL, principal, "repeat principal");
        int readsBefore = verifiedAuthorityReads.get();
        ProtocolResult result = execute(commitA, commitB, packB);
        repeatResponse = result.response();
        repeatError = result.error();
        requireEqual(readsBefore, verifiedAuthorityReads.get(),
                "existing fence denies before another authority read");
    }

    void assertRepeatFenceDenial() {
        assertDeniedResponse(repeatResponse, repeatError);
        assertPostPositiveState();
        requireEqual(1, acceptedRecords().size(), "repeat creates no accepted audit");
        requireEqual(0, policyDenials.findByRepository(REPOSITORY_ID.toString()).block().size(),
                "repeat creates no policy denial");
        assertQuarantineCleanup();
    }

    private ExecuteGovernedReceivePackUseCase productionGovernedPush() {
        return new ExecuteGovernedReceivePackUseCase(
                (principal, repositoryId) -> Mono.defer(() -> {
                    authorityReads.incrementAndGet();
                    return catalog.findCurrentPushAuthority(principal, UUID.fromString(repositoryId))
                            .map(value -> new CurrentPushRepositoryAuthority(
                                    value.principalId(), value.repositoryId().toString(),
                                    value.permission().name(), value.writeState()));
                }),
                repositoryId -> Mono.defer(() -> {
                    assertIncomingIsPhysicallyQuarantined();
                    verifiedAuthorityReads.incrementAndGet();
                    return governanceGit.verify(repositoryId);
                }),
                integrityQuarantine,
                new StrictPolicyYamlValidator(), acceptedAudits, permissionDenials, policyDenials);
    }

    private SshReceivePackPolicyPort receivePackPolicy() {
        return new SshReceivePackPolicyPort() {
            @Override
            public Admission evaluate(Request request) {
                var commands = request.commands().stream().map(command ->
                                new RawReceivePackRefCommand(command.refName(),
                                        command.oldObjectId(), command.newObjectId()))
                        .toList();
                var admission = governedPush.begin(new BeginGovernedReceivePackCommand(
                        request.repositoryId(), request.principalId(), request.principalId(),
                        CurrentPushRepositoryAuthority.REQUIRED_PERMISSION,
                        CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE,
                        binding.revision(), binding.family(), binding.version(), binding.semanticHash(),
                        RawReceivePackInvocationKind.RAW_RECEIVE_PACK, commands)).block();
                return Admission.allow(admission.attemptId());
            }

            @Override
            public void complete(Completion completion) {
                var results = completion.commandResults().stream().map(result ->
                                new AcceptedReceivePackCompletion.CommandResult(
                                        result.refName(), result.oldObjectId(), result.newObjectId(),
                                        result.status() == SshReceivePackPolicyPort.CommandStatus.OK
                                                ? AcceptedReceivePackCompletion.Status.OK
                                                : AcceptedReceivePackCompletion.Status.REJECTED))
                        .toList();
                governedPush.complete(new AcceptedReceivePackCompletion(
                        completion.attemptId(), results, completion.resultingRefs())).block();
                completions.incrementAndGet();
            }
        };
    }

    private ProtocolResult execute(String oldId, String newId, byte[] pack) {
        expectedQuarantinedIncoming = newId;
        ByteArrayOutputStream input = new ByteArrayOutputStream();
        try {
            writePacket(input, oldId + " " + newId + " " + FEATURE_REF + "\0report-status\n");
            writeFlush(input);
            input.write(pack);
        } catch (IOException failure) {
            throw new AssertionError("Could not frame receive-pack input", failure);
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteArrayOutputStream error = new ByteArrayOutputStream();
        receivePack.execute(new SshGitProtocolPort.Request(
                SshGitCommand.RECEIVE_PACK, PRINCIPAL, REPOSITORY_ID.toString(),
                new ByteArrayInputStream(input.toByteArray()), output, error)).block();
        return new ProtocolResult(output.toByteArray(), error.toByteArray());
    }

    private void assertIncomingIsPhysicallyQuarantined() {
        String incoming = expectedQuarantinedIncoming;
        requireObjectId(incoming, "incoming quarantine object");
        require(!ordinaryObjectPresent(incoming),
                "incoming object absent from ordinary storage before authority verification");
        List<Path> attempts = quarantineAttempts();
        requireEqual(1, attempts.size(), "one fresh physical per-attempt quarantine");
        fixture(() -> {
            try (Repository quarantine = new FileRepositoryBuilder()
                    .setGitDir(attempts.getFirst().toFile()).setBare().build()) {
                require(quarantine.getObjectDatabase().has(ObjectId.fromString(incoming)),
                        "incoming object physically present in quarantine");
            }
            return null;
        });
        physicalQuarantineObservations.incrementAndGet();
    }

    private PackedUpdates packDescendants() throws Exception {
        Path clientGit = scenarioRoot.resolve("client.git");
        try (Repository client = FileRepositoryBuilder.create(clientGit.toFile())) {
            client.create(true);
            Path alternates = clientGit.resolve("objects/info/alternates");
            Files.createDirectories(alternates.getParent());
            Files.writeString(alternates, targetGitDirectory().resolve("objects").toRealPath() + "\n",
                    StandardCharsets.UTF_8);
            ObjectId tree;
            ObjectId a;
            ObjectId b;
            try (ObjectInserter inserter = client.newObjectInserter()) {
                tree = inserter.insert(Constants.OBJ_TREE, new byte[0]);
                a = insertCommit(inserter, tree, ObjectId.fromString(commitP), "Positive control A\n");
                b = insertCommit(inserter, tree, a, "Corrupt-authority attempt B\n");
                inserter.flush();
            }
            return new PackedUpdates(a.name(), b.name(), pack(client, a, tree), pack(client, b, tree));
        }
    }

    private static ObjectId insertCommit(
            ObjectInserter inserter, ObjectId tree, ObjectId parent, String message) throws IOException {
        CommitBuilder commit = new CommitBuilder();
        commit.setTreeId(tree);
        commit.setParentId(parent);
        commit.setAuthor(COMMITTER);
        commit.setCommitter(COMMITTER);
        commit.setMessage(message);
        return inserter.insert(commit);
    }

    private static byte[] pack(Repository repository, ObjectId commit, ObjectId tree) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (RevWalk walk = new RevWalk(repository); PackWriter writer = new PackWriter(repository)) {
            writer.preparePack(List.<RevObject>of(
                    walk.parseCommit(commit), walk.parseAny(tree)).iterator());
            writer.writePack(NullProgressMonitor.INSTANCE, NullProgressMonitor.INSTANCE, output);
        }
        return output.toByteArray();
    }

    private String corruptAuthorityCommit(String failureDescription) throws Exception {
        try (Repository repository = openGovernance()) {
            ObjectId head = repository.resolve(GOVERNANCE_REF);
            Map<String, StoredEntry> entries = readEntries(repository, head);
            String sourcePath = profileSourcePath(FAMILY, VERSION_1_1);
            String manifestPath = profileManifestPath(FAMILY, VERSION_1_1);
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                if (failureDescription.startsWith("the exact bound source tree entry references")) {
                    entries.put(sourcePath, new StoredEntry(
                            FileMode.REGULAR_FILE,
                            ObjectId.fromString("1111111111111111111111111111111111111111")));
                } else if (failureDescription.startsWith("changed source policy semantics")) {
                    byte[] source = resource("protected-main-via-pr-1.0.0.yaml")
                            .getBytes(StandardCharsets.UTF_8);
                    entries.put(sourcePath, new StoredEntry(
                            FileMode.REGULAR_FILE, inserter.insert(Constants.OBJ_BLOB, source)));
                } else if (failureDescription.startsWith("the exact canonical manifest declares")) {
                    Map<String, String> manifest = decode(readBlob(repository, entries.get(manifestPath)));
                    manifest.put("storageSchema", "unsupported-governance-authority-v999");
                    entries.put(manifestPath, new StoredEntry(FileMode.REGULAR_FILE,
                            inserter.insert(Constants.OBJ_BLOB,
                                    encode(manifest).getBytes(StandardCharsets.UTF_8))));
                } else if (failureDescription.startsWith("two conflicting binding records")) {
                    String duplicate = "bindings/" + safe(REPOSITORY_ID.toString())
                            + "/revisions/0002/manifest";
                    var conflict = new RepositoryProfileBinding(
                            REPOSITORY_ID.toString(), 2, "magrathea:alternate-allowing", "9.9.9",
                            staleProjection.resolveProjectedProfile(
                                    "magrathea:alternate-allowing", "9.9.9").block().semanticHash());
                    entries.put(duplicate, new StoredEntry(FileMode.REGULAR_FILE,
                            inserter.insert(Constants.OBJ_BLOB,
                                    encodeBinding(conflict).getBytes(StandardCharsets.UTF_8))));
                } else {
                    throw new AssertionError("Unknown integrity fixture " + failureDescription);
                }
                ObjectId tree = writeTree(entries, inserter);
                CommitBuilder corrupt = new CommitBuilder();
                corrupt.setTreeId(tree);
                corrupt.setParentId(head);
                corrupt.setAuthor(COMMITTER);
                corrupt.setCommitter(COMMITTER);
                corrupt.setMessage("REQ-GOV-020 corrupt authority fixture\n");
                ObjectId corruptId = inserter.insert(corrupt);
                inserter.flush();
                RefUpdate update = repository.updateRef(GOVERNANCE_REF);
                update.setExpectedOldObjectId(head);
                update.setNewObjectId(corruptId);
                requireEqual(RefUpdate.Result.FAST_FORWARD, update.update(),
                        "corrupt authority fast-forward");
                return corruptId.name();
            }
        }
    }

    private static Map<String, StoredEntry> readEntries(Repository repository, ObjectId head)
            throws IOException {
        Map<String, StoredEntry> entries = new HashMap<>();
        try (RevWalk walk = new RevWalk(repository); TreeWalk tree = new TreeWalk(repository)) {
            tree.addTree(walk.parseCommit(head).getTree());
            tree.setRecursive(true);
            while (tree.next()) {
                entries.put(tree.getPathString(),
                        new StoredEntry(tree.getFileMode(0), tree.getObjectId(0)));
            }
        }
        return entries;
    }

    private static ObjectId writeTree(Map<String, StoredEntry> entries, ObjectInserter inserter)
            throws IOException {
        DirCache cache = DirCache.newInCore();
        DirCacheBuilder builder = cache.builder();
        for (Map.Entry<String, StoredEntry> stored : entries.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            DirCacheEntry entry = new DirCacheEntry(stored.getKey());
            entry.setFileMode(stored.getValue().mode());
            entry.setObjectId(stored.getValue().objectId());
            builder.add(entry);
        }
        builder.finish();
        return cache.writeTree(inserter);
    }

    private static String readBlob(Repository repository, StoredEntry entry) throws IOException {
        return new String(repository.open(entry.objectId()).getBytes(), StandardCharsets.UTF_8);
    }

    private Repository openGovernance() throws IOException {
        return new FileRepositoryBuilder().setGitDir(governanceDirectory.toFile()).setBare().build();
    }

    private String authorityHead() {
        return fixture(() -> {
            try (Repository repository = openGovernance()) {
                return repository.resolve(GOVERNANCE_REF).name();
            }
        });
    }

    private String quarantineState() {
        return fixture(() -> {
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                    PreparedStatement statement = connection.prepareStatement("""
                            SELECT state FROM repository_integrity_quarantine
                            WHERE repository_id = ?
                            """)) {
                statement.setString(1, REPOSITORY_ID.toString());
                try (ResultSet result = statement.executeQuery()) {
                    return result.next() ? result.getString(1) : "ABSENT";
                }
            } catch (SQLException absentBeforeImplementation) {
                return "ABSENT";
            }
        });
    }

    private Map<String, String> quarantineEvidence() {
        return fixture(() -> {
            try (Connection connection = DriverManager.getConnection(jdbcUrl);
                    PreparedStatement statement = connection.prepareStatement("""
                            SELECT attempt_id, repository_id, operator_code, verification_stage,
                                   pinned_authority_commit, occurred_at
                            FROM repository_integrity_quarantine_evidence
                            WHERE repository_id = ?
                            """)) {
                statement.setString(1, REPOSITORY_ID.toString());
                try (ResultSet result = statement.executeQuery()) {
                    require(result.next(), "durable quarantine evidence row");
                    Map<String, String> values = new HashMap<>();
                    for (String column : List.of(
                            "attempt_id", "repository_id", "operator_code", "verification_stage",
                            "pinned_authority_commit", "occurred_at")) {
                        values.put(column, result.getString(column));
                    }
                    require(!result.next(), "one bounded evidence row");
                    return Map.copyOf(values);
                }
            }
        });
    }

    private List<AcceptedReceivePackAudit> acceptedRecords() {
        List<AcceptedReceivePackAudit> records =
                acceptedAudits.findAcceptedByRepository(REPOSITORY_ID.toString()).block();
        return records == null ? List.of() : records;
    }

    private Map<String, String> refs() {
        return hostedMutation.refs(REPOSITORY_ID.toString()).block();
    }

    private boolean ordinaryObjectPresent(String objectId) {
        return fixture(() -> {
            try (Repository repository = new FileRepositoryBuilder()
                    .setGitDir(targetGitDirectory().toFile()).setBare().build()) {
                return repository.getObjectDatabase().has(ObjectId.fromString(objectId));
            }
        });
    }

    private List<String> ordinaryObjectFiles() {
        return fixture(() -> {
            Path objects = targetGitDirectory().resolve("objects");
            try (var paths = Files.walk(objects)) {
                return paths.filter(Files::isRegularFile)
                        .map(objects::relativize).map(Path::toString).sorted().toList();
            }
        });
    }

    private List<Path> quarantineAttempts() {
        return fixture(() -> {
            if (!Files.isDirectory(quarantineRoot)) return List.of();
            try (var paths = Files.list(quarantineRoot)) {
                return paths.filter(Files::isDirectory).sorted().toList();
            }
        });
    }

    private Path targetGitDirectory() {
        return hostedRoot.resolve(safe(REPOSITORY_ID.toString()) + ".git");
    }

    private String resource(String name) {
        return fixture(() -> {
            String location = "/works/magrathea/git/governance/profiles/" + name;
            try (InputStream input = GovernanceAuthorityQuarantineAcceptanceHarness.class
                    .getResourceAsStream(location)) {
                if (input == null) throw new IOException("Missing profile resource " + location);
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        });
    }

    private static void assertAllowedResponse(byte[] responseBytes, byte[] errorBytes, String ref) {
        String response = new String(responseBytes, StandardCharsets.UTF_8);
        require(response.contains("unpack ok") && response.contains("ok " + ref),
                "positive receive-pack success report");
        requireEqual("", new String(errorBytes, StandardCharsets.UTF_8),
                "empty positive receive-pack error stream");
    }

    private static void assertDeniedResponse(byte[] responseBytes, byte[] errorBytes) {
        String response = new String(responseBytes, StandardCharsets.UTF_8);
        String rejection = "ng " + FEATURE_REF + " ref update rejected";
        requireEqual(1, occurrences(response, rejection), "one exact generic rejection");
        require(response.contains("unpack ok"), "ordinary unpack status before generic rejection");
        requireEqual("", new String(errorBytes, StandardCharsets.UTF_8),
                "empty denied receive-pack error stream");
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

    private static String profileSourcePath(String family, String version) {
        return "profiles/" + safe(family) + "/" + safe(version) + "/profile.yaml";
    }

    private static String profileManifestPath(String family, String version) {
        return "profiles/" + safe(family) + "/" + safe(version) + "/manifest";
    }

    private static String encodeBinding(RepositoryProfileBinding value) {
        return encode(Map.of(
                "repositoryId", value.repositoryId(),
                "revision", Long.toString(value.revision()),
                "family", value.family(),
                "version", value.version(),
                "semanticHash", value.semanticHash()));
    }

    private static String encode(Map<String, String> values) {
        return values.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + safe(entry.getValue()))
                .reduce("", (left, line) -> left + line + "\n");
    }

    private static Map<String, String> decode(String content) {
        Map<String, String> values = new HashMap<>();
        content.lines().filter(line -> !line.isBlank()).forEach(line -> {
            int separator = line.indexOf('=');
            values.put(line.substring(0, separator),
                    new String(Base64.getUrlDecoder().decode(line.substring(separator + 1)),
                            StandardCharsets.UTF_8));
        });
        return values;
    }

    private static String safe(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static NamespacePath path(String value) {
        return new NamespacePath(List.of(value.split("/")));
    }

    private static void writePacket(ByteArrayOutputStream output, String payload) throws IOException {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        output.write(String.format("%04x", bytes.length + 4).getBytes(StandardCharsets.US_ASCII));
        output.write(bytes);
    }

    private static void writeFlush(ByteArrayOutputStream output) throws IOException {
        output.write("0000".getBytes(StandardCharsets.US_ASCII));
    }

    @Override
    public void close() throws Exception {
        try {
            staleProjection.close();
            hostedMutation.close();
            hostedBootstrap.close();
            governanceGit.close();
            integrityQuarantine.close();
            policyDenials.close();
            permissionDenials.close();
            acceptedAudits.close();
            bootstrapProvenance.close();
            catalog.close();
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

    private static void deleteDirectory(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void requireObjectId(String value, String description) {
        require(value != null && value.matches("[0-9a-f]{40}"), description + " exact SHA-1 ID");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!expected.equals(actual)) {
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    private record StoredEntry(FileMode mode, ObjectId objectId) {
    }

    private record PackedUpdates(String commitA, String commitB, byte[] packA, byte[] packB) {
    }

    private record ProtocolResult(byte[] response, byte[] error) {
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
