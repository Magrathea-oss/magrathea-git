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
import works.magrathea.git.repository.governance.domain.lifecycle.LifecycleCompletionInteraction;

/** Executes one revalidated hotfix effect plan as a single atomic transaction. */
@FunctionalInterface
public interface ExecuteValidatedHotfixFinishPort {
    Mono<Result> execute(Command command);

    record Integration(String id, String targetRef, String expectedTargetObjectId,
            MergeStrategy strategy, LifecycleParentOrder parentOrder) {
        public Integration {
            text(id, "id"); text(targetRef, "targetRef");
            text(expectedTargetObjectId, "expectedTargetObjectId");
            Objects.requireNonNull(strategy, "strategy");
            Objects.requireNonNull(parentOrder, "parentOrder");
        }
    }

    record Command(
            String repositoryId, String principalId, String sourceRef,
            String expectedSourceObjectId, List<Integration> integrations,
            String tagRef, LifecycleTagForm tagForm, LifecycleTagSigning tagSigning,
            String tagTargetIntegrationId, SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity,
            LifecycleCompletionInteraction interaction) {
        public Command {
            text(repositoryId, "repositoryId"); text(principalId, "principalId");
            text(sourceRef, "sourceRef"); text(expectedSourceObjectId, "expectedSourceObjectId");
            integrations = List.copyOf(Objects.requireNonNull(integrations, "integrations"));
            int size = integrations.size();
            if (size < 2 || size > 3) throw new IllegalArgumentException("integrations must contain 2-3 entries");
            integrations.forEach(value -> Objects.requireNonNull(value, "integration"));
            text(tagRef, "tagRef");
            Objects.requireNonNull(tagForm, "tagForm");
            Objects.requireNonNull(tagSigning, "tagSigning");
            text(tagTargetIntegrationId, "tagTargetIntegrationId");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            Objects.requireNonNull(atomicity, "atomicity");
            Objects.requireNonNull(interaction, "interaction");
        }
    }

    record IntegrationResult(
            String id, String targetRef, String oldObjectId, String newObjectId,
            List<String> parentObjectIds, boolean sourceIsAncestor, boolean targetIsAncestor) {
        public IntegrationResult {
            text(id, "id"); text(targetRef, "targetRef"); text(oldObjectId, "oldObjectId");
            text(newObjectId, "newObjectId");
            parentObjectIds = List.copyOf(Objects.requireNonNull(parentObjectIds, "parentObjectIds"));
        }
    }

    record Result(
            String sourceRef, String sourceObjectId, List<IntegrationResult> integrations,
            String tagRef, String tagObjectId, String tagTargetObjectId,
            boolean sourceAbsent, boolean atomicRefUpdate) {
        public Result {
            text(sourceRef, "sourceRef"); text(sourceObjectId, "sourceObjectId");
            integrations = List.copyOf(Objects.requireNonNull(integrations, "integrations"));
            integrations.forEach(value -> Objects.requireNonNull(value, "integration"));
            text(tagRef, "tagRef"); text(tagObjectId, "tagObjectId");
            text(tagTargetObjectId, "tagTargetObjectId");
        }
    }

    private static void text(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
