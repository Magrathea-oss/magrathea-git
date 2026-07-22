package works.magrathea.git.web.experience.adapter;

/**
 * Exception indicating a mutation carried a stale expected repository revision.
 * Mapped to HTTP 409 with RFC 9457 {@code stale-state} problem type.
 */
public final class StaleStateException extends RuntimeException {

    public StaleStateException(String message) {
        super(message);
    }
}
