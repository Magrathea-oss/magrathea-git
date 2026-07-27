package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;

public record CompatibleUpgradeEffectPlan(List<UpgradeBinding> bindings) {
    public CompatibleUpgradeEffectPlan {
        bindings = List.copyOf(Objects.requireNonNull(bindings, "bindings"));
        bindings.forEach(binding -> Objects.requireNonNull(binding, "binding"));
        if (bindings.size() > 1) {
            throw new IllegalArgumentException("bindings must contain at most one upgrade binding");
        }
    }
}
