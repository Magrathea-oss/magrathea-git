package works.magrathea.git.bootstrap;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** LOCAL identity/catalog settings, shared by bearer authentication and explicit open web access. */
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
                    Duration.ofSeconds(30),
                    Duration.ofMinutes(5),
                    new Capacity(1, 1),
                    1);

    Capacity effectiveTokenValidation() {
        return tokenValidation == null ? signing : tokenValidation;
    }

    ReconciliationSchedule effectiveVanillaRepositoryReconciliation() {
        return vanillaRepositoryReconciliation == null
                ? DEFAULT_RECONCILIATION_SCHEDULE
                : vanillaRepositoryReconciliation;
    }

    /** Immutable cadence, whole-cycle deadline, batch limit, and timing-capacity configuration. */
    public record ReconciliationSchedule(
            Duration fixedDelay,
            Duration maximumCycleDuration,
            Capacity timing,
            @DefaultValue("1") int maximumCandidatesPerCycle) {
        public ReconciliationSchedule {
            requirePositiveFinite(fixedDelay, "fixed delay");
            requirePositiveFinite(maximumCycleDuration, "maximum cycle duration");
            Objects.requireNonNull(timing, "timing");
            if (maximumCandidatesPerCycle < 1 || maximumCandidatesPerCycle > 32) {
                throw new IllegalArgumentException(
                        "Repository reconciliation maximum candidates per cycle "
                                + "must be between 1 and 32");
            }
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
