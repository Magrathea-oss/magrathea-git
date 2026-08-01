package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.BeginDisposableRebuildPort;
import works.magrathea.git.governance.repository.application.CompleteDisposableRebuildPort;
import works.magrathea.git.governance.repository.application.DisposableRebuildCompletion;
import works.magrathea.git.governance.repository.application.DisposableRebuildIntent;
import works.magrathea.git.governance.repository.application.ExecuteValidatedDisposableRebuildPort;
import works.magrathea.git.governance.repository.application.InspectCurrentDisposableGitStatePort;
import works.magrathea.git.governance.repository.application.LoadCurrentDisposableStatePort;
import works.magrathea.git.governance.repository.application.LoadDisposableRebuildCompletionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveDisposableRebuildAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RebuildDisposableAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RebuildDisposableEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RebuildDisposableFacts;

/**
 * REQ-GOV-033 typed application boundary for resetting one disposable ref to an existing
 * reviewed replacement tip. Single ref CAS — no commit synthesis, no BatchRefUpdate.
 * Durable intent precedes Git; replay on same key; fingerprint conflict detection;
 * RECOVERY_REQUIRED on stale intent. Reauthorizes before Git execution.
 */
public final class RebuildDisposableUseCase {

    private static final String REBUILD_DISPOSABLE = "rebuild-disposable";

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final LoadCurrentDisposableStatePort disposableStates;
    private final ResolveDisposableRebuildAuthorizationPort authorizations;
    private final InspectCurrentDisposableGitStatePort hostedGitState;
    private final ExecuteValidatedDisposableRebuildPort hostedGit;
    private final LoadDisposableRebuildCompletionPort replays;
    private final BeginDisposableRebuildPort intents;
    private final CompleteDisposableRebuildPort completions;

