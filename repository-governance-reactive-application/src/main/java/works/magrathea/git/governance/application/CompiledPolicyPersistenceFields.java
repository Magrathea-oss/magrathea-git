package works.magrathea.git.governance.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.IntegrationTarget;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationId;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOperation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceClass;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RequiredRef;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportReintegration;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.InteractionBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleInteractionRule;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationBehavior;
import works.magrathea.git.repository.governance.domain.lifecycle.ReintegrationMode;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;
import works.magrathea.git.repository.governance.domain.rules.ExactMatcher;
import works.magrathea.git.repository.governance.domain.rules.Rule;
import works.magrathea.git.repository.governance.domain.rules.RuleEffect;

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
        List<LifecycleStartDeclaration> starts =
                compiledPolicy.snapshot().lifecycleStartDeclarations();
        for (int index = 0; index < starts.size(); index++) {
            String prefix = "lifecycleStarts.%04d.".formatted(index);
            LifecycleStartDeclaration start = starts.get(index);
            fields.put(prefix + "operation", start.operation().name());
            fields.put(prefix + "exactOriginRef", start.exactOriginRef());
            fields.put(prefix + "destinationPrefix", start.destinationPrefix());
            fields.put(prefix + "instanceMapping", start.instanceMapping().name());
        }
        List<LifecycleAbandonDeclaration> abandons =
                compiledPolicy.snapshot().lifecycleAbandonDeclarations();
        for (int index = 0; index < abandons.size(); index++) {
            String prefix = "lifecycleAbandons.%04d.".formatted(index);
            LifecycleAbandonDeclaration abandon = abandons.get(index);
            fields.put(prefix + "operation", abandon.operation().name());
            fields.put(prefix + "lifecycleClass.name", abandon.lifecycleClass().name());
            fields.put(prefix + "lifecycleClass.refPrefix", abandon.lifecycleClass().refPrefix());
            fields.put(prefix + "instanceMapping", abandon.instanceMapping().name());
            fields.put(prefix + "sourceDisposition", abandon.sourceDisposition().name());
        }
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
        List<LifecycleCompletionDeclaration> completions =
                compiledPolicy.snapshot().lifecycleCompletionDeclarations();
        for (int index = 0; index < completions.size(); index++) {
            String prefix = "lifecycleCompletions.%04d.".formatted(index);
            LifecycleCompletionDeclaration completion = completions.get(index);
            fields.put(prefix + "operation", completion.operation().name());
            fields.put(prefix + "sourceClass.name", completion.sourceClass().name());
            fields.put(prefix + "sourceClass.refPrefix", completion.sourceClass().refPrefix());
            fields.put(prefix + "instanceMapping", completion.instanceMapping().name());
            fields.put(prefix + "permittedOriginRef", completion.permittedOriginRef());
            fields.put(prefix + "originAncestry", completion.originAncestry().name());
            fields.put(prefix + "minimumApprovals", Integer.toString(completion.minimumApprovals()));
            for (int checkIndex = 0; checkIndex < completion.requiredChecks().size(); checkIndex++) {
                fields.put(prefix + "requiredChecks.%04d".formatted(checkIndex),
                        completion.requiredChecks().get(checkIndex));
            }
            for (int integrationIndex = 0;
                    integrationIndex < completion.integrations().size(); integrationIndex++) {
                String integrationPrefix = prefix + "integrations.%04d.".formatted(integrationIndex);
                LifecycleIntegrationDeclaration integration =
                        completion.integrations().get(integrationIndex);
                fields.put(integrationPrefix + "id", integration.id().value());
                fields.put(integrationPrefix + "targetRef", integration.exactTargetRef());
                fields.put(integrationPrefix + "mergeStrategy", integration.mergeStrategy().name());
            }
            completion.reintegration().ifPresent(reintegration -> {
                fields.put(prefix + "reintegration.integration", reintegration.integration().value());
                fields.put(prefix + "reintegration.behavior.mode",
                        reintegration.behavior().mode().name());
                fields.put(prefix + "reintegration.behavior.activeType",
                        reintegration.behavior().activeType());
                fields.put(prefix + "reintegration.behavior.fallbackRef",
                        reintegration.behavior().fallbackRef());
                fields.put(prefix + "reintegration.behavior.noActiveRef",
                        reintegration.behavior().noActiveRef());
                fields.put(prefix + "reintegration.fallbackTargetRef", reintegration.fallbackTargetRef());
                fields.put(prefix + "reintegration.activeSourceClass.name",
                        reintegration.activeSourceClass().name());
                fields.put(prefix + "reintegration.activeSourceClass.refPrefix",
                        reintegration.activeSourceClass().refPrefix());
                reintegration.interactionRule().ifPresent(rule -> {
                    fields.put(prefix + "reintegration.interactionRule.activeType", rule.activeType());
                    fields.put(prefix + "reintegration.interactionRule.behavior",
                            rule.behavior().name());
                    for (int roleIndex = 0; roleIndex < rule.targetRoles().size(); roleIndex++) {
                        fields.put(prefix + "reintegration.interactionRule.targetRoles.%04d".formatted(roleIndex),
                                rule.targetRoles().get(roleIndex));
                    }
                    fields.put(prefix + "reintegration.interactionRule.fallbackRef", rule.fallbackRef());
                });
            });
            fields.put(prefix + "tag.exactPrefix", completion.tag().exactPrefix());
            fields.put(prefix + "tag.instanceMapping", completion.tag().instanceMapping().name());
            fields.put(prefix + "tag.form", completion.tag().form().name());
            fields.put(prefix + "tag.signing", completion.tag().signing().name());
            fields.put(prefix + "tag.targetIntegration", completion.tag().targetIntegration().value());
            fields.put(prefix + "sourceDisposition", completion.sourceDisposition().name());
            fields.put(prefix + "atomicity", completion.atomicity().name());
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
        List<DisposableRefDeclaration> disposableDecls =
                compiledPolicy.disposableRefDeclarations();
        for (int index = 0; index < disposableDecls.size(); index++) {
            String prefix = "disposableRefDeclarations.%04d.".formatted(index);
            DisposableRefDeclaration decl = disposableDecls.get(index);
            fields.put(prefix + "operation", decl.operation());
            fields.put(prefix + "exactDisposablePrefix", decl.exactDisposablePrefix());
            fields.put(prefix + "exactBaseRef", decl.exactBaseRef());
            fields.put(prefix + "reachabilityLimit", Integer.toString(decl.reachabilityLimit()));
            fields.put(prefix + "reviewRequired", Boolean.toString(decl.reviewRequired()));
        }
        List<SupportFinishDeclaration> supportFinishes =
                compiledPolicy.snapshot().supportFinishDeclarations();
        for (int index = 0; index < supportFinishes.size(); index++) {
            String prefix = "supportFinishDeclarations.%04d.".formatted(index);
            SupportFinishDeclaration decl = supportFinishes.get(index);
            fields.put(prefix + "operation", decl.operation().name());
            fields.put(prefix + "sourceClass.name", decl.sourceClass().name());
            fields.put(prefix + "sourceClass.refPrefix", decl.sourceClass().refPrefix());
            fields.put(prefix + "instanceMapping", decl.instanceMapping().name());
            fields.put(prefix + "permittedOriginRef", decl.permittedOriginRef());
            fields.put(prefix + "originAncestry", decl.originAncestry().name());
            fields.put(prefix + "minimumApprovals", Integer.toString(decl.minimumApprovals()));
            for (int checkIndex = 0; checkIndex < decl.requiredChecks().size(); checkIndex++) {
                fields.put(prefix + "requiredChecks.%04d".formatted(checkIndex),
                        decl.requiredChecks().get(checkIndex));
            }
            fields.put(prefix + "integration.id", decl.integration().id().value());
            fields.put(prefix + "integration.exactTargetRef", decl.integration().exactTargetRef());
            fields.put(prefix + "integration.mergeStrategy",
                    decl.integration().mergeStrategy().name().toLowerCase(java.util.Locale.ROOT));
            fields.put(prefix + "tag.exactPrefix", decl.tag().exactPrefix());
            fields.put(prefix + "tag.instanceMapping", decl.tag().instanceMapping().name());
            fields.put(prefix + "tag.form", decl.tag().form().name());
            fields.put(prefix + "tag.signing", decl.tag().signing().name());
            fields.put(prefix + "tag.targetIntegration", decl.tag().targetIntegration().value());
            fields.put(prefix + "sourceDisposition", decl.sourceDisposition().name());
            fields.put(prefix + "integrationTarget", decl.integrationTarget().name());
            fields.put(prefix + "reintegration", decl.reintegration().name());
        }
        compiledPolicy.crossRepositoryIntegrationDeclaration().ifPresent(cross -> {
            fields.put("crossRepositoryIntegrations.%04d.sourceRepositoryLocator".formatted(0),
                    cross.sourceRepositoryLocator());
            fields.put("crossRepositoryIntegrations.%04d.exactSourceRef".formatted(0),
                    cross.exactSourceRef());
            fields.put("crossRepositoryIntegrations.%04d.targetRepositoryLocator".formatted(0),
                    cross.targetRepositoryLocator());
            fields.put("crossRepositoryIntegrations.%04d.exactTargetRef".formatted(0),
                    cross.exactTargetRef());
            fields.put("crossRepositoryIntegrations.%04d.allowedStrategy".formatted(0),
                    cross.allowedStrategy().name().toLowerCase(java.util.Locale.ROOT));
            for (int checkIndex = 0; checkIndex < cross.requiredSourceChecks().size(); checkIndex++) {
                fields.put("crossRepositoryIntegrations.%04d.requiredSourceChecks.%04d".formatted(0, checkIndex),
                        cross.requiredSourceChecks().get(checkIndex));
            }
            for (int checkIndex = 0; checkIndex < cross.requiredTargetChecks().size(); checkIndex++) {
                fields.put("crossRepositoryIntegrations.%04d.requiredTargetChecks.%04d".formatted(0, checkIndex),
                        cross.requiredTargetChecks().get(checkIndex));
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
        BootstrapDeclaration bootstrap = decodeBootstrap(fields);
        PullRequestMergeDeclaration merge = decodePullRequestMerge(fields);
        List<LifecycleStartDeclaration> starts = decodeLifecycleStarts(fields);
        List<LifecycleAbandonDeclaration> abandons = decodeLifecycleAbandons(fields);
        List<LifecycleTransitionDeclaration> transitions = decodeLifecycleTransitions(fields);
        List<CompatibleUpgradeDeclaration> upgrades = decodeCompatibleUpgrades(fields);
        List<LifecycleCompletionDeclaration> completions = decodeLifecycleCompletions(fields);
        String apiVersion = fields.get("schema.apiVersion");
        if (!starts.isEmpty() || !abandons.isEmpty()) {
            if (!"magrathea.repository-governance.policy/v2".equals(apiVersion)
                    || bootstrap != null || merge != null || !transitions.isEmpty()
                    || !upgrades.isEmpty() || !completions.isEmpty() || starts.isEmpty()) {
                throw new IllegalStateException("Unsupported mixed persisted schema-v2 policy semantics");
            }
            return CompiledPolicy.withLifecycleDeclarations(rules, starts, abandons);
        }
        if ("magrathea.repository-governance.policy/v2".equals(apiVersion)) {
            throw new IllegalStateException("Persisted schema-v2 policy lacks supported semantics");
        }
        List<SupportFinishDeclaration> supportFinishes = decodeSupportFinishDeclarations(fields);
        List<DisposableRefDeclaration> disposableDecls = decodeDisposableRefDeclarations(fields);
        Optional<CrossRepositoryIntegrationDeclaration> crossIntegration =
                decodeCrossRepositoryIntegration(fields);
        if (!disposableDecls.isEmpty()) {
            return CompiledPolicy.withDisposableRefDeclarations(rules, disposableDecls);
        }
        if (crossIntegration.isPresent()) {
            return CompiledPolicy.withCrossRepositoryIntegrationDeclaration(rules, crossIntegration.orElseThrow());
        }
        return new CompiledPolicy(
                rules, Optional.ofNullable(bootstrap), Optional.ofNullable(merge), transitions, upgrades,
                completions, supportFinishes);
    }

    private static List<LifecycleStartDeclaration> decodeLifecycleStarts(
            Map<String, String> fields) {
        List<LifecycleStartDeclaration> starts = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "lifecycleStarts.%04d.".formatted(index);
            String operation = fields.get(prefix + "operation");
            if (operation == null) {
                break;
            }
            String origin = fields.get(prefix + "exactOriginRef");
            String destination = fields.get(prefix + "destinationPrefix");
            String mapping = fields.get(prefix + "instanceMapping");
            if (origin == null || destination == null || mapping == null) {
                throw new IllegalStateException("Incomplete persisted lifecycle start declaration");
            }
            try {
                starts.add(new LifecycleStartDeclaration(
                        new LifecycleOperation(operation),
                        origin,
                        destination,
                        LifecycleInstanceMapping.valueOf(mapping)));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException(
                        "Unsupported persisted lifecycle start declaration", invalid);
            }
        }
        return List.copyOf(starts);
    }

    private static List<LifecycleAbandonDeclaration> decodeLifecycleAbandons(
            Map<String, String> fields) {
        List<LifecycleAbandonDeclaration> abandons = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "lifecycleAbandons.%04d.".formatted(index);
            String operation = fields.get(prefix + "operation");
            if (operation == null) {
                break;
            }
            String className = fields.get(prefix + "lifecycleClass.name");
            String classPrefix = fields.get(prefix + "lifecycleClass.refPrefix");
            String mapping = fields.get(prefix + "instanceMapping");
            String disposition = fields.get(prefix + "sourceDisposition");
            if (className == null || classPrefix == null || mapping == null || disposition == null) {
                throw new IllegalStateException(
                        "Incomplete persisted lifecycle abandonment declaration");
            }
            try {
                abandons.add(new LifecycleAbandonDeclaration(
                        new LifecycleOperation(operation),
                        new LifecycleSourceClass(className, classPrefix),
                        LifecycleInstanceMapping.valueOf(mapping),
                        SourceDisposition.valueOf(disposition)));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException(
                        "Unsupported persisted lifecycle abandonment declaration", invalid);
            }
        }
        return List.copyOf(abandons);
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
                    works.magrathea.git.repository.governance.domain.bootstrap.AtomicityRequirement
                            .valueOf(atomicity.toUpperCase(java.util.Locale.ROOT)));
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

    private static List<LifecycleCompletionDeclaration> decodeLifecycleCompletions(
            Map<String, String> fields) {
        List<LifecycleCompletionDeclaration> completions = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "lifecycleCompletions.%04d.".formatted(index);
            String operation = fields.get(prefix + "operation");
            if (operation == null) break;
            String sourceClassName = fields.get(prefix + "sourceClass.name");
            String sourceClassRefPrefix = fields.get(prefix + "sourceClass.refPrefix");
            String instanceMapping = fields.get(prefix + "instanceMapping");
            String permittedOriginRef = fields.get(prefix + "permittedOriginRef");
            String originAncestry = fields.get(prefix + "originAncestry");
            String minimumApprovals = fields.get(prefix + "minimumApprovals");
            String tagPrefix = fields.get(prefix + "tag.exactPrefix");
            String tagInstanceMapping = fields.get(prefix + "tag.instanceMapping");
            String tagForm = fields.get(prefix + "tag.form");
            String tagSigning = fields.get(prefix + "tag.signing");
            String tagTargetIntegration = fields.get(prefix + "tag.targetIntegration");
            String sourceDisposition = fields.get(prefix + "sourceDisposition");
            String atomicity = fields.get(prefix + "atomicity");
            if (sourceClassName == null || sourceClassRefPrefix == null || instanceMapping == null
                    || permittedOriginRef == null || originAncestry == null || minimumApprovals == null
                    || tagPrefix == null || tagInstanceMapping == null || tagForm == null
                    || tagSigning == null || tagTargetIntegration == null
                    || sourceDisposition == null || atomicity == null) {
                throw new IllegalStateException("Incomplete persisted lifecycle completion declaration");
            }
            List<LifecycleIntegrationDeclaration> integrations = new ArrayList<>();
            for (int integrationIndex = 0; ; integrationIndex++) {
                String integrationPrefix = prefix + "integrations.%04d.".formatted(integrationIndex);
                String id = fields.get(integrationPrefix + "id");
                if (id == null) break;
                String targetRef = fields.get(integrationPrefix + "targetRef");
                String strategy = fields.get(integrationPrefix + "mergeStrategy");
                if (targetRef == null || strategy == null) {
                    throw new IllegalStateException("Incomplete persisted lifecycle integration declaration");
                }
                integrations.add(new LifecycleIntegrationDeclaration(
                        new LifecycleIntegrationId(id), targetRef,
                        MergeStrategy.valueOf(strategy.toUpperCase(java.util.Locale.ROOT))));
            }
            try {
                LifecycleInstanceMapping mapping = LifecycleInstanceMapping.valueOf(
                        instanceMapping.toUpperCase(java.util.Locale.ROOT));
                String reintegrationIntegration = fields.get(prefix + "reintegration.integration");
                String reintegrationMode = fields.get(prefix + "reintegration.behavior.mode");
                String reintegrationActiveType = fields.get(prefix + "reintegration.behavior.activeType");
                String reintegrationFallbackRef = fields.get(prefix + "reintegration.behavior.fallbackRef");
                String reintegrationNoActiveRef = fields.get(prefix + "reintegration.behavior.noActiveRef");
                String reintegrationFallback = fields.get(prefix + "reintegration.fallbackTargetRef");
                String activeClassName = fields.get(prefix + "reintegration.activeSourceClass.name");
                String activeClassPrefix = fields.get(prefix + "reintegration.activeSourceClass.refPrefix");
                boolean anyReintegration = reintegrationIntegration != null || reintegrationMode != null
                        || reintegrationFallback != null || activeClassName != null || activeClassPrefix != null;
                boolean completeReintegration = reintegrationIntegration != null && reintegrationMode != null
                        && reintegrationActiveType != null && reintegrationFallbackRef != null
                        && reintegrationNoActiveRef != null && reintegrationFallback != null
                        && activeClassName != null && activeClassPrefix != null;
                if (anyReintegration && !completeReintegration) {
                    throw new IllegalStateException(
                            "Incomplete persisted lifecycle reintegration declaration");
                }
                Optional<LifecycleReintegrationDeclaration> reintegration = completeReintegration
                        ? Optional.of(new LifecycleReintegrationDeclaration(
                                new LifecycleIntegrationId(reintegrationIntegration),
                                new ReintegrationBehavior(
                                        ReintegrationMode.valueOf(
                                                reintegrationMode.toUpperCase(java.util.Locale.ROOT)),
                                        reintegrationActiveType,
                                        reintegrationFallbackRef,
                                        reintegrationNoActiveRef),
                                reintegrationFallback,
                                new LifecycleSourceClass(activeClassName, activeClassPrefix),
                                decodeInteractionRule(prefix, fields)))
                        : Optional.empty();
                completions.add(new LifecycleCompletionDeclaration(
                        new LifecycleOperation(operation),
                        new LifecycleSourceClass(sourceClassName, sourceClassRefPrefix), mapping,
                        permittedOriginRef,
                        LifecycleOriginAncestry.valueOf(originAncestry.toUpperCase(java.util.Locale.ROOT)),
                        Integer.parseInt(minimumApprovals),
                        indexedValues(fields, prefix + "requiredChecks."), integrations,
                        new LifecycleTagDeclaration(
                                tagPrefix,
                                LifecycleInstanceMapping.valueOf(
                                        tagInstanceMapping.toUpperCase(java.util.Locale.ROOT)),
                                LifecycleTagForm.valueOf(tagForm.toUpperCase(java.util.Locale.ROOT)),
                                LifecycleTagSigning.valueOf(tagSigning.toUpperCase(java.util.Locale.ROOT)),
                                new LifecycleIntegrationId(tagTargetIntegration)),
                        SourceDisposition.valueOf(sourceDisposition.toUpperCase(java.util.Locale.ROOT)),
                        AtomicityRequirement.valueOf(atomicity.toUpperCase(java.util.Locale.ROOT)),
                        reintegration));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException(
                        "Unsupported persisted lifecycle completion declaration", invalid);
            }
        }
        return List.copyOf(completions);
    }

    private static Optional<LifecycleInteractionRule> decodeInteractionRule(
            String prefix, Map<String, String> fields) {
        String ruleActiveType = fields.get(prefix + "reintegration.interactionRule.activeType");
        String ruleBehavior = fields.get(prefix + "reintegration.interactionRule.behavior");
        String ruleFallbackRef = fields.get(prefix + "reintegration.interactionRule.fallbackRef");
        List<String> ruleTargetRoles = indexedValues(
                fields, prefix + "reintegration.interactionRule.targetRoles.");
        if (ruleActiveType == null && ruleBehavior == null && ruleFallbackRef == null
                && ruleTargetRoles.isEmpty()) {
            return Optional.empty();
        }
        if (ruleActiveType == null || ruleBehavior == null || ruleFallbackRef == null) {
            throw new IllegalStateException(
                    "Incomplete persisted lifecycle interaction rule");
        }
        try {
            return Optional.of(new LifecycleInteractionRule(
                    ruleActiveType,
                    InteractionBehavior.valueOf(ruleBehavior.toUpperCase(java.util.Locale.ROOT)),
                    ruleTargetRoles,
                    ruleFallbackRef));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException(
                    "Unsupported persisted lifecycle interaction rule", invalid);
        }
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

    private static List<DisposableRefDeclaration> decodeDisposableRefDeclarations(
            Map<String, String> fields) {
        List<DisposableRefDeclaration> declarations = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "disposableRefDeclarations.%04d.".formatted(index);
            String operation = fields.get(prefix + "operation");
            if (operation == null) {
                break;
            }
            String exactDisposablePrefix = fields.get(prefix + "exactDisposablePrefix");
            String exactBaseRef = fields.get(prefix + "exactBaseRef");
            String reachabilityLimit = fields.get(prefix + "reachabilityLimit");
            String reviewRequired = fields.get(prefix + "reviewRequired");
            if (exactDisposablePrefix == null || exactBaseRef == null
                    || reachabilityLimit == null || reviewRequired == null) {
                throw new IllegalStateException(
                        "Incomplete persisted disposable ref declaration");
            }
            try {
                declarations.add(new DisposableRefDeclaration(
                        operation,
                        exactDisposablePrefix,
                        exactBaseRef,
                        Integer.parseInt(reachabilityLimit),
                        Boolean.parseBoolean(reviewRequired)));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException(
                        "Unsupported persisted disposable ref declaration", invalid);
            }
        }
        return List.copyOf(declarations);
    }

    private static List<SupportFinishDeclaration> decodeSupportFinishDeclarations(
            Map<String, String> fields) {
        List<SupportFinishDeclaration> declarations = new ArrayList<>();
        for (int index = 0; ; index++) {
            String prefix = "supportFinishDeclarations.%04d.".formatted(index);
            String operation = fields.get(prefix + "operation");
            if (operation == null) {
                break;
            }
            String sourceClassName = fields.get(prefix + "sourceClass.name");
            String sourceClassRefPrefix = fields.get(prefix + "sourceClass.refPrefix");
            String instanceMapping = fields.get(prefix + "instanceMapping");
            String permittedOriginRef = fields.get(prefix + "permittedOriginRef");
            String originAncestry = fields.get(prefix + "originAncestry");
            String minimumApprovals = fields.get(prefix + "minimumApprovals");
            String integrationId = fields.get(prefix + "integration.id");
            String integrationTargetRef = fields.get(prefix + "integration.exactTargetRef");
            String integrationStrategy = fields.get(prefix + "integration.mergeStrategy");
            String tagExactPrefix = fields.get(prefix + "tag.exactPrefix");
            String tagInstanceMapping = fields.get(prefix + "tag.instanceMapping");
            String tagForm = fields.get(prefix + "tag.form");
            String tagSigning = fields.get(prefix + "tag.signing");
            String tagTargetIntegration = fields.get(prefix + "tag.targetIntegration");
            String sourceDisposition = fields.get(prefix + "sourceDisposition");
            String integrationTarget = fields.get(prefix + "integrationTarget");
            String reintegration = fields.get(prefix + "reintegration");
            if (sourceClassName == null || sourceClassRefPrefix == null || instanceMapping == null
                    || permittedOriginRef == null || originAncestry == null || minimumApprovals == null
                    || integrationId == null || integrationTargetRef == null || integrationStrategy == null
                    || tagExactPrefix == null || tagInstanceMapping == null || tagForm == null
                    || tagSigning == null || tagTargetIntegration == null
                    || sourceDisposition == null || integrationTarget == null || reintegration == null) {
                throw new IllegalStateException(
                        "Incomplete persisted support finish declaration");
            }
            try {
                declarations.add(new SupportFinishDeclaration(
                        new LifecycleOperation(operation),
                        new LifecycleSourceClass(sourceClassName, sourceClassRefPrefix),
                        LifecycleInstanceMapping.valueOf(
                                instanceMapping.toUpperCase(java.util.Locale.ROOT)),
                        permittedOriginRef,
                        LifecycleOriginAncestry.valueOf(
                                originAncestry.toUpperCase(java.util.Locale.ROOT)),
                        Integer.parseInt(minimumApprovals),
                        indexedValues(fields, prefix + "requiredChecks."),
                        new LifecycleIntegrationDeclaration(
                                new LifecycleIntegrationId(integrationId),
                                integrationTargetRef,
                                MergeStrategy.valueOf(
                                        integrationStrategy.toUpperCase(java.util.Locale.ROOT))),
                        new LifecycleTagDeclaration(
                                tagExactPrefix,
                                LifecycleInstanceMapping.valueOf(
                                        tagInstanceMapping.toUpperCase(java.util.Locale.ROOT)),
                                LifecycleTagForm.valueOf(
                                        tagForm.toUpperCase(java.util.Locale.ROOT)),
                                LifecycleTagSigning.valueOf(
                                        tagSigning.toUpperCase(java.util.Locale.ROOT)),
                                new LifecycleIntegrationId(tagTargetIntegration)),
                        SourceDisposition.valueOf(
                                sourceDisposition.toUpperCase(java.util.Locale.ROOT)),
                        IntegrationTarget.valueOf(
                                integrationTarget.toUpperCase(java.util.Locale.ROOT)),
                        SupportReintegration.valueOf(
                                reintegration.toUpperCase(java.util.Locale.ROOT))));
            } catch (IllegalArgumentException invalid) {
                throw new IllegalStateException(
                        "Unsupported persisted support finish declaration", invalid);
            }
        }
        return List.copyOf(declarations);
    }

    private static Optional<CrossRepositoryIntegrationDeclaration> decodeCrossRepositoryIntegration(
            Map<String, String> fields) {
        String sourceLocator = fields.get("crossRepositoryIntegrations.%04d.sourceRepositoryLocator".formatted(0));
        String exactSourceRef = fields.get("crossRepositoryIntegrations.%04d.exactSourceRef".formatted(0));
        String targetLocator = fields.get("crossRepositoryIntegrations.%04d.targetRepositoryLocator".formatted(0));
        String exactTargetRef = fields.get("crossRepositoryIntegrations.%04d.exactTargetRef".formatted(0));
        String allowedStrategy = fields.get("crossRepositoryIntegrations.%04d.allowedStrategy".formatted(0));
        if (sourceLocator == null && exactSourceRef == null && targetLocator == null
                && exactTargetRef == null && allowedStrategy == null) {
            return Optional.empty();
        }
        if (sourceLocator == null || exactSourceRef == null || targetLocator == null
                || exactTargetRef == null || allowedStrategy == null) {
            throw new IllegalStateException(
                    "Incomplete persisted cross-repository integration declaration");
        }
        List<String> requiredSourceChecks = indexedValues(
                fields, "crossRepositoryIntegrations.%04d.requiredSourceChecks.".formatted(0));
        List<String> requiredTargetChecks = indexedValues(
                fields, "crossRepositoryIntegrations.%04d.requiredTargetChecks.".formatted(0));
        try {
            return Optional.of(new CrossRepositoryIntegrationDeclaration(
                    sourceLocator, exactSourceRef, targetLocator, exactTargetRef,
                    works.magrathea.git.repository.governance.domain.merge.MergeStrategy.valueOf(allowedStrategy.toUpperCase(java.util.Locale.ROOT)),
                    requiredSourceChecks, requiredTargetChecks));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException(
                    "Unsupported persisted cross-repository integration declaration", invalid);
        }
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
