package works.magrathea.git.git.repository.application;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/** Immutable, transport-neutral results materialized before JGit resources are closed. */
public final class RepositoryBrowsingResults {

    private RepositoryBrowsingResults() {
    }

    public enum Completeness {
        COMPLETE,
        TRUNCATED
    }

    public enum TreeEntryKind {
        TREE,
        BLOB,
        EXECUTABLE_BLOB,
        SYMLINK,
        GITLINK;

        public boolean readableFile() {
            return this == BLOB || this == EXECUTABLE_BLOB;
        }
    }

    public record RefState(
            String name,
            Optional<String> symbolicTarget,
            String objectId) {
        public RefState {
            Objects.requireNonNull(name, "name");
            symbolicTarget = Objects.requireNonNull(symbolicTarget, "symbolicTarget");
            Objects.requireNonNull(objectId, "objectId");
        }
    }

    public record RefReadProof(List<RefState> before, List<RefState> after) {
        public RefReadProof {
            before = List.copyOf(before);
            after = List.copyOf(after);
        }

        public boolean unchanged() {
            return before.equals(after);
        }
    }

    public record TreeEntry(
            String path,
            String objectId,
            int modeBits,
            TreeEntryKind kind) {
        public TreeEntry {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(objectId, "objectId");
            Objects.requireNonNull(kind, "kind");
        }
    }

    /** The Git path history observed for the displayed directory entries. */
    public record DirectoryLastChanges(Map<String, CommitSnapshot> commitsByPath, boolean limited) {
        public DirectoryLastChanges {
            commitsByPath = Map.copyOf(commitsByPath);
        }
    }

    /** An empty exactRef means the snapshot has no selected branch, including reads of detached HEAD. */
    public record TreeSnapshot(
            UUID repositoryId,
            String exactRef,
            String commitId,
            String treePath,
            List<TreeEntry> entries,
            int configuredLimit,
            Completeness completeness,
            RefReadProof refProof,
            int offset,
            Optional<DirectoryLastChanges> lastChanges) {
        public TreeSnapshot(UUID repositoryId, String exactRef, String commitId, String treePath, List<TreeEntry> entries,
                int configuredLimit, Completeness completeness, RefReadProof refProof) {
            this(repositoryId, exactRef, commitId, treePath, entries, configuredLimit, completeness, refProof, 0, Optional.empty());
        }

        public TreeSnapshot(UUID repositoryId, String exactRef, String commitId, String treePath, List<TreeEntry> entries,
                int configuredLimit, Completeness completeness, RefReadProof refProof, int offset) {
            this(repositoryId, exactRef, commitId, treePath, entries, configuredLimit, completeness, refProof, offset, Optional.empty());
        }

        public TreeSnapshot {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(exactRef, "exactRef");
            Objects.requireNonNull(commitId, "commitId");
            Objects.requireNonNull(treePath, "treePath");
            entries = List.copyOf(entries);
            if (offset < 0 || configuredLimit < 1 || entries.size() > configuredLimit) {
                throw new IllegalArgumentException("Tree result exceeds its configured limit");
            }
            Objects.requireNonNull(completeness, "completeness");
            Objects.requireNonNull(refProof, "refProof");
            Objects.requireNonNull(lastChanges, "lastChanges");
            if (lastChanges.isPresent()) {
                var paths = entries.stream().map(TreeEntry::path).collect(java.util.stream.Collectors.toSet());
                if (!paths.containsAll(lastChanges.orElseThrow().commitsByPath().keySet())) {
                    throw new IllegalArgumentException("Last changes must belong to the displayed directory entries");
                }
            }
        }
    }

    /** Authorized projection of one directory window and its adjacent locations. */
    public record DirectoryPage(TreeSnapshot snapshot, Optional<String> cursor,
            Optional<String> previousCursor, Optional<String> nextCursor) {}

    /** Exact location and Git identity of one selected file blob. */
    public record FileBlobIdentity(UUID repositoryId, String commitId, String path, String blobId) {
        public FileBlobIdentity {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(commitId, "commitId");
            Objects.requireNonNull(path, "path");
            if (blobId == null || !blobId.matches("[0-9a-f]{40}")) throw new IllegalArgumentException("Expected a full Git blob ID");
        }
    }

    public record FileSnapshot(FileBlobIdentity blob, byte[] bytes, RefReadProof refProof) {
        public FileSnapshot {
            Objects.requireNonNull(blob, "blob");
            bytes = Objects.requireNonNull(bytes, "bytes").clone();
            Objects.requireNonNull(refProof, "refProof");
        }

        public UUID repositoryId() { return blob.repositoryId(); }

        public String commitId() { return blob.commitId(); }

        public String path() { return blob.path(); }

