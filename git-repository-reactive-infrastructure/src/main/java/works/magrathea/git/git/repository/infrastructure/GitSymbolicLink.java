package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.treewalk.TreeWalk;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntryKind;
import works.magrathea.git.git.repository.application.SymlinkSnapshot;
import works.magrathea.git.git.repository.application.SymlinkSnapshot.Destination;
import works.magrathea.git.git.repository.application.SymlinkSnapshot.Status;

/** Resolves committed link blobs against Git trees only, preserving component traversal order. */
final class GitSymbolicLink {
    private static final int PATH_BYTES = 4096;
    private static final int MAX_LINKS = 16;
    private static final int MAX_COMPONENTS = 128;

    private GitSymbolicLink() {}

    static SymlinkSnapshot read(UUID repository, ObjectReader reader, RevCommit commit, String path) throws IOException {
        try (var entry = TreeWalk.forPath(reader, path, commit.getTree())) {
            if (entry == null || !FileMode.SYMLINK.equals(entry.getFileMode(0))) {
                throw new RepositoryBrowsingException(RepositoryBrowsingException.Reason.MISSING_OBJECT, "Requested path has no Git symbolic link");
            }
            var object = entry.getObjectId(0).copy();
            var target = readTarget(reader, object);
            var resolution = resolve(reader, commit, path, target);
            return new SymlinkSnapshot(repository, commit.name(), path, object.name(), target,
                    resolution.status(), resolution.destination());
        }
    }

    private static Resolution resolve(ObjectReader reader, RevCommit commit, String original, String target) throws IOException {
        int lastSlash = original.lastIndexOf('/');
        var directory = new ArrayList<String>();
        if (lastSlash >= 0) directory.addAll(List.of(original.substring(0, lastSlash).split("/")));
        var pending = new ArrayDeque<String>();
        var initial = prepend(pending, target);
        if (initial != null) return new Resolution(initial);
        int links = 1;
        int components = 0;
        while (!pending.isEmpty()) {
            if (++components > MAX_COMPONENTS) return new Resolution(Status.LIMIT_REACHED);
            var part = pending.removeFirst();
            if (part.isEmpty() || part.equals(".")) continue;
            if (part.equals("..")) {
                if (directory.isEmpty()) return new Resolution(Status.EXTERNAL);
                directory.removeLast();
                continue;
            }
            directory.add(part);
            var candidate = String.join("/", directory);
            if (candidate.getBytes(StandardCharsets.UTF_8).length > PATH_BYTES) return new Resolution(Status.LIMIT_REACHED);
            try (var entry = TreeWalk.forPath(reader, candidate, commit.getTree())) {
                if (entry == null) return new Resolution(Status.MISSING);
                var mode = entry.getFileMode(0);
                if (FileMode.TREE.equals(mode)) continue;
                if (FileMode.SYMLINK.equals(mode)) {
                    if (++links > MAX_LINKS) return new Resolution(Status.LIMIT_REACHED);
                    directory.removeLast();
                    var failure = prepend(pending, readTarget(reader, entry.getObjectId(0)));
                    if (failure != null) return new Resolution(failure);
                } else {
                    if (!pending.isEmpty()) return new Resolution(Status.MISSING);
                    var kind = LocalBareHostedRepositoryReadAdapter.kind(mode);
                    return new Resolution(Status.RESOLVED, new Destination(candidate, kind));
                }
            }
        }
        return new Resolution(Status.RESOLVED, new Destination(String.join("/", directory), TreeEntryKind.TREE));
    }

    private static Status prepend(ArrayDeque<String> pending, String target) {
        if (target == null || target.isEmpty()) return Status.UNAVAILABLE;
        if (target.startsWith("/")) return Status.EXTERNAL;
        if (target.indexOf('\\') >= 0 || target.chars().anyMatch(character -> character < 0x20 || character == 0x7f)) {
            return Status.UNAVAILABLE;
        }
        var parts = target.split("/", -1);
        if (parts.length + pending.size() > MAX_COMPONENTS) return Status.LIMIT_REACHED;
        for (int index = parts.length - 1; index >= 0; index--) pending.addFirst(parts[index]);
        return null;
    }

    private static String readTarget(ObjectReader reader, ObjectId id) throws IOException {
        try {
            var blob = reader.open(id, Constants.OBJ_BLOB);
            if (blob.getSize() > PATH_BYTES) return null;
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(blob.getBytes(PATH_BYTES))).toString();
        } catch (CharacterCodingException | MissingObjectException | IncorrectObjectTypeException unreadable) {
            return null;
        }
    }

    private record Resolution(Status status, Destination destination) {
        Resolution(Status status) { this(status, null); }
    }
}
