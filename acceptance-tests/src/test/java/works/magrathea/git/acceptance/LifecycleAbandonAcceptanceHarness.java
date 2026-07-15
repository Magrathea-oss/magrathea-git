package works.magrathea.git.acceptance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.AbandonLifecycleCommand;
import works.magrathea.git.governance.application.AbandonLifecycleReceipt;
import works.magrathea.git.governance.application.AbandonLifecycleUseCase;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.application.PolicyRejectionReason;
import works.magrathea.git.governance.application.PolicyYamlValidation;
import works.magrathea.git.governance.application.PublishProfileVersionCommand;
import works.magrathea.git.governance.application.PublishProfileVersionUseCase;
import works.magrathea.git.governance.application.RebuildGovernanceProjectionsUseCase;
import works.magrathea.git.governance.application.StartLifecycleCommand;
import works.magrathea.git.governance.application.StartLifecycleReceipt;
import works.magrathea.git.governance.application.StartLifecycleUseCase;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.infrastructure.LocalBareHostedRepositoryBootstrapAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareLifecycleAbandonAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareLifecycleStartAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareReleaseFinishAdapter;
import works.magrathea.git.governance.infrastructure.LocalFilesystemGovernanceProjectionStore;
import works.magrathea.git.governance.infrastructure.SqliteLifecycleAbandonStore;
import works.magrathea.git.governance.infrastructure.SqliteLifecycleStartStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.ExecuteValidatedLifecycleAbandonPort;
import works.magrathea.git.governance.repository.application.LifecycleAbandonCompletion;
import works.magrathea.git.governance.repository.application.LifecycleAbandonIntent;
import works.magrathea.git.governance.repository.application.LifecycleAbandonJournalPort;
import works.magrathea.git.governance.repository.application.LifecycleAbandonSnapshot;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonAncestry;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonCommitDisposition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonGate;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonPullRequestDisposition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonRefScope;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleState;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/** Acceptance orchestration kept out of Cucumber glue for REQ-GOV-029. */
final class LifecycleAbandonAcceptanceHarness implements AutoCloseable {

    private static final String FAMILY = "custom:git-flow-v2-abandon";
    private static final String VERSION = "2.0.0";
    private static final String ACTOR = "alice";
    private static final String ABANDON_OPERATION = "abandon-feature";
    private static final String START_OPERATION = "start-feature";

    private final StrictPolicyYamlValidator validator = new StrictPolicyYamlValidator();
    private final AtomicInteger bindingLoads = new AtomicInteger();
    private final AtomicInteger profileLoads = new AtomicInteger();
    private final AtomicInteger authorizationLoads = new AtomicInteger();
    private final AtomicInteger lifecycleLoads = new AtomicInteger();
    private final AtomicInteger sourceLoads = new AtomicInteger();
    private final AtomicInteger gitExecutions = new AtomicInteger();

    private Path root;
    private Path hostedRoot;
    private String jdbcUrl;
    private String repositoryId;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalFilesystemGovernanceProjectionStore projections;
    private LocalBareHostedRepositoryBootstrapAdapter bootstrapGit;
    private LocalBareReleaseFinishAdapter setupGit;
    private LocalBareLifecycleStartAdapter startGit;
    private LocalBareLifecycleAbandonAdapter abandonGit;
    private SqliteLifecycleStartStore startStore;
    private SqliteLifecycleAbandonStore abandonStore;
    private StartLifecycleUseCase startUseCase;
    private AbandonLifecycleUseCase abandonUseCase;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private String instance;
    private String sourceRef;
    private String symbolicSourceObjectId;
    private String sourceObjectId;
    private LifecycleAbandonSnapshot activeSnapshot;
    private LifecycleAbandonSnapshot staleSnapshot;
    private LifecycleAbandonSnapshot missingSnapshot;
    private AbandonLifecycleCommand command;
    private AbandonLifecycleReceipt receipt;
    private Map<String, String> protectedRefsBefore;
    private boolean durableIntentObserved;
    private int executionsAfterSuccess;
    private boolean denialsVerified;
    private boolean restartReloaded;

