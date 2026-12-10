package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BlameQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitTraversal;

/** Runs only fixed, read-only attribution against an already admitted object directory. */
final class NativeBlameProcess {
    private static final Pattern COMMIT_UNREADABLE = Pattern.compile("error: Could not read ([0-9a-f]{40})");
    private static final Pattern TREE_UNREADABLE = Pattern.compile("fatal: unable to read tree \\(([0-9a-f]{40})\\)");
    private static final Pattern BLOB_UNREADABLE = Pattern.compile("fatal: [Cc]annot read blob ([0-9a-f]{40}) for path .+");

    private NativeBlameProcess() {}

    record Attribution(byte[] porcelain, List<Character> markers) {}

    static Attribution attribute(Path objects, ObjectReader reader, BlameQuery query, int last, List<String> ignored)
            throws IOException {
        Path scratch = Files.createTempDirectory("magrathea-file-blame-");
        try {
            Path output = scratch.resolve("porcelain");
            Path bare = scratch.resolve("index.git");
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()));
            var args = new ArrayList<>(List.of("--git-dir=" + bare, "--no-replace-objects", "--literal-pathspecs",
                    "-c", "core.quotePath=true", "-c", "blame.markIgnoredLines=true", "-c", "blame.markUnblamableLines=true",
                    "blame", "--no-progress", "--no-textconv", "-L", query.start() + "," + last));
            if (query.traversal() == CommitTraversal.FIRST_PARENT) args.add("--first-parent");
            if (query.ignoreWhitespace()) args.add("-w");
            if (query.traceMovement()) args.addAll(List.of("-M", "-C", "-C", "-C"));
            for (String revision : ignored) args.addAll(List.of("--ignore-rev", revision));
            args.addAll(List.of(query.commitId(), "--", query.path()));
            int formatIndex = args.indexOf("blame") + 1;
            args.add(formatIndex, "--line-porcelain");
            runVerified(scratch, output, objects, args, reader);
            var porcelain = Files.readAllBytes(output);
            if (ignored.isEmpty()) return new Attribution(porcelain, List.of());

            // Older supported Git versions expose attribution markers only in the annotated format.
            args.set(formatIndex, "--root");
            args.addAll(formatIndex, List.of("-l", "-s"));
            runVerified(scratch, output, objects, args, reader);
            var markers = new ArrayList<Character>();
            for (String line : Files.readString(output, StandardCharsets.ISO_8859_1).split("\n")) {
                if (line.isEmpty() || "?*0123456789abcdef".indexOf(line.charAt(0)) < 0) {
                    throw new IOException("Invalid Git attribution marker");
                }
                markers.add(line.charAt(0));
            }
            if (markers.size() != last - query.start() + 1) throw new IOException("Incomplete Git attribution markers");
            return new Attribution(porcelain, List.copyOf(markers));
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static void runVerified(Path scratch, Path output, Path objects, List<String> args, ObjectReader reader)
            throws IOException {
        Path diagnostics = scratch.resolve("blame.stderr");
        try {
            BoundedNativeGit.run(scratch, output, objects, args, diagnostics);
        } catch (BoundedNativeGit.CommandFailure failure) {
            try {
                BoundedNativeGit.readDiagnostics(diagnostics, line -> verifyObjectDiagnostic(reader, line));
            } catch (IOException verificationFailure) {
                failure.addSuppressed(verificationFailure);
            }
            throw failure;
        }
        BoundedNativeGit.readDiagnostics(diagnostics, line -> verifyObjectDiagnostic(reader, line));
    }

    private static void verifyObjectDiagnostic(ObjectReader reader, String line) throws IOException {
        var commit = COMMIT_UNREADABLE.matcher(line);
        var tree = TREE_UNREADABLE.matcher(line);
        var blob = BLOB_UNREADABLE.matcher(line);
        if (commit.matches()) {
            verifyRead(reader, commit.group(1), Constants.OBJ_COMMIT);
        } else if (tree.matches()) {
            verifyRead(reader, tree.group(1), Constants.OBJ_TREE);
        } else if (blob.matches()) {
            verifyRead(reader, blob.group(1), Constants.OBJ_BLOB);
        }
    }

    private static void verifyRead(ObjectReader reader, String text, int type) throws IOException {
        try {
            reader.getObjectSize(ObjectId.fromString(text), type);
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                    "Required Git blame history could not be read", unavailable);
        }
        // Git can finish attribution despite a failed history read. Discard it even if the object is now readable.
        throw new IOException("Native Git reported incomplete attribution");
    }

}
