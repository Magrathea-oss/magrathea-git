package works.magrathea.git.repository.governance.domain.lifecycle;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import works.magrathea.git.repository.governance.domain.CompiledPolicyValidators;

public record LifecycleCompletionFacts(
        LifecycleOperation operation,
        LifecycleInstance instance,
        String sourceRef,
        String expectedSourceObjectId,
        String currentSourceObjectId,
        String recordedOriginRef,
        boolean originIsAncestorOfSource,
        int currentApprovals,
        List<String> successfulChecks,
        List<LifecycleIntegrationState> integrations,
        String tagRef,
        boolean tagExpectedAbsent,
        boolean tagCurrentlyAbsent,
        boolean atomicRefUpdatesSupported,
        Optional<String> recordedOriginObjectId,
        Optional<LifecycleReintegrationFacts> reintegrationFacts) {
    public LifecycleCompletionFacts {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(instance, "instance");
        CompiledPolicyValidators.requireExactRef(sourceRef, "sourceRef");
        CompiledPolicyValidators.requireText(expectedSourceObjectId, "expectedSourceObjectId");
        CompiledPolicyValidators.requireText(currentSourceObjectId, "currentSourceObjectId");
        CompiledPolicyValidators.requireExactRef(recordedOriginRef, "recordedOriginRef");
        if (currentApprovals < 0) {
            throw new IllegalArgumentException("currentApprovals must not be negative");
        }
        successfulChecks = Objects.requireNonNull(successfulChecks, "successfulChecks").stream()
                .map(check -> CompiledPolicyValidators.requireText(check, "successfulCheck"))
                .sorted()
                .distinct()
                .toList();
        List<LifecycleIntegrationState> suppliedIntegrations = Objects.requireNonNull(
                        integrations, "integrations").stream()
                .map(integration -> Objects.requireNonNull(integration, "integration"))
                .toList();
        if (suppliedIntegrations.size() > 4) {
            throw new IllegalArgumentException("integrations must contain at most four integrations");
        }
        if (suppliedIntegrations.stream().map(LifecycleIntegrationState::id).distinct().count()
                != suppliedIntegrations.size()) {
            throw new IllegalArgumentException("integration state ids must be unique");
        }
        if (suppliedIntegrations.stream().map(LifecycleIntegrationState::targetRef).distinct().count()
                != suppliedIntegrations.size()) {
            throw new IllegalArgumentException("integration state target refs must be unique");
        }
        integrations = suppliedIntegrations.stream()
                .sorted(Comparator.comparing(LifecycleIntegrationState::id)
                        .thenComparing(LifecycleIntegrationState::targetRef))
                .toList();
        CompiledPolicyValidators.requireExactRef(tagRef, "tagRef");
        recordedOriginObjectId = Objects.requireNonNull(recordedOriginObjectId, "recordedOriginObjectId");
        recordedOriginObjectId.ifPresent(objectId -> CompiledPolicyValidators.requireText(objectId, "recordedOriginObjectId"));
        reintegrationFacts = Objects.requireNonNull(reintegrationFacts, "reintegrationFacts");
    }

    public LifecycleCompletionFacts(
            LifecycleOperation operation,
            LifecycleInstance instance,
            String sourceRef,
            String expectedSourceObjectId,
            String currentSourceObjectId,
            String recordedOriginRef,
            boolean originIsAncestorOfSource,
            int currentApprovals,
            List<String> successfulChecks,
            List<LifecycleIntegrationState> integrations,
            String tagRef,
            boolean tagExpectedAbsent,
            boolean tagCurrentlyAbsent,
            boolean atomicRefUpdatesSupported) {
        this(
                operation,
                instance,
                sourceRef,
                expectedSourceObjectId,
                currentSourceObjectId,
                recordedOriginRef,
                originIsAncestorOfSource,
                currentApprovals,
                successfulChecks,
                integrations,
                tagRef,
                tagExpectedAbsent,
                tagCurrentlyAbsent,
                atomicRefUpdatesSupported,
                Optional.empty(),
                Optional.empty());
    }
}
