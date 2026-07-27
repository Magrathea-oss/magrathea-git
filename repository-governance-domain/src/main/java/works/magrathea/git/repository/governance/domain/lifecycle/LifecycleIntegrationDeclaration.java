package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

public record LifecycleIntegrationDeclaration(
        LifecycleIntegrationId id,
        String exactTargetRef,
        MergeStrategy mergeStrategy) {
    public LifecycleIntegrationDeclaration {
        Objects.requireNonNull(id, "id");
        CompiledPolicyValidators.requireExactRef(exactTargetRef, "exactTargetRef");
        Objects.requireNonNull(mergeStrategy, "mergeStrategy");

    }
}
