package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Loads current pull-request state from durable storage. */
@FunctionalInterface
public interface LoadPullRequestPort {

    Mono<PullRequestState> load(String repositoryId, String pullRequestId);
}
