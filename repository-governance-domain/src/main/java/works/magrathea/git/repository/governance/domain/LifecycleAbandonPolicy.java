package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.ExplanationFact;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonExplanation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonRefDeleteEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonRefResult;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleAbandonStateTransition;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleState;

final class LifecycleAbandonPolicy {
    private static final Diagnostic NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-001", "No lifecycle abandonment is declared by the policy.");
    private static final Diagnostic OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-002", "The lifecycle abandonment operation is not declared by the policy.");
    private static final Diagnostic INSTANCE_INVALID = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-003",
            "The lifecycle abandonment instance is not one canonical Git-ref segment.");
    private static final Diagnostic SOURCE_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-004", "The lifecycle instance does not map to the exact declared source ref.");
    private static final Diagnostic SNAPSHOT_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-005",
            "The current lifecycle snapshot does not match the expected snapshot identity.");
    private static final Diagnostic NOT_ACTIVE = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-006", "Lifecycle abandonment requires the current snapshot to be ACTIVE.");
    private static final Diagnostic SOURCE_MISSING = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-007", "The declared lifecycle source ref is currently missing.");
    private static final Diagnostic SOURCE_STALE = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-008", "The lifecycle source is not at its expected current object ID.");
    private static final Diagnostic AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-ABANDON-009",
            "Lifecycle abandonment facts authorize one expected-ID source deletion and ACTIVE-to-ABANDONED transition.");

    private LifecycleAbandonPolicy() {}

    static LifecycleAbandonAuthorization authorizeLifecycleAbandon(
            List<LifecycleAbandonDeclaration> declarations, LifecycleAbandonFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleAbandonDeclaration> candidates = declarations;
        if (candidates.isEmpty()) {
            return deniedLifecycleAbandon(NOT_DECLARED, new LifecycleAbandonExplanation(List.of()));
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleAbandon(
                    OPERATION_NOT_DECLARED, new LifecycleAbandonExplanation(List.of()));
        }
        if (!CompiledPolicy.isCanonicalSingleRefSegment(facts.instance())) {
            return deniedLifecycleAbandon(INSTANCE_INVALID, new LifecycleAbandonExplanation(List.of()));
        }

        LifecycleAbandonDeclaration declaration = candidates.getFirst();
        String computedSourceRef = declaration.lifecycleClass().refPrefix() + facts.instance();
        if (!computedSourceRef.equals(facts.sourceRef())) {
            return deniedLifecycleAbandon(
                    SOURCE_NOT_DECLARED, new LifecycleAbandonExplanation(List.of()));
        }

        LifecycleAbandonExplanation explanation = lifecycleAbandonExplanation(declaration, facts);
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!facts.expectedLifecycleSnapshotId().equals(facts.currentLifecycleSnapshotId())) {
            diagnostics.add(SNAPSHOT_MISMATCH);
        }
        if (facts.currentLifecycleState() != LifecycleState.ACTIVE) {
            diagnostics.add(NOT_ACTIVE);
        }
        if (facts.currentSourceObjectId().isEmpty()) {
            diagnostics.add(SOURCE_MISSING);
        } else if (!facts.expectedSourceObjectId().equals(facts.currentSourceObjectId().orElseThrow())) {
            diagnostics.add(SOURCE_STALE);
        }
        if (!diagnostics.isEmpty()) {
            return new LifecycleAbandonAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleAbandonEffectPlan(List.of(), Optional.empty()),
                    explanation);
        }

        LifecycleAbandonRefDeleteEffect refDelete = new LifecycleAbandonRefDeleteEffect(
                facts.sourceRef(), facts.expectedSourceObjectId(), LifecycleAbandonRefResult.ZERO);
        LifecycleAbandonStateTransition stateTransition = new LifecycleAbandonStateTransition(
                facts.expectedLifecycleSnapshotId(),
                facts.operation(),
                facts.instance(),
                facts.sourceRef(),
                LifecycleState.ACTIVE,
                LifecycleState.ABANDONED);
        return new LifecycleAbandonAuthorization(
                Decision.ALLOW,
                List.of(AUTHORIZED),
                new LifecycleAbandonEffectPlan(List.of(refDelete), Optional.of(stateTransition)),
                explanation);
    }

    private static LifecycleAbandonAuthorization deniedLifecycleAbandon(
            Diagnostic diagnostic, LifecycleAbandonExplanation explanation) {
        return new LifecycleAbandonAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleAbandonEffectPlan(List.of(), Optional.empty()),
                explanation);
    }

    private static LifecycleAbandonExplanation lifecycleAbandonExplanation(
            LifecycleAbandonDeclaration declaration, LifecycleAbandonFacts facts) {
        return new LifecycleAbandonExplanation(List.of(
                new ExplanationFact("operation", declaration.operation().name()),
                new ExplanationFact("lifecycle.class.name", declaration.lifecycleClass().name()),
                new ExplanationFact("lifecycle.class.refPrefix", declaration.lifecycleClass().refPrefix()),
                new ExplanationFact("instance.mapping", declaration.instanceMapping().name()),
                new ExplanationFact("instance.value", facts.instance()),
                new ExplanationFact("source.ref", facts.sourceRef()),
                new ExplanationFact("source.disposition", declaration.sourceDisposition().name()),
                new ExplanationFact("snapshot.expectedId", facts.expectedLifecycleSnapshotId()),
                new ExplanationFact("snapshot.state.from", LifecycleState.ACTIVE.name()),
                new ExplanationFact("snapshot.state.to", LifecycleState.ABANDONED.name()),
                new ExplanationFact("ancestry", declaration.ancestry().name()),
                new ExplanationFact("gate", declaration.gate().name()),
                new ExplanationFact("ref.scope", declaration.refScope().name()),
                new ExplanationFact("commit.disposition", declaration.commitDisposition().name()),
                new ExplanationFact(
                        "pullRequest.disposition", declaration.pullRequestDisposition().name())));
    }
}
