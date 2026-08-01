package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;

public record PromoteCrossRepositoryObjectsCommand(
        String repositoryId,
        String principalId,
        String idempotencyKey,
        String requestFingerprint,
        long acceptedBindingRevision,
        String acceptedSemanticHash,
        String sourceRepositoryId,
        String targetRef,
        String expectedTargetObjectId,
        List<String> quarantineObjectIds) {
    public PromoteCrossRepositoryObjectsCommand {
        requireText(repositoryId, "repositoryId");
        requireText(principalId, "principalId");
        requireText(idempotencyKey, "idempotencyKey");
        requireText(requestFingerprint, "requestFingerprint");
        requirePositiveRevision(acceptedBindingRevision, "acceptedBindingRevision");
        requireText(acceptedSemanticHash, "acceptedSemanticHash");
        requireText(sourceRepositoryId, "sourceRepositoryId");
        requireText(targetRef, "targetRef");
        requireText(expectedTargetObjectId, "expectedTargetObjectId");
        Objects.requireNonNull(quarantineObjectIds, "quarantineObjectIds");
        quarantineObjectIds.forEach(id -> requireText(id, "quarantineObjectId"));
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
