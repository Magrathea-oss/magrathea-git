package works.magrathea.git.governance.application;

import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.repository.application.NamespaceCatalogQueryRepository;

/** REQ-GOV-001 query joining catalog lifetime metadata with authoritative Governance Git binding. */
public final class ViewRepositoryGovernanceUseCase {

    private final NamespaceCatalogQueryRepository catalog;
    private final ResolveRepositoryGovernanceBindingAuthority bindings;

    public ViewRepositoryGovernanceUseCase(
            NamespaceCatalogQueryRepository catalog,
            ResolveRepositoryGovernanceBindingAuthority bindings) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        this.bindings = Objects.requireNonNull(bindings, "bindings");
    }

    public Mono<RepositoryGovernanceView> view(String canonicalPath) {
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        return catalog.findGovernanceByCanonicalPath(canonicalPath)
                .flatMap(metadata -> bindings.resolve(metadata.repositoryId().toString())
                        .map(binding -> {
                            if (!metadata.lifetimeGovernanceFamily().equals(binding.family())) {
                                throw new IllegalStateException(
                                        "Catalog lifetime family conflicts with authoritative binding");
                            }
                            return new RepositoryGovernanceView(
                                    metadata.repositoryId(),
                                    metadata.canonicalPath(),
                                    metadata.lifetimeGovernanceFamily(),
                                    binding.revision(),
                                    binding.version(),
                                    binding.semanticHash(),
                                    metadata.writeState(),
                                    false);
                        }));
    }
}
