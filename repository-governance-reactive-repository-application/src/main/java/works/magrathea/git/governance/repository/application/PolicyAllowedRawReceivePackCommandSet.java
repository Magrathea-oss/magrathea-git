package works.magrathea.git.governance.repository.application;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Complete command set produced only after application-level evaluation allowed every command. */
public record PolicyAllowedRawReceivePackCommandSet(
        String repositoryId,
        List<RawReceivePackRefCommand> commands) {

    public PolicyAllowedRawReceivePackCommandSet {
        Objects.requireNonNull(repositoryId, "repositoryId");
        if (repositoryId.isBlank()) throw new IllegalArgumentException("repositoryId must not be blank");
        commands = List.copyOf(Objects.requireNonNull(commands, "commands"));
        if (commands.isEmpty()) throw new IllegalArgumentException("commands must not be empty");
        var refs = new HashSet<String>();
        if (commands.stream().map(RawReceivePackRefCommand::refName).anyMatch(ref -> !refs.add(ref))) {
            throw new IllegalArgumentException("A command set must target each ref at most once");
        }
    }
}
