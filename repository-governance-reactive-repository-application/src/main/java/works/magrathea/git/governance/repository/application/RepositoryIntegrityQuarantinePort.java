package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Durable repository-scoped integrity admission fence and bounded evidence transaction. */
public interface RepositoryIntegrityQuarantinePort {

    Mono<Boolean> isQuarantined(String repositoryId);

    Mono<Void> activate(RepositoryIntegrityQuarantineEvidence evidence);
}