    void establishActiveFeature(String instance, String shortSourceRef, String symbolicObjectId) {
        this.instance = instance;
        this.sourceRef = "refs/heads/" + shortSourceRef;
        this.symbolicSourceObjectId = symbolicObjectId;
        requireEqual("refs/heads/feature/" + instance, sourceRef, "canonical feature mapping");
        require(symbolicSourceObjectId.matches("[0-9a-f]{40}"), "symbolic object-ID shape");
        try {
            root = Path.of("target", "req-gov-029", UUID.randomUUID().toString());
            Files.createDirectories(root);
            hostedRoot = root.resolve("hosted");
            jdbcUrl = "jdbc:sqlite:" + root.resolve("lifecycle.sqlite");
            repositoryId = UUID.randomUUID().toString();
            governanceGit = new LocalBareGovernanceGitStore(root.resolve("governance.git"));
            projections = new LocalFilesystemGovernanceProjectionStore(root.resolve("projections"));
            profile = new PublishProfileVersionUseCase(validator, governanceGit)
                    .publish(new PublishProfileVersionCommand(
                            "authorized-governance-publisher", FAMILY, VERSION, publicV2Profile()))
                    .block();
            binding = governanceGit.create(new RepositoryProfileBinding(
                    repositoryId, 1, FAMILY, VERSION, profile.semanticHash())).block();
            new RebuildGovernanceProjectionsUseCase(governanceGit, projections).rebuild().block();
            requireEqual(profile, projections.resolveProjectedProfile(FAMILY, VERSION).block(),
                    "Governance Git publication rebuild");
            requireEqual(binding, projections.resolveProjectedBinding(repositoryId).block(),
                    "exact rebuilt repository binding");

            bootstrapGit = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
            String seed = bootstrapGit.createSeedCommit(repositoryId).block();
            bootstrapGit.initialize(repositoryId, new BootstrapDeclaration(
                    BootstrapOperation.INITIALIZE,
                    List.of("refs/heads/main", "refs/heads/develop", "refs/tags/v1.0.0"),
                    AtomicityRequirement.REQUIRED), seed).block();
            setupGit = new LocalBareReleaseFinishAdapter(hostedRoot);
            startGit = new LocalBareLifecycleStartAdapter(hostedRoot);
            abandonGit = new LocalBareLifecycleAbandonAdapter(hostedRoot);
            startStore = new SqliteLifecycleStartStore(jdbcUrl, 2, 64);
            startStore.initialize().block();
            abandonStore = new SqliteLifecycleAbandonStore(jdbcUrl, 2, 64);
            abandonStore.initialize().block();
            rebuildStartUseCase();
            rebuildAbandonUseCase();

            sourceObjectId = seed;
            startFeature(instance, "start-main");
            activeSnapshot = abandonStore.loadSnapshot(repositoryId, instance).block();
            requireEqual(LifecycleState.ACTIVE.name(), activeSnapshot.state(),
                    "real REQ-GOV-028 ACTIVE lifecycle state");
            requireEqual(sourceRef, activeSnapshot.lifecycleRef(), "real started feature ref");
            requireEqual(sourceObjectId, activeSnapshot.recordedSourceObjectId(),
                    "real started source object");
        } catch (Exception failure) {
            throw new IllegalStateException("Unable to prepare REQ-GOV-029 acceptance harness", failure);
        }
    }

    void verifyProfileDeclaration() {
        var decoded = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        requireEqual(profile.semanticHash(), decoded.snapshot().semanticHash(),
                "canonical hash survives persistence and rebuild");
        requireEqual(1, decoded.snapshot().lifecycleStartDeclarations().size(),
                "one generic public start declaration");
        var declaration = decoded.snapshot().lifecycleAbandonDeclarations().getFirst();
        requireEqual(ABANDON_OPERATION, declaration.operation().name(),
                "typed generic abandonment operation");
        requireEqual("feature", declaration.lifecycleClass().name(), "lifecycle class");
        requireEqual("refs/heads/feature/", declaration.lifecycleClass().refPrefix(),
                "persisted source prefix");
        requireEqual(LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                declaration.instanceMapping(), "one-segment source mapping");
        requireEqual(SourceDisposition.DELETE, declaration.sourceDisposition(),
                "fixed DELETE disposition");
        require(profile.normalizedSemanticFields().containsKey(
                "lifecycleAbandons.0000.sourceDisposition"),
                "Governance Git manifest contains abandonment semantics");

        PolicyYamlValidation unsupported = validator.validate(enabledFutureFinishProfile()).block();
        require(unsupported instanceof PolicyYamlValidation.Rejected rejected
                        && rejected.reason() == PolicyRejectionReason.UNSUPPORTED_NEXT_SCHEMA,
                "enabled future semantics fail as GOV-SCHEMA-UNSUPPORTED");
    }

