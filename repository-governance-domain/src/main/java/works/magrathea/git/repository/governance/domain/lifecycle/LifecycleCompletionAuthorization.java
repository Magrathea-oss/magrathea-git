package works.magrathea.git.repository.governance.domain.lifecycle;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;

public record LifecycleCompletionAuthorization(
        Decision decision,
        List<Diagnostic> diagnostics,
        LifecycleCompletionEffectPlan effectPlan,
        LifecycleCompletionExplanation explanation) {
    public LifecycleCompletionAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        Objects.requireNonNull(effectPlan, "effectPlan");
        Objects.requireNonNull(explanation, "explanation");
        if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
            throw new IllegalArgumentException("decision must agree with lifecycle completion effect plan");
        }
    }
}
