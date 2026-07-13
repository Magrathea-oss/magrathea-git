package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/** Current durable feature, governing-review, gate, and origin facts for execution-time validation. */
public record FeatureFinishState(
        String repositoryId,
        String governingPullRequestId,
        String sourceRef,
        String sourceTip,
        String recordedOriginRef,
        String recordedOriginTip,
        String targetRef,
        String targetTip,
        int currentApprovals,
        List<String> successfulChecks,
        MergeStrategy chosenStrategy,
        Status status) {

    public FeatureFinishState {
        repositoryId = requireText(repositoryId, "repositoryId");
        governingPullRequestId = requireText(governingPullRequestId, "governingPullRequestId");
        sourceRef = requireText(sourceRef, "sourceRef");
        sourceTip = requireText(sourceTip, "sourceTip");
        recordedOriginRef = requireText(recordedOriginRef, "recordedOriginRef");
        recordedOriginTip = requireText(recordedOriginTip, "recordedOriginTip");
        targetRef = requireText(targetRef, "targetRef");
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

    public enum Status { ACTIVE, FINISHED }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
