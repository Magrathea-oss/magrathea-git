package works.magrathea.git.web.experience.adapter;

import java.util.Set;
import reactor.core.publisher.Mono;

/**
 * Resolves the current principal's REST API capabilities.
 *
 * <p>Returns the set of capabilities the authenticated principal may
 * presently attempt through the REST API. Capabilities are opaque string
 * tokens such as {@code LIST_REPOSITORIES}, {@code ADMINISTER_INSTALLATION},
 * {@code CREATE_REPOSITORY}, etc.</p>
 *
 * <p>Implementations delegate to existing domain authorization ports and
 * must not contain domain decisions or policy logic.</p>
 */
@FunctionalInterface
public interface RestApiAuthorizationPort {

    /**
     * Resolve the set of REST API capabilities for the given principal.
     *
     * @param principalId the immutable principal identifier
     * @return a {@code Mono} emitting the set of allowed capabilities;
     *         an empty set indicates no REST API capabilities
     */
    Mono<Set<String>> resolveCurrentPrincipalCapabilities(String principalId);
}
