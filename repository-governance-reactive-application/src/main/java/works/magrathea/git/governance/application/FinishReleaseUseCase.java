package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.BeginReleaseFinishPort;
import works.magrathea.git.governance.repository.application.CompleteReleaseFinishPort;
import works.magrathea.git.governance.repository.application.ExecuteValidatedReleaseFinishPort;
import works.magrathea.git.governance.repository.application.InspectCurrentReleaseGitStatePort;
import works.magrathea.git.governance.repository.application.LoadCurrentReleaseFinishStatePort;
import works.magrathea.git.governance.repository.application.LoadReleaseFinishCompletionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.ReleaseFinishCompletion;
import works.magrathea.git.governance.repository.application.ReleaseFinishIntent;
import works.magrathea.git.governance.repository.application.ReleaseFinishState;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentReleaseFinishAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAnnotatedTagIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionExplanation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationId;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationState;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleParentOrder;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceDeleteIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/**
 * REQ-GOV-015 application boundary for an exact, idempotent finish-release transaction.
 * Durable intent precedes Git; current authority, profile, lifecycle facts, and refs are resolved
 * again immediately before the atomic four-ref mutation; durable completion enables replay.
 */
public final class FinishReleaseUseCase {

    private static final LifecycleOperation FINISH_RELEASE = new LifecycleOperation("finish-release");
    private static final String MAIN_REF = "refs/heads/main";
    private static final String DEVELOP_REF = "refs/heads/develop";

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final LoadCurrentReleaseFinishStatePort releases;
    private final ResolveCurrentReleaseFinishAuthorizationPort authorizations;
    private final InspectCurrentReleaseGitStatePort hostedGitState;
    private final ExecuteValidatedReleaseFinishPort hostedGit;
    private final LoadReleaseFinishCompletionPort replays;
    private final BeginReleaseFinishPort intents;
    private final CompleteReleaseFinishPort completions;

