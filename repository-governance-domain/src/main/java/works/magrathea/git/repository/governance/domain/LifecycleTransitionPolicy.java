package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleSourceDeleteIntent;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTransitionEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

final class LifecycleTransitionPolicy {
    private static final Diagnostic NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-001", "No lifecycle transition is declared by the policy.");
    private static final Diagnostic OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-002", "The lifecycle operation is not declared by the policy.");
    private static final Diagnostic SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-003", "The lifecycle source ref is outside the declared source class.");
    private static final Diagnostic ORIGIN_NOT_PERMITTED = new Diagnostic(
            "GOV-LIFECYCLE-004", "The recorded lifecycle origin ref is not permitted.");
    private static final Diagnostic TARGET_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-005", "The current lifecycle target ref is not declared.");
    private static final Diagnostic APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-LIFECYCLE-006", "The current lifecycle approval count is insufficient.");
    private static final Diagnostic CHECKS_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-007", "Required lifecycle checks have not succeeded.");
    private static final Diagnostic STRATEGY_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-008", "The lifecycle merge strategy is not declared.");
    private static final Diagnostic AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-009", "Lifecycle facts satisfy a declared transition.");

    private LifecycleTransitionPolicy() {}

    static LifecycleAuthorization authorizeLifecycleTransition(
            List<LifecycleTransitionDeclaration> declarations, LifecycleFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleTransitionDeclaration> candidates = declarations;
        if (candidates.isEmpty()) {
            return deniedLifecycle(NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(OPERATION_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.sourceClass().includes(facts.sourceRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(SOURCE_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.permittedOriginRef().equals(facts.recordedOriginRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(ORIGIN_NOT_PERMITTED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.targetRef().equals(facts.currentTargetRef()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(TARGET_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> facts.currentApprovals() >= declaration.minimumApprovals())
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(APPROVALS_INSUFFICIENT);
        }
        candidates = candidates.stream()
                .filter(declaration -> facts.successfulChecks().containsAll(declaration.requiredChecks()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(CHECKS_MISSING);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.mergeStrategy() == facts.chosenStrategy())
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycle(STRATEGY_NOT_DECLARED);
        }

        LifecycleTransitionDeclaration declaration = candidates.getFirst();
        LifecycleTransitionEffect effect = new LifecycleTransitionEffect(
                declaration.operation(),
                facts.sourceRef(),
                facts.sourceTip(),
                declaration.targetRef(),
                facts.currentTargetTip(),
                declaration.mergeStrategy(),
                declaration.sourceDisposition());
        Optional<LifecycleSourceDeleteIntent> sourceDeleteIntent;
        Optional<AtomicityRequirement> atomicity;
        if (declaration.sourceDisposition() == SourceDisposition.DELETE) {
            sourceDeleteIntent = Optional.of(
                    new LifecycleSourceDeleteIntent(facts.sourceRef(), facts.sourceTip()));
            atomicity = Optional.of(AtomicityRequirement.REQUIRED);
        } else {
            sourceDeleteIntent = Optional.empty();
            atomicity = Optional.empty();
        }
        return new LifecycleAuthorization(
                Decision.ALLOW,
                List.of(AUTHORIZED),
                new LifecycleEffectPlan(List.of(effect), sourceDeleteIntent, atomicity));
    }

    private static LifecycleAuthorization deniedLifecycle(Diagnostic diagnostic) {
        return new LifecycleAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleEffectPlan(List.of(), Optional.empty(), Optional.empty()));
    }
}
