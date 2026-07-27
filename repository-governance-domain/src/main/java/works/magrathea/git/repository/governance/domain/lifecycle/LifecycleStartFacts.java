package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleStartFacts(
        LifecycleOperation operation,
        String instance,
        String originRef,
        String expectedOriginObjectId,
        String currentOriginObjectId,
        String destinationRef,
        boolean destinationExpectedAbsent,
        boolean destinationCurrentlyAbsent) {
    public LifecycleStartFacts {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(instance, "instance");
        CompiledPolicyValidators.requireExactRef(originRef, "originRef");
        CompiledPolicyValidators.requireText(expectedOriginObjectId, "expectedOriginObjectId");
        CompiledPolicyValidators.requireText(currentOriginObjectId, "currentOriginObjectId");
        CompiledPolicyValidators.requireExactRef(destinationRef, "destinationRef");
    }
}