    public RebuildDisposableUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            LoadCurrentDisposableStatePort disposableStates,
            ResolveDisposableRebuildAuthorizationPort authorizations,
            InspectCurrentDisposableGitStatePort hostedGitState,
            ExecuteValidatedDisposableRebuildPort hostedGit,
            LoadDisposableRebuildCompletionPort replays,
            BeginDisposableRebuildPort intents,
            CompleteDisposableRebuildPort completions) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.disposableStates = Objects.requireNonNull(disposableStates, "disposableStates");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.hostedGitState = Objects.requireNonNull(hostedGitState, "hostedGitState");
        this.hostedGit = Objects.requireNonNull(hostedGit, "hostedGit");
        this.replays = Objects.requireNonNull(replays, "replays");
        this.intents = Objects.requireNonNull(intents, "intents");
        this.completions = Objects.requireNonNull(completions, "completions");
    }

    /** Executes the declared disposable rebuild effects or returns the same durable completion on same-key replay. */
    public Mono<RebuildDisposableReceipt> execute(RebuildDisposableCommand command) {
        Objects.requireNonNull(command, "command");
        String fingerprint = command.fingerprint();
        return replays.find(command.repositoryId(), command.idempotencyKey(), fingerprint)
                .map(completion -> receiptFromCompletion(completion,
                        command.bindingRevision(), command.bindingSemanticHash(), true))
                .switchIfEmpty(validateCurrent(command).flatMap(accepted -> {
                    DisposableRebuildIntent intent = intent(command, accepted, fingerprint);
                    return intents.begin(intent).flatMap(result -> {
                        if (result instanceof BeginDisposableRebuildPort.Replay replay) {
                            return Mono.just(receiptFromCompletion(replay.completion(),
                                    command.bindingRevision(), command.bindingSemanticHash(), true));
                        }
                        return validateCurrent(command)
                                .flatMap(current -> executeAfterReauthorization(command, intent, accepted, current));
                    });
                }));
    }

    private Mono<RebuildDisposableReceipt> executeAfterReauthorization(
            RebuildDisposableCommand command,
            DisposableRebuildIntent intent,
            ValidatedContext accepted,
            ValidatedContext current) {
        if (!current.policy().binding().equals(accepted.policy().binding())
                || !current.authorization().decision().equals(accepted.authorization().decision())
                || !current.authorization().diagnostics().equals(accepted.authorization().diagnostics())
                || !current.authorization().effectPlan().equals(accepted.authorization().effectPlan())) {
            return Mono.error(new IllegalStateException(
                    "Disposable rebuild policy or exact effect plan changed after durable intent"));
        }
        ExecuteValidatedDisposableRebuildPort.Command gitCommand = gitCommand(command, current);
        return hostedGit.execute(gitCommand)
                .map(result -> validateGitResult(command, current, result))
                .flatMap(result -> confirmSameProfile(command, current.policy())
                        .thenReturn(result))
                .map(result -> completion(command, intent, current, result))
                .flatMap(completion -> completions.complete(intent, completion)
                        .thenReturn(receiptFromCompletion(completion,
                                intent.bindingRevision(), intent.semanticHash(), false)));
    }

    private Mono<ValidatedContext> validateCurrent(RebuildDisposableCommand command) {
        return resolvePolicy(command).flatMap(policy -> {
            String disposableRef = command.disposableRef();
            String baseRef = command.exactBaseRef();
            return Mono.zip(
                    disposableStates.load(command.repositoryId())
                            .switchIfEmpty(Mono.error(new IllegalStateException(
                                    "Current durable disposable lifecycle facts are unavailable"))),
                    authorizations.isAuthorized(command.repositoryId(), command.principalId()),
                    hostedGitState.inspect(
                            command.repositoryId(), disposableRef, command.expectedDisposableObjectId(),
                            baseRef, command.expectedBaseObjectId()))
                    .map(current -> authorize(command, policy, current.getT1(), current.getT2(), current.getT3()));
        });
    }

    private ValidatedContext authorize(
            RebuildDisposableCommand command,
            PolicyContext policy,
            LoadCurrentDisposableStatePort.Snapshot state,
            boolean currentlyAuthorized,
            InspectCurrentDisposableGitStatePort.Snapshot git) {
        if (!currentlyAuthorized) {
            throw new IllegalStateException(
                    "Principal is not currently authorized to rebuild disposable refs");
        }
        if (!state.repositoryId().equals(command.repositoryId())
                || !state.disposableRef().equals(command.disposableRef())
                || !state.disposableTip().equals(command.expectedDisposableObjectId())
                || !state.baseRef().equals(command.exactBaseRef())
                || !state.baseTip().equals(command.expectedBaseObjectId())
                || !state.reviewEvidence().equals(command.reviewEvidence())) {
            throw new IllegalStateException(
                    "Disposable lifecycle facts changed after command acceptance");
        }

        var facts = new RebuildDisposableFacts(
                command.disposableRef(),
                command.expectedDisposableObjectId(),
                git.disposableObjectId(),
                command.exactBaseRef(),
                command.expectedBaseObjectId(),
                git.baseObjectId(),
                command.replacementTip(),
                command.reviewEvidence());
        var authorization = policy.compiledPolicy().authorizeDisposableRebuild(facts);
        if (authorization.decision() != Decision.ALLOW) {
            String diagnostics = authorization.diagnostics().stream()
                    .map(Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-DISPOSABLE-REBUILD-UNKNOWN");
            throw new IllegalStateException(
                    "Current disposable rebuild facts are denied by the exact active profile: " + diagnostics);
        }
        validateExactPlan(command, authorization.effectPlan());
        return new ValidatedContext(policy, state, git, authorization);
    }

    private static void validateExactPlan(
            RebuildDisposableCommand command,
            RebuildDisposableEffectPlan plan) {
        if (plan.effects().size() != 1) {
            throw new IllegalStateException(
                    "Compiled disposable rebuild effect plan must contain exactly one ref reset");
        }
        var reset = plan.effects().getFirst();
        if (!reset.disposableRef().equals(command.disposableRef())
                || !reset.expectedOldObjectId().equals(command.expectedDisposableObjectId())
                || !reset.newTip().equals(command.replacementTip())) {
            throw new IllegalStateException(
                    "Compiled disposable rebuild effect plan is unsupported or mismatched");
        }
    }

    private static ExecuteValidatedDisposableRebuildPort.Command gitCommand(
            RebuildDisposableCommand command, ValidatedContext current) {
        var reset = current.authorization().effectPlan().effects().getFirst();
        return new ExecuteValidatedDisposableRebuildPort.Command(
                command.repositoryId(), command.principalId(),
                reset.disposableRef(), reset.expectedOldObjectId(), reset.newTip(),
                command.exactBaseRef(), command.expectedBaseObjectId());
    }

    private static ExecuteValidatedDisposableRebuildPort.Result validateGitResult(
            RebuildDisposableCommand command,
            ValidatedContext current,
            ExecuteValidatedDisposableRebuildPort.Result result) {
        boolean exact = result.disposableRef().equals(command.disposableRef())
                && result.oldObjectId().equals(command.expectedDisposableObjectId())
                && result.newObjectId().equals(command.replacementTip())
                && result.atomicRefUpdate()
                && result.replacementReachable();
        if (!exact) {
            throw new IllegalStateException(
                    "Hosted Git result does not match the validated disposable rebuild plan");
        }
        return result;
    }

    private Mono<Void> confirmSameProfile(RebuildDisposableCommand command, PolicyContext expected) {
        return resolvePolicy(command).flatMap(current -> {
            if (!current.binding().equals(expected.binding())
                    || !current.compiledPolicy().snapshot().equals(expected.compiledPolicy().snapshot())) {
                return Mono.error(new IllegalStateException(
                        "Resulting repository is no longer governed by the same compiled profile"));
            }
            return Mono.empty();
        });
    }

    private Mono<PolicyContext> resolvePolicy(RebuildDisposableCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            RebuildDisposableCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.bindingRevision()
                || !binding.family().equals(profile.family())
                || !binding.version().equals(profile.version())
                || !binding.semanticHash().equals(command.bindingSemanticHash())
                || !profile.family().equals(binding.family())
                || !profile.version().equals(binding.version())
                || !profile.semanticHash().equals(binding.semanticHash())
                || !PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())
                || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion())) {
            throw new IllegalStateException(
                    "Authoritative binding and immutable profile are inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())) {
            throw new IllegalStateException(
                    "Immutable profile hash does not match its manifest");
        }
        return new PolicyContext(binding, policy);
    }

    private static DisposableRebuildIntent intent(
            RebuildDisposableCommand command, ValidatedContext context, String fingerprint) {
        RepositoryProfileBinding binding = context.policy().binding();
        return new DisposableRebuildIntent(
                command.repositoryId(), command.idempotencyKey(), fingerprint, command.principalId(),
                binding.revision(), binding.family(), binding.version(), binding.semanticHash(),
                command.disposableRef(), command.expectedDisposableObjectId(),
                command.exactBaseRef(), command.expectedBaseObjectId(),
                command.replacementTip(), command.reviewEvidence());
    }

    private static DisposableRebuildCompletion completion(
            RebuildDisposableCommand command,
            DisposableRebuildIntent intent,
            ValidatedContext context,
            ExecuteValidatedDisposableRebuildPort.Result result) {
        List<String> facts = new ArrayList<>(context.authorization().diagnostics().stream()
                .map(diag -> diag.code() + "=" + diag.message()).toList());
        facts.add("decision=ALLOW");
        facts.add("expected.disposable=" + command.disposableRef() + "@" + command.expectedDisposableObjectId());
        facts.add("expected.base=" + command.exactBaseRef() + "@" + command.expectedBaseObjectId());
        facts.add("replacement=" + command.replacementTip());
        facts.add("result.conformance=SAME_COMPILED_PROFILE");
        return new DisposableRebuildCompletion(
                command.repositoryId(), command.idempotencyKey(), intent.requestFingerprint(),
                result.disposableRef(), result.oldObjectId(), result.newObjectId(),
                command.exactBaseRef(), command.replacementTip(),
                result.atomicRefUpdate(), true, facts);
    }

    private static RebuildDisposableReceipt receiptFromCompletion(
            DisposableRebuildCompletion completion,
            long bindingRevision,
            String semanticHash,
            boolean isReplay) {
        return new RebuildDisposableReceipt(
                completion.repositoryId(),
                completion.disposableRef(), completion.oldObjectId(), completion.newObjectId(),
                completion.baseRef(), completion.replacementTip(),
                completion.atomicRefUpdate(),
                bindingRevision,
                semanticHash,
                completion.conformsToSameCompiledProfile(),
                isReplay);
    }

    private record PolicyContext(
            RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) { }

    private record ValidatedContext(
            PolicyContext policy,
            LoadCurrentDisposableStatePort.Snapshot state,
            InspectCurrentDisposableGitStatePort.Snapshot git,
            RebuildDisposableAuthorization authorization) { }
}
