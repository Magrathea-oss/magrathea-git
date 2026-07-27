package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record CompatibleUpgradeAcknowledgement(
        long expectedBindingRevision,
        String currentSemanticHash,
        String candidateSemanticHash) {
    public CompatibleUpgradeAcknowledgement {
        CompiledPolicyValidators.requirePositiveRevision(expectedBindingRevision, "expectedBindingRevision");
        CompiledPolicyValidators.requireText(currentSemanticHash, "currentSemanticHash");
        CompiledPolicyValidators.requireText(candidateSemanticHash, "candidateSemanticHash");
    }
}
