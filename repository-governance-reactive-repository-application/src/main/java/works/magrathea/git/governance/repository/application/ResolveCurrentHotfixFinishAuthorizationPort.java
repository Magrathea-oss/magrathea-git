package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves current actor authority for finish-hotfix. */
@FunctionalInterface
public interface ResolveCurrentHotfixFinishAuthorizationPort {
    Mono<Boolean> isAuthorized(String repositoryId, String principalId);
}
