package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Current durable view of the exact lifecycle record selected for abandonment. */
public record LifecycleAbandonSnapshot(
        String repositoryId,
        String snapshotId,
        String startOperation,
        String instance,
        String lifecycleRef,
        String state,
        String originRef,
        String recordedSourceObjectId) {

    public LifecycleAbandonSnapshot {
        require(repositoryId, "repositoryId");
        require(snapshotId, "snapshotId");
        require(startOperation, "startOperation");
        require(instance, "instance");
        require(lifecycleRef, "lifecycleRef");
        require(state, "state");
        require(originRef, "originRef");
        require(recordedSourceObjectId, "recordedSourceObjectId");
    }

    private static void require(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
