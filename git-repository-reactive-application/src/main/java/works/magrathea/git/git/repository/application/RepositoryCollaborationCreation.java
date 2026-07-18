package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;

/** Typed creation result returned after both governed catalog binding and hosted storage exist. */
public record RepositoryCollaborationCreation(
        UUID repositoryId,
        String canonicalPath,
        String writeState,
        SshCloneLocation sshCloneLocation) {

    public RepositoryCollaborationCreation {
        Objects.requireNonNull(repositoryId, "repositoryId");
        Objects.requireNonNull(canonicalPath, "canonicalPath");
        Objects.requireNonNull(writeState, "writeState");
        Objects.requireNonNull(sshCloneLocation, "sshCloneLocation");
    }
}
