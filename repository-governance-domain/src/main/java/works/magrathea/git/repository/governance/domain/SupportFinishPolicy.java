package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExplanationFact;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.IntegrationTarget;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAnnotatedTagIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationState;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleParentOrder;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceDeleteIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishExplanation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SupportFinishFacts;

final class SupportFinishPolicy {
    private static final Diagnostic NOT_DECLARED = new Diagnostic(
            "GOV-SUPPORT-FINISH-001", "No support finish is declared by the policy.");
    private static final Diagnostic OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-SUPPORT-FINISH-002", "The support finish operation is not declared by the policy.");
    private static final Diagnostic SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-SUPPORT-FINISH-003", "The lifecycle instance does not map to the exact declared source ref.");
    private static final Diagnostic ORIGIN_NOT_PERMITTED = new Diagnostic(
            "GOV-SUPPORT-FINISH-004", "The recorded lifecycle origin ref is not permitted.");
    private static final Diagnostic SOURCE_STALE = new Diagnostic(
            "GOV-SUPPORT-FINISH-005", "The lifecycle source is not at its expected current object ID.");
    private static final Diagnostic ANCESTRY_MISSING = new Diagnostic(
            "GOV-SUPPORT-FINISH-006", "Required lifecycle origin ancestry is not satisfied.");
    private static final Diagnostic INTEGRATION_STALE = new Diagnostic(
            "GOV-SUPPORT-FINISH-007", "The lifecycle integration is not at its expected current object ID.");
    private static final Diagnostic APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-SUPPORT-FINISH-008", "The current lifecycle approval count is insufficient.");
    private static final Diagnostic CHECKS_MISSING = new Diagnostic(
            "GOV-SUPPORT-FINISH-009", "Required lifecycle checks have not succeeded.");
    private static final Diagnostic TAG_NOT_ABSENT = new Diagnostic(
            "GOV-SUPPORT-FINISH-010", "The lifecycle tag must be expected and currently absent.");
    private static final Diagnostic ATOMICITY_UNAVAILABLE = new Diagnostic(
            "GOV-SUPPORT-FINISH-011", "Required atomic lifecycle ref updates are unavailable.");
    private static final Diagnostic STRATEGY_NOT_MERGE_COMMIT = new Diagnostic(
            "GOV-SUPPORT-FINISH-012", "Support finish requires MERGE_COMMIT strategy.");
    private static final Diagnostic DISPOSITION_NOT_DELETE = new Diagnostic(
            "GOV-SUPPORT-FINISH-013", "Support finish requires DELETE source disposition.");
    private static final Diagnostic INTEGRATION_TARGET_NOT_SUPPORT_LINE = new Diagnostic(
            "GOV-SUPPORT-FINISH-014", "Support finish requires SUPPORT_LINE integration target.");
    private static final Diagnostic REINTEGRATION_NOT_DISABLED = new Diagnostic(
            "GOV-SUPPORT-FINISH-015", "Support finish requires DISABLED reintegration.");
    private static final Diagnostic AUTHORIZED = new Diagnostic(
            "GOV-SUPPORT-FINISH-016", "Support finish facts authorize the exact single-integration effect plan.");

    private SupportFinishPolicy() {}

