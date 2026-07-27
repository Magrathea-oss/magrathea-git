package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.ProfileSelection;

public record CompatibleUpgradeFacts(
        String lifetimeFamily,
        ProfileSelection currentSelection,
        long currentBindingRevision,
        ProfileSelection candidateSelection,
        CompatibleUpgradeAcknowledgement acknowledgement,
        CompatibleUpgradeConformanceEvidence conformanceEvidence) {
    public CompatibleUpgradeFacts {
        CompiledPolicyValidators.requireText(lifetimeFamily, "lifetimeFamily");
        CompiledPolicyValidators.requireProfileSelection(currentSelection, "currentSelection");
        CompiledPolicyValidators.requirePositiveRevision(currentBindingRevision, "currentBindingRevision");
        CompiledPolicyValidators.requireProfileSelection(candidateSelection, "candidateSelection");
        Objects.requireNonNull(acknowledgement, "acknowledgement");
        Objects.requireNonNull(conformanceEvidence, "conformanceEvidence");
    }
}
