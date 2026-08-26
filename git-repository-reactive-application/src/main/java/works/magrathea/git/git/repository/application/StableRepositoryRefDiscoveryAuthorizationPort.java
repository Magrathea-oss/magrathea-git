package works.magrathea.git.git.repository.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Current-read authorization boundary for stable-ID repository reference discovery.
 *
 * <p>The application protocol accepts only the authenticated principal and stable repository UUID.
 * A namespace route, parent identity, permission token, hosted-storage path, or previously
 * advertised link cannot cross this boundary. Implementations emit one current {@link Decision};
 * infrastructure failures remain errors.</p>
 */
@FunctionalInterface
public interface StableRepositoryRefDiscoveryAuthorizationPort {

    Mono<Decision> authorize(String principalId, UUID repositoryId);

    sealed interface Decision permits Allowed, Denied {
    }

    record Allowed() implements Decision {
    }

    record Denied() implements Decision {
    }
}
