package works.magrathea.git.namespace.catalog.application;

import java.util.Set;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/**
 * Application-level authorization ACL for the namespace-catalog group REST slice.
 *
 * <p>Capabilities are opaque string tokens (e.g. {@code CREATE_ROOT_GROUP},
 * {@code READ_GROUP}, {@code LIST_GROUPS}) and are resolved against the stable
 * {@link GroupId} being requested, so read authorization is per-group and never
 * derived from a browser-held path, prior page, or previously emitted link.</p>
 *
 * <p>Implementations delegate to existing authorization/ACL ports and must not
 * contain domain decisions or policy logic. The {@link GroupCatalogService}
 * application orchestrator resolves this ACL and enforces capabilities before any
 * projection or command; the thin REST adapter performs no authorization policy.</p>
 */
@FunctionalInterface
public interface GroupCatalogAuthorizationPort {

    /**
     * Resolve the set of REST capabilities for the given principal in the context
     * of the given group.
     *
     * @param principalId the immutable principal identifier
     * @param groupId     the stable group context, or {@code null} for the
     *                    installation-root scope (e.g. root-group listing/creation)
     * @return a {@code Mono} emitting the allowed capability set
     */
    Mono<Set<String>> resolveCurrentPrincipalCapabilities(
            String principalId, GroupId groupId);
}
