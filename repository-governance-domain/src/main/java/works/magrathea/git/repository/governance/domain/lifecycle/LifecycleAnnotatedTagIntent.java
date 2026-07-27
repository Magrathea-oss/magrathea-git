package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleAnnotatedTagIntent(
        String tagRef,
        LifecycleTagForm form,
        LifecycleTagSigning signing,
        LifecycleIntegrationId targetIntegration) implements LifecycleCompletionEffect {
    public LifecycleAnnotatedTagIntent {
        CompiledPolicyValidators.requireExactRef(tagRef, "tagRef");
        Objects.requireNonNull(form, "form");
        Objects.requireNonNull(signing, "signing");
        Objects.requireNonNull(targetIntegration, "targetIntegration");
    }
}
