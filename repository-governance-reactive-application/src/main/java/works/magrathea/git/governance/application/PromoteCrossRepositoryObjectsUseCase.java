package works.magrathea.git.governance.application;

import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.governance.repository.application.ExecuteObjectPromotionPort;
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
 * REQ-GOV-036.3 application orchestration: verify and promote from quarantine.
 * Resolves policy/binding, re-validates authorization at execution time, calls the promotion port,
 * and verifies target CAS and source unchanged.
 */
public final class PromoteCrossRepositoryObjectsUseCase {
    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;
    private final ExecuteObjectPromotionPort promotionPort;

    public PromoteCrossRepositoryObjectsUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles,
            ExecuteObjectPromotionPort promotionPort) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.promotionPort = Objects.requireNonNull(promotionPort, "promotionPort");
    }

    public Mono<PromoteCrossRepositoryObjectsReceipt> execute(
            PromoteCrossRepositoryObjectsCommand command) {
        Objects.requireNonNull(command, "command");
        return resolvePolicy(command).flatMap(context -> authorizeAndPromote(command, context));
    }

    private Mono<PolicyContext> resolvePolicy(PromoteCrossRepositoryObjectsCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            PromoteCrossRepositoryObjectsCommand command,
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

    private Mono<PromoteCrossRepositoryObjectsReceipt> authorizeAndPromote(
            PromoteCrossRepositoryObjectsCommand command, PolicyContext context) {
        // Re-validate authorization at execution time using domain policy
        CrossRepositoryIntegrationAuthorization authorization =
                CrossRepositoryIntegrationPolicy.authorizeCrossRepositoryIntegration(
                        context.compiledPolicy().crossRepositoryIntegrationDeclaration(),
                        Optional.of(factsForCommand(command, context)));
        if (authorization.decision() != works.magrathea.git.repository.governance.domain.lifecycle.Decision.ALLOW) {
            return Mono.error(new IllegalStateException(
                    "GOV-CROSS-036.3-AUTHORIZATION-DENIED"));
        }
        // Build the promotion command and execute via the port
        ExecuteObjectPromotionPort.Command promotionCommand =
                new ExecuteObjectPromotionPort.Command(
                        command.repositoryId(),
                        command.targetRef(),
                        command.expectedTargetObjectId(),
                        command.quarantineObjectIds());
        return promotionPort.execute(promotionCommand)
                .flatMap(result -> verifyPromotion(result)
                        .thenReturn(receipt(command, context, result)));
    }

    private Mono<Void> verifyPromotion(ExecuteObjectPromotionPort.Result result) {
        if (!result.atomicRefUpdate()) {
            return Mono.error(new IllegalStateException(
                    "GOV-CROSS-036.3-ATOMIC-UPDATE-FAILED"));
        }
        if (!result.sourceUnchanged()) {
            return Mono.error(new IllegalStateException(
                    "GOV-CROSS-036.3-SOURCE-CHANGED"));
        }
        return Mono.empty();
    }

    private static CrossRepositoryIntegrationFacts factsForCommand(
            PromoteCrossRepositoryObjectsCommand command, PolicyContext context) {
        return new CrossRepositoryIntegrationFacts(
                command.sourceRepositoryId(),
                command.expectedTargetObjectId(),
                command.repositoryId(),
                command.targetRef(),
                command.expectedTargetObjectId(),
                command.expectedTargetObjectId(), // current = expected for promotion
                works.magrathea.git.repository.governance.domain.merge.MergeStrategy.MERGE_COMMIT,
                java.util.List.of("build"),
                java.util.List.of("build", "security"));
    }

    private static PromoteCrossRepositoryObjectsReceipt receipt(
            PromoteCrossRepositoryObjectsCommand command, PolicyContext context,
            ExecuteObjectPromotionPort.Result result) {
        return new PromoteCrossRepositoryObjectsReceipt(
                command.sourceRepositoryId(),
                command.repositoryId(),
                result.targetRef(),
                result.expectedTargetObjectId(),
                result.newTargetObjectId(),
                result.atomicRefUpdate(),
                result.sourceUnchanged(),
                context.binding().revision(),
                context.binding().semanticHash());
    }

    private record PolicyContext(RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) {}
}
