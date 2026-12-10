package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.eclipse.jgit.lib.ObjectId;
import works.magrathea.git.git.repository.application.GitCommitAuthors;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;

/** Runs Git's author grouping with the mailmap from the requested commit. */
final class NativeCommitAuthors {
    private static final long MAX_NANOS = Duration.ofSeconds(6).toNanos();
    private static final Pattern UNREADABLE_COMMIT = Pattern.compile("error: Could not read [0-9a-f]{40}");
    private static final Pattern CORRUPT_LOOSE_OBJECT = Pattern.compile("fatal: loose object [0-9a-f]{40} \\(stored in .*\\) is corrupt");

    private NativeCommitAuthors() {}

    static GitCommitAuthors read(UUID repository, Path objects, String commit) throws IOException {
        int limit = GitCommitAuthors.WINDOW_LIMIT;
        long deadline = System.nanoTime() + MAX_NANOS;
        Path scratch = Files.createTempDirectory("magrathea-commit-authors-");
        try {
            Path bare = scratch.resolve("authors.git");
            Path output = scratch.resolve("report");
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()), deadline);
            String gitDir = "--git-dir=" + bare;
            runObserved(scratch, output, objects, List.of(gitDir, "--no-replace-objects",
                    "rev-list", "--count", "--max-count=" + (limit + 1), commit, "--"), deadline,
                    line -> UNREADABLE_COMMIT.matcher(line).matches());
            int observed = Integer.parseInt(Files.readString(output, StandardCharsets.US_ASCII).strip());
            if (observed < 1 || observed > limit + 1) throw new IOException("Invalid Git history count");

            // Capture the blob itself so both author reads use the observed tree entry.
            runObserved(scratch, output, objects, List.of(gitDir, "--no-replace-objects",
                    "ls-tree", "--format=%(objecttype) %(objectname)", commit, "--", ".mailmap"), deadline,
                    line -> line.equals("fatal: not a tree object"));
            String entry = Files.readString(output, StandardCharsets.US_ASCII).strip();
            String mailmapBlob = entry.startsWith("blob ") ? entry.substring("blob ".length()) : "";
            if (!mailmapBlob.isEmpty() && !ObjectId.isId(mailmapBlob)) throw new IOException("Invalid Git mailmap entry");
            String mailmap = "mailmap.blob=" + mailmapBlob;
            Predicate<String> authorObjects = line -> UNREADABLE_COMMIT.matcher(line).matches()
                    || line.equals("error: unable to read mailmap object at " + mailmapBlob);
            runObserved(scratch, output, objects, List.of(gitDir, "--no-replace-objects",
                    "-c", mailmap, "shortlog", "-sn", "--max-count=" + limit, commit, "--"), deadline, authorObjects);
            var authors = parseAuthors(Files.readString(output, StandardCharsets.UTF_8));
            int sampled = Math.min(observed, limit);
            try {
                runObserved(scratch, output, objects, List.of(gitDir, "--no-replace-objects",
                        "-c", mailmap, "log", "--use-mailmap", "-z", "--format=%ct%x00%aN",
                        "--max-count=" + limit, commit, "--"), deadline, authorObjects);
                var dates = parseDates(Files.readString(output, StandardCharsets.UTF_8), sampled);
                return new GitCommitAuthors(repository, commit, sampled, observed > limit, authors, Optional.of(dates));
            } catch (IOException | IllegalArgumentException | DateTimeException | BoundedNativeGit.WorkLimit
                    | RepositoryBrowsingException unavailable) {
                if (Thread.currentThread().isInterrupted()) throw unavailable;
                return new GitCommitAuthors(repository, commit, sampled, observed > limit, authors, Optional.empty());
            }
        } catch (IllegalArgumentException malformed) {
            throw new IOException("Invalid Git author observation", malformed);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static void runObserved(Path scratch, Path output, Path objects, List<String> arguments, long deadline,
            Predicate<String> unavailableObject) throws IOException {
        Path diagnostics = scratch.resolve("report.stderr");
        BoundedNativeGit.DiagnosticCheck check = line -> {
            if (unavailableObject.test(line) || CORRUPT_LOOSE_OBJECT.matcher(line).matches()) {
                throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE,
                        "Required Git author report object could not be read");
            }
        };
        try {
            BoundedNativeGit.run(scratch, output, objects, arguments, deadline, diagnostics);
        } catch (BoundedNativeGit.CommandFailure failure) {
            BoundedNativeGit.readDiagnostics(diagnostics, check);
            throw failure;
        }
        BoundedNativeGit.readDiagnostics(diagnostics, check);
    }

    private static List<GitCommitAuthors.Author> parseAuthors(String output) throws IOException {
        var authors = new ArrayList<GitCommitAuthors.Author>();
        for (String line : output.split("\n")) {
            if (line.isEmpty()) continue;
            int separator = line.indexOf('\t');
            if (separator < 0 || authors.size() >= GitCommitAuthors.WINDOW_LIMIT) throw new IOException("Invalid Git shortlog window");
            int commits = Integer.parseInt(line.substring(0, separator).strip());
            String name = line.substring(separator + 1);
            if (displayable(name)) authors.add(new GitCommitAuthors.Author(name, commits));
        }
        return authors;
    }

    private static List<GitCommitAuthors.DatedCommit> parseDates(String output, int sampled) throws IOException {
        String[] fields = output.split("\\x00", -1);
        if (fields.length != sampled * 2 + 1 || !fields[fields.length - 1].isEmpty()) {
            throw new IOException("Invalid Git commit date records");
        }
        var dates = new ArrayList<GitCommitAuthors.DatedCommit>(sampled);
        for (int index = 0; index < sampled * 2; index += 2) {
            var time = Instant.ofEpochSecond(Long.parseLong(fields[index]));
            String name = fields[index + 1];
            dates.add(new GitCommitAuthors.DatedCommit(time, displayable(name) ? Optional.of(name) : Optional.empty()));
        }
        return dates;
    }

    private static boolean displayable(String name) {
        return !name.isBlank() && name.codePoints().noneMatch(Character::isISOControl);
    }
}
