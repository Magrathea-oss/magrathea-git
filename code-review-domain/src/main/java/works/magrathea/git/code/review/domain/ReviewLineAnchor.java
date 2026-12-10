package works.magrathea.git.code.review.domain;

import java.nio.charset.StandardCharsets;

/** A changed line of an immutable comparison. Base is the merge base, target is the recorded target tip. */
public record ReviewLineAnchor(String target, String base, String head, String path, String side, int line) {
    public ReviewLineAnchor {
        if (!PullRequest.isRecordedCommit(target) || !PullRequest.isRecordedCommit(base) || !PullRequest.isRecordedCommit(head)) {
            throw new IllegalArgumentException("Inline comments require three recorded commits");
        }
        if (path == null || path.indexOf(0) >= 0 || path.getBytes(StandardCharsets.UTF_8).length > 4096) {
            throw new IllegalArgumentException("Invalid review path");
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) throw new IllegalArgumentException("Invalid review path");
        }
        if (line < 1 || !("LEFT".equals(side) || "RIGHT".equals(side))) throw new IllegalArgumentException("Invalid line coordinate");
    }
}
