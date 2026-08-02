package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.CompleteFeatureFinishPort;
import works.magrathea.git.governance.repository.application.ExecuteValidatedFeatureFinishPort;
import works.magrathea.git.governance.repository.application.FeatureFinishAudit;
import works.magrathea.git.governance.repository.application.FeatureFinishState;
import works.magrathea.git.governance.repository.application.LoadCurrentFeatureFinishStatePort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentFeatureFinishAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceDeleteIntent;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;

/**
 * REQ-GOV-014 typed application boundary for finishing one feature into the declared development ref.
 * Current authorization, binding, gates, tips, origin ancestry, strategy, domain authorization, CAS,
 * source disposition, and resulting profile identity are all checked at execution time.
 * <p>REQ-GOV-031: strategy-aware parent-count validation for MERGE_COMMIT, SQUASH, and FAST_FORWARD_ONLY.</p>
 * <p>REQ-GOV-032: source disposition KEEP verifies expected ID join in atomic group, DELETE removes source atomically.</p>
 */
public final class FinishFeatureUseCase {

    private static final LifecycleOperation FINISH_FEATURE = new LifecycleOperation("finish-feature");

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final LoadCurrentFeatureFinishStatePort features;
    private final ResolveCurrentFeatureFinishAuthorizationPort authorizations;
    private final ExecuteValidatedFeatureFinishPort hostedGit;
    private final CompleteFeatureFinishPort completions;

