package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Group;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.GroupSlug;

/**
 * Application command port for the namespace group catalog.
 *
 * <p>Command handlers delegate to verified domain behavior ({@code Group.admitRoot})
 * and persist resulting aggregate state through the narrow repository port. No
 * adapter invents domain events; the application owns orchestration only.</p>
 */
public interface GroupCatalogCommands {

    /**
     * Admits and persists a root group under the installation-root scope.
     *
     * @param slug the admitted root slug, validated by the domain grammar
     * @return the admitted root {@link Group} with its stable identity
     */
    Mono<Group> createRootGroup(GroupSlug slug);

    /**
     * Admits and persists a subgroup under a stable parent {@link GroupId}.
     *
     * <p>The shared sibling slug namespace is per parent scope, so a duplicate
     * slug under the same parent fails with a typed sibling-conflict (HTTP 409).
     * When the parent is absent, the command emits {@code Mono.empty()} and no
     * subgroup, reservation, or route is created.</p>
     *
     * @param parentId the stable parent {@link GroupId}
     * @param slug     the admitted subgroup slug, validated by the domain grammar
     * @return the admitted subgroup {@link Group}, or empty when the parent is absent
     */
    Mono<Group> createSubgroup(GroupId parentId, GroupSlug slug);
}
