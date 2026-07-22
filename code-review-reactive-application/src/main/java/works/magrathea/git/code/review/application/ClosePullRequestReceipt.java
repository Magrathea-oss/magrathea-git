package works.magrathea.git.code.review.application;

import java.util.Objects;

/** Result of closing a pull request. */
public record ClosePullRequestReceipt(
        String pullRequestId,
        String repositoryId,
        String targetRef,
        String status) {

    public ClosePullRequestReceipt {
        Objects.requireNonNull(pullRequestId, "pullRequestId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(targetRef, "targetRef");
        Objects.requireNonNull(status, "status");
    }
}
