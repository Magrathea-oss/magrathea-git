package works.magrathea.git.namespace.catalog.repository.application;

import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupRoute;
import works.magrathea.git.namespace.catalog.domain.GroupScope;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;
import works.magrathea.git.namespace.catalog.domain.InstallationRootScope;

/**
 * Current-state repository row for the namespace-catalog {@code Group} aggregate.
 *
 * <p>Mirrors the aggregate's stable identity ({@link GroupId}), its admitted slug,
 * its sealed {@link GroupScope}, and its canonical {@link GroupRoute}. This is the
 * current-state repository for groups/parents/slugs; it is not an event store and
 * carries no event-sourcing machinery.</p>
 */
public record NamespaceGroupRow(
        GroupId id,
        GroupSlug slug,
        GroupScope scope,
        GroupRoute route) {

    /** True when this row represents an installation-root (top-level) group. */
    public boolean isRoot() {
        return scope instanceof InstallationRootScope;
    }
}
