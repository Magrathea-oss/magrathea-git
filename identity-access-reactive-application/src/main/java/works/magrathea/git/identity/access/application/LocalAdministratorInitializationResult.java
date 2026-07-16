package works.magrathea.git.identity.access.application;

import java.util.Objects;
import java.util.UUID;

/** Stable identity returned after durable one-shot initialization. */
public record LocalAdministratorInitializationResult(UUID principalId, String username) {

    public LocalAdministratorInitializationResult {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(username, "username");
    }
}
