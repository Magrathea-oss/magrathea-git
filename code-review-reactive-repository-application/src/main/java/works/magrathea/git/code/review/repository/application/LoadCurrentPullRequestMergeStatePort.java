package works.magrathea.git.code.review.repository.application;

import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.ReviewedRevision;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/** Loads one current pull-request snapshot from authoritative application storage. */
public interface LoadCurrentPullRequestMergeStatePort {
    Mono<PullRequestMergeState> load(String repositoryId, String pullRequestId);

    /** Revalidates a stored proposal, or admits the actor's explicit submission for an individually viewable review. */
    Mono<PullRequestMergeState> loadSubmitted(String repositoryId, String pullRequestId, String actor,
            ReviewedRevision submitted, MergeStrategy strategy);
}
