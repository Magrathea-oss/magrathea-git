package works.magrathea.git.acceptance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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
import works.magrathea.git.governance.infrastructure.LocalBareLifecycleStartAdapter;
import works.magrathea.git.governance.infrastructure.LocalBareReleaseFinishAdapter;
import works.magrathea.git.governance.infrastructure.LocalFilesystemGovernanceProjectionStore;
import works.magrathea.git.governance.infrastructure.SqliteLifecycleStartStore;
import works.magrathea.git.governance.infrastructure.StrictPolicyYamlValidator;
import works.magrathea.git.governance.repository.application.ExecuteValidatedLifecycleStartPort;
import works.magrathea.git.governance.repository.application.LifecycleStartIntent;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentLifecycleStartAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartActiveInstanceMaximum;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartReviewGate;

/** Acceptance orchestration kept out of Cucumber glue for REQ-GOV-028. */
final class LifecycleStartAcceptanceHarness implements AutoCloseable {

    private static final String FAMILY = "custom:git-flow-v2";
    private static final String VERSION = "2.0.0";
    private static final String ACTOR = "alice";
    private static final String REPOSITORY_PATH = "engineering/platform/road-runner";

    private final StrictPolicyYamlValidator validator = new StrictPolicyYamlValidator();
    private final AtomicInteger bindingLoads = new AtomicInteger();
    private final AtomicInteger profileLoads = new AtomicInteger();
    private final AtomicInteger authorizationLoads = new AtomicInteger();
    private final AtomicInteger gitStateLoads = new AtomicInteger();
    private final AtomicInteger gitExecutions = new AtomicInteger();

    private Path root;
    private Path hostedRoot;
    private String jdbcUrl;
    private String repositoryId;
    private LocalBareGovernanceGitStore governanceGit;
    private LocalFilesystemGovernanceProjectionStore projections;
    private LocalBareHostedRepositoryBootstrapAdapter bootstrapGit;
    private LocalBareReleaseFinishAdapter setupGit;
    private LocalBareLifecycleStartAdapter hostedGit;
    private SqliteLifecycleStartStore store;
    private StartLifecycleUseCase useCase;
    private PublishedProfileVersion profile;
    private RepositoryProfileBinding binding;
    private String operation;
    private String instance;
    private String destinationPrefix;
    private String originRef;
    private String symbolicOriginObjectId;
    private String originObjectId;
    private String destinationRef;
    private StartLifecycleCommand command;
    private StartLifecycleReceipt receipt;
    private boolean durableIntentObserved;
    private int executionsAfterSuccess;
    private boolean restartReloaded;

