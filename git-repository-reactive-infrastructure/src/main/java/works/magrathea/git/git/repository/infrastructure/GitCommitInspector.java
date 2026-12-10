package works.magrathea.git.git.repository.infrastructure;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.eclipse.jgit.diff.DiffAlgorithm;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffEntry.ChangeType;
import org.eclipse.jgit.diff.RawText;
import org.eclipse.jgit.diff.RawTextComparator;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.PathFilter;
import org.eclipse.jgit.treewalk.filter.TreeFilter;
import works.magrathea.git.git.repository.application.HostedCommitComparison.PathMapping;
import works.magrathea.git.git.repository.application.HostedCommitComparison.ComparisonSide;
import works.magrathea.git.git.repository.application.HostedCommitComparison.VisibleChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.*;

/** Read-scoped JGit projection. All callers run on the hosted read scheduler. */
final class GitCommitInspector {
    static final int MAX_COMMIT_BYTES = 64 * 1024;
    static final int MAX_BLOB_BYTES = 64 * 1024;
    private static final int MAX_CHANGED_PATHS = ComparisonFilePage.SIZE;
    private static final int MAX_VISITED_ENTRIES = 4096;
    private static final int MAX_TREE_BYTES = 512 * 1024;
    private static final int MAX_RENAME_WINDOW = 128;
    private static final int MAX_PATCH_BYTES = 128 * 1024;
    private static final int MAX_NUMBERED_LINES = 2048;

    private GitCommitInspector() {}

    static Optional<CommitMetadata> metadata(RevCommit commit) {
        if (commit.getRawBuffer() == null || commit.getRawBuffer().length > MAX_COMMIT_BYTES) return Optional.empty();
        var author = commit.getAuthorIdent();
        var committer = commit.getCommitterIdent();
        if (author == null || committer == null) return Optional.empty();
        return Optional.of(new CommitMetadata(abbreviate(commit.getShortMessage(), 240),
                abbreviate(author.getName(), 128), author.getWhenAsInstant().toString(),
                abbreviate(committer.getName(), 128), committer.getWhenAsInstant().toString(),
                commit.getRawGpgSignature() != null));
    }

    private static String abbreviate(String value, int limit) {
        return value.codePointCount(0, value.length()) <= limit ? value
                : value.substring(0, value.offsetByCodePoints(0, limit)) + "…";
    }

    static CommitDetail inspect(UUID id, ObjectReader reader, RevWalk walk, Path objects, ObjectId oid,
            CommitDetailQuery query) throws IOException {
        var selected = comparison(reader, walk, oid, query.parentId());
        try {
            var parent = parentTree(reader, walk, selected);
            var head = selected.commit().getTree();
            var captured = captureChanges(reader, parent, head, 0, false, null, MAX_VISITED_ENTRIES);
            var fullFiles = commitPaths(reader, captured);
            var copies = copyView(reader, objects, parent, head, captured, fullFiles, query.copyMode(), TreeFilter.ALL, Optional.empty());
            var displayed = copies.orElse(fullFiles);
            var files = query.fileFilter().map(filter -> filterCommitFiles(displayed, filter)).orElse(displayed);
            var window = fileWindow(files.entries(), query.filePage());
            if (query.filePage().number() > 1 && window.isEmpty()) {
                throw new RepositoryBrowsingException(Reason.COMPARISON_FILE_PAGE_UNAVAILABLE, "The selected commit has no such file page");
            }
            boolean coversWholeDiff = files == fullFiles && !files.traversalLimited() && window.size() == fullFiles.entries().size();
            var binary = classifiedBinaryPaths(reader, objects, parent, head, coversWholeDiff ? captured.entries() : window);
            var visible = new CapturedCommitChanges(window, binary, files.traversalLimited(), files.losslessPaths());
            var comparator = query.ignoreWhitespace() ? RawTextComparator.WS_IGNORE_ALL : RawTextComparator.DEFAULT;
            var delta = visible.materialize(reader, MAX_NUMBERED_LINES, comparator, query.diffContext());
            var generated = CommittedGitAttributes.generatedPaths(reader, parent, head, delta.changes());
            boolean offersPatch = offersCompleteCommitPatch(reader, objects, parent, head, captured, fullFiles,
                    coversWholeDiff ? Optional.of(binary) : Optional.empty());
            var commit = selected.commit();
            var snapshot = new CommitSnapshot(commit.name(), selected.parents(), metadata(commit));
            var page = new ComparedFiles(query.filePage(), delta.changes(), files.observed(), files.traversalLimited(), files.renameDetectionLimited());
            return new CommitDetail(id, snapshot, commit.getFullMessage(), selected.base(), page,
                    Optional.empty(), generated, offersPatch, query.ignoreWhitespace(), query.fileFilter(), query.copyMode(),
                    copies.isEmpty(), query.diffContext());
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw unavailableDiffObject(unavailable);
        }
    }

    private static BrowsableChanges filterCommitFiles(BrowsableChanges files, CommitFileFilter filter) {
        var matches = files.entries().stream().filter(observed -> {
            var entry = observed.entry();
            return observed.exactPath() && (filter.matches(changedPath(entry))
                    || ((entry.getChangeType() == ChangeType.RENAME || entry.getChangeType() == ChangeType.COPY)
                        && filter.matches(entry.getOldPath())));
        }).toList();
        return new BrowsableChanges(matches, matches.size(), files.traversalLimited() || !files.losslessPaths(),
                files.losslessPaths(), files.renameDetectionLimited());
    }

