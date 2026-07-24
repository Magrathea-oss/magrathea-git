package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagDecisionEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;

/** Exact result of one validated tag signing capability evaluation. */
public record TagSigningReceipt(
        String repositoryId,
        TagSigningMode tagMode,
        Decision decision,
        List<String> diagnostics,
        Optional<TagDecisionEvidence> decisionEvidence,
        long bindingRevision,
        String semanticHash,
        boolean isReplay) {

    public TagSigningReceipt {
        repositoryId = requireText(repositoryId, "repositoryId");
        Objects.requireNonNull(tagMode, "tagMode");
        Objects.requireNonNull(decision, "decision");
        diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        diagnostics.forEach(d -> requireText(d, "diagnostic"));
        Objects.requireNonNull(decisionEvidence, "decisionEvidence");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        semanticHash = requireText(semanticHash, "semanticHash");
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
