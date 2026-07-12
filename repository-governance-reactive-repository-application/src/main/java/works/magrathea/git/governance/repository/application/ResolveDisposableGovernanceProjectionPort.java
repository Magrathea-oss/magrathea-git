package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Behavior-focused query seam for rebuilt, explicitly non-authoritative governance views. */
public interface ResolveDisposableGovernanceProjectionPort {
    Mono<PublishedProfileVersion> resolveProjectedProfile(String family, String version);

    Mono<RepositoryProfileBinding> resolveProjectedBinding(String repositoryId);

    Mono<String> projectionManifestHash();
}
