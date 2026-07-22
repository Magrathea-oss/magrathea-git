package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Inserts a new open pull request record into durable application storage. */
@FunctionalInterface
public interface OpenPullRequestPort {

    Mono<Void> open(String repositoryId, String pullRequestId, String sourceRef, String targetRef,
                     String sourceTip, String targetTip, String title);
}
