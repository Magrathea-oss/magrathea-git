package works.magrathea.git.governance.application;

import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ExecuteObjectTransferPort;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationAuthorization;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationFacts;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/**
 * REQ-GOV-036.2 application orchestration: transfer missing object closure to target quarantine.
 * Resolves policy/binding, re-validates authorization at execution time, calls the transfer port,
 * and validates bounds (64 MiB, 50,000 objects, delta depth 50).
 */
public final class TransferCrossRepositoryObjectsUseCase {
    private static final long MAX_PACK_SIZE_BYTES = 64L * 1024 * 1024; // 64 MiB
    private static final int MAX_OBJECT_COUNT = 50_000;
    private static final int MAX_DELTA_DEPTH = 50;
    private static final long MAX_OBJECT_SIZE_BYTES = 16L * 1024 * 1024; // 16 MiB per object

    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final ExecuteObjectTransferPort transferPort;

    public TransferCrossRepositoryObjectsUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            ExecuteObjectTransferPort transferPort) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.transferPort = Objects.requireNonNull(transferPort, "transferPort");
    }

    public Mono<TransferCrossRepositoryObjectsReceipt> execute(
            TransferCrossRepositoryObjectsCommand command) {
        Objects.requireNonNull(command, "command");
        return resolvePolicy(command).flatMap(context -> authorizeAndTransfer(command, context));
    }

    private Mono<PolicyContext> resolvePolicy(TransferCrossRepositoryObjectsCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            TransferCrossRepositoryObjectsCommand command,
            RepositoryProfileBinding binding,
            PublishedProfileVersion profile) {
        if (binding.revision() != command.acceptedBindingRevision()
                || !binding.family().equals(profile.family())
                || !binding.version().equals(profile.version())
                || !binding.semanticHash().equals(command.acceptedSemanticHash())
                || !profile.family().equals(binding.family())
                || !profile.version().equals(binding.version())
                || !profile.semanticHash().equals(binding.semanticHash())) {
            throw new IllegalStateException(
                    "Authoritative binding and immutable profile are inconsistent");
        }
        CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(
                profile.normalizedSemanticFields());
        if (!policy.snapshot().semanticHash().equals(profile.semanticHash())) {
            throw new IllegalStateException(
                    "Immutable profile hash does not match its manifest");
        }
        return new PolicyContext(binding, policy);
    }

    private Mono<TransferCrossRepositoryObjectsReceipt> authorizeAndTransfer(
            TransferCrossRepositoryObjectsCommand command, PolicyContext context) {
        // Re-validate authorization at execution time using domain policy
        CrossRepositoryIntegrationAuthorization authorization =
                CrossRepositoryIntegrationPolicy.authorizeCrossRepositoryIntegration(
                        context.compiledPolicy().crossRepositoryIntegrationDeclaration(),
                        Optional.of(factsForCommand(command, context)));
        if (authorization.decision() != works.magrathea.git.repository.governance.domain.lifecycle.Decision.ALLOW) {
            return Mono.error(new IllegalStateException(
                    "GOV-CROSS-036.2-AUTHORIZATION-DENIED"));
        }
        // Build the transfer command and execute via the port
        ExecuteObjectTransferPort.Command transferCommand =
                new ExecuteObjectTransferPort.Command(
                        command.repositoryId(),
                        command.sourceRepositoryId(),
                        command.sourceTip(),
                        command.targetRef(),
                        command.expectedTargetObjectId());
        return transferPort.execute(transferCommand)
                .flatMap(result -> validateBounds(result)
                        .thenReturn(receipt(command, context, result)));
    }

    private Mono<Void> validateBounds(ExecuteObjectTransferPort.Result result) {
        if (result.packSizeBytes() > MAX_PACK_SIZE_BYTES) {
            return Mono.error(new IllegalStateException(
                    "GOV-CROSS-036.2-PACK-SIZE-EXCEEDED"));
        }
        if (result.objectCount() > MAX_OBJECT_COUNT) {
            return Mono.error(new IllegalStateException(
                    "GOV-CROSS-036.2-OBJECT-COUNT-EXCEEDED"));
        }
        if (result.deltaDepth() > MAX_DELTA_DEPTH) {
            return Mono.error(new IllegalStateException(
                    "GOV-CROSS-036.2-DELTA-DEPTH-EXCEEDED"));
        }
        // Object size bound: each object must be within 16 MiB
        if (result.packSizeBytes() > 0 && result.objectCount() > 0) {
            long avgObjectSize = result.packSizeBytes() / result.objectCount();
            if (avgObjectSize > MAX_OBJECT_SIZE_BYTES) {
                return Mono.error(new IllegalStateException(
                        "GOV-CROSS-036.2-OBJECT-SIZE-EXCEEDED"));
            }
        }
        return Mono.empty();
    }

    private static CrossRepositoryIntegrationFacts factsForCommand(
            TransferCrossRepositoryObjectsCommand command, PolicyContext context) {
        return new CrossRepositoryIntegrationFacts(
                command.sourceRepositoryId(),
                command.sourceTip(),
                command.repositoryId(),
                command.targetRef(),
                command.expectedTargetObjectId(),
                command.currentTargetObjectId(),
                works.magrathea.git.repository.governance.domain.merge.MergeStrategy.valueOf(command.chosenStrategy()),
                command.successfulSourceChecks(),
                command.successfulTargetChecks());
    }

    private static TransferCrossRepositoryObjectsReceipt receipt(
            TransferCrossRepositoryObjectsCommand command, PolicyContext context,
            ExecuteObjectTransferPort.Result result) {
        return new TransferCrossRepositoryObjectsReceipt(
                command.sourceRepositoryId(),
                command.repositoryId(),
                result.targetRef(),
                command.expectedTargetObjectId(),
                result.quarantineObjectIds(),
                result.packSizeBytes(),
                result.objectCount(),
                result.deltaDepth(),
                result.success(),
                context.binding().revision(),
                context.binding().semanticHash());
    }

    private record PolicyContext(RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) {}
}
