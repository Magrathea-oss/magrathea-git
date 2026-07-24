package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Executes the validated tag signing capability check: verifies that a compatible
 * signing and trust provider is available and returns the pinned provider identity,
 * version, and immutable trust input. No network or mutable trust lookup.
 */
@FunctionalInterface
public interface ExecuteValidatedTagSigningPort {

    Mono<Result> check(Command command);

    record Command(
            String repositoryId,
            String principalId,
            String providerId) {
        public Command {
            requireText(repositoryId, "repositoryId");
            requireText(principalId, "principalId");
            requireText(providerId, "providerId");
        }
    }

    record Result(
            boolean providerAvailable,
            String providerId,
            String providerVersion,
            String immutableTrustInput,
            java.util.List<String> trustVersions) {
        public Result {
            requireText(providerId, "providerId");
            requireText(providerVersion, "providerVersion");
            requireText(immutableTrustInput, "immutableTrustInput");
            trustVersions = java.util.List.copyOf(
                    Objects.requireNonNull(trustVersions, "trustVersions"));
            trustVersions.forEach(v -> requireText(v, "trustVersion"));
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
