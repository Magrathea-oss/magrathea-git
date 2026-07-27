package works.magrathea.git.repository.governance.domain.merge;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record PullRequestMergeFacts(
        String targetRef,
        String sourceTip,
        String targetTip,
        int currentApprovals,
        List<String> successfulChecks,
        MergeStrategy chosenStrategy) {
    public PullRequestMergeFacts {
        CompiledPolicyValidators.requireText(targetRef, "targetRef");
        CompiledPolicyValidators.requireText(sourceTip, "sourceTip");
        CompiledPolicyValidators.requireText(targetTip, "targetTip");
        if (currentApprovals < 0) {
            throw new IllegalArgumentException("currentApprovals must not be negative");
        }
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> CompiledPolicyValidators.requireText(check, "successfulCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(chosenStrategy, "chosenStrategy");
    }
}
