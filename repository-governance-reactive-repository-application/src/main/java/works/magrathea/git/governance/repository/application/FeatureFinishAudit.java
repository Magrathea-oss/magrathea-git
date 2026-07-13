package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/** Durable exact evidence for an accepted finish-feature transition. */
public record FeatureFinishAudit(
        String repositoryId,
        String governingPullRequestId,
        String principalId,
        String operation,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        String sourceRef,
        String sourceTip,
        String recordedOriginRef,
        String recordedOriginTip,
        String targetRef,
        String oldTargetObjectId,
        String newTargetObjectId,
        int currentApprovals,
        List<String> successfulChecks,
        MergeStrategy strategy,
        SourceDisposition sourceDisposition,
        List<String> resultParentObjectIds) {

    public FeatureFinishAudit {
        repositoryId = requireText(repositoryId, "repositoryId");
        governingPullRequestId = requireText(governingPullRequestId, "governingPullRequestId");
        principalId = requireText(principalId, "principalId");
        operation = requireText(operation, "operation");
        if (bindingRevision < 1) throw new IllegalArgumentException("bindingRevision must be positive");
        profileFamily = requireText(profileFamily, "profileFamily");
        profileVersion = requireText(profileVersion, "profileVersion");
        semanticHash = requireText(semanticHash, "semanticHash");
        sourceRef = requireText(sourceRef, "sourceRef");
        sourceTip = requireText(sourceTip, "sourceTip");
        recordedOriginRef = requireText(recordedOriginRef, "recordedOriginRef");
        recordedOriginTip = requireText(recordedOriginTip, "recordedOriginTip");
        targetRef = requireText(targetRef, "targetRef");
        oldTargetObjectId = requireText(oldTargetObjectId, "oldTargetObjectId");
        newTargetObjectId = requireText(newTargetObjectId, "newTargetObjectId");
        if (currentApprovals < 0) throw new IllegalArgumentException("currentApprovals must not be negative");
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> requireText(check, "successfulCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        resultParentObjectIds = List.copyOf(
                Objects.requireNonNull(resultParentObjectIds, "resultParentObjectIds"));
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
