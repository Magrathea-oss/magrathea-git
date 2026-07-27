package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record RequiredRef(String exactRef) implements Comparable<RequiredRef> {
    public RequiredRef {
        CompiledPolicyValidators.requireText(exactRef, "exactRef");
    }

    @Override
    public int compareTo(RequiredRef other) {
        return exactRef.compareTo(Objects.requireNonNull(other, "other").exactRef);
    }
}
