package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Resolves current principal authorization for the exact repository merge operation. */
@FunctionalInterface
public interface ResolveCurrentPullRequestMergeAuthorizationPort {
    Mono<Boolean> isAuthorized(String repositoryId, String principalId);
}
