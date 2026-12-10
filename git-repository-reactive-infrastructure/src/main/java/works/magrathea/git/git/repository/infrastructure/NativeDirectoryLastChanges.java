package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.DirectoryLastChanges;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.FileSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.TreeEntry;

/** Optional, bounded path history for the current authorized directory window. */
final class NativeDirectoryLastChanges {
    private static final int MAX_PATHS = 64;
    private static final long MAX_NANOS = Duration.ofMillis(1500).toNanos();

    private NativeDirectoryLastChanges() {}

    static DirectoryLastChanges read(Path objects, ObjectReader reader, RevWalk walk, String tip,
            List<TreeEntry> entries, Set<String> exactPaths) {
        var changes = new HashMap<String, CommitSnapshot>();
        if (entries.isEmpty()) return new DirectoryLastChanges(changes, false);
        var commits = new HashMap<String, CommitSnapshot>();
        long deadline = System.nanoTime() + MAX_NANOS;
        boolean limited = entries.size() > MAX_PATHS;
        try {
            Path scratch = Files.createTempDirectory("magrathea-directory-history-");
            try {
                Path bare = scratch.resolve("history.git");
                Path output = scratch.resolve("last-change");
                BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()), deadline);
                for (var entry : entries.subList(0, Math.min(entries.size(), MAX_PATHS))) {
                    String path = entry.path();
                    if (!exactPaths.contains(path) || !FileSearchQuery.openablePath(path)
                            || path.length() > 4096 || path.getBytes(StandardCharsets.UTF_8).length > 4096) {
                        limited = true;
                        continue;
                    }
                    BoundedNativeGit.run(scratch, output, objects, List.of("--git-dir=" + bare, "--no-replace-objects", "--literal-pathspecs",
                            "log", "--no-notes", "--no-show-signature", "--no-decorate", "--no-ext-diff", "--no-textconv",
                            "-1", "--format=%H", tip, "--", path), deadline);
                    String oid = Files.readString(output, StandardCharsets.US_ASCII).strip();
                    if (oid.isEmpty()) continue;
                    if (!ObjectId.isId(oid)) throw new IOException("Invalid Git commit in directory history");
                    var snapshot = commits.get(oid);
                    if (snapshot == null) {
                        var commit = GitCommitInspector.readCommit(reader, walk, ObjectId.fromString(oid));
                        walk.parseBody(commit);
                        snapshot = new CommitSnapshot(commit.name(), Arrays.stream(commit.getParents()).map(RevCommit::name).toList(),
                                GitCommitInspector.metadata(commit));
                        commits.put(oid, snapshot);
                    }
                    changes.put(path, snapshot);
                }
            } finally {
                BoundedNativeGit.removeScratch(scratch);
            }
        } catch (IOException | BoundedNativeGit.WorkLimit | RepositoryBrowsingException unavailable) {
            limited = true;
        }
        return new DirectoryLastChanges(changes, limited);
    }
}
