package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleStartSnapshotPlan(
        LifecycleOperation operation,
        String instance,
        String lifecycleRef,
        LifecycleState state,
        String exactOriginRef,
        String exactOriginObjectId) {
    public LifecycleStartSnapshotPlan {
        Objects.requireNonNull(operation, "operation");
        CompiledPolicyValidators.requireSingleRefSegment(instance, "instance");
        CompiledPolicyValidators.requireExactRef(lifecycleRef, "lifecycleRef");
        Objects.requireNonNull(state, "state");
        CompiledPolicyValidators.requireExactRef(exactOriginRef, "exactOriginRef");
        CompiledPolicyValidators.requireText(exactOriginObjectId, "exactOriginObjectId");
    }
}
