package works.magrathea.git.bootstrap;

import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.code.review.application.OpenPullRequestUseCase;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.git.repository.application.HostedBranchObservation;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;

/** Translates the Git Repository observation into an opening fact owned by Code Review. */
final class HostedReviewBranches implements OpenPullRequestUseCase.BranchObservation, ReviewEvidence.CurrentBranches {
    private final HostedBranchObservation git;

    HostedReviewBranches(HostedBranchObservation git) { this.git = Objects.requireNonNull(git); }

    @Override
    public ReviewEvidence.Revision read(UUID repository, String source, String target) {
        try {
            var pair = observe(repository, source, target);
            if (!repository.equals(pair.repositoryId()) || !source.equals(pair.source()) || !target.equals(pair.target())) {
                throw new IllegalStateException("Unexpected hosted branch pair");
            }
            return new ReviewEvidence.Revision(pair.sourceCommit(), pair.targetCommit());
        } catch (OpenPullRequestUseCase.UnavailableBranch unavailable) {
            return null;
        } catch (RepositoryBrowsingException failure) {
            return switch (failure.reason()) {
                case STORAGE_UNAVAILABLE, MISSING_OBJECT, REF_STATE_CHANGED, REQUEST_LIMIT_EXCEEDED -> null;
                default -> throw failure;
            };
        }
    }

    @Override
    public OpenPullRequestUseCase.Observed observe(UUID repository, String source, String target) {
        try {
            var pair = git.observeBranches(repository, source, target);
            return new OpenPullRequestUseCase.Observed(pair.repositoryId(), pair.sourceRef(), pair.sourceCommit(),
                    pair.targetRef(), pair.targetCommit());
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == RepositoryBrowsingException.Reason.INVALID_REF) throw new OpenPullRequestUseCase.UnavailableBranch();
            throw failure;
        }
    }
}
