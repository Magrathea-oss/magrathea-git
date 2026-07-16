package works.magrathea.git.identity.access.repository.application;

import java.time.Instant;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.LocalLoginAttemptKey;
import works.magrathea.git.identity.access.domain.LocalLoginRollingLimiter;

/** Durable credential lookup and exact-pair rolling-login-policy port. */
public interface LocalCredentialExchangeRepository {

    Mono<Optional<LocalCredentialRecord>> findByExactUsername(String username);

    Mono<LocalLoginRollingLimiter.AttemptDecision> decisionAt(
            LocalLoginAttemptKey key, Instant attemptAt);

    Mono<LocalLoginRollingLimiter.AttemptDecision> registerFailure(
            LocalLoginAttemptKey key, Instant failureAt);

    Mono<Void> clearFailures(LocalLoginAttemptKey key);
}
