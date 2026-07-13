package spec.works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapConformance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapRefTransition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapViolation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CandidateBootstrapRefSnapshot;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeAcknowledgement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeConformanceEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.EffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Evaluation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExactMatcher;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RequiredRef;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Rule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RuleEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.UpgradeBinding;
import works.magrathea.git.repository.governance.domain.ProfileSelection;

public class CompiledPolicySpec extends CompiledPolicySpecSupport {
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

    public void it_canonicalizes_and_checks_the_declared_bootstrap_snapshot_as_policy_semantics() {
        Rule allowMain = new Rule(new ExactMatcher("refs/heads/main", Optional.empty()), RuleEffect.ALLOW);
        BootstrapDeclaration forwardDeclaration = new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/develop", "refs/heads/main", "refs/heads/main"),
                AtomicityRequirement.REQUIRED);
        BootstrapDeclaration reorderedDeclaration = new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/main", "refs/heads/develop"),
                AtomicityRequirement.REQUIRED);
        CompiledPolicy forward = new CompiledPolicy(List.of(allowMain), forwardDeclaration);
        CompiledPolicy reordered = new CompiledPolicy(List.of(allowMain), reorderedDeclaration);
        CompiledPolicy changedRefs = new CompiledPolicy(List.of(allowMain), new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/main"),
                AtomicityRequirement.REQUIRED));
        CompiledPolicy changedAtomicity = new CompiledPolicy(List.of(allowMain), new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/develop", "refs/heads/main"),
                AtomicityRequirement.NOT_REQUIRED));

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
                new LifecycleEffectPlan(List.of(new LifecycleTransitionEffect(
                        finishFeature,
                        "refs/heads/feature/navigation",
                        "F1",
                        "refs/heads/develop",
                        "D2",
                        MergeStrategy.MERGE_COMMIT,
                        SourceDisposition.KEEP))));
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

    public void it_composes_all_policy_declarations_in_one_semantic_snapshot() {
        Rule denyDevelop = new Rule(new ExactMatcher("refs/heads/develop", Optional.empty()), RuleEffect.DENY);
        BootstrapDeclaration bootstrap = new BootstrapDeclaration(
                BootstrapOperation.INITIALIZE,
                List.of("refs/heads/main", "refs/heads/develop"),
                AtomicityRequirement.REQUIRED);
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
                Decision.DENY, List.of(new Diagnostic(code, message)), new LifecycleEffectPlan(List.of()));
    }
}
