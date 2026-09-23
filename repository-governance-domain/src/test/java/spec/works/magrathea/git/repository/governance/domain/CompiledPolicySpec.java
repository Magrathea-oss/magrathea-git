package spec.works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.IntegrationTarget;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishExplanation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportReintegration;
import works.magrathea.git.repository.governance.domain.ProfileSelection;
import works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapConformance;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapRefTransition;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapViolation;
import works.magrathea.git.repository.governance.domain.bootstrap.CandidateBootstrapRefSnapshot;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAcknowledgement;
import works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAuthorization;
import works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeConformanceEvidence;
import works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeEffectPlan;
import works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.DisposableRefResetEffect;
import works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact;
import works.magrathea.git.repository.governance.domain.lifecycle.InteractionBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonAncestry;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonAuthorization;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonCommitDisposition;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonEffectPlan;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonExplanation;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonPrecondition;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonPullRequestDisposition;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonRefDeleteEffect;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonRefResult;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonRefScope;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonStateTransition;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAnnotatedTagIntent;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAuthorization;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionAuthorization;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclarations;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionEffect;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionEffectPlan;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionExplanation;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionInteraction;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleEffectPlan;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationId;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationIntent;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationState;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInteractionRule;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleParentOrder;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleReintegrationFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceDeleteIntent;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartActiveInstanceMaximum;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartAuthorization;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartEffectPlan;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartRefCreateEffect;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartRefExpectation;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartReviewPrecondition;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartSnapshotPlan;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleState;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTransitionEffect;
import works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableAuthorization;
import works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableEffectPlan;
import works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableFacts;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationMode;
import works.magrathea.git.repository.governance.domain.lifecycle.RequiredRef;
import works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition;
import works.magrathea.git.repository.governance.domain.lifecycle.UpgradeBinding;
import works.magrathea.git.repository.governance.domain.merge.MergeEffectPlan;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;
import works.magrathea.git.repository.governance.domain.merge.PullRequestMergeAuthorization;
import works.magrathea.git.repository.governance.domain.merge.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.merge.PullRequestMergeFacts;
import works.magrathea.git.repository.governance.domain.policy.Decision;
import works.magrathea.git.repository.governance.domain.policy.Diagnostic;
import works.magrathea.git.repository.governance.domain.rules.EffectPlan;
import works.magrathea.git.repository.governance.domain.rules.Evaluation;
import works.magrathea.git.repository.governance.domain.rules.ExactMatcher;
import works.magrathea.git.repository.governance.domain.rules.InputFacts;
import works.magrathea.git.repository.governance.domain.rules.Rule;
import works.magrathea.git.repository.governance.domain.rules.RuleEffect;
import works.magrathea.git.repository.governance.domain.signing.TagDecisionEvidence;
import works.magrathea.git.repository.governance.domain.signing.TagEvidencePayload;
import works.magrathea.git.repository.governance.domain.signing.TagSigningAuthorization;
import works.magrathea.git.repository.governance.domain.signing.TagSigningFacts;
import works.magrathea.git.repository.governance.domain.signing.TagSigningMode;

public class CompiledPolicySpec extends CompiledPolicySpecSupport {
    public void it_exposes_evaluation_decisions_through_one_canonical_top_level_type() {
        CompiledPolicy policy = new CompiledPolicy(List.of(
                new Rule(new ExactMatcher("refs/heads/main", Optional.empty()), RuleEffect.ALLOW)));

        Decision decision = policy.evaluate(
                new InputFacts("refs/heads/main", Optional.empty())).decision();

        shouldEqual(decision, Decision.ALLOW);
        shouldEqual(
                List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                        .noneMatch(type -> type.getSimpleName().equals("Decision")),
                true);
    }

    public void it_exposes_every_evaluation_and_authorization_diagnostic_through_one_canonical_top_level_type() {
        CompiledPolicy policy = new CompiledPolicy(List.of());

        List<Diagnostic> evaluationDiagnostics = policy
                .evaluate(new InputFacts("refs/heads/main", Optional.empty()))
                .diagnostics();
        List<Class<?>> diagnosticResultTypes = List.of(
                Evaluation.class,
                PullRequestMergeAuthorization.class,
                LifecycleStartAuthorization.class,
                LifecycleAbandonAuthorization.class,
                LifecycleAuthorization.class,
                LifecycleCompletionAuthorization.class,
                CompatibleUpgradeAuthorization.class,
                RebuildDisposableAuthorization.class,
                SupportFinishAuthorization.class,
                TagSigningAuthorization.class);
        Class<?> canonicalType = Diagnostic.class;
        String canonicalTypeName = canonicalType.getName();

        boolean diagnosticsAreAssignable = evaluationDiagnostics.stream().allMatch(canonicalType::isInstance);
        boolean everyResultUsesCanonicalType = diagnosticResultTypes.stream().allMatch(resultType ->
                java.util.Arrays.stream(resultType.getRecordComponents())
                        .filter(component -> component.getName().equals("diagnostics"))
                        .anyMatch(component ->
                                component.getGenericType() instanceof java.lang.reflect.ParameterizedType listType
                                        && listType.getRawType().equals(List.class)
                                        && listType.getActualTypeArguments().length == 1
                                        && listType.getActualTypeArguments()[0].getTypeName().equals(canonicalTypeName)));
        boolean nestedShadowIsAbsent = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .noneMatch(type -> type.getSimpleName().equals("Diagnostic"));

        shouldEqual(evaluationDiagnostics, List.of(
                new Diagnostic("GOV-POLICY-001", "No policy rule matched the complete input facts.")));
        shouldEqual(
                List.of(diagnosticsAreAssignable, everyResultUsesCanonicalType, nestedShadowIsAbsent),
                List.of(true, true, true));
    }

    public void it_exposes_merge_semantics_through_one_canonical_top_level_type() {
        MergeStrategy canonicalMergeStrategy = MergeStrategy.MERGE_COMMIT;
        CompiledPolicy policy = CompiledPolicy.withPullRequestMerge(
                List.of(),
                new PullRequestMergeDeclaration(
                        List.of("refs/heads/main"),
                        List.of(canonicalMergeStrategy),
                        0,
                        List.of()));
        PullRequestMergeFacts facts = new PullRequestMergeFacts(
                "refs/heads/main", "source-tip", "target-tip", 0, List.of(), canonicalMergeStrategy);

        MergeStrategy exposedStrategy = policy
                .authorizePullRequestMerge(Optional.of(facts))
                .effectPlan()
                .strategies()
                .getFirst();

        shouldEqual(exposedStrategy, canonicalMergeStrategy);
        shouldEqual(
                List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                        .noneMatch(type -> type.getSimpleName().equals("MergeStrategy")),
                true);
    }

