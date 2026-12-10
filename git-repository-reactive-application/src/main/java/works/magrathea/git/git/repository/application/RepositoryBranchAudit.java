package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Durable evidence of admitted branch transitions and their observed outcomes. */
public interface RepositoryBranchAudit {
    void begin(Attempt attempt) throws IOException;
    void finish(UUID attempt, Outcome outcome, Instant observedAt) throws IOException;

    enum Outcome { APPLIED, CONFLICT, START_UNAVAILABLE, NOT_INTEGRATED }

    sealed interface Change permits Creation, RepositoryBranchDeletion.Selection {
        String ref();
    }

    record Creation(String ref, String startPoint, String commitId) implements Change {}

    /** Provenance of the exact immutable profile reserved through publication. */
    record PolicyBinding(String family, String version, long revision, String semanticHash) {}

    record Attempt(UUID id, UUID principalId, UUID repositoryId, Change change,
            Optional<PolicyBinding> binding, Instant requestedAt) {}
}
