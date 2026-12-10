package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import org.eclipse.jgit.diff.DiffAlgorithm;
import org.eclipse.jgit.diff.RawText;
import org.eclipse.jgit.diff.RawTextComparator;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevWalk;
import works.magrathea.git.git.repository.application.HostedCommitComparison.LineMapping;
import works.magrathea.git.git.repository.application.HostedCommitComparison.LineMapping.NoMatch;

/** Maps one unchanged line between verified sides of two comparisons. */
final class GitChangedLineMapping {
    private static final int MAX_LINES = 4096;
    private static final RawTextComparator EXACT = RawTextComparator.DEFAULT;

    private GitChangedLineMapping() {}

    static LineMapping map(ObjectReader reader, RevWalk walk, ObjectId originalCommit, ObjectId currentCommit,
            ObjectId originalBlob, ObjectId currentBlob, int line) throws IOException {
        var original = read(reader, originalBlob);
        if (original == null || line <= 0 || line > original.size()) return NoMatch.UNAVAILABLE;
        if (originalBlob.equals(currentBlob)) return new LineMapping.Match(line);
        var current = read(reader, currentBlob);
        if (current == null || !GitRevisionComparison.establishesAncestry(reader, walk, originalCommit, currentCommit)) {
            return NoMatch.UNAVAILABLE;
        }

        int index = line - 1;
        int first = matchingLines(original, index, original);
        int second = matchingLines(original, index, current);
        if (second == 0) return NoMatch.OUTDATED;
        if (first != 1 || second != 1) return NoMatch.AMBIGUOUS;

        var edits = DiffAlgorithm.getAlgorithm(DiffAlgorithm.SupportedAlgorithm.HISTOGRAM).diff(EXACT, original, current);
        int shift = 0;
        for (var edit : edits) {
            if (index < edit.getBeginA()) break;
            if (index < edit.getEndA()) return NoMatch.OUTDATED;
            shift = edit.getEndB() - edit.getEndA();
        }
        int mapped = index + shift;
        return mapped >= 0 && mapped < current.size() && EXACT.equals(original, index, current, mapped)
                ? new LineMapping.Match(mapped + 1) : NoMatch.OUTDATED;
    }

    private static RawText read(ObjectReader reader, ObjectId id) throws IOException {
        var blob = reader.open(id, Constants.OBJ_BLOB);
        if (blob.getSize() > GitCommitInspector.MAX_BLOB_BYTES) return null;
        var bytes = blob.getBytes(GitCommitInspector.MAX_BLOB_BYTES);
        if (RawText.isBinary(bytes)) return null;
        var text = new RawText(bytes);
        return text.size() > MAX_LINES ? null : text;
    }

    private static int matchingLines(RawText original, int line, RawText candidate) {
        int matches = 0;
        for (int index = 0; index < candidate.size(); index++) {
            if (EXACT.equals(original, line, candidate, index) && ++matches == 2) break;
        }
        return matches;
    }
}