    void pinRequestAndPrepareDenialFixtures() {
        command = command(activeSnapshot, sourceRef, sourceObjectId,
                activeSnapshot.snapshotId(), binding.semanticHash(),
                "accepted-key", "accepted-operation-fingerprint");
        requireEqual(sourceObjectId, command.expectedSourceObjectId(), "pinned source object ID");
        requireEqual(activeSnapshot.snapshotId(), command.expectedLifecycleSnapshotId(),
                "pinned lifecycle record");
        requireEqual(binding.revision(), command.expectedBindingRevision(), "pinned binding revision");
        requireEqual(profile.semanticHash(), command.expectedProfileHash(), "pinned profile hash");
        require(command.requestFingerprint().startsWith("sha256:"), "canonical request fingerprint");

        startFeature("stale-probe", "start-stale-probe");
        staleSnapshot = abandonStore.loadSnapshot(repositoryId, "stale-probe").block();
        String replacement = setupGit.createCommit(
                repositoryId, List.of(sourceObjectId), "replace stale lifecycle source").block();
        setupGit.compareAndSetRef(
                repositoryId, staleSnapshot.lifecycleRef(), Optional.of(sourceObjectId), replacement).block();

        startFeature("missing-probe", "start-missing-probe");
        missingSnapshot = abandonStore.loadSnapshot(repositoryId, "missing-probe").block();
        abandonGit.execute(new ExecuteValidatedLifecycleAbandonPort.Command(
                repositoryId, ACTOR, missingSnapshot.lifecycleRef(), sourceObjectId)).block();
    }

    void execute(String principal) {
        requireEqual(ACTOR, principal, "authorized principal fixture");
        abandonStore.setPermission(repositoryId, principal, ABANDON_OPERATION, true).block();
        protectedRefsBefore = protectedRefs(abandonGit.inspect(repositoryId, sourceRef).block().refs());
        receipt = abandonUseCase.execute(command).block();
        executionsAfterSuccess = gitExecutions.get();
    }

    void verifyReloadsIntentAndDenials(String principal) {
        requireEqual(ACTOR, principal, "reauthorized principal");
        require(authorizationLoads.get() >= 2, "authorization loaded before and after intent");
        require(bindingLoads.get() >= 2, "binding loaded before and after intent");
        require(profileLoads.get() >= 2, "profile loaded before and after intent");
        require(lifecycleLoads.get() >= 2, "lifecycle loaded before and after intent");
        require(sourceLoads.get() >= 2, "source loaded before and after intent");
        require(durableIntentObserved, "durable intent observed before Git execution");

        expectDenied(command(staleSnapshot, staleSnapshot.lifecycleRef(), sourceObjectId,
                staleSnapshot.snapshotId(), binding.semanticHash(),
                "stale-key", "stale-fingerprint"), "GOV-LIFECYCLE-ABANDON-008");
        expectDenied(command(missingSnapshot, missingSnapshot.lifecycleRef(), sourceObjectId,
                missingSnapshot.snapshotId(), binding.semanticHash(),
                "missing-key", "missing-fingerprint"), "GOV-LIFECYCLE-ABANDON-007");
        expectDenied(command(activeSnapshot, sourceRef, sourceObjectId,
                "sha256:wrong-lifecycle-record", binding.semanticHash(),
                "wrong-record-key", "wrong-record-fingerprint"),
                "GOV-LIFECYCLE-ABANDON-005");
        expectDenied(command(activeSnapshot, "refs/heads/other/navigation", sourceObjectId,
                activeSnapshot.snapshotId(), binding.semanticHash(),
                "undeclared-key", "undeclared-fingerprint"),
                "GOV-LIFECYCLE-ABANDON-004");
        expectDenied(command(activeSnapshot, sourceRef, sourceObjectId,
                activeSnapshot.snapshotId(), "sha256:stale-profile",
                "profile-key", "profile-fingerprint"), "stale or inconsistent");
        RuntimeException invalid = expectFailure(() -> new LifecycleInstance("nested/segment"));
        require(invalid instanceof IllegalArgumentException, "invalid instance denial");
        requireEqual(executionsAfterSuccess, gitExecutions.get(), "all denials precede Git effects");
        denialsVerified = true;
    }

