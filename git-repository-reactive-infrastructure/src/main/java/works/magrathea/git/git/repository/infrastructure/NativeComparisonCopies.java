package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.eclipse.jgit.diff.DiffEntry.ChangeType;
import org.eclipse.jgit.lib.ObjectId;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonCopyMode;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonPath;

/** Reads Git's copy and rename pairings for two admitted trees. */
final class NativeComparisonCopies {
    private NativeComparisonCopies() {}

    record Pair(ChangeType kind, String source, String destination, int similarity) {}

    static List<Pair> detect(Path objects, ObjectId baseTree, ObjectId headTree, int limit, ComparisonCopyMode mode,
            Optional<ComparisonPath> path) throws IOException {
        Path scratch = Files.createTempDirectory("magrathea-compare-copies-");
        try {
            Path bare = scratch.resolve("comparison.git");
            Path output = scratch.resolve("pairs");
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()));
            var arguments = new ArrayList<>(List.of("--git-dir=" + bare, "--no-replace-objects", "--literal-pathspecs",
                    "diff-tree", "--name-status", "-z", "-r", "--no-commit-id", "--no-ext-diff", "--no-textconv",
                    "--diff-filter=CR", "-C60%", "-l" + limit));
            if (mode == ComparisonCopyMode.ALL_SOURCES) arguments.add("--find-copies-harder");
            arguments.addAll(List.of(baseTree.name(), headTree.name(), "--"));
            path.map(ComparisonPath::value).ifPresent(arguments::add);
            BoundedNativeGit.run(scratch, output, objects, arguments);
            return parse(Files.readAllBytes(output), limit);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static List<Pair> parse(byte[] bytes, int limit) throws IOException {
        if (bytes.length == 0) return List.of();
        String listing = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString();
        var fields = listing.split("\u0000", -1);
        int count = (fields.length - 1) / 3;
        if (!fields[fields.length - 1].isEmpty() || fields.length % 3 != 1 || count > limit) {
            throw new IOException("Invalid Git path pairing");
        }
        var pairs = new ArrayList<Pair>(count);
        for (int index = 0; index < count * 3; index += 3) {
            String code = fields[index];
            if (!code.matches("[CR][0-9]{1,3}")) throw new IOException("Invalid Git path similarity");
            int similarity = Integer.parseInt(code.substring(1));
            if (similarity < 60 || similarity > 100) throw new IOException("Invalid Git path similarity");
            pairs.add(new Pair(code.charAt(0) == 'C' ? ChangeType.COPY : ChangeType.RENAME,
                    fields[index + 1], fields[index + 2], similarity));
        }
        return List.copyOf(pairs);
    }
}