    static SupportFinishAuthorization authorizeSupportFinish(
            List<SupportFinishDeclaration> declarations, SupportFinishFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<SupportFinishDeclaration> candidates = declarations;
        if (candidates.isEmpty()) {
            return deniedSupportFinish(NOT_DECLARED, new SupportFinishExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedSupportFinish(OPERATION_NOT_DECLARED, new SupportFinishExplanation(List.of()));
        }

        SupportFinishDeclaration declaration = candidates.getFirst();
        if (!sourceRef(declaration, facts.instance()).equals(facts.sourceRef())) {
            return deniedSupportFinish(SOURCE_NOT_DECLARED, new SupportFinishExplanation(List.of()));
        }
        if (!declaration.permittedOriginRef().equals(facts.recordedOriginRef())) {
            return deniedSupportFinish(ORIGIN_NOT_PERMITTED, new SupportFinishExplanation(List.of()));
        }

        SupportFinishExplanation explanation = supportFinishExplanation(declaration, facts);
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (declaration.reintegration() != facts.declaredReintegration()) {
            diagnostics.add(REINTEGRATION_NOT_DISABLED);
        }
        if (declaration.integrationTarget() != IntegrationTarget.SUPPORT_LINE) {
            diagnostics.add(INTEGRATION_TARGET_NOT_SUPPORT_LINE);
        }
        if (declaration.integration().mergeStrategy() != MergeStrategy.MERGE_COMMIT) {
            diagnostics.add(STRATEGY_NOT_MERGE_COMMIT);
        }
        if (declaration.sourceDisposition() != SourceDisposition.DELETE) {
            diagnostics.add(DISPOSITION_NOT_DELETE);
        }
        if (!diagnostics.isEmpty()) {
            return new SupportFinishAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new SupportFinishEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }
        if (!facts.expectedSourceObjectId().equals(facts.currentSourceObjectId())) {
            diagnostics.add(SOURCE_STALE);
        }
        if (declaration.originAncestry() == LifecycleOriginAncestry.REQUIRED
                && !facts.originIsAncestorOfSource()) {
            diagnostics.add(ANCESTRY_MISSING);
        }
        LifecycleIntegrationState integrationState = facts.integration();
        if (!integrationState.expectedTargetObjectId().equals(integrationState.currentTargetObjectId())) {
            diagnostics.add(INTEGRATION_STALE);
        }
        if (facts.currentApprovals() < declaration.minimumApprovals()) {
            diagnostics.add(APPROVALS_INSUFFICIENT);
        }
        if (!facts.successfulChecks().containsAll(declaration.requiredChecks())) {
            diagnostics.add(CHECKS_MISSING);
        }
        if (!facts.tagExpectedAbsent() || !facts.tagCurrentlyAbsent()) {
            diagnostics.add(TAG_NOT_ABSENT);
        }
        if (!facts.atomicRefUpdatesSupported()) {
            diagnostics.add(ATOMICITY_UNAVAILABLE);
        }
        if (!diagnostics.isEmpty()) {
            return new SupportFinishAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new SupportFinishEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }

        List<LifecycleCompletionEffect> effects = new ArrayList<>();
        effects.add(new LifecycleIntegrationIntent(
                declaration.integration().id(),
                integrationState.targetRef(),
                integrationState.expectedTargetObjectId(),
                facts.maintenanceRef(),
                facts.expectedMaintenanceObjectId(),
                declaration.integration().mergeStrategy(),
                LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND));
        effects.add(new LifecycleAnnotatedTagIntent(
                facts.tagRef(),
                declaration.tag().form(),
                declaration.tag().signing(),
                declaration.tag().targetIntegration()));
        effects.add(new LifecycleSourceDeleteIntent(facts.maintenanceRef(), facts.expectedMaintenanceObjectId()));
        return new SupportFinishAuthorization(
                Decision.ALLOW,
                List.of(AUTHORIZED),
                new SupportFinishEffectPlan(effects, Optional.of(AtomicityRequirement.REQUIRED)),
                explanation);
    }

    private static SupportFinishAuthorization deniedSupportFinish(
            Diagnostic diagnostic, SupportFinishExplanation explanation) {
        return new SupportFinishAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new SupportFinishEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    private static SupportFinishExplanation supportFinishExplanation(
            SupportFinishDeclaration declaration, SupportFinishFacts facts) {
        List<ExplanationFact> explanationFacts = new ArrayList<>();
        explanationFacts.add(new ExplanationFact("operation", declaration.operation().name()));
        explanationFacts.add(new ExplanationFact("instance.mapping", declaration.instanceMapping().name()));
        explanationFacts.add(new ExplanationFact("instance.value", facts.instance().value()));
        explanationFacts.add(new ExplanationFact("source.ref", sourceRef(declaration, facts.instance())));
        explanationFacts.add(new ExplanationFact("origin.ref", declaration.permittedOriginRef()));
        facts.recordedOriginObjectId()
                .ifPresent(objectId -> explanationFacts.add(new ExplanationFact("origin.objectId", objectId)));
        explanationFacts.add(new ExplanationFact("origin.ancestry", declaration.originAncestry().name()));
        explanationFacts.add(new ExplanationFact(
                "gates.minimumApprovals", Integer.toString(declaration.minimumApprovals())));
        explanationFacts.add(new ExplanationFact(
                "gates.requiredChecks", String.join(",", declaration.requiredChecks())));
        explanationFacts.add(new ExplanationFact(
                "integration." + declaration.integration().id().value(),
                declaration.integration().exactTargetRef()
                        + "|" + declaration.integration().mergeStrategy().name()
                        + "|" + LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND.name()));
        explanationFacts.add(new ExplanationFact(
                "integration.target", declaration.integrationTarget().name()));
        explanationFacts.add(new ExplanationFact(
                "reintegration", declaration.reintegration().name()));
        explanationFacts.add(new ExplanationFact("tag.ref", tagRef(declaration, facts.instance())));
        explanationFacts.add(new ExplanationFact("tag.form", declaration.tag().form().name()));
        explanationFacts.add(new ExplanationFact("tag.signing", declaration.tag().signing().name()));
        explanationFacts.add(new ExplanationFact(
                "tag.targetIntegration", declaration.tag().targetIntegration().value()));
        explanationFacts.add(new ExplanationFact("source.disposition", declaration.sourceDisposition().name()));
        return new SupportFinishExplanation(explanationFacts);
    }

    private static String sourceRef(SupportFinishDeclaration declaration, LifecycleInstance instance) {
        return declaration.sourceClass().refPrefix() + instance.value();
    }

    private static String tagRef(SupportFinishDeclaration declaration, LifecycleInstance instance) {
        return declaration.tag().exactPrefix() + instance.value();
    }
}
