package works.magrathea.git.governance.application;

import java.util.Map;
import java.util.Objects;

/** A YAML candidate carrying exact identity and already-normalized supported semantics. */
public record ValidatedPolicyProfile(
        String yaml,
        String family,
        String version,
        Map<String, String> normalizedSemanticFields) {

    public ValidatedPolicyProfile {
        Objects.requireNonNull(yaml, "yaml");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        normalizedSemanticFields = Map.copyOf(normalizedSemanticFields);
    }
}
