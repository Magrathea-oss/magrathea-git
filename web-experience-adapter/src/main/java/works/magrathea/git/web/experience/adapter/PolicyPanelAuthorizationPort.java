package works.magrathea.git.web.experience.adapter;

import reactor.core.publisher.Mono;

/**
 * Resolves whether a principal may view or preview policy information for a repository.
 *
 * <p>Returns {@code true} if the principal has permission to access the Policy panel
 * for the identified repository. Implementations delegate to existing domain
 * authorization ports and must not contain domain decisions or policy logic.</p>
 *
 * <p>Adapters follow {@code extract -> delegate -> response}: this port extracts
 * the principal identity and repository path, delegates to the authorization
 * authority, and returns the admission decision.</p>
 *
 * <p><b>Status: no production implementation.</b> No {@code src/main} class implements this port, and
 * {@code PolicyPanelHandler} is not composed in the v0.1 runtime (ADR-0017 keeps governance out of the
 * first release). Acceptance glue supplies a permissive lambda, so the panel authorization behavior below
 * is validated only in-process. R-104 tracks the real authorization ACL that composition requires. This port answers
 * "may this principal act on this repository"; request-level authentication is not this port's concern, because
 * security is a filter in front of the feature and the feature must keep working when that filter is absent.
 * R-105 records the composition coupling that currently prevents the two from being separated.</p>
 */
@FunctionalInterface
public interface PolicyPanelAuthorizationPort {

    /**
     * Determine whether the given principal may preview policy for a repository.
     *
     * @param principalId    the immutable principal identifier
     * @param canonicalPath  the canonical repository path (e.g. "engineering/platform/road-runner")
     * @return a {@code Mono} emitting {@code true} if authorized, {@code false} otherwise
     */
    Mono<Boolean> mayPreviewPolicy(String principalId, String canonicalPath);
}
