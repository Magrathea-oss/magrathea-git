package works.magrathea.git.identity.access.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Persisted local login material returned only to the authentication application boundary. */
public record LocalCredentialRecord(UUID principalId, String username, String credentialPhc) {

    public LocalCredentialRecord {
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(credentialPhc, "credentialPhc");
    }
}
