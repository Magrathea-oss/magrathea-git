package spec.works.magrathea.git.code.review.domain;

import works.magrathea.git.code.review.domain.InvalidPullRequest;
import works.magrathea.git.code.review.domain.PullRequestComment;
import works.magrathea.git.code.review.domain.PullRequestId;
import java.time.Instant;
import java.util.UUID;

public class PullRequestCommentSpec extends PullRequestCommentSpecSupport {

    public void it_is_a_record() {
        shouldBeARecord();
    }

    public void it_creates_a_comment() {
        PullRequestId prId = PullRequestId.random();
        String commentId = UUID.randomUUID().toString();
        String authorId = "user-abc";
        String body = "Looks good!";
        Instant now = Instant.now();

        PullRequestComment comment = new PullRequestComment(prId, commentId, authorId, body, now);
        shouldEqual(comment.pullRequestId(), prId);
        shouldEqual(comment.commentId(), commentId);
        shouldEqual(comment.authorId(), authorId);
        shouldEqual(comment.body(), body);
        shouldEqual(comment.createdAt(), now);
    }

    public void it_rejects_null_pull_request_id() {
        shouldThrow(InvalidPullRequest.class).during(() -> new PullRequestComment(
                null, "comment-id", "author", "body", Instant.now()
        ));
    }

    public void it_rejects_null_comment_id() {
        PullRequestId prId = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> new PullRequestComment(
                prId, null, "author", "body", Instant.now()
        ));
    }

    public void it_rejects_null_author_id() {
        PullRequestId prId = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> new PullRequestComment(
                prId, "comment-id", null, "body", Instant.now()
        ));
    }

    public void it_rejects_null_body() {
        PullRequestId prId = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> new PullRequestComment(
                prId, "comment-id", "author", null, Instant.now()
        ));
    }

    public void it_rejects_null_created_at() {
        PullRequestId prId = PullRequestId.random();
        shouldThrow(InvalidPullRequest.class).during(() -> new PullRequestComment(
                prId, "comment-id", "author", "body", null
        ));
    }
}
