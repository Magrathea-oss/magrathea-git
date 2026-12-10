package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectReader;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.MergeCombinedDiff;

/** Reads Git's dense combined diff without loading repository-local configuration or running external converters. */
final class NativeMergeCombinedDiff {
    private static final Pattern UNREADABLE_TREE = Pattern.compile("fatal: unable to read tree \\(([0-9a-f]{40})\\)");
    private static final Pattern UNREADABLE_BLOB = Pattern.compile("fatal: unable to read ([0-9a-f]{40})");

    private NativeMergeCombinedDiff() {}

    static String read(Path objects, ObjectReader reader, ObjectId tree, String commitId) throws IOException {
        Path scratch = Files.createTempDirectory("magrathea-combined-merge-");
        try {
            Path bare = scratch.resolve("merge.git");
            Path output = scratch.resolve("combined.diff");
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()), deadline);
            var command = List.of("--git-dir=" + bare, "--no-replace-objects", "--attr-source=" + commitId,
                    "show", "--cc", "--format=", "--no-color", "--no-ext-diff", "--no-textconv");
            // Name-only output gives the combined candidates even when dense hunks are suppressed.
            var paths = new ArrayList<>(command);
            paths.addAll(List.of("--name-only", "-z", commitId, "--"));
            var diff = new ArrayList<>(command);
            diff.addAll(List.of("--combined-all-paths", "--abbrev=12", commitId, "--"));
            Path diagnostics = scratch.resolve("combined.stderr");
            try {
                BoundedNativeGit.run(scratch, output, objects, paths, deadline, diagnostics);
                CommittedGitAttributes.requireCombinedAttributes(reader, tree, Files.readAllBytes(output), deadline);
                BoundedNativeGit.run(scratch, output, objects, diff, deadline, MergeCombinedDiff.MAX_BYTES + 1L, diagnostics);
            } catch (BoundedNativeGit.CommandFailure failure) {
                BoundedNativeGit.readDiagnostics(diagnostics, line -> verifyObjectDiagnostic(reader, line));
                throw failure;
            }
            String content = Files.readString(output, StandardCharsets.UTF_8);
            if (content.indexOf('\0') >= 0) throw new RepositoryBrowsingException(Reason.NOT_UTF8_TEXT, "Combined diff contains binary text");
            return content;
        } catch (CharacterCodingException invalid) {
            throw new RepositoryBrowsingException(Reason.NOT_UTF8_TEXT, "Combined diff is not UTF-8", invalid);
        } catch (BoundedNativeGit.WorkLimit limit) {
            throw new RepositoryBrowsingException(Reason.REQUEST_LIMIT_EXCEEDED, "Combined diff exceeds its work limit");
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static void verifyObjectDiagnostic(ObjectReader reader, String line) throws IOException {
        var tree = UNREADABLE_TREE.matcher(line);
        var blob = UNREADABLE_BLOB.matcher(line);
        if (tree.matches()) reader.getObjectSize(ObjectId.fromString(tree.group(1)), Constants.OBJ_TREE);
        else if (blob.matches()) reader.getObjectSize(ObjectId.fromString(blob.group(1)), Constants.OBJ_BLOB);
    }
}
