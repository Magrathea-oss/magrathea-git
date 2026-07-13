package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves immutable lifetime metadata for a task-named profile-binding request. */
@FunctionalInterface
public interface ResolveRequestBindingRepositoryMetadataPort {

    Mono<RequestBindingRepositoryMetadata> resolveRequestBindingMetadata(String canonicalPath);
}
