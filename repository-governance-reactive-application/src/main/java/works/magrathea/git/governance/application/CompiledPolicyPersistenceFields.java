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
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExactMatcher;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RequiredRef;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Rule;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RuleEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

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
        compiledPolicy.snapshot().pullRequestMergeDeclaration().ifPresent(merge -> {
            fields.put("pullRequestMerge.minimumApprovals", Integer.toString(merge.minimumApprovals()));
            for (int index = 0; index < merge.exactTargetRefs().size(); index++) {
                fields.put("pullRequestMerge.targetRefs.%04d".formatted(index),
                        merge.exactTargetRefs().get(index));
            }
            for (int index = 0; index < merge.allowedStrategies().size(); index++) {
                fields.put("pullRequestMerge.strategies.%04d".formatted(index),
                        merge.allowedStrategies().get(index).name().toLowerCase(java.util.Locale.ROOT));
            }
            for (int index = 0; index < merge.requiredChecks().size(); index++) {
                fields.put("pullRequestMerge.requiredChecks.%04d".formatted(index),
                        merge.requiredChecks().get(index));
            }
        });
        List<LifecycleTransitionDeclaration> transitions =
                compiledPolicy.snapshot().lifecycleTransitionDeclarations();
        for (int index = 0; index < transitions.size(); index++) {
            String prefix = "lifecycleTransitions.%04d.".formatted(index);
            LifecycleTransitionDeclaration transition = transitions.get(index);
            fields.put(prefix + "operation", transition.operation().name());
            fields.put(prefix + "sourceClass.name", transition.sourceClass().name());
            fields.put(prefix + "sourceClass.refPrefix", transition.sourceClass().refPrefix());
            fields.put(prefix + "permittedOriginRef", transition.permittedOriginRef());
            fields.put(prefix + "targetRef", transition.targetRef());
            fields.put(prefix + "mergeStrategy",
                    transition.mergeStrategy().name().toLowerCase(java.util.Locale.ROOT));
            fields.put(prefix + "minimumApprovals", Integer.toString(transition.minimumApprovals()));
            for (int checkIndex = 0; checkIndex < transition.requiredChecks().size(); checkIndex++) {
                fields.put(prefix + "requiredChecks.%04d".formatted(checkIndex),
                        transition.requiredChecks().get(checkIndex));
            }
            fields.put(prefix + "sourceDisposition",
                    transition.sourceDisposition().name().toLowerCase(java.util.Locale.ROOT));
        }
        List<CompatibleUpgradeDeclaration> upgrades =
                compiledPolicy.snapshot().compatibleUpgradeDeclarations();
        for (int index = 0; index < upgrades.size(); index++) {
            String prefix = "compatibleUpgrades.%04d.".formatted(index);
            CompatibleUpgradeDeclaration upgrade = upgrades.get(index);
            fields.put(prefix + "sourceVersion", upgrade.sourceVersion());
            fields.put(prefix + "sourceSemanticHash", upgrade.sourceSemanticHash());
            for (int refIndex = 0; refIndex < upgrade.requiredRefs().size(); refIndex++) {
                fields.put(prefix + "requiredRefs.%04d".formatted(refIndex),
                        upgrade.requiredRefs().get(refIndex).exactRef());
            }
        }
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
        BootstrapDeclaration bootstrap = decodeBootstrap(fields);
        PullRequestMergeDeclaration merge = decodePullRequestMerge(fields);
        List<LifecycleTransitionDeclaration> transitions = decodeLifecycleTransitions(fields);
        List<CompatibleUpgradeDeclaration> upgrades = decodeCompatibleUpgrades(fields);
        return new CompiledPolicy(
                rules, Optional.ofNullable(bootstrap), Optional.ofNullable(merge), transitions, upgrades);
    }

    private static BootstrapDeclaration decodeBootstrap(Map<String, String> fields) {
        String operation = fields.get("bootstrap.operation");
        String atomicity = fields.get("bootstrap.atomicity");
        if (operation == null && atomicity == null) {
            return null;
        }
        if (operation == null || atomicity == null) {
            throw new IllegalStateException("Incomplete persisted bootstrap declaration");
        }
        List<String> refs = indexedValues(fields, "bootstrap.refs.");
        try {
            return new BootstrapDeclaration(
                    BootstrapOperation.valueOf(operation.toUpperCase(java.util.Locale.ROOT)),
                    refs,
                    AtomicityRequirement.valueOf(atomicity.toUpperCase(java.util.Locale.ROOT)));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("Unsupported persisted bootstrap declaration", invalid);
        }
    }

    private static PullRequestMergeDeclaration decodePullRequestMerge(Map<String, String> fields) {
        String minimumApprovals = fields.get("pullRequestMerge.minimumApprovals");
        List<String> targetRefs = indexedValues(fields, "pullRequestMerge.targetRefs.");
        List<String> strategyNames = indexedValues(fields, "pullRequestMerge.strategies.");
        List<String> requiredChecks = indexedValues(fields, "pullRequestMerge.requiredChecks.");
        if (minimumApprovals == null && targetRefs.isEmpty() && strategyNames.isEmpty()
                && requiredChecks.isEmpty()) {
            return null;
        }
        if (minimumApprovals == null || targetRefs.isEmpty() || strategyNames.isEmpty()) {
            throw new IllegalStateException("Incomplete persisted pull-request merge declaration");
        }
        try {
            List<MergeStrategy> strategies = strategyNames.stream()
                    .map(name -> MergeStrategy.valueOf(name.toUpperCase(java.util.Locale.ROOT)))
                    .toList();
            return new PullRequestMergeDeclaration(
                    targetRefs, strategies, Integer.parseInt(minimumApprovals), requiredChecks);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("Unsupported persisted pull-request merge declaration", invalid);
        }
    }

    private static List<LifecycleTransitionDeclaration> decodeLifecycleTransitions(
            Map<String, String> fields) {
        List<LifecycleTransitionDeclaration> transitions = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "lifecycleTransitions.%04d.".formatted(index);
            String operation = fields.get(prefix + "operation");
            if (operation == null) {
                break;
            }
            String sourceClassName = fields.get(prefix + "sourceClass.name");
            String sourceClassRefPrefix = fields.get(prefix + "sourceClass.refPrefix");
            String permittedOriginRef = fields.get(prefix + "permittedOriginRef");
            String targetRef = fields.get(prefix + "targetRef");
            String strategy = fields.get(prefix + "mergeStrategy");
            String minimumApprovals = fields.get(prefix + "minimumApprovals");
            String sourceDisposition = fields.get(prefix + "sourceDisposition");
            if (sourceClassName == null || sourceClassRefPrefix == null || permittedOriginRef == null
                    || targetRef == null || strategy == null || minimumApprovals == null
                    || sourceDisposition == null) {
                throw new IllegalStateException("Incomplete persisted lifecycle transition declaration");
            }
            try {
                transitions.add(new LifecycleTransitionDeclaration(
                        new LifecycleOperation(operation),
                        new LifecycleSourceClass(sourceClassName, sourceClassRefPrefix),
                        permittedOriginRef,
                        targetRef,
                        MergeStrategy.valueOf(strategy.toUpperCase(java.util.Locale.ROOT)),
                        Integer.parseInt(minimumApprovals),
                        indexedValues(fields, prefix + "requiredChecks."),
                        SourceDisposition.valueOf(sourceDisposition.toUpperCase(java.util.Locale.ROOT))));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException("Unsupported persisted lifecycle transition declaration", invalid);
            }
        }
        return List.copyOf(transitions);
    }

    private static List<CompatibleUpgradeDeclaration> decodeCompatibleUpgrades(
            Map<String, String> fields) {
        List<CompatibleUpgradeDeclaration> upgrades = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "compatibleUpgrades.%04d.".formatted(index);
            String sourceVersion = fields.get(prefix + "sourceVersion");
            String sourceHash = fields.get(prefix + "sourceSemanticHash");
            if (sourceVersion == null && sourceHash == null) {
                break;
            }
            List<String> requiredRefNames = indexedValues(fields, prefix + "requiredRefs.");
            if (sourceVersion == null || sourceHash == null || requiredRefNames.isEmpty()) {
                throw new IllegalStateException("Incomplete persisted compatible-upgrade declaration");
            }
            try {
                upgrades.add(new CompatibleUpgradeDeclaration(
                        sourceVersion,
                        sourceHash,
                        requiredRefNames.stream().map(RequiredRef::new).toList()));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException("Unsupported persisted compatible-upgrade declaration", invalid);
            }
        }
        return List.copyOf(upgrades);
    }

    private static List<String> indexedValues(Map<String, String> fields, String prefix) {
        List<String> values = new ArrayList<>();
        for (int index = 0; ; index++) {
            String value = fields.get(prefix + "%04d".formatted(index));
            if (value == null) {
                break;
            }
            values.add(value);
        }
        return values;
    }
}
