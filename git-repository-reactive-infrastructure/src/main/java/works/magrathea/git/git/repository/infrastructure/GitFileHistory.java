package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.AnyObjectId;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitTraversal;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryEntry;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileHistoryStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PathChange;

/** One read on the hosted scheduler. The queue contains immutable commit/path pairs, never ref names. */
final class GitFileHistory {
    private static final long MAX_READ_NANOS = Duration.ofSeconds(5).toNanos();
    private static final int PAGE_SIZE = 16;
    private static final int PAGE_VISITS = 128;
    private static final int MAX_VISITS = 2048;
    private static final int MAX_EDGES = 8192;
    private static final int MAX_TREE_BYTES = 512 * 1024;
    private static final int MAX_TREE_READ_BYTES = 32 * 1024 * 1024;
    private static final int MAX_RENAME_ENTRIES = 64;
    private static final int MAX_RENAME_SCAN = 16_384;
    private static final int MAX_RENAME_DETECTIONS = 32;

    private record Point(ObjectId commit, String path) {}
    private record Pending(Point point, long committedAt, int order) {}
    private record TreePath(ObjectId tree, String path) {}
    private record TreePair(ObjectId oldTree, ObjectId newTree) {}
    private record Blob(ObjectId id, int mode) {}
    private record Parent(RevCommit commit, Optional<Blob> file) {}

    private final ObjectReader reader;
    private final RevWalk walk;
    private final PriorityQueue<Pending> pending = new PriorityQueue<>(
            Comparator.comparingLong(Pending::committedAt).reversed().thenComparingInt(Pending::order));
    private final Set<Point> scheduled = new HashSet<>();
    private final Map<TreePath, Optional<Blob>> pathCache = new HashMap<>();
    private final Map<TreePair, Map<String, String>> renameCache = new HashMap<>();
    private final long started = System.nanoTime();
    private int treeBytes;
    private int edges;
    private int renameScan;

    GitFileHistory(ObjectReader reader, RevWalk walk) {
        this.reader = reader;
        this.walk = walk;
        walk.setRetainBody(false);
    }

    FileHistoryPage read(UUID id, ObjectId oid, FileHistoryQuery query) throws IOException {
        int offset = offset(id, query);
        RevCommit tip;
        try {
            tip = GitCommitInspector.readCommit(reader, walk, oid);
        } catch (CorruptObjectException corrupt) {
            throw unavailableHistory(corrupt);
        }
        var rows = new ArrayList<FileHistoryEntry>();
        int visited = 0;
        try {
            if (file(tip.getTree(), query.path()).isEmpty()) {
                throw new RepositoryBrowsingException(Reason.NOT_A_BLOB, "File unavailable at selected commit");
            }
            enqueue(tip, query.path());
            while (!pending.isEmpty() && visited < MAX_VISITS) {
                if (System.nanoTime() - started > MAX_READ_NANOS) throw new WorkLimit();
                Point point = pending.remove().point();
                visit(point, query, visited >= offset ? rows : null);
                visited++;
                if (rows.size() == PAGE_SIZE || visited == offset + PAGE_VISITS) break;
            }
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw unavailableHistory(unavailable);
        } catch (WorkLimit limit) {
            return new FileHistoryPage(id, query, rows, FileHistoryStatus.LIMIT_REACHED, Optional.empty());
        } catch (RepositoryBrowsingException error) {
            if (error.reason() != Reason.REQUEST_LIMIT_EXCEEDED) throw error;
            return new FileHistoryPage(id, query, rows, FileHistoryStatus.LIMIT_REACHED, Optional.empty());
        }
        if (visited < offset) throw new IllegalArgumentException("History continuation exceeds the lineage");
        if (pending.isEmpty()) return new FileHistoryPage(id, query, rows, FileHistoryStatus.COMPLETE, Optional.empty());
        if (visited == MAX_VISITS) return new FileHistoryPage(id, query, rows, FileHistoryStatus.LIMIT_REACHED, Optional.empty());
        return new FileHistoryPage(id, query, rows, FileHistoryStatus.MORE, Optional.of(cursor(id, query, visited)));
    }

    private void enqueue(RevCommit commit, String path) throws IOException {
        Point next = new Point(commit, path);
        if (!scheduled.add(next)) return;
        walk.parseBody(commit);
        try {
            var committer = commit.getCommitterIdent();
            long time = committer == null ? Long.MIN_VALUE : committer.getWhenAsInstant().getEpochSecond();
            pending.add(new Pending(next, time, scheduled.size()));
        } finally {
            commit.disposeBody();
        }
    }

