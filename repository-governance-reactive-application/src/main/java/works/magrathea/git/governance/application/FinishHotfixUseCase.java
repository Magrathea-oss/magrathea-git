package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.BeginHotfixFinishPort;
import works.magrathea.git.governance.repository.application.CompleteHotfixFinishPort;
import works.magrathea.git.governance.repository.application.ExecuteValidatedHotfixFinishPort;
import works.magrathea.git.governance.repository.application.HotfixFinishCompletion;
import works.magrathea.git.governance.repository.application.HotfixFinishIntent;
import works.magrathea.git.governance.repository.application.HotfixFinishState;
import works.magrathea.git.governance.repository.application.InspectCurrentHotfixGitStatePort;
import works.magrathea.git.governance.repository.application.LoadCurrentHotfixFinishStatePort;
import works.magrathea.git.governance.repository.application.LoadHotfixFinishCompletionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentHotfixFinishAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.governance.repository.application.ResolveStableHotfixRepositoryIdentityPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAnnotatedTagIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationState;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleParentOrder;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceDeleteIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionInteraction;

/**
 * REQ-GOV-016 application orchestration. Durable intent precedes Git; identity, authority,
 * profile, lifecycle facts, ancestry, refs, gates, and selector output are revalidated before
 * the atomic ref batch. Git objects and SQLite records are intentionally not one transaction.
 */
public final class FinishHotfixUseCase {
    private static final LifecycleOperation FINISH_HOTFIX = new LifecycleOperation("finish-hotfix");
    private static final String MAIN_REF = "refs/heads/main";
    private static final String DEVELOP_REF = "refs/heads/develop";

    private final ResolveStableHotfixRepositoryIdentityPort identities;
    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final LoadCurrentHotfixFinishStatePort hotfixes;
    private final ResolveCurrentHotfixFinishAuthorizationPort authorizations;
    private final InspectCurrentHotfixGitStatePort gitState;
    private final ExecuteValidatedHotfixFinishPort git;
    private final LoadHotfixFinishCompletionPort replays;
    private final BeginHotfixFinishPort intents;
    private final CompleteHotfixFinishPort completions;

    public FinishHotfixUseCase(
            ResolveStableHotfixRepositoryIdentityPort identities,
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            LoadCurrentHotfixFinishStatePort hotfixes,
            ResolveCurrentHotfixFinishAuthorizationPort authorizations,
            InspectCurrentHotfixGitStatePort gitState,
            ExecuteValidatedHotfixFinishPort git,
            LoadHotfixFinishCompletionPort replays,
            BeginHotfixFinishPort intents,
            CompleteHotfixFinishPort completions) {
        this.identities = Objects.requireNonNull(identities, "identities");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.hotfixes = Objects.requireNonNull(hotfixes, "hotfixes");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.gitState = Objects.requireNonNull(gitState, "gitState");
        this.git = Objects.requireNonNull(git, "git");
        this.replays = Objects.requireNonNull(replays, "replays");
        this.intents = Objects.requireNonNull(intents, "intents");
        this.completions = Objects.requireNonNull(completions, "completions");
    }

    /** Executes the exact current plan or returns only its same-fingerprint durable completion. */
    public Mono<FinishHotfixReceipt> execute(FinishHotfixCommand command) {
        Objects.requireNonNull(command, "command");
        return resolveIdentity(command).flatMap(repositoryId -> replays.find(
                        repositoryId, command.idempotencyKey(), command.operationFingerprint())
                .map(completion -> new FinishHotfixReceipt(completion, true))
                .switchIfEmpty(validateCurrent(command).flatMap(accepted -> {
                    HotfixFinishIntent intent = intent(command, accepted);
                    return intents.begin(intent).flatMap(result -> {
                        if (result instanceof BeginHotfixFinishPort.Replay replay) {
                            return Mono.just(new FinishHotfixReceipt(replay.completion(), true));
                        }
                        return validateCurrent(command).flatMap(current ->
                                executeAfterRevalidation(command, intent, accepted, current));
                    });
                })));
    }

