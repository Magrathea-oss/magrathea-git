package works.magrathea.git.governance.application;

import java.util.Objects;

/**
 * Command to verify semantic parity between a bundled and a custom profile
 * for a given public governance primitive ({@code @REQ-GOV-037}).
 */
public record VerifySemanticParityCommand(
        String repositoryId,
        String principalId,
        String idempotencyKey,
        String requestFingerprint,
        long acceptedBindingRevision,
        String acceptedSemanticHash,
        String bundledFamily,
        String bundledVersion,
        String customFamily,
        String customVersion,
        String primitiveId) {
    public VerifySemanticParityCommand {
        requireText(repositoryId, "repositoryId");
        requireText(principalId, "principalId");
        requireText(idempotencyKey, "idempotencyKey");
        requireText(requestFingerprint, "requestFingerprint");
        requirePositiveRevision(acceptedBindingRevision, "acceptedBindingRevision");
        requireText(acceptedSemanticHash, "acceptedSemanticHash");
        requireText(bundledFamily, "bundledFamily");
        requireText(bundledVersion, "bundledVersion");
        requireText(customFamily, "customFamily");
        requireText(customVersion, "customVersion");
        requireText(primitiveId, "primitiveId");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }

    private static void requirePositiveRevision(long revision, String name) {
        if (revision < 1) throw new IllegalArgumentException(name + " must be positive");
    }
}
