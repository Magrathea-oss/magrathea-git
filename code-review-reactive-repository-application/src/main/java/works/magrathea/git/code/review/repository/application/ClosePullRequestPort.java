package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;

/** Checks current individual grants and closes the named review in the same transaction. */
@FunctionalInterface
public interface ClosePullRequestPort {

    Mono<PullRequest> close(String repositoryId, String pullRequestId, String principalId);

    final class Denied extends RuntimeException {}
    final class Conflict extends RuntimeException {}
}
