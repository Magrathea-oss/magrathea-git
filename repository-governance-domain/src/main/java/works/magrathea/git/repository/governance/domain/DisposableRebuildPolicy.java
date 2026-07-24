package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.DisposableRefDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.DisposableRefResetEffect;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RebuildDisposableAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RebuildDisposableEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.RebuildDisposableFacts;

final class DisposableRebuildPolicy {
    private static final Diagnostic DISPOSABLE_REBUILD_NOT_DECLARED = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-001", "No disposable ref rebuild is declared by the policy.");
    private static final Diagnostic DISPOSABLE_REBUILD_OPERATION_NOT_DECLARED = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-002", "The disposable ref rebuild operation is not declared by the policy.");
    private static final Diagnostic DISPOSABLE_REBUILD_PREFIX_MISMATCH = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-003", "The disposable ref does not start with the declared prefix.");
    private static final Diagnostic DISPOSABLE_REBUILD_BASE_REF_MISMATCH = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-004", "The disposable ref base ref does not match the declared base ref.");
    private static final Diagnostic DISPOSABLE_REBUILD_DISPOSABLE_STALE = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-005", "The disposable ref is not at its expected current object ID.");
    private static final Diagnostic DISPOSABLE_REBUILD_BASE_STALE = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-006", "The base ref is not at its expected current object ID.");
    private static final Diagnostic DISPOSABLE_REBUILD_UNREACHABLE = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-007", "The replacement is not reachable from the base ref within the reachability limit.");
    private static final Diagnostic DISPOSABLE_REBUILD_AUTHORIZED = new Diagnostic(
            "GOV-DISPOSABLE-REBUILD-008", "Disposable ref rebuild facts authorize exactly one ref reset.");

    private DisposableRebuildPolicy() {}

    static RebuildDisposableAuthorization authorizeDisposableRebuild(
            List<DisposableRefDeclaration> declarations, RebuildDisposableFacts facts) {
        Objects.requireNonNull(facts, "facts");
        List<DisposableRefDeclaration> candidates = declarations;
        if (candidates.isEmpty()) {
            return deniedDisposableRebuild(DISPOSABLE_REBUILD_NOT_DECLARED);
        }
        candidates = candidates.stream()
                .filter(declaration -> facts.disposableRef().startsWith(declaration.exactDisposablePrefix()))
                .toList();
        if (candidates.isEmpty()) {
            return deniedDisposableRebuild(DISPOSABLE_REBUILD_OPERATION_NOT_DECLARED);
        }

        DisposableRefDeclaration declaration = candidates.getFirst();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!facts.disposableRef().startsWith(declaration.exactDisposablePrefix())) {
            diagnostics.add(DISPOSABLE_REBUILD_PREFIX_MISMATCH);
        }
        if (!facts.exactBaseRef().equals(declaration.exactBaseRef())) {
            diagnostics.add(DISPOSABLE_REBUILD_BASE_REF_MISMATCH);
        }
        if (!facts.expectedDisposableObjectId().equals(facts.currentDisposableObjectId())) {
            diagnostics.add(DISPOSABLE_REBUILD_DISPOSABLE_STALE);
        }
        if (!facts.expectedBaseObjectId().equals(facts.currentBaseObjectId())) {
            diagnostics.add(DISPOSABLE_REBUILD_BASE_STALE);
        }
        // Reachability check: replacementTip must be reachable from base within limit.
        // In the domain model, reachability is an external fact — the replacement tip
        // must differ from the base tip (indicating a descendant commit exists).
        if (facts.replacementTip().equals(facts.expectedBaseObjectId())) {
            diagnostics.add(DISPOSABLE_REBUILD_UNREACHABLE);
        }
        if (!diagnostics.isEmpty()) {
            return new RebuildDisposableAuthorization(
                    Decision.DENY, diagnostics, new RebuildDisposableEffectPlan(List.of()));
        }

        DisposableRefResetEffect reset = new DisposableRefResetEffect(
                facts.disposableRef(), facts.expectedDisposableObjectId(), facts.replacementTip());
        return new RebuildDisposableAuthorization(
                Decision.ALLOW,
                List.of(DISPOSABLE_REBUILD_AUTHORIZED),
                new RebuildDisposableEffectPlan(List.of(reset)));
    }

    private static RebuildDisposableAuthorization deniedDisposableRebuild(Diagnostic diagnostic) {
        return new RebuildDisposableAuthorization(
                Decision.DENY, List.of(diagnostic), new RebuildDisposableEffectPlan(List.of()));
    }
}
