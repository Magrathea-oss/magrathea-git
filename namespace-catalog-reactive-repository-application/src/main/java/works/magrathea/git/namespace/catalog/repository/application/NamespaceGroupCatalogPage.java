package works.magrathea.git.namespace.catalog.repository.application;

import java.util.List;

/**
 * Bounded one-level projection page returned by the current-state group catalog.
 *
 * <p>Carries an ordered list of {@link NamespaceGroupRow} rows (immediate children
 * only, never a recursive descendant tree), the page limit that bounded the query,
 * and whether the page is truncated. {@code complete()} and {@code truncated()}
 * are mutually exclusive statements about the bounded listing.</p>
 */
public record NamespaceGroupCatalogPage(
        List<NamespaceGroupRow> groups,
        int limit,
        boolean hasMore) {

    public NamespaceGroupCatalogPage {
        groups = List.copyOf(groups);
    }

    /** True when this bounded page is complete (no further page exists). */
    public boolean complete() {
        return !hasMore;
    }

    /** True when this bounded page is truncated (a further page exists). */
    public boolean truncated() {
        return hasMore;
    }
}
