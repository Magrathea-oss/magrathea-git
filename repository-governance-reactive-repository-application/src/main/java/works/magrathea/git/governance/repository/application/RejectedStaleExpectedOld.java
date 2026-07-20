package works.magrathea.git.governance.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Durable terminal evidence for an admitted command rejected by JGit's expected-old recheck. */
public record RejectedStaleExpectedOld(
        String attemptId,
        String refName,
        String expectedOldObjectId,
        String proposedNewObjectId,
        String observedObjectId,
        JGitResult jgitResult) {

    public RejectedStaleExpectedOld {
        requireText(attemptId, "attemptId");
        UUID.fromString(attemptId);
        new RawReceivePackRefCommand(refName, expectedOldObjectId, proposedNewObjectId);
        requireObjectId(observedObjectId, "observedObjectId");
        Objects.requireNonNull(jgitResult, "jgitResult");
        if (jgitResult != JGitResult.LOCK_FAILURE) {
            throw new IllegalArgumentException("Stale expected-old evidence requires LOCK_FAILURE");
        }
    }

    public TerminalOutcome outcome() {
        return TerminalOutcome.REJECTED_STALE_EXPECTED_OLD;
    }

    public enum TerminalOutcome {
        REJECTED_STALE_EXPECTED_OLD
    }

    public enum JGitResult {
        LOCK_FAILURE
    }

    private static void requireObjectId(String value, String name) {
        requireText(value, name);
        if (!value.matches("[0-9a-f]{40}")) {
            throw new IllegalArgumentException(name + " must be an exact lowercase SHA-1 object ID");
        }
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
