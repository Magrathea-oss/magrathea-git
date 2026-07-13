package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.BootstrapOperation;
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
        compiledPolicy.snapshot().bootstrapDeclaration().ifPresent(bootstrap -> {
            fields.put("bootstrap.operation", bootstrap.operation().name().toLowerCase(java.util.Locale.ROOT));
            fields.put("bootstrap.atomicity", bootstrap.atomicity().name().toLowerCase(java.util.Locale.ROOT));
            for (int index = 0; index < bootstrap.exactRefs().size(); index++) {
                fields.put("bootstrap.refs.%04d".formatted(index), bootstrap.exactRefs().get(index));
            }
        });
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
        String operation = fields.get("bootstrap.operation");
        String atomicity = fields.get("bootstrap.atomicity");
        if (operation == null && atomicity == null) {
            return new CompiledPolicy(rules);
        }
        if (operation == null || atomicity == null) {
            throw new IllegalStateException("Incomplete persisted bootstrap declaration");
        }
        List<String> refs = new ArrayList<>();
        for (int index = 0; ; index++) {
            String ref = fields.get("bootstrap.refs.%04d".formatted(index));
            if (ref == null) {
                break;
            }
            refs.add(ref);
        }
        try {
            return new CompiledPolicy(rules, new BootstrapDeclaration(
                    BootstrapOperation.valueOf(operation.toUpperCase(java.util.Locale.ROOT)),
                    refs,
                    AtomicityRequirement.valueOf(atomicity.toUpperCase(java.util.Locale.ROOT))));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("Unsupported persisted bootstrap declaration", invalid);
        }
    }
}
