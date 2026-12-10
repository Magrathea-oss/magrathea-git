package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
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
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchPage;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSearchQuery;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitTraversal;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitTypeFilter;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PathHistoryMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.SearchStatus;

/** One bounded walk per request. An immutable tip makes cursor replay independent of ref movement. */
final class GitCommitSearch {
    private static final int PAGE_VISITS = 128;
    private static final int MAX_VISITS = 2048;
    private static final int MAX_EDGES = 4096;
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final Pattern UNREADABLE_COMMIT = Pattern.compile("error: Could not read ([0-9a-f]{40})");
    private static final Pattern UNREADABLE_TREE = Pattern.compile("fatal: unable to read tree \\(([0-9a-f]{40})\\)");
    private static final Pattern UNREADABLE_BLOB = Pattern.compile("fatal: unable to read ([0-9a-f]{40})");
    private final ObjectReader reader;
    private final RevWalk walk;
    private final Set<ObjectId> scheduled = new HashSet<>();
    private record Candidate(RevCommit commit, long time) {}
    private final PriorityQueue<Candidate> frontier = new PriorityQueue<>(
            Comparator.comparingLong(Candidate::time).reversed().thenComparing(candidate -> candidate.commit().name()));
    private long bytes;
    private int edges;

    GitCommitSearch(ObjectReader reader, RevWalk walk) {
        this.reader = reader;
        reader.setStreamFileThreshold(GitCommitInspector.MAX_COMMIT_BYTES);
        this.walk = walk;
    }

