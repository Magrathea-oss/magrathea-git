package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;

/**
 * Accepted typed command facts that must still match execution-time authorities
 * and provider availability for a tag signing capability evaluation.
 * Tag signing is a capability check — it does not modify refs.
 * <p>The compiledPolicy carries the profile's tag signing mode for evaluation,
 * because tag signing mode evaluation is about a candidate profile being
 * published, bound, or preflighted, not the currently bound profile.</p>
 */
public record TagSigningCommand(
        String repositoryId,
        String principalId,
        TagSigningMode chosenTagMode,
        boolean providerAvailable,
        String providerId,
        String providerVersion,
        String immutableTrustInput,
        java.util.List<String> trustVersions,
        CompiledPolicy compiledPolicy,
        String profileFamily,
        String profileVersion,
        long bindingRevision,
        String bindingSemanticHash,
        String idempotencyKey,
        String fingerprint) {

    public TagSigningCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        principalId = requireText(principalId, "principalId");
        Objects.requireNonNull(chosenTagMode, "chosenTagMode");
        providerId = requireText(providerId, "providerId");
        providerVersion = requireText(providerVersion, "providerVersion");
        immutableTrustInput = requireText(immutableTrustInput, "immutableTrustInput");
        trustVersions = java.util.List.copyOf(
                Objects.requireNonNull(trustVersions, "trustVersions"));
        trustVersions.forEach(v -> requireText(v, "trustVersion"));
        Objects.requireNonNull(compiledPolicy, "compiledPolicy");
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        bindingSemanticHash = requireText(bindingSemanticHash, "bindingSemanticHash");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        fingerprint = requireText(fingerprint, "fingerprint");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
