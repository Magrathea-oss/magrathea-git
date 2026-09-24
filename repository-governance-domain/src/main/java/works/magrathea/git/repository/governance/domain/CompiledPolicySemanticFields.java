package works.magrathea.git.repository.governance.domain;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.bootstrap.BootstrapDeclaration;
import works.magrathea.git.repository.governance.domain.integration.CrossRepositoryIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleAbandonDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleStartDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.RequiredRef;
import works.magrathea.git.repository.governance.domain.merge.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.rules.Rule;
import works.magrathea.git.repository.governance.domain.rules.RuleEffect;
import works.magrathea.git.repository.governance.domain.signing.TagSigningMode;

/**
 * Package-private semantic normalization fields for {@link CompiledPolicy}.
 * <p>
 * Extracts the {@code normalizedFields} method and all canonical ordering
 * comparators that are only used by {@code normalizedFields} or by the
 * {@code Snapshot} constructor sorting. Preserves exact semantic hashes,
 * parser/persistence contracts, and public API.
 */
final class CompiledPolicySemanticFields {

    static final Comparator<Rule> CANONICAL_RULE_ORDER = Comparator
            .comparingInt((Rule rule) ->
                    rule.effect() == RuleEffect.DENY ? 0 : 1)
            .thenComparing(rule -> rule.matcher().branch())
            .thenComparing(rule -> rule.matcher().path().orElse(""));
    static final Comparator<DisposableRefDeclaration> CANONICAL_DISPOSABLE_REF_ORDER = Comparator
            .comparing(DisposableRefDeclaration::operation)
            .thenComparing(DisposableRefDeclaration::exactDisposablePrefix)
            .thenComparing(DisposableRefDeclaration::exactBaseRef)
            .thenComparingInt(DisposableRefDeclaration::reachabilityLimit)
            .thenComparingInt(declaration -> declaration.reviewRequired() ? 1 : 0);
    static final Comparator<LifecycleStartDeclaration> CANONICAL_LIFECYCLE_START_ORDER = Comparator
            .comparing((LifecycleStartDeclaration declaration) ->
                    declaration.operation().name())
            .thenComparing(LifecycleStartDeclaration::exactOriginRef)
            .thenComparing(LifecycleStartDeclaration::destinationPrefix)
            .thenComparing(declaration -> declaration.instanceMapping().name());
    static final Comparator<LifecycleAbandonDeclaration> CANONICAL_LIFECYCLE_ABANDON_ORDER = Comparator
            .comparing((LifecycleAbandonDeclaration declaration) ->
                    declaration.operation().name())
            .thenComparing(declaration -> declaration.lifecycleClass().name())
            .thenComparing(declaration -> declaration.lifecycleClass().refPrefix())
            .thenComparing(declaration -> declaration.instanceMapping().name())
            .thenComparing(declaration -> declaration.sourceDisposition().name());
    static final Comparator<LifecycleTransitionDeclaration> CANONICAL_LIFECYCLE_ORDER = Comparator
            .comparing((LifecycleTransitionDeclaration declaration) -> declaration.operation().name())
            .thenComparing(declaration -> declaration.sourceClass().name())
            .thenComparing(declaration -> declaration.sourceClass().refPrefix())
            .thenComparing(LifecycleTransitionDeclaration::permittedOriginRef)
            .thenComparing(LifecycleTransitionDeclaration::targetRef)
            .thenComparing(declaration -> declaration.mergeStrategy().name())
            .thenComparingInt(LifecycleTransitionDeclaration::minimumApprovals)
            .thenComparing(LifecycleTransitionDeclaration::requiredChecks,
                    CompiledPolicySemanticFields::compareTextLists)
            .thenComparing(declaration -> declaration.sourceDisposition().name());
    static final Comparator<CompatibleUpgradeDeclaration> CANONICAL_UPGRADE_ORDER = Comparator
            .comparing(CompatibleUpgradeDeclaration::sourceVersion)
            .thenComparing(CompatibleUpgradeDeclaration::sourceSemanticHash)
            .thenComparing(CompatibleUpgradeDeclaration::requiredRefs,
                    CompiledPolicySemanticFields::compareRequiredRefs);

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

