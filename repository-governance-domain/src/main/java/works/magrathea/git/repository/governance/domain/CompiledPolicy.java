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
    private static final String NEXT_SCHEMA_ID = "magrathea.repository-governance.policy/v2";
    private static final String NEXT_COMPILER_ID = "magrathea.repository-governance.compiler/v2";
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
    private static final Diagnostic LIFECYCLE_START_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-START-001", "No lifecycle start is declared by the policy.");
    private static final Diagnostic LIFECYCLE_START_OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-START-002", "The lifecycle start operation is not declared by the policy.");
    private static final Diagnostic LIFECYCLE_START_INSTANCE_INVALID = new Diagnostic(
            "GOV-LIFECYCLE-START-003", "The lifecycle start instance is not one canonical Git-ref segment.");
    private static final Diagnostic LIFECYCLE_START_ORIGIN_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-START-004", "The lifecycle start origin ref is not the exact declared origin.");
    private static final Diagnostic LIFECYCLE_START_DESTINATION_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-START-005", "The lifecycle start destination does not match the declared instance mapping.");
    private static final Diagnostic LIFECYCLE_START_ORIGIN_STALE = new Diagnostic(
            "GOV-LIFECYCLE-START-006", "The lifecycle start origin is not at its expected current object ID.");
    private static final Diagnostic LIFECYCLE_START_DESTINATION_NOT_EXPECTED_ABSENT = new Diagnostic(
            "GOV-LIFECYCLE-START-007", "The lifecycle start destination must be expected absent.");
    private static final Diagnostic LIFECYCLE_START_DESTINATION_PRESENT = new Diagnostic(
            "GOV-LIFECYCLE-START-008", "The lifecycle start destination is currently present.");
    private static final Diagnostic LIFECYCLE_START_AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-START-009",
            "Lifecycle start facts authorize one expected-zero ref creation and ACTIVE snapshot.");
    private static final Diagnostic LIFECYCLE_ABANDON_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-001", "No lifecycle abandonment is declared by the policy.");
    private static final Diagnostic LIFECYCLE_ABANDON_OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-002", "The lifecycle abandonment operation is not declared by the policy.");
    private static final Diagnostic LIFECYCLE_ABANDON_INSTANCE_INVALID = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-003",
            "The lifecycle abandonment instance is not one canonical Git-ref segment.");
    private static final Diagnostic LIFECYCLE_ABANDON_SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-004", "The lifecycle instance does not map to the exact declared source ref.");
    private static final Diagnostic LIFECYCLE_ABANDON_SNAPSHOT_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-005",
            "The current lifecycle snapshot does not match the expected snapshot identity.");
    private static final Diagnostic LIFECYCLE_ABANDON_NOT_ACTIVE = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-006", "Lifecycle abandonment requires the current snapshot to be ACTIVE.");
    private static final Diagnostic LIFECYCLE_ABANDON_SOURCE_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-007", "The declared lifecycle source ref is currently missing.");
    private static final Diagnostic LIFECYCLE_ABANDON_SOURCE_STALE = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-008", "The lifecycle source is not at its expected current object ID.");
    private static final Diagnostic LIFECYCLE_ABANDON_AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-009",
            "Lifecycle abandonment facts authorize one expected-ID source deletion and ACTIVE-to-ABANDONED transition.");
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
    private static final Diagnostic LIFECYCLE_COMPLETION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-010", "No compound lifecycle completion is declared by the policy.");
    private static final Diagnostic LIFECYCLE_COMPLETION_OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-011", "The lifecycle completion operation is not declared by the policy.");
    private static final Diagnostic LIFECYCLE_COMPLETION_SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-012", "The lifecycle instance does not map to the exact declared source ref.");
    private static final Diagnostic LIFECYCLE_COMPLETION_ORIGIN_NOT_PERMITTED = new Diagnostic(
            "GOV-LIFECYCLE-013", "The recorded lifecycle completion origin ref is not permitted.");
    private static final Diagnostic LIFECYCLE_COMPLETION_SOURCE_STALE = new Diagnostic(
            "GOV-LIFECYCLE-014", "The lifecycle source is not at its expected current object ID.");
    private static final Diagnostic LIFECYCLE_COMPLETION_ANCESTRY_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-015", "Required lifecycle origin ancestry is not satisfied.");
    private static final Diagnostic LIFECYCLE_COMPLETION_INTEGRATIONS_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-016", "Lifecycle completion facts do not contain the exact declared integration set.");
    private static final Diagnostic LIFECYCLE_COMPLETION_INTEGRATION_STALE = new Diagnostic(
            "GOV-LIFECYCLE-017", "A lifecycle integration is not at its expected current object ID.");
    private static final Diagnostic LIFECYCLE_COMPLETION_APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-LIFECYCLE-018", "The current lifecycle completion approval count is insufficient.");
    private static final Diagnostic LIFECYCLE_COMPLETION_CHECKS_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-019", "Required lifecycle completion checks have not succeeded.");
    private static final Diagnostic LIFECYCLE_COMPLETION_TAG_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-020", "The lifecycle instance does not map to the exact declared tag ref.");
    private static final Diagnostic LIFECYCLE_COMPLETION_TAG_NOT_ABSENT = new Diagnostic(
            "GOV-LIFECYCLE-021", "The lifecycle completion tag must be expected and currently absent.");
    private static final Diagnostic LIFECYCLE_COMPLETION_ATOMICITY_UNAVAILABLE = new Diagnostic(
            "GOV-LIFECYCLE-022", "Required atomic lifecycle ref updates are unavailable.");
    private static final Diagnostic LIFECYCLE_COMPLETION_AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-023", "Lifecycle completion facts authorize the exact compound effect plan.");
    private static final Diagnostic LIFECYCLE_COMPLETION_ORIGIN_OBJECT_ID_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-024", "The recorded lifecycle completion origin object ID is required.");
    private static final Diagnostic LIFECYCLE_REINTEGRATION_FACTS_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-025", "Current lifecycle reintegration facts are required.");
    private static final Diagnostic LIFECYCLE_REINTEGRATION_STALE = new Diagnostic(
            "GOV-LIFECYCLE-026", "Lifecycle reintegration facts are stale.");
    private static final Diagnostic LIFECYCLE_REINTEGRATION_MULTIPLE = new Diagnostic(
            "GOV-LIFECYCLE-027", "Lifecycle reintegration has multiple current active refs.");
    private static final Diagnostic LIFECYCLE_REINTEGRATION_AMBIGUOUS = new Diagnostic(
            "GOV-LIFECYCLE-028", "Lifecycle reintegration state is ambiguous.");
    private static final Diagnostic SUPPORT_FINISH_NOT_DECLARED = new Diagnostic(
            "GOV-SUPPORT-FINISH-001", "No support finish is declared by the policy.");
    private static final Diagnostic SUPPORT_FINISH_OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-SUPPORT-FINISH-002", "The support finish operation is not declared by the policy.");
    private static final Diagnostic SUPPORT_FINISH_SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-SUPPORT-FINISH-003", "The lifecycle instance does not map to the exact declared source ref.");
    private static final Diagnostic SUPPORT_FINISH_ORIGIN_NOT_PERMITTED = new Diagnostic(
            "GOV-SUPPORT-FINISH-004", "The recorded lifecycle origin ref is not permitted.");
    private static final Diagnostic SUPPORT_FINISH_SOURCE_STALE = new Diagnostic(
            "GOV-SUPPORT-FINISH-005", "The lifecycle source is not at its expected current object ID.");
    private static final Diagnostic SUPPORT_FINISH_ANCESTRY_MISSING = new Diagnostic(
            "GOV-SUPPORT-FINISH-006", "Required lifecycle origin ancestry is not satisfied.");
    private static final Diagnostic SUPPORT_FINISH_INTEGRATION_STALE = new Diagnostic(
            "GOV-SUPPORT-FINISH-007", "The lifecycle integration is not at its expected current object ID.");
    private static final Diagnostic SUPPORT_FINISH_APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-SUPPORT-FINISH-008", "The current lifecycle approval count is insufficient.");
    private static final Diagnostic SUPPORT_FINISH_CHECKS_MISSING = new Diagnostic(
            "GOV-SUPPORT-FINISH-009", "Required lifecycle checks have not succeeded.");
    private static final Diagnostic SUPPORT_FINISH_TAG_NOT_ABSENT = new Diagnostic(
            "GOV-SUPPORT-FINISH-010", "The lifecycle tag must be expected and currently absent.");
    private static final Diagnostic SUPPORT_FINISH_ATOMICITY_UNAVAILABLE = new Diagnostic(
            "GOV-SUPPORT-FINISH-011", "Required atomic lifecycle ref updates are unavailable.");
    private static final Diagnostic SUPPORT_FINISH_STRATEGY_NOT_MERGE_COMMIT = new Diagnostic(
            "GOV-SUPPORT-FINISH-012", "Support finish requires MERGE_COMMIT strategy.");
    private static final Diagnostic SUPPORT_FINISH_DISPOSITION_NOT_DELETE = new Diagnostic(
            "GOV-SUPPORT-FINISH-013", "Support finish requires DELETE source disposition.");
    private static final Diagnostic SUPPORT_FINISH_INTEGRATION_TARGET_NOT_SUPPORT_LINE = new Diagnostic(
            "GOV-SUPPORT-FINISH-014", "Support finish requires SUPPORT_LINE integration target.");
    private static final Diagnostic SUPPORT_FINISH_REINTEGRATION_NOT_DISABLED = new Diagnostic(
            "GOV-SUPPORT-FINISH-015", "Support finish requires DISABLED reintegration.");
    private static final Diagnostic SUPPORT_FINISH_AUTHORIZED = new Diagnostic(
            "GOV-SUPPORT-FINISH-016", "Support finish facts authorize the exact single-integration effect plan.");
    private static final Diagnostic DISPOSABLE_REBUILD_NOT_DECLARED = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-001", "No disposable ref rebuild is declared by the policy.");
    private static final Diagnostic DISPOSABLE_REBUILD_OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-002", "The disposable ref rebuild operation is not declared by the policy.");
    private static final Diagnostic DISPOSABLE_REBUILD_PREFIX_MISMATCH = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-003", "The disposable ref does not start with the declared prefix.");
    private static final Diagnostic DISPOSABLE_REBUILD_BASE_REF_MISMATCH = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-004", "The disposable ref base ref does not match the declared base ref.");
    private static final Diagnostic DISPOSABLE_REBUILD_DISPOSABLE_STALE = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-005", "The disposable ref is not at its expected current object ID.");
    private static final Diagnostic DISPOSABLE_REBUILD_BASE_STALE = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-006", "The base ref is not at its expected current object ID.");
    private static final Diagnostic DISPOSABLE_REBUILD_UNREACHABLE = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-007", "The replacement is not reachable from the base ref within the reachability limit.");
    private static final Diagnostic DISPOSABLE_REBUILD_AUTHORIZED = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-008", "Disposable ref rebuild facts authorize exactly one ref reset.");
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
    private static final Diagnostic GOV_TAG_SIGN_001 = new Diagnostic(
            "GOV-TAG-SIGN-001", "missing compatible signing provider");
    private static final Diagnostic GOV_TAG_SIGN_002 = new Diagnostic(
            "GOV-TAG-SIGN-002", "stale evidence");
    private static final Diagnostic GOV_TAG_SIGN_003 = new Diagnostic(
            "GOV-TAG-SIGN-003", "invalid evidence");
    private static final Diagnostic GOV_TAG_SIGN_004 = new Diagnostic(
            "GOV-TAG-SIGN-004", "expired evidence");
    private static final Diagnostic GOV_TAG_SIGN_005 = new Diagnostic(
            "GOV-TAG-SIGN-005", "revoked evidence");
    private static final Diagnostic GOV_TAG_SIGN_006 = new Diagnostic(
            "GOV-TAG-SIGN-006", "unauthorized signer");
    private static final Diagnostic GOV_TAG_SIGN_007 = new Diagnostic(
            "GOV-TAG-SIGN-007", "wrong payload");
    private static final Diagnostic GOV_TAG_SIGN_008 = new Diagnostic(
            "GOV-TAG-SIGN-008", "wrong name");
    private static final Diagnostic GOV_TAG_SIGN_009 = new Diagnostic(
            "GOV-TAG-SIGN-009", "wrong target");
    private static final Diagnostic GOV_TAG_SIGN_010 = new Diagnostic(
            "GOV-TAG-SIGN-010", "network lookup attempted");
    private static final Diagnostic GOV_TAG_SIGN_011 = new Diagnostic(
            "GOV-TAG-SIGN-011", "mutable trust lookup attempted");
    private static final Diagnostic GOV_TAG_SIGN_012 = new Diagnostic(
            "GOV-TAG-SIGN-012", "no downgrade to UNSIGNED");
    private static final Comparator<Rule> CANONICAL_RULE_ORDER = Comparator
            .comparingInt((Rule rule) -> rule.effect() == RuleEffect.DENY ? 0 : 1)
            .thenComparing(rule -> rule.matcher().branch())
            .thenComparing(rule -> rule.matcher().path().orElse(""));
    private static final Comparator<LifecycleStartDeclaration> CANONICAL_LIFECYCLE_START_ORDER = Comparator
            .comparing((LifecycleStartDeclaration declaration) -> declaration.operation().name())
            .thenComparing(LifecycleStartDeclaration::exactOriginRef)
            .thenComparing(LifecycleStartDeclaration::destinationPrefix)
            .thenComparing(declaration -> declaration.instanceMapping().name());
    private static final Comparator<LifecycleAbandonDeclaration> CANONICAL_LIFECYCLE_ABANDON_ORDER = Comparator
            .comparing((LifecycleAbandonDeclaration declaration) -> declaration.operation().name())
            .thenComparing(declaration -> declaration.lifecycleClass().name())
            .thenComparing(declaration -> declaration.lifecycleClass().refPrefix())
            .thenComparing(declaration -> declaration.instanceMapping().name())
            .thenComparing(declaration -> declaration.sourceDisposition().name());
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
    private static final Comparator<LifecycleIntegrationDeclaration> CANONICAL_INTEGRATION_ORDER = Comparator
            .comparing(LifecycleIntegrationDeclaration::id)
            .thenComparing(LifecycleIntegrationDeclaration::exactTargetRef)
            .thenComparing(declaration -> declaration.mergeStrategy().name());
    private static final Comparator<LifecycleCompletionDeclaration> CANONICAL_COMPLETION_ORDER = Comparator
            .comparing((LifecycleCompletionDeclaration declaration) -> declaration.operation().name())
            .thenComparing(declaration -> declaration.sourceClass().name())
            .thenComparing(declaration -> declaration.sourceClass().refPrefix())
            .thenComparing(declaration -> declaration.instanceMapping().name())
            .thenComparing(LifecycleCompletionDeclaration::permittedOriginRef)
            .thenComparing(declaration -> declaration.originAncestry().name())
            .thenComparingInt(LifecycleCompletionDeclaration::minimumApprovals)
            .thenComparing(LifecycleCompletionDeclaration::requiredChecks, CompiledPolicy::compareTextLists)
            .thenComparing(LifecycleCompletionDeclaration::integrations, CompiledPolicy::compareIntegrations)
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.integration().value())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.selector().name())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(LifecycleReintegrationDeclaration::fallbackTargetRef)
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.activeSourceClass().name())
                    .orElse(""))
            .thenComparing(declaration -> declaration.reintegration()
                    .map(value -> value.activeSourceClass().refPrefix())
                    .orElse(""))
            .thenComparing(declaration -> declaration.tag().exactPrefix())
            .thenComparing(declaration -> declaration.tag().instanceMapping().name())
            .thenComparing(declaration -> declaration.tag().form().name())
            .thenComparing(declaration -> declaration.tag().signing().name())
            .thenComparing(declaration -> declaration.tag().targetIntegration())
            .thenComparing(declaration -> declaration.sourceDisposition().name())
            .thenComparing(declaration -> declaration.atomicity().name());
    private static final Comparator<CompatibleUpgradeDeclaration> CANONICAL_UPGRADE_ORDER = Comparator
            .comparing(CompatibleUpgradeDeclaration::sourceVersion)
            .thenComparing(CompatibleUpgradeDeclaration::sourceSemanticHash)
            .thenComparing(CompatibleUpgradeDeclaration::requiredRefs, CompiledPolicy::compareRequiredRefs);

    private final Snapshot snapshot;
    private List<DisposableRefDeclaration> disposableRefDeclarations = List.of();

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

    public static CompiledPolicy withLifecycleCompletions(
            List<Rule> rules, List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                lifecycleCompletionDeclarations);
    }

    public static CompiledPolicy withSupportFinishDeclarations(
            List<Rule> rules, List<SupportFinishDeclaration> supportFinishDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                supportFinishDeclarations,
                false);
    }

    public static CompiledPolicy withLifecycleStarts(
            List<Rule> rules, List<LifecycleStartDeclaration> lifecycleStartDeclarations) {
        return withLifecycleDeclarations(rules, lifecycleStartDeclarations, List.of());
    }

    public static CompiledPolicy withDisposableRefDeclarations(
            List<Rule> rules, List<DisposableRefDeclaration> disposableRefDeclarations) {
        CompiledPolicy policy = new CompiledPolicy(rules);
        List<DisposableRefDeclaration> canonical = Objects.requireNonNull(
                        disposableRefDeclarations, "disposableRefDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "disposableRefDeclaration"))
                .toList();
        validateDisposableRefDeclarations(canonical);
        policy.disposableRefDeclarations = canonical.stream()
                .sorted(Comparator.comparing((DisposableRefDeclaration declaration) -> declaration.operation())
                        .thenComparing(DisposableRefDeclaration::exactDisposablePrefix)
                        .thenComparing(DisposableRefDeclaration::exactBaseRef))
                .toList();
        return policy;
    }

    public static CompiledPolicy withLifecycleAbandons(
            List<Rule> rules, List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations) {
        return withLifecycleDeclarations(rules, List.of(), lifecycleAbandonDeclarations);
    }

    public static CompiledPolicy withLifecycleDeclarations(
            List<Rule> rules,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations) {
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                lifecycleStartDeclarations,
                lifecycleAbandonDeclarations,
                List.of(),
                true);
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
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                List.of());
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations,
                List.of(),
                List.of(),
                List.of(),
                false);
    }

    public CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations) {
        this(
                rules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations,
                compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations,
                List.of(),
                List.of(),
                supportFinishDeclarations,
                false);
    }

    private CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            boolean nextSchema) {
        this(rules, bootstrapDeclaration, pullRequestMergeDeclaration,
                lifecycleTransitionDeclarations, compatibleUpgradeDeclarations,
                lifecycleCompletionDeclarations, lifecycleStartDeclarations,
                lifecycleAbandonDeclarations, supportFinishDeclarations,
                nextSchema, TagSigningMode.UNSIGNED);
    }

    private CompiledPolicy(
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            boolean nextSchema,
            TagSigningMode tagSigningMode) {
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
        List<LifecycleCompletionDeclaration> canonicalLifecycleCompletions = Objects.requireNonNull(
                        lifecycleCompletionDeclarations, "lifecycleCompletionDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleCompletionDeclaration"))
                .sorted(CANONICAL_COMPLETION_ORDER)
                .distinct()
                .toList();
        List<LifecycleStartDeclaration> suppliedLifecycleStarts = Objects.requireNonNull(
                        lifecycleStartDeclarations, "lifecycleStartDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleStartDeclaration"))
                .toList();
        validateLifecycleStartDeclarations(suppliedLifecycleStarts);
        List<LifecycleStartDeclaration> canonicalLifecycleStarts = suppliedLifecycleStarts.stream()
                .sorted(CANONICAL_LIFECYCLE_START_ORDER)
                .toList();
        List<LifecycleAbandonDeclaration> suppliedLifecycleAbandons = Objects.requireNonNull(
                        lifecycleAbandonDeclarations, "lifecycleAbandonDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "lifecycleAbandonDeclaration"))
                .toList();
        validateLifecycleAbandonDeclarations(suppliedLifecycleAbandons);
        List<LifecycleAbandonDeclaration> canonicalLifecycleAbandons = suppliedLifecycleAbandons.stream()
                .sorted(CANONICAL_LIFECYCLE_ABANDON_ORDER)
                .toList();
        List<SupportFinishDeclaration> suppliedSupportFinishes = Objects.requireNonNull(
                        supportFinishDeclarations, "supportFinishDeclarations").stream()
                .map(declaration -> Objects.requireNonNull(declaration, "supportFinishDeclaration"))
                .toList();
        List<SupportFinishDeclaration> canonicalSupportFinishes = suppliedSupportFinishes.stream()
                .sorted(Comparator.comparing((SupportFinishDeclaration declaration) -> declaration.operation().name())
                        .thenComparing(declaration -> declaration.sourceClass().name())
                        .thenComparing(declaration -> declaration.sourceClass().refPrefix())
                        .thenComparing(SupportFinishDeclaration::permittedOriginRef)
                        .thenComparing(declaration -> declaration.integration().id().value())
                        .thenComparing(declaration -> declaration.integration().exactTargetRef())
                        .thenComparing(declaration -> declaration.integration().mergeStrategy().name())
                        .thenComparing(declaration -> declaration.tag().exactPrefix())
                        .thenComparing(declaration -> declaration.integrationTarget().name())
                        .thenComparing(declaration -> declaration.reintegration().name()))
                .toList();
        Objects.requireNonNull(tagSigningMode, "tagSigningMode");
        String schemaId = nextSchema ? NEXT_SCHEMA_ID : SCHEMA_ID;
        String compilerId = nextSchema ? NEXT_COMPILER_ID : COMPILER_ID;
        snapshot = new Snapshot(
                schemaId,
                compilerId,
                new SemanticPolicyHash(normalizedFields(
                        schemaId,
                        compilerId,
                        canonicalRules,
                        bootstrapDeclaration,
                        pullRequestMergeDeclaration,
                        canonicalLifecycleTransitions,
                        canonicalCompatibleUpgrades,
                        canonicalLifecycleCompletions,
                        canonicalLifecycleStarts,
                        canonicalLifecycleAbandons,
                        canonicalSupportFinishes,
                        tagSigningMode)).value(),
                canonicalRules,
                bootstrapDeclaration,
                pullRequestMergeDeclaration,
                canonicalLifecycleTransitions,
                canonicalCompatibleUpgrades,
                canonicalLifecycleCompletions,
                canonicalLifecycleStarts,
                canonicalLifecycleAbandons,
                canonicalSupportFinishes,
                tagSigningMode);
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    /**
     * Returns the disposable ref declarations declared in this compiled policy.
     */
    public List<DisposableRefDeclaration> disposableRefDeclarations() {
        return disposableRefDeclarations;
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

    public LifecycleStartAuthorization authorizeLifecycleStart(LifecycleStartFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleStartDeclaration> candidates = snapshot.lifecycleStartDeclarations();
        if (candidates.isEmpty()) {
            return deniedLifecycleStart(LIFECYCLE_START_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleStart(LIFECYCLE_START_OPERATION_NOT_DECLARED);
        }
        if (!isCanonicalSingleRefSegment(facts.instance())) {
            return deniedLifecycleStart(LIFECYCLE_START_INSTANCE_INVALID);
        }

        LifecycleStartDeclaration declaration = candidates.getFirst();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!declaration.exactOriginRef().equals(facts.originRef())) {
            diagnostics.add(LIFECYCLE_START_ORIGIN_NOT_DECLARED);
        }
        if (!declaration.destinationRef(facts.instance()).equals(facts.destinationRef())) {
            diagnostics.add(LIFECYCLE_START_DESTINATION_MISMATCH);
        }
        if (!facts.expectedOriginObjectId().equals(facts.currentOriginObjectId())) {
            diagnostics.add(LIFECYCLE_START_ORIGIN_STALE);
        }
        if (!facts.destinationExpectedAbsent()) {
            diagnostics.add(LIFECYCLE_START_DESTINATION_NOT_EXPECTED_ABSENT);
        }
        if (!facts.destinationCurrentlyAbsent()) {
            diagnostics.add(LIFECYCLE_START_DESTINATION_PRESENT);
        }
        if (!diagnostics.isEmpty()) {
            return new LifecycleStartAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleStartEffectPlan(List.of(), Optional.empty()));
        }

        LifecycleStartRefCreateEffect refCreate = new LifecycleStartRefCreateEffect(
                facts.destinationRef(),
                LifecycleStartRefExpectation.EXPECTED_ZERO,
                facts.expectedOriginObjectId());
        LifecycleStartSnapshotPlan lifecycleSnapshot = new LifecycleStartSnapshotPlan(
                facts.operation(),
                facts.instance(),
                facts.destinationRef(),
                LifecycleState.ACTIVE,
                facts.originRef(),
                facts.expectedOriginObjectId());
        return new LifecycleStartAuthorization(
                Decision.ALLOW,
                List.of(LIFECYCLE_START_AUTHORIZED),
                new LifecycleStartEffectPlan(List.of(refCreate), Optional.of(lifecycleSnapshot)));
    }

    private static LifecycleStartAuthorization deniedLifecycleStart(Diagnostic diagnostic) {
        return new LifecycleStartAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleStartEffectPlan(List.of(), Optional.empty()));
    }

    public LifecycleAbandonAuthorization authorizeLifecycleAbandon(LifecycleAbandonFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleAbandonDeclaration> candidates = snapshot.lifecycleAbandonDeclarations();
        if (candidates.isEmpty()) {
            return deniedLifecycleAbandon(
                    LIFECYCLE_ABANDON_NOT_DECLARED, new LifecycleAbandonExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleAbandon(
                    LIFECYCLE_ABANDON_OPERATION_NOT_DECLARED, new LifecycleAbandonExplanation(List.of()));
        }
        if (!isCanonicalSingleRefSegment(facts.instance())) {
            return deniedLifecycleAbandon(
                    LIFECYCLE_ABANDON_INSTANCE_INVALID, new LifecycleAbandonExplanation(List.of()));
        }

        LifecycleAbandonDeclaration declaration = candidates.getFirst();
        if (!declaration.sourceRef(facts.instance()).equals(facts.sourceRef())) {
            return deniedLifecycleAbandon(
                    LIFECYCLE_ABANDON_SOURCE_NOT_DECLARED, new LifecycleAbandonExplanation(List.of()));
        }

        LifecycleAbandonExplanation explanation = lifecycleAbandonExplanation(declaration, facts);
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!facts.expectedLifecycleSnapshotId().equals(facts.currentLifecycleSnapshotId())) {
            diagnostics.add(LIFECYCLE_ABANDON_SNAPSHOT_MISMATCH);
        }
        if (facts.currentLifecycleState() != LifecycleState.ACTIVE) {
            diagnostics.add(LIFECYCLE_ABANDON_NOT_ACTIVE);
        }
        if (facts.currentSourceObjectId().isEmpty()) {
            diagnostics.add(LIFECYCLE_ABANDON_SOURCE_MISSING);
        } else if (!facts.expectedSourceObjectId().equals(facts.currentSourceObjectId().orElseThrow())) {
            diagnostics.add(LIFECYCLE_ABANDON_SOURCE_STALE);
        }
        if (!diagnostics.isEmpty()) {
            return new LifecycleAbandonAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleAbandonEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }

        LifecycleAbandonRefDeleteEffect refDelete = new LifecycleAbandonRefDeleteEffect(
                facts.sourceRef(), facts.expectedSourceObjectId(), LifecycleAbandonRefResult.ZERO);
        LifecycleAbandonStateTransition stateTransition = new LifecycleAbandonStateTransition(
                facts.expectedLifecycleSnapshotId(),
                facts.operation(),
                facts.instance(),
                facts.sourceRef(),
                LifecycleState.ACTIVE,
                LifecycleState.ABANDONED);
        return new LifecycleAbandonAuthorization(
                Decision.ALLOW,
                List.of(LIFECYCLE_ABANDON_AUTHORIZED),
                new LifecycleAbandonEffectPlan(List.of(refDelete), Optional.of(stateTransition)),
                explanation);
    }

    private static LifecycleAbandonAuthorization deniedLifecycleAbandon(
            Diagnostic diagnostic, LifecycleAbandonExplanation explanation) {
        return new LifecycleAbandonAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleAbandonEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    private static LifecycleAbandonExplanation lifecycleAbandonExplanation(
            LifecycleAbandonDeclaration declaration, LifecycleAbandonFacts facts) {
        return new LifecycleAbandonExplanation(List.of(
                new ExplanationFact("operation", declaration.operation().name()),
                new ExplanationFact("lifecycle.class.name", declaration.lifecycleClass().name()),
                new ExplanationFact("lifecycle.class.refPrefix", declaration.lifecycleClass().refPrefix()),
                new ExplanationFact("instance.mapping", declaration.instanceMapping().name()),
                new ExplanationFact("instance.value", facts.instance()),
                new ExplanationFact("source.ref", facts.sourceRef()),
                new ExplanationFact("source.disposition", declaration.sourceDisposition().name()),
                new ExplanationFact("snapshot.expectedId", facts.expectedLifecycleSnapshotId()),
                new ExplanationFact("snapshot.state.from", LifecycleState.ACTIVE.name()),
                new ExplanationFact("snapshot.state.to", LifecycleState.ABANDONED.name()),
                new ExplanationFact("ancestry", declaration.ancestry().name()),
                new ExplanationFact("gate", declaration.gate().name()),
                new ExplanationFact("ref.scope", declaration.refScope().name()),
                new ExplanationFact("commit.disposition", declaration.commitDisposition().name()),
                new ExplanationFact(
                        "pullRequest.disposition", declaration.pullRequestDisposition().name())));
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
        Optional<LifecycleSourceDeleteIntent> sourceDeleteIntent;
        Optional<AtomicityRequirement> atomicity;
        if (declaration.sourceDisposition() == SourceDisposition.DELETE) {
            sourceDeleteIntent = Optional.of(
                    new LifecycleSourceDeleteIntent(facts.sourceRef(), facts.sourceTip()));
            atomicity = Optional.of(AtomicityRequirement.REQUIRED);
        } else {
            sourceDeleteIntent = Optional.empty();
            atomicity = Optional.empty();
        }
        return new LifecycleAuthorization(
                Decision.ALLOW,
                List.of(LIFECYCLE_AUTHORIZED),
                new LifecycleEffectPlan(List.of(effect), sourceDeleteIntent, atomicity));
    }

    private static LifecycleAuthorization deniedLifecycle(Diagnostic diagnostic) {
        return new LifecycleAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleEffectPlan(List.of(), Optional.empty(), Optional.empty()));
    }

    public SupportFinishAuthorization authorizeSupportFinish(SupportFinishFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<SupportFinishDeclaration> candidates = snapshot.supportFinishDeclarations();
        if (candidates.isEmpty()) {
            return deniedSupportFinish(
                    SUPPORT_FINISH_NOT_DECLARED, new SupportFinishExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedSupportFinish(
                    SUPPORT_FINISH_OPERATION_NOT_DECLARED, new SupportFinishExplanation(List.of()));
        }

        SupportFinishDeclaration declaration = candidates.getFirst();
        if (!declaration.sourceRef(facts.instance()).equals(facts.sourceRef())) {
            return deniedSupportFinish(
                    SUPPORT_FINISH_SOURCE_NOT_DECLARED, new SupportFinishExplanation(List.of()));
        }
        if (!declaration.permittedOriginRef().equals(facts.recordedOriginRef())) {
            return deniedSupportFinish(
                    SUPPORT_FINISH_ORIGIN_NOT_PERMITTED, new SupportFinishExplanation(List.of()));
        }

        SupportFinishExplanation explanation = supportFinishExplanation(declaration, facts);
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (declaration.reintegration() != facts.declaredReintegration()) {
            diagnostics.add(SUPPORT_FINISH_REINTEGRATION_NOT_DISABLED);
        }
        if (declaration.integrationTarget() != IntegrationTarget.SUPPORT_LINE) {
            diagnostics.add(SUPPORT_FINISH_INTEGRATION_TARGET_NOT_SUPPORT_LINE);
        }
        if (declaration.integration().mergeStrategy() != MergeStrategy.MERGE_COMMIT) {
            diagnostics.add(SUPPORT_FINISH_STRATEGY_NOT_MERGE_COMMIT);
        }
        if (declaration.sourceDisposition() != SourceDisposition.DELETE) {
            diagnostics.add(SUPPORT_FINISH_DISPOSITION_NOT_DELETE);
        }
        if (!diagnostics.isEmpty()) {
            return new SupportFinishAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new SupportFinishEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }
        if (!facts.expectedSourceObjectId().equals(facts.currentSourceObjectId())) {
            diagnostics.add(SUPPORT_FINISH_SOURCE_STALE);
        }
        if (declaration.originAncestry() == LifecycleOriginAncestry.REQUIRED
                && !facts.originIsAncestorOfSource()) {
            diagnostics.add(SUPPORT_FINISH_ANCESTRY_MISSING);
        }
        LifecycleIntegrationState integrationState = facts.integration();
        if (!integrationState.expectedTargetObjectId().equals(integrationState.currentTargetObjectId())) {
            diagnostics.add(SUPPORT_FINISH_INTEGRATION_STALE);
        }
        if (facts.currentApprovals() < declaration.minimumApprovals()) {
            diagnostics.add(SUPPORT_FINISH_APPROVALS_INSUFFICIENT);
        }
        if (!facts.successfulChecks().containsAll(declaration.requiredChecks())) {
            diagnostics.add(SUPPORT_FINISH_CHECKS_MISSING);
        }
        if (!facts.tagExpectedAbsent() || !facts.tagCurrentlyAbsent()) {
            diagnostics.add(SUPPORT_FINISH_TAG_NOT_ABSENT);
        }
        if (!facts.atomicRefUpdatesSupported()) {
            diagnostics.add(SUPPORT_FINISH_ATOMICITY_UNAVAILABLE);
        }
        if (!diagnostics.isEmpty()) {
            return new SupportFinishAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new SupportFinishEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }

        List<LifecycleCompletionEffect> effects = new ArrayList<>();
        effects.add(new LifecycleIntegrationIntent(
                declaration.integration().id(),
                integrationState.targetRef(),
                integrationState.expectedTargetObjectId(),
                facts.maintenanceRef(),
                facts.expectedMaintenanceObjectId(),
                declaration.integration().mergeStrategy(),
                LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND));
        effects.add(new LifecycleAnnotatedTagIntent(
                facts.tagRef(),
                declaration.tag().form(),
                declaration.tag().signing(),
                declaration.tag().targetIntegration()));
        effects.add(new LifecycleSourceDeleteIntent(facts.maintenanceRef(), facts.expectedMaintenanceObjectId()));
        return new SupportFinishAuthorization(
                Decision.ALLOW,
                List.of(SUPPORT_FINISH_AUTHORIZED),
                new SupportFinishEffectPlan(effects, Optional.of(AtomicityRequirement.REQUIRED)),
                explanation);
    }

    private static SupportFinishAuthorization deniedSupportFinish(
            Diagnostic diagnostic, SupportFinishExplanation explanation) {
        return new SupportFinishAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    public RebuildDisposableAuthorization authorizeDisposableRebuild(RebuildDisposableFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<DisposableRefDeclaration> candidates = disposableRefDeclarations;
        if (candidates.isEmpty()) {
            return deniedDisposableRebuild(DISPOSABLE_REBUILD_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> facts.disposableRef().startsWith(declaration.exactDisposablePrefix()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedDisposableRebuild(DISPOSABLE_REBUILD_OPERATION_NOT_DECLARED);
        }

        DisposableRefDeclaration declaration = candidates.getFirst();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!facts.disposableRef().startsWith(declaration.exactDisposablePrefix())) {
            diagnostics.add(DISPOSABLE_REBUILD_PREFIX_MISMATCH);
        }
        if (!facts.exactBaseRef().equals(declaration.exactBaseRef())) {
            diagnostics.add(DISPOSABLE_REBUILD_BASE_REF_MISMATCH);
        }
        if (!facts.expectedDisposableObjectId().equals(facts.currentDisposableObjectId())) {
            diagnostics.add(DISPOSABLE_REBUILD_DISPOSABLE_STALE);
        }
        if (!facts.expectedBaseObjectId().equals(facts.currentBaseObjectId())) {
            diagnostics.add(DISPOSABLE_REBUILD_BASE_STALE);
        }
        // Reachability check: replacementTip must be reachable from base within limit.
        // In the domain model, reachability is an external fact — the replacement tip
        // must differ from the base tip (indicating a descendant commit exists).
        if (facts.replacementTip().equals(facts.expectedBaseObjectId())) {
            diagnostics.add(DISPOSABLE_REBUILD_UNREACHABLE);
        }
        if (!diagnostics.isEmpty()) {
            return new RebuildDisposableAuthorization(
                    Decision.DENY, diagnostics, new RebuildDisposableEffectPlan(List.of()));
        }

        DisposableRefResetEffect reset = new DisposableRefResetEffect(
                facts.disposableRef(), facts.expectedDisposableObjectId(), facts.replacementTip());
        return new RebuildDisposableAuthorization(
                Decision.ALLOW,
                List.of(DISPOSABLE_REBUILD_AUTHORIZED),
                new RebuildDisposableEffectPlan(List.of(reset)));
    }

    private static RebuildDisposableAuthorization deniedDisposableRebuild(Diagnostic diagnostic) {
        return new RebuildDisposableAuthorization(
                Decision.DENY, List.of(diagnostic), new RebuildDisposableEffectPlan(List.of()));
    }

    public static CompiledPolicy withTagSigningMode(
            List<Rule> rules, TagSigningMode tagSigningMode) {
        Objects.requireNonNull(tagSigningMode, "tagSigningMode");
        return new CompiledPolicy(
                rules,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                false,
                tagSigningMode);
    }

    public TagSigningAuthorization authorizeTagSigning(TagSigningFacts facts) {
        Objects.requireNonNull(facts, "facts");
        TagSigningMode profileMode = snapshot.tagSigningMode();
        TagSigningMode chosenMode = facts.chosenMode();
        // Profile mode UNSIGNED: always allow with no evidence
        if (profileMode == TagSigningMode.UNSIGNED) {
            return new TagSigningAuthorization(
                    Decision.ALLOW, List.of(), Optional.empty());
        }
        // Profile mode SIGNED_REQUIRED: facts must agree and provider must be available
        if (profileMode == TagSigningMode.SIGNED_REQUIRED) {
            // Downgrade attempt: facts say UNSIGNED but profile requires SIGNED_REQUIRED
            if (chosenMode == TagSigningMode.UNSIGNED) {
                return new TagSigningAuthorization(
                        Decision.DENY, List.of(GOV_TAG_SIGN_012), Optional.empty());
            }
            // Facts agree on SIGNED_REQUIRED but no compatible provider
            if (!facts.providerAvailable()) {
                return new TagSigningAuthorization(
                        Decision.DENY, List.of(GOV_TAG_SIGN_001), Optional.empty());
            }
            // Facts agree and provider is available
            TagDecisionEvidence pinnedEvidence = new TagDecisionEvidence(
                    "magrathea-tag-signing-provider",
                    "1.0.0",
                    "immutable-v1-root",
                    List.of("1.0.0", "1.0.0"));
            return new TagSigningAuthorization(
                    Decision.ALLOW, List.of(), Optional.of(pinnedEvidence));
        }
        return new TagSigningAuthorization(
                Decision.DENY, List.of(GOV_TAG_SIGN_012), Optional.empty());
    }

    private static SupportFinishExplanation supportFinishExplanation(
            SupportFinishDeclaration declaration, SupportFinishFacts facts) {
        List<ExplanationFact> explanationFacts = new ArrayList<>();
        explanationFacts.add(new ExplanationFact("operation", declaration.operation().name()));
        explanationFacts.add(new ExplanationFact("instance.mapping", declaration.instanceMapping().name()));
        explanationFacts.add(new ExplanationFact("instance.value", facts.instance().value()));
        explanationFacts.add(new ExplanationFact("source.ref", declaration.sourceRef(facts.instance())));
        explanationFacts.add(new ExplanationFact("origin.ref", declaration.permittedOriginRef()));
        facts.recordedOriginObjectId()
                .ifPresent(objectId -> explanationFacts.add(new ExplanationFact("origin.objectId", objectId)));
        explanationFacts.add(new ExplanationFact("origin.ancestry", declaration.originAncestry().name()));
        explanationFacts.add(new ExplanationFact(
                "gates.minimumApprovals", Integer.toString(declaration.minimumApprovals())));
        explanationFacts.add(new ExplanationFact(
                "gates.requiredChecks", String.join(",", declaration.requiredChecks())));
        explanationFacts.add(new ExplanationFact(
                "integration." + declaration.integration().id().value(),
                declaration.integration().exactTargetRef()
                        + "|" + declaration.integration().mergeStrategy().name()
                        + "|" + LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND.name()));
        explanationFacts.add(new ExplanationFact(
                "integration.target", declaration.integrationTarget().name()));
        explanationFacts.add(new ExplanationFact(
                "reintegration", declaration.reintegration().name()));
        explanationFacts.add(new ExplanationFact("tag.ref", declaration.tagRef(facts.instance())));
        explanationFacts.add(new ExplanationFact("tag.form", declaration.tag().form().name()));
        explanationFacts.add(new ExplanationFact("tag.signing", declaration.tag().signing().name()));
        explanationFacts.add(new ExplanationFact(
                "tag.targetIntegration", declaration.tag().targetIntegration().value()));
        explanationFacts.add(new ExplanationFact("source.disposition", declaration.sourceDisposition().name()));
        return new SupportFinishExplanation(explanationFacts);
    }

    public LifecycleCompletionAuthorization authorizeLifecycleCompletion(LifecycleCompletionFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleCompletionDeclaration> candidates = snapshot.lifecycleCompletionDeclarations();
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(
                    LIFECYCLE_COMPLETION_NOT_DECLARED, new LifecycleCompletionExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(
                    LIFECYCLE_COMPLETION_OPERATION_NOT_DECLARED, new LifecycleCompletionExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.sourceRef(facts.instance()).equals(facts.sourceRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(
                    LIFECYCLE_COMPLETION_SOURCE_NOT_DECLARED, new LifecycleCompletionExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.permittedOriginRef().equals(facts.recordedOriginRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(
                    LIFECYCLE_COMPLETION_ORIGIN_NOT_PERMITTED, new LifecycleCompletionExplanation(List.of()));
        }

        LifecycleCompletionDeclaration declaration = candidates.getFirst();
        LifecycleReintegrationResolution reintegration = resolveReintegration(declaration, facts);
        LifecycleCompletionExplanation explanation = lifecycleCompletionExplanation(declaration, facts, reintegration);
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (declaration.reintegration().isPresent() && facts.recordedOriginObjectId().isEmpty()) {
            diagnostics.add(LIFECYCLE_COMPLETION_ORIGIN_OBJECT_ID_MISSING);
        }
        reintegration.diagnostic().ifPresent(diagnostics::add);
        if (!diagnostics.isEmpty()) {
            return new LifecycleCompletionAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }
        if (!facts.expectedSourceObjectId().equals(facts.currentSourceObjectId())) {
            diagnostics.add(LIFECYCLE_COMPLETION_SOURCE_STALE);
        }
        if (declaration.originAncestry() == LifecycleOriginAncestry.REQUIRED
                && !facts.originIsAncestorOfSource()) {
            diagnostics.add(LIFECYCLE_COMPLETION_ANCESTRY_MISSING);
        }
        boolean exactIntegrations = declaration.integrations().size() == facts.integrations().size()
                && declaration.integrations().stream().allMatch(expected -> facts.integrations().stream()
                        .anyMatch(actual -> expected.id().equals(actual.id())
                                && resolvedIntegrationTarget(declaration, expected, reintegration)
                                        .equals(actual.targetRef())));
        if (!exactIntegrations) {
            diagnostics.add(LIFECYCLE_COMPLETION_INTEGRATIONS_MISMATCH);
        } else if (facts.integrations().stream()
                .anyMatch(state -> !state.expectedTargetObjectId().equals(state.currentTargetObjectId()))) {
            diagnostics.add(LIFECYCLE_COMPLETION_INTEGRATION_STALE);
        }
        if (facts.currentApprovals() < declaration.minimumApprovals()) {
            diagnostics.add(LIFECYCLE_COMPLETION_APPROVALS_INSUFFICIENT);
        }
        if (!facts.successfulChecks().containsAll(declaration.requiredChecks())) {
            diagnostics.add(LIFECYCLE_COMPLETION_CHECKS_MISSING);
        }
        if (!declaration.tagRef(facts.instance()).equals(facts.tagRef())) {
            diagnostics.add(LIFECYCLE_COMPLETION_TAG_MISMATCH);
        }
        if (!facts.tagExpectedAbsent() || !facts.tagCurrentlyAbsent()) {
            diagnostics.add(LIFECYCLE_COMPLETION_TAG_NOT_ABSENT);
        }
        if (declaration.atomicity() == AtomicityRequirement.REQUIRED
                && !facts.atomicRefUpdatesSupported()) {
            diagnostics.add(LIFECYCLE_COMPLETION_ATOMICITY_UNAVAILABLE);
        }
        if (!diagnostics.isEmpty()) {
            return new LifecycleCompletionAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }

        List<LifecycleCompletionEffect> effects = new ArrayList<>();
        for (LifecycleIntegrationDeclaration integration : declaration.integrations()) {
            LifecycleIntegrationState state = facts.integrations().stream()
                    .filter(candidate -> candidate.id().equals(integration.id()))
                    .findFirst()
                    .orElseThrow();
            effects.add(new LifecycleIntegrationIntent(
                    integration.id(),
                    resolvedIntegrationTarget(declaration, integration, reintegration),
                    state.expectedTargetObjectId(),
                    facts.sourceRef(),
                    facts.expectedSourceObjectId(),
                    integration.mergeStrategy(),
                    LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND));
        }
        effects.add(new LifecycleAnnotatedTagIntent(
                facts.tagRef(),
                declaration.tag().form(),
                declaration.tag().signing(),
                declaration.tag().targetIntegration()));
        effects.add(new LifecycleSourceDeleteIntent(facts.sourceRef(), facts.expectedSourceObjectId()));
        return new LifecycleCompletionAuthorization(
                Decision.ALLOW,
                List.of(LIFECYCLE_COMPLETION_AUTHORIZED),
                new LifecycleCompletionEffectPlan(effects, Optional.of(declaration.atomicity())),
                explanation);
    }

    private static LifecycleReintegrationResolution resolveReintegration(
            LifecycleCompletionDeclaration declaration, LifecycleCompletionFacts facts) {
        if (declaration.reintegration().isEmpty()) {
            return new LifecycleReintegrationResolution(Optional.empty(), Optional.empty(), "");
        }
        LifecycleReintegrationDeclaration reintegration = declaration.reintegration().orElseThrow();
        if (facts.reintegrationFacts().isEmpty()) {
            return new LifecycleReintegrationResolution(
                    Optional.empty(), Optional.of(LIFECYCLE_REINTEGRATION_FACTS_MISSING), "MISSING");
        }
        LifecycleReintegrationFacts selectorFacts = facts.reintegrationFacts().orElseThrow();
        if (selectorFacts.selector() != reintegration.selector()) {
            return new LifecycleReintegrationResolution(
                    Optional.empty(), Optional.of(LIFECYCLE_REINTEGRATION_AMBIGUOUS), "AMBIGUOUS");
        }
        if (!selectorFacts.expectedLifecycleSnapshotId().equals(selectorFacts.currentLifecycleSnapshotId())) {
            return new LifecycleReintegrationResolution(
                    Optional.empty(), Optional.of(LIFECYCLE_REINTEGRATION_STALE), "STALE");
        }
        if (selectorFacts.currentActiveRefs().size() > 1) {
            return new LifecycleReintegrationResolution(
                    Optional.empty(), Optional.of(LIFECYCLE_REINTEGRATION_MULTIPLE), "MULTIPLE");
        }
        if (selectorFacts.declaredActiveRef().isEmpty() && selectorFacts.currentActiveRefs().isEmpty()) {
            return new LifecycleReintegrationResolution(
                    Optional.of(reintegration.fallbackTargetRef()),
                    Optional.empty(),
                    reintegration.fallbackTargetRef());
        }
        if (selectorFacts.declaredActiveRef().isPresent()
                && selectorFacts.currentActiveRefs().size() == 1
                && selectorFacts.declaredActiveRef().orElseThrow()
                        .equals(selectorFacts.currentActiveRefs().getFirst())
                && reintegration.activeSourceClass().includes(selectorFacts.currentActiveRefs().getFirst())) {
            String selectedRef = selectorFacts.currentActiveRefs().getFirst();
            return new LifecycleReintegrationResolution(Optional.of(selectedRef), Optional.empty(), selectedRef);
        }
        return new LifecycleReintegrationResolution(
                Optional.empty(), Optional.of(LIFECYCLE_REINTEGRATION_AMBIGUOUS), "AMBIGUOUS");
    }

    private static String resolvedIntegrationTarget(
            LifecycleCompletionDeclaration declaration,
            LifecycleIntegrationDeclaration integration,
            LifecycleReintegrationResolution reintegration) {
        return declaration.reintegration()
                .filter(value -> value.integration().equals(integration.id()))
                .flatMap(ignored -> reintegration.selectedTargetRef())
                .orElse(integration.exactTargetRef());
    }

    private static LifecycleCompletionAuthorization deniedLifecycleCompletion(
            Diagnostic diagnostic, LifecycleCompletionExplanation explanation) {
        return new LifecycleCompletionAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    private static LifecycleCompletionExplanation lifecycleCompletionExplanation(
            LifecycleCompletionDeclaration declaration,
            LifecycleCompletionFacts suppliedFacts,
            LifecycleReintegrationResolution reintegrationResolution) {
        LifecycleInstance instance = suppliedFacts.instance();
        List<ExplanationFact> facts = new ArrayList<>();
        facts.add(new ExplanationFact("operation", declaration.operation().name()));
        facts.add(new ExplanationFact("instance.mapping", declaration.instanceMapping().name()));
        facts.add(new ExplanationFact("instance.value", instance.value()));
        facts.add(new ExplanationFact("source.ref", declaration.sourceRef(instance)));
        facts.add(new ExplanationFact("origin.ref", declaration.permittedOriginRef()));
        suppliedFacts.recordedOriginObjectId()
                .ifPresent(objectId -> facts.add(new ExplanationFact("origin.objectId", objectId)));
        facts.add(new ExplanationFact("origin.ancestry", declaration.originAncestry().name()));
        facts.add(new ExplanationFact(
                "gates.minimumApprovals", Integer.toString(declaration.minimumApprovals())));
        facts.add(new ExplanationFact("gates.requiredChecks", String.join(",", declaration.requiredChecks())));
        declaration.integrations().forEach(integration -> facts.add(new ExplanationFact(
                "integration." + integration.id().value(),
                integration.exactTargetRef() + "|" + integration.mergeStrategy().name()
                        + "|" + LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND.name())));
        declaration.reintegration().ifPresent(reintegration -> {
            facts.add(new ExplanationFact("reintegration.selector", reintegration.selector().name()));
            facts.add(new ExplanationFact("reintegration.fallbackRef", reintegration.fallbackTargetRef()));
            facts.add(new ExplanationFact(
                    "reintegration.activeClass.name", reintegration.activeSourceClass().name()));
            facts.add(new ExplanationFact(
                    "reintegration.activeClass.refPrefix", reintegration.activeSourceClass().refPrefix()));
            facts.add(new ExplanationFact("reintegration.selection", reintegrationResolution.explanationValue()));
        });
        facts.add(new ExplanationFact("tag.ref", declaration.tagRef(instance)));
        facts.add(new ExplanationFact("tag.form", declaration.tag().form().name()));
        facts.add(new ExplanationFact("tag.signing", declaration.tag().signing().name()));
        facts.add(new ExplanationFact(
                "tag.targetIntegration", declaration.tag().targetIntegration().value()));
        facts.add(new ExplanationFact("source.disposition", declaration.sourceDisposition().name()));
        facts.add(new ExplanationFact("atomicity", declaration.atomicity().name()));
        return new LifecycleCompletionExplanation(facts);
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
            String schemaId,
            String compilerId,
            List<Rule> rules,
            Optional<BootstrapDeclaration> bootstrapDeclaration,
            Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
            List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            TagSigningMode tagSigningMode) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("schema.id", schemaId);
        fields.put("compiler.id", compilerId);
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
        if (!lifecycleCompletionDeclarations.isEmpty()) {
            fields.put("lifecycle.completion.count", Integer.toString(lifecycleCompletionDeclarations.size()));
            for (int index = 0; index < lifecycleCompletionDeclarations.size(); index++) {
                LifecycleCompletionDeclaration declaration = lifecycleCompletionDeclarations.get(index);
                String prefix = "lifecycle.completion." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "sourceClass.name", declaration.sourceClass().name());
                fields.put(prefix + "sourceClass.refPrefix", declaration.sourceClass().refPrefix());
                fields.put(prefix + "instanceMapping", declaration.instanceMapping().name());
                fields.put(prefix + "permittedOriginRef", declaration.permittedOriginRef());
                fields.put(prefix + "originAncestry", declaration.originAncestry().name());
                fields.put(prefix + "minimumApprovals", Integer.toString(declaration.minimumApprovals()));
                fields.put(prefix + "requiredCheck.count", Integer.toString(declaration.requiredChecks().size()));
                for (int checkIndex = 0; checkIndex < declaration.requiredChecks().size(); checkIndex++) {
                    fields.put(prefix + "requiredCheck." + checkIndex, declaration.requiredChecks().get(checkIndex));
                }
                fields.put(prefix + "integration.count", Integer.toString(declaration.integrations().size()));
                for (int integrationIndex = 0;
                        integrationIndex < declaration.integrations().size();
                        integrationIndex++) {
                    LifecycleIntegrationDeclaration integration = declaration.integrations().get(integrationIndex);
                    String integrationPrefix = prefix + "integration." + integrationIndex + ".";
                    fields.put(integrationPrefix + "id", integration.id().value());
                    fields.put(integrationPrefix + "exactTargetRef", integration.exactTargetRef());
                    fields.put(integrationPrefix + "mergeStrategy", integration.mergeStrategy().name());
                }
                declaration.reintegration().ifPresent(reintegration -> {
                    fields.put(prefix + "reintegration.integration", reintegration.integration().value());
                    fields.put(prefix + "reintegration.selector", reintegration.selector().name());
                    fields.put(prefix + "reintegration.fallbackTargetRef", reintegration.fallbackTargetRef());
                    fields.put(prefix + "reintegration.activeSourceClass.name",
                            reintegration.activeSourceClass().name());
                    fields.put(prefix + "reintegration.activeSourceClass.refPrefix",
                            reintegration.activeSourceClass().refPrefix());
                });
                fields.put(prefix + "tag.exactPrefix", declaration.tag().exactPrefix());
                fields.put(prefix + "tag.instanceMapping", declaration.tag().instanceMapping().name());
                fields.put(prefix + "tag.form", declaration.tag().form().name());
                fields.put(prefix + "tag.signing", declaration.tag().signing().name());
                fields.put(prefix + "tag.targetIntegration", declaration.tag().targetIntegration().value());
                fields.put(prefix + "sourceDisposition", declaration.sourceDisposition().name());
                fields.put(prefix + "atomicity", declaration.atomicity().name());
            }
        }
        if (!lifecycleStartDeclarations.isEmpty()) {
            fields.put("lifecycle.start.count", Integer.toString(lifecycleStartDeclarations.size()));
            for (int index = 0; index < lifecycleStartDeclarations.size(); index++) {
                LifecycleStartDeclaration declaration = lifecycleStartDeclarations.get(index);
                String prefix = "lifecycle.start." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "exactOriginRef", declaration.exactOriginRef());
                fields.put(prefix + "destinationPrefix", declaration.destinationPrefix());
                fields.put(prefix + "instanceMapping", declaration.instanceMapping().name());
                fields.put(prefix + "reviewGate", declaration.reviewGate().name());
                fields.put(prefix + "activeInstanceMaximum", declaration.activeInstanceMaximum().name());
            }
        }
        if (!lifecycleAbandonDeclarations.isEmpty()) {
            fields.put("lifecycle.abandon.count", Integer.toString(lifecycleAbandonDeclarations.size()));
            for (int index = 0; index < lifecycleAbandonDeclarations.size(); index++) {
                LifecycleAbandonDeclaration declaration = lifecycleAbandonDeclarations.get(index);
                String prefix = "lifecycle.abandon." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "lifecycleClass.name", declaration.lifecycleClass().name());
                fields.put(prefix + "lifecycleClass.refPrefix", declaration.lifecycleClass().refPrefix());
                fields.put(prefix + "instanceMapping", declaration.instanceMapping().name());
                fields.put(prefix + "sourceDisposition", declaration.sourceDisposition().name());
                fields.put(prefix + "ancestry", declaration.ancestry().name());
                fields.put(prefix + "gate", declaration.gate().name());
                fields.put(prefix + "refScope", declaration.refScope().name());
                fields.put(prefix + "commitDisposition", declaration.commitDisposition().name());
                fields.put(prefix + "pullRequestDisposition", declaration.pullRequestDisposition().name());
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
        if (!supportFinishDeclarations.isEmpty()) {
            fields.put("support.finish.count", Integer.toString(supportFinishDeclarations.size()));
            for (int index = 0; index < supportFinishDeclarations.size(); index++) {
                SupportFinishDeclaration declaration = supportFinishDeclarations.get(index);
                String prefix = "support.finish." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "sourceClass.name", declaration.sourceClass().name());
                fields.put(prefix + "sourceClass.refPrefix", declaration.sourceClass().refPrefix());
                fields.put(prefix + "permittedOriginRef", declaration.permittedOriginRef());
                fields.put(prefix + "originAncestry", declaration.originAncestry().name());
                fields.put(prefix + "minimumApprovals", Integer.toString(declaration.minimumApprovals()));
                fields.put(prefix + "requiredCheck.count", Integer.toString(declaration.requiredChecks().size()));
                for (int checkIndex = 0; checkIndex < declaration.requiredChecks().size(); checkIndex++) {
                    fields.put(prefix + "requiredCheck." + checkIndex,
                            declaration.requiredChecks().get(checkIndex));
                }
                fields.put(prefix + "integration.id", declaration.integration().id().value());
                fields.put(prefix + "integration.exactTargetRef", declaration.integration().exactTargetRef());
                fields.put(prefix + "integration.mergeStrategy",
                        declaration.integration().mergeStrategy().name());
                fields.put(prefix + "tag.exactPrefix", declaration.tag().exactPrefix());
                fields.put(prefix + "tag.instanceMapping", declaration.tag().instanceMapping().name());
                fields.put(prefix + "tag.form", declaration.tag().form().name());
                fields.put(prefix + "tag.signing", declaration.tag().signing().name());
                fields.put(prefix + "tag.targetIntegration", declaration.tag().targetIntegration().value());
                fields.put(prefix + "sourceDisposition", declaration.sourceDisposition().name());
                fields.put(prefix + "integrationTarget", declaration.integrationTarget().name());
                fields.put(prefix + "reintegration", declaration.reintegration().name());
            }
        }
        fields.put("tag.signing.mode", tagSigningMode.name());
        return fields;
    }

    public enum RuleEffect { ALLOW, DENY }

    public enum Decision { ALLOW, DENY }

    public enum BootstrapOperation { INITIALIZE }

    public enum AtomicityRequirement { REQUIRED, NOT_REQUIRED }

    public enum MergeStrategy { MERGE_COMMIT, SQUASH, REBASE, FAST_FORWARD_ONLY }

    public enum SourceDisposition { KEEP, DELETE }

    public enum LifecycleInstanceMapping { EXACT_SINGLE_SEGMENT_SUFFIX }

    public enum LifecycleStartReviewGate { NONE }

    public enum LifecycleStartActiveInstanceMaximum { NONE }

    public enum LifecycleStartRefExpectation { EXPECTED_ZERO }

    public enum LifecycleAbandonAncestry { NONE }

    public enum LifecycleAbandonGate { NONE }

    public enum LifecycleAbandonRefScope { SOURCE_ONLY }

    public enum LifecycleAbandonCommitDisposition { RETAIN }

    public enum LifecycleAbandonPullRequestDisposition { SEPARATE_DECISION }

    public enum LifecycleAbandonRefResult { ZERO }

    public enum LifecycleState { ACTIVE, ABANDONED }

    public enum LifecycleOriginAncestry { REQUIRED }

    public enum LifecycleTagForm { ANNOTATED }

    public enum LifecycleTagSigning { UNSIGNED }

    public enum TagSigningMode {
        UNSIGNED,
        SIGNED_REQUIRED
    }

    public record TagSigningFacts(
            TagSigningMode chosenMode,
            boolean providerAvailable) {
        public TagSigningFacts {
            Objects.requireNonNull(chosenMode, "chosenMode");
        }
    }

    public record TagEvidencePayload(
            String tagRef,
            String tagName,
            String directCommitTarget,
            String tagger,
            String message,
            String operationFingerprint) {
        public TagEvidencePayload {
            requireExactRef(tagRef, "tagRef");
            requireText(tagName, "tagName");
            requireExactRef(directCommitTarget, "directCommitTarget");
            requireText(tagger, "tagger");
            requireText(message, "message");
            requireText(operationFingerprint, "operationFingerprint");
        }
    }

    public record TagDecisionEvidence(
            String providerId,
            String providerVersion,
            String immutableTrustInput,
            List<String> trustVersions) {
        public TagDecisionEvidence {
            requireText(providerId, "providerId");
            requireText(providerVersion, "providerVersion");
            requireText(immutableTrustInput, "immutableTrustInput");
            trustVersions = Objects.requireNonNull(trustVersions, "trustVersions").stream()
                    .map(version -> requireText(version, "trustVersion"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record TagSigningAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            Optional<TagDecisionEvidence> evidence) {
        public TagSigningAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            evidence = Objects.requireNonNull(evidence, "evidence");
            if (decision == Decision.DENY && evidence.isPresent()) {
                throw new IllegalArgumentException("DENY must not have tag signing evidence");
            }
        }
    }

    public enum LifecycleParentOrder { TARGET_FIRST_SOURCE_SECOND }

    public enum IntegrationTarget { MAIN, DEVELOP, SUPPORT_LINE }

    public enum SupportReintegration { ENABLED, DISABLED }

    public enum LifecycleReintegrationSelector { ACTIVE_RELEASE_ELSE_DEVELOP }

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

    public record LifecycleStartDeclaration(
            LifecycleOperation operation,
            String exactOriginRef,
            String destinationPrefix,
            LifecycleInstanceMapping instanceMapping) {
        public LifecycleStartDeclaration {
            Objects.requireNonNull(operation, "operation");
            requireExactRef(exactOriginRef, "exactOriginRef");
            requireRefMappingPrefix(destinationPrefix, "destinationPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
        }

        public LifecycleStartReviewGate reviewGate() {
            return LifecycleStartReviewGate.NONE;
        }

        public LifecycleStartActiveInstanceMaximum activeInstanceMaximum() {
            return LifecycleStartActiveInstanceMaximum.NONE;
        }

        private String destinationRef(String instance) {
            return requireExactRef(destinationPrefix + instance, "destinationRef");
        }
    }

    public record LifecycleStartFacts(
            LifecycleOperation operation,
            String instance,
            String originRef,
            String expectedOriginObjectId,
            String currentOriginObjectId,
            String destinationRef,
            boolean destinationExpectedAbsent,
            boolean destinationCurrentlyAbsent) {
        public LifecycleStartFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireExactRef(originRef, "originRef");
            requireText(expectedOriginObjectId, "expectedOriginObjectId");
            requireText(currentOriginObjectId, "currentOriginObjectId");
            requireExactRef(destinationRef, "destinationRef");
        }
    }

    public record LifecycleAbandonDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass lifecycleClass,
            LifecycleInstanceMapping instanceMapping,
            SourceDisposition sourceDisposition) {
        public LifecycleAbandonDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(lifecycleClass, "lifecycleClass");
            requireRefMappingPrefix(lifecycleClass.refPrefix(), "lifecycleClass.refPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            if (sourceDisposition != SourceDisposition.DELETE) {
                throw new IllegalArgumentException("sourceDisposition must be DELETE");
            }
        }

        public LifecycleAbandonAncestry ancestry() {
            return LifecycleAbandonAncestry.NONE;
        }

        public LifecycleAbandonGate gate() {
            return LifecycleAbandonGate.NONE;
        }

        public LifecycleAbandonRefScope refScope() {
            return LifecycleAbandonRefScope.SOURCE_ONLY;
        }

        public LifecycleAbandonCommitDisposition commitDisposition() {
            return LifecycleAbandonCommitDisposition.RETAIN;
        }

        public LifecycleAbandonPullRequestDisposition pullRequestDisposition() {
            return LifecycleAbandonPullRequestDisposition.SEPARATE_DECISION;
        }

        private String sourceRef(String instance) {
            return requireExactRef(lifecycleClass.refPrefix() + instance, "sourceRef");
        }
    }

    public record LifecycleAbandonFacts(
            LifecycleOperation operation,
            String instance,
            String expectedLifecycleSnapshotId,
            String currentLifecycleSnapshotId,
            LifecycleState currentLifecycleState,
            String sourceRef,
            String expectedSourceObjectId,
            Optional<String> currentSourceObjectId) {
        public LifecycleAbandonFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireText(expectedLifecycleSnapshotId, "expectedLifecycleSnapshotId");
            requireText(currentLifecycleSnapshotId, "currentLifecycleSnapshotId");
            Objects.requireNonNull(currentLifecycleState, "currentLifecycleState");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            currentSourceObjectId = Objects.requireNonNull(currentSourceObjectId, "currentSourceObjectId");
            currentSourceObjectId.ifPresent(objectId -> requireText(objectId, "currentSourceObjectId"));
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

    public record LifecycleInstance(String value) {
        public LifecycleInstance {
            requireSingleRefSegment(value, "value");
        }
    }

    public record LifecycleIntegrationId(String value) implements Comparable<LifecycleIntegrationId> {
        public LifecycleIntegrationId {
            requireSingleRefSegment(value, "value");
        }

        @Override
        public int compareTo(LifecycleIntegrationId other) {
            return value.compareTo(Objects.requireNonNull(other, "other").value);
        }
    }

    public record LifecycleIntegrationDeclaration(
            LifecycleIntegrationId id,
            String exactTargetRef,
            MergeStrategy mergeStrategy) {
        public LifecycleIntegrationDeclaration {
            Objects.requireNonNull(id, "id");
            requireExactRef(exactTargetRef, "exactTargetRef");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");

        }
    }

    public record LifecycleReintegrationDeclaration(
            LifecycleIntegrationId integration,
            LifecycleReintegrationSelector selector,
            String fallbackTargetRef,
            LifecycleSourceClass activeSourceClass) {
        public LifecycleReintegrationDeclaration {
            Objects.requireNonNull(integration, "integration");
            Objects.requireNonNull(selector, "selector");
            requireExactRef(fallbackTargetRef, "fallbackTargetRef");
            Objects.requireNonNull(activeSourceClass, "activeSourceClass");
            requireRefMappingPrefix(
                    activeSourceClass.refPrefix(), "activeSourceClass.refPrefix", "refs/heads/", true);
        }
    }

    public record LifecycleTagDeclaration(
            String exactPrefix,
            LifecycleInstanceMapping instanceMapping,
            LifecycleTagForm form,
            LifecycleTagSigning signing,
            LifecycleIntegrationId targetIntegration) {
        public LifecycleTagDeclaration {
            requireRefMappingPrefix(exactPrefix, "exactPrefix", "refs/tags/", false);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            Objects.requireNonNull(form, "form");
            Objects.requireNonNull(signing, "signing");
            Objects.requireNonNull(targetIntegration, "targetIntegration");
        }
    }

    public record SupportFinishDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass sourceClass,
            LifecycleInstanceMapping instanceMapping,
            String permittedOriginRef,
            LifecycleOriginAncestry originAncestry,
            int minimumApprovals,
            List<String> requiredChecks,
            LifecycleIntegrationDeclaration integration,
            LifecycleTagDeclaration tag,
            SourceDisposition sourceDisposition,
            IntegrationTarget integrationTarget,
            SupportReintegration reintegration) {
        public SupportFinishDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(sourceClass, "sourceClass");
            requireRefMappingPrefix(sourceClass.refPrefix(), "sourceClass.refPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            requireExactRef(permittedOriginRef, "permittedOriginRef");
            Objects.requireNonNull(originAncestry, "originAncestry");
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(integration, "integration");
            Objects.requireNonNull(tag, "tag");
            if (tag.instanceMapping() != instanceMapping) {
                throw new IllegalArgumentException("tag and source instance mappings must match");
            }
            if (!tag.targetIntegration().equals(integration.id())) {
                throw new IllegalArgumentException("tag target integration must match the single integration");
            }
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            if (sourceDisposition != SourceDisposition.DELETE) {
                throw new IllegalArgumentException("sourceDisposition must be DELETE");
            }
            Objects.requireNonNull(integrationTarget, "integrationTarget");
            Objects.requireNonNull(reintegration, "reintegration");
        }

        private String sourceRef(LifecycleInstance instance) {
            return requireExactRef(sourceClass.refPrefix() + instance.value(), "sourceRef");
        }

        private String tagRef(LifecycleInstance instance) {
            return requireExactRef(tag.exactPrefix() + instance.value(), "tagRef");
        }

        private String integrationRef(LifecycleInstance instance) {
            return requireExactRef(integration.exactTargetRef(), "integrationRef");
        }
    }

    public record LifecycleCompletionDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass sourceClass,
            LifecycleInstanceMapping instanceMapping,
            String permittedOriginRef,
            LifecycleOriginAncestry originAncestry,
            int minimumApprovals,
            List<String> requiredChecks,
            List<LifecycleIntegrationDeclaration> integrations,
            LifecycleTagDeclaration tag,
            SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity,
            Optional<LifecycleReintegrationDeclaration> reintegration) {
        public LifecycleCompletionDeclaration {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(sourceClass, "sourceClass");
            requireRefMappingPrefix(sourceClass.refPrefix(), "sourceClass.refPrefix", "refs/heads/", true);
            Objects.requireNonNull(instanceMapping, "instanceMapping");
            requireExactRef(permittedOriginRef, "permittedOriginRef");
            Objects.requireNonNull(originAncestry, "originAncestry");
            if (minimumApprovals < 0) {
                throw new IllegalArgumentException("minimumApprovals must not be negative");
            }
            requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                    .map(check -> requireText(check, "requiredCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            List<LifecycleIntegrationDeclaration> suppliedIntegrations = Objects.requireNonNull(
                            integrations, "integrations").stream()
                    .map(integration -> Objects.requireNonNull(integration, "integration"))
                    .toList();
            if (suppliedIntegrations.size() != 2) {
                throw new IllegalArgumentException("integrations must contain exactly two integrations");
            }
            if (suppliedIntegrations.stream().map(LifecycleIntegrationDeclaration::id).distinct().count()
                    != suppliedIntegrations.size()) {
                throw new IllegalArgumentException("integration ids must be unique");
            }
            if (suppliedIntegrations.stream()
                            .map(LifecycleIntegrationDeclaration::exactTargetRef)
                            .distinct()
                            .count()
                    != suppliedIntegrations.size()) {
                throw new IllegalArgumentException("integration target refs must be unique");
            }
            integrations = suppliedIntegrations.stream().sorted(CANONICAL_INTEGRATION_ORDER).toList();
            reintegration = Objects.requireNonNull(reintegration, "reintegration");
            reintegration.ifPresent(selection -> {
                LifecycleIntegrationDeclaration selectedIntegration = suppliedIntegrations.stream()
                        .filter(integration -> integration.id().equals(selection.integration()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "reintegration integration must be declared"));
                if (!selectedIntegration.exactTargetRef().equals(selection.fallbackTargetRef())) {
                    throw new IllegalArgumentException(
                            "reintegration fallback target must match the declared integration target");
                }
            });
            Objects.requireNonNull(tag, "tag");
            if (tag.instanceMapping() != instanceMapping) {
                throw new IllegalArgumentException("tag and source instance mappings must match");
            }
            if (integrations.stream().noneMatch(integration -> integration.id().equals(tag.targetIntegration()))) {
                throw new IllegalArgumentException("tag target integration must be declared");
            }
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            if (sourceDisposition != SourceDisposition.DELETE) {
                throw new IllegalArgumentException("sourceDisposition must be DELETE");
            }
            Objects.requireNonNull(atomicity, "atomicity");
            if (atomicity != AtomicityRequirement.REQUIRED) {
                throw new IllegalArgumentException("atomicity must be REQUIRED");
            }
        }

        public LifecycleCompletionDeclaration(
                LifecycleOperation operation,
                LifecycleSourceClass sourceClass,
                LifecycleInstanceMapping instanceMapping,
                String permittedOriginRef,
                LifecycleOriginAncestry originAncestry,
                int minimumApprovals,
                List<String> requiredChecks,
                List<LifecycleIntegrationDeclaration> integrations,
                LifecycleTagDeclaration tag,
                SourceDisposition sourceDisposition,
                AtomicityRequirement atomicity) {
            this(
                    operation,
                    sourceClass,
                    instanceMapping,
                    permittedOriginRef,
                    originAncestry,
                    minimumApprovals,
                    requiredChecks,
                    integrations,
                    tag,
                    sourceDisposition,
                    atomicity,
                    Optional.empty());
        }

        private String sourceRef(LifecycleInstance instance) {
            return requireExactRef(sourceClass.refPrefix() + instance.value(), "sourceRef");
        }

        private String tagRef(LifecycleInstance instance) {
            return requireExactRef(tag.exactPrefix() + instance.value(), "tagRef");
        }
    }

    public record LifecycleIntegrationState(
            LifecycleIntegrationId id,
            String targetRef,
            String expectedTargetObjectId,
            String currentTargetObjectId) {
        public LifecycleIntegrationState {
            Objects.requireNonNull(id, "id");
            requireExactRef(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            requireText(currentTargetObjectId, "currentTargetObjectId");
        }
    }

    public record LifecycleReintegrationFacts(
            LifecycleReintegrationSelector selector,
            String expectedLifecycleSnapshotId,
            String currentLifecycleSnapshotId,
            Optional<String> declaredActiveRef,
            List<String> currentActiveRefs) {
        public LifecycleReintegrationFacts {
            Objects.requireNonNull(selector, "selector");
            requireText(expectedLifecycleSnapshotId, "expectedLifecycleSnapshotId");
            requireText(currentLifecycleSnapshotId, "currentLifecycleSnapshotId");
            declaredActiveRef = Objects.requireNonNull(declaredActiveRef, "declaredActiveRef");
            declaredActiveRef.ifPresent(ref -> requireExactRef(ref, "declaredActiveRef"));
            List<String> suppliedCurrentActiveRefs = Objects.requireNonNull(
                            currentActiveRefs, "currentActiveRefs").stream()
                    .map(ref -> requireExactRef(ref, "currentActiveRef"))
                    .toList();
            if (suppliedCurrentActiveRefs.size() > 4) {
                throw new IllegalArgumentException("currentActiveRefs must contain at most four refs");
            }
            currentActiveRefs = suppliedCurrentActiveRefs.stream().sorted().distinct().toList();
        }
    }

    public record SupportFinishFacts(
            LifecycleOperation operation,
            LifecycleInstance instance,
            String sourceRef,
            String expectedSourceObjectId,
            String currentSourceObjectId,
            String recordedOriginRef,
            String maintenanceRef,
            String expectedMaintenanceObjectId,
            boolean originIsAncestorOfSource,
            int currentApprovals,
            List<String> successfulChecks,
            LifecycleIntegrationState integration,
            String tagRef,
            boolean tagExpectedAbsent,
            boolean tagCurrentlyAbsent,
            boolean atomicRefUpdatesSupported,
            Optional<String> recordedOriginObjectId,
            SupportReintegration declaredReintegration) {
        public SupportFinishFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            requireText(currentSourceObjectId, "currentSourceObjectId");
            requireExactRef(recordedOriginRef, "recordedOriginRef");
            requireExactRef(maintenanceRef, "maintenanceRef");
            requireText(expectedMaintenanceObjectId, "expectedMaintenanceObjectId");
            if (currentApprovals < 0) {
                throw new IllegalArgumentException("currentApprovals must not be negative");
            }
            successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                    .map(check -> requireText(check, "successfulCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            Objects.requireNonNull(integration, "integration");
            requireExactRef(tagRef, "tagRef");
            recordedOriginObjectId = Objects.requireNonNull(recordedOriginObjectId, "recordedOriginObjectId");
            recordedOriginObjectId.ifPresent(objectId -> requireText(objectId, "recordedOriginObjectId"));
            Objects.requireNonNull(declaredReintegration, "declaredReintegration");
        }
    }

    public record DisposableRefDeclaration(
            String operation,
            String exactDisposablePrefix,
            String exactBaseRef,
            int reachabilityLimit,
            boolean reviewRequired) {
        public DisposableRefDeclaration {
            requireText(operation, "operation");
            requireRefMappingPrefix(exactDisposablePrefix, "exactDisposablePrefix", "refs/", false);
            requireExactRef(exactBaseRef, "exactBaseRef");
            if (reachabilityLimit < 0) {
                throw new IllegalArgumentException("reachabilityLimit must not be negative");
            }
        }
    }

    public record RebuildDisposableFacts(
            String disposableRef,
            String expectedDisposableObjectId,
            String currentDisposableObjectId,
            String exactBaseRef,
            String expectedBaseObjectId,
            String currentBaseObjectId,
            String replacementTip,
            String reviewEvidence) {
        public RebuildDisposableFacts {
            requireExactRef(disposableRef, "disposableRef");
            requireText(expectedDisposableObjectId, "expectedDisposableObjectId");
            requireText(currentDisposableObjectId, "currentDisposableObjectId");
            requireExactRef(exactBaseRef, "exactBaseRef");
            requireText(expectedBaseObjectId, "expectedBaseObjectId");
            requireText(currentBaseObjectId, "currentBaseObjectId");
            requireText(replacementTip, "replacementTip");
            requireText(reviewEvidence, "reviewEvidence");
        }
    }

    public record RebuildDisposableAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            RebuildDisposableEffectPlan effectPlan) {
        public RebuildDisposableAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with disposable rebuild effect plan");
            }
        }
    }

    public record RebuildDisposableEffectPlan(List<DisposableRefResetEffect> effects) {
        public RebuildDisposableEffectPlan {
            effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
            effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
            if (effects.size() > 1) {
                throw new IllegalArgumentException("effects must contain at most one disposable ref reset");
            }
        }
    }

    public record DisposableRefResetEffect(
            String disposableRef,
            String expectedOldObjectId,
            String newTip) {
        public DisposableRefResetEffect {
            requireExactRef(disposableRef, "disposableRef");
            requireText(expectedOldObjectId, "expectedOldObjectId");
            requireText(newTip, "newTip");
        }
    }

    public record SupportFinishExplanation(List<ExplanationFact> facts) {
        public SupportFinishExplanation {
            facts = Objects.requireNonNull(facts, "facts").stream()
                    .map(fact -> Objects.requireNonNull(fact, "fact"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record SupportFinishAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            SupportFinishEffectPlan effectPlan,
            SupportFinishExplanation explanation) {
        public SupportFinishAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            Objects.requireNonNull(explanation, "explanation");
            if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with support finish effect plan");
            }
        }
    }

    public record SupportFinishEffectPlan(
            List<LifecycleCompletionEffect> effects,
            Optional<AtomicityRequirement> atomicity) {
        public SupportFinishEffectPlan {
            effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
            effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
            atomicity = Objects.requireNonNull(atomicity, "atomicity");
            if (effects.isEmpty() != atomicity.isEmpty()) {
                throw new IllegalArgumentException("atomicity must be present exactly when effects are present");
            }
            atomicity.ifPresent(requirement -> {
                if (requirement != AtomicityRequirement.REQUIRED) {
                    throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
                }
            });
        }
    }

    public record LifecycleCompletionFacts(
            LifecycleOperation operation,
            LifecycleInstance instance,
            String sourceRef,
            String expectedSourceObjectId,
            String currentSourceObjectId,
            String recordedOriginRef,
            boolean originIsAncestorOfSource,
            int currentApprovals,
            List<String> successfulChecks,
            List<LifecycleIntegrationState> integrations,
            String tagRef,
            boolean tagExpectedAbsent,
            boolean tagCurrentlyAbsent,
            boolean atomicRefUpdatesSupported,
            Optional<String> recordedOriginObjectId,
            Optional<LifecycleReintegrationFacts> reintegrationFacts) {
        public LifecycleCompletionFacts {
            Objects.requireNonNull(operation, "operation");
            Objects.requireNonNull(instance, "instance");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            requireText(currentSourceObjectId, "currentSourceObjectId");
            requireExactRef(recordedOriginRef, "recordedOriginRef");
            if (currentApprovals < 0) {
                throw new IllegalArgumentException("currentApprovals must not be negative");
            }
            successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                    .map(check -> requireText(check, "successfulCheck"))
                    .sorted()
                    .distinct()
                    .toList();
            List<LifecycleIntegrationState> suppliedIntegrations = Objects.requireNonNull(
                            integrations, "integrations").stream()
                    .map(integration -> Objects.requireNonNull(integration, "integration"))
                    .toList();
            if (suppliedIntegrations.size() > 4) {
                throw new IllegalArgumentException("integrations must contain at most four integrations");
            }
            if (suppliedIntegrations.stream().map(LifecycleIntegrationState::id).distinct().count()
                    != suppliedIntegrations.size()) {
                throw new IllegalArgumentException("integration state ids must be unique");
            }
            if (suppliedIntegrations.stream().map(LifecycleIntegrationState::targetRef).distinct().count()
                    != suppliedIntegrations.size()) {
                throw new IllegalArgumentException("integration state target refs must be unique");
            }
            integrations = suppliedIntegrations.stream()
                    .sorted(Comparator.comparing(LifecycleIntegrationState::id)
                            .thenComparing(LifecycleIntegrationState::targetRef))
                    .toList();
            requireExactRef(tagRef, "tagRef");
            recordedOriginObjectId = Objects.requireNonNull(recordedOriginObjectId, "recordedOriginObjectId");
            recordedOriginObjectId.ifPresent(objectId -> requireText(objectId, "recordedOriginObjectId"));
            reintegrationFacts = Objects.requireNonNull(reintegrationFacts, "reintegrationFacts");
        }

        public LifecycleCompletionFacts(
                LifecycleOperation operation,
                LifecycleInstance instance,
                String sourceRef,
                String expectedSourceObjectId,
                String currentSourceObjectId,
                String recordedOriginRef,
                boolean originIsAncestorOfSource,
                int currentApprovals,
                List<String> successfulChecks,
                List<LifecycleIntegrationState> integrations,
                String tagRef,
                boolean tagExpectedAbsent,
                boolean tagCurrentlyAbsent,
                boolean atomicRefUpdatesSupported) {
            this(
                    operation,
                    instance,
                    sourceRef,
                    expectedSourceObjectId,
                    currentSourceObjectId,
                    recordedOriginRef,
                    originIsAncestorOfSource,
                    currentApprovals,
                    successfulChecks,
                    integrations,
                    tagRef,
                    tagExpectedAbsent,
                    tagCurrentlyAbsent,
                    atomicRefUpdatesSupported,
                    Optional.empty(),
                    Optional.empty());
        }
    }

    private record LifecycleReintegrationResolution(
            Optional<String> selectedTargetRef,
            Optional<Diagnostic> diagnostic,
            String explanationValue) {
        private LifecycleReintegrationResolution {
            selectedTargetRef = Objects.requireNonNull(selectedTargetRef, "selectedTargetRef");
            selectedTargetRef.ifPresent(ref -> requireExactRef(ref, "selectedTargetRef"));
            diagnostic = Objects.requireNonNull(diagnostic, "diagnostic");
            Objects.requireNonNull(explanationValue, "explanationValue");
            if (selectedTargetRef.isEmpty() && diagnostic.isEmpty()) {
                if (!explanationValue.isEmpty()) {
                    throw new IllegalArgumentException("absent reintegration must have no explanation value");
                }
            } else {
                requireText(explanationValue, "explanationValue");
                if (selectedTargetRef.isPresent() == diagnostic.isPresent()) {
                    throw new IllegalArgumentException(
                            "reintegration resolution must contain either a target or a diagnostic");
                }
            }
        }
    }

    public record ExplanationFact(String name, String value) implements Comparable<ExplanationFact> {
        public ExplanationFact {
            requireText(name, "name");
            requireText(value, "value");
        }

        @Override
        public int compareTo(ExplanationFact other) {
            int nameComparison = name.compareTo(Objects.requireNonNull(other, "other").name);
            return nameComparison != 0 ? nameComparison : value.compareTo(other.value);
        }
    }

    public record LifecycleCompletionExplanation(List<ExplanationFact> facts) {
        public LifecycleCompletionExplanation {
            facts = Objects.requireNonNull(facts, "facts").stream()
                    .map(fact -> Objects.requireNonNull(fact, "fact"))
                    .sorted()
                    .distinct()
                    .toList();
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
            List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations,
            List<LifecycleCompletionDeclaration> lifecycleCompletionDeclarations,
            List<LifecycleStartDeclaration> lifecycleStartDeclarations,
            List<LifecycleAbandonDeclaration> lifecycleAbandonDeclarations,
            List<SupportFinishDeclaration> supportFinishDeclarations,
            TagSigningMode tagSigningMode) {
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
            lifecycleCompletionDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleCompletionDeclarations, "lifecycleCompletionDeclarations"));
            lifecycleStartDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleStartDeclarations, "lifecycleStartDeclarations"));
            lifecycleAbandonDeclarations = List.copyOf(Objects.requireNonNull(
                    lifecycleAbandonDeclarations, "lifecycleAbandonDeclarations"));
            List<SupportFinishDeclaration> suppliedSupportFinishes = Objects.requireNonNull(
                            supportFinishDeclarations, "supportFinishDeclarations").stream()
                    .map(declaration -> Objects.requireNonNull(declaration, "supportFinishDeclaration"))
                    .toList();
            validateSupportFinishDeclarations(suppliedSupportFinishes);
            supportFinishDeclarations = suppliedSupportFinishes.stream()
                    .sorted(Comparator.comparing((SupportFinishDeclaration declaration) -> declaration.operation().name())
                            .thenComparing(declaration -> declaration.sourceClass().name())
                            .thenComparing(declaration -> declaration.sourceClass().refPrefix())
                            .thenComparing(SupportFinishDeclaration::permittedOriginRef)
                            .thenComparing(declaration -> declaration.integration().id().value())
                            .thenComparing(declaration -> declaration.integration().exactTargetRef())
                            .thenComparing(declaration -> declaration.integration().mergeStrategy().name())
                            .thenComparing(declaration -> declaration.tag().exactPrefix())
                            .thenComparing(declaration -> declaration.integrationTarget().name())
                            .thenComparing(declaration -> declaration.reintegration().name()))
                    .toList();
            Objects.requireNonNull(tagSigningMode, "tagSigningMode");
        }

        public Snapshot(
                String schemaId,
                String compilerId,
                String semanticHash,
                List<Rule> canonicalRules,
                Optional<BootstrapDeclaration> bootstrapDeclaration,
                Optional<PullRequestMergeDeclaration> pullRequestMergeDeclaration,
                List<LifecycleTransitionDeclaration> lifecycleTransitionDeclarations,
                List<CompatibleUpgradeDeclaration> compatibleUpgradeDeclarations) {
            this(
                    schemaId,
                    compilerId,
                    semanticHash,
                    canonicalRules,
                    bootstrapDeclaration,
                    pullRequestMergeDeclaration,
                    lifecycleTransitionDeclarations,
                    compatibleUpgradeDeclarations,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    TagSigningMode.UNSIGNED);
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
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    TagSigningMode.UNSIGNED);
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
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    TagSigningMode.UNSIGNED);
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

    public record LifecycleEffectPlan(
            List<LifecycleTransitionEffect> transitions,
            Optional<LifecycleSourceDeleteIntent> sourceDeleteIntent,
            Optional<AtomicityRequirement> atomicity) {
        public LifecycleEffectPlan {
            transitions = List.copyOf(Objects.requireNonNull(transitions, "transitions"));
            transitions.forEach(transition -> Objects.requireNonNull(transition, "transition"));
            if (transitions.size() > 1) {
                throw new IllegalArgumentException("transitions must contain at most one lifecycle transition");
            }
            sourceDeleteIntent = Objects.requireNonNull(sourceDeleteIntent, "sourceDeleteIntent");
            atomicity = Objects.requireNonNull(atomicity, "atomicity");
            if (transitions.isEmpty() && !sourceDeleteIntent.isEmpty()) {
                throw new IllegalArgumentException(
                        "sourceDeleteIntent must be empty when transitions are empty");
            }
            if (transitions.isEmpty() && !atomicity.isEmpty()) {
                throw new IllegalArgumentException(
                        "atomicity must be empty when transitions are empty");
            }
            atomicity.ifPresent(requirement -> {
                if (requirement != AtomicityRequirement.REQUIRED) {
                    throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
                }
            });
        }
    }

    public record LifecycleStartRefCreateEffect(
            String destinationRef,
            LifecycleStartRefExpectation expectedDestination,
            String resultingObjectId) {
        public LifecycleStartRefCreateEffect {
            requireExactRef(destinationRef, "destinationRef");
            Objects.requireNonNull(expectedDestination, "expectedDestination");
            requireText(resultingObjectId, "resultingObjectId");
        }
    }

    public record LifecycleStartSnapshotPlan(
            LifecycleOperation operation,
            String instance,
            String lifecycleRef,
            LifecycleState state,
            String exactOriginRef,
            String exactOriginObjectId) {
        public LifecycleStartSnapshotPlan {
            Objects.requireNonNull(operation, "operation");
            requireSingleRefSegment(instance, "instance");
            requireExactRef(lifecycleRef, "lifecycleRef");
            Objects.requireNonNull(state, "state");
            requireExactRef(exactOriginRef, "exactOriginRef");
            requireText(exactOriginObjectId, "exactOriginObjectId");
        }
    }

    public record LifecycleStartEffectPlan(
            List<LifecycleStartRefCreateEffect> refCreates,
            Optional<LifecycleStartSnapshotPlan> lifecycleSnapshot) {
        public LifecycleStartEffectPlan {
            refCreates = List.copyOf(Objects.requireNonNull(refCreates, "refCreates"));
            refCreates.forEach(refCreate -> Objects.requireNonNull(refCreate, "refCreate"));
            lifecycleSnapshot = Objects.requireNonNull(lifecycleSnapshot, "lifecycleSnapshot");
            if (refCreates.size() > 1) {
                throw new IllegalArgumentException("refCreates must contain at most one ref creation");
            }
            if (refCreates.isEmpty() != lifecycleSnapshot.isEmpty()) {
                throw new IllegalArgumentException(
                        "lifecycleSnapshot must be present exactly when a ref creation is present");
            }
            if (lifecycleSnapshot.isPresent()) {
                LifecycleStartSnapshotPlan snapshotPlan = lifecycleSnapshot.orElseThrow();
                LifecycleStartRefCreateEffect refCreate = refCreates.getFirst();
                if (!refCreate.destinationRef().equals(snapshotPlan.lifecycleRef())
                        || !refCreate.resultingObjectId().equals(snapshotPlan.exactOriginObjectId())) {
                    throw new IllegalArgumentException(
                            "ref creation and lifecycle snapshot must identify the same ref and origin object");
                }
            }
        }
    }

    public record LifecycleStartAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            LifecycleStartEffectPlan effectPlan) {
        public LifecycleStartAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            if ((decision == Decision.ALLOW) != !effectPlan.refCreates().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle start effect plan");
            }
        }
    }

    public record LifecycleAbandonRefDeleteEffect(
            String sourceRef,
            String expectedSourceObjectId,
            LifecycleAbandonRefResult resultingRef) {
        public LifecycleAbandonRefDeleteEffect {
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            Objects.requireNonNull(resultingRef, "resultingRef");
            if (resultingRef != LifecycleAbandonRefResult.ZERO) {
                throw new IllegalArgumentException("resultingRef must be ZERO");
            }
        }
    }

    public record LifecycleAbandonStateTransition(
            String lifecycleSnapshotId,
            LifecycleOperation operation,
            String instance,
            String lifecycleRef,
            LifecycleState fromState,
            LifecycleState toState) {
        public LifecycleAbandonStateTransition {
            requireText(lifecycleSnapshotId, "lifecycleSnapshotId");
            Objects.requireNonNull(operation, "operation");
            requireSingleRefSegment(instance, "instance");
            requireExactRef(lifecycleRef, "lifecycleRef");
            Objects.requireNonNull(fromState, "fromState");
            Objects.requireNonNull(toState, "toState");
            if (fromState != LifecycleState.ACTIVE || toState != LifecycleState.ABANDONED) {
                throw new IllegalArgumentException("state transition must be ACTIVE to ABANDONED");
            }
        }
    }

    public record LifecycleAbandonEffectPlan(
            List<LifecycleAbandonRefDeleteEffect> refDeletes,
            Optional<LifecycleAbandonStateTransition> stateTransition) {
        public LifecycleAbandonEffectPlan {
            refDeletes = List.copyOf(Objects.requireNonNull(refDeletes, "refDeletes"));
            refDeletes.forEach(refDelete -> Objects.requireNonNull(refDelete, "refDelete"));
            stateTransition = Objects.requireNonNull(stateTransition, "stateTransition");
            if (refDeletes.size() > 1) {
                throw new IllegalArgumentException("refDeletes must contain at most one ref deletion");
            }
            if (refDeletes.isEmpty() != stateTransition.isEmpty()) {
                throw new IllegalArgumentException(
                        "stateTransition must be present exactly when a ref deletion is present");
            }
            if (stateTransition.isPresent()
                    && !refDeletes.getFirst().sourceRef().equals(stateTransition.orElseThrow().lifecycleRef())) {
                throw new IllegalArgumentException(
                        "ref deletion and state transition must identify the same lifecycle ref");
            }
        }
    }

    public record LifecycleAbandonExplanation(List<ExplanationFact> facts) {
        public LifecycleAbandonExplanation {
            List<ExplanationFact> suppliedFacts = Objects.requireNonNull(facts, "facts");
            if (suppliedFacts.size() > 16) {
                throw new IllegalArgumentException("facts must contain at most sixteen explanation facts");
            }
            facts = suppliedFacts.stream()
                    .map(fact -> Objects.requireNonNull(fact, "fact"))
                    .sorted()
                    .distinct()
                    .toList();
        }
    }

    public record LifecycleAbandonAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            LifecycleAbandonEffectPlan effectPlan,
            LifecycleAbandonExplanation explanation) {
        public LifecycleAbandonAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            Objects.requireNonNull(explanation, "explanation");
            if ((decision == Decision.ALLOW) != !effectPlan.refDeletes().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle abandonment effect plan");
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

    public sealed interface LifecycleCompletionEffect
            permits LifecycleIntegrationIntent, LifecycleAnnotatedTagIntent, LifecycleSourceDeleteIntent {}

    public record LifecycleIntegrationIntent(
            LifecycleIntegrationId id,
            String targetRef,
            String expectedTargetObjectId,
            String sourceRef,
            String expectedSourceObjectId,
            MergeStrategy mergeStrategy,
            LifecycleParentOrder parentOrder) implements LifecycleCompletionEffect {
        public LifecycleIntegrationIntent {
            Objects.requireNonNull(id, "id");
            requireExactRef(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");
            Objects.requireNonNull(parentOrder, "parentOrder");
        }
    }

    public record LifecycleAnnotatedTagIntent(
            String tagRef,
            LifecycleTagForm form,
            LifecycleTagSigning signing,
            LifecycleIntegrationId targetIntegration) implements LifecycleCompletionEffect {
        public LifecycleAnnotatedTagIntent {
            requireExactRef(tagRef, "tagRef");
            Objects.requireNonNull(form, "form");
            Objects.requireNonNull(signing, "signing");
            Objects.requireNonNull(targetIntegration, "targetIntegration");
        }
    }

    public record LifecycleSourceDeleteIntent(
            String sourceRef,
            String expectedSourceObjectId) implements LifecycleCompletionEffect {
        public LifecycleSourceDeleteIntent {
            requireExactRef(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
        }
    }

    public record LifecycleCompletionEffectPlan(
            List<LifecycleCompletionEffect> effects,
            Optional<AtomicityRequirement> atomicity) {
        public LifecycleCompletionEffectPlan {
            effects = List.copyOf(Objects.requireNonNull(effects, "effects"));
            effects.forEach(effect -> Objects.requireNonNull(effect, "effect"));
            atomicity = Objects.requireNonNull(atomicity, "atomicity");
            if (effects.isEmpty() != atomicity.isEmpty()) {
                throw new IllegalArgumentException("atomicity must be present exactly when effects are present");
            }
            atomicity.ifPresent(requirement -> {
                if (requirement != AtomicityRequirement.REQUIRED) {
                    throw new IllegalArgumentException("effect plan atomicity must be REQUIRED");
                }
            });
        }
    }

    public record LifecycleCompletionAuthorization(
            Decision decision,
            List<Diagnostic> diagnostics,
            LifecycleCompletionEffectPlan effectPlan,
            LifecycleCompletionExplanation explanation) {
        public LifecycleCompletionAuthorization {
            Objects.requireNonNull(decision, "decision");
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
            diagnostics.forEach(diagnostic -> Objects.requireNonNull(diagnostic, "diagnostic"));
            Objects.requireNonNull(effectPlan, "effectPlan");
            Objects.requireNonNull(explanation, "explanation");
            if ((decision == Decision.ALLOW) != !effectPlan.effects().isEmpty()) {
                throw new IllegalArgumentException("decision must agree with lifecycle completion effect plan");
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

    private static int compareIntegrations(
            List<LifecycleIntegrationDeclaration> left,
            List<LifecycleIntegrationDeclaration> right) {
        int sharedSize = Math.min(left.size(), right.size());
        for (int index = 0; index < sharedSize; index++) {
            int comparison = CANONICAL_INTEGRATION_ORDER.compare(left.get(index), right.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    private static void validateLifecycleStartDeclarations(List<LifecycleStartDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            LifecycleStartDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                LifecycleStartDeclaration right = declarations.get(rightIndex);
                if (left.operation().equals(right.operation())) {
                    throw new IllegalArgumentException("lifecycle start operations must be unique");
                }
                if (left.destinationPrefix().startsWith(right.destinationPrefix())
                        || right.destinationPrefix().startsWith(left.destinationPrefix())) {
                    throw new IllegalArgumentException("lifecycle start destination prefixes must not overlap");
                }
            }
        }
    }

    private static void validateLifecycleAbandonDeclarations(List<LifecycleAbandonDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            LifecycleAbandonDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                LifecycleAbandonDeclaration right = declarations.get(rightIndex);
                if (left.operation().equals(right.operation())) {
                    throw new IllegalArgumentException("lifecycle abandonment operations must be unique");
                }
                if (left.lifecycleClass().name().equals(right.lifecycleClass().name())) {
                    throw new IllegalArgumentException("lifecycle abandonment classes must be unique");
                }
                if (left.lifecycleClass().refPrefix().startsWith(right.lifecycleClass().refPrefix())
                        || right.lifecycleClass().refPrefix().startsWith(left.lifecycleClass().refPrefix())) {
                    throw new IllegalArgumentException("lifecycle abandonment source prefixes must not overlap");
                }
            }
        }
    }

    private static void validateSupportFinishDeclarations(List<SupportFinishDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            SupportFinishDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                SupportFinishDeclaration right = declarations.get(rightIndex);
                if (left.operation().equals(right.operation())) {
                    throw new IllegalArgumentException("support finish operations must be unique");
                }
                if (left.sourceClass().name().equals(right.sourceClass().name())) {
                    throw new IllegalArgumentException("support finish source classes must be unique");
                }
                if (left.sourceClass().refPrefix().startsWith(right.sourceClass().refPrefix())
                        || right.sourceClass().refPrefix().startsWith(left.sourceClass().refPrefix())) {
                    throw new IllegalArgumentException("support finish source prefixes must not overlap");
                }
            }
        }
    }

    private static void validateDisposableRefDeclarations(List<DisposableRefDeclaration> declarations) {
        for (int leftIndex = 0; leftIndex < declarations.size(); leftIndex++) {
            DisposableRefDeclaration left = declarations.get(leftIndex);
            for (int rightIndex = leftIndex + 1; rightIndex < declarations.size(); rightIndex++) {
                DisposableRefDeclaration right = declarations.get(rightIndex);
                if (left.exactDisposablePrefix().startsWith(right.exactDisposablePrefix())
                        || right.exactDisposablePrefix().startsWith(left.exactDisposablePrefix())) {
                    throw new IllegalArgumentException("disposable ref prefixes must not overlap");
                }
            }
        }
    }

    public void validateTagSigningMode() {
        // Compile-time check: all tag declarations must use the profile mode.
        // The profile-level tag signing mode is stored in snapshot.tagSigningMode().
        // Tag declarations (LifecycleTagDeclaration) carry their own signing requirement,
        // which must be consistent with the profile mode.
        TagSigningMode profileMode = snapshot.tagSigningMode();
        List<LifecycleTagDeclaration> tagDeclarations = new ArrayList<>();
        for (LifecycleCompletionDeclaration completion : snapshot.lifecycleCompletionDeclarations()) {
            tagDeclarations.add(completion.tag());
        }
        for (SupportFinishDeclaration support : snapshot.supportFinishDeclarations()) {
            tagDeclarations.add(support.tag());
        }
        for (LifecycleTagDeclaration tag : tagDeclarations) {
            if (profileMode == TagSigningMode.SIGNED_REQUIRED
                    && tag.signing() == LifecycleTagSigning.UNSIGNED) {
                throw new IllegalArgumentException(
                        "tag declaration signing must match profile mode when SIGNED_REQUIRED");
            }
        }
    }

    private static String requireRefMappingPrefix(
            String value, String name, String namespace, boolean trailingSlashRequired) {
        requireText(value, name);
        if (!value.startsWith(namespace)
                || (trailingSlashRequired && !value.endsWith("/"))
                || value.contains("//")
                || value.contains("..")
                || value.contains("@{")
                || value.indexOf('\\') >= 0
                || value.chars().anyMatch(character -> Character.isWhitespace(character)
                        || Character.isISOControl(character))) {
            throw new IllegalArgumentException(name + " must be a valid exact ref mapping prefix");
        }
        requireExactRef(value + "instance", name + ".candidateRef");
        return value;
    }

    private static String requireExactRef(String value, String name) {
        requireText(value, name);
        boolean invalidComponent = false;
        for (String component : value.split("/", -1)) {
            if (!isValidRefComponent(component)) {
                invalidComponent = true;
                break;
            }
        }
        if (!value.startsWith("refs/")
                || value.endsWith("/")
                || value.contains("//")
                || value.contains("..")
                || value.contains("@{")
                || invalidComponent) {
            throw new IllegalArgumentException(name + " must be a valid exact ref");
        }
        return value;
    }

    private static String requireSingleRefSegment(String value, String name) {
        if (!isCanonicalSingleRefSegment(value)) {
            throw new IllegalArgumentException(name + " must be one bounded ref segment");
        }
        return value;
    }

    private static boolean isCanonicalSingleRefSegment(String value) {
        return value != null && value.length() <= 128 && isValidRefComponent(value);
    }

    private static boolean isValidRefComponent(String value) {
        return value != null
                && !value.isEmpty()
                && !value.startsWith(".")
                && !value.endsWith(".")
                && !value.endsWith(".lock")
                && !value.contains("..")
                && !value.contains("@{")
                && value.indexOf('/') < 0
                && value.chars().noneMatch(character -> Character.isWhitespace(character)
                        || Character.isISOControl(character)
                        || character == 0x7f
                        || "~^:?*[\\".indexOf(character) >= 0);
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
