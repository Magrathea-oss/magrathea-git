package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.diff.RawText;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.NumberedDiffHunk;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.NumberedDiffLine;

/** Captures the numbered lines from the same formatter that writes the unified Git diff. */
final class NumberedDiffFormatter extends DiffFormatter {
    private final List<NumberedDiffHunk> hunks = new ArrayList<>();
    private final List<NumberedDiffLine> lines = new ArrayList<>();
    private int remaining;
    private boolean capturing;
    private int oldStart;
    private int oldCount;
    private int newStart;
    private int newCount;
    private int nextNewLine;

    NumberedDiffFormatter(OutputStream output, int lineLimit) {
        super(output);
        remaining = lineLimit;
        capturing = lineLimit > 0;
    }

    @Override
    protected void writeHunkHeader(int beforeStart, int beforeEnd, int afterStart, int afterEnd, String function)
            throws IOException {
        super.writeHunkHeader(beforeStart, beforeEnd, afterStart, afterEnd, function);
        if (!capturing) return;
        finishHunk();
        oldCount = beforeEnd - beforeStart;
        newCount = afterEnd - afterStart;
        oldStart = oldCount == 0 ? beforeStart : beforeStart + 1;
        newStart = newCount == 0 ? afterStart : afterStart + 1;
        nextNewLine = afterStart + 1;
    }

    @Override
    protected void writeLine(char prefix, RawText text, int index) throws IOException {
        super.writeLine(prefix, text, index);
        if (!capturing) return;
        if (remaining == 0) {
            capturing = false;
            lines.clear();
            hunks.clear();
            return;
        }
        remaining--;
        var source = text.getString(index);
        boolean noNewline = index == text.size() - 1 && text.isMissingNewlineAtEnd();
        lines.add(switch (prefix) {
            case ' ' -> new NumberedDiffLine(index + 1, nextNewLine++, source, noNewline);
            case '-' -> new NumberedDiffLine(index + 1, null, source, noNewline);
            case '+' -> new NumberedDiffLine(null, nextNewLine++, source, noNewline);
            default -> throw new IllegalStateException("Unexpected Git diff line");
        });
    }

    List<NumberedDiffHunk> numberedHunks() {
        finishHunk();
        return List.copyOf(hunks);
    }

    private void finishHunk() {
        if (!lines.isEmpty()) {
            hunks.add(new NumberedDiffHunk(oldStart, oldCount, newStart, newCount, lines));
            lines.clear();
        }
    }
}
