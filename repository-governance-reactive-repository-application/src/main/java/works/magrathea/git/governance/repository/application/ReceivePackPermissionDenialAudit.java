package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Sanitized durable evidence for an execution-time receive-pack permission denial. */
public record ReceivePackPermissionDenialAudit(
        ReceivePackDenialOutcome outcome,
        String repositoryId,
        String actorId,
        String principalId,
        RawReceivePackInvocationKind invocationKind,
        List<RawReceivePackRefCommand> commands) {

    public ReceivePackPermissionDenialAudit {
        Objects.requireNonNull(outcome, "outcome");
        requireText(repositoryId, "repositoryId");
        requireText(actorId, "actorId");
        requireText(principalId, "principalId");
        Objects.requireNonNull(invocationKind, "invocationKind");
        commands = List.copyOf(Objects.requireNonNull(commands, "commands"));
        if (outcome != ReceivePackDenialOutcome.DENIED_PERMISSION) {
            throw new IllegalArgumentException("Permission audit requires DENIED_PERMISSION");
        }
        UUID.fromString(repositoryId);
        if (invocationKind != RawReceivePackInvocationKind.RAW_RECEIVE_PACK
                || commands.isEmpty()) {
            throw new IllegalArgumentException(
                    "Permission denial requires raw receive-pack commands");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
