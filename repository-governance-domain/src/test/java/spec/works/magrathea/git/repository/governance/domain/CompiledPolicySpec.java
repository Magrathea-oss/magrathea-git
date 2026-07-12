package spec.works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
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
}