    void preparePublishedBinding(String canonicalPath, String symbolicHash) {
        requireEqual(REPOSITORY_PATH, canonicalPath, "canonical repository fixture");
        requireEqual("sha256:git-flow-v2", symbolicHash, "symbolic profile fixture");
        try {
            root = Path.of("target", "req-gov-028", UUID.randomUUID().toString());
            Files.createDirectories(root);
            hostedRoot = root.resolve("hosted");
            jdbcUrl = "jdbc:sqlite:" + root.resolve("lifecycle.sqlite");
            repositoryId = UUID.randomUUID().toString();
            governanceGit = new LocalBareGovernanceGitStore(root.resolve("governance.git"));
            projections = new LocalFilesystemGovernanceProjectionStore(root.resolve("projections"));
            profile = new PublishProfileVersionUseCase(validator, governanceGit)
                    .publish(new PublishProfileVersionCommand(
                            "authorized-governance-publisher", FAMILY, VERSION, completeV2Profile()))
                    .block();
            binding = governanceGit.create(new RepositoryProfileBinding(
                    repositoryId, 1, FAMILY, VERSION, profile.semanticHash())).block();
            new RebuildGovernanceProjectionsUseCase(governanceGit, projections).rebuild().block();
            requireEqual(profile, projections.resolveProjectedProfile(FAMILY, VERSION).block(),
                    "rebuilt published schema-v2 profile");
            requireEqual(binding, projections.resolveProjectedBinding(repositoryId).block(),
                    "rebuilt exact schema-v2 binding");
            requireEqual("magrathea.repository-governance.policy/v2",
                    profile.normalizedSemanticFields().get("schema.apiVersion"),
                    "persisted public schema version");
            require(profile.semanticHash().startsWith("sha256:"), "real canonical semantic hash");
            requireUnsupported(enabledFuturePrimitiveProfile());

            bootstrapGit = new LocalBareHostedRepositoryBootstrapAdapter(hostedRoot);
            String seed = bootstrapGit.createSeedCommit(repositoryId).block();
            bootstrapGit.initialize(repositoryId, new BootstrapDeclaration(
                    BootstrapOperation.INITIALIZE,
                    List.of("refs/heads/main", "refs/heads/develop"),
                    AtomicityRequirement.REQUIRED), seed).block();
            setupGit = new LocalBareReleaseFinishAdapter(hostedRoot);
            hostedGit = new LocalBareLifecycleStartAdapter(hostedRoot);
            store = new SqliteLifecycleStartStore(jdbcUrl, 2, 64);
            store.initialize().block();
            rebuildUseCase();
        } catch (Exception failure) {
            throw new IllegalStateException("Unable to prepare REQ-GOV-028 acceptance harness", failure);
        }
    }

    void selectDeclaration(String operation, String instance, String shortPrefix) {
        this.operation = operation;
        this.instance = instance;
        this.destinationPrefix = "refs/heads/" + shortPrefix;
        require(profile.normalizedSemanticFields().containsValue(operation),
                "persisted lifecycle operation " + operation);
        require(profile.normalizedSemanticFields().containsValue(destinationPrefix),
                "persisted lifecycle destination prefix " + destinationPrefix);
    }

    void setOrigin(String shortOriginRef, String symbolicObjectId) {
        originRef = "refs/heads/" + shortOriginRef;
        symbolicOriginObjectId = symbolicObjectId;
        require(symbolicOriginObjectId.matches("[0-9a-f]{40}"), "symbolic object-ID shape");
        originObjectId = bootstrapGit.refs(repositoryId).block().get(originRef);
        require(originObjectId != null, "real declared origin ref");
        require(Boolean.TRUE.equals(bootstrapGit.isCommit(repositoryId, originObjectId).block()),
                "origin object is a real commit");
    }

    void expectDestinationAbsent(String shortDestinationRef) {
        destinationRef = "refs/heads/" + shortDestinationRef;
        requireEqual(destinationPrefix + instance, destinationRef, "declared destination mapping");
        require(hostedGit.inspect(repositoryId, originRef, destinationRef).block().destinationAbsent(),
                "expected destination absence");
    }

    void execute(String principal) {
        requireEqual(ACTOR, principal, "authorized principal fixture");
        store.setPermission(repositoryId, principal, operation, true).block();
        command = command(instance, destinationRef, originObjectId, "accepted-key", "accepted-fingerprint");
        receipt = useCase.execute(command).block();
        executionsAfterSuccess = gitExecutions.get();
    }

    void verifyReauthorizationAndReload(String principal) {
        requireEqual(ACTOR, principal, "reauthorized principal");
        require(authorizationLoads.get() >= 2, "authorization loaded before and after durable intent");
        require(bindingLoads.get() >= 2, "binding loaded before and after durable intent");
        require(profileLoads.get() >= 2, "compiled profile loaded before and after durable intent");
        require(gitStateLoads.get() >= 2, "origin and destination loaded before and after durable intent");
    }

