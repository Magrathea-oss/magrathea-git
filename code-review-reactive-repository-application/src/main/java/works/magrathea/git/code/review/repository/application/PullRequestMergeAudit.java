package works.magrathea.git.code.review.repository.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/** Durable evidence for one completed typed pull-request merge operation. */
public record PullRequestMergeAudit(
        String repositoryId,
        String pullRequestId,
        String principalId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String sourceRef,
        String targetRef,
        String sourceTip,
        String oldTargetObjectId,
        String newTargetObjectId,
        int currentApprovals,
        List<String> successfulChecks,
        MergeStrategy strategy,
        List<String> resultParentObjectIds) {

    public PullRequestMergeAudit {
        repositoryId = requireText(repositoryId, "repositoryId");
        pullRequestId = requireText(pullRequestId, "pullRequestId");
        principalId = requireText(principalId, "principalId");
        if (bindingRevision < 1) {
            throw new IllegalArgumentException("bindingRevision must be positive");
        }
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        semanticHash = requireText(semanticHash, "semanticHash");
        sourceRef = requireText(sourceRef, "sourceRef");
        targetRef = requireText(targetRef, "targetRef");
        sourceTip = requireText(sourceTip, "sourceTip");
        oldTargetObjectId = requireText(oldTargetObjectId, "oldTargetObjectId");
        newTargetObjectId = requireText(newTargetObjectId, "newTargetObjectId");
        if (currentApprovals < 0) {
            throw new IllegalArgumentException("currentApprovals must not be negative");
        }
        successfulChecks = List.copyOf(Objects.requireNonNull(successfulChecks, "successfulChecks"));
        Objects.requireNonNull(strategy, "strategy");
        resultParentObjectIds = List.copyOf(Objects.requireNonNull(
                resultParentObjectIds, "resultParentObjectIds"));
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
