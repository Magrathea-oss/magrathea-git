package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Reloads current authority for one stable repository identity and typed operation. */
@FunctionalInterface
public interface ResolveCurrentLifecycleStartAuthorizationPort {
    Mono<Boolean> isAuthorized(String repositoryId, String principalId, String operation);
}
