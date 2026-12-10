package works.magrathea.git.git.repository.application;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** An activity observation for the exact commit at a captured local branch tip. */
public record BranchActivity(Status status, Optional<Instant> committedAt) {
    public enum Status { ACTIVE, STALE, UNAVAILABLE }
    public enum Filter { ALL, ACTIVE, STALE }

    public BranchActivity {
        Objects.requireNonNull(status);
        Objects.requireNonNull(committedAt);
        if (committedAt.isPresent() == (status == Status.UNAVAILABLE)) {
            throw new IllegalArgumentException("Branch activity must carry the observed date when available");
        }
    }

    public static BranchActivity observe(Optional<Instant> committedAt, LocalDate asOf) {
        Instant cutoff = asOf.minusMonths(3).atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant endOfDay = asOf.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return committedAt.filter(date -> date.isBefore(endOfDay))
                .map(date -> new BranchActivity(date.isBefore(cutoff) ? Status.STALE : Status.ACTIVE, Optional.of(date)))
                .orElseGet(() -> new BranchActivity(Status.UNAVAILABLE, Optional.empty()));
    }

    public boolean matches(Filter filter) {
        return switch (filter) {
            case ALL -> true;
            case ACTIVE -> status == Status.ACTIVE;
            case STALE -> status == Status.STALE;
        };
    }

    /** Activity filter and the date carried by a filtered continuation. */
    public record Search(Filter filter, Optional<LocalDate> asOf) {
        public static final Search ALL = new Search(Filter.ALL, Optional.empty());

        public Search {
            Objects.requireNonNull(filter);
            Objects.requireNonNull(asOf);
        }

        public void verifyContinuation(Optional<RefSearchCursor> continuation) {
            if (asOf.isPresent() != (filter != Filter.ALL && continuation.isPresent())) {
                throw new IllegalArgumentException("Only filtered continuations carry their activity date");
            }
        }
    }

    /** The exact branch window at the search's UTC date, with one observation for each distinct tip. */
    public record Window(Filter filter, LocalDate asOf, Map<String, BranchActivity> byTip) {
        public Window {
            Objects.requireNonNull(filter);
            Objects.requireNonNull(asOf);
            byTip = Map.copyOf(byTip);
        }
    }
}
