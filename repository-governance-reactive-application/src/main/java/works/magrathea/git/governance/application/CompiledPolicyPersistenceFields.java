package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExactMatcher;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Rule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RuleEffect;

/** Stable persistence representation for rebuilding a domain-compiled policy snapshot. */
public final class CompiledPolicyPersistenceFields {

    private CompiledPolicyPersistenceFields() {
    }

    public static Map<String, String> encode(
            String family,
            String apiVersion,
            String kind,
            CompiledPolicy compiledPolicy) {
        Map<String, String> fields = new TreeMap<>();
        fields.put("profile.family", family);
        fields.put("schema.apiVersion", apiVersion);
        fields.put("schema.kind", kind);
        List<Rule> rules = compiledPolicy.snapshot().canonicalRules();
        for (int index = 0; index < rules.size(); index++) {
            String prefix = "rules.%04d.".formatted(index);
            Rule rule = rules.get(index);
            fields.put(prefix + "effect", rule.effect().name().toLowerCase(java.util.Locale.ROOT));
            fields.put(prefix + "matcher.branch", rule.matcher().branch());
            rule.matcher().path().ifPresent(path -> fields.put(prefix + "matcher.path", path));
        }
        return Map.copyOf(fields);
    }

    public static CompiledPolicy decode(Map<String, String> fields) {
        List<Rule> rules = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "rules.%04d.".formatted(index);
            String effect = fields.get(prefix + "effect");
            String branch = fields.get(prefix + "matcher.branch");
            if (effect == null && branch == null) {
                break;
            }
            if (effect == null || branch == null) {
                throw new IllegalStateException("Incomplete persisted policy rule");
            }
            RuleEffect ruleEffect;
            try {
                ruleEffect = RuleEffect.valueOf(effect.toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException unsupported) {
                throw new IllegalStateException("Unsupported persisted policy effect", unsupported);
            }
            rules.add(new Rule(
                    new ExactMatcher(branch, Optional.ofNullable(fields.get(prefix + "matcher.path"))),
                    ruleEffect));
        }
        return new CompiledPolicy(rules);
    }
}
