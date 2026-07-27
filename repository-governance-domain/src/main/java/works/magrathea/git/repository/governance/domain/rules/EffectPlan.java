package works.magrathea.git.repository.governance.domain.rules;

import java.util.List;

public record EffectPlan(List<RuleEffect> effects) {
    public EffectPlan {
        effects = List.copyOf(effects);
    }
}