    private Mono<FinishHotfixReceipt> executeAfterRevalidation(
            FinishHotfixCommand command, HotfixFinishIntent intent,
            ValidatedContext accepted, ValidatedContext current) {
        if (!accepted.repositoryId().equals(current.repositoryId())
                || !accepted.policy().binding().equals(current.policy().binding())
                || !accepted.state().equals(current.state())
                || !accepted.authorization().effectPlan().equals(current.authorization().effectPlan())
                || !accepted.authorization().explanation().equals(current.authorization().explanation())) {
            return Mono.error(denial("GOV-HOTFIX-REVALIDATION-CHANGED"));
        }
        return git.execute(gitCommand(command, current))
                .map(result -> validateGitResult(command, current, result))
                .flatMap(result -> confirmPostConformance(command, current.policy()).thenReturn(result))
                .map(result -> completion(command, intent, current, result))
                .flatMap(completion -> completions.complete(intent, completion)
                        .thenReturn(new FinishHotfixReceipt(completion, false)));
    }

    private Mono<ValidatedContext> validateCurrent(FinishHotfixCommand command) {
        return resolveIdentity(command).flatMap(repositoryId -> resolvePolicy(command, repositoryId)
                .flatMap(policy -> Mono.zip(
                        hotfixes.load(repositoryId, command.instance())
                                .switchIfEmpty(Mono.error(denial("GOV-HOTFIX-LIFECYCLE-MISSING"))),
                        authorizations.isAuthorized(repositoryId, command.principalId()),
                        gitState.inspect(repositoryId, command.acceptedSourceRef(),
                                command.acceptedOriginObjectId(), MAIN_REF, DEVELOP_REF,
                                command.acceptedDeclaredActiveReleaseRef(), command.acceptedTagRef()))
                        .map(current -> authorize(command, repositoryId, policy,
                                current.getT1(), current.getT2(), current.getT3()))));
    }