    private static int compareRequiredRefs(List<RequiredRef> left,
                                            List<RequiredRef> right) {
        int sharedSize = Math.min(left.size(), right.size());
        for (int index = 0; index < sharedSize; index++) {
            int comparison = left.get(index).compareTo(right.get(index));
            if (comparison != 0) {
                return comparison;
            }
        }
        return Integer.compare(left.size(), right.size());
    }

    static Map<String, String> normalizedFields(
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
            List<CompiledPolicy.SupportFinishDeclaration> supportFinishDeclarations,
            List<DisposableRefDeclaration> disposableRefDeclarations,
            Optional<CrossRepositoryIntegrationDeclaration> crossRepositoryIntegrationDeclaration,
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
            fields.put(prefix + "matcher.path.present",
                    Boolean.toString(rule.matcher().path().isPresent()));
            rule.matcher().path().ifPresent(
                    path -> fields.put(prefix + "matcher.path", path));
        }
        bootstrapDeclaration.ifPresent(bootstrap -> {
            fields.put("bootstrap.operation", bootstrap.operation().name());
            fields.put("bootstrap.atomicity", bootstrap.atomicity().name());
            fields.put("bootstrap.ref.count",
                    Integer.toString(bootstrap.exactRefs().size()));
            for (int index = 0; index < bootstrap.exactRefs().size(); index++) {
                fields.put("bootstrap.ref." + index, bootstrap.exactRefs().get(index));
            }
        });
        pullRequestMergeDeclaration.ifPresent(merge -> {
            fields.put("merge.target.count",
                    Integer.toString(merge.exactTargetRefs().size()));
            for (int index = 0; index < merge.exactTargetRefs().size(); index++) {
                fields.put("merge.target." + index, merge.exactTargetRefs().get(index));
            }
            fields.put("merge.strategy.count",
                    Integer.toString(merge.allowedStrategies().size()));
            for (int index = 0; index < merge.allowedStrategies().size(); index++) {
                fields.put("merge.strategy." + index,
                        merge.allowedStrategies().get(index).name());
            }
            fields.put("merge.minimumApprovals",
                    Integer.toString(merge.minimumApprovals()));
            fields.put("merge.requiredCheck.count",
                    Integer.toString(merge.requiredChecks().size()));
            for (int index = 0; index < merge.requiredChecks().size(); index++) {
                fields.put("merge.requiredCheck." + index,
                        merge.requiredChecks().get(index));
            }
        });
        if (!lifecycleTransitionDeclarations.isEmpty()) {
            fields.put("lifecycle.transition.count",
                    Integer.toString(lifecycleTransitionDeclarations.size()));
            for (int index = 0; index < lifecycleTransitionDeclarations.size(); index++) {
                LifecycleTransitionDeclaration declaration = lifecycleTransitionDeclarations.get(index);
                String prefix = "lifecycle.transition." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "sourceClass.name",
                        declaration.sourceClass().name());
                fields.put(prefix + "sourceClass.refPrefix",
                        declaration.sourceClass().refPrefix());
                fields.put(prefix + "permittedOriginRef",
                        declaration.permittedOriginRef());
                fields.put(prefix + "targetRef", declaration.targetRef());
                fields.put(prefix + "mergeStrategy",
                        declaration.mergeStrategy().name());
                fields.put(prefix + "minimumApprovals",
                        Integer.toString(declaration.minimumApprovals()));
                fields.put(prefix + "requiredCheck.count",
                        Integer.toString(declaration.requiredChecks().size()));
                for (int checkIndex = 0;
                        checkIndex < declaration.requiredChecks().size();
                        checkIndex++) {
                    fields.put(prefix + "requiredCheck." + checkIndex,
                            declaration.requiredChecks().get(checkIndex));
                }
                fields.put(prefix + "sourceDisposition",
                        declaration.sourceDisposition().name());
            }
        }
        if (!lifecycleCompletionDeclarations.isEmpty()) {
            fields.put("lifecycle.completion.count",
                    Integer.toString(lifecycleCompletionDeclarations.size()));
            for (int index = 0; index < lifecycleCompletionDeclarations.size(); index++) {
                LifecycleCompletionDeclaration declaration = lifecycleCompletionDeclarations.get(index);
                String prefix = "lifecycle.completion." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "sourceClass.name",
                        declaration.sourceClass().name());
                fields.put(prefix + "sourceClass.refPrefix",
                        declaration.sourceClass().refPrefix());
                fields.put(prefix + "instanceMapping",
                        declaration.instanceMapping().name());
                fields.put(prefix + "permittedOriginRef",
                        declaration.permittedOriginRef());
                fields.put(prefix + "originAncestry",
                        declaration.originAncestry().name());
                fields.put(prefix + "minimumApprovals",
                        Integer.toString(declaration.minimumApprovals()));
                fields.put(prefix + "requiredCheck.count",
                        Integer.toString(declaration.requiredChecks().size()));
                for (int checkIndex = 0;
                        checkIndex < declaration.requiredChecks().size();
                        checkIndex++) {
                    fields.put(prefix + "requiredCheck." + checkIndex,
                            declaration.requiredChecks().get(checkIndex));
                }
                fields.put(prefix + "integration.count",
                        Integer.toString(declaration.integrations().size()));
                for (int integrationIndex = 0;
                        integrationIndex < declaration.integrations().size();
                        integrationIndex++) {
                    LifecycleIntegrationDeclaration integration =
                            declaration.integrations().get(integrationIndex);
                    String integrationPrefix =
                            prefix + "integration." + integrationIndex + ".";
                    fields.put(integrationPrefix + "id",
                            integration.id().value());
                    fields.put(integrationPrefix + "exactTargetRef",
                            integration.exactTargetRef());
                    fields.put(integrationPrefix + "mergeStrategy",
                            integration.mergeStrategy().name());
                }
                declaration.reintegration().ifPresent(reintegration -> {
                    fields.put(prefix + "reintegration.integration",
                            reintegration.integration().value());
                    fields.put(prefix + "reintegration.behavior.mode",
                            reintegration.behavior().mode().name());
                    fields.put(prefix + "reintegration.behavior.activeType",
                            reintegration.behavior().activeType());
                    fields.put(prefix + "reintegration.behavior.fallbackRef",
                            reintegration.behavior().fallbackRef());
                    fields.put(prefix + "reintegration.behavior.noActiveRef",
                            reintegration.behavior().noActiveRef());
                    fields.put(prefix + "reintegration.fallbackTargetRef",
                            reintegration.fallbackTargetRef());
                    fields.put(prefix + "reintegration.activeSourceClass.name",
                            reintegration.activeSourceClass().name());
                    fields.put(prefix + "reintegration.activeSourceClass.refPrefix",
                            reintegration.activeSourceClass().refPrefix());
                    reintegration.interactionRule().ifPresent(interactionRule -> {
                        String interactionPrefix = prefix + "reintegration.interactionRule.";
                        fields.put(interactionPrefix + "activeType",
                                interactionRule.activeType());
                        fields.put(interactionPrefix + "behavior",
                                interactionRule.behavior().name());
                        fields.put(interactionPrefix + "targetRole.count",
                                Integer.toString(interactionRule.targetRoles().size()));
                        for (int roleIndex = 0;
                                roleIndex < interactionRule.targetRoles().size();
                                roleIndex++) {
                            fields.put(interactionPrefix + "targetRole." + roleIndex,
                                    interactionRule.targetRoles().get(roleIndex));
                        }
                        fields.put(interactionPrefix + "fallbackRef",
                                interactionRule.fallbackRef());
                    });
                });
                fields.put(prefix + "tag.exactPrefix",
                        declaration.tag().exactPrefix());
                fields.put(prefix + "tag.instanceMapping",
                        declaration.tag().instanceMapping().name());
                fields.put(prefix + "tag.form",
                        declaration.tag().form().name());
                fields.put(prefix + "tag.signing",
                        declaration.tag().signing().name());
                fields.put(prefix + "tag.targetIntegration",
                        declaration.tag().targetIntegration().value());
                fields.put(prefix + "sourceDisposition",
                        declaration.sourceDisposition().name());
                fields.put(prefix + "atomicity",
                        declaration.atomicity().name());
            }
        }
        if (!lifecycleStartDeclarations.isEmpty()) {
            fields.put("lifecycle.start.count",
                    Integer.toString(lifecycleStartDeclarations.size()));
            for (int index = 0; index < lifecycleStartDeclarations.size(); index++) {
                LifecycleStartDeclaration declaration = lifecycleStartDeclarations.get(index);
                String prefix = "lifecycle.start." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "exactOriginRef",
                        declaration.exactOriginRef());
                fields.put(prefix + "destinationPrefix",
                        declaration.destinationPrefix());
                fields.put(prefix + "instanceMapping",
                        declaration.instanceMapping().name());
                fields.put(prefix + "reviewPrecondition",
                        declaration.reviewPrecondition().name());
                fields.put(prefix + "activeInstanceMaximum",
                        declaration.activeInstanceMaximum().name());
            }
        }
        if (!lifecycleAbandonDeclarations.isEmpty()) {
            fields.put("lifecycle.abandon.count",
                    Integer.toString(lifecycleAbandonDeclarations.size()));
            for (int index = 0; index < lifecycleAbandonDeclarations.size(); index++) {
                LifecycleAbandonDeclaration declaration = lifecycleAbandonDeclarations.get(index);
                String prefix = "lifecycle.abandon." + index + ".";
                fields.put(prefix + "operation", declaration.operation().name());
                fields.put(prefix + "lifecycleClass.name",
                        declaration.lifecycleClass().name());
                fields.put(prefix + "lifecycleClass.refPrefix",
                        declaration.lifecycleClass().refPrefix());
                fields.put(prefix + "instanceMapping",
                        declaration.instanceMapping().name());
                fields.put(prefix + "sourceDisposition",
                        declaration.sourceDisposition().name());
                fields.put(prefix + "ancestry",
                        declaration.ancestry().name());
                fields.put(prefix + "precondition",
                        declaration.precondition().name());
                fields.put(prefix + "refScope",
                        declaration.refScope().name());
                fields.put(prefix + "commitDisposition",
                        declaration.commitDisposition().name());
                fields.put(prefix + "pullRequestDisposition",
                        declaration.pullRequestDisposition().name());
            }
        }
        if (!compatibleUpgradeDeclarations.isEmpty()) {
            fields.put("compatibleUpgrade.count",
                    Integer.toString(compatibleUpgradeDeclarations.size()));
            for (int index = 0; index < compatibleUpgradeDeclarations.size(); index++) {
                CompatibleUpgradeDeclaration declaration = compatibleUpgradeDeclarations.get(index);
                String prefix = "compatibleUpgrade." + index + ".";
                fields.put(prefix + "sourceVersion",
                        declaration.sourceVersion());
                fields.put(prefix + "sourceSemanticHash",
                        declaration.sourceSemanticHash());
                fields.put(prefix + "requiredRef.count",
                        Integer.toString(declaration.requiredRefs().size()));
                for (int refIndex = 0;
                        refIndex < declaration.requiredRefs().size();
                        refIndex++) {
                    fields.put(prefix + "requiredRef." + refIndex,
                            declaration.requiredRefs().get(refIndex).exactRef());
                }
            }
        }
        if (!supportFinishDeclarations.isEmpty()) {
            fields.put("support.finish.count",
                    Integer.toString(supportFinishDeclarations.size()));
            for (int index = 0; index < supportFinishDeclarations.size(); index++) {
                CompiledPolicy.SupportFinishDeclaration declaration =
                        supportFinishDeclarations.get(index);
                String prefix = "support.finish." + index + ".";
                fields.put(prefix + "operation",
                        declaration.operation().name());
                fields.put(prefix + "sourceClass.name",
                        declaration.sourceClass().name());
                fields.put(prefix + "sourceClass.refPrefix",
                        declaration.sourceClass().refPrefix());
                fields.put(prefix + "permittedOriginRef",
                        declaration.permittedOriginRef());
                fields.put(prefix + "originAncestry",
                        declaration.originAncestry().name());
                fields.put(prefix + "minimumApprovals",
                        Integer.toString(declaration.minimumApprovals()));
                fields.put(prefix + "requiredCheck.count",
                        Integer.toString(declaration.requiredChecks().size()));
                for (int checkIndex = 0;
                        checkIndex < declaration.requiredChecks().size();
                        checkIndex++) {
                    fields.put(prefix + "requiredCheck." + checkIndex,
                            declaration.requiredChecks().get(checkIndex));
                }
                fields.put(prefix + "integration.id",
                        declaration.integration().id().value());
                fields.put(prefix + "integration.exactTargetRef",
                        declaration.integration().exactTargetRef());
                fields.put(prefix + "integration.mergeStrategy",
                        declaration.integration().mergeStrategy().name());
                fields.put(prefix + "tag.exactPrefix",
                        declaration.tag().exactPrefix());
                fields.put(prefix + "tag.instanceMapping",
                        declaration.tag().instanceMapping().name());
                fields.put(prefix + "tag.form",
                        declaration.tag().form().name());
                fields.put(prefix + "tag.signing",
                        declaration.tag().signing().name());
                fields.put(prefix + "tag.targetIntegration",
                        declaration.tag().targetIntegration().value());
                fields.put(prefix + "sourceDisposition",
                        declaration.sourceDisposition().name());
                fields.put(prefix + "integrationTarget",
                        declaration.integrationTarget().name());
                fields.put(prefix + "reintegration",
                        declaration.reintegration().name());
            }
        }
        if (!disposableRefDeclarations.isEmpty()) {
            fields.put("disposableRef.count", Integer.toString(disposableRefDeclarations.size()));
            for (int index = 0; index < disposableRefDeclarations.size(); index++) {
                DisposableRefDeclaration declaration = disposableRefDeclarations.get(index);
                String prefix = "disposableRef." + index + ".";
                fields.put(prefix + "operation", declaration.operation());
                fields.put(prefix + "exactDisposablePrefix", declaration.exactDisposablePrefix());
                fields.put(prefix + "exactBaseRef", declaration.exactBaseRef());
                fields.put(prefix + "reachabilityLimit", Integer.toString(declaration.reachabilityLimit()));
                fields.put(prefix + "reviewRequired", Boolean.toString(declaration.reviewRequired()));
            }
        }
        crossRepositoryIntegrationDeclaration.ifPresent(declaration -> {
            String prefix = "crossRepositoryIntegration.";
            fields.put(prefix + "sourceRepositoryLocator", declaration.sourceRepositoryLocator());
            fields.put(prefix + "exactSourceRef", declaration.exactSourceRef());
            fields.put(prefix + "targetRepositoryLocator", declaration.targetRepositoryLocator());
            fields.put(prefix + "exactTargetRef", declaration.exactTargetRef());
            fields.put(prefix + "allowedStrategy", declaration.allowedStrategy().name());
            fields.put(
                    prefix + "requiredSourceCheck.count",
                    Integer.toString(declaration.requiredSourceChecks().size()));
            for (int index = 0; index < declaration.requiredSourceChecks().size(); index++) {
                fields.put(
                        prefix + "requiredSourceCheck." + index,
                        declaration.requiredSourceChecks().get(index));
            }
            fields.put(
                    prefix + "requiredTargetCheck.count",
                    Integer.toString(declaration.requiredTargetChecks().size()));
            for (int index = 0; index < declaration.requiredTargetChecks().size(); index++) {
                fields.put(
                        prefix + "requiredTargetCheck." + index,
                        declaration.requiredTargetChecks().get(index));
            }
        });
        fields.put("tag.signing.mode", tagSigningMode.name());
        return fields;
    }

    private CompiledPolicySemanticFields() {
    }
}
