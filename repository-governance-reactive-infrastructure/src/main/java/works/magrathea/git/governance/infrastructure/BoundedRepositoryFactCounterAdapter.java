package works.magrathea.git.governance.infrastructure;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.FactCount;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.RepositoryFactCounterPort;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Bound;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Unavailability;

/** Bounded fact-counter adapter which never materializes a complete command, ref, or graph fixture. */
public final class BoundedRepositoryFactCounterAdapter
        implements RepositoryFactCounterPort, AutoCloseable {

    private final Map<Bound, CursorFactory> sources;
    private final Scheduler scheduler;

    public BoundedRepositoryFactCounterAdapter(Map<Bound, CursorFactory> sources) {
        Objects.requireNonNull(sources, "sources");
        EnumMap<Bound, CursorFactory> copy = new EnumMap<>(Bound.class);
        copy.putAll(sources);
        this.sources = Map.copyOf(copy);
        this.scheduler = Schedulers.newBoundedElastic(2, 32, "bounded-repository-facts");
    }

    @Override
    public Mono<FactCount> count(Bound bound, long stopAfter) {
        Objects.requireNonNull(bound, "bound");
        if (stopAfter <= 0L) {
            throw new IllegalArgumentException("Fact counter stop must be positive.");
        }
        CursorFactory source = sources.get(bound);
        if (source == null) {
            return Mono.just(new FactCount.Unavailable(
                    Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS));
        }
        return Mono.fromCallable(() -> countSynchronously(source, stopAfter)).subscribeOn(scheduler);
    }

    private FactCount countSynchronously(CursorFactory source, long stopAfter) throws Exception {
        try (FactCursor cursor = source.open()) {
            long observed = 0L;
            while (observed < stopAfter) {
                if (!cursor.advance()) {
                    return new FactCount.Counted(observed, true);
                }
                observed++;
            }
            return new FactCount.Counted(observed, false);
        } catch (FactUnavailableException unavailable) {
            return new FactCount.Unavailable(unavailable.reason());
        }
    }

    /** Controlled source for high-cardinality contract tests; it generates no fact objects. */
    public static CursorFactory generated(long count) {
        if (count < 0L) {
            throw new IllegalArgumentException("Generated fact count cannot be negative.");
        }
        return () -> new FactCursor() {
            private long remaining = count;

            @Override
            public boolean advance() {
                if (remaining == 0L) {
                    return false;
                }
                remaining--;
                return true;
            }
        };
    }

    /** Controlled typed acquisition signal used without wall-clock sleeps. */
    public static CursorFactory unavailable(Unavailability reason) {
        Objects.requireNonNull(reason, "reason");
        return () -> new FactCursor() {
            @Override
            public boolean advance() {
                throw new FactUnavailableException(reason);
            }
        };
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    @FunctionalInterface
    public interface CursorFactory {
        FactCursor open() throws Exception;
    }

    @FunctionalInterface
    public interface FactCursor extends AutoCloseable {
        boolean advance() throws Exception;

        @Override
        default void close() throws Exception {
        }
    }

    private static final class FactUnavailableException extends RuntimeException {
        private final Unavailability reason;

        private FactUnavailableException(Unavailability reason) {
            super("Repository facts are unavailable");
            this.reason = reason;
        }

        private Unavailability reason() {
            return reason;
        }
    }
}
