package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves current actor authorization for the typed finish-feature mutation. */
@FunctionalInterface
public interface ResolveCurrentFeatureFinishAuthorizationPort {
    Mono<Boolean> isAuthorized(String repositoryId, String principalId);
}
