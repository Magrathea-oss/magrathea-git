package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExplanationFact;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAnnotatedTagIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionExplanation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleCompletionFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstance;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionInteraction;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationState;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleOriginAncestry;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleParentOrder;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceDeleteIntent;

final class LifecycleCompletionPolicy {
    private static final Diagnostic NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-010", "No compound lifecycle completion is declared by the policy.");
    private static final Diagnostic OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-011", "The lifecycle completion operation is not declared by the policy.");
    private static final Diagnostic SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-012", "The lifecycle instance does not map to the exact declared source ref.");
    private static final Diagnostic ORIGIN_NOT_PERMITTED = new Diagnostic(
            "GOV-LIFECYCLE-013", "The recorded lifecycle completion origin ref is not permitted.");
    private static final Diagnostic SOURCE_STALE = new Diagnostic(
            "GOV-LIFECYCLE-014", "The lifecycle source is not at its expected current object ID.");
    private static final Diagnostic ANCESTRY_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-015", "Required lifecycle origin ancestry is not satisfied.");
    private static final Diagnostic INTEGRATIONS_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-016", "Lifecycle completion facts do not contain the exact declared integration set.");
    private static final Diagnostic INTEGRATION_STALE = new Diagnostic(
            "GOV-LIFECYCLE-017", "A lifecycle integration is not at its expected current object ID.");
    private static final Diagnostic APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-LIFECYCLE-018", "The current lifecycle completion approval count is insufficient.");
    private static final Diagnostic CHECKS_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-019", "Required lifecycle completion checks have not succeeded.");
    private static final Diagnostic TAG_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-020", "The lifecycle instance does not map to the exact declared tag ref.");
    private static final Diagnostic TAG_NOT_ABSENT = new Diagnostic(
            "GOV-LIFECYCLE-021", "The lifecycle completion tag must be expected and currently absent.");
    private static final Diagnostic ATOMICITY_UNAVAILABLE = new Diagnostic(
            "GOV-LIFECYCLE-022", "Required atomic lifecycle ref updates are unavailable.");
    private static final Diagnostic AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-023", "Lifecycle completion facts authorize the exact compound effect plan.");
    private static final Diagnostic ORIGIN_OBJECT_ID_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-024", "The recorded lifecycle completion origin object ID is required.");

    private LifecycleCompletionPolicy() {}

