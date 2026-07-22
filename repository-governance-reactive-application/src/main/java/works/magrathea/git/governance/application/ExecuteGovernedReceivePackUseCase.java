package works.magrathea.git.governance.application;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackCompletion.Status;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackIntent;
import works.magrathea.git.governance.repository.application.AcceptedReceivePackIntent.AuthorizedCommand;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.GovernanceAuthorityIntegrityFailure;
import works.magrathea.git.governance.repository.application.PersistAcceptedReceivePackAuditPort;
import works.magrathea.git.governance.repository.application.PersistRawReceivePackDenialAuditPort;
import works.magrathea.git.governance.repository.application.PersistReceivePackPermissionDenialAuditPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RawReceivePackDenialAudit;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.ReceivePackDenialOutcome;
import works.magrathea.git.governance.repository.application.RejectedStaleExpectedOld;
import works.magrathea.git.governance.repository.application.ReceivePackPermissionDenialAudit;
import works.magrathea.git.governance.repository.application.RepositoryIntegrityQuarantineEvidence;
import works.magrathea.git.governance.repository.application.RepositoryIntegrityQuarantinePort;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentPushRepositoryAuthorityPort;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.governance.repository.application.VerifiedGovernanceAuthority;
import works.magrathea.git.governance.repository.application.VerifyRepositoryGovernanceAuthorityPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;

/**
 * REQ-PUSH-001 through REQ-PUSH-003 application lifecycle around the one JGit-owned receive-pack
 * mutation.
 *
 * <p>{@link #begin(BeginGovernedReceivePackCommand)} re-reads current repository permission,
 * writability, exact binding, and immutable profile immediately before mutation. Missing current
 * permission and exact-policy denials are durably audited before denial; allowed execution persists
 * an accepted intent.
 * {@link #complete(AcceptedReceivePackCompletion)} persists acceptance only after typed JGit
 * {@code OK} results and exact post-state evidence are available. A mechanical expected-old race
 * terminates separately through {@link #rejectStaleExpectedOld(RejectedStaleExpectedOld)}.
 */
public final class ExecuteGovernedReceivePackUseCase {

    private static final String HEADS_PREFIX = "refs/heads/";

    private final ResolveCurrentPushRepositoryAuthorityPort authority;
    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final VerifyRepositoryGovernanceAuthorityPort verifiedAuthority;
    private final RepositoryIntegrityQuarantinePort integrityQuarantine;
    private final PolicyYamlValidator profileValidator;
    private final PersistAcceptedReceivePackAuditPort audits;
    private final PersistReceivePackPermissionDenialAuditPort permissionDenials;
    private final PersistRawReceivePackDenialAuditPort policyDenials;

    public ExecuteGovernedReceivePackUseCase(
            ResolveCurrentPushRepositoryAuthorityPort authority,
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            PolicyYamlValidator profileValidator,
            PersistAcceptedReceivePackAuditPort audits,
            PersistReceivePackPermissionDenialAuditPort permissionDenials,
            PersistRawReceivePackDenialAuditPort policyDenials) {
        this.authority = Objects.requireNonNull(authority, "authority");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.verifiedAuthority = null;
        this.integrityQuarantine = null;
        this.profileValidator = Objects.requireNonNull(profileValidator, "profileValidator");
        this.audits = Objects.requireNonNull(audits, "audits");
        this.permissionDenials = Objects.requireNonNull(permissionDenials, "permissionDenials");
        this.policyDenials = Objects.requireNonNull(policyDenials, "policyDenials");
    }

    /**
     * Creates the pinned-authority receive-pack path used by the representative REQ-GOV-020 slice.
     * The dedicated integrity fence is checked before Governance Git and activated before denial.
     */
    public ExecuteGovernedReceivePackUseCase(
            ResolveCurrentPushRepositoryAuthorityPort authority,
            VerifyRepositoryGovernanceAuthorityPort verifiedAuthority,
            RepositoryIntegrityQuarantinePort integrityQuarantine,
            PolicyYamlValidator profileValidator,
            PersistAcceptedReceivePackAuditPort audits,
            PersistReceivePackPermissionDenialAuditPort permissionDenials,
            PersistRawReceivePackDenialAuditPort policyDenials) {
        this.authority = Objects.requireNonNull(authority, "authority");
        this.bindings = null;
        this.profiles = null;
        this.verifiedAuthority = Objects.requireNonNull(verifiedAuthority, "verifiedAuthority");
        this.integrityQuarantine = Objects.requireNonNull(integrityQuarantine, "integrityQuarantine");
        this.profileValidator = Objects.requireNonNull(profileValidator, "profileValidator");
        this.audits = Objects.requireNonNull(audits, "audits");
        this.permissionDenials = Objects.requireNonNull(permissionDenials, "permissionDenials");
        this.policyDenials = Objects.requireNonNull(policyDenials, "policyDenials");
    }

