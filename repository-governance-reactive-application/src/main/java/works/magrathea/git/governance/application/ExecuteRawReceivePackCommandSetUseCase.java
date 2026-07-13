package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.application.RawReceivePackCommandSetReceipt.CommandDecision;
import works.magrathea.git.governance.repository.application.ExecutePolicyAllowedRawReceivePackMutationPort;
import works.magrathea.git.governance.repository.application.PersistRawReceivePackDenialAuditPort;
import works.magrathea.git.governance.repository.application.PolicyAllowedRawReceivePackCommandSet;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RawReceivePackDenialAudit;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;

/**
 * REQ-GOV-012 policy execution boundary for one complete raw receive-pack command set.
 * It resolves current authoritative policy material at execution time, evaluates every command,
 * durably audits a denial, and delegates only an entirely allowed expected-old-ID command set.
 */
public final class ExecuteRawReceivePackCommandSetUseCase {

    private static final String HEADS_PREFIX = "refs/heads/";

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final PersistRawReceivePackDenialAuditPort denialAudits;
    private final ExecutePolicyAllowedRawReceivePackMutationPort mutations;

    public ExecuteRawReceivePackCommandSetUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            PersistRawReceivePackDenialAuditPort denialAudits,
            ExecutePolicyAllowedRawReceivePackMutationPort mutations) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.denialAudits = Objects.requireNonNull(denialAudits, "denialAudits");
        this.mutations = Objects.requireNonNull(mutations, "mutations");
    }

    /** Resolves, pins, evaluates, audits if denied, and only then conditionally mutates refs. */
    public Mono<RawReceivePackCommandSetReceipt> execute(
            ExecuteRawReceivePackCommandSetCommand command) {
        Objects.requireNonNull(command, "command");
        if (command.invocationKind() != RawReceivePackInvocationKind.RAW_RECEIVE_PACK) {
            return Mono.error(new IllegalArgumentException("Invocation must be RAW_RECEIVE_PACK"));
        }
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> exactContext(command, binding, profile)))
                .flatMap(context -> evaluateCompleteSet(command, context));
    }

    private Mono<RawReceivePackCommandSetReceipt> evaluateCompleteSet(
            ExecuteRawReceivePackCommandSetCommand command,
            Context context) {
        List<CommandDecision> decisions = command.commands().stream()
                .map(refCommand -> evaluate(context.policy(), refCommand))
                .toList();
        boolean entirelyAllowed = decisions.stream()
                .allMatch(decision -> decision.decision() == Decision.ALLOW);
        if (!entirelyAllowed) {
            List<RawReceivePackDenialAudit> audits = decisions.stream()
                    .map(decision -> audit(command, context.binding(), decision))
                    .toList();
            return denialAudits.recordDeniedCommandSet(audits)
                    .thenReturn(receipt(context.binding(), Decision.DENY, decisions, Map.of()));
        }
        var allowed = new PolicyAllowedRawReceivePackCommandSet(
                command.repositoryId(), command.commands());
        return mutations.execute(allowed)
                .map(refs -> receipt(context.binding(), Decision.ALLOW, decisions, refs));
    }

    private static Context exactContext(
            ExecuteRawReceivePackCommandSetCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.acceptedBindingRevision()
                || !binding.semanticHash().equals(command.acceptedSemanticHash())) {
            throw new IllegalStateException(
                    "Raw receive-pack command set does not match the current accepted binding revision and hash");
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
        return new Context(binding, policy);
    }

    private static CommandDecision evaluate(CompiledPolicy policy, RawReceivePackRefCommand command) {
        String branch = command.refName().startsWith(HEADS_PREFIX)
                ? command.refName().substring(HEADS_PREFIX.length())
                : command.refName();
        var evaluation = policy.evaluate(new InputFacts(branch, Optional.empty()));
        var diagnostic = evaluation.diagnostics().getFirst();
        return new CommandDecision(
                command.refName(), command.oldObjectId(), command.newObjectId(), evaluation.decision(),
                diagnostic.code(), diagnostic.message());
    }

    private static RawReceivePackDenialAudit audit(
            ExecuteRawReceivePackCommandSetCommand command,
            RepositoryProfileBinding binding,
            CommandDecision decision) {
        return new RawReceivePackDenialAudit(
                command.repositoryId(), command.actorId(), command.principalId(), command.invocationKind(),
                binding.family(), binding.version(), binding.semanticHash(), binding.revision(),
                decision.refName(), decision.oldObjectId(), decision.newObjectId(), decision.decision(),
                decision.diagnosticCode(), decision.diagnosticMessage());
    }

    private static RawReceivePackCommandSetReceipt receipt(
            RepositoryProfileBinding binding,
            Decision commandSetDecision,
            List<CommandDecision> decisions,
            Map<String, String> resultingRefs) {
        return new RawReceivePackCommandSetReceipt(
                binding.repositoryId(), binding.revision(), binding.family(), binding.version(),
                binding.semanticHash(), commandSetDecision, decisions, resultingRefs);
    }

    private record Context(RepositoryProfileBinding binding, CompiledPolicy policy) { }
}