    public FinishReleaseUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            LoadCurrentReleaseFinishStatePort releases,
            ResolveCurrentReleaseFinishAuthorizationPort authorizations,
            InspectCurrentReleaseGitStatePort hostedGitState,
            ExecuteValidatedReleaseFinishPort hostedGit,
            LoadReleaseFinishCompletionPort replays,
            BeginReleaseFinishPort intents,
            CompleteReleaseFinishPort completions) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.releases = Objects.requireNonNull(releases, "releases");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.hostedGitState = Objects.requireNonNull(hostedGitState, "hostedGitState");
        this.hostedGit = Objects.requireNonNull(hostedGit, "hostedGit");
        this.replays = Objects.requireNonNull(replays, "replays");
        this.intents = Objects.requireNonNull(intents, "intents");
        this.completions = Objects.requireNonNull(completions, "completions");
    }

    /** Executes the declared R1 effects or returns the same durable completion on same-key replay. */
    public Mono<FinishReleaseReceipt> execute(FinishReleaseCommand command) {
        Objects.requireNonNull(command, "command");
        String fingerprint = command.requestFingerprint();
        return replays.find(command.repositoryId(), command.idempotencyKey(), fingerprint)
                .map(completion -> new FinishReleaseReceipt(completion, true))
                .switchIfEmpty(validateCurrent(command).flatMap(accepted -> {
                    ReleaseFinishIntent intent = intent(command, accepted, fingerprint);
                    return intents.begin(intent).flatMap(result -> {
                        if (result instanceof BeginReleaseFinishPort.Replay replay) {
                            return Mono.just(new FinishReleaseReceipt(replay.completion(), true));
                        }
                        return validateCurrent(command)
                                .flatMap(current -> executeAfterReauthorization(command, intent, accepted, current));
                    });
                }));
    }

    private Mono<FinishReleaseReceipt> executeAfterReauthorization(
            FinishReleaseCommand command,
            ReleaseFinishIntent intent,
            ValidatedContext accepted,
            ValidatedContext current) {
        if (!current.policy().binding().equals(accepted.policy().binding())
                || !current.authorization().effectPlan().equals(accepted.authorization().effectPlan())
                || !current.authorization().explanation().equals(accepted.authorization().explanation())) {
            return Mono.error(new IllegalStateException(
                    "Release policy or exact effect plan changed after durable intent"));
        }
        ExecuteValidatedReleaseFinishPort.Command gitCommand = gitCommand(command, current);
        return hostedGit.execute(gitCommand)
                .map(result -> validateGitResult(command, current, result))
                .flatMap(result -> confirmSameProfile(command, current.policy())
                        .thenReturn(result))
                .map(result -> completion(command, intent, current, result))
                .flatMap(completion -> completions.complete(intent, completion)
                        .thenReturn(new FinishReleaseReceipt(completion, false)));
    }

    private Mono<ValidatedContext> validateCurrent(FinishReleaseCommand command) {
        return resolvePolicy(command).flatMap(policy -> {
            var targets = policy.compiledPolicy().snapshot().lifecycleCompletionDeclarations().stream()
                    .filter(declaration -> declaration.operation().equals(FINISH_RELEASE))
                    .flatMap(declaration -> declaration.integrations().stream())
                    .map(integration -> new InspectCurrentReleaseGitStatePort.Target(
                            integration.id().value(), integration.exactTargetRef()))
                    .toList();
            if (targets.size() != 2) {
                return Mono.error(new IllegalStateException(
                        "Exact active profile does not declare two release integrations"));
            }
            return Mono.zip(
                    releases.load(command.repositoryId(), command.instance())
                            .switchIfEmpty(Mono.error(new IllegalStateException(
                                    "Current durable release facts are unavailable"))),
                    authorizations.isAuthorized(command.repositoryId(), command.principalId()),
                    hostedGitState.inspect(
                            command.repositoryId(), command.acceptedSourceRef(),
                            command.acceptedOriginObjectId(), targets, command.acceptedTagRef()))
                    .map(current -> authorize(command, policy, current.getT1(), current.getT2(), current.getT3()));
        });
    }

    private ValidatedContext authorize(
            FinishReleaseCommand command,
            PolicyContext policy,
            ReleaseFinishState state,
            boolean currentlyAuthorized,
            InspectCurrentReleaseGitStatePort.Snapshot git) {
        if (!currentlyAuthorized) {
            throw new IllegalStateException("Principal is not currently authorized to finish the release");
        }
        if (state.status() != ReleaseFinishState.Status.ACTIVE) {
            throw new IllegalStateException("Release is not currently active");
        }
        if (!state.repositoryId().equals(command.repositoryId())
                || !state.instance().equals(command.instance())
                || !state.sourceRef().equals(command.acceptedSourceRef())
                || !state.recordedSourceObjectId().equals(command.acceptedSourceObjectId())
                || !state.recordedOriginRef().equals(command.acceptedOriginRef())
                || !state.recordedOriginObjectId().equals(command.acceptedOriginObjectId())
                || state.currentApprovals() != command.acceptedApprovals()
                || !state.successfulChecks().equals(command.acceptedSuccessfulChecks())
                || !command.acceptedTagAbsent()) {
            throw new IllegalStateException("Release lifecycle facts changed after command acceptance");
        }
        List<LifecycleIntegrationState> integrations = git.targets().stream()
                .map(target -> new LifecycleIntegrationState(
                        new LifecycleIntegrationId(target.id()), target.ref(),
                        expectedTarget(command, target.ref()), target.objectId()))
                .toList();
        var facts = new LifecycleCompletionFacts(
                FINISH_RELEASE, new LifecycleInstance(command.instance()), command.acceptedSourceRef(),
                command.acceptedSourceObjectId(), git.sourceObjectId(), command.acceptedOriginRef(),
                git.originIsAncestorOfSource(), state.currentApprovals(), state.successfulChecks(),
                integrations, command.acceptedTagRef(), command.acceptedTagAbsent(), git.tagAbsent(),
                git.atomicRefUpdatesSupported());
        var authorization = policy.compiledPolicy().authorizeLifecycleCompletion(facts);
        if (authorization.decision() != Decision.ALLOW) {
            String diagnostics = authorization.diagnostics().stream()
                    .map(Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-LIFECYCLE-COMPLETION-UNKNOWN");
            throw new IllegalStateException(
                    "Current release facts are denied by the exact active profile: " + diagnostics);
        }
        validateExactPlan(command, authorization.effectPlan());
        return new ValidatedContext(policy, state, git, authorization);
    }

    private static void validateExactPlan(
            FinishReleaseCommand command, LifecycleCompletionEffectPlan plan) {
        List<LifecycleIntegrationIntent> integrations = plan.effects().stream()
                .filter(LifecycleIntegrationIntent.class::isInstance)
                .map(LifecycleIntegrationIntent.class::cast)
                .toList();
        List<LifecycleAnnotatedTagIntent> tags = plan.effects().stream()
                .filter(LifecycleAnnotatedTagIntent.class::isInstance)
                .map(LifecycleAnnotatedTagIntent.class::cast)
                .toList();
        List<LifecycleSourceDeleteIntent> deletes = plan.effects().stream()
                .filter(LifecycleSourceDeleteIntent.class::isInstance)
                .map(LifecycleSourceDeleteIntent.class::cast)
                .toList();
        boolean integrationsExact = integrations.size() == 2
                && integrations.stream().map(LifecycleIntegrationIntent::targetRef).sorted().toList()
                        .equals(List.of(DEVELOP_REF, MAIN_REF))
                && integrations.stream().allMatch(integration ->
                        integration.mergeStrategy() == MergeStrategy.MERGE_COMMIT
                                && integration.parentOrder() == LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND
                                && integration.sourceRef().equals(command.acceptedSourceRef())
                                && integration.expectedSourceObjectId().equals(command.acceptedSourceObjectId())
                                && integration.expectedTargetObjectId().equals(
                                        expectedTarget(command, integration.targetRef())));
        boolean tagExact = tags.size() == 1
                && tags.getFirst().tagRef().equals(command.acceptedTagRef())
                && tags.getFirst().form() == LifecycleTagForm.ANNOTATED
                && tags.getFirst().signing() == LifecycleTagSigning.UNSIGNED
                && integrations.stream().anyMatch(integration ->
                        integration.id().equals(tags.getFirst().targetIntegration())
                                && integration.targetRef().equals(MAIN_REF));
        boolean deleteExact = deletes.size() == 1
                && deletes.getFirst().sourceRef().equals(command.acceptedSourceRef())
                && deletes.getFirst().expectedSourceObjectId().equals(command.acceptedSourceObjectId());
        if (plan.effects().size() != 4 || !integrationsExact || !tagExact || !deleteExact
                || plan.atomicity().orElse(null) != AtomicityRequirement.REQUIRED) {
            throw new IllegalStateException("Compiled release effect plan is unsupported or mismatched");
        }
    }

    private static ExecuteValidatedReleaseFinishPort.Command gitCommand(
            FinishReleaseCommand command, ValidatedContext current) {
        List<LifecycleIntegrationIntent> integrations = current.authorization().effectPlan().effects().stream()
                .filter(LifecycleIntegrationIntent.class::isInstance)
                .map(LifecycleIntegrationIntent.class::cast)
                .toList();
        LifecycleAnnotatedTagIntent tag = current.authorization().effectPlan().effects().stream()
                .filter(LifecycleAnnotatedTagIntent.class::isInstance)
                .map(LifecycleAnnotatedTagIntent.class::cast)
                .findFirst().orElseThrow();
        return new ExecuteValidatedReleaseFinishPort.Command(
                command.repositoryId(), command.principalId(), command.acceptedSourceRef(),
                command.acceptedSourceObjectId(), integrations.stream()
                        .map(integration -> new ExecuteValidatedReleaseFinishPort.Integration(
                                integration.id().value(), integration.targetRef(),
                                integration.expectedTargetObjectId(), integration.mergeStrategy(),
                                integration.parentOrder()))
                        .toList(), tag.tagRef(), tag.form(), tag.signing(),
                tag.targetIntegration().value(), SourceDisposition.DELETE,
                current.authorization().effectPlan().atomicity().orElseThrow());
    }

    private static ExecuteValidatedReleaseFinishPort.Result validateGitResult(
            FinishReleaseCommand command,
            ValidatedContext current,
            ExecuteValidatedReleaseFinishPort.Result result) {
        var production = result.integrations().stream()
                .filter(integration -> integration.targetRef().equals(MAIN_REF)).findFirst().orElseThrow();
        var development = result.integrations().stream()
                .filter(integration -> integration.targetRef().equals(DEVELOP_REF)).findFirst().orElseThrow();
        boolean exact = result.integrations().size() == 2
                && result.sourceRef().equals(command.acceptedSourceRef())
                && result.sourceObjectId().equals(command.acceptedSourceObjectId())
                && production.oldObjectId().equals(command.acceptedMainObjectId())
                && production.parentObjectIds().equals(
                        List.of(command.acceptedMainObjectId(), command.acceptedSourceObjectId()))
                && development.oldObjectId().equals(command.acceptedDevelopObjectId())
                && development.parentObjectIds().equals(
                        List.of(command.acceptedDevelopObjectId(), command.acceptedSourceObjectId()))
                && production.sourceIsAncestor() && production.targetIsAncestor()
                && development.sourceIsAncestor() && development.targetIsAncestor()
                && result.tagRef().equals(command.acceptedTagRef())
                && result.tagTargetObjectId().equals(production.newObjectId())
                && result.sourceAbsent() && result.atomicRefUpdate();
        if (!exact) {
            throw new IllegalStateException("Hosted Git result does not match the validated release plan");
        }
        return result;
    }

    private Mono<Void> confirmSameProfile(FinishReleaseCommand command, PolicyContext expected) {
        return resolvePolicy(command).flatMap(current -> {
            if (!current.binding().equals(expected.binding())
                    || !current.compiledPolicy().snapshot().equals(expected.compiledPolicy().snapshot())) {
                return Mono.error(new IllegalStateException(
                        "Resulting repository is no longer governed by the same compiled profile"));
            }
            return Mono.empty();
        });
    }

    private Mono<PolicyContext> resolvePolicy(FinishReleaseCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            FinishReleaseCommand command,
            RepositoryProfileBinding binding,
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
            throw new IllegalStateException("Authoritative binding and immutable release profile are inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())) {
            throw new IllegalStateException("Immutable release profile hash does not match its manifest");
        }
        return new PolicyContext(binding, policy);
    }

    private static ReleaseFinishIntent intent(
            FinishReleaseCommand command, ValidatedContext context, String fingerprint) {
        RepositoryProfileBinding binding = context.policy().binding();
        return new ReleaseFinishIntent(
                command.repositoryId(), command.idempotencyKey(), fingerprint, command.principalId(),
                command.instance(), binding.revision(), binding.family(), binding.version(),
                binding.semanticHash(), command.acceptedSourceRef(), command.acceptedSourceObjectId(),
                command.acceptedOriginRef(), command.acceptedOriginObjectId(),
                command.acceptedApprovals(), command.acceptedSuccessfulChecks(),
                command.acceptedMainObjectId(), command.acceptedDevelopObjectId(),
                command.acceptedTagRef());
    }

    private static ReleaseFinishCompletion completion(
            FinishReleaseCommand command,
            ReleaseFinishIntent intent,
            ValidatedContext context,
            ExecuteValidatedReleaseFinishPort.Result result) {
        var production = result.integrations().stream()
                .filter(integration -> integration.targetRef().equals(MAIN_REF)).findFirst().orElseThrow();
        var development = result.integrations().stream()
                .filter(integration -> integration.targetRef().equals(DEVELOP_REF)).findFirst().orElseThrow();
        return new ReleaseFinishCompletion(
                command.repositoryId(), command.idempotencyKey(), intent.requestFingerprint(),
                result.sourceRef(), result.sourceObjectId(), production.oldObjectId(),
                production.newObjectId(), production.parentObjectIds(), development.oldObjectId(),
                development.newObjectId(), development.parentObjectIds(), result.tagRef(),
                result.tagObjectId(), result.tagTargetObjectId(), result.sourceAbsent(),
                result.atomicRefUpdate(), true, explanation(context.authorization().explanation()));
    }

    private static List<String> explanation(LifecycleCompletionExplanation explanation) {
        return explanation.facts().stream()
                .map(fact -> fact.name() + "=" + fact.value())
                .toList();
    }

    private static String expectedTarget(FinishReleaseCommand command, String targetRef) {
        return switch (targetRef) {
            case MAIN_REF -> command.acceptedMainObjectId();
            case DEVELOP_REF -> command.acceptedDevelopObjectId();
            default -> throw new IllegalStateException("Unsupported release integration target: " + targetRef);
        };
    }

    private record PolicyContext(
            RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) { }

    private record ValidatedContext(
            PolicyContext policy,
            ReleaseFinishState state,
            InspectCurrentReleaseGitStatePort.Snapshot git,
            LifecycleCompletionAuthorization authorization) { }
}
