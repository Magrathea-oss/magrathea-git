package works.magrathea.git.namespace.catalog.infrastructure;

/**
 * Migration failure raised by the SQLite schema backfill when a legacy catalog
 * already holds a cross-type sibling collision.
 *
 * <p>The shared sibling namespace invariant allows at most one reservation per
 * {@code (parentScope, siblingSlug)} between a child group and a repository
 * under the same parent scope. A pre-upgrade catalog may already hold both a
 * child-group slug and a repository name that share that parent scope. The
 * backfill must fail closed on such a collision instead of silently letting
 * {@code INSERT OR IGNORE} keep both source rows while reserving only the first
 * slug. Raising this typed error surfaces the migration problem to operators
 * rather than leaving the catalog in a state that violates the invariant.</p>
 */
public final class NamespaceCatalogMigrationCollisionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NamespaceCatalogMigrationCollisionException(String message) {
        super(message);
    }
}
