package works.magrathea.git.repository.governance.domain.signing;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;
import works.magrathea.git.repository.governance.domain.lifecycle.Diagnostic;

public record TagSigningAuthorization(
        Decision decision,
        List<Diagnostic> diagnostics,
        Optional<TagDecisionEvidence> evidence) {
    public TagSigningAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
        evidence = Objects.requireNonNull(evidence, "evidence");
        if (decision == Decision.DENY && evidence.isPresent()) {
            throw new IllegalArgumentException("DENY must not have tag signing evidence");
        }
    }
}
