package spec.works.magrathea.git.repository.governance.domain;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Assessment;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Bound;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Context;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Evidence;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Limit;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Operation;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Outcome;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Unavailability;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Unit;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Usage;

public class GovernanceLimitSetSpec extends GovernanceLimitSetSpecSupport {
    public void it_classifies_complete_resource_observations_under_immutable_gov_limits_v1() {
        GovernanceLimitSet limits = GovernanceLimitSet.v1();
        List<Limit> expectedLimits = List.of(
                limit(Bound.YAML_UTF8_BYTES, 256L * 1024L, Unit.BYTES),
                limit(Bound.PARSED_NODES, 8_192L, Unit.COUNT),
                limit(Bound.NESTING_DEPTH, 32L, Unit.DEPTH),
                limit(Bound.SCALAR_UTF8_BYTES, 16L * 1024L, Unit.BYTES),
                limit(Bound.MATCHERS, 1_024L, Unit.COUNT),
                limit(Bound.TYPED_DECLARATIONS, 64L, Unit.COUNT),
                limit(Bound.REQUIRED_CHECKS_PER_DECLARATION, 32L, Unit.COUNT),
                limit(Bound.DISTINCT_CHECK_REFERENCES, 256L, Unit.COUNT),
                limit(Bound.RECEIVE_PACK_COMMANDS, 256L, Unit.COUNT),
                limit(Bound.REFS_SCANNED, 10_000L, Unit.COUNT),
                limit(Bound.ACTIVE_LIFECYCLE_RECORDS, 256L, Unit.COUNT),
                limit(Bound.UNIQUE_COMMITS, 100_000L, Unit.COUNT),
                limit(Bound.PARENT_EDGES, 200_000L, Unit.COUNT),
                limit(Bound.ACCOUNTED_ALLOCATION_BYTES, 32L * 1024L * 1024L, Unit.BYTES),
                limit(Bound.DIAGNOSTICS, 64L, Unit.COUNT),
                limit(Bound.DIAGNOSTIC_UTF8_BYTES, 1_024L, Unit.BYTES),
                limit(Bound.ENCODED_OUTPUT_BYTES, 16L * 1024L, Unit.BYTES),
                limit(Bound.PARSE_COMPILE_DEADLINE_MILLIS, 2_000L, Unit.MILLISECONDS),
                limit(Bound.PURE_EVALUATION_DEADLINE_MILLIS, 250L, Unit.MILLISECONDS),
                limit(Bound.FACT_ACQUISITION_DEADLINE_MILLIS, 5_000L, Unit.MILLISECONDS));

        shouldEqual(limits.id(), "gov-limits-v1");
        shouldEqual(limits.limits(), expectedLimits);
        shouldEqual(
                limits.semanticHash(),
                "sha256:5f74eba2b6ed89d878ccbf834ea9615ae8842ac331492957df54d2d0da8af9bc");
        shouldEqual(limits.canonicalForm(), expectedCanonicalForm());
        shouldEqual(
                java.util.Arrays.stream(Evidence.class.getRecordComponents())
                        .map(java.lang.reflect.RecordComponent::getName)
                        .toList(),
                List.of(
                        "limitSetId",
                        "limitSetHash",
                        "boundId",
                        "configuredLimit",
                        "observedCounter"));
        shouldEqual(
                List.of(Outcome.values()),
                List.of(
                        Outcome.ALLOWED,
                        Outcome.REJECTED,
                        Outcome.DENIED_RESOURCE_BOUND,
                        Outcome.RETRYABLE_RESOURCE_UNAVAILABLE));

        Usage exactMaxima = usageAtDeterministicMaxima(limits);
        for (Context context : Context.values()) {
            shouldEqual(
                    limits.assess(context, exactMaxima),
                    new Assessment(Outcome.ALLOWED, Optional.empty()));
        }

        for (Limit deterministicLimit : limits.deterministicLimits()) {
            Usage oneOver = withObserved(
                    exactMaxima, deterministicLimit.bound(), deterministicLimit.maximum() + 1L);
            assertExcess(
                    limits,
                    Context.PUBLICATION,
                    oneOver,
                    Outcome.REJECTED,
                    deterministicLimit);
            assertExcess(
                    limits,
                    Context.MUTATION,
                    oneOver,
                    Outcome.DENIED_RESOURCE_BOUND,
                    deterministicLimit);
        }

        Map<Bound, Long> multipleExcesses = new LinkedHashMap<>(exactMaxima.observedCounters());
        multipleExcesses.put(Bound.PARENT_EDGES, 200_001L);
        multipleExcesses.put(Bound.PARSED_NODES, 8_193L);
        multipleExcesses.put(Bound.YAML_UTF8_BYTES, 256L * 1024L + 1L);
        Assessment canonicalFirst = limits.assess(
                Context.MUTATION, Usage.complete(multipleExcesses));
        shouldEqual(canonicalFirst.outcome(), Outcome.DENIED_RESOURCE_BOUND);
        shouldEqual(
                canonicalFirst.evidence(),
                Optional.of(evidence(limits, expectedLimits.getFirst(), 256L * 1024L + 1L)));

        Map<Unavailability, Operation> transientCases = Map.of(
                Unavailability.SCHEDULER_SATURATION, Operation.PARSE_COMPILE,
                Unavailability.DEADLINE_EXPIRED, Operation.PURE_EVALUATION,
                Unavailability.CANCELLED_BEFORE_COMPLETE_FACTS, Operation.FACT_ACQUISITION,
                Unavailability.ALLOCATION_RESERVATION_FAILED, Operation.FACT_ACQUISITION);
        for (Context context : Context.values()) {
            transientCases.forEach((failure, operation) -> {
                Assessment retryable = limits.unavailable(context, operation, failure);
                shouldEqual(retryable.outcome(), Outcome.RETRYABLE_RESOURCE_UNAVAILABLE);
                Evidence retryableEvidence = retryable.evidence().orElseThrow();
                Bound expectedBound = failure == Unavailability.ALLOCATION_RESERVATION_FAILED
                        ? Bound.ACCOUNTED_ALLOCATION_BYTES
                        : switch (operation) {
                            case PARSE_COMPILE -> Bound.PARSE_COMPILE_DEADLINE_MILLIS;
                            case PURE_EVALUATION -> Bound.PURE_EVALUATION_DEADLINE_MILLIS;
                            case FACT_ACQUISITION -> Bound.FACT_ACQUISITION_DEADLINE_MILLIS;
                        };
                shouldEqual(retryableEvidence.limitSetId(), limits.id());
                shouldEqual(retryableEvidence.limitSetHash(), limits.semanticHash());
                shouldEqual(retryableEvidence.boundId(), expectedBound.stableId());
                shouldEqual(retryableEvidence.configuredLimit(), limits.maximum(expectedBound));
                shouldEqual(retryableEvidence.observedCounter(), OptionalLong.empty());
            });
        }
        expectIllegalArgument(() -> Usage.complete(Map.of()));

        String unchangedV1Hash = limits.semanticHash();
        Map<Bound, Long> externalAdmission = new EnumMap<>(limits.maxima());
        externalAdmission.put(Bound.YAML_UTF8_BYTES, 128L * 1024L);
        shouldEqual(limits.maximum(Bound.YAML_UTF8_BYTES), 256L * 1024L);
        shouldEqual(limits.semanticHash(), unchangedV1Hash);
        expectIllegalArgument(() -> GovernanceLimitSet.versioned("gov-limits-v1", externalAdmission));
        GovernanceLimitSet v2 = GovernanceLimitSet.versioned("gov-limits-v2", externalAdmission);
        shouldEqual(v2.id(), "gov-limits-v2");
        shouldEqual(v2.maximum(Bound.YAML_UTF8_BYTES), 128L * 1024L);
        shouldEqual(v2.semanticHash().equals(unchangedV1Hash), false);
        expectUnsupported(() -> limits.maxima().put(Bound.YAML_UTF8_BYTES, 1L));
    }

