package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.governance.repository.application.LifecycleStartCompletion;
import works.magrathea.git.governance.repository.application.LifecycleStartSnapshot;

/** Verified lifecycle-start outcome. */
public record StartLifecycleReceipt(
        LifecycleStartCompletion completion,
        LifecycleStartSnapshot snapshot,
        boolean replayed) {
    public StartLifecycleReceipt {
        Objects.requireNonNull(completion, "completion");
        Objects.requireNonNull(snapshot, "snapshot");
    }
}
