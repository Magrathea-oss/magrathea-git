package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement;

public record LifecycleCompletionEffectPlan(
        List<LifecycleCompletionEffect> effects,
        Optional<AtomicityRequirement> atomicity) {
    public LifecycleCompletionEffectPlan {
        effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
        effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
        atomicity = Objects.requireNonNull(atomicity, "atomicity");
        if (effects.isEmpty() != atomicity.isEmpty()) {
            throw new IllegalArgumentException("atomicity must be present exactly when effects are present");
        }
        atomicity.ifPresent(requirement -> {
            if (requirement != AtomicityRequirement.REQUIRED) {
                throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
            }
        });
    }
}
