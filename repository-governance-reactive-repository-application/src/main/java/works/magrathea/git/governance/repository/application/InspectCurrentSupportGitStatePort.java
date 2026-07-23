package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import reactor.core.publisher.Mono;

/**
 * Reads current hosted-Git support refs and ancestry without mutating them.
 * For support finish, only one integration target (the support ref itself) is inspected.
 */
@FunctionalInterface
public interface InspectCurrentSupportGitStatePort {

    Mono<Snapshot> inspect(
            String repositoryId,
            String supportRef,
            String expectedSupportObjectId,
            String maintenanceRef,
            String expectedMaintenanceObjectId,
            String tagRef);

    record Snapshot(
            String supportRef,
            String supportObjectId,
            String maintenanceRef,
            String maintenanceObjectId,
            String tagRef,
            boolean tagAbsent,
            boolean originIsAncestorOfSupport,
            boolean atomicRefUpdatesSupported) {
        public Snapshot {
            requireText(supportRef, "supportRef");
            requireText(supportObjectId, "supportObjectId");
            requireText(maintenanceRef, "maintenanceRef");
            requireText(maintenanceObjectId, "maintenanceObjectId");
            requireText(tagRef, "tagRef");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
        return value;
    }
}
