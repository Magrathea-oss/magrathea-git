package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleAbandonStateTransition(
        String lifecycleSnapshotId,
        LifecycleOperation operation,
        String instance,
        String lifecycleRef,
        LifecycleState fromState,
        LifecycleState toState) {
    public LifecycleAbandonStateTransition {
        CompiledPolicyValidators.requireText(lifecycleSnapshotId, "lifecycleSnapshotId");
        Objects.requireNonNull(operation, "operation");
        CompiledPolicyValidators.requireSingleRefSegment(instance, "instance");
        CompiledPolicyValidators.requireExactRef(lifecycleRef, "lifecycleRef");
        Objects.requireNonNull(fromState, "fromState");
        Objects.requireNonNull(toState, "toState");
        if (fromState != LifecycleState.ACTIVE || toState != LifecycleState.ABANDONED) {
            throw new IllegalArgumentException("state transition must be ACTIVE to ABANDONED");
        }
    }
}
