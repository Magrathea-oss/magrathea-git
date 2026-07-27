package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleInstance(String value) {
    public LifecycleInstance {
        CompiledPolicyValidators.requireSingleRefSegment(value, "value");
    }
}
