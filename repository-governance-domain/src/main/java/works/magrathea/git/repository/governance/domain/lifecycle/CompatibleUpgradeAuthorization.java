package works.magrathea.git.repository.governance.domain.lifecycle;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;

public record CompatibleUpgradeAuthorization(
        Decision decision, List<Diagnostic> diagnostics, CompatibleUpgradeEffectPlan effectPlan) {
    public CompatibleUpgradeAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        Objects.requireNonNull(effectPlan, "effectPlan");
        if ((decision == Decision.ALLOW) != !effectPlan.bindings().isEmpty()) {
            throw new IllegalArgumentException("decision must agree with compatible upgrade effect plan");
        }
    }
}
