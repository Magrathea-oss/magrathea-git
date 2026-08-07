package works.magrathea.git.namespace.catalog.application;

import java.util.Set;
import works.magrathea.git.namespace.catalog.domain.Group;

/**
 * Authorized group-fetch outcome produced by the application orchestrator.
 *
 * <p>Carries the resolved {@link Group}, its bounded one-level immediate-child
 * page and immediate-repository page, and the current principal's resolved
 * capability set. The {@code Mono.zip} aggregation of the three queries and the
 * ACL resolution happen here in the application layer; the thin adapter only
 * maps this view into a response representation.</p>
 *
 * @param group        the resolved {@link Group}
 * @param children     the bounded one-level immediate-child {@link GroupPage}
 * @param repositories the bounded one-level immediate-repository {@link RepositoryPage}
 * @param capabilities the current principal's resolved capability set
 */
public record GroupCatalogDetail(
        Group group,
        GroupPage children,
        RepositoryPage repositories,
        Set<String> capabilities) {
    public GroupCatalogDetail {
        java.util.Objects.requireNonNull(group, "group");
        java.util.Objects.requireNonNull(children, "children");
        java.util.Objects.requireNonNull(repositories, "repositories");
        java.util.Objects.requireNonNull(capabilities, "capabilities");
    }
}
