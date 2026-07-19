package works.magrathea.git.governance.repository.application;

import reactor.core.publisher.Mono;

/** Durable accepted receive-pack intent/completion journal. */
public interface PersistAcceptedReceivePackAuditPort {

    Mono<Void> recordAcceptedIntent(AcceptedReceivePackIntent intent);

    Mono<Void> recordAcceptedCompletion(AcceptedReceivePackCompletion completion);
}