    private static boolean offersCompleteCommitPatch(ObjectReader reader, Path objects, ObjectId parent, ObjectId head,
            ChangedEntries captured, BrowsableChanges files, Optional<Set<String>> knownBinaryPaths) {
        try {
            completeCommitPatch(reader, objects, parent, head, captured, files, knownBinaryPaths);
            return true;
        } catch (IOException | RepositoryBrowsingException unavailable) {
            return false;
        }
    }

    static CommitPatch download(UUID id, ObjectReader reader, RevWalk walk, Path objects, ObjectId oid,
            Optional<String> requestedParent) throws IOException {
        var selected = comparison(reader, walk, oid, requestedParent);
        if (!requestedParent.equals(selected.base())) {
            throw new RepositoryBrowsingException(Reason.INVALID_REF, "Download requires the exact direct parent");
        }
        return new CommitPatch(id, selected.commit().name(), selected.base(), completeCommitPatch(reader, walk, objects, selected));
    }

    static CommitMailboxPatch downloadMailbox(UUID id, ObjectReader reader, RevWalk walk, Path objects, ObjectId oid)
            throws IOException {
        var selected = comparison(reader, walk, oid, Optional.empty());
        if (selected.parents().size() > 1) throw mailboxUnavailable();
        try {
            completeCommitPatch(reader, walk, objects, selected);
        } catch (RepositoryBrowsingException unavailable) {
            if (unavailable.reason() == Reason.COMMIT_PATCH_UNAVAILABLE) throw mailboxUnavailable();
            throw unavailable;
        }
        return new CommitMailboxPatch(id, selected.commit().name(), NativeCommitMailboxPatch.read(objects, oid));
    }

    private static RepositoryBrowsingException mailboxUnavailable() {
        return new RepositoryBrowsingException(Reason.COMMIT_MAILBOX_UNAVAILABLE, "A single-commit Git mailbox patch is unavailable");
    }

    private static String completeCommitPatch(ObjectReader reader, RevWalk walk, Path objects, Comparison selected)
            throws IOException {
        try {
            var parent = parentTree(reader, walk, selected);
            var head = selected.commit().getTree();
            var captured = captureChanges(reader, parent, head, 0, false, null, MAX_VISITED_ENTRIES);
            var files = commitPaths(reader, captured);
            return completeCommitPatch(reader, objects, parent, head, captured, files, Optional.empty());
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw unavailableDiffObject(unavailable);
        }
    }

    private static RepositoryBrowsingException patchTooLarge() {
        return new RepositoryBrowsingException(Reason.COMMIT_PATCH_TOO_LARGE, "The selected Git diff exceeds its download limits");
    }

    private static String completeCommitPatch(ObjectReader reader, Path objects, ObjectId parent, ObjectId head,
            ChangedEntries captured, BrowsableChanges files, Optional<Set<String>> knownBinaryPaths) throws IOException {
        if (files.traversalLimited()) throw patchTooLarge();
        if (!files.losslessPaths() || files.entries().isEmpty()) throw patchUnavailable();
        var binary = knownBinaryPaths.isPresent() ? knownBinaryPaths.get()
                : classifiedBinaryPaths(reader, objects, parent, head, captured.entries());
        return GitPatchWriter.formatComparison(reader, files.entries(), observed -> {
            var entry = observed.entry();
            var patch = patch(reader, entry, MAX_PATCH_BYTES, 0, RawTextComparator.DEFAULT, binary.contains(changedPath(entry)));
            if (patch.status() == PatchStatus.TOO_LARGE) throw patchTooLarge();
            var change = describe(observed, patch);
            if (!change.supportsPatchDownload()) throw patchUnavailable();
            return change;
        }).orElseThrow(GitCommitInspector::patchTooLarge);
    }

    private static RepositoryBrowsingException patchUnavailable() {
        return new RepositoryBrowsingException(Reason.COMMIT_PATCH_UNAVAILABLE, "A full Git diff is unavailable");
    }

    private record Comparison(RevCommit commit, List<String> parents, Optional<String> base) {}

    private static Comparison comparison(ObjectReader reader, RevWalk walk, ObjectId oid, Optional<String> requestedParent)
            throws IOException {
        RevCommit commit = readDiffSelection(reader, walk, oid);
        List<String> parents = Arrays.stream(commit.getParents()).map(RevCommit::name).toList();
        if (requestedParent.isPresent() && !parents.contains(requestedParent.get())) {
            throw new RepositoryBrowsingException(Reason.INVALID_REF, "Comparison requires a direct parent");
        }
        return new Comparison(commit, parents, requestedParent.or(() -> parents.stream().findFirst()));
    }

