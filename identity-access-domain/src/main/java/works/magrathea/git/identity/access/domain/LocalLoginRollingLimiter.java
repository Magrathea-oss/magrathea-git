package works.magrathea.git.identity.access.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class LocalLoginRollingLimiter {
    private static final int FAILURE_LIMIT = 5;
    private static final Duration ROLLING_WINDOW = Duration.ofMinutes(15);

    private final LocalLoginAttemptKey key;
    private final List<Instant> countedFailures;

    private LocalLoginRollingLimiter(
            LocalLoginAttemptKey key, List<Instant> countedFailures) {
        this.key = Objects.requireNonNull(key);
        this.countedFailures = List.copyOf(countedFailures);
    }

    public static LocalLoginRollingLimiter forKey(LocalLoginAttemptKey key) {
        return new LocalLoginRollingLimiter(key, List.of());
    }

    public LocalLoginRollingLimiter recordFailureAt(Instant failureAt) {
        Objects.requireNonNull(failureAt);
        Instant windowStart = failureAt.minus(ROLLING_WINDOW);
        List<Instant> retained =
                countedFailures.stream()
                        .filter(recordedAt -> recordedAt.isAfter(windowStart))
                        .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
        retained.add(failureAt);
        retained.sort(Comparator.naturalOrder());
        int firstRetained = Math.max(0, retained.size() - FAILURE_LIMIT);
        return new LocalLoginRollingLimiter(key, retained.subList(firstRetained, retained.size()));
    }

    public LocalLoginRollingLimiter recordSuccessfulAuthentication() {
        return forKey(key);
    }

    public AttemptDecision decisionAt(Instant attemptAt) {
        Objects.requireNonNull(attemptAt);
        Instant windowStart = attemptAt.minus(ROLLING_WINDOW);
        List<Instant> failuresInWindow =
                countedFailures.stream()
                        .filter(recordedAt -> recordedAt.isAfter(windowStart))
                        .filter(recordedAt -> !recordedAt.isAfter(attemptAt))
                        .sorted()
                        .toList();
        if (failuresInWindow.size() < FAILURE_LIMIT) {
            return new Allowed();
        }

        Instant oldestLeavesAt = failuresInWindow.getFirst().plus(ROLLING_WINDOW);
        long retryAfterSeconds = Duration.between(attemptAt, oldestLeavesAt).toSeconds();
        return new Limited(retryAfterSeconds);
    }

    public sealed interface AttemptDecision permits Allowed, Limited {}

    public record Allowed() implements AttemptDecision {}

    public record Limited(long retryAfterSeconds) implements AttemptDecision {
        public Limited {
            if (retryAfterSeconds <= 0) {
                throw new IllegalArgumentException("Retry delay must be positive.");
            }
        }
    }
}
