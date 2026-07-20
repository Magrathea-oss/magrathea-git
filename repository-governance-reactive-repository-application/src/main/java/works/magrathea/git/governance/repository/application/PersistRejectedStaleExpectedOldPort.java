package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Durable terminal port for an admitted receive-pack rejected by JGit's expected-old recheck. */
public interface PersistRejectedStaleExpectedOldPort {

    Mono<Void> recordRejectedStaleExpectedOld(RejectedStaleExpectedOld rejection);
}
