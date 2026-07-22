package works.magrathea.git.code.review.application;

import java.util.Objects;

/** Result of adding a comment to a pull request. */
public record AddPullRequestCommentReceipt(
        String pullRequestId,
        String authorId,
        String body) {

    public AddPullRequestCommentReceipt {
        Objects.requireNonNull(pullRequestId, "pullRequestId");
        Objects.requireNonNull(authorId, "authorId");
        Objects.requireNonNull(body, "body");
    }
}
