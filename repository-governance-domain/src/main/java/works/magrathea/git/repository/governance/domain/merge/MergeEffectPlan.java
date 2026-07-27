package works.magrathea.git.repository.governance.domain.merge;

import java.util.List;
import java.util.Objects;

public record MergeEffectPlan(List<MergeStrategy> strategies) {
    public MergeEffectPlan {
        strategies = List.copyOf(Objects.requireNonNull(strategies, "strategies"));
        strategies.forEach(strategy -> Objects.requireNonNull(strategy, "strategy"));
        if (strategies.size() > 1) {
            throw new IllegalArgumentException("strategies must contain at most one merge strategy");
        }
    }
}
