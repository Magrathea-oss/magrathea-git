package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

/**
 * Declares how a lifecycle completion reintegrates into active releases.
 */
public record LifecycleReintegrationDeclaration(
        LifecycleIntegrationId integration,
        ReintegrationBehavior behavior,
        String fallbackTargetRef,
        LifecycleSourceClass activeSourceClass,
        Optional<LifecycleInteractionRule> interactionRule) {
    public LifecycleReintegrationDeclaration {
        Objects.requireNonNull(integration, "integration");
        Objects.requireNonNull(behavior, "behavior");
        CompiledPolicyValidators.requireExactRef(fallbackTargetRef, "fallbackTargetRef");
        Objects.requireNonNull(activeSourceClass, "activeSourceClass");
        CompiledPolicyValidators.requireRefMappingPrefix(
                activeSourceClass.refPrefix(), "activeSourceClass.refPrefix", "refs/heads/", true);
        interactionRule = Objects.requireNonNull(interactionRule, "interactionRule");
    }

    public LifecycleReintegrationDeclaration(
            LifecycleIntegrationId integration,
            ReintegrationBehavior behavior,
            String fallbackTargetRef,
            LifecycleSourceClass activeSourceClass) {
        this(integration, behavior, fallbackTargetRef, activeSourceClass, Optional.empty());
    }
}
