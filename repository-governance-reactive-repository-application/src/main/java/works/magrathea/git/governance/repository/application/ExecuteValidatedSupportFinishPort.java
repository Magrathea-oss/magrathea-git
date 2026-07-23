package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import reactor.core.publisher.Mono;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.AtomicityRequirement;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.MergeStrategy;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.SourceDisposition;

/** Executes one fully validated support finish effect plan against hosted Git. */
@FunctionalInterface
public interface ExecuteValidatedSupportFinishPort {

    Mono<Result> execute(Command command);

    record Command(
            String repositoryId,
            String principalId,
            String supportRef,
            String expectedSupportTip,
            String maintenanceRef,
            String expectedMaintenanceTip,
            String tagRef,
            MergeStrategy mergeStrategy,
            SourceDisposition sourceDisposition,
            AtomicityRequirement atomicity) {
        public Command {
            requireText(repositoryId, "repositoryId");
            requireText(principalId, "principalId");
            requireText(supportRef, "supportRef");
            requireText(expectedSupportTip, "expectedSupportTip");
            requireText(maintenanceRef, "maintenanceRef");
            requireText(expectedMaintenanceTip, "expectedMaintenanceTip");
            requireText(tagRef, "tagRef");
            Objects.requireNonNull(mergeStrategy, "mergeStrategy");
            Objects.requireNonNull(sourceDisposition, "sourceDisposition");
            Objects.requireNonNull(atomicity, "atomicity");
        }
    }

    record Result(
            String supportRef,
            String supportOldObjectId,
            String supportNewObjectId,
            List<String> supportParents,
            String tagRef,
            String tagObjectId,
            String tagTargetObjectId,
            String maintenanceRef,
            String maintenanceDeletionObjectId,
            boolean sourceDeleted,
            boolean atomicRefUpdate,
            boolean supportIsAncestor,
            boolean maintenanceIsAncestor) {
        public Result {
            requireText(supportRef, "supportRef");
            requireText(supportOldObjectId, "supportOldObjectId");
            requireText(supportNewObjectId, "supportNewObjectId");
            supportParents = List.copyOf(Objects.requireNonNull(supportParents, "supportParents"));
            supportParents.forEach(parent -> requireText(parent, "supportParent"));
            requireText(tagRef, "tagRef");
            requireText(tagObjectId, "tagObjectId");
            requireText(tagTargetObjectId, "tagTargetObjectId");
            requireText(maintenanceRef, "maintenanceRef");
            requireText(maintenanceDeletionObjectId, "maintenanceDeletionObjectId");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
