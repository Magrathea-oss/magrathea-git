package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.Completeness;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.HistorySnapshot;

/** A bounded replay of Git's current history traversal from a captured starting object. */
final class GitHistoryWalk {
    private static final int MAXIMUM_EDGES = 4_096;
    private static final long MAXIMUM_BYTES = 8L * 1_024 * 1_024;
    private static final Comparator<RevCommit> ORDER =
            Comparator.comparingInt(RevCommit::getCommitTime).reversed().thenComparing(RevCommit::name);

    private final ObjectReader reader;
    private final RevWalk walk;
    private final Set<ObjectId> scheduled = new HashSet<>();
    private final PriorityQueue<RevCommit> frontier = new PriorityQueue<>(ORDER);
    private long bytes;
    private int edges;

    GitHistoryWalk(ObjectReader reader, RevWalk walk) {
        this.reader = reader;
        reader.setStreamFileThreshold((int) MAXIMUM_BYTES);
        this.walk = walk;
    }

    RevCommit start(ObjectId tip, boolean refTarget) throws IOException {
        try {
            return load(tip);
        } catch (MissingObjectException | IncorrectObjectTypeException unavailable) {
            if (refTarget) throw unavailableHistory(unavailable);
            Reason reason = unavailable instanceof MissingObjectException ? Reason.MISSING_OBJECT : Reason.INVALID_REF;
            throw new RepositoryBrowsingException(reason, "Selected Git commit is unavailable", unavailable);
        } catch (CorruptObjectException corrupt) {
            throw unavailableHistory(corrupt);
        } catch (WorkLimit exhausted) {
            throw new RepositoryBrowsingException(Reason.REQUEST_LIMIT_EXCEEDED, "The history starting object exceeds its read limit");
        }
    }

    Window read(RevCommit tip, int limit, int offset) throws IOException {
        scheduled.add(tip.copy());
        frontier.add(tip);
        var page = new ArrayList<CommitSnapshot>();
        int visited = 0;
        boolean limitReached = false;
        try {
            while (!frontier.isEmpty() && visited < HistorySnapshot.MAXIMUM_GRAPH_COMMITS && page.size() < limit) {
                var commit = frontier.remove();
                if (visited++ >= offset) {
                    page.add(new CommitSnapshot(commit.name(), Arrays.stream(commit.getParents()).map(RevCommit::name).toList(),
                            GitCommitInspector.metadata(commit)));
                }
                enqueueParents(commit);
            }
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw unavailableHistory(unavailable);
        } catch (WorkLimit exhausted) {
            limitReached = true;
        }
        if (offset > 0 && page.isEmpty()) throw new IllegalArgumentException("History cursor is outside the reachable window");
        limitReached |= visited == HistorySnapshot.MAXIMUM_GRAPH_COMMITS && !frontier.isEmpty();
        Completeness completeness = limitReached || !frontier.isEmpty() ? Completeness.TRUNCATED : Completeness.COMPLETE;
        return new Window(List.copyOf(page), completeness, limitReached);
    }

    private void enqueueParents(RevCommit commit) throws IOException {
        edges += commit.getParentCount();
        if (edges > MAXIMUM_EDGES) throw new WorkLimit();
        for (var parent : commit.getParents()) {
            if (scheduled.add(parent.copy())) frontier.add(load(parent));
        }
    }

    private RevCommit load(ObjectId id) throws IOException {
        bytes += reader.open(id, Constants.OBJ_COMMIT).getSize();
        if (bytes > MAXIMUM_BYTES) throw new WorkLimit();
        return walk.parseCommit(id);
    }

    private static RepositoryBrowsingException unavailableHistory(IOException unavailable) {
        return new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                "Required Git history object could not be read", unavailable);
    }

    record Window(List<CommitSnapshot> commits, Completeness completeness, boolean limitReached) {}

    private static final class WorkLimit extends RuntimeException {}
}
