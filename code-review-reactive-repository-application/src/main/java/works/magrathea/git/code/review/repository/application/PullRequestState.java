package works.magrathea.git.code.review.repository.application;

import java.util.Objects;

/** Current persisted pull-request snapshot for lifecycle operations. */
public record PullRequestState(
        String repositoryId,
        String pullRequestId,
        String sourceRef,
        String targetRef,
        String sourceTip,
        String targetTip,
        String status,
        String title,
        String description) {

    public PullRequestState(String repositoryId, String pullRequestId, String sourceRef, String targetRef,
            String sourceTip, String targetTip, String status, String title) {
        this(repositoryId, pullRequestId, sourceRef, targetRef, sourceTip, targetTip, status, title, "");
    }

    public PullRequestState {
        repositoryId = requireText(repositoryId, "repositoryId");
        pullRequestId = requireText(pullRequestId, "pullRequestId");
        sourceRef = requireText(sourceRef, "sourceRef");
        targetRef = requireText(targetRef, "targetRef");
        sourceTip = requireText(sourceTip, "sourceTip");
        targetTip = requireText(targetTip, "targetTip");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(description, "description");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
