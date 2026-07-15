package works.magrathea.git.governance.application;

import java.util.Objects;
import works.magrathea.git.governance.repository.application.ReleaseFinishCompletion;

/** Durable result of one exact finish-release request. */
public record FinishReleaseReceipt(ReleaseFinishCompletion completion, boolean replayed) {
    public FinishReleaseReceipt {
        Objects.requireNonNull(completion, "completion");
    }
}
