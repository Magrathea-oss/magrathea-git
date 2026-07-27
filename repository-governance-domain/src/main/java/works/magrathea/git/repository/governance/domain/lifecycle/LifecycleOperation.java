package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleOperation(String name) {
    public LifecycleOperation {
        CompiledPolicyValidators.requireText(name, "name");
    }
}
