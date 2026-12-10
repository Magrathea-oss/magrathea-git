package works.magrathea.git.code.review.repository.application;

import java.time.Instant;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.PullRequestId;
import works.magrathea.git.code.review.domain.PullRequestStatus;

/** Inserts a new open pull request record into durable application storage. */
@FunctionalInterface
public interface OpenPullRequestPort {

    Mono<Void> open(PullRequest review);

    /** Compatibility entry point for lifecycle setup using a repository-local textual ID. */
    default Mono<Void> open(String repositoryId, String pullRequestId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, String title) {
        return Mono.defer(() -> open(PullRequest.restore(PullRequestId.fromStored(pullRequestId), repositoryId,
                sourceRef, targetRef, sourceTip, targetTip, PullRequestStatus.OPEN, title, Instant.now())));
    }
}