    private ValidatedContext authorize(
            FinishHotfixCommand command, String repositoryId, PolicyContext policy,
            HotfixFinishState state, boolean currentlyAuthorized,
            InspectCurrentHotfixGitStatePort.Snapshot gitSnapshot) {
        if (!currentlyAuthorized) throw denial("GOV-HOTFIX-ACTOR-NOT-AUTHORIZED");
        if (state.status() != HotfixFinishState.Status.ACTIVE) throw denial("GOV-HOTFIX-NOT-ACTIVE");
        boolean exactSnapshot = state.repositoryId().equals(repositoryId)
                && state.instance().equals(command.instance())
                && state.sourceRef().equals(command.acceptedSourceRef())
                && state.recordedSourceObjectId().equals(command.acceptedSourceObjectId())
                && state.recordedOriginRef().equals(command.acceptedOriginRef())
                && state.recordedOriginObjectId().equals(command.acceptedOriginObjectId())
                && state.lifecycleSnapshotId().equals(command.acceptedLifecycleSnapshotId())
                && state.declaredActiveReleaseRef().equals(command.acceptedDeclaredActiveReleaseRef())
                && state.currentActiveReleaseRefs().equals(command.acceptedCurrentActiveReleaseRefs())
                && state.expectedActiveReleaseObjectId().equals(command.acceptedActiveReleaseObjectId())
                && state.currentApprovals() == command.acceptedApprovals()
                && state.successfulChecks().equals(command.acceptedSuccessfulChecks())
                && command.acceptedTagAbsent();
        if (!exactSnapshot) throw denial("GOV-HOTFIX-LIFECYCLE-SNAPSHOT-CHANGED");

        LifecycleCompletionDeclaration declaration = policy.compiledPolicy().snapshot()
                .lifecycleCompletionDeclarations().stream()
                .filter(candidate -> candidate.operation().equals(FINISH_HOTFIX))
                .findFirst().orElseThrow(() -> denial("GOV-HOTFIX-DECLARATION-MISSING"));
        if (declaration.reintegration().isEmpty()) {
            throw denial("GOV-HOTFIX-SELECTOR-MISSING");
        }
        String selectedRef = selectorCandidate(state);
        String expectedSelected = expectedSelectedObjectId(command, selectedRef);
        String currentMain = requiredTarget(gitSnapshot, MAIN_REF, "GOV-HOTFIX-MAIN-REF-MISSING");
        String currentSelected = requiredTarget(gitSnapshot, selectedRef,
                selectedRef.equals(DEVELOP_REF)
                        ? "GOV-HOTFIX-DEVELOP-REF-MISSING"
                        : "GOV-HOTFIX-ACTIVE-RELEASE-REF-MISSING");

        var reintegration = declaration.reintegration().orElseThrow();
        List<LifecycleIntegrationState> integrations = declaration.integrations().stream()
                .map(integration -> integration.id().equals(reintegration.integration())
                        ? new LifecycleIntegrationState(integration.id(), selectedRef,
                                expectedSelected, currentSelected)
                        : new LifecycleIntegrationState(integration.id(), integration.exactTargetRef(),
                                command.acceptedMainObjectId(), currentMain))
                .toList();
        var selectorFacts = new LifecycleReintegrationFacts(
                reintegration.selector(), command.acceptedLifecycleSnapshotId(),
                state.lifecycleSnapshotId(), state.declaredActiveReleaseRef(),
                state.currentActiveReleaseRefs());
        var facts = new LifecycleCompletionFacts(
                FINISH_HOTFIX, new LifecycleInstance(command.instance()),
                command.acceptedSourceRef(), command.acceptedSourceObjectId(),
                gitSnapshot.sourceObjectId(), command.acceptedOriginRef(),
                gitSnapshot.originIsAncestorOfSource(), state.currentApprovals(),
                state.successfulChecks(), integrations, command.acceptedTagRef(),
                command.acceptedTagAbsent(), gitSnapshot.tagAbsent(),
                gitSnapshot.atomicRefUpdatesSupported(), Optional.of(state.recordedOriginObjectId()),
                Optional.of(selectorFacts));
        LifecycleCompletionAuthorization authorization =
                policy.compiledPolicy().authorizeLifecycleCompletion(facts);
        if (authorization.decision() != Decision.ALLOW) {
            String codes = authorization.diagnostics().stream()
                    .map(CompiledPolicy.Diagnostic::code).reduce((left, right) -> left + "," + right)
                    .orElse("GOV-HOTFIX-DENIED");
            throw denial(codes);
        }
        validateExactPlan(command, authorization, selectedRef, expectedSelected);
        return new ValidatedContext(repositoryId, policy, state, authorization,
                selectedRef, expectedSelected);
    }

    private static String selectorCandidate(HotfixFinishState state) {
        if (state.declaredActiveReleaseRef().isPresent()
                && state.currentActiveReleaseRefs().size() == 1
                && state.currentActiveReleaseRefs().getFirst()
                        .equals(state.declaredActiveReleaseRef().orElseThrow())) {
            return state.declaredActiveReleaseRef().orElseThrow();
        }
        return DEVELOP_REF;
    }

    private static String requiredTarget(
            InspectCurrentHotfixGitStatePort.Snapshot snapshot, String ref, String code) {
        String objectId = snapshot.presentTargetObjectIds().get(ref);
        if (objectId == null) throw denial(code);
        return objectId;
    }

    private static String expectedSelectedObjectId(FinishHotfixCommand command, String selectedRef) {
        if (selectedRef.equals(DEVELOP_REF)) return command.acceptedDevelopObjectId();
        if (command.acceptedDeclaredActiveReleaseRef().filter(selectedRef::equals).isPresent()) {
            return command.acceptedActiveReleaseObjectId()
                    .orElseThrow(() -> denial("GOV-HOTFIX-ACTIVE-RELEASE-EXPECTED-ID-MISSING"));
        }
        throw denial("GOV-HOTFIX-SELECTOR-AMBIGUOUS");
    }

