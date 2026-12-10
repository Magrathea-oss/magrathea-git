package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import works.magrathea.git.git.repository.application.HostedCommitComparison.ComparisonSide;
import works.magrathea.git.git.repository.application.HostedCommitComparison.PathMapping;
import works.magrathea.git.git.repository.application.HostedCommitRange;
import works.magrathea.git.git.repository.application.HostedFileReviewChanges.PathChange;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchDivergence;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchDivergenceStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparedFiles;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCommitSide;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonFilePage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonGraphStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonPatchEquivalence;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LocalBranchRef;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.LineStatistics;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PatchEquivalenceStatus;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparison;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.RevisionComparisonQuery;

/** Bounded, read-scoped traversal of the immutable parent graph and two selected trees. */
final class GitRevisionComparison {
    private static final int MAX_VISITS = 2048;
    private static final int MAX_PARENT_EDGES = 8192;
    private static final int BRANCH_VISITS = 256;
    private static final int BRANCH_PARENT_EDGES = 1024;
    private static final int LINEAR_STEPS_PER_TIP = 64;

    private final ObjectReader reader;
    private final RevWalk walk;
    private final Optional<ComparisonCommitPage> commitPage;
    private final ComparisonCommitSide commitSide;
    private int visits;
    private int edges;
    private int visitLimit = MAX_VISITS;
    private int edgeLimit = MAX_PARENT_EDGES;

    private GitRevisionComparison(ObjectReader reader, RevWalk walk, Optional<ComparisonCommitPage> commitPage) {
        this(reader, walk, commitPage, ComparisonCommitSide.HEAD);
    }

    private GitRevisionComparison(ObjectReader reader, RevWalk walk, Optional<ComparisonCommitPage> commitPage,
            ComparisonCommitSide commitSide) {
        this.reader = reader;
        this.walk = walk;
        this.commitPage = commitPage;
        this.commitSide = commitSide;
    }

