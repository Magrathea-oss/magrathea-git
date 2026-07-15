package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Immutable durable lifecycle-start snapshot. */
public record LifecycleStartSnapshot(
        String repositoryId,
        String operation,
        String instance,
        String lifecycleRef,
        String state,
        String originRef,
        String originObjectId) {

    public LifecycleStartSnapshot {
        require(repositoryId, "repositoryId");
        require(operation, "operation");
        require(instance, "instance");
        require(lifecycleRef, "lifecycleRef");
        require(state, "state");
        require(originRef, "originRef");
        require(originObjectId, "originObjectId");
    }

    private static void require(String value, String name) {
        if (Objects.requireNonNull(value, name).isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
