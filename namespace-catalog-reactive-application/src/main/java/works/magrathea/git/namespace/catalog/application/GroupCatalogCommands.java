package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.Group;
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
}