    void verifyStaleAndPresentDenials() {
        String changedOrigin = setupGit.createCommit(
                repositoryId, List.of(originObjectId), "advance origin for stale probe").block();
        setupGit.compareAndSetRef(repositoryId, originRef, Optional.of(originObjectId), changedOrigin).block();
        var beforeStale = hostedGit.inspect(
                repositoryId, originRef, destinationPrefix + instance + "-stale").block();
        RuntimeException stale = expectFailure(() -> useCase.execute(command(
                instance + "-stale", destinationPrefix + instance + "-stale", originObjectId,
                "stale-key", "stale-fingerprint")).block());
        require(stale.getMessage().contains("GOV-LIFECYCLE-START-006"), "stable stale-origin denial");
        var afterStale = hostedGit.inspect(
                repositoryId, originRef, destinationPrefix + instance + "-stale").block();
        requireEqual(beforeStale, afterStale, "stale-origin no-effect snapshot");

        String presentDestination = destinationPrefix + instance + "-present";
        setupGit.compareAndSetRef(
                repositoryId, presentDestination, Optional.empty(), changedOrigin).block();
        var beforePresent = hostedGit.inspect(repositoryId, originRef, presentDestination).block();
        RuntimeException present = expectFailure(() -> useCase.execute(command(
                instance + "-present", presentDestination, changedOrigin,
                "present-key", "present-fingerprint")).block());
        require(present.getMessage().contains("GOV-LIFECYCLE-START-008"),
                "stable present-destination denial");
        var afterPresent = hostedGit.inspect(repositoryId, originRef, presentDestination).block();
        requireEqual(beforePresent, afterPresent, "present-destination no-effect snapshot");
        originObjectId = changedOrigin;

        var beforeInvalid = hostedGit.inspect(
                repositoryId, originRef, destinationPrefix + "invalid-safe").block();
        expectFailure(() -> command("nested/segment", destinationPrefix + "nested/segment",
                originObjectId, "invalid-key", "invalid-fingerprint"));
        RuntimeException undeclared = expectFailure(() -> useCase.execute(command(
                "undeclared", "refs/heads/other/undeclared", originObjectId,
                "undeclared-key", "undeclared-fingerprint")).block());
        require(undeclared.getMessage().contains("GOV-LIFECYCLE-START-005"),
                "undeclared mapping denial");
        var afterInvalid = hostedGit.inspect(
                repositoryId, originRef, destinationPrefix + "invalid-safe").block();
        requireEqual(beforeInvalid, afterInvalid, "invalid mapping no-effect snapshot");
    }

    void verifyIntentBeforeExpectedZero(String shortDestinationRef) {
        requireEqual("refs/heads/" + shortDestinationRef, receipt.completion().destinationRef(),
                "created exact destination");
        require(durableIntentObserved, "durable INTENT observed before hosted Git");
        require(receipt.completion().expectedZeroCas(), "expected-zero compare-and-swap evidence");
        requireEqual("COMPLETED", store.journalStatus(repositoryId, command.idempotencyKey()).block(),
                "durable completion status");
    }

    void verifyNoOtherGitEffects() {
        Map<String, String> expected = new java.util.HashMap<>(receipt.completion().refsBefore());
        expected.put(destinationRef, receipt.completion().originObjectId());
        requireEqual(Map.copyOf(expected), receipt.completion().refsAfter(),
                "complete one-ref delta including unchanged tags and refs");
        requireEqual(receipt.completion().objectsBefore(), receipt.completion().objectsAfter(),
                "complete Git object inventory");
        requireEqual(receipt.completion().originObjectId(), receipt.completion().destinationObjectId(),
                "destination uses existing origin commit");
    }

    void verifyActiveSnapshot() {
        requireEqual("ACTIVE", receipt.snapshot().state(), "immutable lifecycle state");
        requireEqual(originRef, receipt.snapshot().originRef(), "snapshot exact origin ref");
        requireEqual(command.expectedOriginObjectId(), receipt.snapshot().originObjectId(),
                "snapshot exact origin object ID");
        requireEqual(destinationRef, receipt.snapshot().lifecycleRef(), "snapshot lifecycle ref");
    }

