package works.magrathea.git.governance.infrastructure;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Compose;
import org.snakeyaml.engine.v2.api.lowlevel.Parse;
import org.snakeyaml.engine.v2.events.CollectionEndEvent;
import org.snakeyaml.engine.v2.events.CollectionStartEvent;
import org.snakeyaml.engine.v2.events.Event;
import org.snakeyaml.engine.v2.events.NodeEvent;
import org.snakeyaml.engine.v2.events.ScalarEvent;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.schema.JsonSchema;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.governance.application.BoundedPolicyPublicationService.CompilationInspection;
import works.magrathea.git.governance.application.BoundedPolicyPublicationService.CompilationInspectionPort;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.LimitInput;
import works.magrathea.git.governance.application.GovernanceResourceBoundary.Observation;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet;
import works.magrathea.git.repository.governance.domain.GovernanceLimitSet.Bound;

/** SnakeYAML event-stream budget adapter which stops hostile parsing at the first safe counter cap. */
public final class BoundedPolicyCompilationInspector
        implements CompilationInspectionPort, AutoCloseable {

    private final GovernanceLimitSet limits;
    private final Scheduler scheduler;
    private final LoadSettings settings;

    public BoundedPolicyCompilationInspector(GovernanceLimitSet limits) {
        this.limits = Objects.requireNonNull(limits, "limits");
        this.scheduler = Schedulers.newBoundedElastic(2, 32, "bounded-policy-compile");
        this.settings = LoadSettings.builder()
                .setLabel("bounded policy candidate")
                .setSchema(new JsonSchema())
                .setAllowDuplicateKeys(false)
                .setAllowRecursiveKeys(false)
                .setAllowNonScalarKeys(false)
                .setMaxAliasesForCollections(0)
                .setCodePointLimit(Math.toIntExact(limits.maximum(Bound.YAML_UTF8_BYTES) + 1L))
                .build();
    }

    @Override
    public Mono<CompilationInspection> inspect(String yaml, LimitInput input) {
        Objects.requireNonNull(yaml, "yaml");
        Objects.requireNonNull(input, "input").requireMatches(limits);
        return Mono.<CompilationInspection>fromCallable(
                        () -> new CompilationInspection.Complete(inspectSynchronously(yaml)))
                .subscribeOn(scheduler);
    }

    /** Public output-encoding budget boundary used before diagnostics or explanations are exposed. */
    public Mono<Observation> inspectEncodedDiagnostics(Iterable<String> diagnostics) {
        Objects.requireNonNull(diagnostics, "diagnostics");
        return Mono.fromCallable(() -> inspectDiagnosticsSynchronously(diagnostics))
                .subscribeOn(scheduler);
    }

    /** Public deterministic allocation-accounting boundary used before a reservation is attempted. */
    public Observation inspectAccountedAllocation(long requestedBytes) {
        if (requestedBytes < 0L) {
            throw new IllegalArgumentException("Accounted allocation cannot be negative.");
        }
        EnumMap<Bound, Long> counters = zeroCounters();
        counters.put(Bound.ACCOUNTED_ALLOCATION_BYTES, requestedBytes);
        return new Observation(counters);
    }

    private Observation inspectSynchronously(String yaml) {
        EnumMap<Bound, Long> counters = zeroCounters();
        long yamlBytes = boundedUtf8Bytes(yaml, limits.maximum(Bound.YAML_UTF8_BYTES) + 1L);
        counters.put(Bound.YAML_UTF8_BYTES, yamlBytes);
        if (yamlBytes > limits.maximum(Bound.YAML_UTF8_BYTES)) {
            return new Observation(counters);
        }

        long nodes = 0L;
        long depth = 0L;
        long maximumDepth = 0L;
        long scalarMaximum = 0L;
        long scalarTotal = 0L;
        try {
            for (Event event : new Parse(settings).parseString(yaml)) {
                if (event instanceof NodeEvent) {
                    nodes = cappedIncrement(nodes, limits.maximum(Bound.PARSED_NODES) + 1L);
                }
                if (event instanceof CollectionStartEvent) {
                    depth = cappedIncrement(depth, limits.maximum(Bound.NESTING_DEPTH) + 1L);
                    maximumDepth = Math.max(maximumDepth, depth);
                } else if (event instanceof CollectionEndEvent) {
                    depth = Math.max(0L, depth - 1L);
                }
                if (event instanceof ScalarEvent scalar) {
                    long bytes = boundedUtf8Bytes(
                            scalar.getValue(), limits.maximum(Bound.SCALAR_UTF8_BYTES) + 1L);
                    scalarMaximum = Math.max(scalarMaximum, bytes);
                    scalarTotal = cappedAdd(
                            scalarTotal,
                            bytes,
                            limits.maximum(Bound.ACCOUNTED_ALLOCATION_BYTES) + 1L);
                }
                if (nodes > limits.maximum(Bound.PARSED_NODES)) {
                    break;
                }
            }
        } catch (RuntimeException malformed) {
            // Semantic validation owns malformed-YAML diagnostics; resource counters stay bounded.
        }
        counters.put(Bound.PARSED_NODES, nodes);
        counters.put(Bound.NESTING_DEPTH, maximumDepth);
        counters.put(Bound.SCALAR_UTF8_BYTES, scalarMaximum);
        counters.put(Bound.ACCOUNTED_ALLOCATION_BYTES, accounted(yamlBytes, nodes, scalarTotal));
        if (nodes > limits.maximum(Bound.PARSED_NODES)
                || maximumDepth > limits.maximum(Bound.NESTING_DEPTH)
                || scalarMaximum > limits.maximum(Bound.SCALAR_UTF8_BYTES)) {
            return new Observation(counters);
        }

        try {
            Node root = new Compose(settings).composeString(yaml).orElse(null);
            if (root != null) {
                SemanticCounters semantic = new SemanticCounters();
                inspectSemanticCounters(root, semantic);
                counters.put(Bound.MATCHERS, semantic.matchers);
                counters.put(Bound.TYPED_DECLARATIONS, semantic.declarations);
                counters.put(Bound.REQUIRED_CHECKS_PER_DECLARATION, semantic.maximumChecks);
                counters.put(Bound.DISTINCT_CHECK_REFERENCES, (long) semantic.distinctChecks.size());
            }
        } catch (RuntimeException malformed) {
            // The strict validator produces the stable schema or syntax rejection.
        }
        return new Observation(counters);
    }

    private Observation inspectDiagnosticsSynchronously(Iterable<String> diagnostics) {
        EnumMap<Bound, Long> counters = zeroCounters();
        long count = 0L;
        long maximumDiagnostic = 0L;
        long encoded = 0L;
        long stopCount = limits.maximum(Bound.DIAGNOSTICS) + 1L;
        for (String diagnostic : diagnostics) {
            Objects.requireNonNull(diagnostic, "diagnostic");
            count = cappedIncrement(count, stopCount);
            long bytes = boundedUtf8Bytes(
                    diagnostic, limits.maximum(Bound.DIAGNOSTIC_UTF8_BYTES) + 1L);
            maximumDiagnostic = Math.max(maximumDiagnostic, bytes);
            encoded = cappedAdd(encoded, bytes, limits.maximum(Bound.ENCODED_OUTPUT_BYTES) + 1L);
            if (count >= stopCount) {
                break;
            }
        }
        counters.put(Bound.DIAGNOSTICS, count);
        counters.put(Bound.DIAGNOSTIC_UTF8_BYTES, maximumDiagnostic);
        counters.put(Bound.ENCODED_OUTPUT_BYTES, encoded);
        return new Observation(counters);
    }

    private void inspectSemanticCounters(Node node, SemanticCounters counters) {
        if (node instanceof MappingNode mapping) {
            for (NodeTuple tuple : mapping.getValue()) {
                if (tuple.getKeyNode() instanceof ScalarNode key) {
                    String field = key.getValue();
                    Node value = tuple.getValueNode();
                    if (field.equals("matcher")) {
                        counters.matchers = cappedIncrement(
                                counters.matchers, limits.maximum(Bound.MATCHERS) + 1L);
                    }
                    if ((field.equals("lifecycleTransitions")
                                    || field.equals("lifecycleCompletions"))
                            && value instanceof SequenceNode declarations) {
                        counters.declarations = cappedAdd(
                                counters.declarations,
                                declarations.getValue().size(),
                                limits.maximum(Bound.TYPED_DECLARATIONS) + 1L);
                    }
                    if (field.equals("requiredChecks") && value instanceof SequenceNode checks) {
                        counters.maximumChecks = Math.max(
                                counters.maximumChecks,
                                Math.min(
                                        checks.getValue().size(),
                                        limits.maximum(Bound.REQUIRED_CHECKS_PER_DECLARATION) + 1L));
                        for (Node check : checks.getValue()) {
                            if (check instanceof ScalarNode scalar
                                    && counters.distinctChecks.size()
                                            <= limits.maximum(Bound.DISTINCT_CHECK_REFERENCES)) {
                                counters.distinctChecks.add(scalar.getValue());
                            }
                        }
                    }
                }
                inspectSemanticCounters(tuple.getValueNode(), counters);
            }
        } else if (node instanceof SequenceNode sequence) {
            for (Node item : sequence.getValue()) {
                inspectSemanticCounters(item, counters);
            }
        }
    }

    private long accounted(long yamlBytes, long nodes, long scalarBytes) {
        long limit = limits.maximum(Bound.ACCOUNTED_ALLOCATION_BYTES) + 1L;
        return cappedAdd(cappedAdd(yamlBytes, scalarBytes, limit), cappedMultiply(nodes, 64L, limit), limit);
    }

    private static long boundedUtf8Bytes(String value, long stopAfter) {
        long bytes = 0L;
        for (int index = 0; index < value.length();) {
            int codePoint = value.codePointAt(index);
            int encoded = codePoint <= 0x7f ? 1 : codePoint <= 0x7ff ? 2 : codePoint <= 0xffff ? 3 : 4;
            bytes = cappedAdd(bytes, encoded, stopAfter);
            if (bytes >= stopAfter) {
                return stopAfter;
            }
            index += Character.charCount(codePoint);
        }
        return bytes;
    }

    private static long cappedIncrement(long value, long cap) {
        return value >= cap ? cap : value + 1L;
    }

    private static long cappedAdd(long left, long right, long cap) {
        if (left >= cap || right >= cap || right > cap - left) {
            return cap;
        }
        return left + right;
    }

    private static long cappedMultiply(long left, long right, long cap) {
        return left == 0L || right == 0L ? 0L : left > cap / right ? cap : Math.min(cap, left * right);
    }

    private static EnumMap<Bound, Long> zeroCounters() {
        EnumMap<Bound, Long> counters = new EnumMap<>(Bound.class);
        Arrays.stream(Bound.values())
                .filter(bound -> !bound.name().endsWith("DEADLINE_MILLIS"))
                .forEach(bound -> counters.put(bound, 0L));
        return counters;
    }

    @Override
    public void close() {
        scheduler.dispose();
    }

    private static final class SemanticCounters {
        private long matchers;
        private long declarations;
        private long maximumChecks;
        private final Set<String> distinctChecks = new HashSet<>();
    }
}
