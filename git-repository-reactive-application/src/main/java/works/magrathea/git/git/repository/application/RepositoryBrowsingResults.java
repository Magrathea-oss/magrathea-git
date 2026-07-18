package works.magrathea.git.git.repository.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Immutable, transport-neutral results materialized before JGit resources are closed. */
public final class RepositoryBrowsingResults {

    private RepositoryBrowsingResults() {
    }

    public enum Completeness {
        COMPLETE,
        TRUNCATED
    }

    public enum TreeEntryKind {
        TREE,
        BLOB,
        EXECUTABLE_BLOB,
        SYMLINK,
        GITLINK
    }

    public record RefState(
            String name,
            Optional<String> symbolicTarget,
            String objectId) {
        public RefState {
            Objects.requireNonNull(name, "name");
            symbolicTarget = Objects.requireNonNull(symbolicTarget, "symbolicTarget");
            Objects.requireNonNull(objectId, "objectId");
        }
    }

    public record RefReadProof(List<RefState> before, List<RefState> after) {
        public RefReadProof {
            before = List.copyOf(before);
            after = List.copyOf(after);
        }

        public boolean unchanged() {
            return before.equals(after);
        }
    }

    public record TreeEntry(
            String path,
            String objectId,
            int modeBits,
            TreeEntryKind kind) {
        public TreeEntry {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(objectId, "objectId");
            Objects.requireNonNull(kind, "kind");
        }
    }

    public record TreeSnapshot(
            UUID repositoryId,
            String exactRef,
            String commitId,
            String treePath,
            List<TreeEntry> entries,
            int configuredLimit,
            Completeness completeness,
            RefReadProof refProof) {
        public TreeSnapshot {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(exactRef, "exactRef");
            Objects.requireNonNull(commitId, "commitId");
            Objects.requireNonNull(treePath, "treePath");
            entries = List.copyOf(entries);
            if (configuredLimit < 1 || entries.size() > configuredLimit) {
                throw new IllegalArgumentException("Tree result exceeds its configured limit");
            }
            Objects.requireNonNull(completeness, "completeness");
            Objects.requireNonNull(refProof, "refProof");
        }
    }

    public record FileSnapshot(
            UUID repositoryId,
            String commitId,
            String path,
            byte[] bytes,
            RefReadProof refProof) {
        public FileSnapshot {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(commitId, "commitId");
            Objects.requireNonNull(path, "path");
            bytes = Objects.requireNonNull(bytes, "bytes").clone();
            Objects.requireNonNull(refProof, "refProof");
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }
    }

    public record CommitSnapshot(String objectId, List<String> parentIds) {
        public CommitSnapshot {
            Objects.requireNonNull(objectId, "objectId");
            parentIds = List.copyOf(parentIds);
        }
    }

    public record HistorySnapshot(
            UUID repositoryId,
            String exactRef,
            String capturedTip,
            List<CommitSnapshot> commits,
            int configuredLimit,
            Completeness completeness,
            RefReadProof refProof) {
        public HistorySnapshot {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(exactRef, "exactRef");
            Objects.requireNonNull(capturedTip, "capturedTip");
            commits = List.copyOf(commits);
            if (configuredLimit < 1 || commits.size() > configuredLimit) {
                throw new IllegalArgumentException("History result exceeds its configured limit");
            }
            Objects.requireNonNull(completeness, "completeness");
            Objects.requireNonNull(refProof, "refProof");
        }
    }
}
