package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.governance.repository.application.LifecycleAbandonCompletion;
import works.magrathea.git.governance.repository.application.LifecycleAbandonSnapshot;

/** Verified REQ-GOV-029 abandonment outcome; pull requests remain a separate decision. */
public record AbandonLifecycleReceipt(
        LifecycleAbandonCompletion completion,
        LifecycleAbandonSnapshot snapshot,
        boolean replayed) {
    public AbandonLifecycleReceipt {
        Objects.requireNonNull(completion, "completion");
        Objects.requireNonNull(snapshot, "snapshot");
    }
}
