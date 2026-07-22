package works.magrathea.git.identity.access.infrastructure;

import java.util.Objects;
import java.util.concurrent.RejectedExecutionException;

/**
 * Detects {@link RejectedExecutionException} from bounded-queue saturation
 * and maps it to a controlled {@code SCHEDULER_SATURATION} outcome without
 * exposing internal scheduler details.
 *
 * <p>The typed outcome is stable and does not leak queue capacity, thread-pool
 * boundaries, or scheduler implementation class names.
 */
public final class OverloadGuard {

    private final String outcome;
    private final String diagnostic;

    private OverloadGuard(String outcome, String diagnostic) {
        this.outcome = outcome;
        this.diagnostic = diagnostic;
    }

    /**
     * Evaluates a {@link RejectedExecutionException} produced by a bounded
     * scheduler and returns a stable typed diagnostic.
     *
     * @param rejection the rejection exception from a bounded scheduler
     * @return a controlled overload outcome
     * @throws NullPointerException if rejection is null
     * @throws IllegalArgumentException if the exception is not a scheduler rejection
     */
    public static OverloadGuard evaluate(RejectedExecutionException rejection) {
        Objects.requireNonNull(rejection, "rejection");
        String message = rejection.getMessage();
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException(
                    "RejectedExecutionException must carry a non-blank diagnostic message");
        }
        return new OverloadGuard(
                "SCHEDULER_SATURATION",
                "Blocking-work scheduler rejected a task: queue is saturated");
    }

    /**
     * Returns the stable outcome identifier ({@code SCHEDULER_SATURATION}).
     */
    public String outcome() {
        return outcome;
    }

    /**
     * Returns a human-readable diagnostic without internal scheduler details.
     */
    public String diagnostic() {
        return diagnostic;
    }
}
