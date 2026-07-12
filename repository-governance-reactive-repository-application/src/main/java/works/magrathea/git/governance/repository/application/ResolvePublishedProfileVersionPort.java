package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Query port resolving an exact immutable family/version pair. */
@FunctionalInterface
public interface ResolvePublishedProfileVersionPort {

    Mono<PublishedProfileVersion> resolve(String family, String version);
}
