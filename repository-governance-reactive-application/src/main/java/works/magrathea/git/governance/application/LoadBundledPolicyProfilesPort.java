package works.magrathea.git.governance.application;

import reactor.core.publisher.Flux;

/** Outbound port for ordered bundled artifacts that have passed the public policy engine. */
@FunctionalInterface
public interface LoadBundledPolicyProfilesPort {

    Flux<ValidatedPolicyProfile> loadInCatalogOrder();
}
