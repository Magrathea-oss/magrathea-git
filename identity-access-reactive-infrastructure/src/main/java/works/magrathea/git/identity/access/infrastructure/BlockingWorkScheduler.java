package works.magrathea.git.identity.access.infrastructure;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * Named bounded executors for sensitive blocking work that must not occupy
 * the reactive event loop. Each executor has a thread cap of 1 and a bounded
 * queue capacity of 8, matching the REQ-SQLITE-001 database-executor pattern.
 *
 * <p>Three named schedulers are defined:
 * <ul>
 *   <li>{@code argon2id-blocking-work} — Argon2id credential verification</li>
 *   <li>{@code key-generation-blocking-work} — installation signing-key generation</li>
 *   <li>{@code key-replacement-blocking-work} — owner-only atomic signing-key file replacement</li>
 * </ul>
 */
public final class BlockingWorkScheduler implements AutoCloseable {

    private static final int THREAD_CAP = 1;
    private static final int QUEUE_CAP = 8;

    private static final Map<String, BlockingWorkScheduler> REGISTRY = new ConcurrentHashMap<>();

    private final String name;
    private final Scheduler scheduler;

    private BlockingWorkScheduler(String name) {
        this.name = name;
        scheduler = Schedulers.newBoundedElastic(THREAD_CAP, QUEUE_CAP, name);
    }

    /**
     * Looks up or creates a named blocking-work scheduler.
     *
     * @param schedulerName the bounded executor name (e.g. {@code argon2id-blocking-work})
     * @return the scheduler wrapper
     * @throws IllegalArgumentException if the name is not one of the three defined schedulers
     */
    public static BlockingWorkScheduler forName(String schedulerName) {
        if (!isDefinedName(schedulerName)) {
            throw new IllegalArgumentException(
                    "Unknown blocking-work scheduler '" + schedulerName
                            + "'. Expected one of: argon2id-blocking-work, "
                            + "key-generation-blocking-work, key-replacement-blocking-work");
        }
        return REGISTRY.computeIfAbsent(schedulerName, BlockingWorkScheduler::new);
    }

    /**
     * Looks up an existing scheduler without creating it. Returns {@code null}
     * if no scheduler with that name has been created yet.
     */
    public static BlockingWorkScheduler lookup(String schedulerName) {
        return REGISTRY.get(schedulerName);
    }

    /**
     * Returns the Reactor {@link Scheduler} for submitting blocking work.
     */
    public Scheduler scheduler() {
        return scheduler;
    }

    /**
     * Returns the configured thread cap (always 1).
     */
    public int threadCap() {
        return THREAD_CAP;
    }

    /**
     * Returns the configured queue capacity (always 8).
     */
    public int queueCap() {
        return QUEUE_CAP;
    }

    /**
     * Returns the executor name.
     */
    public String name() {
        return name;
    }

    @Override
    public void close() {
        scheduler.dispose();
        REGISTRY.remove(name);
    }

    private static boolean isDefinedName(String name) {
        return "argon2id-blocking-work".equals(name)
                || "key-generation-blocking-work".equals(name)
                || "key-replacement-blocking-work".equals(name);
    }
}
