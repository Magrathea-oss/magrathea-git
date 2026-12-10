package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Checks the current view/comment grant and aggregate state within the same write transaction as the append. */
@FunctionalInterface
public interface AddPullRequestCommentPort {

    Mono<Void> addComment(String repositoryId, String pullRequestId, String authorId, String body);
    final class Denied extends RuntimeException {}
    final class ReviewNotOpen extends RuntimeException {}
}
