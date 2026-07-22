package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Closes an open pull request without changing its target ref. */
@FunctionalInterface
public interface ClosePullRequestPort {

    Mono<Void> close(String repositoryId, String pullRequestId);
}
