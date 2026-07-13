package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;

/** Complete raw receive-pack proposal bound to the revision and hash accepted by its caller. */
public record ExecuteRawReceivePackCommandSetCommand(
        String repositoryId,
        String actorId,
        String principalId,
        RawReceivePackInvocationKind invocationKind,
        long acceptedBindingRevision,
        String acceptedSemanticHash,
        List<RawReceivePackRefCommand> commands) {

    public ExecuteRawReceivePackCommandSetCommand {
        requireText(repositoryId, "repositoryId");
        requireText(actorId, "actorId");
        requireText(principalId, "principalId");
        Objects.requireNonNull(invocationKind, "invocationKind");
        if (acceptedBindingRevision < 1) {
            throw new IllegalArgumentException("acceptedBindingRevision must be positive");
        }
        requireText(acceptedSemanticHash, "acceptedSemanticHash");
        commands = List.copyOf(Objects.requireNonNull(commands, "commands"));
        if (commands.isEmpty()) throw new IllegalArgumentException("commands must not be empty");
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
}
