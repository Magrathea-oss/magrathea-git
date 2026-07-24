package works.magrathea.git.repository.governance.domain;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.EffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Evaluation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.InputFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Rule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RuleEffect;

final class ExactRulePolicy {
    private static final Diagnostic NO_MATCH = new Diagnostic(
            "GOV-POLICY-001", "No policy rule matched the complete input facts.");
    private static final Diagnostic DENY_MATCH = new Diagnostic(
            "GOV-POLICY-002", "An exact deny rule matched the input facts.");
    private static final Diagnostic ALLOW_MATCH = new Diagnostic(
            "GOV-POLICY-003", "An exact allow rule matched the input facts.");

    private ExactRulePolicy() {}

    static Evaluation evaluate(List<Rule> rules, InputFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<RuleEffect> matches = rules.stream()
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
}
