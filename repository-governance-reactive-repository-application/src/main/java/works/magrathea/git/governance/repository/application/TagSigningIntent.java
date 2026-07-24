package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.TagSigningMode;

/**
 * Durable intent written before the tag signing capability evaluation.
 * Records the pinned facts that must remain stable through the capability check.
 */
public record TagSigningIntent(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String principalId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        TagSigningMode chosenTagMode,
        boolean providerAvailable,
        String providerId,
        String providerVersion,
        String immutableTrustInput,
        java.util.List<String> trustVersions) {

    public TagSigningIntent {
        repositoryId = requireText(repositoryId, "repositoryId");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        requestFingerprint = requireText(requestFingerprint, "requestFingerprint");
        principalId = requireText(principalId, "principalId");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        semanticHash = requireText(semanticHash, "semanticHash");
        Objects.requireNonNull(chosenTagMode, "chosenTagMode");
        providerId = requireText(providerId, "providerId");
        providerVersion = requireText(providerVersion, "providerVersion");
        immutableTrustInput = requireText(immutableTrustInput, "immutableTrustInput");
        trustVersions = java.util.List.copyOf(
                Objects.requireNonNull(trustVersions, "trustVersions"));
        trustVersions.forEach(v -> requireText(v, "trustVersion"));
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
