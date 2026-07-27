package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LifecycleAbandonEffectPlan(
        List<LifecycleAbandonRefDeleteEffect> refDeletes,
        Optional<LifecycleAbandonStateTransition> stateTransition) {
    public LifecycleAbandonEffectPlan {
        refDeletes = List.copyOf(Objects.requireNonNull(refDeletes, "refDeletes"));
        refDeletes.forEach(refDelete -> Objects.requireNonNull(refDelete, "refDelete"));
        stateTransition = Objects.requireNonNull(stateTransition, "stateTransition");
        if (refDeletes.size() > 1) {
            throw new IllegalArgumentException("refDeletes must contain at most one ref deletion");
        }
        if (refDeletes.isEmpty() != stateTransition.isEmpty()) {
            throw new IllegalArgumentException(
                    "stateTransition must be present exactly when a ref deletion is present");
        }
        if (stateTransition.isPresent()
                && !refDeletes.getFirst().sourceRef().equals(stateTransition.orElseThrow().lifecycleRef())) {
            throw new IllegalArgumentException(
                    "ref deletion and state transition must identify the same lifecycle ref");
        }
    }
}
