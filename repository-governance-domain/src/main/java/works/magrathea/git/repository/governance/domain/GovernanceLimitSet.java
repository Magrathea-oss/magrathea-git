package works.magrathea.git.repository.governance.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Pattern;

/** Immutable semantic resource bounds for repository-governance decisions. */
public final class GovernanceLimitSet {
    private static final String V1_ID = "gov-limits-v1";
    private static final Pattern VERSIONED_ID =
            Pattern.compile("[a-z0-9](?:[a-z0-9-]*[a-z0-9])?-v[1-9][0-9]*");
    private static final Map<Bound, Long> V1_MAXIMA = v1Maxima();
    private static final GovernanceLimitSet V1 = new GovernanceLimitSet(V1_ID, V1_MAXIMA);

    private final String id;
    private final List<Limit> limits;
    private final List<Limit> deterministicLimits;
    private final Map<Bound, Long> maxima;
    private final String canonicalForm;
    private final String semanticHash;

    private GovernanceLimitSet(String id, Map<Bound, Long> suppliedMaxima) {
        this.id = requireVersionedId(id);
        Objects.requireNonNull(suppliedMaxima, "suppliedMaxima");
        if (!suppliedMaxima.keySet().equals(java.util.Set.of(Bound.values()))) {
            throw new IllegalArgumentException("Every semantic bound must have exactly one maximum.");
        }

        EnumMap<Bound, Long> copiedMaxima = new EnumMap<>(Bound.class);
        for (Bound bound : Bound.values()) {
            Long maximum = Objects.requireNonNull(
                    suppliedMaxima.get(bound), "Maximum for " + bound.stableId());
            if (maximum <= 0L) {
                throw new IllegalArgumentException(
                        "Maximum for " + bound.stableId() + " must be positive.");
            }
            copiedMaxima.put(bound, maximum);
        }
        if (V1_ID.equals(id) && !copiedMaxima.equals(V1_MAXIMA)) {
            throw new IllegalArgumentException(
                    "Changed semantic limits require a different named limit-set version.");
        }

        maxima = Map.copyOf(copiedMaxima);
        limits = java.util.Arrays.stream(Bound.values())
                .map(bound -> new Limit(bound, copiedMaxima.get(bound), bound.unit()))
                .toList();
        deterministicLimits = limits.stream()
                .filter(limit -> limit.bound().deterministic())
                .toList();
        canonicalForm = canonicalize(id, limits);
        semanticHash = sha256(canonicalForm);
    }

    public static GovernanceLimitSet v1() {
        return V1;
    }

    public static GovernanceLimitSet versioned(String id, Map<Bound, Long> maxima) {
        return new GovernanceLimitSet(id, maxima);
    }

    public String id() {
        return id;
    }

    public List<Limit> limits() {
        return limits;
    }

    public List<Limit> deterministicLimits() {
        return deterministicLimits;
    }

    public Map<Bound, Long> maxima() {
        return maxima;
    }

    public long maximum(Bound bound) {
        Objects.requireNonNull(bound, "bound");
        return maxima.get(bound);
    }

    public String canonicalForm() {
        return canonicalForm;
    }

    public String semanticHash() {
        return semanticHash;
    }

