package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Appends one immutable binding only if the exact current revision and hash still match. */
@FunctionalInterface
public interface AppendCompatibleUpgradeBindingPort {

    Mono<RepositoryProfileBinding> appendCompatibleUpgrade(
            String repositoryId,
            long expectedCurrentRevision,
            String expectedCurrentSemanticHash,
            RepositoryProfileBinding nextBinding);
}
