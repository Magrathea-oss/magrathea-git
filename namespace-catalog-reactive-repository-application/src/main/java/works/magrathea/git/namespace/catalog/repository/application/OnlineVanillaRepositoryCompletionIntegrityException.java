package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Typed, sanitized fail-closed boundary for online VANILLA completion integrity. */
public final class OnlineVanillaRepositoryCompletionIntegrityException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final UUID idempotencyKey;
    private final Reason reason;

    public OnlineVanillaRepositoryCompletionIntegrityException(
            UUID idempotencyKey, Reason reason) {
        super("Online VANILLA Repository completion integrity failure: "
                + Objects.requireNonNull(reason, "reason"));
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        this.reason = reason;
    }

    public OnlineVanillaRepositoryCompletionIntegrityException(
            UUID idempotencyKey, Reason reason, Throwable cause) {
        super("Online VANILLA Repository completion integrity failure: "
                        + Objects.requireNonNull(reason, "reason"),
                cause);
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        this.reason = reason;
    }

    public UUID idempotencyKey() {
        return idempotencyKey;
    }

    public Reason reason() {
        return reason;
    }

    public enum Reason {
        INTENT_NOT_AVAILABLE,
        INVALID_FROZEN_RESULT,
        COMPLETION_EVIDENCE_MISMATCH,
        CONDITIONAL_COMPLETION_CONFLICT
    }
}