    /** Revalidates every current authority and journals intent before returning ALLOW to JGit. */
    public Mono<GovernedReceivePackAdmission> begin(BeginGovernedReceivePackCommand command) {
        Objects.requireNonNull(command, "command");
        if (command.invocationKind() != RawReceivePackInvocationKind.RAW_RECEIVE_PACK) {
            return Mono.error(new IllegalArgumentException("Invocation must be RAW_RECEIVE_PACK"));
        }
        return authority.resolveCurrentPushAuthority(command.principalId(), command.repositoryId())
                .switchIfEmpty(recordMissingPermission(command))
                .map(current -> requireCurrentAuthority(command, current))
                .then(resolveContext(command))
                .flatMap(context -> persistAcceptedIntent(command, context));
    }

    private Mono<Context> resolveContext(BeginGovernedReceivePackCommand command) {
        if (verifiedAuthority == null) {
            return bindings.resolve(command.repositoryId())
                    .switchIfEmpty(Mono.error(new IllegalStateException(
                            "Current authoritative repository binding is unavailable")))
                    .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                            .switchIfEmpty(Mono.error(new IllegalStateException(
                                    "Exact immutable published profile is unavailable")))
                            .flatMap(profile -> exactContext(command, binding, profile)));
        }
        return integrityQuarantine.isQuarantined(command.repositoryId())
                .flatMap(quarantined -> quarantined
                        ? Mono.error(new SecurityException("Repository receive-pack is unavailable"))
                        : verifiedAuthority.verify(command.repositoryId())
                                .flatMap(verified -> verifiedContext(command, verified)))
                .onErrorResume(GovernanceAuthorityIntegrityFailure.class,
                        failure -> activateIntegrityQuarantine(command, failure));
    }

    private Mono<Context> verifiedContext(
            BeginGovernedReceivePackCommand command,
            VerifiedGovernanceAuthority verified) {
        return Mono.defer(() -> exactContext(command, verified.binding(), verified.profile()))
                .onErrorMap(failure -> failure instanceof GovernanceAuthorityIntegrityFailure
                        ? failure
                        : new GovernanceAuthorityIntegrityFailure(
                                GovernanceAuthorityIntegrityFailure.SEMANTIC_HASH_MISMATCH,
                                "PROFILE_SEMANTIC_VERIFICATION",
                                verified.pinnedCommitObjectId()));
    }

    private Mono<Context> activateIntegrityQuarantine(
            BeginGovernedReceivePackCommand command,
            GovernanceAuthorityIntegrityFailure failure) {
        var evidence = new RepositoryIntegrityQuarantineEvidence(
                UUID.randomUUID().toString(),
                command.repositoryId(),
                failure.operatorCode(),
                failure.verificationStage(),
                failure.pinnedCommitObjectId().orElse("UNRESOLVED"),
                Instant.now());
        return integrityQuarantine.activate(evidence)
                .then(Mono.error(new SecurityException("Repository receive-pack is unavailable")));
    }

    private Mono<CurrentPushRepositoryAuthority> recordMissingPermission(
            BeginGovernedReceivePackCommand command) {
        var denial = new ReceivePackPermissionDenialAudit(
                ReceivePackDenialOutcome.DENIED_PERMISSION,
                command.repositoryId(),
                command.actorId(),
                command.principalId(),
                command.invocationKind(),
                command.commands());
        return permissionDenials.recordDeniedPermission(denial)
                .then(Mono.error(new SecurityException(
                        "Current repository push authority is unavailable")));
    }

    /** Completes the durable accepted audit only after exact successful JGit mechanical evidence. */
    public Mono<Void> complete(AcceptedReceivePackCompletion completion) {
        Objects.requireNonNull(completion, "completion");
        if (completion.commandResults().stream().anyMatch(result -> result.status() != Status.OK)) {
            return Mono.error(new IllegalStateException(
                    "Accepted receive-pack completion requires JGit OK for every command"));
        }
        for (AcceptedReceivePackCompletion.CommandResult result : completion.commandResults()) {
            String postObjectId = completion.resultingRefs().get(result.refName());
            if (!result.newObjectId().equals(postObjectId)) {
                return Mono.error(new IllegalStateException(
                        "Accepted receive-pack completion does not contain the exact post-state"));
            }
        }
        return audits.recordAcceptedCompletion(completion);
    }

    /** Persists typed terminal stale evidence after JGit has recorded its lock failure. */
    public Mono<Void> rejectStaleExpectedOld(RejectedStaleExpectedOld rejection) {
        Objects.requireNonNull(rejection, "rejection");
        return audits.recordRejectedStaleExpectedOld(rejection);
    }

    private Mono<GovernedReceivePackAdmission> persistAcceptedIntent(
            BeginGovernedReceivePackCommand command,
            Context context) {
        List<PolicyEvaluation> evaluations = command.commands().stream()
                .map(refCommand -> evaluate(context.policy(), refCommand))
                .toList();
        if (evaluations.stream().anyMatch(value -> value.decision() != Decision.ALLOW)) {
            List<RawReceivePackDenialAudit> denials = evaluations.stream()
                    .map(value -> policyDenialAudit(command, context.binding(), value))
                    .toList();
            return policyDenials.recordDeniedCommandSet(denials)
                    .then(Mono.error(new SecurityException(
                            "The exact current profile does not allow the complete receive-pack command set")));
        }
        List<AuthorizedCommand> authorizations = evaluations.stream()
                .map(value -> new AuthorizedCommand(
                        value.command(),
                        value.decision(),
                        value.diagnosticCode(),
                        value.diagnosticMessage()))
                .toList();
        String attemptId = UUID.randomUUID().toString();
        AcceptedReceivePackIntent intent = new AcceptedReceivePackIntent(
                attemptId,
                command.repositoryId(),
                command.actorId(),
                command.principalId(),
                command.acceptedPermission(),
                command.acceptedWriteState(),
                context.binding().revision(),
                context.binding().family(),
                context.binding().version(),
                context.binding().semanticHash(),
                command.invocationKind(),
                authorizations);
        return audits.recordAcceptedIntent(intent).thenReturn(new GovernedReceivePackAdmission(
                attemptId,
                command.repositoryId(),
                context.binding().revision(),
                context.binding().family(),
                context.binding().version(),
                context.binding().semanticHash(),
                command.commands()));
    }

    private static CurrentPushRepositoryAuthority requireCurrentAuthority(
            BeginGovernedReceivePackCommand command,
            CurrentPushRepositoryAuthority current) {
        if (!current.principalId().equals(command.principalId())
                || !current.repositoryId().equals(command.repositoryId())
                || !current.permission().equals(command.acceptedPermission())
                || !current.writeState().equals(command.acceptedWriteState())
                || !current.permitsPush()) {
            throw new SecurityException(
                    "Current repository push permission or governance writability is unavailable");
        }
        return current;
    }

    private Mono<Context> exactContext(
            BeginGovernedReceivePackCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.acceptedBindingRevision()
                || !binding.family().equals(command.acceptedProfileFamily())
                || !binding.version().equals(command.acceptedProfileVersion())
                || !binding.semanticHash().equals(command.acceptedSemanticHash())) {
            throw new IllegalStateException(
                    "Current binding does not match the exact accepted revision and profile identity");
        }
        if (!profile.family().equals(binding.family())
                || !profile.version().equals(binding.version())
                || !profile.semanticHash().equals(binding.semanticHash())
                || profile.sourceYaml().isBlank()
                || !PublishedProfileVersion.CURRENT_STORAGE_SCHEMA.equals(profile.storageSchema())
                || !PublishedProfileVersion.CURRENT_COMPILER_VERSION.equals(profile.compilerVersion())) {
            throw new IllegalStateException(
                    "Current binding and exact immutable published profile are inconsistent");
        }
        return profileValidator.validate(profile.sourceYaml()).flatMap(validation -> switch (validation) {
            case PolicyYamlValidation.Rejected ignored -> Mono.error(new IllegalStateException(
                    "Exact immutable published profile source failed validation"));
            case PolicyYamlValidation.Passed passed -> {
                ValidatedPolicyProfile validated = passed.profile();
                CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(
                        profile.normalizedSemanticFields());
                if (!validated.family().equals(profile.family())
                        || !validated.version().equals(profile.version())
                        || !validated.normalizedSemanticFields().equals(profile.normalizedSemanticFields())
                        || !validated.compiledPolicy().snapshot().semanticHash()
                                .equals(profile.semanticHash())
                        || !policy.snapshot().semanticHash().equals(profile.semanticHash())) {
                    yield Mono.error(new IllegalStateException(
                            "Exact immutable published profile integrity verification failed"));
                }
                yield Mono.just(new Context(binding, policy));
            }
        });
    }

    private static RawReceivePackDenialAudit policyDenialAudit(
            BeginGovernedReceivePackCommand command,
            RepositoryProfileBinding binding,
            PolicyEvaluation evaluation) {
        return new RawReceivePackDenialAudit(
                command.repositoryId(),
                command.actorId(),
                command.principalId(),
                command.invocationKind(),
                binding.family(),
                binding.version(),
                binding.semanticHash(),
                binding.revision(),
                evaluation.command().refName(),
                evaluation.command().oldObjectId(),
                evaluation.command().newObjectId(),
                evaluation.decision(),
                evaluation.diagnosticCode(),
                evaluation.diagnosticMessage());
    }

    private static PolicyEvaluation evaluate(
            CompiledPolicy policy,
            RawReceivePackRefCommand command) {
        String branch = command.refName().startsWith(HEADS_PREFIX)
                ? command.refName().substring(HEADS_PREFIX.length())
                : command.refName();
        var evaluation = policy.evaluate(new InputFacts(branch, Optional.empty()));
        var diagnostic = evaluation.diagnostics().getFirst();
        return new PolicyEvaluation(
                command,
                evaluation.decision(),
                diagnostic.code(),
                diagnostic.message());
    }

    private record PolicyEvaluation(
            RawReceivePackRefCommand command,
            Decision decision,
            String diagnosticCode,
            String diagnosticMessage) {
    }

    private record Context(
            RepositoryProfileBinding binding,
            CompiledPolicy policy) {
    }
}
