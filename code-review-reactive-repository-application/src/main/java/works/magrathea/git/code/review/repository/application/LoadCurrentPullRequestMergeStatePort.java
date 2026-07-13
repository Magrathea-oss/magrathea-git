package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Loads one current pull-request snapshot from authoritative application storage. */
@FunctionalInterface
public interface LoadCurrentPullRequestMergeStatePort {
    Mono<PullRequestMergeState> load(String repositoryId, String pullRequestId);
}
