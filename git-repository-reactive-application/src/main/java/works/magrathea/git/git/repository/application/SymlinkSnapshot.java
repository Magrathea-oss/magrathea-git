package works.magrathea.git.git.repository.application;

import java.util.Objects;
import java.util.UUID;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntryKind;

/** A symbolic link's recorded blob and the result of resolving its target inside one Git tree. */
public record SymlinkSnapshot(UUID repositoryId, String commitId, String path, String objectId,
        String target, Status status, Destination destination) {
    public enum Status { RESOLVED, EXTERNAL, MISSING, LIMIT_REACHED, UNAVAILABLE }

    public record Destination(String path, TreeEntryKind kind) {
        public Destination {
            Objects.requireNonNull(path);
            Objects.requireNonNull(kind);
            if (kind == TreeEntryKind.SYMLINK || path.isEmpty() && kind != TreeEntryKind.TREE) {
                throw new IllegalArgumentException("Expected a resolved Git tree entry");
            }
        }
    }

    public SymlinkSnapshot {
        Objects.requireNonNull(repositoryId);
        Objects.requireNonNull(commitId);
        Objects.requireNonNull(path);
        Objects.requireNonNull(objectId);
        Objects.requireNonNull(status);
        if ((status == Status.RESOLVED) != (destination != null) || (target == null && status != Status.UNAVAILABLE)) {
            throw new IllegalArgumentException("Invalid symbolic link observation");
        }
    }
}
