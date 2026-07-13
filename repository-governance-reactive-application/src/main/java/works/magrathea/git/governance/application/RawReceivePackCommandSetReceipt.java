package works.magrathea.git.governance.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import works.magrathea.git.repository.governance.domain.CompiledPolicy.Decision;

/** Policy and execution receipt for one complete raw receive-pack command set. */
public record RawReceivePackCommandSetReceipt(
        String repositoryId,
        long bindingRevision,
        String profileFamily,
        String profileVersion,
        String semanticHash,
        Decision commandSetDecision,
        List<CommandDecision> commandDecisions,
        Map<String, String> resultingRefs) {

    public RawReceivePackCommandSetReceipt {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(profileFamily, "profileFamily");
        Objects.requireNonNull(profileVersion, "profileVersion");
        Objects.requireNonNull(semanticHash, "semanticHash");
        Objects.requireNonNull(commandSetDecision, "commandSetDecision");
        commandDecisions = List.copyOf(Objects.requireNonNull(commandDecisions, "commandDecisions"));
        resultingRefs = Map.copyOf(Objects.requireNonNull(resultingRefs, "resultingRefs"));
    }

    public record CommandDecision(
            String refName,
            String oldObjectId,
            String newObjectId,
            Decision decision,
            String diagnosticCode,
            String diagnosticMessage) {
        public CommandDecision {
            Objects.requireNonNull(refName, "refName");
            Objects.requireNonNull(oldObjectId, "oldObjectId");
            Objects.requireNonNull(newObjectId, "newObjectId");
            Objects.requireNonNull(decision, "decision");
            Objects.requireNonNull(diagnosticCode, "diagnosticCode");
            Objects.requireNonNull(diagnosticMessage, "diagnosticMessage");
        }
    }
}