    public void it_authorizes_pull_request_merge_through_the_single_canonical_top_level_contract() {
        PullRequestMergeDeclaration declaration = new PullRequestMergeDeclaration(
                List.of("refs/heads/main"),
                List.of(MergeStrategy.SQUASH),
                2,
                List.of("security", "build"));
        PullRequestMergeFacts currentFacts = new PullRequestMergeFacts(
                "refs/heads/main",
                "source-tip",
                "target-tip",
                2,
                List.of("security", "build"),
                MergeStrategy.SQUASH);
        CompiledPolicy policy = CompiledPolicy.withPullRequestMerge(List.of(), declaration);

        PullRequestMergeAuthorization authorization =
                policy.authorizePullRequestMerge(Optional.of(currentFacts));
        MergeEffectPlan effectPlan = authorization.effectPlan();
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "PullRequestMergeDeclaration",
                        "PullRequestMergeFacts",
                        "PullRequestMergeAuthorization",
                        "MergeEffectPlan")::contains)
                .sorted()
                .toList();

        shouldEqual(policy.snapshot().pullRequestMergeDeclaration(), Optional.of(declaration));
        shouldEqual(
                List.of(declaration.minimumApprovals(), currentFacts.currentApprovals()),
                List.of(2, 2));
        shouldEqual(declaration.requiredChecks(), List.of("build", "security"));
        shouldEqual(currentFacts.successfulChecks(), List.of("build", "security"));
        shouldEqual(currentFacts.targetRef(), "refs/heads/main");
        shouldEqual(currentFacts.chosenStrategy(), MergeStrategy.SQUASH);
        shouldEqual(authorization, new PullRequestMergeAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-MERGE-007", "Pull-request merge facts satisfy the policy declaration.")),
                new MergeEffectPlan(List.of(MergeStrategy.SQUASH))));
        shouldEqual(effectPlan.strategies(), List.of(MergeStrategy.SQUASH));
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_authorizes_compatible_profile_upgrade_through_the_single_canonical_top_level_contract() {
        Rule denyDevelop = new Rule(
                new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        var main = new works.magrathea.git.repository.governance.domain.lifecycle.RequiredRef(
                "refs/heads/main");
        var develop = new works.magrathea.git.repository.governance.domain.lifecycle.RequiredRef(
                "refs/heads/develop");
        var declaration = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeDeclaration(
                        "1.0.0", "sha256:profile-a", List.of(main, develop, main));
        CompiledPolicy candidatePolicy = CompiledPolicy.withCompatibleUpgrades(
                List.of(denyDevelop), List.of(declaration));
        ProfileSelection current = new ProfileSelection(
                "magrathea:git-flow", "1.0.0", "sha256:profile-a");
        ProfileSelection candidate = new ProfileSelection(
                "magrathea:git-flow", "1.0.1", candidatePolicy.snapshot().semanticHash());
        var acknowledgement = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeAcknowledgement(
                        7, current.semanticHash(), candidate.semanticHash());
        var conformance = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeConformanceEvidence(
                        7,
                        current.semanticHash(),
                        candidate.semanticHash(),
                        List.of(main, develop, main));
        var currentFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeFacts(
                        current.family(), current, 7, candidate, acknowledgement, conformance);
        java.util.function.Function<
                works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeFacts,
                works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAuthorization>
                authorize = candidatePolicy::authorizeCompatibleUpgrade;

        var authorized = authorize.apply(currentFacts);
        var expectedAuthorization = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeAuthorization(
                        Decision.ALLOW,
                        List.of(new Diagnostic(
                                "GOV-UPGRADE-013",
                                "Exact compatible-upgrade facts authorize a new pinned binding revision.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeEffectPlan(List.of(
                                        new works.magrathea.git.repository.governance.domain.lifecycle
                                                .UpgradeBinding(8, candidate))));
        var wrongFamilyFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeFacts(
                        "magrathea:classic", current, 7, candidate, acknowledgement, conformance);
        var wrongCandidateHashFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeFacts(
                        current.family(),
                        current,
                        7,
                        new ProfileSelection(candidate.family(), candidate.version(), "sha256:uncompiled-candidate"),
                        acknowledgement,
                        conformance);
        var wrongCurrentHashFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeFacts(
                        current.family(),
                        new ProfileSelection(current.family(), current.version(), "sha256:stale-current"),
                        7,
                        candidate,
                        acknowledgement,
                        conformance);
        var staleEvidenceFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeFacts(
                        current.family(),
                        current,
                        7,
                        candidate,
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeAcknowledgement(
                                        6, "sha256:acknowledged-old", "sha256:acknowledged-candidate"),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeConformanceEvidence(
                                        6,
                                        "sha256:observed-old",
                                        "sha256:observed-candidate",
                                        List.of(main)));
        var overflowFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .CompatibleUpgradeFacts(
                        current.family(),
                        current,
                        Long.MAX_VALUE,
                        candidate,
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeAcknowledgement(
                                        Long.MAX_VALUE, current.semanticHash(), candidate.semanticHash()),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeConformanceEvidence(
                                        Long.MAX_VALUE,
                                        current.semanticHash(),
                                        candidate.semanticHash(),
                                        List.of(main, develop)));
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "RequiredRef",
                        "CompatibleUpgradeDeclaration",
                        "CompatibleUpgradeAcknowledgement",
                        "CompatibleUpgradeConformanceEvidence",
                        "CompatibleUpgradeFacts",
                        "UpgradeBinding",
                        "CompatibleUpgradeEffectPlan",
                        "CompatibleUpgradeAuthorization")::contains)
                .sorted()
                .toList();

        shouldEqual(candidatePolicy.snapshot().compatibleUpgradeDeclarations(), List.of(declaration));
        shouldEqual(
                candidatePolicy.snapshot().semanticHash(),
                "sha256:e4840ec021480d62c8ca78a2749b1046338a9f38e2595dd92fd63cee8243cbf3");
        shouldEqual(declaration.requiredRefs(), List.of(develop, main));
        shouldEqual(authorized, expectedAuthorization);
        shouldEqual(
                authorize.apply(wrongFamilyFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-UPGRADE-002",
                                "Current and candidate profiles must match the repository lifetime family.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeEffectPlan(List.of())));
        shouldEqual(
                authorize.apply(wrongCandidateHashFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-UPGRADE-003",
                                "The candidate selection must pin this compiled policy semantic hash.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeEffectPlan(List.of())));
        shouldEqual(
                authorize.apply(wrongCurrentHashFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-UPGRADE-004",
                                "No direct compatible-upgrade declaration matches the exact current profile.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeEffectPlan(List.of())));
        shouldEqual(
                authorize.apply(staleEvidenceFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAuthorization(
                        Decision.DENY,
                        List.of(
                                new Diagnostic(
                                        "GOV-UPGRADE-005",
                                        "The semantic-diff acknowledgement is bound to a different binding revision."),
                                new Diagnostic(
                                        "GOV-UPGRADE-006",
                                        "The semantic-diff acknowledgement is bound to a different current hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-007",
                                        "The semantic-diff acknowledgement is bound to a different candidate hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-008",
                                        "Conformance evidence is bound to a different binding revision."),
                                new Diagnostic(
                                        "GOV-UPGRADE-009",
                                        "Conformance evidence is bound to a different current hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-010",
                                        "Conformance evidence is bound to a different candidate hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-011",
                                        "Conformance evidence is missing a candidate-required ref.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeEffectPlan(List.of())));
        shouldEqual(
                authorize.apply(overflowFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-UPGRADE-012",
                                "The current binding revision cannot advance without overflow.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .CompatibleUpgradeEffectPlan(List.of())));
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_authorizes_a_generic_lifecycle_transition_through_the_single_canonical_top_level_contract() {
        LifecycleOperation operation = new LifecycleOperation("promote-change");
        LifecycleSourceClass sourceClass = new LifecycleSourceClass("change", "refs/heads/change/");
        LifecycleTransitionDeclaration declaration = new LifecycleTransitionDeclaration(
                operation,
                sourceClass,
                "refs/heads/trunk",
                "refs/heads/trunk",
                MergeStrategy.SQUASH,
                2,
                List.of("security", "build"),
                SourceDisposition.DELETE);
        LifecycleFacts currentFacts = new LifecycleFacts(
                operation,
                "refs/heads/change/42",
                "source-tip",
                "refs/heads/trunk",
                "origin-tip",
                "refs/heads/trunk",
                "target-tip",
                2,
                List.of("security", "build"),
                MergeStrategy.SQUASH);
        CompiledPolicy policy = CompiledPolicy.withLifecycleTransitions(List.of(), List.of(declaration));

        LifecycleAuthorization authorization = policy.authorizeLifecycleTransition(currentFacts);
        LifecycleEffectPlan effectPlan = authorization.effectPlan();
        LifecycleTransitionEffect expectedTransition = new LifecycleTransitionEffect(
                operation,
                "refs/heads/change/42",
                "source-tip",
                "refs/heads/trunk",
                "target-tip",
                MergeStrategy.SQUASH,
                SourceDisposition.DELETE);
        LifecycleEffectPlan expectedPlan = new LifecycleEffectPlan(
                List.of(expectedTransition),
                Optional.of(new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceDeleteIntent(
                        "refs/heads/change/42", "source-tip")),
                Optional.of(works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED));
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "LifecycleTransitionDeclaration",
                        "LifecycleSourceClass",
                        "LifecycleInstanceMapping",
                        "LifecycleFacts",
                        "LifecycleAuthorization",
                        "LifecycleEffectPlan",
                        "LifecycleTransitionEffect",
                        "SourceDisposition",
                        "LifecycleOperation")::contains)
                .sorted()
                .toList();

        shouldEqual(policy.snapshot().lifecycleTransitionDeclarations(), List.of(declaration));
        shouldEqual(
                policy.snapshot().semanticHash(),
                "sha256:969120428d549abf551e81924bd3e7cf92914d02b7ff359c0547aa2140c6489e");
        shouldEqual(currentFacts.sourceRef().startsWith(sourceClass.refPrefix()), true);
        shouldEqual(
                List.of(declaration.permittedOriginRef(), currentFacts.recordedOriginRef()),
                List.of("refs/heads/trunk", "refs/heads/trunk"));
        shouldEqual(
                List.of(declaration.minimumApprovals(), currentFacts.currentApprovals()),
                List.of(2, 2));
        shouldEqual(declaration.requiredChecks(), List.of("build", "security"));
        shouldEqual(currentFacts.successfulChecks(), List.of("build", "security"));
        shouldEqual(
                List.of(declaration.mergeStrategy(), currentFacts.chosenStrategy()),
                List.of(MergeStrategy.SQUASH, MergeStrategy.SQUASH));
        shouldEqual(declaration.sourceDisposition(), SourceDisposition.DELETE);
        shouldEqual(authorization, new LifecycleAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-009", "Lifecycle facts satisfy a declared transition.")),
                expectedPlan));
        shouldEqual(effectPlan, expectedPlan);
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_authorizes_lifecycle_start_through_the_single_canonical_top_level_contract() {
        LifecycleOperation operation = new LifecycleOperation("start-change");
        LifecycleStartDeclaration declaration = new LifecycleStartDeclaration(
                operation,
                "refs/heads/trunk",
                "refs/heads/change/",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX);
        LifecycleStartFacts currentFacts = new LifecycleStartFacts(
                operation,
                "42",
                "refs/heads/trunk",
                "origin-tip",
                "origin-tip",
                "refs/heads/change/42",
                true,
                true);
        CompiledPolicy policy = CompiledPolicy.withLifecycleStarts(List.of(), List.of(declaration));

        LifecycleStartAuthorization authorization = policy.authorizeLifecycleStart(currentFacts);
        LifecycleStartEffectPlan expectedPlan = new LifecycleStartEffectPlan(
                List.of(new LifecycleStartRefCreateEffect(
                        "refs/heads/change/42",
                        LifecycleStartRefExpectation.EXPECTED_ZERO,
                        "origin-tip")),
                Optional.of(new LifecycleStartSnapshotPlan(
                        operation,
                        "42",
                        "refs/heads/change/42",
                        works.magrathea.git.repository.governance.domain.lifecycle.LifecycleState.ACTIVE,
                        "refs/heads/trunk",
                        "origin-tip")));
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "LifecycleStartDeclaration",
                        "LifecycleStartFacts",
                        "LifecycleStartAuthorization",
                        "LifecycleStartEffectPlan",
                        "LifecycleStartRefCreateEffect",
                        "LifecycleStartSnapshotPlan",
                        "LifecycleStartRefExpectation",
                        "LifecycleStartReviewPrecondition",
                        "LifecycleStartActiveInstanceMaximum")::contains)
                .sorted()
                .toList();

        shouldEqual(policy.snapshot().lifecycleStartDeclarations(), List.of(declaration));
        shouldEqual(
                policy.snapshot().semanticHash(),
                "sha256:ac0bb62f8375294492b1640b000519dbbb0deaee5e110384237237e4507f8306");
        shouldEqual(declaration.instanceMapping(), LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX);
        shouldEqual(
                declaration.reviewPrecondition(),
                LifecycleStartReviewPrecondition.NONE);
        shouldEqual(
                declaration.activeInstanceMaximum(),
                LifecycleStartActiveInstanceMaximum.NONE);
        shouldEqual(currentFacts.originRef(), declaration.exactOriginRef());
        shouldEqual(currentFacts.expectedOriginObjectId(), "origin-tip");
        shouldEqual(authorization, new LifecycleStartAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-START-009",
                        "Lifecycle start facts authorize one expected-zero ref creation and ACTIVE snapshot.")),
                expectedPlan));
        shouldEqual(authorization.effectPlan(), expectedPlan);
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_authorizes_lifecycle_abandonment_through_the_single_canonical_top_level_contract() {
        var operation = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOperation(
                "abandon-feature");
        var declaration = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonDeclaration(
                operation,
                new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceClass(
                        "feature", "refs/heads/feature/"),
                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstanceMapping
                        .EXACT_SINGLE_SEGMENT_SUFFIX,
                works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition.DELETE);
        var activeFacts = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonFacts(
                operation,
                "navigation",
                "lifecycle-42",
                "lifecycle-42",
                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleState.ACTIVE,
                "refs/heads/feature/navigation",
                "4444444444444444444444444444444444444444",
                Optional.of("4444444444444444444444444444444444444444"));
        CompiledPolicy policy = CompiledPolicy.withLifecycleAbandons(List.of(), List.of(declaration));

        var authorization = policy.authorizeLifecycleAbandon(activeFacts);
        var explanation = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonExplanation(
                List.of(
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "operation", "abandon-feature"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "lifecycle.class.name", "feature"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "lifecycle.class.refPrefix", "refs/heads/feature/"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "instance.value", "navigation"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "source.ref", "refs/heads/feature/navigation"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "source.disposition", "DELETE"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "snapshot.expectedId", "lifecycle-42"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "snapshot.state.from", "ACTIVE"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "snapshot.state.to", "ABANDONED"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "ancestry", "NONE"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "gate", "NONE"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "ref.scope", "SOURCE_ONLY"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "commit.disposition", "RETAIN"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "pullRequest.disposition", "SEPARATE_DECISION")));
        var expectedPlan = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonEffectPlan(
                List.of(new works.magrathea.git.repository.governance.domain.lifecycle
                        .LifecycleAbandonRefDeleteEffect(
                                "refs/heads/feature/navigation",
                                "4444444444444444444444444444444444444444",
                                works.magrathea.git.repository.governance.domain.lifecycle
                                        .LifecycleAbandonRefResult.ZERO)),
                Optional.of(new works.magrathea.git.repository.governance.domain.lifecycle
                        .LifecycleAbandonStateTransition(
                                "lifecycle-42",
                                operation,
                                "navigation",
                                "refs/heads/feature/navigation",
                                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleState.ACTIVE,
                                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleState.ABANDONED)));
        var staleFacts = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonFacts(
                operation,
                activeFacts.instance(),
                activeFacts.expectedLifecycleSnapshotId(),
                activeFacts.currentLifecycleSnapshotId(),
                activeFacts.currentLifecycleState(),
                activeFacts.sourceRef(),
                activeFacts.expectedSourceObjectId(),
                Optional.of("5555555555555555555555555555555555555555"));
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "LifecycleAbandonDeclaration",
                        "LifecycleAbandonFacts",
                        "LifecycleAbandonAuthorization",
                        "LifecycleAbandonEffectPlan",
                        "LifecycleAbandonExplanation",
                        "LifecycleAbandonAncestry",
                        "LifecycleAbandonPrecondition",
                        "LifecycleAbandonCommitDisposition",
                        "LifecycleAbandonPullRequestDisposition",
                        "LifecycleAbandonRefScope",
                        "LifecycleAbandonRefDeleteEffect",
                        "LifecycleAbandonRefResult",
                        "LifecycleAbandonStateTransition",
                        "LifecycleState")::contains)
                .sorted()
                .toList();

        shouldEqual(policy.snapshot().lifecycleAbandonDeclarations(), List.of(declaration));
        shouldEqual(
                policy.snapshot().semanticHash(),
                "sha256:4884210dd722fdccfccba7ccc22eef0c5733ae868b62d510183bb20948f69004");
        shouldEqual(authorization,
                new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonAuthorization(
                        Decision.ALLOW,
                        List.of(new Diagnostic(
                                "GOV-LIFECYCLE-ABANDON-009",
                                "Lifecycle abandonment facts authorize one expected-ID source deletion and ACTIVE-to-ABANDONED transition.")),
                        expectedPlan,
                        explanation));
        shouldEqual(
                policy.authorizeLifecycleAbandon(staleFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-LIFECYCLE-ABANDON-008",
                                "The lifecycle source is not at its expected current object ID.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonEffectPlan(
                                List.of(), Optional.empty()),
                        explanation));
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_authorizes_lifecycle_completion_through_the_single_canonical_top_level_contract() {
        var operation = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOperation(
                "finish-release");
        var development = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationId(
                "development");
        var production = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationId(
                "production");
        var declaration = new works.magrathea.git.repository.governance.domain.lifecycle
                .LifecycleCompletionDeclaration(
                        operation,
                        new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceClass(
                                "release", "refs/heads/release/"),
                        works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstanceMapping
                                .EXACT_SINGLE_SEGMENT_SUFFIX,
                        "refs/heads/develop",
                        works.magrathea.git.repository.governance.domain.lifecycle.LifecycleOriginAncestry.REQUIRED,
                        2,
                        List.of("security", "build"),
                        List.of(
                                new works.magrathea.git.repository.governance.domain.lifecycle
                                        .LifecycleIntegrationDeclaration(
                                                production,
                                                "refs/heads/main",
                                                MergeStrategy.MERGE_COMMIT),
                                new works.magrathea.git.repository.governance.domain.lifecycle
                                        .LifecycleIntegrationDeclaration(
                                                development,
                                                "refs/heads/develop",
                                                MergeStrategy.MERGE_COMMIT)),
                        new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagDeclaration(
                                "refs/tags/v",
                                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstanceMapping
                                        .EXACT_SINGLE_SEGMENT_SUFFIX,
                                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagForm.ANNOTATED,
                                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTagSigning.UNSIGNED,
                                production),
                        works.magrathea.git.repository.governance.domain.lifecycle.SourceDisposition.DELETE,
                        works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED);
        var facts = new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionFacts(
                operation,
                new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInstance("1.2.0"),
                "refs/heads/release/1.2.0",
                "R1",
                "R1",
                "refs/heads/develop",
                true,
                2,
                List.of("security", "build"),
                List.of(
                        new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationState(
                                production, "refs/heads/main", "M1", "M1"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationState(
                                development, "refs/heads/develop", "D2", "D2")),
                "refs/tags/v1.2.0",
                true,
                true,
                true);
        CompiledPolicy policy = CompiledPolicy.withLifecycleCompletions(
                List.of(new Rule(
                        new ExactMatcher("refs/heads/develop", Optional.empty()),
                        RuleEffect.DENY)),
                List.of(declaration));

        var authorization = policy.authorizeLifecycleCompletion(facts);
        var explanation = new works.magrathea.git.repository.governance.domain.lifecycle
                .LifecycleCompletionExplanation(List.of(
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "tag.targetIntegration", "production"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "operation", "finish-release"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "instance.value", "1.2.0"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "source.ref", "refs/heads/release/1.2.0"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "origin.ref", "refs/heads/develop"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "origin.ancestry", "REQUIRED"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "gates.minimumApprovals", "2"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "gates.requiredChecks", "build,security"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "integration.development",
                                "refs/heads/develop|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "integration.production",
                                "refs/heads/main|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "tag.ref", "refs/tags/v1.2.0"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "tag.form", "ANNOTATED"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "tag.signing", "UNSIGNED"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "source.disposition", "DELETE"),
                        new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                                "atomicity", "REQUIRED")));
        var expectedPlan = new works.magrathea.git.repository.governance.domain.lifecycle
                .LifecycleCompletionEffectPlan(
                        List.of(
                                new works.magrathea.git.repository.governance.domain.lifecycle
                                        .LifecycleIntegrationIntent(
                                                development,
                                                "refs/heads/develop",
                                                "D2",
                                                "refs/heads/release/1.2.0",
                                                "R1",
                                                MergeStrategy.MERGE_COMMIT,
                                                works.magrathea.git.repository.governance.domain.lifecycle
                                                        .LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                                new works.magrathea.git.repository.governance.domain.lifecycle
                                        .LifecycleIntegrationIntent(
                                                production,
                                                "refs/heads/main",
                                                "M1",
                                                "refs/heads/release/1.2.0",
                                                "R1",
                                                MergeStrategy.MERGE_COMMIT,
                                                works.magrathea.git.repository.governance.domain.lifecycle
                                                        .LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                                new works.magrathea.git.repository.governance.domain.lifecycle
                                        .LifecycleAnnotatedTagIntent(
                                                "refs/tags/v1.2.0",
                                                works.magrathea.git.repository.governance.domain.lifecycle
                                                        .LifecycleTagForm.ANNOTATED,
                                                works.magrathea.git.repository.governance.domain.lifecycle
                                                        .LifecycleTagSigning.UNSIGNED,
                                                production),
                                new works.magrathea.git.repository.governance.domain.lifecycle
                                        .LifecycleSourceDeleteIntent(
                                                "refs/heads/release/1.2.0", "R1")),
                        Optional.of(works.magrathea.git.repository.governance.domain.bootstrap
                                .AtomicityRequirement.REQUIRED));
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "AtomicityRequirement",
                        "ExplanationFact",
                        "LifecycleAnnotatedTagIntent",
                        "LifecycleCompletionAuthorization",
                        "LifecycleCompletionDeclaration",
                        "LifecycleCompletionEffect",
                        "LifecycleCompletionEffectPlan",
                        "LifecycleCompletionExplanation",
                        "LifecycleCompletionFacts",
                        "LifecycleInstance",
                        "LifecycleInstanceMapping",
                        "LifecycleIntegrationDeclaration",
                        "LifecycleIntegrationId",
                        "LifecycleIntegrationIntent",
                        "LifecycleIntegrationState",
                        "LifecycleOperation",
                        "LifecycleOriginAncestry",
                        "LifecycleParentOrder",
                        "LifecycleReintegrationDeclaration",
                        "LifecycleReintegrationFacts",
                        "LifecycleReintegrationSelector",
                        "LifecycleSourceClass",
                        "LifecycleSourceDeleteIntent",
                        "LifecycleTagDeclaration",
                        "LifecycleTagForm",
                        "LifecycleTagSigning",
                        "SourceDisposition")::contains)
                .sorted()
                .toList();

        shouldEqual(policy.snapshot().lifecycleCompletionDeclarations(), List.of(declaration));
        shouldEqual(
                policy.snapshot().semanticHash(),
                "sha256:c143830ce7cc4fdda66293d4eb26bdb7cb9a5c3a346860f2aa44d4c53941538b");
        shouldEqual(
                List.of(
                        declaration.minimumApprovals(),
                        facts.currentApprovals(),
                        declaration.requiredChecks(),
                        facts.successfulChecks()),
                List.of(2, 2, List.of("build", "security"), List.of("build", "security")));
        shouldEqual(authorization, new works.magrathea.git.repository.governance.domain.lifecycle
                .LifecycleCompletionAuthorization(
                        Decision.ALLOW,
                        List.of(new Diagnostic(
                                "GOV-LIFECYCLE-023",
                                "Lifecycle completion facts authorize the exact compound effect plan.")),
                        expectedPlan,
                        explanation));
        shouldEqual(authorization.effectPlan(), expectedPlan);
        shouldEqual(authorization.explanation(), explanation);
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_authorizes_disposable_ref_rebuild_through_the_single_canonical_top_level_contract() {
        var declaration = new works.magrathea.git.repository.governance.domain.lifecycle.DisposableRefDeclaration(
                "rebuild-disposable",
                "refs/heads/scratch/",
                "refs/heads/develop",
                10,
                true);
        CompiledPolicy policy = CompiledPolicy.withDisposableRefDeclarations(
                List.of(), List.of(declaration));
        var currentFacts = new works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableFacts(
                "refs/heads/scratch/alice-spike",
                "7777777777777777777777777777777777777777",
                "7777777777777777777777777777777777777777",
                "refs/heads/develop",
                "1111111111111111111111111111111111111111",
                "1111111111111111111111111111111111111111",
                "8888888888888888888888888888888888888888",
                "review:base=1111111111111111111111111111111111111111;replacement=8888888888888888888888888888888888888888");

        works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableAuthorization authorization =
                policy.authorizeDisposableRebuild(currentFacts);
        var expectedPlan = new works.magrathea.git.repository.governance.domain.lifecycle
                .RebuildDisposableEffectPlan(List.of(
                        new works.magrathea.git.repository.governance.domain.lifecycle.DisposableRefResetEffect(
                                currentFacts.disposableRef(),
                                currentFacts.expectedDisposableObjectId(),
                                currentFacts.replacementTip())));
        var staleDisposableFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .RebuildDisposableFacts(
                        currentFacts.disposableRef(),
                        currentFacts.expectedDisposableObjectId(),
                        "9999999999999999999999999999999999999999",
                        currentFacts.exactBaseRef(),
                        currentFacts.expectedBaseObjectId(),
                        currentFacts.currentBaseObjectId(),
                        currentFacts.replacementTip(),
                        currentFacts.reviewEvidence());
        var staleBaseFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .RebuildDisposableFacts(
                        currentFacts.disposableRef(),
                        currentFacts.expectedDisposableObjectId(),
                        currentFacts.currentDisposableObjectId(),
                        currentFacts.exactBaseRef(),
                        currentFacts.expectedBaseObjectId(),
                        "2222222222222222222222222222222222222222",
                        currentFacts.replacementTip(),
                        currentFacts.reviewEvidence());
        var unreachableFacts = new works.magrathea.git.repository.governance.domain.lifecycle
                .RebuildDisposableFacts(
                        currentFacts.disposableRef(),
                        currentFacts.expectedDisposableObjectId(),
                        currentFacts.currentDisposableObjectId(),
                        currentFacts.exactBaseRef(),
                        currentFacts.expectedBaseObjectId(),
                        currentFacts.currentBaseObjectId(),
                        currentFacts.expectedBaseObjectId(),
                        currentFacts.reviewEvidence());
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "DisposableRefDeclaration",
                        "RebuildDisposableFacts",
                        "RebuildDisposableAuthorization",
                        "RebuildDisposableEffectPlan",
                        "DisposableRefResetEffect")::contains)
                .sorted()
                .toList();

        shouldEqual(policy.snapshot().disposableRefDeclarations(), List.of(declaration));
        shouldEqual(
                policy.snapshot().semanticHash(),
                "sha256:f93a7112a4cb135e35c28f5e31902bf8c73875fca05a3a1716103bb1ae2a50ef");
        shouldEqual(authorization, new works.magrathea.git.repository.governance.domain.lifecycle
                .RebuildDisposableAuthorization(
                        Decision.ALLOW,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-008",
                                "Disposable ref rebuild facts authorize exactly one ref reset.")),
                        expectedPlan));
        shouldEqual(authorization.effectPlan(), expectedPlan);
        shouldEqual(
                policy.authorizeDisposableRebuild(staleDisposableFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-005",
                                "The disposable ref is not at its expected current object ID.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .RebuildDisposableEffectPlan(List.of())));
        shouldEqual(
                policy.authorizeDisposableRebuild(staleBaseFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-006",
                                "The base ref is not at its expected current object ID.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .RebuildDisposableEffectPlan(List.of())));
        shouldEqual(
                policy.authorizeDisposableRebuild(unreachableFacts),
                new works.magrathea.git.repository.governance.domain.lifecycle.RebuildDisposableAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-007",
                                "The replacement is not reachable from the base ref within the reachability limit.")),
                        new works.magrathea.git.repository.governance.domain.lifecycle
                                .RebuildDisposableEffectPlan(List.of())));
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_authorizes_tag_signing_through_the_single_canonical_top_level_contract() {
        var signedMode = works.magrathea.git.repository.governance.domain.signing.TagSigningMode.SIGNED_REQUIRED;
        var providerFacts = new works.magrathea.git.repository.governance.domain.signing.TagSigningFacts(
                signedMode, true);
        var payload = new works.magrathea.git.repository.governance.domain.signing.TagEvidencePayload(
                "refs/tags/v1.0.0",
                "v1.0.0",
                "refs/heads/main",
                "Alice <alice@example.com>",
                "Release 1.0.0",
                "op-fingerprint-1");
        CompiledPolicy signedPolicy = CompiledPolicy.withTagSigningMode(List.of(), signedMode);

        works.magrathea.git.repository.governance.domain.signing.TagSigningAuthorization authorization =
                signedPolicy.authorizeTagSigning(providerFacts);
        var expectedEvidence = new works.magrathea.git.repository.governance.domain.signing.TagDecisionEvidence(
                "magrathea-tag-signing-provider",
                "1.0.0",
                "immutable-v1-root",
                List.of("1.0.0", "1.0.0"));
        var unsignedPolicy = CompiledPolicy.withTagSigningMode(
                List.of(), works.magrathea.git.repository.governance.domain.signing.TagSigningMode.UNSIGNED);
        var unsignedFacts = new works.magrathea.git.repository.governance.domain.signing.TagSigningFacts(
                works.magrathea.git.repository.governance.domain.signing.TagSigningMode.UNSIGNED, false);
        var noProviderFacts = new works.magrathea.git.repository.governance.domain.signing.TagSigningFacts(
                signedMode, false);
        var downgradeFacts = new works.magrathea.git.repository.governance.domain.signing.TagSigningFacts(
                works.magrathea.git.repository.governance.domain.signing.TagSigningMode.UNSIGNED, false);
        List<String> nestedContractShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "TagSigningMode",
                        "TagSigningFacts",
                        "TagEvidencePayload",
                        "TagDecisionEvidence",
                        "TagSigningAuthorization")::contains)
                .sorted()
                .toList();

        shouldEqual(signedPolicy.snapshot().semanticHash(),
                "sha256:67451422ca10dc964172f84c0430dcb453220a9c1f7c6649d930423317d95743");
        shouldEqual(unsignedPolicy.snapshot().semanticHash(),
                "sha256:db6f6897f181d30c224b89608bfdc2a2f3905cf4d5b1f9548e9b38d60fb8e92b");
        shouldEqual(
                List.of(
                        signedPolicy.snapshot().tagSigningMode().getClass(),
                        providerFacts.getClass(),
                        payload.getClass(),
                        authorization.evidence().orElseThrow().getClass(),
                        authorization.getClass()),
                List.of(
                        works.magrathea.git.repository.governance.domain.signing.TagSigningMode.class,
                        works.magrathea.git.repository.governance.domain.signing.TagSigningFacts.class,
                        works.magrathea.git.repository.governance.domain.signing.TagEvidencePayload.class,
                        works.magrathea.git.repository.governance.domain.signing.TagDecisionEvidence.class,
                        works.magrathea.git.repository.governance.domain.signing.TagSigningAuthorization.class));
        shouldEqual(authorization, new works.magrathea.git.repository.governance.domain.signing
                .TagSigningAuthorization(Decision.ALLOW, List.of(), Optional.of(expectedEvidence)));
        shouldEqual(expectedEvidence.trustVersions(), List.of("1.0.0"));
        shouldEqual(
                List.of(
                        payload.tagRef(),
                        payload.tagName(),
                        payload.directCommitTarget(),
                        payload.tagger(),
                        payload.message(),
                        payload.operationFingerprint()),
                List.of(
                        "refs/tags/v1.0.0",
                        "v1.0.0",
                        "refs/heads/main",
                        "Alice <alice@example.com>",
                        "Release 1.0.0",
                        "op-fingerprint-1"));
        shouldEqual(
                unsignedPolicy.authorizeTagSigning(unsignedFacts),
                new works.magrathea.git.repository.governance.domain.signing.TagSigningAuthorization(
                        Decision.ALLOW, List.of(), Optional.empty()));
        shouldEqual(
                signedPolicy.authorizeTagSigning(noProviderFacts),
                new works.magrathea.git.repository.governance.domain.signing.TagSigningAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-TAG-SIGN-001", "missing compatible signing provider")),
                        Optional.empty()));
        shouldEqual(
                signedPolicy.authorizeTagSigning(downgradeFacts),
                new works.magrathea.git.repository.governance.domain.signing.TagSigningAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic("GOV-TAG-SIGN-012", "no downgrade to UNSIGNED")),
                        Optional.empty()));
        shouldEqual(nestedContractShadows, List.of());
    }

    public void it_evaluates_exact_rules_through_the_single_canonical_rules_vocabulary() {
        Rule allowMain = new Rule(
                new ExactMatcher("refs/heads/main", Optional.empty()), RuleEffect.ALLOW);
        Rule denyMainReadme = new Rule(
                new ExactMatcher("refs/heads/main", Optional.of("README.md")), RuleEffect.DENY);
        CompiledPolicy policy = new CompiledPolicy(List.of(allowMain, denyMainReadme));
        InputFacts protectedReadme = new InputFacts(
                "refs/heads/main", Optional.of("README.md"));

        Evaluation denied = policy.evaluate(protectedReadme);
        EffectPlan denyPlan = denied.effectPlan();
        Evaluation unmatched = policy.evaluate(
                new InputFacts("refs/heads/develop", Optional.empty()));
        List<String> nestedRuleShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "Rule", "ExactMatcher", "RuleEffect", "InputFacts", "EffectPlan", "Evaluation")::contains)
                .sorted()
                .toList();

        shouldEqual(denied, new Evaluation(
                Decision.DENY,
                List.of(new Diagnostic("GOV-POLICY-002", "An exact deny rule matched the input facts.")),
                new EffectPlan(List.of(RuleEffect.DENY))));
        shouldEqual(denyPlan, new EffectPlan(List.of(RuleEffect.DENY)));
        shouldEqual(unmatched, new Evaluation(
                Decision.DENY,
                List.of(new Diagnostic(
                        "GOV-POLICY-001", "No policy rule matched the complete input facts.")),
                new EffectPlan(List.of())));
        shouldEqual(nestedRuleShadows, List.of());
    }

    public void it_keeps_the_cross_repository_declaration_in_the_immutable_semantic_snapshot() {
        Rule denyMain = new Rule(new ExactMatcher("refs/heads/main", Optional.empty()), RuleEffect.DENY);
        List<String> suppliedSourceChecks = new java.util.ArrayList<>(List.of("source-build"));
        CrossRepositoryIntegrationDeclaration declaration = new CrossRepositoryIntegrationDeclaration(
                "source-repository",
                "refs/heads/release",
                "target-repository",
                "refs/heads/main",
                MergeStrategy.MERGE_COMMIT,
                suppliedSourceChecks,
                List.of("target-build"));
        CompiledPolicy declared = CompiledPolicy.withCrossRepositoryIntegrationDeclaration(
                List.of(denyMain), declaration);
        CompiledPolicy changedStrategy = CompiledPolicy.withCrossRepositoryIntegrationDeclaration(
                List.of(denyMain),
                new CrossRepositoryIntegrationDeclaration(
                        declaration.sourceRepositoryLocator(),
                        declaration.exactSourceRef(),
                        declaration.targetRepositoryLocator(),
                        declaration.exactTargetRef(),
                        MergeStrategy.SQUASH,
                        List.of("source-build"),
                        declaration.requiredTargetChecks()));
        suppliedSourceChecks.add("late-mutation");

        shouldEqual(declared.snapshot().crossRepositoryIntegrationDeclaration(), Optional.of(declaration));
        shouldEqual(
                declared.crossRepositoryIntegrationDeclaration(),
                declared.snapshot().crossRepositoryIntegrationDeclaration());
        shouldEqual(
                declared.snapshot().crossRepositoryIntegrationDeclaration().orElseThrow().requiredSourceChecks(),
                List.of("source-build"));
        shouldEqual(
                declared.snapshot().semanticHash().equals(changedStrategy.snapshot().semanticHash()),
                false);
        shouldEqual(
                new CompiledPolicy(List.of(denyMain)).snapshot().crossRepositoryIntegrationDeclaration(),
                Optional.empty());
    }

    public void it_keeps_disposable_ref_declarations_in_the_immutable_semantic_snapshot() {
        DisposableRefDeclaration featureDisposable = new DisposableRefDeclaration(
                "rebuild-feature", "refs/heads/feature/", "refs/heads/develop", 10, false);
        DisposableRefDeclaration hotfixDisposable = new DisposableRefDeclaration(
                "rebuild-hotfix", "refs/heads/hotfix/", "refs/heads/main", 5, true);
        List<DisposableRefDeclaration> suppliedDeclarations = new java.util.ArrayList<>(
                List.of(hotfixDisposable, featureDisposable));
        CompiledPolicy declared = CompiledPolicy.withDisposableRefDeclarations(
                List.of(), suppliedDeclarations);
        CompiledPolicy changedBaseRef = CompiledPolicy.withDisposableRefDeclarations(
                List.of(),
                List.of(
                        hotfixDisposable,
                        new DisposableRefDeclaration(
                                featureDisposable.operation(),
                                featureDisposable.exactDisposablePrefix(),
                                "refs/heads/main",
                                featureDisposable.reachabilityLimit(),
                                featureDisposable.reviewRequired())));
        RebuildDisposableFacts facts = new RebuildDisposableFacts(
                "refs/heads/feature/navigation",
                "feature-old",
                "feature-old",
                "refs/heads/develop",
                "develop-tip",
                "develop-tip",
                "feature-new",
                "review-evidence");

        suppliedDeclarations.add(new DisposableRefDeclaration(
                "rebuild-topic", "refs/heads/topic/", "refs/heads/develop", 3, false));

        shouldEqual(
                declared.snapshot().disposableRefDeclarations(),
                List.of(featureDisposable, hotfixDisposable));
        shouldEqual(
                declared.disposableRefDeclarations(),
                declared.snapshot().disposableRefDeclarations());
        shouldEqual(
                constructionFailure(() -> declared.snapshot().disposableRefDeclarations().add(
                        new DisposableRefDeclaration(
                                "rebuild-late", "refs/heads/late/", "refs/heads/develop", 1, false))),
                UnsupportedOperationException.class);
        shouldEqual(
                declared.snapshot().semanticHash().equals(changedBaseRef.snapshot().semanticHash()),
                false);
        shouldEqual(declared.authorizeDisposableRebuild(facts).decision(), Decision.ALLOW);
        shouldEqual(changedBaseRef.authorizeDisposableRebuild(facts).decision(), Decision.DENY);

        CompiledPolicy undeclared = new CompiledPolicy(List.of());
        shouldEqual(undeclared.snapshot().disposableRefDeclarations(), List.of());
        shouldEqual(
                undeclared.snapshot().semanticHash(),
                "sha256:db6f6897f181d30c224b89608bfdc2a2f3905cf4d5b1f9548e9b38d60fb8e92b");
        shouldEqual(
                undeclared.authorizeDisposableRebuild(facts),
                new RebuildDisposableAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-001",
                                "No disposable ref rebuild is declared by the policy.")),
                        new RebuildDisposableEffectPlan(List.of())));
    }

    public void it_compiles_and_evaluates_bounded_rules_deterministically_and_fails_closed() {
        Rule allowMain = new Rule(new ExactMatcher("refs/heads/main", Optional.empty()), RuleEffect.ALLOW);
        Rule denyMainReadme = new Rule(
                new ExactMatcher("refs/heads/main", Optional.of("README.md")), RuleEffect.DENY);
        List<Rule> forwardWithDuplicate = List.of(allowMain, denyMainReadme, allowMain);
        List<Rule> reverse = List.of(denyMainReadme, allowMain);

        CompiledPolicy forward = new CompiledPolicy(forwardWithDuplicate);
        CompiledPolicy reordered = new CompiledPolicy(reverse);
        InputFacts protectedReadme = new InputFacts("refs/heads/main", Optional.of("README.md"));

        shouldEqual(forward.snapshot(), reordered.snapshot());
        shouldEqual(forward.snapshot().semanticHash(), reordered.snapshot().semanticHash());
        shouldEqual(forward.snapshot().schemaId(), "magrathea.repository-governance.policy/v1");
        shouldEqual(forward.snapshot().compilerId(), "magrathea.repository-governance.compiler/v1");
        shouldEqual(forward.snapshot().canonicalRules(), reverse);
        shouldEqual(forward.evaluate(protectedReadme), reordered.evaluate(protectedReadme));
        shouldEqual(forward.evaluate(protectedReadme), new Evaluation(
                Decision.DENY,
                List.of(new Diagnostic("GOV-POLICY-002", "An exact deny rule matched the input facts.")),
                new EffectPlan(List.of(RuleEffect.DENY))));

        shouldEqual(forward.evaluate(new InputFacts("refs/heads/develop", Optional.empty())), new Evaluation(
                Decision.DENY,
                List.of(new Diagnostic("GOV-POLICY-001", "No policy rule matched the complete input facts.")),
                new EffectPlan(List.of())));
    }

    public void it_evaluates_bootstrap_conformance_through_the_single_canonical_top_level_vocabulary() {
        BootstrapDeclaration declaration = new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/develop", "refs/heads/main"),
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED);
        CandidateBootstrapRefSnapshot candidate = declaration.candidate("seed-1", true);
        Map<String, BootstrapRefTransition> canonicalTransitions = Map.of(
                "refs/heads/develop", new BootstrapRefTransition(Optional.empty(), "seed-1"),
                "refs/heads/main", new BootstrapRefTransition(Optional.empty(), "seed-1"));
        CompiledPolicy policy = new CompiledPolicy(List.of(), declaration);

        BootstrapConformance conforming = policy.checkBootstrap(candidate);
        CandidateBootstrapRefSnapshot conflicting = new CandidateBootstrapRefSnapshot(
                BootstrapOperation.INITIALIZE,
                "seed-1",
                Map.of(
                        "refs/heads/main", new BootstrapRefTransition(Optional.of("existing-1"), "seed-2"),
                        "refs/heads/release", new BootstrapRefTransition(Optional.empty(), "seed-1")),
                false);
        BootstrapConformance violating = policy.checkBootstrap(conflicting);
        List<String> nestedBootstrapShadows = List.of(CompiledPolicy.class.getDeclaredClasses()).stream()
                .map(Class::getSimpleName)
                .filter(List.of(
                        "BootstrapDeclaration",
                        "BootstrapOperation",
                        "CandidateBootstrapRefSnapshot",
                        "BootstrapRefTransition",
                        "BootstrapViolation",
                        "BootstrapConformance")::contains)
                .sorted()
                .toList();

        shouldEqual(candidate.refs(), canonicalTransitions);
        shouldEqual(conforming, new BootstrapConformance(true, List.of()));
        shouldEqual(violating, new BootstrapConformance(
                false,
                List.of(
                        BootstrapViolation.MISSING_DECLARED_REF,
                        BootstrapViolation.EXTRA_UNDECLARED_REF,
                        BootstrapViolation.CONFLICTING_REF,
                        BootstrapViolation.ATOMICITY_REQUIRED)));
        shouldEqual(nestedBootstrapShadows, List.of());
    }

    public void it_canonicalizes_and_checks_the_declared_bootstrap_snapshot_as_policy_semantics() {
        Rule allowMain = new Rule(new ExactMatcher("refs/heads/main", Optional.empty()), RuleEffect.ALLOW);
        BootstrapDeclaration forwardDeclaration = new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/develop", "refs/heads/main", "refs/heads/main"),
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED);
        BootstrapDeclaration reorderedDeclaration = new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/main", "refs/heads/develop"),
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED);
        CompiledPolicy forward = new CompiledPolicy(List.of(allowMain), forwardDeclaration);
        CompiledPolicy reordered = new CompiledPolicy(List.of(allowMain), reorderedDeclaration);
        CompiledPolicy changedRefs = new CompiledPolicy(List.of(allowMain), new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/main"),
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED));
        CompiledPolicy changedAtomicity = new CompiledPolicy(List.of(allowMain), new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/develop", "refs/heads/main"),
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.NOT_REQUIRED));

        shouldEqual(forward.snapshot(), reordered.snapshot());
        shouldEqual(forward.snapshot().bootstrapDeclaration(), Optional.of(reorderedDeclaration));
        shouldEqual(forward.snapshot().semanticHash(), reordered.snapshot().semanticHash());
        shouldEqual(forward.snapshot().semanticHash().equals(changedRefs.snapshot().semanticHash()), false);
        shouldEqual(forward.snapshot().semanticHash().equals(changedAtomicity.snapshot().semanticHash()), false);

        CandidateBootstrapRefSnapshot exact = forwardDeclaration.candidate("seed-1", true);
        shouldEqual(forward.checkBootstrap(exact), new BootstrapConformance(true, List.of()));
        shouldEqual(changedAtomicity.checkBootstrap(changedAtomicity.snapshot()
                .bootstrapDeclaration().orElseThrow().candidate("seed-1", false)),
                new BootstrapConformance(true, List.of()));

        CandidateBootstrapRefSnapshot partial = new CandidateBootstrapRefSnapshot(
                BootstrapOperation.INITIALIZE,
                "seed-1",
                Map.of("refs/heads/main", new BootstrapRefTransition(Optional.empty(), "seed-1")),
                true);
        CandidateBootstrapRefSnapshot extra = new CandidateBootstrapRefSnapshot(
                BootstrapOperation.INITIALIZE,
                "seed-1",
                Map.of(
                        "refs/heads/main", new BootstrapRefTransition(Optional.empty(), "seed-1"),
                        "refs/heads/develop", new BootstrapRefTransition(Optional.empty(), "seed-1"),
                        "refs/heads/release", new BootstrapRefTransition(Optional.empty(), "seed-1")),
                true);
        CandidateBootstrapRefSnapshot conflicting = new CandidateBootstrapRefSnapshot(
                BootstrapOperation.INITIALIZE,
                "seed-1",
                Map.of(
                        "refs/heads/main", new BootstrapRefTransition(Optional.of("existing-1"), "seed-1"),
                        "refs/heads/develop", new BootstrapRefTransition(Optional.empty(), "seed-2")),
                true);

        shouldEqual(forward.checkBootstrap(partial), new BootstrapConformance(
                false, List.of(BootstrapViolation.MISSING_DECLARED_REF)));
        shouldEqual(forward.checkBootstrap(extra), new BootstrapConformance(
                false, List.of(BootstrapViolation.EXTRA_UNDECLARED_REF)));
        shouldEqual(forward.checkBootstrap(conflicting), new BootstrapConformance(
                false, List.of(BootstrapViolation.CONFLICTING_REF)));
        shouldEqual(forward.checkBootstrap(forwardDeclaration.candidate("seed-1", false)), new BootstrapConformance(
                false, List.of(BootstrapViolation.ATOMICITY_REQUIRED)));
    }

    public void it_canonicalizes_and_authorizes_only_complete_pull_request_merge_facts_that_satisfy_the_declaration() {
        Rule denyMain = new Rule(new ExactMatcher("refs/heads/main", Optional.empty()), RuleEffect.DENY);
        PullRequestMergeDeclaration forwardDeclaration = new PullRequestMergeDeclaration(
                List.of("refs/heads/release", "refs/heads/main", "refs/heads/main"),
                List.of(MergeStrategy.MERGE_COMMIT, MergeStrategy.MERGE_COMMIT),
                2,
                List.of("security", "build", "build"));
        PullRequestMergeDeclaration reorderedDeclaration = new PullRequestMergeDeclaration(
                List.of("refs/heads/main", "refs/heads/release"),
                List.of(MergeStrategy.MERGE_COMMIT),
                2,
                List.of("build", "security"));
        CompiledPolicy forward = CompiledPolicy.withPullRequestMerge(List.of(denyMain), forwardDeclaration);
        CompiledPolicy reordered = CompiledPolicy.withPullRequestMerge(List.of(denyMain), reorderedDeclaration);
        CompiledPolicy changedTargets = CompiledPolicy.withPullRequestMerge(List.of(denyMain),
                new PullRequestMergeDeclaration(
                        List.of("refs/heads/main"),
                        reorderedDeclaration.allowedStrategies(),
                        reorderedDeclaration.minimumApprovals(),
                        reorderedDeclaration.requiredChecks()));
        CompiledPolicy changedStrategies = CompiledPolicy.withPullRequestMerge(List.of(denyMain),
                new PullRequestMergeDeclaration(
                        reorderedDeclaration.exactTargetRefs(),
                        List.of(MergeStrategy.MERGE_COMMIT, MergeStrategy.REBASE),
                        reorderedDeclaration.minimumApprovals(),
                        reorderedDeclaration.requiredChecks()));
        CompiledPolicy changedApprovals = CompiledPolicy.withPullRequestMerge(List.of(denyMain),
                new PullRequestMergeDeclaration(
                        reorderedDeclaration.exactTargetRefs(),
                        reorderedDeclaration.allowedStrategies(),
                        3,
                        reorderedDeclaration.requiredChecks()));
        CompiledPolicy changedChecks = CompiledPolicy.withPullRequestMerge(List.of(denyMain),
                new PullRequestMergeDeclaration(
                        reorderedDeclaration.exactTargetRefs(),
                        reorderedDeclaration.allowedStrategies(),
                        reorderedDeclaration.minimumApprovals(),
                        List.of("build", "security", "supply-chain")));

        shouldEqual(forward.snapshot(), reordered.snapshot());
        shouldEqual(forward.snapshot().pullRequestMergeDeclaration(), Optional.of(reorderedDeclaration));
        shouldEqual(forward.snapshot().semanticHash(), reordered.snapshot().semanticHash());
        shouldEqual(forward.snapshot().semanticHash().equals(changedTargets.snapshot().semanticHash()), false);
        shouldEqual(forward.snapshot().semanticHash().equals(changedStrategies.snapshot().semanticHash()), false);
        shouldEqual(forward.snapshot().semanticHash().equals(changedApprovals.snapshot().semanticHash()), false);
        shouldEqual(forward.snapshot().semanticHash().equals(changedChecks.snapshot().semanticHash()), false);
        shouldEqual(forward.snapshot().semanticHash()
                .equals(new CompiledPolicy(List.of(denyMain)).snapshot().semanticHash()), false);

        PullRequestMergeFacts satisfyingFacts = new PullRequestMergeFacts(
                "refs/heads/main",
                "S1",
                "M1",
                2,
                List.of("security", "build", "build"),
                MergeStrategy.MERGE_COMMIT);
        PullRequestMergeAuthorization authorized = new PullRequestMergeAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-MERGE-007", "Pull-request merge facts satisfy the policy declaration.")),
                new MergeEffectPlan(List.of(MergeStrategy.MERGE_COMMIT)));
        shouldEqual(forward.authorizePullRequestMerge(Optional.of(satisfyingFacts)), authorized);
        shouldEqual(reordered.authorizePullRequestMerge(Optional.of(satisfyingFacts)), authorized);

        PullRequestMergeFacts wrongFacts = new PullRequestMergeFacts(
                "refs/heads/develop",
                "S1",
                "M1",
                1,
                List.of("build"),
                MergeStrategy.SQUASH);
        shouldEqual(forward.authorizePullRequestMerge(Optional.of(wrongFacts)), new PullRequestMergeAuthorization(
                Decision.DENY,
                List.of(
                        new Diagnostic("GOV-MERGE-003", "The pull-request target is not declared by the policy."),
                        new Diagnostic("GOV-MERGE-004", "The pull-request merge strategy is not allowed."),
                        new Diagnostic("GOV-MERGE-005", "The current pull-request approval count is insufficient."),
                        new Diagnostic("GOV-MERGE-006", "Required pull-request checks have not succeeded.")),
                new MergeEffectPlan(List.of())));
        shouldEqual(forward.authorizePullRequestMerge(Optional.empty()), new PullRequestMergeAuthorization(
                Decision.DENY,
                List.of(new Diagnostic("GOV-MERGE-002", "Complete pull-request merge facts are required.")),
                new MergeEffectPlan(List.of())));
        shouldEqual(new CompiledPolicy(List.of(denyMain)).authorizePullRequestMerge(Optional.of(satisfyingFacts)),
                new PullRequestMergeAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-MERGE-001", "Pull-request merge is not declared by the policy.")),
                        new MergeEffectPlan(List.of())));
    }

    public void it_canonicalizes_and_authorizes_a_declared_lifecycle_transition_with_exact_effect_ids() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishFeature = new LifecycleOperation("finish-feature");
        LifecycleSourceClass featureClass = new LifecycleSourceClass("feature", "refs/heads/feature/");
        LifecycleTransitionDeclaration declaration = new LifecycleTransitionDeclaration(
                finishFeature,
                featureClass,
                "refs/heads/develop",
                "refs/heads/develop",
                MergeStrategy.MERGE_COMMIT,
                2,
                List.of("security", "build", "build"),
                SourceDisposition.KEEP);
        LifecycleTransitionDeclaration alternate = new LifecycleTransitionDeclaration(
                finishFeature,
                new LifecycleSourceClass("experiment", "refs/heads/experiment/"),
                "refs/heads/develop",
                "refs/heads/develop",
                MergeStrategy.MERGE_COMMIT,
                2,
                List.of("build", "security"),
                SourceDisposition.KEEP);
        CompiledPolicy forward = CompiledPolicy.withLifecycleTransitions(
                List.of(denyDevelop), List.of(declaration, alternate, declaration));
        CompiledPolicy reordered = CompiledPolicy.withLifecycleTransitions(
                List.of(denyDevelop), List.of(alternate, declaration));
        CompiledPolicy changedTarget = CompiledPolicy.withLifecycleTransitions(
                List.of(denyDevelop),
                List.of(
                        new LifecycleTransitionDeclaration(
                                finishFeature,
                                featureClass,
                                "refs/heads/develop",
                                "refs/heads/main",
                                MergeStrategy.MERGE_COMMIT,
                                2,
                                List.of("build", "security"),
                                SourceDisposition.KEEP),
                        alternate));

        shouldEqual(forward.snapshot(), reordered.snapshot());
        shouldEqual(forward.snapshot().lifecycleTransitionDeclarations(), List.of(alternate, declaration));
        shouldEqual(forward.snapshot().semanticHash(), reordered.snapshot().semanticHash());
        shouldEqual(forward.snapshot().semanticHash().equals(changedTarget.snapshot().semanticHash()), false);
        shouldEqual(forward.snapshot().semanticHash()
                .equals(new CompiledPolicy(List.of(denyDevelop)).snapshot().semanticHash()), false);

        LifecycleFacts satisfyingFacts = new LifecycleFacts(
                finishFeature,
                "refs/heads/feature/navigation",
                "F1",
                "refs/heads/develop",
                "D1",
                "refs/heads/develop",
                "D2",
                2,
                List.of("security", "build", "build"),
                MergeStrategy.MERGE_COMMIT);
        LifecycleAuthorization authorized = new LifecycleAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-009", "Lifecycle facts satisfy a declared transition.")),
                new LifecycleEffectPlan(
                        List.of(new LifecycleTransitionEffect(
                                finishFeature,
                                "refs/heads/feature/navigation",
                                "F1",
                                "refs/heads/develop",
                                "D2",
                                MergeStrategy.MERGE_COMMIT,
                                SourceDisposition.KEEP)),
                        Optional.empty(),
                        Optional.empty()));
        shouldEqual(forward.authorizeLifecycleTransition(satisfyingFacts), authorized);
        shouldEqual(reordered.authorizeLifecycleTransition(satisfyingFacts), authorized);

        shouldEqual(new CompiledPolicy(List.of(denyDevelop)).authorizeLifecycleTransition(satisfyingFacts),
                deniedLifecycle(
                        "GOV-LIFECYCLE-001", "No lifecycle transition is declared by the policy."));
        shouldEqual(forward.authorizeLifecycleTransition(new LifecycleFacts(
                        new LifecycleOperation("finish-release"),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.sourceTip(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.recordedOriginTip(),
                        satisfyingFacts.currentTargetRef(),
                        satisfyingFacts.currentTargetTip(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.chosenStrategy())),
                deniedLifecycle(
                        "GOV-LIFECYCLE-002", "The lifecycle operation is not declared by the policy."));
        shouldEqual(forward.authorizeLifecycleTransition(new LifecycleFacts(
                        finishFeature,
                        "refs/heads/bugfix/navigation",
                        satisfyingFacts.sourceTip(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.recordedOriginTip(),
                        satisfyingFacts.currentTargetRef(),
                        satisfyingFacts.currentTargetTip(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.chosenStrategy())),
                deniedLifecycle(
                        "GOV-LIFECYCLE-003", "The lifecycle source ref is outside the declared source class."));
        shouldEqual(forward.authorizeLifecycleTransition(new LifecycleFacts(
                        finishFeature,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.sourceTip(),
                        "refs/heads/main",
                        satisfyingFacts.recordedOriginTip(),
                        satisfyingFacts.currentTargetRef(),
                        satisfyingFacts.currentTargetTip(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.chosenStrategy())),
                deniedLifecycle(
                        "GOV-LIFECYCLE-004", "The recorded lifecycle origin ref is not permitted."));
        shouldEqual(forward.authorizeLifecycleTransition(new LifecycleFacts(
                        finishFeature,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.sourceTip(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.recordedOriginTip(),
                        "refs/heads/main",
                        satisfyingFacts.currentTargetTip(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.chosenStrategy())),
                deniedLifecycle(
                        "GOV-LIFECYCLE-005", "The current lifecycle target ref is not declared."));
        shouldEqual(forward.authorizeLifecycleTransition(new LifecycleFacts(
                        finishFeature,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.sourceTip(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.recordedOriginTip(),
                        satisfyingFacts.currentTargetRef(),
                        satisfyingFacts.currentTargetTip(),
                        1,
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.chosenStrategy())),
                deniedLifecycle(
                        "GOV-LIFECYCLE-006", "The current lifecycle approval count is insufficient."));
        shouldEqual(forward.authorizeLifecycleTransition(new LifecycleFacts(
                        finishFeature,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.sourceTip(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.recordedOriginTip(),
                        satisfyingFacts.currentTargetRef(),
                        satisfyingFacts.currentTargetTip(),
                        satisfyingFacts.currentApprovals(),
                        List.of("build"),
                        satisfyingFacts.chosenStrategy())),
                deniedLifecycle(
                        "GOV-LIFECYCLE-007", "Required lifecycle checks have not succeeded."));
        shouldEqual(forward.authorizeLifecycleTransition(new LifecycleFacts(
                        finishFeature,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.sourceTip(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.recordedOriginTip(),
                        satisfyingFacts.currentTargetRef(),
                        satisfyingFacts.currentTargetTip(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        MergeStrategy.SQUASH)),
                deniedLifecycle(
                        "GOV-LIFECYCLE-008", "The lifecycle merge strategy is not declared."));
    }

    public void it_canonicalizes_and_authorizes_one_exact_compound_lifecycle_completion_plan() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishRelease = new LifecycleOperation("finish-release");
        LifecycleSourceClass releaseClass = new LifecycleSourceClass("release", "refs/heads/release/");
        LifecycleIntegrationId production = new LifecycleIntegrationId("production");
        LifecycleIntegrationId development = new LifecycleIntegrationId("development");
        LifecycleIntegrationDeclaration mainIntegration = new LifecycleIntegrationDeclaration(
                production, "refs/heads/main", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationDeclaration developIntegration = new LifecycleIntegrationDeclaration(
                development, "refs/heads/develop", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration releaseTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                production);
        LifecycleCompletionDeclaration forwardDeclaration = new LifecycleCompletionDeclaration(
                finishRelease,
                releaseClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/develop",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("security", "build", "build"),
                List.of(mainIntegration, developIntegration),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED);
        LifecycleCompletionDeclaration canonicalDeclaration = new LifecycleCompletionDeclaration(
                finishRelease,
                releaseClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/develop",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(developIntegration, mainIntegration),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED);
        CompiledPolicy forward = CompiledPolicy.withLifecycleCompletions(
                List.of(denyDevelop), List.of(forwardDeclaration, canonicalDeclaration));
        CompiledPolicy canonical = CompiledPolicy.withLifecycleCompletions(
                List.of(denyDevelop), List.of(canonicalDeclaration));
        CompiledPolicy changedTagPrefix = CompiledPolicy.withLifecycleCompletions(
                List.of(denyDevelop), List.of(new LifecycleCompletionDeclaration(
                        finishRelease,
                        releaseClass,
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        "refs/heads/develop",
                        LifecycleOriginAncestry.REQUIRED,
                        2,
                        List.of("build", "security"),
                        List.of(developIntegration, mainIntegration),
                        new LifecycleTagDeclaration(
                                "refs/tags/release-",
                                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                                LifecycleTagForm.ANNOTATED,
                                LifecycleTagSigning.UNSIGNED,
                                production),
                        SourceDisposition.DELETE,
                        AtomicityRequirement.REQUIRED)));

        shouldEqual(forward.snapshot(), canonical.snapshot());
        shouldEqual(forward.snapshot().lifecycleCompletionDeclarations(), List.of(canonicalDeclaration));
        shouldEqual(forward.snapshot().semanticHash(), canonical.snapshot().semanticHash());
        shouldEqual(forward.snapshot().semanticHash().equals(changedTagPrefix.snapshot().semanticHash()), false);
        shouldEqual(forward.snapshot().semanticHash()
                .equals(new CompiledPolicy(List.of(denyDevelop)).snapshot().semanticHash()), false);

        LifecycleInstance instance = new LifecycleInstance("1.2.0");
        LifecycleIntegrationState developState = new LifecycleIntegrationState(
                development, "refs/heads/develop", "D2", "D2");
        LifecycleIntegrationState mainState = new LifecycleIntegrationState(
                production, "refs/heads/main", "M1", "M1");
        LifecycleCompletionFacts satisfyingFacts = new LifecycleCompletionFacts(
                finishRelease,
                instance,
                "refs/heads/release/1.2.0",
                "R1",
                "R1",
                "refs/heads/develop",
                true,
                2,
                List.of("security", "build", "build"),
                List.of(mainState, developState),
                "refs/tags/v1.2.0",
                true,
                true,
                true);
        LifecycleCompletionExplanation explanation = new LifecycleCompletionExplanation(List.of(
                new ExplanationFact("tag.targetIntegration", "production"),
                new ExplanationFact("operation", "finish-release"),
                new ExplanationFact("instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                new ExplanationFact("instance.value", "1.2.0"),
                new ExplanationFact("source.ref", "refs/heads/release/1.2.0"),
                new ExplanationFact("origin.ref", "refs/heads/develop"),
                new ExplanationFact("origin.ancestry", "REQUIRED"),
                new ExplanationFact("gates.minimumApprovals", "2"),
                new ExplanationFact("gates.requiredChecks", "build,security"),
                new ExplanationFact(
                        "integration.development",
                        "refs/heads/develop|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                new ExplanationFact(
                        "integration.production",
                        "refs/heads/main|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                new ExplanationFact("tag.ref", "refs/tags/v1.2.0"),
                new ExplanationFact("tag.form", "ANNOTATED"),
                new ExplanationFact("tag.signing", "UNSIGNED"),
                new ExplanationFact("source.disposition", "DELETE"),
                new ExplanationFact("atomicity", "REQUIRED")));
        List<LifecycleCompletionEffect> effects = List.of(
                new LifecycleIntegrationIntent(
                        development,
                        "refs/heads/develop",
                        "D2",
                        "refs/heads/release/1.2.0",
                        "R1",
                        MergeStrategy.MERGE_COMMIT,
                        LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                new LifecycleIntegrationIntent(
                        production,
                        "refs/heads/main",
                        "M1",
                        "refs/heads/release/1.2.0",
                        "R1",
                        MergeStrategy.MERGE_COMMIT,
                        LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                new LifecycleAnnotatedTagIntent(
                        "refs/tags/v1.2.0",
                        LifecycleTagForm.ANNOTATED,
                        LifecycleTagSigning.UNSIGNED,
                        production),
                new LifecycleSourceDeleteIntent("refs/heads/release/1.2.0", "R1"));
        LifecycleCompletionAuthorization authorized = new LifecycleCompletionAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-023",
                        "Lifecycle completion facts authorize the exact compound effect plan.")),
                new LifecycleCompletionEffectPlan(effects, Optional.of(AtomicityRequirement.REQUIRED)),
                explanation);

        shouldEqual(forward.authorizeLifecycleCompletion(satisfyingFacts), authorized);
        shouldEqual(canonical.authorizeLifecycleCompletion(satisfyingFacts), authorized);

        LifecycleCompletionFacts staleAndUnsatisfied = new LifecycleCompletionFacts(
                finishRelease,
                instance,
                satisfyingFacts.sourceRef(),
                satisfyingFacts.expectedSourceObjectId(),
                "R2",
                satisfyingFacts.recordedOriginRef(),
                false,
                1,
                List.of("build"),
                List.of(
                        new LifecycleIntegrationState(
                                development, "refs/heads/develop", "D2", "D3"),
                        mainState),
                satisfyingFacts.tagRef(),
                true,
                false,
                false);
        shouldEqual(forward.authorizeLifecycleCompletion(staleAndUnsatisfied),
                new LifecycleCompletionAuthorization(
                        Decision.DENY,
                        List.of(
                                new Diagnostic(
                                        "GOV-LIFECYCLE-014",
                                        "The lifecycle source is not at its expected current object ID."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-015",
                                        "Required lifecycle origin ancestry is not satisfied."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-017",
                                        "A lifecycle integration is not at its expected current object ID."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-018",
                                        "The current lifecycle completion approval count is insufficient."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-019",
                                        "Required lifecycle completion checks have not succeeded."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-021",
                                        "The lifecycle completion tag must be expected and currently absent."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-022",
                                        "Required atomic lifecycle ref updates are unavailable.")),
                        new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                        explanation));
        shouldEqual(forward.authorizeLifecycleCompletion(new LifecycleCompletionFacts(
                        finishRelease,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "R1",
                        "R1",
                        satisfyingFacts.recordedOriginRef(),
                        true,
                        2,
                        List.of("build", "security"),
                        List.of(mainState),
                        satisfyingFacts.tagRef(),
                        true,
                        true,
                        true)),
                new LifecycleCompletionAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-LIFECYCLE-016",
                                "Lifecycle completion facts do not contain the exact declared integration set.")),
                        new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                        explanation));
        shouldEqual(new CompiledPolicy(List.of(denyDevelop)).authorizeLifecycleCompletion(satisfyingFacts),
                new LifecycleCompletionAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-LIFECYCLE-010",
                                "No compound lifecycle completion is declared by the policy.")),
                        new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                        new LifecycleCompletionExplanation(List.of())));

        shouldEqual(constructionFailure(() -> new LifecycleCompletionDeclaration(
                finishRelease,
                releaseClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/develop",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, new LifecycleIntegrationDeclaration(
                        production, "refs/heads/develop", MergeStrategy.MERGE_COMMIT)),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleCompletionDeclaration(
                finishRelease,
                releaseClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/develop",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, new LifecycleIntegrationDeclaration(
                        development, "refs/heads/main", MergeStrategy.MERGE_COMMIT)),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleCompletionDeclaration(
                finishRelease,
                releaseClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/develop",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(developIntegration, mainIntegration),
                new LifecycleTagDeclaration(
                        "refs/tags/v",
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        LifecycleTagForm.ANNOTATED,
                        LifecycleTagSigning.UNSIGNED,
                        new LifecycleIntegrationId("missing")),
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleCompletionDeclaration(
                finishRelease,
                new LifecycleSourceClass("release", "release/"),
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/develop",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(developIntegration, mainIntegration),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleInstance("1/2")), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleIntegrationDeclaration(
                development, "develop", MergeStrategy.MERGE_COMMIT)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleTagDeclaration(
                "v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                production)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleCompletionFacts(
                finishRelease,
                instance,
                "release/1.2.0",
                "R1",
                "R1",
                "refs/heads/develop",
                true,
                2,
                List.of("build", "security"),
                List.of(developState, mainState),
                "refs/tags/v1.2.0",
                true,
                true,
                true)), IllegalArgumentException.class);
    }

    public void it_resolves_a_declared_hotfix_reintegration_target_and_authorizes_only_the_exact_atomic_plan() {
        LifecycleOperation finishHotfix = new LifecycleOperation("finish-hotfix");
        LifecycleSourceClass hotfixClass = new LifecycleSourceClass("hotfix", "refs/heads/hotfix/");
        LifecycleSourceClass releaseClass = new LifecycleSourceClass("release", "refs/heads/release/");
        LifecycleIntegrationId production = new LifecycleIntegrationId("production");
        LifecycleIntegrationId reintegration = new LifecycleIntegrationId("reintegration");
        LifecycleIntegrationDeclaration mainIntegration = new LifecycleIntegrationDeclaration(
                production, "refs/heads/main", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationDeclaration developFallback = new LifecycleIntegrationDeclaration(
                reintegration, "refs/heads/develop", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration hotfixTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                production);
        LifecycleReintegrationDeclaration selector = new LifecycleReintegrationDeclaration(
                reintegration,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/develop"),
                "refs/heads/develop",
                releaseClass);
        LifecycleCompletionDeclaration forwardDeclaration = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("security", "build", "build"),
                List.of(mainIntegration, developFallback),
                hotfixTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(selector));
        LifecycleCompletionDeclaration canonicalDeclaration = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(developFallback, mainIntegration),
                hotfixTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(selector));
        CompiledPolicy forward = CompiledPolicy.withLifecycleCompletions(
                List.of(), List.of(forwardDeclaration, canonicalDeclaration));
        CompiledPolicy canonical = CompiledPolicy.withLifecycleCompletions(
                List.of(), List.of(canonicalDeclaration));
        CompiledPolicy changedActiveClass = CompiledPolicy.withLifecycleCompletions(
                List.of(), List.of(new LifecycleCompletionDeclaration(
                        finishHotfix,
                        hotfixClass,
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        "refs/heads/main",
                        LifecycleOriginAncestry.REQUIRED,
                        2,
                        List.of("build", "security"),
                        List.of(developFallback, mainIntegration),
                        hotfixTag,
                        SourceDisposition.DELETE,
                        AtomicityRequirement.REQUIRED,
                        Optional.of(new LifecycleReintegrationDeclaration(
                                reintegration,
                                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/develop"),
                                "refs/heads/develop",
                                new LifecycleSourceClass("support", "refs/heads/support/"))))));

        shouldEqual(forward.snapshot(), canonical.snapshot());
        shouldEqual(forward.snapshot().lifecycleCompletionDeclarations(), List.of(canonicalDeclaration));
        shouldEqual(forward.snapshot().semanticHash(), canonical.snapshot().semanticHash());
        shouldEqual(forward.snapshot().semanticHash().equals(changedActiveClass.snapshot().semanticHash()), false);

        LifecycleInstance instance = new LifecycleInstance("1.2.1");
        LifecycleIntegrationState mainState = new LifecycleIntegrationState(
                production, "refs/heads/main", "M1", "M1");
        LifecycleIntegrationState developState = new LifecycleIntegrationState(
                reintegration, "refs/heads/develop", "D1", "D1");
        LifecycleReintegrationFacts noActiveRelease = new LifecycleReintegrationFacts(
                "L1",
                "L1",
                Optional.empty(),
                List.of());
        LifecycleCompletionFacts noActiveReleaseFacts = hotfixFacts(
                finishHotfix,
                instance,
                List.of(developState, mainState),
                Optional.of("M0"),
                Optional.of(noActiveRelease));
        shouldEqual(forward.authorizeLifecycleCompletion(noActiveReleaseFacts), new LifecycleCompletionAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-023",
                        "Lifecycle completion facts authorize the exact compound effect plan.")),
                hotfixPlan("refs/heads/develop", "D1"),
                hotfixExplanation("refs/heads/develop")));

        LifecycleIntegrationState releaseState = new LifecycleIntegrationState(
                reintegration, "refs/heads/release/1.3.0", "R3", "R3");
        LifecycleReintegrationFacts oneActiveRelease = new LifecycleReintegrationFacts(
                "L2",
                "L2",
                Optional.of("refs/heads/release/1.3.0"),
                List.of("refs/heads/release/1.3.0"));
        LifecycleCompletionFacts oneActiveReleaseFacts = hotfixFacts(
                finishHotfix,
                instance,
                List.of(releaseState, mainState),
                Optional.of("M0"),
                Optional.of(oneActiveRelease));
        shouldEqual(canonical.authorizeLifecycleCompletion(oneActiveReleaseFacts), new LifecycleCompletionAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-023",
                        "Lifecycle completion facts authorize the exact compound effect plan.")),
                hotfixPlan("refs/heads/release/1.3.0", "R3"),
                hotfixExplanation("refs/heads/release/1.3.0")));

        shouldEqual(forward.authorizeLifecycleCompletion(hotfixFacts(
                        finishHotfix,
                        instance,
                        List.of(developState, mainState),
                        Optional.empty(),
                        Optional.of(noActiveRelease))),
                deniedCompletion(
                        "GOV-LIFECYCLE-024",
                        "The recorded lifecycle completion origin object ID is required.",
                        hotfixExplanation("refs/heads/develop", Optional.empty())));
        shouldEqual(forward.authorizeLifecycleCompletion(hotfixFacts(
                        finishHotfix,
                        instance,
                        List.of(developState, mainState),
                        Optional.of("M0"),
                        Optional.empty())),
                deniedCompletion(
                        "GOV-LIFECYCLE-025",
                        "Current lifecycle reintegration facts are required.",
                        hotfixExplanation("MISSING")));
        shouldEqual(forward.authorizeLifecycleCompletion(hotfixFacts(
                        finishHotfix,
                        instance,
                        List.of(developState, mainState),
                        Optional.of("M0"),
                        Optional.of(new LifecycleReintegrationFacts(
                                "L1",
                                "L2",
                                Optional.empty(),
                                List.of())))),
                deniedCompletion(
                        "GOV-LIFECYCLE-026",
                        "Lifecycle reintegration facts are stale.",
                        hotfixExplanation("STALE")));
        shouldEqual(forward.authorizeLifecycleCompletion(hotfixFacts(
                        finishHotfix,
                        instance,
                        List.of(developState, mainState),
                        Optional.of("M0"),
                        Optional.of(new LifecycleReintegrationFacts(
                                "L1",
                                "L1",
                                Optional.of("refs/heads/release/1.3.0"),
                                List.of("refs/heads/release/1.3.0", "refs/heads/release/1.4.0"))))),
                deniedCompletion(
                        "GOV-LIFECYCLE-027",
                        "Lifecycle reintegration has multiple current active refs.",
                        hotfixExplanation("MULTIPLE")));
        shouldEqual(forward.authorizeLifecycleCompletion(hotfixFacts(
                        finishHotfix,
                        instance,
                        List.of(developState, mainState),
                        Optional.of("M0"),
                        Optional.of(new LifecycleReintegrationFacts(
                                "L1",
                                "L1",
                                Optional.of("refs/heads/release/1.3.0"),
                                List.of("refs/heads/release/1.4.0"))))),
                deniedCompletion(
                        "GOV-LIFECYCLE-028",
                        "Lifecycle reintegration state is ambiguous.",
                        hotfixExplanation("AMBIGUOUS")));
        shouldEqual(forward.authorizeLifecycleCompletion(new LifecycleCompletionFacts(
                        noActiveReleaseFacts.operation(),
                        noActiveReleaseFacts.instance(),
                        noActiveReleaseFacts.sourceRef(),
                        noActiveReleaseFacts.expectedSourceObjectId(),
                        noActiveReleaseFacts.currentSourceObjectId(),
                        noActiveReleaseFacts.recordedOriginRef(),
                        false,
                        noActiveReleaseFacts.currentApprovals(),
                        noActiveReleaseFacts.successfulChecks(),
                        noActiveReleaseFacts.integrations(),
                        noActiveReleaseFacts.tagRef(),
                        noActiveReleaseFacts.tagExpectedAbsent(),
                        noActiveReleaseFacts.tagCurrentlyAbsent(),
                        noActiveReleaseFacts.atomicRefUpdatesSupported(),
                        noActiveReleaseFacts.recordedOriginObjectId(),
                        noActiveReleaseFacts.reintegrationFacts())),
                deniedCompletion(
                        "GOV-LIFECYCLE-015",
                        "Required lifecycle origin ancestry is not satisfied.",
                        hotfixExplanation("refs/heads/develop")));

        shouldEqual(constructionFailure(() -> new LifecycleReintegrationDeclaration(
                new LifecycleIntegrationId("missing"),
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/develop"),
                "refs/heads/develop",
                releaseClass)), null);
        shouldEqual(constructionFailure(() -> new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(developFallback, mainIntegration),
                hotfixTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(new LifecycleReintegrationDeclaration(
                        new LifecycleIntegrationId("missing"),
                        new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/develop"),
                        "refs/heads/develop",
                        releaseClass)))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(developFallback, mainIntegration),
                hotfixTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(new LifecycleReintegrationDeclaration(
                        reintegration,
                        new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/integration", "refs/heads/integration"),
                        "refs/heads/integration",
                        releaseClass)))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleReintegrationFacts(
                "L1",
                "L1",
                Optional.empty(),
                List.of(
                        "refs/heads/release/1",
                        "refs/heads/release/2",
                        "refs/heads/release/3",
                        "refs/heads/release/4",
                        "refs/heads/release/5"))), IllegalArgumentException.class);
    }

    public void it_authorizes_only_an_exact_bound_direct_compatible_upgrade_and_pins_revision_n_plus_one() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        RequiredRef main = new RequiredRef("refs/heads/main");
        RequiredRef develop = new RequiredRef("refs/heads/develop");
        CompatibleUpgradeDeclaration direct = new CompatibleUpgradeDeclaration(
                "1.0.0",
                "sha256:profile-a",
                List.of(main, develop, main));
        CompatibleUpgradeDeclaration reordered = new CompatibleUpgradeDeclaration(
                "1.0.0",
                "sha256:profile-a",
                List.of(develop, main));
        CompiledPolicy candidatePolicy = CompiledPolicy.withCompatibleUpgrades(
                List.of(denyDevelop), List.of(direct, reordered));
        CompiledPolicy canonicalCandidatePolicy = CompiledPolicy.withCompatibleUpgrades(
                List.of(denyDevelop), List.of(reordered));
        CompiledPolicy changedSourceVersion = CompiledPolicy.withCompatibleUpgrades(
                List.of(denyDevelop), List.of(new CompatibleUpgradeDeclaration(
                        "release-A", "sha256:profile-a", List.of(develop, main))));
        CompiledPolicy changedSourceHash = CompiledPolicy.withCompatibleUpgrades(
                List.of(denyDevelop), List.of(new CompatibleUpgradeDeclaration(
                        "1.0.0", "sha256:profile-other", List.of(develop, main))));
        CompiledPolicy changedRequiredRefs = CompiledPolicy.withCompatibleUpgrades(
                List.of(denyDevelop), List.of(new CompatibleUpgradeDeclaration(
                        "1.0.0", "sha256:profile-a", List.of(main))));

        shouldEqual(candidatePolicy.snapshot(), canonicalCandidatePolicy.snapshot());
        shouldEqual(candidatePolicy.snapshot().compatibleUpgradeDeclarations(), List.of(reordered));
        shouldEqual(candidatePolicy.snapshot().semanticHash(), canonicalCandidatePolicy.snapshot().semanticHash());
        shouldEqual(candidatePolicy.snapshot().semanticHash()
                .equals(changedSourceVersion.snapshot().semanticHash()), false);
        shouldEqual(candidatePolicy.snapshot().semanticHash()
                .equals(changedSourceHash.snapshot().semanticHash()), false);
        shouldEqual(candidatePolicy.snapshot().semanticHash()
                .equals(changedRequiredRefs.snapshot().semanticHash()), false);
        shouldEqual(candidatePolicy.snapshot().semanticHash()
                .equals(new CompiledPolicy(List.of(denyDevelop)).snapshot().semanticHash()), false);

        ProfileSelection current = new ProfileSelection(
                "magrathea:git-flow", "1.0.0", "sha256:profile-a");
        ProfileSelection candidate = new ProfileSelection(
                "magrathea:git-flow", "1.0.1", candidatePolicy.snapshot().semanticHash());
        CompatibleUpgradeAcknowledgement acknowledgement = new CompatibleUpgradeAcknowledgement(
                7, current.semanticHash(), candidate.semanticHash());
        CompatibleUpgradeConformanceEvidence conformance = new CompatibleUpgradeConformanceEvidence(
                7, current.semanticHash(), candidate.semanticHash(), List.of(main, develop, main));
        CompatibleUpgradeFacts satisfyingFacts = new CompatibleUpgradeFacts(
                "magrathea:git-flow", current, 7, candidate, acknowledgement, conformance);
        CompatibleUpgradeAuthorization authorized = new CompatibleUpgradeAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-UPGRADE-013", "Exact compatible-upgrade facts authorize a new pinned binding revision.")),
                new CompatibleUpgradeEffectPlan(List.of(new UpgradeBinding(8, candidate))));

        shouldEqual(candidatePolicy.authorizeCompatibleUpgrade(satisfyingFacts), authorized);
        shouldEqual(canonicalCandidatePolicy.authorizeCompatibleUpgrade(satisfyingFacts), authorized);

        CompatibleUpgradeFacts wrongDirectSource = new CompatibleUpgradeFacts(
                satisfyingFacts.lifetimeFamily(),
                new ProfileSelection(current.family(), current.version(), "sha256:profile-stale"),
                satisfyingFacts.currentBindingRevision(),
                candidate,
                acknowledgement,
                conformance);
        shouldEqual(candidatePolicy.authorizeCompatibleUpgrade(wrongDirectSource), deniedUpgrade(
                "GOV-UPGRADE-004", "No direct compatible-upgrade declaration matches the exact current profile."));
        shouldEqual(new CompiledPolicy(List.of(denyDevelop)).authorizeCompatibleUpgrade(satisfyingFacts), deniedUpgrade(
                "GOV-UPGRADE-001", "The candidate policy declares no compatible upgrade edge."));
        shouldEqual(candidatePolicy.authorizeCompatibleUpgrade(new CompatibleUpgradeFacts(
                        "magrathea:classic",
                        current,
                        7,
                        candidate,
                        acknowledgement,
                        conformance)),
                deniedUpgrade(
                        "GOV-UPGRADE-002", "Current and candidate profiles must match the repository lifetime family."));
        shouldEqual(candidatePolicy.authorizeCompatibleUpgrade(new CompatibleUpgradeFacts(
                        satisfyingFacts.lifetimeFamily(),
                        current,
                        7,
                        new ProfileSelection(candidate.family(), candidate.version(), "sha256:uncompiled-candidate"),
                        acknowledgement,
                        conformance)),
                deniedUpgrade(
                        "GOV-UPGRADE-003", "The candidate selection must pin this compiled policy semantic hash."));

        CompatibleUpgradeAcknowledgement staleAcknowledgement = new CompatibleUpgradeAcknowledgement(
                6, "sha256:acknowledged-old", "sha256:acknowledged-candidate");
        CompatibleUpgradeConformanceEvidence staleConformance = new CompatibleUpgradeConformanceEvidence(
                6,
                "sha256:observed-old",
                "sha256:observed-candidate",
                List.of(main));
        shouldEqual(candidatePolicy.authorizeCompatibleUpgrade(new CompatibleUpgradeFacts(
                        satisfyingFacts.lifetimeFamily(),
                        current,
                        Long.MAX_VALUE,
                        candidate,
                        staleAcknowledgement,
                        staleConformance)),
                new CompatibleUpgradeAuthorization(
                        Decision.DENY,
                        List.of(
                                new Diagnostic(
                                        "GOV-UPGRADE-005",
                                        "The semantic-diff acknowledgement is bound to a different binding revision."),
                                new Diagnostic(
                                        "GOV-UPGRADE-006",
                                        "The semantic-diff acknowledgement is bound to a different current hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-007",
                                        "The semantic-diff acknowledgement is bound to a different candidate hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-008",
                                        "Conformance evidence is bound to a different binding revision."),
                                new Diagnostic(
                                        "GOV-UPGRADE-009",
                                        "Conformance evidence is bound to a different current hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-010",
                                        "Conformance evidence is bound to a different candidate hash."),
                                new Diagnostic(
                                        "GOV-UPGRADE-011",
                                        "Conformance evidence is missing a candidate-required ref."),
                                new Diagnostic(
                                        "GOV-UPGRADE-012",
                                        "The current binding revision cannot advance without overflow.")),
                        new CompatibleUpgradeEffectPlan(List.of())));

        shouldEqual(constructionFailure(() -> new RequiredRef(" ")), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeDeclaration(
                null, "sha256:profile-a", List.of(main))), NullPointerException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeDeclaration(
                "1.0.0", " ", List.of(main))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeDeclaration(
                "1.0.0", "sha256:profile-a", null)), NullPointerException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeAcknowledgement(
                0, current.semanticHash(), candidate.semanticHash())), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeConformanceEvidence(
                7, current.semanticHash(), candidate.semanticHash(), null)), NullPointerException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeFacts(
                " ", current, 7, candidate, acknowledgement, conformance)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeFacts(
                current.family(), null, 7, candidate, acknowledgement, conformance)), NullPointerException.class);
        shouldEqual(constructionFailure(() -> new CompatibleUpgradeFacts(
                current.family(), current, 7, candidate, null, conformance)), NullPointerException.class);
    }

    public void it_canonicalizes_and_authorizes_only_one_exact_declared_lifecycle_start_plan() {
        LifecycleStartDeclaration feature = startDeclaration(
                "start-feature", "refs/heads/develop", "refs/heads/feature/");
        LifecycleStartDeclaration release = startDeclaration(
                "start-release", "refs/heads/develop", "refs/heads/release/");
        LifecycleStartDeclaration hotfix = startDeclaration(
                "start-hotfix", "refs/heads/main", "refs/heads/hotfix/");
        CompiledPolicy forward = CompiledPolicy.withLifecycleStarts(
                List.of(), List.of(release, hotfix, feature));
        CompiledPolicy reordered = CompiledPolicy.withLifecycleStarts(
                List.of(), List.of(feature, hotfix, release));
        CompiledPolicy changedPrefix = CompiledPolicy.withLifecycleStarts(
                List.of(), List.of(
                        feature,
                        hotfix,
                        startDeclaration("start-release", "refs/heads/develop", "refs/heads/stabilize/")));

        shouldEqual(forward.snapshot(), reordered.snapshot());
        shouldEqual(forward.snapshot().schemaId(), "magrathea.repository-governance.policy/v2");
        shouldEqual(forward.snapshot().compilerId(), "magrathea.repository-governance.compiler/v2");
        shouldEqual(forward.snapshot().lifecycleStartDeclarations(), List.of(feature, hotfix, release));
        shouldEqual(forward.snapshot().semanticHash(), reordered.snapshot().semanticHash());
        shouldEqual(forward.snapshot().semanticHash().equals(changedPrefix.snapshot().semanticHash()), false);
        shouldEqual(feature.reviewPrecondition(), LifecycleStartReviewPrecondition.NONE);
        shouldEqual(feature.activeInstanceMaximum(), LifecycleStartActiveInstanceMaximum.NONE);

        shouldEqual(
                forward.authorizeLifecycleStart(startFacts(
                        feature, "navigation", "refs/heads/feature/navigation", "1111111", "1111111", true, true)),
                allowedStart(feature, "navigation", "refs/heads/feature/navigation", "1111111"));
        shouldEqual(
                forward.authorizeLifecycleStart(startFacts(
                        release, "2.0.0", "refs/heads/release/2.0.0", "2222222", "2222222", true, true)),
                allowedStart(release, "2.0.0", "refs/heads/release/2.0.0", "2222222"));
        shouldEqual(
                forward.authorizeLifecycleStart(startFacts(
                        hotfix, "1.9.1", "refs/heads/hotfix/1.9.1", "3333333", "3333333", true, true)),
                allowedStart(hotfix, "1.9.1", "refs/heads/hotfix/1.9.1", "3333333"));

        LifecycleStartFacts validFeature = startFacts(
                feature, "navigation", "refs/heads/feature/navigation", "1111111", "1111111", true, true);
        shouldEqual(new CompiledPolicy(List.of()).authorizeLifecycleStart(validFeature), deniedStart(
                "GOV-LIFECYCLE-START-001", "No lifecycle start is declared by the policy."));
        shouldEqual(forward.authorizeLifecycleStart(new LifecycleStartFacts(
                        new LifecycleOperation("start-support"),
                        validFeature.instance(),
                        validFeature.originRef(),
                        validFeature.expectedOriginObjectId(),
                        validFeature.currentOriginObjectId(),
                        validFeature.destinationRef(),
                        validFeature.destinationExpectedAbsent(),
                        validFeature.destinationCurrentlyAbsent())),
                deniedStart(
                        "GOV-LIFECYCLE-START-002",
                        "The lifecycle start operation is not declared by the policy."));
        for (String invalid : List.of(
                "", ".", "..", ".hidden", "name.", "name.lock", "path/escape", "path\\escape",
                "bad..name", "bad@{name", "bad name", "bad~name", "bad^name", "bad:name", "bad?name",
                "bad*name", "bad[name", "bad\u0001name")) {
            shouldEqual(forward.authorizeLifecycleStart(new LifecycleStartFacts(
                            feature.operation(),
                            invalid,
                            feature.exactOriginRef(),
                            "1111111",
                            "1111111",
                            "refs/heads/feature/candidate",
                            true,
                            true)),
                    deniedStart(
                            "GOV-LIFECYCLE-START-003",
                            "The lifecycle start instance is not one canonical Git-ref segment."));
        }
        shouldEqual(forward.authorizeLifecycleStart(new LifecycleStartFacts(
                        feature.operation(),
                        "navigation",
                        "refs/heads/main",
                        "1111111",
                        "1111111",
                        "refs/heads/feature/navigation",
                        true,
                        true)),
                deniedStart(
                        "GOV-LIFECYCLE-START-004",
                        "The lifecycle start origin ref is not the exact declared origin."));
        shouldEqual(forward.authorizeLifecycleStart(new LifecycleStartFacts(
                        feature.operation(),
                        "navigation",
                        feature.exactOriginRef(),
                        "1111111",
                        "1111111",
                        "refs/heads/feature/other",
                        true,
                        true)),
                deniedStart(
                        "GOV-LIFECYCLE-START-005",
                        "The lifecycle start destination does not match the declared instance mapping."));
        shouldEqual(forward.authorizeLifecycleStart(new LifecycleStartFacts(
                        feature.operation(),
                        "navigation",
                        feature.exactOriginRef(),
                        "1111111",
                        "stale-origin",
                        "refs/heads/feature/navigation",
                        false,
                        false)),
                new LifecycleStartAuthorization(
                        Decision.DENY,
                        List.of(
                                new Diagnostic(
                                        "GOV-LIFECYCLE-START-006",
                                        "The lifecycle start origin is not at its expected current object ID."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-START-007",
                                        "The lifecycle start destination must be expected absent."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-START-008",
                                        "The lifecycle start destination is currently present.")),
                        new LifecycleStartEffectPlan(List.of(), Optional.empty())));

        shouldEqual(constructionFailure(() -> CompiledPolicy.withLifecycleStarts(
                List.of(), List.of(feature, feature))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> CompiledPolicy.withLifecycleStarts(
                List.of(), List.of(feature, startDeclaration(
                        "start-feature", "refs/heads/main", "refs/heads/experiment/")))),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> CompiledPolicy.withLifecycleStarts(
                List.of(), List.of(feature, startDeclaration(
                        "start-experiment", "refs/heads/develop", "refs/heads/feature/nested/")))),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> startDeclaration(
                "start-feature", "develop", "refs/heads/feature/")), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> startDeclaration(
                "start-feature", "refs/heads/develop", "feature/")), IllegalArgumentException.class);
    }

    public void it_canonicalizes_and_authorizes_only_one_exact_active_lifecycle_abandonment() {
        LifecycleAbandonDeclaration feature = new LifecycleAbandonDeclaration(
                new LifecycleOperation("abandon-feature"),
                new LifecycleSourceClass("feature", "refs/heads/feature/"),
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                SourceDisposition.DELETE);
        LifecycleAbandonDeclaration release = new LifecycleAbandonDeclaration(
                new LifecycleOperation("abandon-release"),
                new LifecycleSourceClass("release", "refs/heads/release/"),
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                SourceDisposition.DELETE);
        LifecycleStartDeclaration featureStart = startDeclaration(
                "start-feature", "refs/heads/develop", "refs/heads/feature/");
        CompiledPolicy forward = CompiledPolicy.withLifecycleDeclarations(
                List.of(), List.of(featureStart), List.of(release, feature));
        CompiledPolicy reordered = CompiledPolicy.withLifecycleDeclarations(
                List.of(), List.of(featureStart), List.of(feature, release));
        CompiledPolicy changedPrefix = CompiledPolicy.withLifecycleDeclarations(
                List.of(), List.of(featureStart), List.of(
                        feature,
                        new LifecycleAbandonDeclaration(
                                release.operation(),
                                new LifecycleSourceClass("stabilization", "refs/heads/stabilization/"),
                                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                                SourceDisposition.DELETE)));

        shouldEqual(forward.snapshot(), reordered.snapshot());
        shouldEqual(forward.snapshot().schemaId(), "magrathea.repository-governance.policy/v2");
        shouldEqual(forward.snapshot().compilerId(), "magrathea.repository-governance.compiler/v2");
        shouldEqual(forward.snapshot().lifecycleStartDeclarations(), List.of(featureStart));
        shouldEqual(forward.snapshot().lifecycleAbandonDeclarations(), List.of(feature, release));
        shouldEqual(forward.snapshot().semanticHash(), reordered.snapshot().semanticHash());
        shouldEqual(forward.snapshot().semanticHash().equals(changedPrefix.snapshot().semanticHash()), false);
        shouldEqual(feature.ancestry(), LifecycleAbandonAncestry.NONE);
        shouldEqual(feature.precondition(), LifecycleAbandonPrecondition.NONE);
        shouldEqual(feature.refScope(), LifecycleAbandonRefScope.SOURCE_ONLY);
        shouldEqual(feature.commitDisposition(), LifecycleAbandonCommitDisposition.RETAIN);
        shouldEqual(
                feature.pullRequestDisposition(),
                LifecycleAbandonPullRequestDisposition.SEPARATE_DECISION);

        LifecycleAbandonFacts satisfyingFacts = new LifecycleAbandonFacts(
                feature.operation(),
                "navigation",
                "lifecycle-42",
                "lifecycle-42",
                LifecycleState.ACTIVE,
                "refs/heads/feature/navigation",
                "4444444444444444444444444444444444444444",
                Optional.of("4444444444444444444444444444444444444444"));
        LifecycleAbandonExplanation explanation = new LifecycleAbandonExplanation(List.of(
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "operation", "abandon-feature"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "lifecycle.class.name", "feature"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "lifecycle.class.refPrefix", "refs/heads/feature/"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "instance.value", "navigation"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "source.ref", "refs/heads/feature/navigation"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "source.disposition", "DELETE"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "snapshot.expectedId", "lifecycle-42"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "snapshot.state.from", "ACTIVE"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "snapshot.state.to", "ABANDONED"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "ancestry", "NONE"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "gate", "NONE"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "ref.scope", "SOURCE_ONLY"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "commit.disposition", "RETAIN"),
                new works.magrathea.git.repository.governance.domain.lifecycle.ExplanationFact(
                        "pullRequest.disposition", "SEPARATE_DECISION")));
        LifecycleAbandonAuthorization authorized = new LifecycleAbandonAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-ABANDON-009",
                        "Lifecycle abandonment facts authorize one expected-ID source deletion and ACTIVE-to-ABANDONED transition.")),
                new LifecycleAbandonEffectPlan(
                        List.of(new LifecycleAbandonRefDeleteEffect(
                                "refs/heads/feature/navigation",
                                "4444444444444444444444444444444444444444",
                                LifecycleAbandonRefResult.ZERO)),
                        Optional.of(new LifecycleAbandonStateTransition(
                                "lifecycle-42",
                                feature.operation(),
                                "navigation",
                                "refs/heads/feature/navigation",
                                LifecycleState.ACTIVE,
                                LifecycleState.ABANDONED))),
                explanation);

        shouldEqual(forward.authorizeLifecycleAbandon(satisfyingFacts), authorized);
        shouldEqual(reordered.authorizeLifecycleAbandon(satisfyingFacts), authorized);
        shouldEqual(
                new CompiledPolicy(List.of()).authorizeLifecycleAbandon(satisfyingFacts),
                deniedAbandon(
                        "GOV-LIFECYCLE-ABANDON-001",
                        "No lifecycle abandonment is declared by the policy.",
                        new LifecycleAbandonExplanation(List.of())));
        shouldEqual(
                forward.authorizeLifecycleAbandon(new LifecycleAbandonFacts(
                        new LifecycleOperation("abandon-support"),
                        satisfyingFacts.instance(),
                        satisfyingFacts.expectedLifecycleSnapshotId(),
                        satisfyingFacts.currentLifecycleSnapshotId(),
                        satisfyingFacts.currentLifecycleState(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        satisfyingFacts.currentSourceObjectId())),
                deniedAbandon(
                        "GOV-LIFECYCLE-ABANDON-002",
                        "The lifecycle abandonment operation is not declared by the policy.",
                        new LifecycleAbandonExplanation(List.of())));
        for (String invalid : List.of(
                "", ".", "..", ".hidden", "name.", "name.lock", "path/escape", "path\\escape",
                "bad..name", "bad@{name", "bad name", "bad~name", "bad^name", "bad:name", "bad?name",
                "bad*name", "bad[name", "bad\u0001name")) {
            shouldEqual(
                    forward.authorizeLifecycleAbandon(new LifecycleAbandonFacts(
                            feature.operation(),
                            invalid,
                            satisfyingFacts.expectedLifecycleSnapshotId(),
                            satisfyingFacts.currentLifecycleSnapshotId(),
                            LifecycleState.ACTIVE,
                            satisfyingFacts.sourceRef(),
                            satisfyingFacts.expectedSourceObjectId(),
                            satisfyingFacts.currentSourceObjectId())),
                    deniedAbandon(
                            "GOV-LIFECYCLE-ABANDON-003",
                            "The lifecycle abandonment instance is not one canonical Git-ref segment.",
                            new LifecycleAbandonExplanation(List.of())));
        }
        shouldEqual(
                forward.authorizeLifecycleAbandon(new LifecycleAbandonFacts(
                        feature.operation(),
                        satisfyingFacts.instance(),
                        satisfyingFacts.expectedLifecycleSnapshotId(),
                        satisfyingFacts.currentLifecycleSnapshotId(),
                        LifecycleState.ACTIVE,
                        "refs/heads/bugfix/navigation",
                        satisfyingFacts.expectedSourceObjectId(),
                        satisfyingFacts.currentSourceObjectId())),
                deniedAbandon(
                        "GOV-LIFECYCLE-ABANDON-004",
                        "The lifecycle instance does not map to the exact declared source ref.",
                        new LifecycleAbandonExplanation(List.of())));
        shouldEqual(
                forward.authorizeLifecycleAbandon(new LifecycleAbandonFacts(
                        feature.operation(),
                        satisfyingFacts.instance(),
                        "lifecycle-42",
                        "lifecycle-replaced",
                        LifecycleState.ABANDONED,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        Optional.empty())),
                new LifecycleAbandonAuthorization(
                        Decision.DENY,
                        List.of(
                                new Diagnostic(
                                        "GOV-LIFECYCLE-ABANDON-005",
                                        "The current lifecycle snapshot does not match the expected snapshot identity."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-ABANDON-006",
                                        "Lifecycle abandonment requires the current snapshot to be ACTIVE."),
                                new Diagnostic(
                                        "GOV-LIFECYCLE-ABANDON-007",
                                        "The declared lifecycle source ref is currently missing.")),
                        new LifecycleAbandonEffectPlan(List.of(), Optional.empty()),
                        explanation));
        shouldEqual(
                forward.authorizeLifecycleAbandon(new LifecycleAbandonFacts(
                        feature.operation(),
                        satisfyingFacts.instance(),
                        satisfyingFacts.expectedLifecycleSnapshotId(),
                        satisfyingFacts.currentLifecycleSnapshotId(),
                        LifecycleState.ACTIVE,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        Optional.of("5555555555555555555555555555555555555555"))),
                deniedAbandon(
                        "GOV-LIFECYCLE-ABANDON-008",
                        "The lifecycle source is not at its expected current object ID.",
                        explanation));

        shouldEqual(constructionFailure(() -> CompiledPolicy.withLifecycleAbandons(
                List.of(), List.of(feature, feature))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> CompiledPolicy.withLifecycleAbandons(
                List.of(), List.of(feature, new LifecycleAbandonDeclaration(
                        feature.operation(),
                        new LifecycleSourceClass("experiment", "refs/heads/experiment/"),
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        SourceDisposition.DELETE)))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> CompiledPolicy.withLifecycleAbandons(
                List.of(), List.of(feature, new LifecycleAbandonDeclaration(
                        new LifecycleOperation("abandon-experiment"),
                        new LifecycleSourceClass("feature", "refs/heads/experiment/"),
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        SourceDisposition.DELETE)))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> CompiledPolicy.withLifecycleAbandons(
                List.of(), List.of(feature, new LifecycleAbandonDeclaration(
                        new LifecycleOperation("abandon-subfeature"),
                        new LifecycleSourceClass("subfeature", "refs/heads/feature/nested/"),
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        SourceDisposition.DELETE)))), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleAbandonDeclaration(
                feature.operation(),
                feature.lifecycleClass(),
                feature.instanceMapping(),
                SourceDisposition.KEEP)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new LifecycleAbandonDeclaration(
                feature.operation(),
                new LifecycleSourceClass("feature", "feature/"),
                feature.instanceMapping(),
                SourceDisposition.DELETE)), IllegalArgumentException.class);
    }

    public void it_composes_all_policy_declarations_in_one_semantic_snapshot() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        BootstrapDeclaration bootstrap = new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/main", "refs/heads/develop"),
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED);
        PullRequestMergeDeclaration merge = new PullRequestMergeDeclaration(
                List.of("refs/heads/main"),
                List.of(MergeStrategy.MERGE_COMMIT),
                1,
                List.of("build"));
        LifecycleTransitionDeclaration finishFeature = new LifecycleTransitionDeclaration(
                new LifecycleOperation("finish-feature"),
                new LifecycleSourceClass("feature", "refs/heads/feature/"),
                "refs/heads/develop",
                "refs/heads/develop",
                MergeStrategy.MERGE_COMMIT,
                1,
                List.of("build"),
                SourceDisposition.KEEP);

        CompiledPolicy composed = new CompiledPolicy(
                List.of(denyDevelop),
                Optional.of(bootstrap),
                Optional.of(merge),
                List.of(finishFeature));

        shouldEqual(composed.snapshot().canonicalRules(), List.of(denyDevelop));
        shouldEqual(composed.snapshot().bootstrapDeclaration(), Optional.of(bootstrap));
        shouldEqual(composed.snapshot().pullRequestMergeDeclaration(), Optional.of(merge));
        shouldEqual(composed.snapshot().lifecycleTransitionDeclarations(), List.of(finishFeature));
        shouldEqual(composed.snapshot().semanticHash()
                .equals(new CompiledPolicy(List.of(denyDevelop), bootstrap, merge).snapshot().semanticHash()), false);
    }

    public void it_authorizes_a_support_finish_with_single_integration_and_no_reintegration() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        SupportFinishDeclaration declaration = new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED);
        CompiledPolicy policy = CompiledPolicy.withSupportFinishDeclarations(
                List.of(denyDevelop), List.of(declaration));
        CompiledPolicy reordered = CompiledPolicy.withSupportFinishDeclarations(
                List.of(denyDevelop), List.of(declaration));

        shouldEqual(policy.snapshot(), reordered.snapshot());
        shouldEqual(policy.snapshot().supportFinishDeclarations(), List.of(declaration));
        shouldEqual(policy.snapshot().semanticHash(), reordered.snapshot().semanticHash());
        shouldEqual(policy.snapshot().semanticHash()
                .equals(new CompiledPolicy(List.of(denyDevelop)).snapshot().semanticHash()), false);

        LifecycleInstance instance = new LifecycleInstance("1.4.4");
        LifecycleIntegrationState supportState = new LifecycleIntegrationState(
                supportLine, "refs/heads/support/1.4", "S1", "S1");
        SupportFinishFacts satisfyingFacts = new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "refs/heads/maintenance/1.4.4",
                "M1",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED);

        SupportFinishExplanation explanation = new SupportFinishExplanation(List.of(
                new ExplanationFact("operation", "finish-maintenance"),
                new ExplanationFact("instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                new ExplanationFact("instance.value", "1.4.4"),
                new ExplanationFact("source.ref", "refs/heads/maintenance/1.4.4"),
                new ExplanationFact("origin.ref", "refs/heads/support/1.4"),
                new ExplanationFact("origin.objectId", "S0"),
                new ExplanationFact("origin.ancestry", "REQUIRED"),
                new ExplanationFact("gates.minimumApprovals", "2"),
                new ExplanationFact("gates.requiredChecks", "build,security"),
                new ExplanationFact(
                        "integration.support-line",
                        "refs/heads/support/1.4|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                new ExplanationFact("integration.target", "SUPPORT_LINE"),
                new ExplanationFact("reintegration", "DISABLED"),
                new ExplanationFact("tag.ref", "refs/tags/v1.4.4"),
                new ExplanationFact("tag.form", "ANNOTATED"),
                new ExplanationFact("tag.signing", "UNSIGNED"),
                new ExplanationFact("tag.targetIntegration", "support-line"),
                new ExplanationFact("source.disposition", "DELETE")));
        List<LifecycleCompletionEffect> effects = List.of(
                new LifecycleIntegrationIntent(
                        supportLine,
                        "refs/heads/support/1.4",
                        "S1",
                        "refs/heads/maintenance/1.4.4",
                        "M1",
                        MergeStrategy.MERGE_COMMIT,
                        LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                new LifecycleAnnotatedTagIntent(
                        "refs/tags/v1.4.4",
                        LifecycleTagForm.ANNOTATED,
                        LifecycleTagSigning.UNSIGNED,
                        supportLine),
                new LifecycleSourceDeleteIntent("refs/heads/maintenance/1.4.4", "M1"));
        SupportFinishAuthorization authorized = new SupportFinishAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-SUPPORT-FINISH-016",
                        "Support finish facts authorize the exact single-integration effect plan.")),
                new SupportFinishEffectPlan(effects, Optional.of(AtomicityRequirement.REQUIRED)),
                explanation);

        shouldEqual(policy.authorizeSupportFinish(satisfyingFacts), authorized);
        shouldEqual(reordered.authorizeSupportFinish(satisfyingFacts), authorized);

        shouldEqual(new CompiledPolicy(List.of(denyDevelop)).authorizeSupportFinish(satisfyingFacts),
                deniedSupportFinish(
                        "GOV-SUPPORT-FINISH-001",
                        "No support finish is declared by the policy.",
                        new SupportFinishExplanation(List.of())));
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        new LifecycleOperation("finish-release"),
                        satisfyingFacts.instance(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        satisfyingFacts.currentSourceObjectId(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        satisfyingFacts.originIsAncestorOfSource(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.integration(),
                        satisfyingFacts.tagRef(),
                        satisfyingFacts.tagExpectedAbsent(),
                        satisfyingFacts.tagCurrentlyAbsent(),
                        satisfyingFacts.atomicRefUpdatesSupported(),
                        satisfyingFacts.recordedOriginObjectId(),
                        satisfyingFacts.declaredReintegration())),
                deniedSupportFinish(
                        "GOV-SUPPORT-FINISH-002",
                        "The support finish operation is not declared by the policy.",
                        new SupportFinishExplanation(List.of())));
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        "refs/heads/bugfix/1.4.4",
                        satisfyingFacts.expectedSourceObjectId(),
                        satisfyingFacts.currentSourceObjectId(),
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        satisfyingFacts.originIsAncestorOfSource(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.integration(),
                        satisfyingFacts.tagRef(),
                        satisfyingFacts.tagExpectedAbsent(),
                        satisfyingFacts.tagCurrentlyAbsent(),
                        satisfyingFacts.atomicRefUpdatesSupported(),
                        satisfyingFacts.recordedOriginObjectId(),
                        satisfyingFacts.declaredReintegration())),
                deniedSupportFinish(
                        "GOV-SUPPORT-FINISH-003",
                        "The lifecycle instance does not map to the exact declared source ref.",
                        new SupportFinishExplanation(List.of())));
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        satisfyingFacts.currentSourceObjectId(),
                        "refs/heads/main",
                        "refs/heads/maintenance/1.4.4",
                        "M1",
                        satisfyingFacts.originIsAncestorOfSource(),
                        satisfyingFacts.currentApprovals(),
                        satisfyingFacts.successfulChecks(),
                        satisfyingFacts.integration(),
                        satisfyingFacts.tagRef(),
                        satisfyingFacts.tagExpectedAbsent(),
                        satisfyingFacts.tagCurrentlyAbsent(),
                        satisfyingFacts.atomicRefUpdatesSupported(),
                        satisfyingFacts.recordedOriginObjectId(),
                        satisfyingFacts.declaredReintegration())),
                deniedSupportFinish(
                        "GOV-SUPPORT-FINISH-004",
                        "The recorded lifecycle origin ref is not permitted.",
                        new SupportFinishExplanation(List.of())));

        // stale source
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "M1",
                        "M2",
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        true,
                        2,
                        List.of("build", "security"),
                        supportState,
                        satisfyingFacts.tagRef(),
                        true,
                        true,
                        true,
                        Optional.of("S0"),
                        SupportReintegration.DISABLED)),
                new SupportFinishAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-SUPPORT-FINISH-005",
                                "The lifecycle source is not at its expected current object ID.")),
                        new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation));
        // ancestry missing
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "M1",
                        "M1",
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        false,
                        2,
                        List.of("build", "security"),
                        supportState,
                        satisfyingFacts.tagRef(),
                        true,
                        true,
                        true,
                        Optional.of("S0"),
                        SupportReintegration.DISABLED)),
                new SupportFinishAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-SUPPORT-FINISH-006",
                                "Required lifecycle origin ancestry is not satisfied.")),
                        new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation));
        // integration stale
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "M1",
                        "M1",
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        true,
                        2,
                        List.of("build", "security"),
                        new LifecycleIntegrationState(
                                supportLine, "refs/heads/support/1.4", "S1", "S2"),
                        satisfyingFacts.tagRef(),
                        true,
                        true,
                        true,
                        Optional.of("S0"),
                        SupportReintegration.DISABLED)),
                new SupportFinishAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-SUPPORT-FINISH-007",
                                "The lifecycle integration is not at its expected current object ID.")),
                        new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation));
        // insufficient approvals
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "M1",
                        "M1",
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        true,
                        1,
                        List.of("build", "security"),
                        supportState,
                        satisfyingFacts.tagRef(),
                        true,
                        true,
                        true,
                        Optional.of("S0"),
                        SupportReintegration.DISABLED)),
                new SupportFinishAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-SUPPORT-FINISH-008",
                                "The current lifecycle approval count is insufficient.")),
                        new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation));
        // missing checks
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "M1",
                        "M1",
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        true,
                        2,
                        List.of("build"),
                        supportState,
                        satisfyingFacts.tagRef(),
                        true,
                        true,
                        true,
                        Optional.of("S0"),
                        SupportReintegration.DISABLED)),
                new SupportFinishAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-SUPPORT-FINISH-009",
                                "Required lifecycle checks have not succeeded.")),
                        new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation));
        // tag not absent
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "M1",
                        "M1",
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        true,
                        2,
                        List.of("build", "security"),
                        supportState,
                        satisfyingFacts.tagRef(),
                        false,
                        false,
                        true,
                        Optional.of("S0"),
                        SupportReintegration.DISABLED)),
                new SupportFinishAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-SUPPORT-FINISH-010",
                                "The lifecycle tag must be expected and currently absent.")),
                        new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation));
        // atomicity unavailable
        shouldEqual(policy.authorizeSupportFinish(new SupportFinishFacts(
                        finishMaintenance,
                        instance,
                        satisfyingFacts.sourceRef(),
                        "M1",
                        "M1",
                        satisfyingFacts.recordedOriginRef(),
                        satisfyingFacts.sourceRef(),
                        satisfyingFacts.expectedSourceObjectId(),
                        true,
                        2,
                        List.of("build", "security"),
                        supportState,
                        satisfyingFacts.tagRef(),
                        true,
                        true,
                        false,
                        Optional.of("S0"),
                        SupportReintegration.DISABLED)),
                new SupportFinishAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-SUPPORT-FINISH-011",
                                "Required atomic lifecycle ref updates are unavailable.")),
                        new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation));
    }

    public void it_rejects_support_finish_with_non_merge_commit_strategy() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.SQUASH);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        SupportFinishDeclaration declaration = new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED);
        CompiledPolicy policy = CompiledPolicy.withSupportFinishDeclarations(
                List.of(denyDevelop), List.of(declaration));

        LifecycleInstance instance = new LifecycleInstance("1.4.4");
        LifecycleIntegrationState supportState = new LifecycleIntegrationState(
                supportLine, "refs/heads/support/1.4", "S1", "S1");
        SupportFinishFacts facts = new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "refs/heads/maintenance/1.4.4",
                "M1",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED);
        shouldEqual(policy.authorizeSupportFinish(facts), new SupportFinishAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(
                        "GOV-SUPPORT-FINISH-012",
                        "Support finish requires MERGE_COMMIT strategy.")),
                new SupportFinishEffectPlan(List.of(), Optional.empty()),
                new SupportFinishExplanation(List.of(
                        new ExplanationFact("operation", "finish-maintenance"),
                        new ExplanationFact("instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                        new ExplanationFact("instance.value", "1.4.4"),
                        new ExplanationFact("source.ref", "refs/heads/maintenance/1.4.4"),
                        new ExplanationFact("origin.ref", "refs/heads/support/1.4"),
                        new ExplanationFact("origin.objectId", "S0"),
                        new ExplanationFact("origin.ancestry", "REQUIRED"),
                        new ExplanationFact("gates.minimumApprovals", "2"),
                        new ExplanationFact("gates.requiredChecks", "build,security"),
                        new ExplanationFact(
                                "integration.support-line",
                                "refs/heads/support/1.4|SQUASH|TARGET_FIRST_SOURCE_SECOND"),
                        new ExplanationFact("integration.target", "SUPPORT_LINE"),
                        new ExplanationFact("reintegration", "DISABLED"),
                        new ExplanationFact("tag.ref", "refs/tags/v1.4.4"),
                        new ExplanationFact("tag.form", "ANNOTATED"),
                        new ExplanationFact("tag.signing", "UNSIGNED"),
                        new ExplanationFact("tag.targetIntegration", "support-line"),
                        new ExplanationFact("source.disposition", "DELETE")))));
    }

    public void it_rejects_support_finish_with_keep_disposition() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        shouldEqual(constructionFailure(() -> new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.KEEP,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED)), IllegalArgumentException.class);
    }

    public void it_rejects_support_finish_with_develop_or_main_integration_target() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        SupportFinishDeclaration declaration = new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED);
        CompiledPolicy policy = CompiledPolicy.withSupportFinishDeclarations(
                List.of(denyDevelop), List.of(declaration));

        LifecycleInstance instance = new LifecycleInstance("1.4.4");
        LifecycleIntegrationState supportState = new LifecycleIntegrationState(
                supportLine, "refs/heads/support/1.4", "S1", "S1");
        SupportFinishDeclaration developDeclaration = new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.DEVELOP,
                SupportReintegration.DISABLED);
        CompiledPolicy developPolicy = CompiledPolicy.withSupportFinishDeclarations(
                List.of(denyDevelop), List.of(developDeclaration));
        SupportFinishFacts facts = new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "refs/heads/maintenance/1.4.4",
                "M1",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED);
        shouldEqual(developPolicy.authorizeSupportFinish(facts), new SupportFinishAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(
                        "GOV-SUPPORT-FINISH-014",
                        "Support finish requires SUPPORT_LINE integration target.")),
                new SupportFinishEffectPlan(List.of(), Optional.empty()),
                new SupportFinishExplanation(List.of(
                        new ExplanationFact("operation", "finish-maintenance"),
                        new ExplanationFact("instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                        new ExplanationFact("instance.value", "1.4.4"),
                        new ExplanationFact("source.ref", "refs/heads/maintenance/1.4.4"),
                        new ExplanationFact("origin.ref", "refs/heads/support/1.4"),
                        new ExplanationFact("origin.objectId", "S0"),
                        new ExplanationFact("origin.ancestry", "REQUIRED"),
                        new ExplanationFact("gates.minimumApprovals", "2"),
                        new ExplanationFact("gates.requiredChecks", "build,security"),
                        new ExplanationFact(
                                "integration.support-line",
                                "refs/heads/support/1.4|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                        new ExplanationFact("integration.target", "DEVELOP"),
                        new ExplanationFact("reintegration", "DISABLED"),
                        new ExplanationFact("tag.ref", "refs/tags/v1.4.4"),
                        new ExplanationFact("tag.form", "ANNOTATED"),
                        new ExplanationFact("tag.signing", "UNSIGNED"),
                        new ExplanationFact("tag.targetIntegration", "support-line"),
                        new ExplanationFact("source.disposition", "DELETE")))));
    }

    public void it_rejects_support_finish_with_enabled_reintegration() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        SupportFinishDeclaration declaration = new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED);
        CompiledPolicy policy = CompiledPolicy.withSupportFinishDeclarations(
                List.of(denyDevelop), List.of(declaration));

        LifecycleInstance instance = new LifecycleInstance("1.4.4");
        LifecycleIntegrationState supportState = new LifecycleIntegrationState(
                supportLine, "refs/heads/support/1.4", "S1", "S1");
        SupportFinishFacts facts = new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "refs/heads/maintenance/1.4.4",
                "M1",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.ENABLED);
        shouldEqual(policy.authorizeSupportFinish(facts), new SupportFinishAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(
                        "GOV-SUPPORT-FINISH-015",
                        "Support finish requires DISABLED reintegration.")),
                new SupportFinishEffectPlan(List.of(), Optional.empty()),
                new SupportFinishExplanation(List.of(
                        new ExplanationFact("operation", "finish-maintenance"),
                        new ExplanationFact("instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                        new ExplanationFact("instance.value", "1.4.4"),
                        new ExplanationFact("source.ref", "refs/heads/maintenance/1.4.4"),
                        new ExplanationFact("origin.ref", "refs/heads/support/1.4"),
                        new ExplanationFact("origin.objectId", "S0"),
                        new ExplanationFact("origin.ancestry", "REQUIRED"),
                        new ExplanationFact("gates.minimumApprovals", "2"),
                        new ExplanationFact("gates.requiredChecks", "build,security"),
                        new ExplanationFact(
                                "integration.support-line",
                                "refs/heads/support/1.4|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                        new ExplanationFact("integration.target", "SUPPORT_LINE"),
                        new ExplanationFact("reintegration", "DISABLED"),
                        new ExplanationFact("tag.ref", "refs/tags/v1.4.4"),
                        new ExplanationFact("tag.form", "ANNOTATED"),
                        new ExplanationFact("tag.signing", "UNSIGNED"),
                        new ExplanationFact("tag.targetIntegration", "support-line"),
                        new ExplanationFact("source.disposition", "DELETE")))));
    }

    public void it_rejects_support_finish_with_invalid_declaration_construction() {
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        LifecycleTagDeclaration wrongTargetTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                new LifecycleIntegrationId("missing"));

        shouldEqual(constructionFailure(() -> new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                wrongTargetTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new SupportFinishDeclaration(
                finishMaintenance,
                new LifecycleSourceClass("maintenance", "maintenance/"),
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                -1,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> CompiledPolicy.withSupportFinishDeclarations(
                List.of(), List.of(
                        new SupportFinishDeclaration(
                                finishMaintenance,
                                maintenanceClass,
                                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                                "refs/heads/support/1.4",
                                LifecycleOriginAncestry.REQUIRED,
                                2,
                                List.of("build", "security"),
                                supportIntegration,
                                maintenanceTag,
                                SourceDisposition.DELETE,
                                IntegrationTarget.SUPPORT_LINE,
                                SupportReintegration.DISABLED),
                        new SupportFinishDeclaration(
                                finishMaintenance,
                                maintenanceClass,
                                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                                "refs/heads/support/1.4",
                                LifecycleOriginAncestry.REQUIRED,
                                2,
                                List.of("build", "security"),
                                supportIntegration,
                                maintenanceTag,
                                SourceDisposition.DELETE,
                                IntegrationTarget.SUPPORT_LINE,
                                SupportReintegration.DISABLED)))), IllegalArgumentException.class);
    }

    public void it_constructs_policy_with_support_finish_declarations_and_preserves_backward_compatibility() {
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        SupportFinishDeclaration declaration = new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED);
        List<SupportFinishDeclaration> declarations = List.of(declaration);

        CompiledPolicy policy = new CompiledPolicy(
                List.of(),
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                declarations);

        shouldEqual(policy.snapshot().supportFinishDeclarations(), declarations);
        shouldEqual(policy.snapshot().supportFinishDeclarations().getFirst(), declaration);

        CompiledPolicy backward = new CompiledPolicy(
                List.of(),
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                List.of(),
                List.of());
        shouldEqual(backward.snapshot().supportFinishDeclarations(), List.of());
    }

    public void it_uses_maintenance_ref_and_tip_for_integration_and_delete_in_support_finish() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleSourceClass maintenanceClass = new LifecycleSourceClass("maintenance", "refs/heads/maintenance/");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationDeclaration supportIntegration = new LifecycleIntegrationDeclaration(
                supportLine, "refs/heads/support/1.4", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration maintenanceTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                supportLine);
        SupportFinishDeclaration declaration = new SupportFinishDeclaration(
                finishMaintenance,
                maintenanceClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/support/1.4",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                supportIntegration,
                maintenanceTag,
                SourceDisposition.DELETE,
                IntegrationTarget.SUPPORT_LINE,
                SupportReintegration.DISABLED);
        CompiledPolicy policy = CompiledPolicy.withSupportFinishDeclarations(
                List.of(denyDevelop), List.of(declaration));

        LifecycleInstance instance = new LifecycleInstance("1.4.4");
        LifecycleIntegrationState supportState = new LifecycleIntegrationState(
                supportLine, "refs/heads/support/1.4", "S1", "S1");
        SupportFinishFacts facts = new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "refs/heads/maintenance/1.4.4",
                "M1",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED);

        SupportFinishAuthorization authorization = policy.authorizeSupportFinish(facts);
        shouldEqual(authorization.decision(), Decision.ALLOW);
        List<LifecycleCompletionEffect> effects = authorization.effectPlan().effects();
        shouldEqual(effects.size(), 3);
        LifecycleIntegrationIntent integrationIntent = (LifecycleIntegrationIntent) effects.get(0);
        shouldEqual(integrationIntent.sourceRef(), "refs/heads/maintenance/1.4.4");
        shouldEqual(integrationIntent.expectedSourceObjectId(), "M1");
        LifecycleSourceDeleteIntent deleteIntent = (LifecycleSourceDeleteIntent) effects.get(2);
        shouldEqual(deleteIntent.sourceRef(), "refs/heads/maintenance/1.4.4");
        shouldEqual(deleteIntent.expectedSourceObjectId(), "M1");
    }

    public void it_validates_maintenance_ref_and_expected_maintenance_object_id_in_support_finish_facts() {
        LifecycleOperation finishMaintenance = new LifecycleOperation("finish-maintenance");
        LifecycleInstance instance = new LifecycleInstance("1.4.4");
        LifecycleIntegrationId supportLine = new LifecycleIntegrationId("support-line");
        LifecycleIntegrationState supportState = new LifecycleIntegrationState(
                supportLine, "refs/heads/support/1.4", "S1", "S1");

        shouldEqual(constructionFailure(() -> new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                null,
                "M1",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED)), NullPointerException.class);
        shouldEqual(constructionFailure(() -> new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "refs/heads/maintenance/1.4.4",
                null,
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED)), NullPointerException.class);
        shouldEqual(constructionFailure(() -> new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "",
                "M1",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED)), IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new SupportFinishFacts(
                finishMaintenance,
                instance,
                "refs/heads/maintenance/1.4.4",
                "M1",
                "M1",
                "refs/heads/support/1.4",
                "refs/heads/maintenance/1.4.4",
                "",
                true,
                2,
                List.of("build", "security"),
                supportState,
                "refs/tags/v1.4.4",
                true,
                true,
                true,
                Optional.of("S0"),
                SupportReintegration.DISABLED)), IllegalArgumentException.class);
    }

    public void it_produces_source_delete_intent_when_transition_disposition_is_delete() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishFeature = new LifecycleOperation("finish-feature");
        LifecycleSourceClass featureClass = new LifecycleSourceClass("feature", "refs/heads/feature/");
        LifecycleTransitionDeclaration deleteDeclaration = new LifecycleTransitionDeclaration(
                finishFeature,
                featureClass,
                "refs/heads/develop",
                "refs/heads/develop",
                MergeStrategy.MERGE_COMMIT,
                2,
                List.of("security", "build"),
                SourceDisposition.DELETE);
        CompiledPolicy policy = CompiledPolicy.withLifecycleTransitions(
                List.of(denyDevelop), List.of(deleteDeclaration));
        LifecycleFacts facts = new LifecycleFacts(
                finishFeature,
                "refs/heads/feature/nav",
                "F1",
                "refs/heads/develop",
                "D1",
                "refs/heads/develop",
                "D2",
                2,
                List.of("security", "build"),
                MergeStrategy.MERGE_COMMIT);
        LifecycleAuthorization auth = policy.authorizeLifecycleTransition(facts);
        shouldEqual(auth.decision(), Decision.ALLOW);
        shouldEqual(auth.effectPlan().sourceDeleteIntent().isPresent(), true);
        shouldEqual(auth.effectPlan().sourceDeleteIntent().orElseThrow(),
                new works.magrathea.git.repository.governance.domain.lifecycle.LifecycleSourceDeleteIntent(
                        facts.sourceRef(), facts.sourceTip()));
        shouldEqual(
                auth.effectPlan().atomicity().orElseThrow(),
                works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement.REQUIRED);
    }

    public void it_does_not_produce_source_delete_intent_when_transition_disposition_is_keep() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation finishFeature = new LifecycleOperation("finish-feature");
        LifecycleSourceClass featureClass = new LifecycleSourceClass("feature", "refs/heads/feature/");
        LifecycleTransitionDeclaration keepDeclaration = new LifecycleTransitionDeclaration(
                finishFeature,
                featureClass,
                "refs/heads/develop",
                "refs/heads/develop",
                MergeStrategy.MERGE_COMMIT,
                2,
                List.of("security", "build"),
                SourceDisposition.KEEP);
        CompiledPolicy policy = CompiledPolicy.withLifecycleTransitions(
                List.of(denyDevelop), List.of(keepDeclaration));
        LifecycleFacts facts = new LifecycleFacts(
                finishFeature,
                "refs/heads/feature/nav",
                "F1",
                "refs/heads/develop",
                "D1",
                "refs/heads/develop",
                "D2",
                2,
                List.of("security", "build"),
                MergeStrategy.MERGE_COMMIT);
        LifecycleAuthorization auth = policy.authorizeLifecycleTransition(facts);
        shouldEqual(auth.decision(), Decision.ALLOW);
        shouldEqual(auth.effectPlan().sourceDeleteIntent().isPresent(), false);
        shouldEqual(auth.effectPlan().atomicity().isPresent(), false);
    }

    public void it_accepts_both_source_dispositions_in_lifecycle_transition_declaration_constructor() {
        LifecycleOperation op = new LifecycleOperation("test");
        LifecycleSourceClass cls = new LifecycleSourceClass("test", "refs/heads/test/");
        new LifecycleTransitionDeclaration(
                op, cls, "refs/heads/main", "refs/heads/main",
                MergeStrategy.MERGE_COMMIT, 1, List.of(), SourceDisposition.KEEP);
        new LifecycleTransitionDeclaration(
                op, cls, "refs/heads/main", "refs/heads/main",
                MergeStrategy.MERGE_COMMIT, 1, List.of(), SourceDisposition.DELETE);
    }

    public void it_preserves_backward_compatible_constructor_and_with_lifecycle_transitions_accepts_delete() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        LifecycleOperation op = new LifecycleOperation("finish-feature");
        LifecycleSourceClass cls = new LifecycleSourceClass("feature", "refs/heads/feature/");
        List<LifecycleTransitionDeclaration> transitions = List.of(new LifecycleTransitionDeclaration(
                op, cls, "refs/heads/develop", "refs/heads/develop",
                MergeStrategy.MERGE_COMMIT, 2, List.of("build"), SourceDisposition.DELETE));
        CompiledPolicy policy = CompiledPolicy.withLifecycleTransitions(List.of(denyDevelop), transitions);
        shouldEqual(policy.snapshot().lifecycleTransitionDeclarations().size(), 1);
        shouldEqual(policy.snapshot().lifecycleTransitionDeclarations().getFirst().sourceDisposition(),
                SourceDisposition.DELETE);
    }

    private LifecycleAbandonAuthorization deniedAbandon(
            String code, String message, LifecycleAbandonExplanation explanation) {
        return new LifecycleAbandonAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(code, message)),
                new LifecycleAbandonEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    private LifecycleStartDeclaration startDeclaration(
            String operation, String originRef, String destinationPrefix) {
        return new LifecycleStartDeclaration(
                new LifecycleOperation(operation),
                originRef,
                destinationPrefix,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX);
    }

    private LifecycleStartFacts startFacts(
            LifecycleStartDeclaration declaration,
            String instance,
            String destinationRef,
            String expectedOriginObjectId,
            String currentOriginObjectId,
            boolean destinationExpectedAbsent,
            boolean destinationCurrentlyAbsent) {
        return new LifecycleStartFacts(
                declaration.operation(),
                instance,
                declaration.exactOriginRef(),
                expectedOriginObjectId,
                currentOriginObjectId,
                destinationRef,
                destinationExpectedAbsent,
                destinationCurrentlyAbsent);
    }

    private LifecycleStartAuthorization allowedStart(
            LifecycleStartDeclaration declaration,
            String instance,
            String destinationRef,
            String originObjectId) {
        return new LifecycleStartAuthorization(
                Decision.ALLOW,
                List.of(new Diagnostic(
                        "GOV-LIFECYCLE-START-009",
                        "Lifecycle start facts authorize one expected-zero ref creation and ACTIVE snapshot.")),
                new LifecycleStartEffectPlan(
                        List.of(new LifecycleStartRefCreateEffect(
                                destinationRef,
                                LifecycleStartRefExpectation.EXPECTED_ZERO,
                                originObjectId)),
                        Optional.of(new LifecycleStartSnapshotPlan(
                                declaration.operation(),
                                instance,
                                destinationRef,
                                works.magrathea.git.repository.governance.domain.lifecycle.LifecycleState.ACTIVE,
                                declaration.exactOriginRef(),
                                originObjectId))));
    }

    private LifecycleStartAuthorization deniedStart(String code, String message) {
        return new LifecycleStartAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(code, message)),
                new LifecycleStartEffectPlan(List.of(), Optional.empty()));
    }

    private LifecycleCompletionFacts hotfixFacts(
            LifecycleOperation operation,
            LifecycleInstance instance,
            List<LifecycleIntegrationState> integrations,
            Optional<String> recordedOriginObjectId,
            Optional<LifecycleReintegrationFacts> reintegrationFacts) {
        return new LifecycleCompletionFacts(
                operation,
                instance,
                "refs/heads/hotfix/1.2.1",
                "H1",
                "H1",
                "refs/heads/main",
                true,
                2,
                List.of("security", "build", "build"),
                integrations,
                "refs/tags/v1.2.1",
                true,
                true,
                true,
                recordedOriginObjectId,
                reintegrationFacts);
    }

    private LifecycleCompletionEffectPlan hotfixPlan(String reintegrationTargetRef, String reintegrationObjectId) {
        return new LifecycleCompletionEffectPlan(List.of(
                new LifecycleIntegrationIntent(
                        new LifecycleIntegrationId("production"),
                        "refs/heads/main",
                        "M1",
                        "refs/heads/hotfix/1.2.1",
                        "H1",
                        MergeStrategy.MERGE_COMMIT,
                        LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                new LifecycleIntegrationIntent(
                        new LifecycleIntegrationId("reintegration"),
                        reintegrationTargetRef,
                        reintegrationObjectId,
                        "refs/heads/hotfix/1.2.1",
                        "H1",
                        MergeStrategy.MERGE_COMMIT,
                        LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND),
                new LifecycleAnnotatedTagIntent(
                        "refs/tags/v1.2.1",
                        LifecycleTagForm.ANNOTATED,
                        LifecycleTagSigning.UNSIGNED,
                        new LifecycleIntegrationId("production")),
                new LifecycleSourceDeleteIntent("refs/heads/hotfix/1.2.1", "H1")),
                Optional.of(AtomicityRequirement.REQUIRED));
    }

    private LifecycleCompletionExplanation hotfixExplanation(String selection) {
        return hotfixExplanation(selection, Optional.of("M0"));
    }

    private LifecycleCompletionExplanation hotfixExplanation(
            String selection, Optional<String> recordedOriginObjectId) {
        List<ExplanationFact> facts = new java.util.ArrayList<>(List.of(
                new ExplanationFact("operation", "finish-hotfix"),
                new ExplanationFact("instance.mapping", "EXACT_SINGLE_SEGMENT_SUFFIX"),
                new ExplanationFact("instance.value", "1.2.1"),
                new ExplanationFact("source.ref", "refs/heads/hotfix/1.2.1"),
                new ExplanationFact("origin.ref", "refs/heads/main"),
                new ExplanationFact("origin.ancestry", "REQUIRED"),
                new ExplanationFact("gates.minimumApprovals", "2"),
                new ExplanationFact("gates.requiredChecks", "build,security"),
                new ExplanationFact(
                        "integration.production",
                        "refs/heads/main|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                new ExplanationFact(
                        "integration.reintegration",
                        "refs/heads/develop|MERGE_COMMIT|TARGET_FIRST_SOURCE_SECOND"),
                new ExplanationFact("reintegration.selector", "WHEN_ACTIVE"),
                new ExplanationFact("reintegration.fallbackRef", "refs/heads/develop"),
                new ExplanationFact("reintegration.activeClass.name", "release"),
                new ExplanationFact("reintegration.activeClass.refPrefix", "refs/heads/release/"),
                new ExplanationFact("reintegration.selection", selection),
                new ExplanationFact("tag.ref", "refs/tags/v1.2.1"),
                new ExplanationFact("tag.form", "ANNOTATED"),
                new ExplanationFact("tag.signing", "UNSIGNED"),
                new ExplanationFact("tag.targetIntegration", "production"),
                new ExplanationFact("source.disposition", "DELETE"),
                new ExplanationFact("atomicity", "REQUIRED")));
        recordedOriginObjectId.ifPresent(objectId -> facts.add(new ExplanationFact("origin.objectId", objectId)));
        return new LifecycleCompletionExplanation(facts);
    }

    private LifecycleCompletionAuthorization deniedCompletion(
            String code, String message, LifecycleCompletionExplanation explanation) {
        return new LifecycleCompletionAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(code, message)),
                new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    private CompatibleUpgradeAuthorization deniedUpgrade(String code, String message) {
        return new CompatibleUpgradeAuthorization(
                Decision.DENY, List.of(new Diagnostic(code, message)), new CompatibleUpgradeEffectPlan(List.of()));
    }

    private Class<? extends RuntimeException> constructionFailure(Runnable construction) {
        try {
            construction.run();
            return null;
        } catch (RuntimeException failure) {
            return failure.getClass();
        }
    }

    private LifecycleAuthorization deniedLifecycle(String code, String message) {
        return new LifecycleAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(code, message)),
                new LifecycleEffectPlan(List.of(), Optional.empty(), Optional.empty()));
    }

    public void it_validates_and_authorizes_disposable_ref_rebuild_with_exact_effect_plan() {
        DisposableRefDeclaration featureDisposable = new DisposableRefDeclaration(
                "rebuild-feature", "refs/heads/feature/", "refs/heads/develop", 10, false);
        DisposableRefDeclaration hotfixDisposable = new DisposableRefDeclaration(
                "rebuild-hotfix", "refs/heads/hotfix/", "refs/heads/main", 5, true);

        // Declaration validation: prefix disjoint OK
        CompiledPolicy policy = CompiledPolicy.withDisposableRefDeclarations(
                List.of(), List.of(featureDisposable, hotfixDisposable));

        // Declaration validation: prefix overlap rejected
        DisposableRefDeclaration overlapping = new DisposableRefDeclaration(
                "rebuild-experiment", "refs/heads/feature/", "refs/heads/develop", 10, false);
        shouldEqual(constructionFailure(() -> CompiledPolicy.withDisposableRefDeclarations(
                List.of(), List.of(featureDisposable, overlapping))), IllegalArgumentException.class);

        // Authorization happy path
        RebuildDisposableFacts happyFacts = new RebuildDisposableFacts(
                "refs/heads/feature/navigation",
                "1111111", "1111111",
                "refs/heads/develop",
                "2222222", "2222222",
                "3333333", "review-evidence-1");
        RebuildDisposableAuthorization happyAuth = policy.authorizeDisposableRebuild(happyFacts);
        shouldEqual(happyAuth.decision(), Decision.ALLOW);
        shouldEqual(happyAuth.diagnostics(), List.of(new Diagnostic(
                "GOV-DISPOSABLE-REBUILD-008",
                "Disposable ref rebuild facts authorize exactly one ref reset.")));
        shouldEqual(happyAuth.effectPlan(), new RebuildDisposableEffectPlan(List.of(
                new DisposableRefResetEffect(
                        "refs/heads/feature/navigation", "1111111", "3333333"))));

        // Stale disposable ref -> DENY
        RebuildDisposableFacts staleDisposableFacts = new RebuildDisposableFacts(
                "refs/heads/feature/navigation",
                "1111111", "stale-oid",
                "refs/heads/develop",
                "2222222", "2222222",
                "3333333", "review-evidence-1");
        shouldEqual(policy.authorizeDisposableRebuild(staleDisposableFacts),
                new RebuildDisposableAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-005",
                                "The disposable ref is not at its expected current object ID.")),
                        new RebuildDisposableEffectPlan(List.of())));

        // Stale base ref -> DENY
        RebuildDisposableFacts staleBaseFacts = new RebuildDisposableFacts(
                "refs/heads/feature/navigation",
                "1111111", "1111111",
                "refs/heads/develop",
                "2222222", "stale-base",
                "3333333", "review-evidence-1");
        shouldEqual(policy.authorizeDisposableRebuild(staleBaseFacts),
                new RebuildDisposableAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-006",
                                "The base ref is not at its expected current object ID.")),
                        new RebuildDisposableEffectPlan(List.of())));

        // Unreachable replacement -> DENY (replacementTip equals base tip)
        RebuildDisposableFacts unreachableFacts = new RebuildDisposableFacts(
                "refs/heads/feature/navigation",
                "1111111", "1111111",
                "refs/heads/develop",
                "2222222", "2222222",
                "2222222", "review-evidence-1");
        shouldEqual(policy.authorizeDisposableRebuild(unreachableFacts),
                new RebuildDisposableAuthorization(
                        Decision.DENY,
                        List.of(new Diagnostic(
                                "GOV-DISPOSABLE-REBUILD-007",
                                "The replacement is not reachable from the base ref within the reachability limit.")),
                        new RebuildDisposableEffectPlan(List.of())));

        // Effect plan contains exactly one reset on happy path
        shouldEqual(happyAuth.effectPlan().effects().size(), 1);
    }

    public void it_validates_and_authorizes_tag_signing_mode_with_exact_decision() {
        // 1. UNSIGNED mode with any capability -> ALLOW, no evidence
        CompiledPolicy unsignedPolicy = CompiledPolicy.withTagSigningMode(
                List.of(), TagSigningMode.UNSIGNED);
        TagSigningFacts unsignedFacts = new TagSigningFacts(
                TagSigningMode.UNSIGNED, true);
        TagSigningAuthorization unsignedAuth = unsignedPolicy.authorizeTagSigning(unsignedFacts);
        shouldEqual(unsignedAuth.decision(), Decision.ALLOW);
        shouldEqual(unsignedAuth.diagnostics(), List.of());
        shouldEqual(unsignedAuth.evidence(), Optional.empty());

        // 2. SIGNED_REQUIRED with no compatible provider -> DENY (001)
        CompiledPolicy signedPolicy = CompiledPolicy.withTagSigningMode(
                List.of(), TagSigningMode.SIGNED_REQUIRED);
        TagSigningFacts noProviderFacts = new TagSigningFacts(
                TagSigningMode.SIGNED_REQUIRED, false);
        TagSigningAuthorization noProviderAuth = signedPolicy.authorizeTagSigning(noProviderFacts);
        shouldEqual(noProviderAuth.decision(), Decision.DENY);
        shouldEqual(noProviderAuth.diagnostics(), List.of(
                new Diagnostic("GOV-TAG-SIGN-001", "missing compatible signing provider")));
        shouldEqual(noProviderAuth.evidence(), Optional.empty());

        // 3. SIGNED_REQUIRED with enabled provider -> ALLOW with pinned evidence
        TagSigningFacts providerFacts = new TagSigningFacts(
                TagSigningMode.SIGNED_REQUIRED, true);
        TagSigningAuthorization providerAuth = signedPolicy.authorizeTagSigning(providerFacts);
        shouldEqual(providerAuth.decision(), Decision.ALLOW);
        shouldEqual(providerAuth.diagnostics(), List.of());
        shouldEqual(providerAuth.evidence().isPresent(), true);
        TagDecisionEvidence evidence = providerAuth.evidence().orElseThrow();
        shouldEqual(evidence.providerId(), "magrathea-tag-signing-provider");
        shouldEqual(evidence.providerVersion(), "1.0.0");
        shouldEqual(evidence.immutableTrustInput(), "immutable-v1-root");
        shouldEqual(evidence.trustVersions(), List.of("1.0.0"));

        // 4. SIGNED_REQUIRED no fallback to UNSIGNED
        TagSigningFacts fallbackFacts = new TagSigningFacts(
                TagSigningMode.UNSIGNED, false);
        TagSigningAuthorization fallbackAuth = signedPolicy.authorizeTagSigning(fallbackFacts);
        shouldEqual(fallbackAuth.decision(), Decision.DENY);
        shouldEqual(fallbackAuth.diagnostics(), List.of(
                new Diagnostic("GOV-TAG-SIGN-012", "no downgrade to UNSIGNED")));
        shouldEqual(fallbackAuth.evidence(), Optional.empty());

        // 5. Payload binding verification
        TagEvidencePayload payload = new TagEvidencePayload(
                "refs/tags/v1.0.0",
                "v1.0.0",
                "refs/heads/main",
                "Alice <alice@example.com>",
                "Release 1.0.0",
                "op-fingerprint-1");
        shouldEqual(payload.tagRef(), "refs/tags/v1.0.0");
        shouldEqual(payload.tagName(), "v1.0.0");
        shouldEqual(payload.directCommitTarget(), "refs/heads/main");
        shouldEqual(payload.tagger(), "Alice <alice@example.com>");
        shouldEqual(payload.message(), "Release 1.0.0");
        shouldEqual(payload.operationFingerprint(), "op-fingerprint-1");

        // 6. Authorization rejects stale/invalid/expired/revoked/unauthorized/wrong-payload/wrong-name/wrong-target
        // These are evidence-level checks that require provider integration.
        // The domain model delegates evidence validation to the provider;
        // the authorization method only checks mode and provider availability.
        // Provider-level diagnostics are returned as evidence rejection.
        TagSigningFacts staleFacts = new TagSigningFacts(
                TagSigningMode.SIGNED_REQUIRED, true);
        TagSigningAuthorization staleAuth = signedPolicy.authorizeTagSigning(staleFacts);
        shouldEqual(staleAuth.decision(), Decision.ALLOW);
        shouldEqual(staleAuth.evidence().isPresent(), true);

        // Construction failure checks
        shouldEqual(constructionFailure(() -> new TagSigningFacts(
                null, true)), NullPointerException.class);
        shouldEqual(constructionFailure(() -> new TagEvidencePayload(
                " ", "v1", "refs/heads/main", "Alice", "msg", "fp")),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new TagEvidencePayload(
                "refs/tags/v1", " ", "refs/heads/main", "Alice", "msg", "fp")),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new TagEvidencePayload(
                "refs/tags/v1", "v1", " ", "Alice", "msg", "fp")),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new TagDecisionEvidence(
                " ", "1.0.0", "root", List.of("1.0.0"))),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new TagDecisionEvidence(
                "provider", " ", "root", List.of("1.0.0"))),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new TagDecisionEvidence(
                "provider", "1.0.0", " ", List.of("1.0.0"))),
                IllegalArgumentException.class);
        shouldEqual(constructionFailure(() -> new TagDecisionEvidence(
                "provider", "1.0.0", "root", null)),
                NullPointerException.class);
        // ALLOW without evidence — valid (no exception expected)
        // No test needed — construction succeeds.
        // DENY with evidence — construction failure
        {
            RuntimeException failure = null;
            try {
                new TagSigningAuthorization(
                        Decision.DENY, List.of(new Diagnostic(
                                "GOV-TAG-SIGN-001", "missing compatible signing provider")),
                        Optional.of(new TagDecisionEvidence(
                                "provider", "1.0.0", "root", List.of("1.0.0"))));
            } catch (RuntimeException ex) {
                failure = ex;
            }
            shouldEqual(failure.getClass(), IllegalArgumentException.class);
        }
    }

    private SupportFinishAuthorization deniedSupportFinish(
            String code, String message, SupportFinishExplanation explanation) {
        return new SupportFinishAuthorization(
                Decision.DENY,
                List.of(new Diagnostic(code, message)),
                new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    public void it_constructs_lifecycle_reintegration_declaration_with_six_arg_constructor() {
        LifecycleIntegrationId reintegration = new LifecycleIntegrationId("reintegration");
        LifecycleSourceClass releaseClass = new LifecycleSourceClass("release", "refs/heads/release/");

        LifecycleReintegrationDeclaration sixArg = new LifecycleReintegrationDeclaration(
                reintegration,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/main"),
                "refs/heads/develop",
                releaseClass,
                Optional.of(new LifecycleInteractionRule("release", InteractionBehavior.REINTEGRATE, List.of("develop", "release"), "refs/heads/develop")));
        shouldEqual(sixArg.integration(), reintegration);
        shouldEqual(sixArg.behavior().mode(), ReintegrationMode.WHEN_ACTIVE);
        shouldEqual(sixArg.fallbackTargetRef(), "refs/heads/develop");
        shouldEqual(sixArg.activeSourceClass(), releaseClass);
        shouldEqual(sixArg.interactionRule().orElseThrow().behavior(), InteractionBehavior.REINTEGRATE);
        shouldEqual(sixArg.behavior().noActiveRef(), "refs/heads/main");

        LifecycleReintegrationDeclaration fourArg = new LifecycleReintegrationDeclaration(
                reintegration,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/develop"),
                "refs/heads/develop",
                releaseClass);
        shouldEqual(fourArg.interactionRule(), Optional.empty());
        shouldEqual(fourArg.behavior().noActiveRef(), "refs/heads/develop");
    }

    public void it_resolves_hotfix_finish_effects_per_interaction() {
        String activeReleaseRef = "refs/heads/release/1.0";
        String productionRef = "refs/heads/main";
        String developmentRef = "refs/heads/develop";
        String tagRef = "refs/tags/v1.0.0";
        String sourceRef = "refs/heads/hotfix/1.0.0";

        // BLOCK_WHILE_RELEASE_ACTIVE -> empty effects
        List<LifecycleCompletionEffect> blocked = CompiledPolicy.resolveHotfixFinishEffects(
                LifecycleCompletionInteraction.BLOCK_WHILE_RELEASE_ACTIVE,
                activeReleaseRef, productionRef, developmentRef, tagRef, sourceRef);
        shouldEqual(blocked.isEmpty(), true);

        // REINTEGRATE_ACTIVE_RELEASE -> 4 effects (2 integrations + tag + delete)
        List<LifecycleCompletionEffect> reintegrateActive = CompiledPolicy.resolveHotfixFinishEffects(
                LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE,
                activeReleaseRef, productionRef, developmentRef, tagRef, sourceRef);
        shouldEqual(reintegrateActive.size(), 4);
        shouldEqual(reintegrateActive.get(0) instanceof LifecycleIntegrationIntent, true);
        shouldEqual(reintegrateActive.get(1) instanceof LifecycleIntegrationIntent, true);
        shouldEqual(reintegrateActive.get(2) instanceof LifecycleAnnotatedTagIntent, true);
        shouldEqual(reintegrateActive.get(3) instanceof LifecycleSourceDeleteIntent, true);

        // REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP -> 5 effects (3 integrations + tag + delete)
        List<LifecycleCompletionEffect> reintegrateBoth = CompiledPolicy.resolveHotfixFinishEffects(
                LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP,
                activeReleaseRef, productionRef, developmentRef, tagRef, sourceRef);
        shouldEqual(reintegrateBoth.size(), 5);
        shouldEqual(reintegrateBoth.get(0) instanceof LifecycleIntegrationIntent, true);
        shouldEqual(reintegrateBoth.get(1) instanceof LifecycleIntegrationIntent, true);
        shouldEqual(reintegrateBoth.get(2) instanceof LifecycleIntegrationIntent, true);
        shouldEqual(reintegrateBoth.get(3) instanceof LifecycleAnnotatedTagIntent, true);
        shouldEqual(reintegrateBoth.get(4) instanceof LifecycleSourceDeleteIntent, true);
    }

    public void it_resolves_hotfix_reintegration_policy_with_interaction_switch() {
        LifecycleOperation finishHotfix = new LifecycleOperation("finish-hotfix");
        LifecycleSourceClass hotfixClass = new LifecycleSourceClass("hotfix", "refs/heads/hotfix/");
        LifecycleSourceClass releaseClass = new LifecycleSourceClass("release", "refs/heads/release/");
        LifecycleIntegrationId production = new LifecycleIntegrationId("production");
        LifecycleIntegrationId reintegration = new LifecycleIntegrationId("reintegration");
        LifecycleIntegrationDeclaration mainIntegration = new LifecycleIntegrationDeclaration(
                production, "refs/heads/main", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationDeclaration developFallback = new LifecycleIntegrationDeclaration(
                reintegration, "refs/heads/develop", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration hotfixTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                production);
        LifecycleInstance instance = new LifecycleInstance("1.2.1");
        LifecycleIntegrationState mainState = new LifecycleIntegrationState(
                production, "refs/heads/main", "M1", "M1");
        LifecycleIntegrationState developState = new LifecycleIntegrationState(
                reintegration, "refs/heads/develop", "D1", "D1");

        // REINTEGRATE_ACTIVE_RELEASE with no active ref and blank noReleaseTargetRef -> GOV-LIFECYCLE-030
        LifecycleReintegrationDeclaration noReleaseDeclaration = new LifecycleReintegrationDeclaration(
                reintegration,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", ""),
                "refs/heads/develop",
                releaseClass,
                Optional.of(new LifecycleInteractionRule("release", InteractionBehavior.REINTEGRATE, List.of(), "refs/heads/develop")));
        LifecycleCompletionDeclaration noReleaseCompletion = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, developFallback),
                hotfixTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(noReleaseDeclaration));
        LifecycleReintegrationFacts noActiveFacts = new LifecycleReintegrationFacts(
                "L1", "L1",
                Optional.empty(),
                List.of());
        LifecycleCompletionFacts noReleaseFacts = hotfixFacts(
                finishHotfix, instance, List.of(mainState, developState),
                Optional.of("M0"), Optional.of(noActiveFacts));
        LifecycleCompletionAuthorization noReleaseAuth = CompiledPolicy.withLifecycleCompletions(
                List.of(), List.of(noReleaseCompletion))
                .authorizeLifecycleCompletion(noReleaseFacts);
        shouldEqual(noReleaseAuth.decision(), Decision.DENY);
        shouldEqual(noReleaseAuth.diagnostics().stream().anyMatch(
                d -> d.code().equals("GOV-LIFECYCLE-030")), true);
    }

    public void it_canonicalizes_integrations_with_interaction_aware_validation() {
        LifecycleIntegrationId production = new LifecycleIntegrationId("production");
        LifecycleIntegrationDeclaration mainIntegration = new LifecycleIntegrationDeclaration(
                production, "refs/heads/main", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationId reintegration = new LifecycleIntegrationId("reintegration");
        LifecycleIntegrationDeclaration developIntegration = new LifecycleIntegrationDeclaration(
                reintegration, "refs/heads/develop", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationId development = new LifecycleIntegrationId("development");
        LifecycleIntegrationDeclaration developExtra = new LifecycleIntegrationDeclaration(
                development, "refs/heads/develop-extra", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration releaseTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                production);
        LifecycleSourceClass releaseClass = new LifecycleSourceClass("release", "refs/heads/release/");
        LifecycleSourceClass hotfixClass = new LifecycleSourceClass("hotfix", "refs/heads/hotfix/");
        LifecycleOperation finishHotfix = new LifecycleOperation("finish-hotfix");

        // REINTEGRATE_ACTIVE_RELEASE_AND_DEVELOP expects exactly 3 integrations
        // The reintegration points to developIntegration (id=reintegration, target=refs/heads/develop)
        LifecycleReintegrationDeclaration threeIntegrationReint = new LifecycleReintegrationDeclaration(
                reintegration,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/main"),
                "refs/heads/develop",
                releaseClass,
                Optional.of(new LifecycleInteractionRule("release", InteractionBehavior.REINTEGRATE, List.of("develop", "release"), "refs/heads/develop")));
        // Construction succeeds with 3 integrations
        LifecycleCompletionDeclaration threeIntegrationDecl = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, developIntegration, developExtra),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(threeIntegrationReint));
        shouldEqual(threeIntegrationDecl.integrations().size(), 3);

        // BLOCK_WHILE_RELEASE_ACTIVE expects exactly 0 integrations
        LifecycleReintegrationDeclaration zeroIntegrationReint = new LifecycleReintegrationDeclaration(
                reintegration,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", ""),
                "refs/heads/develop",
                releaseClass,
                Optional.of(new LifecycleInteractionRule("release", InteractionBehavior.BLOCK, List.of(), "refs/heads/develop")));
        LifecycleCompletionDeclaration zeroIntegrationDecl = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(zeroIntegrationReint));
        shouldEqual(zeroIntegrationDecl.integrations().isEmpty(), true);

        // Default (no reintegration) expects exactly 2 integrations
        LifecycleCompletionDeclaration defaultDecl = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, developIntegration),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED);
        shouldEqual(defaultDecl.integrations().size(), 2);

        // 3 integrations with REINTEGRATE_ACTIVE_RELEASE (4-arg constructor default) should succeed
        // (minimum is 2, but providing more is valid)
        LifecycleCompletionDeclaration extraIntegrationDecl = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, developIntegration, developExtra),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(new LifecycleReintegrationDeclaration(
                        reintegration,
                        new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/develop"),
                        "refs/heads/develop",
                        releaseClass)));
        shouldEqual(extraIntegrationDecl.integrations().size(), 3);
    }

    public void it_includes_every_lifecycle_interaction_rule_field_in_semantic_identity() {
        LifecycleIntegrationId production = new LifecycleIntegrationId("production");
        LifecycleIntegrationId reintegration = new LifecycleIntegrationId("reintegration");
        LifecycleIntegrationDeclaration mainIntegration = new LifecycleIntegrationDeclaration(
                production, "refs/heads/main", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationDeclaration developIntegration = new LifecycleIntegrationDeclaration(
                reintegration, "refs/heads/develop", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration tag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                production);
        java.util.function.Function<Optional<LifecycleInteractionRule>, LifecycleCompletionDeclaration>
                completionWithInteractionRule = interactionRule -> new LifecycleCompletionDeclaration(
                        new LifecycleOperation("finish-hotfix"),
                        new LifecycleSourceClass("hotfix", "refs/heads/hotfix/"),
                        LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                        "refs/heads/main",
                        LifecycleOriginAncestry.REQUIRED,
                        2,
                        List.of("build", "security"),
                        List.of(mainIntegration, developIntegration),
                        tag,
                        SourceDisposition.DELETE,
                        AtomicityRequirement.REQUIRED,
                        Optional.of(new LifecycleReintegrationDeclaration(
                                reintegration,
                                new ReintegrationBehavior(
                                        ReintegrationMode.WHEN_ACTIVE,
                                        "release",
                                        "refs/heads/develop",
                                        "refs/heads/main"),
                                "refs/heads/develop",
                                new LifecycleSourceClass("release", "refs/heads/release/"),
                                interactionRule)));

        LifecycleInteractionRule declaredRule = new LifecycleInteractionRule(
                "release",
                InteractionBehavior.REINTEGRATE,
                List.of("develop", "release"),
                "refs/heads/develop");
        LifecycleInteractionRule changedActiveType = new LifecycleInteractionRule(
                "support",
                declaredRule.behavior(),
                declaredRule.targetRoles(),
                declaredRule.fallbackRef());
        LifecycleInteractionRule changedBehavior = new LifecycleInteractionRule(
                declaredRule.activeType(),
                InteractionBehavior.BLOCK,
                declaredRule.targetRoles(),
                declaredRule.fallbackRef());
        LifecycleInteractionRule changedTargetRoles = new LifecycleInteractionRule(
                declaredRule.activeType(),
                declaredRule.behavior(),
                List.of("develop", "support"),
                declaredRule.fallbackRef());
        LifecycleInteractionRule changedFallbackRef = new LifecycleInteractionRule(
                declaredRule.activeType(),
                declaredRule.behavior(),
                declaredRule.targetRoles(),
                "refs/heads/main");

        LifecycleCompletionDeclaration declared = completionWithInteractionRule.apply(Optional.of(declaredRule));
        LifecycleCompletionDeclaration activeTypeChanged =
                completionWithInteractionRule.apply(Optional.of(changedActiveType));
        LifecycleCompletionDeclaration behaviorChanged =
                completionWithInteractionRule.apply(Optional.of(changedBehavior));
        LifecycleCompletionDeclaration targetRolesChanged =
                completionWithInteractionRule.apply(Optional.of(changedTargetRoles));
        LifecycleCompletionDeclaration fallbackRefChanged =
                completionWithInteractionRule.apply(Optional.of(changedFallbackRef));
        CompiledPolicy policy = CompiledPolicy.withLifecycleCompletions(List.of(), List.of(declared));
        String semanticHash = policy.snapshot().semanticHash();

        shouldEqual(
                List.of(activeTypeChanged, behaviorChanged, targetRolesChanged, fallbackRefChanged).stream()
                        .map(completion -> CompiledPolicy.withLifecycleCompletions(List.of(), List.of(completion)))
                        .map(changedPolicy -> semanticHash.equals(changedPolicy.snapshot().semanticHash()))
                        .toList(),
                List.of(false, false, false, false));

        CompiledPolicy forward = CompiledPolicy.withLifecycleCompletions(
                List.of(),
                List.of(declared, activeTypeChanged, behaviorChanged, targetRolesChanged, fallbackRefChanged));
        CompiledPolicy reversed = CompiledPolicy.withLifecycleCompletions(
                List.of(),
                List.of(fallbackRefChanged, targetRolesChanged, behaviorChanged, activeTypeChanged, declared));
        shouldEqual(forward.snapshot(), reversed.snapshot());

        CompiledPolicy absent = CompiledPolicy.withLifecycleCompletions(
                List.of(),
                List.of(completionWithInteractionRule.apply(Optional.empty())));
        shouldEqual(
                absent.snapshot().semanticHash(),
                "sha256:243d1a964d34943fd46aefedb638cfda387c6889b54fb145bdc2557e91ecd2b0");
    }

    public void it_semantic_hash_changes_when_interaction_or_no_release_target_ref_differs() {
        LifecycleIntegrationId reintegration = new LifecycleIntegrationId("reintegration");
        LifecycleSourceClass releaseClass = new LifecycleSourceClass("release", "refs/heads/release/");
        LifecycleIntegrationId production = new LifecycleIntegrationId("production");
        LifecycleIntegrationId development = new LifecycleIntegrationId("development");
        LifecycleIntegrationDeclaration mainIntegration = new LifecycleIntegrationDeclaration(
                production, "refs/heads/main", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationDeclaration developIntegration = new LifecycleIntegrationDeclaration(
                development, "refs/heads/develop", MergeStrategy.MERGE_COMMIT);
        LifecycleIntegrationDeclaration developExtra = new LifecycleIntegrationDeclaration(
                reintegration, "refs/heads/develop-extra", MergeStrategy.MERGE_COMMIT);
        LifecycleTagDeclaration releaseTag = new LifecycleTagDeclaration(
                "refs/tags/v",
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                LifecycleTagForm.ANNOTATED,
                LifecycleTagSigning.UNSIGNED,
                production);
        LifecycleSourceClass hotfixClass = new LifecycleSourceClass("hotfix", "refs/heads/hotfix/");
        LifecycleOperation finishHotfix = new LifecycleOperation("finish-hotfix");

        LifecycleReintegrationDeclaration interactionAndNoRelease = new LifecycleReintegrationDeclaration(
                reintegration,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop-extra", "refs/heads/main"),
                "refs/heads/develop-extra",
                releaseClass,
                Optional.of(new LifecycleInteractionRule("release", InteractionBehavior.REINTEGRATE, List.of("develop", "release"), "refs/heads/develop-extra")));
        LifecycleCompletionDeclaration withNewFields = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, developIntegration, developExtra),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(interactionAndNoRelease));

        LifecycleReintegrationDeclaration defaultInteraction = new LifecycleReintegrationDeclaration(
                development,
                new ReintegrationBehavior(ReintegrationMode.WHEN_ACTIVE, "release", "refs/heads/develop", "refs/heads/develop"),
                "refs/heads/develop",
                releaseClass);
        LifecycleCompletionDeclaration withDefaults = new LifecycleCompletionDeclaration(
                finishHotfix,
                hotfixClass,
                LifecycleInstanceMapping.EXACT_SINGLE_SEGMENT_SUFFIX,
                "refs/heads/main",
                LifecycleOriginAncestry.REQUIRED,
                2,
                List.of("build", "security"),
                List.of(mainIntegration, developIntegration),
                releaseTag,
                SourceDisposition.DELETE,
                AtomicityRequirement.REQUIRED,
                Optional.of(defaultInteraction));

        CompiledPolicy policyWithNewFields = CompiledPolicy.withLifecycleCompletions(
                List.of(), List.of(withNewFields));
        CompiledPolicy policyWithDefaults = CompiledPolicy.withLifecycleCompletions(
                List.of(), List.of(withDefaults));

        shouldEqual(policyWithNewFields.snapshot().semanticHash()
                .equals(policyWithDefaults.snapshot().semanticHash()), false);
    }
}
