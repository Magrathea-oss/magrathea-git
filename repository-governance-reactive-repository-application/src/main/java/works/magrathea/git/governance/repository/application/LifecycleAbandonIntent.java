package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Exact accepted abandonment facts persisted before the source-ref deletion. */
public record LifecycleAbandonIntent(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String principalId,
        String operation,
        String instance,
        String lifecycleSnapshotId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String sourceRef,
        String expectedSourceObjectId) {

    public LifecycleAbandonIntent {
        require(repositoryId, "repositoryId");
        require(idempotencyKey, "idempotencyKey");
        require(requestFingerprint, "requestFingerprint");
        require(principalId, "principalId");
        require(operation, "operation");
        require(instance, "instance");
        require(lifecycleSnapshotId, "lifecycleSnapshotId");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        require(profileFamily, "profileFamily");
        require(profileVersion, "profileVersion");
        require(semanticHash, "semanticHash");
        require(sourceRef, "sourceRef");
        require(expectedSourceObjectId, "expectedSourceObjectId");
    }

    private static void require(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
