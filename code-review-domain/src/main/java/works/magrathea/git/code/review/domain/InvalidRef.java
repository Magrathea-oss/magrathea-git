package works.magrathea.git.code.review.domain;

/**
 * Typed error thrown when a Git ref string is invalid.
 */
public final class InvalidRef extends RuntimeException {
    public InvalidRef(String message) {
        super(message);
    }

    public InvalidRef(String message, Throwable cause) {
        super(message, cause);
    }
}
