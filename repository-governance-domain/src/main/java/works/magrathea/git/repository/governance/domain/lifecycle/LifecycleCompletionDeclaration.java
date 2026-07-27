package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleInstanceMapping;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleIntegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleReintegrationDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagDeclaration;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionDeclarations;

public record LifecycleCompletionDeclaration(
        LifecycleOperation operation,
        LifecycleSourceClass sourceClass,
        CompiledPolicy.LifecycleInstanceMapping instanceMapping,
        String permittedOriginRef,
        LifecycleOriginAncestry originAncestry,
        int minimumApprovals,
        List<String> requiredChecks,
        List<CompiledPolicy.LifecycleIntegrationDeclaration> integrations,
        CompiledPolicy.LifecycleTagDeclaration tag,
        CompiledPolicy.SourceDisposition sourceDisposition,
        AtomicityRequirement atomicity,
        Optional<CompiledPolicy.LifecycleReintegrationDeclaration> reintegration) {
    public LifecycleCompletionDeclaration {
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
        integrations = LifecycleCompletionDeclarations.canonicalizeIntegrationsAndValidate(
                integrations,
                reintegration,
                tag,
                instanceMapping,
                sourceDisposition,
                atomicity);
    }

    public LifecycleCompletionDeclaration(
            LifecycleOperation operation,
            LifecycleSourceClass sourceClass,
            LifecycleInstanceMapping instanceMapping,
            String permittedOriginRef,
            LifecycleOriginAncestry originAncestry,
            int minimumApprovals,
            List<String> requiredChecks,
            List<LifecycleIntegrationDeclaration> integrations,
            LifecycleTagDeclaration tag,
            SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity) {
        this(
                operation,
                sourceClass,
                instanceMapping,
                permittedOriginRef,
                originAncestry,
                minimumApprovals,
                requiredChecks,
                integrations,
                tag,
                sourceDisposition,
                atomicity,
                Optional.empty());
    }

    private String sourceRef(LifecycleInstance instance) {
        return CompiledPolicyValidators.requireExactRef(sourceClass.refPrefix() + instance.value(), "sourceRef");
    }

    private String tagRef(LifecycleInstance instance) {
        return CompiledPolicyValidators.requireExactRef(tag.exactPrefix() + instance.value(), "tagRef");
    }
}
