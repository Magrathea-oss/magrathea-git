package works.magrathea.git.git.repository.infrastructure;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.UUID;
import org.eclipse.jgit.errors.CorruptObjectException;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.internal.storage.file.FileReftableStack;
import org.eclipse.jgit.internal.storage.reftable.MergedReftable;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics.Count;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics.Exact;
import works.magrathea.git.git.repository.application.GitRepositoryStatistics.Unmeasured;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;

final class GitStatisticsReader {
    private static final int MAX_REFS_PER_NAMESPACE = 1024;
    private static final int MAX_COMMITS = 2048;
    private static final int MAX_COMMIT_BYTES = 128 * 1024;
    private static final int MAX_HISTORY_BYTES = 8 * 1024 * 1024;

    private GitStatisticsReader() {}

    static GitRepositoryStatistics read(UUID id, Repository repository) throws IOException {
        File directory = new File(repository.getCommonDirectory(), Constants.REFTABLE);
        var storage = HostedRepositoryStorageReader.measure(repository.getDirectory().toPath());
        // Hold the read-only table stack for this capture so all cursors and HEAD share the same generation.
        try (var stack = new FileReftableStack(directory, null, repository::getConfig);
                var objects = repository.newObjectReader()) {
            MergedReftable table = stack.getMergedReftable();
            var observedAt = Instant.now();
            var head = table.exactRef(Constants.HEAD);
            if (head == null || !head.isSymbolic() || !head.getTarget().getName().startsWith(Constants.R_HEADS)) {
                throw new IOException("Expected a symbolic default branch");
            }
            String branch = head.getTarget().getName();
            var target = table.exactRef(branch);
            if (target != null && (target.isSymbolic() || target.getObjectId() == null)) {
                throw new IOException("Expected a direct local branch");
            }
            ObjectId tip = target == null ? null : target.getObjectId();
            return new GitRepositoryStatistics(id, branch, Optional.ofNullable(tip).map(ObjectId::name), observedAt,
                    countRefs(table, Constants.R_HEADS), countRefs(table, Constants.R_TAGS),
                    tip == null ? Unmeasured.UNBORN : countReachable(objects, tip), storage);
        }
    }

    private static Count countRefs(MergedReftable table, String prefix) throws IOException {
        int count = 0;
        try (var refs = table.seekRefsWithPrefix(prefix)) {
            while (refs.next()) {
                if (++count > MAX_REFS_PER_NAMESPACE) return Unmeasured.LIMIT_REACHED;
            }
        }
        return new Exact(count);
    }

    private static Count countReachable(ObjectReader reader, ObjectId tip) throws IOException {
        try {
            return walkHistory(reader, tip);
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                    "Required Git statistics history could not be read", unavailable);
        }
    }

    private static Count walkHistory(ObjectReader reader, ObjectId tip) throws IOException {
        var pending = new ArrayDeque<ObjectId>();
        var seen = new HashSet<ObjectId>();
        pending.add(tip);
        seen.add(tip);
        long remaining = MAX_HISTORY_BYTES;
        while (!pending.isEmpty()) {
            ObjectId id = pending.removeFirst();
            long size = reader.getObjectSize(id, Constants.OBJ_COMMIT);
            if (size > MAX_COMMIT_BYTES || size > remaining) return Unmeasured.LIMIT_REACHED;
            remaining -= size;
            var commit = RevCommit.parse(reader.open(id, Constants.OBJ_COMMIT).getCachedBytes(MAX_COMMIT_BYTES));
            for (var parent : commit.getParents()) {
                ObjectId parentId = parent.copy();
                if (seen.add(parentId)) {
                    if (seen.size() > MAX_COMMITS) return Unmeasured.LIMIT_REACHED;
                    pending.addLast(parentId);
                }
            }
        }
        return new Exact(seen.size());
    }
}
