package works.magrathea.git.namespace.catalog.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Bounded one-level repository page (projection/read model) returned to the
 * REST surface.
 *
 * <p>Carries the immediate repositories of one group (never repositories nested
 * in descendant subgroups), the page limit, and whether the listing is complete
 * or truncated. Repositories are 0..N, so the page keeps the bounded one-level
 * contract explicit and avoids unbounded {@code collectList()} in production
 * chains.</p>
 */
public record RepositoryPage(
        List<RepositoryListItem> repositories, int limit, boolean hasMore, Optional<String> nextCursor) {

    public RepositoryPage(List<RepositoryListItem> repositories, int limit, boolean hasMore) {
        this(repositories, limit, hasMore, Optional.empty());
    }

    public RepositoryPage {
        repositories = List.copyOf(repositories);
        Objects.requireNonNull(nextCursor, "nextCursor");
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
