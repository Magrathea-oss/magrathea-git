package works.magrathea.git.repository.governance.domain.rules;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;
import works.magrathea.git.repository.governance.domain.lifecycle.Diagnostic;

public record Evaluation(Decision decision, List<Diagnostic> diagnostics, EffectPlan effectPlan) {
    public Evaluation {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(diagnostics);
        Objects.requireNonNull(effectPlan, "effectPlan");
    }
}
