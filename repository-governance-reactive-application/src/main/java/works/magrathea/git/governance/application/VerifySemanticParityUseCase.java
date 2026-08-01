package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.parity.PublicPrimitive;
import works.magrathea.git.repository.governance.domain.parity.SemanticEquivalenceVerifier;
import works.magrathea.git.repository.governance.domain.parity.SemanticParityResult;
import works.magrathea.git.governance.repository.application.ResolvePublishedProfileVersionPort;

/**
 * Application use case for REQ-GOV-037: verifies that a custom profile
 * produces byte-identical semantic results for a given public governance
 * primitive when compared against the bundled profile.
 */
public final class VerifySemanticParityUseCase {

    private final ResolvePublishedProfileVersionPort profiles;
    private final SemanticEquivalenceVerifier verifier;

    public VerifySemanticParityUseCase(
            ResolvePublishedProfileVersionPort profiles,
            SemanticEquivalenceVerifier verifier) {
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.verifier = Objects.requireNonNull(verifier, "verifier");
    }

    public Mono<VerifySemanticParityReceipt> execute(VerifySemanticParityCommand command) {
        Objects.requireNonNull(command, "command");
        return resolveBundledProfile(command)
                .flatMap(bundledCtx -> resolveCustomProfile(command)
                        .flatMap(customCtx -> verify(bundledCtx, customCtx, command)));
    }

    private Mono<ProfileWithHash> resolveBundledProfile(VerifySemanticParityCommand command) {
        return profiles.resolve(command.bundledFamily(), command.bundledVersion())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Bundled profile " + command.bundledFamily()
                                + "/" + command.bundledVersion() + " is unavailable")))
                .map(profile -> {
                    CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(
                            profile.normalizedSemanticFields());
                    return new ProfileWithHash(policy, profile.semanticHash());
                });
    }

    private Mono<ProfileWithHash> resolveCustomProfile(VerifySemanticParityCommand command) {
        return profiles.resolve(command.customFamily(), command.customVersion())
                .switchIfEmpty(Mono.error(new IllegalStateException(
                        "Custom profile " + command.customFamily()
                                + "/" + command.customVersion() + " is unavailable")))
                .map(profile -> {
                    CompiledPolicy policy = CompiledPolicyPersistenceFields.decode(
                            profile.normalizedSemanticFields());
                    return new ProfileWithHash(policy, profile.semanticHash());
                });
    }

    private Mono<VerifySemanticParityReceipt> verify(
            ProfileWithHash bundled,
            ProfileWithHash custom,
            VerifySemanticParityCommand command) {
        PublicPrimitive primitive = resolvePrimitive(command.primitiveId());
        SemanticParityResult result = verifier.verify(
                bundled.policy, custom.policy, primitive);
        return Mono.just(new VerifySemanticParityReceipt(
                result.passed(),
                result.diffs(),
                bundled.semanticHash,
                custom.semanticHash));
    }

    private static PublicPrimitive resolvePrimitive(String primitiveId) {
        Objects.requireNonNull(primitiveId, "primitiveId");
        return switch (primitiveId) {
            case "lifecycle-start" ->
                    new PublicPrimitive.LIFECYCLE_START("magrathea:git-flow", "1.0.0");
            case "fixed-delete-abandonment" ->
                    new PublicPrimitive.FIXED_DELETE_ABANDONMENT("magrathea:git-flow", "1.0.0");
            case "cross-repository-integration" ->
                    new PublicPrimitive.CROSS_REPOSITORY_INTEGRATION("magrathea:git-flow", "1.0.0");
            default -> throw new IllegalArgumentException(
                    "Unknown public primitive ID: " + primitiveId);
        };
    }

    private record ProfileWithHash(CompiledPolicy policy, String semanticHash) {
        ProfileWithHash {
            Objects.requireNonNull(policy, "policy");
            Objects.requireNonNull(semanticHash, "semanticHash");
        }
    }
}
