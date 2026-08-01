package works.magrathea.git.governance.application;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ExecuteValidatedLifecycleAbandonPort;
import works.magrathea.git.governance.repository.application.InspectLifecycleAbandonSourcePort;
import works.magrathea.git.governance.repository.application.LifecycleAbandonCompletion;
import works.magrathea.git.governance.repository.application.LifecycleAbandonIntent;
import works.magrathea.git.governance.repository.application.LifecycleAbandonJournalPort;
import works.magrathea.git.governance.repository.application.LifecycleAbandonSnapshot;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentLifecycleAbandonAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonRefResult;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleState;

/**
 * REQ-GOV-029 orchestration: validate, persist intent, reload and reauthorize, delegate one
 * expected-ID source deletion, verify it, then durably transition and audit ABANDONED.
 */
public final class AbandonLifecycleUseCase {

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final ResolveCurrentLifecycleAbandonAuthorizationPort authorizations;
    private final InspectLifecycleAbandonSourcePort sources;
    private final ExecuteValidatedLifecycleAbandonPort hostedGit;
    private final LifecycleAbandonJournalPort journal;

    public AbandonLifecycleUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            ResolveCurrentLifecycleAbandonAuthorizationPort authorizations,
            InspectLifecycleAbandonSourcePort sources,
            ExecuteValidatedLifecycleAbandonPort hostedGit,
            LifecycleAbandonJournalPort journal) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.hostedGit = Objects.requireNonNull(hostedGit, "hostedGit");
        this.journal = Objects.requireNonNull(journal, "journal");
    }

    /** Exact completed replay performs no second hosted-Git operation; open intent requires recovery. */
    public Mono<AbandonLifecycleReceipt> execute(AbandonLifecycleCommand command) {
        Objects.requireNonNull(command, "command");
        String fingerprint = command.requestFingerprint();
        return journal.find(command.repositoryId(), command.idempotencyKey(), fingerprint)
                .flatMap(completion -> loadReceipt(command, completion, true))
                .switchIfEmpty(validateCurrent(command).flatMap(accepted -> {
                    LifecycleAbandonIntent intent = intent(command, accepted.policy().binding(), fingerprint);
                    return journal.begin(intent).flatMap(result -> {
                        if (result instanceof LifecycleAbandonJournalPort.Replay replay) {
                            return loadReceipt(command, replay.completion(), true);
                        }
                        return validateCurrent(command).flatMap(current ->
                                executeAfterReauthorization(command, intent, accepted, current));
                    });
                }));
    }

    private Mono<AbandonLifecycleReceipt> executeAfterReauthorization(
            AbandonLifecycleCommand command,
            LifecycleAbandonIntent intent,
            ValidatedContext accepted,
            ValidatedContext current) {
        if (!current.policy().binding().equals(accepted.policy().binding())
                || !current.policy().compiledPolicy().snapshot()
                        .equals(accepted.policy().compiledPolicy().snapshot())
                || !current.lifecycle().equals(accepted.lifecycle())
                || !current.authorization().effectPlan().equals(accepted.authorization().effectPlan())) {
            return Mono.error(new IllegalStateException(
                    "Lifecycle abandonment binding, profile, snapshot, or plan changed after durable intent"));
        }
        var deletion = current.authorization().effectPlan().refDeletes().getFirst();
        return hostedGit.execute(new ExecuteValidatedLifecycleAbandonPort.Command(
                        command.repositoryId(), command.principalId(), deletion.sourceRef(),
                        deletion.expectedSourceObjectId()))
                .map(result -> verifiedResult(command, current.source(), result))
                .flatMap(result -> {
                    LifecycleAbandonSnapshot abandoned = new LifecycleAbandonSnapshot(
                            current.lifecycle().repositoryId(), current.lifecycle().snapshotId(),
                            current.lifecycle().startOperation(), current.lifecycle().instance(),
                            current.lifecycle().lifecycleRef(), LifecycleState.ABANDONED.name(),
                            current.lifecycle().originRef(), current.lifecycle().recordedSourceObjectId());
                    LifecycleAbandonCompletion completion = completion(
                            command, intent.requestFingerprint(), current.authorization(), result);
                    return journal.complete(intent, abandoned, completion)
                            .thenReturn(new AbandonLifecycleReceipt(completion, abandoned, false));
                });
    }

    private Mono<ValidatedContext> validateCurrent(AbandonLifecycleCommand command) {
        return resolvePolicy(command).flatMap(policy -> Mono.zip(
                        authorizations.isAuthorized(
                                command.repositoryId(), command.principalId(), command.operation().name()),
                        journal.loadSnapshot(command.repositoryId(), command.instance())
                                .switchIfEmpty(Mono.error(new IllegalStateException(
                                        "Current lifecycle record is unavailable"))),
                        sources.inspect(command.repositoryId(), command.sourceRef()))
                .map(current -> authorize(
                        command, policy, current.getT1(), current.getT2(), current.getT3())));
    }

    private static ValidatedContext authorize(
            AbandonLifecycleCommand command,
            PolicyContext policy,
            boolean currentlyAuthorized,
            LifecycleAbandonSnapshot lifecycle,
            InspectLifecycleAbandonSourcePort.Snapshot source) {
        if (!currentlyAuthorized) {
            throw new IllegalStateException("Principal is not currently authorized for lifecycle abandonment");
        }
        if (!lifecycle.recordedSourceObjectId().equals(command.expectedSourceObjectId())) {
            throw new IllegalStateException("Pinned lifecycle source object does not match its ACTIVE record");
        }
        LifecycleState currentState;
        try {
            currentState = LifecycleState.valueOf(lifecycle.state());
        } catch (IllegalArgumentException unsupported) {
            throw new IllegalStateException("Current lifecycle state is unsupported", unsupported);
        }
        LifecycleAbandonAuthorization authorization = policy.compiledPolicy().authorizeLifecycleAbandon(
                new LifecycleAbandonFacts(
                        command.operation(), command.instance(), command.expectedLifecycleSnapshotId(),
                        lifecycle.snapshotId(), currentState, command.sourceRef(),
                        command.expectedSourceObjectId(), source.sourceObjectId()));
        if (authorization.decision() != Decision.ALLOW) {
            String diagnostics = authorization.diagnostics().stream()
                    .map(Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-LIFECYCLE-ABANDON-UNKNOWN");
            throw new IllegalStateException("Current lifecycle abandonment facts are denied: " + diagnostics);
        }
        var plan = authorization.effectPlan();
        var deletion = plan.refDeletes().getFirst();
        var transition = plan.stateTransition().orElseThrow();
        boolean exact = plan.refDeletes().size() == 1
                && deletion.sourceRef().equals(command.sourceRef())
                && deletion.expectedSourceObjectId().equals(command.expectedSourceObjectId())
                && deletion.resultingRef() == LifecycleAbandonRefResult.ZERO
                && transition.lifecycleSnapshotId().equals(command.expectedLifecycleSnapshotId())
                && transition.operation().equals(command.operation())
                && transition.instance().equals(command.instance())
                && transition.lifecycleRef().equals(command.sourceRef())
                && transition.fromState() == LifecycleState.ACTIVE
                && transition.toState() == LifecycleState.ABANDONED;
        if (!exact) {
            throw new IllegalStateException("Compiled lifecycle abandonment plan is unsupported or mismatched");
        }
        return new ValidatedContext(policy, lifecycle, source, authorization);
    }

    private Mono<PolicyContext> resolvePolicy(AbandonLifecycleCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException("Current binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException("Compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            AbandonLifecycleCommand command,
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
            throw new IllegalStateException("Authoritative lifecycle abandonment binding is stale or inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())
                || !"magrathea.repository-governance.policy/v2".equals(policy.snapshot().schemaId())
                || !"magrathea.repository-governance.compiler/v2".equals(policy.snapshot().compilerId())) {
            throw new IllegalStateException("Immutable lifecycle-abandonment profile manifest is inconsistent");
        }
        return new PolicyContext(binding, policy);
    }

    private static ExecuteValidatedLifecycleAbandonPort.Result verifiedResult(
            AbandonLifecycleCommand command,
            InspectLifecycleAbandonSourcePort.Snapshot accepted,
            ExecuteValidatedLifecycleAbandonPort.Result result) {
        Map<String, String> expectedAfter = new HashMap<>(accepted.refs());
        expectedAfter.remove(command.sourceRef());
        boolean exact = result.sourceObjectId().equals(command.expectedSourceObjectId())
                && result.refsBefore().equals(accepted.refs())
                && result.refsAfter().equals(Map.copyOf(expectedAfter))
                && result.objectsBefore().equals(accepted.objects())
                && result.objectsAfter().equals(accepted.objects())
                && result.expectedIdCas() && result.verified() && result.sourceObjectReadable();
        if (!exact) {
            throw new IllegalStateException("Hosted Git abandonment evidence is incomplete or mismatched");
        }
        return result;
    }

    private Mono<AbandonLifecycleReceipt> loadReceipt(
            AbandonLifecycleCommand command,
            LifecycleAbandonCompletion completion,
            boolean replayed) {
        return journal.loadSnapshot(command.repositoryId(), command.instance())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Completed abandonment lacks its lifecycle snapshot")))
                .map(snapshot -> {
                    if (!snapshot.snapshotId().equals(completion.lifecycleSnapshotId())
                            || !LifecycleState.ABANDONED.name().equals(snapshot.state())) {
                        throw new IllegalStateException(
                                "Completed abandonment snapshot is missing or inconsistent");
                    }
                    return new AbandonLifecycleReceipt(completion, snapshot, replayed);
                });
    }

    private static LifecycleAbandonIntent intent(
            AbandonLifecycleCommand command,
            RepositoryProfileBinding binding,
            String fingerprint) {
        return new LifecycleAbandonIntent(
                command.repositoryId(), command.idempotencyKey(), fingerprint, command.principalId(),
                command.operation().name(), command.instance(), command.expectedLifecycleSnapshotId(),
                binding.revision(), binding.family(), binding.version(), binding.semanticHash(),
                command.sourceRef(), command.expectedSourceObjectId());
    }

    private static LifecycleAbandonCompletion completion(
            AbandonLifecycleCommand command,
            String fingerprint,
            LifecycleAbandonAuthorization authorization,
            ExecuteValidatedLifecycleAbandonPort.Result result) {
        Map<String, String> explanation = new TreeMap<>();
        authorization.explanation().facts().forEach(
                fact -> explanation.put(fact.name(), fact.value()));
        return new LifecycleAbandonCompletion(
                command.repositoryId(), command.idempotencyKey(), fingerprint,
                command.expectedLifecycleSnapshotId(), command.sourceRef(), result.sourceObjectId(),
                result.refsBefore(), result.refsAfter(), result.objectsBefore(), result.objectsAfter(),
                result.expectedIdCas(), result.verified(), result.sourceObjectReadable(),
                LifecycleState.ABANDONED.name(), "ABANDONED", explanation, false);
    }

    private record PolicyContext(
            RepositoryProfileBinding binding,
            CompiledPolicy compiledPolicy) { }

    private record ValidatedContext(
            PolicyContext policy,
            LifecycleAbandonSnapshot lifecycle,
            InspectLifecycleAbandonSourcePort.Snapshot source,
            LifecycleAbandonAuthorization authorization) { }
}
