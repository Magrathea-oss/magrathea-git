package works.magrathea.git.code.review.application;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import reactor.core.publisher.Mono;
import works.magrathea.git.code.review.domain.PullRequest;
import works.magrathea.git.code.review.domain.ReviewLineAnchor;

/** Read a captured file window and its inline comments under the current review view grant. */
public interface ReviewFiles {
    Mono<Page> read(UUID repository, String review, String actor, FilePage filePage, long after);
    Mono<RecordedPatch> readCompletePatch(UUID repository, String review, String actor);

    default Mono<String> downloadPatch(UUID repository, String review, String actor) {
        return readCompletePatch(repository, review, actor).map(RecordedPatch::text);
    }

    default Mono<PatchSummary> patchSummary(UUID repository, String review, String actor) {
        return readCompletePatch(repository, review, actor).map(patch -> new PatchSummary(patch.repositoryId(),
                review, patch.target(), patch.base(), patch.head(), patch.totals().orElseThrow(PatchUnavailable::new)));
    }

    Mono<Located> locate(ReviewThreads.Scope scope);
    Mono<CurrentLocation> locateCurrent(ReviewThreads.Scope scope);

    /** Position in one recorded comparison. Each page retains the exact review commits. */
    record FilePage(int number) {
        public static final int MAX_NUMBER = 128;
        public static final FilePage FIRST = new FilePage(1);

        public FilePage {
            if (number < 1 || number > MAX_NUMBER) throw new IllegalArgumentException("Review file page is outside the supported range");
        }

        public static FilePage parse(String value) {
            if (!value.matches("[1-9][0-9]{0,2}")) throw new IllegalArgumentException("Expected a canonical review file page number");
            return new FilePage(Integer.parseInt(value));
        }
    }

    interface Source {
        Diff compare(UUID repository, String target, String head, FilePage filePage);
        RecordedPatch completePatch(UUID repository, String target, String head);
        Diff compareContaining(UUID repository, String target, String head, String path);
        Assessment assessCurrent(UUID repository, Position recorded, ReviewEvidence.Revision current);

        default Diff compare(UUID repository, String target, String head) {
            return compare(repository, target, head, FilePage.FIRST);
        }

        default Diff forReview(PullRequest review, FilePage filePage) {
            if (!PullRequest.isRecordedCommit(review.sourceTip()) || !PullRequest.isRecordedCommit(review.targetTip())) {
                throw new Unavailable();
            }
            var repository = UUID.fromString(review.repositoryId());
            var result = compare(repository, review.targetTip(), review.sourceTip(), filePage);
            if (!repository.equals(result.repositoryId()) || !review.sourceTip().equals(result.head())
                    || !review.targetTip().equals(result.target()) || !filePage.equals(result.filePage())) {
                throw new IllegalStateException("Unexpected review comparison");
            }
            return result;
        }

        default RecordedPatch patchForReview(PullRequest review) {
            if (!PullRequest.isRecordedCommit(review.sourceTip()) || !PullRequest.isRecordedCommit(review.targetTip())) {
                throw new PatchUnavailable();
            }
            var repository = UUID.fromString(review.repositoryId());
            var patch = completePatch(repository, review.targetTip(), review.sourceTip());
            if (!repository.equals(patch.repositoryId()) || !review.targetTip().equals(patch.target())
                    || !review.sourceTip().equals(patch.head())) {
                throw new IllegalStateException("Unexpected recorded review patch");
            }
            return patch;
        }

        default Diff forComment(PullRequest review, ReviewConversationPort.Comment comment) {
            var anchor = recordedPosition(review, comment);
            var repository = UUID.fromString(review.repositoryId());
            var diff = compareContaining(repository, anchor.target(), anchor.head(), anchor.path());
            if (!repository.equals(diff.repositoryId())) throw new IllegalStateException("Unexpected review comparison");
            diff.requireLine(anchor.toAnchor());
            return diff;
        }

        default CurrentLocation currentForComment(ReviewThreads.Scope scope, PullRequest review,
                ReviewConversationPort.Comment comment, ReviewEvidence.CurrentBranches branches) {
            if (!scope.repository().toString().equals(review.repositoryId()) || !scope.review().equals(review.id().toString())
                    || scope.root() != comment.id()) {
                throw new IllegalStateException("Unexpected stored review comment");
            }
            var recorded = recordedPosition(review, comment);
            var current = branches.forReview(review);
            var assessment = current == null ? Assessment.unmatched(MatchStatus.UNAVAILABLE)
                    : assessCurrent(scope.repository(), recorded, current);
            var position = assessment.position();
            if (position != null && (!position.head().equals(current.source()) || !position.target().equals(current.target())
                    || !position.side().equals(recorded.side())
                    || (assessment.pathMatch() == PathMatch.SAME_PATH) != position.path().equals(recorded.path()))) {
                throw new IllegalStateException("Unexpected current review position");
            }
            return new CurrentLocation(scope.repository(), scope.review(), comment.id(), assessment);
        }

        private static Position recordedPosition(PullRequest review, ReviewConversationPort.Comment comment) {
            var anchor = comment.position();
            if (anchor == null || !review.sourceTip().equals(anchor.head()) || !review.targetTip().equals(anchor.target())) {
                throw new InvalidLine();
            }
            return anchor;
        }
    }

