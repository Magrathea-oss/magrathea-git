package works.magrathea.git.bootstrap;

import java.util.Objects;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort;
import works.magrathea.git.git.repository.application.StableRepositoryRefDiscoveryContextPort.RepositoryContext;
import works.magrathea.git.namespace.catalog.application.GroupCatalogAuthorizationDeniedException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogResourceNotFoundException;
import works.magrathea.git.namespace.catalog.application.GroupCatalogService;

/**
 * Bootstrap anti-corruption layer from authorized catalog detail to Git reference discovery.
 *
 * <p>The namespace application performs its current identity lookup, RepositoryId ACL, detail
 * projection, and catalog-only navigation work through {@link GroupCatalogService}. This adapter
 * translates an allowed detail to stable UUID plus canonical path and conceals absent or denied
 * detail as an empty result. {@code canonicalPath} enters the Git application context only as a
 * response projection; no parent identity, capability, grant, or decision provenance enters it.
 * {@code canonicalPath} is never an authorization input or hosted-storage identity.</p>
 */
public final class GroupCatalogRepositoryRefDiscoveryContextAcl
        implements StableRepositoryRefDiscoveryContextPort {

    private final GroupCatalogService catalog;

    public GroupCatalogRepositoryRefDiscoveryContextAcl(GroupCatalogService catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    @Override
    public Mono<RepositoryContext> resolveAuthorizedContext(
            String principalId, UUID repositoryId) {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        return catalog.findRepositoryDetail(principalId, repositoryId)
                .map(detail -> new RepositoryContext(
                        detail.repositoryId(), detail.canonicalPath()))
                .onErrorResume(GroupCatalogResourceNotFoundException.class,
                        ignored -> Mono.empty())
                .onErrorResume(GroupCatalogAuthorizationDeniedException.class,
                        ignored -> Mono.empty());
    }
}
