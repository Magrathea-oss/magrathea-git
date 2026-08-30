package works.magrathea.git.bootstrap;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Runtime assembly values for the explicitly enabled LOCAL authentication mode. */
@ConfigurationProperties("magrathea.local-authentication")
public record LocalAuthenticationProperties(
        boolean enabled,
        String mode,
        URI publicOrigin,
        Path dataDirectory,
        UUID installationId,
        Capacity sqlite,
        Capacity credentialVerification,
        Capacity signing,
        Capacity tokenValidation,
        ReconciliationSchedule vanillaRepositoryReconciliation) {

    private static final ReconciliationSchedule DEFAULT_RECONCILIATION_SCHEDULE =
            new ReconciliationSchedule(
                    Duration.ofSeconds(30), Duration.ofMinutes(5), new Capacity(1, 1));

    Capacity effectiveTokenValidation() {
        return tokenValidation == null ? signing : tokenValidation;
    }

    ReconciliationSchedule effectiveVanillaRepositoryReconciliation() {
        return vanillaRepositoryReconciliation == null
                ? DEFAULT_RECONCILIATION_SCHEDULE
                : vanillaRepositoryReconciliation;
    }

    /** Immutable fixed-delay, cycle-deadline, and timing-capacity runtime configuration. */
    public record ReconciliationSchedule(
            Duration fixedDelay, Duration maximumCycleDuration, Capacity timing) {
        public ReconciliationSchedule {
            requirePositiveFinite(fixedDelay, "fixed delay");
            requirePositiveFinite(maximumCycleDuration, "maximum cycle duration");
            Objects.requireNonNull(timing, "timing");
        }

        private static void requirePositiveFinite(Duration duration, String subject) {
            Objects.requireNonNull(duration, subject);
            try {
                if (duration.toNanos() <= 0L) {
                    throw new IllegalArgumentException(
                            "Repository reconciliation " + subject + " must be positive");
                }
            } catch (ArithmeticException overflow) {
                throw new IllegalArgumentException(
                        "Repository reconciliation " + subject + " must be finite", overflow);
            }
        }
    }

    public record Capacity(int threadCap, int queueCap) {
        public Capacity {
            if (threadCap <= 0 || queueCap <= 0) {
                throw new IllegalArgumentException("Authentication capacity must be positive");
            }
        }
    }
}
