package works.magrathea.git.repository.governance.domain.integration;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/**
 * Facts supplied to authorize a cross-repository integration operation.
 */
public record CrossRepositoryIntegrationFacts(
        String sourceRepositoryId,
        String sourceTip,
        String targetRepositoryId,
        String targetRef,
        String expectedTargetObjectId,
        String currentTargetObjectId,
        MergeStrategy mergeStrategy,
        List<String> successfulSourceChecks,
        List<String> successfulTargetChecks) {
    public CrossRepositoryIntegrationFacts {
        CompiledPolicyValidators.requireText(sourceRepositoryId, "sourceRepositoryId");
        CompiledPolicyValidators.requireText(sourceTip, "sourceTip");
        CompiledPolicyValidators.requireText(targetRepositoryId, "targetRepositoryId");
        CompiledPolicyValidators.requireExactRef(targetRef, "targetRef");
        CompiledPolicyValidators.requireText(expectedTargetObjectId, "expectedTargetObjectId");
        CompiledPolicyValidators.requireText(currentTargetObjectId, "currentTargetObjectId");
        Objects.requireNonNull(mergeStrategy, "mergeStrategy");
        successfulSourceChecks = List.copyOf(Objects.requireNonNull(
                successfulSourceChecks, "successfulSourceChecks"));
        successfulSourceChecks.forEach(check ->
                CompiledPolicyValidators.requireText(check, "successfulSourceCheck"));
        successfulTargetChecks = List.copyOf(Objects.requireNonNull(
                successfulTargetChecks, "successfulTargetChecks"));
        successfulTargetChecks.forEach(check ->
                CompiledPolicyValidators.requireText(check, "successfulTargetCheck"));
    }
}
