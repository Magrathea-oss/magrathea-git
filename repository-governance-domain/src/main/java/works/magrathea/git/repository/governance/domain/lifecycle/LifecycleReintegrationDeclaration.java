package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleReintegrationDeclaration(
        LifecycleIntegrationId integration,
        LifecycleReintegrationSelector selector,
        String fallbackTargetRef,
        LifecycleSourceClass activeSourceClass) {
    public LifecycleReintegrationDeclaration {
        Objects.requireNonNull(integration, "integration");
        Objects.requireNonNull(selector, "selector");
        CompiledPolicyValidators.requireExactRef(fallbackTargetRef, "fallbackTargetRef");
        Objects.requireNonNull(activeSourceClass, "activeSourceClass");
        CompiledPolicyValidators.requireRefMappingPrefix(
                activeSourceClass.refPrefix(), "activeSourceClass.refPrefix", "refs/heads/", true);
    }
}
