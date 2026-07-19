package works.magrathea.git.governance.repository.application;

import java.util.Objects;

/** Reopened durable accepted audit containing both pre-mutation intent and verified completion. */
public record AcceptedReceivePackAudit(
        AcceptedReceivePackIntent intent,
        AcceptedReceivePackCompletion completion) {

    public AcceptedReceivePackAudit {
        Objects.requireNonNull(intent, "intent");
        Objects.requireNonNull(completion, "completion");
        if (!intent.attemptId().equals(completion.attemptId())) {
            throw new IllegalArgumentException("Accepted intent and completion attempt IDs differ");
        }
    }
}
