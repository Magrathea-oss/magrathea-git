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
    private static final Diagnostic MERGE_NOT_DECLARED = new Diagnostic(
            "GOV-MERGE-001", "Pull-request merge is not declared by the policy.");
    private static final Diagnostic MERGE_FACTS_MISSING = new Diagnostic(
            "GOV-MERGE-002", "Complete pull-request merge facts are required.");
    private static final Diagnostic MERGE_TARGET_NOT_DECLARED = new Diagnostic(
            "GOV-MERGE-003", "The pull-request target is not declared by the policy.");
    private static final Diagnostic MERGE_STRATEGY_NOT_ALLOWED = new Diagnostic(
            "GOV-MERGE-004", "The pull-request merge strategy is not allowed.");
    private static final Diagnostic MERGE_APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-MERGE-005", "The current pull-request approval count is insufficient.");
    private static final Diagnostic MERGE_REQUIRED_CHECKS_MISSING = new Diagnostic(
            "GOV-MERGE-006", "Required pull-request checks have not succeeded.");
    private static final Diagnostic MERGE_AUTHORIZED = new Diagnostic(
            "GOV-MERGE-007", "Pull-request merge facts satisfy the policy declaration.");
    private static final Comparator<Rule> CANONICAL_RULE_ORDER = Comparator
            .comparingInt((Rule rule) -> rule.effect() == RuleEffect.DENY ? 0 : 1)
            .thenComparing(rule -> rule.matcher().branch())
            .thenComparing(rule -> rule.matcher().path().orElse(""));

    private final Snapshot snapshot;

    public CompiledPolicy(List<Rule> rules) {
        this(rules, Optional.empty(), Optional.empty());
    }

    public CompiledPolicy(List<Rule> rules, BootstrapDeclaration bootstrapDeclaration) {
        this(
                rules,
                Optional.of(Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration")),
                Optional.empty());
    }

    public CompiledPolicy(
            List<Rule> rules,
            BootstrapDeclaration bootstrapDeclaration,
            PullRequestMergeDeclaration pullRequestMergeDeclaration) {
        this(
                rules,
                Optional.of(Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration")),
                Optional.of(Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration")));
    }

    public static CompiledPolicy withPullRequestMerge(
            List<Rule> rules, PullRequestMergeDeclaration pullRequestMergeDeclaration) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.of(Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration")));
    }

    private CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration) {
        List<Rule> canonicalRules = Objects.requireNonNull(rules, "rules").stream()
                .sorted(CANONICAL_RULE_ORDER)
                .distinct()
                .toList();
        Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration");
        Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration");
        snapshot = new Snapshot(
                SCHEMA_ID,
                COMPILER_ID,
                new SemanticPolicyHash(normalizedFields(
                        canonicalRules, bootstrapDeclaration, pullRequestMergeDeclaration)).value(),
                canonicalRules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration);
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

    public PullRequestMergeAuthorization authorizePullRequestMerge(Optional<PullRequestMergeFacts> suppliedFacts) {
        Objects.requireNonNull(suppliedFacts, "suppliedFacts");
        if (snapshot.pullRequestMergeDeclaration().isEmpty()) {
            return deniedMerge(MERGE_NOT_DECLARED);
        }
        if (suppliedFacts.isEmpty()) {
            return deniedMerge(MERGE_FACTS_MISSING);
        }

        PullRequestMergeDeclaration declaration = snapshot.pullRequestMergeDeclaration().orElseThrow();
        PullRequestMergeFacts facts = suppliedFacts.orElseThrow();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!declaration.exactTargetRefs().contains(facts.targetRef())) {
            diagnostics.add(MERGE_TARGET_NOT_DECLARED);
        }
        if (!declaration.allowedStrategies().contains(facts.chosenStrategy())) {
            diagnostics.add(MERGE_STRATEGY_NOT_ALLOWED);
        }
        if (facts.currentApprovals() < declaration.minimumApprovals()) {
            diagnostics.add(MERGE_APPROVALS_INSUFFICIENT);
        }
        if (!facts.successfulChecks().containsAll(declaration.requiredChecks())) {
            diagnostics.add(MERGE_REQUIRED_CHECKS_MISSING);
        }
        if (!diagnostics.isEmpty()) {
            return new PullRequestMergeAuthorization(
                    Decision.DENY, diagnostics, new MergeEffectPlan(List.of()));
        }
        return new PullRequestMergeAuthorization(
                Decision.ALLOW,
                List.of(MERGE_AUTHORIZED),
                new MergeEffectPlan(List.of(facts.chosenStrategy())));
    }

    private static PullRequestMergeAuthorization deniedMerge(Diagnostic diagnostic) {
        return new PullRequestMergeAuthorization(
                Decision.DENY, List.of(diagnostic), new MergeEffectPlan(List.of()));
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
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration) {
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
        pullRequestMergeDeclaration.ifPresent(merge -> {
            fields.put("merge.target.count", Integer.toString(merge.exactTargetRefs().size()));
            for (int index = 0; index < merge.exactTargetRefs().size(); index++) {
                fields.put("merge.target." + index, merge.exactTargetRefs().get(index));
            }
            fields.put("merge.strategy.count", Integer.toString(merge.allowedStrategies().size()));
            for (int index = 0; index < merge.allowedStrategies().size(); index++) {
                fields.put("merge.strategy." + index, merge.allowedStrategies().get(index).name());
            }
            fields.put("merge.minimumApprovals", Integer.toString(merge.minimumApprovals()));
            fields.put("merge.requiredCheck.count", Integer.toString(merge.requiredChecks().size()));
            for (int index = 0; index < merge.requiredChecks().size(); index++) {
                fields.put("merge.requiredCheck." + index, merge.requiredChecks().get(index));
            }
        });
        return fields;
    }

    public enum RuleEffect { ALLOW, DENY }

    public enum Decision { ALLOW, DENY }

    public enum BootstrapOperation { INITIALIZE }

    public enum AtomicityRequirement { REQUIRED, NOT_REQUIRED }

    public enum MergeStrategy { MERGE_COMMIT, SQUASH, REBASE }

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

    public record PullRequestMergeDeclaration(
            List<String> exactTargetRefs,
            List<MergeStrategy> allowedStrategies,
            int minimumApprovals,
            List<String> requiredChecks) {
        public PullRequestMergeDeclaration {
            exactTargetRefs = Objects.requireNonNull(exactTargetRefs, "exactTargetRefs").stream()
                    .map(ref -> requireText(ref, "exactTargetRef"))
                    .sorted()
                    .distinct()
                    .toList();
            if (exactTargetRefs.isEmpty()) {
                throw new IllegalArgumentException("exactTargetRefs must not be empty");
            }
            allowedStrategies = Objects.requireNonNull(allowedStrategies, "allowedStrategies").stream()
                    .map(strategy -> Objects.requireNonNull(strategy, "allowedStrategy"))
                    .sorted(Comparator.comparing(Enum::name))
                    .distinct()
                    .toList();
            if (allowedStrategies.isEmpty()) {
                throw new IllegalArgumentException("allowedStrategies must not be empty");
            }
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record PullRequestMergeFacts(
            String targetRef,
            String sourceTip,
            String targetTip,
            int currentApprovals,
            List<String> successfulChecks,
            MergeStrategy chosenStrategy) {
        public PullRequestMergeFacts {
            requireText(targetRef, "targetRef");
            requireText(sourceTip, "sourceTip");
            requireText(targetTip, "targetTip");
            if (currentApprovals < 0) {
                throw new IllegalArgumentException("currentApprovals must not be negative");
            }
            successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                    .map(check -> requireText(check, "successfulCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(chosenStrategy, "chosenStrategy");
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
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration) {
        public Snapshot {
            requireText(schemaId, "schemaId");
            requireText(compilerId, "compilerId");
            requireText(semanticHash, "semanticHash");
            canonicalRules = List.copyOf(canonicalRules);
            bootstrapDeclaration = Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration");
            pullRequestMergeDeclaration = Objects.requireNonNull(
                    pullRequestMergeDeclaration, "pullRequestMergeDeclaration");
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

    public record MergeEffectPlan(List<MergeStrategy> strategies) {
        public MergeEffectPlan {
            strategies = List.copyOf(Objects.requireNonNull(strategies, "strategies"));
            strategies.forEach(strategy -> Objects.requireNonNull(strategy, "strategy"));
            if (strategies.size() > 1) {
                throw new IllegalArgumentException("strategies must contain at most one merge strategy");
            }
        }
    }

    public record PullRequestMergeAuthorization(
            Decision decision, List<Diagnostic> diagnostics, MergeEffectPlan effectPlan) {
        public PullRequestMergeAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.strategies().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with merge effect plan");
            }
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
