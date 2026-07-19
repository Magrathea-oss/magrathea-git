package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;

/** Durable accepted intent written before JGit may apply the exact expected-old command set. */
public record AcceptedReceivePackIntent(
        String attemptId,
        String repositoryId,
        String actorId,
        String principalId,
        String permission,
        String writeState,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        RawReceivePackInvocationKind invocationKind,
        List<AuthorizedCommand> commands) {

    public AcceptedReceivePackIntent {
        requireText(attemptId, "attemptId");
        requireText(repositoryId, "repositoryId");
        requireText(actorId, "actorId");
        requireText(principalId, "principalId");
        requireText(permission, "permission");
        requireText(writeState, "writeState");
        if (bindingRevision < 1) {
            throw new IllegalArgumentException("bindingRevision must be positive");
        }
        requireText(profileFamily, "profileFamily");
        requireText(profileVersion, "profileVersion");
        requireText(semanticHash, "semanticHash");
        Objects.requireNonNull(invocationKind, "invocationKind");
        commands = List.copyOf(Objects.requireNonNull(commands, "commands"));
        if (commands.isEmpty()) {
            throw new IllegalArgumentException("commands must not be empty");
        }
        UUID.fromString(attemptId);
        UUID.fromString(repositoryId);
    }

    public record AuthorizedCommand(
            RawReceivePackRefCommand command,
            Decision decision,
            String diagnosticCode,
            String diagnosticMessage) {

        public AuthorizedCommand {
            Objects.requireNonNull(command, "command");
            Objects.requireNonNull(decision, "decision");
            requireText(diagnosticCode, "diagnosticCode");
            requireText(diagnosticMessage, "diagnosticMessage");
            if (decision != Decision.ALLOW) {
                throw new IllegalArgumentException("Accepted command authorization must be ALLOW");
            }
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
