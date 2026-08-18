package works.magrathea.git.web.experience.adapter;

/**
 * Raised when the principal is not permitted to read the repository or view a
 * specific pull request (REQ-WEB-002). The REST adapter maps this to
 * {@code 403 Forbidden}; the adapter performs no policy itself and only relays
 * the denial produced by the code-review authorization ports.
 */
public final class PullRequestAccessDeniedException extends RuntimeException {

    public PullRequestAccessDeniedException(String message) {
        super(message);
    }
}
