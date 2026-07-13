package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves only an acknowledgement with the exact actor, repository, revision, and hashes. */
@FunctionalInterface
public interface ResolveSemanticDiffAcknowledgementPort {

    Mono<SemanticDiffAcknowledgement> resolveSemanticDiffAcknowledgement(
            String actorId,
            String repositoryId,
            long expectedBindingRevision,
            String currentSemanticHash,
            String candidateSemanticHash);
}
