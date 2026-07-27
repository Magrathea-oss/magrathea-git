package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleTagDeclaration(
        String exactPrefix,
        LifecycleInstanceMapping instanceMapping,
        LifecycleTagForm form,
        LifecycleTagSigning signing,
        LifecycleIntegrationId targetIntegration) {
    public LifecycleTagDeclaration {
        CompiledPolicyValidators.requireRefMappingPrefix(exactPrefix, "exactPrefix", "refs/tags/", false);
        Objects.requireNonNull(instanceMapping, "instanceMapping");
        Objects.requireNonNull(form, "form");
        Objects.requireNonNull(signing, "signing");
        Objects.requireNonNull(targetIntegration, "targetIntegration");
    }
}
