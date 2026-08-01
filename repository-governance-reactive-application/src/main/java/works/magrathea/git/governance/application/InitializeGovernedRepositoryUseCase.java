package works.magrathea.git.governance.application;

import java.util.Map;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.BootstrapProvenance;
import works.magrathea.git.governance.repository.application.BootstrapProvenance.Outcome;
import works.magrathea.git.governance.repository.application.BootstrapProvenancePort;
import works.magrathea.git.governance.repository.application.HostedRepositoryBootstrapPort;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CandidateBootstrapRefSnapshot;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapConformance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapViolation;

/**
 * Executes the active profile's compiled bootstrap declaration after storage-capability preflight,
 * then activates writes only after Git conformance and durable provenance are verified.
 * This generic orchestration supports REQ-GOV-008 through REQ-GOV-011 without profile-family dispatch.
 */
public final class InitializeGovernedRepositoryUseCase {

    private final BootstrapAuthorizationPort authorization;
    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final HostedRepositoryBootstrapPort hostedRepository;
    private final BootstrapProvenancePort provenance;

    public InitializeGovernedRepositoryUseCase(
            BootstrapAuthorizationPort authorization,
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            HostedRepositoryBootstrapPort hostedRepository,
            BootstrapProvenancePort provenance) {
        this.authorization = Objects.requireNonNull(authorization, "authorization");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.hostedRepository = Objects.requireNonNull(hostedRepository, "hostedRepository");
        this.provenance = Objects.requireNonNull(provenance, "provenance");
    }

    public Mono<RepositoryBootstrapReceipt> initialize(InitializeGovernedRepositoryCommand command) {
        Objects.requireNonNull(command, "command");
        if (!authorization.mayInitialize(command.actorId(), command.repositoryId())) {
            return Mono.error(new SecurityException("Repository bootstrap is not authorized"));
        }
        return bindings.resolve(command.repositoryId())
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .map(profile -> new Context(binding,
                                CompiledPolicyPersistenceFields.decode(profile.normalizedSemanticFields()))))
                .map(context -> requireExactContext(command, context))
                .flatMap(context -> provenance.find(command.repositoryId(), command.idempotencyKey())
                        .flatMap(existing -> replayOrRetry(command, context, existing))
                        .switchIfEmpty(Mono.defer(() -> execute(command, context))));
    }

    private Mono<RepositoryBootstrapReceipt> replayOrRetry(
            InitializeGovernedRepositoryCommand command,
            Context context,
            BootstrapProvenance existing) {
        requireSameRequest(command, existing);
        if (existing.outcome() == Outcome.VERIFIED_WRITABLE) {
            return Mono.just(receipt(existing, true));
        }
        return execute(command, context);
    }

    private Mono<RepositoryBootstrapReceipt> execute(
            InitializeGovernedRepositoryCommand command,
            Context context) {
        BootstrapDeclaration declaration = context.policy().snapshot().bootstrapDeclaration()
                .orElseThrow(() -> new IllegalStateException("Selected policy does not declare bootstrap"));
        return requireStorageCapabilities(command.repositoryId(), declaration)
                .then(provenance.requirePending(command.repositoryId()))
                .then(Mono.defer(() -> hostedRepository.initialize(
                        command.repositoryId(), declaration, command.exactSeedCommitId())))
                .flatMap(candidate -> {
                    var conformance = context.policy().checkBootstrap(candidate);
                    if (!conformance.conforms()) {
                        return Mono.error(new IllegalStateException(
                                "Bootstrap snapshot violates selected policy: " + conformance.violations()));
                    }
                    Map<String, String> refs = candidate.refs().entrySet().stream().collect(
                            java.util.stream.Collectors.toUnmodifiableMap(
                                    Map.Entry::getKey,
                                    entry -> entry.getValue().resultingObjectId()));
                    BootstrapProvenance success = provenance(command, refs, Outcome.VERIFIED_WRITABLE);
                    return provenance.recordVerifiedAndActivate(success).map(saved -> receipt(saved, false));
                })
                .onErrorResume(failure -> provenance.recordFailure(
                                provenance(command, Map.of(), Outcome.FAILED_CLOSED))
                        .then(Mono.error(failure)));
    }

    private Mono<Void> requireStorageCapabilities(
            String repositoryId,
            BootstrapDeclaration declaration) {
        return hostedRepository.capabilities(repositoryId)
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Hosted Git storage did not report bootstrap capabilities")))
                .flatMap(capabilities -> declaration.atomicity() == AtomicityRequirement.REQUIRED
                                && !capabilities.atomicRefTransactions()
                        ? Mono.error(new IllegalStateException(
                                "Hosted Git storage cannot guarantee the required atomic ref transaction"))
                        : Mono.empty());
    }

    private static Context requireExactContext(
            InitializeGovernedRepositoryCommand command,
            Context context) {
        RepositoryProfileBinding binding = context.binding();
        if (binding.revision() != command.bindingRevision()
                || !binding.family().equals(command.profileFamily())
                || !binding.version().equals(command.profileVersion())
                || !binding.semanticHash().equals(command.semanticHash())
                || !context.policy().snapshot().semanticHash().equals(command.semanticHash())) {
            throw new IllegalArgumentException("Bootstrap command does not match the exact active binding");
        }
        return context;
    }

    private static void requireSameRequest(
            InitializeGovernedRepositoryCommand command,
            BootstrapProvenance existing) {
        if (!existing.actorId().equals(command.actorId())
                || existing.bindingRevision() != command.bindingRevision()
                || !existing.profileFamily().equals(command.profileFamily())
                || !existing.profileVersion().equals(command.profileVersion())
                || !existing.semanticHash().equals(command.semanticHash())
                || !existing.seedCommitId().equals(command.exactSeedCommitId())) {
            throw new IllegalStateException("Idempotency key is already bound to another bootstrap request");
        }
    }

    private static BootstrapProvenance provenance(
            InitializeGovernedRepositoryCommand command,
            Map<String, String> refs,
            Outcome outcome) {
        return new BootstrapProvenance(
                command.repositoryId(), command.actorId(), command.bindingRevision(),
                command.profileFamily(), command.profileVersion(), command.semanticHash(),
                command.exactSeedCommitId(), refs, command.idempotencyKey(), outcome);
    }

    private static RepositoryBootstrapReceipt receipt(BootstrapProvenance saved, boolean replay) {
        return new RepositoryBootstrapReceipt(
                saved.repositoryId(), saved.seedCommitId(), saved.resultingRefs(), true, replay);
    }

    private record Context(RepositoryProfileBinding binding, CompiledPolicy policy) { }
}