    public Assessment assess(Context context, Usage usage) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(usage, "usage");
        for (Limit limit : deterministicLimits) {
            long observed = usage.observedCounters().get(limit.bound());
            if (observed > limit.maximum()) {
                Outcome outcome = switch (context) {
                    case PUBLICATION -> Outcome.REJECTED;
                    case MUTATION -> Outcome.DENIED_RESOURCE_BOUND;
                };
                return new Assessment(
                        outcome,
                        Optional.of(evidence(limit, OptionalLong.of(observed))));
            }
        }
        return new Assessment(Outcome.ALLOWED, Optional.empty());
    }

    public Assessment unavailable(
            Context context, Operation operation, Unavailability unavailability) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(unavailability, "unavailability");
        Bound bound = unavailability == Unavailability.ALLOCATION_RESERVATION_FAILED
                ? Bound.ACCOUNTED_ALLOCATION_BYTES
                : operation.deadlineBound();
        return new Assessment(
                Outcome.RETRYABLE_RESOURCE_UNAVAILABLE,
                Optional.of(evidence(limit(bound), OptionalLong.empty())));
    }

    private Evidence evidence(Limit limit, OptionalLong observed) {
        return new Evidence(
                id,
                semanticHash,
                limit.bound().stableId(),
                limit.maximum(),
                observed);
    }

    private Limit limit(Bound bound) {
        return limits.get(bound.ordinal());
    }

    private static String canonicalize(String id, List<Limit> limits) {
        StringBuilder canonical = new StringBuilder(id).append('\n');
        limits.forEach(limit -> canonical
                .append(limit.bound().stableId())
                .append('|')
                .append(limit.maximum())
                .append('|')
                .append(limit.unit())
                .append('\n'));
        return canonical.toString();
    }

    private static String sha256(String canonicalForm) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(canonicalForm.getBytes(StandardCharsets.UTF_8));
            return "sha256:" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private static String requireVersionedId(String id) {
        Objects.requireNonNull(id, "id");
        if (!VERSIONED_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Limit-set ID must be a stable versioned name.");
        }
        return id;
    }

    private static Map<Bound, Long> v1Maxima() {
        EnumMap<Bound, Long> maxima = new EnumMap<>(Bound.class);
        maxima.put(Bound.YAML_UTF8_BYTES, 256L * 1024L);
        maxima.put(Bound.PARSED_NODES, 8_192L);
        maxima.put(Bound.NESTING_DEPTH, 32L);
        maxima.put(Bound.SCALAR_UTF8_BYTES, 16L * 1024L);
        maxima.put(Bound.MATCHERS, 1_024L);
        maxima.put(Bound.TYPED_DECLARATIONS, 64L);
        maxima.put(Bound.REQUIRED_CHECKS_PER_DECLARATION, 32L);
        maxima.put(Bound.DISTINCT_CHECK_REFERENCES, 256L);
        maxima.put(Bound.RECEIVE_PACK_COMMANDS, 256L);
        maxima.put(Bound.REFS_SCANNED, 10_000L);
        maxima.put(Bound.ACTIVE_LIFECYCLE_RECORDS, 256L);
        maxima.put(Bound.UNIQUE_COMMITS, 100_000L);
        maxima.put(Bound.PARENT_EDGES, 200_000L);
        maxima.put(Bound.ACCOUNTED_ALLOCATION_BYTES, 32L * 1024L * 1024L);
        maxima.put(Bound.DIAGNOSTICS, 64L);
        maxima.put(Bound.DIAGNOSTIC_UTF8_BYTES, 1_024L);
        maxima.put(Bound.ENCODED_OUTPUT_BYTES, 16L * 1024L);
        maxima.put(Bound.PARSE_COMPILE_DEADLINE_MILLIS, 2_000L);
        maxima.put(Bound.PURE_EVALUATION_DEADLINE_MILLIS, 250L);
        maxima.put(Bound.FACT_ACQUISITION_DEADLINE_MILLIS, 5_000L);
        return Map.copyOf(maxima);
    }

    public enum Context {
        PUBLICATION,
        MUTATION
    }

    public enum Outcome {
        ALLOWED,
        REJECTED,
        DENIED_RESOURCE_BOUND,
        RETRYABLE_RESOURCE_UNAVAILABLE
    }

    public enum Operation {
        PARSE_COMPILE(Bound.PARSE_COMPILE_DEADLINE_MILLIS),
        PURE_EVALUATION(Bound.PURE_EVALUATION_DEADLINE_MILLIS),
        FACT_ACQUISITION(Bound.FACT_ACQUISITION_DEADLINE_MILLIS);

        private final Bound deadlineBound;

        Operation(Bound deadlineBound) {
            this.deadlineBound = deadlineBound;
        }

        private Bound deadlineBound() {
            return deadlineBound;
        }
    }

    public enum Unavailability {
        SCHEDULER_SATURATION,
        DEADLINE_EXPIRED,
        CANCELLED_BEFORE_COMPLETE_FACTS,
        ALLOCATION_RESERVATION_FAILED
    }

    public enum Unit {
        BYTES,
        COUNT,
        DEPTH,
        MILLISECONDS
    }

    public enum Bound {
        YAML_UTF8_BYTES("GOV-LIMIT-YAML-UTF8-BYTES", Unit.BYTES, true),
        PARSED_NODES("GOV-LIMIT-PARSED-NODES", Unit.COUNT, true),
        NESTING_DEPTH("GOV-LIMIT-NESTING-DEPTH", Unit.DEPTH, true),
        SCALAR_UTF8_BYTES("GOV-LIMIT-SCALAR-UTF8-BYTES", Unit.BYTES, true),
        MATCHERS("GOV-LIMIT-MATCHERS", Unit.COUNT, true),
        TYPED_DECLARATIONS("GOV-LIMIT-TYPED-DECLARATIONS", Unit.COUNT, true),
        REQUIRED_CHECKS_PER_DECLARATION(
                "GOV-LIMIT-REQUIRED-CHECKS-PER-DECLARATION", Unit.COUNT, true),
        DISTINCT_CHECK_REFERENCES(
                "GOV-LIMIT-DISTINCT-CHECK-REFERENCES", Unit.COUNT, true),
        RECEIVE_PACK_COMMANDS("GOV-LIMIT-RECEIVE-PACK-COMMANDS", Unit.COUNT, true),
        REFS_SCANNED("GOV-LIMIT-REFS-SCANNED", Unit.COUNT, true),
        ACTIVE_LIFECYCLE_RECORDS(
                "GOV-LIMIT-ACTIVE-LIFECYCLE-RECORDS", Unit.COUNT, true),
        UNIQUE_COMMITS("GOV-LIMIT-UNIQUE-COMMITS", Unit.COUNT, true),
        PARENT_EDGES("GOV-LIMIT-PARENT-EDGES", Unit.COUNT, true),
        ACCOUNTED_ALLOCATION_BYTES(
                "GOV-LIMIT-ACCOUNTED-ALLOCATION-BYTES", Unit.BYTES, true),
        DIAGNOSTICS("GOV-LIMIT-DIAGNOSTICS", Unit.COUNT, true),
        DIAGNOSTIC_UTF8_BYTES("GOV-LIMIT-DIAGNOSTIC-UTF8-BYTES", Unit.BYTES, true),
        ENCODED_OUTPUT_BYTES("GOV-LIMIT-ENCODED-OUTPUT-BYTES", Unit.BYTES, true),
        PARSE_COMPILE_DEADLINE_MILLIS(
                "GOV-LIMIT-PARSE-COMPILE-DEADLINE-MILLIS", Unit.MILLISECONDS, false),
        PURE_EVALUATION_DEADLINE_MILLIS(
                "GOV-LIMIT-PURE-EVALUATION-DEADLINE-MILLIS", Unit.MILLISECONDS, false),
        FACT_ACQUISITION_DEADLINE_MILLIS(
                "GOV-LIMIT-FACT-ACQUISITION-DEADLINE-MILLIS", Unit.MILLISECONDS, false);

        private final String stableId;
        private final Unit unit;
        private final boolean deterministic;

        Bound(String stableId, Unit unit, boolean deterministic) {
            this.stableId = stableId;
            this.unit = unit;
            this.deterministic = deterministic;
        }

        public String stableId() {
            return stableId;
        }

        public Unit unit() {
            return unit;
        }

        private boolean deterministic() {
            return deterministic;
        }
    }

    public record Limit(Bound bound, long maximum, Unit unit) {
        public Limit {
            Objects.requireNonNull(bound, "bound");
            Objects.requireNonNull(unit, "unit");
            if (maximum <= 0L) {
                throw new IllegalArgumentException("Limit maximum must be positive.");
            }
            if (unit != bound.unit()) {
                throw new IllegalArgumentException("Limit unit must match its bound.");
            }
        }
    }

    public record Usage(Map<Bound, Long> observedCounters) {
        public Usage {
            Objects.requireNonNull(observedCounters, "observedCounters");
            java.util.Set<Bound> deterministicBounds = java.util.Arrays.stream(Bound.values())
                    .filter(Bound::deterministic)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            if (!observedCounters.keySet().equals(deterministicBounds)) {
                throw new IllegalArgumentException(
                        "Complete usage must contain every deterministic bound and no others.");
            }
            EnumMap<Bound, Long> copied = new EnumMap<>(Bound.class);
            observedCounters.forEach((bound, observed) -> {
                Objects.requireNonNull(bound, "bound");
                Objects.requireNonNull(observed, "observed");
                if (observed < 0L) {
                    throw new IllegalArgumentException("Observed counters cannot be negative.");
                }
                copied.put(bound, observed);
            });
            observedCounters = Map.copyOf(copied);
        }

        public static Usage complete(Map<Bound, Long> observedCounters) {
            return new Usage(observedCounters);
        }
    }

    public record Evidence(
            String limitSetId,
            String limitSetHash,
            String boundId,
            long configuredLimit,
            OptionalLong observedCounter) {
        public Evidence {
            Objects.requireNonNull(limitSetId, "limitSetId");
            Objects.requireNonNull(limitSetHash, "limitSetHash");
            Objects.requireNonNull(boundId, "boundId");
            Objects.requireNonNull(observedCounter, "observedCounter");
            if (configuredLimit <= 0L) {
                throw new IllegalArgumentException("Configured limit must be positive.");
            }
            if (observedCounter.isPresent() && observedCounter.getAsLong() < 0L) {
                throw new IllegalArgumentException("Observed counter cannot be negative.");
            }
        }
    }

    public record Assessment(Outcome outcome, Optional<Evidence> evidence) {
        public Assessment {
            Objects.requireNonNull(outcome, "outcome");
            Objects.requireNonNull(evidence, "evidence");
            if ((outcome == Outcome.ALLOWED) == evidence.isPresent()) {
                throw new IllegalArgumentException(
                        "Allowed assessments have no bound evidence; all other outcomes require it.");
            }
        }
    }
}