    void verifyCompletionAfterVerification() {
        require(receipt.completion().verified(), "Git result verified before durable completion");
        requireEqual(1, store.gitExecutionCount(repositoryId, command.idempotencyKey()).block(),
                "one completed Git execution");
        require(!receipt.replayed(), "initial outcome is not replayed");
    }

    void verifyReplayConflictOpenAndRestart(String recoveryCode) {
        StartLifecycleReceipt replay = useCase.execute(command).block();
        require(replay.replayed(), "same-key same-fingerprint replay");
        requireEqual(receipt.completion(), replay.completion(), "identical replayed completion");
        requireEqual(executionsAfterSuccess, gitExecutions.get(), "no second Git effect on replay");

        StartLifecycleCommand conflict = command(
                instance, destinationRef, command.expectedOriginObjectId(),
                command.idempotencyKey(), "different-operation-fingerprint");
        RuntimeException conflictFailure = expectFailure(() -> useCase.execute(conflict).block());
        require(conflictFailure.getMessage().contains("conflicts"), "fingerprint conflict denial");
        requireEqual(executionsAfterSuccess, gitExecutions.get(), "no Git effect on fingerprint conflict");

        String openInstance = instance + "-open";
        StartLifecycleCommand open = command(
                openInstance, destinationPrefix + openInstance, originObjectId,
                "open-key", "open-fingerprint");
        store.begin(new LifecycleStartIntent(
                open.repositoryId(), open.idempotencyKey(), open.requestFingerprint(), open.principalId(),
                open.operation().name(), open.instance(), open.expectedBindingRevision(),
                open.expectedProfileFamily(), open.expectedProfileVersion(), open.expectedProfileHash(),
                open.originRef(), open.expectedOriginObjectId(), open.destinationRef())).block();
        var beforeOpen = hostedGit.inspect(repositoryId, originRef, open.destinationRef()).block();
        RuntimeException openFailure = expectFailure(() -> useCase.execute(open).block());
        require(openFailure.getMessage().contains(recoveryCode), "open intent recovery-required result");
        var afterOpen = hostedGit.inspect(repositoryId, originRef, open.destinationRef()).block();
        requireEqual(beforeOpen, afterOpen, "open-intent no Git effect");

        store.close();
        store = new SqliteLifecycleStartStore(jdbcUrl, 2, 64);
        store.initialize().block();
        rebuildUseCase();
        StartLifecycleReceipt restartedReplay = useCase.execute(command).block();
        require(restartedReplay.replayed(), "SQLite restart reload replay");
        requireEqual(receipt.snapshot(), restartedReplay.snapshot(), "restart immutable ACTIVE snapshot");
        requireEqual(receipt.completion(), restartedReplay.completion(), "restart durable completion");
        restartReloaded = true;
    }

    void verifyNoReviewOrMaximum() {
        var declaration = decodedProfile().snapshot().lifecycleStartDeclarations().stream()
                .filter(candidate -> candidate.operation().name().equals(operation))
                .findFirst().orElseThrow();
        requireEqual(LifecycleStartReviewGate.NONE, declaration.reviewGate(), "no review gate");
        requireEqual(LifecycleStartActiveInstanceMaximum.NONE,
                declaration.activeInstanceMaximum(), "no maximum active-instance count");
        requireEqual(LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                declaration.instanceMapping(), "canonical one-segment instance mapping");
    }

    void verifyNoCrossStoreAtomicityClaim() {
        require(!receipt.completion().crossStoreAtomic(), "no cross-store atomicity claim");
        require(restartReloaded, "durable SQLite state reloaded after restart");
    }

