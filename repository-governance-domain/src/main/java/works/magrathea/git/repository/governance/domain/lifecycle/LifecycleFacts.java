package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

public record LifecycleFacts(
        LifecycleOperation operation,
        String sourceRef,
        String sourceTip,
        String recordedOriginRef,
        String recordedOriginTip,
        String currentTargetRef,
        String currentTargetTip,
        int currentApprovals,
        List<String> successfulChecks,
        MergeStrategy chosenStrategy) {
    public LifecycleFacts {
        Objects.requireNonNull(operation, "operation");
        CompiledPolicyValidators.requireText(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(sourceTip, "sourceTip");
        CompiledPolicyValidators.requireText(recordedOriginRef, "recordedOriginRef");
        CompiledPolicyValidators.requireText(recordedOriginTip, "recordedOriginTip");
        CompiledPolicyValidators.requireText(currentTargetRef, "currentTargetRef");
        CompiledPolicyValidators.requireText(currentTargetTip, "currentTargetTip");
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
