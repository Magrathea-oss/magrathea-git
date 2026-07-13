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
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.EffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Evaluation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExactMatcher;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Rule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RuleEffect;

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
}
