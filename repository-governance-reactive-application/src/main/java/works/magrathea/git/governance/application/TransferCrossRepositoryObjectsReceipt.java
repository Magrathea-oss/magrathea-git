package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;

public record TransferCrossRepositoryObjectsReceipt(
        String sourceRepositoryId,
        String targetRepositoryId,
        String targetRef,
        String expectedTargetObjectId,
        List<String> quarantineObjectIds,
        long packSizeBytes,
        int objectCount,
        int deltaDepth,
        boolean success,
        long bindingRevision,
        String semanticHash) {
    public TransferCrossRepositoryObjectsReceipt {
        requireText(sourceRepositoryId, "sourceRepositoryId");
        requireText(targetRepositoryId, "targetRepositoryId");
        requireText(targetRef, "targetRef");
        requireText(expectedTargetObjectId, "expectedTargetObjectId");
        Objects.requireNonNull(quarantineObjectIds, "quarantineObjectIds");
        quarantineObjectIds.forEach(id -> requireText(id, "quarantineObjectId"));
        requirePositiveRevision(bindingRevision, "bindingRevision");
        requireText(semanticHash, "semanticHash");
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }

    private static void requirePositiveRevision(long revision, String name) {
        if (revision < 1) throw new IllegalArgumentException(name + " must be positive");
    }
}