        public int byteLength() { return bytes.length; }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }
    }

    /** Recorded Git commit metadata and the presence of signature data. */
    public record CommitMetadata(String title, String author, String authoredAt, String committer, String committedAt,
            boolean signaturePresent) {}

    public record CommitSnapshot(String objectId, List<String> parentIds, Optional<CommitMetadata> metadata) {
        public CommitSnapshot {
            Objects.requireNonNull(objectId, "objectId");
            parentIds = List.copyOf(parentIds);
            Objects.requireNonNull(metadata, "metadata");
        }
    }

    /** An empty exactRef means this snapshot was read by commit ID without resolving a mutable ref. */
    public record HistorySnapshot(
            UUID repositoryId,
            String exactRef,
            String capturedTip,
            List<CommitSnapshot> commits,
            int configuredLimit,
            Completeness completeness,
            RefReadProof refProof,
            Optional<HistoryTagLabels> tagLabels,
            int offset,
            boolean limitReached) {
        public static final int MAXIMUM_GRAPH_COMMITS = 512;

        public HistorySnapshot(UUID repositoryId, String exactRef, String capturedTip, List<CommitSnapshot> commits,
                int configuredLimit, Completeness completeness, RefReadProof refProof) {
            this(repositoryId, exactRef, capturedTip, commits, configuredLimit, completeness, refProof, Optional.empty());
        }

        public HistorySnapshot(UUID repositoryId, String exactRef, String capturedTip, List<CommitSnapshot> commits,
                int configuredLimit, Completeness completeness, RefReadProof refProof, Optional<HistoryTagLabels> tagLabels) {
            this(repositoryId, exactRef, capturedTip, commits, configuredLimit, completeness, refProof, tagLabels, 0, false);
        }

        public HistorySnapshot {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(exactRef, "exactRef");
            Objects.requireNonNull(capturedTip, "capturedTip");
            commits = List.copyOf(commits);
            if (configuredLimit < 1 || commits.size() > configuredLimit || offset < 0
                    || offset >= MAXIMUM_GRAPH_COMMITS || offset % configuredLimit != 0
                    || (limitReached && completeness != Completeness.TRUNCATED)) {
                throw new IllegalArgumentException("History result exceeds its configured window");
            }
            Objects.requireNonNull(completeness, "completeness");
            Objects.requireNonNull(refProof, "refProof");
            Objects.requireNonNull(tagLabels, "tagLabels");
            if (tagLabels.isPresent() && !commits.stream().map(CommitSnapshot::objectId)
                    .collect(java.util.stream.Collectors.toSet()).containsAll(tagLabels.orElseThrow().byCommit().keySet())) {
                throw new IllegalArgumentException("History tags must belong to the displayed commits");
            }
        }
    }

    /** Authorized projection of a history read and its adjacent immutable locations. */
    public record HistoryPage(HistorySnapshot snapshot, Optional<String> cursor,
            Optional<String> previousCursor, Optional<String> nextCursor) {}

    /** One verified tag observation for the exact commits in a history response. */
    public record HistoryTagLabels(Map<String, BoundedRefPage<TagRef>> byCommit) {
        public HistoryTagLabels {
            byCommit = Map.copyOf(byCommit);
            byCommit.forEach((commit, window) -> {
                if (window.configuredLimit() > CommitReferences.WINDOW_LIMIT || window.items().isEmpty()
                        || window.items().stream().anyMatch(tag -> tag.target().peeledTargetKind() != GitObjectKind.COMMIT
                                || !commit.equals(tag.target().peeledTargetObjectId())
                                || !tag.exactRef().equals("refs/tags/" + tag.shortName()))) {
                    throw new IllegalArgumentException("History tag window does not match the selected commit");
                }
            });
        }
    }

    public enum PatchStatus { TEXT, BINARY, TOO_LARGE, GITLINK, MODE_ONLY, RENAME_ONLY, COPY_ONLY }

    public record LineStatistics(int additions, int deletions) {
        public LineStatistics {
            if (additions < 0 || deletions < 0) throw new IllegalArgumentException("Line counts must be non-negative");
        }
    }

    public record LineSummary(LineStatistics totals, int countedPaths, boolean complete) {}

    /** An exact source line or context line in the comparison of two immutable Git trees. */
    public record NumberedDiffLine(Integer oldLine, Integer newLine, String text, boolean missingNewline) {
        public NumberedDiffLine {
            if ((oldLine == null && newLine == null) || (oldLine != null && oldLine < 1) || (newLine != null && newLine < 1)) {
                throw new IllegalArgumentException("A diff line requires its positive source coordinates");
            }
            Objects.requireNonNull(text, "text");
        }
    }

    /** A complete numbered hunk with the ranges written in the unified Git diff. */
    public record NumberedDiffHunk(int oldStart, int oldCount, int newStart, int newCount, List<NumberedDiffLine> lines) {
        public NumberedDiffHunk {
            if (oldStart < 0 || oldCount < 0 || newStart < 0 || newCount < 0) {
                throw new IllegalArgumentException("Diff hunk ranges must be non-negative");
            }
            lines = List.copyOf(lines);
        }
    }

    /** The exact source path and its Git similarity score for a rename or copy. */
    public record PathOrigin(String path, int similarity) {
        public PathOrigin {
            if (path == null || path.isEmpty() || similarity < 0 || similarity > 100) {
                throw new IllegalArgumentException("Invalid Git path origin");
            }
        }
    }

    /** Per-path comparison projected from two immutable Git trees. */
    public record FileChange(String path, String change, int oldMode, int newMode,
            String oldObjectId, String newObjectId, PatchStatus status, String patch, boolean exactPath,
            Optional<LineStatistics> lineStats, List<NumberedDiffHunk> hunks, Optional<PathOrigin> origin) {
        public FileChange(String path, String change, int oldMode, int newMode, String oldObjectId,
                String newObjectId, PatchStatus status, String patch) {
            this(path, change, oldMode, newMode, oldObjectId, newObjectId, status, patch, false);
        }
        public FileChange(String path, String change, int oldMode, int newMode, String oldObjectId,
                String newObjectId, PatchStatus status, String patch, boolean exactPath) {
            this(path, change, oldMode, newMode, oldObjectId, newObjectId, status, patch, exactPath, Optional.empty(), List.of());
        }
        public FileChange(String path, String change, int oldMode, int newMode, String oldObjectId,
                String newObjectId, PatchStatus status, String patch, boolean exactPath, Optional<LineStatistics> lineStats) {
            this(path, change, oldMode, newMode, oldObjectId, newObjectId, status, patch, exactPath, lineStats, List.of());
        }
        public FileChange(String path, String change, int oldMode, int newMode, String oldObjectId,
                String newObjectId, PatchStatus status, String patch, boolean exactPath, Optional<LineStatistics> lineStats,
                List<NumberedDiffHunk> hunks) {
            this(path, change, oldMode, newMode, oldObjectId, newObjectId, status, patch, exactPath, lineStats, hunks, Optional.empty());
        }
        public FileChange {
            Objects.requireNonNull(lineStats, "lineStats");
            Objects.requireNonNull(origin, "origin");
            hunks = List.copyOf(hunks);
            if (!hunks.isEmpty() && status != PatchStatus.TEXT) throw new IllegalArgumentException("Numbered hunks require a text patch");
            boolean rename = "RENAME".equals(change);
            boolean copy = "COPY".equals(change);
            if ((rename || copy) != origin.isPresent() || (status == PatchStatus.RENAME_ONLY && !rename)
                    || (status == PatchStatus.COPY_ONLY && !copy)
                    || origin.filter(source -> source.path().equals(path) || oldMode == 0 || newMode == 0 || !exactPath).isPresent()) {
                throw new IllegalArgumentException("Inconsistent Git change paths");
            }
            lineStats.ifPresent(counts -> {
                boolean metadataOnly = status == PatchStatus.MODE_ONLY || status == PatchStatus.RENAME_ONLY || status == PatchStatus.COPY_ONLY;
                if (status != PatchStatus.TEXT && (!metadataOnly || counts.additions() != 0 || counts.deletions() != 0)) {
                    throw new IllegalArgumentException("Line counts do not match the patch status");
                }
            });
        }

        public boolean supportsPatchDownload() {
            return exactPath && !"COPY".equals(change)
                    && (status == PatchStatus.TEXT || status == PatchStatus.BINARY || status == PatchStatus.GITLINK
                        || status == PatchStatus.MODE_ONLY || status == PatchStatus.RENAME_ONLY);
        }
    }

    /** Read selection for a captured parent-relative comparison. */
    public record CommitDetailQuery(String commitId, Optional<String> parentId, boolean ignoreWhitespace,
            ComparisonFilePage filePage, Optional<CommitFileFilter> fileFilter, ComparisonCopyMode copyMode, CommitDiffContext diffContext) {
        public CommitDetailQuery(String commitId, Optional<String> parentId, boolean ignoreWhitespace,
                ComparisonFilePage filePage, Optional<CommitFileFilter> fileFilter) {
            this(commitId, parentId, ignoreWhitespace, filePage, fileFilter, ComparisonCopyMode.OFF);
        }
        public CommitDetailQuery(String commitId, Optional<String> parentId, boolean ignoreWhitespace,
                ComparisonFilePage filePage, Optional<CommitFileFilter> fileFilter, ComparisonCopyMode copyMode) {
            this(commitId, parentId, ignoreWhitespace, filePage, fileFilter, copyMode, CommitDiffContext.STANDARD);
        }
        public CommitDetailQuery {
            Objects.requireNonNull(commitId);
            Objects.requireNonNull(parentId);
            Objects.requireNonNull(filePage);
            Objects.requireNonNull(fileFilter);
            Objects.requireNonNull(copyMode);
            Objects.requireNonNull(diffContext);
        }
    }

    /** Bounded count of unchanged lines around a commit text edit. */
    public enum CommitDiffContext {
        STANDARD(3), EXPANDED(10);

        private final int lines;

        CommitDiffContext(int lines) { this.lines = lines; }

        public int lines() { return lines; }
    }

    /** A case-sensitive literal substring of a recorded changed path. */
    public record CommitFileFilter(String literal) {
        public CommitFileFilter {
            Objects.requireNonNull(literal);
            if (literal.isBlank() || literal.codePointCount(0, literal.length()) > 128
                    || literal.codePoints().anyMatch(Character::isISOControl)
                    || !StandardCharsets.UTF_8.newEncoder().canEncode(literal)) {
                throw new IllegalArgumentException("Invalid changed file filter");
            }
        }

        public boolean matches(String path) { return path.contains(literal); }
    }

    public record CommitDetail(UUID repositoryId, CommitSnapshot commit, String message,
            Optional<String> base, ComparedFiles files, Optional<CommitReferences> references,
            Set<String> generatedPaths, boolean offersPatchDownload, boolean ignoreWhitespace, Optional<CommitFileFilter> fileFilter,
            ComparisonCopyMode copyMode, boolean copyDetectionLimited, CommitDiffContext diffContext) {
        public CommitDetail(UUID repositoryId, CommitSnapshot commit, String message,
                Optional<String> base, List<FileChange> changes, boolean truncated) {
            this(repositoryId, commit, message, base, changes, truncated, Optional.empty());
        }
        public CommitDetail(UUID repositoryId, CommitSnapshot commit, String message,
                Optional<String> base, List<FileChange> changes, boolean truncated, Optional<CommitReferences> references) {
            this(repositoryId, commit, message, base, changes, truncated, references, Set.of(), false, false);
        }
        public CommitDetail(UUID repositoryId, CommitSnapshot commit, String message,
                Optional<String> base, List<FileChange> changes, boolean truncated, Optional<CommitReferences> references,
                Set<String> generatedPaths, boolean offersPatchDownload, boolean ignoreWhitespace) {
            this(repositoryId, commit, message, base, new ComparedFiles(ComparisonFilePage.FIRST, changes, changes.size(), truncated),
                    references, generatedPaths, offersPatchDownload, ignoreWhitespace);
        }
        public CommitDetail(UUID repositoryId, CommitSnapshot commit, String message,
                Optional<String> base, ComparedFiles files, Optional<CommitReferences> references,
                Set<String> generatedPaths, boolean offersPatchDownload, boolean ignoreWhitespace) {
            this(repositoryId, commit, message, base, files, references, generatedPaths, offersPatchDownload, ignoreWhitespace, Optional.empty());
        }
        public CommitDetail(UUID repositoryId, CommitSnapshot commit, String message,
                Optional<String> base, ComparedFiles files, Optional<CommitReferences> references, Set<String> generatedPaths,
                boolean offersPatchDownload, boolean ignoreWhitespace, Optional<CommitFileFilter> fileFilter) {
            this(repositoryId, commit, message, base, files, references, generatedPaths, offersPatchDownload, ignoreWhitespace, fileFilter,
                    ComparisonCopyMode.OFF, false);
        }
        public CommitDetail(UUID repositoryId, CommitSnapshot commit, String message,
                Optional<String> base, ComparedFiles files, Optional<CommitReferences> references, Set<String> generatedPaths,
                boolean offersPatchDownload, boolean ignoreWhitespace, Optional<CommitFileFilter> fileFilter, ComparisonCopyMode copyMode,
                boolean copyDetectionLimited) {
            this(repositoryId, commit, message, base, files, references, generatedPaths, offersPatchDownload, ignoreWhitespace, fileFilter,
                    copyMode, copyDetectionLimited, CommitDiffContext.STANDARD);
        }
        public CommitDetail {
            Objects.requireNonNull(base, "base");
            Objects.requireNonNull(files, "files");
            Objects.requireNonNull(references, "references");
            Objects.requireNonNull(fileFilter, "fileFilter");
            Objects.requireNonNull(diffContext, "diffContext");
            requireCopyProjection(copyMode, copyDetectionLimited, files);
            generatedPaths = Set.copyOf(generatedPaths);
            var changes = files.changes();
            int offset = files.page().offset();
            if (changes.size() > ComparisonFilePage.SIZE || (offset > 0 && changes.isEmpty())
                    || files.observed() < offset + changes.size()
                    || files.observed() > ComparisonFilePage.SIZE * ComparisonFilePage.MAX_NUMBER
                    || (files.next().isPresent() && changes.size() != ComparisonFilePage.SIZE)) {
                throw new IllegalArgumentException("Invalid commit file window");
            }
            if (offersPatchDownload && (files.traversalLimited() || (fileFilter.isEmpty() && changes.isEmpty()))) {
                throw new IllegalArgumentException("An attachment requires a complete supported commit diff");
            }
            fileFilter.ifPresent(filter -> {
                if (changes.stream().anyMatch(change -> !change.exactPath() || (!filter.matches(change.path())
                        && change.origin().map(PathOrigin::path).filter(filter::matches).isEmpty()))) {
                    throw new IllegalArgumentException("Commit file window contains a path outside its filter");
                }
            });
            if (!generatedPaths.isEmpty() && !changes.stream().filter(FileChange::exactPath)
                    .map(FileChange::path).collect(java.util.stream.Collectors.toSet()).containsAll(generatedPaths)) {
                throw new IllegalArgumentException("Generated paths must belong to the selected comparison");
            }
        }
        public String objectId() { return commit.objectId(); }
        public List<FileChange> changes() { return files.changes(); }
        public boolean truncated() { return files.truncated(); }

        public boolean offersMailboxPatchDownload() {
            return offersPatchDownload && commit.parentIds().size() <= 1;
        }

        public LineSummary lineSummary() {
            int additions = 0;
            int deletions = 0;
            int countedPaths = 0;
            for (FileChange change : changes()) {
                if (change.lineStats().isEmpty()) continue;
                var counts = change.lineStats().orElseThrow();
                additions += counts.additions();
                deletions += counts.deletions();
                countedPaths++;
            }
            return new LineSummary(new LineStatistics(additions, deletions), countedPaths,
                    !truncated() && countedPaths == changes().size());
        }

        public CommitDetail withReferences(Optional<CommitReferences> observed) {
            return new CommitDetail(repositoryId, commit, message, base, files, observed, generatedPaths,
                    offersPatchDownload, ignoreWhitespace, fileFilter, copyMode, copyDetectionLimited, diffContext);
        }
    }

    /** One complete bounded Git diff for an exact commit and its selected direct parent or empty tree. */
    public record CommitPatch(UUID repositoryId, String objectId, Optional<String> base, String content) {
        public static final int MAX_BYTES = 128 * 1024;

        public CommitPatch {
            Objects.requireNonNull(repositoryId, "repositoryId");
            requireFullCommit(objectId);
            Objects.requireNonNull(base, "base");
            base.ifPresent(CommitPatch::requireFullCommit);
            Objects.requireNonNull(content, "content");
            if (content.isEmpty() || content.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
                throw new IllegalArgumentException("A complete bounded Git diff is required");
            }
        }

        private static void requireFullCommit(String id) {
            if (id == null || !id.matches("[a-f0-9]{40}")) throw new IllegalArgumentException("A full Git commit ID is required");
        }

        public String filename() {
            return "commit-" + objectId.substring(0, 12) + "-" + base.map(id -> id.substring(0, 12)).orElse("root") + ".diff";
        }

        public byte[] bytes() { return content.getBytes(StandardCharsets.UTF_8); }
    }

    /** One bounded Git format-patch document for a root or single-parent commit. */
    public record CommitMailboxPatch(UUID repositoryId, String objectId, byte[] bytes) {
        public CommitMailboxPatch {
            Objects.requireNonNull(repositoryId, "repositoryId");
            CommitPatch.requireFullCommit(objectId);
            Objects.requireNonNull(bytes, "bytes");
            if (bytes.length == 0 || bytes.length > CommitPatch.MAX_BYTES) {
                throw new IllegalArgumentException("A complete bounded Git mailbox patch is required");
            }
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() { return bytes.clone(); }

        public String filename() { return "commit-" + objectId.substring(0, 12) + ".patch"; }
    }

    /** The complete textual combined diff for an exact merge and its ordered direct parents. */
    public record MergeCombinedDiff(UUID repositoryId, String commitId, List<String> parents, String content) {
        public static final int MAX_PARENTS = 16;
        public static final int MAX_BYTES = 128 * 1024;

        public MergeCombinedDiff {
            Objects.requireNonNull(repositoryId);
            CommitPatch.requireFullCommit(commitId);
            parents = List.copyOf(parents);
            if (parents.size() < 2 || parents.size() > MAX_PARENTS) throw new IllegalArgumentException("Invalid merge parent count");
            parents.forEach(CommitPatch::requireFullCommit);
            Objects.requireNonNull(content);
            if (content.indexOf('\0') >= 0 || content.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
                throw new IllegalArgumentException("A bounded textual combined diff is required");
            }
        }
    }

    /** Two bounded sets of current refs that resolve to the inspected immutable commit. */
    public record CommitReferences(BoundedRefPage<LocalBranchRef> branches, BoundedRefPage<TagRef> tags) {
        public static final int WINDOW_LIMIT = 16;

        public CommitReferences {
            requireReferenceWindow(branches);
            requireReferenceWindow(tags);
        }

        private static void requireReferenceWindow(BoundedRefPage<?> page) {
            if (page.configuredLimit() > WINDOW_LIMIT || (page.hasMore() && page.items().size() != page.configuredLimit())) {
                throw new IllegalArgumentException("Invalid commit reference window");
            }
        }
    }

    /** One page of native containment results tied to the observed ref generation. */
    public record RefContainmentWindow<T>(BoundedRefPage<T> refs, RefSearchCursor position) {
        public RefContainmentWindow {
            CommitReferences.requireReferenceWindow(refs);
            Objects.requireNonNull(position);
            int offset = position.pageIndex() * refs.configuredLimit();
            int maximumRefs = HostedRefLimits.hostedRefLimitsV1().maximumTotalRefs();
            if ((offset > 0 && refs.items().isEmpty()) || offset + refs.items().size() > maximumRefs
                    || (refs.hasMore() && offset + refs.items().size() >= maximumRefs)) {
                throw new IllegalArgumentException("Invalid containment page position");
            }
        }

        public Optional<RefSearchCursor> next() {
            return refs.hasMore() ? Optional.of(new RefSearchCursor(position.pageIndex() + 1, position.generation()))
                    : Optional.empty();
        }

        public Optional<RefSearchCursor> previous() {
            return position.pageIndex() > 0 ? Optional.of(new RefSearchCursor(position.pageIndex() - 1, position.generation()))
                    : Optional.empty();
        }
    }

    /** A bounded observation of local branches reaching one exact Git commit. */
    public record ContainingBranches(UUID repositoryId, String commitId, RefContainmentWindow<LocalBranchRef> window) {
        public ContainingBranches {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(commitId);
            var names = new java.util.HashSet<String>();
            if (window.refs().items().stream().anyMatch(branch -> !branch.exactRef().equals("refs/heads/" + branch.shortName())
                    || !branch.targetObjectId().matches("[0-9a-f]{40}") || !names.add(branch.exactRef()))) {
                throw new IllegalArgumentException("Invalid containing branch window");
            }
        }
    }

    /** A bounded observation of local tags whose peeled commits reach the selected commit. */
    public record ContainingTags(UUID repositoryId, String commitId, RefContainmentWindow<TagRef> window) {
        public ContainingTags {
            Objects.requireNonNull(repositoryId);
            CommitPatch.requireFullCommit(commitId);
            var names = new java.util.HashSet<String>();
            for (var tag : window.refs().items()) {
                if (!tag.exactRef().equals("refs/tags/" + tag.shortName()) || !names.add(tag.exactRef())
                        || tag.target().peeledTargetKind() != GitObjectKind.COMMIT
                        || !tag.target().directObjectId().matches("[0-9a-f]{40}")) {
                    throw new IllegalArgumentException("Invalid containing tag window");
                }
                CommitPatch.requireFullCommit(tag.target().peeledTargetObjectId());
            }
        }
    }

    /** Immutable query for one pinned file. Dates include the whole UTC commit day. */
    public record FileHistoryQuery(String commitId, String path, Optional<LocalDate> since,
            Optional<LocalDate> until, Optional<String> cursor, CommitTraversal traversal) {
        public FileHistoryQuery(String commitId, String path, Optional<LocalDate> since,
                Optional<LocalDate> until, Optional<String> cursor) {
            this(commitId, path, since, until, cursor, CommitTraversal.ALL_PARENTS);
        }

        public FileHistoryQuery {
            Objects.requireNonNull(commitId);
            Objects.requireNonNull(path);
            Objects.requireNonNull(cursor);
            Objects.requireNonNull(traversal);
            if (since.isPresent() && until.isPresent() && since.get().isAfter(until.get())) {
                throw new IllegalArgumentException("History date range is reversed");
            }
        }

        public boolean includes(LocalDate day) {
            return since.map(first -> !day.isBefore(first)).orElse(true)
                    && until.map(last -> !day.isAfter(last)).orElse(true);
        }
    }

    /** Latest commits for one direct local branch observed at the captured tip. */
    public record BranchFeed(UUID repositoryId, String ref, String tip, List<CommitSnapshot> commits) {
        public BranchFeed {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(ref);
            commits = List.copyOf(commits);
            if (commits.isEmpty() || commits.size() > CommitSearchPage.PAGE_SIZE || !commits.getFirst().objectId().equals(tip)) {
                throw new IllegalArgumentException("Branch feed must begin at the captured tip");
            }
        }
    }

    public enum SearchStatus { COMPLETE, MORE, LIMIT_REACHED }

    public enum CommitTraversal { ALL_PARENTS, FIRST_PARENT }

    public enum PathHistoryMode { SIMPLIFIED, FULL }

    public enum CommitTypeFilter {
        ALL, MERGES, NO_MERGES;

        boolean includes(int parentCount) {
            return switch (this) {
                case ALL -> true;
                case MERGES -> parentCount > 1;
                case NO_MERGES -> parentCount <= 1;
            };
        }
    }

    /** Immutable criteria over the commits reachable from one exact tip, with an optional excluded history. */
    public record CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
            Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
            Optional<String> cursor, Optional<String> path, Optional<String> changedText, Optional<String> patchPattern,
            Optional<String> changedObject, CommitTypeFilter commitType, Optional<String> excludeCommit,
            PathHistoryMode pathHistory, boolean ancestryPath) {
        public CommitSearchQuery {
            Objects.requireNonNull(commitId);
            Objects.requireNonNull(traversal);
            Objects.requireNonNull(commitType);
            Objects.requireNonNull(pathHistory);
            Objects.requireNonNull(cursor);
            author.ifPresent(CommitSearchQuery::validateTerm);
            message.ifPresent(CommitSearchQuery::validateTerm);
            path.ifPresent(value -> {
                if (!literalReadPath(value)) throw new IllegalArgumentException("Expected a literal repository-relative history path");
            });
            if (pathHistory == PathHistoryMode.FULL && path.isEmpty()) {
                throw new IllegalArgumentException("Full Git history requires a literal path");
            }
            changedText.ifPresent(CommitSearchQuery::validateChangeTerm);
            patchPattern.ifPresent(CommitSearchQuery::validateChangeTerm);
            changedObject.ifPresent(value -> {
                if (!value.matches("[0-9a-f]{40}")) throw new IllegalArgumentException("Expected a full Git object ID");
            });
            excludeCommit.ifPresent(value -> {
                if (!value.matches("[0-9a-f]{40}")) throw new IllegalArgumentException("Expected a full excluded Git commit ID");
            });
            if (ancestryPath && excludeCommit.isEmpty()) {
                throw new IllegalArgumentException("Git ancestry path requires an excluded commit");
            }
            if (Stream.of(changedText, patchPattern, changedObject).filter(Optional::isPresent).count() > 1) {
                throw new IllegalArgumentException("Commit change filters are mutually exclusive");
            }
            if (since.isPresent() && until.isPresent() && since.get().isAfter(until.get())) {
                throw new IllegalArgumentException("Commit search dates are reversed");
            }
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
                Optional<String> cursor, Optional<String> path, Optional<String> changedText, Optional<String> patchPattern,
                Optional<String> changedObject, CommitTypeFilter commitType, Optional<String> excludeCommit, PathHistoryMode pathHistory) {
            this(commitId, author, message, since, until, traversal, cursor, path, changedText, patchPattern, changedObject,
                    commitType, excludeCommit, pathHistory, false);
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
                Optional<String> cursor, Optional<String> path, Optional<String> changedText, Optional<String> patchPattern,
                Optional<String> changedObject) {
            this(commitId, author, message, since, until, traversal, cursor, path, changedText, patchPattern, changedObject,
                    CommitTypeFilter.ALL);
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
                Optional<String> cursor, Optional<String> path, Optional<String> changedText, Optional<String> patchPattern,
                Optional<String> changedObject, CommitTypeFilter commitType) {
            this(commitId, author, message, since, until, traversal, cursor, path, changedText, patchPattern, changedObject,
                    commitType, Optional.empty());
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
                Optional<String> cursor, Optional<String> path, Optional<String> changedText, Optional<String> patchPattern,
                Optional<String> changedObject, CommitTypeFilter commitType, Optional<String> excludeCommit) {
            this(commitId, author, message, since, until, traversal, cursor, path, changedText, patchPattern, changedObject,
                    commitType, excludeCommit, PathHistoryMode.SIMPLIFIED);
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
                Optional<String> cursor, Optional<String> path, Optional<String> changedText, Optional<String> patchPattern) {
            this(commitId, author, message, since, until, traversal, cursor, path, changedText, patchPattern, Optional.empty());
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
                Optional<String> cursor, Optional<String> path, Optional<String> changedText) {
            this(commitId, author, message, since, until, traversal, cursor, path, changedText, Optional.empty());
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal,
                Optional<String> cursor, Optional<String> path) {
            this(commitId, author, message, since, until, traversal, cursor, path, Optional.empty());
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, CommitTraversal traversal, Optional<String> cursor) {
            this(commitId, author, message, since, until, traversal, cursor, Optional.empty());
        }

        public CommitSearchQuery(String commitId, Optional<String> author, Optional<String> message,
                Optional<LocalDate> since, Optional<LocalDate> until, Optional<String> cursor) {
            this(commitId, author, message, since, until, CommitTraversal.ALL_PARENTS, cursor);
        }

        private static void validateTerm(String value) {
            if (value.isBlank() || !validSearchText(value)) {
                throw new IllegalArgumentException("Invalid commit search term");
            }
        }

        private static void validateChangeTerm(String value) {
            if (value.isEmpty() || !validSearchText(value) || !StandardCharsets.UTF_8.newEncoder().canEncode(value)) {
                throw new IllegalArgumentException("Invalid commit change filter");
            }
        }

        private static boolean validSearchText(String value) {
            return value.codePointCount(0, value.length()) <= 128 && value.codePoints().noneMatch(Character::isISOControl);
        }

        public boolean matches(String authorName, String fullMessage, Optional<LocalDate> committedDay) {
            return author.map(term -> contains(authorName, term)).orElse(true)
                    && message.map(term -> contains(fullMessage, term)).orElse(true)
                    && since.map(first -> committedDay.filter(day -> !day.isBefore(first)).isPresent()).orElse(true)
                    && until.map(last -> committedDay.filter(day -> !day.isAfter(last)).isPresent()).orElse(true);
        }

        private static boolean contains(String text, String term) {
            return text.toLowerCase(java.util.Locale.ROOT).contains(term.toLowerCase(java.util.Locale.ROOT));
        }
    }

    public record CommitSearchPage(UUID repositoryId, CommitSearchQuery query, List<CommitSnapshot> commits,
            SearchStatus status, Optional<String> nextCursor) {
        public static final int PAGE_SIZE = 16;

        public CommitSearchPage {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(query);
            Objects.requireNonNull(status);
            commits = List.copyOf(commits);
            if (commits.size() > PAGE_SIZE || nextCursor.isPresent() != (status == SearchStatus.MORE)) {
                throw new IllegalArgumentException("Invalid commit search window");
            }
            if (commits.stream().anyMatch(commit -> !query.commitType().includes(commit.parentIds().size()))) {
                throw new IllegalArgumentException("Commit search row does not match the selected parent count");
            }
            if (query.excludeCommit().isPresent()
                    && commits.stream().anyMatch(commit -> commit.objectId().equals(query.excludeCommit().get()))) {
                throw new IllegalArgumentException("Commit search returned the excluded commit");
            }
        }
    }

    /** Criteria for a bounded filename or relative path search in a captured tree and optional literal scope. */
    public record FileSearchQuery(String commitId, String term, Optional<String> path, int page) {
        public static final int MAX_PAGE = 200;

        public FileSearchQuery(String commitId, String term) {
            this(commitId, term, Optional.empty());
        }

        public FileSearchQuery(String commitId, String term, Optional<String> path) {
            this(commitId, term, path, 1);
        }

        public FileSearchQuery {
            Objects.requireNonNull(commitId);
            Objects.requireNonNull(term);
            Objects.requireNonNull(path);
            if (term.isBlank() || term.codePointCount(0, term.length()) > 128
                    || term.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Invalid file search term");
            }
            path.ifPresent(value -> {
                if (!literalReadPath(value)) throw new IllegalArgumentException("Expected a literal repository-relative search path");
            });
            if (page < 1 || page > MAX_PAGE) throw new IllegalArgumentException("Invalid filename search page");
        }

        public int offset() { return (page - 1) * FileSearchResult.MAX_PATHS; }

        public boolean includesPath(String candidate) { return includesReadPath(path, candidate); }

        public boolean matches(String path) {
            return path.toLowerCase(java.util.Locale.ROOT).contains(term.toLowerCase(java.util.Locale.ROOT));
        }

        public static boolean openablePath(String path) {
            if (path.indexOf('\\') >= 0 || path.codePoints().anyMatch(code -> code < 0x20 || code == 0x7f)) return false;
            return java.util.Arrays.stream(path.split("/", -1))
                    .noneMatch(part -> part.isBlank() || part.equals(".") || part.equals(".."));
        }
    }

    public enum FileSearchStatus { COMPLETE, MORE_MATCHES, WORK_LIMIT }

    /** A matching path and its recorded kind in the result's repository and commit. */
    public record FileSearchMatch(String path, TreeEntryKind kind) {
        public FileSearchMatch {
            Objects.requireNonNull(path);
            Objects.requireNonNull(kind);
            if (kind == TreeEntryKind.TREE) {
                throw new IllegalArgumentException("Directory entries are outside file search");
            }
        }
    }

    /** An immutable projection of matching Git entries in one authorized captured tree. */
    public record FileSearchResult(UUID repositoryId, FileSearchQuery query, List<FileSearchMatch> entries, FileSearchStatus status) {
        public static final int MAX_PATHS = 50;

        public FileSearchResult {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(query);
            Objects.requireNonNull(status);
            entries = List.copyOf(entries);
            if (entries.size() > MAX_PATHS || (query.page() > 1 && (entries.isEmpty() || status == FileSearchStatus.WORK_LIMIT))
                    || (status == FileSearchStatus.MORE_MATCHES && (entries.size() != MAX_PATHS || query.page() == FileSearchQuery.MAX_PAGE))) {
                throw new IllegalArgumentException("Invalid file search window");
            }
        }

        public Optional<Integer> previousPage() {
            return query.page() > 1 ? Optional.of(query.page() - 1) : Optional.empty();
        }

        public Optional<Integer> nextPage() {
            return status == FileSearchStatus.MORE_MATCHES ? Optional.of(query.page() + 1) : Optional.empty();
        }

        public List<String> paths() {
            return entries.stream().map(FileSearchMatch::path).toList();
        }
    }

    public enum CodeSearchMode { SUBSTRING, WHOLE_WORD }

    /** A literal case-sensitive query against one captured Git commit and optional path. */
    public record CodeSearchQuery(String commitId, String term, Optional<String> path, CodeSearchMode mode) {
        public CodeSearchQuery(String commitId, String term) {
            this(commitId, term, Optional.empty());
        }

        public CodeSearchQuery(String commitId, String term, Optional<String> path) {
            this(commitId, term, path, CodeSearchMode.SUBSTRING);
        }

        public CodeSearchQuery {
            Objects.requireNonNull(commitId);
            Objects.requireNonNull(term);
            Objects.requireNonNull(mode);
            if (term.isBlank() || term.codePointCount(0, term.length()) > 128
                    || term.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Invalid code search term");
            }
            path.ifPresent(value -> {
                if (!literalReadPath(value)) throw new IllegalArgumentException("Expected a literal repository-relative search path");
            });
        }

        public boolean includesPath(String candidate) {
            return includesReadPath(path, candidate);
        }
    }

    /** A literal path and one-based line in the repository and commit that produced the result. */
    public record CodeSearchMatch(String path, int line, String preview) {
        public static final int MAX_PREVIEW = 256;

        public CodeSearchMatch {
            Objects.requireNonNull(path);
            Objects.requireNonNull(preview);
            if (line < 1 || preview.isEmpty() || preview.codePointCount(0, preview.length()) > MAX_PREVIEW
                    || preview.codePoints().anyMatch(code -> code < 32 && code != '\t' || code == 127)) {
                throw new IllegalArgumentException("Invalid code search match");
            }
        }
    }

    public record CodeSearchResult(UUID repositoryId, CodeSearchQuery query, List<CodeSearchMatch> matches, FileSearchStatus status) {
        public static final int MAX_MATCHES = 50;

        public CodeSearchResult {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(query);
            Objects.requireNonNull(status);
            matches = List.copyOf(matches);
            if (matches.size() > MAX_MATCHES || (status == FileSearchStatus.MORE_MATCHES && matches.size() != MAX_MATCHES)) {
                throw new IllegalArgumentException("Invalid code search window");
            }
        }
    }

    public enum BlameMode { REPOSITORY, ALL }
    public enum BlameStatus { TEXT, BINARY, TOO_LARGE, INVALID_IGNORE_FILE, WORK_LIMIT }

    public record BlameQuery(String commitId, String path, int start, BlameMode mode, boolean traceMovement,
            boolean ignoreWhitespace, CommitTraversal traversal) {
        public BlameQuery(String commitId, String path, int start, BlameMode mode) {
            this(commitId, path, start, mode, false, false);
        }

        public BlameQuery(String commitId, String path, int start, BlameMode mode, boolean traceMovement) {
            this(commitId, path, start, mode, traceMovement, false);
        }

        public BlameQuery(String commitId, String path, int start, BlameMode mode, boolean traceMovement, boolean ignoreWhitespace) {
            this(commitId, path, start, mode, traceMovement, ignoreWhitespace, CommitTraversal.ALL_PARENTS);
        }

        public BlameQuery {
            Objects.requireNonNull(commitId);
            Objects.requireNonNull(path);
            Objects.requireNonNull(mode);
            Objects.requireNonNull(traversal);
            if (start < 1) throw new IllegalArgumentException("Line numbers start at one");
        }
    }

    public record PreviousFile(String objectId, String path) {}

    public record BlameLine(int number, String text, String objectId, String sourcePath, int sourceLine,
            Optional<CommitMetadata> metadata, Optional<PreviousFile> previous, boolean ignored, boolean unblamable) {}

    public record FileBlame(UUID repositoryId, BlameQuery query, BlameStatus status,
            Optional<Integer> totalLines, List<BlameLine> lines) {
        public static final int PAGE_SIZE = 64;

        public FileBlame {
            Objects.requireNonNull(repositoryId);
            Objects.requireNonNull(query);
            Objects.requireNonNull(status);
            lines = List.copyOf(lines);
            if (status == BlameStatus.TEXT) {
                int total = totalLines.orElseThrow();
                if (total < 0 || query.start() > Math.max(1, total)
                        || lines.size() != Math.min(PAGE_SIZE, total - query.start() + 1)) {
                    throw new IllegalArgumentException("Invalid blame window");
                }
                for (int i = 0; i < lines.size(); i++) {
                    if (lines.get(i).number() != query.start() + i || lines.get(i).sourceLine() < 1) {
                        throw new IllegalArgumentException("Invalid blame line");
                    }
                }
            } else if (!lines.isEmpty() || totalLines.isPresent()) {
                throw new IllegalArgumentException("Unavailable blame cannot contain line data");
            }
        }

        public Optional<Integer> nextStart() {
            return totalLines.filter(total -> total - query.start() >= PAGE_SIZE).map(total -> query.start() + PAGE_SIZE);
        }
    }

    public enum FileHistoryStatus { COMPLETE, MORE, LIMIT_REACHED }
    public enum PathChange { ADD, MODIFY, DELETE, RENAME, MERGE }

    public record FileHistoryEntry(CommitSnapshot commit, String path, PathChange change,
            Optional<String> previousPath, Optional<String> blobId, boolean signaturePresent) {}

    public record FileHistoryPage(UUID repositoryId, FileHistoryQuery query, List<FileHistoryEntry> entries,
            FileHistoryStatus status, Optional<String> nextCursor) {
        public FileHistoryPage {
            entries = List.copyOf(entries);
            if (nextCursor.isPresent() != (status == FileHistoryStatus.MORE)) {
                throw new IllegalArgumentException("Continuation must agree with history status");
            }
        }
    }

    public enum ComparisonMethod {
        DIRECT, MERGE_BASE;

        /** Direct comparisons use the requested base even if the histories are unrelated. */
        public <T> Optional<T> diffBase(T base, Optional<T> commonAncestor) {
            return this == DIRECT ? Optional.of(base) : commonAncestor;
        }
    }

    public enum ComparisonGraphStatus { COMPLETE, UNRELATED, MULTIPLE_BASES, LIMIT_EXCEEDED }

    /** Selects commits reachable from one tip and absent from the other tip's history. */
    public enum ComparisonCommitSide { HEAD, BASE }

    /** A position in the bounded exclusive commit sequence of an exact comparison. */
    public record ComparisonCommitPage(int number) {
        public static final int SIZE = 32;
        public static final int MAX_NUMBER = 64;
        public static final ComparisonCommitPage FIRST = new ComparisonCommitPage(1);

        public ComparisonCommitPage {
            if (number < 1 || number > MAX_NUMBER) {
                throw new IllegalArgumentException("Comparison commit page is outside the supported range");
            }
        }

        public static ComparisonCommitPage parse(String value) {
            if (!value.matches("[1-9][0-9]?")) {
                throw new IllegalArgumentException("Expected a canonical comparison commit page number");
            }
            return new ComparisonCommitPage(Integer.parseInt(value));
        }

        public int offset() {
            return (number - 1) * SIZE;
        }
    }

    /** A position in the ordered changed paths of an exact tree comparison. */
    public record ComparisonFilePage(int number) {
        public static final int SIZE = 32;
        public static final int MAX_NUMBER = 128;
        public static final ComparisonFilePage FIRST = new ComparisonFilePage(1);

        public ComparisonFilePage {
            if (number < 1 || number > MAX_NUMBER) throw new IllegalArgumentException("File page is outside the comparison range");
        }

        public static ComparisonFilePage parse(String value) {
            if (!value.matches("[1-9][0-9]{0,2}")) throw new IllegalArgumentException("Expected a canonical file page number");
            return new ComparisonFilePage(Integer.parseInt(value));
        }

        public int offset() { return (number - 1) * SIZE; }
    }

    /** A literal repository-relative file or directory in an exact revision comparison. */
    public record ComparisonPath(String value) {
        public ComparisonPath {
            Objects.requireNonNull(value, "value");
            if (!literalReadPath(value)) {
                throw new IllegalArgumentException("Expected a literal repository-relative comparison path");
            }
        }
    }

    private static boolean literalReadPath(String value) {
        return value.length() <= 1024 && StandardCharsets.UTF_8.newEncoder().canEncode(value)
                && value.getBytes(StandardCharsets.UTF_8).length <= 1024 && FileSearchQuery.openablePath(value);
    }

    private static boolean includesReadPath(Optional<String> scope, String candidate) {
        return scope.isEmpty() || candidate.equals(scope.get()) || candidate.startsWith(scope.get() + "/");
    }

    /** Request-scoped observation of the selected file window and its coverage. */
    public record ComparedFiles(ComparisonFilePage page, List<FileChange> changes, int observed, boolean traversalLimited,
            boolean renameDetectionLimited) {
        public ComparedFiles(ComparisonFilePage page, List<FileChange> changes, int observed, boolean traversalLimited) {
            this(page, changes, observed, traversalLimited, false);
        }

        public ComparedFiles {
            Objects.requireNonNull(page, "page");
            changes = List.copyOf(changes);
        }

        public Optional<Integer> total() {
            return traversalLimited ? Optional.empty() : Optional.of(observed);
        }

        public Optional<Integer> previous() {
            return page.number() > 1 ? Optional.of(page.number() - 1) : Optional.empty();
        }

        public Optional<Integer> next() {
            if (page.number() == ComparisonFilePage.MAX_NUMBER || observed <= page.offset() + changes.size()) return Optional.empty();
            return Optional.of(page.number() + 1);
        }

        public boolean truncated() { return traversalLimited || observed > changes.size(); }
    }

    public enum ComparisonCopyMode {
        OFF, CHANGED_SOURCES, ALL_SOURCES;

        static ComparisonCopyMode fromLegacySelection(boolean detectCopies) {
            return detectCopies ? CHANGED_SOURCES : OFF;
        }
    }

    public enum ComparisonRenameMode { DETECT, OFF }

    private static void requireRenameSelection(ComparisonRenameMode renameMode, ComparisonCopyMode copyMode) {
        Objects.requireNonNull(renameMode, "renameMode");
        if (renameMode == ComparisonRenameMode.OFF && copyMode != ComparisonCopyMode.OFF) {
            throw new IllegalArgumentException("Copy detection requires rename detection");
        }
    }

    private static void requireCopyProjection(ComparisonCopyMode copyMode, boolean limited, ComparedFiles files) {
        Objects.requireNonNull(copyMode, "copyMode");
        if (limited && copyMode == ComparisonCopyMode.OFF) {
            throw new IllegalArgumentException("Copy detection was not selected");
        }
        if ((copyMode == ComparisonCopyMode.OFF || limited) && files.changes().stream().anyMatch(file -> "COPY".equals(file.change()))) {
            throw new IllegalArgumentException("Copy rows require a completed copy read");
        }
    }

    /** Immutable selection for comparing two captured Git commits in a repository. */
    public record RevisionComparisonQuery(String base, String head, ComparisonMethod method, ComparisonCommitPage commitPage,
            ComparisonFilePage filePage, ComparisonCopyMode copyMode, Optional<ComparisonPath> path, boolean ignoreWhitespace,
            CommitDiffContext diffContext, ComparisonCommitSide commitSide, Optional<String> ancestor, boolean markEquivalentPatches,
            ComparisonRenameMode renameMode) {
        public RevisionComparisonQuery(String base, String head, ComparisonMethod method, ComparisonCommitPage commitPage,
                ComparisonFilePage filePage, ComparisonCopyMode copyMode, Optional<ComparisonPath> path, boolean ignoreWhitespace,
                CommitDiffContext diffContext, ComparisonCommitSide commitSide, Optional<String> ancestor, boolean markEquivalentPatches) {
            this(base, head, method, commitPage, filePage, copyMode, path, ignoreWhitespace, diffContext, commitSide, ancestor,
                    markEquivalentPatches, ComparisonRenameMode.DETECT);
        }

        public RevisionComparisonQuery(String base, String head, ComparisonMethod method, ComparisonCommitPage commitPage,
                ComparisonFilePage filePage, ComparisonCopyMode copyMode, Optional<ComparisonPath> path, boolean ignoreWhitespace,
                CommitDiffContext diffContext, ComparisonCommitSide commitSide, Optional<String> ancestor) {
            this(base, head, method, commitPage, filePage, copyMode, path, ignoreWhitespace, diffContext, commitSide, ancestor, false);
        }
        public RevisionComparisonQuery(String base, String head, ComparisonMethod method, ComparisonCommitPage commitPage,
                ComparisonFilePage filePage, ComparisonCopyMode copyMode, Optional<ComparisonPath> path, boolean ignoreWhitespace,
                CommitDiffContext diffContext) {
            this(base, head, method, commitPage, filePage, copyMode, path, ignoreWhitespace, diffContext, ComparisonCommitSide.HEAD,
                    Optional.empty());
        }

        public RevisionComparisonQuery {
            Objects.requireNonNull(base, "base");
            Objects.requireNonNull(head, "head");
            Objects.requireNonNull(method, "method");
            Objects.requireNonNull(commitPage, "commitPage");
            Objects.requireNonNull(filePage, "filePage");
            Objects.requireNonNull(copyMode, "copyMode");
            requireRenameSelection(renameMode, copyMode);
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(diffContext, "diffContext");
            Objects.requireNonNull(commitSide, "commitSide");
            Objects.requireNonNull(ancestor, "ancestor").ifPresent(oid -> {
                if (method != ComparisonMethod.MERGE_BASE || !oid.matches("[0-9a-f]{40}")) {
                    throw new IllegalArgumentException("Expected an exact common ancestor for a merge-base comparison");
                }
            });
        }

        public <T> Optional<T> diffBase(T directBase, List<T> bestAncestors, java.util.function.Function<T, String> fullId) {
            if (ancestor.isEmpty()) return method.diffBase(directBase, uniqueMergeBase(bestAncestors));
            String selected = ancestor.orElseThrow();
            return bestAncestors.stream().filter(candidate -> selected.equals(fullId.apply(candidate))).findFirst();
        }
    }

    private static <T> Optional<T> uniqueMergeBase(List<T> ancestors) {
        return ancestors.size() == 1 ? Optional.of(ancestors.getFirst()) : Optional.empty();
    }

    public enum PatchEquivalenceStatus { AVAILABLE, LIMIT_EXCEEDED, UNAVAILABLE }

    /** Native Git patch-equivalence marks for rows on one captured comparison page. */
    public record ComparisonPatchEquivalence(PatchEquivalenceStatus status, List<String> commits) {
        public ComparisonPatchEquivalence {
            Objects.requireNonNull(status, "status");
            commits = List.copyOf(commits);
            if (status != PatchEquivalenceStatus.AVAILABLE && !commits.isEmpty()) {
                throw new IllegalArgumentException("Incomplete patch equivalence cannot publish commit marks");
            }
            if (commits.size() > ComparisonCommitPage.SIZE || Set.copyOf(commits).size() != commits.size()) {
                throw new IllegalArgumentException("Patch equivalence requires a bounded set of distinct commit marks");
            }
        }
    }

    /** Immutable, request-scoped read projection. Counts belong to the full graph when available. */
    public record RevisionComparison(UUID repositoryId, String base, String head, ComparisonMethod method,
            ComparisonGraphStatus graphStatus, List<String> mergeBases, Optional<Integer> ahead,
            Optional<Integer> behind, ComparisonCommitPage commitPage, List<CommitSnapshot> commits, boolean commitsTruncated,
            Optional<String> diffBase, ComparedFiles files, Optional<String> downloadPatch, ComparisonCopyMode copyMode,
            boolean copyDetectionLimited, Optional<ComparisonPath> path, boolean ignoreWhitespace, CommitDiffContext diffContext,
            ComparisonCommitSide commitSide, Optional<String> ancestor, Optional<LineStatistics> patchLineStats,
            Optional<ComparisonPatchEquivalence> patchEquivalence, ComparisonRenameMode renameMode) {
        public RevisionComparison(UUID repositoryId, String base, String head, ComparisonMethod method,
                ComparisonGraphStatus graphStatus, List<String> mergeBases, Optional<Integer> ahead,
                Optional<Integer> behind, ComparisonCommitPage commitPage, List<CommitSnapshot> commits, boolean commitsTruncated,
                Optional<String> diffBase, ComparedFiles files, Optional<String> downloadPatch, ComparisonCopyMode copyMode,
                boolean copyDetectionLimited, Optional<ComparisonPath> path, boolean ignoreWhitespace, CommitDiffContext diffContext,
                ComparisonCommitSide commitSide, Optional<String> ancestor, Optional<LineStatistics> patchLineStats,
                Optional<ComparisonPatchEquivalence> patchEquivalence) {
            this(repositoryId, base, head, method, graphStatus, mergeBases, ahead, behind, commitPage, commits, commitsTruncated,
                    diffBase, files, downloadPatch, copyMode, copyDetectionLimited, path, ignoreWhitespace, diffContext,
                    commitSide, ancestor, patchLineStats, patchEquivalence, ComparisonRenameMode.DETECT);
        }

        public RevisionComparison(UUID repositoryId, String base, String head, ComparisonMethod method,
                ComparisonGraphStatus graphStatus, List<String> mergeBases, Optional<Integer> ahead,
                Optional<Integer> behind, ComparisonCommitPage commitPage, List<CommitSnapshot> commits, boolean commitsTruncated,
                Optional<String> diffBase, ComparedFiles files, Optional<String> downloadPatch, ComparisonCopyMode copyMode,
                boolean copyDetectionLimited, Optional<ComparisonPath> path, boolean ignoreWhitespace, CommitDiffContext diffContext,
                ComparisonCommitSide commitSide, Optional<String> ancestor, Optional<LineStatistics> patchLineStats) {
            this(repositoryId, base, head, method, graphStatus, mergeBases, ahead, behind, commitPage, commits, commitsTruncated,
                    diffBase, files, downloadPatch, copyMode, copyDetectionLimited, path, ignoreWhitespace, diffContext,
                    commitSide, ancestor, patchLineStats, Optional.empty());
        }
        public RevisionComparison(UUID repositoryId, String base, String head, ComparisonMethod method,
                ComparisonGraphStatus graphStatus, List<String> mergeBases, Optional<Integer> ahead,
                Optional<Integer> behind, ComparisonCommitPage commitPage, List<CommitSnapshot> commits, boolean commitsTruncated,
                Optional<String> diffBase, ComparedFiles files, Optional<String> downloadPatch, ComparisonCopyMode copyMode,
                boolean copyDetectionLimited, Optional<ComparisonPath> path, boolean ignoreWhitespace, CommitDiffContext diffContext,
                ComparisonCommitSide commitSide, Optional<String> ancestor) {
            this(repositoryId, base, head, method, graphStatus, mergeBases, ahead, behind, commitPage, commits, commitsTruncated,
                    diffBase, files, downloadPatch, copyMode, copyDetectionLimited, path, ignoreWhitespace, diffContext,
                    commitSide, ancestor, Optional.empty());
        }

        public RevisionComparison(UUID repositoryId, String base, String head, ComparisonMethod method,
                ComparisonGraphStatus graphStatus, Optional<String> mergeBase, Optional<Integer> ahead,
                Optional<Integer> behind, ComparisonCommitPage commitPage, List<CommitSnapshot> commits, boolean commitsTruncated,
                Optional<String> diffBase, ComparedFiles files, Optional<String> downloadPatch, ComparisonCopyMode copyMode,
                boolean copyDetectionLimited, Optional<ComparisonPath> path, boolean ignoreWhitespace) {
            this(repositoryId, base, head, method, graphStatus, mergeBase.stream().toList(), ahead, behind, commitPage, commits, commitsTruncated,
                    diffBase, files, downloadPatch, copyMode, copyDetectionLimited, path, ignoreWhitespace,
                    CommitDiffContext.STANDARD, ComparisonCommitSide.HEAD, Optional.empty());
        }
        public RevisionComparison {
            mergeBases = List.copyOf(mergeBases);
            Objects.requireNonNull(ancestor, "ancestor");
            Objects.requireNonNull(commitPage, "commitPage");
            commits = List.copyOf(commits);
            Objects.requireNonNull(files, "files");
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(diffContext, "diffContext");
            Objects.requireNonNull(commitSide, "commitSide");
            var equivalent = Objects.requireNonNull(patchEquivalence, "patchEquivalence").map(ComparisonPatchEquivalence::commits)
                    .orElseGet(List::of);
            if (!equivalent.isEmpty() && !equivalent.equals(commits.stream().map(CommitSnapshot::objectId)
                    .filter(equivalent::contains).toList())) {
                throw new IllegalArgumentException("Patch equivalence marks must identify commits in the selected page order");
            }
            if (Objects.requireNonNull(patchLineStats, "patchLineStats").isPresent()
                    && (downloadPatch.isEmpty() || diffBase.isEmpty() || files.traversalLimited())) {
                throw new IllegalArgumentException("Patch line totals require a complete comparison patch");
            }
            requireCopyProjection(copyMode, copyDetectionLimited, files);
            requireRenameSelection(renameMode, copyMode);
            if (renameMode == ComparisonRenameMode.OFF && (files.renameDetectionLimited()
                    || files.changes().stream().anyMatch(file -> "RENAME".equals(file.change())))) {
                throw new IllegalArgumentException("A raw comparison cannot contain grouped renames");
            }
        }

        public Optional<String> mergeBase() { return uniqueMergeBase(mergeBases); }

        public List<FileChange> changes() { return files.changes(); }

        public boolean truncated() { return files.truncated(); }

        public Optional<Integer> changedFilesTotal() { return diffBase.flatMap(ignored -> files.total()); }

        public Optional<Integer> previousCommitPage() {
            return commitPage.number() > 1 ? Optional.of(commitPage.number() - 1) : Optional.empty();
        }

        public Optional<Integer> nextCommitPage() {
            var total = commitSide == ComparisonCommitSide.BASE ? behind : ahead;
            if (commitPage.number() == ComparisonCommitPage.MAX_NUMBER
                    || total.orElse(0) <= commitPage.offset() + commits.size()) return Optional.empty();
            return Optional.of(commitPage.number() + 1);
        }
    }

    /** Final non-tag object kind reached by a lightweight or recursively peeled tag. */
    public enum GitObjectKind {
        COMMIT,
        TREE,
        BLOB
    }

    /** The captured Git HEAD for this read. A detached HEAD has a commit and no default branch. */
    public sealed interface RepositoryHead permits SymbolicDefaultRef, DetachedHead {
        default Optional<String> symbolicBranch() {
            return this instanceof SymbolicDefaultRef branch ? Optional.of(branch.exactRef()) : Optional.empty();
        }
    }

    public record DetachedHead(String targetObjectId) implements RepositoryHead {
        public DetachedHead {
            if (!Objects.requireNonNull(targetObjectId, "targetObjectId").matches("[0-9a-f]{40}")) {
                throw new IllegalArgumentException("Detached HEAD requires an exact commit object ID");
            }
        }
    }

    /** Git-authoritative symbolic HEAD state, including a valid unborn local branch. */
    public sealed interface SymbolicDefaultRef extends RepositoryHead permits BornDefaultRef, UnbornDefaultRef {
        String exactRef();
    }

    public record BornDefaultRef(String exactRef, String targetObjectId)
            implements SymbolicDefaultRef {
        public BornDefaultRef {
            exactRef = requireText(exactRef, "exactRef");
            targetObjectId = requireText(targetObjectId, "targetObjectId");
        }
    }

    public record UnbornDefaultRef(String exactRef) implements SymbolicDefaultRef {
        public UnbornDefaultRef {
            exactRef = requireText(exactRef, "exactRef");
        }
    }

    public record LocalBranchRef(
            String exactRef,
            String shortName,
            String targetObjectId) {
        public LocalBranchRef {
            exactRef = requireText(exactRef, "exactRef");
            shortName = requireText(shortName, "shortName");
            targetObjectId = requireText(targetObjectId, "targetObjectId");
        }
    }

    public sealed interface TagTarget permits LightweightTarget, AnnotatedTarget {
        String directObjectId();

        String peeledTargetObjectId();

        GitObjectKind peeledTargetKind();
    }

    public record LightweightTarget(String targetObjectId, GitObjectKind targetKind)
            implements TagTarget {
        public LightweightTarget {
            targetObjectId = requireText(targetObjectId, "targetObjectId");
            Objects.requireNonNull(targetKind, "targetKind");
        }

        @Override
        public String directObjectId() {
            return targetObjectId;
        }

        @Override
        public String peeledTargetObjectId() {
            return targetObjectId;
        }

        @Override
        public GitObjectKind peeledTargetKind() {
            return targetKind;
        }
    }

    public record AnnotatedTarget(
            String tagObjectId,
            String peeledTargetObjectId,
            GitObjectKind peeledTargetKind) implements TagTarget {
        public AnnotatedTarget {
            tagObjectId = requireText(tagObjectId, "tagObjectId");
            peeledTargetObjectId = requireText(peeledTargetObjectId, "peeledTargetObjectId");
            Objects.requireNonNull(peeledTargetKind, "peeledTargetKind");
        }

        @Override
        public String directObjectId() {
            return tagObjectId;
        }
    }

    public record TagRef(String exactRef, String shortName, TagTarget target) {
        public TagRef {
            exactRef = requireText(exactRef, "exactRef");
            shortName = requireText(shortName, "shortName");
            Objects.requireNonNull(target, "target");
        }
    }

    public record BoundedRefPage<T>(List<T> items, int configuredLimit, boolean hasMore) {
        public BoundedRefPage {
            items = List.copyOf(items);
            if (configuredLimit < 1 || items.size() > configuredLimit) {
                throw new IllegalArgumentException("Reference page exceeds its configured limit");
            }
        }
    }

    public record RepositoryRefSnapshot(
            UUID repositoryId,
            RepositoryHead head,
            BoundedRefPage<LocalBranchRef> branches,
            BoundedRefPage<TagRef> tags) {
        public RepositoryRefSnapshot {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(head, "head");
            Objects.requireNonNull(branches, "branches");
            Objects.requireNonNull(tags, "tags");
        }
    }

    public enum BranchDivergenceStatus { EXACT, UNRELATED, LIMIT_EXCEEDED, UNAVAILABLE }

    /** Commit distance from the page's captured default, keyed by the captured branch tip. */
    public record BranchDivergence(BranchDivergenceStatus status, Optional<Integer> ahead, Optional<Integer> behind) {
        public BranchDivergence {
            Objects.requireNonNull(status, "status");
            Objects.requireNonNull(ahead, "ahead");
            Objects.requireNonNull(behind, "behind");
            boolean hasCounts = status == BranchDivergenceStatus.EXACT || status == BranchDivergenceStatus.UNRELATED;
            if (ahead.isPresent() != hasCounts || behind.isPresent() != hasCounts
                    || ahead.orElse(0) < 0 || behind.orElse(0) < 0) {
                throw new IllegalArgumentException("Branch distances disagree with the graph outcome");
            }
        }
    }

    /** The full ID of a uniquely resolved direct commit in one hosted repository. */
    public record ResolvedCommit(UUID repositoryId, String commitId) {
        public ResolvedCommit {
            Objects.requireNonNull(repositoryId, "repositoryId");
            if (!Objects.requireNonNull(commitId, "commitId").matches("[0-9a-f]{40}")) {
                throw new IllegalArgumentException("Expected a full commit object ID");
            }
        }
    }

    /** Selection by a branch tip's reachability from the captured default commit. */
    public enum BranchIntegrationFilter {
        ALL, MERGED, UNMERGED;

        public boolean includes(boolean reachable) {
            return this == ALL || (this == MERGED) == reachable;
        }
    }

    /** A bounded snapshot with the continuation identity for a name search. */
    public record RepositoryRefPage(RepositoryRefSnapshot snapshot, Optional<RefSearchCursor> searchPage,
            java.time.Instant capturedAt, Map<String, BranchDivergence> divergenceByTip, Optional<BranchActivity.Window> activity,
            BranchIntegrationFilter integration) {
        public RepositoryRefPage(RepositoryRefSnapshot snapshot, Optional<RefSearchCursor> searchPage,
                java.time.Instant capturedAt, Map<String, BranchDivergence> divergenceByTip, Optional<BranchActivity.Window> activity) {
            this(snapshot, searchPage, capturedAt, divergenceByTip, activity, BranchIntegrationFilter.ALL);
        }

        public RepositoryRefPage(RepositoryRefSnapshot snapshot, Optional<RefSearchCursor> searchPage,
                java.time.Instant capturedAt, Map<String, BranchDivergence> divergenceByTip) {
            this(snapshot, searchPage, capturedAt, divergenceByTip, Optional.empty());
        }

        public RepositoryRefPage {
            Objects.requireNonNull(snapshot, "snapshot");
            Objects.requireNonNull(searchPage, "searchPage");
            Objects.requireNonNull(capturedAt, "capturedAt");
            divergenceByTip = Map.copyOf(divergenceByTip);
            Objects.requireNonNull(activity, "activity");
            Objects.requireNonNull(integration, "integration");
        }
    }

    /** Metadata and signature data presence from the directly referenced annotated Git tag object. */
    public record TagAnnotation(String message, Optional<java.time.Instant> taggedAt, boolean signaturePresent) {
        public TagAnnotation {
            Objects.requireNonNull(message, "message");
            Objects.requireNonNull(taggedAt, "taggedAt");
        }
    }

    public record TagInventoryEntry(TagRef tag, Optional<TagAnnotation> annotation) {
        public TagInventoryEntry {
            Objects.requireNonNull(tag, "tag");
            Objects.requireNonNull(annotation, "annotation");
            if ((tag.target() instanceof AnnotatedTarget) != annotation.isPresent()) {
                throw new IllegalArgumentException("Only annotated tags have annotation metadata");
            }
        }
    }

    /** Ordering of the captured tag namespace before filtering and paging. */
    public enum TagOrder { NAME, VERSION_DESC, DATE_DESC }

    /** Optional Git reachability and exact-object predicates for the same captured tag window. */
    public record TagObjectSelection(Optional<String> mergedInto, Optional<String> pointsAt) {
        public static final TagObjectSelection ALL = new TagObjectSelection(Optional.empty(), Optional.empty());

        public TagObjectSelection {
            mergedInto.ifPresent(CommitPatch::requireFullCommit);
            pointsAt.ifPresent(object -> {
                if (!object.matches("[0-9a-f]{40}")) throw new IllegalArgumentException("A full Git object ID is required");
            });
        }
    }

    /** One capture of a bounded, tag-only window from Git. */
    public record RepositoryTagPage(UUID repositoryId, BoundedRefPage<TagInventoryEntry> tags,
            RefSearchCursor searchPage, java.time.Instant capturedAt, TagOrder order, TagObjectSelection selection) {
        public RepositoryTagPage(UUID repositoryId, BoundedRefPage<TagInventoryEntry> tags,
                RefSearchCursor searchPage, java.time.Instant capturedAt) {
            this(repositoryId, tags, searchPage, capturedAt, TagOrder.NAME);
        }

        public RepositoryTagPage(UUID repositoryId, BoundedRefPage<TagInventoryEntry> tags,
                RefSearchCursor searchPage, java.time.Instant capturedAt, TagOrder order) {
            this(repositoryId, tags, searchPage, capturedAt, order, TagObjectSelection.ALL);
        }

        public RepositoryTagPage(UUID repositoryId, BoundedRefPage<TagInventoryEntry> tags,
                RefSearchCursor searchPage, java.time.Instant capturedAt, TagOrder order, Optional<String> mergedInto) {
            this(repositoryId, tags, searchPage, capturedAt, order, new TagObjectSelection(mergedInto, Optional.empty()));
        }

        public RepositoryTagPage {
            Objects.requireNonNull(repositoryId, "repositoryId");
            Objects.requireNonNull(tags, "tags");
            Objects.requireNonNull(searchPage, "searchPage");
            Objects.requireNonNull(capturedAt, "capturedAt");
            Objects.requireNonNull(order, "order");
            Objects.requireNonNull(selection, "selection");
            if (selection.mergedInto().isPresent() && tags.items().stream()
                    .anyMatch(entry -> entry.tag().target().peeledTargetKind() != GitObjectKind.COMMIT)) {
                throw new IllegalArgumentException("A reachable tag must target a Git commit");
            }
        }
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
