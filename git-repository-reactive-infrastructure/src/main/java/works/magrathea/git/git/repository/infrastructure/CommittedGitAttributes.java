package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.eclipse.jgit.api.errors.JGitInternalException;
import org.eclipse.jgit.attributes.Attribute;
import org.eclipse.jgit.attributes.AttributesNode;
import org.eclipse.jgit.attributes.AttributesNodeProvider;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.PathFilterGroup;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;

/** Reads committed attributes at the exact paths in a bounded tree comparison. */
final class CommittedGitAttributes {
    private static final String ATTRIBUTE_FILE = ".gitattributes";
    private static final String GENERATED = "linguist-generated";
    private static final int MAX_ATTRIBUTE_BYTES = 64 * 1024;
    private static final int MAX_CONTEXT_TREE_BYTES = 1024 * 1024;
    private static final int MAX_CONTEXT_ENTRIES = 4096;
    static final AttributesNodeProvider COMMITTED_ONLY = new AttributesNodeProvider() {
        public AttributesNode getInfoAttributesNode() { return null; }
        public AttributesNode getGlobalAttributesNode() { return null; }
    };

    private CommittedGitAttributes() {}

    static Set<String> generatedPaths(ObjectReader reader, ObjectId parent, ObjectId head, List<FileChange> changes) {
        Set<String> removed = new HashSet<>();
        Set<String> current = new HashSet<>();
        for (var change : changes) {
            if (!change.exactPath()) continue;
            if (change.newMode() == 0) {
                if (regular(FileMode.fromBits(change.oldMode()))) removed.add(change.path());
            } else if (regular(FileMode.fromBits(change.newMode()))) {
                current.add(change.path());
            }
        }
        var generated = new HashSet<>(marked(reader, head, current));
        generated.addAll(marked(reader, parent, removed));
        return Set.copyOf(generated);
    }

    private static Set<String> marked(ObjectReader reader, ObjectId treeId, Set<String> paths) {
        if (treeId == null || paths.isEmpty()) return Set.of();
        try {
            if (attributeContext(reader, treeId, paths) != AttributeContext.AVAILABLE) return Set.of();
            var generated = new HashSet<String>();
            try (var tree = new TreeWalk(reader)) {
                tree.setAttributesNodeProvider(COMMITTED_ONLY);
                tree.addTree(treeId);
                tree.setFilter(PathFilterGroup.createFromStrings(paths));
                tree.setRecursive(true);
                while (tree.next()) {
                    String path = tree.getPathString();
                    if (paths.contains(path) && generated(tree.getAttributes(0).get(GENERATED))) generated.add(path);
                }
            }
            return generated;
        } catch (IOException | JGitInternalException unavailable) {
            return Set.of();
        }
    }

    private static boolean generated(Attribute attribute) {
        return attribute != null && (attribute.getState() == Attribute.State.SET
                || attribute.getState() == Attribute.State.CUSTOM && Boolean.parseBoolean(attribute.getValue()));
    }

    static boolean mayHaveComparisonRules(ObjectReader reader, ObjectId root, Set<String> paths) throws IOException {
        // The generated-file indicator's preflight only skips a native query when it proves attributes are absent.
        return attributeContext(reader, root, paths) != AttributeContext.ABSENT;
    }

