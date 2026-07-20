package works.magrathea.git.ssh.transport.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Typed application-policy lifecycle around the single JGit-owned receive-pack mutation.
 *
 * <p>Evaluation runs immediately before JGit applies commands. Completion runs only after JGit
 * exposes command results and the adapter verifies exact post-state. The default completion keeps
 * the existing decision-only REQ-SSH-SVC-002 assembly source-compatible.
 */
public interface SshReceivePackPolicyPort {

    /** Evaluates one complete set of receive-pack ref commands. */
    Admission evaluate(Request request);

    /** Receives typed JGit outcomes after the sole mutation owner has verified exact post-state. */
    default void complete(Completion completion) {
        // Decision-only policies have no accepted lifecycle to complete.
    }

    /** Receives a terminal mechanical stale result after JGit has recorded it. */
    default void rejectStaleExpectedOld(StaleExpectedOldRejection rejection) {
        throw new IllegalStateException(
                "Admitted stale expected-old result has no terminal persistence handler");
    }

    enum Decision {
        ALLOW,
        DENY
    }

    record Admission(Decision decision, Optional<String> attemptId) {

        public Admission {
            Objects.requireNonNull(decision, "decision");
            attemptId = Objects.requireNonNull(attemptId, "attemptId");
            if ((decision == Decision.ALLOW) != attemptId.isPresent()) {
                throw new IllegalArgumentException("Only an allowed admission carries an attempt ID");
            }
            attemptId.ifPresent(value -> {
                if (value.isBlank()) {
                    throw new IllegalArgumentException("attemptId must not be blank");
                }
            });
        }

        public static Admission allow(String attemptId) {
            return new Admission(Decision.ALLOW, Optional.of(attemptId));
        }

        public static Admission deny() {
            return new Admission(Decision.DENY, Optional.empty());
        }
    }

    record Request(
            String principalId,
            String repositoryId,
            List<ProposedRefUpdate> commands) {

        public Request {
            Objects.requireNonNull(principalId, "principalId");
            Objects.requireNonNull(repositoryId, "repositoryId");
            commands = List.copyOf(commands);
        }
    }

    record ProposedRefUpdate(
            String refName,
            String oldObjectId,
            String newObjectId) {

        public ProposedRefUpdate {
            Objects.requireNonNull(refName, "refName");
            Objects.requireNonNull(oldObjectId, "oldObjectId");
            Objects.requireNonNull(newObjectId, "newObjectId");
        }
    }

    record Completion(
            String attemptId,
            Request request,
            List<CommandResult> commandResults,
            Map<String, String> resultingRefs) {

        public Completion {
            Objects.requireNonNull(attemptId, "attemptId");
            Objects.requireNonNull(request, "request");
            commandResults = List.copyOf(Objects.requireNonNull(commandResults, "commandResults"));
            resultingRefs = Map.copyOf(Objects.requireNonNull(resultingRefs, "resultingRefs"));
            if (attemptId.isBlank() || commandResults.isEmpty()) {
                throw new IllegalArgumentException("Completion requires an attempt and command results");
            }
        }
    }

    record CommandResult(
            String refName,
            String oldObjectId,
            String newObjectId,
            CommandStatus status) {

        public CommandResult {
            Objects.requireNonNull(refName, "refName");
            Objects.requireNonNull(oldObjectId, "oldObjectId");
            Objects.requireNonNull(newObjectId, "newObjectId");
            Objects.requireNonNull(status, "status");
        }
    }

    enum CommandStatus {
        OK,
        REJECTED
    }

    /** Exact one-command evidence from JGit's terminal expected-old lock failure. */
    record StaleExpectedOldRejection(
            String attemptId,
            String refName,
            String expectedOldObjectId,
            String proposedNewObjectId,
            String observedObjectId,
            MechanicalResult result) {

        public StaleExpectedOldRejection {
            requireText(attemptId, "attemptId");
            requireText(refName, "refName");
            requireObjectId(expectedOldObjectId, "expectedOldObjectId");
            requireObjectId(proposedNewObjectId, "proposedNewObjectId");
            requireObjectId(observedObjectId, "observedObjectId");
            Objects.requireNonNull(result, "result");
            if (result != MechanicalResult.LOCK_FAILURE) {
                throw new IllegalArgumentException(
                        "Stale expected-old rejection requires LOCK_FAILURE");
            }
        }

        private static void requireObjectId(String value, String name) {
            requireText(value, name);
            if (!value.matches("[0-9a-f]{40}")) {
                throw new IllegalArgumentException(
                        name + " must be an exact lowercase SHA-1 object ID");
            }
        }

        private static void requireText(String value, String name) {
            Objects.requireNonNull(value, name);
            if (value.isBlank()) {
                throw new IllegalArgumentException(name + " must not be blank");
            }
        }
    }

    enum MechanicalResult {
        LOCK_FAILURE
    }
}
