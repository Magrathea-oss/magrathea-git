package spec.works.magrathea.git.identity.access.domain;

import java.time.Duration;
import java.time.Instant;
import works.magrathea.git.identity.access.domain.DirectRemoteIpAddress;
import works.magrathea.git.identity.access.domain.LocalLoginAttemptKey;
import works.magrathea.git.identity.access.domain.LocalLoginRollingLimiter;

public class LocalLoginRollingLimiterSpec extends LocalLoginRollingLimiterSpecSupport {
    public void it_limits_the_sixth_attempt_for_the_pair_until_the_oldest_failure_leaves_the_window() {
        LocalLoginAttemptKey key =
                new LocalLoginAttemptKey(
                        new DirectRemoteIpAddress("2001:db8::44"), "local.admin");
        Instant firstFailureAt = Instant.parse("2026-07-16T12:00:00Z");
        LocalLoginRollingLimiter limiter = LocalLoginRollingLimiter.forKey(key);

        for (int minute = 0; minute < 5; minute++) {
            limiter = limiter.recordFailureAt(firstFailureAt.plus(Duration.ofMinutes(minute)));
        }

        LocalLoginRollingLimiter.AttemptDecision decision =
                limiter.decisionAt(firstFailureAt.plus(Duration.ofMinutes(5)));

        shouldEqual(decision, new LocalLoginRollingLimiter.Limited(600));
    }

    public void it_clears_the_pair_after_successful_authentication_without_changing_the_prior_limiter() {
        LocalLoginAttemptKey key =
                new LocalLoginAttemptKey(
                        new DirectRemoteIpAddress("2001:db8::60"), "local.admin");
        Instant firstFailureAt = Instant.parse("2026-07-16T12:00:00Z");
        LocalLoginRollingLimiter limiterWithFourFailures = LocalLoginRollingLimiter.forKey(key);

        for (int minute = 0; minute < 4; minute++) {
            limiterWithFourFailures =
                    limiterWithFourFailures.recordFailureAt(
                            firstFailureAt.plus(Duration.ofMinutes(minute)));
        }

        LocalLoginRollingLimiter clearedLimiter =
                limiterWithFourFailures.recordSuccessfulAuthentication();
        Instant immediateAttemptAt = firstFailureAt.plus(Duration.ofMinutes(4));

        shouldNotEqual(clearedLimiter, limiterWithFourFailures);
        shouldEqual(
                clearedLimiter.decisionAt(immediateAttemptAt),
                new LocalLoginRollingLimiter.Allowed());
        shouldEqual(
                limiterWithFourFailures
                        .recordFailureAt(immediateAttemptAt)
                        .decisionAt(immediateAttemptAt),
                new LocalLoginRollingLimiter.Limited(660));
    }
}
