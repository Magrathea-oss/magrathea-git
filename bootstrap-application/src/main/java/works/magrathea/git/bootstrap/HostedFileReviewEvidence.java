package works.magrathea.git.bootstrap;

import java.util.UUID;
import works.magrathea.git.code.review.application.PullRequestReadService;
import works.magrathea.git.code.review.application.RelatedFileReviews;
import works.magrathea.git.git.repository.application.HostedFileReviewChanges;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;

/** Translates bounded Git evidence to Code Review's recorded path query. */
record HostedFileReviewEvidence(HostedFileReviewChanges git) implements RelatedFileReviews.Evidence {
    @Override
    public void requireSelection(RelatedFileReviews.Scope scope) {
        try {
            git.requireFileAndBranch(scope.repository(), scope.commit(), scope.path(), scope.targetRef());
        } catch (RepositoryBrowsingException failure) {
            throw switch (failure.reason()) {
                case INVALID_REF, INVALID_PATH -> new IllegalArgumentException("Invalid file review selection");
                case MISSING_OBJECT, NOT_A_BLOB -> new PullRequestReadService.NotFound();
                default -> new PullRequestReadService.CollectionUnavailable(failure);
            };
        }
    }

    @Override
    public RelatedFileReviews.Change affectsPath(UUID repository, String target, String source, String path) {
        return switch (git.recordedPathChange(repository, target, source, path)) {
            case CHANGED -> RelatedFileReviews.Change.CHANGED;
            case UNCHANGED -> RelatedFileReviews.Change.UNCHANGED;
            case UNAVAILABLE -> RelatedFileReviews.Change.UNAVAILABLE;
        };
    }
}
