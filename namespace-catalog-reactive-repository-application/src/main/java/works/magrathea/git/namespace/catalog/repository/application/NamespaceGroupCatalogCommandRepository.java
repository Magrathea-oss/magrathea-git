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
}
