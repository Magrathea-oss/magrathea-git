package works.magrathea.git.governance.repository.application;

import java.time.Instant;
import java.util.Objects;

/** Bounded operator evidence atomically persisted with a repository integrity fence. */
public record RepositoryIntegrityQuarantineEvidence(
        String attemptId,
        String repositoryId,
        String operatorCode,
        String verificationStage,
        String pinnedAuthorityCommit,
        Instant occurredAt) {

    public RepositoryIntegrityQuarantineEvidence {
        Objects.requireNonNull(attemptId, "attemptId");
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(operatorCode, "operatorCode");
        Objects.requireNonNull(verificationStage, "verificationStage");
        Objects.requireNonNull(pinnedAuthorityCommit, "pinnedAuthorityCommit");
        Objects.requireNonNull(occurredAt, "occurredAt");
    }
}