    static void requireCombinedAttributes(ObjectReader reader, ObjectId root, byte[] paths, long deadline) throws IOException {
        if (paths.length == 0) return;
        if (paths[paths.length - 1] != 0) throw new IOException("Invalid native combined diff path records");
        // Preserve raw Git path bytes when selecting attribute ancestry.
        var directories = new HashSet<ByteBuffer>();
        directories.add(ByteBuffer.allocate(0));
        int start = 0;
        for (int index = 0; index < paths.length; index++) {
            if (paths[index] == 0) {
                start = index + 1;
            } else if (paths[index] == '/') {
                directories.add(ByteBuffer.wrap(paths, start, index - start));
                if (directories.size() > MAX_CONTEXT_ENTRIES || index - start > 4096) throw new BoundedNativeGit.WorkLimit();
            }
        }
        long treeBytes = reader.getObjectSize(root, Constants.OBJ_TREE);
        if (treeBytes > MAX_CONTEXT_TREE_BYTES) throw new BoundedNativeGit.WorkLimit();
        try (var tree = new TreeWalk(reader)) {
            tree.addTree(root);
            while (tree.next()) {
                if (tree.getDepth() > 32 || System.nanoTime() - deadline >= 0) {
                    throw new BoundedNativeGit.WorkLimit();
                }
                if (tree.isSubtree() && directories.contains(ByteBuffer.wrap(tree.getRawPath()))) {
                    treeBytes += reader.getObjectSize(tree.getObjectId(0), Constants.OBJ_TREE);
                    if (treeBytes > MAX_CONTEXT_TREE_BYTES) throw new BoundedNativeGit.WorkLimit();
                    tree.enterSubtree();
                } else if (ATTRIBUTE_FILE.equals(tree.getNameString()) && regular(tree.getFileMode(0))) {
                    requireAttributeBlob(reader, tree.getObjectId(0));
                }
            }
        }
    }

    private static void requireAttributeBlob(ObjectReader reader, ObjectId oid) throws IOException {
        var blob = reader.open(oid, Constants.OBJ_BLOB);
        if (blob.getSize() > MAX_ATTRIBUTE_BYTES) {
            throw new RepositoryBrowsingException(Reason.REQUEST_LIMIT_EXCEEDED, "Combined diff attribute input exceeds its read limit");
        }
        blob.getCachedBytes(MAX_ATTRIBUTE_BYTES);
    }

    private enum AttributeContext { ABSENT, AVAILABLE, LIMITED }

    // Admit the relevant attribute blobs and containing trees before interpreting the rules.
    private static AttributeContext attributeContext(ObjectReader reader, ObjectId root, Set<String> paths) throws IOException {
        if (paths.isEmpty()) return AttributeContext.ABSENT;
        var attributePaths = new HashSet<String>();
        attributePaths.add(ATTRIBUTE_FILE);
        for (String path : paths) {
            for (int next = path.indexOf('/'); next >= 0; next = path.indexOf('/', next + 1)) {
                attributePaths.add(path.substring(0, next + 1) + ATTRIBUTE_FILE);
            }
        }
        long treeBytes = reader.getObjectSize(root, Constants.OBJ_TREE);
        if (treeBytes > MAX_CONTEXT_TREE_BYTES) return AttributeContext.LIMITED;
        long attributeBytes = 0;
        int visited = 0;
        try (var tree = new TreeWalk(reader)) {
            tree.addTree(root);
            tree.setFilter(PathFilterGroup.createFromStrings(attributePaths));
            while (tree.next()) {
                if (++visited > MAX_CONTEXT_ENTRIES || tree.getDepth() > 32) return AttributeContext.LIMITED;
                if (attributePaths.contains(tree.getPathString())) {
                    if (!regular(tree.getFileMode(0))) return AttributeContext.LIMITED;
                    attributeBytes += reader.getObjectSize(tree.getObjectId(0), Constants.OBJ_BLOB);
                    if (attributeBytes > MAX_ATTRIBUTE_BYTES) return AttributeContext.LIMITED;
                }
                if (tree.isSubtree()) {
                    treeBytes += reader.getObjectSize(tree.getObjectId(0), Constants.OBJ_TREE);
                    if (treeBytes > MAX_CONTEXT_TREE_BYTES) return AttributeContext.LIMITED;
                    tree.enterSubtree();
                }
            }
        }
        return attributeBytes == 0 ? AttributeContext.ABSENT : AttributeContext.AVAILABLE;
    }

    private static boolean regular(FileMode mode) {
        return mode == FileMode.REGULAR_FILE || mode == FileMode.EXECUTABLE_FILE;
    }
}
