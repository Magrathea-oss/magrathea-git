package works.magrathea.git.identity.access.application;

import reactor.core.publisher.Mono;

/** Blocking-crypto port whose adapter must execute on dedicated bounded capacity. */
@FunctionalInterface
public interface LocalCredentialHashingPort {

    Mono<String> hash(char[] secret);
}
