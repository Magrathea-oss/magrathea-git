package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement;

public record LifecycleEffectPlan(
        List<LifecycleTransitionEffect> transitions,
        Optional<LifecycleSourceDeleteIntent> sourceDeleteIntent,
        Optional<AtomicityRequirement> atomicity) {
    public LifecycleEffectPlan {
        transitions = List.copyOf(Objects.requireNonNull(transitions, "transitions"));
        transitions.forEach(transition -> Objects.requireNonNull(transition, "transition"));
        if (transitions.size() > 1) {
            throw new IllegalArgumentException("transitions must contain at most one lifecycle transition");
        }
        sourceDeleteIntent = Objects.requireNonNull(sourceDeleteIntent, "sourceDeleteIntent");
        atomicity = Objects.requireNonNull(atomicity, "atomicity");
        if (transitions.isEmpty() && !sourceDeleteIntent.isEmpty()) {
            throw new IllegalArgumentException(
                    "sourceDeleteIntent must be empty when transitions are empty");
        }
        if (transitions.isEmpty() && !atomicity.isEmpty()) {
            throw new IllegalArgumentException(
                    "atomicity must be empty when transitions are empty");
        }
        atomicity.ifPresent(requirement -> {
            if (requirement != AtomicityRequirement.REQUIRED) {
                throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
            }
        });
    }
}
