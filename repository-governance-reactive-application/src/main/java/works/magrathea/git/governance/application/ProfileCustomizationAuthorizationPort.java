package works.magrathea.git.governance.application;

import reactor.core.publisher.Mono;

/** Resolves current author permission for an exact repository and published source identity. */
@FunctionalInterface
public interface ProfileCustomizationAuthorizationPort {

    Mono<Boolean> mayCustomize(
            String authorId,
            String repositoryId,
            String sourceFamily,
            String sourceVersion);
}
