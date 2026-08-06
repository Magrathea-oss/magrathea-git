package works.magrathea.git.namespace.catalog.application;

/**
 * Application boundary failure for a duplicate slug within a shared sibling
 * namespace. Mapped by the REST surface to HTTP 409 {@code sibling-conflict}.
 */
public final class GroupCatalogSiblingConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public GroupCatalogSiblingConflictException(String message) {
        super(message);
    }
}
