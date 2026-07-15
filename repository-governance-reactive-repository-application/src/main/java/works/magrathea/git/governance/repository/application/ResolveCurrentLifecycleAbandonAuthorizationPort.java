package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Reloads current authority for one stable repository and typed abandonment operation. */
@FunctionalInterface
public interface ResolveCurrentLifecycleAbandonAuthorizationPort {
    Mono<Boolean> isAuthorized(String repositoryId, String principalId, String operation);
}
