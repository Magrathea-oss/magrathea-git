package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.GitBundleInspection.AdvertisedRef;
import works.magrathea.git.git.repository.application.GitBundleSourceCapture;

/** Captures native source evidence and publishes only the verified bundle. */
public final class NativeGitBundleSourceCapture implements GitBundleSourceCapture, AutoCloseable {
    private static final int MAX_ADVERTISED_REFS = 10_000;
    private final Scheduler worker = Schedulers.newBoundedElastic(1, 4, "git-bundle-source-capture");

    @Override
    public Mono<CapturedBundle> capture(Path repository, Path destination, Path scratchParent) {
        return Mono.fromCallable(() -> captureSource(repository, destination, scratchParent)).subscribeOn(worker);
    }

    private static CapturedBundle captureSource(Path repository, Path destination, Path scratchParent) throws IOException {
        Path source = repository.toRealPath();
        Path parent = destination.getParent();
        if (parent == null || !Files.isDirectory(parent) || !Files.isDirectory(source)
                || !Files.isDirectory(scratchParent, LinkOption.NOFOLLOW_LINKS)
                || Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Expected a source repository and a new bundle path in an existing directory");
        }
        Path publicationParent = parent.toRealPath();
        Path verificationRoot = scratchParent.toRealPath();
        Path queries = Files.createTempDirectory("magrathea-bundle-source-");
        try {
            long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(5);
            requireRepositoryRoot(source, queries, deadline);
            requireOutsideMetadata(source, queries, deadline, publicationParent, verificationRoot);
            var before = snapshot(source, queries, deadline);
            return publishCapture(source, publicationParent.resolve(destination.getFileName()), verificationRoot,
                    queries, before, deadline);
        } finally {
            BoundedNativeGit.removeScratch(queries);
        }
    }

    private static CapturedBundle publishCapture(Path source, Path destination, Path verificationRoot, Path queries,
            Snapshot before, long deadline) throws IOException {
        Path work = Files.createTempDirectory(destination.getParent(), "magrathea-bundle-capture-");
        try {
            Path staged = work.resolve("source.bundle");
            long maximumBundleSize = Files.getFileStore(work).getUsableSpace() / 2;
            var command = sourceCommand(source);
            command.addAll(NativeGitBundleInspection.PACK_READ_OPTIONS);
            command.addAll(List.of("-c", "pack.threads=1", "bundle", "create", staged.toString(), "--single-worktree", "--all"));
            BoundedNativeGit.runForBundlePack(work, command, deadline, maximumBundleSize);

            var verified = NativeGitBundleInspection.verifyPayload(staged, verificationRoot, deadline);
            var advertised = verified.inventory().refs().stream()
                    .collect(Collectors.toMap(AdvertisedRef::name, AdvertisedRef::objectId));
            if (!before.refs().equals(advertised) || !before.equals(snapshot(source, queries, deadline))) {
                throw new IOException("Native source refs or HEAD changed during capture");
            }
            // Linking within one filesystem fails atomically if an output already appeared.
            Files.createLink(destination, staged);
            return new CapturedBundle(before.head(), verified);
        } finally {
            BoundedNativeGit.removeScratch(work);
        }
    }

    private static void requireOutsideMetadata(Path source, Path queries, long deadline, Path... writableRoots) throws IOException {
        Path gitDirectory = Path.of(nativeLine(source, queries, deadline, "rev-parse", "--absolute-git-dir")).toRealPath();
        Path commonDirectory = Path.of(nativeLine(source, queries, deadline, "rev-parse", "--path-format=absolute",
                "--git-common-dir")).toRealPath();
        for (Path root : writableRoots) {
            if (root.startsWith(gitDirectory) || root.startsWith(commonDirectory)) {
                throw new IOException("Bundle capture output and verification scratch must be outside Git metadata");
            }
        }
    }

    private static void requireRepositoryRoot(Path source, Path work, long deadline) throws IOException {
        String rootOption = switch (nativeLine(source, work, deadline, "rev-parse", "--is-bare-repository")) {
            case "true" -> "--absolute-git-dir";
            case "false" -> "--show-toplevel";
            default -> throw new IOException("Unrecognized native repository posture");
        };
        Path root = Path.of(nativeLine(source, work, deadline, "rev-parse", rootOption));
        if (!root.toRealPath().equals(source)) throw new IOException("Expected the exact Git repository root");
    }

    private static Snapshot snapshot(Path source, Path work, long deadline) throws IOException {
        Path output = work.resolve("source-refs");
        BoundedNativeGit.run(work, output, null, sourceCommand(source, "for-each-ref", "--include-root-refs",
                "--format=%(refname) %(objectname) %(symref)", "HEAD", "refs"), deadline);
        var refs = new LinkedHashMap<String, String>();
        boolean symbolic = false;
        try (var rows = Files.newBufferedReader(output)) {
            for (String row; (row = rows.readLine()) != null;) {
                String[] fields = row.split(" ", -1);
                if (fields.length != 3 || fields[1].isEmpty() || refs.size() == MAX_ADVERTISED_REFS
                        || (!fields[0].equals("HEAD") && !fields[0].startsWith("refs/"))
                        || refs.putIfAbsent(fields[0], fields[1]) != null) {
                    throw new IOException("Unexpected native source ref output");
                }
                if (fields[0].equals("HEAD")) symbolic = !fields[2].isEmpty();
            }
        }
        String headObject = refs.get("HEAD");
        String headRef = null;
        if (symbolic || headObject == null) {
            // The for-each-ref symref field is recursive. Preserve the immediate HEAD target.
            headRef = nativeLine(source, work, deadline, "symbolic-ref", "--no-recurse", "HEAD");
            if (!headRef.startsWith("refs/") || !Objects.equals(headObject, refs.get(headRef))) {
                throw new IOException("Native symbolic HEAD disagrees with source refs");
            }
        }
        return new Snapshot(new SourceHead(headRef, headObject), Map.copyOf(refs));
    }

    private static String nativeLine(Path source, Path work, long deadline, String... arguments) throws IOException {
        Path output = work.resolve("source-query");
        BoundedNativeGit.run(work, output, null, sourceCommand(source, arguments), deadline);
        var lines = Files.readAllLines(output);
        if (lines.size() != 1 || lines.getFirst().isEmpty()) throw new IOException("Unexpected native source query output");
        return lines.getFirst();
    }

    private static List<String> sourceCommand(Path source, String... arguments) {
        var command = new ArrayList<>(List.of("--no-replace-objects", "--no-optional-locks", "-C", source.toString()));
        command.addAll(List.of(arguments));
        return command;
    }

    private record Snapshot(SourceHead head, Map<String, String> refs) {}

    @Override
    public void close() {
        worker.dispose();
    }
}
