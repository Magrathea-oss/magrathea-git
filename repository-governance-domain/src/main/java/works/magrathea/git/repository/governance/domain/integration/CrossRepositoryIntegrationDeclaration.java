package works.magrathea.git.repository.governance.domain.integration;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.merge.MergeStrategy;

/**
 * Declares a cross-repository integration: a source repository, source ref,
 * target repository, target ref, allowed merge strategy, and required checks
 * on both sides.
 */
public record CrossRepositoryIntegrationDeclaration(
        String sourceRepositoryLocator,
        String exactSourceRef,
        String targetRepositoryLocator,
        String exactTargetRef,
        MergeStrategy allowedStrategy,
        List<String> requiredSourceChecks,
        List<String> requiredTargetChecks) {
    public CrossRepositoryIntegrationDeclaration {
        CompiledPolicyValidators.requireText(sourceRepositoryLocator, "sourceRepositoryLocator");
        CompiledPolicyValidators.requireExactRef(exactSourceRef, "exactSourceRef");
        CompiledPolicyValidators.requireText(targetRepositoryLocator, "targetRepositoryLocator");
        CompiledPolicyValidators.requireExactRef(exactTargetRef, "exactTargetRef");
        Objects.requireNonNull(allowedStrategy, "allowedStrategy");
        requiredSourceChecks = List.copyOf(Objects.requireNonNull(
                requiredSourceChecks, "requiredSourceChecks"));
        requiredSourceChecks.forEach(check ->
                CompiledPolicyValidators.requireText(check, "requiredSourceCheck"));
        requiredTargetChecks = List.copyOf(Objects.requireNonNull(
                requiredTargetChecks, "requiredTargetChecks"));
        requiredTargetChecks.forEach(check ->
                CompiledPolicyValidators.requireText(check, "requiredTargetCheck"));
    }
}
