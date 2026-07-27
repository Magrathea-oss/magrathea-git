package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

public record LifecycleIntegrationIntent(
        LifecycleIntegrationId id,
        String targetRef,
        String expectedTargetObjectId,
        String sourceRef,
        String expectedSourceObjectId,
        MergeStrategy mergeStrategy,
        LifecycleParentOrder parentOrder) implements LifecycleCompletionEffect {
    public LifecycleIntegrationIntent {
        Objects.requireNonNull(id, "id");
        CompiledPolicyValidators.requireExactRef(targetRef, "targetRef");
        CompiledPolicyValidators.requireText(expectedTargetObjectId, "expectedTargetObjectId");
        CompiledPolicyValidators.requireExactRef(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(expectedSourceObjectId, "expectedSourceObjectId");
        Objects.requireNonNull(mergeStrategy, "mergeStrategy");
        Objects.requireNonNull(parentOrder, "parentOrder");
    }
}