    private static void validateExactPlan(
            FinishHotfixCommand command, LifecycleCompletionAuthorization authorization,
            String selectedRef, String expectedSelected) {
        List<LifecycleIntegrationIntent> integrations = authorization.effectPlan().effects().stream()
                .filter(LifecycleIntegrationIntent.class::isInstance)
                .map(LifecycleIntegrationIntent.class::cast).toList();
        List<LifecycleAnnotatedTagIntent> tags = authorization.effectPlan().effects().stream()
                .filter(LifecycleAnnotatedTagIntent.class::isInstance)
                .map(LifecycleAnnotatedTagIntent.class::cast).toList();
        List<LifecycleSourceDeleteIntent> deletes = authorization.effectPlan().effects().stream()
                .filter(LifecycleSourceDeleteIntent.class::isInstance)
                .map(LifecycleSourceDeleteIntent.class::cast).toList();
        int effectCount = authorization.effectPlan().effects().size();
        boolean effectCountExact = effectCount == 4 || effectCount == 5;
        boolean integrationsExact = (effectCount == 4 ? integrations.size() == 2 : integrations.size() == 3)
                && integrations.stream().anyMatch(value -> value.targetRef().equals(MAIN_REF)
                        && value.expectedTargetObjectId().equals(command.acceptedMainObjectId()))
                && integrations.stream().anyMatch(value -> value.targetRef().equals(selectedRef)
                        && value.expectedTargetObjectId().equals(expectedSelected))
                && (effectCount == 5
                        ? integrations.stream().anyMatch(value -> value.targetRef().equals(DEVELOP_REF)
                                && value.expectedTargetObjectId().equals(command.acceptedDevelopObjectId()))
                        : true)
                && integrations.stream().allMatch(value ->
                        value.mergeStrategy() == MergeStrategy.MERGE_COMMIT
                                && value.parentOrder() == LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND
                                && value.sourceRef().equals(command.acceptedSourceRef())
                                && value.expectedSourceObjectId().equals(command.acceptedSourceObjectId()));
        boolean tagExact = tags.size() == 1 && tags.getFirst().tagRef().equals(command.acceptedTagRef())
                && tags.getFirst().form() == LifecycleTagForm.ANNOTATED
                && tags.getFirst().signing() == LifecycleTagSigning.UNSIGNED
                && integrations.stream().anyMatch(value -> value.id().equals(tags.getFirst().targetIntegration())
                        && value.targetRef().equals(MAIN_REF));
        boolean deleteExact = deletes.size() == 1
                && deletes.getFirst().sourceRef().equals(command.acceptedSourceRef())
                && deletes.getFirst().expectedSourceObjectId().equals(command.acceptedSourceObjectId());
        if (!effectCountExact || !integrationsExact || !tagExact
                || !deleteExact || authorization.effectPlan().atomicity().orElse(null)
                        != AtomicityRequirement.REQUIRED) {
            throw denial("GOV-HOTFIX-EFFECT-PLAN-MISMATCH");
        }
    }

    private static ExecuteValidatedHotfixFinishPort.Command gitCommand(
            FinishHotfixCommand command, ValidatedContext current) {
        List<LifecycleIntegrationIntent> integrations = current.authorization().effectPlan().effects().stream()
                .filter(LifecycleIntegrationIntent.class::isInstance)
                .map(LifecycleIntegrationIntent.class::cast).toList();
        LifecycleAnnotatedTagIntent tag = current.authorization().effectPlan().effects().stream()
                .filter(LifecycleAnnotatedTagIntent.class::isInstance)
                .map(LifecycleAnnotatedTagIntent.class::cast).findFirst().orElseThrow();
        LifecycleCompletionInteraction interaction = current.authorization().effectPlan().effects().stream()
                .findFirst().map(effect -> {
                    // Determine interaction from effect plan: 5 effects = REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP
                    if (integrations.size() == 3) {
                        return LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP;
                    }
                    return LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE;
                }).orElse(LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE);
        return new ExecuteValidatedHotfixFinishPort.Command(
                current.repositoryId(), command.principalId(), command.acceptedSourceRef(),
                command.acceptedSourceObjectId(), integrations.stream()
                        .map(value -> new ExecuteValidatedHotfixFinishPort.Integration(
                                value.id().value(), value.targetRef(), value.expectedTargetObjectId(),
                                value.mergeStrategy(), value.parentOrder())).toList(),
                tag.tagRef(), tag.form(), tag.signing(), tag.targetIntegration().value(),
                SourceDisposition.DELETE, current.authorization().effectPlan().atomicity().orElseThrow(),
                interaction);
    }

