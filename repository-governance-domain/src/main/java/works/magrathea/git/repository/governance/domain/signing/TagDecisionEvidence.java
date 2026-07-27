package works.magrathea.git.repository.governance.domain.signing;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record TagDecisionEvidence(
        String providerId,
        String providerVersion,
        String immutableTrustInput,
        List<String> trustVersions) {
    public TagDecisionEvidence {
        CompiledPolicyValidators.requireText(providerId, "providerId");
        CompiledPolicyValidators.requireText(providerVersion, "providerVersion");
        CompiledPolicyValidators.requireText(immutableTrustInput, "immutableTrustInput");
        trustVersions = Objects.requireNonNull(trustVersions, "trustVersions").stream()
                .map(version -> CompiledPolicyValidators.requireText(version, "trustVersion"))
                .sorted()
                .distinct()
                .toList();
    }
}
