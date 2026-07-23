package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/** Executes only a fully validated feature integration against hosted Git. */
@FunctionalInterface
public interface ExecuteValidatedFeatureFinishPort {

    Mono<Result> execute(Command command);

    record Command(
            String repositoryId,
            String principalId,
            String sourceRef,
            String expectedSourceTip,
            String recordedOriginRef,
            String recordedOriginTip,
            String targetRef,
            String expectedTargetTip,
            MergeStrategy strategy,
            SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity) {
        public Command {
            requireText(repositoryId, "repositoryId");
            requireText(principalId, "principalId");
            requireText(sourceRef, "sourceRef");
            requireText(expectedSourceTip, "expectedSourceTip");
            requireText(recordedOriginRef, "recordedOriginRef");
            requireText(recordedOriginTip, "recordedOriginTip");
            requireText(targetRef, "targetRef");
            requireText(expectedTargetTip, "expectedTargetTip");
            Objects.requireNonNull(strategy, "strategy");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            Objects.requireNonNull(atomicity, "atomicity");
        }
    }

    record Result(
            String sourceRef,
            String sourceObjectId,
            String targetRef,
            String oldTargetObjectId,
            String newTargetObjectId,
            List<String> parentObjectIds,
            boolean sourceRetained,
            boolean originIsAncestorOfSource,
            boolean sourceIsAncestorOfResult,
            boolean targetIsAncestorOfResult,
            boolean sourceDeleted,
            boolean atomicRefUpdate) {
        public Result {
            requireText(sourceRef, "sourceRef");
            requireText(sourceObjectId, "sourceObjectId");
            requireText(targetRef, "targetRef");
            requireText(oldTargetObjectId, "oldTargetObjectId");
            requireText(newTargetObjectId, "newTargetObjectId");
            parentObjectIds = List.copyOf(Objects.requireNonNull(parentObjectIds, "parentObjectIds"));
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
