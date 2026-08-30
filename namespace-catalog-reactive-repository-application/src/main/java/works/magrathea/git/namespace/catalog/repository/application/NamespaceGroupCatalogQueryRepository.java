package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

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

    /**
     * Resolves one group by its canonical namespace route.
     *
     * <p>Maps a compatibility canonical path exactly once to stable {@link GroupId} before
     * authorization queries and also supports HATEOAS navigation projection. Returns
     * {@code Mono.empty()} when no group row carries that canonical route; ambiguous current
     * routes fail as integrity errors rather than selecting a first row.</p>
     *
     * @param path the canonical route (namespace path) of the group
     * @return the row, or empty when absent
     */
    Mono<NamespaceGroupRow> findGroupByCanonicalPath(NamespacePath path);

    /**
     * Lists repositories located directly in a group's namespace path as a
     * bounded one-level page.
     *
     * <p>This is an immediate, non-recursive sibling query: only repositories
     * whose {@code group_path} equals {@code groupPath} are returned, never
     * repositories nested in descendant subgroups. The result is emitted as a
     * {@code Flux} (0..N) that carries at most {@code limit + 1} rows, so a
     * downstream page can detect truncation without ever materializing the full
     * repository set: the limit is applied at the storage/query level, never
     * after eagerly loading every row.</p>
     *
     * @param groupPath the canonical namespace path of the parent group
     * @param limit     the maximum number of repositories in one page
     * @return the immediate repositories of that group, 0..N but bounded by {@code limit + 1}
     */
    Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath, int limit);
}
