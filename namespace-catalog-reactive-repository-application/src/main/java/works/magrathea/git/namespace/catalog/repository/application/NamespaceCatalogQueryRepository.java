package works.magrathea.git.namespace.catalog.repository.application;

import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.NamespacePath;

public interface NamespaceCatalogQueryRepository {
    Flux<RepositoryRow> findRepositoriesIn(NamespacePath groupPath);

    Mono<RepositoryRow> findRepositoryByCanonicalPath(NamespacePath canonicalPath);

    /**
     * Resolves one repository by its stable {@code repository_id}.
     *
     * <p>The stable repository identity is resolved before any authorization
     * decision, so a canonical namespace route can never be used as
     * authorization evidence (REQ-NS-003). Returns {@code Mono.empty()} when no
     * repository row carries that identity.</p>
     *
     * @param repositoryId the stable repository identity (UUID)
     * @return the {@link RepositoryRow}, or empty when absent
     */
    Mono<RepositoryRow> findRepositoryById(java.util.UUID repositoryId);

    /**
     * Resolves a Repository's current parent to stable Group identity and returns the nearest
     * current positive Group grant. Any compatibility route is mapped exactly once before the
     * stable Identity and Access query.
     */
    Mono<GroupId> findCurrentPermissionGroup(
            String principalId,
            UUID repositoryId,
            RepositoryPermission permission);

    Mono<GovernedRepositoryMetadataRow> findGovernanceByCanonicalPath(String canonicalPath);
}
