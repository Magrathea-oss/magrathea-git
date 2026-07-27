package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleAbandonFacts(
        LifecycleOperation operation,
        String instance,
        String expectedLifecycleSnapshotId,
        String currentLifecycleSnapshotId,
        LifecycleState currentLifecycleState,
        String sourceRef,
        String expectedSourceObjectId,
        Optional<String> currentSourceObjectId) {
    public LifecycleAbandonFacts {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(instance, "instance");
        CompiledPolicyValidators.requireText(expectedLifecycleSnapshotId, "expectedLifecycleSnapshotId");
        CompiledPolicyValidators.requireText(currentLifecycleSnapshotId, "currentLifecycleSnapshotId");
        Objects.requireNonNull(currentLifecycleState, "currentLifecycleState");
        CompiledPolicyValidators.requireExactRef(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(expectedSourceObjectId, "expectedSourceObjectId");
        currentSourceObjectId = Objects.requireNonNull(currentSourceObjectId, "currentSourceObjectId");
        currentSourceObjectId.ifPresent(objectId -> CompiledPolicyValidators.requireText(objectId, "currentSourceObjectId"));
    }
}
