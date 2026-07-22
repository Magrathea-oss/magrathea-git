package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Resolves whether a principal may view and comment on a specific pull request. */
@FunctionalInterface
public interface ResolvePrincipalViewPullRequestPort {

    Mono<Boolean> mayView(String repositoryId, String pullRequestId, String principalId);
}
