package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.BranchIntegrationFilter;

/** Classifies admitted branch tips by reachability from the captured symbolic default. */
final class GitBranchIntegration {
    private static final int MAX_VISITS = 2048;
    private static final int MAX_PARENT_EDGES = 8192;

    private GitBranchIntegration() {}

    static List<Ref> select(ObjectReader reader, Optional<ObjectId> defaultTip, List<Ref> candidates,
            BranchIntegrationFilter filter) throws IOException {
        if (filter == BranchIntegrationFilter.ALL) return candidates;
        if (defaultTip.isEmpty() || candidates.isEmpty()) return List.of();
        try (var walk = new RevWalk(reader)) {
            walk.setRetainBody(false);
            var tips = new HashSet<ObjectId>();
            for (Ref ref : candidates) {
                if (ref.isSymbolic() || ref.getObjectId() == null) {
                    throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "A branch candidate is not a direct Git ref");
                }
                if (tips.add(ref.getObjectId())) GitCommitInspector.readCommit(reader, walk, ref.getObjectId());
            }
            var merged = reachableTips(reader, walk, defaultTip.orElseThrow(), tips);
            return candidates.stream().filter(ref -> filter.includes(merged.contains(ref.getObjectId()))).toList();
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw unavailable(unavailable);
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == Reason.INVALID_REF) throw unavailable(failure);
            if (failure.reason() == Reason.REQUEST_LIMIT_EXCEEDED) throw limit();
            throw failure;
        }
    }

    private static Set<ObjectId> reachableTips(ObjectReader reader, RevWalk walk, ObjectId defaultTip,
            Set<ObjectId> remaining) throws IOException {
        var merged = new HashSet<ObjectId>();
        var pending = new ArrayDeque<RevCommit>();
        var discovered = new HashSet<RevCommit>();
        var root = walk.lookupCommit(defaultTip);
        pending.add(root);
        discovered.add(root);
        int visits = 0;
        int edges = 0;
        while (!pending.isEmpty()) {
            if (++visits > MAX_VISITS) throw limit();
            var commit = GitCommitInspector.readCommit(reader, walk, pending.removeFirst());
            if (remaining.remove(commit)) {
                merged.add(commit);
                if (remaining.isEmpty()) break;
            }
            edges += commit.getParentCount();
            if (edges > MAX_PARENT_EDGES) throw limit();
            for (var parent : commit.getParents()) {
                if (discovered.add(parent)) pending.addLast(parent);
            }
        }
        return merged;
    }

    private static RepositoryBrowsingException limit() {
        return new RepositoryBrowsingException(Reason.BRANCH_INTEGRATION_LIMIT_EXCEEDED, "Branch integration exceeds the bounded Git history");
    }

    private static RepositoryBrowsingException unavailable(Throwable cause) {
        return new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "A required branch integration commit is unavailable", cause);
    }
}
