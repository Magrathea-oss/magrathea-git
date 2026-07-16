package works.magrathea.git.identity.access.application;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import reactor.core.publisher.Mono;
import works.magrathea.git.identity.access.domain.LocalLoginAttemptKey;
import works.magrathea.git.identity.access.domain.LocalLoginRollingLimiter;
import works.magrathea.git.identity.access.repository.application.LocalCredentialExchangeRepository;
import works.magrathea.git.identity.access.repository.application.LocalCredentialRecord;

/** REQ-AUTH-002 orchestration for durable, stateless local credential exchange. */
public final class LocalCredentialExchangeService implements ExchangeLocalCredentialUseCase {

    private final LocalCredentialExchangeRepository repository;
    private final LocalCredentialVerificationPort verifier;
    private final LocalAccessTokenIssuingPort tokenIssuer;
    private final Clock clock;

    public LocalCredentialExchangeService(
            LocalCredentialExchangeRepository repository,
            LocalCredentialVerificationPort verifier,
            LocalAccessTokenIssuingPort tokenIssuer,
            Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.verifier = Objects.requireNonNull(verifier, "verifier");
        this.tokenIssuer = Objects.requireNonNull(tokenIssuer, "tokenIssuer");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Mono<LocalCredentialExchangeResult> exchange(ExchangeLocalCredentialCommand command) {
        Objects.requireNonNull(command, "command");
        return Mono.defer(() -> exchangeAt(
                        command, clock.instant().truncatedTo(ChronoUnit.SECONDS)))
                .doFinally(ignored -> command.close());
    }

    private Mono<LocalCredentialExchangeResult> exchangeAt(
            ExchangeLocalCredentialCommand command, Instant attemptAt) {
        LocalLoginAttemptKey key = new LocalLoginAttemptKey(
                command.directRemoteIpAddress(), command.username());
        return repository.decisionAt(key, attemptAt)
                .flatMap(decision -> switch (decision) {
                    case LocalLoginRollingLimiter.Limited limited -> Mono.just(
                            new LocalCredentialExchangeResult.RateLimited(
                                    limited.retryAfterSeconds()));
                    case LocalLoginRollingLimiter.Allowed ignored -> authenticate(
                            command, key, attemptAt);
                });
    }

    private Mono<LocalCredentialExchangeResult> authenticate(
            ExchangeLocalCredentialCommand command,
            LocalLoginAttemptKey key,
            Instant attemptAt) {
        return repository.findByExactUsername(command.username())
                .flatMap(credential -> verify(command, credential))
                .flatMap(verified -> verified.credential().isPresent() && verified.matches()
                        ? authenticationSucceeded(key, verified.credential().orElseThrow(), attemptAt)
                        : authenticationFailed(key, attemptAt));
    }

    private Mono<Verification> verify(
            ExchangeLocalCredentialCommand command,
            Optional<LocalCredentialRecord> credential) {
        if (credential.isPresent()) {
            return verifier.verify(command.secret(), credential.orElseThrow().credentialPhc())
                    .map(matches -> new Verification(credential, matches));
        }
        return verifier.verifyAgainstDummyCredential(command.secret())
                .thenReturn(new Verification(Optional.empty(), false));
    }

    private Mono<LocalCredentialExchangeResult> authenticationSucceeded(
            LocalLoginAttemptKey key,
            LocalCredentialRecord credential,
            Instant issuedAt) {
        return repository.clearFailures(key)
                .then(tokenIssuer.issue(credential.principalId(), issuedAt))
                .map(LocalCredentialExchangeResult.Authenticated::new);
    }

    private Mono<LocalCredentialExchangeResult> authenticationFailed(
            LocalLoginAttemptKey key, Instant attemptAt) {
        return repository.registerFailure(key, attemptAt)
                .map(registration -> switch (registration) {
                    case LocalLoginRollingLimiter.Allowed ignored ->
                        new LocalCredentialExchangeResult.Rejected();
                    case LocalLoginRollingLimiter.Limited limited ->
                        new LocalCredentialExchangeResult.RateLimited(
                                limited.retryAfterSeconds());
                });
    }

    private record Verification(
            Optional<LocalCredentialRecord> credential, boolean matches) {
    }
}