    static LifecycleCompletionAuthorization authorizeLifecycleCompletion(
            List<LifecycleCompletionDeclaration> declarations, LifecycleCompletionFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleCompletionDeclaration> candidates = declarations;
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(NOT_DECLARED, new LifecycleCompletionExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(OPERATION_NOT_DECLARED, new LifecycleCompletionExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> sourceRef(declaration, facts.instance()).equals(facts.sourceRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(SOURCE_NOT_DECLARED, new LifecycleCompletionExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.permittedOriginRef().equals(facts.recordedOriginRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleCompletion(ORIGIN_NOT_PERMITTED, new LifecycleCompletionExplanation(List.of()));
        }

        LifecycleCompletionDeclaration declaration = candidates.getFirst();
        HotfixReintegrationPolicy reintegration = HotfixReintegrationPolicy.resolve(declaration, facts);
        LifecycleCompletionExplanation explanation = lifecycleCompletionExplanation(declaration, facts, reintegration);
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (declaration.reintegration().isPresent() && facts.recordedOriginObjectId().isEmpty()) {
            diagnostics.add(ORIGIN_OBJECT_ID_MISSING);
        }
        reintegration.diagnostic().ifPresent(diagnostics::add);
        if (!diagnostics.isEmpty()) {
            return new LifecycleCompletionAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }
        if (!facts.expectedSourceObjectId().equals(facts.currentSourceObjectId())) {
            diagnostics.add(SOURCE_STALE);
        }
        if (declaration.originAncestry() == LifecycleOriginAncestry.REQUIRED
                && !facts.originIsAncestorOfSource()) {
            diagnostics.add(ANCESTRY_MISSING);
        }
        boolean exactIntegrations = declaration.integrations().size() == facts.integrations().size()
                && declaration.integrations().stream().allMatch(expected -> facts.integrations().stream()
                        .anyMatch(actual -> expected.id().equals(actual.id())
                                && resolvedIntegrationTarget(declaration, expected, reintegration)
                                        .equals(actual.targetRef())));
        if (!exactIntegrations) {
            diagnostics.add(INTEGRATIONS_MISMATCH);
        } else if (facts.integrations().stream()
                .anyMatch(state -> !state.expectedTargetObjectId().equals(state.currentTargetObjectId()))) {
            diagnostics.add(INTEGRATION_STALE);
        }
        if (facts.currentApprovals() < declaration.minimumApprovals()) {
            diagnostics.add(APPROVALS_INSUFFICIENT);
        }
        if (!facts.successfulChecks().containsAll(declaration.requiredChecks())) {
            diagnostics.add(CHECKS_MISSING);
        }
        if (!tagRef(declaration, facts.instance()).equals(facts.tagRef())) {
            diagnostics.add(TAG_MISMATCH);
        }
        if (!facts.tagExpectedAbsent() || !facts.tagCurrentlyAbsent()) {
            diagnostics.add(TAG_NOT_ABSENT);
        }
        if (declaration.atomicity() == AtomicityRequirement.REQUIRED
                && !facts.atomicRefUpdatesSupported()) {
            diagnostics.add(ATOMICITY_UNAVAILABLE);
        }
        if (!diagnostics.isEmpty()) {
            return new LifecycleCompletionAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }

        List<LifecycleCompletionEffect> effects;
        if (declaration.reintegration().isPresent()
                && declaration.reintegration().orElseThrow().interaction()
                        != LifecycleCompletionInteraction.REINTEGRATE_ACTIVE_RELEASE) {
            // Use resolveHotfixFinishEffects for non-default interactions
            LifecycleReintegrationDeclaration hotfixReint = declaration.reintegration().orElseThrow();
            String activeReleaseRef = reintegration.selectedTargetRef().orElse("");
            String productionRef = "";
            String developmentRef = "";
            String tagRef = facts.tagRef();
            String sourceRef = facts.sourceRef();
            effects = CompiledPolicy.resolveHotfixFinishEffects(
                    hotfixReint.interaction(),
                    activeReleaseRef,
                    productionRef,
                    developmentRef,
                    tagRef,
                    sourceRef);
        } else {
            effects = new ArrayList<>();
            for (LifecycleIntegrationDeclaration integration : declaration.integrations()) {
                LifecycleIntegrationState state = facts.integrations().stream()
                        .filter(candidate -> candidate.id().equals(integration.id()))
                        .findFirst()
                        .orElseThrow();
                effects.add(new LifecycleIntegrationIntent(
                        integration.id(),
                        resolvedIntegrationTarget(declaration, integration, reintegration),
                        state.expectedTargetObjectId(),
                        facts.sourceRef(),
                        facts.expectedSourceObjectId(),
                        integration.mergeStrategy(),
                        LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND));
            }
            effects.add(new LifecycleAnnotatedTagIntent(
                    facts.tagRef(),
                    declaration.tag().form(),
                    declaration.tag().signing(),
                    declaration.tag().targetIntegration()));
            effects.add(new LifecycleSourceDeleteIntent(facts.sourceRef(), facts.expectedSourceObjectId()));
        }
        return new LifecycleCompletionAuthorization(
                Decision.ALLOW,
                List.of(AUTHORIZED),
                new LifecycleCompletionEffectPlan(effects, Optional.of(declaration.atomicity())),
                explanation);
    }

    private static String resolvedIntegrationTarget(
            LifecycleCompletionDeclaration declaration,
            LifecycleIntegrationDeclaration integration,
            HotfixReintegrationPolicy reintegration) {
        return declaration.reintegration()
                .filter(value -> value.integration().equals(integration.id()))
                .flatMap(ignored -> reintegration.selectedTargetRef())
                .orElse(integration.exactTargetRef());
    }

    private static LifecycleCompletionAuthorization deniedLifecycleCompletion(
            Diagnostic diagnostic, LifecycleCompletionExplanation explanation) {
        return new LifecycleCompletionAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleCompletionEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    private static LifecycleCompletionExplanation lifecycleCompletionExplanation(
            LifecycleCompletionDeclaration declaration,
            LifecycleCompletionFacts suppliedFacts,
            HotfixReintegrationPolicy reintegrationResolution) {
        LifecycleInstance instance = suppliedFacts.instance();
        List<ExplanationFact> facts = new ArrayList<>();
        facts.add(new ExplanationFact("operation", declaration.operation().name()));
        facts.add(new ExplanationFact("instance.mapping", declaration.instanceMapping().name()));
        facts.add(new ExplanationFact("instance.value", instance.value()));
        facts.add(new ExplanationFact("source.ref", sourceRef(declaration, instance)));
        facts.add(new ExplanationFact("origin.ref", declaration.permittedOriginRef()));
        suppliedFacts.recordedOriginObjectId()
                .ifPresent(objectId -> facts.add(new ExplanationFact("origin.objectId", objectId)));
        facts.add(new ExplanationFact("origin.ancestry", declaration.originAncestry().name()));
        facts.add(new ExplanationFact(
                "gates.minimumApprovals", Integer.toString(declaration.minimumApprovals())));
        facts.add(new ExplanationFact("gates.requiredChecks", String.join(",", declaration.requiredChecks())));
        declaration.integrations().forEach(integration -> facts.add(new ExplanationFact(
                "integration." + integration.id().value(),
                integration.exactTargetRef() + "|" + integration.mergeStrategy().name()
                        + "|" + LifecycleParentOrder.TARGET_FIRST_SOURCE_SECOND.name())));
        declaration.reintegration().ifPresent(reintegration -> {
            facts.add(new ExplanationFact("reintegration.selector", reintegration.selector().name()));
            facts.add(new ExplanationFact("reintegration.fallbackRef", reintegration.fallbackTargetRef()));
            facts.add(new ExplanationFact(
                    "reintegration.activeClass.name", reintegration.activeSourceClass().name()));
            facts.add(new ExplanationFact(
                    "reintegration.activeClass.refPrefix", reintegration.activeSourceClass().refPrefix()));
            facts.add(new ExplanationFact("reintegration.selection", reintegrationResolution.explanationValue()));
        });
        facts.add(new ExplanationFact("tag.ref", tagRef(declaration, instance)));
        facts.add(new ExplanationFact("tag.form", declaration.tag().form().name()));
        facts.add(new ExplanationFact("tag.signing", declaration.tag().signing().name()));
        facts.add(new ExplanationFact(
                "tag.targetIntegration", declaration.tag().targetIntegration().value()));
        facts.add(new ExplanationFact("source.disposition", declaration.sourceDisposition().name()));
        facts.add(new ExplanationFact("atomicity", declaration.atomicity().name()));
        return new LifecycleCompletionExplanation(facts);
    }

    private static String sourceRef(LifecycleCompletionDeclaration declaration, LifecycleInstance instance) {
        return declaration.sourceClass().refPrefix() + instance.value();
    }

    private static String tagRef(LifecycleCompletionDeclaration declaration, LifecycleInstance instance) {
        return declaration.tag().exactPrefix() + instance.value();
    }
}
