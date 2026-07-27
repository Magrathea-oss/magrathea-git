package works.magrathea.git.repository.governance.domain.merge;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;
import works.magrathea.git.repository.governance.domain.lifecycle.Diagnostic;

public record PullRequestMergeAuthorization(
        Decision decision, List<Diagnostic> diagnostics, MergeEffectPlan effectPlan) {
    public PullRequestMergeAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        Objects.requireNonNull(effectPlan, "effectPlan");
        if ((decision == Decision.ALLOW) != !effectPlan.strategies().isEmpty()) {
            throw new IllegalArgumentException("decision must agree with merge effect plan");
        }
    }
}
