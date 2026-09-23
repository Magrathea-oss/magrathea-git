package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleStartDeclaration(
        LifecycleOperation operation,
        String exactOriginRef,
        String destinationPrefix,
        LifecycleInstanceMapping instanceMapping) {
    public LifecycleStartDeclaration {
        Objects.requireNonNull(operation, "operation");
        CompiledPolicyValidators.requireExactRef(exactOriginRef, "exactOriginRef");
        CompiledPolicyValidators.requireRefMappingPrefix(destinationPrefix, "destinationPrefix", "refs/heads/", true);
        Objects.requireNonNull(instanceMapping, "instanceMapping");
    }

    public LifecycleStartReviewPrecondition reviewPrecondition() {
        return LifecycleStartReviewPrecondition.NONE;
    }

    public LifecycleStartActiveInstanceMaximum activeInstanceMaximum() {
        return LifecycleStartActiveInstanceMaximum.NONE;
    }

    private String destinationRef(String instance) {
        return CompiledPolicyValidators.requireExactRef(destinationPrefix + instance, "destinationRef");
    }
}
