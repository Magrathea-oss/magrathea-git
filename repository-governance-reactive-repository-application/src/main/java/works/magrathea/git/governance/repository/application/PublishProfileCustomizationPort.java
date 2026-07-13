package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists exact publication intent and marks a draft published after immutable Git publication. */
public interface PublishProfileCustomizationPort {

    Mono<ProfileCustomizationDraft> preparePublication(
            String draftId,
            String authorId,
            String editedYaml,
            ProfileCustomizationPublication publication);

    Mono<ProfileCustomizationDraft> markPublished(
            String draftId,
            String authorId,
            ProfileCustomizationPublication publication);
}
