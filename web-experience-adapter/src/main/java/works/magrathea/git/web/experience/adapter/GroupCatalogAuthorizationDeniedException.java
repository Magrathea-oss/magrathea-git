package works.magrathea.git.web.experience.adapter;

/**
 * Exception indicating the current principal is not authorized for a
 * namespace-catalog mutation. Mapped to HTTP 403 with a safe RFC 9457
 * {@code forbidden} problem; no reservation, route, or group is created.
 */
public final class GroupCatalogAuthorizationDeniedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public GroupCatalogAuthorizationDeniedException(String message) {
        super(message);
    }
}
