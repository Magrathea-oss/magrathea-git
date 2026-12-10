package works.magrathea.git.git.repository.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Immutable Git facts for one bounded default-branch read. */
public record GitSourceInventory(UUID repositoryId, String branch, Optional<String> commitId,
        Status status, List<File> files) {
    public GitSourceInventory {
        Objects.requireNonNull(repositoryId);
        Objects.requireNonNull(branch);
        Objects.requireNonNull(commitId);
        Objects.requireNonNull(status);
        files = List.copyOf(files);
        if ((status == Status.UNBORN) != commitId.isEmpty() || (status != Status.COMPLETE && !files.isEmpty())) {
            throw new IllegalArgumentException("Inventory files require a complete captured tree");
        }
    }

    public enum Status { UNBORN, COMPLETE, LIMIT_REACHED }

    public Selection selection() {
        return new Selection(repositoryId, branch, commitId);
    }

    /** The observed default branch and its optional Git tip, without reading the tree. */
    public record Selection(UUID repositoryId, String branch, Optional<String> commitId) {
        public Selection {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(branch);
            Objects.requireNonNull(commitId);
        }
    }

    /** A tracked regular file and the committed attributes used by language analytics. */
    public record File(String path, long bytes, Map<String, String> attributes) {
        public File {
            Objects.requireNonNull(path);
            if (bytes < 0) throw new IllegalArgumentException("Negative blob size");
            attributes = Map.copyOf(attributes);
        }
    }
}
