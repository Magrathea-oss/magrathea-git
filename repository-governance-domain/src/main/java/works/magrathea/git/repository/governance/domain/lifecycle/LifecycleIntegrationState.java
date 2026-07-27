package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleIntegrationState(
        LifecycleIntegrationId id,
        String targetRef,
        String expectedTargetObjectId,
        String currentTargetObjectId) {
    public LifecycleIntegrationState {
        Objects.requireNonNull(id, "id");
        CompiledPolicyValidators.requireExactRef(targetRef, "targetRef");
        CompiledPolicyValidators.requireText(expectedTargetObjectId, "expectedTargetObjectId");
        CompiledPolicyValidators.requireText(currentTargetObjectId, "currentTargetObjectId");
    }
}
