package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.eclipse.jgit.diff.RawText;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.util.QuotedString;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameLine;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitMetadata;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileBlame;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PreviousFile;

/** Request-scoped adapter. JGit admits immutable objects from the authorized repository. */
final class GitFileBlame {
    private static final int MAX_BLOB_BYTES = 256 * 1024;
    private static final int MAX_LINES = 16384;
    private static final int MAX_IGNORE_BYTES = 8192;
    private static final Pattern HEADER = Pattern.compile("([0-9a-f]{40}) ([0-9]+) ([0-9]+)(?: [0-9]+)?");
    private static final Pattern PREVIOUS = Pattern.compile("previous ([0-9a-f]{40}) (.+)");
    private final Repository repository;
    private final ObjectReader reader;
    private final RevWalk walk;
    private int remainingTreeBytes = 4 * 1024 * 1024;

    GitFileBlame(Repository repository, ObjectReader reader, RevWalk walk) {
        this.repository = repository;
        this.reader = reader;
        this.walk = walk;
    }

    FileBlame read(UUID id, ObjectId oid, BlameQuery query) throws IOException {
        var commit = GitCommitInspector.readCommit(reader, walk, oid);
        try {
            var entry = lookup(commit.getTree(), query.path())
                    .filter(Entry::regular).orElseThrow(() -> new RepositoryBrowsingException(Reason.NOT_A_BLOB, "File unavailable"));
            var blob = reader.open(entry.id(), Constants.OBJ_BLOB);
            if (blob.getSize() > MAX_BLOB_BYTES) return unavailable(id, query, BlameStatus.TOO_LARGE);
            byte[] bytes = blob.getCachedBytes(MAX_BLOB_BYTES);
            if (RawText.isBinary(bytes, bytes.length, true)) return unavailable(id, query, BlameStatus.BINARY);
            String text;
            try {
                text = decode(bytes);
            } catch (CharacterCodingException invalid) {
                return unavailable(id, query, BlameStatus.BINARY);
            }
            if (text.indexOf(0) >= 0) return unavailable(id, query, BlameStatus.BINARY);
            // Keep empty interior lines and lone CR. Strip CR only from an actual CRLF.
            String[] pieces = text.replace("\r\n", "\n").split("\n", -1);
            int total = pieces.length - (pieces[pieces.length - 1].isEmpty() ? 1 : 0);
            if (total > MAX_LINES) return unavailable(id, query, BlameStatus.TOO_LARGE);
            if (query.start() > Math.max(1, total)) throw new IllegalArgumentException("Line is outside the file");
            var ignored = query.mode() == BlameMode.REPOSITORY ? ignoreList(commit.getTree()) : Optional.of(List.<String>of());
            if (ignored.isEmpty()) return unavailable(id, query, BlameStatus.INVALID_IGNORE_FILE);
            if (total == 0) return new FileBlame(id, query, BlameStatus.TEXT, Optional.of(0), List.of());
            int last = Math.min(total, query.start() + FileBlame.PAGE_SIZE - 1);
            var output = NativeBlameProcess.attribute(repository.getDirectory().toPath().resolve("objects"),
                    reader, query, last, ignored.get());
            var rows = parse(output, pieces, query.start(), last);
            return new FileBlame(id, query, BlameStatus.TEXT, Optional.of(total), rows);
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                    "Required Git blame object could not be read", unavailable);
        } catch (WorkLimit | BoundedNativeGit.WorkLimit limit) {
            return unavailable(id, query, BlameStatus.WORK_LIMIT);
        }
    }

    private static FileBlame unavailable(UUID id, BlameQuery query, BlameStatus status) {
        return new FileBlame(id, query, status, Optional.empty(), List.of());
    }

    private record Entry(ObjectId id, FileMode mode) {
        boolean regular() { return mode == FileMode.REGULAR_FILE || mode == FileMode.EXECUTABLE_FILE; }
    }

    private Optional<Entry> lookup(ObjectId tree, String path) throws IOException {
        var parts = path.split("/", -1);
        if (parts.length > 32 || path.getBytes(StandardCharsets.UTF_8).length > 4096) throw new WorkLimit();
        for (int i = 0; i < parts.length; i++) {
            long size = reader.getObjectSize(tree, Constants.OBJ_TREE);
            if (size > 512 * 1024 || size > remainingTreeBytes) throw new WorkLimit();
            remainingTreeBytes -= (int) size;
            try (var entry = TreeWalk.forPath(reader, parts[i], tree)) {
                if (entry == null) return Optional.empty();
                if (i == parts.length - 1) return Optional.of(new Entry(entry.getObjectId(0), entry.getFileMode(0)));
                if (entry.getFileMode(0) != FileMode.TREE) return Optional.empty();
                tree = entry.getObjectId(0);
            }
        }
        return Optional.empty();
    }

    private Optional<List<String>> ignoreList(ObjectId tree) throws IOException {
        var config = lookup(tree, ".git-blame-ignore-revs");
        if (config.isEmpty()) return Optional.of(List.of());
        var entry = config.get();
        if (!entry.regular()) return Optional.empty();
        var blob = reader.open(entry.id(), Constants.OBJ_BLOB);
        if (blob.getSize() > MAX_IGNORE_BYTES) return Optional.empty();
        var revisions = new LinkedHashSet<String>();
        try {
            for (String line : decode(blob.getCachedBytes(MAX_IGNORE_BYTES)).split("\n")) {
                String revision = line.split("#", 2)[0].strip();
                if (revision.isEmpty()) continue;
                if (!revision.matches("[0-9a-f]{40}") || (!revisions.contains(revision) && revisions.size() == 64)) {
                    return Optional.empty();
                }
                if (revisions.add(revision) && reader.open(ObjectId.fromString(revision)).getType() != Constants.OBJ_COMMIT) {
                    return Optional.empty();
                }
            }
        } catch (CharacterCodingException | MissingObjectException invalid) {
            return Optional.empty();
        }
        return Optional.of(List.copyOf(revisions));
    }

    private static String decode(byte[] bytes) throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
    }

    private List<BlameLine> parse(NativeBlameProcess.Attribution output, String[] contents, int first, int last) throws IOException {
        var rows = new ArrayList<BlameLine>();
        var metadata = new HashMap<String, Optional<CommitMetadata>>();
        // Git quotes non-ASCII paths. Metadata and source bytes in porcelain never become display text.
        var records = Arrays.asList(new String(output.porcelain(), StandardCharsets.ISO_8859_1).split("\n")).iterator();
        while (records.hasNext()) {
            var header = HEADER.matcher(records.next());
            if (!header.matches() || rows.size() > last - first) throw malformed();
            String object = header.group(1);
            int source = Integer.parseInt(header.group(2));
            int number = Integer.parseInt(header.group(3));
            if (number != first + rows.size() || source < 1) throw malformed();
            String filename = null;
            Optional<PreviousFile> previous = Optional.empty();
            boolean complete = false;
            while (records.hasNext()) {
                String field = records.next();
                if (field.startsWith("\t")) { complete = true; break; }
                if (field.startsWith("filename ")) filename = gitPath(field.substring(9));
                if (field.startsWith("previous ")) {
                    var prior = PREVIOUS.matcher(field);
                    if (!prior.matches()) throw malformed();
                    previous = Optional.of(new PreviousFile(prior.group(1), gitPath(prior.group(2))));
                }
            }
            if (!complete || filename == null) throw malformed();
            if (!metadata.containsKey(object)) metadata.put(object,
                    GitCommitInspector.metadata(GitCommitInspector.readCommit(reader, walk, ObjectId.fromString(object))));
            char marker = output.markers().isEmpty() ? ' ' : output.markers().get(rows.size());
            rows.add(new BlameLine(number, contents[number - 1], object, filename, source, metadata.get(object),
                    previous, marker == '?', marker == '*'));
        }
        if (rows.size() != last - first + 1) throw malformed();
        return rows;
    }

    private static String gitPath(String quoted) throws IOException {
        String path = QuotedString.GIT_PATH.dequote(quoted);
        if (!QuotedString.GIT_PATH.quote(path).equals(quoted) && !path.equals(quoted)) throw malformed();
        LocalBareHostedRepositoryReadAdapter.validateGitPath(path, false);
        return path;
    }

    private static IOException malformed() { return new IOException("Incomplete Git blame response"); }
    static final class WorkLimit extends RuntimeException {}
}
