package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Stable hosted Git identity confirmed by a provisioning adapter. */
public record ProvisionedHostedRepository(UUID repositoryId) {

    public ProvisionedHostedRepository {
        Objects.requireNonNull(repositoryId, "repositoryId");
    }
}