    private static ExecuteValidatedHotfixFinishPort.Result validateGitResult(
            FinishHotfixCommand command, ValidatedContext current,
            ExecuteValidatedHotfixFinishPort.Result result) {
        var main = result.integrations().stream().filter(value -> value.targetRef().equals(MAIN_REF))
                .findFirst().orElseThrow();
        var reintegration = result.integrations().stream()
                .filter(value -> value.targetRef().equals(current.selectedReintegrationRef()))
                .findFirst().orElseThrow();
        int integrationCount = result.integrations().size();
        boolean countExact = integrationCount == 2 || integrationCount == 3;
        boolean mainExact = main.oldObjectId().equals(command.acceptedMainObjectId())
                && main.parentObjectIds().equals(List.of(
                        command.acceptedMainObjectId(), command.acceptedSourceObjectId()))
                && main.sourceIsAncestor() && main.targetIsAncestor();
        boolean reintegrationExact = reintegration.oldObjectId().equals(current.expectedReintegrationObjectId())
                && reintegration.parentObjectIds().equals(List.of(
                        current.expectedReintegrationObjectId(), command.acceptedSourceObjectId()))
                && reintegration.sourceIsAncestor() && reintegration.targetIsAncestor();
        boolean developExact = true;
        if (integrationCount == 3) {
            var develop = result.integrations().stream()
                    .filter(value -> value.targetRef().equals(DEVELOP_REF))
                    .findFirst().orElseThrow();
            developExact = develop.oldObjectId().equals(command.acceptedDevelopObjectId())
                    && develop.parentObjectIds().equals(List.of(
                            command.acceptedDevelopObjectId(), command.acceptedSourceObjectId()))
                    && develop.sourceIsAncestor() && develop.targetIsAncestor();
        }
        boolean exact = countExact
                && result.sourceRef().equals(command.acceptedSourceRef())
                && result.sourceObjectId().equals(command.acceptedSourceObjectId())
                && mainExact && reintegrationExact && developExact
                && result.tagRef().equals(command.acceptedTagRef())
                && result.tagTargetObjectId().equals(main.newObjectId())
                && result.sourceAbsent() && result.atomicRefUpdate();
        if (!exact) throw denial("GOV-HOTFIX-GIT-POST-STATE-MISMATCH");
        return result;
    }

    private Mono<Void> confirmPostConformance(FinishHotfixCommand command, PolicyContext expected) {
        return resolveIdentity(command).flatMap(repositoryId -> resolvePolicy(command, repositoryId))
                .flatMap(current -> current.binding().equals(expected.binding())
                        && current.compiledPolicy().snapshot().equals(expected.compiledPolicy().snapshot())
                        ? Mono.empty() : Mono.error(denial("GOV-HOTFIX-PROFILE-CHANGED-AFTER-GIT")));
    }

    private Mono<String> resolveIdentity(FinishHotfixCommand command) {
        return identities.resolveStableId(command.repositoryLocator())
                .switchIfEmpty(Mono.error(denial("GOV-HOTFIX-REPOSITORY-IDENTITY-MISSING")))
                .map(id -> {
                    if (!id.equals(command.expectedRepositoryId())) {
                        throw denial("GOV-HOTFIX-REPOSITORY-IDENTITY-CHANGED");
                    }
                    return id;
                });
    }

