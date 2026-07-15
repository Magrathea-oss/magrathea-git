package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.governance.repository.application.HotfixFinishCompletion;

/** Result of finish-hotfix, including exact durable replay provenance. */
public record FinishHotfixReceipt(HotfixFinishCompletion completion, boolean replayed) {
    public FinishHotfixReceipt {
        Objects.requireNonNull(completion, "completion");
    }
}
