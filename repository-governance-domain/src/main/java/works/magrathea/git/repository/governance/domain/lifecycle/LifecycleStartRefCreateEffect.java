package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleStartRefCreateEffect(
        String destinationRef,
        LifecycleStartRefExpectation expectedDestination,
        String resultingObjectId) {
    public LifecycleStartRefCreateEffect {
        CompiledPolicyValidators.requireExactRef(destinationRef, "destinationRef");
        Objects.requireNonNull(expectedDestination, "expectedDestination");
        CompiledPolicyValidators.requireText(resultingObjectId, "resultingObjectId");
    }
}
