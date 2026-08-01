package works.magrathea.git.repository.governance.domain.lifecycle;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;

public record LifecycleStartAuthorization(
        Decision decision,
        List<Diagnostic> diagnostics,
        LifecycleStartEffectPlan effectPlan) {
    public LifecycleStartAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        Objects.requireNonNull(effectPlan, "effectPlan");
        if ((decision == Decision.ALLOW) != !effectPlan.refCreates().isEmpty()) {
            throw new IllegalArgumentException("decision must agree with lifecycle start effect plan");
        }
    }
}
