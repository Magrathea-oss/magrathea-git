package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.governance.repository.application.CurrentPushRepositoryAuthority;
import works.magrathea.git.governance.repository.application.RawReceivePackInvocationKind;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;

/** Exact authority and command-set snapshot accepted by the caller before execution-time revalidation. */
public record BeginGovernedReceivePackCommand(
        String repositoryId,
        String actorId,
        String principalId,
        String acceptedPermission,
        String acceptedWriteState,
        long acceptedBindingRevision,
        String acceptedProfileFamily,
        String acceptedProfileVersion,
        String acceptedSemanticHash,
        RawReceivePackInvocationKind invocationKind,
        List<RawReceivePackRefCommand> commands) {

    public BeginGovernedReceivePackCommand {
        requireText(repositoryId, "repositoryId");
        requireText(actorId, "actorId");
        requireText(principalId, "principalId");
        requireText(acceptedPermission, "acceptedPermission");
        requireText(acceptedWriteState, "acceptedWriteState");
        if (acceptedBindingRevision < 1) {
            throw new IllegalArgumentException("acceptedBindingRevision must be positive");
        }
        requireText(acceptedProfileFamily, "acceptedProfileFamily");
        requireText(acceptedProfileVersion, "acceptedProfileVersion");
        requireText(acceptedSemanticHash, "acceptedSemanticHash");
        Objects.requireNonNull(invocationKind, "invocationKind");
        commands = List.copyOf(Objects.requireNonNull(commands, "commands"));
        if (commands.isEmpty()) {
            throw new IllegalArgumentException("commands must not be empty");
        }
        UUID.fromString(repositoryId);
        if (!CurrentPushRepositoryAuthority.REQUIRED_PERMISSION.equals(acceptedPermission)
                || !CurrentPushRepositoryAuthority.REQUIRED_WRITE_STATE.equals(acceptedWriteState)) {
            throw new IllegalArgumentException("Governed receive-pack requires push permission and writable state");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
