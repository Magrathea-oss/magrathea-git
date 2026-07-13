package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves the exact immutable Governance Git candidate named by a profile-binding request. */
@FunctionalInterface
public interface ResolvePublishedRequestProfileCandidatePort {

    Mono<PublishedProfileVersion> resolvePublishedRequestCandidate(String family, String version);
}
