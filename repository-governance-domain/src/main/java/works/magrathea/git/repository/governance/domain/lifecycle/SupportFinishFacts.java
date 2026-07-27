package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record SupportFinishFacts(
        LifecycleOperation operation,
        LifecycleInstance instance,
        String sourceRef,
        String expectedSourceObjectId,
        String currentSourceObjectId,
        String recordedOriginRef,
        String maintenanceRef,
        String expectedMaintenanceObjectId,
        boolean originIsAncestorOfSource,
        int currentApprovals,
        List<String> successfulChecks,
        LifecycleIntegrationState integration,
        String tagRef,
        boolean tagExpectedAbsent,
        boolean tagCurrentlyAbsent,
        boolean atomicRefUpdatesSupported,
        Optional<String> recordedOriginObjectId,
        SupportReintegration declaredReintegration) {
    public SupportFinishFacts {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(instance, "instance");
        CompiledPolicyValidators.requireExactRef(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(expectedSourceObjectId, "expectedSourceObjectId");
        CompiledPolicyValidators.requireText(currentSourceObjectId, "currentSourceObjectId");
        CompiledPolicyValidators.requireExactRef(recordedOriginRef, "recordedOriginRef");
        CompiledPolicyValidators.requireExactRef(maintenanceRef, "maintenanceRef");
        CompiledPolicyValidators.requireText(expectedMaintenanceObjectId, "expectedMaintenanceObjectId");
        if (currentApprovals < 0) {
            throw new IllegalArgumentException("currentApprovals must not be negative");
        }
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> CompiledPolicyValidators.requireText(check, "successfulCheck"))
                .sorted()
                .distinct()
                .toList();
        Objects.requireNonNull(integration, "integration");
        CompiledPolicyValidators.requireExactRef(tagRef, "tagRef");
        recordedOriginObjectId = Objects.requireNonNull(recordedOriginObjectId, "recordedOriginObjectId");
        recordedOriginObjectId.ifPresent(objectId -> CompiledPolicyValidators.requireText(objectId, "recordedOriginObjectId"));
        Objects.requireNonNull(declaredReintegration, "declaredReintegration");
    }
}
