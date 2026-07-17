package works.magrathea.git.identity.access.repository.application;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Durable non-raw-secret state for one resumable local-administrator recovery. */
public record LocalAdministratorRecoveryIntent(
        UUID operationId,
        UUID principalId,
        String username,
        String previousCredentialPhc,
        String replacementCredentialPhc,
        String replacementKid,
        UUID eventId,
        Instant occurredAt) {

    public LocalAdministratorRecoveryIntent {
        Objects.requireNonNull(operationId, "operationId");
        Objects.requireNonNull(principalId, "principalId");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(previousCredentialPhc, "previousCredentialPhc");
        Objects.requireNonNull(replacementCredentialPhc, "replacementCredentialPhc");
        Objects.requireNonNull(replacementKid, "replacementKid");
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
