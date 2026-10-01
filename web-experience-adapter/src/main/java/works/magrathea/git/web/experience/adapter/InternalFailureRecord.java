package works.magrathea.git.web.experience.adapter;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Records the operator-facing failure behind a sanitized internal problem.
 *
 * <p>ADR-0011 keeps the transport response free of internals: an unexpected
 * production failure becomes one stable safe {@code internal-error} problem with
 * an opaque per-response {@code instance}. Without a server-side record that
 * failure is undiagnosable, so the same event is written here, correlated with
 * the response {@code instance} and carrying the underlying failure chain with
 * bounded messages. The response stays sanitized; the record stays operational.
 */
final class InternalFailureRecord {

    private static final Logger LOG =
            LoggerFactory.getLogger(InternalFailureRecord.class);

    /** Bound so one chained diagnostic cannot carry an unbounded payload. */
    private static final int MAX_MESSAGE_LENGTH = 512;

    /** Bound so a deep cause chain cannot grow the record without limit. */
    private static final int MAX_CHAIN_DEPTH = 8;

    private InternalFailureRecord() {
    }

    /**
     * Writes the one error-level record for a mapped internal problem.
     *
     * @param problemBody the sanitized problem response, whose {@code instance}
     *                    is the correlation identifier
     * @param failure     the unexpected production failure being mapped
     */
    static void record(Map<String, Object> problemBody, Throwable failure) {
        if (!LOG.isErrorEnabled()) {
            return;
        }
        Object instance = problemBody.get("instance");
        StringBuilder chain = new StringBuilder();
        Throwable current = failure;
        for (int depth = 0; current != null && depth < MAX_CHAIN_DEPTH; depth++) {
            if (depth > 0) {
                chain.append(" caused by ");
            }
            chain.append(current.getClass().getName());
            String message = current.getMessage();
            if (message != null && !message.isBlank()) {
                chain.append(": ").append(bounded(message));
            }
            if (current.getCause() == current) {
                break;
            }
            current = current.getCause();
        }
        LOG.error("Sanitized internal problem instance={} failure={}",
                instance == null ? "unavailable" : instance, chain,
                failure == null ? new Throwable("unknown failure") : failure);
    }

    private static String bounded(String message) {
        return message.length() <= MAX_MESSAGE_LENGTH
                ? message
                : message.substring(0, MAX_MESSAGE_LENGTH) + "[truncated]";
    }
}
