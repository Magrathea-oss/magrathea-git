package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Resolves exact immutable source and its introducing Governance Git revision. */
@FunctionalInterface
public interface ResolveProfileCustomizationSourcePort {

    Mono<ProfileCustomizationSource> resolveCustomizationSource(String family, String version);
}
