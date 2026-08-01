package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

/**
 * Describes the reintegration behavior for a lifecycle completion.
 */
public record ReintegrationBehavior(
        ReintegrationMode mode,
        String activeType,
        String fallbackRef,
        String noActiveRef) {
    public ReintegrationBehavior {
        Objects.requireNonNull(mode, "mode");
        CompiledPolicyValidators.requireText(activeType, "activeType");
        CompiledPolicyValidators.requireExactRef(fallbackRef, "fallbackRef");
        Objects.requireNonNull(noActiveRef, "noActiveRef");
        if (!noActiveRef.isEmpty()) {
            CompiledPolicyValidators.requireExactRef(noActiveRef, "noActiveRef");
        }
    }
}
