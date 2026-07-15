package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Verified Git and lifecycle evidence stored after a lifecycle start. */
public record LifecycleStartCompletion(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String originRef,
        String originObjectId,
        String destinationRef,
        String destinationObjectId,
        Map<String, String> refsBefore,
        Map<String, String> refsAfter,
        Set<String> objectsBefore,
        Set<String> objectsAfter,
        boolean expectedZeroCas,
        boolean verified,
        boolean crossStoreAtomic) {

    public LifecycleStartCompletion {
        require(repositoryId, "repositoryId");
        require(idempotencyKey, "idempotencyKey");
        require(requestFingerprint, "requestFingerprint");
        require(originRef, "originRef");
        require(originObjectId, "originObjectId");
        require(destinationRef, "destinationRef");
        require(destinationObjectId, "destinationObjectId");
        refsBefore = Map.copyOf(Objects.requireNonNull(refsBefore, "refsBefore"));
        refsAfter = Map.copyOf(Objects.requireNonNull(refsAfter, "refsAfter"));
        objectsBefore = Set.copyOf(Objects.requireNonNull(objectsBefore, "objectsBefore"));
        objectsAfter = Set.copyOf(Objects.requireNonNull(objectsAfter, "objectsAfter"));
        if (crossStoreAtomic) throw new IllegalArgumentException("crossStoreAtomic must be false");
    }

    private static void require(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
