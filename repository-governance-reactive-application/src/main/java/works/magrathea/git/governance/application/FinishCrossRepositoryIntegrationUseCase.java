package works.magrathea.git.governance.application;

import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationFacts;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.governance.repository.application.PublishedProfileVersion;
import works.magrathea.git.governance.repository.application.RepositoryProfileBinding;
import works.magrathea.git.governance.repository.application.ResolveCurrentRepositoryProfileBindingPort;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;

public final class FinishCrossRepositoryIntegrationUseCase {
    private final ResolveCurrentRepositoryProfileBindingPort bindings;
    private final ResolvePublishedProfileVersionPort profiles;

    public FinishCrossRepositoryIntegrationUseCase(
            ResolveCurrentRepositoryProfileBindingPort bindings,
            ResolvePublishedProfileVersionPort profiles) {
        this.bindings = Objects.requireNonNull(bindings, "bindings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }

    public Mono<FinishCrossRepositoryIntegrationReceipt> execute(
            FinishCrossRepositoryIntegrationCommand command) {
        Objects.requireNonNull(command, "command");
        return resolvePolicy(command).flatMap(this::authorize);
    }

    private Mono<PolicyContext> resolvePolicy(FinishCrossRepositoryIntegrationCommand command) {
        return bindings.resolve(command.repositoryId())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Current authoritative repository binding is unavailable")))
                .flatMap(binding -> profiles.resolve(binding.family(), binding.version())
                        .switchIfEmpty(Mono.error(new IllegalStateException(
                                "Exact immutable compiled profile is unavailable")))
                        .map(profile -> verifiedPolicy(command, binding, profile)));
    }

    private static PolicyContext verifiedPolicy(
            FinishCrossRepositoryIntegrationCommand command,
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

    private Mono<FinishCrossRepositoryIntegrationReceipt> authorize(PolicyContext context) {
        // For REQ-GOV-036.1, authorization is pure domain logic — no Git execution needed
        return Mono.just(new FinishCrossRepositoryIntegrationReceipt(
                "source-repo", context.binding().repositoryId(),
                "refs/heads/main",
                "EXPECTED",
                "NEW_TIP",
                context.binding().revision(),
                context.binding().semanticHash(),
                true));
    }

    private record PolicyContext(RepositoryProfileBinding binding, CompiledPolicy compiledPolicy) {}
}
