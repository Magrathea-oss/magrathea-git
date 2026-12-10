package works.magrathea.git.git.repository.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import works.magrathea.git.git.repository.application.GitBundleInspection;

/** Uses Git's bundle commands in an empty private scratch repository. */
public final class NativeGitBundleInspection implements GitBundleInspection, AutoCloseable {
    static final List<String> PACK_READ_OPTIONS = List.of(
            "-c", "core.packedGitWindowSize=16m", "-c", "core.packedGitLimit=256m");
    private static final int MAX_REFS = 10_000;
    private static final Pattern OBJECT_ID = Pattern.compile("[0-9a-f]+");
    private static final String SCRATCH_REPOSITORY = "empty.git";
    private static final Set<String> OBJECT_TYPES = Set.of("blob", "tree", "commit", "tag");
    private final Scheduler worker = Schedulers.newBoundedElastic(1, 4, "git-bundle-inventory");

    @Override
    public Mono<Inventory> inspect(Path bundle) {
        return Mono.fromCallable(() -> inspectBundle(bundle)).subscribeOn(worker);
    }

    @Override
    public Mono<VerifiedPayload> verify(Path bundle, Path scratchParent) {
        return Mono.fromCallable(() -> verifyPayload(bundle, scratchParent)).subscribeOn(worker);
    }

