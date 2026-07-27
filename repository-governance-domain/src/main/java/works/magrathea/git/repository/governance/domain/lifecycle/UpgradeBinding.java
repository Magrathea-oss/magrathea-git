package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.ProfileSelection;

public record UpgradeBinding(long revision, ProfileSelection selection) {
    public UpgradeBinding {
        CompiledPolicyValidators.requirePositiveRevision(revision, "revision");
        CompiledPolicyValidators.requireProfileSelection(selection, "selection");
    }
}
