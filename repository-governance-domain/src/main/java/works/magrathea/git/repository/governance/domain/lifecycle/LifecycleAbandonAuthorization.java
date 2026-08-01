package works.magrathea.git.repository.governance.domain.lifecycle;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;

public record LifecycleAbandonAuthorization(
        Decision decision,
        List<Diagnostic> diagnostics,
        LifecycleAbandonEffectPlan effectPlan,
        LifecycleAbandonExplanation explanation) {
    public LifecycleAbandonAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        Objects.requireNonNull(effectPlan, "effectPlan");
        Objects.requireNonNull(explanation, "explanation");
        if ((decision == Decision.ALLOW) != !effectPlan.refDeletes().isEmpty()) {
            throw new IllegalArgumentException("decision must agree with lifecycle abandonment effect plan");
        }
    }
}
