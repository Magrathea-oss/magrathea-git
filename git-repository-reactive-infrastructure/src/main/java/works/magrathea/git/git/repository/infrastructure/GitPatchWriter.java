package works.magrathea.git.git.repository.infrastructure;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffEntry.ChangeType;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.patch.Patch;
import org.eclipse.jgit.util.QuotedString;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitPatch;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LineStatistics;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PatchStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PathOrigin;

/** Serializes admitted comparisons as Git diffs for commit inspection and revision comparison. */
final class GitPatchWriter {
    private GitPatchWriter() {}

    private static boolean complete(GitCommitInspector.TreeDelta delta, boolean textOnly) {
        return !delta.truncated() && delta.losslessPaths()
                && delta.changes().stream().allMatch(change -> downloadable(change, textOnly));
    }

    private static boolean downloadable(FileChange change, boolean textOnly) {
        return change.supportsPatchDownload()
                && (!textOnly || (change.status() != PatchStatus.BINARY && change.status() != PatchStatus.GITLINK));
    }

    static Optional<String> formatText(ObjectReader reader, GitCommitInspector.TreeDelta delta) throws IOException {
        return format(reader, delta, true);
    }

    static Optional<String> formatComparison(ObjectReader reader, GitCommitInspector.TreeDelta delta) throws IOException {
        return format(reader, delta, false);
    }

    static Optional<LineStatistics> summarizeTextLines(String completePatch) {
        if (completePatch.isEmpty()) return Optional.of(new LineStatistics(0, 0));
        var bytes = completePatch.getBytes(StandardCharsets.UTF_8);
        var patch = new Patch();
        patch.parse(bytes, 0, bytes.length);
        if (!patch.getErrors().isEmpty() || patch.getFiles().isEmpty()) return Optional.empty();
        int additions = 0;
        int deletions = 0;
        for (var file : patch.getFiles()) {
            for (var hunk : file.getHunks()) {
                additions += hunk.getOldImage().getLinesAdded();
                deletions += hunk.getOldImage().getLinesDeleted();
            }
        }
        return Optional.of(new LineStatistics(additions, deletions));
    }

    private static Optional<String> format(ObjectReader reader, GitCommitInspector.TreeDelta delta, boolean textOnly) throws IOException {
        if (!complete(delta, textOnly)) return Optional.empty();
        return write(reader, delta.changes(), file -> file, textOnly);
    }

    @FunctionalInterface
    interface DescribeChange<T> {
        FileChange describe(T entry) throws IOException;
    }

    static <T> Optional<String> formatComparison(ObjectReader reader, List<T> completeEntries, DescribeChange<T> describe) throws IOException {
        return write(reader, completeEntries, describe, false);
    }

    private static <T> Optional<String> write(ObjectReader reader, List<T> entries, DescribeChange<T> describe, boolean textOnly)
            throws IOException {
        var output = new ByteArrayOutputStream();
        try (var formatter = new DiffFormatter(output)) {
            formatter.setReader(reader, new Config());
            formatter.setAbbreviationLength(40);
            for (T entry : entries) {
                if (!append(reader, output, formatter, describe.describe(entry), textOnly)) return Optional.empty();
            }
            formatter.flush();
        }
        return Optional.of(output.toString(StandardCharsets.UTF_8));
    }

    private static boolean append(ObjectReader reader, ByteArrayOutputStream output, DiffFormatter formatter,
            FileChange change, boolean textOnly) throws IOException {
        if (!downloadable(change, textOnly)) return false;
        if (change.status() == PatchStatus.BINARY) {
            return GitBinaryPatch.append(reader, output, change, CommitPatch.MAX_BYTES);
        }
        if (changesEntryType(change)) {
            if (change.origin().isPresent()) return false;
            // Git applies a type replacement as a deletion and an addition in the index.
            var deletion = GitCommitInspector.describePatchPart(reader, new ChangedEntry(change, ChangeType.DELETE));
            if (!append(reader, output, formatter, deletion, textOnly)) return false;
            var addition = GitCommitInspector.describePatchPart(reader, new ChangedEntry(change, ChangeType.ADD));
            return append(reader, output, formatter, addition, textOnly);
        }
        if (change.status() == PatchStatus.RENAME_ONLY || (change.status() == PatchStatus.GITLINK
                && "RENAME".equals(change.change()) && change.oldObjectId().equals(change.newObjectId()))) {
            output.writeBytes(renameHeader(change.path(), change.origin().orElseThrow(), change.oldMode(), change.newMode())
                    .getBytes(StandardCharsets.UTF_8));
        } else {
            formatter.format(new ChangedEntry(change, ChangeType.valueOf(change.change())));
        }
        return output.size() <= CommitPatch.MAX_BYTES;
    }

    private static boolean changesEntryType(FileChange change) {
        return change.oldMode() != 0 && change.newMode() != 0
                && (change.oldMode() & FileMode.TYPE_MASK) != (change.newMode() & FileMode.TYPE_MASK);
    }

    static String renameHeader(String path, PathOrigin source, int oldMode, int newMode) {
        // Identical blobs need only rename metadata, even when JGit would emit a binary notice.
        var quote = QuotedString.GIT_PATH;
        String modes = oldMode == newMode ? "" : "old mode " + Integer.toOctalString(oldMode)
                + "\nnew mode " + Integer.toOctalString(newMode) + "\n";
        return "diff --git " + quote.quote("a/" + source.path()) + " " + quote.quote("b/" + path) + "\n"
                + modes + "similarity index " + source.similarity() + "%\n"
                + "rename from " + quote.quote(source.path()) + "\nrename to " + quote.quote(path) + "\n";
    }

    /** Feed the exact admitted entries to JGit without scanning an entire tree again. */
    private static final class ChangedEntry extends DiffEntry {
        ChangedEntry(FileChange file, ChangeType type) {
            oldMode = type == ChangeType.ADD ? FileMode.MISSING : FileMode.fromBits(file.oldMode());
            newMode = type == ChangeType.DELETE ? FileMode.MISSING : FileMode.fromBits(file.newMode());
            oldId = (oldMode == FileMode.MISSING ? ObjectId.zeroId() : ObjectId.fromString(file.oldObjectId())).abbreviate(40);
            newId = (newMode == FileMode.MISSING ? ObjectId.zeroId() : ObjectId.fromString(file.newObjectId())).abbreviate(40);
            oldPath = oldMode == FileMode.MISSING ? DEV_NULL : file.origin().map(PathOrigin::path).orElse(file.path());
            newPath = newMode == FileMode.MISSING ? DEV_NULL : file.path();
            changeType = type;
            score = file.origin().map(PathOrigin::similarity).orElse(0);
        }
    }
}
