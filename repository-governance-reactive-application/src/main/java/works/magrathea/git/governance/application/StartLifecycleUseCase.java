package works.magrathea.git.governance.application;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ExecuteValidatedLifecycleStartPort;
import works.magrathea.git.governance.repository.application.InspectLifecycleStartStatePort;
import works.magrathea.git.governance.repository.application.LifecycleStartCompletion;
import works.magrathea.git.governance.repository.application.LifecycleStartIntent;
import works.magrathea.git.governance.repository.application.LifecycleStartJournalPort;
import works.magrathea.git.governance.repository.application.LifecycleStartSnapshot;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentLifecycleStartAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartRefExpectation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleState;

/**
 * REQ-GOV-028 application orchestration. It reauthorizes and reloads every pinned fact after
 * durable intent, then delegates one expected-zero ref creation to hosted Git.
 */
public final class StartLifecycleUseCase {

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final ResolveCurrentLifecycleStartAuthorizationPort authorizations;
    private final InspectLifecycleStartStatePort gitState;
    private final ExecuteValidatedLifecycleStartPort hostedGit;
    private final LifecycleStartJournalPort journal;

    public StartLifecycleUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            ResolveCurrentLifecycleStartAuthorizationPort authorizations,
            InspectLifecycleStartStatePort gitState,
            ExecuteValidatedLifecycleStartPort hostedGit,
            LifecycleStartJournalPort journal) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.gitState = Objects.requireNonNull(gitState, "gitState");
        this.hostedGit = Objects.requireNonNull(hostedGit, "hostedGit");
        this.journal = Objects.requireNonNull(journal, "journal");
    }

    /** Returns a recorded outcome on exact replay; open intents fail closed as recovery-required. */
    public Mono<StartLifecycleReceipt> execute(StartLifecycleCommand command) {
        Objects.requireNonNull(command, "command");
        String fingerprint = command.requestFingerprint();
        return journal.find(command.repositoryId(), command.idempotencyKey(), fingerprint)
                .flatMap(completion -> loadReceipt(command, completion, true))
                .switchIfEmpty(validateCurrent(command).flatMap(accepted -> {
                    LifecycleStartIntent intent = intent(command, accepted.policy().binding(), fingerprint);
                    return journal.begin(intent).flatMap(result -> {
                        if (result instanceof LifecycleStartJournalPort.Replay replay) {
                            return loadReceipt(command, replay.completion(), true);
                        }
                        return validateCurrent(command).flatMap(current ->
                                executeAfterReauthorization(command, intent, accepted, current));
                    });
                }));
    }

    private Mono<StartLifecycleReceipt> executeAfterReauthorization(
            StartLifecycleCommand command,
            LifecycleStartIntent intent,
            ValidatedContext accepted,
            ValidatedContext current) {
        if (!current.policy().binding().equals(accepted.policy().binding())
                || !current.policy().compiledPolicy().snapshot()
                        .equals(accepted.policy().compiledPolicy().snapshot())
                || !current.authorization().effectPlan().equals(accepted.authorization().effectPlan())) {
            return Mono.error(new IllegalStateException(
                    "Lifecycle start binding, compiled profile, or plan changed after durable intent"));
        }
        var effect = current.authorization().effectPlan().refCreates().getFirst();
        return hostedGit.execute(new ExecuteValidatedLifecycleStartPort.Command(
                        command.repositoryId(), command.principalId(), command.originRef(),
                        command.expectedOriginObjectId(), effect.destinationRef()))
                .map(result -> verifiedResult(command, current.git(), result))
                .flatMap(result -> {
                    LifecycleStartSnapshot snapshot = durableSnapshot(command, current.authorization());
                    LifecycleStartCompletion completion = completion(command, fingerprint(intent), result);
                    return journal.complete(intent, snapshot, completion)
                            .thenReturn(new StartLifecycleReceipt(completion, snapshot, false));
                });
    }

    private Mono<ValidatedContext> validateCurrent(StartLifecycleCommand command) {
        return resolvePolicy(command).flatMap(policy -> Mono.zip(
                        authorizations.isAuthorized(
                                command.repositoryId(), command.principalId(), command.operation().name()),
                        gitState.inspect(command.repositoryId(), command.originRef(), command.destinationRef()),
                        journal.loadSnapshot(
                                        command.repositoryId(), command.operation().name(), command.instance())
                                .hasElement())
                .map(current -> authorize(command, policy, current.getT1(), current.getT2(), current.getT3())));
    }

    private static ValidatedContext authorize(
            StartLifecycleCommand command,
            PolicyContext policy,
            boolean currentlyAuthorized,
            InspectLifecycleStartStatePort.Snapshot git,
            boolean lifecycleAlreadyPresent) {
        if (!currentlyAuthorized) {
            throw new IllegalStateException("Principal is not currently authorized for lifecycle start");
        }
        if (lifecycleAlreadyPresent) {
            throw new IllegalStateException("Lifecycle metadata already exists for this operation and instance");
        }
        LifecycleStartAuthorization authorization = policy.compiledPolicy().authorizeLifecycleStart(
                new LifecycleStartFacts(
                        command.operation(), command.instance(), command.originRef(),
                        command.expectedOriginObjectId(), git.originObjectId(), command.destinationRef(),
                        command.expectedDestinationAbsent(), git.destinationAbsent()));
        if (authorization.decision() != Decision.ALLOW) {
            String diagnostics = authorization.diagnostics().stream()
                    .map(Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-LIFECYCLE-START-UNKNOWN");
            throw new IllegalStateException("Current lifecycle start facts are denied: " + diagnostics);
        }
        var plan = authorization.effectPlan();
        var ref = plan.refCreates().getFirst();
        var snapshot = plan.lifecycleSnapshot().orElseThrow();
        boolean exact = plan.refCreates().size() == 1
                && ref.destinationRef().equals(command.destinationRef())
                && ref.expectedDestination() == LifecycleStartRefExpectation.EXPECTED_ZERO
                && ref.resultingObjectId().equals(command.expectedOriginObjectId())
                && snapshot.operation().equals(command.operation())
                && snapshot.instance().equals(command.instance())
                && snapshot.lifecycleRef().equals(command.destinationRef())
                && snapshot.state() == LifecycleState.ACTIVE
                && snapshot.exactOriginRef().equals(command.originRef())
                && snapshot.exactOriginObjectId().equals(command.expectedOriginObjectId());
        if (!exact) {
            throw new IllegalStateException("Compiled lifecycle start plan is unsupported or mismatched");
        }
        return new ValidatedContext(policy, git, authorization);
    }

    private Mono<PolicyContext> resolvePolicy(StartLifecycleCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException("Current binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException("Compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            StartLifecycleCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        boolean exact = binding.revision() == command.expectedBindingRevision()
                && binding.family().equals(command.expectedProfileFamily())
                && binding.version().equals(command.expectedProfileVersion())
                && binding.semanticHash().equals(command.expectedProfileHash())
                && profile.family().equals(binding.family())
                && profile.version().equals(binding.version())
                && profile.semanticHash().equals(binding.semanticHash())
                && PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())
                && PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion());
        if (!exact) {
            throw new IllegalStateException("Authoritative lifecycle start binding is stale or inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())
                || !"magrathea.repository-governance.policy/v2".equals(policy.snapshot().schemaId())
                || !"magrathea.repository-governance.compiler/v2".equals(policy.snapshot().compilerId())) {
            throw new IllegalStateException("Immutable lifecycle-start profile manifest is inconsistent");
        }
        return new PolicyContext(binding, policy);
    }

    private static ExecuteValidatedLifecycleStartPort.Result verifiedResult(
            StartLifecycleCommand command,
            InspectLifecycleStartStatePort.Snapshot accepted,
            ExecuteValidatedLifecycleStartPort.Result result) {
        Map<String, String> expectedAfter = new HashMap<>(accepted.refs());
        expectedAfter.put(command.destinationRef(), command.expectedOriginObjectId());
        boolean exact = result.originObjectId().equals(command.expectedOriginObjectId())
                && result.destinationObjectId().equals(command.expectedOriginObjectId())
                && result.refsBefore().equals(accepted.refs())
                && result.refsAfter().equals(Map.copyOf(expectedAfter))
                && result.objectsBefore().equals(accepted.objects())
                && result.objectsAfter().equals(accepted.objects())
                && result.expectedZeroCas() && result.verified();
        if (!exact) {
            throw new IllegalStateException("Hosted Git lifecycle start evidence is incomplete or mismatched");
        }
        return result;
    }

    private Mono<StartLifecycleReceipt> loadReceipt(
            StartLifecycleCommand command, LifecycleStartCompletion completion, boolean replayed) {
        return journal.loadSnapshot(command.repositoryId(), command.operation().name(), command.instance())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Completed lifecycle start lacks its immutable ACTIVE snapshot")))
                .map(snapshot -> new StartLifecycleReceipt(completion, snapshot, replayed));
    }

    private static LifecycleStartIntent intent(
            StartLifecycleCommand command, RepositoryProfileBinding binding, String fingerprint) {
        return new LifecycleStartIntent(
                command.repositoryId(), command.idempotencyKey(), fingerprint, command.principalId(),
                command.operation().name(), command.instance(), binding.revision(), binding.family(),
                binding.version(), binding.semanticHash(), command.originRef(),
                command.expectedOriginObjectId(), command.destinationRef());
    }

    private static LifecycleStartSnapshot durableSnapshot(
            StartLifecycleCommand command, LifecycleStartAuthorization authorization) {
        var plan = authorization.effectPlan().lifecycleSnapshot().orElseThrow();
        return new LifecycleStartSnapshot(
                command.repositoryId(), plan.operation().name(), plan.instance(), plan.lifecycleRef(),
                plan.state().name(), plan.exactOriginRef(), plan.exactOriginObjectId());
    }

    private static LifecycleStartCompletion completion(
            StartLifecycleCommand command,
            String fingerprint,
            ExecuteValidatedLifecycleStartPort.Result result) {
        return new LifecycleStartCompletion(
                command.repositoryId(), command.idempotencyKey(), fingerprint, command.originRef(),
                result.originObjectId(), command.destinationRef(), result.destinationObjectId(),
                result.refsBefore(), result.refsAfter(), result.objectsBefore(), result.objectsAfter(),
                result.expectedZeroCas(), result.verified(), false);
    }

    private static String fingerprint(LifecycleStartIntent intent) {
        return intent.requestFingerprint();
    }

    private record PolicyContext(RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) { }

    private record ValidatedContext(
            PolicyContext policy,
            InspectLifecycleStartStatePort.Snapshot git,
            LifecycleStartAuthorization authorization) { }
}
