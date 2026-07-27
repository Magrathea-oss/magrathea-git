package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

public record LifecycleTransitionEffect(
        LifecycleOperation operation,
        String sourceRef,
        String expectedSourceObjectId,
        String targetRef,
        String expectedTargetObjectId,
        MergeStrategy mergeStrategy,
        SourceDisposition sourceDisposition) {
    public LifecycleTransitionEffect {
        Objects.requireNonNull(operation, "operation");
        CompiledPolicyValidators.requireText(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(expectedSourceObjectId, "expectedSourceObjectId");
        CompiledPolicyValidators.requireText(targetRef, "targetRef");
        CompiledPolicyValidators.requireText(expectedTargetObjectId, "expectedTargetObjectId");
        Objects.requireNonNull(mergeStrategy, "mergeStrategy");
        Objects.requireNonNull(sourceDisposition, "sourceDisposition");
    }
}