    private Limit limit(Bound bound, long maximum, Unit unit) {
        return new Limit(bound, maximum, unit);
    }

    private Usage usageAtDeterministicMaxima(GovernanceLimitSet limits) {
        Map<Bound, Long> observed = new EnumMap<>(Bound.class);
        limits.deterministicLimits().forEach(limit -> observed.put(limit.bound(), limit.maximum()));
        return Usage.complete(observed);
    }

    private Usage withObserved(Usage usage, Bound bound, long observed) {
        Map<Bound, Long> changed = new EnumMap<>(usage.observedCounters());
        changed.put(bound, observed);
        return Usage.complete(changed);
    }

    private void assertExcess(
            GovernanceLimitSet limits,
            Context context,
            Usage usage,
            Outcome expectedOutcome,
            Limit exceeded) {
        Assessment assessment = limits.assess(context, usage);
        shouldEqual(assessment.outcome(), expectedOutcome);
        shouldEqual(
                assessment.evidence(),
                Optional.of(evidence(
                        limits, exceeded, usage.observedCounters().get(exceeded.bound()))));
    }

    private Evidence evidence(GovernanceLimitSet limits, Limit exceeded, long observed) {
        return new Evidence(
                limits.id(),
                limits.semanticHash(),
                exceeded.bound().stableId(),
                exceeded.maximum(),
                OptionalLong.of(observed));
    }

