package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.code.review.domain.PullRequestStatus;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Current persisted pull-request facts used for execution-time merge revalidation. */
public record PullRequestMergeState(
        String repositoryId,
        String pullRequestId,
        String sourceRef,
        String targetRef,
        String sourceTip,
        String targetTip,
        int currentApprovals,
        List<String> successfulChecks,
        MergeStrategy chosenStrategy,
        PullRequestStatus status) {

    public PullRequestMergeState {
        repositoryId = requireText(repositoryId, "repositoryId");
        pullRequestId = requireText(pullRequestId, "pullRequestId");
        sourceRef = requireText(sourceRef, "sourceRef");
        targetRef = requireText(targetRef, "targetRef");
        sourceTip = requireText(sourceTip, "sourceTip");
        targetTip = requireText(targetTip, "targetTip");
        if (currentApprovals < 0) {
            throw new IllegalArgumentException("currentApprovals must not be negative");
        }
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> requireText(check, "successfulCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(chosenStrategy, "chosenStrategy");
        Objects.requireNonNull(status, "status");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
