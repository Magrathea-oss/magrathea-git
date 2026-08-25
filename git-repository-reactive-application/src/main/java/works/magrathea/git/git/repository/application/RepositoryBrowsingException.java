package works.magrathea.git.git.repository.application;

import java.util.Objects;

/** Typed, presentation-neutral failure from an authorized repository browsing request. */
public final class RepositoryBrowsingException extends RuntimeException {

    public enum Reason {
        ACCESS_DENIED,
        INVALID_HEAD,
        INVALID_REF,
        INVALID_PATH,
        MISSING_OBJECT,
        NOT_A_TREE,
        NOT_A_BLOB,
        BLOB_TOO_LARGE,
        REQUEST_LIMIT_EXCEEDED,
        REF_LIMIT_EXCEEDED,
        TAG_PEEL_DEPTH_EXCEEDED,
        TAG_OBJECT_TOO_LARGE,
        REF_STATE_CHANGED,
        STORAGE_UNAVAILABLE
    }

    private final Reason reason;

    public RepositoryBrowsingException(Reason reason, String message) {
        super(Objects.requireNonNull(message, "message"));
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public RepositoryBrowsingException(Reason reason, String message, Throwable cause) {
        super(Objects.requireNonNull(message, "message"), cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason reason() {
        return reason;
    }
}
