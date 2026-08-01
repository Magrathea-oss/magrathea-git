package works.magrathea.git.code.review.application;

import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.repository.application.CompletePullRequestMergePort;
import works.magrathea.git.code.review.repository.application.ExecuteValidatedPullRequestMergePort;
import works.magrathea.git.code.review.repository.application.LoadCurrentPullRequestMergeStatePort;
import works.magrathea.git.code.review.repository.application.PullRequestMergeAudit;
import works.magrathea.git.code.review.repository.application.PullRequestMergeState;
import works.magrathea.git.code.review.repository.application.ResolveCurrentPullRequestMergeAuthorizationPort;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/**
 * REQ-GOV-013 application boundary for a typed protected-ref pull-request merge.
 * Every mutable authorization, review, check, binding, object-ID, and topology fact is re-read
 * before the hosted Git adapter performs the exact target compare-and-set.
 */
public final class ExecutePullRequestMergeUseCase {

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final LoadCurrentPullRequestMergeStatePort pullRequests;
    private final ResolveCurrentPullRequestMergeAuthorizationPort authorizations;
    private final ExecuteValidatedPullRequestMergePort merges;
    private final CompletePullRequestMergePort completions;

    public ExecutePullRequestMergeUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            LoadCurrentPullRequestMergeStatePort pullRequests,
            ResolveCurrentPullRequestMergeAuthorizationPort authorizations,
            ExecuteValidatedPullRequestMergePort merges,
            CompletePullRequestMergePort completions) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.pullRequests = Objects.requireNonNull(pullRequests, "pullRequests");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.merges = Objects.requireNonNull(merges, "merges");
        this.completions = Objects.requireNonNull(completions, "completions");
    }

    /** Revalidates all current authorities and facts, executes one merge commit, then durably completes it. */
    public Mono<PullRequestMergeReceipt> execute(ExecutePullRequestMergeCommand command) {
        Objects.requireNonNull(command, "command");
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> exactPolicy(command, binding, profile)))
                .flatMap(context -> Mono.zip(
                        pullRequests.load(command.repositoryId(), command.pullRequestId())
                                .switchIfEmpty(Mono.error(new IllegalStateException(
                                        "Current pull request is unavailable"))),
                        authorizations.isAuthorized(command.repositoryId(), command.principalId()))
                        .map(tuple -> new CurrentContext(context, tuple.getT1(), tuple.getT2())))
                .flatMap(current -> validateAndExecute(command, current));
    }

    private Mono<PullRequestMergeReceipt> validateAndExecute(
            ExecutePullRequestMergeCommand command,
            CurrentContext current) {
        PullRequestMergeState state = current.state();
        if (!current.currentlyAuthorized()) {
            return Mono.error(new IllegalStateException("Principal is not currently authorized to merge"));
        }
        if (state.status() != PullRequestMergeState.Status.OPEN) {
            return Mono.error(new IllegalStateException("Pull request is not currently open"));
        }
        if (!state.sourceTip().equals(command.acceptedSourceTip())
                || !state.targetTip().equals(command.acceptedTargetTip())
                || state.chosenStrategy() != command.acceptedStrategy()) {
            return Mono.error(new IllegalStateException(
                    "Pull-request merge facts changed after the command was accepted"));
        }
        var facts = new PullRequestMergeFacts(
                state.targetRef(), state.sourceTip(), state.targetTip(), state.currentApprovals(),
                state.successfulChecks(),
                MergeStrategy.valueOf(state.chosenStrategy().name()));
        var authorization = current.policyContext().policy()
                .authorizePullRequestMerge(Optional.of(facts));
        if (authorization.decision() != Decision.ALLOW
                || authorization.effectPlan().strategies().size() != 1
                || authorization.effectPlan().strategies().getFirst()
                        != MergeStrategy.valueOf(state.chosenStrategy().name())) {
            String diagnostic = authorization.diagnostics().stream()
                    .map(CompiledPolicy.Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-MERGE-UNKNOWN");
            return Mono.error(new IllegalStateException(
                    "Current pull-request facts are denied by the exact active profile: " + diagnostic));
        }
        var mergeCommand = new ExecuteValidatedPullRequestMergePort.Command(
                state.repositoryId(), state.pullRequestId(), command.principalId(),
                state.sourceRef(), state.targetRef(), state.sourceTip(), state.targetTip(),
                state.chosenStrategy());
        return merges.execute(mergeCommand)
                .flatMap(result -> completeValidatedResult(command, current, result));
    }

    private Mono<PullRequestMergeReceipt> completeValidatedResult(
            ExecutePullRequestMergeCommand command,
            CurrentContext current,
            ExecuteValidatedPullRequestMergePort.Result result) {
        PullRequestMergeState state = current.state();
        if (!result.targetRef().equals(state.targetRef())
                || !result.oldObjectId().equals(state.targetTip())
                || result.parentObjectIds().size() != 2
                || !result.parentObjectIds().get(0).equals(state.targetTip())
                || !result.parentObjectIds().get(1).equals(state.sourceTip())) {
            return Mono.error(new IllegalStateException(
                    "Hosted Git did not return the validated two-parent merge topology"));
        }
        RepositoryProfileBinding binding = current.policyContext().binding();
        var audit = new PullRequestMergeAudit(
                state.repositoryId(), state.pullRequestId(), command.principalId(), binding.revision(),
                binding.family(), binding.version(), binding.semanticHash(), state.sourceRef(),
                state.targetRef(), state.sourceTip(), result.oldObjectId(), result.newObjectId(),
                state.currentApprovals(), state.successfulChecks(), state.chosenStrategy(),
                result.parentObjectIds());
        var receipt = new PullRequestMergeReceipt(
                state.repositoryId(), state.pullRequestId(), result.targetRef(), result.oldObjectId(),
                result.newObjectId(), result.parentObjectIds(), binding.revision(),
                binding.semanticHash(), state.chosenStrategy());
        return completions.complete(audit).thenReturn(receipt);
    }

    private static PolicyContext exactPolicy(
            ExecutePullRequestMergeCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.acceptedBindingRevision()
                || !binding.semanticHash().equals(command.acceptedSemanticHash())) {
            throw new IllegalStateException(
                    "Merge command does not match the current accepted binding revision and hash");
        }
        if (!profile.family().equals(binding.family())
                || !profile.version().equals(binding.version())
                || !profile.semanticHash().equals(binding.semanticHash())
                || !PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())
                || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion())) {
            throw new IllegalStateException("Authoritative binding and immutable profile are inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())) {
            throw new IllegalStateException("Immutable compiled profile hash does not match its manifest");
        }
        return new PolicyContext(binding, policy);
    }

    private record PolicyContext(RepositoryProfileBinding binding, CompiledPolicy policy) { }

    private record CurrentContext(
            PolicyContext policyContext,
            PullRequestMergeState state,
            boolean currentlyAuthorized) { }
}