    static RevisionComparison compare(UUID id, ObjectReader reader, RevWalk walk, ObjectId baseId,
            ObjectId headId, RevisionComparisonQuery query, Optional<ComparisonFilePage> filePage,
            String containingPath, boolean downloadAcrossPages, Path objects) throws IOException {
        walk.setRetainBody(false);
        var base = GitCommitInspector.readDiffSelection(reader, walk, baseId);
        var head = GitCommitInspector.readDiffSelection(reader, walk, headId);
        try {
            return compareSelected(id, reader, walk, base, head, query, filePage, containingPath, downloadAcrossPages, objects);
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw GitCommitInspector.unavailableDiffObject(unavailable);
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == RepositoryBrowsingException.Reason.INVALID_REF) {
                throw GitCommitInspector.unavailableDiffObject(failure);
            }
            throw failure;
        }
    }

    private static RevisionComparison compareSelected(UUID id, ObjectReader reader, RevWalk walk, RevCommit base,
            RevCommit head, RevisionComparisonQuery query, Optional<ComparisonFilePage> filePage,
            String containingPath, boolean downloadAcrossPages, Path objects) throws IOException {
        var commitPage = query.commitPage();
        var graph = readGraph(reader, walk, base, head, commitPage, query.commitSide());
        var diffBase = query.diffBase(base, graph.mergeBases(), RevCommit::name);
        if (query.ancestor().isPresent() && diffBase.isEmpty()) {
            throw new RepositoryBrowsingException(RepositoryBrowsingException.Reason.COMPARISON_ANCESTOR_UNAVAILABLE,
                    "The comparison could not establish the selected best common ancestor");
        }
        if (containingPath != null) {
            if (diffBase.isEmpty()) throw new RepositoryBrowsingException(RepositoryBrowsingException.Reason.COMPARISON_FILE_PAGE_UNAVAILABLE,
                    "Comparison has no effective base");
            var selected = GitCommitInspector.comparisonFilePage(reader, diffBase.get().getTree(), head.getTree(), containingPath);
            filePage = selected.number() == 1 ? Optional.empty() : Optional.of(selected);
        }
        var treePage = diffBase.isEmpty()
                ? new GitCommitInspector.ComparisonTreePage(new ComparedFiles(filePage.orElse(ComparisonFilePage.FIRST), List.of(), 0, false), Optional.empty())
                : GitCommitInspector.comparisonFiles(reader, objects, diffBase.get().getTree(), head.getTree(), filePage, downloadAcrossPages,
                        query.copyMode(), query.renameMode(), query.path(), query.ignoreWhitespace(), query.diffContext());
        var files = treePage.files();
        if (files.page().number() > 1 && files.changes().isEmpty()) {
            throw new RepositoryBrowsingException(RepositoryBrowsingException.Reason.COMPARISON_FILE_PAGE_UNAVAILABLE,
                    "Comparison file page is unavailable for these trees");
        }
        var patchLineStats = downloadAcrossPages
                ? treePage.downloadPatch().flatMap(GitPatchWriter::summarizeTextLines)
                : Optional.<LineStatistics>empty();
        var equivalence = query.markEquivalentPatches() ? Optional.of(patchEquivalence(base, head, graph, objects))
                : Optional.<ComparisonPatchEquivalence>empty();
        return new RevisionComparison(id, base.name(), head.name(), query.method(), graph.status(),
                graph.mergeBases().stream().map(RevCommit::name).toList(), graph.ahead(), graph.behind(), commitPage, graph.commits(),
                graph.count(query.commitSide()).orElse(0) > graph.commits().size(), diffBase.map(RevCommit::name),
                files, treePage.downloadPatch(), query.copyMode(), treePage.copyDetectionLimited(), query.path(), query.ignoreWhitespace(),
                query.diffContext(), query.commitSide(), query.ancestor(), patchLineStats, equivalence, query.renameMode());
    }

    private static ComparisonPatchEquivalence patchEquivalence(RevCommit base, RevCommit head, Graph graph, Path objects) {
        if (graph.status() == ComparisonGraphStatus.LIMIT_EXCEEDED) {
            return new ComparisonPatchEquivalence(PatchEquivalenceStatus.LIMIT_EXCEEDED, List.of());
        }
        int ahead = graph.ahead().orElseThrow();
        int behind = graph.behind().orElseThrow();
        if (ahead == 0 || behind == 0) return new ComparisonPatchEquivalence(PatchEquivalenceStatus.AVAILABLE, List.of());
        return NativeComparisonPatchEquivalence.read(objects, base, head, ahead + behind, graph.commits());
    }

    static HostedCommitRange.Window readHeadOnly(UUID id, ObjectReader reader, RevWalk walk, ObjectId baseId,
            ObjectId headId, ComparisonCommitPage page) throws IOException {
        walk.setRetainBody(false);
        var base = GitCommitInspector.readCommit(reader, walk, baseId);
        var head = GitCommitInspector.readCommit(reader, walk, headId);
        var graph = readGraph(reader, walk, base, head, page, ComparisonCommitSide.HEAD);
        return new HostedCommitRange.Window(id, base.name(), head.name(), page, graph.ahead(), graph.commits());
    }

    static boolean establishesAncestry(ObjectReader reader, RevWalk walk, ObjectId original, ObjectId current) throws IOException {
        walk.setRetainBody(false);
        var base = GitCommitInspector.readCommit(reader, walk, original);
        var head = GitCommitInspector.readCommit(reader, walk, current);
        var graph = new GitRevisionComparison(reader, walk, Optional.empty()).graph(base, head);
        return graph.status() == ComparisonGraphStatus.COMPLETE && graph.mergeBase().filter(base::equals).isPresent();
    }

    static PathChange recordedPathChange(ObjectReader reader, RevWalk walk, ObjectId target, ObjectId head, String path)
            throws IOException {
        walk.setRetainBody(false);
        var base = GitCommitInspector.readCommit(reader, walk, target);
        var source = GitCommitInspector.readCommit(reader, walk, head);
        var graph = new GitRevisionComparison(reader, walk, Optional.empty()).graph(base, source);
        if (graph.status() != ComparisonGraphStatus.COMPLETE || graph.mergeBase().isEmpty()) return PathChange.UNAVAILABLE;
        var common = GitCommitInspector.readCommit(reader, walk, graph.mergeBase().orElseThrow());
        var before = GitCommitInspector.pathEntry(reader, common.getTree(), path);
        var after = GitCommitInspector.pathEntry(reader, source.getTree(), path);
        return before.equals(after) ? PathChange.UNCHANGED : PathChange.CHANGED;
    }

    static PathMapping findRenamedPath(ObjectReader reader, RevWalk walk, ObjectId original, ObjectId target,
            ObjectId head, ComparisonSide side, String path) throws IOException {
        walk.setRetainBody(false);
        var previous = GitCommitInspector.readCommit(reader, walk, original);
        var current = GitCommitInspector.readCommit(reader, walk, head);
        if (side == ComparisonSide.MERGE_BASE) {
            var targetCommit = GitCommitInspector.readCommit(reader, walk, target);
            var graph = new GitRevisionComparison(reader, walk, Optional.empty()).graph(targetCommit, current);
            if (graph.status() != ComparisonGraphStatus.COMPLETE || graph.mergeBase().isEmpty()) return PathMapping.NoRename.UNAVAILABLE;
            current = GitCommitInspector.readCommit(reader, walk, graph.mergeBase().orElseThrow());
        }
        if (previous.equals(current)) return PathMapping.NoRename.ABSENT;
        var ancestry = new GitRevisionComparison(reader, walk, Optional.empty()).graph(previous, current);
        if (ancestry.status() != ComparisonGraphStatus.COMPLETE || ancestry.mergeBase().filter(previous::equals).isEmpty()) {
            return PathMapping.NoRename.UNAVAILABLE;
        }
        return GitCommitInspector.findRenamedPath(reader, previous.getTree(), current.getTree(), path);
    }

    private static Graph readGraph(ObjectReader reader, RevWalk walk, RevCommit base, RevCommit head,
            ComparisonCommitPage page, ComparisonCommitSide side) throws IOException {
        var graph = new GitRevisionComparison(reader, walk, Optional.of(page), side).graph(base, head);
        if (page.number() > 1 && graph.commits().isEmpty()) {
            throw new RepositoryBrowsingException(RepositoryBrowsingException.Reason.COMPARISON_PAGE_UNAVAILABLE,
                    "Comparison commit page is unavailable for this graph");
        }
        return graph;
    }

    static Map<String, BranchDivergence> branchDistances(ObjectReader reader, String baseId,
            List<LocalBranchRef> branches) throws IOException {
        try (var walk = new RevWalk(reader)) {
            walk.setRetainBody(false);
            var traversal = new GitRevisionComparison(reader, walk, Optional.empty());
            var base = walk.lookupCommit(ObjectId.fromString(baseId));
            var distances = new HashMap<String, BranchDivergence>();
            for (var branch : branches) {
                String tip = branch.targetObjectId();
                if (distances.containsKey(tip)) continue;
                var head = walk.lookupCommit(ObjectId.fromString(tip));
                distances.put(tip, traversal.branchDistance(base, head));
            }
            return Map.copyOf(distances);
        }
    }

    private BranchDivergence branchDistance(RevCommit base, RevCommit head) throws IOException {
        visitLimit = Math.min(MAX_VISITS, visits + BRANCH_VISITS);
        edgeLimit = Math.min(MAX_PARENT_EDGES, edges + BRANCH_PARENT_EDGES);
        try {
            var graph = graph(base, head);
            var status = switch (graph.status()) {
                case COMPLETE, MULTIPLE_BASES -> BranchDivergenceStatus.EXACT;
                case UNRELATED -> BranchDivergenceStatus.UNRELATED;
                case LIMIT_EXCEEDED -> BranchDivergenceStatus.LIMIT_EXCEEDED;
            };
            return new BranchDivergence(status, graph.ahead(), graph.behind());
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException invalidGraph) {
            return new BranchDivergence(BranchDivergenceStatus.UNAVAILABLE, Optional.empty(), Optional.empty());
        }
    }

    private record Graph(ComparisonGraphStatus status, List<RevCommit> mergeBases,
            Optional<Integer> ahead, Optional<Integer> behind, List<CommitSnapshot> commits) {
        Optional<RevCommit> mergeBase() {
            return mergeBases.size() == 1 ? Optional.of(mergeBases.getFirst()) : Optional.empty();
        }

        Optional<Integer> count(ComparisonCommitSide side) {
            return side == ComparisonCommitSide.BASE ? behind : ahead;
        }

    }

    private Graph graph(RevCommit base, RevCommit head) throws IOException {
        if (base.equals(head)) {
            return new Graph(ComparisonGraphStatus.COMPLETE, List.of(base), Optional.of(0), Optional.of(0), List.of());
        }
        var recent = recentLinearDivergence(base, head);
        if (recent.isPresent()) return recent.get();
        var left = new LinkedHashSet<RevCommit>();
        var right = new LinkedHashSet<RevCommit>();
        if (!collectAncestors(base, left) || !collectAncestors(head, right)) {
            return new Graph(ComparisonGraphStatus.LIMIT_EXCEEDED, List.of(), Optional.empty(), Optional.empty(), List.of());
        }
        var common = new HashSet<>(left);
        common.retainAll(right);
        var best = new HashSet<>(common);
        // Every ancestor of a common commit is also common. Removing immediate parents
        // of every common commit therefore leaves exactly the maximal common ancestors.
        for (var commit : common) {
            for (var parent : commit.getParents()) best.remove(parent);
        }
        var status = switch (best.size()) {
            case 0 -> ComparisonGraphStatus.UNRELATED;
            case 1 -> ComparisonGraphStatus.COMPLETE;
            default -> ComparisonGraphStatus.MULTIPLE_BASES;
        };
        left.removeAll(common);
        right.removeAll(common);
        return completedGraph(status, best.stream().sorted(Comparator.comparing(RevCommit::name)).toList(),
                left, right);
    }

    // Two single-parent prefixes that meet prove both exclusive sets, even when
    // the shared commit has many ancestors. Never follow a merge as a linear step.
    private Optional<Graph> recentLinearDivergence(RevCommit base, RevCommit head) throws IOException {
        var left = new LinkedHashSet<RevCommit>();
        var right = new LinkedHashSet<RevCommit>();
        left.add(base);
        right.add(head);
        RevCommit leftTip = base;
        RevCommit rightTip = head;
        for (int n = 0; n < LINEAR_STEPS_PER_TIP && (leftTip != null || rightTip != null); n++) {
            leftTip = advanceLinear(leftTip, left);
            if (leftTip != null && right.contains(leftTip)) return Optional.of(linearResult(left, right, leftTip));
            rightTip = advanceLinear(rightTip, right);
            if (rightTip != null && left.contains(rightTip)) return Optional.of(linearResult(left, right, rightTip));
        }
        return Optional.empty();
    }

    private RevCommit advanceLinear(RevCommit tip, Set<RevCommit> reached) throws IOException {
        if (tip == null) return null;
        var commit = readGraphNode(tip);
        if (commit == null || commit.getParentCount() != 1) return null;
        RevCommit parent = commit.getParent(0);
        reached.add(parent);
        return parent;
    }

    private Graph linearResult(Set<RevCommit> left, Set<RevCommit> right, RevCommit common) throws IOException {
        var mergeBase = commitPage.isPresent() ? GitCommitInspector.readCommit(reader, walk, common) : common;
        var headOnly = right.stream().takeWhile(commit -> !commit.equals(common)).toList();
        var baseOnly = left.stream().takeWhile(commit -> !commit.equals(common)).toList();
        return completedGraph(ComparisonGraphStatus.COMPLETE, List.of(mergeBase), baseOnly, headOnly);
    }

    private Graph completedGraph(ComparisonGraphStatus status, List<RevCommit> mergeBases,
            Collection<RevCommit> baseOnly, Collection<RevCommit> headOnly) throws IOException {
        var ahead = Optional.of(headOnly.size());
        var behind = Optional.of(baseOnly.size());
        if (commitPage.isEmpty()) {
            return new Graph(status, mergeBases, ahead, behind, List.of());
        }
        var commits = new ArrayList<CommitSnapshot>();
        var page = commitPage.orElseThrow();
        var window = commitSide == ComparisonCommitSide.BASE ? dateOrderedWindow(baseOnly, page)
                : headOnly.stream().skip(page.offset()).limit(ComparisonCommitPage.SIZE).toList();
        for (var commit : window) {
            walk.parseBody(commit);
            commits.add(new CommitSnapshot(commit.name(), Arrays.stream(commit.getParents()).map(RevCommit::name).toList(),
                    GitCommitInspector.metadata(commit)));
            commit.disposeBody();
        }
        return new Graph(status, mergeBases, ahead, behind, commits);
    }

    private record QueuedCommit(RevCommit commit, int addedAt) {}

    private static List<RevCommit> dateOrderedWindow(Collection<RevCommit> exclusive, ComparisonCommitPage page) {
        if (exclusive.isEmpty()) return List.of();
        var pending = new PriorityQueue<>(Comparator.<QueuedCommit>comparingInt(entry -> entry.commit().getCommitTime())
                .reversed().thenComparingInt(QueuedCommit::addedAt));
        var unqueued = new HashSet<>(exclusive);
        var tip = exclusive.iterator().next();
        unqueued.remove(tip);
        pending.add(new QueuedCommit(tip, 0));
        var window = new ArrayList<RevCommit>(ComparisonCommitPage.SIZE);
        // Match rev-list's date-based queue, preserving discovery order for timestamp ties.
        for (int index = 0, sequence = 1; !pending.isEmpty() && window.size() < ComparisonCommitPage.SIZE; index++) {
            var commit = pending.remove().commit();
            if (index >= page.offset()) window.add(commit);
            for (var parent : commit.getParents()) {
                if (unqueued.remove(parent)) pending.add(new QueuedCommit(parent, sequence++));
            }
        }
        return window;
    }

    private RevCommit readGraphNode(RevCommit id) throws IOException {
        if (visits >= visitLimit || (commitPage.isEmpty() && edges >= edgeLimit)) return null;
        visits++;
        try {
            var commit = GitCommitInspector.readCommit(reader, walk, id);
            edges += commit.getParentCount();
            return edges > edgeLimit ? null : commit;
        } catch (RepositoryBrowsingException error) {
            if (error.reason() == RepositoryBrowsingException.Reason.REQUEST_LIMIT_EXCEEDED) return null;
            throw error;
        }
    }

    private boolean collectAncestors(RevCommit tip, Set<RevCommit> reached) throws IOException {
        var pending = new ArrayDeque<RevCommit>();
        pending.add(tip);
        reached.add(tip);
        while (!pending.isEmpty()) {
            var commit = readGraphNode(pending.removeFirst());
            if (commit == null) return false;
            for (var parent : commit.getParents()) {
                if (reached.add(parent)) pending.addLast(parent);
            }
        }
        return true;
    }

}
