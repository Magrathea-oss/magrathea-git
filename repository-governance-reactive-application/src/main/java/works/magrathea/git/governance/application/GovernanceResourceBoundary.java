package works.magrathea.git.governance.application;

import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.CancellationException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeoutException;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Assessment;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Bound;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Context;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Evidence;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Operation;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Outcome;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Unavailability;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Usage;

/**
 * Public application boundary for immutable semantic resource limits.
 *
 * <p>The boundary accepts only complete deterministic observations. Repository fact counters are
 * acquired in canonical limit order and are never exposed as a partial fact snapshot.
 */
public final class GovernanceResourceBoundary {

    private static final List<Bound> REPOSITORY_FACT_BOUNDS = List.of(
            Bound.RECEIVE_PACK_COMMANDS,
            Bound.REFS_SCANNED,
            Bound.ACTIVE_LIFECYCLE_RECORDS,
            Bound.UNIQUE_COMMITS,
            Bound.PARENT_EDGES);

    private final GovernanceLimitSet limits;
    private final LimitInput limitInput;
    private final AuditPort audit;

    public GovernanceResourceBoundary(GovernanceLimitSet limits, AuditPort audit) {
        this.limits = Objects.requireNonNull(limits, "limits");
        this.limitInput = LimitInput.from(limits);
        this.audit = Objects.requireNonNull(audit, "audit");
    }

    public LimitInput limitInput() {
        return limitInput;
    }

