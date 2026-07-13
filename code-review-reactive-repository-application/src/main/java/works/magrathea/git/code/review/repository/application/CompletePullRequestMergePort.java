package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Atomically marks the pull request merged and persists its exact merge audit in application storage. */
@FunctionalInterface
public interface CompletePullRequestMergePort {
    Mono<Void> complete(PullRequestMergeAudit audit);
}
