package works.magrathea.git.namespace.catalog.repository.application;

import reactor.core.publisher.Mono;

/**
 * Command port for the current-state namespace group catalog.
 *
 * <p>The repository persists aggregate state through this narrow port; it never
 * receives an application command and invents domain events. Slug reservation
 * (the shared sibling namespace under a parent scope) is enforced here, so a
 * duplicate slug produces a typed conflict the application maps to HTTP 409.</p>
 */
public interface NamespaceGroupCatalogCommandRepository {

    /**
     * Persists a root group row, reserving its slug in the installation-root
     * sibling namespace. A duplicate root slug fails with a typed conflict.
     *
     * @param group the root {@link NamespaceGroupRow} to persist
     * @return the persisted row on success, or a typed conflict error
     */
    Mono<NamespaceGroupRow> createRootGroup(NamespaceGroupRow group);

    /**
     * Persists a subgroup row, reserving its slug in the shared sibling
     * namespace of its immutable parent scope. A duplicate slug under the same
     * parent scope fails with a typed conflict (HTTP 409).
     *
     * @param subgroup the subgroup {@link NamespaceGroupRow} to persist
     * @return the persisted row on success, or a typed conflict error
     */
    Mono<NamespaceGroupRow> createSubgroup(NamespaceGroupRow subgroup);

    /**
     * Persists a root group row together with the creator's current
     * {@code REPOSITORY_CREATE} group permission grant, in one transaction.
     *
     * <p>ADR-0018 authorizes this affordance: the principal who creates a group
     * holds repository-creation authority in it. The grant is written in the
     * same transaction as the group row and its sibling reservation, so no
     * committed group can exist without its creator grant. Authority still comes
     * only from the current grant tuple; the stable-identity creation ACL keeps
     * no administrator, route, inherited-grant, direct Repository-grant, or
     * legacy-table fallback.</p>
     *
     * @param group the root {@link NamespaceGroupRow} to persist
     * @param creatorPrincipalId immutable principal that created the group
     * @return the persisted row on success, or a typed conflict error
     */
    Mono<NamespaceGroupRow> createRootGroup(NamespaceGroupRow group, String creatorPrincipalId);

    /**
     * Persists a subgroup row together with the creator's current
     * {@code REPOSITORY_CREATE} group permission grant, in one transaction.
     *
     * <p>Same affordance and same atomicity boundary as
     * {@link #createRootGroup(NamespaceGroupRow, String)}.</p>
     *
     * @param subgroup the subgroup {@link NamespaceGroupRow} to persist
     * @param creatorPrincipalId immutable principal that created the subgroup
     * @return the persisted row on success, or a typed conflict error
     */
    Mono<NamespaceGroupRow> createSubgroup(NamespaceGroupRow subgroup, String creatorPrincipalId);
}
