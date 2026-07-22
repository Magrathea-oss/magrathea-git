package works.magrathea.git.web.experience.adapter;

/**
 * Exception indicating a requested resource does not exist or is not readable.
 * Mapped to HTTP 404 with RFC 9457 {@code resource-not-found} problem type.
 */
public final class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
