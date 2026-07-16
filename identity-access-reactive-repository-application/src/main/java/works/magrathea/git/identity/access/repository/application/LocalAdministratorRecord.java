package works.magrathea.git.identity.access.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Values persisted atomically for the single local administrator. */
public record LocalAdministratorRecord(UUID principalId, String username, String credentialPhc) {

    public LocalAdministratorRecord {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(credentialPhc, "credentialPhc");
    }
}
