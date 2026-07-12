package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;
/** Stores an immutable profile version after validation has succeeded. */
@FunctionalInterface
public interface ProfileVersionPublicationPort {

    Mono<String> publish(
            String authorizedAuthorId,
            String profileFamily,
            String repositoryId,
            String validatedYaml);
}
