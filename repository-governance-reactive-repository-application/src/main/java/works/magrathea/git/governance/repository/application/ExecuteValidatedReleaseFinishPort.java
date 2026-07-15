package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleParentOrder;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagForm;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.LifecycleTagSigning;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/** Executes one fully validated compound release effect plan against hosted Git. */
@FunctionalInterface
public interface ExecuteValidatedReleaseFinishPort {

    Mono<Result> execute(Command command);

    record Integration(
            String id,
            String targetRef,
            String expectedTargetObjectId,
            MergeStrategy strategy,
            LifecycleParentOrder parentOrder) {
        public Integration {
            requireText(id, "id");
            requireText(targetRef, "targetRef");
            requireText(expectedTargetObjectId, "expectedTargetObjectId");
            Objects.requireNonNull(strategy, "strategy");
            Objects.requireNonNull(parentOrder, "parentOrder");
        }
    }

    record Command(
            String repositoryId,
            String principalId,
            String sourceRef,
            String expectedSourceObjectId,
            List<Integration> integrations,
            String tagRef,
            LifecycleTagForm tagForm,
            LifecycleTagSigning tagSigning,
            String tagTargetIntegrationId,
            SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity) {
        public Command {
            requireText(repositoryId, "repositoryId");
            requireText(principalId, "principalId");
            requireText(sourceRef, "sourceRef");
            requireText(expectedSourceObjectId, "expectedSourceObjectId");
            integrations = List.copyOf(Objects.requireNonNull(integrations, "integrations"));
            if (integrations.size() != 2) {
                throw new IllegalArgumentException("integrations must contain two entries");
            }
            integrations.forEach(integration -> Objects.requireNonNull(integration, "integration"));
            requireText(tagRef, "tagRef");
            Objects.requireNonNull(tagForm, "tagForm");
            Objects.requireNonNull(tagSigning, "tagSigning");
            requireText(tagTargetIntegrationId, "tagTargetIntegrationId");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            Objects.requireNonNull(atomicity, "atomicity");
        }
    }

    record IntegrationResult(
            String id,
            String targetRef,
            String oldObjectId,
            String newObjectId,
            List<String> parentObjectIds,
            boolean sourceIsAncestor,
            boolean targetIsAncestor) {
        public IntegrationResult {
            requireText(id, "id");
            requireText(targetRef, "targetRef");
            requireText(oldObjectId, "oldObjectId");
            requireText(newObjectId, "newObjectId");
            parentObjectIds = List.copyOf(Objects.requireNonNull(parentObjectIds, "parentObjectIds"));
        }
    }

    record Result(
            String sourceRef,
            String sourceObjectId,
            List<IntegrationResult> integrations,
            String tagRef,
            String tagObjectId,
            String tagTargetObjectId,
            boolean sourceAbsent,
            boolean atomicRefUpdate) {
        public Result {
            requireText(sourceRef, "sourceRef");
            requireText(sourceObjectId, "sourceObjectId");
            integrations = List.copyOf(Objects.requireNonNull(integrations, "integrations"));
            integrations.forEach(integration -> Objects.requireNonNull(integration, "integration"));
            requireText(tagRef, "tagRef");
            requireText(tagObjectId, "tagObjectId");
            requireText(tagTargetObjectId, "tagTargetObjectId");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
