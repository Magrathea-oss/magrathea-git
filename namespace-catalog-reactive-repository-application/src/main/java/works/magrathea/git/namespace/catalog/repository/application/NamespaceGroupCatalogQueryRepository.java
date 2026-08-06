package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/**
 * Query port for the current-state namespace group catalog.
 *
 * <p>Queries return bounded one-level pages or a single row by stable
 * {@link GroupId}; they never project a recursive descendant tree. A group
 * page is a projection/read model, distinct from the current-state rows that
 * back it.</p>
 */
public interface NamespaceGroupCatalogQueryRepository {

    /**
     * Lists installation-root groups as a bounded one-level page.
     *
     * @param limit the maximum number of root groups in one page
     * @return the bounded page, including whether it is complete or truncated
     */
    Mono<NamespaceGroupCatalogPage> findRootGroups(int limit);

    /**
     * Lists immediate subgroups of a parent group as a bounded one-level page.
     *
     * @param parentId the stable parent {@link GroupId}
     * @param limit    the maximum number of subgroups in one page
     * @return the bounded one-level page, or empty when the parent is absent
     */
    Mono<NamespaceGroupCatalogPage> findSubgroups(GroupId parentId, int limit);

    /**
     * Resolves one group by its stable {@link GroupId}.
     *
     * @param id the stable group identity
     * @return the row, or {@code Mono.empty()} when absent
     */
    Mono<NamespaceGroupRow> findGroupById(GroupId id);
}
