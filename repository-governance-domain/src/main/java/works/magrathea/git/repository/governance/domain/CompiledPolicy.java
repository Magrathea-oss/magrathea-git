package works.magrathea.git.repository.governance.domain;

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
        List<Rule> canonicalRules = Objects.requireNonNull(rules, "rules").stream()
                .sorted(CANONICAL_RULE_ORDER)
                .distinct()
                .toList();
        snapshot = new Snapshot(
                SCHEMA_ID,
                COMPILER_ID,
                new SemanticPolicyHash(normalizedFields(canonicalRules)).value(),
                canonicalRules);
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

    private static Map<String, String> normalizedFields(List<Rule> rules) {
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
        return fields;
    }

    public enum RuleEffect { ALLOW, DENY }

    public enum Decision { ALLOW, DENY }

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

    public record Snapshot(String schemaId, String compilerId, String semanticHash, List<Rule> canonicalRules) {
        public Snapshot {
            requireText(schemaId, "schemaId");
            requireText(compilerId, "compilerId");
            requireText(semanticHash, "semanticHash");
            canonicalRules = List.copyOf(canonicalRules);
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
