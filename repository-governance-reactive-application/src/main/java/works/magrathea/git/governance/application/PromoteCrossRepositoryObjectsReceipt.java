package works.magrathea.git.governance.application;

public record PromoteCrossRepositoryObjectsReceipt(
        String sourceRepositoryId,
        String targetRepositoryId,
        String targetRef,
        String expectedTargetObjectId,
        String newTargetObjectId,
        boolean atomicRefUpdate,
        boolean sourceUnchanged,
        long bindingRevision,
        String semanticHash) {
    public PromoteCrossRepositoryObjectsReceipt {
        requireText(sourceRepositoryId, "sourceRepositoryId");
        requireText(targetRepositoryId, "targetRepositoryId");
        requireText(targetRef, "targetRef");
        requireText(expectedTargetObjectId, "expectedTargetObjectId");
        requireText(newTargetObjectId, "newTargetObjectId");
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
