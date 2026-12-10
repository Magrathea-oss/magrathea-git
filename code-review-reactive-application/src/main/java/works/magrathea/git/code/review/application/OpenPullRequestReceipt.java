package works.magrathea.git.code.review.application;

import java.time.Instant;
import java.util.Objects;

/** Result of a successful open-pull-request operation. */
public record OpenPullRequestReceipt(
        String pullRequestId,
        String repositoryId,
        String sourceRef,
        String targetRef,
        String status,
        Instant createdAt,
        String description) {

    public OpenPullRequestReceipt {
        Objects.requireNonNull(pullRequestId, "pullRequestId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(sourceRef, "sourceRef");
        Objects.requireNonNull(targetRef, "targetRef");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(description, "description");
    }
}
