package works.magrathea.git.governance.application;

import java.util.Objects;

/** A YAML candidate that passed only the supported-schema safety validation. */
public record ValidatedPolicyProfile(String yaml) {
    public ValidatedPolicyProfile {
        Objects.requireNonNull(yaml, "yaml");
    }
}
