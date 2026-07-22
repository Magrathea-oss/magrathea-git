package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Resolves whether a principal may close a specific pull request. */
@FunctionalInterface
public interface ResolvePrincipalClosePermissionPort {

    Mono<Boolean> mayClose(String repositoryId, String pullRequestId, String principalId);
}