    /** Complete, request-scoped Git patch for the recorded target and source. */
    record RecordedPatch(UUID repositoryId, String target, String base, String head, String text, Optional<LineTotals> totals) {
        public RecordedPatch {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(totals, "totals");
            if (!PullRequest.isRecordedCommit(target) || !PullRequest.isRecordedCommit(base) || !PullRequest.isRecordedCommit(head)) {
                throw new IllegalArgumentException("A recorded patch requires an exact commit pair and merge base");
            }
        }
    }

    record LineTotals(int additions, int deletions) {
        public LineTotals {
            if (additions < 0 || deletions < 0) throw new IllegalArgumentException("Patch line totals must be non-negative");
        }
    }

    record PatchSummary(UUID repositoryId, String reviewId, String target, String base, String head, LineTotals totals) {}

    /** Position exchanged by readers and writers of the recorded diff. */
    record Position(String target, String base, String head, String path, String side, int line) {
        ReviewLineAnchor toAnchor() {
            return new ReviewLineAnchor(target, base, head, path, side, line);
        }

        static Position of(ReviewLineAnchor anchor) {
            return new Position(anchor.target(), anchor.base(), anchor.head(), anchor.path(), anchor.side(), anchor.line());
        }
    }

    record Line(String kind, Integer oldLine, Integer newLine, String text) {
        boolean matches(ReviewLineAnchor anchor) {
            return "LEFT".equals(anchor.side()) ? "REMOVE".equals(kind) && Objects.equals(oldLine, anchor.line())
                    : "ADD".equals(kind) && Objects.equals(newLine, anchor.line());
        }
    }
    enum EntryKind { FILE, SYMLINK, SUBMODULE }

    /** An addressable entry on one side of the enclosing recorded comparison. */
    record FileVersion(String path, EntryKind kind) {
        public FileVersion {
            Objects.requireNonNull(path);
            Objects.requireNonNull(kind);
            if (path.isBlank()) throw new IllegalArgumentException("A recorded entry needs a path");
        }
    }

    record File(String path, String change, String status, List<Line> lines, FileVersion before, FileVersion after) {
        public File {
            lines = List.copyOf(lines);
            if ((before != null && change.equals("ADD")) || (after != null && change.equals("DELETE"))
                    || (before != null && !path.equals(before.path()) && !change.equals("RENAME") && !change.equals("COPY"))
                    || (after != null && !path.equals(after.path()))) {
                throw new IllegalArgumentException("Recorded file versions do not match the change");
            }
        }
    }
    record Diff(UUID repositoryId, String target, String base, String head, String graphStatus,
            FilePage filePage, boolean hasNextFiles, boolean truncated, List<File> files) {
        public Diff {
            Objects.requireNonNull(filePage);
            files = List.copyOf(files);
            if (files.size() > 32 || hasNextFiles && (files.size() != 32 || filePage.number() == FilePage.MAX_NUMBER)) {
                throw new IllegalStateException("Unexpected review file window");
            }
        }
        public void requireLine(ReviewLineAnchor anchor) {
            if (!containsAnchor(anchor)) throw new InvalidLine();
        }

        public boolean containsLine(Position position) {
            return containsAnchor(position.toAnchor());
        }

        private boolean containsAnchor(ReviewLineAnchor anchor) {
            return head.equals(anchor.head()) && target.equals(anchor.target()) && Objects.equals(base, anchor.base())
                    && files.stream().anyMatch(file -> file.path().equals(anchor.path())
                    && file.status().equals("TEXT") && file.lines().stream().anyMatch(line -> line.matches(anchor)));
        }
    }
    record Page(String reviewId, Diff diff, long after, List<ReviewConversationPort.Comment> comments, boolean hasMore) {
        public Page { comments = List.copyOf(comments); }
    }
    record Located(String reviewId, Diff diff, ReviewConversationPort.Comment selectedComment) {}
    record CurrentLocation(UUID repositoryId, String reviewId, long commentId, Assessment assessment) {}
    enum MatchStatus { MATCHED, OUTDATED, AMBIGUOUS, AMBIGUOUS_PATH, UNAVAILABLE }
    enum PathMatch { SAME_PATH, RENAMED }
    record Assessment(MatchStatus status, Position position, FilePage filePage, PathMatch pathMatch) {
        public Assessment {
            Objects.requireNonNull(status);
            boolean matched = status == MatchStatus.MATCHED;
            if (matched != (position != null) || matched != (filePage != null) || matched != (pathMatch != null)) {
                throw new IllegalArgumentException("Inconsistent review line assessment");
            }
        }

        public static Assessment matched(Position position, FilePage page, PathMatch pathMatch) {
            return new Assessment(MatchStatus.MATCHED, position, page, pathMatch);
        }

        public static Assessment unmatched(MatchStatus status) { return new Assessment(status, null, null, null); }
    }
    final class InvalidLine extends RuntimeException {}
    final class PatchUnavailable extends RuntimeException {}
    final class WindowUnavailable extends RuntimeException {}
    final class StorageUnavailable extends RuntimeException {}
    final class Unavailable extends RuntimeException {}
}
