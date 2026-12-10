package works.magrathea.git.bootstrap;

import java.util.Optional;
import java.util.UUID;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.ReviewFiles;
import works.magrathea.git.code.review.application.ReviewFiles.Assessment;
import works.magrathea.git.code.review.application.ReviewFiles.MatchStatus;
import works.magrathea.git.code.review.application.ReviewFiles.PathMatch;
import works.magrathea.git.git.repository.application.HostedCommitComparison;
import works.magrathea.git.git.repository.application.HostedCommitComparison.ComparisonSide;
import works.magrathea.git.git.repository.application.HostedCommitComparison.LineMapping;
import works.magrathea.git.git.repository.application.HostedCommitComparison.PathMapping;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonMethod;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PatchStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparison;

/** Translates comparable Git patch sides to a Code Review position. */
final class HostedReviewLineMapping {
    private final HostedCommitComparison git;

    HostedReviewLineMapping(HostedCommitComparison git) { this.git = git; }

    Assessment assess(UUID repository, ReviewFiles.Position recorded, ReviewEvidence.Revision current) {
        try {
            var opening = containing(repository, recorded.target(), recorded.head(), recorded.path());
            var openingDiff = HostedReviewDiff.project(opening);
            if (!openingDiff.containsLine(recorded)) return Assessment.unmatched(MatchStatus.UNAVAILABLE);
            if (recorded.target().equals(current.target()) && recorded.head().equals(current.source())) {
                return visiblePosition(repository, recorded, PathMatch.SAME_PATH);
            }
            return assessAgainst(repository, recorded, opening, current);
        } catch (RepositoryBrowsingException unavailable) {
            return Assessment.unmatched(MatchStatus.UNAVAILABLE);
        }
    }

    private Assessment assessAgainst(UUID repository, ReviewFiles.Position recorded,
            RevisionComparison opening, ReviewEvidence.Revision revision) {
        var oldFile = exactFile(opening, recorded.path());
        boolean left = "LEFT".equals(recorded.side());
        if (!regular(mode(oldFile, left))) return Assessment.unmatched(MatchStatus.UNAVAILABLE);
        var live = findChange(repository, revision, recorded.path());
        if (live.isPresent() && mode(live.get().file(), left) != 0) {
            return assessLine(repository, recorded, oldFile, live.get(), left, PathMatch.SAME_PATH);
        }
        var mapping = git.findRenamedPath(repository, left ? recorded.base() : recorded.head(), revision.target(), revision.source(),
                left ? ComparisonSide.MERGE_BASE : ComparisonSide.SOURCE, recorded.path());
        return switch (mapping) {
            case PathMapping.NoRename reason -> Assessment.unmatched(switch (reason) {
                case ABSENT -> MatchStatus.OUTDATED;
                case AMBIGUOUS -> MatchStatus.AMBIGUOUS_PATH;
                case UNAVAILABLE -> MatchStatus.UNAVAILABLE;
            });
            case PathMapping.Rename rename -> {
                if (!recorded.path().equals(rename.original()) || recorded.path().equals(rename.destination())) {
                    throw new IllegalStateException("Unexpected hosted rename");
                }
                yield findChange(repository, revision, rename.destination())
                        .map(change -> assessLine(repository, recorded, oldFile, change, left, PathMatch.RENAMED))
                        .orElseGet(() -> Assessment.unmatched(MatchStatus.OUTDATED));
            }
        };
    }

    private Optional<LocatedFile> findChange(UUID repository, ReviewEvidence.Revision revision, String path) {
        try {
            var comparison = containing(repository, revision.target(), revision.source(), path);
            return Optional.of(new LocatedFile(comparison, exactFile(comparison, path)));
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == RepositoryBrowsingException.Reason.COMPARISON_PATH_UNCHANGED) {
                return Optional.empty();
            }
            throw failure;
        }
    }

    private Assessment assessLine(UUID repository, ReviewFiles.Position recorded, FileChange oldFile,
            LocatedFile located, boolean left, PathMatch pathMatch) {
        var newFile = located.file();
        var current = located.comparison();
        if (newFile.status() == PatchStatus.MODE_ONLY) return Assessment.unmatched(MatchStatus.OUTDATED);
        if (newFile.status() != PatchStatus.TEXT || current.diffBase().isEmpty()) return Assessment.unmatched(MatchStatus.UNAVAILABLE);
        int newMode = mode(newFile, left);
        if (newMode == 0) return Assessment.unmatched(MatchStatus.OUTDATED);
        if (!regular(newMode)) return Assessment.unmatched(MatchStatus.UNAVAILABLE);

        String base = current.diffBase().orElseThrow();
        var inspected = git.mapLine(repository, left ? recorded.base() : recorded.head(), left ? base : current.head(),
                left ? oldFile.oldObjectId() : oldFile.newObjectId(), left ? newFile.oldObjectId() : newFile.newObjectId(),
                recorded.line());
        return switch (inspected) {
            case LineMapping.NoMatch reason -> Assessment.unmatched(switch (reason) {
                case AMBIGUOUS -> MatchStatus.AMBIGUOUS;
                case OUTDATED -> MatchStatus.OUTDATED;
                case UNAVAILABLE -> MatchStatus.UNAVAILABLE;
            });
            case LineMapping.Match match -> assessPosition(repository, current, recorded, base, newFile.path(), match.line(), pathMatch);
        };
    }

    private Assessment assessPosition(UUID repository, RevisionComparison current, ReviewFiles.Position recorded, String base,
            String path, int number, PathMatch pathMatch) {
        var position = new ReviewFiles.Position(current.base(), base, current.head(), path, recorded.side(), number);
        var diff = HostedReviewDiff.project(current);
        return diff.containsLine(position) ? visiblePosition(repository, position, pathMatch)
                : Assessment.unmatched(diff.truncated() ? MatchStatus.UNAVAILABLE : MatchStatus.OUTDATED);
    }

    private Assessment visiblePosition(UUID repository, ReviewFiles.Position position, PathMatch pathMatch) {
        boolean left = "LEFT".equals(position.side());
        var visible = git.locateBrowsableChange(repository, position.base(), position.head(),
                left ? ComparisonSide.MERGE_BASE : ComparisonSide.SOURCE, position.path());
        var status = HostedReviewDiff.changedLineStatus(visible.file(), left, position.line());
        return status == MatchStatus.MATCHED
                ? Assessment.matched(position, new ReviewFiles.FilePage(visible.page().number()), pathMatch)
                : Assessment.unmatched(status);
    }

    private RevisionComparison containing(UUID repository, String target, String head, String path) {
        var result = git.compareContaining(repository, target, head, ComparisonMethod.MERGE_BASE, path);
        if (!repository.equals(result.repositoryId()) || !target.equals(result.base()) || !head.equals(result.head())) {
            throw new IllegalStateException("Unexpected hosted file comparison");
        }
        return result;
    }

    private static FileChange exactFile(RevisionComparison comparison, String path) {
        return comparison.changes().stream().filter(file -> file.exactPath() && path.equals(file.path())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Comparison omitted its selected file"));
    }

    private static boolean regular(int mode) { return mode == 0100644 || mode == 0100755; }
    private static int mode(FileChange file, boolean left) { return left ? file.oldMode() : file.newMode(); }
    private record LocatedFile(RevisionComparison comparison, FileChange file) {}
}
