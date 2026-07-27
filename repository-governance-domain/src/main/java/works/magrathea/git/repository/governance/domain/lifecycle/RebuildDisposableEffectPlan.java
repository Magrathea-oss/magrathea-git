package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;

public record RebuildDisposableEffectPlan(List<DisposableRefResetEffect> effects) {
    public RebuildDisposableEffectPlan {
        effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
        effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
        if (effects.size() > 1) {
            throw new IllegalArgumentException("effects must contain at most one disposable ref reset");
        }
    }
}