    private void rebuildUseCase() {
        ResolveCurrentRepositoryProfileBindingPort bindingPort = id -> {
            bindingLoads.incrementAndGet();
            return governanceGit.resolve(id);
        };
        ResolvePublishedProfileVersionPort profilePort = (family, version) -> {
            profileLoads.incrementAndGet();
            return governanceGit.resolve(family, version);
        };
        ResolveCurrentLifecycleStartAuthorizationPort authorizationPort = (id, actor, selectedOperation) -> {
            authorizationLoads.incrementAndGet();
            return store.isAuthorized(id, actor, selectedOperation);
        };
        ExecuteValidatedLifecycleStartPort executionPort = gitCommand -> {
            gitExecutions.incrementAndGet();
            durableIntentObserved = "INTENT".equals(
                    store.journalStatus(repositoryId, command.idempotencyKey()).block());
            return hostedGit.execute(gitCommand);
        };
        useCase = new StartLifecycleUseCase(
                bindingPort, profilePort, authorizationPort,
                (id, origin, destination) -> {
                    gitStateLoads.incrementAndGet();
                    return hostedGit.inspect(id, origin, destination);
                },
                executionPort,
                store);
    }

    private StartLifecycleCommand command(
            String selectedInstance,
            String selectedDestination,
            String expectedOrigin,
            String key,
            String fingerprint) {
        return new StartLifecycleCommand(
                repositoryId, ACTOR, new LifecycleOperation(operation), selectedInstance,
                binding.revision(), binding.family(), binding.version(), binding.semanticHash(),
                originRef, expectedOrigin, selectedDestination, true, key, fingerprint);
    }

    private works.magrathea.git.repository.governance.domain.CompiledPolicy decodedProfile() {
        return works.magrathea.git.governance.application.CompiledPolicyPersistenceFields.decode(
                governanceGit.resolve(FAMILY, VERSION).block().normalizedSemanticFields());
    }

    private void requireUnsupported(String yaml) {
        PolicyYamlValidation validation = validator.validate(yaml).block();
        require(validation instanceof PolicyYamlValidation.Rejected rejected
                        && rejected.reason() == PolicyRejectionReason.UNSUPPORTED_NEXT_SCHEMA,
                "unsupported enabled future primitive fails closed as GOV-SCHEMA-UNSUPPORTED");
    }

    private static String completeV2Profile() {
        return """
                apiVersion: magrathea.repository-governance.policy/v2
                kind: RepositoryPolicy
                metadata:
                  name: Custom Lifecycle Starts
                  family: custom:git-flow-v2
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
                      abandon: {decision: DISABLED}
                    release:
                      decision: ENABLED
                      start:
                        decision: ENABLED
                        origin: refs/heads/develop
                        destination: refs/heads/release/
                      finish: {decision: DISABLED}
                      abandon: {decision: DISABLED}
                    hotfix:
                      decision: ENABLED
                      start:
                        decision: ENABLED
                        origin: refs/heads/main
                        destination: refs/heads/hotfix/
                      finish: {decision: DISABLED}
                      abandon: {decision: DISABLED}
                    support: {decision: DISABLED}
                  capabilities:
                    disposableRebuild: DISABLED
                    signedTagTrust: UNSIGNED
                    releaseHotfixInteraction: BLOCK_WHILE_RELEASE_ACTIVE
                    crossRepositoryIntegration: DISABLED
                    migration: {decision: DISABLED}
                """;
    }

    private static String enabledFuturePrimitiveProfile() {
        return completeV2Profile().replace(
                "support: {decision: DISABLED}",
                """
                support:
                      decision: ENABLED
                      start:
                        decision: ENABLED
                        origin: refs/heads/main
                        destination: refs/heads/support/
                        tagTrust: UNSIGNED
                      finish: {decision: DISABLED}
                      abandon: {decision: DISABLED}""");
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
            throw new AssertionError(description + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }

    @Override
    public void close() {
        if (store != null) store.close();
        if (hostedGit != null) hostedGit.close();
        if (setupGit != null) setupGit.close();
        if (bootstrapGit != null) bootstrapGit.close();
        if (projections != null) projections.close();
        if (governanceGit != null) governanceGit.close();
    }
}
