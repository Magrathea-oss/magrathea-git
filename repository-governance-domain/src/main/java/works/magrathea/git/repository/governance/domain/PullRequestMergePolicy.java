package works.magrathea.git.repository.governance.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Diagnostic;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeEffectPlan;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeAuthorization;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.PullRequestMergeFacts;

final class PullRequestMergePolicy {
    private static final Diagnostic MERGE_NOT_DECLARED = new Diagnostic(
            "GOV-MERGE-001", "Pull-request merge is not declared by the policy.");
    private static final Diagnostic MERGE_FACTS_MISSING = new Diagnostic(
            "GOV-MERGE-002", "Complete pull-request merge facts are required.");
    private static final Diagnostic MERGE_TARGET_NOT_DECLARED = new Diagnostic(
            "GOV-MERGE-003", "The pull-request target is not declared by the policy.");
    private static final Diagnostic MERGE_STRATEGY_NOT_ALLOWED = new Diagnostic(
            "GOV-MERGE-004", "The pull-request merge strategy is not allowed.");
    private static final Diagnostic MERGE_APPROVALS_INSUFFICIENT = new Diagnostic(
            "GOV-MERGE-005", "The current pull-request approval count is insufficient.");
    private static final Diagnostic MERGE_REQUIRED_CHECKS_MISSING = new Diagnostic(
            "GOV-MERGE-006", "Required pull-request checks have not succeeded.");
    private static final Diagnostic MERGE_AUTHORIZED = new Diagnostic(
            "GOV-MERGE-007", "Pull-request merge facts satisfy the policy declaration.");

    private PullRequestMergePolicy() {}

    static PullRequestMergeAuthorization authorizePullRequestMerge(
            Optional<PullRequestMergeDeclaration> declaration,
            Optional<PullRequestMergeFacts> suppliedFacts) {
        Objects.requireNonNull(declaration, "declaration");
        Objects.requireNonNull(suppliedFacts, "suppliedFacts");
        if (declaration.isEmpty()) {
            return deniedMerge(MERGE_NOT_DECLARED);
        }
        if (suppliedFacts.isEmpty()) {
            return deniedMerge(MERGE_FACTS_MISSING);
        }

        PullRequestMergeDeclaration decl = declaration.orElseThrow();
        PullRequestMergeFacts facts = suppliedFacts.orElseThrow();
        List<Diagnostic> diagnostics = new ArrayList<>();
        if (!decl.exactTargetRefs().contains(facts.targetRef())) {
            diagnostics.add(MERGE_TARGET_NOT_DECLARED);
        }
        if (!decl.allowedStrategies().contains(facts.chosenStrategy())) {
            diagnostics.add(MERGE_STRATEGY_NOT_ALLOWED);
        }
        if (facts.currentApprovals() < decl.minimumApprovals()) {
            diagnostics.add(MERGE_APPROVALS_INSUFFICIENT);
        }
        if (!facts.successfulChecks().containsAll(decl.requiredChecks())) {
            diagnostics.add(MERGE_REQUIRED_CHECKS_MISSING);
        }
        if (!diagnostics.isEmpty()) {
            return new PullRequestMergeAuthorization(
                    Decision.DENY, diagnostics, new MergeEffectPlan(List.of()));
        }
        return new PullRequestMergeAuthorization(
                Decision.ALLOW,
                List.of(MERGE_AUTHORIZED),
                new MergeEffectPlan(List.of(facts.chosenStrategy())));
    }

    private static PullRequestMergeAuthorization deniedMerge(Diagnostic diagnostic) {
        return new PullRequestMergeAuthorization(
                Decision.DENY, List.of(diagnostic), new MergeEffectPlan(List.of()));
    }
}
