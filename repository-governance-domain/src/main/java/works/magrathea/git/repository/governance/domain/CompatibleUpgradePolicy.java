package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeAcknowledgement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeConformanceEvidence;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.CompatibleUpgradeFacts;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.UpgradeBinding;

final class CompatibleUpgradePolicy {
    private static final Diagnostic UPGRADE_NOT_DECLARED = new Diagnostic(
            "GOV-UPGRADE-001", "The candidate policy declares no compatible upgrade edge.");
    private static final Diagnostic UPGRADE_FAMILY_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-002", "Current and candidate profiles must match the repository lifetime family.");
    private static final Diagnostic UPGRADE_CANDIDATE_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-003", "The candidate selection must pin this compiled policy semantic hash.");
    private static final Diagnostic UPGRADE_DIRECT_EDGE_MISSING = new Diagnostic(
            "GOV-UPGRADE-004", "No direct compatible-upgrade declaration matches the exact current profile.");
    private static final Diagnostic UPGRADE_ACKNOWLEDGEMENT_REVISION_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-005", "The semantic-diff acknowledgement is bound to a different binding revision.");
    private static final Diagnostic UPGRADE_ACKNOWLEDGEMENT_CURRENT_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-006", "The semantic-diff acknowledgement is bound to a different current hash.");
    private static final Diagnostic UPGRADE_ACKNOWLEDGEMENT_CANDIDATE_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-007", "The semantic-diff acknowledgement is bound to a different candidate hash.");
    private static final Diagnostic UPGRADE_CONFORMANCE_REVISION_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-008", "Conformance evidence is bound to a different binding revision.");
    private static final Diagnostic UPGRADE_CONFORMANCE_CURRENT_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-009", "Conformance evidence is bound to a different current hash.");
    private static final Diagnostic UPGRADE_CONFORMANCE_CANDIDATE_HASH_MISMATCH = new Diagnostic(
            "GOV-UPGRADE-010", "Conformance evidence is bound to a different candidate hash.");
    private static final Diagnostic UPGRADE_REQUIRED_REF_MISSING = new Diagnostic(
            "GOV-UPGRADE-011", "Conformance evidence is missing a candidate-required ref.");
    private static final Diagnostic UPGRADE_REVISION_OVERFLOW = new Diagnostic(
            "GOV-UPGRADE-012", "The current binding revision cannot advance without overflow.");
    private static final Diagnostic UPGRADE_AUTHORIZED = new Diagnostic(
            "GOV-UPGRADE-013", "Exact compatible-upgrade facts authorize a new pinned binding revision.");

    private CompatibleUpgradePolicy() {}

    static CompatibleUpgradeAuthorization authorizeCompatibleUpgrade(
            List<CompatibleUpgradeDeclaration> declarations,
            String semanticHash,
            CompatibleUpgradeFacts facts) {
        Objects.requireNonNull(facts, "facts");
        if (declarations.isEmpty()) {
            return deniedUpgrade(UPGRADE_NOT_DECLARED);
        }
        if (!facts.lifetimeFamily().equals(facts.currentSelection().family())
                || !facts.lifetimeFamily().equals(facts.candidateSelection().family())) {
            return deniedUpgrade(UPGRADE_FAMILY_MISMATCH);
        }
        if (!semanticHash.equals(facts.candidateSelection().semanticHash())) {
            return deniedUpgrade(UPGRADE_CANDIDATE_HASH_MISMATCH);
        }

        Optional<CompatibleUpgradeDeclaration> matchingDeclaration = declarations.stream()
                .filter(declaration -> declaration.sourceVersion().equals(facts.currentSelection().version()))
                .filter(declaration -> declaration.sourceSemanticHash().equals(
                        facts.currentSelection().semanticHash()))
                .findFirst();
        if (matchingDeclaration.isEmpty()) {
            return deniedUpgrade(UPGRADE_DIRECT_EDGE_MISSING);
        }

        CompatibleUpgradeAcknowledgement acknowledgement = facts.acknowledgement();
        CompatibleUpgradeConformanceEvidence conformance = facts.conformanceEvidence();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (acknowledgement.expectedBindingRevision() != facts.currentBindingRevision()) {
            diagnostics.add(UPGRADE_ACKNOWLEDGEMENT_REVISION_MISMATCH);
        }
        if (!acknowledgement.currentSemanticHash().equals(facts.currentSelection().semanticHash())) {
            diagnostics.add(UPGRADE_ACKNOWLEDGEMENT_CURRENT_HASH_MISMATCH);
        }
        if (!acknowledgement.candidateSemanticHash().equals(facts.candidateSelection().semanticHash())) {
            diagnostics.add(UPGRADE_ACKNOWLEDGEMENT_CANDIDATE_HASH_MISMATCH);
        }
        if (conformance.expectedBindingRevision() != facts.currentBindingRevision()) {
            diagnostics.add(UPGRADE_CONFORMANCE_REVISION_MISMATCH);
        }
        if (!conformance.currentSemanticHash().equals(facts.currentSelection().semanticHash())) {
            diagnostics.add(UPGRADE_CONFORMANCE_CURRENT_HASH_MISMATCH);
        }
        if (!conformance.candidateSemanticHash().equals(facts.candidateSelection().semanticHash())) {
            diagnostics.add(UPGRADE_CONFORMANCE_CANDIDATE_HASH_MISMATCH);
        }
        if (!conformance.observedRequiredRefs().containsAll(matchingDeclaration.orElseThrow().requiredRefs())) {
            diagnostics.add(UPGRADE_REQUIRED_REF_MISSING);
        }
        if (facts.currentBindingRevision() == Long.MAX_VALUE) {
            diagnostics.add(UPGRADE_REVISION_OVERFLOW);
        }
        if (!diagnostics.isEmpty()) {
            return new CompatibleUpgradeAuthorization(
                    Decision.DENY, diagnostics, new CompatibleUpgradeEffectPlan(List.of()));
        }
        return new CompatibleUpgradeAuthorization(
                Decision.ALLOW,
                List.of(UPGRADE_AUTHORIZED),
                new CompatibleUpgradeEffectPlan(List.of(new UpgradeBinding(
                        facts.currentBindingRevision() + 1,
                        facts.candidateSelection()))));
    }

    private static CompatibleUpgradeAuthorization deniedUpgrade(Diagnostic diagnostic) {
        return new CompatibleUpgradeAuthorization(
                Decision.DENY, List.of(diagnostic), new CompatibleUpgradeEffectPlan(List.of()));
    }
}
