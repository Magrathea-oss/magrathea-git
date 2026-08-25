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

    /** Final non-tag object kind reached by a lightweight or recursively peeled tag. */
    public enum GitObjectKind {
        COMMIT,
        TREE,
        BLOB
    }

    /** Git-authoritative symbolic HEAD state, including a valid unborn local branch. */
    public sealed interface SymbolicDefaultRef permits BornDefaultRef, UnbornDefaultRef {
        String exactRef();
    }

    public record BornDefaultRef(String exactRef, String targetObjectId)
            implements SymbolicDefaultRef {
        public BornDefaultRef {
            exactRef = requireText(exactRef, "exactRef");
            targetObjectId = requireText(targetObjectId, "targetObjectId");
        }
    }

    public record UnbornDefaultRef(String exactRef) implements SymbolicDefaultRef {
        public UnbornDefaultRef {
            exactRef = requireText(exactRef, "exactRef");
        }
    }

    public record LocalBranchRef(
            String exactRef,
            String shortName,
            String targetObjectId) {
        public LocalBranchRef {
            exactRef = requireText(exactRef, "exactRef");
            shortName = requireText(shortName, "shortName");
            targetObjectId = requireText(targetObjectId, "targetObjectId");
        }
    }

    public sealed interface TagTarget permits LightweightTarget, AnnotatedTarget {
        String directObjectId();

        String peeledTargetObjectId();

        GitObjectKind peeledTargetKind();
    }

    public record LightweightTarget(String targetObjectId, GitObjectKind targetKind)
            implements TagTarget {
        public LightweightTarget {
            targetObjectId = requireText(targetObjectId, "targetObjectId");
            Objects.requireNonNull(targetKind, "targetKind");
        }

        @Override
        public String directObjectId() {
            return targetObjectId;
        }

        @Override
        public String peeledTargetObjectId() {
            return targetObjectId;
        }

        @Override
        public GitObjectKind peeledTargetKind() {
            return targetKind;
        }
    }

    public record AnnotatedTarget(
            String tagObjectId,
            String peeledTargetObjectId,
            GitObjectKind peeledTargetKind) implements TagTarget {
        public AnnotatedTarget {
            tagObjectId = requireText(tagObjectId, "tagObjectId");
            peeledTargetObjectId = requireText(peeledTargetObjectId, "peeledTargetObjectId");
            Objects.requireNonNull(peeledTargetKind, "peeledTargetKind");
        }

        @Override
        public String directObjectId() {
            return tagObjectId;
        }
    }

    public record TagRef(String exactRef, String shortName, TagTarget target) {
        public TagRef {
            exactRef = requireText(exactRef, "exactRef");
            shortName = requireText(shortName, "shortName");
            Objects.requireNonNull(target, "target");
        }
    }

    public record BoundedRefPage<T>(List<T> items, int configuredLimit, boolean hasMore) {
        public BoundedRefPage {
            items = List.copyOf(items);
            if (configuredLimit < 1 || items.size() > configuredLimit) {
                throw new IllegalArgumentException("Reference page exceeds its configured limit");
            }
        }
    }

    public record RepositoryRefSnapshot(
            UUID repositoryId,
            SymbolicDefaultRef symbolicDefaultRef,
            BoundedRefPage<LocalBranchRef> branches,
            BoundedRefPage<TagRef> tags) {
        public RepositoryRefSnapshot {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(symbolicDefaultRef, "symbolicDefaultRef");
            Objects.requireNonNull(branches, "branches");
            Objects.requireNonNull(tags, "tags");
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
