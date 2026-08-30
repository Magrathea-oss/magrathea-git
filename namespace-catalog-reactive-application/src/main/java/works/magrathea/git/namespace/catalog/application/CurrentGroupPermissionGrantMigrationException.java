package works.magrathea.git.namespace.catalog.application;

/**
 * Sanitized failure exposed when the co-located SQLite adapter cannot migrate Identity and Access
 * current Group grants to stable Group identity.
 *
 * <p>The exception deliberately retains no data-bearing cause, schema detail, route, principal,
 * permission tuple, JDBC URL, or database path.</p>
 */
public final class CurrentGroupPermissionGrantMigrationException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final String SAFE_MESSAGE =
            "Current Group permission-grant migration failed";

    public CurrentGroupPermissionGrantMigrationException() {
        super(SAFE_MESSAGE);
    }

    public Category category() {
        return Category.GROUP_PERMISSION_GRANT_MIGRATION_FAILED;
    }

    /** Stable operational category for fail-closed startup handling. */
    public enum Category {
        GROUP_PERMISSION_GRANT_MIGRATION_FAILED
    }
}
