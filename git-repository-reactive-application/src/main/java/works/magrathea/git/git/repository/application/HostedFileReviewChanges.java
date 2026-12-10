package works.magrathea.git.git.repository.application;

import java.util.UUID;

/** Bounded Git evidence for callers already holding repository read admission on a storage worker. */
public interface HostedFileReviewChanges {
    void requireFileAndBranch(UUID repository, String commit, String path, String branch);
    PathChange recordedPathChange(UUID repository, String target, String source, String path);

    enum PathChange { CHANGED, UNCHANGED, UNAVAILABLE }
}
