package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record CompatibleUpgradeConformanceEvidence(
        long expectedBindingRevision,
        String currentSemanticHash,
        String candidateSemanticHash,
        List<RequiredRef> observedRequiredRefs) {
    public CompatibleUpgradeConformanceEvidence {
        CompiledPolicyValidators.requirePositiveRevision(expectedBindingRevision, "expectedBindingRevision");
        CompiledPolicyValidators.requireText(currentSemanticHash, "currentSemanticHash");
        CompiledPolicyValidators.requireText(candidateSemanticHash, "candidateSemanticHash");
        observedRequiredRefs = Objects.requireNonNull(observedRequiredRefs, "observedRequiredRefs").stream()
                .map(ref -> Objects.requireNonNull(ref, "observedRequiredRef"))
                .sorted()
                .distinct()
                .toList();
    }
}
