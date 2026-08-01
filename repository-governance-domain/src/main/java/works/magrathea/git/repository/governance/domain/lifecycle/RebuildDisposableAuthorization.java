package works.magrathea.git.repository.governance.domain.lifecycle;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;

public record RebuildDisposableAuthorization(
        Decision decision,
        List<Diagnostic> diagnostics,
        RebuildDisposableEffectPlan effectPlan) {
    public RebuildDisposableAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        Objects.requireNonNull(effectPlan, "effectPlan");
        if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
            throw new IllegalArgumentException("decision must agree with disposable rebuild effect plan");
        }
    }
}
