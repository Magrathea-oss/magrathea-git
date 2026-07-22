package works.magrathea.git.code.review.domain;

/**
 * Typed error thrown when a {@link PullRequest} cannot be constructed or a
 * state transition is invalid.
 */
public final class InvalidPullRequest extends RuntimeException {
    public InvalidPullRequest(String message) {
        super(message);
    }

    public InvalidPullRequest(String message, Throwable cause) {
        super(message, cause);
    }
}