    private void expectIllegalArgument(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected an IllegalArgumentException.");
        } catch (IllegalArgumentException expected) {
            shouldEqual(expected.getMessage().isBlank(), false);
        }
    }

    private void expectUnsupported(Runnable action) {
        try {
            action.run();
            throw new AssertionError("Expected an UnsupportedOperationException.");
        } catch (UnsupportedOperationException expected) {
            shouldEqual(true, true);
        }
    }

    private String expectedCanonicalForm() {
        return """
                gov-limits-v1
                GOV-LIMIT-YAML-UTF8-BYTES|262144|BYTES
                GOV-LIMIT-PARSED-NODES|8192|COUNT
                GOV-LIMIT-NESTING-DEPTH|32|DEPTH
                GOV-LIMIT-SCALAR-UTF8-BYTES|16384|BYTES
                GOV-LIMIT-MATCHERS|1024|COUNT
                GOV-LIMIT-TYPED-DECLARATIONS|64|COUNT
                GOV-LIMIT-REQUIRED-CHECKS-PER-DECLARATION|32|COUNT
                GOV-LIMIT-DISTINCT-CHECK-REFERENCES|256|COUNT
                GOV-LIMIT-RECEIVE-PACK-COMMANDS|256|COUNT
                GOV-LIMIT-REFS-SCANNED|10000|COUNT
                GOV-LIMIT-ACTIVE-LIFECYCLE-RECORDS|256|COUNT
                GOV-LIMIT-UNIQUE-COMMITS|100000|COUNT
                GOV-LIMIT-PARENT-EDGES|200000|COUNT
                GOV-LIMIT-ACCOUNTED-ALLOCATION-BYTES|33554432|BYTES
                GOV-LIMIT-DIAGNOSTICS|64|COUNT
                GOV-LIMIT-DIAGNOSTIC-UTF8-BYTES|1024|BYTES
                GOV-LIMIT-ENCODED-OUTPUT-BYTES|16384|BYTES
                GOV-LIMIT-PARSE-COMPILE-DEADLINE-MILLIS|2000|MILLISECONDS
                GOV-LIMIT-PURE-EVALUATION-DEADLINE-MILLIS|250|MILLISECONDS
                GOV-LIMIT-FACT-ACQUISITION-DEADLINE-MILLIS|5000|MILLISECONDS
                """;
    }
}
