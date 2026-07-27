package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleSourceDeleteIntent(
        String sourceRef,
        String expectedSourceObjectId) implements LifecycleCompletionEffect {
    public LifecycleSourceDeleteIntent {
        CompiledPolicyValidators.requireExactRef(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(expectedSourceObjectId, "expectedSourceObjectId");
    }
}
