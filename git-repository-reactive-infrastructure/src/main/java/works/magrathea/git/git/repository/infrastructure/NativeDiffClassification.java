package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;

/** Resolves binary diff decisions with native Git and the captured head's attribute context. */
final class NativeDiffClassification {
    private static final String EMPTY_TREE = "4b825dc642cb6eb9a060e54bf8d69288fbee4904";
    private static final int MAX_PATH_ARGUMENT_BYTES = 96 * 1024;
    private static final Pattern UNREADABLE_BLOB = Pattern.compile("fatal: unable to read ([0-9a-f]{40})");

    private NativeDiffClassification() {}

    static Set<String> binaryPaths(ObjectReader reader, Path objects, ObjectId base, ObjectId head, Set<String> paths)
            throws IOException {
        if (!CommittedGitAttributes.mayHaveComparisonRules(reader, head, paths)) return Set.of();
        Path scratch = Files.createTempDirectory("magrathea-diff-attributes-");
        Path bare = scratch.resolve("attributes.git");
        Path output = scratch.resolve("numstat");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
        try {
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()), deadline);
            var command = List.of("--git-dir=" + bare, "--no-replace-objects", "--literal-pathspecs",
                    "--attr-source=" + head.name(), "-c", "core.attributesfile=/dev/null", "diff-tree", "-r",
                    "--no-commit-id", "--no-renames", "--no-ext-diff", "--no-textconv", "--numstat", "-z",
                    base == null ? EMPTY_TREE : base.name(), head.name(), "--");
            return readBatches(reader, scratch, output, objects, command, paths, deadline);
        } catch (BoundedNativeGit.WorkLimit limited) {
            throw new RepositoryBrowsingException(Reason.REQUEST_LIMIT_EXCEEDED, "Native diff classification reached its limits");
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static Set<String> readBatches(ObjectReader reader, Path scratch, Path output, Path objects, List<String> command,
            Set<String> paths, long deadline) throws IOException {
        var binary = new HashSet<String>();
        var arguments = new ArrayList<>(command);
        int pathBytes = 0;
        for (String path : paths.stream().sorted().toList()) {
            int byteLength = path.getBytes(StandardCharsets.UTF_8).length + 1;
            if (pathBytes + byteLength > MAX_PATH_ARGUMENT_BYTES) {
                readBatch(reader, scratch, output, objects, arguments, paths, binary, deadline);
                arguments = new ArrayList<>(command);
                pathBytes = 0;
            }
            arguments.add(path);
            pathBytes += byteLength;
        }
        readBatch(reader, scratch, output, objects, arguments, paths, binary, deadline);
        return Set.copyOf(binary);
    }

    private static void readBatch(ObjectReader reader, Path scratch, Path output, Path objects, List<String> arguments,
            Set<String> paths, Set<String> binary, long deadline) throws IOException {
        Path diagnostics = scratch.resolve("numstat.stderr");
        try {
            BoundedNativeGit.run(scratch, output, objects, arguments, deadline, diagnostics);
        } catch (BoundedNativeGit.CommandFailure failure) {
            BoundedNativeGit.readDiagnostics(diagnostics, line -> {
                var unavailable = UNREADABLE_BLOB.matcher(line);
                if (unavailable.matches()) reader.getObjectSize(ObjectId.fromString(unavailable.group(1)), Constants.OBJ_BLOB);
            });
            throw failure;
        }
        for (String record : Files.readString(output, StandardCharsets.UTF_8).split("\\x00")) {
            if (record.startsWith("-\t-\t")) {
                String path = record.substring(4);
                if (paths.contains(path)) binary.add(path);
            }
        }
    }
}
