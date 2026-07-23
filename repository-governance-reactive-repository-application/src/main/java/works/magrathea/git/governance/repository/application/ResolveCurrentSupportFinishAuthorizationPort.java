package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves current typed-lifecycle authorization for a principal to finish a support lifecycle. */
@FunctionalInterface
public interface ResolveCurrentSupportFinishAuthorizationPort {
    Mono<Boolean> isAuthorized(String repositoryId, String principalId);
}
