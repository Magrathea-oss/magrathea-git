package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;

/**
 * Application query port for the namespace group catalog.
 *
 * <p>Queries project current-state rows into domain {@link Group} values and
 * bounded one-level {@link GroupPage}s. One group fetch emits one result
 * ({@code Mono}); one group-navigation request emits one bounded page.</p>
 */
public interface GroupCatalogQueries {

    /**
     * Resolves one group by its stable {@link GroupId}.
     *
     * @param id the stable group identity
     * @return the {@link Group}, or {@code Mono.empty()} when absent
     */
    Mono<Group> findGroupById(GroupId id);

    /**
     * Lists installation-root groups as a bounded one-level page.
     *
     * @param limit the maximum number of root groups in one page
     * @return the bounded page, stating whether it is complete or truncated
     */
    Mono<GroupPage> listRootGroups(int limit);

    /**
     * Lists immediate subgroups of a parent group as a bounded one-level page.
     *
     * @param parentId the stable parent {@link GroupId}
     * @param limit    the maximum number of subgroups in one page
     * @return the bounded one-level page
     */
    Mono<GroupPage> listSubgroups(GroupId parentId, int limit);

    /**
     * Lists the immediate repositories of one group as a bounded one-level page.
     *
     * <p>Only repositories whose {@code group_path} equals the group's canonical
     * namespace path are included; repositories nested in descendant subgroups
     * are never projected. When the group is absent the query emits empty and no
     * repository page is built.</p>
     *
     * @param groupId the stable {@link GroupId} of the parent group
     * @param limit   the maximum number of repositories in one page
     * @return the bounded one-level repository page
     */
    Mono<RepositoryPage> listRepositories(GroupId groupId, int limit);
}
