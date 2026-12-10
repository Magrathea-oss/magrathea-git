package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.treewalk.TreeWalk;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchQuery;

/** Visits openable committed entries in Git tree order under the hosted search bounds. */
final class GitSearchTree {
    static final int MAX_OBJECT_BYTES = 1024 * 1024;
    private static final int MAX_TREE_BYTES = 32 * MAX_OBJECT_BYTES;
    private static final int MAX_ENTRIES = 10_000;
    private static final int MAX_DEPTH = 64;
    private static final int MAX_PATH_BYTES = 4096;

    private GitSearchTree() {}

    @FunctionalInterface
    interface EntryVisitor {
        boolean accept(String path, FileMode mode, ObjectId objectId) throws IOException;
    }

    enum End { EXHAUSTED, VISITOR_STOPPED, WORK_LIMIT }

    static End visit(ObjectReader reader, ObjectId root, EntryVisitor visitor) throws IOException {
        return visit(reader, root, null, visitor);
    }

    static End visit(ObjectReader reader, ObjectId root, String scope, EntryVisitor visitor) throws IOException {
        String scopePrefix = scope == null ? null : scope + "/";
        try (var tree = new TreeWalk(reader)) {
            long bytes = reader.getObjectSize(root, Constants.OBJ_TREE);
            if (bytes > MAX_OBJECT_BYTES) return End.WORK_LIMIT;
            int visited = 0;
            tree.addTree(root);
            while (tree.next()) {
                if (++visited > MAX_ENTRIES || tree.getPathLength() > MAX_PATH_BYTES) return End.WORK_LIMIT;
                boolean subtree = tree.isSubtree();
                String path = scope != null || !subtree ? tree.getPathString() : null;
                boolean included = scope == null || path.equals(scope) || path.startsWith(scopePrefix);
                if (subtree) {
                    if (scope != null && !(included || scope.startsWith(path + "/"))) continue;
                    if (scope != null && !utf8Path(tree, path)) continue;
                    long size = reader.getObjectSize(tree.getObjectId(0), Constants.OBJ_TREE);
                    if (size > MAX_OBJECT_BYTES || bytes + size > MAX_TREE_BYTES || tree.getDepth() >= MAX_DEPTH) {
                        return End.WORK_LIMIT;
                    }
                    bytes += size;
                    tree.enterSubtree();
                    continue;
                }
                if (included && FileSearchQuery.openablePath(path) && utf8Path(tree, path)
                        && !visitor.accept(path, tree.getFileMode(0), tree.getObjectId(0))) return End.VISITOR_STOPPED;
            }
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                    "Required Git search object could not be read", unavailable);
        }
        return End.EXHAUSTED;
    }

    private static boolean utf8Path(TreeWalk tree, String path) {
        return Arrays.equals(tree.getRawPath(), path.getBytes(StandardCharsets.UTF_8));
    }
}