    CommitSearchPage read(UUID repo, ObjectId tip, CommitSearchQuery query) throws IOException {
        int offset = offset(repo, query);
        var matches = new ArrayList<CommitSnapshot>();
        int visited = 0;
        try {
            bytes = selectedCommitBytes(tip);
            scheduled.add(tip);
            enqueue(tip);
            while (!frontier.isEmpty() && visited < MAX_VISITS && visited - offset < PAGE_VISITS
                    && matches.size() < CommitSearchPage.PAGE_SIZE) {
                var commit = frontier.remove().commit();
                if (visited++ >= offset && matches(commit, query)) {
                    matches.add(snapshot(commit));
                }
                int parentCount = query.traversal() == CommitTraversal.FIRST_PARENT
                        ? Math.min(1, commit.getParentCount()) : commit.getParentCount();
                edges += parentCount;
                if (edges > MAX_EDGES) throw new WorkLimit();
                for (int index = 0; index < parentCount; index++) schedule(commit.getParent(index));
            }
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw unavailableHistory(unavailable);
        } catch (WorkLimit exhausted) {
            return new CommitSearchPage(repo, query, matches, SearchStatus.LIMIT_REACHED, Optional.empty());
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() != Reason.REQUEST_LIMIT_EXCEEDED) throw failure;
            return new CommitSearchPage(repo, query, matches, SearchStatus.LIMIT_REACHED, Optional.empty());
        }
        if (offset != 0 && visited <= offset) throw new IllegalArgumentException("Commit search cursor is outside this graph");
        if (frontier.isEmpty()) return new CommitSearchPage(repo, query, matches, SearchStatus.COMPLETE, Optional.empty());
        if (visited == MAX_VISITS) return new CommitSearchPage(repo, query, matches, SearchStatus.LIMIT_REACHED, Optional.empty());
        return new CommitSearchPage(repo, query, matches, SearchStatus.MORE, Optional.of(cursor(repo, query, visited)));
    }

    CommitSearchPage readNativeSelection(UUID repo, ObjectId tip, CommitSearchQuery query, Path objects) throws IOException {
        int offset = offset(repo, query);
        int windowEnd = Math.min(MAX_VISITS, offset + PAGE_VISITS);
        var matches = new ArrayList<CommitSnapshot>();
        try {
            bytes = selectedCommitBytes(tip);
            if (query.excludeCommit().isPresent()) {
                bytes += selectedCommitBytes(ObjectId.fromString(query.excludeCommit().get()));
            }
            var candidates = nativeCandidates(objects, tip, query, windowEnd + 1);
            if (offset != 0 && offset >= candidates.size()) {
                throw new IllegalArgumentException("Commit search cursor is outside this selected history");
            }
            int position = offset;
            while (position < Math.min(windowEnd, candidates.size()) && matches.size() < CommitSearchPage.PAGE_SIZE) {
                var candidate = ObjectId.fromString(candidates.get(position++));
                if (!candidate.equals(tip)) bytes += requiredCommitBytes(candidate);
                if (bytes > MAX_BYTES) throw new WorkLimit();
                var commit = walk.parseCommit(candidate);
                if (matches(commit, query)) matches.add(snapshot(commit));
            }
            if (position == candidates.size()) return new CommitSearchPage(repo, query, matches, SearchStatus.COMPLETE, Optional.empty());
            if (position < MAX_VISITS) {
                return new CommitSearchPage(repo, query, matches, SearchStatus.MORE, Optional.of(cursor(repo, query, position)));
            }
        } catch (MissingObjectException | IncorrectObjectTypeException | CorruptObjectException unavailable) {
            throw unavailableHistory(unavailable);
        } catch (WorkLimit | BoundedNativeGit.WorkLimit exhausted) {
            return new CommitSearchPage(repo, query, matches, SearchStatus.LIMIT_REACHED, Optional.empty());
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() != Reason.REQUEST_LIMIT_EXCEEDED) throw failure;
        }
        return new CommitSearchPage(repo, query, matches, SearchStatus.LIMIT_REACHED, Optional.empty());
    }

    private List<String> nativeCandidates(Path objects, ObjectId tip, CommitSearchQuery query, int limit) throws IOException {
        Path scratch = Files.createTempDirectory("magrathea-commit-search-");
        try {
            Path bare = scratch.resolve("history.git");
            Path output = scratch.resolve("commits");
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()), deadline);
            Path diagnostics = scratch.resolve("commit-search.stderr");
            if (query.patchPattern().isPresent()) {
                validatePatchPattern(scratch, bare, output, diagnostics, deadline, query.patchPattern().get());
            }
            var arguments = new ArrayList<>(List.of("--git-dir=" + bare, "--no-replace-objects", "--literal-pathspecs",
                    "log", "--no-notes", "--no-show-signature", "--no-decorate", "--no-ext-diff", "--no-textconv", "--no-patch",
                    "--format=%H", "--max-count=" + limit));
            if (query.traversal() == CommitTraversal.FIRST_PARENT) arguments.add("--first-parent");
            if (query.pathHistory() == PathHistoryMode.FULL) arguments.add("--full-history");
            if (query.ancestryPath()) arguments.add("--ancestry-path");
            switch (query.commitType()) {
                case MERGES -> arguments.add("--merges");
                case NO_MERGES -> arguments.add("--no-merges");
                case ALL -> { }
            }
            query.changedText().ifPresent(value -> arguments.add("-S" + value));
            query.patchPattern().ifPresent(value -> arguments.add("-G" + value));
            query.changedObject().ifPresent(value -> arguments.add("--find-object=" + value));
            String revision = query.excludeCommit().map(base -> base + ".." + tip.name()).orElseGet(tip::name);
            arguments.addAll(List.of(revision, "--"));
            query.path().ifPresent(arguments::add);
            try {
                BoundedNativeGit.run(scratch, output, objects, arguments, deadline, diagnostics);
            } catch (BoundedNativeGit.CommandFailure failure) {
                BoundedNativeGit.readDiagnostics(diagnostics, this::verifyObjectDiagnostic);
                throw failure;
            }
            BoundedNativeGit.readDiagnostics(diagnostics, this::verifyObjectDiagnostic);
            var lines = Files.readAllLines(output, StandardCharsets.US_ASCII);
            if (lines.size() > limit || lines.stream().anyMatch(line -> !ObjectId.isId(line))
                    || new HashSet<>(lines).size() != lines.size()) {
                throw new IOException("Invalid native Git commit selection");
            }
            return lines;
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static void validatePatchPattern(Path scratch, Path bare, Path output, Path diagnostics, long deadline, String pattern)
            throws IOException {
        // Git can skip compiling -G when the selected path has no diffs. Compile the pattern against a private file first.
        String probe = "pattern-probe";
        Files.writeString(scratch.resolve(probe), "Pattern validation\n", StandardCharsets.US_ASCII);
        var arguments = List.of("--git-dir=" + bare, "--literal-pathspecs", "grep", "--no-index", "--quiet",
                "--extended-regexp", "-e", pattern, "-e", "^", "--", probe);
        try {
            BoundedNativeGit.run(scratch, output, null, arguments, deadline, diagnostics);
        } catch (BoundedNativeGit.CommandFailure failure) {
            BoundedNativeGit.readDiagnostics(diagnostics, line -> {
                if (line.startsWith("fatal: -e option, '")) {
                    throw new RepositoryBrowsingException(Reason.INVALID_CHANGE_PATTERN, "Invalid Git change pattern");
                }
            });
            throw failure;
        }
    }

    private void verifyObjectDiagnostic(String line) throws IOException {
        var commit = UNREADABLE_COMMIT.matcher(line);
        var tree = UNREADABLE_TREE.matcher(line);
        var blob = UNREADABLE_BLOB.matcher(line);
        if (commit.matches()) {
            requireNativeObject(commit.group(1), Constants.OBJ_COMMIT);
        } else if (tree.matches()) {
            requireNativeObject(tree.group(1), Constants.OBJ_TREE);
        } else if (blob.matches()) {
            requireNativeObject(blob.group(1), Constants.OBJ_BLOB);
        }
    }

    private void requireNativeObject(String oid, int type) throws IOException {
        reader.getObjectSize(ObjectId.fromString(oid), type);
        // The subprocess observed an incomplete history even if the object is now readable.
        throw new IOException("Native Git reported an incomplete history search");
    }

    private static CommitSnapshot snapshot(RevCommit commit) {
        return new CommitSnapshot(commit.name(), Arrays.stream(commit.getParents()).map(RevCommit::name).toList(),
                GitCommitInspector.metadata(commit));
    }

    private void schedule(ObjectId id) throws IOException {
        if (!scheduled.add(id)) return;
        bytes += requiredCommitBytes(id);
        if (bytes > MAX_BYTES) throw new WorkLimit();
        enqueue(id);
    }

    private void enqueue(ObjectId id) throws IOException {
        var commit = walk.parseCommit(id);
        var committer = commit.getCommitterIdent();
        long time = committer == null ? commit.getCommitTime() : committer.getWhenAsInstant().getEpochSecond();
        frontier.add(new Candidate(commit, time));
    }

    private long selectedCommitBytes(ObjectId id) throws IOException {
        try {
            return GitCommitInspector.admittedCommitBytes(reader, id);
        } catch (MissingObjectException missing) {
            throw new RepositoryBrowsingException(Reason.MISSING_OBJECT, "Selected Git search commit is unavailable", missing);
        }
    }

    private long requiredCommitBytes(ObjectId id) throws IOException {
        try {
            return GitCommitInspector.admittedCommitBytes(reader, id);
        } catch (RepositoryBrowsingException failure) {
            if (failure.reason() == Reason.INVALID_REF) throw unavailableHistory(failure);
            throw failure;
        }
    }

    private static RepositoryBrowsingException unavailableHistory(Throwable unavailable) {
        return new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                "Required Git history search object could not be read", unavailable);
    }

    private static boolean matches(RevCommit commit, CommitSearchQuery query) {
        var author = commit.getAuthorIdent();
        var day = Optional.ofNullable(commit.getCommitterIdent()).map(identity ->
                identity.getWhenAsInstant().atZone(ZoneOffset.UTC).toLocalDate());
        return query.matches(author == null ? "" : author.getName(), query.message().isPresent() ? commit.getFullMessage() : "", day);
    }

    private static int offset(UUID repo, CommitSearchQuery query) {
        if (query.cursor().isEmpty()) return 0;
        String value = query.cursor().get();
        if (!value.matches("v1-[1-9][0-9]{0,3}-[0-9a-f]{64}")) throw new IllegalArgumentException("Malformed commit search cursor");
        int offset = Integer.parseInt(value.split("-", 3)[1]);
        if (offset >= MAX_VISITS || !value.equals(cursor(repo, query, offset))) {
            throw new IllegalArgumentException("Commit search cursor does not match the query");
        }
        return offset;
    }

    private static String cursor(UUID repo, CommitSearchQuery query, int offset) {
        String identity = String.join("\n", "commit-search-v1", repo.toString(), query.commitId(), query.author().orElse(""),
                query.message().orElse(""), query.since().map(Object::toString).orElse(""),
                query.until().map(Object::toString).orElse(""), Integer.toString(offset));
        if (query.traversal() == CommitTraversal.FIRST_PARENT) identity += "\nfirst-parent";
        if (query.path().isPresent()) identity += "\npath\n" + query.path().get();
        if (query.changedText().isPresent()) identity += "\nchanged-text\n" + query.changedText().get();
        if (query.patchPattern().isPresent()) identity += "\npatch-pattern\n" + query.patchPattern().get();
        if (query.changedObject().isPresent()) identity += "\nchanged-object\n" + query.changedObject().get();
        if (query.commitType() != CommitTypeFilter.ALL) identity += "\ncommit-type\n" + query.commitType().name();
        if (query.excludeCommit().isPresent()) identity += "\nexclude-commit\n" + query.excludeCommit().get();
        if (query.pathHistory() == PathHistoryMode.FULL) identity += "\nfull-path-history";
        if (query.ancestryPath()) identity += "\nancestry-path";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(identity.getBytes(StandardCharsets.UTF_8));
            return "v1-" + offset + "-" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static final class WorkLimit extends RuntimeException {}
}
