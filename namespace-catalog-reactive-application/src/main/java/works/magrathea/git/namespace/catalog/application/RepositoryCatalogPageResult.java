package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.Set;

/**
 * Authorized repository-navigation page outcome produced by the application
 * orchestrator for the repository REST surface.
 *
 * <p>Carries the bounded one-level {@link RepositoryPage} and the current
 * principal's resolved capability set so the thin adapter can map
 * authorization-filtered HATEOAS affordances without performing any ACL
 * resolution or policy decision itself.</p>
 *
 * @param page         the bounded one-level {@link RepositoryPage}
 * @param capabilities the current principal's resolved capability set
 */
public record RepositoryCatalogPageResult(
        RepositoryPage page,
        Set<String> capabilities) {

    public RepositoryCatalogPageResult {
        Objects.requireNonNull(page, "page");
        Objects.requireNonNull(capabilities, "capabilities");
    }
}
