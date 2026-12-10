package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.List;
import org.eclipse.jgit.diff.DiffConfig;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffEntry.ChangeType;
import org.eclipse.jgit.diff.RenameDetector;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectReader;
import works.magrathea.git.git.repository.application.HostedCommitComparison.PathMapping;
import works.magrathea.git.git.repository.application.HostedCommitComparison.PathMapping.NoRename;

/** Configures JGit similarity matching for bounded Git repository reads. */
final class GitRenameDetection {
    private GitRenameDetection() {}

    static RenameDetector detector(ObjectReader reader, int maximumEntries) {
        var detector = new RenameDetector(reader, new Config().get(DiffConfig.KEY));
        detector.setRenameLimit(maximumEntries);
        detector.setRenameScore(60);
        detector.setBigFileThreshold(64 * 1024);
        detector.setSkipContentRenamesForBinaryFiles(true);
        return detector;
    }

    /** Compare every admitted alternative before accepting one bidirectionally unique correspondence. */
    static PathMapping uniqueSuccessor(ObjectReader reader, List<DiffEntry> entries, String path) throws IOException {
        var removals = entries.stream()
                .filter(entry -> entry.getChangeType() == ChangeType.DELETE && regular(entry.getOldMode())).toList();
        var original = removals.stream().filter(entry -> path.equals(entry.getOldPath())).findFirst();
        if (original.isEmpty()) return NoRename.ABSENT;
        var source = original.get();
        DiffEntry destination = null;
        boolean unavailable = false;
        for (var candidate : entries) {
            if (candidate.getChangeType() != ChangeType.ADD || !regular(candidate.getNewMode())) continue;
            if (!readablePair(reader, source, candidate)) {
                unavailable = true;
            } else if (renamePair(reader, source, candidate)) {
                if (destination != null) return NoRename.AMBIGUOUS;
                destination = candidate;
            }
        }
        if (unavailable) return NoRename.UNAVAILABLE;
        if (destination == null) return NoRename.ABSENT;

        for (var candidate : removals) {
            if (candidate == source) continue;
            if (!readablePair(reader, candidate, destination)) return NoRename.UNAVAILABLE;
            if (renamePair(reader, candidate, destination)) return NoRename.AMBIGUOUS;
        }
        return new PathMapping.Rename(source.getOldPath(), destination.getNewPath());
    }

    private static boolean readablePair(ObjectReader reader, DiffEntry source, DiffEntry destination) throws IOException {
        return reader.getObjectSize(source.getOldId().toObjectId(), Constants.OBJ_BLOB) <= GitCommitInspector.MAX_BLOB_BYTES
                && reader.getObjectSize(destination.getNewId().toObjectId(), Constants.OBJ_BLOB) <= GitCommitInspector.MAX_BLOB_BYTES;
    }

    private static boolean regular(FileMode mode) {
        return mode.equals(FileMode.REGULAR_FILE) || mode.equals(FileMode.EXECUTABLE_FILE);
    }

    private static boolean renamePair(ObjectReader reader, DiffEntry source, DiffEntry destination) throws IOException {
        var detector = detector(reader, 2);
        detector.addAll(List.of(copyForDetection(source), copyForDetection(destination)));
        return detector.compute().stream().anyMatch(entry -> entry.getChangeType() == ChangeType.RENAME);
    }

    static DiffEntry copyForDetection(DiffEntry source) { return new DetectionEntry(source); }

    private static final class DetectionEntry extends DiffEntry {
        DetectionEntry(DiffEntry source) {
            oldMode = source.getOldMode();
            newMode = source.getNewMode();
            oldId = source.getOldId();
            newId = source.getNewId();
            oldPath = source.getOldPath();
            newPath = source.getNewPath();
            changeType = source.getChangeType();
        }
    }
}
