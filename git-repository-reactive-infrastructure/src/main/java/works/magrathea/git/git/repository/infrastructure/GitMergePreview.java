package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.eclipse.jgit.errors.IncorrectObjectTypeException;
import org.eclipse.jgit.lib.AbbreviatedObjectId;
import org.eclipse.jgit.lib.AnyObjectId;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.ObjectLoader;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.merge.MergeStrategy;
import org.eclipse.jgit.merge.ResolveMerger;
import works.magrathea.git.git.repository.application.HostedMergePreview.Findings;
import works.magrathea.git.git.repository.application.HostedMergePreview.Outcome;

/** Request-local object overlay for JGit's RESOLVE merge. All readers share one work budget. */
final class GitMergePreview extends ObjectInserter.Formatter {
    private static final int MAX_OBJECT_BYTES = 2 * 1024 * 1024;
    private static final int MAX_CONFLICT_PATHS = 32;
    private static final int MAX_PATH_BYTES = 4096;
    private long remainingBytes = 16L * 1024 * 1024;
    private int remainingObjects = 4096;
    private final ObjectReader hosted;
    private final Map<ObjectId,ObjectLoader> generated = new HashMap<>();

    private GitMergePreview(ObjectReader hosted) { this.hosted = hosted; }

    static Findings inspect(Repository repository, ObjectId source, ObjectId target) throws IOException {
        try (var reader = repository.newObjectReader(); var objects = new GitMergePreview(reader)) {
            var exact = objects.newReader();
            exact.open(source, Constants.OBJ_COMMIT);
            exact.open(target, Constants.OBJ_COMMIT);
            var merger = (ResolveMerger) MergeStrategy.RESOLVE.newMerger(repository, true);
            merger.setObjectInserter(objects);
            boolean clean = merger.merge(target, source);
            if (merger.getBaseCommitId() == null) return new Findings(Outcome.UNRELATED);
            if (source.equals(merger.getBaseCommitId())) return new Findings(Outcome.ALREADY_INCLUDED);
            if (clean && merger.getResultTreeId() != null) return new Findings(Outcome.CLEAN);
            var conflicts = merger.getUnmergedPaths();
            return conflicts.isEmpty() ? new Findings(Outcome.UNAVAILABLE) : summarizeConflicts(conflicts);
        } catch (Limit exceeded) {
            return new Findings(Outcome.LIMIT_EXCEEDED);
        }
    }

    private static Findings summarizeConflicts(List<String> paths) {
        var visible = new LinkedHashSet<String>();
        boolean truncated = false;
        for (String path : paths) {
            if (visible.contains(path)) continue;
            if (visible.size() == MAX_CONFLICT_PATHS) {
                truncated = true;
                break;
            }
            if (path.getBytes(StandardCharsets.UTF_8).length > MAX_PATH_BYTES) {
                truncated = true;
                continue;
            }
            visible.add(path);
        }
        return new Findings(Outcome.CONFLICT, List.copyOf(visible), truncated);
    }

    private void account(long size) throws Limit {
        if (size < 0 || size > MAX_OBJECT_BYTES || size > remainingBytes || remainingObjects == 0) throw new Limit();
        remainingBytes -= size;
        remainingObjects--;
    }

    @Override
    public ObjectId insert(int type, long length, InputStream input) throws IOException {
        account(length);
        byte[] bytes = input.readNBytes(Math.toIntExact(length));
        if (bytes.length != length) throw new IOException("Incomplete merge object");
        var id = idFor(type, bytes);
        generated.put(id, new ObjectLoader.SmallObject(type, bytes));
        return id;
    }

    @Override public ObjectReader newReader() {
        return new ObjectReader() {
            @Override public ObjectReader newReader() { return GitMergePreview.this.newReader(); }
            @Override public Collection<ObjectId> resolve(AbbreviatedObjectId id) throws IOException {
                if (!id.isComplete()) throw new IOException("Merge preview requires exact object IDs");
                return List.of(id.toObjectId());
            }
            @Override public ObjectLoader open(AnyObjectId id, int type) throws IOException {
                var cached = generated.get(id);
                if (cached != null) {
                    if (type != OBJ_ANY && type != cached.getType()) throw new IncorrectObjectTypeException(id.copy(), type);
                    account(cached.getSize());
                    return cached;
                }
                account(hosted.getObjectSize(id, type));
                return hosted.open(id, type);
            }
            @Override public Set<ObjectId> getShallowCommits() throws IOException { return hosted.getShallowCommits(); }
            @Override public void close() { /* inspect owns the shared hosted reader. */ }
        };
    }

    private static final class Limit extends IOException {}
}
