package works.magrathea.git.governance.application;

import java.util.Objects;

/** Observable result of the public policy authoring command. */
public sealed interface PolicyAuthoringResult {

    record Rejected(String reasonCode, String sanitizedMessage) implements PolicyAuthoringResult {
        public Rejected {
            Objects.requireNonNull(reasonCode, "reasonCode");
            Objects.requireNonNull(sanitizedMessage, "sanitizedMessage");
        }
    }

    record Published(String immutableVersionId) implements PolicyAuthoringResult {
        public Published {
            Objects.requireNonNull(immutableVersionId, "immutableVersionId");
        }
    }
}
