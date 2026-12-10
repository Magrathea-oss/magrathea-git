package works.magrathea.git.bootstrap;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import works.magrathea.git.code.review.application.ReviewEvidence;
import works.magrathea.git.code.review.application.ReviewFiles;
import works.magrathea.git.code.review.application.ReviewFiles.MatchStatus;
import works.magrathea.git.git.repository.application.HostedCommitComparison;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonGraphStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonMethod;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonFilePage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PatchStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparison;

/** Translates the bounded hosted merge-base patch into numbered review lines. */
final class HostedReviewDiff implements ReviewFiles.Source {
    private static final Pattern HUNK = Pattern.compile("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*$");
    private static final int MAX_LINES = 4096;
    private final HostedCommitComparison git;
    private final HostedReviewLineMapping mapping;

    HostedReviewDiff(HostedCommitComparison git) {
        this.git = git;
        this.mapping = new HostedReviewLineMapping(git);
    }

    @Override
    public ReviewFiles.Diff compare(UUID repository, String target, String head, ReviewFiles.FilePage filePage) {
        var requested = new ComparisonFilePage(filePage.number());
        return read(() -> git.compareCommits(repository, target, head, ComparisonMethod.MERGE_BASE, requested), requested);
    }

    @Override
    public ReviewFiles.RecordedPatch completePatch(UUID repository, String target, String head) {
        try {
            var snapshot = git.compareWithCompletePatch(repository, target, head, ComparisonMethod.MERGE_BASE);
            if (!repository.equals(snapshot.repositoryId()) || !target.equals(snapshot.base()) || !head.equals(snapshot.head())
                    || snapshot.method() != ComparisonMethod.MERGE_BASE || !snapshot.diffBase().equals(snapshot.mergeBase())) {
                throw new IllegalStateException("Unexpected review patch comparison");
            }
            if (snapshot.graphStatus() != ComparisonGraphStatus.COMPLETE || snapshot.diffBase().isEmpty()) {
                throw new ReviewFiles.PatchUnavailable();
            }
            var text = snapshot.downloadPatch().orElseThrow(ReviewFiles.PatchUnavailable::new);
            var totals = snapshot.patchLineStats().map(stats -> new ReviewFiles.LineTotals(stats.additions(), stats.deletions()));
            return new ReviewFiles.RecordedPatch(snapshot.repositoryId(), snapshot.base(), snapshot.diffBase().orElseThrow(),
                    snapshot.head(), text, totals);
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE) throw new ReviewFiles.StorageUnavailable();
            throw new ReviewFiles.PatchUnavailable();
        }
    }

    @Override
    public ReviewFiles.Diff compareContaining(UUID repository, String target, String head, String path) {
        return read(() -> git.compareContaining(repository, target, head, ComparisonMethod.MERGE_BASE, path), null);
    }

    @Override
    public ReviewFiles.Assessment assessCurrent(UUID repository, ReviewFiles.Position recorded, ReviewEvidence.Revision current) {
        return mapping.assess(repository, recorded, current);
    }

    private static ReviewFiles.Diff read(Supplier<RevisionComparison> compare, ComparisonFilePage requested) {
        try {
            var snapshot = compare.get();
            if (requested != null && !requested.equals(snapshot.files().page())) throw new IllegalStateException("Unexpected file page");
            return project(snapshot);
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == RepositoryBrowsingException.Reason.STORAGE_UNAVAILABLE) throw new ReviewFiles.StorageUnavailable();
            if (failure.reason() == RepositoryBrowsingException.Reason.COMPARISON_FILE_PAGE_UNAVAILABLE
                    || failure.reason() == RepositoryBrowsingException.Reason.COMPARISON_PATH_UNCHANGED) throw new ReviewFiles.WindowUnavailable();
            throw new ReviewFiles.Unavailable();
        }
    }

    static ReviewFiles.Diff project(RevisionComparison snapshot) {
        if (snapshot.method() != ComparisonMethod.MERGE_BASE || !snapshot.diffBase().equals(snapshot.mergeBase())) {
            throw new IllegalStateException("Unexpected comparison mode");
        }
        var files = new ArrayList<ReviewFiles.File>();
        int remaining = MAX_LINES;
        var observed = snapshot.files();
        var location = observed.page();
        boolean hasNextFiles = observed.next().isPresent();
        boolean truncated = location.equals(ComparisonFilePage.FIRST) ? snapshot.truncated()
                : !hasNextFiles && (observed.traversalLimited() || observed.observed() > location.offset() + observed.changes().size());
        for (var file : snapshot.changes()) {
            String status = file.exactPath() ? file.status().name() : "UNADDRESSABLE_PATH";
            List<ReviewFiles.Line> lines = List.of();
            if (file.exactPath() && file.status() == PatchStatus.TEXT) {
                var parsed = lines(file.patch(), remaining);
                lines = parsed.lines();
                truncated |= parsed.truncated();
                remaining -= lines.size();
            }
            var before = file.exactPath() ? version(file.oldMode(), file.origin().map(origin -> origin.path()).orElse(file.path())) : null;
            var after = file.exactPath() ? version(file.newMode(), file.path()) : null;
            files.add(new ReviewFiles.File(file.path(), file.change(), status, lines, before, after));
        }
        return new ReviewFiles.Diff(snapshot.repositoryId(), snapshot.base(), snapshot.diffBase().orElse(null),
                snapshot.head(), snapshot.graphStatus().name(), new ReviewFiles.FilePage(location.number()), hasNextFiles, truncated, files);
    }

    private static ReviewFiles.FileVersion version(int mode, String path) {
        var kind = switch (mode) {
            case 0100644, 0100755 -> ReviewFiles.EntryKind.FILE;
            case 0120000 -> ReviewFiles.EntryKind.SYMLINK;
            case 0160000 -> ReviewFiles.EntryKind.SUBMODULE;
            default -> null;
        };
        return kind != null && FileSearchQuery.openablePath(path) ? new ReviewFiles.FileVersion(path, kind) : null;
    }

    private record Parsed(List<ReviewFiles.Line> lines, boolean truncated) {}

    static MatchStatus changedLineStatus(FileChange file, boolean left, int number) {
        if (!file.exactPath()) return MatchStatus.UNAVAILABLE;
        if (file.status() == PatchStatus.RENAME_ONLY || file.status() == PatchStatus.MODE_ONLY) return MatchStatus.OUTDATED;
        if (file.status() != PatchStatus.TEXT) return MatchStatus.UNAVAILABLE;
        var parsed = lines(file.patch(), MAX_LINES);
        String expected = left ? "REMOVE" : "ADD";
        if (parsed.lines().stream().anyMatch(line -> expected.equals(line.kind())
                && Objects.equals(left ? line.oldLine() : line.newLine(), number))) return MatchStatus.MATCHED;
        return parsed.truncated() ? MatchStatus.UNAVAILABLE : MatchStatus.OUTDATED;
    }

    private static Parsed lines(String patch, int limit) {
        var result = new ArrayList<ReviewFiles.Line>();
        int old = 0, next = 0, offset = 0;
        // Git uses LF to delimit patch records. CR may be part of the actual source line.
        while (offset < patch.length()) {
            if (result.size() == limit) return new Parsed(result, true);
            int end = patch.indexOf('\n', offset);
            String row = patch.substring(offset, end < 0 ? patch.length() : end);
            offset = end < 0 ? patch.length() : end + 1;
            if (row.startsWith("@@")) {
                var match = HUNK.matcher(row);
                if (!match.matches()) throw new IllegalStateException("Malformed hosted hunk");
                old = Integer.parseInt(match.group(1)); next = Integer.parseInt(match.group(2));
                result.add(new ReviewFiles.Line("HUNK", null, null, row));
            } else {
                var line = switch (row.charAt(0)) {
                    case '-' -> new ReviewFiles.Line("REMOVE", old++, null, row.substring(1));
                    case '+' -> new ReviewFiles.Line("ADD", null, next++, row.substring(1));
                    case ' ' -> new ReviewFiles.Line("CONTEXT", old++, next++, row.substring(1));
                    case '\\' -> new ReviewFiles.Line("NOTE", null, null, row);
                    default -> throw new IllegalStateException("Malformed hosted patch line");
                };
                result.add(line);
            }
        }
        return new Parsed(result, false);
    }
}
