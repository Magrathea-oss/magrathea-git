package works.magrathea.git.namespace.catalog.application;

/**
 * Exception indicating a namespace-catalog group is absent or not readable.
 *
 * <p>Absent and unreadable groups collapse to the same application error so the
 * adapter maps both to one concealed RFC 9457 {@code resource-not-found} 404
 * (REQ-WEB-017); no group-existence detail is ever exposed.</p>
 */
public final class GroupCatalogResourceNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public GroupCatalogResourceNotFoundException(String message) {
        super(message);
    }
}
