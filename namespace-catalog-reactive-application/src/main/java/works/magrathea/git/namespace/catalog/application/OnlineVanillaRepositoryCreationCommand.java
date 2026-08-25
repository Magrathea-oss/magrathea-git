package works.magrathea.git.namespace.catalog.application;

import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.namespace.catalog.domain.GroupId;
import works.magrathea.git.namespace.catalog.domain.RepositoryName;

/** Canonical online VANILLA creation command for {@code REQ-SQLITE-011}. */
public record OnlineVanillaRepositoryCreationCommand(
        UUID idempotencyKey,
        UUID principalId,
        GroupId parentGroupId,
        RepositoryName repositoryName) {

    public OnlineVanillaRepositoryCreationCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(parentGroupId, "parentGroupId");
        Objects.requireNonNull(repositoryName, "repositoryName");
        if (parentGroupId.value() == null) {
            throw new IllegalArgumentException("Stable parent GroupId must not be null");
        }
    }
}
