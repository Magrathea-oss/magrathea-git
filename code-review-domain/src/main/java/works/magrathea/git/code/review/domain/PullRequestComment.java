package works.magrathea.git.code.review.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * A comment attached to a pull request.
 * <p>
 * All constructor parameters are validated for null; {@link InvalidPullRequest}
 * is thrown when a required value is missing.
 * </p>
 *
 * @param pullRequestId the pull request this comment belongs to
 * @param commentId     unique comment identifier (UUID string)
 * @param authorId      principal ID of the comment author
 * @param body          comment text content
 * @param createdAt     creation timestamp
 */
public record PullRequestComment(
        PullRequestId pullRequestId,
        String commentId,
        String authorId,
        String body,
        Instant createdAt
) {

    public PullRequestComment {
        if (pullRequestId == null) {
            throw new InvalidPullRequest("pullRequestId must not be null");
        }
        if (commentId == null) {
            throw new InvalidPullRequest("commentId must not be null");
        }
        if (authorId == null) {
            throw new InvalidPullRequest("authorId must not be null");
        }
        if (body == null) {
            throw new InvalidPullRequest("body must not be null");
        }
        if (createdAt == null) {
            throw new InvalidPullRequest("createdAt must not be null");
        }
    }
}
