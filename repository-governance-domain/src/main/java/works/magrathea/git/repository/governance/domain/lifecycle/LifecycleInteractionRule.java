package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

/**
 * Describes how a lifecycle completion should interact with an active release.
 */
public record LifecycleInteractionRule(
        String activeType,
        InteractionBehavior behavior,
        List<String> targetRoles,
        String fallbackRef) {
    public LifecycleInteractionRule {
        CompiledPolicyValidators.requireText(activeType, "activeType");
        Objects.requireNonNull(behavior, "behavior");
        targetRoles = List.copyOf(Objects.requireNonNull(targetRoles, "targetRoles"));
        targetRoles.forEach(role -> CompiledPolicyValidators.requireText(role, "targetRole"));
        CompiledPolicyValidators.requireExactRef(fallbackRef, "fallbackRef");
    }
}
