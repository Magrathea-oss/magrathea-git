package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Current catalog-detail ACL and projection boundary for stable-ID reference discovery.
 *
 * <p>The Git application supplies only the authenticated principal and requested stable UUID.
 * An implementation emits one immutable {@link RepositoryContext} only after the current catalog
 * detail ACL admits that pair. Empty represents a concealed absent or denied repository; other
 * failures remain errors. {@code canonicalPath} crosses this boundary only as a response
 * projection; no parent identity, capability, grant, or decision provenance crosses it.
 * {@code canonicalPath} is never an authorization input or hosted-storage identity.</p>
 */
@FunctionalInterface
public interface StableRepositoryRefDiscoveryContextPort {

    Mono<RepositoryContext> resolveAuthorizedContext(
            String principalId, UUID repositoryId);

    /** Stable identity and response-only canonical-path projection admitted by the catalog ACL. */
    record RepositoryContext(UUID repositoryId, String canonicalPath) {
        public RepositoryContext {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(canonicalPath, "canonicalPath");
            if (canonicalPath.isBlank()) {
                throw new IllegalArgumentException("canonicalPath must not be blank");
            }
        }
    }
}
