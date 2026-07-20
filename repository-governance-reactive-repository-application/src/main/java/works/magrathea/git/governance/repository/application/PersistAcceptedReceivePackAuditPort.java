package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Durable accepted receive-pack intent/completion journal. */
public interface PersistAcceptedReceivePackAuditPort extends PersistRejectedStaleExpectedOldPort {

    Mono<Void> recordAcceptedIntent(AcceptedReceivePackIntent intent);

    Mono<Void> recordAcceptedCompletion(AcceptedReceivePackCompletion completion);
}
