package works.magrathea.git.git.repository.application;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Durable evidence for admitted web tag attempts. Git owns the object and ref state. */
public interface RepositoryTagAudit {
    void begin(Attempt attempt, Optional<PolicyBinding> binding) throws IOException;
    void finish(UUID attemptId, Outcome outcome, Instant observedAt) throws IOException;

    enum Operation { CREATE_LIGHTWEIGHT, CREATE_ANNOTATED, DELETE }

    enum Outcome { APPLIED, CONFLICT, TARGET_UNAVAILABLE }

    /** Provenance translated from the profile reserved at publication. */
    record PolicyBinding(String family, String version, long revision, String semanticHash) {}

    record Attempt(UUID id, UUID principalId, UUID repositoryId, Operation operation, String exactRef,
            String expectedObjectId, String replacementObjectId, Instant requestedAt) {}
}
