package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Command port that creates one explicit profile version and rejects replacement. */
@FunctionalInterface
public interface PublishImmutableProfileVersionPort {

    Mono<PublishedProfileVersion> publish(String authorizedPublisherId, PublishedProfileVersion profile);
}