    public FinishFeatureUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            LoadCurrentFeatureFinishStatePort features,
            ResolveCurrentFeatureFinishAuthorizationPort authorizations,
            ExecuteValidatedFeatureFinishPort hostedGit,
            CompleteFeatureFinishPort completions) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.features = Objects.requireNonNull(features, "features");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.hostedGit = Objects.requireNonNull(hostedGit, "hostedGit");
        this.completions = Objects.requireNonNull(completions, "completions");
    }

    /** Executes the profile-declared transition and returns only after durable completion evidence exists. */
    public Mono<FinishFeatureReceipt> execute(FinishFeatureCommand command) {
        Objects.requireNonNull(command, "command");
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> exactPolicy(command, binding, profile)))
                .flatMap(policy -> Mono.zip(
                        features.load(command.repositoryId(), command.sourceRef())
                                .switchIfEmpty(Mono.error(new IllegalStateException(
                                        "Current feature lifecycle state is unavailable"))),
                        authorizations.isAuthorized(command.repositoryId(), command.principalId()))
                        .map(current -> new CurrentContext(policy, current.getT1(), current.getT2())))
                .flatMap(current -> validateAndExecute(command, current));
    }

    private Mono<FinishFeatureReceipt> validateAndExecute(
            FinishFeatureCommand command, CurrentContext current) {
        FeatureFinishState state = current.state();
        if (!current.currentlyAuthorized()) {
            return Mono.error(new IllegalStateException(
                    "Principal is not currently authorized to finish the feature"));
        }
        if (state.status() != FeatureFinishState.Status.ACTIVE) {
            return Mono.error(new IllegalStateException("Feature is not currently active"));
        }
        if (!state.sourceTip().equals(command.acceptedSourceTip())
                || !state.targetTip().equals(command.acceptedTargetTip())
                || state.chosenStrategy() != command.acceptedStrategy()) {
            return Mono.error(new IllegalStateException(
                    "Feature lifecycle facts changed after the command was accepted"));
        }

        var facts = new LifecycleFacts(
                FINISH_FEATURE, state.sourceRef(), state.sourceTip(), state.recordedOriginRef(),
                state.recordedOriginTip(), state.targetRef(), state.targetTip(),
                state.currentApprovals(), state.successfulChecks(), state.chosenStrategy());
        var authorization = current.policy().compiledPolicy().authorizeLifecycleTransition(facts);
        if (authorization.decision() != Decision.ALLOW
                || authorization.effectPlan().transitions().size() != 1) {
            String diagnostics = authorization.diagnostics().stream()
                    .map(Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-LIFECYCLE-UNKNOWN");
            return Mono.error(new IllegalStateException(
                    "Current feature facts are denied by the exact active profile: " + diagnostics));
        }
        var effect = authorization.effectPlan().transitions().getFirst();
        if (!effect.operation().equals(FINISH_FEATURE)
                || !effect.sourceRef().equals(state.sourceRef())
                || !effect.expectedSourceObjectId().equals(state.sourceTip())
                || !effect.targetRef().equals(state.targetRef())
                || !effect.expectedTargetObjectId().equals(state.targetTip())
                || effect.mergeStrategy() != state.chosenStrategy()) {
            return Mono.error(new IllegalStateException(
                    "Compiled lifecycle effect does not exactly match the current transition"));
        }
        var sourceDisposition = effect.sourceDisposition();
        AtomicityRequirement atomicity = AtomicityRequirement.NOT_REQUIRED;
        if (sourceDisposition == SourceDisposition.DELETE) {
            authorization.effectPlan().atomicity()
                    .orElseThrow(() -> new IllegalStateException(
                            "DELETE disposition requires atomicity"));
            atomicity = AtomicityRequirement.REQUIRED;
        }

        var execution = new ExecuteValidatedFeatureFinishPort.Command(
                state.repositoryId(), command.principalId(), state.sourceRef(), state.sourceTip(),
                state.recordedOriginRef(), state.recordedOriginTip(), state.targetRef(),
                state.targetTip(), state.chosenStrategy(), sourceDisposition, atomicity);
        return hostedGit.execute(execution)
                .flatMap(result -> validateResultAndConfirmProfile(command, current, result));
    }

    private Mono<FinishFeatureReceipt> validateResultAndConfirmProfile(
            FinishFeatureCommand command,
            CurrentContext current,
            ExecuteValidatedFeatureFinishPort.Result result) {
        FeatureFinishState state = current.state();
        // Determine the actual source disposition from the effect
        var facts = new LifecycleFacts(
                FINISH_FEATURE, state.sourceRef(), state.sourceTip(), state.recordedOriginRef(),
                state.recordedOriginTip(), state.targetRef(), state.targetTip(),
                state.currentApprovals(), state.successfulChecks(), state.chosenStrategy());
        var authorization = current.policy().compiledPolicy().authorizeLifecycleTransition(facts);
        var effect = authorization.effectPlan().transitions().getFirst();
        SourceDisposition disposition = effect.sourceDisposition();

        if (disposition == SourceDisposition.KEEP) {
            // Common checks for KEEP: source must be retained
            if (!result.sourceRef().equals(state.sourceRef())
                    || !result.sourceObjectId().equals(state.sourceTip())
                    || !result.targetRef().equals(state.targetRef())
                    || !result.oldTargetObjectId().equals(state.targetTip())
                    || !result.sourceRetained()
                    || !result.originIsAncestorOfSource()) {
                return Mono.error(new IllegalStateException(
                        "Hosted Git result does not conform to the validated lifecycle effect"));
            }
        } else {
            // DELETE: source must be deleted, sourceObjectId must be zero (deleted)
            if (!result.sourceRef().equals(state.sourceRef())
                    || !result.targetRef().equals(state.targetRef())
                    || !result.oldTargetObjectId().equals(state.targetTip())
                    || !result.sourceDeleted()
                    || !result.atomicRefUpdate()
                    || !result.originIsAncestorOfSource()) {
                return Mono.error(new IllegalStateException(
                        "Hosted Git DELETE result does not conform to the validated lifecycle effect"));
            }
        }
        // Strategy-specific parent-count and ancestry checks (common to both KEEP and DELETE)
        MergeStrategy strategy = state.chosenStrategy();
        switch (strategy) {
            case MERGE_COMMIT:
                if (!result.parentObjectIds().equals(List.of(state.targetTip(), state.sourceTip()))
                        || !result.sourceIsAncestorOfResult()
                        || !result.targetIsAncestorOfResult()) {
                    return Mono.error(new IllegalStateException(
                            "Merge-commit result must have target-first, source-second parent order"));
                }
                break;
            case SQUASH:
                if (!result.parentObjectIds().equals(List.of(state.targetTip()))
                        || !result.targetIsAncestorOfResult()) {
                    return Mono.error(new IllegalStateException(
                            "Squash result must have exactly one target-only parent"));
                }
                break;
            case FAST_FORWARD_ONLY:
                if (!result.parentObjectIds().isEmpty()
                        || !result.newTargetObjectId().equals(state.sourceTip())
                        || !result.sourceIsAncestorOfResult()
                        || !result.targetIsAncestorOfResult()) {
                    return Mono.error(new IllegalStateException(
                            "Fast-forward result must have no new commit and target must move to source tip"));
                }
                break;
            default:
                return Mono.error(new IllegalStateException(
                        "Unsupported merge strategy: " + strategy));
        }
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Repository binding disappeared after feature integration")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Compiled profile disappeared after feature integration")))
                        .map(profile -> confirmSamePolicy(current.policy(), binding, profile)))
                .flatMap(ignored -> complete(command, current, result));
    }

    private Mono<FinishFeatureReceipt> complete(
            FinishFeatureCommand command,
            CurrentContext current,
            ExecuteValidatedFeatureFinishPort.Result result) {
        FeatureFinishState state = current.state();
        RepositoryProfileBinding binding = current.policy().binding();
        // Re-derive disposition from effect plan
        var facts = new LifecycleFacts(
                FINISH_FEATURE, state.sourceRef(), state.sourceTip(), state.recordedOriginRef(),
                state.recordedOriginTip(), state.targetRef(), state.targetTip(),
                state.currentApprovals(), state.successfulChecks(), state.chosenStrategy());
        var authorization = current.policy().compiledPolicy().authorizeLifecycleTransition(facts);
        var effect = authorization.effectPlan().transitions().getFirst();
        SourceDisposition disposition = effect.sourceDisposition();
        boolean sourceDeleted = (disposition == SourceDisposition.DELETE) && result.sourceDeleted();
        boolean atomicRefUpdate = result.atomicRefUpdate();
        boolean sourceRetained = (disposition == SourceDisposition.KEEP) && result.sourceRetained();

        var audit = new FeatureFinishAudit(
                state.repositoryId(), state.governingPullRequestId(), command.principalId(),
                FINISH_FEATURE.name(), binding.revision(), binding.family(), binding.version(),
                binding.semanticHash(), state.sourceRef(), state.sourceTip(), state.recordedOriginRef(),
                state.recordedOriginTip(), state.targetRef(), result.oldTargetObjectId(),
                result.newTargetObjectId(), state.currentApprovals(), state.successfulChecks(),
                state.chosenStrategy(), disposition, result.parentObjectIds());
        var receipt = new FinishFeatureReceipt(
                state.repositoryId(), state.sourceRef(), state.sourceTip(), state.targetRef(),
                result.oldTargetObjectId(), result.newTargetObjectId(), result.parentObjectIds(),
                binding.revision(), binding.semanticHash(), state.chosenStrategy(),
                disposition, sourceRetained, sourceDeleted, atomicRefUpdate, true);
        return completions.complete(audit).thenReturn(receipt);
    }

    private static PolicyContext exactPolicy(
            FinishFeatureCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.acceptedBindingRevision()
                || !binding.semanticHash().equals(command.acceptedSemanticHash())) {
            throw new IllegalStateException(
                    "Finish-feature command does not match the accepted binding revision and hash");
        }
        return verifiedPolicy(binding, profile);
    }

    private static PolicyContext confirmSamePolicy(
            PolicyContext expected,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        PolicyContext current = verifiedPolicy(binding, profile);
        if (!current.binding().equals(expected.binding())
                || !current.compiledPolicy().snapshot().equals(expected.compiledPolicy().snapshot())) {
            throw new IllegalStateException(
                    "Resulting repository is no longer governed by the same compiled profile");
        }
        return current;
    }

    private static PolicyContext verifiedPolicy(
            RepositoryProfileBinding binding, PublishedProfileVersion profile) {
        if (!profile.family().equals(binding.family())
                || !profile.version().equals(binding.version())
                || !profile.semanticHash().equals(binding.semanticHash())
                || !PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())
                || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion())) {
            throw new IllegalStateException(
                    "Authoritative binding and immutable lifecycle profile are inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(
                profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())) {
            throw new IllegalStateException(
                    "Immutable lifecycle profile hash does not match its manifest");
        }
        return new PolicyContext(binding, policy);
    }

    private record PolicyContext(
            RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) { }

    private record CurrentContext(
            PolicyContext policy, FeatureFinishState state, boolean currentlyAuthorized) { }
}
