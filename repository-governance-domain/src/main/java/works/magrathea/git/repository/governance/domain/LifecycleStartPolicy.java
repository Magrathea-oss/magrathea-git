package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartRefCreateEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartRefExpectation;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleStartSnapshotPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleState;

final class LifecycleStartPolicy {
    private static final Diagnostic NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-START-001", "No lifecycle start is declared by the policy.");
    private static final Diagnostic OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-START-002", "The lifecycle start operation is not declared by the policy.");
    private static final Diagnostic INSTANCE_INVALID = new Diagnostic(
            "GOV-LIFECYCLE-START-003", "The lifecycle start instance is not one canonical Git-ref segment.");
    private static final Diagnostic ORIGIN_NOT_DECLARED = new Diagnostic(
            "GOV-LIFECYCLE-START-004", "The lifecycle start origin ref is not the exact declared origin.");
    private static final Diagnostic DESTINATION_MISMATCH = new Diagnostic(
            "GOV-LIFECYCLE-START-005", "The lifecycle start destination does not match the declared instance mapping.");
    private static final Diagnostic ORIGIN_STALE = new Diagnostic(
            "GOV-LIFECYCLE-START-006", "The lifecycle start origin is not at its expected current object ID.");
    private static final Diagnostic DESTINATION_NOT_EXPECTED_ABSENT = new Diagnostic(
            "GOV-LIFECYCLE-START-007", "The lifecycle start destination must be expected absent.");
    private static final Diagnostic DESTINATION_PRESENT = new Diagnostic(
            "GOV-LIFECYCLE-START-008", "The lifecycle start destination is currently present.");
    private static final Diagnostic AUTHORIZED = new Diagnostic(
            "GOV-LIFECYCLE-START-009",
            "Lifecycle start facts authorize one expected-zero ref creation and ACTIVE snapshot.");

    private LifecycleStartPolicy() {}

    static LifecycleStartAuthorization authorizeLifecycleStart(
            List<LifecycleStartDeclaration> declarations, LifecycleStartFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<LifecycleStartDeclaration> candidates = declarations;
        if (candidates.isEmpty()) {
            return deniedLifecycleStart(NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> declaration.operation().equals(facts.operation()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedLifecycleStart(OPERATION_NOT_DECLARED);
        }
        if (!CompiledPolicy.isCanonicalSingleRefSegment(facts.instance())) {
            return deniedLifecycleStart(INSTANCE_INVALID);
        }

        LifecycleStartDeclaration declaration = candidates.getFirst();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!declaration.exactOriginRef().equals(facts.originRef())) {
            diagnostics.add(ORIGIN_NOT_DECLARED);
        }
        if (!(declaration.destinationPrefix() + facts.instance()).equals(facts.destinationRef())) {
            diagnostics.add(DESTINATION_MISMATCH);
        }
        if (!facts.expectedOriginObjectId().equals(facts.currentOriginObjectId())) {
            diagnostics.add(ORIGIN_STALE);
        }
        if (!facts.destinationExpectedAbsent()) {
            diagnostics.add(DESTINATION_NOT_EXPECTED_ABSENT);
        }
        if (!facts.destinationCurrentlyAbsent()) {
            diagnostics.add(DESTINATION_PRESENT);
        }
        if (!diagnostics.isEmpty()) {
            return new LifecycleStartAuthorization(
                    Decision.DENY,
                    diagnostics,
                    new LifecycleStartEffectPlan(List.of(), Optional.empty()));
        }

        LifecycleStartRefCreateEffect refCreate = new LifecycleStartRefCreateEffect(
                facts.destinationRef(),
                LifecycleStartRefExpectation.EXPECTED_ZERO,
                facts.expectedOriginObjectId());
        LifecycleStartSnapshotPlan lifecycleSnapshot = new LifecycleStartSnapshotPlan(
                facts.operation(),
                facts.instance(),
                facts.destinationRef(),
                LifecycleState.ACTIVE,
                facts.originRef(),
                facts.expectedOriginObjectId());
        return new LifecycleStartAuthorization(
                Decision.ALLOW,
                List.of(AUTHORIZED),
                new LifecycleStartEffectPlan(List.of(refCreate), Optional.of(lifecycleSnapshot)));
    }

    private static LifecycleStartAuthorization deniedLifecycleStart(Diagnostic diagnostic) {
        return new LifecycleStartAuthorization(
                Decision.DENY,
                List.of(diagnostic),
                new LifecycleStartEffectPlan(List.of(), Optional.empty()));
    }
}
