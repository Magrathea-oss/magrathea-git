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
    private static final Diagnostic LIFECYCLE_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-001", "No lifecycle transition is declared by the policy.");
    private static final Diagnostic LIFECYCLE_OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-002", "The lifecycle operation is not declared by the policy.");
    private static final Diagnostic LIFECYCLE_SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-003", "The lifecycle source ref is outside the declared source class.");
    private static final Diagnostic LIFECYCLE_ORIGIN_NOT_PERMITTED = new Diagnostic(
            "GOV-LIFECYCLE-004", "The recorded lifecycle origin ref is not permitted.");
    private static final Diagnostic LIFECYCLE_TARGET_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-005", "The current lifecycle target ref is not declared.");
    private static final Diagnostic LIFECYCLE_APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-LIFECYCLE-006", "The current lifecycle approval count is insufficient.");
    private static final Diagnostic LIFECYCLE_REQUIRED_CHECKS_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-007", "Required lifecycle checks have not succeeded.");
    private static final Diagnostic LIFECYCLE_STRATEGY_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-008", "The lifecycle merge strategy is not declared.");
    private static final Diagnostic LIFECYCLE_AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-009", "Lifecycle facts satisfy a declared transition.");
    private static final Diagnostic UPGRADE_NOT_DECLARED = new Diagnostic(
            "GOV-UPGRADE-001", "The candidate policy declares no compatible upgrade edge.");
    private static final Diagnostic UPGRADE_FAMILY_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-002", "Current and candidate profiles must match the repository lifetime family.");
    private static final Diagnostic UPGRADE_CANDIDATE_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-003", "The candidate selection must pin this compiled policy semantic hash.");
    private static final Diagnostic UPGRADE_DIRECT_EDGE_MISSING = new Diagnostic(
            "GOV-UPGRADE-004", "No direct compatible-upgrade declaration matches the exact current profile.");
    private static final Diagnostic UPGRADE_ACKNOWLEDGEMENT_REVISION_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-005", "The semantic-diff acknowledgement is bound to a different binding revision.");
    private static final Diagnostic UPGRADE_ACKNOWLEDGEMENT_CURRENT_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-006", "The semantic-diff acknowledgement is bound to a different current hash.");
    private static final Diagnostic UPGRADE_ACKNOWLEDGEMENT_CANDIDATE_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-007", "The semantic-diff acknowledgement is bound to a different candidate hash.");
    private static final Diagnostic UPGRADE_CONFORMANCE_REVISION_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-008", "Conformance evidence is bound to a different binding revision.");
    private static final Diagnostic UPGRADE_CONFORMANCE_CURRENT_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-009", "Conformance evidence is bound to a different current hash.");
    private static final Diagnostic UPGRADE_CONFORMANCE_CANDIDATE_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-010", "Conformance evidence is bound to a different candidate hash.");
    private static final Diagnostic UPGRADE_REQUIRED_REF_MISSING = new Diagnostic(
            "GOV-UPGRADE-011", "Conformance evidence is missing a candidate-required ref.");
    private static final Diagnostic UPGRADE_REVISION_OVERFLOW = new Diagnostic(
            "GOV-UPGRADE-012", "The current binding revision cannot advance without overflow.");
    private static final Diagnostic UPGRADE_AUTHORIZED = new Diagnostic(
            "GOV-UPGRADE-013", "Exact compatible-upgrade facts authorize a new pinned binding revision.");
    private static final Comparator<Rule> CANONICAL_RULE_ORDER = Comparator
            .comparingInt((Rule rule) -> rule.effect() == RuleEffect.DENY ? 0 : 1)
            .thenComparing(rule -> rule.matcher().branch())
            .thenComparing(rule -> rule.matcher().path().orElse(""));
    private static final Comparator<LifecycleTransitionDeclaration> CANONICAL_LIFECYCLE_ORDER = Comparator
            .comparing((LifecycleTransitionDeclaration declaration) -> declaration.operation().name())
            .thenComparing(declaration -> declaration.sourceClass().name())
            .thenComparing(declaration -> declaration.sourceClass().refPrefix())
            .thenComparing(LifecycleTransitionDeclaration::permittedOriginRef)
            .thenComparing(LifecycleTransitionDeclaration::targetRef)
            .thenComparing(declaration -> declaration.mergeStrategy().name())
            .thenComparingInt(LifecycleTransitionDeclaration::minimumApprovals)
            .thenComparing(LifecycleTransitionDeclaration::requiredChecks, CompiledPolicy::compareTextLists)
            .thenComparing(declaration -> declaration.sourceDisposition().name());
    private static final Comparator<CompatibleUpgradeDeclaration> CANONICAL_UPGRADE_ORDER = Comparator
            .comparing(CompatibleUpgradeDeclaration::sourceVersion)
            .thenComparing(CompatibleUpgradeDeclaration::sourceSemanticHash)
            .thenComparing(CompatibleUpgradeDeclaration::requiredRefs, CompiledPolicy::compareRequiredRefs);

    private final Snapshot snapshot;

    public CompiledPolicy(List<Rule> rules) {
        this(rules, Optional.empty(), Optional.empty(), List.of(), List.of());
    }

    public CompiledPolicy(List<Rule> rules, BootstrapDeclaration bootstrapDeclaration) {
        this(
                rules,
                Optional.of(Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration")),
                Optional.empty(),
                List.of(),
                List.of());
    }

    public CompiledPolicy(
            List<Rule> rules,
            BootstrapDeclaration bootstrapDeclaration,
            PullRequestMergeDeclaration pullRequestMergeDeclaration) {
        this(
                rules,
                Optional.of(Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration")),
                Optional.of(Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration")),
                List.of(),
                List.of());
    }

    public static CompiledPolicy withPullRequestMerge(
            List<Rule> rules, PullRequestMergeDeclaration pullRequestMergeDeclaration) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.of(Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration")),
                List.of(),
                List.of());
    }

    public static CompiledPolicy withLifecycleTransitions(
            List<Rule> rules, List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                lifecycleTransitionDeclarations,
                List.of());
    }

    public static CompiledPolicy withCompatibleUpgrades(
            List<Rule> rules, List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                compatibleUpgradeDeclarations);
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                List.of());
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
        List<Rule> canonicalRules = Objects.requireNonNull(rules, "rules").stream()
                .sorted(CANONICAL_RULE_ORDER)
                .distinct()
                .toList();
        Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration");
        Objects.requireNonNull(pullRequestMergeDeclaration, "pullRequestMergeDeclaration");
        List<LifecycleTransitionDeclaration> canonicalLifecycleTransitions = Objects.requireNonNull(
                        lifecycleTransitionDeclarations, "lifecycleTransitionDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleTransitionDeclaration"))
                .sorted(CANONICAL_LIFECYCLE_ORDER)
                .distinct()
                .toList();
        List<CompatibleUpgradeDeclaration> canonicalCompatibleUpgrades = Objects.requireNonNull(
                        compatibleUpgradeDeclarations, "compatibleUpgradeDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "compatibleUpgradeDeclaration"))
                .sorted(CANONICAL_UPGRADE_ORDER)
                .distinct()
                .toList();
        snapshot = new Snapshot(
                SCHEMA_ID,
                COMPILER_ID,
                new SemanticPolicyHash(normalizedFields(
                        canonicalRules,
                        bootstrapDeclaration,
                        pullRequestMergeDeclaration,
                        canonicalLifecycleTransitions,
                        canonicalCompatibleUpgrades)).value(),
                canonicalRules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                canonicalLifecycleTransitions,
                canonicalCompatibleUpgrades);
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

    public LifecycleAuthorization authorizeLifecycleTransition(LifecycleFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleTransitionDeclaration> candidates = snapshot.lifecycleTransitionDeclarations();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_OPERATION_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.sourceClass().includes(facts.sourceRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_SOURCE_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.permittedOriginRef().equals(facts.recordedOriginRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_ORIGIN_NOT_PERMITTED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.targetRef().equals(facts.currentTargetRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_TARGET_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> facts.currentApprovals() >= declaration.minimumApprovals())
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_APPROVALS_INSUFFICIENT);
        }
        candidates = candidates.stream()
                .filter(declaration -> facts.successfulChecks().containsAll(declaration.requiredChecks()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_REQUIRED_CHECKS_MISSING);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.mergeStrategy() == facts.chosenStrategy())
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(LIFECYCLE_STRATEGY_NOT_DECLARED);
        }

        LifecycleTransitionDeclaration declaration = candidates.getFirst();
        LifecycleTransitionEffect effect = new LifecycleTransitionEffect(
                declaration.operation(),
                facts.sourceRef(),
                facts.sourceTip(),
                declaration.targetRef(),
                facts.currentTargetTip(),
                declaration.mergeStrategy(),
                declaration.sourceDisposition());
        return new LifecycleAuthorization(
                Decision.ALLOW,
                List.of(LIFECYCLE_AUTHORIZED),
                new LifecycleEffectPlan(List.of(effect)));
    }

    private static LifecycleAuthorization deniedLifecycle(Diagnostic diagnostic) {
        return new LifecycleAuthorization(
                Decision.DENY, List.of(diagnostic), new LifecycleEffectPlan(List.of()));
    }

    public CompatibleUpgradeAuthorization authorizeCompatibleUpgrade(CompatibleUpgradeFacts facts) {
        Objects.requireNonNull(facts, "facts");
        if (snapshot.compatibleUpgradeDeclarations().isEmpty()) {
            return deniedUpgrade(UPGRADE_NOT_DECLARED);
        }
        if (!facts.lifetimeFamily().equals(facts.currentSelection().family())
                || !facts.lifetimeFamily().equals(facts.candidateSelection().family())) {
            return deniedUpgrade(UPGRADE_FAMILY_MISMATCH);
        }
        if (!snapshot.semanticHash().equals(facts.candidateSelection().semanticHash())) {
            return deniedUpgrade(UPGRADE_CANDIDATE_HASH_MISMATCH);
        }

        Optional<CompatibleUpgradeDeclaration> matchingDeclaration = snapshot.compatibleUpgradeDeclarations().stream()
                .filter(declaration -> declaration.sourceVersion().equals(facts.currentSelection().version()))
                .filter(declaration -> declaration.sourceSemanticHash().equals(
                        facts.currentSelection().semanticHash()))
                .findFirst();
        if (matchingDeclaration.isEmpty()) {
            return deniedUpgrade(UPGRADE_DIRECT_EDGE_MISSING);
        }

        CompatibleUpgradeAcknowledgement acknowledgement = facts.acknowledgement();
        CompatibleUpgradeConformanceEvidence conformance = facts.conformanceEvidence();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (acknowledgement.expectedBindingRevision() != facts.currentBindingRevision()) {
            diagnostics.add(UPGRADE_ACKNOWLEDGEMENT_REVISION_MISMATCH);
        }
        if (!acknowledgement.currentSemanticHash().equals(facts.currentSelection().semanticHash())) {
            diagnostics.add(UPGRADE_ACKNOWLEDGEMENT_CURRENT_HASH_MISMATCH);
        }
        if (!acknowledgement.candidateSemanticHash().equals(facts.candidateSelection().semanticHash())) {
            diagnostics.add(UPGRADE_ACKNOWLEDGEMENT_CANDIDATE_HASH_MISMATCH);
        }
        if (conformance.expectedBindingRevision() != facts.currentBindingRevision()) {
            diagnostics.add(UPGRADE_CONFORMANCE_REVISION_MISMATCH);
        }
        if (!conformance.currentSemanticHash().equals(facts.currentSelection().semanticHash())) {
            diagnostics.add(UPGRADE_CONFORMANCE_CURRENT_HASH_MISMATCH);
        }
        if (!conformance.candidateSemanticHash().equals(facts.candidateSelection().semanticHash())) {
            diagnostics.add(UPGRADE_CONFORMANCE_CANDIDATE_HASH_MISMATCH);
        }
        if (!conformance.observedRequiredRefs().containsAll(matchingDeclaration.orElseThrow().requiredRefs())) {
            diagnostics.add(UPGRADE_REQUIRED_REF_MISSING);
        }
        if (facts.currentBindingRevision() == Long.MAX_VALUE) {
            diagnostics.add(UPGRADE_REVISION_OVERFLOW);
        }
        if (!diagnostics.isEmpty()) {
            return new CompatibleUpgradeAuthorization(
                    Decision.DENY, diagnostics, new CompatibleUpgradeEffectPlan(List.of()));
        }
        return new CompatibleUpgradeAuthorization(
                Decision.ALLOW,
                List.of(UPGRADE_AUTHORIZED),
                new CompatibleUpgradeEffectPlan(List.of(new UpgradeBinding(
                        facts.currentBindingRevision() + 1,
                        facts.candidateSelection()))));
    }

    private static CompatibleUpgradeAuthorization deniedUpgrade(Diagnostic diagnostic) {
        return new CompatibleUpgradeAuthorization(
                Decision.DENY, List.of(diagnostic), new CompatibleUpgradeEffectPlan(List.of()));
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
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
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
        if (!lifecycleTransitionDeclarations.isEmpty()) {
            fields.put("lifecycle.transition.count", Integer.toString(lifecycleTransitionDeclarations.size()));
            for (int index = 0; index < lifecycleTransitionDeclarations.size(); index++) {
                LifecycleTransitionDeclaration declaration = lifecycleTransitionDeclarations.get(index);
                String prefix = "lifecycle.transition." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "sourceClass.name", declaration.sourceClass().name());
                fields.put(prefix + "sourceClass.refPrefix", declaration.sourceClass().refPrefix());
                fields.put(prefix + "permittedOriginRef", declaration.permittedOriginRef());
                fields.put(prefix + "targetRef", declaration.targetRef());
                fields.put(prefix + "mergeStrategy", declaration.mergeStrategy().name());
                fields.put(prefix + "minimumApprovals", Integer.toString(declaration.minimumApprovals()));
                fields.put(prefix + "requiredCheck.count", Integer.toString(declaration.requiredChecks().size()));
                for (int checkIndex = 0; checkIndex < declaration.requiredChecks().size(); checkIndex++) {
                    fields.put(prefix + "requiredCheck." + checkIndex, declaration.requiredChecks().get(checkIndex));
                }
                fields.put(prefix + "sourceDisposition", declaration.sourceDisposition().name());
            }
        }
        if (!compatibleUpgradeDeclarations.isEmpty()) {
            fields.put("compatibleUpgrade.count", Integer.toString(compatibleUpgradeDeclarations.size()));
            for (int index = 0; index < compatibleUpgradeDeclarations.size(); index++) {
                CompatibleUpgradeDeclaration declaration = compatibleUpgradeDeclarations.get(index);
                String prefix = "compatibleUpgrade." + index + ".";
                fields.put(prefix + "sourceVersion", declaration.sourceVersion());
                fields.put(prefix + "sourceSemanticHash", declaration.sourceSemanticHash());
                fields.put(prefix + "requiredRef.count", Integer.toString(declaration.requiredRefs().size()));
                for (int refIndex = 0; refIndex < declaration.requiredRefs().size(); refIndex++) {
                    fields.put(prefix + "requiredRef." + refIndex,
                            declaration.requiredRefs().get(refIndex).exactRef());
                }
            }
        }
        return fields;
    }

    public enum RuleEffect { ALLOW, DENY }

    public enum Decision { ALLOW, DENY }

    public enum BootstrapOperation { INITIALIZE }

    public enum AtomicityRequirement { REQUIRED, NOT_REQUIRED }

    public enum MergeStrategy { MERGE_COMMIT, SQUASH, REBASE }

    public enum SourceDisposition { KEEP }

    public enum BootstrapViolation {
        BOOTSTRAP_NOT_DECLARED,
        OPERATION_MISMATCH,
        MISSING_DECLARED_REF,
        EXTRA_UNDECLARED_REF,
        CONFLICTING_REF,
        ATOMICITY_REQUIRED
    }

    public record RequiredRef(String exactRef) implements Comparable<RequiredRef> {
        public RequiredRef {
            requireText(exactRef, "exactRef");
        }

        @Override
        public int compareTo(RequiredRef other) {
            return exactRef.compareTo(Objects.requireNonNull(other, "other").exactRef);
        }
    }

    public record CompatibleUpgradeDeclaration(
            String sourceVersion,
            String sourceSemanticHash,
            List<RequiredRef> requiredRefs) {
        public CompatibleUpgradeDeclaration {
            requireText(sourceVersion, "sourceVersion");
            requireText(sourceSemanticHash, "sourceSemanticHash");
            requiredRefs = Objects.requireNonNull(requiredRefs, "requiredRefs").stream()
                    .map(ref -> Objects.requireNonNull(ref, "requiredRef"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record CompatibleUpgradeAcknowledgement(
            long expectedBindingRevision,
            String currentSemanticHash,
            String candidateSemanticHash) {
        public CompatibleUpgradeAcknowledgement {
            requirePositiveRevision(expectedBindingRevision, "expectedBindingRevision");
            requireText(currentSemanticHash, "currentSemanticHash");
            requireText(candidateSemanticHash, "candidateSemanticHash");
        }
    }

    public record CompatibleUpgradeConformanceEvidence(
            long expectedBindingRevision,
            String currentSemanticHash,
            String candidateSemanticHash,
            List<RequiredRef> observedRequiredRefs) {
        public CompatibleUpgradeConformanceEvidence {
            requirePositiveRevision(expectedBindingRevision, "expectedBindingRevision");
            requireText(currentSemanticHash, "currentSemanticHash");
            requireText(candidateSemanticHash, "candidateSemanticHash");
            observedRequiredRefs = Objects.requireNonNull(observedRequiredRefs, "observedRequiredRefs").stream()
                    .map(ref -> Objects.requireNonNull(ref, "observedRequiredRef"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record CompatibleUpgradeFacts(
            String lifetimeFamily,
            ProfileSelection currentSelection,
            long currentBindingRevision,
            ProfileSelection candidateSelection,
            CompatibleUpgradeAcknowledgement acknowledgement,
            CompatibleUpgradeConformanceEvidence conformanceEvidence) {
        public CompatibleUpgradeFacts {
            requireText(lifetimeFamily, "lifetimeFamily");
            requireProfileSelection(currentSelection, "currentSelection");
            requirePositiveRevision(currentBindingRevision, "currentBindingRevision");
            requireProfileSelection(candidateSelection, "candidateSelection");
            Objects.requireNonNull(acknowledgement, "acknowledgement");
            Objects.requireNonNull(conformanceEvidence, "conformanceEvidence");
        }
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

    public record LifecycleOperation(String name) {
        public LifecycleOperation {
            requireText(name, "name");
        }
    }

    public record LifecycleSourceClass(String name, String refPrefix) {
        public LifecycleSourceClass {
            requireText(name, "name");
            requireText(refPrefix, "refPrefix");
        }

        private boolean includes(String sourceRef) {
            return sourceRef.startsWith(refPrefix) && sourceRef.length() > refPrefix.length();
        }
    }

    public record LifecycleTransitionDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass sourceClass,
            String permittedOriginRef,
            String targetRef,
            MergeStrategy mergeStrategy,
            int minimumApprovals,
            List<String> requiredChecks,
            SourceDisposition sourceDisposition) {
        public LifecycleTransitionDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(sourceClass, "sourceClass");
            requireText(permittedOriginRef, "permittedOriginRef");
            requireText(targetRef, "targetRef");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        }
    }

    public record LifecycleFacts(
            LifecycleOperation operation,
            String sourceRef,
            String sourceTip,
            String recordedOriginRef,
            String recordedOriginTip,
            String currentTargetRef,
            String currentTargetTip,
            int currentApprovals,
            List<String> successfulChecks,
            MergeStrategy chosenStrategy) {
        public LifecycleFacts {
            Objects.requireNonNull(operation, "operation");
            requireText(sourceRef, "sourceRef");
            requireText(sourceTip, "sourceTip");
            requireText(recordedOriginRef, "recordedOriginRef");
            requireText(recordedOriginTip, "recordedOriginTip");
            requireText(currentTargetRef, "currentTargetRef");
            requireText(currentTargetTip, "currentTargetTip");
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
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
        public Snapshot {
            requireText(schemaId, "schemaId");
            requireText(compilerId, "compilerId");
            requireText(semanticHash, "semanticHash");
            canonicalRules = List.copyOf(canonicalRules);
            bootstrapDeclaration = Objects.requireNonNull(bootstrapDeclaration, "bootstrapDeclaration");
            pullRequestMergeDeclaration = Objects.requireNonNull(
                    pullRequestMergeDeclaration, "pullRequestMergeDeclaration");
            lifecycleTransitionDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleTransitionDeclarations, "lifecycleTransitionDeclarations"));
            compatibleUpgradeDeclarations = List.copyOf(Objects.requireNonNull(
                    compatibleUpgradeDeclarations, "compatibleUpgradeDeclarations"));
        }

        public Snapshot(
                String schemaId,
                String compilerId,
                String semanticHash,
                List<Rule> canonicalRules,
                Optional<BootstrapDeclaration> bootstrapDeclaration,
                Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
                List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations) {
            this(
                    schemaId,
                    compilerId,
                    semanticHash,
                    canonicalRules,
                    bootstrapDeclaration,
                    pullRequestMergeDeclaration,
                    lifecycleTransitionDeclarations,
                    List.of());
        }

        public Snapshot(
                String schemaId,
                String compilerId,
                String semanticHash,
                List<Rule> canonicalRules,
                Optional<BootstrapDeclaration> bootstrapDeclaration,
                Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration) {
            this(
                    schemaId,
                    compilerId,
                    semanticHash,
                    canonicalRules,
                    bootstrapDeclaration,
                    pullRequestMergeDeclaration,
                    List.of(),
                    List.of());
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

    public record LifecycleTransitionEffect(
            LifecycleOperation operation,
            String sourceRef,
            String expectedSourceObjectId,
            String targetRef,
            String expectedTargetObjectId,
            MergeStrategy mergeStrategy,
            SourceDisposition sourceDisposition) {
        public LifecycleTransitionEffect {
            Objects.requireNonNull(operation, "operation");
            requireText(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            requireText(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        }
    }

    public record LifecycleEffectPlan(List<LifecycleTransitionEffect> transitions) {
        public LifecycleEffectPlan {
            transitions = List.copyOf(Objects.requireNonNull(transitions, "transitions"));
            transitions.forEach(transition -> Objects.requireNonNull(transition, "transition"));
            if (transitions.size() > 1) {
                throw new IllegalArgumentException("transitions must contain at most one lifecycle transition");
            }
        }
    }

    public record LifecycleAuthorization(
            Decision decision, List<Diagnostic> diagnostics, LifecycleEffectPlan effectPlan) {
        public LifecycleAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.transitions().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle effect plan");
            }
        }
    }

    public record UpgradeBinding(long revision, ProfileSelection selection) {
        public UpgradeBinding {
            requirePositiveRevision(revision, "revision");
            requireProfileSelection(selection, "selection");
        }
    }

    public record CompatibleUpgradeEffectPlan(List<UpgradeBinding> bindings) {
        public CompatibleUpgradeEffectPlan {
            bindings = List.copyOf(Objects.requireNonNull(bindings, "bindings"));
            bindings.forEach(binding -> Objects.requireNonNull(binding, "binding"));
            if (bindings.size() > 1) {
                throw new IllegalArgumentException("bindings must contain at most one upgrade binding");
            }
        }
    }

    public record CompatibleUpgradeAuthorization(
            Decision decision, List<Diagnostic> diagnostics, CompatibleUpgradeEffectPlan effectPlan) {
        public CompatibleUpgradeAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.bindings().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with compatible upgrade effect plan");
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

    private static int compareTextLists(List<String> left, List<String> right) {
        int sharedSize = Math.min(left.size(), right.size());
        for (int index = 0; index < sharedSize; index++) {
            int comparison = left.get(index).compareTo(right.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    private static int compareRequiredRefs(List<RequiredRef> left, List<RequiredRef> right) {
        int sharedSize = Math.min(left.size(), right.size());
        for (int index = 0; index < sharedSize; index++) {
            int comparison = left.get(index).compareTo(right.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    private static void requireProfileSelection(ProfileSelection selection, String name) {
        Objects.requireNonNull(selection, name);
        requireText(selection.family(), name + ".family");
        requireText(selection.version(), name + ".version");
        requireText(selection.semanticHash(), name + ".semanticHash");
    }

    private static void requirePositiveRevision(long revision, String name) {
        if (revision < 1) {
            throw new IllegalArgumentException(name + " must be positive");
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
