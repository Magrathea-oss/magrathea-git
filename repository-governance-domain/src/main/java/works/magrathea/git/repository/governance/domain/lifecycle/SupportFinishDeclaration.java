package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record SupportFinishDeclaration(
        LifecycleOperation operation,
        LifecycleSourceClass sourceClass,
        LifecycleInstanceMapping instanceMapping,
        String permittedOriginRef,
        LifecycleOriginAncestry originAncestry,
        int minimumApprovals,
        List<String> requiredChecks,
        LifecycleIntegrationDeclaration integration,
        LifecycleTagDeclaration tag,
        SourceDisposition sourceDisposition,
        IntegrationTarget integrationTarget,
        SupportReintegration reintegration) {
    public SupportFinishDeclaration {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(sourceClass, "sourceClass");
        CompiledPolicyValidators.requireRefMappingPrefix(sourceClass.refPrefix(), "sourceClass.refPrefix", "refs/heads/", true);
        Objects.requireNonNull(instanceMapping, "instanceMapping");
        CompiledPolicyValidators.requireExactRef(permittedOriginRef, "permittedOriginRef");
        Objects.requireNonNull(originAncestry, "originAncestry");
        if (minimumApprovals < 0) {
            throw new IllegalArgumentException("minimumApprovals must not be negative");
        }
        requiredChecks = Objects.requireNonNull(requiredChecks, "requiredChecks").stream()
                .map(check -> CompiledPolicyValidators.requireText(check, "requiredCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(integration, "integration");
        Objects.requireNonNull(tag, "tag");
        if (tag.instanceMapping() != instanceMapping) {
            throw new IllegalArgumentException("tag and source instance mappings must match");
        }
        if (!tag.targetIntegration().equals(integration.id())) {
            throw new IllegalArgumentException("tag target integration must match the single integration");
        }
        Objects.requireNonNull(sourceDisposition, "sourceDisposition");
        if (sourceDisposition != SourceDisposition.DELETE) {
            throw new IllegalArgumentException("sourceDisposition must be DELETE");
        }
        Objects.requireNonNull(integrationTarget, "integrationTarget");
        Objects.requireNonNull(reintegration, "reintegration");
    }

    private String sourceRef(LifecycleInstance instance) {
        return CompiledPolicyValidators.requireExactRef(sourceClass.refPrefix() + instance.value(), "sourceRef");
    }

    private String tagRef(LifecycleInstance instance) {
        return CompiledPolicyValidators.requireExactRef(tag.exactPrefix() + instance.value(), "tagRef");
    }

    private String integrationRef(LifecycleInstance instance) {
        return CompiledPolicyValidators.requireExactRef(integration.exactTargetRef(), "integrationRef");
    }
}
