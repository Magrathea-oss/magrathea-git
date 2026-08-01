package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.BeginSupportFinishPort;
import works.magrathea.git.governance.repository.application.CompleteSupportFinishPort;
import works.magrathea.git.governance.repository.application.ExecuteValidatedSupportFinishPort;
import works.magrathea.git.governance.repository.application.InspectCurrentSupportGitStatePort;
import works.magrathea.git.governance.repository.application.LoadCurrentSupportFinishStatePort;
import works.magrathea.git.governance.repository.application.LoadSupportFinishCompletionPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentSupportFinishAuthorizationPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.governance.repository.application.SupportFinishAudit;
import works.magrathea.git.governance.repository.application.SupportFinishCompletion;
import works.magrathea.git.governance.repository.application.SupportFinishIntent;
import works.magrathea.git.governance.repository.application.SupportFinishState;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAnnotatedTagIntent;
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
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportReintegration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishEffectPlan;

/**
 * REQ-GOV-030 typed application boundary for finishing a maintenance release on a declared support line
 * without reintegration into main or develop. Single integration into the support ref itself,
 * unsigned annotated tag targeting the support result, DELETE disposition for maintenance ref,
 * and 3-ref atomic batch. Durable intent precedes Git; replay on same key; fingerprint conflict
 * detection; RECOVERY_REQUIRED on stale intent.
 */
public final class FinishSupportUseCase {

    private static final LifecycleOperation FINISH_SUPPORT = new LifecycleOperation("finish-support");

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final LoadCurrentSupportFinishStatePort supports;
    private final ResolveCurrentSupportFinishAuthorizationPort authorizations;
    private final InspectCurrentSupportGitStatePort hostedGitState;
    private final ExecuteValidatedSupportFinishPort hostedGit;
    private final LoadSupportFinishCompletionPort replays;
    private final BeginSupportFinishPort intents;
    private final CompleteSupportFinishPort completions;

