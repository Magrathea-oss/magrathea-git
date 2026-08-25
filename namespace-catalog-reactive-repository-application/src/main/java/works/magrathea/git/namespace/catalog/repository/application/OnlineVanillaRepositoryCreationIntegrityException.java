package works.magrathea.git.namespace.catalog.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Typed fail-closed boundary for online VANILLA begin/replay integrity conflicts. */
public final class OnlineVanillaRepositoryCreationIntegrityException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final UUID idempotencyKey;
    private final Reason reason;

    public OnlineVanillaRepositoryCreationIntegrityException(
            UUID idempotencyKey, Reason reason) {
        super("Online VANILLA Repository creation integrity failure: "
                + Objects.requireNonNull(reason, "reason"));
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        this.reason = reason;
    }

    public OnlineVanillaRepositoryCreationIntegrityException(
            UUID idempotencyKey, Reason reason, Throwable cause) {
        super("Online VANILLA Repository creation integrity failure: "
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

    /** Sanitized conflict categories; the detailed conflict matrix belongs to a later requirement. */
    public enum Reason {
        REQUEST_FINGERPRINT_CONFLICT,
        PARENT_GROUP_MISSING,
        SIBLING_CONFLICT,
        PARTIAL_OR_MISMATCHING_STATE,
        INVALID_PERSISTED_RESULT
    }
}
