package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class CompiledPolicy {
    private static final String SCHEMA_ID = "magrathea.repository-governance.policy/v1";
    private static final String COMPILER_ID = "magrathea.repository-governance.compiler/v1";
    private static final Diagnostic NO_MATCH = new Diagnostic(
            "GOV-POLICY-001", "No policy rule matched the complete input facts.");
    private static final Diagnostic DENY_MATCH = new Diagnostic(
            "GOV-POLICY-002", "An exact deny rule matched the input facts.");
    private static final Diagnostic ALLOW_MATCH = new Diagnostic(
            "GOV-POLICY-003", "An exact allow rule matched the input facts.");
    private static final Comparator<Rule> CANONICAL_RULE_ORDER = Comparator
            .comparingInt((Rule rule) -> rule.effect() == RuleEffect.DENY ? 0 : 1)
            .thenComparing(rule -> rule.matcher().branch())
            .thenComparing(rule -> rule.matcher().path().orElse(""));

    private final Snapshot snapshot;

    public CompiledPolicy(List<Rule> rules) {
        this(rules, Optional.empty());
    }

    public CompiledPolicy(List<Rule> rules, BootstrapDeclaration bootstrapDeclaration) {
        this(rules, Optional.of(Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration")));
    }

    private CompiledPolicy(List<Rule> rules, Optional<BootstrapDeclaration> bootstrapDeclaration) {
        List<Rule> canonicalRules = Objects.requireNonNull(rules, "rules").stream()
                .sorted(CANONICAL_RULE_ORDER)
                .distinct()
                .toList();
        snapshot = new Snapshot(
                SCHEMA_ID,
                COMPILER_ID,
                new SemanticPolicyHash(normalizedFields(canonicalRules, bootstrapDeclaration)).value(),
                canonicalRules,
                bootstrapDeclaration);
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    public Evaluation evaluate(InputFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<RuleEffect> matches = snapshot.canonicalRules().stream()
                .filter(rule -> rule.matcher().matches(facts))
                .map(Rule::effect)
                .toList();
        if (matches.contains(RuleEffect.DENY)) {
            return new Evaluation(Decision.DENY, List.of(DENY_MATCH), new EffectPlan(List.of(RuleEffect.DENY)));
        }
        if (matches.contains(RuleEffect.ALLOW)) {
            return new Evaluation(Decision.ALLOW, List.of(ALLOW_MATCH), new EffectPlan(List.of(RuleEffect.ALLOW)));
        }
        return new Evaluation(Decision.DENY, List.of(NO_MATCH), new EffectPlan(List.of()));
    }

    public BootstrapConformance checkBootstrap(CandidateBootstrapRefSnapshot candidate) {
        Objects.requireNonNull(candidate, "candidate");
        if (snapshot.bootstrapDeclaration().isEmpty()) {
            return new BootstrapConformance(false, List.of(BootstrapViolation.BOOTSTRAP_NOT_DECLARED));
        }

        BootstrapDeclaration declaration = snapshot.bootstrapDeclaration().orElseThrow();
        List<BootstrapViolation> violations = new ArrayList<>();
        if (candidate.operation() != declaration.operation()) {
            violations.add(BootstrapViolation.OPERATION_MISMATCH);
        }
        if (!candidate.refs().keySet().containsAll(declaration.exactRefs())) {
            violations.add(BootstrapViolation.MISSING_DECLARED_REF);
        }
        if (!declaration.exactRefs().containsAll(candidate.refs().keySet())) {
            violations.add(BootstrapViolation.EXTRA_UNDECLARED_REF);
        }
        boolean conflictingRef = declaration.exactRefs().stream()
                .filter(candidate.refs()::containsKey)
                .map(candidate.refs()::get)
                .anyMatch(transition -> transition.expectedObjectId().isPresent()
                        || !candidate.seedObjectId().equals(transition.resultingObjectId()));
        if (conflictingRef) {
            violations.add(BootstrapViolation.CONFLICTING_REF);
        }
        if (declaration.atomicity() == AtomicityRequirement.REQUIRED && !candidate.executedAtomically()) {
            violations.add(BootstrapViolation.ATOMICITY_REQUIRED);
        }
        return new BootstrapConformance(violations.isEmpty(), violations);
    }

    private static Map<String, String> normalizedFields(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("schema.id", SCHEMA_ID);
        fields.put("compiler.id", COMPILER_ID);
        fields.put("rule.count", Integer.toString(rules.size()));
        for (int index = 0; index < rules.size(); index++) {
            Rule rule = rules.get(index);
            String prefix = "rule." + index + ".";
            fields.put(prefix + "effect", rule.effect().name());
            fields.put(prefix + "matcher.branch", rule.matcher().branch());
            fields.put(prefix + "matcher.path.present", Boolean.toString(rule.matcher().path().isPresent()));
            rule.matcher().path().ifPresent(path -> fields.put(prefix + "matcher.path", path));
        }
        bootstrapDeclaration.ifPresent(bootstrap -> {
            fields.put("bootstrap.operation", bootstrap.operation().name());
            fields.put("bootstrap.atomicity", bootstrap.atomicity().name());
            fields.put("bootstrap.ref.count", Integer.toString(bootstrap.exactRefs().size()));
            for (int index = 0; index < bootstrap.exactRefs().size(); index++) {
                fields.put("bootstrap.ref." + index, bootstrap.exactRefs().get(index));
            }
        });
        return fields;
    }

    public enum RuleEffect { ALLOW, DENY }

    public enum Decision { ALLOW, DENY }

    public enum BootstrapOperation { INITIALIZE }

    public enum AtomicityRequirement { REQUIRED, NOT_REQUIRED }

    public enum BootstrapViolation {
        BOOTSTRAP_NOT_DECLARED,
        OPERATION_MISMATCH,
        MISSING_DECLARED_REF,
        EXTRA_UNDECLARED_REF,
        CONFLICTING_REF,
        ATOMICITY_REQUIRED
    }

    public record BootstrapDeclaration(
            BootstrapOperation operation,
            List<String> exactRefs,
            AtomicityRequirement atomicity) {
        public BootstrapDeclaration {
            Objects.requireNonNull(operation, "operation");
            exactRefs = Objects.requireNonNull(exactRefs, "exactRefs").stream()
                    .map(ref -> requireText(ref, "exactRef"))
                    .sorted()
                    .distinct()
                    .toList();
            if (exactRefs.isEmpty()) {
                throw new IllegalArgumentException("exactRefs must not be empty");
            }
            Objects.requireNonNull(atomicity, "atomicity");
        }

        public CandidateBootstrapRefSnapshot candidate(String seedObjectId, boolean executedAtomically) {
            requireText(seedObjectId, "seedObjectId");
            Map<String, BootstrapRefTransition> refs = new LinkedHashMap<>();
            exactRefs.forEach(ref -> refs.put(
                    ref,
                    new BootstrapRefTransition(Optional.empty(), seedObjectId)));
            return new CandidateBootstrapRefSnapshot(operation, seedObjectId, refs, executedAtomically);
        }
    }

    public record BootstrapRefTransition(Optional<String> expectedObjectId, String resultingObjectId) {
        public BootstrapRefTransition {
            expectedObjectId = Objects.requireNonNull(expectedObjectId, "expectedObjectId");
            expectedObjectId.ifPresent(value -> requireText(value, "expectedObjectId"));
            requireText(resultingObjectId, "resultingObjectId");
        }
    }

    public record CandidateBootstrapRefSnapshot(
            BootstrapOperation operation,
            String seedObjectId,
            Map<String, BootstrapRefTransition> refs,
            boolean executedAtomically) {
        public CandidateBootstrapRefSnapshot {
            Objects.requireNonNull(operation, "operation");
            requireText(seedObjectId, "seedObjectId");
            refs = Map.copyOf(Objects.requireNonNull(refs, "refs"));
            refs.forEach((ref, transition) -> {
                requireText(ref, "ref");
                Objects.requireNonNull(transition, "transition");
            });
        }
    }

    public record BootstrapConformance(boolean conforms, List<BootstrapViolation> violations) {
        public BootstrapConformance {
            violations = List.copyOf(Objects.requireNonNull(violations, "violations"));
            if (conforms != violations.isEmpty()) {
                throw new IllegalArgumentException("conforms must agree with violations");
            }
        }
    }

    public record ExactMatcher(String branch, Optional<String> path) {
        public ExactMatcher {
            requireText(branch, "branch");
            path = Objects.requireNonNull(path, "path");
            path.ifPresent(value -> requireText(value, "path"));
        }

        private boolean matches(InputFacts facts) {
            return branch.equals(facts.branch())
                    && path.map(expected -> facts.path().map(expected::equals).orElse(false)).orElse(true);
        }
    }

    public record Rule(ExactMatcher matcher, RuleEffect effect) {
        public Rule {
            Objects.requireNonNull(matcher, "matcher");
            Objects.requireNonNull(effect, "effect");
        }
    }

    public record InputFacts(String branch, Optional<String> path) {
        public InputFacts {
            requireText(branch, "branch");
            path = Objects.requireNonNull(path, "path");
            path.ifPresent(value -> requireText(value, "path"));
        }
    }

    public record Snapshot(
            String schemaId,
            String compilerId,
            String semanticHash,
            List<Rule> canonicalRules,
            Optional<BootstrapDeclaration> bootstrapDeclaration) {
        public Snapshot {
            requireText(schemaId, "schemaId");
            requireText(compilerId, "compilerId");
            requireText(semanticHash, "semanticHash");
            canonicalRules = List.copyOf(canonicalRules);
            bootstrapDeclaration = Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration");
        }
    }

    public record Diagnostic(String code, String message) {
        public Diagnostic {
            requireText(code, "code");
            requireText(message, "message");
        }
    }

    public record EffectPlan(List<RuleEffect> effects) {
        public EffectPlan {
            effects = List.copyOf(effects);
        }
    }

    public record Evaluation(Decision decision, List<Diagnostic> diagnostics, EffectPlan effectPlan) {
        public Evaluation {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(diagnostics);
            Objects.requireNonNull(effectPlan, "effectPlan");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
