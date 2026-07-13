package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Persists an intent before Git mutation and completes it after the immutable append. */
public interface PersistCompatibleUpgradeAuditPort {

    Mono<Void> beginCompatibleUpgrade(CompatibleUpgradeAuditIntent intent);

    Mono<Void> completeCompatibleUpgrade(CompatibleUpgradeAuditCompletion completion);
}
