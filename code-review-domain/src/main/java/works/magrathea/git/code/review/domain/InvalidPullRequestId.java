package works.magrathea.git.code.review.domain;

/**
 * Typed error thrown when a {@link PullRequestId} cannot be constructed.
 */
public final class InvalidPullRequestId extends RuntimeException {
    public InvalidPullRequestId(String message) {
        super(message);
    }

    public InvalidPullRequestId(String message, Throwable cause) {
        super(message, cause);
    }
}