    public FinishSupportUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            LoadCurrentSupportFinishStatePort supports,
            ResolveCurrentSupportFinishAuthorizationPort authorizations,
            InspectCurrentSupportGitStatePort hostedGitState,
            ExecuteValidatedSupportFinishPort hostedGit,
            LoadSupportFinishCompletionPort replays,
            BeginSupportFinishPort intents,
            CompleteSupportFinishPort completions) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.supports = Objects.requireNonNull(supports, "supports");
        this.authorizations = Objects.requireNonNull(authorizations, "authorizations");
        this.hostedGitState = Objects.requireNonNull(hostedGitState, "hostedGitState");
        this.hostedGit = Objects.requireNonNull(hostedGit, "hostedGit");
        this.replays = Objects.requireNonNull(replays, "replays");
        this.intents = Objects.requireNonNull(intents, "intents");
        this.completions = Objects.requireNonNull(completions, "completions");
    }

    /** Executes the declared support finish effects or returns the same durable completion on same-key replay. */
    public Mono<FinishSupportReceipt> execute(FinishSupportCommand command) {
        Objects.requireNonNull(command, "command");
        String fingerprint = command.requestFingerprint();
        return replays.find(command.repositoryId(), command.idempotencyKey(), fingerprint)
                .map(completion -> receiptFromCompletion(completion,
                        command.acceptedBindingRevision(), command.acceptedSemanticHash(), true))
                .switchIfEmpty(validateCurrent(command).flatMap(accepted -> {
                    SupportFinishIntent intent = intent(command, accepted, fingerprint);
                    return intents.begin(intent).flatMap(result -> {
                        if (result instanceof BeginSupportFinishPort.Replay replay) {
                            return Mono.just(receiptFromCompletion(replay.completion(),
                                    command.acceptedBindingRevision(), command.acceptedSemanticHash(), true));
                        }
                        return validateCurrent(command)
                                .flatMap(current -> executeAfterReauthorization(command, intent, accepted, current));
                    });
                }));
    }

    private Mono<FinishSupportReceipt> executeAfterReauthorization(
            FinishSupportCommand command,
            SupportFinishIntent intent,
            ValidatedContext accepted,
            ValidatedContext current) {
        if (!current.policy().binding().equals(accepted.policy().binding())
                || !current.authorization().effectPlan().equals(accepted.authorization().effectPlan())
                || !current.authorization().explanation().equals(accepted.authorization().explanation())) {
            return Mono.error(new IllegalStateException(
                    "Support finish policy or exact effect plan changed after durable intent"));
        }
        ExecuteValidatedSupportFinishPort.Command gitCommand = gitCommand(command, current);
        return hostedGit.execute(gitCommand)
                .map(result -> validateGitResult(command, current, result))
                .flatMap(result -> confirmSameProfile(command, current.policy())
                        .thenReturn(result))
                .map(result -> completion(command, intent, current, result))
                .flatMap(completion -> completions.complete(intent, completion)
                        .thenReturn(receiptFromCompletion(completion,
                                intent.bindingRevision(), intent.semanticHash(), false)));
    }

    private Mono<ValidatedContext> validateCurrent(FinishSupportCommand command) {
        return resolvePolicy(command).flatMap(policy -> {
            String supportRef = command.acceptedSourceRef();
            String maintenanceRef = command.acceptedMaintenanceRef();
            String tagRef = command.acceptedTagRef();
            return Mono.zip(
                    supports.load(command.repositoryId(), command.instance())
                            .switchIfEmpty(Mono.error(new IllegalStateException(
                                    "Current durable support lifecycle facts are unavailable"))),
                    authorizations.isAuthorized(command.repositoryId(), command.principalId()),
                    hostedGitState.inspect(
                            command.repositoryId(), supportRef, command.acceptedSourceObjectId(),
                            maintenanceRef, command.acceptedMaintenanceObjectId(), tagRef))
                    .map(current -> authorize(command, policy, current.getT1(), current.getT2(), current.getT3()));
        });
    }

    private ValidatedContext authorize(
            FinishSupportCommand command,
            PolicyContext policy,
            SupportFinishState state,
            boolean currentlyAuthorized,
            InspectCurrentSupportGitStatePort.Snapshot git) {
        if (!currentlyAuthorized) {
            throw new IllegalStateException("Principal is not currently authorized to finish the support lifecycle");
        }
        if (state.status() != SupportFinishState.Status.ACTIVE) {
            throw new IllegalStateException("Support lifecycle is not currently active");
        }
        if (!state.repositoryId().equals(command.repositoryId())
                || !state.instance().equals(command.instance())
                || !state.supportRef().equals(command.acceptedSourceRef())
                || !state.supportTip().equals(command.acceptedSourceObjectId())
                || !state.recordedOriginRef().equals(command.acceptedRecordedOriginRef())
                || !state.recordedOriginObjectId().equals(command.acceptedRecordedOriginObjectId())
                || !state.maintenanceRef().equals(command.acceptedMaintenanceRef())
                || !state.maintenanceTip().equals(command.acceptedMaintenanceObjectId())
                || state.currentApprovals() != command.acceptedApprovals()
                || !state.successfulChecks().equals(command.acceptedSuccessfulChecks())
                || !command.acceptedTagAbsent()) {
            throw new IllegalStateException("Support lifecycle facts changed after command acceptance");
        }

        var integrationState = new LifecycleIntegrationState(
                new LifecycleIntegrationId("support"),
                state.supportRef(), state.supportTip(), git.supportObjectId());
        var facts = new SupportFinishFacts(
                FINISH_SUPPORT,
                new LifecycleInstance(command.instance()),
                command.acceptedSourceRef(),
                command.acceptedSourceObjectId(),
                git.supportObjectId(),
                command.acceptedRecordedOriginRef(),
                command.acceptedMaintenanceRef(),
                command.acceptedMaintenanceObjectId(),
                git.originIsAncestorOfSupport(),
                state.currentApprovals(),
                state.successfulChecks(),
                integrationState,
                command.acceptedTagRef(),
                command.acceptedTagAbsent(),
                git.tagAbsent(),
                git.atomicRefUpdatesSupported(),
                Optional.of(command.acceptedRecordedOriginObjectId()),
                SupportReintegration.DISABLED);
        var authorization = policy.compiledPolicy().authorizeSupportFinish(facts);
        if (authorization.decision() != Decision.ALLOW) {
            String diagnostics = authorization.diagnostics().stream()
                    .map(Diagnostic::code)
                    .reduce((left, right) -> left + "," + right)
                    .orElse("GOV-SUPPORT-FINISH-UNKNOWN");
            throw new IllegalStateException(
                    "Current support finish facts are denied by the exact active profile: " + diagnostics);
        }
        validateExactPlan(command, authorization.effectPlan());
        return new ValidatedContext(policy, state, git, authorization);
    }

    private static void validateExactPlan(
            FinishSupportCommand command,
            SupportFinishEffectPlan plan) {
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
        boolean integrationsExact = integrations.size() == 1
                && integrations.getFirst().targetRef().equals(command.acceptedSourceRef())
                && integrations.getFirst().mergeStrategy() == MergeStrategy.MERGE_COMMIT
                && integrations.getFirst().parentOrder() == LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND
                && integrations.getFirst().sourceRef().equals(command.acceptedMaintenanceRef())
                && integrations.getFirst().expectedSourceObjectId().equals(command.acceptedMaintenanceObjectId())
                && integrations.getFirst().expectedTargetObjectId().equals(command.acceptedSourceObjectId());
        boolean tagExact = tags.size() == 1
                && tags.getFirst().tagRef().equals(command.acceptedTagRef())
                && tags.getFirst().form() == LifecycleTagForm.ANNOTATED
                && tags.getFirst().signing() == LifecycleTagSigning.UNSIGNED
                && integrations.stream().anyMatch(integration ->
                        integration.id().equals(tags.getFirst().targetIntegration())
                                && integration.targetRef().equals(command.acceptedSourceRef()));
        boolean deleteExact = deletes.size() == 1
                && deletes.getFirst().sourceRef().equals(command.acceptedMaintenanceRef())
                && deletes.getFirst().expectedSourceObjectId().equals(command.acceptedMaintenanceObjectId());
        if (plan.effects().size() != 3 || !integrationsExact || !tagExact || !deleteExact
                || plan.atomicity().orElse(null) != AtomicityRequirement.REQUIRED) {
            throw new IllegalStateException("Compiled support finish effect plan is unsupported or mismatched");
        }
    }

    private static ExecuteValidatedSupportFinishPort.Command gitCommand(
            FinishSupportCommand command, ValidatedContext current) {
        LifecycleIntegrationIntent integration = current.authorization().effectPlan().effects().stream()
                .filter(LifecycleIntegrationIntent.class::isInstance)
                .map(LifecycleIntegrationIntent.class::cast)
                .findFirst().orElseThrow();
        return new ExecuteValidatedSupportFinishPort.Command(
                command.repositoryId(), command.principalId(),
                command.acceptedSourceRef(), command.acceptedSourceObjectId(),
                command.acceptedMaintenanceRef(), command.acceptedMaintenanceObjectId(),
                command.acceptedTagRef(), integration.mergeStrategy(),
                SourceDisposition.DELETE,
                current.authorization().effectPlan().atomicity().orElseThrow());
    }

    private static ExecuteValidatedSupportFinishPort.Result validateGitResult(
            FinishSupportCommand command,
            ValidatedContext current,
            ExecuteValidatedSupportFinishPort.Result result) {
        boolean exact = result.supportRef().equals(command.acceptedSourceRef())
                && result.supportOldObjectId().equals(command.acceptedSourceObjectId())
                && result.supportParents().equals(List.of(
                        command.acceptedSourceObjectId(), command.acceptedMaintenanceObjectId()))
                && result.tagRef().equals(command.acceptedTagRef())
                && result.tagTargetObjectId().equals(result.supportNewObjectId())
                && result.maintenanceRef().equals(command.acceptedMaintenanceRef())
                && result.maintenanceDeletionObjectId().equals(command.acceptedMaintenanceObjectId())
                && result.sourceDeleted()
                && result.atomicRefUpdate()
                && result.supportIsAncestor()
                && result.maintenanceIsAncestor();
        if (!exact) {
            throw new IllegalStateException("Hosted Git result does not match the validated support finish plan");
        }
        return result;
    }

    private Mono<Void> confirmSameProfile(FinishSupportCommand command, PolicyContext expected) {
        return resolvePolicy(command).flatMap(current -> {
            if (!current.binding().equals(expected.binding())
                    || !current.compiledPolicy().snapshot().equals(expected.compiledPolicy().snapshot())) {
                return Mono.error(new IllegalStateException(
                        "Resulting repository is no longer governed by the same compiled profile"));
            }
            return Mono.empty();
        });
    }

    private Mono<PolicyContext> resolvePolicy(FinishSupportCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            FinishSupportCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.acceptedBindingRevision()
                || !binding.family().equals(profile.family())
                || !binding.version().equals(profile.version())
                || !binding.semanticHash().equals(command.acceptedSemanticHash())
                || !profile.family().equals(binding.family())
                || !profile.version().equals(binding.version())
                || !profile.semanticHash().equals(binding.semanticHash())
                || !PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())
                || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion())) {
            throw new IllegalStateException("Authoritative binding and immutable support profile are inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())) {
            throw new IllegalStateException("Immutable support profile hash does not match its manifest");
        }
        return new PolicyContext(binding, policy);
    }

    private static SupportFinishIntent intent(
            FinishSupportCommand command, ValidatedContext context, String fingerprint) {
        RepositoryProfileBinding binding = context.policy().binding();
        return new SupportFinishIntent(
                command.repositoryId(), command.idempotencyKey(), fingerprint, command.principalId(),
                command.instance(), binding.revision(), binding.family(), binding.version(),
                binding.semanticHash(), command.acceptedSourceRef(), command.acceptedSourceObjectId(),
                command.acceptedMaintenanceRef(), command.acceptedMaintenanceObjectId(),
                command.acceptedRecordedOriginRef(), command.acceptedRecordedOriginObjectId(),
                command.acceptedTagRef(), command.acceptedApprovals(),
                command.acceptedSuccessfulChecks());
    }

    private static SupportFinishCompletion completion(
            FinishSupportCommand command,
            SupportFinishIntent intent,
            ValidatedContext context,
            ExecuteValidatedSupportFinishPort.Result result) {
        List<String> facts = new ArrayList<>(context.authorization().explanation().facts().stream()
                .map(fact -> fact.name() + "=" + fact.value()).toList());
        facts.add("decision=ALLOW");
        facts.add("expected.support=" + command.acceptedSourceRef() + "@" + command.acceptedSourceObjectId());
        facts.add("expected.maintenance=" + command.acceptedMaintenanceRef() + "@" + command.acceptedMaintenanceObjectId());
        facts.add("expected.tag=" + command.acceptedTagRef() + "@ABSENT");
        facts.add("result.conformance=SAME_COMPILED_PROFILE");
        return new SupportFinishCompletion(
                command.repositoryId(), command.idempotencyKey(), intent.requestFingerprint(),
                result.supportRef(), result.supportOldObjectId(), result.supportNewObjectId(),
                result.supportParents(), result.tagRef(), result.tagObjectId(),
                result.tagTargetObjectId(), result.maintenanceRef(),
                result.maintenanceDeletionObjectId(), result.sourceDeleted(),
                result.atomicRefUpdate(), true, facts);
    }

    private static FinishSupportReceipt receiptFromCompletion(
            SupportFinishCompletion completion,
            long bindingRevision,
            String semanticHash,
            boolean isReplay) {
        return new FinishSupportReceipt(
                completion.repositoryId(), completion.repositoryId(), // repositoryId, instance placeholder
                completion.supportRef(), completion.supportOldObjectId(),
                completion.supportNewObjectId(), completion.supportParents(),
                completion.tagRef(), completion.tagObjectId(),
                completion.tagTargetObjectId(), completion.maintenanceRef(),
                completion.maintenanceDeletionObjectId(),
                bindingRevision,
                semanticHash,
                completion.sourceDeleted(), completion.atomicRefUpdate(),
                completion.conformsToSameCompiledProfile());
    }

    private record PolicyContext(
            RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) { }

    private record ValidatedContext(
            PolicyContext policy,
            SupportFinishState state,
            InspectCurrentSupportGitStatePort.Snapshot git,
            SupportFinishAuthorization authorization) { }
}
