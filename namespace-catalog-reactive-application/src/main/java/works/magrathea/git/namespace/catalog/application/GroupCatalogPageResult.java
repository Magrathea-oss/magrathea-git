package works.magrathea.git.namespace.catalog.application;

import java.util.Set;

/**
 * Authorized group-navigation page outcome produced by the application
 * orchestrator.
 *
 * <p>Carries the bounded one-level page and the resolved capability set so the
 * thin adapter can map authorization-filtered HATEOAS affordances without
 * performing any ACL resolution or policy decision itself.</p>
 *
 * @param page         the bounded one-level {@link GroupPage}
 * @param capabilities the current principal's resolved capability set
 */
public record GroupCatalogPageResult(GroupPage page, Set<String> capabilities) {
    public GroupCatalogPageResult {
        java.util.Objects.requireNonNull(page, "page");
        java.util.Objects.requireNonNull(capabilities, "capabilities");
    }
}
