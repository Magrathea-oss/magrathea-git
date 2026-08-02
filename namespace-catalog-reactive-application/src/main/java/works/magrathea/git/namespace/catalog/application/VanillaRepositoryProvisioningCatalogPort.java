package works.magrathea.git.namespace.catalog.application;

import reactor.core.publisher.Mono;

/**
 * Catalog-side exact-result boundary for {@code REQ-REPO-004}.
 *
 * <p>The claim owns only namespace mapping and direct grants. It neither reads nor writes
 * governance profile, binding, or repository-governance metadata.</p>
 */
public interface VanillaRepositoryProvisioningCatalogPort {

    Mono<VanillaRepositoryProvisioningCatalogEntry> findByCanonicalPath(String canonicalPath);

    Mono<VanillaRepositoryProvisioningCatalogEntry> claim(
            VanillaRepositoryProvisioningCatalogEntry requested);
}
