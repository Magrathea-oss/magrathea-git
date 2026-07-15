package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;

/** Validation outcome; it intentionally makes no compilation or evaluation claim. */
public sealed interface PolicyYamlValidation {

    record Rejected(
            PolicyRejectionReason reason,
            List<PolicyValidationDiagnostic> diagnostics) implements PolicyYamlValidation {
        public Rejected(PolicyRejectionReason reason) {
            this(reason, List.of());
        }

        public Rejected {
            Objects.requireNonNull(reason, "reason");
            diagnostics = List.copyOf(diagnostics);
        }
    }

    record Passed(ValidatedPolicyProfile profile) implements PolicyYamlValidation {
        public Passed {
            Objects.requireNonNull(profile, "profile");
        }
    }
}
