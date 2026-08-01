package works.magrathea.git.repository.governance.domain.integration;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;
import works.magrathea.git.repository.governance.domain.lifecycle.Diagnostic;

/**
 * Authorization result for a cross-repository integration operation.
 */
public record CrossRepositoryIntegrationAuthorization(
        Decision decision,
        List<Diagnostic> diagnostics) {
    public CrossRepositoryIntegrationAuthorization {
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
    }
}
