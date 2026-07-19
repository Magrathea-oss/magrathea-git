package works.magrathea.git.governance.repository.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Typed JGit command outcomes and exact post-state used to complete an accepted intent. */
public record AcceptedReceivePackCompletion(
        String attemptId,
        List<CommandResult> commandResults,
        Map<String, String> resultingRefs) {

    public AcceptedReceivePackCompletion {
        requireText(attemptId, "attemptId");
        UUID.fromString(attemptId);
        commandResults = List.copyOf(Objects.requireNonNull(commandResults, "commandResults"));
        resultingRefs = Map.copyOf(Objects.requireNonNull(resultingRefs, "resultingRefs"));
        if (commandResults.isEmpty()) {
            throw new IllegalArgumentException("commandResults must not be empty");
        }
    }

    public record CommandResult(
            String refName,
            String oldObjectId,
            String newObjectId,
            Status status) {

        public CommandResult {
            new RawReceivePackRefCommand(refName, oldObjectId, newObjectId);
            Objects.requireNonNull(status, "status");
        }
    }

    public enum Status {
        OK,
        REJECTED
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