    private static Inventory inspectBundle(Path bundle) throws IOException {
        var source = stamp(bundle);
        Path scratch = Files.createTempDirectory("magrathea-bundle-inventory-");
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            return captureInventory(bundle, scratch, source, deadline);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static Inventory captureInventory(Path bundle, Path scratch, SourceStamp source, long deadline) throws IOException {
        Path output = scratch.resolve("git-output");
        BoundedNativeGit.run(scratch, output, null, List.of("bundle", "list-heads", bundle.toString()), deadline);
        var refs = readRefs(output);
        int length = refs.getFirst().objectId().length();
        String format = switch (length) {
            case 40 -> "sha1";
            case 64 -> "sha256";
            default -> throw new IOException("Unrecognized native object format");
        };
        if (refs.stream().anyMatch(ref -> ref.objectId().length() != length)) throw new IOException("Inconsistent native object IDs");
        var history = inspectHistory(bundle, scratch, output, format, deadline);
        requireUnchanged(bundle, source);
        return new Inventory(source.size(), format, history, refs);
    }

    private static VerifiedPayload verifyPayload(Path bundle, Path scratchParent) throws IOException {
        return verifyPayload(bundle, scratchParent, System.nanoTime() + TimeUnit.MINUTES.toNanos(5));
    }

    static VerifiedPayload verifyPayload(Path bundle, Path scratchParent, long deadline) throws IOException {
        var source = stamp(bundle);
        if (!Files.isDirectory(scratchParent, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Expected an existing scratch directory");
        }
        Path scratch = Files.createTempDirectory(scratchParent, "magrathea-bundle-payload-");
        try {
            var inventory = captureInventory(bundle, scratch, source, deadline);
            if (inventory.history() != History.STANDALONE_HEADER) throw new IOException("Expected a standalone Git bundle");
            long maximumScratchFile = Files.getFileStore(scratch).getUsableSpace() / 2;
            if (maximumScratchFile < source.size()) throw new IOException("Scratch directory has insufficient capacity for the pack and index");
            String gitDirectory = "--git-dir=" + scratch.resolve(SCRATCH_REPOSITORY);
            BoundedNativeGit.runForBundlePack(scratch, payloadCommand(gitDirectory, "-c", "pack.threads=1",
                    "-c", "pack.writeReverseIndex=false", "bundle", "unbundle", bundle.toString()), deadline, maximumScratchFile);
            int checked = verifyAdvertisedObjects(scratch, gitDirectory, inventory.refs(), deadline);
            verifyAdvertisedRefs(scratch, gitDirectory, inventory.refs(), deadline);
            BoundedNativeGit.runForStoppedAdmission(scratch, scratch.resolve("git-fsck"),
                    payloadCommand(gitDirectory, "fsck", "--full", "--strict", "--no-dangling"), deadline);
            String digest = sha256(bundle, deadline);
            requireUnchanged(bundle, source);
            return new VerifiedPayload(inventory, digest, checked);
        } finally {
            BoundedNativeGit.removeScratch(scratch);
        }
    }

    private static int verifyAdvertisedObjects(Path scratch, String gitDirectory, List<AdvertisedRef> refs, long deadline)
            throws IOException {
        var objects = refs.stream().map(AdvertisedRef::objectId).distinct().toList();
        var commits = refs.stream().filter(ref -> ref.kind() == RefKind.HEAD || ref.kind() == RefKind.BRANCH)
                .map(AdvertisedRef::objectId).collect(Collectors.toSet());
        Path input = Files.write(scratch.resolve("advertised-objects"), objects, StandardCharsets.US_ASCII);
        Path output = scratch.resolve("git-object-types");
        BoundedNativeGit.runForStoppedAdmission(scratch, output,
                payloadCommand(gitDirectory, "cat-file", "--batch-check=%(objectname) %(objecttype)"), deadline, input);
        var lines = Files.readAllLines(output, StandardCharsets.US_ASCII);
        if (lines.size() != objects.size()) throw new IOException("Incomplete advertised object verification");
        for (int index = 0; index < objects.size(); index++) {
            String object = objects.get(index);
            String[] fields = lines.get(index).split(" ", -1);
            if (fields.length != 2 || !object.equals(fields[0]) || !OBJECT_TYPES.contains(fields[1])
                    || (commits.contains(object) && !"commit".equals(fields[1]))) {
                throw new IOException("Invalid or missing advertised Git object");
            }
        }
        return objects.size();
    }

    private static void verifyAdvertisedRefs(Path scratch, String gitDirectory, List<AdvertisedRef> refs, long deadline)
            throws IOException {
        Path input = scratch.resolve("advertised-ref-transaction");
        var names = new HashSet<String>();
        try (var commands = Files.newBufferedWriter(input, StandardCharsets.UTF_8)) {
            commands.write("start\0");
            for (var ref : refs) {
                if (!names.add(ref.name())) throw new IOException("Duplicate advertised Git ref");
                if (ref.kind() == RefKind.HEAD) continue;
                if (!ref.name().startsWith("refs/")) throw new IOException("Expected a fully qualified Git ref");
                commands.write("create ");
                commands.write(ref.name());
                commands.write('\0');
                commands.write(ref.objectId());
                commands.write('\0');
            }
            commands.write("prepare\0abort\0");
        }
        BoundedNativeGit.runForStoppedAdmission(scratch, null,
                payloadCommand(gitDirectory, "update-ref", "--stdin", "-z"), deadline, input);
    }

    private static List<String> payloadCommand(String gitDirectory, String... arguments) {
        var command = new ArrayList<>(List.of(gitDirectory));
        command.addAll(PACK_READ_OPTIONS);
        command.addAll(List.of(arguments));
        return command;
    }

    private static String sha256(Path bundle, long deadline) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException("SHA-256 unavailable", unavailable);
        }
        byte[] buffer = new byte[64 * 1024];
        try (var input = Files.newInputStream(bundle, LinkOption.NOFOLLOW_LINKS)) {
            for (int read; (read = input.read(buffer)) != -1;) {
                if (deadline - System.nanoTime() <= 0 || Thread.currentThread().isInterrupted()) throw new BoundedNativeGit.WorkLimit();
                digest.update(buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static List<AdvertisedRef> readRefs(Path output) throws IOException {
        try (var lines = Files.newBufferedReader(output)) {
            var refs = new ArrayList<AdvertisedRef>();
            for (String line; (line = lines.readLine()) != null;) {
                if (refs.size() == MAX_REFS) throw new IOException("Git bundle ref limit exceeded");
                int separator = line.indexOf(' ');
                if (separator < 1 || separator == line.length() - 1) throw new IOException("Invalid native ref output");
                String objectId = line.substring(0, separator);
                if (!OBJECT_ID.matcher(objectId).matches()) throw new IOException("Invalid native object ID");
                String name = line.substring(separator + 1);
                refs.add(new AdvertisedRef(name, objectId, kind(name)));
            }
            if (refs.isEmpty()) throw new IOException("No advertised Git refs");
            return refs;
        }
    }

    private static RefKind kind(String name) {
        if (name.equals("HEAD")) return RefKind.HEAD;
        if (name.startsWith("refs/heads/")) return RefKind.BRANCH;
        if (name.startsWith("refs/tags/")) return RefKind.TAG;
        return RefKind.OTHER;
    }

    private static History inspectHistory(Path bundle, Path scratch, Path output, String format, long deadline) throws IOException {
        Path verifier = scratch.resolve(SCRATCH_REPOSITORY);
        BoundedNativeGit.run(scratch, output, null,
                List.of("init", "--quiet", "--bare", "--template=", "--object-format=" + format, verifier.toString()), deadline);
        Path diagnostics = scratch.resolve("git-diagnostics");
        try {
            BoundedNativeGit.run(scratch, output, null,
                    List.of("--git-dir=" + verifier, "bundle", "verify", bundle.toString()), deadline, diagnostics);
        } catch (BoundedNativeGit.CommandFailure failure) {
            try (var lines = Files.lines(diagnostics)) {
                if (lines.anyMatch("error: Repository lacks these prerequisite commits:"::equals)) {
                    return History.PREREQUISITES_UNVERIFIED;
                }
            }
            throw failure;
        }
        var lines = Files.readAllLines(output);
        if (!lines.contains("The bundle records a complete history.") || !lines.contains("The bundle uses this hash algorithm: " + format)) {
            throw new IOException("Unrecognized native bundle verification output");
        }
        return lines.stream().anyMatch(line -> line.startsWith("The bundle uses this filter: "))
                ? History.FILTERED_HEADER : History.STANDALONE_HEADER;
    }

    private static SourceStamp stamp(Path bundle) throws IOException {
        var attributes = Files.readAttributes(bundle, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        if (!attributes.isRegularFile()) throw new IOException("Expected a regular staged bundle file");
        return new SourceStamp(attributes.fileKey(), attributes.size(), attributes.lastModifiedTime());
    }

    private static void requireUnchanged(Path bundle, SourceStamp source) throws IOException {
        if (!source.equals(stamp(bundle))) throw new IOException("Git bundle changed during inspection");
    }

    private record SourceStamp(Object fileKey, long size, FileTime modified) {}

    @Override
    public void close() {
        worker.dispose();
    }
}
