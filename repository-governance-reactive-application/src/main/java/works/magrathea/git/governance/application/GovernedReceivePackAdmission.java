package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.governance.repository.application.RawReceivePackRefCommand;

/** Accepted intent identity returned only after current authority and policy have been journaled. */
public record GovernedReceivePackAdmission(
        String attemptId,
        String repositoryId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        List<RawReceivePackRefCommand> commands) {

    public GovernedReceivePackAdmission {
        Objects.requireNonNull(attemptId, "attemptId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(profileFamily, "profileFamily");
        Objects.requireNonNull(profileVersion, "profileVersion");
        Objects.requireNonNull(semanticHash, "semanticHash");
        commands = List.copyOf(Objects.requireNonNull(commands, "commands"));
        UUID.fromString(attemptId);
        UUID.fromString(repositoryId);
    }
}
