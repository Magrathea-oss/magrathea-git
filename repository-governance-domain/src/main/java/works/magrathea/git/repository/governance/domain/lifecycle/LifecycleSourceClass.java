package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleSourceClass(String name, String refPrefix) {
    public LifecycleSourceClass {
        CompiledPolicyValidators.requireText(name, "name");
        CompiledPolicyValidators.requireText(refPrefix, "refPrefix");
    }

    boolean includes(String sourceRef) {
        return sourceRef.startsWith(refPrefix) && sourceRef.length() > refPrefix.length();
    }
}
