package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.lib.ObjectId;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitPatch;

/** Formats one admitted Git commit using its tracked attributes and an isolated Git configuration. */
final class NativeCommitMailboxPatch {
    private NativeCommitMailboxPatch() {}

    static byte[] read(Path objects, ObjectId selected) throws IOException {
        Path scratch = Files.createTempDirectory("commit-mailbox-");
        try {
            Path repository = scratch.resolve("repository.git");
            Path output = scratch.resolve("commit.patch");
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", repository.toString()), deadline);
            BoundedNativeGit.run(scratch, output, objects, List.of("--git-dir=" + repository, "--attr-source=" + selected.name(),
                    "format-patch", "--stdout", "--no-signature", "--binary", "--full-index", "--no-ext-diff",
                    "--no-textconv", "--no-notes", "--root", "-1", selected.name(), "--"), deadline, CommitPatch.MAX_BYTES + 1L);
            byte[] patch = Files.readAllBytes(output);
            if (patch.length == 0) {
                throw new RepositoryBrowsingException(Reason.COMMIT_MAILBOX_UNAVAILABLE, "Git emitted no mailbox patch");
            }
            return patch;
        } catch (BoundedNativeGit.WorkLimit limit) {
            throw new RepositoryBrowsingException(Reason.COMMIT_PATCH_TOO_LARGE, "Git mailbox patch exceeds its download limits", limit);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }
}