    void verifyOnlySourceDeleted(String shortSourceRef) {
        requireEqual("refs/heads/" + shortSourceRef, receipt.completion().sourceRef(),
                "deleted exact source ref");
        Map<String, String> expected = new HashMap<>(receipt.completion().refsBefore());
        expected.remove(sourceRef);
        requireEqual(Map.copyOf(expected), receipt.completion().refsAfter(),
                "single expected-ID-to-zero ref delta");
        require(receipt.completion().expectedIdCas(), "expected-ID compare-and-swap evidence");
        require(receipt.completion().verified(), "verified deletion evidence");
        requireEqual(receipt.completion().objectsBefore(), receipt.completion().objectsAfter(),
                "no commit, object, or tag object effect");
    }

    void verifyProtectedRefsUnchanged() {
        requireEqual(protectedRefsBefore, protectedRefs(receipt.completion().refsAfter()),
                "production, development, and tags unchanged");
    }

    void verifyAbandonedAndDistinctAudit() {
        requireEqual(LifecycleState.ABANDONED.name(), receipt.snapshot().state(),
                "durable ABANDONED state");
        requireEqual("ABANDONED", receipt.completion().auditEvent(),
                "distinct abandonment completion event");
        requireEqual(Set.of("ABANDONED"), abandonStore.auditEvents(
                repositoryId, activeSnapshot.snapshotId()).block(),
                "audit contains ABANDONED and not FINISHED");
        requireEqual("COMPLETED", abandonStore.journalStatus(
                repositoryId, command.idempotencyKey()).block(), "completion after verification");
        requireEqual(1, abandonStore.gitExecutionCount(
                repositoryId, command.idempotencyKey()).block(), "one Git execution");

        expectDenied(command(receipt.snapshot(), sourceRef, sourceObjectId,
                activeSnapshot.snapshotId(), binding.semanticHash(),
                "non-active-key", "non-active-fingerprint"),
                "GOV-LIFECYCLE-ABANDON-006");
        require(denialsVerified, "complete denial matrix");
    }

