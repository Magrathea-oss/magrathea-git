package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeConformanceEvidence;

/** Inspects real hosted Git refs without exposing JGit to the application layer. */
@FunctionalInterface
public interface InspectCompatibleUpgradeConformancePort {

    Mono<CompatibleUpgradeConformanceEvidence> inspectCompatibleUpgradeConformance(
            CompatibleUpgradeConformanceRequest request);
}
