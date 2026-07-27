package works.magrathea.git.repository.governance.domain.bootstrap;

import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record BootstrapRefTransition(Optional<String> expectedObjectId, String resultingObjectId) {
    public BootstrapRefTransition {
        expectedObjectId = Objects.requireNonNull(expectedObjectId, "expectedObjectId");
        expectedObjectId.ifPresent(value -> CompiledPolicyValidators.requireText(value, "expectedObjectId"));
        CompiledPolicyValidators.requireText(resultingObjectId, "resultingObjectId");
    }
}
