package works.magrathea.git.governance.application;

import java.util.Objects;

/** Validation outcome; it intentionally makes no compilation or evaluation claim. */
public sealed interface PolicyYamlValidation {

    record Rejected(PolicyRejectionReason reason) implements PolicyYamlValidation {
        public Rejected {
            Objects.requireNonNull(reason, "reason");
        }
    }

    record Passed(ValidatedPolicyProfile profile) implements PolicyYamlValidation {
        public Passed {
            Objects.requireNonNull(profile, "profile");
        }
    }
}
