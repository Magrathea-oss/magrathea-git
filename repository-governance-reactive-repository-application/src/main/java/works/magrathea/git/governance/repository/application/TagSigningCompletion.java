package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagDecisionEvidence;

/**
 * Durable completion evidence written after the tag signing capability evaluation.
 */
public record TagSigningCompletion(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        Decision decision,
        List<String> explanationFacts,
        Optional<TagDecisionEvidence> decisionEvidence) {

    public TagSigningCompletion {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        Objects.requireNonNull(decision, "decision");
        explanationFacts = Objects.requireNonNull(explanationFacts, "explanationFacts").stream()
                .map(fact -> requireText(fact, "explanationFact"))
                .sorted().distinct().toList();
        Objects.requireNonNull(decisionEvidence, "decisionEvidence");
        if (decision == Decision.DENY && decisionEvidence.isPresent()) {
            throw new IllegalArgumentException("DENY must not have tag signing decision evidence");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
