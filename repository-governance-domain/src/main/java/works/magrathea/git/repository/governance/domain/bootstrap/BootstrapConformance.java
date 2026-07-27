package works.magrathea.git.repository.governance.domain.bootstrap;

import java.util.List;
import java.util.Objects;

public record BootstrapConformance(boolean conforms, List<BootstrapViolation> violations) {
    public BootstrapConformance {
        violations = List.copyOf(Objects.requireNonNull(violations, "violations"));
        if (conforms != violations.isEmpty()) {
            throw new IllegalArgumentException("conforms must agree with violations");
        }
    }
}
