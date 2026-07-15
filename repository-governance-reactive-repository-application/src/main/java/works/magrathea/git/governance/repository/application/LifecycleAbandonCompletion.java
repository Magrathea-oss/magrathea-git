package works.magrathea.git.governance.repository.application;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Verified Git deletion, lifecycle transition, audit, and explanation evidence. */
public record LifecycleAbandonCompletion(
        String repositoryId,
        String idempotencyKey,
        String requestFingerprint,
        String lifecycleSnapshotId,
        String sourceRef,
        String sourceObjectId,
        Map<String, String> refsBefore,
        Map<String, String> refsAfter,
        Set<String> objectsBefore,
        Set<String> objectsAfter,
        boolean expectedIdCas,
        boolean verified,
        boolean sourceObjectReadable,
        String lifecycleState,
        String auditEvent,
        Map<String, String> explanation,
        boolean crossStoreAtomic) {

    public LifecycleAbandonCompletion {
        require(repositoryId, "repositoryId");
        require(idempotencyKey, "idempotencyKey");
        require(requestFingerprint, "requestFingerprint");
        require(lifecycleSnapshotId, "lifecycleSnapshotId");
        require(sourceRef, "sourceRef");
        require(sourceObjectId, "sourceObjectId");
        refsBefore = Map.copyOf(Objects.requireNonNull(refsBefore, "refsBefore"));
        refsAfter = Map.copyOf(Objects.requireNonNull(refsAfter, "refsAfter"));
        objectsBefore = Set.copyOf(Objects.requireNonNull(objectsBefore, "objectsBefore"));
        objectsAfter = Set.copyOf(Objects.requireNonNull(objectsAfter, "objectsAfter"));
        require(lifecycleState, "lifecycleState");
        require(auditEvent, "auditEvent");
        explanation = Map.copyOf(Objects.requireNonNull(explanation, "explanation"));
        if (crossStoreAtomic) throw new IllegalArgumentException("crossStoreAtomic must be false");
    }

    private static void require(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
