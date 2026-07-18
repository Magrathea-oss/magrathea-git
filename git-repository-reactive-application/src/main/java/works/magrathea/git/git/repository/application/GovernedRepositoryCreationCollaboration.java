package works.magrathea.git.git.repository.application;

import reactor.core.publisher.Mono;

/** Delegates catalog metadata and exact Governance Git binding creation to its owning use case. */
@FunctionalInterface
public interface GovernedRepositoryCreationCollaboration {

    Mono<GovernedCatalogCreation> create(CreateRepositoryCollaborationCommand command);
}
