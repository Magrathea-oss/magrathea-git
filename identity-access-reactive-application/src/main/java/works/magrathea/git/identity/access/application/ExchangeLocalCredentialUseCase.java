package works.magrathea.git.identity.access.application;

import reactor.core.publisher.Mono;

/** Application boundary for REQ-AUTH-002 local credential exchange. */
@FunctionalInterface
public interface ExchangeLocalCredentialUseCase {

    Mono<LocalCredentialExchangeResult> exchange(ExchangeLocalCredentialCommand command);
}
