package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.eclipse.jgit.lib.ObjectId;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.CommitSnapshot;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.ComparisonPatchEquivalence;
import works.magrathea.git.git.repository.application.RepositoryBrowsingResults.PatchEquivalenceStatus;

/** Reads native Git's equivalence marks on an admitted symmetric difference. */
final class NativeComparisonPatchEquivalence {
    private static final int RECORD_BYTES = 42;
    private NativeComparisonPatchEquivalence() {}

    static ComparisonPatchEquivalence read(Path objects, ObjectId base, ObjectId head, int expectedCount,
            List<CommitSnapshot> window) {
        try {
            Path scratch = Files.createTempDirectory("comparison-equivalence-");
            try {
                Path repository = scratch.resolve("repository.git");
                Path output = scratch.resolve("commits");
                Path diagnostics = scratch.resolve("diagnostics");
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
                BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", repository.toString()), deadline);
                BoundedNativeGit.run(scratch, output, objects, List.of("--git-dir=" + repository, "--no-replace-objects",
                        "rev-list", "--cherry-mark", base.name() + "..." + head.name(), "--"),
                        deadline, (long) expectedCount * RECORD_BYTES + 1, diagnostics);
                if (Files.size(diagnostics) != 0) return unavailable();
                return marksForPage(Files.readAllLines(output), expectedCount, window);
            } finally {
                BoundedNativeGit.removeScratch(scratch);
            }
        } catch (BoundedNativeGit.WorkLimit limit) {
            return new ComparisonPatchEquivalence(PatchEquivalenceStatus.LIMIT_EXCEEDED, List.of());
        } catch (IOException unavailable) {
            return unavailable();
        }
    }

    private static ComparisonPatchEquivalence marksForPage(List<String> lines, int expectedCount, List<CommitSnapshot> window) {
        if (lines.size() != expectedCount) return unavailable();
        var commits = new HashSet<String>();
        var equivalent = new HashSet<String>();
        for (String line : lines) {
            if (line.length() != RECORD_BYTES - 1 || (line.charAt(0) != '=' && line.charAt(0) != '+')) return unavailable();
            String oid = line.substring(1);
            if (!ObjectId.isId(oid) || !commits.add(oid)) return unavailable();
            if (line.charAt(0) == '=') equivalent.add(oid);
        }
        if (window.stream().map(CommitSnapshot::objectId).anyMatch(oid -> !commits.contains(oid))) return unavailable();
        return new ComparisonPatchEquivalence(PatchEquivalenceStatus.AVAILABLE,
                window.stream().map(CommitSnapshot::objectId).filter(equivalent::contains).toList());
    }

    private static ComparisonPatchEquivalence unavailable() {
        return new ComparisonPatchEquivalence(PatchEquivalenceStatus.UNAVAILABLE, List.of());
    }
}
