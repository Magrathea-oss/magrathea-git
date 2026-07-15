package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves current actor authorization for the typed finish-release mutation. */
@FunctionalInterface
public interface ResolveCurrentReleaseFinishAuthorizationPort {
    Mono<Boolean> isAuthorized(String repositoryId, String principalId);
}