    private static ObjectId parentTree(ObjectReader reader, RevWalk walk, Comparison selected) throws IOException {
        var base = selected.base();
        if (base.isEmpty()) return null;
        try {
            return readCommit(reader, walk, ObjectId.fromString(base.orElseThrow())).getTree();
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == Reason.INVALID_REF) throw unavailableDiffObject(failure);
            throw failure;
        }
    }

    static RevCommit readDiffSelection(ObjectReader reader, RevWalk walk, ObjectId oid) throws IOException {
        try {
            return readCommit(reader, walk, oid);
        } catch (MissingObjectException missing) {
            throw new RepositoryBrowsingException(Reason.MISSING_OBJECT, "Selected Git commit is unavailable", missing);
        } catch (CorruptObjectException corrupt) {
            throw unavailableDiffObject(corrupt);
        }
    }

    static RepositoryBrowsingException unavailableDiffObject(Throwable failure) {
        return new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                "Required Git comparison object could not be read", failure);
    }

    record TreeDelta(List<FileChange> changes, boolean truncated, boolean losslessPaths) {
        TreeDelta { changes = List.copyOf(changes); }
    }

    record ComparisonTreePage(ComparedFiles files, Optional<String> downloadPatch, boolean copyDetectionLimited) {
        ComparisonTreePage(ComparedFiles files, Optional<String> downloadPatch) { this(files, downloadPatch, false); }
    }

    static ComparisonTreePage comparisonFiles(ObjectReader reader, Path objects, ObjectId baseTree, ObjectId headTree,
            Optional<ComparisonFilePage> requestedPage, boolean downloadAcrossPages, ComparisonCopyMode copyMode,
            ComparisonRenameMode renameMode, Optional<ComparisonPath> path, boolean ignoreWhitespace, CommitDiffContext context) throws IOException {
        var page = requestedPage.orElse(ComparisonFilePage.FIRST);
        if (downloadAcrossPages) {
            return comparisonWithCompletePatch(reader, objects, baseTree, headTree, page, copyMode, renameMode, path, ignoreWhitespace, context);
        }
        var captured = captureChanges(reader, baseTree, headTree, page.offset(), requestedPage.isPresent());
        var binary = classifiedBinaryPaths(reader, objects, baseTree, headTree, captured.entries());
        var files = new ComparedFiles(page, materialize(reader, captured.entries(), 0, RawTextComparator.DEFAULT, binary),
                captured.observed(), captured.limited());
        var delta = new TreeDelta(files.changes(), files.truncated(), captured.losslessPaths());
        var download = requestedPage.isPresent() ? GitPatchWriter.formatComparison(reader, delta) : GitPatchWriter.formatText(reader, delta);
        return new ComparisonTreePage(files, download);
    }

    private static ComparisonTreePage comparisonWithCompletePatch(ObjectReader reader, Path objects, ObjectId baseTree, ObjectId headTree,
            ComparisonFilePage page, ComparisonCopyMode copyMode, ComparisonRenameMode renameMode, Optional<ComparisonPath> path,
            boolean ignoreWhitespace, CommitDiffContext context) throws IOException {
        var scope = path.<TreeFilter>map(value -> PathFilter.create(value.value())).orElse(TreeFilter.ALL);
        var captured = captureChanges(reader, baseTree, headTree, 0, false, null, MAX_VISITED_ENTRIES, scope);
        var regular = browsableChanges(reader, captured, renameMode);
        var copies = copyView(reader, objects, baseTree, headTree, captured, regular, copyMode, scope, path);
        var displayed = copies.orElse(regular);
        var window = fileWindow(displayed.entries(), page);
        var comparator = ignoreWhitespace ? RawTextComparator.WS_IGNORE_ALL : RawTextComparator.DEFAULT;
        var binary = classifiedBinaryPaths(reader, objects, baseTree, headTree, window);
        var changes = materialize(reader, window, MAX_NUMBERED_LINES, comparator, binary, context);
        var files = new ComparedFiles(page, changes, displayed.observed(), displayed.traversalLimited(), displayed.renameDetectionLimited());
        if (regular.traversalLimited() || !regular.losslessPaths() || (page.number() > 1 && window.isEmpty())
                || (path.isPresent() && regular.entries().isEmpty())) {
            return new ComparisonTreePage(files, Optional.empty(), copies.isEmpty());
        }
        if (displayed == regular && window.size() == regular.entries().size()) {
            var exactChanges = ignoreWhitespace || context != CommitDiffContext.STANDARD
                    ? materialize(reader, window, 0, RawTextComparator.DEFAULT, binary) : changes;
            return new ComparisonTreePage(files, GitPatchWriter.formatComparison(reader, new TreeDelta(exactChanges, false, true)),
                    copies.isEmpty());
        }
        return new ComparisonTreePage(files, completeDownload(reader, objects, baseTree, headTree, regular.entries()),
                copies.isEmpty());
    }

    private record BrowsableChanges(List<ObservedEntry> entries, int observed, boolean traversalLimited,
            boolean losslessPaths, boolean renameDetectionLimited) {}

    private static BrowsableChanges browsableChanges(ObjectReader reader, ChangedEntries captured) {
        return browsableChanges(reader, captured, ComparisonRenameMode.DETECT);
    }

    private static BrowsableChanges browsableChanges(ObjectReader reader, ChangedEntries captured, ComparisonRenameMode renameMode) {
        var entries = captured.entries();
        if (renameMode == ComparisonRenameMode.DETECT && !captured.limited()) {
            var candidates = renameCandidates(entries);
            if (hasRenamePair(candidates)) {
                if (captured.losslessPaths() && candidates.size() <= MAX_RENAME_WINDOW) {
                    try {
                        var grouped = detectRenames(reader, entries, candidates, MAX_RENAME_WINDOW);
                        return new BrowsableChanges(grouped, grouped.size(), false, true, false);
                    } catch (IOException unavailable) {
                        // Preserve reads of unaffected file pages when a candidate cannot be inspected.
                    }
                }
                return new BrowsableChanges(entries, captured.observed(), false, captured.losslessPaths(), true);
            }
        }
        return new BrowsableChanges(entries, captured.observed(), captured.limited(), captured.losslessPaths(), false);
    }

    private static Optional<BrowsableChanges> copyView(ObjectReader reader, Path objects, ObjectId baseTree, ObjectId headTree,
            ChangedEntries captured, BrowsableChanges regular, ComparisonCopyMode copyMode, TreeFilter scope,
            Optional<ComparisonPath> path) {
        if (copyMode == ComparisonCopyMode.OFF || baseTree == null) return Optional.of(regular);
        if (captured.limited() || !captured.losslessPaths()) return Optional.empty();
        var entries = captured.entries();
        if (entries.stream().noneMatch(entry -> entry.entry().getChangeType() == ChangeType.ADD)
                || (copyMode == ComparisonCopyMode.CHANGED_SOURCES && entries.stream().noneMatch(entry -> entry.oldMode() != 0))) {
            return Optional.of(regular);
        }
        if (entries.size() > MAX_RENAME_WINDOW) return Optional.empty();
        try {
            Optional<Map<String, PathEntry>> possibleSources = copyMode == ComparisonCopyMode.ALL_SOURCES
                    ? allCopySources(reader, baseTree, scope) : Optional.of(Map.of());
            if (possibleSources.isEmpty()) return Optional.empty();
            var pairs = NativeComparisonCopies.detect(objects, baseTree, headTree, MAX_RENAME_WINDOW, copyMode, path);
            var grouped = applyNativePairs(reader, headTree, entries, pairs, possibleSources.orElseThrow());
            return Optional.of(new BrowsableChanges(grouped, grouped.size(), false, true, false));
        } catch (IOException | BoundedNativeGit.WorkLimit | RepositoryBrowsingException unavailable) {
            return Optional.empty();
        }
    }

    private static Optional<Map<String, PathEntry>> allCopySources(ObjectReader reader, ObjectId baseTree, TreeFilter scope)
            throws IOException {
        if (!admitTree(reader, baseTree)) return Optional.empty();
        var sources = new HashMap<String, PathEntry>();
        int visited = 0;
        try (var walk = new TreeWalk(reader)) {
            walk.addTree(baseTree);
            walk.setFilter(scope);
            while (walk.next()) {
                if (++visited > MAX_VISITED_ENTRIES || walk.getDepth() > 32) return Optional.empty();
                if (walk.isSubtree()) {
                    if (!admitTree(reader, walk.getObjectId(0))) return Optional.empty();
                    walk.enterSubtree();
                    continue;
                }
                var path = walk.getPathString();
                if (sources.size() == MAX_RENAME_WINDOW || walk.getRawPath().length > 4096
                        || !Arrays.equals(walk.getRawPath(), path.getBytes(StandardCharsets.UTF_8))) {
                    return Optional.empty();
                }
                sources.put(path, new PathEntry(walk.getFileMode(0), walk.getObjectId(0).copy()));
            }
        }
        return Optional.of(Map.copyOf(sources));
    }

    private static List<ObservedEntry> applyNativePairs(ObjectReader reader, ObjectId headTree, List<ObservedEntry> entries,
            List<NativeComparisonCopies.Pair> pairs, Map<String, PathEntry> possibleSources) throws IOException {
        var sources = new HashMap<String, ObservedEntry>();
        var additions = new HashMap<String, ObservedEntry>();
        for (var observed : entries) {
            if (observed.oldMode() != 0) sources.put(observed.entry().getOldPath(), observed);
            if (observed.entry().getChangeType() == ChangeType.ADD) additions.put(observed.entry().getNewPath(), observed);
        }
        var renamedSources = new HashSet<String>();
        var pairedDestinations = new HashMap<String, ObservedEntry>();
        for (var pair : pairs) {
            var changed = sources.get(pair.source());
            var destination = additions.get(pair.destination());
            if (destination == null || pair.source().equals(pair.destination()) || pairedDestinations.containsKey(pair.destination())
                    || (pair.kind() == ChangeType.RENAME
                        && (changed == null || changed.entry().getChangeType() != ChangeType.DELETE || !renamedSources.add(pair.source())))) {
                throw invalidPathPair();
            }
            PathEntry source = changed == null
                    ? unchangedCopySource(reader, headTree, pair.source(), possibleSources)
                    : new PathEntry(changed.entry().getOldMode(), changed.entry().getOldId().toObjectId());
            var paired = new PairedDiffEntry(source, destination.entry(), pair);
            int oldMode = changed == null ? source.mode().getBits() : changed.oldMode();
            pairedDestinations.put(pair.destination(), new ObservedEntry(paired, true, oldMode, destination.newMode()));
        }
        return entries.stream()
                .filter(entry -> entry.entry().getChangeType() != ChangeType.DELETE
                        || !renamedSources.contains(entry.entry().getOldPath()))
                .map(entry -> pairedDestinations.getOrDefault(entry.entry().getNewPath(), entry))
                .toList();
    }

    private static PathEntry unchangedCopySource(ObjectReader reader, ObjectId headTree, String path,
            Map<String, PathEntry> possibleSources) throws IOException {
        var source = possibleSources.get(path);
        if (source == null || pathEntry(reader, headTree, path).filter(source::equals).isEmpty()) throw invalidPathPair();
        return source;
    }

    private static IOException invalidPathPair() {
        return new IOException("Git path pairing differs from the captured changes");
    }

    private static final class PairedDiffEntry extends DiffEntry {
        PairedDiffEntry(PathEntry source, DiffEntry destination, NativeComparisonCopies.Pair pair) {
            oldPath = pair.source();
            oldMode = source.mode();
            oldId = source.objectId().abbreviate(40);
            newPath = destination.getNewPath();
            newMode = destination.getNewMode();
            newId = destination.getNewId();
            changeType = pair.kind();
            score = pair.similarity();
        }
    }

    private static List<ObservedEntry> fileWindow(List<ObservedEntry> entries, ComparisonFilePage page) {
        int from = Math.min(page.offset(), entries.size());
        return entries.subList(from, Math.min(from + ComparisonFilePage.SIZE, entries.size()));
    }

    static VisibleChange locateBrowsableChange(ObjectReader reader, Path objects, ObjectId baseTree, ObjectId headTree,
            ComparisonSide side, String path) throws IOException {
        var captured = browsableChanges(reader, captureChanges(reader, baseTree, headTree, 0, false, null, MAX_VISITED_ENTRIES));
        var entries = captured.entries();
        for (int index = 0; index < entries.size(); index++) {
            var observed = entries.get(index);
            String sidePath = side == ComparisonSide.MERGE_BASE ? observed.entry().getOldPath() : observed.entry().getNewPath();
            if (observed.exactPath() && path.equals(sidePath)) {
                var page = new ComparisonFilePage(index / ComparisonFilePage.SIZE + 1);
                var window = fileWindow(entries, page);
                var binary = classifiedBinaryPaths(reader, objects, baseTree, headTree, window);
                var change = materialize(reader, window, 0, RawTextComparator.DEFAULT, binary).get(index - page.offset());
                return new VisibleChange(page, change);
            }
        }
        throw new RepositoryBrowsingException(captured.traversalLimited() ? Reason.COMPARISON_FILE_PAGE_UNAVAILABLE
                : Reason.COMPARISON_PATH_UNCHANGED, "The exact side has no available change in the comparison");
    }

    private static Optional<String> completeDownload(ObjectReader reader, Path objects, ObjectId baseTree, ObjectId headTree,
            List<ObservedEntry> entries) {
        try {
            var binary = classifiedBinaryPaths(reader, objects, baseTree, headTree, entries);
            return GitPatchWriter.formatComparison(reader, entries, observed -> {
                var entry = observed.entry();
                return describe(observed, patch(reader, entry, MAX_PATCH_BYTES, 0, RawTextComparator.DEFAULT,
                        binary.contains(changedPath(entry))));
            });
        } catch (IOException | RepositoryBrowsingException unavailable) {
            // A failed read outside the displayed window withholds the entire download.
            return Optional.empty();
        }
    }

    static ComparisonFilePage comparisonFilePage(ObjectReader reader, ObjectId baseTree, ObjectId headTree, String path) throws IOException {
        var located = captureChanges(reader, baseTree, headTree, 0, true, path.getBytes(StandardCharsets.UTF_8), MAX_CHANGED_PATHS);
        if (located.index() < 0) throw new RepositoryBrowsingException(
                located.limited() ? Reason.COMPARISON_FILE_PAGE_UNAVAILABLE : Reason.COMPARISON_PATH_UNCHANGED,
                "The exact path has no available change in the comparison");
        return new ComparisonFilePage(located.index() / ComparisonFilePage.SIZE + 1);
    }

    static void requireFile(ObjectReader reader, ObjectId root, String path) throws IOException {
        var file = pathEntry(reader, root, path);
        if (file.isPresent()) {
            var entry = file.orElseThrow();
            if (entry.mode() == FileMode.REGULAR_FILE || entry.mode() == FileMode.EXECUTABLE_FILE) {
                reader.getObjectSize(entry.objectId(), Constants.OBJ_BLOB);
                return;
            }
        }
        throw new RepositoryBrowsingException(Reason.MISSING_OBJECT, "Selected Git file does not exist");
    }

    record PathEntry(FileMode mode, ObjectId objectId) {}

    static Optional<PathEntry> pathEntry(ObjectReader reader, ObjectId root, String path) throws IOException {
        var segments = path.split("/");
        if (segments.length > 32) throw new RepositoryBrowsingException(Reason.REQUEST_LIMIT_EXCEEDED, "Git file path exceeds its depth limit");
        ObjectId tree = root;
        for (int index = 0; index < segments.length; index++) {
            if (!admitTree(reader, tree)) {
                throw new RepositoryBrowsingException(Reason.REQUEST_LIMIT_EXCEEDED, "Git file tree exceeds its read limit");
            }
            try (var entry = TreeWalk.forPath(reader, segments[index], tree)) {
                if (entry == null) break;
                var mode = entry.getFileMode(0);
                if (index == segments.length - 1) {
                    return mode == FileMode.TREE ? Optional.empty() : Optional.of(new PathEntry(mode, entry.getObjectId(0).copy()));
                }
                if (mode != FileMode.TREE) break;
                tree = entry.getObjectId(0).copy();
            }
        }
        return Optional.empty();
    }

    static PathMapping findRenamedPath(ObjectReader reader, ObjectId previousTree, ObjectId currentTree, String path) throws IOException {
        var captured = captureChanges(reader, previousTree, currentTree, 0, false, null, MAX_RENAME_WINDOW);
        if (captured.limited() || !captured.losslessPaths()) return PathMapping.NoRename.UNAVAILABLE;
        var entries = captured.entries().stream().map(ObservedEntry::entry).toList();
        return GitRenameDetection.uniqueSuccessor(reader, entries, path);
    }

    private record CapturedCommitChanges(List<ObservedEntry> entries, Set<String> binary, boolean truncated, boolean losslessPaths) {
        TreeDelta materialize(ObjectReader reader, int lineLimit, RawTextComparator comparator, CommitDiffContext context) throws IOException {
            return new TreeDelta(GitCommitInspector.materialize(reader, entries, lineLimit, comparator, binary, context), truncated, losslessPaths);
        }
    }

    private static BrowsableChanges commitPaths(ObjectReader reader, ChangedEntries captured) throws IOException {
        if (captured.limited() || captured.entries().size() > MAX_CHANGED_PATHS) return browsableChanges(reader, captured);
        var entries = captured.entries();
        if (captured.losslessPaths()) {
            var candidates = renameCandidates(entries);
            if (hasRenamePair(candidates)) entries = detectRenames(reader, entries, candidates, MAX_CHANGED_PATHS);
        }
        return new BrowsableChanges(entries, entries.size(), false, captured.losslessPaths(), false);
    }

    private static ChangedEntries captureChanges(ObjectReader reader, ObjectId baseTree, ObjectId headTree,
            int offset, boolean enumerate) throws IOException {
        return captureChanges(reader, baseTree, headTree, offset, enumerate, null, MAX_CHANGED_PATHS);
    }

    private static ChangedEntries captureChanges(ObjectReader reader, ObjectId baseTree, ObjectId headTree,
            int offset, boolean enumerate, byte[] wantedPath, int maximumEntries) throws IOException {
        return captureChanges(reader, baseTree, headTree, offset, enumerate, wantedPath, maximumEntries, TreeFilter.ALL);
    }

    private static ChangedEntries captureChanges(ObjectReader reader, ObjectId baseTree, ObjectId headTree,
            int offset, boolean enumerate, byte[] wantedPath, int maximumEntries, TreeFilter filter) throws IOException {
        if (headTree.equals(baseTree)) return new ChangedEntries(List.of(), 0, false, true);
        try (TreeWalk tree = new TreeWalk(reader)) {
            if (!admitTree(reader, headTree) || (baseTree != null && !admitTree(reader, baseTree))) {
                return new ChangedEntries(List.of(), 0, true, true);
            }
            if (baseTree == null) tree.addTree(new EmptyTreeIterator());
            else tree.addTree(baseTree);
            tree.addTree(headTree);
            tree.setFilter(filter);
            return collectChanges(reader, tree, offset, enumerate, wantedPath, maximumEntries);
        }
    }

    static RevCommit readCommit(ObjectReader reader, RevWalk walk, ObjectId oid) throws IOException {
        admittedCommitBytes(reader, oid);
        return walk.parseCommit(oid);
    }

    static long admittedCommitBytes(ObjectReader reader, ObjectId oid) throws IOException {
        var loader = reader.open(oid);
        if (loader.getType() != Constants.OBJ_COMMIT) {
            throw new RepositoryBrowsingException(Reason.INVALID_REF, "Selected object must be a commit");
        }
        if (loader.getSize() > MAX_COMMIT_BYTES) {
            throw new RepositoryBrowsingException(Reason.REQUEST_LIMIT_EXCEEDED, "Commit metadata exceeds its read limit");
        }
        return loader.getSize();
    }

    private static boolean admitTree(ObjectReader reader, ObjectId tree) throws IOException {
        return reader.getObjectSize(tree, Constants.OBJ_TREE) <= MAX_TREE_BYTES;
    }

    private record ObservedEntry(DiffEntry entry, boolean exactPath, int oldMode, int newMode) {}
    private record ChangedEntries(List<ObservedEntry> entries, int observed, boolean limited, boolean losslessPaths, int index) {
        ChangedEntries(List<ObservedEntry> entries, int observed, boolean limited, boolean losslessPaths) {
            this(entries, observed, limited, losslessPaths, -1);
        }
    }

    private static ChangedEntries collectChanges(ObjectReader reader, TreeWalk tree, int offset, boolean enumerate,
            byte[] wantedPath, int maximumEntries) throws IOException {
        var entries = new ArrayList<ObservedEntry>();
        boolean losslessPaths = true;
        int visits = 0;
        int observed = 0;
        while (tree.next()) {
            if (++visits > MAX_VISITED_ENTRIES || tree.getDepth() > 32) return new ChangedEntries(entries, observed, true, losslessPaths);
            if (tree.getRawMode(0) == tree.getRawMode(1) && tree.idEqual(0, 1)) continue;
            if (tree.isSubtree()) {
                for (int side = 0; side < 2; side++) {
                    if (tree.getFileMode(side).equals(FileMode.TREE) && !admitTree(reader, tree.getObjectId(side))) {
                        return new ChangedEntries(entries, observed, true, losslessPaths);
                    }
                }
                tree.enterSubtree();
                continue;
            }
            if (tree.getRawPath().length > 4096) return new ChangedEntries(entries, observed, true, losslessPaths);
            int index = observed++;
            if (wantedPath != null) {
                if (Arrays.equals(tree.getRawPath(), wantedPath)) return new ChangedEntries(List.of(), observed, false, true, index);
                continue;
            }
            if (entries.size() == maximumEntries) {
                if (!enumerate) return new ChangedEntries(entries, observed, true, losslessPaths);
                continue;
            }
            if (index < offset) continue;
            String path = tree.getPathString();
            boolean exactPath = Arrays.equals(tree.getRawPath(), path.getBytes(StandardCharsets.UTF_8));
            losslessPaths &= exactPath;
            entries.add(new ObservedEntry(new TreeDiffEntry(tree, path), exactPath, tree.getRawMode(0), tree.getRawMode(1)));
        }
        return new ChangedEntries(entries, observed, false, losslessPaths);
    }

    private static final class TreeDiffEntry extends DiffEntry {
        TreeDiffEntry(TreeWalk tree, String path) {
            oldMode = tree.getFileMode(0);
            newMode = tree.getFileMode(1);
            oldId = tree.getObjectId(0).abbreviate(40);
            newId = tree.getObjectId(1).abbreviate(40);
            oldPath = oldMode.getBits() == 0 ? DEV_NULL : path;
            newPath = newMode.getBits() == 0 ? DEV_NULL : path;
            changeType = oldMode.getBits() == 0 ? ChangeType.ADD : newMode.getBits() == 0 ? ChangeType.DELETE : ChangeType.MODIFY;
        }

    }

    private static List<DiffEntry> renameCandidates(List<ObservedEntry> entries) {
        return entries.stream().map(ObservedEntry::entry).filter(entry -> entry.getChangeType() != ChangeType.MODIFY).toList();
    }

    private static boolean hasRenamePair(List<DiffEntry> candidates) {
        return candidates.stream().anyMatch(entry -> entry.getChangeType() == ChangeType.ADD)
                && candidates.stream().anyMatch(entry -> entry.getChangeType() == ChangeType.DELETE);
    }

    private static List<ObservedEntry> detectRenames(ObjectReader reader, List<ObservedEntry> entries,
            List<DiffEntry> candidates, int limit) throws IOException {
        var detector = GitRenameDetection.detector(reader, limit);
        // JGit marks matched inputs in place. Retain the captured additions and deletions for fallback and ordering.
        detector.addAll(candidates.stream().map(GitRenameDetection::copyForDetection).toList());
        var renamedSources = new HashSet<String>();
        var renamedDestinations = new HashMap<String, DiffEntry>();
        for (var entry : detector.compute()) {
            if (entry.getChangeType() == ChangeType.RENAME) {
                renamedSources.add(entry.getOldPath());
                renamedDestinations.put(entry.getNewPath(), entry);
            }
        }
        if (detector.isOverRenameLimit() || renamedSources.isEmpty()) return entries;
        var sourceModes = new HashMap<String, Integer>();
        for (var entry : entries) {
            if (entry.entry().getChangeType() == ChangeType.DELETE) sourceModes.put(entry.entry().getOldPath(), entry.oldMode());
        }
        return entries.stream().filter(observed -> observed.entry().getChangeType() != ChangeType.DELETE
                        || !renamedSources.contains(observed.entry().getOldPath()))
                .map(observed -> {
                    var renamed = renamedDestinations.get(observed.entry().getNewPath());
                    return renamed == null ? observed
                            : new ObservedEntry(renamed, true, sourceModes.get(renamed.getOldPath()), observed.newMode());
                }).toList();
    }

    private static Set<String> classifiedBinaryPaths(ObjectReader reader, Path objects, ObjectId baseTree, ObjectId headTree,
            List<ObservedEntry> entries) throws IOException {
        var paths = new HashSet<String>();
        for (var observed : entries) {
            var entry = observed.entry();
            if (observed.exactPath() && regularOrAbsent(entry.getOldMode()) && regularOrAbsent(entry.getNewMode())
                    && !entry.getOldId().equals(entry.getNewId())) paths.add(changedPath(entry));
        }
        return NativeDiffClassification.binaryPaths(reader, objects, baseTree, headTree, paths);
    }

    private static boolean regularOrAbsent(FileMode mode) {
        return FileMode.MISSING.equals(mode) || FileMode.REGULAR_FILE.equals(mode) || FileMode.EXECUTABLE_FILE.equals(mode);
    }

    private static String changedPath(DiffEntry entry) {
        return entry.getChangeType() == ChangeType.DELETE ? entry.getOldPath() : entry.getNewPath();
    }

    private static List<FileChange> materialize(ObjectReader reader, List<ObservedEntry> entries, int remainingLines,
            RawTextComparator comparator, Set<String> binary) throws IOException {
        return materialize(reader, entries, remainingLines, comparator, binary, CommitDiffContext.STANDARD);
    }

    private static List<FileChange> materialize(ObjectReader reader, List<ObservedEntry> entries, int remainingLines,
            RawTextComparator comparator, Set<String> binary, CommitDiffContext context) throws IOException {
        var changes = new ArrayList<FileChange>(entries.size());
        int remainingBytes = MAX_PATCH_BYTES;
        for (var observed : entries) {
            var entry = observed.entry();
            var patch = patch(reader, entry, remainingBytes, remainingLines, comparator, binary.contains(changedPath(entry)), context);
            remainingBytes -= patch.byteCount();
            remainingLines -= patch.hunks().stream().mapToInt(hunk -> hunk.lines().size()).sum();
            changes.add(describe(observed, patch));
        }
        return changes;
    }

    private static FileChange describe(ObservedEntry observed, Patch patch) {
        var entry = observed.entry();
        var kind = entry.getChangeType();
        String path = kind == ChangeType.DELETE ? entry.getOldPath() : entry.getNewPath();
        var origin = kind == ChangeType.RENAME || kind == ChangeType.COPY
                ? Optional.of(new PathOrigin(entry.getOldPath(), entry.getScore())) : Optional.<PathOrigin>empty();
        return new FileChange(path, kind.name(), observed.oldMode(), observed.newMode(),
                entry.getOldId().name(), entry.getNewId().name(), patch.status(), patch.text(), observed.exactPath(),
                patch.lineStats(), patch.hunks(), origin);
    }

    static FileChange describePatchPart(ObjectReader reader, DiffEntry entry) throws IOException {
        var observed = new ObservedEntry(entry, true, entry.getOldMode().getBits(), entry.getNewMode().getBits());
        return describe(observed, patch(reader, entry, MAX_PATCH_BYTES, 0));
    }

    private record Patch(PatchStatus status, String text, int byteCount, Optional<LineStatistics> lineStats,
            List<NumberedDiffHunk> hunks) {
        Patch(PatchStatus status) { this(status, "", 0, Optional.empty(), List.of()); }
    }

    private static Patch patch(ObjectReader reader, DiffEntry file, int remainingBytes, int remainingLines) throws IOException {
        return patch(reader, file, remainingBytes, remainingLines, RawTextComparator.DEFAULT, false);
    }

    private static Patch patch(ObjectReader reader, DiffEntry file, int remainingBytes, int remainingLines,
            RawTextComparator comparator, boolean classifiedBinary) throws IOException {
        return patch(reader, file, remainingBytes, remainingLines, comparator, classifiedBinary, CommitDiffContext.STANDARD);
    }

    private static Patch patch(ObjectReader reader, DiffEntry file, int remainingBytes, int remainingLines,
            RawTextComparator comparator, boolean classifiedBinary, CommitDiffContext context) throws IOException {
        var oldMode = file.getOldMode();
        var newMode = file.getNewMode();
        if (oldMode.equals(FileMode.GITLINK) || newMode.equals(FileMode.GITLINK)) {
            return new Patch(PatchStatus.GITLINK);
        }
        var before = file.getOldId().toObjectId();
        var after = file.getNewId().toObjectId();
        if (before.equals(after)) {
            var status = switch (file.getChangeType()) {
                case RENAME -> PatchStatus.RENAME_ONLY;
                case COPY -> PatchStatus.COPY_ONLY;
                default -> PatchStatus.MODE_ONLY;
            };
            return new Patch(status, "", 0, Optional.of(new LineStatistics(0, 0)), List.of());
        }
        if (remainingBytes == 0) return new Patch(PatchStatus.TOO_LARGE);
        RawText[] text = { RawText.EMPTY_TEXT, RawText.EMPTY_TEXT };
        var modes = new FileMode[]{oldMode, newMode};
        var ids = new ObjectId[]{before, after};
        for (int side = 0; side < 2; side++) {
            if (modes[side].getBits() == 0) continue;
            var loader = reader.open(ids[side], Constants.OBJ_BLOB);
            if (loader.getSize() > MAX_BLOB_BYTES) return new Patch(PatchStatus.TOO_LARGE);
            if (classifiedBinary) continue;
            byte[] bytes = loader.getBytes(MAX_BLOB_BYTES);
            if (RawText.isBinary(bytes)) return new Patch(PatchStatus.BINARY);
            try {
                StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
            } catch (CharacterCodingException invalid) {
                return new Patch(PatchStatus.BINARY);
            }
            text[side] = new RawText(bytes);
        }
        if (classifiedBinary) return new Patch(PatchStatus.BINARY);
        var bytes = new ByteArrayOutputStream();
        var algorithm = DiffAlgorithm.getAlgorithm(DiffAlgorithm.SupportedAlgorithm.HISTOGRAM);
        var edits = algorithm.diff(comparator, text[0], text[1]);
        List<NumberedDiffHunk> hunks;
        try (var formatter = new NumberedDiffFormatter(bytes, remainingLines)) {
            formatter.setContext(context.lines());
            formatter.format(edits, text[0], text[1]);
            hunks = formatter.numberedHunks();
        }
        if (bytes.size() > remainingBytes) return new Patch(PatchStatus.TOO_LARGE);
        int additions = 0;
        int deletions = 0;
        for (var edit : edits) {
            additions += edit.getLengthB();
            deletions += edit.getLengthA();
        }
        return new Patch(PatchStatus.TEXT, bytes.toString(StandardCharsets.UTF_8), bytes.size(),
                Optional.of(new LineStatistics(additions, deletions)), hunks);
    }
}
