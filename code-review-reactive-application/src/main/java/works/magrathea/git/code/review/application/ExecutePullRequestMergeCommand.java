package works.magrathea.git.code.review.application;

import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;

/** Typed command carrying the caller's accepted governance and Git concurrency tokens. */
public record ExecutePullRequestMergeCommand(
        String repositoryId,
        String pullRequestId,
        String principalId,
        long acceptedBindingRevision,
        String acceptedSemanticHash,
        String acceptedSourceTip,
        String acceptedTargetTip,
        MergeStrategy acceptedStrategy) {

    public ExecutePullRequestMergeCommand {
        repositoryId = requireText(repositoryId, "repositoryId");
        pullRequestId = requireText(pullRequestId, "pullRequestId");
        principalId = requireText(principalId, "principalId");
        if (acceptedBindingRevision < 1) {
            throw new IllegalArgumentException("acceptedBindingRevision must be positive");
        }
        acceptedSemanticHash = requireText(acceptedSemanticHash, "acceptedSemanticHash");
        acceptedSourceTip = requireText(acceptedSourceTip, "acceptedSourceTip");
        acceptedTargetTip = requireText(acceptedTargetTip, "acceptedTargetTip");
        Objects.requireNonNull(acceptedStrategy, "acceptedStrategy");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
