package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;

/** Stable identity returned after local-administrator recovery completes. */
public record LocalAdministratorRecoveryResult(UUID principalId, String username) {

    public LocalAdministratorRecoveryResult {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(username, "username");
    }
}
