package works.magrathea.git.governance.repository.application;

import java.util.List;
import reactor.core.publisher.Mono;

/**
 * Evaluates a repository snapshot against a candidate profile and returns
 * a conformance report for the Policy panel.
 *
 * <p>Identifies the binding or candidate hash and repository snapshot evaluated,
 * shows bounded violations with remediation guidance, and labels the report stale
 * after relevant refs, pull requests, permissions, or policy facts change.
 * A stale report cannot activate an upgrade.</p>
 *
 * <p>This port does NOT activate any upgrade. It is a read-only evaluation.</p>
 */
@FunctionalInterface
public interface ConformanceReportPort {

    /**
     * Evaluate conformance of a repository snapshot against a candidate profile.
     *
     * @param repositoryId          the stable repository UUID
     * @param bindingOrCandidateHash the binding or candidate semantic hash being evaluated
     * @return a {@code Mono} emitting the {@link ConformanceReport} representation
     */
    Mono<ConformanceReport> evaluate(String repositoryId, String bindingOrCandidateHash);

    /**
     * Immutable conformance report representation for the Policy panel.
     *
     * @param evaluatedHash      the binding or candidate hash that was evaluated
     * @param repositorySnapshot the repository snapshot identifier evaluated
     * @param violations         bounded violations with remediation guidance
     * @param stale              whether the report is stale
     * @param stalenessReason    the reason the report is stale, if applicable
     */
    record ConformanceReport(
            String evaluatedHash,
            String repositorySnapshot,
            List<Violation> violations,
            boolean stale,
            String stalenessReason) {
    }

    /**
     * A bounded conformance violation with remediation guidance.
     *
     * @param code       the violation code (e.g. "GOV-CONFORMANCE-001")
     * @param message    a human-readable violation description
     * @param remediation remediation guidance
     */
    record Violation(String code, String message, String remediation) {
    }
}
