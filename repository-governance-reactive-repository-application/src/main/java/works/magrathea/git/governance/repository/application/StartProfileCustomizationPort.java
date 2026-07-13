package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Starts one durable non-enforcing customization draft with exact replay semantics. */
@FunctionalInterface
public interface StartProfileCustomizationPort {

    Mono<ProfileCustomizationDraft> start(ProfileCustomizationDraft draft);
}
