package works.magrathea.git.repository.governance.domain.integration;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.lifecycle.Decision;
import works.magrathea.git.repository.governance.domain.lifecycle.Diagnostic;

/**
 * Domain policy for cross-repository integration authorization.
 */
public final class CrossRepositoryIntegrationPolicy {

    private CrossRepositoryIntegrationPolicy() {
    }

    /**
     * Authorizes a cross-repository integration operation.
     *
     * @param declaration the cross-repository integration declaration, or empty if none declared
     * @param facts       the facts about the intended integration, or empty if not supplied
     * @return the authorization result
     */
    public static CrossRepositoryIntegrationAuthorization authorizeCrossRepositoryIntegration(
            Optional<CrossRepositoryIntegrationDeclaration> declaration,
            Optional<CrossRepositoryIntegrationFacts> facts) {
        Objects.requireNonNull(declaration, "declaration");
        Objects.requireNonNull(facts, "facts");
        if (declaration.isEmpty() || facts.isEmpty()) {
            return new CrossRepositoryIntegrationAuthorization(
                    Decision.DENY,
                    List.of(new Diagnostic("GOV-CROSS-001",
                            "Cross-repository integration is not declared or facts not supplied")));
        }
        CrossRepositoryIntegrationDeclaration decl = declaration.orElseThrow();
        CrossRepositoryIntegrationFacts fact = facts.orElseThrow();
        // Basic validation: strategy must match
        if (!fact.mergeStrategy().equals(decl.allowedStrategy())) {
            return new CrossRepositoryIntegrationAuthorization(
                    Decision.DENY,
                    List.of(new Diagnostic("GOV-CROSS-002",
                            "Chosen merge strategy does not match declared strategy")));
        }
        return new CrossRepositoryIntegrationAuthorization(
                Decision.ALLOW,
                List.of());
    }
}
