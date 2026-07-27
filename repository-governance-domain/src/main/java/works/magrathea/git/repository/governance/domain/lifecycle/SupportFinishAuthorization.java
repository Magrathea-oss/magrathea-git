package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;

public record SupportFinishAuthorization(
        Decision decision,
        List<Diagnostic> diagnostics,
        SupportFinishEffectPlan effectPlan,
        SupportFinishExplanation explanation) {
    public SupportFinishAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        Objects.requireNonNull(effectPlan, "effectPlan");
        Objects.requireNonNull(explanation, "explanation");
        if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
            throw new IllegalArgumentException("decision must agree with support finish effect plan");
        }
    }
}
