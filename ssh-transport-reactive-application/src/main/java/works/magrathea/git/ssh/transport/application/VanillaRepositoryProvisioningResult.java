package works.magrathea.git.ssh.transport.application;

import java.util.Objects;
import java.util.UUID;

/** Stable result of one fresh or replayed vanilla repository provisioning request. */
public record VanillaRepositoryProvisioningResult(
        UUID repositoryId,
        String canonicalPath,
        String principalId) {

    public VanillaRepositoryProvisioningResult {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(principalId, "principalId");
    }
}
