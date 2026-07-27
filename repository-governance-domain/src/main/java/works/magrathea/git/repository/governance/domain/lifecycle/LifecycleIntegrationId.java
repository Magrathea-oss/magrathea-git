package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleIntegrationId(String value) implements Comparable<LifecycleIntegrationId> {
    public LifecycleIntegrationId {
        CompiledPolicyValidators.requireSingleRefSegment(value, "value");
    }

    @Override
    public int compareTo(LifecycleIntegrationId other) {
        return value.compareTo(Objects.requireNonNull(other, "other").value);
    }
}
