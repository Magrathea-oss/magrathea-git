package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves durable mutable customization state by its stable draft identifier. */
@FunctionalInterface
public interface ResolveProfileCustomizationDraftPort {

    Mono<ProfileCustomizationDraft> resolveDraft(String draftId);
}
