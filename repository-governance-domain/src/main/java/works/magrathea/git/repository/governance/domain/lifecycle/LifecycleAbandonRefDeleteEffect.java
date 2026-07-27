package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleAbandonRefDeleteEffect(
        String sourceRef,
        String expectedSourceObjectId,
        LifecycleAbandonRefResult resultingRef) {
    public LifecycleAbandonRefDeleteEffect {
        CompiledPolicyValidators.requireExactRef(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(expectedSourceObjectId, "expectedSourceObjectId");
        Objects.requireNonNull(resultingRef, "resultingRef");
        if (resultingRef != LifecycleAbandonRefResult.ZERO) {
            throw new IllegalArgumentException("resultingRef must be ZERO");
        }
    }
}