    private void visit(Point point, FileHistoryQuery query, List<FileHistoryEntry> rows) throws IOException {
        var commit = requiredCommit(point.commit());
        var after = file(commit.getTree(), point.path());
        boolean firstParent = query.traversal() == CommitTraversal.FIRST_PARENT;
        int parentsToVisit = firstParent ? Math.min(1, commit.getParentCount()) : commit.getParentCount();
        edges += parentsToVisit;
        if (edges > MAX_EDGES || commit.getParentCount() > 32) throw new WorkLimit();
        var parents = new ArrayList<Parent>();
        for (int index = 0; index < parentsToVisit; index++) {
            var parent = requiredCommit(commit.getParent(index));
            var before = file(parent.getTree(), point.path());
            if (before.equals(after)) {
                // A path-identical parent explains this version, including a merge that
                // simply took its second parent's file. Earlier unrelated parents drop out.
                enqueue(parent, point.path());
                return;
            }
            parents.add(new Parent(parent, before));
        }
        Optional<String> previous = Optional.empty();
        for (Parent parent : parents) {
            String parentPath = point.path();
            if (after.isPresent() && parent.file().isEmpty()) {
                parentPath = previousPath(parent.commit(), commit, point.path()).orElse(point.path());
                if (!parentPath.equals(point.path()) && previous.isEmpty()) previous = Optional.of(parentPath);
            }
            enqueue(parent.commit(), parentPath);
        }
        if (rows == null || (after.isEmpty() && parents.isEmpty())) return;
        walk.parseBody(commit);
        try {
            var committer = commit.getCommitterIdent();
            if (query.since().isPresent() || query.until().isPresent()) {
                if (committer == null || !query.includes(committer.getWhenAsInstant().atZone(ZoneOffset.UTC).toLocalDate())) return;
            }
            PathChange change;
            if (parents.size() > 1) change = PathChange.MERGE;
            else if (previous.isPresent()) change = PathChange.RENAME;
            else if (after.isEmpty()) change = PathChange.DELETE;
            else if (firstParent && commit.getParentCount() > 1) change = PathChange.MERGE;
            else if (parents.isEmpty() || parents.getFirst().file().isEmpty()) change = PathChange.ADD;
            else change = PathChange.MODIFY;
            var snapshot = new CommitSnapshot(commit.name(), Arrays.stream(commit.getParents()).map(RevCommit::name).toList(),
                    GitCommitInspector.metadata(commit));
            rows.add(new FileHistoryEntry(snapshot, point.path(), change, previous, after.map(blob -> blob.id().name()),
                    commit.getRawGpgSignature() != null));
        } finally {
            commit.disposeBody();
        }
    }

