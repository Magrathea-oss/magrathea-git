package works.magrathea.git.governance.application;

import java.util.Map;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;

/** A YAML candidate carrying exact identity and already-normalized supported semantics. */
public record ValidatedPolicyProfile(
        String yaml,
        String family,
        String version,
        Map<String, String> normalizedSemanticFields,
        CompiledPolicy compiledPolicy) {

    public ValidatedPolicyProfile {
        Objects.requireNonNull(yaml, "yaml");
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(version, "version");
        normalizedSemanticFields = Map.copyOf(normalizedSemanticFields);
        Objects.requireNonNull(compiledPolicy, "compiledPolicy");
    }
}
