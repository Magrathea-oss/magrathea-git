package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Exact accepted facts persisted before lifecycle-start Git effects. */
public record LifecycleStartIntent(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String principalId,
        String operation,
        String instance,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String originRef,
        String expectedOriginObjectId,
        String destinationRef) {

    public LifecycleStartIntent {
        require(repositoryId, "repositoryId");
        require(idempotencyKey, "idempotencyKey");
        require(requestFingerprint, "requestFingerprint");
        require(principalId, "principalId");
        require(operation, "operation");
        require(instance, "instance");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        require(profileFamily, "profileFamily");
        require(profileVersion, "profileVersion");
        require(semanticHash, "semanticHash");
        require(originRef, "originRef");
        require(expectedOriginObjectId, "expectedOriginObjectId");
        require(destinationRef, "destinationRef");
    }

    private static void require(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