    private Mono<PolicyContext> resolvePolicy(FinishHotfixCommand command, String repositoryId) {
        return bindings.resolve(repositoryId)
                .switchIfEmpty(Mono.error(denial("GOV-HOTFIX-BINDING-MISSING")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(denial("GOV-HOTFIX-PROFILE-MISSING")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            FinishHotfixCommand command, RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.acceptedBindingRevision()
                || !binding.family().equals(command.acceptedProfileFamily())
                || !binding.version().equals(command.acceptedProfileVersion())
                || !binding.semanticHash().equals(command.acceptedSemanticHash())
                || !profile.family().equals(binding.family())
                || !profile.version().equals(binding.version())
                || !profile.semanticHash().equals(binding.semanticHash())
                || !PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())
                || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion())) {
            throw denial("GOV-HOTFIX-PROFILE-IDENTITY-MISMATCH");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())) {
            throw denial("GOV-HOTFIX-SEMANTIC-HASH-MISMATCH");
        }
        return new PolicyContext(binding, policy);
    }

    private static HotfixFinishIntent intent(FinishHotfixCommand command, ValidatedContext context) {
        RepositoryProfileBinding binding = context.policy().binding();
        return new HotfixFinishIntent(
                context.repositoryId(), command.idempotencyKey(), command.operationFingerprint(),
                command.principalId(), command.instance(), binding.revision(), binding.family(),
                binding.version(), binding.semanticHash(), command.acceptedLifecycleSnapshotId(),
                command.acceptedSourceRef(), command.acceptedSourceObjectId(),
                command.acceptedOriginRef(), command.acceptedOriginObjectId(),
                command.acceptedApprovals(), command.acceptedSuccessfulChecks(),
                context.selectedReintegrationRef(), command.acceptedMainObjectId(),
                context.expectedReintegrationObjectId(), command.acceptedTagRef());
    }

    private static HotfixFinishCompletion completion(
            FinishHotfixCommand command, HotfixFinishIntent intent, ValidatedContext context,
            ExecuteValidatedHotfixFinishPort.Result result) {
        var main = result.integrations().stream().filter(value -> value.targetRef().equals(MAIN_REF))
                .findFirst().orElseThrow();
        var reintegration = result.integrations().stream()
                .filter(value -> value.targetRef().equals(context.selectedReintegrationRef()))
                .findFirst().orElseThrow();
        List<String> facts = new ArrayList<>(context.authorization().explanation().facts().stream()
                .map(fact -> fact.name() + "=" + fact.value()).toList());
        facts.add("decision=ALLOW");
        facts.add("expected.main=" + command.acceptedMainObjectId());
        facts.add("expected.reintegration=" + context.selectedReintegrationRef() + "@"
                + context.expectedReintegrationObjectId());
        facts.add("expected.source=" + command.acceptedSourceRef() + "@" + command.acceptedSourceObjectId());
        facts.add("expected.tag=" + command.acceptedTagRef() + "@ABSENT");
        facts.add("result.conformance=SAME_COMPILED_PROFILE");
        return new HotfixFinishCompletion(
                context.repositoryId(), command.idempotencyKey(), intent.operationFingerprint(),
                result.sourceRef(), result.sourceObjectId(), main.oldObjectId(), main.newObjectId(),
                main.parentObjectIds(), reintegration.targetRef(), reintegration.oldObjectId(),
                reintegration.newObjectId(), reintegration.parentObjectIds(), result.tagRef(),
                result.tagObjectId(), result.tagTargetObjectId(), result.sourceAbsent(),
                result.atomicRefUpdate(), true, facts);
    }

    private static IllegalStateException denial(String code) {
        return new IllegalStateException(code);
    }

    private record PolicyContext(RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) { }
    private record ValidatedContext(
            String repositoryId, PolicyContext policy, HotfixFinishState state,
            LifecycleCompletionAuthorization authorization, String selectedReintegrationRef,
            String expectedReintegrationObjectId) { }
}
