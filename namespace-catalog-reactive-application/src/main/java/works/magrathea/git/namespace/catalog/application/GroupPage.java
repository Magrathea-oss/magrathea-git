package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import works.magrathea.git.namespace.catalog.domain.Group;

/**
 * Bounded one-level group page (projection/read model) returned to the REST surface.
 *
 * <p>Carries immediate child {@link Group}s (never a recursive descendant tree),
 * the page limit, and whether the listing is complete or truncated.</p>
 */
public record GroupPage(List<Group> groups, int limit, boolean hasMore) {

    public GroupPage {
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
