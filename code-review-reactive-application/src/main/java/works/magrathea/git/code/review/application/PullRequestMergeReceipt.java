package works.magrathea.git.code.review.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/** Result of a validated, compare-and-set pull-request merge. */
public record PullRequestMergeReceipt(
        String repositoryId,
        String pullRequestId,
        String targetRef,
        String oldObjectId,
        String newObjectId,
        List<String> parentObjectIds,
        long bindingRevision,
        String semanticHash,
        MergeStrategy strategy) {

    public PullRequestMergeReceipt {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(pullRequestId, "pullRequestId");
        Objects.requireNonNull(targetRef, "targetRef");
        Objects.requireNonNull(oldObjectId, "oldObjectId");
        Objects.requireNonNull(newObjectId, "newObjectId");
        parentObjectIds = List.copyOf(Objects.requireNonNull(parentObjectIds, "parentObjectIds"));
        Objects.requireNonNull(semanticHash, "semanticHash");
        Objects.requireNonNull(strategy, "strategy");
    }
}
