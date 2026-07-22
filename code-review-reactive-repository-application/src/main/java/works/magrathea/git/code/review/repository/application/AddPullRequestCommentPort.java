package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;

/** Adds a comment to a pull request conversation. */
@FunctionalInterface
public interface AddPullRequestCommentPort {

    Mono<Void> addComment(String repositoryId, String pullRequestId, String authorId, String body);
}