    private RevCommit requiredCommit(ObjectId oid) throws IOException {
        try {
            return GitCommitInspector.readCommit(reader, walk, oid);
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == Reason.INVALID_REF) throw unavailableHistory(failure);
            throw failure;
        }
    }

    private Optional<Blob> file(ObjectId root, String path) throws IOException {
        var key = new TreePath(root, path);
        var cached = pathCache.get(key);
        if (cached != null) return cached;
        String[] parts = path.split("/", -1);
        if (parts.length > 32 || path.getBytes(StandardCharsets.UTF_8).length > 4096) throw new WorkLimit();
        ObjectId tree = root;
        Optional<Blob> result = Optional.empty();
        for (int i = 0; i < parts.length; i++) {
            admitTree(tree);
            try (var found = TreeWalk.forPath(reader, parts[i], tree)) {
                if (found == null) break;
                var mode = found.getFileMode(0);
                if (i == parts.length - 1 && mode.getObjectType() == Constants.OBJ_BLOB) {
                    result = Optional.of(new Blob(found.getObjectId(0), mode.getBits()));
                }
                if (!mode.equals(FileMode.TREE)) break;
                tree = found.getObjectId(0);
            }
        }
        pathCache.put(key, result);
        return result;
    }

    private void admitTree(ObjectId tree) throws IOException {
        long size = reader.getObjectSize(tree, Constants.OBJ_TREE);
        if (size > MAX_TREE_BYTES || size > MAX_TREE_READ_BYTES - treeBytes) throw new WorkLimit();
        treeBytes += (int) size;
    }

    private Optional<String> previousPath(RevCommit parent, RevCommit commit, String path) throws IOException {
        var pair = new TreePair(parent.getTree(), commit.getTree());
        var renames = renameCache.get(pair);
        if (renames == null) {
            if (renameCache.size() == MAX_RENAME_DETECTIONS) throw new WorkLimit();
            renames = detectRenames(pair);
            renameCache.put(pair, renames);
        }
        String previous = renames.get(path);
        if (previous != null) {
            try {
                LocalBareHostedRepositoryReadAdapter.validateGitPath(previous, false);
            } catch (RepositoryBrowsingException unsupported) {
                throw new WorkLimit();
            }
        }
        return Optional.ofNullable(previous);
    }

    private Map<String, String> detectRenames(TreePair pair) throws IOException {
        admitTree(pair.oldTree());
        admitTree(pair.newTree());
        List<DiffEntry> candidates;
        try (var trees = new TreeWalk(reader)) {
            trees.addTree(pair.oldTree());
            trees.addTree(pair.newTree());
            trees.setRecursive(true);
            trees.setFilter(new RenameCandidates());
            candidates = DiffEntry.scan(trees);
        }
        if (candidates.stream().noneMatch(entry -> entry.getChangeType() == DiffEntry.ChangeType.DELETE)) return Map.of();
        var detector = GitRenameDetection.detector(requiredRenameSizes(reader), MAX_RENAME_ENTRIES);
        detector.addAll(candidates);
        var matches = detector.compute();
        if (detector.isOverRenameLimit()) throw new WorkLimit();
        var result = new HashMap<String, String>();
        for (var entry : matches) {
            if (entry.getChangeType() == DiffEntry.ChangeType.RENAME) {
                result.put(entry.getNewPath(), entry.getOldPath());
            }
        }
        return result;
    }

    private static ObjectReader requiredRenameSizes(ObjectReader reader) {
        return new ObjectReader.Filter() {
            @Override
            protected ObjectReader delegate() {
                return reader;
            }

            @Override
            public ObjectReader newReader() {
                return requiredRenameSizes(reader.newReader());
            }

            @Override
            public long getObjectSize(AnyObjectId objectId, int typeHint) throws IOException {
                try {
                    return reader.getObjectSize(objectId, typeHint);
                } catch (MissingObjectException unavailable) {
                    // JGit's rename content source treats a missing blob as an empty blob.
                    throw unavailableHistory(unavailable);
                }
            }
        };
    }

    private static RepositoryBrowsingException unavailableHistory(Throwable unavailable) {
        return new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                "Required Git file history object could not be read", unavailable);
    }

    private final class RenameCandidates extends TreeFilter {
        private int candidates;
        @Override
        public boolean include(TreeWalk tree) throws IOException {
            if (++renameScan > MAX_RENAME_SCAN || tree.getDepth() > 32) throw new WorkLimit();
            if (tree.getRawMode(0) == tree.getRawMode(1) && tree.idEqual(0, 1)) return false;
            if (tree.isSubtree()) {
                for (int i = 0; i < 2; i++) {
                    if (tree.getFileMode(i).equals(FileMode.TREE)) admitTree(tree.getObjectId(i));
                }
                return true;
            }
            if (tree.getRawMode(0) != 0 && tree.getRawMode(1) != 0) return false;
            if (tree.getFileMode(0).getObjectType() != Constants.OBJ_BLOB
                    && tree.getFileMode(1).getObjectType() != Constants.OBJ_BLOB) return false;
            if (++candidates > MAX_RENAME_ENTRIES || tree.getRawPath().length > 4096
                    || !Arrays.equals(tree.getRawPath(), tree.getPathString().getBytes(StandardCharsets.UTF_8))) throw new WorkLimit();
            return true;
        }
        @Override public boolean shouldBeRecursive() { return true; }
        @Override public TreeFilter clone() { return new RenameCandidates(); }
    }

    private static int offset(UUID id, FileHistoryQuery query) {
        if (query.cursor().isEmpty()) return 0;
        String value = query.cursor().get();
        if (!value.matches("v1-[1-9][0-9]{0,3}-[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid history cursor");
        int position = Integer.parseInt(value.split("-", 3)[1]);
        if (position >= MAX_VISITS || !value.equals(cursor(id, query, position))) throw new IllegalArgumentException("Invalid history cursor");
        return position;
    }

    private static String cursor(UUID id, FileHistoryQuery query, int position) {
        String identity = String.join("\n", "file-history-v1", id.toString(), query.commitId(), query.path(),
                query.since().map(Object::toString).orElse(""), query.until().map(Object::toString).orElse(""), Integer.toString(position));
        if (query.traversal() == CommitTraversal.FIRST_PARENT) identity += "\nfirst-parent";
        try {
            return "v1-" + position + "-" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(identity.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static final class WorkLimit extends RuntimeException {
        private WorkLimit() { super(null, null, false, false); }
    }
}
