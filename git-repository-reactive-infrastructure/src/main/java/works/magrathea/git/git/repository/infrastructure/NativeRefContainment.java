package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.eclipse.jgit.lib.Repository;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException;
import works.magrathea.git.git.repository.application.RepositoryBrowsingException.Reason;

/** Runs Git's ref selection over an isolated copy of the admitted direct refs. */
final class NativeRefContainment {
    private static final int MAX_PACKED_REF_BYTES = 1024 * 1024;

    private NativeRefContainment() {}

    static long deadline() {
        return System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
    }

    static <R> List<R> find(Path objects, String commitId, String prefix, List<R> refs,
            Function<R, String> exactName, Function<R, String> directId, int limit, long deadline) throws IOException {
        return select(objects, "--contains=" + commitId, prefix, refs, exactName, directId, limit, deadline, false);
    }

    static <R> List<R> findMerged(Path objects, String commitId, String prefix, List<R> refs,
            Function<R, String> exactName, Function<R, String> directId, long deadline) throws IOException {
        if (refs.isEmpty()) return List.of();
        return select(objects, "--merged=" + commitId, prefix, refs, exactName, directId, refs.size(), deadline, true);
    }

    static <R> List<R> findPointsAt(Path objects, String objectId, String prefix, List<R> refs,
            Function<R, String> exactName, Function<R, String> directId, long deadline) throws IOException {
        if (refs.isEmpty()) return List.of();
        return select(objects, "--points-at=" + objectId, prefix, refs, exactName, directId, refs.size(), deadline, true);
    }

    private static <R> List<R> select(Path objects, String revisionFilter, String prefix, List<R> refs,
            Function<R, String> exactName, Function<R, String> directId, int limit, long deadline,
            boolean inspectDiagnostics) throws IOException {
        Path scratch = Files.createTempDirectory("magrathea-ref-containment-");
        try {
            Path bare = scratch.resolve("history.git");
            Path output = scratch.resolve("refs");
            BoundedNativeGit.run(scratch, output, null, List.of("init", "--bare", "--quiet", "--template=", bare.toString()), deadline);
            var packed = new StringBuilder();
            var candidates = new HashMap<String, R>();
            int bytes = 0;
            for (var ref : refs) {
                String name = exactName.apply(ref);
                String objectId = directId.apply(ref);
                if (!name.startsWith(prefix) || !Repository.isValidRefName(name)
                        || !StandardCharsets.UTF_8.newEncoder().canEncode(name) || !objectId.matches("[0-9a-f]{40}")
                        || candidates.putIfAbsent(name, ref) != null) throw new IOException("Invalid captured Git ref");
                bytes += 42 + name.getBytes(StandardCharsets.UTF_8).length;
                if (bytes > MAX_PACKED_REF_BYTES) throw new BoundedNativeGit.WorkLimit();
                packed.append(objectId).append(' ').append(name).append('\n');
            }
            Files.writeString(bare.resolve("packed-refs"), packed, StandardCharsets.UTF_8);
            var arguments = List.of("--git-dir=" + bare, "--no-replace-objects",
                    "for-each-ref", revisionFilter, "--sort=refname", "--format=%(refname)",
                    "--count=" + limit, prefix.substring(0, prefix.length() - 1));
            if (inspectDiagnostics) {
                Path diagnostics = scratch.resolve("ancestry.stderr");
                try {
                    BoundedNativeGit.run(scratch, output, objects, arguments, deadline, diagnostics);
                } finally {
                    if (Files.exists(diagnostics)) BoundedNativeGit.readDiagnostics(diagnostics, NativeRefContainment::verifySelection);
                }
            } else {
                BoundedNativeGit.run(scratch, output, objects, arguments, deadline);
            }
            var matches = new ArrayList<R>();
            for (String name : Files.readAllLines(output, StandardCharsets.UTF_8)) {
                var ref = candidates.remove(name);
                if (ref == null || matches.size() == limit) throw new IOException("Invalid Git ref selection result");
                matches.add(ref);
            }
            return List.copyOf(matches);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static void verifySelection(String diagnostic) throws IOException {
        if (diagnostic.matches("error: Could not read [0-9a-f]{40}")
                || diagnostic.matches("error: malformed object at '[^']+'")) {
            throw new RepositoryBrowsingException(Reason.SNAPSHOT_OBJECT_UNAVAILABLE, "Required Git ref input is unavailable");
        }
        if (diagnostic.startsWith("error: ") || diagnostic.startsWith("fatal: ")) {
            throw new IOException("Native Git reported incomplete ref selection");
        }
    }
}