    public Mono<Result> assess(Context context, Observation observation) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(observation, "observation");
        Assessment assessment = limits.assess(context, observation.toUsage());
        return finish(context, assessment);
    }

    public Mono<Result> unavailable(
            Context context, Operation operation, Unavailability unavailability) {
        return finish(context, limits.unavailable(context, operation, unavailability));
    }

    /** Acquires all repository counters in canonical order, stopping at the first limit plus one. */
    public Mono<RepositoryPreflight> repositoryPreflight(RepositoryFactCounterPort counters) {
        Objects.requireNonNull(counters, "counters");
        EnumMap<Bound, Long> observed = zeroCounters();
        return acquireCounter(counters, observed, 0);
    }

    private Mono<RepositoryPreflight> acquireCounter(
            RepositoryFactCounterPort counters, EnumMap<Bound, Long> observed, int index) {
        if (index == REPOSITORY_FACT_BOUNDS.size()) {
            return Mono.just(new RepositoryPreflight.Complete(new Observation(observed)));
        }
        Bound bound = REPOSITORY_FACT_BOUNDS.get(index);
        long maximum = limits.maximum(bound);
        return counters.count(bound, maximum + 1L)
                .timeout(Duration.ofMillis(limits.maximum(Bound.FACT_ACQUISITION_DEADLINE_MILLIS)))
                .flatMap(count -> switch (count) {
                    case FactCount.Counted counted -> {
                        observed.put(bound, counted.observed());
                        if (counted.observed() > maximum) {
                            yield assess(Context.MUTATION, new Observation(observed))
                                    .map(RepositoryPreflight.ResourceLimited::new);
                        }
                        if (!counted.sourceComplete()) {
                            yield unavailable(
                                            Context.MUTATION,
                                            Operation.FACT_ACQUISITION,
                                            Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS)
                                    .map(RepositoryPreflight.ResourceLimited::new);
                        }
                        yield acquireCounter(counters, observed, index + 1);
                    }
                    case FactCount.Unavailable unavailable -> unavailable(
                                    Context.MUTATION,
                                    Operation.FACT_ACQUISITION,
                                    unavailable.reason())
                            .map(RepositoryPreflight.ResourceLimited::new);
                })
                .onErrorResume(TimeoutException.class, ignored -> unavailable(
                                Context.MUTATION,
                                Operation.FACT_ACQUISITION,
                                Unavailability.DEADLINE_EXPIRED)
                        .map(RepositoryPreflight.ResourceLimited::new))
                .onErrorResume(RejectedExecutionException.class, ignored -> unavailable(
                                Context.MUTATION,
                                Operation.FACT_ACQUISITION,
                                Unavailability.SCHEDULER_SATURATION)
                        .map(RepositoryPreflight.ResourceLimited::new))
                .onErrorResume(CancellationException.class, ignored -> unavailable(
                                Context.MUTATION,
                                Operation.FACT_ACQUISITION,
                                Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS)
                        .map(RepositoryPreflight.ResourceLimited::new));
    }

    private Mono<Result> finish(Context context, Assessment assessment) {
        Result result = new Result(limitInput, context, assessment.outcome(), assessment.evidence());
        if (assessment.outcome() == Outcome.ALLOWED) {
            return Mono.just(result);
        }
        Evidence evidence = assessment.evidence().orElseThrow();
        AuditRecord record = new AuditRecord(
                evidence.limitSetId(),
                evidence.limitSetHash(),
                evidence.boundId(),
                evidence.configuredLimit(),
                evidence.observedCounter(),
                context,
                assessment.outcome());
        return audit.append(record).thenReturn(result);
    }

    public static Observation zeroObservation() {
        return new Observation(zeroCounters());
    }

    public static Observation observation(Bound bound, long observed) {
        EnumMap<Bound, Long> counters = zeroCounters();
        counters.put(Objects.requireNonNull(bound, "bound"), observed);
        return new Observation(counters);
    }

    private static EnumMap<Bound, Long> zeroCounters() {
        EnumMap<Bound, Long> counters = new EnumMap<>(Bound.class);
        Arrays.stream(Bound.values())
                .filter(bound -> !bound.name().endsWith("DEADLINE_MILLIS"))
                .forEach(bound -> counters.put(bound, 0L));
        return counters;
    }

    public record LimitInput(String id, String semanticHash) {
        public LimitInput {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(semanticHash, "semanticHash");
        }

        public static LimitInput from(GovernanceLimitSet limits) {
            Objects.requireNonNull(limits, "limits");
            return new LimitInput(limits.id(), limits.semanticHash());
        }

        public void requireMatches(GovernanceLimitSet limits) {
            if (!equals(from(limits))) {
                throw new IllegalArgumentException(
                        "Compiler or evaluation input must identify the exact semantic limit set.");
            }
        }
    }

    public record Observation(Map<Bound, Long> counters) {
        public Observation {
            Objects.requireNonNull(counters, "counters");
            counters = Map.copyOf(counters);
        }

        private Usage toUsage() {
            return Usage.complete(counters);
        }
    }

    public record Result(
            LimitInput limitInput,
            Context context,
            Outcome outcome,
            Optional<Evidence> evidence) {
        public Result {
            Objects.requireNonNull(limitInput, "limitInput");
            Objects.requireNonNull(context, "context");
            Objects.requireNonNull(outcome, "outcome");
            Objects.requireNonNull(evidence, "evidence");
            if ((outcome == Outcome.ALLOWED) == evidence.isPresent()) {
                throw new IllegalArgumentException("Only non-allowed resource results carry evidence.");
            }
        }
    }

    public record AuditRecord(
            String limitSetId,
            String limitSetHash,
            String boundId,
            long configuredLimit,
            OptionalLong observedCounter,
            Context context,
            Outcome result) {
        public AuditRecord {
            Objects.requireNonNull(limitSetId, "limitSetId");
            Objects.requireNonNull(limitSetHash, "limitSetHash");
            Objects.requireNonNull(boundId, "boundId");
            Objects.requireNonNull(observedCounter, "observedCounter");
            Objects.requireNonNull(context, "context");
            Objects.requireNonNull(result, "result");
        }
    }

    public interface AuditPort {
        Mono<Void> append(AuditRecord record);

        Mono<List<AuditRecord>> loadAll();
    }

    @FunctionalInterface
    public interface RepositoryFactCounterPort {
        Mono<FactCount> count(Bound bound, long stopAfter);
    }

    public sealed interface FactCount {
        record Counted(long observed, boolean sourceComplete) implements FactCount {
            public Counted {
                if (observed < 0L) {
                    throw new IllegalArgumentException("Observed fact count cannot be negative.");
                }
            }
        }

        record Unavailable(Unavailability reason) implements FactCount {
            public Unavailable {
                Objects.requireNonNull(reason, "reason");
            }
        }
    }

    public sealed interface RepositoryPreflight {
        record Complete(Observation completeFacts) implements RepositoryPreflight {
            public Complete {
                Objects.requireNonNull(completeFacts, "completeFacts");
            }
        }

        record ResourceLimited(Result result) implements RepositoryPreflight {
            public ResourceLimited {
                Objects.requireNonNull(result, "result");
                if (result.outcome() == Outcome.ALLOWED) {
                    throw new IllegalArgumentException("A resource-limited preflight cannot be allowed.");
                }
            }
        }
    }
}
