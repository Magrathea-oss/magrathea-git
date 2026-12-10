package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.eclipse.jgit.api.errors.JGitInternalException;
import org.eclipse.jgit.attributes.Attributes;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import works.magrathea.git.git.repository.application.GitSourceInventory;
import works.magrathea.git.git.repository.application.GitSourceInventory.Status;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;

final class GitDefaultBranchInventory {
    private static final int MAX_ENTRIES = 2_048;
    private static final int MAX_TREE_BYTES = 1_048_576;
    private static final int MAX_ATTRIBUTE_BYTES = 65_536;
    private static final int MAX_DEPTH = 32;
    private static final List<String> LANGUAGE_ATTRIBUTES = List.of(
            "linguist-detectable", "linguist-generated", "linguist-vendored", "linguist-language", "linguist-documentation");

    private GitDefaultBranchInventory() {}

    static GitSourceInventory capture(UUID id, Ref head, ObjectReader reader) throws IOException {
        String branch = head.getTarget().getName();
        ObjectId tip = head.getObjectId();
        if (tip == null) return new GitSourceInventory(id, branch, Optional.empty(), Status.UNBORN, List.of());
        var commit = Optional.of(tip.name());
        try (var revisions = new RevWalk(reader)) {
            if (reader.getObjectSize(tip, Constants.OBJ_COMMIT) > MAX_TREE_BYTES) {
                return new GitSourceInventory(id, branch, commit, Status.LIMIT_REACHED, List.of());
            }
            revisions.setRetainBody(false);
            ObjectId root = revisions.parseCommit(tip).getTree().getId();
            if (!withinBudget(reader, root)) {
                return new GitSourceInventory(id, branch, commit, Status.LIMIT_REACHED, List.of());
            }
            var files = new ArrayList<GitSourceInventory.File>();
            try (var tree = new TreeWalk(reader)) {
                tree.setAttributesNodeProvider(CommittedGitAttributes.COMMITTED_ONLY);
                tree.addTree(root);
                tree.setRecursive(true);
                while (tree.next()) {
                    var mode = tree.getFileMode(0);
                    if (mode != FileMode.REGULAR_FILE && mode != FileMode.EXECUTABLE_FILE) continue;
                    if (tree.getNameString().equals(".gitattributes")) continue;
                    long bytes = reader.getObjectSize(tree.getObjectId(0), Constants.OBJ_BLOB);
                    files.add(new GitSourceInventory.File(tree.getPathString(), bytes, languageAttributes(tree.getAttributes(0))));
                }
            }
            return new GitSourceInventory(id, branch, commit, Status.COMPLETE, files);
        } catch (IOException | JGitInternalException failure) {
            // TreeWalk wraps I/O exceptions from the committed attribute read.
            Throwable cause = failure instanceof JGitInternalException ? failure.getCause() : failure;
            if (cause instanceof MissingObjectException || cause instanceof IncorrectObjectTypeException
                    || cause instanceof CorruptObjectException) {
                throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                        "Required Git language inventory object could not be read", failure);
            }
            throw failure;
        }
    }

    // Check tree sizes before entering them and all attribute sizes before JGit parses any rules.
    private static boolean withinBudget(ObjectReader reader, ObjectId root) throws IOException {
        long treeBytes = reader.getObjectSize(root, Constants.OBJ_TREE);
        if (treeBytes > MAX_TREE_BYTES) return false;
        long attributeBytes = 0;
        int entries = 0;
        try (var tree = new TreeWalk(reader)) {
            tree.addTree(root);
            while (tree.next()) {
                if (++entries > MAX_ENTRIES || tree.getDepth() > MAX_DEPTH || tree.getPathLength() > 4_096) return false;
                if (tree.getNameString().equals(".gitattributes")) {
                    var mode = tree.getFileMode(0);
                    if (mode != FileMode.REGULAR_FILE && mode != FileMode.EXECUTABLE_FILE) {
                        throw new IOException("Committed attribute source is not a regular file");
                    }
                    long size = reader.getObjectSize(tree.getObjectId(0), Constants.OBJ_BLOB);
                    if (size > MAX_ATTRIBUTE_BYTES - attributeBytes) return false;
                    attributeBytes += size;
                }
                if (tree.isSubtree()) {
                    long size = reader.getObjectSize(tree.getObjectId(0), Constants.OBJ_TREE);
                    if (size > MAX_TREE_BYTES - treeBytes) return false;
                    treeBytes += size;
                    tree.enterSubtree();
                }
            }
        }
        return true;
    }

    private static Map<String, String> languageAttributes(Attributes attributes) {
        var result = new HashMap<String, String>();
        for (String key : LANGUAGE_ATTRIBUTES) {
            var attribute = attributes.get(key);
            if (attribute == null) continue;
            switch (attribute.getState()) {
                case SET -> result.put(key, "true");
                case UNSET -> result.put(key, "false");
                case CUSTOM -> result.put(key, attribute.getValue());
                case UNSPECIFIED -> { }
            }
        }
        return result;
    }
}
