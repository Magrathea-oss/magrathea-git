package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Resolves a canonical repository route and evaluates current {@code REPOSITORY_READ} permission.
 *
 * <p>An allowed decision contains only the stable repository UUID used by hosted Git. A denied or
 * unresolved route must produce {@link Denied}; it must never be replaced with a storage probe.</p>
 */
@FunctionalInterface
public interface RepositoryReadAuthorizationPort {

    Mono<Decision> authorize(String principalId, String canonicalRoute);

    sealed interface Decision permits Allowed, Denied {
    }

    record Allowed(UUID repositoryId) implements Decision {
        public Allowed {
            Objects.requireNonNull(repositoryId, "repositoryId");
        }
    }

    record Denied() implements Decision {
    }
}
