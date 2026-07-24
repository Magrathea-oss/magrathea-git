package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Reads current hosted-Git tag signing state: available providers and their
 * pinned identity, version, and immutable trust input. No network or mutable trust lookup.
 */
@FunctionalInterface
public interface InspectCurrentTagSigningGitStatePort {

    Mono<Snapshot> inspect(String repositoryId);

    record Snapshot(
            String repositoryId,
            boolean providerAvailable,
            String providerId,
            String providerVersion,
            String immutableTrustInput,
            java.util.List<String> trustVersions) {
        public Snapshot {
            requireText(repositoryId, "repositoryId");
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