    void verifyNoExtraGates() {
        var declaration = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields())
                .snapshot().lifecycleAbandonDeclarations().getFirst();
        requireEqual(LifecycleAbandonAncestry.NONE, declaration.ancestry(), "no ancestry gate");
        requireEqual(LifecycleAbandonGate.NONE, declaration.gate(), "no approval or check gate");
        requireEqual(LifecycleAbandonRefScope.SOURCE_ONLY, declaration.refScope(), "source-only scope");
        requireEqual(LifecycleAbandonCommitDisposition.RETAIN,
                declaration.commitDisposition(), "commit retention");
        requireEqual("NONE", receipt.completion().explanation().get("ancestry"),
                "canonical no-ancestry explanation");
        requireEqual("NONE", receipt.completion().explanation().get("gate"),
                "canonical no-gate explanation");
    }

    void verifyReplayConflictOpenAndRestart(String recoveryCode) {
        AbandonLifecycleReceipt replay = abandonUseCase.execute(command).block();
        require(replay.replayed(), "same-key same-fingerprint replay");
        requireEqual(receipt.completion(), replay.completion(), "identical replayed completion");
        requireEqual(executionsAfterSuccess, gitExecutions.get(), "no second Git effect on replay");

        AbandonLifecycleCommand conflict = command(activeSnapshot, sourceRef, sourceObjectId,
                activeSnapshot.snapshotId(), binding.semanticHash(),
                command.idempotencyKey(), "different-operation-fingerprint");
        RuntimeException conflictFailure = expectFailure(() -> abandonUseCase.execute(conflict).block());
        require(conflictFailure.getMessage().contains("conflicts"), "fingerprint conflict denial");
        requireEqual(executionsAfterSuccess, gitExecutions.get(),
                "no Git effect on fingerprint conflict");

        AbandonLifecycleCommand open = command(staleSnapshot, staleSnapshot.lifecycleRef(), sourceObjectId,
                staleSnapshot.snapshotId(), binding.semanticHash(),
                "open-key", "open-fingerprint");
        abandonStore.begin(intent(open)).block();
        var beforeOpen = abandonGit.inspect(repositoryId, staleSnapshot.lifecycleRef()).block();
        RuntimeException openFailure = expectFailure(() -> abandonUseCase.execute(open).block());
        require(openFailure.getMessage().contains(recoveryCode), "open intent recovery-required result");
        var afterOpen = abandonGit.inspect(repositoryId, staleSnapshot.lifecycleRef()).block();
        requireEqual(beforeOpen, afterOpen, "open-intent no Git effect");

        abandonStore.close();
        abandonStore = new SqliteLifecycleAbandonStore(jdbcUrl, 2, 64);
        abandonStore.initialize().block();
        rebuildAbandonUseCase();
        AbandonLifecycleReceipt restartedReplay = abandonUseCase.execute(command).block();
        require(restartedReplay.replayed(), "SQLite restart reload replay");
        requireEqual(receipt.snapshot(), restartedReplay.snapshot(), "restart ABANDONED snapshot");
        requireEqual(receipt.completion(), restartedReplay.completion(), "restart durable completion");
        require(!receipt.completion().crossStoreAtomic(), "no cross-store atomicity claim");
        restartReloaded = true;
    }

    void verifySeparatePullRequestDecision() {
        requireEqual(LifecycleAbandonPullRequestDisposition.SEPARATE_DECISION.name(),
                receipt.completion().explanation().get("pullRequest.disposition"),
                "separate Code Review pull-request disposition");
        require(restartReloaded, "durable restart evidence established");
    }

    void verifyRetainedCommit() {
        require(receipt.completion().sourceObjectReadable(),
                "source commit remains readable after ref deletion");
        requireEqual(receipt.completion().objectsBefore(), receipt.completion().objectsAfter(),
                "ordinary GC, not abandonment, owns later unreachable-object removal");
        requireEqual(Optional.empty(), abandonGit.inspect(repositoryId, sourceRef).block().sourceObjectId(),
                "source ref remains deleted");
    }

    private void rebuildStartUseCase() {
        startUseCase = new StartLifecycleUseCase(
                governanceGit::resolve,
                governanceGit::resolve,
                startStore,
                startGit,
                startGit,
                startStore);
    }

    private void rebuildAbandonUseCase() {
        abandonUseCase = new AbandonLifecycleUseCase(
                id -> {
                    bindingLoads.incrementAndGet();
                    return governanceGit.resolve(id);
                },
                (family, version) -> {
                    profileLoads.incrementAndGet();
                    return governanceGit.resolve(family, version);
                },
                (id, actor, operation) -> {
                    authorizationLoads.incrementAndGet();
                    return abandonStore.isAuthorized(id, actor, operation);
                },
                (id, ref) -> {
                    sourceLoads.incrementAndGet();
                    return abandonGit.inspect(id, ref);
                },
                gitCommand -> {
                    gitExecutions.incrementAndGet();
                    durableIntentObserved = "INTENT".equals(abandonStore.journalStatus(
                            gitCommand.repositoryId(), command.idempotencyKey()).block());
                    return abandonGit.execute(gitCommand);
                },
                countedJournal());
    }

    private LifecycleAbandonJournalPort countedJournal() {
        return new LifecycleAbandonJournalPort() {
            @Override
            public Mono<LifecycleAbandonCompletion> find(
                    String id, String key, String fingerprint) {
                return abandonStore.find(id, key, fingerprint);
            }

            @Override
            public Mono<LifecycleAbandonSnapshot> loadSnapshot(String id, String selectedInstance) {
                lifecycleLoads.incrementAndGet();
                return abandonStore.loadSnapshot(id, selectedInstance);
            }

            @Override
            public Mono<BeginResult> begin(LifecycleAbandonIntent intent) {
                return abandonStore.begin(intent);
            }

            @Override
            public Mono<Void> complete(
                    LifecycleAbandonIntent intent,
                    LifecycleAbandonSnapshot snapshot,
                    LifecycleAbandonCompletion completion) {
                return abandonStore.complete(intent, snapshot, completion);
            }
        };
    }

    private StartLifecycleReceipt startFeature(String selectedInstance, String key) {
        startStore.setPermission(repositoryId, ACTOR, START_OPERATION, true).block();
        String destination = "refs/heads/feature/" + selectedInstance;
        return startUseCase.execute(new StartLifecycleCommand(
                repositoryId, ACTOR, new LifecycleOperation(START_OPERATION), selectedInstance,
                binding.revision(), binding.family(), binding.version(), binding.semanticHash(),
                "refs/heads/develop", sourceObjectId, destination, true,
                key, key + "-operation-fingerprint")).block();
    }

    private AbandonLifecycleCommand command(
            LifecycleAbandonSnapshot snapshot,
            String selectedSourceRef,
            String expectedSourceObjectId,
            String expectedSnapshotId,
            String expectedProfileHash,
            String key,
            String fingerprint) {
        return new AbandonLifecycleCommand(
                repositoryId, ACTOR, new LifecycleOperation(ABANDON_OPERATION), snapshot.instance(),
                expectedSnapshotId, LifecycleState.ACTIVE, selectedSourceRef, expectedSourceObjectId,
                binding.revision(), binding.family(), binding.version(), expectedProfileHash,
                key, fingerprint);
    }

    private LifecycleAbandonIntent intent(AbandonLifecycleCommand selected) {
        return new LifecycleAbandonIntent(
                selected.repositoryId(), selected.idempotencyKey(), selected.requestFingerprint(),
                selected.principalId(), selected.operation().name(), selected.instance(),
                selected.expectedLifecycleSnapshotId(), selected.expectedBindingRevision(),
                selected.expectedProfileFamily(), selected.expectedProfileVersion(),
                selected.expectedProfileHash(), selected.sourceRef(), selected.expectedSourceObjectId());
    }

    private void expectDenied(AbandonLifecycleCommand denied, String expectedReason) {
        var before = abandonGit.inspect(repositoryId, denied.sourceRef()).block();
        int executionsBefore = gitExecutions.get();
        RuntimeException failure = expectFailure(() -> abandonUseCase.execute(denied).block());
        require(failure.getMessage().contains(expectedReason), "stable denial " + expectedReason);
        var after = abandonGit.inspect(repositoryId, denied.sourceRef()).block();
        requireEqual(before, after, "denial has no Git effect");
        requireEqual(executionsBefore, gitExecutions.get(), "denial precedes hosted Git");
    }

    private static Map<String, String> protectedRefs(Map<String, String> refs) {
        Map<String, String> protectedRefs = new HashMap<>();
        refs.forEach((name, objectId) -> {
            if (name.equals("refs/heads/main") || name.equals("refs/heads/develop")
                    || name.startsWith("refs/tags/")) {
                protectedRefs.put(name, objectId);
            }
        });
        return Map.copyOf(protectedRefs);
    }

    private static String publicV2Profile() {
        return """
                apiVersion: magrathea.repository-governance.policy/v2
                kind: RepositoryPolicy
                metadata:
                  name: Custom Lifecycle Start and Abandon
                  family: custom:git-flow-v2-abandon
                  version: 2.0.0
                policy:
                  refs:
                    production: refs/heads/main
                    development: refs/heads/develop
                    defaultBranch: develop
                  lifecycles:
                    feature:
                      decision: ENABLED
                      start:
                        decision: ENABLED
                        origin: refs/heads/develop
                        destination: refs/heads/feature/
                      finish: {decision: DISABLED}
                      abandon:
                        decision: ENABLED
                        disposition: DELETE
                    release: {decision: DISABLED}
                    hotfix: {decision: DISABLED}
                    support: {decision: DISABLED}
                  capabilities:
                    disposableRebuild: DISABLED
                    signedTagTrust: UNSIGNED
                    releaseHotfixInteraction: BLOCK_WHILE_RELEASE_ACTIVE
                    crossRepositoryIntegration: DISABLED
                    migration: {decision: DISABLED}
                """;
    }

    private static String enabledFutureFinishProfile() {
        return publicV2Profile().replace(
                "finish: {decision: DISABLED}",
                """
                finish:
                        decision: ENABLED
                        origin: refs/heads/feature/
                        target: refs/heads/develop
                        gates: NONE
                        topology: MERGE_COMMIT
                        disposition: DELETE
                        crossRepository: DISABLED""");
    }

    private static RuntimeException expectFailure(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException failure) {
            return failure;
        }
        throw new AssertionError("Expected operation failure");
    }

    private static void require(boolean condition, String description) {
        if (!condition) throw new AssertionError("Expected " + description);
    }

    private static void requireEqual(Object expected, Object actual, String description) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError(
                    description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    @Override
    public void close() {
        if (abandonStore != null) abandonStore.close();
        if (startStore != null) startStore.close();
        if (abandonGit != null) abandonGit.close();
        if (startGit != null) startGit.close();
        if (setupGit != null) setupGit.close();
        if (bootstrapGit != null) bootstrapGit.close();
        if (projections != null) projections.close();
        if (governanceGit != null) governanceGit.close();
    }
}
