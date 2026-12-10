package works.magrathea.git.bootstrap;

import java.nio.file.Path;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.application.ReadReviewRequirements;
import works.magrathea.git.code.review.application.ReviewRequirements;
import works.magrathea.git.code.review.application.ReviewMergeAssessment.Strategy;
import works.magrathea.git.code.review.application.ReviewRequirements.NoRequirements;
import works.magrathea.git.code.review.application.ReviewRequirements.State;
import works.magrathea.git.governance.application.CompiledPolicyPersistenceFields;
import works.magrathea.git.governance.infrastructure.LocalBareGovernanceGitStore;
import works.magrathea.git.governance.repository.application.GovernanceAuthorityIntegrityFailure;
import works.magrathea.git.governance.repository.application.VerifiedGovernanceAuthority;

/** Read-only translation from one pinned Governance Git observation to the target's review requirements. */
final class GovernedReviewPolicy implements ReadReviewRequirements.GovernedPolicy, AutoCloseable {
    private final LocalBareGovernanceGitStore store;

    GovernedReviewPolicy(Path authority) { store = new LocalBareGovernanceGitStore(authority); }

    @Override
    public Mono<ReviewRequirements.Policy> forTarget(UUID repository, String target) {
        return store.verify(repository.toString())
                .map(verified -> translate(repository, target, verified))
                .onErrorReturn(GovernanceAuthorityIntegrityFailure.class, new NoRequirements(State.UNAVAILABLE, null));
    }

    private static ReviewRequirements.Policy translate(UUID repository, String target, VerifiedGovernanceAuthority verified) {
        var binding = verified.binding();
        if (!repository.toString().equals(binding.repositoryId())) return new NoRequirements(State.UNAVAILABLE, null);
        var policy = CompiledPolicyPersistenceFields.decode(verified.profile().normalizedSemanticFields());
        var identity = new ReviewRequirements.Profile(binding.family(), binding.version(), binding.revision(),
                verified.pinnedCommitObjectId(), binding.semanticHash());
        var declaration = policy.snapshot().pullRequestMergeDeclaration();
        if (declaration.isEmpty()) return new NoRequirements(State.NO_RULE, identity);
        var rule = declaration.orElseThrow();
        if (!rule.exactTargetRefs().contains(target)) return new NoRequirements(State.UNDECLARED_TARGET, identity);
        return new ReviewRequirements.RequiredEvidence(identity, target, rule.minimumApprovals(), rule.requiredChecks(),
                rule.allowedStrategies().stream().map(strategy -> Strategy.valueOf(strategy.name())).toList());
    }

    LocalBareGovernanceGitStore authority() { return store; }

    @Override public void close() { store.close(); }
}
